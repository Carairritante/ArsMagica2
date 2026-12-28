package am2.spell.arsenal;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.BlockEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

/**
 * The crater the giant sword leaves (server): a bowl dug from the middle out, a few blocks a tick so nobody feels it.
 * Every block is asked for as if the caster mined it; protected land, containers and very hard blocks stay.
 */
final class ArsenalCrater {
	/** Blocks looked at in a tick. */
	private static final int STEP = 110;
	/** Obsidian and harder stay. */
	private static final float HARDEST = 30.0F;
	/** Trees over the hole go with it, up to this high. */
	private static final int TREES = 14;

	private static final class Dig {
		final EntityPlayerMP caster;
		final World world;
		final List<int[]> blocks;
		int next;

		Dig(EntityPlayerMP caster, List<int[]> blocks){
			this.caster = caster;
			this.world = caster.worldObj;
			this.blocks = blocks;
		}
	}

	private static final List<Dig> DIGS = new ArrayList<Dig>();

	private ArsenalCrater(){}

	static void begin(EntityPlayerMP caster, double x, double y, double z, double radius){
		World world = caster.worldObj;
		if (caster.playerNetServerHandler == null || !caster.capabilities.allowEdit) return;
		final int cx = MathHelper.floor_double(x), cy = MathHelper.floor_double(y), cz = MathHelper.floor_double(z);
		int reach = (int)Math.ceil(radius);
		List<int[]> blocks = new ArrayList<int[]>();
		for (int dx = -reach; dx <= reach; dx++)
			for (int dz = -reach; dz <= reach; dz++){
				int bx = cx + dx, bz = cz + dz;
				int depth = ArsenalRules.craterDepth(Math.sqrt(dx * dx + dz * dz), radius, world.rand.nextDouble());
				if (depth <= 0 || !world.blockExists(bx, cy, bz)) continue;
				// the ground of this column, near the height the sword landed at
				int top = cy + 6;
				while (top > cy - 10 && !ground(world.getBlock(bx, top, bz))) top--;
				if (top <= cy - 10) continue;
				for (int by = top + TREES; by > top - depth && by > 0; by--){
					Block block = world.getBlock(bx, by, bz);
					if (block.getMaterial() == Material.air || by > top && ground(block)) continue;
					blocks.add(new int[]{bx, by, bz});
				}
			}
		Collections.sort(blocks, new Comparator<int[]>(){
			@Override
			public int compare(int[] a, int[] b){
				return distance(a) - distance(b);
			}

			private int distance(int[] at){
				return (at[0] - cx) * (at[0] - cx) + (at[1] - cy) * (at[1] - cy) + (at[2] - cz) * (at[2] - cz);
			}
		});
		if (!blocks.isEmpty()) DIGS.add(new Dig(caster, blocks));
	}

	/** What a hole is dug in: not air, water, plants, leaves or trunks. */
	private static boolean ground(Block block){
		Material material = block.getMaterial();
		return material.blocksMovement() && material != Material.leaves && material != Material.wood && material != Material.plants && material != Material.gourd;
	}

	static void tick(){
		for (Iterator<Dig> it = DIGS.iterator(); it.hasNext(); ){
			Dig dig = it.next();
			if (dig.caster.playerNetServerHandler == null || dig.caster.worldObj != dig.world){
				it.remove();
				continue;
			}
			for (int i = 0; i < STEP && dig.next < dig.blocks.size(); i++){
				int[] at = dig.blocks.get(dig.next++);
				if (mayDig(dig.caster, dig.world, at[0], at[1], at[2])) dig.world.setBlock(at[0], at[1], at[2], Blocks.air, 0, 3);
			}
			if (dig.next >= dig.blocks.size()) it.remove();
		}
	}

	private static boolean mayDig(EntityPlayerMP caster, World world, int x, int y, int z){
		Block block = world.getBlock(x, y, z);
		int meta = world.getBlockMetadata(x, y, z);
		float hardness = block.getBlockHardness(world, x, y, z);
		if (block.getMaterial() == Material.air || block.getMaterial().isLiquid() || hardness < 0 || hardness > HARDEST || block.hasTileEntity(meta)) return false;
		MinecraftServer server = MinecraftServer.getServer();
		if (server != null && server.isBlockProtected(world, x, y, z, caster)) return false;
		if (!world.canMineBlock(caster, x, y, z) || !caster.canPlayerEdit(x, y, z, 1, caster.getCurrentEquippedItem())) return false;
		return !MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(x, y, z, world, block, meta, caster));
	}

	static void forgetWorld(World world){
		for (Iterator<Dig> it = DIGS.iterator(); it.hasNext(); ) if (it.next().world == world) it.remove();
	}
}

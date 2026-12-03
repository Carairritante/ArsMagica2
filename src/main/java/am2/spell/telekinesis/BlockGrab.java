package am2.spell.telekinesis;

import am2.AMCore;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.world.BlockEvent;

/**
 * Which blocks the Arcane Hand may lift and where it may put them down (server side). Only plain full cubes
 * without contents, not harder than the config allows; spawn protection, adventure mode and protection mods
 * (the Forge break and place events) have the last word.
 */
public final class BlockGrab {
	private BlockGrab(){}

	/** Whether this caster may take this block out of the world. */
	public static boolean mayLift(EntityPlayerMP caster, int x, int y, int z, int side){
		if (!AMCore.config.telekinesisBlocks() || !caster.capabilities.allowEdit) return false;
		World world = caster.worldObj;
		Block block = world.getBlock(x, y, z);
		int meta = world.getBlockMetadata(x, y, z);
		if (!HandRules.blockAllowed(block.isAir(world, x, y, z), block.getMaterial().isLiquid(), block.hasTileEntity(meta),
				block.getBlockHardness(world, x, y, z), AMCore.config.telekinesisMaxBlockHardness(), fullCube(world, x, y, z, block),
				block.getRenderType())) return false;
		if (!mayTouch(caster, x, y, z) || !caster.canPlayerEdit(x, y, z, side, caster.getCurrentEquippedItem())) return false;
		BlockEvent.BreakEvent event = new BlockEvent.BreakEvent(x, y, z, world, block, meta, caster);
		return !MinecraftForge.EVENT_BUS.post(event);
	}

	private static boolean mayTouch(EntityPlayerMP player, int x, int y, int z){
		MinecraftServer server = MinecraftServer.getServer();
		if (server != null && server.isBlockProtected(player.worldObj, x, y, z, player)) return false;
		return player.worldObj.canMineBlock(player, x, y, z);
	}

	private static boolean fullCube(World world, int x, int y, int z, Block block){
		block.setBlockBoundsBasedOnState(world, x, y, z);
		if (block.getBlockBoundsMinX() != 0 || block.getBlockBoundsMinY() != 0 || block.getBlockBoundsMinZ() != 0
				|| block.getBlockBoundsMaxX() != 1 || block.getBlockBoundsMaxY() != 1 || block.getBlockBoundsMaxZ() != 1) return false;
		AxisAlignedBB box = block.getCollisionBoundingBoxFromPool(world, x, y, z);
		return box != null && box.maxX - box.minX > 0.99D && box.maxY - box.minY > 0.87D && box.maxZ - box.minZ > 0.99D;
	}

	/**
	 * Puts a block down where there is room: the place is air or something replaceable and nobody stands in it.
	 *
	 * @param asked true for a new place, where protection is asked; false when the block returns where it was
	 * @param holder who is putting it down; needed when asked
	 * @return whether the block is now in the world
	 */
	public static boolean place(World world, int x, int y, int z, Block block, int meta, EntityPlayerMP holder, boolean asked, Entity carrier){
		if (!world.getBlock(x, y, z).isReplaceable(world, x, y, z)) return false;
		if (!world.checkNoEntityCollision(AxisAlignedBB.getBoundingBox(x, y, z, x + 1, y + 1, z + 1), carrier)) return false;
		if (asked && (holder == null || holder.worldObj != world || !holder.capabilities.allowEdit || !mayTouch(holder, x, y, z))) return false;
		BlockSnapshot before = BlockSnapshot.getBlockSnapshot(world, x, y, z);
		if (!world.setBlock(x, y, z, block, meta, 3)) return false;
		if (asked && ForgeEventFactory.onPlayerBlockPlace(holder, before, ForgeDirection.UP).isCanceled()){
			before.restore(true, false);
			return false;
		}
		// some blocks choose their own facing when added; the one carried keeps its own
		if (world.getBlock(x, y, z) == block && world.getBlockMetadata(x, y, z) != meta) world.setBlockMetadataWithNotify(x, y, z, meta, 3);
		return true;
	}
}

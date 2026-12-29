package am2.entities.dryad;

import am2.LogHelper;
import net.minecraft.block.*;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.IPlantable;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.world.BlockEvent;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Plants of the game and of other mods, for who tends them. A plant grows by its own rules, through its own tick, so that
 * light, water and what each mod asks still count. A harvest always leaves the plant standing or sown again: when that cannot
 * be done, the plant is left alone.
 */
public final class Plants {
	private static final String AGRICRAFT = "com.InfinityRaider.AgriCraft.blocks.BlockCrop", PAM_FRUIT = "com.pam.harvestcraft.BlockPamFruit", IC2 = "ic2.core.crop.TileEntityCrop";
	private static boolean warned;

	private Plants(){
	}

	/** Something that somebody grows, and not the green of the landscape. */
	public static boolean isPlant(World world, int x, int y, int z, Block block){
		if (block == Blocks.air || block instanceof BlockGrass || block instanceof BlockMycelium || block instanceof BlockTallGrass || block instanceof BlockDoublePlant
				|| block instanceof BlockFlower || block instanceof BlockMushroom || block instanceof BlockDeadBush || block instanceof BlockLilyPad || block instanceof BlockLeavesBase) return false;
		return block instanceof IGrowable || block instanceof IPlantable || named(block, PAM_FRUIT) || ic2(world, x, y, z, block) != null;
	}

	/** Gives it time. True when it is a plant that can still use it. */
	public static boolean grow(World world, int x, int y, int z, int times){
		Block block = world.getBlock(x, y, z);
		if (!isPlant(world, x, y, z, block) || ripe(world, x, y, z)) return false;
		for (int i = 0; i < times && world.getBlock(x, y, z) == block; i++){
			TileEntity crop = ic2(world, x, y, z, block);
			if (crop != null) call(crop, "tick");
			else block.updateTick(world, x, y, z, world.rand);
		}
		return true;
	}

	public static boolean ripe(World world, int x, int y, int z){
		Block block = world.getBlock(x, y, z);
		if (block == Blocks.air) return false;
		int meta = world.getBlockMetadata(x, y, z);
		TileEntity crop = ic2(world, x, y, z, block);
		if (crop != null) return ic2Ripe(crop);
		if (named(block, AGRICRAFT)){
			TileEntity tile = world.getTileEntity(x, y, z);
			return tile != null && Boolean.TRUE.equals(call(tile, "hasPlant")) && Boolean.TRUE.equals(call(tile, "isMature"));
		}
		if (named(block, PAM_FRUIT)) return meta >= 2;
		if (block instanceof BlockNetherWart) return meta >= 3;
		if (block instanceof BlockCocoa) return (meta >> 2 & 3) >= 2;
		if (block instanceof BlockReed || block instanceof BlockCactus) return world.getBlock(x, y - 1, z) == block && world.getBlock(x, y - 2, z) != block;
		if (block instanceof BlockMelon || block instanceof BlockPumpkin) return byAStem(world, x, y, z);
		if (block instanceof BlockCrops && meta >= 7) return true;
		// a plant of another mod that has grown at least once and no longer takes bone meal
		return block instanceof IGrowable && block instanceof BlockBush && !(block instanceof BlockCrops) && !(block instanceof BlockStem) && !(block instanceof BlockSapling)
				&& isPlant(world, x, y, z, block) && meta > 0 && !((IGrowable)block).func_149851_a(world, x, y, z, world.isRemote);
	}

	private static boolean byAStem(World world, int x, int y, int z){
		return world.getBlock(x + 1, y, z) instanceof BlockStem || world.getBlock(x - 1, y, z) instanceof BlockStem || world.getBlock(x, y, z + 1) instanceof BlockStem || world.getBlock(x, y, z - 1) instanceof BlockStem;
	}

	/** Takes what is ripe and leaves the plant to grow again. What was picked, which is nothing when all of it was sown again or when the plant was left as it was. */
	public static List<ItemStack> harvest(World world, int x, int y, int z, EntityPlayer owner){
		if (!(world instanceof WorldServer) || !ripe(world, x, y, z)) return Collections.emptyList();
		Block block = world.getBlock(x, y, z);
		int meta = world.getBlockMetadata(x, y, z);
		EntityPlayer hand = FakePlayerFactory.getMinecraft((WorldServer)world);
		// who protects a piece of land has a say, about the owner if he is here
		if (MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(x, y, z, world, block, meta, owner == null ? hand : owner))) return Collections.emptyList();

		TileEntity crop = ic2(world, x, y, z, block);
		if (crop != null) return stacks(call(crop, "harvest_automated", new Class[]{boolean.class}, false));
		if (named(block, AGRICRAFT)) return stacks(call(block, "doHarvest", new Class[]{World.class, int.class, int.class, int.class, int.class}, world, x, y, z, 0));

		if (block instanceof BlockReed || block instanceof BlockCactus){
			List<ItemStack> all = new ArrayList<ItemStack>();
			int top = y;
			while (world.getBlock(x, top + 1, z) == block) top++;
			for (int i = top; i >= y; i--){
				all.addAll(block.getDrops(world, x, i, z, world.getBlockMetadata(x, i, z), 0));
				world.setBlockToAir(x, i, z);
			}
			return all;
		}
		List<ItemStack> drops = stacks(block.getDrops(world, x, y, z, meta, 0));
		if (block instanceof BlockMelon || block instanceof BlockPumpkin){
			world.setBlockToAir(x, y, z);
			return drops;
		}
		int young;
		if (named(block, PAM_FRUIT)) young = 0;
		else if (block instanceof BlockCocoa){
			young = meta & 3;
			takeOne(drops, null);
		}else {
			int seed = seed(world, x, y, z, block, drops);
			young = seed >= 0 ? ((IPlantable)drops.get(seed).getItem()).getPlantMetadata(world, x, y, z) : block instanceof BlockCrops ? 0 : sownBy(world, x, y, z, block);
			if (seed >= 0) takeOne(drops, drops.get(seed));
			// not sown again, not picked: some of these are picked with a click instead
			if (young < 0 || young >= meta) return click(world, x, y, z, block, meta, hand);
			if (seed < 0 && drops.isEmpty()) return drops;
		}
		world.setBlockMetadataWithNotify(x, y, z, young, 2);
		return drops;
	}

	private static int seed(World world, int x, int y, int z, Block block, List<ItemStack> drops){
		for (int i = 0; i < drops.size(); i++){
			Item item = drops.get(i).getItem();
			if (item instanceof IPlantable && ((IPlantable)item).getPlant(world, x, y, z) == block) return i;
		}
		return -1;
	}

	/** How the plant starts when none of its seeds came with the harvest, or -1. */
	private static int sownBy(World world, int x, int y, int z, Block block){
		Item item = block.getItemDropped(0, world.rand, 0);
		return item instanceof IPlantable && ((IPlantable)item).getPlant(world, x, y, z) == block ? ((IPlantable)item).getPlantMetadata(world, x, y, z) : -1;
	}

	private static void takeOne(List<ItemStack> drops, ItemStack from){
		if (from == null && !drops.isEmpty()) from = drops.get(0);
		if (from != null && --from.stackSize <= 0) drops.remove(from);
	}

	@SuppressWarnings("unchecked")
	private static List<ItemStack> click(World world, int x, int y, int z, Block block, int meta, EntityPlayer hand){
		AxisAlignedBB near = AxisAlignedBB.getBoundingBox(x - 1, y - 1, z - 1, x + 2, y + 2, z + 2);
		List<EntityItem> before = world.getEntitiesWithinAABB(EntityItem.class, near);
		hand.setPosition(x + 0.5D, y + 0.5D, z + 0.5D);
		hand.inventory.clearInventory(null, -1);
		List<ItemStack> picked = new ArrayList<ItemStack>();
		try {
			block.onBlockActivated(world, x, y, z, hand, 1, 0.5F, 0.5F, 0.5F);
		} catch (RuntimeException e){
			warn(e);
		}
		for (int i = 0; i < hand.inventory.getSizeInventory(); i++){
			ItemStack stack = hand.inventory.getStackInSlot(i);
			if (stack != null) picked.add(stack);
			hand.inventory.setInventorySlotContents(i, null);
		}
		for (EntityItem item : (List<EntityItem>)world.getEntitiesWithinAABB(EntityItem.class, near)){
			if (before.contains(item) || item.isDead) continue;
			picked.add(item.getEntityItem());
			item.setDead();
		}
		return picked;
	}

	// ---------------------------------------------------------------- the mods whose plants are of a kind of their own

	private static boolean named(Block block, String name){
		return block.getClass().getName().equals(name);
	}

	private static TileEntity ic2(World world, int x, int y, int z, Block block){
		if (!(block instanceof ITileEntityProvider) && !block.hasTileEntity(world.getBlockMetadata(x, y, z))) return null;
		TileEntity tile = world.getTileEntity(x, y, z);
		return tile != null && tile.getClass().getName().equals(IC2) ? tile : null;
	}

	private static boolean ic2Ripe(TileEntity tile){
		Object card = call(tile, "getCrop");
		if (card == null) return false;
		try {
			Class<?> crop = Class.forName("ic2.api.crops.ICropTile");
			Object best = card.getClass().getMethod("getOptimalHavestSize", crop).invoke(card, tile);
			return Boolean.TRUE.equals(card.getClass().getMethod("canBeHarvested", crop).invoke(card, tile)) && ((Number)call(tile, "getSize")).intValue() >= ((Number)best).intValue();
		} catch (Exception e){
			warn(e);
			return false;
		}
	}

	private static Object call(Object on, String method){
		return call(on, method, new Class[0]);
	}

	private static Object call(Object on, String method, Class<?>[] types, Object... with){
		try {
			Method m = on.getClass().getMethod(method, types);
			return m.invoke(on, with);
		} catch (Exception e){
			warn(e);
			return null;
		}
	}

	private static void warn(Exception e){
		if (!warned) LogHelper.warn("A dryad does not know how to tend a plant of another mod: %s", e);
		warned = true;
	}

	/** Copies, so that who gave them can keep their own. */
	private static List<ItemStack> stacks(Object from){
		List<?> all = from instanceof ItemStack[] ? Arrays.asList((ItemStack[])from) : from instanceof List ? (List<?>)from : Collections.emptyList();
		List<ItemStack> out = new ArrayList<ItemStack>();
		for (Object o : all) if (o instanceof ItemStack && ((ItemStack)o).getItem() != null && ((ItemStack)o).stackSize > 0) out.add(((ItemStack)o).copy());
		return out;
	}
}

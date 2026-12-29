package am2.entities.dryad;

import am2.LogHelper;
import am2.blocks.BlocksCommonProxy;
import net.minecraft.block.*;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.IPlantable;


/**
 * Plants of the game and of other mods, for who tends them. A plant grows by its own rules, through its own tick, so that
 * light, water and what each mod asks still count. Nothing is ever picked.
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

	public static boolean isFlower(Block block){
		return block instanceof BlockFlower || block instanceof BlockDoublePlant || block == BlocksCommonProxy.rainRockrose || block == BlocksCommonProxy.imbuedMoonflower || block == BlocksCommonProxy.stormSawtooth;
	}

	/** How many plants stand here that somebody grows, counted up to a limit. */
	public static int field(World world, int cx, int cy, int cz, int r, int limit){
		int n = 0;
		for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++){
			if (!world.blockExists(x, cy, z)) continue;
			for (int y = cy - 3; y <= cy + 4; y++){
				Block block = world.getBlock(x, y, z);
				if (!(block instanceof BlockSapling) && isPlant(world, x, y, z, block) && ++n >= limit) return n;
			}
		}
		return n;
	}

	/** A plant that can still use some time. */
	public static boolean canGrow(World world, int x, int y, int z){
		return isPlant(world, x, y, z, world.getBlock(x, y, z)) && !ripe(world, x, y, z);
	}

	/** Gives it the time of one step. */
	public static void grow(World world, int x, int y, int z){
		if (!canGrow(world, x, y, z)) return;
		Block block = world.getBlock(x, y, z);
		TileEntity crop = ic2(world, x, y, z, block);
		if (crop != null) call(crop, "tick");
		else block.updateTick(world, x, y, z, world.rand);
	}

	private static boolean ripe(World world, int x, int y, int z){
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
		if (block instanceof BlockReed || block instanceof BlockCactus) return !world.isAirBlock(x, y + 1, z) || world.getBlock(x, y - 1, z) == block && world.getBlock(x, y - 2, z) == block;
		if (block instanceof BlockCrops && meta >= 7) return true;
		// a plant of another mod that has grown at least once and no longer takes bone meal
		return block instanceof IGrowable && block instanceof BlockBush && !(block instanceof BlockCrops) && !(block instanceof BlockStem) && !(block instanceof BlockSapling)
				&& isPlant(world, x, y, z, block) && meta > 0 && !((IGrowable)block).func_149851_a(world, x, y, z, world.isRemote);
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
		try {
			return on.getClass().getMethod(method).invoke(on);
		} catch (Exception e){
			warn(e);
			return null;
		}
	}

	private static void warn(Exception e){
		if (!warned) LogHelper.warn("A dryad does not know how to tend a plant of another mod: %s", e);
		warned = true;
	}
}

package am2.spell.flight;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

/**
 * The block the earth wing is made of: the ground under whoever turned Flight on (PEDIDO-ASAS.md, section
 * 10). Only reads the world; no block is ever taken out of it. Liquids and blocks that are not full cubes
 * give stone; with no ground near (turned on high in the air) the wing takes the biome's surface block, or
 * stone in a cave. Server side.
 */
final class WingGround {
	/** How far below the feet the ground is looked for. */
	private static final int REACH = 24;

	private WingGround() {}

	/** {block id, metadata, x, y, z}: the position is for the biome colour of grass and leaves. */
	static int[] find(World world, double x, double feet, double z){
		int bx = MathHelper.floor_double(x), bz = MathHelper.floor_double(z);
		int top = MathHelper.floor_double(feet - 0.01D);
		for (int y = top; y >= 0 && y > top - REACH; y--){
			Block block = world.getBlock(bx, y, bz);
			Material material = block.getMaterial();
			if (material == Material.air) continue;
			if (material.isLiquid()) return of(Blocks.stone, 0, bx, y, bz);
			int meta = world.getBlockMetadata(bx, y, bz);
			if (usable(block, meta)) return of(block, meta, bx, y, bz);
			// slabs, stairs, fences stop the search; plants, snow layers and torches do not
			if (material.blocksMovement()) return of(Blocks.stone, 0, bx, y, bz);
		}
		boolean cave = !world.provider.hasNoSky && top < WingBiomes.CAVE_BELOW && !world.canBlockSeeTheSky(bx, top + 1, bz);
		BiomeGenBase biome = world.getBiomeGenForCoords(bx, bz);
		if (!cave && biome != null && biome.topBlock != null){
			int meta = biome.field_150604_aj;
			if (usable(biome.topBlock, meta)) return of(biome.topBlock, meta, bx, top, bz);
		}
		return of(Blocks.stone, 0, bx, top, bz);
	}

	private static boolean usable(Block block, int meta){
		if (block.getMaterial() == Material.leaves) return true;
		return block.renderAsNormalBlock() && block.isOpaqueCube() && !block.hasTileEntity(meta);
	}

	private static int[] of(Block block, int meta, int x, int y, int z){
		return new int[]{Block.getIdFromBlock(block), meta, x, y, z};
	}
}

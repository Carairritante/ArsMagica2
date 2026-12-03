package am2.spell.flight;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import org.lwjgl.opengl.GL11;

import java.util.List;

/**
 * Draws the earth wing ({@link EarthWing}): boxes showing pieces of the textures of the ground's own
 * block, at the game's pixel density. Client side.
 */
final class EarthWingRenderer {
	/** A texture of the ground, with its biome colour. */
	private static final class Skin {
		final IIcon icon;
		final float[] tint;
		/** The top rows must show (the green edge on the side of grass). */
		final boolean keepTop;

		Skin(IIcon icon, int colour, boolean keepTop){
			this.icon = icon;
			this.tint = new float[]{((colour >> 16) & 255) / 255F, ((colour >> 8) & 255) / 255F, (colour & 255) / 255F};
			this.keepTop = keepTop;
		}
	}

	/** The textures of one wing: the arc, the three feather layers and the loose chips. */
	static final class Look {
		private final Skin arc, dust;
		private final Skin[] layers;

		private Look(Skin arc, Skin long_, Skin middle, Skin cover, Skin dust){
			this.arc = arc;
			this.layers = new Skin[]{long_, middle, cover};
			this.dust = dust;
		}
	}

	private static final int TOP = 1, SIDE = 2, WHITE = 0xFFFFFF;

	private EarthWingRenderer() {}

	/** The textures for a ground as sent by {@link WingGround}. */
	static Look look(IBlockAccess world, int[] ground){
		Block block = ground != null && ground.length == 5 ? Block.getBlockById(ground[0]) : null;
		int meta = block == null ? 0 : ground[1];
		if (block == null || block.getMaterial() == Material.air){
			block = Blocks.stone;
			meta = 0;
		}
		int colour = WHITE;
		if (ground != null && ground.length == 5 && world != null){
			try {
				colour = block.colorMultiplier(world, ground[2], ground[3], ground[4]);
			} catch (RuntimeException ignored) {
				// a block of another mod that expects to be in the world
			}
		}
		if (block == Blocks.grass || block == Blocks.mycelium){
			Skin dirt = skin(Blocks.dirt, TOP, 0, WHITE, false);
			Skin side = skin(block, SIDE, meta, WHITE, true);
			return new Look(skin(block, TOP, meta, colour, false), dirt, side, side, dirt);
		}
		if (block == Blocks.stone){
			Skin stone = skin(block, TOP, 0, WHITE, false), cobble = skin(Blocks.cobblestone, TOP, 0, WHITE, false);
			return new Look(cobble, stone, cobble, stone, cobble);
		}
		if (block == Blocks.sand && meta == 0){
			Skin sand = skin(block, TOP, meta, WHITE, false), stone = skin(Blocks.sandstone, SIDE, 0, WHITE, false);
			return new Look(skin(Blocks.sandstone, TOP, 0, WHITE, false), sand, stone, stone, sand);
		}
		Skin top = skin(block, TOP, meta, colour, false), side = skin(block, SIDE, meta, colour, false);
		return new Look(top, side, side, top, side);
	}

	private static Skin skin(Block block, int face, int meta, int colour, boolean keepTop){
		IIcon icon = null;
		try {
			icon = block.getIcon(face, meta);
		} catch (RuntimeException ignored) {
		}
		if (icon == null){
			icon = Blocks.stone.getIcon(face, 0);
			colour = WHITE;
		}
		return new Skin(icon, colour, keepTop);
	}

	/** Draws the blocks; the current matrix is already in model pixels and the lightmap set. */
	static void draw(Minecraft mc, Look look, List<EarthWing.Block> blocks){
		if (blocks.isEmpty()) return;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_COLOR_BUFFER_BIT);
		try {
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glDisable(GL11.GL_BLEND);
			GL11.glEnable(GL11.GL_ALPHA_TEST);
			GL11.glColor4f(1, 1, 1, 1);
			mc.renderEngine.bindTexture(TextureMap.locationBlocksTexture);
			Tessellator tess = Tessellator.instance;
			tess.startDrawingQuads();
			for (EarthWing.Block b : blocks){
				Skin skin = b.loose ? look.dust : b.layer == EarthWing.ARC ? look.arc : look.layers[b.layer];
				for (int n = 0; n < 3; n++){
					double[] uv = EarthWing.crop(b, n, skin.keepTop);
					for (int s = -1; s <= 1; s += 2){
						float light = (float)EarthWing.shade(b, n, s);
						tess.setColorOpaque_F(light * skin.tint[0], light * skin.tint[1], light * skin.tint[2]);
						double[][] f = EarthWing.face(b, n, s);
						double u0 = skin.icon.getInterpolatedU(uv[0]), u1 = skin.icon.getInterpolatedU(uv[2]);
						double v0 = skin.icon.getInterpolatedV(uv[1]), v1 = skin.icon.getInterpolatedV(uv[3]);
						tess.addVertexWithUV(f[0][0], f[0][1], f[0][2], u0, v0);
						tess.addVertexWithUV(f[1][0], f[1][1], f[1][2], u1, v0);
						tess.addVertexWithUV(f[2][0], f[2][1], f[2][2], u1, v1);
						tess.addVertexWithUV(f[3][0], f[3][1], f[3][2], u0, v1);
					}
				}
			}
			tess.draw();
		} finally {
			GL11.glPopAttrib();
		}
	}
}

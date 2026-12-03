package am2.spell.flight;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/**
 * The two curved walls a player skimming fast throws up (client): sheets rising from the wake
 * (WaterFlight), curling outwards at the top, opening and falling behind. Two layers each side give them
 * body. Water: in the colour of the water below, whitening into foam at the top, lit like the world.
 * Lava: molten, glowing on its own and cooling to red as it falls.
 */
final class WaterWall {
	private static final ResourceLocation SHEET = new ResourceLocation("arsmagica2", "textures/misc/vfx/asas/cortina.png");
	private static final ResourceLocation MOLTEN = new ResourceLocation("arsmagica2", "textures/misc/vfx/asas/cortina_lava.png");
	/** Steps up a wall. */
	private static final int STEPS = 7;
	/** Blocks of wake covered by one repeat of the texture. */
	private static final double REPEAT = 3.5D;
	/** Layers: {share of the height, share of the way out, texture offset, opacity}. */
	private static final double[][] LAYERS = {{1.0D, 1.0D, 0.0D, 0.92D}, {0.62D, 0.62D, 0.47D, 0.80D}};
	/** Added on top of lava, so its walls stand out against a lake of it. */
	private static final double[][] GLOW = {{1.02D, 0.99D, 0.19D, 0.55D}};

	private WaterWall() {}

	/**
	 * @param now seconds, the clock of the samples
	 * @param player the winged player (the walls reach up to where they are right now)
	 */
	static void draw(Minecraft mc, WaterFlight.State state, Entity player, float pt, double now){
		if (state.wake.isEmpty()) return;
		List<WaterFlight.Sample> samples = new ArrayList<WaterFlight.Sample>(state.wake);
		WaterFlight.Sample last = samples.get(samples.size() - 1);
		if (now - last.born < 0.12D){
			// the head follows the player between ticks
			double x = player.lastTickPosX + (player.posX - player.lastTickPosX) * pt;
			double z = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * pt;
			double along = last.along + Math.sqrt((x - last.x) * (x - last.x) + (z - last.z) * (z - last.z));
			samples.add(new WaterFlight.Sample(x, last.y, z, last.fx, last.fz, last.tall, along, now, true, last.colour, last.lava));
		}
		if (samples.size() < 2) return;

		int light = mc.theWorld.getLightBrightnessForSkyBlocks(MathHelper.floor_double(last.x), MathHelper.floor_double(last.y + 1.5D),
				MathHelper.floor_double(last.z), 0);
		float prevX = OpenGlHelper.lastBrightnessX, prevY = OpenGlHelper.lastBrightnessY;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
		try {
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
			GL11.glDepthMask(false);
			Tessellator tess = Tessellator.instance;
			for (int pass = 0; pass < 3; pass++){
				// water, lava, then the glow of the lava
				boolean lava = pass > 0;
				GL11.glBlendFunc(GL11.GL_SRC_ALPHA, pass == 2 ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA);
				mc.renderEngine.bindTexture(lava ? MOLTEN : SHEET);
				// lava glows: full light; water takes the light of the world
				OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lava ? 240.0F : light % 65536,
						lava ? 240.0F : light / 65536);
				tess.startDrawingQuads();
				for (double[] layer : pass == 2 ? GLOW : LAYERS)
					for (int side = -1; side <= 1; side += 2)
						for (int i = 0; i + 1 < samples.size(); i++){
							WaterFlight.Sample a = samples.get(i), b = samples.get(i + 1);
							if (!b.joined || b.lava != lava) continue;
							double ageA = now - a.born, ageB = now - b.born;
							if (ageA > WaterFlight.WALL_SECONDS) continue;
							for (int j = 0; j < STEPS; j++){
								double s0 = j / (double)STEPS, s1 = (j + 1) / (double)STEPS;
								vertex(tess, a, ageA, s0, side, layer);
								vertex(tess, b, ageB, s0, side, layer);
								vertex(tess, b, ageB, s1, side, layer);
								vertex(tess, a, ageA, s1, side, layer);
							}
						}
				tess.draw();
			}
		} finally {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevX, prevY);
			GL11.glDepthMask(true);
			GL11.glPopAttrib();
			GL11.glColor4f(1, 1, 1, 1);
		}
	}

	private static void vertex(Tessellator tess, WaterFlight.Sample p, double age, double s, int side, double[] layer){
		double[] w = WaterFlight.wall(s, Math.max(0, age), p.tall * layer[0]);
		double out = w[0] * layer[1] * side;
		double x = p.x - p.fz * out - p.fx * w[2] - RenderManager.renderPosX;
		double y = p.y + w[1] - RenderManager.renderPosY;
		double z = p.z + p.fx * out - p.fz * w[2] - RenderManager.renderPosZ;
		double life = age / WaterFlight.WALL_SECONDS;
		// gone at the end of its life, and never a sheet right in front of the camera
		double alpha = layer[3] * (1 - ArcaneWingPose.smooth((life - 0.5D) / 0.5D)) * (1 - 0.25D * s)
				* ArcaneWingPose.smooth((Math.sqrt(x * x + y * y + z * z) - 1.0D) / 1.8D);
		float opacity = (float)Math.max(0, Math.min(1, p.lava ? alpha * 1.15D : alpha));
		if (p.lava){
			// the texture carries the colours; it cools to a darker red as it falls
			double cooling = ArcaneWingPose.smooth((life - 0.25D) / 0.75D);
			tess.setColorRGBA_F((float)(1 - 0.18D * cooling), (float)(1 - 0.55D * cooling), (float)(1 - 0.7D * cooling), opacity);
		}else{
			double foam = ArcaneWingPose.smooth(s * 1.1D);
			tess.setColorRGBA_F((float)blend(p.colour[0] * 1.35D, foam), (float)blend(p.colour[1] * 1.35D, foam),
					(float)blend(p.colour[2] * 1.15D, foam), opacity);
		}
		tess.addVertexWithUV(x, y, z, p.along / REPEAT + layer[2] + (side > 0 ? 0.31D : 0), 1.0D - s * 0.995D);
	}

	/** From the water colour at the foot to white foam at the top. */
	private static double blend(double water, double foam){
		double c = Math.min(1.0D, water);
		return c + (0.97D - c) * (0.25D + 0.70D * foam);
	}
}

package am2.blocks.renderers;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * The light around the remastered Oculus, drawn by code like the Firestorm and Blizzard spells:
 * a rune circle on the ground, a dial on the dish, a rising column, a tilted ring, eight floating
 * runes and soft round glows. All of it is additive, fullbright and one draw call per texture.
 * <p>
 * Coordinates are model units (1/16 of a block) with the origin at the block's bottom centre,
 * <em>not</em> turned by the block facing. Positions, speeds and colours are the ones approved in
 * the "Olho Astrolabio" prototype, version 4.
 */
@SideOnly(Side.CLIENT)
final class OcculusEffects {
	private static final ResourceLocation SIGIL = vfx("occulus_sigilo");
	private static final ResourceLocation DIAL = vfx("occulus_mostrador");
	private static final ResourceLocation COLUMN = vfx("occulus_vortice");
	private static final ResourceLocation RING = vfx("occulus_faixa");
	private static final ResourceLocation RUNES = vfx("occulus_runas");
	private static final ResourceLocation GLOW = new ResourceLocation("arsmagica2", "textures/blocks/custom/occulus_glow.png");

	/** Height of the eye centre in the model, before it breathes. */
	static final float EYE_CENTER = 10.35F;

	private static final double SIGIL_Y = 0.5, SIGIL_HALF = 14.5;
	private static final double DIAL_Y = 4.4, DIAL_HALF = 3.15;
	private static final double COLUMN_Y = 4.35, COLUMN_GAP = 3.6, COLUMN_R0 = 3.1, COLUMN_R1 = 1.9;
	private static final int COLUMN_SIDES = 14;
	private static final double RING_RADIUS = 7.0, RING_HALF = 0.55, RING_TILT = Math.toRadians(-24);
	private static final int RING_PARTS = 32;
	private static final int RUNE_COUNT = 8;
	private static final double RUNE_ORBIT = 9.2, RUNE_DROP = 3.5;
	private static final double CRYSTAL_XZ = 5.45, CRYSTAL_Y = 7.15, CRYSTAL_GLOW = 1.7;
	private static final double DISH_GLOW = 3.6;
	/** Glows are pulled this far towards the viewer so the crystal under them does not hide them. */
	private static final double GLOW_LIFT = 0.8;
	private static final double FULL_TURN = Math.PI * 2.0;

	private OcculusEffects() {}

	/**
	 * @param time  seconds of world time
	 * @param rush  like {@code time}, but running up to 1.8 times faster while a mage is near
	 * @param awake 0 to 1
	 * @param rise  how far the eye floats above its rest height, in model units
	 * @param fade  overall opacity, 0 to 1 (distance)
	 */
	static void draw(double time, double rush, float awake, float rise, float fade) {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc == null || mc.renderEngine == null) {
			return;
		}
		double centre = EYE_CENTER + rise;
		float strength = (float) ((0.55 + 0.45 * awake) * (0.92 + 0.08 * Math.sin(time * 2.1)));

		float prevBx = OpenGlHelper.lastBrightnessX;
		float prevBy = OpenGlHelper.lastBrightnessY;
		GL11.glPushMatrix();
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
		try {
			GL11.glScalef(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
			GL11.glEnable(GL11.GL_DEPTH_TEST);
			GL11.glDepthMask(false);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);

			Tessellator tess = Tessellator.instance;

			begin(mc, tess, SIGIL);
			colour(tess, 110, 170, 255, 0.85F * strength * fade);
			flatSquare(tess, SIGIL_Y, SIGIL_HALF, rush * 0.08);
			tess.draw();

			begin(mc, tess, DIAL);
			colour(tess, 190, 226, 255, 0.70F * strength * fade);
			flatSquare(tess, DIAL_Y, DIAL_HALF, rush * 0.28);
			tess.draw();

			begin(mc, tess, COLUMN);
			colour(tess, 110, 170, 255, 0.55F * strength * fade);
			column(tess, centre - COLUMN_GAP, time * 0.5, fraction(rush * 0.45));
			tess.draw();

			begin(mc, tess, RING);
			colour(tess, 255, 196, 90, 0.80F * strength * fade);
			ring(tess, centre, rush * 0.45, fraction(time * 0.05));
			tess.draw();

			Billboard view = new Billboard(RenderManager.instance.playerViewY, RenderManager.instance.playerViewX);

			begin(mc, tess, RUNES);
			for (int k = 0; k < RUNE_COUNT; k++) {
				double angle = k * FULL_TURN / RUNE_COUNT + rush * 0.42;
				double y = centre - RUNE_DROP + 0.55 * Math.sin(time * 1.6 + k * Math.PI / 2.0) + 0.9 * awake;
				double half = (0.95 + 0.08 * Math.sin(time * 2.3 + k)) * (0.9 + 0.1 * awake);
				float alpha = (float) ((0.82 + 0.18 * Math.sin(time * 3.0 + k * 1.7)) * (0.6 + 0.4 * awake));
				if (k % 2 == 0) {
					colour(tess, 190, 226, 255, alpha * fade);
				} else {
					colour(tess, 255, 196, 90, alpha * fade);
				}
				int cell = (k * 5) % 16;
				double u = (cell % 4) * 0.25 + 0.001;
				double v = (cell / 4) * 0.25 + 0.001;
				view.quad(tess, Math.cos(angle) * RUNE_ORBIT, y, Math.sin(angle) * RUNE_ORBIT, half, u, v, 0.248);
			}
			tess.draw();

			float pulse = (float) (0.9 + 0.1 * Math.sin(time * 2.1));
			begin(mc, tess, GLOW);
			colour(tess, 110, 180, 255, 0.55F * pulse * fade);
			for (int sx = -1; sx <= 1; sx += 2) {
				for (int sz = -1; sz <= 1; sz += 2) {
					view.glow(tess, sx * CRYSTAL_XZ, CRYSTAL_Y, sz * CRYSTAL_XZ, CRYSTAL_GLOW);
				}
			}
			colour(tess, 80, 150, 255, 0.38F * pulse * fade);
			view.glow(tess, 0.0, DIAL_Y, 0.0, DISH_GLOW);
			tess.draw();
		} finally {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevBx, prevBy);
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
			GL11.glPopAttrib();
			GL11.glPopMatrix();
		}
	}

	private static void begin(Minecraft mc, Tessellator tess, ResourceLocation texture) {
		mc.renderEngine.bindTexture(texture);
		tess.startDrawingQuads();
	}

	private static void colour(Tessellator tess, int r, int g, int b, float alpha) {
		tess.setColorRGBA(r, g, b, Math.max(0, Math.min(255, Math.round(alpha * 255.0F))));
	}

	/** A horizontal square turned about the vertical axis. */
	private static void flatSquare(Tessellator tess, double y, double half, double turn) {
		double c = Math.cos(turn) * half;
		double s = Math.sin(turn) * half;
		tess.addVertexWithUV(-c + s, y, -s - c, 0.001, 0.001);
		tess.addVertexWithUV(c + s, y, s - c, 0.999, 0.001);
		tess.addVertexWithUV(c - s, y, s + c, 0.999, 0.999);
		tess.addVertexWithUV(-c - s, y, -s + c, 0.001, 0.999);
	}

	/** The open cone of light that holds the eye up; its texture scrolls along it. */
	private static void column(Tessellator tess, double top, double turn, double scroll) {
		for (int k = 0; k < COLUMN_SIDES; k++) {
			double a = k * FULL_TURN / COLUMN_SIDES + turn;
			double b = (k + 1) * FULL_TURN / COLUMN_SIDES + turn;
			double u0 = (double) k / COLUMN_SIDES;
			double u1 = (double) (k + 1) / COLUMN_SIDES;
			tess.addVertexWithUV(Math.cos(a) * COLUMN_R0, COLUMN_Y, Math.sin(a) * COLUMN_R0, u0, 0.999 + scroll);
			tess.addVertexWithUV(Math.cos(b) * COLUMN_R0, COLUMN_Y, Math.sin(b) * COLUMN_R0, u1, 0.999 + scroll);
			tess.addVertexWithUV(Math.cos(b) * COLUMN_R1, top, Math.sin(b) * COLUMN_R1, u1, 0.001 + scroll);
			tess.addVertexWithUV(Math.cos(a) * COLUMN_R1, top, Math.sin(a) * COLUMN_R1, u0, 0.001 + scroll);
		}
	}

	/** A flat band, tilted about X and then spun about Y, around the eye. */
	private static void ring(Tessellator tess, double centre, double spin, double scroll) {
		for (int k = 0; k < RING_PARTS; k++) {
			double a = k * FULL_TURN / RING_PARTS;
			double b = (k + 1) * FULL_TURN / RING_PARTS;
			double u0 = (double) k / RING_PARTS + scroll;
			double u1 = (double) (k + 1) / RING_PARTS + scroll;
			ringVertex(tess, centre, spin, a, RING_RADIUS - RING_HALF, u0, 0.001);
			ringVertex(tess, centre, spin, b, RING_RADIUS - RING_HALF, u1, 0.001);
			ringVertex(tess, centre, spin, b, RING_RADIUS + RING_HALF, u1, 0.999);
			ringVertex(tess, centre, spin, a, RING_RADIUS + RING_HALF, u0, 0.999);
		}
	}

	private static void ringVertex(Tessellator tess, double centre, double spin, double angle, double radius,
			double u, double v) {
		double x = Math.cos(angle) * radius;
		double flatZ = Math.sin(angle) * radius;
		double y = -Math.sin(RING_TILT) * flatZ;
		double z = Math.cos(RING_TILT) * flatZ;
		double c = Math.cos(spin);
		double s = Math.sin(spin);
		tess.addVertexWithUV(c * x + s * z, centre + y, -s * x + c * z, u, v);
	}

	private static double fraction(double value) {
		return value - Math.floor(value);
	}

	/** Screen-right, screen-up and towards-the-viewer directions, for quads that face the camera. */
	private static final class Billboard {
		private final double rx, rz, ux, uy, uz, tx, ty, tz;

		Billboard(float viewYaw, float viewPitch) {
			double yaw = Math.toRadians(viewYaw);
			double pitch = Math.toRadians(viewPitch);
			rx = -Math.cos(yaw);
			rz = -Math.sin(yaw);
			ux = -Math.sin(yaw) * Math.sin(pitch);
			uy = Math.cos(pitch);
			uz = Math.cos(yaw) * Math.sin(pitch);
			tx = Math.sin(yaw) * Math.cos(pitch);
			ty = Math.sin(pitch);
			tz = -Math.cos(yaw) * Math.cos(pitch);
		}

		/** A square of side {@code 2 * half}; (u, v) is the top left of a texture cell of side {@code size}. */
		void quad(Tessellator tess, double x, double y, double z, double half, double u, double v, double size) {
			corner(tess, x, y, z, -half, half, u, v);
			corner(tess, x, y, z, half, half, u + size, v);
			corner(tess, x, y, z, half, -half, u + size, v + size);
			corner(tess, x, y, z, -half, -half, u, v + size);
		}

		void glow(Tessellator tess, double x, double y, double z, double half) {
			quad(tess, x + tx * GLOW_LIFT, y + ty * GLOW_LIFT, z + tz * GLOW_LIFT, half, 0.0, 0.0, 1.0);
		}

		private void corner(Tessellator tess, double x, double y, double z, double right, double up, double u, double v) {
			tess.addVertexWithUV(x + rx * right + ux * up, y + uy * up, z + rz * right + uz * up, u, v);
		}
	}

	private static ResourceLocation vfx(String name) {
		return new ResourceLocation("arsmagica2", "textures/misc/vfx/" + name + ".png");
	}
}

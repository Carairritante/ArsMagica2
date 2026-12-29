package am2.client.arsenal;

import am2.client.arsenal.ArsenalRenderer.Show;
import am2.client.arsenal.ArsenalRenderer.View;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.util.Random;

/**
 * The wound in the sky the Infinity Sword comes out of: a jagged tear with stars and nebulae behind it, that opens over
 * the aimed point when the gates close and shuts when the sword has left. The window is drawn solid, so what is above
 * it stays out of sight and the sword really comes out of it.
 */
final class ArsenalRift {
	private static final ResourceLocation COSMOS = new ResourceLocation("arsmagica2", "textures/misc/arsenal/cosmos.png");
	/** Height above the aimed ground, half length across and half width of the tear. */
	static final double HEIGHT = 104.0D, LONG = 56.0D, WIDE = 27.0D;
	/** How much it leans to show its inside to the caster. */
	private static final double LEAN = 0.62D;
	private static final double OPENS = ArsenalScene.CLOSE_FROM - 0.9D;
	private static final int POINTS = 44;
	private static final double[] VIOLET = {168, 84, 255}, PINK = {255, 110, 230};

	private ArsenalRift(){}

	private static boolean shown(Show show){
		return show.infinite && show.burst && !show.quick;
	}

	private static double open(double t){
		return ArsenalScene.smooth((t - OPENS) / 1.0D) * (1.0D - ArsenalScene.smooth((t - ArsenalScene.IMPACT + 0.12D) / 0.5D));
	}

	/** Height, in the show's frame, above which the sword is still on the other side; without a rift, no limit. */
	static double edge(Show show){
		return shown(show) ? show.aimGround + HEIGHT : Double.MAX_VALUE;
	}

	/** The rim of the tear, in its own plane, pointed at both ends and torn between them. */
	private static double[][] rim(Show show, double open){
		Random random = new Random(show.scene.seed ^ 0x51F7L);
		double[][] rim = new double[POINTS][];
		for (int i = 0; i < POINTS; i++){
			double a = i * Math.PI * 2 / POINTS, torn = (i % 2 == 0 ? 1.0D : 0.74D) + 0.22D * (random.nextDouble() - 0.5D);
			double c = Math.cos(a), s = Math.sin(a);
			// it opens as a line first, then widens
			rim[i] = new double[]{c * LONG * (0.90D + 0.12D * random.nextDouble()) * Math.min(1.0D, open * 1.6D), s * WIDE * Math.pow(Math.abs(s), 0.35D) * torn * open * open};
		}
		return rim;
	}

	/** A point of the plane of the tear (across, along) in the show's frame. */
	private static double[] at(Show show, double across, double along){
		return new double[]{show.aimSide + across, show.aimGround + HEIGHT + along * Math.sin(LEAN), show.aimDist + along * Math.cos(LEAN)};
	}

	/** The inside, before anything else of the show: it hides what is above it. */
	static void interior(Minecraft mc, View view, Show show, double t, double fade){
		if (!shown(show)) return;
		double open = open(t);
		if (open <= 0.02D || fade <= 0.5D) return;
		double[][] rim = rim(show, open);
		Tessellator tess = Tessellator.instance;
		mc.getTextureManager().bindTexture(COSMOS);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_REPEAT);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		// a far layer that hardly moves with the viewer, and a nearer one on top
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		GL11.glDepthMask(true);
		fan(tess, view, show, rim, t, 62.0D, 90.0D, 0.012D, 1.0F);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		GL11.glDepthMask(false);
		GL11.glDepthFunc(GL11.GL_LEQUAL);
		fan(tess, view, show, rim, t, 34.0D, 34.0D, -0.03D, 0.75F);
		GL11.glDepthMask(true);
		GL11.glEnable(GL11.GL_ALPHA_TEST);
	}

	/** The tear filled with the cosmos as if it lay {@code deep} blocks behind it. */
	private static void fan(Tessellator tess, View view, Show show, double[][] rim, double t, double size, double deep, double drift, float alpha){
		tess.startDrawing(GL11.GL_TRIANGLES);
		tess.setColorRGBA_F(1, 1, 1, alpha);
		for (int i = 0; i < POINTS; i++){
			double[] a = rim[i], b = rim[(i + 1) % POINTS];
			point(tess, view, show, 0, 0, t, size, deep, drift);
			point(tess, view, show, a[0], a[1], t, size, deep, drift);
			point(tess, view, show, b[0], b[1], t, size, deep, drift);
		}
		tess.draw();
	}

	private static void point(Tessellator tess, View view, Show show, double across, double along, double t, double size, double deep, double drift){
		double[] p = at(show, across, along);
		double x = show.wx(p[0], p[2]), y = show.oy + p[1], z = show.wz(p[0], p[2]);
		view.place(x, y, z);
		// the camera in the plane's own axes: what lies deeper follows it
		double dx = view.cx - show.wx(show.aimSide, show.aimDist), dy = view.cy - show.oy - show.aimGround - HEIGHT, dz = view.cz - show.wz(show.aimSide, show.aimDist);
		double side = dx * show.rx + dz * show.rz, ahead = dx * show.fx + dz * show.fz;
		double camAlong = dy * Math.sin(LEAN) + ahead * Math.cos(LEAN), camUp = Math.abs(dy * Math.cos(LEAN) - ahead * Math.sin(LEAN)) + 1.0D;
		double pull = deep / (deep + camUp);
		double u = across + (across - side) * pull / (1 - pull) * 0.35D, v = along + (along - camAlong) * pull / (1 - pull) * 0.35D;
		tess.addVertexWithUV(view.px, view.py, view.pz, u / size + t * drift, v / size + t * drift * 0.6D);
	}

	/** The burning rim, the light it lets out and the shell of the blow. Additive. */
	static void lights(Minecraft mc, View view, Show show, double t, double fade){
		if (!shown(show)) return;
		Tessellator tess = Tessellator.instance;
		double open = open(t);
		if (open > 0.02D){
			double[][] rim = rim(show, open);
			mc.getTextureManager().bindTexture(ArsenalRenderer.STREAK);
			tess.startDrawingQuads();
			for (int i = 0; i < POINTS; i++){
				double[] a = rim[i], b = rim[(i + 1) % POINTS], from = at(show, a[0], a[1]), to = at(show, b[0], b[1]);
				double dx = to[0] - from[0], dy = to[1] - from[1], dz = to[2] - from[2], length = Math.sqrt(dx * dx + dy * dy + dz * dz);
				if (length < 0.2D) continue;
				double wx = ArsenalRenderer.wx(show, dx, dz), wz = ArsenalRenderer.wz(show, dx, dz), flick = 0.75D + 0.25D * Math.sin(t * 13 + i * 2.1D);
				double x = show.wx(to[0] + dx * 0.25D, to[2] + dz * 0.25D), y = show.oy + to[1] + dy * 0.25D, z = show.wz(to[0] + dx * 0.25D, to[2] + dz * 0.25D);
				ArsenalRenderer.streak(tess, view, x, y, z, wx, dy, wz, length * 1.5D, 2.6D, i % 3 == 0 ? PINK : VIOLET, 0.75D * flick * open * fade);
				ArsenalRenderer.streak(tess, view, x, y, z, wx, dy, wz, length * 1.5D, 0.8D, ArsenalRenderer.PALE, 0.95D * flick * open * fade);
			}
			tess.draw();
			mc.getTextureManager().bindTexture(ArsenalRenderer.GLOW);
			tess.startDrawingQuads();
			for (int k = -1; k <= 1; k++){
				double[] p = at(show, k * LONG * 0.55D * open, 0);
				ArsenalRenderer.billboard(tess, view, show.wx(p[0], p[2]), show.oy + p[1] - 6, show.wz(p[0], p[2]), 64.0D * open, k == 0 ? PINK : VIOLET, 0.20D * open * fade);
			}
			tess.draw();
		}
		double d = t - ArsenalScene.IMPACT;
		if (d >= 0 && d < 1.5D){
			// the shell of the blow, seen as the ring of a sphere from anywhere
			mc.getTextureManager().bindTexture(ArsenalRenderer.WAVE);
			tess.startDrawingQuads();
			for (int k = 0; k < 4; k++){
				double q = (d - k * 0.09D) / 1.1D;
				if (q <= 0 || q >= 1) continue;
				double size = 2.0D * (6.0D + show.radius * 1.5D * (1 - (1 - q) * (1 - q)));
				ArsenalRenderer.billboard(tess, view, show.wx(show.aimSide, show.aimDist), show.oy + show.aimGround + 4, show.wz(show.aimSide, show.aimDist), size,
						ArsenalFinale.rainbow(k * 1.6D + t * 3), 0.8D * (1 - q) * (1 - q) * fade);
			}
			tess.draw();
		}
	}
}

package am2.spell.flight;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * Effects of the AM2 wings drawn by code in world space (camera relative): white air-cut trails
 * behind the wing tips and leading edges, the "pop" of air of a sudden stop, and the take-off
 * (shock ring, dust wave and puffs in the colour of the ground, wind streaks and a flash).
 */
@SideOnly(Side.CLIENT)
final class WingEffects {
	private static final ResourceLocation FIO = tex("fio");
	private static final ResourceLocation RING = tex("anel");
	private static final ResourceLocation DUST = tex("poeira");
	private static final ResourceLocation GLOW = tex("brilho");
	private static final double TAKEOFF_SECONDS = 0.6D, POP_SECONDS = 0.3D;

	private WingEffects() {}

	private static ResourceLocation tex(String name){
		return new ResourceLocation("arsmagica2", "textures/misc/vfx/asas/" + name + ".png");
	}

	/**
	 * Recent world positions of the two wing tips, kept by time (a short streak, not a long beam):
	 * at most {@link #SECONDS} old; a gap in recording starts a new streak.
	 */
	static final class Trails {
		static final int LENGTH = 24;
		static final double SECONDS = 0.25D, GAP = 0.1D;
		final double[][][] points = new double[2][LENGTH][];
		final double[] times = new double[LENGTH];
		int count, head;
		double last = -1;

		void record(double[][] now, double time){
			if (last >= 0 && time - last > GAP) count = 0;
			if (time - last < 0.02D) return;
			last = time;
			head = (head + 1) % LENGTH;
			for (int i = 0; i < 2; i++) points[i][head] = now[i];
			times[head] = time;
			if (count < LENGTH) count++;
		}

		/** Drops what is older than the streak (also when nothing new is recorded). */
		void prune(double time){
			while (count > 0 && time - times[((head - (count - 1)) % LENGTH + LENGTH) % LENGTH] > SECONDS) count--;
		}

		void fade(){
			// nothing new is recorded; prune() lets the streak run out by itself
		}

		/** k-th newest point of tip i (0 = newest). */
		double[] get(int i, int k){
			return points[i][((head - k) % LENGTH + LENGTH) % LENGTH];
		}
	}

	/** Model pixels of the wing to world blocks around the feet: scale, lean (tilt/roll at the pivot), turn. */
	static double[] toWorld(double[] px, double scale, double tilt, double roll, double pivot, double turnDeg){
		double x = px[0] / 16.0D * scale, y = px[1] / 16.0D * scale - pivot, z = px[2] / 16.0D * scale;
		// Same order as WingClient.lean: lying down first, then banking about the flight direction.
		double a = Math.toRadians(-tilt), c = Math.cos(a), s = Math.sin(a);
		double ny = y * c - z * s, nz = y * s + z * c; y = ny; z = nz;
		a = Math.toRadians(-roll); c = Math.cos(a); s = Math.sin(a);
		double nx = x * c - y * s; ny = x * s + y * c; x = nx; y = ny;
		y += pivot;
		a = Math.toRadians(turnDeg); c = Math.cos(a); s = Math.sin(a);
		nx = x * c + z * s; nz = -x * s + z * c;
		return new double[]{nx, y, nz};
	}

	private static void begin(boolean additive){
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, additive ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA);
		GL11.glDepthMask(false);
		OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
	}

	private static void end(){
		GL11.glDepthMask(true);
		GL11.glPopAttrib();
		GL11.glColor4f(1, 1, 1, 1);
	}

	/** Longest streak, in blocks, whatever the speed. */
	private static final double MAX_TRAIL = 3.5D;

	/**
	 * Thin white streaks behind the wing tips, facing the camera, fainter with age and invisible near
	 * the camera (so they never sweep across the screen).
	 */
	static void drawTrails(Minecraft mc, Trails trails, double strength, double time){
		trails.prune(time);
		if (trails.count < 2 || strength < 0.01D) return;
		double ox = RenderManager.renderPosX, oy = RenderManager.renderPosY, oz = RenderManager.renderPosZ;
		mc.renderEngine.bindTexture(FIO);
		// Plain blending: added white vanished against a bright sky.
		begin(false);
		Tessellator tess = Tessellator.instance;
		tess.startDrawingQuads();
		for (int i = 0; i < 2; i++){
			double width = 0.06D, along = 0;
			for (int k = 0; k < trails.count - 1; k++){
				double[] a = trails.get(i, k), b = trails.get(i, k + 1);
				if (a == null || b == null) continue;
				double ax = a[0] - ox, ay = a[1] - oy, az = a[2] - oz, bx = b[0] - ox, by = b[1] - oy, bz = b[2] - oz;
				double dx = bx - ax, dy = by - ay, dz = bz - az;
				double seg = Math.sqrt(dx * dx + dy * dy + dz * dz);
				if (seg > 4) break; // teleport
				along += seg;
				if (along > MAX_TRAIL) break;
				double sx = dy * az - dz * ay, sy = dz * ax - dx * az, sz = dx * ay - dy * ax;
				double sl = Math.sqrt(sx * sx + sy * sy + sz * sz);
				if (sl < 1e-6) continue;
				double fa = 1.0D - k / (double)trails.count, fb = 1.0D - (k + 1) / (double)trails.count;
				double wa = width * fa / sl, wb = width * fb / sl;
				// Faded only right at the camera (a third-person camera is ~4 blocks behind the wings).
				double nearA = ArcaneWingPose.smooth((Math.sqrt(ax * ax + ay * ay + az * az) - 1.5D) / 1.5D);
				double nearB = ArcaneWingPose.smooth((Math.sqrt(bx * bx + by * by + bz * bz) - 1.5D) / 1.5D);
				double tail = 1.0D - along / MAX_TRAIL;
				float alA = (float)(0.75D * strength * fa * nearA * Math.min(1, tail + seg / MAX_TRAIL)), alB = (float)(0.75D * strength * fb * nearB * tail);
				tess.setColorRGBA_F(1F, 1F, 1F, alA);
				tess.addVertexWithUV(ax + sx * wa, ay + sy * wa, az + sz * wa, 0, 0);
				tess.addVertexWithUV(ax - sx * wa, ay - sy * wa, az - sz * wa, 1, 0);
				tess.setColorRGBA_F(1F, 1F, 1F, alB);
				tess.addVertexWithUV(bx - sx * wb, by - sy * wb, bz - sz * wb, 1, 1);
				tess.addVertexWithUV(bx + sx * wb, by + sy * wb, bz + sz * wb, 0, 1);
			}
		}
		tess.draw();
		end();
	}

	private static void billboard(Tessellator tess, double x, double y, double z, double half, float r, float g, float b, float a){
		double rx = ActiveRenderInfo.rotationX * half, rz = ActiveRenderInfo.rotationZ * half;
		double ux = ActiveRenderInfo.rotationYZ * half, uy = ActiveRenderInfo.rotationXZ * half, uz = ActiveRenderInfo.rotationXY * half;
		tess.setColorRGBA_F(r, g, b, a);
		tess.addVertexWithUV(x - rx - ux, y - uy, z - rz - uz, 0, 1);
		tess.addVertexWithUV(x - rx + ux, y + uy, z - rz + uz, 0, 0);
		tess.addVertexWithUV(x + rx + ux, y + uy, z + rz + uz, 1, 0);
		tess.addVertexWithUV(x + rx - ux, y - uy, z + rz - uz, 1, 1);
	}

	private static void flat(Tessellator tess, double x, double y, double z, double half, float r, float g, float b, float a){
		tess.setColorRGBA_F(r, g, b, a);
		tess.addVertexWithUV(x - half, y, z - half, 0, 0);
		tess.addVertexWithUV(x - half, y, z + half, 0, 1);
		tess.addVertexWithUV(x + half, y, z + half, 1, 1);
		tess.addVertexWithUV(x + half, y, z - half, 1, 0);
	}

	/** A ring of air bursting in front of the chest when the wings brake hard. False when over. */
	static boolean drawPop(Minecraft mc, double t, double x, double chestY, double z, double turnDeg){
		if (t > POP_SECONDS) return false;
		double f = t / POP_SECONDS, ease = 1 - (1 - f) * (1 - f);
		double a = Math.toRadians(turnDeg);
		double fx = -Math.sin(a), fz = -Math.cos(a); // the body's front (-Z) turned
		mc.renderEngine.bindTexture(RING);
		begin(true);
		Tessellator tess = Tessellator.instance;
		tess.startDrawingQuads();
		billboard(tess, x + fx * 1.1D, chestY, z + fz * 1.1D, 0.25D + 0.75D * ease, 1F, 1F, 1F, (float)(0.45D * (1 - f)));
		tess.draw();
		end();
		return true;
	}

	/** Take-off: shock ring, dust wave and puffs, wind streaks and a flash at the back. False when over. */
	static boolean drawTakeoff(Minecraft mc, double t, double x, double groundY, double z, double chestY, float[] dust){
		if (t > TAKEOFF_SECONDS) return false;
		double f = t / TAKEOFF_SECONDS, ease = 1 - (1 - f) * (1 - f);
		Tessellator tess = Tessellator.instance;

		// Dust in the colour of the ground (normal blending).
		mc.renderEngine.bindTexture(DUST);
		begin(false);
		tess.startDrawingQuads();
		float dustAlpha = (float)(0.85D * Math.pow(1 - f, 1.5D));
		flat(tess, x, groundY + 0.06D + 0.25D * f, z, 0.3D + 2.5D * ease, dust[0], dust[1], dust[2], dustAlpha);
		for (int i = 0; i < 8; i++){
			double a = i * Math.PI / 4 + 0.3D;
			double d = 0.4D + 2.2D * ease;
			billboard(tess, x + Math.cos(a) * d, groundY + 0.25D + 0.5D * f, z + Math.sin(a) * d, 0.3D + 0.5D * f,
					dust[0], dust[1], dust[2], (float)(0.7D * (1 - f)));
		}
		tess.draw();
		end();

		// Shock ring and wind (additive).
		mc.renderEngine.bindTexture(RING);
		begin(true);
		tess.startDrawingQuads();
		float[] pale = ArcaneWingMagic.PALE;
		flat(tess, x, groundY + 0.03D, z, 0.4D + 3.6D * ease, pale[0], pale[1], pale[2], (float)(0.75D * (1 - f)));
		tess.draw();
		mc.renderEngine.bindTexture(FIO);
		tess.startDrawingQuads();
		double rx = ActiveRenderInfo.rotationX, rz = ActiveRenderInfo.rotationZ;
		for (int i = 0; i < 10; i++){
			double a = i * Math.PI / 5;
			double px = x + Math.cos(a) * 0.75D, pz = z + Math.sin(a) * 0.75D;
			double bottom = groundY + 0.2D + 1.2D * f, top = bottom + 0.6D + 1.8D * ease;
			double w = 0.035D;
			tess.setColorRGBA_F(1F, 1F, 1F, 0F);
			tess.addVertexWithUV(px - rx * w, top, pz - rz * w, 0, 0);
			tess.addVertexWithUV(px + rx * w, top, pz + rz * w, 1, 0);
			tess.setColorRGBA_F(1F, 1F, 1F, (float)(0.6D * (1 - f)));
			tess.addVertexWithUV(px + rx * w, bottom, pz + rz * w, 1, 1);
			tess.addVertexWithUV(px - rx * w, bottom, pz - rz * w, 0, 1);
		}
		tess.draw();
		if (f < 0.4D){
			mc.renderEngine.bindTexture(GLOW);
			tess.startDrawingQuads();
			billboard(tess, x, chestY, z, 0.4D + 1.6D * f, pale[0], pale[1], pale[2], (float)(1.0D - f / 0.4D));
			tess.draw();
		}
		end();
		return true;
	}
}

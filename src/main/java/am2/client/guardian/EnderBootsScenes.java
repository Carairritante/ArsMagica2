package am2.client.guardian;

import am2.bosses.earth.EarthShow;
import am2.bosses.ender.EnderShow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** What the Ender Boots do to the world: the Guardian's own tears and claws, at the size of a player. */
final class EnderBootsScenes {
	private static final double[] X = {1, 0, 0}, Z = {0, 0, 1};
	private static final double UNIT = 1.0D / 16.0D;

	private EnderBootsScenes(){}

	static void show(Minecraft mc, World world, int which, int id, int seed, double[] v){
		double x = v[0], y = v[1], z = v[2], near = EarthEffects.felt(mc, x, y, z, 32);
		boolean own = mc.thePlayer.getEntityId() == id;
		switch (which){
		case EnderShow.BOOTS_STEP: {
			boolean flipped = v[8] > 0, answers = v[9] > 0;
			float[] tint = answers ? EnderBody.PEARL : EnderBody.PURPLE;
			double a = Math.toRadians(v[7]), dx = -Math.sin(a), dz = Math.cos(a);
			EarthEffects.add(new Shade(x, y, z, v[7], flipped, 0.5D, tint));
			EarthEffects.add(new EnderScenes.Slit(x, y + 1, z, 1.7D, 0.55D, 0.45D, tint));
			EarthEffects.add(new Rush(new double[]{x, y + 1, z}, new double[]{v[4], v[5] + 1, v[6]}, tint));
			// one's own eyes are inside of what is left there
			if (!own || mc.gameSettings.thirdPersonView != 0) EarthEffects.add(new EnderScenes.Slit(v[4] - dx * 0.8D, v[5] + 1, v[6] - dz * 0.8D, 1.7D, 0.55D, 0.45D, tint));
			EarthEffects.add(new EnderScenes.Claw(v[4], v[5] - 0.6D, v[6], dx, dz, tint, answers ? 1.15D : 0.85D));
			EarthEffects.add(new ArcaneScenes.Shards(x, y + 1, z, 0.5D, 26, 7, 0.22D, 0.7D, tint));
			if (answers) EarthEffects.add(new EarthScenes.Blow(v[4], v[5], v[6], 0.4D, tint));
			GuardianScreen.hit(v[4], v[5] + 1, v[6], (own ? 0.14D : 0.08D) + (answers ? 0.25D * near : 0), tint);
			break;
		}
		case EnderShow.BOOTS_VOID: {
			boolean flipped = v[5] > 0;
			double a = Math.toRadians(v[4]);
			for (int s = -1; s <= 1; s += 2) EarthEffects.add(new Shade(x, y, z, v[4], flipped, 0.7D, s < 0 ? EnderBody.PEARL : EnderBody.PURPLE).drifts(Math.cos(a) * 1.7D * s, Math.sin(a) * 1.7D * s));
			EarthEffects.add(new ArcaneScenes.Shards(x, y + 1, z, 0.6D, 34, 8, 0.24D, 0.8D, EnderBody.PEARL));
			EarthEffects.add(new EarthScenes.Shout(x, y + 1, z, EnderBody.PEARL, 0.3D));
			GuardianScreen.hit(x, y + 1, z, 0.2D * near, EnderBody.PEARL);
			break;
		}
		case EnderShow.BOOTS_FALL: {
			double power = v[4], reach = v[5];
			boolean flipped = v[6] > 0;
			float[] tint = EnderBody.PURPLE;
			if (!flipped) y = EarthShow.ground(world, x, y, z, 1, 2);
			EarthEffects.add(new EnderScenes.Pool(x, flipped ? y - 0.07D : y, z, reach * 0.55D, 0.14D, 0.35D + 0.3D * power, 0.4D, tint));
			EarthEffects.add(new EarthScenes.Blow(x, flipped ? y - 0.2D : y, z, 0.4D + 0.7D * power, tint));
			EarthEffects.add(new ArcaneScenes.Shards(x, y + (flipped ? -1 : 0.5D), z, 1.0D, 40 + (int)(70 * power), 13 + 8 * power, 0.35D + 0.25D * power, 1.1D, tint));
			if (!flipped){
				EarthEffects.add(new EarthScenes.Cracks(world, seed, x, y, z, reach * 1.15D, 7 + (int)(6 * power), tint, 3.0D));
				GuardianBits.burst(world, x, y, z, 0.3D + 0.6D * power, tint);
			}
			GuardianScreen.hit(x, y + 1, z, (0.3D + 0.6D * power) * near, tint);
			break;
		}
		case EnderShow.BOOTS_FLIP:
			EarthEffects.add(new Shade(x, y, z, 0, v[4] <= 0, 0.35D, EnderBody.PURPLE));
			EarthEffects.add(new EnderScenes.Pool(x, y + 0.02D, z, 1.3D, 0.12D, 0.12D, 0.35D, EnderBody.PURPLE));
			for (int i = GuardianBits.many(26); i > 0; i--) GuardianBits.streak(x + GuardianBits.jitter(0.8D), y + 1, z + GuardianBits.jitter(0.8D), GuardianBits.jitter(1), v[4] > 0 ? 9 : -5, GuardianBits.jitter(1), 0.5D, 0.05D, i % 3 == 0 ? EnderBody.PALE : EnderBody.PURPLE);
			break;
		default:
			break;
		}
	}

	/** Where a foot was: a small hole that closes. */
	static final class Print extends EarthScenes.Scene {
		private final double r;

		Print(double x, double y, double z, double r, double life, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.r = r;
			this.life = life;
			this.tint = tint;
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = age() / life, w = r * GuardianShapes.overshoot(k / 0.2D) * (1 - GuardianShapes.easeIn(k));
			double px = x - cam[0], py = y + 0.03D - cam[1], pz = z - cam[2];
			if (w > 0.03D) EnderScenes.hole(t, EnderScenes.torn(px, py, pz, X, Z, w, w, 0.25D), px, py, pz, tint, 1, 0.12D);
		}
	}

	/** A line of speed between two places, thick and then nothing. */
	static final class Rush extends EarthScenes.Scene {
		private final double[] a, b;

		Rush(double[] a, double[] b, float[] tint){
			this.a = a;
			this.b = b;
			this.tint = tint;
			x = (a[0] + b[0]) / 2;
			y = (a[1] + b[1]) / 2;
			z = (a[2] + b[2]) / 2;
			life = 0.38D;
			double far = Math.sqrt((b[0] - a[0]) * (b[0] - a[0]) + (b[1] - a[1]) * (b[1] - a[1]) + (b[2] - a[2]) * (b[2] - a[2]));
			for (int i = GuardianBits.many((int)(5 * far)); i > 0; i--){
				double k = GuardianBits.RANDOM.nextDouble();
				GuardianBits.streak(GuardianShapes.lerp(a[0], b[0], k) + GuardianBits.jitter(0.5D), GuardianShapes.lerp(a[1], b[1], k) + GuardianBits.jitter(0.8D), GuardianShapes.lerp(a[2], b[2], k) + GuardianBits.jitter(0.5D), (b[0] - a[0]) * 0.9D, (b[1] - a[1]) * 0.9D + 0.8D, (b[2] - a[2]) * 0.9D, 0.4D, 0.045D, i % 3 == 0 ? EnderBody.PALE : tint);
			}
		}

		private void lines(Tessellator t, double[] cam, float[] c, double white, double alpha, double half){
			double k = age() / life, tail = GuardianShapes.easeOut(k * 1.1D), left = 1 - k;
			t.startDrawingQuads();
			for (int i = 0; i < 7; i++){
				double u = i == 0 ? 0 : (GuardianShapes.hash(7, i, 1) - 0.5D) * 1.6D, w = i == 0 ? 0 : (GuardianShapes.hash(7, i, 2) - 0.5D) * 1.0D, from = Math.max(tail, i == 0 ? 0 : 0.35D * GuardianShapes.hash(7, i, 3));
				double[] p = {GuardianShapes.lerp(a[0], b[0], from) + w - cam[0], GuardianShapes.lerp(a[1], b[1], from) + u - cam[1], GuardianShapes.lerp(a[2], b[2], from) - w - cam[2]}, q = {b[0] + w * 0.3D - cam[0], b[1] + u * 0.3D - cam[1], b[2] - w * 0.3D - cam[2]};
				GuardianDraw.colour(t, c, white, alpha * left);
				GuardianDraw.line(t, q, p, half * (i == 0 ? 2.4D : 1) * left, 0);
			}
			t.draw();
		}

		@Override
		void marks(Tessellator t, double[] cam){
			lines(t, cam, new float[]{0.02F, 0.00F, 0.05F}, 0, 0.9D, 0.10D);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			lines(t, cam, tint, 0.1D, 0.6D, 0.13D);
			lines(t, cam, tint, 0.8D, 1, 0.03D);
		}
	}

	/** What is left of a player where it was: its shape, with the End inside, that closes from both sides. */
	static final class Shade extends EarthScenes.Scene {
		private static final double[][] BODY = {{0, 28, 0, 8, 8, 8}, {0, 18, 0, 8, 12, 4}, {6, 18, 0, 4, 12, 4}, {-6, 18, 0, 4, 12, 4}, {2, 6, 0, 4, 12, 4}, {-2, 6, 0, 4, 12, 4}};
		/** It leans into a run: how far each part is turned, and at what height. */
		private static final double[][] LEAN = {{-6, 24}, {0, 12}, {-58, 23}, {46, 23}, {48, 12}, {-52, 12}};
		private final double yaw;
		private final boolean flipped;
		private double dx, dz;

		Shade(double x, double y, double z, double yaw, boolean flipped, double life, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.yaw = yaw;
			this.flipped = flipped;
			this.life = life;
			this.tint = tint;
		}

		Shade drifts(double dx, double dz){
			this.dx = dx;
			this.dz = dz;
			return this;
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = GuardianShapes.clamp(age() / life), out = GuardianShapes.easeOut(k), thin = 1 - GuardianShapes.easeIn(k);
			// thinner than this it would be a stick figure
			if (thin < 0.38D) return;
			double[] body = GuardianShapes.turned(GuardianShapes.at(x + dx * out - cam[0], y + (flipped ? 1.85D : 0) - cam[1], z + dz * out - cam[2]), 1, -yaw);
			if (flipped) body = GuardianShapes.turned(body, 2, 180);
			body = GuardianShapes.turned(GuardianShapes.scaled(body, UNIT * 0.94D), 0, 10);
			List<GuardianModel.Box> boxes = new ArrayList<GuardianModel.Box>();
			List<double[]> at = new ArrayList<double[]>(), quads = new ArrayList<double[]>();
			for (int i = 0; i < BODY.length; i++){
				double[] b = BODY[i];
				GuardianModel.Box box = new GuardianModel.Box();
				box.hx = b[3] / 2 * thin;
				box.hy = b[4] / 2;
				box.hz = b[5] / 2 * thin;
				double[] m = GuardianShapes.moved(GuardianShapes.turned(GuardianShapes.moved(body, b[0] * thin, LEAN[i][1], 0), 0, LEAN[i][0]), 0, b[1] - LEAN[i][1], 0);
				boxes.add(box);
				at.add(m);
				EnderBody.faces(quads, m, box);
			}
			GL11.glDisable(GL11.GL_BLEND);
			GL11.glDepthMask(true);
			EnderBody.sky(quads, tint, GuardianDraw.now() * 20.0D, true, 1);
			// its edge, as a line of light around all of it
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glEnable(GL11.GL_CULL_FACE);
			GL11.glCullFace(GL11.GL_FRONT);
			t.startDrawingQuads();
			for (int i = 0; i < at.size(); i++) GuardianModel.sides(t, at.get(i), boxes.get(i), 0.55D, false, 0.4D + 0.6D * tint[0], 0.4D + 0.6D * tint[1], 0.4D + 0.6D * tint[2], 0.95D * thin);
			for (int i = 0; i < at.size(); i++) GuardianModel.sides(t, at.get(i), boxes.get(i), 1.6D, false, tint[0], tint[1], tint[2], 0.35D * thin);
			t.draw();
			GL11.glCullFace(GL11.GL_BACK);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GuardianDraw.normal();
		}
	}
}

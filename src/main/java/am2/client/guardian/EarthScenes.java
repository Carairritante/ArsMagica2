package am2.client.guardian;

import am2.AMCore;
import am2.bosses.BossActions;
import am2.bosses.earth.EarthRules;
import am2.bosses.earth.EarthShow;
import am2.items.ItemsCommonProxy;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.init.Items;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** Each thing the Earth Guardian does to the ground and the air, as a picture that knows its own age. */
final class EarthScenes {
	private EarthScenes(){}

	private static double h(long seed, int a, int b){
		return GuardianShapes.hash(seed, a, b);
	}

	/** The slate it works with: greyer than the stone of its body, so that it is not taken for earth. */
	static GuardianRock.Look rock(World world, double x, double y, double z, int kind){
		GuardianRock.Look look = GuardianRock.stone(world, x, y, z, kind);
		look.r = 0.88F;
		look.g = 0.86F;
		look.b = 0.92F;
		return look;
	}

	/** Molten stone. It shines by itself. */
	static GuardianRock.Look molten(){
		GuardianRock.Look look = new GuardianRock.Look();
		look.block = net.minecraft.init.Blocks.lava;
		return look;
	}

	/** Twelve drawings a second. */
	private static long frame(){
		return (long)Math.floor(GuardianDraw.now() * 12.0D);
	}

	abstract static class Scene {
		double x, y, z, life;
		final double born = GuardianDraw.now();
		float[] tint = GuardianDraw.JADE;

		double age(){
			return GuardianDraw.now() - born;
		}

		/** Whether one has to see it to get out of the way: these are drawn even with the fewest particles. */
		boolean warns(){
			return false;
		}

		void tick(World world){}

		/** Blocks texture and light of the world, in a batch that is open. */
		void stones(Tessellator t, double[] cam){}

		/** Pictures of items, in a batch that is open. */
		void items(Tessellator t, double[] cam, double[][] view){}

		/** No texture, normal blending. */
		void marks(Tessellator t, double[] cam){}

		/** The seal's texture, as light. */
		void seals(Tessellator t, double[] cam){}

		/** No texture, as light. */
		void lights(Tessellator t, double[] cam, double[][] view){}

		/** Stars, in a batch that is open. */
		void stars(Tessellator t, double[] cam, double[][] view){}

		/** How dark it makes the screen. */
		double dark(){
			return 0;
		}
	}

	// ---------------------------------------------------------------- the ground

	/** Cracks that run out from a point, burn, and cool down. */
	static final class Cracks extends Scene {
		private final List<double[][]> lines = new ArrayList<double[][]>();
		private final double reach;

		Cracks(World world, int seed, double x, double y, double z, double reach, int count, float[] tint, double life){
			this.x = x;
			this.y = y;
			this.z = z;
			this.reach = reach;
			this.life = life;
			this.tint = tint;
			for (int i = 0; i < count; i++){
				double a = Math.PI * 2 * (i + 0.7D * h(seed, i, 0)) / count, far = reach * (0.6D + 0.4D * h(seed, i, 1));
				double[][] main = run(world, seed, i * 7, x, z, a, 0.2D, far, 0.09D + 0.013D * reach);
				lines.add(main);
				double[] fork = main[main.length / 2];
				lines.add(run(world, seed, i * 7 + 3, fork[0], fork[2], a + (h(seed, i, 2) > 0.5D ? 0.8D : -0.8D), far * 0.5D, far * 0.85D, (0.09D + 0.013D * reach) * 0.6D));
			}
		}

		/** Points of a crack: x, y, z, half width, how far from the middle. */
		private double[][] run(World world, long seed, int n, double x, double z, double a, double from, double to, double half){
			int steps = Math.max(3, (int)((to - from) / 0.55D));
			double[][] out = new double[steps + 1][];
			double step = (to - from) / steps, px = x, pz = z, turn = a;
			for (int i = 0; i <= steps; i++){
				double k = i / (double)steps;
				out[i] = new double[]{px, EarthShow.ground(world, px, y, pz, 2, 3) + 0.022D, pz, half * (1 - k) * (0.7D + 0.6D * h(seed, n, i)), from + step * i};
				turn = a + (h(seed, n + 1, i) - 0.5D) * 1.7D;
				px += Math.cos(turn) * step;
				pz += Math.sin(turn) * step;
			}
			return out;
		}

		private void strip(Tessellator t, double[][] line, double[] cam, double wide, double front){
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i < line.length; i++){
				double[] p = line[i], a = line[Math.max(0, i - 1)], b = line[Math.min(line.length - 1, i + 1)];
				if (p[4] > front) break;
				double dx = b[0] - a[0], dz = b[2] - a[2], length = Math.max(1.0E-4D, Math.hypot(dx, dz)), w = p[3] * wide * GuardianShapes.clamp((front - p[4]) * 1.5D);
				t.addVertex(p[0] - dz / length * w - cam[0], p[1] - cam[1], p[2] + dx / length * w - cam[2]);
				t.addVertex(p[0] + dz / length * w - cam[0], p[1] - cam[1], p[2] - dx / length * w - cam[2]);
			}
			t.draw();
		}

		private double front(){
			return reach * GuardianShapes.easeOut(age() / 0.35D) + 0.3D;
		}

		private double gone(){
			return GuardianShapes.smooth((age() / life - 0.75D) / 0.25D);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			GL11.glColor4f(0.05F, 0.03F, 0.03F, (float)(0.92D * (1 - gone())));
			for (double[][] line : lines) strip(t, line, cam, 1.0D, front());
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double heat = 1.0D - GuardianShapes.smooth((age() - 0.3D) / (life * 0.6D));
			if (heat <= 0) return;
			double[] up = {cam[0], cam[1] - 0.012D, cam[2]};
			GL11.glColor4f(tint[0], tint[1], tint[2], (float)(0.35D * heat));
			for (double[][] line : lines) strip(t, line, up, 2.6D, front());
			GL11.glColor4f(0.5F + 0.5F * tint[0], 0.5F + 0.5F * tint[1], 0.5F + 0.5F * tint[2], (float)(0.95D * heat));
			for (double[][] line : lines) strip(t, line, up, 0.55D, front());
		}
	}

	/** The ground around a blow stands up in slabs, leaning away from it, and sinks back. */
	static final class Slabs extends Scene {
		private final List<double[]> places = new ArrayList<double[]>();
		private final List<GuardianRock.Look> looks = new ArrayList<GuardianRock.Look>();

		Slabs(World world, int seed, double x, double y, double z, double reach){
			this.x = x;
			this.y = y;
			this.z = z;
			life = 1.1D + 0.2D * reach;
			int n = GuardianBits.many((int)(7 + reach * 3.6D));
			for (int i = 0; i < n; i++){
				double a = Math.PI * 2 * (i + 0.5D * h(seed, i, 0)) / n, r = reach * (0.72D + 0.4D * h(seed, i, 1)), px = x + Math.cos(a) * r, pz = z + Math.sin(a) * r;
				double g = EarthShow.ground(world, px, y, pz, 2, 3), s = (0.16D + 0.22D * h(seed, i, 2)) * (0.75D + 0.14D * reach);
				places.add(new double[]{px, g, pz, a, s, 30 + 28 * h(seed, i, 3), 0.05D * h(seed, i, 4) + r * 0.012D, h(seed, i, 5)});
				looks.add(GuardianRock.ground(world, px, g, pz));
			}
		}

		@Override
		void stones(Tessellator t, double[] cam){
			double age = age();
			for (int i = 0; i < places.size(); i++){
				double[] p = places.get(i);
				double k = GuardianShapes.hold((age - p[6]) / (life * (0.62D + 0.38D * p[7])), 0.07D, 0.34D);
				if (k <= 0) continue;
				double s = p[4];
				double[] m = GuardianShapes.at(p[0] - cam[0], p[1] - cam[1] - s * 1.7D + s * 2.0D * k, p[2] - cam[2]);
				// outward is +x after this turn; leaning is around z
				m = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.turned(m, 1, -Math.toDegrees(p[3])), 2, -p[5] * k), 1, p[7] * 40 - 20);
				GuardianRock.cube(t, m, s, s * 1.25D, s * 1.15D, looks.get(i), true);
			}
		}
	}

	/** The ring that hurts: the ground itself rises as it passes. */
	static final class Wave extends Scene {
		@Override
		boolean warns(){
			return true;
		}

		private final double reach;
		private World world;

		Wave(double x, double y, double z, double reach, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.reach = reach;
			this.tint = tint;
			life = (reach - EarthRules.WAVE_START) / EarthRules.WAVE_SPEED / 20.0D + 0.35D;
		}

		private double front(){
			return EarthRules.wave(age() * 20.0D);
		}

		private double strength(){
			return 1.0D - GuardianShapes.smooth((front() - reach + 1.0D) / 1.5D);
		}

		@Override
		void tick(World world){
			this.world = world;
			double r = front(), power = strength();
			if (power <= 0) return;
			for (int i = GuardianBits.many((int)(4 + r)); i > 0; i--){
				double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, px = x + Math.cos(a) * r, pz = z + Math.sin(a) * r, g = EarthShow.ground(world, px, y, pz, 3, 4);
				GuardianBits.dust(px, g + 0.2D, pz, Math.cos(a) * 3, 0.8D, Math.sin(a) * 3, 0.55D, 0.55D, GuardianBits.dust(GuardianRock.ground(world, px, g, pz)));
				if (i % 2 == 0) GuardianBits.streak(px, g + 0.4D, pz, Math.cos(a) * 5, 4 + GuardianBits.jitter(2), Math.sin(a) * 5, 0.4D, 0.05D, tint);
			}
		}

		@Override
		void stones(Tessellator t, double[] cam){
			if (world == null) return;
			double r = front(), power = strength();
			int most = (int)Math.ceil(r + 1.6D);
			if (power <= 0) return;
			int cx = MathHelper.floor_double(x), cz = MathHelper.floor_double(z);
			boolean few = AMCore.config.LowGFX();
			for (int i = -most; i <= most; i++) for (int j = -most; j <= most; j++){
				double px = cx + i + 0.5D, pz = cz + j + 0.5D, d = Math.hypot(px - x, pz - z), off = (r - d) / 1.35D;
				if (off <= -0.35D || off >= 1.0D || few && (i + j & 1) == 0) continue;
				double lift = 0.95D * power * Math.sin(Math.PI * GuardianShapes.clamp((off + 0.35D) / 1.35D)) * (0.7D + 0.5D * h(77, cx + i, cz + j));
				double g = EarthShow.ground(world, px, y, pz, 3, 4), a = Math.atan2(pz - z, px - x);
				double[] m = GuardianShapes.at(px - cam[0], g - cam[1] - 0.52D + lift, pz - cam[2]);
				m = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.turned(m, 1, -Math.toDegrees(a)), 2, -20 * lift), 1, Math.toDegrees(a));
				GuardianRock.cube(t, m, 0.48D, 0.5D, 0.48D, GuardianRock.ground(world, px, g, pz), false);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double r = front(), power = strength();
			if (power <= 0) return;
			GuardianDraw.wall(t, x - cam[0], y + 0.05D - cam[1], z - cam[2], r + 0.35D, r + 0.8D, 1.3D * power, tint, 0.25D, 0.55D * power, frame());
			GuardianDraw.ring(t, x - cam[0], y + 0.06D - cam[1], z - cam[2], Math.max(0, r - 2.2D), r + 0.4D, tint, 0.1D, 0, 0.45D * power);
		}
	}

	/** The flash, the rings and the dome of a blow. */
	static final class Blow extends Scene {
		private final double power;

		Blow(double x, double y, double z, double power, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.power = power;
			this.tint = tint;
			life = 0.35D + 0.35D * power;
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / life, out = GuardianShapes.easeOut(k), left = 1 - k, r = (1.5D + 8.5D * power) * out;
			double cx = x - cam[0], cy = y + 0.10D - cam[1], cz = z - cam[2];
			GuardianDraw.ring(t, cx, cy, cz, r * 0.80D, r, tint, 0.6D, 0, 0.95D * left);
			GuardianDraw.ring(t, cx, cy, cz, r, r * 1.10D, tint, 0.2D, 0.95D * left, 0);
			if (power > 0.35D){
				GuardianDraw.wall(t, cx, cy, cz, r * 0.42D, r * 0.62D, (2.5D + 7.0D * power) * out, tint, 0.35D, 0.75D * left * left, frame());
				// the column that goes up
				double w = (0.35D + 0.9D * power) * left;
				double[][] rings = {{w, 0.9D}, {w * 0.45D, 1.0D}};
				for (int i = 0; i < 2; i++){
					t.startDrawingQuads();
					GuardianDraw.colour(t, tint, i == 0 ? 0.15D : 0.9D, rings[i][1] * left);
					GuardianDraw.line(t, new double[]{cx, cy, cz}, new double[]{cx, cy + (7 + 15 * power) * out, cz}, rings[i][0], 0);
					t.draw();
				}
			}
			// straight rays, like the ones drawn around a blow
			t.startDrawingQuads();
			int n = (int)(8 + 10 * power);
			long f = (long)(born * 1000);
			for (int i = 0; i < n; i++){
				double a = Math.PI * 2 * (i + h(f, i, 0)) / n, up = 0.15D + 0.9D * h(f, i, 1), far = (2.5D + 6.5D * power) * (0.5D + 0.5D * h(f, i, 2)), dx = Math.cos(a) * Math.cos(up), dz = Math.sin(a) * Math.cos(up), dy = Math.sin(up);
				double from = far * GuardianShapes.easeOut(k * 0.9D), to = far * GuardianShapes.easeOut(k * 1.6D + 0.2D);
				GuardianDraw.colour(t, tint, 0.7D, left);
				GuardianDraw.line(t, new double[]{cx + dx * from, cy + dy * from, cz + dz * from}, new double[]{cx + dx * to, cy + dy * to, cz + dz * to}, 0.09D * (0.5D + power), 0);
			}
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double k = age() / 0.22D;
			if (k >= 1) return;
			GuardianDraw.colour(t, tint, 0.8D, 1 - k * k);
			GuardianDraw.sprite(t, view, x - cam[0], y + 0.8D - cam[1], z - cam[2], (2.0D + 7.0D * power) * (0.5D + 0.5D * GuardianShapes.easeOut(k * 2)), 0.4D * k);
		}
	}

	/** Stone spikes that come up one after another along a line. */
	static final class Fissure extends Scene {
		@Override
		boolean warns(){
			return true;
		}

		private final double dx, dz, wait;
		private final List<double[]> spikes = new ArrayList<double[]>();
		private final List<GuardianRock.Look> looks = new ArrayList<GuardianRock.Look>();
		private final double[][] path;
		private int next;
		/** A wall of magic stopped it here. */
		private double end = 99;

		Fissure(World world, int seed, double x, double y, double z, double dx, double dz, double wait, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.dx = dx;
			this.dz = dz;
			this.wait = wait;
			this.tint = tint;
			life = wait + EarthRules.fissure(EarthRules.FISSURE_LENGTH) / 20.0D + 1.9D;
			int steps = (int)(EarthRules.FISSURE_LENGTH / 0.6D);
			path = new double[steps + 1][];
			for (int i = 0; i <= steps; i++){
				double d = i * 0.6D, side = (h(seed, i, 0) - 0.5D) * 0.9D * Math.min(1, d / 2), px = x + dx * d - dz * side, pz = z + dz * d + dx * side;
				path[i] = new double[]{px, EarthShow.ground(world, px, y, pz, 3, 5) + 0.024D, pz, d};
			}
			for (double d = 0.8D; d < EarthRules.FISSURE_LENGTH; d += 0.52D){
				int i = spikes.size();
				double side = (h(seed, i, 1) - 0.5D) * 1.9D, px = x + dx * d - dz * side, pz = z + dz * d + dx * side, g = EarthShow.ground(world, px, y, pz, 3, 5);
				double tall = (1.0D + 1.6D * h(seed, i, 2)) * (1.0D + 0.012D * d) * (i % 4 == 0 ? 1.4D : 1.0D);
				spikes.add(new double[]{px, g, pz, d, tall, 0.26D + 0.12D * tall, side, h(seed, i, 3), h(seed, i, 4)});
				looks.add(rock(world, px, g, pz, i));
			}
		}

		void stop(double px, double pz, double ax, double az, double at){
			if (Math.hypot(px - x, pz - z) < 0.5D && Math.abs(ax - dx) + Math.abs(az - dz) < 0.02D) end = at;
		}

		private double up(double d){
			return wait + EarthRules.fissure(d) / 20.0D;
		}

		@Override
		void tick(World world){
			while (next < spikes.size() && age() >= up(spikes.get(next)[3])){
				double[] s = spikes.get(next);
				if (s[3] > end){
					next++;
					continue;
				}
				GuardianRock.Look look = GuardianRock.ground(world, s[0], s[1], s[2]);
				if (next % 2 == 0) GuardianBits.dust(s[0], s[1] + 0.3D, s[2], -dz * s[6] * 3, 1.2D, dx * s[6] * 3, 0.8D, 0.85D, GuardianBits.dust(look));
				for (int i = GuardianBits.many(3); i > 0; i--) GuardianBits.chip(world, look, s[0], s[1] + 0.4D, s[2], GuardianBits.jitter(3.5D), 5 + GuardianBits.jitter(3), GuardianBits.jitter(3.5D), 1.4D, 0.13D);
				for (int i = GuardianBits.many(2); i > 0; i--) GuardianBits.streak(s[0], s[1] + 0.4D, s[2], GuardianBits.jitter(3), 7 + GuardianBits.jitter(3), GuardianBits.jitter(3), 0.5D, 0.05D, i % 2 == 0 ? tint : GuardianDraw.GOLD);
				next++;
			}
		}

		@Override
		void stones(Tessellator t, double[] cam){
			double age = age();
			for (int i = 0; i < spikes.size(); i++){
				double[] s = spikes.get(i);
				if (s[3] > end) continue;
				double since = age - up(s[3]) + 0.05D, k = since <= 0 ? 0 : since < 0.17D ? GuardianShapes.overshoot(since / 0.17D) : 1 - GuardianShapes.easeIn((since - 0.95D) / 0.40D);
				if (k <= 0.01D) continue;
				double[] m = GuardianShapes.at(s[0] - cam[0], s[1] - cam[1] - 0.1D - s[4] * (1 - k), s[2] - cam[2]);
				// they lean the way the crack runs, and away from its middle
				m = GuardianShapes.turned(m, 1, Math.toDegrees(Math.atan2(dx, dz)));
				m = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.turned(m, 0, 16 + 16 * s[7]), 2, s[6] * 17), 1, s[8] * 90);
				GuardianRock.spike(t, m, s[5], s[4], (s[7] - 0.5D) * 0.3D * s[4], looks.get(i), true);
			}
		}

		private double back(){
			return (age() - up(0) - 0.7D) * 20 * EarthRules.FISSURE_SPEED;
		}

		/** The ground that will break: straight, as wide as what hurts, with arrows that run the way it goes. */
		private void lane(Tessellator t, double[] cam){
			double front = EarthRules.FISSURE_LENGTH * GuardianShapes.easeOut(age() / wait), half = EarthRules.FISSURE_WIDTH, flow = age() * 14.0D;
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (double[] p : path){
				if (p[3] > front) break;
				double px = x + dx * p[3], pz = z + dz * p[3];
				GuardianDraw.colour(t, GuardianDraw.DANGER, 0, 0.36D);
				t.addVertex(px - dz * half - cam[0], p[1] + 0.008D - cam[1], pz + dx * half - cam[2]);
				t.addVertex(px + dz * half - cam[0], p[1] + 0.008D - cam[1], pz - dx * half - cam[2]);
			}
			t.draw();
			t.startDrawingQuads();
			GuardianDraw.colour(t, GuardianDraw.DANGER, 0.45D, 0.9D);
			for (int i = 0; i + 1 < path.length && path[i + 1][3] <= front; i++) for (int e = -1; e <= 1; e += 2){
				double a = path[i][3], b = path[i + 1][3], out = half * e, in = (half - 0.09D) * e;
				edge(t, cam, a, out, path[i][1]);
				edge(t, cam, a, in, path[i][1]);
				edge(t, cam, b, in, path[i + 1][1]);
				edge(t, cam, b, out, path[i + 1][1]);
			}
			for (double d = flow % 2.4D; d < front - 0.6D; d += 2.4D) for (int e = -1; e <= 1; e += 2){
				double g = path[Math.min(path.length - 1, (int)(d / 0.6D))][1];
				edge(t, cam, d, half * 0.72D * e, g);
				edge(t, cam, d + 0.34D, half * 0.72D * e, g);
				edge(t, cam, d + 0.98D, 0, g);
				edge(t, cam, d + 0.64D, 0, g);
			}
			t.draw();
		}

		private void edge(Tessellator t, double[] cam, double along, double side, double ground){
			t.addVertex(x + dx * along - dz * side - cam[0], ground + 0.012D - cam[1], z + dz * along + dx * side - cam[2]);
		}

		/** Light that stands out of the open crack, taller where the stone is about to come. */
		private void curtain(Tessellator t, double[] cam){
			double back = back(), front = (age() - wait) * 20 * EarthRules.FISSURE_SPEED * 2.2D, blow = (age() - up(0)) * 20 * EarthRules.FISSURE_SPEED;
			long f = frame();
			for (int layer = 0; layer < 2; layer++){
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int i = 0; i < path.length; i++){
					double[] p = path[i];
					if (p[3] > front || p[3] < back || p[3] > end) continue;
					double near = Math.max(0, 1 - Math.abs(p[3] - blow - 1.5D) / 4.0D), tall = (0.35D + 0.9D * h(f, i, layer) + 2.6D * near * near) * (layer == 0 ? 1 : 0.5D) * GuardianShapes.clamp((p[3] - back) / 3);
					GuardianDraw.colour(t, layer == 0 ? tint : GuardianDraw.GOLD, layer * 0.4D, 0.6D);
					t.addVertex(p[0] - cam[0], p[1] - cam[1], p[2] - cam[2]);
					GuardianDraw.colour(t, tint, 0, 0);
					t.addVertex(p[0] - cam[0] + dz * 0.2D * (h(f, i, 7) - 0.5D), p[1] + tall - cam[1], p[2] - cam[2] - dx * 0.2D * (h(f, i, 7) - 0.5D));
				}
				t.draw();
			}
		}

		/** Each spike comes out with a flash at its foot. */
		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			for (int i = 0; i < spikes.size(); i += 2){
				double[] s = spikes.get(i);
				double k = (age() - up(s[3]) + 0.05D) / 0.22D;
				if (k <= 0 || k >= 1 || s[3] > end) continue;
				GuardianDraw.colour(t, tint, 0.5D, 1 - k);
				GuardianDraw.sprite(t, view, s[0] - cam[0], s[1] + 0.5D - cam[1], s[2] - cam[2], 1.9D * (0.4D + 0.6D * GuardianShapes.easeOut(k * 2)), i + k);
			}
		}

		private void strip(Tessellator t, double[] cam, double half, double lift){
			double age = age(), front = age < wait ? EarthRules.FISSURE_LENGTH * GuardianShapes.easeOut(age / wait) : 99, back = back();
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i < path.length; i++){
				double[] p = path[i], a = path[Math.max(0, i - 1)], b = path[Math.min(path.length - 1, i + 1)];
				if (p[3] > front || p[3] < back || p[3] > end) continue;
				double ux = b[0] - a[0], uz = b[2] - a[2], length = Math.max(1.0E-4D, Math.hypot(ux, uz)), w = half * Math.min(1, (EarthRules.FISSURE_LENGTH - p[3]) / 3 + 0.1D) * GuardianShapes.clamp(front - p[3]) * GuardianShapes.clamp((p[3] - back) / 3);
				t.addVertex(p[0] - uz / length * w - cam[0], p[1] + lift - cam[1], p[2] + ux / length * w - cam[2]);
				t.addVertex(p[0] + uz / length * w - cam[0], p[1] + lift - cam[1], p[2] - ux / length * w - cam[2]);
			}
			t.draw();
		}

		@Override
		void marks(Tessellator t, double[] cam){
			GL11.glColor4f(0.05F, 0.03F, 0.03F, 0.95F);
			strip(t, cam, age() < wait ? 0.10D : 0.30D, 0);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			// the warning is the colour of danger; once it breaks, of its power
			if (age() < wait){
				GuardianDraw.normal();
				lane(t, cam);
				GuardianDraw.additive();
				return;
			}
			GL11.glColor4f(tint[0], tint[1], tint[2], 0.30F);
			strip(t, cam, 0.62D, 0.008D);
			GL11.glColor4f(0.45F + 0.55F * tint[0], 0.45F + 0.55F * tint[1], 0.45F + 0.55F * tint[2], 0.95F);
			strip(t, cam, 0.13D, 0.012D);
			curtain(t, cam);
		}
	}

	// ---------------------------------------------------------------- warnings

	/** Where something will land: a red seal that fills up. When it is full, it lands. */
	static final class Aim extends Scene {
		@Override
		boolean warns(){
			return true;
		}

		private final double r;

		Aim(double x, double y, double z, double r, double life){
			this.x = x;
			this.y = y;
			this.z = z;
			this.r = r;
			this.life = life;
			tint = GuardianDraw.DANGER;
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double k = age() / life, size = r * (1.35D - 0.35D * GuardianShapes.easeOut(k * 5));
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.15D, 0.95D * GuardianShapes.clamp(k * 8));
			GuardianDraw.flat(t, x - cam[0], y + 0.05D - cam[1], z - cam[2], size, age() * (1.2D + 2.5D * k));
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = GuardianShapes.clamp(age() / life), cx = x - cam[0], cy = y + 0.04D - cam[1], cz = z - cam[2];
			GuardianDraw.ring(t, cx, cy, cz, 0, r * k, tint, 0, 0.16D, 0.42D);
			GuardianDraw.ring(t, cx, cy + 0.01D, cz, r * 0.96D, r, tint, 0.4D, 0.9D, 0.9D);
			GuardianDraw.wall(t, cx, cy, cz, r, r * 1.02D, 0.5D + 0.9D * k, tint, 0.1D, 0.40D, frame());
		}
	}

	// ---------------------------------------------------------------- stones that fly

	/** The jump: dust as it leaves, a hot tail as it falls. */
	static final class Leap extends Scene {
		@Override
		boolean warns(){
			return true;
		}

		final int boss;
		final double[] from, to;
		final double height;

		Leap(int boss, double[] from, double[] to, double height, float[] tint){
			this.boss = boss;
			this.from = from;
			this.to = to;
			this.height = height;
			this.tint = tint;
			x = to[0];
			y = to[1];
			z = to[2];
			life = 2.6D;
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double tick = EarthRules.LEAP_JUMP + age() * 20.0D, fall = (tick - EarthRules.LEAP_FALL) / (EarthRules.LEAP_LAND - EarthRules.LEAP_FALL);
			if (fall < 0 || tick > EarthRules.LEAP_LAND + 4) return;
			double left = 1 - GuardianShapes.clamp((tick - EarthRules.LEAP_LAND) / 4.0D);
			double[] at = EarthRules.leap(tick, from, to, height), top = EarthRules.leap(EarthRules.LEAP_FALL, from, to, height);
			long f = frame();
			// painted, not added: fire added to a blue sky turns pink
			GuardianDraw.normal();
			t.startDrawingQuads();
			for (int i = 0; i < 26; i++){
				double a = Math.PI * 2 * h(f, i, 0), r = 0.4D + 1.9D * h(f, i, 1), tall = (top[1] + 5 - at[1]) * (0.35D + 0.75D * h(f, i, 2));
				double[] foot = {at[0] + Math.cos(a) * r - cam[0], at[1] + 0.8D + 2.2D * h(f, i, 3) - cam[1], at[2] + Math.sin(a) * r - cam[2]};
				GuardianDraw.colour(t, i % 4 == 0 ? GuardianDraw.GOLD : tint, 0.25D + 0.5D * h(f, i, 4), 0.55D * left);
				GuardianDraw.line(t, foot, new double[]{foot[0], foot[1] + tall, foot[2]}, (0.10D + 0.22D * h(f, i, 5)) * left, 0);
			}
			t.draw();
			GuardianDraw.additive();
			// the air pushed out of its way
			GL11.glPushMatrix();
			GuardianDraw.wall(t, at[0] - cam[0], at[1] - 0.6D - cam[1], at[2] - cam[2], 1.4D, 2.6D, 6.5D, tint, 0.3D, 0.55D * left, f);
			GL11.glPopMatrix();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			// a glint on its fist while it hangs in the air
			double tick = EarthRules.LEAP_JUMP + age() * 20.0D, k = (tick - 28) / 8.0D;
			if (k <= 0 || k >= 1) return;
			double[] at = EarthRules.leap(tick, from, to, height);
			GuardianDraw.colour(t, tint, 0.75D, 1);
			GuardianDraw.sprite(t, view, at[0] - cam[0], at[1] + 5.2D - cam[1], at[2] - cam[2], 3.8D * Math.sin(Math.PI * k), k * 1.6D);
		}
	}

	/** Nine standing stones torn out of the ground circle it, each until its turn to be thrown. */
	static final class Monoliths extends Scene {
		@Override
		boolean warns(){
			return true;
		}

		private final int boss, seed;
		private boolean stopped;

		Monoliths(int boss, int seed, double x, double y, double z, float[] tint){
			this.boss = boss;
			this.seed = seed;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			life = (EarthRules.RAIN_FIRST - 4 + EarthRules.RAIN_COUNT * EarthRules.RAIN_EVERY) / 20.0D;
		}

		@Override
		void tick(World world){
			if (age() > 0.3D && !EarthEffects.doing(boss, BossActions.ROCK_RAIN)) stopped = true;
			if (stopped || age() > 0.7D) return;
			for (int i = 0; i < EarthRules.RAIN_COUNT; i++){
				double a = i * Math.PI * 2 / EarthRules.RAIN_COUNT, px = x + Math.cos(a) * 4, pz = z + Math.sin(a) * 4, g = EarthShow.ground(world, px, y, pz, 2, 4);
				if (i % 3 == (int)(age() * 20) % 3) GuardianBits.dust(px, g + 0.3D, pz, Math.cos(a) * 2, 1, Math.sin(a) * 2, 0.7D, 0.8D, GuardianBits.dust(GuardianRock.ground(world, px, g, pz)));
			}
		}

		private double[] place(int i, double tick, double[] cam){
			double left = EarthRules.RAIN_FIRST + i * EarthRules.RAIN_EVERY - 4 - tick;
			if (left <= 0) return null;
			double a = i * Math.PI * 2 / EarthRules.RAIN_COUNT, k = GuardianShapes.overshoot((tick - i * 0.5D) / 20.0D);
			return new double[]{x + Math.cos(a) * 4 - cam[0], y - 2.2D + 8.2D * k + 0.15D * Math.sin(tick * 0.2D + i) - cam[1], z + Math.sin(a) * 4 - cam[2], left};
		}

		@Override
		void stones(Tessellator t, double[] cam){
			if (stopped) return;
			double tick = age() * 20;
			net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
			for (int i = 0; i < EarthRules.RAIN_COUNT; i++){
				double[] p = place(i, tick, cam);
				if (p != null) GuardianRock.boulder(t, GuardianShapes.turned(GuardianShapes.at(p[0], p[1], p[2]), 1, tick * 5 + i * 40), 0.62D, 1.9D, seed + i, rock(mc.theWorld, x, y + 4, z, 1));
			}
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			// each one lights up just before it goes
			for (int i = 0; i < EarthRules.RAIN_COUNT && !stopped; i++){
				double[] p = place(i, age() * 20, cam);
				if (p == null || p[3] > 5) continue;
				GuardianDraw.colour(t, tint, 0.5D, 1 - p[3] / 5);
				GuardianDraw.sprite(t, view, p[0], p[1], p[2], 2.6D, 0);
			}
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double k = stopped ? 0 : GuardianShapes.hold(age() / life, 0.12D, 0.15D);
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.2D, 0.8D * GuardianShapes.clamp(k));
			GuardianDraw.flat(t, x - cam[0], y + 0.05D - cam[1], z - cam[2], 5.4D * k, -age() * 0.9D);
			t.draw();
		}
	}

	/** One of them on its way: up and over, then down, with a trail. */
	static final class Falling extends Scene {
		@Override
		boolean warns(){
			return true;
		}

		private final double[] from, to;
		private final int seed;

		Falling(int seed, double[] from, double[] to, double life, float[] tint){
			this.seed = seed;
			this.from = from;
			this.to = to;
			this.life = life;
			this.tint = tint;
			x = to[0];
			y = to[1];
			z = to[2];
		}

		private double[] at(double k){
			return EarthRules.arc(GuardianShapes.lerp(k, k * k, 0.6D), from, to, 7.0D);
		}

		@Override
		void stones(Tessellator t, double[] cam){
			double k = Math.min(1, age() / life);
			double[] p = at(k), q = at(k + 0.03D);
			double pitch = Math.toDegrees(Math.atan2(Math.hypot(q[0] - p[0], q[2] - p[2]), q[1] - p[1])), yaw = Math.toDegrees(Math.atan2(q[0] - p[0], q[2] - p[2]));
			double[] m = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(p[0] - cam[0], p[1] - cam[1], p[2] - cam[2]), 1, yaw), 0, pitch), 1, age() * 500);
			GuardianRock.boulder(t, m, 0.62D, 1.9D, seed, rock(net.minecraft.client.Minecraft.getMinecraft().theWorld, p[0], p[1], p[2], 1));
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = Math.min(1, age() / life);
			GuardianDraw.normal();
			t.startDrawingQuads();
			for (int layer = 0; layer < 2; layer++){
				double[] before = null;
				for (int i = 0; i <= 9; i++){
					double[] p = at(Math.max(0, k - 0.24D * i / 9));
					double[] now = {p[0] - cam[0], p[1] - cam[1], p[2] - cam[2]};
					double w = (layer == 0 ? 0.75D : 0.30D) * (1 - i / 9.0D);
					GuardianDraw.colour(t, layer == 0 ? tint : GuardianDraw.GOLD, layer * 0.3D, 0.85D * (1 - i / 10.0D));
					if (before != null) GuardianDraw.line(t, before, now, (layer == 0 ? 0.75D : 0.30D) * (1 - (i - 1) / 9.0D), w);
					before = now;
				}
			}
			t.draw();
			GuardianDraw.additive();
		}
	}

	/** The boulder it throws: straight and tumbling, with streaks of air behind it, until the server says that it broke. */
	static final class Boulder extends Scene {
		@Override
		boolean warns(){
			return true;
		}

		private final int boss, seed;
		private final double[] from, to;

		Boulder(int boss, int seed, double[] from, double[] to, double life, float[] tint){
			this.boss = boss;
			this.seed = seed;
			this.from = from;
			this.to = to;
			this.life = life;
			this.tint = tint;
			x = from[0];
			y = from[1];
			z = from[2];
		}

		private double[] at(double age){
			return EarthRules.arc(age / life, from, to, 0);
		}

		void broken(int by, double px, double py, double pz){
			double[] p = at(age());
			if (by == boss && (p[0] - px) * (p[0] - px) + (p[1] - py) * (p[1] - py) + (p[2] - pz) * (p[2] - pz) < 36.0D) life = -1;
		}

		@Override
		void stones(Tessellator t, double[] cam){
			if (age() > life) return;
			double[] p = at(age());
			GuardianRock.boulder(t, GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(p[0] - cam[0], p[1] - cam[1], p[2] - cam[2]), 1, age() * 180), 0, age() * 620), 1.0D, 1.0D, seed, rock(net.minecraft.client.Minecraft.getMinecraft().theWorld, p[0], p[1], p[2], 1));
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			if (age() > life) return;
			double[] p = at(age()), back = GuardianShapes.unit(new double[]{from[0] - to[0], from[1] - to[1], from[2] - to[2]});
			long f = frame();
			t.startDrawingQuads();
			for (int i = 0; i < 16; i++){
				double ox = (h(f, i, 0) - 0.5D) * 1.9D, oy = (h(f, i, 1) - 0.5D) * 1.9D, oz = (h(f, i, 2) - 0.5D) * 1.9D, far = Math.min(age() * 30.0D, 2.5D + 5.0D * h(f, i, 3));
				double[] a = {p[0] + ox - cam[0], p[1] + oy - cam[1], p[2] + oz - cam[2]};
				GuardianDraw.beam(t, a, new double[]{a[0] + back[0] * far, a[1] + back[1] * far, a[2] + back[2] * far}, 0.09D, 0.02D, tint, 0.5D, 0.8D);
			}
			t.draw();
		}
	}

	/**
	 * The last blow: stones from all around gather over its head into a small mountain with fire inside, the day goes
	 * dark, and it comes down.
	 */
	static final class Judgement extends Scene {
		@Override
		boolean warns(){
			return true;
		}

		final int boss;
		private static final int STONES = 96;
		private static final double UP = 11.4D, SIZE = 3.8D;
		private final int seed;
		private final GuardianRock.Look[] looks = new GuardianRock.Look[2];
		private final GuardianRock.Look molten = molten();
		private double[] target;
		private double thrownAt = -1, flight = 1;
		private boolean over;

		Judgement(World world, int boss, int seed, double x, double y, double z){
			this.boss = boss;
			this.seed = seed;
			this.x = x;
			this.y = y;
			this.z = z;
			tint = GuardianDraw.EMBER;
			life = (EarthRules.JUDGE_THROW + 10) / 20.0D;
			for (int i = 0; i < 2; i++) looks[i] = rock(world, x, y + 3, z, i);
		}

		void thrown(double[] to, double ticks){
			target = to;
			thrownAt = age();
			flight = ticks;
			life = thrownAt + ticks;
		}

		void shatter(World world){
			if (over) return;
			over = true;
			life = age();
			double[] c = centre();
			// the pieces that fall are cold
			for (int i = 0; i < 2; i++) looks[i] = rock(world, c[0], c[1], c[2], i);
			for (int i = GuardianBits.many(120); i > 0; i--){
				double[] d = GuardianShapes.unit(new double[]{GuardianBits.jitter(1), GuardianBits.jitter(1), GuardianBits.jitter(1)});
				double v = 4 + 7 * GuardianBits.RANDOM.nextDouble();
				GuardianBits.chip(world, i % 5 == 0 ? molten : looks[i % 2], c[0] + d[0] * 2, c[1] + d[1] * 2, c[2] + d[2] * 2, d[0] * v, d[1] * v + 3, d[2] * v, 2.6D, 0.34D);
				if (i % 2 == 0) GuardianBits.streak(c[0], c[1], c[2], d[0] * v * 2.6D, d[1] * v * 2.6D, d[2] * v * 2.6D, 0.8D, 0.09D, GuardianDraw.EMBER);
				if (i % 3 == 0) GuardianBits.dust(c[0] + d[0] * 2, c[1] + d[1] * 2, c[2] + d[2] * 2, d[0] * v, d[1] * v, d[2] * v, 1.1D, 1.5D, GuardianBits.dust(looks[0]));
			}
			EarthEffects.add(new Shout(c[0], c[1], c[2], GuardianDraw.GOLD, 0.9D));
		}

		private double[] centre(){
			if (target == null || thrownAt < 0) return new double[]{x, y + UP, z};
			double k = GuardianShapes.clamp((age() - thrownAt) / flight);
			return EarthRules.arc(k * (0.45D + 0.55D * k), new double[]{x, y + UP, z}, new double[]{target[0], target[1] + 1.2D, target[2]}, 1.5D);
		}

		/** The stones glow more and more, as if they were about to melt. */
		private void hot(){
			double k = Math.min(1, 0.25D + grown()) * (0.85D + 0.15D * Math.sin(age() * 9));
			for (GuardianRock.Look look : looks){
				look.r = (float)GuardianShapes.lerp(0.88D, 1.0D, k);
				look.g = (float)GuardianShapes.lerp(0.86D, 0.62D, k);
				look.b = (float)GuardianShapes.lerp(0.92D, 0.48D, k);
				look.light = look.light & 0xFFFF0000 | Math.max(look.light & 0xFFFF, (int)(15 * k) << 4);
			}
		}

		/** 0..1 of the stones are in their place. */
		private double grown(){
			return GuardianShapes.clamp((age() - 0.5D) / 3.4D);
		}

		@Override
		void tick(World world){
			if (thrownAt < 0 && age() > 0.4D && !EarthEffects.doing(boss, BossActions.JUDGEMENT)) shatter(world);
			if (over || thrownAt >= 0) return;
			double[] c = centre();
			for (int i = GuardianBits.many(4); i > 0; i--) GuardianBits.inward(c[0], c[1], c[2], 8, 0.5D, 0.06D, i % 2 == 0 ? GuardianDraw.GOLD : tint);
			for (int i = GuardianBits.many(3); i > 0; i--){
				double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, r = 3 + 8 * GuardianBits.RANDOM.nextDouble(), px = x + Math.cos(a) * r, pz = z + Math.sin(a) * r;
				GuardianBits.mote(px, EarthShow.ground(world, px, y, pz, 3, 4) + 0.1D, pz, 0, 3 + 2 * GuardianBits.RANDOM.nextDouble(), 0, 1.4D, 0.07D, tint);
			}
		}

		@Override
		void stones(Tessellator t, double[] cam){
			if (over) return;
			hot();
			double age = age(), squeeze = thrownAt < 0 ? 0.05D * Math.sin(age * 30) * grown() : 0;
			double[] c = centre();
			double[] whole = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(c[0] - cam[0], c[1] - cam[1], c[2] - cam[2]), 1, age * 26), 0, thrownAt < 0 ? 8 : 8 + (age - thrownAt) * 260);
			int n = AMCore.config.LowGFX() ? STONES / 2 : STONES;
			for (int i = 0; i < n; i++){
				// spread evenly on a ball, the first ones deeper inside
				double k = (i + 0.5D) / n, up = 1 - 2 * ((i * 0.7548776662D) % 1.0D), round = Math.sqrt(1 - up * up), a = i * 2.399963D, r = SIZE * (0.35D + 0.65D * Math.sqrt(k)) * (0.9D + 0.2D * h(seed, i, 0)) * (1 + squeeze);
				double start = 0.45D + 3.0D * k, fly = GuardianShapes.clamp((age - start) / 0.65D), in = GuardianShapes.easeIn(fly);
				if (fly <= 0) continue;
				double s = (0.66D + 0.46D * h(seed, i, 1)) * (AMCore.config.LowGFX() ? 1.35D : 1);
				double[] m = GuardianShapes.moved(whole, Math.cos(a) * round * r, up * r, Math.sin(a) * round * r);
				if (in < 1){
					double b = h(seed, i, 2) * Math.PI * 2, far = 4 + 7 * h(seed, i, 3), gx = x + Math.cos(b) * far - cam[0], gz = z + Math.sin(b) * far - cam[2], gy = y - 0.6D - cam[1] + 3.0D * GuardianShapes.easeOut(fly * 1.6D);
					m[3] = GuardianShapes.lerp(gx, m[3], in);
					m[7] = GuardianShapes.lerp(gy, m[7], in);
					m[11] = GuardianShapes.lerp(gz, m[11], in);
					// small on their way, and never in the viewer's face
					if (m[3] * m[3] + m[7] * m[7] + m[11] * m[11] < 12.0D) continue;
					s *= 0.5D + 0.5D * in;
				}
				m = GuardianShapes.turned(GuardianShapes.turned(m, 1, h(seed, i, 4) * 90 + (1 - in) * 400), 0, h(seed, i, 5) * 90 + (1 - in) * 300);
				GuardianRock.cube(t, m, s, s * 0.9D, s, i % 5 == 1 ? molten : looks[i % 2], true);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			if (over) return;
			double[] c = centre();
			double cx = c[0] - cam[0], cy = c[1] - cam[1], cz = c[2] - cam[2], g = grown();
			long f = frame();
			GuardianDraw.normal();
			// flames that lick around it, long behind it once it falls
			double[] back = {0, 1, 0};
			if (thrownAt >= 0 && target != null) back = GuardianShapes.unit(new double[]{x - target[0], y + UP - target[1], z - target[2]});
			t.startDrawingQuads();
			int n = AMCore.config.LowGFX() ? 14 : 34;
			for (int i = 0; i < n; i++){
				double a = Math.PI * 2 * (i + h(f, i, 0)) / n, r = SIZE * (0.55D + 0.5D * g), sx = view[0][0] * Math.cos(a) + view[1][0] * Math.sin(a), sy = view[0][1] * Math.cos(a) + view[1][1] * Math.sin(a), sz = view[0][2] * Math.cos(a) + view[1][2] * Math.sin(a);
				double tall = (0.8D + 1.6D * h(f, i, 1)) * g * (thrownAt < 0 ? 1 : 3.4D);
				double[] way = GuardianShapes.unit(new double[]{sx + back[0] * (thrownAt < 0 ? 0.5D : 2.2D), sy + back[1] * (thrownAt < 0 ? 0.5D : 2.2D), sz + back[2] * (thrownAt < 0 ? 0.5D : 2.2D)});
				double[] foot = {cx + sx * r * 0.85D, cy + sy * r * 0.85D, cz + sz * r * 0.85D}, side = GuardianShapes.unit(GuardianShapes.cross(way, foot));
				GuardianDraw.colour(t, i % 3 == 0 ? GuardianDraw.GOLD : tint, 0.1D, 0.72D * g);
				GuardianDraw.flame(t, foot, side, way, 0.62D, tall, (h(f, i, 2) - 0.5D) * 0.9D);
			}
			t.draw();
			GuardianDraw.additive();
			t.startDrawingQuads();
			if (thrownAt < 0){
				// threads of light from the ground to it
				for (int i = 0; i < 12; i++){
					double a = Math.PI * 2 * h(f / 2, i, 3), r = 3 + 9 * h(f / 2, i, 4);
					GuardianDraw.colour(t, tint, 0.4D, 0.5D * g);
					GuardianDraw.line(t, new double[]{x + Math.cos(a) * r - cam[0], y - cam[1], z + Math.sin(a) * r - cam[2]}, new double[]{cx, cy, cz}, 0.02D, 0.09D);
				}
			}
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			if (over) return;
			double[] c = centre();
			double g = grown(), beat = 1 + 0.12D * Math.sin(age() * 24);
			GuardianDraw.colour(t, tint, 0.25D, 0.85D * GuardianShapes.clamp(age() * 2));
			GuardianDraw.sprite(t, view, c[0] - cam[0], c[1] - cam[1], c[2] - cam[2], (1.5D + 9.0D * g) * beat, age() * 0.5D);
			// and its heat, over the stones that are on this side
			double[] near = GuardianShapes.unit(new double[]{cam[0] - c[0], cam[1] - c[1], cam[2] - c[2]});
			double out = SIZE + 1.3D;
			GuardianDraw.colour(t, tint, 0.0D, 0.55D * g * beat);
			GuardianDraw.sprite(t, view, c[0] - cam[0] + near[0] * out, c[1] - cam[1] + near[1] * out, c[2] - cam[2] + near[2] * out, 4.6D * g * beat, 0);
		}

		@Override
		void seals(Tessellator t, double[] cam){
			if (over) return;
			double k = GuardianShapes.overshoot(age() / 0.6D);
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.15D, 0.85D * (thrownAt < 0 ? 1 : 1 - GuardianShapes.clamp((age() - thrownAt) * 2)));
			GuardianDraw.flat(t, x - cam[0], y + 0.05D - cam[1], z - cam[2], 8.5D * k, age() * 0.6D);
			GuardianDraw.flat(t, x - cam[0], y + 6.6D - cam[1], z - cam[2], 4.6D * k * grown(), -age() * 1.4D);
			t.draw();
		}

		@Override
		double dark(){
			return over ? 0 : Math.min(1, age() / 1.5D);
		}
	}

	// ---------------------------------------------------------------- fists

	/** Before a blow: light and stones run into its fist, and the ground it will hit turns red. */
	static final class Charge extends Scene {
		private final int boss;
		private final boolean right;
		private final double reach;
		private final BossActions action;

		Charge(int boss, double x, double y, double z, boolean right, double life, double reach, float[] tint){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.right = right;
			this.life = life;
			this.reach = reach;
			this.tint = tint;
			am2.bosses.EntityEarthGuardian guardian = EarthEffects.boss(boss);
			action = guardian == null ? null : guardian.getCurrentAction();
		}

		@Override
		boolean warns(){
			return reach > 0;
		}

		@Override
		void tick(World world){
			if (action != null && action != BossActions.IDLE && age() > 0.1D && !EarthEffects.doing(boss, action)){
				life = -1;
				return;
			}
			for (int hand = right ? 1 : 0; hand < 2; hand++){
				double[] p = EarthBody.hand(boss, hand == 1);
				if (p == null) return;
				for (int i = GuardianBits.many(4); i > 0; i--) GuardianBits.inward(p[0], p[1], p[2], 3.2D, 0.22D, 0.06D, i % 3 == 0 ? GuardianDraw.GOLD : tint);
				double px = x + GuardianBits.jitter(2.5D), pz = z + GuardianBits.jitter(2.5D), g = EarthShow.ground(world, px, y, pz, 2, 3);
				if (GuardianBits.many(3) > 0) GuardianBits.chip(world, GuardianRock.ground(world, px, g, pz), px, g + 0.2D, pz, (p[0] - px) * 0.8D, 6.5D, (p[2] - pz) * 0.8D, 0.9D, 0.12D);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			am2.bosses.EntityEarthGuardian guardian = EarthEffects.boss(boss);
			if (reach <= 0 || guardian == null) return;
			double yaw = Math.toRadians(guardian.bodyYaw), k = GuardianShapes.clamp(age() / life), cx = guardian.posX - Math.sin(yaw) * EarthRules.SMASH_AHEAD - cam[0], cy = y + 0.05D - cam[1], cz = guardian.posZ + Math.cos(yaw) * EarthRules.SMASH_AHEAD - cam[2];
			GuardianDraw.ring(t, cx, cy, cz, 0, reach * k, GuardianDraw.DANGER, 0, 0.10D, 0.40D);
			GuardianDraw.ring(t, cx, cy + 0.01D, cz, reach * 0.965D, reach, GuardianDraw.DANGER, 0.2D, 0.9D, 0.9D);
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double k = GuardianShapes.clamp(age() / life);
			for (int hand = right ? 1 : 0; hand < 2; hand++){
				double[] p = EarthBody.hand(boss, hand == 1);
				if (p == null) return;
				double[] n = GuardianShapes.unit(new double[]{cam[0] - p[0], cam[1] - p[1], cam[2] - p[2]});
				GuardianDraw.colour(t, tint, 0.35D * k, 0.9D * k);
				GuardianDraw.sprite(t, view, p[0] - cam[0] + n[0], p[1] - cam[1] + n[1], p[2] - cam[2] + n[2], 0.5D + 1.9D * k * (0.9D + 0.1D * Math.sin(age() * 60)), age() * 5);
			}
		}
	}

	/** A short flash. */
	static final class Glint extends Scene {
		private final double size;

		Glint(double x, double y, double z, double size, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.size = size;
			this.tint = tint;
			life = 0.22D;
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double k = GuardianShapes.clamp(age() / life), px = x - cam[0], py = y - cam[1], pz = z - cam[2];
			double[] n = GuardianShapes.unit(new double[]{-px, -py, -pz});
			GuardianDraw.colour(t, tint, 0.6D, 1 - k * k);
			GuardianDraw.sprite(t, view, px + n[0], py + n[1], pz + n[2], size * (0.4D + 0.6D * GuardianShapes.easeOut(k * 2)), k);
		}
	}

	/** Frost shuts its fist in a lump of ice, which breaks as it comes to itself. */
	static final class Frozen extends Scene {
		private final int boss, seed;
		private final boolean both;
		private final GuardianRock.Look ice = new GuardianRock.Look();

		Frozen(int boss, int seed, double x, double y, double z, boolean both, float[] tint){
			this.boss = boss;
			this.seed = seed;
			this.both = both;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			ice.block = net.minecraft.init.Blocks.packed_ice;
			life = 2.1D;
		}

		private double[] fist(int hand){
			return EarthBody.hand(boss, hand == 1);
		}

		@Override
		void tick(World world){
			boolean ends = age() > life - 0.08D;
			for (int hand = both ? 0 : 1; hand < 2; hand++){
				double[] p = fist(hand);
				if (p == null) return;
				if (ends) for (int i = GuardianBits.many(16); i > 0; i--) GuardianBits.chip(world, ice, p[0], p[1], p[2], GuardianBits.jitter(5), 3 + GuardianBits.jitter(4), GuardianBits.jitter(5), 1.4D, 0.16D);
				if (GuardianBits.many(1) > 0) GuardianBits.mote(p[0] + GuardianBits.jitter(1), p[1] + GuardianBits.jitter(1), p[2] + GuardianBits.jitter(1), 0, -0.8D, 0, 0.8D, 0.06D, tint);
			}
			if (ends) life = -1;
		}

		@Override
		void stones(Tessellator t, double[] cam){
			double k = GuardianShapes.overshoot(age() / 0.16D);
			for (int hand = both ? 0 : 1; hand < 2; hand++){
				double[] p = fist(hand);
				if (p == null) return;
				for (int i = 0; i < 14; i++){
					double up = 1 - 2 * (i + 0.5D) / 14, round = Math.sqrt(1 - up * up), a = i * 2.399963D;
					double[] m = GuardianShapes.at(p[0] + Math.cos(a) * round * 0.3D - cam[0], p[1] + up * 0.3D - cam[1], p[2] + Math.sin(a) * round * 0.3D - cam[2]);
					// spikes of ice, each out from the middle
					m = GuardianShapes.turned(GuardianShapes.turned(m, 1, 90 - Math.toDegrees(a)), 0, Math.toDegrees(Math.acos(up)));
					GuardianRock.spike(t, m, 0.40D * k, (0.55D + 0.5D * h(seed, i, 51)) * k, 0, ice, true);
				}
			}
		}
	}

	/** A fist lands: rings of air shot forward, and the ground under them swept away. */
	static final class Punch extends Scene {
		private final double dx, dz, power;

		Punch(World world, double x, double y, double z, double dx, double dz, boolean second, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.dx = dx;
			this.dz = dz;
			this.tint = tint;
			power = second ? 1.0D : 0.7D;
			life = 0.38D;
			double g = EarthShow.ground(world, x, y, z, 2, 4);
			GuardianRock.Look look = GuardianRock.ground(world, x, g, z);
			for (int i = GuardianBits.many((int)(26 * power)); i > 0; i--){
				double side = GuardianBits.jitter(1), run = 5 + 9 * GuardianBits.RANDOM.nextDouble();
				GuardianBits.streak(x, y, z, dx * run * 1.5D - dz * side * 7, 1 + GuardianBits.jitter(5), dz * run * 1.5D + dx * side * 7, 0.35D, 0.07D, i % 3 == 0 ? GuardianDraw.GOLD : tint);
				if (i % 2 == 0) GuardianBits.dust(x - dz * side, g + 0.3D, z + dx * side, dx * run - dz * side * 3, 0.5D, dz * run + dx * side * 3, 0.6D, 0.7D, GuardianBits.dust(look));
				if (i % 3 == 0) GuardianBits.chip(world, look, x - dz * side, g + 0.3D, z + dx * side, dx * run * 0.7D - dz * side * 2, 4 + GuardianBits.jitter(2), dz * run * 0.7D + dx * side * 2, 1.2D, 0.12D);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			for (int i = 0; i < 3; i++){
				double k = (age() - i * 0.045D) / (life - 0.09D);
				if (k <= 0 || k >= 1) continue;
				double far = 0.4D + (1.2D + 1.5D * i) * GuardianShapes.easeOut(k), r = power * (2.7D - 0.55D * i) * GuardianShapes.easeOut(k * 1.3D), half = 0.5D * power * (1 - k);
				double cx = x + dx * far - cam[0], cy = y - cam[1], cz = z + dz * far - cam[2];
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int j = 0; j <= 40; j++){
					double a = Math.PI * 2 * j / 40, c = Math.cos(a), s = Math.sin(a), jag = 1 + 0.07D * (h(frame(), j % 40, i) - 0.5D);
					GuardianDraw.colour(t, tint, 0.75D, 0.95D * (1 - k));
					t.addVertex(cx - dz * c * r * jag, cy + s * r * jag, cz + dx * c * r * jag);
					GuardianDraw.colour(t, tint, 0.1D, 0);
					t.addVertex(cx - dz * c * (r + half) * jag - dx * half, cy + s * (r + half) * jag, cz + dx * c * (r + half) * jag - dz * half);
				}
				t.draw();
			}
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double k = age() / 0.16D;
			if (k >= 1) return;
			GuardianDraw.colour(t, tint, 0.7D, 1 - k * k);
			GuardianDraw.sprite(t, view, x - cam[0], y - cam[1], z - cam[2], 3.2D * power * (0.5D + 0.5D * GuardianShapes.easeOut(k * 2)), 0.6D);
		}
	}

	/** Fire breaks out of the ground in a ring, one place after another. Only a picture: the wave is what hurts. */
	static final class Vents extends Scene {
		/** From the outside in: smoke-red, ember, gold, and nearly white. */
		private static final float[][] FIRE = {{0.62F, 0.10F, 0.03F}, {1.00F, 0.36F, 0.06F}, {1.00F, 0.70F, 0.20F}, {1.00F, 0.95F, 0.72F}};
		private final List<double[]> places = new ArrayList<double[]>();
		private int next;

		/** A flame that is full at its foot and thins out to nothing at its tip. */
		private static void tongue(Tessellator t, double[] foot, double[] side, double half, double height, double bend, float[] c, double alpha){
			double[] before = null;
			for (int i = 0; i <= 4; i++){
				double k = i / 4.0D, w = half * (1 - k) * (1 + 1.3D * k), b = bend * k * k, y = foot[1] + height * k;
				double[] now = {foot[0] + side[0] * (b - w), y, foot[2] + side[2] * (b - w), foot[0] + side[0] * (b + w), y, foot[2] + side[2] * (b + w), alpha * (1 - 0.8D * k * k)};
				if (before != null){
					t.setColorRGBA_F(c[0], c[1], c[2], (float)before[6]);
					t.addVertex(before[0], before[1], before[2]);
					t.addVertex(before[3], before[4], before[5]);
					t.setColorRGBA_F(c[0], c[1], c[2], (float)now[6]);
					t.addVertex(now[3], now[4], now[5]);
					t.addVertex(now[0], now[1], now[2]);
				}
				before = now;
			}
		}

		Vents(World world, int seed, double x, double y, double z, double reach, int count){
			this.x = x;
			this.y = y;
			this.z = z;
			tint = GuardianDraw.EMBER;
			life = 1.5D;
			int n = GuardianBits.many(count);
			for (int i = 0; i < n; i++){
				double r = reach * (0.45D + 0.55D * h(seed, i, 31)), a = Math.PI * 2 * (i + 0.6D * h(seed, i, 30)) / n, px = x + Math.cos(a) * r, pz = z + Math.sin(a) * r;
				places.add(new double[]{px, EarthShow.ground(world, px, y, pz, 3, 4), pz, 0.05D + 0.05D * i, 2.4D + 3.4D * h(seed, i, 32)});
			}
		}

		@Override
		void tick(World world){
			while (next < places.size() && age() >= places.get(next)[3]){
				double[] p = places.get(next++);
				GuardianRock.Look look = GuardianRock.ground(world, p[0], p[1], p[2]), hot = molten();
				for (int i = GuardianBits.many(9); i > 0; i--) GuardianBits.chip(world, i % 3 == 0 ? look : hot, p[0], p[1] + 0.3D, p[2], GuardianBits.jitter(3.5D), 7 + GuardianBits.jitter(4), GuardianBits.jitter(3.5D), 1.5D, 0.11D);
				for (int i = GuardianBits.many(6); i > 0; i--) GuardianBits.streak(p[0], p[1] + 0.4D, p[2], GuardianBits.jitter(3), 11 + GuardianBits.jitter(4), GuardianBits.jitter(3), 0.6D, 0.07D, i % 2 == 0 ? GuardianDraw.GOLD : tint);
				GuardianBits.dust(p[0], p[1] + 0.3D, p[2], 0, 1.5D, 0, 0.9D, 1.1D, GuardianBits.dust(look));
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			long f = frame();
			GuardianDraw.normal();
			t.startDrawingQuads();
			for (int i = 0; i < places.size(); i++){
				double[] p = places.get(i);
				double k = GuardianShapes.hold((age() - p[3]) / 1.0D, 0.16D, 0.6D);
				if (k <= 0) continue;
				for (int layer = 0; layer < 4; layer++) for (int j = -2; j <= 2; j++){
					double wide = 1 - 0.22D * layer, side = j * 0.26D * wide, tall = p[4] * k * (1 - 0.24D * layer) * (1 - 0.20D * Math.abs(j)) * (0.62D + 0.55D * h(f, i * 40 + layer * 5 + j, 1));
					tongue(t, new double[]{p[0] + view[0][0] * side - cam[0], p[1] - cam[1], p[2] + view[0][2] * side - cam[2]}, view[0], 0.34D * wide * k, tall, (h(f, i * 40 + layer * 5 + j, 2) - 0.5D) * 0.7D, FIRE[layer], Math.min(1, k * 1.5D));
				}
			}
			t.draw();
			GuardianDraw.additive();
			for (double[] p : places){
				double k = GuardianShapes.hold((age() - p[3]) / 1.2D, 0.1D, 0.7D);
				if (k > 0) GuardianDraw.ring(t, p[0] - cam[0], p[1] + 0.05D - cam[1], p[2] - cam[2], 0, 1.5D * k, tint, 0.3D, 0.8D * k, 0);
			}
		}
	}

	// ---------------------------------------------------------------- appearing, changing, dying

	/** The ground opens and gives back what the Guardian is made of. */
	static final class Rise extends Scene {
		private final int boss, seed;

		Rise(int boss, int seed, double x, double y, double z){
			this.boss = boss;
			this.seed = seed;
			this.x = x;
			this.y = y;
			this.z = z;
			life = EarthRules.RISE_END / 20.0D + 0.6D;
		}

		private double gone(){
			return GuardianShapes.smooth((age() - EarthRules.RISE_ROAR / 20.0D) / 0.9D);
		}

		@Override
		void tick(World world){
			double tick = age() * 20;
			if (tick > EarthRules.RISE_ROAR) return;
			if ((int)tick == (int)EarthBody.OUT || tick < 1.01D) EarthEffects.add(new Cracks(world, seed, x, y, z, tick < 2 ? 3.5D : 6.0D, tick < 2 ? 5 : 8, tint, 4.2D));
			// stones break out
			if (tick > EarthBody.OUT && tick < 28) for (int i = GuardianBits.many(3); i > 0; i--){
				double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, r = 2 + 4.5D * GuardianBits.RANDOM.nextDouble(), px = x + Math.cos(a) * r, pz = z + Math.sin(a) * r, g = EarthShow.ground(world, px, y, pz, 2, 4);
				GuardianRock.Look look = GuardianRock.ground(world, px, g, pz);
				GuardianBits.dust(px, g + 0.2D, pz, GuardianBits.jitter(1.5D), 1.4D, GuardianBits.jitter(1.5D), 0.8D, 0.7D, GuardianBits.dust(look));
				for (int j = GuardianBits.many(3); j > 0; j--) GuardianBits.chip(world, look, px, g + 0.3D, pz, GuardianBits.jitter(3), 5 + GuardianBits.jitter(3), GuardianBits.jitter(3), 1.4D, 0.12D);
			}
			for (int i = GuardianBits.many(3); i > 0; i--){
				double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, r = 6 * Math.sqrt(GuardianBits.RANDOM.nextDouble());
				GuardianBits.mote(x + Math.cos(a) * r, y + 0.1D, z + Math.sin(a) * r, 0, 2.2D + 2 * GuardianBits.RANDOM.nextDouble(), 0, 1.5D, 0.06D, i % 3 == 0 ? GuardianDraw.GOLD : tint);
			}
			if (tick > EarthBody.FIRST && tick < EarthBody.LAST + 6){
				double[] c = EarthEffects.core(boss, x, y, z);
				for (int i = GuardianBits.many(3); i > 0; i--) GuardianBits.inward(c[0], c[1], c[2], 4.5D, 0.35D, 0.05D, i % 2 == 0 ? GuardianDraw.GOLD : tint);
			}
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double age = age(), k = GuardianShapes.overshoot(age / 0.7D), a = 1 - gone();
			if (a <= 0) return;
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.2D, 0.95D * a);
			GuardianDraw.flat(t, x - cam[0], y + 0.05D - cam[1], z - cam[2], 6.4D * k * (1 + 0.5D * gone()), age * 0.7D);
			// two more that climb around it as it is put together
			double up = GuardianShapes.smooth((age - 1.6D) / 1.9D);
			if (up > 0){
				GuardianDraw.colour(t, GuardianDraw.GOLD, 0.2D, 0.7D * a * Math.sin(Math.PI * Math.min(1, up * 1.02D)));
				GuardianDraw.flat(t, x - cam[0], y + 0.3D + 5.0D * up - cam[1], z - cam[2], 2.9D, -age * 2.4D);
			}
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double age = age(), a = (1 - gone()) * GuardianShapes.clamp(age * 2), cx = x - cam[0], cy = y + 0.03D - cam[1], cz = z - cam[2];
			if (a <= 0) return;
			GuardianDraw.wall(t, cx, cy, cz, 6.2D, 6.3D, 1.5D, tint, 0.1D, 0.38D * a, frame());
			GuardianDraw.wall(t, cx, cy, cz, 1.7D, 1.2D, 13, tint, 0.2D, 0.30D * a, frame() / 2);
			t.startDrawingQuads();
			long f = frame();
			for (int i = 0; i < 14; i++){
				double q = Math.PI * 2 * h(f / 3, i, 1), r = 0.6D + 5.2D * h(f / 3, i, 2), low = 7 * h(f, i, 3), tall = 1.2D + 3 * h(f, i, 4);
				GuardianDraw.colour(t, i % 3 == 0 ? GuardianDraw.GOLD : tint, 0.45D, 0.55D * a);
				GuardianDraw.line(t, new double[]{cx + Math.cos(q) * r, cy + low, cz + Math.sin(q) * r}, new double[]{cx + Math.cos(q) * r, cy + low + tall, cz + Math.sin(q) * r}, 0.035D, 0);
			}
			t.draw();
		}

		@Override
		double dark(){
			return 0.55D * (1 - gone());
		}
	}

	/** Power drawn into the core before it breaks out. */
	static final class Gathering extends Scene {
		private final int boss;

		Gathering(int boss, double x, double y, double z, double life, float[] tint){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.life = life;
			this.tint = tint;
		}

		@Override
		void tick(World world){
			double[] c = EarthEffects.core(boss, x, y, z);
			for (int i = GuardianBits.many(7); i > 0; i--) GuardianBits.inward(c[0], c[1] - 0.8D, c[2], 7, 0.42D, 0.07D, i % 3 == 0 ? GuardianDraw.GOLD : tint);
			for (int i = GuardianBits.many(2); i > 0; i--){
				double px = x + GuardianBits.jitter(3), pz = z + GuardianBits.jitter(3);
				GuardianBits.chip(world, GuardianRock.stone(world, px, y, pz, i), px, y + 1.5D + GuardianBits.jitter(1), pz, GuardianBits.jitter(3), 4, GuardianBits.jitter(3), 1.2D, 0.12D);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			// rings that close in, one after another
			for (int i = 0; i < 3; i++){
				double k = (age() * 1.5D + i / 3.0D) % 1.0D, r = 7.5D * (1 - GuardianShapes.easeOut(k)) + 0.6D;
				GuardianDraw.ring(t, x - cam[0], y + 0.07D - cam[1], z - cam[2], r * 0.90D, r, tint, 0.35D, 0, 0.75D * Math.sin(Math.PI * k));
			}
		}

		@Override
		double dark(){
			return 0.9D * GuardianShapes.clamp(age() * 2);
		}
	}

	/** A roar one can see: rings of air, one after another, and rays. */
	static final class Shout extends Scene {
		private final double power;

		Shout(double x, double y, double z, float[] tint, double power){
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			this.power = power;
			life = 1.1D;
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double age = age(), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			for (int i = 0; i < 4; i++){
				double k = (age - i * 0.13D) / 0.6D;
				if (k <= 0 || k >= 1) continue;
				double r = 15 * power * GuardianShapes.easeOut(k), half = 0.65D * (1 - k);
				// facing whoever looks, drawn as a band
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int j = 0; j <= 56; j++){
					double a = Math.PI * 2 * j / 56, c = Math.cos(a), s = Math.sin(a), jag = 1 + 0.035D * (h(frame() + i, j % 56, 1) - 0.5D);
					for (int e = 0; e < 2; e++){
						double q = (r + (e == 0 ? 0 : half)) * jag;
						GuardianDraw.colour(t, tint, 0.55D, e == 0 ? 0 : 0.8D * (1 - k));
						t.addVertex(cx + (view[0][0] * c + view[1][0] * s) * q, cy + (view[0][1] * c + view[1][1] * s) * q, cz + (view[0][2] * c + view[1][2] * s) * q);
					}
				}
				t.draw();
			}
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double k = age() / 0.3D;
			if (k >= 1) return;
			GuardianDraw.colour(t, tint, 0.8D, 1 - k);
			GuardianDraw.sprite(t, view, x - cam[0], y - cam[1], z - cam[2], 7 * power * (0.4D + 0.6D * GuardianShapes.easeOut(k)), 0.3D);
		}
	}

	/** Light breaks out of it, all of it is drawn into its core, and it bursts into gold dust and flowers. */
	static final class Death extends Scene {
		private final int boss, seed;
		private boolean burst;
		/** Of the magic that ended it. */
		private final float[] last;
		/** Pieces of the ground that its power lifts: home x, y, z, height, when. */
		private final List<double[]> ground = new ArrayList<double[]>();
		private final List<GuardianRock.Look> looks = new ArrayList<GuardianRock.Look>();
		private final IIcon[] gems = {RitualScenes.icon(Items.emerald, 0), RitualScenes.icon(ItemsCommonProxy.itemOre, ItemsCommonProxy.itemOre.META_BLUETOPAZ), RitualScenes.icon(ItemsCommonProxy.itemOre, ItemsCommonProxy.itemOre.META_CHIMERITE)};

		Death(World world, int boss, int seed, double x, double y, double z, float[] last){
			this.last = last;
			for (int i = GuardianBits.many(52); i > 0; i--){
				double a = Math.PI * 2 * i * 0.618D, r = 2.2D + 6.8D * Math.sqrt(h(seed, i, 20)), px = Math.floor(x + Math.cos(a) * r) + 0.5D, pz = Math.floor(z + Math.sin(a) * r) + 0.5D, g = EarthShow.ground(world, px, y, pz, 2, 4);
				ground.add(new double[]{px, g, pz, 0.7D + 4.6D * h(seed, i, 21) * (1.15D - r / 12), 26 + 26 * h(seed, i, 22)});
				looks.add(GuardianRock.ground(world, px, g, pz));
			}
			this.boss = boss;
			this.seed = seed;
			this.x = x;
			this.y = y;
			this.z = z;
			tint = GuardianDraw.GOLD;
			life = EarthRules.DIE_BURST / 20.0D + 4.5D;
		}

		@Override
		void tick(World world){
			double tick = age() * 20;
			double cy = y + 4.0D;
			if (tick < EarthRules.DIE_BURST){
				if (tick > 30) for (int i = GuardianBits.many(3); i > 0; i--) GuardianBits.mote(x + GuardianBits.jitter(3), y + 0.5D + 4 * GuardianBits.RANDOM.nextDouble(), z + GuardianBits.jitter(3), 0, 1.2D, 0, 1.6D, 0.07D, GuardianDraw.GOLD);
				if (tick > 80) for (int i = GuardianBits.many(9); i > 0; i--) GuardianBits.inward(x, cy, z, 8, 0.4D, 0.08D, i % 2 == 0 ? GuardianDraw.WHITE : GuardianDraw.GOLD);
				return;
			}
			if (!burst){
				burst = true;
				EarthEffects.add(new Shout(x, cy, z, last, 1.4D));
				EarthEffects.add(new Blow(x, y, z, 1.3D, GuardianDraw.GOLD));
				EarthEffects.add(new Cracks(world, seed, x, y, z, 10, 11, GuardianDraw.JADE, 4.5D));
				EarthEffects.add(new Slabs(world, seed, x, y, z, 6));
				GuardianBits.burst(world, x, y, z, 1.3D, GuardianDraw.GOLD);
				GuardianScreen.hit(x, cy, z, 1.1D * Math.max(0, 1 - Math.sqrt(net.minecraft.client.Minecraft.getMinecraft().thePlayer.getDistanceSq(x, y, z)) / 48), GuardianDraw.GOLD);
				for (int i = GuardianBits.many(90); i > 0; i--){
					double[] d = GuardianShapes.unit(new double[]{GuardianBits.jitter(1), GuardianBits.RANDOM.nextDouble() * 0.9D, GuardianBits.jitter(1)});
					double v = 5 + 9 * GuardianBits.RANDOM.nextDouble();
					if (i % 2 == 0) GuardianBits.chip(world, GuardianRock.stone(world, x, y + 2, z, i), x, cy, z, d[0] * v, d[1] * v + 2, d[2] * v, 2.6D, 0.26D);
					GuardianBits.mote(x, cy, z, d[0] * v * 1.7D, d[1] * v * 1.7D, d[2] * v * 1.7D, 4.0D, 0.09D, i % 3 == 0 ? GuardianDraw.JADE : GuardianDraw.GOLD);
				}
			}
			// what is left of it comes down slowly
			if (tick < EarthRules.DIE_BURST + 55) for (int i = GuardianBits.many(2); i > 0; i--) GuardianBits.mote(x + GuardianBits.jitter(8), y + 0.2D, z + GuardianBits.jitter(8), 0, 0.7D, 0, 1.8D, 0.06D, i % 2 == 0 ? GuardianDraw.JADE : GuardianDraw.GOLD);
		}

		@Override
		void stones(Tessellator t, double[] cam){
			double tick = age() * 20, fall = GuardianShapes.easeIn((tick - EarthRules.DIE_BURST) / 9.0D);
			if (tick > EarthRules.DIE_BURST + 11) return;
			for (int i = 0; i < ground.size(); i++){
				double[] p = ground.get(i);
				double k = GuardianShapes.smooth((tick - p[4]) / 40.0D) * (1 - fall);
				if (tick <= p[4]) continue;
				// they go around it as they rise, and back to where they were
				double turn = k * k * (0.9D + 0.5D * h(seed, i, 23)), dx = p[0] - x, dz = p[2] - z, c = Math.cos(turn), s = Math.sin(turn);
				double[] m = GuardianShapes.at(x + dx * c - dz * s - cam[0], p[1] - 0.49D + p[3] * k + 0.08D * k * Math.sin(tick * 0.2D + i) - cam[1], z + dx * s + dz * c - cam[2]);
				m = GuardianShapes.turned(GuardianShapes.turned(m, 1, -Math.toDegrees(turn)), i % 2 * 2, k * 50 * (h(seed, i, 24) - 0.5D));
				double size = 0.49D * (1 - 0.35D * k);
				GuardianRock.cube(t, m, size, size, size, looks.get(i), k > 0.02D);
			}
		}

		/** The three stones that called it leave it, rise and fade. */
		private double[] gem(int i){
			double k = (age() * 20 - EarthRules.DIE_BURST) / 64.0D, a = i * Math.PI * 2 / 3 + 7.0D * GuardianShapes.easeOut(k), r = 2.6D * GuardianShapes.easeOut(k * 2) * (1 - 0.7D * GuardianShapes.easeIn(k));
			return new double[]{x + Math.cos(a) * r, y + 4 + 4.5D * GuardianShapes.smooth(k) - 2.2D * Math.sin(Math.PI * Math.min(1, k * 1.6D)), z + Math.sin(a) * r, k};
		}

		@Override
		void items(Tessellator t, double[] cam, double[][] view){
			for (int i = 0; i < gems.length; i++){
				double[] p = gem(i);
				if (p[3] > 0 && p[3] < 1 && gems[i] != null) GuardianDraw.icon(t, view, p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], 0.42D * (1 - GuardianShapes.easeIn((p[3] - 0.7D) / 0.3D)), gems[i]);
			}
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			for (int i = 0; i < gems.length; i++){
				double[] p = gem(i);
				if (p[3] <= 0 || p[3] >= 1.08D) continue;
				GuardianDraw.colour(t, last, 0.4D, 0.7D * Math.min(1, (1.08D - p[3]) * 6));
				GuardianDraw.sprite(t, view, p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], 0.9D + 1.6D * Math.max(0, 1 - Math.abs(p[3] - 0.98D) * 14), p[3] * 4);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double tick = age() * 20, cx = x - cam[0], cy = y + 4.0D - cam[1], cz = z - cam[2];
			if (tick < EarthRules.DIE_BURST){
				t.startDrawingQuads();
				for (int i = 0; i < 16; i++){
					// a beam breaks out, turns slowly, and all of them go out together
					double k = GuardianShapes.easeOut((tick - 34 - i * 3) / 7.0D) * (1 - GuardianShapes.easeIn((tick - 86) / 11.0D));
					if (k <= 0) continue;
					double a = h(seed, i, 0) * Math.PI * 2 + age() * 0.35D * (i % 2 == 0 ? 1 : -1), up = Math.asin(1.7D * h(seed, i, 1) - 0.7D), far = (9 + 11 * h(seed, i, 2)) * k;
					double[] d = {Math.cos(a) * Math.cos(up), Math.sin(up), Math.sin(a) * Math.cos(up)}, from = {cx + d[0] * 0.3D, cy + d[1] * 0.3D, cz + d[2] * 0.3D}, to = {cx + d[0] * far, cy + d[1] * far, cz + d[2] * far};
					GuardianDraw.beam(t, from, to, 0.07D, 0.95D * k, GuardianDraw.GOLD, 0.0D, 0.75D);
					GuardianDraw.beam(t, from, to, 0.04D, 0.28D * k, GuardianDraw.GOLD, 0.6D, 0.95D);
				}
				t.draw();
				return;
			}
			double k = (tick - EarthRules.DIE_BURST) / 26.0D;
			if (k < 1){
				double w = 2.2D * (1 - GuardianShapes.easeOut(k)) + 0.05D;
				t.startDrawingQuads();
				GuardianDraw.colour(t, last, 0.15D, 0.9D * (1 - k));
				GuardianDraw.line(t, new double[]{cx, y - cam[1], cz}, new double[]{cx, cy + 60, cz}, w, w * 0.6D);
				GuardianDraw.colour(t, GuardianDraw.GOLD, 1, 1 - k);
				GuardianDraw.line(t, new double[]{cx, y - cam[1], cz}, new double[]{cx, cy + 60, cz}, w * 0.45D, w * 0.25D);
				t.draw();
			}
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double tick = age() * 20, k = GuardianShapes.overshoot((tick - 28) / 14.0D), a = 1 - GuardianShapes.smooth((tick - EarthRules.DIE_BURST - 30) / 50.0D);
			if (tick < 28 || a <= 0) return;
			t.startDrawingQuads();
			GuardianDraw.colour(t, tick > EarthRules.DIE_BURST ? GuardianDraw.JADE : GuardianDraw.GOLD, 0.25D, 0.9D * a);
			GuardianDraw.flat(t, x - cam[0], y + 0.05D - cam[1], z - cam[2], 7 * k, -age() * 0.8D);
			t.draw();
		}

		@Override
		double dark(){
			double tick = age() * 20;
			return tick < EarthRules.DIE_BURST ? 0.85D * GuardianShapes.clamp((tick - 20) / 30.0D) : 0;
		}
	}
}

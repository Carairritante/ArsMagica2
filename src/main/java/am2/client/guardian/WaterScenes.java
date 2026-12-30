package am2.client.guardian;

import am2.AMCore;
import am2.bosses.BossActions;
import am2.bosses.EntityWaterGuardian;
import am2.bosses.earth.EarthShow;
import am2.bosses.water.WaterRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** Each thing the Water Guardian does to the place around it, as a picture that knows its own age. */
final class WaterScenes {
	private WaterScenes(){}

	private static double h(long seed, int a, int b){
		return GuardianShapes.hash(seed, a, b);
	}

	private static long frame(){
		return (long)Math.floor(GuardianDraw.now() * 12.0D);
	}

	private static double random(){
		return GuardianBits.RANDOM.nextDouble();
	}

	static EntityWaterGuardian boss(int id){
		World world = Minecraft.getMinecraft().theWorld;
		Entity e = world == null ? null : world.getEntityByID(id);
		return e instanceof EntityWaterGuardian && !e.isDead ? (EntityWaterGuardian)e : null;
	}

	/** Where it is in this frame. */
	private static double[] at(EntityWaterGuardian b){
		float p = ArcaneEffects.partial;
		return new double[]{b.lastTickPosX + (b.posX - b.lastTickPosX) * p, b.lastTickPosY + (b.posY - b.lastTickPosY) * p, b.lastTickPosZ + (b.posZ - b.lastTickPosZ) * p};
	}

	private static float[] tint(float[][] tones){
		return tones == WaterMesh.ABYSS ? WaterBody.GREEN : tones == WaterMesh.ICE ? WaterBody.PALE : WaterBody.BLUE;
	}

	/** Something made of water: it is poured into a mesh for every frame. */
	abstract static class Wet extends EarthScenes.Scene {
		float[][] tones = WaterMesh.SEA;
		double alpha = 0.82D, ink = 0.035D;

		void tones(float[][] of){
			tones = of;
			tint = WaterScenes.tint(of);
		}

		/** Its shapes, in places relative to the camera. */
		abstract void pour(WaterMesh m, double[] cam);

		@Override
		void marks(Tessellator t, double[] cam){
			WaterMesh m = new WaterMesh();
			pour(m, cam);
			m.draw(t, tones, alpha, ink, GuardianDraw.now() % 1000.0D, 0);
		}
	}

	// ---------------------------------------------------------------- splashes

	/** Water thrown out of a point: one sheet that stands up as a crown, tears into fingers and falls over, and the drops they let go. */
	static final class Splash extends Wet {
		private final double power;
		private final long seed = GuardianBits.RANDOM.nextLong();
		private final int fingers, drops;

		Splash(double x, double y, double z, double power, float[][] tones){
			this.x = x;
			this.y = y;
			this.z = z;
			this.power = power;
			tones(tones);
			life = 0.65D + 0.45D * power;
			fingers = power < 0.3D ? 0 : AMCore.config.LowGFX() ? 7 : 9 + (int)(4 * Math.min(1.4D, power));
			drops = GuardianBits.many((int)(8 + 34 * power));
		}

		@Override
		void pour(WaterMesh m, double[] cam){
			double k = age() / life, cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			if (fingers > 0) crown(m, cx, cy, cz, k);
			for (int i = 0; i < drops; i++){
				double a = h(seed, i, 3) * Math.PI * 2, v = (2.5D + 6.5D * power) * (0.3D + 0.7D * h(seed, i, 4)), vy = (3.5D + 6.5D * power) * (0.3D + 0.8D * h(seed, i, 5)), t = age(), g = 16.0D, size = (0.045D + 0.10D * power) * (0.4D + h(seed, i, 6)) * (1 - k * k);
				double py = vy * t - g * t * t / 2 + 0.4D * power;
				if (py < -0.3D && power >= 0.3D) continue;
				m.drop(cx + Math.cos(a) * v * t, cy + py, cz + Math.sin(a) * v * t, GuardianShapes.unit(new double[]{Math.cos(a) * v, vy - g * t, Math.sin(a) * v}), size, 1.1D, i % 4 == 0 ? WaterMesh.FOAM : WaterMesh.WATER);
			}
		}

		private void crown(WaterMesh m, double cx, double cy, double cz, double k){
			double out = GuardianShapes.easeOut(k * 1.4D), up = Math.sin(Math.PI * Math.pow(GuardianShapes.clamp(k * 1.02D), 0.55D));
			if (up < 0.03D) return;
			// a low wall that leans out, and falls before its fingers do
			double tall = (0.95D + 2.3D * power) * up, foot = (0.40D + 1.15D * power) * (0.55D + 0.75D * out), lean = (0.30D + 1.0D * power) * out, wall = tall * (0.50D - 0.34D * GuardianShapes.smooth((k - 0.2D) / 0.6D)), thick = (0.09D + 0.12D * power) * (1 - 0.7D * k);
			int rows = 6, sides = fingers * (AMCore.config.LowGFX() ? 3 : 6);
			double[][][] rings = new double[rows * 2][sides][];
			double[][] rim = new double[sides + 1][];
			double[] w = new double[sides + 1];
			for (int j = 0; j < sides; j++){
				double a = Math.PI * 2 * j / sides, high = wall * (0.90D + 0.16D * Math.cos(a * fingers) + 0.07D * Math.sin(a * 3 + (seed & 7))), s = Math.sin(a), c = Math.cos(a);
				for (int i = 0; i < rows; i++){
					double q = i / (rows - 1.0D), d = foot + lean * q * q * 0.8D, over = high * Math.sin(Math.PI / 2 * q), t = thick * (1 - 0.7D * q);
					rings[i][j] = new double[]{cx + s * (d + t), cy - 0.12D + over, cz + c * (d + t)};
					rings[rows * 2 - 1 - i][j] = new double[]{cx + s * (d - t), cy - 0.12D + over, cz + c * (d - t)};
					if (i == rows - 1) rim[j] = new double[]{cx + s * d, cy - 0.12D + over, cz + c * d};
				}
				w[j] = thick * 0.62D;
			}
			rim[sides] = rim[0].clone();
			w[sides] = w[0];
			m.loft(rings, WaterMesh.WATER, seed & 7);
			m.tube(null, rim, w, 6, 1, WaterMesh.FOAM, 0);
			// fingers that swing up from it, bend over, and end in a bead that lets go
			for (int i = 0; i < fingers; i++){
				double own = 0.55D + 0.6D * h(seed, i, 1), a = (i + 0.5D * (h(seed, i, 0) - 0.5D)) * Math.PI * 2 / fingers, s = Math.sin(a), c = Math.cos(a), top = tall * own, reach = lean * (0.9D + 0.7D * own), bend = GuardianShapes.smooth((k - 0.15D) / 0.7D), r = (0.06D + 0.105D * power) * (0.75D + 0.5D * h(seed, i, 2)) * (1 - k * k * k);
				int n = 9;
				double[][] p = new double[n][];
				double[] rs = new double[n];
				for (int j = 0; j < n; j++){
					double q = j / (n - 1.0D), d = foot + lean * 0.35D + reach * q * (0.75D + 0.25D * q), high = wall * 0.55D + Math.max(0.15D * tall, top - wall * 0.55D) * (Math.sin(q * (1.45D + 0.75D * bend)) - 0.10D * bend * q);
					p[j] = new double[]{cx + s * d, cy - 0.12D + high, cz + c * d};
					rs[j] = r * (j == n - 1 ? 0 : j == n - 2 ? 0.85D : j == n - 3 ? 0.72D : 1.55D - 1.15D * q);
				}
				m.tube(null, p, rs, 7, 1, i % 3 == 0 ? WaterMesh.FOAM : WaterMesh.WATER, 0);
				double since = Math.max(0, k - 0.22D - 0.2D * h(seed, i, 7)) * life, v = (1.5D + 3.5D * power) * since;
				if (since > 0) m.drop(p[n - 1][0] + s * v, p[n - 1][1] + 2.5D * power * since - 4.0D * since * since, p[n - 1][2] + c * v, GuardianShapes.unit(new double[]{s, 0.8D - 3 * since, c}), r * 1.25D * (1 - k * k), 0.9D, WaterMesh.WATER);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / life, r = (0.8D + 4.2D * power) * GuardianShapes.easeOut(k);
			if (power < 0.3D) return;
			for (int i = 0; i < 2; i++) GuardianDraw.ring(t, x - cam[0], y + 0.06D - cam[1], z - cam[2], r * (0.86D - 0.35D * i), r * (1 - 0.35D * i), tint, 0.6D, 0, 0.75D * (1 - k));
		}
	}

	/** Drops that leave the ground and go up, and rings where they were: it is raining the wrong way. */
	private static void backwards(double x, double y, double z, double radius, int count, float[] tint){
		for (int i = GuardianBits.many(count); i > 0; i--){
			double a = random() * Math.PI * 2, r = radius * Math.sqrt(random());
			GuardianBits.streak(x + Math.cos(a) * r, y + 0.1D, z + Math.sin(a) * r, 0, 9 + 7 * random(), 0, 0.9D, 0.035D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
		}
	}

	private static void ripple(Tessellator t, double cx, double cy, double cz, double radius, double speed, float[] tint, double alpha, boolean inward){
		for (int i = 0; i < 4; i++){
			double k = (GuardianDraw.now() * speed + i / 4.0D) % 1.0D, r = radius * (inward ? 1 - k : k);
			GuardianDraw.ring(t, cx, cy, cz, r * 0.93D, r + 0.03D, tint, 0.5D, 0, alpha * Math.sin(Math.PI * k));
		}
	}

	/** A tube that bends smoothly through a few points. */
	private static void rope(WaterMesh m, double[] at, double[][] p, double[] r, int sides, double flat, int material){
		int each = AMCore.config.LowGFX() ? 2 : 4, n = (p.length - 1) * each + 1;
		double[][] c = new double[n][3];
		double[] w = new double[n];
		for (int i = 0; i < n; i++){
			int k = Math.min(p.length - 2, i / each);
			double f = i / (double)each - k, f2 = f * f, f3 = f2 * f;
			double[] a = p[Math.max(0, k - 1)], b = p[k], d = p[k + 1], e = p[Math.min(p.length - 1, k + 2)];
			for (int j = 0; j < 3; j++) c[i][j] = 0.5D * (2 * b[j] + (d[j] - a[j]) * f + (2 * a[j] - 5 * b[j] + 4 * d[j] - e[j]) * f2 + (3 * b[j] - a[j] - 3 * d[j] + e[j]) * f3);
			w[i] = GuardianShapes.lerp(r[k], r[k + 1], f);
		}
		m.tube(at, c, w, sides, flat, material, 0);
	}

	/** A rope of water that winds around a line going up. */
	private static void helix(WaterMesh m, double cx, double cy, double cz, double from, double to, double foot, double top, double turns, double at, double width, int material){
		if (to - from < 0.05D) return;
		int n = AMCore.config.LowGFX() ? 14 : 12 + (int)(22 * Math.min(2, turns));
		double[][] c = new double[n + 1][];
		double[] r = new double[n + 1];
		for (int i = 0; i <= n; i++){
			double k = i / (double)n, y = GuardianShapes.lerp(from, to, k), w = GuardianShapes.lerp(foot, top, k), a = at + k * turns * Math.PI * 2;
			c[i] = new double[]{cx + Math.cos(a) * w, cy + y, cz + Math.sin(a) * w};
			r[i] = i == 0 || i == n ? 0 : width * Math.sin(Math.PI * Math.pow(k, 0.8D)) * (0.8D + 0.2D * Math.sin(k * 34 - at * 3));
		}
		m.tube(null, c, r, 8, 1, material, at * 0.1D);
	}

	// ---------------------------------------------------------------- appearing

	/** The rain stops falling and goes back up, ropes of water climb out of a mirror on the ground, and it stands in them. */
	static final class Rise extends Wet {
		private final int boss;
		private int splashed;

		Rise(int boss, double x, double y, double z){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			life = WaterRules.RISE_END / 20.0D;
			tones(WaterMesh.SEA);
		}

		@Override
		boolean warns(){
			return true;
		}

		private double tick(){
			return age() * 20;
		}

		private double fade(){
			return 1 - GuardianShapes.smooth((tick() - WaterRules.RISE_FORM) / 12.0D);
		}

		@Override
		void tick(World world){
			double tick = tick();
			if (tick < WaterRules.RISE_FORM) backwards(x, y, z, 11, 9, tint);
			if (splashed < 3 && tick > 18 + 12 * splashed){
				splashed++;
				EarthEffects.add(new Splash(x, y, z, 0.35D + 0.15D * splashed, tones));
			}
			if (tick > 56 && tick < WaterRules.RISE_FORM) for (int i = GuardianBits.many(7); i > 0; i--) GuardianBits.inward(x, y + 2, z, 6, 0.35D, 0.06D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
		}

		@Override
		void pour(WaterMesh m, double[] cam){
			double tick = tick(), k = GuardianShapes.easeOut((tick - 14) / 36.0D), shut = GuardianShapes.smooth((tick - 58) / 20.0D), f = fade(), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			if (k <= 0 || f <= 0.02D) return;
			for (int i = 0; i < 4; i++) helix(m, cx, cy, cz, -0.2D, (3.4D + 0.7D * i) * k * f, GuardianShapes.lerp(2.6D, 1.0D, shut), GuardianShapes.lerp(1.5D, 0.55D, shut) + 2.5D * (1 - f), 1.3D, -age() * (3.2D + 2.6D * shut) + i * Math.PI / 2, 0.30D * f, i == 3 ? WaterMesh.FOAM : WaterMesh.WATER);
			// what will be it, a column that swells
			double grow = GuardianShapes.smooth((tick - 30) / 20.0D) * (1 - GuardianShapes.smooth((tick - 52) / 12.0D));
			if (grow > 0.02D){
				double[][] c = new double[7][];
				double[] r = new double[7];
				for (int i = 0; i < 7; i++){
					c[i] = new double[]{cx + 0.12D * Math.sin(age() * 5 + i), cy - 0.1D + 2.9D * grow * i / 6.0D, cz + 0.12D * Math.cos(age() * 4 + i)};
					r[i] = i == 6 ? 0 : 0.65D - 0.07D * i + 0.09D * Math.sin(i * 1.8D - age() * 9);
				}
				m.tube(null, c, r, 12, 1, WaterMesh.WATER, 0);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double a = fade() * GuardianShapes.clamp(tick() / 10.0D), wide = 6.5D * GuardianShapes.easeOut(tick() / 24.0D);
			if (a <= 0) return;
			double cx = x - cam[0], cy = y + 0.05D - cam[1], cz = z - cam[2];
			GuardianDraw.ring(t, cx, cy, cz, 0, wide, tint, 0.0D, 0.55D * a, 0.15D * a);
			GuardianDraw.ring(t, cx, cy + 0.01D, cz, wide * 0.97D, wide, tint, 0.8D, 0.9D * a, 0.9D * a);
			ripple(t, cx, cy + 0.02D, cz, wide, 0.7D, tint, 0.9D * a, false);
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double a = fade() * GuardianShapes.clamp(tick() / 16.0D);
			if (a <= 0) return;
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.2D, 0.7D * a);
			GuardianDraw.flat(t, x - cam[0], y + 0.07D - cam[1], z - cam[2], 4.6D * GuardianShapes.overshoot(tick() / 16.0D), age() * 0.8D);
			t.draw();
		}

		@Override
		double dark(){
			return 0.75D * fade();
		}
	}

	/** Below half of its life: the deep comes up out of the ground and climbs into it. */
	static final class Deep extends Wet {
		private final int boss;

		Deep(int boss, double x, double y, double z){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			tones(WaterMesh.ABYSS);
			life = WaterRules.ENRAGE_BURST / 20.0D;
			ink = 0.045D;
		}

		@Override
		void tick(World world){
			EntityWaterGuardian b = boss(boss);
			if (b == null || b.getHealth() <= 0) life = 0;
			backwards(x, y, z, 8, 6, tint);
			for (int i = GuardianBits.many(8); i > 0; i--) GuardianBits.inward(x, y + 1.8D, z, 7, 0.4D, 0.07D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
		}

		@Override
		void pour(WaterMesh m, double[] cam){
			double k = GuardianShapes.clamp(age() / (WaterRules.ENRAGE_BURST / 20.0D)), up = GuardianShapes.smooth(k * 1.5D), shut = GuardianShapes.easeIn(k), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			// tentacles out of the pool, that bend over it as it takes them in
			for (int i = 0; i < 7; i++){
				double a = Math.PI * 2 * i / 7 + age() * 0.9D, foot = 3.6D - 1.6D * shut, tall = (2.6D + 1.4D * h(23, i, 1)) * up;
				double[][] c = new double[12][];
				double[] r = new double[12];
				for (int j = 0; j < 12; j++){
					double q = j / 11.0D, turn = a + q * (0.5D + 1.3D * shut) + 0.12D * Math.sin(age() * 7 - j * 0.6D + i), d = foot * (1 - q * q * (0.25D + 0.6D * shut));
					c[j] = new double[]{cx + Math.cos(turn) * d, cy - 0.1D + tall * Math.sin(q * 2.0D), cz + Math.sin(turn) * d};
					r[j] = j == 11 ? 0 : (0.36D - 0.27D * q) * up;
				}
				m.tube(null, c, r, 9, 1, WaterMesh.WATER, i);
			}
			for (int i = 0; i < 2; i++) helix(m, cx, cy, cz, 0, 4.2D * up, 2.4D - 1.2D * shut, 1.0D, 1.5D, age() * 8 + i * Math.PI, 0.17D * up, WaterMesh.FOAM);
		}

		private double wide(){
			return 5.2D * GuardianShapes.easeOut(age() * 2.2D);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			// the pool itself, black in the middle
			double r = wide(), cx = x - cam[0], cy = y + 0.045D - cam[1], cz = z - cam[2];
			GuardianDraw.ring(t, cx, cy, cz, 0, r * 0.7D, WaterMesh.ABYSS[4], 0, 0.95D, 0.90D);
			GuardianDraw.ring(t, cx, cy, cz, r * 0.7D, r, WaterMesh.ABYSS[1], 0, 0.90D, 0.55D);
			super.marks(t, cam);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double r = wide(), cx = x - cam[0], cy = y + 0.07D - cam[1], cz = z - cam[2];
			GuardianDraw.ring(t, cx, cy, cz, r * 0.95D, r, tint, 0.6D, 0.1D, 0.9D);
			ripple(t, cx, cy, cz, r, 1.7D, tint, 0.8D, true);
		}

		@Override
		double dark(){
			return 0.95D * GuardianShapes.clamp(age() * 2.5D);
		}
	}

	// ---------------------------------------------------------------- needles

	/** The drops that wait behind it in a ring: each is drawn out into a needle, shines, and goes. */
	static final class Drawn extends Wet {
		private final int boss, count;
		private double fades = -1;

		Drawn(int boss, double x, double y, double z, int count, float[][] tones){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.count = count;
			tones(tones);
			life = (WaterRules.fires(count - 1) + 4) / 20.0D;
		}

		@Override
		boolean warns(){
			return true;
		}

		private double tick(){
			return age() * 20;
		}

		private double grown(int i){
			double t = tick();
			return t >= WaterRules.fires(i) ? 0 : GuardianShapes.overshoot((t - WaterRules.NEEDLE_OPEN - i * 0.9D) / 7.0D) * (fades < 0 ? 1 : 1 - GuardianShapes.clamp((age() - fades) / 0.12D));
		}

		/** The place of one, and where it points. */
		private double[][] at(int i, double[] cam){
			EntityWaterGuardian b = boss(boss);
			double[] me = b == null ? new double[]{x, y, z} : WaterScenes.at(b);
			double yaw = b == null ? 0 : b.prevRotationYaw + MathHelper.wrapAngleTo180_float(b.rotationYaw - b.prevRotationYaw) * ArcaneEffects.partial;
			double[] p = WaterRules.drop(i, count, me[0], me[1], me[2], yaw);
			double a = Math.toRadians(yaw), back = 0.55D * GuardianShapes.smooth((tick() - WaterRules.fires(i) + 6) / 5.0D);
			double[] d = GuardianShapes.unit(new double[]{-Math.sin(a), -0.12D, Math.cos(a)});
			return new double[][]{{p[0] - d[0] * back - cam[0], p[1] - cam[1], p[2] - d[2] * back - cam[2]}, d};
		}

		@Override
		void tick(World world){
			EntityWaterGuardian b = boss(boss);
			if (fades < 0 && age() > 0.25D && (b == null || b.getHealth() <= 0 || b.getCurrentAction() != BossActions.VOLLEY)){
				fades = age();
				life = Math.min(life, fades + 0.12D);
			}
			if (fades >= 0 || tick() > WaterRules.NEEDLE_FIRST) return;
			for (int i = 0; i < count; i++) if (GuardianBits.many(3) == 3 || i % 3 == 0){
				double[] p = at(i, new double[]{0, 0, 0})[0];
				GuardianBits.inward(p[0], p[1], p[2], 1.3D, 0.25D, 0.035D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
			}
		}

		@Override
		void pour(WaterMesh m, double[] cam){
			for (int i = 0; i < count; i++){
				double k = grown(i);
				if (k < 0.05D) continue;
				double[][] p = at(i, cam);
				double drawn = GuardianShapes.smooth((tick() - WaterRules.fires(i) + 11) / 9.0D);
				m.drop(p[0][0], p[0][1] + 0.05D * Math.sin(age() * 6 + i), p[0][2], p[1], (0.33D - 0.10D * drawn) * k, 0.6D + 3.2D * drawn, WaterMesh.WATER);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			for (int i = 0; i < count; i++){
				double k = grown(i);
				if (k < 0.05D) continue;
				double[][] p = at(i, cam);
				double[] u = GuardianShapes.unit(GuardianShapes.cross(p[1], new double[]{0, 1, 0})), v = GuardianShapes.cross(u, p[1]);
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int j = 0; j <= 20; j++) for (int e = 0; e < 2; e++){
					double a = Math.PI * 2 * j / 20, w = 0.42D * k * (e == 0 ? 0.80D : 1), c = Math.cos(a) * w, s = Math.sin(a) * w;
					GuardianDraw.colour(t, tint, 0.5D, e == 0 ? 0 : 0.8D * Math.min(1, k));
					t.addVertex(p[0][0] + u[0] * c + v[0] * s, p[0][1] + u[1] * c + v[1] * s, p[0][2] + u[2] * c + v[2] * s);
				}
				t.draw();
			}
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			for (int i = 0; i < count; i++){
				double k = (tick() - WaterRules.fires(i) + 4) / 4.0D;
				if (k <= 0 || k >= 1 || fades >= 0) continue;
				double[] p = at(i, cam)[0];
				GuardianDraw.colour(t, tint, 0.8D, 0.95D);
				GuardianDraw.sprite(t, view, p[0], p[1], p[2], 0.75D * Math.sin(Math.PI * k), k);
			}
		}
	}

	/** A needle of water: long, thin, with a ring of air where it left. */
	static final class Needle extends Wet {
		private final double[] from, to, d;
		private final double fly, length;
		private double end;

		Needle(double[] from, double[] to, double ticks, float[][] tones){
			this.from = from;
			this.to = to;
			tones(tones);
			fly = Math.max(0.05D, ticks / 20.0D);
			end = fly;
			life = fly + 0.2D;
			double[] v = {to[0] - from[0], to[1] - from[1], to[2] - from[2]};
			length = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
			d = GuardianShapes.unit(v);
			x = from[0];
			y = from[1];
			z = from[2];
		}

		@Override
		boolean warns(){
			return true;
		}

		/** Whether it was this one that ended here. */
		boolean ended(double px, double py, double pz){
			double gone = age() / fly * length, along = (px - from[0]) * d[0] + (py - from[1]) * d[1] + (pz - from[2]) * d[2], off = Math.abs(px - from[0] - d[0] * along) + Math.abs(py - from[1] - d[1] * along) + Math.abs(pz - from[2] - d[2] * along);
			if (end < fly || off > 2.5D || Math.abs(along - gone) > 5) return false;
			end = Math.min(end, age());
			life = Math.min(life, age() + 0.05D);
			return true;
		}

		@Override
		void pour(WaterMesh m, double[] cam){
			if (age() >= end) return;
			double gone = age() / fly * length;
			double[] p = {from[0] + d[0] * gone - cam[0], from[1] + d[1] * gone - cam[1], from[2] + d[2] * gone - cam[2]};
			m.drop(p[0], p[1], p[2], d, 0.20D, 7.5D * GuardianShapes.clamp(gone / 2 + 0.2D), WaterMesh.WATER);
			double a = age() * 22;
			double[] u = GuardianShapes.unit(GuardianShapes.cross(d, new double[]{0.1D, 1, 0.2D})), v = GuardianShapes.cross(d, u);
			for (int i = 0; i < 2; i++){
				double[][] c = new double[6][];
				for (int j = 0; j < 6; j++){
					double q = a - j * 1.1D + i * Math.PI, back = -0.15D - 0.24D * j, w = 0.20D;
					c[j] = new double[]{p[0] + d[0] * back + (u[0] * Math.cos(q) + v[0] * Math.sin(q)) * w, p[1] + d[1] * back + (u[1] * Math.cos(q) + v[1] * Math.sin(q)) * w, p[2] + d[2] * back + (u[2] * Math.cos(q) + v[2] * Math.sin(q)) * w};
				}
				m.tube(null, c, new double[]{0, 0.045D, 0.04D, 0.035D, 0.02D, 0}, 4, 1, WaterMesh.FOAM, 0);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double gone = Math.min(end, age()) / fly * length, k = age() / 0.3D;
			t.startDrawingQuads();
			if (age() < end) GuardianDraw.beam(t, new double[]{from[0] + d[0] * gone - cam[0], from[1] + d[1] * gone - cam[1], from[2] + d[2] * gone - cam[2]}, new double[]{from[0] + d[0] * Math.max(0, gone - 5) - cam[0], from[1] + d[1] * Math.max(0, gone - 5) - cam[1], from[2] + d[2] * Math.max(0, gone - 5) - cam[2]}, 0.22D, 0.02D, tint, 0.3D, 0.6D);
			t.draw();
			if (k < 1) hoop(t, new double[]{from[0] - cam[0], from[1] - cam[1], from[2] - cam[2]}, d, 0.3D + 0.8D * GuardianShapes.easeOut(k), 0.14D * (1 - k), tint, 1 - k);
		}
	}

	/** A ring of light across a direction. */
	private static void hoop(Tessellator t, double[] p, double[] d, double r, double half, float[] tint, double alpha){
		double[][] s = ArcaneScenes.across(d);
		t.startDrawing(GL11.GL_TRIANGLE_STRIP);
		for (int i = 0; i <= 28; i++){
			double a = Math.PI * 2 * i / 28;
			for (int e = 0; e < 2; e++){
				double q = r + (e == 0 ? -half : half);
				GuardianDraw.colour(t, tint, 0.6D, e == 0 ? 0 : alpha);
				t.addVertex(p[0] + (s[0][0] * Math.cos(a) + s[1][0] * Math.sin(a)) * q, p[1] + (s[0][1] * Math.cos(a) + s[1][1] * Math.sin(a)) * q, p[2] + (s[0][2] * Math.cos(a) + s[1][2] * Math.sin(a)) * q);
			}
		}
		t.draw();
	}

	// ---------------------------------------------------------------- blades

	/** A crescent of water that flies: lying low and wide, or standing tall and thin. */
	static final class Cut extends Wet {
		private final double dx, dz, reach;
		private final boolean upright;

		Cut(double x, double y, double z, double dx, double dz, boolean upright, double reach, float[][] tones){
			this.x = x;
			this.y = y;
			this.z = z;
			this.dx = dx;
			this.dz = dz;
			this.upright = upright;
			this.reach = reach;
			tones(tones);
			life = (reach - 0.8D) / WaterRules.CUT_SPEED / 20.0D + 0.2D;
		}

		@Override
		boolean warns(){
			return true;
		}

		private double gone(){
			return Math.min(reach, 0.8D + age() * 20 * WaterRules.CUT_SPEED);
		}

		@Override
		void tick(World world){
			if (gone() >= reach) return;
			double g = gone(), px = x + dx * g, pz = z + dz * g;
			for (int i = GuardianBits.many(5); i > 0; i--){
				double s = upright ? GuardianBits.jitter(0.3D) : GuardianBits.jitter(WaterRules.CUT_WIDE);
				GuardianBits.streak(px - dz * s, y + (upright ? 4 * random() : 0.3D), pz + dx * s, -dx * 3 + GuardianBits.jitter(2), 2 + 2 * random(), -dz * 3 + GuardianBits.jitter(2), 0.4D, 0.05D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
			}
		}

		/** A point of the arc, from -1 to 1 along it. */
		private double[] arc(double q, double g, double grow, double[] cam){
			double bow = 1.7D * (1 - q * q) - 1.3D, side = upright ? 0.12D * q : q * WaterRules.CUT_WIDE * grow, up = upright ? 2.0D + q * 2.25D * grow : 0.55D + 0.10D * Math.sin(q * 5 + age() * 12);
			return new double[]{x + dx * (g + bow) - dz * side - cam[0], y + up - cam[1], z + dz * (g + bow) + dx * side - cam[2]};
		}

		@Override
		void pour(WaterMesh m, double[] cam){
			double g = gone(), grow = GuardianShapes.overshoot(age() / 0.16D), left = g >= reach ? 1 - (age() - (reach - 0.8D) / WaterRules.CUT_SPEED / 20) / 0.2D : 1;
			if (left <= 0) return;
			int n = 28;
			double[][][] rings = new double[n + 1][6][];
			double[][] edge = new double[n + 1][];
			double[] r = new double[n + 1];
			for (int i = 0; i <= n; i++){
				double q = i * 2.0D / n - 1, w = Math.pow(Math.max(0, 1 - q * q), 0.7D) * left;
				double[] p = arc(q, g, grow, cam);
				edge[i] = p;
				r[i] = 0.075D * w;
				// thin across, long behind, a sharp edge ahead
				double[] wide = upright ? new double[]{-dz, 0, dx} : new double[]{0, 1, 0};
				double[][] cross = {{0.18D, 0}, {-0.35D, 0.15D}, {-0.95D, 0.10D}, {-1.55D, 0}, {-0.95D, -0.10D}, {-0.35D, -0.15D}};
				for (int j = 0; j < 6; j++){
					// the skin has its outside where it should be both ways
					double[] c = cross[upright ? (6 - j) % 6 : j];
					rings[i][j] = new double[]{p[0] + (dx * c[0] + wide[0] * c[1]) * w, p[1] + wide[1] * c[1] * w, p[2] + (dz * c[0] + wide[2] * c[1]) * w};
				}
			}
			m.loft(rings, WaterMesh.WATER, 0);
			m.tube(null, edge, r, 5, 1, WaterMesh.FOAM, 0);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double g = gone(), left = GuardianShapes.clamp((life - age()) / 0.2D);
			// where it goes, before it is there
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.3D, 0.40D * left);
			double w = upright ? 0.35D : WaterRules.CUT_WIDE;
			for (int s = -1; s <= 1; s += 2) strip(t, g, reach, s * w, 0.05D, cam);
			for (int i = 0; i < 9; i++){
				double q = (i + 0.5D) * 2 / 9 - 1;
				double[] a = arc(q, g - 0.5D, 1, cam), b = arc(q, g - 2.2D - 2 * h(frame(), i, 1), 1, cam);
				GuardianDraw.beam(t, a, b, 0.07D, 0.01D, tint, 0.6D, 0.7D * left);
			}
			t.draw();
		}

		private void strip(Tessellator t, double from, double to, double off, double half, double[] cam){
			double h = y + 0.06D - cam[1], ax = x + dx * from - dz * off - cam[0], az = z + dz * from + dx * off - cam[2], bx = x + dx * to - dz * off - cam[0], bz = z + dz * to + dx * off - cam[2];
			t.addVertex(ax - dz * half, h, az + dx * half);
			t.addVertex(ax + dz * half, h, az - dx * half);
			t.addVertex(bx + dz * half, h, bz - dx * half);
			t.addVertex(bx - dz * half, h, bz + dx * half);
		}
	}

	// ---------------------------------------------------------------- the dive

	/** It is a puddle that runs: a mirror with a wake, and a fin of water before it. */
	static final class Dive extends Wet {
		private final int boss;
		private double dx, dz;

		Dive(int boss, double x, double y, double z, float[][] tones){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			tones(tones);
			life = (WaterRules.DIVE_OUT - WaterRules.DIVE_GO) / 20.0D;
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			EntityWaterGuardian b = boss(boss);
			// what it does may be told a tick later than this
			if (b == null || !b.isMelted() && age() > 0.25D){
				life = 0;
				return;
			}
			dx = GuardianShapes.lerp(dx, b.posX - x, 0.5D);
			dz = GuardianShapes.lerp(dz, b.posZ - z, 0.5D);
			x = b.posX;
			z = b.posZ;
			y = EarthShow.ground(world, x, b.posY, z, 2, 4);
			for (int i = GuardianBits.many(5); i > 0; i--) GuardianBits.streak(x + GuardianBits.jitter(1), y + 0.1D, z + GuardianBits.jitter(1), -dx * 6 + GuardianBits.jitter(2), 2 + 3 * random(), -dz * 6 + GuardianBits.jitter(2), 0.5D, 0.05D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
		}

		@Override
		void pour(WaterMesh m, double[] cam){
			EntityWaterGuardian b = boss(boss);
			if (b == null) return;
			double[] me = at(b);
			double grow = GuardianShapes.overshoot(age() / 0.2D), speed = Math.hypot(dx, dz);
			double[][][] rings = new double[4][18][];
			double[] wide = {1.45D, 1.35D, 0.8D, 0}, high = {-0.02D, 0.09D, 0.16D, 0.20D};
			for (int i = 0; i < 4; i++) for (int j = 0; j < 18; j++){
				double a = Math.PI * 2 * j / 18, r = wide[i] * grow * (1 + 0.12D * Math.sin(a * 3 + age() * 9) + 0.07D * Math.sin(a * 5 - age() * 13));
				rings[i][j] = new double[]{me[0] + Math.sin(a) * r - cam[0], y + high[i] - cam[1], me[2] + Math.cos(a) * r - cam[2]};
			}
			m.loft(rings, WaterMesh.WATER, 0);
			if (speed < 0.05D) return;
			double ux = dx / speed, uz = dz / speed;
			for (int s = -1; s <= 1; s += 2){
				double[][] c = new double[6][];
				for (int j = 0; j < 6; j++){
					double k = j / 5.0D;
					c[j] = new double[]{me[0] + ux * (1.2D - 3.6D * k) - uz * s * (0.2D + 1.6D * k) - cam[0], y + 0.12D + 0.45D * Math.sin(Math.PI * k) - cam[1], me[2] + uz * (1.2D - 3.6D * k) + ux * s * (0.2D + 1.6D * k) - cam[2]};
				}
				m.tube(null, c, new double[]{0, 0.17D, 0.2D, 0.15D, 0.08D, 0}, 6, 1, WaterMesh.FOAM, 0);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			ripple(t, x - cam[0], y + 0.08D - cam[1], z - cam[2], 3, 1.6D, tint, 0.8D, false);
		}
	}

	/** The ground boils inside of a red rim, and then a pillar of water stands there. */
	static final class Geyser extends Wet {
		private final double radius, wait;
		private boolean burst;

		Geyser(double x, double y, double z, double radius, double wait, float[][] tones){
			this.x = x;
			this.y = y;
			this.z = z;
			this.radius = radius;
			this.wait = wait;
			tones(tones);
			life = wait + 0.85D;
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			if (age() < wait){
				for (int i = GuardianBits.many(2); i > 0; i--) GuardianBits.mote(x + GuardianBits.jitter(radius * 0.7D), y + 0.1D, z + GuardianBits.jitter(radius * 0.7D), 0, 1.5D, 0, 0.6D, 0.07D, i == 1 ? GuardianDraw.WHITE : tint);
				return;
			}
			if (burst) return;
			burst = true;
			EarthEffects.add(new Splash(x, y, z, 0.35D + 0.17D * radius, tones));
			GuardianScreen.hit(x, y + 1, z, 0.14D * radius * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 24), tint);
		}

		@Override
		void pour(WaterMesh m, double[] cam){
			double since = age() - wait, k = since / 0.85D, cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			if (since < 0){
				// domes that swell and burst
				for (int i = 0; i < 5; i++){
					double q = (age() * 2.2D + i * 0.37D) % 1.0D, a = i * 2.4D, r = radius * 0.55D * h(7, i, 1);
					m.drop(cx + Math.cos(a) * r, cy, cz + Math.sin(a) * r, new double[]{0, 1, 0}, 0.34D * Math.sin(Math.PI * q) * GuardianShapes.clamp(age() * 4), 0, i % 2 == 0 ? WaterMesh.FOAM : WaterMesh.WATER);
				}
				return;
			}
			double tall = (3.0D + 2.1D * radius) * GuardianShapes.easeOut(since / 0.16D) * (1 - GuardianShapes.easeIn((k - 0.35D) / 0.65D)), wide = radius * 0.62D * (1 - 0.75D * GuardianShapes.smooth(k));
			if (tall < 0.05D) return;
			int n = 16;
			double[][] c = new double[n][];
			double[] r = new double[n];
			for (int i = 0; i < n; i++){
				double q = i / (n - 1.0D), cap = GuardianShapes.clamp((1 - q) / 0.22D);
				// a wide foot, a waist, and a round head
				c[i] = new double[]{cx, cy - 0.1D + tall * q * (1.25D - 0.25D * q), cz};
				r[i] = i == n - 1 ? 0 : wide * (0.72D + 0.55D * Math.exp(-q * 6) + 0.26D * GuardianShapes.smooth((q - 0.45D) / 0.4D)) * Math.sqrt(cap * (2 - cap)) * (1 + 0.05D * Math.sin(q * 16 - since * 30));
			}
			m.tube(null, c, r, 18, 1, WaterMesh.WATER, 0);
			// from the head it falls back all around, in ropes that thin out
			int ropes = AMCore.config.LowGFX() ? 7 : 12;
			for (int i = 0; i < ropes; i++){
				double a = Math.PI * 2 * (i + h(17, i, 1) * 0.5D) / ropes, d = wide * (1.55D + 0.6D * h(17, i, 2) + 1.6D * k), top = tall * (0.90D + 0.08D * h(17, i, 3)), len = Math.min(tall * 0.8D, (0.9D + 1.5D * h(17, i, 4)) * (0.5D + 1.5D * k) * radius * 0.6D), s = Math.sin(a), q = Math.cos(a), w = wide * 0.17D * GuardianShapes.clamp(0.4D + since * 5) * (1 - 0.4D * k);
				double[][] p = new double[8][];
				double[] rs = new double[8];
				for (int j = 0; j < 8; j++){
					double e = j / 7.0D, f = wide * 0.35D + (d - wide * 0.35D) * Math.sin(Math.PI / 2 * e);
					p[j] = new double[]{cx + s * f, cy + top + 0.30D * wide * Math.sin(Math.PI * Math.min(1, e * 1.6D)) - len * e * e * e, cz + q * f};
					rs[j] = j == 0 || j == 7 ? 0 : w * (j == 6 ? 0.8D : 1.1D - 0.5D * e);
				}
				m.tube(null, p, rs, 9, 1, i % 2 == 0 ? WaterMesh.FOAM : WaterMesh.WATER, 0);
			}
			for (int i = 0; i < 2; i++) helix(m, cx, cy, cz, 0, tall * 0.95D, wide * 1.3D, wide * 1.25D, 1.4D, i * Math.PI + since * 14, 0.17D * (1 - k), WaterMesh.FOAM);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double cx = x - cam[0], cy = y + 0.09D - cam[1], cz = z - cam[2];
			if (age() >= wait) return;
			double k = age() / wait, r = radius * GuardianShapes.overshoot(age() / 0.2D);
			GuardianDraw.ring(t, cx, cy, cz, 0, r * k, tint, 0.2D, 0.15D, 0.55D);
			GuardianDraw.ring(t, cx, cy, cz, r * 0.90D, r, GuardianDraw.DANGER, 0.25D, 0.15D, 0.95D);
			GuardianDraw.ring(t, cx, cy, cz, r, r * 1.05D, GuardianDraw.DANGER, 0, 0.9D, 0);
		}
	}

	// ---------------------------------------------------------------- the whirlpool

	static final class Whirl extends Wet {
		private final int boss;
		private double end = -1;

		Whirl(int boss, double x, double y, double z, float[][] tones){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			tones(tones);
			life = WaterRules.SPIN_TO / 20.0D + 0.35D;
		}

		@Override
		boolean warns(){
			return true;
		}

		private double strength(){
			return GuardianShapes.smooth((age() * 20 - 4) / 12.0D) * (end < 0 ? 1 : 1 - GuardianShapes.smooth((age() - end) / 0.3D));
		}

		@Override
		void tick(World world){
			EntityWaterGuardian b = boss(boss);
			boolean on = b != null && b.getHealth() > 0 && b.getCurrentAction() == BossActions.SPINNING && age() * 20 < WaterRules.SPIN_TO;
			if (b != null){
				x = b.posX;
				y = b.posY;
				z = b.posZ;
			}
			if (!on && end < 0 && age() > 0.2D){
				end = age();
				life = Math.min(life, end + 0.3D);
				if (b != null && age() * 20 > WaterRules.SPIN_TO - 3){
					EarthEffects.add(new Splash(x, y, z, 1.0D, tones));
					EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.55D, tint));
				}
			}
			if (end >= 0) return;
			for (int i = GuardianBits.many(9); i > 0; i--){
				double a = random() * Math.PI * 2, r = 3 + (WaterRules.SPIN_PULL - 3) * random(), v = 5;
				GuardianBits.streak(x + Math.cos(a) * r, y + 0.2D + 1.6D * random(), z + Math.sin(a) * r, (-Math.cos(a) + Math.sin(a) * 1.4D) * v, 1.6D, (-Math.sin(a) - Math.cos(a) * 1.4D) * v, 0.5D, 0.05D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			}
		}

		@Override
		void pour(WaterMesh m, double[] cam){
			EntityWaterGuardian b = boss(boss);
			double[] me = b == null ? new double[]{x, y, z} : at(b);
			double k = strength(), cx = me[0] - cam[0], cy = me[1] - cam[1], cz = me[2] - cam[2], a = age() * 13;
			if (k < 0.03D) return;
			for (int i = 0; i < 5; i++) helix(m, cx, cy, cz, 0.05D + 0.15D * i, (1.7D + 0.75D * i) * k, 1.2D + 0.15D * i, (2.9D + 0.28D * (i % 3)) * k, 0.85D, a * (1 + 0.08D * i) + i * 1.256D, 0.26D * k, i % 2 == 1 ? WaterMesh.FOAM : WaterMesh.WATER);
			// a bowl of water that turns around it, open above
			int rows = 6, sides = AMCore.config.LowGFX() ? 16 : 30;
			double[][][] rings = new double[rows * 2][sides][];
			for (int i = 0; i < rows; i++) for (int j = 0; j < sides; j++){
				double q = i / (rows - 1.0D), e = Math.PI * 2 * j / sides, turn = e * 3 + a + q * 3, w = (1.0D + 1.75D * q * q + 0.09D * Math.sin(turn)) * k, high = (0.05D + 1.15D * q + 0.16D * q * Math.sin(turn)) * k, thick = 0.14D * (1 - q * 0.6D) * k;
				rings[i][j] = new double[]{cx + Math.sin(e) * (w + thick), cy + high, cz + Math.cos(e) * (w + thick)};
				rings[rows * 2 - 1 - i][j] = new double[]{cx + Math.sin(e) * (w - thick), cy + high, cz + Math.cos(e) * (w - thick)};
			}
			m.loft(rings, WaterMesh.WATER, a * 0.5D);
			// arms of the pool on the ground
			for (int i = 0; i < 4; i++){
				double[][] c = new double[26][];
				double[] r = new double[26];
				for (int j = 0; j < 26; j++){
					double q = j / 25.0D, w = 1.4D + (WaterRules.SPIN_PULL * 0.75D - 1.4D) * q * k, e = a * 0.45D + i * Math.PI / 2 - q * 2.6D;
					c[j] = new double[]{cx + Math.cos(e) * w, cy + 0.10D, cz + Math.sin(e) * w};
					r[j] = j == 25 ? 0 : 0.24D * (1 - q * 0.8D) * k;
				}
				m.tube(null, c, r, 7, 1, i % 2 == 0 ? WaterMesh.WATER : WaterMesh.FOAM, 0);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = strength(), cx = x - cam[0], cy = y + 0.07D - cam[1], cz = z - cam[2];
			ripple(t, cx, cy, cz, WaterRules.SPIN_PULL, 1.1D, tint, 0.75D * k, true);
			GuardianDraw.ring(t, cx, cy + 0.02D, cz, WaterRules.SPIN_RADIUS * 0.94D, WaterRules.SPIN_RADIUS, GuardianDraw.DANGER, 0.2D, 0.1D, 0.85D * k);
		}
	}

	// ---------------------------------------------------------------- copies, and its fury

	/** A leap of water from it to where one of the three will stand. */
	static final class Split extends Wet {
		private final double[] from, to;
		private boolean there;

		Split(double[] from, double[] to, float[][] tones){
			this.from = from;
			this.to = to;
			tones(tones);
			x = to[0];
			y = to[1];
			z = to[2];
			life = 0.6D;
		}

		private double[] place(double k){
			double c = GuardianShapes.clamp(k), far = Math.hypot(to[0] - from[0], to[2] - from[2]);
			return new double[]{GuardianShapes.lerp(from[0], to[0], c), GuardianShapes.lerp(from[1], to[1], c) + 0.3D + (1.0D + 0.28D * far) * Math.sin(Math.PI * c), GuardianShapes.lerp(from[2], to[2], c)};
		}

		@Override
		void tick(World world){
			if (there || age() < 0.3D) return;
			there = true;
			EarthEffects.add(new Splash(x, y, z, 0.6D, tones));
		}

		@Override
		void pour(WaterMesh m, double[] cam){
			double head = age() / 0.32D;
			int n = 12;
			double[][] c = new double[n][];
			double[] r = new double[n];
			for (int i = 0; i < n; i++){
				double q = i / (n - 1.0D);
				c[i] = place(head - 0.75D * (1 - q));
				for (int j = 0; j < 3; j++) c[i][j] -= cam[j] - 1.0E-3D * i;
				r[i] = i == 0 || i == n - 1 ? 0 : 0.42D * Math.pow(q, 0.7D) * GuardianShapes.clamp((0.6D - age()) / 0.2D);
			}
			if (head < 1.7D) m.tube(null, c, r, 8, 1, WaterMesh.WATER, 0);
		}
	}

	/** Its fury: throws of water in turning arms, each where the server has it too. */
	static final class Chaos extends Wet {
		private final int boss, seed, arms;
		private final double[] ends;
		private final boolean[] gone;

		Chaos(int boss, double x, double y, double z, int seed, int arms, float[][] tones){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.seed = seed;
			this.arms = arms;
			tones(tones);
			ends = new double[WaterRules.bullets(arms)];
			gone = new boolean[ends.length];
			life = (WaterRules.CHAOS_TO + WaterRules.CHAOS_REACH / WaterRules.CHAOS_SPEED) / 20.0D + 0.1D;
			ink = 0.03D;
		}

		@Override
		boolean warns(){
			return true;
		}

		/** Takes away the one that met someone here. */
		boolean ended(double px, double pz){
			int best = -1;
			double least = 2.5D;
			for (int i = 0; i < ends.length; i++){
				double[] b = WaterRules.bullet(seed, arms, i);
				double g = 1 + (age() * 20 - b[0]) * WaterRules.CHAOS_SPEED, off = Math.hypot(x + b[1] * g - px, z + b[2] * g - pz);
				if (g > 1 && !gone[i] && off < least){
					least = off;
					best = i;
				}
			}
			if (best >= 0) gone[best] = true;
			return best >= 0;
		}

		@Override
		void tick(World world){
			EntityWaterGuardian b = boss(boss);
			double tick = age() * 20;
			// when it is stopped, what it has not thrown yet never comes
			if ((b == null || b.getHealth() <= 0 || b.getCurrentAction() != BossActions.CASTING) && tick > 4) for (int i = 0; i < ends.length; i++) if (WaterRules.bullet(seed, arms, i)[0] > tick) gone[i] = true;
			for (int i = 0; i < ends.length; i++){
				double[] d = WaterRules.bullet(seed, arms, i);
				if (ends[i] == 0 && d[0] <= tick + 2){
					double h = y + WaterRules.CHAOS_HIGH;
					MovingObjectPosition hit = world.rayTraceBlocks(Vec3.createVectorHelper(x + d[1], h, z + d[2]), Vec3.createVectorHelper(x + d[1] * (1 + WaterRules.CHAOS_REACH), h, z + d[2] * (1 + WaterRules.CHAOS_REACH)));
					ends[i] = hit == null || hit.hitVec == null ? 1 + WaterRules.CHAOS_REACH : Math.hypot(hit.hitVec.xCoord - x, hit.hitVec.zCoord - z);
				}
				if (!gone[i] && ends[i] > 0 && 1 + (tick - d[0]) * WaterRules.CHAOS_SPEED > ends[i]){
					gone[i] = true;
					if (GuardianBits.many(3) == 3) for (int j = 0; j < 3; j++) GuardianBits.streak(x + d[1] * ends[i], y + WaterRules.CHAOS_HIGH, z + d[2] * ends[i], GuardianBits.jitter(4), 3, GuardianBits.jitter(4), 0.4D, 0.05D, tint);
				}
			}
			if (tick < WaterRules.CHAOS_TO) for (int i = GuardianBits.many(3); i > 0; i--) GuardianBits.inward(x, y + 3, z, 4, 0.3D, 0.06D, WaterBody.CORAL);
		}

		@Override
		void pour(WaterMesh m, double[] cam){
			double tick = age() * 20;
			for (int i = 0; i < ends.length; i++){
				double[] d = WaterRules.bullet(seed, arms, i);
				double g = 1 + (tick - d[0]) * WaterRules.CHAOS_SPEED;
				if (gone[i] || g < 1 || ends[i] > 0 && g > ends[i]) continue;
				m.drop(x + d[1] * g - cam[0], y + WaterRules.CHAOS_HIGH + 0.10D * Math.sin(g * 2 + i) - cam[1], z + d[2] * g - cam[2], new double[]{d[1], 0, d[2]}, 0.33D * GuardianShapes.overshoot((g - 0.6D) / 1.6D), 2.6D, i % (arms * 2) < arms ? WaterMesh.WATER : WaterMesh.FOAM);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double tick = age() * 20, a = GuardianShapes.clamp(tick / 8.0D) * (1 - GuardianShapes.smooth((tick - WaterRules.CHAOS_TO) / 8.0D));
			if (a <= 0) return;
			GuardianDraw.wall(t, x - cam[0], y + 0.05D - cam[1], z - cam[2], 1.6D, 2.2D, 3.2D, WaterBody.CORAL, 0.1D, 0.45D * a, frame());
			ripple(t, x - cam[0], y + 0.06D - cam[1], z - cam[2], 6, 1.8D, tint, 0.7D * a, false);
			// where each of them came through
			t.startDrawingQuads();
			for (int i = 0; i < ends.length; i++){
				double[] d = WaterRules.bullet(seed, arms, i);
				double g = 1 + (tick - d[0]) * WaterRules.CHAOS_SPEED;
				if (gone[i] || g < 1.4D || ends[i] > 0 && g > ends[i]) continue;
				double from = Math.max(1, g - 3.6D), h = y + WaterRules.CHAOS_HIGH - cam[1];
				GuardianDraw.beam(t, new double[]{x + d[1] * (g - 0.3D) - cam[0], h, z + d[2] * (g - 0.3D) - cam[2]}, new double[]{x + d[1] * from - cam[0], h, z + d[2] * from - cam[2]}, 0.20D, 0.02D, tint, 0.35D, 0.55D);
			}
			t.draw();
		}

		@Override
		double dark(){
			double tick = age() * 20;
			return 0.45D * GuardianShapes.clamp(tick / 12.0D) * (1 - GuardianShapes.smooth((tick - WaterRules.CHAOS_TO) / 8.0D));
		}
	}

	// ---------------------------------------------------------------- the great wave

	/** A wall of water with claws of foam, that rises, bends over and runs. There is one gap in it. */
	static final class Wave extends Wet {
		private final double dx, dz, gap, wait;
		private double froze = -1;
		private boolean broke;
		/** Its section: how far ahead and how high, up its back and down its hollow front. */
		private static final double[][] BACK = {{-2.6D, -0.1D}, {-1.7D, 0.6D}, {-0.95D, 1.55D}, {-0.35D, 2.45D}, {0.35D, 2.95D}, {1.05D, 2.85D}, {1.35D, 2.40D}, {0.85D, 2.45D}, {0.35D, 2.05D}, {0.10D, 1.35D}, {0.20D, 0.6D}, {0.60D, -0.1D}};

		Wave(double x, double y, double z, double dx, double dz, double gap, double wait, float[][] tones){
			this.x = x;
			this.y = y;
			this.z = z;
			this.dx = dx;
			this.dz = dz;
			this.gap = gap;
			this.wait = wait;
			tones(tones);
			life = wait + WaterRules.WAVE_REACH / WaterRules.WAVE_SPEED / 20.0D + 0.4D;
			ink = 0.05D;
			alpha = 0.88D;
		}

		@Override
		boolean warns(){
			return true;
		}

		/** It never leaves: it stands as ice, and breaks. */
		void freeze(){
			if (froze >= 0 || age() > wait + 0.1D) return;
			froze = age();
			life = froze + 0.75D;
			tones(WaterMesh.ICE);
		}

		private double now(){
			return froze >= 0 ? froze : age();
		}

		private double front(){
			return froze >= 0 ? 0 : Math.max(0, age() - wait) * 20 * WaterRules.WAVE_SPEED;
		}

		private double tall(){
			return GuardianShapes.overshoot((froze >= 0 ? froze : age()) / wait) * (1 - GuardianShapes.smooth((front() - WaterRules.WAVE_REACH + 5) / 6.0D));
		}

		/** It rounds down to the ground at both of its ends. */
		private double end(double s, double[] part){
			return 0.10D + 0.90D * Math.sqrt(GuardianShapes.clamp(Math.min(s - part[0], part[1] - s) / 1.5D));
		}

		private double lift(double s, double end){
			return end * (1 + 0.10D * Math.sin(s * 1.1D + now() * 7) + 0.07D * Math.sin(s * 2.7D - now() * 5));
		}

		private double[] at(double along, double across, double high, double[] cam){
			return new double[]{x + dx * along - dz * across - cam[0], y + high - cam[1], z + dz * along + dx * across - cam[2]};
		}

		@Override
		void tick(World world){
			if (froze >= 0){
				if (broke || age() < froze + 0.55D) return;
				broke = true;
				for (double s = -WaterRules.WAVE_HALF + 1; s < WaterRules.WAVE_HALF; s += 2.5D){
					if (Math.abs(s - gap) < WaterRules.WAVE_GAP) continue;
					double[] p = at(0, s, 1.4D * tall(), new double[]{0, 0, 0});
					EarthEffects.add(new ArcaneScenes.Shards(p[0], p[1], p[2], 1.2D, 14, 5, 0.4D, 1.0D, WaterBody.PALE));
				}
				life = Math.min(life, age());
				return;
			}
			if (tall() < 0.2D) return;
			double f = front();
			for (int i = GuardianBits.many(12); i > 0; i--){
				double s = GuardianBits.jitter(WaterRules.WAVE_HALF);
				if (Math.abs(s - gap) < WaterRules.WAVE_GAP) continue;
				double[] p = at(f + 1.2D * random(), s, (random() < 0.5D ? 2.8D : 0.2D) * tall(), new double[]{0, 0, 0});
				GuardianBits.streak(p[0], p[1], p[2], dx * 6 + GuardianBits.jitter(3), 2 + 3 * random(), dz * 6 + GuardianBits.jitter(3), 0.5D, 0.07D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
			}
			double[] p = at(f, 0, 0, new double[]{0, 0, 0});
			GuardianScreen.hit(p[0], p[1], p[2], 0.12D * EarthEffects.felt(Minecraft.getMinecraft(), p[0], p[1], p[2], 14), tint);
		}

		@Override
		void pour(WaterMesh m, double[] cam){
			double k = tall(), f = front() - 0.6D;
			if (k < 0.03D) return;
			double[][] parts = {{-WaterRules.WAVE_HALF, gap - WaterRules.WAVE_GAP}, {gap + WaterRules.WAVE_GAP, WaterRules.WAVE_HALF}};
			for (double[] part : parts){
				double wide = part[1] - part[0];
				if (wide < 0.6D) continue;
				int n = Math.max(4, (int)(wide / (AMCore.config.LowGFX() ? 0.8D : 0.42D))), sides = BACK.length;
				double[][][] rings = new double[n + 1][sides][];
				for (int i = 0; i <= n; i++){
					double s = part[0] + wide * i / n, end = end(s, part), lift = k * lift(s, end);
					for (int j = 0; j < sides; j++) rings[i][sides - 1 - j] = at(f + BACK[j][0] * (0.55D + 0.45D * end) + 0.25D * Math.sin(s * 0.8D + now() * 4) * BACK[j][1] / 3, s, BACK[j][1] * lift, cam);
				}
				m.loft(rings, WaterMesh.WATER, 0);
				// the claws: hands of foam that reach over
				int claws = Math.max(2, (int)(wide / 0.62D));
				for (int i = 0; i < claws; i++) for (int q = 0; q < 3; q++){
					double s = part[0] + wide * (i + 0.5D) / claws, own = h(11, (int)Math.floor(s * 7), 1), end = end(s, part), lift = k * lift(s, end);
					if (end < 0.35D) continue;
					double len = (0.55D + 0.75D * own) * (1 - 0.22D * Math.abs(q - 1)), w = 0.15D * (0.7D + 0.6D * own), spread = (q - 1) * 0.17D, curl = 0.10D * Math.sin(now() * 9 + s * 3 + q), reach = f + 1.10D * (0.55D + 0.45D * end);
					m.tube(null, new double[][]{at(reach - 0.55D, s + spread * 0.3D, 2.82D * lift, cam), at(reach + 0.05D, s + spread, 2.92D * lift, cam), at(reach + 0.55D * len + 0.15D, s + spread * 2 + curl, (2.82D - 0.22D * len) * lift, cam), at(reach + 0.80D * len + 0.15D, s + spread * 2.7D + curl * 1.5D, (2.62D - 0.62D * len) * lift, cam), at(reach + 0.62D * len + 0.15D, s + spread * 3 + curl * 2, (2.45D - 1.02D * len) * lift, cam)}, new double[]{w * 0.6D, w * 1.15D, w * 0.95D, w * 0.55D, 0}, 6, 1, WaterMesh.FOAM, 0);
				}
				double[][] c = new double[n + 1][];
				double[] r = new double[n + 1];
				for (int i = 0; i <= n; i++){
					double s = part[0] + wide * i / n;
					c[i] = at(f + 0.75D + 0.15D * Math.sin(s * 3 + now() * 11), s, 0.14D, cam);
					r[i] = i == 0 || i == n ? 0 : (0.30D + 0.10D * Math.sin(s * 4 - now() * 13)) * Math.min(1, k);
				}
				m.tube(null, c, r, 6, 1, WaterMesh.FOAM, 0);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double a = GuardianShapes.clamp(age() * 6) * tall(), f = front();
			if (a <= 0 || froze >= 0) return;
			// the ground it will run over, and the way through
			t.startDrawingQuads();
			double far = Math.min(WaterRules.WAVE_REACH, f + 17), beat = 0.6D + 0.4D * Math.sin(age() * 16);
			flat(t, f + 1, far, gap - WaterRules.WAVE_GAP + 0.2D, gap + WaterRules.WAVE_GAP - 0.2D, WaterBody.PALE, 0.55D * a, cam);
			GuardianDraw.colour(t, GuardianDraw.DANGER, 0.15D, 0);
			flat(t, f + 1, far, -WaterRules.WAVE_HALF, gap - WaterRules.WAVE_GAP, GuardianDraw.DANGER, 0.22D * beat * a, cam);
			flat(t, f + 1, far, gap + WaterRules.WAVE_GAP, WaterRules.WAVE_HALF, GuardianDraw.DANGER, 0.22D * beat * a, cam);
			t.draw();
		}

		private void flat(Tessellator t, double from, double to, double a, double b, float[] c, double alpha, double[] cam){
			if (b <= a || to <= from) return;
			double[][] p = {at(from, a, 0.06D, cam), at(from, b, 0.06D, cam), at(to, b, 0.06D, cam), at(to, a, 0.06D, cam)};
			for (int i = 0; i < 4; i++){
				GuardianDraw.colour(t, c, 0.2D, i < 2 ? alpha : 0);
				t.addVertex(p[i][0], p[i][1], p[i][2]);
			}
		}
	}

	// ---------------------------------------------------------------- the flood

	/** The whole place under water: a skin that rises, with light that runs over it. Frost makes it a floor of ice that breaks. */
	static final class Flood extends EarthScenes.Scene {
		private final double radius, lasts;
		private final int boss;
		private double end = -1, stood;
		private boolean ice, broke;
		private float[][] tones;
		/** Who looks, from its middle: around their eyes it is calm, or its waves would go through them. */
		private double lookX, lookZ;

		Flood(int boss, double x, double y, double z, double radius, double lasts, float[][] tones){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.radius = radius;
			this.lasts = lasts;
			this.tones = tones;
			tint = WaterScenes.tint(tones);
			life = lasts + 1.2D;
		}

		@Override
		boolean warns(){
			return true;
		}

		private double high(){
			if (ice) return stood;
			double all = WaterRules.flood(age() * 20, (lasts - age()) * 20);
			return end < 0 ? all : stood * (1 - GuardianShapes.smooth((age() - end) / 1.0D));
		}

		void end(boolean frozen){
			if (end >= 0) return;
			stood = high();
			end = age();
			ice = frozen;
			if (frozen) tint = WaterBody.PALE;
			life = end + (frozen ? 2.2D : 1.1D);
		}

		@Override
		void tick(World world){
			EntityWaterGuardian b = boss(boss);
			if (b == null) end(false);
			if (ice && !broke && age() - end > 1.7D){
				broke = true;
				for (int i = 0; i < 6; i++){
					double a = i * Math.PI / 3, r = i == 0 ? 0 : radius * 0.55D;
					EarthEffects.add(new ArcaneScenes.Shards(x + Math.cos(a) * r, y + stood, z + Math.sin(a) * r, 3.5D, 40, 5, 0.5D, 1.2D, WaterBody.PALE));
				}
				life = Math.min(life, age());
			}
			if (ice) return;
			// whoever looks from under it sees blue
			Entity me = Minecraft.getMinecraft().thePlayer;
			if (Math.hypot(me.posX - x, me.posZ - z) < radius && me.posY < y + high() + 0.05D) GuardianScreen.darken(0.9D, tint);
			for (int i = GuardianBits.many(3); i > 0; i--){
				double a = random() * Math.PI * 2, r = radius * Math.sqrt(random());
				GuardianBits.mote(x + Math.cos(a) * r, y + 0.2D, z + Math.sin(a) * r, 0, 0.9D, 0, 1.2D, 0.05D, i == 1 ? GuardianDraw.WHITE : tint);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double high = high();
			if (high < 0.03D) return;
			lookX = cam[0] - x;
			lookZ = cam[2] - z;
			int rings = AMCore.config.LowGFX() ? 12 : 22, sides = AMCore.config.LowGFX() ? 32 : 64;
			double time = ice ? 0 : age(), grow = GuardianShapes.easeOut(age() / 0.9D);
			float[][] of = ice ? WaterBody.mix(tones, WaterMesh.ICE, (age() - end) / 0.25D) : tones;
			double[][] before = null;
			t.startDrawingQuads();
			for (int i = 0; i <= rings; i++){
				double[][] now = new double[sides + 1][];
				for (int j = 0; j <= sides; j++){
					double a = Math.PI * 2 * (j % sides) / sides, r = radius * grow * i / rings;
					now[j] = new double[]{x + Math.cos(a) * r - cam[0], y + shore(r, radius * grow) * (high + lift(a, r, time)) + 0.04D - cam[1], z + Math.sin(a) * r - cam[2], ice ? h(5, i, j % sides) : 0.5D + 2.4D * lift(a, r, time)};
				}
				if (before != null) for (int j = 0; j < sides; j++){
					skin(t, before[j], of);
					skin(t, now[j], of);
					skin(t, now[j + 1], of);
					skin(t, before[j + 1], of);
				}
				before = now;
			}
			t.draw();
			// lines of foam that go around on it, broken, as they are drawn in anime; on ice they are cracks
			t.startDrawingQuads();
			for (int k = 0; k < (AMCore.config.LowGFX() ? 7 : 13); k++){
				double turn = time * (k % 2 == 0 ? 0.16D : -0.11D), from = h(21, k, 1) * 6;
				double[] last = null;
				for (int j = 0; j <= 200; j++){
					double a = Math.PI * 2 * j / 200, q = a * (2 + k % 3) + from, r = radius * grow * ((k + 0.7D) / 13.5D) + 0.45D * Math.sin(q * 2 + time * 1.4D) + 0.16D * Math.sin(q * 4 - time * 2);
					double wide = Math.max(0, Math.sin(q + time * 0.5D) + 0.25D) * (ice ? 0.05D : 0.11D), b = a + turn;
					double[] p = {Math.cos(b), Math.sin(b), Math.min(r, radius), wide, y + shore(Math.min(r, radius), radius * grow) * (high + lift(b, Math.min(r, radius), time)) + 0.07D - cam[1]};
					if (last != null && (wide > 0 || last[3] > 0) && r > 0.4D){
						GuardianDraw.colour(t, of[3], 0.2D, 0.85D);
						t.addVertex(x + last[0] * (last[2] - last[3]) - cam[0], last[4], z + last[1] * (last[2] - last[3]) - cam[2]);
						t.addVertex(x + last[0] * (last[2] + last[3]) - cam[0], last[4], z + last[1] * (last[2] + last[3]) - cam[2]);
						t.addVertex(x + p[0] * (p[2] + p[3]) - cam[0], p[4], z + p[1] * (p[2] + p[3]) - cam[2]);
						t.addVertex(x + p[0] * (p[2] - p[3]) - cam[0], p[4], z + p[1] * (p[2] - p[3]) - cam[2]);
					}
					last = p;
				}
			}
			t.draw();
		}

		/** It comes down to the ground where it ends. */
		private static double shore(double r, double edge){
			return Math.sqrt(GuardianShapes.clamp((edge - r) / 1.5D));
		}

		private double lift(double a, double r, double time){
			if (ice) return 0.10D * h(5, (int)(r * 2), (int)(a * 10));
			double px = Math.cos(a) * r, pz = Math.sin(a) * r;
			return GuardianShapes.smooth(Math.hypot(px - lookX, pz - lookZ) / 5.0D) * (0.11D * Math.sin(px * 0.9D + time * 2.1D + 0.8D * Math.sin(pz * 0.5D)) + 0.09D * Math.sin(pz * 1.1D - time * 1.7D + Math.sin(px * 0.6D)));
		}

		private void skin(Tessellator t, double[] p, float[][] of){
			double shine = GuardianShapes.clamp(p[3]);
			GuardianDraw.colour(t, shine < 0.5D ? GuardianDraw.mix(of[0], of[1], shine * 2) : GuardianDraw.mix(of[1], of[2], shine * 1.7D - 0.85D), 0, ice ? 0.88D : 0.62D);
			t.addVertex(p[0], p[1], p[2]);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double high = high(), a = GuardianShapes.clamp(high);
			if (a <= 0 || ice) return;
			double r = radius * GuardianShapes.easeOut(age() / 0.9D);
			GuardianDraw.ring(t, x - cam[0], y + high + 0.1D - cam[1], z - cam[2], r * 0.97D, r, tint, 0.7D, 0.1D, 0.8D * a);
		}

		@Override
		double dark(){
			return ice ? 0 : 0.35D * GuardianShapes.clamp(high());
		}
	}

	// ---------------------------------------------------------------- the dragon

	/** A dragon of water: its head goes where the server says, and its body where its head was. */
	static final class Dragon extends Wet {
		final int boss;
		private final List<double[]> path = new ArrayList<double[]>();
		private double heard;
		private double[] way = {0, 0, 1};
		boolean over;

		Dragon(int boss, double x, double y, double z, float[][] tones){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			tones(tones);
			life = 10;
			ink = 0.045D;
		}

		@Override
		boolean warns(){
			return true;
		}

		void at(double[] v){
			EntityWaterGuardian b = path.isEmpty() ? boss(boss) : null;
			// it leaves with its neck still in the hands that called it
			if (b != null) for (int i = 0; i < 9; i++){
				double q = i / 9.0D, bow = 1.3D * Math.sin(Math.PI * q);
				path.add(new double[]{GuardianShapes.lerp(b.posX, v[1], q) - v[4] * bow, GuardianShapes.lerp(b.posY + 2.4D, v[2], q), GuardianShapes.lerp(b.posZ, v[3], q) - v[6] * bow});
			}
			path.add(new double[]{v[1], v[2], v[3]});
			way = new double[]{v[4], v[5], v[6]};
			if (path.size() > 26) path.remove(0);
			x = v[1];
			y = v[2];
			z = v[3];
			heard = age();
		}

		void end(){
			over = true;
			life = Math.min(life, age() + 0.35D);
		}

		@Override
		void tick(World world){
			EntityWaterGuardian b = boss(boss);
			if (path.isEmpty()){
				if (b == null || b.getHealth() <= 0 || b.getCurrentAction() != BossActions.BEAM) end();
				else {
					x = b.posX;
					y = b.posY;
					z = b.posZ;
					for (int i = GuardianBits.many(8); i > 0; i--) GuardianBits.inward(x, y + 5, z, 7, 0.4D, 0.06D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
				}
				return;
			}
			if (age() - heard > 1.0D) end();
			for (int i = GuardianBits.many(5); i > 0; i--) GuardianBits.streak(x + GuardianBits.jitter(1), y + GuardianBits.jitter(1), z + GuardianBits.jitter(1), -way[0] * 5 + GuardianBits.jitter(3), GuardianBits.jitter(3), -way[2] * 5 + GuardianBits.jitter(3), 0.5D, 0.06D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
		}

		@Override
		void pour(WaterMesh m, double[] cam){
			double thick = over ? GuardianShapes.clamp((life - age()) / 0.35D) : 1;
			if (path.isEmpty()){
				// it winds over the hands that call it
				double k = GuardianShapes.smooth(age() * 20 / WaterRules.DRAGON_FLY) * thick;
				EntityWaterGuardian b = boss(boss);
				double[] me = b == null ? new double[]{x, y, z} : WaterScenes.at(b);
				for (int i = 0; i < 3; i++) helix(m, me[0] - cam[0], me[1] - cam[1], me[2] - cam[2], 2.6D, 3.2D + (2.0D + 0.5D * i) * k, 2.0D * k, 0.6D * k, 1.2D, age() * 9 + i * 2.09D, 0.34D * k, i == 2 ? WaterMesh.FOAM : WaterMesh.WATER);
				// and its head comes up out of that, looking where it will go
				double born = GuardianShapes.overshoot((age() * 20 - WaterRules.DRAGON_FLY * 0.45D) / 9.0D) * thick;
				if (born < 0.05D || b == null) return;
				double yaw = Math.toRadians(b.rotationYaw);
				way = new double[]{-Math.sin(yaw), 0.12D * Math.sin(age() * 5), Math.cos(yaw)};
				double[] top = {me[0] - cam[0] + way[0] * 1.2D, me[1] - cam[1] + 5.0D, me[2] - cam[2] + way[2] * 1.2D};
				m.tube(null, new double[][]{{me[0] - cam[0] - way[0] * 0.4D, me[1] - cam[1] + 2.9D, me[2] - cam[2] - way[2] * 0.4D}, {me[0] - cam[0] - way[0] * 0.9D, me[1] - cam[1] + 3.7D, me[2] - cam[2] - way[2] * 0.9D}, {me[0] - cam[0] - way[0] * 0.5D, me[1] - cam[1] + 4.7D, me[2] - cam[2] - way[2] * 0.5D}, {top[0], top[1], top[2]}}, new double[]{0, 0.6D * born, 0.85D * born, 0.95D * born}, 12, 1, WaterMesh.WATER, 0);
				head(m, top, HEAD * born);
				return;
			}
			int n = path.size();
			double part = GuardianShapes.clamp((age() - heard) / 0.05D);
			// drawn one tick late, so that it never jumps
			double[][] c = new double[n][];
			for (int i = 0; i < n; i++){
				double[] a = path.get(Math.max(0, i - 1)), b = path.get(i);
				double back = (n - 1 - i), s = 0.62D * Math.min(1, back / 6) * Math.sin(back * 0.62D - age() * 9);
				c[i] = new double[]{GuardianShapes.lerp(a[0], b[0], part) - cam[0] + s * way[2], GuardianShapes.lerp(a[1], b[1], part) - cam[1] + 0.6D * s, GuardianShapes.lerp(a[2], b[2], part) - cam[2] - s * way[0]};
			}
			double[] r = new double[n];
			for (int i = 0; i < n; i++){
				double q = (n - 1.0D - i) / 25.0D;
				r[i] = i == 0 ? 0 : 1.0D * thick * (1 - 0.88D * q * q) * (0.92D + 0.08D * Math.sin(i * 1.9D + age() * 12));
			}
			if (n > 2) m.tube(null, c, r, 14, 1, WaterMesh.WATER, 0);
			// a pale belly, which is what whoever stands under it sees
			if (n > 6){
				double[][] under = new double[n - 1][];
				double[] rs = new double[n - 1];
				for (int i = 0; i < n - 1; i++){
					under[i] = new double[]{c[i][0], c[i][1] - r[i] * 0.34D, c[i][2]};
					rs[i] = i == 0 ? 0 : r[i] * 0.76D;
				}
				m.tube(null, under, rs, 10, 0.9D, WaterMesh.FOAM, 0);
			}
			// a mane along its back
			for (int i = 3; i < n - 1; i += 2){
				double[] p = c[i], q = c[i - 1], d = GuardianShapes.unit(new double[]{q[0] - p[0], q[1] - p[1], q[2] - p[2]});
				double s = r[i];
				m.tube(null, new double[][]{{p[0], p[1] + s * 0.7D, p[2]}, {p[0] + d[0] * 0.45D, p[1] + s * 1.45D, p[2] + d[2] * 0.45D}, {p[0] + d[0] * 1.3D, p[1] + s * 1.85D, p[2] + d[2] * 1.3D}}, new double[]{s * 0.42D, s * 0.28D, 0}, 5, 0.6D, WaterMesh.FOAM, 0);
			}
			// its two short arms, that paddle
			if (n > 9) for (int s = -1; s <= 1; s += 2){
				double[] p = c[n - 6], l = GuardianShapes.unit(GuardianShapes.cross(new double[]{0, 1, 0}, way));
				double swing = 0.4D * Math.sin(age() * 9 + s), w = r[n - 6];
				double[] elbow = {p[0] + l[0] * s * w * 1.7D, p[1] - w * 0.9D, p[2] + l[2] * s * w * 1.7D}, hand = {elbow[0] + way[0] * (0.7D + swing), elbow[1] - 0.45D, elbow[2] + way[2] * (0.7D + swing)};
				m.tube(null, new double[][]{{p[0] + l[0] * s * w * 0.6D, p[1] - w * 0.4D, p[2] + l[2] * s * w * 0.6D}, elbow, hand}, new double[]{0.26D * thick, 0.20D * thick, 0.12D * thick}, 7, 1, WaterMesh.WATER, 0);
				for (int i = -1; i <= 1; i++) m.tube(null, new double[][]{hand, {hand[0] + way[0] * 0.3D + l[0] * i * 0.22D, hand[1] + 0.05D, hand[2] + way[2] * 0.3D + l[2] * i * 0.22D}, {hand[0] + way[0] * 0.55D + l[0] * i * 0.30D, hand[1] - 0.25D, hand[2] + way[2] * 0.55D + l[2] * i * 0.30D}}, new double[]{0.10D * thick, 0.09D * thick, 0}, 5, 1, WaterMesh.FOAM, 0);
			}
			head(m, c[n - 1], HEAD * thick);
		}

		private static final double HEAD = 1.45D;

		private double[] frame(double[] p, double size){
			double[] f = GuardianShapes.unit(way), s = GuardianShapes.unit(GuardianShapes.cross(new double[]{0, 1, 0}, f)), u = GuardianShapes.cross(f, s);
			return new double[]{s[0] * size, u[0] * size, f[0] * size, p[0], s[1] * size, u[1] * size, f[1] * size, p[1], s[2] * size, u[2] * size, f[2] * size, p[2]};
		}

		private void head(WaterMesh m, double[] p, double size){
			double[] at = frame(p, size);
			double o = 0.36D + 0.16D * Math.sin(age() * 8);
			// a long snout over an open jaw, with pale lips
			rope(m, at, new double[][]{{0, 0.05D, -0.9D}, {0, 0.15D, -0.4D}, {0, 0.30D, 0.05D}, {0, 0.26D, 0.45D}, {0, 0.18D, 0.95D}, {0, 0.19D, 1.5D}, {0, 0.15D, 1.85D}, {0, 0.10D, 1.98D}}, new double[]{0.55D, 0.64D, 0.60D, 0.45D, 0.33D, 0.33D, 0.24D, 0}, 12, 1.2D, WaterMesh.WATER);
			rope(m, at, new double[][]{{0, -0.10D, -0.4D}, {0, -0.36D - 0.2D * o, 0.25D}, {0, -0.40D - 0.7D * o, 0.9D}, {0, -0.32D - 1.1D * o, 1.5D}, {0, -0.24D - 1.2D * o, 1.68D}}, new double[]{0.30D, 0.30D, 0.21D, 0.15D, 0}, 10, 1.25D, WaterMesh.WATER);
			rope(m, at, new double[][]{{0, -0.36D - 1.1D * o, 1.42D}, {0, -0.68D - 1.0D * o, 1.28D}, {0, -0.98D - 0.8D * o, 0.80D}, {0, -0.98D - 0.7D * o, 0.35D}}, new double[]{0.09D, 0.16D, 0.10D, 0}, 6, 0.8D, WaterMesh.FOAM);
			// a mane that streams back from its cheeks
			for (int i = 0; i < 11; i++){
				double a = Math.PI * (i / 10.0D * 1.5D - 0.25D), sx = Math.cos(a), sy = Math.sin(a), wag = 0.14D * Math.sin(age() * 11 + i * 1.7D), len = 1.0D + 0.55D * (i % 2);
				rope(m, at, new double[][]{{sx * 0.45D, sy * 0.45D + 0.1D, -0.25D}, {sx * 0.88D, sy * 0.88D + 0.1D, -0.55D}, {sx * (1.05D + wag), sy * (1.05D + wag) + 0.1D, -0.55D - 0.65D * len}, {sx * (0.85D + 2 * wag), sy * (0.9D + wag) + 0.2D, -0.55D - 1.4D * len}}, new double[]{0.16D, 0.21D, 0.13D, 0}, 6, 0.8D, i % 2 == 0 ? WaterMesh.FOAM : WaterMesh.WATER);
			}
			for (int s = -1; s <= 1; s += 2){
				rope(m, at, new double[][]{{0, 0.02D, 1.96D}, {s * 0.30D, -0.02D, 1.72D}, {s * 0.36D, -0.08D, 1.05D}, {s * 0.50D, -0.16D, 0.45D}, {s * 0.66D, 0.02D, -0.1D}}, new double[]{0.05D, 0.075D, 0.075D, 0.08D, 0}, 6, 1, WaterMesh.FOAM);
				rope(m, at, new double[][]{{s * 0.08D, 0.46D, 1.62D}, {s * 0.20D, 0.58D, 1.50D}, {s * 0.24D, 0.48D, 1.25D}}, new double[]{0, 0.075D, 0}, 6, 1, WaterMesh.FOAM);
				// the brow, which frowns
				rope(m, at, new double[][]{{s * 0.16D, 0.46D, 1.05D}, {s * 0.42D, 0.64D, 0.72D}, {s * 0.68D, 0.80D, 0.25D}, {s * 0.86D, 1.05D, -0.40D}}, new double[]{0, 0.12D, 0.13D, 0}, 7, 1, WaterMesh.FOAM);
				// horns with a branch each
				rope(m, at, new double[][]{{s * 0.28D, 0.72D, 0}, {s * 0.46D, 1.25D, -0.45D}, {s * 0.66D, 1.50D, -1.15D}, {s * 0.56D, 1.95D, -1.75D}}, new double[]{0.15D, 0.13D, 0.085D, 0}, 7, 1, WaterMesh.FOAM);
				rope(m, at, new double[][]{{s * 0.52D, 1.35D, -0.65D}, {s * 0.78D, 1.70D, -0.70D}, {s * 0.84D, 2.05D, -0.98D}}, new double[]{0.09D, 0.075D, 0}, 6, 1, WaterMesh.FOAM);
				double w = 0.35D * Math.sin(age() * 6 + s);
				rope(m, at, new double[][]{{s * 0.26D, 0.14D, 1.75D}, {s * 0.85D, 0.30D + w * 0.4D, 1.70D}, {s * 1.45D, 0.05D + w, 0.9D}, {s * 1.55D, 0.30D - w, -0.3D}, {s * 1.9D, 0.1D + w, -1.3D}}, new double[]{0.07D, 0.065D, 0.05D, 0.035D, 0}, 5, 1, WaterMesh.FOAM);
				for (int i = 0; i < 4; i++){
					double z = 1.72D - 0.33D * i, x = s * (0.24D + 0.045D * i), long_ = i == 0 ? 0.48D : 0.27D;
					rope(m, at, new double[][]{{x, -0.02D, z}, {x, -0.04D - long_ * 0.6D, z}, {x * 0.95D, -0.04D - long_, z - 0.10D}}, new double[]{0.085D, 0.06D, 0}, 5, 1, WaterMesh.FOAM);
				}
				rope(m, at, new double[][]{{s * 0.15D, -0.20D - 1.05D * o, 1.42D}, {s * 0.17D, 0.05D - 1.05D * o, 1.42D}, {s * 0.16D, 0.20D - 1.05D * o, 1.36D}}, new double[]{0.075D, 0.055D, 0}, 5, 1, WaterMesh.FOAM);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			if (path.isEmpty() || over) return;
			double part = GuardianShapes.clamp((age() - heard) / 0.05D);
			double[] a = path.get(Math.max(0, path.size() - 2)), b = path.get(path.size() - 1);
			double[] at = frame(new double[]{GuardianShapes.lerp(a[0], b[0], part) - cam[0], GuardianShapes.lerp(a[1], b[1], part) - cam[1], GuardianShapes.lerp(a[2], b[2], part) - cam[2]}, HEAD);
			t.startDrawingQuads();
			for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 2; i++){
				GuardianDraw.colour(t, WaterBody.CORAL, i == 0 ? 0 : 0.6D, i == 0 ? 0.7D : 1);
				double w = i == 0 ? 0.30D : 0.15D;
				double[] front = GuardianShapes.apply(at, s * 0.40D, 0.36D, 0.92D), middle = GuardianShapes.apply(at, s * 0.60D, 0.46D, 0.55D), back = GuardianShapes.apply(at, s * 0.72D, 0.60D, 0.14D);
				GuardianDraw.line(t, front, middle, 0.02D, w);
				GuardianDraw.line(t, middle, back, w, 0.01D);
			}
			t.draw();
		}

		@Override
		double dark(){
			return over ? 0 : 0.4D * GuardianShapes.clamp(age());
		}
	}

	// ---------------------------------------------------------------- ice

	/** Spikes of ice around it while it cannot move. */
	static final class Spikes extends Wet {
		private final int boss;
		private double end = -1;

		Spikes(int boss, double x, double y, double z){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			tones(WaterMesh.ICE);
			alpha = 0.9D;
			life = WaterRules.FROZEN_END / 20.0D + 0.5D;
		}

		@Override
		void tick(World world){
			EntityWaterGuardian b = boss(boss);
			if (end >= 0 || age() < 0.3D || b != null && b.isFrozen()) return;
			end = age();
			life = end + 0.05D;
			EarthEffects.add(new ArcaneScenes.Shards(x, y + 0.8D, z, 1.4D, 50, 7, 0.34D, 1.0D, WaterBody.PALE));
		}

		@Override
		void pour(WaterMesh m, double[] cam){
			for (int i = 0; i < 15; i++){
				double a = Math.PI * 2 * (i + 0.5D * h(13, i, 1)) / 15, r = 0.7D + 0.9D * h(13, i, 2), tall = (0.6D + 1.5D * h(13, i, 3)) * GuardianShapes.overshoot((age() - 0.02D * i) / 0.16D), w = 0.13D + 0.13D * h(13, i, 4);
				if (tall < 0.03D) continue;
				double cx = x + Math.cos(a) * r - cam[0], cz = z + Math.sin(a) * r - cam[2], cy = y - cam[1], ox = Math.cos(a) * 0.5D * tall, oz = Math.sin(a) * 0.5D * tall;
				m.tube(null, new double[][]{{cx, cy - 0.2D, cz}, {cx + ox * 0.6D, cy + tall * 0.62D, cz + oz * 0.6D}, {cx + ox, cy + tall, cz + oz}}, new double[]{w * 1.2D, w, 0}, 5, 1, WaterMesh.WATER, i);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			GuardianDraw.ring(t, x - cam[0], y + 0.06D - cam[1], z - cam[2], 0, 3.4D * GuardianShapes.easeOut(age() / 0.3D), WaterBody.PALE, 0.4D, 0.5D, 0.05D);
		}
	}

	// ---------------------------------------------------------------- dying

	/** The rain goes back to the sky, it becomes one drop, and the drop breaks. What is left is a rainbow. */
	static final class Death extends Wet {
		private boolean burst;
		private final double turn;
		private static final int[] BOW = {0xFF4A4A, 0xFFA23A, 0xFFF05A, 0x5CFF7A, 0x4AB8FF, 0xB06CFF};

		Death(double x, double y, double z){
			this.x = x;
			this.y = y;
			this.z = z;
			tones(WaterMesh.SEA);
			life = WaterRules.DIE_BURST / 20.0D + 5.0D;
			Minecraft mc = Minecraft.getMinecraft();
			// across the way it is looked at from
			turn = Math.atan2(z - mc.thePlayer.posZ, x - mc.thePlayer.posX) + Math.PI / 2;
		}

		private double tick(){
			return age() * 20;
		}

		@Override
		void tick(World world){
			double tick = tick(), near = EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 48);
			if (tick < WaterRules.DIE_BURST){
				backwards(x, y, z, 14, (int)(3 + tick / 7), tint);
				if (tick > 50) for (int i = GuardianBits.many(9); i > 0; i--) GuardianBits.inward(x, y + WaterBody.BALL, z, 8, 0.35D, 0.07D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
				return;
			}
			if (burst) return;
			burst = true;
			double cy = y + WaterBody.BALL;
			EarthEffects.add(new Splash(x, y, z, 1.6D, tones));
			EarthEffects.add(new EarthScenes.Shout(x, cy, z, WaterBody.PALE, 1.4D));
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 1.0D, tint));
			for (int i = GuardianBits.many(90); i > 0; i--) GuardianBits.streak(x, cy, z, GuardianBits.jitter(16), 4 + GuardianBits.jitter(14), GuardianBits.jitter(16), 1.1D, 0.08D, i % 3 == 0 ? GuardianDraw.WHITE : GuardianDraw.rgb(BOW[i % 6]));
			GuardianScreen.hit(x, cy, z, 1.1D * near, WaterBody.PALE);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			super.marks(t, cam);
			if (tick() > WaterRules.DIE_BURST) bow(t, x - cam[0], y - cam[1], z - cam[2]);
		}

		@Override
		void pour(WaterMesh m, double[] cam){
			double tick = tick(), k = GuardianShapes.smooth((tick - 24) / 24.0D) * (1 - GuardianShapes.easeIn((tick - 78) / 24.0D));
			if (k < 0.03D || tick > WaterRules.DIE_BURST) return;
			// everything around is drawn in
			for (int i = 0; i < 6; i++) helix(m, x - cam[0], y - cam[1], z - cam[2], 0.05D, WaterBody.BALL + 0.4D * Math.sin(i * 2), 5.5D * k + 0.6D, 0.9D * k, 0.7D, -age() * 5 + i * Math.PI / 3, 0.24D * k, i % 2 == 0 ? WaterMesh.WATER : WaterMesh.FOAM);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double tick = tick();
			if (tick < WaterRules.DIE_BURST) ripple(t, x - cam[0], y + 0.06D - cam[1], z - cam[2], 9, 0.9D, tint, 0.8D * GuardianShapes.clamp(tick / 20.0D), true);
		}

		/** Painted over the sky, which would wash it out as light. */
		private void bow(Tessellator t, double cx, double cy, double cz){
			double since = age() - WaterRules.DIE_BURST / 20.0D, a = GuardianShapes.smooth((since - 0.5D) / 0.8D) * (1 - GuardianShapes.smooth((since - 3.4D) / 1.5D)), shown = GuardianShapes.easeOut((since - 0.5D) / 1.3D);
			if (a <= 0) return;
			double c = Math.cos(turn), s = Math.sin(turn);
			for (int i = 0; i < 6; i++){
				double r = 9.6D - 0.42D * i;
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int j = 0; j <= 48; j++){
					double q = j / 48.0D * shown, b = Math.PI * q, fade = Math.min(1, Math.min(q, 1 - q) * 5 + 0.05D);
					for (int e = 0; e < 2; e++){
						double w = r - e * 0.44D;
						GuardianDraw.colour(t, GuardianDraw.rgb(BOW[i]), 0.1D, 0.50D * a * fade);
						t.addVertex(cx - Math.cos(b) * w * c, cy - 1 + Math.sin(b) * w, cz - Math.cos(b) * w * s);
					}
				}
				t.draw();
			}
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double k = (tick() - 84) / 22.0D;
			if (k <= 0 || k >= 1) return;
			GuardianDraw.colour(t, tint, 0.8D, 0.9D);
			GuardianDraw.sprite(t, view, x - cam[0], y + WaterBody.BALL - cam[1], z - cam[2], 0.5D + 3.5D * GuardianShapes.easeIn(k), 2 * k);
		}

		@Override
		double dark(){
			double tick = tick();
			return tick < WaterRules.DIE_BURST ? 0.8D * GuardianShapes.clamp(tick / 24.0D) : 0;
		}
	}
}

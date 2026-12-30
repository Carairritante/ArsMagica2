package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.EntityAirGuardian;
import am2.bosses.air.AirRules;
import am2.bosses.earth.EarthShow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** Each thing the Air Guardian does to the air around it, as a picture that knows its own age. Wind is drawn as in ink: broad pale bands with a dark edge. */
final class AirScenes {
	private static final float[] INK = {0.05F, 0.09F, 0.24F}, THUNDER = {0.16F, 0.20F, 0.36F};

	private AirScenes(){}

	private static double h(long seed, int a, int b){
		return GuardianShapes.hash(seed, a, b);
	}

	private static long frame(){
		return (long)Math.floor(GuardianDraw.now() * 12.0D);
	}

	private static double random(){
		return GuardianBits.RANDOM.nextDouble();
	}

	static EntityAirGuardian boss(int id){
		World world = Minecraft.getMinecraft().theWorld;
		Entity e = world == null ? null : world.getEntityByID(id);
		return e instanceof EntityAirGuardian && !e.isDead ? (EntityAirGuardian)e : null;
	}

	static boolean doing(int id, BossActions action){
		EntityAirGuardian b = boss(id);
		return b != null && b.getHealth() > 0 && b.getCurrentAction() == action;
	}

	private static double[] at(EntityAirGuardian b){
		float p = ArcaneEffects.partial;
		return new double[]{b.lastTickPosX + (b.posX - b.lastTickPosX) * p, b.lastTickPosY + (b.posY - b.lastTickPosY) * p, b.lastTickPosZ + (b.posZ - b.lastTickPosZ) * p};
	}

	// ---------------------------------------------------------------- how wind is drawn

	/** How a whirlwind is shaped: radius at its foot and at its top, height, how many times a band goes around it, turns a second. */
	private static final class Funnel {
		double foot, top, tall, twist = 1.3D, speed = 1.6D, wide = 0.5D;
		int bands = 5;
		long seed;
		/** Closer to the camera than this nothing of it is drawn, and its near side fades for whoever looks from outside. 0: it never does. */
		double clear;

		Funnel(double foot, double top, double tall){
			this.foot = foot;
			this.top = top;
			this.tall = tall;
		}

		/** One pass over the bands: grow widens them, share is the part of their width that is drawn. */
		void draw(Tessellator t, double x, double y, double z, double age, double share, double push, float[] tint, double white, double alpha){
			if (alpha <= 0.01D || tall <= 0.01D) return;
			int n = 26;
			for (int b = 0; b < bands; b++){
				double from = 0.55D * h(seed, b, 1) * b / bands, to = Math.min(1, from + 0.45D + 0.4D * h(seed, b, 2)), spin = age * speed * Math.PI * 2 * (0.85D + 0.3D * h(seed, b, 3)) + b * Math.PI * 2 / bands, thick = wide * (0.55D + 0.8D * h(seed, b, 4));
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int i = 0; i <= n; i++){
					double k = i / (double)n, up = from + (to - from) * k, sway = 0.12D * tall * up * up;
					double r = foot + (top - foot) * Math.pow(up, 1.5D) + push, a = spin + k * twist * Math.PI * 2, w = thick * (0.35D + up) * Math.sin(Math.PI * k) * share;
					double cx = x + sway * Math.sin(age * 2.3D + up * 2), cz = z + sway * Math.cos(age * 1.9D + up * 2), py = y + tall * up;
					GuardianDraw.colour(t, tint, white, clear <= 0 ? alpha : alpha * seen(x, z, cx + Math.cos(a) * r, py, cz + Math.sin(a) * r, r));
					t.addVertex(cx + Math.cos(a) * r, py - w, cz + Math.sin(a) * r);
					t.addVertex(cx + Math.cos(a) * (r + w * 0.5D), py + w, cz + Math.sin(a) * (r + w * 0.5D));
				}
				t.draw();
			}
		}

		private double seen(double mx, double mz, double px, double py, double pz, double r){
			double far = GuardianShapes.smooth((Math.sqrt(px * px + py * py + pz * pz) - clear) / clear), out = Math.hypot(mx, mz);
			if (out <= r) return far;
			double front = ((px - mx) * -mx + (pz - mz) * -mz) / (out * r);
			return far * (1 - 0.88D * GuardianShapes.smooth((out - r) / 3) * GuardianShapes.smooth((front + 0.25D) / 0.5D));
		}

		/** Its edge in ink and its bands: for the pass without a texture. */
		void solid(Tessellator t, double x, double y, double z, double age, float[] tint, double alpha){
			draw(t, x, y, z, age, 1.0D, -0.03D, INK, 0, 0.85D * alpha);
			draw(t, x, y, z, age, 0.76D, 0, tint, 0.15D, 0.66D * alpha);
		}

		void shine(Tessellator t, double x, double y, double z, double age, float[] tint, double alpha){
			draw(t, x, y, z, age, 0.22D, 0.02D, tint, 0.45D, 0.50D * alpha);
			draw(t, x, y, z, age + 0.31D, 1.2D, 0.08D, tint, 0.0D, 0.09D * alpha);
		}
	}

	/** Its seal: a ring, and four winds that curl into its middle. Flat on the ground; for the pass of light. */
	static void sigil(Tessellator t, double x, double y, double z, double r, double turn, float[] tint, double alpha){
		if (r <= 0.05D || alpha <= 0.01D) return;
		GuardianDraw.ring(t, x, y, z, r * 0.95D, r, tint, 0.45D, 0.9D * alpha, 0.9D * alpha);
		GuardianDraw.ring(t, x, y, z, r, r * 1.09D, tint, 0, 0.45D * alpha, 0);
		GuardianDraw.ring(t, x, y, z, r * 0.62D, r * 0.64D, tint, 0.3D, 0.7D * alpha, 0.7D * alpha);
		for (int arm = 0; arm < 4; arm++){
			for (int layer = 0; layer < 2; layer++){
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int i = 0; i <= 26; i++){
					double k = i / 26.0D, a = turn + arm * Math.PI / 2 + k * 3.7D, q = r * (0.92D - 0.80D * k), w = r * (layer == 0 ? 0.075D : 0.03D) * Math.sin(Math.PI * Math.min(1, k * 1.15D + 0.02D));
					GuardianDraw.colour(t, tint, layer == 0 ? 0 : 0.7D, (layer == 0 ? 0.45D : 0.95D) * alpha);
					t.addVertex(x + Math.cos(a) * (q - w), y, z + Math.sin(a) * (q - w));
					t.addVertex(x + Math.cos(a) * (q + w), y, z + Math.sin(a) * (q + w));
				}
				t.draw();
			}
		}
	}

	/** A crescent: thick in its middle, a point at each end, its bow ahead. side and d are across each other. */
	private static void crescent(Tessellator t, double[] at, double[] d, double[] side, double half, double bow, double thick, float[] tint, double white, double alpha){
		int n = 24;
		double[] up = GuardianShapes.unit(GuardianShapes.cross(d, side));
		// lying in its own plane, and then across it, so that it is seen from the front too
		for (int plane = 0; plane < 2; plane++){
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			GuardianDraw.colour(t, tint, white, alpha);
			for (int i = 0; i <= n; i++){
				double p = i / (double)n * 2 - 1, back = -bow * p * p, w = thick * (1 - p * p);
				double[] a = plane == 0 ? d : up;
				double lo = plane == 0 ? back - w : -w * 0.22D, hi = plane == 0 ? back : w * 0.22D, off = plane == 0 ? 0 : back - w * 0.4D;
				t.addVertex(at[0] + side[0] * half * p + d[0] * off + a[0] * lo, at[1] + side[1] * half * p + d[1] * off + a[1] * lo, at[2] + side[2] * half * p + d[2] * off + a[2] * lo);
				t.addVertex(at[0] + side[0] * half * p + d[0] * off + a[0] * hi, at[1] + side[1] * half * p + d[1] * off + a[1] * hi, at[2] + side[2] * half * p + d[2] * off + a[2] * hi);
			}
			t.draw();
		}
	}

	private static void puff(double x, double y, double z, double vx, double vy, double vz, double life, double size, float[] tint){
		GuardianBits.dust(x, y, z, vx, vy, vz, life, size, tint);
	}

	// ---------------------------------------------------------------- feathers

	/** Loose feathers: thrown, and then they sway down as feathers do. */
	static final class Feathers extends EarthScenes.Scene {
		private final List<double[]> all = new ArrayList<double[]>();

		Feathers(double x, double y, double z, int count, double speed, double up, double size, double life, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.life = life;
			this.tint = tint;
			for (int i = GuardianBits.many(count); i > 0; i--){
				double a = random() * Math.PI * 2, v = speed * (0.35D + 0.65D * random());
				all.add(new double[]{x + GuardianBits.jitter(0.5D), y + GuardianBits.jitter(0.6D), z + GuardianBits.jitter(0.5D), Math.cos(a) * v, up * (0.4D + 0.8D * random()), Math.sin(a) * v, random() * 9, size * (0.7D + 0.6D * random()), life * (0.6D + 0.4D * random())});
			}
		}

		private void draw(Tessellator t, double[] cam, double grow, double middle){
			double age = age();
			for (double[] f : all){
				double k = age / f[8];
				if (k >= 1) continue;
				double run = (1 - Math.exp(-1.8D * age)) / 1.8D, sway = 0.5D * Math.min(1, age) * Math.sin(age * 2.2D + f[6]), s = f[7] * Math.min(1, (1 - k) * 4), a = f[6] + age * 1.6D, b = 0.3D + 0.7D * Math.sin(age * 2.2D + f[6]);
				double px = f[0] + f[3] * run + sway * Math.cos(f[6]) - cam[0], py = f[1] + f[4] * run - 0.7D * age * Math.min(1, age) + 0.15D * Math.abs(sway) - cam[1], pz = f[2] + f[5] * run + sway * Math.sin(f[6]) - cam[2];
				double[] u = {Math.cos(a) * Math.cos(b), Math.sin(b), Math.sin(a) * Math.cos(b)}, v = {-Math.sin(a), 0.25D, Math.cos(a)};
				double[][] rim = {{-1, 0.06D}, {-0.55D, 0.20D}, {0.15D, 0.24D}, {0.75D, 0.13D}, {1.15D, 0}};
				for (int i = 1; i < rim.length; i++){
					double w0 = (rim[i - 1][1] + grow) * middle, w1 = (rim[i][1] + grow) * middle;
					corner(t, px, py, pz, u, v, rim[i - 1][0] * s, -w0 * s);
					corner(t, px, py, pz, u, v, rim[i - 1][0] * s, w0 * s);
					corner(t, px, py, pz, u, v, rim[i][0] * s, w1 * s);
					corner(t, px, py, pz, u, v, rim[i][0] * s, -w1 * s);
				}
			}
		}

		private static void corner(Tessellator t, double x, double y, double z, double[] u, double[] v, double a, double b){
			t.addVertex(x + u[0] * a + v[0] * b, y + u[1] * a + v[1] * b, z + u[2] * a + v[2] * b);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			t.startDrawingQuads();
			t.setColorRGBA_F(INK[0], INK[1], INK[2], 0.85F);
			draw(t, cam, 0.07D, 1);
			t.setColorRGBA_F(0.90F, 0.96F, 1.0F, 1.0F);
			draw(t, cam, 0, 1);
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.3D, 0.9D);
			draw(t, cam, 0, 0.18D);
			t.draw();
		}
	}

	// ---------------------------------------------------------------- appearing

	/** The clouds are drawn into a whirlwind, it comes down on the seal, and somebody is inside of it. */
	static final class Rise extends EarthScenes.Scene {
		private final Funnel funnel = new Funnel(1.6D, 5.5D, 15);

		Rise(double x, double y, double z){
			this.x = x;
			this.y = y;
			this.z = z;
			tint = AirBody.SKY;
			life = AirRules.RISE_END / 20.0D + 0.4D;
			funnel.bands = 9;
			funnel.wide = 0.75D;
			funnel.speed = 1.1D;
			funnel.seed = 77;
		}

		private double tick(){
			return age() * 20;
		}

		private double shown(){
			return GuardianShapes.smooth(tick() / 16.0D) * (1 - GuardianShapes.easeIn((tick() - AirRules.RISE_OPEN + 2) / 9.0D));
		}

		private double push(){
			return -0.75D * GuardianShapes.smooth((tick() - 60) / 18.0D) + 7 * GuardianShapes.easeOut((tick() - AirRules.RISE_OPEN) / 9.0D);
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			double tick = tick();
			if (tick > AirRules.RISE_OPEN) return;
			for (int i = GuardianBits.many(5); i > 0; i--){
				double a = random() * Math.PI * 2, r = 8 + 5 * random(), v = 7 + 3 * random();
				puff(x + Math.cos(a) * r, y + 0.4D + 0.8D * random(), z + Math.sin(a) * r, (-Math.cos(a) * 0.7D - Math.sin(a)) * v, 0.6D, (-Math.sin(a) * 0.7D + Math.cos(a)) * v, 1.1D, 0.55D, AirBody.CLOUD);
			}
			for (int i = GuardianBits.many(4); i > 0; i--){
				double a = random() * Math.PI * 2, r = 2 + 3 * random();
				GuardianBits.streak(x + Math.cos(a) * r, y + 0.3D + 5 * random(), z + Math.sin(a) * r, -Math.sin(a) * 11, 6, Math.cos(a) * 11, 0.5D, 0.05D, i % 2 == 0 ? tint : AirBody.CLOUD);
			}
			if (tick > 58) for (int i = GuardianBits.many(6); i > 0; i--) GuardianBits.inward(x, y + 2.6D, z, 6, 0.35D, 0.06D, i % 2 == 0 ? tint : GuardianDraw.WHITE);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double a = shown(), down = GuardianShapes.easeOut(tick() / 20.0D), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			// seen from the side it hides nothing but the first moments
			Funnel f = funnel;
			f.foot = 1.7D + push();
			f.top = 5.5D + push();
			f.solid(t, cx, cy + 15 * (1 - down), cz, age(), AirBody.CLOUD, a * (1 - 0.45D * GuardianShapes.smooth((tick() - 40) / 20.0D)));
			clouds(t, cx, cy + 14, cz, 13, a, 40, 5);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double a = shown(), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2], open = GuardianShapes.easeOut((tick() - AirRules.RISE_OPEN) / 9.0D);
			funnel.shine(t, cx, cy + 15 * (1 - GuardianShapes.easeOut(tick() / 20.0D)), cz, age(), tint, a);
			sigil(t, cx, cy + 0.05D, cz, 4.6D * GuardianShapes.overshoot(tick() / 14.0D) + 5 * open, age() * 1.6D, tint, GuardianShapes.clamp(tick() / 10.0D) * (1 - open));
		}

		@Override
		double dark(){
			return 0.55D * shown();
		}
	}

	/** A turning lid of clouds, flat below. For the pass without a texture. */
	private static void clouds(Tessellator t, double x, double y, double z, double reach, double alpha, int count, long seed){
		if (alpha <= 0.01D) return;
		double now = GuardianDraw.now();
		for (int layer = 0; layer < 2; layer++){
			t.startDrawing(GL11.GL_TRIANGLES);
			for (int i = 0; i < count; i++){
				double r = reach * (0.35D + 0.75D * Math.sqrt(h(seed, i, 1))), a = h(seed, i, 2) * Math.PI * 2 + now * (1.1D - 0.6D * r / reach / 1.1D), s = reach * (0.16D + 0.12D * h(seed, i, 3)) * (layer == 0 ? 1.12D : 1), high = y + 1.6D * h(seed, i, 4) + (layer == 0 ? 0.05D : 0), px = x + Math.cos(a) * r, pz = z + Math.sin(a) * r;
				float[] c = layer == 0 ? THUNDER : GuardianDraw.mix(AirBody.CLOUD, AirBody.STORM, 0.25D + 0.5D * h(seed, i, 5));
				for (int j = 0; j < 9; j++){
					double b0 = Math.PI * 2 * j / 9, b1 = Math.PI * 2 * (j + 1) / 9;
					GuardianDraw.colour(t, c, 0, (layer == 0 ? 0.75D : 0.60D) * alpha);
					t.addVertex(px, high, pz);
					GuardianDraw.colour(t, c, 0, 0);
					t.addVertex(px + Math.cos(b0) * s * 1.5D, high, pz + Math.sin(b0) * s * 1.5D);
					t.addVertex(px + Math.cos(b1) * s * 1.5D, high, pz + Math.sin(b1) * s * 1.5D);
				}
			}
			t.draw();
		}
	}

	/** The wind comes to it from everywhere before it changes. */
	static final class Gather extends EarthScenes.Scene {
		private final Funnel funnel = new Funnel(3.4D, 4.6D, 6);

		Gather(double x, double y, double z, double life, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.life = life;
			this.tint = tint;
			funnel.bands = 6;
		}

		@Override
		void tick(World world){
			for (int i = GuardianBits.many(9); i > 0; i--) GuardianBits.inward(x, y + 2.6D, z, 8, 0.42D, 0.07D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = age() / life;
			funnel.foot = 3.6D - 2.4D * k;
			funnel.top = 5.0D - 3.4D * k;
			funnel.solid(t, x - cam[0], y - cam[1], z - cam[2], age() * (1 + k), GuardianDraw.mix(AirBody.CLOUD, tint, k), 0.8D * GuardianShapes.clamp(age() * 5));
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			for (int i = 0; i < 3; i++){
				double k = (age() * 1.7D + i / 3.0D) % 1.0D, r = 8 * (1 - GuardianShapes.easeOut(k)) + 0.6D;
				GuardianDraw.ring(t, x - cam[0], y + 0.07D - cam[1], z - cam[2], r * 0.90D, r, tint, 0.35D, 0, 0.75D * Math.sin(Math.PI * k));
			}
		}

		@Override
		double dark(){
			return 0.9D * GuardianShapes.clamp(age() * 2);
		}
	}

	/** Wind let go in every direction, along the ground and up. */
	static final class Gale extends EarthScenes.Scene {
		private final double reach;
		private final Funnel funnel = new Funnel(1, 1, 4);

		Gale(double x, double y, double z, double reach, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.reach = reach;
			this.tint = tint;
			life = 0.8D;
			funnel.bands = 7;
			funnel.wide = 0.6D;
			funnel.clear = 4;
			for (int i = GuardianBits.many((int)(6 + reach * 3)); i > 0; i--){
				double a = random() * Math.PI * 2, v = reach * (1.2D + 1.4D * random());
				puff(x + Math.cos(a), y + 0.4D, z + Math.sin(a), Math.cos(a) * v, 0.5D + random(), Math.sin(a) * v, 0.9D, 0.5D + 0.06D * reach, AirBody.CLOUD);
			}
			for (int i = GuardianBits.many((int)(8 + reach * 4)); i > 0; i--){
				double a = random() * Math.PI * 2, v = 8 + 12 * random();
				GuardianBits.streak(x, y + 1.5D, z, Math.cos(a) * v - Math.sin(a) * 6, 1 + 10 * random(), Math.sin(a) * v + Math.cos(a) * 6, 0.55D, 0.06D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			}
		}

		private void set(){
			double k = GuardianShapes.easeOut(age() / life);
			funnel.foot = 1 + reach * k;
			funnel.top = 1.6D + reach * 1.25D * k;
			funnel.tall = 2 + reach * 0.45D * k;
		}

		@Override
		void marks(Tessellator t, double[] cam){
			set();
			funnel.solid(t, x - cam[0], y - cam[1], z - cam[2], age() * 1.5D, AirBody.CLOUD, 1 - age() / life);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			set();
			funnel.shine(t, x - cam[0], y - cam[1], z - cam[2], age() * 1.5D, tint, 1 - age() / life);
		}
	}

	// ---------------------------------------------------------------- whirlwinds

	static final class Whirl extends EarthScenes.Scene {
		final int number;
		private final Funnel funnel = new Funnel(0.35D, 1.35D, 3.4D);
		private double fx, fy, fz, told;
		private boolean returned, over;

		Whirl(int number, double x, double y, double z, float[] tint){
			this.number = number;
			this.tint = tint;
			this.x = fx = x;
			this.y = fy = y;
			this.z = fz = z;
			told = GuardianDraw.now();
			life = 0.8D;
			funnel.seed = number;
			funnel.speed = 2.2D;
			funnel.wide = 0.42D;
		}

		/** The server says where it is now. */
		void at(double x, double y, double z, boolean back){
			double[] now = place();
			fx = now[0];
			fy = now[1];
			fz = now[2];
			this.x = x;
			this.y = y;
			this.z = z;
			told = GuardianDraw.now();
			life = age() + 0.8D;
			if (back && !returned){
				returned = true;
				tint = GuardianDraw.GOLD;
				EarthEffects.add(new EarthScenes.Shout(x, y + 1.5D, z, tint, 0.3D));
			}
		}

		void end(){
			if (over) return;
			over = true;
			life = age() + 0.35D;
			for (int i = GuardianBits.many(12); i > 0; i--) GuardianBits.streak(x, y + 1.5D, z, GuardianBits.jitter(9), 2 + GuardianBits.jitter(5), GuardianBits.jitter(9), 0.4D, 0.05D, tint);
			for (int i = GuardianBits.many(6); i > 0; i--) puff(x, y + 0.8D, z, GuardianBits.jitter(5), 1, GuardianBits.jitter(5), 0.7D, 0.5D, AirBody.CLOUD);
		}

		private double[] place(){
			double k = Math.min(1.15D, (GuardianDraw.now() - told) / 0.15D);
			return new double[]{fx + (x - fx) * k, fy + (y - fy) * k, fz + (z - fz) * k};
		}

		private double shown(){
			return GuardianShapes.overshoot(age() / 0.35D) * GuardianShapes.clamp((life - age()) / 0.3D);
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			if (over) return;
			double[] p = place();
			for (int i = GuardianBits.many(2); i > 0; i--){
				double a = random() * Math.PI * 2;
				puff(p[0] + Math.cos(a) * 0.5D, p[1] + 0.2D, p[2] + Math.sin(a) * 0.5D, -Math.sin(a) * 4 + Math.cos(a), 0.6D, Math.cos(a) * 4 + Math.sin(a), 0.5D, 0.32D, AirBody.CLOUD);
			}
			if (GuardianBits.many(1) > 0){
				double a = random() * Math.PI * 2;
				GuardianBits.streak(p[0] + Math.cos(a), p[1] + 2.4D * random(), p[2] + Math.sin(a), -Math.sin(a) * 8, 4, Math.cos(a) * 8, 0.35D, 0.05D, tint);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = shown();
			double[] p = place();
			funnel.tall = 3.4D * k;
			funnel.solid(t, p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], age(), GuardianDraw.mix(AirBody.CLOUD, tint, returned ? 0.8D : 0.15D), k);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double[] p = place();
			funnel.shine(t, p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], age(), tint, shown());
			GuardianDraw.ring(t, p[0] - cam[0], p[1] + 0.05D - cam[1], p[2] - cam[2], AirRules.WHIRL_RADIUS * 0.86D, AirRules.WHIRL_RADIUS, tint, 0.3D, 0.1D, 0.7D * GuardianShapes.clamp(shown()));
		}
	}

	// ---------------------------------------------------------------- blades

	static final class Blade extends EarthScenes.Scene {
		private final double[] from, d, side;
		private final double length;
		private final boolean lies;

		Blade(double[] from, double[] d, double length, boolean lies, float[] tint){
			this.from = from;
			this.d = d;
			this.length = length;
			this.lies = lies;
			this.tint = tint;
			x = from[0];
			y = from[1];
			z = from[2];
			double flat = Math.max(0.01D, Math.hypot(d[0], d[2]));
			side = lies ? new double[]{-d[2] / flat, 0, d[0] / flat} : new double[]{0, 1, 0};
			life = length / AirRules.BLADE_SPEED / 20.0D;
		}

		@Override
		boolean warns(){
			return true;
		}

		private double[] point(double gone, double[] cam){
			return new double[]{from[0] + d[0] * gone - cam[0], from[1] + d[1] * gone - cam[1], from[2] + d[2] * gone - cam[2]};
		}

		private double gone(){
			return Math.min(length, age() * 20 * AirRules.BLADE_SPEED);
		}

		private double size(){
			return AirRules.BLADE_HALF * GuardianShapes.overshoot(age() / 0.12D);
		}

		@Override
		void tick(World world){
			double g = gone();
			for (int i = GuardianBits.many(4); i > 0; i--){
				double s = GuardianBits.jitter(AirRules.BLADE_HALF);
				GuardianBits.streak(from[0] + d[0] * g + side[0] * s, from[1] + d[1] * g + side[1] * s, from[2] + d[2] * g + side[2] * s, d[0] * 4 + GuardianBits.jitter(3), d[1] * 4 + GuardianBits.jitter(2) + 1, d[2] * 4 + GuardianBits.jitter(3), 0.3D, 0.04D, i % 2 == 0 ? AirBody.CLOUD : tint);
			}
			if (lies) puff(from[0] + d[0] * g, from[1] + d[1] * g - 0.2D, from[2] + d[2] * g, GuardianBits.jitter(3), 0.8D, GuardianBits.jitter(3), 0.5D, 0.35D, AirBody.CLOUD);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double g = gone();
			crescent(t, point(g + 0.12D, cam), d, side, size() * 1.07D, 1.5D, 1.15D, INK, 0, 0.92D);
			crescent(t, point(g, cam), d, side, size(), 1.4D, 0.9D, AirBody.CLOUD, 0.3D, 0.95D);
			if (lies) furrow(t, cam, g, INK, 0, 0.45D, 1.0D);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double g = gone();
			for (int i = 1; i <= 4; i++) if (g > i * 1.1D) crescent(t, point(g - i * 1.1D, cam), d, side, size() * (1 - 0.07D * i), 1.4D, 0.8D, tint, 0, 0.42D - 0.09D * i);
			crescent(t, point(g + 0.1D, cam), d, side, size() * 1.1D, 1.4D, 0.30D, tint, 0.5D, 0.95D);
			if (!lies) return;
			furrow(t, cam, g, tint, 0.2D, 0.55D, 1.0D);
			for (int s = -1; s <= 1; s += 2){
				double[] p = point(g - 1.4D, cam);
				p[0] += side[0] * s * size();
				p[2] += side[2] * s * size();
				t.startDrawingQuads();
				GuardianDraw.colour(t, tint, 0.7D, 0.9D);
				GuardianDraw.line(t, p, new double[]{p[0] - d[0] * Math.min(4, g), p[1], p[2] - d[2] * Math.min(4, g)}, 0.13D, 0);
				t.draw();
			}
		}

		/** What a lying blade leaves on the ground: as wide as itself, so that it is seen from far. */
		private void furrow(Tessellator t, double[] cam, double g, float[] tint, double white, double alpha, double wide){
			if (Math.abs(d[1]) > 0.02D) return;
			double[] a = point(g - 0.6D, cam), b = point(Math.max(0, g - 7), cam);
			double w = size() * wide, down = AirRules.BLADE_LOW - 0.05D;
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, white, alpha);
			t.addVertex(a[0] - side[0] * w, a[1] - down, a[2] - side[2] * w);
			t.addVertex(a[0] + side[0] * w, a[1] - down, a[2] + side[2] * w);
			GuardianDraw.colour(t, tint, white, 0);
			t.addVertex(b[0] + side[0] * w, b[1] - down, b[2] + side[2] * w);
			t.addVertex(b[0] - side[0] * w, b[1] - down, b[2] - side[2] * w);
			t.draw();
		}
	}

	// ---------------------------------------------------------------- the step of the wind

	/** A line on the ground, and then he is at the other end of it, and what was between is cut. */
	static final class Step extends EarthScenes.Scene {
		private final double dx, dz, length, go, cut;
		private final boolean last;
		private boolean gone, done;

		Step(double x, double y, double z, double dx, double dz, double length, double wait, boolean last, float[] tint){
			this.last = last;
			this.x = x;
			this.y = y;
			this.z = z;
			this.dx = dx;
			this.dz = dz;
			this.length = length;
			this.tint = tint;
			go = wait / 20.0D;
			cut = go + (AirRules.STEP_CUT - AirRules.STEP_GO) / 20.0D;
			life = cut + 0.55D;
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			if (!gone && age() >= go){
				gone = true;
				for (int i = GuardianBits.many(30); i > 0; i--){
					double g = length * random();
					GuardianBits.streak(x + dx * g + GuardianBits.jitter(0.8D), y + 0.4D + 2.6D * random(), z + dz * g + GuardianBits.jitter(0.8D), dx * 24, 1, dz * 24, 0.35D, 0.07D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
				}
				for (int i = GuardianBits.many(14); i > 0; i--) puff(x + GuardianBits.jitter(0.6D), y + 0.4D, z + GuardianBits.jitter(0.6D), -dx * 6 + GuardianBits.jitter(3), 1, -dz * 6 + GuardianBits.jitter(3), 0.7D, 0.6D, AirBody.CLOUD);
			}
			if (done || age() < cut) return;
			done = true;
			double mx = x + dx * length / 2, mz = z + dz * length / 2;
			// three of them in a row would hide the fight behind their own flash: only the last one has it
			GuardianScreen.hit(mx, y + 1.4D, mz, (last ? 0.5D : 0.14D) * EarthEffects.felt(Minecraft.getMinecraft(), mx, y, mz, 36), tint);
			for (int i = GuardianBits.many(34); i > 0; i--){
				double g = length * random(), s = random() < 0.5D ? 1 : -1;
				GuardianBits.streak(x + dx * g, y + 1.3D, z + dz * g, -dz * s * (5 + 9 * random()), GuardianBits.jitter(7), dx * s * (5 + 9 * random()), 0.4D, 0.06D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			}
		}

		private void strip(Tessellator t, double[] cam, double from, double to, double half, double up){
			double ax = x + dx * from - cam[0], az = z + dz * from - cam[2], bx = x + dx * to - cam[0], bz = z + dz * to - cam[2], cy = y + up - cam[1];
			t.startDrawingQuads();
			t.addVertex(ax - dz * half, cy, az + dx * half);
			t.addVertex(ax + dz * half, cy, az - dx * half);
			t.addVertex(bx + dz * half, cy, bz - dx * half);
			t.addVertex(bx - dz * half, cy, bz + dx * half);
			t.draw();
		}

		/** Lying slashes along the whole way, each one tilted its own way. */
		private void slashes(Tessellator t, double[] cam, double wide, float[] tint, double white, double alpha, double k){
			for (int i = 0; i < 5; i++){
				double tilt = (h(9, i, 1) - 0.5D) * 1.8D, high = 0.7D + 0.4D * i, reach = GuardianShapes.easeOut(k * 7 - i * 0.12D);
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				GuardianDraw.colour(t, tint, white, alpha);
				for (int j = 0; j <= 20; j++){
					double p = j / 20.0D, w = wide * Math.sin(Math.PI * p) * (i == 2 ? 1.6D : 1), g = -1 + (length + 2) * p * reach, lift = high + (p - 0.5D) * tilt, out = Math.sin(Math.PI * p) * (h(9, i, 2) - 0.5D) * 1.6D;
					t.addVertex(x + dx * g - dz * (out - w) - cam[0], y + lift - w * 0.6D - cam[1], z + dz * g + dx * (out - w) - cam[2]);
					t.addVertex(x + dx * g - dz * (out + w) - cam[0], y + lift + w * 0.6D - cam[1], z + dz * g + dx * (out + w) - cam[2]);
				}
				t.draw();
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double age = age();
			if (age < cut){
				GL11.glColor4f(INK[0], INK[1], INK[2], 0.50F);
				strip(t, cam, 0, length * GuardianShapes.easeOut(age / 0.2D), AirRules.STEP_WIDTH, 0.03D);
			}else if (age < cut + 0.14D) slashes(t, cam, 0.34D, INK, 0, 0.95D, age - cut);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double age = age(), to = length * GuardianShapes.easeOut(age / 0.2D);
			if (age < cut){
				double k = age / cut;
				GL11.glColor4f(tint[0], tint[1], tint[2], 0.30F);
				strip(t, cam, 0, to, AirRules.STEP_WIDTH * (1 - k * 0.9D), 0.04D);
				GL11.glColor4f(1, 1, 1, (float)(0.35D + 0.6D * k));
				strip(t, cam, 0, to, 0.05D, 0.05D);
				GL11.glColor4f(tint[0], tint[1], tint[2], 0.85F);
				for (int s = -1; s <= 1; s += 2){
					double ox = -dz * s * AirRules.STEP_WIDTH, oz = dx * s * AirRules.STEP_WIDTH;
					strip(t, new double[]{cam[0] - ox, cam[1], cam[2] - oz}, 0, to, 0.045D, 0.05D);
				}
				// arrows that run ahead of it
				t.startDrawing(GL11.GL_TRIANGLES);
				GuardianDraw.colour(t, tint, 0.5D, 0.9D);
				for (double g = age * 14 % 2.4D; g < to - 0.7D; g += 2.4D){
					double px = x + dx * g - cam[0], pz = z + dz * g - cam[2], py = y + 0.055D - cam[1];
					t.addVertex(px + dx * 0.8D, py, pz + dz * 0.8D);
					t.addVertex(px - dz * 0.5D, py, pz + dx * 0.5D);
					t.addVertex(px + dz * 0.5D, py, pz - dx * 0.5D);
				}
				t.draw();
				return;
			}
			double k = (age - cut) / 0.55D;
			slashes(t, cam, 0.30D * (1 - k), tint, 0.15D, 0.9D * (1 - k), age - cut);
			slashes(t, cam, 0.10D * (1 - k), tint, 0.95D, 1 - k, age - cut);
		}
	}

	// ---------------------------------------------------------------- the hurricane

	/** It turns, and everything around is drawn to it. The ring on the ground is what bursts at the end. */
	static final class Spin extends EarthScenes.Scene {
		private final int boss;
		private final Funnel in = new Funnel(1.4D, 3.0D, 7), out = new Funnel(2.6D, 6.5D, 9.5D);
		private double closed = -1;

		Spin(int boss, double x, double y, double z, float[] tint){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			life = AirRules.SPIN_END / 20.0D + 1;
			in.bands = 7;
			in.speed = 2.1D;
			out.bands = 9;
			out.wide = 0.8D;
			out.speed = 1.3D;
			out.seed = 5;
		}

		void end(){
			if (closed >= 0) return;
			closed = age();
			life = closed + 0.3D;
		}

		private double shown(){
			if (closed < 0 && age() > 0.4D && !doing(boss, BossActions.SPINNING)) end();
			return GuardianShapes.smooth((age() * 20 - 5) / 16.0D) * (closed < 0 ? 1 : 1 - (age() - closed) / 0.3D);
		}

		@Override
		boolean warns(){
			return true;
		}

		private double[] middle(){
			EntityAirGuardian b = AirScenes.boss(boss);
			if (b != null){
				double[] p = at(b);
				x = p[0];
				z = p[2];
			}
			return new double[]{x, y, z};
		}

		@Override
		void tick(World world){
			EntityAirGuardian b = AirScenes.boss(boss);
			if (b != null) y = EarthShow.ground(world, b.posX, b.posY, b.posZ, 2, 6);
			if (shown() < 0.3D) return;
			for (int i = GuardianBits.many(7); i > 0; i--){
				double a = random() * Math.PI * 2, r = 6 + (AirRules.SPIN_REACH - 5) * random(), v = 9 + 5 * random();
				GuardianBits.streak(x + Math.cos(a) * r, y + 0.3D + 3 * random(), z + Math.sin(a) * r, (-Math.cos(a) - Math.sin(a) * 0.8D) * v, 1.5D, (-Math.sin(a) + Math.cos(a) * 0.8D) * v, 0.6D, 0.055D, i % 2 == 0 ? tint : AirBody.CLOUD);
			}
			for (int i = GuardianBits.many(3); i > 0; i--){
				double a = random() * Math.PI * 2, r = 5 + 4 * random();
				puff(x + Math.cos(a) * r, y + 0.4D, z + Math.sin(a) * r, (-Math.cos(a) - Math.sin(a)) * 8, 0.4D, (-Math.sin(a) + Math.cos(a)) * 8, 0.9D, 0.6D, AirBody.CLOUD);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double a = shown(), k = GuardianShapes.clamp((age() * 20 - 112) / 24.0D);
			double[] m = middle();
			in.tall = 7 * a;
			out.tall = 9.5D * a;
			in.solid(t, m[0] - cam[0], m[1] - cam[1], m[2] - cam[2], age() * (1 + 0.25D * k), GuardianDraw.mix(AirBody.CLOUD, tint, 0.3D), 0.75D * a);
			out.solid(t, m[0] - cam[0], m[1] - cam[1], m[2] - cam[2], age(), AirBody.CLOUD, 0.5D * a);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double a = shown(), k = GuardianShapes.clamp((age() * 20 - AirRules.SPIN_FROM) / (AirRules.SPIN_BURST - AirRules.SPIN_FROM)), r = AirRules.SPIN_RADIUS;
			double[] m = middle();
			double cx = m[0] - cam[0], cy = m[1] - cam[1], cz = m[2] - cam[2];
			in.shine(t, cx, cy, cz, age() * (1 + 0.25D * k), tint, a);
			out.shine(t, cx, cy, cz, age(), tint, 0.7D * a);
			// what will burst, and how soon
			GuardianDraw.ring(t, cx, cy + 0.06D, cz, r * 0.95D, r, GuardianDraw.DANGER, 0.35D, 0.95D * a, 0.95D * a);
			GuardianDraw.ring(t, cx, cy + 0.05D, cz, 0, r * k, GuardianDraw.DANGER, 0, 0.10D * a, 0.42D * a);
			// its last breath: it beats, faster and faster
			double end = GuardianShapes.clamp((age() * 20 - AirRules.SPIN_BURST + 16) / 16.0D);
			if (end > 0 && end < 1){
				double beat = 0.5D + 0.5D * Math.sin(end * end * 26);
				GuardianDraw.ring(t, cx, cy + 0.08D, cz, 0, r, GuardianDraw.DANGER, 0.5D * beat, 0.1D * a, (0.25D + 0.5D * beat) * a);
				GuardianDraw.ring(t, cx, cy + 0.09D, cz, r * (1.9D - 0.9D * end) * 0.95D, r * (1.9D - 0.9D * end), GuardianDraw.WHITE, 1, 0, 0.95D * a);
			}
			for (int i = 0; i < 3; i++){
				double p = (age() * 0.9D + i / 3.0D) % 1.0D, q = AirRules.SPIN_REACH * (1 - p) + r * p;
				GuardianDraw.ring(t, cx, cy + 0.07D, cz, q * 0.95D, q, tint, 0.3D, 0, 0.6D * a * Math.sin(Math.PI * p));
			}
		}

		@Override
		double dark(){
			return 0.4D * shown();
		}
	}

	// ---------------------------------------------------------------- the dive

	/** It went up: a column of wind where it was. */
	static final class Column extends EarthScenes.Scene {
		private final Funnel funnel = new Funnel(1.2D, 2.2D, 1);

		Column(double x, double y, double z, double tall, double life, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.life = life;
			this.tint = tint;
			funnel.tall = tall;
			funnel.bands = 6;
			funnel.speed = 2.4D;
			funnel.wide = 0.9D;
		}

		@Override
		void tick(World world){
			for (int i = GuardianBits.many(6); i > 0; i--){
				double a = random() * Math.PI * 2;
				GuardianBits.streak(x + Math.cos(a) * 1.4D, y + random() * 3, z + Math.sin(a) * 1.4D, -Math.sin(a) * 4, 22, Math.cos(a) * 4, 0.5D, 0.06D, i % 2 == 0 ? tint : GuardianDraw.WHITE);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = age() / life;
			funnel.solid(t, x - cam[0], y + 6 * k - cam[1], z - cam[2], age(), AirBody.CLOUD, Math.min(1, k * 8) * (1 - k));
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / life;
			funnel.shine(t, x - cam[0], y + 6 * k - cam[1], z - cam[2], age(), tint, 1 - k);
		}
	}

	/** The mark of the dive. It follows, it stops, and then it comes down like a falling star. */
	static final class Dive extends EarthScenes.Scene {
		final int boss;
		private double fx, fz, told, locked = -1;
		private final Funnel trail = new Funnel(0.9D, 3.2D, 13);

		Dive(int boss, double x, double y, double z, float[] tint){
			this.boss = boss;
			this.x = fx = x;
			this.y = y;
			this.z = fz = z;
			this.tint = tint;
			told = GuardianDraw.now();
			life = 0.6D;
			trail.bands = 6;
			trail.speed = 3.0D;
			trail.wide = 0.5D;
		}

		void at(double x, double y, double z, boolean lock){
			double[] now = place();
			fx = now[0];
			fz = now[1];
			this.x = x;
			this.y = y;
			this.z = z;
			told = GuardianDraw.now();
			life = age() + (lock ? 1.4D : 0.8D);
			if (lock && locked < 0) locked = age();
		}

		void end(){
			life = age();
		}

		private double[] place(){
			double k = Math.min(1, (GuardianDraw.now() - told) / 0.1D);
			return new double[]{fx + (x - fx) * k, fz + (z - fz) * k};
		}

		/** 0..1 of its fall. */
		private double fall(){
			return locked < 0 ? 0 : GuardianShapes.clamp((age() - locked) * 20 / (AirRules.DIVE_LAND - AirRules.DIVE_LOCK));
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			if (locked < 0) return;
			double high = y + 22 * (1 - Math.pow(fall(), 2));
			for (int i = GuardianBits.many(8); i > 0; i--) GuardianBits.streak(x + GuardianBits.jitter(0.8D), high + 2 * random(), z + GuardianBits.jitter(0.8D), GuardianBits.jitter(5), 6 + 6 * random(), GuardianBits.jitter(5), 0.4D, 0.07D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double[] p = place();
			GuardianDraw.ring(t, p[0] - cam[0], y + 0.03D - cam[1], p[1] - cam[2], 0, AirRules.DIVE_RADIUS, INK, 0, 0.45D, 0.30D);
			if (locked < 0) return;
			double k = fall(), cx = p[0] - cam[0], high = y + 22 * (1 - k * k) - cam[1], cz = p[1] - cam[2];
			trail.solid(t, cx, high + 2, cz, age(), AirBody.CLOUD, 0.9D);
			falcon(t, cx, high, cz, 1.35D, INK, 0, 0.9D);
			falcon(t, cx, high, cz, 1.0D, GuardianDraw.mix(AirBody.CLOUD, tint, 0.35D), 0, 0.95D);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double[] p = place();
			double r = AirRules.DIVE_RADIUS, cx = p[0] - cam[0], cy = y + 0.05D - cam[1], cz = p[1] - cam[2], in = GuardianShapes.overshoot(age() / 0.3D), k = fall();
			float[] c = locked < 0 ? tint : GuardianDraw.DANGER;
			GuardianDraw.ring(t, cx, cy, cz, r * 0.95D * in, r * in, c, 0.4D, 0.95D, 0.95D);
			GuardianDraw.ring(t, cx, cy, cz, r * k * 0.98D, r * k, c, 0.7D, 0, 0.9D);
			sigil(t, cx, cy + 0.01D, cz, r * 0.72D * in, -age() * (locked < 0 ? 2.5D : 7), c, 0.8D);
			// four claws around it that close as it comes
			t.startDrawing(GL11.GL_TRIANGLES);
			GuardianDraw.colour(t, c, 0.5D, 0.95D);
			for (int i = 0; i < 4; i++){
				double a = i * Math.PI / 2 + age() * 1.2D, q = r * (1.35D - 0.25D * k + 0.06D * Math.sin(age() * 14)), dx = Math.cos(a), dz = Math.sin(a);
				t.addVertex(cx + dx * (q - 0.7D), cy + 0.02D, cz + dz * (q - 0.7D));
				t.addVertex(cx + dx * (q + 0.4D) - dz * 0.6D, cy + 0.02D, cz + dz * (q + 0.4D) + dx * 0.6D);
				t.addVertex(cx + dx * (q + 0.4D) + dz * 0.6D, cy + 0.02D, cz + dz * (q + 0.4D) - dx * 0.6D);
			}
			t.draw();
			if (locked < 0) return;
			double high = cy + 22 * (1 - k * k);
			// the air that it breaks
			for (int i = 0; i < 3; i++){
				double q = (k * 3 + i / 3.0D) % 1.0D;
				GuardianDraw.ring(t, cx, high + 1 + 7 * q, cz, (0.8D + 3.2D * q) * 0.86D, 0.8D + 3.2D * q, tint, 0.4D, 0, 0.9D * (1 - q));
			}
			trail.shine(t, cx, high + 2, cz, age(), tint, 1);
			falcon(t, cx, high, cz, 0.5D, tint, 0.55D, 0.55D);
			double[][] layers = {{0.8D, 0, 0.4D}, {0.35D, 0.8D, 0.9D}};
			t.startDrawingQuads();
			for (double[] l : layers){
				GuardianDraw.colour(t, tint, l[1], l[2]);
				GuardianDraw.line(t, new double[]{cx, high + 2.4D, cz}, new double[]{cx, high - 0.6D, cz}, l[0], 0);
				GuardianDraw.line(t, new double[]{cx, high + 2.4D, cz}, new double[]{cx, high + 15, cz}, l[0], 0);
			}
			t.draw();
		}

		/** A falcon of wind with its beak down, turned to whoever looks. grow makes it wider for the ink around it, or thinner for the light in it. */
		private void falcon(Tessellator t, double cx, double high, double cz, double grow, float[] tint, double white, double alpha){
			double far = Math.max(0.1D, Math.hypot(cx, cz)), rx = -cz / far, rz = cx / far, wide = 1.25D - 0.45D * fall();
			t.startDrawing(GL11.GL_TRIANGLES);
			for (int s = -1; s <= 1; s += 2){
				// from the shoulder, five feathers, each one shorter and more upright
				for (int i = 0; i < 5; i++){
					double a = 0.42D + 0.27D * i, l = (5.6D - 0.55D * i) * (0.75D + 0.25D * grow), w = 0.62D * grow, bx = (0.45D + 0.1D * i) * s, by = 1.0D + 0.28D * i;
					double ux = Math.cos(a) * s * wide, uy = Math.sin(a), tx = bx + ux * l, ty = by + uy * l + 0.8D;
					GuardianDraw.colour(t, tint, white, alpha);
					point(t, cx, high, cz, rx, rz, bx - uy * s * w, by + Math.abs(ux) * w);
					point(t, cx, high, cz, rx, rz, bx + uy * s * w, by - Math.abs(ux) * w);
					GuardianDraw.colour(t, tint, white, alpha * 0.55D);
					point(t, cx, high, cz, rx, rz, tx, ty);
				}
				// half of the body, and half of the tail
				GuardianDraw.colour(t, tint, white, alpha);
				point(t, cx, high, cz, rx, rz, 0, -0.9D - 0.4D * grow);
				point(t, cx, high, cz, rx, rz, s * (0.35D + 0.55D * grow), 1.1D);
				point(t, cx, high, cz, rx, rz, 0, 4.2D);
				point(t, cx, high, cz, rx, rz, 0, 2.6D);
				point(t, cx, high, cz, rx, rz, s * 0.95D * grow, 5.4D);
				point(t, cx, high, cz, rx, rz, 0, 4.9D);
			}
			t.draw();
		}

		private static void point(Tessellator t, double cx, double high, double cz, double rx, double rz, double side, double up){
			t.addVertex(cx + rx * side, high + up, cz + rz * side);
		}

		@Override
		double dark(){
			return 0.35D;
		}
	}

	/** Wind that runs along the ground from where he fell. As high as one jumps. */
	static final class Wave extends EarthScenes.Scene {
		private final double reach;

		Wave(double x, double y, double z, double reach, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.reach = reach;
			this.tint = tint;
			life = (reach - AirRules.WAVE_FROM) / AirRules.WAVE_SPEED / 20.0D;
		}

		private double radius(){
			return AirRules.WAVE_FROM + age() * 20 * AirRules.WAVE_SPEED;
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			double r = radius();
			for (int i = GuardianBits.many(16); i > 0; i--){
				double a = random() * Math.PI * 2, c = Math.cos(a), s = Math.sin(a);
				if (i % 2 == 0) puff(x + c * r, y + 0.25D, z + s * r, c * 7 - s * 3, 1.4D, s * 7 + c * 3, 0.55D, 0.5D, AirBody.CLOUD);
				else GuardianBits.streak(x + c * r, y + 0.3D, z + s * r, c * 9 - s * 5, 2 + 3 * random(), s * 9 + c * 5, 0.35D, 0.06D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			}
		}

		/** A crest that leans ahead, broken in tongues of wind. */
		private void crest(Tessellator t, double[] cam, double grow, float[] tint, double white, double foot, double top){
			double r = radius(), cx = x - cam[0], cy = y + 0.04D - cam[1], cz = z - cam[2];
			int n = 96;
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i <= n; i++){
				double a = Math.PI * 2 * i / n, saw = (i % 6) / 6.0D, high = (0.45D + 0.65D * saw * saw + 0.12D * Math.sin(a * 7 + age() * 20)) * grow, turn = a + age() * 1.6D;
				double c = Math.cos(turn), s = Math.sin(turn);
				GuardianDraw.colour(t, tint, white, foot);
				t.addVertex(cx + c * (r - 0.35D * grow), cy, cz + s * (r - 0.35D * grow));
				GuardianDraw.colour(t, tint, white, top);
				t.addVertex(cx + c * (r + 0.55D * saw), cy + high, cz + s * (r + 0.55D * saw));
			}
			t.draw();
		}

		private double shown(){
			return GuardianShapes.clamp((life - age()) / 0.15D);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			crest(t, cam, 1.22D, INK, 0, 0.75D * shown(), 0.85D * shown());
			crest(t, cam, 1.0D, AirBody.CLOUD, 0.1D, 0.9D * shown(), 0.85D * shown());
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double r = radius(), cx = x - cam[0], cy = y + 0.05D - cam[1], cz = z - cam[2], a = shown();
			crest(t, cam, 1.05D, tint, 0.2D, 0.1D * a, 0.65D * a);
			GuardianDraw.ring(t, cx, cy, cz, Math.max(0, r - 2.6D), r, tint, 0.1D, 0, 0.6D * a);
			GuardianDraw.ring(t, cx, cy + 0.01D, cz, r - 0.12D, r + 0.06D, GuardianDraw.WHITE, 1, 0.9D * a, 0.9D * a);
		}
	}

	/** The way that a blade of the storm is going to take: thin to step aside, wide to jump. */
	static final class Aim extends EarthScenes.Scene {
		private final double dx, dz, length;
		private final boolean lies;

		Aim(double x, double y, double z, double dx, double dz, double length, double life, boolean lies){
			this.x = x;
			this.y = y;
			this.z = z;
			this.dx = dx;
			this.dz = dz;
			this.length = length;
			this.life = life;
			this.lies = lies;
			tint = GuardianDraw.DANGER;
		}

		@Override
		boolean warns(){
			return true;
		}

		private void strip(Tessellator t, double[] cam, double half, double off, double to, double up){
			double sx = -dz, sz = dx, ax = x + sx * off - cam[0], az = z + sz * off - cam[2], cy = y + up - cam[1];
			t.addVertex(ax - sx * half, cy, az - sz * half);
			t.addVertex(ax + sx * half, cy, az + sz * half);
			t.addVertex(ax + dx * to + sx * half, cy, az + dz * to + sz * half);
			t.addVertex(ax + dx * to - sx * half, cy, az + dz * to - sz * half);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / life, to = length * GuardianShapes.easeOut(k * 3), half = lies ? AirRules.BLADE_HALF : 0.35D;
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0, 0.22D + 0.2D * k);
			strip(t, cam, half, 0, to, 0.05D);
			GuardianDraw.colour(t, tint, 0.5D, 0.9D);
			strip(t, cam, 0.05D, half, to, 0.06D);
			strip(t, cam, 0.05D, -half, to, 0.06D);
			GuardianDraw.colour(t, GuardianDraw.WHITE, 1, 0.9D * k);
			strip(t, cam, half * (1 - k), 0, to, 0.07D);
			t.draw();
		}
	}

	/** He fell: stars of wind go around his head for as long as he can be struck, and then his feathers come back to him. */
	static final class Dizzy extends EarthScenes.Scene {
		private final int boss;

		Dizzy(int boss, double x, double y, double z){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			tint = GuardianDraw.GOLD;
			life = AirRules.STAGGER_END / 20.0D;
		}

		@Override
		void tick(World world){
			EntityAirGuardian b = AirScenes.boss(boss);
			if (b == null || age() > 0.4D && b.getCurrentAction() != BossActions.STAGGERED){
				life = age();
				return;
			}
			x = b.posX;
			y = b.posY;
			z = b.posZ;
			if (life - age() < 0.8D) for (int i = GuardianBits.many(7); i > 0; i--) GuardianBits.inward(x, y + 2.2D, z, 5, 0.4D, 0.07D, i % 3 == 0 ? GuardianDraw.WHITE : AirBody.SKY);
			else if (GuardianBits.many(1) > 0) puff(x + GuardianBits.jitter(1.6D), y + 0.2D, z + GuardianBits.jitter(1.6D), GuardianBits.jitter(1.5D), 0.5D, GuardianBits.jitter(1.5D), 0.8D, 0.35D, AirBody.CLOUD);
		}

		private double shown(){
			return GuardianShapes.clamp(age() * 4 - 1) * GuardianShapes.clamp((life - age()) * 4);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double a = shown(), cx = x - cam[0], cy = y + 3.1D - cam[1], cz = z - cam[2];
			if (a <= 0.01D) return;
			t.startDrawingQuads();
			for (int i = 0; i < 5; i++){
				double q = age() * 5 + i * Math.PI * 2 / 5, s = 0.46D + 0.07D * Math.sin(age() * 9 + i);
				double[] p = {cx + Math.cos(q) * 1.6D, cy + 0.22D * Math.sin(q + 0.7D), cz + Math.sin(q) * 1.6D}, was = {cx + Math.cos(q - 0.9D) * 1.6D, cy + 0.22D * Math.sin(q - 0.2D), cz + Math.sin(q - 0.9D) * 1.6D};
				GuardianDraw.colour(t, tint, 0.1D, 0.55D * a);
				GuardianDraw.line(t, p, was, 0.10D, 0);
				for (int j = 0; j < 4; j++){
					double b = j * Math.PI / 2 + age() * 3, l = j % 2 == 0 ? s : s * 0.75D;
					double[] tip = new double[3];
					for (int c = 0; c < 3; c++) tip[c] = p[c] + (view[0][c] * Math.cos(b) + view[1][c] * Math.sin(b)) * l;
					GuardianDraw.colour(t, tint, 0.75D, a);
					GuardianDraw.line(t, p, tip, 0.15D, 0);
				}
			}
			t.draw();
			double beat = (age() * 1.4D) % 1.0D;
			GuardianDraw.ring(t, cx, y + 0.06D - cam[1], cz, (1 + 2.2D * beat) * 0.93D, 1 + 2.2D * beat, tint, 0.3D, 0, 0.75D * a * (1 - beat));
		}
	}

	// ---------------------------------------------------------------- the eye of the hurricane

	/** The whole place inside of a hurricane, and its eye wandering over the ground: there, and only there, the air is still. */
	static final class Storm extends EarthScenes.Scene {
		private final int boss;
		private final double seed;
		private final Funnel wall = new Funnel(16, 18.5D, 11), wall2 = new Funnel(11, 14, 9), eye = new Funnel(AirRules.EYE_RADIUS, AirRules.EYE_RADIUS + 0.8D, 6);
		private double closed = -1;

		Storm(int boss, double x, double y, double z, double seed, float[] tint){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.seed = seed;
			this.tint = tint;
			life = AirRules.EYE_END / 20.0D + 1;
			wall.bands = 16;
			wall.clear = wall2.clear = 5;
			wall.wide = 1.3D;
			wall.speed = 0.55D;
			wall.twist = 0.6D;
			wall2.bands = 9;
			wall2.wide = 0.9D;
			wall2.speed = 0.8D;
			wall2.twist = 0.5D;
			wall2.seed = 3;
			eye.bands = 5;
			eye.clear = 2;
			eye.speed = 0.35D;
			eye.wide = 0.35D;
			eye.seed = 8;
		}

		/** The tick of its move: the server counts the same way. */
		private double tick(){
			EntityAirGuardian b = AirScenes.boss(boss);
			return b != null && b.getCurrentAction() == BossActions.DOMAIN ? b.getTicksInCurrentAction() + ArcaneEffects.partial : age() * 20;
		}

		private double shown(){
			if (closed < 0 && age() > 0.4D && (!doing(boss, BossActions.DOMAIN) || tick() > AirRules.EYE_STOP)){
				closed = age();
				life = closed + 0.6D;
			}
			return GuardianShapes.smooth((age() * 20 - 8) / 24.0D) * (closed < 0 ? 1 : 1 - GuardianShapes.smooth((age() - closed) / 0.6D));
		}

		private double[] middle(){
			double[] e = AirRules.eye(tick(), seed);
			return new double[]{x + e[0], z + e[1]};
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			double a = shown();
			double[] e = middle();
			boolean blows = tick() > AirRules.EYE_OPEN;
			for (int i = GuardianBits.many(blows ? 22 : 7); i > 0 && a > 0.2D; i--){
				double q = random() * Math.PI * 2, r = AirRules.EYE_REACH * Math.sqrt(random()), px = x + Math.cos(q) * r, pz = z + Math.sin(q) * r, v = 14 + 8 * random();
				if (Math.hypot(px - e[0], pz - e[1]) < AirRules.EYE_RADIUS + 0.8D) continue;
				GuardianBits.streak(px, y + 0.3D + 5 * random(), pz, -Math.sin(q) * v, 1.5D, Math.cos(q) * v, 0.5D, 0.06D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			}
			for (int i = GuardianBits.many(3); i > 0 && blows; i--){
				double q = random() * Math.PI * 2, r = 6 + 11 * random();
				puff(x + Math.cos(q) * r, y + 0.5D, z + Math.sin(q) * r, -Math.sin(q) * 12, 0.7D, Math.cos(q) * 12, 0.8D, 0.7D, THUNDER);
			}
			for (int i = GuardianBits.many(2); i > 0; i--) GuardianBits.mote(e[0] + GuardianBits.jitter(3), y + 0.2D, e[1] + GuardianBits.jitter(3), 0, 1.4D, 0, 1.2D, 0.05D, AirBody.SKY);
			if (blows && random() < 0.045D) Lightning.flash = GuardianDraw.now();
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double a = shown(), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			clouds(t, cx, cy + 12, cz, 20, a, 90, 31);
			wall.solid(t, cx, cy - 1, cz, age(), GuardianDraw.mix(THUNDER, tint, 0.45D), 0.85D * a);
			wall2.solid(t, cx, cy + 5, cz, age(), GuardianDraw.mix(THUNDER, AirBody.CLOUD, 0.5D), 0.35D * a);
			// all the ground that is not safe
			double[] e = middle();
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i <= 64; i++){
				double q = Math.PI * 2 * i / 64, r = AirRules.EYE_RADIUS;
				GuardianDraw.colour(t, INK, 0, 0.42D * a);
				t.addVertex(e[0] + Math.cos(q) * r - cam[0], cy + 0.035D, e[1] + Math.sin(q) * r - cam[2]);
				t.addVertex(cx + Math.cos(q) * AirRules.EYE_REACH, cy + 0.035D, cz + Math.sin(q) * AirRules.EYE_REACH);
			}
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double a = shown(), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			double[] e = middle();
			double ex = e[0] - cam[0], ez = e[1] - cam[2], r = AirRules.EYE_RADIUS * GuardianShapes.overshoot(age() / 0.5D), beat = 0.8D + 0.2D * Math.sin(age() * 6);
			wall.shine(t, cx, cy - 1, cz, age(), tint, 0.8D * a);
			// the eye: light from above
			GuardianDraw.ring(t, ex, cy + 0.06D, ez, r * 0.93D, r, AirBody.SKY, 0.6D, 0.95D * a, 0.95D * a);
			GuardianDraw.ring(t, ex, cy + 0.05D, ez, 0, r, AirBody.SKY, 0.3D, 0.16D * a, 0.30D * a * beat);
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i <= 40; i++){
				double q = Math.PI * 2 * i / 40;
				GuardianDraw.colour(t, AirBody.SKY, 0.4D, 0.10D * a);
				t.addVertex(ex + Math.cos(q) * r, cy, ez + Math.sin(q) * r);
				GuardianDraw.colour(t, AirBody.SKY, 0.4D, 0.02D);
				t.addVertex(ex + Math.cos(q) * r * 0.9D, cy + 12, ez + Math.sin(q) * r * 0.9D);
			}
			t.draw();
			eye.foot = r;
			eye.top = r + 0.6D;
			eye.shine(t, ex, cy, ez, age(), AirBody.SKY, 0.8D * a);
			double lit = 1 - (GuardianDraw.now() - Lightning.flash) / 0.25D;
			if (lit > 0 && a > 0.5D) bolt(t, cx, cy, cz, lit);
		}

		/** Lightning between the clouds and the wall, only for show. */
		private void bolt(Tessellator t, double cx, double cy, double cz, double lit){
			long s = (long)(Lightning.flash * 100);
			double a = h(s, 1, 1) * Math.PI * 2, px = cx + Math.cos(a) * 17, pz = cz + Math.sin(a) * 17, py = cy + 13;
			t.startDrawingQuads();
			for (int i = 0; i < 9; i++){
				double nx = px + (h(s, i, 2) - 0.5D) * 3.2D, nz = pz + (h(s, i, 3) - 0.5D) * 3.2D, ny = py - 1.7D;
				GuardianDraw.colour(t, AirBody.STORM, 0.2D, 0.6D * lit);
				GuardianDraw.line(t, new double[]{px, py, pz}, new double[]{nx, ny, nz}, 0.32D, 0.32D);
				GuardianDraw.colour(t, AirBody.STORM, 1, lit);
				GuardianDraw.line(t, new double[]{px, py, pz}, new double[]{nx, ny, nz}, 0.10D, 0.10D);
				px = nx;
				py = ny;
				pz = nz;
			}
			t.draw();
		}

		@Override
		double dark(){
			return 0.85D * shown();
		}
	}

	/** When the last lightning of the storm was. */
	private static final class Lightning {
		static double flash = -9;
	}

	// ---------------------------------------------------------------- dying

	/** Its feathers come down one by one, the wind takes it apart, and for one moment the sky is clear. */
	static final class Death extends EarthScenes.Scene {
		private final Funnel funnel = new Funnel(1.2D, 3.4D, 8);
		private boolean burst;

		Death(double x, double y, double z, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			life = AirRules.DIE_BURST / 20.0D + 5;
			funnel.bands = 7;
			funnel.speed = 0.9D;
		}

		private double tick(){
			return age() * 20;
		}

		private double wind(){
			return GuardianShapes.smooth((tick() - 58) / 26.0D) * (1 - GuardianShapes.clamp((tick() - AirRules.DIE_BURST) / 5.0D));
		}

		@Override
		void tick(World world){
			double tick = tick();
			if (tick < AirRules.DIE_BURST){
				if (tick > 20 && tick < 66) for (int i = GuardianBits.many(2); i > 0; i--) GuardianBits.mote(x + GuardianBits.jitter(1.6D), y + 1 + 2 * random(), z + GuardianBits.jitter(1.6D), 0, 0.9D, 0, 1.2D, 0.05D, tint);
				if (tick > 66) for (int i = GuardianBits.many(6); i > 0; i--){
					double a = random() * Math.PI * 2;
					GuardianBits.streak(x + Math.cos(a) * 1.6D, y + 4 * random(), z + Math.sin(a) * 1.6D, -Math.sin(a) * 8, 7, Math.cos(a) * 8, 0.5D, 0.06D, i % 2 == 0 ? tint : AirBody.CLOUD);
				}
				if (tick > 86) for (int i = GuardianBits.many(9); i > 0; i--) GuardianBits.inward(x, y + 3.6D, z, 8, 0.35D, 0.08D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
				return;
			}
			if (!burst){
				burst = true;
				double cy = y + 3.6D;
				EarthEffects.add(new EarthScenes.Shout(x, cy, z, AirBody.CLOUD, 1.5D));
				EarthEffects.add(new Gale(x, y, z, 13, tint));
				EarthEffects.add(new Feathers(x, cy, z, 150, 15, 10, 0.5D, 4.8D, tint));
				GuardianScreen.hit(x, cy, z, 1.1D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 48), AirBody.CLOUD);
			}
			if (tick < AirRules.DIE_BURST + 60) for (int i = GuardianBits.many(2); i > 0; i--) GuardianBits.mote(x + GuardianBits.jitter(8), y + 0.2D, z + GuardianBits.jitter(8), 0, 0.8D, 0, 1.9D, 0.06D, i == 1 ? AirBody.CLOUD : AirBody.SKY);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			funnel.solid(t, x - cam[0], y - cam[1], z - cam[2], age(), AirBody.CLOUD, 0.6D * wind());
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double tick = tick(), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			funnel.shine(t, cx, cy, cz, age(), tint, wind());
			double open = GuardianShapes.easeOut((tick - AirRules.DIE_BURST) / 9.0D), left = 1 - GuardianShapes.smooth((tick - AirRules.DIE_BURST - 20) / 40.0D);
			if (tick > 56) sigil(t, cx, cy + 0.05D, cz, 4.4D * GuardianShapes.overshoot((tick - 56) / 14.0D) + 5 * open, -age() * 1.4D, tint, 0.9D * left);
			double k = (tick - AirRules.DIE_BURST) / 34.0D;
			if (k <= 0 || k >= 1) return;
			// the sky opens above
			double w = 2.0D * (1 - GuardianShapes.easeOut(k)) + 0.04D;
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.25D, 0.8D * (1 - k));
			GuardianDraw.line(t, new double[]{cx, cy, cz}, new double[]{cx, cy + 60, cz}, w, w * 1.6D);
			GuardianDraw.colour(t, tint, 1, 1 - k);
			GuardianDraw.line(t, new double[]{cx, cy, cz}, new double[]{cx, cy + 60, cz}, w * 0.45D, w * 0.6D);
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double k = (tick() - 90) / 14.0D;
			if (k <= 0 || k >= 1) return;
			GuardianDraw.colour(t, tint, 0.8D, 0.9D);
			GuardianDraw.sprite(t, view, x - cam[0], y + 3.6D - cam[1], z - cam[2], 0.5D + 3.5D * GuardianShapes.easeIn(k), 2 * k);
		}

		@Override
		double dark(){
			return tick() < AirRules.DIE_BURST ? 0.75D * GuardianShapes.clamp(tick() / 24.0D) : 0;
		}
	}
}

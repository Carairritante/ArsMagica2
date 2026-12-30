package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.EntityLifeGuardian;
import am2.bosses.life.LifeRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/** Each thing the Life Guardian does to the world around it, as a picture that knows its own age. */
final class LifeScenes {
	private static final double[] X = LifeDraw.X, Z = LifeDraw.Z, UP = {0, 1, 0};
	private static final float[] BARK = {0.98F, 0.86F, 0.52F};

	private LifeScenes(){}

	private static double h(long seed, int a, int b){
		return GuardianShapes.hash(seed, a, b);
	}

	private static long frame(){
		return (long)Math.floor(GuardianDraw.now() * 12.0D);
	}

	private static double random(){
		return GuardianBits.RANDOM.nextDouble();
	}

	private static double[] rel(double[] p, double[] cam){
		return new double[]{p[0] - cam[0], p[1] - cam[1], p[2] - cam[2]};
	}

	static EntityLifeGuardian boss(int id){
		World world = Minecraft.getMinecraft().theWorld;
		Entity e = world == null ? null : world.getEntityByID(id);
		return e instanceof EntityLifeGuardian && !e.isDead ? (EntityLifeGuardian)e : null;
	}

	private static boolean doing(int id, BossActions action){
		EntityLifeGuardian b = boss(id);
		return b != null && b.getHealth() > 0 && b.getCurrentAction() == action;
	}

	/** Where something is in this frame, so much of its height up. */
	private static double[] at(Entity e, double up){
		float p = ArcaneEffects.partial;
		return new double[]{e.lastTickPosX + (e.posX - e.lastTickPosX) * p, e.lastTickPosY + (e.posY - e.lastTickPosY) * p - (e.posY - e.boundingBox.minY) + up, e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * p};
	}

	private static double[] heart(EntityLifeGuardian b){
		return at(b, LifeRules.HEART);
	}

	// ---------------------------------------------------------------- petals and feathers in the air

	/** Petals, or feathers, that are thrown and come down turning. */
	static final class Petals extends EarthScenes.Scene {
		private final List<double[]> bits = new ArrayList<double[]>();
		private final boolean feathers;

		Petals(double x, double y, double z, double spread, int count, double speed, double up, double life, float[] tint, boolean feathers){
			this.x = x;
			this.y = y;
			this.z = z;
			this.life = life;
			this.tint = tint;
			this.feathers = feathers;
			for (int i = GuardianBits.many(count); i > 0; i--){
				double a = random() * Math.PI * 2, v = speed * (0.3D + 0.7D * random());
				bits.add(new double[]{x + Math.cos(a) * spread * random(), y + GuardianBits.jitter(spread * 0.5D), z + Math.sin(a) * spread * random(), Math.cos(a) * v, up * (0.3D + 0.9D * random()), Math.sin(a) * v, random() * 9, 0.6D + 0.8D * random(), life * (0.55D + 0.45D * random())});
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double age = age();
			t.startDrawingQuads();
			for (double[] s : bits){
				double k = age / s[8];
				if (k >= 1) continue;
				double run = (1 - Math.exp(-1.9D * age)) / 1.9D, sway = 0.4D * Math.min(1, age) * Math.sin(age * 2.3D + s[6]), size = s[7] * Math.min(1, k * 9) * Math.min(1, (1 - k) * 4);
				double px = s[0] + s[3] * run + sway - cam[0], py = s[1] + s[4] * run - 0.75D * age * Math.min(1, age) - cam[1], pz = s[2] + s[5] * run + sway * Math.cos(s[6]) - cam[2];
				double a = s[6] + age * 1.9D, b = 0.9D * Math.sin(age * 2.7D + s[6]);
				double[] way = {Math.cos(a) * Math.cos(b), Math.sin(b), Math.sin(a) * Math.cos(b)}, side = GuardianShapes.unit(new double[]{-Math.sin(a), 0.7D * Math.cos(age * 3 + s[6]), Math.cos(a)});
				if (feathers) LifeDraw.feather(t, new double[]{px, py, pz}, way, side, 0.55D * size, 0.09D * size, LifeDraw.PALE, tint, 1);
				else LifeDraw.petal(t, new double[]{px, py, pz}, way, side, 0.30D * size, 0.13D * size, LifeDraw.PALE, tint, 1, 0.06D * size, UP);
			}
			t.draw();
		}
	}

	/** A flower that opens flat over the ground, with its petals curled up. */
	private static void flower(Tessellator t, double[] m, double size, double open, double turn, int petals, float[] from, float[] to, double alpha){
		for (int ring = 0; ring < 2; ring++) for (int i = 0; i < petals; i++){
			double a = turn + Math.PI * 2 * (i + ring * 0.5D) / petals, tilt = GuardianShapes.lerp(1.45D, ring == 0 ? 0.18D : 0.75D, open), c = Math.cos(tilt), s = Math.sin(tilt);
			double[] way = {Math.cos(a) * c, s, Math.sin(a) * c}, side = {-Math.sin(a), 0, Math.cos(a)};
			LifeDraw.petal(t, m, way, side, size * (ring == 0 ? 1 : 0.72D), size * 0.27D, from, to, alpha, size * 0.22D * open, UP);
		}
	}

	// ---------------------------------------------------------------- appearing

	/** The moon looks down, its seals are drawn on the air, and the seed comes down the light. */
	static final class Rise extends EarthScenes.Scene {
		private int beats;

		Rise(double x, double y, double z){
			this.x = x;
			this.y = y;
			this.z = z;
			tint = LifeDraw.GOLD;
			life = LifeRules.RISE_END / 20.0D + 0.8D;
		}

		private double tick(){
			return age() * 20;
		}

		private double fade(){
			return 1 - GuardianShapes.smooth((tick() - LifeRules.RISE_OPEN - 4) / 22.0D);
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			double tick = tick();
			int[] at = {80, 89};
			while (beats < 2 && tick >= at[beats]){
				beats++;
				EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.45D, tint));
				GuardianScreen.hit(x, y + 2, z, 0.3D, tint);
			}
			if (tick < LifeRules.RISE_OPEN) for (int i = GuardianBits.many(3); i > 0; i--){
				double a = random() * Math.PI * 2, r = 2.6D * random();
				GuardianBits.mote(x + Math.cos(a) * r, y + 14 * random(), z + Math.sin(a) * r, 0, -2.2D, 0, 1.6D, 0.05D, i % 2 == 0 ? LifeDraw.PALE : tint);
			}
			if (tick > 60 && tick < LifeRules.RISE_OPEN) for (int i = GuardianBits.many(5); i > 0; i--) GuardianBits.inward(x, y + LifeRules.HEART, z, 6, 0.4D, 0.06D, i % 2 == 0 ? LifeDraw.LEAF : LifeDraw.PALE);
		}

		/** Where the light falls the ground flowers, from the middle outwards. */
		@Override
		void marks(Tessellator t, double[] cam){
			double gone = GuardianShapes.smooth((tick() - LifeRules.RISE_OPEN) / 16.0D);
			if (gone >= 1) return;
			t.startDrawingQuads();
			for (int i = 0; i < 24; i++){
				double when = 0.7D + i * 0.13D, a = i * 2.39996D, r = 1.1D + 0.95D * Math.sqrt(i), k = age() - when;
				if (k <= 0) continue;
				flower(t, new double[]{x + Math.cos(a) * r - cam[0], y + 0.04D - cam[1], z + Math.sin(a) * r - cam[2]}, (0.34D + 0.26D * h(11, i, 1)) * GuardianShapes.overshoot(k / 0.35D) * (1 - gone), GuardianShapes.smooth(k), a, 6, LifeDraw.PALE, i % 4 == 0 ? LifeDraw.LEAF : tint, 1);
			}
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double tick = tick(), f = fade(), in = GuardianShapes.clamp(tick / 14.0D);
			if (f <= 0) return;
			double cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			// the beam: rays side by side that breathe, from the sky to the ground
			t.startDrawingQuads();
			for (int i = 0; i < 9; i++){
				double a = Math.PI * 2 * i / 9 + age() * 0.15D, r = i == 0 ? 0 : 1.5D, w = (0.55D + 0.35D * Math.sin(age() * 1.6D + i * 2)) * in;
				double px = cx + Math.cos(a) * r, pz = cz + Math.sin(a) * r;
				GuardianDraw.beam(t, new double[]{px, cy + 0.03D, pz}, new double[]{px * 0.92D, cy + 34, pz * 0.92D}, w, w * 1.6D, i % 2 == 0 ? LifeDraw.PALE : tint, 0.4D, 0.20D * f * in);
			}
			t.draw();
			LifeDraw.glow(t, new double[]{cx, cy + 0.06D, cz}, X, Z, 5.4D * GuardianShapes.overshoot(tick / 16.0D), age() * 0.5D, tint, 0.95D * f);
			GuardianDraw.wall(t, cx, cy + 0.04D, cz, 5.4D * in, 5.6D, 1.2D, tint, 0.1D, 0.34D * f * in, frame());
			// four seals written on the sides, which close in and stay with it
			double shut = GuardianShapes.smooth((tick - 70) / 26.0D), r = GuardianShapes.lerp(5.6D, 2.05D, shut), up = GuardianShapes.lerp(3.2D, LifeRules.HEART, shut);
			for (int i = 0; i < 4; i++){
				double k = GuardianShapes.overshoot((tick - 14 - i * 7) / 9.0D);
				if (tick < 14 + i * 7) continue;
				double q = age() * 0.9D + i * Math.PI / 2;
				LifeDraw.glow(t, new double[]{cx + Math.cos(q) * r, cy + up, cz + Math.sin(q) * r}, new double[]{-Math.sin(q), 0, Math.cos(q)}, UP, GuardianShapes.lerp(1.35D, 0.6D, shut) * k, age(), LifeDraw.LEAF, 0.95D * f);
			}
		}

		@Override
		double dark(){
			return 0.8D * fade();
		}
	}

	/** Half its life gone: petals fly in and shut around it, and the light inside breaks out through more and more cracks. */
	static final class Egg extends EarthScenes.Scene {
		private final int boss;

		Egg(int boss, double x, double y, double z){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			tint = LifeDraw.ROSE;
			life = LifeRules.ENRAGE_BURST / 20.0D;
		}

		@Override
		void tick(World world){
			if (age() > 0.4D && !doing(boss, BossActions.ENRAGING)) life = 0;
			for (int i = GuardianBits.many(4 + (int)(5 * age())); i > 0; i--) GuardianBits.inward(x, y + LifeRules.HEART, z, 6.5D, 0.45D, 0.06D, i % 3 == 0 ? LifeDraw.GOLD : tint);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = age() / life;
			t.startDrawingQuads();
			for (int i = 0; i < 46; i++){
				double in = GuardianShapes.clamp((k - 0.008D * i) / 0.55D), r = GuardianShapes.lerp(9, 1.95D, GuardianShapes.easeOut(in)), a = i * 2.39996D + 7 * in + age() * 1.5D, up = Math.acos(1 - 2 * (i + 0.5D) / 46);
				if (in <= 0) continue;
				double[] out = {Math.cos(a) * Math.sin(up), Math.cos(up), Math.sin(a) * Math.sin(up)}, side = {-Math.sin(a), 0, Math.cos(a)}, way = GuardianShapes.unit(GuardianShapes.cross(out, side));
				double size = Math.min(1, in * 5);
				LifeDraw.petal(t, new double[]{x + out[0] * r - cam[0], y + LifeRules.HEART + 0.6D + out[1] * r * 1.15D - cam[1], z + out[2] * r - cam[2]}, way, side, 1.45D * size, 0.56D * size, LifeDraw.PALE, tint, 1, -0.4D, out);
			}
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / life, cx = x - cam[0], cy = y + LifeRules.HEART + 0.6D - cam[1], cz = z - cam[2];
			LifeDraw.glow(t, new double[]{cx, y + 0.06D - cam[1], cz}, X, Z, 5.0D * GuardianShapes.overshoot(age() / 0.5D), age() * (0.6D + 2 * k), tint, 0.95D);
			t.startDrawingQuads();
			for (int i = 0; i < 26; i++){
				double when = 0.35D + 0.6D * i / 26;
				if (k < when) continue;
				double a = 6.28D * h(21, i, 1) + age() * 0.4D, b = 1.2D * (h(21, i, 2) - 0.35D), out = 3.5D + 5.0D * GuardianShapes.easeOut((k - when) / 0.12D);
				double[] d = {Math.cos(a) * Math.cos(b), Math.sin(b), Math.sin(a) * Math.cos(b)};
				GuardianDraw.beam(t, new double[]{cx + d[0] * 1.4D, cy + d[1] * 1.4D, cz + d[2] * 1.4D}, new double[]{cx + d[0] * out, cy + d[1] * out, cz + d[2] * out}, 0.05D, 0.42D, i % 3 == 0 ? LifeDraw.GOLD : tint, 0.45D, 0.75D);
			}
			t.draw();
		}

		@Override
		double dark(){
			return 0.7D * GuardianShapes.smooth(age() / 0.8D);
		}
	}

	// ---------------------------------------------------------------- its children

	/** A bud of light opens on the ground and a child stands in it; or it goes back into light. */
	static final class Child extends EarthScenes.Scene {
		private final double wide;
		private final boolean comes;

		Child(double x, double y, double z, double wide, boolean comes, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.wide = 0.9D + wide;
			this.comes = comes;
			this.tint = tint;
			life = comes ? 1.5D : 0.8D;
		}

		@Override
		void tick(World world){
			if (age() < 0.7D) for (int i = GuardianBits.many(3); i > 0; i--){
				double a = random() * Math.PI * 2;
				GuardianBits.mote(x + Math.cos(a) * wide * 0.6D, y + 0.2D, z + Math.sin(a) * wide * 0.6D, 0, 2.6D, 0, 1.0D, 0.06D, i % 2 == 0 ? LifeDraw.LEAF : tint);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			if (!comes) return;
			double k = age() / life, s = GuardianShapes.overshoot(age() / 0.25D) * (1 - GuardianShapes.smooth((k - 0.7D) / 0.3D));
			t.startDrawingQuads();
			flower(t, new double[]{x - cam[0], y + 0.05D - cam[1], z - cam[2]}, wide * 1.25D * s, GuardianShapes.smooth((age() - 0.15D) / 0.4D), age() * 0.5D, 7, LifeDraw.PALE, tint, 1);
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double left = 1 - age() / life, cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			LifeDraw.glow(t, new double[]{cx, cy + 0.07D, cz}, X, Z, wide * 1.5D * GuardianShapes.overshoot(age() / 0.25D), -age() * 2, LifeDraw.LEAF, left);
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.5D, left * left);
			GuardianDraw.line(t, new double[]{cx, cy, cz}, new double[]{cx, cy + 9 * GuardianShapes.easeOut(age() * 3), cz}, 0.55D * left, 0);
			t.draw();
		}
	}

	/** Threads between it and its children. A blow runs along one of them as a knot of light. */
	static final class Threads extends EarthScenes.Scene {
		private final int boss;
		private final List<double[]> pulses = new ArrayList<double[]>();
		private double[][] ends = {};
		private double[] from;

		Threads(int boss){
			this.boss = boss;
			life = Double.MAX_VALUE;
		}

		@Override
		boolean warns(){
			return true;
		}

		void pulse(int child){
			pulses.add(new double[]{child, GuardianDraw.now()});
		}

		/** Dispel: every thread falls to pieces. */
		void cut(){
			if (from == null) return;
			for (double[] e : ends) for (int i = 1; i < 5; i++){
				double k = i / 5.0D;
				EarthEffects.add(new ArcaneScenes.Shards(GuardianShapes.lerp(from[0], e[0], k), GuardianShapes.lerp(from[1], e[1], k), GuardianShapes.lerp(from[2], e[2], k), 0.15D, 9, 4, 0.16D, 0.8D, tint));
			}
		}

		@Override
		void tick(World world){
			EntityLifeGuardian b = boss(boss);
			if (b == null || b.getHealth() <= 0){
				life = 0;
				return;
			}
			x = b.posX;
			y = b.posY;
			z = b.posZ;
			tint = LifeBody.tint(b);
			for (int i = pulses.size() - 1; i >= 0; i--) if (GuardianDraw.now() - pulses.get(i)[1] > 0.5D) pulses.remove(i);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			EntityLifeGuardian b = boss(boss);
			if (b == null || b.getHealth() <= 0 || b.getThreads().length() == 0) return;
			from = heart(b);
			String[] ids = b.getThreads().split(" ");
			List<double[]> now = new ArrayList<double[]>();
			t.startDrawingQuads();
			for (String s : ids){
				int id = Integer.parseInt(s);
				Entity e = b.worldObj.getEntityByID(id);
				if (e == null || e.isDead) continue;
				double[] to = at(e, e.height * 0.6D), a = rel(from, cam), c = rel(to, cam);
				now.add(to);
				LifeDraw.thread(t, a, c, GuardianDraw.now(), 0.05D, 0.085D, tint, 0, 0.30D, 1);
				LifeDraw.thread(t, a, c, GuardianDraw.now(), 0.05D, 0.020D, tint, 0.65D, 0.95D, 2);
				for (double[] p : pulses) if ((int)p[0] == id) for (int i = 0; i < 7; i++){
					double k = GuardianShapes.easeIn((GuardianDraw.now() - p[1]) / 0.28D) - i * 0.045D;
					if (k < 0 || k > 1) continue;
					double[] q = LifeDraw.on(a, c, k, GuardianDraw.now(), 0.05D), d = GuardianShapes.unit(new double[]{c[0] - a[0], c[1] - a[1], c[2] - a[2]});
					GuardianDraw.colour(t, GuardianDraw.WHITE, 1, 0.9D - i * 0.12D);
					double w = 0.24D - i * 0.026D;
					GuardianDraw.line(t, new double[]{q[0] - d[0] * w * 2, q[1] - d[1] * w * 2, q[2] - d[2] * w * 2}, new double[]{q[0] + d[0] * w * 2, q[1] + d[1] * w * 2, q[2] + d[2] * w * 2}, w * 0.4D, w);
				}
				// the knot that ties it, over its head
				double beat = LifeBody.pulse(b.ticksExisted + ArcaneEffects.partial, b.isEnraged());
				GuardianDraw.colour(t, tint, 0.4D, 0.95D);
				LifeDraw.heart(t, view, rel(at(e, e.height + 0.55D), cam), 0.20D + 0.05D * beat, 0.022D);
			}
			t.draw();
			ends = now.toArray(new double[now.size()][]);
		}
	}

	/** Called while it is drawn: its threads are drawn for as long as it is there. */
	static void threads(EntityLifeGuardian b){
		if (b.getThreads().length() == 0 || of(b.getEntityId()) != null) return;
		EarthEffects.add(new Threads(b.getEntityId()));
	}

	static Threads of(int boss){
		for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof Threads && ((Threads)s).boss == boss && s.life > 0) return (Threads)s;
		return null;
	}

	/** The life of a fallen child on its way back. */
	static final class Soul extends EarthScenes.Scene {
		private final int boss;
		private final double[] from;
		private double[] to;

		Soul(int boss, double x, double y, double z){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			from = new double[]{x, y, z};
			to = new double[]{x, y, z};
			tint = LifeDraw.LEAF;
			life = LifeRules.SOUL_TIME / 20.0D + 0.4D;
		}

		@Override
		boolean warns(){
			return true;
		}

		private double[] place(double age){
			EntityLifeGuardian b = boss(boss);
			if (b != null) to = heart(b);
			double k = LifeRules.soul(age * 20 / LifeRules.SOUL_TIME);
			return new double[]{GuardianShapes.lerp(from[0], to[0], k), GuardianShapes.lerp(from[1], to[1], k), GuardianShapes.lerp(from[2], to[2], k)};
		}

		/** Whether it is the one that ended at a place. */
		boolean ended(double px, double py, double pz){
			double[] p = place(age());
			if (life <= 0 || Math.abs(p[0] - px) + Math.abs(p[1] - py) + Math.abs(p[2] - pz) > 4) return false;
			life = 0;
			return true;
		}

		@Override
		void tick(World world){
			double[] p = place(age());
			for (int i = GuardianBits.many(3); i > 0; i--) GuardianBits.mote(p[0] + GuardianBits.jitter(0.25D), p[1] + GuardianBits.jitter(0.25D), p[2] + GuardianBits.jitter(0.25D), 0, 0.5D, 0, 0.9D, 0.05D, i == 0 ? LifeDraw.PALE : tint);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double age = age(), in = GuardianShapes.overshoot(age / 0.3D);
			t.startDrawingQuads();
			for (int i = 0; i < 12; i++){
				double[] a = rel(place(Math.max(0, age - i * 0.045D)), cam), b = rel(place(Math.max(0, age - (i + 1) * 0.045D)), cam);
				a[1] += 0.12D * Math.sin(age * 6 - i * 0.5D);
				b[1] += 0.12D * Math.sin(age * 6 - (i + 1) * 0.5D);
				if (Math.abs(a[0] - b[0]) + Math.abs(a[2] - b[2]) + Math.abs(a[1] - b[1]) < 1.0E-4D) continue;
				GuardianDraw.colour(t, tint, 0.3D, 0.75D * (1 - i / 12.0D));
				GuardianDraw.line(t, a, b, 0.17D * (1 - i / 12.0D), 0.17D * (1 - (i + 1) / 12.0D));
			}
			double[] m = rel(place(age), cam);
			m[1] += 0.12D * Math.sin(age * 6);
			GuardianDraw.colour(t, GuardianDraw.WHITE, 1, 1);
			LifeDraw.heart(t, view, m, (0.24D + 0.04D * Math.sin(age * 12)) * in, 0.045D);
			GuardianDraw.colour(t, tint, 0, 0.8D);
			LifeDraw.heart(t, view, m, (0.36D + 0.05D * Math.sin(age * 12)) * in, 0.03D);
			t.draw();
			// a ring under it, so that one sees where to run
			GuardianDraw.ring(t, m[0], m[1] - 0.45D, m[2], 0.5D, 0.62D, tint, 0.3D, 0.1D, 0.7D);
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double[] m = rel(place(age()), cam);
			GuardianDraw.colour(t, tint, 0.5D, 0.9D);
			GuardianDraw.sprite(t, view, m[0], m[1], m[2], 0.9D, age() * 2);
		}
	}

	// ---------------------------------------------------------------- seeds

	/** A seed that flies in an arc, the mark of where it will land, and the flower that opens there. */
	static final class Seed extends EarthScenes.Scene {
		private final double[] from, to;
		private final double fly = LifeRules.SEED_FLY / 20.0D, turn = random() * 6;
		private boolean open;

		Seed(double[] from, double[] to, float[] tint){
			this.from = from;
			this.to = to;
			this.tint = tint;
			x = to[0];
			y = to[1];
			z = to[2];
			life = fly + 1.0D;
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			if (age() < fly){
				double[] p = LifeRules.seed(from, to, age() / fly);
				for (int i = GuardianBits.many(2); i > 0; i--) GuardianBits.mote(p[0], p[1], p[2], GuardianBits.jitter(0.6D), 0, GuardianBits.jitter(0.6D), 0.6D, 0.06D, i % 2 == 0 ? LifeDraw.PALE : tint);
				return;
			}
			if (open) return;
			open = true;
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.3D, tint));
			EarthEffects.add(new Petals(x, y + 0.6D, z, 0.6D, 16, 5, 3.2D, 2.2D, tint, false));
			// spores, which are what makes the head spin
			for (int i = GuardianBits.many(22); i > 0; i--){
				double a = random() * Math.PI * 2, r = LifeRules.SEED_RADIUS * random();
				GuardianBits.mote(x + Math.cos(a) * r, y + 0.4D, z + Math.sin(a) * r, Math.cos(a), 1.6D + random(), Math.sin(a), 1.2D, 0.06D, i % 3 == 0 ? LifeDraw.LEAF : tint);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double age = age();
			t.startDrawingQuads();
			if (age < fly){
				double[] p = rel(LifeRules.seed(from, to, age / fly), cam), q = rel(LifeRules.seed(from, to, age / fly + 0.02D), cam), d = GuardianShapes.unit(new double[]{q[0] - p[0], q[1] - p[1] + 1.0E-3D, q[2] - p[2]});
				double[][] v = ArcaneScenes.across(d);
				for (int i = 0; i < 6; i++){
					double a = turn + age * 9 + Math.PI * i / 3, c = Math.cos(a), s = Math.sin(a);
					double[] side = {v[0][0] * c + v[1][0] * s, v[0][1] * c + v[1][1] * s, v[0][2] * c + v[1][2] * s}, out = {v[1][0] * c - v[0][0] * s, v[1][1] * c - v[0][1] * s, v[1][2] * c - v[0][2] * s};
					double[] root = {p[0] - d[0] * 0.45D, p[1] - d[1] * 0.45D, p[2] - d[2] * 0.45D};
					LifeDraw.petal(t, root, GuardianShapes.unit(new double[]{d[0] + out[0] * 0.35D, d[1] + out[1] * 0.35D, d[2] + out[2] * 0.35D}), side, 0.95D, 0.24D, tint, LifeDraw.PALE, 1, -0.28D, out);
				}
			}else {
				double k = (age - fly) / 1.0D;
				flower(t, new double[]{x - cam[0], y + 0.05D - cam[1], z - cam[2]}, LifeRules.SEED_RADIUS * GuardianShapes.overshoot(k / 0.16D) * (1 - GuardianShapes.smooth((k - 0.6D) / 0.4D)), GuardianShapes.easeOut(k / 0.3D), turn, 8, LifeDraw.PALE, tint, 1);
			}
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / fly, cx = x - cam[0], cy = y + 0.05D - cam[1], cz = z - cam[2], r = LifeRules.SEED_RADIUS;
			if (k >= 1) return;
			GuardianDraw.ring(t, cx, cy, cz, r * 0.94D, r, GuardianDraw.DANGER, 0.25D, 0.95D, 0.95D);
			GuardianDraw.ring(t, cx, cy, cz, 0, r * k, GuardianDraw.DANGER, 0, 0.12D, 0.42D);
			LifeDraw.glow(t, new double[]{cx, cy + 0.01D, cz}, X, Z, r * 0.8D, turn + age(), tint, 0.5D * k);
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double k = age() / fly;
			if (k >= 1) return;
			double[] p = rel(LifeRules.seed(from, to, k), cam);
			GuardianDraw.colour(t, tint, 0.5D, 0.8D);
			GuardianDraw.sprite(t, view, p[0], p[1], p[2], 1.1D, age() * 4);
		}
	}

	// ---------------------------------------------------------------- the heartbeat

	/** A beat that runs over the ground: around its ring goes the line one sees beside a sickbed. */
	static final class Beat extends EarthScenes.Scene {
		Beat(double x, double y, double z, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			life = (LifeRules.BEAT_REACH - 1.0D) / LifeRules.BEAT_SPEED / 20.0D + 0.3D;
		}

		@Override
		boolean warns(){
			return true;
		}

		private double radius(){
			return LifeRules.ring(age() * 20);
		}

		private double left(){
			return 1 - GuardianShapes.smooth((radius() - LifeRules.BEAT_REACH + 1.0D) / 3.0D);
		}

		/** The height of the line, p from 0 to 1 over one beat. */
		private static double trace(double p){
			return p < 0.30D ? 0 : p < 0.36D ? 0.16D : p < 0.42D ? -0.10D : p < 0.50D ? (p - 0.42D) / 0.08D : p < 0.58D ? 1 - 1.35D * (p - 0.50D) / 0.08D : p < 0.63D ? -0.35D + 0.35D * (p - 0.58D) / 0.05D : p < 0.80D ? 0.22D * Math.sin(Math.PI * (p - 0.63D) / 0.17D) : 0;
		}

		@Override
		void tick(World world){
			double r = radius();
			if (left() <= 0.1D) return;
			for (int i = GuardianBits.many((int)(3 + r * 0.6D)); i > 0; i--){
				double a = random() * Math.PI * 2;
				GuardianBits.streak(x + Math.cos(a) * r, y + 0.2D, z + Math.sin(a) * r, Math.cos(a) * 6, 3 + 3 * random(), Math.sin(a) * 6, 0.4D, 0.045D, tint);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double r = radius(), a = left(), cx = x - cam[0], cy = y + 0.06D - cam[1], cz = z - cam[2];
			if (a <= 0) return;
			GuardianDraw.ring(t, cx, cy, cz, Math.max(0, r - 2.6D), r, tint, 0, 0, 0.42D * a);
			GuardianDraw.ring(t, cx, cy, cz, r - 0.10D, r + 0.10D, tint, 0.7D, 0.95D * a, 0.95D * a);
			GuardianDraw.wall(t, cx, cy, cz, r, r + 0.25D, 0.9D, tint, 0.15D, 0.42D * a, frame());
			int beats = 10, n = beats * 18;
			for (int pass = 0; pass < 2; pass++){
				double[] before = null;
				t.startDrawingQuads();
				GuardianDraw.colour(t, tint, pass == 0 ? 0 : 0.75D, (pass == 0 ? 0.4D : 1) * a);
				for (int i = 0; i <= n; i++){
					double q = Math.PI * 2 * i / n;
					double[] p = {cx + Math.cos(q) * r, cy + 0.32D + 0.42D * trace(i / 18.0D % 1.0D), cz + Math.sin(q) * r};
					if (before != null) GuardianDraw.line(t, before, p, pass == 0 ? 0.10D : 0.032D, pass == 0 ? 0.10D : 0.032D);
					before = p;
				}
				t.draw();
			}
			// the heart itself, thrown off it
			double k = age() / 0.45D;
			if (k >= 1) return;
			double[] m = {cx, cy + LifeRules.HEART, cz};
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.4D, 1 - k);
			LifeDraw.heart(t, view, m, 1.2D + 2.6D * GuardianShapes.easeOut(k), 0.10D * (1 - k) + 0.02D);
			GuardianDraw.colour(t, tint, 0, 0.6D * (1 - k));
			LifeDraw.heart(t, view, m, 1.0D + 4.2D * GuardianShapes.easeOut(k), 0.05D);
			t.draw();
		}
	}

	// ---------------------------------------------------------------- its wings

	/** Two strokes that meet in front of it and go all the way round. */
	static final class Clap extends EarthScenes.Scene {
		private final double yaw;

		Clap(double x, double y, double z, double yaw, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.yaw = yaw;
			this.tint = tint;
			life = 0.55D;
		}

		/** Two wings of light as long as its reach, which come from behind it and meet in front. */
		@Override
		void marks(Tessellator t, double[] cam){
			double run = GuardianShapes.easeOut(age() / 0.2D), left = 1 - GuardianShapes.smooth((age() - 0.22D) / 0.33D), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			if (left <= 0.02D) return;
			t.startDrawingQuads();
			for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 15; i++){
				// the feathers of the tip arrive first, the others follow
				double u = i / 14.0D, a = yaw + Math.PI / 2 + s * (0.10D + (1 - run) * 2.6D + (1 - u) * (0.35D + 1.1D * run)), low = 0.55D + 2.3D * Math.sin(Math.PI * (0.25D + 0.6D * u));
				double c = Math.cos(a), d = Math.sin(a), drop = -0.16D;
				double[] way = GuardianShapes.unit(new double[]{c, drop, d}), side = GuardianShapes.unit(new double[]{-d * 0.35D, 1, c * 0.35D});
				LifeDraw.feather(t, new double[]{cx + c * 1.5D, cy + low + 0.5D, cz + d * 1.5D}, way, side, (LifeRules.CLAP_REACH - 1.5D) * (0.72D + 0.28D * u) * (0.35D + 0.65D * left), 0.46D * Math.sqrt(left), LifeDraw.PALE, tint, 1);
			}
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / life, left = 1 - k, r = LifeRules.CLAP_REACH * (0.55D + 0.45D * GuardianShapes.easeOut(k * 2)), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			int n = 22;
			for (int s = -1; s <= 1; s += 2) for (int row = 0; row < 3; row++){
				double high = 0.9D + row * 1.15D, run = GuardianShapes.easeOut(k * 2.6D);
				t.startDrawingQuads();
				double[] before = null;
				for (int i = 0; i <= n; i++){
					double q = i / (double)n, a = yaw + Math.PI / 2 + s * Math.PI * (1 - run * q), w = Math.sin(Math.PI * q) * 0.55D * left, rr = r - row * 0.35D;
					double c = Math.cos(a), d = Math.sin(a);
					double[] now = {cx + c * rr, cy + high + 0.5D * q, cz + d * rr, cx + c * (rr - w * 1.6D), cy + high + 0.5D * q + w, cz + d * (rr - w * 1.6D)};
					if (before != null){
						GuardianDraw.colour(t, tint, 0.55D, 0.95D * left);
						t.addVertex(before[0], before[1], before[2]);
						t.addVertex(now[0], now[1], now[2]);
						GuardianDraw.colour(t, tint, 0, 0.1D * left);
						t.addVertex(now[3], now[4], now[5]);
						t.addVertex(before[3], before[4], before[5]);
					}
					before = now;
				}
				t.draw();
			}
			GuardianDraw.ring(t, cx, cy + 0.07D, cz, r * 0.7D, r, tint, 0.3D, 0, 0.8D * left);
		}
	}

	// ---------------------------------------------------------------- rebirth

	/** The ground flowers around it and everything alive goes into its heart. */
	static final class Renew extends EarthScenes.Scene {
		private final int boss;
		private double closing = -1;

		Renew(int boss, double x, double y, double z){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			tint = LifeDraw.LEAF;
			life = LifeRules.RENEW_END / 20.0D + 0.5D;
		}

		@Override
		boolean warns(){
			return true;
		}

		void end(){
			if (closing < 0) closing = age();
		}

		private double shown(){
			return GuardianShapes.overshoot(age() / 0.8D) * (closing < 0 ? 1 : 1 - GuardianShapes.smooth((age() - closing) / 0.4D));
		}

		@Override
		void tick(World world){
			if (closing < 0 && age() > 0.5D && !doing(boss, BossActions.LONG_CASTING)) end();
			if (closing >= 0){
				if (age() > closing + 0.4D) life = 0;
				return;
			}
			for (int i = GuardianBits.many(6); i > 0; i--) GuardianBits.inward(x, y + LifeRules.HEART, z, 7, 0.55D, 0.06D, i % 3 == 0 ? LifeDraw.PALE : tint);
			for (int i = GuardianBits.many(2); i > 0; i--){
				double a = random() * Math.PI * 2, r = 5 * random();
				GuardianBits.mote(x + Math.cos(a) * r, y + 0.2D, z + Math.sin(a) * r, 0, 2.0D, 0, 1.6D, 0.06D, tint);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = shown();
			if (k <= 0.02D) return;
			t.startDrawingQuads();
			for (int i = 0; i < 15; i++){
				double a = i * 2.39996D, r = 2.2D + 0.33D * i, in = GuardianShapes.overshoot((age() - 0.05D * i) / 0.4D);
				if (age() < 0.05D * i) continue;
				flower(t, new double[]{x + Math.cos(a) * r - cam[0], y + 0.04D - cam[1], z + Math.sin(a) * r - cam[2]}, (0.38D + 0.25D * h(9, i, 1)) * in * k, GuardianShapes.smooth(age() - 0.05D * i), a, 6, LifeDraw.PALE, i % 3 == 0 ? LifeDraw.ROSE : i % 3 == 1 ? LifeDraw.GOLD : tint, 1);
			}
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = shown(), cx = x - cam[0], cy = y + 0.05D - cam[1], cz = z - cam[2];
			if (k <= 0.02D) return;
			LifeDraw.glow(t, new double[]{cx, cy, cz}, X, Z, 6.2D * k, -age() * 0.6D, tint, 0.9D);
			LifeDraw.glow(t, new double[]{cx, cy + 0.02D, cz}, X, Z, 3.0D * k, age() * 1.1D, LifeDraw.GOLD, 0.8D);
			GuardianDraw.wall(t, cx, cy, cz, 6.2D * k, 6.0D * k, 1.6D, tint, 0.1D, 0.35D, frame());
			// hearts that rise in a spiral and go in
			t.startDrawingQuads();
			for (int i = 0; i < 10; i++){
				double u = (age() * 0.5D + i / 10.0D) % 1.0D, a = i * 2.4D + u * 5, r = GuardianShapes.lerp(4.6D, 0.5D, GuardianShapes.easeIn(u));
				GuardianDraw.colour(t, tint, 0.45D, k * Math.sin(Math.PI * u));
				LifeDraw.heart(t, view, new double[]{cx + Math.cos(a) * r, cy + 0.4D + 2.1D * u, cz + Math.sin(a) * r}, 0.20D, 0.03D);
			}
			t.draw();
			double beat = age() * 2.5D % 1.0D;
			GuardianDraw.ring(t, cx, cy + LifeRules.HEART, cz, 1.0D, 1.0D + 1.6D * (1 - beat), tint, 0.5D, 0.6D * beat * k, 0);
		}
	}

	// ---------------------------------------------------------------- the red thread

	/** The thread of fate, from its heart to whoever it chose. What it drinks runs back along it. */
	static final class Tie extends EarthScenes.Scene {
		final int boss;
		private final int victim;
		private double ended = -1, drunk = -9;
		private double[] a, b;

		Tie(int boss, int victim, double x, double y, double z){
			this.boss = boss;
			this.victim = victim;
			this.x = x;
			this.y = y;
			this.z = z;
			tint = LifeDraw.ROSE;
			life = (LifeRules.TIE_TO - LifeRules.TIE_AT) / 20.0D + 1.2D;
		}

		@Override
		boolean warns(){
			return true;
		}

		/** It took a gulp: a knot runs from them to it. */
		void drink(){
			drunk = age();
			if (b != null) for (int i = GuardianBits.many(12); i > 0; i--) GuardianBits.streak(b[0], b[1], b[2], GuardianBits.jitter(5), 1 + GuardianBits.jitter(4), GuardianBits.jitter(5), 0.4D, 0.05D, tint);
		}

		void end(){
			if (ended >= 0) return;
			ended = age();
			life = Math.min(life, ended + 0.3D);
			if (a != null) for (int i = 0; i <= 6; i++) EarthEffects.add(new ArcaneScenes.Shards(GuardianShapes.lerp(a[0], b[0], i / 6.0D), GuardianShapes.lerp(a[1], b[1], i / 6.0D), GuardianShapes.lerp(a[2], b[2], i / 6.0D), 0.15D, 8, 4, 0.15D, 0.8D, tint));
		}

		@Override
		void tick(World world){
			if (age() > 0.6D && !doing(boss, BossActions.BEAM)) end();
			if (b != null && ended < 0) for (int i = GuardianBits.many(2); i > 0; i--) GuardianBits.inward(b[0], b[1], b[2], 1.2D, 0.35D, 0.05D, tint);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			EntityLifeGuardian from = boss(boss);
			Entity to = Minecraft.getMinecraft().theWorld.getEntityByID(victim);
			if (from == null || to == null || ended >= 0) return;
			a = heart(from);
			b = at(to, to.height * 0.6D);
			boolean own = to == Minecraft.getMinecraft().renderViewEntity && Minecraft.getMinecraft().gameSettings.thirdPersonView == 0;
			// to one's own eyes it comes from below, not through them
			if (own) b[1] -= 0.45D;
			double out = GuardianShapes.easeOut(age() / 0.25D);
			double[] p = rel(a, cam), q = rel(new double[]{GuardianShapes.lerp(a[0], b[0], out), GuardianShapes.lerp(a[1], b[1], out), GuardianShapes.lerp(a[2], b[2], out)}, cam);
			double now = GuardianDraw.now();
			t.startDrawingQuads();
			LifeDraw.thread(t, p, q, now, 0.12D, 0.12D, tint, 0, 0.38D, 1);
			LifeDraw.thread(t, p, q, now, 0.12D, 0.026D, tint, 0.45D, 1, 3);
			if (out >= 1) for (int i = 0; i < 6; i++){
				double k = 1 - (age() * 0.9D + i / 6.0D) % 1.0D;
				GuardianDraw.colour(t, tint, 0.65D, Math.sin(Math.PI * k));
				LifeDraw.heart(t, view, LifeDraw.on(p, q, k, now, 0.12D), 0.19D, 0.035D);
			}
			double gulp = (age() - drunk) / 0.32D;
			if (gulp >= 0 && gulp < 1) for (int i = 0; i < 8; i++){
				double k = 1 - gulp + i * 0.03D, l = k + 0.03D, w = 0.26D * (1 - i / 8.0D);
				if (l > 1) break;
				GuardianDraw.colour(t, tint, 0.7D, 0.95D - 0.1D * i);
				GuardianDraw.line(t, LifeDraw.on(p, q, k, now, 0.12D), LifeDraw.on(p, q, l, now, 0.12D), w, w * 0.8D);
			}
			t.draw();
			// how far one has to run
			double[] m = rel(at(from, 0.08D), cam);
			double r = LifeRules.TIE_REACH;
			GuardianDraw.ring(t, m[0], m[1], m[2], r - 0.16D, r, tint, 0.3D, 0.2D, 0.8D);
			double[] f = rel(at(to, 0.07D), cam);
			LifeDraw.glow(t, f, X, Z, 1.1D * out, age() * 2, tint, 0.9D);
		}

		@Override
		double dark(){
			return ended < 0 ? 0.35D : 0;
		}
	}

	// ---------------------------------------------------------------- its heart, open or fed

	/** While it is down: its heart beats in the open, petals fall from it, and a ring around it runs out with the time there is. */
	static final class Open extends EarthScenes.Scene {
		private final int boss;

		Open(int boss){
			this.boss = boss;
			tint = LifeDraw.LEAF;
			life = LifeRules.STAGGER_END / 20.0D + 0.2D;
		}

		private double left(EntityLifeGuardian b){
			return 1 - GuardianShapes.clamp((b.getTicksInCurrentAction() + ArcaneEffects.partial) / LifeRules.STAGGER_END);
		}

		@Override
		void tick(World world){
			EntityLifeGuardian b = boss(boss);
			if (b == null || !doing(boss, BossActions.STAGGERED)){
				life = 0;
				return;
			}
			x = b.posX;
			y = b.posY;
			z = b.posZ;
			if (random() < 0.35D) EarthEffects.add(new Petals(x, y + LifeRules.HEART, z, 0.8D, 2, 1.6D, 1.0D, 2.0D, LifeBody.tint(b), false));
			for (int i = GuardianBits.many(2); i > 0; i--) GuardianBits.mote(x + GuardianBits.jitter(1), y + LifeRules.HEART, z + GuardianBits.jitter(1), GuardianBits.jitter(1), 1.6D, GuardianBits.jitter(1), 1.0D, 0.06D, tint);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			EntityLifeGuardian b = boss(boss);
			if (b == null || !doing(boss, BossActions.STAGGERED)) return;
			double[] m = rel(heart(b), cam);
			double left = left(b), in = GuardianShapes.overshoot(age() / 0.3D), beat = Math.exp(-6 * (age() * 2.2D % 1.0D));
			m[1] -= 0.6D;
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.6D, 0.95D);
			LifeDraw.heart(t, view, m, (1.15D + 0.22D * beat) * in, 0.07D);
			GuardianDraw.colour(t, tint, 0, 0.7D * beat);
			LifeDraw.heart(t, view, m, 1.3D + 1.1D * (age() * 2.2D % 1.0D), 0.05D);
			int n = 60;
			for (int i = 0; i < n; i++){
				boolean on = i < n * left;
				double a = Math.PI / 2 - Math.PI * 2 * i / n, c = Math.PI / 2 - Math.PI * 2 * (i + 0.72D) / n, r = 2.25D * in;
				GuardianDraw.colour(t, tint, on ? 0.5D : 0, on ? 0.95D : 0.18D);
				GuardianDraw.line(t, spot(m, view, Math.cos(a) * r, Math.sin(a) * r), spot(m, view, Math.cos(c) * r, Math.sin(c) * r), 0.055D, 0.055D);
			}
			t.draw();
		}
	}

	private static double[] spot(double[] m, double[][] view, double a, double b){
		return new double[]{m[0] + view[0][0] * a + view[1][0] * b, m[1] + view[0][1] * a + view[1][1] * b, m[2] + view[0][2] * a + view[1][2] * b};
	}

	/** Called while it is drawn, down. */
	static void open(EntityLifeGuardian b){
		for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof Open && ((Open)s).boss == b.getEntityId() && s.life > 0) return;
		EarthEffects.add(new Open(b.getEntityId()));
	}

	/** Its own element went in: a heart closes on it. */
	static final class Fed extends EarthScenes.Scene {
		private final int boss;

		Fed(int boss, double x, double y, double z){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			tint = LifeDraw.LEAF;
			life = 0.5D;
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			EntityLifeGuardian b = boss(boss);
			double k = age() / life;
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.4D, Math.sin(Math.PI * GuardianShapes.clamp(k)));
			LifeDraw.heart(t, view, rel(b == null ? new double[]{x, y + LifeRules.HEART, z} : heart(b), cam), GuardianShapes.lerp(2.6D, 0.6D, GuardianShapes.easeIn(k)), 0.08D);
			t.draw();
		}
	}

	// ---------------------------------------------------------------- feathers

	/** The sky over it: a seal as wide as the arena with feathers hanging from it by their tips. */
	static final class Sky extends EarthScenes.Scene {
		private final int boss;

		Sky(int boss, double x, double y, double z, float[] tint){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			life = LifeRules.length(BossActions.JUDGEMENT, true) / 20.0D + 0.4D;
		}

		private double shown(){
			return GuardianShapes.smooth(age() / 1.2D) * (1 - GuardianShapes.smooth((age() - life + 0.8D) / 0.8D));
		}

		@Override
		void tick(World world){
			if (age() > 0.5D && age() < life - 0.8D && !doing(boss, BossActions.JUDGEMENT)) life = age() + 0.8D;
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = shown(), left = 1 - GuardianShapes.clamp((age() * 20 - LifeRules.FEATHER_FIRST) / (double)(LifeRules.FEATHER_EVERY * LifeRules.FEATHER_WAVES));
			if (k <= 0.02D) return;
			t.startDrawingQuads();
			int n = 54;
			for (int i = 0; i < n; i++){
				if (i % 9 / 9.0D >= left + 0.01D) continue;
				double ring = i % 3, r = 3.5D + ring * 3.8D, a = i * Math.PI * 2 / n + age() * (ring == 1 ? -0.10D : 0.13D), in = GuardianShapes.overshoot((age() - 0.3D - 0.012D * i) / 0.4D);
				if (age() < 0.3D + 0.012D * i) continue;
				double[] top = {x + Math.cos(a) * r - cam[0], y + 13.5D + 0.25D * Math.sin(age() * 2 + i) - cam[1], z + Math.sin(a) * r - cam[2]};
				LifeDraw.feather(t, top, new double[]{0, -1, 0}, new double[]{-Math.sin(a + age()), 0, Math.cos(a + age())}, 2.4D * in * k, 0.34D, LifeDraw.PALE, tint, k);
			}
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = shown();
			double[] m = {x - cam[0], y + 14 - cam[1], z - cam[2]};
			LifeDraw.glow(t, m, X, Z, 13.0D * k, age() * 0.16D, tint, k);
			LifeDraw.glow(t, new double[]{m[0], m[1] + 0.6D, m[2]}, X, Z, 7.0D * k, -age() * 0.3D, LifeDraw.LEAF, 0.8D * k);
		}

		@Override
		double dark(){
			return 0.7D * shown();
		}
	}

	/** One feather: its mark, its fall, and the moment it stands in the ground. */
	static final class Feather extends EarthScenes.Scene {
		private final double wait, turn = random() * 6, big, drop;
		private final boolean spear;
		private boolean landed;

		Feather(double x, double y, double z, double wait, boolean spear, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.wait = wait;
			this.tint = tint;
			this.spear = spear;
			big = spear ? 3.2D : 1;
			drop = spear ? 0.42D : 0.28D;
			life = wait + (spear ? 1.5D : 0.7D);
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			if (landed || age() < wait){
				if (spear && !landed) for (int i = GuardianBits.many(5); i > 0; i--) GuardianBits.inward(x, y + 0.6D, z, LifeRules.SPEAR_RADIUS + 1.5D, 0.45D, 0.06D, i % 2 == 0 ? LifeDraw.PALE : tint);
				return;
			}
			landed = true;
			if (spear){
				EarthEffects.add(new EarthScenes.Blow(x, y, z, 1.15D, tint));
				EarthEffects.add(new EarthScenes.Shout(x, y + 1, z, tint, 1.0D));
				EarthEffects.add(new Petals(x, y + 1, z, 1.2D, 46, 12, 7, 3.4D, tint, true));
				EarthEffects.add(new Petals(x, y + 1, z, 1.2D, 40, 9, 8, 3.8D, tint, false));
				EarthEffects.add(new ArcaneScenes.Shards(x, y + 1, z, 1.2D, 50, 11, 0.36D, 1.1D, tint));
				GuardianScreen.hit(x, y + 1, z, EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 28), tint);
				return;
			}
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.24D, tint));
			for (int i = GuardianBits.many(9); i > 0; i--) GuardianBits.streak(x, y + 0.4D, z, GuardianBits.jitter(7), 3 + 4 * random(), GuardianBits.jitter(7), 0.5D, 0.05D, i % 2 == 0 ? LifeDraw.PALE : tint);
			GuardianScreen.hit(x, y, z, 0.18D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 12), tint);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double since = age() - wait, high = since >= 0 ? 0 : 13.0D * GuardianShapes.easeOut(-since / drop), stay = spear ? 0.9D : 0.35D;
			if (since < -drop) return;
			double gone = GuardianShapes.smooth((since - stay) / 0.35D);
			double[] root = {x - cam[0], y + high + 3.2D * big - cam[1], z - cam[2]};
			t.startDrawingQuads();
			for (int i = 0; i < 2; i++){
				double a = turn + i * Math.PI / 2;
				if (spear){
					if (gone < 0.98D) LifeDraw.plume(t, root, new double[]{0, -1, 0}, new double[]{Math.cos(a), 0, Math.sin(a)}, 3.3D * big, 1.5D * (1 - gone), LifeDraw.PALE, tint);
				}else LifeDraw.feather(t, root, new double[]{0, -1, 0}, new double[]{Math.cos(a), 0, Math.sin(a)}, 3.3D * big, 0.42D * big * (1 - gone), LifeDraw.PALE, tint, 1);
			}
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / wait, r = spear ? LifeRules.SPEAR_RADIUS : LifeRules.FEATHER_RADIUS, cx = x - cam[0], cy = y + 0.05D - cam[1], cz = z - cam[2];
			if (k < 1){
				GuardianDraw.ring(t, cx, cy, cz, r * 0.93D, r, GuardianDraw.DANGER, 0.25D, 0.95D, 0.95D);
				GuardianDraw.ring(t, cx, cy, cz, 0, r * k, GuardianDraw.DANGER, 0, 0.12D, 0.4D);
				t.startDrawingQuads();
				GuardianDraw.colour(t, tint, 0.3D, 0.45D * k);
				GuardianDraw.line(t, new double[]{cx, cy, cz}, new double[]{cx, cy + 13, cz}, spear ? 0.25D * k : 0.03D, 0.01D);
				t.draw();
				if (spear) LifeDraw.glow(t, new double[]{cx, cy + 0.01D, cz}, X, Z, r * 0.92D * GuardianShapes.overshoot(age() / 0.35D), age() * 0.8D, tint, 0.9D);
			}else if (spear){
				double left = 1 - GuardianShapes.smooth((age() - wait) / 1.3D);
				LifeDraw.glow(t, new double[]{cx, cy + 0.01D, cz}, X, Z, r * (1 + 0.5D * GuardianShapes.easeOut((age() - wait) / 0.5D)), turn, tint, left);
				GuardianDraw.wall(t, cx, cy, cz, r, r + 0.8D, 2.4D, tint, 0.2D, 0.5D * left, frame());
			}
		}
	}

	// ---------------------------------------------------------------- the end

	/** Its heart slows, the seed falls, and out of it grows a tree of light that flowers and lets go of every petal. */
	static final class Death extends EarthScenes.Scene {
		/** Branches: from, to, half width at each end, when it starts and ends growing. */
		private final List<double[]> wood = new ArrayList<double[]>();
		/** Flowers: place, size, when it opens, turn. */
		private final List<double[]> flowers = new ArrayList<double[]>();
		private int beats;
		private boolean fallen, burst;

		Death(long seed, double x, double y, double z, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			life = LifeRules.DIE_END / 20.0D + 1.0D;
			grow(seed, 1, new double[]{x, y, z}, new double[]{0.05D, 1, 0.03D}, 3.4D, 0.5D, (LifeRules.DIE_FALL + 6) / 20.0D, 0);
			for (int i = 0; i < 7; i++){
				double a = Math.PI * 2 * i / 7;
				grow(seed, 900 + i, new double[]{x, y + 0.15D, z}, new double[]{Math.cos(a), 0.06D, Math.sin(a)}, 1.8D, 0.16D, (LifeRules.DIE_FALL + 4) / 20.0D, 3);
			}
		}

		private void grow(long seed, int n, double[] from, double[] way, double length, double half, double when, int depth){
			double[] at = from;
			double[] d = GuardianShapes.unit(way);
			int steps = 4;
			double each = 0.09D;
			for (int i = 0; i < steps; i++){
				double bend = depth == 0 ? 0.12D : 0.32D;
				d = GuardianShapes.unit(new double[]{d[0] + bend * (h(seed, n * 5 + i, 1) - 0.5D), d[1] + (depth == 0 || depth == 3 ? 0 : 0.10D), d[2] + bend * (h(seed, n * 5 + i, 2) - 0.5D)});
				double l = length / steps, w0 = half * (1 - 0.5D * i / steps), w1 = half * (1 - 0.5D * (i + 1) / steps);
				double[] to = {at[0] + d[0] * l, at[1] + d[1] * l, at[2] + d[2] * l};
				wood.add(new double[]{at[0], at[1], at[2], to[0], to[1], to[2], w0, w1, when + each * i, when + each * (i + 1)});
				at = to;
			}
			double next = when + each * steps;
			if (depth >= 2){
				if (depth == 2) flowers.add(new double[]{at[0], at[1], at[2], 1.0D + 0.7D * h(seed, n, 7), next + 0.7D * h(seed, n, 8), 6 * h(seed, n, 9)});
				return;
			}
			int count = depth == 0 ? 6 : 4;
			for (int i = 0; i < count; i++){
				double a = Math.PI * 2 * (i + 0.6D * h(seed, n * 3 + i, 3)) / count, tilt = depth == 0 ? 0.85D : 0.75D;
				double[][] v = ArcaneScenes.across(d);
				double c = Math.cos(a) * tilt, s = Math.sin(a) * tilt;
				grow(seed, n * 7 + i + 1, at, new double[]{d[0] + v[0][0] * c + v[1][0] * s, d[1] + v[0][1] * c + v[1][1] * s, d[2] + v[0][2] * c + v[1][2] * s}, depth == 0 ? 3.4D : 2.3D, half * 0.48D, next, depth + 1);
			}
		}

		@Override
		boolean warns(){
			return true;
		}

		private double gone(){
			return GuardianShapes.smooth((age() * 20 - LifeRules.DIE_BURST - 14) / 36.0D);
		}

		@Override
		void tick(World world){
			double tick = age() * 20;
			double[] at = {2, 14, 30};
			while (beats < 3 && tick >= at[beats]){
				EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.42D - 0.12D * beats, tint));
				beats++;
			}
			if (!fallen && tick >= LifeRules.DIE_FALL){
				fallen = true;
				EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.6D, LifeDraw.PALE));
				EarthEffects.add(new Petals(x, y + 1.5D, z, 1, 26, 6, 4, 3, tint, false));
				EarthEffects.add(new Petals(x, y + 1, z, 1, 22, 8, 5, 3.4D, LifeDraw.ROSE, false));
				GuardianScreen.hit(x, y + 1, z, 0.42D, tint);
			}
			if (!burst && tick >= LifeRules.DIE_BURST){
				burst = true;
				EarthEffects.add(new EarthScenes.Shout(x, y + 5, z, LifeDraw.PALE, 1.3D));
				EarthEffects.add(new EarthScenes.Blow(x, y, z, 1.2D, tint));
				for (double[] f : flowers) if (h(4, (int)(f[5] * 100), 1) < 0.5D) EarthEffects.add(new Petals(f[0], f[1], f[2], 0.6D, 5, 3.5D, 1.2D, 4.5D, h(4, (int)(f[5] * 100), 2) < 0.5D ? tint : LifeDraw.ROSE, false));
				EarthEffects.add(new Petals(x, y + 4, z, 2, 40, 9, 5, 5, tint, true));
				GuardianScreen.hit(x, y + 5, z, 1.0D, LifeDraw.PALE);
			}
			if (tick > LifeRules.DIE_FALL && tick < LifeRules.DIE_BURST) for (int i = GuardianBits.many(4); i > 0; i--){
				double a = random() * Math.PI * 2, r = 5 * random();
				GuardianBits.mote(x + Math.cos(a) * r, y + 0.2D, z + Math.sin(a) * r, 0, 2.4D, 0, 1.8D, 0.06D, i % 2 == 0 ? LifeDraw.LEAF : tint);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double age = age(), left = 1 - gone();
			if (left <= 0.02D) return;
			t.startDrawingQuads();
			for (int pass = 0; pass < 2; pass++) for (double[] w : wood){
				double k = GuardianShapes.clamp((age - w[8]) / (w[9] - w[8]));
				if (k <= 0) continue;
				double[] a = {w[0] - cam[0], w[1] - cam[1], w[2] - cam[2]}, b = {GuardianShapes.lerp(w[0], w[3], k) - cam[0], GuardianShapes.lerp(w[1], w[4], k) - cam[1], GuardianShapes.lerp(w[2], w[5], k) - cam[2]};
				double thick = GuardianShapes.clamp((age - w[8]) / 0.9D) * left, ink = pass == 0 ? 0.05D * left : 0;
				if (pass == 0) t.setColorRGBA_F(LifeDraw.INK[0], LifeDraw.INK[1], LifeDraw.INK[2], 1);
				else GuardianDraw.colour(t, BARK, 0.25D * h(3, (int)(w[8] * 100), 1), 1);
				GuardianDraw.line(t, a, b, w[6] * thick + ink, w[7] * thick + ink);
			}
			for (double[] f : flowers){
				double k = (age - f[4]) / 0.5D;
				if (k <= 0) continue;
				double open = GuardianShapes.lerp(0.25D * GuardianShapes.smooth(k), 1, GuardianShapes.smooth((age * 20 - LifeRules.DIE_BURST + 10) / 10.0D));
				flower(t, new double[]{f[0] - cam[0], f[1] - cam[1], f[2] - cam[2]}, f[3] * GuardianShapes.overshoot(k) * left, open, f[5], 6, LifeDraw.PALE, f[5] < 2 ? LifeDraw.ROSE : tint, 1);
			}
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double tick = age() * 20, in = GuardianShapes.smooth((tick - LifeRules.DIE_FALL) / 20.0D), left = 1 - gone();
			if (in <= 0 || left <= 0) return;
			double cx = x - cam[0], cy = y + 0.06D - cam[1], cz = z - cam[2];
			LifeDraw.glow(t, new double[]{cx, cy, cz}, X, Z, 8.0D * in, age() * 0.4D, LifeDraw.LEAF, 0.9D * left);
			GuardianDraw.wall(t, cx, cy, cz, 2.4D * in, 3.0D, 11, tint, 0.1D, 0.24D * left * in, frame() / 2);
			t.startDrawingQuads();
			for (double[] w : wood){
				if (age() < w[9]) continue;
				GuardianDraw.colour(t, tint, 0.1D, 0.22D * left);
				GuardianDraw.line(t, new double[]{w[0] - cam[0], w[1] - cam[1], w[2] - cam[2]}, new double[]{w[3] - cam[0], w[4] - cam[1], w[5] - cam[2]}, w[6] * 2.2D + 0.05D, w[7] * 2.2D + 0.05D);
			}
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			for (double[] f : flowers){
				double k = age() - f[4];
				if (k <= 0) continue;
				GuardianDraw.colour(t, tint, 0.4D, 0.5D * (1 - gone()) * GuardianShapes.clamp(k * 2));
				GuardianDraw.sprite(t, view, f[0] - cam[0], f[1] - cam[1], f[2] - cam[2], 0.9D + 0.15D * Math.sin(age() * 5 + f[5]), f[5]);
			}
		}

		@Override
		double dark(){
			double tick = age() * 20;
			return 0.75D * GuardianShapes.smooth(tick / 30.0D) * (1 - GuardianShapes.smooth((tick - LifeRules.DIE_BURST) / 20.0D));
		}
	}
}

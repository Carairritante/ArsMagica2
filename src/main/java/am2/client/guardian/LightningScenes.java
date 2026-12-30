package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.EntityLightningGuardian;
import am2.bosses.earth.EarthShow;
import am2.bosses.lightning.LightningRules;
import am2.client.bolt.BoltClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;

/** Each thing the Lightning Guardian does to the ground and the sky, as a picture that knows its own age. No texture is his own. */
final class LightningScenes {
	static final float[] SMOKE = {0.16F, 0.17F, 0.23F};
	private static final float[] CLOUD = {0.24F, 0.26F, 0.36F};

	private LightningScenes(){}

	private static double h(long seed, int a, int b){
		return GuardianShapes.hash(seed, a, b);
	}

	/** Twelve drawings a second. */
	private static long frame(){
		return (long)Math.floor(GuardianDraw.now() * 12.0D);
	}

	private static double[] cam(double[] p, double[] cam){
		return new double[]{p[0] - cam[0], p[1] - cam[1], p[2] - cam[2]};
	}

	/** Storm that turns over a place, made of lumps of dust. Every tick. */
	private static void storm(double x, double y, double z, double r, int count, float[] tint, double strength){
		for (int i = GuardianBits.many(count); i > 0; i--){
			double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, d = r * Math.sqrt(GuardianBits.RANDOM.nextDouble()), dark = 0.55D + 0.6D * GuardianBits.RANDOM.nextDouble();
			float[] c = {(float)(CLOUD[0] * dark), (float)(CLOUD[1] * dark), (float)(CLOUD[2] * dark)};
			GuardianBits.dust(x + Math.cos(a) * d, y + GuardianBits.jitter(0.7D) + 0.5D * d / r, z + Math.sin(a) * d, -Math.sin(a) * 4, 0, Math.cos(a) * 4, 1.5D, (0.9D + r * 0.12D) * strength, c);
		}
		if (GuardianBits.RANDOM.nextInt(4) == 0){
			double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, b = a + 1 + GuardianBits.RANDOM.nextDouble() * 2, d = r * 0.8D;
			BoltClient.discharge(new double[]{x + Math.cos(a) * d, y - 0.4D, z + Math.sin(a) * d}, new double[]{x + Math.cos(b) * d, y - 0.6D, z + Math.sin(b) * d}, 0.05D, 2, 0, tint == LightningBody.THUNDER ? 0xFFB92E : -1, 0);
		}
	}

	static final class Cloud extends EarthScenes.Scene {
		private final double r;

		Cloud(double x, double y, double z, double r, double life, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.r = r;
			this.life = life;
			this.tint = tint;
		}

		@Override
		void tick(World world){
			storm(x, y, z, r, 9, tint, 1.2D);
		}

		@Override
		double dark(){
			return 0.7D * Math.min(1, (life - age()) * 2);
		}
	}

	// ---------------------------------------------------------------- coming and going

	/** The storm gathers; one bolt for each drum, and one, much larger, for him. */
	static final class Rise extends EarthScenes.Scene {
		private final int boss;
		private int drums;
		private boolean body;

		Rise(int boss, double x, double y, double z){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			tint = LightningBody.STORM;
			life = LightningRules.RISE_END / 20.0D;
		}

		@Override
		void tick(World world){
			double t = age() * 20, near = EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 48);
			if (t < LightningRules.RISE_NAME) storm(x, y + 10, z, 4 + 7 * GuardianShapes.clamp(t / 40), 12, tint, 1.35D);
			while (drums < LightningRules.DRUMS && t >= LightningRules.RISE_FIRST + drums * LightningRules.RISE_EVERY){
				EntityLightningGuardian b = LightningEffects.boss(boss);
				double yaw = Math.toRadians(b == null ? 0 : b.bodyYaw), a = Math.toRadians(90 - 60 * drums), side = Math.cos(a) * 1.22D, up = 3.1D + Math.sin(a) * 1.22D;
				double[] at = {x + Math.cos(yaw) * side + Math.sin(yaw) * 0.55D, y + up, z + Math.sin(yaw) * side - Math.cos(yaw) * 0.55D};
				BoltClient.discharge(new double[]{x + GuardianBits.jitter(3), y + 11, z + GuardianBits.jitter(3)}, at, 0.12D, 4, 0, -1, 0.4D);
				BoltClient.burst(at, 1.8D, 8, 0, -1);
				BoltClient.scar(new double[]{x, y, z}, 1.5D + 0.6D * drums, 0.7D, 0, -1);
				GuardianScreen.hit(at[0], at[1], at[2], (0.2D + 0.05D * drums) * near, tint);
				drums++;
			}
			if (!body && t >= LightningRules.RISE_BODY){
				body = true;
				BoltClient.skyBolt(new double[]{x, y, z}, 3.0D, 0, -1, 1);
				for (int i = 0; i < 4; i++) BoltClient.discharge(new double[]{x + GuardianBits.jitter(5), y + 11, z + GuardianBits.jitter(5)}, new double[]{x, y + 1.5D, z}, 0.11D, 4, 0.03D * i, -1, 0);
				EarthEffects.add(new EarthScenes.Blow(x, y, z, 1.0D, tint));
				EarthEffects.add(new EarthScenes.Cracks(world, 7, x, y, z, 7, 9, tint, 5.0D));
				GuardianBits.burst(world, x, y, z, 0.8D, tint);
				GuardianScreen.hit(x, y + 2, z, 0.95D * near, LightningBody.PALE);
			}
			if (t > LightningRules.RISE_BODY - 20 && t < LightningRules.RISE_BODY) for (int i = GuardianBits.many(8); i > 0; i--) GuardianBits.inward(x, y + 2.6D, z, 7, 0.35D, 0.06D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double now = age() * 20, k = GuardianShapes.clamp(now / LightningRules.RISE_BODY), a = 1 - GuardianShapes.smooth((now - LightningRules.RISE_BODY) / 20.0D);
			if (a <= 0) return;
			for (int i = 0; i < 3; i++){
				double p = (age() * 1.2D + i / 3.0D) % 1.0D, r = 8 * (1 - p) * (0.5D + 0.5D * k) + 0.4D;
				GuardianDraw.ring(t, x - cam[0], y + 0.05D - cam[1], z - cam[2], r * 0.93D, r, tint, 0.3D, 0, 0.7D * k * a * Math.sin(Math.PI * p));
			}
		}

		@Override
		double dark(){
			double t = age() * 20;
			return 0.85D * GuardianShapes.clamp(t / 24) * GuardianShapes.clamp((LightningRules.RISE_END - t) / 16);
		}
	}

	/** The drums burst, one by one; and then the sky takes back what it lent, in one bolt that goes up. */
	static final class Death extends EarthScenes.Scene {
		private final int bolt;
		private int drums;
		private boolean burst;

		Death(double x, double y, double z, float[] tint, int bolt){
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			this.bolt = bolt;
			life = LightningRules.DIE_BURST / 20.0D + 3.5D;
		}

		@Override
		void tick(World world){
			double t = age() * 20, near = EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 48);
			if (t < LightningRules.DIE_BURST) storm(x, y + 11, z, 5 + 5 * t / LightningRules.DIE_BURST, 8, tint, 1.3D);
			while (drums < LightningRules.DRUMS && t >= LightningRules.DIE_FIRST + drums * LightningRules.DIE_EVERY){
				double a = Math.PI * 2 * h(9, drums, 0);
				double[] at = {x + Math.cos(a) * 1.3D, y + 2.2D + 2.2D * h(9, drums, 1), z + Math.sin(a) * 1.3D};
				BoltClient.burst(at, 3.2D, 12, 0, bolt);
				BoltClient.discharge(at, new double[]{x + Math.cos(a) * 5, y, z + Math.sin(a) * 5}, 0.10D, 4, 0, bolt, 0.4D);
				EarthEffects.add(new Flash(at, 3.4D, tint));
				for (int i = GuardianBits.many(26); i > 0; i--) GuardianBits.streak(at[0], at[1], at[2], GuardianBits.jitter(8), 3 + GuardianBits.jitter(6), GuardianBits.jitter(8), 0.8D, 0.06D, i % 2 == 0 ? GuardianDraw.GOLD : tint);
				for (int i = GuardianBits.many(6); i > 0; i--) GuardianBits.dust(at[0], at[1], at[2], GuardianBits.jitter(3), 1, GuardianBits.jitter(3), 1.2D, 0.7D, SMOKE);
				GuardianScreen.hit(at[0], at[1], at[2], 0.45D * near, tint);
				drums++;
			}
			if (t > 88 && t < LightningRules.DIE_BURST) for (int i = GuardianBits.many(12); i > 0; i--) GuardianBits.inward(x, y + 2.8D, z, 8, 0.35D, 0.08D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
			if (!burst && t >= LightningRules.DIE_BURST){
				burst = true;
				for (int i = 0; i < 5; i++) BoltClient.discharge(new double[]{x, y + 2.8D, z}, new double[]{x + GuardianBits.jitter(4), y + 34, z + GuardianBits.jitter(4)}, i == 0 ? 0.40D : 0.16D, 6, 0.04D * i, i == 0 ? -1 : bolt, 1);
				BoltClient.burst(new double[]{x, y + 2.8D, z}, 9, 22, 0, -1);
				BoltClient.scar(new double[]{x, y, z}, 9, 1.4D, 0, bolt);
				EarthEffects.add(new Flash(new double[]{x, y + 2.8D, z}, 11.0D, LightningBody.PALE));
				EarthEffects.add(new EarthScenes.Blow(x, y, z, 1.2D, tint));
				GuardianScreen.hit(x, y + 2.8D, z, 1.2D * near, LightningBody.PALE);
			}
			// what is left of the storm falls as light
			if (burst && t < LightningRules.DIE_BURST + 56) for (int i = GuardianBits.many(3); i > 0; i--) GuardianBits.streak(x + GuardianBits.jitter(8), y + 8, z + GuardianBits.jitter(8), 0, -6, 0, 0.9D, 0.04D, i == 1 ? LightningBody.PALE : tint);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = (age() * 20 - LightningRules.DIE_BURST) / 22.0D;
			if (k <= 0 || k >= 1) return;
			pillar(t, x - cam[0], y - cam[1], z - cam[2], 2.0D * (1 - GuardianShapes.easeOut(k)) + 0.05D, tint, 1 - k);
		}

		@Override
		double dark(){
			double t = age() * 20;
			return t < LightningRules.DIE_BURST ? 0.85D * GuardianShapes.clamp(t / 20) : 0;
		}
	}

	private static void pillar(Tessellator t, double x, double y, double z, double w, float[] tint, double alpha){
		double[] foot = {x, y, z}, top = {x, y + 60, z};
		t.startDrawingQuads();
		GuardianDraw.colour(t, tint, 0.1D, 0.35D * alpha);
		GuardianDraw.line(t, foot, top, w * 1.9D, w * 1.9D);
		GuardianDraw.colour(t, tint, 0.4D, 0.7D * alpha);
		GuardianDraw.line(t, foot, top, w, w);
		GuardianDraw.colour(t, tint, 1, alpha);
		GuardianDraw.line(t, foot, top, w * 0.45D, w * 0.45D);
		t.draw();
	}

	// ---------------------------------------------------------------- lances

	/** Where a bolt is going to land: the ground sparks inside a ring that closes. */
	static final class Mark extends EarthScenes.Scene {
		/** Whose hand throws it, or -1 when it falls from the sky. */
		private final int boss, bolt;

		Mark(int boss, double x, double y, double z, double life, float[] tint, int bolt){
			this.boss = boss;
			this.bolt = bolt;
			this.x = x;
			this.y = y;
			this.z = z;
			this.life = life;
			this.tint = tint;
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			for (int i = GuardianBits.many(3); i > 0; i--) GuardianBits.streak(x + GuardianBits.jitter(1.2D), y + 0.1D, z + GuardianBits.jitter(1.2D), 0, 3 + GuardianBits.RANDOM.nextDouble() * 4, 0, 0.3D, 0.035D, tint);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = GuardianShapes.clamp(age() / life), r = LightningRules.STRIKE_RADIUS, cx = x - cam[0], cy = y + 0.05D - cam[1], cz = z - cam[2], close = r * (1 + 1.3D * (1 - GuardianShapes.easeOut(k)));
			GuardianDraw.ring(t, cx, cy, cz, 0, r, GuardianDraw.DANGER, 0, 0.10D + 0.25D * k, 0.35D);
			GuardianDraw.ring(t, cx, cy + 0.01D, cz, r * 0.93D, r, GuardianDraw.DANGER, 0.35D, 0.9D, 0.9D);
			GuardianDraw.ring(t, cx, cy + 0.02D, cz, close * 0.95D, close, tint, 0.6D, 0.9D, 0.9D);
			// the leader: thin, uncertain, and there before the bolt
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.7D, 0.25D + 0.6D * k * h(frame(), 1, 1));
			GuardianDraw.line(t, new double[]{cx, cy, cz}, new double[]{cx, cy + 3.5D, cz}, 0.03D + 0.05D * k, 0);
			t.draw();
			double fly = 1 - (life - age()) * 20 / LightningRules.STRIKE_FLIGHT;
			if (fly <= 0) return;
			fly = Math.min(1, fly);
			EntityLightningGuardian b = boss < 0 ? null : LightningEffects.boss(boss);
			if (b != null){
				// the lance is seen on its way
				double[] from = cam(LightningBody.right(b), cam), to = {cx, cy + 0.6D, cz}, way = GuardianShapes.unit(new double[]{to[0] - from[0], to[1] - from[1], to[2] - from[2]}), tip = new double[3];
				for (int i = 0; i < 3; i++) tip[i] = GuardianShapes.lerp(from[i], to[i], 0.12D + 0.88D * fly);
				lance(t, tip, way, 3.8D, 0.15D, tint, 1);
				t.startDrawingQuads();
				GuardianDraw.colour(t, tint, 0.3D, 0.5D);
				GuardianDraw.line(t, tip, from, 0.10D, 0);
				t.draw();
			}else if (boss < 0){
				// a leader comes down to meet it
				double high = 22 * (1 - fly);
				BoltClient.arc(new double[]{x + 2.2D, y + 24, z - 1.4D}, new double[]{x + 0.1D * high, y + high, z - 0.06D * high}, 0.035D, 0.8D, (long)(born * 100), 0.5D, bolt);
			}
		}
	}

	/** A lance of lightning: a long point, two barbs, a tail that thins out. way is a unit vector, from the tail to the tip; all of it relative to the camera. */
	static void lance(Tessellator t, double[] tip, double[] way, double length, double half, float[] tint, double alpha){
		double[] neck = back(tip, way, length * 0.24D), waist = back(tip, way, length * 0.32D), tail = back(tip, way, length), barb = back(tip, way, length * 0.42D);
		double[] side = GuardianShapes.unit(new double[]{-way[2], 0.001D, way[0]});
		t.startDrawingQuads();
		for (int i = 0; i < 3; i++){
			double w = half * (i == 0 ? 2.6D : i == 1 ? 1.15D : 0.5D);
			GuardianDraw.colour(t, tint, i * 0.45D, (i == 0 ? 0.30D : 0.95D) * alpha);
			GuardianDraw.line(t, neck, tip, w, 0);
			GuardianDraw.line(t, neck, waist, w, w * 0.35D);
			GuardianDraw.line(t, waist, tail, w * 0.45D, 0);
			for (int s = -1; s <= 1; s += 2) GuardianDraw.line(t, waist, new double[]{barb[0] + side[0] * half * 3.4D * s, barb[1] + half * 1.2D * s, barb[2] + side[2] * half * 3.4D * s}, w * 0.55D, 0);
		}
		t.draw();
	}

	private static double[] back(double[] tip, double[] way, double by){
		return new double[]{tip[0] - way[0] * by, tip[1] - way[1] * by, tip[2] - way[2] * by};
	}

	/** One star that opens and is gone. */
	static final class Flash extends EarthScenes.Scene {
		private final double size;

		Flash(double[] at, double size, float[] tint){
			x = at[0];
			y = at[1];
			z = at[2];
			this.size = size;
			this.tint = tint;
			life = 0.30D;
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = GuardianShapes.clamp(age() / life), r = size * 0.62D * GuardianShapes.easeOut(k), w = size * 0.10D * (1 - k), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			// a ring that faces whoever looks
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.6D, 1 - k);
			double[] last = null;
			for (int i = 0; i <= 18; i++){
				double a = Math.PI * 2 * i / 18, c = Math.cos(a) * r, s = Math.sin(a) * r;
				double[] p = {cx + view[0][0] * c + view[1][0] * s, cy + view[0][1] * c + view[1][1] * s, cz + view[0][2] * c + view[1][2] * s};
				if (last != null) GuardianDraw.line(t, last, p, w, w);
				last = p;
			}
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double k = GuardianShapes.clamp(age() / life);
			GuardianDraw.colour(t, tint, 0.8D, 1 - k * k);
			GuardianDraw.sprite(t, view, x - cam[0], y - cam[1], z - cam[2], size * (0.45D + 0.55D * GuardianShapes.easeOut(k)), 0.5D * k);
		}
	}

	// ---------------------------------------------------------------- what he gathers before each move

	/** The storm in his hands while a move is on its way: what it looks like says which one it is going to be. */
	static final class Windup extends EarthScenes.Scene {
		private final int boss, target, lances, bolt;
		private final BossActions action;
		private boolean seen, began;

		Windup(int boss, BossActions action, int target, int lances, double x, double y, double z, float[] tint, int bolt){
			this.boss = boss;
			this.action = action;
			this.target = target;
			this.lances = lances;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			this.bolt = bolt;
			life = Math.max(1, LightningRules.length(action, true, lances)) / 20.0D;
		}

		/** Ticks into the move, or -1 when he is doing something else. */
		private double at(){
			EntityLightningGuardian b = LightningEffects.boss(boss);
			if (b == null || b.getHealth() <= 0 || b.getCurrentAction() != action) return -1;
			return b.getTicksInCurrentAction() + ArcaneEffects.partial;
		}

		@Override
		boolean warns(){
			return action == BossActions.LONG_CASTING;
		}

		@Override
		void tick(World world){
			double t = at();
			if (t < 0){
				// the move may be told a moment before he is seen to begin it
				if (began || age() > 0.4D) life = -1;
				return;
			}
			began = true;
			EntityLightningGuardian b = LightningEffects.boss(boss);
			if (action == BossActions.LONG_CASTING){
				Entity e = world.getEntityByID(target);
				seen = e != null && e.getDistanceToEntity(b) < LightningRules.ROD_REACH && b.canEntityBeSeen(e);
				if (seen && t < LightningRules.ROD_GRAB) for (int i = GuardianBits.many(3); i > 0; i--){
					double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2;
					GuardianBits.mote(e.posX + Math.cos(a) * 1.1D, e.boundingBox.minY + 0.1D, e.posZ + Math.sin(a) * 1.1D, 0, 4, 0, 0.5D, 0.05D, i == 1 ? GuardianDraw.WHITE : tint);
				}
			}
			double[] middle = middle(b);
			if (action == BossActions.SMASH && t < LightningRules.RING_GO - 2) for (int i = GuardianBits.many(6); i > 0; i--) GuardianBits.inward(middle[0], middle[1], middle[2], 4.5D, 0.3D, 0.06D, i % 2 == 0 ? ODD : tint);
			if (action == BossActions.CASTING && t < LightningRules.RUNE_CAST - 2) for (int i = GuardianBits.many(5); i > 0; i--) GuardianBits.inward(middle[0], middle[1], middle[2], 3.2D, 0.25D, 0.05D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
		}

		/** Over his head, between his hands. */
		private double[] middle(EntityLightningGuardian b){
			double[] l = LightningBody.left(b), r = LightningBody.right(b);
			return new double[]{(l[0] + r[0]) / 2, (l[1] + r[1]) / 2 + 0.5D, (l[2] + r[2]) / 2};
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double now = at();
			EntityLightningGuardian b = LightningEffects.boss(boss);
			if (now < 0) return;
			if (action == BossActions.STRIKE){
				Entity e = Minecraft.getMinecraft().theWorld.getEntityByID(target);
				double grown = held(now);
				if (grown <= 0 || e == null) return;
				double[] hand = cam(LightningBody.right(b), cam), to = {e.posX - cam[0], e.boundingBox.minY + 0.8D - cam[1], e.posZ - cam[2]}, way = GuardianShapes.unit(new double[]{to[0] - hand[0], to[1] - hand[1], to[2] - hand[2]});
				double length = 3.8D * GuardianShapes.overshoot(grown);
				lance(t, back(hand, way, -length * 0.5D), way, length, 0.15D * (0.9D + 0.2D * h(frame(), 4, 1)), tint, 1);
				double[] at = LightningBody.right(b);
				for (int i = 0; i < 2; i++) BoltClient.arc(at, new double[]{at[0] + way[0] * length * (i == 0 ? 0.45D : -0.45D) + GuardianBits.jitter(0.2D), at[1] + way[1] * length * (i == 0 ? 0.45D : -0.45D) + GuardianBits.jitter(0.2D), at[2] + way[2] * length * (i == 0 ? 0.45D : -0.45D) + GuardianBits.jitter(0.2D)}, 0.035D, 0.9D, boss * 7L + i, 16, bolt);
			}else if (action == BossActions.LONG_CASTING){
				Entity e = Minecraft.getMinecraft().theWorld.getEntityByID(target);
				if (now >= LightningRules.ROD_GRAB || !seen || e == null) return;
				double p = ArcaneEffects.partial, k = now / LightningRules.ROD_GRAB, ex = e.lastTickPosX + (e.posX - e.lastTickPosX) * p, ez = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * p, ey = e.boundingBox.minY;
				double[] hand = LightningBody.right(b);
				// the thread he is about to pull; it is not there when a wall is in between
				for (int i = 0; i < 2; i++) BoltClient.arc(hand, new double[]{ex, ey + 0.9D, ez}, 0.012D + 0.03D * k, 0.35D + 0.5D * k, boss * 5L + i, 8 + 12 * k, bolt);
				double cx = ex - cam[0], cy = ey + 0.06D - cam[1], cz = ez - cam[2], r = 1.1D + 2.4D * (1 - GuardianShapes.easeOut(k));
				GuardianDraw.ring(t, cx, cy, cz, 0, 1.1D, GuardianDraw.DANGER, 0, 0.05D + 0.25D * k, 0.3D);
				GuardianDraw.ring(t, cx, cy + 0.01D, cz, 1.02D, 1.1D, GuardianDraw.DANGER, 0.3D, 0.9D, 0.9D);
				// four hooks that close and turn
				t.startDrawingQuads();
				GuardianDraw.colour(t, tint, 0.6D, 0.95D);
				for (int i = 0; i < 4; i++){
					double a = i * Math.PI / 2 + k * 3, c = Math.cos(a), s = Math.sin(a);
					for (int j = -1; j <= 1; j += 2){
						double q = a + 0.34D * j;
						flat(t, new double[]{cx + c * r, cy + 0.02D, cz + s * r}, new double[]{cx + Math.cos(q) * r * 1.12D, cy + 0.02D, cz + Math.sin(q) * r * 1.12D}, 0.07D, 0.02D);
					}
				}
				t.draw();
			}else if (action == BossActions.SMASH && now < LightningRules.RING_GO){
				double k = now / LightningRules.RING_GO;
				double[] l = LightningBody.left(b), r = LightningBody.right(b), m = middle(b);
				for (int i = 0; i < 4; i++) BoltClient.arc(i % 2 == 0 ? l : r, new double[]{m[0] + GuardianBits.jitter(0.5D * k), m[1] + GuardianBits.jitter(0.5D * k), m[2] + GuardianBits.jitter(0.5D * k)}, 0.03D + 0.03D * k, 0.85D, boss * 11L + i, 15, bolt);
				double gx = b.posX - cam[0], gy = y + 0.06D - cam[1], gz = b.posZ - cam[2];
				for (int i = 0; i < 3; i++){
					double q = (k * 1.6D + i / 3.0D) % 1.0D, w = 6 * (1 - q) + LightningRules.RING_START;
					GuardianDraw.ring(t, gx, gy, gz, w * 0.94D, w, ODD, 0.2D, 0, 0.8D * Math.sin(Math.PI * q) * k);
				}
			}else if (action == BossActions.CASTING && now < LightningRules.RUNE_CAST){
				double k = now / LightningRules.RUNE_CAST;
				double[] l = LightningBody.left(b), r = LightningBody.right(b), m = middle(b);
				BoltClient.arc(l, m, 0.04D, 0.9D, boss * 11L, 15, bolt);
				BoltClient.arc(r, m, 0.04D, 0.9D, boss * 11L + 1, 15, bolt);
				comma(t, m[0] - cam[0], m[1] + 0.2D - cam[1], m[2] - cam[2], 1.5D * GuardianShapes.overshoot(k), age() * 7, tint, 0.95D);
			}
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double now = at();
			EntityLightningGuardian b = LightningEffects.boss(boss);
			if (now < 0) return;
			if (action == BossActions.SMASH && now < LightningRules.RING_GO){
				double k = GuardianShapes.easeOut(now / LightningRules.RING_GO);
				double[] m = cam(middle(b), cam);
				GuardianDraw.colour(t, ODD, 0.15D, 0.9D);
				GuardianDraw.sprite(t, view, m[0], m[1], m[2], 2.6D * k + 0.3D * h(frame(), 2, 5), age() * 3);
				GuardianDraw.colour(t, tint, 0.8D, 0.95D);
				GuardianDraw.sprite(t, view, m[0], m[1], m[2], 1.2D * k, -age() * 4);
			}else if (action == BossActions.STRIKE && held(now) > 0){
				double[] at = cam(LightningBody.right(b), cam);
				GuardianDraw.colour(t, tint, 0.6D, 0.7D);
				GuardianDraw.sprite(t, view, at[0], at[1], at[2], 0.9D * held(now) + 0.2D * h(frame(), 2, 9), 0.4D * frame());
			}else if (action == BossActions.LONG_CASTING && now < LightningRules.ROD_GRAB){
				double[] at = cam(LightningBody.right(b), cam);
				GuardianDraw.colour(t, tint, 0.6D, 0.8D);
				GuardianDraw.sprite(t, view, at[0], at[1], at[2], 0.5D + 1.0D * now / LightningRules.ROD_GRAB, 0.4D * frame());
			}
		}

		/** How much of the next lance is in his hand: 0 while one is flying, or when there is none left. */
		private double held(double now){
			int first = LightningRules.STRIKE_FIRST + LightningRules.STRIKE_WARN - LightningRules.STRIKE_FLIGHT, i = now < first ? 0 : (int)((now - first) / LightningRules.STRIKE_EVERY) + 1;
			if (i >= lances) return 0;
			double since = i == 0 ? now - 2 : now - first - (i - 1) * LightningRules.STRIKE_EVERY - 1.5D;
			return GuardianShapes.clamp(since / (i == 0 ? 9.0D : 4.0D));
		}
	}

	/** The violet of what goes for the mind. */
	private static final float[] ODD = {0.86F, 0.36F, 1.0F};

	/** Three commas in a circle, as on his drums, lying flat. */
	private static void comma(Tessellator t, double cx, double cy, double cz, double r, double turn, float[] tint, double alpha){
		GuardianDraw.ring(t, cx, cy, cz, r * 0.92D, r, tint, 0.5D, alpha, alpha);
		t.startDrawingQuads();
		GuardianDraw.colour(t, tint, 0.55D, alpha);
		for (int i = 0; i < 3; i++){
			double[] last = null;
			for (int j = 0; j <= 6; j++){
				double b = turn + i * Math.PI * 2 / 3 + j * 0.24D, q = r * (0.22D + 0.055D * j);
				double[] p = {cx + Math.cos(b) * q, cy + 0.02D, cz + Math.sin(b) * q};
				if (last != null) flat(t, last, p, 0.10D * r * (1 - j / 7.0D), 0.10D * r * (1 - (j + 1) / 7.0D));
				last = p;
			}
		}
		t.draw();
	}

	// ---------------------------------------------------------------- short-circuited

	/** While the storm is out of him: smoke, a current that finds the ground, and at the end the sky that draws breath to light him again. */
	static final class Broken extends EarthScenes.Scene {
		private static final int BACK = 60;
		private final int boss, bolt;

		Broken(int boss, double x, double y, double z, float[] tint, int bolt){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			this.bolt = bolt;
			life = LightningRules.STAGGER_END / 20.0D;
		}

		private boolean over(){
			EntityLightningGuardian b = LightningEffects.boss(boss);
			return b == null || b.getHealth() <= 0 || age() > 0.4D && b.getCurrentAction() != BossActions.STAGGERED;
		}

		@Override
		void tick(World world){
			if (over()){
				life = -1;
				return;
			}
			double t = age() * 20;
			EntityLightningGuardian b = LightningEffects.boss(boss);
			double[] from = LightningBody.drum(b, GuardianBits.RANDOM.nextInt(LightningRules.DRUMS));
			if (from == null) from = new double[]{b.posX, b.posY + 2.4D, b.posZ};
			if (t < BACK + 8 && (int)t % 3 == 0) for (int i = GuardianBits.many(2); i > 0; i--) GuardianBits.dust(from[0], from[1], from[2], GuardianBits.jitter(0.5D), 2.2D, GuardianBits.jitter(0.5D), 1.5D, 0.42D, SMOKE);
			if (t > 6 && t < BACK && GuardianBits.RANDOM.nextInt(3) == 0){
				double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, d = 1.4D + 1.6D * GuardianBits.RANDOM.nextDouble();
				double[] foot = {x + Math.cos(a) * d, y + 0.05D, z + Math.sin(a) * d};
				BoltClient.discharge(from, foot, 0.035D, 2, 0, bolt, 0);
				for (int i = GuardianBits.many(6); i > 0; i--) GuardianBits.streak(foot[0], foot[1] + 0.1D, foot[2], GuardianBits.jitter(3), 3 + GuardianBits.jitter(2), GuardianBits.jitter(3), 0.45D, 0.04D, i % 2 == 0 ? GuardianDraw.GOLD : tint);
			}
			if (t >= BACK) for (int i = GuardianBits.many(7); i > 0; i--) GuardianBits.inward(x, y + 3, z, 6, 0.3D, 0.07D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = (age() * 20 - BACK) / (LightningRules.STAGGER_END - BACK);
			if (over()) return;
			if (k <= 0){
				// what he has left jumps between the dead drums
				EntityLightningGuardian b = LightningEffects.boss(boss);
				long f = frame() / 2;
				for (int i = 0; i < LightningRules.DRUMS; i++){
					double[] p = LightningBody.drum(b, i), q = LightningBody.drum(b, (i + 1) % LightningRules.DRUMS);
					if (p != null && q != null && h(f, i, 6) < 0.4D) BoltClient.arc(p, q, 0.04D, 0.95D, f * 7 + i, 16, bolt);
				}
				return;
			}
			double cx = x - cam[0], cy = y + 0.05D - cam[1], cz = z - cam[2], r = 5 * (1 - GuardianShapes.easeIn(k)) + 0.8D;
			GuardianDraw.ring(t, cx, cy, cz, r * 0.93D, r, tint, 0.4D, 0.2D, 0.9D * k);
			BoltClient.arc(new double[]{x + 1.5D, y + 24, z - 1}, new double[]{x, y + 24 - 19 * k, z}, 0.02D + 0.03D * k, 0.8D * k, boss * 3L, 14, bolt);
		}
	}

	/** The straight core of a lance, for a moment, under the crooked one: that is what makes it look thrown. */
	static final class Lance extends EarthScenes.Scene {
		private final double[] from, to;

		Lance(double[] from, double[] to, float[] tint){
			this.from = from;
			this.to = to;
			this.tint = tint;
			x = (from[0] + to[0]) / 2;
			y = (from[1] + to[1]) / 2;
			z = (from[2] + to[2]) / 2;
			life = 0.26D;
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / life, w = 0.30D * (1 - GuardianShapes.easeOut(k)) + 0.02D;
			double[] a = cam(from, cam), b = cam(to, cam);
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.1D, 0.5D * (1 - k));
			GuardianDraw.line(t, a, b, w * 0.5D, w * 2.2D);
			GuardianDraw.colour(t, tint, 0.8D, 0.95D * (1 - k));
			GuardianDraw.line(t, a, b, w * 0.2D, w);
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double k = age() / life;
			GuardianDraw.colour(t, tint, 0.8D, 1 - k);
			GuardianDraw.sprite(t, view, to[0] - cam[0], to[1] + 0.4D - cam[1], to[2] - cam[2], 2.6D * (0.6D + 0.4D * k), 0.5D);
			GuardianDraw.sprite(t, view, from[0] - cam[0], from[1] - cam[1], from[2] - cam[2], 1.5D * (1 - k), 0.9D);
		}
	}

	// ---------------------------------------------------------------- static

	/** The circle of eight blocks, filling up as he charges, under the cloud of the old one. */
	static final class Static extends EarthScenes.Scene {
		final int boss;

		Static(int boss, double x, double y, double z, float[] tint){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			life = LightningRules.STATIC_END / 20.0D;
		}

		void stop(){
			life = Math.min(life, age() + 0.15D);
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			double t = age() * 20, r = LightningRules.STATIC_RADIUS;
			if (t > LightningRules.STATIC_CLOUD) storm(x, y + 7.6D, z, r, 11, tint, GuardianShapes.clamp((t - LightningRules.STATIC_CLOUD) / 30) * 1.2D);
			for (int i = GuardianBits.many((int)(3 + 8 * t / 75)); i > 0; i--){
				double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, d = r * Math.sqrt(GuardianBits.RANDOM.nextDouble());
				GuardianBits.mote(x + Math.cos(a) * d, y + 0.2D, z + Math.sin(a) * d, 0, 2.5D + 3 * t / 75, 0, 0.9D, 0.045D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			}
			if (t < 100) for (int i = GuardianBits.many(5); i > 0; i--) GuardianBits.inward(x, y + 2.8D, z, 7, 0.4D, 0.05D, tint);
			if ((int)t % 5 == 0){
				double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, d = r * (0.4D + 0.6D * GuardianBits.RANDOM.nextDouble());
				BoltClient.discharge(new double[]{x, y + 2.8D, z}, new double[]{x + Math.cos(a) * d, y + 0.05D, z + Math.sin(a) * d}, 0.03D + 0.03D * t / 100, 2, 0, tint == LightningBody.THUNDER ? 0xFFB92E : -1, 0);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double now = age() * 20, r = LightningRules.STATIC_RADIUS, cx = x - cam[0], cy = y + 0.05D - cam[1], cz = z - cam[2], in = GuardianShapes.easeOut(now / 8), last = 0;
			int next = LightningRules.STATIC[LightningRules.STATIC.length - 1];
			for (int i = LightningRules.STATIC.length - 1; i >= 0; i--) if (now < LightningRules.STATIC[i]){
				next = LightningRules.STATIC[i];
				last = i == 0 ? 0 : LightningRules.STATIC[i - 1];
			}
			double k = GuardianShapes.clamp((now - last) / Math.max(1, next - last));
			// red fills it from the middle: when it gets to the edge, it goes
			GuardianDraw.ring(t, cx, cy, cz, 0, r * k * in, GuardianDraw.DANGER, 0, 0.10D, 0.34D);
			GuardianDraw.ring(t, cx, cy + 0.01D, cz, r * in * 0.975D, r * in, GuardianDraw.DANGER, 0.35D, 0.95D, 0.95D);
			GuardianDraw.wall(t, cx, cy, cz, r * in, r * in * 1.01D, 0.7D + 1.6D * k, tint, 0.3D, 0.5D, frame());
		}

		@Override
		double dark(){
			return 0.55D * GuardianShapes.clamp(age() * 0.8D) * GuardianShapes.clamp((life - age()) * 3);
		}
	}

	// ---------------------------------------------------------------- the lightning rod

	/** Whoever he took hangs from his hand by arcs; the one who is taken is held here too, so that it does not shake. */
	static final class Lift extends EarthScenes.Scene {
		final int boss;
		private final int held, bolt;
		private final double foot;

		Lift(int boss, int held, double x, double y, double z, float[] tint, int bolt){
			this.boss = boss;
			this.held = held;
			this.x = x;
			this.y = foot = y;
			this.z = z;
			this.tint = tint;
			this.bolt = bolt;
			life = (LightningRules.ROD_THROW - LightningRules.ROD_GRAB + 4) / 20.0D;
		}

		void stop(){
			life = -1;
		}

		@Override
		void tick(World world){
			double t = age() * 20 + LightningRules.ROD_GRAB;
			storm(x, foot + 11, z, 6, 9, tint, 1.2D * GuardianShapes.clamp((t - LightningRules.ROD_GRAB) / 30));
			Entity e = world.getEntityByID(held);
			if (e == null) return;
			if (e == Minecraft.getMinecraft().thePlayer){
				e.motionX = e.motionY = e.motionZ = 0;
				e.fallDistance = 0;
			}
			if (t < LightningRules.ROD_BURN) return;
			if ((int)t % 3 == 0) BoltClient.discharge(new double[]{x + GuardianBits.jitter(3), foot + 11, z + GuardianBits.jitter(3)}, new double[]{e.posX, e.boundingBox.minY + 1, e.posZ}, 0.05D, 2, 0, bolt, 0);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double now = age() * 20 + LightningRules.ROD_GRAB;
			Entity e = Minecraft.getMinecraft().theWorld.getEntityByID(held);
			EntityLightningGuardian b = LightningEffects.boss(boss);
			if (!(e instanceof EntityLivingBase) || b == null) return;
			double p = ArcaneEffects.partial, ex = e.lastTickPosX + (e.posX - e.lastTickPosX) * p, ez = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * p, ey = e.lastTickPosY + (e.posY - e.lastTickPosY) * p - e.yOffset;
			double[] hand = b.hand(), mid = {ex, ey + 0.9D, ez};
			boolean burns = now > LightningRules.ROD_BURN;
			hand[1] += 1.2D;
			for (int i = 0; i < (burns ? 4 : 2); i++) BoltClient.arc(hand, mid, burns ? 0.07D : 0.035D, 0.9D, boss * 5L + i, burns ? 20 : 11, bolt);
			// a cage: bars of current between two rings, tighter once it burns
			for (int i = 0; i < 5; i++){
				double a = i * Math.PI * 2 / 5 + age() * 2.4D, c = Math.cos(a), s = Math.sin(a), r = burns ? 0.85D : 1.0D;
				BoltClient.arc(new double[]{ex + c * r, ey - 0.1D, ez + s * r}, new double[]{ex + c * r, ey + 2.1D, ez + s * r}, burns ? 0.035D : 0.02D, 0.8D, boss * 17L + i, burns ? 18 : 9, bolt);
			}
			for (int i = 0; i < 2; i++){
				double r = 1.05D + 0.08D * Math.sin(age() * 9 + i), h = -0.1D + 2.2D * i;
				GuardianDraw.ring(t, ex - cam[0], ey + h - cam[1], ez - cam[2], r * 0.82D, r, tint, 0.5D, 0.1D, 0.95D);
			}
			GuardianDraw.ring(t, x - cam[0], foot + 0.05D - cam[1], z - cam[2], 0.6D, 1.9D, tint, 0.2D, 0.5D, 0);
		}

		@Override
		double dark(){
			return 0.6D * GuardianShapes.clamp(age());
		}
	}

	/** Whoever was thrown down leaves a stroke of light behind. */
	static final class Thrown extends EarthScenes.Scene {
		private final int who, bolt;
		private final double top;

		Thrown(int who, double x, double y, double z, float[] tint, int bolt){
			this.who = who;
			this.x = x;
			this.y = top = y;
			this.z = z;
			this.tint = tint;
			this.bolt = bolt;
			life = 0.55D;
		}

		@Override
		void tick(World world){
			Entity e = world.getEntityByID(who);
			if (e != null) for (int i = GuardianBits.many(5); i > 0; i--) GuardianBits.streak(e.posX + GuardianBits.jitter(0.5D), e.boundingBox.minY + 1.2D, e.posZ + GuardianBits.jitter(0.5D), GuardianBits.jitter(2), 7, GuardianBits.jitter(2), 0.4D, 0.05D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			Entity e = Minecraft.getMinecraft().theWorld.getEntityByID(who);
			if (e == null) return;
			double left = 1 - age() / life, low = Math.min(top + 1, e.boundingBox.minY + 1);
			double[] a = {x - cam[0], top + 2 - cam[1], z - cam[2]}, b = {e.posX - cam[0], low - cam[1], e.posZ - cam[2]};
			t.startDrawingQuads();
			// pointed at both ends, as a stroke of a pen
			double[] c = {b[0], GuardianShapes.lerp(b[1], a[1], 0.3D), b[2]}, d = {b[0], b[1] - 0.9D, b[2]};
			GuardianDraw.colour(t, tint, 0.1D, 0.45D * left);
			GuardianDraw.line(t, c, a, 0.6D, 0);
			GuardianDraw.line(t, c, d, 0.6D, 0);
			GuardianDraw.colour(t, tint, 0.8D, 0.8D * left);
			GuardianDraw.line(t, c, a, 0.22D, 0);
			GuardianDraw.line(t, c, d, 0.22D, 0);
			t.draw();
			BoltClient.arc(new double[]{x, top + 2, z}, new double[]{e.posX, low, e.posZ}, 0.05D, 0.9D * left, who, 18, bolt);
		}
	}

	// ---------------------------------------------------------------- runes

	static final class Rune extends EarthScenes.Scene {
		private final int boss, number, count, bolt;
		private boolean sprung;
		private double lit = -1, fuse;

		Rune(int boss, int number, int count, double x, double y, double z, float[] tint, int bolt){
			this.boss = boss;
			this.number = number;
			this.count = count;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			this.bolt = bolt;
			life = LightningRules.RUNE_LAST / 20.0D + 0.4D;
		}

		/** Another one went off, and this one is next. */
		void light(int of, int which, double in){
			if (boss != of || number != which || life < 0) return;
			lit = age();
			fuse = in;
			life = Math.max(life, lit + in + 0.3D);
		}

		@Override
		void tick(World world){
			double t = age() * 20;
			if (!sprung && t >= LightningRules.RUNE_ARM){
				sprung = true;
				for (int i = GuardianBits.many(12); i > 0; i--){
					double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, r = LightningRules.RUNE_RADIUS;
					GuardianBits.streak(x + Math.cos(a) * r, y + 0.1D, z + Math.sin(a) * r, 0, 5 + GuardianBits.jitter(2), 0, 0.4D, 0.05D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
				}
			}
			if (sprung) for (int i = GuardianBits.many(lit >= 0 ? 4 : 1); i > 0; i--) GuardianBits.mote(x + GuardianBits.jitter(1.1D), y + 0.1D, z + GuardianBits.jitter(1.1D), 0, lit >= 0 ? 6 : 2, 0, 0.7D, 0.05D, tint);
		}

		void end(int of, int which){
			if (boss == of && number == which) life = -1;
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double now = age() * 20, k = GuardianShapes.overshoot(now / LightningRules.RUNE_ARM), r = LightningRules.RUNE_RADIUS * k, cx = x - cam[0], cy = y + 0.05D - cam[1], cz = z - cam[2], a = GuardianShapes.clamp((life - age()) * 3), turn = age() * 0.9D;
			boolean armed = now >= LightningRules.RUNE_ARM;
			float[] c = armed ? GuardianDraw.DANGER : tint;
			double hot = lit < 0 ? 0 : GuardianShapes.clamp((age() - lit) / Math.max(0.05D, fuse));
			GuardianDraw.ring(t, cx, cy, cz, 0, r, c, 0, (0.12D + 0.6D * hot) * a, (0.30D + 0.4D * hot) * a);
			if (lit >= 0){
				// it is going to go off by itself: the ring closes and a column stands on it
				double w = (LightningRules.RUNE_RADIUS + 1) * (1.8D - 0.8D * hot);
				GuardianDraw.ring(t, cx, cy + 0.02D, cz, w * 0.95D, w, GuardianDraw.DANGER, 0.5D, 0.95D, 0.95D);
				t.startDrawingQuads();
				GuardianDraw.beam(t, new double[]{cx, cy, cz}, new double[]{cx, cy + 2 + 5 * hot, cz}, 0.25D + 0.5D * hot, 0.05D, tint, 0.5D, 0.7D);
				t.draw();
			}else if (armed) GuardianDraw.wall(t, cx, cy, cz, r, r * 0.96D, 0.5D + 0.9D * Math.max(0, 1 - (now - LightningRules.RUNE_ARM) / 8.0D), tint, 0.3D, 0.45D * a, frame());
			GuardianDraw.ring(t, cx, cy + 0.01D, cz, r * 0.92D, r, c, 0.3D, 0.9D * a, 0.9D * a);
			GuardianDraw.ring(t, cx, cy + 0.01D, cz, r * 0.66D, r * 0.70D, tint, 0.5D, 0.8D * a, 0.8D * a);
			comma(t, cx, cy + 0.01D, cz, r * 0.98D, turn * (1 + 5 * hot), tint, 0.9D * a);
			// joined to the next one: they are one trap
			for (EarthScenes.Scene s : EarthEffects.showing()){
				if (!(s instanceof Rune)) continue;
				Rune o = (Rune)s;
				if (o.boss == boss && o.number == (number + 1) % count && o.life > 0 && now > 5) BoltClient.arc(new double[]{x, y + 0.15D, z}, new double[]{o.x, o.y + 0.15D, o.z}, lit >= 0 || o.lit >= 0 ? 0.07D : 0.028D, (lit >= 0 || o.lit >= 0 ? 1.0D : 0.7D) * a, boss * 13L + number, 8, bolt);
			}
			if (armed) BoltClient.arc(new double[]{x - r * 0.5D, y + 0.1D, z}, new double[]{x + r * 0.5D, y + 0.5D * h(frame(), number, 4), z + r * 0.4D}, 0.02D, 0.7D * a, boss * 3L + number, 13, bolt);
		}
	}

	/** A stroke that lies on the ground. */
	private static void flat(Tessellator t, double[] a, double[] b, double halfA, double halfB){
		double dx = b[0] - a[0], dz = b[2] - a[2], length = Math.max(1.0E-6D, Math.hypot(dx, dz)), sx = -dz / length, sz = dx / length;
		t.addVertex(a[0] - sx * halfA, a[1], a[2] - sz * halfA);
		t.addVertex(a[0] + sx * halfA, a[1], a[2] + sz * halfA);
		t.addVertex(b[0] + sx * halfB, b[1], b[2] + sz * halfB);
		t.addVertex(b[0] - sx * halfB, b[1], b[2] - sz * halfB);
	}

	// ---------------------------------------------------------------- the ring that scrambles

	static final class Ring extends EarthScenes.Scene {
		private final int bolt;

		Ring(double x, double y, double z, float[] tint, int bolt){
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			this.bolt = bolt;
			life = (LightningRules.RING_REACH - LightningRules.RING_START) / LightningRules.RING_SPEED / 20.0D + 0.15D;
		}

		@Override
		void tick(World world){
			double r = LightningRules.ring(age() * 20);
			for (int i = GuardianBits.many((int)(5 + r)); i > 0; i--){
				double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, px = x + Math.cos(a) * r, pz = z + Math.sin(a) * r;
				GuardianBits.streak(px, y + 0.2D, pz, Math.cos(a) * 4, 3 + GuardianBits.jitter(2), Math.sin(a) * 4, 0.35D, 0.05D, i % 3 == 0 ? ODD : i % 3 == 1 ? GuardianDraw.WHITE : tint);
			}
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double r = LightningRules.ring(age() * 20), a = GuardianShapes.clamp((life - age()) * 4), cx = x - cam[0], cy = y + 0.06D - cam[1], cz = z - cam[2];
			GuardianDraw.wall(t, cx, cy, cz, r, r * 1.01D + 0.1D, 1.0D, tint, 0.4D, 0.85D * a, frame());
			GuardianDraw.ring(t, cx, cy, cz, Math.max(0, r - 2.4D), r, ODD, 0, 0, 0.55D * a);
			GuardianDraw.ring(t, cx, cy + 0.01D, cz, r * 0.985D, r + 0.06D, tint, 0.8D, a, a);
			// arcs as long near him as far away
			int n = Math.min(40, (int)(9 + 2.0D * r));
			World world = Minecraft.getMinecraft().theWorld;
			for (int i = 0; i < n; i++){
				double b = i * Math.PI * 2 / n, c = b + Math.PI * 2 / n;
				double[] p = {x + Math.cos(b) * r, 0, z + Math.sin(b) * r}, q = {x + Math.cos(c) * r, 0, z + Math.sin(c) * r};
				p[1] = EarthShow.ground(world, p[0], y, p[2], 2, 4) + 0.3D;
				q[1] = EarthShow.ground(world, q[0], y, q[2], 2, 4) + 0.3D;
				BoltClient.arc(p, q, 0.05D, 0.9D * a, i, 15, i % 3 == 0 ? 0xB060FF : bolt);
			}
		}
	}

	// ---------------------------------------------------------------- the lightning step

	/** The line he is going to take. */
	static final class Line extends EarthScenes.Scene {
		private final double[] from, to;

		Line(double[] from, double[] to, double life, float[] tint){
			this.from = from;
			this.to = to;
			this.tint = tint;
			this.life = life;
			x = (from[0] + to[0]) / 2;
			y = (from[1] + to[1]) / 2;
			z = (from[2] + to[2]) / 2;
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = GuardianShapes.clamp(age() / life), out = GuardianShapes.easeOut(k * 2.4D), w = LightningRules.STEP_WIDTH;
			double[] a = cam(from, cam), b = cam(to, cam);
			a[1] += 0.07D;
			b[1] += 0.07D;
			double[] end = {GuardianShapes.lerp(a[0], b[0], out), GuardianShapes.lerp(a[1], b[1], out), GuardianShapes.lerp(a[2], b[2], out)};
			double dx = b[0] - a[0], dz = b[2] - a[2], length = Math.max(0.01D, Math.hypot(dx, dz)), sx = -dz / length * w, sz = dx / length * w;
			t.startDrawingQuads();
			GuardianDraw.colour(t, GuardianDraw.DANGER, 0, 0.16D + 0.22D * k);
			flat(t, a, end, w, w);
			GuardianDraw.colour(t, GuardianDraw.DANGER, 0.4D, 0.95D);
			for (int s = -1; s <= 1; s += 2) flat(t, new double[]{a[0] + sx * s, a[1], a[2] + sz * s}, new double[]{end[0] + sx * s, end[1], end[2] + sz * s}, 0.05D, 0.05D);
			// arrows that run along it
			for (int i = 0; i < 5; i++){
				double q = (i / 5.0D + age() * 1.8D) % 1.0D;
				if (q > out) continue;
				double cx = GuardianShapes.lerp(a[0], b[0], q), cy = GuardianShapes.lerp(a[1], b[1], q) + 0.01D, cz = GuardianShapes.lerp(a[2], b[2], q), bx = dx / length * 0.8D, bz = dz / length * 0.8D;
				GuardianDraw.colour(t, tint, 0.6D, 0.8D * Math.sin(Math.PI * q));
				for (int s = -1; s <= 1; s += 2) flat(t, new double[]{cx - bx + sx * s * 0.6D, cy, cz - bz + sz * s * 0.6D}, new double[]{cx, cy, cz}, 0.10D, 0.10D);
			}
			t.draw();
		}
	}

	/** Where he went through: a burning cut in the ground, and the current that still stands on it. */
	static final class Wake extends EarthScenes.Scene {
		private final double[] from, to;
		private final int bolt;

		Wake(double[] from, double[] to, float[] tint, int bolt){
			this.from = from;
			this.to = to;
			this.tint = tint;
			this.bolt = bolt;
			life = 0.75D;
			x = (from[0] + to[0]) / 2;
			y = (from[1] + to[1]) / 2;
			z = (from[2] + to[2]) / 2;
		}

		private double[] along(double k){
			return new double[]{GuardianShapes.lerp(from[0], to[0], k), GuardianShapes.lerp(from[1], to[1], k) + 0.08D, GuardianShapes.lerp(from[2], to[2], k)};
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = GuardianShapes.clamp(age() / life), left = 1 - GuardianShapes.easeIn(k), w = LightningRules.STEP_WIDTH * (1 - GuardianShapes.easeOut(k)) + 0.06D;
			double[] a = cam(along(0), cam), m = cam(along(0.55D), cam), b = cam(along(1), cam);
			t.startDrawingQuads();
			for (int i = 0; i < 3; i++){
				double q = w * (i == 0 ? 1.0D : i == 1 ? 0.55D : 0.22D);
				GuardianDraw.colour(t, tint, 0.45D * i, (i == 0 ? 0.35D : 0.9D) * left);
				flat(t, a, m, 0, q);
				flat(t, m, b, q, 0.1D);
			}
			t.draw();
			for (int i = 0; i < 4; i++) if (h(frame(), i, 3) < left) BoltClient.arc(along(i / 4.0D), along((i + 1) / 4.0D), 0.05D, left, i + (long)(born * 50), 15, bolt);
		}
	}

	// ---------------------------------------------------------------- the judgement of thunder

	static final class Judgement extends EarthScenes.Scene {
		final int boss;
		private final int bolt;
		private final double[][] rods = new double[4][];
		private final GuardianRock.Look iron = new GuardianRock.Look();
		private double fell = -1;
		private boolean up;

		Judgement(World world, int boss, double x, double y, double z, double turn, float[] tint, int bolt){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			this.bolt = bolt;
			life = LightningRules.JUDGE_END / 20.0D + 0.6D;
			iron.block = Blocks.iron_block;
			for (int i = 0; i < 4; i++){
				double[] p = LightningRules.shelter(i, x, z, turn);
				rods[i] = new double[]{p[0], EarthShow.ground(world, p[0], y, p[1], 3, 6), p[1]};
			}
		}

		@Override
		boolean warns(){
			return true;
		}

		private double tick(){
			return age() * 20;
		}

		void broken(){
			if (fell < 0) life = Math.min(life, age() + 0.2D);
		}

		/** The spear lands; the rods take their share of it. */
		void fall(World world){
			fell = age();
			life = fell + 1.3D;
			BoltClient.skyBolt(new double[]{x, y, z}, 4.0D, 0, -1, 1);
			for (int i = 0; i < 12; i++){
				double a = Math.PI * 2 * i / 12, r = 9 + 7 * h(5, i, 0);
				BoltClient.discharge(new double[]{x, y + 2, z}, new double[]{x + Math.cos(a) * r, y + 0.1D, z + Math.sin(a) * r}, 0.12D, 5, 0.012D * i, bolt, 0);
			}
			for (double[] p : rods) BoltClient.discharge(new double[]{x, y + 18, z}, new double[]{p[0], p[1] + 3.2D, p[2]}, 0.10D, 3, 0, bolt, 0);
			BoltClient.scar(new double[]{x, y, z}, 15, 1.4D, 0, bolt);
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 1.6D, tint));
			EarthEffects.add(new EarthScenes.Cracks(world, 11, x, y, z, 13, 14, tint, 5.0D));
			EarthEffects.add(new EarthScenes.Slabs(world, 12, x, y, z, 3.4D));
			GuardianBits.burst(world, x, y, z, 1.5D, tint);
		}

		@Override
		void tick(World world){
			double t = tick();
			if (fell < 0) storm(x, y + 26, z, 8 + 12 * GuardianShapes.clamp(t / 40), 18, tint, 1.9D);
			if (!up && t >= LightningRules.JUDGE_RODS){
				up = true;
				for (double[] p : rods){
					GuardianBits.burst(world, p[0], p[1], p[2], 0.25D, LightningBody.STORM);
					BoltClient.burst(new double[]{p[0], p[1] + 3, p[2]}, 1.6D, 6, 0, -1);
				}
			}
			if (up && fell < 0) for (double[] p : rods) for (int i = GuardianBits.many(2); i > 0; i--){
				double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, r = LightningRules.SHELTER_RADIUS;
				GuardianBits.mote(p[0] + Math.cos(a) * r, p[1] + 0.1D, p[2] + Math.sin(a) * r, 0, 1.6D, 0, 0.8D, 0.05D, SAFE);
			}
			if (fell < 0 && t > 40) for (int i = GuardianBits.many(10); i > 0; i--) GuardianBits.inward(x, y + 15, z, 9, 0.45D, 0.09D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
		}

		private static final float[] SAFE = {0.30F, 1.00F, 0.62F};

		private double risen(){
			double k = GuardianShapes.overshoot((tick() - LightningRules.JUDGE_RODS) / 7.0D);
			return k * GuardianShapes.clamp((life - age()) * 3);
		}

		@Override
		void stones(Tessellator t, double[] cam){
			if (!up) return;
			double k = risen();
			for (double[] p : rods){
				double px = p[0] - cam[0], py = p[1] - cam[1] - 3.6D * (1 - k), pz = p[2] - cam[2];
				GuardianRock.cube(t, GuardianShapes.at(px, py + 0.12D, pz), 0.42D, 0.14D, 0.42D, iron, true);
				GuardianRock.cube(t, GuardianShapes.at(px, py + 1.6D, pz), 0.10D, 1.6D, 0.10D, iron, true);
				for (int i = 0; i < 3; i++) GuardianRock.cube(t, GuardianShapes.turned(GuardianShapes.at(px, py + 1.5D + 0.6D * i, pz), 1, 45 * i), 0.26D - 0.05D * i, 0.05D, 0.26D - 0.05D * i, iron, true);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double now = tick(), cx = x - cam[0], cy = y + 0.06D - cam[1], cz = z - cam[2];
			if (fell >= 0){
				double k = (age() - fell) / 1.1D;
				if (k < 1){
					pillar(t, cx, cy, cz, 5.0D * (1 - GuardianShapes.easeOut(k)) + 0.1D, tint, 1 - k);
					double r = LightningRules.JUDGE_RADIUS * GuardianShapes.easeOut(k * 1.6D);
					GuardianDraw.wall(t, cx, cy, cz, r, r * 1.05D, 5 * (1 - k), tint, 0.4D, 0.9D * (1 - k), frame());
				}
			}else{
				// all of the ground is in danger, more and more
				double k = GuardianShapes.clamp((now - 30) / (LightningRules.JUDGE_FALL - 30.0D)), r = LightningRules.JUDGE_RADIUS;
				GuardianDraw.ring(t, cx, cy, cz, 0, r * k, GuardianDraw.DANGER, 0, 0.07D, 0.05D + 0.25D * k);
				spear(t, cam);
			}
			if (up) for (int i = 0; i < 4; i++){
				double[] p = rods[i];
				double r = LightningRules.SHELTER_RADIUS * risen(), px = p[0] - cam[0], py = p[1] + 0.09D - cam[1], pz = p[2] - cam[2];
				GuardianDraw.ring(t, px, py, pz, 0, r, SAFE, 0, 0.10D, 0.42D);
				GuardianDraw.ring(t, px, py + 0.01D, pz, r * 0.94D, r, SAFE, 0.4D, 0.95D, 0.95D);
				GuardianDraw.wall(t, px, py, pz, r, r * 0.98D, 1.3D, SAFE, 0.2D, 0.35D, frame());
				t.startDrawingQuads();
				GuardianDraw.beam(t, new double[]{px, py, pz}, new double[]{px, py + 13, pz}, 0.10D, 0.30D, SAFE, 0.3D, 0.75D);
				t.draw();
				BoltClient.arc(new double[]{p[0], p[1] + 0.3D, p[2]}, new double[]{p[0], p[1] + 3.3D, p[2]}, 0.03D, 0.8D, i * 3L, 12, -1);
			}
		}

		/** It grows over his head, point down, out of everything the storm has. */
		private void spear(Tessellator t, double[] cam){
			double now = tick(), k = GuardianShapes.smooth((now - 34) / 80.0D);
			EntityLightningGuardian b = LightningEffects.boss(boss);
			if (k <= 0 || b == null || b.getHealth() <= 0 || b.getCurrentAction() != BossActions.JUDGEMENT) return;
			double fall = GuardianShapes.easeIn((now - LightningRules.JUDGE_FALL + 4) / 4.0D), tipY = y + 14.5D - 14 * fall, long_ = 12.0D * k;
			double[] tip = {x - cam[0], tipY - cam[1], z - cam[2]}, wide = {tip[0], tip[1] + long_ * 0.24D, tip[2]}, end = {tip[0], tip[1] + long_, tip[2]};
			double w = 1.15D * k * (0.94D + 0.12D * h(frame(), 2, 2));
			t.startDrawingQuads();
			for (int i = 0; i < 3; i++){
				double q = i == 0 ? 2.0D : i == 1 ? 1.0D : 0.5D;
				GuardianDraw.colour(t, tint, i * 0.45D, i == 0 ? 0.28D : 0.9D);
				GuardianDraw.line(t, wide, tip, w * q, 0);
				GuardianDraw.line(t, wide, new double[]{tip[0], wide[1] + long_ * 0.12D, tip[2]}, w * q, w * q * 0.28D);
				GuardianDraw.line(t, new double[]{tip[0], wide[1] + long_ * 0.12D, tip[2]}, end, w * q * 0.28D, w * q * 0.2D);
			}
			t.draw();
			for (int i = 0; i < 5; i++){
				double a = i * Math.PI * 2 / 5 + age() * 2;
				BoltClient.arc(new double[]{x + Math.cos(a) * w, tipY + long_ * 0.2D, z + Math.sin(a) * w}, new double[]{x - Math.cos(a) * w * 0.7D, tipY + long_, z - Math.sin(a) * w * 0.7D}, 0.05D, 0.8D * k, i, 14, bolt);
			}
			for (int i = 0; i < 2; i++){
				double r = (2.8D + 1.8D * i) * k;
				GuardianDraw.ring(t, tip[0], tip[1] + long_ * (0.36D + 0.3D * i), tip[2], r * 0.9D, r, tint, 0.4D, 0, 0.85D * k);
			}
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double now = tick();
			if (fell >= 0 || now < 34) return;
			double k = GuardianShapes.smooth((now - 34) / 80.0D);
			GuardianDraw.colour(t, tint, 0.5D, 0.55D * k);
			GuardianDraw.sprite(t, view, x - cam[0], y + 17.5D - cam[1], z - cam[2], 4.5D * k + 0.4D * h(frame(), 1, 7), 0.2D * now / 20);
		}

		@Override
		double dark(){
			return fell >= 0 ? 0 : 0.95D * GuardianShapes.clamp(age() * 0.8D);
		}
	}
}

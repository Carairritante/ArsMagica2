package am2.client.guardian;

import am2.AMCore;
import am2.blocks.BlockAMOre;
import am2.blocks.BlocksCommonProxy;
import am2.bosses.BossActions;
import am2.bosses.EntityWinterGuardian;
import am2.bosses.earth.EarthShow;
import am2.bosses.magic.BossRitual;
import am2.bosses.winter.WinterRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** Each thing the Winter Guardian does to the ground and the air, as a picture that knows its own age. No textures: snowflakes, blades and curtains are drawn line by line. */
final class WinterScenes {
	/** Its cold light, that of the blizzard, the green of the northern lights, and light through ice. */
	static final float[] FROST = {0.34F, 0.84F, 1.00F}, STORM = {0.40F, 0.50F, 1.00F}, AURORA = {0.28F, 1.00F, 0.66F}, PALE = {0.84F, 0.96F, 1.00F}, HEAT = {1.00F, 0.46F, 0.12F};
	/** On white snow, light alone is not seen: this is painted under it. */
	private static final float[] DEEP = {0.02F, 0.10F, 0.26F};
	private static final double[] X = {1, 0, 0}, Z = {0, 0, 1};

	private WinterScenes(){}

	private static double h(long seed, int a, int b){
		return GuardianShapes.hash(seed, a, b);
	}

	private static long frame(){
		return (long)Math.floor(GuardianDraw.now() * 12.0D);
	}

	private static double random(){
		return GuardianBits.RANDOM.nextDouble();
	}

	static EntityWinterGuardian boss(int id){
		World world = Minecraft.getMinecraft().theWorld;
		Entity e = world == null ? null : world.getEntityByID(id);
		return e instanceof EntityWinterGuardian ? (EntityWinterGuardian)e : null;
	}

	static float[] tint(EntityWinterGuardian boss){
		return boss != null && boss.isTitan() ? AURORA : boss != null && boss.isEnraged() ? STORM : FROST;
	}

	/** Where something is in this frame. */
	private static double[] at(Entity e){
		float p = ArcaneEffects.partial;
		return new double[]{e.lastTickPosX + (e.posX - e.lastTickPosX) * p, e.lastTickPosY + (e.posY - e.lastTickPosY) * p, e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * p};
	}

	/** Ice, or snow, that shines by itself a little. */
	static GuardianRock.Look ice(int kind){
		GuardianRock.Look look = new GuardianRock.Look();
		look.block = kind % 4 == 3 ? Blocks.snow : Blocks.packed_ice;
		look.r = kind % 4 == 3 ? 0.92F : 0.80F;
		look.g = 0.97F;
		look.b = 1.0F;
		return look;
	}

	// ---------------------------------------------------------------- a snowflake

	/** A stroke in a plane, a point at its far end when the second half is 0. Inside a batch of quads. */
	private static void stroke(Tessellator t, double[] c, double[] a, double[] b, double x0, double y0, double x1, double y1, double half, double end){
		double dx = x1 - x0, dy = y1 - y0, length = Math.max(1.0E-6D, Math.hypot(dx, dy)), nx = -dy / length, ny = dx / length;
		put(t, c, a, b, x0 + nx * half, y0 + ny * half);
		put(t, c, a, b, x0 - nx * half, y0 - ny * half);
		put(t, c, a, b, x1 - nx * end, y1 - ny * end);
		put(t, c, a, b, x1 + nx * end, y1 + ny * end);
	}

	private static void put(Tessellator t, double[] c, double[] a, double[] b, double x, double y){
		t.addVertex(c[0] + a[0] * x + b[0] * y, c[1] + a[1] * x + b[1] * y, c[2] + a[2] * x + b[2] * y);
	}

	/** Six arms with their twigs, grown 0..1, in the plane of a and b. kind changes the twigs, as no two are alike. Inside a batch of quads. */
	static void flake(Tessellator t, double[] c, double[] a, double[] b, double size, double turn, double grown, double wide, int kind){
		double g = GuardianShapes.clamp(grown), w = size * 0.022D * wide;
		if (g <= 0) return;
		for (int arm = 0; arm < 6; arm++){
			double q = turn + arm * Math.PI / 3, cx = Math.cos(q), sx = Math.sin(q);
			stroke(t, c, a, b, cx * size * 0.10D, sx * size * 0.10D, cx * size * g, sx * size * g, w, w * 0.4D);
			for (int i = 0; i < 4; i++){
				double at = 0.30D + 0.19D * i, long1 = (0.30D - 0.055D * i + 0.10D * (h(kind, i, 1) - 0.5D)) * GuardianShapes.clamp((g - at) * 6.0D);
				if (long1 <= 0) continue;
				for (int s = -1; s <= 1; s += 2){
					double e = q + s * Math.PI / 3;
					stroke(t, c, a, b, cx * size * at, sx * size * at, (cx * at + Math.cos(e) * long1) * size, (sx * at + Math.sin(e) * long1) * size, w * 0.75D, 0);
				}
			}
			// the hexagons that join the arms
			for (int i = 0; i < 2; i++){
				double r = (i == 0 ? 0.20D : 0.42D) * size * GuardianShapes.clamp(g * 2), n = q + Math.PI / 3;
				stroke(t, c, a, b, cx * r, sx * r, Math.cos(n) * r, Math.sin(n) * r, w * 0.7D, w * 0.7D);
			}
		}
	}

	/** A snowflake on the ground, dark under and light over. The dark goes in marks, the light in lights. */
	static void seal(Tessellator t, double[] cam, double x, double y, double z, double size, double turn, double grown, float[] tint, double alpha, boolean dark, int kind){
		if (alpha <= 0.01D || size <= 0.02D) return;
		double[] c = {x - cam[0], y + (dark ? 0.035D : 0.05D) - cam[1], z - cam[2]};
		t.startDrawingQuads();
		if (dark) t.setColorRGBA_F(DEEP[0], DEEP[1], DEEP[2], (float)(0.62D * Math.min(1, alpha)));
		else GuardianDraw.colour(t, tint, 0.35D, alpha);
		flake(t, c, X, Z, size, turn, grown, dark ? 2.1D : 1.0D, kind);
		t.draw();
	}

	/** A round of small snowflakes and dust of ice thrown out of a point. */
	static void puff(double x, double y, double z, int count, double speed, float[] tint){
		for (int i = GuardianBits.many(count); i > 0; i--){
			double[] d = GuardianShapes.unit(new double[]{GuardianBits.jitter(1), GuardianBits.jitter(0.8D) + 0.3D, GuardianBits.jitter(1)});
			double v = speed * (0.3D + random());
			if (i % 3 == 0) GuardianBits.dust(x, y, z, d[0] * v, d[1] * v * 0.6D, d[2] * v, 0.9D, 0.55D, PALE);
			else if (i % 3 == 1) GuardianBits.streak(x, y, z, d[0] * v * 1.5D, d[1] * v * 1.5D, d[2] * v * 1.5D, 0.5D, 0.05D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
			else GuardianBits.mote(x, y, z, d[0] * v, d[1] * v, d[2] * v, 1.4D, 0.06D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
		}
	}

	/** Lumps of ice thrown out of a point, that fall and lie. */
	static void chunks(World world, double x, double y, double z, int count, double speed, double size){
		for (int i = GuardianBits.many(count); i > 0; i--){
			double a = random() * Math.PI * 2, v = speed * (0.3D + 0.8D * random());
			GuardianBits.chip(world, ice(i), x, y, z, Math.cos(a) * v, speed * (0.5D + 0.7D * random()), Math.sin(a) * v, 1.7D, size);
		}
	}

	/** A ribbon of wind that climbs around a point. Inside nothing: it is a batch of its own. */
	private static void ribbon(Tessellator t, double cx, double cy, double cz, double foot, double top, double low, double height, double start, double turns, double half, float[] tint, double alpha){
		int n = 30;
		t.startDrawing(GL11.GL_TRIANGLE_STRIP);
		for (int i = 0; i <= n; i++){
			double k = i / (double)n, a = start + k * turns * Math.PI * 2, r = GuardianShapes.lerp(foot, top, k), y = cy + low + height * k, w = half * Math.sin(Math.PI * k);
			GuardianDraw.colour(t, tint, 0.45D, alpha * Math.sin(Math.PI * k));
			t.addVertex(cx + Math.cos(a) * r, y - w, cz + Math.sin(a) * r);
			t.addVertex(cx + Math.cos(a) * r, y + w, cz + Math.sin(a) * r);
		}
		t.draw();
	}

	// ---------------------------------------------------------------- the ritual, appearing

	/** Cracks where the ground has just been torn up: they wait for its new shape, or they would hang over the hole. */
	static final class LateCracks extends EarthScenes.Scene {
		private final int seed, count;
		private final double reach, lasts;

		LateCracks(int seed, double x, double y, double z, double reach, int count, float[] tint, double lasts, double wait){
			this.x = x;
			this.y = y;
			this.z = z;
			this.seed = seed;
			this.reach = reach;
			this.count = count;
			this.tint = tint;
			this.lasts = lasts;
			life = wait;
		}

		@Override
		void tick(World world){
			if (age() < life - 0.06D) return;
			life = -1;
			EarthEffects.add(new EarthScenes.Cracks(world, seed, x, y, z, reach, count, tint, lasts));
		}
	}

	/** The three blocks of the effigy leave the ground, turn around each other and close into one. The ritual itself draws the seal. */
	static final class Effigy extends EarthScenes.Scene {
		private final GuardianRock.Look topaz = new GuardianRock.Look(), ice = new GuardianRock.Look();
		private boolean merged;

		Effigy(World world, double x, double y, double z){
			this.x = x;
			this.y = y;
			this.z = z;
			tint = FROST;
			life = (BossRitual.LENGTH + 60) / 20.0D;
			topaz.block = BlocksCommonProxy.AMOres;
			topaz.meta = BlockAMOre.META_BLUE_TOPAZ_BLOCK;
			ice.block = Blocks.ice;
		}

		private double tick(){
			return age() * 20;
		}

		@Override
		void tick(World world){
			double t = tick();
			if (t < BossRitual.LENGTH && age() > 0.4D){
				// the ritual was broken: so is this
				boolean on = false;
				for (EarthScenes.Scene s : EarthEffects.showing()) on |= s instanceof RitualScenes.Ritual && Math.hypot(s.x - x, s.z - z) < 2;
				if (!on){
					life = -1;
					return;
				}
			}
			for (int i = GuardianBits.many(2 + (int)(t / 25)); i > 0; i--){
				double a = random() * Math.PI * 2, r = 2 + 5 * random();
				GuardianBits.mote(x + Math.cos(a) * r, y + 4.5D * random(), z + Math.sin(a) * r, -Math.sin(a) * 4 - Math.cos(a) * 2, 0.4D, Math.cos(a) * 4 - Math.sin(a) * 2, 1.1D, 0.05D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
			}
			if (!merged && t >= BossRitual.MERGE){
				merged = true;
				EarthEffects.add(new ArcaneScenes.Shards(x, y + 2.75D, z, 0.3D, 40, 8, 0.24D, 1.0D, PALE));
				puff(x, y + 2.75D, z, 40, 6, tint);
				GuardianScreen.hit(x, y + 2.75D, z, 0.4D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 40), tint);
			}
		}

		@Override
		void stones(Tessellator t, double[] cam){
			double now = tick();
			if (now >= BossRitual.MERGE) return;
			double up = GuardianShapes.smooth(now / 30.0D), close = GuardianShapes.easeIn((now - 58) / (BossRitual.MERGE - 58.0D)), r = 1.7D * GuardianShapes.smooth((now - 8) / 24.0D) * (1 - close);
			for (int i = 0; i < 3; i++){
				double a = i * Math.PI * 2 / 3 + 0.04D * now + 0.0016D * now * now, shake = now < 8 ? 0.03D : 0;
				double[] m = GuardianShapes.at(x + Math.cos(a) * r + GuardianBits.jitter(shake) - cam[0], GuardianShapes.lerp(y + 0.5D + i, y + 2.75D + 0.15D * Math.sin(now * 0.2D + i * 2), up) - cam[1], z + Math.sin(a) * r + GuardianBits.jitter(shake) - cam[2]);
				m = GuardianShapes.turned(GuardianShapes.turned(m, 1, now * now * 0.06D), 0, 35 * up + now * 2 * up);
				double s = 0.499D * (1 - 0.35D * up) * (1 - 0.5D * close);
				GuardianRock.cube(t, m, s, s, s, i == 2 ? ice : topaz, true);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			seal(t, cam, x, y, z, 5.5D, -age() * 0.3D, (tick() - 6) / 70.0D, tint, left(), true, 3);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			seal(t, cam, x, y, z, 5.5D, -age() * 0.3D, (tick() - 6) / 70.0D, tint, left(), false, 3);
		}

		private double left(){
			return 1 - GuardianShapes.smooth((tick() - BossRitual.LENGTH - 10) / 40.0D);
		}
	}

	/** A storm stands up out of the ground, and what is in it is the Guardian. */
	static final class Rise extends EarthScenes.Scene {
		private final World world;

		Rise(World world, double x, double y, double z){
			this.world = world;
			this.x = x;
			this.y = y;
			this.z = z;
			tint = FROST;
			life = WinterRules.RISE_END / 20.0D + 1.6D;
		}

		private double on(){
			double tick = age() * 20;
			return GuardianShapes.smooth(tick / 24.0D) * (1 - GuardianShapes.smooth((tick - WinterRules.RISE_ROAR) / 7.0D));
		}

		@Override
		void tick(World world){
			double tick = age() * 20, on = on();
			if (tick > WinterRules.RISE_ROAR + 3) return;
			for (int i = GuardianBits.many((int)(2 + 9 * on)); i > 0; i--){
				double a = random() * Math.PI * 2, r = 1.8D + 4.2D * random(), up = random() * 6, v = 9 + 4 * random();
				double vx = -Math.sin(a) * v - Math.cos(a) * 3, vz = Math.cos(a) * v - Math.sin(a) * 3;
				if (i % 3 == 0) GuardianBits.dust(x + Math.cos(a) * r, y + 0.2D + up, z + Math.sin(a) * r, vx * 0.7D, 1.6D, vz * 0.7D, 0.9D, 0.9D, PALE);
				else GuardianBits.streak(x + Math.cos(a) * r, y + 0.2D + up, z + Math.sin(a) * r, vx, 3, vz, 0.6D, 0.05D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
			}
			if (tick > 10 && tick < 60 && (int)tick % 4 == 0) chunks(world, x + GuardianBits.jitter(3), y + 0.2D, z + GuardianBits.jitter(3), 4, 5, 0.12D);
		}

		@Override
		void stones(Tessellator t, double[] cam){
			// a crown of ice grows around the place, and bursts with the storm
			double tick = age() * 20, out = GuardianShapes.easeIn((tick - WinterRules.RISE_ROAR) / 14.0D);
			if (out >= 1) return;
			for (int i = 0; i < 18; i++){
				double k = GuardianShapes.overshoot((tick - 12 - i * 2.2D) / 9.0D);
				if (tick < 12 + i * 2.2D) continue;
				double a = i * Math.PI * 2 / 18 * 5 + 0.2D * h(5, i, 0), r = 4.3D + 0.9D * h(5, i, 1), tall = (1.3D + 1.7D * h(5, i, 2)) * k * (1 - out);
				double[] m = GuardianShapes.at(x + Math.cos(a) * r - cam[0], EarthShow.ground(world, x + Math.cos(a) * r, y, z + Math.sin(a) * r, 2, 4) - 0.1D - cam[1], z + Math.sin(a) * r - cam[2]);
				m = GuardianShapes.turned(GuardianShapes.turned(m, 1, -Math.toDegrees(a)), 2, -24 - 14 * h(5, i, 3));
				GuardianRock.spike(t, m, 0.24D + 0.10D * tall, Math.max(0.05D, tall), 0, ice(i), true);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			seal(t, cam, x, y, z, 6.5D, age() * 0.35D, age() * 20 / 60.0D, tint, on(), true, 1);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double on = on(), age = age(), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			seal(t, cam, x, y, z, 6.5D, age * 0.35D, age * 20 / 60.0D, tint, on, false, 1);
			if (on <= 0.01D) return;
			for (int i = 0; i < 9; i++) ribbon(t, cx, cy, cz, 2.0D + 0.5D * h(8, i, 0), 3.4D + 1.8D * h(8, i, 1), 5.0D * h(8, i, 2), 2.6D + 2 * h(8, i, 3), age * (4.5D + 2 * h(8, i, 4)) + i * 0.7D, 0.55D, 0.16D + 0.14D * h(8, i, 5), i % 3 == 0 ? GuardianDraw.WHITE : tint, 0.75D * on);
			GuardianDraw.wall(t, cx, cy, cz, 3.0D, 4.6D, 8.0D, tint, 0.4D, 0.26D * on, frame());
		}

		@Override
		double dark(){
			return 0.5D * on();
		}
	}

	// ---------------------------------------------------------------- roads of ice

	/** Spikes of ice that come up one after another along a line, clear and lit from inside. */
	static final class Road extends EarthScenes.Scene {
		private final double dx, dz;
		private final List<double[]> spikes = new ArrayList<double[]>();
		private double end = 99;
		private int next;

		Road(World world, int seed, double x, double y, double z, double dx, double dz, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.dx = dx;
			this.dz = dz;
			this.tint = tint;
			life = WinterRules.spikes(WinterRules.SPIKES_LENGTH) / 20.0D + 1.7D;
			for (double d = 1.2D; d < WinterRules.SPIKES_LENGTH; d += 0.62D){
				int i = spikes.size();
				double side = (h(seed, i, 1) - 0.5D) * 1.3D, px = x + dx * d - dz * side, pz = z + dz * d + dx * side;
				spikes.add(new double[]{px, EarthShow.ground(world, px, y, pz, 3, 5), pz, d, (0.9D + 1.5D * h(seed, i, 2)) * (0.8D + 0.05D * d), side, h(seed, i, 3)});
			}
		}

		@Override
		boolean warns(){
			return true;
		}

		void stop(double px, double pz, double ax, double az, double at){
			if (Math.hypot(px - x, pz - z) < 0.5D && Math.abs(ax - dx) + Math.abs(az - dz) < 0.02D) end = at;
		}

		private double since(double d){
			return age() * 20 - WinterRules.spikes(d);
		}

		@Override
		void tick(World world){
			while (next < spikes.size() && since(spikes.get(next)[3]) >= 0){
				double[] s = spikes.get(next++);
				if (s[3] > end) continue;
				puff(s[0], s[1] + 0.4D, s[2], 5, 4, tint);
				chunks(world, s[0], s[1] + 0.3D, s[2], 2, 4, 0.10D);
			}
		}

		@Override
		void stones(Tessellator t, double[] cam){
			for (int i = 0; i < spikes.size(); i++){
				double[] s = spikes.get(i);
				double now = since(s[3]) + 1;
				if (s[3] > end || now <= 0) continue;
				double k = now < 4 ? GuardianShapes.overshoot(now / 4.0D) : 1 - GuardianShapes.easeIn((now - 22) / 9.0D);
				if (k <= 0.02D) continue;
				double[] m = GuardianShapes.at(s[0] - cam[0], s[1] - 0.1D - s[4] * (1 - k) * 0.8D - cam[1], s[2] - cam[2]);
				m = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.turned(m, 1, Math.toDegrees(Math.atan2(dx, dz))), 0, 18 + 14 * s[6]), 2, s[5] * 24);
				GuardianRock.spike(t, m, 0.18D + 0.10D * s[4], s[4], 0, ice(i), true);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double front = Math.min(end, age() * 20 * WinterRules.SPIKES_SPEED), left = 1 - GuardianShapes.smooth((age() - 0.7D) / 0.8D);
			if (left <= 0) return;
			t.startDrawingQuads();
			for (double[] s : spikes) if (s[3] <= front){
				double glow = Math.max(0.25D * left, 1 - since(s[3]) / 7.0D);
				GuardianDraw.colour(t, tint, 0.4D, 0.9D * glow);
				GuardianDraw.line(t, new double[]{s[0] - cam[0], s[1] - cam[1], s[2] - cam[2]}, new double[]{s[0] + dx * 0.5D - cam[0], s[1] + s[4] * (1.0D + 0.6D * glow) - cam[1], s[2] + dz * 0.5D - cam[2]}, 0.14D, 0);
			}
			t.draw();
		}
	}

	// ---------------------------------------------------------------- the fists

	/** A fist away from its arm. The body of it is drawn with the Guardian (WinterBody); here is its chain of ice, its wake, and the pull on whoever plays here. */
	static final class Fist extends EarthScenes.Scene {
		final int boss, side;
		private final double[] from, to, dir;
		private final double length;
		/** When it turned back, from where, and whom it holds. */
		private double back = -1;
		private double[] turned;
		private int held = -1;
		private boolean home;

		Fist(int boss, double[] from, double[] to, int side, float[] tint){
			this.boss = boss;
			this.from = from;
			this.to = to;
			this.side = side;
			this.tint = tint;
			dir = GuardianShapes.unit(new double[]{to[0] - from[0], to[1] - from[1], to[2] - from[2]});
			length = Math.sqrt((to[0] - from[0]) * (to[0] - from[0]) + (to[1] - from[1]) * (to[1] - from[1]) + (to[2] - from[2]) * (to[2] - from[2]));
			x = from[0];
			y = from[1];
			z = from[2];
			life = 6;
		}

		@Override
		boolean warns(){
			return true;
		}

		boolean isHome(){
			return home;
		}

		boolean holds(){
			return held >= 0;
		}

		boolean outbound(){
			return back < 0;
		}

		void turn(double[] at, int whom){
			back = age();
			turned = at;
			held = whom;
		}

		void free(){
			if (held < 0) return;
			turned = place();
			back = age();
			held = -1;
		}

		/** Its arm has it again: what is left is a moment in which the watcher may not know it yet. */
		void home(){
			home = true;
			life = age() + 0.3D;
		}

		private double[] shoulder(){
			EntityWinterGuardian b = boss(boss);
			if (b == null) return from;
			double[] p = at(b);
			double a = Math.toRadians(b.bodyYaw), big = b.isTitan() ? 1.48D : 1, k = (side == 0 ? 1.55D : -1.55D) * big;
			return new double[]{p[0] + Math.cos(a) * k - Math.sin(a) * 0.3D, p[1] + 3.0D * big, p[2] + Math.sin(a) * k + Math.cos(a) * 0.3D};
		}

		/** Where it goes back to: in front of the Guardian when it brings someone. */
		private double[] goal(){
			EntityWinterGuardian b = boss(boss);
			if (b == null || held < 0) return shoulder();
			double[] p = at(b);
			double a = Math.toRadians(b.rotationYaw);
			return new double[]{p[0] - Math.sin(a) * 1.9D, p[1] + 1.2D, p[2] + Math.cos(a) * 1.9D};
		}

		private double[] way(double ticks){
			double[] g = goal();
			double far = Math.sqrt((g[0] - turned[0]) * (g[0] - turned[0]) + (g[1] - turned[1]) * (g[1] - turned[1]) + (g[2] - turned[2]) * (g[2] - turned[2])), k = far < 0.1D ? 1 : Math.min(1, ticks * (held >= 0 ? WinterRules.FIST_BACK : WinterRules.FIST_SPEED) / far);
			return new double[]{GuardianShapes.lerp(turned[0], g[0], k), GuardianShapes.lerp(turned[1], g[1], k), GuardianShapes.lerp(turned[2], g[2], k)};
		}

		double[] place(){
			if (back < 0){
				double gone = Math.min(length, age() * 20 * WinterRules.FIST_SPEED);
				return new double[]{from[0] + dir[0] * gone, from[1] + dir[1] * gone, from[2] + dir[2] * gone};
			}
			Entity e = held < 0 ? null : Minecraft.getMinecraft().theWorld.getEntityByID(held);
			if (e != null){
				double[] p = at(e), s = shoulder(), d = GuardianShapes.unit(new double[]{p[0] - s[0], 0, p[2] - s[2]});
				double up = e == Minecraft.getMinecraft().thePlayer ? -0.75D : e.height * 0.55D;
				// a little on its own side of whoever it holds, or it would be inside of them
				return new double[]{p[0] - d[0] * 0.75D, p[1] + up, p[2] - d[2] * 0.75D};
			}
			return way((age() - back) * 20);
		}

		/** Which way its claws point: always away from its arm. */
		double[] points(){
			if (back < 0) return dir;
			double[] p = place(), s = shoulder();
			return GuardianShapes.unit(new double[]{p[0] - s[0], p[1] - s[1], p[2] - s[2]});
		}

		double spin(){
			return back < 0 ? age() * 900 : 0;
		}

		@Override
		void tick(World world){
			if (home) return;
			EntityWinterGuardian b = boss(boss);
			if (b == null || b.isDead || b.getHealth() <= 0){
				life = -1;
				return;
			}
			double[] p = place();
			x = p[0];
			y = p[1];
			z = p[2];
			for (int i = GuardianBits.many(back < 0 ? 5 : 3); i > 0; i--)
				GuardianBits.streak(p[0] + GuardianBits.jitter(0.5D), p[1] + GuardianBits.jitter(0.5D), p[2] + GuardianBits.jitter(0.5D), -dir[0] * 4 + GuardianBits.jitter(2), GuardianBits.jitter(2), -dir[2] * 4 + GuardianBits.jitter(2), 0.5D, 0.05D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
			if (back < 0) GuardianBits.dust(p[0] - dir[0], p[1] - dir[1], p[2] - dir[2], GuardianBits.jitter(1), 0.4D, GuardianBits.jitter(1), 0.7D, 0.6D, PALE);
			pull();
		}

		/** Whoever plays here and is held: their own game moves them, the server only watches. */
		private void pull(){
			net.minecraft.client.entity.EntityClientPlayerMP me = Minecraft.getMinecraft().thePlayer;
			if (held < 0 || me == null || me.getEntityId() != held || me.capabilities.disableDamage || age() - back > WinterRules.FIST_DRAG / 20.0D) return;
			double[] w = way((age() - back) * 20 + 2.0D);
			double mx = w[0] - me.posX, my = w[1] - (me.posY - 0.9D), mz = w[2] - me.posZ, far = Math.sqrt(mx * mx + my * my + mz * mz), most = Math.min(1, 2.2D / Math.max(0.01D, far));
			// a spell took them far from its hand: it does not follow
			if (far > 8) return;
			me.motionX = mx * most;
			me.motionY = my * most * 0.6D + 0.08D;
			me.motionZ = mz * most;
			me.fallDistance = 0;
		}

		@Override
		void stones(Tessellator t, double[] cam){
			if (home) return;
			// the links between the arm and the fist
			double[] a = shoulder(), b = place();
			double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2], far = Math.sqrt(dx * dx + dy * dy + dz * dz), yaw = Math.toDegrees(Math.atan2(dx, dz)), pitch = Math.toDegrees(Math.atan2(-dy, Math.hypot(dx, dz)));
			int n = (int)Math.min(48, far / 0.55D);
			for (int i = 1; i < n; i++){
				double k = i / (double)n, sag = held >= 0 ? 0 : 0.35D * Math.sin(Math.PI * k) * Math.sin(age() * 14 + i * 0.7D) * Math.min(1, far / 10);
				double[] m = GuardianShapes.at(a[0] + dx * k - cam[0], a[1] + dy * k + sag - cam[1], a[2] + dz * k - cam[2]);
				m = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.turned(m, 1, yaw), 0, pitch), 2, i % 2 * 90);
				GuardianRock.cube(t, m, 0.13D, 0.045D, 0.24D, ice(i % 4 == 3 ? 0 : i), true);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			if (home) return;
			double[] a = shoulder(), b = place(), p = {a[0] - cam[0], a[1] - cam[1], a[2] - cam[2]}, q = {b[0] - cam[0], b[1] - cam[1], b[2] - cam[2]};
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.2D, held >= 0 ? 0.75D : 0.45D);
			GuardianDraw.line(t, p, q, 0.05D, held >= 0 ? 0.22D : 0.12D);
			t.draw();
			if (back >= 0) return;
			// the air it breaks: rings that stay behind, and a cone before it
			double[][] c = ArcaneScenes.across(dir);
			for (int i = 0; i < 4; i++){
				double born = i * 3.0D, since = age() * 20 - born;
				if (since < 0 || since > 9) continue;
				double r = 0.7D + 0.32D * since, gone = Math.min(length, born * WinterRules.FIST_SPEED), al = 1 - since / 9;
				hoop(t, new double[]{from[0] + dir[0] * gone - cam[0], from[1] + dir[1] * gone - cam[1], from[2] + dir[2] * gone - cam[2]}, c, r * 0.82D, r, tint, 0.9D * al);
			}
			t.startDrawingQuads();
			for (int i = 0; i < 10; i++){
				double s = Math.PI * 2 * (i + h(frame(), i, 0)) / 10, sx = (c[0][0] * Math.cos(s) + c[1][0] * Math.sin(s)), sy = (c[0][1] * Math.cos(s) + c[1][1] * Math.sin(s)), sz = (c[0][2] * Math.cos(s) + c[1][2] * Math.sin(s)), l = 2.2D + 2.6D * h(frame(), i, 1);
				GuardianDraw.colour(t, tint, 0.6D, 0.7D);
				GuardianDraw.line(t, new double[]{q[0] + sx * 0.75D + dir[0] * 0.7D, q[1] + sy * 0.75D + dir[1] * 0.7D, q[2] + sz * 0.75D + dir[2] * 0.7D}, new double[]{q[0] + sx * 1.15D - dir[0] * l, q[1] + sy * 1.15D - dir[1] * l, q[2] + sz * 1.15D - dir[2] * l}, 0.07D, 0);
			}
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			if (home) return;
			double[] b = place();
			GuardianDraw.colour(t, tint, 0.4D, 0.75D);
			GuardianDraw.sprite(t, view, b[0] - cam[0], b[1] - cam[1], b[2] - cam[2], back < 0 ? 2.0D : 1.6D, age() * 3);
		}
	}

	/** A ring in any plane, brightest at its rim. */
	static void hoop(Tessellator t, double[] c, double[][] p, double inner, double outer, float[] tint, double alpha){
		t.startDrawing(GL11.GL_TRIANGLE_STRIP);
		for (int i = 0; i <= 36; i++){
			double a = Math.PI * 2 * i / 36, x = Math.cos(a), y = Math.sin(a);
			GuardianDraw.colour(t, tint, 0.3D, 0);
			t.addVertex(c[0] + (p[0][0] * x + p[1][0] * y) * inner, c[1] + (p[0][1] * x + p[1][1] * y) * inner, c[2] + (p[0][2] * x + p[1][2] * y) * inner);
			GuardianDraw.colour(t, tint, 0.6D, alpha);
			t.addVertex(c[0] + (p[0][0] * x + p[1][0] * y) * outer, c[1] + (p[0][1] * x + p[1][1] * y) * outer, c[2] + (p[0][2] * x + p[1][2] * y) * outer);
		}
		t.draw();
	}

	// ---------------------------------------------------------------- the cuts of cold

	/** A crescent of cold that runs ahead, as the World Slash does, with what it froze standing up behind it. */
	static final class Cut extends EarthScenes.Scene {
		private final World world;
		private final double dx, dz, tilt;
		private double end;
		private final List<double[]> thorns = new ArrayList<double[]>();
		private double sown;

		Cut(World world, double x, double y, double z, double dx, double dz, double tilt, double end, float[] tint){
			this.world = world;
			this.x = x;
			this.y = y;
			this.z = z;
			this.dx = dx;
			this.dz = dz;
			this.tilt = Math.toRadians(tilt);
			this.end = end;
			this.tint = tint;
			life = end / WinterRules.CUT_SPEED / 20.0D + 1.3D;
		}

		@Override
		boolean warns(){
			return true;
		}

		void stop(double px, double pz, double ax, double az, double at){
			if (Math.hypot(px - x, pz - z) < 0.5D && Math.abs(ax - dx) + Math.abs(az - dz) < 0.02D && at < end && gone() < end) end = at;
		}

		private double gone(){
			return Math.min(end, age() * 20 * WinterRules.CUT_SPEED);
		}

		private double[] point(double along, double u, double cam[]){
			double c = Math.cos(tilt), s = Math.sin(tilt), side = u * c * WinterRules.CUT_HALF, up = WinterRules.cutHeight(Math.toDegrees(tilt)) + u * s * WinterRules.CUT_HALF;
			double px = x + dx * along - dz * side, pz = z + dz * along + dx * side;
			return new double[]{px - cam[0], Math.max(0.05D, up) + y - cam[1], pz - cam[2]};
		}

		@Override
		void tick(World world){
			double now = gone();
			if (now >= end && sown >= end) return;
			for (; sown < now; sown += 0.8D){
				double u = Math.abs(Math.cos(tilt)) < 0.3D ? 0 : GuardianBits.jitter(0.8D), px = x + dx * sown - dz * u * WinterRules.CUT_HALF, pz = z + dz * sown + dx * u * WinterRules.CUT_HALF;
				thorns.add(new double[]{px, EarthShow.ground(world, px, y, pz, 2, 4), pz, 0.4D + 0.7D * random(), random(), age()});
			}
			double[] none = {0, 0, 0};
			for (int i = GuardianBits.many(9); i > 0; i--){
				double[] p = point(now, GuardianBits.jitter(1), none);
				if (i % 4 == 0) GuardianBits.dust(p[0], p[1], p[2], dx * 3, 0.7D, dz * 3, 0.6D, 0.4D, PALE);
				else GuardianBits.streak(p[0], p[1], p[2], dx * 7 + GuardianBits.jitter(3), 1 + GuardianBits.jitter(2), dz * 7 + GuardianBits.jitter(3), 0.45D, 0.05D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
			}
			if (now >= end){
				sown = end;
				double[] p = point(end, 0, none);
				EarthEffects.add(new ArcaneScenes.Shards(p[0], p[1], p[2], 0.8D, 30, 6, 0.24D, 0.9D, PALE));
			}
		}

		@Override
		void stones(Tessellator t, double[] cam){
			for (int i = 0; i < thorns.size(); i++){
				double[] s = thorns.get(i);
				double since = (age() - s[5]) * 20, k = GuardianShapes.overshoot(since / 4) * (1 - GuardianShapes.easeIn((since - 14) / 9));
				if (k <= 0.03D) continue;
				double[] m = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(s[0] - cam[0], s[1] - 0.05D - cam[1], s[2] - cam[2]), 1, Math.toDegrees(Math.atan2(dx, dz))), 0, 30);
				GuardianRock.spike(t, GuardianShapes.turned(m, 1, s[4] * 90), 0.09D + 0.08D * s[3], s[3] * k, 0, ice(i), true);
			}
		}

		/** The blade at a place on its way: a bow, thick in its middle and bent back at its ends. */
		private void bow(Tessellator t, double[] cam, double along, double wide, float[] tint, double white, double alpha){
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i <= 28; i++){
				double u = i / 14.0D - 1, bend = 1.9D * u * u, w = wide * (1 - u * u);
				GuardianDraw.colour(t, tint, white, alpha);
				double[] a = point(along - bend + 0.12D * wide, u, cam), b = point(along - bend - w, u * 0.97D, cam);
				t.addVertex(a[0], a[1], a[2]);
				GuardianDraw.colour(t, tint, white * 0.5D, alpha * 0.15D);
				t.addVertex(b[0], b[1], b[2]);
			}
			t.draw();
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double now = gone();
			if (now < end) bow(t, cam, now, 2.0D, DEEP, 0, 0.75D);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double now = gone();
			if (now >= end) return;
			for (int i = 3; i >= 1; i--) if (now - i * 0.9D > 0) bow(t, cam, now - i * 0.9D, 1.0D, tint, 0.1D, 0.30D / i);
			bow(t, cam, now, 2.2D, tint, 0.15D, 0.9D);
			bow(t, cam, now + 0.05D, 0.9D, GuardianDraw.WHITE, 1, 1);
			double[] a = point(now - 1.9D, -1, cam), b = point(now - 1.9D, 1, cam);
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.6D, 0.6D);
			GuardianDraw.line(t, a, new double[]{a[0] - dx * 3.5D, a[1], a[2] - dz * 3.5D}, 0.07D, 0);
			GuardianDraw.line(t, b, new double[]{b[0] - dx * 3.5D, b[1], b[2] - dz * 3.5D}, 0.07D, 0);
			t.draw();
		}
	}

	// ---------------------------------------------------------------- the avalanche

	/** The lane it will take, in the colour of danger, and then the snow it pushes before it. */
	static final class Charge extends EarthScenes.Scene {
		private final int boss;
		private final double dx, dz, far, wait;
		private final double[][] path;
		private final List<double[]> thorns = new ArrayList<double[]>();

		Charge(World world, int boss, double x, double y, double z, double dx, double dz, double far, double wait, float[] tint){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.dx = dx;
			this.dz = dz;
			this.far = far;
			this.wait = wait;
			this.tint = tint;
			life = wait + WinterRules.CHARGE_MOST / 20.0D + 1.6D;
			int n = (int)Math.ceil(far) + 1;
			path = new double[n][];
			for (int i = 0; i < n; i++){
				double d = Math.min(far, i);
				path[i] = new double[]{x + dx * d, EarthShow.ground(world, x + dx * d, y, z + dz * d, 2, 4) + 0.04D, z + dz * d};
			}
		}

		@Override
		boolean warns(){
			return true;
		}

		private boolean running(){
			EntityWinterGuardian b = boss(boss);
			return age() > wait && age() < wait + WinterRules.CHARGE_MOST / 20.0D && b != null && b.getCurrentAction() == BossActions.CHARGE && Math.hypot(b.posX - b.lastTickPosX, b.posZ - b.lastTickPosZ) > 0.2D;
		}

		@Override
		void tick(World world){
			if (!running()) return;
			double[] p = at(boss(boss));
			for (int i = GuardianBits.many(14); i > 0; i--){
				double side = GuardianBits.jitter(1.8D), s = side > 0 ? 1 : -1, qx = p[0] + dx * 1.2D - dz * side, qz = p[2] + dz * 1.2D + dx * side;
				GuardianBits.dust(qx, p[1] + 0.3D + random() * 1.6D, qz, dx * 6 - dz * s * 5, 1.5D + 2 * random(), dz * 6 + dx * s * 5, 1.0D, 1.1D, PALE);
			}
			chunks(world, p[0] + dx * 1.5D, p[1] + 0.5D, p[2] + dz * 1.5D, 5, 7, 0.17D);
			for (int s = -1; s <= 1; s += 2){
				double qx = p[0] - dz * s * 1.7D, qz = p[2] + dx * s * 1.7D;
				thorns.add(new double[]{qx, EarthShow.ground(world, qx, p[1], qz, 2, 4), qz, 0.9D + 0.9D * random(), s, age()});
			}
		}

		@Override
		void stones(Tessellator t, double[] cam){
			for (int i = 0; i < thorns.size(); i++){
				double[] s = thorns.get(i);
				double since = (age() - s[5]) * 20, k = GuardianShapes.overshoot(since / 4) * (1 - GuardianShapes.easeIn((since - 15) / 9));
				if (k <= 0.03D) continue;
				double[] m = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(s[0] - cam[0], s[1] - 0.05D - cam[1], s[2] - cam[2]), 1, Math.toDegrees(Math.atan2(dx, dz))), 2, -s[4] * -28);
				GuardianRock.spike(t, m, 0.16D + 0.1D * s[3], s[3] * k, 0, ice(i), true);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / wait;
			if (k < 1.5D){
				double a = k < 1 ? GuardianShapes.clamp(k * 4) : 1 - (k - 1) * 2, front = path.length * GuardianShapes.easeOut(k * 1.4D);
				for (int layer = 0; layer < 2; layer++){
					t.startDrawing(GL11.GL_TRIANGLE_STRIP);
					for (int i = 0; i < path.length && i <= front; i++){
						double w = layer == 0 ? WinterRules.CHARGE_WIDTH : 0.08D;
						GuardianDraw.colour(t, GuardianDraw.DANGER, layer * 0.5D, (layer == 0 ? 0.34D : 0.95D) * a);
						t.addVertex(path[i][0] - dz * w - cam[0], path[i][1] - cam[1], path[i][2] + dx * w - cam[2]);
						t.addVertex(path[i][0] + dz * w - cam[0], path[i][1] - cam[1], path[i][2] - dx * w - cam[2]);
					}
					t.draw();
				}
			}
			if (!running()) return;
			double[] p = at(boss(boss));
			long f = frame();
			// the bow of air before it, and lines of speed behind
			t.startDrawingQuads();
			for (int i = 0; i < 26; i++){
				double a = Math.PI * h(f, i, 0), r = 1.6D + 1.3D * h(f, i, 1), side = Math.cos(a) * r, up = 0.3D + Math.sin(a) * r * 1.4D, l = 4 + 6 * h(f, i, 2);
				double[] head = {p[0] + dx * 1.6D - dz * side - cam[0], p[1] + up - cam[1], p[2] + dz * 1.6D + dx * side - cam[2]};
				GuardianDraw.colour(t, i % 3 == 0 ? GuardianDraw.WHITE : tint, 0.4D, 0.8D);
				GuardianDraw.line(t, head, new double[]{head[0] - dx * l, head[1], head[2] - dz * l}, 0.10D, 0);
			}
			t.draw();
			double[][] c = {{-dz, 0, dx}, {0, 1, 0}};
			for (int i = 0; i < 3; i++) hoop(t, new double[]{p[0] + dx * (2.4D - i * 0.8D) - cam[0], p[1] + 1.9D - cam[1], p[2] + dz * (2.4D - i * 0.8D) - cam[2]}, c, 1.1D + i * 0.5D, 1.6D + i * 0.7D, tint, 0.85D - i * 0.2D);
		}
	}

	// ---------------------------------------------------------------- the hail

	/** A great icicle that falls on its mark and stays there a while. */
	static final class Icicle extends EarthScenes.Scene {
		private static final double FALL = 7.0D;
		private final int seed;
		private final double lands, tall;
		private boolean down;

		Icicle(int seed, double x, double y, double z, double ticks, double tall, double stays, float[] tint){
			this.seed = seed;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tall = tall;
			this.tint = tint;
			lands = ticks / 20.0D;
			life = lands + stays;
		}

		@Override
		boolean warns(){
			return true;
		}

		private double high(){
			double k = 1 - (age() - lands + FALL / 20.0D) / (FALL / 20.0D);
			return k <= 0 ? 0 : 26 * k;
		}

		@Override
		void tick(World world){
			if (!down && age() >= lands){
				down = true;
				puff(x, y + 0.5D, z, 26, 7, tint);
				chunks(world, x, y + 0.5D, z, 9, 6, 0.15D);
			}
			if (down && age() > life - 0.09D && age() < life - 0.03D){
				EarthEffects.add(new ArcaneScenes.Shards(x, y + tall * 0.4D, z, tall * 0.25D, 22, 4, 0.12D * tall, 0.9D, PALE));
				puff(x, y + tall * 0.4D, z, 12, 4, tint);
			}
		}

		@Override
		void stones(Tessellator t, double[] cam){
			if (age() < lands - FALL / 20.0D) return;
			double sink = 0.28D * tall;
			for (int i = 0; i < 4; i++){
				// one with its point down, and three that broke out of the ground around it
				double s = i == 0 ? tall : tall * (0.34D + 0.16D * h(seed, i, 0)), k = i == 0 ? 1 : GuardianShapes.overshoot((age() - lands) / 0.16D);
				if (i > 0 && age() < lands) break;
				double a = i * 2.1D + h(seed, i, 1), r = i == 0 ? 0 : tall * 0.17D;
				double[] m = GuardianShapes.at(x + Math.cos(a) * r - cam[0], y + (i == 0 ? high() + tall - sink : -0.1D) - cam[1], z + Math.sin(a) * r - cam[2]);
				m = i == 0 ? GuardianShapes.turned(GuardianShapes.turned(m, 0, 180 + 9 * (h(seed, 0, 3) - 0.5D)), 1, seed & 63) : GuardianShapes.turned(GuardianShapes.turned(m, 1, -Math.toDegrees(a)), 2, -30);
				GuardianRock.spike(t, m, s * (i == 0 ? 0.17D : 0.13D), s * k, 0, ice(i), true);
				// its upper end is a crystal too, not a flat cut
				if (i == 0) GuardianRock.spike(t, GuardianShapes.turned(m, 0, 180), s * 0.17D, s * 0.30D, 0, ice(i), true);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double high = high();
			if (age() < lands - FALL / 20.0D || age() > lands + 0.15D) return;
			double cx = x - cam[0], cy = y + high + tall * 0.7D - cam[1], cz = z - cam[2];
			t.startDrawingQuads();
			for (int i = 0; i < 8; i++){
				double a = Math.PI * 2 * h(frame(), i, 0), r = 0.12D * tall + 0.4D * h(frame(), i, 1);
				GuardianDraw.colour(t, tint, 0.5D, 0.75D);
				GuardianDraw.line(t, new double[]{cx + Math.cos(a) * r, cy, cz + Math.sin(a) * r}, new double[]{cx + Math.cos(a) * r, cy + 7 + 6 * h(frame(), i, 2), cz + Math.sin(a) * r}, 0.09D, 0);
			}
			t.draw();
		}
	}

	// ---------------------------------------------------------------- the glacier

	/** Rings of ice as tall as houses that run to the edge of the place, and the green ways through each. */
	static final class Glacier extends EarthScenes.Scene {
		private final int every;
		private final double[] gaps;
		/** x, foot, z, how far, its angle, its height, a number of its own */
		private final List<double[]> teeth = new ArrayList<double[]>();

		Glacier(World world, int seed, double x, double y, double z, int every, double[] gaps, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.every = every;
			this.gaps = gaps;
			this.tint = tint;
			life = (goes(gaps.length - 1) + WinterRules.GLACIER_REACH / WinterRules.GLACIER_SPEED) / 20.0D + 1.0D;
			int n = 0;
			for (double r = 2.6D; r < WinterRules.GLACIER_REACH; r += 1.55D){
				int count = (int)(Math.PI * 2 * r / 1.7D);
				for (int i = 0; i < count; i++, n++){
					double a = Math.PI * 2 * (i + 0.6D * h(seed, n, 0)) / count, px = x + Math.cos(a) * r, pz = z + Math.sin(a) * r;
					teeth.add(new double[]{px, EarthShow.ground(world, px, y, pz, 4, 6), pz, r, a, 2.6D + 2.2D * h(seed, n, 1) + 0.06D * r, h(seed, n, 2)});
				}
			}
		}

		@Override
		boolean warns(){
			return true;
		}

		private int goes(int ring){
			return WinterRules.GLACIER_GO + ring * every;
		}

		private double front(int ring){
			return 1.5D + (age() * 20 - goes(ring)) * WinterRules.GLACIER_SPEED;
		}

		@Override
		void tick(World world){
			for (int ring = 0; ring < gaps.length; ring++){
				double f = front(ring);
				if (f < 1.5D || f > WinterRules.GLACIER_REACH) continue;
				for (int i = GuardianBits.many(12); i > 0; i--){
					double a = random() * Math.PI * 2;
					if (WinterRules.through(a, gaps[ring])) continue;
					GuardianBits.dust(x + Math.cos(a) * f, y + 0.5D + 3 * random(), z + Math.sin(a) * f, Math.cos(a) * 6, 2.0D, Math.sin(a) * 6, 0.9D, 1.0D, PALE);
				}
			}
		}

		@Override
		void stones(Tessellator t, double[] cam){
			for (int i = 0; i < teeth.size(); i++){
				double[] s = teeth.get(i);
				double k = 0;
				for (int ring = 0; ring < gaps.length; ring++){
					// it breaks out just before the front and sinks behind it
					double past = (front(ring) - s[3]) / WinterRules.GLACIER_SPEED + 1.5D;
					if (past <= 0 || past > 13 || age() * 20 < goes(ring) || WinterRules.through(s[4], gaps[ring])) continue;
					k = Math.max(k, past < 3.5D ? GuardianShapes.overshoot(past / 3.5D) : 1 - GuardianShapes.easeIn((past - 5) / 8));
				}
				if (k <= 0.03D) continue;
				double[] m = GuardianShapes.at(s[0] - cam[0], s[1] - 0.2D - s[5] * (1 - Math.min(1, k)) * 0.6D - cam[1], s[2] - cam[2]);
				m = GuardianShapes.turned(GuardianShapes.turned(m, 1, 90 - Math.toDegrees(s[4])), 0, 14 + 16 * s[6]);
				GuardianRock.spike(t, m, 0.42D + 0.09D * s[5], s[5] * Math.min(1.1D, k), 0, ice(i), true);
			}
		}

		/** The two ways through a ring, on the ground. */
		private void ways(Tessellator t, double[] cam, int ring, double alpha){
			for (int side = 0; side < 2; side++){
				double mid = gaps[ring] + side * Math.PI;
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int i = 0; i <= 12; i++){
					double a = mid + WinterRules.GLACIER_GAP * (i / 6.0D - 1), c = Math.cos(a), s = Math.sin(a), far = WinterRules.GLACIER_REACH;
					GuardianDraw.colour(t, AURORA, 0.1D, 0.75D * alpha);
					t.addVertex(x + c * 2.2D - cam[0], y + 0.07D - cam[1], z + s * 2.2D - cam[2]);
					GuardianDraw.colour(t, AURORA, 0.1D, 0.22D * alpha);
					t.addVertex(x + c * far - cam[0], y + 0.07D - cam[1], z + s * far - cam[2]);
				}
				t.draw();
				t.startDrawingQuads();
				GuardianDraw.colour(t, AURORA, 0.6D, 0.95D * alpha);
				for (int e = -1; e <= 1; e += 2){
					double a = mid + e * WinterRules.GLACIER_GAP, c = Math.cos(a), s = Math.sin(a);
					t.addVertex(x + c * 2.2D + s * 0.06D - cam[0], y + 0.08D - cam[1], z + s * 2.2D - c * 0.06D - cam[2]);
					t.addVertex(x + c * 2.2D - s * 0.06D - cam[0], y + 0.08D - cam[1], z + s * 2.2D + c * 0.06D - cam[2]);
					t.addVertex(x + c * 20 - s * 0.06D - cam[0], y + 0.08D - cam[1], z + s * 20 + c * 0.06D - cam[2]);
					t.addVertex(x + c * 20 + s * 0.06D - cam[0], y + 0.08D - cam[1], z + s * 20 - c * 0.06D - cam[2]);
				}
				t.draw();
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double now = age() * 20, cx = x - cam[0], cy = y + 0.05D - cam[1], cz = z - cam[2];
			for (int ring = 0; ring < gaps.length; ring++){
				double f = front(ring), from = ring == 0 ? 2 : goes(ring - 1) + 2;
				// the next ways are shown when the ring before has gone
				if (now > from && f < WinterRules.GLACIER_REACH) ways(t, cam, ring, GuardianShapes.clamp((now - from) / 6) * (f < 1.5D ? 1 : 1 - GuardianShapes.smooth((f - 12) / 8)));
				if (f < 1.5D || f > WinterRules.GLACIER_REACH) continue;
				double left = 1 - GuardianShapes.smooth((f - 15) / 5);
				GuardianDraw.ring(t, cx, cy, cz, f * 0.86D, f + 0.7D, tint, 0.4D, 0, 0.9D * left);
				// a curtain of light runs ahead of the ice, open where one can pass
				t.startDrawing(GL11.GL_QUADS);
				for (int i = 0; i < 72; i++){
					double a = Math.PI * 2 * i / 72, b = Math.PI * 2 * (i + 1) / 72, up = 2.6D + 2.6D * h(frame() + ring, i, 0);
					if (WinterRules.through((a + b) / 2, gaps[ring])) continue;
					GuardianDraw.colour(t, tint, 0.5D, 0.55D * left);
					t.addVertex(cx + Math.cos(a) * f, cy, cz + Math.sin(a) * f);
					t.addVertex(cx + Math.cos(b) * f, cy, cz + Math.sin(b) * f);
					GuardianDraw.colour(t, tint, 0, 0);
					t.addVertex(cx + Math.cos(b) * (f + 0.8D), cy + up, cz + Math.sin(b) * (f + 0.8D));
					t.addVertex(cx + Math.cos(a) * (f + 0.8D), cy + up, cz + Math.sin(a) * (f + 0.8D));
				}
				t.draw();
			}
		}
	}

	// ---------------------------------------------------------------- the moon of ice

	/** A moon of ice that forms over the place out of all the cold there is, and falls. */
	static final class Moon extends EarthScenes.Scene {
		final int boss;
		private final int seed;
		private double[] to;
		private double aimed = -1, ended = -1;
		private boolean broken;

		Moon(int boss, int seed, double x, double y, double z){
			this.boss = boss;
			this.seed = seed;
			this.x = x;
			this.y = y;
			this.z = z;
			tint = AURORA;
			life = WinterRules.MOON_END / 20.0D + 4;
		}

		@Override
		boolean warns(){
			return true;
		}

		void aim(double px, double py, double pz){
			to = new double[]{px, py, pz};
			aimed = age();
		}

		void end(World world, boolean broken){
			if (ended >= 0) return;
			double[] p = place();
			this.broken = broken;
			ended = age();
			life = ended + (broken ? 0.4D : 3.6D);
			EarthEffects.add(new ArcaneScenes.Shards(p[0], p[1], p[2], 4.5D, broken ? 220 : 160, broken ? 16 : 20, 0.9D, 2.2D, PALE));
			chunks(world, p[0], p[1], p[2], 60, broken ? 8 : 13, 0.42D);
			puff(p[0], p[1], p[2], 160, 18, AURORA);
		}

		private double[] place(){
			double tick = age() * 20, k = to == null ? 0 : GuardianShapes.smooth((age() - aimed) * 20 / 30.0D), fall = GuardianShapes.easeIn((tick - WinterRules.MOON_FALL) / (WinterRules.MOON_LAND - WinterRules.MOON_FALL));
			double[] g = to == null ? new double[]{x, y, z} : to;
			return new double[]{GuardianShapes.lerp(x, g[0], k), GuardianShapes.lerp(GuardianShapes.lerp(y, g[1], k) + WinterRules.MOON_HIGH, g[1] + 2.2D, ended >= 0 && !broken ? 1 : fall), GuardianShapes.lerp(z, g[2], k)};
		}

		private double size(){
			double k = GuardianShapes.smooth((age() * 20 - WinterRules.MOON_FORM) / 50.0D);
			return 5.2D * k * (1 + 0.02D * Math.sin(age() * 9));
		}

		@Override
		void tick(World world){
			if (ended >= 0) return;
			EntityWinterGuardian b = boss(boss);
			if (b == null || b.isDead || b.getHealth() <= 0){
				end(world, true);
				return;
			}
			double[] p = place();
			if (age() * 20 < WinterRules.MOON_FALL) for (int i = GuardianBits.many(16); i > 0; i--) GuardianBits.inward(p[0], p[1], p[2], 13, 0.6D, 0.13D, i % 3 == 0 ? GuardianDraw.WHITE : i % 3 == 1 ? STORM : AURORA);
			else for (int i = GuardianBits.many(14); i > 0; i--) GuardianBits.dust(p[0] + GuardianBits.jitter(4), p[1] + 3, p[2] + GuardianBits.jitter(4), GuardianBits.jitter(3), 7, GuardianBits.jitter(3), 0.9D, 1.8D, PALE);
		}

		/** Its shadow, where it will fall: small and dark at the end. */
		@Override
		void marks(Tessellator t, double[] cam){
			if (ended >= 0 || to == null) return;
			double k = GuardianShapes.clamp((age() * 20 - WinterRules.MOON_AIM) / (WinterRules.MOON_LAND - WinterRules.MOON_AIM)), r = GuardianShapes.lerp(15, 8, k);
			GuardianDraw.ring(t, to[0] - cam[0], to[1] + 0.03D - cam[1], to[2] - cam[2], 0, r, DEEP, 0, 0.25D + 0.5D * k * k, 0);
		}

		@Override
		void stones(Tessellator t, double[] cam){
			if (ended >= 0 && broken) return;
			double s = size(), sink = ended < 0 ? 0 : GuardianShapes.easeIn((age() - ended - 2.0D) / 1.6D);
			if (s < 0.1D || sink >= 1) return;
			double[] p = place(), m = GuardianShapes.at(p[0] - cam[0], p[1] - 8 * sink - cam[1], p[2] - cam[2]);
			m = GuardianShapes.turned(GuardianShapes.turned(m, 1, ended < 0 ? age() * 24 : ended * 24), 2, 14);
			// a heart of three great cubes, and spikes to every side
			for (int i = 0; i < 3; i++) GuardianRock.cube(t, GuardianShapes.turned(GuardianShapes.turned(m, 1, i * 30), 0, i * 45), s * 0.62D, s * 0.62D, s * 0.62D, ice(i), true);
			for (int i = 0; i < 30; i++){
				double up = 1 - 2 * (i + 0.5D) / 30, a = i * 2.39996D;
				double[] q = GuardianShapes.turned(GuardianShapes.turned(m, 1, Math.toDegrees(a)), 0, Math.toDegrees(Math.acos(up)));
				q = GuardianShapes.moved(q, 0, s * 0.45D, 0);
				GuardianRock.spike(t, q, s * 0.24D, s * (0.75D + 0.75D * h(seed, i, 0)), 0, ice(i), true);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			if (ended >= 0) return;
			double tick = age() * 20, s = size();
			double[] p = place(), c = {p[0] - cam[0], p[1] - cam[1], p[2] - cam[2]};
			// the seal it hangs from
			t.startDrawingQuads();
			for (int i = 0; i < 2; i++){
				GuardianDraw.colour(t, i == 0 ? AURORA : STORM, 0.3D, 0.8D);
				flake(t, new double[]{c[0], c[1] + (i == 0 ? 3 : -1), c[2]}, X, Z, 13 - 3 * i, age() * (i == 0 ? 0.4D : -0.6D), tick / 60, 1.2D, 5 + i);
			}
			t.draw();
			// the light it takes from the Guardian's hands
			EntityWinterGuardian b = boss(boss);
			if (b != null && tick < WinterRules.MOON_FALL && tick > 24){
				double[] q = at(b);
				t.startDrawingQuads();
				GuardianDraw.beam(t, new double[]{q[0] - cam[0], q[1] + 7 - cam[1], q[2] - cam[2]}, new double[]{c[0], c[1] - s, c[2]}, 0.35D, 0.9D, AURORA, 0.3D, 0.55D + 0.2D * Math.sin(age() * 20));
				t.draw();
			}
			if (tick < WinterRules.MOON_FALL) return;
			// it burns the air as it falls
			for (int i = 0; i < 3; i++) GuardianDraw.wall(t, c[0], c[1] - s * 0.9D, c[2], s * (1.0D + 0.12D * i), s * (1.7D + 0.3D * i), 12 + 4 * i, i == 0 ? GuardianDraw.WHITE : AURORA, 0.3D, 0.5D, frame() + i);
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			if (ended >= 0) return;
			double[] p = place();
			GuardianDraw.colour(t, AURORA, 0.3D, 0.55D);
			GuardianDraw.sprite(t, view, p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], size() * 3.2D, age() * 0.3D);
		}

		@Override
		double dark(){
			return ended >= 0 ? 0 : 0.6D * GuardianShapes.clamp(age() * 20 / 40);
		}
	}

	/** What the moon was made of rushes out over the ground, and leaves it white. */
	static final class Frostfall extends EarthScenes.Scene {
		private final double reach;

		Frostfall(double x, double y, double z, double reach){
			this.x = x;
			this.y = y;
			this.z = z;
			this.reach = reach;
			tint = AURORA;
			life = 3.4D;
		}

		@Override
		void tick(World world){
			double k = age() / 0.9D;
			if (k < 1) for (int i = GuardianBits.many(26); i > 0; i--){
				double a = random() * Math.PI * 2, r = 2 + reach * GuardianShapes.easeOut(k);
				GuardianBits.dust(x + Math.cos(a) * r, y + 0.4D + 2.5D * random() * (1 - k), z + Math.sin(a) * r, Math.cos(a) * 9 * (1 - k), 1.2D, Math.sin(a) * 9 * (1 - k), 1.3D, 1.5D, PALE);
			}
			for (int i = GuardianBits.many(3); i > 0; i--){
				double a = random() * Math.PI * 2, r = reach * Math.sqrt(random());
				GuardianBits.mote(x + Math.cos(a) * r, y + 3 + 5 * random(), z + Math.sin(a) * r, GuardianBits.jitter(0.5D), -1.6D, GuardianBits.jitter(0.5D), 1.8D, 0.06D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double left = 1 - GuardianShapes.smooth((age() - 1.2D) / 2.2D);
			GuardianDraw.ring(t, x - cam[0], y + 0.045D - cam[1], z - cam[2], 0, reach * GuardianShapes.easeOut(age() / 0.8D), PALE, 0.6D, 0.6D * left, 0.2D * left);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double cx = x - cam[0], cy = y + 0.1D - cam[1], cz = z - cam[2];
			for (int i = 0; i < 4; i++){
				double q = (age() - i * 0.10D) / 0.85D;
				if (q <= 0 || q >= 1) continue;
				double r = reach * GuardianShapes.easeOut(q);
				GuardianDraw.wall(t, cx, cy, cz, r, r * 0.94D, (i == 0 ? 11 : 6) * (1 - q * 0.7D), i % 2 == 0 ? tint : STORM, 0.3D, 0.55D * (1 - q), frame() + i);
				GuardianDraw.ring(t, cx, cy, cz, r * 0.88D, r, tint, 0.6D, 0, 0.9D * (1 - q));
			}
		}
	}

	// ---------------------------------------------------------------- its hands before a blow

	/** Cold runs together in its hands before they fall, and light stays behind where they pass. With a reach, where they will fall is on the ground. */
	static final class Hands extends EarthScenes.Scene {
		final int boss;
		private final double until, reach;
		/** For each hand: when, x, y, z. */
		private final List<List<double[]>> ways = new ArrayList<List<double[]>>();
		private final BossActions move;

		Hands(int boss, double x, double y, double z, double until, double reach, float[] tint){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.until = until;
			this.reach = reach;
			this.tint = tint;
			life = 7;
			for (int i = 0; i < 2; i++) ways.add(new ArrayList<double[]>());
			EntityWinterGuardian b = boss(boss);
			move = b == null ? null : b.getCurrentAction();
		}

		@Override
		boolean warns(){
			return reach > 0;
		}

		@Override
		void tick(World world){
			EntityWinterGuardian b = boss(boss);
			if (b == null || b.isDead || b.getHealth() <= 0 || age() > until + 0.3D && b.getCurrentAction() != move){
				life = -1;
				return;
			}
			if (age() > until) return;
			for (int side = 0; side < 2; side++){
				double[] h = WinterBody.hand(b, side);
				if (h == null) continue;
				double big = b.isTitan() ? 1.5D : 1;
				for (int i = GuardianBits.many(5); i > 0; i--) GuardianBits.inward(h[0], h[1], h[2], 2.8D * big, 0.32D, 0.06D * big, i % 2 == 0 ? GuardianDraw.WHITE : tint);
				GuardianBits.dust(h[0] + GuardianBits.jitter(0.5D), h[1], h[2] + GuardianBits.jitter(0.5D), 0, -1.2D, 0, 0.7D, 0.4D * big, PALE);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			EntityWinterGuardian b = boss(boss);
			if (b == null) return;
			double now = age(), k = now / until, big = b.isTitan() ? 1.5D : 1;
			for (int side = 0; side < 2; side++){
				List<double[]> way = ways.get(side);
				double[] h = WinterBody.hand(b, side);
				if (h != null && (way.isEmpty() || now - way.get(way.size() - 1)[0] > 0.008D)) way.add(new double[]{now, h[0], h[1], h[2]});
				while (!way.isEmpty() && now - way.get(0)[0] > 0.22D) way.remove(0);
				if (h != null && k < 1){
					t.startDrawingQuads();
					GuardianDraw.colour(t, tint, 0.45D, 0.9D * GuardianShapes.clamp(k * 3));
					flake(t, new double[]{h[0] - cam[0], h[1] - cam[1], h[2] - cam[2]}, view[0], view[1], (0.5D + 0.9D * k) * big, (side == 0 ? 1 : -1) * now * 5, k * 1.4D, 1.6D, 2 + side);
					t.draw();
				}
				if (way.size() < 3) continue;
				double[] a = way.get(0), z = way.get(way.size() - 1);
				double fast = Math.sqrt((a[1] - z[1]) * (a[1] - z[1]) + (a[2] - z[2]) * (a[2] - z[2]) + (a[3] - z[3]) * (a[3] - z[3])) / Math.max(0.05D, z[0] - a[0]), show = GuardianShapes.clamp((fast - 9 * big) / (9 * big));
				if (show <= 0.02D) continue;
				for (int layer = 0; layer < 2; layer++){
					t.startDrawing(GL11.GL_TRIANGLE_STRIP);
					for (int i = 0; i < way.size(); i++){
						double[] p = way.get(i), q = way.get(Math.min(way.size() - 1, i + 1)), o = way.get(Math.max(0, i - 1));
						double[] at = {p[1] - cam[0], p[2] - cam[1], p[3] - cam[2]}, side1 = GuardianShapes.unit(GuardianShapes.cross(new double[]{q[1] - o[1], q[2] - o[2], q[3] - o[3]}, at));
						double f = i / (way.size() - 1.0D), w = (layer == 0 ? 0.55D : 0.16D) * big * f;
						GuardianDraw.colour(t, tint, layer == 0 ? 0.15D : 1, (layer == 0 ? 0.6D : 0.9D) * f * show);
						t.addVertex(at[0] + side1[0] * w, at[1] + side1[1] * w, at[2] + side1[2] * w);
						t.addVertex(at[0] - side1[0] * w, at[1] - side1[1] * w, at[2] - side1[2] * w);
					}
					t.draw();
				}
			}
			if (reach <= 0 || k >= 1.05D) return;
			// it turns with whom it aims at, so this does too
			double[] p = at(b);
			double yaw = Math.toRadians(b.prevBodyYaw + net.minecraft.util.MathHelper.wrapAngleTo180_float(b.bodyYaw - b.prevBodyYaw) * ArcaneEffects.partial), cx = p[0] - Math.sin(yaw) * 1.8D - cam[0], cy = p[1] + 0.06D - cam[1], cz = p[2] + Math.cos(yaw) * 1.8D - cam[2], on = GuardianShapes.clamp(k * 5);
			GuardianDraw.ring(t, cx, cy, cz, 0, reach * GuardianShapes.clamp(k), GuardianDraw.DANGER, 0, 0.12D * on, 0.4D * on);
			GuardianDraw.ring(t, cx, cy + 0.01D, cz, reach * 0.95D, reach, GuardianDraw.DANGER, 0.4D, 0.9D * on, 0.9D * on);
			t.startDrawingQuads();
			GuardianDraw.colour(t, GuardianDraw.DANGER, 0.3D, 0.8D * on);
			flake(t, new double[]{cx, cy + 0.01D, cz}, X, Z, reach * 0.92D, now * 0.8D, k * 1.3D, 1.3D, 7);
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			EntityWinterGuardian b = boss(boss);
			double k = age() / until;
			if (b == null || k > 1.25D) return;
			for (int side = 0; side < 2; side++){
				double[] h = WinterBody.hand(b, side);
				if (h == null) continue;
				double s = (k < 1 ? 0.6D + 1.6D * k * k : 2.2D * (1.25D - k) / 0.25D) * (b.isTitan() ? 1.5D : 1);
				GuardianDraw.colour(t, tint, 0.5D, 0.8D);
				GuardianDraw.sprite(t, view, h[0] - cam[0], h[1] - cam[1], h[2] - cam[2], s, age() * 2);
			}
		}
	}

	/** Blocks of ice as tall as the titan break out around it as its heart wakes, a pillar of light over it; then they fly apart. */
	static final class Throne extends EarthScenes.Scene {
		private static final double STAYS = 1.7D;
		private final World world;
		private final int seed;
		private boolean apart;

		Throne(World world, int seed, double x, double y, double z){
			this.world = world;
			this.seed = seed;
			this.x = x;
			this.y = y;
			this.z = z;
			tint = AURORA;
			life = STAYS + 0.3D;
		}

		private double[] tooth(int i){
			double a = Math.PI * 2 * (i + 0.5D * h(seed, i, 0)) / 13, r = 7.4D + 1.8D * h(seed, i, 1);
			return new double[]{x + Math.cos(a) * r, z + Math.sin(a) * r, a, 4.2D + 3.4D * h(seed, i, 2)};
		}

		@Override
		void tick(World world){
			if (apart || age() < STAYS) return;
			apart = true;
			for (int i = 0; i < 13; i++){
				double[] s = tooth(i);
				EarthEffects.add(new ArcaneScenes.Shards(s[0], y + s[3] * 0.4D, s[1], s[3] * 0.22D, 12, 6, 0.42D, 1.0D, PALE));
				puff(s[0], y + 1.5D, s[1], 8, 5, tint);
			}
		}

		@Override
		void stones(Tessellator t, double[] cam){
			if (apart) return;
			for (int i = 0; i < 13; i++){
				double[] s = tooth(i);
				double k = GuardianShapes.overshoot((age() - 0.03D * (i % 4)) / 0.22D);
				if (age() < 0.03D * (i % 4) + 0.01D) continue;
				double[] m = GuardianShapes.at(s[0] - cam[0], y - 0.3D - cam[1], s[1] - cam[2]);
				m = GuardianShapes.turned(GuardianShapes.turned(m, 1, 90 - Math.toDegrees(s[2])), 0, 20 + 12 * h(seed, i, 3));
				GuardianRock.spike(t, m, 0.5D + 0.05D * s[3], s[3] * k, 0, ice(i), true);
				GuardianRock.spike(t, GuardianShapes.turned(GuardianShapes.moved(m, 0.7D, 0, 0), 2, -16), 0.42D, s[3] * 0.5D * k, 0, ice(i + 1), true);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / 1.5D;
			if (k >= 1) return;
			double cx = x - cam[0], cy = y - cam[1], cz = z - cam[2], w = 2.6D * GuardianShapes.easeOut(k * 6) * (1 - GuardianShapes.easeIn(k));
			t.startDrawingQuads();
			GuardianDraw.beam(t, new double[]{cx, cy, cz}, new double[]{cx, cy + 46, cz}, w, w * 1.6D, tint, 0.1D, 0.45D * (1 - k));
			GuardianDraw.beam(t, new double[]{cx, cy, cz}, new double[]{cx, cy + 46, cz}, w * 0.35D, w * 0.6D, GuardianDraw.WHITE, 1, 0.55D * (1 - k));
			t.draw();
			for (int i = 0; i < 4; i++){
				// flakes that climb it
				double up = 4 + 30 * GuardianShapes.easeOut(k * 1.3D - i * 0.08D);
				t.startDrawingQuads();
				GuardianDraw.colour(t, i % 2 == 0 ? tint : STORM, 0.4D, 0.9D * (1 - k));
				flake(t, new double[]{cx, cy + up - i * 3, cz}, X, Z, 3 + 5 * k + i, age() * (i % 2 == 0 ? 2 : -2), 1, 1.4D, 4 + i);
				t.draw();
			}
		}
	}

	// ---------------------------------------------------------------- the fists of the titan

	/** A fist as large as a house comes down out of the clouds, stays a moment in the ground, and flies apart. */
	static final class TitanFist extends EarthScenes.Scene {
		private static final double FALL = 0.36D, STAYS = 0.75D, S = 1.5D;
		private final int seed, side;
		private final double lands;
		private boolean apart;

		TitanFist(int seed, double x, double y, double z, double lands, int side, float[] tint){
			this.seed = seed;
			this.x = x;
			this.y = y;
			this.z = z;
			this.lands = lands;
			this.side = side;
			this.tint = tint;
			life = lands + STAYS + 0.2D;
		}

		@Override
		boolean warns(){
			return true;
		}

		private double high(){
			double k = (lands - age()) / FALL;
			return k <= 0 ? 0 : 30 * Math.min(1, k);
		}

		@Override
		void tick(World world){
			if (apart || age() < lands + STAYS) return;
			apart = true;
			EarthEffects.add(new ArcaneScenes.Shards(x, y + 3, z, 2.4D, 60, 9, 0.55D, 1.2D, PALE));
			chunks(world, x, y + 3, z, 16, 7, 0.3D);
			puff(x, y + 3, z, 40, 8, tint);
		}

		@Override
		void stones(Tessellator t, double[] cam){
			if (apart || age() < lands - FALL) return;
			double way = side == 0 ? 1 : -1;
			double[] m = GuardianShapes.at(x - cam[0], y + high() - 0.4D - cam[1], z - cam[2]);
			m = GuardianShapes.turned(GuardianShapes.turned(m, 1, seed % 360), 0, 7 * way);
			// four fingers closed under the palm, the thumb across them, and an arm of ice above
			for (int i = 0; i < 4; i++) GuardianRock.cube(t, GuardianShapes.moved(m, (i - 1.5D) * 0.98D * S, 0.75D * S, -0.45D * S), 0.46D * S, (0.74D + 0.06D * (i % 2)) * S, 0.95D * S, ice(1), true);
			GuardianRock.cube(t, GuardianShapes.turned(GuardianShapes.moved(m, way * 1.25D * S, 1.0D * S, -1.55D * S), 2, 24 * way), 1.05D * S, 0.42D * S, 0.4D * S, ice(1), true);
			GuardianRock.cube(t, GuardianShapes.moved(m, 0, 2.2D * S, 0), 2.0D * S, 0.95D * S, 1.35D * S, ice(3), true);
			GuardianRock.cube(t, GuardianShapes.moved(m, 0, 3.5D * S, 0), 1.35D * S, 0.5D * S, 1.1D * S, ice(1), true);
			GuardianRock.cube(t, GuardianShapes.moved(m, 0, 5.1D * S, 0), 1.6D * S, 1.3D * S, 1.35D * S, ice(3), true);
			for (int i = 0; i < 7; i++){
				double a = i * Math.PI * 2 / 7;
				double[] q = GuardianShapes.moved(m, Math.cos(a) * 1.1D * S, 6.0D * S, Math.sin(a) * 0.95D * S);
				GuardianRock.spike(t, GuardianShapes.turned(GuardianShapes.turned(q, 1, -Math.toDegrees(a)), 2, -14), 0.55D * S, (1.8D + 1.4D * h(seed, i, 0)) * S, 0, ice(i), true);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			// the gate in the sky it comes out of
			double open = GuardianShapes.easeOut(age() / (lands - FALL)) * (1 - GuardianShapes.easeIn((age() - lands) / 0.4D));
			if (open > 0.02D){
				t.startDrawingQuads();
				for (int i = 0; i < 2; i++){
					GuardianDraw.colour(t, i == 0 ? tint : STORM, 0.35D, 0.85D * open);
					flake(t, new double[]{x - cam[0], y + 27 + 1.5D * i - cam[1], z - cam[2]}, X, Z, (8.5D - 2.5D * i) * open, age() * (i == 0 ? 1.6D : -2.2D), 1, 1.5D, 4 + i);
				}
				t.draw();
			}
			if (age() < lands - FALL || age() > lands + 0.1D) return;
			double cx = x - cam[0], cy = y + high() - cam[1], cz = z - cam[2];
			GuardianDraw.wall(t, cx, cy, cz, 2.6D * S, 3.3D * S, 14, tint, 0.4D, 0.7D, frame());
			t.startDrawingQuads();
			for (int i = 0; i < 18; i++){
				double a = Math.PI * 2 * h(frame(), i, 0), r = 3.2D + 1.6D * h(frame(), i, 1);
				GuardianDraw.colour(t, tint, 0.5D, 0.8D);
				GuardianDraw.line(t, new double[]{cx + Math.cos(a) * r, cy + 1, cz + Math.sin(a) * r}, new double[]{cx + Math.cos(a) * r, cy + 16 + 9 * h(frame(), i, 2), cz + Math.sin(a) * r}, 0.14D, 0);
			}
			t.draw();
		}
	}

	// ---------------------------------------------------------------- absolute zero

	/** All warmth goes to it, the flake on the ground grows arm by arm, and when it is whole everything that it can see freezes. */
	static final class Zero extends EarthScenes.Scene {
		static final double SIZE = 18.0D;
		final int boss;
		private final double turn;
		/** When it ended, and whether it froze everything or was broken. */
		private double ended = -1;
		private boolean broken;

		Zero(int boss, double x, double y, double z, double turn, float[] tint){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.turn = turn;
			this.tint = tint;
			life = WinterRules.ZERO_END / 20.0D + 1.0D;
		}

		@Override
		boolean warns(){
			return true;
		}

		void end(boolean broken){
			if (ended >= 0) return;
			this.broken = broken;
			ended = age();
			life = ended + (broken ? 0.5D : 2.6D);
			if (broken) for (int i = 0; i < 4; i++){
				double[] p = WinterRules.pillar(x, z, turn, i);
				EarthEffects.add(new ArcaneScenes.Shards(p[0], y + 1.5D, p[1], 0.8D, 16, 4, 0.3D, 0.9D, PALE));
			}
		}

		private double grown(){
			return GuardianShapes.clamp(age() * 20 / WinterRules.ZERO_FREEZE);
		}

		private double alpha(){
			return ended < 0 ? 1 : 1 - GuardianShapes.smooth((age() - ended) / (life - ended));
		}

		@Override
		void tick(World world){
			if (ended >= 0) return;
			EntityWinterGuardian b = boss(boss);
			if (b == null || b.isDead || b.getHealth() <= 0){
				life = -1;
				return;
			}
			double k = grown();
			for (int i = GuardianBits.many((int)(4 + 10 * k)); i > 0; i--) GuardianBits.inward(b.posX, b.posY + 4.6D, b.posZ, 5 + 12 * k, 0.55D, 0.06D, i % 3 == 0 ? GuardianDraw.WHITE : i % 3 == 1 ? tint : AURORA);
			for (int i = GuardianBits.many(3); i > 0; i--){
				double a = random() * Math.PI * 2, r = SIZE * Math.sqrt(random());
				GuardianBits.mote(x + Math.cos(a) * r, y + 0.2D, z + Math.sin(a) * r, 0, 1.6D, 0, 1.3D, 0.06D, PALE);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			seal(t, cam, x, y, z, SIZE, turn + 0.2D, grown(), tint, 0.85D * alpha(), true, 6);
			if (ended < 0 || broken) return;
			// all of the ground is white with frost
			double k = GuardianShapes.easeOut((age() - ended) / 0.45D);
			GuardianDraw.ring(t, x - cam[0], y + 0.045D - cam[1], z - cam[2], 0, 23 * k, PALE, 0.6D, 0.75D * alpha(), 0.35D * alpha());
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double a = alpha(), k = grown();
			seal(t, cam, x, y, z, SIZE, turn + 0.2D, k, tint, a, false, 6);
			EntityWinterGuardian b = boss(boss);
			if (ended < 0){
				// what each pillar hides from the cold: the only green on the ground
				if (b != null && age() * 20 > WinterRules.ZERO_PILLARS + 4) for (int i = 0; i < 4; i++){
					double[] p = WinterRules.pillar(x, z, turn, i);
					double dx = p[0] - b.posX, dz = p[1] - b.posZ, d = Math.max(0.1D, Math.hypot(dx, dz)), w = WinterRules.PILLAR_HALF + 0.2D;
					dx /= d;
					dz /= d;
					t.startDrawing(GL11.GL_TRIANGLE_STRIP);
					for (int j = 0; j < 2; j++){
						double far = j == 0 ? 0.6D : 7.5D;
						GuardianDraw.colour(t, AURORA, 0.1D, j == 0 ? 0.70D + 0.2D * Math.sin(age() * 7) : 0);
						t.addVertex(p[0] + dx * far - dz * w - cam[0], y + 0.07D - cam[1], p[1] + dz * far + dx * w - cam[2]);
						t.addVertex(p[0] + dx * far + dz * w - cam[0], y + 0.07D - cam[1], p[1] + dz * far - dx * w - cam[2]);
					}
					t.draw();
				}
				// the cold closes in on it, ring after ring
				for (int i = 0; i < 4; i++){
					double q = (age() * 0.9D + i / 4.0D) % 1.0D, r = SIZE * (1 - q) + 0.6D;
					GuardianDraw.ring(t, x - cam[0], y + 0.06D - cam[1], z - cam[2], r * 0.94D, r, tint, 0.3D, 0, 0.55D * Math.sin(Math.PI * q));
				}
				if (b != null){
					double[] p = at(b);
					t.startDrawingQuads();
					GuardianDraw.colour(t, tint, 0.35D, 0.9D * GuardianShapes.clamp(k * 3));
					flake(t, new double[]{p[0] - cam[0], p[1] + 6.6D - cam[1], p[2] - cam[2]}, view[0], view[1], 1.2D + 2.6D * k, age() * (0.4D + 1.6D * k), k * 1.3D, 1.3D, 6);
					t.draw();
				}
				return;
			}
			double since = age() - ended;
			if (broken || since > 0.9D) return;
			// a dome of cold passes over everything
			for (int i = 0; i < 3; i++){
				double q = (since - i * 0.09D) / 0.6D;
				if (q <= 0 || q >= 1) continue;
				double r = 24 * GuardianShapes.easeOut(q), cx = x - cam[0], cy = y + 0.1D - cam[1], cz = z - cam[2];
				GuardianDraw.wall(t, cx, cy, cz, r, r * 0.86D, 9 * (1 - q * 0.6D), tint, 0.5D, 0.8D * (1 - q), frame() + i);
				GuardianDraw.ring(t, cx, cy, cz, r * 0.85D, r, GuardianDraw.WHITE, 1, 0, 1 - q);
			}
		}

		@Override
		double dark(){
			return ended >= 0 ? 0 : 0.25D + 0.7D * grown();
		}
	}

	/** Someone in a block of ice. */
	static final class Encased extends EarthScenes.Scene {
		private final int who;

		Encased(int who, double x, double y, double z, double ticks, float[] tint){
			this.who = who;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			life = ticks / 20.0D;
		}

		private double[][] box(double[] cam, double grow){
			Entity e = Minecraft.getMinecraft().theWorld.getEntityByID(who);
			if (e == null) return null;
			double[] p = e == Minecraft.getMinecraft().thePlayer ? new double[]{e.posX, e.boundingBox.minY, e.posZ} : at(e);
			double w = e.width / 2 + 0.35D + grow, k = GuardianShapes.overshoot(age() / 0.12D);
			return new double[][]{{p[0] - w - cam[0], p[1] - 0.05D - cam[1], p[2] - w - cam[2]}, {p[0] + w - cam[0], p[1] + (e.height + 0.35D + grow) * k - cam[1], p[2] + w - cam[2]}};
		}

		private static void sides(Tessellator t, double[][] b){
			for (int f = 0; f < 6; f++) for (int c = 0; c < 4; c++){
				int[] q = GuardianModel.CORNERS[f][c];
				t.addVertex(b[q[0] < 0 ? 0 : 1][0], b[q[1] < 0 ? 0 : 1][1], b[q[2] < 0 ? 0 : 1][2]);
			}
		}

		@Override
		void tick(World world){
			if (age() < life - 0.07D) return;
			Entity e = world.getEntityByID(who);
			double[] p = e == null ? new double[]{x, y, z} : new double[]{e.posX, e.boundingBox.minY, e.posZ};
			life = -1;
			EarthEffects.add(new ArcaneScenes.Shards(p[0], p[1] + 1, p[2], 0.8D, 46, 9, 0.30D, 1.0D, PALE));
			chunks(world, p[0], p[1] + 1, p[2], 14, 6, 0.16D);
			puff(p[0], p[1] + 1, p[2], 24, 7, tint);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double[][] b = box(cam, 0);
			if (b == null) return;
			t.startDrawingQuads();
			t.setColorRGBA_F(0.45F, 0.78F, 0.95F, 0.42F);
			sides(t, b);
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double[][] b = box(cam, 0.01D);
			if (b == null) return;
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.7D, 0.9D);
			// its twelve edges, and planes of light across it
			for (int axis = 0; axis < 3; axis++) for (int i = 0; i < 4; i++){
				double[] p = new double[3], q = new double[3];
				for (int a = 0, bit = 0; a < 3; a++){
					if (a == axis) continue;
					p[a] = q[a] = b[i >> bit++ & 1][a];
				}
				p[axis] = b[0][axis];
				q[axis] = b[1][axis];
				GuardianDraw.line(t, p, q, 0.035D, 0.035D);
			}
			t.draw();
		}
	}

	// ---------------------------------------------------------------- its ice melts, and cracks

	/** Steam and water where its shell was. */
	static final class Melt extends EarthScenes.Scene {
		private final int boss;

		Melt(int boss, double x, double y, double z){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			tint = HEAT;
			life = WinterRules.THAW / 20.0D;
		}

		@Override
		void tick(World world){
			EntityWinterGuardian b = boss(boss);
			if (b == null || !b.isSoft() && age() > 0.5D){
				life = -1;
				return;
			}
			// as long as it is soft it steams, and drips
			double big = b.isTitan() ? 1.5D : 1;
			for (int i = GuardianBits.many(age() < 0.6D ? 9 : 3); i > 0; i--)
				GuardianBits.dust(b.posX + GuardianBits.jitter(1.6D * big), b.posY + (1.4D + 3 * random()) * big, b.posZ + GuardianBits.jitter(1.6D * big), GuardianBits.jitter(0.8D), 2.6D, GuardianBits.jitter(0.8D), 1.2D, 0.55D * big, GuardianDraw.WHITE);
			for (int i = GuardianBits.many(6); i > 0; i--)
				GuardianBits.streak(b.posX + GuardianBits.jitter(1.7D * big), b.posY + (1.2D + 2.6D * random()) * big, b.posZ + GuardianBits.jitter(1.7D * big), 0, -4.5D, 0, 0.45D, 0.05D, i % 3 == 0 ? GuardianDraw.WHITE : FROST);
			for (int i = GuardianBits.many(2); i > 0; i--)
				GuardianBits.mote(b.posX + GuardianBits.jitter(1.8D * big), b.posY + 0.3D, b.posZ + GuardianBits.jitter(1.8D * big), GuardianBits.jitter(0.6D), 2.4D, GuardianBits.jitter(0.6D), 1.1D, 0.06D, HEAT);
			x = b.posX;
			z = b.posZ;
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / 0.7D, warm = Math.min(1, age() * 3) * Math.min(1, (life - age()) * 1.5D);
			// what is warm lies around its foot, and pulses faster as the cold comes back
			if (warm > 0.01D) GuardianDraw.ring(t, x - cam[0], y - 2.33D - cam[1], z - cam[2], 0.4D, 3.0D + 0.25D * Math.sin(age() * (4 + 1.2D * age())), tint, 0.1D, 0.5D * warm, 0);
			if (k >= 1) return;
			GuardianDraw.wall(t, x - cam[0], y - 2.3D - cam[1], z - cam[2], 1.6D + 2 * k, 1.2D + 3 * k, 6, tint, 0.2D, 0.8D * (1 - k), frame());
		}
	}

	// ---------------------------------------------------------------- the blizzard

	/** The second phase: snow that never stops, and the northern lights over the place of the fight. */
	static final class Storm extends EarthScenes.Scene {
		private static final double REACH = 19.0D, HIGH = 13.0D;
		final int boss;
		/** When its Guardian was gone. */
		private double over = -1;

		Storm(int boss, double x, double y, double z){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			tint = STORM;
			life = 1.0E6D;
		}

		private double on(){
			double in = GuardianShapes.smooth(age() / 2.5D);
			return over < 0 ? in : in * (1 - GuardianShapes.smooth((age() - over) / 4.0D));
		}

		@Override
		void tick(World world){
			EntityWinterGuardian b = boss(boss);
			if (over < 0 && (b == null || b.isDead || b.getDyingTicks() >= WinterRules.DIE_BURST)){
				over = age();
				life = over + 4.0D;
			}
			if (b == null || over >= 0) return;
			if (b.getArena().isOpen()) return;
			// with no arena it goes where the Guardian goes
			x += (b.posX - x) * 0.05D;
			z += (b.posZ - z) * 0.05D;
		}

		/** Each flake runs its own way around and down, and again. */
		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double on = on(), age = age();
			if (on <= 0.01D) return;
			int n = GuardianBits.many(260);
			t.startDrawingQuads();
			for (int i = 0; i < n; i++){
				double fall = (h(3, i, 0) + age * (0.16D + 0.12D * h(3, i, 1))) % 1.0D, r = REACH * Math.sqrt(h(3, i, 2)), a = h(3, i, 3) * Math.PI * 2 + age * (0.35D + 1.4D / (1.0D + r * 0.22D)), s = 0.028D + 0.045D * h(3, i, 4);
				double[] p = {x + Math.cos(a) * r - cam[0], y + HIGH * (1 - fall) - cam[1], z + Math.sin(a) * r - cam[2]};
				double close = p[0] * p[0] + p[1] * p[1] + p[2] * p[2];
				// none in the very eye of whoever looks
				if (close < 6) continue;
				GuardianDraw.colour(t, tint, 0.85D, 0.9D * on * Math.min(1, fall * 8) * Math.min(1, (close - 6) / 10));
				if (i % 4 == 0) GuardianDraw.line(t, p, new double[]{p[0] + Math.sin(a) * 0.9D, p[1] + 0.35D, p[2] - Math.cos(a) * 0.9D}, s * 0.8D, 0);
				else {
					t.addVertex(p[0] - view[0][0] * s, p[1] - view[0][1] * s, p[2] - view[0][2] * s);
					t.addVertex(p[0] - view[1][0] * s, p[1] - view[1][1] * s, p[2] - view[1][2] * s);
					t.addVertex(p[0] + view[0][0] * s, p[1] + view[0][1] * s, p[2] + view[0][2] * s);
					t.addVertex(p[0] + view[1][0] * s, p[1] + view[1][1] * s, p[2] + view[1][2] * s);
				}
			}
			t.draw();
			if (!AMCore.config.NoGFX()) curtains(t, cam, on, age);
		}

		private void curtains(Tessellator t, double[] cam, double on, double age){
			for (int c = 0; c < 3; c++){
				int n = 64;
				double r = REACH * (0.92D + 0.16D * c), low = HIGH - 2.5D + 1.6D * c;
				for (int layer = 0; layer < 2; layer++){
					t.startDrawing(GL11.GL_TRIANGLE_STRIP);
					for (int i = 0; i <= n; i++){
						double k = i / (double)n, a = c * 2.2D + k * 3.6D + 0.06D * age, fold = Math.sin(k * 17 + age * 0.7D + c) * 0.9D + Math.sin(k * 41 - age * 1.1D) * 0.35D;
						double ray = 0.45D + 0.55D * Math.pow(0.5D + 0.5D * Math.sin(k * 63 + age * 1.7D + Math.sin(k * 19 - age)), 2), edge = Math.sin(Math.PI * k), px = x + Math.cos(a) * (r + fold) - cam[0], pz = z + Math.sin(a) * (r + fold) - cam[2], foot = y + low + 0.8D * Math.sin(k * 9 + age * 0.5D) - cam[1], tall = (layer == 0 ? 7.5D : 2.2D) * (0.6D + 0.4D * ray);
						GuardianDraw.colour(t, AURORA, layer * 0.5D, (layer == 0 ? 0.50D : 0.7D) * ray * edge * on);
						t.addVertex(px, foot, pz);
						GuardianDraw.colour(t, layer == 0 ? STORM : AURORA, 0, 0);
						t.addVertex(px + Math.cos(a) * 1.4D, foot + tall, pz + Math.sin(a) * 1.4D);
					}
					t.draw();
				}
			}
		}
	}

	// ---------------------------------------------------------------- dying

	/** The ice takes it whole, everything is still, light breaks out, and what is left is snow. */
	static final class Death extends EarthScenes.Scene {
		private final int seed;
		private final float[] own;
		private boolean burst;

		Death(int seed, double x, double y, double z, float[] own){
			this.seed = seed;
			this.x = x;
			this.y = y;
			this.z = z;
			this.own = own;
			tint = PALE;
			life = WinterRules.DIE_BURST / 20.0D + 6.0D;
		}

		private double since(){
			return age() - WinterRules.DIE_BURST / 20.0D;
		}

		@Override
		void tick(World world){
			double tick = age() * 20;
			if (tick < WinterRules.DIE_BURST){
				if (tick > 8 && tick < WinterRules.DIE_STILL + 6) for (int i = GuardianBits.many(6); i > 0; i--) GuardianBits.inward(x, y + 2.6D, z, 6, 0.45D, 0.06D, i % 2 == 0 ? GuardianDraw.WHITE : own);
				if (tick > 78) for (int i = GuardianBits.many(9); i > 0; i--) GuardianBits.inward(x, y + 2.8D, z, 9, 0.4D, 0.08D, i % 2 == 0 ? GuardianDraw.WHITE : AURORA);
				return;
			}
			if (!burst){
				burst = true;
				EarthEffects.add(new EarthScenes.Shout(x, y + 2.8D, z, own, 1.4D));
				EarthEffects.add(new EarthScenes.Blow(x, y, z, 1.25D, own));
				EarthEffects.add(new ArcaneScenes.Shards(x, y + 2.6D, z, 1.4D, 160, 13, 0.55D, 2.2D, PALE));
				for (int i = 0; i < 8; i++){
					double a = Math.PI * 2 * i / 8;
					EarthEffects.add(new Road(world, seed + i, x, y, z, Math.cos(a), Math.sin(a), own));
				}
				chunks(world, x, y + 2.6D, z, 50, 9, 0.30D);
				puff(x, y + 2.6D, z, 150, 13, AURORA);
				GuardianScreen.hit(x, y + 2.8D, z, 1.1D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 48), PALE);
			}
			for (int i = GuardianBits.many(3); i > 0; i--) GuardianBits.mote(x + GuardianBits.jitter(10), y + 7 + GuardianBits.jitter(2), z + GuardianBits.jitter(10), GuardianBits.jitter(0.6D), -2.6D, GuardianBits.jitter(0.6D), 2.6D, 0.06D, i % 3 == 0 ? AURORA : GuardianDraw.WHITE);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			seal(t, cam, x, y, z, 7.5D, 0.3D, age() * 20 / WinterRules.DIE_BURST, own, 1 - GuardianShapes.smooth((since() - 3) / 3), true, 4);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double tick = age() * 20, cx = x - cam[0], cy = y + 2.8D - cam[1], cz = z - cam[2];
			seal(t, cam, x, y, z, 7.5D, 0.3D, tick / WinterRules.DIE_BURST, own, 1 - GuardianShapes.smooth((since() - 3) / 3), false, 4);
			if (tick < WinterRules.DIE_BURST){
				t.startDrawingQuads();
				for (int i = 0; i < 14; i++){
					double k = GuardianShapes.easeOut((tick - WinterRules.DIE_STILL - 14 - i * 2.6D) / 5.0D) * (1 - GuardianShapes.easeIn((tick - 88) / 8.0D));
					if (k <= 0) continue;
					double a = h(seed, i, 0) * Math.PI * 2, up = Math.asin(1.6D * h(seed, i, 1) - 0.6D), far = (8 + 10 * h(seed, i, 2)) * k;
					double[] d = {Math.cos(a) * Math.cos(up), Math.sin(up), Math.sin(a) * Math.cos(up)}, from = {cx + d[0] * 0.3D, cy + d[1] * 0.3D, cz + d[2] * 0.3D}, to = {cx + d[0] * far, cy + d[1] * far, cz + d[2] * far};
					GuardianDraw.beam(t, from, to, 0.06D, 0.8D * k, i % 3 == 0 ? AURORA : own, 0.1D, 0.8D);
					GuardianDraw.beam(t, from, to, 0.04D, 0.22D * k, PALE, 0.8D, 0.95D);
				}
				t.draw();
				return;
			}
			// one great snowflake stays in the air, and goes as snow does
			double s = since(), grown = GuardianShapes.easeOut(s / 0.6D), left = 1 - GuardianShapes.smooth((s - 2.6D) / 2.4D);
			t.startDrawingQuads();
			for (int i = 0; i < 3; i++){
				GuardianDraw.colour(t, i == 0 ? own : i == 1 ? AURORA : GuardianDraw.WHITE, i == 2 ? 1 : 0.2D, (i == 2 ? 0.95D : 0.5D) * left);
				flake(t, new double[]{cx, cy + 1.6D + 0.5D * s, cz}, view[0], view[1], (i == 1 ? 6.4D : 5.6D) * grown, s * (i == 1 ? -0.15D : 0.22D), grown, i == 0 ? 2.6D : 1.0D, i == 1 ? 9 : 4);
			}
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double s = since();
			if (s < 0 || s > 5) return;
			GuardianDraw.colour(t, own, 0.6D, 0.9D * (1 - s / 5));
			GuardianDraw.sprite(t, view, x - cam[0], y + 4.4D + 0.5D * s - cam[1], z - cam[2], 3.2D + 7 * Math.max(0, 1 - s * 3), s * 0.4D);
		}

		@Override
		double dark(){
			double tick = age() * 20;
			return tick < WinterRules.DIE_BURST ? 0.85D * GuardianShapes.clamp((tick - 14) / 30.0D) : 0;
		}
	}
}

package am2.client.guardian;

import am2.armor.fire.FireHelm;
import am2.armor.fire.FireHelmRules;
import am2.bosses.BossActions;
import am2.bosses.EntityFireGuardian;
import am2.bosses.earth.EarthShow;
import am2.bosses.fire.FireRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** Each thing the Fire Guardian does to the ground and the air, as a picture that knows its own age. */
final class FireScenes {
	private FireScenes(){}

	private static double h(long seed, int a, int b){
		return GuardianShapes.hash(seed, a, b);
	}

	private static double random(){
		return GuardianBits.RANDOM.nextDouble();
	}

	static EntityFireGuardian boss(int id){
		World world = Minecraft.getMinecraft().theWorld;
		Entity e = world == null ? null : world.getEntityByID(id);
		return e instanceof EntityFireGuardian && !e.isDead ? (EntityFireGuardian)e : null;
	}

	private static boolean doing(int id, BossActions action){
		EntityFireGuardian b = boss(id);
		return b != null && b.getHealth() > 0 && b.getCurrentAction() == action;
	}

	/** Where someone is in this frame. */
	private static double[] at(Entity b){
		float p = FireEffects.partial;
		return new double[]{b.lastTickPosX + (b.posX - b.lastTickPosX) * p, b.lastTickPosY + (b.posY - b.lastTickPosY) * p, b.lastTickPosZ + (b.posZ - b.lastTickPosZ) * p};
	}

	/** Hot rock: what flies out of his fires. */
	private static GuardianRock.Look rock(boolean lava){
		GuardianRock.Look look = new GuardianRock.Look();
		look.block = lava ? Blocks.netherrack : Blocks.coal_block;
		return look;
	}

	private abstract static class Fire extends EarthScenes.Scene {
		final int hue;
		final float[][] ink;

		Fire(int hue){
			this.hue = hue;
			ink = FireInk.of(hue);
			tint = FireInk.light(hue);
		}

		double tick(){
			return age() * 20;
		}
	}

	/** Sparks that rise from somewhere. */
	private static void sparks(double x, double y, double z, double wide, int count, double up, float[] tint){
		for (int i = GuardianBits.many(count); i > 0; i--) GuardianBits.mote(x + GuardianBits.jitter(wide), y + 0.2D, z + GuardianBits.jitter(wide), GuardianBits.jitter(0.8D), up * (0.5D + random()), GuardianBits.jitter(0.8D), 1.2D, 0.05D, i % 3 == 0 ? GuardianDraw.GOLD : tint);
	}

	/** Flat rings and a star of lines: the seal of a forge. Seen from the camera at 0; a and b are the plane it is in. */
	private static void seal(Tessellator t, double x, double y, double z, double[] a, double[] b, double size, double turn, float[] tint, double white, double alpha){
		if (size <= 0.02D || alpha <= 0.01D) return;
		GuardianDraw.colour(t, tint, white, alpha);
		loop(t, x, y, z, a, b, size, Math.min(0.14D, size * 0.045D), 56, 0);
		loop(t, x, y, z, a, b, size * 0.86D, Math.min(0.07D, size * 0.02D), 56, 0);
		loop(t, x, y, z, a, b, size * 0.40D, Math.min(0.09D, size * 0.03D), 32, 0);
		for (int s = 0; s < 2; s++) loop(t, x, y, z, a, b, size * 0.86D, Math.min(0.08D, size * 0.025D), 3, turn + s * Math.PI);
		for (int i = 0; i < 6; i++){
			// small flames where the points meet the ring
			double q = turn + i * Math.PI / 3;
			double[][] p = {{q - 0.09D, 1.0D}, {q + 0.09D, 1.0D}, {q + 0.02D, 1.13D}, {q - 0.02D, 1.13D}};
			for (double[] k : p){
				double c = Math.cos(k[0]) * k[1] * size, s = Math.sin(k[0]) * k[1] * size;
				t.addVertex(x + a[0] * c + b[0] * s, y + a[1] * c + b[1] * s, z + a[2] * c + b[2] * s);
			}
		}
	}

	/** A closed line of n sides. In an open batch of quads. */
	private static void loop(Tessellator t, double x, double y, double z, double[] a, double[] b, double r, double half, int n, double turn){
		for (int i = 0; i < n; i++){
			double p = turn + Math.PI * 2 * i / n, q = turn + Math.PI * 2 * (i + 1) / n;
			for (int j = 0; j < 4; j++){
				double at = j == 0 || j == 3 ? p : q, far = r + (j < 2 ? -half : half), c = Math.cos(at) * far, s = Math.sin(at) * far;
				t.addVertex(x + a[0] * c + b[0] * s, y + a[1] * c + b[1] * s, z + a[2] * c + b[2] * s);
			}
		}
	}

	private static final double[] X = {1, 0, 0}, Z = {0, 0, 1};

	// ---------------------------------------------------------------- appearing

	/** A seal burns into the ground, the ground melts, and black rock comes up out of it and becomes him. */
	static final class Rise extends Fire {
		private final int boss, seed;

		Rise(int boss, int seed, double x, double y, double z){
			super(0);
			this.boss = boss;
			this.seed = seed;
			this.x = x;
			this.y = y;
			this.z = z;
			life = FireRules.RISE_END / 20.0D + 0.5D;
		}

		@Override
		boolean warns(){
			return true;
		}

		private double fade(){
			return 1 - GuardianShapes.smooth((tick() - FireRules.RISE_BURST - 8) / 16.0D);
		}

		@Override
		void tick(World world){
			double tick = tick();
			if (tick > FireRules.RISE_BURST) return;
			sparks(x, y, z, 4.8D, 6, 4, tint);
			if ((int)tick % 9 == 0) for (int i = GuardianBits.many(5); i > 0; i--) GuardianBits.chip(world, rock(i % 2 == 0), x + GuardianBits.jitter(2), y + 0.2D, z + GuardianBits.jitter(2), GuardianBits.jitter(4), 5 + 5 * random(), GuardianBits.jitter(4), 1.4D, 0.12D);
			if (tick > FireRules.RISE_BURST - 22) for (int i = GuardianBits.many(9); i > 0; i--) GuardianBits.inward(x, y + 3.8D, z, 10, 0.32D, 0.07D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double tick = tick(), f = fade();
			if (f <= 0) return;
			// a pool of melted ground, with a shore that boils
			double r = 4.6D * GuardianShapes.overshoot(tick / 18.0D) * f;
			pool(t, x - cam[0], y + 0.04D - cam[1], z - cam[2], r, ink, 1, seed);
			FireInk fire = new FireInk();
			for (int i = 0; i < 24; i++){
				double a = Math.PI * 2 * i / 24 + 0.3D * h(seed, i, 1), tall = (0.8D + 1.5D * GuardianShapes.clamp((tick - 20) / 50.0D)) * f;
				fire.lick(x + Math.cos(a) * r - cam[0], y - cam[1], z + Math.sin(a) * r - cam[2], 0.42D, tall * GuardianShapes.clamp(tick / 14.0D), i);
			}
			fire.draw(t, ink, 1);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double tick = tick(), f = fade();
			if (f <= 0) return;
			t.startDrawingQuads();
			seal(t, x - cam[0], y + 0.07D - cam[1], z - cam[2], X, Z, 7.0D * GuardianShapes.overshoot(tick / 16.0D), age() * 0.8D, tint, 0.3D, 0.9D * f);
			seal(t, x - cam[0], y + 0.09D - cam[1], z - cam[2], X, Z, 9.4D * GuardianShapes.overshoot((tick - 14) / 16.0D), -age() * 0.5D, tint, 0.0D, 0.5D * f);
			t.draw();
			GuardianDraw.wall(t, x - cam[0], y + 0.05D - cam[1], z - cam[2], 7.0D, 7.3D, 2.2D + 4.5D * GuardianShapes.clamp((tick - 50) / 36.0D), tint, 0.1D, 0.45D * f, FireInk.frame());
		}

		@Override
		double dark(){
			return 0.72D * fade() * GuardianShapes.clamp(tick() / 12.0D);
		}
	}

	/** Ground that melted: flat rounds, one inside of another, that boil. */
	private static void pool(Tessellator t, double x, double y, double z, double r, float[][] ink, double alpha, long seed){
		if (r < 0.05D || FireInk.melt(t, x, y, z, r, ink, alpha, seed)) return;
		double now = GuardianDraw.now();
		for (int layer = 0; layer < 4; layer++){
			double q = r * (1.06D - 0.16D * layer - (layer == 3 ? 0.18D : 0));
			t.startDrawing(GL11.GL_TRIANGLE_FAN);
			GuardianDraw.colour(t, ink[layer], 0, alpha);
			t.addVertex(x, y + layer * 0.006D, z);
			for (int i = 0; i <= 30; i++){
				double a = Math.PI * 2 * i / 30, w = q * (1 + 0.09D * Math.sin(a * 5 + seed % 7 + now * 1.7D + layer) + 0.06D * Math.sin(a * 9 - now * 2.3D));
				t.addVertex(x + Math.cos(a) * w, y + layer * 0.006D, z - Math.sin(a) * w);
			}
			t.draw();
		}
	}

	/** Fire that opens like a flower: the burst of anything of his. */
	static final class Bloom extends Fire {
		private final double power;
		private final int seed = GuardianBits.RANDOM.nextInt(1000);

		Bloom(double x, double y, double z, double power, int hue){
			super(hue);
			this.x = x;
			this.y = y;
			this.z = z;
			this.power = power;
			life = 0.45D + 0.35D * power;
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = age() / life, out = GuardianShapes.easeOut(k * 1.3D);
			FireInk fire = new FireInk();
			int n = 7 + (int)(13 * power);
			for (int i = 0; i < n; i++){
				double a = Math.PI * 2 * h(seed, i, 1), up = 0.1D + 1.2D * h(seed, i, 2), far = (0.4D + 3.4D * power) * out * (0.35D + 0.65D * h(seed, i, 3)), late = 0.25D * h(seed, i, 4);
				fire.puff(x + Math.cos(a) * Math.cos(up) * far - cam[0], y + 0.2D + Math.sin(up) * far * 1.15D - cam[1], z + Math.sin(a) * Math.cos(up) * far - cam[2], (0.45D + 1.35D * power) * (0.6D + 0.6D * h(seed, i, 5)) * (0.5D + 0.5D * out) * (1 - 0.5D * k * k), k * 1.15D - late * 0.5D, seed + i);
			}
			fire.draw(t, ink, 1);
		}
	}

	// ---------------------------------------------------------------- fires

	/** The wheel of little fires behind him, each one with a face of its own to wait with. */
	static final class Wheel extends Fire {
		private final int boss, count;
		private final double start;

		Wheel(int boss, int count, int hue){
			super(hue);
			this.boss = boss;
			this.count = count;
			EntityFireGuardian b = boss(boss);
			start = 2;
			life = (FireRules.leaves(count) + 2) / 20.0D;
			if (b != null){
				x = b.posX;
				y = b.posY;
				z = b.posZ;
			}
		}

		@Override
		boolean warns(){
			return true;
		}

		private double shown(int i){
			double tick = tick() + start;
			return tick >= FireRules.leaves(i) ? 0 : GuardianShapes.overshoot((tick - 3 - i * 1.4D) / 6.0D);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			EntityFireGuardian b = boss(boss);
			if (b == null || !doing(boss, BossActions.VOLLEY)) return;
			double[] me = at(b);
			FireInk fire = new FireInk();
			for (int i = 0; i < count; i++){
				double k = shown(i), ready = GuardianShapes.clamp((tick() + start - FireRules.leaves(i) + 5) / 5.0D);
				if (k <= 0) continue;
				double[] p = FireRules.bolt(i, count, me[0], me[1] + 0.12D * Math.sin(age() * 5 + i), me[2], b.bodyYaw);
				fire.puff(p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], (0.74D + 0.30D * ready) * k, 0, i);
				fire.lick(p[0] - cam[0], p[1] + 0.05D - cam[1], p[2] - cam[2], 0.74D * k, (2.3D + 1.1D * ready) * k, i * 3 + 1);
				fire.lick(p[0] - cam[0], p[1] + 0.05D - cam[1], p[2] - cam[2], 0.42D * k, 1.7D * k, i * 3 + 2);
			}
			fire.draw(t, ink, 1);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			EntityFireGuardian b = boss(boss);
			if (b == null || !doing(boss, BossActions.VOLLEY)) return;
			double[] me = at(b);
			double yaw = Math.toRadians(b.bodyYaw), k = GuardianShapes.overshoot(tick() / 8.0D) * (1 - GuardianShapes.smooth((tick() - FireRules.leaves(count - 1)) / 5.0D));
			t.startDrawingQuads();
			seal(t, me[0] + Math.sin(yaw) * 1.35D - cam[0], me[1] + 3.6D - cam[1], me[2] - Math.cos(yaw) * 1.35D - cam[2], new double[]{Math.cos(yaw), 0, Math.sin(yaw)}, new double[]{0, 1, 0}, 4.3D * k, age() * 1.5D, tint, 0.2D, 0.75D);
			t.draw();
		}
	}

	/** A fire on its way. */
	static final class Bolt extends Fire {
		private final double[] from, to, d;
		private final double fly, length;

		Bolt(double[] from, double[] to, double ticks, int hue){
			super(hue);
			this.from = from;
			this.to = to;
			fly = Math.max(0.05D, ticks / 20.0D);
			life = fly;
			double[] v = {to[0] - from[0], to[1] - from[1], to[2] - from[2]};
			length = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
			d = GuardianShapes.unit(v);
			x = from[0];
			y = from[1];
			z = from[2];
		}

		/** The server says that a fire burst there: whether it was this one. */
		boolean ended(double px, double py, double pz){
			double gone = age() / fly * length, along = (px - from[0]) * d[0] + (py - from[1]) * d[1] + (pz - from[2]) * d[2], off = Math.hypot(Math.hypot(px - from[0] - d[0] * along, py - from[1] - d[1] * along), pz - from[2] - d[2] * along);
			if (off > 1.5D || Math.abs(along - gone) > 7) return false;
			life = 0;
			return true;
		}

		@Override
		boolean warns(){
			return true;
		}

		private double[] point(double gone){
			return new double[]{from[0] + d[0] * gone, from[1] + d[1] * gone, from[2] + d[2] * gone};
		}

		@Override
		void tick(World world){
			double[] p = point(age() / fly * length);
			x = p[0];
			y = p[1];
			z = p[2];
			sparks(x, y - 0.2D, z, 0.25D, 3, 1, tint);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double gone = age() / fly * length;
			double[] p = point(gone), c = {p[0] - cam[0], p[1] - cam[1], p[2] - cam[2]}, back = {-d[0], -d[1], -d[2]}, side = GuardianShapes.unit(GuardianShapes.cross(back, c));
			FireInk fire = new FireInk();
			fire.puff(c[0], c[1], c[2], 0.80D, 0, 3);
			for (int i = 0; i < 4; i++) fire.flame(c[0] + side[0] * (i - 1.5D) * 0.3D, c[1] + side[1] * (i - 1.5D) * 0.3D, c[2] + side[2] * (i - 1.5D) * 0.3D, side, back, 0.52D, Math.min(gone + 0.5D, 2.6D + 2.6D * FireInk.flick(i, 1)), (FireInk.flick(i, 2) - 0.5D) * 0.9D);
			fire.draw(t, ink, 1);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double gone = age() / fly * length;
			double[] a = point(Math.max(0, gone - 7)), b = point(gone);
			t.startDrawingQuads();
			GuardianDraw.beam(t, new double[]{b[0] - cam[0], b[1] - cam[1], b[2] - cam[2]}, new double[]{a[0] - cam[0], a[1] - cam[1], a[2] - cam[2]}, 0.8D, 0.05D, tint, 0.1D, 0.5D);
			t.draw();
		}
	}

	// ---------------------------------------------------------------- claws

	/** Three claws through the air, one drawing after another. */
	static final class Claw extends Fire {
		private final double yaw;
		private final int which;

		Claw(double x, double y, double z, double yaw, int which, int hue){
			super(hue);
			this.x = x;
			this.y = y;
			this.z = z;
			this.yaw = Math.toRadians(yaw);
			this.which = which;
			life = 0.34D;
		}

		@Override
		void tick(World world){
			if (age() > 0.12D) return;
			double fx = -Math.sin(yaw), fz = Math.cos(yaw);
			for (int i = GuardianBits.many(12); i > 0; i--) GuardianBits.streak(x + fx * 4.0D + GuardianBits.jitter(2.4D), y + 1.4D + 2.6D * random(), z + fz * 4.0D + GuardianBits.jitter(2.4D), fx * 9 + GuardianBits.jitter(7), GuardianBits.jitter(5), fz * 9 + GuardianBits.jitter(7), 0.4D, 0.06D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = age() / life, sweep = GuardianShapes.easeOut(k * 2.6D), left = 1 - GuardianShapes.easeIn(k);
			double fx = -Math.sin(yaw), fz = Math.cos(yaw), rx = -fz, rz = fx;
			double tilt = which == 0 ? 0.45D : which == 1 ? -0.45D : Math.PI / 2;
			// in the plane of the blow: ahead, and across
			double[] a = {fx, 0, fz}, b = {rx * Math.cos(tilt), Math.sin(tilt), rz * Math.cos(tilt)};
			for (int i = -1; i <= 1; i++){
				double off = i * 0.95D, from = -1.5D, to = from + 3.0D * sweep, r = (which == 2 ? 6.7D : 6.0D) + (i == 0 ? 0.5D : 0);
				double[] n = GuardianShapes.cross(a, b);
				double px = x + n[0] * off - cam[0], py = y + (which == 2 ? 2.4D : 2.7D) + n[1] * off - cam[1], pz = z + n[2] * off - cam[2];
				if (which == 1) FireInk.crescent(t, px, py, pz, a, new double[]{-b[0], -b[1], -b[2]}, from, to, r, 1.5D * left, ink, 1);
				else FireInk.crescent(t, px, py, pz, a, which == 2 ? new double[]{0, -1, 0} : b, from, to, r, (which == 2 ? 1.9D : 1.5D) * left, ink, 1);
			}
		}
	}

	/** The last claw left his hand: an upright crescent of fire that runs over the ground and leaves it burning. */
	static final class Crescent extends Fire {
		private final double dx, dz, reach, fly;
		private final double[] ground;

		Crescent(World world, double x, double y, double z, double dx, double dz, double reach, int hue){
			super(hue);
			this.x = x;
			this.y = y;
			this.z = z;
			this.dx = dx;
			this.dz = dz;
			this.reach = reach;
			fly = reach / FireRules.CRESCENT_SPEED / 20.0D;
			life = fly + 0.9D;
			ground = new double[Math.max(2, (int)Math.ceil(reach) + 2)];
			for (int i = 0; i < ground.length; i++) ground[i] = EarthShow.ground(world, x + dx * i, y, z + dz * i, 3, 4);
		}

		@Override
		boolean warns(){
			return true;
		}

		private double foot(double g){
			return ground[(int)Math.max(0, Math.min(ground.length - 1, Math.round(g)))];
		}

		@Override
		void tick(World world){
			double g = age() / fly * reach;
			if (g < reach) for (int i = GuardianBits.many(5); i > 0; i--) GuardianBits.streak(x + dx * g, foot(g) + 0.2D, z + dz * g, -dz * GuardianBits.jitter(7), 2 + 5 * random(), dx * GuardianBits.jitter(7), 0.4D, 0.05D, tint);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double g = Math.min(reach, age() / fly * reach);
			FireInk fire = new FireInk();
			// the trail it leaves
			List<double[]> seam = new ArrayList<double[]>();
			int own = (int)Math.abs(x * 7 + z * 13 + dx * 50) % 1000;
			for (double i = 0; i <= g; i += 0.5D){
				double since = age() - i / reach * fly, k = 1 - since / 0.9D;
				if (k <= 0) continue;
				int n = own + (int)(i * 2);
				seam.add(new double[]{x + dx * i - cam[0], foot(i) - cam[1], z + dz * i - cam[2], 0.95D * k, n});
				// tall right behind it, low where it has been long ago
				double off = (h(n, 1, 7) - 0.5D) * 2.2D, fresh = GuardianShapes.clamp(1 - since / 0.25D);
				fire.lick(x + dx * i - dz * off - cam[0], foot(i) - cam[1], z + dz * i + dx * off - cam[2], (0.42D + 0.30D * fresh) * k, (1.7D + 2.4D * fresh) * k, n);
			}
			FireInk.seam(t, seam, ink, 1);
			fire.draw(t, ink, 1);
			if (age() > fly) return;
			double k = Math.min(1, age() / 0.1D), px = x + dx * g, pz = z + dz * g, py = foot(g) + 2.4D;
			double[] up = {0, 1, 0}, ahead = {dx, 0, dz};
			for (int i = -1; i <= 1; i++) FireInk.crescent(t, px - dz * i * 1.1D - dx * (2.5D + 0.8D * Math.abs(i)) - cam[0], py - cam[1], pz + dx * i * 1.1D - dz * (2.5D + 0.8D * Math.abs(i)) - cam[2], ahead, up, -1.25D, 1.25D, 3.9D - 0.5D * Math.abs(i), 1.5D * k, ink, 1);
		}
	}

	// ---------------------------------------------------------------- breath

	/** What he breathes: a river of fire made of puffs, that turns with his head. */
	static final class Breath extends Fire {
		final int boss;
		private double[] mouth, dir;
		private boolean burns, over;
		private double heard, ended = -1;
		private final List<double[]> puffs = new ArrayList<double[]>();

		Breath(int boss, double x, double y, double z, int hue){
			super(hue);
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			life = FireRules.BREATH_END / 20.0D + 1.0D;
			heard = GuardianDraw.now();
		}

		@Override
		boolean warns(){
			return true;
		}

		void at(double[] v){
			mouth = new double[]{v[0], v[1], v[2]};
			dir = new double[]{v[3], v[4], v[5]};
			if (!burns && v[6] > 0) FireSounds.during(boss, BossActions.LONG_CASTING, "breath", 5.0F);
			burns = v[6] > 0;
			heard = GuardianDraw.now();
		}

		void end(){
			over = true;
			ended = age();
		}

		@Override
		void tick(World world){
			if (mouth == null || over) return;
			if (GuardianDraw.now() - heard > 0.35D || !doing(boss, BossActions.LONG_CASTING)){
				over = true;
				return;
			}
			x = mouth[0];
			y = mouth[1] - 2;
			z = mouth[2];
			if (!burns){
				for (int i = GuardianBits.many(8); i > 0; i--) GuardianBits.inward(mouth[0], mouth[1], mouth[2], 7, 0.3D, 0.07D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
				return;
			}
			double[][] s = ArcaneScenes.across(dir);
			for (int i = 0; i < Math.max(2, GuardianBits.many(9)) && puffs.size() < 260; i++){
				double a = random() * Math.PI * 2, r = Math.tan(Math.toRadians(19)) * Math.sqrt(random()), p = Math.cos(a) * r, q = Math.sin(a) * r;
				double[] d = GuardianShapes.unit(new double[]{dir[0] + s[0][0] * p + s[1][0] * q, dir[1] + s[0][1] * p + s[1][1] * q, dir[2] + s[0][2] * p + s[1][2] * q});
				// where it would meet a block it stops
				double far = FireRules.BREATH_LENGTH * (0.75D + 0.35D * random());
				net.minecraft.util.MovingObjectPosition hit = world.rayTraceBlocks(net.minecraft.util.Vec3.createVectorHelper(mouth[0], mouth[1], mouth[2]), net.minecraft.util.Vec3.createVectorHelper(mouth[0] + d[0] * far, mouth[1] + d[1] * far, mouth[2] + d[2] * far));
				if (hit != null) far = Math.max(0.5D, Math.sqrt(hit.hitVec.squareDistanceTo(mouth[0], mouth[1], mouth[2])) - 0.2D);
				puffs.add(new double[]{mouth[0], mouth[1], mouth[2], d[0], d[1], d[2], far, age() - random() * 0.05D, 0.85D + 0.8D * random(), GuardianBits.RANDOM.nextInt(900)});
			}
			if (GuardianBits.many(3) > 0) sparks(mouth[0] + dir[0] * 11, mouth[1] + dir[1] * 11, mouth[2] + dir[2] * 11, 3, 4, 3, tint);
		}

		private static final double LASTS = 0.72D;

		@Override
		void marks(Tessellator t, double[] cam){
			FireInk fire = new FireInk();
			double age = age();
			for (int i = puffs.size() - 1; i >= 0; i--){
				double[] p = puffs.get(i);
				double k = (age - p[7]) / LASTS;
				if (k >= 1){
					puffs.remove(i);
					continue;
				}
				double g = p[6] * GuardianShapes.easeOut(k * 0.95D) * 1.02D, rise = 0.9D * k * k;
				fire.puff(p[0] + p[3] * g - cam[0], p[1] + p[4] * g + rise - cam[1], p[2] + p[5] * g - cam[2], p[8] * (0.32D + 1.35D * Math.min(1, k * 1.5D)), k * k * 0.95D, (long)p[9]);
			}
			if (mouth != null && burns && !over){
				double[] c = {mouth[0] - cam[0], mouth[1] - cam[1], mouth[2] - cam[2]}, side = GuardianShapes.unit(GuardianShapes.cross(dir, c));
				// the jet itself: long tongues that leave his throat, and tongues that lick out of its sides
				for (int i = 0; i < 7; i++) fire.flame(c[0] + side[0] * (i - 3) * 0.16D, c[1] + side[1] * (i - 3) * 0.16D, c[2] + side[2] * (i - 3) * 0.16D, side, GuardianShapes.unit(new double[]{dir[0] + side[0] * (i - 3) * 0.10D, dir[1] + side[1] * (i - 3) * 0.10D, dir[2] + side[2] * (i - 3) * 0.10D}), 1.0D, 9 + 8 * FireInk.flick(i, 1), (FireInk.flick(i, 2) - 0.5D) * 2.0D);
				for (int i = 0; i < 12; i++){
					double g = (i / 12.0D + age() * 2.2D) % 1.0D, far = 2 + (FireRules.BREATH_LENGTH - 4) * g, wide = 0.3D + far * 0.30D, s = i % 2 == 0 ? 1 : -1;
					double[] go = GuardianShapes.unit(new double[]{dir[0] + side[0] * s * 0.55D, dir[1] + side[1] * s * 0.55D + 0.10D, dir[2] + side[2] * s * 0.55D}), across = GuardianShapes.unit(GuardianShapes.cross(go, c));
					fire.flame(c[0] + dir[0] * far + side[0] * s * wide, c[1] + dir[1] * far + side[1] * s * wide, c[2] + dir[2] * far + side[2] * s * wide, across, go, 0.35D + 0.7D * g, (1.6D + 2.6D * g) * (0.7D + 0.6D * FireInk.flick(i, 3)), 0.5D * s);
				}
			}
			fire.draw(t, ink, 1);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			if (mouth == null || over || !burns) return;
			double[] c = {mouth[0] - cam[0], mouth[1] - cam[1], mouth[2] - cam[2]}, e = {c[0] + dir[0] * (FireRules.BREATH_LENGTH - 1), c[1] + dir[1] * (FireRules.BREATH_LENGTH - 1), c[2] + dir[2] * (FireRules.BREATH_LENGTH - 1)};
			t.startDrawingQuads();
			GuardianDraw.beam(t, c, e, 0.45D, 7.6D, tint, 0.05D, 0.16D);
			// rings of pressure that open along it
			double[][] s = ArcaneScenes.across(dir);
			if (!FireSheet.ready()) for (int i = 0; i < 5; i++){
				double g = (i / 5.0D + age() * 1.7D) % 1.0D, far = FireRules.BREATH_LENGTH * g, wide = 0.9D + far * 0.42D;
				GuardianDraw.colour(t, tint, 0.55D, 0.75D * (1 - g) * Math.min(1, g * 6));
				loop(t, c[0] + dir[0] * far, c[1] + dir[1] * far, c[2] + dir[2] * far, s[0], s[1], wide, 0.10D + 0.12D * g, 32, 0);
			}
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			if (mouth == null || over) return;
			double k = burns ? 2.6D : 0.6D + 2.0D * GuardianShapes.clamp(tick() / FireRules.BREATH_FIRE);
			GuardianDraw.colour(t, tint, 0.5D, 0.8D);
			GuardianDraw.sprite(t, view, mouth[0] - cam[0], mouth[1] - cam[1], mouth[2] - cam[2], k * (0.9D + 0.2D * FireInk.flick(1, 1)), 0);
		}

		@Override
		double dark(){
			return over ? 0 : 0.35D * GuardianShapes.clamp(tick() / 16.0D);
		}
	}

	// ---------------------------------------------------------------- dive

	/** He goes up as a comet, comes down as one, and then something burning swims under the ground. */
	static final class Dive extends Fire {
		final int boss;
		private final double[] from, to;
		private final List<double[]> path = new ArrayList<double[]>();
		private World world;
		private double out = -1;

		Dive(int boss, double[] from, double[] to, int hue){
			super(hue);
			this.boss = boss;
			this.from = from;
			this.to = to;
			x = to[0];
			y = to[1];
			z = to[2];
			life = 8;
		}

		@Override
		boolean warns(){
			return true;
		}

		/** Where his heart is on the way up and down. */
		private double comet(int axis, double tick){
			return GuardianShapes.lerp(from[axis], to[axis], FireRules.diveAlong(tick)) + (axis == 1 ? 2.8D + FireRules.diveHeight(tick) : 0);
		}

		/** Ticks of the move, that began before this did. */
		private double move(){
			return tick() + FireRules.DIVE_UP;
		}

		/** He is out again. */
		void ended(){
			if (out < 0){
				out = age();
				life = out + 2.4D;
			}
		}

		@Override
		void tick(World world){
			this.world = world;
			double q = move();
			if (q < FireRules.DIVE_IN) sparks(GuardianShapes.lerp(from[0], to[0], FireRules.diveAlong(q)), from[1] + FireRules.diveHeight(q) + 1, GuardianShapes.lerp(from[2], to[2], FireRules.diveAlong(q)), 1.4D, 9, -2, tint);
			if (out >= 0 || q < FireRules.DIVE_IN) return;
			EntityFireGuardian b = boss(boss);
			if (b == null || b.getHealth() <= 0 || b.getCurrentAction() != BossActions.SPINNING){
				ended();
				return;
			}
			x = b.posX;
			y = b.posY;
			z = b.posZ;
			if (path.isEmpty() || Math.hypot(path.get(path.size() - 1)[0] - x, path.get(path.size() - 1)[2] - z) > 0.55D) path.add(new double[]{x, EarthShow.ground(world, x, y, z, 2, 3), z, age()});
			for (int i = GuardianBits.many(3); i > 0; i--) GuardianBits.chip(world, GuardianRock.ground(world, x, y, z), x + GuardianBits.jitter(0.7D), y + 0.3D, z + GuardianBits.jitter(0.7D), GuardianBits.jitter(3), 3 + 4 * random(), GuardianBits.jitter(3), 0.9D, 0.10D);
			if (q > FireRules.DIVE_STOP) for (int i = GuardianBits.many(9); i > 0; i--) GuardianBits.inward(x, y + 0.3D, z, 4.5D, 0.3D, 0.07D, tint);
		}

		@Override
		void stones(Tessellator t, double[] cam){
			EntityFireGuardian b = boss(boss);
			if (world == null || out >= 0 || b == null || move() < FireRules.DIVE_IN) return;
			// the ground heaves over him
			double[] p = at(b);
			double shake = GuardianShapes.clamp((move() - FireRules.DIVE_STOP) / 14.0D), g = EarthShow.ground(world, p[0], p[1], p[2], 2, 3);
			GuardianRock.Look look = GuardianRock.ground(world, p[0], g, p[2]);
			for (int i = 0; i < 9; i++){
				double a = Math.PI * 2 * i / 8, r = i == 8 ? 0 : 1.7D + 0.6D * shake, high = (i == 8 ? 0.80D : 0.40D) + 0.10D * FireInk.flick(i, 1) + 0.25D * shake * FireInk.flick(i, 2);
				double[] m = GuardianShapes.at(p[0] + Math.cos(a) * r - cam[0], g + high - 0.25D - cam[1], p[2] + Math.sin(a) * r - cam[2]);
				m = GuardianShapes.turned(GuardianShapes.turned(m, 1, -Math.toDegrees(a)), 2, i == 8 ? 0 : -28);
				GuardianRock.cube(t, m, 0.86D, 0.80D, 0.80D, look, true);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double q = move();
			FireInk fire = new FireInk();
			if (q < FireRules.DIVE_IN + 6){
				// the comet's tail, along where he has been
				for (double s = Math.max(FireRules.DIVE_UP, q - 9); s < Math.min(q, FireRules.DIVE_IN); s += 0.7D){
					double k = 1 - (q - s) / 9.0D, along = FireRules.diveAlong(s);
					double off = (h((long)(s * 10), 1, 1) - 0.5D) * 1.6D;
					fire.puff(comet(0, s) + off - cam[0], comet(1, s) - cam[1], comet(2, s) - off - cam[2], (0.9D + 1.2D * h((long)(s * 10), 2, 1)) * k, 0.75D * (1 - k), (long)(s * 10));
				}
				// and the flames that stream from him, against the way he goes
				double now = Math.min(q, FireRules.DIVE_IN - 0.5D), over = 1 - GuardianShapes.clamp((q - FireRules.DIVE_IN + 1) / 5.0D);
				double[] c = {comet(0, now) - cam[0], comet(1, now) - cam[1], comet(2, now) - cam[2]}, go = GuardianShapes.unit(new double[]{comet(0, now - 1) - comet(0, now), comet(1, now - 1) - comet(1, now), comet(2, now - 1) - comet(2, now)}), side = GuardianShapes.unit(GuardianShapes.cross(go, c));
				double fast = GuardianShapes.clamp(Math.abs(comet(1, now - 1) - comet(1, now)) / 1.2D) * over;
				for (int i = -3; i <= 3; i++) fire.flame(c[0] + side[0] * i * 0.62D, c[1] + side[1] * i * 0.62D, c[2] + side[2] * i * 0.62D, side, go, 1.25D * fast, (11 - 1.8D * Math.abs(i)) * (0.7D + 0.6D * FireInk.flick(i, 8)) * fast, (FireInk.flick(i, 9) - 0.5D) * 2.4D);
			}
			List<double[]> seam = new ArrayList<double[]>();
			for (int i = 0; i < path.size(); i++){
				double[] p = path.get(i);
				double k = 1 - (age() - p[3]) / 2.2D;
				if (k <= 0) continue;
				seam.add(new double[]{p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], 1.35D * Math.sqrt(k), i});
				double fresh = GuardianShapes.clamp(1 - (age() - p[3]) / 0.5D);
				for (int s = -1; s <= 1; s++) fire.lick(p[0] + 0.9D * s * h(i, s + 1, 3) - cam[0], p[1] - cam[1], p[2] + 0.9D * (h(i, s + 1, 4) - 0.5D) - cam[2], (0.62D + 0.50D * fresh) * k, (1.7D + 2.6D * fresh) * k, i * 3 + s);
			}
			for (double[] p : path){
				double k = 1 - (age() - p[3]) / 2.2D;
				if (k > 0){
					GL11.glColor4f(0.06F, 0.02F, 0.02F, (float)(0.7D * k));
					t.startDrawingQuads();
					double r = 1.15D;
					t.addVertex(p[0] - r - cam[0], p[1] + 0.02D - cam[1], p[2] - r - cam[2]);
					t.addVertex(p[0] - r - cam[0], p[1] + 0.02D - cam[1], p[2] + r - cam[2]);
					t.addVertex(p[0] + r - cam[0], p[1] + 0.02D - cam[1], p[2] + r - cam[2]);
					t.addVertex(p[0] + r - cam[0], p[1] + 0.02D - cam[1], p[2] - r - cam[2]);
					t.draw();
				}
			}
			FireInk.seam(t, seam, ink, 1);
			fire.draw(t, ink, 1);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double q = move();
			if (out >= 0) return;
			if (q < FireRules.DIVE_IN) warn(t, to[0] - cam[0], to[1] + 0.08D - cam[1], to[2] - cam[2], FireRules.DIVE_RADIUS, GuardianShapes.clamp((q - FireRules.DIVE_UP) / (FireRules.DIVE_IN - FireRules.DIVE_UP)), tint);
			else if (q > FireRules.DIVE_STOP) warn(t, x - cam[0], y + 0.08D - cam[1], z - cam[2], FireRules.ERUPT_RADIUS, GuardianShapes.clamp((q - FireRules.DIVE_STOP) / (FireRules.DIVE_OUT - FireRules.DIVE_STOP)), tint);
		}
	}

	/** Where something will burst, and how near it is: the inner ring meets the outer one. */
	private static void warn(Tessellator t, double x, double y, double z, double r, double k, float[] tint){
		GuardianDraw.ring(t, x, y, z, r * 0.90D, r, tint, 0.35D, 0.35D, 0.95D);
		GuardianDraw.ring(t, x, y, z, 0, r * 0.95D, tint, 0, 0.05D, 0.16D + 0.24D * k);
		GuardianDraw.ring(t, x, y, z, r * k * 0.90D, r * k, GuardianDraw.WHITE, 1, 0.2D, 0.85D);
		t.startDrawingQuads();
		seal(t, x, y, z, X, Z, r * 0.88D * GuardianShapes.overshoot(k * 4), k * 3, tint, 0.2D, 0.6D);
		t.draw();
	}

	/** The pillar he comes out in. */
	static final class Pillar extends Fire {
		private final double power;

		Pillar(double x, double y, double z, double power, int hue){
			super(hue);
			this.x = x;
			this.y = y;
			this.z = z;
			this.power = power;
			life = 0.95D;
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = age() / life, wide = GuardianShapes.hold(k, 0.12D, 0.5D) * power, tall = 13 * power * GuardianShapes.easeOut(k * 3);
			if (wide <= 0.02D) return;
			FireInk fire = new FireInk();
			double[] side = GuardianDraw.view()[0], up = {0, 1, 0};
			// all from the ground: the tallest in the middle, tongues that leave it at the sides, and balls that go up inside
			for (int i = 0; i < 15; i++){
				double s = (i % 5 - 2.0D) / 2.0D, r = 1.6D * wide * s, a = FireInk.flick(i, 1);
				fire.flame(x + side[0] * r - cam[0], y - 0.1D - cam[1], z + side[2] * r - cam[2], side, up, 0.95D * wide, tall * (0.40D + 0.60D * a) * (1.0D - 0.45D * Math.abs(s)), (FireInk.flick(i, 2) - 0.5D) * 2.4D + s * 1.4D);
			}
			for (int i = 0; i < 9; i++){
				double up1 = (h(7, i, 3) + age() * 1.6D) % 1.0D;
				fire.puff(x + side[0] * (h(7, i, 4) - 0.5D) * 2.2D * wide - cam[0], y + tall * up1 * 0.7D - cam[1], z + side[2] * (h(7, i, 4) - 0.5D) * 2.2D * wide - cam[2], 1.0D * wide * (1.15D - up1), 0.8D * up1, i);
			}
			for (int i = 0; i < 14; i++){
				double a = Math.PI * 2 * i / 14, r = (0.8D + 3.2D * GuardianShapes.easeOut(k * 1.6D)) * power;
				fire.lick(x + Math.cos(a) * r - cam[0], y - cam[1], z + Math.sin(a) * r - cam[2], 0.6D * wide, 2.0D * wide, i + 40);
			}
			fire.draw(t, ink, 1);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / life;
			GuardianDraw.wall(t, x - cam[0], y - cam[1], z - cam[2], 2.6D * power, 3.8D * power, 11 * power * GuardianShapes.easeOut(k * 2), tint, 0.2D, 0.5D * (1 - k), FireInk.frame());
		}
	}

	// ---------------------------------------------------------------- the brand

	/** The seal of the forge, white with heat. */
	static final class Brand extends Fire {
		final int boss;
		private double[] at, dir, shown;
		private double heard, last;
		private boolean returned;

		Brand(int boss, double[] v, int hue){
			super(hue);
			this.boss = boss;
			life = 9;
			tell(v, false);
			shown = at.clone();
			last = GuardianDraw.now();
		}

		@Override
		boolean warns(){
			return true;
		}

		boolean returned(){
			return returned;
		}

		void tell(double[] v, boolean returned){
			at = new double[]{v[0], v[1], v[2]};
			dir = new double[]{v[3], v[4], v[5]};
			this.returned = returned;
			heard = GuardianDraw.now();
		}

		void end(){
			life = 0;
		}

		/** The last place told, and on from there. */
		private void move(){
			double now = GuardianDraw.now(), since = now - heard, speed = FireRules.BRAND_SPEED * 20 * (returned ? 2.2D : 1), k = 1 - Math.exp(-12 * (now - last));
			for (int i = 0; i < 3; i++) shown[i] += (at[i] + dir[i] * speed * Math.min(0.5D, since) - shown[i]) * k + dir[i] * speed * (now - last) * (1 - k) * 0.5D;
			last = now;
			x = shown[0];
			y = shown[1];
			z = shown[2];
			if (since > 1.2D) life = 0;
		}

		@Override
		void tick(World world){
			sparks(x, y, z, 0.6D, 4, -1.5D, i());
		}

		private float[] i(){
			return returned ? FireInk.STEAM : tint;
		}

		@Override
		void marks(Tessellator t, double[] cam){
			move();
			double[] c = {x - cam[0], y - cam[1], z - cam[2]}, back = {-dir[0], -dir[1], -dir[2]}, side = GuardianShapes.unit(GuardianShapes.cross(back, c));
			FireInk fire = new FireInk();
			for (int i = 0; i < 5; i++) fire.flame(c[0] + side[0] * (i - 2) * 0.5D, c[1] + side[1] * (i - 2) * 0.5D, c[2] + side[2] * (i - 2) * 0.5D, side, back, 0.55D, 2.0D + 2.5D * FireInk.flick(i, 1), (FireInk.flick(i, 2) - 0.5D));
			fire.puff(c[0], c[1], c[2], 1.15D, 0, 5);
			fire.draw(t, returned ? FireInk.BLUE : ink, 0.95D);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double[][] s = ArcaneScenes.across(dir);
			t.startDrawingQuads();
			for (int i = 0; i < 2; i++) seal(t, x + dir[0] * (0.35D + 0.4D * i) - cam[0], y + dir[1] * (0.35D + 0.4D * i) - cam[1], z + dir[2] * (0.35D + 0.4D * i) - cam[2], s[0], s[1], (i == 0 ? 2.1D : 1.3D) * GuardianShapes.overshoot(age() / 0.3D), age() * (i == 0 ? 3 : -4), i(), 0.55D, 0.95D);
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			GuardianDraw.colour(t, i(), 0.5D, 0.8D);
			GuardianDraw.sprite(t, view, x - cam[0], y - cam[1], z - cam[2], 2.6D, age());
		}
	}

	// ---------------------------------------------------------------- the rain

	/** A burning rock: its ring on the ground, its fall, its burst, and the pool it leaves. */
	static final class Meteor extends Fire {
		private final double fall, burns;
		private final int seed;
		private boolean landed;
		private final double[] from;

		Meteor(int seed, double x, double y, double z, double fall, double burns, int hue){
			super(hue);
			this.seed = seed;
			this.x = x;
			this.y = y;
			this.z = z;
			this.fall = fall;
			this.burns = burns;
			life = fall + burns;
			double a = h(seed, 1, 1) * Math.PI * 2;
			from = new double[]{x + Math.cos(a) * 9, y + 26, z + Math.sin(a) * 9};
		}

		@Override
		boolean warns(){
			return true;
		}

		private double[] rock(double k){
			double e = GuardianShapes.clamp(k);
			return new double[]{GuardianShapes.lerp(from[0], x, e), GuardianShapes.lerp(from[1], y + 0.5D, e), GuardianShapes.lerp(from[2], z, e)};
		}

		private double down(){
			return (age() - fall * 0.35D) / (fall * 0.65D);
		}

		@Override
		void tick(World world){
			if (landed){
				if (random() < 0.4D) sparks(x, y, z, 1.4D, 1, 2, tint);
				return;
			}
			if (age() < fall){
				double[] p = rock(down());
				if (down() > 0) sparks(p[0], p[1], p[2], 0.5D, 4, 1, tint);
				return;
			}
			landed = true;
			EarthEffects.add(new Bloom(x, y, z, 0.95D, hue));
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.4D, tint));
			EarthEffects.add(new EarthScenes.Cracks(world, seed, x, y, z, 3.8D, 7, tint, 2.5D));
			for (int i = GuardianBits.many(12); i > 0; i--) GuardianBits.chip(world, FireScenes.rock(i % 2 == 0), x, y + 0.4D, z, GuardianBits.jitter(7), 5 + 6 * random(), GuardianBits.jitter(7), 1.4D, 0.16D);
			GuardianScreen.hit(x, y, z, 0.32D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 20), tint);
		}

		@Override
		void stones(Tessellator t, double[] cam){
			double k = down();
			if (k <= 0 || k >= 1) return;
			double[] p = rock(k), m = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(p[0] - cam[0], p[1] - cam[1], p[2] - cam[2]), 1, age() * 300), 0, age() * 420);
			GuardianRock.boulder(t, m, 1.25D, 1, seed, FireScenes.rock(false));
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = down();
			FireInk fire = new FireInk();
			if (k > 0 && k < 1){
				double[] p = rock(k), c = {p[0] - cam[0], p[1] - cam[1], p[2] - cam[2]}, back = GuardianShapes.unit(new double[]{from[0] - x, from[1] - y, from[2] - z}), side = GuardianShapes.unit(GuardianShapes.cross(back, c));
				// fire closes around its head and streams away behind it
				for (int i = 0; i < 7; i++){
					double s = (i - 3) / 3.0D, fore = 1.35D - 1.0D * s * s;
					fire.flame(c[0] + side[0] * s * 1.35D - back[0] * fore, c[1] + side[1] * s * 1.35D - back[1] * fore, c[2] + side[2] * s * 1.35D - back[2] * fore, side, back, 1.15D, (5.5D + 5.0D * FireInk.flick(i, seed)) * (1.2D - 0.5D * Math.abs(s)), (FireInk.flick(i, 9) - 0.5D) * 1.6D);
				}
				for (int i = 0; i < 6; i++){
					double g = (i / 6.0D + age() * 2.5D) % 1.0D, off = (h(seed, i, 12) - 0.5D) * 1.8D;
					fire.puff(c[0] + back[0] * (2 + 7 * g) + side[0] * off, c[1] + back[1] * (2 + 7 * g) + side[1] * off, c[2] + back[2] * (2 + 7 * g) + side[2] * off, 1.0D * (1.1D - 0.6D * g), 0.25D + 0.6D * g, seed % 50 + i);
				}
			}
			if (landed){
				double left = GuardianShapes.clamp((life - age()) / 0.8D);
				burning(t, x - cam[0], y - cam[1], z - cam[2], FireRules.POOL_RADIUS * GuardianShapes.overshoot((age() - fall) / 0.25D) * left, seed, ink);
			}
			fire.draw(t, ink, 1);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			if (age() < fall) warn(t, x - cam[0], y + 0.07D - cam[1], z - cam[2], FireRules.RAIN_RADIUS, age() / fall, hue > 0 ? tint : GuardianDraw.DANGER);
		}
	}

	// ---------------------------------------------------------------- the little sun

	/** A burning ball seen from the camera at 0: a crown of flames, and a face of four colours that boils. */
	private static void star(Tessellator t, double[] c, double r, float[][] ink, double age, double floor){
		double[] away = GuardianShapes.unit(c);
		double[][] v = GuardianDraw.view();
		FireInk fire = new FireInk();
		int n = 22;
		for (int i = 0; i < n; i++){
			double a = Math.PI * 2 * i / n + age * 0.25D, q = Math.cos(a), s = Math.sin(a);
			double[] go = {v[0][0] * q + v[1][0] * s, v[0][1] * q + v[1][1] * s, v[0][2] * q + v[1][2] * s}, side = {-v[0][0] * s + v[1][0] * q, -v[0][1] * s + v[1][1] * q, -v[0][2] * s + v[1][2] * q};
			fire.flame(c[0] + go[0] * r * 0.82D, c[1] + go[1] * r * 0.82D, c[2] + go[2] * r * 0.82D, side, go, r * 0.27D, Math.min(r * (0.45D + 0.65D * FireInk.flick(i, 3)), go[1] >= -0.05D ? r * 2 : Math.max(0, (c[1] + go[1] * r * 0.82D - floor) / -go[1])), (FireInk.flick(i, 4) - 0.2D) * r * 0.5D);
		}
		for (int i = 0; i < 5; i++){
			// loops of fire that leap out of its rim and fall back into it
			double g = (age * 0.45D + h(9, i, 1)) % 1.0D, a = h(9 + (long)(age * 0.45D + h(9, i, 1)), i, 2) * Math.PI * 2, wide = 0.20D + 0.16D * h(9, i, 3), high = r * 0.62D * Math.sin(Math.PI * g);
			for (int j = 0; j <= 10; j++){
				double k = j / 10.0D, q = a + (k - 0.5D) * 2 * wide, far = r * 0.93D + high * Math.sin(Math.PI * k), x = Math.cos(q) * far, y = Math.sin(q) * far;
				fire.puff(c[0] + v[0][0] * x + v[1][0] * y, c[1] + v[0][1] * x + v[1][1] * y, c[2] + v[0][2] * x + v[1][2] * y, r * 0.085D * (1.2D - 0.5D * Math.sin(Math.PI * k)), 0.15D + 0.3D * g, i * 20 + j);
			}
		}
		fire.draw(t, ink, 1);
		if (FireInk.globe(t, c, r, ink, age)) return;
		for (int layer = 0; layer < 4; layer++){
			double q = r * new double[]{1.0D, 0.94D, 0.76D, 0.40D}[layer];
			t.startDrawing(GL11.GL_TRIANGLE_FAN);
			GuardianDraw.colour(t, ink[layer], 0, 1);
			t.addVertex(c[0] - away[0] * 0.01D * layer, c[1] - away[1] * 0.01D * layer, c[2] - away[2] * 0.01D * layer);
			for (int i = 0; i <= 40; i++){
				double a = Math.PI * 2 * i / 40, w = q * (1 + 0.035D * Math.sin(a * 6 + age * 5 + layer) + 0.025D * Math.sin(a * 11 - age * 7));
				t.addVertex(c[0] + (v[0][0] * Math.cos(a) + v[1][0] * Math.sin(a)) * w, c[1] + (v[0][1] * Math.cos(a) + v[1][1] * Math.sin(a)) * w, c[2] + (v[0][2] * Math.cos(a) + v[1][2] * Math.sin(a)) * w);
			}
			t.draw();
		}
		// currents that turn on its face, each ring at its own pace
		double[] near = {c[0] - away[0] * 0.05D, c[1] - away[1] * 0.05D, c[2] - away[2] * 0.05D};
		float[][] warm = {ink[0], ink[1], ink[2], ink[3]};
		for (int i = 0; i < 9; i++){
			double k = i / 8.0D, a = age * (1.9D - 1.2D * k) * (i % 3 == 1 ? -1 : 1) + h(5, i, 1) * Math.PI * 2;
			FireInk.crescent(t, near[0], near[1], near[2], v[0], v[1], a, a + 1.0D + 1.1D * h(5, i, 2), r * (0.30D + 0.62D * k), r * (0.07D + 0.05D * h(5, i, 3)), warm, 0.75D);
		}
	}

	/** The rays of a star: long and short in turn, that change with every drawing. As light, no batch open. */
	private static void corona(Tessellator t, double[] c, double r, float[] tint, double age, double alpha){
		if (r < 0.05D || alpha <= 0.01D) return;
		double[][] v = GuardianDraw.view();
		t.startDrawing(GL11.GL_TRIANGLES);
		for (int ring = 0; ring < 2; ring++) for (int i = 0; i < 26; i++){
			double a = Math.PI * 2 * i / 26 + age * (ring == 0 ? 0.12D : -0.2D), half = (i % 2 == 0 ? 0.075D : 0.04D) * (ring == 0 ? 1 : 0.7D), far = r * (i % 2 == 0 ? 2.9D : 1.9D) * (0.75D + 0.4D * FireInk.flick(i, ring + 5));
			for (int j = 0; j < 3; j++){
				double q = a + (j - 1) * half, d = j == 1 ? far : r * 0.9D, x = Math.cos(q) * d, y = Math.sin(q) * d;
				GuardianDraw.colour(t, tint, 0.35D, j == 1 ? 0 : (FireSheet.ready() ? 0.28D : 0.5D) * alpha);
				t.addVertex(c[0] + v[0][0] * x + v[1][0] * y, c[1] + v[0][1] * x + v[1][1] * y, c[2] + v[0][2] * x + v[1][2] * y);
			}
		}
		t.draw();
	}

	/** The ring of torn matter that falls into a star, tilted and fast. Drawn twice: what is behind it first, and what is before it last. */
	private static void disc(Tessellator t, double[] c, double r, float[][] ink, double age, double open, boolean front){
		if (r < 0.05D || open <= 0.02D) return;
		double sway = 0.32D + 0.08D * Math.sin(age * 0.7D), turn = age * 0.15D;
		double[] u = {Math.cos(turn), 0, Math.sin(turn)}, w = {-Math.sin(turn) * Math.cos(sway), Math.sin(sway), Math.cos(turn) * Math.cos(sway)}, away = GuardianShapes.unit(c);
		if (FireInk.orbit(t, c, u, w, r * (1 + 0.10D * open), r * (1 + 1.65D * open), ink, age, 1, front)) return;
		double[][] bands = {{1.15D, 2.30D}, {1.20D, 2.08D}, {1.27D, 1.80D}, {1.34D, 1.52D}};
		int n = 72;
		for (int layer = 0; layer < 4; layer++){
			t.startDrawingQuads();
			GuardianDraw.colour(t, ink[layer], 0, layer == 0 ? 0.75D : 0.95D);
			for (int i = 0; i < n; i++){
				double mid = Math.PI * 2 * (i + 0.5D) / n;
				if ((u[0] * Math.cos(mid) + w[0] * Math.sin(mid)) * away[0] + w[1] * Math.sin(mid) * away[1] + (u[2] * Math.cos(mid) + w[2] * Math.sin(mid)) * away[2] < 0 != front) continue;
				for (int j = 0; j < 4; j++){
					double a = Math.PI * 2 * (i + (j == 1 || j == 2 ? 1 : 0)) / n, wave = Math.sin(a * 5 - age * 7 + layer) * 0.10D + Math.sin(a * 11 - age * 11) * 0.05D;
					double far = r * (1 + (j < 2 ? bands[layer][0] - 1 : (bands[layer][1] - 1) * (1 + wave)) * open), x = Math.cos(a) * far, y = Math.sin(a) * far;
					t.addVertex(c[0] + u[0] * x + w[0] * y, c[1] + w[1] * y, c[2] + u[2] * x + w[2] * y);
				}
			}
			t.draw();
		}
		// streaks that run in it, the inner ones faster
		t.startDrawingQuads();
		for (int i = 0; i < 40; i++){
			double k = h(17, i, 1), far = r * (1 + (0.25D + 1.05D * k) * open), a = h(17, i, 2) * Math.PI * 2 + age * (6.5D - 4 * k), length = 0.25D + 0.45D * h(17, i, 3), half = r * 0.018D * (1.4D - k);
			GuardianDraw.colour(t, i % 3 == 0 ? ink[0] : ink[3], 0, 0.9D);
			for (int s = 0; s < 5; s++){
				double p = a + length * s / 5, q = a + length * (s + 1) / 5, m = (p + q) / 2;
				if ((u[0] * Math.cos(m) + w[0] * Math.sin(m)) * away[0] + w[1] * Math.sin(m) * away[1] + (u[2] * Math.cos(m) + w[2] * Math.sin(m)) * away[2] < 0 != front) continue;
				for (int j = 0; j < 4; j++){
					double b = j == 1 || j == 2 ? q : p, thin = half * (j == 1 || j == 2 ? s + 1 : s) / 5, d = far + (j < 2 ? -thin : thin), x = Math.cos(b) * d, y = Math.sin(b) * d;
					t.addVertex(c[0] + u[0] * x + w[0] * y - away[0] * 0.03D, c[1] + w[1] * y - away[1] * 0.03D, c[2] + u[2] * x + w[2] * y - away[2] * 0.03D);
				}
			}
		}
		t.draw();
	}

	/** He holds a sun over the arena. The ground gives five stones to hide behind. */
	static final class Sun extends Fire {
		final int boss;
		private final double turn, up;
		private final GuardianRock.Look[] looks = new GuardianRock.Look[FireRules.PILLARS];
		private final double[] ground = new double[FireRules.PILLARS];
		private double left = 1, shownLeft = 1, over = -1;
		private boolean burst;

		Sun(World world, int boss, double x, double y, double z, double turn, int hue){
			super(hue);
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.turn = turn;
			life = 9;
			double high = 3;
			while (high < FireRules.SUN_UP && !EarthShow.solid(world, MathHelper.floor_double(x), MathHelper.floor_double(y + high + 1), MathHelper.floor_double(z))) high++;
			up = Math.min(high, FireRules.SUN_UP);
			for (int i = 0; i < looks.length; i++){
				double[] p = FireRules.pillar(i, x, z, turn);
				ground[i] = EarthShow.ground(world, p[0], y, p[1], 3, 5);
				looks[i] = GuardianRock.ground(world, p[0], ground[i], p[1]);
			}
		}

		@Override
		boolean warns(){
			return true;
		}

		void dim(double left){
			this.left = left;
		}

		void end(boolean burst){
			if (over >= 0) return;
			over = age();
			this.burst = burst;
			life = over + 1.6D;
		}

		private double grown(){
			double k = GuardianShapes.smooth(tick() / 70.0D) * 0.75D + 0.25D * GuardianShapes.clamp(tick() / FireRules.SUN_BURST);
			if (over < 0) return k;
			double since = age() - over;
			return k * (burst ? 1 + 2.5D * GuardianShapes.easeOut(since / 0.2D) : 1 - GuardianShapes.easeIn(since / 0.3D));
		}

		@Override
		void tick(World world){
			if (over < 0 && tick() > 8 && !doing(boss, BossActions.JUDGEMENT)) end(false);
			if (over >= 0) return;
			shownLeft += (left - shownLeft) * 0.2D;
			for (int i = GuardianBits.many(7); i > 0; i--) GuardianBits.inward(x, y + up, z, 14, 0.5D, 0.09D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			if (Math.abs(tick() - FireRules.SUN_PILLARS - 2) < 2) for (int i = 0; i < FireRules.PILLARS; i++){
				double[] p = FireRules.pillar(i, x, z, turn);
				GuardianBits.burst(world, p[0], ground[i], p[1], 0.35D, FireInk.STEAM);
			}
		}

		/** How far a pillar is out of the ground. */
		private double risen(){
			return GuardianShapes.overshoot((tick() - FireRules.SUN_PILLARS) / 9.0D) * (over < 0 ? 1 : 1 - GuardianShapes.easeIn((age() - over - (burst ? 0.7D : 0.3D)) / 0.8D));
		}

		@Override
		void stones(Tessellator t, double[] cam){
			double k = risen();
			if (k <= 0.01D || tick() < FireRules.SUN_PILLARS) return;
			for (int i = 0; i < FireRules.PILLARS; i++){
				double[] p = FireRules.pillar(i, x, z, turn);
				double tall = FireRules.PILLAR_TALL, a = turn + Math.PI * 2 * i / FireRules.PILLARS;
				double[] m = GuardianShapes.turned(GuardianShapes.at(p[0] - cam[0], ground[i] - tall * (1 - k) - cam[1], p[1] - cam[2]), 1, -Math.toDegrees(a));
				for (int j = 0; j < 7; j++){
					double s = 1.0D - 0.05D * j, w = FireRules.PILLAR_HALF * s * (0.92D + 0.16D * h(i, j, 1));
					GuardianRock.cube(t, GuardianShapes.turned(GuardianShapes.moved(m, 0.12D * (h(i, j, 2) - 0.5D), (j + 0.5D) * tall / 7, 0.2D * (h(i, j, 3) - 0.5D)), 1, 9 * (h(i, j, 4) - 0.5D)), 0.9D * s, tall / 14 + 0.03D, w, looks[i], true);
				}
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = risen(), dim = over < 0 ? GuardianShapes.clamp((tick() - 24) / 20.0D) : 1 - GuardianShapes.clamp((age() - over) / 0.4D);
			if (k > 0.5D && dim > 0) for (int i = 0; i < FireRules.PILLARS; i++){
				// the shade, where one is safe
				double a = turn + Math.PI * 2 * i / FireRules.PILLARS, c = Math.cos(a), s = Math.sin(a), far = FireRules.SHADE, n = FireRules.PILLAR_HALF * 0.95D, f = n * far / FireRules.PILLAR_AT;
				t.startDrawingQuads();
				t.setColorRGBA_F(0.02F, 0.04F, 0.14F, (float)(0.62D * dim));
				double py = ground[i] + 0.05D - cam[1], near = FireRules.PILLAR_AT + 0.4D;
				t.addVertex(x + c * near - s * n - cam[0], py, z + s * near + c * n - cam[2]);
				t.addVertex(x + c * near + s * n - cam[0], py, z + s * near - c * n - cam[2]);
				t.setColorRGBA_F(0.02F, 0.04F, 0.14F, (float)(0.35D * dim));
				t.addVertex(x + c * far + s * f - cam[0], py, z + s * far - c * f - cam[2]);
				t.addVertex(x + c * far - s * f - cam[0], py, z + s * far + c * f - cam[2]);
				t.draw();
			}
			double r = FireRules.SUN_SIZE * grown() * (0.45D + 0.55D * shownLeft);
			if (r < 0.05D || over >= 0 && burst && age() - over > 0.22D) return;
			star(t, new double[]{x - cam[0], y + up - cam[1], z - cam[2]}, r, ink, age(), y - cam[1]);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double g = grown();
			if (over >= 0){
				double k = (age() - over) / 0.8D;
				if (!burst || k >= 1) return;
				GuardianDraw.ring(t, x - cam[0], y + 0.3D - cam[1], z - cam[2], FireRules.SUN_REACH * GuardianShapes.easeOut(k) * 0.7D, FireRules.SUN_REACH * GuardianShapes.easeOut(k), tint, 0.5D, 0, 0.9D * (1 - k));
				GuardianDraw.wall(t, x - cam[0], y - cam[1], z - cam[2], (FireRules.SUN_REACH - 3) * GuardianShapes.easeOut(k), FireRules.SUN_REACH * GuardianShapes.easeOut(k), 8, tint, 0.4D, 0.7D * (1 - k), FireInk.frame());
				return;
			}
			double r = FireRules.SUN_SIZE * g * (0.45D + 0.55D * shownLeft);
			double[] c = {x - cam[0], y + up - cam[1], z - cam[2]};
			// the light that falls: it grows as the time runs out
			double k = GuardianShapes.clamp(tick() / FireRules.SUN_BURST);
			GuardianDraw.ring(t, x - cam[0], y + 0.06D - cam[1], z - cam[2], 0, FireRules.ARENA * k, tint, 0.2D, 0.10D + 0.2D * k, 0.06D);
			GuardianDraw.ring(t, x - cam[0], y + 0.08D - cam[1], z - cam[2], FireRules.ARENA * k - 0.5D * k, FireRules.ARENA * k, GuardianDraw.WHITE, 1, 0.1D, 0.75D);
			corona(t, c, r, tint, age(), 0.5D + 0.5D * k);
			t.startDrawingQuads();
			for (int i = 0; i < 2; i++) seal(t, c[0], c[1], c[2], X, Z, r * (1.7D + 0.5D * i), age() * (i == 0 ? 1.2D : -0.8D), tint, 0.4D, 0.75D);
			// between his hands and it
			EntityFireGuardian b = boss(boss);
			if (b != null) for (int s = -1; s <= 1; s += 2){
				double yaw = Math.toRadians(b.bodyYaw);
				GuardianDraw.beam(t, new double[]{c[0], c[1] - r * 0.7D, c[2]}, new double[]{b.posX + Math.cos(yaw) * s * 2.0D - cam[0], b.posY + 7.5D - cam[1], b.posZ + Math.sin(yaw) * s * 2.0D - cam[2]}, 0.5D, 0.18D, tint, 0.5D, 0.7D);
			}
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double g = grown();
			if (over >= 0 && age() - over > 0.3D) return;
			GuardianDraw.colour(t, tint, 0.1D, 0.45D);
			GuardianDraw.sprite(t, view, x - cam[0], y + up - cam[1], z - cam[2], FireRules.SUN_SIZE * g * 3.0D * (0.45D + 0.55D * shownLeft), 0.1D * age());
		}

		@Override
		double dark(){
			return over < 0 ? 0.80D * GuardianShapes.clamp(tick() / 24.0D) : 0.8D * (1 - GuardianShapes.clamp((age() - over) / 0.5D));
		}
	}

	// ---------------------------------------------------------------- what stays with him

	/** Wherever he is the air burns: light on the ground under him, small fires where he has gone by, and sparks, in his last life all over the arena. */
	static final class Hearth extends Fire {
		final int boss;
		private double power;
		private final List<double[]> path = new ArrayList<double[]>();

		Hearth(EntityFireGuardian b){
			super(b.fire());
			boss = b.getEntityId();
			x = b.posX;
			y = b.posY;
			z = b.posZ;
			life = 1.0E9D;
		}

		@Override
		boolean warns(){
			return true;
		}

		/** 0..1: how much of him burns here. */
		double shown(){
			return power;
		}

		@Override
		void tick(World world){
			EntityFireGuardian b = boss(boss);
			if (b == null || b.getHealth() <= 0){
				power -= 0.05D;
				if (power <= 0) life = 0;
				return;
			}
			BossActions action = b.getCurrentAction();
			double wanted = b.isOut() ? 0 : action == BossActions.RISING && b.getTicksInCurrentAction() < FireRules.RISE_BURST || action == BossActions.ENRAGING && b.getTicksInCurrentAction() < FireRules.ENRAGE_BURST ? 0.1D : 0.45D + 0.55D * b.getHeat();
			power += (wanted - power) * 0.12D;
			x = b.posX;
			y = EarthShow.ground(world, b.posX, b.posY, b.posZ, 2, 5);
			z = b.posZ;
			tint = FireInk.light(b.fire());
			while (!path.isEmpty() && age() - path.get(0)[3] > 1.6D) path.remove(0);
			boolean low = action != BossActions.LEAPING && action != BossActions.SPINNING && action != BossActions.DOMAIN;
			if (!low || power < 0.2D) return;
			double[] last = path.isEmpty() ? null : path.get(path.size() - 1);
			if (last == null || Math.hypot(last[0] - x, last[2] - z) > 0.8D) path.add(new double[]{x, y, z, age()});
			if (random() < power) sparks(x, y + 0.5D, z, 1.8D, 2 + b.life(), 2.5D, tint);
			if (b.life() == 0 || !b.getArena().isOpen()) return;
			// the whole arena feels it
			double[] place = {b.getArena().x(), b.getArena().z()};
			for (int i = GuardianBits.many(b.life() * 3); i > 0; i--){
				double a = random() * Math.PI * 2, r = FireRules.ARENA * Math.sqrt(random());
				GuardianBits.mote(place[0] + Math.cos(a) * r, y + 0.3D + 5 * random(), place[1] + Math.sin(a) * r, GuardianBits.jitter(0.7D), 0.8D + 1.6D * random(), GuardianBits.jitter(0.7D), 2.4D, 0.05D, i % 4 == 0 ? GuardianDraw.WHITE : tint);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			EntityFireGuardian b = boss(boss);
			if (path.isEmpty()) return;
			FireInk fire = new FireInk();
			for (int i = 0; i < path.size(); i++){
				double[] p = path.get(i);
				double since = age() - p[3], k = GuardianShapes.clamp(since / 0.25D) * (1 - since / 1.6D) * power;
				if (k <= 0) continue;
				int n = (int)(p[3] * 20) % 97;
				for (int s = 0; s < 3; s++) fire.lick(p[0] + 2.2D * (h(n, s, 1) - 0.5D) - cam[0], p[1] - cam[1], p[2] + 2.2D * (h(n, s, 2) - 0.5D) - cam[2], 0.42D * k, (0.9D + 0.9D * h(n, s, 3)) * k, n * 3 + s);
			}
			fire.draw(t, FireInk.of(b == null ? hue : b.fire()), 1);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			if (power < 0.03D || boss(boss) == null || boss(boss).isUnder()) return;
			double flick = 0.85D + 0.15D * FireInk.flick(1, 1);
			GuardianDraw.ring(t, x - cam[0], y + 0.05D - cam[1], z - cam[2], 0, 4.6D * (0.6D + 0.4D * power), tint, 0.1D, 0.42D * power * flick, 0);
			GuardianDraw.ring(t, x - cam[0], y + 0.06D - cam[1], z - cam[2], 0, 10.0D * (0.6D + 0.4D * power), tint, 0, 0.16D * power * flick, 0);
		}
	}

	/** Ground that goes on burning for a while. */
	static final class Flames extends Fire {
		private final double wide;
		private final int seed;

		Flames(int seed, double x, double y, double z, double wide, double seconds, int hue){
			super(hue);
			this.seed = seed;
			this.x = x;
			this.y = y;
			this.z = z;
			this.wide = wide;
			life = seconds;
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			if (random() < 0.3D) sparks(x, y, z, wide * 0.5D, 1, 2, tint);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			burning(t, x - cam[0], y - cam[1], z - cam[2], wide * GuardianShapes.overshoot(age() / 0.25D) * GuardianShapes.clamp((life - age()) / 0.7D), seed, ink);
		}
	}

	/** A pool of molten ground with fires in it: large ones in its middle, small ones at its shore. */
	private static void burning(Tessellator t, double x, double y, double z, double r, int seed, float[][] ink){
		if (r <= 0.05D) return;
		pool(t, x, y + 0.035D, z, r, ink, 0.95D, seed);
		FireInk fire = new FireInk();
		for (int i = 0; i < 12; i++){
			double a = Math.PI * 2 * i / 12 + h(seed, i, 2), q = r * Math.sqrt(h(seed, i, 3)), big = 1 - 0.55D * q / r;
			fire.lick(x + Math.cos(a) * q, y, z + Math.sin(a) * q, 0.62D * big * Math.min(1, r), (2.0D + 1.2D * h(seed, i, 4)) * big * Math.min(1, r), i + Math.abs(seed % 50));
		}
		fire.draw(t, ink, 1);
	}

	/** A wall of fire that runs outwards over the ground, low enough to be jumped over. */
	static final class Ring extends Fire {
		private static final int PARTS = 44;
		private final double reach;
		private final double[][] ground;
		private static final int STEPS = 8;

		Ring(World world, double x, double y, double z, double reach, int hue){
			super(hue);
			this.x = x;
			this.y = y;
			this.z = z;
			this.reach = reach;
			life = (reach - FireRules.RING_FROM) / FireRules.RING_SPEED / 20.0D + 0.25D;
			ground = new double[PARTS][STEPS + 1];
			for (int i = 0; i < PARTS; i++) for (int j = 0; j <= STEPS; j++){
				double a = Math.PI * 2 * i / PARTS, r = FireRules.RING_FROM + (reach - FireRules.RING_FROM) * j / STEPS;
				ground[i][j] = EarthShow.ground(world, x + Math.cos(a) * r, y, z + Math.sin(a) * r, 3, 4);
			}
		}

		@Override
		boolean warns(){
			return true;
		}

		private double radius(){
			return FireRules.RING_FROM + tick() * FireRules.RING_SPEED;
		}

		private double foot(int part, double r){
			return ground[part % PARTS][(int)Math.max(0, Math.min(STEPS, Math.round((r - FireRules.RING_FROM) / (reach - FireRules.RING_FROM) * STEPS)))];
		}

		@Override
		void tick(World world){
			double r = Math.min(reach, radius());
			for (int i = GuardianBits.many(14); i > 0; i--){
				double a = random() * Math.PI * 2;
				GuardianBits.streak(x + Math.cos(a) * r, y + 0.4D, z + Math.sin(a) * r, Math.cos(a) * 9, 2 + 3 * random(), Math.sin(a) * 9, 0.35D, 0.06D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			FireInk fire = new FireInk();
			double left = GuardianShapes.clamp((life - age()) / 0.25D);
			for (int row = 0; row < 3; row++){
				// the crest leans the way it runs, and what follows it is lower
				double r = Math.min(reach, radius()) - row * 1.3D, tall = (row == 0 ? 1.9D : row == 1 ? 1.3D : 0.7D) * left;
				if (r < FireRules.RING_FROM - 1) continue;
				for (int i = 0; i < PARTS; i++){
					double a = Math.PI * 2 * (i + 0.5D * (row % 2)) / PARTS, c = Math.cos(a), s = Math.sin(a), px = x + c * r - cam[0], pz = z + s * r - cam[2], py = foot(i, r) - 0.1D - cam[1];
					double[] up = GuardianShapes.unit(new double[]{c * 0.7D, 1, s * 0.7D}), side = GuardianShapes.unit(GuardianShapes.cross(up, new double[]{px, py, pz}));
					double q = FireInk.flick(i, row);
					if (row > 0 && h(i, row, 4) < 0.35D * row) continue;
					if (row > 0) tall = (3.4D - row) * left * h(i, row, 5);
					fire.flame(px, py, pz, side, up, Math.PI * r / PARTS * 1.5D, tall * (0.75D + 0.5D * q), (q - 0.5D) * tall);
				}
			}
			fire.draw(t, ink, 1);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double r = Math.min(reach, radius()), left = GuardianShapes.clamp((life - age()) / 0.25D);
			GuardianDraw.ring(t, x - cam[0], y + 0.07D - cam[1], z - cam[2], Math.max(0, r - 5), r + 0.4D, tint, 0.3D, 0, 0.75D * left);
			GuardianDraw.ring(t, x - cam[0], y + 0.08D - cam[1], z - cam[2], r + 0.4D, r + 2.4D, tint, 0.1D, 0.35D * left, 0);
		}
	}

	// ---------------------------------------------------------------- the great moves

	/** The ground opens in arms from him to the end of the arena: they glow, they tear, and walls of fire stand in them. */
	static final class Eruption extends Fire {
		private static final double WARN = FireRules.ERUPT_WARN / 20.0D, BURNS = 0.75D, COOLS = 2.6D;
		private static final int STEPS = 19;
		private final double turn;
		private final int arms, seed;
		private final double[][] ground;
		private boolean burst;

		Eruption(World world, int seed, double x, double y, double z, double turn, int arms, int hue){
			super(hue);
			this.seed = seed;
			this.x = x;
			this.y = y;
			this.z = z;
			this.turn = turn;
			this.arms = arms;
			life = WARN + COOLS;
			ground = new double[arms][STEPS + 1];
			for (int i = 0; i < arms; i++) for (int j = 0; j <= STEPS; j++){
				double[] p = point(i, far(j), 0);
				ground[i][j] = EarthShow.ground(world, p[0], y, p[1], 3, 5);
			}
		}

		@Override
		boolean warns(){
			return true;
		}

		private static double far(double step){
			return 1.0D + (FireRules.ERUPT_REACH - 1.0D) * step / STEPS;
		}

		private double[] point(int arm, double far, double side){
			double a = turn + Math.PI * 2 * arm / arms, c = Math.cos(a), s = Math.sin(a);
			return new double[]{x + c * far - s * side, z + s * far + c * side};
		}

		@Override
		void tick(World world){
			double since = age() - WARN;
			if (since < 0){
				for (int i = 0; i < arms; i++) if (random() < 0.6D){
					int j = GuardianBits.RANDOM.nextInt(STEPS);
					double[] p = point(i, far(j), GuardianBits.jitter(1));
					sparks(p[0], ground[i][j], p[1], 0.4D, 2, 3, tint);
				}
				return;
			}
			if (burst) return;
			burst = true;
			for (int i = 0; i < arms; i++) for (int j = 1; j <= STEPS; j += 3){
				double[] p = point(i, far(j), 0);
				for (int n = GuardianBits.many(4); n > 0; n--) GuardianBits.chip(world, n % 2 == 0 ? GuardianRock.ground(world, p[0], ground[i][j], p[1]) : FireScenes.rock(false), p[0], ground[i][j] + 0.4D, p[1], GuardianBits.jitter(5), 8 + 7 * random(), GuardianBits.jitter(5), 1.7D, 0.24D);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double since = age() - WARN;
			if (since < 0){
				// it cracks first: a thin line of light from the middle outwards
				strip(t, cam, GuardianShapes.clamp(age() / WARN), 0.16D, 1);
				return;
			}
			strip(t, cam, 1, GuardianShapes.overshoot(since / 0.12D) * (1 - GuardianShapes.easeIn((since - 0.6D) / (COOLS - 0.6D))), 1);
			double k = GuardianShapes.hold(since / BURNS, 0.10D, 0.45D);
			if (k <= 0.02D) return;
			FireInk fire = new FireInk();
			double[] up = {0, 1, 0};
			for (int i = 0; i < arms; i++) for (int j = 1; j <= STEPS; j++){
				double far = far(j), late = since - far * 0.008D, w = FireRules.tear(far);
				if (late < 0) continue;
				for (int q = -1; q <= 1; q += 2){
					double[] p = point(i, far, q * w * 0.45D);
					double tall = (5.5D + 0.24D * far) * k * (0.55D + 0.6D * FireInk.flick(i * 40 + j, q + 3));
					double[] side = GuardianDraw.view()[0];
					fire.flame(p[0] - cam[0], ground[i][j] - 0.1D - cam[1], p[1] - cam[2], side, up, w * 0.75D * Math.min(1, k * 1.5D), tall, (FireInk.flick(i * 40 + j, q + 7) - 0.5D) * 1.8D);
				}
			}
			fire.draw(t, ink, 1);
		}

		/** The open wound: black at its lips, molten inside. */
		private void strip(Tessellator t, double[] cam, double along, double wide, double alpha){
			if (wide <= 0.01D) return;
			if (FireSheet.ready()){
				for (int i = 0; i < arms; i++){
					List<double[]> seam = new ArrayList<double[]>();
					for (int j = 0; j <= along * STEPS && j <= STEPS; j++){
						double[] p = point(i, far(j), 0);
						seam.add(new double[]{p[0] - cam[0], ground[i][j] - cam[1], p[1] - cam[2], FireRules.tear(far(j)) * wide * 1.1D, seed % 100 + i * 40 + j});
					}
					FireInk.seam(t, seam, ink, alpha);
				}
				return;
			}
			double[] in = {1.0D, 0.74D, 0.48D, 0.22D};
			for (int layer = -1; layer < 4; layer++){
				t.startDrawingQuads();
				if (layer < 0) t.setColorRGBA_F(0.05F, 0.02F, 0.02F, (float)(0.85D * alpha));
				else GuardianDraw.colour(t, ink[layer], 0, alpha);
				for (int i = 0; i < arms; i++) for (int j = 0; j < STEPS; j++){
					if (j + 1 > along * STEPS) break;
					double[][] p = new double[4][];
					for (int q = 0; q < 4; q++){
						int at = q == 0 || q == 1 ? j : j + 1;
						double far = far(at), w = FireRules.tear(far) * wide * (layer < 0 ? 1.16D : in[layer]) * (0.78D + 0.44D * h(seed, i * 20 + at, q == 0 || q == 3 ? 1 : 2));
						double[] v = point(i, far, q == 0 || q == 3 ? -w : w);
						p[q] = new double[]{v[0], ground[i][at], v[1]};
					}
					for (int q = 3; q >= 0; q--) t.addVertex(p[q][0] - cam[0], p[q][1] + 0.035D + 0.006D * layer - cam[1], p[q][2] - cam[2]);
				}
				t.draw();
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double since = age() - WARN, k = age() / WARN;
			float[] c = hue > 0 ? tint : GuardianDraw.DANGER;
			if (since >= 0) return;
			t.startDrawingQuads();
			for (int i = 0; i < arms; i++) for (int j = 0; j < STEPS; j++){
				double a = far(j), b = far(j + 1), wa = FireRules.tear(a), wb = FireRules.tear(b);
				double[][] p = {point(i, a, -wa), point(i, a, wa), point(i, b, wb), point(i, b, -wb)};
				GuardianDraw.colour(t, c, 0.05D, 0.20D + 0.30D * k * (0.7D + 0.3D * Math.sin(age() * 26 - j)));
				for (int q = 3; q >= 0; q--) t.addVertex(p[q][0] - cam[0], ground[i][q < 2 ? j : j + 1] + 0.08D - cam[1], p[q][1] - cam[2]);
				for (int s = -1; s <= 1; s += 2){
					// its edges
					double[][] e = {point(i, a, s * wa), point(i, a, s * (wa - 0.13D)), point(i, b, s * (wb - 0.13D)), point(i, b, s * wb)};
					GuardianDraw.colour(t, c, 0.5D, 0.9D);
					for (int q = 0; q < 4; q++) t.addVertex(e[q][0] - cam[0], ground[i][q < 2 ? j : j + 1] + 0.09D - cam[1], e[q][1] - cam[2]);
				}
			}
			t.draw();
		}

		@Override
		double dark(){
			return 0.35D * (1 - GuardianShapes.clamp((age() - WARN - 0.4D) / 0.8D)) * GuardianShapes.clamp(age() / 0.3D);
		}
	}

	/** One flight of the great bird: its lane, the bird that turns in the air and crosses, and the lane on fire. */
	static final class Flight extends Fire {
		private static final double WARN = FireRules.FLY_WARN / 20.0D, CROSS = FireRules.FLY_CROSS / 20.0D, BURNS = 3.5D;
		private static final int STEPS = 18;
		final int boss;
		private final double[] lane;
		private final double dx, dz, length;
		private final double[] ground = new double[STEPS + 1];
		private boolean fell, roared;

		Flight(World world, int boss, double x, double y, double z, double[] lane, int hue){
			super(hue);
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.lane = lane;
			double vx = lane[2] - lane[0], vz = lane[3] - lane[1];
			length = Math.max(0.1D, Math.hypot(vx, vz));
			dx = vx / length;
			dz = vz / length;
			life = WARN + CROSS + BURNS;
			for (int i = 0; i <= STEPS; i++) ground[i] = EarthShow.ground(world, lane[0] + vx * i / STEPS, y, lane[1] + vz * i / STEPS, 3, 5);
		}

		@Override
		boolean warns(){
			return true;
		}

		/** Something knocked it down: no bird any more. */
		void fall(){
			fell = true;
			if (age() < WARN) life = 0;
			else life = Math.min(life, age() + 1.0D);
		}

		private double[] bird(double at){
			double tick = at * 20;
			if (tick < FireRules.FLY_WARN){
				double k = GuardianShapes.smooth(tick / FireRules.FLY_WARN);
				return new double[]{x + (lane[0] - x) * k, y + (ground[0] - y) * k + FireRules.flightHeight(tick), z + (lane[1] - z) * k};
			}
			double k = (tick - FireRules.FLY_WARN) / FireRules.FLY_CROSS;
			return new double[]{lane[0] + (lane[2] - lane[0]) * k, foot(k) + FireRules.flightHeight(tick), lane[1] + (lane[3] - lane[1]) * k};
		}

		private double foot(double k){
			return ground[(int)Math.max(0, Math.min(STEPS, Math.round(k * STEPS)))];
		}

		private boolean flies(){
			return !fell && age() < WARN + CROSS;
		}

		@Override
		void tick(World world){
			if (!flies()) return;
			double[] p = bird(age());
			sparks(p[0], p[1], p[2], 4.0D, 12, -1, tint);
			if (age() < WARN) return;
			if (!roared){
				roared = true;
				EarthEffects.add(new EarthScenes.Blow(lane[0], ground[0], lane[1], 0.9D, tint));
				GuardianScreen.hit(p[0], p[1], p[2], 0.9D * EarthEffects.felt(Minecraft.getMinecraft(), p[0], p[1], p[2], 40), tint);
			}
			for (int s = -1; s <= 1; s += 2) for (int i = GuardianBits.many(5); i > 0; i--) GuardianBits.chip(world, GuardianRock.ground(world, p[0], p[1] - 3, p[2]), p[0] - dz * s * 4.0D, p[1] - 3.0D, p[2] + dx * s * 4.0D, -dz * s * (4 + 5 * random()) + dx * 3, 4 + 6 * random(), dx * s * (4 + 5 * random()) + dz * 3, 1.4D, 0.18D);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			FireInk fire = new FireInk();
			double done = GuardianShapes.clamp((age() - WARN) / CROSS), left = GuardianShapes.clamp((life - age()) / 0.9D);
			List<double[]> seam = new ArrayList<double[]>();
			if (done > 0) for (int i = 0; i <= done * 38; i++){
				// what it leaves on fire
				double k = i / 38.0D;
				seam.add(new double[]{lane[0] + dx * length * k - cam[0], foot(k) - cam[1], lane[1] + dz * length * k - cam[2], 3.0D * left, i + boss});
				for (int s = -1; s <= 1; s++){
					double q = s * 2.4D + 1.0D * (h(boss, i, s + 2) - 0.5D);
					double wild = 0.6D + 0.9D * h(boss, i, s + 6), fresh = 1 + 1.3D * GuardianShapes.clamp(1 - (done * 38 - i) / 9.0D) * (age() < WARN + CROSS + 0.2D ? 1 : 0);
					fire.lick(lane[0] + dx * length * k - dz * q - cam[0], foot(k) - cam[1], lane[1] + dz * length * k + dx * q - cam[2], 0.80D * left * (0.7D + 0.3D * wild), (s == 0 ? 2.9D : 2.0D) * left * wild * fresh, i * 3 + s);
				}
			}
			FireInk.seam(t, seam, ink, 1);
			if (flies()){
				double[] p = bird(age()), q = bird(age() + 0.02D), d = GuardianShapes.unit(new double[]{q[0] - p[0], q[1] - p[1], q[2] - p[2]});
				boolean low = age() > WARN;
				fire.bird(p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], d, 5.4D * GuardianShapes.clamp(0.4D + age() * 4), low ? 0.35D : 0.5D + 0.5D * Math.sin(age() * 13));
				if (low) for (int i = 1; i < 12; i++){
					// and the air behind it
					double[] b = bird(Math.max(WARN, age() - i * 0.022D));
					for (int s = -1; s <= 1; s++) fire.puff(b[0] - dz * s * 3.6D - cam[0], b[1] - cam[1], b[2] + dx * s * 3.6D - cam[2], 2.4D - i * 0.12D, i * 0.075D, i * 5 + s);
				}
			}
			fire.draw(t, ink, 1);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			if (age() >= WARN + CROSS || fell) return;
			double k = GuardianShapes.clamp(age() / WARN), half = FireRules.FLY_HALF;
			float[] c = hue > 0 ? tint : GuardianDraw.DANGER;
			t.startDrawingQuads();
			for (int i = 0; i < STEPS; i++){
				if (i > GuardianShapes.easeOut(k * 2.5D) * STEPS) break;
				quad(t, cam, i, i + 1, -half, half, c, 0, 0.16D + 0.26D * k);
				for (int s = -1; s <= 1; s += 2) quad(t, cam, i, i + 1, s * half - 0.12D, s * half + 0.12D, c, 0.5D, 0.95D);
			}
			// arrows that run the way it will come
			for (int i = 0; i < 6; i++){
				double at = ((i + age() * 3.0D) % 6) / 6 * STEPS, a = Math.min(STEPS, at + 0.7D);
				double[] tip = place(a, 0), l = place(at, -2.6D), r = place(at, 2.6D), in = place(Math.min(STEPS, at + 0.25D), 0);
				GuardianDraw.colour(t, GuardianDraw.WHITE, 1, 0.55D * k);
				for (double[] p : new double[][]{l, in, tip, tip, tip, in, r, r}) t.addVertex(p[0] - cam[0], p[1] + 0.10D - cam[1], p[2] - cam[2]);
			}
			t.draw();
		}

		private double[] place(double step, double side){
			double k = step / STEPS;
			return new double[]{lane[0] + dx * length * k - dz * side, foot(k), lane[1] + dz * length * k + dx * side};
		}

		private void quad(Tessellator t, double[] cam, double from, double to, double left, double right, float[] c, double white, double alpha){
			GuardianDraw.colour(t, c, white, alpha);
			for (double[] p : new double[][]{place(from, left), place(from, right), place(to, right), place(to, left)}) t.addVertex(p[0] - cam[0], p[1] + 0.08D - cam[1], p[2] - cam[2]);
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			if (!flies()) return;
			double[] p = bird(age());
			GuardianDraw.colour(t, tint, 0.3D, 0.75D);
			GuardianDraw.sprite(t, view, p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], 11, 0);
		}

		@Override
		double dark(){
			return flies() ? 0.45D * GuardianShapes.clamp(age() / 0.3D) : 0;
		}
	}

	/** He is a star that falls into itself: everything goes to it, and then everything goes away from it. */
	static final class Nova extends Fire {
		final int boss;
		private double left = 1, shownLeft = 1, over = -1;
		private boolean burst;
		private final int seed;

		Nova(int boss, int seed, double x, double y, double z, int hue){
			super(hue);
			this.boss = boss;
			this.seed = seed;
			this.x = x;
			this.y = y;
			this.z = z;
			life = 12;
		}

		@Override
		boolean warns(){
			return true;
		}

		void dim(double left){
			this.left = left;
		}

		void end(boolean burst){
			if (over >= 0) return;
			over = age();
			this.burst = burst;
			life = over + (burst ? 2.2D : 0.8D);
		}

		private double along(){
			return GuardianShapes.clamp((tick() - FireRules.NOVA_PULL * 0.6D) / (FireRules.NOVA_BURST - FireRules.NOVA_PULL * 0.6D));
		}

		private double size(){
			double k = along(), r = FireRules.NOVA_SIZE * (0.35D * GuardianShapes.smooth(k * 5) + 0.65D * k) * (0.5D + 0.5D * shownLeft);
			// in the last moment it falls into itself
			if (tick() > FireRules.NOVA_BURST - 9) r *= 1 - 0.85D * GuardianShapes.easeIn((tick() - FireRules.NOVA_BURST + 9) / 8.0D);
			if (over < 0) return r;
			double since = age() - over;
			return burst ? 40 * GuardianShapes.easeOut(since / 0.35D) : r * (1 - GuardianShapes.clamp(since / 0.3D));
		}

		@Override
		void tick(World world){
			EntityFireGuardian b = boss(boss);
			if (over < 0 && tick() > 8 && !doing(boss, BossActions.DOMAIN)) end(false);
			if (over >= 0) return;
			if (b != null){
				x = b.posX;
				y = b.posY;
				z = b.posZ;
			}
			shownLeft += (left - shownLeft) * 0.2D;
			double k = along();
			for (int i = GuardianBits.many(8 + (int)(10 * k)); i > 0; i--) GuardianBits.inward(x, y + FireRules.NOVA_UP, z, 22, 0.55D, 0.10D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
		}

		@Override
		void stones(Tessellator t, double[] cam){
			if (over >= 0) return;
			// pieces of the arena that go around it, nearer and nearer
			double k = along();
			for (int i = 0; i < 46; i++){
				double born = h(seed, i, 1) * 0.75D, g = GuardianShapes.clamp((k - born) / 0.25D);
				if (g <= 0 || g >= 1) continue;
				double a = h(seed, i, 2) * Math.PI * 2 + g * (3 + 2 * h(seed, i, 3)) + age() * 0.4D, r = GuardianShapes.lerp(24, 2.4D, GuardianShapes.easeIn(g)), high = FireRules.NOVA_UP * GuardianShapes.easeOut(g) + 5 * (h(seed, i, 4) - 0.3D) * Math.sin(Math.PI * g);
				double[] m = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(x + Math.cos(a) * r - cam[0], y + high - cam[1], z + Math.sin(a) * r - cam[2]), 1, g * 500), 0, g * 380);
				double s = (0.4D + 0.9D * h(seed, i, 5)) * Math.min(1, g * 8) * (1 - 0.6D * g) * GuardianShapes.clamp((Math.sqrt(m[3] * m[3] + m[7] * m[7] + m[11] * m[11]) - 2.0D) / 6.0D);
				if (s < 0.02D) continue;
				GuardianRock.cube(t, m, s, s * 0.8D, s * 0.9D, FireScenes.rock(i % 2 == 0), true);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double r = size();
			if (r < 0.05D || over >= 0 && burst && age() - over > 0.35D) return;
			double[] c = {x - cam[0], y + FireRules.NOVA_UP - cam[1], z - cam[2]};
			if (over < 0){
				// rivers of fire that run to it over the ground
				FireInk fire = new FireInk();
				for (int i = 0; i < 56; i++){
					double g = (h(seed, i, 7) + age() * 0.55D) % 1.0D, a = h(seed, i, 8) * Math.PI * 2 + g * 1.2D, q = GuardianShapes.lerp(FireRules.ARENA - 2, r * 0.6D, g);
					fire.lick(x + Math.cos(a) * q - cam[0], y - cam[1], z + Math.sin(a) * q - cam[2], 0.5D * Math.sin(Math.PI * g), 2.3D * Math.sin(Math.PI * g), i);
				}
				fire.draw(t, ink, 1);
			}
			double open = over < 0 ? GuardianShapes.smooth((along() - 0.12D) / 0.35D) : 0;
			disc(t, c, r, ink, age(), open, false);
			star(t, c, r, ink, age() * (1 + 2 * along()), over < 0 ? y - cam[1] : -1.0E6D);
			disc(t, c, r, ink, age(), open, true);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double[] c = {x - cam[0], y + FireRules.NOVA_UP - cam[1], z - cam[2]};
			if (over >= 0){
				double k = (age() - over) / 1.4D;
				if (!burst || k >= 1) return;
				for (int i = 0; i < 3; i++){
					double q = GuardianShapes.clamp(k * 1.5D - i * 0.2D), far = 48 * GuardianShapes.easeOut(q);
					if (q <= 0 || q >= 1) continue;
					GuardianDraw.wall(t, c[0], y - cam[1], c[2], far * 0.94D, far, 13 - 3 * i, tint, 0.5D, 0.85D * (1 - q), FireInk.frame());
					GuardianDraw.ring(t, c[0], y + 0.2D + 0.1D * i - cam[1], c[2], far * 0.8D, far, tint, 0.6D, 0, 0.9D * (1 - q));
				}
				return;
			}
			double k = along(), r = size(), last = GuardianShapes.clamp((tick() - FireRules.NOVA_BURST + 12) / 12.0D);
			corona(t, c, r, tint, age() * 1.5D, 0.6D + 0.4D * k);
			if (last > 0){
				// it is only a point now, and its light cuts the sky
				double[][] v = GuardianDraw.view();
				t.startDrawingQuads();
				for (int i = 0; i < 4; i++){
					double a = i * Math.PI / 4, far = (i == 0 ? 46 : i == 2 ? 20 : 9) * GuardianShapes.easeOut(last), q = Math.cos(a) * far, s = Math.sin(a) * far;
					for (int e = -1; e <= 1; e += 2) GuardianDraw.beam(t, c, new double[]{c[0] + (v[0][0] * q + v[1][0] * s) * e, c[1] + (v[0][1] * q + v[1][1] * s) * e, c[2] + (v[0][2] * q + v[1][2] * s) * e}, 0.55D, 0.02D, tint, 0.8D, 0.95D);
				}
				t.draw();
			}
			GuardianDraw.ring(t, c[0], y + 0.06D - cam[1], c[2], 0, FireRules.NOVA_SIZE * k + 1, GuardianDraw.DANGER, 0.1D, 0.35D, 0.25D);
			for (int i = 0; i < 4; i++){
				// rings that shrink: the pull
				double g = (i / 4.0D + age() * (0.4D + 0.5D * k)) % 1.0D, far = FireRules.ARENA * (1 - g);
				GuardianDraw.ring(t, c[0], y + 0.08D - cam[1], c[2], far * 0.95D, far, tint, 0.3D, 0.1D * g, 0.85D * g);
			}
			t.startDrawingQuads();
			for (int i = 0; i < 2; i++){
				double tilt = 0.35D + 0.5D * i, a = age() * (0.7D + 0.4D * i) * (i % 2 == 0 ? 1 : -1);
				double[] u = {Math.cos(a), 0, Math.sin(a)}, v = {-Math.sin(a) * Math.cos(tilt), Math.sin(tilt), Math.cos(a) * Math.cos(tilt)};
				seal(t, c[0], c[1], c[2], u, v, r * (1.42D + 0.25D * i), age() * 2, tint, 0.4D, 0.7D);
			}
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			if (over >= 0 && age() - over > 0.4D) return;
			GuardianDraw.colour(t, tint, 0.1D, FireSheet.ready() ? 0.20D : 0.38D);
			GuardianDraw.sprite(t, view, x - cam[0], y + FireRules.NOVA_UP - cam[1], z - cam[2], Math.min(28, size() * 3.2D), 0.1D * age());
		}

		@Override
		double dark(){
			return over < 0 ? 0.88D * GuardianShapes.clamp(tick() / 24.0D) : 0.88D * (1 - GuardianShapes.clamp((age() - over) / 0.6D));
		}
	}

	// ---------------------------------------------------------------- cold, and the end

	/** His fire is out: steam, until it catches again. */
	static final class Steam extends Fire {
		private final int boss;

		Steam(int boss, double x, double y, double z){
			super(0);
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			life = FireRules.OUT_END / 20.0D + 0.5D;
		}

		@Override
		void tick(World world){
			EntityFireGuardian b = boss(boss);
			if (b == null || age() > 0.6D && !b.isOut()){
				life = 0;
				return;
			}
			x = b.posX;
			y = b.posY;
			z = b.posZ;
			int n = age() < 0.5D ? 9 : 2;
			// embers fall out of his cracks while the coal dies, and rise again when it wakes
			double wakes = GuardianShapes.clamp((tick() - FireRules.OUT_END * 0.55D) / (FireRules.OUT_END * 0.45D));
			if (random() < 0.25D + wakes) sparks(x, y + 2.5D, z, 1.2D, 1 + (int)(4 * wakes), 0.5D + 3 * wakes, FireInk.light(b.life()));
			for (int i = GuardianBits.many(n); i > 0; i--) GuardianBits.dust(b.posX + GuardianBits.jitter(1.8D), b.posY + 1.2D + 3.9D * random(), b.posZ + GuardianBits.jitter(1.8D), GuardianBits.jitter(1.6D), 2.2D + 2 * random(), GuardianBits.jitter(1.6D), 1.5D, 0.5D, i % 3 == 0 ? FireInk.ASH : FireInk.STEAM);
		}

		/** The coal in his chest, that beats faster and faster until he catches again. */
		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			EntityFireGuardian b = boss(boss);
			if (b == null || !b.isOut()) return;
			double k = GuardianShapes.clamp(tick() / FireRules.OUT_END), beat = Math.pow(0.5D + 0.5D * Math.sin(tick() * (0.35D + 0.55D * k * k) * (1 + k)), 3), yaw = Math.toRadians(b.bodyYaw);
			GuardianDraw.colour(t, FireInk.light(b.life()), 0.2D, (0.15D + 0.75D * k) * (0.35D + 0.65D * beat));
			GuardianDraw.sprite(t, view, x - Math.sin(yaw) * 3.0D - cam[0], y + 2.4D - cam[1], z + Math.cos(yaw) * 3.0D - cam[2], (1.2D + 2.2D * k) * (0.7D + 0.5D * beat), 0);
		}
	}

	/** He burns down to a coal, and what he was goes up as a bird. */
	static final class Death extends Fire {
		private double burst = -1;

		Death(double x, double y, double z, int hue){
			super(hue);
			this.x = x;
			this.y = y;
			this.z = z;
			life = FireRules.DIE_BURST / 20.0D + 3.2D;
		}

		@Override
		boolean warns(){
			return true;
		}

		private double since(){
			return age() - FireRules.DIE_BURST / 20.0D;
		}

		@Override
		void tick(World world){
			double tick = tick();
			if (tick < 60) for (int i = GuardianBits.many(2); i > 0; i--) GuardianBits.dust(x + GuardianBits.jitter(1.5D), y + 1.5D + 3 * random(), z + GuardianBits.jitter(1.5D), GuardianBits.jitter(1), 1.6D, GuardianBits.jitter(1), 1.1D, 0.32D, i % 2 == 0 ? FireInk.ASH : FireInk.STEAM);
			else if (tick < FireRules.DIE_BURST) for (int i = GuardianBits.many(10); i > 0; i--) GuardianBits.inward(x, y + 3.0D, z, 12, 0.4D, 0.08D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			if (burst < 0 && since() >= 0){
				burst = age();
				EarthEffects.add(new EarthScenes.Blow(x, y, z, 1.6D, tint));
				EarthEffects.add(new Bloom(x, y + 1, z, 2.0D, hue));
				EarthEffects.add(new Pillar(x, y, z, 2.0D, hue));
				EarthEffects.add(new EarthScenes.Cracks(world, 7, x, y, z, 12, 11, tint, 4));
				GuardianScreen.hit(x, y + 2, z, 1.1D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 48), tint);
			}
			if (since() > 0){
				double[] p = bird(since());
				sparks(p[0], p[1], p[2], 2.0D, 11, -1.5D, tint);
			}
		}

		/** Up in a spiral, wider and wider. */
		private double[] bird(double s){
			double a = s * 2.6D, r = 3.2D * GuardianShapes.smooth(s / 1.2D);
			return new double[]{x + Math.cos(a) * r - r * 0.4D, y + 2.0D + 5.5D * s + 1.6D * s * s, z + Math.sin(a) * r};
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double s = since();
			if (s <= 0) return;
			double[] p = bird(s), q = bird(s + 0.05D), d = GuardianShapes.unit(new double[]{q[0] - p[0], q[1] - p[1], q[2] - p[2]});
			FireInk fire = new FireInk();
			fire.bird(p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], d, 4.2D * GuardianShapes.overshoot(s / 0.5D), 0.5D + 0.5D * Math.sin(s * 9));
			fire.draw(t, ink, 1 - GuardianShapes.smooth((s - 2.2D) / 0.9D));
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double tick = tick(), k = GuardianShapes.clamp((tick - 60) / 44.0D);
			if (k <= 0 || since() > 0) return;
			t.startDrawingQuads();
			seal(t, x - cam[0], y + 0.07D - cam[1], z - cam[2], X, Z, 8.4D * GuardianShapes.overshoot(k * 1.6D), age(), tint, 0.3D, 0.9D);
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double s = since();
			if (s <= 0 || s > 2.8D) return;
			double[] p = bird(s);
			GuardianDraw.colour(t, tint, 0.3D, 0.7D * (1 - s / 2.8D));
			GuardianDraw.sprite(t, view, p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], 8, 0);
		}

		@Override
		double dark(){
			return 0.7D * GuardianShapes.clamp(tick() / 30.0D) * (1 - GuardianShapes.clamp(since() / 1.2D));
		}
	}

	// ---------------------------------------------------------------- his helm, on someone else

	/** The breath of whoever wears the helm: it follows their eyes, and is thinner to those same eyes. */
	static final class HelmBreath extends Fire {
		private static final double LASTS = 0.55D, FIRE = FireHelmRules.BREATH_FIRE / 20.0D, STOP = FireHelmRules.BREATH_STOP / 20.0D;
		final int wearer;
		private final double length;
		private double ended = STOP;
		private double[] mouth, dir;
		private final List<double[]> puffs = new ArrayList<double[]>();

		HelmBreath(int wearer, double x, double y, double z, int hue){
			super(hue);
			this.wearer = wearer;
			this.x = x;
			this.y = y;
			this.z = z;
			length = FireHelmRules.breathLength(hue);
			life = STOP + LASTS;
		}

		void end(){
			ended = Math.min(ended, age());
		}

		private boolean burns(){
			return age() >= FIRE && age() < ended;
		}

		/** Whether the camera is behind the visor. */
		private boolean own(){
			Minecraft mc = Minecraft.getMinecraft();
			return mc.renderViewEntity != null && mc.renderViewEntity.getEntityId() == wearer && mc.gameSettings.thirdPersonView == 0;
		}

		/** Where the mouth is in this frame. */
		private boolean aim(){
			World world = Minecraft.getMinecraft().theWorld;
			Entity e = world == null ? null : world.getEntityByID(wearer);
			if (!(e instanceof EntityLivingBase)) return false;
			float p = FireEffects.partial, yaw = e.prevRotationYaw + (e.rotationYaw - e.prevRotationYaw) * p, pitch = (float)Math.toRadians(e.prevRotationPitch + (e.rotationPitch - e.prevRotationPitch) * p);
			double[] at = at(e);
			// of oneself the place is that of the eyes, of others that of the feet
			double eyes = e == Minecraft.getMinecraft().thePlayer ? at[1] : at[1] + e.getEyeHeight(), a = Math.toRadians(yaw);
			dir = new double[]{-Math.sin(a) * Math.cos(pitch), -Math.sin(pitch), Math.cos(a) * Math.cos(pitch)};
			mouth = FireHelm.mouth(at[0], eyes, at[2], dir);
			x = at[0];
			y = eyes - 1.6D;
			z = at[2];
			return true;
		}

		@Override
		void tick(World world){
			if (!aim()) end();
			if (age() < FIRE) for (int i = GuardianBits.many(6); i > 0; i--) GuardianBits.inward(mouth[0], mouth[1], mouth[2], 2.4D, 0.25D, 0.035D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			if (!burns()) return;
			double[][] s = ArcaneScenes.across(dir);
			for (int i = 0; i < Math.max(2, GuardianBits.many(4)) && puffs.size() < 90; i++){
				double a = random() * Math.PI * 2, r = Math.tan(Math.toRadians(15)) * Math.sqrt(random()), p = Math.cos(a) * r, q = Math.sin(a) * r;
				double[] d = GuardianShapes.unit(new double[]{dir[0] + s[0][0] * p + s[1][0] * q, dir[1] + s[0][1] * p + s[1][1] * q, dir[2] + s[0][2] * p + s[1][2] * q});
				double far = length * (0.75D + 0.3D * random());
				MovingObjectPosition hit = world.rayTraceBlocks(Vec3.createVectorHelper(mouth[0], mouth[1], mouth[2]), Vec3.createVectorHelper(mouth[0] + d[0] * far, mouth[1] + d[1] * far, mouth[2] + d[2] * far));
				if (hit != null) far = Math.max(0.3D, Math.sqrt(hit.hitVec.squareDistanceTo(mouth[0], mouth[1], mouth[2])) - 0.15D);
				puffs.add(new double[]{mouth[0], mouth[1], mouth[2], d[0], d[1], d[2], far, age() - random() * 0.05D, 0.42D + 0.45D * random(), GuardianBits.RANDOM.nextInt(900)});
			}
			if (GuardianBits.many(3) > 0) sparks(mouth[0] + dir[0] * length * 0.6D, mouth[1] + dir[1] * length * 0.6D, mouth[2] + dir[2] * length * 0.6D, 1.2D, 2, 2, tint);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			boolean own = own();
			FireInk fire = new FireInk();
			double age = age();
			for (int i = puffs.size() - 1; i >= 0; i--){
				double[] p = puffs.get(i);
				double k = (age - p[7]) / LASTS;
				if (k >= 1){
					puffs.remove(i);
					continue;
				}
				double g = p[6] * GuardianShapes.easeOut(k * 0.95D) * 1.02D, rise = 0.5D * k * k;
				fire.puff(p[0] + p[3] * g - cam[0], p[1] + p[4] * g + rise - cam[1], p[2] + p[5] * g - cam[2], p[8] * (0.30D + 1.35D * Math.min(1, k * 1.5D)) * (own ? 0.6D : 1), k * k * 0.95D, (long)p[9]);
			}
			if (!own && burns() && aim()){
				double[] c = {mouth[0] - cam[0], mouth[1] - cam[1], mouth[2] - cam[2]}, side = GuardianShapes.unit(GuardianShapes.cross(dir, c));
				for (int i = -2; i <= 2; i++) fire.flame(c[0] + side[0] * i * 0.07D, c[1] + side[1] * i * 0.07D, c[2] + side[2] * i * 0.07D, side, GuardianShapes.unit(new double[]{dir[0] + side[0] * i * 0.10D, dir[1] + side[1] * i * 0.10D, dir[2] + side[2] * i * 0.10D}), 0.26D, 3 + 2.8D * FireInk.flick(i + 2, 1), 0);
			}
			fire.draw(t, ink, own ? 0.7D : 1);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			if (!burns() || !aim()) return;
			boolean own = own();
			double[] c = {mouth[0] - cam[0], mouth[1] - cam[1], mouth[2] - cam[2]};
			double[][] s = ArcaneScenes.across(dir);
			t.startDrawingQuads();
			if (!own) GuardianDraw.beam(t, c, new double[]{c[0] + dir[0] * length, c[1] + dir[1] * length, c[2] + dir[2] * length}, 0.16D, 3.6D, tint, 0.05D, 0.14D);
			if (!FireSheet.ready()) for (int i = 0; i < 4; i++){
				double g = (i / 4.0D + age() * 1.9D) % 1.0D, far = length * g;
				if (own && far < 2) continue;
				GuardianDraw.colour(t, tint, 0.55D, (own ? 0.25D : 0.7D) * (1 - g) * Math.min(1, g * 6));
				loop(t, c[0] + dir[0] * far, c[1] + dir[1] * far, c[2] + dir[2] * far, s[0], s[1], 0.3D + far * 0.33D, 0.05D + 0.06D * g, 28, 0);
			}
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			if (own() || age() > ended || !aim()) return;
			GuardianDraw.colour(t, tint, 0.5D, 0.8D);
			GuardianDraw.sprite(t, view, mouth[0] - cam[0], mouth[1] - cam[1], mouth[2] - cam[2], (burns() ? 1.0D : 0.2D + 0.9D * GuardianShapes.clamp(age() / FIRE)) * (0.9D + 0.2D * FireInk.flick(1, 1)), 0);
		}
	}

	/** Whoever was dead comes out of the fire: a great bird opens around them, goes up in a spiral, and is gone. */
	static final class Reborn extends Fire {
		private static final double OPEN = 0.55D;
		private final int seed;

		Reborn(int seed, double x, double y, double z){
			super(FireHelmRules.STAR);
			this.seed = seed;
			this.x = x;
			this.y = y;
			this.z = z;
			life = 3.0D;
		}

		private double[] bird(double s){
			double a = s * 2.8D + seed, r = 2.4D * GuardianShapes.smooth(s / 1.2D);
			return new double[]{x + (Math.cos(a) - Math.cos(seed)) * r, y + 1.4D + 5.0D * s + 1.8D * s * s, z + (Math.sin(a) - Math.sin(seed)) * r};
		}

		@Override
		void tick(World world){
			double s = age() - OPEN;
			if (s < 0) return;
			double[] p = bird(s);
			sparks(p[0], p[1], p[2], 1.2D, 8, -1.5D, tint);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double s = Math.max(0, age() - OPEN), size = 2.6D * GuardianShapes.overshoot(age() / 0.35D);
			double[] p = bird(s), q = bird(s + 0.05D), d = GuardianShapes.unit(new double[]{q[0] - p[0], q[1] - p[1], q[2] - p[2]});
			FireInk fire = new FireInk();
			fire.bird(p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], d, size, 0.5D + 0.5D * Math.sin(age() * 9));
			fire.draw(t, ink, 1 - GuardianShapes.smooth((s - 1.6D) / 0.8D));
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / 1.2D;
			if (k >= 1) return;
			t.startDrawingQuads();
			seal(t, x - cam[0], y + 0.07D - cam[1], z - cam[2], X, Z, FireHelmRules.BLAST_REACH * 0.55D * GuardianShapes.overshoot(k * 2.2D), age(), tint, 0.3D, 0.9D * (1 - GuardianShapes.smooth((k - 0.5D) * 2)));
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double s = Math.max(0, age() - OPEN);
			double[] p = bird(s);
			GuardianDraw.colour(t, tint, 0.3D, 0.6D * GuardianShapes.clamp(1 - s / 2.2D));
			GuardianDraw.sprite(t, view, p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], 5, 0);
		}
	}
}

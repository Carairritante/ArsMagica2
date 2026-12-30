package am2.client.guardian;

import am2.AMCore;
import am2.bosses.BossActions;
import am2.bosses.EntityNatureGuardian;
import am2.bosses.earth.EarthShow;
import am2.bosses.nature.NatureRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** Each thing the Nature Guardian does to the ground and the air, as a picture that knows its own age. All of it is drawn by code. */
final class NatureScenes {
	private static final float[] INK = {0.05F, 0.03F, 0.02F};
	private static final double TAU = Math.PI * 2;

	private NatureScenes(){}

	/** What flies up from snow. */
	private static final float[] POWDER = {0.86F, 0.93F, 1.0F};

	private static double h(long seed, int a, int b){
		return GuardianShapes.hash(seed, a, b);
	}

	private static long frame(){
		return (long)Math.floor(GuardianDraw.now() * 12.0D);
	}

	private static double random(){
		return GuardianBits.RANDOM.nextDouble();
	}

	static EntityNatureGuardian boss(int id){
		World world = Minecraft.getMinecraft().theWorld;
		Entity e = world == null ? null : world.getEntityByID(id);
		return e instanceof EntityNatureGuardian && !e.isDead ? (EntityNatureGuardian)e : null;
	}

	static boolean doing(int id, BossActions action){
		EntityNatureGuardian b = boss(id);
		return b != null && b.getHealth() > 0 && b.getCurrentAction() == action;
	}

	/** Where he is in this frame. */
	private static double[] at(EntityNatureGuardian b){
		float p = ArcaneEffects.partial;
		return new double[]{b.lastTickPosX + (b.posX - b.lastTickPosX) * p, b.lastTickPosY + (b.posY - b.lastTickPosY) * p, b.lastTickPosZ + (b.posZ - b.lastTickPosZ) * p};
	}

	/** Bark, for the roots that come out of the ground. */
	static GuardianRock.Look bark(World world, double x, double y, double z){
		GuardianRock.Look look = new GuardianRock.Look();
		look.block = Blocks.log;
		look.meta = 0;
		look.r = 0.95F;
		look.g = 0.82F;
		look.b = 0.66F;
		look.light = Blocks.stone.getMixedBrightnessForBlock(world, MathHelper.floor_double(x), MathHelper.floor_double(y + 0.5D), MathHelper.floor_double(z));
		if ((look.light & 0xFFFF) < 0x70) look.light = look.light & 0xFFFF0000 | 0x70;
		return look;
	}

	/** Snow that lies on the wood, or ice that hangs from it. */
	static GuardianRock.Look snow(GuardianRock.Look on, boolean ice){
		GuardianRock.Look look = new GuardianRock.Look();
		look.block = Blocks.snow;
		look.light = on.light;
		if (!ice) return look;
		look.r = 0.62F;
		look.g = 0.88F;
		look.b = 1.10F;
		return look;
	}

	// ---------------------------------------------------------------- leaves

	/** A leaf, or a petal: a folded shape in two flat shades. Inside a batch of triangles. */
	private static void leaf(Tessellator t, double x, double y, double z, double a, double b, double size, float[] c, double light, double alpha){
		// one right before the eye would cover the fight
		size *= GuardianShapes.clamp((Math.sqrt(x * x + y * y + z * z) - 0.9D) / 1.8D);
		if (size <= 0) return;
		double ux = Math.cos(a), uz = Math.sin(a), vx = -Math.sin(a) * Math.sin(b), vy = Math.cos(b), vz = Math.cos(a) * Math.sin(b);
		double face = 0.82D + 0.18D * Math.sin(b * 2 + a);
		for (int s = -1; s <= 1; s += 2){
			double k = light * face * (s > 0 ? 1.0D : 0.74D);
			t.setColorRGBA_F((float)(c[0] * k), (float)(c[1] * k), (float)(c[2] * k), (float)alpha);
			t.addVertex(x + vx * size * 1.5D, y + vy * size * 1.5D, z + vz * size * 1.5D);
			t.addVertex(x + ux * size * 0.68D * s, y + 0.12D * size, z + uz * size * 0.68D * s);
			t.addVertex(x - vx * size, y - vy * size, z - vz * size);
		}
	}

	/** Leaves in the air: thrown out of a place, or drawn into it. They flutter as they fall. */
	static final class Leaves extends EarthScenes.Scene {
		private final List<double[]> all = new ArrayList<double[]>();
		private final float[][] colours;
		private final boolean drawn;
		private double floor = -1000;

		private Leaves(double x, double y, double z, double life, float[][] colours, boolean drawn){
			this.x = x;
			this.y = y;
			this.z = z;
			this.life = life;
			this.colours = colours;
			this.drawn = drawn;
		}

		/** Out to every side. */
		static Leaves thrown(double x, double y, double z, double wide, int count, double speed, double up, double life, float[][] colours){
			Leaves l = new Leaves(x, y, z, life, colours, false);
			for (int i = GuardianBits.many(count); i > 0; i--){
				double a = random() * TAU, v = speed * (0.3D + 0.7D * random());
				l.put(x + Math.cos(a) * wide * random(), y + GuardianBits.jitter(0.7D), z + Math.sin(a) * wide * random(), Math.cos(a) * v, up * (0.3D + 0.9D * random()), Math.sin(a) * v, 0.1D * random());
			}
			return l;
		}

		Leaves on(double floor){
			this.floor = floor + 0.04D;
			return this;
		}

		private void put(double px, double py, double pz, double vx, double vy, double vz, double delay){
			all.add(new double[]{px, py, pz, vx, vy, vz, random() * 9, 0.10D + 0.08D * random(), delay, life * (0.55D + 0.45D * random()) - delay, random()});
		}

		/** One leaf that begins there and then. */
		void from(double px, double py, double pz, double vx, double vy, double vz){
			put(px, py, pz, vx, vy, vz, age());
		}

		/** From all around, curling, into a point. */
		static Leaves into(double x, double y, double z, double far, int count, double over, double each, float[][] colours){
			Leaves l = new Leaves(x, y, z, over + each + 0.05D, colours, true);
			for (int i = GuardianBits.many(count); i > 0; i--){
				double a = random() * TAU, r = far * (0.5D + 0.5D * random());
				l.all.add(new double[]{x + Math.cos(a) * r, y - 1.5D + 4 * random(), z + Math.sin(a) * r, 0, 1.0D + 1.5D * random(), 0, random() * 9, 0.10D + 0.08D * random(), over * random(), each, random()});
			}
			return l;
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double age = age(), light = 0.35D + 0.65D * GuardianBits.day(Minecraft.getMinecraft());
			t.startDrawing(GL11.GL_TRIANGLES);
			for (double[] s : all){
				double since = age - s[8], k = since / s[9];
				if (since <= 0 || k >= 1) continue;
				double px, py, pz, size = s[7] * Math.min(1, k * 9) * Math.min(1, (1 - k) * 4), turn = s[6] + age * 2.6D, fold = 0.9D * Math.sin(age * 3.6D + s[6]);
				if (drawn){
					double e = GuardianShapes.easeIn(k) * 0.5D + 0.5D * k, r = Math.hypot(s[0] - x, s[2] - z) * (1 - e), a = Math.atan2(s[2] - z, s[0] - x) + 2.6D * e;
					px = x + Math.cos(a) * r;
					py = GuardianShapes.lerp(s[1], y, e) + s[4] * Math.sin(Math.PI * k);
					pz = z + Math.sin(a) * r;
				}else {
					double run = (1 - Math.exp(-2.1D * since)) / 2.1D, sway = 0.4D * Math.min(1, since) * Math.sin(since * 2.2D + s[6]);
					px = s[0] + s[3] * run + sway;
					py = s[1] + s[4] * run - 0.95D * since * Math.min(1, since) + 0.14D * Math.sin(since * 4.4D + s[6]);
					pz = s[2] + s[5] * run + sway * Math.cos(s[6]);
					if (py < floor){
						// it lies where it fell
						py = floor + 0.01D * s[10];
						fold = 1.45D;
						turn = s[6];
					}
				}
				leaf(t, px - cam[0], py - cam[1], pz - cam[2], turn, fold, size, colours[(int)(s[10] * colours.length)], light, 1);
			}
			t.draw();
		}
	}

	/** As long as he lives, the air around him is of his season. */
	static final class Season extends EarthScenes.Scene {
		final int boss;
		private float[][] colours = {GuardianDraw.WHITE};
		private double seen = GuardianDraw.now(), wind, frost, fallen, burning;

		Season(int boss){
			this.boss = boss;
			life = 1.0E9D;
		}

		@Override
		void tick(World world){
			EntityNatureGuardian b = NatureScenes.boss(boss);
			if (b == null || b.getHealth() <= 0){
				life = Math.min(life, age() + 2.5D);
				return;
			}
			x = b.posX;
			z = b.posZ;
			if (!b.isHidden()) y = b.posY;
			if (b.getArena().isOpen()){
				x = b.getArena().x();
				z = b.getArena().z();
			}
			if (b.getCurrentAction() != BossActions.ENRAGING) colours = NatureBody.leaves(b);
			seen = GuardianDraw.now();
			wind += b.isEnraged() ? 0.055D : 0.025D;
			burn(b);
			fallen += ((b.isEnraged() && !b.isWinter() ? 1 : 0) - fallen) * 0.05D;
			frost += ((b.isWinter() && b.getCurrentAction() != BossActions.ENRAGING ? 1 : 0) - frost) * 0.06D;
		}

		/** The shield burns more the less is left of it. */
		private void burn(EntityNatureGuardian b){
			int left = b.shieldLeft();
			burning = left <= 0 || left >= NatureRules.SHIELD_FULL || b.isHidden() ? 0 : 1 - left / (double)NatureRules.SHIELD_FULL;
			if (left <= 0 || left > NatureRules.SHIELD_FULL - 6 || b.isHidden()) return;
			double yaw = Math.toRadians(b.bodyYaw), fx = -Math.sin(yaw), fz = Math.cos(yaw);
			for (int i = GuardianBits.many(left > 6 ? 2 : 5); i > 0; i--){
				double side = GuardianBits.jitter(0.9D) - 0.35D;
				GuardianBits.mote(b.posX + fx * 1.1D - fz * (side - 0.7D), b.posY + 1.1D + 2.2D * random(), b.posZ + fz * 1.1D + fx * (side - 0.7D), GuardianBits.jitter(0.4D), 1.5D + 1.5D * random(), GuardianBits.jitter(0.4D), 0.7D, 0.10D, i % 3 == 0 ? GuardianDraw.GOLD : GuardianDraw.EMBER);
			}
		}

		/** In winter the ground goes white. */
		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = frost * GuardianShapes.clamp((life - age()) / 2.0D);
			if (k > 0.02D) GuardianDraw.ring(t, x - cam[0], y + 0.04D - cam[1], z - cam[2], 0, 18.0D * k, NatureBody.FROST, 0.4D, 0.20D * k, 0.02D);
			flames(t, cam);
		}

		/** Tongues of fire up the face of the shield, that jump like a drawing. */
		private void flames(Tessellator t, double[] cam){
			EntityNatureGuardian b = burning > 0 ? NatureScenes.boss(boss) : null;
			if (b == null || b.getHealth() <= 0) return;
			double[] p = at(b);
			double yaw = Math.toRadians(b.bodyYaw), fx = -Math.sin(yaw), fz = Math.cos(yaw), k = 0.45D + 0.55D * burning;
			double[] side = {-fz, 0, fx}, up = {0, 1, 0};
			t.startDrawingQuads();
			for (int layer = 0; layer < 2; layer++) for (int i = 0; i < 9; i++){
				double q = (i - 4) / 4.0D * 0.75D, tall = (0.7D + 1.3D * h(frame(), i, 7)) * k * (layer == 0 ? 1 : 0.55D), foot = 1.0D + 0.9D * h(5, i, 2);
				double[] f = {p[0] + fx * (1.25D + 0.04D * layer) + fz * 1.05D + side[0] * q - cam[0], p[1] + foot - cam[1], p[2] + fz * (1.25D + 0.04D * layer) - fx * 1.05D + side[2] * q - cam[2]};
				GuardianDraw.colour(t, layer == 0 ? GuardianDraw.EMBER : GuardianDraw.GOLD, layer * 0.4D, 0.8D);
				GuardianDraw.flame(t, f, side, up, (layer == 0 ? 0.24D : 0.13D) * k, tall, 0.35D * (h(frame(), i, 9) - 0.5D));
			}
			t.draw();
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double left = 1 - GuardianShapes.clamp((GuardianDraw.now() - seen - 0.4D) / 2.0D), in = GuardianShapes.clamp(age() / 2.5D), light = 0.35D + 0.65D * GuardianBits.day(Minecraft.getMinecraft());
			t.startDrawing(GL11.GL_TRIANGLES);
			int count = (int)((AMCore.config.LowGFX() ? 24 : 80) * (1 + 0.9D * frost));
			for (int i = count; i > 0; i--){
				double k = (age() * (0.10D + 0.07D * h(8, i, 1)) + h(8, i, 2)) % 1.0D, turn = Math.floor(age() * (0.10D + 0.07D * h(8, i, 1)) + h(8, i, 2));
				double a = h(i, (int)turn, 3) * TAU, r = 17 * Math.sqrt(h(i, (int)turn, 4)), px = x + Math.cos(a) * r + 2.2D * Math.sin(k * 6 + i) + Math.sin(wind) * 2 * k, pz = z + Math.sin(a) * r + 2.2D * Math.cos(k * 5 + i) + Math.cos(wind) * 2 * k;
				leaf(t, px - cam[0], y + 8 * (1 - k) - cam[1], pz - cam[2], i + age() * 1.9D, Math.sin(age() * 2.4D + i), 0.13D * Math.min(1, Math.min(k, 1 - k) * 9) * left * in, colours[i % colours.length], light, 1);
			}
			// in autumn they stay where they fell
			for (int i = fallen > 0.03D && !AMCore.config.LowGFX() ? 170 : 0; i > 0; i--){
				double a = h(9, i, 1) * TAU, r = 1.5D + 16 * Math.sqrt(h(9, i, 2)), size = 0.17D * fallen * (0.6D + 0.8D * h(9, i, 3)) * left;
				leaf(t, x + Math.cos(a) * r - cam[0], y + 0.05D + 0.03D * h(9, i, 4) - cam[1], z + Math.sin(a) * r - cam[2], h(9, i, 5) * TAU, 1.45D + 0.12D * Math.sin(age() + i), size, i % 3 == 0 ? NatureBody.GOLDEN : NatureBody.AUTUMN, light * 0.85D, 1);
			}
			t.draw();
		}
	}

	// ---------------------------------------------------------------- the seal of flowers

	/** A closed line in the shape of a flower. */
	private static void outline(Tessellator t, double x, double y, double z, double r, double deep, int petals, double turn, double thick){
		int n = petals * 14;
		t.startDrawing(GL11.GL_TRIANGLE_STRIP);
		for (int i = 0; i <= n; i++){
			double a = TAU * i / n, k = Math.pow(Math.abs(Math.cos(a * petals / 2)), 0.7D), q = r * (1 - deep + deep * k), c = Math.cos(a + turn), s = Math.sin(a + turn);
			t.addVertex(x + c * (q - thick), y, z + s * (q - thick));
			t.addVertex(x + c * (q + thick), y, z + s * (q + thick));
		}
		t.draw();
	}

	/** Vines in rings, petals that turn against each other: his seal on the ground, out of lines only. */
	static void bloomSeal(Tessellator t, double x, double y, double z, double r, double turn, float[] a, float[] b, double alpha){
		if (r <= 0.02D || alpha <= 0.01D) return;
		GuardianDraw.ring(t, x, y, z, r * 0.985D, r * 1.015D, a, 0.4D, 0.95D * alpha, 0.95D * alpha);
		GuardianDraw.ring(t, x, y, z, r * 0.90D, r * 0.915D, a, 0.2D, 0.8D * alpha, 0.8D * alpha);
		GuardianDraw.ring(t, x, y, z, r * 0.2D, r * 0.9D, a, 0, 0.02D * alpha, 0.26D * alpha);
		glow(b, 0.95D * alpha);
		outline(t, x, y + 0.004D, z, r * 0.86D, 0.62D, 5, turn, r * 0.016D);
		glow(b, 0.7D * alpha);
		outline(t, x, y + 0.004D, z, r * 0.86D, 0.62D, 5, -turn + 0.6D, r * 0.011D);
		glow(a, 0.8D * alpha);
		outline(t, x, y + 0.004D, z, r * 0.42D, 0.35D, 8, -turn * 1.6D, r * 0.014D);
		// leaves between the two rings
		t.startDrawing(GL11.GL_TRIANGLES);
		for (int i = 0; i < 24; i++){
			double q = TAU * i / 24 + turn * 0.5D, c = Math.cos(q), s = Math.sin(q), w = r * 0.035D * (i % 2 == 0 ? 1 : -1);
			GuardianDraw.colour(t, a, 0.35D, 0.9D * alpha);
			t.addVertex(x + c * r * 0.915D, y, z + s * r * 0.915D);
			t.addVertex(x + c * r * 0.95D - s * w, y, z + s * r * 0.95D + c * w);
			t.addVertex(x + c * r * 0.985D - s * w * 2.4D, y, z + s * r * 0.985D + c * w * 2.4D);
		}
		t.draw();
	}

	/** For the strips that carry no colour of their own. */
	private static void glow(float[] c, double alpha){
		GL11.glColor4f(0.3F + 0.7F * c[0], 0.3F + 0.7F * c[1], 0.3F + 0.7F * c[2], (float)GuardianShapes.clamp(alpha));
	}

	// ---------------------------------------------------------------- appearing

	/** The spirits of the dryads go into the ground, roots weave a bud out of it, and it opens. */
	static final class Rise extends EarthScenes.Scene {
		private static final int STRANDS = 14, JOINTS = 13;
		private final GuardianRock.Look bark;
		private int done;

		Rise(World world, double x, double y, double z){
			this.x = x;
			this.y = y;
			this.z = z;
			tint = NatureBody.SPRING;
			life = NatureRules.RISE_END / 20.0D + 0.9D;
			bark = bark(world, x, y + 1, z);
		}

		private double tick(){
			return age() * 20;
		}

		private double fade(){
			return 1 - GuardianShapes.smooth((tick() - NatureRules.RISE_OPEN - 10) / 22.0D);
		}

		@Override
		boolean warns(){
			return true;
		}

		/** A point of a strand. k runs 0..1 from its foot to its tip. */
		private double[] strand(int i, double k){
			double tick = tick(), open = GuardianShapes.easeOut((tick - NatureRules.RISE_OPEN) / 12.0D), sink = GuardianShapes.easeIn((tick - NatureRules.RISE_OPEN - 10) / 20.0D);
			double tall = 5.6D, wide = 0.25D + 1.75D * Math.pow(Math.sin(Math.PI * Math.min(1, 0.10D + 0.90D * k)), 0.7D) * (1 - 0.25D * k);
			double a = TAU * i / STRANDS + (i % 2 == 0 ? 1 : -1) * 1.5D * k * (1 - open), up = tall * k;
			// opened, each falls outward like a petal
			wide = GuardianShapes.lerp(wide, 0.8D + 5.2D * k, open);
			up = GuardianShapes.lerp(up, 2.6D * Math.sin(Math.PI * Math.min(1, k * 1.05D)) * (0.6D + 0.4D * h(4, i, 1)), open) - 3.2D * sink;
			return new double[]{x + Math.cos(a) * wide, y + up, z + Math.sin(a) * wide};
		}

		@Override
		void tick(World world){
			double tick = tick();
			while (done < 6 && tick >= 14 + done * 13){
				done++;
				EarthEffects.add(Leaves.into(x, y + 0.6D + done * 0.6D, z, 9, 26, 0.5D, 0.9D, new float[][]{NatureBody.PETAL, {1, 0.82F, 0.9F}, {0.46F, 0.84F, 0.34F}}));
			}
			if (tick < NatureRules.RISE_OPEN){
				for (int i = GuardianBits.many(3); i > 0; i--){
					double a = random() * TAU, r = 1.2D + 3.4D * random();
					GuardianBits.mote(x + Math.cos(a) * r, y + 0.1D, z + Math.sin(a) * r, 0, 1.6D, 0, 1.4D, 0.05D, i % 2 == 0 ? NatureBody.PETAL : tint);
				}
				if (tick > 24 && (int)tick % 2 == 0){
					double a = random() * TAU;
					GuardianBits.dust(x + Math.cos(a) * 1.6D, y + 0.2D, z + Math.sin(a) * 1.6D, Math.cos(a) * 1.5D, 0.8D, Math.sin(a) * 1.5D, 0.7D, 0.7D, GuardianBits.dust(GuardianRock.ground(world, x, y, z)));
				}
			}
			if (tick > 74 && tick < NatureRules.RISE_OPEN) for (int i = GuardianBits.many(6); i > 0; i--) GuardianBits.inward(x, y + 2.8D, z, 6, 0.35D, 0.06D, i % 2 == 0 ? tint : NatureBody.PETAL);
		}

		@Override
		void stones(Tessellator t, double[] cam){
			double tick = tick(), sink = GuardianShapes.easeIn((tick - NatureRules.RISE_OPEN - 10) / 20.0D), pulse = tick > 74 && tick < NatureRules.RISE_OPEN ? 1 + 0.05D * Math.sin(tick * 0.9D) : 1;
			if (sink >= 1) return;
			for (int i = 0; i < STRANDS; i++){
				double grown = GuardianShapes.easeOut((tick - 20 - 26 * h(4, i, 2)) / 40.0D);
				double[] before = null;
				for (int j = 0; j <= JOINTS; j++){
					double k = j / (double)JOINTS;
					if (k > grown) break;
					double[] p = strand(i, k);
					p[0] = x + (p[0] - x) * pulse;
					p[2] = z + (p[2] - z) * pulse;
					if (before != null) limb(t, cam, before, p, (0.30D - 0.19D * k) * (1 - 0.6D * sink), bark);
					before = p;
				}
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double tick = tick(), f = fade() * GuardianShapes.clamp(tick / 10.0D);
			if (f <= 0) return;
			double cx = x - cam[0], cy = y + 0.05D - cam[1], cz = z - cam[2];
			bloomSeal(t, cx, cy, cz, 5.4D * GuardianShapes.overshoot(tick / 16.0D), age() * 0.7D, tint, NatureBody.PETAL, f);
			GuardianDraw.wall(t, cx, cy, cz, 5.2D, 5.4D, 1.0D, tint, 0.1D, 0.35D * f, frame());
			// light through the roots of the bud
			double full = GuardianShapes.clamp((tick - 60) / 36.0D) * (1 - GuardianShapes.smooth((tick - NatureRules.RISE_OPEN) / 7.0D));
			if (full > 0) GuardianDraw.wall(t, cx, cy, cz, 1.2D, 0.5D, 7 + 4 * full, NatureBody.PETAL, 0.2D, 0.5D * full, frame());
			t.startDrawingQuads();
			// the five of them, down a spiral
			for (int i = 0; i < 5; i++) for (int j = 0; j < 12; j++){
				double[] a = soul(i, tick - j * 1.1D), b = soul(i, tick - (j + 1) * 1.1D);
				if (a == null || b == null) continue;
				GuardianDraw.colour(t, i % 2 == 0 ? tint : NatureBody.PETAL, 0.5D - 0.04D * j, 0.85D * (1 - j / 12.0D));
				GuardianDraw.line(t, minus(a, cam), minus(b, cam), 0.09D * (1 - j / 12.0D), 0.09D * (1 - (j + 1) / 12.0D));
			}
			t.draw();
		}

		private double[] soul(int i, double tick){
			double k = (tick - 2 - i * 5) / 44.0D;
			if (k < 0 || k > 1) return null;
			double a = TAU * i / 5 + 7.5D * k * k, r = 6.5D * (1 - k) + 0.2D;
			return new double[]{x + Math.cos(a) * r, y + 0.4D + 3.6D * (1 - k) * (0.5D + k * 1.4D), z + Math.sin(a) * r};
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			for (int i = 0; i < 5; i++){
				double[] p = soul(i, tick());
				if (p == null) continue;
				GuardianDraw.colour(t, i % 2 == 0 ? tint : NatureBody.PETAL, 0.5D, 1);
				GuardianDraw.sprite(t, view, p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], 0.85D, tick() * 0.1D);
			}
		}

		@Override
		double dark(){
			return 0.6D * fade();
		}
	}

	private static double[] minus(double[] a, double[] cam){
		return new double[]{a[0] - cam[0], a[1] - cam[1], a[2] - cam[2]};
	}

	/** A length of root between two points in the world. */
	private static void limb(Tessellator t, double[] cam, double[] a, double[] b, double half, GuardianRock.Look look){
		double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2], flat = Math.hypot(dx, dz), length = Math.sqrt(flat * flat + dy * dy);
		if (length < 0.01D || half < 0.01D) return;
		double[] m = GuardianShapes.at((a[0] + b[0]) / 2 - cam[0], (a[1] + b[1]) / 2 - cam[1], (a[2] + b[2]) / 2 - cam[2]);
		m = GuardianShapes.turned(GuardianShapes.turned(m, 1, Math.toDegrees(Math.atan2(dx, dz))), 0, Math.toDegrees(Math.atan2(flat, dy)));
		GuardianRock.cube(t, m, half, length / 2 + half * 0.5D, half, look, true);
	}

	// ---------------------------------------------------------------- the scythe

	/** The stroke of a blade: a crescent of ink, then of light, that runs around him and thins out behind. */
	static final class Sweep extends EarthScenes.Scene {
		private final double yaw;
		private final int which;
		private final float[][] colours;
		private boolean shed;

		Sweep(double x, double y, double z, double yaw, int which, float[] tint, float[][] colours){
			this.x = x;
			this.y = y;
			this.z = z;
			this.yaw = Math.toRadians(yaw);
			this.which = which;
			this.tint = tint;
			this.colours = colours;
			life = 0.46D;
		}

		@Override
		boolean warns(){
			return true;
		}

		/** A point of the stroke: a along it (-1..1), r out from his middle. */
		private double[] point(double a, double r, double[] cam){
			double fx = -Math.sin(yaw), fz = Math.cos(yaw), sx = Math.cos(yaw), sz = Math.sin(yaw);
			if (which == 2){
				// over his head and down before him
				double q = Math.PI * (0.52D - 0.52D * a), up = 1.0D + r * Math.sin(q) * 0.95D, out = 0.6D + r * Math.cos(q);
				return new double[]{x + fx * out - cam[0], y + Math.max(0.1D, up) - cam[1], z + fz * out - cam[2]};
			}
			double q = a * 1.95D * (which == 0 ? 1 : -1), tilt = (which == 0 ? 0.30D : -0.30D) * a;
			return new double[]{x + (fx * Math.cos(q) + sx * Math.sin(q)) * r - cam[0], y + 1.5D + r * tilt - cam[1], z + (fz * Math.cos(q) + sz * Math.sin(q)) * r - cam[2]};
		}

		private void stroke(Tessellator t, double[] cam, double wide, double from, double to){
			int n = 30;
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i <= n; i++){
				double k = i / (double)n, a = from + (to - from) * k, w = wide * Math.pow(Math.sin(Math.PI * Math.min(1, 0.04D + 0.93D * k)), 0.8D) * (0.35D + 0.65D * k), reach = NatureRules.SWEEP_REACH + 0.2D;
				double[] p = point(a, reach, cam), q = point(a, reach - w, cam);
				// the inner edge hangs lower, so that it is seen from the side too
				t.addVertex(p[0], p[1] + (which == 2 ? 0 : 0.10D * w), p[2]);
				t.addVertex(q[0], q[1] - (which == 2 ? 0 : 0.42D * w), q[2]);
			}
			t.draw();
		}

		@Override
		void tick(World world){
			if (shed) return;
			shed = true;
			Leaves l = Leaves.thrown(x, y + 1.5D, z, 1, 0, 0, 0, 1.8D, colours).on(y);
			double[] none = {0, 0, 0};
			for (int i = GuardianBits.many(30); i > 0; i--){
				double a = GuardianBits.jitter(1), r = 2.5D + 2.6D * random(), q = 0.08D;
				double[] p = point(a, r, none), n = point(a + q, r, none);
				l.from(p[0], p[1], p[2], (n[0] - p[0]) * 26, (n[1] - p[1]) * 20 + 1, (n[2] - p[2]) * 26);
			}
			EarthEffects.add(l);
			if (which == 2) GuardianScreen.hit(x, y + 1, z, 0.45D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 32), tint);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = age() / 0.20D;
			if (k >= 1) return;
			GL11.glColor4f(INK[0], INK[1], INK[2], (float)(0.92D * (1 - k * k)));
			stroke(t, cam, 2.5D * (1 - 0.6D * k), -1 + 1.2D * GuardianShapes.easeIn(k), 1);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / life, head = 1, tail = -1 + 1.9D * GuardianShapes.easeIn(k * 1.05D);
			if (k >= 1) return;
			GL11.glColor4f(tint[0], tint[1], tint[2], (float)(0.75D * (1 - k)));
			stroke(t, cam, 2.0D * (1 - 0.5D * k), tail, head);
			GL11.glColor4f(0.5F + 0.5F * tint[0], 0.5F + 0.5F * tint[1], 0.5F + 0.5F * tint[2], (float)(1 - k));
			stroke(t, cam, 0.55D * (1 - 0.5D * k), tail, head);
			GL11.glColor4f(1, 1, 1, (float)(1 - k));
			stroke(t, cam, 0.16D * (1 - 0.5D * k), tail, head);
		}
	}

	/** Along a line over the ground: how high it is at each half block, for warnings and for what runs on it. */
	static double[] profile(World world, double x, double y, double z, double dx, double dz, double far){
		double[] g = new double[(int)Math.ceil(far * 2) + 1];
		for (int i = 0; i < g.length; i++) g[i] = EarthShow.ground(world, x + dx * i * 0.5D, y, z + dz * i * 0.5D, 3, 4) + 0.03D;
		return g;
	}

	private static double height(double[] g, double d){
		return g[Math.max(0, Math.min(g.length - 1, (int)Math.round(d * 2)))];
	}

	/** A strip of light, or of ink, over the ground. */
	private static void strip(Tessellator t, double[] cam, double x, double z, double dx, double dz, double[] g, double from, double to, double half, double up){
		if (to <= from) return;
		int a = Math.max(0, (int)(from * 2)), b = Math.min(g.length - 1, (int)Math.ceil(to * 2));
		t.startDrawing(GL11.GL_TRIANGLE_STRIP);
		for (int i = a; i <= b; i++){
			double d = Math.max(from, Math.min(to, i * 0.5D)), px = x + dx * d - cam[0], pz = z + dz * d - cam[2], w = half * GuardianShapes.clamp((g.length / 2.0D - d) / 1.5D + 0.15D);
			t.addVertex(px - dz * w, g[i] + up - cam[1], pz + dx * w);
			t.addVertex(px + dz * w, g[i] + up - cam[1], pz - dx * w);
		}
		t.draw();
	}

	/** Where something is going to run: a lane that fills, with arrow heads of danger. */
	private static void lane(Tessellator t, double[] cam, double x, double z, double dx, double dz, double[] g, double far, double half, double k){
		double[] c = {1, 0.20D, 0.08D};
		double shown = far * GuardianShapes.easeOut(k * 3);
		GL11.glColor4d(c[0], c[1], c[2], 0.22D);
		strip(t, cam, x, z, dx, dz, g, 0, shown, half, 0.01D);
		GL11.glColor4d(c[0], c[1], c[2], 0.42D);
		strip(t, cam, x, z, dx, dz, g, 0, far * k, half, 0.014D);
		GL11.glColor4d(1, 0.6D, 0.4D, 0.9D);
		strip(t, cam, x - dz * half, z + dx * half, dx, dz, g, 0, shown, 0.05D, 0.02D);
		strip(t, cam, x + dz * half, z - dx * half, dx, dz, g, 0, shown, 0.05D, 0.02D);
		t.startDrawing(GL11.GL_TRIANGLES);
		for (double d = 1.2D + (GuardianDraw.now() * 6) % 2.0D; d < shown - 0.5D; d += 2.0D){
			double y = height(g, d) + 0.03D - cam[1], px = x + dx * d - cam[0], pz = z + dz * d - cam[2], w = half * 0.6D;
			t.setColorRGBA_F(1, 0.75F, 0.55F, 0.75F);
			t.addVertex(px + dx * 0.6D, y, pz + dz * 0.6D);
			t.addVertex(px - dz * w, y, pz + dx * w);
			t.addVertex(px + dx * 0.15D, y, pz + dz * 0.15D);
			t.addVertex(px + dx * 0.6D, y, pz + dz * 0.6D);
			t.addVertex(px + dz * w, y, pz - dx * w);
			t.addVertex(px + dx * 0.15D, y, pz + dz * 0.15D);
		}
		t.draw();
	}

	/** All that the scythe is going to reach, seen before it cuts. It turns with him until he strikes. */
	static final class Fan extends EarthScenes.Scene {
		private static final double HALF = 100.0D;
		private final int boss;
		private final double wait;
		private double yaw;

		Fan(World world, int boss, double x, double y, double z, double wait, boolean last){
			this.boss = boss;
			this.x = x;
			this.y = EarthShow.ground(world, x, y, z, 2, 3);
			this.z = z;
			this.wait = wait;
			life = wait + 0.12D;
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			EntityNatureGuardian b = NatureScenes.boss(boss);
			if (b == null || b.getCurrentAction() != BossActions.STRIKE) return;
			double[] p = at(b);
			yaw = -b.bodyYaw;
			double k = GuardianShapes.clamp(age() / wait), in = GuardianShapes.clamp(age() / 0.12D) * (1 - GuardianShapes.clamp((age() - wait) / 0.12D)), cx = p[0] - cam[0], cy = y + 0.05D - cam[1], cz = p[2] - cam[2], r = NatureRules.SWEEP_REACH;
			slice(t, cx, cy, cz, yaw - HALF, yaw + HALF, 0.4D, r, GuardianDraw.DANGER, 0, 0.05D * in, 0.26D * in);
			slice(t, cx, cy + 0.01D, cz, yaw - HALF, yaw + HALF, 0.4D, r * k, GuardianDraw.DANGER, 0, 0.05D * in, 0.42D * in);
			slice(t, cx, cy + 0.012D, cz, yaw - HALF, yaw + HALF, r - 0.14D, r, GuardianDraw.DANGER, 0.45D, 0.95D * in, 0.95D * in);
		}
	}

	/** A crescent as tall as a man that runs along the ground and mows what is on it. */
	static final class Crescent extends EarthScenes.Scene {
		private final double dx, dz, wait, far;
		private final double[] ground;
		private final float[][] colours;
		private Leaves trail;

		Crescent(World world, double x, double y, double z, double dx, double dz, double wait, double far, float[] tint, float[][] colours){
			this.x = x;
			this.y = y;
			this.z = z;
			this.dx = dx;
			this.dz = dz;
			this.wait = wait;
			this.far = far;
			this.tint = tint;
			this.colours = colours;
			ground = profile(world, x, y, z, dx, dz, far);
			life = wait + far / NatureRules.CRESCENT_SPEED / 20.0D + 0.35D;
		}

		@Override
		boolean warns(){
			return true;
		}

		private double gone(){
			return (age() - wait) * 20 * NatureRules.CRESCENT_SPEED;
		}

		@Override
		void tick(World world){
			double d = gone();
			if (d < 0 || d > far) return;
			if (trail == null){
				trail = Leaves.thrown(x, y, z, 0, 0, 0, 0, 2.4D, colours).on(y);
				trail.life = life + 1.6D;
				EarthEffects.add(trail);
			}
			double px = x + dx * d, pz = z + dz * d, g = height(ground, d);
			for (int i = GuardianBits.many(3); i > 0; i--){
				double s = random() < 0.5D ? 1 : -1;
				trail.from(px + dz * s * random(), g + 0.4D + 1.4D * random(), pz - dx * s * random(), dx * 5 - dz * s * 3 * random(), 1.5D + 3 * random(), dz * 5 + dx * s * 3 * random());
			}
			GuardianRock.Look look = GuardianRock.ground(world, px, g, pz);
			GuardianBits.chip(world, look, px, g + 0.3D, pz, GuardianBits.jitter(3), 4 + 2 * random(), GuardianBits.jitter(3), 1.1D, 0.10D);
		}

		/** The blade: it stands on the ground, leans ahead, and its horns trail. */
		private void blade(Tessellator t, double[] cam, double d, double thick, double lean){
			double px = x + dx * d - cam[0], pz = z + dz * d - cam[2], py = height(ground, d) - cam[1];
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i <= 22; i++){
				double q = Math.PI * (i / 22.0D * 1.12D - 0.06D), side = Math.cos(q) * NatureRules.CRESCENT_HALF * 1.25D, up = Math.sin(q), back = -1.5D * Math.pow(Math.abs(Math.cos(q)), 1.6D) + lean;
				double w = thick * Math.max(0, up);
				double ax = px - dz * side + dx * back, az = pz + dx * side + dz * back, ay = py + 0.1D + 2.7D * up;
				t.addVertex(ax, ay, az);
				t.addVertex(ax - dx * w + dz * side * 0.22D * w, ay - w * 0.7D * up, az - dz * w - dx * side * 0.22D * w);
			}
			t.draw();
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double d = gone();
			if (d < 0) return;
			double left = 1 - GuardianShapes.clamp((d - far) / 3);
			GL11.glColor4f(INK[0], INK[1], INK[2], (float)(0.85D * left));
			if (d <= far + 3) blade(t, cam, Math.min(d, far), 1.5D * left, 0);
			// the furrow
			GL11.glColor4f(0.04F, 0.03F, 0.02F, (float)(0.85D * (1 - GuardianShapes.clamp((age() - life + 0.35D) / 0.35D))));
			strip(t, cam, x, z, dx, dz, ground, 0.4D, Math.min(d, far), 0.16D, 0);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double d = gone();
			if (d < 0){
				lane(t, cam, x, z, dx, dz, ground, far, NatureRules.CRESCENT_HALF, age() / wait);
				return;
			}
			double left = 1 - GuardianShapes.clamp((d - far) / 3), at = Math.min(d, far);
			GL11.glColor4f(tint[0], tint[1], tint[2], (float)(0.8D * left));
			blade(t, cam, at, 1.15D * left, 0.05D);
			GL11.glColor4f(1, 1, 1, (float)(0.95D * left));
			blade(t, cam, at, 0.28D * left, 0.08D);
			for (int i = 1; i <= 3; i++){
				GL11.glColor4f(tint[0], tint[1], tint[2], (float)(0.24D * left * (1 - i / 4.0D)));
				blade(t, cam, Math.max(0, at - i * 0.9D), 1.0D, 0);
			}
			GL11.glColor4f(tint[0], tint[1], tint[2], (float)(0.6D * left));
			strip(t, cam, x, z, dx, dz, ground, Math.max(0, at - 7), at, 0.30D, 0.01D);
		}
	}

	/** The scythe itself in the air, wheeling, out and back. */
	static final class Flying extends EarthScenes.Scene {
		final int boss;
		private final double[] from, to;
		private final double side, wait, ticks;
		private final int season;
		private final double[] ground;
		private double cut = -1;

		Flying(World world, int boss, double[] from, double[] to, double side, double wait, double ticks, int season, float[] tint){
			this.boss = boss;
			this.from = from;
			this.to = to;
			this.side = side;
			this.wait = wait / 20.0D;
			this.ticks = ticks;
			this.season = season;
			this.tint = tint;
			x = from[0];
			y = from[1];
			z = from[2];
			life = this.wait + ticks / 20.0D;
			ground = new double[61];
			for (int i = 0; i <= 60; i++){
				double[] p = NatureRules.scythe(i / 60.0D, from, to, side);
				ground[i] = EarthShow.ground(world, p[0], y - 1, p[2], 3, 4) + 0.05D;
			}
		}

		@Override
		boolean warns(){
			return true;
		}

		private double k(){
			return (age() - wait) * 20 / ticks;
		}

		double[] place(double k){
			return NatureRules.scythe(GuardianShapes.clamp(k), from, to, side);
		}

		/** Somebody sent it back from there. */
		boolean turned(double px, double py, double pz){
			double[] p = place(k());
			if (cut >= 0 || Math.abs(p[0] - px) + Math.abs(p[1] - py) + Math.abs(p[2] - pz) > 6) return false;
			life = age();
			cut = 1;
			return true;
		}

		@Override
		void tick(World world){
			double k = k();
			if (k < 0 || k > 1) return;
			double[] p = place(k);
			for (int i = GuardianBits.many(3); i > 0; i--){
				double a = random() * TAU;
				GuardianBits.streak(p[0] + Math.cos(a) * 1.4D, p[1], p[2] + Math.sin(a) * 1.4D, -Math.sin(a) * 9, GuardianBits.jitter(1.5D), Math.cos(a) * 9, 0.35D, 0.045D, i == 1 ? GuardianDraw.WHITE : tint);
			}
		}

		private void path(Tessellator t, double[] cam, double half, double to){
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i <= 60 * to; i++){
				double[] p = place(i / 60.0D), a = place(i / 60.0D - 0.01D), b = place(i / 60.0D + 0.01D);
				double ux = b[0] - a[0], uz = b[2] - a[2], n = Math.max(1.0E-4D, Math.hypot(ux, uz));
				t.addVertex(p[0] - uz / n * half - cam[0], ground[i] - cam[1], p[2] + ux / n * half - cam[2]);
				t.addVertex(p[0] + uz / n * half - cam[0], ground[i] - cam[1], p[2] - ux / n * half - cam[2]);
			}
			t.draw();
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = k();
			if (k < 0 || k >= 1) return;
			// where it was a moment ago
			for (int j = 5; j > 0; j--){
				double w = k - j * 0.022D;
				if (w <= 0) continue;
				double[] q = place(w);
				t.startDrawing(GL11.GL_TRIANGLE_FAN);
				t.setColorRGBA_F(tint[0], tint[1], tint[2], 0);
				t.addVertex(q[0] - cam[0], q[1] - cam[1], q[2] - cam[2]);
				for (int i = 0; i <= 24; i++){
					double a = TAU * i / 24;
					t.setColorRGBA_F(tint[0], tint[1], tint[2], 0.36F - 0.06F * j);
					t.addVertex(q[0] + Math.sin(a) * 1.9D - cam[0], q[1] - cam[1], q[2] + Math.cos(a) * 1.9D - cam[2]);
				}
				t.draw();
			}
			double[] p = place(k);
			wheel(t, cam, p, side, season);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = k();
			if (k < 0){
				double in = age() / wait;
				GL11.glColor4f(1, 0.2F, 0.08F, 0.34F);
				path(t, cam, NatureRules.SCYTHE_RADIUS * 0.8D, GuardianShapes.easeOut(in * 1.6D));
				GL11.glColor4f(1, 0.7F, 0.5F, 0.9F);
				path(t, cam, 0.07D, GuardianShapes.easeOut(in * 1.6D));
				return;
			}
			if (k >= 1) return;
			GL11.glColor4f(1, 0.2F, 0.08F, (float)(0.20D * (1 - k)));
			path(t, cam, NatureRules.SCYTHE_RADIUS * 0.8D, 1);
			disc(t, cam, place(k), tint, side);
		}
	}

	/** The spinning scythe at a point. */
	private static void wheel(Tessellator t, double[] cam, double[] p, double side, int season){
		double[] m = GuardianShapes.at(p[0] - cam[0], p[1] - cam[1], p[2] - cam[2]);
		m = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.turned(m, 0, 8), 1, -GuardianDraw.now() * 1150 * side), 0, 90);
		NatureBody.scythe(t, GuardianShapes.turned(m, 1, side > 0 ? -90 : 90), season);
	}

	/** What the eye keeps of it: a ring of light, brighter where the blade was last. */
	private static void disc(Tessellator t, double[] cam, double[] p, float[] tint, double side){
		double turn = -GuardianDraw.now() * Math.toRadians(1150) * side;
		for (int layer = 0; layer < 2; layer++){
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i <= 40; i++){
				double k = i / 40.0D, a = turn + k * 5.6D * side, r = 1.95D, w = (layer == 0 ? 0.8D : 0.16D) * (1 - k), c = Math.cos(a), s = Math.sin(a);
				GuardianDraw.colour(t, tint, layer * 0.8D, (layer == 0 ? 0.55D : 0.95D) * (1 - k));
				t.addVertex(p[0] + c * r - cam[0], p[1] + 0.05D - cam[1], p[2] + s * r - cam[2]);
				t.addVertex(p[0] + c * (r - w) - cam[0], p[1] + 0.05D - cam[1], p[2] + s * (r - w) - cam[2]);
			}
			t.draw();
		}
	}

	/** Reflected: straight at him, in the violet of the spell that turned it. */
	static final class Returned extends EarthScenes.Scene {
		private final double[] from, to;
		private final int season;

		Returned(double[] from, double[] to, double ticks, int season){
			this.from = from;
			this.to = to;
			this.season = season;
			tint = ArcaneBody.PALE;
			x = from[0];
			y = from[1];
			z = from[2];
			life = ticks / 20.0D;
		}

		private double[] at(double k){
			return new double[]{GuardianShapes.lerp(from[0], to[0], k), GuardianShapes.lerp(from[1], to[1], k), GuardianShapes.lerp(from[2], to[2], k)};
		}

		@Override
		void marks(Tessellator t, double[] cam){
			if (age() < life) wheel(t, cam, at(age() / life), 1, season);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = Math.min(1, age() / life);
			disc(t, cam, at(k), tint, 1);
			t.startDrawingQuads();
			GuardianDraw.colour(t, ArcaneBody.VIOLET, 0.2D, 0.6D);
			GuardianDraw.line(t, minus(from, cam), minus(at(k), cam), 0, 0.5D);
			GuardianDraw.colour(t, ArcaneBody.PALE, 0.8D, 0.9D);
			GuardianDraw.line(t, minus(from, cam), minus(at(k), cam), 0, 0.14D);
			t.draw();
		}
	}

	// ---------------------------------------------------------------- the whirl

	/** Wind around him as he spins, with everything loose in it. */
	static final class Whirl extends EarthScenes.Scene {
		private final int boss;
		private final float[][] colours;
		private double ended = -1;

		Whirl(int boss, double x, double y, double z, float[] tint, float[][] colours){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			this.colours = colours;
			life = NatureRules.SPIN_TO / 20.0D + 0.6D;
		}

		@Override
		boolean warns(){
			return true;
		}

		void end(int of){
			if (of != boss || ended >= 0) return;
			ended = age();
			life = ended + 0.5D;
			EarthEffects.add(Leaves.thrown(x, y + 1.5D, z, 2.5D, 70, 9, 4, 2.6D, colours).on(y));
		}

		private double power(){
			return GuardianShapes.smooth((age() * 20 - 4) / (NatureRules.SPIN_FROM - 2)) * (ended < 0 ? 1 : 1 - GuardianShapes.clamp((age() - ended) / 0.4D));
		}

		private void follow(){
			EntityNatureGuardian b = NatureScenes.boss(boss);
			if (b == null) return;
			double[] p = at(b);
			x = p[0];
			y = p[1];
			z = p[2];
		}

		@Override
		void tick(World world){
			if (age() > 0.3D && !doing(boss, BossActions.SPINNING)) end(boss);
			if (power() < 0.5D) return;
			for (int i = GuardianBits.many(3); i > 0; i--){
				double a = random() * TAU, r = NatureRules.SPIN_RADIUS;
				GuardianBits.dust(x + Math.cos(a) * r, y + 0.2D, z + Math.sin(a) * r, Math.sin(a) * 7, 0.9D, -Math.cos(a) * 7, 0.6D, 0.6D, GuardianBits.dust(GuardianRock.ground(world, x, y, z)));
			}
			for (int i = GuardianBits.many(2); i > 0; i--) GuardianBits.streak(x + GuardianBits.jitter(1.5D), y + 0.5D, z + GuardianBits.jitter(1.5D), GuardianBits.jitter(3), 13, GuardianBits.jitter(3), 0.5D, 0.05D, i == 1 ? GuardianDraw.WHITE : tint);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			follow();
			double k = power(), light = 0.35D + 0.65D * GuardianBits.day(Minecraft.getMinecraft());
			t.startDrawing(GL11.GL_TRIANGLES);
			for (int i = GuardianBits.many(130); i > 0; i--){
				double up = (h(6, i, 1) + age() * (0.25D + 0.3D * h(6, i, 2))) % 1.0D, a = h(6, i, 3) * TAU - age() * (9 + 5 * h(6, i, 4)), r = (1.6D + 1.2D * h(6, i, 5) + 3.4D * up) * k;
				leaf(t, x + Math.cos(a) * r - cam[0], y + 0.2D + 8.5D * up * k - cam[1], z + Math.sin(a) * r - cam[2], -a, 0.7D + 0.5D * Math.sin(i + age() * 9), 0.16D * k * Math.min(1, (1 - up) * 5), colours[i % colours.length], light, 1);
			}
			t.draw();
			ribbons(t, cam, k, true);
		}

		private void ribbons(Tessellator t, double[] cam, double k, boolean ink){
			for (int i = 0; i < 8; i++){
				double y0 = 0.4D + 0.98D * i, r = (NatureRules.SPIN_RADIUS - 0.5D + 0.05D * i * i * (i % 2 == 0 ? 1 : 0.7D)) * k, start = -GuardianDraw.now() * (15 + i * 1.3D) + i * 2.1D;
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int j = 0; j <= 26; j++){
					double q = j / 26.0D, a = start + q * 3.4D, w = (ink ? 0.50D : 0.34D) * Math.sin(Math.PI * Math.min(1, 0.1D + 0.9D * q)) * (1 - 0.5D * q);
					if (ink) t.setColorRGBA_F(INK[0], INK[1], INK[2], (float)(0.55D * k * (1 - q)));
					else GuardianDraw.colour(t, tint, 0.55D * (1 - q), 0.85D * k * (1 - q));
					t.addVertex(x + Math.cos(a) * r - cam[0], y + y0 + 0.25D * q - w - cam[1], z + Math.sin(a) * r - cam[2]);
					t.addVertex(x + Math.cos(a) * r * 1.02D - cam[0], y + y0 + 0.25D * q + w - cam[1], z + Math.sin(a) * r * 1.02D - cam[2]);
				}
				t.draw();
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = power(), cx = x - cam[0], cy = y + 0.06D - cam[1], cz = z - cam[2];
			ribbons(t, cam, k, false);
			// where it cuts
			double r = NatureRules.SPIN_RADIUS, in = GuardianShapes.clamp(age() * 20 / NatureRules.SPIN_FROM);
			GuardianDraw.ring(t, cx, cy, cz, 0, r * in, GuardianDraw.DANGER, 0, 0.05D, 0.30D * (ended < 0 ? 1 : 0));
			GuardianDraw.ring(t, cx, cy + 0.01D, cz, r * 0.97D, r, GuardianDraw.DANGER, 0.4D, 0.85D * k, 0.85D * k);
		}
	}

	// ---------------------------------------------------------------- the shield

	/** The lane he is going to run, and then the wind of it. */
	static final class Charge extends EarthScenes.Scene {
		private final int boss;
		private final double dx, dz, wait, far;
		private final double[] ground;

		Charge(World world, int boss, double x, double y, double z, double dx, double dz, double wait, double far, float[] tint){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.dx = dx;
			this.dz = dz;
			this.wait = wait;
			this.far = far;
			this.tint = tint;
			ground = profile(world, x, y, z, dx, dz, far);
			life = wait + NatureRules.CHARGE_FOR / 20.0D + 0.3D;
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			EntityNatureGuardian b = NatureScenes.boss(boss);
			if (b == null || age() < wait || age() > wait + NatureRules.CHARGE_FOR / 20.0D) return;
			GuardianRock.Look look = GuardianRock.ground(world, b.posX, b.posY, b.posZ);
			for (int s = -1; s <= 1; s += 2){
				GuardianBits.dust(b.posX - dz * s, b.posY + 0.3D, b.posZ + dx * s, -dz * s * 4 - dx * 3, 1.2D, dx * s * 4 - dz * 3, 0.8D, 0.9D, GuardianBits.dust(look));
				GuardianBits.chip(world, look, b.posX - dz * s, b.posY + 0.3D, b.posZ + dx * s, -dz * s * 4, 5, dx * s * 4, 1.4D, 0.14D);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			if (age() < wait){
				lane(t, cam, x, z, dx, dz, ground, far, 1.5D, age() / wait);
				return;
			}
			EntityNatureGuardian b = NatureScenes.boss(boss);
			double left = 1 - GuardianShapes.clamp((age() - wait - NatureRules.CHARGE_FOR / 20.0D) / 0.3D);
			if (b == null || left <= 0) return;
			double[] p = at(b);
			long f = frame();
			t.startDrawingQuads();
			for (int i = 0; i < 22; i++){
				double side = (h(f, i, 0) - 0.5D) * 3.6D, up = 0.3D + 4.2D * h(f, i, 1), length = 3 + 6 * h(f, i, 2), ahead = 1.5D - Math.abs(side) * 0.7D;
				double[] a = {p[0] + dx * ahead - dz * side - cam[0], p[1] + up - cam[1], p[2] + dz * ahead + dx * side - cam[2]};
				GuardianDraw.beam(t, a, new double[]{a[0] - dx * length, a[1], a[2] - dz * length}, 0.07D, 0.01D, i % 3 == 0 ? GuardianDraw.WHITE : tint, 0.5D, 0.8D * left);
			}
			t.draw();
			// air that piles up before the shield
			for (int j = 0; j < 2; j++){
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int i = 0; i <= 20; i++){
					double q = i / 20.0D * 2 - 1, side = q * (2.3D + 0.5D * j), ahead = 2.4D + 0.5D * j - 1.9D * q * q;
					double bx = p[0] + dx * ahead - dz * side - cam[0], bz = p[2] + dz * ahead + dx * side - cam[2];
					GuardianDraw.colour(t, tint, 0.5D, (0.7D - 0.3D * j) * left * (1 - q * q));
					t.addVertex(bx, p[1] + 0.1D - cam[1], bz);
					GuardianDraw.colour(t, tint, 0.2D, 0.05D);
					t.addVertex(bx, p[1] + 4.4D - cam[1], bz);
				}
				t.draw();
			}
		}
	}

	// ---------------------------------------------------------------- roots

	/** A circle that fills, and roots break out of it. */
	static final class Roots extends EarthScenes.Scene {
		private final double r, wait;
		private final boolean himself;
		private final List<double[]> spikes = new ArrayList<double[]>();
		private final GuardianRock.Look bark;
		private boolean out;

		Roots(World world, int seed, double x, double y, double z, double r, double wait, boolean himself, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.r = r;
			this.wait = wait;
			this.himself = himself;
			this.tint = tint;
			life = wait + 1.5D;
			bark = bark(world, x, y, z);
			int n = himself ? 13 : 8;
			for (int i = 0; i < n; i++){
				double a = TAU * (i + 0.5D * h(seed, i, 0)) / n, d = r * (himself ? 0.75D + 0.3D * h(seed, i, 1) : i == 0 ? 0.1D : 0.35D + 0.55D * h(seed, i, 1)), px = x + Math.cos(a) * d, pz = z + Math.sin(a) * d;
				spikes.add(new double[]{px, EarthShow.ground(world, px, y, pz, 2, 3), pz, a, (1.5D + 1.7D * h(seed, i, 2)) * (i == 0 ? 1.35D : 1), 0.17D + 0.10D * h(seed, i, 3), h(seed, i, 4), d});
			}
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			if (out || age() < wait) return;
			out = true;
			double near = EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 32);
			GuardianBits.burst(world, x, y, z, himself ? 0.9D : 0.25D, tint);
			if (himself){
				EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.6D, tint));
				EarthEffects.add(new EarthScenes.Cracks(world, (int)(x * 7 + z), x, y, z, 5.5D, 8, tint, 3));
			}
			GuardianScreen.hit(x, y, z, (himself ? 0.7D : 0.2D) * near, tint);
			EarthEffects.add(Leaves.thrown(x, y + 0.6D, z, r * 0.7D, himself ? 40 : 12, himself ? 6 : 2.5D, himself ? 7 : 5, 1.9D, tint == NatureBody.AUTUMN ? new float[][]{NatureBody.AUTUMN, NatureBody.GOLDEN} : new float[][]{NatureBody.PETAL, {0.46F, 0.84F, 0.34F}}).on(y));
		}

		@Override
		void stones(Tessellator t, double[] cam){
			double since = age() - wait + 0.05D;
			if (since <= 0) return;
			for (double[] s : spikes){
				double late = since - 0.03D * s[6] * 3, k = late <= 0 ? 0 : late < 0.16D ? GuardianShapes.overshoot(late / 0.16D) : 1 - GuardianShapes.easeIn((late - 0.8D) / 0.55D);
				if (k <= 0.01D) continue;
				double[] m = GuardianShapes.at(s[0] - cam[0], s[1] - cam[1] - 0.1D - s[4] * (1 - k), s[2] - cam[2]);
				// they lean over the middle, like fingers that close; when it is he who comes out, away from him
				m = GuardianShapes.turned(GuardianShapes.turned(m, 1, -Math.toDegrees(s[3])), 2, (himself ? -30 : 20) * (0.6D + 0.6D * s[6]) * Math.min(1, s[7]));
				GuardianRock.spike(t, m, s[5], s[4], (himself ? 0.4D : -0.45D) * s[4] * 0.6D, bark, true);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / wait, cx = x - cam[0], cy = y + 0.05D - cam[1], cz = z - cam[2];
			if (k >= 1){
				double left = 1 - (age() - wait) / 0.5D;
				if (left > 0) GuardianDraw.ring(t, cx, cy, cz, r * 0.4D, r * (1.6D - 0.5D * left), tint, 0.3D, 0, 0.7D * left);
				return;
			}
			double in = GuardianShapes.clamp(k * 6);
			GuardianDraw.ring(t, cx, cy, cz, 0, r * k, GuardianDraw.DANGER, 0, 0.14D, 0.44D);
			GuardianDraw.ring(t, cx, cy + 0.01D, cz, r * 0.955D, r, GuardianDraw.DANGER, 0.45D, 0.95D * in, 0.95D * in);
			glow(GuardianDraw.DANGER, 0.8D * in);
			outline(t, cx, cy + 0.012D, cz, r * 0.86D, 0.6D, 5, age() * (1.5D + 3 * k), 0.03D);
		}
	}

	/** The ground takes him: it breaks around his feet, roots close over him, and his leaves are left behind. */
	static final class Sink extends EarthScenes.Scene {
		private final World world;
		private final int seed;
		private final float[][] colours;
		private boolean shut;

		Sink(World world, int seed, double x, double y, double z, float[] tint, float[][] colours){
			this.world = world;
			this.seed = seed;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			this.colours = colours;
			life = 0.6D;
			EarthEffects.add(new EarthScenes.Cracks(world, seed, x, y, z, 4.5D, 8, tint, 1.6D));
		}

		@Override
		void tick(World world){
			GuardianRock.Look look = GuardianRock.ground(world, x, y, z);
			if (!shut) for (int i = GuardianBits.many(7); i > 0; i--){
				double a = random() * TAU, r = 1.0D + 0.8D * random();
				GuardianBits.chip(world, look, x + Math.cos(a) * r, y + 0.2D, z + Math.sin(a) * r, Math.cos(a) * 2.5D, 4 + 3 * random(), Math.sin(a) * 2.5D, 1.2D, 0.15D);
				GuardianBits.dust(x + Math.cos(a) * r, y + 0.2D, z + Math.sin(a) * r, Math.cos(a) * 4, 1, Math.sin(a) * 4, 0.8D, 1.0D, GuardianBits.dust(look));
			}
			if (shut || age() < (NatureRules.BURROW_IN - 3) / 20.0D) return;
			shut = true;
			EarthEffects.add(new EarthScenes.Slabs(world, seed, x, y, z, 2.0D));
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.45D, tint));
			EarthEffects.add(Leaves.thrown(x, y + 1.5D, z, 1.0D, 60, 5, 6, 2.6D, colours).on(y));
			GuardianScreen.hit(x, y, z, 0.35D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 32), tint);
		}
	}

	/** Under the ground: a mound runs from where he was to where he will be, and thorns break out behind it. */
	static final class Burrow extends EarthScenes.Scene {
		private final double[] from, to;
		private final List<double[]> lumps = new ArrayList<double[]>();
		private final List<GuardianRock.Look> looks = new ArrayList<GuardianRock.Look>();
		private final GuardianRock.Look bark;
		private final double far, dx, dz;
		private final double[] ground;

		Burrow(World world, double[] from, double[] to, double ticks, float[] tint){
			this.tint = tint;
			bark = bark(world, to[0], to[1], to[2]);
			this.from = from;
			this.to = to;
			x = to[0];
			y = to[1];
			z = to[2];
			life = ticks / 20.0D + 0.7D;
			far = Math.max(0.01D, Math.hypot(to[0] - from[0], to[2] - from[2]));
			dx = (to[0] - from[0]) / far;
			dz = (to[2] - from[2]) / far;
			ground = profile(world, from[0], from[1], from[2], dx, dz, far);
			int n = Math.min(80, (int)(far * 3.4D) + 1);
			for (int i = 0; i < n; i++){
				double k = i / (double)n, px = GuardianShapes.lerp(from[0], to[0], k) + GuardianBits.jitter(0.4D), pz = GuardianShapes.lerp(from[2], to[2], k) + GuardianBits.jitter(0.4D), g = EarthShow.ground(world, px, GuardianShapes.lerp(from[1], to[1], k), pz, 4, 5);
				lumps.add(new double[]{px, g, pz, k * ticks / 20.0D, 0.42D + 0.30D * random(), random() * 90, GuardianBits.jitter(30)});
				looks.add(GuardianRock.ground(world, px, g, pz));
			}
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			double k = age() / (life - 0.7D);
			if (k > 1) return;
			double px = GuardianShapes.lerp(from[0], to[0], k), pz = GuardianShapes.lerp(from[2], to[2], k), g = EarthShow.ground(world, px, GuardianShapes.lerp(from[1], to[1], k), pz, 4, 5);
			GuardianRock.Look look = GuardianRock.ground(world, px, g, pz);
			GuardianBits.dust(px, g + 0.3D, pz, GuardianBits.jitter(3), 1, GuardianBits.jitter(3), 0.7D, 0.8D, GuardianBits.dust(look));
			for (int i = GuardianBits.many(2); i > 0; i--) GuardianBits.chip(world, look, px, g + 0.3D, pz, GuardianBits.jitter(3), 4 + 2 * random(), GuardianBits.jitter(3), 1.2D, 0.12D);
		}

		@Override
		void stones(Tessellator t, double[] cam){
			for (int i = 0; i < lumps.size(); i++){
				double[] s = lumps.get(i);
				double k = GuardianShapes.hold((age() - s[3] + 0.05D) / 0.75D, 0.15D, 0.5D);
				if (k <= 0) continue;
				double[] m = GuardianShapes.at(s[0] - cam[0], s[1] - cam[1] - s[4] + s[4] * 1.1D * k, s[2] - cam[2]);
				GuardianRock.cube(t, GuardianShapes.turned(GuardianShapes.turned(m, 1, s[5]), 0, s[6]), s[4], s[4], s[4], looks.get(i), true);
				if (i % 3 != 0) continue;
				double grown = GuardianShapes.hold((age() - s[3] - 0.02D) / 0.85D, 0.14D, 0.4D), tall = 1.2D + 2.2D * s[4], side = i % 2 == 0 ? 1 : -1;
				if (grown <= 0) continue;
				m = GuardianShapes.at(s[0] - dz * 0.35D * side - cam[0], s[1] - cam[1] - 0.1D - tall * (1 - grown), s[2] + dx * 0.35D * side - cam[2]);
				m = GuardianShapes.turned(GuardianShapes.turned(m, 1, Math.toDegrees(Math.atan2(dx, dz)) - 90 * side), 0, 24 + 10 * h(7, i, 1));
				GuardianRock.spike(t, m, 0.16D + 0.12D * s[4], tall, 0.3D, bark, true);
			}
		}

		/** What lives in the ground shines through where he goes. */
		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / (life - 0.7D), head = far * GuardianShapes.clamp(k), left = 1 - GuardianShapes.clamp((k - 1) * 3);
			if (left <= 0) return;
			glow(tint, 0.55D * left);
			strip(t, cam, from[0], from[2], dx, dz, ground, Math.max(0, head - 9), head, 0.55D, 0.05D);
			GL11.glColor4d(1, 1, 1, 0.8D * left);
			strip(t, cam, from[0], from[2], dx, dz, ground, Math.max(0, head - 5), head, 0.14D, 0.06D);
		}
	}

	// ---------------------------------------------------------------- the garden

	/** The ground around him turns into a garden, for as long as the flowers stand. */
	static final class Garden extends EarthScenes.Scene {
		private final int boss;
		private double ended = -1;

		Garden(int boss, double x, double y, double z){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			tint = NatureBody.AUTUMN;
			life = NatureRules.BLOOM_LAST / 20.0D + 1;
		}

		@Override
		void tick(World world){
			if (ended >= 0) return;
			boolean any = age() < 0.7D;
			for (Object o : world.loadedEntityList) any |= o instanceof am2.bosses.nature.EntityNatureBlossom && !((Entity)o).isDead;
			if (any && NatureScenes.boss(boss) != null) return;
			ended = age();
			life = ended + 0.8D;
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double a = ended < 0 ? 1 : 1 - GuardianShapes.clamp((age() - ended) / 0.8D);
			bloomSeal(t, x - cam[0], y + 0.05D - cam[1], z - cam[2], 9.2D * GuardianShapes.easeOut(age() / 0.7D), age() * 0.35D, NatureBody.SPRING, NatureBody.PETAL, 0.75D * a);
		}
	}

	/** The spirit of a dryad, free: it goes up, turning, and is a shower of petals. */
	static final class Soul extends EarthScenes.Scene {
		private final double start, wide;

		Soul(double x, double y, double z, double start, double wide, double life){
			this.x = x;
			this.y = y;
			this.z = z;
			this.start = start;
			this.wide = wide;
			this.life = life;
			tint = NatureBody.PETAL;
		}

		private double[] at(double age){
			double k = GuardianShapes.clamp(age / life), a = start + 6 * k, r = wide * (0.2D + Math.sin(Math.PI * k));
			return new double[]{x + Math.cos(a) * r, y + 11 * k * (0.35D + 0.65D * k), z + Math.sin(a) * r};
		}

		@Override
		void tick(World world){
			double[] p = at(age());
			GuardianBits.mote(p[0], p[1], p[2], GuardianBits.jitter(0.6D), -0.4D, GuardianBits.jitter(0.6D), 0.9D, 0.05D, random() < 0.5D ? NatureBody.SPRING : tint);
		}

		/** A small figure of light: a head, a dress of leaves, two arms. */
		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double a = Math.sin(Math.PI * GuardianShapes.clamp(age() / life * 1.02D)), wave = 0.2D * Math.sin(age() * 7 + start);
			double[] p = minus(at(age()), cam), r = view[0];
			double[] head = {p[0], p[1] + 0.95D, p[2]}, neck = {p[0], p[1] + 0.8D, p[2]}, foot = {p[0] - r[0] * wave, p[1] - 0.6D, p[2] - r[2] * wave};
			t.startDrawingQuads();
			for (int layer = 0; layer < 2; layer++){
				double g = layer == 0 ? 1.7D : 1;
				GuardianDraw.colour(t, layer == 0 ? NatureBody.SPRING : tint, layer * 0.75D, a * (layer == 0 ? 0.35D : 0.9D));
				GuardianDraw.line(t, neck, new double[]{p[0], p[1] + 0.35D, p[2]}, 0.06D * g, 0.10D * g);
				GuardianDraw.line(t, new double[]{p[0], p[1] + 0.35D, p[2]}, foot, 0.10D * g, 0.30D * g);
				GuardianDraw.line(t, new double[]{head[0], head[1] - 0.1D, head[2]}, new double[]{head[0], head[1] + 0.14D, head[2]}, 0.11D * g, 0.10D * g);
				for (int s = -1; s <= 1; s += 2) GuardianDraw.line(t, new double[]{neck[0], neck[1] - 0.05D, neck[2]}, new double[]{p[0] + r[0] * s * 0.5D, p[1] + 0.75D + 0.35D * Math.abs(wave * 3), p[2] + r[2] * s * 0.5D}, 0.045D * g, 0.01D);
			}
			double[] before = null;
			for (int i = 0; i < 16; i++){
				double[] q = minus(at(Math.max(0, age() - i * 0.045D)), cam);
				GuardianDraw.colour(t, i % 2 == 0 ? tint : NatureBody.SPRING, 0.4D, 0.6D * a * (1 - i / 16.0D));
				if (before != null) GuardianDraw.line(t, before, q, 0.10D * (1 - i / 16.0D), 0.10D * (1 - (i + 1) / 16.0D));
				before = q;
			}
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double[] p = at(age());
			GuardianDraw.colour(t, NatureBody.SPRING, 0.3D, 0.7D * Math.sin(Math.PI * GuardianShapes.clamp(age() / life)));
			GuardianDraw.sprite(t, view, p[0] - cam[0], p[1] + 0.4D - cam[1], p[2] - cam[2], 1.1D, 0);
		}
	}

	/** A dryad fell to somebody: her spirit does not leave. Each one is a petal more of a flower on the ground; five wake him. */
	static final class Dryad extends EarthScenes.Scene {
		final int count;

		Dryad(double x, double y, double z, int count){
			this.x = x;
			this.y = y;
			this.z = z;
			this.count = count;
			// the fourth is a warning: one more and he comes
			tint = count >= 5 ? NatureBody.PETAL : count == 4 ? NatureBody.AUTUMN : NatureBody.SPRING;
			life = count >= 5 ? 2.0D : 4.0D;
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			if (random() < 0.5D) GuardianBits.mote(x + GuardianBits.jitter(1.2D), y + 0.1D, z + GuardianBits.jitter(1.2D), 0, 1.4D, 0, 1.2D, 0.05D, random() < 0.5D ? tint : NatureBody.PETAL);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double a = GuardianShapes.hold(age() / life, 0.08D, 0.3D), r = 1.9D * GuardianShapes.clamp(a), cx = x - cam[0], cy = y + 0.05D - cam[1], cz = z - cam[2];
			if (r <= 0.02D) return;
			a = GuardianShapes.clamp(a);
			GuardianDraw.ring(t, cx, cy, cz, r * 0.96D, r, tint, 0.3D, 0.9D * a, 0.9D * a);
			GuardianDraw.ring(t, cx, cy, cz, 0, r, tint, 0, 0.05D * a, 0.3D * a);
			// five petals, lit one for each of them
			for (int i = 0; i < 5; i++){
				boolean lit = i < count;
				double q = TAU * i / 5 - Math.PI / 2, c = Math.cos(q), s = Math.sin(q), pop = lit && i == count - 1 ? GuardianShapes.overshoot(age() / 0.4D) : 1;
				for (int layer = 0; layer < 2; layer++){
					t.startDrawing(GL11.GL_TRIANGLE_FAN);
					GuardianDraw.colour(t, lit ? NatureBody.PETAL : tint, lit ? 0.4D : 0, (lit ? 0.85D : 0.18D) * a * (layer == 0 ? 0.5D : 1));
					double g = (layer == 0 ? 1.1D : 0.8D) * pop;
					t.addVertex(cx + c * r * 0.5D, cy + 0.01D, cz + s * r * 0.5D);
					for (int j = 0; j <= 16; j++){
						double w = TAU * j / 16, along = 0.5D + 0.40D * g * Math.cos(w), wide = 0.24D * g * Math.sin(w) * (1 + 0.35D * Math.cos(w));
						t.addVertex(cx + (c * along - s * wide) * r, cy + 0.01D, cz + (s * along + c * wide) * r);
					}
					t.draw();
				}
			}
			if (count >= 5) GuardianDraw.wall(t, cx, cy, cz, r, r * 1.3D, 5, tint, 0.2D, 0.6D * a, frame());
		}
	}

	// ---------------------------------------------------------------- the last harvest

	/** The day goes red, a moon like a sickle comes up behind him, and the field is mown from one end to the other. */
	static final class Harvest extends EarthScenes.Scene {
		final int boss;
		private final int season;
		/** Direction x, z, and the ground along each line. One, or three in winter. */
		private final List<double[][]> lines = new ArrayList<double[][]>();
		private double aimed = -1, cut = -1, broken = -1, wait = 1;
		private double lx, ly, lz;

		Harvest(int boss, double x, double y, double z){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			season = NatureBody.season(NatureScenes.boss(boss));
			tint = NatureBody.light(season);
			life = NatureRules.HARVEST_END / 20.0D + 1.2D;
		}

		@Override
		boolean warns(){
			return true;
		}

		void aim(World world, double[] v){
			lx = v[0];
			ly = v[1];
			lz = v[2];
			wait = v[5] / 20.0D;
			aimed = age();
			lines.add(new double[][]{{v[3], v[4]}, profile(world, lx, ly, lz, v[3], v[4], NatureRules.HARVEST_FAR)});
		}

		void cut(World world){
			if (lines.isEmpty() || cut >= 0) return;
			cut = age();
			life = cut + 1.9D;
			Leaves l = Leaves.thrown(lx, ly, lz, 0, 0, 0, 0, 3.4D, season == 2 ? new float[][]{GuardianDraw.WHITE, NatureBody.FROST} : new float[][]{NatureBody.AUTUMN, NatureBody.GOLDEN, {0.86F, 0.14F, 0.10F}}).on(ly);
			float[] spark = season == 2 ? NatureBody.FROST : NatureBody.GOLDEN;
			for (double[][] line : lines){
				double[] way = line[0], ground = line[1];
				for (int i = GuardianBits.many(170 / lines.size()); i > 0; i--){
					double d = NatureRules.HARVEST_FAR * random(), s = random() < 0.5D ? 1 : -1, v = 2 + 8 * random();
					l.from(lx + way[0] * d, height(ground, d) + 0.3D, lz + way[1] * d, -way[1] * s * v + way[0] * 4, 2 + 7 * random(), way[0] * s * v + way[1] * 4);
				}
				for (int i = GuardianBits.many(40); i > 0; i--){
					double d = NatureRules.HARVEST_FAR * random(), s = random() < 0.5D ? 1 : -1;
					GuardianBits.streak(lx + way[0] * d, height(ground, d) + 0.3D, lz + way[1] * d, -way[1] * s * 9 * random(), 5 + 11 * random(), way[0] * s * 9 * random(), 0.7D, 0.07D, i % 3 == 0 ? GuardianDraw.WHITE : i % 3 == 1 ? spark : tint);
				}
				for (double d = 2; d < NatureRules.HARVEST_FAR; d += lines.size() > 1 ? 7 : 5) EarthEffects.add(new EarthScenes.Slabs(world, (int)(d * 7), lx + way[0] * d, height(ground, d), lz + way[1] * d, 2.6D));
			}
			EarthEffects.add(l);
			double[] way = lines.get(0)[0];
			double near = EarthEffects.felt(Minecraft.getMinecraft(), lx + way[0] * 12, ly, lz + way[1] * 12, 60);
			GuardianScreen.hit(lx + way[0] * 9, ly + 2, lz + way[1] * 9, 1.2D * near, tint);
		}

		void fail(){
			if (cut >= 0 || broken >= 0) return;
			broken = age();
			life = broken + 0.5D;
			double[] m = moon();
			EarthEffects.add(new ArcaneScenes.Shards(m[0], m[1], m[2], 3.0D, 90, 9, 0.5D, 1.5D, tint));
			GuardianScreen.hit(x, y + 4, z, 0.8D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 48), tint);
		}

		/** How far the moon has come down on the field, and which of the lines it is that it falls on. */
		private double fallen;
		private double[][] on;

		private double[] moon(){
			if (on != null && fallen > 0){
				double d = 30 * GuardianShapes.easeIn(fallen);
				double[] p = high();
				return new double[]{GuardianShapes.lerp(p[0], lx + on[0][0] * d, GuardianShapes.clamp(fallen * 2)), GuardianShapes.lerp(p[1], height(on[1], d) + 4.2D, GuardianShapes.easeIn(fallen * 1.6D)), GuardianShapes.lerp(p[2], lz + on[0][1] * d, GuardianShapes.clamp(fallen * 2))};
			}
			return high();
		}

		private double[] high(){
			EntityNatureGuardian b = NatureScenes.boss(boss);
			double[] p = b == null ? new double[]{x, y, z} : at(b);
			double yaw = b == null ? 0 : Math.toRadians(b.bodyYaw);
			return new double[]{p[0] + Math.sin(yaw) * 5, p[1] + 1 + 6.5D * GuardianShapes.easeOut(age() / 1.4D), p[2] - Math.cos(yaw) * 5};
		}

		private double shown(){
			double k = GuardianShapes.clamp(age() / 0.5D);
			if (broken >= 0) k *= 1 - GuardianShapes.clamp((age() - broken) / 0.15D);
			if (cut >= 0) k *= 1 - GuardianShapes.easeIn((age() - cut) / 0.42D);
			return k;
		}

		@Override
		void tick(World world){
			if (cut >= 0 || broken >= 0) return;
			EntityNatureGuardian b = NatureScenes.boss(boss);
			if (b == null || age() > 0.4D && b.getCurrentAction() != BossActions.JUDGEMENT){
				fail();
				return;
			}
			if ((int)(age() * 20) % 6 == 0) EarthEffects.add(Leaves.into(b.posX, b.posY + 4.5D, b.posZ, 12, 16, 0.3D, 0.7D, NatureBody.leaves(b)));
			for (int i = GuardianBits.many(5); i > 0; i--) GuardianBits.inward(b.posX, b.posY + 4.6D, b.posZ, 7, 0.4D, 0.06D, i % 2 == 0 ? season == 2 ? GuardianDraw.WHITE : NatureBody.GOLDEN : tint);
		}

		/** A sickle moon that faces whoever looks. */
		private void sickle(Tessellator t, double[] cam, double[][] v, double r, double thin, double grow){
			double[] m = minus(moon(), cam);
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i <= 44; i++){
				double a = -0.62D * Math.PI + 1.24D * Math.PI * i / 44 + 0.7D, k = Math.cos((i / 44.0D * 2 - 1) * Math.PI / 2), c = Math.cos(a), s = Math.sin(a), out = r + grow, in = r - r * thin * k - grow * 0.6D * k;
				t.addVertex(m[0] + (v[0][0] * c + v[1][0] * s) * out, m[1] + (v[0][1] * c + v[1][1] * s) * out, m[2] + (v[0][2] * c + v[1][2] * s) * out);
				t.addVertex(m[0] + (v[0][0] * c + v[1][0] * s) * in, m[1] + (v[0][1] * c + v[1][1] * s) * in, m[2] + (v[0][2] * c + v[1][2] * s) * in);
			}
			t.draw();
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = shown();
			if (k > 0.01D){
				fallen = cut < 0 ? 0 : (age() - cut) / 0.42D;
				for (int i = 0; i < (fallen > 0 ? lines.size() : 1); i++){
					on = fallen > 0 ? lines.get(i) : null;
					GL11.glColor4f(0.14F * tint[0] + 0.02F, 0.03F * tint[1], 0.12F * tint[2], (float)(0.80D * k));
					sickle(t, cam, GuardianDraw.view(), 6.4D * GuardianShapes.overshoot(age() / 1.2D), 0.42D, 0.28D);
				}
			}
			if (cut < 0) return;
			double since = age() - cut;
			GL11.glColor4f(0.03F, 0.01F, 0.01F, 0.95F);
			for (double[][] l : lines) strip(t, cam, lx, lz, l[0][0], l[0][1], l[1], 0, NatureRules.HARVEST_FAR, 0.55D * (1 - GuardianShapes.smooth(since / 1.8D)), 0.004D);
			if (since < 0.18D){
				GL11.glColor4f(INK[0], INK[1], INK[2], (float)(0.96D * (1 - since / 0.18D)));
				for (double[][] l : lines) wave(t, cam, l, 1.6D, since);
			}
		}

		/** The blade over the field: a crescent on its edge, as tall as a house, all along the line. */
		private void wave(Tessellator t, double[] cam, double[][] line, double wide, double since){
			double[] way = line[0], ground = line[1];
			double run = NatureRules.HARVEST_FAR * GuardianShapes.easeOut(since / 0.10D);
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i <= 40; i++){
				double k = i / 40.0D, d = run * k, up = 9.5D * Math.pow(Math.sin(Math.PI * Math.min(1, 0.03D + 0.95D * k)), 0.75D), w = wide * (0.3D + 0.7D * Math.sin(Math.PI * k));
				double px = lx + way[0] * d - cam[0], pz = lz + way[1] * d - cam[2], g = height(ground, d) - cam[1];
				t.addVertex(px, g + Math.max(-0.1D, up - w * 1.7D), pz);
				t.addVertex(px, g + up, pz);
			}
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = shown(), age = age();
			float r1 = tint[0], g1 = tint[1], b1 = tint[2];
			if (k > 0.01D){
				double r = 6.4D * GuardianShapes.overshoot(age / 1.2D);
				for (int i = 0; i < (fallen > 0 ? lines.size() : 1); i++){
				on = fallen > 0 ? lines.get(i) : null;
				GL11.glColor4f(r1 * (season == 2 ? 0.5F : 1), g1 * 0.7F, b1 * 0.8F, (float)(0.75D * k));
				sickle(t, cam, view, r, 0.42D, 0);
				GL11.glColor4f(r1 * 0.5F + 0.5F, g1 * 0.5F + 0.5F, b1 * 0.5F + 0.3F, (float)(0.8D * k));
				sickle(t, cam, view, r, 0.10D, 0);
				GL11.glColor4f(r1 * (season == 2 ? 0.5F : 1), g1 * 0.7F, b1, (float)(0.18D * k));
				sickle(t, cam, view, r, 0.42D, 0.7D);
				}
			}
			if (aimed >= 0 && cut < 0 && broken < 0) for (double[][] l : lines) lane(t, cam, lx, lz, l[0][0], l[0][1], l[1], NatureRules.HARVEST_FAR, NatureRules.HARVEST_HALF, (age - aimed) / wait);
			if (cut < 0) return;
			double since = age - cut, q = since / 0.7D, heat = 1 - since / 1.8D;
			for (double[][] l : lines){
				if (q < 1){
					GL11.glColor4f(r1, g1, b1, (float)(0.85D * (1 - q)));
					wave(t, cam, l, 2.4D * (1 - q), since);
					GL11.glColor4f(1, 0.6F + 0.4F * g1, 0.5F + 0.5F * b1, (float)(1 - q));
					wave(t, cam, l, 0.7D * (1 - q), since);
					GL11.glColor4f(r1, g1, b1, (float)(0.5D * (1 - q)));
					strip(t, cam, lx, lz, l[0][0], l[0][1], l[1], 0, NatureRules.HARVEST_FAR, NatureRules.HARVEST_HALF * (1 + q), 0.01D);
				}
				if (heat <= 0) continue;
				GL11.glColor4f(r1, g1, b1, (float)(0.8D * heat));
				strip(t, cam, lx, lz, l[0][0], l[0][1], l[1], 0, NatureRules.HARVEST_FAR, 0.8D * heat, 0.012D);
				GL11.glColor4f(1, 0.9F, 0.6F + 0.4F * b1, (float)heat);
				strip(t, cam, lx, lz, l[0][0], l[0][1], l[1], 0, NatureRules.HARVEST_FAR, 0.2D * heat, 0.02D);
			}
		}

		@Override
		double dark(){
			return 0.85D * shown();
		}
	}

	// ---------------------------------------------------------------- winter: the tree

	/** A slice of a ring on the ground. Angles in degrees, of x over z. */
	private static void slice(Tessellator t, double x, double y, double z, double from, double to, double inner, double outer, float[] c, double white, double alphaIn, double alphaOut){
		int n = Math.max(2, (int)Math.ceil(Math.abs(to - from) / 6.0D));
		t.startDrawing(GL11.GL_TRIANGLE_STRIP);
		for (int i = 0; i <= n; i++){
			double a = Math.toRadians(GuardianShapes.lerp(from, to, i / (double)n)), s = Math.sin(a), k = Math.cos(a);
			GuardianDraw.colour(t, c, white, alphaIn);
			t.addVertex(x + s * inner, y, z + k * inner);
			GuardianDraw.colour(t, c, white, alphaOut);
			t.addVertex(x + s * outer, y, z + k * outer);
		}
		t.draw();
	}

	/** The tree at the end of the world: dead wood as tall as a tower. Roots as thick as a house come down around it, and it falls when it is cut. */
	static final class Tree extends EarthScenes.Scene {
		private static final int JOINTS = 9;
		private static final double GROW = 1.9D, FALL = 1.25D;
		final int boss;
		private final World world;
		private final GuardianRock.Look bark, snow, ice;
		/** Of each piece of wood: from, to, half, when it grows. */
		private final List<double[]> wood = new ArrayList<double[]>();
		/** Of each root that comes down: its slice, when it began, how long it waits, 1 once it is down. */
		private final List<double[]> slams = new ArrayList<double[]>();
		private final double base, fx, fz;
		private double ended = -1;
		private boolean cut, down;

		Tree(World world, int boss, double x, double y, double z, double base, double lookX, double lookZ){
			this.world = world;
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.base = base;
			// it falls away from him
			fx = -lookX;
			fz = -lookZ;
			tint = NatureBody.FROST;
			life = NatureRules.TREE_END / 20.0D + 1.5D;
			bark = bark(world, x, y + 1, z);
			// dead and frozen to the heart
			bark.meta = 2;
			bark.r = 1.05F;
			bark.g = 1.22F;
			bark.b = 1.45F;
			snow = snow(bark, false);
			ice = snow(bark, true);
			double[] p = {0, -1, 0};
			for (int i = 0; i < 9; i++){
				double[] q = {0.9D * Math.sin(i * 0.8D + 1), -1 + 2.2D * (i + 1), 0.9D * Math.cos(i * 1.1D)};
				put(p, q, 1.55D - 0.135D * i, i / 14.0D);
				if (i >= 3) for (int j = 0; j < 2; j++) branch(q, i * 2.4D + j * 2.7D + h(3, i, j), 5.2D - 0.42D * (i - 3), 0.55D - 0.04D * i, (i + 1) / 14.0D, i * 10 + j);
				p = q;
			}
			// what holds it up
			for (int i = 0; i < 8; i++){
				double a = TAU * (i + 0.5D) / 8, s = Math.sin(a), c = Math.cos(a);
				put(new double[]{s * 0.8D, 2.6D, c * 0.8D}, new double[]{s * 2.2D, 0.5D, c * 2.2D}, 0.5D, 0.05D);
				put(new double[]{s * 2.2D, 0.5D, c * 2.2D}, new double[]{s * 3.8D, -0.3D, c * 3.8D}, 0.38D, 0.12D);
			}
		}

		private void put(double[] a, double[] b, double half, double when){
			wood.add(new double[]{a[0], a[1], a[2], b[0], b[1], b[2], half, when});
		}

		private void branch(double[] from, double a, double length, double half, double when, int seed){
			double[] p = from;
			for (int i = 0; i < 3; i++){
				a += (h(seed, i, 1) - 0.5D) * 1.3D;
				double l = length / 3 * (1.1D - 0.15D * i), up = l * (0.35D + 0.35D * i * h(seed, i, 2));
				double[] q = {p[0] + Math.sin(a) * l, p[1] + up, p[2] + Math.cos(a) * l};
				put(p, q, half * (1 - 0.25D * i), when + 0.07D * i);
				if (i > 0){
					double b = a + (h(seed, i, 3) < 0.5D ? 1 : -1) * 0.9D, m = l * 0.8D;
					put(q, new double[]{q[0] + Math.sin(b) * m, q[1] + m * 0.7D, q[2] + Math.cos(b) * m}, half * 0.45D, when + 0.07D * i + 0.08D);
				}
				p = q;
			}
		}

		@Override
		boolean warns(){
			return true;
		}

		void slam(int slices, double wait){
			for (int i = 0; i < 8; i++) if ((slices >> i & 1) != 0) slams.add(new double[]{i, age(), wait, 0});
		}

		void end(boolean cut){
			if (ended >= 0) return;
			ended = age();
			this.cut = cut;
			life = ended + (cut ? FALL + 1.3D : 1.4D);
			for (double[] s : slams) if (s[3] == 0) s[2] = 1.0E6D;
			if (cut) GuardianScreen.hit(x, y + 3, z, 0.8D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 48), GuardianDraw.WHITE);
		}

		/** Where a point of the wood is now, x and z from its foot. */
		private double[] place(double px, double py, double pz){
			if (ended < 0) return new double[]{x + px, y + py, z + pz};
			double since = age() - ended;
			if (!cut) return new double[]{x + px, y + py - 24 * GuardianShapes.easeIn(since / 1.4D), z + pz};
			double a = Math.PI / 2 * 0.97D * GuardianShapes.easeIn(since / FALL), along = px * fx + pz * fz, more = along * Math.cos(a) + py * Math.sin(a) - along, sink = 2.2D * GuardianShapes.easeIn((since - FALL - 0.4D) / 0.9D);
			return new double[]{x + px + fx * more, y + py * Math.cos(a) - along * Math.sin(a) + 1.2D * Math.sin(a) - sink, z + pz + fz * more};
		}

		@Override
		void tick(World world){
			double age = age();
			if (ended < 0 && age > 0.5D && !doing(boss, BossActions.ROCK_RAIN)) end(false);
			if (age < GROW) for (int i = GuardianBits.many(4); i > 0; i--){
				double a = random() * TAU;
				GuardianBits.dust(x + Math.cos(a) * 2.4D, y + 0.3D, z + Math.sin(a) * 2.4D, Math.cos(a) * 3, 1.5D, Math.sin(a) * 3, 1.0D, 1.1D, POWDER);
			}
			for (double[] s : slams){
				if (s[3] > 0 || age < s[1] + s[2]) continue;
				s[3] = 1;
				double a = Math.toRadians(base + s[0] * NatureRules.SLICE), dx = Math.sin(a), dz = Math.cos(a);
				for (int i = 0; i < 3; i++){
					double d = 5 + 6 * i, px = x + dx * d, pz = z + dz * d, g = EarthShow.ground(world, px, y, pz, 3, 4);
					EarthEffects.add(new EarthScenes.Slabs(world, (int)(s[0] * 31 + i), px, g, pz, 1.8D + 0.7D * i));
					for (int j = GuardianBits.many(5); j > 0; j--) GuardianBits.dust(px + GuardianBits.jitter(2), g + 0.3D, pz + GuardianBits.jitter(2), GuardianBits.jitter(5), 2 * random(), GuardianBits.jitter(5), 1.0D, 1.2D, POWDER);
				}
				EarthEffects.add(new Ice(world, (int)(s[0] * 17 + age * 20), x, y, z, dx, dz, ice));
				if (shaken != age) GuardianScreen.hit(x + dx * 6, y + 1, z + dz * 6, 0.9D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 48), tint);
				shaken = age;
			}
			if (cut && !down && age > ended + FALL){
				down = true;
				for (int i = 0; i < 4; i++) EarthEffects.add(new EarthScenes.Blow(x + fx * (4 + 5 * i), y, z + fz * (4 + 5 * i), 0.5D, tint));
				EarthEffects.add(Leaves.thrown(x + fx * 11, y + 1, z + fz * 11, 6, 120, 9, 7, 3.0D, new float[][]{GuardianDraw.WHITE, NatureBody.FROST}).on(y));
				for (int i = GuardianBits.many(50); i > 0; i--){
					double d = 20 * random();
					GuardianBits.chip(world, bark, x + fx * d, y + 1.5D, z + fz * d, GuardianBits.jitter(7), 3 + 6 * random(), GuardianBits.jitter(7), 1.8D, 0.25D);
				}
				GuardianScreen.hit(x + fx * 8, y + 1, z + fz * 8, 1.1D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 48), tint);
			}
		}

		private double shaken = -1;

		@Override
		void stones(Tessellator t, double[] cam){
			double age = age(), grown = GuardianShapes.easeOut(age / GROW) * 1.25D, thin = cut ? 1 - GuardianShapes.easeIn((age - ended - FALL - 0.4D) / 0.9D) : 1;
			int n = 0;
			for (double[] w : wood){
				double k = GuardianShapes.clamp((grown - w[7]) / 0.16D);
				n++;
				if (k <= 0) continue;
				limb(t, cam, place(w[0], w[1], w[2]), place(GuardianShapes.lerp(w[0], w[3], k), GuardianShapes.lerp(w[1], w[4], k), GuardianShapes.lerp(w[2], w[5], k)), w[6] * (0.4D + 0.6D * GuardianShapes.clamp(grown)) * thin, bark);
				if (k < 1 || ended >= 0 && cut) continue;
				double flat = Math.hypot(w[3] - w[0], w[5] - w[2]), white = GuardianShapes.clamp((grown - w[7] - 0.2D) / 0.3D), half = w[6];
				if (white <= 0 || flat < 0.4D * Math.abs(w[4] - w[1])) continue;
				// snow lies on what is level, and ice hangs under it
				limb(t, cam, place(w[0], w[1] + half * 0.85D, w[2]), place(w[3], w[4] + half * 0.85D, w[5]), half * 0.72D * white, snow);
				for (int i = 0; i < 2; i++){
					double q = 0.25D + 0.5D * i + 0.2D * h(11, n, i), tall = (0.7D + 1.1D * h(12, n, i)) * white;
					double[] p = place(GuardianShapes.lerp(w[0], w[3], q), GuardianShapes.lerp(w[1], w[4], q) - half * 0.7D, GuardianShapes.lerp(w[2], w[5], q));
					GuardianRock.spike(t, GuardianShapes.turned(GuardianShapes.at(p[0] - cam[0], p[1] - cam[1], p[2] - cam[2]), 0, 180), 0.13D, tall, 0, ice, true);
				}
			}
			for (double[] s : slams) root(t, cam, s, age);
		}

		/** It rears out of the ground, hangs over the slice, comes down, and sinks. */
		private void root(Tessellator t, double[] cam, double[] s, double age){
			double since = age - s[1], wait = Math.min(s[2], 1.8D), left = s[2] - since, gone = left > 0 ? ended >= 0 ? GuardianShapes.clamp((age - ended) / 0.4D) : 0 : GuardianShapes.easeIn((-left - 0.45D) / 0.6D);
			if (gone >= 1) return;
			double up = GuardianShapes.easeOut(since / (wait * 0.7D)), fall = left > 0.16D ? 0 : GuardianShapes.easeIn(1 - Math.max(0, left) / 0.16D), a = Math.toRadians(base + s[0] * NatureRules.SLICE), dx = Math.sin(a), dz = Math.cos(a);
			double[] before = null;
			for (int j = 0; j <= JOINTS; j++){
				double k = j / (double)JOINTS, bend = Math.toRadians(76 - 62 * k), far = 19.5D * k;
				// reared: a curl over the slice; down: flat along it
				double rx = 1.5D + 11.5D * Math.sin(k * 1.5D) * up, ry = -2 + (15.5D * Math.sin(Math.min(1, k * 1.15D) * 2.5D) + 2) * up * (0.55D + 0.45D * Math.sin(bend));
				double d = GuardianShapes.lerp(rx, 1.5D + far, fall), v = GuardianShapes.lerp(ry, 0.35D + 0.5D * Math.sin(k * 9 + s[0]), fall) - 3.0D * gone, side = 0.8D * Math.sin(k * 5 + s[0] * 2) * k;
				double[] p = {x + dx * d + dz * side, y + v, z + dz * d - dx * side};
				double half = (1.05D - 0.72D * k) * (0.3D + 0.7D * up) * (1 - 0.7D * gone);
				if (before != null) limb(t, cam, before, p, half, bark);
				if (before != null && j % 2 == 0) limb(t, cam, new double[]{before[0], before[1] + half * 0.5D, before[2]}, new double[]{p[0], p[1] + half * 0.5D, p[2]}, half * 0.72D, snow);
				before = p;
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double age = age(), cx = x - cam[0], cy = y + 0.07D - cam[1], cz = z - cam[2];
			for (double[] s : slams){
				double since = age - s[1], k = since / s[2], mid = base + s[0] * NatureRules.SLICE, half = NatureRules.SLICE / 2 - 0.6D;
				if (s[2] > 1000) continue;
				if (k >= 1){
					double left = 1 - (since - s[2]) / 0.7D;
					if (left > 0) slice(t, cx, cy, cz, mid - half, mid + half, 1.5D, NatureRules.TREE_FAR, tint, 0.4D, 0.75D * left, 0.2D * left);
					continue;
				}
				double in = GuardianShapes.clamp(k * 6);
				slice(t, cx, cy, cz, mid - half, mid + half, 0, NatureRules.TREE_FAR, GuardianDraw.DANGER, 0, 0.20D * in, 0.20D * in);
				slice(t, cx, cy + 0.01D, cz, mid - half, mid + half, 0, NatureRules.TREE_FAR * k, GuardianDraw.DANGER, 0, 0.10D, 0.42D);
				slice(t, cx, cy + 0.012D, cz, mid - half, mid + half, NatureRules.TREE_FAR - 0.2D, NatureRules.TREE_FAR, GuardianDraw.DANGER, 0.45D, 0.9D * in, 0.9D * in);
				slice(t, cx, cy + 0.012D, cz, mid - half, mid - half + 0.6D, 1, NatureRules.TREE_FAR, GuardianDraw.DANGER, 0.45D, 0.9D * in, 0.9D * in);
				slice(t, cx, cy + 0.012D, cz, mid + half - 0.6D, mid + half, 1, NatureRules.TREE_FAR, GuardianDraw.DANGER, 0.45D, 0.9D * in, 0.9D * in);
			}
			if (ended >= 0) return;
			GuardianDraw.ring(t, cx, cy, cz, 0, 6.5D * GuardianShapes.easeOut(age), tint, 0.2D, 0.6D, 0);
			// the cold climbs it
			double grown = GuardianShapes.easeOut(age / GROW), beat = 0.65D + 0.35D * Math.sin(age * 5);
			t.startDrawingQuads();
			for (int i = 0; i < 4; i++){
				double[] before = null;
				for (int j = 0; j <= 26 * grown; j++){
					double up = j * 0.72D, a = i * TAU / 4 + up * 0.42D, at = (up + 1) / 2.2D - 1, r = 1.95D - 0.055D * up, wave = 0.9D * Math.sin(Math.max(0, at) * 0.8D + 1) * Math.min(1, up / 1.2D), wide = 0.9D * Math.cos(Math.max(0, at) * 1.1D) * Math.min(1, up / 1.2D);
					double[] p = {cx + wave + Math.sin(a) * r, cy + up, cz + wide + Math.cos(a) * r};
					if (before != null) GuardianDraw.beam(t, before, p, 0.10D, 0.10D, tint, 0.5D, 0.8D * beat * (0.5D + 0.5D * Math.sin(up * 1.3D - age * 9 + i)));
					before = p;
				}
			}
			t.draw();
		}

		@Override
		double dark(){
			return 0.75D * GuardianShapes.clamp(age() / 1.2D) * (ended < 0 ? 1 : 1 - GuardianShapes.clamp((age() - ended) / 0.8D));
		}
	}

	/** Where a root came down the cold breaks out on both sides of it. */
	static final class Ice extends EarthScenes.Scene {
		private final List<double[]> spikes = new ArrayList<double[]>();
		private final GuardianRock.Look ice;

		Ice(World world, int seed, double x, double y, double z, double dx, double dz, GuardianRock.Look ice){
			this.x = x;
			this.y = y;
			this.z = z;
			this.ice = ice;
			tint = NatureBody.FROST;
			life = 1.9D;
			for (int i = GuardianBits.many(20); i > 0; i--){
				double d = 3.5D + 15 * h(seed, i, 1), side = (i % 2 == 0 ? 1 : -1) * (1.0D + (0.05D + 0.16D * d) * h(seed, i, 2)), px = x + dx * d + dz * side, pz = z + dz * d - dx * side;
				spikes.add(new double[]{px, EarthShow.ground(world, px, y, pz, 3, 4), pz, Math.toDegrees(Math.atan2(dz * side, -dx * side)), 1.1D + 2.3D * h(seed, i, 3), 0.17D + 0.15D * h(seed, i, 4), 0.012D * d, 14 + 26 * h(seed, i, 5)});
			}
		}

		@Override
		void stones(Tessellator t, double[] cam){
			for (double[] s : spikes){
				double k = GuardianShapes.hold((age() - s[6]) / 1.6D, 0.08D, 0.35D);
				if (k <= 0) continue;
				double[] m = GuardianShapes.at(s[0] - cam[0], s[1] - cam[1] - 0.1D - s[4] * (1 - k), s[2] - cam[2]);
				GuardianRock.spike(t, GuardianShapes.turned(GuardianShapes.turned(m, 1, s[3]), 0, s[7]), s[5], s[4], 0, ice, true);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double left = 1 - age() / 0.8D;
			if (left <= 0) return;
			t.startDrawingQuads();
			for (double[] s : spikes) GuardianDraw.beam(t, new double[]{s[0] - cam[0], s[1] - cam[1], s[2] - cam[2]}, new double[]{s[0] - cam[0], s[1] + s[4] * 1.6D - cam[1], s[2] - cam[2]}, 0.3D * left, 0.02D, tint, 0.4D, 0.7D * left);
			t.draw();
		}
	}

	// ---------------------------------------------------------------- winter: the great scythe

	/** His scythe, as long as the field is wide, at the height of a knee. Close to him, or in the air, is safe. */
	static final class Reap extends EarthScenes.Scene {
		private static final double SIZE = 3.35D;
		final int boss;
		private final double base;
		private final int season;
		private double ended = -1;
		private int laps;

		Reap(int boss, double x, double y, double z, double base, int season, float[] tint){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.base = base;
			this.season = season;
			this.tint = tint;
			life = (NatureRules.REAP_END - 6) / 20.0D + 0.3D;
		}

		@Override
		boolean warns(){
			return true;
		}

		void end(){
			if (ended >= 0) return;
			ended = age();
			life = ended + 0.4D;
			EarthEffects.add(new ArcaneScenes.Shards(x, y + 1.5D, z, 2.5D, 60, 12, 0.4D, 1.2D, tint));
		}

		/** Ticks since the move began, that was six before this. */
		private double tick(){
			return age() * 20 + 6;
		}

		private double shown(){
			double tick = tick();
			return GuardianShapes.overshoot((tick - NatureRules.REAP_GROW) / 16.0D) * (1 - GuardianShapes.easeIn((tick - NatureRules.REAP_SECOND - NatureRules.REAP_LAP2 - 1) / 9.0D)) * (ended < 0 ? 1 : 1 - GuardianShapes.clamp((age() - ended) / 0.3D));
		}

		@Override
		void tick(World world){
			if (ended < 0 && age() > 0.5D && age() < life - 0.4D && !doing(boss, BossActions.RUNE_CUT)) end();
			double tick = tick(), now = NatureRules.reap(tick);
			boolean runs = ended < 0 && now != NatureRules.reap(tick - 1);
			if (!runs) return;
			if (laps == 0 || laps == 1 && tick > NatureRules.REAP_SECOND){
				laps++;
				GuardianScreen.hit(x, y + 2, z, (laps == 1 ? 0.7D : 0.35D) * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 40), tint);
			}
			double a = Math.toRadians(base + now), s = Math.sin(a), c = Math.cos(a), way = tick < NatureRules.REAP_SECOND ? 1 : -1;
			Leaves l = Leaves.thrown(x, y, z, 0, 0, 0, 0, 2.2D, season == 2 ? new float[][]{GuardianDraw.WHITE, NatureBody.FROST} : new float[][]{NatureBody.AUTUMN, NatureBody.GOLDEN}).on(y);
			for (int i = GuardianBits.many(9); i > 0; i--){
				double d = NatureRules.REAP_NEAR + (NatureRules.REAP_FAR - NatureRules.REAP_NEAR) * random(), px = x + s * d, pz = z + c * d;
				if (i % 2 == 0) l.from(px, y + 0.4D, pz, c * way * 6, 2 + 5 * random(), -s * way * 6);
				else GuardianBits.streak(px, y + 0.4D, pz, c * way * 14, 2 + 4 * random(), -s * way * 14, 0.45D, 0.06D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
				if (i % 3 == 0) GuardianBits.dust(px, y + 0.2D, pz, c * way * 5, 1.2D, -s * way * 5, 0.8D, 0.9D, season == 2 ? POWDER : GuardianBits.dust(GuardianRock.ground(world, px, y, pz)));
			}
			EarthEffects.add(l);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = shown(), tick = tick();
			if (k <= 0.02D) return;
			stroke(t, cam, tick);
			// the edge goes ahead
			double turn = 90 * GuardianShapes.lerp(1, -1, GuardianShapes.smooth((tick - NatureRules.REAP_FIRST - NatureRules.REAP_LAP) / (NatureRules.REAP_SECOND - NatureRules.REAP_FIRST - NatureRules.REAP_LAP)));
			double[] m = GuardianShapes.at(x - cam[0], y + 0.6D - cam[1], z - cam[2]);
			m = GuardianShapes.turned(GuardianShapes.turned(m, 1, base + NatureRules.reap(tick)), 0, 90 - 1.5D);
			NatureBody.scythe(t, GuardianShapes.moved(GuardianShapes.scaled(GuardianShapes.turned(m, 1, turn), SIZE * k), 0, 3.2D, 0), season);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double tick = tick(), k = GuardianShapes.clamp(shown()), cx = x - cam[0], cy = y + 0.06D - cam[1], cz = z - cam[2], fill = GuardianShapes.clamp((tick - 6) / (NatureRules.REAP_FIRST - 6.0D));
			double on = GuardianShapes.clamp((tick - 6) / 5.0D) * (1 - GuardianShapes.clamp((tick - NatureRules.REAP_SECOND - NatureRules.REAP_LAP2) / 5.0D)) * (ended < 0 ? 1 : 0);
			if (on > 0){
				GuardianDraw.ring(t, cx, cy, cz, NatureRules.REAP_NEAR, NatureRules.REAP_FAR, GuardianDraw.DANGER, 0, 0.16D * on, 0.16D * on);
				if (fill < 1) GuardianDraw.ring(t, cx, cy + 0.01D, cz, NatureRules.REAP_NEAR, GuardianShapes.lerp(NatureRules.REAP_NEAR, NatureRules.REAP_FAR, fill), GuardianDraw.DANGER, 0, 0.08D, 0.36D);
				GuardianDraw.ring(t, cx, cy + 0.012D, cz, NatureRules.REAP_FAR - 0.18D, NatureRules.REAP_FAR, GuardianDraw.DANGER, 0.45D, 0.9D * on, 0.9D * on);
				// inside of this he does not reach
				GuardianDraw.ring(t, cx, cy + 0.012D, cz, NatureRules.REAP_NEAR - 0.18D, NatureRules.REAP_NEAR, NatureBody.SPRING, 0.4D, 0.95D * on, 0.95D * on);
			}
			double now = NatureRules.reap(tick), way = tick < NatureRules.REAP_SECOND ? 1 : -1, back = Math.min(80, way > 0 ? now : 360 - now);
			if (k <= 0.02D || now == NatureRules.reap(tick - 2) || back < 1) return;
			for (int i = 0; i < 8; i++){
				double a = base + now - way * back * i / 8, b = base + now - way * back * (i + 1) / 8, f = 1 - i / 8.0D;
				slice(t, cx, cy + 0.5D, cz, a, b, NatureRules.REAP_NEAR, NatureRules.REAP_FAR * 0.98D, tint, 0.5D * f, 0.05D * f, 0.75D * f * f);
				slice(t, cx, cy + 0.52D, cz, a, b, NatureRules.REAP_FAR * 0.93D, NatureRules.REAP_FAR, GuardianDraw.WHITE, 1, 0, 0.8D * f * f);
				for (int j = 0; j < 3; j++) edge(t, cx, cy, cz, a, b, NatureRules.REAP_FAR * (0.62D + 0.17D * j), (1.1D + 0.8D * j) * (0.25D + 0.75D * f), f * f);
			}
		}

		/** The stroke, as it would be inked: a crescent as wide as a house at the blade, that ends in a point. */
		private void stroke(Tessellator t, double[] cam, double tick){
			boolean second = tick >= NatureRules.REAP_SECOND;
			double since = tick - (second ? NatureRules.REAP_SECOND + NatureRules.REAP_LAP2 : NatureRules.REAP_FIRST + NatureRules.REAP_LAP), left = 1 - GuardianShapes.clamp(since / 7.0D);
			double now = NatureRules.reap(tick), way = second ? -1 : 1, back = Math.min(150, way > 0 ? now : 360 - now);
			if (back < 1 || left <= 0) return;
			crescent(t, cam, now, way * back, 7.4D * left, 0.45D, INK, 0.9D);
			crescent(t, cam, now, way * back * 0.97D, 6.4D * left, 0.22D, season == 2 ? new float[]{0.30F, 0.72F, 1.0F} : tint, 0.95D);
			crescent(t, cam, now, way * back * 0.92D, 3.4D * left, 0.10D, GuardianDraw.mix(tint, GuardianDraw.WHITE, 0.4D), 0.97D);
			crescent(t, cam, now, way * back * 0.86D, 1.1D * left, 0, GuardianDraw.WHITE, 1);
		}

		private void crescent(Tessellator t, double[] cam, double now, double back, double wide, double more, float[] c, double alpha){
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i <= 36; i++){
				double k = i / 36.0D, a = Math.toRadians(base + now - back * k), s = Math.sin(a), q = Math.cos(a), w = wide * Math.pow(1 - k, 0.75D) * Math.min(1, 0.55D + k * 6), far = NatureRules.REAP_FAR + more * (1 - k), up = 1.0D + 1.5D * k * (1 - k);
				t.setColorRGBA_F(c[0], c[1], c[2], (float)(alpha * (1 - k * k)));
				t.addVertex(x + s * far - cam[0], y + up + 0.42D * w - cam[1], z + q * far - cam[2]);
				t.addVertex(x + s * (far - w) - cam[0], y + up - 0.10D * w + 0.02D * (0.45D - more) - cam[1], z + q * (far - w) - cam[2]);
			}
			t.draw();
		}

		/** A wall of light that the blade leaves standing behind it, thin at the top. */
		private void edge(Tessellator t, double cx, double cy, double cz, double from, double to, double r, double tall, double k){
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i <= 4; i++){
				double a = Math.toRadians(GuardianShapes.lerp(from, to, i / 4.0D)), s = Math.sin(a), c = Math.cos(a);
				GuardianDraw.colour(t, tint, 0.7D, 0.85D * k);
				t.addVertex(cx + s * r, cy + 0.35D, cz + c * r);
				GuardianDraw.colour(t, tint, 0.1D, 0);
				t.addVertex(cx + s * r * 1.03D, cy + 0.35D + tall, cz + c * r * 1.03D);
			}
			t.draw();
		}

		@Override
		double dark(){
			return 0.6D * GuardianShapes.clamp(shown());
		}
	}

	// ---------------------------------------------------------------- the end

	/** Winter comes over him, snow falls, he is a dead tree; and then it is spring, all at once. */
	static final class Death extends EarthScenes.Scene {
		private final World world;
		private final List<double[]> flowers = new ArrayList<double[]>();
		private boolean burst;

		Death(World world, double x, double y, double z){
			this.world = world;
			this.x = x;
			this.y = y;
			this.z = z;
			tint = NatureBody.FROST;
			life = NatureRules.DIE_BURST / 20.0D + 4.5D;
			for (int i = 0; i < 70; i++){
				double a = random() * TAU, r = 0.8D + 7.5D * Math.sqrt(random()), px = x + Math.cos(a) * r, pz = z + Math.sin(a) * r;
				flowers.add(new double[]{px, EarthShow.ground(world, px, y, pz, 3, 4), pz, r * 0.09D + 0.15D * random(), 0.16D + 0.12D * random(), random(), random() * 6});
			}
		}

		private double tick(){
			return age() * 20;
		}

		private double since(){
			return age() - NatureRules.DIE_BURST / 20.0D;
		}

		@Override
		void tick(World world){
			double tick = tick();
			if (tick > 12 && !burst) for (int i = GuardianBits.many(4); i > 0; i--){
				double a = random() * TAU, r = 7 * Math.sqrt(random());
				GuardianBits.mote(x + Math.cos(a) * r, y + 6.5D, z + Math.sin(a) * r, GuardianBits.jitter(0.6D), -3.0D, GuardianBits.jitter(0.6D), 2.2D, 0.05D, GuardianDraw.WHITE);
			}
			if (tick > 84 && !burst) for (int i = GuardianBits.many(6); i > 0; i--) GuardianBits.inward(x, y + 2.7D, z, 6, 0.4D, 0.06D, i % 2 == 0 ? NatureBody.PETAL : NatureBody.SPRING);
			if (burst || since() < 0) return;
			burst = true;
			float[][] c = {NatureBody.PETAL, {1, 0.82F, 0.9F}, {1, 0.95F, 0.97F}, {0.46F, 0.84F, 0.34F}};
			EarthEffects.add(new EarthScenes.Shout(x, y + 2.7D, z, NatureBody.PETAL, 1.1D));
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.9D, NatureBody.PETAL));
			EarthEffects.add(Leaves.thrown(x, y + 2.8D, z, 1.2D, 240, 11, 8, 5.0D, c).on(y));
			for (int i = 0; i < 5; i++) EarthEffects.add(new Soul(x, y + 1.2D, z, TAU * i / 5, 2.6D, 3.2D + 0.25D * i));
			GuardianRock.Look bark = bark(world, x, y + 2, z);
			for (int i = GuardianBits.many(50); i > 0; i--) GuardianBits.chip(world, bark, x + GuardianBits.jitter(0.8D), y + 4.5D * random(), z + GuardianBits.jitter(0.8D), GuardianBits.jitter(6), 3 + 6 * random(), GuardianBits.jitter(6), 2.0D, 0.18D);
			GuardianScreen.hit(x, y + 2.7D, z, 1.1D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 48), NatureBody.PETAL);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double s = since(), light = 0.45D + 0.55D * GuardianBits.day(Minecraft.getMinecraft());
			if (s < 0) return;
			// flowers open on the ground, from him outward
			for (double[] f : flowers){
				double k = GuardianShapes.hold((s - f[3]) / (4.3D - f[3]), 0.10D, 0.2D), size = f[4] * k;
				if (size < 0.01D) continue;
				double px = f[0] - cam[0], py = f[1] - cam[1], pz = f[2] - cam[2], top = py + 0.28D * k;
				float[] c = f[5] < 0.4D ? NatureBody.PETAL : f[5] < 0.7D ? new float[]{1, 0.95F, 0.98F} : new float[]{1, 0.85F, 0.35F};
				t.startDrawing(GL11.GL_TRIANGLES);
				t.setColorRGBA_F((float)(0.25D * light), (float)(0.6D * light), (float)(0.2D * light), 1);
				t.addVertex(px - 0.03D, py, pz);
				t.addVertex(px + 0.03D, py, pz);
				t.addVertex(px, top, pz);
				for (int i = 0; i < 5; i++){
					double a = f[6] + TAU * i / 5, b = 0.55D;
					t.setColorRGBA_F((float)(c[0] * light * (i % 2 == 0 ? 1 : 0.86D)), (float)(c[1] * light * (i % 2 == 0 ? 1 : 0.86D)), (float)(c[2] * light * (i % 2 == 0 ? 1 : 0.86D)), 1);
					t.addVertex(px, top, pz);
					t.addVertex(px + Math.cos(a - b) * size, top + 0.35D * size, pz + Math.sin(a - b) * size);
					t.addVertex(px + Math.cos(a + b) * size, top + 0.35D * size, pz + Math.sin(a + b) * size);
				}
				t.draw();
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double tick = tick(), s = since(), cx = x - cam[0], cy = y + 0.05D - cam[1], cz = z - cam[2];
			if (s < 0){
				double k = GuardianShapes.smooth((tick - 14) / 50.0D);
				// frost over the ground
				GuardianDraw.ring(t, cx, cy, cz, 0, 7 * k, NatureBody.FROST, 0.4D, 0.30D * k, 0.02D);
				double up = GuardianShapes.easeIn((tick - 80) / 36.0D);
				if (up > 0) GuardianDraw.wall(t, cx, cy, cz, 0.7D, 1.4D, 9 * up, NatureBody.PETAL, 0.4D, 0.7D * up, frame());
				return;
			}
			double left = 1 - GuardianShapes.clamp(s / 3.4D);
			bloomSeal(t, cx, cy, cz, 8.0D * GuardianShapes.easeOut(s / 0.6D), age() * 0.5D, NatureBody.SPRING, NatureBody.PETAL, left);
			t.startDrawingQuads();
			for (int i = 0; i < 2; i++){
				GuardianDraw.colour(t, NatureBody.PETAL, 0.2D + 0.6D * i, 0.55D * left * left);
				double w = (i == 0 ? 1.5D : 0.6D) * left;
				GuardianDraw.line(t, new double[]{cx, cy, cz}, new double[]{cx, cy + 34, cz}, w, w * 0.4D);
			}
			t.draw();
		}

		@Override
		double dark(){
			return since() < 0 ? 0.55D * GuardianShapes.smooth((tick() - 10) / 40.0D) : 0;
		}
	}
}

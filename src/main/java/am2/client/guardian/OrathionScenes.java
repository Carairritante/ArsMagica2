package am2.client.guardian;

import am2.bosses.orathion.EntityOrathion;
import am2.bosses.orathion.client.OrathionBody;
import am2.bosses.orathion.client.OrathionSounds;
import am2.bosses.orathion.fight.CounterWindow;
import am2.bosses.orathion.fight.EntityOrathionLimb;
import am2.bosses.orathion.fight.OrathionRules;
import am2.bosses.orathion.fight.OrathionStrike;
import am2.spell.arsenal.ArsenalRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

/** What only Orathion does to the air and the ground. What he shares with the Guardians is in their files. */
final class OrathionScenes {
	private static final float[] GOLD = OrathionEffects.GOLD, VIOLET = OrathionEffects.VIOLET, NIGHT = OrathionEffects.NIGHT;

	private OrathionScenes() {}

	private static long frame() { return (long)Math.floor(GuardianDraw.now() * 12D); }

	private static Entity entity(int id) {
		World world = Minecraft.getMinecraft().theWorld;
		return world == null ? null : world.getEntityByID(id);
	}

	/** Four corners lying flat: a band from a to b, this wide to each side. Inside a batch of quads. */
	private static void band(Tessellator t, double x, double y, double z, double dx, double dz, double from, double to, double left, double right) {
		t.addVertex(x + dx * from - dz * left, y, z + dz * from + dx * left);
		t.addVertex(x + dx * to - dz * left, y, z + dz * to + dx * left);
		t.addVertex(x + dx * to - dz * right, y, z + dz * to + dx * right);
		t.addVertex(x + dx * from - dz * right, y, z + dz * from + dx * right);
	}

	/** Less light from what is on top of the camera: who is hit still has to see the way out. */
	private static double soft(double x, double y, double z) {
		return .22D + .78D * GuardianShapes.clamp((Math.sqrt(x * x + y * y + z * z) - 4D) / 14D);
	}

	/** A beam bright along its middle that fades to the sides. Inside a batch of quads. */
	private static void glow(Tessellator t, double[] a, double[] b, double halfA, double halfB, float[] tint, double white, double alpha) {
		double[] s = GuardianShapes.unit(GuardianShapes.cross(new double[]{b[0] - a[0], b[1] - a[1], b[2] - a[2]}, a));
		for (int side = -1; side <= 1; side += 2) {
			GuardianDraw.colour(t, tint, white, alpha);
			t.addVertex(a[0], a[1], a[2]);
			t.addVertex(b[0], b[1], b[2]);
			GuardianDraw.colour(t, tint, white, 0);
			t.addVertex(b[0] + s[0] * halfB * side, b[1] + s[1] * halfB * side, b[2] + s[2] * halfB * side);
			t.addVertex(a[0] + s[0] * halfA * side, a[1] + s[1] * halfA * side, a[2] + s[2] * halfA * side);
		}
	}

	// ---------------------------------------------------------------- warnings

	/** Durations are seconds in EarthEffects. Only Orathion warnings use the local game clock. */
	abstract static class Warning extends EarthScenes.Scene {
		private final long start = OrathionEffects.ticks;

		@Override
		double age() { return (OrathionEffects.ticks - start + (double)OrathionEffects.partial) / 20; }

		@Override
		boolean warns() { return true; }
	}

	/** Tip at distance d along the given unit direction, in the current batch. */
	private static void arrow(Tessellator t, double x, double y, double z, double dx, double dz, double d, double size) {
		x += dx * d;
		z += dz * d;
		for (int side = -1; side <= 1; side += 2) {
			double a = x - size * (dx + side * dz), b = z - size * (dz - side * dx);
			t.addVertex(x, y, z);
			t.addVertex(a, y, b);
			t.addVertex(a - .38 * size * dx, y, b - .38 * size * dz);
			t.addVertex(x - .38 * size * dx, y, z - .38 * size * dz);
		}
	}

	/** The perimeter never moves. The inner ring contracts to contact. */
	static final class Landing extends Warning {
		private final double radius;

		Landing(double x, double y, double z, double radius, double life) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.radius = radius;
			this.life = life;
			tint = GuardianDraw.DANGER;
		}

		@Override
		void seals(Tessellator t, double[] cam) {
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, .12, .76);
			GuardianDraw.flat(t, x - cam[0], y + .05 - cam[1], z - cam[2], radius, age() * 1.6);
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view) {
			double k = GuardianShapes.clamp(age() / life), r = radius;
			double cx = x - cam[0], cy = y + .06 - cam[1], cz = z - cam[2];
			double inner = r * (1 - .92 * OrathionRules.smooth(k));
			GuardianDraw.ring(t, cx, cy, cz, 0, r, tint, 0, .08 + .22 * k, .31);
			GuardianDraw.ring(t, cx, cy, cz, r * .955, r, tint, .4, .95, .95);
			GuardianDraw.ring(t, cx, cy, cz, inner - .26, inner, GOLD, .55, .1, .95);
			GuardianDraw.wall(t, cx, cy, cz, r, r, .5 + .9 * k, tint, .1, .4, frame());
			t.startDrawingQuads();
			GuardianDraw.colour(t, GOLD, .35, .44 + .5 * k);
			for (int i = 0; i < 8; i++) {
				double a = i * Math.PI / 4;
				arrow(t, cx, cy + .02, cz, Math.cos(a), Math.sin(a), .90 * r, .13 * r);
			}
			t.draw();
		}
	}

	/** A segmented crown at the actual target. One batch, no additional particles or GUI. */
	static final class Counter extends Warning {
		private final EntityOrathionLimb limb;

		private int last;
		private double flash = -10;

		Counter(EntityOrathionLimb limb) {
			this.limb = limb;
			life = 60;
		}

		@Override
		void tick(World world) {
			if (limb.isDead || limb.worldObj != world) {
				life = 0;
				return;
			}
			int current = limb.gauge();
			if (OrathionStrike.goal(last) > 0 && OrathionStrike.earned(current) > OrathionStrike.earned(last)) {
				flash = age();
				OrathionSounds.confirm();
			}
			last = current;
		}

		private static void point(Tessellator t, double[][] v, double x, double y, double z, double a, double r) {
			double u = Math.cos(a) * r, w = Math.sin(a) * r;
			t.addVertex(x + v[0][0] * u + v[1][0] * w, y + v[0][1] * u + v[1][1] * w, z + v[0][2] * u + v[1][2] * w);
		}

		static double fill(double progress, int slot) { return GuardianShapes.clamp(progress - slot); }

		@Override
		void lights(Tessellator t, double[] cam, double[][] view) {
			int value = limb.gauge(), count = OrathionStrike.goal(value);
			if (limb.isDead || !limb.here() || count < 1 || count > 8) return;
			double p = OrathionEffects.partial, progress = OrathionStrike.earned(value);
			double cx = limb.prevPosX + p * (limb.posX - limb.prevPosX) - cam[0];
			double cy = limb.posY + limb.height * .5 - cam[1];
			double cz = limb.prevPosZ + p * (limb.posZ - limb.prevPosZ) - cam[2];
			boolean stop = limb.getKind() == EntityOrathionLimb.Kind.STOP;
			double r = stop ? 14.5 : limb.getKind() == EntityOrathionLimb.Kind.STORM ? 6 : 8;
			double step = Math.PI * .84 / count, alpha = soft(cx, cy, cz);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++) {
				double start = Math.PI * .92 - step * (i + .06);
				for (int part = 0; part < 4; part++) {
					boolean lit = fill(progress, i) * 4 > part;
					double a = start - step * .22 * part, b = a - step * .22;
					double pulse = lit && i == (int)Math.ceil(progress) - 1
							? 1 - OrathionRules.smooth((age() - flash) / .36) : 0;
					double outer = r + (lit ? 1.18 + .68 * pulse : .58);
					GuardianDraw.colour(t, lit ? GOLD : VIOLET, lit ? .48 + .5 * pulse : .22, alpha * (lit ? 1 : .68));
					point(t, view, cx, cy, cz, a, r);
					point(t, view, cx, cy, cz, a, outer);
					point(t, view, cx, cy, cz, b, outer);
					point(t, view, cx, cy, cz, b, r);
				}
			}
			t.draw();
		}
	}

	/** A band of the disc that something is about to cross. A thin one is the World Slash: white, and brighter to the end. */
	static final class Line extends Warning {
		private final double dx, dz, length, half, full;

		Line(double x, double y, double z, double dx, double dz, double length, double half, double full, double stays) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.dx = dx;
			this.dz = dz;
			this.length = length;
			this.half = half;
			this.full = full;
			life = full + stays;
			tint = half < 5D ? GOLD : GuardianDraw.DANGER;
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view) {
			double k = GuardianShapes.clamp(age() / full), run = length * GuardianShapes.easeOut(k * 4D), cx = x - cam[0], cy = y + .05D - cam[1], cz = z - cam[2];
			boolean cut = half < 5D;
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, .1D, .16D + .16D * k);
			band(t, cx, cy, cz, dx, dz, -run, run, -half, half);
			// it fills from the edges to the middle as the time runs out
			GuardianDraw.colour(t, tint, .2D, .34D);
			band(t, cx, cy, cz, dx, dz, -run, run, -half, -half * (1 - k));
			band(t, cx, cy, cz, dx, dz, -run, run, half * (1 - k), half);
			double edge = cut ? .14D : .35D;
			GuardianDraw.colour(t, tint, .6D, .95D);
			band(t, cx, cy + .01D, cz, dx, dz, -run, run, -half, -half + edge);
			band(t, cx, cy + .01D, cz, dx, dz, -run, run, half - edge, half);
			if (cut) {
				double w = .10D + .30D * k * k;
				GuardianDraw.colour(t, GuardianDraw.WHITE, 1D, .5D + .5D * k);
				band(t, cx, cy + .02D, cz, dx, dz, -run, run, -w, w);
				// Point away from the strike, staying completely inside the damage strip.
				GuardianDraw.colour(t, GuardianDraw.DANGER, .38, .62 + .32 * k);
				double offset = 1.21 + .54 * OrathionRules.smooth(k);
				for (int i = -11; i <= 11; i++) if (Math.abs(i * 8) + .85 < run)
					for (int side = -1; side <= 1; side += 2)
						arrow(t, cx + dx * i * 8, cy + .04, cz + dz * i * 8, -side * dz, side * dx, offset, .78);
				// a curtain of light over the line
				double tall = 2D + 10D * k;
				GuardianDraw.colour(t, tint, .5D, .35D * k);
				t.addVertex(cx - dx * run, cy, cz - dz * run);
				t.addVertex(cx + dx * run, cy, cz + dz * run);
				GuardianDraw.colour(t, tint, .2D, 0);
				t.addVertex(cx + dx * run, cy + tall, cz + dz * run);
				t.addVertex(cx - dx * run, cy + tall, cz - dz * run);
			}
			t.draw();
		}
	}

	/** The shadow of his hand under a player. */
	static final class Hunt extends Warning {
		private final int prey;
		private final double r;

		Hunt(int prey, double x, double y, double z, double r, double life) {
			this.prey = prey;
			this.x = x;
			this.y = y;
			this.z = z;
			this.r = r;
			this.life = life;
			tint = VIOLET;
		}

		@Override
		void tick(World world) {
			Entity e = entity(prey);
			if (e != null) {
				x = e.posX;
				z = e.posZ;
			}
			for (int i = GuardianBits.many(5); i > 0; i--) {
				double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2;
				GuardianBits.mote(x + Math.cos(a) * r, y + .1D, z + Math.sin(a) * r, 0, 2D, 0, .7D, .09D, VIOLET);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam) {
			double k = GuardianShapes.clamp(age() / life), w = r * (1.5D - .5D * k);
			GuardianDraw.ring(t, x - cam[0], y + .04D - cam[1], z - cam[2], 0, w, new float[]{.03F, 0F, .08F}, 0, .80D * GuardianShapes.clamp(k * 4D), .25D);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view) {
			double k = GuardianShapes.clamp(age() / life), w = r * (1.5D - .5D * k), cx = x - cam[0], cy = y + .05D - cam[1], cz = z - cam[2];
			GuardianDraw.ring(t, cx, cy, cz, w * .94D, w, VIOLET, .4D, .9D, .9D);
			GuardianDraw.wall(t, cx, cy, cz, w, w, .6D + 1.4D * k, VIOLET, .1D, .5D, frame());
			t.startDrawingQuads();
			GuardianDraw.colour(t, VIOLET, .3D, .35D + .4D * k);
			// Passage rises out of a split in the floor. Only the Colossus chases with fingers.
			if (r == OrathionRules.PASSAGE_RADIUS) {
				for (int side = -1; side <= 1; side += 2)
					band(t, cx, cy + .02, cz, 1, 0, -.75 * w, .75 * w, side * .14, side * (.32 + .82 * (1 - k)));
				t.draw();
				return;
			}
			// the fingers of it
			for (int i = 0; i < 5; i++) {
				double a = -Math.PI / 2 + (i - 2) * .42D;
				GuardianDraw.line(t, new double[]{cx + Math.cos(a) * w * .25D, cy + .02D, cz + Math.sin(a) * w * .25D}, new double[]{cx + Math.cos(a) * w * .85D, cy + .02D, cz + Math.sin(a) * w * .85D}, .34D, .12D);
			}
			t.draw();
		}
	}

	/** The one place the Arsenal does not reach. */
	static final class Shelter extends Warning {
		private final double r;

		Shelter(double x, double y, double z, double r, double life) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.r = r;
			this.life = life;
			tint = GOLD;
		}

		private double shown() { return GuardianShapes.hold(age() / life, .015D, .06D); }

		// The server sends the shelter lifetime through to twenty ticks after the giant sword.
		static double volley(double remainingTicks) {
			double since = 20 + ArsenalRules.IMPACT_TICK - remainingTicks;
			double delta = Math.abs(since - ArsenalRules.IMPACT_TICK);
			for (int i = 0; i < ArsenalRules.WAVES; i++)
				delta = Math.min(delta, Math.abs(since - ArsenalRules.waveTick(i)));
			return 1 - OrathionRules.smooth(delta / 4);
		}

		@Override
		void tick(World world) {
			for (int i = GuardianBits.many(6); i > 0; i--) {
				double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, w = r * GuardianBits.RANDOM.nextDouble();
				GuardianBits.mote(x + Math.cos(a) * w, y + .1D, z + Math.sin(a) * w, 0, 2.5D, 0, 1.4D, .09D, GOLD);
			}
		}

		@Override
		void seals(Tessellator t, double[] cam) {
			t.startDrawingQuads();
			GuardianDraw.colour(t, GOLD, .3D, shown());
			GuardianDraw.flat(t, x - cam[0], y + .06D - cam[1], z - cam[2], r, age() * .5D);
			GuardianDraw.flat(t, x - cam[0], y + .07D - cam[1], z - cam[2], r * .7D, -age() * .8D);
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view) {
			double s = shown(), cx = x - cam[0], cy = y + .05D - cam[1], cz = z - cam[2];
			GuardianDraw.ring(t, cx, cy, cz, r * .95D, r, GOLD, .6D, s, s);
			GuardianDraw.ring(t, cx, cy, cz, 0, r, GOLD, .2D, .10D * s, .30D * s);
			// Mint chevrons point inward, unlike the evacuation marks on the cut.
			double pulse = volley((life - age()) * 20);
			t.startDrawingQuads();
			GuardianDraw.colour(t, GuardianDraw.JADE, .22 + .46 * pulse, s);
			for (int i = 0; i < 8; i++) {
				double a = i * Math.PI / 4;
				arrow(t, cx, cy + .05, cz, -Math.cos(a), -Math.sin(a), -.68 * r + .8 * pulse, 1.15);
			}
			t.draw();
			// tall enough to be found from the other side
			GuardianDraw.wall(t, cx, cy, cz, r, r, 26D, GOLD, .35D, .55D * s, frame());
			// the dome that keeps them out
			for (int ring = 0; ring < 5; ring++) {
				double a = ring / 5D * Math.PI / 2, b = (ring + 1) / 5D * Math.PI / 2;
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int i = 0; i <= 32; i++) {
					double turn = Math.PI * 2 * i / 32;
					GuardianDraw.colour(t, GOLD, .3D, .16D * s * (1 - ring / 6D));
					t.addVertex(cx + Math.cos(turn) * Math.cos(a) * r, cy + Math.sin(a) * r, cz + Math.sin(turn) * Math.cos(a) * r);
					t.addVertex(cx + Math.cos(turn) * Math.cos(b) * r, cy + Math.sin(b) * r, cz + Math.sin(turn) * Math.cos(b) * r);
				}
				t.draw();
			}
		}
	}

	// ---------------------------------------------------------------- what comes from him

	/** A dead world taken out of its orbit, burning as it falls. */
	static final class Planet extends EarthScenes.Scene {
		private final int kind;
		private final double fall, sx, sy, sz, r = 4.6D;

		Planet(int seed, double x, double y, double z, double ticks, int kind) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.kind = kind;
			fall = ticks / 20D;
			life = fall + .02D;
			double a = GuardianShapes.hash(seed, 1, 1) - .5D;
			sx = x * .4D + 90D * a + .6D * middle();
			sy = y + 105D;
			sz = -95D;
			tint = GOLD;
		}

		private double middle() { return am2.worldgen.orathion.OrathionRealm.centerX(am2.worldgen.orathion.OrathionRealm.slotOf(x)); }

		private double[] at(double age) {
			double k = GuardianShapes.clamp(age / fall), in = k * k;
			return new double[]{GuardianShapes.lerp(sx, x, k), GuardianShapes.lerp(sy, y + r * .5D, in), GuardianShapes.lerp(sz, z, k)};
		}

		@Override
		void tick(World world) {
			double[] p = at(age());
			for (int i = GuardianBits.many(5); i > 0; i--) GuardianBits.dust(p[0] + GuardianBits.jitter(3), p[1] + GuardianBits.jitter(3), p[2] + GuardianBits.jitter(3), GuardianBits.jitter(1), 1, GuardianBits.jitter(1), 1D, 1.5D, new float[]{.35F, .27F, .30F});
			for (int i = GuardianBits.many(3); i > 0; i--) GuardianBits.streak(p[0] + GuardianBits.jitter(3), p[1] + 2, p[2] + GuardianBits.jitter(3), GuardianBits.jitter(5), 9, GuardianBits.jitter(5), .5D, .12D, GuardianDraw.EMBER);
		}

		@Override
		void marks(Tessellator t, double[] cam) {
			double[] p = at(age());
			GL11.glPushMatrix();
			GL11.glTranslated(p[0] - cam[0], p[1] - cam[1], p[2] - cam[2]);
			OrathionBody.drawPlanet(kind, r, .8F, GuardianDraw.now() * 90D);
			GL11.glPopMatrix();
			GL11.glDepthMask(false);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view) {
			double[] p = at(age()), q = at(age() - .45D);
			t.startDrawingQuads();
			for (int i = 0; i < 3; i++) GuardianDraw.beam(t, new double[]{p[0] - cam[0], p[1] - cam[1], p[2] - cam[2]}, new double[]{q[0] - cam[0], q[1] - cam[1], q[2] - cam[2]}, r * (1.05D - .3D * i), .4D, i == 2 ? GOLD : GuardianDraw.EMBER, .15D * i, .45D);
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view) {
			double[] p = at(age());
			GuardianDraw.colour(t, GuardianDraw.EMBER, .2D, .55D);
			GuardianDraw.sprite(t, view, p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], r * 2.6D, age());
		}
	}

	/** The hole in the air that one of his arms comes through, at the elbow. */
	static final class Tear extends Warning {
		private static final double ARM = 33D, WIDE = 12D;
		private final EntityOrathionLimb limb;

		Tear(EntityOrathionLimb limb) {
			this.limb = limb;
			life = 60D;
			tint = VIOLET;
		}

		@Override
		void tick(World world) {
			if (limb.isDead) life = 0;
		}

		/** Four brackets at the footprint, plus a draining crown above the knuckles. */
		private void counterMark(Tessellator t, double[] cam, double[][] view) {
			EntityOrathion boss = OrathionEffects.boss();
			if (boss == null || limb.isDead || !CounterWindow.present(boss.counterState())) return;
			int state = boss.counterState();
			boolean ready = CounterWindow.ready(state) && limb.here();
			double x = limb.posX - cam[0], y = limb.posY - cam[1], z = limb.posZ - cam[2];
			double rest = CounterWindow.fraction(state);
			double radius = ready ? 6.5 : 7.5;
			t.startDrawingQuads();
			GuardianDraw.colour(t, ready ? GOLD : VIOLET, .48, ready ? .94 : .72);
			for (int i = 0; i < 4; i++) {
				double angle = i * Math.PI * .5;
				double dx = Math.cos(angle), dz = Math.sin(angle);
				for (int side = -1; side <= 1; side += 2) {
					double end = side * radius;
					band(t, x, y + .12, z, dx, dz, radius - .32, radius, Math.min(end, end - 2.1 * side), Math.max(end, end - 2.1 * side));
				}
			}
			// A second shape distinguishes contact even without colour.
			if (ready) {
				GuardianDraw.colour(t, GOLD, .65, soft(x, y + 7, z));
				for (int i = 0; i < 16; i++) {
					double part = GuardianShapes.clamp(rest * 16 - i);
					if (part == 0) break;
					double a = Math.PI * (.18 + .04 * i), b = a + .034 * Math.PI * part;
					Counter.point(t, view, x, y + 6, z, a, 5.8);
					Counter.point(t, view, x, y + 6, z, a, 6.6);
					Counter.point(t, view, x, y + 6, z, b, 6.6);
					Counter.point(t, view, x, y + 6, z, b, 5.8);
				}
			}
			t.draw();
		}

		/** Middle of the hole from the camera, and two directions along it. */
		private double[][] place(double[] cam) {
			float partial = OrathionEffects.partial;
			double[] h = limb.hand(partial);
			double lift = Math.toRadians(h[3]), roll = Math.toRadians(h[4]);
			// where the fingers point, after the turns the hand is drawn with
			double fx = -Math.sin(roll) * Math.cos(lift), fy = Math.cos(roll) * Math.cos(lift), fz = Math.sin(lift);
			double[] f = {fx, fy, fz}, a = GuardianShapes.unit(GuardianShapes.cross(f, Math.abs(fy) > .7D ? new double[]{1, 0, 0} : new double[]{0, 1, 0})), b = GuardianShapes.cross(f, a);
			double px = limb.prevPosX + (limb.posX - limb.prevPosX) * partial, py = limb.prevPosY + (limb.posY - limb.prevPosY) * partial, pz = limb.prevPosZ + (limb.posZ - limb.prevPosZ) * partial;
			return new double[][]{{px + h[0] - f[0] * ARM - cam[0], py + h[1] - f[1] * ARM - cam[1], pz + h[2] - f[2] * ARM - cam[2]}, a, b};
		}


		private static double[] rim(double[][] p, double turn, double r) {
			double c = Math.cos(turn) * r, s = Math.sin(turn) * r;
			return new double[]{p[0][0] + p[1][0] * c + p[2][0] * s, p[0][1] + p[1][1] * c + p[2][1] * s, p[0][2] + p[1][2] * c + p[2][2] * s};
		}

		private void ring(Tessellator t, double[][] p, double inner, double outer, float[] tint, double white, double in, double out) {
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i <= 48; i++) {
				double turn = Math.PI * 2 * i / 48, ragged = 1 + .10D * (GuardianShapes.hash(frame(), i % 48, 7) - .5D);
				double[] a = rim(p, turn, inner * ragged), b = rim(p, turn, outer * ragged);
				GuardianDraw.colour(t, tint, white, in);
				t.addVertex(a[0], a[1], a[2]);
				GuardianDraw.colour(t, tint, white, out);
				t.addVertex(b[0], b[1], b[2]);
			}
			t.draw();
		}

		@Override
		void marks(Tessellator t, double[] cam) {
			double k = limb.out(OrathionEffects.partial);
			if (k > .02D) ring(t, place(cam), 0, WIDE * k, new float[]{.05F, .01F, .12F}, 0, .95D, .85D);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view) {
			if (limb.getKind() == EntityOrathionLimb.Kind.REST) counterMark(t, cam, view);
			double k = limb.out(OrathionEffects.partial);
			if (k <= .02D) return;
			double[][] p = place(cam);
			ring(t, p, WIDE * k * .90D, WIDE * k, GOLD, .6D, .2D, 1D);
			ring(t, p, WIDE * k, WIDE * k * 1.5D, VIOLET, .2D, .8D, 0);
			ring(t, p, WIDE * k * .3D, WIDE * k * .95D, VIOLET, 0, 0, .5D);
		}
	}

	/** Two lines of light from his eyes to a place on the disc. */
	static final class Gaze extends EarthScenes.Scene {
		private double px, pz;
		private double seen = GuardianDraw.now();
		private boolean burns;
		private double cracked;

		Gaze(double x, double y, double z) {
			this.x = px = x;
			this.y = y;
			this.z = pz = z;
			life = 30D;
			tint = GOLD;
		}

		void look(double x, double y, double z, boolean burns) {
			px = place(px, this.x);
			pz = place(pz, this.z);
			this.x = x;
			this.y = y;
			this.z = z;
			this.burns = burns;
			seen = GuardianDraw.now();
			life = age() + .35D;
		}

		private double place(double from, double to) { return GuardianShapes.lerp(from, to, GuardianShapes.clamp((GuardianDraw.now() - seen) * 10D)); }

		@Override
		boolean warns() { return true; }

		@Override
		void tick(World world) {
			if (!burns) return;
			OrathionSounds.loop("fight.gaze", .85F, 1F);
			double cx = place(px, x), cz = place(pz, z);
			for (int i = GuardianBits.many(9); i > 0; i--) GuardianBits.streak(cx, y + .2D, cz, GuardianBits.jitter(10), 5 + GuardianBits.jitter(5), GuardianBits.jitter(10), .5D, .08D, i % 2 == 0 ? GOLD : GuardianDraw.EMBER);
			for (int i = GuardianBits.many(2); i > 0; i--) GuardianBits.dust(cx, y + .4D, cz, GuardianBits.jitter(3), 3, GuardianBits.jitter(3), 1D, 1D, new float[]{.5F, .42F, .38F});
			if (age() - cracked > .30D) {
				cracked = age();
				EarthEffects.add(new EarthScenes.Cracks(world, GuardianBits.RANDOM.nextInt(), cx, y, cz, 3.6D, 6, GuardianDraw.EMBER, 2.4D));
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view) {
			EntityOrathion boss = OrathionEffects.boss();
			double cx = place(px, x) - cam[0], cy = y + .06D - cam[1], cz = place(pz, z) - cam[2], r = am2.bosses.orathion.fight.OrathionRules.GAZE_RADIUS;
			GuardianDraw.ring(t, cx, cy, cz, r * .9D, r, burns ? GOLD : GuardianDraw.DANGER, .4D, .9D, .9D);
			GuardianDraw.ring(t, cx, cy, cz, 0, r, burns ? GuardianDraw.EMBER : GuardianDraw.DANGER, .2D, burns ? .9D * soft(cx, cy, cz) : .2D, .3D);
			if (burns) GuardianDraw.wall(t, cx, cy, cz, r * .5D, r * .9D, 4.5D, GOLD, .4D, .7D * soft(cx, cy, cz), frame());
			if (boss == null) return;
			Vec3 face = boss.getFace();
			double flick = (.9D + .1D * Math.sin(GuardianDraw.now() * 50D)) * soft(cx, cy, cz);
			t.startDrawingQuads();
			for (int eye = -1; eye <= 1; eye += 2) {
				double[] a = {face.xCoord + eye * 3.2D - cam[0], face.yCoord + 1D - cam[1], face.zCoord + 1D - cam[2]}, b = {cx + eye * .5D, cy, cz};
				if (!burns) {
					GuardianDraw.colour(t, GuardianDraw.DANGER, .3D, .55D);
					GuardianDraw.line(t, a, b, .10D, .10D);
					continue;
				}
				glow(t, a, b, 1.6D, 2.4D, GOLD, 0, .34D * flick);
				glow(t, a, b, .7D, 1.0D, GOLD, .35D, .7D * flick);
				glow(t, a, b, .25D, .4D, GOLD, 1D, flick);
			}
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view) {
			if (!burns) return;
			GuardianDraw.colour(t, GOLD, .5D, .9D * soft(place(px, x) - cam[0], y - cam[1], place(pz, z) - cam[2]));
			GuardianDraw.sprite(t, view, place(px, x) - cam[0], y + .8D - cam[1], place(pz, z) - cam[2], 5.5D, age() * 3D);
		}
	}

	/** What holds a Guardian up: a golden thread from his fingers, seen as it comes and now and then after. */
	static final class Thread extends EarthScenes.Scene {
		private final int held;

		Thread(int held, double x, double y, double z) {
			this.held = held;
			this.x = x;
			this.y = y;
			this.z = z;
			life = 200D;
			tint = GOLD;
		}

		@Override
		void tick(World world) {
			Entity e = entity(held);
			if (e == null || e.isDead) {
				if (age() > 1D) life = 0;
				return;
			}
			x = e.posX;
			y = e.posY + e.height * .6D;
			z = e.posZ;
			if (age() < 1.6D) for (int i = GuardianBits.many(6); i > 0; i--) GuardianBits.inward(x, y + 1D, z, 8D, .4D, .10D, GOLD);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view) {
			EntityOrathion boss = OrathionEffects.boss();
			if (boss == null) return;
			double k = GuardianShapes.easeOut(age() / .8D), pulse = age() < 3D ? 1D : .30D + .30D * Math.max(0, Math.sin(age() * 1.7D + held));
			Vec3 palm = boss.getPalm(held % 4);
			double[] a = {palm.xCoord - cam[0], palm.yCoord - cam[1], palm.zCoord - cam[2]}, b = {x - cam[0], y - cam[1], z - cam[2]};
			double[] last = a;
			t.startDrawingQuads();
			int n = 22;
			for (int i = 1; i <= n && i <= n * k; i++) {
				double u = i / (double)n, sag = 9D * Math.sin(Math.PI * u) * Math.sin(GuardianDraw.now() * 1.3D + held);
				double[] p = {GuardianShapes.lerp(a[0], b[0], u) + sag * .4D, GuardianShapes.lerp(a[1], b[1], u) - 6D * Math.sin(Math.PI * u), GuardianShapes.lerp(a[2], b[2], u)};
				GuardianDraw.colour(t, GOLD, .15D, .35D * pulse);
				GuardianDraw.line(t, last, p, .34D, .34D);
				GuardianDraw.colour(t, GOLD, .7D, pulse);
				GuardianDraw.line(t, last, p, .09D, .09D);
				last = p;
			}
			t.draw();
		}
	}

	/** The rune that writes a Law. */
	static final class Rune extends EarthScenes.Scene {
		private final EntityOrathionLimb limb;

		Rune(EntityOrathionLimb limb) {
			this.limb = limb;
			x = limb.posX;
			y = limb.posY + 2.5D;
			z = limb.posZ;
			life = 60D;
			tint = VIOLET;
		}

		@Override
		boolean warns() { return true; }

		@Override
		void tick(World world) {
			if (limb.isDead) life = 0;
			for (int i = GuardianBits.many(3); i > 0; i--) GuardianBits.inward(x, y, z, 6D, .7D, .07D, i % 2 == 0 ? GOLD : VIOLET);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view) {
			double in = GuardianShapes.overshoot(age() / .8D), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2], turn = age();
			GuardianDraw.wall(t, cx, cy - 3.9D, cz, 1.4D, .3D, 34D, VIOLET, .4D, .7D, frame());
			t.startDrawingQuads();
			// a sign of straight strokes, in two rings that turn against each other
			for (int ring = 0; ring < 2; ring++) {
				double r = (ring == 0 ? 2.4D : 1.5D) * in, s = ring == 0 ? turn * .8D : -turn * 1.3D;
				int n = ring == 0 ? 8 : 3;
				for (int i = 0; i < n; i++) {
					double a = s + Math.PI * 2 * i / n, b = s + Math.PI * 2 * (i + (ring == 0 ? 3 : 1)) / n;
					double[] p = point(view, cx, cy, cz, a, r), q = point(view, cx, cy, cz, b, r);
					GuardianDraw.colour(t, ring == 0 ? GOLD : VIOLET, .2D, .35D);
					GuardianDraw.line(t, p, q, .24D, .24D);
					GuardianDraw.colour(t, ring == 0 ? GOLD : VIOLET, .8D, 1D);
					GuardianDraw.line(t, p, q, .07D, .07D);
				}
			}
			t.draw();
		}

		private static double[] point(double[][] v, double x, double y, double z, double a, double r) {
			double c = Math.cos(a) * r, s = Math.sin(a) * r;
			return new double[]{x + v[0][0] * c + v[1][0] * s, y + v[0][1] * c + v[1][1] * s, z + v[0][2] * c + v[1][2] * s};
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view) {
			GuardianDraw.colour(t, VIOLET, .4D, .8D);
			GuardianDraw.sprite(t, view, x - cam[0], y - cam[1], z - cam[2], 3.6D + .4D * Math.sin(age() * 5D), -age());
		}
	}

	/** The Full Stop: a ball of nothing that grows over the disc. */
	static final class Stop extends Warning {
		private final double grows;
		private double ended = -1D;
		private boolean closed;
		private static final int PIECES = 64;
		private GuardianRock.Look[] looks;

		Stop(double x, double y, double z, double grows) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.grows = grows;
			life = grows + 2D;
			tint = NIGHT;
		}

		void end(boolean closed) {
			if (ended >= 0) return;
			ended = age();
			this.closed = closed;
			life = ended + 1.1D;
			if (closed) EarthEffects.add(new ArcaneScenes.Shards(x, y, z, 6D, 170, 17D, .7D, 1.7D, GOLD));
		}

		private double size() {
			double k = GuardianShapes.clamp(age() / grows), r = (3.2D * GuardianShapes.overshoot(age() / .8D) + 8.8D * k) * (1 + .02D * Math.sin(age() * 7D));
			if (ended < 0) return r;
			double e = (age() - ended) / 1.1D;
			return closed ? r * (1 - GuardianShapes.easeIn(e * 2.5D)) : r + 60D * GuardianShapes.easeOut(e);
		}

		@Override
		void tick(World world) {
			if (ended >= 0) return;
			double r = size();
			OrathionSounds.loop("fight.stop", (float)(.30D + .55D * GuardianShapes.clamp(age() / grows)), (float)(.8D + .45D * GuardianShapes.clamp(age() / grows)));
			if (looks == null) {
				looks = new GuardianRock.Look[PIECES];
				for (int i = 0; i < PIECES; i++) looks[i] = GuardianRock.ground(world, x + 40D * (GuardianShapes.hash(i, 1, 1) - .5D), y - 12D, z + 40D * (GuardianShapes.hash(i, 1, 2) - .5D));
			}
			for (int i = GuardianBits.many(14); i > 0; i--) GuardianBits.inward(x, y, z, r + 20D, .7D, .16D, i % 3 == 0 ? GOLD : VIOLET);
		}

		/** Pieces of the disc leave it, circle and go in. Only a picture: the floor stays whole. */
		@Override
		void stones(Tessellator t, double[] cam) {
			if (looks == null || ended >= 0) return;
			double r = size(), strength = GuardianShapes.clamp(age() / grows * 1.6D);
			int shown = GuardianBits.many((int)(PIECES * (.25D + .75D * strength)));
			for (int i = 0; i < shown; i++) {
				double turn = age() / (2.6D + 1.4D * GuardianShapes.hash(i, 3, 3)) + GuardianShapes.hash(i, 3, 4), k = turn - Math.floor(turn);
				double a = Math.PI * 2 * GuardianShapes.hash(i, 3, 5) + 5.2D * k * k, far = GuardianShapes.lerp(24D + 16D * GuardianShapes.hash(i, 3, 6), r * .8D, k * k), h = GuardianShapes.lerp(-12D, 0, GuardianShapes.smooth(k * 1.25D));
				double s = (.45D + .75D * GuardianShapes.hash(i, 3, 7)) * Math.min(1D, k * 9D) * (1 - .55D * k);
				double[] m = GuardianShapes.at(x + Math.cos(a) * far - cam[0], y + h - cam[1], z + Math.sin(a) * far - cam[2]);
				m = GuardianShapes.turned(GuardianShapes.turned(m, 1, age() * 110D + i * 40D), 0, age() * 80D * (i % 2 == 0 ? 1 : -1));
				GuardianRock.cube(t, m, s, s, s, looks[i], false);
			}
		}

		/** What is falling into it: a flat whirl of light, brighter on the side that comes at the viewer. */
		private void whirl(Tessellator t, double cx, double cy, double cz, double r) {
			double tilt = .30D, turn = age() * 2.4D;
			for (int band = 0; band < 5; band++) {
				double in = r * (1.18D + .30D * band), out = in + r * .34D;
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int i = 0; i <= 72; i++) {
					double a = Math.PI * 2 * i / 72, c = Math.cos(a), s = Math.sin(a);
					double arm = .5D + .5D * Math.sin(3 * a - turn * (2.2D - .25D * band) + band * 1.1D), side = .55D + .45D * Math.cos(a - .6D), bright = Math.min(1D, (.40D + 1.0D * arm * arm) * side * (1 - band * .13D));
					GuardianDraw.colour(t, band < 3 ? GOLD : VIOLET, band == 0 ? .8D : .25D, bright);
					t.addVertex(cx + c * in, cy + c * in * tilt, cz + s * in);
					GuardianDraw.colour(t, band < 2 ? GOLD : VIOLET, .1D, band == 4 ? 0 : bright * .55D);
					t.addVertex(cx + c * out, cy + c * out * tilt, cz + s * out);
				}
				t.draw();
			}
		}

		@Override
		void marks(Tessellator t, double[] cam) {
			double r = size(), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2], fade = ended >= 0 && !closed ? 1 - GuardianShapes.clamp((age() - ended - .5D) / .6D) : 1;
			if (r < .05D) return;
			int n = 28;
			for (int i = 0; i < n / 2; i++) {
				double a = Math.PI * i / (n / 2) - Math.PI / 2, b = Math.PI * (i + 1) / (n / 2) - Math.PI / 2;
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				t.setColorRGBA_F(0F, 0F, .01F, (float)fade);
				for (int j = 0; j <= n; j++) {
					double u = Math.PI * 2 * j / n;
					t.addVertex(cx + Math.cos(u) * Math.cos(a) * r, cy + Math.sin(a) * r, cz + Math.sin(u) * Math.cos(a) * r);
					t.addVertex(cx + Math.cos(u) * Math.cos(b) * r, cy + Math.sin(b) * r, cz + Math.sin(u) * Math.cos(b) * r);
				}
				t.draw();
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view) {
			double r = size(), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			if (r < .05D || r > 40D) return;
			// the rim of light that every black thing has, and a ring of ink around it
			for (int side = 0; side < 2; side++) {
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int i = 0; i <= 64; i++) {
					double a = Math.PI * 2 * i / 64, c = Math.cos(a), s = Math.sin(a), wide = r * (side == 0 ? 1.10D : 1.7D) * (1 + .05D * GuardianShapes.hash(frame(), i % 64, side));
					GuardianDraw.colour(t, side == 0 ? GOLD : VIOLET, side == 0 ? .6D : 0, side == 0 ? 1D : .55D);
					t.addVertex(cx + (view[0][0] * c + view[1][0] * s) * r, cy + (view[0][1] * c + view[1][1] * s) * r, cz + (view[0][2] * c + view[1][2] * s) * r);
					GuardianDraw.colour(t, side == 0 ? GOLD : VIOLET, 0, 0);
					t.addVertex(cx + (view[0][0] * c + view[1][0] * s) * wide, cy + (view[0][1] * c + view[1][1] * s) * wide, cz + (view[0][2] * c + view[1][2] * s) * wide);
				}
				t.draw();
			}
			whirl(t, cx, cy, cz, r);
		}

		@Override
		double dark() { return ended >= 0 ? 0 : .75D * GuardianShapes.clamp(age() / grows * 1.4D); }
	}
}

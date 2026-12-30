package am2.client.guardian;

import am2.bosses.orathion.EntityOrathion;
import am2.bosses.orathion.client.OrathionSounds;
import am2.bosses.orathion.fight.EntityOrathionLimb;
import am2.worldgen.orathion.OrathionRealm;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

/** The weight of Orathion's blows: what the air, the dust and the disc do when something as large as his hand meets them. */
final class OrathionBlows {
	private static final float[] GOLD = OrathionEffects.GOLD, VIOLET = OrathionEffects.VIOLET;
	private static final float[] HAZE = {.62F, .56F, .66F};

	private OrathionBlows() {}

	private static long frame() { return (long)Math.floor(GuardianDraw.now() * 12D); }

	private static double[] direction(double a, double lift) {
		return new double[]{Math.cos(a) * Math.cos(lift), Math.sin(lift), Math.sin(a) * Math.cos(lift)};
	}

	/** A dome of pushed air, a ring of dust that rolls away and light on the floor. */
	static final class Weight extends EarthScenes.Scene {
		private final double reach;
		private final float[] hot;
		private boolean thrown;

		Weight(double x, double y, double z, double reach, float[] hot) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.reach = reach;
			this.hot = hot;
			tint = hot;
			life = .85D;
		}

		@Override
		void tick(World world) {
			if (thrown) return;
			thrown = true;
			// low and outwards: the players stand in the middle of it and must see the floor
			for (int i = 0, n = GuardianBits.many((int)(14 + 3 * reach)); i < n; i++) {
				double a = Math.PI * 2 * i / n, v = reach * (1.7D + .9D * GuardianBits.RANDOM.nextDouble());
				GuardianBits.dust(x + Math.cos(a) * reach * .45D, y + .5D, z + Math.sin(a) * reach * .45D, Math.cos(a) * v, .6D + GuardianBits.jitter(.8D), Math.sin(a) * v, 1.1D, .10D * reach, HAZE);
			}
			GuardianRock.Look look = GuardianRock.ground(world, x, y, z);
			for (int i = GuardianBits.many((int)(2.2D * reach)); i > 0; i--) {
				double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, v = 5D + 8D * GuardianBits.RANDOM.nextDouble();
				GuardianBits.chip(world, look, x + Math.cos(a) * reach * .75D, y + .6D, z + Math.sin(a) * reach * .75D, Math.cos(a) * v, 11D + 10D * GuardianBits.RANDOM.nextDouble(), Math.sin(a) * v, 2.2D, .10D + .027D * reach);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view) {
			double k = GuardianShapes.clamp(age() / life), out = GuardianShapes.easeOut(k * 1.25D), left = (1 - k) * (1 - k);
			double cx = x - cam[0], cy = y + .08D - cam[1], cz = z - cam[2], r = reach * (.5D + 1.35D * out);
			GuardianDraw.ring(t, cx, cy, cz, 0, r * 1.15D, hot, .35D, .75D * left, 0);
			GuardianDraw.ring(t, cx, cy + .02D, cz, r * .92D, r, GuardianDraw.WHITE, 1D, 0, .9D * left);
			// the dome is seen at its rim, like a bubble
			int n = 40, rows = 7;
			for (int row = 0; row < rows; row++) {
				double a = Math.PI / 2 * row / rows, b = Math.PI / 2 * (row + 1) / rows;
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int i = 0; i <= n; i++) {
					double turn = Math.PI * 2 * i / n;
					for (int part = 0; part < 2; part++) {
						double[] d = direction(turn, part == 0 ? a : b);
						double px = cx + d[0] * r, py = cy + d[1] * r * .8D, pz = cz + d[2] * r, far = Math.sqrt(px * px + py * py + pz * pz);
						double facing = Math.abs(px * d[0] + py * d[1] + pz * d[2]) / Math.max(.01D, far), rim = 1 - facing;
						GuardianDraw.colour(t, hot, .45D, .85D * left * rim * rim);
						t.addVertex(px, py, pz);
					}
				}
				t.draw();
			}
		}
	}

	/** What falls drags the air behind it, for as long as it comes down. */
	static final class Fall extends OrathionScenes.Warning {
		private final EntityOrathionLimb limb;
		private double last = Double.NaN, speed;

		Fall(EntityOrathionLimb limb) {
			this.limb = limb;
			life = 12D;
			tint = GOLD;
		}

		@Override
		void tick(World world) {
			if (limb.isDead) {
				life = 0;
				return;
			}
			x = limb.posX;
			y = limb.posY;
			z = limb.posZ;
			double now = limb.hand(0F)[1];
			speed = Double.isNaN(last) ? 0 : Math.max(0, last - now);
			last = now;
			if (speed < 1.2D) return;
			for (int i = GuardianBits.many(16); i > 0; i--) {
				double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, r = 5D + 3D * GuardianBits.RANDOM.nextDouble();
				GuardianBits.streak(x + Math.cos(a) * r, y + now + GuardianBits.jitter(6), z + Math.sin(a) * r, Math.cos(a) * 3D, 16D, Math.sin(a) * 3D, .4D, .14D, i % 3 == 0 ? VIOLET : GOLD);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view) {
			double k = GuardianShapes.clamp(speed / 5D);
			if (k <= .05D || limb.isDead) return;
			double h = limb.hand(OrathionEffects.partial)[1], cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			// lines of speed round the arm, and the cap of pressed air under the knuckles
			t.startDrawingQuads();
			for (int i = 0; i < 14; i++) {
				double a = Math.PI * 2 * i / 14 + .5D * GuardianShapes.hash(frame(), i, 1), r = 8D + 3D * GuardianShapes.hash(frame(), i, 2), from = h + 4D * GuardianShapes.hash(frame(), i, 3);
				GuardianDraw.colour(t, i % 2 == 0 ? GOLD : VIOLET, .5D, .7D * k);
				GuardianDraw.line(t, new double[]{cx + Math.cos(a) * r, cy + from, cz + Math.sin(a) * r}, new double[]{cx + Math.cos(a) * r, cy + from + 26D * k, cz + Math.sin(a) * r}, .18D, 0);
			}
			t.draw();
			double low = h - 8D;
			if (low > 0) for (int i = 0; i < 3; i++) GuardianDraw.ring(t, cx, cy + low + i * 2.2D, cz, 5D + i * 1.8D, 7D + i * 2.2D, GOLD, .5D, 0, (.55D - .15D * i) * k);
		}
	}

	/** The open palm ploughs the disc: sparks where the fingers scrape, dust in its wake and a hot furrow left behind. */
	static final class Furrow extends OrathionScenes.Warning {
		private static final double HALF = 9.5D;
		private final EntityOrathionLimb limb;
		private final double[] marks = new double[64];
		private final double[] born = new double[64];
		private int count, dir;
		private double before = Double.NaN;

		Furrow(EntityOrathionLimb limb) {
			this.limb = limb;
			x = limb.posX;
			y = limb.posY;
			z = limb.posZ;
			life = 12D;
			tint = GuardianDraw.EMBER;
		}

		@Override
		void tick(World world) {
			if (limb.isDead) {
				life = Math.min(life, age() + 1.4D);
				return;
			}
			double now = limb.posX, step = Double.isNaN(before) ? 0 : now - before;
			before = now;
			if (Math.abs(step) < .5D) return;
			dir = step > 0 ? 1 : -1;
			x = now;
			double middle = OrathionRealm.centerX(OrathionRealm.slotOf(now)), most = OrathionRealm.ARENA_RADIUS;
			if ((now - middle) * (now - middle) + z * z > most * most) return;
			if (count < marks.length) {
				marks[count] = now;
				born[count++] = age();
			}
			for (int i = GuardianBits.many(20); i > 0; i--) {
				double off = GuardianBits.jitter(HALF);
				GuardianBits.streak(now + dir * 2D, y + .3D, z + off, dir * (6D + 14D * GuardianBits.RANDOM.nextDouble()), 3D + 9D * GuardianBits.RANDOM.nextDouble(), off * .7D + GuardianBits.jitter(3), .55D, .09D, i % 3 == 0 ? GuardianDraw.WHITE : i % 3 == 1 ? GOLD : GuardianDraw.EMBER);
			}
			for (int i = GuardianBits.many(9); i > 0; i--)
				GuardianBits.dust(now - dir * 3D, y + .8D, z + GuardianBits.jitter(HALF), -dir * 2D, 2.4D, GuardianBits.jitter(3), 1.4D, 1.9D, HAZE);
			GuardianRock.Look look = GuardianRock.ground(world, now, y, z);
			for (int i = GuardianBits.many(5); i > 0; i--)
				GuardianBits.chip(world, look, now + dir * 3D, y + .4D, z + GuardianBits.jitter(HALF), dir * (9D + 6D * GuardianBits.RANDOM.nextDouble()), 7D + GuardianBits.jitter(3), GuardianBits.jitter(5), 1.6D, .30D);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view) {
			if (count == 0) return;
			double cy = y + .05D - cam[1], cz = z - cam[2];
			t.startDrawingQuads();
			// five lines, one for each finger
			for (int i = 1; i < count; i++) {
				double left = 1 - GuardianShapes.clamp((age() - born[i]) / 1.6D);
				if (left <= 0) continue;
				for (int f = -2; f <= 2; f++) {
					double c = cz + f * 3.6D, w = .16D + .34D * left;
					GuardianDraw.colour(t, GuardianDraw.EMBER, .65D * left, left);
					t.addVertex(marks[i - 1] - cam[0], cy, c - w);
					t.addVertex(marks[i] - cam[0], cy, c - w);
					t.addVertex(marks[i] - cam[0], cy, c + w);
					t.addVertex(marks[i - 1] - cam[0], cy, c + w);
				}
			}
			t.draw();
			if (limb.isDead || Math.abs(marks[count - 1] - limb.posX) > 4D) return;
			// the air it pushes in front of it
			double px = limb.prevPosX + (limb.posX - limb.prevPosX) * OrathionEffects.partial - cam[0];
			for (int bow = 0; bow < 3; bow++) {
				double far = 4D + bow * 2.6D, tall = 11D - bow * 2.5D;
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int i = 0; i <= 18; i++) {
					double u = i / 9D - 1D, side = u * (HALF + 3D), back = dir * (far - 5.5D * u * u), fade = .42D * (1 - u * u) * (1 - .25D * bow);
					GuardianDraw.colour(t, GOLD, .5D, fade);
					t.addVertex(px + back, cy, cz + side);
					GuardianDraw.colour(t, GOLD, .2D, 0);
					t.addVertex(px + back - dir * 3D, cy + tall * (1 - .5D * u * u), cz + side);
				}
				t.draw();
			}
		}
	}

	/** The disc opens on nothing, his hand comes out of it, and it closes. */
	static final class Chasm extends OrathionScenes.Warning {
		private static final double RADIUS = 8.2D;
		private final EntityOrathionLimb limb;
		private final long seed;

		Chasm(EntityOrathionLimb limb) {
			this.limb = limb;
			x = limb.posX;
			y = limb.posY;
			z = limb.posZ;
			seed = limb.getEntityId();
			life = 4.6D;
			tint = VIOLET;
		}

		private double open() { return GuardianShapes.overshoot(age() / .75D) * (1 - GuardianShapes.smooth((age() - 3.4D) / .9D)); }

		private double edge(int i, int n) { return RADIUS * (.80D + .36D * GuardianShapes.hash(seed, i % n, 5)); }

		@Override
		void tick(World world) {
			double k = open();
			if (k < .1D) return;
			GuardianRock.Look look = GuardianRock.ground(world, x + RADIUS + 2D, y, z);
			boolean before = age() < .8D;
			for (int i = GuardianBits.many(before ? 7 : 3); i > 0; i--) {
				double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, r = RADIUS * k * GuardianBits.RANDOM.nextDouble();
				GuardianBits.streak(x + Math.cos(a) * r, y + .2D, z + Math.sin(a) * r, 0, 9D + 9D * GuardianBits.RANDOM.nextDouble(), 0, .7D, .12D, i % 3 == 0 ? GOLD : VIOLET);
				if (before) GuardianBits.chip(world, look, x + Math.cos(a) * RADIUS * k, y + .4D, z + Math.sin(a) * RADIUS * k, Math.cos(a) * 3D, 6D + GuardianBits.jitter(3), Math.sin(a) * 3D, 1.4D, .30D);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam) {
			double k = open();
			if (k <= .01D) return;
			double cx = x - cam[0], cy = y + .045D - cam[1], cz = z - cam[2];
			int n = 26;
			t.startDrawing(GL11.GL_TRIANGLES);
			for (int i = 0; i < n; i++) {
				double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n, p = edge(i, n) * k, q = edge(i + 1, n) * k;
				t.setColorRGBA_F(.01F, 0F, .03F, 1F);
				t.addVertex(cx, cy, cz);
				t.setColorRGBA_F(.05F, .01F, .12F, 1F);
				t.addVertex(cx + Math.cos(b) * q, cy, cz + Math.sin(b) * q);
				t.addVertex(cx + Math.cos(a) * p, cy, cz + Math.sin(a) * p);
			}
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view) {
			double k = open();
			if (k <= .01D) return;
			double cx = x - cam[0], cy = y + .06D - cam[1], cz = z - cam[2];
			int n = 26;
			for (int side = 0; side < 3; side++) {
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int i = 0; i <= n; i++) {
					double a = Math.PI * 2 * i / n, r = edge(i, n) * k, c = Math.cos(a), s = Math.sin(a), flick = .8D + .2D * GuardianShapes.hash(frame(), i % n, side);
					GuardianDraw.colour(t, side == 1 ? GOLD : VIOLET, side == 1 ? .7D : .3D, flick * k);
					t.addVertex(cx + c * r, cy, cz + s * r);
					GuardianDraw.colour(t, VIOLET, 0, 0);
					// in, out, and a curtain of light upwards
					double to = side == 0 ? r * .72D : side == 1 ? r * 1.10D : r * .92D;
					t.addVertex(cx + c * to, cy + (side == 2 ? 9D * k * flick : 0), cz + s * to);
				}
				t.draw();
			}
			// cracks of light that run from it
			t.startDrawingQuads();
			for (int i = 0; i < 11; i++) {
				double a = Math.PI * 2 * i / 11 + .3D * GuardianShapes.hash(seed, i, 1), from = edge(i * 2, n) * k * .95D, far = 7D + 7D * GuardianShapes.hash(seed, i, 2), px = cx + Math.cos(a) * from, pz = cz + Math.sin(a) * from;
				for (int j = 0; j < 3; j++) {
					double turn = a + 1.1D * (GuardianShapes.hash(seed, i, 7 + j) - .5D), qx = px + Math.cos(turn) * far / 3 * k, qz = pz + Math.sin(turn) * far / 3 * k, w = .30D * (1 - j / 3D);
					GuardianDraw.colour(t, VIOLET, .5D, .85D * k);
					GuardianDraw.line(t, new double[]{px, cy, pz}, new double[]{qx, cy, qz}, w, w * .55D);
					px = qx;
					pz = qz;
				}
			}
			t.draw();
		}
	}

	/** A Law is stamped on the air in front of him, and stays there, dim, for as long as it is kept. */
	static final class Writ extends OrathionScenes.Warning {
		private static final double SIZE = 40D;
		/** Straight strokes in a 20 x 20 square: a mouth sewn shut, a weight that falls, a thing and its reflection. */
		private static final int[][] SIGNS = {
			{-9,0,9,0, -9,0,-5,4, -5,4,5,4, 5,4,9,0, 9,0,5,-4, 5,-4,-5,-4, -5,-4,-9,0, -5,6,-5,-6, 0,7,0,-7, 5,6,5,-6},
			{-8,8,8,8, -5,5,5,5, 0,5,0,-9, 0,-9,-5,-3, 0,-9,5,-3, -8,-10,8,-10, -8,2,-8,-2, 8,2,8,-2},
			{0,10,0,-10, -2,0,-9,7, -9,7,-9,-7, -9,-7,-2,0, 2,0,9,7, 9,7,9,-7, 9,-7,2,0}
		};
		private final int law;
		private double ended = -1D;

		Writ(int law, float[] tint, double x, double y, double z) {
			this.law = law;
			this.tint = tint;
			this.x = x;
			this.y = y;
			this.z = z;
			life = 120D;
		}

		@Override
		boolean warns() { return true; }

		@Override
		void tick(World world) {
			EntityOrathion boss = OrathionEffects.boss();
			if (ended < 0 && age() > 1D && (boss == null || boss.getLaw() != law)) {
				ended = age();
				life = ended + .9D;
				if (boss != null) OrathionSounds.scene("fight.law_break", .5F, 1F);
			}
			if (ended >= 0) return;
			double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, r = OrathionRealm.ARENA_RADIUS * Math.sqrt(GuardianBits.RANDOM.nextDouble());
			for (int i = GuardianBits.many(6); i > 0; i--, a += 2.4D, r = (r + 13D) % OrathionRealm.ARENA_RADIUS) {
				double px = x + Math.cos(a) * r, pz = z + Math.sin(a) * r;
				// what it does to the air: it goes still, it falls, it breaks into glass
				if (law == 1) GuardianBits.mote(px, y + 1D + 6D * GuardianBits.RANDOM.nextDouble(), pz, 0, .1D, 0, 1.6D, .10D, tint);
				else if (law == 2) GuardianBits.streak(px, y + 14D, pz, 0, -26D, 0, .55D, .08D, tint);
				else GuardianBits.mote(px, y + 2D + 9D * GuardianBits.RANDOM.nextDouble(), pz, GuardianBits.jitter(1), .6D, GuardianBits.jitter(1), 1.3D, .13D, GuardianDraw.WHITE);
			}
		}

		private static void stroke(Tessellator t, double[] o, double[][] v, double ax, double ay, double bx, double by, double half) {
			double scale = half / Math.max(.001D, Math.hypot(bx - ax, by - ay)), nx = (by - ay) * scale, ny = (ax - bx) * scale;
			vertex(t, o, v, ax + nx, ay + ny);
			vertex(t, o, v, bx + nx, by + ny);
			vertex(t, o, v, bx - nx, by - ny);
			vertex(t, o, v, ax - nx, ay - ny);
		}

		private static void vertex(Tessellator t, double[] o, double[][] v, double a, double b) {
			t.addVertex(o[0] + v[0][0] * a + v[1][0] * b, o[1] + v[0][1] * a + v[1][1] * b, o[2] + v[0][2] * a + v[1][2] * b);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view) {
			EntityOrathion boss = OrathionEffects.boss();
			if (boss == null) return;
			double age = age(), land = GuardianShapes.clamp(age / .35D), big = 1 + 1.6D * (1 - GuardianShapes.easeIn(land));
			double flash = age < .35D ? 0 : 1 - GuardianShapes.clamp((age - .35D) / .8D);
			double rest = 1 - .72D * GuardianShapes.smooth((age - 2.4D) / 1.2D), alpha = land * rest;
			if (ended >= 0) {
				double e = GuardianShapes.clamp((age - ended) / .9D);
				alpha *= 1 - e;
				big = 1 + .5D * e;
			}
			if (alpha <= .01D) return;
			double[] o = {boss.posX - cam[0], boss.posY + 72D - cam[1], boss.posZ + 14D - cam[2]};
			double s = SIZE * big;
			t.startDrawingQuads();
			for (int layer = 0; layer < 2; layer++) {
				double white = layer == 0 ? 0 : .20D + .7D * flash, a = alpha * (layer == 0 ? .28D : .95D), wide = layer == 0 ? 2.6D : .75D + .6D * flash;
				GuardianDraw.colour(t, tint, white, a);
				int n = 48;
				for (int i = 0; i < n; i++) for (int ring = 0; ring < 2; ring++) {
					if (ring == 1 && i % 4 == 3) continue;
					double r = s * (ring == 0 ? 1D : .86D), p = age * (ring == 0 ? .12D : -.18D) + Math.PI * 2 * i / n, q = p + Math.PI * 2 / n;
					stroke(t, o, view, Math.cos(p) * r, Math.sin(p) * r, Math.cos(q) * r, Math.sin(q) * r, wide * (ring == 0 ? 1D : .6D));
				}
				int[] sign = SIGNS[law - 1];
				double u = s * .066D;
				for (int i = 0; i < sign.length; i += 4) stroke(t, o, view, sign[i] * u, sign[i + 1] * u, sign[i + 2] * u, sign[i + 3] * u, wide * 1.35D);
			}
			t.draw();
			// the stamp itself: light thrown over the whole disc
			if (flash > 0) GuardianDraw.ring(t, x - cam[0], y + .07D - cam[1], z - cam[2], 0, OrathionRealm.ARENA_RADIUS * GuardianShapes.easeOut((age - .35D) / .5D), tint, .3D, 0, .55D * flash);
		}
	}
}

package am2.spell.flight;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * The earth wing, made of blocks (port of Prototipos/AsasArcanas/blocos.py and the skeleton of asas.py):
 * the pose of its 52 blocks, how they leave the ground and assemble, how they fall apart, the loose chips
 * and the magic that joins the stones. Everything is in model pixels (16 = 1 block): feet at y 0, front
 * -Z. Plain arithmetic, no Minecraft: {@link EarthWingRenderer} draws it.
 */
public final class EarthWing {
	/** Seconds of one beat: stone is slower than the energy wings. */
	public static final double PERIOD = 2.7D;
	public static final int ARC_BLOCKS = 7;
	/** Layer of the blocks along the arc; the feathers are layers 0 (long, at the tip) to 2. */
	public static final int ARC = -1;
	/** Used as floor when the wing is in the air: nothing to land on. */
	public static final double NO_FLOOR = -1.0e9D;

	private static final double[] ROOT = {1.2, 20.6, 2.7};
	private static final double[][] OPEN = {ROOT, {8.0, 30.0, 5.0}, {18.0, 35.5, 7.4}, {29.0, 29.0, 10.0}};
	private static final double[][] GLIDE = {ROOT, {7.0, 26.0, 6.5}, {17.0, 26.0, 11.0}, {28.0, 24.5, 15.0}};
	private static final double[][] CLOSED = {ROOT, {5.5, 32.0, 3.9}, {13.5, 29.0, 4.6}, {10.5, 13.0, 5.0}};
	private static final double SCALE = 0.84D;
	private static final double[] THICKNESS = {1.5, 1.7, 1.9};

	/** n; u from, to; length start, middle, end; open, glide, closed angles (from, to); width from, to; depth; sweep back. */
	private static final double[][] LAYERS = {
			{8, 0.46, 1.00, 13.5, 21.5, 17.0, -76, -4, -62, -20, -100, -84, 4.0, 2.7, -0.3, 0.62},
			{6, 0.07, 0.52, 8.0, 12.0, 13.0, -100, -80, -96, -70, -88, -76, 4.9, 4.6, 0.9, 0.35},
			{5, 0.04, 0.93, 4.6, 7.0, 5.2, -96, -16, -92, -36, -94, -90, 4.6, 3.4, 2.3, 0.30},
	};

	/** The orange of the earth magic of Ars Magica. */
	public static final float[] ORANGE = {1.0F, 140 / 255F, 26 / 255F};
	private static final float[] RUNE = {1.0F, 196 / 255F, 100 / 255F};
	private static final float[] GLOW = {1.0F, 130 / 255F, 30 / 255F};

	/** One block of the wing, or a loose chip. */
	public static final class Block {
		public double[] c;
		/** Rows are the block's axes. */
		public double[][] e;
		/** Half sizes along each axis. */
		public double[] m;
		public int layer, i, side, k;
		/** 0..1: how late it leaves the ground and how soon it falls. */
		public double order;
		public boolean loose;

		Block copy(double[] centre, double[][] axes, double[] half){
			Block b = new Block();
			b.c = centre;
			b.e = axes;
			b.m = half;
			b.layer = layer;
			b.i = i;
			b.side = side;
			b.k = k;
			b.order = order;
			b.loose = loose;
			return b;
		}
	}

	private EarthWing() {}

	private static double chance(int i, int k){ return ArcaneWingMagic.chance(i, k); }
	private static double lerp(double a, double b, double f){ return a + (b - a) * f; }
	private static double smooth(double x){ return ArcaneWingPose.smooth(x); }

	// ------------------------------------------------------------------ vectors

	private static double[] v(double x, double y, double z){ return new double[]{x, y, z}; }
	private static double[] add(double[] a, double[] b){ return v(a[0] + b[0], a[1] + b[1], a[2] + b[2]); }
	private static double[] sub(double[] a, double[] b){ return v(a[0] - b[0], a[1] - b[1], a[2] - b[2]); }
	private static double[] mul(double[] a, double s){ return v(a[0] * s, a[1] * s, a[2] * s); }
	private static double dot(double[] a, double[] b){ return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
	private static double length(double[] a){ return Math.sqrt(dot(a, a)); }

	private static double[] cross(double[] a, double[] b){
		return v(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]);
	}

	private static double[] unit(double[] a){
		double n = length(a);
		return n > 1e-9 ? mul(a, 1 / n) : v(0, 1, 0);
	}

	private static double[][] orthogonal(double[] x, double[] y){
		double[] ex = unit(x);
		double[] ey = unit(sub(y, mul(ex, dot(ex, y))));
		return new double[][]{ex, ey, cross(ex, ey)};
	}

	/** Each row turned about {@code axis} (Rodrigues). */
	private static double[][] turn(double[][] axes, double[] axis, double angle){
		double[] k = unit(axis);
		double c = Math.cos(angle), s = Math.sin(angle);
		double[][] out = new double[axes.length][];
		for (int i = 0; i < axes.length; i++){
			double[] a = axes[i];
			out[i] = add(add(mul(a, c), mul(cross(k, a), s)), mul(k, dot(k, a) * (1 - c)));
		}
		return out;
	}

	private static double[][] identity(){
		return new double[][]{{1, 0, 0}, {0, 1, 0}, {0, 0, 1}};
	}

	// ------------------------------------------------------------------ the skeleton

	/** The arm of the wing at one instant (the class {@code Asa} of asas.py, fully grown). */
	private static final class Skeleton {
		final double p, g, a, force;
		final double[][] points = new double[4][];

		Skeleton(double phase, double glide, double fold, double forceScale, double damp){
			p = phase;
			g = glide;
			a = 1 - smooth(fold);
			for (int i = 0; i < 4; i++){
				double[] q = new double[3];
				for (int j = 0; j < 3; j++){
					double flight = OPEN[i][j] * (1 - g) + GLIDE[i][j] * g;
					q[j] = CLOSED[i][j] * (1 - a) + flight * a;
					q[j] = ROOT[j] + (q[j] - ROOT[j]) * SCALE;
				}
				points[i] = q;
			}
			force = a * lerp(1.0, 0.12, damp) * forceScale;
		}

		/** Degrees of rise and fall at point u of the arc. */
		double beat(double u){
			double deg = 16.0 * ArcaneWingPose.wave(p - 1.5 * u) * (0.35 + 0.65 * u) * force;
			deg += 1.4 * Math.sin(p * 4 - 5 * u) * u * g;
			return deg + 1.2 * Math.sin(p - u) * (1 - a);
		}

		double[] arc(double u){
			double[] a0 = points[0], b = points[1], c = points[2], d = points[3];
			double n = 1 - u;
			double[] q = new double[3];
			for (int j = 0; j < 3; j++) q[j] = n * n * n * a0[j] + 3 * n * n * u * b[j] + 3 * n * u * u * c[j] + u * u * u * d[j];
			double r = Math.toRadians(beat(u));
			double x = q[0] - a0[0], y = q[1] - a0[1];
			return v(a0[0] + x * Math.cos(r) - y * Math.sin(r), a0[1] + x * Math.sin(r) + y * Math.cos(r),
					q[2] - 3.4 * Math.cos(p - 1.5 * u) * u * force);
		}
	}

	/**
	 * The assembled wing: left side first, then right.
	 *
	 * @param phase beat phase in radians, one turn each {@link #PERIOD} seconds
	 * @param glide 0..1, fast flight
	 * @param fold 0..1, resting on the ground
	 * @param st the flight states shared with the other wings
	 */
	public static List<Block> pose(double phase, double glide, double fold, ArcaneWingPose.State st){
		// Diving half tucks the wings; the other states change the strength and the angle of the beat.
		double strength = 0.8D * (1 + 0.25D * st.hover + 0.30D * st.climb + 0.60D * st.back + 0.35D * Math.abs(st.side))
				* (1 - st.dive) * (1 - 0.85D * st.brake);
		List<Block> out = new ArrayList<Block>(52);
		for (int side = -1; side <= 1; side += 2){
			int[] k = {side > 0 ? 0 : 100};
			// flying sideways: this wing leads (towards that side, half folded) or pushes (away from it)
			double leads = Math.max(0, st.side * side), pushes = Math.max(0, -st.side * side);
			Skeleton s = new Skeleton(phase, glide, Math.max(Math.max(fold, 0.45D * st.dive), 0.25D * leads),
					strength * (1 + 0.50D * pushes - 0.45D * leads), Math.max(glide, st.soar));
			// Positive sweeps forward and lifts, in the frame of the right wing.
			double sweep = Math.toRadians(30.0D * st.brake + 30.0D * st.back - 36.0D * st.dive - 14.0D * leads);
			double lift = Math.toRadians(15.0D * st.lying + 6.0D * st.back + 14.0D * st.brake - 12.0D * st.turn * side
					+ 14.0D * pushes - 12.0D * leads + st.kickArm);
			// Rowing, as the other wings: the outer stones draw in and droop on the way up and reach out going down.
			double beating = st.rowing * Math.min(1.4D, ArcaneWingPose.beatStrength(glide, fold, st) * (1 + 0.50D * pushes - 0.45D * leads));
			double rise = ArcaneWingPose.rise(phase - 1.0D);
			double up = beating * Math.max(0, rise), down = beating * Math.max(0, -rise);
			double[] tipTurn = {Math.toRadians(-26.0D * Math.min(1.0D, up + st.gather) + 7.0D * down),
					Math.toRadians(-16.0D * up + 0.5D * (st.kickFore + st.kickHand))};
			for (int i = 0; i < ARC_BLOCKS; i++){
				double u0 = 0.02 + 0.96 * i / ARC_BLOCKS, u1 = 0.02 + 0.96 * (i + 1) / ARC_BLOCKS;
				double[] a = s.arc(u0), b = s.arc(u1);
				double[] x = unit(sub(b, a));
				double[][] axes = orthogonal(x, v(-x[1], x[0], 0));
				double f = i / (double)(ARC_BLOCKS - 1);
				join(out, s, side, k, add(mul(add(a, b), 0.5), v(0, 0.6, 1.5)), axes,
						v(length(sub(b, a)) * 0.62, lerp(1.9, 1.1, f), lerp(1.5, 0.95, f)), u0, ARC, i, sweep, lift, tipTurn);
			}
			for (int layer = 0; layer < LAYERS.length; layer++){
				double[] l = LAYERS[layer];
				int n = (int)l[0];
				for (int i = 0; i < n; i++){
					double f = i / (double)(n - 1);
					double u = lerp(l[1], l[2], f);
					double len = (1 - f) * (1 - f) * l[3] + 2 * (1 - f) * f * (2 * l[4] - (l[3] + l[5]) / 2) + f * f * l[5];
					double angle = lerp(lerp(l[10], l[11], f), lerp(lerp(l[6], l[7], f), lerp(l[8], l[9], f), s.g), s.a);
					angle += s.beat(u) + 7.0 * Math.sin(s.p - 1.5 * u - 1.25) * (0.3 + u) * s.force;
					double width = lerp(l[12], l[13], f) * SCALE;
					len *= lerp(0.86, 1.0, s.a) * SCALE;
					double r = Math.toRadians(angle);
					double[] d = unit(v(Math.cos(r), Math.sin(r), l[15] * f * s.g + 0.24 * f * s.a));
					double[] root = add(s.arc(u), v(0, 0.35, l[14] + (i % 2 != 0 ? 0.05 : -0.05)));
					double[] lateral = unit(v(-d[1], d[0], lerp(0.12, 0.55, s.g)));
					double[] shift = v(0, 0, i % 2 != 0 ? 0.5 : -0.35);
					join(out, s, side, k, add(add(root, mul(d, len * 0.52)), shift), orthogonal(lateral, d),
							v(width * 0.47, len * 0.49, THICKNESS[layer] / 2), Math.min(1.0, u * 0.8 + 0.12 * (2 - layer)), layer, i, sweep, lift,
							tipTurn);
				}
			}
		}
		return out;
	}

	private static void join(List<Block> out, Skeleton s, int side, int[] k, double[] centre, double[][] axes, double[] half,
			double order, int layer, int i, double sweep, double lift, double[] tipTurn){
		int key = ++k[0];
		double[] drift = v(0.18 * Math.sin(s.p + key * 2.3), 0.30 * Math.sin(s.p + key * 1.7), 0.12 * Math.sin(s.p * 2 + key));
		double[] c = add(centre, drift);
		double[][] e = new double[3][];
		// the farther out along the wing, the more the stroke of the tip moves the block
		double reach = Math.pow(Math.max(0, Math.min(1, (c[0] - ROOT[0]) / 26.0)), 1.5);
		sweep += tipTurn[0] * reach;
		lift += tipTurn[1] * reach;
		if (sweep != 0 || lift != 0){
			c = add(ROOT, swing(sub(c, ROOT), sweep, lift));
			for (int r = 0; r < 3; r++) e[r] = swing(axes[r], sweep, lift);
		}else{
			e = axes;
		}
		Block b = new Block();
		b.c = v(c[0] * side, c[1], c[2]);
		b.e = new double[3][];
		for (int r = 0; r < 3; r++) b.e[r] = v(e[r][0] * side, e[r][1], e[r][2]);
		b.m = half;
		b.layer = layer;
		b.i = i;
		b.side = side;
		b.k = key;
		b.order = order;
		out.add(b);
	}

	/** Sweeps about Y (positive: +x goes forward, to -z), then lifts about Z. */
	private static double[] swing(double[] a, double sweep, double lift){
		double x = a[0] * Math.cos(sweep) + a[2] * Math.sin(sweep);
		double z = -a[0] * Math.sin(sweep) + a[2] * Math.cos(sweep);
		return v(x * Math.cos(lift) - a[1] * Math.sin(lift), x * Math.sin(lift) + a[1] * Math.cos(lift), z);
	}

	// ------------------------------------------------------------------ assembling and falling

	/** Where a block comes out of the ground, around the player (pixels, on the floor). */
	public static double[] groundOrigin(Block b){
		return v(b.side * (9.0 + 27.0 * chance(b.k, 11)), 0.0, -12.0 + 40.0 * chance(b.k, 12));
	}

	/** Where a block condenses when Flight starts in the air: around its place in the wing. */
	public static double[] airOrigin(Block b){
		return add(b.c, v(b.side * (6.0 + 18.0 * chance(b.k, 11)), -14.0 + 24.0 * chance(b.k, 12), -4.0 + 20.0 * chance(b.k, 18)));
	}

	/** How far this block is in the assembly (0 not yet, 1 in place). */
	private static double progress(Block b, double m){
		return (m - 0.45 * b.order) / 0.55;
	}

	/**
	 * The block while the wing assembles; null while it is still hidden.
	 *
	 * @param m 0..1 of the assembly
	 * @param origin where it starts, in the wing's pixels
	 * @param fromGround it breaks out of the ground (shaking) instead of condensing in the air
	 */
	public static Block assembling(Block b, double m, double[] origin, boolean fromGround){
		double q = progress(b, m);
		if (q <= 0) return null;
		q = Math.min(1.0, q);
		int k = b.k;
		double size = 2.2 + 0.9 * chance(k, 13);
		double[][] still = turn(identity(), v(0, 1, 0), chance(k, 14) * Math.PI * 2);
		double[] out = fromGround ? add(origin, v(0, lerp(-3.4, 5.0, smooth(q / 0.28)), 0)) : origin;
		if (q < 0.28){
			if (!fromGround) size *= smooth(q / 0.28);
			else out = add(out, v(Math.sin(q * 160 + k) * 0.35, 0, 0));          // shakes as it breaks free
			return size < 0.05 ? null : b.copy(out, still, v(size, size, size));
		}
		double f = smooth((q - 0.28) / 0.72);
		double[] high = add(mul(add(out, b.c), 0.5), v(b.side * 9.0, fromGround ? 15.0 : 6.0, 8.0 * (chance(k, 15) - 0.4)));
		double[] c = add(add(mul(out, (1 - f) * (1 - f)), mul(high, 2 * (1 - f) * f)), mul(b.c, f * f));
		double settle = smooth((f - 0.5) / 0.5);
		if (settle >= 1) return b.copy(c, b.e, b.m);
		double[][] free = turn(still, v(chance(k, 16) - 0.5, 1.0, chance(k, 17) - 0.5), f * 7.0);
		double[][] target = b.e;
		// The left wing is mirrored: flip one axis so the blend does not twist the block.
		if (dot(target[0], cross(target[1], target[2])) < 0)
			target = new double[][]{target[0], target[1], mul(target[2], -1)};
		double[][] axes = orthogonal(add(mul(free[0], 1 - settle), mul(target[0], settle)),
				add(mul(free[1], 1 - settle), mul(target[1], settle)));
		return b.copy(c, axes, v(size * (1 - settle) + b.m[0] * settle, size * (1 - settle) + b.m[1] * settle,
				size * (1 - settle) + b.m[2] * settle));
	}

	/**
	 * The block when Flight ends: lets go, falls, bounces and vanishes; null once gone.
	 *
	 * @param q 0..1 of the fall
	 * @param floor height of the ground in the wing's pixels, {@link #NO_FLOOR} in the air
	 */
	public static Block falling(Block b, double q, double floor){
		double f = Math.min(1.0, Math.max(0.0, (q - 0.28 * (1 - b.order)) / 0.72));
		if (f <= 0) return b;
		int k = b.k;
		double left = 1 - smooth((f - 0.72) / 0.28);
		if (left <= 0.02) return null;
		double rest = floor + Math.min(b.m[0], b.m[2]) + 0.2;
		double y = b.c[1] - 95.0 * f * f;
		if (y <= rest){
			double f0 = Math.sqrt(Math.max(0.0, (b.c[1] - rest) / 95.0));
			y = rest + Math.abs(Math.sin((f - f0) * 16)) * 3.0 * Math.max(0.0, 1 - (f - f0) * 4);
		}
		double[] c = v(b.c[0] + b.side * 7.0 * f * chance(k, 21), y, b.c[2] + 10.0 * f * (chance(k, 22) - 0.35));
		double[][] axes = turn(b.e, v(chance(k, 23) - 0.5, chance(k, 24) - 0.5, 0.7), Math.min(f, 0.55) * 5.0);
		return b.copy(c, axes, mul(b.m, left));
	}

	private static Block chip(double[] c, double half, double angle, int k){
		Block b = new Block();
		b.c = c;
		b.e = turn(identity(), v(0.4, 1.0, 0.3), angle);
		b.m = v(half, half, half);
		b.k = k;
		b.layer = 1;
		b.side = 1;
		b.loose = true;
		return b;
	}

	/** Chips that come off the wing and fall. {@code t} in seconds. */
	public static List<Block> dust(double t, List<Block> wing, double glide, double floor){
		List<Block> out = new ArrayList<Block>();
		if (wing.isEmpty()) return out;
		for (int i = 0; i < 18; i++){
			Block b = wing.get((int)(chance(i, 41) * wing.size()) % wing.size());
			double life = (t / (PERIOD / 2) + chance(i, 42)) % 1.0;
			double[] p = add(b.c, v(Math.sin(life * 5 + i) * 1.2, -2.0 - 15.0 * life * life, life * 20.0 * glide + life));
			double half = 0.62 * (1 - life) * Math.min(1.0, life * 6);
			if (half > 0.08 && p[1] > floor + 0.4) out.add(chip(p, half, life * 6 + i, 400 + i));
		}
		return out;
	}

	/** Clods that jump from the ground when a block tears itself out. */
	public static List<Block> soil(Block b, double m, double[] origin){
		double q = progress(b, m);
		if (b.k % 3 != 0 || !(q > 0 && q < 0.55)) return Collections.emptyList();
		double f = q / 0.55;
		List<Block> out = new ArrayList<Block>(3);
		for (int i = 0; i < 3; i++){
			double a = chance(b.k + i, 51) * Math.PI * 2;
			double[] p = add(origin, v(Math.cos(a) * 7 * f, 14 * f * (1 - f) + 0.5, Math.sin(a) * 7 * f));
			out.add(chip(p, 0.75 * (1 - f) + 0.1, f * 8 + i, 500 + b.k + i));
		}
		return out;
	}

	// ------------------------------------------------------------------ faces

	/** The two other axes of a face whose normal is axis 0, 1 or 2. */
	private static final int[][] FACE_AXES = {{2, 1}, {0, 2}, {0, 1}};

	/**
	 * The four corners of the face of {@code b} on axis {@code n}, side {@code s} (1 or -1); the first two
	 * are the top of the texture.
	 */
	public static double[][] face(Block b, int n, int s){
		int u = FACE_AXES[n][0], w = FACE_AXES[n][1];
		double[] centre = add(b.c, mul(b.e[n], b.m[n] * s));
		double[] du = mul(b.e[u], b.m[u]), dv = mul(b.e[w], b.m[w]);
		return new double[][]{sub(sub(centre, du), dv), sub(add(centre, du), dv), add(add(centre, du), dv), add(sub(centre, du), dv)};
	}

	/**
	 * The piece of the 16 px texture shown on a face, {u from, v from, u to, v to} in pixels: the game's
	 * pixel density, without stretching.
	 *
	 * @param keepTop the top rows must show (the green edge of the side of grass)
	 */
	public static double[] crop(Block b, int n, boolean keepTop){
		double mu = b.m[FACE_AXES[n][0]], mv = b.m[FACE_AXES[n][1]];
		double du = Math.min(16.0, 2 * mu), dv = Math.min(16.0, 2 * mv);
		double u0 = Math.floor(chance(b.k, 32 + n) * (16 - du));
		double v0 = keepTop ? 0 : Math.floor(chance(b.k, 35 + n) * (16 - dv));
		return new double[]{u0, v0, u0 + du, v0 + dv};
	}

	/** Brightness of a face by where it points, with the tone of its layer (before the world's light). */
	public static double shade(Block b, int n, int s){
		double[] normal = mul(b.e[n], s);
		double x = normal[0], y = normal[1], z = normal[2];
		double tone = (b.layer == ARC ? 1.10 : b.layer == 0 ? 0.84 : b.layer == 1 ? 0.96 : 1.04) * (0.93 + 0.13 * chance(b.k, 31));
		return Math.min(1.0, (0.60 * x * x + 0.84 * z * z + (y > 0 ? 1.0 : 0.5) * y * y) * tone);
	}

	/** The far end of the longest outer stone of one side, for the air-cut trails. */
	public static double[] tip(List<Block> wing, int side){
		for (Block b : wing)
			if (b.side == side && b.layer == 0 && b.i == (int)LAYERS[0][0] - 1) return add(b.c, mul(b.e[1], b.m[1]));
		return v(25.0 * side, 30.0, 8.0);
	}

	// ------------------------------------------------------------------ magic

	/**
	 * What joins the stones: the vein along the arc, threads, lit runes, the circle on the back and glows.
	 *
	 * @param wing the blocks being drawn
	 * @param phase beat phase, radians
	 * @param right camera right in model space (unit)
	 * @param up camera up in model space (unit)
	 * @param assembly 0..1
	 * @param fall 0..1 once Flight ends
	 * @param presence 0..1, fades with distance
	 */
	public static List<ArcaneWingMagic.Quad> magic(List<Block> wing, double phase, double[] right, double[] up,
			double assembly, double fold, double fall, double presence){
		List<ArcaneWingMagic.Quad> out = new ArrayList<ArcaneWingMagic.Quad>();
		double stretched = smooth(assembly) * (1 - smooth(fold));
		double ending = 1 - smooth(fall * 2);
		if (assembly > 0.02)
			disc(out, 6.0, phase / 6, 0.62 * smooth(assembly * 2) * lerp(0.25, 1.0, stretched) * ending * presence, 0);
		if (assembly > 0.02 && assembly < 0.995)
			disc(out, lerp(4.0, 24.0, smooth(assembly)), -phase / 3, Math.sin(Math.PI * Math.min(1.0, assembly)) * 0.95 * presence, 0.4);
		double ready = smooth((assembly - 0.82) / 0.18) * (1 - smooth(fall * 4)) * lerp(1.0, 0.45, fold) * presence;
		if (ready > 0.01){
			double pulse = 0.78 + 0.22 * Math.sin(phase * 2);
			double[] forward = cross(right, up);
			for (int side = -1; side <= 1; side += 2){
				List<Block> arc = new ArrayList<Block>();
				for (Block b : wing) if (b.side == side && b.layer == ARC && !b.loose) arc.add(b);
				Collections.sort(arc, new Comparator<Block>() {
					@Override
					public int compare(Block x, Block y){ return x.i - y.i; }
				});
				if (arc.isEmpty()) continue;
				List<double[]> points = new ArrayList<double[]>();
				for (Block b : arc) points.add(add(b.c, v(0, -0.2, b.m[2] + 0.45)));
				for (int j = 0; j + 1 < points.size(); j++) thread(out, points.get(j), points.get(j + 1), forward, 1.7, 0.85 * ready * pulse);
				for (Block b : wing){
					if (b.side != side || b.loose) continue;
					if (b.layer == 0){                                    // a thread from the arc to every long stone
						double[] near = points.get(0);
						for (double[] p : points) if (length(sub(p, b.c)) < length(sub(near, b.c))) near = p;
						double[] end = add(sub(b.c, mul(b.e[1], b.m[1] * 0.15)), v(0, 0, b.m[2] + 0.45));
						thread(out, near, end, forward, 0.8, 0.50 * ready * pulse);
					}
					boolean marked = b.layer == ARC && b.i % 2 == 1 || b.layer == 1 && b.i % 2 == 0;
					if (!marked) continue;
					for (int s = -1; s <= 1; s += 2){                     // runes cut into the back face, lit
						double[] normal = mul(b.e[2], s);
						if (normal[2] <= 0) continue;
						double[][] f = face(b, 2, s);
						double[] centre = add(mul(add(add(f[0], f[1]), add(f[2], f[3])), 0.25), mul(normal, 0.25));
						double r = Math.min(Math.min(b.m[0], b.m[1]), 2.4) * 0.95;
						double[] du = mul(b.e[0], r), dv = mul(b.e[1], r);
						double bright = 0.70 + 0.30 * Math.sin(phase * 2 + b.k);
						quad(out, "runa" + (b.k % 8), add(sub(centre, du), dv), add(add(centre, du), dv), sub(add(centre, du), dv),
								sub(sub(centre, du), dv), RUNE, bright * ready);
					}
				}
				if (ready > 0.5) billboard(out, arc.get(arc.size() - 1).c, 4.5, right, up, 0.30 * ready);
			}
		}
		double flash = assembly < 1 ? Math.sin(Math.PI * smooth((assembly - 0.72) / 0.28)) : 0;
		double force = smooth(assembly * 2) * (1 - fall);
		billboard(out, v(0, ROOT[1], 4.5), 7.0 + 11.0 * flash, right, up, (0.22 * force + 0.6 * flash) * presence);
		return out;
	}

	private static void thread(List<ArcaneWingMagic.Quad> out, double[] a, double[] b, double[] forward, double width, double alpha){
		double[] side = cross(unit(sub(b, a)), forward);
		if (length(side) < 1e-6) return;
		double[] m = mul(unit(side), width / 2);
		quad(out, "fio", add(a, m), sub(a, m), sub(b, m), add(b, m), ORANGE, alpha);
	}

	private static void billboard(List<ArcaneWingMagic.Quad> out, double[] p, double half, double[] right, double[] up, double alpha){
		double[] a = mul(right, half), b = mul(up, half);
		quad(out, "brilho", add(sub(p, a), b), add(add(p, a), b), sub(add(p, a), b), sub(sub(p, a), b), GLOW, alpha);
	}

	private static void disc(List<ArcaneWingMagic.Quad> out, double radius, double angle, double alpha, double z){
		double c = Math.cos(angle), n = Math.sin(angle);
		int[][] corners = {{-1, 1}, {1, 1}, {1, -1}, {-1, -1}};
		double[][] p = new double[4][];
		for (int i = 0; i < 4; i++){
			int x = corners[i][0], y = corners[i][1];
			p[i] = v((x * c - y * n) * radius, ROOT[1] + (x * n + y * c) * radius, 2.9 + z);
		}
		quad(out, "sigilo", p[0], p[1], p[2], p[3], ORANGE, alpha);
	}

	private static void quad(List<ArcaneWingMagic.Quad> out, String texture, double[] a, double[] b, double[] c, double[] d,
			float[] color, double alpha){
		if (alpha <= 0.004) return;
		ArcaneWingMagic.Quad q = new ArcaneWingMagic.Quad(texture);
		double[][] pts = {a, b, c, d};
		for (int i = 0; i < 4; i++){
			System.arraycopy(pts[i], 0, q.corners, i * 3, 3);
			q.colors[i * 4] = color[0];
			q.colors[i * 4 + 1] = color[1];
			q.colors[i * 4 + 2] = color[2];
			q.colors[i * 4 + 3] = (float)Math.min(1.0, alpha);
		}
		out.add(q);
	}
}

package am2.bosses.orathion;

/**
 * The bones of Orathion's smooth body: takes a frame and says where each one is. Plain maths, no
 * graphics, so the server can ask it where a hand is.
 *
 * Space of the body: one unit is ten blocks, feet at y 0, facing +z, his right side at -x.
 * Matrices are column-major (OpenGL order) and take a point of the resting mesh to the body.
 * The mesh comes from tools/orathion/build_body.py, which shares the lengths below.
 */
public final class OrathionRig {
	public static final float BLOCKS_PER_UNIT = 10f;
	public static final int ARM_RIGHT = 0, ARM_LEFT = 1, ARM_BACK_RIGHT = 2, ARM_BACK_LEFT = 3;
	/** Bones of the body. */
	public static final int ROOT = 0, CHEST = 1, HEAD = 2, HELM = 3, HALO = 4, RUNES = 5, BODY_BONES = 6;
	/** Bones of an arm: upper, fore, hand, 3 for each finger, 2 of the thumb. */
	public static final int UPPER = 0, FORE = 1, HAND = 2, FINGERS = 3, THUMB = 15, ARM_BONES = 17;

	/** Kind of each planet that orbits him; the first is the living world. */
	public static final int[] PLANETS = {0, 3, 1, 6, 5, 2, 4, 5, 3, 1, 5};
	/** Radius (units), orbit radius, middle height, tilt, starting angle, ticks for a turn. */
	private static final double[][] ORBITS = {
		{1.15, 11.5, 16.0, 1.6, 0.95, 5200}, {1.35, 13.5, 17.6, 1.4, 2.35, 7400}, {0.95, 12.2, 11.4, 1.2, 3.55, 6100},
		{1.05, 11.8, 14.4, 1.8, 2.80, 5600}, {0.80, 10.2, 16.6, 2.0, 1.90, 4300}, {0.90, 14.0, 12.2, 1.0, 5.90, 8000},
		{0.75, 12.8, 18.2, 1.0, 4.60, 6700}, {0.50, 9.8, 13.6, 2.4, 0.20, 3900}, {0.85, 14.6, 14.2, 1.5, 0.45, 8600},
		{0.60, 12.6, 19.2, 0.9, 5.20, 7000}, {0.45, 10.6, 18.6, 1.2, 3.10, 4700}};

	private static final double L1 = 3.5, L2 = 3.2, HAND_SCALE = 1.45, BACK_SCALE = 1.04;
	private static final double[][] SHOULDER = {{-2.3, 11.35, .1}, {2.3, 11.35, .1}, {-1.7, 10.9, -.7}, {1.7, 10.9, -.7}};
	/** For each arm: wrist, elbow hint, where the fingers point, where the palm faces, curl. */
	private static final double[][] REST = {
		{-3.0, 8.35, 4.3, -4.9, 8.7, 1.2, .35, .12, 1, .05, 1, -.1, .75},
		{5.7, 13.1, 1.6, 5.3, 10.0, .9, .12, 1, .25, -.15, .3, 1, .45},
		{-7.4, 10.5, .5, -5.3, 7.8, -.9, -.25, 1, .1, .25, 0, 1, .45},
		{7.4, 7.7, .5, 5.3, 7.6, -.9, .75, .35, .5, -.3, 1, .2, .45}};
	private static final double[][] PULL = {
		{-6.7, 14.0, 2.7, -5.6, 10.8, 1.6, -.45, 1, .30, .25, -.25, 1, .62},
		{6.3, 14.4, 2.5, 5.5, 11.0, 1.5, .40, 1, .30, -.25, -.25, 1, .62},
		{-8.0, 12.1, .9, -5.6, 8.8, -.6, -.70, .8, .35, .35, 0, 1, .60},
		{8.0, 11.6, .9, 5.6, 8.6, -.6, .70, .8, .35, -.35, 0, 1, .60}};
	private static final double[][] REACH = {
		{-1.5, 9.6, 6.7, -4.6, 9.3, 2.6, .10, .05, 1, .10, -1, .10, .12},
		{6.2, 10.4, .2, 5.0, 9.2, -.8, .5, .8, .5, -.3, 0, 1, .5}, REST[2], REST[3]};
	private static final double[][] CAST = {
		{-2.6, 11.2, 6.3, -4.9, 9.2, 2.2, -.1, 1, .15, .05, .05, 1, .12},
		{2.6, 11.2, 6.3, 4.9, 9.2, 2.2, .1, 1, .15, -.05, .05, 1, .12},
		{-8.0, 12.4, 1.2, -5.4, 8.8, -.4, -.5, 1, .1, .2, .1, 1, .18},
		{8.0, 12.4, 1.2, 5.4, 8.8, -.4, .5, 1, .1, -.2, .1, 1, .18}};
	private static final double[] POINTING = {2.7, 11.0, 6.3, 5.0, 9.4, 2.0, -.12, -.10, 1, -.1, -1, -.1, 1.45};
	private static final double[][] SLUMP = {
		{-3.7, 5.3, 2.3, -4.3, 8.0, .4, -.05, -1, .28, .75, -.05, .5, .55},
		{3.7, 5.3, 2.3, 4.3, 8.0, .4, .05, -1, .28, -.75, -.05, .5, .55},
		{-5.1, 5.0, .3, -4.4, 8.0, -.8, -.1, -1, .15, .8, 0, .5, .5},
		{5.1, 5.0, .3, 4.4, 8.0, -.8, .1, -1, .15, -.8, 0, .5, .5}};

	public final float[][] body = new float[BODY_BONES][];
	public final float[][][] arms = new float[4][ARM_BONES][];

	public OrathionRig compute(OrathionFrame f) {
		double t = f.time * 2 * Math.PI, life = 1 - .8 * f.slump, breath = Math.sin(t / 110) * life;
		double sink = -.9 * f.slump + .10 * Math.sin(t / 170) * life;
		body[ROOT] = translate(0, sink, 0);
		double lean = 17 * f.slump + 9 * f.reach - 7 * f.pull - 4 * f.death + 3 * f.cast + .7 * breath;
		double turn = 1.6 * Math.sin(t / 260) * life - 7 * f.point * (1 - f.pull);
		float[] chest = mul(body[ROOT], about(0, 8.6, 0, mul(rotate(0, turn), rotate(1, lean))));
		chest = mul(chest, translate(0, .05 * breath, 0));
		body[CHEST] = chest;
		double yaw = clamp(f.gazeX, 55) + 1.5 * Math.sin(t / 310) * life, pitch = -clamp(f.gazeY, 40) + 26 * f.slump - 9 * f.pull - 16 * f.death - 5 * f.reach + 1.2 * Math.sin(t / 190) * life;
		body[HEAD] = mul(chest, about(0, 12.5, -.05, mul(rotate(0, yaw), rotate(1, pitch))));
		// Rotate about the actual battle targets. Keep the unmodified chest for the wrist targets.
		OrathionActing action = f.acting;
		if (action != null) {
			float[] torso = mul(rotate(0, action.turn), mul(rotate(1, action.lean), rotate(2, action.bank)));
			float[] head = mul(rotate(0, action.look), mul(rotate(1, action.nod), rotate(2, -.38 * action.bank)));
			body[CHEST] = mul(chest, about(0, 10.75, 1.7, torso));
			body[HEAD] = mul(body[HEAD], about(0, 13.85, 1.4, head));
		}
		body[HELM] = body[HEAD];
		body[HALO] = mul(body[ROOT], translate(0, .12 * Math.sin(t / 140) - 1.0 * f.slump, -.55 * f.slump));
		body[RUNES] = mul(body[HALO], about(0, 15.3, -2, rotate(2, f.time * .12 % 360)));
		for (int i = 0; i < 4; i++) arm(i, f, t, life, chest);
		return this;
	}

	private void arm(int i, OrathionFrame f, double t, double life, float[] chest) {
		double[] p = REST[i].clone();
		if (i == ARM_RIGHT) p[12] += .95 * f.fist;
		mix(p, CAST[i], f.cast);
		if (i == ARM_LEFT) mix(p, POINTING, f.point);
		mix(p, REACH[i], f.reach);
		mix(p, PULL[i], f.pull);
		mix(p, SLUMP[i], f.slump);
		// afloat, each arm at its own pace; pulling makes them shake
		double k = life * (1 - .7 * f.pull), s = i * 1.7, shake = .035 * f.pull * life;
		p[0] += .12 * k * Math.sin(t / 150 + s) + shake * Math.sin(t * .61 + s);
		p[1] += .26 * k * Math.sin(t / 125 + s * 1.3) + shake * Math.sin(t * .47 + s * 2);
		p[2] += .14 * k * Math.sin(t / 180 + s * .7);
		double swivel = f.acting == null ? 0 : f.acting.arm(i, p);
		double[] shoulder = apply(body[CHEST], SHOULDER[i]);
		double[] wrist = apply(chest, new double[]{p[0], p[1], p[2]});
		double[] hint = apply(body[CHEST], new double[]{p[3], p[4], p[5]});
		boolean left = (i & 1) == 1;
		double size = i < 2 ? 1 : BACK_SCALE, a = L1 * size, b = L2 * size;
		double[] dir = sub(wrist, shoulder);
		double dist = Math.max(length(dir), .5), stretch = Math.max(1, dist / (a + b) / .992);
		dir = scaled(dir, 1 / dist);
		a *= stretch; b *= stretch;
		double along = (a * a - b * b + dist * dist) / (2 * dist), off = Math.sqrt(Math.max(0, a * a - along * along));
		double[] pole = sub(hint, shoulder);
		pole = unit(sub(pole, scaled(dir, dot(pole, dir))));
		if (swivel != 0) pole = turn(rotate(dir, swivel), pole);
		double[] elbow = add(shoulder, add(scaled(dir, along), scaled(pole, off)));
		double[] hinge = cross(pole, dir);
		arms[i][UPPER] = bone(shoulder, hinge, unit(sub(elbow, shoulder)), size, stretch, left, 0);
		arms[i][FORE] = bone(elbow, hinge, unit(sub(wrist, elbow)), size, stretch, left, L1);
		double[] up = unit(turn(chest, new double[]{p[6], p[7], p[8]})), n = turn(chest, new double[]{p[9], p[10], p[11]});
		n = unit(sub(n, scaled(up, dot(n, up))));
		float[] hand = bone(wrist, cross(up, n), up, i < 2 ? 1 : .86, 1, left, L1 + L2);
		fingers(arms[i], hand, p[12], i == ARM_LEFT ? f.point * (1 - f.pull) * (1 - f.slump) : 0, t, life, s);
	}

	/** Curls the hand: 0 is open and flat, about 1.7 a fist. */
	private static void fingers(float[][] out, float[] hand, double curl, double pointing, double t, double life, double seed) {
		out[HAND] = hand;
		for (int k = 0; k < 4; k++) {
			double len = 1 - .13 * Math.abs(k - 1.4), c = curl * (1 + .10 * (3 - k)) + .10 * life * Math.sin(t / 95 + k * .7 + seed);
			if (k == 3) c *= 1 - pointing;
			double x = -.33 + k * .22, y = .84;
			float[] m = mul(hand, joint(x, y, 0, rotate(1, Math.toDegrees(c * .55))));
			out[FINGERS + 3 * k] = m;
			x += (k - 1.5) * .05; y += .46 * len;
			m = mul(m, joint(x, y, 0, rotate(1, Math.toDegrees(c * .90))));
			out[FINGERS + 3 * k + 1] = m;
			x += (k - 1.5) * .035; y += .36 * len;
			out[FINGERS + 3 * k + 2] = mul(m, joint(x, y, 0, rotate(1, Math.toDegrees(c * .65))));
		}
		double[] axis = unit(new double[]{.62, -.45, .64});
		double c = Math.min(curl, 1.5) + .06 * life * Math.sin(t / 105 + seed);
		float[] m = mul(hand, joint(.34, .20, .04, rotate(axis, Math.toDegrees(-c * .12))));
		m = mul(m, joint(.34, .20, .04, rotate(new double[]{.35, .85, -.2}, Math.toDegrees(-c * .55))));
		out[THUMB] = m;
		out[THUMB + 1] = mul(m, joint(.70, .56, .10, rotate(axis, Math.toDegrees(c * .75))));
	}

	/** Only the hand, with its wrist at the origin, fingers to +y and palm to +z. */
	public static float[][] looseHand(double time, float grip) {
		float[][] out = new float[ARM_BONES][];
		float[] hand = translate(0, -(L1 + L2), 0);
		out[UPPER] = out[FORE] = hand;
		fingers(out, hand, .10 + 1.35 * grip, 0, time * 2 * Math.PI, 1 - .7 * grip, 0);
		return out;
	}

	/** Centre of a palm, a little in front of the skin, in units of the body. */
	public double[] palm(int arm) {
		return apply(arms[arm][HAND], new double[]{0, L1 + L2 + .50 * HAND_SCALE, .42 * HAND_SCALE});
	}

	/** Centre (x, y, z) and radius of a planet in its orbit, in units of the body. */
	public static double[] planet(int i, double time) {
		double[] o = ORBITS[i];
		double a = o[4] + time * 2 * Math.PI / o[5];
		return new double[]{Math.cos(a) * o[1], o[2] + o[3] * Math.sin(a), Math.sin(a) * o[1], o[0]};
	}

	// ------------------------------------------------------------------ matrices and vectors

	public static double[] apply(float[] m, double[] v) {
		return new double[]{m[0] * v[0] + m[4] * v[1] + m[8] * v[2] + m[12], m[1] * v[0] + m[5] * v[1] + m[9] * v[2] + m[13], m[2] * v[0] + m[6] * v[1] + m[10] * v[2] + m[14]};
	}

	private static double[] turn(float[] m, double[] v) {
		return new double[]{m[0] * v[0] + m[4] * v[1] + m[8] * v[2], m[1] * v[0] + m[5] * v[1] + m[9] * v[2], m[2] * v[0] + m[6] * v[1] + m[10] * v[2]};
	}

	/** Axes x (mirrored for a left arm), y and x cross y, with the mesh's point (0, rest, 0) at 'at'. */
	private static float[] bone(double[] at, double[] x, double[] y, double size, double stretch, boolean left, double rest) {
		x = unit(x);
		double[] z = cross(x, y);
		double sx = left ? -size : size, sy = size * stretch;
		float[] m = {(float)(x[0] * sx), (float)(x[1] * sx), (float)(x[2] * sx), 0, (float)(y[0] * sy), (float)(y[1] * sy), (float)(y[2] * sy), 0, (float)(z[0] * size), (float)(z[1] * size), (float)(z[2] * size), 0, (float)at[0], (float)at[1], (float)at[2], 1};
		return rest == 0 ? m : mul(m, translate(0, -rest, 0));
	}

	/** Turn about a point of the hand, given in the hand's own size. */
	private static float[] joint(double x, double y, double z, float[] r) {
		return about(x * HAND_SCALE, L1 + L2 + y * HAND_SCALE, z * HAND_SCALE, r);
	}

	static float[] about(double x, double y, double z, float[] r) {
		return mul(translate(x, y, z), mul(r, translate(-x, -y, -z)));
	}

	static float[] translate(double x, double y, double z) {
		return new float[]{1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, (float)x, (float)y, (float)z, 1};
	}

	/** axis 0 turns about y, 1 about x, 2 about z. */
	static float[] rotate(int axis, double degrees) {
		return rotate(axis == 0 ? new double[]{0, 1, 0} : axis == 1 ? new double[]{1, 0, 0} : new double[]{0, 0, 1}, degrees);
	}

	static float[] rotate(double[] u, double degrees) {
		u = unit(u);
		double a = Math.toRadians(degrees), c = Math.cos(a), s = Math.sin(a), d = 1 - c, x = u[0], y = u[1], z = u[2];
		return new float[]{(float)(x * x * d + c), (float)(y * x * d + z * s), (float)(z * x * d - y * s), 0, (float)(x * y * d - z * s), (float)(y * y * d + c), (float)(z * y * d + x * s), 0,
			(float)(x * z * d + y * s), (float)(y * z * d - x * s), (float)(z * z * d + c), 0, 0, 0, 0, 1};
	}

	static float[] mul(float[] a, float[] b) {
		float[] o = new float[16];
		for (int c = 0; c < 4; c++) for (int r = 0; r < 4; r++) o[c * 4 + r] = a[r] * b[c * 4] + a[4 + r] * b[c * 4 + 1] + a[8 + r] * b[c * 4 + 2] + a[12 + r] * b[c * 4 + 3];
		return o;
	}

	private static void mix(double[] p, double[] to, double k) {
		if (k <= 0) return;
		k = k * k * (3 - 2 * k);
		for (int i = 0; i < p.length; i++) p[i] += (to[i] - p[i]) * k;
	}

	private static double clamp(double v, double max) { return Math.max(-max, Math.min(max, v)); }
	private static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
	private static double length(double[] a) { return Math.sqrt(dot(a, a)); }
	private static double[] scaled(double[] a, double k) { return new double[]{a[0] * k, a[1] * k, a[2] * k}; }
	private static double[] unit(double[] a) { return scaled(a, 1 / Math.max(1e-6, length(a))); }
	private static double[] add(double[] a, double[] b) { return new double[]{a[0] + b[0], a[1] + b[1], a[2] + b[2]}; }
	private static double[] sub(double[] a, double[] b) { return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
	private static double[] cross(double[] a, double[] b) { return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }
}

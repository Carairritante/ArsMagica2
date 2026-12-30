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

	static final double L1 = 3.5, L2 = 3.2, HAND_SCALE = 1.45, BACK_SCALE = 1.04;
	/** What remains of an arm that was given up. */
	static final double STUMP = 2.5;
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

	/** Radius of the copy of a world he holds, in units of the body. */
	public static final double BALL = 1.7;
	/** Centre of that copy; only means something while {@link OrathionFrame#grip} is above 0. */
	public final double[] ball = new double[3];
	public final float[][] body = new float[BODY_BONES][];
	public final float[][][] arms = new float[4][ARM_BONES][];

	public OrathionRig compute(OrathionFrame f) {
		double t = f.time * 2 * Math.PI, life = 1 - .8 * f.slump, breath = Math.sin(t / 110) * life;
		double sink = -.9 * f.slump + .10 * Math.sin(t / 170) * life;
		body[ROOT] = translate(0, sink, 0);
		double lean = 17 * f.slump + 9 * f.reach - 7 * f.pull - 4 * f.death + 3 * f.cast + .7 * breath
				+ f.grip * (-.20 * f.aimY - 11 * f.haul * (1 - f.over) + 15 * f.over);
		double turn = 1.6 * Math.sin(t / 260) * life - 7 * f.point * (1 - f.pull) + .5 * f.aimX * f.grip;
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
		double[] aim = aim(f);
		double high = Math.max(0, aim[1]), far = 5.4 - 2.1 * f.haul + 1.6 * high * high;
		for (int i = 0; i < 3; i++) ball[i] = aim[i] * far;
		ball[1] += 10.3 + sink;
		ball[2] += .9 + 1.3 * high;
		for (int i = 0; i < 4; i++) arm(i, f, t, life, chest);
		return this;
	}

	private static double[] aim(OrathionFrame f) {
		double x = Math.toRadians(f.aimX), y = Math.toRadians(f.aimY);
		return new double[]{Math.sin(x) * Math.cos(y), Math.sin(y), Math.cos(x) * Math.cos(y)};
	}

	/** Wrist, fingers and palm of a front hand laid on the copy of the world. */
	private double[][] holding(int i, OrathionFrame f, double t) {
		double x = Math.toRadians(f.aimX), y = Math.toRadians(f.aimY), round = Math.toRadians(62 * f.over), side = i == ARM_RIGHT ? -1 : 1;
		double[] aim = aim(f), top = {-Math.sin(x) * Math.sin(y), Math.cos(y), -Math.cos(x) * Math.sin(y)}, wide = {side * Math.cos(x), 0, -side * Math.sin(x)};
		double[] out = add(scaled(wide, Math.cos(round)), scaled(top, Math.sin(round)));
		double[] up = add(scaled(aim, .8), scaled(top, .6 * (1 - f.over)));
		up = unit(sub(up, scaled(out, dot(up, out))));
		double gap = BALL + .55 - (f.squeeze < 0 ? 1.1 * f.squeeze : .22 * f.squeeze), shake = .055 * Math.max(0, f.squeeze) * f.haul;
		double[] wrist = add(ball, sub(scaled(out, gap), scaled(up, .5 * HAND_SCALE)));
		for (int n = 0; n < 3; n++) wrist[n] += shake * Math.sin(t * (.53 + .09 * n) + i * 1.7 + n * 2);
		return new double[][]{wrist, up, scaled(out, -1)};
	}

	private void arm(int i, OrathionFrame f, double t, double life, float[] chest) {
		double[] p = REST[i].clone();
		if (i == ARM_RIGHT) p[12] += .95 * f.fist;
		mix(p, CAST[i], f.cast);
		if (i == ARM_LEFT) mix(p, POINTING, f.point);
		mix(p, REACH[i], f.reach);
		mix(p, PULL[i], Math.max(f.pull, i < 2 ? 0 : f.grip * (.15 + .65 * Math.max(0, Math.sin(Math.toRadians(f.aimY))))));
		mix(p, SLUMP[i], f.slump);
		// afloat, each arm at its own pace; pulling makes them shake
		double k = life * (1 - .7 * f.pull), s = i * 1.7, shake = .035 * f.pull * life;
		p[0] += .12 * k * Math.sin(t / 150 + s) + shake * Math.sin(t * .61 + s);
		p[1] += .26 * k * Math.sin(t / 125 + s * 1.3) + shake * Math.sin(t * .47 + s * 2);
		p[2] += .14 * k * Math.sin(t / 180 + s * .7);
		double[] calm = p.clone();
		double swivel = f.acting == null ? 0 : f.acting.arm(i, p);
		double[] shoulder = apply(body[CHEST], SHOULDER[i]);
		double[] wrist = apply(chest, new double[]{p[0], p[1], p[2]});
		double[] hint = apply(body[CHEST], new double[]{p[3], p[4], p[5]});
		double[] up = unit(turn(chest, new double[]{p[6], p[7], p[8]})), n = turn(chest, new double[]{p[9], p[10], p[11]});
		boolean left = (i & 1) == 1;
		if (i < 2 && f.grip > 0) {
			double own = smooth(f.grip), side = left ? 1 : -1;
			double[][] on = holding(i, f, t);
			// The arm grows a little when it must, but never like rubber.
			// A blow or an effort of the acting shakes what he holds, half as much as a free hand.
			for (int c = 0; c < 3; c++) on[0][c] += .5 * (p[c] - calm[c]);
			double[] span = sub(on[0], shoulder);
			on[0] = add(shoulder, scaled(span, Math.min(1, 7.3 / Math.max(1e-6, length(span)))));
			double[] out = apply(body[CHEST], new double[]{side * 5.6, 9.6, .3});
			for (int c = 0; c < 3; c++) {
				wrist[c] += (on[0][c] - wrist[c]) * own;
				up[c] += (on[1][c] - up[c]) * own;
				n[c] += (on[2][c] - n[c]) * own;
				hint[c] += (out[c] - hint[c]) * own;
			}
			up = unit(up);
			p[12] += ((f.squeeze < 0 ? .5 + .3 * f.squeeze : .5 + .26 * f.squeeze) - p[12]) * own;
			swivel *= 1 - own;
		}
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
		n = unit(sub(n, scaled(up, dot(n, up))));
		float[] hand = bone(wrist, cross(up, n), up, i < 2 ? 1 : .86, 1, left, L1 + L2);
		fingers(arms[i], hand, p[12], i == ARM_LEFT ? f.point * (1 - f.pull) * (1 - f.slump) : 0, t, life, s);
	}

	/** Curls the hand: 0 is open and flat, about 1.7 a fist. */
	private static void fingers(float[][] out, float[] hand, double curl, double pointing, double t, double life, double seed) {
		fingers(out, hand, curl, pointing, t, life, seed, 0, null);
	}

	/**
	 * @param hold 0..1, how much of the curl gives way to fingers that close until they touch the body
	 * @param held capsules of that body in the space of the hand: two ends and a radius each, or null
	 */
	private static void fingers(float[][] out, float[] hand, double curl, double pointing, double t, double life, double seed,
			double hold, double[][] held) {
		out[HAND] = hand;
		double[] bend = new double[3], shut = new double[3];
		for (int k = 0; k < 4; k++) {
			double len = 1 - .13 * Math.abs(k - 1.4), c = curl * (1 + .10 * (3 - k)) + .10 * life * Math.sin(t / 95 + k * .7 + seed);
			if (k == 3) c *= 1 - pointing;
			for (int j = 0; j < 3; j++) bend[j] = Math.toDegrees(c * CURL[j]);
			// The little finger shuts first and the index last: a hand never closes all at once.
			double own = held == null ? 0 : smooth(hold * 1.6 - .2 * k);
			if (own > 0) {
				close(hand, k, len, held, shut);
				for (int j = 0; j < 3; j++) bend[j] += (shut[j] - bend[j]) * own;
			}
			float[] m = hand;
			for (int j = 0; j < 3; j++) {
				m = mul(m, joint(knuckleX(k, j), knuckleY(len, j), 0, rotate(1, bend[j])));
				out[FINGERS + 3 * k + j] = m;
			}
		}
		double c = Math.min(curl, 1.5) + .06 * life * Math.sin(t / 105 + seed);
		float[][] m = thumb(hand, c);
		double own = held == null ? 0 : smooth(hold * 1.6 - .6);
		if (own > 0) m = pressed(hand, m, held[0], own);
		out[THUMB] = m[0];
		out[THUMB + 1] = m[1];
	}

	private static final double[] CURL = {.55, .90, .65}, SHUT = {84, 100, 72}, PHALANX = {.46, .36, .32}, THICK = {.118, .108, .085};

	/** Where joint j of finger k rests; j 3 is the tip. */
	private static double knuckleX(int k, int j) {
		return -.33 + k * .22 + (k - 1.5) * (j == 0 ? 0 : j == 1 ? .05 : .085);
	}

	private static double knuckleY(double len, int j) {
		double y = .84;
		for (int i = 0; i < j; i++) y += PHALANX[i] * len;
		return y;
	}

	private static float[][] thumb(float[] hand, double c) {
		double[] axis = {.62, -.45, .64};
		float[] m = mul(hand, joint(.34, .20, .04, rotate(axis, Math.toDegrees(-c * .12))));
		m = mul(m, joint(.34, .20, .04, rotate(new double[]{.35, .85, -.2}, Math.toDegrees(-c * .55))));
		return new float[][]{m, mul(m, joint(.70, .56, .10, rotate(axis, Math.toDegrees(c * .75))))};
	}

	private static final double[] THUMB_BASE = {.34, .20, .04}, THUMB_JOINT = {.70, .56, .10}, THUMB_TIP = {.88, .98, .14};

	/** The thumb passes behind the trunk and folds over its front, against the closed fingers. */
	private static float[][] pressed(float[] hand, float[][] loose, double[] trunk, double own) {
		double[] at = new double[3];
		for (int i = 0; i < 3; i++) at[i] = (trunk[i] + (trunk[3 + i] - trunk[i]) * .5) / HAND_SCALE;
		double girth = trunk[6] / HAND_SCALE;
		double[] first = unit(sub(new double[]{at[0], at[1] - girth - .14, at[2] + .04}, THUMB_BASE));
		first = blend(unit(sub(local(loose[0], THUMB_JOINT), local(loose[0], THUMB_BASE))), first, own);
		double[] rest = unit(sub(THUMB_JOINT, THUMB_BASE));
		float[] turn = between(rest, first), base = mul(hand, joint(THUMB_BASE[0], THUMB_BASE[1], THUMB_BASE[2], turn));
		double[] knuckle = add(THUMB_BASE, scaled(first, length(sub(THUMB_JOINT, THUMB_BASE))));
		double[] second = unit(sub(new double[]{at[0] - .04, at[1] + .06, at[2] + girth + .12}, knuckle));
		second = blend(unit(sub(local(loose[1], THUMB_TIP), local(loose[1], THUMB_JOINT))), second, own);
		float[] tip = between(unit(sub(THUMB_TIP, THUMB_JOINT)), turn(between(first, rest), second));
		return new float[][]{base, mul(base, joint(THUMB_JOINT[0], THUMB_JOINT[1], THUMB_JOINT[2], tip))};
	}

	/** Where a bone took a point of the hand, in the units of the hand itself. */
	private static double[] local(float[] m, double[] p) {
		return scaled(resting(m, p[0], p[1], p[2]), 1 / HAND_SCALE);
	}

	private static double[] blend(double[] a, double[] b, double u) {
		return unit(add(scaled(a, 1 - u), scaled(b, u)));
	}

	/** The shortest turn that takes one direction to the other. */
	private static float[] between(double[] from, double[] to) {
		double[] axis = cross(from, to);
		double sin = length(axis), cos = from[0] * to[0] + from[1] * to[1] + from[2] * to[2];
		return sin < 1e-6 ? rotate(0, 0) : rotate(axis, Math.toDegrees(Math.atan2(sin, cos)));
	}

	/** Joint after joint, from the knuckle out, each phalanx turns until it lies against the body, as a real grip does. */
	private static void close(float[] hand, int k, double len, double[][] held, double[] shut) {
		float[] m = hand;
		for (int j = 0; j < 3; j++) {
			double angle = 0;
			while (angle < SHUT[j] && !stops(m, k, j, len, angle + 4, held)) angle += 4;
			// Half steps to the contact, so the finger does not tremble while the body moves.
			double lo = angle, hi = Math.min(SHUT[j], angle + 4);
			for (int i = 0; i < 6; i++) {
				double mid = (lo + hi) / 2;
				if (stops(m, k, j, len, mid, held)) hi = mid; else lo = mid;
			}
			shut[j] = lo;
			m = mul(m, joint(knuckleX(k, j), knuckleY(len, j), 0, rotate(1, lo)));
		}
	}

	/** This phalanx touches the body at that angle, or leaves the next one no room to bend round it. */
	private static boolean stops(float[] m, int k, int j, double len, double angle, double[][] held) {
		float[] at = mul(m, joint(knuckleX(k, j), knuckleY(len, j), 0, rotate(1, angle)));
		if (phalanx(at, k, j, len, held)) return true;
		return j < 2 && phalanx(mul(at, joint(knuckleX(k, j + 1), knuckleY(len, j + 1), 0, rotate(1, 55))), k, j + 1, len, held);
	}

	private static boolean phalanx(float[] m, int k, int j, double len, double[][] held) {
		return hits(m, knuckleX(k, j), knuckleY(len, j), 0, knuckleX(k, Math.min(2, j + 1)), knuckleY(len, j + 1), 0, THICK[j], held);
	}

	private static boolean hits(float[] m, double ax, double ay, double az, double bx, double by, double bz, double thick, double[][] held) {
		double[] a = resting(m, ax, ay, az), b = resting(m, bx, by, bz);
		for (double[] h : held) if (apart(a, b, h) < thick * HAND_SCALE + h[6]) return true;
		return false;
	}

	/** A point of the resting hand mesh, taken by a bone. */
	private static double[] resting(float[] m, double x, double y, double z) {
		return apply(m, new double[]{x * HAND_SCALE, L1 + L2 + y * HAND_SCALE, z * HAND_SCALE});
	}

	/** Shortest distance between the segment a b and the one in the first six numbers of h. */
	static double apart(double[] a, double[] b, double[] h) {
		double[] u = new double[3], v = new double[3], w = new double[3];
		double uu = 0, uv = 0, vv = 0, uw = 0, vw = 0;
		for (int i = 0; i < 3; i++) {
			u[i] = b[i] - a[i]; v[i] = h[3 + i] - h[i]; w[i] = a[i] - h[i];
			uu += u[i] * u[i]; uv += u[i] * v[i]; vv += v[i] * v[i]; uw += u[i] * w[i]; vw += v[i] * w[i];
		}
		double det = uu * vv - uv * uv, s = det > 1e-12 ? unit(( uv * vw - vv * uw) / det) : 0;
		double t = vv > 1e-12 ? unit((uv * s + vw) / vv) : 0;
		s = uu > 1e-12 ? unit((uv * t - uw) / uu) : 0;
		double d = 0;
		for (int i = 0; i < 3; i++) { double q = w[i] + s * u[i] - t * v[i]; d += q * q; }
		return Math.sqrt(d);
	}

	private static double unit(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }

	private static double smooth(double v) { v = unit(v); return v * v * (3 - 2 * v); }

	/** The loose hand closed round a body. Capsules are in the space {@link #looseHand} draws in, wrist at the origin. */
	public static float[][] heldHand(double time, float grip, double hold, double[][] held) {
		float[][] out = new float[ARM_BONES][];
		float[] hand = translate(0, -(L1 + L2), 0);
		out[UPPER] = out[FORE] = hand;
		fingers(out, hand, .10 + 1.35 * grip, 0, time * 2 * Math.PI, 1 - .7 * grip, 0, hold, held);
		return out;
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

	/**
	 * An arm given up cracks until .35, then burns from the fingertips up and ends in a torn stump.
	 *
	 * @return how far along the arm, from the shoulder, it is still there
	 */
	public static double left(float offer) {
		return offer <= .35f ? 99 : 10.5 + (STUMP - 10.5) * Math.min(1, (offer - .35) / .65);
	}

	/** Where such an arm is burning, or its palm while it is whole, in units of the body. */
	public double[] burning(int arm, float offer) {
		double y = left(offer);
		if (y > L1 + L2 + .50 * HAND_SCALE) return palm(arm);
		return apply(arms[arm][y < L1 ? UPPER : y < L1 + L2 ? FORE : HAND], new double[]{0, y, 0});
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

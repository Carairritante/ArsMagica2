package am2.client.guardian;

import net.minecraft.client.renderer.Tessellator;

/** Shapes of the Life Guardian, every one a handful of quads: its seal, feathers, petals and hearts. No texture is used. */
final class LifeDraw {
	/** Its gold, the red of its second phase, the green of its seals, and milk. */
	static final float[] GOLD = {1.00F, 0.80F, 0.32F}, ROSE = {1.00F, 0.24F, 0.42F}, LEAF = {0.34F, 1.00F, 0.46F}, PALE = {1.00F, 0.96F, 0.84F}, INK = {0.13F, 0.07F, 0.03F};
	static final double[] X = {1, 0, 0}, Z = {0, 0, 1};

	private LifeDraw(){}

	private static void put(Tessellator t, double[] m, double[] a, double[] b, double p, double q){
		t.addVertex(m[0] + a[0] * p + b[0] * q, m[1] + a[1] * p + b[1] * q, m[2] + a[2] * p + b[2] * q);
	}

	/** A bar from one point of a plane to another. */
	private static void bar(Tessellator t, double[] m, double[] a, double[] b, double x0, double y0, double x1, double y1, double half){
		double dx = x1 - x0, dy = y1 - y0, l = Math.max(1.0E-6D, Math.hypot(dx, dy)), nx = -dy / l * half, ny = dx / l * half;
		put(t, m, a, b, x0 - nx, y0 - ny);
		put(t, m, a, b, x1 - nx, y1 - ny);
		put(t, m, a, b, x1 + nx, y1 + ny);
		put(t, m, a, b, x0 + nx, y0 + ny);
	}

	private static void circle(Tessellator t, double[] m, double[] a, double[] b, double x, double y, double r, double half, int n){
		for (int i = 0; i < n; i++){
			double p = Math.PI * 2 * i / n, q = Math.PI * 2 * (i + 1) / n;
			put(t, m, a, b, x + Math.cos(p) * (r - half), y + Math.sin(p) * (r - half));
			put(t, m, a, b, x + Math.cos(p) * (r + half), y + Math.sin(p) * (r + half));
			put(t, m, a, b, x + Math.cos(q) * (r + half), y + Math.sin(q) * (r + half));
			put(t, m, a, b, x + Math.cos(q) * (r - half), y + Math.sin(q) * (r - half));
		}
	}

	/**
	 * The seal that has always turned around it: a ring, four small ones joined by lines, and a rune in a lozenge in a
	 * square. m is its middle, a and b its plane. Inside a batch of quads, in the colour that is set.
	 */
	static void seal(Tessellator t, double[] m, double[] a, double[] b, double size, double turn, double thick){
		if (size <= 0.02D) return;
		double c = Math.cos(turn), s = Math.sin(turn), w = size * thick;
		double[] u = {a[0] * c + b[0] * s, a[1] * c + b[1] * s, a[2] * c + b[2] * s}, v = {b[0] * c - a[0] * s, b[1] * c - a[1] * s, b[2] * c - a[2] * s};
		circle(t, m, u, v, 0, 0, size, w * 1.7D, size > 3 ? 72 : 36);
		double r = size * 0.76D, small = size * 0.16D, q = size * 0.38D;
		for (int i = 0; i < 4; i++){
			double x = i == 0 ? r : i == 2 ? -r : 0, y = i == 1 ? r : i == 3 ? -r : 0, nx = -y, ny = x;
			circle(t, m, u, v, x, y, small, w * 0.8D, 14);
			double k = small / (r * Math.sqrt(2));
			bar(t, m, u, v, x + (nx - x) * k, y + (ny - y) * k, nx + (x - nx) * k, ny + (y - ny) * k, w * 0.7D);
			double sx = i == 0 || i == 3 ? q : -q, sy = i < 2 ? q : -q, ex = -sy, ey = sx;
			bar(t, m, u, v, sx, sy, ex, ey, w * 0.8D);
			// the lozenge joins the middles of the square's sides
			bar(t, m, u, v, (sx + ex) / 2, (sy + ey) / 2, (ex - ey) / 2, (ey + ex) / 2, w * 0.7D);
			// a mark in each small ring
			bar(t, m, u, v, x - small * 0.45D, y, x + small * 0.45D, y, w * 0.6D);
			bar(t, m, u, v, x, y - small * 0.45D, x, y + small * 0.45D, w * 0.6D);
		}
		bar(t, m, u, v, 0, -q * 0.55D, 0, q * 0.55D, w * 0.8D);
		bar(t, m, u, v, 0, q * 0.55D, q * 0.3D, q * 0.15D, w * 0.7D);
		bar(t, m, u, v, 0, -q * 0.55D, -q * 0.3D, -q * 0.15D, w * 0.7D);
	}

	/** A seal as light, in a batch of its own: a soft wide stroke under a thin bright one. */
	static void glow(Tessellator t, double[] m, double[] a, double[] b, double size, double turn, float[] tint, double alpha){
		if (alpha <= 0.01D || size <= 0.02D) return;
		t.startDrawingQuads();
		GuardianDraw.colour(t, tint, 0, 0.30D * alpha);
		seal(t, m, a, b, size, turn, 0.034D);
		GuardianDraw.colour(t, tint, 0.45D, alpha);
		seal(t, m, a, b, size, turn, 0.013D);
		t.draw();
	}

	private static final double[][] FEATHER = {{0, 0.35D}, {0.22D, 0.85D}, {0.62D, 1.0D}, {0.86D, 0.72D}, {1, 0}}, PETAL = {{0, 0.10D}, {0.35D, 0.75D}, {0.65D, 1.0D}, {0.88D, 0.62D}, {1, 0}};

	/** A leaf with a point: root, the way it grows, its width across, and the two colours at its root and its tip. */
	private static void leaf(Tessellator t, double[][] shape, double[] root, double[] way, double[] side, double length, double half, float[] from, float[] to, double shadow, double alpha, double curl, double[] up){
		for (int i = 1; i < shape.length; i++) for (int s = -1; s <= 1; s += 2){
			double k0 = shape[i - 1][0], k1 = shape[i][0], w0 = shape[i - 1][1] * half * s, w1 = shape[i][1] * half * s, dark = s < 0 ? 1.0D : 1.0D - shadow;
			double[] a = spot(root, way, side, length * k0, 0, curl * k0 * k0, up), b = spot(root, way, side, length * k0, w0, curl * k0 * k0, up), c = spot(root, way, side, length * k1, w1, curl * k1 * k1, up), d = spot(root, way, side, length * k1, 0, curl * k1 * k1, up);
			tone(t, from, to, k0, dark, alpha);
			t.addVertex(a[0], a[1], a[2]);
			t.addVertex(b[0], b[1], b[2]);
			tone(t, from, to, k1, dark, alpha);
			t.addVertex(c[0], c[1], c[2]);
			t.addVertex(d[0], d[1], d[2]);
		}
	}

	private static void tone(Tessellator t, float[] from, float[] to, double k, double dark, double alpha){
		double e = k * k;
		t.setColorRGBA_F((float)((from[0] + (to[0] - from[0]) * e) * dark), (float)((from[1] + (to[1] - from[1]) * e) * dark), (float)((from[2] + (to[2] - from[2]) * e) * dark), (float)GuardianShapes.clamp(alpha));
	}

	private static double[] spot(double[] root, double[] way, double[] side, double along, double across, double lift, double[] up){
		double u = up == null ? 0 : lift;
		return new double[]{root[0] + way[0] * along + side[0] * across + (up == null ? 0 : up[0] * u), root[1] + way[1] * along + side[1] * across + (up == null ? 0 : up[1] * u), root[2] + way[2] * along + side[2] * across + (up == null ? 0 : up[2] * u)};
	}

	static void feather(Tessellator t, double[] root, double[] way, double[] side, double length, double half, float[] from, float[] to, double alpha){
		leaf(t, FEATHER, root, way, side, length, half, from, to, 0.13D, alpha, 0, null);
	}

	/** A great feather seen near: a shaft with barbs on both sides, each a feather, with ink around them. */
	static void plume(Tessellator t, double[] root, double[] way, double[] side, double length, double half, float[] from, float[] to){
		int n = 20;
		double[] over = GuardianShapes.cross(way, side);
		for (int pass = 0; pass < 2; pass++) for (int i = 0; i < n; i++) for (int s = -1; s <= 1; s += 2){
			double k = (i + 0.5D) / n, wide = half * Math.min(1, 0.45D + 2.2D * k) * Math.sqrt(Math.max(0.05D, 1 - Math.pow(k, 5))), lean = GuardianShapes.lerp(1.0D, 0.35D, k), ink = pass == 0 ? 0.05D * half / 0.4D : 0, z = (i % 2 == 0 ? 0.012D : -0.012D) + (pass == 0 ? 0 : 0.02D);
			// a gap here and there, as in any feather that has been used
			if (i == (s < 0 ? 7 : 12)) wide *= 0.6D;
			double c = Math.cos(lean), d = Math.sin(lean) * s;
			double[] barb = {way[0] * c + side[0] * d, way[1] * c + side[1] * d, way[2] * c + side[2] * d}, across = {side[0] * c - way[0] * d, side[1] * c - way[1] * d, side[2] * c - way[2] * d};
			double along = length * k * 0.9D;
			double[] at = {root[0] + way[0] * along + over[0] * z, root[1] + way[1] * along + over[1] * z, root[2] + way[2] * along + over[2] * z};
			float[] tone = GuardianDraw.mix(from, to, k * k);
			leaf(t, FEATHER, at, barb, across, wide * 1.35D + ink * 2, length * 0.055D + ink, pass == 0 ? INK : tone, pass == 0 ? INK : GuardianDraw.mix(tone, to, 0.6D), 0.13D, 1, 0, null);
		}
		t.setColorOpaque_F(from[0], from[1], from[2]);
		GuardianDraw.line(t, root, new double[]{root[0] + way[0] * length, root[1] + way[1] * length, root[2] + way[2] * length}, half * 0.10D, half * 0.02D);
	}

	/** up is where its tip curls to, by so many blocks. */
	static void petal(Tessellator t, double[] root, double[] way, double[] side, double length, double half, float[] from, float[] to, double alpha, double curl, double[] up){
		leaf(t, PETAL, root, way, side, length, half, from, to, 0.16D, alpha, curl, up);
	}

	/** An eye, facing the camera: ink around it, milk, a ring of colour and an upright pupil. Inside a batch of quads. */
	static void eye(Tessellator t, double[][] v, double[] m, double wide, double open, float[] iris){
		if (open <= 0.02D) return;
		double high = wide * 0.52D * open;
		lens(t, v, m, wide * 1.18D, high + wide * 0.13D, INK);
		double[] n = GuardianShapes.unit(new double[]{-m[0], -m[1], -m[2]});
		lens(t, v, nearer(m, n, 0.01D), wide, high, PALE);
		double r = Math.min(wide * 0.44D, high * 0.96D);
		disc(t, v, nearer(m, n, 0.02D), r, r, INK);
		disc(t, v, nearer(m, n, 0.03D), r * 0.86D, r * 0.86D, iris);
		disc(t, v, nearer(m, n, 0.04D), r * 0.20D, r * 0.74D, INK);
		double[] glint = nearer(m, n, 0.05D);
		for (int i = 0; i < 3; i++) glint[i] += (v[0][i] * -0.34D + v[1][i] * 0.36D) * r;
		disc(t, v, glint, r * 0.18D, r * 0.18D, GuardianDraw.WHITE);
	}

	private static double[] nearer(double[] m, double[] n, double by){
		return new double[]{m[0] + n[0] * by, m[1] + n[1] * by, m[2] + n[2] * by};
	}

	private static void lens(Tessellator t, double[][] v, double[] m, double wide, double high, float[] c){
		t.setColorOpaque_F(c[0], c[1], c[2]);
		int n = 12;
		for (int i = 0; i < n; i++){
			double a = -1 + 2.0D * i / n, b = -1 + 2.0D * (i + 1) / n, p = high * (1 - a * a), q = high * (1 - b * b);
			put(t, m, v[0], v[1], a * wide, -p);
			put(t, m, v[0], v[1], b * wide, -q);
			put(t, m, v[0], v[1], b * wide, q);
			put(t, m, v[0], v[1], a * wide, p);
		}
	}

	private static void disc(Tessellator t, double[][] v, double[] m, double w, double h, float[] c){
		t.setColorOpaque_F(c[0], c[1], c[2]);
		int n = 12;
		for (int i = 0; i < n; i++){
			double a = Math.cos(Math.PI * i / n), b = Math.cos(Math.PI * (i + 1) / n), p = Math.sin(Math.PI * i / n), q = Math.sin(Math.PI * (i + 1) / n);
			put(t, m, v[0], v[1], a * w, -p * h);
			put(t, m, v[0], v[1], b * w, -q * h);
			put(t, m, v[0], v[1], b * w, q * h);
			put(t, m, v[0], v[1], a * w, p * h);
		}
	}

	/** A heart facing the camera, as an outline this thick. Inside a batch of quads. */
	static void heart(Tessellator t, double[][] v, double[] m, double size, double thick){
		int n = 28;
		double[] before = null;
		for (int i = 0; i <= n; i++){
			double a = Math.PI * 2 * i / n, s = Math.sin(a), x = s * s * s, y = (13 * Math.cos(a) - 5 * Math.cos(2 * a) - 2 * Math.cos(3 * a) - Math.cos(4 * a)) / 16.0D;
			double[] now = {x * size, y * size};
			if (before != null) bar(t, m, v[0], v[1], before[0], before[1], now[0], now[1], thick);
			before = now;
		}
	}

	/** A thread between two points that hangs, waves and is wound around itself. Inside a batch of quads. */
	static void thread(Tessellator t, double[] a, double[] b, double time, double wave, double half, float[] tint, double white, double alpha, int strands){
		double[] d = GuardianShapes.unit(new double[]{b[0] - a[0], b[1] - a[1], b[2] - a[2]});
		double[] side = Math.abs(d[1]) > 0.98D ? X : GuardianShapes.unit(new double[]{-d[2], 0, d[0]}), up = GuardianShapes.unit(GuardianShapes.cross(side, d));
		double length = Math.sqrt(Math.pow(b[0] - a[0], 2) + Math.pow(b[1] - a[1], 2) + Math.pow(b[2] - a[2], 2));
		int n = 26;
		for (int s = 0; s < strands; s++){
			double[] before = null;
			for (int i = 0; i <= n; i++){
				double[] now = along(a, b, side, up, i / (double)n, time, wave, length, s * Math.PI * 2 / strands);
				GuardianDraw.colour(t, tint, white, alpha);
				if (before != null) GuardianDraw.line(t, before, now, half, half);
				before = now;
			}
		}
	}

	/** Where the middle of a thread is, k from 0 to 1: for what runs along it. */
	static double[] on(double[] a, double[] b, double k, double time, double wave){
		double[] d = {b[0] - a[0], b[1] - a[1], b[2] - a[2]}, u = GuardianShapes.unit(d);
		double[] side = Math.abs(u[1]) > 0.98D ? X : GuardianShapes.unit(new double[]{-u[2], 0, u[0]}), up = GuardianShapes.unit(GuardianShapes.cross(side, u));
		double length = Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]), bow = Math.sin(Math.PI * k), sag = 0.10D * length * bow + wave * bow * Math.sin(k * 7 - time * 3);
		return new double[]{a[0] + d[0] * k + up[0] * sag, a[1] + d[1] * k + up[1] * sag, a[2] + d[2] * k + up[2] * sag};
	}

	/** Where a thread is, k from 0 to 1. */
	static double[] along(double[] a, double[] b, double[] side, double[] up, double k, double time, double wave, double length, double phase){
		double bow = Math.sin(Math.PI * k), turn = k * length * 1.7D - time * 5 + phase, sag = 0.10D * length * bow + wave * bow * Math.sin(k * 7 - time * 3);
		double p = Math.cos(turn) * 0.09D * bow, q = Math.sin(turn) * 0.09D * bow + sag;
		return new double[]{a[0] + (b[0] - a[0]) * k + side[0] * p + up[0] * q, a[1] + (b[1] - a[1]) * k + side[1] * p + up[1] * q, a[2] + (b[2] - a[2]) * k + side[2] * p + up[2] * q};
	}
}

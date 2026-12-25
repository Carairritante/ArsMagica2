package am2.client.guardian;

/** Curves and turns behind the pictures of the Guardians, with nothing of the game in them so they can be tested. */
final class GuardianShapes {
	private GuardianShapes(){}

	static double clamp(double value){
		return Double.isNaN(value) ? 0.0D : Math.max(0.0D, Math.min(1.0D, value));
	}

	static double lerp(double a, double b, double t){
		return a + (b - a) * t;
	}

	/** Fast, then slow. */
	static double easeOut(double t){
		double left = 1.0D - clamp(t);
		return 1.0D - left * left * left;
	}

	/** Slow, then fast. */
	static double easeIn(double t){
		double c = clamp(t);
		return c * c * c;
	}

	static double smooth(double t){
		double c = clamp(t);
		return c * c * (3.0D - 2.0D * c);
	}

	/** Fast, a little too far, and back: how things move in anime. */
	static double overshoot(double t){
		double left = clamp(t) - 1.0D;
		return 1.0D + 2.7D * left * left * left + 1.7D * left * left;
	}

	/** Up in the first part, still, and down in the last part. In and out are shares of the whole. */
	static double hold(double t, double in, double out){
		if (t <= 0 || t >= 1) return 0.0D;
		return t < in ? overshoot(t / in) : t > 1.0D - out ? 1.0D - smooth((t - 1.0D + out) / out) : 1.0D;
	}

	/** Always the same number, 0..1, for the same three. */
	static double hash(long seed, int a, int b){
		long h = seed * 0x9E3779B97F4A7C15L + a * 0xC2B2AE3D27D4EB4FL + b * 0x165667B19E3779F9L;
		h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
		h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
		return ((h ^ h >>> 31) >>> 11) / (double)(1L << 53);
	}

	static double[] cross(double[] a, double[] b){
		return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
	}

	static double[] unit(double[] v){
		double length = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
		return length < 1.0E-9D ? new double[]{0, 1, 0} : new double[]{v[0] / length, v[1] / length, v[2] / length};
	}

	// ---------------------------------------------------------------- a turn and a move, as three rows of four

	static double[] at(double x, double y, double z){
		return new double[]{1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z};
	}

	static double[] times(double[] a, double[] b){
		double[] out = new double[12];
		for (int r = 0; r < 12; r += 4)
			for (int c = 0; c < 4; c++) out[r + c] = a[r] * b[c] + a[r + 1] * b[4 + c] + a[r + 2] * b[8 + c] + (c == 3 ? a[r + 3] : 0);
		return out;
	}

	static double[] moved(double[] m, double x, double y, double z){
		return times(m, at(x, y, z));
	}

	static double[] scaled(double[] m, double s){
		double[] out = m.clone();
		for (int i = 0; i < 12; i++) if (i % 4 != 3) out[i] *= s;
		return out;
	}

	/** Turned by degrees around an axis: 0 is x, 1 is y, 2 is z. */
	static double[] turned(double[] m, int axis, double degrees){
		if (degrees == 0) return m;
		double a = Math.toRadians(degrees), c = Math.cos(a), s = Math.sin(a);
		double[] r = axis == 0 ? new double[]{1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0} : axis == 1 ? new double[]{c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0} : new double[]{c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0};
		return times(m, r);
	}

	static double[] apply(double[] m, double x, double y, double z){
		return new double[]{m[0] * x + m[1] * y + m[2] * z + m[3], m[4] * x + m[5] * y + m[6] * z + m[7], m[8] * x + m[9] * y + m[10] * z + m[11]};
	}
}

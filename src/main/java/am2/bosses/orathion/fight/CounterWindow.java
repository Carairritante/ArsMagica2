package am2.bosses.orathion.fight;

/** Server timing and the upper bits of Orathion's existing fight watcher. */
public final class CounterWindow {
	static final int SOLO = 44, GROUP = 32, LONG = 120;
	private static final int MASK = 127;
	private static final double HALF = 6.5; // REST has a square 13-block footprint.

	private static final int[][] SIDES = {{0,-1}, {1,0}, {0,1}, {-1,0}, {1,-1}, {1,1}, {-1,1}, {-1,-1}};

	private CounterWindow() {}

	static int fall(int span) { return span == LONG ? 16 : 8; }

	static int pack(int left, int span, boolean present, boolean ready) {
		if (left <= 0 || span <= 0 || span > MASK) return 0;
		return 1 << 8 | Math.min(span, left) << 13 | span << 20
				| (present ? 1 << 27 : 0) | (present && ready ? 1 << 28 : 0);
	}

	public static int left(int state) { return state >>> 13 & MASK; }
	public static int span(int state) { return state >>> 20 & MASK; }
	public static boolean present(int state) { return (state & 1 << 27) != 0; }
	public static boolean ready(int state) { return (state & 1 << 28) != 0; }
	public static double fraction(int state) {
		return Math.min(1D, (double)left(state) / Math.max(1, span(state)));
	}

	/** Sample the four faces, then the corners, keeping the entire target on the disc.
	 * Coordinates are relative to the centre. Prefer a two-block gap near a player.
	 * The hand never follows anyone after this decision. */
	static double[] landing(double[][] players, double radius) {
		double best = Double.POSITIVE_INFINITY;
		double[] at = null;
		for (double[] p : players) {
			for (int i = 0; i < SIDES.length; i++) {
				double offset = HALF + (i < 4 ? 2 : Math.sqrt(2));
				double x = p[0] + offset * SIDES[i][0];
				double z = p[1] + offset * SIDES[i][1];
				double far = Math.hypot(Math.abs(x) + HALF, Math.abs(z) + HALF);
				if (far > radius) {
					// Project the furthest corner inward along the radial direction.
					double d = Math.hypot(x, z);
					if (d == 0) continue;
					double b = HALF * (Math.abs(x) + Math.abs(z)) / d;
					double scale = (Math.sqrt(b * b + radius * radius - 2 * HALF * HALF) - b) / d;
					x *= scale;
					z *= scale;
				}
				double score = i * .001;
				for (double[] q : players) {
					double u = Math.abs(q[0] - x) - HALF, v = Math.abs(q[1] - z) - HALF;
					double gap = Math.hypot(Math.max(0, u), Math.max(0, v));
					if (gap < .6) score += 100 + Math.max(0, -Math.max(u, v));
					if (p == q) score += Math.abs(gap - 2);
					else if (gap < 3) score -= .12;
				}
				if (score < best) {
					best = score;
					at = new double[]{x, z};
				}
			}
		}
		return at;
	}
}

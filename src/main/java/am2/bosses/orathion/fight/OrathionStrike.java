package am2.bosses.orathion.fight;

/** Visual samples in blocks relative to the limb. t = 0 is the end of its warning. */
public final class OrathionStrike {
	private OrathionStrike() {}

	// During the warning the sweep hand is already visible at the edge of the disc.
	static final int SWEEP_LEAD = 14;
	static final double SWEEP_EDGE = 62;

	private static double rise(double t, double start, double end) {
		return OrathionRules.smooth((t - start) / (end - start));
	}

	private static double settle(double t) {
		// Keep the contact pose for three ticks, then let the wrist bounce and settle.
		return rise(t, 3, 6) * (1 - rise(t, 6, 12));
	}

	static double[] fist(double t, double leave) {
		double turn = 1 - rise(t, -9, 0), curl = rise(t, -9, -1);
		double cock = rise(t, -12, -6) * (1 - rise(t, -6, 0));
		double breath = rise(t, 12, 22) * Math.sin((t - 12) * .19);
		double y = 15.5 + OrathionRules.drop(t, 0) + .86 * settle(t) + 80 * leave;
		return new double[]{0, y, 0, 180 - 9 * turn - 10 * cock + 4 * settle(t), 12 * turn + 7 * cock - 5 * settle(t) + .7 * breath,
				.44 + .56 * curl - .035 * Math.abs(breath) - .48 * leave};
	}

	static double[] passage(double t, double leave) {
		// Start below the disc during the lock. The wrist reaches the surface on the damage tick.
		double up = rise(t, -6, 0), close = rise(t, 4, 15);
		return new double[]{0, -34 * (1 - up) + 1.35 * settle(t) - 40 * leave, 0,
				-15 * (1 - up) + 6 * settle(t), 14 * (1 - up) - 5 * settle(t) - 4 * close,
				(.9 * close + .08 * rise(t, 16, 24) * Math.sin(t * .23)) * (1 - leave)};
	}

	static double[] grasp(double t, double leave, double freed) {
		double grip = rise(t, 0, 7) * (1 - freed) * (1 - leave);
		double strain = rise(t, 8, 16) * Math.sin((t - 8) * .27) * grip;
		return new double[]{0, 23 + OrathionRules.drop(t, 0) + 70 * leave + .28 * strain,
				-3, 180 + 6 * (1 - rise(t, -9, 0)), -8 * (1 - rise(t, -9, 0)) + 2 * strain,
				.25 + .75 * grip - .04 * Math.abs(strain)};
	}

	/** One atomic watcher value per target. Low byte counts quarters, including repeated elements. */
	static int gauge(int goal, double earned) {
		if (goal <= 0) return 0;
		int quarters = (int)Math.round(Math.max(0, Math.min(goal, earned)) * 4);
		return (goal << 8) | quarters;
	}

	public static int goal(int gauge) { return gauge <= 0 ? 0 : gauge >>> 8; }
	public static double earned(int gauge) { return gauge <= 0 ? 0 : (gauge & 255) * .25; }
}

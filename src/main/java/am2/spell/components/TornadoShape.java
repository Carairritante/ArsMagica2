package am2.spell.components;

/**
 * The size and the timing of the Tornado, for the server and for the drawing.
 *
 * One radius says how far it hurts. What is seen (height, cloud) and how high it carries its victims
 * are separate measures, so that a bigger storm does not change the balance by accident.
 */
public final class TornadoShape {
	/** Ticks of the end: no more pull or damage, the rope thins, breaks and lets the debris fall. */
	public static final int COLLAPSE = 44;
	/** The part of the formation in which only clouds and wind are seen. */
	public static final double CLOUDS = 0.34;

	private static final int[] FORMATION = {60, 80, 100, 130, 160};
	private static final double[] HEIGHT = {60, 95, 150, 245, 375};
	private static final int[] ATTEMPTS = {62, 86, 112, 140, 165}, BUDGET = {40, 66, 110, 175, 260};
	/** The widest a storm may be, with everything that makes it grow. */
	public static final float WIDEST = 90.0f;

	private TornadoShape() {}

	private static int index(int tier) { return Math.max(0, Math.min(4, tier - 1)); }

	/** Ticks from the cast to the touchdown. They are not taken from the duration of the spell. */
	public static int formationTicks(int tier) { return FORMATION[index(tier)]; }

	/** Height of the cloud over the ground; a storm smaller than its category is lower too. */
	public static double height(double tier, double radius) {
		double t = Math.max(1, Math.min(5, tier)) - 1;
		int a = Math.min(3, (int) t);
		double k = t - a, table = HEIGHT[a] + (HEIGHT[a + 1] - HEIGHT[a]) * k;
		double least = Tornado.getTierMinRadius(a + 1) + (Tornado.getTierMinRadius(a + 2) - Tornado.getTierMinRadius(a + 1)) * k;
		return radius < least ? table * Math.max(0.2, radius / least) : table + (radius - least) * 1.2;
	}

	/** How high it carries its victims before throwing them. */
	public static double liftHeight(int tier, double radius) { return 26.0 + tier * 7.5 + radius; }

	public static double cloudRadius(double radius) { return 22.0 + radius * 3.3; }

	/** How far from the centre the wind still pulls. */
	public static double pullRadius(int tier, double radius) { return radius * 1.38 + 4.0 * (tier - 1); }

	/** Columns it looks at, and blocks it may change, in each cycle of 2 ticks. */
	public static int attempts(int tier) { return ATTEMPTS[index(tier)]; }

	public static int budget(int tier) { return BUDGET[index(tier)]; }

	/** Casts of one owner this near to each other feed the same storm. */
	public static double mergeRange(double radius) { return Math.max(14.0, radius * 0.6); }

	/** 0 to 1 over the formation, 1 from the touchdown on. */
	public static double formed(int age, int formation) {
		return formation <= 0 ? 1 : Math.max(0, Math.min(1, age / (double) formation));
	}

	/** Strength of the wind: a breeze under the first clouds, 0.45 as the rope comes down, whole at the touchdown. */
	public static double wind(double formed) {
		if (formed >= 1) return 1;
		return formed <= CLOUDS ? 0 : 0.45 * (formed - CLOUDS) / (1 - CLOUDS);
	}

	/** Layers a crater may have at that distance: a bowl, not a shaft. */
	public static int craterDepth(int tier, double distance, double radius) {
		double k = Math.max(0, Math.min(1, distance / Math.max(1, radius)));
		return 2 + (int) Math.round((2 + tier * 3.4) * (1 - k * k));
	}

	/** Blocks it must tear up to rise one category over the one it was cast with: some 5 s on open ground. */
	public static int hunger(int tier) { return 400 + 2200 * tier; }

	public static double smooth(double x) {
		double k = Math.max(0, Math.min(1, x));
		return k * k * (3 - 2 * k);
	}
}

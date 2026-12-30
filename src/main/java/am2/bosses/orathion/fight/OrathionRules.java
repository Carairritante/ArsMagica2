package am2.bosses.orathion.fight;

import am2.bosses.earth.EarthRules;

/** The numbers of the fight against Orathion, apart from the game so they can be tested alone. */
public final class OrathionRules {
	/** His health for one player, and how much more for each other one. */
	public static final double LIFE = 10000D, PER_PLAYER = .7D;
	/** No blow takes more than this. */
	public static final double BLOW_CAP = 100D;
	/** What gets through while he is on guard, and while a Guardian of his still stands. */
	public static final double GUARDED = .35D, WARDED = .5D;
	/** Ticks before the same player can hurt him again. */
	public static final int HURT_PAUSE = 10;
	/** What he loses when one of his Guardians falls, and when a Golden spell of his is answered. */
	public static final double ECHO_PRICE = 200D, ANSWER_PRICE = 300D;

	/** Shares of his health where each part of the fight ends; the last one is where he reaches for the planet. */
	private static final double[] ENDS = {.70D, .30D, .05D};
	/** Below this he calls all ten at once. */
	public static final double LAST_CALL = .15D;

	/** Health of a called Guardian by orb (blue, green, red), and of each one of the last call. */
	private static final double[] ECHO_LIFE = {42D, 56D, 70D};
	public static final double LAST_ECHO_LIFE = 21D;

	/** Shares of a player's health that his blows take, whatever the armour. */
	public static final double FIST = .35D, WAVE = .20D, SWEEP = .30D, PLANET = .30D, GAZE = .09D, STORM = .10D, CUT = .60D, CUTS = .40D,
			SWORDS = .08D, GIANT = .60D, GRASP = .55D, PASSAGE = .45D, FULL_STOP = .90D;

	public static final double FIST_RADIUS = 11D, WAVE_REACH = 30D, SWEEP_HALF = 12D, PLANET_RADIUS = 7.5D, GAZE_RADIUS = 3.2D, CUT_HALF = 2.6D, SHELTER_RADIUS = 7D, GRASP_RADIUS = 6D, PASSAGE_RADIUS = 9D;
	/** Blocks a tick that the place he looks at moves: slower than a running player. */
	public static final double GAZE_SPEED = .24D;
	/** Ticks ahead of a running player that he aims. Always well short of the warning: turning round or stopping is enough. */
	public static final double LEAD_FIST = 18D, LEAD_PLANET = 24D, LEAD_CUT = 16D;
	private static final double LEAD_MOST = 9D;

	/** How far ahead of someone who moves by this much each tick, never more than LEAD_MOST blocks. */
	static double[] lead(double dx, double dz, double ticks) {
		double far = Math.sqrt(dx * dx + dz * dz) * ticks, k = far > LEAD_MOST ? LEAD_MOST / far : 1D;
		return new double[]{dx * ticks * k, dz * ticks * k};
	}
	/** And his Tornado: a running player leaves it behind, a walking one does not. */
	public static final double STORM_SPEED = .24D;
	/** Blows on the rune that breaks a Law, and that scatter his Tornado or open his hand. */
	public static final int LAW_BLOWS = 5, STORM_BLOWS = 6, GRASP_BLOWS = 5;
	/** The black sphere closes at this much: a new element counts 1, one already used this little. */
	public static final double STOP_NEEDS = 5D, STOP_AGAIN = .25D;
	public static final int LAW_TICKS = 500;
	/** A fallen player gets up by themselves after this long, or sooner with a friend beside them. */
	public static final int FALLEN_TICKS = 800, HELP_TICKS = 60;
	public static final double HELP_RADIUS = 4D;

	private OrathionRules() {}

	public static double life(int players) {
		return LIFE * (1D + PER_PLAYER * Math.max(0, players - 1));
	}

	/** Convert encounter points to attribute units even if the pack clamps maxHealth. */
	static double healthUnits(double points, int players, double actualMax) {
		return points * actualMax / life(players);
	}

	/** Extra simultaneous targets only when enough mages can still respond. */
	static int volley(int standing) {
		return standing >= 11 ? 3 : standing >= 6 ? 2 : 1;
	}

	/** A simultaneous impact must leave a corridor between the two warning discs. */
	static boolean separate(double x, double z, double[] other) {
		return Math.hypot(x - other[0], z - other[1]) >= 2 * PLANET_RADIUS + 3;
	}

	/** The share of his health at which this part of the fight (1 to 3) ends. */
	public static double end(int phase) {
		return ENDS[Math.max(1, Math.min(3, phase)) - 1];
	}

	/** What a blow really takes. */
	public static double blow(double amount, boolean open, boolean warded) {
		if (!(amount > 0D)) return 0D;
		return Math.min(amount, BLOW_CAP) * (open ? 1D : GUARDED * (warded ? WARDED : 1D));
	}

	/** Health after losing some, held at the end of this part of the fight. */
	public static double after(double health, double lost, double most, int phase) {
		return Math.max(Math.min(health, most * end(phase)), health - lost);
	}

	/** The orb of each Guardian, in the order of OrathionEchoes: 0 blue, 1 green, 2 red. */
	public static double echoLife(int tier) {
		return ECHO_LIFE[Math.max(0, Math.min(2, tier))];
	}

	/** How far a place is from a line through (x, z) with the unit direction (dx, dz). */
	public static double fromLine(double px, double pz, double x, double z, double dx, double dz) {
		return Math.abs((px - x) * dz - (pz - z) * dx);
	}

	/** Whether the ring on the ground, the same the Earth Guardian makes, reaches a player this tick. */
	public static boolean waveMeets(double distance, int age) {
		double r = EarthRules.wave(age);
		return r <= WAVE_REACH && Math.abs(distance - r) < 1.1D;
	}

	/** Progress of closing the sphere with one more blow. */
	public static double closing(boolean newElement) {
		return newElement ? 1D : STOP_AGAIN;
	}

	/** How high his hand is above where it lands, falling in the last ticks of the warning. */
	public static double drop(double age, double warn) {
		double k = Math.max(0D, Math.min(1D, (warn - age) / 9D));
		return 95D * k * k;
	}

	public static double smooth(double k) {
		k = Math.max(0D, Math.min(1D, k));
		return k * k * (3D - 2D * k);
	}
}

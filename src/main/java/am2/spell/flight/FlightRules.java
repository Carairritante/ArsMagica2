package am2.spell.flight;

/**
 * Plain arithmetic of the toggled Flight spell, kept free of Minecraft classes so it can be
 * unit tested: how long a full mana bar lasts, how much each payment takes and how far the
 * speed limiter lets a player move in one tick.
 */
public final class FlightRules {
	public static final int MAX_LEVEL = 99;
	/** Mana is taken every this many ticks while flying (each change marks a sync). */
	public static final int PAY_INTERVAL = 10;
	/** Ticks of movement the speed limiter averages over (about one second). */
	public static final int WINDOW = 20;
	/** A single-tick jump longer than this is a teleport and is left alone. */
	public static final double TELEPORT_JUMP = 8.0D;
	/** Turning on is refused below this share of the bar. */
	public static final float MIN_SHARE_TO_START = 0.05F;

	private FlightRules() {}

	/** Seconds a full bar lasts in the air: from {@code min} at level 0 to {@code max} at level 99. */
	public static double fullBarSeconds(int magicLevel, double min, double max){
		if (max < min) max = min;
		int level = Math.max(0, Math.min(MAX_LEVEL, magicLevel));
		return min + (max - min) * (level / (double)MAX_LEVEL);
	}

	/** Mana taken from the bar every {@code intervalTicks} ticks of flight. */
	public static float payment(float maxMana, double fullBarSeconds, int intervalTicks){
		if (maxMana <= 0 || fullBarSeconds <= 0) return 0;
		return (float)(maxMana / fullBarSeconds * (intervalTicks / 20.0D));
	}

	/**
	 * Largest displacement allowed this tick so the last {@link #WINDOW} ticks move no more than
	 * {@code capPerSecond}. {@code previous} holds the earlier ticks of the window.
	 */
	public static double allowedStep(double previous, double capPerSecond){
		return Math.max(0.0D, capPerSecond - previous);
	}

	/** Highest level of the Speed potion that still makes AM2 flight faster. */
	public static final int SPEED_LEVELS = 4;

	/**
	 * Flight speed relative to the configured one, by Speed level (0 without the potion): a little below it
	 * without Speed, above it from Speed II (III and IV: 8% and 14% faster).
	 */
	public static double speedFactor(int speedLevel){
		return 0.9D + 0.06D * Math.max(0, Math.min(SPEED_LEVELS, speedLevel));
	}

	/** Server check: distance covered over {@code seconds} of real time is above the tolerated cap. */
	public static boolean tooFast(double distance, double seconds, double capPerSecond, double tolerance){
		if (seconds <= 0.25D) return false;
		double limit = capPerSecond * tolerance * seconds + 1.0D;
		if (distance > capPerSecond * 6.0D * seconds + TELEPORT_JUMP) return false; // teleport, not speed
		return distance > limit;
	}
	/**
	 * Share of the vertical motion that really moves a flying player. Vanilla moves all of it; a patch in
	 * the Forbidden Series pack moves 60% of it, which kept climbs and dives slow. Learned from what
	 * happens (three ticks that agree): the flight asks for velocity / share and the player moves the
	 * velocity.
	 */
	static final class VerticalShare {
		static final int AGREE = 3;
		static final double TOLERANCE = 0.03D;
		private double share = 1.0D, candidate = 1.0D;
		private int streak;

		double get(){ return share; }

		/**
		 * @param asked vertical motion the move started with, blocks per tick
		 * @param moved what the player moved vertically in that tick
		 */
		void sample(double asked, double moved){
			if (Math.abs(asked) < 0.1D) return;
			double ratio = moved / asked;
			if (ratio < 0.4D || ratio > 1.0D + TOLERANCE) return; // blocked, bounced or pushed: says nothing
			if (Math.abs(ratio - candidate) <= TOLERANCE){
				streak++;
			}else{
				candidate = ratio;
				streak = 1;
			}
			if (streak >= AGREE) share = Math.min(1.0D, candidate);
		}
	}

}

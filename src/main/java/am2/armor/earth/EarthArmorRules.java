package am2.armor.earth;

/** The numbers of the Earth Guardian's chestplate, with nothing of the game in them so they can be tested. */
public final class EarthArmorRules {
	/** Stone plates that float around the wearer: each one that breaks stops this much of a blow. */
	public static final int PLATES = 4;
	public static final float PLATE_STOPS = 0.6F;
	/** Weaker blows than this break none, so that fire and poison do not eat them. */
	public static final float PLATE_LEAST = 2.0F;
	/** Ticks for one to grow back. */
	public static final int REGROW = 100, REGROW_RAGE = 20;
	/** What a breaking plate does to whoever struck, up to this far. */
	public static final float SHARDS = 8.0F;
	public static final double SHARDS_REACH = 5.0D;

	/** Bare fists: the first two blows, and the third one, which shakes the ground around it. */
	public static final float PUNCH = 12.0F, METEOR = 26.0F, METEOR_WAVE = 14.0F;
	public static final double METEOR_RADIUS = 4.5D;
	/** Ticks to go on with the row of three. */
	public static final int COMBO = 50;

	/** The dive: looking down at least this far, from at least this high. */
	public static final float DIVE_PITCH = 50.0F, DIVE_HEIGHT = 3.0F;
	/** Blocks a tick gained each tick, and the most. */
	public static final double DIVE_PULL = 0.28D, DIVE_SPEED = 2.6D;
	private static final float DIVE_BASE = 12.0F, DIVE_EACH = 1.5F, DIVE_MOST = 60.0F;

	public static final double HEALTH = 20.0D;

	/** The heart of the mountain: a deadly blow does not kill, and for a while the rock is on fire. */
	public static final int RAGE = 200, HEART_REST = 2400;
	public static final float HEART_HEALTH = 0.5F, HEART_WAVE = 30.0F, RAGE_BLOWS = 1.5F, RAGE_TAKES = 0.5F;
	public static final double HEART_RADIUS = 7.0D;

	private EarthArmorRules(){}

	/** What gets through to the armour. plates is how many are left before the blow. */
	public static float taken(float amount, int plates, boolean rage){
		return amount * (breaks(amount, plates) ? 1.0F - PLATE_STOPS : 1.0F) * (rage ? RAGE_TAKES : 1.0F);
	}

	public static boolean breaks(float amount, int plates){
		return plates > 0 && amount >= PLATE_LEAST;
	}

	/** Which blow of the row this one is, 1 to 3. before is the last one, 0 when there was none. */
	public static int blow(int before, long ticksSince){
		return before <= 0 || before >= 3 || ticksSince < 0 || ticksSince > COMBO ? 1 : before + 1;
	}

	public static float punch(int blow, boolean rage){
		return (blow == 3 ? METEOR : PUNCH) * (rage ? RAGE_BLOWS : 1.0F);
	}

	public static boolean dives(boolean sneaking, float pitch, float fallen){
		return sneaking && pitch >= DIVE_PITCH && fallen >= DIVE_HEIGHT;
	}

	public static float dive(float fallen, boolean rage){
		return Math.min(DIVE_MOST, DIVE_BASE + DIVE_EACH * Math.max(0.0F, fallen - DIVE_HEIGHT)) * (rage ? RAGE_BLOWS : 1.0F);
	}

	public static double diveRadius(float fallen){
		return Math.min(9.0D, 4.5D + 0.15D * Math.max(0.0F, fallen - DIVE_HEIGHT));
	}

	/** How much of a wave is felt this far from its middle: all of it, down to half at its rim, nothing beyond. */
	public static float felt(double distance, double radius){
		return distance > radius ? 0.0F : (float)(1.0D - 0.5D * distance / radius);
	}

	/** How worn the item is after a blow: never more than this much at once, and never broken. */
	public static int worn(int before, int damage, int most){
		return Math.max(before, Math.min(most - 1, before + Math.min(200, 1 + 3 * Math.min(100, Math.max(0, damage)))));
	}

	/** Ticks left until a moment. One that is further away than it can be was written in another world, and is over. */
	public static int left(long until, long now, int most){
		return until <= now || until - now > most ? 0 : (int)(until - now);
	}
}

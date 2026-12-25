package am2.armor.fire;

/** The numbers of the Fire Guardian's helm: how its furnace heats up and cools down, and what the heat is worth. Nothing of the world. */
public final class FireHelmRules {
	public static final double MOST = 100.0D;
	/** Which fire burns in it: his, the blue one of his second life, and the white star right after the wearer was reborn. */
	public static final int RED = 0, BLUE = 1, STAR = 2;
	/** Blue from a full furnace on, until it has cooled to this. */
	public static final double BLUE_ENDS = 40.0D;

	/** What heats it: a blow that landed, a blow taken, fire drunk. */
	public static final double STRUCK = 6.0D, HURT = 7.0D, DRUNK = 10.0D;
	/** Ticks between two of each that count. */
	public static final int STRUCK_EVERY = 5, DRUNK_EVERY = 10;
	/** Ticks without any of it until it cools, and how fast each tick: at rest, blue, and with the head under water. */
	public static final int REST = 160;
	private static final double COOLS = 0.20D, COOLS_BLUE = 0.10D, COOLS_WET = 0.5D;

	/** What drinking fire gives back: health, and the part of all the mana. */
	public static final float DRINK_HEALTH = 1.0F, DRINK_MANA = 0.02F;

	/** Of the damage that is left after the armours: how much less when full, and as a star. */
	private static final double GUARD = 0.20D, STAR_GUARD = 0.60D;
	/** More damage when full: with everything, and with fire. Blue adds to both. */
	private static final double POWER = 0.40D, FIRE_POWER = 0.90D, BLUE_POWER = 0.25D;

	/** Whoever strikes the wearer from this near burns: damage by fire, and for how many seconds. */
	public static final double THORNS_REACH = 7.0D;
	private static final float[] THORNS = {4.0F, 8.0F, 12.0F};
	public static final int THORNS_BURN = 6;

	/** The breath: ticks until it burns, when it stops, how often it hurts, what it costs. */
	public static final int BREATH_FIRE = 8, BREATH_STOP = 52, BREATH_EVERY = 4;
	public static final double BREATH_COST = 35.0D;
	private static final double[] BREATH_LENGTH = {11.0D, 14.0D, 17.0D};
	private static final float[] BREATH_DAMAGE = {8.0F, 13.0F, 18.0F};
	private static final double BREATH_CONE = Math.cos(Math.toRadians(20.0D));
	/** The second tap of the sneak key must come within this many ticks of the first. */
	public static final int TAP = 7;

	/** Reborn: ticks until it can happen again, how long the star burns, and the blast. */
	public static final int REBORN_EVERY = 20 * 240, STAR_LASTS = 20 * 12;
	public static final double BLAST_REACH = 9.0D;
	private static final float BLAST = 40.0F;

	private FireHelmRules(){}

	public static double clamp(double heat){
		return Math.max(0.0D, Math.min(MOST, heat));
	}

	/** One tick later. idle: ticks since something heated it. */
	public static double cool(double heat, int hue, int idle, boolean wet){
		if (hue == STAR) return MOST;
		double by = wet ? COOLS_WET : 0.0D;
		if (hue == BLUE) by += COOLS_BLUE;
		if (idle > REST) by += COOLS;
		return clamp(heat - by);
	}

	/** Which fire burns now, given the one of a tick ago. */
	public static int hue(double heat, int before, int star){
		if (star > 0) return STAR;
		if (heat >= MOST) return BLUE;
		return before != RED && heat > BLUE_ENDS ? BLUE : RED;
	}

	/** What the wearer's damage is multiplied by. */
	public static float power(double heat, int hue, boolean fire){
		return (float)(1.0D + (fire ? FIRE_POWER : POWER) * clamp(heat) / MOST + (hue == RED ? 0.0D : BLUE_POWER));
	}

	/** What the damage the wearer takes is multiplied by. */
	public static float guard(double heat, int hue){
		return (float)(1.0D - (hue == STAR ? STAR_GUARD : GUARD * clamp(heat) / MOST));
	}

	public static float thorns(int hue){
		return THORNS[hue];
	}

	public static double breathLength(int hue){
		return BREATH_LENGTH[hue];
	}

	public static float breathDamage(int hue){
		return BREATH_DAMAGE[hue];
	}

	/** Whether the breath reaches a point. extra: half as wide as what stands there. */
	public static boolean breathed(double px, double py, double pz, double[] mouth, double[] dir, double length, double extra){
		double x = px - mouth[0], y = py - mouth[1], z = pz - mouth[2], far = Math.sqrt(x * x + y * y + z * z);
		if (far > length + extra) return false;
		return far < 1.2D + extra || (x * dir[0] + y * dir[1] + z * dir[2]) / far > BREATH_CONE;
	}

	/** The blast of whoever is reborn, half at its rim. */
	public static float blast(double distance){
		return distance > BLAST_REACH ? 0.0F : (float)(BLAST * (1.0D - 0.5D * distance / BLAST_REACH));
	}

	/** The health the wearer comes back with. */
	public static float reborn(float most){
		return Math.min(most, Math.max(10.0F, most * 0.5F));
	}
}

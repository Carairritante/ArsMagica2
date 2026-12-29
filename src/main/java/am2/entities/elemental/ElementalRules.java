package am2.entities.elemental;

/** The numbers of the four elementals, with nothing of the game in them so they can be tested. */
public enum ElementalRules{
	EARTH(3.4F, 1.9F, 120, 16, 0.24D, 1.0D, 12, 16, 13),
	FIRE(3.4F, 1.6F, 90, 8, 0.28D, 0.6D, 10, 14, 6),
	WATER(3.3F, 1.7F, 90, 8, 0.27D, 0.6D, 9, 12, 11),
	MANA(3.5F, 1.6F, 100, 12, 0.25D, 0.8D, 8, 14, 7);

	/** What an elemental can be doing. */
	public static final int IDLE = 0, STRIKE = 1, BURST = 2, CAST = 3;
	/** How long each of those lasts and at which tick it lands. */
	private static final int[] LONG = {0, 18, 40, 34}, LANDS = {0, 9, 24, 18};
	/** Before landing, it stops turning after its target: from here on a step aside saves you. */
	public static final int COMMITTED = 5;

	/** How wide what BURST does around it is, how far it can pull and how far CAST reaches. */
	public static final double BURST_RADIUS = 5.5D, PULL_RADIUS = 8.0D, CAST_RANGE = 16.0D;
	/** The road of spikes or the wave: blocks a tick, half its width, how high it hurts. */
	public static final double LANE_SPEED = 1.0D, LANE_HALF = 1.4D, LANE_HIGH = 2.2D;
	public static final int LANE_TICKS = 16;
	/** The ring of the ground slam grows for so many ticks. */
	public static final int RING_TICKS = 8;
	/** What its weakness multiplies a blow by. */
	public static final float WEAK = 1.5F, RESISTS = 0.5F;

	public final float height, width;
	public final int life, armour, strike, burst, cast;
	public final double speed, steadiness;

	ElementalRules(float height, float width, int life, int armour, double speed, double steadiness, int strike, int burst, int cast){
		this.height = height;
		this.width = width;
		this.life = life;
		this.armour = armour;
		this.speed = speed;
		this.steadiness = steadiness;
		this.strike = strike;
		this.burst = burst;
		this.cast = cast;
	}

	public static int length(int act){
		return LONG[act];
	}

	public static int lands(int act){
		return LANDS[act];
	}

	/** How far the ring of a slam is, so many ticks after it landed. */
	public static double ring(double ticks){
		return BURST_RADIUS * Math.min(1.0D, Math.max(0.0D, ticks / RING_TICKS));
	}

	/** If a place is inside the road, between two moments of it. dx and dz are from where it starts, sin and cos of the way it goes. */
	public static boolean inLane(double dx, double dz, double wayX, double wayZ, double tick, double body){
		double along = dx * wayX + dz * wayZ, aside = Math.abs(dx * wayZ - dz * wayX), front = tick * LANE_SPEED;
		return aside <= LANE_HALF + body && along >= front - LANE_SPEED - body && along <= front + body;
	}
}

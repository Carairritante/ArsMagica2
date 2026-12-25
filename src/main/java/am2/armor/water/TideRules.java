package am2.armor.water;

/** The numbers of the Water Orbs, with nothing of the game in them so they can be tested. */
public final class TideRules{
	/** Drops around the wearer. Each takes the brunt of one blow and comes back by itself. */
	public static final int ORBS = 5;
	/** Ticks until the next one is back: dry, and in water or rain. */
	public static final int BACK = 80, BACK_WET = 35;
	/** What a drop lets through, and the weakest blow it bothers with. */
	public static final float THROUGH = 0.5F, LEAST = 1.0F;
	/** Of every blow that armour can stop, and how it is counted next to the other pieces (see getProperties). */
	public static final double ABSORB = 0.40D;
	public static final int PRIORITY = 2;
	/** More life while worn. */
	public static final double LIFE = 10.0D;
	/** Life given back every so many ticks in water or rain. */
	public static final int HEAL_EVERY = 25;
	/** The part of its mana a spell with water in it costs. */
	public static final float MANA = 0.7F;

	/** Tide Step: ticks that count as just having sprinted, how fast, how long nothing hits the wearer, ticks until the next. */
	public static final int SPRINTED = 3, SURF = 12, SURF_AGAIN = 16;
	public static final double SURF_SPEED = 1.55D, SURF_UP = 0.24D, SURF_REACH = 2.8D;
	public static final float SURF_HIT = 16.0F;

	/** Body of Water: ticks until it is ready again, the part of the life one is left with, ticks nothing can hurt. */
	public static final int REBORN = 2400, SAFE = 50;
	public static final float REBORN_LIFE = 0.4F;
	/** The false copies: ticks one lasts, blows it takes, how far it is noticed, and what it does when it bursts. */
	public static final int COPY_LIFE = 160, COPY_HITS = 3, COPIES = 2, COPY_AGAIN = 300;
	public static final double COPY_CALLS = 18.0D, BURST_REACH = 4.5D;
	public static final float BURST_HIT = 14.0F;

	private TideRules(){}

	/** Drops there are now, from how many there were and when the next was due. */
	public static int orbs(int had, long due, long now){
		if (had >= ORBS) return ORBS;
		return Math.max(0, had) + (now >= due ? 1 : 0);
	}

	/** When the next is due after a drop was spent: a wait that already runs is kept, unless it makes no sense (another world's clock). */
	public static long due(int hadBefore, long due, long now){
		return hadBefore >= ORBS || due < now || due > now + BACK ? now + BACK : due;
	}

	public static float blow(float amount){
		return amount * THROUGH;
	}

	/** Where feet that fall at a speed end up over a surface: the speed that puts them right on it, or the speed they had. */
	public static double fall(double feet, double speed, double surface){
		return speed <= 0 && feet >= surface - 0.3D && feet + speed <= surface ? surface - feet : speed;
	}
}

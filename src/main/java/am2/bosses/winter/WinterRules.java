package am2.bosses.winter;

import am2.bosses.BossActions;
import am2.bosses.magic.SpellElement;

/**
 * The timing, the reach and the choice of the Winter Guardian's moves, with nothing of the game in them so they can be
 * tested. Times are in ticks since the move began. The server hurts by them and the client draws by them.
 */
public final class WinterRules {
	/** Appearing: untouchable. The storm that hides it bursts at RISE_ROAR. */
	public static final int RISE_END = 104, RISE_ROAR = 84;
	/** Half of its life gone: untouchable while it calls the blizzard. */
	public static final int ENRAGE_END = 60, ENRAGE_BURST = 36;
	/** Dying: it freezes solid, light runs through it, and it bursts into snow. */
	public static final int DIE_END = 118, DIE_STILL = 34, DIE_BURST = 96;

	public static final int STRIKE_ONE = 8, STRIKE_TWO = 18, STRIKE_END = 30;
	public static final int SMASH_HIT = 18, SMASH_END = 42;
	/** The fists: one leaves at LAUNCH, in the second phase the other one follows. */
	public static final int LAUNCH = 14, LAUNCH_SECOND = 24, LAUNCH_END = 34;
	/** The cuts of cold: from its claws, one after another. */
	public static final int CUT_FIRST = 13, CUT_EVERY = 11, CUT_REST = 16;
	/** The avalanche: it draws back, runs, and brakes. */
	public static final int CHARGE_GO = 18, CHARGE_MOST = 16, CHARGE_REST = 20;
	/** Great icicles that fall. */
	public static final int HAIL_FIRST = 20, HAIL_EVERY = 5, HAIL_COUNT = 11, HAIL_FLIGHT = 24, HAIL_END = 92;
	/** Absolute zero: four pillars of ice fall first, and whoever stands behind one is not seen by the cold. */
	public static final int ZERO_PILLARS = 12, ZERO_STAND = 32, ZERO_FREEZE = 98, ZERO_SHATTER = 122, ZERO_END = 144;
	public static final int STAGGER_END = 56;
	/** The glacier: rings of ice as tall as houses run out of it to the edge, each with two ways through. */
	public static final int GLACIER_GO = 26, GLACIER_END = 104, GLACIER_EVERY = 26, GLACIER_EVERY_TITAN = 16;
	public static final double GLACIER_SPEED = 0.50D, GLACIER_REACH = 20.0D, GLACIER_THICK = 0.9D, GLACIER_TALL = 5.0D, GLACIER_GAP = 0.46D;
	/** The moon of ice: it forms over the place, chooses where at MOON_AIM and is there at MOON_LAND. */
	public static final int MOON_FORM = 14, MOON_AIM = 48, MOON_FALL = 92, MOON_LAND = 108, MOON_END = 146, MOON_COOLDOWN = 620;
	public static final double MOON_RADIUS = 13.0D, MOON_HEART = 6.0D, MOON_HIGH = 24.0D;
	/** Heat that breaks it before it falls. */
	public static final float MOON_BREAK = 4.5F;
	/** The fists of the titan, out of the sky. */
	public static final int TITAN_FIRST = 20, TITAN_EVERY = 13, TITAN_COUNT = 5, TITAN_FLIGHT = 22, TITAN_END = 118;
	public static final double TITAN_RADIUS = 4.6D;
	/** The part of its life at which the blizzard, and then the heart of winter, wake. */
	public static final float SECOND = 0.5F, THIRD = 0.3F;

	public static final double SMASH_REACH = 4.0D;
	/** The four roads of ice of its smash. */
	public static final double SPIKES_LENGTH = 11.0D, SPIKES_SPEED = 0.75D, SPIKES_WIDTH = 0.95D;
	/** Blocks a tick. */
	public static final double FIST_SPEED = 1.7D, FIST_BACK = 0.65D, FIST_REACH = 26.0D;
	/** Ticks it drags someone before it lets go. */
	public static final int FIST_DRAG = 44;
	/** The part of someone's magic that the fist takes, as it always did. */
	public static final float FIST_DRAIN = 0.10F;
	public static final double CUT_SPEED = 1.05D, CUT_LENGTH = 24.0D, CUT_HALF = 3.6D;
	public static final double CHARGE_SPEED = 1.25D, CHARGE_WIDTH = 1.9D;
	public static final double HAIL_RADIUS = 2.2D, PILLAR_RING = 8.5D, PILLAR_HALF = 1.25D;
	/** The cold around it, and in the second phase. */
	public static final double AURA = 2.0D, AURA_ENRAGED = 4.5D;
	public static final int ZERO_COOLDOWN = 760;
	/** Heat that breaks absolute zero while it gathers. */
	public static final float ZERO_BREAK = 4.5F;

	/** Its shell of ice: this much heat melts it. Then it is soft for this many ticks. */
	public static final float ICE = 6.0F;
	public static final int THAW = 130;
	/** Ticks without fire after which it begins to freeze again, and how much each tick. */
	public static final int COOLS_AFTER = 120;
	public static final float COOLS = 0.02F;
	/** Fire closes the wound of the snow for this many ticks: it does not heal. */
	public static final int BURNT = 120;
	public static final float SNOW_HEALS = 0.1F;
	/** Heat of a spell of fire and of the right magic against a move. */
	public static final float HEAT_FIRE = 1.5F, HEAT_ANSWER = 2.0F;
	/** What gets through: fire always doubled, as ever; soft, everything hurts more; and ice on what is hot cracks it. */
	public static final float FIRE = 2.0F, SOFT = 1.35F, WET_LIGHTNING = 2.0F, SHOCK = 3.0F;
	/** Ticks between two blows that count: usually, while it is soft, while it reels or gathers absolute zero. */
	public static final int PAUSE = 30, PAUSE_SOFT = 20, PAUSE_STUNNED = 12;

	private WinterRules(){}

	/** How much of a blow gets through its shell, or without it. Cold does nothing to it unless it is soft. */
	public static float force(SpellElement element, boolean soft){
		if (element == SpellElement.FROST) return soft ? SHOCK : 0.0F;
		if (element == SpellElement.FIRE) return FIRE;
		if (!soft) return 1.0F;
		return element == SpellElement.LIGHTNING ? WET_LIGHTNING : SOFT;
	}

	/** What a blow does to the ice on it: fire melts it, cold mends it. */
	public static float heat(SpellElement element){
		return element == SpellElement.FIRE ? HEAT_FIRE : element == SpellElement.FROST ? -0.5F : 0.0F;
	}

	public static int cuts(boolean enraged){
		return enraged ? 4 : 2;
	}

	/** How long a move lasts, or -1 for what has no end of its own. */
	public static int length(BossActions action, boolean enraged){
		switch (action){
		case RISING: return RISE_END;
		case ENRAGING: return ENRAGE_END;
		case STRIKE: return STRIKE_END;
		case SMASH: return SMASH_END;
		case LAUNCHING: return enraged ? LAUNCH_END + 8 : LAUNCH_END;
		case RUNE_CUT: return CUT_FIRST + (cuts(enraged) - 1) * CUT_EVERY + CUT_REST;
		case CHARGE: return CHARGE_GO + CHARGE_MOST + CHARGE_REST;
		case ROCK_RAIN: return HAIL_END;
		case DOMAIN: return ZERO_END;
		case FISSURE: return GLACIER_END;
		case JUDGEMENT: return MOON_END;
		case THROWING_ROCK: return TITAN_END;
		case STAGGERED: return STAGGER_END;
		default: return -1;
		}
	}

	/** phase: 1, 2 or 3. */
	public static int pause(int phase){
		return phase == 3 ? 8 : phase == 2 ? 11 : 24;
	}

	/**
	 * What it does next. roll is 0..1. Close it strikes and smashes, far it sends its fists, as it always did; it cuts and
	 * charges besides. The second phase adds the hail, the glacier and, when it is ready, absolute zero; the third the fists
	 * of the titan and, when it is ready, the moon of ice. phase: 1, 2 or 3. fists: how many it has.
	 * Null: nothing reaches, walk on.
	 */
	public static BossActions choose(double distance, int phase, boolean zero, boolean moon, int fists, BossActions last, double roll){
		if (distance > 30.0D || fists < 2 && distance > 4.5D) return null;
		boolean enraged = phase >= 2, titan = phase >= 3;
		if (titan && moon && fists == 2) return BossActions.JUDGEMENT;
		if (enraged && zero && fists == 2) return BossActions.DOMAIN;
		BossActions[] moves;
		double[] weights;
		if (distance < 4.5D){
			moves = new BossActions[]{BossActions.STRIKE, BossActions.SMASH, BossActions.RUNE_CUT, BossActions.ROCK_RAIN, BossActions.FISSURE, BossActions.THROWING_ROCK};
			weights = new double[]{fists > 0 ? 5 : 0, fists == 2 ? 4 : 0, fists == 2 ? 1 : 0, enraged && fists == 2 ? 1 : 0, enraged && fists == 2 ? 2 : 0, titan && fists == 2 ? 3 : 0};
		}else{
			moves = new BossActions[]{BossActions.LAUNCHING, BossActions.RUNE_CUT, BossActions.CHARGE, BossActions.ROCK_RAIN, BossActions.FISSURE, BossActions.THROWING_ROCK};
			weights = new double[]{distance < FIST_REACH ? 5 : 0, distance < CUT_LENGTH ? 3 : 0, distance < 18 ? 3 : 0, enraged ? titan ? 1 : 3 : 0, enraged ? 3 : 0, titan ? 4 : 0};
		}
		double sum = 0;
		for (int i = 0; i < moves.length; i++){
			if (moves[i] == last && last != BossActions.STRIKE) weights[i] = 0;
			sum += weights[i];
		}
		if (sum <= 0) return null;
		double at = Math.max(0.0D, Math.min(0.999999D, roll)) * sum;
		for (int i = 0; i < moves.length; i++){
			if (at < weights[i]) return moves[i];
			at -= weights[i];
		}
		return null;
	}

	/** Whether the pillar at px, pz hides e from what is at x, z: it stands between them, and near the line. */
	public static boolean hidden(double x, double z, double ex, double ez, double px, double pz){
		double dx = ex - x, dz = ez - z, length = Math.hypot(dx, dz);
		if (length < 0.5D) return false;
		double along = ((px - x) * dx + (pz - z) * dz) / length;
		return along > 0.5D && along < length && Math.abs((px - x) * dz - (pz - z) * dx) / length <= PILLAR_HALF + 0.35D;
	}

	/** Where pillar i of four stands: around the middle, turned by an angle in radians. */
	public static double[] pillar(double x, double z, double turn, int i){
		double a = turn + i * Math.PI / 2;
		return new double[]{x + Math.cos(a) * PILLAR_RING, z + Math.sin(a) * PILLAR_RING};
	}

	/**
	 * Whether a blade of cold meets a body. The blade is a line through a middle this high over the ground, tilted by
	 * degrees; the body is this far aside of its way, half as wide as told, from low to high over the ground.
	 */
	public static boolean cuts(double tilt, double aside, double half, double low, double high){
		double c = Math.cos(Math.toRadians(tilt)), s = Math.sin(Math.toRadians(tilt)), middle = cutHeight(tilt);
		for (int i = -24; i <= 24; i++){
			double u = CUT_HALF * i / 24.0D, h = middle + u * s;
			if (h > -0.1D && Math.abs(u * c - aside) <= half + 0.25D && h >= low - 0.1D && h <= high + 0.1D) return true;
		}
		return false;
	}

	/** Level, it passes at the shins: whoever jumps is over it. The steeper, the higher its middle. */
	public static double cutHeight(double tilt){
		return 0.55D + 1.9D * Math.abs(Math.sin(Math.toRadians(tilt)));
	}

	/** How each cut is tilted: along the ground, upright, and in the second phase crossed. */
	public static double tilt(int cut, boolean enraged){
		return enraged ? new double[]{0, 38, -38, 90}[cut & 3] : cut % 2 == 0 ? 0 : 90;
	}

	/** How many rings the glacier has. */
	public static int rings(int phase){
		return phase >= 3 ? 3 : 2;
	}

	public static int ringsEvery(int phase){
		return phase >= 3 ? GLACIER_EVERY_TITAN : GLACIER_EVERY;
	}

	/** Whether an angle, in radians from the middle, is in one of the two ways through a ring whose first way is at gap. */
	public static boolean through(double angle, double gap){
		double off = Math.abs(Math.IEEEremainder(angle - gap, Math.PI));
		return off < GLACIER_GAP;
	}

	/** Tick, since the fists landed, at which the ice comes up this far along a road. */
	public static double spikes(double distance){
		return distance / SPIKES_SPEED;
	}

	/** 0..1, always the same for a place: which blocks the cold takes. */
	public static double patch(int x, int z){
		int h = x * 374761393 + z * 668265263;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xFFFF) / 65536.0D;
	}
}

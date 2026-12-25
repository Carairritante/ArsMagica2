package am2.bosses.fire;

import am2.bosses.BossActions;
import am2.bosses.magic.SpellElement;

/**
 * The timing, the reach and the choices of the Fire Guardian, with nothing of the game in them so they can be tested.
 * Times are in ticks since the move began. The server hurts by them and the client draws by them.
 */
public final class FireRules {
	/** Appearing: untouchable. The furnace catches at RISE_BURST and his name is said. */
	public static final int RISE_END = 110, RISE_BURST = 86;
	/** Half of his life gone: he goes out like a coal, and is born again blue. */
	public static final int ENRAGE_END = 64, ENRAGE_BURST = 40;
	public static final int DIE_END = 132, DIE_BURST = 104;
	/** Ticks between two blows that count: usually, and while he is staggered. */
	public static final int PAUSE = 22, PAUSE_OPEN = 16;

	// ---- the heat
	/** What it stands. Every time it is put out he comes back hotter, by HEAT_MORE, up to HEAT_MOST. */
	public static final int HEAT = 8, HEAT_MORE = 2, HEAT_MOST = 14;
	/** Out: black stone that any blow can break. Or only stunned, still burning. */
	public static final int OUT_END = 110, STUN_END = 46;
	/** Ticks without being cooled after which he warms up, one point each time. */
	public static final int WARMS = 60;
	/** Damage done to him: water always; the cold, while he burns and while he is out; anything else while he is out. */
	public static final float WATER = 2.0F, COLD_HOT = 1 / 3.0F, COLD_OUT = 2.0F, OUT = 1.5F;
	/** His body: armour while it burns, while it is out, and after his own brand melted it. */
	public static final int ARMOUR = 17, ARMOUR_OUT = 6, ARMOUR_MELTED = 4, MELTED = 200;

	// ---- the moves
	/** Fires: they light one by one around him and leave one by one. */
	public static final int BOLT_FIRST = 20, BOLT_EVERY = 4;
	public static final double BOLT_SPEED = 1.25D, BOLT_RADIUS = 1.7D;
	/** Claws: three, and the last one leaves his hand as a crescent of fire. */
	public static final int[] CLAWS = {8, 18, 32};
	public static final int CLAW_END = 46;
	public static final double CLAW_REACH = 5.0D, CRESCENT_SPEED = 0.95D, CRESCENT_LENGTH = 17.0D, CRESCENT_HALF = 1.5D;
	/** Breath: he draws it in, and lets it go in a cone that follows its target slowly. */
	public static final int BREATH_FIRE = 24, BREATH_STOP = 84, BREATH_END = 94;
	public static final double BREATH_LENGTH = 12.0D, BREATH_TURN = 2.4D;
	/** Cosine of half of the cone. */
	public static final double BREATH_CONE = Math.cos(Math.toRadians(20.0D));
	/** Dive: up, into the ground, under it after his prey, and out in a pillar of fire. */
	public static final int DIVE_UP = 8, DIVE_TOP = 24, DIVE_IN = 34, DIVE_STOP = 78, DIVE_OUT = 94, DIVE_END = 112;
	public static final double DIVE_HEIGHT = 9.0D, DIVE_RADIUS = 3.0D, ERUPT_RADIUS = 3.8D, BURROW = 0.40D;
	/** Blows that bring him out of the ground, as always. */
	public static final int DIVE_HITS = 3;
	/** Brand: a white seal that follows slowly and melts armour. */
	public static final int BRAND_THROW = 22, BRAND_END = 36, BRAND_LAST = 90;
	public static final double BRAND_SPEED = 0.50D, BRAND_TURN = 4.0D;
	/** Rain: it goes on after he is done calling it. */
	public static final int RAIN_CALL = 22, RAIN_END = 38, RAIN_EVERY = 7, RAIN_WARN = 26, POOL = 100;
	public static final double RAIN_RADIUS = 2.5D, POOL_RADIUS = 1.9D, RAIN_FIELD = 10.0D;
	/** The little sun: PILLARS of stone rise to give shade, and whoever is not in it burns. */
	public static final int SUN_PILLARS = 16, SUN_BURST = 120, SUN_END = 144, SUN_BREAK = 7, PILLARS = 5;
	public static final double SUN_UP = 11.0D, SUN_SIZE = 3.4D, SUN_REACH = 30.0D, PILLAR_AT = 7.0D, PILLAR_HALF = 1.3D, PILLAR_TALL = 6.5D;
	/** Eruption: the ground tears open from him to the end of the arena, again and again, each time where it was whole. */
	public static final int ERUPT_FIRST = 14, ERUPT_WARN = 26, ERUPT_EVERY = 32, ERUPT_ARMS = 6;
	public static final double ERUPT_REACH = 21.0D;
	/** Flight of the great bird: he takes off, crosses the arena along a line that shows before, turns, and crosses it again. */
	public static final int FLY_UP = 14, FLY_WARN = 24, FLY_CROSS = 12, FLY_LAND = 16;
	public static final double FLY_HALF = 4.0D, FLY_HEIGHT = 2.2D, FLY_ARC = 11.0D, FLY_RADIUS = 16.0D;
	/** Supernova: he pulls everyone in, and bursts, unless NOVA_BREAK of magic puts him out before. */
	public static final int NOVA_PULL = 18, NOVA_BURST = 156, NOVA_END = 182, NOVA_BREAK = 9;
	public static final double NOVA_UP = 4.5D, NOVA_SIZE = 5.0D, NOVA_REACH = 30.0D;
	/** His third life: from this much of his life down. In it a rock falls every so many ticks, whatever he does. */
	public static final float STAR = 0.30F;
	public static final int STAR_RAIN = 46;
	/** The heat of his body, as always. */
	public static final double AURA = 3.0D;

	public static final int DIVE_WAIT = 300, RAIN_WAIT = 340, BRAND_WAIT = 260, SUN_WAIT = 700, ERUPT_WAIT = 420, FLY_WAIT = 520, NOVA_WAIT = 900;

	private FireRules(){}

	/** How long a move lasts, or -1 for what has no end of its own. out: he is staggered because his fire went out. */
	public static int length(BossActions action, int life, boolean out){
		switch (action){
		case RISING: return RISE_END;
		case ENRAGING: return ENRAGE_END;
		case STAGGERED: return out ? OUT_END : STUN_END;
		case VOLLEY: return BOLT_FIRST + BOLT_EVERY * bolts(life) + 12;
		case STRIKE: return CLAW_END;
		case LONG_CASTING: return BREATH_END;
		case SPINNING: return DIVE_END;
		case CHARGE: return BRAND_END;
		case ROCK_RAIN: return RAIN_END;
		case JUDGEMENT: return SUN_END;
		case FISSURE: return ERUPT_FIRST + ERUPT_EVERY * waves(life) + 14;
		case LEAPING: return FLY_UP + (FLY_WARN + FLY_CROSS) * flights(life) + FLY_LAND;
		case DOMAIN: return NOVA_END;
		default: return -1;
		}
	}

	/** life: 0 the first, 1 the blue one, 2 the white star. */
	public static int bolts(int life){
		return life == 0 ? 5 : 9;
	}

	public static int meteors(int life){
		return life == 0 ? 11 : 18;
	}

	public static int pause(int life){
		return life == 0 ? 20 : life == 1 ? 10 : 6;
	}

	/** How many times the ground opens. */
	public static int waves(int life){
		return 2 + life;
	}

	/** How many times the great bird crosses the arena. */
	public static int flights(int life){
		return life < 2 ? 2 : 4;
	}

	/** How much heat a blow takes from him. Fire takes none, wind only fans it. */
	public static float cools(SpellElement element){
		switch (element){
		case WATER: return 3.0F;
		case EARTH: return 1.5F;
		case FROST: return 1.5F;
		case FIRE: return 0;
		case WIND: return 0.5F;
		case NONE: return 0.5F;
		default: return 1.0F;
		}
	}

	/** What the damage of a blow is multiplied by. */
	public static float force(SpellElement element, boolean out){
		if (element == SpellElement.WATER) return WATER;
		if (element == SpellElement.FROST) return out ? COLD_OUT : COLD_HOT;
		return out ? OUT : 1.0F;
	}

	/** How much heat he has when he lights up again after being put out this many times. */
	public static int heat(int times){
		return Math.min(HEAT_MOST, HEAT + HEAT_MORE * times);
	}

	/** What a spell takes from the little sun. */
	public static int dims(SpellElement element){
		return element == SpellElement.WATER ? 3 : element == SpellElement.FROST ? 2 : element == SpellElement.NONE || element == SpellElement.FIRE ? 0 : 1;
	}

	/** Which long moves are ready. */
	public static final class State {
		public boolean enraged, dive, rain, brand, sun, eruption, flight, nova;
	}

	/** What he does next. roll is 0..1. Never the same move twice in a row. Null: too far, he comes closer. */
	public static BossActions choose(double distance, State s, BossActions last, double roll){
		if (distance > 32.0D) return null;
		if (s.nova) return BossActions.DOMAIN;
		if (s.enraged && s.sun) return BossActions.JUDGEMENT;
		boolean near = distance < CLAW_REACH, breath = distance < BREATH_LENGTH - 2.0D;
		BossActions[] moves = {BossActions.VOLLEY, BossActions.STRIKE, BossActions.LONG_CASTING, BossActions.SPINNING, BossActions.CHARGE, BossActions.ROCK_RAIN, BossActions.FISSURE, BossActions.LEAPING};
		double[] weights = {near ? 1 : 4, near ? 6 : 0, breath ? 3 : 0, s.dive ? 4 : 0, s.brand && !near ? 4 : 0, s.rain ? 4 : 0, s.eruption ? 6 : 0, s.enraged && s.flight ? 7 : 0};
		double sum = 0;
		for (int i = 0; i < moves.length; i++){
			if (moves[i] == last) weights[i] = 0;
			sum += weights[i];
		}
		if (sum <= 0) return null;
		double at = clamp(roll) * 0.999999D * sum;
		for (int i = 0; i < moves.length; i++){
			if (at < weights[i]) return moves[i];
			at -= weights[i];
		}
		return null;
	}

	// ---------------------------------------------------------------- places

	/** Where a fire waits before it leaves: a wheel behind him. Yaw in degrees. */
	public static double[] bolt(int i, int count, double x, double y, double z, double yaw){
		double a = Math.PI * (0.12D + 0.76D * (count < 2 ? 0.5D : i / (count - 1.0D))), q = Math.toRadians(yaw), fx = -Math.sin(q), fz = Math.cos(q), side = Math.cos(a) * 2.9D;
		return new double[]{x - fz * side - fx * 0.8D, y + 2.2D + 2.6D * Math.sin(a), z + fx * side - fz * 0.8D};
	}

	/** Tick at which a fire leaves: from one side to the other. */
	public static int leaves(int i){
		return BOLT_FIRST + BOLT_EVERY * i;
	}

	/** How high above the ground he is in his dive, in blocks; below 0 he is in it. */
	public static double diveHeight(double tick){
		if (tick < DIVE_UP) return -0.35D * smooth(tick / DIVE_UP);
		if (tick < DIVE_TOP) return lerp(-0.35D, DIVE_HEIGHT, easeOut((tick - DIVE_UP) / (DIVE_TOP - DIVE_UP)));
		if (tick < DIVE_IN) return lerp(DIVE_HEIGHT, -4.0D, clamp((tick - DIVE_TOP) / (DIVE_IN - DIVE_TOP)) * clamp((tick - DIVE_TOP) / (DIVE_IN - DIVE_TOP)));
		if (tick < DIVE_OUT) return -4.0D;
		if (tick < DIVE_OUT + 5) return lerp(-4.0D, 2.4D, easeOut((tick - DIVE_OUT) / 5.0D));
		return lerp(2.4D, 0, smooth((tick - DIVE_OUT - 5) / 11.0D));
	}

	/** How far along the ground he is between where he jumped and where he goes in, 0..1. */
	public static double diveAlong(double tick){
		return smooth((tick - DIVE_UP) / (DIVE_IN - DIVE_UP));
	}

	/** Under the ground: he cannot be seen, only the trail. */
	public static boolean under(double tick){
		return tick >= DIVE_IN && tick < DIVE_OUT;
	}

	/** Whether someone stands on ground that opens: arms from the middle outwards, wider and wider. */
	public static boolean torn(double px, double pz, double x, double z, double turn, int arms, double extra){
		double dx = px - x, dz = pz - z, far = Math.hypot(dx, dz);
		if (far > ERUPT_REACH) return false;
		if (far < 1.5D) return true;
		for (int i = 0; i < arms; i++){
			double a = turn + Math.PI * 2 * i / arms;
			if (dx * Math.cos(a) + dz * Math.sin(a) > 0 && Math.abs(dx * Math.sin(a) - dz * Math.cos(a)) < tear(far) + extra) return true;
		}
		return false;
	}

	/** Half of the width of an arm, this far from him. */
	public static double tear(double far){
		return 0.7D + 0.10D * far;
	}

	/** The great bird: which flight this is, or -1 before the first and after the last. */
	public static int flight(double tick, int flights){
		int i = (int)Math.floor((tick - FLY_UP) / (FLY_WARN + FLY_CROSS));
		return tick < FLY_UP || i >= flights ? -1 : i;
	}

	/** Ticks since that flight was shown. */
	public static double flown(double tick){
		return (tick - FLY_UP) % (FLY_WARN + FLY_CROSS);
	}

	/** How high he is above the ground, so long after his flight was shown: around in an arc, and then low over the ground. */
	public static double flightHeight(double flown){
		return FLY_HEIGHT + (flown >= FLY_WARN ? 0 : FLY_ARC * Math.sin(Math.PI * clamp(flown / FLY_WARN)));
	}

	/** The two ends of a line through a point, inside of a circle. */
	public static double[] chord(double px, double pz, double angle, double cx, double cz, double r){
		double dx = Math.cos(angle), dz = Math.sin(angle), along = (cx - px) * dx + (cz - pz) * dz, mx = px + dx * along, mz = pz + dz * along;
		double half = Math.sqrt(Math.max(r * r * 0.25D, r * r - (mx - cx) * (mx - cx) - (mz - cz) * (mz - cz)));
		return new double[]{mx - dx * half, mz - dz * half, mx + dx * half, mz + dz * half};
	}

	public static float novaDamage(double distance){
		return (float)lerp(28.0D, 12.0D, clamp((distance - 4.0D) / 14.0D));
	}

	/** The foot of a pillar that gives shade: x, z. */
	public static double[] pillar(int i, double x, double z, double turn){
		double a = turn + Math.PI * 2 * i / PILLARS;
		return new double[]{x + Math.cos(a) * PILLAR_AT, z + Math.sin(a) * PILLAR_AT};
	}

	/** Whether a point is in the shade of a pillar, seen from the sun over x, z. */
	public static boolean shaded(double px, double up, double pz, double x, double z, double turn){
		double dx = px - x, dz = pz - z, far = Math.hypot(dx, dz);
		if (far < PILLAR_AT) return false;
		// the line from the sun to the point passes the pillar at this height
		if (SUN_UP + (up - SUN_UP) * PILLAR_AT / far > PILLAR_TALL) return false;
		for (int i = 0; i < PILLARS; i++){
			double a = turn + Math.PI * 2 * i / PILLARS, along = dx * Math.cos(a) + dz * Math.sin(a), side = Math.abs(dx * Math.sin(a) - dz * Math.cos(a));
			if (along > 0 && side * PILLAR_AT / far < PILLAR_HALF) return true;
		}
		return false;
	}

	public static float sunDamage(double distance){
		return (float)lerp(18.0D, 9.0D, clamp((distance - 5.0D) / 15.0D));
	}

	/** Whether a point is in the breath: from its mouth, in a unit direction. */
	public static boolean breathed(double px, double py, double pz, double[] mouth, double[] dir, double extra){
		double x = px - mouth[0], y = py - mouth[1], z = pz - mouth[2], far = Math.sqrt(x * x + y * y + z * z);
		if (far > BREATH_LENGTH + extra) return false;
		return far < 1.2D + extra || (x * dir[0] + y * dir[1] + z * dir[2]) / far > BREATH_CONE;
	}

	public static double clamp(double value){
		return Double.isNaN(value) ? 0.0D : Math.max(0.0D, Math.min(1.0D, value));
	}

	static double lerp(double a, double b, double t){
		return a + (b - a) * t;
	}

	static double easeOut(double t){
		double left = 1.0D - clamp(t);
		return 1.0D - left * left * left;
	}

	static double smooth(double t){
		double c = clamp(t);
		return c * c * (3.0D - 2.0D * c);
	}
}

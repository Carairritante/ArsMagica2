package am2.bosses.air;

import am2.bosses.BossActions;

/**
 * The timing, the reach and the choices of the Air Guardian, with nothing of the game in them so they can be tested.
 * Times are in ticks since the move began. The server hurts by them and the client draws by them.
 */
public final class AirRules {
	/** Appearing: untouchable. The wind parts at RISE_OPEN and his name is said. */
	public static final int RISE_END = 104, RISE_OPEN = 82;
	/** Half of his life gone: untouchable while the storm gathers in him. */
	public static final int ENRAGE_END = 54, ENRAGE_BURST = 34;
	public static final int DIE_END = 128, DIE_BURST = 104;
	public static final int STAGGER_END = 74;
	/** Ticks between two blows that count while he is staggered; otherwise it is what every Guardian has. */
	public static final int PAUSE_OPEN = 16;

	/** His concentration: one feather of his wings for each point. When the last one goes he falls. */
	public static final int FOCUS = 8;
	/** Ticks after he got up until all of them are back. */
	public static final int FOCUS_BACK = 60;
	/** How much more he feels when staggered. */
	public static final float OPEN = 1.25F;

	/** Whirlwinds: they leave his hands one after another and hunt for WHIRL_LAST ticks. */
	public static final int WHIRL_FIRST = 14, WHIRL_EVERY = 6, WHIRL_LAST = 160, WHIRL_MOST = 5;
	public static final double WHIRL_SPEED = 0.23D, WHIRL_BACK = 0.9D, WHIRL_RADIUS = 1.1D;
	/** Blades of wind: a standing one is stepped away from, a lying one is jumped over. */
	public static final int BLADE_FIRST = 13, BLADE_EVERY = 10;
	public static final double BLADE_SPEED = 1.0D, BLADE_REACH = 34.0D, BLADE_HALF = 2.4D, BLADE_LOW = 0.45D;
	/** Step of the wind: the line is shown, he runs along it at STEP_GO and what is on it is cut at STEP_CUT. */
	public static final int STEP_SHOW = 3, STEP_GO = 15, STEP_CUT = 21, STEP_EVERY = 20;
	public static final double STEP_PAST = 6.0D, STEP_LONG = 24.0D, STEP_WIDTH = 0.95D;
	/** The hurricane: it draws in from SPIN_FROM and bursts at SPIN_BURST. */
	public static final int SPIN_FROM = 18, SPIN_BURST = 136, SPIN_END = 150, SPIN_WAIT = 260;
	public static final double SPIN_REACH = 13.0D, SPIN_RADIUS = 4.0D;
	/** The dive: he is gone at DIVE_UP, the mark follows until DIVE_LOCK and he lands at DIVE_LAND. He is stuck there for a while. */
	public static final int DIVE_UP = 12, DIVE_LOCK = 34, DIVE_LAND = 52, DIVE_END = 86, DIVE_WAIT = 300;
	public static final double DIVE_RADIUS = 4.6D, DIVE_HIGH = 22.0D;
	/** The wind that he lands with runs along the ground from WAVE_FROM to WAVE_REACH. It is jumped over. */
	public static final double WAVE_FROM = 3.0D, WAVE_REACH = 14.0D, WAVE_SPEED = 0.6D, WAVE_HIGH = 0.6D;
	/** The eye of the hurricane: he rises and the storm turns from EYE_OPEN to EYE_STOP. Only inside of the eye there is no wind. */
	public static final int EYE_OPEN = 30, EYE_STOP = 184, EYE_END = 194, EYE_WAIT = 900, EYE_EVERY = 10;
	/** Nor is one left alone in the eye: blades come out of the storm at EYE_BLADE and every EYE_AGAIN. Their way is shown EYE_AIM ticks before. */
	public static final int EYE_BLADE = 62, EYE_AGAIN = 34, EYE_BLADES = 4, EYE_AIM = 16;
	public static final double EYE_REACH = 18.0D, EYE_RADIUS = 3.8D, EYE_HIGH = 6.5D;

	/** Below this he does not live: the air is too thick for him. */
	public static final double LOWEST = 145.0D;

	private AirRules(){}

	/** How long a move lasts, or -1 for what has no end of its own. */
	public static int length(BossActions action, boolean enraged){
		switch (action){
		case RISING: return RISE_END;
		case ENRAGING: return ENRAGE_END;
		case STAGGERED: return STAGGER_END;
		case LAUNCHING: return WHIRL_FIRST + WHIRL_EVERY * whirls(enraged) + 10;
		case VOLLEY: return BLADE_FIRST + BLADE_EVERY * blades(enraged) + 6;
		case CHARGE: return STEP_CUT + STEP_EVERY * (steps(enraged) - 1) + 14;
		case SPINNING: return SPIN_END;
		case LEAPING: return DIVE_END;
		case DOMAIN: return EYE_END;
		default: return -1;
		}
	}

	public static int whirls(boolean enraged){
		return enraged ? 3 : 2;
	}

	public static int blades(boolean enraged){
		return enraged ? 5 : 3;
	}

	public static int steps(boolean enraged){
		return enraged ? 3 : 1;
	}

	/** Pause between two moves. */
	public static int pause(boolean enraged){
		return enraged ? 12 : 22;
	}

	/** Whether a move is held together by his concentration: a blow then costs him one more feather. */
	public static boolean held(BossActions action){
		return action == BossActions.SPINNING || action == BossActions.DOMAIN;
	}

	/** Feathers that a blow costs. Lightning grounds him. */
	public static int costs(boolean lightning, boolean held){
		return (lightning ? 3 : 1) + (held ? 1 : 0);
	}

	/** Whether a blade of this number lies flat. */
	public static boolean lies(int i){
		return i % 2 == 1;
	}

	/** How many ticks ahead of its target a blade is thrown, at this distance: every other standing one, as long as it flies. */
	public static double lead(int i, double distance){
		return i < 2 || lies(i) ? 0 : Math.min(14.0D, Math.max(0, distance) / BLADE_SPEED);
	}

	/** Pace of a target on one axis, from what it was and how much it moved in this tick. A jump through space is not a pace. */
	public static double pace(double before, double moved){
		return Math.abs(moved) > 1.5D ? 0 : before + (moved - before) * 0.3D;
	}

	/** Whether the ring of wind, that has been running for this many ticks, is passing over somebody this far with the feet this high. */
	public static boolean swept(int ticks, double distance, double high){
		double r = WAVE_FROM + ticks * WAVE_SPEED;
		return ticks >= 0 && r <= WAVE_REACH && distance >= r - 0.3D && distance < r + WAVE_SPEED + 0.3D && high < WAVE_HIGH && high > -2.0D;
	}

	/** Which blade of the storm leaves at this tick, or -1. */
	public static int stormBlade(int tick){
		int since = tick - EYE_BLADE;
		return since >= 0 && since % EYE_AGAIN == 0 && since / EYE_AGAIN < EYE_BLADES ? since / EYE_AGAIN : -1;
	}

	/** Which of the long moves are ready, and what is going on. */
	public static final class State {
		public boolean enraged, spin, dive, eye;
		public int whirls;
	}

	/** What he does next. roll is 0..1. Never the same move twice in a row. Null: he cannot reach, he comes closer. */
	public static BossActions choose(double distance, State s, BossActions last, double roll){
		if (distance > 32.0D) return null;
		if (s.enraged && s.eye) return BossActions.DOMAIN;
		boolean near = distance < 6.0D;
		BossActions[] moves = {BossActions.LAUNCHING, BossActions.VOLLEY, BossActions.CHARGE, BossActions.SPINNING, BossActions.LEAPING};
		double[] weights = {s.whirls + whirls(s.enraged) > WHIRL_MOST ? 0 : near ? 1.5D : 3, near ? 1.5D : 4, near ? 3 : 3.5D, s.spin && distance < 11 ? near ? 7 : 1.5D : 0, s.enraged && s.dive ? 5 : 0};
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

	/** Where the eye of the hurricane is, from the middle of the storm: x and z. It wanders no faster than one walks. */
	public static double[] eye(double tick, double seed){
		double t = Math.max(0, tick - EYE_OPEN), a = seed + t * 0.0165D, r = 9.0D + 3.6D * Math.sin(seed * 3 + t * 0.021D);
		return new double[]{Math.cos(a) * r, Math.sin(a) * r};
	}

	/** How strongly the hurricane draws at this distance, blocks a tick for each tick. */
	public static double draws(double distance){
		return distance > SPIN_REACH ? 0 : 0.045D + 0.045D * (1 - distance / SPIN_REACH);
	}

	/** Distance from a point to a segment from a point along a unit direction, on the ground plane. */
	public static double off(double px, double pz, double x, double z, double dx, double dz, double length){
		double along = Math.max(0, Math.min(length, (px - x) * dx + (pz - z) * dz));
		return Math.hypot(px - x - dx * along, pz - z - dz * along);
	}

	/** Turns one direction toward another by at most this many radians, on the ground plane. */
	public static double turn(double from, double to, double most){
		double d = Math.IEEEremainder(to - from, Math.PI * 2);
		return from + Math.max(-most, Math.min(most, d));
	}

	public static double clamp(double value){
		return Double.isNaN(value) ? 0.0D : Math.max(0.0D, Math.min(1.0D, value));
	}
}

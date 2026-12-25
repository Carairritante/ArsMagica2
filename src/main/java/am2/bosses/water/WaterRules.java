package am2.bosses.water;

import am2.bosses.BossActions;
import am2.bosses.magic.SpellElement;

/**
 * The timing, the reach and the choices of the Water Guardian, with nothing of the game in them so they can be tested.
 * Times are in ticks since the move began. The server hurts by them and the client draws by them.
 */
public final class WaterRules{
	/** Appearing: untouchable. It has its shape at RISE_FORM and its name is said. */
	public static final int RISE_END = 108, RISE_FORM = 82;
	public static final int ENRAGE_END = 54, ENRAGE_BURST = 34;
	public static final int DIE_END = 132, DIE_BURST = 104;
	public static final int STAGGER_END = 70, FROZEN_END = 66;
	/** Ticks between two blows that count: usually, and while it has lost its shape. */
	public static final int PAUSE = 20, PAUSE_OPEN = 14;

	/** Needles: the drops around it stretch and fly one by one. Blocks a tick. */
	public static final int NEEDLE_OPEN = 3, NEEDLE_FIRST = 20, NEEDLE_EVERY = 3;
	public static final double NEEDLE_SPEED = 1.35D;
	/** Blades: a low and wide one to jump over, a tall and thin one to step out of, by turns. */
	public static final int CUT_FIRST = 13, CUT_EVERY = 11;
	public static final double CUT_SPEED = 0.95D, CUT_REACH = 26.0D, CUT_WIDE = 3.6D, CUT_THIN = 0.6D, CUT_LOW = 0.95D, CUT_TALL = 4.2D;
	/** Dive: it melts, runs under its target, stops at DIVE_STOP and comes out at DIVE_OUT. */
	public static final int DIVE_GO = 9, DIVE_STOP = 36, DIVE_OUT = 52, DIVE_END = 66;
	public static final double DIVE_RADIUS = 3.1D, DIVE_SPEED = 0.62D;
	/** The whirlpool: it draws in and cuts from SPIN_FROM to SPIN_TO, and then throws everything away. */
	public static final int SPIN_FROM = 14, SPIN_TO = 92, SPIN_END = 104;
	public static final double SPIN_PULL = 11.0D, SPIN_RADIUS = 3.3D, SPIN_BURST = 5.5D;
	public static final int CLONE_SPLIT = 16, CLONE_END = 28, CLONE_LAST = 320;
	/** Water thrown everywhere, when it is made angry by a blow on one of its copies. */
	public static final int CHAOS_FROM = 14, CHAOS_TO = 100, CHAOS_END = 114, CHAOS_EVERY = 2;
	public static final double CHAOS_SPEED = 0.62D, CHAOS_REACH = 24.0D, CHAOS_HIGH = 1.0D;
	/** The great wave: it rises at WAVE_WARN and runs. It has one gap. */
	public static final int WAVE_FIRST = 4, WAVE_WARN = 22, WAVE_AGAIN = 24, WAVE_END = 34;
	public static final double WAVE_SPEED = 0.8D, WAVE_REACH = 36.0D, WAVE_HALF = 11.0D, WAVE_GAP = 1.9D, WAVE_HIGH = 2.7D;
	public static final int FLOOD_OPEN = 26, FLOOD_END = 46, FLOOD_LAST = 280, FLOOD_EVERY = 26, GEYSER_WARN = 22;
	public static final double FLOOD_RADIUS = 18.0D, FLOOD_HIGH = 1.45D, GEYSER_RADIUS = 2.2D;
	/** The dragon of water: it takes shape, is let go, follows its target with wide turns, and falls apart. */
	public static final int DRAGON_FLY = 30, DRAGON_LAST = 100, DRAGON_END = 60;
	public static final double DRAGON_SPEED = 0.66D, DRAGON_TURN = 3.4D, DRAGON_WIDTH = 1.15D, DRAGON_BURST = 3.4D;
	public static final int DIVE_WAIT = 90, SPIN_WAIT = 150, CLONE_WAIT = 300, WAVE_WAIT = 120, FLOOD_WAIT = 900, DRAGON_WAIT = 380;

	/** Its flow: five drops of four parts each. While it has any, most of a blow goes through it. */
	public static final int DROP = 4, FLOW_FULL = 5 * DROP;
	/** Of a blow while it flows: it used to let six of ten go by. */
	public static final float FLUID = 0.4F, OPEN = 1.25F;
	/** After it lost its shape, until the first drop is back, and from one to the next. */
	public static final int FLOW_WAIT = 80, FLOW_EVERY = 44;
	/** Ticks that a chill lasts, and that it cannot be frozen again after it was. */
	public static final int CHILL_LAST = 120, FREEZE_AGAIN = 260;

	private WaterRules(){}

	/** How long a move lasts, or -1 for what has no end of its own. */
	public static int length(BossActions action, boolean enraged){
		switch (action){
		case RISING: return RISE_END;
		case ENRAGING: return ENRAGE_END;
		case STAGGERED: return STAGGER_END;
		case VOLLEY: return NEEDLE_FIRST + NEEDLE_EVERY * needles(enraged) + 10;
		case RUNE_CUT: return CUT_FIRST + CUT_EVERY * cuts(enraged) + 6;
		case VEIL: return DIVE_END;
		case SPINNING: return SPIN_END;
		case CLONE: return CLONE_END;
		case CASTING: return CHAOS_END;
		case FISSURE: return WAVE_FIRST + WAVE_AGAIN * (waves(enraged) - 1) + WAVE_END;
		case DOMAIN: return FLOOD_END;
		case BEAM: return DRAGON_END;
		default: return -1;
		}
	}

	public static int needles(boolean enraged){
		return enraged ? 12 : 7;
	}

	public static int cuts(boolean enraged){
		return enraged ? 5 : 3;
	}

	public static int waves(boolean enraged){
		return enraged ? 2 : 1;
	}

	public static int arms(boolean enraged){
		return enraged ? 4 : 3;
	}

	/** Pause between two moves. */
	public static int pause(boolean enraged){
		return enraged ? 14 : 24;
	}

	/** Which of the long moves are ready, and what is going on. */
	public static final class State{
		public boolean enraged, dive, spin, clone, wave, flood, dragon;
		/** Its copies, or its flood, or its dragon, are there now. */
		public boolean split, flooded, flying;
	}

	/** What it does next. roll is 0..1. Never the same move twice in a row. Null: it cannot reach, it comes closer. */
	public static BossActions choose(double distance, State s, BossActions last, double roll){
		if (distance > 30.0D) return null;
		if (s.enraged && s.flood && !s.split && !s.flooded && !s.flying) return BossActions.DOMAIN;
		// what it is known for: it hides among copies as often as it can
		if (s.clone && !s.split && !s.flooded && !s.flying && last != BossActions.CLONE) return BossActions.CLONE;
		boolean near = distance < 5.0D, alone = !s.split;
		BossActions[] moves = {BossActions.VOLLEY, BossActions.RUNE_CUT, BossActions.SPINNING, BossActions.VEIL, BossActions.FISSURE, BossActions.BEAM, BossActions.CASTING};
		double[] weights = {near ? 1 : 4, near ? 1 : 4, alone && s.spin && distance < 10.0D ? near ? 6 : 2 : 0, alone && s.dive ? near ? 2 : 3 : 0, alone && s.wave && !near ? 3 : 0,
				alone && s.enraged && s.dragon && !s.flying && !near ? 5 : 0, alone && s.enraged ? 1 : 0};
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

	// ---------------------------------------------------------------- its flow

	/** What is left of its flow after a blow. Lightning runs through all of it, a blade only stirs it, water feeds it. */
	public static int worn(int flow, SpellElement element){
		int most = Math.max(flow, FLOW_FULL);
		switch (element){
		case WATER: return Math.min(most, flow + DROP);
		case FROST: return flow;
		case NONE: return Math.max(0, flow - 1);
		case LIGHTNING: return Math.max(0, flow - 2 * DROP);
		default: return Math.max(0, flow - DROP);
		}
	}

	/** How many drops go around it. */
	public static int drops(int flow){
		return (flow + DROP - 1) / DROP;
	}

	// ---------------------------------------------------------------- places

	/** Where a drop waits before it flies: a ring behind it that turns. Yaw in degrees. */
	public static double[] drop(int i, int count, double x, double y, double z, double yaw){
		double a = Math.toRadians(yaw), fx = -Math.sin(a), fz = Math.cos(a), q = Math.PI * 2 * i / count, r = 1.5D + 0.06D * count;
		return new double[]{x - fx * 0.9D - fz * Math.cos(q) * r, y + 2.5D + Math.sin(q) * r, z - fz * 0.9D + fx * Math.cos(q) * r};
	}

	public static int fires(int i){
		return NEEDLE_FIRST + NEEDLE_EVERY * i;
	}

	/** Whether this blade is the upright one. */
	public static boolean upright(int i){
		return i % 2 == 1;
	}

	/** How many throws of water there are in one fury. */
	public static int bullets(int arms){
		return ((CHAOS_TO - CHAOS_FROM) / CHAOS_EVERY + 1) * arms;
	}

	/** One of them: the tick it leaves, and the direction x, z. The arms turn one way, falter, and turn back. */
	public static double[] bullet(int seed, int arms, int i){
		int throwNumber = i / arms, arm = i % arms, tick = CHAOS_FROM + throwNumber * CHAOS_EVERY;
		double way = (seed & 1) == 0 ? 1 : -1, k = tick - CHAOS_FROM;
		double a = (seed & 1023) / 1024.0D * Math.PI * 2 + arm * Math.PI * 2 / arms + way * (k * 0.075D + 1.1D * Math.sin(k * 0.085D)) + (hash(seed, i) - 0.5D) * 0.42D;
		return new double[]{tick, Math.cos(a), Math.sin(a)};
	}

	/** Always the same number, 0..1, for the same two. */
	public static double hash(int seed, int i){
		long h = seed * 0x9E3779B97F4A7C15L + i * 0xC2B2AE3D27D4EB4FL;
		h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
		h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
		return ((h ^ h >>> 31) >>> 11) / (double)(1L << 53);
	}

	/** How high the flood stands above the ground of its middle, this many ticks after it began, with this many to go. */
	public static double flood(double since, double left){
		return FLOOD_HIGH * smooth(since / 50.0D) * smooth(left / 24.0D);
	}

	/** Whether a wave that stands this far along reaches someone, at along and across of its line and this high over its foot. */
	public static boolean wets(double front, double along, double across, double high, double gap){
		return along <= front + 0.6D && along >= front - WAVE_SPEED - 0.8D && Math.abs(across) <= WAVE_HALF && Math.abs(across - gap) > WAVE_GAP - 0.3D && high < WAVE_HIGH && high > -2.5D;
	}

	/** Turns one direction toward another by at most this many degrees. Unit vectors. */
	public static double[] turn(double[] from, double[] to, double degrees){
		double dot = Math.max(-1.0D, Math.min(1.0D, from[0] * to[0] + from[1] * to[1] + from[2] * to[2])), angle = Math.acos(dot), most = Math.toRadians(degrees);
		if (angle <= most || angle < 1.0E-6D) return to.clone();
		if (angle > Math.PI - 1.0E-3D) return turn(from, unit(from[2] + 0.01D, 0, -from[0]), degrees);
		double k = most / angle, s = Math.sin(angle), a = Math.sin((1 - k) * angle) / s, b = Math.sin(k * angle) / s;
		return unit(from[0] * a + to[0] * b, from[1] * a + to[1] * b, from[2] * a + to[2] * b);
	}

	public static double[] unit(double x, double y, double z){
		double length = Math.sqrt(x * x + y * y + z * z);
		return length < 1.0E-9D ? new double[]{0, 0, 1} : new double[]{x / length, y / length, z / length};
	}

	public static double smooth(double value){
		double c = clamp(value);
		return c * c * (3.0D - 2.0D * c);
	}

	public static double clamp(double value){
		return Double.isNaN(value) ? 0.0D : Math.max(0.0D, Math.min(1.0D, value));
	}
}

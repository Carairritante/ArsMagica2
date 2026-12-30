package am2.bosses.arcane;

import am2.api.spell.enums.Affinity;
import am2.bosses.BossActions;

/**
 * The timing, the reach and the choices of the Arcane Guardian, with nothing of the game in them so they can be tested.
 * Times are in ticks since the move began. The server hurts by them and the client draws by them.
 */
public final class ArcaneRules {
	/** Appearing: untouchable. The book opens at RISE_OPEN and his name is said. */
	public static final int RISE_END = 112, RISE_OPEN = 90;
	/** Half of his life gone: untouchable while the second seal of the book breaks. */
	public static final int ENRAGE_END = 54, ENRAGE_BURST = 34;
	public static final int DIE_END = 128, DIE_BURST = 108;
	public static final int STAGGER_END = 70;
	/** Ticks between two blows that count: usually, and while he is staggered. */
	public static final int PAUSE = 22, PAUSE_OPEN = 16;

	/** Lances: the seals open behind him one by one, and each throws its own. */
	public static final int VOLLEY_OPEN = 3, VOLLEY_FIRST = 20, VOLLEY_EVERY = 4;
	/** Blocks a tick. */
	public static final double LANCE_SPEED = 1.7D;
	/** Cuts: a line is drawn, and what is on it is cut CUT_WARN ticks later. */
	public static final int CUT_FIRST = 8, CUT_EVERY = 6, CUT_WARN = 18;
	public static final double CUT_HALF = 14.0D, CUT_WIDTH = 0.85D;
	/** Counterspell: between these ticks no spell is cast near him. */
	public static final int COUNTER_FROM = 9, COUNTER_TO = 52, COUNTER_END = 60, COUNTER_HIT_END = 26;
	public static final double COUNTER_REACH = 26.0D;
	/** Veil: he is gone at VEIL_GO and there again at VEIL_BACK; what he leaves behind bursts at VEIL_BURST. */
	public static final int VEIL_GO = 6, VEIL_BACK = 10, VEIL_BURST = 24, VEIL_END = 20;
	public static final double VEIL_RADIUS = 3.4D;
	public static final int MIRRORS_SPLIT = 14, MIRRORS_END = 28, MIRRORS_LAST = 260;
	public static final int DOMAIN_OPEN = 30, DOMAIN_END = 56, DOMAIN_LAST = 280, DOMAIN_EVERY = 24, DOMAIN_WARN = 22;
	public static final double DOMAIN_RADIUS = 18.0D, STRIKE_RADIUS = 2.4D;
	/** The beam: it gathers, is loosed, follows its target slowly, and ends. */
	public static final int BEAM_FIRE = 44, BEAM_STOP = 100, BEAM_END = 116;
	public static final double BEAM_LENGTH = 34.0D, BEAM_WIDTH = 1.25D, BEAM_TURN = 1.5D;
	/** Spells that must strike him while he gathers or looses the beam to throw it back at him. */
	public static final int BEAM_BREAK = 3;
	public static final int VEIL_WAIT = 70, MIRRORS_WAIT = 760, DOMAIN_WAIT = 900, BEAM_WAIT = 420;

	/** Blocks a tick: nobody is led as if he were faster than this. */
	public static final double FASTEST = 0.7D;

	/** What the ward stands: a spell it has no answer to takes WARD_WEAK of it, any other 1, and its own element none. */
	public static final int WARD_FULL = 6, WARD_WEAK = 2;
	/** How much of a blow goes through the ward. */
	public static final float WARD_SPELL = 0.5F, WARD_BLADE = 0.35F, OPEN = 1.25F;
	/** After it broke, until he can raise another. */
	public static final int WARD_AGAIN = 220;

	private static final Affinity[] WARDS = {Affinity.ARCANE, Affinity.FIRE, Affinity.ICE, Affinity.LIGHTNING};

	private ArcaneRules(){}

	/** How long a move lasts, or -1 for what has no end of its own. */
	public static int length(BossActions action, boolean enraged){
		switch (action){
		case RISING: return RISE_END;
		case ENRAGING: return ENRAGE_END;
		case STAGGERED: return STAGGER_END;
		case VOLLEY: return VOLLEY_FIRST + VOLLEY_EVERY * lances(enraged) + 10;
		case RUNE_CUT: return CUT_FIRST + CUT_EVERY * cuts(enraged) + CUT_WARN + 6;
		case COUNTER: return COUNTER_END;
		case VEIL: return VEIL_END;
		case MIRRORS: return MIRRORS_END;
		case DOMAIN: return DOMAIN_END;
		case BEAM: return BEAM_END;
		default: return -1;
		}
	}

	public static int lances(boolean enraged){
		return enraged ? 8 : 5;
	}

	public static int cuts(boolean enraged){
		return enraged ? 5 : 3;
	}

	/** Pause between two moves. */
	public static int pause(boolean enraged){
		return enraged ? 14 : 24;
	}

	/** Which of the four long moves are ready, and what is going on. */
	public static final class State {
		public boolean enraged, veil, mirrors, domain, beam;
		/** His reflections, or his domain, are there now. */
		public boolean split, inside;
	}

	/** What he does next. roll is 0..1. Never the same move twice in a row. Null: he cannot reach, he comes closer. */
	public static BossActions choose(double distance, State s, BossActions last, double roll){
		if (distance > 30.0D) return null;
		if (s.enraged && s.domain && !s.split && !s.inside) return BossActions.DOMAIN;
		boolean near = distance < 4.5D, free = s.enraged && !s.split;
		BossActions[] moves = {BossActions.VOLLEY, BossActions.RUNE_CUT, BossActions.COUNTER, BossActions.VEIL, BossActions.MIRRORS, BossActions.BEAM};
		double[] weights = {near ? 1 : 4, near ? 1 : 4, s.split ? 0 : 2.5D, s.split || !s.veil ? 0 : near ? 6 : 1, free && !s.inside && s.mirrors ? 5 : 0, free && s.beam && distance > 4.0D ? 5 : 0};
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

	// ---------------------------------------------------------------- the ward

	/** Whether this element has the better of that ward: its direct opposite, or a major one, as the affinities of the mod say. */
	public static boolean breaks(Affinity ward, Affinity spell){
		if (ward == Affinity.NONE || spell == Affinity.NONE || ward == spell) return false;
		if (ward.getOpposingAffinity() == spell) return true;
		for (Affinity a : ward.getMajorOpposingAffinities()) if (a == spell) return true;
		return false;
	}

	/** What is left of the ward after a spell. */
	public static int worn(int left, Affinity ward, Affinity spell){
		if (spell == ward) return left;
		return Math.max(0, left - (breaks(ward, spell) ? WARD_WEAK : 1));
	}

	/** The next ward: against what he was struck with the most, when he can wear it; never the one that just broke. */
	public static Affinity nextWard(Affinity broken, Affinity most, double roll){
		if (most != Affinity.NONE && most != broken) return most;
		int start = (int)(clamp(roll) * 0.999999D * WARDS.length);
		for (int i = 0; i < WARDS.length; i++) if (WARDS[(start + i) % WARDS.length] != broken) return WARDS[(start + i) % WARDS.length];
		return Affinity.ARCANE;
	}

	// ---------------------------------------------------------------- places

	/** Where the seal of a lance opens: a fan behind his shoulders. Yaw in degrees. */
	public static double[] portal(int i, int count, double x, double y, double z, double yaw){
		double side = count < 2 ? 0 : i / (count - 1.0D) * 2.0D - 1.0D, a = Math.toRadians(yaw), fx = -Math.sin(a), fz = Math.cos(a), wide = 1.0D + 0.42D * count;
		return new double[]{x - fz * side * wide - fx * (1.1D - 0.5D * Math.abs(side)), y + 3.1D + 1.7D * Math.cos(side * Math.PI / 2.0D), z + fx * side * wide - fz * (1.1D - 0.5D * Math.abs(side))};
	}

	/** Tick, since the volley began, at which a lance goes. The outer ones go first. */
	public static int fires(int i, int count){
		int order = i % 2 == 0 ? i / 2 : count - 1 - i / 2;
		return VOLLEY_FIRST + VOLLEY_EVERY * order;
	}

	/** Distance from a point to a segment that runs both ways from a point along a unit direction, on the ground plane. */
	public static double off(double px, double pz, double x, double z, double dx, double dz, double half){
		double along = Math.max(-half, Math.min(half, (px - x) * dx + (pz - z) * dz));
		return Math.hypot(px - x - dx * along, pz - z - dz * along);
	}

	/** What he knows of someone, x, z, and the blocks a tick along both, a tick later. Leaps are not steps. */
	public static double[] seen(double[] was, double x, double z){
		double dx = x - was[0], dz = z - was[1], run = Math.hypot(dx, dz);
		if (run > 3.0D) return new double[]{x, z, 0, 0};
		double k = run > FASTEST ? FASTEST / run : 1;
		return new double[]{x, z, was[2] * 0.4D + dx * k * 0.6D, was[3] * 0.4D + dz * k * 0.6D};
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

	public static double clamp(double value){
		return Double.isNaN(value) ? 0.0D : Math.max(0.0D, Math.min(1.0D, value));
	}
}

package am2.bosses.lightning;

import am2.bosses.BossActions;
import am2.bosses.magic.SpellElement;

/**
 * The timing, the reach and the choices of the Lightning Guardian, with nothing of the game in them so they can be
 * tested. Times are in ticks since the move began. The server hurts by them and the client draws by them.
 */
public final class LightningRules {
	/** Appearing: untouchable. One bolt lights each drum, then the body comes together, and his name is said. */
	public static final int RISE_END = 116, RISE_FIRST = 14, RISE_EVERY = 9, RISE_BODY = 66, RISE_NAME = 90;
	/** Half of his life gone: untouchable while the storm changes colour. */
	public static final int ENRAGE_END = 58, ENRAGE_BURST = 36;
	public static final int DIE_FIRST = 18, DIE_EVERY = 13, DIE_BURST = 112, DIE_END = 132;
	public static final int STAGGER_END = 84;
	/** Ticks between two blows that count: usually, and while he is staggered. */
	public static final int PAUSE = 26, PAUSE_OPEN = 16;

	/** His drums, and what they hold: two marks each. */
	public static final int DRUMS = 6, FULL = DRUMS * 2;
	/** Ticks in which the storm gives him one mark back. */
	public static final int RECHARGE = 50;
	/** How much of a blow full drums hold back, and how much more he takes with none. */
	public static final float SHIELD = 0.5F, OPEN = 1.25F;

	/** Thunder lances: a mark on the ground, and STRIKE_WARN later the lance is there. It is thrown STRIKE_FLIGHT before that. */
	public static final int STRIKE_FIRST = 6, STRIKE_EVERY = 8, STRIKE_WARN = 13, STRIKE_FLIGHT = 3;
	public static final double STRIKE_RADIUS = 1.7D, STRIKE_REACH = 34.0D;
	/** Static: as the old one, a cloud, a circle of eight blocks and a discharge at each of these ticks. */
	public static final int STATIC_CLOUD = 20, STATIC_END = 112;
	public static final int[] STATIC = {75, 90, 105};
	public static final double STATIC_RADIUS = 8.0D;
	/** The lightning rod, as the old one: taken, lifted, burnt, thrown down, and a bolt from the sky after it. */
	public static final int ROD_GRAB = 25, ROD_TOP = 85, ROD_BURN = 115, ROD_THROW = 150, ROD_BOLT = 165, ROD_END = 176;
	public static final double ROD_HEIGHT = 6.0D, ROD_REACH = 22.0D;
	/** Spells that must reach him while he holds someone up, so that he lets go. */
	public static final int ROD_BREAK = 2;
	/** Lightning runes on the ground. */
	public static final int RUNE_CAST = 16, RUNES_END = 32, RUNE_ARM = 18, RUNE_LAST = 170;
	public static final double RUNE_RADIUS = 1.5D;
	/** One that is set off lights the others: ticks until the first of them, and between them. */
	public static final int RUNE_FUSE = 10, RUNE_NEXT = 6;
	/** Scrambled synapses: a ring along the ground that is jumped over. */
	public static final int RING_GO = 26, RING_END = 44, RING_SCRAMBLE = 200, RING_ECHO = 15;
	public static final double RING_START = 1.6D, RING_SPEED = 0.62D, RING_REACH = 17.0D, RING_HEIGHT = 0.55D;
	/** Lightning step: a line is drawn, and he is at its other end. */
	public static final int STEP_FIRST = 6, STEP_WARN = 14, STEP_EVERY = 19;
	public static final double STEP_WIDTH = 1.3D, STEP_LONG = 18.0D;
	/** Judgement of thunder: he rises, bolts rain, four rods come up, and the spear falls on everything else. */
	public static final int JUDGE_UP = 22, JUDGE_RAIN = 26, JUDGE_EVERY = 12, JUDGE_RODS = 74, JUDGE_FALL = 146, JUDGE_END = 172;
	public static final double JUDGE_HEIGHT = 8.0D, JUDGE_RADIUS = 20.0D, SHELTER = 6.0D, SHELTER_RADIUS = 2.6D;

	public static final int STATIC_WAIT = 90, RUNES_WAIT = 200, RING_WAIT = 300, STEP_WAIT = 70, JUDGE_WAIT = 900;

	private LightningRules(){}

	/** How long a move lasts, or -1 for what has no end of its own. */
	public static int length(BossActions action, boolean enraged, int bolts){
		switch (action){
		case RISING: return RISE_END;
		case ENRAGING: return ENRAGE_END;
		case STAGGERED: return STAGGER_END;
		case STRIKE: return STRIKE_FIRST + STRIKE_EVERY * (bolts - 1) + STRIKE_WARN + 8;
		case CHARGE: return STATIC_END;
		case LONG_CASTING: return ROD_END;
		case CASTING: return RUNES_END;
		case SMASH: return RING_END;
		case SPINNING: return STEP_FIRST + STEP_EVERY * steps(enraged) + 6;
		case JUDGEMENT: return JUDGE_END;
		default: return -1;
		}
	}

	/** How many lances: the more drums are lit, the more. */
	public static int bolts(int charge, boolean enraged){
		return 2 + Math.max(0, Math.min(FULL, charge)) / 5 + (enraged ? 1 : 0);
	}

	public static int runes(boolean enraged){
		return enraged ? 5 : 3;
	}

	public static int steps(boolean enraged){
		return enraged ? 4 : 1;
	}

	/** Pause between two moves. */
	public static int pause(boolean enraged){
		return enraged ? 14 : 24;
	}

	/** The old one waited less the less life it had left. */
	public static int rodWait(double life){
		return (int)(500 * (clamp(life) + 0.1D));
	}

	/** Which of the long moves are ready. */
	public static final class State {
		public boolean enraged, stat, rod, runes, ring, step, judgement;
	}

	/** What he does next. roll is 0..1. Never the same move twice in a row. Null: he cannot reach, he comes closer. */
	public static BossActions choose(double distance, State s, BossActions last, double roll){
		if (distance > STRIKE_REACH - 6) return null;
		if (s.enraged && s.judgement) return BossActions.JUDGEMENT;
		boolean near = distance < STATIC_RADIUS;
		BossActions[] moves = {BossActions.STRIKE, BossActions.CHARGE, BossActions.LONG_CASTING, BossActions.CASTING, BossActions.SMASH, BossActions.SPINNING};
		double[] weights = {near ? 3 : 5, near && s.stat ? 4 : 0, s.rod && distance < ROD_REACH - 4 ? 5 : 0, s.runes ? 3 : 0, s.ring && distance < RING_REACH - 3 ? 3 : 0, s.step && distance > 3.0D ? near ? 2 : 4 : 0};
		double sum = 0;
		for (int i = 0; i < moves.length; i++){
			if (moves[i] == last) weights[i] = 0;
			sum += weights[i];
		}
		if (sum <= 0) return last == BossActions.STRIKE ? null : BossActions.STRIKE;
		double at = clamp(roll) * 0.999999D * sum;
		for (int i = 0; i < moves.length; i++){
			if (at < weights[i]) return moves[i];
			at -= weights[i];
		}
		return null;
	}

	// ---------------------------------------------------------------- the drums

	/** How many marks a blow puts out. Below zero: it lights them. Lightning's opposites are those of its affinity: ice, water, earth and ender. */
	public static int drains(SpellElement element){
		switch (element){
		case LIGHTNING: return -2;
		case FROST:
		case WATER:
		case EARTH:
		case DARK: return 3;
		case NONE: return 1;
		default: return 2;
		}
	}

	/** How much of a blow gets past the drums that are lit. */
	public static float past(int charge){
		return 1.0F - SHIELD * Math.max(0, Math.min(FULL, charge)) / FULL;
	}

	/** Lit marks of one drum: 0, 1 or 2. The first one is on top. */
	public static int marks(int charge, int drum){
		return Math.max(0, Math.min(2, charge - drum * 2));
	}

	// ---------------------------------------------------------------- places

	/** How far the ring has run, this many ticks after it left. */
	public static double ring(double ticks){
		return RING_START + RING_SPEED * Math.max(0, ticks);
	}

	/** Where a rune is laid: the first under his target, the others around it. */
	public static double[] rune(int i, int count, double x, double z, double turn){
		if (i == 0) return new double[]{x, z};
		double a = turn + (i - 1) * Math.PI * 2 / (count - 1), r = 3.4D;
		return new double[]{x + Math.cos(a) * r, z + Math.sin(a) * r};
	}

	/** The four rods of the judgement. */
	public static double[] shelter(int i, double x, double z, double turn){
		double a = turn + i * Math.PI / 2;
		return new double[]{x + Math.cos(a) * SHELTER, z + Math.sin(a) * SHELTER};
	}

	/** Ticks until the rune that is this far down the line goes off, once another one did. */
	public static int fuse(int place){
		return RUNE_FUSE + RUNE_NEXT * place;
	}

	/** How many ticks of someone's walk are remembered, and the fastest that is believed. */
	public static final int WATCHED = 5;
	private static final double FASTEST = 0.7D;

	/** Blocks a tick along x and z, from the places of the last ticks: x, z, the newest first. */
	public static double[] pace(double[] places){
		int last = places.length - 2;
		double x = (places[0] - places[last]) * 2 / last, z = (places[1] - places[last + 1]) * 2 / last, fast = Math.hypot(x, z);
		return fast <= FASTEST ? new double[]{x, z} : new double[]{x / fast * FASTEST, z / fast * FASTEST};
	}

	/** Distance from a point to the segment between two others, on the ground plane. */
	public static double off(double px, double pz, double ax, double az, double bx, double bz){
		double dx = bx - ax, dz = bz - az, length = dx * dx + dz * dz, k = length < 1.0E-9D ? 0 : clamp(((px - ax) * dx + (pz - az) * dz) / length);
		return Math.hypot(px - ax - dx * k, pz - az - dz * k);
	}

	/** How high he is above the ground while he judges. */
	public static double height(double tick){
		if (tick <= 0 || tick >= JUDGE_END) return 0;
		double up = clamp(tick / JUDGE_UP), down = clamp((JUDGE_END - tick) / 16.0D);
		return JUDGE_HEIGHT * up * up * (3 - 2 * up) * down * down * (3 - 2 * down);
	}

	public static double clamp(double value){
		return Double.isNaN(value) ? 0.0D : Math.max(0.0D, Math.min(1.0D, value));
	}
}

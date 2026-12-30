package am2.bosses.life;

import am2.bosses.BossActions;
import am2.bosses.magic.SpellElement;

/**
 * The timing, the reach and the choices of the Life Guardian, with nothing of the game in them so they can be tested.
 * Times are in ticks since the move began. The server hurts by them and the client draws by them.
 */
public final class LifeRules {
	/** Appearing: untouchable. The seed opens at RISE_OPEN and its name is said. */
	public static final int RISE_END = 124, RISE_OPEN = 100;
	/** Half of its life gone: it closes into an egg, untouchable, and hatches at ENRAGE_BURST. */
	public static final int ENRAGE_END = 66, ENRAGE_BURST = 44;
	/** The seed falls at DIE_FALL, the tree of light flowers at DIE_BURST. */
	public static final int DIE_END = 170, DIE_FALL = 44, DIE_BURST = 122;
	public static final int STAGGER_END = 90;
	/** Ticks between two blows that count: usually, and while it is staggered. */
	public static final int PAUSE = 22, PAUSE_OPEN = 16;
	public static final float OPEN = 1.25F;

	/** Children: they come at SUMMON_AT. As before, ten seconds go by until it calls others. */
	public static final int SUMMON_AT = 24, SUMMON_END = 40, SUMMON_WAIT = 200;
	/** Ticks a blow needs to run along a thread before the next one can. */
	public static final int THREAD_PAUSE = 10;
	/** Dispel cuts the threads for this long, and cannot cut them again until THREAD_AGAIN has gone by. */
	public static final int THREAD_CUT = 160, THREAD_AGAIN = 400;
	/** The life of a fallen child goes back to it in this time, unless someone touches it first. */
	public static final int SOUL_TIME = 70;
	public static final float SOUL_HEAL = 6, SOUL_GIFT = 4;
	public static final double SOUL_REACH = 1.7D;

	/** Seeds: thrown one by one, each lands SEED_FLY ticks later. */
	public static final int SEED_FIRST = 14, SEED_EVERY = 4, SEED_FLY = 24;
	public static final double SEED_RADIUS = 2.6D, SEED_HIGH = 6.0D;
	/** Heartbeats: rings over the ground that one jumps over. They come in pairs, as a heart beats. */
	private static final int[] BEATS = {20, 34, 62, 76, 104, 118};
	public static final double BEAT_SPEED = 0.8D, BEAT_REACH = 17.0D, BEAT_WIDTH = 0.8D, BEAT_HIGH = 0.75D;
	/** Its wings close on whoever is near. */
	public static final int CLAP_AT = 13, CLAP_END = 28;
	public static final double CLAP_REACH = 6.0D;
	/** Rebirth: it opens and heals, and anyone can reach its heart. RENEW_BREAK points of blows stop it. */
	public static final int RENEW_FROM = 18, RENEW_EVERY = 8, RENEW_TO = 100, RENEW_END = 112, RENEW_BREAK = 4, RENEW_WAIT = 420;
	public static final float RENEW_HEAL = 3;
	/** The red thread: it ties someone at TIE_AT and drinks from them. */
	public static final int TIE_AT = 18, TIE_EVERY = 10, TIE_TO = 122, TIE_END = 132, TIE_BREAK = 3, TIE_WAIT = 360;
	public static final double TIE_REACH = 15.0D;
	/** Feathers: they hang in the sky and fall in waves, each FEATHER_WARN ticks after its mark. */
	public static final int FEATHER_FIRST = 34, FEATHER_EVERY = 14, FEATHER_WAVES = 6, FEATHER_WARN = 24, FEATHER_WAIT = 700;
	public static final double FEATHER_RADIUS = 1.9D, FEATHER_FIELD = 14.0D;
	/** The last feather is as big as a tower and falls on whoever it fights, SPEAR_WARN ticks after its mark. */
	public static final int SPEAR_AT = FEATHER_FIRST + FEATHER_EVERY * FEATHER_WAVES + 4, SPEAR_WARN = 36;
	public static final double SPEAR_RADIUS = 4.2D;

	/** How high its heart is over its feet. */
	public static final double HEART = 2.5D;

	/** Of its barrier. */
	public static final int COLOUR = 0xFFD45C;

	private LifeRules(){}

	/** How long a move lasts, or -1 for what has no end of its own. */
	public static int length(BossActions action, boolean enraged){
		switch (action){
		case RISING: return RISE_END;
		case ENRAGING: return ENRAGE_END;
		case STAGGERED: return STAGGER_END;
		case CLONE: return SUMMON_END;
		case VOLLEY: return SEED_FIRST + SEED_EVERY * seeds(enraged) + 16;
		case SMASH: return beat(beats(enraged) - 1) + 18;
		case SHIELD_BASH: return CLAP_END;
		case LONG_CASTING: return RENEW_END;
		case BEAM: return TIE_END;
		case JUDGEMENT: return SPEAR_AT + SPEAR_WARN + 16;
		default: return -1;
		}
	}

	public static int seeds(boolean enraged){
		return enraged ? 7 : 4;
	}

	/** Three as before; four, and small ones, once it is enraged. */
	public static int children(boolean enraged){
		return enraged ? 4 : 3;
	}

	public static int beats(boolean enraged){
		return enraged ? BEATS.length : 4;
	}

	public static int beat(int i){
		return BEATS[i];
	}

	/** Pause between two moves. */
	public static int pause(boolean enraged){
		return enraged ? 14 : 26;
	}

	public static final class State {
		public boolean enraged, hurt, summon, renew, tie, feathers;
		/** How many children are alive. */
		public int children;
	}

	/** What it does next. roll is 0..1. Never the same move twice in a row. Null: it cannot reach, it comes closer. */
	public static BossActions choose(double distance, State s, BossActions last, double roll){
		if (distance > 30.0D) return null;
		// it hardly ever fights alone
		if (s.children == 0 && s.summon) return BossActions.CLONE;
		if (s.enraged && s.feathers) return BossActions.JUDGEMENT;
		boolean near = distance < CLAP_REACH - 1.0D;
		BossActions[] moves = {BossActions.VOLLEY, BossActions.SMASH, BossActions.SHIELD_BASH, BossActions.LONG_CASTING, BossActions.BEAM};
		double[] weights = {near ? 2 : 4, 3, near ? 7 : 0, s.hurt && s.renew ? 4 : 0, s.enraged && s.tie && distance < TIE_REACH - 3.0D ? 5 : 0};
		double sum = 0;
		for (int i = 0; i < moves.length; i++){
			if (moves[i] == last) weights[i] = 0;
			sum += weights[i];
		}
		double at = clamp(roll) * 0.999999D * sum;
		for (int i = 0; i < moves.length; i++){
			if (at < weights[i]) return moves[i];
			at -= weights[i];
		}
		return null;
	}

	/** What a blow is worth against its rebirth: death, and what the affinities of the mod set against life, are worth two. */
	public static int harm(SpellElement element){
		switch (element){
		case HOLY: return 0;
		case DARK:
		case ARCANE:
		case FROST:
		case FIRE:
		case EARTH: return 2;
		default: return 1;
		}
	}

	/** The note of each beat of its rebirth, in semitones, up a scale without half steps. */
	public static int note(int beat){
		int[] scale = {0, 2, 4, 7, 9};
		return -9 + 12 * (beat / scale.length) + scale[beat % scale.length];
	}

	/** Where someone was and how far they went each tick, x, z, x, z, after another tick. A leap of a teleport is not a step. */
	public static double[] step(double[] before, double x, double z){
		double dx = x - before[0], dz = z - before[1];
		if (dx * dx + dz * dz > 4.0D) dx = dz = 0;
		return new double[]{x, z, before[2] * 0.6D + dx * 0.4D, before[3] * 0.6D + dz * 0.4D};
	}

	// ---------------------------------------------------------------- places

	/** Where a seed is, k going from 0 to 1. */
	public static double[] seed(double[] from, double[] to, double k){
		double c = clamp(k);
		return new double[]{from[0] + (to[0] - from[0]) * c, from[1] + (to[1] - from[1]) * c + SEED_HIGH * 4.0D * c * (1.0D - c), from[2] + (to[2] - from[2]) * c};
	}

	/** How far a beat has gone, in blocks, some ticks after it. */
	public static double ring(double ticks){
		return 1.0D + BEAT_SPEED * ticks;
	}

	/** Whether a beat touches someone this far from its middle and this high over the ground. */
	public static boolean struck(double ticks, double distance, double high){
		double r = ring(ticks);
		return r <= BEAT_REACH && Math.abs(distance - r) <= BEAT_WIDTH && high < BEAT_HIGH;
	}

	/** The way of a life going back: slow at first, so that there is time to catch it. */
	public static double soul(double k){
		double c = clamp(k);
		return c * c * (0.6D + 0.4D * c);
	}

	/** Marks of one wave of feathers around a middle: a ring that turns from one wave to the next, x and z of each. */
	public static double[][] wave(int wave, double turn){
		double r = wave % 2 == 0 ? 4.5D : 9.5D;
		int n = wave % 2 == 0 ? 6 : 11;
		double[][] out = new double[n][];
		for (int i = 0; i < n; i++){
			double a = turn + wave * 0.7D + Math.PI * 2 * i / n;
			out[i] = new double[]{Math.cos(a) * r, Math.sin(a) * r};
		}
		return out;
	}

	public static double clamp(double value){
		return Double.isNaN(value) ? 0.0D : Math.max(0.0D, Math.min(1.0D, value));
	}
}

package am2.bosses.ender;

import am2.bosses.BossActions;

/**
 * The timing, the reach and the choices of the Ender Guardian, with nothing of the game in them so they can be tested.
 * Times are in ticks since the move began. The server hurts by them and the client draws by them.
 * His moves are the old ones, under the names they always had in BossActions: SPINNING is Shadowstep, STRIKE the wave,
 * LAUNCHING the bolts, SMASH the torrent, LONG_CASTING the roar, SHIELD_BASH the cocoon, CHARGE the rush, CASTING the
 * Hands of the Dead, which had been left out of the game. JUDGEMENT is the Eye of the End, of his second phase, as are
 * RUNE_CUT, the Claws of the Abyss, and VOLLEY, the Fall of the Pillars. DOMAIN, the End of All, is of his third.
 */
public final class EnderRules {
	/** He is larger than any other Guardian, and so is his arena: how much larger than his model, and in his last phase. */
	public static final double SIZE = 1.6D, SIZE_LAST = 2.3D;
	public static final double ARENA = 28.0D;

	/** Appearing: untouchable. He roars, and his name is said, at RISE_OPEN. */
	public static final int RISE_OUT = 52, RISE_OPEN = 88, RISE_END = 116;
	public static final int ENRAGE_BURST = 34, ENRAGE_END = 56;
	public static final int DIE_BURST = 112, DIE_END = 134;
	public static final int STAGGER_END = 70;
	/** Ticks between two blows that count: usually, and while he is open. */
	public static final int PAUSE = 22, PAUSE_OPEN = 16;
	public static final float OPEN = 1.25F;

	/** What he was struck with last does nothing until something else strikes him, or until this many ticks pass. */
	public static final int REMEMBERS = 160;
	/** From this many repeats on it even heals him. */
	public static final int FEEDS = 5;

	/** Shadowstep: into the ground, out of it behind his target, and the claw. A blow while he comes out opens him. */
	public static final int STEP_GO = 7, STEP_OUT = 19, STEP_CLAW = 28, STEP_END = 42;
	/** In his last phase he goes into the ground a second time, this soon after the first claw. */
	public static final int STEP_AGAIN = 34;
	public static final double STEP_BEHIND = 4.0D, CLAW_REACH = 7.5D;
	/** Wing beats: each throws a crescent. */
	public static final int WAVE_FIRST = 14, WAVE_EVERY = 12;
	public static final double WAVE_SPEED = 1.35D, WAVE_LENGTH = 46.0D, WAVE_HALF = 4.6D, WAVE_THICK = 0.35D, WAVE_CUTS = 1.25D;
	/** Pearls: they gather around him and leave one by one. */
	public static final int PEARL_FIRST = 18, PEARL_EVERY = 6;
	public static final double PEARL_SPEED = 1.2D, PEARL_LENGTH = 56.0D, PEARL_RADIUS = 0.75D;
	/** The torrent, now a black hole over him: it draws in whoever is near, with their mana and their life. */
	public static final int HOLE_OPEN = 24, HOLE_STOP = 114, HOLE_END = 128, HOLE_EVERY = 10, HOLE_BREAK = 3;
	public static final double HOLE_REACH = 24.0D, HOLE_NEAR = 6.0D, HOLE_HIGH = 12.5D, HOLE_BURST = 13.0D;
	public static final int ROAR_AT = 33, ROAR_END = 60;
	public static final double ROAR_REACH = 18.0D;
	public static final int COCOON_FROM = 6, COCOON_BURST = 48, COCOON_END = 62;
	public static final double COCOON_RADIUS = 11.0D;
	/** The rush: he goes up, a lane is marked, and he passes along it. At the end his claws are stuck in the ground. */
	public static final int RUSH_UP = 14, RUSH_WARN = 24, RUSH_PASS = 7, RUSH_EVERY = 34, RUSH_STUCK = 34;
	public static final double RUSH_HALF = 22.0D, RUSH_WIDTH = 3.2D;
	public static final int HANDS_FIRST = 10, HANDS_EVERY = 14, HANDS_WARN = 28;
	public static final double HANDS_RADIUS = 4.2D, HANDS_HIGH = 0.9D;
	/** The Eye: whoever looks at it when it is open is struck. A look is within this many degrees of it. */
	public static final int EYE_FIRST = 14, EYE_OPEN = 34, EYE_EVERY = 48, EYE_COUNT = 3;
	public static final double EYE_ANGLE = 50.0D, EYE_HIGH = 9.0D, EYE_FAR = 14.0D, EYE_SIZE = 1.9D;

	/** Five gashes as long as the arena, side by side; each time they come from another side. */
	public static final int GASH_FIRST = 16, GASH_EVERY = 36, GASH_WARN = 30, GASH_COUNT = 3, GASH_LINES = 5;
	public static final double GASH_HALF = 32.0D, GASH_WIDTH = 2.7D, GASH_APART = 9.5D;
	/** The pillars of the End fall where their circles are. */
	public static final int PILLAR_FIRST = 18, PILLAR_EVERY = 4, PILLAR_COUNT = 18, PILLAR_WARN = 34, PILLAR_STANDS = 36;
	public static final double PILLAR_RADIUS = 4.4D, PILLAR_HALF = 2.2D;
	/** The End of All: he goes up in the middle, four pillars fall and stay, and what is not behind one of them is gone. */
	public static final int LAST_UP = 28, LAST_PILLARS = 34, LAST_PULL = 70, LAST_FALLS = 176, LAST_BLAST = 190, LAST_END = 216, LAST_SHELTERS = 4, LAST_BREAK = 5;
	public static final double LAST_HOVER = 6.0D, LAST_HIGH = 30.0D, LAST_REACH = 40.0D, SHELTER_FAR = 13.5D, SHELTER_WIDTH = 2.7D;
	/** In his last phase the hands are giants'. */
	public static final int HANDS_BIG_WARN = 42;
	public static final double HANDS_BIG = 8.5D;
	/** From this part of his life on he is in his last phase. */
	public static final float LAST_PHASE = 0.25F;

	public static final int GASH_WAIT = 340, PILLAR_WAIT = 420, LAST_WAIT = 1100;
	public static final int HOLE_WAIT = 520, ROAR_WAIT = 260, COCOON_WAIT = 400, RUSH_WAIT = 200, HANDS_WAIT = 180, EYE_WAIT = 620;

	private EnderRules(){}

	public static int waves(boolean enraged){
		return enraged ? 5 : 3;
	}

	public static int pearls(boolean enraged){
		return enraged ? 6 : 4;
	}

	public static int passes(boolean enraged){
		return enraged ? 3 : 1;
	}

	public static int hands(boolean enraged){
		return enraged ? 5 : 3;
	}

	/** How long a move lasts, or -1 for what has no end of its own. */
	public static int length(BossActions action, boolean enraged){
		switch (action){
		case RISING: return RISE_END;
		case ENRAGING: return ENRAGE_END;
		case STAGGERED: return STAGGER_END;
		case SPINNING: return STEP_END;
		case STRIKE: return WAVE_FIRST + WAVE_EVERY * waves(enraged) + 10;
		case LAUNCHING: return PEARL_FIRST + PEARL_EVERY * pearls(enraged) + 10;
		case SMASH: return HOLE_END;
		case LONG_CASTING: return ROAR_END;
		case SHIELD_BASH: return COCOON_END;
		case CHARGE: return stuck(enraged) + RUSH_STUCK;
		case CASTING: return HANDS_FIRST + HANDS_EVERY * hands(enraged) + HANDS_WARN;
		case RUNE_CUT: return GASH_FIRST + GASH_EVERY * (GASH_COUNT - 1) + GASH_WARN + 14;
		case VOLLEY: return PILLAR_FIRST + PILLAR_EVERY * (PILLAR_COUNT - 1) + PILLAR_WARN + 10;
		case DOMAIN: return LAST_END;
		case JUDGEMENT: return EYE_FIRST + EYE_EVERY * EYE_COUNT + 6;
		default: return -1;
		}
	}

	/** When a pass begins, and its lane is shown. */
	public static int lane(int pass){
		return RUSH_UP + pass * RUSH_EVERY;
	}

	/** When he comes down after the last pass. */
	public static int stuck(boolean enraged){
		return lane(passes(enraged) - 1) + RUSH_WARN + RUSH_PASS;
	}

	/** Which pass of the rush he is on now, 0..1 along its lane, or -1 when he is not to be seen. 2 when it is over. */
	public static double along(double tick, boolean enraged){
		if (tick < RUSH_UP) return 0;
		if (tick >= stuck(enraged)) return 2;
		double since = (tick - RUSH_UP) % RUSH_EVERY - RUSH_WARN;
		return since < 0 || since > RUSH_PASS ? -1 : Math.max(1.0E-3D, since / RUSH_PASS);
	}

	/** Whether nothing of him is in the world to be struck at this tick of this move. */
	public static boolean away(BossActions action, double tick, boolean enraged){
		return action == BossActions.SPINNING && tick >= STEP_GO && tick < STEP_OUT || action == BossActions.CHARGE && tick >= RUSH_UP && tick < stuck(enraged);
	}

	/** Coming out behind someone, before the claw falls: the moment to turn around and strike. */
	public static boolean parry(BossActions action, double tick){
		return action == BossActions.SPINNING && tick >= STEP_OUT && tick <= STEP_CLAW;
	}

	/** After he rose or changed: his name still covers the screen, and the name of a move would be lost in it. */
	public static final int PAUSE_NAMED = 44;

	/** What stands between two moves. */
	public static int pause(boolean enraged){
		return enraged ? 12 : 22;
	}

	/** Which moves are ready, and what just happened. */
	public static final class State {
		public boolean enraged, hole, roar, cocoon, rush, hands, eye, gash, pillars, last;
		/** Struck in the last two seconds. */
		public boolean struck;
	}

	/** What he does next. roll is 0..1. Never the same move twice in a row. Null: he is too far, he comes closer. */
	public static BossActions choose(double distance, State s, BossActions last, double roll){
		if (distance > 52.0D) return null;
		if (s.enraged && s.last) return BossActions.DOMAIN;
		if (s.enraged && s.eye) return BossActions.JUDGEMENT;
		boolean near = distance < 8.0D;
		BossActions[] moves = {BossActions.SPINNING, BossActions.STRIKE, BossActions.LAUNCHING, BossActions.SMASH, BossActions.LONG_CASTING, BossActions.SHIELD_BASH, BossActions.CHARGE, BossActions.CASTING, BossActions.RUNE_CUT, BossActions.VOLLEY};
		double[] weights = {near ? 3 : 6, near ? 2 : 4, near ? 1 : 4, s.hole ? 5 : 0, s.roar && distance < ROAR_REACH ? near ? 6 : 3 : 0, s.cocoon && s.struck ? 6 : 0, s.rush && distance > 6.0D ? 5 : 0, s.hands ? 4 : 0, s.enraged && s.gash ? 9 : 0, s.enraged && s.pillars ? 8 : 0};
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

	/** Whether someone who looks this way (unit vector) meets an eye that far away in x, y and z. */
	public static boolean meets(double lx, double ly, double lz, double dx, double dy, double dz){
		double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
		return length < 0.01D || (lx * dx + ly * dy + lz * dz) / length > Math.cos(Math.toRadians(EYE_ANGLE));
	}

	/** The End of All: when one of its breaths ends. */
	public static boolean beat(int tick){
		return tick == LAST_PULL + 30 || tick == LAST_PULL + 70;
	}

	/** Whether a pillar at sx, sz stands between the middle and someone, near enough to the straight way to hide them. */
	public static boolean sheltered(double px, double pz, double cx, double cz, double sx, double sz){
		return Math.hypot(px - cx, pz - cz) > Math.hypot(sx - cx, sz - cz) - 0.5D && off(sx, sz, cx, cz, px, pz) < SHELTER_WIDTH;
	}

	/** Distance from a point to a segment, on the ground plane. */
	public static double off(double px, double pz, double x0, double z0, double x1, double z1){
		double dx = x1 - x0, dz = z1 - z0, k = clamp(((px - x0) * dx + (pz - z0) * dz) / Math.max(1.0E-6D, dx * dx + dz * dz));
		return Math.hypot(px - x0 - dx * k, pz - z0 - dz * k);
	}

	public static double clamp(double value){
		return Double.isNaN(value) ? 0.0D : Math.max(0.0D, Math.min(1.0D, value));
	}
}

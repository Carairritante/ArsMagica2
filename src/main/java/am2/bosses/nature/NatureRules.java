package am2.bosses.nature;

import am2.bosses.BossActions;
import am2.bosses.magic.SpellElement;

/**
 * The timing, the reach and the choices of the Nature Guardian, with nothing of the game in them so they can be tested.
 * Times are in ticks since the move began. The server hurts by them and the client draws by them.
 * His moves have the names that BossActions already had: roots are FISSURE, going under the ground is VEIL, the garden
 * is DOMAIN and the last harvest is JUDGEMENT.
 */
public final class NatureRules {
	/** Appearing: untouchable. The bud opens at RISE_OPEN and his name is said. */
	public static final int RISE_END = 126, RISE_OPEN = 98;
	/** Half of his life gone: untouchable while autumn comes. */
	public static final int ENRAGE_END = 62, ENRAGE_BURST = 38;
	public static final int DIE_END = 150, DIE_BURST = 116;
	public static final int STAGGER_END = 74;
	/** Ticks between two blows that count: usually, and while he is staggered. */
	public static final int PAUSE = 22, PAUSE_OPEN = 15;

	/** Three sweeps, a step with each; the last one lets a crescent go along the ground. */
	public static final int[] SWEEPS = {13, 25, 42};
	public static final int CRESCENT_WARN = 14, STRIKE_END = 60;
	public static final double SWEEP_REACH = 5.0D, CRESCENT_SPEED = 1.05D, CRESCENT_FAR = 22.0D, CRESCENT_HALF = 1.3D;
	/** The scythe goes out, around, and comes back to his hand. */
	public static final int THROW_GO = 16, THROW_END = 28, THROW_FLY = 48;
	public static final double SCYTHE_RADIUS = 1.7D, SCYTHE_WIDE = 4.6D;
	/** Without his scythe after it was sent back at him. */
	public static final int DISARMED = 100;
	public static final int SPIN_FROM = 14, SPIN_TO = 104, SPIN_END = 116;
	public static final double SPIN_RADIUS = 3.4D;
	/** Blows of frost that stop him while he spins. */
	public static final int SPIN_FREEZE = 2;
	public static final int CHARGE_GO = 18, CHARGE_FOR = 12, CHARGE_END = 48;
	public static final double CHARGE_SPEED = 1.05D, CHARGE_FAR = 12.6D;
	public static final int ROOTS_FIRST = 10, ROOTS_EVERY = 5, ROOTS_WARN = 18;
	public static final double ROOTS_RADIUS = 2.0D;
	/** Under the ground at BURROW_IN; where he comes out is settled at BURROW_AIM, and he does at BURROW_OUT. */
	public static final int BURROW_IN = 9, BURROW_AIM = 20, BURROW_OUT = 36, BURROW_END = 50;
	public static final double BURROW_RADIUS = 3.3D;
	public static final int BLOOM_SOW = 26, BLOOM_END = 46, BLOOM_LAST = 320, BLOOM_EVERY = 20;
	public static final float BLOOM_HEAL = 3.0F;
	/** The line is drawn at HARVEST_AIM and does not move after that. */
	public static final int HARVEST_AIM = 30, HARVEST_CUT = 58, HARVEST_END = 84;
	public static final double HARVEST_FAR = 34.0D, HARVEST_HALF = 2.3D;
	/** What breaks the harvest: fire counts for two. */
	public static final int HARVEST_BREAK = 4;
	public static final int CHARGE_WAIT = 70, SPIN_WAIT = 150, BURROW_WAIT = 160, BLOOM_WAIT = 900, HARVEST_WAIT = 460;

	/** The last third of his life is winter. */
	public static final float WINTER = 1.0F / 3.0F;
	/** ROCK_RAIN is the tree at the end of the world: its roots come down on whole slices of the ground, eight of them around it. Three times: when, and how long before that it is seen. */
	public static final int[] SLAMS = {68, 100, 140}, SLAM_WARN = {28, 28, 36};
	public static final int TREE_UP = 40, TREE_END = 164, TREE_BREAK = 7, TREE_WAIT = 520;
	public static final double TREE_FAR = 21.0D, TREE_BACK = 3.0D, SLICE = 45.0D;
	/** RUNE_CUT is the great scythe: twice around at the height of a knee. Whoever is close to him, or in the air, is not touched. */
	public static final int REAP_GROW = 12, REAP_FIRST = 38, REAP_LAP = 30, REAP_SECOND = 78, REAP_LAP2 = 24, REAP_END = 118, REAP_WAIT = 420;
	public static final double REAP_NEAR = 4.0D, REAP_FAR = 18.5D, REAP_JUMP = 0.5D;
	/** In winter the harvest falls on three lines. */
	public static final double HARVEST_FAN = 30.0D;

	/** What the shield stands, and how much of a blow goes through it. It covers him from the front. */
	public static final int SHIELD_FULL = 18, SHIELD_AGAIN = 280, SHIELD_WALL = 6;
	public static final double SHIELD_ANGLE = 75.0D;
	public static final float SHIELD_SPELL = 0.5F, SHIELD_BLADE = 0.3F, OPEN = 1.5F;

	private NatureRules(){}

	/** How long a move lasts, or -1 for what has no end of its own. */
	public static int length(BossActions action, boolean enraged){
		switch (action){
		case RISING: return RISE_END;
		case ENRAGING: return ENRAGE_END;
		case STAGGERED: return STAGGER_END;
		case STRIKE: return STRIKE_END;
		case THROWING_SICKLE: return THROW_END;
		case SPINNING: return SPIN_END;
		case SHIELD_BASH: return CHARGE_END;
		case FISSURE: return ROOTS_FIRST + ROOTS_EVERY * roots(enraged) + 10;
		case VEIL: return BURROW_END;
		case DOMAIN: return BLOOM_END;
		case JUDGEMENT: return HARVEST_END;
		case ROCK_RAIN: return TREE_END;
		case RUNE_CUT: return REAP_END;
		default: return -1;
		}
	}

	public static int roots(boolean enraged){
		return enraged ? 9 : 6;
	}

	/** Pause between two moves. */
	public static int pause(boolean enraged){
		return enraged ? 12 : 22;
	}

	/** What he can do now. */
	public static final class State {
		public boolean enraged, sees = true, scythe = true, shield = true, spin, charge, burrow, bloom, harvest, winter, tree, reap;
	}

	/** What he does next. roll is 0..1. Never the same move twice in a row. Null: he cannot reach, he comes closer. */
	public static BossActions choose(double distance, State s, BossActions last, double roll){
		if (!s.sees || distance > 17.0D) return s.burrow && distance < 46.0D ? BossActions.VEIL : null;
		if (s.winter && s.tree && last != BossActions.ROCK_RAIN && last != BossActions.RUNE_CUT) return BossActions.ROCK_RAIN;
		if (s.enraged && !s.winter && s.bloom && last != BossActions.DOMAIN) return BossActions.DOMAIN;
		boolean near = distance < 6.0D;
		BossActions[] moves = {BossActions.STRIKE, BossActions.THROWING_SICKLE, BossActions.SPINNING, BossActions.SHIELD_BASH, BossActions.FISSURE, BossActions.VEIL, BossActions.JUDGEMENT, BossActions.RUNE_CUT};
		double[] weights = {!s.scythe || distance > 10.0D ? 0 : near ? 5 : 2, !s.scythe ? 0 : near ? 1 : 4, !s.scythe || !s.spin || distance > 9.0D ? 0 : 3.5D, !s.shield || !s.charge || distance > 11.0D ? 0 : 3, near ? 1.5D : 3, !s.burrow ? 0 : near ? 0.5D : 2, s.enraged && s.scythe && s.harvest ? 6 : 0, s.winter && s.scythe && s.reap ? 9 : 0};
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

	// ---------------------------------------------------------------- what hurts him

	/** As it always was: fire twice, frost half as much again. Water makes him grow. */
	public static float force(SpellElement element){
		return element == SpellElement.FIRE ? 2.0F : element == SpellElement.FROST ? 1.5F : 1.0F;
	}

	/** What a blow takes from the shield. */
	public static int wear(SpellElement element){
		return element == SpellElement.FIRE ? 6 : element == SpellElement.FROST ? 4 : element == SpellElement.NONE ? 1 : 2;
	}

	/** Whether the shield is between him and a point. Yaw in degrees, as the game has it. */
	public static boolean covers(double yaw, double dx, double dz){
		double length = Math.hypot(dx, dz), a = Math.toRadians(yaw);
		return length < 0.2D || (-Math.sin(a) * dx + Math.cos(a) * dz) / length >= Math.cos(Math.toRadians(SHIELD_ANGLE));
	}

	// ---------------------------------------------------------------- places

	/** Where the thrown scythe is: around on one side, over its aim halfway, and back on the other. k runs 0..1; side is 1 or -1. */
	public static double[] scythe(double k, double[] from, double[] to, double side){
		double dx = to[0] - from[0], dz = to[2] - from[2], length = Math.max(0.5D, Math.hypot(dx, dz)), far = Math.min(18.0D, length + 0.6D), out = Math.sin(Math.PI * k), aside = SCYTHE_WIDE * Math.sin(2.0D * Math.PI * k) * side;
		dx /= length;
		dz /= length;
		return new double[]{from[0] + dx * far * out - dz * aside, from[1] + (to[1] - from[1]) * Math.min(1.0D, out * 1.4D), from[2] + dz * far * out + dx * aside};
	}

	/** Whether a point is in front of him within a sweep. */
	public static boolean swept(double yaw, double dx, double dz, double wide){
		double length = Math.hypot(dx, dz), a = Math.toRadians(yaw);
		return length <= SWEEP_REACH + wide && (length < 1.6D || (-Math.sin(a) * dx + Math.cos(a) * dz) / length > -0.17D);
	}

	/** Which of the eight slices around the tree a point is in. base is where the first one's middle is, in degrees; the angle of a direction is that of its x over its z. */
	public static int slice(double dx, double dz, double base){
		double a = Math.toDegrees(Math.atan2(dx, dz)) - base + SLICE / 2;
		return (int)Math.floor((a % 360.0D + 360.0D) % 360.0D / SLICE) & 7;
	}

	/** Which slices are struck: every other one, then the ones between, then all but one and the one across from it. safe is a neighbour of where the hunted one stands. */
	public static int slices(int wave, int safe){
		return wave == 0 ? 0x55 : wave == 1 ? 0xAA : 0xFF & ~(1 << (safe & 7) | 1 << (safe + 4 & 7));
	}

	/** How far around the great scythe has gone, in degrees: once around, and back. */
	public static double reap(double tick){
		if (tick < REAP_SECOND) return 360.0D * clamp((tick - REAP_FIRST) / REAP_LAP);
		return 360.0D * (1.0D - clamp((tick - REAP_SECOND) / REAP_LAP2));
	}

	/** Whether the great scythe went over an angle, measured from where it began, between two moments. */
	public static boolean reaped(double angle, double from, double to){
		double low = Math.min(from, to) - 4.0D, high = Math.max(from, to) + 4.0D, a = (angle % 360.0D + 360.0D) % 360.0D;
		return from != to && (a >= low && a <= high || a - 360.0D >= low || a + 360.0D <= high);
	}

	/** How far along a line a point is, and how far off it: two numbers. The direction is a unit vector. */
	public static double[] line(double px, double pz, double x, double z, double dx, double dz){
		return new double[]{(px - x) * dx + (pz - z) * dz, Math.abs((pz - z) * dx - (px - x) * dz)};
	}

	/** Turned on the ground by degrees. */
	public static double[] turn(double dx, double dz, double degrees){
		double a = Math.toRadians(degrees), c = Math.cos(a), s = Math.sin(a);
		return new double[]{dx * c - dz * s, dx * s + dz * c};
	}

	public static double clamp(double value){
		return Double.isNaN(value) ? 0.0D : Math.max(0.0D, Math.min(1.0D, value));
	}
}

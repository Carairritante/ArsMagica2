package am2.bosses.earth;

import am2.bosses.BossActions;
import am2.bosses.magic.SpellElement;

/**
 * The timing, the reach and the choice of the Earth Guardian's moves, with nothing of the game in them so they can be
 * tested. Times are in ticks since the move began. The server hurts by them and the client draws by them.
 */
public final class EarthRules {
	/** Appearing: untouchable. The roar that ends it comes at RISE_ROAR. */
	public static final int RISE_END = 100, RISE_ROAR = 82;
	/** Half of its life gone: untouchable while its rock cracks open. */
	public static final int ENRAGE_END = 56, ENRAGE_BURST = 35;
	public static final int DIE_END = 112, DIE_BURST = 98;

	public static final int PUNCH_ONE = 9, PUNCH_TWO = 20, PUNCH_END = 32;
	public static final int SMASH_HIT = 16, SMASH_END = 40;
	/** Enraged, the ground answers its blow with a second ring this many ticks after the first. */
	public static final int SMASH_AGAIN = 13;
	/** How far in front of it both fists come down, and how far around that they hurt. */
	public static final double SMASH_AHEAD = 2.0D, SMASH_RADIUS = 4.0D;
	public static final int ROCK_LIFT = 7, ROCK_THROW = 20, ROCK_END = 36;
	/** Blocks a tick. */
	public static final double ROCK_SPEED = 1.5D;
	/** Meteor fist: it aims until LEAP_JUMP, hangs in the air, falls from LEAP_FALL to LEAP_LAND. */
	public static final int LEAP_JUMP = 12, LEAP_TOP = 26, LEAP_FALL = 36, LEAP_LAND = 41, LEAP_END = 60;
	public static final int FISSURE_AIM = 11, FISSURE_HIT = 16, FISSURE_END = 46;
	public static final int RAIN_FIRST = 30, RAIN_EVERY = 6, RAIN_COUNT = 9, RAIN_FLIGHT = 24, RAIN_END = 106;
	/** The mountain's judgement: gathers a boulder, aims it at JUDGE_AIM, throws it, and it lands. */
	public static final int JUDGE_AIM = 84, JUDGE_THROW = 92, JUDGE_LAND = 106, JUDGE_END = 132;
	public static final int STAGGER_END = 60;

	public static final double FISSURE_LENGTH = 20.0D, FISSURE_SPEED = 1.25D, FISSURE_WIDTH = 1.3D, FISSURE_FAN = 24.0D;
	/** Ticks from the crack passing to the stone coming up. */
	public static final int FISSURE_WARNING = 7;
	public static final double WAVE_START = 1.5D, WAVE_SPEED = 0.55D;
	public static final double LEAP_RADIUS = 3.6D, RAIN_RADIUS = 2.4D, JUDGE_NEAR = 5.0D, JUDGE_FAR = 9.0D;
	/** Blows it takes while it gathers the boulder that break the boulder. Blows and not damage: its armour stops nearly all of a sword. */
	public static final int JUDGE_BREAK = 4;
	public static final int JUDGE_COOLDOWN = 700;

	/** Its stone armour: how many plates, how many ticks the core stays open once they are gone. */
	public static final int PLATES = 6, OPEN = 120;
	/** What gets through while the armour holds and while the core is open. */
	public static final float ARMOURED = 0.5F, OPENED = 1.0F;
	/** Ticks between two blows that count: usually, while the core is open, while it is stunned or gathers its boulder. */
	public static final int PAUSE = 30, PAUSE_OPEN = 24, PAUSE_STUNNED = 10;
	/** How many plates the right magic against a move breaks, and how far from the boulder's middle Dig may be aimed. */
	public static final float ANSWER = 2.0F;
	public static final double JUDGE_UP = 11.4D, JUDGE_SIZE = 4.6D, DIG_REACH = 28.0D;

	private EarthRules(){}

	/** Plates one blow breaks. force is how much of a repeated element gets through; enraged, the stone is harder. */
	public static float cracks(SpellElement element, float force, boolean enraged){
		float most;
		switch (element){
		case NONE: most = 0.25F; break;
		case FROST: most = 2.0F; break;
		case EARTH: most = 1.5F; break;
		case LIGHTNING: most = 0.5F; break;
		default: most = 1.0F;
		}
		return most * force * (enraged ? 0.75F : 1.0F);
	}

	/** Distance along a unit direction at which it passes within a radius of a point, or -1. */
	public static double passes(double[] eye, double[] dir, double[] point, double radius, double reach){
		double x = point[0] - eye[0], y = point[1] - eye[1], z = point[2] - eye[2], along = x * dir[0] + y * dir[1] + z * dir[2];
		if (along < 0 || along > reach + radius) return -1;
		x -= dir[0] * along;
		y -= dir[1] * along;
		z -= dir[2] * along;
		return x * x + y * y + z * z <= radius * radius ? along : -1;
	}

	/** How far along a line from x, z, in a unit direction, it meets the segment a, or -1. */
	public static double meets(double x, double z, double dx, double dz, double[] a){
		double sx = a[2] - a[0], sz = a[3] - a[1], cross = dx * sz - dz * sx;
		if (Math.abs(cross) < 1.0E-6D) return -1;
		double px = a[0] - x, pz = a[1] - z, along = (px * sz - pz * sx) / cross, side = (px * dz - pz * dx) / cross;
		return along >= 0 && side >= 0 && side <= 1 ? along : -1;
	}

	/** How long a move lasts, or -1 for what has no end of its own. */
	public static int length(BossActions action){
		switch (action){
		case RISING: return RISE_END;
		case ENRAGING: return ENRAGE_END;
		case STRIKE: return PUNCH_END;
		case SMASH: return SMASH_END;
		case THROWING_ROCK: return ROCK_END;
		case LEAPING: return LEAP_END;
		case FISSURE: return FISSURE_END;
		case ROCK_RAIN: return RAIN_END;
		case JUDGEMENT: return JUDGE_END;
		case STAGGERED: return STAGGER_END;
		default: return -1;
		}
	}

	/** Pause between two moves. */
	public static int pause(boolean enraged){
		return enraged ? 12 : 26;
	}

	/**
	 * What it does next. roll is 0..1. Close it hits, far it throws, jumps and splits the ground; the second phase adds
	 * the rain of monoliths and, when it is ready, the judgement. Never the same move twice in a row, but for punches.
	 * Null: nothing reaches, walk on.
	 */
	public static BossActions choose(double distance, boolean enraged, boolean judgement, boolean canLeap, BossActions last, double roll){
		if (distance > 30.0D) return null;
		if (enraged && judgement && distance > 3.0D) return BossActions.JUDGEMENT;
		BossActions[] moves;
		double[] weights;
		if (distance < 4.5D){
			moves = new BossActions[]{BossActions.STRIKE, BossActions.SMASH, BossActions.LEAPING, BossActions.ROCK_RAIN};
			weights = new double[]{5, 3, canLeap ? 1 : 0, enraged ? 1 : 0};
		}else{
			moves = new BossActions[]{BossActions.THROWING_ROCK, BossActions.FISSURE, BossActions.LEAPING, BossActions.ROCK_RAIN};
			weights = new double[]{2, distance < FISSURE_LENGTH ? 3 : 0, canLeap ? 3 : 0, enraged ? 3 : 0};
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

	/** How fast someone goes, from tick to tick: smoothed, because a player's steps arrive unevenly. A jump through magic is no step. */
	public static double pace(double before, double step){
		return Math.abs(step) > 3.0D ? 0.0D : before * 0.6D + step * 0.4D;
	}

	/** Where it is in a jump: x, y, z. Up fast and slowing, still for a moment, down faster and faster. */
	public static double[] leap(double tick, double[] from, double[] to, double height){
		double top = Math.max(from[1], to[1]) + height;
		if (tick <= LEAP_JUMP) return from.clone();
		if (tick >= LEAP_LAND) return to.clone();
		double flown = clamp((tick - LEAP_JUMP) / (LEAP_FALL - LEAP_JUMP)), across = flown * flown * (3.0D - 2.0D * flown);
		double x = from[0] + (to[0] - from[0]) * across, z = from[2] + (to[2] - from[2]) * across;
		if (tick < LEAP_TOP){
			double left = 1.0D - (tick - LEAP_JUMP) / (LEAP_TOP - LEAP_JUMP);
			return new double[]{x, from[1] + (top - from[1]) * (1.0D - left * left * left), z};
		}
		if (tick < LEAP_FALL) return new double[]{x, top, z};
		double fall = (tick - LEAP_FALL) / (double)(LEAP_LAND - LEAP_FALL);
		return new double[]{x, top + (to[1] - top) * fall * fall, z};
	}

	/** A stone thrown in an arc, t from 0 to 1. */
	public static double[] arc(double t, double[] from, double[] to, double height){
		double c = clamp(t);
		return new double[]{from[0] + (to[0] - from[0]) * c, from[1] + (to[1] - from[1]) * c + 4.0D * height * c * (1.0D - c), from[2] + (to[2] - from[2]) * c};
	}

	/** How far the ground wave got. */
	public static double wave(double age){
		return WAVE_START + WAVE_SPEED * age;
	}

	/** Tick, since the fist landed, at which the stone comes up this far along a fissure. */
	public static double fissure(double distance){
		return distance / FISSURE_SPEED + FISSURE_WARNING;
	}

	/** Distance from a point to a segment that starts at a point and runs along a unit direction, on the ground plane. */
	public static double off(double px, double pz, double x, double z, double dx, double dz, double length){
		double along = Math.max(0.0D, Math.min(length, (px - x) * dx + (pz - z) * dz));
		return Math.hypot(px - x - dx * along, pz - z - dz * along);
	}

	public static double clamp(double value){
		return Double.isNaN(value) ? 0.0D : Math.max(0.0D, Math.min(1.0D, value));
	}
}

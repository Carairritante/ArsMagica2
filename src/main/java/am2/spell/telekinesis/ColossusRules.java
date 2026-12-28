package am2.spell.telekinesis;

/**
 * Numbers of the Colossus Hand (Golden) beyond those of {@link HandRules}: its strength, what it does with what it
 * holds and how much that hurts. Blocks, blocks per tick and ticks. Plain arithmetic, unit tested; the client uses
 * the same places for the giant hand it draws.
 */
public final class ColossusRules {
	/** What the hand is doing: holding, drawing back for a throw, lifting and bringing down on the ground, crushing. */
	public static final byte HOLD = 0, WIND = 1, SLAM = 2, CRUSH = 3;
	/** How the hold ended, for the clients: let go, thrown, crushed, or what it held broke free. */
	public static final byte RELEASED = 0, THREW = 1, CRUSHED = 2, BROKEN = 3;
	/** Lengths of each. A slam goes up, comes down and stays pressed on the ground for a moment. */
	public static final int WIND_TICKS = 6, RAISE_TICKS = 7, FALL_TICKS = 3, PRESS_TICKS = 6, CRUSH_TICKS = 9, REST_TICKS = 5;
	public static final int SLAM_TICKS = RAISE_TICKS + FALL_TICKS + PRESS_TICKS;

	public static final double BASE_RANGE = 28.0D, RANGE_PER_MODIFIER = 8.0D, MAX_RANGE = 60.0D;
	/** The velocity packet carries no more than this for each axis. */
	public static final double THROW_MAX = 3.9D;
	/** How far below the aim ground is looked for, to slam on. */
	public static final double SLAM_DROP = 40.0D;
	/** Mana for one slam and one crush without Dismembering. */
	public static final float SLAM_COST = 300.0F, CRUSH_COST = 200.0F;
	/** Most one blow does. */
	public static final double MOST_DAMAGE = 400.0D;
	/** A boss breaks free after this long, sooner for each blow, and then cannot be taken for a while. */
	public static final int BOSS_TICKS = 160, BOSS_PER_BLOW = 20, BOSS_REST = 200;
	/** What is held is a club: faster than this it hurts who it is swung through, each at most this often. */
	public static final double CLUB_SPEED = 0.55D;
	public static final int CLUB_GAP = 10;

	private ColossusRules(){}

	public static double range(int modifiers){
		return Math.min(MAX_RANGE, BASE_RANGE + RANGE_PER_MODIFIER * Math.max(0, modifiers));
	}

	/** Half of the biggest side of a body: how far it reaches from its middle. */
	public static double span(double width, double height){
		return Math.max(0.25D, Math.max(width, height) / 2.0D);
	}

	/** The nearest the hand holds a body this big, so that it does not cover the caster. */
	public static double nearest(double span){
		return 2.6D + 1.7D * span;
	}

	/** The holding distance after turning the wheel. */
	public static double wheel(double distance, int notches, double span, double range){
		double least = Math.min(range, nearest(span));
		return Math.max(least, Math.min(range, distance + (HandRules.WHEEL_STEP + 0.25D * span) * Math.max(-8, Math.min(8, notches))));
	}

	/** Mana per tick: the big cost more without end, a boss three times as much. */
	public static float holdCost(double volume, boolean item, boolean boss){
		return (HandRules.weightCost(volume, item) + (item ? 0 : (float)(0.04D * Math.min(300.0D, volume)))) * (boss ? 3.0F : 1.0F);
	}

	/** Velocity of a throw along the look: size hardly matters to this hand. */
	public static double[] throwVelocity(double[] look, double volume, int velocityModifiers){
		double power = Math.min(THROW_MAX, 3.1D / (1.0D + 0.003D * Math.min(200.0D, Math.max(0, volume))) * (1.0D + 0.15D * Math.max(0, velocityModifiers)));
		return new double[]{look[0] * power, look[1] * power, look[2] * power};
	}

	/** One tick towards where the hand wants a thing: quick for any size, and at once while it strikes. */
	public static double[] pull(double[] centre, double[] goal, double[] motion, double volume, byte phase){
		double share = phase == HOLD || phase == CRUSH ? 0.45D : 0.85D, most = phase == HOLD || phase == CRUSH ? 1.8D / (1.0D + 0.004D * Math.min(200.0D, volume)) : THROW_MAX;
		double[] wish = {(goal[0] - centre[0]) * share, (goal[1] - centre[1]) * share, (goal[2] - centre[2]) * share};
		HandRules.cap(wish, most);
		double answer = phase == HOLD || phase == CRUSH ? 0.72D / (1.0D + 0.003D * Math.min(200.0D, volume)) : 1.0D;
		return new double[]{motion[0] + (wish[0] - motion[0]) * answer, motion[1] + (wish[1] - motion[1]) * answer, motion[2] + (wish[2] - motion[2]) * answer};
	}

	/** How far into the fall of a slam, 0 at the top to 1 on the ground. */
	public static double fall(double tick){
		double t = Math.max(0, Math.min(1, (tick - RAISE_TICKS) / FALL_TICKS));
		return t * t;
	}

	/**
	 * Where the hand wants the middle of what it holds.
	 *
	 * @param tick since the phase began
	 * @param ground the point a slam strikes, or null
	 */
	public static double[] goal(double[] eye, double[] look, double distance, double span, byte phase, double tick, double[] ground){
		double[] hold = HandRules.goal(eye, look, distance);
		// the great are held above the line of sight: neither do they hide the target, nor the caster them
		hold[1] += lift(span);
		if (phase == WIND){
			// back over the shoulder it is thrown from
			double k = smooth(tick / (WIND_TICKS - 1.0D)), flat = Math.max(1.0E-6D, Math.sqrt(look[0] * look[0] + look[2] * look[2]));
			double back = Math.min(distance * 0.45D, 2.0D + span * 1.5D) * k, side = (0.6D + 0.8D * span) * k;
			return new double[]{hold[0] - look[0] * back - look[2] / flat * side, hold[1] - look[1] * back + (0.8D + 0.9D * span) * k,
					hold[2] - look[2] * back + look[0] / flat * side};
		}
		if (phase == SLAM && ground != null){
			double up = 5.0D + 1.6D * span, rise = smooth(tick / RAISE_TICKS), down = fall(tick);
			double[] top = {ground[0], ground[1] + span + up, ground[2]};
			double y = tick < RAISE_TICKS ? hold[1] + (top[1] - hold[1]) * rise : top[1] + (ground[1] + span * 0.9D - top[1]) * down;
			return new double[]{hold[0] + (top[0] - hold[0]) * rise, y, hold[2] + (top[2] - hold[2]) * rise};
		}
		return hold;
	}

	/** How far above the line of sight a body reaching this far is held. A single block stays on it, to be put down. */
	public static double lift(double span){
		return Math.min(6.0D, 1.15D * Math.max(0, span - 0.5D));
	}

	private static double smooth(double t){
		double k = Math.max(0, Math.min(1, t));
		return k * k * (3 - 2 * k);
	}

	/**
	 * Places of several bodies in one hold: the first in the middle, the others round it, wider for the wide.
	 *
	 * @param width of the widest
	 */
	public static double[] spread(int index, double width){
		if (index <= 0) return new double[3];
		int ring = index <= 7 ? 0 : 1, seats = ring == 0 ? 7 : 16, seat = ring == 0 ? index - 1 : index - 8;
		double a = seat * Math.PI * 2 / seats + ring * 0.2D, r = (0.7D + 1.25D * width) * (1 + ring);
		return new double[]{Math.cos(a) * r, 0.35D * Math.sin(seat * 2.4D), Math.sin(a) * r};
	}

	/** Blocks torn out together keep together, as a boulder: the n-th place of a solid ball. */
	public static double[] boulder(int index){
		if (index <= 0) return new double[3];
		return BALL[Math.min(BALL.length - 1, index)].clone();
	}

	private static final double[][] BALL = ball();

	private static double[][] ball(){
		double[][] out = new double[125][];
		int n = 0;
		for (int far = 0; far <= 12; far++)
			for (int y = -2; y <= 2; y++) for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++)
				if (x * x + y * y + z * z == far) out[n++] = new double[]{x, y, z};
		return out;
	}

	// ------------------------------------------------------------------ blows

	/** A throw that lands: by its speed and by the health of who is hurt, so the great feel it too. */
	public static float throwDamage(double speed, double maxHealth, boolean boss){
		if (speed < HandRules.HIT_SPEED) return 0;
		return blow(24.0D * Math.min(1.5D, speed / 2.5D), maxHealth, boss ? 0.03D : 0.14D);
	}

	public static float slamDamage(double maxHealth, boolean boss){
		return blow(26.0D, maxHealth, boss ? 0.025D : 0.12D);
	}

	/** One crush without Dismembering. */
	public static float crushDamage(double maxHealth, boolean boss){
		return blow(18.0D, maxHealth, boss ? 0.02D : 0.10D);
	}

	/** Who is near where something lands: more for a big body, less further out. */
	public static float areaDamage(double span, double away, double radius, double maxHealth, boolean boss){
		if (away >= radius) return 0;
		return blow((14.0D + 6.0D * Math.min(6.0D, span)) * (1.0D - 0.6D * away / radius), maxHealth, boss ? 0.01D : 0.05D);
	}

	private static float blow(double base, double maxHealth, double part){
		return (float)Math.min(MOST_DAMAGE, base + Math.max(0, maxHealth) * part);
	}

	/** How far a landing is felt. */
	public static double areaRadius(double span){
		return Math.min(14.0D, 3.5D + 1.5D * Math.max(0, span));
	}

	/** How worn the hand is by a boss it holds: 0 fresh to 1, when it breaks. */
	public static double strain(long held, int blows){
		return Math.max(0, Math.min(1, (held + (double)BOSS_PER_BLOW * blows) / BOSS_TICKS));
	}

	// ------------------------------------------------------------------ the hand in the world

	/** Size of the hand for a body: its palm is this many blocks long. */
	public static double size(double width, double height){
		return Math.max(1.7D, Math.min(11.0D, 0.9D + Math.max(width * 0.5D, height * 0.24D) / 0.62D));
	}

	/** Most blocks one print takes. */
	public static final int PRINT_MOST = 120;

	/**
	 * Whether a place on the ground is under the print of an open hand, and how deep it is pressed.
	 *
	 * @param along towards the fingers, from the middle of the palm; across towards the thumb; in blocks
	 * @return 0 none, 1 or 2 blocks
	 */
	public static int print(double along, double across, double size){
		double a = along / size + 0.5D, c = across / size;
		if (a > -0.05D && a < 1.0D && Math.abs(c) < 0.45D + 0.12D * a) return size >= 1.8D && a > 0.15D && a < 0.85D && Math.abs(c) < 0.35D ? 2 : 1;
		double[][] fingers = {{0.51D, 1.95D, 7}, {0.17D, 2.10D, 1.5D}, {-0.17D, 2.0D, -4.5D}, {-0.50D, 1.70D, -11}};
		// a finger narrower than a block still leaves its mark
		double thick = Math.max(0.17D, 0.5D / size);
		for (double[] f : fingers)
			if (a >= 1.0D && a <= f[1] && Math.abs(c - f[0] - (a - 1.0D) * Math.tan(Math.toRadians(f[2]))) < thick) return 1;
		double t = (a * 0.62D + (c - 0.34D) * 0.78D - 0.10D);
		return t > 0 && t < 1.05D && Math.abs((c - 0.34D) * 0.62D - (a - 0.20D) * 0.78D) < thick && c > 0.3D ? 1 : 0;
	}
}

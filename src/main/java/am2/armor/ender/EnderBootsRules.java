package am2.armor.ender;

/** The numbers of the Ender Guardian's boots, with nothing of the game in them so they can be tested. Times are in ticks. */
public final class EnderBootsRules {
	/** What gets through the boots: this share of the damage is swallowed. */
	public static final double ABSORB = 0.30D;
	/** Of its own, so that it multiplies with the other pieces instead of adding up to immunity. */
	public static final int PRIORITY = 4;
	public static final double SPEED = 0.40D, KNOCKBACK = 0.5D;
	/** Added to the speed of a jump: two and a half blocks instead of one and a quarter. */
	public static final double JUMP = 0.17D;

	/** Shadowstep. */
	public static final double STEP_REACH = 16.0D, STEP_LEAST = 1.0D, STEP_PACE = 0.5D;
	public static final int STEP_PAUSE = 20;
	/** The claw at its end, how far it reaches, and how near its way one must stand to be cut by it. */
	public static final float CLAW = 28.0F;
	public static final double CLAW_REACH = 4.0D, CLAW_WAY = 1.6D;

	/** Body of Void: how often a blow goes through, for how long everything does, and until when the claw is doubled. */
	public static final int VOID_PAUSE = 140, VOID_LASTS = 12, VOID_ANSWER = 50;

	/** Fall of the Abyss: from how high, and how fast one goes down. */
	public static final double FALL_LEAST = 4.0D, FALL_SPEED = 1.9D;
	public static final float FALL_MOST = 90.0F;

	/** Brought back out of the void. */
	public static final double RESCUE_BELOW = -6.0D;
	public static final int RESCUE_PAUSE = 400;

	private EnderBootsRules(){}

	/** How strong a landing is, 0..1. */
	public static double power(double fallen){
		return Math.max(0.0D, Math.min(1.0D, (fallen - FALL_LEAST) / 36.0D));
	}

	public static float fallDamage(double fallen){
		return fallen < FALL_LEAST ? 0.0F : (float)Math.min(FALL_MOST, 18.0D + 2.0D * (fallen - FALL_LEAST));
	}

	public static double fallReach(double fallen){
		return 4.0D + 5.0D * power(fallen);
	}

	/** Of the damage of a landing, what is left this far from its middle. */
	public static double fallShare(double away, double reach){
		return away >= reach ? 0.0D : 1.0D - 0.5D * away / reach;
	}

	/** How far a point is from the way from a to b. */
	public static double fromWay(double[] p, double[] a, double[] b){
		double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2], l = dx * dx + dy * dy + dz * dz;
		double k = l < 1.0E-9D ? 0 : Math.max(0, Math.min(1, ((p[0] - a[0]) * dx + (p[1] - a[1]) * dy + (p[2] - a[2]) * dz) / l));
		double x = a[0] + dx * k - p[0], y = a[1] + dy * k - p[1], z = a[2] + dz * k - p[2];
		return Math.sqrt(x * x + y * y + z * z);
	}
}

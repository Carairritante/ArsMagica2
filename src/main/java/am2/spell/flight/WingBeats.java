package am2.spell.flight;

/**
 * Single movements of the wings on top of their beat: the strong stroke of a jump or a take-off, and the
 * rebound of a landing. Degrees for the arm, forearm and hand (positive raises) and how much the tip is
 * gathered in (0..1). Plain arithmetic.
 */
public final class WingBeats {
	/** A jump beat (in the air), a take-off and a landing: what the WING_BEAT packet carries. */
	public static final byte JUMP = 0, TAKEOFF = 1, LAND = 2;
	public static final double STROKE_SECONDS = 0.6D, SETTLE_SECONDS = 0.9D;

	private WingBeats() {}

	/** The arm during a strong stroke: shoots up, slams down past the middle and comes back. */
	static double stroke(double t){
		if (t <= 0 || t >= STROKE_SECONDS) return 0;
		if (t < 0.14D) return 34.0D * ArcaneWingPose.smooth(t / 0.14D);
		if (t < 0.32D) return 34.0D - 76.0D * ArcaneWingPose.smooth((t - 0.14D) / 0.18D);
		return -42.0D * (1 - ArcaneWingPose.smooth((t - 0.32D) / (STROKE_SECONDS - 0.32D)));
	}

	/** The rebound of a landing: a wobble that dies out, the outer parts following. {@code part} 0, 1, 2. */
	static double settle(double t, double strength, int part){
		if (t <= 0 || t >= SETTLE_SECONDS) return 0;
		double size = part == 0 ? 24.0D : part == 1 ? 16.0D : 22.0D;
		double dying = Math.exp(-4.5D * t) * (1 - ArcaneWingPose.smooth((t - 0.7D) / (SETTLE_SECONDS - 0.7D)));
		return size * strength * dying * Math.sin(15.0D * t - 0.9D * part);
	}

	/**
	 * Writes the movements into the state.
	 *
	 * @param sinceStroke seconds since the last strong stroke (negative: none)
	 * @param sinceLanding seconds since the last landing (negative: none)
	 * @param landing 0..1, how hard it landed
	 */
	public static void apply(ArcaneWingPose.State st, double sinceStroke, double sinceLanding, double landing){
		st.kickArm = stroke(sinceStroke) + settle(sinceLanding, landing, 0);
		// the forearm and the hand trail the arm
		st.kickFore = 0.65D * stroke(sinceStroke - 0.04D) + settle(sinceLanding, landing, 1);
		st.kickHand = 0.80D * stroke(sinceStroke - 0.08D) + settle(sinceLanding, landing, 2);
		st.gather = sinceStroke > 0 && sinceStroke < 0.18D ? Math.sin(Math.PI * sinceStroke / 0.18D) : 0;
	}
}

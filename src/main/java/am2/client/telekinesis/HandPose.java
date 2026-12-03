package am2.client.telekinesis;

/**
 * How the casting arm moves in first person with the Arcane Hand. Offsets from the empty-hand pose in camera
 * space (x right, y up, z towards the viewer) and turns in degrees. Plain arithmetic, unit tested.
 */
public final class HandPose {
	/** Seconds the throw and the grab gestures last. */
	public static final double THROW_SECONDS = 0.40D, GRAB_SECONDS = 0.30D;
	/** At rest, a little further than the empty hand so the aura does not fill the view. */
	static final double REST_X = 0.12D, REST_Y = -0.07D, REST_Z = -0.28D;
	/** The arm reaching towards the middle of the screen. */
	static final double REACH_X = -0.12D, REACH_Y = 0.10D, REACH_Z = -0.55D, REACH_PITCH = -7.0D, REACH_YAW = 7.0D;

	private HandPose(){}

	/**
	 * @param raise 0 resting, 1 reaching out (the spell is in use)
	 * @param grip 0 empty, 1 holding something
	 * @param weight 0 for items, 1 for the heaviest things held
	 * @param time seconds, for the sway
	 * @param sinceThrow seconds since the throw (large when none); sinceGrab the same for the grab
	 * @return x, y, z, pitch, yaw
	 */
	public static double[] offsets(double raise, double grip, double weight, double time, double sinceThrow, double sinceGrab){
		double x = REST_X + (REACH_X - REST_X) * raise, y = REST_Y + (REACH_Y - REST_Y) * raise, z = REST_Z + (REACH_Z - REST_Z) * raise;
		double pitch = REACH_PITCH * raise, yaw = REACH_YAW * raise;
		// breathing while resting, a slow sway and the strain of the weight while holding
		y += 0.006D * Math.sin(time * 1.7D) * (1 - raise);
		x += grip * 0.016D * Math.sin(time * 2.1D);
		y += grip * (0.012D * Math.sin(time * 2.9D) - 0.05D * weight);
		x += grip * weight * 0.007D * Math.sin(time * 41.0D);
		y += grip * weight * 0.006D * Math.sin(time * 53.0D);
		pitch += grip * weight * 4.0D;
		if (sinceGrab >= 0 && sinceGrab < GRAB_SECONDS){
			// the fingers close and the arm pulls back a little
			double pull = Math.sin(Math.PI * sinceGrab / GRAB_SECONDS);
			z += 0.16D * pull;
			y -= 0.03D * pull;
		}
		if (sinceThrow >= 0 && sinceThrow < THROW_SECONDS){
			// a quick shove forward that eases back
			double k = sinceThrow / THROW_SECONDS;
			double thrust = Math.sin(Math.PI * Math.sqrt(k));
			z -= 0.48D * thrust;
			y += 0.09D * thrust;
			x -= 0.08D * thrust;
			pitch -= 16.0D * thrust;
		}
		return new double[]{x, y, z, pitch, yaw};
	}

	/** Moves {@code value} towards {@code target} at {@code rate} per second. */
	public static double approach(double value, double target, double rate, double seconds){
		double share = 1.0D - Math.exp(-rate * Math.max(0, seconds));
		return value + (target - value) * share;
	}
}

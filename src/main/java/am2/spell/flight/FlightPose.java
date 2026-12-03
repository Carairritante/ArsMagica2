package am2.spell.flight;

/**
 * Body pose while flying with AM2 wings, like an elytra: the body lies along the flight direction
 * (upright when hovering or climbing straight up, lying when going level, head first when diving)
 * and banks into turns. Degrees. Plain arithmetic, tested in FlightPoseTest.
 */
public final class FlightPose {
	/** Lying never goes past this (straight down is 180). */
	public static final double MAX_TILT = 140.0D;
	public static final double MAX_ROLL = 35.0D;
	/** Degrees of bank per degree the flight turns in one tick (a quick turn of 3 per tick banks ~21). */
	public static final double ROLL_GAIN = 7.0D;
	/** Height of the pivot above the feet, in blocks of an unscaled player. */
	public static final double PIVOT = 0.9D;

	private FlightPose() {}

	/**
	 * @param horizontal horizontal speed, blocks per second
	 * @param vertical vertical speed, blocks per second (positive up)
	 * @param yawDelta body turn this tick, degrees (positive to the right)
	 * @return {tilt forward, roll to the right}
	 */
	public static double[] target(double horizontal, double vertical, double yawDelta, boolean resting){
		if (resting) return new double[]{0, 0};
		double speed = Math.sqrt(horizontal * horizontal + vertical * vertical);
		double amount = ArcaneWingPose.smooth((speed - 3.0D) / 6.0D);
		// 0 going straight up, 90 level, 180 straight down.
		double fromUp = Math.toDegrees(Math.atan2(horizontal, vertical));
		double tilt = amount * Math.min(MAX_TILT, Math.max(0, fromUp * 0.92D));
		// Banking needs horizontal speed: climbing or diving almost straight does not roll the body.
		double roll = ArcaneWingPose.smooth((horizontal - 4.0D) / 8.0D) * Math.max(-MAX_ROLL, Math.min(MAX_ROLL, yawDelta * ROLL_GAIN));
		return new double[]{tilt, roll};
	}

	/** The neck bends up at most this much relative to a body lying down. */
	public static final double NECK_UP = 75.0D;

	/**
	 * Head pitch to draw on a leaning body so that the face keeps looking where the player looks: the
	 * body's tilt is taken out, as far as a neck bends. Degrees, positive looking down.
	 */
	public static double headPitch(double pitch, double tilt){
		double head = pitch - tilt;
		head = Math.max(head, Math.min(pitch, -NECK_UP));
		return Math.min(head, Math.max(pitch, 90.0D));
	}

	/** Flying sideways the body banks this much towards that side, and stands up this much. */
	public static final double SIDE_ROLL = 30.0D, SIDE_UPRIGHT = 0.75D;

	/**
	 * How much the flight goes sideways to where the body faces: -1 (left) to 1 (right), 0 going ahead or
	 * back. A diagonal already counts for more than half; the little the flight lags behind a turning
	 * view does not count.
	 *
	 * @param dx horizontal movement, any unit
	 * @param yaw where the body faces, degrees
	 * @param speed blocks per second
	 * @param turning how fast the view is turning, degrees per tick
	 */
	public static double sideShare(double dx, double dz, double yaw, double speed, double turning){
		double h = Math.sqrt(dx * dx + dz * dz);
		if (h < 1e-6) return 0;
		double r = Math.toRadians(yaw);
		double side = (dx * -Math.cos(r) + dz * -Math.sin(r)) / h;
		return Math.signum(side) * ArcaneWingPose.smooth((Math.abs(side) - 0.35D) / 0.6D)
				* ArcaneWingPose.smooth((speed - 2.0D) / 5.0D) * (1 - ArcaneWingPose.smooth((Math.abs(turning) - 2.0D) / 5.0D));
	}

	/** The {tilt, roll} of {@link #target} with a share of sideways flight: more upright, banked that way. */
	public static double[] sideways(double[] target, double side){
		double amount = Math.min(1.0D, Math.abs(side));
		double roll = target[1] * (1 - amount) + SIDE_ROLL * side;
		return new double[]{target[0] * (1 - SIDE_UPRIGHT * amount), Math.max(-MAX_ROLL, Math.min(MAX_ROLL, roll))};
	}

	/** Smooth approach (fraction of the distance per tick). */
	public static double ease(double value, double target, double rate){
		return value + (target - value) * rate;
	}

	/** Angle difference wrapped to -180..180. */
	public static double wrap(double degrees){
		degrees %= 360.0D;
		if (degrees >= 180.0D) degrees -= 360.0D;
		if (degrees < -180.0D) degrees += 360.0D;
		return degrees;
	}
}

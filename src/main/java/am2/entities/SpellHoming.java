package am2.entities;

/** Steering of a homing spell, apart from the game so it can be tested alone. */
public final class SpellHoming {
	/** Pace of a spell while it hunts, in blocks per tick. */
	public static final double SPEED = 0.4D;

	private SpellHoming(){}

	/**
	 * The new motion: the current direction turned toward the target by at most maxTurn radians, at the given
	 * speed. With no direction yet, or the target within the turn, it points straight at the target.
	 */
	public static double[] steer(double[] motion, double[] toTarget, double maxTurn, double speed){
		double[] want = unit(toTarget);
		if (want == null) return motion.clone();
		double[] now = unit(motion);
		if (now == null) return scale(want, speed);
		double dot = Math.max(-1, Math.min(1, now[0] * want[0] + now[1] * want[1] + now[2] * want[2]));
		if (Math.acos(dot) <= maxTurn) return scale(want, speed);
		// the part of the wanted direction square to the current one: the way to turn
		double[] side = unit(new double[]{want[0] - now[0] * dot, want[1] - now[1] * dot, want[2] - now[2] * dot});
		// dead behind: any side will do, level if the spell is not flying straight up or down
		if (side == null) side = unit(Math.abs(now[1]) < 0.99D ? new double[]{-now[2], 0, now[0]} : new double[]{0, -now[2], now[1]});
		double cos = Math.cos(maxTurn), sin = Math.sin(maxTurn);
		return scale(new double[]{now[0] * cos + side[0] * sin, now[1] * cos + side[1] * sin, now[2] * cos + side[2] * sin}, speed);
	}

	private static double[] unit(double[] v){
		double length = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
		return length < 1.0E-6D ? null : scale(v, 1 / length);
	}

	private static double[] scale(double[] v, double by){
		return new double[]{v[0] * by, v[1] * by, v[2] * by};
	}
}

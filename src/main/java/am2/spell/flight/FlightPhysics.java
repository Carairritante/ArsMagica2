package am2.spell.flight;

/**
 * Movement of AM2 Flight (proposal shared/PROPOSTA-VOO-FISICA.md, inspired by the God Wand Block
 * Wings; own code and numbers). Velocities in blocks per tick. Plain arithmetic, tested in
 * FlightPhysicsTest; FlightClient applies it on the client, where movement happens in 1.7.10.
 *
 * Free flight: goes where the camera looks, accelerating to cruise in about 0.5 s and braking
 * smoothly to a hover when the keys are released. Diving builds speed up to the cap, and that momentum
 * is kept afterwards: it fades slowly level and is traded for height climbing. Glide: always forward, speeding up when diving,
 * slowing down when climbing and sinking slowly when level; A/D bank the turn.
 * The speed limiter of phase 1 still applies on top (12 / 8.5 blocks per second).
 */
public final class FlightPhysics {
	/** Default cruise of free flight: 18 blocks per second (config Flight_Cruise_Speed). */
	public static final double CRUISE = 18.0D / 20.0D;
	/** Cruise is reached in about 8 ticks. */
	public static final double ACCEL_TICKS = 8.0D;
	/** Braking per tick with no keys: about 0.6 s to a hover. */
	public static final double DRAG = 0.82D;
	public static final double GLIDE_MIN = 9.0D / 20.0D;

	/** How much stronger the change of velocity is when asking for the opposite of the motion. */
	public static final double BRAKE = 1.7D;
	/** Flying straight sideways (A or D alone): share of the cruise, and how much quicker it gets going. */
	public static final double SIDE_SHARE = 0.62D, SIDE_ACCEL = 1.8D;

	/** A dive steeper than this (downward share of the direction) builds speed. */
	public static final double DIVE_STEEP = 0.30D;
	/** Speed gained per tick diving straight down (blocks per tick): about 12 blocks per second each second. */
	public static final double DIVE_GAIN = 0.030D;
	/** Share of the speed above normal flight that is left after a tick (half of it lasts about 2.3 s). */
	public static final double MOMENTUM_KEEP = 0.985D;
	/** Speed spent per tick climbing straight up with momentum (blocks per tick). */
	public static final double CLIMB_COST = 0.024D;
	/** With momentum the flight bends at least this much per tick (radians): a pull-out stays quick. */
	public static final double TURN_MIN = 0.12D;
	/** The same share for gliding: much slower than the pull towards cruise from below. */
	private static final double GLIDE_EASE_ABOVE = 0.012D, GLIDE_EASE_BELOW = 0.04D;

	/** The pull-up out of a dive ends below this speed (blocks per tick), hovering. */
	public static final double PULL_UP_END = 4.0D / 20.0D;
	/**
	 * Holding S backs away slowly and level, beating the wings forward: never a dive, whatever the
	 * pitch. Diving fast is only facing the way you go.
	 */
	public static final double BACK_SHARE = 0.40D;

	/**
	 * Pull-up (S while diving or gliding): instead of turning back, the flight bends upwards and
	 * trades speed for height, like a bird coming out of a dive, until it is slow enough to hover.
	 */
	public static double[] pullUp(double[] v, float yaw){
		double speed = length(v);
		double h = Math.sqrt(v[0] * v[0] + v[2] * v[2]);
		double[] ahead = h > 1e-4 ? new double[]{v[0] / h, 0, v[2] / h} : new double[]{-Math.sin(Math.toRadians(yaw)), 0, Math.cos(Math.toRadians(yaw))};
		double[] desired = {ahead[0] * 0.5D, 0.86D, ahead[2] * 0.5D};
		double l = length(desired);
		desired[0] /= l; desired[1] /= l; desired[2] /= l;
		double[] cur = speed > 1e-4 ? new double[]{v[0] / speed, v[1] / speed, v[2] / speed} : desired;
		double[] nd = {cur[0] + (desired[0] - cur[0]) * 0.22D, cur[1] + (desired[1] - cur[1]) * 0.22D, cur[2] + (desired[2] - cur[2]) * 0.22D};
		double nl = length(nd);
		if (nl < 1e-5){ nd = desired; nl = 1; }
		double s = speed * 0.92D - 0.015D * Math.max(0, nd[1] / nl);
		s = Math.max(0, s);
		return new double[]{nd[0] / nl * s, nd[1] / nl * s, nd[2] / nl * s};
	}

	/** Wing beat that lifts you, given by a jump press; then the wings need this many ticks. */
	public static final double FLAP_LIFT = 5.5D / 20.0D;
	public static final int FLAP_COOLDOWN = 9;
	/** Lift given when the flight starts in the air (wings open with a strong beat). */
	public static final double TAKEOFF_LIFT = 7.0D / 20.0D;

	private FlightPhysics() {}

	/** Inputs and surroundings of one tick of the weighted free flight. */
	public static final class Input {
		public float yaw, pitch;
		/** -1..1: W/S, A (positive)/D, jump (positive)/sneak. */
		public double forward, strafe, vertical;
		/** Jump was pressed this tick and the wings are ready: a beat that lifts. */
		public boolean flap;
		/** Seconds the wings have been beating (the thrust follows the beat). */
		public double time;
		/** Blocks of air below the feet (large when far from the ground). */
		public double groundBelow = 99;
		public double cruise = CRUISE;
		/** Speed a dive can build up to, blocks per tick (the flight's cap). */
		public double max = 28.0D / 20.0D;
	}

	/**
	 * One tick of free flight with weight: thrust pulses with the wing beat, turns get wider with
	 * speed, climbing costs speed and diving builds it (momentum), jump beats the wings upwards, near the ground
	 * a fast descent flares out, and with no keys it brakes into a hover that bobs gently.
	 */
	public static double[] weighted(double[] v, Input in){
		boolean back = in.forward < 0;
		boolean sideways = in.forward == 0 && in.strafe != 0;
		// Backing away ignores the pitch: only the horizontal facing counts.
		double[] look = look(in.yaw, back ? 0 : in.pitch), left = left(in.yaw);
		double[] wish = {
				look[0] * in.forward + left[0] * in.strafe,
				look[1] * in.forward + in.vertical * 0.6D,
				look[2] * in.forward + left[2] * in.strafe};
		double wl = length(wish);
		double speed = length(v);
		double[] next;
		if (wl < 1e-5){
			// Wings open as an air brake, then a hover that rises and falls with the beat.
			next = new double[]{v[0] * 0.86D, v[1] * 0.80D, v[2] * 0.86D};
			if (next[0] * next[0] + next[2] * next[2] < 0.0001D){ next[0] = 0; next[2] = 0; }
			if (length(next) < 0.03D) next[1] += 0.006D * Math.sin(in.time * Math.PI * 2 / ArcaneWingPose.PERIOD);
		}else{
			double[] dir = {wish[0] / wl, wish[1] / wl, wish[2] / wl};
			// Climbing costs speed, diving gives it.
			double target = back ? in.cruise * BACK_SHARE : sideways ? in.cruise * SIDE_SHARE
					: in.cruise * (1.0D - 0.30D * Math.max(0, dir[1]) + 0.12D * Math.max(0, -dir[1]));
			// Thrust follows the beat (gently, so the flight stays fluid).
			double pulse = 1.0D + 0.12D * Math.sin(in.time * Math.PI * 2 / ArcaneWingPose.PERIOD);
			// Momentum: the velocity only moves a little towards where you want to go each tick, so a
			// change of direction always slows down first (no turning around at full speed).
			// Asking for the opposite of the motion is an air brake: stronger.
			boolean braking = speed > 0.05D && (v[0] * dir[0] + v[1] * dir[1] + v[2] * dir[2]) < -0.2D * speed;
			// A side step starts sharply: a manoeuvre, not a drift.
			double accel = in.cruise / ACCEL_TICKS * pulse * (sideways ? SIDE_ACCEL : braking ? BRAKE : 1.0D);
			double[] diff = {dir[0] * target - v[0], dir[1] * target - v[1], dir[2] * target - v[2]};
			double dl = length(diff);
			next = dl <= accel ? new double[]{dir[0] * target, dir[1] * target, dir[2] * target}
					: new double[]{v[0] + diff[0] / dl * accel, v[1] + diff[1] / dl * accel, v[2] + diff[2] / dl * accel};
			// Momentum: diving, or faster than normal flight, the speed is kept while the flight bends
			// towards where you look (wider the faster). Not backing away, nor turning right round.
			boolean diving = dir[1] < -DIVE_STEEP;
			if (in.forward > 0 && speed > 0.05D && v[0] * dir[0] + v[1] * dir[1] + v[2] * dir[2] > -0.5D * speed
					&& (diving ? speed > 0.75D * in.cruise : speed > target + 0.01D)){
				// a dive builds speed; otherwise what was built fades, faster climbing (speed turned into height)
				double kept = diving ? Math.max(target, Math.min(in.max, speed + DIVE_GAIN * -dir[1]))
						: target + Math.max(0, (speed - target) * MOMENTUM_KEEP - CLIMB_COST * Math.max(0, dir[1]));
				double[] heading = turnTowards(new double[]{v[0] / speed, v[1] / speed, v[2] / speed}, dir,
						Math.max(TURN_MIN, accel / Math.max(kept, in.cruise)));
				next = new double[]{heading[0] * kept, heading[1] * kept, heading[2] * kept};
			}
		}
		if (in.flap) next[1] = Math.max(next[1], 0) + FLAP_LIFT;
		// Flare before the ground: a fast descent slows down instead of hitting it.
		if (next[1] < -0.15D && in.groundBelow < 3.0D) next[1] *= 0.55D + 0.15D * in.groundBelow / 3.0D;
		return next;
	}

	/** The unit vector {@code from} turned towards {@code to} by at most {@code angle} radians. */
	private static double[] turnTowards(double[] from, double[] to, double angle){
		double between = Math.acos(Math.max(-1, Math.min(1, from[0] * to[0] + from[1] * to[1] + from[2] * to[2])));
		if (between <= angle || between < 1e-4) return to;
		double share = angle / between, sin = Math.sin(between);
		double a = Math.sin((1 - share) * between) / sin, b = Math.sin(share * between) / sin;
		return new double[]{from[0] * a + to[0] * b, from[1] * a + to[1] * b, from[2] * a + to[2] * b};
	}

	private static double length(double[] v){ return Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]); }

	/** Look vector from yaw and pitch in degrees (as Entity.getLookVec). */
	public static double[] look(float yawDeg, float pitchDeg){
		double yaw = Math.toRadians(yawDeg), pitch = Math.toRadians(pitchDeg);
		double cp = Math.cos(pitch);
		return new double[]{-Math.sin(yaw) * cp, -Math.sin(pitch), Math.cos(yaw) * cp};
	}

	/** Horizontal left (positive strafe in Minecraft moves left). */
	public static double[] left(float yawDeg){
		double yaw = Math.toRadians(yawDeg);
		return new double[]{Math.cos(yaw), 0, Math.sin(yaw)};
	}

	/**
	 * One tick of free flight.
	 *
	 * @param forward -1..1 (W/S), strafe -1..1 (A positive), vertical -1..1 (jump/sneak)
	 * @param cruise top speed in blocks per tick
	 */
	public static double[] free(double[] v, float yaw, float pitch, double forward, double strafe, double vertical, double cruise){
		double[] look = look(yaw, pitch), left = left(yaw);
		double[] wish = {
				look[0] * forward + left[0] * strafe,
				look[1] * forward + vertical,
				look[2] * forward + left[2] * strafe};
		double wl = length(wish);
		if (wl < 1e-5){
			double[] damped = {v[0] * DRAG, v[1] * DRAG, v[2] * DRAG};
			return length(damped) < 0.004D ? new double[3] : damped;
		}
		double accel = cruise / ACCEL_TICKS;
		double[] target = {wish[0] / wl * cruise, wish[1] / wl * cruise, wish[2] / wl * cruise};
		double[] diff = {target[0] - v[0], target[1] - v[1], target[2] - v[2]};
		double dl = length(diff);
		if (dl <= accel) return target;
		double[] next = {v[0] + diff[0] / dl * accel, v[1] + diff[1] / dl * accel, v[2] + diff[2] / dl * accel};
		double nl = length(next);
		if (nl > cruise){
			next[0] *= cruise / nl;
			next[1] *= cruise / nl;
			next[2] *= cruise / nl;
		}
		return next;
	}

	/**
	 * One tick of gliding.
	 *
	 * @param strafe -1..1 (A positive) banks the turn
	 * @param max top speed in blocks per tick
	 */
	public static double[] glide(double[] v, float yaw, float pitch, double strafe, double max){
		return glide(v, yaw, pitch, strafe, max, CRUISE);
	}

	/** Gliding that settles at {@code cruise} when level (blocks per tick). */
	public static double[] glide(double[] v, float yaw, float pitch, double strafe, double max, double cruise){
		double[] look = look(yaw, pitch), left = left(yaw);
		double speed = Math.max(GLIDE_MIN, length(v));
		// Energy exchange: diving speeds up, climbing slows down.
		speed += look[1] < -0.55D ? -look[1] * 0.070D : -look[1] * 0.035D;
		// Level, it settles at the free-flight cruise (gliding is not slower than flying); speed built by
		// diving is kept much longer.
		speed += (cruise - speed) * (speed > cruise ? GLIDE_EASE_ABOVE : GLIDE_EASE_BELOW);
		speed = Math.max(GLIDE_MIN, Math.min(max, speed));

		double[] desired = {look[0], look[1], look[2]};
		if (strafe != 0){
			double steep = Math.max(0, Math.min(1, (-look[1] - 0.45D) / 0.50D));
			double bank = 0.40D + (0.16D - 0.40D) * steep;
			desired[0] += left[0] * strafe * bank;
			desired[2] += left[2] * strafe * bank;
			double l = length(desired);
			desired[0] /= l; desired[1] /= l; desired[2] /= l;
		}
		double cl = length(v);
		double[] dir = cl > 0.05D ? new double[]{v[0] / cl, v[1] / cl, v[2] / cl} : desired;
		double[] nd = {dir[0] + (desired[0] - dir[0]) * 0.22D, dir[1] + (desired[1] - dir[1]) * 0.22D, dir[2] + (desired[2] - dir[2]) * 0.22D};
		double nl = length(nd);
		if (nl < 1e-5) nd = desired;
		else { nd[0] /= nl; nd[1] /= nl; nd[2] /= nl; }
		double[] next = {nd[0] * speed, nd[1] * speed, nd[2] * speed};
		// Gentle sink when flying level.
		if (look[1] > -0.15D && look[1] < 0.25D) next[1] -= 0.011D;
		return next;
	}
}

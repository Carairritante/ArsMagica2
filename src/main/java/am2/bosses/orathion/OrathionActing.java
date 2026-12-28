package am2.bosses.orathion;

/** Secondary motion sampled from one frame. No world, renderer or server dependencies. */
public final class OrathionActing {
	// The pointing hand leads a command. For all other poses the front right hand leads.
	private static final int[] DELAY = {0, 4, 10, 7};
	private static final double[] LEVER = {1, -.62, .72, -1.12};
	double turn, lean, look, nod, bank;
	// Per-frame contributions, including overlapping attacks. No pose-change trigger is required.
	private double weight, effort, follow, support, sweep, squeeze;
	private double age, strength, recoil, pull;
	private boolean pointing, cinematic;

	private static double ease(double t, double start, double end) {
		double u = Math.max(0, Math.min(1, (t - start) / (end - start)));
		return u * u * (3 - 2 * u);
	}

	public static double impact(double age) {
		// Two ticks to take the blow, three at peak load, then a small counter-movement.
		return ease(age, 0, 2) * (1 - ease(age, 5, 12))
				- .14 * ease(age, 9, 12) * (1 - ease(age, 12, 16));
	}

	private void sample(double step, double power, double hit, boolean left, boolean staged) {
		age = step;
		strength = power;
		recoil = hit;
		pointing = left;
		cinematic = staged;
		pull = weight = effort = follow = support = sweep = squeeze = 0;
		bank = 2.6 * hit;
		double wind = ease(step, 0, 5) * (1 - ease(step, 5, 10));
		double drive = ease(step, 5, 10) * (1 - ease(step, 13, 22));
		double side = left ? -1 : 1;
		turn = side * power * (3.6 * wind - 2.6 * drive) + 2.8 * hit;
		lean = power * (-1.6 * wind + 2.2 * drive) - 3.8 * hit;
		look = -side * power * 3.5 * ease(step, 0, 2) * (1 - ease(step, 3, 9)) + 4.5 * hit;
		nod = power * (1.4 * drive - 2.1 * wind) - 6 * hit;
	}

	/** A cutscene may move the wrists. The beams use this same sample and follow them. */
	public void scene(OrathionFrame f, double step, double power, double hit, double focus) {
		sample(step, power, hit, false, true);
		pull = f.pull * (1 - f.slump);
		// The planet can stop on the timeline during the contest. Breathing continues on animation time.
		double breath = Math.sin(f.time * Math.PI / 32);
		effort = pull * (.79 + .21 * breath);
		support = pull * (.8 + .2 * Math.sin((f.time - 7) * Math.PI / 32));
		lean -= 3.8 * effort;
		bank += 2.4 * effort;
		turn -= 3 * support;
		look += focus;
		nod += 3 * pull;
		f.acting = this;
	}

	/** Contact time comes from the visible hand, even on the second or third blow. */
	public void strike(double t, boolean rising) {
		if (t <= -12 || t >= 14) return;
		double load = ease(t, -12, -6) * (1 - ease(t, -6, 0));
		double hit = ease(t, -5, 0) * (1 - ease(t, 3, 11));
		double release = ease(t, 3, 7) * (1 - ease(t, 7, 14));
		double sign = rising ? -weight : weight;
		double force = sign * (hit - .7 * load - .28 * release);
		turn += 8 * force;
		lean += 7 * force;
		bank += 4.5 * force;
		nod += sign * (3 * hit - 2 * load);
		effort += force;
		// The rear pair catches the weight after the leading shoulder.
		follow += sign * ease(t, -2, 3) * (1 - ease(t, 6, 14));
		support += sign * (load + .4 * hit);
		squeeze += weight * (hit - .45 * load);
	}

	public void grasp(double t, double freed) {
		double reach = weight * ease(t, -10, 0) * (1 - ease(t, 0, 9));
		double grip = weight * ease(t, 0, 7) * (1 - freed);
		double hold = grip * (.88 + .12 * Math.sin((t - 8) * .27));
		lean += 5 * reach - 4 * hold;
		turn += 6 * (reach - hold);
		bank -= 3 * hold;
		nod += 3 * reach + 2 * hold;
		effort += reach - .75 * hold;
		support += hold;
		follow += grip * ease(t, 4, 11);
		squeeze += hold;
	}

	/** x is the signed offset from the arena centre, normalized to the ends of the pass. */
	public void sweep(double t, double x, double duration) {
		double load = weight * ease(t, -10, 0) * (1 - ease(t, duration, duration + 10));
		double side = load * Math.max(-1, Math.min(1, x));
		sweep += side;
		turn += 12 * side;
		bank -= 5 * side;
		lean += 4 * load;
		look += 5 * side;
		support += .7 * load;
	}

	/** Alter the elbow plane around the shoulder-to-wrist axis. In battle the wrist stays locked. */
	double arm(int i, double[] p) {
		int role = pointing ? i ^ 1 : i;
		double t = age - DELAY[role];
		double wind = ease(t, 0, 4) * (1 - ease(t, 4, 8));
		double drive = ease(t, 4, 8) * (1 - ease(t, 10, 18));
		double action = strength * LEVER[role] * (wind - .74 * drive);
		double brace = recoil * LEVER[role];
		double side = (i & 1) == 0 ? 1 : -1;
		if (cinematic) {
			// The rear pair braces lower. Do not extend the already straight rear arms outward.
			p[1] += .45 * action - .38 * brace + (i < 2 ? .18 : -.25) * pull;
			p[2] += .26 * brace - .24 * action;
			p[1] += i < 2 ? .33 * effort : -.32 * support;
			p[2] -= i < 2 ? .30 * effort : .14 * support;
			p[0] += side * (.20 * Math.abs(brace) + .13 * pull);
		}
		// Lead, guard, rear support and delayed counterweight, in rig order.
		double swivel;
		switch (i) {
			case 0: swivel = 23 * effort - 15 * sweep; break;
			case 1: swivel = -12 * effort + 8 * support + 18 * sweep; break;
			case 2: swivel = 15 * support - 12 * follow - 8 * sweep; break;
			default: swivel = -12 * support + 20 * follow + 9 * sweep;
		}
		double grip = i == 0 ? .95 * squeeze : i == 1 ? -.18 * squeeze : .26 * support;
		p[12] = Math.max(.04, Math.min(1.7, p[12] + .21 * action + .28 * brace + .08 * pull + grip));
		return side * (Math.max(-32, Math.min(32, swivel)) + 16 * action + 13 * brace + (i < 2 ? 4 : -5) * pull);
	}

	/** One history per client entity. Damage is read from replicated health, never inferred from particles. */
	public static final class Fight {
		private int phase, actionAge = 40, hitAge = 40, priorAge = 40;
		private float health;
		private double hit, prior;
		private double prevX, prevY, leadX, leadY;
		private OrathionPose pose;

		void tick(int part, float hp, OrathionPose next, float dx, float dy) {
			if (part != phase || pose == null || part == 0) {
				actionAge = hitAge = priorAge = 40;
				hit = prior = 0;
				prevX = prevY = leadX = leadY = 0;
			} else {
				prevX = leadX;
				prevY = leadY;
				leadX += .32 * (Math.max(-6, Math.min(6, .36 * dx)) - leadX);
				leadY += .32 * (Math.max(-5, Math.min(5, .32 * dy)) - leadY);
				actionAge = next != pose ? 0 : Math.min(40, actionAge + 1);
				hitAge = Math.min(40, hitAge + 1);
				priorAge = Math.min(40, priorAge + 1);
				// Keep the previous release underneath a second hit. A volley must not lock the pose.
				if (hp < health && hitAge >= 8) {
					prior = hit;
					priorAge = hitAge;
					hitAge = 0;
					hit = .28 + .72 * Math.min(1, (health - hp) / 100.);
				}
			}
			health = hp;
			phase = part;
			pose = next;
		}

		void apply(OrathionFrame f, float partial) {
			f.acting = null;
			if (phase == 0 || pose == null || pose == OrathionPose.DYING) return;
			double weight = phase == 1 ? .52 : phase == 2 ? .81 : 1;
			double reaction = hit * impact(hitAge + partial) + prior * impact(priorAge + partial);
			double power = pose == OrathionPose.IDLE ? 0 : weight;
			OrathionActing a = new OrathionActing();
			a.sample(actionAge + partial, power, reaction * weight, pose == OrathionPose.POINT, false);
			// Track the replicated aim ahead of the slow neck blend, without turning away from a gaze attack.
			a.look = a.look * (1 - f.point) + prevX + partial * (leadX - prevX);
			a.nod = a.nod * (1 - .85 * f.point) - (prevY + partial * (leadY - prevY));
			if (pose != OrathionPose.EXHAUSTED && pose != OrathionPose.POINT)
				a.weight = weight * (1 - f.slump) * (1 - f.point);
			if (phase == 3) a.lean += 1.7 * (1 - f.slump);
			f.acting = a;
		}
	}
}

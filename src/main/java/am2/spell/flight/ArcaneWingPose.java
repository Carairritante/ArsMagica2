package am2.spell.flight;

/**
 * Movement of the arcane wing added on top of the model (port of {@code sobreposicoes} in
 * Prototipos/AsasArcanas/previa_modelo.py): flapping, fast flight ("planar") and folding on the
 * ground ("recolher"). Plain arithmetic so it can be tested; {@link Sink} receives one bone at a time
 * with pixel offsets and degree rotations, as BlockbenchRigModel overrides expect.
 */
public final class ArcaneWingPose {
	/** Seconds of one flap. */
	public static final double PERIOD = 1.8D;
	public static final float GROW_SECONDS = 1.75F;
	public static final float VANISH_SECONDS = 1.45F;

	/** Blade name, order from shoulder (0) to tip (1), segment of the arm (0..2) and angle. */
	private static final Object[][] BLADES = {
			{"p0", 0.726667, 2, 43.0}, {"p1", 0.806667, 2, 54.0}, {"p2", 0.886667, 2, 66.0},
			{"p3", 0.953333, 2, 79.0}, {"p4", 1.0, 2, 93.0},
			{"s0", 0.126667, 0, 0.0}, {"s1", 0.233333, 0, 5.0}, {"s2", 0.333333, 0, 10.0},
			{"s3", 0.433333, 1, 15.0}, {"s4", 0.52, 1, 21.0}, {"s5", 0.6, 1, 28.0}, {"s6", 0.666667, 1, 35.0},
			{"c0", 0.073333, 0, -4.0}, {"c1", 0.213333, 0, 4.0}, {"c2", 0.36, 1, 12.0},
			{"c3", 0.493333, 1, 24.0}, {"c4", 0.626667, 1, 36.0}, {"c5", 0.78, 2, 52.0}, {"c6", 0.906667, 2, 72.0},
	};

	public interface Sink {
		/** {@code bone} in lower case; dz in pixels, rotations in degrees (added to the model's). */
		void bone(String bone, float dz, float rx, float ry, float rz);
	}

	private ArcaneWingPose() {}

	public static double lerp(double a, double b, double f){ return a + (b - a) * f; }

	public static double smooth(double x){
		x = Math.min(1.0D, Math.max(0.0D, x));
		return x * x * (3 - 2 * x);
	}

	/** Sine whose fall is quicker than its rise (a wing beat). */
	public static double wave(double p){ return Math.sin(p + 0.35D * Math.sin(p)); }

	/** Flap strength while growing ({@code surgir}) or vanishing ({@code sumir}); 1 otherwise. */
	public static double force(String anim, double animTime){
		if ("surgir".equals(anim)) return smooth((animTime - 0.9D) / 0.85D);
		if ("sumir".equals(anim)) return 1.0D - smooth(animTime / 0.5D);
		return 1.0D;
	}

	/**
	 * @param t seconds since this wing appeared
	 * @param glide 0..1, fast flight
	 * @param fold 0..1, resting on the ground
	 * @param force 0..1, flap strength
	 */
	public static void pose(double t, double glide, double fold, double force, Sink out){
		poseState(t * Math.PI * 2 / PERIOD, glide, fold, force, State.NEUTRAL, out);
	}

	/**
	 * Flight states that change the wing (each 0..1, turn -1..1), blended smoothly by WingClient.
	 * NEUTRAL reproduces the prototype exactly.
	 */
	public static final class State {
		public static final State NEUTRAL = new State();
		/** Hovering: slow, wide beats. */
		public double hover;
		/** Climbing: strong, quick beats. */
		public double climb;
		/** Sudden stop or landing: wings thrown forward as an air brake, blades fanned open. */
		public double brake;
		/** Diving: wings tucked along the body like a falcon. */
		public double dive;
		/** Turning: the inner wing dips, the outer one rises (positive = to the right). Not mirrored. */
		public double turn;
		/** Body lying along the flight: the wings rise into a V so they read as wings from behind. */
		public double lying;
		/** Fast flight before the sweep fades with lying: the beat dies down all the same. */
		public double soar;
		/** Backing away (moving opposite to where the body faces): quick strong beats thrown forward. */
		public double back;
		/**
		 * Flying sideways (positive = to the right): the wing away from that side rises and pushes, the one
		 * on it drops and half folds.
		 */
		public double side;
		/** 1 in game: the wing rows (0 keeps the beat of the prototypes). */
		public double rowing;
		/** Single movements (WingBeats): degrees raising the arm, forearm and hand, and the tip gathered in (0..1). */
		public double kickArm, kickFore, kickHand, gather;
	}

	/** How strongly the wings beat (0 = still): less fast, gliding or braking, none diving or folded. */
	public static double beatStrength(double glide, double fold, State st){
		double r = Math.max(fold, 0.45D * st.dive);
		double amp = 1.0D + 0.25D * st.hover + 0.30D * st.climb + 0.60D * st.back + 0.35D * Math.abs(st.side);
		return lerp(1.0D, 0.10D, Math.max(glide, st.soar)) * (1 - r) * (1 - st.dive) * (1 - 0.85D * st.brake) * amp;
	}

	/** Positive on the way up of the beat, negative on the way down (the rate of {@link #wave}). */
	public static double rise(double p){ return Math.cos(p + 0.35D * Math.sin(p)); }

	/** Seconds of one beat for a state: slower when hovering, quicker when climbing. */
	public static double period(State s){
		return PERIOD * (1.0D + 0.35D * s.hover) * (1.0D - 0.40D * s.climb) * (1.0D - 0.25D * s.back) * (1.0D - 0.20D * Math.abs(s.side));
	}

	/**
	 * @param p phase of the beat in radians (accumulated, so the period can change smoothly)
	 */
	public static void poseState(double p, double glide, double fold, double force, State st, Sink out){
		double g = glide;
		// Diving: no beat, the wings half tucked and swept back along the body like a stooping falcon.
		double d = st.dive;
		double r = Math.max(fold, 0.45D * d);
		double both = force * beatStrength(glide, fold, st);
		double b = st.brake, turn = st.turn;
		for (int side = 0; side < 2; side++){
			int sign = side == 0 ? 1 : -1;
			String s = side == 0 ? "d" : "e";
			double tremor = 1.3D * Math.sin(p * 4) * g;
			// flying sideways: this wing leads (towards that side) or pushes (away from it)
			double leads = Math.max(0, st.side * sign), pushes = Math.max(0, -st.side * sign);
			double beat = both * (1 + 0.50D * pushes - 0.45D * leads);
			// Rowing: the wing half folds at the wrist on the way up and reaches out on the way down.
			double stroke = st.rowing * Math.min(1.4D, beat), rise = rise(p - 0.4D);
			double up = stroke * Math.max(0, rise), down = stroke * Math.max(0, -rise);
			double gather = Math.min(1.0D, up + st.gather);
			bone(out, "asa_" + s, sign, 0,
					13.0D * wave(p) * beat - 10.0D * g + 20.0D * r + 1.2D * Math.sin(p) * r + 18.0D * b - 12.0D * turn * sign + 15.0D * st.lying + 6.0D * st.back
							+ 14.0D * pushes - 12.0D * leads + st.kickArm,
					7.0D * Math.cos(p) * beat - 30.0D * g - 16.0D * r + 38.0D * b - 42.0D * d + 30.0D * st.back - 14.0D * leads);
			bone(out, "antebraco_" + s, sign, 0.6D * r,
					9.0D * wave(p - 0.75D) * beat + tremor - 6.0D * g - 92.0D * r + 10.0D * b - 6.0D * turn * sign - 24.0D * leads
							+ st.kickFore - 5.0D * up,
					6.0D * Math.cos(p - 0.75D) * beat - 15.0D * g - 6.0D * r + 22.0D * b - 24.0D * d + 18.0D * st.back - 12.0D * gather + 3.0D * down);
			bone(out, "mao_" + s, sign, 0.5D * r,
					12.0D * wave(p - 1.5D) * beat + tremor - 8.0D * g - 34.0D * r - 10.0D * leads + st.kickHand - 18.0D * up,
					7.0D * Math.cos(p - 1.5D) * beat - 12.0D * g + 18.0D * b - 16.0D * d + 12.0D * st.back - 30.0D * gather + 8.0D * down);
			for (Object[] blade : BLADES){
				double order = (Double)blade[1];
				int seg = (Integer)blade[2];
				double ang = (Double)blade[3];
				double lag = 3.6D * Math.sin(p - 1.7D - 2.4D * order) * beat;
				// Fast flight lines the blades up outwards; folded, they point down again.
				double align = (62.0D - ang * 0.45D) * Math.max(g, 0.6D * d) * (0.35D + 0.65D * order);
				double fold2 = (seg == 0 ? -16.0D : seg == 1 ? 78.0D - ang * 0.55D : 122.0D - ang) * r;
				// Air brake: the blades fan open, more towards the tip.
				double fan = 25.0D * order * b;
				// gathered in on the way up, the blades line up towards the tip
				double close = (62.0D - ang * 0.45D) * 0.32D * gather * (0.35D + 0.65D * order);
				bone(out, "lamina_" + s + "_" + blade[0], sign, 0, lag + align * 0.5D + fold2 + fan + close, 0);
			}
		}
		out.bone("nucleo", 0, 0, 0, (float)(8.0D * Math.sin(p / 2)));
	}

	/** rz and ry mirror with the side; the prototype uses (0, ry*side, rz*side) and t = (0, 0, dz). */
	private static void bone(Sink out, String name, int sign, double dz, double rz, double ry){
		out.bone(name, (float)dz, 0, (float)(ry * sign), (float)(rz * sign));
	}

	/** Number of bones {@link #pose} writes (both sides). */
	public static int boneCount(){
		return 2 * (3 + BLADES.length) + 1;
	}
}

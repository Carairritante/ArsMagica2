package am2.client.guardian;

/** The bones and the skin of one of the Ender Guardian's wings, as numbers only, so that they can be tested. */
final class EnderWing {
	/** Lengths of the two bones of the arm and of the four fingers, in units. */
	private static final double UPPER = 20, FORE = 23;
	private static final double[] FINGER = {42, 44, 40, 34}, OPEN = {-4, -40, -74, -104}, SHUT = {-85, -90, -95, -100};
	static final int SHOULDER = 0, ELBOW = 1, WRIST = 2, TIP = 3, HIP = 7;

	private EnderWing(){}

	/**
	 * Shoulder, elbow, wrist, four tips, and where the skin is sewn to his back: how far out and how far up of the
	 * shoulder each is, on a wing laid flat. spread is 0 shut, 1 open.
	 */
	static double[][] flat(double spread){
		double[][] p = new double[8][];
		double s = GuardianShapes.clamp(spread);
		p[SHOULDER] = new double[]{0, 0};
		p[ELBOW] = from(p[SHOULDER], UPPER, GuardianShapes.lerp(66, 42, s));
		p[WRIST] = from(p[ELBOW], FORE, GuardianShapes.lerp(-74, 20, s));
		for (int i = 0; i < 4; i++) p[TIP + i] = from(p[WRIST], FINGER[i], GuardianShapes.lerp(SHUT[i], OPEN[i], s));
		p[HIP] = new double[]{1, -19};
		return p;
	}

	private static double[] from(double[] a, double length, double degrees){
		double r = Math.toRadians(degrees);
		return new double[]{a[0] + Math.cos(r) * length, a[1] + Math.sin(r) * length};
	}

	/**
	 * A point of the flat wing in the space of his chest, from the shoulder: lifted, swept forward and curled around
	 * him. side is 1 for the left wing, which is at +x, and -1 for the right one. bulge pushes it off the skin.
	 */
	static double[] placed(double[] flat, int side, double lift, double sweep, double curl, double bulge){
		double f = Math.toRadians(lift), u = flat[0] * Math.cos(f) - flat[1] * Math.sin(f), v = flat[0] * Math.sin(f) + flat[1] * Math.cos(f);
		double w = Math.toRadians(sweep), c = Math.toRadians(curl), x, z, end = w + c * u;
		if (Math.abs(c) < 1.0E-5D){
			x = Math.cos(w) * u;
			z = Math.sin(w) * u;
		}else{
			x = (Math.sin(end) - Math.sin(w)) / c;
			z = (Math.cos(w) - Math.cos(end)) / c;
		}
		return new double[]{side * (x - Math.sin(end) * bulge), v, z + Math.cos(end) * bulge};
	}

	/** The skin between two bones: a point at k along its free edge, 0..1, and out along the way there, 0..1. */
	static double[] skin(double[] root, double[] a, double[] b, double k, double out){
		double mx = (a[0] + b[0]) / 2, my = (a[1] + b[1]) / 2, cx = mx + (root[0] - mx) * 0.42D, cy = my + (root[1] - my) * 0.42D, l = 1 - k;
		double ex = l * l * a[0] + 2 * l * k * cx + k * k * b[0], ey = l * l * a[1] + 2 * l * k * cy + k * k * b[1];
		return new double[]{root[0] + (ex - root[0]) * out, root[1] + (ey - root[1]) * out};
	}
}

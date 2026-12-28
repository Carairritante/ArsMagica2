package am2.cinematics.client;

import am2.cinematics.scene.Pose;
import am2.spell.telekinesis.ColossusRules;

/**
 * The caster's body while the Colossus Hand carries out an order, laid over the pose of holding: the giant hand does
 * what this arm does. Angles as in {@link GoldenPose}.
 */
public final class ColossusPose {
	/** Tick, waist, chest yaw, chest roll, head, right arm and left arm. */
	private static final double[][]
			WIND = {{0, 0, 0, 0, 0, -75, 0, 14, -20, -20, 0, -26, -40},
					{3, -9, -24, 5, -4, -128, -14, 34, -62, -62, 6, -20, -18},
					{5, -13, -31, 7, -5, -152, -18, 30, -78, -80, 10, -16, -10}},
			SLAM = {{0, 0, 0, 0, 0, -75, 0, 14, -20, -20, 0, -26, -40},
					{4, -9, 2, 0, -12, -150, -6, 12, -22, -120, 8, -16, -30},
					{7, -15, 0, 0, -18, -178, -4, 8, -8, -168, 4, -8, -12},
					{9, 14, 0, 0, 4, -110, -4, 6, -4, -104, 6, -6, -6},
					{10, 31, 0, 0, 10, -62, -6, 6, -4, -58, 8, -6, -6},
					{14, 28, 0, 0, 8, -60, -6, 8, -8, -54, 8, -8, -12},
					{16, 6, 0, 0, 2, -72, -2, 12, -18, -30, 4, -20, -30}},
			CRUSH = {{0, 0, 0, 0, 0, -75, 0, 14, -20, -20, 0, -26, -40},
					{3, 4, 8, 0, 4, -84, -8, 12, -52, -74, 24, 6, -58},
					{7, 13, 10, -3, 8, -80, -14, 12, -74, -78, 34, 10, -72},
					{9, 3, 6, 0, 2, -82, -6, 12, -34, -54, 16, -8, -52}};

	private ColossusPose(){}

	/**
	 * @param k the pose of holding, changed here
	 * @param tick since the order began
	 * @param share 0 leaves the pose alone, 1 puts the order's in its place
	 */
	public static void order(Pose.Key k, byte phase, double tick, double pitch, double share){
		double[][] keys = phase == ColossusRules.WIND ? WIND : phase == ColossusRules.SLAM ? SLAM : phase == ColossusRules.CRUSH ? CRUSH : null;
		if (keys == null || share <= 0) return;
		double[] at = sample(keys, tick);
		double w = Math.min(1.0D, tick / 2.5D) * Math.min(1.0D, share);
		if (phase != ColossusRules.WIND) w *= Math.max(0, Math.min(1, (keys[keys.length - 1][0] + 1.0D - tick) / 2.0D));
		double aim = phase == ColossusRules.CRUSH ? Math.max(-55, Math.min(55, pitch)) : 0;
		k.weight += (1 - k.weight) * w;
		k.waist += (at[1] - k.waist) * w;
		k.chestYaw += (at[2] - k.chestYaw) * w;
		k.chestRoll += (at[3] - k.chestRoll) * w;
		k.head += (at[4] - k.head) * w;
		double tremble = phase == ColossusRules.CRUSH ? 2.5D * Math.sin(tick * 5.0D) : 0;
		for (int i = 0; i < 4; i++){
			k.right[i] += (at[5 + i] + (i == 0 ? aim + tremble : 0) - k.right[i]) * w;
			k.left[i] += (at[9 + i] + (i == 0 ? aim - tremble : 0) - k.left[i]) * w;
		}
	}

	private static double[] sample(double[][] keys, double tick){
		if (tick >= keys[keys.length - 1][0]) return keys[keys.length - 1];
		int n = 0;
		while (n + 2 < keys.length && tick >= keys[n + 1][0]) n++;
		double[] a = keys[n], b = keys[n + 1], out = new double[a.length];
		double u = Math.max(0, Math.min(1, (tick - a[0]) / (b[0] - a[0])));
		u = u * u * (3 - 2 * u);
		for (int i = 0; i < out.length; i++) out[i] = a[i] + (b[i] - a[i]) * u;
		return out;
	}
}

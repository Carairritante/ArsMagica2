package am2.client.arsenal;

import am2.cinematics.scene.Pose;

/** The king's body in the finale: an arm raised to the sky while the giant sword comes, brought down with it. */
final class ArsenalPose {
	private static final double FROM = 12.7D, UP = 13.5D, DROP = ArsenalScene.IMPACT - 0.32D, OVER = ArsenalScene.IMPACT + 1.1D;

	private ArsenalPose(){}

	/** Fills the pose for a moment of the show; false when the body is the game's own. */
	static boolean sentence(Pose.Key pose, double t){
		if (t <= FROM || t >= OVER) return false;
		double raised = ArsenalScene.smooth((t - FROM) / (UP - FROM)), fallen = ArsenalScene.smooth((t - DROP) / (ArsenalScene.IMPACT - DROP));
		pose.weight = Math.min(raised, 1.0D - ArsenalScene.smooth((t - ArsenalScene.IMPACT - 0.45D) / 0.6D));
		double strain = Math.sin(t * 9.0D) * 1.2D * raised * (1.0D - fallen);
		pose.right[Pose.X] = mix(-40.0D - 132.0D * raised, -48.0D, fallen) + strain;
		pose.right[Pose.Y] = mix(0.0D, -14.0D, fallen);
		pose.right[Pose.Z] = mix(9.0D, 0.0D, fallen);
		pose.right[Pose.ELBOW] = mix(-10.0D, -4.0D, fallen);
		pose.left[Pose.X] = mix(14.0D, 34.0D, fallen);
		pose.left[Pose.Z] = mix(-26.0D, -34.0D, fallen);
		pose.left[Pose.ELBOW] = mix(-32.0D, -18.0D, fallen);
		pose.waist = mix(-9.0D * raised, 24.0D, fallen);
		pose.chestYaw = mix(-8.0D * raised, 14.0D, fallen);
		pose.head = mix(-26.0D * raised, 8.0D, fallen);
		return pose.weight > .001D;
	}

	private static double mix(double a, double b, double u){
		return a + (b - a) * u;
	}
}

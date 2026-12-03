package am2.spell.flight;

import am2.AMCore;
import cpw.mods.fml.relauncher.ReflectionHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;

import java.lang.reflect.Field;

/**
 * Camera of the local player flying with AM2 wings: a light tilt into turns, a wider view at speed and, in
 * third person, a camera that falls back with the speed and closes in on a hard brake. The tilt uses
 * Minecraft's own camera roll (EntityRenderer.camRoll, applied by orientCamera and always 0 in vanilla), the
 * distance its third person distance. All are client options (0 turns them off).
 */
final class FlightCamera {
	/** The wider view starts above this speed (blocks per second) and is full at FOV_FULL. */
	static final double FOV_START = 8.0D, FOV_FULL = 28.0D;
	/** Share of the body's bank the camera follows, before the configured cap. */
	static final double ROLL_SHARE = 0.45D;

	/** Blocks the third person camera closes in on a hard brake. */
	static final double BRAKE_IN = 1.0D;

	private static Field camRoll, camDistance;
	private static boolean failed, distanceFailed;
	private static double roll, fov, extra;
	/** The distance the game had before the flight touched it (NaN: untouched). */
	private static double original = Double.NaN;

	private FlightCamera() {}

	/** Camera tilt (degrees, positive banking right) for the body's bank, capped at max. */
	static double rollFor(double bodyRoll, double max){
		return Math.max(-max, Math.min(max, bodyRoll * ROLL_SHARE));
	}

	/** Extra field of view (fraction) for a speed (blocks per second), up to max. */
	static double fovFor(double speed, double max){
		return max * ArcaneWingPose.smooth((speed - FOV_START) / (FOV_FULL - FOV_START));
	}

	/** Blocks added to the third person distance for a speed (blocks per second) and a brake (0..1), up to max. */
	static double distanceFor(double speed, double brake, double max){
		if (speed <= 0 || max <= 0) return 0;
		return max * ArcaneWingPose.smooth((speed - FOV_START) / (FOV_FULL - FOV_START))
				- Math.min(1.0D, brake) * Math.min(BRAKE_IN, max);
	}

	/**
	 * Once per client tick (after EntityRenderer kept last tick's roll for the interpolation).
	 * @param speed speed of the local player, blocks per second (0 when not flying with open wings)
	 * @param bodyRoll bank of the body, degrees (0 when not flying)
	 * @param brake 0..1, the wings braking
	 */
	static void tick(Minecraft mc, double speed, double bodyRoll, double brake){
		double targetExtra = distanceFor(speed, brake, AMCore.config.flightCameraDistance());
		// falls back gently, closes in quicker
		extra += (targetExtra - extra) * (targetExtra < extra ? 0.18D : 0.06D);
		if (targetExtra == 0 && Math.abs(extra) < 0.01D) extra = 0;
		setDistance(mc);
		double maxRoll = AMCore.config.flightCameraRoll();
		double targetRoll = maxRoll > 0 ? rollFor(bodyRoll, maxRoll) : 0;
		roll += (targetRoll - roll) * 0.25D;
		if (Math.abs(roll) < 0.01D && targetRoll == 0){
			if (roll != 0) setRoll(mc, 0);
			roll = 0;
		}else{
			setRoll(mc, roll);
		}
		double targetFov = fovFor(speed, AMCore.config.flightCameraFov());
		fov += (targetFov - fov) * 0.12D;
		if (fov < 1e-4D && targetFov == 0) fov = 0;
	}

	/** Multiplier for the field of view this tick (1 when not flying). */
	static float fovFactor(){
		return (float)(1.0D + fov);
	}

	static void reset(Minecraft mc){
		if (roll != 0) setRoll(mc, 0);
		roll = fov = extra = 0;
		setDistance(mc);
	}

	/** Writes the third person distance while flying and gives the game's own back afterwards. */
	private static void setDistance(Minecraft mc){
		if (distanceFailed || mc.entityRenderer == null || extra == 0 && original != original) return;
		try {
			if (camDistance == null)
				camDistance = ReflectionHelper.findField(EntityRenderer.class, "thirdPersonDistance", "field_78490_B");
			if (original != original) original = camDistance.getFloat(mc.entityRenderer);
			camDistance.setFloat(mc.entityRenderer, (float)(original + extra));
			if (extra == 0) original = Double.NaN;
		} catch (Throwable e) {
			distanceFailed = true; // another mod changed the renderer: the camera stays where it was
		}
	}

	private static void setRoll(Minecraft mc, double degrees){
		if (failed || mc.entityRenderer == null) return;
		try {
			if (camRoll == null) camRoll = ReflectionHelper.findField(EntityRenderer.class, "camRoll", "field_78495_O");
			camRoll.setFloat(mc.entityRenderer, (float)degrees);
		} catch (Throwable e) {
			failed = true; // another mod changed the renderer: no tilt, flight works the same
		}
	}
}

package am2.client.arsenal;

import am2.AMCore;
import am2.client.slash.SlashCamera;
import cpw.mods.fml.relauncher.ReflectionHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;

import java.lang.reflect.Field;

/**
 * While the caster channels the Arsenal, the camera goes in front of him, looking back at the wall of gates that
 * opens behind him, and returns when the channel ends. A client option (Arsenal_Camera).
 */
final class ArsenalCamera {
	/** Blocks in front of the caster: close as they rise, then back as the wall of gates grows. */
	private static final float NEAR = 6.0F, FAR = 21.0F;

	private static boolean on;
	private static int view;
	private static float distance;
	private static Field field;
	private static boolean failed;

	private ArsenalCamera(){}

	static void begin(Minecraft mc){
		if (on || !AMCore.config.arsenalCamera()) return;
		// one camera at a time: a World Slash still being watched gives back the player's own view and distance first
		SlashCamera.end(mc);
		on = true;
		view = mc.gameSettings.thirdPersonView;
		mc.gameSettings.thirdPersonView = 2;
		try {
			if (!failed && field == null)
				field = ReflectionHelper.findField(EntityRenderer.class, "thirdPersonDistance", "field_78490_B");
			if (field != null){
				distance = field.getFloat(mc.entityRenderer);
				field.setFloat(mc.entityRenderer, NEAR);
			}
		} catch (Throwable e){
			failed = true;
		}
	}

	/** Every tick of the channel: how far the camera is. */
	static void tick(Minecraft mc, double seconds){
		if (!on || field == null || failed) return;
		try {
			field.setFloat(mc.entityRenderer, NEAR + (FAR - NEAR) * (float)ArsenalScene.smooth((seconds - 0.6D) / 5.0D));
		} catch (Throwable e){
			failed = true;
		}
	}

	static void end(Minecraft mc){
		if (!on) return;
		on = false;
		mc.gameSettings.thirdPersonView = view;
		try {
			if (field != null) field.setFloat(mc.entityRenderer, distance);
		} catch (Throwable e){
			failed = true;
		}
	}
}

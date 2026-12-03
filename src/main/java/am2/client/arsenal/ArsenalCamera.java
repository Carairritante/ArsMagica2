package am2.client.arsenal;

import am2.AMCore;
import cpw.mods.fml.relauncher.ReflectionHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;

import java.lang.reflect.Field;

/**
 * While the caster channels the Arsenal, the camera goes in front of him, looking back at the wall of gates that
 * opens behind him, and returns when the channel ends. A client option (Arsenal_Camera).
 */
final class ArsenalCamera {
	/** Blocks in front of the caster. */
	private static final float DISTANCE = 18.0F;

	private static boolean on;
	private static int view;
	private static float distance;
	private static Field field;
	private static boolean failed;

	private ArsenalCamera(){}

	static void begin(Minecraft mc){
		if (on || !AMCore.config.arsenalCamera()) return;
		on = true;
		view = mc.gameSettings.thirdPersonView;
		mc.gameSettings.thirdPersonView = 2;
		try {
			if (!failed && field == null)
				field = ReflectionHelper.findField(EntityRenderer.class, "thirdPersonDistance", "field_78490_B");
			if (field != null){
				distance = field.getFloat(mc.entityRenderer);
				field.setFloat(mc.entityRenderer, DISTANCE);
			}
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

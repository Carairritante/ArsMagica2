package am2.client.slash;

import am2.AMCore;
import am2.spell.slash.SlashRules;
import cpw.mods.fml.relauncher.ReflectionHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;

import java.lang.reflect.Field;

/**
 * While the World Slash is drawn the camera leaves the caster's eyes: it goes behind and a little above, far enough for
 * a line as long as a building, and it comes back once the cut has been seen landing. It looks where the player looks,
 * so moving, flying and turning stay with the player. The server works from the same place: what is under the line on
 * the screen is what is cut. The option Slash_Camera turns it off.
 */
public final class SlashCamera {
	/**
	 * Seconds to go out and to come back; how long it stays after the line was let go, until what is left can be seen;
	 * and after how long it leaves at once for a player who moves or acts.
	 */
	private static final double OUT = 0.35D, BACK = 0.55D, LANDS = SlashRules.GOLDEN_DELAY / 20.0D, WATCH = LANDS + WorldRift.GONE + 1.0D, FREE = LANDS + 1.2D;
	/** Shares of the whole way that are tried, and how much higher, when something is behind the player. */
	private static final double[] SHARES = {1.0D, 0.8D, 0.62D, 0.45D, 0.3D}, HIGHER = {1.0D, 1.4D};

	private static boolean on;
	private static double began, leaves, free, back, lift;
	private static int view;
	private static float distance;
	private static Field[] fields;

	private SlashCamera(){}

	/** The drawing screen opens. */
	static void begin(Minecraft mc){
		if (on) end(mc);
		back = lift = 0;
		if (!AMCore.config.slashCamera() || mc.thePlayer == null || mc.renderViewEntity != mc.thePlayer) return;
		if (!place(mc)) return;
		view = mc.gameSettings.thirdPersonView;
		try {
			if (fields == null) fields = new Field[]{
					ReflectionHelper.findField(EntityRenderer.class, "thirdPersonDistance", "field_78490_B"),
					ReflectionHelper.findField(EntityRenderer.class, "thirdPersonDistanceTemp", "field_78491_C")};
			distance = fields[0].getFloat(mc.entityRenderer);
			for (Field field : fields) field.setFloat(mc.entityRenderer, 0.0F);
		} catch (Exception e){
			// without the game's own distance out of the way the line would not be where it is drawn
			fields = null;
			back = lift = 0;
			return;
		}
		mc.gameSettings.thirdPersonView = 1;
		on = true;
		began = SlashEffects.now();
		leaves = free = Double.MAX_VALUE;
	}

	/** The first place behind the player with nothing in between. */
	private static boolean place(Minecraft mc){
		EntityClientPlayerMP p = mc.thePlayer;
		for (double share : SHARES) for (double higher : HIGHER){
			double b = SlashRules.CAMERA_BACK * share, l = SlashRules.CAMERA_LIFT * share * higher;
			double[] c = SlashRules.camera(p.rotationYaw, p.rotationPitch, b, l);
			boolean clear = true;
			for (int corner = 0; corner < 5 && clear; corner++){
				double x = corner == 4 ? 0 : (corner & 1) == 0 ? -0.35D : 0.35D, y = corner == 4 ? 0 : (corner & 2) == 0 ? -0.35D : 0.35D;
				clear = mc.theWorld.func_147447_a(Vec3.createVectorHelper(p.posX, p.posY, p.posZ),
						Vec3.createVectorHelper(p.posX + c[0] * 1.04D + x, p.posY + c[1] * 1.04D + y, p.posZ + c[2] * 1.04D + x), false, true, false) == null;
			}
			if (clear){
				back = b;
				lift = l;
				return true;
			}
		}
		return false;
	}

	/** The drawing is over. When something was drawn the camera stays to see it land. */
	static void release(boolean cut){
		if (!on) return;
		leaves = SlashEffects.now() + (cut ? WATCH : 0.0D);
		free = SlashEffects.now() + FREE;
	}

	/** Whether it has arrived: before that, what is under the mouse is still moving. */
	static boolean settled(){
		return !on || SlashEffects.now() - began >= OUT;
	}

	static double back(){
		return back;
	}

	static double lift(){
		return lift;
	}

	/** Once a tick: gives the view back when it is time, or when something else has taken it. */
	static void tick(Minecraft mc){
		if (!on) return;
		boolean mine = mc.theWorld != null && mc.thePlayer != null && !mc.thePlayer.isDead && mc.renderViewEntity == mc.thePlayer;
		if (mine && mc.gameSettings.thirdPersonView != 1){
			// the player chose another view meanwhile: theirs stays
			view = mc.gameSettings.thirdPersonView;
			mine = false;
		}
		if (mine && leaves > SlashEffects.now() && SlashEffects.now() > free && acts(mc)) leaves = SlashEffects.now();
		if (!mine || SlashEffects.now() > leaves + BACK) end(mc);
	}

	private static boolean acts(Minecraft mc){
		GameSettings keys = mc.gameSettings;
		return mc.thePlayer.moveForward != 0 || mc.thePlayer.moveStrafing != 0 || keys.keyBindJump.getIsKeyPressed() || keys.keyBindSneak.getIsKeyPressed()
				|| keys.keyBindAttack.getIsKeyPressed() || keys.keyBindUseItem.getIsKeyPressed();
	}

	/** Gives the view and the distance back at once; nothing when it is not in use. */
	public static void end(Minecraft mc){
		if (!on) return;
		on = false;
		mc.gameSettings.thirdPersonView = view;
		try {
			for (Field field : fields) field.setFloat(mc.entityRenderer, distance);
		} catch (Exception e){
			fields = null;
		}
	}

	private static double share(){
		double now = SlashEffects.now(), in = SlashShapes.easeOut((now - began) / OUT), t = SlashShapes.clamp((now - leaves) / BACK);
		return in * (1.0D - t * t * (3.0D - 2.0D * t));
	}

	/** Right after the game has placed its camera in the eyes of the player (see AMGuiHelper.shiftView). */
	public static void shift(float partial){
		Minecraft mc = Minecraft.getMinecraft();
		if (!on || mc.thePlayer == null || mc.renderViewEntity != mc.thePlayer || mc.gameSettings.thirdPersonView != 1) return;
		EntityClientPlayerMP p = mc.thePlayer;
		double[] c = SlashRules.camera(p.prevRotationYaw + (p.rotationYaw - p.prevRotationYaw) * partial,
				p.prevRotationPitch + (p.rotationPitch - p.prevRotationPitch) * partial, back * share(), lift * share());
		GL11.glTranslated(-c[0], -c[1], -c[2]);
	}
}

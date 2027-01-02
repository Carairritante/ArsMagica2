package am2.client.shield;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import am2.shield.ManaShieldWard;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.StatCollector;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.opengl.GL11;

/**
 * Raises the Mana Shield's hexagons where a blocked hit came from, or around the whole body for fire and
 * blasts, as told by the server, and shows when the shield is switched or comes back. The drawing itself is in {@link ShieldHexagons}.
 */
public class ManaShieldRenderer {
	private static final int MAX_PER_ENTITY = 16;
	/** Hits without a side (poison, magic from nowhere): faint panels all round. */
	private static final double[][] AROUND = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};

	private static final class Effect {
		int entity;
		double x, y, z;
		long born;
		boolean faint, shatter;
	}

	/** How long the whole-body shell stays after the last word from the server. */
	private static final long FULL_HOLD = 1000L, FULL_FADE = 300L;

	private static final class Shell {
		long born, until;
	}

	private static final List<Effect> EFFECTS = new CopyOnWriteArrayList<Effect>();
	private static final Map<Integer, Shell> SHELLS = new ConcurrentHashMap<Integer, Shell>();
	private static String notice;
	private static long noticeUntil;

	/** MANA_SHIELD_HIT packet. */
	public static void onPacket(int entityId, byte kind, float x, float y, float z){
		if (kind == ManaShieldWard.HIT_SIDE){
			add(entityId, x, y, z, false);
		}else if (kind == ManaShieldWard.HIT_AROUND){
			for (double[] side : AROUND) add(entityId, side[0], side[1], side[2], true);
		}else if (kind == ManaShieldWard.HIT_SHATTER){
			SHELLS.remove(entityId);
			for (Effect effect : EFFECTS)
				if (effect.entity == entityId) EFFECTS.remove(effect);
			Effect effect = new Effect();
			effect.entity = entityId;
			effect.shatter = true;
			effect.born = Minecraft.getSystemTime();
			EFFECTS.add(effect);
			if (isSelf(entityId)) {
				show("am2.shield.hud.broken");
				am2.cinematics.client.CombatImpactPass.trigger(
						System.nanoTime() * 1e-9D,
						am2.cinematics.client.CombatImpactState.Kind.SHIELD_BREAK,
						0.95F, 0.5D, 0.5D, new float[]{0.38F, 0.88F, 1.0F});
			}
		}else if (kind == ManaShieldWard.HIT_FULL){
			long now = Minecraft.getSystemTime();
			Shell shell = SHELLS.get(entityId);
			if (shell == null || shell.until < now){
				shell = new Shell();
				shell.born = now;
				SHELLS.put(entityId, shell);
			}
			shell.until = now + FULL_HOLD;
		}else if (isSelf(entityId)){
			show(kind == ManaShieldWard.NOTICE_ON ? "am2.shield.hud.on"
					: kind == ManaShieldWard.NOTICE_OFF ? "am2.shield.hud.off" : "am2.shield.hud.back");
		}
	}

	private static boolean isSelf(int entityId){
		return Minecraft.getMinecraft().thePlayer != null && Minecraft.getMinecraft().thePlayer.getEntityId() == entityId;
	}

	private static void show(String key){
		notice = StatCollector.translateToLocal(key);
		noticeUntil = Minecraft.getSystemTime() + 2500L;
	}

	/** A hit near an existing panel keeps that one up instead of stacking another on it. */
	private static void add(int entityId, double x, double y, double z, boolean faint){
		long now = Minecraft.getSystemTime();
		Effect oldest = null;
		int count = 0;
		for (Effect effect : EFFECTS){
			if (effect.entity != entityId || effect.shatter) continue;
			if (effect.faint == faint && effect.x * x + effect.y * y + effect.z * z > 0.87D){
				effect.born = Math.max(effect.born, now - 120L); // past the pop-in, so it does not blink
				return;
			}
			count++;
			if (oldest == null || effect.born < oldest.born) oldest = effect;
		}
		if (count >= MAX_PER_ENTITY) EFFECTS.remove(oldest);
		Effect effect = new Effect();
		effect.entity = entityId;
		effect.x = x;
		effect.y = y;
		effect.z = z;
		effect.faint = faint;
		effect.born = now;
		EFFECTS.add(effect);
	}

	/**
	 * The client sets its own entities alight in lava and fire. Putting them out at the end of the tick, before
	 * anything is drawn, keeps flames off a shielded body and off the first person view.
	 */
	@SubscribeEvent
	public void onClientTick(TickEvent.ClientTickEvent event){
		if (event.phase != TickEvent.Phase.END || SHELLS.isEmpty()) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.theWorld == null){
			SHELLS.clear();
			return;
		}
		long now = Minecraft.getSystemTime();
		for (Map.Entry<Integer, Shell> entry : SHELLS.entrySet()){
			Entity entity = mc.theWorld.getEntityByID(entry.getKey());
			if (entity == null || entry.getValue().until < now) SHELLS.remove(entry.getKey());
			else entity.extinguish();
		}
	}

	@SubscribeEvent
	public void onRenderWorld(RenderWorldLastEvent event){
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.theWorld == null || EFFECTS.isEmpty() && SHELLS.isEmpty()) return;
		long now = Minecraft.getSystemTime();
		float pt = event.partialTicks;
		for (Iterator<Effect> it = EFFECTS.iterator(); it.hasNext(); ){
			Effect effect = it.next();
			double age = (now - effect.born) / 1000.0D;
			Entity entity = mc.theWorld.getEntityByID(effect.entity);
			if (entity == null || age > (effect.shatter ? ShieldHexagons.SHATTER_LIFE : ShieldHexagons.PANEL_LIFE)){
				EFFECTS.remove(effect);
				continue;
			}
			// in first person the panels stand farther out and much clearer, to keep the view free
			boolean first = entity == mc.thePlayer && mc.gameSettings.thirdPersonView == 0;
			double radius = first ? 1.7D : Math.max(1.1D, entity.width * 0.5D + 0.8D);
			float alpha = (first ? 0.35F : 1F) * (effect.faint ? 0.35F : 1F);
			GL11.glPushMatrix();
			toCentre(entity, pt);
			if (effect.shatter) ShieldHexagons.shatter(radius, age, alpha);
			else ShieldHexagons.panel(effect.x, effect.y, effect.z, radius, age, alpha);
			GL11.glPopMatrix();
		}
		for (Map.Entry<Integer, Shell> entry : SHELLS.entrySet()){
			Entity entity = mc.theWorld.getEntityByID(entry.getKey());
			Shell shell = entry.getValue();
			if (entity == null || shell.until <= now) continue;
			boolean first = entity == mc.thePlayer && mc.gameSettings.thirdPersonView == 0;
			float alpha = (first ? 0.2F : 0.6F) * Math.min(1F, (shell.until - now) / (float)FULL_FADE);
			GL11.glPushMatrix();
			toCentre(entity, pt);
			ShieldHexagons.shell(Math.max(0.85D, entity.width * 0.5D + 0.6D), Math.max(1.2D, entity.height * 0.5D + 0.35D),
					(now - shell.born) / 1000.0D, alpha);
			GL11.glPopMatrix();
		}
	}

	private static void toCentre(Entity entity, float pt){
		GL11.glTranslated(entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * pt - RenderManager.renderPosX,
				entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * pt - entity.yOffset + entity.height / 2
						- RenderManager.renderPosY,
				entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * pt - RenderManager.renderPosZ);
	}

	@SubscribeEvent
	public void onOverlay(RenderGameOverlayEvent.Post event){
		if (event.type != RenderGameOverlayEvent.ElementType.ALL || notice == null) return;
		long left = noticeUntil - Minecraft.getSystemTime();
		Minecraft mc = Minecraft.getMinecraft();
		if (left <= 0 || mc.thePlayer == null || mc.gameSettings.hideGUI) return;
		int alpha = (int)Math.min(255, left * 255 / 500);
		if (alpha < 8) return;
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		// a line above the Flight notice
		mc.fontRenderer.drawStringWithShadow(notice,
				(event.resolution.getScaledWidth() - mc.fontRenderer.getStringWidth(notice)) / 2,
				event.resolution.getScaledHeight() - 84, (alpha << 24) | 0xBFE4FF);
		GL11.glDisable(GL11.GL_BLEND);
	}
}

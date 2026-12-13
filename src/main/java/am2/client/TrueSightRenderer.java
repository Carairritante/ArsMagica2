package am2.client;

import java.util.ArrayList;
import java.util.List;

import am2.buffs.BuffList;
import am2.items.ItemsCommonProxy;
import am2.utility.EntityUtilities;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.IIcon;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.opengl.GL11;

/**
 * What True Sight shows: invisible creatures and players, and the runes over every player, one's own in third
 * person.
 * <p>
 * The invisible ones are made visible only while the frame is drawn. Asking the renderers is not enough:
 * EntityPlayer answers for itself and model mods such as Futura3D only look at isInvisible().
 */
public class TrueSightRenderer {
	private static final double RANGE = 48.0D, SIZE = 0.25D, ABOVE_HEAD = 0.75D;
	private static final float FADE_MILLIS = 500F;

	private final List<EntityLivingBase> revealed = new ArrayList<EntityLivingBase>();
	private float alpha;
	private long lastFrame;

	private static boolean seeing(){
		EntityPlayer viewer = Minecraft.getMinecraft().thePlayer;
		return viewer != null && viewer.isPotionActive(BuffList.trueSight.id);
	}

	@SubscribeEvent
	public void onRenderTick(TickEvent.RenderTickEvent event){
		// whatever happened last frame is undone before anything else is decided
		for (EntityLivingBase entity : revealed) entity.setInvisible(true);
		revealed.clear();

		Minecraft mc = Minecraft.getMinecraft();
		if (event.phase != TickEvent.Phase.START || mc.theWorld == null || !seeing()) return;
		for (Object raw : mc.theWorld.loadedEntityList){
			// one's own body stays hidden, so one still knows one is invisible
			if (!(raw instanceof EntityLivingBase) || raw == mc.thePlayer) continue;
			EntityLivingBase entity = (EntityLivingBase)raw;
			if (!entity.isInvisible()) continue;
			entity.setInvisible(false);
			revealed.add(entity);
		}
	}

	@SubscribeEvent
	public void onRenderWorld(RenderWorldLastEvent event){
		Minecraft mc = Minecraft.getMinecraft();
		long now = Minecraft.getSystemTime();
		float step = Math.min(1F, (now - lastFrame) / FADE_MILLIS);
		lastFrame = now;
		alpha = seeing() ? Math.min(1F, alpha + step) : Math.max(0F, alpha - step);
		if (alpha <= 0F || mc.theWorld == null || mc.thePlayer == null) return;

		float pt = event.partialTicks;
		// what True Sight reveals glows white, so it is told apart from what simply is visible
		double seconds = now / 1000.0D;
		for (EntityLivingBase entity : revealed){
			if (entity.isDead || entity.getDistanceSqToEntity(mc.thePlayer) > RANGE * RANGE) continue;
			try {
				am2.client.telekinesis.HandAura.halo(entity, pt, alpha, seconds);
			} catch (Throwable t){
				if (t instanceof ThreadDeath || t instanceof OutOfMemoryError) throw (Error)t;
				am2.LogHelper.warn("True Sight: no aura for %s: %s", entity.getClass().getName(), t.toString());
			}
		}
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_CURRENT_BIT);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		// the rune icons live in the item atlas; without this they sample whatever was drawn last
		mc.getTextureManager().bindTexture(TextureMap.locationItemsTexture);
		for (Object raw : mc.theWorld.playerEntities){
			EntityPlayer player = (EntityPlayer)raw;
			if (player.isDead || player == mc.thePlayer && mc.gameSettings.thirdPersonView == 0
					|| player.getDistanceSqToEntity(mc.thePlayer) > RANGE * RANGE) continue;
			GL11.glPushMatrix();
			GL11.glTranslated(player.lastTickPosX + (player.posX - player.lastTickPosX) * pt - RenderManager.renderPosX,
					player.lastTickPosY + (player.posY - player.lastTickPosY) * pt - player.yOffset + player.height
							+ ABOVE_HEAD - RenderManager.renderPosY,
					player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * pt - RenderManager.renderPosZ);
			GL11.glRotatef(180F - RenderManager.instance.playerViewY, 0F, 1F, 0F);
			GL11.glRotatef(mc.gameSettings.thirdPersonView < 2 ? -RenderManager.instance.playerViewX
					: RenderManager.instance.playerViewX, 1F, 0F, 0F);
			drawRunes(EntityUtilities.getRuneCombo(player));
			GL11.glPopMatrix();
		}
		GL11.glPopAttrib();
	}

	/** A centred row, one rune for every bit of the player's combination. */
	private void drawRunes(int combo){
		double x = -Integer.bitCount(combo) * SIZE / 2;
		Tessellator tessellator = Tessellator.instance;
		for (int i = 0; i < 16; i++){
			if ((combo & 1 << i) == 0) continue;
			IIcon icon = ItemsCommonProxy.rune.getIconFromDamage(i);
			tessellator.startDrawingQuads();
			tessellator.setColorRGBA_F(1F, 1F, 1F, alpha);
			tessellator.addVertexWithUV(x, 0, 0, icon.getMinU(), icon.getMaxV());
			tessellator.addVertexWithUV(x + SIZE, 0, 0, icon.getMaxU(), icon.getMaxV());
			tessellator.addVertexWithUV(x + SIZE, SIZE, 0, icon.getMaxU(), icon.getMinV());
			tessellator.addVertexWithUV(x, SIZE, 0, icon.getMinU(), icon.getMinV());
			tessellator.draw();
			x += SIZE;
		}
	}
}

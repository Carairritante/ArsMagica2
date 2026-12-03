package am2.client.portal;

import am2.AMCore;
import am2.network.AMDataReader;
import am2.spell.flight.FlightClient;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;

/**
 * What the traveller sees and feels on arriving through the Recall portal: the picture of the destination
 * (or a veil of the portal's colour without one) covers the screen while the other side loads and fades
 * away, in place of the loading screen, and the speed they entered with carries on.
 */
@SideOnly(Side.CLIENT)
public final class PortalTransition {
	private static final long APPEAR_MS = 120L, HOLD_MS = 250L, FADE_MS = 900L;
	/** Ticks after which a trip that never arrived is forgotten, and after which a refused one is. */
	private static final int GIVE_UP = 300, REFUSED = 40;

	private static boolean active, pushing;
	private static int ticks, settled, dimension, color;
	private static long started, arrived;
	private static double speedX, speedY, speedZ;
	private static boolean flying;
	private static PortalPhoto.Picture picture;

	/** PORTAL_ARRIVAL packet, sent to the traveller just before (or as) they are moved. */
	public static void onArrival(AMDataReader data){
		dimension = data.getInt();
		double x = data.getDouble(), y = data.getDouble(), z = data.getDouble();
		color = data.getInt();
		speedX = data.getDouble();
		speedY = data.getDouble();
		speedZ = data.getDouble();
		flying = data.getBoolean();
		picture = PortalPhoto.forPlace(dimension, x, y, z);
		ticks = settled = 0;
		started = Minecraft.getSystemTime();
		arrived = 0;
		pushing = true;
		active = true;
	}

	private static boolean loaded(Minecraft mc){
		return mc.thePlayer != null && mc.theWorld != null && mc.thePlayer.dimension == dimension
				&& !(mc.currentScreen instanceof GuiDownloadTerrain);
	}

	@SubscribeEvent
	public void tick(TickEvent.ClientTickEvent event){
		if (event.phase != TickEvent.Phase.END || !active && !pushing) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.theWorld == null){
			active = pushing = false;
			return;
		}
		ticks++;
		boolean there = loaded(mc);
		if (there && arrived == 0) arrived = Minecraft.getSystemTime();
		if (pushing && there && ++settled >= 2){
			push(mc.thePlayer);
			pushing = false;
		}
		// the server refused the trip: the other side never starts to load
		boolean refused = ticks > REFUSED && mc.thePlayer != null && mc.thePlayer.dimension != dimension
				&& !(mc.currentScreen instanceof GuiDownloadTerrain);
		if (ticks > GIVE_UP || refused) active = pushing = false;
	}

	/** The speed the traveller went in with, turned to face the destination. */
	private static void push(EntityClientPlayerMP player){
		if (flying && player.capabilities.allowFlying && !player.capabilities.isFlying){
			player.capabilities.isFlying = true;
			player.sendPlayerAbilities();
		}
		if (speedX * speedX + speedY * speedY + speedZ * speedZ < 0.01D) return;
		player.motionX = speedX;
		player.motionY = speedY;
		player.motionZ = speedZ;
		FlightClient.resume(speedX, speedY, speedZ);
	}

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void draw(TickEvent.RenderTickEvent event){
		if (event.phase != TickEvent.Phase.END || !active) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.theWorld == null || AMCore.config.NoGFX()) return;
		long now = Minecraft.getSystemTime();
		float alpha = Math.min(1.0F, (now - started) / (float)APPEAR_MS);
		if (arrived != 0){
			long since = now - arrived;
			if (since > HOLD_MS) alpha = Math.min(alpha, 1.0F - (since - HOLD_MS) / (float)FADE_MS);
			if (since > HOLD_MS + FADE_MS){
				active = false;
				return;
			}
		}
		if (alpha <= 0) return;
		cover(mc, alpha);
	}

	private static void cover(Minecraft mc, float alpha){
		ScaledResolution screen = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
		double width = screen.getScaledWidth_double(), height = screen.getScaledHeight_double();
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
		try {
			mc.entityRenderer.setupOverlayRendering();
			GL11.glDisable(GL11.GL_DEPTH_TEST);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glDepthMask(false);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
			Tessellator tess = Tessellator.instance;
			if (picture == null){
				GL11.glDisable(GL11.GL_TEXTURE_2D);
				tess.startDrawingQuads();
				tess.setColorRGBA(color >> 16 & 255, color >> 8 & 255, color & 255, (int)(255 * alpha));
				// darker towards the bottom, like looking into the portal
				tess.addVertex(0, 0, 0);
				tess.setColorRGBA((color >> 16 & 255) / 6, (color >> 8 & 255) / 6, (color & 255) / 6, (int)(255 * alpha));
				tess.addVertex(0, height, 0);
				tess.addVertex(width, height, 0);
				tess.setColorRGBA(color >> 16 & 255, color >> 8 & 255, color & 255, (int)(255 * alpha));
				tess.addVertex(width, 0, 0);
				tess.draw();
			}else{
				// fill the screen with the picture, cutting what does not fit
				double shape = picture.tanX / picture.tanY, own = width / height;
				double u = Math.min(1.0D, own / shape) / 2.0D, v = Math.min(1.0D, shape / own) / 2.0D;
				GL11.glEnable(GL11.GL_TEXTURE_2D);
				picture.bind();
				tess.startDrawingQuads();
				tess.setColorRGBA(255, 255, 255, (int)(255 * alpha));
				tess.addVertexWithUV(0, height, 0, 0.5D - u, 0.5D + v);
				tess.addVertexWithUV(width, height, 0, 0.5D + u, 0.5D + v);
				tess.addVertexWithUV(width, 0, 0, 0.5D + u, 0.5D - v);
				tess.addVertexWithUV(0, 0, 0, 0.5D - u, 0.5D - v);
				tess.draw();
			}
		} finally {
			GL11.glDepthMask(true);
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
			GL11.glPopAttrib();
		}
	}
}

package am2.client.guardian;

import am2.armor.water.TideOrbs;
import am2.armor.water.TideRules;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderBlockOverlayEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import org.lwjgl.opengl.GL11;

/** What the Water Orbs do on the screen of who wears them: they carry over water, clear the sight in it, and show the drops left. */
public final class TideClient {
	private int sprinted = -100;

	@SubscribeEvent
	public void tick(LivingUpdateEvent event){
		if (!event.entityLiving.worldObj.isRemote || TideOrbs.worn(event.entityLiving) == null) return;
		EntityPlayer p = (EntityPlayer)event.entityLiving;
		Double surface = TideOrbs.standsOver(p);
		if (surface != null && p.ticksExisted % 4 == 0 && Math.abs(p.boundingBox.minY - surface) < 0.05D && Math.hypot(p.posX - p.prevPosX, p.posZ - p.prevPosZ) > 0.06D) EarthEffects.add(new TideScenes.Ripple(p.posX, surface, p.posZ));
		if (p != Minecraft.getMinecraft().thePlayer) return;
		if (p.isSprinting() || p.ticksExisted < sprinted) sprinted = p.ticksExisted;
		// one who sneaks sinks, but not in the middle of a Tide Step
		if (p.isSneaking() && p.ticksExisted - sprinted > TideRules.SURF + 4) return;
		if (surface != null){
			double feet = p.boundingBox.minY, speed = TideRules.fall(feet, p.motionY, surface);
			if (speed == p.motionY && feet != surface || p.motionY > 0) return;
			p.motionY = speed;
			p.fallDistance = 0;
			p.onGround = true;
		}else if (p.isInWater() && !p.isInsideOfMaterial(Material.water) && p.motionY > 0 && ((EntityPlayerSP)p).movementInput.jump) p.motionY = Math.max(p.motionY, 0.36D);
	}

	private static boolean sees(net.minecraft.entity.Entity who){
		return who instanceof EntityPlayer && TideOrbs.worn((EntityPlayer)who) != null;
	}

	@SubscribeEvent
	public void fog(EntityViewRenderEvent.FogDensity event){
		if (event.block.getMaterial() != Material.water || !sees(event.entity)) return;
		GL11.glFogi(GL11.GL_FOG_MODE, GL11.GL_EXP);
		event.density = 0.012F;
		event.setCanceled(true);
	}

	@SubscribeEvent
	public void overlay(RenderBlockOverlayEvent event){
		if (event.overlayType == RenderBlockOverlayEvent.OverlayType.WATER && sees(event.player)) event.setCanceled(true);
	}

	@SubscribeEvent
	public void hud(RenderGameOverlayEvent.Post event){
		if (event.type != RenderGameOverlayEvent.ElementType.HOTBAR) return;
		EntityPlayer p = Minecraft.getMinecraft().thePlayer;
		ItemStack legs = TideOrbs.worn(p);
		if (legs == null) return;
		int orbs = TideOrbs.orbs(legs);
		boolean ready = TideOrbs.ready(legs, p.worldObj);
		double x = event.resolution.getScaledWidth() / 2.0D - 100, y = event.resolution.getScaledHeight() - 9;
		Tessellator t = Tessellator.instance;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glEnable(GL11.GL_BLEND);
		GuardianDraw.normal();
		for (int i = 0; i < TideRules.ORBS; i++){
			double cx = x - i * 8;
			drop(t, cx, y, 4.0D, WaterMesh.SEA[4], 0.9D);
			drop(t, cx, y, 3.0D, i < orbs ? WaterMesh.SEA[1] : NONE, i < orbs ? 1 : 0.6D);
			if (i < orbs) drop(t, cx + 0.5D, y + 0.5D, 1.7D, WaterMesh.SEA[2], 1);
			if (i < orbs && ready) drop(t, cx - 0.9D, y, 0.75D, WaterMesh.SEA[3], 1);
		}
		GL11.glPopAttrib();
		GL11.glColor4f(1, 1, 1, 1);
	}

	private static final float[] NONE = {0.25F, 0.30F, 0.36F};

	private static void drop(Tessellator t, double x, double y, double r, float[] tint, double alpha){
		t.startDrawing(GL11.GL_TRIANGLE_FAN);
		t.setColorRGBA_F(tint[0], tint[1], tint[2], (float)alpha);
		t.addVertex(x, y, 0);
		for (int i = 0; i <= 20; i++){
			double a = Math.PI * 2 * i / 20, up = Math.max(0, -Math.cos(a - Math.PI));
			t.addVertex(x + Math.sin(a) * r * (1 - 0.35D * up * up), y - Math.cos(a) * r * (1 + 0.65D * Math.pow(up, 6)), 0);
		}
		t.draw();
	}
}

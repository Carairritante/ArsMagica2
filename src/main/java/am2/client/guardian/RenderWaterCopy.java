package am2.client.guardian;

import am2.armor.water.EntityWaterCopy;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderBiped;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** A copy: its owner's skin seen through water, with the same coat of streams. */
public final class RenderWaterCopy extends RenderBiped{
	public RenderWaterCopy(){
		super(new ModelBiped(0), 0.4F);
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity e){
		EntityPlayer owner = ((EntityWaterCopy)e).owner();
		return owner instanceof AbstractClientPlayer ? ((AbstractClientPlayer)owner).getLocationSkin() : AbstractClientPlayer.locationStevePng;
	}

	@Override
	protected ResourceLocation getEntityTexture(EntityLiving e){
		return getEntityTexture((Entity)e);
	}

	@Override
	protected void renderModel(EntityLivingBase e, float swing, float amount, float age, float yaw, float pitch, float scale){
		float bx = OpenGlHelper.lastBrightnessX, by = OpenGlHelper.lastBrightnessY;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT);
		try {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glEnable(GL11.GL_BLEND);
			GuardianDraw.normal();
			// it ripples between two blues
			float k = 0.5F + 0.5F * (float)Math.sin(age * 0.45F);
			GL11.glColor4f(0.30F + 0.15F * k, 0.68F + 0.14F * k, 1.0F, 0.80F);
			super.renderModel(e, swing, amount, age, yaw, pitch, scale);
		} finally {
			GL11.glPopAttrib();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
		}
		ModelTideOrbs.INSTANCE.onGround = 0;
		ModelTideOrbs.INSTANCE.isRiding = false;
		ModelTideOrbs.INSTANCE.render(e, swing, amount, age, yaw, pitch, scale);
	}
}

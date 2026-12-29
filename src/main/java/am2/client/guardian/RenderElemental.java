package am2.client.guardian;

import am2.entities.elemental.ElementalRules;
import am2.entities.elemental.EntityElemental;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Any of the four elementals: its body, what shines of it, and then the pictures of what it does. */
public final class RenderElemental extends RenderLiving{

	private final ResourceLocation skin, light;
	private final ElementalModel body;

	public RenderElemental(ElementalRules kind){
		super(new ElementalModel(kind), kind.width * 0.7F);
		body = (ElementalModel)mainModel;
		String name = "textures/mobs/elemental_" + kind.name().toLowerCase(java.util.Locale.ENGLISH);
		skin = new ResourceLocation("arsmagica2", name + ".png");
		light = new ResourceLocation("arsmagica2", name + "_light.png");
		EntityElemental.pictures = ElementalScenes.INSTANCE;
	}

	/** One that is lesser is as tall as a man. */
	static float size(EntityElemental e){
		return e.isLesser() ? 2.0F / e.rules.height : 1;
	}

	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partial){
		EntityElemental e = (EntityElemental)entity;
		shadowSize = e.rules.width * 0.7F * size(e);
		super.doRender(entity, x, y, z, yaw, partial);
		// a page of the book shows only the body
		if (e.addedToChunk && !e.isInvisible()) ElementalScenes.draw(e, body, x, y, z, partial);
	}

	@Override
	protected void preRenderCallback(EntityLivingBase e, float partial){
		float s = size((EntityElemental)e);
		GL11.glScalef(s, s, s);
	}

	/** It falls apart instead of falling over. */
	@Override
	protected float getDeathMaxRotation(EntityLivingBase e){
		return 0;
	}

	@Override
	protected void renderEquippedItems(EntityLivingBase e, float partial){
		if (e.isInvisible()) return;
		float bx = OpenGlHelper.lastBrightnessX, by = OpenGlHelper.lastBrightnessY;
		bindTexture(light);
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glEnable(GL11.GL_ALPHA_TEST);
		OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
		GL11.glColor4f(1, 1, 1, 1);
		body.again(0.0625F);
		GL11.glPopAttrib();
		OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
		bindTexture(skin);
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity){
		return skin;
	}
}

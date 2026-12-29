package am2.entities.renderers;

import am2.client.guardian.DryadModel;
import am2.texture.ResourceManager;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

public class RenderDryad extends RenderLiving{

	private static final ResourceLocation rLoc = new ResourceLocation("arsmagica2", ResourceManager.getMobTexturePath("dryad.png"));

	public RenderDryad(){
		super(new DryadModel(), 0.4f);
	}

	@Override
	protected void renderEquippedItems(EntityLivingBase dryad, float partial){
		super.renderEquippedItems(dryad, partial);
		if (!dryad.isInvisible()) ((DryadModel)mainModel).renderLight(0.0625f, rLoc);
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity par1Entity){
		return rLoc;
	}

}

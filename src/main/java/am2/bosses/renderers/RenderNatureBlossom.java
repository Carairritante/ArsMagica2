package am2.bosses.renderers;

import am2.bosses.nature.EntityNatureBlossom;
import am2.client.guardian.NatureBody;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

/** The flower is all drawn by code: it has no texture. */
public class RenderNatureBlossom extends Render{
	public RenderNatureBlossom(){
		this.shadowSize = 0.8F;
	}

	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partial){
		NatureBody.blossom((EntityNatureBlossom)entity, x, y, z, partial);
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity){
		return null;
	}
}

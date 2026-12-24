package am2.bosses.renderers;

import am2.bosses.EntityEarthGuardian;
import am2.bosses.models.ModelEarthGuardian;
import am2.client.guardian.EarthBody;
import am2.texture.ResourceManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.BossStatus;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.common.MinecraftForge;

public class RenderEarthGuardian extends RenderBoss{

	private static final ResourceLocation rLoc = new ResourceLocation("arsmagica2", ResourceManager.getMobTexturePath("bosses/earth_guardian.png"));

	public RenderEarthGuardian(){
		super(new ModelEarthGuardian());
		this.shadowSize = 1.6F;
	}

	/** The body is drawn by EarthBody; the old boxes stay as the model for whatever asks this renderer for one. */
	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partial){
		EntityEarthGuardian boss = (EntityEarthGuardian)entity;
		if (boss.playerCanSee && boss.addedToChunk) BossStatus.setBossStatus(boss, true);
		if (MinecraftForge.EVENT_BUS.post(new RenderLivingEvent.Pre((EntityLivingBase)entity, this, x, y, z))) return;
		EarthBody.render(boss, x, y, z, yaw, partial);
		MinecraftForge.EVENT_BUS.post(new RenderLivingEvent.Post((EntityLivingBase)entity, this, x, y, z));
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity){
		return rLoc;
	}
}

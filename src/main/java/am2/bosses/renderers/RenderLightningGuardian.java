package am2.bosses.renderers;

import am2.bosses.EntityLightningGuardian;
import am2.client.guardian.LightningBody;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.BossStatus;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.opengl.GL11;

public class RenderLightningGuardian extends RenderBoss{

	private static final ResourceLocation BODY = new ResourceLocation("arsmagica2", "textures/guardian/lightning_body.png");
	private static final double PAGE = 0.40D;

	/** The model is only what RenderLiving asks for: the body is drawn by LightningBody. */
	public RenderLightningGuardian(){
		super(new ModelBiped());
		this.shadowSize = 0.9F;
	}

	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partial){
		EntityLightningGuardian boss = (EntityLightningGuardian)entity;
		if (boss.playerCanSee && boss.addedToChunk) BossStatus.setBossStatus(boss, true);
		if (MinecraftForge.EVENT_BUS.post(new RenderLivingEvent.Pre((EntityLivingBase)entity, this, x, y, z))) return;
		if (boss.addedToChunk) LightningBody.render(boss, x, y, z, yaw, partial);
		else {
			// the book stretches it to the size of a door, as every boss: undo that, and make it fit the page
			GL11.glPushMatrix();
			GL11.glScaled(boss.width * PAGE, boss.height / 2.0D * PAGE, boss.width * PAGE);
			LightningBody.render(boss, x, y, z, yaw, partial);
			GL11.glPopMatrix();
		}
		MinecraftForge.EVENT_BUS.post(new RenderLivingEvent.Post((EntityLivingBase)entity, this, x, y, z));
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity){
		return BODY;
	}
}

package am2.bosses.renderers;

import am2.bosses.EntityFireGuardian;
import am2.bosses.fire.FireRules;
import am2.bosses.models.ModelFireGuardian;
import am2.client.guardian.FireBody;
import am2.texture.ResourceManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.BossStatus;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.opengl.GL11;

public class RenderFireGuardian extends RenderBoss{
	private static final ResourceLocation rLoc = new ResourceLocation("arsmagica2", ResourceManager.getMobTexturePath("bosses/fire_guardian.png"));

	private static final double PAGE = 0.44D / FireRules.GIANT;

	public RenderFireGuardian(){
		super(new ModelFireGuardian());
		this.shadowSize = 1.4F;
	}

	/** The body is drawn by FireBody; the old boxes stay as the model for whoever calls the other doRender. */
	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partial){
		EntityFireGuardian boss = (EntityFireGuardian)entity;
		if (boss.playerCanSee && boss.addedToChunk) BossStatus.setBossStatus(boss, true);
		if (MinecraftForge.EVENT_BUS.post(new RenderLivingEvent.Pre((EntityLivingBase)entity, this, x, y, z))) return;
		if (boss.addedToChunk) FireBody.render(boss, x, y, z, yaw, partial);
		else {
			// the book stretches it to the size of a door, as every boss: undo that, and make it fit the page
			GL11.glPushMatrix();
			GL11.glScaled(boss.width * PAGE, boss.height / 2.0D * PAGE, boss.width * PAGE);
			FireBody.render(boss, x, y, z, yaw, partial);
			GL11.glPopMatrix();
		}
		MinecraftForge.EVENT_BUS.post(new RenderLivingEvent.Post((EntityLivingBase)entity, this, x, y, z));
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity){
		return rLoc;
	}
}

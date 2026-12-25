package am2.bosses.renderers;

import am2.bosses.EntityWaterGuardian;
import am2.bosses.models.ModelWaterGuardian;
import am2.buffs.BuffList;
import am2.client.guardian.WaterBody;
import am2.texture.ResourceManager;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.BossStatus;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.opengl.GL11;

public class RenderWaterGuardian extends RenderBoss{

	private static final ResourceLocation rLoc = new ResourceLocation("arsmagica2", ResourceManager.getMobTexturePath("bosses/water_guardian.png"));

	private static final double PAGE = 0.46D;

	public RenderWaterGuardian(){
		super(new ModelWaterGuardian());
		this.shadowSize = 0.8F;
	}

	/** The body is drawn by WaterBody; the old boxes stay for whoever draws it through the other doRender. */
	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partial){
		EntityWaterGuardian boss = (EntityWaterGuardian)entity;
		if (boss.playerCanSee && boss.addedToChunk && !boss.isClone()) BossStatus.setBossStatus(boss, true);
		// True Sight sees no copies, only the one that is there
		if (boss.isClone() && Minecraft.getMinecraft().thePlayer.isPotionActive(BuffList.trueSight.id)) return;
		if (MinecraftForge.EVENT_BUS.post(new RenderLivingEvent.Pre((EntityLivingBase)entity, this, x, y, z))) return;
		if (boss.addedToChunk) WaterBody.render(boss, x, y, z, yaw, partial);
		else {
			// the book stretches it to the size of a door, as every boss: undo that, and make it fit the page
			GL11.glPushMatrix();
			GL11.glScaled(boss.width * PAGE, boss.height / 2.0D * PAGE, boss.width * PAGE);
			WaterBody.render(boss, x, y, z, yaw, partial);
			GL11.glPopMatrix();
		}
		MinecraftForge.EVENT_BUS.post(new RenderLivingEvent.Post((EntityLivingBase)entity, this, x, y, z));
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity){
		return rLoc;
	}
}

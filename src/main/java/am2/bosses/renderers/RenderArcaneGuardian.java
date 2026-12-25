package am2.bosses.renderers;

import am2.buffs.BuffList;
import net.minecraft.client.Minecraft;
import am2.bosses.EntityArcaneGuardian;
import am2.bosses.models.ModelArcaneGuardian;
import am2.client.guardian.ArcaneBody;
import am2.texture.ResourceManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.BossStatus;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.opengl.GL11;

public class RenderArcaneGuardian extends RenderBoss{

	private static final ResourceLocation rLoc = new ResourceLocation("arsmagica2", ResourceManager.getMobTexturePath("bosses/arcane_guardian.png"));

	private static final double PAGE = 0.46D;

	public RenderArcaneGuardian(){
		super(new ModelArcaneGuardian());
		this.shadowSize = 0.9F;
	}

	/** The body is drawn by ArcaneBody; the old boxes stay as the model of the Box of Illusions, which calls the other doRender. */
	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partial){
		EntityArcaneGuardian boss = (EntityArcaneGuardian)entity;
		if (boss.playerCanSee && boss.addedToChunk && !boss.isIllusion()) BossStatus.setBossStatus(boss, true);
		// True Sight sees no reflections, only him
		if (boss.isIllusion() && Minecraft.getMinecraft().thePlayer.isPotionActive(BuffList.trueSight.id)) return;
		if (MinecraftForge.EVENT_BUS.post(new RenderLivingEvent.Pre((EntityLivingBase)entity, this, x, y, z))) return;
		if (boss.addedToChunk) ArcaneBody.render(boss, x, y, z, yaw, partial);
		else {
			// the book stretches it to the size of a door, as every boss: undo that, and make it fit the page
			GL11.glPushMatrix();
			GL11.glScaled(boss.width * PAGE, boss.height / 2.0D * PAGE, boss.width * PAGE);
			ArcaneBody.render(boss, x, y, z, yaw, partial);
			GL11.glPopMatrix();
		}
		MinecraftForge.EVENT_BUS.post(new RenderLivingEvent.Post((EntityLivingBase)entity, this, x, y, z));
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity){
		return rLoc;
	}
}

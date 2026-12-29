package am2.bosses.orathion.client;

import org.lwjgl.opengl.GL11;

import am2.bosses.orathion.EntityOrathion;
import am2.bosses.orathion.OrathionFrame;
import am2.worldgen.orathion.OrathionRealm;
import am2.worldgen.orathion.OrathionSky;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

@SideOnly(Side.CLIENT)
public class RenderOrathion extends Render {
	public RenderOrathion() {
		shadowSize = 0F;
	}

	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partial) {
		GL11.glPushMatrix();
		GL11.glTranslated(x, y, z);
		GL11.glRotatef(-entity.rotationYaw, 0F, 1F, 0F);
		OrathionFrame frame = ((EntityOrathion)entity).frame(partial);
		if (OrathionRealm.isRealm(entity.worldObj)) frame.orbit = OrathionSky.orbit();
		OrathionBody.draw(frame);
		GL11.glPopMatrix();
	}

	@Override
	public void doRenderShadowAndFire(Entity entity, double x, double y, double z, float yaw, float partial) {}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		return null;
	}
}

package am2.bosses.orathion.client;

import am2.bosses.orathion.fight.EntityOrathionLimb;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** His hand where the fight brings it to the disc, as large as the ones he has. The other limbs are only places to hit. */
@SideOnly(Side.CLIENT)
public class RenderOrathionLimb extends Render {
	public RenderOrathionLimb() {
		shadowSize = 0F;
	}

	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partial) {
		EntityOrathionLimb limb = (EntityOrathionLimb)entity;
		if (!limb.getKind().hand()) return;
		double[] h = limb.hand(partial);
		if (h[1] > 88D) return;
		if (inside(x + h[0], y + h[1], z + h[2], Math.toRadians(h[3]), Math.toRadians(h[4]))) return;
		GL11.glPushMatrix();
		GL11.glTranslated(x + h[0], y + h[1], z + h[2]);
		GL11.glRotated(h[4], 0D, 0D, 1D);
		GL11.glRotated(h[3], 1D, 0D, 0D);
		OrathionBody.drawHand(entity.worldObj.getTotalWorldTime() + partial, (float)h[5]);
		GL11.glPopMatrix();
	}

	/** Whether the camera is within the hand or its sleeve: whoever it fell on has to see where to run. */
	private static boolean inside(double x, double y, double z, double lift, double roll) {
		double fx = -Math.sin(roll) * Math.cos(lift), fy = Math.cos(roll) * Math.cos(lift), fz = Math.sin(lift);
		double along = -(x * fx + y * fy + z * fz), aside = x * x + y * y + z * z - along * along;
		double wide = along < -8D ? 13D : 8D;
		return along > -46D && along < 19D && aside < wide * wide;
	}

	@Override
	public void doRenderShadowAndFire(Entity entity, double x, double y, double z, float yaw, float partial) {}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity) {
		return null;
	}
}

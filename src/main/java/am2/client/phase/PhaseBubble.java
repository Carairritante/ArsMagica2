package am2.client.phase;

import am2.spell.flight.FlightPhysics;
import am2.spell.flight.WingClient;
import am2.spell.flight.WingKind;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import org.lwjgl.opengl.GL11;

/**
 * The visible circle of the flight passage, in the colour of the wing: a soft bubble that always faces the camera,
 * so it reads as a circle around the flyer from any angle, and a turning ring around the line of flight.
 */
final class PhaseBubble {
	private static final double BUBBLE = 2.3D, RING = 1.95D;
	private static final int SEGMENTS = 64, DASHES = 12;

	private PhaseBubble(){
	}

	static void draw(Entity caster, float partialTicks){
		double x = caster.lastTickPosX + (caster.posX - caster.lastTickPosX) * partialTicks - RenderManager.renderPosX;
		double y = caster.lastTickPosY + (caster.posY - caster.lastTickPosY) * partialTicks - caster.yOffset + 0.9D
				- RenderManager.renderPosY;
		double z = caster.lastTickPosZ + (caster.posZ - caster.lastTickPosZ) * partialTicks - RenderManager.renderPosZ;
		float[] colour = colour(WingClient.kindOf(caster.getEntityId()));
		double time = (caster.ticksExisted + partialTicks) / 20.0D;
		float pulse = 0.85F + 0.15F * (float)Math.sin(time * 4.0D);

		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_LIGHTING_BIT
				| GL11.GL_CURRENT_BIT);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		GL11.glShadeModel(GL11.GL_SMOOTH);
		GL11.glDepthMask(false);
		GL11.glPushMatrix();
		GL11.glTranslated(x, y, z);

		// the bubble, facing the camera: clear in the middle, denser towards a bright rim
		GL11.glPushMatrix();
		GL11.glRotatef(-RenderManager.instance.playerViewY, 0F, 1F, 0F);
		GL11.glRotatef(RenderManager.instance.playerViewX, 1F, 0F, 0F);
		double[] right = {1, 0, 0}, up = {0, 1, 0};
		band(right, up, BUBBLE * 0.65D, 0F, BUBBLE, 0.28F * pulse, 0, Math.PI * 2, colour);
		band(right, up, BUBBLE, 0.85F * pulse, BUBBLE + 0.07D, 0.85F * pulse, 0, Math.PI * 2, colour);
		band(right, up, BUBBLE + 0.07D, 0.35F * pulse, BUBBLE + 0.35D, 0F, 0, Math.PI * 2, colour);
		GL11.glPopMatrix();

		// the ring around the line of flight, in turning dashes
		double[] way = FlightPhysics.look(caster.rotationYaw, caster.rotationPitch);
		double[] side = FlightPhysics.left(caster.rotationYaw);
		double[] over = {way[1] * side[2] - way[2] * side[1], way[2] * side[0] - way[0] * side[2], way[0] * side[1] - way[1] * side[0]};
		double turn = time * 1.6D, step = Math.PI * 2 / DASHES;
		for (int i = 0; i < DASHES; i++){
			double from = turn + i * step;
			band(side, over, RING - 0.09D, 0.9F * pulse, RING + 0.09D, 0.9F * pulse, from, from + step * 0.65D, colour);
		}

		GL11.glPopMatrix();
		GL11.glDepthMask(true);
		GL11.glPopAttrib();
	}

	/** Part of a flat ring in the plane of the two axes, fading from the inner edge to the outer one. */
	private static void band(double[] a, double[] b, double inner, float innerAlpha, double outer, float outerAlpha,
			double from, double to, float[] colour){
		Tessellator tessellator = Tessellator.instance;
		int segments = Math.max(2, (int)Math.ceil(SEGMENTS * (to - from) / (Math.PI * 2)));
		tessellator.startDrawing(GL11.GL_TRIANGLE_STRIP);
		for (int i = 0; i <= segments; i++){
			double angle = from + (to - from) * i / segments, cos = Math.cos(angle), sin = Math.sin(angle);
			double x = a[0] * cos + b[0] * sin, y = a[1] * cos + b[1] * sin, z = a[2] * cos + b[2] * sin;
			tessellator.setColorRGBA_F(colour[0], colour[1], colour[2], innerAlpha);
			tessellator.addVertex(x * inner, y * inner, z * inner);
			tessellator.setColorRGBA_F(colour[0], colour[1], colour[2], outerAlpha);
			tessellator.addVertex(x * outer, y * outer, z * outer);
		}
		tessellator.draw();
	}

	private static float[] colour(WingKind kind){
		switch (kind){
			case FIRE:
				return new float[]{1F, 0.5F, 0.12F};
			case ICE:
				return new float[]{0.7F, 0.92F, 1F};
			case NATURE:
				return new float[]{0.4F, 0.95F, 0.35F};
			case AIR:
				return new float[]{0.92F, 0.97F, 1F};
			case EARTH:
				return new float[]{0.85F, 0.65F, 0.35F};
			default:
				return new float[]{0.3F, 0.85F, 1F};
		}
	}
}

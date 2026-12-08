package am2.client.phase;

import am2.spell.flight.FlightPhysics;
import am2.spell.flight.WingClient;
import am2.spell.flight.WingKind;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import org.lwjgl.opengl.GL11;

/**
 * The visible aura of the flight passage, in the colour of the wing: a clean anime-style bubble
 * facing the camera with a crisp rim and specular arc, plus sweeping flight rings that never
 * obscure the flyer in the middle.
 */
final class PhaseBubble {
	private static final double BUBBLE = 2.3D, RING = 2.02D, ORBIT = 2.16D;
	private static final int SEGMENTS = 64, ARCS = 3;

	private PhaseBubble(){
	}

	static void draw(Entity caster, float partialTicks){
		double x = caster.lastTickPosX + (caster.posX - caster.lastTickPosX) * partialTicks - RenderManager.renderPosX;
		double y = caster.lastTickPosY + (caster.posY - caster.lastTickPosY) * partialTicks - caster.yOffset + 0.9D
				- RenderManager.renderPosY;
		double z = caster.lastTickPosZ + (caster.posZ - caster.lastTickPosZ) * partialTicks - RenderManager.renderPosZ;
		float[] colour = colour(WingClient.kindOf(caster.getEntityId()));
		float[] highlight = {
				colour[0] + (1F - colour[0]) * 0.72F,
				colour[1] + (1F - colour[1]) * 0.72F,
				colour[2] + (1F - colour[2]) * 0.72F
		};
		double time = (caster.ticksExisted + partialTicks) / 20.0D;
		float pulse = 0.88F + 0.12F * (float)Math.sin(time * 3.8D);

		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_LIGHTING_BIT
				| GL11.GL_CURRENT_BIT);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glShadeModel(GL11.GL_SMOOTH);
		GL11.glDepthMask(false);
		GL11.glPushMatrix();
		GL11.glTranslated(x, y, z);

		// camera-facing bubble: clear centre, soft inner glow, crisp contour and outer halo
		GL11.glPushMatrix();
		GL11.glRotatef(-RenderManager.instance.playerViewY, 0F, 1F, 0F);
		GL11.glRotatef(RenderManager.instance.playerViewX, 1F, 0F, 0F);
		double[] right = {1, 0, 0}, up = {0, 1, 0};

		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		band(right, up, BUBBLE * 0.72D, 0F, BUBBLE - 0.03D, 0.22F * pulse, 0, Math.PI * 2, colour);
		band(right, up, BUBBLE - 0.03D, 0.82F * pulse, BUBBLE + 0.03D, 0.82F * pulse, 0, Math.PI * 2, colour);
		band(right, up, BUBBLE + 0.03D, 0.28F * pulse, BUBBLE + 0.28D, 0F, 0, Math.PI * 2, colour);

		// thin additive rim and anime specular arcs so it glows softly without vanishing in bright sky
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		band(right, up, BUBBLE - 0.015D, 0.36F * pulse, BUBBLE + 0.015D, 0.36F * pulse, 0, Math.PI * 2, highlight);
		taperedArc(right, up, BUBBLE - 0.045D, BUBBLE + 0.045D, Math.PI * 0.42D, Math.PI * 1.02D, 0.58F * pulse, highlight);
		taperedArc(right, up, BUBBLE - 0.03D, BUBBLE + 0.03D, Math.PI * 1.52D, Math.PI * 1.82D, 0.35F * pulse, highlight);
		GL11.glPopMatrix();

		// flight-aligned sweeping energy arcs
		double[] way = FlightPhysics.look(caster.rotationYaw, caster.rotationPitch);
		double[] side = FlightPhysics.left(caster.rotationYaw);
		double[] over = {
				way[1] * side[2] - way[2] * side[1],
				way[2] * side[0] - way[0] * side[2],
				way[0] * side[1] - way[1] * side[0]
		};
		double turn = time * 1.9D, step = Math.PI * 2 / ARCS;
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		for (int i = 0; i < ARCS; i++){
			double from = turn + i * step;
			taperedArc(side, over, RING - 0.055D, RING + 0.055D, from, from + step * 0.48D, 0.80F * pulse, colour);
		}
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		for (int i = 0; i < ARCS; i++){
			double from = turn + i * step + step * 0.06D;
			taperedArc(side, over, RING - 0.02D, RING + 0.02D, from, from + step * 0.42D, 0.48F * pulse, highlight);
		}

		// subtle tilted orbital ring for 3D depth
		double tilt = Math.toRadians(28.0D);
		double cosT = Math.cos(tilt), sinT = Math.sin(tilt);
		double precess = time * 0.65D;
		double cosP = Math.cos(precess), sinP = Math.sin(precess);
		double[] tiltA = {
				side[0] * cosP + over[0] * sinP,
				side[1] * cosP + over[1] * sinP,
				side[2] * cosP + over[2] * sinP
		};
		double[] tiltB = {
				(-side[0] * sinP + over[0] * cosP) * cosT + way[0] * sinT,
				(-side[1] * sinP + over[1] * cosP) * cosT + way[1] * sinT,
				(-side[2] * sinP + over[2] * cosP) * cosT + way[2] * sinT
		};
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		band(tiltA, tiltB, ORBIT - 0.018D, 0.45F * pulse, ORBIT + 0.018D, 0.45F * pulse, 0, Math.PI * 2, colour);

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

	/** A clean arc whose thickness and opacity taper smoothly at both ends. */
	private static void taperedArc(double[] a, double[] b, double inner, double outer, double from, double to,
			float peakAlpha, float[] colour){
		Tessellator tessellator = Tessellator.instance;
		int segments = Math.max(4, (int)Math.ceil(SEGMENTS * (to - from) / (Math.PI * 2)));
		double mid = (inner + outer) * 0.5D, half = (outer - inner) * 0.5D;
		tessellator.startDrawing(GL11.GL_TRIANGLE_STRIP);
		for (int i = 0; i <= segments; i++){
			double u = (double)i / segments;
			double taper = Math.sin(u * Math.PI);
			double angle = from + (to - from) * u, cos = Math.cos(angle), sin = Math.sin(angle);
			double x = a[0] * cos + b[0] * sin, y = a[1] * cos + b[1] * sin, z = a[2] * cos + b[2] * sin;
			double rIn = mid - half * taper, rOut = mid + half * taper;
			float alpha = peakAlpha * (float)taper;
			tessellator.setColorRGBA_F(colour[0], colour[1], colour[2], alpha);
			tessellator.addVertex(x * rIn, y * rIn, z * rIn);
			tessellator.setColorRGBA_F(colour[0], colour[1], colour[2], alpha);
			tessellator.addVertex(x * rOut, y * rOut, z * rOut);
		}
		tessellator.draw();
	}

	private static float[] colour(WingKind kind){
		switch (kind){
			case FIRE:
				return new float[]{1F, 0.45F, 0.12F};
			case ICE:
				return new float[]{0.35F, 0.80F, 1F};
			case NATURE:
				return new float[]{0.30F, 0.90F, 0.35F};
			case AIR:
				return new float[]{0.55F, 0.82F, 1F};
			case EARTH:
				return new float[]{0.85F, 0.60F, 0.25F};
			default:
				return new float[]{0.25F, 0.72F, 1F};
		}
	}
}

package am2.client.slash;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import org.lwjgl.opengl.GL11;

/** Ribbons, bolts and stars, drawn relative to the camera with the GL state the caller has set. */
final class SlashDraw {
	/** Where the camera is from the point everything is drawn round: not there in third person. */
	private static double camX, camY, camZ;

	private SlashDraw(){}

	/** Before a frame's first ribbon: finds the camera. */
	static void look(Minecraft mc){
		boolean apart = mc.gameSettings.thirdPersonView != 0;
		camX = apart ? ActiveRenderInfo.objectX : 0;
		camY = apart ? ActiveRenderInfo.objectY : 0;
		camZ = apart ? ActiveRenderInfo.objectZ : 0;
	}

	/** For what is drawn round the camera itself, whatever view the game is in. */
	static void centre(){
		camX = camY = camZ = 0;
	}

	static double renderX(){
		return RenderManager.renderPosX;
	}

	static double renderY(){
		return RenderManager.renderPosY;
	}

	static double renderZ(){
		return RenderManager.renderPosZ;
	}

	/** Across a direction, as seen from the camera, at a place relative to the point everything is drawn round (unit). */
	static double[] sideways(double[] direction, double[] at){
		return SlashShapes.unit(SlashShapes.cross(direction, new double[]{at[0] - camX, at[1] - camY, at[2] - camZ}));
	}

	/** As light: the brighter, the more it adds. */
	static void additive(){
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
	}

	static void normal(){
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
	}

	/** The tint mixed with white: 0 all tint, 1 white. */
	static void colour(Tessellator t, float[] tint, double white, double alpha){
		float w = (float)SlashShapes.clamp(white);
		t.setColorRGBA_F(tint[0] + (1 - tint[0]) * w, tint[1] + (1 - tint[1]) * w, tint[2] + (1 - tint[2]) * w, (float)SlashShapes.clamp(alpha));
	}

	/** Which way is sideways for a ribbon at this point, seen from the camera (unit). */
	static double[] side(double[][] points, int i){
		double[] a = points[Math.max(0, i - 1)], b = points[Math.min(points.length - 1, i + 1)];
		return sideways(new double[]{b[0] - a[0], b[1] - a[1], b[2] - a[2]}, points[i]);
	}

	/**
	 * A ribbon through points relative to the camera, facing it. halves is half its width at each point. The texture
	 * runs along it from u0 to u1; flip turns it over.
	 */
	static void ribbon(Tessellator t, double[][] points, double[] halves, double u0, double u1, boolean flip){
		int n = points.length;
		if (n < 2) return;
		double[] before = null;
		double top = flip ? 1 : 0, bottom = 1 - top;
		for (int i = 0; i < n; i++){
			double[] p = points[i], s = side(points, i);
			double h = halves[i], u = u0 + (u1 - u0) * i / (n - 1);
			double[] now = {p[0] - s[0] * h, p[1] - s[1] * h, p[2] - s[2] * h, p[0] + s[0] * h, p[1] + s[1] * h, p[2] + s[2] * h, u};
			if (before != null){
				t.addVertexWithUV(before[0], before[1], before[2], before[6], top);
				t.addVertexWithUV(before[3], before[4], before[5], before[6], bottom);
				t.addVertexWithUV(now[3], now[4], now[5], now[6], bottom);
				t.addVertexWithUV(now[0], now[1], now[2], now[6], top);
			}
			before = now;
		}
	}

	/** Thick in the middle, a point at both ends. */
	static double[] taper(int n, double half, double sharp){
		double[] out = new double[n];
		for (int i = 0; i < n; i++) out[i] = half * Math.pow(Math.max(0.0D, Math.sin(Math.PI * i / Math.max(1, n - 1))), sharp);
		return out;
	}

	/** A square facing the camera, turned by an angle in degrees. */
	static void star(Tessellator t, double[] at, double size, double turn, float[] tint, double white, double alpha){
		GL11.glPushMatrix();
		GL11.glTranslated(at[0], at[1], at[2]);
		GL11.glRotatef(-RenderManager.instance.playerViewY, 0.0F, 1.0F, 0.0F);
		GL11.glRotatef(RenderManager.instance.playerViewX, 1.0F, 0.0F, 0.0F);
		GL11.glRotatef((float)turn, 0.0F, 0.0F, 1.0F);
		t.startDrawingQuads();
		colour(t, tint, white, alpha);
		t.addVertexWithUV(-size, -size, 0, 0, 1);
		t.addVertexWithUV(size, -size, 0, 1, 1);
		t.addVertexWithUV(size, size, 0, 1, 0);
		t.addVertexWithUV(-size, size, 0, 0, 0);
		t.draw();
		GL11.glPopMatrix();
	}
}

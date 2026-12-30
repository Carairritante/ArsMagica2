package am2.client.guardian;

import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Light, drawn relative to the camera with the GL state the caller has set. */
final class GuardianDraw {
	static final ResourceLocation SEAL = texture("guardian/earth_seal"), DUST = texture("guardian/dust"), STAR = texture("phase/star"), FLARE = texture("slash/flash");
	/** The green of its crystals, the fire of its second phase, its gold, and danger. */
	static final float[] JADE = {0.24F, 1.00F, 0.46F}, EMBER = {1.00F, 0.36F, 0.06F}, GOLD = {1.00F, 0.78F, 0.30F}, DANGER = {1.00F, 0.20F, 0.08F}, WHITE = {1, 1, 1};

	/** How far the frame that is being drawn is between two ticks. EarthEffects sets it. */
	static float partial = 1.0F;

	private GuardianDraw(){}

	private static ResourceLocation texture(String name){
		return new ResourceLocation("arsmagica2", "textures/" + name + ".png");
	}

	static double now(){
		return System.nanoTime() / 1.0E9D;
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
		float w = (float)GuardianShapes.clamp(white);
		t.setColorRGBA_F(tint[0] + (1 - tint[0]) * w, tint[1] + (1 - tint[1]) * w, tint[2] + (1 - tint[2]) * w, (float)GuardianShapes.clamp(alpha));
	}

	static float[] rgb(int colour){
		return new float[]{(colour >> 16 & 255) / 255.0F, (colour >> 8 & 255) / 255.0F, (colour & 255) / 255.0F};
	}

	static float[] mix(float[] a, float[] b, double t){
		float k = (float)GuardianShapes.clamp(t);
		return new float[]{a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k};
	}

	/** Right and up as the camera sees them. */
	static double[][] view(){
		double yaw = Math.toRadians(RenderManager.instance.playerViewY), pitch = Math.toRadians(RenderManager.instance.playerViewX);
		return new double[][]{{-Math.cos(yaw), 0, -Math.sin(yaw)}, {-Math.sin(yaw) * Math.sin(pitch), Math.cos(pitch), Math.cos(yaw) * Math.sin(pitch)}};
	}

	/** A square facing the camera, turned by an angle in radians. Inside a batch of quads with a texture. */
	static void sprite(Tessellator t, double[][] view, double x, double y, double z, double size, double turn){
		double c = Math.cos(turn) * size, s = Math.sin(turn) * size;
		corner(t, view, x, y, z, -c + s, -s - c, 0, 1);
		corner(t, view, x, y, z, c + s, s - c, 1, 1);
		corner(t, view, x, y, z, c - s, s + c, 1, 0);
		corner(t, view, x, y, z, -c - s, -s + c, 0, 0);
	}

	private static void corner(Tessellator t, double[][] v, double x, double y, double z, double a, double b, double tu, double tv){
		t.addVertexWithUV(x + v[0][0] * a + v[1][0] * b, y + v[0][1] * a + v[1][1] * b, z + v[0][2] * a + v[1][2] * b, tu, tv);
	}

	/** The picture of an item, facing the camera. Inside a batch of quads with the sheet it is on. */
	static void icon(Tessellator t, double[][] v, double x, double y, double z, double s, IIcon icon){
		t.setColorOpaque_F(1, 1, 1);
		double[][] at = {{-1, -1, icon.getMinU(), icon.getMaxV()}, {1, -1, icon.getMaxU(), icon.getMaxV()}, {1, 1, icon.getMaxU(), icon.getMinV()}, {-1, 1, icon.getMinU(), icon.getMinV()}};
		for (double[] c : at) t.addVertexWithUV(x + (v[0][0] * c[0] + v[1][0] * c[1]) * s, y + (v[0][1] * c[0] + v[1][1] * c[1]) * s, z + (v[0][2] * c[0] + v[1][2] * c[1]) * s, c[2], c[3]);
	}

	/** A square lying flat, turned by an angle in radians. Inside a batch of quads with a texture. */
	static void flat(Tessellator t, double x, double y, double z, double size, double turn){
		double c = Math.cos(turn) * size, s = Math.sin(turn) * size;
		t.addVertexWithUV(x - c + s, y, z - s - c, 0, 0);
		t.addVertexWithUV(x - c - s, y, z - s + c, 0, 1);
		t.addVertexWithUV(x + c - s, y, z + s + c, 1, 1);
		t.addVertexWithUV(x + c + s, y, z + s - c, 1, 0);
	}

	/** A line facing the camera, a point at its end when the second half width is 0. Inside a batch of quads. */
	static void line(Tessellator t, double[] a, double[] b, double halfA, double halfB){
		double[] s = GuardianShapes.unit(GuardianShapes.cross(new double[]{b[0] - a[0], b[1] - a[1], b[2] - a[2]}, a));
		t.addVertex(a[0] - s[0] * halfA, a[1] - s[1] * halfA, a[2] - s[2] * halfA);
		t.addVertex(a[0] + s[0] * halfA, a[1] + s[1] * halfA, a[2] + s[2] * halfA);
		t.addVertex(b[0] + s[0] * halfB, b[1] + s[1] * halfB, b[2] + s[2] * halfB);
		t.addVertex(b[0] - s[0] * halfB, b[1] - s[1] * halfB, b[2] - s[2] * halfB);
	}

	/** A beam that widens and fades away. Inside a batch of quads. */
	static void beam(Tessellator t, double[] a, double[] b, double halfA, double halfB, float[] tint, double white, double alpha){
		double[] s = GuardianShapes.unit(GuardianShapes.cross(new double[]{b[0] - a[0], b[1] - a[1], b[2] - a[2]}, a));
		colour(t, tint, white, alpha);
		t.addVertex(a[0] - s[0] * halfA, a[1] - s[1] * halfA, a[2] - s[2] * halfA);
		t.addVertex(a[0] + s[0] * halfA, a[1] + s[1] * halfA, a[2] + s[2] * halfA);
		colour(t, tint, white, 0);
		t.addVertex(b[0] + s[0] * halfB, b[1] + s[1] * halfB, b[2] + s[2] * halfB);
		t.addVertex(b[0] - s[0] * halfB, b[1] - s[1] * halfB, b[2] - s[2] * halfB);
	}

	/** A flat ring with one colour at its inner rim and another at its outer rim. */
	static void ring(Tessellator t, double x, double y, double z, double inner, double outer, float[] tint, double white, double alphaIn, double alphaOut){
		int n = 56;
		t.startDrawing(GL11.GL_TRIANGLE_STRIP);
		for (int i = 0; i <= n; i++){
			double a = Math.PI * 2 * i / n, c = Math.cos(a), s = Math.sin(a);
			colour(t, tint, white, alphaIn);
			t.addVertex(x + c * inner, y, z + s * inner);
			colour(t, tint, white, alphaOut);
			t.addVertex(x + c * outer, y, z + s * outer);
		}
		t.draw();
	}

	/** An upright tube, brightest at its foot, with a ragged top that jumps like a drawing. */
	static void wall(Tessellator t, double x, double y, double z, double foot, double top, double height, float[] tint, double white, double alpha, long frame){
		int n = 40;
		t.startDrawing(GL11.GL_TRIANGLE_STRIP);
		for (int i = 0; i <= n; i++){
			double a = Math.PI * 2 * i / n, c = Math.cos(a), s = Math.sin(a), h = height * (0.55D + 0.45D * GuardianShapes.hash(frame, i % n, 3));
			colour(t, tint, white, alpha);
			t.addVertex(x + c * foot, y, z + s * foot);
			colour(t, tint, 0, 0);
			t.addVertex(x + c * top, y + h, z + s * top);
		}
		t.draw();
	}

	/** One tongue of flame, bent, as wide as it is told at its foot and a point at its tip. Inside a batch of quads. */
	static void flame(Tessellator t, double[] foot, double[] side, double[] up, double half, double height, double bend){
		double[] before = null;
		for (int i = 0; i <= 3; i++){
			double k = i / 3.0D, w = half * (1 - k) * (1 + 0.9D * k), b = bend * k * k;
			double cx = foot[0] + up[0] * height * k + side[0] * b, cy = foot[1] + up[1] * height * k + side[1] * b, cz = foot[2] + up[2] * height * k + side[2] * b;
			double[] now = {cx - side[0] * w, cy - side[1] * w, cz - side[2] * w, cx + side[0] * w, cy + side[1] * w, cz + side[2] * w};
			if (before != null){
				t.addVertex(before[0], before[1], before[2]);
				t.addVertex(before[3], before[4], before[5]);
				t.addVertex(now[3], now[4], now[5]);
				t.addVertex(now[0], now[1], now[2]);
			}
			before = now;
		}
	}
}

package am2.client.phase;

import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Light: lines, stars, seals and rings, drawn relative to the camera with the GL state the caller has set. */
final class PhaseDraw {
	static final ResourceLocation GLOW = texture("glow"), STAR = texture("star"), FRAME = texture("frame"), VEIL = texture("veil"),
			SEAL_OUTER = texture("seal_outer"), SEAL_INNER = texture("seal_inner");
	/** The colours of the passage on foot; in flight the wing decides the first one. */
	static final float[] VIOLET = {0.58F, 0.26F, 1.00F}, GOLD = {1.00F, 0.80F, 0.36F};

	private PhaseDraw(){}

	private static ResourceLocation texture(String name){
		return new ResourceLocation("arsmagica2", "textures/phase/" + name + ".png");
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
		float w = (float)PhaseShapes.clamp(white);
		t.setColorRGBA_F(tint[0] + (1 - tint[0]) * w, tint[1] + (1 - tint[1]) * w, tint[2] + (1 - tint[2]) * w, (float)PhaseShapes.clamp(alpha));
	}

	/** A line of light between two points relative to the camera, facing it. */
	static void line(Tessellator t, double ax, double ay, double az, double bx, double by, double bz, double half){
		double dx = bx - ax, dy = by - ay, dz = bz - az;
		double sx = dy * az - dz * ay, sy = dz * ax - dx * az, sz = dx * ay - dy * ax, length = Math.sqrt(sx * sx + sy * sy + sz * sz);
		if (length < 1.0E-9D) return;
		sx *= half / length;
		sy *= half / length;
		sz *= half / length;
		t.addVertexWithUV(ax - sx, ay - sy, az - sz, 0, 0);
		t.addVertexWithUV(ax + sx, ay + sy, az + sz, 0, 1);
		t.addVertexWithUV(bx + sx, by + sy, bz + sz, 1, 1);
		t.addVertexWithUV(bx - sx, by - sy, bz - sz, 1, 0);
	}

	/** A square facing the camera, turned by an angle in degrees. */
	static void star(Tessellator t, double x, double y, double z, double size, double turn, float[] tint, double white, double alpha){
		GL11.glPushMatrix();
		GL11.glTranslated(x, y, z);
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

	/** A square lying flat, turned by an angle in radians. */
	static void flat(Tessellator t, double x, double y, double z, double size, double turn){
		double c = Math.cos(turn) * size, s = Math.sin(turn) * size;
		t.addVertexWithUV(x - c + s, y, z - s - c, 0, 0);
		t.addVertexWithUV(x - c - s, y, z - s + c, 0, 1);
		t.addVertexWithUV(x + c - s, y, z + s + c, 1, 1);
		t.addVertexWithUV(x + c + s, y, z + s - c, 1, 0);
	}

	/** A flat ring in the plane of two axes, nothing at both rims and brightest between them. No texture. */
	static void ring(Tessellator t, double x, double y, double z, double[] a, double[] b, double radius, double half, float[] tint, double white, double alpha){
		int n = 40;
		for (int side = -1; side <= 1; side += 2){
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			double rim = Math.max(0.0D, radius + half * side);
			for (int i = 0; i <= n; i++){
				double angle = Math.PI * 2 * i / n, c = Math.cos(angle), s = Math.sin(angle);
				double dx = a[0] * c + b[0] * s, dy = a[1] * c + b[1] * s, dz = a[2] * c + b[2] * s;
				colour(t, tint, white, alpha);
				t.addVertex(x + dx * radius, y + dy * radius, z + dz * radius);
				colour(t, tint, 0, 0);
				t.addVertex(x + dx * rim, y + dy * rim, z + dz * rim);
			}
			t.draw();
		}
	}

	/** An upright tube of light, brightest at its foot. No texture. */
	static void pillar(Tessellator t, double x, double y, double z, double radius, double height, float[] tint, double white, double alpha){
		int n = 32;
		t.startDrawing(GL11.GL_TRIANGLE_STRIP);
		for (int i = 0; i <= n; i++){
			double angle = Math.PI * 2 * i / n, c = Math.cos(angle) * radius, s = Math.sin(angle) * radius;
			colour(t, tint, white, alpha);
			t.addVertex(x + c, y, z + s);
			colour(t, tint, 0, 0);
			t.addVertex(x + c * 1.12D, y + height * ((i & 1) == 0 ? 1.0D : 0.72D), z + s * 1.12D);
		}
		t.draw();
	}
}

package am2.client.guardian;

import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;

/**
 * Water as it is drawn in anime: closed shapes made anew for every frame, in a few flat tones that run over them, with a
 * line of ink around the whole and a pale rim. One is filled with shapes and drawn at once, so that what overlaps melts
 * together. Places are relative to the camera.
 */
final class WaterMesh {
	/** What a shape is made of: how it takes its tones. */
	static final int WATER = 0, FOAM = 1, GOLD = 2, DARK = 3;
	/** Deep, middle, light, foam, ink. The first phase, the second, and ice. */
	static final float[][] SEA = {{0.03F, 0.20F, 0.52F}, {0.07F, 0.44F, 0.82F}, {0.27F, 0.76F, 0.98F}, {0.90F, 0.99F, 1.00F}, {0.01F, 0.05F, 0.19F}};
	static final float[][] ABYSS = {{0.01F, 0.05F, 0.12F}, {0.02F, 0.16F, 0.25F}, {0.03F, 0.52F, 0.52F}, {0.55F, 1.00F, 0.86F}, {0.00F, 0.02F, 0.05F}};
	static final float[][] ICE = {{0.36F, 0.62F, 0.84F}, {0.62F, 0.84F, 0.96F}, {0.84F, 0.96F, 1.00F}, {1.00F, 1.00F, 1.00F}, {0.07F, 0.20F, 0.38F}};
	private static final float[][] METAL = {{0.50F, 0.27F, 0.08F}, {0.86F, 0.58F, 0.18F}, {1.00F, 0.83F, 0.36F}, {1.00F, 0.98F, 0.80F}};

	private static final class Shape {
		double[][][] p, n;
		int material;
		double phase;
	}

	private final java.util.List<Shape> shapes = new java.util.ArrayList<Shape>();
	/** Moves a place before it is kept, or null. */
	interface Bend {
		void bend(double[] p);
	}

	Bend bend;
	/** Drawn on a page of the book, not in the world. */
	boolean page;
	/** Right, up and towards the viewer when its places are not relative to the camera, or null. See of(). */
	double[][] look;

	/** A skin over rings of points. Every ring has as many points and the last joins the first. */
	void loft(double[][][] rings, int material, double phase){
		int m = rings.length, sides = rings[0].length;
		if (bend != null) for (double[][] ring : rings) for (double[] p : ring) bend.bend(p);
		double[][][] n = new double[m][sides][];
		for (int i = 0; i < m; i++) for (int j = 0; j < sides; j++){
			double[] a = rings[i][(j + sides - 1) % sides], b = rings[i][(j + 1) % sides], c = rings[Math.max(0, i - 1)][j], d = rings[Math.min(m - 1, i + 1)][j];
			double[] q = GuardianShapes.cross(minus(b, a), minus(d, c));
			// at a point where the whole ring meets, away from the shape
			n[i][j] = q[0] * q[0] + q[1] * q[1] + q[2] * q[2] < 1.0E-14D ? GuardianShapes.unit(minus(rings[i][j], rings[i == 0 ? Math.min(1, m - 1) : i - 1][j])) : GuardianShapes.unit(q);
		}
		Shape s = new Shape();
		s.p = rings;
		s.n = n;
		s.material = material;
		s.phase = phase;
		shapes.add(s);
	}

	private static double[] minus(double[] a, double[] b){
		return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
	}

	/** A tube through points, each with its radius; flat is how thick it is across its second direction. m places it, or null. */
	void tube(double[] m, double[][] c, double[] r, int sides, double flat, int material, double phase){
		double[][][] rings = new double[c.length][sides][];
		double[] u = null;
		for (int i = 0; i < c.length; i++){
			double[] d = GuardianShapes.unit(minus(c[Math.min(c.length - 1, i + 1)], c[Math.max(0, i - 1)]));
			if (u == null) u = Math.abs(d[1]) > 0.9D ? new double[]{0, 0, 1} : new double[]{0, 1, 0};
			// the same side all along it, as straight as the bend lets it
			double[] v = GuardianShapes.unit(GuardianShapes.cross(d, u));
			u = GuardianShapes.cross(v, d);
			for (int j = 0; j < sides; j++){
				double a = Math.PI * 2 * j / sides, p = Math.cos(a) * r[i], q = Math.sin(a) * r[i] * flat;
				double x = c[i][0] + u[0] * p + v[0] * q, y = c[i][1] + u[1] * p + v[1] * q, z = c[i][2] + u[2] * p + v[2] * q;
				rings[i][j] = m == null ? new double[]{x, y, z} : GuardianShapes.apply(m, x, y, z);
			}
		}
		loft(rings, material, phase);
	}

	/** A drop with its tail against d, or a ball when tail is 0. */
	void drop(double x, double y, double z, double[] d, double r, double tail, int material){
		if (r < 0.004D) return;
		double[] at = {-1, -0.55D, 0.15D, 0.75D, 1}, wide = {0, tail > 0 ? 0.55D : 0.83D, 0.98D, 0.66D, 0};
		double[][] c = new double[5][];
		double[] rs = new double[5];
		for (int i = 0; i < 5; i++){
			double k = at[i] * r * (at[i] < 0 ? 1 + tail : 1);
			c[i] = new double[]{x + d[0] * k, y + d[1] * k, z + d[2] * k};
			rs[i] = wide[i] * r;
		}
		tube(null, c, rs, 6, 1, material, 0);
	}

	boolean isEmpty(){
		return shapes.isEmpty();
	}

	/**
	 * Draws all of it. No texture, blending on. Behind it stays visible through what alpha leaves; its own far side never is.
	 * white: a flash over it. Leaves culling off and the depth unwritten, as the pictures of EarthEffects are drawn.
	 */
	void draw(Tessellator t, float[][] tones, double alpha, double ink, double time, double white){
		if (shapes.isEmpty() || alpha <= 0.01D) return;
		GL11.glEnable(GL11.GL_CULL_FACE);
		GL11.glCullFace(GL11.GL_BACK);
		GL11.glDepthMask(true);
		// first only how far it is, so that nothing of it shows through itself
		GL11.glColorMask(false, false, false, false);
		skin(t, null, 0, 0, 0, 0);
		GL11.glColorMask(true, true, true, true);
		GL11.glDepthMask(false);
		GuardianDraw.normal();
		if (ink > 0){
			GL11.glCullFace(GL11.GL_FRONT);
			skin(t, tones, alpha, ink, time, white);
			GL11.glCullFace(GL11.GL_BACK);
		}
		skin(t, tones, alpha, 0, time, white);
		GL11.glDisable(GL11.GL_CULL_FACE);
	}

	private void skin(Tessellator t, float[][] tones, double alpha, double grow, double time, double white){
		double[][] view = look != null ? look : page ? page() : GuardianDraw.view();
		double[] back = view.length > 2 ? view[2] : GuardianShapes.cross(view[0], view[1]);
		t.startDrawingQuads();
		if (grow > 0) t.setColorRGBA_F(tones[4][0], tones[4][1], tones[4][2], (float)Math.min(1, alpha * 1.3D));
		for (Shape s : shapes){
			int m = s.p.length, sides = s.p[0].length;
			for (int i = 0; i + 1 < m; i++) for (int j = 0; j < sides; j++){
				int k = (j + 1) % sides;
				double[] a = s.p[i][j], b = s.p[i][k], c = s.p[i + 1][k], d = s.p[i + 1][j];
				if (tones != null && grow == 0) colour(t, s, i, j, sides, a, c, view, back, tones, alpha, time, white);
				put(t, a, s.n[i][j], grow);
				put(t, b, s.n[i][k], grow);
				put(t, c, s.n[i + 1][k], grow);
				put(t, d, s.n[i + 1][j], grow);
			}
		}
		t.draw();
	}

	/** On a page nobody stands at the origin: right, up and towards the reader, read from the matrix it is drawn with. */
	private static double[][] page(){
		FloatBuffer matrix = BufferUtils.createFloatBuffer(16);
		GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, matrix);
		double[][] rows = new double[3][];
		// a page grows downwards, so its up is the other way round
		for (int i = 0; i < 3; i++) rows[i] = GuardianShapes.unit(new double[]{matrix.get(i) * (i == 1 ? -1 : 1), matrix.get(4 + i) * (i == 1 ? -1 : 1), matrix.get(8 + i) * (i == 1 ? -1 : 1)});
		return rows;
	}

	/** For what is drawn as a part of a model: the same three, wherever the model is, on a mirrored screen too. */
	static double[][] of(){
		FloatBuffer matrix = BufferUtils.createFloatBuffer(16);
		GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, matrix);
		double[][] rows = new double[3][];
		for (int i = 0; i < 3; i++) rows[i] = GuardianShapes.unit(new double[]{matrix.get(i), matrix.get(4 + i), matrix.get(8 + i)});
		double[] c = GuardianShapes.cross(rows[0], rows[1]);
		if (c[0] * rows[2][0] + c[1] * rows[2][1] + c[2] * rows[2][2] < 0) for (int i = 0; i < 3; i++) rows[1][i] = -rows[1][i];
		return rows;
	}

	private static void put(Tessellator t, double[] p, double[] n, double grow){
		t.addVertex(p[0] + n[0] * grow, p[1] + n[1] * grow, p[2] + n[2] * grow);
	}

	private static void colour(Tessellator t, Shape s, int i, int j, int sides, double[] a, double[] c, double[][] view, double[] back, float[][] tones, double alpha, double time, double white){
		double[] n = s.n[i][j], o = s.n[i + 1][(j + 1) % sides];
		double nx = (n[0] + o[0]) / 2, ny = (n[1] + o[1]) / 2, nz = (n[2] + o[2]) / 2, away = view.length > 2 ? 0 : Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
		double facing = away < 1.0D ? nx * back[0] + ny * back[1] + nz * back[2] : -(nx * a[0] + ny * a[1] + nz * a[2]) / away;
		double side = nx * view[0][0] + ny * view[0][1] + nz * view[0][2], lit = 0.62D * ny - 0.38D * side + 0.36D * facing;
		if (s.material == WATER) lit += 0.26D * Math.sin(j * Math.PI * 4 / sides + i * 0.95D - time * 6.5D + s.phase) + 0.12D * Math.sin(j * 2.1D - i * 0.6D + time * 3.7D);
		float[][] of = s.material == GOLD ? METAL : tones;
		float[] tint = s.material == FOAM ? lit > -0.1D ? tones[3] : tones[2] : s.material == DARK ? tones[4] : facing < 0.24D && lit > -0.2D ? of[3] : lit > 0.92D ? of[3] : lit > 0.50D ? of[2] : lit > 0.02D ? of[1] : of[0];
		GuardianDraw.colour(t, tint, white, s.material == GOLD || s.material == FOAM || s.material == DARK ? Math.min(1, alpha * 1.3D) : alpha);
	}
}

package am2.client.guardian;

import am2.bosses.EntityFireGuardian;
import net.minecraft.client.renderer.Tessellator;

import java.util.ArrayList;
import java.util.List;

/**
 * Fire as it is drawn in anime: flat shapes one inside of another, dark at the rim and white at the heart, twelve
 * drawings a second. Many shapes are drawn one colour at a time, so that they melt into a single flame.
 */
final class FireInk {
	/** From the rim to the heart: his fire, the fire of his second life, and that of the last. */
	static final float[][] HOT = {{0.40F, 0.04F, 0.02F}, {0.94F, 0.20F, 0.03F}, {1.00F, 0.56F, 0.08F}, {1.00F, 0.94F, 0.58F}},
			BLUE = {{0.03F, 0.05F, 0.36F}, {0.08F, 0.30F, 0.96F}, {0.32F, 0.70F, 1.00F}, {0.90F, 1.00F, 1.00F}},
			STAR = {{0.86F, 0.40F, 0.04F}, {1.00F, 0.78F, 0.22F}, {1.00F, 0.95F, 0.68F}, {1.00F, 1.00F, 1.00F}};
	/** The same as light, and the grey of steam and ash. */
	static final float[] EMBER = {1.00F, 0.45F, 0.08F}, AZURE = {0.25F, 0.58F, 1.00F}, DAWN = {1.00F, 0.84F, 0.46F}, STEAM = {0.86F, 0.88F, 0.90F}, ASH = {0.30F, 0.28F, 0.29F};
	private static final double[] WIDE = {1.0D, 0.80D, 0.55D, 0.28D}, TALL = {1.0D, 0.86D, 0.64D, 0.38D}, ROUND = {1.0D, 0.86D, 0.62D, 0.36D};
	/** How cold a puff may be and still have each colour. */
	private static final double[] LASTS = {1.0D, 0.80D, 0.55D, 0.28D};

	private static final class Shape {
		double[] foot, side, up;
		double half, tall, bend, cold;
		long seed;
	}

	private final List<Shape> shapes = new ArrayList<Shape>();

	static float[][] of(int hue){
		return hue == 0 ? HOT : hue == 1 ? BLUE : STAR;
	}

	static float[] light(int hue){
		return hue == 0 ? EMBER : hue == 1 ? AZURE : DAWN;
	}

	static float[] light(EntityFireGuardian boss){
		return light(boss == null ? 0 : boss.fire());
	}

	static long frame(){
		return (long)Math.floor(GuardianDraw.now() * 12.0D);
	}

	/** A tongue of flame from a point, along a unit direction, as wide as twice half at its foot. */
	void flame(double x, double y, double z, double[] side, double[] up, double half, double tall, double bend){
		if (half < 0.005D || tall < 0.01D) return;
		Shape s = new Shape();
		s.foot = new double[]{x, y, z};
		s.side = side;
		s.up = up;
		s.half = half;
		s.tall = tall;
		s.bend = bend;
		shapes.add(s);
	}

	/** A flame that points away from the ground and flickers by itself: n says which one it is. */
	void lick(double x, double y, double z, double half, double tall, int n){
		long f = frame();
		double r = GuardianShapes.hash(f, n, 1);
		flame(x, y, z, GuardianDraw.view()[0], new double[]{0, 1, 0}, half * (0.8D + 0.4D * r), tall * (0.6D + 0.6D * GuardianShapes.hash(f, n, 2)), (r - 0.5D) * tall * 0.7D);
	}

	/** A round puff of fire facing the camera. cold: 0 white at its heart, 1 only smoke. */
	void puff(double x, double y, double z, double radius, double cold, long seed){
		// right in front of the eyes it would hide everything
		radius *= GuardianShapes.clamp((Math.sqrt(x * x + y * y + z * z) - 0.8D) / 3.2D);
		// what is left when the light is gone shrinks away
		radius *= 1 - GuardianShapes.clamp((cold - 0.45D) / 0.40D);
		if (radius < 0.01D || cold >= 1) return;
		Shape s = new Shape();
		s.foot = new double[]{x, y, z};
		s.half = radius;
		s.cold = Math.max(0, cold);
		s.seed = seed;
		shapes.add(s);
	}

	/** Everything so far, one colour over another. No texture, normal blending. */
	void draw(Tessellator t, float[][] ink, double alpha){
		if (shapes.isEmpty() || alpha <= 0.01D) return;
		double[][] view = GuardianDraw.view();
		long frame = frame();
		for (int layer = 0; layer < 4; layer++){
			t.startDrawingQuads();
			GuardianDraw.colour(t, ink[layer], 0, alpha);
			for (Shape s : shapes){
				if (s.up != null) GuardianDraw.flame(t, s.foot, s.side, s.up, s.half * WIDE[layer], s.tall * TALL[layer], s.bend * TALL[layer] * TALL[layer]);
				else if (s.cold < LASTS[layer]) round(t, view, s, s.half * ROUND[layer] * (layer == 0 ? 1 : 1 - s.cold / LASTS[layer] * 0.6D), frame);
			}
			t.draw();
		}
	}

	private static void round(Tessellator t, double[][] v, Shape s, double r, long frame){
		double[][] p = new double[8][];
		for (int i = 0; i < 8; i++){
			double a = Math.PI * 2 * i / 8 + (s.seed % 7), q = r * (0.80D + 0.34D * GuardianShapes.hash(frame / 2 + s.seed, i, 7)), c = Math.cos(a) * q, d = Math.sin(a) * q;
			p[i] = new double[]{s.foot[0] + v[0][0] * c + v[1][0] * d, s.foot[1] + v[0][1] * c + v[1][1] * d, s.foot[2] + v[0][2] * c + v[1][2] * d};
		}
		for (int[] q : new int[][]{{0, 1, 2, 3}, {0, 3, 4, 7}, {4, 5, 6, 7}}) for (int i : q) t.addVertex(p[i][0], p[i][1], p[i][2]);
	}

	/** A crescent in any plane: a and b are two unit directions across each other, from one angle to another, thickest in its middle. */
	static void crescent(Tessellator t, double x, double y, double z, double[] a, double[] b, double from, double to, double radius, double thick, float[][] ink, double alpha){
		if (alpha <= 0.01D || to <= from) return;
		for (int layer = 0; layer < 4; layer++){
			t.startDrawing(org.lwjgl.opengl.GL11.GL_TRIANGLE_STRIP);
			GuardianDraw.colour(t, ink[layer], 0, alpha);
			int n = 22;
			for (int i = 0; i <= n; i++){
				double k = i / (double)n, q = from + (to - from) * k, w = thick * WIDE[layer] * Math.sin(Math.PI * Math.pow(k, 0.7D)), out = radius + thick * 0.12D * (1 - WIDE[layer]) * -2;
				double c = Math.cos(q), s = Math.sin(q);
				t.addVertex(x + (a[0] * c + b[0] * s) * out, y + (a[1] * c + b[1] * s) * out, z + (a[2] * c + b[2] * s) * out);
				t.addVertex(x + (a[0] * c + b[0] * s) * (out - w), y + (a[1] * c + b[1] * s) * (out - w), z + (a[2] * c + b[2] * s) * (out - w));
			}
			t.draw();
		}
	}

	/** A bird of fire seen from the camera at 0: d is where it flies, beat 0..1 how high its wings are. */
	void bird(double x, double y, double z, double[] d, double size, double beat){
		double[] side = Math.abs(d[1]) > 0.98D ? new double[]{1, 0, 0} : GuardianShapes.unit(new double[]{-d[2], 0, d[0]}), up = GuardianShapes.unit(GuardianShapes.cross(side, d));
		double[] back = {-d[0], -d[1], -d[2]};
		long f = frame();
		puff(x, y, z, size * 0.34D, 0, 3);
		puff(x + d[0] * size * 0.55D, y + d[1] * size * 0.55D, z + d[2] * size * 0.55D, size * 0.2D, 0, 5);
		double[] eye = GuardianShapes.unit(GuardianShapes.cross(d, new double[]{x, y, z}));
		flame(x + d[0] * size * 0.62D, y + d[1] * size * 0.62D, z + d[2] * size * 0.62D, eye, d, size * 0.12D, size * 0.45D, 0);
		for (int s = -1; s <= 1; s += 2){
			double lift = 0.75D - 1.3D * beat;
			for (int i = 0; i < 7; i++){
				double k = i / 6.0D, out = size * (0.2D + 1.5D * k), high = size * lift * Math.sin(k * 1.9D) * 0.9D;
				double[] p = {x + side[0] * s * out + up[0] * high + d[0] * size * 0.25D * Math.sin(k * 3), y + side[1] * s * out + up[1] * high + d[1] * size * 0.25D * Math.sin(k * 3), z + side[2] * s * out + up[2] * high + d[2] * size * 0.25D * Math.sin(k * 3)};
				double[] go = GuardianShapes.unit(new double[]{back[0] + side[0] * s * (0.2D + 1.1D * k), back[1] + side[1] * s * (0.2D + 1.1D * k), back[2] + side[2] * s * (0.2D + 1.1D * k)});
				flame(p[0], p[1], p[2], GuardianShapes.unit(GuardianShapes.cross(go, p)), go, size * 0.24D, size * (0.85D + 0.35D * k) * (0.85D + 0.3D * GuardianShapes.hash(f, i, s + 3)), 0);
			}
		}
		for (int i = -2; i <= 2; i++){
			double[] go = GuardianShapes.unit(new double[]{back[0] + side[0] * i * 0.2D, back[1] + side[1] * i * 0.2D, back[2] + side[2] * i * 0.2D});
			flame(x + back[0] * size * 0.2D, y + back[1] * size * 0.2D, z + back[2] * size * 0.2D, GuardianShapes.unit(GuardianShapes.cross(go, new double[]{x, y, z})), go, size * 0.16D, size * (2.3D - 0.3D * Math.abs(i)), size * 0.3D * Math.sin(GuardianDraw.now() * 6 + i));
		}
	}
}

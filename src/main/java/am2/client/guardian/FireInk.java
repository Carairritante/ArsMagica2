package am2.client.guardian;

import am2.bosses.EntityFireGuardian;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.MathHelper;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/**
 * The fire of the Fire Guardian and of his helm. Whoever wants fire says where its tongues and balls are; each is then a
 * film of burning gas from FireSheet, or, while there are no films yet and for the elementals, a flat drawing as in anime:
 * one shape inside of another, dark at the rim and white at the heart, twelve drawings a second.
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
		/** Which film it is in, so that no two burn alike. */
		long own;
	}

	private static final double[] UP = {0, 1, 0};

	private final List<Shape> shapes = new ArrayList<Shape>();
	private final boolean flat;
	/** How long a block is where it is drawn: small fires flicker faster than large ones. At 1 it is a fire in the world, that comes a bit nearer so that the ground does not cut it; fire on a body stays where it is. */
	private final double unit;

	FireInk(){
		this(false, 1);
	}

	/** flat: always as a drawing. */
	FireInk(boolean flat, double unit){
		this.flat = flat;
		this.unit = unit;
	}

	static int hue(float[][] ink){
		return ink[1] == BLUE[1] ? 1 : ink[1] == STAR[1] ? 2 : 0;
	}

	/** 0..1, something of fire number n that comes and goes, without jumps. */
	static double flick(long n, int k){
		double at = GuardianDraw.now() * 6.0D + GuardianShapes.hash(n, k, 77);
		long f = (long)Math.floor(at);
		double q = at - f;
		q = q * q * (3 - 2 * q);
		return GuardianShapes.hash(f * 31 + n, k, 5) * (1 - q) + GuardianShapes.hash((f + 1) * 31 + n, k, 5) * q;
	}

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
		s.own = shapes.size();
		shapes.add(s);
	}

	/** A flame that points away from the ground and flickers by itself: n says which one it is. */
	void lick(double x, double y, double z, double half, double tall, int n){
		long f = frame();
		// no two of them are of the same size
		double own = GuardianShapes.hash(17, n, 5);
		tall *= 0.55D + 0.95D * own * own;
		half *= 0.70D + 0.45D * own;
		double[] side = GuardianDraw.view()[0];
		if (!flat && FireSheet.ready()){
			flame(x, y - tall * 0.04D, z, side, UP, half * 1.25D, tall * (1.0D + 0.35D * flick(n, 1)), (flick(n, 2) - 0.5D) * tall * 0.35D);
			if (!shapes.isEmpty()) shapes.get(shapes.size() - 1).own = n;
			return;
		}
		double r = GuardianShapes.hash(f, n, 1), r2 = GuardianShapes.hash(f, n, 2), q = GuardianShapes.hash(f / 2, n, 3);
		flame(x, y - tall * 0.06D, z, side, UP, half * (0.9D + 0.4D * r), tall * (0.6D + 0.6D * r2), (r - 0.5D) * tall * 0.7D);
		// smaller ones at its sides, and a spark of it that comes loose
		if (half < 0.2D || x * x + y * y + z * z > 2300.0D) return;
		double s = q < 0.5D ? -1 : 1;
		flame(x + side[0] * half * s, y - tall * 0.05D, z + side[2] * half * s, side, UP, half * 0.62D, tall * (0.32D + 0.34D * q), s * tall * 0.18D);
		if (n % 3 == 0) flame(x - side[0] * half * s * 0.8D, y + tall * (0.75D + 0.5D * r2), z - side[2] * half * s * 0.8D, side, UP, half * 0.20D, tall * 0.22D, 0);
	}

	/** A round puff of fire facing the camera. cold: 0 white at its heart, 1 only smoke. */
	void puff(double x, double y, double z, double radius, double cold, long seed){
		// right in front of the eyes it would hide everything
		radius *= GuardianShapes.clamp((Math.sqrt(x * x + y * y + z * z) - 0.8D) / 3.2D);
		// what is left when the light is gone shrinks away
		if (flat || !FireSheet.ready()) radius *= 1 - GuardianShapes.clamp((cold - 0.45D) / 0.40D);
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
		if (!flat && FireSheet.ready()){
			films(t, hue(ink), alpha);
			return;
		}
		double[][] view = GuardianDraw.view();
		long frame = frame();
		for (int layer = 0; layer < 4; layer++){
			t.startDrawingQuads();
			GuardianDraw.colour(t, ink[layer], 0, alpha);
			for (Shape s : shapes){
				if (s.up != null) tongue(t, s, layer);
				else if (s.cold < LASTS[layer]) round(t, view, s, s.half * ROUND[layer] * (layer == 0 ? 1 : 1 - s.cold / LASTS[layer] * 0.6D), frame, layer);
			}
			t.draw();
		}
	}

	// ---------------------------------------------------------------- films

	private void films(Tessellator t, int hue, double alpha){
		FireSheet.begin();
		double now = GuardianDraw.now();
		double[][] v = GuardianDraw.view();
		FireSheet.use(FireSheet.BALL, hue);
		t.startDrawingQuads();
		for (Shape s : shapes) if (s.up == null) ball(t, v, s, now, alpha);
		t.draw();
		FireSheet.use(FireSheet.FLAME, hue);
		t.startDrawingQuads();
		for (Shape s : shapes) if (s.up != null) burn(t, s, now, alpha);
		t.draw();
		FireSheet.end();
	}

	private void ball(Tessellator t, double[][] v, Shape s, double now, double alpha){
		// one that does not cool rolls back and forth in the first pictures
		double k = Math.min(1, s.cold / 0.92D), swing = 4 + 4 * Math.sin(now * 5 + s.seed * 1.7D);
		int n = (int)Math.max(0, Math.min(FireSheet.BALLS - 1, 3 + swing * (1 - Math.min(1, k * 5)) + (FireSheet.BALLS - 4) * k));
		double[] p = FireSheet.picture(FireSheet.BALL, n);
		double size = s.half * 1.75D, turn = (GuardianShapes.hash(s.seed, 3, 9) - 0.5D) * 2.4D + now * 0.5D * (s.seed % 2 == 0 ? 1 : -1) * (1 - k), c = Math.cos(turn) * size, d = Math.sin(turn) * size;
		// what rolls over the ground does not sink into it
		if (unit == 1) s.foot[1] = Math.max(s.foot[1], ground(s.foot, size) + size * 0.62D);
		if (s.seed % 3 == 0){
			double q = p[0];
			p[0] = p[2];
			p[2] = q;
		}
		double far = Math.max(1.0E-3D, Math.sqrt(s.foot[0] * s.foot[0] + s.foot[1] * s.foot[1] + s.foot[2] * s.foot[2])), near = unit == 1 ? Math.max(0.25D, 1 - s.half * 0.9D / far) : 1;
		// whoever stands in it sees through it
		if (unit == 1) alpha *= 0.12D + 0.88D * GuardianShapes.clamp((far - s.half * 0.5D) / (s.half * 1.6D + 0.5D));
		FireSheet.much(t, alpha);
		double[][] at = {{-c + d, -d - c, p[0], p[3]}, {c + d, d - c, p[2], p[3]}, {c - d, d + c, p[2], p[1]}, {-c - d, -d + c, p[0], p[1]}};
		for (double[] q : at) t.addVertexWithUV((s.foot[0] + v[0][0] * q[0] + v[1][0] * q[1]) * near, (s.foot[1] + v[0][1] * q[0] + v[1][1] * q[1]) * near, (s.foot[2] + v[0][2] * q[0] + v[1][2] * q[1]) * near, q[2], q[3]);
	}

	/** How high the ground under a place is, seen from the camera, or far below when there is none that near. */
	private static double ground(double[] at, double reach){
		net.minecraft.world.World world = net.minecraft.client.Minecraft.getMinecraft().theWorld;
		double high = RenderManager.renderPosY;
		int x = MathHelper.floor_double(at[0] + RenderManager.renderPosX), y = MathHelper.floor_double(at[1] + high), z = MathHelper.floor_double(at[2] + RenderManager.renderPosZ);
		if (world != null && !world.getBlock(x, y, z).isOpaqueCube()) for (int i = 1; i <= reach + 1; i++) if (world.getBlock(x, y - i, z).isOpaqueCube()) return y - i + 1 - high;
		return -1.0E6D;
	}

	private void burn(Tessellator t, Shape s, double now, double alpha){
		double rate = s.tall / unit > 5 ? 26 : s.tall / unit > 1.2D ? 34 : 42;
		long own = s.own * 7 + 3;
		double[] p = FireSheet.picture(FireSheet.FLAME, (int)((now * rate + GuardianShapes.hash(own, 1, 1) * FireSheet.FLAMES * 8) % FireSheet.FLAMES));
		// the gas fills only the middle of its picture, and a flame is never thinner than fire can be
		double half = Math.max(s.half * 2.3D, s.tall * 0.20D), tall = s.tall * 1.42D, low = tall * 0.055D;
		boolean mirrored = GuardianShapes.hash(own, 2, 1) < 0.5D;
		double a = mirrored ? p[2] : p[0], b = mirrored ? p[0] : p[2];
		double near = 1;
		if (unit == 1){
			double high = GuardianShapes.clamp(-(s.foot[0] * s.up[0] + s.foot[1] * s.up[1] + s.foot[2] * s.up[2]) / s.tall) * s.tall, x = s.foot[0] + s.up[0] * high, y = s.foot[1] + s.up[1] * high, z = s.foot[2] + s.up[2] * high, far = Math.max(1.0E-3D, Math.sqrt(x * x + y * y + z * z));
			near = Math.max(0.25D, 1 - half * 0.5D / far);
			alpha *= 0.12D + 0.88D * GuardianShapes.clamp((far - half * 0.4D) / (half + 0.5D));
		}
		FireSheet.much(t, alpha);
		int steps = Math.abs(s.bend) < 0.02D * s.tall ? 1 : 5;
		double x = 0, y = 0, z = 0, tv = 0, wide = half * near;
		for (int i = 0; i <= steps; i++){
			double k = i / (double)steps, up = tall * k - low, q = Math.max(0, up / s.tall), bend = s.bend * q * q, nv = p[3] + (p[1] - p[3]) * k;
			double nx = s.foot[0] + s.up[0] * up + s.side[0] * bend, ny = s.foot[1] + s.up[1] * up + s.side[1] * bend, nz = s.foot[2] + s.up[2] * up + s.side[2] * bend;
			nx *= near;
			ny *= near;
			nz *= near;
			if (i > 0){
				t.addVertexWithUV(x - s.side[0] * wide, y - s.side[1] * wide, z - s.side[2] * wide, a, tv);
				t.addVertexWithUV(x + s.side[0] * wide, y + s.side[1] * wide, z + s.side[2] * wide, b, tv);
				t.addVertexWithUV(nx + s.side[0] * wide, ny + s.side[1] * wide, nz + s.side[2] * wide, b, nv);
				t.addVertexWithUV(nx - s.side[0] * wide, ny - s.side[1] * wide, nz - s.side[2] * wide, a, nv);
			}
			x = nx;
			y = ny;
			z = nz;
			tv = nv;
		}
	}

	/** Molten ground, round, with a shore that glows into nothing. False while there are no films. */
	static boolean melt(Tessellator t, double x, double y, double z, double r, float[][] ink, double alpha, long seed){
		if (!FireSheet.ready()) return false;
		double now = GuardianDraw.now(), u = GuardianShapes.hash(seed, 1, 1), size = 0.16D;
		FireSheet.begin();
		// burnt black around and under it
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		t.startDrawing(GL11.GL_TRIANGLE_FAN);
		t.setColorRGBA_F(0, 0, 0, (float)(0.8D * alpha));
		t.addVertex(x, y, z);
		for (int i = 0; i <= 32; i++){
			double a = Math.PI * 2 * i / 32;
			t.setColorRGBA_F(0, 0, 0, 0);
			t.addVertex(x + Math.cos(a) * r * 1.5D, y, z - Math.sin(a) * r * 1.5D);
		}
		t.draw();
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		FireSheet.use(FireSheet.SKIN, hue(ink));
		for (int layer = 0; layer < 2; layer++){
			if (layer == 1) FireSheet.shine();
			double[] rings = {0, 0.55D, 0.85D, 1.12D}, shown = {1, 0.95D, 0.55D, 0};
			double du = u + now * (layer == 0 ? 0.012D : -0.019D), dv = u * 3 + now * (layer == 0 ? 0.008D : 0.015D), h = y + 0.012D + 0.01D * layer;
			for (int q = 1; q < rings.length; q++){
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int i = 0; i <= 32; i++){
					double a = Math.PI * 2 * i / 32, w = r * (1 + 0.13D * Math.sin(a * 3 + seed % 7) + 0.08D * Math.sin(a * 7 + seed % 5 + now * 0.4D));
					for (int j = q - 1; j <= q; j++){
						double px = Math.cos(a) * w * rings[j], pz = -Math.sin(a) * w * rings[j];
						FireSheet.much(t, shown[j] * alpha * (layer == 0 ? 1 : 0.35D));
						t.addVertexWithUV(x + px, h, z + pz, px * size + du, pz * size + dv);
					}
				}
				t.draw();
			}
		}
		FireSheet.end();
		return true;
	}

	/** The face of a star, seen from the camera at 0. False while there are no films. */
	static boolean globe(Tessellator t, double[] c, double r, float[][] ink, double age){
		if (!FireSheet.ready()) return false;
		double[][] v = GuardianDraw.view();
		FireSheet.begin();
		int rings = 7, n = 40;
		for (int layer = 0; layer < 3; layer++){
			// the white star has grains of a redder fire, or nothing would be seen of its face
			FireSheet.use(FireSheet.SKIN, layer == 0 && hue(ink) == 2 ? 0 : hue(ink));
			if (layer == 1) FireSheet.shine();
			double turn = age * (layer == 0 ? 0.05D : layer == 1 ? -0.09D : 0.16D), size = layer == 2 ? 0.55D : 0.36D;
			for (int q = 1; q <= rings; q++){
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int i = 0; i <= n; i++) for (int j = q - 1; j <= q; j++){
					// it is a ball: what is near its rim is seen from the side
					double a = Math.PI * 2 * i / n, k = j / (double)rings, off = Math.sin(k * Math.PI / 2), far = Math.asin(Math.min(1, off)), x = Math.cos(a), y = Math.sin(a);
					double rim = j == rings ? (layer == 0 ? 0.65D : 0) : 1;
					FireSheet.much(t, layer == 0 ? rim : (layer == 1 ? 0.75D : 0.45D) * (hue(ink) == 2 ? 0.28D : 1) * rim * (1 - 0.6D * k * k));
					t.addVertexWithUV(c[0] + (v[0][0] * x + v[1][0] * y) * off * r, c[1] + (v[0][1] * x + v[1][1] * y) * off * r, c[2] + (v[0][2] * x + v[1][2] * y) * off * r, x * far * size + turn, y * far * size + turn * 0.6D);
				}
				t.draw();
			}
		}
		FireSheet.end();
		return true;
	}

	/** Torn matter that turns around a star: u and w are the plane, inner and outer how far, front which half. */
	static boolean orbit(Tessellator t, double[] c, double[] u, double[] w, double inner, double outer, float[][] ink, double age, double alpha, boolean front){
		if (!FireSheet.ready()) return false;
		double[] away = GuardianShapes.unit(c);
		FireSheet.begin();
		FireSheet.use(FireSheet.SKIN, hue(ink));
		int n = 72, rings = 8;
		for (int layer = 0; layer < 2; layer++){
			if (layer == 1) FireSheet.shine();
			t.startDrawingQuads();
			for (int q = 0; q < rings; q++) for (int i = 0; i < n; i++){
				double mid = Math.PI * 2 * (i + 0.5D) / n;
				if ((u[0] * Math.cos(mid) + w[0] * Math.sin(mid)) * away[0] + w[1] * Math.sin(mid) * away[1] + (u[2] * Math.cos(mid) + w[2] * Math.sin(mid)) * away[2] < 0 != front) continue;
				for (int j = 0; j < 4; j++){
					// long streaks around it, the inner ones faster
					double a = Math.PI * 2 * (i + (j == 1 || j == 2 ? 1 : 0)) / n, k = (q + (j < 2 ? 0 : 1)) / (double)rings, far = inner + (outer - inner) * k, x = Math.cos(a) * far, y = Math.sin(a) * far, dim = Math.min(1, k * 6) * Math.pow(1 - k, 1.3D);
					FireSheet.much(t, dim * alpha * (layer == 0 ? 1 : 0.6D));
					t.addVertexWithUV(c[0] + u[0] * x + w[0] * y, c[1] + w[1] * y, c[2] + u[2] * x + w[2] * y, a / (Math.PI * 2) * 2 - age * (0.55D + 0.12D * layer), k * (1.1D + 0.4D * layer) + layer * 0.37D);
				}
			}
			t.draw();
		}
		FireSheet.end();
		return true;
	}

	/** How wide a tongue is at each step from its foot to its tip: a drop, narrow where it grows from. */
	private static final double[] DROP = {0.42D, 0.90D, 1.0D, 0.82D, 0.54D, 0.26D, 0};

	/** One tongue: a drop that leans and swings, the more the higher. The hotter ones sit low inside of it. */
	private static void tongue(Tessellator t, Shape s, int layer){
		double half = s.half * WIDE[layer], tall = s.tall * TALL[layer], low = s.tall * 0.025D * layer, swing = Math.min(s.half * 0.55D, s.tall * 0.09D) * Math.sin(s.bend * 9 + s.tall);
		double x = 0, y = 0, z = 0, was = 0;
		for (int i = 0; i < DROP.length; i++){
			double k = i / (DROP.length - 1.0D), q = (low + (tall - low) * k) / s.tall, b = s.bend * q * q + swing * Math.sin(q * 5.2D), w = half * DROP[i];
			double nx = s.foot[0] + s.up[0] * s.tall * q + s.side[0] * b, ny = s.foot[1] + s.up[1] * s.tall * q + s.side[1] * b, nz = s.foot[2] + s.up[2] * s.tall * q + s.side[2] * b;
			if (i > 0){
				t.addVertex(x - s.side[0] * was, y - s.side[1] * was, z - s.side[2] * was);
				t.addVertex(x + s.side[0] * was, y + s.side[1] * was, z + s.side[2] * was);
				t.addVertex(nx + s.side[0] * w, ny + s.side[1] * w, nz + s.side[2] * w);
				t.addVertex(nx - s.side[0] * w, ny - s.side[1] * w, nz - s.side[2] * w);
			}
			x = nx;
			y = ny;
			z = nz;
			was = w;
		}
	}

	/** A burning seam in the ground, with torn edges that crawl. Each point: x, y, z from the camera, half its width, and a number of its own. */
	static void seam(Tessellator t, List<double[]> points, float[][] ink, double alpha){
		int n = points.size();
		if (n < 2 || alpha <= 0.01D) return;
		if (FireSheet.ready()){
			glow(t, points, ink, alpha);
			return;
		}
		long f = frame() / 2;
		for (int layer = 0; layer < 4; layer++){
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			GuardianDraw.colour(t, ink[layer], 0, alpha);
			for (int i = 0; i < n; i++){
				double[] p = points.get(i), a = points.get(Math.max(0, i - 1)), b = points.get(Math.min(n - 1, i + 1));
				double dx = b[0] - a[0], dz = b[2] - a[2], d = Math.max(1.0E-4D, Math.hypot(dx, dz)), w = p[3] * WIDE[layer] * (i == 0 || i == n - 1 ? 0.1D : 1);
				long own = (long)p[4];
				double left = w * (0.45D + 0.75D * GuardianShapes.hash(own, 1, 1) + 0.25D * GuardianShapes.hash(f, (int)own, 2)), right = w * (0.45D + 0.75D * GuardianShapes.hash(own, 2, 1) + 0.25D * GuardianShapes.hash(f, (int)own, 3));
				t.addVertex(p[0] - dz / d * left, p[1] + 0.03D + 0.004D * layer, p[2] + dx / d * left);
				t.addVertex(p[0] + dz / d * right, p[1] + 0.03D + 0.004D * layer, p[2] - dx / d * right);
			}
			t.draw();
		}
	}

	private static void glow(Tessellator t, List<double[]> points, float[][] ink, double alpha){
		int n = points.size();
		double now = GuardianDraw.now();
		FireSheet.begin();
		FireSheet.use(FireSheet.SKIN, hue(ink));
		for (int layer = -1; layer < 2; layer++){
			if (layer == -1) GL11.glDisable(GL11.GL_TEXTURE_2D);
			if (layer == 0) GL11.glEnable(GL11.GL_TEXTURE_2D);
			if (layer == 1) FireSheet.shine();
			// from one edge, that is nothing, over the middle to the other
			for (int s = -1; s <= 1; s += 2){
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				double along = 0;
				for (int i = 0; i < n; i++){
					double[] p = points.get(i), a = points.get(Math.max(0, i - 1)), b = points.get(Math.min(n - 1, i + 1));
					double dx = b[0] - a[0], dz = b[2] - a[2], d = Math.max(1.0E-4D, Math.hypot(dx, dz));
					if (i > 0) along += Math.hypot(p[0] - a[0], p[2] - a[2]);
					long own = (long)p[4];
					double wide = p[3] * (layer < 0 ? 1.7D : layer == 0 ? 1.15D : 0.55D) * (0.7D + 0.6D * GuardianShapes.hash(own, s + 2, 1)), wander = p[3] * 0.35D * (GuardianShapes.hash(own, 7, 1) - 0.5D), end = i == 0 || i == n - 1 ? 0 : 1, y = p[1] + 0.03D + 0.008D * (layer + 1), u = own * 0.045D, v = GuardianShapes.hash(3, 1, 1) + now * 0.02D * (layer + 1);
					if (layer < 0) t.setColorRGBA_F(0, 0, 0, (float)(0.75D * alpha * end));
					else FireSheet.much(t, alpha * end * (layer == 0 ? 1 : 0.9D));
					t.addVertexWithUV(p[0] - dz / d * wander, y, p[2] + dx / d * wander, u, v);
					if (layer < 0) t.setColorRGBA_F(0, 0, 0, 0);
					else FireSheet.much(t, 0);
					t.addVertexWithUV(p[0] - dz / d * (wander + wide * s), y, p[2] + dx / d * (wander + wide * s), u, v + 0.18D * s);
				}
				t.draw();
			}
		}
		FireSheet.end();
	}

	private static final int ROUNDS = 20;

	/** A puff: round lobes around a heart, as a cloud of fire is drawn, that roll slowly. */
	private static void round(Tessellator t, double[][] v, Shape s, double r, long frame, int layer){
		int lobes = 5 + (int)Math.abs(s.seed % 3);
		double roll = s.seed % 7 + (s.seed % 2 == 0 ? 1 : -1) * frame * 0.09D, lift = s.half * 0.05D * layer;
		double[][] p = new double[ROUNDS][];
		for (int i = 0; i < ROUNDS; i++){
			double a = Math.PI * 2 * i / ROUNDS, lobe = Math.abs(Math.sin((a + roll) * lobes / 2.0D)), q = r * (0.80D + 0.24D * lobe + 0.10D * Math.sin(a * 2 + s.seed)), c = Math.cos(a) * q, d = Math.sin(a) * q + lift;
			p[i] = new double[]{s.foot[0] + v[0][0] * c + v[1][0] * d, s.foot[1] + v[0][1] * c + v[1][1] * d, s.foot[2] + v[0][2] * c + v[1][2] * d};
		}
		for (int i = 1; i <= ROUNDS / 2; i++) for (int q : new int[]{i - 1, i, ROUNDS - i, ROUNDS + 1 - i}) t.addVertex(p[q % ROUNDS][0], p[q % ROUNDS][1], p[q % ROUNDS][2]);
	}

	/** A crescent in any plane: a and b are two unit directions across each other, from one angle to another, thickest in its middle. */
	static void crescent(Tessellator t, double x, double y, double z, double[] a, double[] b, double from, double to, double radius, double thick, float[][] ink, double alpha){
		if (alpha <= 0.01D || to <= from) return;
		if (FireSheet.ready()){
			// fire that something fast tears out of the air: hottest at its outer edge, in shreds behind it
			double now = GuardianDraw.now(), own = GuardianShapes.hash((long)(radius * 97), 1, 1);
			double[] at = {0.10D, -0.10D, -0.45D, -1.35D}, shown = {0, 1, 0.75D, 0};
			FireSheet.begin();
			int n = 30, hue = hue(ink);
			for (int layer = 0; layer < 3; layer++){
				FireSheet.use(FireSheet.SKIN, layer == 0 && hue == 2 ? 0 : hue);
				if (layer == 1) FireSheet.shine();
				for (int q = 1; q < at.length; q++){
					t.startDrawing(GL11.GL_TRIANGLE_STRIP);
					for (int i = 0; i <= n; i++) for (int j = q - 1; j <= q; j++){
						double k = i / (double)n, a1 = from + (to - from) * k, w = thick * Math.sin(Math.PI * Math.pow(k, 0.7D)), torn = j == 3 ? 0.55D + 0.9D * GuardianShapes.hash(i, 3, (int)(radius * 31)) : 1, far = radius + at[j] * w * torn * (layer == 2 ? 0.4D : 1), c = Math.cos(a1), s = Math.sin(a1);
						FireSheet.much(t, shown[j] * alpha * Math.min(1, 6 * Math.min(k, 1 - k)) * (layer == 0 ? 0.9D : (layer == 2 ? 1 : 0.9D) * (hue == 2 ? 0.45D : 1)));
						t.addVertexWithUV(x + (a[0] * c + b[0] * s) * far, y + (a[1] * c + b[1] * s) * far, z + (a[2] * c + b[2] * s) * far, k * 0.55D + own + now * (0.35D + 0.2D * layer), -at[j] * 0.55D + own * 3 + layer * 0.31D);
					}
					t.draw();
				}
			}
			FireSheet.end();
			return;
		}
		for (int layer = 0; layer < 4; layer++){
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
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

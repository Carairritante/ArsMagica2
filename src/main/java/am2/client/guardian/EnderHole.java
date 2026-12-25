package am2.client.guardian;

import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;

/**
 * The picture of a black hole: a ball nothing comes out of, the disc of what it is swallowing, that same disc seen again
 * over and under the ball because light bends around it, and a thin white ring. The disc is painted in strokes of a brush, over
 * strokes of ink. Everything is given from the camera, and s is how large the ball is.
 */
final class EnderHole {
	private static final float[] INK = {0.02F, 0.00F, 0.05F}, HOT = {1.0F, 0.93F, 0.86F};
	/** Where the disc begins and ends, in sizes of the ball. */
	private static final double IN = 1.30D, OUT = 3.8D;
	private static final int ROUND = 96;
	private static final double TILT = 15.0D;

	private EnderHole(){}

	private static long frame(){
		return (long)Math.floor(GuardianDraw.now() * 12.0D);
	}

	/** A point of the disc. It leans, and the way it leans goes slowly around. */
	private static double[] point(double angle, double r, double age){
		double lean = Math.toRadians(TILT + 5 * Math.sin(age * 0.7D)), way = age * 0.12D, a = Math.cos(angle) * r, b = Math.sin(angle) * r, x = a * Math.cos(lean), y = a * Math.sin(lean);
		return new double[]{x * Math.cos(way) - b * Math.sin(way), y, x * Math.sin(way) + b * Math.cos(way)};
	}

	/** Whether the ball stands before this point of the disc. */
	private static boolean behind(double x, double y, double z, double[] p, double s){
		double far = Math.sqrt(x * x + y * y + z * z), dx = x / far, dy = y / far, dz = z / far, along = p[0] * dx + p[1] * dy + p[2] * dz;
		if (along <= 0) return false;
		double px = x + p[0], py = y + p[1], pz = z + p[2], length = Math.sqrt(px * px + py * py + pz * pz), k = far / Math.max(0.01D, px * dx + py * dy + pz * dz);
		double ox = px * k - x, oy = py * k - y, oz = pz * k - z;
		return length > 0 && ox * ox + oy * oy + oz * oz < s * s * 1.02D;
	}

	/** How bright the disc is here: what comes towards one is brighter. */
	private static double beam(double[] p, double toward){
		return 0.72D + 0.28D * Math.cos(Math.atan2(p[2], p[0]) - toward);
	}

	/** The colour of the disc: white hot at the inside, then of the boss, then deep. */
	private static float[] heat(double r, float[] tint, double white){
		double k = (r - IN) / (OUT - IN);
		return GuardianDraw.mix(HOT, tint, GuardianShapes.clamp(k * 3.0D - 1.6D * white));
	}

	/** The disc itself, smooth from its bright inside to nothing. The part the ball stands before is left out. */
	private static void disc(Tessellator t, double x, double y, double z, double s, double age, float[] tint, boolean ink, double white, double alpha){
		double toward = Math.atan2(-x, z);
		int rings = 7;
		t.startDrawingQuads();
		for (int e = 0; e < rings; e++){
			double k0 = e / (double)rings, k1 = (e + 1.0D) / rings, r0 = IN + (OUT - IN) * k0 * k0, r1 = IN + (OUT - IN) * k1 * k1;
			for (int i = 0; i < ROUND; i++){
				double a0 = Math.PI * 2 * i / ROUND, a1 = Math.PI * 2 * (i + 1) / ROUND;
				if (behind(x, y, z, point((a0 + a1) / 2, s * (r0 + r1) / 2, age), s)) continue;
				double[][] c = {{a0, r0, k0}, {a1, r0, k0}, {a1, r1, k1}, {a0, r1, k1}};
				for (double[] o : c){
					double[] p = point(o[0], s * o[1], age);
					GuardianDraw.colour(t, ink ? INK : heat(o[1], tint, white), ink ? 0 : 0.5D * white, alpha * (1 - o[2]) * (ink ? 1 : beam(p, toward)));
					t.addVertex(x + p[0], y + p[1], z + p[2]);
				}
			}
		}
		t.draw();
	}

	/** Strokes of a brush along the disc, thin at both ends, the inner ones the fastest. */
	private static void strokes(Tessellator t, double x, double y, double z, double s, double age, float[] tint, boolean ink, double white, int count){
		double toward = Math.atan2(-x, z);
		t.startDrawingQuads();
		for (int i = 0; i < count; i++){
			int own = ink ? 700 + i : i;
			double k = Math.pow((i + GuardianShapes.hash(own, 1, 21)) / count, 1.25D), r = IN + 0.03D + (OUT - IN) * 0.92D * k, turn = GuardianShapes.hash(own, 2, 21) * Math.PI * 2 + age * 8.0D / Math.pow(r, 1.5D);
			double length = 0.7D + 1.7D * GuardianShapes.hash(own, 3, 21), half = (0.025D + 0.075D * GuardianShapes.hash(own, 4, 21)) * (0.7D + k), drift = 0.16D * k + 0.03D;
			float[] c = ink ? INK : heat(r - 0.25D, tint, white);
			int parts = 14;
			for (int j = 0; j < parts; j++){
				double[][] q = new double[4][];
				double bright = 1;
				for (int e = 0; e < 2; e++){
					double f = (j + e) / (double)parts, a = turn + length * f, wide = half * Math.pow(Math.sin(Math.PI * Math.pow(f, 1.6D)), 0.8D), at = r + drift * (1 - f);
					if (wide != wide) wide = 0;
					q[e == 0 ? 0 : 3] = point(a, s * (at - wide), age);
					q[e == 0 ? 1 : 2] = point(a, s * (at + wide), age);
				}
				if (behind(x, y, z, q[0], s)) continue;
				if (!ink) bright = beam(q[0], toward);
				GuardianDraw.colour(t, c, ink ? 0 : 0.35D * (1 - k) + 0.5D * white, ink ? 0.7D : bright * (0.95D - 0.35D * k));
				for (double[] p : q) t.addVertex(x + p[0], y + p[1], z + p[2]);
			}
		}
		t.draw();
	}

	/** The far side of the disc, that light brings over the ball and under it: the same strokes, bent into a ring. */
	private static void bent(Tessellator t, double[][] v, double x, double y, double z, double s, double age, float[] tint, double white){
		t.startDrawingQuads();
		int count = 20, parts = 16;
		for (int i = 0; i < count; i++){
			double k = i / (double)count, r = 1.07D + 0.44D * k, turn = GuardianShapes.hash(i, 5, 22) * Math.PI * 2 - age * (3.2D - 1.6D * k), length = 0.9D + 1.6D * GuardianShapes.hash(i, 6, 22), half = 0.014D + 0.030D * GuardianShapes.hash(i, 7, 22);
			float[] c = GuardianDraw.mix(HOT, tint, GuardianShapes.clamp(0.1D + 1.5D * k - white));
			for (int j = 0; j < parts; j++){
				double[][] q = new double[4][];
				double up = 0;
				for (int e = 0; e < 2; e++){
					double f = (j + e) / (double)parts, w = turn - length * f, wide = half * Math.sin(Math.PI * Math.min(1, f));
					up = Math.abs(Math.sin(w));
					double swell = 1 + 0.10D * up * k;
					for (int o = 0; o < 2; o++){
						double at = s * swell * (r + (o == 0 ? -wide : wide)), a = Math.cos(w) * at, b = Math.sin(w) * at;
						q[e == 0 ? o : 3 - o] = new double[]{x + v[0][0] * a + v[1][0] * b, y + v[0][1] * a + v[1][1] * b, z + v[0][2] * a + v[1][2] * b};
					}
				}
				GuardianDraw.colour(t, c, 0.25D * (1 - k) + 0.5D * white, (0.25D + 0.75D * up) * (1 - 0.4D * k));
				for (double[] p : q) t.addVertex(p[0], p[1], p[2]);
			}
		}
		t.draw();
	}

	/** A ring that faces whoever looks. */
	private static void ring(Tessellator t, double[][] v, double x, double y, double z, double in, double out, double rough, float[] c, double white, double alphaIn, double alphaOut){
		t.startDrawing(GL11.GL_TRIANGLE_STRIP);
		for (int i = 0; i <= 72; i++){
			double w = Math.PI * 2 * i / 72, a = Math.cos(w), b = Math.sin(w), k = 1 + rough * (GuardianShapes.hash(frame(), i % 72, 6) - 0.5D);
			for (int e = 0; e < 2; e++){
				double r = (e == 0 ? in : out * k);
				GuardianDraw.colour(t, c, white, e == 0 ? alphaIn : alphaOut);
				t.addVertex(x + (v[0][0] * a + v[1][0] * b) * r, y + (v[0][1] * a + v[1][1] * b) * r, z + (v[0][2] * a + v[1][2] * b) * r);
			}
		}
		t.draw();
	}

	/** What is dark of it: strokes of ink that point at it, the ink under the disc, and the ball. */
	static void dark(Tessellator t, double x, double y, double z, double s, double age, float[] tint, double white){
		double[][] v = GuardianDraw.view();
		long slow = frame() / 2;
		ring(t, v, x, y, z, s * 0.9D, s * 3.1D, 0, INK, 0, 0.92D, 0);
		t.startDrawing(GL11.GL_TRIANGLES);
		for (int i = 0; i < 34; i++){
			double w = Math.PI * 2 * (i + 0.8D * GuardianShapes.hash(slow, i, 1)) / 34, in = s * (1.5D + 0.9D * GuardianShapes.hash(slow, i, 2)), out = in + s * (1.2D + 2.2D * GuardianShapes.hash(slow, i, 3)), half = 0.012D + 0.03D * GuardianShapes.hash(slow, i, 4);
			for (int e = 0; e < 3; e++){
				double r = e == 0 ? in : out, a = Math.cos(w + (e == 0 ? 0 : e == 1 ? half : -half)), b = Math.sin(w + (e == 0 ? 0 : e == 1 ? half : -half));
				GuardianDraw.colour(t, INK, 0, e == 0 ? 0.9D : 0.25D);
				t.addVertex(x + (v[0][0] * a + v[1][0] * b) * r, y + (v[0][1] * a + v[1][1] * b) * r, z + (v[0][2] * a + v[1][2] * b) * r);
			}
		}
		t.draw();
		// the ball, black to its edge
		t.startDrawing(GL11.GL_TRIANGLE_FAN);
		t.setColorRGBA_F(0, 0, 0, 1);
		t.addVertex(x, y, z);
		for (int i = 0; i <= 72; i++){
			double w = Math.PI * 2 * i / 72, a = Math.cos(w) * s, b = Math.sin(w) * s;
			t.addVertex(x + v[0][0] * a + v[1][0] * b, y + v[0][1] * a + v[1][1] * b, z + v[0][2] * a + v[1][2] * b);
		}
		t.draw();
		disc(t, x, y, z, s, age, tint, true, 0, 0.95D * (1 - white));
		strokes(t, x, y, z, s, age, tint, true, 0, 26);
	}

	/** What shines of it. A great one also throws a blade of light up and down, and it sparks. */
	static void light(Tessellator t, double[][] v, double x, double y, double z, double s, double age, float[] tint, boolean great, double white){
		double beat = 0.92D + 0.08D * Math.sin(age * 17);
		// the glow, then the far side of the disc bent over the ball and under it
		ring(t, v, x, y, z, s * 1.0D, s * 2.3D, 0, tint, 0.1D, 0.55D * beat, 0);
		ring(t, v, x, y, z, s * 1.02D, s * 1.62D, 0, GuardianDraw.mix(HOT, tint, 0.6D), 0, 0.75D, 0);
		bent(t, v, x, y, z, s, age, tint, white);
		ring(t, v, x, y, z, s * 0.985D, s * (1.05D + 0.06D * white), 0.02D, HOT, 1, 1, 0.85D);
		disc(t, x, y, z, s, age, tint, false, white, 0.85D);
		strokes(t, x, y, z, s, age, tint, false, white, 54);
		t.startDrawingQuads();
		// the flare a lens would give it
		double wide = s * (4.6D + 0.5D * Math.sin(age * 5) + 5 * white);
		double[] left = {x - v[0][0] * wide, y - v[0][1] * wide, z - v[0][2] * wide}, right = {x + v[0][0] * wide, y + v[0][1] * wide, z + v[0][2] * wide}, l = {x - v[0][0] * s, y - v[0][1] * s, z - v[0][2] * s}, r = {x + v[0][0] * s, y + v[0][1] * s, z + v[0][2] * s};
		GuardianDraw.colour(t, tint, 0.55D, 0.8D);
		GuardianDraw.line(t, l, left, s * 0.055D, 0);
		GuardianDraw.line(t, r, right, s * 0.055D, 0);
		if (great){
			double[] axis = GuardianShapes.unit(GuardianShapes.cross(point(Math.PI / 2, 1, age), point(0, 1, age)));
			for (int side = -1; side <= 1; side += 2) for (int layer = 0; layer < 2; layer++){
				double far = s * (4.2D + 0.4D * GuardianShapes.hash(frame(), side, 2)), half = s * (layer == 0 ? 0.24D : 0.08D);
				double[] a = {x + axis[0] * s * side, y + axis[1] * s * side, z + axis[2] * s * side}, b = {x + axis[0] * far * side, y + axis[1] * far * side, z + axis[2] * far * side};
				GuardianDraw.beam(t, a, b, half, 0, layer == 0 ? tint : HOT, layer == 0 ? 0.1D : 0.8D, layer == 0 ? 0.6D : 0.9D);
			}
		}
		t.draw();
		sparks(t, v, x, y, z, s, tint, great ? 7 : 4);
	}

	/** Broken lines of light that jump from its edge, new ones every other drawing. */
	private static void sparks(Tessellator t, double[][] v, double x, double y, double z, double s, float[] tint, int count){
		long f = frame() / 2;
		for (int layer = 0; layer < 2; layer++){
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, layer == 0 ? 0.1D : 0.9D, layer == 0 ? 0.45D : 0.95D);
			for (int i = 0; i < count; i++){
				double w = GuardianShapes.hash(f, i, 11) * Math.PI * 2, far = 1.05D;
				double[] before = null;
				for (int j = 0; j < 7; j++){
					double a = Math.cos(w) * far * s, b = Math.sin(w) * far * s, thin = 1 - j / 6.5D;
					double[] p = {x + v[0][0] * a + v[1][0] * b, y + v[0][1] * a + v[1][1] * b, z + v[0][2] * a + v[1][2] * b};
					if (before != null) GuardianDraw.line(t, before, p, s * (layer == 0 ? 0.05D : 0.016D) * (thin + 0.15D), s * (layer == 0 ? 0.05D : 0.016D) * thin);
					before = p;
					w += (GuardianShapes.hash(f, i * 9 + j, 12) - 0.5D) * 0.42D;
					far += 0.10D + 0.26D * GuardianShapes.hash(f, i * 9 + j, 13);
				}
			}
			t.draw();
		}
	}

	/** Half a ball of light that grows over the ground, in panes, some of them brighter. */
	static void dome(Tessellator t, double x, double y, double z, double r, float[] tint, double alpha, long frame){
		if (alpha <= 0 || r < 0.1D) return;
		int around = 40, up = 9;
		t.startDrawingQuads();
		for (int i = 0; i < up; i++) for (int j = 0; j < around; j++){
			double e0 = Math.PI / 2 * i / up, e1 = Math.PI / 2 * (i + 1) / up, a0 = Math.PI * 2 * j / around, a1 = Math.PI * 2 * (j + 1) / around, h = GuardianShapes.hash(frame, i * 41 + j, 3);
			GuardianDraw.colour(t, tint, h > 0.8D ? 0.8D : 0.25D, alpha * (h > 0.8D ? 0.55D : 0.20D));
			double[][] c = {{e0, a0}, {e0, a1}, {e1, a1}, {e1, a0}};
			for (double[] p : c) t.addVertex(x + Math.cos(p[0]) * Math.cos(p[1]) * r, y + Math.sin(p[0]) * r, z + Math.cos(p[0]) * Math.sin(p[1]) * r);
		}
		t.draw();
	}
}

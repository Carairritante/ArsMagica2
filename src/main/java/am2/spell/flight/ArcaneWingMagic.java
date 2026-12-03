package am2.spell.flight;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Magic drawn by code around the arcane wing (port of {@code magia} in
 * Prototipos/AsasArcanas/previa_modelo.py): light feathers behind the blades, an energy arc along
 * the joints, floating runes, stars falling from the tips, the tip glow and trail, and the sigil on
 * the back. Everything is in model pixels (as the .bbmodel); every piece is additive. Plain
 * arithmetic, no OpenGL: {@link WingClient} draws the quads.
 */
public final class ArcaneWingMagic {
	public static final float[] PURPLE = {214 / 255f, 51 / 255f, 1f};
	public static final float[] PALE = {246 / 255f, 205 / 255f, 1f};
	public static final float[] GLOW = {190 / 255f, 70 / 255f, 1f};
	private static final double[] SHOULDER = {1.8, 20.8, 3.4};
	private static final double[][] JOINTS_RIGHT = {{1.8, 20.8, 3.4}, {8.136, 27.136, 4.28}, {16.496, 30.216, 5.16}, {23.536, 27.576, 5.864}};

	/** name, type, index, segment, length, width, pivot x (right side), pivot y, pivot z. */
	private static final Object[][] BLADES = {
			{"p0", "p", 0, 2, 13.728, 3.872, 17.7632, 29.5408, 5.10672},
			{"p1", "p", 1, 2, 14.96, 3.784, 19.4528, 28.9072, 5.73568},
			{"p2", "p", 2, 2, 15.312, 3.608, 21.1424, 28.2736, 5.44464},
			{"p3", "p", 3, 2, 14.08, 3.256, 22.5504, 27.7456, 6.04544},
			{"p4", "p", 4, 2, 11.616, 2.728, 23.536, 27.376, 5.684},
			{"s0", "s", 0, 0, 7.392, 3.872, 4.20768, 23.00768, 3.3044},
			{"s1", "s", 1, 0, 8.624, 4.048, 6.2352, 25.0352, 4.046},
			{"s2", "s", 2, 0, 9.68, 4.048, 8.136, 26.936, 3.85},
			{"s3", "s", 3, 1, 10.56, 4.048, 10.644, 27.86, 4.574},
			{"s4", "s", 4, 1, 11.088, 4.048, 12.8176, 28.6608, 4.3428},
			{"s5", "s", 5, 1, 11.616, 4.048, 14.824, 29.4, 5.014},
			{"s6", "s", 6, 1, 12.32, 3.96, 16.496, 30.016, 4.73},
	};

	/** One additive quad: texture name, 4 corners (x y z each) and 4 colours (r g b a each). */
	public static final class Quad {
		public final String texture;
		/** Mixed by alpha (drawn first) instead of added. */
		public boolean blend;
		public final double[] corners = new double[12];
		public final float[] colors = new float[16];

		Quad(String texture){ this.texture = texture; }
	}

	/** Bone matrices of the same wing at another moment (for the tip trail). */
	public interface PastPose {
		Map<String, double[]> at(double t);
	}

	private ArcaneWingMagic() {}

	/** How present the magic is: grows with {@code surgir}, fades with {@code sumir}. */
	public static double presence(String anim, double animTime){
		if ("surgir".equals(anim)) return ArcaneWingPose.smooth(animTime / 1.6D);
		if ("sumir".equals(anim)) return 1.0D - ArcaneWingPose.smooth((animTime - 0.2D) / 1.1D);
		return 1.0D;
	}

	/** Pseudo random in [0, 1), same as {@code acaso} in asas.py. */
	public static double chance(int i, int k){
		double v = Math.sin(i * 12.9898D + k * 78.233D) * 43758.5453D;
		double frac = v - (long)v;
		return ((frac % 1.0D) + 1.0D) % 1.0D;
	}

	private static double[] joint(int k, int side){
		double[] j = JOINTS_RIGHT[k];
		return new double[]{j[0] * side, j[1], j[2]};
	}

	private static Object[] blade(String name){
		for (Object[] b : BLADES) if (b[0].equals(name)) return b;
		return null;
	}

	private static double[] point(double[] m, double x, double y, double z){
		return new double[]{m[0] * x + m[1] * y + m[2] * z + m[3], m[4] * x + m[5] * y + m[6] * z + m[7], m[8] * x + m[9] * y + m[10] * z + m[11]};
	}

	private static double[] add(double[] a, double[] b){ return new double[]{a[0] + b[0], a[1] + b[1], a[2] + b[2]}; }
	private static double[] sub(double[] a, double[] b){ return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
	private static double[] scale(double[] a, double s){ return new double[]{a[0] * s, a[1] * s, a[2] * s}; }

	private static double[] cross(double[] a, double[] b){
		return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
	}

	private static float[] mix(float[] a, float[] b, double f){
		return new float[]{(float)(a[0] + (b[0] - a[0]) * f), (float)(a[1] + (b[1] - a[1]) * f), (float)(a[2] + (b[2] - a[2]) * f)};
	}

	private static Quad quad(List<Quad> out, String tex, double[] a, double[] b, double[] c, double[] d,
			float[] ca, float[] cb, float[] cc, float[] cd, double alpha){
		Quad q = new Quad(tex);
		double[][] pts = {a, b, c, d};
		float[][] cols = {ca, cb, cc, cd};
		for (int i = 0; i < 4; i++){
			System.arraycopy(pts[i], 0, q.corners, i * 3, 3);
			q.colors[i * 4] = cols[i][0];
			q.colors[i * 4 + 1] = cols[i][1];
			q.colors[i * 4 + 2] = cols[i][2];
			q.colors[i * 4 + 3] = (float)Math.max(0, Math.min(1, alpha));
		}
		out.add(q);
		return q;
	}

	/** Camera-facing square of half size {@code half} (same as {@code _quadro_de_frente}). */
	private static void billboard(List<Quad> out, String tex, double[] p, double half, double[] right, double[] up, float[] color, double alpha){
		double[] a = scale(right, half), b = scale(up, half);
		quad(out, tex, add(sub(p, a), b), add(add(p, a), b), sub(add(p, a), b), sub(sub(p, a), b), color, color, color, color, alpha);
	}

	/**
	 * Builds the pieces for one wing.
	 *
	 * @param right camera right, in model space (unit)
	 * @param up camera up, in model space (unit)
	 */
	public static List<Quad> build(double t, Map<String, double[]> bones, double[] right, double[] up, double presence,
			double glide, double fold, String anim, double animTime, PastPose past){
		List<Quad> out = new ArrayList<Quad>();
		double p = t * Math.PI * 2 / ArcaneWingPose.PERIOD;
		double open = 1 - fold;
		double[] forward = cross(right, up);
		Map<String, double[]>[] trail = null;

		for (int side = 1; side >= -1; side -= 2){
			String s = side > 0 ? "d" : "e";
			// blades: a slightly larger light feather behind each one (not the coverts)
			for (Object[] b : BLADES){
				double[] m = bones.get("lamina_" + s + "_" + b[0]);
				if (m == null) continue;
				double x = (Double)b[6] * side, y = (Double)b[7], z = (Double)b[8];
				double w = (Double)b[5] * 0.95D, h = (Double)b[4] * 1.16D;
				int i = (Integer)b[2];
				double pulse = 0.75D + 0.25D * Math.sin(p - i * 0.7D);
				double alpha = ("p".equals(b[1]) ? 0.42D : 0.30D) * pulse * presence * ArcaneWingPose.lerp(0.35D, 1.0D, open);
				quad(out, "arcano_luz", point(m, x - w, y, z + 0.1), point(m, x + w, y, z + 0.1),
						point(m, x + w, y - h, z + 0.1), point(m, x - w, y - h, z + 0.1), PALE, PALE, PURPLE, PURPLE, alpha);
			}
			// energy arc along the joints
			List<double[]> chain = new ArrayList<double[]>();
			String[] arm = {"asa_" + s, "antebraco_" + s, "mao_" + s};
			for (int k = 0; k < 3; k++){
				double[] m = bones.get(arm[k]);
				if (m == null) break;
				double[] a = joint(k, side), bj = joint(k + 1, side);
				int n = k < 2 ? 5 : 6;
				for (int j = 0; j < n; j++){
					double f = j / 5.0D;
					chain.add(point(m, a[0] + (bj[0] - a[0]) * f, a[1] + (bj[1] - a[1]) * f + 1.35D, a[2] + (bj[2] - a[2]) * f + 0.9D));
				}
			}
			for (int k = 0; k < chain.size() - 1; k++){
				double[] a = chain.get(k), b = chain.get(k + 1);
				double[] lateral = cross(sub(b, a), forward);
				double len = Math.sqrt(lateral[0] * lateral[0] + lateral[1] * lateral[1] + lateral[2] * lateral[2]);
				if (len < 1e-6) continue;
				double[] m = scale(lateral, ArcaneWingPose.lerp(1.0D, 0.5D, k / (double)chain.size()) / len);
				double run = 0.65D + 0.35D * Math.sin(p * 2 - k * 0.9D);
				quad(out, "fio", add(a, m), sub(a, m), sub(b, m), add(b, m), PALE, PALE, PALE, PALE,
						0.80D * run * presence * ArcaneWingPose.lerp(0.4D, 1.0D, open));
			}
			// runes floating over the frame
			if (!chain.isEmpty()){
				double[] fs = {0.28, 0.52, 0.76, 0.98};
				for (int i = 0; i < 4; i++){
					double[] base = chain.get(Math.min(chain.size() - 1, (int)(fs[i] * (chain.size() - 1))));
					double high = 4.0D + 0.7D * Math.sin(p + i * 1.6D + (side < 0 ? 0.8D : 0));
					double[] pos = add(base, new double[]{0, high, 0.6});
					double show = ArcaneWingPose.smooth((presence - 0.45D - 0.35D * fs[i]) / 0.2D) * open;
					if (show > 0.02D)
						billboard(out, "runa" + (i * 2 + (side > 0 ? 1 : 0)), pos, 1.75D - 0.18D * i, right, up,
								mix(PALE, PURPLE, 0.55D), show * (0.8D + 0.2D * Math.sin(p * 2 + i * 2.2D)));
				}
			}
			// stars falling from the tips
			for (int i = 0; i < 9; i++){
				int k = i + (side > 0 ? 0 : 90);
				String name = chance(k, 2) < 0.65D ? "p" + (int)(chance(k, 3) * 5) : "s" + (int)(chance(k, 3) * 7);
				double[] m = bones.get("lamina_" + s + "_" + name);
				Object[] b = blade(name);
				if (m == null || b == null) continue;
				double life = (t / ArcaneWingPose.PERIOD + chance(k, 1)) % 1.0D;
				double[] pos = point(m, (Double)b[6] * side, (Double)b[7] - (Double)b[4] * (0.7D + 0.35D * chance(k, 4)), (Double)b[8] + 0.5D);
				pos = add(pos, new double[]{Math.sin(life * Math.PI * 2 + k) * 0.8D, -6.0D * life, life * (2.0D + 16.0D * glide)});
				billboard(out, "estrela", pos, 1.4D * Math.sin(Math.PI * life) * (0.6D + 0.6D * chance(k, 5)), right, up, PALE,
						Math.sin(Math.PI * life) * presence * ArcaneWingPose.lerp(0.3D, 1.0D, open));
			}
			// tip glow and trail
			double[] tipM = bones.get("lamina_" + s + "_p4");
			if (tipM != null){
				Object[] b = blade("p4");
				double x = (Double)b[6] * side, y = (Double)b[7] - (Double)b[4], z = (Double)b[8];
				billboard(out, "brilho", point(tipM, x, y, z), 4.5D, right, up, GLOW, 0.34D * presence * open);
				if (glide > 0.05D && past != null){
					if (trail == null){
						trail = new Map[15];
						for (int k = 0; k < 15; k++) trail[k] = past.at(t - k * 0.05D);
					}
					double[][] pts = new double[15][];
					for (int k = 0; k < 15; k++){
						double[] mk = trail[k].get("lamina_" + s + "_p4");
						if (mk == null) mk = tipM;
						pts[k] = add(point(mk, x, y, z), new double[]{0, 0, k * 2.6D * glide});
					}
					for (int k = 0; k < 14; k++){
						double wa = ArcaneWingPose.lerp(2.8D, 0.4D, k / 14.0D) / 2, wb = ArcaneWingPose.lerp(2.8D, 0.4D, (k + 1) / 14.0D) / 2;
						float[] ca = mix(PALE, PURPLE, k / 14.0D), cb = mix(PALE, PURPLE, (k + 1) / 14.0D);
						double alpha = ((1 - k / 14.0D) + (1 - (k + 1) / 14.0D)) / 2 * glide * presence;
						quad(out, "fio", add(pts[k], scale(up, wa)), sub(pts[k], scale(up, wa)), sub(pts[k + 1], scale(up, wb)),
								add(pts[k + 1], scale(up, wb)), ca, ca, cb, cb, alpha);
					}
				}
			}
		}
		// sigil on the back
		disc(out, 5.6D, p / 6, 0.55D * presence * ArcaneWingPose.lerp(0.3D, 1.0D, open), 0);
		double flash = 0;
		if ("surgir".equals(anim) && animTime < 1.3D){
			double f = ArcaneWingPose.smooth(animTime / 1.3D);
			disc(out, ArcaneWingPose.lerp(3.0D, 24.0D, f), -animTime * 2.0D, Math.sin(Math.PI * Math.min(1.0D, animTime / 1.3D)), 0.5D);
			flash = animTime < 0.6D ? Math.sin(Math.PI * Math.min(1.0D, animTime / 0.6D)) : 0;
		}
		if ("sumir".equals(anim)){
			flash = Math.sin(Math.PI * ArcaneWingPose.smooth((animTime - 0.95D) / 0.5D));
			if (animTime > 0.9D){
				double f = ArcaneWingPose.smooth((animTime - 0.9D) / 0.55D);
				disc(out, ArcaneWingPose.lerp(6.0D, 15.0D, f), animTime * 3, (1 - f) * 0.8D, 0.5D);
			}
		}
		billboard(out, "brilho", new double[]{0, SHOULDER[1], 4.6}, 6.0D + 15.0D * flash, right, up, GLOW,
				0.26D * presence + 0.65D * flash);
		return out;
	}

	private static void disc(List<Quad> out, double radius, double turn, double alpha, double z){
		double c = Math.cos(turn), n = Math.sin(turn);
		double[] centre = {0, SHOULDER[1], 3.3};
		int[][] corners = {{-1, 1}, {1, 1}, {1, -1}, {-1, -1}};
		double[][] pts = new double[4][];
		for (int i = 0; i < 4; i++){
			int x = corners[i][0], y = corners[i][1];
			pts[i] = new double[]{centre[0] + (x * c - y * n) * radius, centre[1] + (x * n + y * c) * radius, centre[2] + z};
		}
		quad(out, "sigilo", pts[0], pts[1], pts[2], pts[3], PURPLE, PURPLE, PURPLE, PURPLE, alpha);
	}
}

package am2.spell.flight;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static am2.spell.flight.ArcaneWingMagic.chance;
import static am2.spell.flight.ArcaneWingPose.lerp;
import static am2.spell.flight.ArcaneWingPose.smooth;

/**
 * Magic drawn by code around the ice, nature, fire and air wings (ports of {@code magia} in
 * Prototipos/AsasArcanas/previa_{gelo,natureza,fogo,ar}.py). Model pixels, as the .bbmodel; pieces are added
 * unless marked {@code blend} (mixed by alpha, drawn first). Plain arithmetic: WingClient draws the quads.
 */
final class BiomeWingMagic {
	private static final double TAU = Math.PI * 2, PERIOD = ArcaneWingPose.PERIOD;
	private static final float[] WHITE = rgb(255, 255, 255);

	private final List<ArcaneWingMagic.Quad> out = new ArrayList<ArcaneWingMagic.Quad>();
	private final WingKind kind;
	private final WingShapes.Blade[] blades;
	private final double[] right, up, forward;

	private BiomeWingMagic(WingKind kind, double[] right, double[] up){
		this.kind = kind;
		this.blades = BiomeWingPose.blades(kind);
		this.right = right;
		this.up = up;
		this.forward = cross(right, up);
	}

	static List<ArcaneWingMagic.Quad> build(WingKind kind, double t, Map<String, double[]> bones, double[] right, double[] up,
			double presence, double glide, double fold, String anim, double time, boolean ground, ArcaneWingMagic.PastPose past){
		BiomeWingMagic m = new BiomeWingMagic(kind, right, up);
		switch (kind){
			case ICE: m.ice(t, bones, presence, glide, fold, anim, time, past); break;
			case NATURE: m.nature(t, bones, presence, glide, fold, anim, time, ground, past); break;
			case FIRE: m.fire(t, bones, presence, glide, fold, anim, time, ground, past); break;
			case AIR: m.air(t, bones, presence, glide, fold, anim, time, ground, past); break;
			default: break;
		}
		return m.out;
	}

	// ------------------------------------------------------------------ helpers (asas.py)

	static float[] rgb(double r, double g, double b){
		return new float[]{(float)Math.min(1, r / 255.0D), (float)Math.min(1, g / 255.0D), (float)Math.min(1, b / 255.0D)};
	}

	private static float[] mix(float[] a, float[] b, double f){
		return new float[]{(float)(a[0] + (b[0] - a[0]) * f), (float)(a[1] + (b[1] - a[1]) * f), (float)(a[2] + (b[2] - a[2]) * f)};
	}

	private static float[] times(float[] c, double f){
		return new float[]{(float)Math.min(1, c[0] * f), (float)Math.min(1, c[1] * f), (float)Math.min(1, c[2] * f)};
	}

	static double[] v(double x, double y, double z){ return new double[]{x, y, z}; }
	static double[] add(double[] a, double[] b){ return new double[]{a[0] + b[0], a[1] + b[1], a[2] + b[2]}; }
	static double[] sub(double[] a, double[] b){ return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
	static double[] mul(double[] a, double s){ return new double[]{a[0] * s, a[1] * s, a[2] * s}; }
	static double[] lerpV(double[] a, double[] b, double f){ return add(a, mul(sub(b, a), f)); }
	static double len(double[] a){ return Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]); }

	static double[] cross(double[] a, double[] b){
		return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
	}

	static double[] point(double[] m, double[] p){
		return new double[]{m[0] * p[0] + m[1] * p[1] + m[2] * p[2] + m[3], m[4] * p[0] + m[5] * p[1] + m[6] * p[2] + m[7],
				m[8] * p[0] + m[9] * p[1] + m[10] * p[2] + m[11]};
	}

	private static double[] mirror(double[] p, int side){
		return new double[]{p[0] * side, p[1], p[2]};
	}

	private void piece(double[] a, double[] b, double[] c, double[] d, String tex, float[] color, double alpha, boolean blend){
		piece4(a, b, c, d, tex, color, color, color, color, alpha, blend);
	}

	private void piece4(double[] a, double[] b, double[] c, double[] d, String tex, float[] ca, float[] cb, float[] cc, float[] cd,
			double alpha, boolean blend){
		if (alpha <= 0.01D) return;
		ArcaneWingMagic.Quad q = new ArcaneWingMagic.Quad(tex);
		q.blend = blend;
		double[][] pts = {a, b, c, d};
		float[][] cols = {ca, cb, cc, cd};
		for (int i = 0; i < 4; i++){
			System.arraycopy(pts[i], 0, q.corners, i * 3, 3);
			q.colors[i * 4] = cols[i][0];
			q.colors[i * 4 + 1] = cols[i][1];
			q.colors[i * 4 + 2] = cols[i][2];
			q.colors[i * 4 + 3] = (float)Math.min(1, alpha);
		}
		out.add(q);
	}

	/** Camera-facing square of half size {@code half}, turned by {@code turn} radians (_quadro_de_frente). */
	private void frame(double[] p, double half, String tex, float[] color, double alpha, double turn, boolean blend){
		if (half <= 0.05D) return;
		double c = Math.cos(turn), s = Math.sin(turn);
		double[] a = mul(add(mul(right, c), mul(up, s)), half), b = mul(sub(mul(up, c), mul(right, s)), half);
		piece(add(sub(p, a), b), add(add(p, a), b), sub(add(p, a), b), sub(sub(p, a), b), tex, color, alpha, blend);
	}

	private void frame(double[] p, double half, String tex, float[] color, double alpha){
		frame(p, half, tex, color, alpha, 0, false);
	}

	private void disc(double[] centre, double radius, double turn, double alpha, String tex, float[] color, boolean lying, boolean blend){
		double c = Math.cos(turn), n = Math.sin(turn);
		int[][] corners = {{-1, 1}, {1, 1}, {1, -1}, {-1, -1}};
		double[][] pts = new double[4][];
		for (int i = 0; i < 4; i++){
			double x = corners[i][0], y = corners[i][1];
			double a = (x * c - y * n) * radius, b = (x * n + y * c) * radius;
			pts[i] = add(centre, lying ? v(a, 0, b) : v(a, b, 0));
		}
		piece(pts[0], pts[1], pts[2], pts[3], tex, color, alpha, blend);
	}

	/** A round glow (the {@code luzes} of the previews). */
	private void light(double[] p, double radius, float[] color, double alpha){
		frame(p, radius, "brilho", color, alpha, 0, false);
	}

	/** A strip from a to b, {@code width} to each side across the view. */
	private void strip(double[] a, double[] b, double width, String tex, float[] color, double alpha){
		double[] lateral = cross(sub(b, a), forward);
		double n = len(lateral);
		if (n < 1e-6) return;
		double[] m = mul(lateral, width / n);
		piece(add(a, m), sub(a, m), sub(b, m), add(b, m), tex, color, alpha, false);
	}

	/** _faixa: a ribbon through the points, each with its width, side direction, colour and alpha (added). */
	private void ribbon(double[][] pts, double[] widths, double[][] sides, float[][] colors, double[] alphas){
		for (int k = 0; k < pts.length - 1; k++){
			double[] ma = mul(sides[k], widths[k] / 2), mb = mul(sides[k + 1], widths[k + 1] / 2);
			piece4(add(pts[k], ma), sub(pts[k], ma), sub(pts[k + 1], mb), add(pts[k + 1], mb),
					"fio", colors[k], colors[k], colors[k + 1], colors[k + 1], (alphas[k] + alphas[k + 1]) / 2, false);
		}
	}

	private WingShapes.Blade blade(String name){
		for (WingShapes.Blade b : blades) if (b.name.equals(name)) return b;
		return null;
	}

	/** Point along a blade (0 at the pivot, 1 at the tip) on the bone {@code prefix}side_name; null if missing. */
	private double[] onBlade(Map<String, double[]> bones, String prefix, int side, String name, double fraction, double dx, double dz){
		double[] m = bones.get(prefix + (side > 0 ? "d_" : "e_") + name);
		WingShapes.Blade b = blade(name);
		if (m == null || b == null) return null;
		double[] pv = mirror(b.pivot, side);
		return point(m, v(pv[0] + dx, pv[1] - b.length * fraction, pv[2] + dz));
	}

	/** Trail of a blade tip through the last 0.65 s: points pushed back by the speed. */
	private double[][] past(ArcaneWingMagic.PastPose past, double t, String prefix, int side, String name, double fraction, double dz){
		double[][] pts = new double[14][];
		for (int k = 0; k < 14; k++){
			double[] q = onBlade(past.at(t - k * 0.05D), prefix, side, name, fraction, 0, dz);
			if (q == null) return null;
			pts[k] = q;
		}
		return pts;
	}

	private static String[] longBlades(int primaries){
		String[] names = new String[primaries + 7];
		for (int i = 0; i < primaries; i++) names[i] = "p" + i;
		for (int i = 0; i < 7; i++) names[primaries + i] = "s" + i;
		return names;
	}

	private void trail(double[][] pts, double thick, double thin, float[] c0, float[] c1, double alpha){
		int n = pts.length;
		double[] widths = new double[n], alphas = new double[n];
		double[][] sides = new double[n][];
		float[][] colors = new float[n][];
		for (int k = 0; k < n; k++){
			widths[k] = lerp(thick, thin, k / (double)(n - 1));
			colors[k] = mix(c0, c1, k / (double)(n - 1));
			alphas[k] = (1 - k / (double)n) * alpha;
			sides[k] = up;
		}
		ribbon(pts, widths, sides, colors, alphas);
	}

	// ------------------------------------------------------------------ ice (previa_gelo.magia)

	private void ice(double t, Map<String, double[]> bones, double presence, double glide, double fold, String anim, double time,
			ArcaneWingMagic.PastPose past){
		float[] cyan = rgb(70, 200, 255), ice = rgb(196, 242, 255), glow = rgb(60, 190, 255);
		double p = t * TAU / PERIOD, open = 1 - fold;
		String[] longs = longBlades(5);
		for (int side = 1; side >= -1; side -= 2){
			String s = side > 0 ? "d" : "e";
			// frost thread along the joints
			List<double[]> chain = new ArrayList<double[]>();
			String[] arm = {"asa_" + s, "antebraco_" + s, "mao_" + s};
			for (int k = 0; k < 3; k++){
				double[] m = bones.get("estrutura_" + s + k);
				if (!bones.containsKey(arm[k]) || m == null) break;
				double[] a = mirror(WingShapes.ICE_JOINTS[k], side), b = mirror(WingShapes.ICE_JOINTS[k + 1], side);
				int n = k < 2 ? 5 : 6;
				for (int j = 0; j < n; j++) chain.add(point(m, add(lerpV(a, b, j / 5.0D), v(0, 1.1, 0.9))));
			}
			double firm = presence * lerp(0.4, 1.0, open) * ("sumir".equals(anim) ? 1 - smooth((time - 0.38) / 0.12) : 1.0);
			for (int k = 0; k < chain.size() - 1; k++)
				strip(chain.get(k), chain.get(k + 1), lerp(0.9, 0.4, k / (double)chain.size()), "fio", ice,
						0.55 * firm * (0.75 + 0.25 * Math.sin(p * 2 - k)));
			// glints on the tips, and a flash when each shard finishes growing
			for (int n = 0; n < longs.length; n++){
				double[] pos = onBlade(bones, "lamina_", side, longs[n], 0.96, 0, 0.7);
				if (pos == null) continue;
				double flash = Math.pow(Math.max(0, Math.sin(p * 1.5 + n * 2.3 + (side > 0 ? 1.1 : 0))), 10);
				frame(pos, 2.4 * flash, "estrela", WHITE, flash * presence * lerp(0.2, 1.0, open), p * 0.3 + n, false);
				if ("surgir".equals(anim)){
					double phase = (time - blade(longs[n]).extra - 0.24) / 0.22;
					if (phase > 0 && phase < 1){
						frame(pos, 1.5 + 3.5 * phase, "estrela", ice, Math.sin(Math.PI * phase));
						frame(pos, 2.0 + 3.0 * phase, "nevoa", cyan, (1 - phase) * 0.6);
					}
				}
			}
			// falling flakes and cold mist
			for (int i = 0; i < 13; i++){
				int k = i + (side > 0 ? 0 : 70);
				double[] pos = onBlade(bones, "lamina_", side, longs[(int)(chance(k, 2) * 12) % 12], 0.45 + 0.55 * chance(k, 4), 0, 0.7);
				if (pos == null) continue;
				double life = (t / PERIOD + chance(k, 1)) % 1.0;
				pos = add(pos, v(Math.sin(life * TAU + k) * 1.5, -10.0 * life, life * (1.5 + 18.0 * glide)));
				frame(pos, 0.6 + 0.8 * chance(k, 5), "floco", ice, Math.sin(Math.PI * life) * presence * lerp(0.3, 1.0, open), life * 3 + k, false);
				if (i < 6)
					frame(add(pos, v(0, 3, 0)), 3.0 + 3.5 * life, "nevoa", cyan, 0.20 * Math.sin(Math.PI * life) * presence * open);
			}
			double[] tip = onBlade(bones, "lamina_", side, "p1", 1.0, 0, 0.7);
			if (tip != null) light(tip, 4.5, glow, 0.26 * presence * open);
			if (glide > 0.05 && past != null){
				String[] names = {"p1", "p3"};
				double[] thick = {2.6, 1.8};
				for (int j = 0; j < 2; j++){
					double[][] pts = past(past, t, "lamina_", side, names[j], 1.0, 0.7);
					if (pts == null) continue;
					for (int k = 0; k < 14; k++){
						pts[k] = add(pts[k], v(0, -k * 0.10, k * 2.7 * glide));
						if (k % 2 == 1)
							frame(add(pts[k], v(Math.sin(k * 2 + t * 9) * 1.4, Math.cos(k + t * 7) * 1.4, 0)), 0.9, "floco", ice,
									(1 - k / 14.0) * glide * 0.8, k + t * 5, false);
					}
					trail(pts, thick[j], 0.3, ice, cyan, glide * presence * 0.85);
				}
			}
			// cracks before shattering
			if ("sumir".equals(anim) && time > 0.05 && time < 0.50){
				double strength = smooth((time - 0.05) / 0.35) * (1 - smooth((time - 0.42) / 0.08));
				String[] cracked = {"p0", "p2", "p4", "s1", "s3", "s5"};
				for (int n = 0; n < cracked.length; n++){
					double[] prev = onBlade(bones, "lamina_", side, cracked[n], 0.0, 0, 0.7);
					if (prev == null) continue;
					int last = (int)(1 + 6 * smooth((time - 0.05 - 0.02 * n) / 0.22));
					for (int k = 1; k < last; k++){
						double[] cur = onBlade(bones, "lamina_", side, cracked[n], k / 6.0 * 0.9,
								(k % 2 == 1 ? 1.5 : -1.5) * (0.5 + chance(n, k)) * side, 0.7);
						if (cur == null) break;
						strip(prev, cur, 0.55, "fio", WHITE, strength);
						prev = cur;
					}
				}
			}
		}
		// snowflake of light on the back
		double[] centre = v(0, WingShapes.ICE_SHOULDER[1], 3.35);
		disc(centre, 7.6, p / 6, 0.68 * presence * lerp(0.3, 1.0, open), "flocao", cyan, false, false);
		double flash = 0;
		if ("surgir".equals(anim)){
			// frost spreads on the ground and the cold climbs in a spiral to the back
			double fade = 1 - smooth((time - 1.15) / 0.65);
			disc(v(0, 0.12, 1.0), lerp(3, 30, smooth(time / 0.75)), time * 0.15, 0.70 * smooth(time / 0.12) * fade, "geada", ice, true, false);
			for (int k = 0; k < 34; k++){
				double f = (time - 0.012 * k) / 0.45;
				if (f <= 0 || f >= 1) continue;
				double a = chance(k, 8) * TAU + f * 4.5, radius = lerp(10.0 + 10.0 * chance(k, 9), 0.6, smooth(f));
				double[] pos = v(Math.cos(a) * radius, lerp(0.5, WingShapes.ICE_SHOULDER[1], Math.pow(f, 1.3)), Math.sin(a) * radius * 0.6 + 4.0);
				frame(pos, 0.7 + 0.8 * chance(k, 10), k % 3 != 0 ? "floco" : "estrela", ice, Math.sin(Math.PI * f), f * 6 + k, false);
			}
			if (time > 0.36 && time < 0.95){
				double f = (time - 0.36) / 0.59;
				disc(add(centre, v(0, 0, 0.4)), lerp(4, 22, smooth(f)), -time, (1 - f) * 0.95, "flocao", cyan, false, false);
				flash = Math.sin(Math.PI * Math.min(1.0, f * 1.8));
			}
		}
		if ("sumir".equals(anim) && time > 0.38){
			double f = Math.min(1.0, (time - 0.38) / 0.9);
			disc(add(centre, v(0, 0, 0.6)), lerp(5, 28, smooth(f * 1.6)), time * 2, (1 - smooth(f * 1.7)) * 0.9, "flocao", cyan, false, false);
			flash = Math.max(0, 1 - (time - 0.38) / 0.35);
			for (int k = 0; k < 90; k++){ // tiny shards
				int side = k % 2 == 1 ? 1 : -1;
				double x = side * (2.0 + 26.0 * chance(k, 21));
				double[] origin = v(x, 24.0 + 7.0 * chance(k, 22) - Math.abs(x) * 0.12, 5.0);
				double[] vel = v(side * (4 + 20 * chance(k, 23)), -6 + 22 * chance(k, 24), -4 + 14 * chance(k, 25));
				double tau = f * 0.9;
				double[] pos = add(add(origin, mul(vel, tau)), v(0, -23.0 * tau * tau, 0));
				if (pos[1] > 0.4)
					frame(pos, (0.8 + 1.5 * chance(k, 26)) * (1 - f * 0.6), k % 3 != 0 ? "estrela" : "floco", ice, (1 - smooth(f)) * 0.95, tau * 9 + k, false);
			}
		}
		if ("sumir".equals(anim) && time > 0.38 && time < 1.25){
			double f = (time - 0.38) / 0.87;
			for (int k = 0; k < 16; k++){ // cold cloud of the break
				int side = k % 2 == 1 ? 1 : -1;
				double x = side * (4.0 + 22.0 * chance(k, 31));
				frame(v(x * (1 + 0.7 * f), 25.0 + 6.0 * (chance(k, 32) - 0.5) - 5.0 * f, 5.5), 3.0 + 8.0 * smooth(f), "nevoa",
						k % 3 != 0 ? cyan : ice, 0.55 * Math.pow(1 - f, 1.5));
			}
		}
		light(v(0, WingShapes.ICE_SHOULDER[1], 4.6), 6.0 + 15.0 * flash, glow, 0.24 * presence + 0.7 * flash);
	}

	// ------------------------------------------------------------------ nature (previa_natureza.magia)

	private void nature(double t, Map<String, double[]> bones, double presence, double glide, double fold, String anim, double time,
			boolean ground, ArcaneWingMagic.PastPose past){
		float[] green = rgb(70, 230, 80), pale = rgb(200, 255, 150), leaf = rgb(112, 205, 62), glow = rgb(90, 220, 70);
		float[][] dry = {rgb(236, 168, 36), rgb(214, 104, 18), rgb(250, 206, 72)};
		double p = t * TAU / PERIOD, open = 1 - fold;
		String[] longs = longBlades(6);
		for (int side = 1; side >= -1; side -= 2){
			String s = side > 0 ? "d" : "e";
			// sap of light running along the vine
			List<double[]> chain = new ArrayList<double[]>();
			for (int n = 0; n < 9; n++){
				double[] m = bones.get("ramo_" + s + "_" + n);
				if (m == null) continue;
				double[] vine = WingShapes.NATURE_VINES[n];
				double[] a = mirror(v(vine[0], vine[1], vine[2]), side), b = mirror(v(vine[3], vine[4], vine[5]), side);
				chain.add(point(m, add(a, v(0, 0.2, 1.4))));
				chain.add(point(m, add(lerpV(a, b, 0.5), v(0, 0.2, 1.4))));
			}
			for (int k = 0; k < chain.size() - 1; k++){
				double run = Math.pow(Math.max(0, Math.sin(p * 2 - k * 0.55)), 3);
				strip(chain.get(k), chain.get(k + 1), lerp(0.75, 0.3, k / (double)chain.size()), "fio", pale,
						(0.16 + 0.62 * run) * presence * lerp(0.4, 1.0, open));
			}
			// a leaf of light behind each long leaf
			for (int n = 0; n < blades.length; n++){
				WingShapes.Blade bl = blades[n];
				double[] m = bones.get("lamina_" + s + "_" + bl.name);
				if (m == null || "c".equals(bl.type) || "sumir".equals(anim) && time > 0.15) continue;
				double[] pv = mirror(bl.pivot, side);
				double w = bl.width * 0.74, h = bl.length * 1.14;
				double pulse = 0.7 + 0.3 * Math.sin(p - n * 0.6);
				piece(point(m, v(pv[0] - w, pv[1] + 0.6, pv[2] - 0.5)), point(m, v(pv[0] + w, pv[1] + 0.6, pv[2] - 0.5)),
						point(m, v(pv[0] + w, pv[1] - h, pv[2] - 0.5)), point(m, v(pv[0] - w, pv[1] - h, pv[2] - 0.5)),
						"natureza_luz", rgb(100, 245, 70), 0.46 * pulse * presence * lerp(0.35, 1.0, open), false);
			}
			// leaves coming loose
			for (int i = 0; i < 9; i++){
				int k = i + (side > 0 ? 0 : 70);
				double[] pos = onBlade(bones, "lamina_", side, longs[(int)(chance(k, 2) * 13) % 13], 0.55 + 0.45 * chance(k, 4), 0, 0.7);
				if (pos == null) continue;
				double life = (t / (PERIOD * 2) + chance(k, 1)) % 1.0;
				pos = add(pos, v(Math.sin(life * 8 + k) * 3.0, -15.0 * life, life * (2.0 + 24.0 * glide)));
				frame(pos, 0.9 + 0.7 * chance(k, 5), "folha", times(leaf, 0.8 + 0.35 * chance(k, 6)),
						Math.sin(Math.PI * life) * presence * lerp(0.3, 1.0, open), Math.sin(life * 9 + k) * 1.8, true);
			}
			// fireflies around
			for (int i = 0; i < 8; i++){
				int k = i + (side > 0 ? 0 : 40);
				double phase = p / 2 * (i % 2 == 1 ? 1 : -1) + chance(k, 11) * TAU;
				double[] pos = v(side * (6.0 + 26.0 * chance(k, 12)) + Math.cos(phase) * 3.0,
						14.0 + 20.0 * chance(k, 13) + Math.sin(phase * 2) * 2.2, 7.0 + Math.sin(phase) * 4.0);
				double blink = 0.55 + 0.45 * Math.sin(p * 2 + k * 2.9);
				frame(pos, 0.9, "brasa", rgb(226, 255, 120), blink * presence * lerp(0.3, 1.0, open));
				frame(pos, 2.3, "nevoa", rgb(150, 240, 70), 0.35 * blink * presence * open);
			}
			// glow of the flowers
			for (int k = 0; k < WingShapes.NATURE_FLOWERS.length; k++){
				double[] m = bones.get("flor_" + s + k);
				if (m == null) continue;
				double[] at = mirror(WingShapes.NATURE_FLOWER_POINTS[k], side);
				light(point(m, v(at[0], at[1] + 0.3, at[2] + 2.8)), 2.6, rgb(255, 190, 90), 0.20 * presence);
			}
			if (glide > 0.05 && past != null){
				String[] names = {"p2", "p4"};
				double[] thick = {2.0, 1.4};
				for (int j = 0; j < 2; j++){
					double[][] pts = past(past, t, "lamina_", side, names[j], 1.0, 0.7);
					if (pts == null) continue;
					for (int k = 0; k < 14; k++){
						pts[k] = add(pts[k], v(0, -k * 0.12, k * 2.7 * glide));
						if (k % 2 == 1)
							frame(add(pts[k], v(Math.sin(k * 2 + t * 9) * 2.0, Math.cos(k + t * 7) * 1.8, 0)), 1.1, "folha", leaf,
									(1 - k / 14.0) * glide, k * 1.3 + t * 8, true);
					}
					trail(pts, thick[j], 0.3, pale, green, glide * presence * 0.6);
				}
			}
		}
		double[] centre = v(0, WingShapes.NATURE_SHOULDER[1], 3.3);
		disc(centre, 7.8, p / 8, 0.62 * presence * lerp(0.3, 1.0, open), "guirlanda", green, false, false);
		double flash = 0;
		if ("surgir".equals(anim) && time < WingShapes.NATURE_GROWN - 0.001){
			if (ground){
				// grass and flowers sprout in waves around and then fold back
				double fade = 1 - smooth((time - 1.35) / 0.55);
				for (int k = 0; k < 46; k++){
					double a = chance(k, 21) * TAU, radius = 5.0 + 24.0 * chance(k, 22);
					double grow = smooth((time - radius / 55.0) / 0.30) * fade;
					if (grow <= 0.02) continue;
					double x = Math.cos(a) * radius, z = Math.sin(a) * radius * 0.8 + 3.0;
					double high = (2.6 + 3.2 * chance(k, 23)) * grow;
					double[] d = mul(right, high * 0.55);
					double[] base = v(x, 0, z), top = v(x, high, z);
					piece(sub(top, d), add(top, d), add(base, d), sub(base, d), "tufo", rgb(104, 186, 62), 1.0, true);
					if (k % 3 == 0){
						float[] colour = k % 9 / 3 == 0 ? rgb(255, 160, 200) : k % 9 / 3 == 1 ? rgb(255, 236, 110) : rgb(240, 244, 255);
						frame(add(top, v(0, 0.3, 0)), 1.1 * grow, "florzinha", colour, grow, k, true);
					}
				}
			}
			for (int k = 0; k < 30; k++){ // leaves climb in a spiral to the back
				double f = (time - 0.016 * k) / 0.55;
				if (f <= 0 || f >= 1) continue;
				double a = chance(k, 8) * TAU + f * 5.5, radius = lerp(9.0 + 9.0 * chance(k, 9), 0.6, smooth(f));
				double[] pos = v(Math.cos(a) * radius, lerp(0.5, WingShapes.NATURE_SHOULDER[1], Math.pow(f, 1.2)), Math.sin(a) * radius * 0.6 + 4.5);
				if (k % 3 != 0) frame(pos, 0.8 + 0.8 * chance(k, 10), "folha", leaf, Math.sin(Math.PI * f), f * 8 + k, true);
				else frame(pos, 1.4, "brasa", pale, Math.sin(Math.PI * f));
			}
			if (time < 0.8){
				double f = time / 0.8;
				disc(add(centre, v(0, 0, 0.5)), lerp(2, 20, smooth(f)), time * 2.4, Math.sin(Math.PI * f) * 0.9, "guirlanda", green, false, false);
			}
			flash = Math.sin(Math.PI * Math.min(1.0, Math.max(0.0, (time - 0.05) / 0.55)));
			for (int k = 0; k < WingShapes.NATURE_FLOWERS.length * 2; k++){ // pollen when the flowers open
				int side = k % 2 == 1 ? 1 : -1, n = k / 2;
				double f = (time - (1.46 + 0.09 * n)) / 0.35;
				if (f <= 0 || f >= 1) continue;
				double[] at = mirror(WingShapes.NATURE_FLOWER_POINTS[n], side);
				for (int q = 0; q < 7; q++){
					double a = q * TAU / 7 + n;
					frame(v(at[0] + Math.cos(a) * 5 * f, at[1] + Math.sin(a) * 5 * f, at[2] + 3.5), 1.1 * (1 - f), "estrela", rgb(255, 236, 150), 1 - f);
				}
			}
		}
		if ("sumir".equals(anim)){
			for (int k = 0; k < 70; k++){ // rain of dry leaves
				int side = k % 2 == 1 ? 1 : -1;
				double order = chance(k, 31), f = (time - (0.12 + 0.55 * (1 - order))) / 1.15;
				if (f <= 0 || f >= 1) continue;
				double x = side * (2.0 + 30.0 * order), y = 25.0 + 7.0 * (chance(k, 32) - 0.5) - Math.abs(x) * 0.05;
				double[] pos = v(x + Math.sin(f * 11 + k) * 3.2, y - 26.0 * Math.pow(f, 1.25), 5.0 + 6.0 * f * chance(k, 33));
				if (pos[1] > 0.6){
					frame(pos, 0.9 + 0.9 * chance(k, 34), "folha", dry[k % 3], 1 - smooth((f - 0.65) / 0.35), Math.sin(f * 10 + k) * 2.2, true);
					if (k % 6 == 0) frame(pos, 1.0, "estrela", rgb(255, 226, 130), (1 - f) * 0.8);
				}
			}
			flash = 0.6 * Math.sin(Math.PI * smooth((time - 1.5) / 0.45));
		}
		light(v(0, WingShapes.NATURE_SHOULDER[1], 4.6), 6.0 + 14.0 * flash, glow, 0.22 * presence + 0.6 * flash);
	}

	// ------------------------------------------------------------------ fire (previa_fogo.magia)

	private void fire(double t, Map<String, double[]> bones, double presence, double glide, double fold, String anim, double time,
			boolean ground, ArcaneWingMagic.PastPose past){
		float[] orange = rgb(255, 112, 18), yellow = rgb(255, 214, 90), red = rgb(220, 40, 6), glow = rgb(255, 110, 20);
		double p = t * TAU / PERIOD, open = 1 - fold;
		String[] longs = longBlades(6);
		for (int side = 1; side >= -1; side -= 2){
			String s = side > 0 ? "d" : "e";
			// glow behind each flame (follows its size)
			for (int k = 0; k < blades.length; k++){
				WingShapes.Blade bl = blades[k];
				double[] m = bones.get("chama_" + s + "_" + bl.name);
				if (m == null || "c".equals(bl.type)) continue;
				double[] pv = mirror(bl.pivot, side);
				double w = bl.width * 0.92, h = bl.length * 1.20;
				double pulse = 0.75 + 0.25 * Math.sin(t * 11 + k * 1.7);
				piece(point(m, v(pv[0] - w, pv[1] + 1.0, pv[2] - 0.4)), point(m, v(pv[0] + w, pv[1] + 1.0, pv[2] - 0.4)),
						point(m, v(pv[0] + w, pv[1] - h, pv[2] - 0.4)), point(m, v(pv[0] - w, pv[1] - h, pv[2] - 0.4)),
						"fogo_luz", orange, 0.46 * pulse * Math.max(0.35, presence) * lerp(0.4, 1.0, open), false);
			}
			// lava running along the frame
			List<double[]> chain = new ArrayList<double[]>();
			for (int n = 0; n < 9; n++){
				double[] m = bones.get("vert_" + s + n);
				if (m == null) continue;
				int seg = n / 3, k = n % 3;
				double[] a = mirror(WingShapes.FIRE_JOINTS[seg], side), b = mirror(WingShapes.FIRE_JOINTS[seg + 1], side);
				chain.add(point(m, add(lerpV(a, b, 0.18 + 0.32 * k), v(0, 0, 1.5))));
			}
			for (int k = 0; k < chain.size() - 1; k++){
				double run = Math.pow(Math.max(0, Math.sin(p * 2 - k * 0.8)), 2);
				strip(chain.get(k), chain.get(k + 1), lerp(1.1, 0.5, k / (double)chain.size()), "fio", yellow,
						(0.15 + 0.5 * run) * presence * lerp(0.4, 1.0, open));
			}
			// embers rising and smoke
			for (int i = 0; i < 17; i++){
				int k = i + (side > 0 ? 0 : 70);
				double[] pos = onBlade(bones, "chama_", side, longs[(int)(chance(k, 2) * 13) % 13], 0.3 + 0.7 * chance(k, 4), 0, 0.7);
				if (pos == null) continue;
				double life = (t / PERIOD * (1 + (i % 2)) + chance(k, 1)) % 1.0;
				pos = add(pos, v(Math.sin(life * 7 + k) * 1.8, 14.0 * life - 2.0, life * (2.0 + 22.0 * glide)));
				double strength = Math.sin(Math.PI * life) * presence * lerp(0.35, 1.0, open);
				frame(pos, (0.55 + 0.7 * chance(k, 5)) * (1 - 0.5 * life), "brasa", mix(yellow, red, life), strength);
				if (i % 6 == 0) frame(add(pos, v(1, 1, 0)), 0.9 * (1 - life), "estrela", rgb(255, 240, 180), strength);
			}
			for (int i = 0; i < 5; i++){
				int k = i + (side > 0 ? 0 : 30);
				double[] pos = onBlade(bones, "chama_", side, "p" + (i % 5), 0.9, 0, -1.0);
				if (pos == null) continue;
				double life = (t / (PERIOD * 2) + chance(k, 14)) % 1.0;
				pos = add(pos, v(Math.sin(life * 4 + k) * 2.0, 15.0 * life, -1.0 + life * 18.0 * glide));
				frame(pos, 1.6 + 3.2 * life, "nevoa", rgb(70, 52, 50), 0.20 * Math.sin(Math.PI * life) * presence * open, life * 2 + k, true);
			}
			double[] tip = onBlade(bones, "chama_", side, "p1", 0.9, 0, 0.7);
			if (tip != null) light(tip, 6.0, glow, 0.22 * presence * open);
			if (glide > 0.05 && past != null){
				String[] names = {"p1", "p3"};
				double[] thick = {3.2, 2.4};
				for (int j = 0; j < 2; j++){
					double[][] pts = past(past, t, "chama_", side, names[j], 0.85, 0.7);
					if (pts == null) continue;
					for (int k = 0; k < 14; k++){
						pts[k] = add(pts[k], v(0, k * 0.16, k * 2.7 * glide));
						if (k % 2 == 1)
							frame(add(pts[k], v(Math.sin(k * 2 + t * 9) * 1.8, Math.cos(k + t * 7) * 1.8, 0)), 0.8, "brasa", yellow,
									(1 - k / 14.0) * glide);
					}
					trail(pts, thick[j], 0.4, yellow, red, glide * presence * 0.9);
				}
			}
		}
		double[] centre = v(0, WingShapes.FIRE_SHOULDER[1], 3.3);
		disc(centre, 7.8, -p / 4, 0.62 * presence * lerp(0.3, 1.0, open), "anelfogo", orange, false, false);
		double flash = 0;
		if ("surgir".equals(anim)){
			if (ground){
				// the ground burns: a dark patch and cracks of lava opening
				double fade = 1 - smooth((time - 1.1) / 0.75), radius = lerp(3, 28, smooth(time / 0.7));
				disc(v(0, 0.10, 1.0), radius * 0.9, 0, 0.7 * smooth(time / 0.15) * fade, "nevoa", rgb(10, 4, 4), true, true);
				disc(v(0, 0.16, 1.0), radius, 0.4, 0.95 * smooth(time / 0.15) * fade, "geada", orange, true, false);
			}
			for (int k = 0; k < 70; k++){ // embers pulled from all around to the back
				double f = (time - 0.004 * k) / (0.46 - 0.004 * k * 0.5);
				if (f <= 0 || f >= 1) continue;
				double a = chance(k, 8) * TAU + f * 2.5, radius = (16.0 + 18.0 * chance(k, 9)) * (1 - f * f);
				double[] pos = add(centre, v(Math.cos(a) * radius, (chance(k, 10) - 0.62) * 40.0 * (1 - f * f), Math.abs(Math.sin(a)) * radius * 0.5 + 0.8));
				frame(pos, 0.5 + 1.1 * f, "brasa", mix(red, yellow, f), Math.min(1.0, f * 2.5));
			}
			if (time < 0.42) frame(add(centre, v(0, 0, 1.0)), 1.0 + 5.0 * smooth(time / 0.42), "brasa", yellow, time / 0.42);
			if (time > 0.44 && time < 1.15){ // the burst
				double f = (time - 0.44) / 0.71;
				disc(add(centre, v(0, 0, 0.6)), lerp(3, 30, smooth(f * 1.15)), time * 3, Math.pow(1 - f, 1.2), "anelfogo", orange, false, false);
				frame(add(centre, v(0, 0, 1.2)), lerp(4, 17, smooth(f * 2)), "nevoa", orange, Math.pow(1 - f, 2));
				for (int k = 0; k < 46; k++){
					double a = k * 2.399, d = smooth(f * 1.3) * (12.0 + 20.0 * chance(k, 41));
					frame(add(centre, v(Math.cos(a) * d, Math.sin(a) * d * 0.8 - 6.0 * f * f, 1.5)), (0.6 + chance(k, 42)) * (1 - f),
							k % 3 != 0 ? "brasa" : "estrela", yellow, 1 - f);
				}
				flash = Math.max(0.0, 1 - f * 2.2);
			}
		}
		if ("sumir".equals(anim)){
			if (time < 0.45) flash = 0.55 * Math.sin(Math.PI * time / 0.45);
			for (int k = 0; k < 110; k++){ // ash falling and embers rising
				int side = k % 2 == 1 ? 1 : -1;
				double order = chance(k, 31), f = (time - (0.42 + 0.68 * (1 - order))) / 0.75;
				if (f <= 0 || f >= 1) continue;
				double x = side * (2.0 + 28.0 * order), y = 25.0 + 9.0 * (chance(k, 32) - 0.6) - Math.abs(x) * 0.02;
				if (k % 4 != 0){
					double[] pos = v(x + Math.sin(f * 9 + k) * 2.2, y - 18.0 * Math.pow(f, 1.3), 5.0 + 5.0 * f * chance(k, 33));
					if (pos[1] > 0.5){
						double tone = 70 + 90 * chance(k, 35);
						frame(pos, 0.45 + 0.75 * chance(k, 34), "cinza", rgb(tone, tone * 0.92, tone * 0.88), 1 - smooth((f - 0.6) / 0.4), f * 7 + k, true);
					}
				}else{
					frame(v(x + Math.sin(f * 6 + k) * 2.0, y + 12.0 * f, 5.5), 0.9 * (1 - f), "brasa", mix(yellow, red, f), 1 - f);
				}
			}
			for (int k = 0; k < 12; k++){
				int side = k % 2 == 1 ? 1 : -1;
				double f = (time - 0.5 - 0.05 * (k % 6)) / 1.0;
				if (f > 0 && f < 1)
					frame(v(side * (5.0 + 4.0 * (k / 2)), 22.0 + 12.0 * f, 4.0), 3.0 + 7.0 * f, "nevoa", rgb(52, 40, 40), 0.55 * Math.sin(Math.PI * f), k, true);
			}
			if (time > 1.46 && time < 1.8) flash = 0.7 * Math.sin(Math.PI * (time - 1.46) / 0.34);
		}
		light(v(0, WingShapes.FIRE_SHOULDER[1], 4.6), 7.0 + 16.0 * flash, glow, 0.26 * presence + 0.75 * flash);
	}

	// ------------------------------------------------------------------ air (previa_ar.magia)

	/** Wind ribbon: thin at the ends, wide in the middle (fita). */
	private void windRibbon(double[][] pts, double width, double alpha, float[] c0, float[] c1){
		int n = pts.length;
		if (alpha <= 0.01) return;
		double[] widths = new double[n], alphas = new double[n];
		double[][] sides = new double[n][];
		float[][] colors = new float[n][];
		for (int k = 0; k < n; k++){
			double[] m = cross(sub(pts[Math.min(k + 1, n - 1)], pts[Math.max(k - 1, 0)]), forward);
			double l = len(m);
			sides[k] = l > 0 ? mul(m, 1 / l) : m;
			widths[k] = width * Math.sin(Math.PI * (0.06 + 0.88 * k / (n - 1)));
			colors[k] = mix(c0, c1, k / (double)(n - 1));
			alphas[k] = alpha * Math.sin(Math.PI * (0.04 + 0.92 * k / (n - 1)));
		}
		ribbon(pts, widths, sides, colors, alphas);
	}

	private void air(double t, Map<String, double[]> bones, double presence, double glide, double fold, String anim, double time,
			boolean ground, ArcaneWingMagic.PastPose past){
		float[] white = rgb(244, 252, 255), cyan = rgb(130, 224, 244), glow = rgb(140, 220, 255);
		double p = t * TAU / PERIOD, open = 1 - fold;
		String[] longs = longBlades(6);
		for (int side = 1; side >= -1; side -= 2){
			// wind ribbons turning around the wing, from the shoulder to the tip
			List<double[]> anchors = new ArrayList<double[]>();
			for (String n : new String[]{"s0", "s2", "s4", "s6", "p1", "p3", "p5"}){
				double[] a = onBlade(bones, "pluma_", side, n, 0.45, 0, 0.8);
				if (a != null) anchors.add(a);
			}
			if (anchors.size() >= 3){
				for (int strand = 0; strand < 3; strand++){
					double start = (t / (PERIOD * 1.5) + strand / 3.0 + (side < 0 ? 0.17 : 0)) % 1.0;
					double[][] pts = new double[15][];
					for (int k = 0; k < 15; k++){
						double f = Math.min(1.0, Math.max(0.0, start * 1.5 - 0.45 + k / 14.0 * 0.45)) * (anchors.size() - 1);
						int i = Math.min(anchors.size() - 2, (int)f);
						double[] base = lerpV(anchors.get(i), anchors.get(i + 1), f - i);
						double ang = p * 2 + k * 0.55 + strand * 2.1;
						pts[k] = add(base, v(0, Math.sin(ang) * (3.2 + strand), Math.cos(ang) * 3.0 + 1.0));
					}
					windRibbon(pts, 1.5, 0.75 * Math.sin(Math.PI * start) * presence * lerp(0.35, 1.0, open), white, cyan);
				}
			}
			// loose down and light clouds
			for (int i = 0; i < 9; i++){
				int k = i + (side > 0 ? 0 : 70);
				double[] pos = onBlade(bones, "pluma_", side, longs[(int)(chance(k, 2) * 13) % 13], 0.6 + 0.4 * chance(k, 4), 0, 0.8);
				if (pos == null) continue;
				double life = (t / (PERIOD * 1.5) + chance(k, 1)) % 1.0;
				pos = add(pos, v(Math.sin(life * 7 + k) * 3.2, -9.0 * life + Math.sin(life * 12 + k) * 1.2, life * (4.0 + 24.0 * glide)));
				frame(pos, 0.8 + 0.8 * chance(k, 5), "pluminha", white, Math.sin(Math.PI * life) * presence * lerp(0.3, 1.0, open),
						Math.sin(life * 8 + k) * 1.4, true);
			}
			for (int i = 0; i < 5; i++){
				int k = i + (side > 0 ? 0 : 30);
				double[] pos = onBlade(bones, "pluma_", side, i % 2 == 1 ? "p" + i : "s" + (i + 1), 0.75, 0, -1.2);
				if (pos == null) continue;
				double life = (t / (PERIOD * 1.5) + chance(k, 14)) % 1.0;
				pos = add(pos, v(Math.sin(life * 4 + k) * 1.6, -3.0 * life, life * (2.0 + 14.0 * glide)));
				frame(pos, 2.6 + 3.6 * life, "nevoa", rgb(226, 244, 255), 0.22 * Math.sin(Math.PI * life) * presence * open, life * 2 + k, false);
			}
			double[] tip = onBlade(bones, "pluma_", side, "p2", 1.0, 0, 0.8);
			if (tip != null) light(tip, 4.5, glow, 0.20 * presence * open);
			if (glide > 0.05 && past != null){
				String[] names = {"p1", "p3", "p5"};
				double[] thick = {2.4, 1.9, 1.4};
				for (int j = 0; j < 3; j++){
					double[][] pts = past(past, t, "pluma_", side, names[j], 1.0, 0.8);
					if (pts == null) continue;
					for (int k = 0; k < 14; k++){
						double turn = k * 0.9 - t * 12;
						pts[k] = add(pts[k], v(Math.cos(turn) * k * 0.10, Math.sin(turn) * k * 0.16, k * 3.2 * glide));
					}
					trail(pts, thick[j], 0.2, white, cyan, glide * presence * 0.85);
				}
			}
		}
		double[] centre = v(0, WingShapes.AIR_SHOULDER[1], 3.6);
		disc(centre, 7.6, -p, 0.46 * presence * lerp(0.3, 1.0, open), "redemoinho", cyan, false, false);
		double flash = 0;
		if ("surgir".equals(anim)){
			double fade = 1 - smooth((time - 0.95) / 0.55);
			if (ground)
				disc(v(0, 0.14, 1.0), lerp(4, 24, smooth(time / 0.6)), -time * 7, 0.85 * smooth(time / 0.12) * fade, "redemoinho", white, true, false);
			// the funnel: turns of ribbon rising from the ground, wider at the top
			for (int n = 0; n < 7; n++){
				double f = (time - 0.065 * n) / 0.62;
				if (f <= 0 || f >= 1) continue;
				double height = lerp(1.0, WingShapes.AIR_SHOULDER[1] + 6.0, f);
				double radius = lerp(5.0, 15.0, f) * (1 - 0.65 * smooth((f - 0.65) / 0.35));
				double turn = n * 2.2 + time * 15;
				double[][] pts = new double[16][];
				for (int k = 0; k < 16; k++)
					pts[k] = v(Math.cos(turn + k * 0.30) * radius, height + k * 0.38, Math.sin(turn + k * 0.30) * radius * 0.75 + 3.0);
				windRibbon(pts, 1.9, 0.9 * Math.sin(Math.PI * f), white, cyan);
			}
			for (int k = 0; k < 40; k++){ // dust and down caught in the wind
				double f = (time - 0.012 * k) / 0.66;
				if (f <= 0 || f >= 1) continue;
				double a = chance(k, 8) * TAU + f * 9.0, radius = lerp(6.0 + 12.0 * chance(k, 9), 3.0, smooth(f));
				double[] pos = v(Math.cos(a) * radius, lerp(0.5, WingShapes.AIR_SHOULDER[1] + 4 * chance(k, 11), f), Math.sin(a) * radius * 0.75 + 3.5);
				boolean down = k % 3 == 0;
				frame(pos, 0.6 + 0.9 * chance(k, 10), down ? "pluminha" : "nevoa", white, Math.sin(Math.PI * f) * (down ? 0.9 : 0.5), f * 9 + k, down);
			}
			if (time > 0.46 && time < 1.05){
				double f = (time - 0.46) / 0.59;
				disc(add(centre, v(0, 0, 0.5)), lerp(4, 23, smooth(f)), -time * 6, (1 - f) * 0.9, "redemoinho", cyan, false, false);
				flash = Math.sin(Math.PI * Math.min(1.0, f * 1.7));
			}
		}
		if ("sumir".equals(anim)){
			if (time > 0.1 && time < 1.45){
				for (int n = 0; n < 14; n++){ // gust backwards
					int side = n % 2 == 1 ? 1 : -1;
					double f = (time - 0.1 - 0.055 * (n / 2)) / 0.8;
					if (f <= 0 || f >= 1) continue;
					double x = side * (5.0 + 25.0 * chance(n, 21)), y = 21.0 + 14.0 * chance(n, 22);
					double[][] pts = new double[12][];
					for (int k = 0; k < 12; k++)
						pts[k] = v(x + side * 8.0 * (f + k * 0.03) + Math.cos(f * 9 + k * 0.5) * 2.4,
								y + 7.0 * (f + k * 0.02) + Math.sin(f * 9 + k * 0.5) * 2.4, 4.0 + 34.0 * f + k * 1.3);
					windRibbon(pts, 1.7, 0.8 * Math.sin(Math.PI * f), white, cyan);
				}
			}
			for (int k = 0; k < 60; k++){ // down carried away
				int side = k % 2 == 1 ? 1 : -1;
				double f = (time - 0.15 - 0.6 * chance(k, 31)) / 0.8;
				if (f <= 0 || f >= 1) continue;
				double x = side * (3.0 + 28.0 * chance(k, 32)), y = 22.0 + 12.0 * (chance(k, 33) - 0.3);
				frame(v(x + side * 10 * f + Math.sin(f * 10 + k) * 2.6, y + 9.0 * f + Math.cos(f * 8 + k) * 2.6, 5.0 + 28.0 * Math.pow(f, 1.3)),
						0.6 + 1.0 * chance(k, 34), "pluminha", white, 1 - smooth((f - 0.55) / 0.45), f * 9 + k, true);
			}
			if (time > 0.9){
				double f = Math.min(1.0, (time - 0.9) / 0.65);
				disc(add(centre, v(0, 0, 0.7)), lerp(5, 24, smooth(f)), time * 8, (1 - f) * 0.9, "redemoinho", cyan, false, false);
			}
			if (time > 1.3 && time < 1.6) flash = 0.7 * Math.sin(Math.PI * (time - 1.3) / 0.3);
		}
		light(v(0, WingShapes.AIR_SHOULDER[1], 4.8), 6.0 + 15.0 * flash, glow, 0.22 * presence + 0.65 * flash);
	}
}

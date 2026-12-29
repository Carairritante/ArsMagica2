package am2.client.guardian;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;

/** Light with soft edges, for the Archmage: every stroke is bright along its middle and nothing at its rims. All of it is relative to the eye. */
final class ArchmageLight {
	static final ResourceLocation GLOW = texture("misc/arsenal/luz_brilho"), WAVE = texture("misc/arsenal/luz_onda"), COSMOS = texture("misc/arsenal/cosmos");

	private ArchmageLight(){}

	private static ResourceLocation texture(String name){
		return new ResourceLocation("arsmagica2", "textures/" + name + ".png");
	}

	static void bind(ResourceLocation texture){
		Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
	}

	/**
	 * A stroke through points, each with half its width and how strong it is: {x, y, z, half, alpha}. Inside a batch of quads
	 * without a texture, with smooth shading.
	 */
	static void ribbon(Tessellator t, double[][] points, float[] tint, double white, double alpha){
		if (alpha <= 0.004D) return;
		double[] before = null, side = null;
		for (int i = 0; i < points.length; i++){
			double[] p = points[i], a = points[Math.max(0, i - 1)], b = points[Math.min(points.length - 1, i + 1)];
			double[] s = across(a, b, p);
			// a stroke seen from its end would turn over and cross itself
			if (side != null && s[0] * side[0] + s[1] * side[1] + s[2] * side[2] < 0) s = new double[]{-s[0], -s[1], -s[2]};
			if (before != null){
				half(t, before, side, p, s, -1, tint, white, alpha);
				half(t, before, side, p, s, 1, tint, white, alpha);
			}
			before = p;
			side = s;
		}
	}

	/** Light right in front of the eyes would be all they see. */
	private static double near(double[] p){
		return GuardianShapes.smooth((Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]) - 0.7D) / 3.3D);
	}

	/** What is sideways, for the eye at 0, of a stroke that runs from a to b and passes p. */
	static double[] across(double[] a, double[] b, double[] p){
		return GuardianShapes.unit(GuardianShapes.cross(new double[]{b[0] - a[0], b[1] - a[1], b[2] - a[2]}, p));
	}

	private static void half(Tessellator t, double[] a, double[] as, double[] b, double[] bs, int sign, float[] tint, double white, double alpha){
		GuardianDraw.colour(t, tint, white, 0);
		t.addVertex(a[0] + as[0] * a[3] * sign, a[1] + as[1] * a[3] * sign, a[2] + as[2] * a[3] * sign);
		GuardianDraw.colour(t, tint, white, alpha * a[4] * near(a));
		t.addVertex(a[0], a[1], a[2]);
		GuardianDraw.colour(t, tint, white, alpha * b[4] * near(b));
		t.addVertex(b[0], b[1], b[2]);
		GuardianDraw.colour(t, tint, white, 0);
		t.addVertex(b[0] + bs[0] * b[3] * sign, b[1] + bs[1] * b[3] * sign, b[2] + bs[2] * b[3] * sign);
	}

	/** A straight one, with a wide halo and a thin white core. */
	static void beam(Tessellator t, double[] a, double[] b, double half, float[] tint, double from, double to){
		beam(t, a, b, half, tint, 0, 0.45D, from, to);
		beam(t, a, b, half * 0.40D, tint, 0.15D, 0.7D, from, to);
		beam(t, a, b, half * 0.13D, tint, 0.85D, 1, from, to);
	}

	private static void beam(Tessellator t, double[] a, double[] b, double half, float[] tint, double white, double alpha, double from, double to){
		// in pieces, so that only what is near the eye fades
		double[][] p = new double[9][];
		for (int i = 0; i < p.length; i++){
			double k = i / (p.length - 1.0D);
			p[i] = new double[]{GuardianShapes.lerp(a[0], b[0], k), GuardianShapes.lerp(a[1], b[1], k), GuardianShapes.lerp(a[2], b[2], k), half, GuardianShapes.lerp(from, to, k)};
		}
		ribbon(t, p, tint, white, alpha);
	}

	/** A tongue of flame, gone at its tip. */
	static void flame(Tessellator t, double[] foot, double[] side, double half, double height, double bend, float[] tint, double white, double alpha){
		double[][] p = new double[6][];
		for (int i = 0; i < p.length; i++){
			double k = i / (p.length - 1.0D), b = bend * k * k;
			p[i] = new double[]{foot[0] + side[0] * b, foot[1] + height * k, foot[2] + side[2] * b, half * (1 - k) * (0.7D + 1.6D * k), Math.min(1, k * 6 + 0.25D) * (1 - k * k)};
		}
		ribbon(t, p, tint, white, alpha);
	}

	/** Strokes that climb around an upright line, turning as they go. */
	static void helix(Tessellator t, double x, double y, double z, double foot, double top, double tall, double turns, double phase, int strands, double half, float[][] tints, double white, double alpha){
		int n = 18;
		for (int s = 0; s < strands; s++){
			double[][] p = new double[n + 1][];
			for (int i = 0; i <= n; i++){
				double k = i / (double)n, a = phase + Math.PI * 2 * (turns * k + s / (double)strands), r = GuardianShapes.lerp(foot, top, k);
				p[i] = new double[]{x + Math.cos(a) * r, y + tall * k, z + Math.sin(a) * r, half * (0.35D + 0.65D * Math.sin(Math.PI * k)), Math.sin(Math.PI * Math.min(1, k * 1.05D))};
			}
			ribbon(t, p, tints[s % tints.length], white, alpha);
		}
	}

	/** Something seen as light in the middle and nothing at its rim, lying flat. Its texture is bound; a batch of its own. */
	static void flat(Tessellator t, double x, double y, double z, double size, double turn, float[] tint, double white, double alpha){
		if (size <= 0.01D || alpha <= 0.004D) return;
		t.startDrawingQuads();
		GuardianDraw.colour(t, tint, white, alpha);
		GuardianDraw.flat(t, x, y, z, size, turn);
		t.draw();
	}

	/** The same facing the eye. */
	static void facing(Tessellator t, double[][] view, double x, double y, double z, double size, double turn, float[] tint, double white, double alpha){
		alpha *= near(new double[]{x, y, z});
		if (size <= 0.01D || alpha <= 0.004D) return;
		t.startDrawingQuads();
		GuardianDraw.colour(t, tint, white, alpha);
		GuardianDraw.sprite(t, view, x, y, z, size, turn);
		t.draw();
	}
}

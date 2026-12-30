package am2.client.bolt;

import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;

import java.util.Arrays;

/**
 * All the lightning of one frame. Whoever has some adds its lines and lights, and the whole goes to the screen in three
 * batches with no texture: the dark edge that keeps a bolt readable against a bright sky, the light, and the white core.
 */
final class BoltFrame {
	private static final int LINE = 8, LIGHT = 9, FAN = 14;
	/** Points in one frame after which the rest is drawn coarser. */
	private static final int CROWD = 2600;
	/** Points after which spells that pile up lose their small branches, and then all but their widest bolts. */
	private static final int PILE = 5000, FULL = 11000;
	private static final double[] COS = new double[FAN + 1], SIN = new double[FAN + 1];

	static {
		for (int i = 0; i <= FAN; i++){
			COS[i] = Math.cos(Math.PI * 2 * i / FAN);
			SIN[i] = Math.sin(Math.PI * 2 * i / FAN);
		}
	}

	/** For each point of each line: where it is from the camera, and the way sideways as long as half its width. */
	private float[] points = new float[6 * 4096];
	/** For each line: first point, how many, alpha at each end, how much core, how much edge, 1 when only its body and core are drawn, and how bold it is. */
	private float[] lines = new float[LINE * 256];
	/** Round lights: x, y, z, radius, r, g, b, alpha, and 1 when it lies on the ground. */
	private float[] lights = new float[LIGHT * 128];
	/** Puffs of cloud: x, y, z, radius, r, g, b, alpha, and 1 when it lies on the ground. */
	private float[] puffs = new float[LIGHT * 128];
	private Integer[] order = new Integer[0];
	private float[][] tints = new float[256][];
	private int pointCount, lineCount, lightCount, puffCount;
	double camX, camY, camZ, time;
	private double eyeX, eyeY, eyeZ;
	boolean low;
	/** How many times thicker than its measures what is added now is drawn. Over 1 it is brighter too. */
	double bold = 1.0D;

	void begin(double x, double y, double z, double time, boolean low){
		camX = x;
		camY = y;
		camZ = z;
		this.time = time;
		this.low = low;
		eyeX = ActiveRenderInfo.objectX;
		eyeY = ActiveRenderInfo.objectY;
		eyeZ = ActiveRenderInfo.objectZ;
		pointCount = lineCount = lightCount = puffCount = 0;
	}

	/** Core, body, halo and edge, r g b each, from the colour the spell was given or -1. */
	static float[] tint(int colour){
		if (colour == -1 || (colour & 0xFFFFFF) == 0xFFFFFF) return new float[]{1, 1, 1, 0.50F, 0.76F, 1.0F, 0.26F, 0.30F, 1.0F, 0.03F, 0.02F, 0.17F};
		float r = (colour >> 16 & 255) / 255.0F, g = (colour >> 8 & 255) / 255.0F, b = (colour & 255) / 255.0F, most = Math.max(0.05F, Math.max(r, Math.max(g, b)));
		r /= most;
		g /= most;
		b /= most;
		return new float[]{0.8F + 0.2F * r, 0.8F + 0.2F * g, 0.8F + 0.2F * b, 0.25F + 0.75F * r, 0.25F + 0.75F * g, 0.25F + 0.75F * b, r, g, b, 0.14F * r, 0.14F * g, 0.14F * b};
	}

	static final float[] EMBER = {1.0F, 0.72F, 0.35F, 1.0F, 0.42F, 0.10F, 0.9F, 0.22F, 0.04F, 0.05F, 0.02F, 0.01F};

	void line(double[] p, double head, double half, double halfEnd, double alpha, double alphaEnd, float[] tint){
		line(p, p.length / 3, 0.0D, 0.0D, 0.0D, head, half, halfEnd, alpha, alphaEnd, 1.0D, 1.0D, tint);
	}

	/**
	 * A line through points of the world moved by an offset, drawn up to head (0..1). half is half the width of its
	 * bright part. core and edge scale the white middle and the dark outline.
	 */
	void line(double[] p, int count, double ox, double oy, double oz, double head, double half, double halfEnd, double alpha, double alphaEnd, double core, double edge, float[] tint){
		half *= bold;
		halfEnd *= bold;
		boolean pile = bold > 1 && pointCount > (low ? PILE / 3 : PILE);
		if (pile && Math.max(half, halfEnd) < (pointCount > (low ? FULL / 3 : FULL) ? 0.17D : 0.07D)) return;
		if (count < 2 || head <= 0 || alpha <= 0.02D && alphaEnd <= 0.02D) return;
		double reach = Math.min(1.0D, head) * (count - 1);
		int whole = (int)Math.floor(reach + 1.0E-6D);
		double part = reach - whole;
		if (part <= 0.02D || whole >= count - 1) part = 0;
		if (whole < 1 && part == 0) return;
		// what is too small to be seen from here is not drawn: neither short pieces nor the soft layers of thin lines
		int m = count / 2 * 3, z0 = (count - 1) * 3;
		double away = Math.max(0.5D, Math.sqrt(square(p[m] + ox - camX - eyeX) + square(p[m + 1] + oy - camY - eyeY) + square(p[m + 2] + oz - camZ - eyeZ)));
		double length = Math.sqrt(square(p[z0] - p[0]) + square(p[z0 + 1] - p[1]) + square(p[z0 + 2] - p[2]));
		boolean crowded = pointCount > (low ? CROWD / 3 : bold > 1 ? CROWD / 2 : CROWD);
		boolean fine = Math.max(half, halfEnd) / away < 0.0032D, thin = crowded || fine;
		int step = pieces(count - 1, length / away, !crowded ? 0.011D : fine || pile ? 0.032D : 0.016D);
		int n = whole / step + 1 + (whole % step != 0 || part > 0 ? 1 : 0);
		if ((pointCount + n) * 6 > points.length) points = Arrays.copyOf(points, Math.max(points.length * 2, (pointCount + n) * 6));
		if ((lineCount + 1) * LINE > lines.length){
			lines = Arrays.copyOf(lines, lines.length * 2);
			tints = Arrays.copyOf(tints, tints.length * 2);
		}
		int first = pointCount;
		for (int i = 0; i < n; i++){
			double x, y, z;
			if (i < n - 1 || part == 0){
				int a = Math.min(whole, i * step) * 3;
				x = p[a];
				y = p[a + 1];
				z = p[a + 2];
			}else {
				int a = whole * 3;
				x = p[a] + (p[a + 3] - p[a]) * part;
				y = p[a + 1] + (p[a + 4] - p[a + 1]) * part;
				z = p[a + 2] + (p[a + 5] - p[a + 2]) * part;
			}
			int at = (first + i) * 6;
			points[at] = (float)(x + ox - camX);
			points[at + 1] = (float)(y + oy - camY);
			points[at + 2] = (float)(z + oz - camZ);
		}
		for (int i = 0; i < n; i++){
			int at = (first + i) * 6, a = (first + Math.max(0, i - 1)) * 6, b = (first + Math.min(n - 1, i + 1)) * 6;
			double vx = points[at] - eyeX, vy = points[at + 1] - eyeY, vz = points[at + 2] - eyeZ, far = Math.sqrt(vx * vx + vy * vy + vz * vz);
			double dx = points[b] - points[a], dy = points[b + 1] - points[a + 1], dz = points[b + 2] - points[a + 2];
			double sx = dy * vz - dz * vy, sy = dz * vx - dx * vz, sz = dx * vy - dy * vx, s = Math.sqrt(sx * sx + sy * sy + sz * sz);
			double f = Math.min(reach, i * step) / (count - 1), wide = half + (halfEnd - half) * f;
			// never thinner than about a pixel, or it would break up far away
			wide = Math.max(wide, far * 0.0011D * bold);
			if (s < 1.0E-7D) s = 1.0E-7D;
			points[at + 3] = (float)(sx / s * wide);
			points[at + 4] = (float)(sy / s * wide);
			points[at + 5] = (float)(sz / s * wide);
		}
		int l = lineCount * LINE;
		lines[l] = first;
		lines[l + 1] = n;
		lines[l + 2] = (float)alpha;
		lines[l + 3] = (float)(alpha + (alphaEnd - alpha) * reach / (count - 1));
		lines[l + 4] = (float)core;
		lines[l + 5] = (float)edge;
		lines[l + 6] = thin ? 1 : 0;
		lines[l + 7] = (float)bold;
		tints[lineCount++] = tint;
		pointCount += n;
	}

	private static double square(double v){
		return v * v;
	}

	/** How many pieces of a line to take as one, a power of two, so that each looks at least so long (in radians). */
	static int pieces(int count, double looks, double least){
		int step = 1;
		while (step * 4 <= count && looks * step / count < least) step *= 2;
		return step;
	}

	/** A round light that faces the camera. shade 1 is the body colour of the tint, 2 the halo, 0 the core. */
	void light(double x, double y, double z, double radius, float[] tint, int shade, double alpha){
		light(x, y, z, radius, tint, shade, alpha, false);
	}

	/** Light spilt on the ground. */
	void pool(double x, double y, double z, double radius, float[] tint, int shade, double alpha){
		light(x, y, z, radius, tint, shade, alpha, true);
	}

	private void light(double x, double y, double z, double radius, float[] tint, int shade, double alpha, boolean flat){
		if (alpha <= 0.004D || radius <= 0.01D) return;
		if ((lightCount + 1) * LIGHT > lights.length) lights = Arrays.copyOf(lights, lights.length * 2);
		int l = lightCount++ * LIGHT;
		lights[l] = (float)(x - camX);
		lights[l + 1] = (float)(y - camY);
		lights[l + 2] = (float)(z - camZ);
		lights[l + 3] = (float)(radius * (0.65D + 0.35D * bold));
		lights[l + 4] = tint[shade * 3];
		lights[l + 5] = tint[shade * 3 + 1];
		lights[l + 6] = tint[shade * 3 + 2];
		lights[l + 7] = (float)Math.min(1.0D, alpha);
		lights[l + 8] = flat ? 1 : 0;
	}

	/** Whether there is so much cloud already that the next can be made of fewer pieces. */
	boolean overcast(){
		return puffCount > 260;
	}

	/** A piece of dark cloud, or its shadow when flat. It hides what is behind it. */
	void puff(double x, double y, double z, double radius, double r, double g, double b, double alpha, boolean flat){
		if (alpha <= 0.01D || radius <= 0.01D) return;
		if ((puffCount + 1) * LIGHT > puffs.length) puffs = Arrays.copyOf(puffs, puffs.length * 2);
		int l = puffCount++ * LIGHT;
		puffs[l] = (float)(x - camX);
		puffs[l + 1] = (float)(y - camY);
		puffs[l + 2] = (float)(z - camZ);
		puffs[l + 3] = (float)radius;
		puffs[l + 4] = (float)r;
		puffs[l + 5] = (float)g;
		puffs[l + 6] = (float)b;
		puffs[l + 7] = (float)Math.min(1.0D, alpha);
		puffs[l + 8] = flat ? 1 : 0;
	}

	/** The farthest first, since they cover one another. */
	private void puffs(Tessellator t){
		if (order.length != puffCount) order = new Integer[puffCount];
		final float[] far = new float[puffCount];
		for (int i = 0; i < puffCount; i++){
			int l = i * LIGHT;
			order[i] = i;
			far[i] = (float)(square(puffs[l] - eyeX) + square(puffs[l + 1] - eyeY) + square(puffs[l + 2] - eyeZ)) + (puffs[l + 8] != 0 ? 1.0E6F : 0);
		}
		Arrays.sort(order, new java.util.Comparator<Integer>(){
			@Override
			public int compare(Integer a, Integer b){
				return Float.compare(far[b], far[a]);
			}
		});
		for (int i : order) round(t, puffs, i, 0.55F, 0.78F);
	}

	boolean empty(){
		return lineCount == 0 && lightCount == 0 && puffCount == 0;
	}

	void draw(){
		if (empty()) return;
		Tessellator t = Tessellator.instance;
		float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT);
		try {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_FOG);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glEnable(GL11.GL_DEPTH_TEST);
			GL11.glDepthMask(false);
			GL11.glShadeModel(GL11.GL_SMOOTH);
			OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
			t.startDrawingQuads();
			puffs(t);
			for (int i = 0; i < lineCount; i++) if (lines[i * LINE + 6] == 0) ribbon(t, i, 9, 3.4F, 0.62F * lines[i * LINE + 5]);
			t.draw();
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
			t.startDrawingQuads();
			for (int i = 0; i < lightCount; i++) round(t, lights, i, 0.36F, 0.30F);
			if (!low) for (int i = 0; i < lineCount; i++) if (lines[i * LINE + 6] == 0) ribbon(t, i, 6, 8.0F - 1.5F * strong(i), 0.26F + 0.16F * strong(i));
			for (int i = 0; i < lineCount; i++) ribbon(t, i, 3, 2.1F, 0.95F + 0.4F * strong(i));
			t.draw();
			OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
			t.startDrawingQuads();
			for (int i = 0; i < lineCount; i++) ribbon(t, i, 0, 1.15F + 0.30F * strong(i), 1.6F * lines[i * LINE + 4]);
			t.draw();
		} finally {
			GL11.glPopAttrib();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
			GL11.glColor4f(1, 1, 1, 1);
		}
	}

	private float strong(int line){
		return Math.max(0.0F, Math.min(1.0F, lines[line * LINE + 7] - 1.0F));
	}

	/** One layer of a line: full along its middle and nothing at both sides. */
	private void ribbon(Tessellator t, int line, int shade, float wide, float strength){
		int l = line * LINE, first = (int)lines[l], n = (int)lines[l + 1];
		float a0 = lines[l + 2] * strength, a1 = lines[l + 3] * strength;
		if (a0 <= 0.004F && a1 <= 0.004F) return;
		float[] tint = tints[line];
		float r = tint[shade], g = tint[shade + 1], b = tint[shade + 2];
		for (int i = 0; i + 1 < n; i++){
			int p = (first + i) * 6, q = p + 6;
			float pa = Math.min(1.0F, a0 + (a1 - a0) * i / (n - 1)), qa = Math.min(1.0F, a0 + (a1 - a0) * (i + 1) / (n - 1));
			float px = points[p], py = points[p + 1], pz = points[p + 2], qx = points[q], qy = points[q + 1], qz = points[q + 2];
			for (int side = -1; side <= 1; side += 2){
				float w = wide * side;
				t.setColorRGBA_F(r, g, b, pa);
				t.addVertex(px, py, pz);
				t.setColorRGBA_F(r, g, b, 0.0F);
				t.addVertex(px + points[p + 3] * w, py + points[p + 4] * w, pz + points[p + 5] * w);
				t.addVertex(qx + points[q + 3] * w, qy + points[q + 4] * w, qz + points[q + 5] * w);
				t.setColorRGBA_F(r, g, b, qa);
				t.addVertex(qx, qy, qz);
			}
		}
	}

	private void round(Tessellator t, float[] lights, int light, float ring, float left){
		int l = light * LIGHT;
		float x = lights[l], y = lights[l + 1], z = lights[l + 2], radius = lights[l + 3], r = lights[l + 4], g = lights[l + 5], b = lights[l + 6], a = lights[l + 7];
		double rx = radius, ry = 0, rz = 0, ux = 0, uy = 0, uz = radius;
		if (lights[l + 8] == 0){
			// it faces the eye from where it is, whichever way the camera looks
			double vx = x - eyeX, vy = y - eyeY, vz = z - eyeZ, flat = Math.sqrt(vx * vx + vz * vz), away = Math.sqrt(flat * flat + vy * vy);
			if (flat < 1.0E-4D * away || away < 1.0E-6D){
				uz = radius;
			}else {
				rx = vz / flat * radius;
				rz = -vx / flat * radius;
				ux = -vx * vy / (flat * away) * radius;
				uy = flat / away * radius;
				uz = -vz * vy / (flat * away) * radius;
			}
		}
		// two rings: light falls off fast near the middle and slowly after it, cloud the other way
		for (int i = 0; i < FAN; i++){
			double c0 = COS[i], s0 = SIN[i], c1 = COS[i + 1], s1 = SIN[i + 1];
			double ax = rx * c0 + ux * s0, ay = ry * c0 + uy * s0, az = rz * c0 + uz * s0, bx = rx * c1 + ux * s1, by = ry * c1 + uy * s1, bz = rz * c1 + uz * s1;
			t.setColorRGBA_F(r, g, b, a);
			t.addVertex(x, y, z);
			t.addVertex(x, y, z);
			t.setColorRGBA_F(r, g, b, a * left);
			t.addVertex(x + ax * ring, y + ay * ring, z + az * ring);
			t.addVertex(x + bx * ring, y + by * ring, z + bz * ring);
			t.addVertex(x + bx * ring, y + by * ring, z + bz * ring);
			t.addVertex(x + ax * ring, y + ay * ring, z + az * ring);
			t.setColorRGBA_F(r, g, b, 0.0F);
			t.addVertex(x + ax, y + ay, z + az);
			t.addVertex(x + bx, y + by, z + bz);
		}
	}

	/** Corners sent last frame, for measuring. */
	int corners(){
		int out = (lightCount + puffCount) * FAN * 8;
		for (int i = 0; i < lineCount; i++) out += ((int)lines[i * LINE + 1] - 1) * 8 * (lines[i * LINE + 6] != 0 ? 2 : low ? 3 : 4);
		return out;
	}
}

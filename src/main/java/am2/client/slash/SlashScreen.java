package am2.client.slash;

import am2.AMCore;
import am2.cinematics.client.GraphicsCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.Random;

/**
 * What a cut that lands does to the whole screen, the way an anime shows it: the picture turns negative for an instant
 * with the cut as a black stroke (World Slash only), then it is split along the cut with its halves out of place, and
 * they slide back while speed lines run in from the edges. All of it is drawn over the finished picture and under the
 * HUD. Only once per cut, never flickering; the option Slash_Impact_Frames turns it off.
 */
public final class SlashScreen {
	/** Seconds of the negative frame and of the dark one after it. */
	private static final double NEGATIVE = 0.07D, DARK = 0.13D, LINES = 0.55D, BARS = 0.30D;

	private static double start = -1.0D, strength, barsUntil = -1.0D;
	private static boolean golden;
	private static float[] tint = {1, 1, 1};
	/** The ends of the cut in the world. */
	private static double[] from, to;
	private static final FloatBuffer MODEL = BufferUtils.createFloatBuffer(16), PROJECTION = BufferUtils.createFloatBuffer(16);
	/** Where the cut lies on the screen, 0..1 from the top left, or null while it is not in view. */
	private static double[] line;
	private static int texture, textureWidth, textureHeight;
	private static final Random RANDOM = new Random();

	private SlashScreen(){}

	static void clear(){
		start = -1.0D;
		barsUntil = -1.0D;
		line = null;
	}

	/** A cut landed in front of this player. Strength 0..1: 1 for whoever cut. */
	static void land(double[] a, double[] b, boolean isGolden, double howStrong, float[] colour){
		if (!AMCore.config.slashImpactFrames() || howStrong <= 0.05D) return;
		if (start >= 0 && SlashEffects.now() - start < 0.25D) return;
		start = SlashEffects.now();
		from = a;
		to = b;
		golden = isGolden;
		strength = howStrong;
		tint = colour;
		line = null;
	}

	/** The black bars of the drawing screen leave slowly once it closes. */
	static void bars(){
		barsUntil = SlashEffects.now() + BARS;
	}

	/** How much the view is zoomed: in while the picture holds its breath, out when the cut lands. */
	static float zoom(){
		if (start < 0) return 1.0F;
		double age = SlashEffects.now() - start;
		if (age > 0.5D) return 1.0F;
		return (float)(1.0D + (golden ? 0.16D : 0.05D) * strength * Math.sin(Math.PI * SlashShapes.easeOut(age / 0.5D)));
	}

	/** While the world is drawn: finds out where on the screen the cut is. */
	static void project(double camX, double camY, double camZ){
		if (start < 0 || GraphicsCompat.isShadowPass()) return;
		MODEL.clear();
		PROJECTION.clear();
		GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MODEL);
		GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, PROJECTION);
		double[] a = onScreen(from[0] - camX, from[1] - camY, from[2] - camZ), b = onScreen(to[0] - camX, to[1] - camY, to[2] - camZ);
		line = a == null || b == null || Math.hypot(a[0] - b[0], a[1] - b[1]) < 0.02D ? null : new double[]{a[0], a[1], b[0], b[1]};
	}

	private static double[] onScreen(double x, double y, double z){
		double[] clip = clip(MODEL, PROJECTION, x, y, z);
		if (clip[3] < 0.05D) return null;
		double u = (clip[0] / clip[3] + 1.0D) / 2.0D, v = (1.0D - clip[1] / clip[3]) / 2.0D;
		return u < -1 || u > 2 || v < -1 || v > 2 ? null : new double[]{u, v};
	}

	/** A place through the two matrices of the camera, not divided yet. */
	static double[] clip(FloatBuffer model, FloatBuffer projection, double x, double y, double z){
		double[] eye = times(model, x, y, z, 1.0D);
		return times(projection, eye[0], eye[1], eye[2], eye[3]);
	}

	private static double[] times(FloatBuffer m, double x, double y, double z, double w){
		double[] out = new double[4];
		for (int i = 0; i < 4; i++) out[i] = m.get(i) * x + m.get(4 + i) * y + m.get(8 + i) * z + m.get(12 + i) * w;
		return out;
	}

	/** Over the finished picture, before the HUD. */
	static void draw(Minecraft mc, ScaledResolution resolution){
		if (GraphicsCompat.isShadowPass()) return;
		double now = SlashEffects.now();
		boolean landing = start >= 0;
		double age = now - start;
		if (landing && age > SlashShapes.SPLIT_END){
			finished();
			landing = false;
		}
		boolean showBars = barsUntil > now;
		if ((!landing || line == null) && !showBars) return;
		render(mc, resolution, landing ? line : null, age, golden, strength, tint, start, showBars ? (barsUntil - now) / BARS : 0);
	}

	/**
	 * A scripted World Slash uses scene time and never starts or clears a gameplay hit.
	 *
	 * @param negative false for the cuts that follow another at once: the picture does not flash again
	 */
	public static void cinematic(Minecraft mc, ScaledResolution resolution, double age, double[] stroke, boolean negative){
		if (GraphicsCompat.isShadowPass()) return;
		if (!negative) age += DARK;
		if (age < 0 || age > SlashShapes.SPLIT_END || !AMCore.config.slashImpactFrames()) return;
		render(mc, resolution, stroke, age, true, 0.82D, VIOLET, 0, 0);
	}

	private static final float[] VIOLET = {0.62F, 0.34F, 1.0F};

	private static void render(Minecraft mc, ScaledResolution resolution, double[] stroke, double age,
			boolean golden, double strength, float[] tint, double seed, double barsLeft){
		mc.entityRenderer.setupOverlayRendering();
		double w = resolution.getScaledWidth_double(), h = resolution.getScaledHeight_double();
		int prevUnit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
		int[] prevBlend = GraphicsCompat.saveBlend();
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_DEPTH_BUFFER_BIT);
		try {
			GraphicsCompat.activeTexture(GL13.GL_TEXTURE0);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_DEPTH_TEST);
			GL11.glDepthMask(false);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glEnable(GL11.GL_BLEND);
			SlashDraw.normal();
			if (stroke != null) landed(mc, age, w, h, stroke, golden, strength, tint, seed);
			if (barsLeft > 0) bars(w, h, barsLeft);
		} finally {
			GL11.glPopAttrib();
			GraphicsCompat.activeTexture(prevUnit);
			GraphicsCompat.restoreBlend(prevBlend);
			GL11.glColor4f(1, 1, 1, 1);
		}
	}

	private static void finished(){
		start = -1.0D;
		line = null;
	}

	private static void landed(Minecraft mc, double age, double w, double h, double[] line,
			boolean golden, double strength, float[] tint, double seed){
		double ax = line[0] * w, ay = line[1] * h, bx = line[2] * w, by = line[3] * h, length = Math.hypot(bx - ax, by - ay);
		double dx = (bx - ax) / length, dy = (by - ay) / length, nx = -dy, ny = dx, mx = (ax + bx) / 2, my = (ay + by) / 2;
		double apart = SlashShapes.split(age) * strength;
		if (golden || strength > 0.9D) split(mc, w, h, mx, my, dx, dy, apart * h * (golden ? 0.045D : 0.012D), apart * h * (golden ? 0.006D : 0.002D));
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		Tessellator t = Tessellator.instance;
		boolean negative = golden && age < NEGATIVE, dark = golden && !negative && age < DARK;
		if (negative){
			GL11.glBlendFunc(GL11.GL_ONE_MINUS_DST_COLOR, GL11.GL_ZERO);
			fill(t, w, h, 1, 1, 1, 1);
			SlashDraw.normal();
			fill(t, w, h, 1, 1, 1, 0.35F);
		}else if (dark){
			fill(t, w, h, 0.02F + 0.10F * tint[0], 0.10F * tint[1], 0.10F * tint[2], 0.72F);
		}
		speedLines(t, w, h, mx, my, age, negative, golden, strength, tint, seed);
		// the cut itself, right across the screen, thinner every moment
		double reach = Math.max(w, h) * 1.2D, thin = 1.0D - SlashShapes.clamp(age / (golden ? 0.5D : 0.28D));
		if (thin > 0){
			double thick = h * (golden ? 0.035D : 0.010D) * thin * thin * strength;
			if (negative) blade(t, mx, my, dx, dy, nx, ny, reach, thick * 1.5D, 0, 0, 0, 1);
			else {
				SlashDraw.additive();
				blade(t, mx, my, dx, dy, nx, ny, reach, thick * 2.6D, tint[0], tint[1], tint[2], (float)(0.55D * thin));
				blade(t, mx, my, dx, dy, nx, ny, reach, thick, 1, 1, 1, (float)Math.min(1.0D, 0.35D + thin));
				SlashDraw.normal();
			}
		}
		GL11.glEnable(GL11.GL_TEXTURE_2D);
	}

	private static void fill(Tessellator t, double w, double h, float r, float g, float b, float a){
		t.startDrawingQuads();
		t.setColorRGBA_F(r, g, b, a);
		t.addVertex(0, h, 0);
		t.addVertex(w, h, 0);
		t.addVertex(w, 0, 0);
		t.addVertex(0, 0, 0);
		t.draw();
	}

	/** A long blade: a point at both ends. */
	private static void blade(Tessellator t, double x, double y, double dx, double dy, double nx, double ny, double reach, double half, float r, float g, float b, float a){
		t.startDrawingQuads();
		t.setColorRGBA_F(r, g, b, a);
		t.addVertex(x - dx * reach, y - dy * reach, 0);
		t.addVertex(x - nx * half, y - ny * half, 0);
		t.addVertex(x + dx * reach, y + dy * reach, 0);
		t.addVertex(x + nx * half, y + ny * half, 0);
		t.draw();
	}

	/** Wedges from the edges toward the cut. They jump twelve times a second, like drawings, not every frame. */
	private static void speedLines(Tessellator t, double w, double h, double x, double y, double age, boolean negative,
			boolean golden, double strength, float[] tint, double seed){
		double left = 1.0D - age / LINES;
		if (left <= 0) return;
		RANDOM.setSeed((long)(age * 12.0D) * 7919L + (long)(seed * 10.0D));
		int count = (int)((golden ? 64 : 22) * strength);
		double far = Math.hypot(w, h);
		t.startDrawing(GL11.GL_TRIANGLES);
		for (int i = 0; i < count; i++){
			double a = Math.PI * 2 * (i + RANDOM.nextDouble()) / count, c = Math.cos(a), s = Math.sin(a);
			double inner = 0.52D + 0.42D * RANDOM.nextDouble() + 0.35D * (1.0D - left), wide = (0.004D + 0.016D * RANDOM.nextDouble()) * (golden ? 1.0D : 0.6D);
			// an oval as wide as the screen, so that the middle stays clear
			double ix = w / 2 + (x - w / 2) * 0.3D + c * inner * w * 0.5D, iy = h / 2 + (y - h / 2) * 0.3D + s * inner * h * 0.5D;
			double ox = w / 2 + Math.cos(a - wide) * far, oy = h / 2 + Math.sin(a - wide) * far, px = w / 2 + Math.cos(a + wide) * far, py = h / 2 + Math.sin(a + wide) * far;
			float alpha = (float)(0.75D * left * (golden ? 1.0D : 0.6D));
			if (negative || i % 3 == 0) t.setColorRGBA_F(0, 0, 0, alpha);
			else t.setColorRGBA_F(0.75F + 0.25F * tint[0], 0.75F + 0.25F * tint[1], 0.75F + 0.25F * tint[2], alpha);
			t.addVertex(ix, iy, 0);
			t.addVertex(ox, oy, 0);
			t.addVertex(px, py, 0);
		}
		t.draw();
	}

	static void bars(double w, double h, double shown){
		double size = h * 0.075D * SlashShapes.easeOut(shown);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		Tessellator t = Tessellator.instance;
		t.startDrawingQuads();
		t.setColorRGBA_F(0, 0, 0, 0.92F);
		t.addVertex(0, size, 0);
		t.addVertex(w, size, 0);
		t.addVertex(w, 0, 0);
		t.addVertex(0, 0, 0);
		t.addVertex(0, h, 0);
		t.addVertex(w, h, 0);
		t.addVertex(w, h - size, 0);
		t.addVertex(0, h - size, 0);
		t.draw();
		GL11.glEnable(GL11.GL_TEXTURE_2D);
	}

	/** The picture so far, copied and drawn again as two halves that slid along the cut in opposite ways. */
	private static void split(Minecraft mc, double w, double h, double x, double y, double dx, double dy, double along, double open){
		if (along < 0.25D) return;
		copy(mc);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_BLEND);
		double nx = -dy, ny = dx, m = Math.max(w, h) * 0.1D;
		double[] screen = {-m, -m, w + m, -m, w + m, h + m, -m, h + m};
		Tessellator t = Tessellator.instance;
		for (int half = -1; half <= 1; half += 2){
			double[] part = SlashShapes.half(screen, x, y, nx * half, ny * half);
			if (part.length == 0) continue;
			double ox = dx * along * half + nx * open * half, oy = dy * along * half + ny * open * half;
			t.startDrawing(GL11.GL_TRIANGLE_FAN);
			t.setColorOpaque_F(1, 1, 1);
			for (int i = 0; i < part.length; i += 2) t.addVertexWithUV(part[i] + ox, part[i + 1] + oy, 0, part[i] / w, 1.0D - part[i + 1] / h);
			t.draw();
		}
		GL11.glEnable(GL11.GL_BLEND);
	}

	/** The picture so far, into a texture of its own that is left bound. */
	static void copy(Minecraft mc){
		if (texture == 0) texture = GL11.glGenTextures();
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
		if (textureWidth != mc.displayWidth || textureHeight != mc.displayHeight){
			textureWidth = mc.displayWidth;
			textureHeight = mc.displayHeight;
			GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB, textureWidth, textureHeight, 0, GL11.GL_RGB, GL11.GL_UNSIGNED_BYTE, (ByteBuffer)null);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
			// past the edge of the picture there is its reflection, not an empty strip
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL14.GL_MIRRORED_REPEAT);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL14.GL_MIRRORED_REPEAT);
		}
		GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, textureWidth, textureHeight);
	}
}

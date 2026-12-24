package am2.client.phase;

import am2.AMCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;

import java.nio.ByteBuffer;
import java.util.Random;

/**
 * What the passage does to the screen of whoever casts it. Opening it, a ring where the colours are negative runs out
 * from the middle; going through a surface, the picture stretches toward its edges with speed lines; inside a wall, the
 * edges of the view glow with the seal turning behind them. The option Passage_Screen_Effects leaves only that glow.
 */
final class PhaseScreen {
	static final int OPEN = 0, CROSS = 1, CLOSE = 2;
	private static final double[] LIFE = {0.80D, 0.45D, 0.55D};
	private static final int SEGMENTS = 48;

	private static double start = -1.0D;
	private static int kind;
	private static float[] tint = PhaseDraw.VIOLET;
	/** How deep in a wall the view is, 0..1, this tick and the one before. */
	private static float inside, insideBefore;
	private static int texture, textureWidth, textureHeight;
	private static final Random RANDOM = new Random();

	private PhaseScreen(){}

	static void clear(){
		start = -1.0D;
		inside = insideBefore = 0;
	}

	static void hit(int what, float[] colour){
		tint = colour;
		if (!AMCore.config.passageScreenEffects() || AMCore.config.NoGFX()) return;
		kind = what;
		start = PhaseDraw.now();
	}

	static void tick(boolean inWall, float[] colour){
		insideBefore = inside;
		inside = (float)PhaseShapes.clamp(inside + (inWall ? 0.2F : -0.14F));
		if (inWall) tint = colour;
	}

	/** How much wider the view gets. */
	static float zoom(){
		double wide = 1.0D + 0.05D * inside;
		if (start >= 0){
			double age = (PhaseDraw.now() - start) / LIFE[kind];
			// opening it, the view is drawn in for a moment before it is thrown wide
			if (age < 1) wide += kind == OPEN ? 0.14D * Math.sin(Math.PI * 2 * Math.sqrt(PhaseShapes.clamp(age)) + Math.PI) * (1.0D - age)
					: (kind == CROSS ? 0.13D : -0.06D) * PhaseShapes.bump(PhaseShapes.easeOut(age));
		}
		return (float)wide;
	}

	/** Over the finished picture, before the HUD. */
	static void draw(Minecraft mc, ScaledResolution resolution, float partial){
		double age = start < 0 ? 9.0D : PhaseDraw.now() - start;
		if (start >= 0 && age > LIFE[kind]) start = -1.0D;
		float deep = insideBefore + (inside - insideBefore) * partial;
		if (start < 0 && deep <= 0.01F || AMCore.config.NoGFX()) return;
		mc.entityRenderer.setupOverlayRendering();
		double w = resolution.getScaledWidth_double(), h = resolution.getScaledHeight_double();
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_LIGHTING_BIT);
		try {
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_DEPTH_TEST);
			GL11.glDepthMask(false);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glShadeModel(GL11.GL_SMOOTH);
			Tessellator t = Tessellator.instance;
			if (start >= 0) stretch(mc, t, w, h, age);
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			if (start >= 0 && kind == OPEN) negative(t, w, h, age);
			if (start >= 0) lines(t, w, h, age);
			double flash = start < 0 ? 0 : 1.0D - age / LIFE[kind];
			glow(t, w, h, 0.62D * deep + (kind == CLOSE ? 0.5D : 0.35D) * flash * flash);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			if (deep > 0.01F) seal(mc, t, w, h, deep);
		} finally {
			GL11.glPopAttrib();
			GL11.glColor4f(1, 1, 1, 1);
		}
	}

	/** The picture so far drawn over itself a few times, each one larger: it seems to rush past. */
	private static void stretch(Minecraft mc, Tessellator t, double w, double h, double age){
		double strength = kind == CLOSE ? 0 : 1.0D - PhaseShapes.easeOut(age / (kind == OPEN ? 0.45D : 0.40D));
		if (strength < 0.03D || AMCore.config.LowGFX()) return;
		copy(mc);
		PhaseDraw.normal();
		for (int i = 1; i <= 5; i++){
			double grow = 0.030D * i * strength, x = w * grow, y = h * grow;
			t.startDrawingQuads();
			t.setColorRGBA_F(1, 1, 1, 1.0F / (i + 1));
			t.addVertexWithUV(-x, h + y, 0, 0, 0);
			t.addVertexWithUV(w + x, h + y, 0, 1, 0);
			t.addVertexWithUV(w + x, -y, 0, 1, 1);
			t.addVertexWithUV(-x, -y, 0, 0, 1);
			t.draw();
		}
	}

	/** A ring that runs from the middle past the corners; inside it the colours are the opposite of what they are. */
	private static void negative(Tessellator t, double w, double h, double age){
		double far = Math.hypot(w, h) * 0.62D, front = far * PhaseShapes.easeOut(age / 0.42D) , back = far * 1.05D * PhaseShapes.easeOut((age - 0.07D) / 0.42D);
		if (back >= front - 0.5D) return;
		GL11.glBlendFunc(GL11.GL_ONE_MINUS_DST_COLOR, GL11.GL_ZERO);
		t.startDrawing(GL11.GL_TRIANGLE_STRIP);
		t.setColorRGBA_F(1, 1, 1, 1);
		for (int i = 0; i <= SEGMENTS; i++){
			double a = Math.PI * 2 * i / SEGMENTS, c = Math.cos(a), s = Math.sin(a);
			t.addVertex(w / 2 + c * front, h / 2 + s * front, 0);
			t.addVertex(w / 2 + c * back, h / 2 + s * back, 0);
		}
		t.draw();
		PhaseDraw.additive();
		double[] x = {1, 0, 0}, y = {0, 1, 0};
		PhaseDraw.ring(t, w / 2, h / 2, 0, x, y, front, h * 0.05D, tint, 0.35D, 0.95D);
		PhaseDraw.ring(t, w / 2, h / 2, 0, x, y, back, h * 0.03D, PhaseDraw.GOLD, 0.4D, 0.8D);
		PhaseDraw.normal();
	}

	/** Wedges from the edges toward the middle. They jump twelve times a second, like drawings, not every frame. */
	private static void lines(Tessellator t, double w, double h, double age){
		double left = 1.0D - age / LIFE[kind];
		if (left <= 0 || kind == CLOSE) return;
		RANDOM.setSeed((long)(age * 12.0D) * 7919L + (long)(start * 10.0D));
		int count = AMCore.config.LowGFX() ? 16 : kind == OPEN ? 52 : 40;
		double far = Math.hypot(w, h);
		PhaseDraw.normal();
		t.startDrawing(GL11.GL_TRIANGLES);
		for (int i = 0; i < count; i++){
			double a = Math.PI * 2 * (i + RANDOM.nextDouble()) / count, wide = 0.004D + 0.013D * RANDOM.nextDouble();
			double inner = 0.60D + 0.42D * RANDOM.nextDouble() + 0.35D * (1.0D - left);
			PhaseDraw.colour(t, i % 4 == 0 ? PhaseDraw.GOLD : tint, 0.55D, 0.8D * left);
			// an oval as wide as the screen, so that the middle stays clear
			t.addVertex(w / 2 + Math.cos(a) * inner * w * 0.5D, h / 2 + Math.sin(a) * inner * h * 0.5D, 0);
			t.addVertex(w / 2 + Math.cos(a - wide) * far, h / 2 + Math.sin(a - wide) * far, 0);
			t.addVertex(w / 2 + Math.cos(a + wide) * far, h / 2 + Math.sin(a + wide) * far, 0);
		}
		t.draw();
	}

	/** Colour at the edges of the view, nothing in its middle. */
	private static void glow(Tessellator t, double w, double h, double alpha){
		if (alpha <= 0.01D) return;
		double beat = 0.92D + 0.08D * Math.sin(PhaseDraw.now() * 5.0D);
		PhaseDraw.normal();
		t.startDrawing(GL11.GL_TRIANGLE_STRIP);
		for (int i = 0; i <= SEGMENTS; i++){
			double a = Math.PI * 2 * i / SEGMENTS, c = Math.cos(a), s = Math.sin(a);
			t.setColorRGBA_F(tint[0], tint[1], tint[2], 0);
			t.addVertex(w / 2 + c * w * 0.40D, h / 2 + s * h * 0.40D, 0);
			t.setColorRGBA_F(tint[0] * 0.42F, tint[1] * 0.42F, tint[2] * 0.42F, (float)PhaseShapes.clamp(alpha * beat));
			t.addVertex(w / 2 + c * w * 0.78D, h / 2 + s * h * 0.78D, 0);
		}
		t.draw();
	}

	/** The seal, larger than the screen, so that only its runes pass along the edges. */
	private static void seal(Minecraft mc, Tessellator t, double w, double h, float deep){
		double turn = PhaseDraw.now() * 0.35D, size = w * (0.56D + 0.10D * (1.0D - PhaseShapes.easeOut(deep)));
		PhaseDraw.additive();
		mc.getTextureManager().bindTexture(PhaseDraw.SEAL_OUTER);
		t.startDrawingQuads();
		PhaseDraw.colour(t, tint, 0.25D, 0.30D * deep);
		double c = Math.cos(turn) * size, s = Math.sin(turn) * size;
		t.addVertexWithUV(w / 2 - c + s, h / 2 - s - c, 0, 0, 0);
		t.addVertexWithUV(w / 2 - c - s, h / 2 - s + c, 0, 0, 1);
		t.addVertexWithUV(w / 2 + c - s, h / 2 + s + c, 0, 1, 1);
		t.addVertexWithUV(w / 2 + c + s, h / 2 + s - c, 0, 1, 0);
		t.draw();
		PhaseDraw.normal();
	}

	private static void copy(Minecraft mc){
		if (texture == 0) texture = GL11.glGenTextures();
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
		if (textureWidth != mc.displayWidth || textureHeight != mc.displayHeight){
			textureWidth = mc.displayWidth;
			textureHeight = mc.displayHeight;
			GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB, textureWidth, textureHeight, 0, GL11.GL_RGB, GL11.GL_UNSIGNED_BYTE, (ByteBuffer)null);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL14.GL_MIRRORED_REPEAT);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL14.GL_MIRRORED_REPEAT);
		}
		GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, textureWidth, textureHeight);
	}
}

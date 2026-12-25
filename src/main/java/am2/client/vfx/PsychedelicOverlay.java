package am2.client.vfx;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.util.Random;

/** What the Psychedelic effect puts over the screen: a coloured fog, or a web of lit threads in the stronger one. */
@SideOnly(Side.CLIENT)
public final class PsychedelicOverlay {
	private static final int FOG_WIDTH = 320, FOG_HEIGHT = 180;
	private static final ResourceLocation[] FOG = new ResourceLocation[PsychedelicFog.PHASES];

	private static final int KNOTS = 300;
	/** Colour of the lit side of the threads in each phase, green to red. */
	private static final int[] THREADS = {0x7ccf78, 0xb0cf72, 0xdcb85c, 0xe2905a, 0xdc7452, 0xe45c48, 0xee4a40};
	private static final float[] KNOT = new float[KNOTS * 3];
	private static final int[] THREAD;
	private static final float[] SCREEN = new float[KNOTS * 3];

	static {
		Random random = new Random(77);
		for (int i = 0; i < KNOTS; i++){
			// More of them far away, where they are small.
			float depth = .6f + 2.8f * (float)Math.pow(random.nextFloat(), .62);
			KNOT[i * 3] = (random.nextFloat() * 2 - 1) * 1.0f * (depth + .3f);
			KNOT[i * 3 + 1] = (random.nextFloat() * 2 - 1) * .60f * (depth + .3f);
			KNOT[i * 3 + 2] = depth;
		}
		// Each knot holds the three nearest ones.
		int[] pairs = new int[KNOTS * 6];
		int count = 0;
		for (int i = 0; i < KNOTS; i++){
			int[] near = {-1, -1, -1};
			for (int j = 0; j < KNOTS; j++){
				int at = j == i ? 3 : 0;
				while (at < 3 && near[at] >= 0 && distance(i, near[at]) <= distance(i, j)) at++;
				for (int k = 2; k > at; k--) near[k] = near[k - 1];
				if (at < 3) near[at] = j;
			}
			for (int j : near){
				boolean known = false;
				for (int k = 0; k < count && !known; k += 2) known = pairs[k] == j && pairs[k + 1] == i;
				if (known) continue;
				pairs[count++] = i;
				pairs[count++] = j;
			}
		}
		THREAD = java.util.Arrays.copyOf(pairs, count);
	}

	private PsychedelicOverlay(){
	}

	private static float distance(int a, int b){
		float x = KNOT[a * 3] - KNOT[b * 3], y = KNOT[a * 3 + 1] - KNOT[b * 3 + 1], z = KNOT[a * 3 + 2] - KNOT[b * 3 + 2];
		return x * x + y * y + z * z;
	}

	private static float seconds(){
		return (Minecraft.getSystemTime() % 3600000L) / 1000f;
	}

	/** Blending is on and the depth is not written: the caller sees to it. */
	public static void fog(int phase, float alpha, int width, int height){
		phase = Math.max(0, Math.min(PsychedelicFog.PHASES - 1, phase));
		Minecraft mc = Minecraft.getMinecraft();
		if (FOG[phase] == null){
			// Once for each phase, some 40 ms, at the moment it starts from invisible.
			DynamicTexture picture = new DynamicTexture(FOG_WIDTH, FOG_HEIGHT);
			System.arraycopy(PsychedelicFog.paint(phase, FOG_WIDTH, FOG_HEIGHT), 0, picture.getTextureData(), 0, FOG_WIDTH * FOG_HEIGHT);
			picture.updateDynamicTexture();
			FOG[phase] = mc.getTextureManager().getDynamicTextureLocation("am2_psychedelic_" + phase, picture);
		}
		mc.getTextureManager().bindTexture(FOG[phase]);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
		// It breathes and drifts inside a margin of the picture.
		float t = seconds(), margin = .07f + .02f * (float)Math.sin(t * .5f);
		float u = .045f * (float)Math.sin(t * .23f), v = .045f * (float)Math.cos(t * .31f);
		GL11.glColor4f(1, 1, 1, alpha);
		Tessellator tess = Tessellator.instance;
		tess.startDrawingQuads();
		tess.addVertexWithUV(0, height, 0, margin + u, 1 - margin + v);
		tess.addVertexWithUV(width, height, 0, 1 - margin + u, 1 - margin + v);
		tess.addVertexWithUV(width, 0, 0, 1 - margin + u, margin + v);
		tess.addVertexWithUV(0, 0, 0, margin + u, margin + v);
		tess.draw();
	}

	public static void web(int phase, float alpha, int width, int height){
		int lit = THREADS[Math.max(0, Math.min(THREADS.length - 1, phase))];
		float t = seconds(), turn = .16f * (float)Math.sin(t * .17f + phase), nod = .10f * (float)Math.sin(t * .23f);
		float cosTurn = (float)Math.cos(turn), sinTurn = (float)Math.sin(turn), cosNod = (float)Math.cos(nod), sinNod = (float)Math.sin(nod);
		for (int i = 0; i < KNOTS; i++){
			// Turns around the middle of the web, not around the eye.
			float x = KNOT[i * 3] + .05f * (float)Math.sin(t * .6f + i), y = KNOT[i * 3 + 1] + .05f * (float)Math.cos(t * .5f + 2 * i), z = KNOT[i * 3 + 2] - 2;
			float x2 = x * cosTurn + z * sinTurn, z2 = z * cosTurn - x * sinTurn;
			float y2 = y * cosNod - z2 * sinNod;
			z2 = z2 * cosNod + y * sinNod + 2;
			SCREEN[i * 3] = width * .5f + height * .75f * x2 / Math.max(.3f, z2);
			SCREEN[i * 3 + 1] = height * .5f + height * .75f * y2 / Math.max(.3f, z2);
			SCREEN[i * 3 + 2] = z2;
		}
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_LIGHTING_BIT);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glShadeModel(GL11.GL_SMOOTH);
		Tessellator tess = Tessellator.instance;
		tess.startDrawing(GL11.GL_TRIANGLES);
		int dark = shade(lit, .30f);
		for (int k = 0; k < THREAD.length; k += 2){
			int a = THREAD[k] * 3, b = THREAD[k + 1] * 3;
			float ax = SCREEN[a], ay = SCREEN[a + 1], az = SCREEN[a + 2], bx = SCREEN[b], by = SCREEN[b + 1], bz = SCREEN[b + 2];
			if (az < .35f || bz < .35f) continue;
			float dx = bx - ax, dy = by - ay, length = (float)Math.sqrt(dx * dx + dy * dy);
			if (length < .01f) continue;
			float nx = -dy / length, ny = dx / length;
			float aw = thickness(az, height), bw = thickness(bz, height);
			int aa = (int)(255 * alpha * fade(az)), ba = (int)(255 * alpha * fade(bz));
			strip(tess, ax, ay, bx, by, nx * aw, ny * aw, nx * bw, ny * bw, 0, 0, 0, 0, dark, aa, ba, lit, aa, ba);
			strip(tess, ax, ay, bx, by, 0, 0, 0, 0, -nx * aw, -ny * aw, -nx * bw, -ny * bw, lit, aa, ba, dark, aa, ba);
			// Only the near ones are wide enough for a soft side to show.
			if (az + bz > 3.4f) continue;
			strip(tess, ax, ay, bx, by, nx * aw * 1.9f, ny * aw * 1.9f, nx * bw * 1.9f, ny * bw * 1.9f, nx * aw, ny * aw, nx * bw, ny * bw, dark, 0, 0, dark, aa, ba);
			strip(tess, ax, ay, bx, by, -nx * aw, -ny * aw, -nx * bw, -ny * bw, -nx * aw * 1.9f, -ny * aw * 1.9f, -nx * bw * 1.9f, -ny * bw * 1.9f, dark, aa, ba, dark, 0, 0);
		}
		int bright = 0xffffff - (0xffffff - lit >> 2 & 0x3f3f3f);
		for (int i = 0; i < KNOTS; i++){
			float z = SCREEN[i * 3 + 2];
			if (z < .35f) continue;
			float radius = 3.4f * thickness(z, height);
			int a = (int)(255 * alpha * Math.min(1, 1.6f * fade(z)));
			for (int side = 0; side < 6; side++){
				double from = Math.PI * side / 3, to = Math.PI * (side + 1) / 3;
				tess.setColorRGBA_I(bright, Math.min(255, 2 * a));
				tess.addVertex(SCREEN[i * 3], SCREEN[i * 3 + 1], 0);
				tess.setColorRGBA_I(lit, a / 3);
				tess.addVertex(SCREEN[i * 3] + radius * Math.cos(from), SCREEN[i * 3 + 1] + radius * Math.sin(from), 0);
				tess.addVertex(SCREEN[i * 3] + radius * Math.cos(to), SCREEN[i * 3 + 1] + radius * Math.sin(to), 0);
			}
		}
		tess.draw();
		GL11.glPopAttrib();
	}

	private static float thickness(float depth, int height){
		return height * .0060f / depth;
	}

	private static float fade(float depth){
		return Math.max(.12f, Math.min(1, 1.5f - .44f * depth));
	}

	private static int shade(int colour, float by){
		int r = Math.min(255, (int)((colour >> 16 & 255) * by)), g = Math.min(255, (int)((colour >> 8 & 255) * by)), b = Math.min(255, (int)((colour & 255) * by));
		return r << 16 | g << 8 | b;
	}

	/** A band along the thread, between two offsets from its middle. */
	private static void strip(Tessellator tess, float ax, float ay, float bx, float by, float a1x, float a1y, float b1x, float b1y,
			float a2x, float a2y, float b2x, float b2y, int colour1, int alphaA1, int alphaB1, int colour2, int alphaA2, int alphaB2){
		tess.setColorRGBA_I(colour1, alphaA1);
		tess.addVertex(ax + a1x, ay + a1y, 0);
		tess.setColorRGBA_I(colour1, alphaB1);
		tess.addVertex(bx + b1x, by + b1y, 0);
		tess.setColorRGBA_I(colour2, alphaB2);
		tess.addVertex(bx + b2x, by + b2y, 0);
		tess.setColorRGBA_I(colour1, alphaA1);
		tess.addVertex(ax + a1x, ay + a1y, 0);
		tess.setColorRGBA_I(colour2, alphaB2);
		tess.addVertex(bx + b2x, by + b2y, 0);
		tess.setColorRGBA_I(colour2, alphaA2);
		tess.addVertex(ax + a2x, ay + a2y, 0);
	}
}

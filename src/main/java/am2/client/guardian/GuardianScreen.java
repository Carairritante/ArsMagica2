package am2.client.guardian;

import am2.AMCore;
import am2.cinematics.client.CombatImpactPass;
import am2.cinematics.client.CombatImpactState;
import am2.spell.flight.FlightClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;
import java.util.Random;

/**
 * What a Guardian does to the whole screen: its name when it appears, and for its heaviest blows a frame of ink, the
 * picture thrown at the viewer, speed lines from where it landed, and a darkened world while the last one gathers. Drawn
 * over the finished picture and under the HUD. Guardian_Screen_Effects leaves only the name.
 */
final class GuardianScreen {
	private static final double INK = 0.09D, PALE = 0.15D, LINES = 0.60D, NAME = 3.4D;

	private static double start = -1.0D, strength;
	private static double[] point;
	private static float[] tint = GuardianDraw.JADE;
	private static double nameStart = -1.0D;
	private static String name = "", title = "";
	private static float[] nameTint = GuardianDraw.JADE;
	private static double dark, darkBefore, darkWanted;
	private static float[] darkTint = GuardianDraw.EMBER;
	/** Where the blow is on the screen, 0..1 from the top left. */
	private static double u = 0.5D, v = 0.5D;
	private static final FloatBuffer MODEL = BufferUtils.createFloatBuffer(16), PROJECTION = BufferUtils.createFloatBuffer(16);
	private static final Random RANDOM = new Random();

	private GuardianScreen(){}

	static void clear(){
		start = nameStart = -1.0D;
		dark = darkBefore = darkWanted = 0;
		CombatImpactPass.clear();
	}

	private static boolean allowed(){
		return AMCore.config.guardianScreenEffects() && !AMCore.config.NoGFX();
	}

	/** A blow at a point of the world. Strength 0..1.2; below 0.5 it only shakes and draws a few lines. */
	static void hit(double x, double y, double z, double howStrong, float[] colour){
		// so much lands in the fight against Orathion that it would flash the screen without rest
		howStrong = OrathionEffects.bearable(howStrong);
		if (howStrong <= 0.03D) return;
		FlightClient.shake(Math.min(0.9D, 0.12D + 0.65D * howStrong));
		if (!allowed() || howStrong < 0.15D) return;
		double now = GuardianDraw.now();
		// never two flashes on top of each other
		if (start >= 0 && now - start < 0.35D && howStrong < strength * 1.3D) return;
		start = now;
		strength = Math.min(1.2D, howStrong);
		point = new double[]{x, y, z};
		tint = colour;
		u = v = 0.5D;
		if (howStrong >= 0.32D) {
			CombatImpactPass.trigger(now, CombatImpactState.Kind.BLOW, (float) Math.min(1.2D, howStrong), u, v, colour);
		}
	}

	static void name(String who, String what, float[] colour){
		// in that fight the floor has to be seen: the name goes under his bar
		if (OrathionEffects.banner(who, what, colour)) return;
		name = who;
		title = what;
		nameTint = colour;
		nameStart = GuardianDraw.now();
	}

	/** How dark the world should be, 0..1. Asked every tick. */
	static void darken(double wanted, float[] colour){
		darkBefore = dark;
		darkWanted = allowed() ? wanted : 0;
		if (wanted > 0) darkTint = colour;
		dark += Math.max(-0.06D, Math.min(0.045D, darkWanted - dark));
	}

	static float zoom(){
		if (start < 0) return 1.0F;
		double t = (GuardianDraw.now() - start) / 0.5D;
		return t >= 1 ? 1.0F : (float)(1.0D - 0.17D * strength * Math.sin(Math.PI * GuardianShapes.easeOut(t)));
	}

	/** While the world is drawn: finds out where on the screen the blow is. */
	static void project(double[] cam){
		if (start < 0 || point == null) return;
		MODEL.clear();
		PROJECTION.clear();
		GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MODEL);
		GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, PROJECTION);
		double[] eye = times(MODEL, point[0] - cam[0], point[1] - cam[1], point[2] - cam[2], 1.0D), clip = times(PROJECTION, eye[0], eye[1], eye[2], eye[3]);
		if (clip[3] < 0.05D) return;
		u = Math.max(-0.3D, Math.min(1.3D, (clip[0] / clip[3] + 1.0D) / 2.0D));
		v = Math.max(-0.3D, Math.min(1.3D, (1.0D - clip[1] / clip[3]) / 2.0D));
		CombatImpactPass.updateFocus(u, v);
	}

	private static double[] times(FloatBuffer m, double x, double y, double z, double w){
		double[] out = new double[4];
		for (int i = 0; i < 4; i++) out[i] = m.get(i) * x + m.get(4 + i) * y + m.get(8 + i) * z + m.get(12 + i) * w;
		return out;
	}

	static void draw(Minecraft mc, ScaledResolution resolution, float partial){
		double now = GuardianDraw.now(), age = start < 0 ? 9.0D : now - start, shade = GuardianShapes.lerp(darkBefore, dark, partial);
		if (age > LINES) start = -1.0D;
		if (nameStart >= 0 && now - nameStart > NAME) nameStart = -1.0D;
		boolean impactActive = CombatImpactPass.isActive(now);
		if (impactActive) {
			CombatImpactPass.draw(mc, now);
		}
		if (start < 0 && nameStart < 0 && shade < 0.01D) return;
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
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GuardianDraw.normal();
			Tessellator t = Tessellator.instance;
			if (shade >= 0.01D) vignette(t, w, h, shade, now);
			if (start >= 0) blow(t, w, h, age);
			if (nameStart >= 0) name(mc, t, w, h, now - nameStart);
		} finally {
			GL11.glPopAttrib();
			GL11.glColor4f(1, 1, 1, 1);
		}
	}

	private static void fill(Tessellator t, double x0, double y0, double x1, double y1, double r, double g, double b, double a){
		t.startDrawingQuads();
		t.setColorRGBA_F((float)r, (float)g, (float)b, (float)a);
		t.addVertex(x0, y1, 0);
		t.addVertex(x1, y1, 0);
		t.addVertex(x1, y0, 0);
		t.addVertex(x0, y0, 0);
		t.draw();
	}

	private static void blow(Tessellator t, double w, double h, double age){
		boolean heavy = strength >= 0.5D, ink = heavy && age < INK, pale = heavy && !ink && age < PALE;
		if (ink){
			// the picture turned inside out and pushed to black and white, as if drawn with ink
			GL11.glBlendFunc(GL11.GL_ONE_MINUS_DST_COLOR, GL11.GL_ZERO);
			fill(t, 0, 0, w, h, 1, 1, 1, 1);
			GL11.glBlendFunc(GL11.GL_DST_COLOR, GL11.GL_ONE);
			fill(t, 0, 0, w, h, 0.9D, 0.9D, 0.9D, 1);
			GuardianDraw.normal();
		}else if (pale) fill(t, 0, 0, w, h, 0.10D * tint[0], 0.10D * tint[1], 0.10D * tint[2], 0.62D);
		double left = 1.0D - age / LINES;
		RANDOM.setSeed((long)(age * 14.0D) * 7919L + (long)(start * 10.0D));
		int count = (int)((AMCore.config.LowGFX() ? 20 : 30 + 50 * strength));
		double far = Math.hypot(w, h) * 1.3D, x = u * w, y = v * h;
		t.startDrawing(GL11.GL_TRIANGLES);
		for (int i = 0; i < count; i++){
			double a = Math.PI * 2 * (i + RANDOM.nextDouble()) / count, wide = (0.004D + 0.018D * RANDOM.nextDouble()) * (heavy ? 1.0D : 0.55D);
			double inner = (ink ? 0.20D : 0.42D) + 0.40D * RANDOM.nextDouble() + 0.45D * (1.0D - left);
			if (ink || i % 3 == 0) t.setColorRGBA_F(0, 0, 0, (float)(ink ? 1.0D : 0.75D * left));
			else GuardianDraw.colour(t, tint, 0.55D, 0.7D * left * Math.min(1.0D, 0.4D + strength));
			t.addVertex(x + Math.cos(a) * inner * w * 0.5D, y + Math.sin(a) * inner * w * 0.5D, 0);
			t.addVertex(x + Math.cos(a - wide) * far, y + Math.sin(a - wide) * far, 0);
			t.addVertex(x + Math.cos(a + wide) * far, y + Math.sin(a + wide) * far, 0);
		}
		t.draw();
	}

	/** The world goes dark from the edges in, with the colour of what is coming. */
	private static void vignette(Tessellator t, double w, double h, double shade, double now){
		fill(t, 0, 0, w, h, 0.03D, 0.01D, 0.03D, 0.34D * shade);
		int n = 48;
		double beat = 0.9D + 0.1D * Math.sin(now * 9.0D);
		t.startDrawing(GL11.GL_TRIANGLE_STRIP);
		for (int i = 0; i <= n; i++){
			double a = Math.PI * 2 * i / n, c = Math.cos(a), s = Math.sin(a);
			t.setColorRGBA_F(darkTint[0] * 0.2F, darkTint[1] * 0.2F, darkTint[2] * 0.2F, 0);
			t.addVertex(w / 2 + c * w * 0.34D, h / 2 + s * h * 0.36D, 0);
			t.setColorRGBA_F(darkTint[0] * 0.30F, darkTint[1] * 0.30F, darkTint[2] * 0.30F, (float)(0.80D * shade * beat));
			t.addVertex(w / 2 + c * w * 0.76D, h / 2 + s * h * 0.76D, 0);
		}
		t.draw();
	}

	// ---------------------------------------------------------------- the name

	/** Black bars, a stroke of ink across the screen, and the name slammed on it letter by letter. */
	private static void name(Minecraft mc, Tessellator t, double w, double h, double age){
		double in = GuardianShapes.easeOut(age / 0.35D), out = GuardianShapes.easeIn((age - NAME + 0.45D) / 0.45D), shown = in * (1.0D - out), bar = h * 0.085D * shown;
		fill(t, 0, 0, w, bar, 0, 0, 0, 0.95D);
		fill(t, 0, h - bar, w, h, 0, 0, 0, 0.95D);
		double y = h * 0.735D, run = GuardianShapes.easeOut((age - 0.12D) / 0.30D), gone = GuardianShapes.easeIn((age - NAME + 0.5D) / 0.5D);
		if (run <= 0) return;
		stroke(t, w * gone * 1.1D - w * 0.02D, w * 1.02D * run, y, h * 0.115D, w, 0.02D, 0.015D, 0.025D, 0.90D);
		stroke(t, w * gone * 1.2D, w * 0.86D * run, y + h * 0.098D, h * 0.010D, w, nameTint[0], nameTint[1], nameTint[2], 1.0D);
		stroke(t, w * 0.14D + w * gone * 1.2D, w * run, y - h * 0.100D, h * 0.006D, w, 1.0D, 0.78D, 0.30D, 1.0D);
		FontRenderer font = mc.fontRenderer;
		String big = name.toUpperCase();
		double spacing = 1.6D, wide = 0;
		for (int i = 0; i < big.length(); i++) wide += font.getCharWidth(big.charAt(i)) + spacing;
		double scale = Math.min(h * 0.125D / 8.0D, w * 0.80D / wide), x = (w - wide * scale) / 2;
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		for (int i = 0; i < big.length(); i++){
			String c = big.substring(i, i + 1);
			double step = font.getCharWidth(big.charAt(i)) + spacing, k = (age - 0.30D - i * 0.028D) / 0.13D;
			if (k > 0 && gone < 0.6D){
				double s = scale * (1.0D + 2.2D * (1.0D - GuardianShapes.easeOut(k)));
				boolean hot = k < 1.6D;
				letter(font, c, x + step * scale / 2, y - h * 0.012D, s, hot ? 0xFFFFFF : 0xF4EBDD, GuardianShapes.clamp(k * 2) * (1 - gone), scale);
			}
			x += step * scale;
		}
		double k = GuardianShapes.easeOut((age - 0.95D) / 0.3D) * (1 - gone);
		if (k > 0.05D){
			double small = Math.min(h * 0.036D / 8.0D * 1.15D, w * 0.7D / Math.max(1, font.getStringWidth(title)));
			GL11.glPushMatrix();
			GL11.glTranslated(w / 2 + w * 0.05D * (1 - k), y + h * 0.052D, 0);
			GL11.glScaled(small, small, 1);
			int colour = (int)(k * 255) << 24 | (int)(255 * (0.35D + 0.65D * nameTint[0])) << 16 | (int)(255 * (0.35D + 0.65D * nameTint[1])) << 8 | (int)(255 * (0.35D + 0.65D * nameTint[2]));
			font.drawString(title, -font.getStringWidth(title) / 2, 0, colour);
			GL11.glPopMatrix();
		}
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GuardianDraw.normal();
		// white, for one instant, as the last letter lands
		double flash = 1.0D - Math.abs(age - 0.36D - big.length() * 0.028D) / 0.10D;
		if (flash > 0 && allowed()) fill(t, 0, y - h * 0.11D, w, y + h * 0.105D, 1, 1, 1, 0.5D * flash);
	}

	/** The game's font squeezes a capital letter to fit its accent: here the letter is whole and the accent goes over it. */
	private static void glyph(FontRenderer font, String c, int half, int colour){
		String apart = java.text.Normalizer.normalize(c, java.text.Normalizer.Form.NFD);
		String accent = apart.length() != 2 ? null : apart.charAt(1) == '\u0303' ? "~" : apart.charAt(1) == '\u0301' ? "'" : apart.charAt(1) == '\u0302' ? "^" : null;
		font.drawString(accent == null ? c : apart.substring(0, 1), -half, -4, colour);
		if (accent == null) return;
		GL11.glPushMatrix();
		GL11.glTranslated(accent.equals("'") ? 0.5D : 0, accent.equals("~") ? -4.7D : -4.2D, 0);
		GL11.glScaled(0.8D, 0.8D, 1);
		font.drawString(accent, -font.getStringWidth(accent) / 2, accent.equals("~") ? -4 : -3, colour);
		GL11.glPopMatrix();
	}

	private static void letter(FontRenderer font, String c, double x, double y, double s, int colour, double alpha, double rest){
		int a = Math.max(5, (int)(alpha * 255)) << 24, half = font.getStringWidth(c) / 2;
		GL11.glPushMatrix();
		GL11.glTranslated(x, y, 0);
		GL11.glScaled(s, s, 1);
		// a hard shadow in its colour, then the letter
		GL11.glPushMatrix();
		GL11.glTranslated(0.7D, 0.7D, 0);
		glyph(font, c, half, a | (int)(150 * nameTint[0]) << 16 | (int)(150 * nameTint[1]) << 8 | (int)(150 * nameTint[2]));
		GL11.glPopMatrix();
		glyph(font, c, half, a | colour);
		GL11.glPopMatrix();
	}

	/** A brush stroke from one side to the other: ragged, slanted at its ends. */
	private static void stroke(Tessellator t, double from, double to, double y, double half, double w, double r, double g, double b, double a){
		if (to <= from) return;
		int n = 40;
		t.startDrawing(GL11.GL_TRIANGLE_STRIP);
		t.setColorRGBA_F((float)r, (float)g, (float)b, (float)a);
		for (int i = 0; i <= n; i++){
			double k = i / (double)n, x = from + (to - from) * k, end = Math.min(1.0D, Math.min(k, 1 - k) * 9.0D);
			double top = half * (0.88D + 0.12D * GuardianShapes.hash(5, i, 1)) * (0.35D + 0.65D * end), low = half * (0.88D + 0.12D * GuardianShapes.hash(5, i, 2)) * (0.35D + 0.65D * end);
			t.addVertex(x + half * 0.35D, y - top, 0);
			t.addVertex(x - half * 0.35D, y + low, 0);
		}
		t.draw();
	}
}

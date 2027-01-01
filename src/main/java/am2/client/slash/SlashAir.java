package am2.client.slash;

import am2.AMCore;
import am2.cinematics.client.SceneShader;
import cpw.mods.fml.common.FMLLog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.nio.FloatBuffer;

/**
 * What a World Slash does to the air when it lands: for a moment the picture darkens and loses its colour, most of all
 * beside the cut, and bends along it, then everything comes back softly. It is drawn over the world and under the
 * fissure, so the cut stays the brightest and the darkest thing there is, and the caster can still be made out. It
 * never flashes. Without shaders the picture only darkens. The option Slash_Impact_Frames turns it off.
 */
final class SlashAir {
	private static final double LIFE = 1.7D;
	/** Places along the cut, as many as the shader takes. */
	static final int POINTS = 9;

	private static double start = -1.0D, strength;
	private static double[][] line;
	private static int program;
	private static boolean failed;
	private static final FloatBuffer MODEL = BufferUtils.createFloatBuffer(16), PROJECTION = BufferUtils.createFloatBuffer(16), LINE = BufferUtils.createFloatBuffer(POINTS * 2);

	private SlashAir(){}

	static void clear(){
		start = -1.0D;
		line = null;
	}

	/** A World Slash landed along these places of the world. */
	static void land(double[][] cut, double howStrong){
		if (!AMCore.config.slashImpactFrames() || howStrong <= 0.05D || cut.length < 2) return;
		start = SlashEffects.now();
		strength = Math.min(1.0D, howStrong);
		line = new double[POINTS][];
		for (int i = 0; i < POINTS; i++) line[i] = cut[(int)Math.round(i * (cut.length - 1) / (double)(POINTS - 1))];
	}

	/** Gone in a twentieth of a second, held a moment, back over more than a second. 0..1. */
	static double depth(double age){
		if (age < 0 || age >= LIFE) return 0.0D;
		if (age < 0.05D) return age / 0.05D;
		double back = SlashShapes.clamp((age - 0.30D) / (LIFE - 0.30D));
		return 1.0D - back * back * (3.0D - 2.0D * back);
	}

	/** How much the view opens as the cut lands. */
	static float zoom(){
		double age = SlashEffects.now() - start;
		return start < 0 || age > 0.6D ? 1.0F : (float)(1.0D + 0.035D * strength * Math.sin(Math.PI * SlashShapes.easeOut(age / 0.6D)));
	}

	/** While the world's last things are drawn, before any cut. */
	static void draw(Minecraft mc){
		if (start < 0) return;
		double age = SlashEffects.now() - start;
		if (age >= LIFE){
			clear();
			return;
		}
		paint(mc, line, age, strength);
	}

	/** The air round a cut of a scene, along these places of the world, this long after it landed. */
	static void paint(Minecraft mc, double[][] line, double age, double strength){
		if (am2.cinematics.client.GraphicsCompat.isShadowPass()) return;
		double depth = depth(age) * strength;
		if (depth <= 0) return;
		boolean shaderPack = am2.cinematics.client.GraphicsCompat.preferShaderPackSafeWorldPath();
		boolean seen = !shaderPack && place(line);
		int before = !shaderPack && ready() ? GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM) : 0;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_DEPTH_BUFFER_BIT);
		try {
			GL11.glDisable(GL11.GL_DEPTH_TEST);
			GL11.glDepthMask(false);
			GL11.glDisable(GL11.GL_FOG);
			if (failed || shaderPack) dark(depth);
			else {
				GL11.glDisable(GL11.GL_BLEND);
				SlashScreen.copy(mc);
				GL20.glUseProgram(program);
				GL20.glUniform1i(at("uPicture"), 0);
				GL20.glUniform2(at("uLine"), LINE);
				GL20.glUniform1f(at("uSeen"), seen ? 1.0F : 0.0F);
				double bend = 0.030D * strength * Math.exp(-age / 0.22D) + 0.005D * depth;
				GL20.glUniform4f(at("uAir"), (float)(0.46D * depth), (float)(0.85D * depth), (float)bend, (float)mc.displayWidth / Math.max(1, mc.displayHeight));
				Tessellator t = Tessellator.instance;
				t.startDrawingQuads();
				t.addVertexWithUV(-1, -1, 0, 0, 0);
				t.addVertexWithUV(1, -1, 0, 1, 0);
				t.addVertexWithUV(1, 1, 0, 1, 1);
				t.addVertexWithUV(-1, 1, 0, 0, 1);
				t.draw();
			}
		} finally {
			if (!failed && !shaderPack) GL20.glUseProgram(before);
			GL11.glDepthMask(true);
			GL11.glPopAttrib();
			am2.cinematics.client.GraphicsCompat.normalBlend();
		}
	}

	private static int at(String name){
		return GL20.glGetUniformLocation(program, name);
	}

	private static boolean ready(){
		if (failed) return false;
		if (program != 0) return true;
		try {
			program = SceneShader.compile("slash_air");
			return true;
		} catch (Throwable e){
			FMLLog.warning("[slash] no shader for the air round a cut, it will only darken: %s", e);
			failed = true;
			return false;
		}
	}

	private static void dark(double depth){
		GL11.glMatrixMode(GL11.GL_PROJECTION);
		GL11.glPushMatrix();
		GL11.glLoadIdentity();
		GL11.glMatrixMode(GL11.GL_MODELVIEW);
		GL11.glPushMatrix();
		GL11.glLoadIdentity();
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glEnable(GL11.GL_BLEND);
		SlashDraw.normal();
		Tessellator t = Tessellator.instance;
		t.startDrawingQuads();
		t.setColorRGBA_F(0, 0, 0, (float)(0.45D * depth));
		t.addVertex(-1, -1, 0);
		t.addVertex(1, -1, 0);
		t.addVertex(1, 1, 0);
		t.addVertex(-1, 1, 0);
		t.draw();
		GL11.glPopMatrix();
		GL11.glMatrixMode(GL11.GL_PROJECTION);
		GL11.glPopMatrix();
		GL11.glMatrixMode(GL11.GL_MODELVIEW);
	}

	/** Finds the cut on the screen. False when a part of it is behind the camera. */
	private static boolean place(double[][] line){
		MODEL.clear();
		PROJECTION.clear();
		GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MODEL);
		GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, PROJECTION);
		LINE.clear();
		boolean seen = true;
		for (double[] p : line){
			double[] at = SlashScreen.clip(MODEL, PROJECTION, p[0] - SlashDraw.renderX(), p[1] - SlashDraw.renderY(), p[2] - SlashDraw.renderZ());
			if (at[3] < 0.05D) seen = false;
			else at = new double[]{at[0] / at[3], at[1] / at[3]};
			LINE.put((float)(at[0] / 2 + 0.5D)).put((float)(at[1] / 2 + 0.5D));
		}
		LINE.flip();
		return seen;
	}
}

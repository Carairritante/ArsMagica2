package am2.client.guardian;

import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;

import java.nio.IntBuffer;

/**
 * The films of FireFilm on the graphics card. They are made in the background when the first world is seen, which takes a
 * few seconds; until then FireInk draws flat flames. Their colours are light with how much it hides, so that thin fire
 * only shines and thick fire covers what is behind it.
 */
final class FireSheet {
	static final int FLAME = 0, BALL = 1, SKIN = 2;
	static final int FLAMES = 64, BALLS = 48;
	private static final int FLAME_WIDE = 128, FLAME_TALL = 256, FLAME_COLS = 16, BALL_WIDE = 96, BALL_COLS = 8, SKIN_WIDE = 256, HUES = 3;

	private static final int[][] TEXTURES = new int[3][HUES];
	/** What the background has made and the card does not have yet. */
	private static final IntBuffer[][] READY = new IntBuffer[3][HUES];
	private static boolean asked;
	private static volatile boolean made;

	private FireSheet(){}

	/** Whether they can be drawn. The first time it is asked they begin to be made. */
	static boolean ready(){
		if (!asked){
			asked = true;
			Thread maker = new Thread("AM2 fire"){
				@Override
				public void run(){
					try {
						make();
						made = true;
					} catch (Throwable e){
						am2.LogHelper.error("The fire could not be made, it stays flat: %s", e);
					}
				}
			};
			maker.setDaemon(true);
			maker.setPriority(Thread.MIN_PRIORITY);
			maker.start();
		}
		return made;
	}

	private static void make(){
		FireFilm skin = FireFilm.skin(SKIN_WIDE), ball = FireFilm.ball(BALL_WIDE, BALLS), flame = FireFilm.flame(FLAME_WIDE, FLAME_TALL, FLAMES);
		for (int hue = 0; hue < HUES; hue++){
			READY[SKIN][hue] = sheet(skin, 1, hue, SKIN);
			READY[BALL][hue] = sheet(ball, BALL_COLS, hue, BALL);
			READY[FLAME][hue] = sheet(flame, FLAME_COLS, hue, FLAME);
		}
	}

	private static IntBuffer sheet(FireFilm f, int cols, int hue, int kind){
		int w = f.wide * cols, rows = f.frames / cols;
		int[] line = new int[w];
		IntBuffer out = BufferUtils.createIntBuffer(w * f.tall * rows);
		for (int r = 0; r < rows; r++) for (int y = 0; y < f.tall; y++){
			for (int x = 0; x < w; x++){
				int n = r * cols + x / f.wide, k = y * f.wide + x % f.wide;
				line[x] = kind == BALL ? FireFilm.cloud(hue, f.heat[n][k], f.soot[n][k], f.light[n][k]) : FireFilm.colour(hue, f.heat[n][k], f.soot[n][k]);
			}
			out.put(line);
		}
		out.flip();
		return out;
	}

	private static int texture(int kind, int hue){
		if (READY[kind][hue] != null){
			IntBuffer data = READY[kind][hue];
			READY[kind][hue] = null;
			int id = GL11.glGenTextures(), wide = kind == SKIN ? SKIN_WIDE : kind == BALL ? BALL_WIDE * BALL_COLS : FLAME_WIDE * FLAME_COLS, wrap = kind == SKIN ? GL11.GL_REPEAT : GL12.GL_CLAMP_TO_EDGE;
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, wrap);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, wrap);
			// smaller ones than this would mix the pictures
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, kind == SKIN ? 6 : 3);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_GENERATE_MIPMAP, GL11.GL_TRUE);
			GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
			GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
			GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
			GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
			GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, wide, data.capacity() / wide, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, data);
			TEXTURES[kind][hue] = id;
		}
		return TEXTURES[kind][hue];
	}

	/** From here to end() the fire of one colour can be drawn, in batches with a texture, whatever the state was. */
	static void begin(){
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_DEPTH_BUFFER_BIT);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glDisable(GL11.GL_CULL_FACE);
		// fog would colour what is empty too
		GL11.glDisable(GL11.GL_FOG);
		GL11.glShadeModel(GL11.GL_SMOOTH);
		GL11.glDepthMask(false);
		GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
	}

	static void use(int kind, int hue){
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture(kind, hue));
	}

	/** Only shines from now on: it hides nothing. */
	static void shine(){
		GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
	}

	static void end(){
		GL11.glPopAttrib();
	}

	/** How much of it is there, 0..1: light and what it hides alike. */
	static void much(Tessellator t, double k){
		float f = (float)GuardianShapes.clamp(k);
		t.setColorRGBA_F(f, f, f, f);
	}

	/** left, top, right, bottom of a picture on its sheet. */
	static double[] picture(int kind, int n){
		int cols = kind == BALL ? BALL_COLS : FLAME_COLS, rows = (kind == BALL ? BALLS : FLAMES) / cols, c = n % cols, r = n / cols;
		return new double[]{c / (double)cols, r / (double)rows, (c + 1) / (double)cols, (r + 1) / (double)rows};
	}
}

package am2.client.vfx;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.ByteBuffer;
import java.util.Random;

/** The three drawings of the Tornado, made in code the first time one is seen. They repeat without seams. */
@SideOnly(Side.CLIENT)
final class TornadoTextures {
	/** Streaks of dense dust; soft heaps of cloud; torn threads of vapour on nothing. */
	static final int WALL = 0, CLOUD = 1, WISP = 2;
	static final int SIZE = 256;

	private static final int[] ids = new int[3];

	private TornadoTextures() {}

	static void bind(int which) {
		if (ids[which] == 0) ids[which] = upload(pixels(which));
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, ids[which]);
	}

	/** Smooth noise that repeats every px by py cells. */
	private static float[] noise(Random random, int px, int py) {
		float[] cells = new float[px * py], out = new float[SIZE * SIZE];
		for (int i = 0; i < cells.length; i++) cells[i] = random.nextFloat();
		for (int y = 0; y < SIZE; y++) {
			double fy = y * py / (double) SIZE;
			int y0 = (int) fy, y1 = (y0 + 1) % py;
			double ky = fy - y0;
			ky = ky * ky * (3 - 2 * ky);
			for (int x = 0; x < SIZE; x++) {
				double fx = x * px / (double) SIZE;
				int x0 = (int) fx, x1 = (x0 + 1) % px;
				double kx = fx - x0;
				kx = kx * kx * (3 - 2 * kx);
				double a = cells[y0 * px + x0] + (cells[y0 * px + x1] - cells[y0 * px + x0]) * kx, b = cells[y1 * px + x0] + (cells[y1 * px + x1] - cells[y1 * px + x0]) * kx;
				out[y * SIZE + x] = (float) (a + (b - a) * ky);
			}
		}
		return out;
	}

	/** Shade in the first half of the answer, how solid it is in the second, both 0 to 1. */
	static float[] pixels(int which) {
		Random random = new Random(71L + which);
		int px = which == CLOUD ? 5 : which == WALL ? 4 : 2, py = which == CLOUD ? 5 : which == WALL ? 9 : 11;
		float[] sum = new float[SIZE * SIZE];
		float gain = 1, total = 0;
		for (int o = 0; o < 5; o++) {
			float[] n = noise(random, px << o, py << o);
			for (int i = 0; i < sum.length; i++) sum[i] += gain * (which == CLOUD ? Math.abs(2 * n[i] - 1) : n[i]);
			total += gain;
			gain *= 0.55f;
			if (py << (o + 1) > SIZE) break;
		}
		float[] out = new float[2 * SIZE * SIZE];
		for (int i = 0; i < sum.length; i++) {
			double n = sum[i] / total;
			if (which == WALL) {
				double k = step((n - 0.26) / 0.48);
				out[i] = (float) (0.56 + 0.44 * k);
				out[sum.length + i] = (float) (0.86 + 0.14 * k);
			} else if (which == CLOUD) {
				double k = step((n - 0.22) / 0.42);
				out[i] = (float) (0.58 + 0.42 * k);
				out[sum.length + i] = (float) (0.84 + 0.16 * k);
			} else {
				out[i] = 1f;
				out[sum.length + i] = (float) step((n - 0.52) / 0.20);
			}
		}
		return out;
	}

	private static double step(double x) {
		double k = Math.max(0, Math.min(1, x));
		return k * k * (3 - 2 * k);
	}

	private static int upload(float[] p) {
		int id = GL11.glGenTextures(), size = SIZE;
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_REPEAT);
		// each level is the one before at half the size, down to one point
		for (int level = 0; ; level++) {
			ByteBuffer b = BufferUtils.createByteBuffer(size * size * 4);
			int n = size * size;
			for (int i = 0; i < n; i++) {
				byte shade = (byte) Math.round(p[i] * 255);
				b.put(shade).put(shade).put(shade).put((byte) Math.round(p[n + i] * 255));
			}
			b.flip();
			GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
			GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
			GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
			GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
			GL11.glTexImage2D(GL11.GL_TEXTURE_2D, level, GL11.GL_RGBA, size, size, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, b);
			if (size == 1) return id;
			int half = size / 2;
			float[] q = new float[2 * half * half];
			for (int part = 0; part < 2; part++) for (int y = 0; y < half; y++) for (int x = 0; x < half; x++) {
				int at = part * n + 2 * y * size + 2 * x;
				q[part * half * half + y * half + x] = (p[at] + p[at + 1] + p[at + size] + p[at + size + 1]) / 4;
			}
			p = q;
			size = half;
		}
	}
}

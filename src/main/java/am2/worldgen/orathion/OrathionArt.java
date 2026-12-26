package am2.worldgen.orathion;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.nio.ByteBuffer;

/**
 * The pictures of the sky, painted by code: nebula, clouds and planets. They are painted once, on a
 * thread of their own, and handed to the video card a piece per frame, so nothing stops.
 */
@SideOnly(Side.CLIENT)
final class OrathionArt {
	static final int FACE = 512, CLOUD = 512, PLANET = 256, KINDS = 5;
	/** The sky's six sides, the sheet of clouds, one puff and the planets. */
	private static final int COUNT = 6 + 2 + KINDS;
	static final int SHEET = 6, PUFF = 7, PLANETS = 8;

	private static final int[][] PAINTED = new int[COUNT][];
	private static final int[] TEXTURE = new int[COUNT];
	private static volatile int painted;
	private static int loaded;
	private static Thread painter;

	private OrathionArt(){
	}

	/** Call every frame with the game's drawing context. True when every picture can be used. */
	static boolean ready(){
		if (loaded == COUNT) return true;
		if (painter == null){
			painter = new Thread("AM2 Orathion sky") {
				@Override
				public void run(){
					for (int i = 0; i < COUNT; i++){
						PAINTED[i] = i < 6 ? face(i) : i == SHEET ? sheet() : i == PUFF ? puff() : planet(i - PLANETS);
						painted = i + 1;
					}
				}
			};
			painter.setDaemon(true);
			painter.setPriority(Thread.MIN_PRIORITY);
			painter.start();
		}
		if (loaded < painted){
			TEXTURE[loaded] = load(PAINTED[loaded], size(loaded), loaded == SHEET);
			PAINTED[loaded++] = null;
		}
		return loaded == COUNT;
	}

	private static int size(int i){
		return i < 6 ? FACE : i == SHEET ? CLOUD : i == PUFF ? 128 : PLANET;
	}

	static void bind(int picture){
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, TEXTURE[picture]);
	}

	private static int load(int[] pixels, int size, boolean repeat){
		ByteBuffer data = BufferUtils.createByteBuffer(size * size * 4);
		for (int p : pixels) data.put((byte)(p >> 16)).put((byte)(p >> 8)).put((byte)p).put((byte)(p >>> 24));
		data.flip();
		int id = GL11.glGenTextures(), edge = repeat ? GL11.GL_REPEAT : GL12.GL_CLAMP_TO_EDGE;
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, edge);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, edge);
		GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
		GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
		GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
		GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
		GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, size, size, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, data);
		return id;
	}

	// ---------------------------------------------------------------- the sky

	/** Where a point of one side of the sky looks; u and v go from -1 to 1. */
	static void direction(int face, double u, double v, double[] out){
		switch (face){
		case 0: out[0] = 1; out[1] = v; out[2] = u; break;
		case 1: out[0] = -1; out[1] = v; out[2] = -u; break;
		case 2: out[0] = u; out[1] = 1; out[2] = v; break;
		case 3: out[0] = u; out[1] = -1; out[2] = -v; break;
		case 4: out[0] = -u; out[1] = v; out[2] = 1; break;
		default: out[0] = u; out[1] = v; out[2] = -1;
		}
	}

	private static final float[] ZENITH = { .020F, .014F, .062F }, MIDDLE = { .070F, .042F, .180F }, LOW = { .205F, .115F, .350F };
	/** The horizon: the colour that swallows everything far away. */
	static final float[] HAZE = { .335F, .215F, .505F };

	private static int[] face(int face){
		int[] out = new int[FACE * FACE];
		double[] d = new double[3];
		float[] c = new float[3];
		for (int j = 0; j < FACE; j++)
			for (int i = 0; i < FACE; i++){
				// The edges of the picture fall on the edges of the cube, so the seams match.
				direction(face, 2.0 * i / (FACE - 1) - 1, 2.0 * j / (FACE - 1) - 1, d);
				double n = Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]);
				sky((float)(d[0] / n), (float)(d[1] / n), (float)(d[2] / n), c);
				// A little grain hides the steps between dark colours.
				float grain = (hash(i, j, face, 3) - .5F) * 1.6F / 255;
				out[j * FACE + i] = rgb(c[0] + grain, c[1] + grain, c[2] + grain);
			}
		return out;
	}

	private static void sky(float x, float y, float z, float[] c){
		float up = Math.max(0, y);
		for (int k = 0; k < 3; k++)
			c[k] = up < .16F ? mix(HAZE[k], LOW[k], smooth(0, .16F, up)) : up < .45F ? mix(LOW[k], MIDDLE[k], smooth(.16F, .45F, up)) : mix(MIDDLE[k], ZENITH[k], smooth(.45F, .95F, up));
		if (y > -.02F){
			float bx = fbm(x * 1.7F + 5, y * 1.7F, z * 1.7F, 11, 4) - .5F, by = fbm(x * 1.7F, y * 1.7F + 9, z * 1.7F, 12, 4) - .5F;
			float a = x * 2.1F + 1.5F * bx, b = y * 2.1F + 1.5F * by, e = z * 2.1F + 1.2F * (bx - by);
			float body = smooth(.44F, .78F, fbm(a, b, e, 13, 6));
			float thread = 1 - Math.abs(2 * fbm(a * 1.6F, b * 1.6F, e * 1.6F, 14, 5) - 1);
			thread = smooth(.80F, 1, thread) * smooth(.40F, .66F, fbm(a * .8F, b * .8F, e * .8F, 15, 3));
			float blue = smooth(.42F, .62F, fbm(x * 1.3F + 3, y * 1.3F, z * 1.3F, 16, 3));
			float dark = smooth(.50F, .72F, fbm(a * 1.3F + 7, b * 1.3F, e * 1.3F, 17, 5));
			float place = smooth(-.02F, .2F, y);
			float glow = place * (body * .85F + thread * .45F) * (1 - .75F * dark);
			c[0] += glow * mix(.40F, .10F, blue);
			c[1] += glow * mix(.10F, .20F, blue);
			c[2] += glow * mix(.52F, .55F, blue);
			float core = place * body * thread * (1 - dark);
			c[0] += .42F * core;
			c[1] += .24F * core;
			c[2] += .34F * core;
		}
		if (y < .05F){
			// The sea of clouds that never ends, seen from above; far away it is only haze.
			float depth = Math.max(.03F, -y);
			float px = 1.5F * x / depth, pz = 1.5F * z / depth;
			float bank = lumps(px, pz), light = bank - lumps(px + .16F, pz + .16F);
			float shape = smooth(.22F, .80F, bank);
			float near = smooth(.035F, .20F, depth);
			for (int k = 0; k < 3; k++){
				float cloud = mix(k == 0 ? .185F : k == 1 ? .110F : .310F, k == 0 ? .52F : k == 1 ? .385F : .68F, shape) + .45F * light * (k == 1 ? .8F : 1);
				c[k] = mix(c[k], cloud, near);
			}
		}
	}

	/** Noise folded upwards: round heaps with dark creases between them, like clouds from above. */
	private static float lumps(float x, float z){
		float sum = 0, size = .5F, all = 0, bent = 1.1F * (fbm(x * .5F, 3, z * .5F, 22, 3) - .5F);
		x += bent;
		z -= bent;
		for (int o = 0; o < 5; o++){
			sum += size * Math.abs(2 * noise(x, o * 3.3F, z, 23 + o) - 1);
			all += size;
			size *= .52F;
			x = x * 2.03F + 7.1F;
			z = z * 2.03F + 5.3F;
		}
		return .55F * clamp(1.7F * sum / all) + .45F * smooth(.3F, .7F, fbm(x * .02F, 1, z * .02F, 24, 3));
	}

	// ---------------------------------------------------------------- the clouds near the disc

	/** One sheet of cloud that repeats without a seam. */
	private static int[] sheet(){
		int[] out = new int[CLOUD * CLOUD];
		float[] thick = new float[CLOUD * CLOUD];
		for (int j = 0; j < CLOUD; j++)
			for (int i = 0; i < CLOUD; i++){
				float u = 6F * i / CLOUD, v = 6F * j / CLOUD;
				float bu = tiled(u, v, 31, 3) - .5F, bv = tiled(u, v, 32, 3) - .5F;
				float heaps = clamp(1.75F * folded(u + .8F * bu, v + .8F * bv, 34, 6));
				thick[j * CLOUD + i] = .5F * heaps + .5F * smooth(.28F, .72F, tiled(u + 1.1F * bu, v + 1.1F * bv, 33, 4));
			}
		for (int j = 0; j < CLOUD; j++)
			for (int i = 0; i < CLOUD; i++){
				float t = thick[j * CLOUD + i], beside = thick[(j + 8 & CLOUD - 1) * CLOUD + (i + 8 & CLOUD - 1)];
				float light = clamp(.46F + 2.6F * (t - beside) + 1.2F * (t - .45F));
				out[j * CLOUD + i] = (int)(255 * smooth(.30F, .60F, t)) << 24 | rgb(mix(.42F, 1, light), mix(.32F, .96F, light), mix(.62F, 1, light)) & 0xffffff;
			}
		return out;
	}

	private static float tiled(float u, float v, int seed, int count){
		return tiled(u, v, seed, count, false);
	}

	private static float folded(float u, float v, int seed, int count){
		return tiled(u, v, seed, count, true);
	}

	private static float tiled(float u, float v, int seed, int count, boolean fold){
		float sum = 0, size = .5F, all = 0;
		int period = 6;
		for (int o = 0; o < count; o++){
			int i = (int)Math.floor(u), j = (int)Math.floor(v);
			float a = smooth(0, 1, u - i), b = smooth(0, 1, v - j);
			int i0 = Math.floorMod(i, period), i1 = Math.floorMod(i + 1, period), j0 = Math.floorMod(j, period), j1 = Math.floorMod(j + 1, period);
			float n = mix(mix(hash(i0, j0, o, seed), hash(i1, j0, o, seed), a), mix(hash(i0, j1, o, seed), hash(i1, j1, o, seed), a), b);
			sum += size * (fold ? Math.abs(2 * n - 1) : n);
			all += size;
			size *= .5F;
			u *= 2;
			v *= 2;
			period *= 2;
		}
		return sum / all;
	}

	/** A round, torn piece of cloud. */
	private static int[] puff(){
		int n = 128;
		int[] out = new int[n * n];
		for (int j = 0; j < n; j++)
			for (int i = 0; i < n; i++){
				float x = 2F * i / (n - 1) - 1, y = 2F * j / (n - 1) - 1, r = (float)Math.sqrt(x * x + y * y);
				float torn = fbm(x * 2.2F + 4, y * 2.2F, 0, 41, 5);
				float alpha = smooth(1, .15F, r) * smooth(.22F, .72F, torn + .35F * (1 - r));
				float light = clamp(.55F + .35F * y + 1.2F * (torn - .5F));
				out[j * n + i] = (int)(255 * alpha) << 24 | rgb(mix(.42F, 1, light), mix(.32F, .96F, light), mix(.62F, 1, light)) & 0xffffff;
			}
		return out;
	}

	// ---------------------------------------------------------------- planets, all of them dead

	/** 0 grey moon, 1 pale gas, 2 icy blue, 3 cracked by fire, 4 violet. */
	private static int[] planet(int kind){
		int[] out = new int[PLANET * PLANET];
		float lx = -.52F, ly = .55F, lz = .65F, turn = .6F + kind, co = (float)Math.cos(turn), si = (float)Math.sin(turn), at = 13.7F + 5 * kind;
		for (int j = 0; j < PLANET; j++)
			for (int i = 0; i < PLANET; i++){
				float x = (2F * i / (PLANET - 1) - 1) * 1.14F, y = (2F * j / (PLANET - 1) - 1) * 1.14F, r = (float)Math.sqrt(x * x + y * y);
				float rimR = kind == 3 ? 1 : kind == 2 ? .45F : .72F, rimG = kind == 3 ? .45F : kind == 2 ? .75F : .58F, rimB = kind == 3 ? .15F : 1;
				if (r >= 1){
					float halo = clamp(1 - (r - 1) / .14F);
					float lit = .3F + .7F * clamp((x * lx + y * ly) / r);
					out[j * PLANET + i] = (int)(150 * halo * halo * halo * lit) << 24 | rgb(rimR, rimG, rimB) & 0xffffff;
					continue;
				}
				float z = (float)Math.sqrt(1 - r * r);
				float qx = x * co + z * si + at, qy = y + 21.3F, qz = -x * si + z * co + 9.1F;
				float h = fbm(qx * 2.2F, qy * 2.2F, qz * 2.2F, 51, 6), e = .02F, bump = kind == 1 || kind == 2 ? 0 : 9;
				float nx = x, ny = y, nz = z;
				if (bump > 0){
					nx -= bump * (fbm((qx + e * co) * 2.2F, qy * 2.2F, (qz - e * si) * 2.2F, 51, 6) - h);
					ny -= bump * (fbm(qx * 2.2F, (qy + e) * 2.2F, qz * 2.2F, 51, 6) - h);
					float n = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
					nx /= n;
					ny /= n;
					nz /= n;
				}
				float band = qy * 7 + 2.2F * fbm(qx * 3, qy * 3, qz * 3, 52, 4);
				float t = clamp(.5F + .4F * (float)Math.sin(band) + .2F * (float)Math.sin(band * 2.7F + 1));
				float a = smooth(.3F, .7F, h), cr, cg, cb;
				if (kind == 0){ cr = mix(.20F, .66F, a); cg = mix(.19F, .63F, a); cb = mix(.22F, .62F, a); }
				else if (kind == 1){ cr = mix(.62F, .98F, t); cg = mix(.36F, .82F, t); cb = mix(.22F, .60F, t); }
				else if (kind == 2){ cr = mix(.08F, .55F, t); cg = mix(.36F, .90F, t); cb = mix(.50F, .90F, t); }
				else if (kind == 3){ cr = mix(.10F, .42F, a); cg = mix(.05F, .16F, a); cb = mix(.05F, .10F, a); }
				else { cr = mix(.26F, .78F, a); cg = mix(.10F, .42F, a); cb = mix(.44F, .86F, a); }
				float day = Math.max(0, nx * lx + ny * ly + nz * lz), edge = (1 - z) * (1 - z) * (1 - z) * (.2F + day);
				float shine = 1.15F * day + .045F, crack = 0;
				if (kind == 3) crack = smooth(.035F, 0, Math.abs(fbm(qx * 3.6F + 9, qy * 3.6F, qz * 3.6F, 53, 5) - .5F));
				out[j * PLANET + i] = (int)(255 * smooth(1, .985F, r)) << 24
						| rgb(cr * shine + edge * rimR + crack, cg * shine + edge * rimG + .42F * crack, cb * shine + edge * rimB + .1F * crack) & 0xffffff;
			}
		return out;
	}

	// ---------------------------------------------------------------- noise

	private static float fbm(float x, float y, float z, int seed, int count){
		float sum = 0, size = .5F, all = 0;
		for (int o = 0; o < count; o++){
			sum += size * noise(x, y, z, seed + 101 * o);
			all += size;
			size *= .5F;
			x = x * 2.03F + 7.1F;
			y = y * 2.03F + 3.7F;
			z = z * 2.03F + 5.3F;
		}
		return sum / all;
	}

	private static float noise(float x, float y, float z, int seed){
		int i = (int)Math.floor(x), j = (int)Math.floor(y), k = (int)Math.floor(z);
		float u = smooth(0, 1, x - i), v = smooth(0, 1, y - j), w = smooth(0, 1, z - k);
		return mix(mix(mix(hash(i, j, k, seed), hash(i + 1, j, k, seed), u), mix(hash(i, j + 1, k, seed), hash(i + 1, j + 1, k, seed), u), v),
				mix(mix(hash(i, j, k + 1, seed), hash(i + 1, j, k + 1, seed), u), mix(hash(i, j + 1, k + 1, seed), hash(i + 1, j + 1, k + 1, seed), u), v), w);
	}

	static float hash(int x, int y, int z, int seed){
		int h = x * 374761393 + y * 668265263 + z * 1440662683 + seed * 1274126177;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xffffff) / (float)0x1000000;
	}

	static float smooth(float from, float to, float v){
		float t = clamp((v - from) / (to - from));
		return t * t * (3 - 2 * t);
	}

	static float mix(float a, float b, float t){
		return a + (b - a) * t;
	}

	static float clamp(float v){
		return Math.max(0, Math.min(1, v));
	}

	private static int rgb(float r, float g, float b){
		return 0xff000000 | (int)(255 * clamp(r) + .5F) << 16 | (int)(255 * clamp(g) + .5F) << 8 | (int)(255 * clamp(b) + .5F);
	}
}

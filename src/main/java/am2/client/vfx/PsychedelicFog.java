package am2.client.vfx;

/** The coloured fog of the Psychedelic effect, computed instead of stored. Pure numbers: no GL or world state. */
final class PsychedelicFog {
	static final int PHASES = 5;
	private static final int ROSE = 0xff7a98, VIOLET = 0xb4acff, GREEN = 0xb6f58c, YELLOW = 0xffee8c, ORANGE = 0xffab66;
	/** Colours of each phase, from the low to the high parts of the slow noise. */
	private static final int[][] COLOURS = {
			{ROSE, ROSE, VIOLET, GREEN, YELLOW},
			{ORANGE, YELLOW, GREEN, VIOLET, ROSE},
			{ORANGE, ORANGE, YELLOW, GREEN, ROSE},
			{ORANGE, ROSE, VIOLET, ROSE, GREEN},
			{GREEN, YELLOW, ORANGE, YELLOW, GREEN}};

	private PsychedelicFog(){
	}

	/** ARGB picture of one phase. */
	static int[] paint(int phase, int width, int height){
		int[] pixels = new int[width * height];
		int seed = 7919 * (phase + 1);
		float[] rgb = new float[3], high = new float[3];
		for (int j = 0; j < height; j++){
			for (int i = 0; i < width; i++){
				float x = 5.2f * i / height, y = 5.2f * j / height;
				// A slight bend turns clouds into wisps; they lean to one side, as if blown.
				float bendX = layers(x * .7f, y * .7f, seed + 1, 4) - .5f, bendY = layers(x * .7f, y * .7f, seed + 2, 4) - .5f;
				float a = x + 1.1f * bendX, b = y + 1.1f * bendY;
				float along = .72f * a - .69f * b, across = .69f * a + .72f * b;
				float body = smooth(.34f, .72f, layers(along * .62f, across * 1.15f, seed + 3, 6));
				float wisps = wisps(along * .5f, across * 1.05f, seed + 4);
				float place = smooth(.46f, .74f, layers(x * .55f, y * .55f, seed + 5, 3));
				float vein = smooth(.45f, .95f, wisps) * (.3f + .7f * place);
				float core = smooth(.80f, 1.12f, wisps) * place;

				float tone = clamp((layers(x * .42f + bendX, y * .42f + bendY, seed + 6, 3) - .26f) / .48f) * (COLOURS[phase].length - 1.001f);
				int low = (int)tone;
				split(COLOURS[phase][low], rgb);
				split(COLOURS[phase][low + 1], high);
				float mix = tone - low, light = .20f * (1 - body) + .12f * vein + .62f * core * core;
				int argb = 0;
				for (int c = 0; c < 3; c++){
					float v = rgb[c] + (high[c] - rgb[c]) * mix;
					argb = argb << 8 | (int)(255 * clamp(v + (1 - v) * light));
				}
				float alpha = .27f + .30f * body + .30f * vein + .30f * core;
				pixels[j * width + i] = (int)(255 * clamp(alpha)) << 24 | argb;
			}
		}
		return pixels;
	}

	private static void split(int colour, float[] out){
		out[0] = (colour >> 16 & 255) / 255f;
		out[1] = (colour >> 8 & 255) / 255f;
		out[2] = (colour & 255) / 255f;
	}

	/** Noise folded at its middle in every layer: thin bright threads with soft sides. */
	private static float wisps(float x, float y, int seed){
		float sum = 0, size = .5f, all = 0, before = 1;
		for (int i = 0; i < 6; i++){
			float fold = 1 - Math.abs(2 * noise(x, y, seed + 103 * i) - 1);
			fold *= fold;
			sum += size * fold * before;
			all += size;
			before = clamp(.35f + fold);
			size *= .58f;
			float turned = 1.62f * x - 1.18f * y;
			y = 1.18f * x + 1.62f * y;
			x = turned;
		}
		return 1.45f * sum / all;
	}

	private static float layers(float x, float y, int seed, int count){
		float sum = 0, size = .5f, all = 0;
		for (int i = 0; i < count; i++){
			sum += size * noise(x, y, seed + 101 * i);
			all += size;
			size *= .5f;
			// Turned a little each time, or the grid shows.
			float turned = 1.62f * x - 1.18f * y;
			y = 1.18f * x + 1.62f * y;
			x = turned;
		}
		return sum / all;
	}

	private static float noise(float x, float y, int seed){
		int i = (int)Math.floor(x), j = (int)Math.floor(y);
		float u = smooth(0, 1, x - i), v = smooth(0, 1, y - j);
		float top = hash(i, j, seed) * (1 - u) + hash(i + 1, j, seed) * u;
		float low = hash(i, j + 1, seed) * (1 - u) + hash(i + 1, j + 1, seed) * u;
		return top * (1 - v) + low * v;
	}

	private static float hash(int x, int y, int seed){
		int h = x * 374761393 + y * 668265263 + seed * 1274126177;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xffffff) / (float)0x1000000;
	}

	private static float smooth(float from, float to, float v){
		float t = clamp((v - from) / (to - from));
		return t * t * (3 - 2 * t);
	}

	private static float clamp(float v){
		return Math.max(0, Math.min(1, v));
	}
}

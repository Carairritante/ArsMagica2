package am2.client.guardian;

/**
 * Pictures of real fire, made by the computer that shows them: hot gas that rises, swirls and cools, counted out cell by
 * cell, once, when they are first needed. There is no picture of fire in the mod. Knows nothing of the game.
 * A cell of a film holds how hot it is there and how much soot, and FireSheet gives them their colours.
 */
final class FireFilm {
	/** A film of FRAMES pictures, each wide x tall: heat and soot, 0..1. A flame has its foot at the last row. */
	final int wide, tall, frames;
	final float[][] heat, soot, light;

	private FireFilm(int wide, int tall, int frames){
		this.wide = wide;
		this.tall = tall;
		this.frames = frames;
		heat = new float[frames][wide * tall];
		soot = new float[frames][wide * tall];
		light = new float[frames][wide * tall];
	}

	// ---------------------------------------------------------------- gas

	/** A box of gas. Rows from the top down, speeds in cells for each step. */
	private static final class Gas {
		final int w, h;
		float[] u, v, t, s, a, b, p, d, c;

		Gas(int w, int h){
			this.w = w;
			this.h = h;
			int n = w * h;
			u = new float[n];
			v = new float[n];
			t = new float[n];
			s = new float[n];
			a = new float[n];
			b = new float[n];
			p = new float[n];
			d = new float[n];
			c = new float[n];
		}

		/** What is at a place between the cells. */
		float at(float[] f, float x, float y){
			x = Math.max(0.5F, Math.min(w - 1.5F, x));
			y = Math.max(0.5F, Math.min(h - 1.5F, y));
			int i = (int)x, j = (int)y, k = j * w + i;
			float fx = x - i, fy = y - j;
			return (f[k] * (1 - fx) + f[k + 1] * fx) * (1 - fy) + (f[k + w] * (1 - fx) + f[k + w + 1] * fx) * fy;
		}

		/** Carries f along with the gas, and gives back what it takes from the edges by going there and back. */
		float[] carry(float[] f, float[] into, boolean sharp){
			for (int j = 0; j < h; j++) for (int i = 0; i < w; i++){
				int k = j * w + i;
				float mx = i - u[k] * 0.5F, my = j - v[k] * 0.5F;
				into[k] = at(f, i - at(u, mx, my), j - at(v, mx, my));
			}
			if (!sharp) return into;
			for (int j = 1; j < h - 1; j++) for (int i = 1; i < w - 1; i++){
				int k = j * w + i;
				float x = i - u[k], y = j - v[k], back = at(into, i + u[k], j + v[k]), value = into[k] + 0.5F * (f[k] - back);
				int q = (int)Math.max(0, Math.min(h - 2, y)) * w + (int)Math.max(0, Math.min(w - 2, x));
				float low = Math.min(Math.min(f[q], f[q + 1]), Math.min(f[q + w], f[q + w + 1])), high = Math.max(Math.max(f[q], f[q + 1]), Math.max(f[q + w], f[q + w + 1]));
				c[k] = Math.max(low, Math.min(high, value));
			}
			for (int j = 1; j < h - 1; j++) System.arraycopy(c, j * w + 1, into, j * w + 1, w - 2);
			return into;
		}

		void step(float rise, float swirl, float spread){
			// hot gas goes up
			for (int k = 0; k < t.length; k++) v[k] -= t[k] * rise;
			// small eddies that the cells are too coarse for
			for (int j = 1; j < h - 1; j++) for (int i = 1; i < w - 1; i++){
				int k = j * w + i;
				d[k] = 0.5F * (v[k + 1] - v[k - 1] - u[k + w] + u[k - w]);
			}
			for (int j = 2; j < h - 2; j++) for (int i = 2; i < w - 2; i++){
				int k = j * w + i;
				float gx = Math.abs(d[k + 1]) - Math.abs(d[k - 1]), gy = Math.abs(d[k + w]) - Math.abs(d[k - w]), n = (float)Math.sqrt(gx * gx + gy * gy) + 1.0E-5F;
				u[k] += swirl * gy / n * d[k];
				v[k] -= swirl * gx / n * d[k];
			}
			// the gas makes room for itself; where it burns it grows
			for (int j = 1; j < h - 1; j++) for (int i = 1; i < w - 1; i++){
				int k = j * w + i;
				d[k] = 0.5F * (u[k + 1] - u[k - 1] + v[k + w] - v[k - w]) - spread * t[k];
			}
			for (int n = 0; n < 28; n++) for (int j = 1; j < h - 1; j++) for (int i = 1; i < w - 1; i++){
				int k = j * w + i;
				p[k] += 1.6F * ((p[k - 1] + p[k + 1] + p[k - w] + p[k + w] - d[k]) * 0.25F - p[k]);
			}
			for (int j = 1; j < h - 1; j++) for (int i = 1; i < w - 1; i++){
				int k = j * w + i;
				u[k] -= 0.5F * (p[k + 1] - p[k - 1]);
				v[k] -= 0.5F * (p[k + w] - p[k - w]);
			}
			carry(u, a, false);
			carry(v, b, false);
			float[] x = carry(t, new float[t.length], true), y = carry(s, new float[s.length], true), q = u;
			u = a;
			a = q;
			q = v;
			v = b;
			b = q;
			t = x;
			s = y;
		}
	}

	/** Noise that is smooth in place and time. */
	private static double wave(double x, double y, int seed){
		int i = (int)Math.floor(x), j = (int)Math.floor(y);
		double a = x - i, b = y - j;
		a = a * a * (3 - 2 * a);
		b = b * b * (3 - 2 * b);
		return (GuardianShapes.hash(i, j, seed) * (1 - a) + GuardianShapes.hash(i + 1, j, seed) * a) * (1 - b) + (GuardianShapes.hash(i, j + 1, seed) * (1 - a) + GuardianShapes.hash(i + 1, j + 1, seed) * a) * b;
	}

	// ---------------------------------------------------------------- films

	/** A flame that burns on and on: its last picture is followed by its first. */
	static FireFilm flame(int wide, int tall, int frames){
		FireFilm film = new FireFilm(wide, tall, frames);
		Gas g = new Gas(wide, tall);
		int warm = 110, blend = frames / 4, every = 2;
		for (int n = 0; n < warm + (frames + blend) * every; n++){
			double time = n * 0.11D;
			for (int j = tall - 20; j < tall - 6; j++) for (int i = 2; i < wide - 2; i++){
				int k = j * wide + i;
				double x = (i - wide * 0.5D) / (wide * 0.17D), y = (j - (tall - 12)) / 7.0D, on = Math.exp(-x * x * x * x - y * y) * (0.35D + 1.1D * wave(i * 0.085D + 7, time * 0.9D, 3)) * (0.75D + 0.5D * wave(time * 0.7D, 0, 5));
				if (on > 0.12D) g.t[k] = Math.max(g.t[k], (float)Math.min(1.15D, on));
				g.u[k] += (float)((wave(i * 0.07D, time * 1.3D, 9) - 0.5D) * 0.35D * Math.min(1, on * 2));
			}
			g.step(0.100F, 0.24F, 0.022F);
			for (int j = 0; j < tall; j++) for (int i = 0; i < wide; i++){
				int k = j * wide + i;
				// it cools the faster the higher and the farther out it is
				double x = Math.abs(i - wide * 0.5D) / (wide * 0.5D), up = 1 - j / (double)tall;
				float t = g.t[k];
				g.t[k] = Math.max(0, t - 0.0050F - 0.014F * t * t - (float)(0.050D * Math.max(0, up - 0.52D) + 0.10D * Math.max(0, x - 0.30D - 0.35D * Math.max(0, 0.6D - up))));
				g.s[k] = (g.s[k] + 0.012F * Math.max(0, 0.4F - Math.abs(t - 0.35F)) * (t > 0.05F ? 1 : 0)) * 0.985F;
				g.u[k] *= 0.995F;
				g.v[k] *= 0.992F;
			}
			int at = (n - warm) / every;
			if (n < warm || (n - warm) % every != 0) continue;
			// the pictures after the last one fade over into the first ones
			float in = at < frames ? 1 : 1 - (at - frames + 1) / (float)(blend + 1);
			int to = at % frames;
			for (int j = 0; j < tall; j++) for (int i = 0; i < wide; i++){
				int k = j * wide + i;
				double x = (i - wide * 0.5D) / (wide * 0.5D), foot = GuardianShapes.clamp((tall - 5 - j - 60 * x * x) / 16.0D), edge = edge(i, wide, 0.10D) * edge(j, tall, 0.06D) * foot * foot * (3 - 2 * foot);
				float heat = (float)(g.t[k] * edge), soot = (float)(Math.min(1, g.s[k]) * edge);
				film.heat[to][k] = film.heat[to][k] * (1 - in) + heat * in;
				film.soot[to][k] = film.soot[to][k] * (1 - in) + soot * in;
			}
		}
		return film;
	}

	/** A ball of fire that bursts out, boils, and ends as smoke: looked through from the front, slice by slice. Soot is how much it hides. */
	static FireFilm ball(int wide, int frames){
		FireFilm film = new FireFilm(wide, wide, frames);
		int slices = 18;
		for (int n = 0; n < frames; n++){
			double age = n / (double)(frames - 1), size = 0.40D + 0.30D * (1 - Math.pow(1 - age, 3)), late = Math.max(0, (age - 0.55D) / 0.45D);
			for (int j = 0; j < wide; j++) for (int i = 0; i < wide; i++){
				double x = (i + 0.5D) / wide * 2 - 1, y = (j + 0.5D) / wide * 2 - 1, flat = x * x + y * y, far = size + 0.32D;
				if (flat > far * far || flat > 0.98D) continue;
				double deep = Math.sqrt(far * far - flat), seen = 1, hot = 0, all = 0, light = 0;
				for (int q = 0; q < slices && seen > 0.03D; q++){
					double z = -deep + 2 * deep * (q + 0.5D) / slices, r = Math.sqrt(flat + z * z);
					// the noise moves outwards with the gas and rolls upwards
					double k = 3.4D / (0.55D + 0.45D * size / 0.40D), nx = x * k + 9, ny = y * k + 9 + age * 1.5D, nz = z * k + 9 + age * 0.9D, a = puffy(nx, ny, nz), edge = size + 0.55D * (a - 0.45D) - r;
					if (edge <= 0) continue;
					double thick = Math.min(1, edge / 0.14D) * (1 - late * Math.min(1, 0.55D + 0.9D * (1 - a))), step = 1 - Math.exp(-thick * deep * 2 / slices * 11);
					double t = 1.18D - 1.45D * Math.pow(age, 0.62D) + 0.62D * Math.min(0.6D, edge / size) + 0.9D * (0.45D - a);
					hot += seen * step * Math.max(0, t);
					light += seen * step * Math.max(0, 0.55D - 0.65D * y / size + 0.8D * (a - 0.55D));
					all += seen * step;
					seen *= 1 - step;
				}
				if (all < 0.004D) continue;
				int k = j * wide + i;
				double rim = Math.max(0, Math.min(1, (0.98D - Math.sqrt(flat)) / 0.12D));
				film.heat[n][k] = (float)(hot / all);
				film.soot[n][k] = (float)(all * rim * (1 - late * late));
				film.light[n][k] = (float)(light / all);
			}
		}
		return film;
	}

	/** Round heaps with sharp valleys, large ones that carry small ones, about 0..1. */
	private static double puffy(double x, double y, double z){
		double large = solid(x * 0.6D + 4, y * 0.6D + 2, z * 0.6D + 8, 58), r = 0, size = 1;
		for (int o = 0; o < 4; o++){
			r += size * Math.abs(solid(x, y, z, 60 + o));
			// each layer lies turned, or their squares would show
			double a = 1.24D * x + 1.62D * y + 3.1D, b = -1.62D * x + 0.95D * y + 0.81D * z + 5.3D, c = 0.62D * x - 0.79D * y + 1.80D * z + 7.7D;
			x = a;
			y = b;
			z = c;
			size *= 0.52D;
		}
		return GuardianShapes.clamp(0.10D + 0.75D * r + 0.75D * large);
	}

	/** Noise made of slopes, about -0.8..0.8. */
	private static double solid(double x, double y, double z, int seed){
		int i = (int)Math.floor(x), j = (int)Math.floor(y), k = (int)Math.floor(z);
		double a = x - i, b = y - j, c = z - k, r = 0;
		for (int n = 0; n < 8; n++){
			int p = n & 1, q = n >> 1 & 1, o = n >> 2;
			double dx = a - p, dy = b - q, dz = c - o, w = (p == 0 ? 1 - ease(a) : ease(a)) * (q == 0 ? 1 - ease(b) : ease(b)) * (o == 0 ? 1 - ease(c) : ease(c));
			int h = (i + p) * 374761393 + (j + q) * 668265263 + (k + o) * 1274126177 + seed * 1911520717;
			h = (h ^ h >>> 13) * 1274126177;
			h ^= h >>> 16;
			// one of the twelve middles of a cube's edges
			int side = (h & 0xFFFF) % 12;
			double u = side < 8 ? dx : dy, v = side < 4 ? dy : dz;
			r += w * (((side & 1) == 0 ? u : -u) + ((side & 2) == 0 ? v : -v));
		}
		return r;
	}

	private static double ease(double a){
		return a * a * a * (a * (a * 6 - 15) + 10);
	}

	/** One picture that goes on over its edges: the skin of something molten. Only heat. */
	static FireFilm skin(int wide){
		FireFilm film = new FireFilm(wide, wide, 1);
		for (int j = 0; j < wide; j++) for (int i = 0; i < wide; i++){
			double x = i / (double)wide, y = j / (double)wide, a = cloud(x, y, 4, 21), b = cloud(x, y, 4, 22), ridge = 0, size = 1, sum = 0;
			x += (a - 0.5D) * 0.22D;
			y += (b - 0.5D) * 0.22D;
			// bright threads between darker grains
			for (int o = 0, cells = 5; o < 4; o++, cells *= 2, size *= 0.55D){
				double q = 1 - Math.abs(2 * looped(x * cells, y * cells, cells, 30 + o) - 1);
				ridge += q * q * size;
				sum += size;
			}
			ridge /= sum;
			film.heat[0][j * wide + i] = (float)Math.max(0, Math.min(1.1D, 0.18D + 1.25D * Math.pow(ridge, 1.5D) + 0.35D * (a - 0.5D)));
		}
		return film;
	}

	private static double cloud(double x, double y, int cells, int seed){
		double r = 0, size = 0.5D;
		for (int o = 0; o < 4; o++, cells *= 2, size *= 0.5D) r += looped(x * cells, y * cells, cells, seed + o * 7) * size;
		return r / 0.9375D;
	}

	private static double looped(double x, double y, int cells, int seed){
		int i = (int)Math.floor(x), j = (int)Math.floor(y);
		double a = x - i, b = y - j;
		a = a * a * a * (a * (a * 6 - 15) + 10);
		b = b * b * b * (b * (b * 6 - 15) + 10);
		int i0 = (i % cells + cells) % cells, i1 = (i0 + 1) % cells, j0 = (j % cells + cells) % cells, j1 = (j0 + 1) % cells;
		return (GuardianShapes.hash(i0, j0, seed) * (1 - a) + GuardianShapes.hash(i1, j0, seed) * a) * (1 - b) + (GuardianShapes.hash(i0, j1, seed) * (1 - a) + GuardianShapes.hash(i1, j1, seed) * a) * b;
	}

	private static double edge(int i, int n, double soft){
		double k = Math.min(i, n - 1 - i) / (n * soft);
		return k >= 1 ? 1 : k * k * (3 - 2 * k);
	}

	// ---------------------------------------------------------------- colours

	/** From the first glow to the hottest: red, green, blue as light. */
	private static final float[][][] GLOW = {
			{{0, 0, 0}, {0.30F, 0.025F, 0.00F}, {0.80F, 0.14F, 0.01F}, {1.00F, 0.36F, 0.03F}, {1.00F, 0.62F, 0.14F}, {1.00F, 0.86F, 0.46F}, {1.00F, 0.97F, 0.82F}},
			{{0, 0, 0}, {0.00F, 0.03F, 0.30F}, {0.01F, 0.12F, 0.78F}, {0.05F, 0.34F, 1.00F}, {0.24F, 0.62F, 1.00F}, {0.62F, 0.87F, 1.00F}, {0.94F, 0.99F, 1.00F}},
			{{0, 0, 0}, {0.36F, 0.13F, 0.01F}, {0.88F, 0.44F, 0.07F}, {1.00F, 0.70F, 0.26F}, {1.00F, 0.87F, 0.54F}, {1.00F, 0.96F, 0.80F}, {1.00F, 1.00F, 0.98F}}};

	/** The colour of a cell, red first: light that is already there, with how much it hides of what is behind it. */
	static int colour(int hue, float heat, float soot){
		float k = Math.max(0, Math.min(1, heat)) * (GLOW[hue].length - 1);
		int i = Math.min(GLOW[hue].length - 2, (int)k);
		float f = k - i, hides = Math.min(1, Math.max(0, heat - 0.06F) * 1.5F), smoke = Math.min(0.75F, soot * 0.9F), a = 1 - (1 - hides * 0.86F) * (1 - smoke), r = 0;
		int out = Math.round(a * 255) << 24;
		for (int c = 0; c < 3; c++){
			// soot shines faintly in the light of the fire below it
			r = GLOW[hue][i][c] * (1 - f) + GLOW[hue][i + 1][c] * f + smoke * (1 - hides) * (0.055F + 0.05F * GLOW[hue][2][c]);
			out |= Math.round(Math.min(1, r) * 255) << 16 - 8 * c;
		}
		return out;
	}

	/** The same for a ball: glowing gas inside of smoke that the sky lights from above. */
	static int cloud(int hue, float heat, float hides, float light){
		float k = Math.max(0, Math.min(1, heat)) * (GLOW[hue].length - 1), f;
		int i = Math.min(GLOW[hue].length - 2, (int)k), out = Math.round(Math.min(1, hides) * 255) << 24;
		f = k - i;
		float grey = 0.05F + 0.13F * Math.min(1.4F, light);
		for (int c = 0; c < 3; c++){
			float r = GLOW[hue][i][c] * (1 - f) + GLOW[hue][i + 1][c] * f + grey * Math.max(0, 1 - 2.2F * heat);
			out |= Math.round(Math.min(1, r) * Math.min(1, hides) * 255) << 16 - 8 * c;
		}
		return out;
	}
}

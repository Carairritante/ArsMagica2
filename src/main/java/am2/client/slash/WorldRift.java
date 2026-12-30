package am2.client.slash;

import am2.AMCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;

import java.util.Random;

/**
 * The fissure of a World Slash. From afar it is a thin black line with a burning thread on either side; from near and
 * from beside it is a wound with a depth, its two lips uneven and each moving in its own way, with small cracks running
 * out of them. It is made once from the line that was drawn and lies in the plane of the cut, so it can be walked round.
 * The dark is laid with ordinary transparency and the light is kept outside it: the black stays black.
 */
final class WorldRift {
	/** When it opens, holds and is gone, in seconds after it lands. */
	static final double OPEN = 0.25D, CLOSING = 2.0D, GONE = 3.5D;

	private final int n;
	/** The line in the world, the way the cut goes on from it, across the cut, and how wide it is there. */
	private final double[][] at, deep, across;
	private final double[] wide;
	private final double length, sheet, seed;
	private final double[][][] cracks;
	private final double[] crackAt, crackBegins;

	/**
	 * @param from where the cut was drawn from
	 * @param dirs unit directions from there, in order
	 * @param depths how far along each of them the line lies
	 */
	WorldRift(double[] from, double[][] dirs, double[] depths, long seed){
		this(from, dirs, depths, seed, 1.0D);
	}

	/** @param fat how many times wider than the player's spell */
	WorldRift(double[] from, double[][] dirs, double[] depths, long seed, double fat){
		n = AMCore.config.LowGFX() ? 40 : 96;
		at = new double[n][];
		deep = new double[n][];
		across = new double[n][];
		wide = new double[n];
		double[] far = new double[n];
		double middle = 0, sum = 0;
		for (int i = 0; i < n; i++){
			double where = i * (dirs.length - 1) / (double)(n - 1);
			int k = Math.min(dirs.length - 2, (int)where);
			double f = where - k;
			deep[i] = SlashShapes.unit(SlashShapes.curve(dirs[Math.max(0, k - 1)], dirs[k], dirs[k + 1], dirs[Math.min(dirs.length - 1, k + 2)], f));
			far[i] = depths[k] + (depths[k + 1] - depths[k]) * f;
			middle += far[i] / n;
			at[i] = new double[]{from[0] + deep[i][0] * far[i], from[1] + deep[i][1] * far[i], from[2] + deep[i][2] * far[i]};
			if (i > 0) sum += Math.sqrt(square(at[i], at[i - 1]));
		}
		length = sum;
		double most = fat * Math.max(0.07D, Math.min(0.62D, 0.0095D * angle(dirs) * middle));
		for (int i = 0; i < n; i++){
			double[] a = deep[Math.max(0, i - 1)], b = deep[Math.min(n - 1, i + 1)];
			across[i] = SlashShapes.unit(SlashShapes.cross(new double[]{b[0] - a[0], b[1] - a[1], b[2] - a[2]}, deep[i]));
			// nearer parts are thinner in the world, so that the line looks the same from where it was drawn
			wide[i] = most * far[i] / Math.max(1.0D, middle);
		}
		sheet = Math.max(1.5D, Math.min(9.0D, length * 0.2D));
		Random random = new Random(seed);
		this.seed = random.nextDouble() * 50.0D;
		int count = AMCore.config.LowGFX() ? 5 : 16;
		cracks = new double[count][][];
		crackAt = new double[count];
		crackBegins = new double[count];
		for (int c = 0; c < count; c++){
			int i = (int)((0.10D + 0.80D * (c + random.nextDouble()) / count) * (n - 1));
			double side = (c & 1) == 0 ? 1 : -1, lean = (random.nextDouble() - 0.5D) * 2.4D, reach = length * (0.018D + 0.045D * random.nextDouble() * random.nextDouble());
			double[] a = at[Math.max(0, i - 1)], b = at[Math.min(n - 1, i + 1)], run = SlashShapes.unit(new double[]{b[0] - a[0], b[1] - a[1], b[2] - a[2]});
			double[][] path = new double[6][];
			path[0] = at[i];
			for (int k = 1; k < path.length; k++){
				double turn = lean + (random.nextDouble() - 0.5D) * 1.8D, step = reach / (path.length - 1);
				double[] go = SlashShapes.unit(new double[]{across[i][0] * side + run[0] * turn, across[i][1] * side + run[1] * turn, across[i][2] * side + run[2] * turn});
				path[k] = new double[]{path[k - 1][0] + go[0] * step, path[k - 1][1] + go[1] * step, path[k - 1][2] + go[2] * step};
			}
			cracks[c] = path;
			crackAt[c] = i / (double)(n - 1);
			crackBegins[c] = 0.03D + 0.24D * random.nextDouble();
		}
	}

	private static double square(double[] a, double[] b){
		return (a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]);
	}

	/** How wide the whole stroke is as seen from where it was drawn. */
	private static double angle(double[][] dirs){
		double sum = 0;
		for (int i = 1; i < dirs.length; i++) sum += Math.sqrt(square(dirs[i], dirs[i - 1]));
		return Math.max(0.35D, Math.min(1.6D, sum));
	}

	/** Every place of the line, in the world. */
	double[][] line(){
		return at;
	}

	double[] across(int i){
		return across[i];
	}

	double[] deep(int i){
		return deep[i];
	}

	/** How open it is, 0..1: it tears open a little too far, settles, and closes at the end. */
	static double open(double age){
		if (age <= 0 || age >= GONE) return 0.0D;
		if (age < OPEN){
			double t = age / OPEN;
			return 1.35D * SlashShapes.easeOut(t) - 0.35D * t * t;
		}
		if (age < CLOSING) return 1.0D;
		double t = (age - CLOSING) / (GONE - CLOSING);
		return 1.0D - t * t * (3.0D - 2.0D * t);
	}

	/** How much of the line is left, from the middle: it closes from its ends. */
	static double left(double age){
		if (age < CLOSING) return 1.0D;
		return Math.max(0.0D, 1.0D - Math.pow((age - CLOSING) / (GONE - CLOSING), 1.3D));
	}

	/** Unevenness along the line that drifts slowly with time, 0..1. */
	private static double noise(double x){
		double whole = Math.floor(x), f = x - whole, u = f * f * (3.0D - 2.0D * f);
		return hash(whole) * (1.0D - u) + hash(whole + 1) * u;
	}

	private static double hash(double k){
		double s = Math.sin(k * 127.1D + 311.7D) * 43758.5453D;
		return s - Math.floor(s);
	}

	/** Half the width of one lip: 0 at both ends and drawn out to a point there. */
	private double lip(double s, double age, double which){
		double body = Math.pow(Math.max(0.0D, Math.sin(Math.PI * Math.pow(s, 0.88D))), 0.62D);
		double slow = noise(s * 9.0D + seed + which * 17.0D + age * 0.7D), fine = noise(s * 41.0D + seed * 3.0D + which * 29.0D - age * 1.3D);
		return body * (0.32D + 0.78D * slow + 0.34D * fine * fine);
	}

	/** Before it lands: the line runs across, then draws together to a thread that waits. progress 0..1. */
	void drawn(Minecraft mc, float[] tint, double progress){
		double run = SlashShapes.clamp(progress / 0.70D), tense = SlashShapes.clamp((progress - 0.70D) / 0.30D);
		run = run * run * (3.0D - 2.0D * run);
		int count = Math.max(2, (int)Math.ceil(run * (n - 1)) + 1);
		double[][] shown = new double[count][];
		double[] thin = new double[count], glow = new double[count];
		for (int i = 0; i < count; i++){
			double s = i / (double)(n - 1), end = Math.min(1.0D, (run - s) * 9.0D + 0.10D), body = Math.pow(Math.max(0.0D, Math.sin(Math.PI * Math.min(s, 0.999D))), 0.45D);
			shown[i] = relative(at[i]);
			thin[i] = wide[i] * Math.max(0.0D, end) * body * (0.42D - 0.26D * tense);
			glow[i] = thin[i] * (3.6D - 1.6D * tense) + wide[i] * 0.25D * body;
		}
		Tessellator t = Tessellator.instance;
		mc.renderEngine.bindTexture(SlashClient.FLARE);
		for (int pass = 0; pass < 2; pass++){
			if (pass == 0) SlashDraw.normal();
			else SlashDraw.additive();
			t.startDrawingQuads();
			SlashDraw.colour(t, tint, 0.0D, 0.85D + 0.15D * tense);
			SlashDraw.ribbon(t, shown, glow, 0, 1, false);
			t.draw();
		}
		t.startDrawingQuads();
		SlashDraw.colour(t, tint, 0.12D + 0.55D * tense, 1.0D);
		SlashDraw.ribbon(t, shown, thin, 0, 1, false);
		t.draw();
		if (run < 1.0D){
			mc.renderEngine.bindTexture(SlashClient.FLASH);
			SlashDraw.star(t, shown[count - 1], wide[count - 1] * 5.0D, progress * 260.0D, tint, 0.35D, 0.9D);
		}
		SlashDraw.normal();
	}

	/** The fissure itself, this long after it landed. */
	void draw(Minecraft mc, float[] tint, double age){
		double open = open(age), left = left(age);
		if (open <= 0.004D || left <= 0.01D) return;
		int first = (int)Math.floor((0.5D - 0.5D * left) * (n - 1)), last = (int)Math.ceil((0.5D + 0.5D * left) * (n - 1)), count = last - first + 1;
		if (count < 3) return;
		double[][] mid = new double[count][], upper = new double[count][], lower = new double[count][], hotUp = new double[count][], hotDown = new double[count][];
		double[] dark = new double[count], halo = new double[count], edgeUp = new double[count], edgeDown = new double[count], threadUp = new double[count], threadDown = new double[count];
		for (int k = 0; k < count; k++){
			int i = first + k;
			double s = SlashShapes.clamp((i / (double)(n - 1) - 0.5D) / left + 0.5D);
			double up = wide[i] * open * lip(s, age, 0), down = wide[i] * open * lip(s, age, 1), ends = Math.pow(Math.max(0.0D, Math.sin(Math.PI * s)), 0.5D);
			double[] p = relative(at[i]), side = side(i);
			mid[k] = moved(p, side, (up - down) / 2.0D);
			dark[k] = (up + down) / 2.0D;
			halo[k] = wide[i] * open * 5.0D * ends;
			// the light has its own thickness on each side, and stands on the lip, not over the dark
			double fatUp = wide[i] * ends * (0.34D + 0.80D * noise(i * 0.21D + seed - age * 1.1D)) * Math.min(1.0D, open * 1.5D), fatDown = wide[i] * ends * (0.34D + 0.80D * noise(i * 0.19D + seed * 2.0D + age * 0.9D)) * Math.min(1.0D, open * 1.5D);
			edgeUp[k] = fatUp * 1.7D;
			edgeDown[k] = fatDown * 1.7D;
			threadUp[k] = fatUp * 0.42D;
			threadDown[k] = fatDown * 0.42D;
			upper[k] = moved(p, side, up + fatUp * 0.75D);
			lower[k] = moved(p, side, -down - fatDown * 0.75D);
			hotUp[k] = moved(p, side, up + fatUp * 0.12D);
			hotDown[k] = moved(p, side, -down - fatDown * 0.12D);
		}
		double lit = Math.min(1.0D, open), breath = 0.92D + 0.08D * Math.sin(age * 5.0D);
		Tessellator t = Tessellator.instance;
		mc.renderEngine.bindTexture(SlashClient.FLARE);
		SlashDraw.additive();
		t.startDrawingQuads();
		SlashDraw.colour(t, tint, 0.0D, 0.26D * lit * breath);
		SlashDraw.ribbon(t, mid, halo, 0, 1, false);
		// the instant it lands: one short clear line, no wider than the glow
		double flash = 1.0D - age / 0.16D;
		if (flash > 0){
			double[] bright = new double[count];
			for (int k = 0; k < count; k++) bright[k] = halo[k] * 0.55D + wide[first + k] * flash;
			SlashDraw.colour(t, tint, 0.55D, 0.8D * flash);
			SlashDraw.ribbon(t, mid, bright, 0, 1, false);
		}
		t.draw();
		// the colour of the lips is laid on, then lit: over a bright sky light alone would wash out
		for (int pass = 0; pass < 2; pass++){
			if (pass == 0) SlashDraw.normal();
			else SlashDraw.additive();
			t.startDrawingQuads();
			SlashDraw.colour(t, tint, 0.0D, (pass == 0 ? 1.0D : 0.75D) * lit * breath);
			SlashDraw.ribbon(t, upper, edgeUp, 0, 1, false);
			SlashDraw.ribbon(t, lower, edgeDown, 0, 1, false);
			t.draw();
		}
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		SlashDraw.normal();
		wound(t, tint, first, last, lit);
		cracks(t, tint, age, open, left);
		t.startDrawingQuads();
		t.setColorRGBA_F(0.02F * tint[0], 0.02F * tint[1], 0.02F * tint[2], (float)Math.min(0.98D, lit * 1.6D));
		SlashDraw.ribbon(t, mid, dark, 0, 1, false);
		t.draw();
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		SlashDraw.additive();
		t.startDrawingQuads();
		SlashDraw.colour(t, tint, 0.30D, lit);
		SlashDraw.ribbon(t, hotUp, threadUp, 0, 1, false);
		SlashDraw.ribbon(t, hotDown, threadDown, 0, 1, false);
		t.draw();
		SlashDraw.normal();
	}

	/** What lies behind the line: the plane of the cut going on into the dark. Edge on from where it was drawn. */
	private void wound(Tessellator t, float[] tint, int first, int last, double lit){
		for (int pass = 0; pass < 2; pass++){
			double from = 0, to = pass == 0 ? sheet : sheet * 0.16D;
			if (pass == 1) SlashDraw.additive();
			t.startDrawingQuads();
			for (int i = first; i < last; i++){
				double ea = fade(i, first, last), eb = fade(i + 1, first, last);
				double[] a = relative(at[i]), b = relative(at[i + 1]);
				corner(t, tint, a, deep[i], from, pass, ea * lit, true);
				corner(t, tint, a, deep[i], to * (0.35D + 0.65D * ea), pass, ea * lit, false);
				corner(t, tint, b, deep[i + 1], to * (0.35D + 0.65D * eb), pass, eb * lit, false);
				corner(t, tint, b, deep[i + 1], from, pass, eb * lit, true);
			}
			t.draw();
		}
		SlashDraw.normal();
	}

	private static double fade(int i, int first, int last){
		return Math.pow(Math.max(0.0D, Math.sin(Math.PI * (i - first) / (double)(last - first))), 0.5D);
	}

	private static void corner(Tessellator t, float[] tint, double[] p, double[] deep, double by, int pass, double alpha, boolean front){
		if (pass == 0) t.setColorRGBA_F(0.05F * tint[0], 0.05F * tint[1], 0.05F * tint[2], (float)SlashShapes.clamp(alpha * (front ? 0.9D : 0.0D)));
		else SlashDraw.colour(t, tint, front ? 0.2D : 0.0D, front ? 0.7D * alpha : 0.0D);
		t.addVertex(p[0] + deep[0] * by, p[1] + deep[1] * by, p[2] + deep[2] * by);
	}

	private void cracks(Tessellator t, float[] tint, double age, double open, double left){
		for (int pass = 0; pass < 2; pass++){
			if (pass == 0) SlashDraw.additive();
			else SlashDraw.normal();
			t.startDrawingQuads();
			for (int c = 0; c < cracks.length; c++){
				if (Math.abs(crackAt[c] - 0.5D) > 0.5D * left) continue;
				double grown = SlashShapes.easeOut((age - crackBegins[c]) / 0.22D) * Math.min(1.0D, open * open);
				if (grown <= 0.02D) continue;
				double[][] path = cracks[c], shown = new double[path.length][];
				double[] half = new double[path.length];
				for (int k = 0; k < path.length; k++){
					shown[k] = relative(new double[]{path[0][0] + (path[k][0] - path[0][0]) * grown, path[0][1] + (path[k][1] - path[0][1]) * grown, path[0][2] + (path[k][2] - path[0][2]) * grown});
					half[k] = wide[(int)(crackAt[c] * (n - 1))] * (pass == 0 ? 0.50D : 0.24D) * (1.0D - k / (double)(path.length - 1)) * grown;
				}
				if (pass == 0) SlashDraw.colour(t, tint, 0.05D, 0.75D * grown);
				else t.setColorRGBA_F(0, 0, 0, (float)(0.95D * grown));
				SlashDraw.ribbon(t, shown, half, 0, 1, false);
			}
			t.draw();
		}
	}

	private static double[] relative(double[] p){
		return new double[]{p[0] - SlashDraw.renderX(), p[1] - SlashDraw.renderY(), p[2] - SlashDraw.renderZ()};
	}

	private static double[] moved(double[] p, double[] side, double by){
		return new double[]{p[0] + side[0] * by, p[1] + side[1] * by, p[2] + side[2] * by};
	}

	/** Sideways for whoever looks, always on the same side of the cut so that the lips never change places. */
	private double[] side(int i){
		double[] a = at[Math.max(0, i - 1)], b = at[Math.min(n - 1, i + 1)];
		return SlashDraw.sideways(new double[]{b[0] - a[0], b[1] - a[1], b[2] - a[2]}, relative(at[i]));
	}
}

package am2.bosses.orathion.client;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.Random;
import java.util.zip.GZIPInputStream;

import org.apache.logging.log4j.LogManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;

import am2.bosses.orathion.OrathionFrame;
import am2.bosses.orathion.OrathionRig;
import am2.cinematics.client.GraphicsCompat;
import am2.cinematics.client.SceneShader;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Draws Orathion: a smooth body made of meshes kept in the graphics card and bent there by the
 * bones of OrathionRig, so that its size costs the game almost nothing each frame.
 *
 * Origin at his feet, one unit of the caller is one block, facing +z. It draws beyond the render
 * distance, takes no light from the world and puts back the graphics state it found.
 */
@SideOnly(Side.CLIENT)
public final class OrathionBody {
	/** The name the cinematics use; same as OrathionFrame. */
	public static class Frame extends OrathionFrame {}

	private static final String ASSETS = "/assets/arsmagica2/";
	private static final float UNIT = OrathionRig.BLOCKS_PER_UNIT;
	private static final int STRIDE = 24;
	private static final float MESH_SCALE = 1500f;
	private static final int BODY = 0, ARM = 1, PLANET = 2, FAR_PLANET = 3;

	private static boolean tried, ready;
	private static final int[] vertices = new int[4], indices = new int[4], counts = new int[4];
	/** The first indices of the body, up to the last triangle of the hem that fades. */
	private static int hem;
	private static int noise, fallback;
	private static Program body, planet;
	private static final FloatBuffer sixteen = BufferUtils.createFloatBuffer(16), bones = BufferUtils.createFloatBuffer(16 * OrathionRig.ARM_BONES);
	private static final OrathionRig rig = new OrathionRig();
	private static boolean clipActive;
	private static final float[] clipEye = { 0f, 0f, 0f, 1f };

	private OrathionBody() {}

	/**
	 * Defines an optional object-space clip plane (in the current GL_MODELVIEW space) to cut the body/hand
	 * in the fragment shader without relying on legacy {@code gl_ClipVertex}.
	 */
	public static void setClipPlane(double a, double b, double c, double d) {
		float[] mv = new float[16];
		sixteen.clear();
		GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, sixteen);
		for (int i = 0; i < 16; i++) mv[i] = sixteen.get(i);
		GraphicsCompat.transformPlaneToEye(mv, a, b, c, d, clipEye);
		clipActive = true;
	}

	/** Clears the active fragment clip plane. */
	public static void clearClipPlane() {
		clipActive = false;
		clipEye[0] = 0f;
		clipEye[1] = 0f;
		clipEye[2] = 0f;
		clipEye[3] = 1f;
	}

	// ------------------------------------------------------------------ what others call

	public static void draw(OrathionFrame f) {
		if (GraphicsCompat.isShadowPass()) return;
		if (f.alpha <= .004f && f.ownSky && f.planets > 0f) { drawOrbits(f); return; }
		if (f.alpha <= .004f || !load()) { if (tried && !ready && f.alpha > .5f && f.death < .7f) drawPlain(); return; }
		rig.compute(f);
		State s = new State(UNIT);
		try {
			if (f.death < 1f) {
				// where he fades (his hem always does), only the nearest surface may show, so depth goes first
				GL11.glColorMask(false, false, false, false);
				drawBody(f, s, true);
				GL11.glColorMask(true, true, true, true);
				drawBody(f, s, false);
			}
			if (f.planets > 0f) drawPlanets(f, s);
			if (f.death < 1f) drawLights(f, s);
		} finally { s.restore(); }
	}

	/** Only the planets, where they turn round the place of his body, whether he is there or not. */
	public static void drawOrbits(OrathionFrame f) {
		if (GraphicsCompat.isShadowPass() || !load()) return;
		State s = new State(UNIT);
		try {
			drawPlanets(f, s);
		} finally { s.restore(); }
	}

	/** Only the right hand and forearm at full size: wrist at the origin, fingers to +y, palm to +z. */
	public static void drawHand(double time, float grip) {
		drawHand(time, grip, 1f);
	}

	public static void drawHand(double time, float grip, float alpha) {
		drawHand(time, grip, alpha, 0, null);
	}

	/** The fingers close round the given body as far as hold (0..1) says; see {@link OrathionRig#heldHand}. */
	public static void drawHand(double time, float grip, float alpha, double hold, double[][] held) {
		if (GraphicsCompat.isShadowPass() || !load()) return;
		State s = new State(UNIT);
		try {
			OrathionFrame f = new OrathionFrame();
			f.time = time;
			f.alpha = alpha;
			body.use(s);
			GL20.glUniform1f(body.at("uDepthOnly"), 0f);
			bodyUniforms(f, false);
			drawArm(OrathionRig.heldHand(time, Math.max(0f, Math.min(1f, grip)), hold, held), 0f, 0f);
		} finally { s.restore(); }
	}

	/**
	 * A front hand of the given body made of mana: the same bones, drawn as light. The caller's space is that body's,
	 * in blocks, so it may put the hand anywhere and at any size. gold (0..1) is how much of him went into it.
	 */
	public static void drawManaHand(OrathionRig of, int arm, double time, float alpha, float gold) {
		if (GraphicsCompat.isShadowPass() || alpha <= .004f || !load()) return;
		float[][] bones = of.arms[arm].clone();
		bones[OrathionRig.UPPER] = bones[OrathionRig.FORE] = bones[OrathionRig.HAND];
		State s = new State(UNIT);
		try {
			OrathionFrame f = new OrathionFrame();
			f.time = time;
			f.alpha = alpha;
			body.use(s);
			bodyUniforms(f, false);
			// Only the nearest skin shines, or the fingers behind would show through.
			GL20.glUniform1f(body.at("uDepthOnly"), 1f);
			GL11.glColorMask(false, false, false, false);
			drawArm(bones, 0f, 0f);
			GL11.glColorMask(true, true, true, true);
			GL20.glUniform1f(body.at("uDepthOnly"), 0f);
			GL20.glUniform1f(body.at("uSpirit"), 1f + gold);
			drawArm(bones, 0f, 0f);
		} finally { s.restore(); }
	}

	/** Centre of a palm in blocks from his feet: 0 front right, 1 front left, 2 back right, 3 back left. */
	public static void palm(OrathionFrame f, int arm, double[] out) {
		double[] p = new OrathionRig().compute(f).palm(arm);
		for (int i = 0; i < 3; i++) out[i] = p[i] * UNIT;
	}

	/** A planet at the origin. Kinds: 0 living, 1 lava, 2 ice, 3 ringed giant, 4 violet, 5 grey moon, 6 blue giant. */
	public static void drawPlanet(int kind, double radius, float cracks, double time) {
		drawPlanet(kind, radius, cracks, time, 1f);
	}

	public static void drawPlanet(int kind, double radius, float cracks, double time, float alpha) {
		drawPlanet(kind, radius, cracks, time, alpha, -1f, 0f, 0f, 0f);
	}

	/** The same, without the ground that is less than gone radians away from the given point of its surface. */
	public static void drawPlanet(int kind, double radius, float cracks, double time, float alpha, float gone, float x, float y, float z) {
		if (GraphicsCompat.isShadowPass() || !load()) return;
		State s = new State(1f);
		try {
			planet.use(s);
			GL20.glUniform4f(planet.at("uGone"), x, y, z, gone);
			onePlanet(kind, 0, 0, 0, radius, cracks, time, alpha, s);
		} finally { s.restore(); }
	}

	// ------------------------------------------------------------------ the body

	private static void drawBody(OrathionFrame f, State s, boolean depthOnly) {
		body.use(s);
		GL20.glUniform1f(body.at("uDepthOnly"), depthOnly ? 1f : 0f);
		bodyUniforms(f, true);
		GL20.glUniform1f(body.at("uSway"), .30f * (1f - .5f * f.slump));
		GL20.glUniform1f(body.at("uSag"), 0f);
		sendBones(rig.body);
		drawMesh(BODY, depthOnly && f.alpha >= .995f ? hem : counts[BODY]);
		if (depthOnly && f.alpha >= .995f) return;
		GL20.glUniform1f(body.at("uMist"), 0f);
		for (int i = 0; i < 4; i++) {
			float gone = offered(f, i);
			GL20.glUniform1f(body.at("uDeath"), Math.max(f.death, Math.min(.35f, gone)));
			GL20.glUniform1f(body.at("uLeft"), (float)OrathionRig.left(gone));
			drawArm(rig.arms[i], .16f, .55f);
		}
		GL20.glUniform1f(body.at("uLeft"), 99f);
	}

	private static float offered(OrathionFrame f, int arm) {
		return arm < 2 ? f.offer : f.offerBack;
	}

	private static void bodyUniforms(OrathionFrame f, boolean whole) {
		GL20.glUniform1f(body.at("uTime"), wrapped(f.time));
		GL20.glUniform1f(body.at("uDrain"), f.drain);
		GL20.glUniform1f(body.at("uDeath"), f.death);
		GL20.glUniform1f(body.at("uAlpha"), f.alpha);
		GL20.glUniform1f(body.at("uBare"), f.bare);
		GL20.glUniform1f(body.at("uMist"), whole ? 1f : 0f);
		GL20.glUniform1f(body.at("uSpirit"), 0f);
	}

	private static void drawArm(float[][] b, float sway, float sag) {
		GL20.glUniform1f(body.at("uSway"), sway);
		GL20.glUniform1f(body.at("uSag"), sag);
		sendBones(b);
		drawMesh(ARM, counts[ARM]);
	}

	private static void sendBones(float[][] b) {
		bones.clear();
		for (int i = 0; i < OrathionRig.ARM_BONES; i++) bones.put(b[Math.min(i, b.length - 1)]);
		bones.flip();
		GL20.glUniformMatrix4(body.at("uBone[0]"), false, bones);
	}

	private static void drawMesh(int m, int count) {
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vertices[m]);
		GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, indices[m]);
		for (int i = 0; i < 4; i++) GL20.glEnableVertexAttribArray(i);
		GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, STRIDE, 0L);
		GL20.glVertexAttribPointer(1, 4, GL11.GL_BYTE, true, STRIDE, 12L);
		GL20.glVertexAttribPointer(2, 4, GL11.GL_UNSIGNED_BYTE, true, STRIDE, 16L);
		GL20.glVertexAttribPointer(3, 4, GL11.GL_UNSIGNED_BYTE, false, STRIDE, 20L);
		GL11.glDrawElements(GL11.GL_TRIANGLES, count, GL11.GL_UNSIGNED_INT, 0L);
		for (int i = 0; i < 4; i++) GL20.glDisableVertexAttribArray(i);
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
		GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, 0);
	}

	// ------------------------------------------------------------------ planets

	private static void drawPlanets(OrathionFrame f, State s) {
		planet.use(s);
		double orbit = Double.isNaN(f.orbit) ? f.time : f.orbit;
		// far ones first, for the air around them
		final double[][] p = new double[OrathionRig.PLANETS.length][];
		Integer[] order = new Integer[p.length];
		final double[] far = new double[p.length];
		for (int i = 0; i < p.length; i++) {
			p[i] = OrathionRig.planet(i, orbit);
			double tremble = .05 * f.pull;
			for (int k = 0; k < 3; k++) { p[i][k] += tremble * Math.sin(f.time * (1.9 + .3 * k) + i * 2.1 + k); far[i] += (p[i][k] - s.eye[k]) * (p[i][k] - s.eye[k]); }
			order[i] = i;
		}
		java.util.Arrays.sort(order, new java.util.Comparator<Integer>() {
			public int compare(Integer a, Integer b) { return Double.compare(far[b], far[a]); }
		});
		for (int i : order) {
			if (i == f.pulledPlanet) continue;
			// on his death each world lights up again with the mana he stole
			onePlanet(OrathionRig.PLANETS[i], p[i][0], p[i][1], p[i][2], p[i][3], 0f, orbit + i * 900, (f.ownSky ? 1f : f.alpha) * f.planets, s);
		}
	}

	private static void onePlanet(int kind, double x, double y, double z, double radius, float cracks, double time, float alpha, State s) {
		GL20.glUniform1f(planet.at("uKind"), kind);
		GL20.glUniform1f(planet.at("uCracks"), cracks);
		GL20.glUniform1f(planet.at("uTime"), wrapped(time));
		GL20.glUniform1f(planet.at("uAlpha"), alpha);
		float[] air = kind == 0 || kind == 6 ? new float[]{.35f, .7f, 1f} : kind == 1 ? new float[]{1f, .4f, .12f} : kind == 2 ? new float[]{.6f, .85f, 1f} : kind == 3 ? new float[]{1f, .75f, .45f} : kind == 4 ? new float[]{.9f, .4f, 1f} : new float[]{.4f, .4f, .4f};
		GL20.glUniform1f(planet.at("uMode"), 4f);
		GL11.glDepthMask(false);
		if (alpha > .9f) sprite(s, x, y, z, radius * 1.24, air[0], air[1], air[2], alpha * (kind == 5 ? .25f : .6f));
		GL11.glDepthMask(true);
		GL20.glUniform1f(planet.at("uMode"), 0f);
		float[] m = s.view.clone();
		for (int i = 0; i < 3; i++) m[12 + i] += m[i] * x + m[4 + i] * y + m[8 + i] * z;
		for (int i = 0; i < 12; i++) m[i] *= radius;
		matrix(planet.at("uView"), m);
		GL20.glUniform3f(planet.at("uEye"), (float)((s.eye[0] - x) / radius), (float)((s.eye[1] - y) / radius), (float)((s.eye[2] - z) / radius));
		double dx = x - s.eye[0], dy = y - s.eye[1], dz = z - s.eye[2];
		int mesh = dx * dx + dy * dy + dz * dz > 25 * radius * radius ? FAR_PLANET : PLANET;
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vertices[mesh]);
		GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, indices[mesh]);
		GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
		GL11.glVertexPointer(3, GL11.GL_FLOAT, 12, 0L);
		GL11.glDrawElements(GL11.GL_TRIANGLES, counts[mesh], GL11.GL_UNSIGNED_INT, 0L);
		GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
		GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, 0);
		if (kind == 3) {   // rings, on their own slanted plane
			GL20.glUniform1f(planet.at("uMode"), 3f);
			GL11.glDepthMask(false);
			GL11.glColor4f(1f, .84f, .60f, .85f * alpha);
			GL11.glBegin(GL11.GL_QUADS);
			for (int i = 0; i < 4; i++) {
				float a = i == 0 || i == 3 ? -2.2f : 2.2f, b = i < 2 ? -2.2f : 2.2f;
				GL11.glTexCoord2f(a, b);
				GL11.glVertex3f(a * .94f + b * .10f, a * -.34f + b * .30f, b * .95f);
			}
			GL11.glEnd();
			GL11.glDepthMask(true);
		}
		matrix(planet.at("uView"), s.view);
	}

	// ------------------------------------------------------------------ light: glows and mana

	private static final float[][] ELEMENTS = {{.18f, .48f, 1f}, {.73f, .50f, .27f}, {.84f, 1f, .91f}, {1f, .60f, .72f}, {.88f, .30f, 1f}, {.33f, .82f, .35f}, {1f, .94f, .29f}, {.50f, .88f, 1f}, {1f, .42f, .12f}, {.55f, .30f, 1f}};

	private static void drawLights(OrathionFrame f, State s) {
		planet.use(s);
		matrix(planet.at("uView"), s.view);
		GL20.glUniform1f(planet.at("uMode"), 1f);
		GL11.glDepthMask(false);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		float on = f.alpha * (1f - .9f * f.drain) * Math.max(0f, 1f - f.death * 1.6f);
		double t = f.time;
		double[] halo = OrathionRig.apply(rig.body[OrathionRig.HALO], new double[]{0, 15.3, -2.3});
		sprite(s, halo[0], halo[1], halo[2], 8.2, 1f, .50f, .14f, .40f * on);
		for (int e = -1; e <= 1; e += 2) {
			double[] p = OrathionRig.apply(rig.body[OrathionRig.HEAD], new double[]{e * .37, 13.91, 1.32});
			towards(s, p, .55);   // or his nose and brow would cut the glow
			sprite(s, p[0], p[1], p[2], .62, .25f, .75f, 1f, .75f * on);
		}
		double[] core = OrathionRig.apply(rig.body[OrathionRig.CHEST], new double[]{0, 10.75, 1.75});
		towards(s, core, .4);
		sprite(s, core[0], core[1], core[2], 2.1, 1f, .55f, .16f, (.50f + .08f * (float)Math.sin(t * .09)) * on);
		// the hand that holds every magic: a golden light, the five of the masters, the ten elements
		double[] h = rig.palm(OrathionRig.ARM_RIGHT);
		float open = Math.max(0f, 1f - f.fist) * Math.max(0f, 1f - f.reach) * Math.max(0f, 1f - f.slump) * Math.max(0f, 1f - f.pull) * Math.max(0f, 1f - f.grip) * Math.max(0f, 1f - 2f * f.offer) * on;
		if (open > .01f) {
			double up = .55;
			sprite(s, h[0], h[1] + up, h[2], .95, 1f, .84f, .48f, .95f * open);
			for (int i = 0; i < 5; i++) { double a = i * Math.PI * .4 + t * .035; sprite(s, h[0] + Math.cos(a) * .78, h[1] + up + .22 * Math.sin(a * 2), h[2] + Math.sin(a) * .78, .34, 1f, .86f, .50f, open); }
			for (int i = 0; i < 10; i++) { double a = i * Math.PI * .2 - t * .021; float[] c = ELEMENTS[i]; sprite(s, h[0] + Math.cos(a) * 1.5, h[1] + up + .30 * Math.sin(a + 1), h[2] + Math.sin(a) * 1.5, .30, c[0], c[1], c[2], open); }
		}
		// mana in the other palms, stronger when he casts or pulls
		float power = Math.max(f.pull, Math.max(f.cast, f.grip));
		for (int i = power > 0f ? 0 : 1; i < 4; i++) {
			double[] p = rig.palm(i);
			float k = on * (i == 0 ? power : .45f + .55f * power) * Math.max(0f, 1f - f.slump) * Math.max(0f, 1f - offered(f, i));
			if (k <= .01f) continue;
			float[] c = i == 1 ? new float[]{.35f, .75f, 1f} : i == 2 ? new float[]{.78f, .38f, 1f} : i == 3 ? new float[]{1f, .62f, .85f} : new float[]{.85f, .55f, 1f};
			sprite(s, p[0], p[1], p[2], 1.25 + 1.1 * power, c[0], c[1], c[2], .60f * k);
			GL20.glUniform1f(planet.at("uMode"), 2f);
			for (int b = 0; b < 2; b++) lightning(s, p, rig.arms[i], b, (long)(t / 3) + 31 * i + 977 * b, c, k, power);
			GL20.glUniform1f(planet.at("uMode"), 1f);
		}
		// An arm he gives up goes to light, which rises to what he throws; its stump then bleeds embers, even when all else in him has gone out.
		GL20.glUniform1f(planet.at("uMode"), 1f);
		for (int i = 0; i < 4; i++) {
			float gone = offered(f, i), glow = f.alpha * Math.max(0f, 1f - f.death);
			if (gone <= .02f || glow <= .01f) continue;
			boolean burning = gone > .35f, lost = gone >= 1f;
			double[] p = rig.burning(i, gone), root = rig.burning(i, 1f);
			double beat = .85 + .15 * Math.sin(t * .22 + i);
			if (burning) {
				double r = lost ? 1.1 : 2.2;
				sprite(s, p[0], p[1], p[2], r * beat, 1f, .45f, .10f, .7f * glow);
				sprite(s, p[0], p[1], p[2], .4 * r * beat, 1f, .90f, .65f, glow);
			}
			int count = lost ? 16 : 34;
			for (int n = 0; n < count; n++) {
				double clock = t * (lost ? .016 : .045) + n / (double)count + i * .31, u = clock - Math.floor(clock), seed = n * 2.4 + Math.floor(clock) * 1.7 + i;
				double along = lost ? 0 : Math.abs(Math.sin(seed * 5.3)), rise = lost ? .4 * u - 6 * u * u : 7 * u * u;
				sprite(s, p[0] + (root[0] - p[0]) * along + (.25 + .5 * u) * Math.sin(seed), p[1] + (root[1] - p[1]) * along + rise,
						p[2] + (root[2] - p[2]) * along + (.25 + .5 * u) * Math.cos(seed * 1.3),
						(lost ? .22 : .26) * (1 - .6 * u), 1f, .66f - .3f * (float)u, .20f, glow * Math.min(1f, gone * 3f) * (float)(1 - u));
			}
		}
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		GL11.glDepthMask(true);
	}

	/** A bolt that leaves the palm along the fingers; it is another one every three ticks. */
	private static void lightning(State s, double[] from, float[][] arm, int which, long seed, float[] c, float k, float power) {
		Random r = new Random(seed * 341873128712L + 11);
		if (r.nextFloat() < .30f - .3f * power) return;
		float[] m = arm[OrathionRig.HAND];
		double[] d = {m[4] + m[8] * .6 + (r.nextDouble() - .5) * .9, m[5] + m[9] * .6 + (r.nextDouble() - .5) * .9, m[6] + m[10] * .6 + (r.nextDouble() - .5) * .9}, p = from.clone();
		int n = 9;
		double step = (.24 + .10 * r.nextDouble()) * (1 + .5 * power);
		double[][] q = new double[n + 1][];
		q[0] = p;
		for (int i = 1; i <= n; i++) { q[i] = new double[3]; for (int j = 0; j < 3; j++) q[i][j] = q[i - 1][j] + d[j] * step + (r.nextDouble() - .5) * step * 1.5; }
		for (int i = 0; i < n; i++) ribbon(s, q[i], q[i + 1], .11 * (1 - i / (double)n) + .02, c, k * (1f - .7f * i / n));
	}

	private static void ribbon(State s, double[] a, double[] b, double w, float[] c, float alpha) {
		double[] d = {b[0] - a[0], b[1] - a[1], b[2] - a[2]}, e = {a[0] - s.eye[0], a[1] - s.eye[1], a[2] - s.eye[2]};
		double x = d[1] * e[2] - d[2] * e[1], y = d[2] * e[0] - d[0] * e[2], z = d[0] * e[1] - d[1] * e[0], l = w / Math.max(1e-6, Math.sqrt(x * x + y * y + z * z));
		x *= l; y *= l; z *= l;
		GL11.glColor4f(c[0], c[1], c[2], alpha);
		GL11.glBegin(GL11.GL_QUADS);
		GL11.glTexCoord2f(0, -1); GL11.glVertex3d(a[0] - x, a[1] - y, a[2] - z);
		GL11.glTexCoord2f(0, 1); GL11.glVertex3d(a[0] + x, a[1] + y, a[2] + z);
		GL11.glTexCoord2f(1, 1); GL11.glVertex3d(b[0] + x, b[1] + y, b[2] + z);
		GL11.glTexCoord2f(1, -1); GL11.glVertex3d(b[0] - x, b[1] - y, b[2] - z);
		GL11.glEnd();
	}

	/** Brings a point nearer to the camera. */
	private static void towards(State s, double[] p, double by) {
		double x = s.eye[0] - p[0], y = s.eye[1] - p[1], z = s.eye[2] - p[2], k = Math.min(.5, by / Math.max(1e-6, Math.sqrt(x * x + y * y + z * z)));
		p[0] += x * k; p[1] += y * k; p[2] += z * k;
	}

	/** A round light that always faces the camera. */
	private static void sprite(State s, double x, double y, double z, double r, float red, float green, float blue, float alpha) {
		if (alpha <= .003f) return;
		float[] v = s.view;
		double k = r / s.scale;
		GL11.glColor4f(red, green, blue, alpha);
		GL11.glBegin(GL11.GL_QUADS);
		for (int i = 0; i < 4; i++) {
			double a = i == 0 || i == 3 ? -1 : 1, b = i < 2 ? -1 : 1;
			GL11.glTexCoord2d(a, b);
			GL11.glVertex3d(x + (v[0] * a + v[1] * b) * k, y + (v[4] * a + v[5] * b) * k, z + (v[8] * a + v[9] * b) * k);
		}
		GL11.glEnd();
	}

	// ------------------------------------------------------------------ graphics state

	/** What the graphics card had before, and the camera seen from the body's own space. */
	private static final class State {
		final float[] view = new float[16], proj = new float[16];
		final double[] eye = new double[3];
		/** Length of one unit of the body as the camera sees it. */
		final double scale;
		final float far;
		private final int program, unit, texture;
		private final int[] blend;

		State(float size) {
			read(GL11.GL_MODELVIEW_MATRIX, view);
			read(GL11.GL_PROJECTION_MATRIX, proj);
			for (int i = 0; i < 12; i++) view[i] *= size;
			double k = 0;
			for (int i = 0; i < 3; i++) k += view[i] * view[i];
			scale = Math.sqrt(k);
			for (int i = 0; i < 3; i++) eye[i] = -(view[i * 4] * view[12] + view[i * 4 + 1] * view[13] + view[i * 4 + 2] * view[14]) / k;
			// a little before the distance at which this projection stops; 0 when it is not a perspective
			float end = proj[14] / (proj[10] + 1f);
			far = proj[11] < -.5f && end > 0f && end < 1e6f ? end * .85f : 0f;
			program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
			unit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
			blend = GraphicsCompat.saveBlend();
			GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_POLYGON_BIT | GL11.GL_CURRENT_BIT);
			GraphicsCompat.activeTexture(GL13.GL_TEXTURE0);
			texture = GL11.glGetInteger(GL12.GL_TEXTURE_BINDING_3D);
			GL11.glBindTexture(GL12.GL_TEXTURE_3D, noise);
			GL11.glEnable(GL11.GL_BLEND);
			GraphicsCompat.normalBlend();
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glEnable(GL11.GL_DEPTH_TEST);
			GL11.glDepthFunc(GL11.GL_LEQUAL);
			GL11.glDepthMask(true);
		}

		private static void read(int what, float[] into) {
			sixteen.clear();
			GL11.glGetFloat(what, sixteen);
			for (int i = 0; i < 16; i++) into[i] = sixteen.get(i);
		}

		void restore() {
			GraphicsCompat.activeTexture(GL13.GL_TEXTURE0);
			GL11.glBindTexture(GL12.GL_TEXTURE_3D, texture);
			GraphicsCompat.activeTexture(unit);
			GL20.glUseProgram(program);
			GL11.glPopAttrib();
			GraphicsCompat.restoreBlend(blend);
			GL11.glColor4f(1f, 1f, 1f, 1f);
		}
	}

	private static void matrix(int at, float[] m) {
		sixteen.clear();
		sixteen.put(m).flip();
		GL20.glUniformMatrix4(at, false, sixteen);
	}

	/** The shader works with small numbers; the steady movements repeat at this point, after two hours. */
	private static float wrapped(double time) {
		return (float)(time % 144000d);
	}

	private static final class Program {
		final int id;
		private final java.util.Map<String, Integer> places = new java.util.HashMap<String, Integer>();

		Program(String name, String... attributes) throws IOException {
			id = SceneShader.compile(name, attributes);
		}

		int at(String uniform) {
			Integer p = places.get(uniform);
			if (p == null) places.put(uniform, p = GL20.glGetUniformLocation(id, uniform));
			return p;
		}

		void use(State s) {
			GL20.glUseProgram(id);
			GL20.glUniform1i(at("uNoise"), 0);
			matrix(at("uView"), s.view);
			matrix(at("uProj"), s.proj);
			GL20.glUniform1f(at("uFar"), s.far);
			GL20.glUniform3f(at("uEye"), (float)s.eye[0], (float)s.eye[1], (float)s.eye[2]);
			if (at("uClipPlane") >= 0) {
				if (clipActive) GL20.glUniform4f(at("uClipPlane"), clipEye[0], clipEye[1], clipEye[2], clipEye[3]);
				else GL20.glUniform4f(at("uClipPlane"), 0f, 0f, 0f, 1f);
			}
			if (at("uGone") >= 0) GL20.glUniform4f(at("uGone"), 0f, 1f, 0f, -1f);
			if (at("uLight") >= 0) GL20.glUniform3f(at("uLight"), .5025f, .6852f, .5272f);
		}
	}

	// ------------------------------------------------------------------ loading

	/** Loads everything on first use. The cinematics may call it earlier, so that no scene waits. */
	public static boolean load() {
		if (tried) return ready;
		tried = true;
		try {
			body = new Program("orathion_body", "aPos", "aNormal", "aLook", "aKind");
			planet = new Program("orathion_planet");
			DataInputStream in = new DataInputStream(new java.io.ByteArrayInputStream(bytes("models/orathion.bin.gz", true)));
			if (in.readInt() != 0x4F524154 || in.readInt() != 2) throw new IOException("not the body of Orathion");
			loadMesh(in, BODY);
			loadMesh(in, ARM);
			sphere(PLANET, 64);
			sphere(FAR_PLANET, 24);
			noise();
			ready = true;
		} catch (Throwable e) {
			LogManager.getLogger("AM2").error("Orathion will be drawn without his effects", e);
		}
		return ready;
	}

	private static byte[] bytes(String name, boolean zipped) throws IOException {
		InputStream raw = OrathionBody.class.getResourceAsStream(ASSETS + name);
		if (raw == null) throw new IOException("missing " + name);
		InputStream in = zipped ? new GZIPInputStream(new BufferedInputStream(raw)) : raw;
		try {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] b = new byte[16384];
			for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
			return out.toByteArray();
		} finally { in.close(); }
	}

	/** A mesh as tools/orathion/build_body.py writes it: columns of differences. */
	private static final class MeshData {
		final int count;
		final short[][] position = new short[3][];
		final byte[][] normal = new byte[3][], look = new byte[7][];
		final int[] triangles;

		MeshData(DataInputStream in) throws IOException {
			count = in.readInt();
			triangles = new int[in.readInt() * 3];
			for (int k = 0; k < 3; k++) { position[k] = new short[count]; short v = 0; for (int i = 0; i < count; i++) position[k][i] = v += in.readShort(); }
			for (int k = 0; k < 10; k++) { byte[] c = new byte[count]; in.readFully(c); for (int i = 1; i < count; i++) c[i] += c[i - 1]; if (k < 3) normal[k] = c; else look[k - 3] = c; }
			byte[] planes = new byte[triangles.length];
			for (int k = 24; k >= 0; k -= 8) { in.readFully(planes); for (int i = 0; i < planes.length; i++) triangles[i] |= (planes[i] & 255) << k; }
			for (int i = 0, next = 0; i < triangles.length; i++) { triangles[i] = next - triangles[i]; next = Math.max(next, triangles[i] + 1); }
		}
	}

	private static void loadMesh(DataInputStream in, int m) throws IOException {
		MeshData d = new MeshData(in);
		if (m == BODY) for (int i = 0; i < d.triangles.length; i++) if (d.position[1][d.triangles[i]] < 3.6f * MESH_SCALE) hem = i - i % 3 + 3;
		ByteBuffer v = BufferUtils.createByteBuffer(d.count * STRIDE).order(ByteOrder.nativeOrder());
		for (int i = 0; i < d.count; i++) {
			for (int k = 0; k < 3; k++) v.putFloat(d.position[k][i] / MESH_SCALE);
			for (int k = 0; k < 3; k++) v.put(d.normal[k][i]);
			v.put((byte)0).put(d.look[0][i]).put(d.look[4][i]).put(d.look[5][i]).put((byte)0);
			v.put(d.look[1][i]).put(d.look[2][i]).put(d.look[3][i]).put(d.look[6][i]);
		}
		v.flip();
		IntBuffer t = BufferUtils.createIntBuffer(d.triangles.length);
		t.put(d.triangles).flip();
		upload(m, v, t);
	}

	private static void upload(int m, ByteBuffer v, IntBuffer t) {
		counts[m] = t.remaining();
		vertices[m] = GL15.glGenBuffers();
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vertices[m]);
		GL15.glBufferData(GL15.GL_ARRAY_BUFFER, v, GL15.GL_STATIC_DRAW);
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
		indices[m] = GL15.glGenBuffers();
		GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, indices[m]);
		GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, t, GL15.GL_STATIC_DRAW);
		GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, 0);
	}

	private static void sphere(int mesh, int rows) {
		int columns = rows * 2;
		ByteBuffer v = BufferUtils.createByteBuffer((rows + 1) * (columns + 1) * 12).order(ByteOrder.nativeOrder());
		IntBuffer t = BufferUtils.createIntBuffer(rows * columns * 6);
		for (int i = 0; i <= rows; i++) for (int j = 0; j <= columns; j++) {
			double a = Math.PI * i / rows, b = 2 * Math.PI * j / columns;
			v.putFloat((float)(Math.sin(a) * Math.cos(b))).putFloat((float)Math.cos(a)).putFloat((float)(Math.sin(a) * Math.sin(b)));
			if (i < rows && j < columns) { int p = i * (columns + 1) + j, q = p + columns + 1; t.put(p).put(p + 1).put(q).put(p + 1).put(q + 1).put(q); }
		}
		v.flip(); t.flip();
		upload(mesh, v, t);
	}

	/** 64 x 64 x 64 of cloudy noise that repeats without a seam: three fields in one texture. */
	private static void noise() {
		int n = NOISE;
		ByteBuffer out = BufferUtils.createByteBuffer(n * n * n * 4);
		float[][] f = {ground(), clouds(n, new int[]{16, 32}, 2), clouds(n, new int[]{7, 14}, 3)};
		for (int i = 0; i < n * n * n; i++) { for (int k = 0; k < 3; k++) out.put((byte)Math.max(0, Math.min(255, (int)(f[k][i] * 255f)))); out.put((byte)-1); }
		out.flip();
		noise = GL11.glGenTextures();
		int before = GL11.glGetInteger(GL12.GL_TEXTURE_BINDING_3D);
		GL11.glBindTexture(GL12.GL_TEXTURE_3D, noise);
		GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
		GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
		GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
		GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
		GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
		GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
		GL12.glTexImage3D(GL12.GL_TEXTURE_3D, 0, GL11.GL_RGBA8, n, n, n, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, out);
		GL11.glBindTexture(GL12.GL_TEXTURE_3D, before);
	}

	/** Side of the cube of noise. */
	public static final int NOISE = 64;

	/** The noise the living world's lands come from, for whoever builds the same lands in another way. */
	public static float[] ground() {
		return clouds(NOISE, new int[]{7, 14, 28}, 1);
	}

	private static float[] clouds(int n, int[] cells, long seed) {
		float[] out = new float[n * n * n];
		float amplitude = 1f, sum = 0f;
		for (int c : cells) {
			Random r = new Random(seed * 7919 + c);
			float[] g = new float[c * c * c];
			for (int i = 0; i < g.length; i++) g[i] = r.nextFloat();
			int[] lo = new int[n], hi = new int[n];
			float[] w = new float[n];
			for (int i = 0; i < n; i++) { float p = (i + .5f) * c / n; int k = (int)p; float q = p - k; lo[i] = k % c; hi[i] = (k + 1) % c; w[i] = q * q * (3 - 2 * q); }
			for (int z = 0, i = 0; z < n; z++) for (int y = 0; y < n; y++) for (int x = 0; x < n; x++, i++) {
				float v = 0f;
				for (int k = 0; k < 8; k++) {
					int cx = (k & 1) == 0 ? lo[x] : hi[x], cy = (k & 2) == 0 ? lo[y] : hi[y], cz = (k & 4) == 0 ? lo[z] : hi[z];
					v += g[(cz * c + cy) * c + cx] * ((k & 1) == 0 ? 1 - w[x] : w[x]) * ((k & 2) == 0 ? 1 - w[y] : w[y]) * ((k & 4) == 0 ? 1 - w[z] : w[z]);
				}
				out[i] += v * amplitude;
			}
			sum += amplitude;
			amplitude *= .5f;
		}
		for (int i = 0; i < out.length; i++) out[i] = Math.max(0f, Math.min(1f, .5f + (out[i] / sum - .5f) * 1.25f));
		return out;
	}

	// ------------------------------------------------------------------ without shaders

	/** Very old graphics: the body at rest, in plain colours and light, from a display list. */
	private static void drawPlain() {
		if (fallback < 0) return;
		if (fallback == 0) {
			fallback = -1;
			try {
				DataInputStream in = new DataInputStream(new java.io.ByteArrayInputStream(bytes("models/orathion.bin.gz", true)));
				in.readInt();
				int meshes = in.readInt();
				rig.compute(new OrathionFrame());
				int list = GL11.glGenLists(1);
				GL11.glNewList(list, GL11.GL_COMPILE);
				for (int m = 0; m < meshes; m++) plainMesh(in, m == 0 ? new float[][][]{rig.body} : rig.arms);
				GL11.glEndList();
				fallback = list;
			} catch (IOException e) { return; }
		}
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
		int unit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
		for (int i = 1; i >= 0; i--) { GL13.glActiveTexture(GL13.GL_TEXTURE0 + i); GL11.glDisable(GL11.GL_TEXTURE_2D); }   // the light map too
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glDisable(GL11.GL_FOG);
		GL11.glCallList(fallback);
		GL13.glActiveTexture(unit);
		GL11.glPopAttrib();
	}

	private static final int[] PLAIN = {0, 0x3A1F78, 0xE0A040, 0x4A3590, 0x7FE8FF, 0x7A2FD0, 0x8A55D8, 0x4A2596, 0xFFE09A, 0xBFE4FF, 0x5FD8FF, 0x4A2A96};

	private static void plainMesh(DataInputStream in, float[][][] copies) throws IOException {
		MeshData d = new MeshData(in);
		GL11.glBegin(GL11.GL_TRIANGLES);
		for (float[][] b : copies) for (int i : d.triangles) {
			int c = PLAIN[d.look[1][i]];
			float shade = (.35f + .65f * (d.look[0][i] & 255) / 255f) * (.75f + .25f * d.normal[1][i] / 127f);
			GL11.glColor3f((c >> 16) / 255f * shade, (c >> 8 & 255) / 255f * shade, (c & 255) / 255f * shade);
			int bone = (d.look[4][i] & 255) > 127 ? d.look[3][i] : d.look[2][i];
			double[] v = OrathionRig.apply(b[bone], new double[]{d.position[0][i] / MESH_SCALE, d.position[1][i] / MESH_SCALE, d.position[2][i] / MESH_SCALE});
			GL11.glVertex3d(v[0] * UNIT, v[1] * UNIT, v[2] * UNIT);
		}
		GL11.glEnd();
	}
}

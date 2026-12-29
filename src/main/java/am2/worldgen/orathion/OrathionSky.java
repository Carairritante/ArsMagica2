package am2.worldgen.orathion;

import am2.AMCore;
import am2.bosses.orathion.EntityOrathion;
import am2.bosses.orathion.OrathionFrame;
import am2.bosses.orathion.client.OrathionBody;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.IRenderHandler;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;
import java.util.Random;

/** The sky of Orathion's place: nebula, stars, dead planets and a sea of clouds with no end. */
@SideOnly(Side.CLIENT)
public final class OrathionSky extends IRenderHandler {
	public static final OrathionSky INSTANCE = new OrathionSky();
	static final IRenderHandler NO_CLOUDS = new IRenderHandler() {
		@Override
		public void render(float partialTicks, WorldClient world, Minecraft mc){
		}
	};

	private static final float SIZE = 90;
	/** How the haze looks when the world is about to end. */
	private static final float[] WRATH = { .52F, .17F, .16F };

	private static float mood, shown;
	private static long lastFrame, readySince;
	private static int stars = -1;

	private OrathionSky(){
	}

	/** 0 is the calm purple sky, 1 is red and gold. The sky takes about two seconds to follow. */
	public static void setMood(float value){
		mood = Math.max(0, Math.min(1, value));
	}

	static float mood(){
		return shown;
	}

	static void forget(){
		mood = shown = 0;
		began = 0;
	}

	/** The colour of what is far away. */
	static Vec3 haze(){
		float[] h = OrathionArt.HAZE;
		return Vec3.createVectorHelper(OrathionArt.mix(h[0], WRATH[0], shown), OrathionArt.mix(h[1], WRATH[1], shown), OrathionArt.mix(h[2], WRATH[2], shown));
	}

	private static double began;
	private static boolean staged;
	private static final OrathionFrame FRAME = new OrathionFrame();
	private static final FloatBuffer LENS = BufferUtils.createFloatBuffer(16);
	private static final double SHOWN = 4000, CLOSEST = .5;

	/** The clock of the great planets, in ticks since the place was entered. */
	public static double orbit(){
		if (began == 0) began = seconds();
		return (seconds() - began) * 20;
	}

	/** While a scene draws the sky it also draws the great planets, or leaves them out. */
	public static void stage(boolean on){
		staged = on;
	}

	/** The planets that turn over the arena. When Orathion is there he carries them, with the same clock. */
	private static void greatPlanets(float partialTicks, WorldClient world, Minecraft mc, float seen){
		EntityLivingBase eye = mc.renderViewEntity;
		if (staged || eye == null || !OrathionRealm.isRealm(world)) return;
		int slot = OrathionRealm.slotOf(eye.posX);
		for (Object o : world.loadedEntityList)
			if (o instanceof EntityOrathion && OrathionRealm.slotOf(((EntityOrathion)o).posX) == slot) return;
		LENS.clear();
		GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, LENS);
		LENS.put(10, (float)(-(SHOWN + CLOSEST) / (SHOWN - CLOSEST))).put(14, (float)(-2 * SHOWN * CLOSEST / (SHOWN - CLOSEST))).rewind();
		GL11.glMatrixMode(GL11.GL_PROJECTION);
		GL11.glPushMatrix();
		GL11.glLoadMatrix(LENS);
		GL11.glMatrixMode(GL11.GL_MODELVIEW);
		GL11.glPushMatrix();
		GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
		try {
			GL11.glDisable(GL11.GL_FOG);
			GL11.glEnable(GL11.GL_DEPTH_TEST);
			GL11.glDepthMask(true);
			GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
			GL11.glTranslated(OrathionRealm.bossX(slot) - eye.lastTickPosX - (eye.posX - eye.lastTickPosX) * partialTicks,
					OrathionRealm.bossY() - eye.lastTickPosY - (eye.posY - eye.lastTickPosY) * partialTicks,
					OrathionRealm.bossZ() - eye.lastTickPosZ - (eye.posZ - eye.lastTickPosZ) * partialTicks);
			FRAME.ownSky = true;
			FRAME.planets = seen;
			FRAME.time = FRAME.orbit = orbit();
			OrathionBody.drawOrbits(FRAME);
			GL11.glDepthMask(true);
			GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
		} finally {
			GL11.glPopAttrib();
			GL11.glPopMatrix();
			GL11.glMatrixMode(GL11.GL_PROJECTION);
			GL11.glPopMatrix();
			GL11.glMatrixMode(GL11.GL_MODELVIEW);
		}
	}

	static double seconds(){
		return Minecraft.getSystemTime() / 1000.0;
	}

	@Override
	public void render(float partialTicks, WorldClient world, Minecraft mc){
		long now = Minecraft.getSystemTime();
		float passed = Math.min(.1F, (now - lastFrame) / 1000F);
		lastFrame = now;
		shown += Math.max(-passed * .5F, Math.min(passed * .5F, mood - shown));
		boolean ready = OrathionArt.ready();
		if (!ready) readySince = now;
		// The pictures come in softly over the plain colour of the haze.
		float seen = ready ? Math.min(1, (now - readySince) / 1200F) : 0;

		OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_CURRENT_BIT);
		GL11.glDisable(GL11.GL_FOG);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glDisable(GL11.GL_DEPTH_TEST);
		GL11.glDepthMask(false);
		GL11.glEnable(GL11.GL_BLEND);
		OpenGlHelper.glBlendFunc(770, 771, 1, 0);
		if (seen > 0){
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			dome(seen);
			wrath(seen);
			stars(seen);
			planets(seen);
			OrathionFarIslands.draw(partialTicks, seen);
			if (!AMCore.config.NoGFX()) greatPlanets(partialTicks, world, mc, seen);
		}
		GL11.glPopAttrib();
		OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
		GL11.glPopAttrib();
		OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
		GL11.glColor4f(1, 1, 1, 1);
	}

	private static void dome(float seen){
		Tessellator t = Tessellator.instance;
		double[] d = new double[3];
		float r = OrathionArt.mix(1, 1.45F, shown), g = OrathionArt.mix(1, .72F, shown), b = OrathionArt.mix(1, .40F, shown);
		// Colours stop at 1, so the red sky is the same picture with less of the rest.
		float most = Math.max(1, r);
		for (int face = 0; face < 6; face++){
			OrathionArt.bind(face);
			t.startDrawingQuads();
			t.setColorRGBA_F(r / most, g / most, b / most, seen);
			for (int c = 0; c < 4; c++){
				int u = c == 1 || c == 2 ? 1 : 0, v = c > 1 ? 1 : 0;
				OrathionArt.direction(face, 2 * u - 1, 2 * v - 1, d);
				// Half a pixel in: the outermost row belongs to the edge.
				double half = .5 / OrathionArt.FACE;
				t.addVertexWithUV(d[0] * SIZE, d[1] * SIZE, d[2] * SIZE, half + u * (1 - 2 * half), half + v * (1 - 2 * half));
			}
			t.draw();
		}
	}

	/** Fire along the horizon, only when the end is near. */
	private static void wrath(float seen){
		if (shown < .01F) return;
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		OpenGlHelper.glBlendFunc(770, 1, 1, 0);
		GL11.glShadeModel(GL11.GL_SMOOTH);
		Tessellator t = Tessellator.instance;
		float power = shown * seen * (float)(.8 + .2 * Math.sin(seconds() * 2.1));
		double[] height = { -.34, -.03, .10, .55 };
		float[] strong = { 0, .55F, .42F, 0 };
		for (int band = 0; band < 3; band++){
			t.startDrawing(GL11.GL_QUAD_STRIP);
			for (int i = 0; i <= 48; i++){
				double turn = i * Math.PI / 24, x = Math.sin(turn) * SIZE * .8, z = Math.cos(turn) * SIZE * .8;
				float wave = (float)(.75 + .25 * Math.sin(turn * 5 + seconds() * .3));
				for (int k = 0; k < 2; k++){
					t.setColorRGBA_F(1, .42F - .1F * (band + k), .10F, strong[band + k] * power * wave);
					t.addVertex(x, height[band + k] * SIZE, z);
				}
			}
			t.draw();
		}
		GL11.glShadeModel(GL11.GL_FLAT);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		OpenGlHelper.glBlendFunc(770, 771, 1, 0);
	}

	// ---------------------------------------------------------------- stars

	private static final int GROUPS = 4;

	private static void stars(float seen){
		if (stars < 0){
			stars = GL11.glGenLists(GROUPS);
			Random random = new Random(4021);
			for (int g = 0; g < GROUPS; g++){
				GL11.glNewList(stars + g, GL11.GL_COMPILE);
				Tessellator t = Tessellator.instance;
				t.startDrawing(GL11.GL_TRIANGLES);
				for (int i = 0; i < 620; i++) star(t, random, g);
				t.draw();
				GL11.glEndList();
			}
		}
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		OpenGlHelper.glBlendFunc(770, 1, 1, 0);
		GL11.glShadeModel(GL11.GL_SMOOTH);
		// The card has no per-list alpha for baked colours, so each group shines by its blend constant.
		for (int g = 0; g < GROUPS; g++){
			float shine = seen * (float)(.72 + .28 * Math.sin(seconds() * (.7 + .37 * g) + g * 1.9)) * (1 - .45F * shown);
			org.lwjgl.opengl.GL14.glBlendColor(shine, shine, shine, shine);
			GL11.glBlendFunc(GL11.GL_CONSTANT_COLOR, GL11.GL_ONE);
			GL11.glCallList(stars + g);
		}
		GL11.glShadeModel(GL11.GL_FLAT);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		OpenGlHelper.glBlendFunc(770, 771, 1, 0);
	}

	private static void star(Tessellator t, Random random, int group){
		double y = -.02 + 1.02 * random.nextDouble(), turn = random.nextDouble() * Math.PI * 2, flat = Math.sqrt(Math.max(0, 1 - y * y));
		double[] d = { flat * Math.sin(turn), y, flat * Math.cos(turn) }, a = new double[3], b = new double[3];
		sides(d, a, b);
		float bright = (float)(.25 + .75 * Math.pow(random.nextDouble(), 2.4)) * OrathionArt.smooth(-.02F, .28F, (float)y);
		float warm = random.nextFloat();
		float r = bright * (warm < .3F ? .72F : 1), g = bright * (warm < .3F ? .84F : warm > .8F ? .82F : .95F), l = bright * (warm > .8F ? .62F : 1);
		boolean big = random.nextInt(26) == 0;
		double size = big ? .42 + .35 * random.nextDouble() : .075 + .14 * Math.pow(random.nextDouble(), 3);
		// A small star is a diamond; a big one has four long points.
		int points = big ? 8 : 4;
		for (int i = 0; i < points; i++){
			double from = i * 2 * Math.PI / points, to = (i + 1) * 2 * Math.PI / points;
			double rf = big && i % 2 == 1 ? size * .16 : size * (big ? 1.7 : 1), rt = big && i % 2 == 0 ? size * .16 : size * (big ? 1.7 : 1);
			t.setColorOpaque_F(r, g, l);
			point(t, d, a, b, 0, 0);
			if (big) t.setColorOpaque_F(0, 0, 0);
			else t.setColorOpaque_F(r * .55F, g * .55F, l * .55F);
			point(t, d, a, b, Math.cos(from) * rf, Math.sin(from) * rf);
			point(t, d, a, b, Math.cos(to) * rt, Math.sin(to) * rt);
		}
	}

	/** Two directions across d. */
	static void sides(double[] d, double[] a, double[] b){
		double n = Math.sqrt(d[0] * d[0] + d[2] * d[2]);
		if (n < 1e-6){ a[0] = 1; a[1] = a[2] = 0; }
		else { a[0] = -d[2] / n; a[1] = 0; a[2] = d[0] / n; }
		b[0] = a[1] * d[2] - a[2] * d[1];
		b[1] = a[2] * d[0] - a[0] * d[2];
		b[2] = a[0] * d[1] - a[1] * d[0];
	}

	private static void point(Tessellator t, double[] d, double[] a, double[] b, double u, double v){
		double far = 88;
		t.addVertex(d[0] * far + a[0] * u + b[0] * v, d[1] * far + a[1] * u + b[1] * v, d[2] * far + a[2] * u + b[2] * v);
	}

	// ---------------------------------------------------------------- planets

	/** Turn from the north to the east, height, size (all in degrees), kind and tilt of the ring (0 = none). None is close to Orathion, who stands at north. */
	private static final double[][] PLANETS = {
			{ 176, 31, 9.5, 1, .42 }, { 137, 50, 2.6, 0, 0 }, { 222, 22, 3.3, 3, 0 }, { 103, 24, 3.8, 2, -.5 }, { 262, 41, 4.3, 4, 0 },
			{ 291, 17, 1.7, 0, 0 }, { 66, 47, 2.0, 3, 0 }, { 311, 62, 1.8, 2, 0 }, { 200, 68, 1.5, 0, 0 }, { 84, 12, 1.2, 1, .3 } };

	private static void planets(float seen){
		Tessellator t = Tessellator.instance;
		double[] a = new double[3], b = new double[3];
		for (double[] p : PLANETS){
			double turn = Math.toRadians(p[0]), high = Math.toRadians(p[1]), size = 84 * Math.tan(Math.toRadians(p[2]));
			double[] d = { Math.cos(high) * Math.sin(turn), Math.sin(high), -Math.cos(high) * Math.cos(turn) };
			sides(d, a, b);
			if (p[4] != 0) ring(d, a, b, size, p[4], false, seen);
			OrathionArt.bind(OrathionArt.PLANETS + (int)p[3]);
			float dim = 1 - .25F * shown;
			t.startDrawingQuads();
			t.setColorRGBA_F(1, dim, dim, seen);
			double s = size * 1.14;
			for (int c = 0; c < 4; c++){
				int u = c == 1 || c == 2 ? 1 : 0, v = c > 1 ? 1 : 0;
				double x = (2 * u - 1) * s, y = (2 * v - 1) * s;
				t.addVertexWithUV(d[0] * 84 + a[0] * x + b[0] * y, d[1] * 84 + a[1] * x + b[1] * y, d[2] * 84 + a[2] * x + b[2] * y, u, v);
			}
			t.draw();
			if (p[4] != 0) ring(d, a, b, size, p[4], true, seen);
		}
	}

	/** Half of a flat ring: the one behind the planet, or the one in front of it. */
	private static void ring(double[] d, double[] a, double[] b, double size, double tilt, boolean front, float seen){
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glShadeModel(GL11.GL_SMOOTH);
		Tessellator t = Tessellator.instance;
		double co = Math.cos(tilt), si = Math.sin(tilt), flat = .27;
		double[] radius = { 1.28, 1.36, 1.62, 1.70, 1.74, 1.98, 2.14, 2.2 };
		float[] strong = { 0, .55F, .85F, .15F, .5F, .75F, .35F, 0 };
		for (int k = 0; k < radius.length - 1; k++){
			t.startDrawing(GL11.GL_QUAD_STRIP);
			for (int i = 0; i <= 40; i++){
				double turn = (front ? Math.PI : 0) + i * Math.PI / 40;
				for (int e = 0; e < 2; e++){
					double r = radius[k + e] * size, x = Math.cos(turn) * r, y = Math.sin(turn) * r * flat;
					double u = x * co - y * si, v = x * si + y * co;
					// The planet's shadow falls on the side away from its light.
					float lit = front ? 1 : (float)(.35 + .65 * OrathionArt.smooth(-.1F, .9F, (float)Math.abs(Math.cos(turn) - .35)));
					t.setColorRGBA_F(.86F * lit, .70F * lit, .56F * lit, strong[k + e] * seen);
					t.addVertex(d[0] * 84 + a[0] * u + b[0] * v, d[1] * 84 + a[1] * u + b[1] * v, d[2] * 84 + a[2] * u + b[2] * v);
				}
			}
			t.draw();
		}
		GL11.glShadeModel(GL11.GL_FLAT);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
	}
}

package am2.client.vfx;

import am2.spell.components.Tornado;
import am2.spell.components.TornadoShape;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GLContext;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Draws the Golden Spell Tornado.
 *
 * It forms instead of appearing: clouds gather and turn, a thin rope comes down crooked while the
 * dust climbs, and when they meet the funnel swells to its category. It ends by thinning, breaking
 * in the middle and letting its debris fall.
 *
 * The cost is kept low by drawing few large textured sheets, each only on the side that faces the
 * camera. The edges of a sheet fade as it turns away from the eye, which is what gives it volume.
 * No particles are used, and the textures are made by TornadoTextures.
 */
@SideOnly(Side.CLIENT)
public final class TornadoVFX {

	private static final ResourceLocation PUFF = new ResourceLocation("arsmagica2", "textures/misc/vfx/storm_cloud.png");
	private static final int DEPTH_CLAMP = 0x864F;

	private static final int[] MAX_BLOCKS = {220, 110, 44};
	private static final double CULL_DIST_SQ = 340.0 * 340.0;
	private static final double GRAVITY = 22.0;
	private static final double TAU = Math.PI * 2.0;
	/** Formation given to storms whose server sends no age: Orathion's starts to hurt after 30 ticks. */
	private static final int SHORT_FORMATION = 30;

	private static final Map<Integer, Storm> storms = new ConcurrentHashMap<Integer, Storm>();
	private static final Random RANDOM = new Random();
	private static final FloatBuffer FOG = ByteBuffer.allocateDirect(64).order(ByteOrder.nativeOrder()).asFloatBuffer();
	private static final float[] PALETTE = new float[12];

	/** One sheet of vertices at a time: position from the camera, texture place, colour. */
	private static final int MAX_SIDE = 57;
	private static final double[] VX = new double[MAX_SIDE * MAX_SIDE], VY = new double[MAX_SIDE * MAX_SIDE], VZ = new double[MAX_SIDE * MAX_SIDE];
	private static final double[] VU = new double[MAX_SIDE * MAX_SIDE], VV = new double[MAX_SIDE * MAX_SIDE];
	private static final float[] VR = new float[MAX_SIDE * MAX_SIDE], VG = new float[MAX_SIDE * MAX_SIDE], VB = new float[MAX_SIDE * MAX_SIDE], VA = new float[MAX_SIDE * MAX_SIDE];

	/** What is the same for the whole frame. */
	private static double camX, camY, camZ, sunX, sunY, sunZ;
	private static float fogR, fogG, fogB, daylight;
	private static int quality;

	private TornadoVFX() {}

	/** Colours of one kind of storm. */
	private static final class Look {
		final float[] low, high, cloud, wisp;
		final float glow;

		Look(float[] low, float[] high, float[] cloud, float[] wisp, float glow) {
			this.low = low;
			this.high = high;
			this.cloud = cloud;
			this.wisp = wisp;
			this.glow = glow;
		}
	}

	private static float[] rgb(double r, double g, double b) { return new float[]{(float) r, (float) g, (float) b}; }

	private static final Look[] LOOKS = {
			new Look(rgb(.56, .50, .43), rgb(.52, .55, .61), rgb(.27, .30, .36), rgb(.86, .89, .94), 0f),
			new Look(rgb(1.3, .62, .12), rgb(.46, .15, .08), rgb(.24, .12, .10), rgb(1.0, .50, .12), 1f),
			new Look(rgb(.32, .37, .50), rgb(.22, .29, .46), rgb(.15, .18, .29), rgb(.42, .70, 1.0), .7f),
			new Look(rgb(1.05, 1.15, 1.2), rgb(.66, .88, 1.05), rgb(.50, .62, .74), rgb(1.0, 1.0, 1.0), 0f),
			new Look(rgb(1.0, 1.15, 1.18), rgb(.16, .50, .74), rgb(.20, .30, .41), rgb(.80, .96, 1.0), 0f),
	};

	static final class Storm {
		int entityId;
		double x, y, z;
		double prevX, prevY, prevZ;
		/** Where it is drawn in this frame. */
		double wx, wy, wz;
		float radius;
		int remainingTicks;
		int customColor;
		byte element;
		int tier;
		byte celestial;
		long bornMs, syncMs, touchMs, endMs, frameMs;
		int formation;
		boolean aged;
		volatile boolean over;

		// what is shown follows the numbers of the server without jumps
		double shownRadius, shownTier;
		double spin, wispSpin, cloudSpin;
		double formed, swell, end;
		float dustR = .46f, dustG = .40f, dustB = .33f;

		final List<OrbitingBlock> blocks = new ArrayList<OrbitingBlock>();
		final List<Bolt> bolts = new ArrayList<Bolt>();
		long nextBoltMs, nextFlashMs, thunderMs, flashMs = -10000L;
		double flashAngle, flashHeight;

		double seconds(long now) { return (now - bornMs) * 0.001; }

		double height() { return TornadoShape.height(shownTier, shownRadius); }

		/** 0 to 1: how much of the storm there is, for the sky, the light and the sound. */
		double power() {
			return formed < 1 ? 0.65 * formed : (1 - end) * (0.65 + 0.35 * swell);
		}
	}

	private static final class Bolt {
		LightningVFXHelper.BoltPath path;
		long bornMs;
	}

	public static final class OrbitingBlock {
		public Block block;
		public int meta;
		public float tintR, tintG, tintB;
		public double origX, origY, origZ;
		public double startHeightFrac;
		public double orbitAngle;
		public double angularVel;
		public double radialOffset;
		public double riseSpeed;
		public double rotX, rotY, rotZ;
		public double spinX, spinY, spinZ;
		public float scale;
		public long spawnTimeMs;
		public long lifeMs;

		public boolean ejected;
		public long ejectTimeMs;
		public double ejectX, ejectY, ejectZ;
		public double ejectVx, ejectVy, ejectVz;
		public boolean bounced;
		public long bounceTimeMs;
		public double bounceX, bounceY, bounceZ;
		public double bounceVx, bounceVy, bounceVz;

		double drawX, drawY, drawZ, half;
		boolean front;
	}

	// ------------------------------------------------------------------ what others call

	public static synchronized void clearAll() {
		for (Storm s : storms.values()) s.over = true;
		storms.clear();
	}

	public static boolean hasCataclysmicTornado() { return skyStrength() > 0; }

	/** How dark the sky of the whole world gets, 0 to 0.72. A little under F3, whose cloud is already above the vanilla ones, and nothing below that. */
	public static float skyStrength() {
		double most = 0;
		for (Storm s : storms.values()) if (s.tier >= 3) most = Math.max(most, s.power() * (s.tier == 3 ? 0.32 : 0.72));
		return (float) most;
	}

	/** Real rain falls only with the waterspout; under the others the sky darkens without its cost. */
	public static boolean bringsRain() {
		for (Storm s : storms.values()) if (s.tier >= 4 && s.element == Tornado.ELEMENT_WATER) return true;
		return false;
	}

	private static int getQuality() {
		Minecraft mc = Minecraft.getMinecraft();
		return (mc != null && mc.gameSettings != null) ? Math.max(0, Math.min(2, mc.gameSettings.particleSetting)) : 0;
	}

	public static synchronized void handleTornadoPacket(
			int entityId,
			double cx, double cy, double cz,
			float radius, int remainingTicks, int totalDuration, int customColor, byte element,
			byte fujitaTier, byte celestialMode,
			int[] blockIds, int[] metas, int[] bx, int[] by, int[] bz, int count
	) {
		handleTornadoPacket(entityId, cx, cy, cz, radius, remainingTicks, totalDuration, customColor, element,
				fujitaTier, celestialMode, blockIds, metas, bx, by, bz, count, -1, SHORT_FORMATION);
	}

	/** An age below zero means that the sender does not count it: the storm is born with its first packet. */
	public static synchronized void handleTornadoPacket(
			int entityId,
			double cx, double cy, double cz,
			float radius, int remainingTicks, int totalDuration, int customColor, byte element,
			byte fujitaTier, byte celestialMode,
			int[] blockIds, int[] metas, int[] bx, int[] by, int[] bz, int count, int age, int formation
	) {
		long now = Minecraft.getSystemTime();
		int tier = Math.max(1, Math.min(5, fujitaTier));
		Storm s = storms.get(entityId);
		boolean first = s == null;
		if (first) {
			if (remainingTicks <= 0) return;
			s = new Storm();
			s.entityId = entityId;
			s.x = s.prevX = s.wx = cx;
			s.y = s.prevY = s.wy = cy;
			s.z = s.prevZ = s.wz = cz;
			s.bornMs = now - Math.max(0, age) * 50L;
			s.frameMs = now;
			s.shownRadius = Math.max(4.0f, radius);
			s.shownTier = tier;
			s.spin = RANDOM.nextDouble() * TAU;
			groundColour(s);
		} else {
			// from where it is drawn now, so that a late packet does not make it jump
			s.prevX = s.wx;
			s.prevY = s.wy;
			s.prevZ = s.wz;
			s.x = cx;
			s.y = cy;
			s.z = cz;
			if (age >= 0) {
				long drift = now - age * 50L - s.bornMs;
				s.bornMs += Math.abs(drift) > 1500L ? drift : drift / 8;
			}
			// a category gained on the way is announced like a second touchdown
			if (tier > s.tier && s.touchMs != 0) {
				s.touchMs = now;
				play(s, "arsmagica2:guardian.air.burst", 6.0f, 0.62f);
			}
		}
		s.aged = age >= 0;
		s.formation = Math.max(1, formation);
		s.radius = Math.max(4.0f, radius);
		s.remainingTicks = Math.max(0, remainingTicks);
		s.customColor = customColor;
		s.element = element < 0 || element >= LOOKS.length ? 0 : element;
		s.tier = tier;
		s.celestial = celestialMode;
		s.syncMs = now;
		if (first) {
			storms.put(entityId, s);
			Minecraft mc = Minecraft.getMinecraft();
			if (mc != null && mc.getSoundHandler() != null && mc.theWorld != null) {
				mc.getSoundHandler().playSound(new TornadoSound(s));
				if (age < 20) play(s, "arsmagica2:guardian.air.rise", 5.0f, 0.55f);
			}
		}
		addBlocks(s, now, blockIds, metas, bx, by, bz, count);
	}

	private static void play(Storm s, String name, float volume, float pitch) {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc != null && mc.theWorld != null) mc.theWorld.playSound(s.x, s.y + 4.0, s.z, name, volume, pitch, false);
	}

	/** The dust has the colour of the ground it climbs from. */
	private static void groundColour(Storm s) {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc == null || mc.theWorld == null) return;
		int x = MathHelper.floor_double(s.x), y = MathHelper.floor_double(s.y) - 1, z = MathHelper.floor_double(s.z);
		try {
			Block b = mc.theWorld.getBlock(x, y, z);
			if (b == Blocks.grass) b = Blocks.dirt;
			int c = b.getMapColor(mc.theWorld.getBlockMetadata(x, y, z)).colorValue;
			if (c == 0) return;
			float red = (c >> 16 & 255) / 255f, green = (c >> 8 & 255) / 255f, blue = (c & 255) / 255f, grey = (red + green + blue) / 3;
			// in the air it is paler than on the ground
			s.dustR = .45f * s.dustR + .55f * (grey + (red - grey) * .40f);
			s.dustG = .45f * s.dustG + .55f * (grey + (green - grey) * .40f);
			s.dustB = .45f * s.dustB + .55f * (grey + (blue - grey) * .40f);
		} catch (RuntimeException modded) {
			// a modded block that cannot say its colour leaves the common dust
		}
	}

	private static void addBlocks(Storm s, long now, int[] ids, int[] metas, int[] bx, int[] by, int[] bz, int count) {
		if (count <= 0) return;
		int most = Math.min(MAX_BLOCKS[getQuality()], 60 + s.tier * 32);
		double height = s.height();
		for (int i = 0; i < count; i++) {
			Block blk = Block.getBlockById(ids[i]);
			if (blk == null || blk == Blocks.air) continue;
			while (s.blocks.size() >= most) s.blocks.remove(0);

			OrbitingBlock ob = new OrbitingBlock();
			ob.block = blk;
			ob.meta = metas[i] & 0xF;
			int col = 0xFFFFFF;
			try {
				col = blk.getBlockColor();
			} catch (Throwable ignored) {}
			ob.tintR = ((col >> 16) & 0xFF) / 255.0f;
			ob.tintG = ((col >> 8) & 0xFF) / 255.0f;
			ob.tintB = (col & 0xFF) / 255.0f;
			ob.origX = bx[i] + 0.5;
			ob.origY = by[i] + 0.5;
			ob.origZ = bz[i] + 0.5;
			ob.startHeightFrac = Math.max(0.02, Math.min(0.6, (ob.origY - s.y) / height));
			ob.orbitAngle = Math.atan2(ob.origZ - s.z, ob.origX - s.x);
			ob.angularVel = turn(s.shownTier) * (0.75 + RANDOM.nextDouble() * 0.6);
			ob.radialOffset = 0.8 + RANDOM.nextDouble() * RANDOM.nextDouble() * s.radius * 0.55;
			ob.riseSpeed = 0.07 + RANDOM.nextDouble() * 0.10;
			ob.rotX = RANDOM.nextDouble() * TAU;
			ob.rotY = RANDOM.nextDouble() * TAU;
			ob.rotZ = RANDOM.nextDouble() * TAU;
			ob.spinX = (RANDOM.nextDouble() - 0.5) * 6.5;
			ob.spinY = (RANDOM.nextDouble() - 0.5) * 6.5;
			ob.spinZ = (RANDOM.nextDouble() - 0.5) * 6.5;
			// a big storm also carries boulders, or its debris would be specks beside it
			ob.scale = 0.8f + RANDOM.nextFloat() * 0.4f + (s.tier >= 3 && RANDOM.nextInt(4) == 0 ? RANDOM.nextFloat() * 0.55f * (s.tier - 1) : 0f);
			ob.spawnTimeMs = now;
			ob.lifeMs = 6500L + RANDOM.nextInt(4500);
			s.blocks.add(ob);
		}
	}

	// ------------------------------------------------------------------ shape

	/** Turns of the wall in radians per second: a small funnel whirls, a giant one rolls. */
	private static double turn(double tier) { return 5.2 - tier * 0.62; }

	/** The axis is still at both ends and sways between them. */
	public static void evalSpineOffset(double f, double height, double timeSec, double[] outXZ) {
		double env = Math.sin(f * Math.PI), amp = height * 0.075 * env;
		outXZ[0] = (Math.sin(f * 4.2 + timeSec * 0.80) + 0.35 * Math.sin(f * 9.5 - timeSec * 1.30)) * amp;
		outXZ[1] = (Math.cos(f * 3.6 - timeSec * 0.66) + 0.35 * Math.cos(f * 8.3 + timeSec * 1.10)) * amp;
	}

	public static double evalFunnelRadius(double f, double baseRadius) {
		double k = Math.max(0.0, Math.min(1.0, f));
		return Math.max(2.6, baseRadius * (0.58 + 0.34 * k + 0.95 * k * k * k * k * k));
	}

	public static void evalBallisticPos(
			double ox, double oy, double oz,
			double vx, double vy, double vz,
			double dt, double[] outXYZ
	) {
		outXYZ[0] = ox + vx * dt;
		outXYZ[1] = oy + vy * dt - 0.5 * GRAVITY * dt * dt;
		outXYZ[2] = oz + vz * dt;
	}

	/** Where the point of the rope is: 1 in the cloud, 0 on the ground. */
	static double tip(double formed) {
		return 1 - TornadoShape.smooth((formed - TornadoShape.CLOUDS) / (1 - TornadoShape.CLOUDS));
	}

	/** How thick the funnel is at that height, against its full size; outAlpha[0] gets how solid it is. */
	static double body(double f, double formed, double swell, double end, float[] outAlpha) {
		double thick = 0.16 + 0.12 * formed + 0.72 * swell, solid = 1;
		if (formed < 1) {
			double t = tip(formed), over = (f - t) / 0.30;
			if (over <= 0) { outAlpha[0] = 0; return 0.02; }
			thick *= Math.pow(Math.min(1, over), 0.55);
			solid = Math.min(1, over * 3);
		}
		if (end > 0) {
			// it thins from the ground up, breaks a little below the middle and each half draws back
			thick *= 1 - 0.86 * TornadoShape.smooth(end * 1.7 - 0.25 * f);
			double gap = (end - 0.42) * 1.15, from = Math.abs(f - 0.42);
			if (gap > 0) {
				double left = Math.max(0, Math.min(1, (from - gap) / 0.12));
				solid *= left;
				thick *= 0.3 + 0.7 * left;
			}
		}
		outAlpha[0] = (float) solid;
		return Math.max(0.02, thick);
	}

	// ------------------------------------------------------------------ the frame

	public static synchronized void renderAll(float partialTicks) {
		if (storms.isEmpty()) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc == null || mc.theWorld == null || mc.thePlayer == null) return;

		long now = Minecraft.getSystemTime();
		net.minecraft.entity.EntityLivingBase eye = mc.renderViewEntity != null ? mc.renderViewEntity : mc.thePlayer;
		camX = eye.lastTickPosX + (eye.posX - eye.lastTickPosX) * partialTicks;
		camY = eye.lastTickPosY + (eye.posY - eye.lastTickPosY) * partialTicks;
		camZ = eye.lastTickPosZ + (eye.posZ - eye.lastTickPosZ) * partialTicks;

		for (Iterator<Storm> it = storms.values().iterator(); it.hasNext(); ) {
			Storm s = it.next();
			advance(mc, s, now);
			boolean lost = now - s.syncMs > 2500L && s.end <= 0 && now - s.syncMs > s.remainingTicks * 50L;
			if (lost) s.endMs = now;
			if (s.end >= 1 && (s.blocks.isEmpty() || now - s.endMs > 6000L)) {
				s.over = true;
				it.remove();
			}
		}
		if (storms.isEmpty()) return;

		quality = getQuality();
		FOG.clear();
		GL11.glGetFloat(GL11.GL_FOG_COLOR, FOG);
		fogR = FOG.get(0);
		fogG = FOG.get(1);
		fogB = FOG.get(2);
		daylight = 0.34f + 0.66f * mc.theWorld.getSunBrightness(partialTicks);
		double sun = mc.theWorld.getCelestialAngle(partialTicks) * TAU, up = Math.abs(Math.cos(sun));
		double side = Math.cos(sun) >= 0 ? -Math.sin(sun) : Math.sin(sun);
		double len = Math.sqrt(side * side + (up * .7 + .3) * (up * .7 + .3) + .16);
		sunX = side / len;
		sunY = (up * .7 + .3) / len;
		sunZ = -.4 / len;

		float prevBrightX = OpenGlHelper.lastBrightnessX;
		float prevBrightY = OpenGlHelper.lastBrightnessY;
		GL11.glPushMatrix();
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_POLYGON_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_LIGHTING_BIT);
		boolean clamped = false;
		try {
			// the cloud of an F5 passes the far plane of a short render distance
			if (GLContext.getCapabilities().OpenGL32 || GLContext.getCapabilities().GL_ARB_depth_clamp) {
				GL11.glEnable(DEPTH_CLAMP);
				clamped = true;
			}
			GL11.glDisable(GL11.GL_LIGHTING);
			RenderHelper.disableStandardItemLighting();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0f, 240.0f);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glDisable(GL11.GL_FOG);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			GL11.glShadeModel(GL11.GL_SMOOTH);
			GL11.glDepthMask(false);

			for (Storm s : storms.values()) {
				double dx = s.wx - camX, dz = s.wz - camZ;
				if (dx * dx + dz * dz > CULL_DIST_SQ) continue;
				draw(mc, s, now);
			}
		} finally {
			if (clamped) GL11.glDisable(DEPTH_CLAMP);
			GL11.glDepthMask(true);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevBrightX, prevBrightY);
			GL11.glPopAttrib();
			GL11.glPopMatrix();
		}
	}

	/** Brings the storm to this instant: size, spin, phase, flashes and debris. */
	private static void advance(Minecraft mc, Storm s, long now) {
		double dt = Math.max(0, Math.min(0.25, (now - s.frameMs) * 0.001));
		s.frameMs = now;
		double k = Math.min(1.0, (now - s.syncMs) / 150.0);
		s.wx = s.prevX + (s.x - s.prevX) * k;
		s.wy = s.prevY + (s.y - s.prevY) * k;
		s.wz = s.prevZ + (s.z - s.prevZ) * k;
		double follow = 1 - Math.exp(-dt * 1.8);
		s.shownRadius += (s.radius - s.shownRadius) * follow;
		s.shownTier += (s.tier - s.shownTier) * follow;

		double age = (now - s.bornMs) / 50.0;
		s.formed = Math.max(0, Math.min(1, age / s.formation));
		if (s.formed >= 1 && s.touchMs == 0) {
			long late = (long) ((age - s.formation) * 50);
			s.touchMs = Math.max(1, now - late);
			if (late < 700) touchdown(mc, s);
		}
		s.swell = s.formed < 1 ? 0 : TornadoShape.smooth((age - s.formation) / 26.0);

		double left = s.remainingTicks - (now - s.syncMs) / 50.0;
		if (s.endMs == 0 && left <= (s.aged ? TornadoShape.COLLAPSE : 1)) {
			s.endMs = now;
			play(s, "arsmagica2:guardian.air.soar", 5.0f, 0.5f);
		} else if (s.endMs != 0 && s.aged && left > TornadoShape.COLLAPSE + 10) {
			s.endMs = 0;
		}
		s.end = s.endMs == 0 ? 0 : Math.min(1, (now - s.endMs) / (TornadoShape.COLLAPSE * 50.0));

		double pace = 0.45 + 0.55 * s.formed;
		s.spin += dt * turn(s.shownTier) * pace;
		s.wispSpin += dt * turn(s.shownTier) * 1.38 * pace;
		s.cloudSpin += dt * (0.10 + 0.42 * s.formed);
		sparks(mc, s, now);
		moveBlocks(mc.theWorld, s, now);
	}

	private static void touchdown(Minecraft mc, Storm s) {
		play(s, "arsmagica2:guardian.air.burst", 3.0f + s.tier, 0.55f);
		if (s.tier >= 3) play(s, "arsmagica2:guardian.lightning.bolt", 3.0f + s.tier, 0.6f);
		s.flashMs = Minecraft.getSystemTime();
		s.flashHeight = 0.1;
		double reach = s.radius * 3.0 + 16, dx = mc.thePlayer.posX - s.x, dz = mc.thePlayer.posZ - s.z, far = Math.sqrt(dx * dx + dz * dz);
		if (far < reach) am2.spell.flight.FlightClient.shake((0.3 + 0.12 * s.tier) * (1 - far / reach) + 0.15);
	}

	private static void sparks(Minecraft mc, Storm s, long now) {
		for (Iterator<Bolt> it = s.bolts.iterator(); it.hasNext(); ) if (now - it.next().bornMs > 420L) it.remove();
		if (s.end > 0.3 || s.formed < 0.12) return;
		boolean electric = s.element == Tornado.ELEMENT_LIGHTNING;
		if (now >= s.nextFlashMs && (electric || s.tier >= 2)) {
			s.nextFlashMs = now + (electric ? 260 + RANDOM.nextInt(600) : 700 + RANDOM.nextInt(4200 - s.tier * 560));
			s.flashMs = now;
			s.flashAngle = RANDOM.nextDouble() * TAU;
			s.flashHeight = s.formed < 1 ? 0.95 : 0.25 + RANDOM.nextDouble() * 0.8;
		}
		if (now < s.nextBoltMs || !(electric || s.tier >= 4) || s.element == Tornado.ELEMENT_ICE) return;
		s.nextBoltMs = now + (electric ? 380 + RANDOM.nextInt(900) : 1500 + RANDOM.nextInt(s.tier >= 5 ? 1700 : 3200));
		double height = s.height(), a = RANDOM.nextDouble() * TAU, r = s.shownRadius * (1.3 + RANDOM.nextDouble() * 1.3);
		double b = a + (RANDOM.nextDouble() - 0.5) * 0.7, q = s.shownRadius * (1.6 + RANDOM.nextDouble());
		double ex = s.wx + Math.cos(a) * r, ez = s.wz + Math.sin(a) * r;
		Bolt bolt = new Bolt();
		bolt.bornMs = now;
		bolt.path = LightningVFXHelper.generateBolt(
				s.wx + Math.cos(b) * q, s.wy + height * 0.97, s.wz + Math.sin(b) * q,
				ex, ground(mc.theWorld, ex, ez, s.wy), ez,
				quality == 0 ? 24 : 12, height * 0.045, quality == 0 ? 3 : 1, quality == 0, RANDOM);
		s.bolts.add(bolt);
		s.flashMs = now;
		s.flashAngle = a;
		s.flashHeight = 0.95;
		if (now - s.thunderMs > 1300L) {
			s.thunderMs = now;
			mc.theWorld.playSound(ex, s.wy + 8, ez, "arsmagica2:guardian.lightning.bolt", 3.5f, 0.75f + RANDOM.nextFloat() * 0.3f, false);
		}
	}

	private static double ground(World w, double x, double z, double other) {
		int ix = MathHelper.floor_double(x), iz = MathHelper.floor_double(z);
		int h = w.getHeightValue(ix, iz);
		return h <= 0 ? other : h;
	}

	private static void draw(Minecraft mc, Storm s, long now) {
		Tessellator t = Tessellator.instance;
		Look look = LOOKS[s.element];
		double x = s.wx - camX, y = s.wy - camY, z = s.wz - camZ, height = s.height(), time = s.seconds(now);
		double far = Math.sqrt(x * x + z * z);
		int detail = Math.min(2, quality + (far > 170 ? 1 : 0));
		int slices = detail == 0 ? 44 : detail == 1 ? 30 : 20, rows = detail == 0 ? 40 : detail == 1 ? 26 : 16;
		float flash = (float) flash(s, now);

		// sheets that hide what is behind them
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		TornadoTextures.bind(TornadoTextures.CLOUD);
		t.startDrawingQuads();
		cloud(t, s, look, x, y + height, z, slices, flash, camY > s.wy + height);
		t.draw();

		blocks(mc, t, s, now, false);

		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		TornadoTextures.bind(TornadoTextures.WALL);
		t.startDrawingQuads();
		if (s.tier >= 4 && detail < 2 && s.swell > 0) satellites(t, s, look, x, y, z, height, time, flash, false);
		wall(t, s, look, x, y, z, height, time, 1.0, slices, rows, flash, false);
		if (s.tier >= 4 && detail < 2 && s.swell > 0) satellites(t, s, look, x, y, z, height, time, flash, true);
		t.draw();

		blocks(mc, t, s, now, true);

		if (look.glow > 0) GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		else GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		TornadoTextures.bind(TornadoTextures.WISP);
		t.startDrawingQuads();
		wall(t, s, look, x, y, z, height, time, 1.10, Math.max(16, slices - 12), Math.max(12, rows - 14), flash, true);
		t.draw();

		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		TornadoTextures.bind(TornadoTextures.CLOUD);
		t.startDrawingQuads();
		skirt(t, s, look, x, y, z, height, Math.max(16, slices - 12), detail == 0 ? 10 : 7);
		t.draw();
		puffs(mc, t, s, look, x, y, z, now, detail);
		lights(t, s, look, x, y, z, height, time, now, detail);
	}

	private static double flash(Storm s, long now) {
		double age = (now - s.flashMs) * 0.001;
		if (age < 0 || age > 0.5) return 0;
		// strikes twice, as lightning does
		return Math.max(1 - age / 0.10, (1 - (age - 0.13) / 0.37) * (age > 0.13 ? 0.75 : 0));
	}

	// ------------------------------------------------------------------ sheets

	/** Writes one vertex: fades into the distance, gets the light of the flash, and is kept in range. */
	private static void vertex(int i, double x, double y, double z, double u, double v, double r, double g, double b, double a, double lit) {
		VX[i] = x;
		VY[i] = y;
		VZ[i] = z;
		VU[i] = u;
		VV[i] = v;
		double haze = Math.min(0.42, Math.sqrt(x * x + y * y + z * z) / 520.0);
		VR[i] = LightningVFXHelper.clamp01((float) (r + (fogR - r) * haze + lit * 0.72));
		VG[i] = LightningVFXHelper.clamp01((float) (g + (fogG - g) * haze + lit * 0.85));
		VB[i] = LightningVFXHelper.clamp01((float) (b + (fogB - b) * haze + lit));
		VA[i] = LightningVFXHelper.clamp01((float) a);
	}

	/** Sends the sheet, without the squares that would not be seen. */
	private static void sheet(Tessellator t, int rows, int slices) {
		int stride = slices + 1;
		for (int j = 0; j < rows; j++) for (int i = 0; i < slices; i++) {
			int a = j * stride + i, b = a + stride, c = b + 1, d = a + 1;
			if (VA[a] < .012f && VA[b] < .012f && VA[c] < .012f && VA[d] < .012f) continue;
			send(t, a);
			send(t, b);
			send(t, c);
			send(t, d);
		}
	}

	private static void send(Tessellator t, int i) {
		t.setColorRGBA_F(VR[i], VG[i], VB[i], VA[i]);
		t.addVertexWithUV(VX[i], VY[i], VZ[i], VU[i], VV[i]);
	}

	private static void wall(Tessellator t, Storm s, Look look, double x, double y, double z, double height, double time,
							 double mult, int slices, int rows, float flash, boolean wisps) {
		double[] spine = new double[2];
		float[] solid = new float[1];
		int stride = slices + 1;
		double spin = wisps ? s.wispSpin : s.spin, sway = 1 + 1.1 * (1 - s.swell) + 1.5 * s.end;
		double light = look.glow > 0 && s.element == Tornado.ELEMENT_FIRE ? 1 : daylight;
		// repeats of the drawing around it: large enough to keep its grain, whole so that it closes
		int around = wisps ? 2 : Math.max(2, (int) Math.round(1.5 + s.shownTier * 0.5));
		double tall = TAU * s.shownRadius * 0.75 / around;
		if (s.customColor != -1) LightningVFXHelper.resolvePalette(s.customColor, PALETTE);
		double tint = s.customColor != -1 ? 0.38 : 0;
		for (int j = 0; j <= rows; j++) {
			double f = j / (double) rows;
			// closer rows near the ground, where it is seen from
			f = f * (0.7 + 0.3 * f);
			evalSpineOffset(f, height, time, spine);
			double cx = x + spine[0] * sway, cz = z + spine[1] * sway, cy = y + f * height - (wisps ? 0 : 1.5 * (1 - f));
			double grow = body(f, s.formed, s.swell, s.end, solid);
			double base = evalFunnelRadius(f, s.shownRadius) * grow * mult;
			double slope = -(evalFunnelRadius(Math.min(1, f + .02), s.shownRadius) - evalFunnelRadius(Math.max(0, f - .02), s.shownRadius)) * grow / (0.04 * height);
			boolean inside = cx * cx + cz * cz < base * base * 0.94;
			double low = Math.exp(-f * 5.5), dust = s.element == 0 || s.element == Tornado.ELEMENT_LIGHTNING ? Math.exp(-f * 3.2) * 0.92 * s.swell : 0;
			double r0 = look.high[0] + (look.low[0] - look.high[0]) * low, g0 = look.high[1] + (look.low[1] - look.high[1]) * low, b0 = look.high[2] + (look.low[2] - look.high[2]) * low;
			r0 += (s.dustR * 1.15 - r0) * dust;
			g0 += (s.dustG * 1.15 - g0) * dust;
			b0 += (s.dustB * 1.15 - b0) * dust;
			if (wisps) {
				r0 = look.wisp[0];
				g0 = look.wisp[1];
				b0 = look.wisp[2];
			}
			r0 += (PALETTE[3] - r0) * tint;
			g0 += (PALETTE[4] - g0) * tint;
			b0 += (PALETTE[5] - b0) * tint;
			double shadow = 1 - 0.42 * f * f, top = Math.min(1, (1 - f) / 0.10);
			double strong = solid[0] * (wisps ? 0.75 * Math.min(1, f * 6 + .3) * top : 0.35 + 0.65 * top) * (inside ? 0.62 : 1);
			double twist = f * height * (wisps ? 0.030 : 0.012);
			double inverse = 1 / Math.sqrt(1 + slope * slope);
			for (int i = 0; i <= slices; i++) {
				double a = i * TAU / slices, turned = a + spin;
				double lump = 1 + 0.075 * Math.sin(3 * turned + f * 11) + 0.050 * Math.sin(5 * turned - f * 23 + 1.7) + 0.035 * Math.sin(8 * turned + f * 37);
				double ca = Math.cos(a), sa = Math.sin(a), r = base * lump;
				double px = cx + ca * r, pz = cz + sa * r;
				double dist = Math.sqrt(px * px + cy * cy + pz * pz) + 1e-6;
				double facing = -(ca * px + slope * cy + sa * pz) * inverse / dist;
				if (inside) facing = -facing;
				double soft = TornadoShape.smooth(facing / (wisps ? 0.55 : 0.40));
				double sun = (ca * sunX + slope * sunY + sa * sunZ) * inverse * (inside ? -.4 : 1);
				double shade = light * shadow * (0.52 + 0.62 * TornadoShape.smooth(sun * 0.6 + 0.5) + (lump - 1) * 1.6);
				if (s.element == Tornado.ELEMENT_FIRE) shade *= 0.86 + 0.22 * Math.sin(5 * turned - f * 23 + time * 9);
				double lit = flash <= 0 ? 0 : flash * 0.50 * Math.exp(-(f - s.flashHeight) * (f - s.flashHeight) * 22 - (1 - Math.cos(a - s.flashAngle)) * 1.1);
				vertex(j * stride + i, px, cy, pz,
						around * (a + spin) / TAU + twist * around / TAU, -f * height / tall + (wisps ? time * 0.05 : 0),
						r0 * shade, g0 * shade, b0 * shade, strong * soft * (wisps ? 1 : 0.97), lit);
			}
		}
		sheet(t, rows, slices);
	}

	/** The smaller funnels of an F4 and an F5, which run around the great one and join it halfway up. */
	private static void satellites(Tessellator t, Storm s, Look look, double x, double y, double z, double height, double time, float flash, boolean front) {
		int count = s.tier >= 5 ? 4 : 2, slices = 12, rows = 14, stride = slices + 1;
		double alive = s.swell * (1 - TornadoShape.smooth(s.end * 2.5)), length = height * 0.52;
		if (alive <= 0.02) return;
		double[] spine = new double[2];
		double light = s.element == Tornado.ELEMENT_FIRE ? 1 : daylight, base = evalFunnelRadius(0, s.shownRadius);
		for (int n = 0; n < count; n++) {
			double around = n * TAU / count + time * 0.95 + 0.35 * Math.sin(time * 0.7 + n * 2.4);
			double out = base * (1.42 + 0.22 * Math.sin(time * 0.9 + n * 1.9));
			// each breathes on its own, so they are never all there at once
			double breath = alive * TornadoShape.smooth(0.75 + 0.75 * Math.sin(time * 0.8 + n * 2.7));
			boolean near = (Math.cos(around) * x + Math.sin(around) * z) < 0;
			if (near != front || breath < 0.03) continue;
			for (int j = 0; j <= rows; j++) {
				double f = j / (double) rows, g = f * length / height, lag = around - f * 0.9;
				evalSpineOffset(g, height, time, spine);
				double d = out + (evalFunnelRadius(g, s.shownRadius) * 0.8 - out) * f * f;
				double cx = x + spine[0] + Math.cos(lag) * d + Math.sin(f * 7 + time * 2.1 + n) * base * 0.07;
				double cz = z + spine[1] + Math.sin(lag) * d + Math.cos(f * 6 - time * 1.8 + n) * base * 0.07;
				double cy = y - 1 + f * length, rad = base * (0.10 + 0.17 * f) * (0.4 + 0.6 * breath);
				for (int i = 0; i <= slices; i++) {
					double a = i * TAU / slices, ca = Math.cos(a), sa = Math.sin(a);
					double r = rad * (1 + 0.12 * Math.sin(3 * (a + time * 7) + f * 14));
					double px = cx + ca * r, pz = cz + sa * r, dist = Math.sqrt(px * px + cy * cy + pz * pz) + 1e-6;
					double soft = TornadoShape.smooth(-(ca * px + sa * pz) / dist / 0.5);
					double shade = light * (0.62 + 0.45 * TornadoShape.smooth((ca * sunX + sa * sunZ) * 0.6 + 0.5)), k = Math.exp(-f * 2.5);
					double cr = look.high[0] + ((s.element == 0 ? s.dustR * 1.2 : look.low[0]) - look.high[0]) * k;
					double cg = look.high[1] + ((s.element == 0 ? s.dustG * 1.2 : look.low[1]) - look.high[1]) * k;
					double cb = look.high[2] + ((s.element == 0 ? s.dustB * 1.2 : look.low[2]) - look.high[2]) * k;
					vertex(j * stride + i, px, cy, pz, (a + time * 7) / TAU + f * 0.8, -f * 3, cr * shade, cg * shade, cb * shade,
							0.86 * breath * soft * TornadoShape.smooth((1 - f) * 1.9), flash * 0.2);
				}
			}
			sheet(t, rows, slices);
		}
	}

	/** The turning cloud: its floor seen from below, its top seen from above or from afar. */
	private static void cloud(Tessellator t, Storm s, Look look, double x, double y, double z, int slices, float flash, boolean above) {
		double here = TornadoShape.smooth(s.formed / 0.42) * (1 - TornadoShape.smooth((s.end - 0.5) * 2));
		if (here <= 0.01) return;
		double wide = TornadoShape.cloudRadius(s.shownRadius) * (0.45 + 0.55 * TornadoShape.smooth(s.formed * 1.2)), mouth = evalFunnelRadius(1, s.shownRadius);
		int rows = Math.max(8, slices / 3), stride = slices + 1;
		double drop = wide * 0.15 * (0.3 + 0.7 * s.formed), grain = wide * 0.62;
		double r0 = look.cloud[0], g0 = look.cloud[1], b0 = look.cloud[2];
		if (s.celestial == Tornado.CELESTIAL_LUNAR) { r0 = r0 * .75 + .05; g0 *= .72; b0 = b0 * .85 + .13; }
		for (int side = 0; side < 2; side++) {
			boolean dome = side == 0;
			if (!dome && above) continue;
			for (int j = 0; j <= rows; j++) {
				double q = j / (double) rows, r = wide * q;
				double bell = Math.exp(-(r / (mouth * 1.25)) * (r / (mouth * 1.25)));
				for (int i = 0; i <= slices; i++) {
					double a = i * TAU / slices, turned = a + s.cloudSpin, ca = Math.cos(a), sa = Math.sin(a);
					double lump = Math.sin(4 * turned + q * 5) * 0.5 + Math.sin(7 * turned - q * 9 + 2) * 0.3 + Math.sin(11 * turned + q * 14) * 0.2;
					double reach = r * (1 + 0.10 * lump * q), px = x + ca * reach, pz = z + sa * reach, py;
					double edge = 1 - TornadoShape.smooth((q - 0.50 + 0.10 * lump) / 0.48), shade, a1;
					if (dome) {
						py = y + wide * (0.22 + 0.035 * lump) * Math.sqrt(Math.max(0, 1 - q * q));
						double ny = Math.sqrt(Math.max(0.04, 1 - q * q)), dist = Math.sqrt(px * px + py * py + pz * pz) + 1e-6;
						double facing = -(ca * q * px + ny * py + sa * q * pz) / dist;
						shade = daylight * (1.15 + 0.9 * Math.max(0, ca * q * sunX + ny * sunY + sa * q * sunZ));
						a1 = here * TornadoShape.smooth(facing / 0.35) * Math.min(1, edge * 1.6);
					} else {
						py = y - drop * bell + wide * 0.030 * lump * (0.3 + q);
						// thinner towards the rim, so the day comes through
						shade = daylight * (0.62 + 0.75 * q * q + 0.10 * lump);
						a1 = here * 0.97 * edge;
					}
					double swirl = turned + (1 - q) * 2.4, lit = 0;
					if (flash > 0) lit = flash * 0.75 * Math.exp(-(1 - Math.cos(a - s.flashAngle)) * 1.5 - (q - .35) * (q - .35) * 9) * (s.flashHeight > .6 ? 1 : .25);
					double gold = !dome && s.celestial == Tornado.CELESTIAL_SOLAR ? 0.55 * Math.exp(-(q - .34) * (q - .34) * 34) * s.formed : 0;
					vertex(j * stride + i, px, py, pz, Math.cos(swirl) * r / grain, Math.sin(swirl) * r / grain,
							r0 * shade + gold, g0 * shade + gold * .74, b0 * shade + gold * .30, a1, lit);
				}
			}
			sheet(t, rows, slices);
		}
	}

	/** The dust that boils around the foot; while the rope comes down it climbs to meet it. */
	private static void skirt(Tessellator t, Storm s, Look look, double x, double y, double z, double height, int slices, int rows) {
		double rise = TornadoShape.smooth((s.formed - 0.2) / 0.8), here = rise * (1 - TornadoShape.smooth((s.end - 0.2) * 1.6));
		if (here <= 0.01) return;
		double foot = evalFunnelRadius(0, s.shownRadius), wide = foot * (0.75 + 1.25 * s.swell);
		double tall = height * (0.34 * rise * (1 - s.swell) + 0.25 * s.swell);
		double turned0 = s.spin * 0.55, light = s.element == Tornado.ELEMENT_FIRE ? 1.0 : daylight;
		float[] c = s.element == 0 || s.element == Tornado.ELEMENT_LIGHTNING ? new float[]{s.dustR * 1.12f, s.dustG * 1.12f, s.dustB * 1.12f} : look.low;
		int stride = slices + 1;
		for (int j = 0; j <= rows; j++) {
			double q = j / (double) rows, r = wide * (1.12 - 0.62 * Math.pow(q, 0.6)), py = y - 1.2 + tall * q * (0.7 + 0.3 * q);
			for (int i = 0; i <= slices; i++) {
				double a = i * TAU / slices, turned = a + turned0, ca = Math.cos(a), sa = Math.sin(a);
				double lump = Math.sin(4 * turned + q * 4) * 0.55 + Math.sin(7 * turned - q * 7 + 1) * 0.45, rr = r * (1 + 0.13 * lump);
				double yy = py + tall * 0.10 * lump * q, px = x + ca * rr, pz = z + sa * rr, dist = Math.sqrt(px * px + yy * yy + pz * pz) + 1e-6;
				double facing = Math.abs(ca * px + sa * pz) / dist * ((ca * px + sa * pz) < 0 ? 1 : 0);
				double shade = light * (0.62 + 0.40 * TornadoShape.smooth((ca * sunX + sa * sunZ) * 0.6 + 0.5) + 0.12 * lump);
				double a1 = here * 0.86 * TornadoShape.smooth(facing / 0.95) * (1 - TornadoShape.smooth((q - 0.45 + 0.20 * lump) / 0.55)) * (0.35 + 0.65 * Math.min(1, q * 5));
				vertex(j * stride + i, px, yy, pz, 3 * (a + turned0) / TAU, -q * tall / (foot * 1.4), c[0] * shade, c[1] * shade, c[2] * shade, a1, 0);
			}
		}
		sheet(t, rows, slices);
	}

	// ------------------------------------------------------------------ puffs, lights and debris

	/** Soft balls of dust: a few around the foot, and the ring that the touchdown throws outwards. */
	private static void puffs(Minecraft mc, Tessellator t, Storm s, Look look, double x, double y, double z, long now, int detail) {
		double yaw = Math.toRadians(RenderManager.instance.playerViewY), pitch = Math.toRadians(RenderManager.instance.playerViewX);
		double rx = Math.cos(yaw), rz = Math.sin(yaw), ux = -Math.sin(yaw) * Math.sin(pitch), uy = Math.cos(pitch), uz = Math.cos(yaw) * Math.sin(pitch);
		float light = s.element == Tornado.ELEMENT_FIRE ? 1f : daylight;
		boolean dusty = s.element == 0 || s.element == Tornado.ELEMENT_LIGHTNING;
		float r = (dusty ? s.dustR * 1.2f : look.low[0] * .8f) * light, g = (dusty ? s.dustG * 1.2f : look.low[1] * .8f) * light, b = (dusty ? s.dustB * 1.2f : look.low[2] * .8f) * light;
		r = Math.min(1, r);
		g = Math.min(1, g);
		b = Math.min(1, b);
		double foot = evalFunnelRadius(0, s.shownRadius), here = s.swell * (1 - s.end);
		mc.renderEngine.bindTexture(PUFF);
		t.startDrawingQuads();
		int around = detail == 0 ? 14 : detail == 1 ? 7 : 0;
		for (int p = 0; p < around && here > 0.02; p++) {
			double a = p * TAU / around + s.spin * (0.42 + (p % 3) * 0.06), d = foot * (1.15 + 0.30 * (p % 3)), size = foot * (0.62 - 0.12 * (p % 3)), roll = s.spin * (p % 2 == 0 ? .5 : -.5) + p;
			LightningVFXHelper.emitBillboardQuadUV(t, x + Math.cos(a) * d, y + size * 0.60, z + Math.sin(a) * d, size, rx, rz, ux, uy, uz, Math.cos(roll), Math.sin(roll), r, g, b, (float) here * 0.34f);
		}
		double k = s.touchMs == 0 ? 1 : (now - s.touchMs) / 1500.0;
		if (k < 1) {
			int n = detail == 0 ? 26 : detail == 1 ? 16 : 10;
			double out = foot * (0.6 + 3.4 * (1 - (1 - k) * (1 - k))), size = foot * (0.30 + 0.55 * k);
			for (int p = 0; p < n; p++) {
				double a = p * TAU / n + 0.4 * k, d = out * (0.92 + 0.16 * (p % 3) / 2.0), roll = p * 1.7 + k * 2;
				double wx = s.wx + Math.cos(a) * d, wz = s.wz + Math.sin(a) * d;
				LightningVFXHelper.emitBillboardQuadUV(t, wx - camX, ground(mc.theWorld, wx, wz, s.wy) - camY + size * 0.45, wz - camZ, size, rx, rz, ux, uy, uz, Math.cos(roll), Math.sin(roll), r, g, b, (float) ((1 - k) * 0.62));
			}
		}
		t.draw();
	}

	/** Everything that shines: bolts, the blow of the touchdown, and the sky of Solar and Lunar. */
	private static void lights(Tessellator t, Storm s, Look look, double x, double y, double z, double height, double time, long now, int detail) {
		boolean solar = s.celestial == Tornado.CELESTIAL_SOLAR, lunar = s.celestial == Tornado.CELESTIAL_LUNAR;
		double k = s.touchMs == 0 ? 1 : (now - s.touchMs) / 900.0;
		if (s.bolts.isEmpty() && k >= 1 && !solar && !lunar) return;
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		t.startDrawing(GL11.GL_TRIANGLES);
		if (!s.bolts.isEmpty()) {
			LightningVFXHelper.resolvePalette(s.customColor, PALETTE);
			for (Bolt b : s.bolts) {
				float p = (now - b.bornMs) / 420f;
				LightningVFXHelper.emitHeavyStormBolt(t, b.path, camX, camY, camZ, 0.20 + s.shownTier * 0.07, PALETTE, LightningVFXHelper.heavyStormFlashCurve(p), Math.min(1f, p * 7f + .15f), detail < 2, detail == 0);
			}
		}
		if (k < 1) {
			double out = s.shownRadius * (0.5 + 3.0 * (1 - (1 - k) * (1 - k)));
			LightningVFXHelper.emitHorizontalShockRing(t, x, y + 1.2, z, out, 1.0 + s.shownTier * 0.8, detail == 0, look.wisp[0], look.wisp[1], look.wisp[2], (float) ((1 - k) * (1 - k) * 0.7));
		}
		double sky = TornadoShape.smooth(s.formed * 1.3) * (1 - s.end), wide = TornadoShape.cloudRadius(s.shownRadius);
		if (solar) {
			// shafts of sun that open through the cloud and turn with it
			int n = detail == 0 ? 7 : 4;
			for (int i = 0; i < n; i++) {
				double a = i * TAU / n + s.cloudSpin * 0.5, shine = sky * (0.10 + 0.05 * Math.sin(time * 1.1 + i * 2.2));
				double tx = x + Math.cos(a) * wide * 0.36, tz = z + Math.sin(a) * wide * 0.36, bx = x + Math.cos(a) * wide * 0.60, bz = z + Math.sin(a) * wide * 0.60;
				double nx = tz, nz = -tx, len = Math.sqrt(nx * nx + nz * nz) + 1e-6, w0 = wide * 0.030, w1 = wide * 0.105;
				shaft(t, tx, y + height * 0.99, tz, bx, y, bz, nx / len, nz / len, w0, w1, 1f, .80f, .38f, (float) shine);
			}
		}
		if (lunar) {
			LightningVFXHelper.emitHorizontalShockRing(t, x, y + height * 0.90, z, evalFunnelRadius(1, s.shownRadius) * 1.12, wide * 0.045, detail == 0, .62f, .56f, 1f, (float) (sky * 0.75));
			int n = detail == 0 ? 70 : 28;
			for (int i = 0; i < n; i++) {
				// stars that the cloud drags round
				double a = i * 2.399963 + s.cloudSpin * 0.8, d = wide * (0.30 + 0.55 * Math.sqrt((i + .5) / n)), size = 0.35 + (i % 5) * 0.13;
				float shine = (float) (sky * (0.45 + 0.45 * Math.sin(time * (1.5 + i % 4) + i)));
				star(t, x + Math.cos(a) * d, y + height * 0.965, z + Math.sin(a) * d, size, shine);
			}
		}
		t.draw();
		GL11.glEnable(GL11.GL_TEXTURE_2D);
	}

	private static void shaft(Tessellator t, double tx, double ty, double tz, double bx, double by, double bz, double nx, double nz, double w0, double w1, float r, float g, float b, float a) {
		for (int side = -1; side <= 1; side += 2) {
			t.setColorRGBA_F(r, g, b, a);
			t.addVertex(tx, ty, tz);
			t.setColorRGBA_F(r, g, b, 0f);
			t.addVertex(tx + nx * w0 * side, ty, tz + nz * w0 * side);
			t.addVertex(bx + nx * w1 * side, by, bz + nz * w1 * side);
			t.setColorRGBA_F(r, g, b, a);
			t.addVertex(tx, ty, tz);
			t.setColorRGBA_F(r, g, b, 0f);
			t.addVertex(bx + nx * w1 * side, by, bz + nz * w1 * side);
			t.setColorRGBA_F(r, g, b, a * 0.35f);
			t.addVertex(bx, by, bz);
		}
	}

	private static void star(Tessellator t, double x, double y, double z, double h, float a) {
		if (a <= .02f) return;
		t.setColorRGBA_F(.86f, .88f, 1f, a);
		t.addVertex(x - h, y, z);
		t.addVertex(x, y, z - h);
		t.addVertex(x + h, y, z);
		t.addVertex(x - h, y, z);
		t.addVertex(x, y, z + h);
		t.addVertex(x + h, y, z);
	}

	/** Debris in two goes, behind the funnel and in front of it, so that the wall hides what it should. */
	private static void blocks(Minecraft mc, Tessellator t, Storm s, long now, boolean front) {
		mc.renderEngine.bindTexture(TextureMap.locationBlocksTexture);
		GL11.glDepthMask(true);
		GL11.glEnable(GL11.GL_CULL_FACE);
		t.startDrawingQuads();
		for (OrbitingBlock ob : s.blocks) {
			if (ob.front != front || ob.half <= 0.03) continue;
			float age = (now - ob.spawnTimeMs) * 0.001f;
			emitRotatedBlockCube(t, ob.block, ob.meta, ob.drawX, ob.drawY, ob.drawZ, ob.half, ob.rotX + age * ob.spinX, ob.rotY + age * ob.spinY, ob.rotZ + age * ob.spinZ, daylight, ob.tintR, ob.tintG, ob.tintB);
		}
		specks(mc.theWorld, t, s, now, front);
		t.draw();
		GL11.glDepthMask(false);
		GL11.glDisable(GL11.GL_CULL_FACE);
	}

	/** Leaves, earth, embers or ice drawn in along the ground and up the wall. They exist only here. */
	private static void specks(World w, Tessellator t, Storm s, long now, boolean front) {
		double wind = TornadoShape.smooth(s.formed / 0.3) * (1 - s.end), time = s.seconds(now), height = s.height();
		if (wind <= 0.05) return;
		int n = (int) ((quality == 0 ? 36 + s.tier * 18 : quality == 1 ? 40 : 12) * wind);
		double foot = evalFunnelRadius(0, s.shownRadius), toX = camX - s.wx, toZ = camZ - s.wz;
		double[] spine = new double[2];
		for (int i = 0; i < n; i++) {
			double h1 = hash(i * 3 + 1), h2 = hash(i * 3 + 2), h3 = hash(i * 3 + 3);
			double life = 3.2 + 2.4 * h1, p = (time / life + h2) % 1.0;
			boolean climbs = s.formed >= 1 && i % 2 == 0;
			double x, y, z;
			if (climbs) {
				double f = p * 0.75, a = h3 * TAU + time * turn(s.shownTier) * (0.8 + 0.5 * h1);
				evalSpineOffset(f, height, time, spine);
				double r = evalFunnelRadius(f, s.shownRadius) * (0.4 + 0.6 * s.swell) * (1.04 + 0.35 * h2);
				x = s.wx + spine[0] + Math.cos(a) * r;
				z = s.wz + spine[1] + Math.sin(a) * r;
				y = s.wy + 1 + f * height;
			} else {
				double r = foot * (3.6 - 2.7 * p * p), a = h3 * TAU + p * p * 5.5 + time * 0.3;
				x = s.wx + Math.cos(a) * r;
				z = s.wz + Math.sin(a) * r;
				y = ground(w, x, z, s.wy) + 0.4 + h1 * 1.8 + p * p * p * 9;
			}
			if ((x - s.wx) * toX + (z - s.wz) * toZ > 0 != front) continue;
			double size = (0.10 + 0.05 * s.shownTier * h1) * Math.min(1, Math.min(p, 1 - p) * 8) * wind;
			Block b;
			float light = daylight;
			switch (s.element) {
				case Tornado.ELEMENT_FIRE: b = Blocks.lava; light = 1f; break;
				case Tornado.ELEMENT_ICE: b = i % 3 == 0 ? Blocks.snow : Blocks.packed_ice; size *= 1.35; break;
				case Tornado.ELEMENT_WATER: b = i % 2 == 0 ? Blocks.water : Blocks.snow; break;
				default: b = i % 3 == 0 ? Blocks.dirt : Blocks.leaves;
			}
			boolean leaf = b == Blocks.leaves;
			double q = time * (3 + 4 * h1) + i;
			emitRotatedBlockCube(t, b, 0, x - camX, y - camY, z - camZ, size, q, q * .7, q * .4, light, leaf ? .42f : 1f, leaf ? .62f : 1f, leaf ? .26f : 1f);
		}
	}

	private static double hash(int i) {
		double v = Math.sin(i * 127.1) * 43758.5453;
		return v - Math.floor(v);
	}

	/** Moves the torn blocks: up from where they were, around the funnel, thrown out, and one bounce. */
	private static void moveBlocks(World w, Storm s, long now) {
		if (s.blocks.isEmpty()) return;
		double[] spine = new double[2], pos = new double[3];
		double height = s.height(), time = s.seconds(now), toX = camX - s.wx, toZ = camZ - s.wz, grow = 0.35 + 0.65 * s.swell;
		for (Iterator<OrbitingBlock> it = s.blocks.iterator(); it.hasNext(); ) {
			OrbitingBlock ob = it.next();
			long ageMs = now - ob.spawnTimeMs;
			if (ageMs < 0L) {
				it.remove();
				continue;
			}
			double age = ageMs * 0.001, x, y, z;
			ob.half = 0.5 * ob.scale;
			if (!ob.ejected) {
				double lift = TornadoShape.smooth(age / 0.8), f = Math.min(1.0, ob.startHeightFrac + age * ob.riseSpeed);
				evalSpineOffset(f, height, time, spine);
				double angle = ob.orbitAngle + age * ob.angularVel, r = evalFunnelRadius(f, s.shownRadius) * grow + ob.radialOffset;
				x = ob.origX + (s.wx + spine[0] + Math.cos(angle) * r - ob.origX) * lift;
				y = ob.origY + (s.wy + f * height - ob.origY) * lift + Math.sin(Math.min(1, age / 0.8) * Math.PI) * 1.5;
				z = ob.origZ + (s.wz + spine[1] + Math.sin(angle) * r - ob.origZ) * lift;
				if (s.end > 0.12 + 0.4 * (ob.rotX / TAU) || f >= 0.80 || ageMs >= ob.lifeMs) {
					ob.ejected = true;
					ob.ejectTimeMs = now;
					ob.ejectX = x;
					ob.ejectY = y;
					ob.ejectZ = z;
					double along = Math.min(22.0, r * ob.angularVel * 0.40), out = s.end > 0 ? 3.0 : 6.0 + s.shownRadius * 0.30;
					ob.ejectVx = -Math.sin(angle) * along + Math.cos(angle) * out;
					ob.ejectVz = Math.cos(angle) * along + Math.sin(angle) * out;
					ob.ejectVy = s.end > 0 ? 1.0 : 6.0;
				}
			} else if (!ob.bounced) {
				double dt = (now - ob.ejectTimeMs) * 0.001;
				evalBallisticPos(ob.ejectX, ob.ejectY, ob.ejectZ, ob.ejectVx, ob.ejectVy, ob.ejectVz, dt, pos);
				double floor = ground(w, pos[0], pos[2], s.wy) + ob.half;
				if (pos[1] <= floor || dt > 5.0) {
					ob.bounced = true;
					ob.bounceTimeMs = now;
					ob.bounceX = pos[0];
					ob.bounceY = pos[1] = Math.max(floor, pos[1]);
					ob.bounceZ = pos[2];
					ob.bounceVx = ob.ejectVx * 0.36;
					ob.bounceVz = ob.ejectVz * 0.36;
					ob.bounceVy = 5.0;
				}
				x = pos[0];
				y = pos[1];
				z = pos[2];
			} else {
				double dt = (now - ob.bounceTimeMs) * 0.001;
				if (dt >= 0.6) {
					it.remove();
					continue;
				}
				evalBallisticPos(ob.bounceX, ob.bounceY, ob.bounceZ, ob.bounceVx, ob.bounceVy, ob.bounceVz, dt, pos);
				x = pos[0];
				y = Math.max(pos[1], ob.bounceY - 0.2);
				z = pos[2];
				ob.half *= 1 - dt / 0.6;
			}
			ob.drawX = x - camX;
			ob.drawY = y - camY;
			ob.drawZ = z - camZ;
			ob.front = (x - s.wx) * toX + (z - s.wz) * toZ > 0;
		}
	}

	private static void emitRotatedBlockCube(
			Tessellator t, Block block, int meta,
			double cx, double cy, double cz, double h,
			double rx, double ry, double rz, float light,
			float tintR, float tintG, float tintB
	) {
		double cxr = Math.cos(rx), sxr = Math.sin(rx);
		double cyr = Math.cos(ry), syr = Math.sin(ry);
		double czr = Math.cos(rz), szr = Math.sin(rz);

		double ux = (cyr * czr) * h;
		double uy = (cxr * szr + sxr * syr * czr) * h;
		double uz = (sxr * szr - cxr * syr * czr) * h;

		double vx = (-cyr * szr) * h;
		double vy = (cxr * czr - sxr * syr * szr) * h;
		double vz = (sxr * czr + cxr * syr * szr) * h;

		double wx = (syr) * h;
		double wy = (-sxr * cyr) * h;
		double wz = (cxr * cyr) * h;

		emitBlockFace(t, safeIcon(block, 1, meta), cx, cy, cz,  vx, vy, vz,  ux, uy, uz, -wx, -wy, -wz, tintR, tintG, tintB, 1.00f * light);
		emitBlockFace(t, safeIcon(block, 0, meta), cx, cy, cz, -vx,-vy,-vz,  ux, uy, uz,  wx,  wy,  wz, 1.0f, 1.0f, 1.0f, 0.55f * light);
		emitBlockFace(t, safeIcon(block, 2, meta), cx, cy, cz, -wx,-wy,-wz, -ux,-uy,-uz,  vx,  vy,  vz, 1.0f, 1.0f, 1.0f, 0.80f * light);
		emitBlockFace(t, safeIcon(block, 3, meta), cx, cy, cz,  wx, wy, wz,  ux, uy, uz,  vx,  vy,  vz, 1.0f, 1.0f, 1.0f, 0.80f * light);
		emitBlockFace(t, safeIcon(block, 4, meta), cx, cy, cz, -ux,-uy,-uz,  wx, wy, wz,  vx,  vy,  vz, 1.0f, 1.0f, 1.0f, 0.70f * light);
		emitBlockFace(t, safeIcon(block, 5, meta), cx, cy, cz,  ux, uy, uz, -wx,-wy,-wz,  vx,  vy,  vz, 1.0f, 1.0f, 1.0f, 0.70f * light);
	}

	private static IIcon safeIcon(Block block, int side, int meta) {
		try {
			IIcon icon = block.getIcon(side, meta);
			return icon != null ? icon : Blocks.stone.getIcon(side, 0);
		} catch (Throwable ignored) {
			return Blocks.stone.getIcon(side, 0);
		}
	}

	private static void emitBlockFace(
			Tessellator t, IIcon icon,
			double cx, double cy, double cz,
			double nx, double ny, double nz,
			double tx, double ty, double tz,
			double bx, double by, double bz,
			float r, float g, float b, float shade
	) {
		if (icon == null) return;
		double u0 = icon.getMinU(), u1 = icon.getMaxU();
		double v0 = icon.getMinV(), v1 = icon.getMaxV();
		double fx = cx + nx, fy = cy + ny, fz = cz + nz;

		t.setColorRGBA_F(r * shade, g * shade, b * shade, 1.0f);
		t.addVertexWithUV(fx - tx - bx, fy - ty - by, fz - tz - bz, u0, v1);
		t.addVertexWithUV(fx + tx - bx, fy + ty - by, fz + tz - bz, u1, v1);
		t.addVertexWithUV(fx + tx + bx, fy + ty + by, fz + tz + bz, u1, v0);
		t.addVertexWithUV(fx - tx + bx, fy - ty + by, fz - tz + bz, u0, v0);
	}
}

package am2.client.slash;

import am2.cinematics.client.GoldenPose;
import am2.cinematics.scene.Pose;

import am2.AMCore;
import am2.network.AMDataReader;
import am2.spell.flight.FlightClient;
import am2.spell.slash.SlashRules;
import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.FOVUpdateEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraft.util.MathHelper;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Dismantle and World Slash on the client: the screen to draw on (opened when the server asks), and the cut itself,
 * in two beats like the real thing. First a thin line of light runs along what was drawn, and what it crosses is marked
 * with a line of its own while it holds still. A moment later it lands: a blade of light races away from the caster, the
 * line splits open into a dark fissure with a white-hot edge, black lightning crawls over it, sparks fly, and (World
 * Slash) the sky is cut along the same line. The fissure draws light in while it stays and closes from its ends.
 * What the cut did to creatures and blocks comes in the second packet and is shown by {@link SlashEffects}; what it
 * does to the whole screen is in {@link SlashScreen}. Every colour comes from one tint, chosen by the spell: red by
 * default, or its element, Solar, Lunar or its colour.
 */
public final class SlashClient {
	static final ResourceLocation RIFT = new ResourceLocation("arsmagica2", "textures/slash/rift.png");
	static final ResourceLocation FLASH = new ResourceLocation("arsmagica2", "textures/slash/flash.png");
	/** A soft line of light: bright in the middle, nothing at both edges. */
	static final ResourceLocation FLARE = new ResourceLocation("arsmagica2", "textures/slash/flare.png");
	static final ResourceLocation VIGNETTE = new ResourceLocation("arsmagica2", "textures/slash/gui_vignette.png");
	static final ResourceLocation BODYLINE = new ResourceLocation("arsmagica2", "textures/slash/bodyline.png");
	static final ResourceLocation IMPACT = new ResourceLocation("arsmagica2", "textures/slash/impact.png");
	static final ResourceLocation SKY = new ResourceLocation("arsmagica2", "textures/slash/sky_crack.png");

	/** The tint of each style: plain, fire, ice, lightning, solar, lunar, ender, nature, arcane, water, earth, air. */
	private static final float[][] TINTS = {
			{1.00F, 0.16F, 0.22F}, {1.00F, 0.45F, 0.08F}, {0.45F, 0.85F, 1.00F}, {0.75F, 0.65F, 1.00F},
			{1.00F, 0.82F, 0.30F}, {0.50F, 0.60F, 1.00F}, {0.72F, 0.28F, 1.00F}, {0.40F, 0.95F, 0.40F},
			{0.85F, 0.40F, 1.00F}, {0.20F, 0.55F, 1.00F}, {0.75F, 0.55F, 0.30F}, {0.85F, 0.95F, 1.00F}};
	private static final String[] SPARKS = {"crit", "flame", "snowshovel", "magicCrit", "flame", "witchMagic", "portal", "happyVillager", "magicCrit", "splash", "smoke", "cloud"};

	static float[] tint(int style, int colour){
		if (colour != -1) return new float[]{(colour >> 16 & 255) / 255.0F, (colour >> 8 & 255) / 255.0F, (colour & 255) / 255.0F};
		return TINTS[Math.max(0, Math.min(TINTS.length - 1, style))];
	}

	private static final class Cut {
		double ex, ey, ez, near, far, born, delay;
		boolean golden, spawned;
		int style;
		float[] tint;
		double[][][] dirs;
		/** How far along each direction the line is drawn: up to the first thing in its way. Null until it is worked out. */
		double[][] depths;
		int caster;
		long seed;
		int[] victims;
		double[][] victimDirs;
		/** How far behind the caster it was drawn from, and where they faced (null when an older server did not say). */
		double back;
		double[] forward;
		/** The World Slash's own fissure, made once it is known where the line lies. */
		WorldRift rift;
	}

	private static final class Open {
		boolean golden;
		float seconds, near, far;
		int strokes, points, style, colour;
		float[] eye = new float[3];
	}

	private static final class Hit {
		boolean golden;
		int style, colour;
		int[] ids, bleed;
		boolean[] killed;
		double[][] normals, directions;
		int[][] blocks;
		double[][] blockNormals, blockDirections;
	}

	private static final List<Cut> CUTS = new ArrayList<Cut>();
	private static final List<Hit> HITS = new ArrayList<Hit>();
	private static volatile Open pendingOpen;
	private static final Random RANDOM = new Random();

	/** How the caster held the arm while drawing, so that the stroke goes on from there. */
	private static final Pose.Key DRAWING = new Pose.Key();
	private static double drawingUntil = -1.0D;

	public static boolean castingPose(int caster, Pose.Key pose){
		Minecraft mc = Minecraft.getMinecraft();
		boolean own = mc.thePlayer != null && mc.thePlayer.getEntityId() == caster;
		if (own && mc.currentScreen instanceof GuiSlash && ((GuiSlash)mc.currentScreen).pose(DRAWING)){
			drawingUntil = now() + 0.6D;
			pose.copy(DRAWING);
			return pose.weight > .001;
		}
		synchronized (CUTS){
			for (int i = CUTS.size() - 1; i >= 0; i--){
				Cut cut = CUTS.get(i);
				if (!cut.golden || cut.caster != caster) continue;
				double contact = (now() - cut.born - cut.delay) * 20;
				if (contact >= 14 || contact < -16) continue;
				double slope = 0, across = 1;
				if (cut.dirs.length > 0 && cut.dirs[0].length > 1){
					double[][] line = cut.dirs[0];
					double[] a = line[0], b = line[line.length - 1];
					double x = a[0]-b[0], y = a[1]-b[1], z = a[2]-b[2];
					double length = Math.max(.0001, Math.sqrt(x*x + y*y + z*z));
					slope = y / length;
					// toward the left of the caster it is a forehand, toward the right a backhand
					if (cut.forward != null) across = (cut.forward[2] * x - cut.forward[0] * z) * -1 / length;
				}
				GoldenPose.slash(pose, contact, slope, across);
				if (own && contact < -8 && now() < drawingUntil) GoldenPose.from(DRAWING, pose, (contact + 16) / 8);
				return pose.weight > .001;
			}
		}
		return false;
	}

	private static double now(){
		return SlashEffects.now();
	}

	/** SLASH_OPEN packet. May come from the network thread: the screen is opened on the next tick. */
	public static void onOpen(AMDataReader data){
		Open open = new Open();
		open.golden = data.getInt() != 0;
		open.seconds = data.getFloat();
		open.strokes = data.getInt();
		open.points = data.getInt();
		open.near = data.getFloat();
		open.far = data.getFloat();
		for (int i = 0; i < 3; i++) open.eye[i] = data.getFloat();
		open.style = data.getInt();
		open.colour = data.getInt();
		pendingOpen = open;
	}

	/** SLASH_FX packet: someone's cut has been drawn. */
	public static void onCut(AMDataReader data){
		FMLLog.info("[slash] the line of a cut arrived");
		if (AMCore.config.NoGFX()) return;
		Cut cut = new Cut();
		cut.caster = data.getInt();
		cut.seed = System.nanoTime();
		cut.golden = data.getInt() != 0;
		cut.ex = data.getFloat();
		cut.ey = data.getFloat();
		cut.ez = data.getFloat();
		cut.near = data.getFloat();
		cut.far = data.getFloat();
		int strokes = Math.max(0, Math.min(8, data.getInt()));
		cut.dirs = new double[strokes][][];
		for (int s = 0; s < strokes; s++){
			int points = Math.max(0, Math.min(48, data.getInt()));
			cut.dirs[s] = new double[points][3];
			for (int i = 0; i < points; i++){
				cut.dirs[s][i][0] = data.getFloat();
				cut.dirs[s][i][1] = data.getFloat();
				cut.dirs[s][i][2] = data.getFloat();
			}
		}
		cut.style = data.getInt();
		int colour = data.getInt();
		cut.tint = tint(cut.style, colour);
		cut.delay = data.getInt() / 20.0D;
		int victims = Math.max(0, Math.min(64, data.getInt()));
		cut.victims = new int[victims];
		cut.victimDirs = new double[victims][3];
		for (int i = 0; i < victims; i++){
			cut.victims[i] = data.getInt();
			for (int k = 0; k < 3; k++) cut.victimDirs[i][k] = data.getFloat();
		}
		if (data.remaining() >= 16){
			cut.back = data.getFloat();
			cut.forward = new double[]{data.getFloat(), data.getFloat(), data.getFloat()};
		}
		cut.born = now();
		synchronized (CUTS){
			if (CUTS.size() < 12) CUTS.add(cut);
		}
	}

	/** SLASH_HIT packet: the cut has landed. May come from the network thread: it is shown on the next tick. */
	public static void onHit(AMDataReader data){
		if (AMCore.config.NoGFX()) return;
		data.getInt();
		Hit hit = new Hit();
		hit.golden = data.getInt() != 0;
		hit.style = data.getInt();
		hit.colour = data.getInt();
		data.getInt();
		int n = Math.max(0, Math.min(64, data.getInt()));
		hit.ids = new int[n];
		hit.bleed = new int[n];
		hit.killed = new boolean[n];
		hit.normals = new double[n][3];
		hit.directions = new double[n][3];
		for (int i = 0; i < n; i++){
			hit.ids[i] = data.getInt();
			hit.killed[i] = data.getByte() != 0;
			for (int k = 0; k < 3; k++) hit.normals[i][k] = data.getFloat();
			for (int k = 0; k < 3; k++) hit.directions[i][k] = data.getFloat();
			hit.bleed[i] = data.getInt();
		}
		int blocks = Math.max(0, Math.min(SlashRules.GOLDEN_PIECES, data.getInt()));
		hit.blocks = new int[blocks][5];
		hit.blockNormals = new double[blocks][3];
		hit.blockDirections = new double[blocks][3];
		for (int i = 0; i < blocks; i++){
			for (int k = 0; k < 5; k++) hit.blocks[i][k] = data.getInt();
			for (int k = 0; k < 3; k++) hit.blockNormals[i][k] = data.getFloat();
			for (int k = 0; k < 3; k++) hit.blockDirections[i][k] = data.getFloat();
		}
		synchronized (HITS){
			if (HITS.size() < 8) HITS.add(hit);
		}
	}

	private static double life(Cut cut){
		return cut.delay + (cut.golden ? 3.5D : 1.6D);
	}

	/** How open the cut is at an age after the line appeared and held: opens at once, stays, then closes. 0..1. */
	private static double openness(Cut cut, double age){
		double open = cut.golden ? 0.25D : 0.10D, stay = cut.golden ? 2.0D : 0.9D, end = life(cut) - cut.delay;
		if (age < open) return Math.sin(Math.PI / 2 * age / open);
		if (age < stay) return 1.0D;
		return Math.max(0.0D, 1.0D - (age - stay) / (end - stay));
	}

	@SubscribeEvent
	public void tick(TickEvent.ClientTickEvent event){
		if (event.phase != TickEvent.Phase.END) return;
		Minecraft mc = Minecraft.getMinecraft();
		SlashCamera.tick(mc);
		Open open = pendingOpen;
		if (open != null && mc.theWorld != null && mc.currentScreen == null){
			pendingOpen = null;
			if (open.golden) SlashCamera.begin(mc);
			mc.displayGuiScreen(new GuiSlash(open.golden, open.seconds, open.strokes, open.points, open.near, open.far,
					new double[]{open.eye[0], open.eye[1], open.eye[2]}, tint(open.style, open.colour)));
		}
		if (mc.theWorld == null){
			synchronized (CUTS){
				CUTS.clear();
			}
			synchronized (HITS){
				HITS.clear();
			}
			SlashEffects.clear();
			SlashScreen.clear();
			SlashAir.clear();
			return;
		}
		List<Hit> hits = null;
		synchronized (HITS){
			if (!HITS.isEmpty()){
				hits = new ArrayList<Hit>(HITS);
				HITS.clear();
			}
		}
		if (hits != null) for (Hit hit : hits) show(mc, hit);
		SlashEffects.tick(mc);
		synchronized (CUTS){
			for (Iterator<Cut> it = CUTS.iterator(); it.hasNext(); ){
				Cut cut = it.next();
				double age = now() - cut.born;
				if (age > life(cut)){
					it.remove();
					continue;
				}
				if (cut.depths == null) measure(mc, cut);
				if (age < cut.delay) continue;
				if (!cut.spawned){
					cut.spawned = true;
					land(mc, cut);
				}
				double local = age - cut.delay;
				if (cut.golden ? local > 0.75D && local < WorldRift.CLOSING : local > 0.35D && openness(cut, local) > 0.3D) suction(mc, cut);
			}
		}
	}

	private static void show(Minecraft mc, Hit hit){
		float[] tint = tint(hit.style, hit.colour);
		try {
			for (int i = 0; i < hit.ids.length; i++){
				SlashEffects.hit(mc, hit.ids[i], hit.killed[i], hit.normals[i], hit.directions[i], hit.bleed[i], hit.golden, tint);
			}
			for (int i = 0; i < hit.blocks.length; i++){
				int[] b = hit.blocks[i];
				SlashEffects.block(mc, b[0], b[1], b[2], b[3], b[4], hit.blockNormals[i], hit.blockDirections[i], hit.golden, tint);
			}
		} catch (RuntimeException e){
			// a picture only: never let it break the game
			FMLLog.warning("[slash] the result of a cut could not be shown: %s", e);
		}
	}

	private static double[] point(Cut cut, double[] dir, double depth){
		return new double[]{cut.ex + dir[0] * depth, cut.ey + dir[1] * depth, cut.ez + dir[2] * depth};
	}

	private static double mid(Cut cut){
		return Math.min(cut.far, cut.near + (cut.golden ? 14.0D : 6.0D));
	}

	/** The line lies on the first thing in its way, so that a wall nearer than usual does not hide it. */
	private static void measure(Minecraft mc, Cut cut){
		if (cut.golden){
			measureGolden(mc, cut);
			return;
		}
		double[][] depths = new double[cut.dirs.length][];
		double far = mid(cut);
		for (int s = 0; s < depths.length; s++){
			double[][] stroke = cut.dirs[s];
			double[] at = new double[stroke.length];
			for (int i = 0; i < at.length; i++){
				double[] end = point(cut, stroke[i], far);
				Vec3 eye = Vec3.createVectorHelper(cut.ex, cut.ey, cut.ez);
				MovingObjectPosition hit = mc.theWorld.rayTraceBlocks(eye, Vec3.createVectorHelper(end[0], end[1], end[2]));
				at[i] = hit == null || hit.hitVec == null ? far : Math.max(cut.near, hit.hitVec.distanceTo(Vec3.createVectorHelper(cut.ex, cut.ey, cut.ez)) - 0.3D);
			}
			depths[s] = SlashShapes.envelope(at, far * 0.06D);
		}
		cut.depths = depths;
	}

	/**
	 * The World Slash lies on what it cuts, however far that is: a wall, the ground before it. Where there is only sky
	 * it goes on as far out as the rest of it.
	 */
	private static void measureGolden(Minecraft mc, Cut cut){
		cut.depths = new double[cut.dirs.length][];
		for (int s = 0; s < cut.dirs.length; s++){
			double[][] stroke = cut.dirs[s];
			double[] at = new double[stroke.length];
			double farthest = 0;
			for (int i = 0; i < at.length; i++){
				double[] a = point(cut, stroke[i], ahead(cut, stroke[i], cut.near)), b = point(cut, stroke[i], ahead(cut, stroke[i], cut.far));
				MovingObjectPosition hit = mc.theWorld.func_147447_a(Vec3.createVectorHelper(a[0], a[1], a[2]), Vec3.createVectorHelper(b[0], b[1], b[2]), false, true, false);
				at[i] = hit == null || hit.hitVec == null ? -1 : hit.hitVec.distanceTo(Vec3.createVectorHelper(cut.ex, cut.ey, cut.ez)) - 0.8D;
				farthest = Math.max(farthest, at[i]);
			}
			for (int i = 0; i < at.length; i++) if (at[i] < 0) at[i] = farthest > 0 ? farthest : ahead(cut, stroke[i], Math.min(cut.far, cut.near + 24.0D));
			cut.depths[s] = SlashShapes.envelope(at, Math.max(2.0D, farthest * 0.10D));
			if (stroke.length >= 2 && cut.rift == null) cut.rift = new WorldRift(new double[]{cut.ex, cut.ey, cut.ez}, stroke, cut.depths[s], cut.seed);
		}
	}

	private static double ahead(Cut cut, double[] dir, double distance){
		return cut.forward == null ? distance : SlashRules.along(distance, cut.back, dir, cut.forward);
	}

	/** Where the line of a stroke is, relative to the camera. */
	private static double[][] points(Cut cut, int stroke, double camX, double camY, double camZ){
		double[][] dirs = cut.dirs[stroke], out = new double[dirs.length][];
		for (int i = 0; i < out.length; i++){
			double[] p = point(cut, dirs[i], cut.depths == null ? mid(cut) : cut.depths[stroke][i]);
			out[i] = new double[]{p[0] - camX, p[1] - camY, p[2] - camZ};
		}
		return out;
	}

	/** The first part of a line, up to a share of its length. */
	private static double[][] part(double[][] points, double share){
		double at = SlashShapes.clamp(share) * (points.length - 1);
		int whole = (int)Math.floor(at);
		if (whole >= points.length - 1) return points;
		double[][] out = new double[whole + 2][];
		System.arraycopy(points, 0, out, 0, whole + 1);
		double f = at - whole;
		double[] a = points[whole], b = points[whole + 1];
		out[whole + 1] = new double[]{a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f};
		return out;
	}

	/** The cut lands: sparks, shards of the broken air, a shake, and the screen of whoever sees it. */
	private static void land(Minecraft mc, Cut cut){
		if (cut.golden){
			landGolden(mc, cut);
			return;
		}
		String spark = SPARKS[Math.max(0, Math.min(SPARKS.length - 1, cut.style))];
		for (int s = 0; s < cut.dirs.length; s++){
			double[][] line = points(cut, s, 0, 0, 0);
			int n = line.length;
			if (n < 2) continue;
			int light = SlashSparks.many(cut.golden ? 150 : 55 / cut.dirs.length + 15);
			for (int k = 0; k < light; k++){
				int i = RANDOM.nextInt(n - 1);
				double f = RANDOM.nextDouble(), sign = RANDOM.nextBoolean() ? 1 : -1, speed = (cut.golden ? 9.0D : 5.0D) * (0.3D + RANDOM.nextDouble());
				double[] a = line[i], b = line[i + 1], along = SlashShapes.unit(new double[]{b[0] - a[0], b[1] - a[1], b[2] - a[2]});
				double[] off = SlashShapes.unit(SlashShapes.cross(along, cut.dirs[s][i]));
				SlashSparks.add(SlashSparks.LIGHT, a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f,
						(along[0] * 0.8D + off[0] * sign * 0.9D) * speed + jitter(1.5D), (along[1] * 0.8D + off[1] * sign * 0.9D) * speed + jitter(1.5D) + 1.0D, (along[2] * 0.8D + off[2] * sign * 0.9D) * speed + jitter(1.5D),
						cut.golden ? 0.7D : 0.45D, cut.golden ? 0.06D : 0.035D, cut.tint);
			}
			int shards = SlashSparks.many(cut.golden ? 46 : 8);
			for (int k = 0; k < shards; k++){
				double[] p = line[RANDOM.nextInt(n)];
				double speed = cut.golden ? 3.2D : 1.6D;
				SlashSparks.add(SlashSparks.SHARD, p[0], p[1], p[2], jitter(speed), jitter(speed) + 0.6D, jitter(speed), cut.golden ? 1.2D : 0.7D, cut.golden ? 0.2D : 0.1D, cut.tint);
			}
			for (int i = 0; i < n; i += AMCore.config.LowGFX() ? 6 : 2) mc.theWorld.spawnParticle(spark, line[i][0], line[i][1], line[i][2], jitter(0.2D), RANDOM.nextDouble() * 0.2D, jitter(0.2D));
		}
		if (mc.thePlayer == null) return;
		double distance = mc.thePlayer.getDistance(cut.ex, cut.ey, cut.ez), reach = cut.golden ? 60.0D : 14.0D;
		if (distance < reach) FlightClient.shake(Math.min(cut.golden ? 0.8D : 0.3D, (cut.golden ? 0.6D : 0.25D) * (1.0D - distance / reach) + 0.12D));
		int longest = 0;
		for (int s = 1; s < cut.dirs.length; s++) if (cut.dirs[s].length > cut.dirs[longest].length) longest = s;
		double[][] line = cut.dirs.length == 0 ? new double[0][] : points(cut, longest, 0, 0, 0);
		if (line.length >= 2) SlashScreen.land(line[0], line[line.length - 1], cut.golden, mc.thePlayer.getEntityId() == cut.caster ? 1.0D : 0.7D * (1.0D - distance / reach), cut.tint);
	}

	/** A World Slash lands: few sparks, all of them off its two lips, one short jolt, and the air round it. */
	private static void landGolden(Minecraft mc, Cut cut){
		WorldRift rift = cut.rift;
		if (rift == null) return;
		double[][] line = rift.line();
		for (int k = SlashSparks.many(70); k > 0; k--){
			int i = 1 + RANDOM.nextInt(line.length - 2);
			double[] n = rift.across(i), d = rift.deep(i);
			double sign = RANDOM.nextBoolean() ? 1 : -1, speed = 3.0D + 9.0D * RANDOM.nextDouble() * RANDOM.nextDouble(), out = 0.2D + 0.6D * RANDOM.nextDouble();
			SlashSparks.add(k % 4 == 0 ? SlashSparks.SHARD : SlashSparks.LIGHT, line[i][0], line[i][1], line[i][2],
					(n[0] * sign - d[0] * out) * speed + jitter(1.0D), (n[1] * sign - d[1] * out) * speed + jitter(1.0D) + 0.8D, (n[2] * sign - d[2] * out) * speed + jitter(1.0D),
					0.7D, k % 4 == 0 ? 0.13D : 0.055D, cut.tint);
		}
		if (mc.thePlayer == null) return;
		double[] middle = line[line.length / 2];
		double distance = Math.min(mc.thePlayer.getDistance(cut.ex, cut.ey, cut.ez), mc.thePlayer.getDistance(middle[0], middle[1], middle[2])), near = 1.0D - distance / 110.0D;
		if (near <= 0) return;
		FlightClient.shake(0.10D + 0.22D * near);
		// Orathion cuts three to six times in a row: the players must see the next line
		boolean chain = mc.theWorld.getEntityByID(cut.caster) instanceof am2.bosses.orathion.EntityOrathion;
		SlashAir.land(line, mc.thePlayer.getEntityId() == cut.caster ? 1.0D : (0.35D + 0.65D * near) * (chain ? 0.30D : 1.0D));
	}

	private static double jitter(double most){
		return (RANDOM.nextDouble() - 0.5D) * 2.0D * most;
	}

	/** While the fissure is open, light is drawn into it. */
	private static void suction(Minecraft mc, Cut cut){
		int count = AMCore.config.LowGFX() ? 1 : 2;
		if (cut.golden){
			if (cut.rift == null) return;
			double[][] line = cut.rift.line();
			for (int k = 0; k < count; k++){
				double[] p = line[line.length / 10 + RANDOM.nextInt(line.length * 8 / 10)];
				SlashSparks.inward(p[0], p[1], p[2], 3.0D, 0.6D, 0.05D, cut.tint);
			}
			return;
		}
		for (int s = 0; s < cut.dirs.length; s++){
			if (cut.dirs[s].length < 2) continue;
			double[][] line = points(cut, s, 0, 0, 0);
			for (int k = 0; k < count; k++){
				double[] p = line[RANDOM.nextInt(line.length)];
				SlashSparks.inward(p[0], p[1], p[2], cut.golden ? 2.6D : 1.2D, 0.45D, cut.golden ? 0.035D : 0.02D, cut.tint);
			}
		}
	}

	@SubscribeEvent
	public void screen(RenderGameOverlayEvent.Pre event){
		if (event.type == RenderGameOverlayEvent.ElementType.ALL) SlashScreen.draw(Minecraft.getMinecraft(), event.resolution);
	}

	@SubscribeEvent
	public void zoom(FOVUpdateEvent event){
		// while a cut is drawn through the camera behind the player the view is as wide as the server takes it to be
		if (Minecraft.getMinecraft().currentScreen instanceof GuiSlash && SlashCamera.back() > 0) event.newfov = 1.0F;
		event.newfov *= SlashScreen.zoom() * SlashAir.zoom();
	}

	@SubscribeEvent
	public void overlay(RenderGameOverlayEvent.Post event){
		if (event.type == RenderGameOverlayEvent.ElementType.ALL) SlashEffects.overlay(Minecraft.getMinecraft(), event.resolution);
	}

	@SubscribeEvent
	public void draw(RenderWorldLastEvent event){
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.theWorld == null || AMCore.config.NoGFX()) return;
		List<Cut> cuts;
		synchronized (CUTS){
			cuts = new ArrayList<Cut>(CUTS);
		}
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
		try {
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glDepthMask(false);
			SlashDraw.look(mc);
			SlashAir.draw(mc);
			for (Cut cut : cuts){
				try {
					draw(mc, cut, event.partialTicks);
				} catch (Throwable t){
					FMLLog.warning("[slash] the cut could not be drawn: %s", t);
					cut.born = -1.0E9D;
				}
			}
			SlashEffects.draw(mc, event.partialTicks);
			SlashSparks.draw(RenderManager.renderPosX, RenderManager.renderPosY, RenderManager.renderPosZ);
			SlashScreen.project(RenderManager.renderPosX, RenderManager.renderPosY, RenderManager.renderPosZ);
		} finally {
			GL11.glPopAttrib();
			GL11.glColor4f(1, 1, 1, 1);
		}
	}

	private static void draw(Minecraft mc, Cut cut, float partial){
		double age = now() - cut.born;
		if (cut.golden){
			drawGolden(mc, cut, age, partial);
			return;
		}
		double camX = RenderManager.renderPosX, camY = RenderManager.renderPosY, camZ = RenderManager.renderPosZ;
		double[][][] lines = new double[cut.dirs.length][][];
		for (int s = 0; s < lines.length; s++) lines[s] = points(cut, s, camX, camY, camZ);
		// a line drawn near is as wide on the screen as one drawn far
		double depth = 0;
		int counted = 0;
		if (cut.depths != null) for (double[] stroke : cut.depths) for (double d : stroke){
			depth += d;
			counted++;
		}
		double scale = (cut.golden ? 1.0D : 0.55D) * (counted == 0 ? 1.0D : Math.max(0.35D, depth / counted / mid(cut)));
		if (age < cut.delay){
			double progress = SlashShapes.clamp(age / Math.max(0.05D, cut.delay));
			drawn(mc, cut, lines, scale, progress);
			bodyLines(mc, cut, progress, partial, camX, camY, camZ);
			SlashDraw.normal();
			return;
		}
		double local = age - cut.delay, open = openness(cut, local);
		if (open <= 0.001D) return;
		blade(cut, local, camX, camY, camZ);
		// closing, it shrinks from its ends to the middle
		boolean closing = local > (cut.golden ? 2.0D : 0.9D);
		for (double[][] line : lines){
			if (line.length < 2) continue;
			double[][] shown = closing ? middle(line, open) : line;
			fissure(mc, cut, shown, scale, open, local);
			if (local < (cut.golden ? 1.9D : 0.5D)) lightning(mc, cut, shown, scale, local);
		}
		SlashDraw.additive();
		mc.renderEngine.bindTexture(FLASH);
		double flash = 1.0D - local / (cut.golden ? 0.5D : 0.3D);
		for (double[][] line : lines){
			if (line.length < 2) continue;
			if (flash > 0){
				double size = scale * (cut.golden ? 5.5D : 3.0D) * (0.4D + flash);
				SlashDraw.star(Tessellator.instance, line[0], size, flash * 40.0D, cut.tint, 0.6D, flash);
				SlashDraw.star(Tessellator.instance, line[line.length - 1], size * 1.2D, -flash * 40.0D, cut.tint, 0.6D, flash);
			}
			if (closing && open < 0.35D) SlashDraw.star(Tessellator.instance, line[line.length / 2], scale * 3.0D * (0.35D - open) / 0.35D, open * 200.0D, cut.tint, 0.7D, Math.min(1.0D, open * 6.0D));
		}
		if (cut.golden) sky(mc, cut, local, camX, camY, camZ);
		SlashDraw.normal();
	}

	private static void drawGolden(Minecraft mc, Cut cut, double age, float partial){
		if (cut.rift == null) return;
		double camX = RenderManager.renderPosX, camY = RenderManager.renderPosY, camZ = RenderManager.renderPosZ;
		if (age < cut.delay){
			double progress = SlashShapes.clamp(age / Math.max(0.05D, cut.delay));
			cut.rift.drawn(mc, cut.tint, progress);
			bodyLines(mc, cut, progress, partial, camX, camY, camZ);
			return;
		}
		double local = age - cut.delay;
		sky(mc, cut, local, camX, camY, camZ);
		if (cut.back <= 0 || mc.thePlayer == null || mc.thePlayer.getEntityId() != cut.caster) blade(cut, local, camX, camY, camZ);
		cut.rift.draw(mc, cut.tint, local);
	}

	/** First beat: the line runs from where the stroke began to where it ended, with a star at its tip, then shivers. */
	private static void drawn(Minecraft mc, Cut cut, double[][][] lines, double scale, double progress){
		Tessellator t = Tessellator.instance;
		double run = SlashShapes.easeOut(progress / 0.45D), wait = SlashShapes.clamp((progress - 0.45D) / 0.55D);
		// it goes almost out just before it lands
		double breath = wait > 0.75D ? 1.0D - 0.65D * (wait - 0.75D) / 0.25D : 1.0D;
		for (double[][] line : lines){
			if (line.length < 2) continue;
			double[][] shown = part(line, run);
			SlashDraw.additive();
			mc.renderEngine.bindTexture(FLARE);
			t.startDrawingQuads();
			SlashDraw.colour(t, cut.tint, 0.1D, 0.75D * breath);
			SlashDraw.ribbon(t, shown, SlashDraw.taper(shown.length, scale * 0.42D * breath, 0.35D), 0, 1, false);
			SlashDraw.colour(t, cut.tint, 0.95D, 1.0D);
			SlashDraw.ribbon(t, shown, SlashDraw.taper(shown.length, scale * 0.13D * breath, 0.35D), 0, 1, false);
			t.draw();
			mc.renderEngine.bindTexture(FLASH);
			if (run < 1.0D) SlashDraw.star(t, shown[shown.length - 1], scale * 1.9D, progress * 300.0D, cut.tint, 0.8D, 1.0D);
			else {
				// a glint travels back along the edge, like light on a sword
				double[][] glint = part(line, 1.0D - wait);
				SlashDraw.star(t, glint[glint.length - 1], scale * 1.5D * Math.sin(Math.PI * wait), 0.0D, cut.tint, 0.9D, 0.9D);
			}
		}
	}

	/** The blade of light that leaves the caster and crosses the world, seen by everyone beside it. */
	private static void blade(Cut cut, double local, double camX, double camY, double camZ){
		double time = cut.golden ? 0.24D : 0.14D, after = cut.golden ? 0.5D : 0.25D;
		if (local > time + after) return;
		double front = cut.near + (cut.far - cut.near) * SlashShapes.easeOut(local / time), tail = Math.max(cut.near, front - (cut.far - cut.near) * 0.6D);
		double fade = local < time ? 1.0D : 1.0D - (local - time) / after;
		Tessellator t = Tessellator.instance;
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		SlashDraw.additive();
		t.startDrawingQuads();
		for (double[][] stroke : cut.dirs){
			for (int i = 0; i + 1 < stroke.length; i++){
				// it is faint at the ends of the stroke
				double ea = Math.sin(Math.PI * i / (stroke.length - 1)), eb = Math.sin(Math.PI * (i + 1) / (stroke.length - 1));
				double[] a0 = point(cut, stroke[i], tail), a1 = point(cut, stroke[i], front), b0 = point(cut, stroke[i + 1], tail), b1 = point(cut, stroke[i + 1], front);
				SlashDraw.colour(t, cut.tint, 0.0D, 0.0D);
				t.addVertex(a0[0] - camX, a0[1] - camY, a0[2] - camZ);
				SlashDraw.colour(t, cut.tint, 0.5D * ea, 0.8D * fade * ea);
				t.addVertex(a1[0] - camX, a1[1] - camY, a1[2] - camZ);
				SlashDraw.colour(t, cut.tint, 0.5D * eb, 0.8D * fade * eb);
				t.addVertex(b1[0] - camX, b1[1] - camY, b1[2] - camZ);
				SlashDraw.colour(t, cut.tint, 0.0D, 0.0D);
				t.addVertex(b0[0] - camX, b0[1] - camY, b0[2] - camZ);
			}
		}
		t.draw();
		GL11.glEnable(GL11.GL_TEXTURE_2D);
	}

	/** The middle of a line, as much of it as the share says. */
	private static double[][] middle(double[][] line, double share){
		double[][] first = part(line, 0.5D + 0.5D * share);
		double[][] back = new double[first.length][];
		for (int i = 0; i < back.length; i++) back[i] = first[back.length - 1 - i];
		return part(back, share <= 0 ? 0.0D : share / (0.5D + 0.5D * share));
	}

	/**
	 * The fissure: a glow behind, the dark tear, and its hot edge. It is redrawn twelve times a second with another
	 * piece of the texture, so that its edge boils like a line drawn by hand.
	 */
	private static void fissure(Minecraft mc, Cut cut, double[][] line, double scale, double open, double local){
		Tessellator t = Tessellator.instance;
		int drawing = (int)(local * 12.0D);
		boolean flip = (drawing & 1) == 1;
		double shiver = 1.0D + 0.10D * Math.sin(drawing * 2.4D), burst = 1.0D + 1.6D * Math.pow(1.0D - SlashShapes.clamp(local / 0.22D), 2);
		double half = scale * 0.85D * open * shiver * burst;
		SlashDraw.additive();
		mc.renderEngine.bindTexture(FLARE);
		t.startDrawingQuads();
		SlashDraw.colour(t, cut.tint, 0.0D, (0.45D + 0.12D * Math.sin(drawing * 1.7D)) * open);
		SlashDraw.ribbon(t, line, SlashDraw.taper(line.length, half * 2.4D, 0.5D), 0, 1, false);
		double hot = 1.0D - local / 0.30D;
		if (hot > 0){
			SlashDraw.colour(t, cut.tint, 0.7D, hot);
			SlashDraw.ribbon(t, line, SlashDraw.taper(line.length, scale * 3.2D * hot * hot, 0.7D), 0, 1, false);
		}
		t.draw();
		mc.renderEngine.bindTexture(RIFT);
		for (int pass = 0; pass < 2; pass++){
			if (pass == 0) SlashDraw.normal();
			else SlashDraw.additive();
			t.startDrawingQuads();
			SlashDraw.colour(t, cut.tint, pass == 0 ? 0.0D : 0.5D, pass == 0 ? Math.min(1.0D, open * 1.4D) : 0.55D * open);
			SlashDraw.ribbon(t, line, SlashDraw.taper(line.length, half, 0.25D), flip ? 1 : 0, flip ? 0 : 1, (drawing & 2) == 2);
			t.draw();
		}
		SlashDraw.normal();
	}

	/** Black lightning with a burning outline that crawls over the fissure, in another place at every drawing. */
	private static void lightning(Minecraft mc, Cut cut, double[][] line, double scale, double local){
		if (AMCore.config.LowGFX() && !cut.golden) return;
		int drawing = (int)(local * 14.0D);
		Random random = new Random(cut.seed + drawing * 104729L);
		double fade = 1.0D - local / (cut.golden ? 1.9D : 0.5D);
		int bolts = cut.golden ? 2 + (int)(5 * fade) : 1 + (int)(2 * fade);
		mc.renderEngine.bindTexture(FLARE);
		Tessellator t = Tessellator.instance;
		double[][][] paths = new double[bolts][][];
		for (int k = 0; k < bolts; k++){
			double from = random.nextDouble() * 0.75D, span = 0.12D + 0.25D * random.nextDouble();
			double swing = scale * (cut.golden ? 1.5D : 1.1D) * (random.nextBoolean() ? 1 : -1) * (0.5D + random.nextDouble());
			double[][] path = new double[11][];
			for (int i = 0; i < path.length; i++){
				double f = i / (double)(path.length - 1), at = Math.min(1.0D, from + span * f) * (line.length - 1);
				int whole = Math.min(line.length - 2, (int)Math.floor(at));
				double g = at - whole, arch = Math.sin(Math.PI * f);
				double[] a = line[whole], b = line[whole + 1], side = SlashDraw.side(line, whole);
				double off = swing * arch + (i == 0 || i == path.length - 1 ? 0 : (random.nextDouble() - 0.5D) * scale * 0.9D);
				path[i] = new double[]{a[0] + (b[0] - a[0]) * g + side[0] * off, a[1] + (b[1] - a[1]) * g + side[1] * off, a[2] + (b[2] - a[2]) * g + side[2] * off};
			}
			paths[k] = path;
		}
		SlashDraw.additive();
		t.startDrawingQuads();
		SlashDraw.colour(t, cut.tint, 0.25D, 0.9D);
		for (double[][] path : paths) SlashDraw.ribbon(t, path, SlashDraw.taper(path.length, scale * 0.26D, 0.4D), 0, 1, false);
		t.draw();
		SlashDraw.normal();
		t.startDrawingQuads();
		t.setColorRGBA_F(0, 0, 0, 1);
		for (double[][] path : paths) SlashDraw.ribbon(t, path, SlashDraw.taper(path.length, scale * 0.10D, 0.4D), 0, 1, false);
		t.draw();
	}

	/**
	 * World Slash: the line goes on past both its ends, far across the sky, and the sky cracks along it. It leaves the
	 * fissure where that ends and keeps its direction, so it is one line with it from wherever it is seen.
	 */
	private static void sky(Minecraft mc, Cut cut, double local, double camX, double camY, double camZ){
		double life = 2.6D;
		if (local > life) return;
		double[][] stroke = cut.rift.line();
		// inside what the game draws, whatever the render distance is
		double far = Math.max(60.0D, Math.min(130.0D, mc.gameSettings.renderDistanceChunks * 16.0D * 0.8D)), grow = SlashShapes.easeOut(local / 0.35D);
		double close = SlashShapes.clamp((life - local) / 0.9D), half = 0.9D * close;
		Random random = new Random(cut.seed);
		Tessellator t = Tessellator.instance;
		for (int end = 0; end < 2; end++){
			int last = stroke.length - 1, back = Math.max(1, last / 8);
			double[] from = end == 0 ? stroke[0] : stroke[last], before = end == 0 ? stroke[back] : stroke[last - back];
			double[] on = SlashShapes.unit(new double[]{from[0] - before[0], from[1] - before[1], from[2] - before[2]});
			double[][] line = new double[25][];
			double[] wide = new double[line.length], glow = new double[line.length];
			for (int i = 0; i < line.length; i++){
				double s = i / (double)(line.length - 1), reach = (s * far - 1.0D) * grow;
				line[i] = new double[]{from[0] + on[0] * reach - camX, from[1] + on[1] * reach - camY, from[2] + on[2] * reach - camZ};
				wide[i] = half * Math.min(1.0D, s * 6.0D) * Math.pow(1.0D - s, 0.6D);
				glow[i] = wide[i] * 3.0D;
			}
			SlashDraw.additive();
			mc.renderEngine.bindTexture(FLARE);
			t.startDrawingQuads();
			SlashDraw.colour(t, cut.tint, 0.0D, 0.55D * close);
			SlashDraw.ribbon(t, line, glow, 0, 1, false);
			t.draw();
			// the cracks, one after another, on both sides of it
			mc.renderEngine.bindTexture(SKY);
			t.startDrawingQuads();
			for (int k = 0; k < 4; k++){
				int at = 3 + random.nextInt(line.length - 12);
				double size = far * (0.05D + 0.10D * random.nextDouble()), begins = 0.10D + 0.06D * k, sign = (k & 1) == 0 ? 1 : -1, lean = (random.nextDouble() - 0.5D) * 0.9D;
				boolean mirror = random.nextBoolean();
				double shown = SlashShapes.easeOut((local - begins) / 0.18D);
				if (shown <= 0) continue;
				// the line went into the ground there: a crack above it would hang from nothing
				if (mc.theWorld.getBlock(MathHelper.floor_double(line[at][0] + camX), MathHelper.floor_double(line[at][1] + camY), MathHelper.floor_double(line[at][2] + camZ)).isOpaqueCube()) continue;
				double[] p = line[at], q = line[at + 1], side = SlashDraw.side(line, at), run = SlashShapes.unit(new double[]{q[0] - p[0], q[1] - p[1], q[2] - p[2]});
				double[] up = SlashShapes.unit(new double[]{side[0] * sign + run[0] * lean, side[1] * sign + run[1] * lean, side[2] * sign + run[2] * lean});
				double w = size * 0.16D, u0 = mirror ? 1 : 0, u1 = 1 - u0;
				SlashDraw.colour(t, cut.tint, 0.15D, 0.85D * close);
				t.addVertexWithUV(p[0] - run[0] * w, p[1] - run[1] * w, p[2] - run[2] * w, u0, 1);
				t.addVertexWithUV(p[0] + run[0] * w, p[1] + run[1] * w, p[2] + run[2] * w, u1, 1);
				t.addVertexWithUV(p[0] + run[0] * w + up[0] * size * shown, p[1] + run[1] * w + up[1] * size * shown, p[2] + run[2] * w + up[2] * size * shown, u1, 1 - shown);
				t.addVertexWithUV(p[0] - run[0] * w + up[0] * size * shown, p[1] - run[1] * w + up[1] * size * shown, p[2] - run[2] * w + up[2] * size * shown, u0, 1 - shown);
			}
			t.draw();
			SlashDraw.normal();
			mc.renderEngine.bindTexture(FLARE);
			t.startDrawingQuads();
			SlashDraw.colour(t, cut.tint, 0.0D, close);
			SlashDraw.ribbon(t, line, wide, 0, 1, false);
			t.draw();
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			t.startDrawingQuads();
			t.setColorRGBA_F(0, 0, 0, (float)close);
			for (int i = 0; i < wide.length; i++) wide[i] *= 0.40D;
			SlashDraw.ribbon(t, line, wide, 0, 1, false);
			t.draw();
			GL11.glEnable(GL11.GL_TEXTURE_2D);
		}
	}

	/** A line of light across each creature the cut crosses while it holds still. */
	private static void bodyLines(Minecraft mc, Cut cut, double progress, float partial, double camX, double camY, double camZ){
		if (cut.victims.length == 0) return;
		Tessellator t = Tessellator.instance;
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		mc.renderEngine.bindTexture(BODYLINE);
		t.startDrawingQuads();
		for (int i = 0; i < cut.victims.length; i++){
			Entity e = mc.theWorld.getEntityByID(cut.victims[i]);
			if (e == null) continue;
			double x = e.lastTickPosX + (e.posX - e.lastTickPosX) * partial - camX, y = e.lastTickPosY + (e.posY - e.lastTickPosY) * partial + e.height / 2.0D - camY, z = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * partial - camZ;
			double[] d = cut.victimDirs[i];
			double sx = d[1] * z - d[2] * y, sy = d[2] * x - d[0] * z, sz = d[0] * y - d[1] * x, sl = Math.sqrt(sx * sx + sy * sy + sz * sz);
			if (sl < 1.0E-9D) continue;
			double size = Math.max(e.height, e.width), half = size * (0.35D + 0.75D * progress), thick = Math.max(0.1D, size * 0.07D) * (0.4D + progress);
			sx = sx / sl * thick;
			sy = sy / sl * thick;
			sz = sz / sl * thick;
			t.setColorRGBA_F(0.65F + 0.35F * cut.tint[0], 0.65F + 0.35F * cut.tint[1], 0.65F + 0.35F * cut.tint[2], (float)Math.min(1.0D, progress * 1.6D));
			t.addVertexWithUV(x - d[0] * half - sx, y - d[1] * half - sy, z - d[2] * half - sz, 0, 0);
			t.addVertexWithUV(x - d[0] * half + sx, y - d[1] * half + sy, z - d[2] * half + sz, 0, 1);
			t.addVertexWithUV(x + d[0] * half + sx, y + d[1] * half + sy, z + d[2] * half + sz, 1, 1);
			t.addVertexWithUV(x + d[0] * half - sx, y + d[1] * half - sy, z + d[2] * half - sz, 1, 0);
		}
		t.draw();
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
	}
}

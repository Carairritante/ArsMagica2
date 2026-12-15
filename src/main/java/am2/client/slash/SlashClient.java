package am2.client.slash;

import am2.AMCore;
import am2.network.AMDataReader;
import am2.spell.flight.FlightClient;
import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Dismantle and World Slash on the client: the screen to draw on (opened when the server asks), and the cut itself,
 * in two beats like the real thing. First a thin white line appears where it was drawn, and what it crosses is marked
 * with a line of its own while it holds still; a moment later the line splits open into a dark fissure with a
 * white-hot edge that stays for a few seconds and draws sparks in, a flash at its ends, and (World Slash) a crack in
 * the sky. What the cut did to creatures and blocks comes in the second packet and is shown by {@link SlashEffects}.
 * Every colour comes from one tint, chosen by the spell: red by default, or its element, Solar, Lunar or its colour.
 */
public final class SlashClient {
	static final ResourceLocation RIFT = new ResourceLocation("arsmagica2", "textures/slash/rift.png");
	static final ResourceLocation FLASH = new ResourceLocation("arsmagica2", "textures/slash/flash.png");
	static final ResourceLocation STROKE = new ResourceLocation("arsmagica2", "textures/slash/gui_stroke.png");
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
		int[] victims;
		double[][] victimDirs;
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

	private static double now(){
		return System.nanoTime() / 1.0E9D;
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
		data.getInt();
		Cut cut = new Cut();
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
		int blocks = Math.max(0, Math.min(64, data.getInt()));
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
		Open open = pendingOpen;
		if (open != null && mc.theWorld != null && mc.currentScreen == null){
			pendingOpen = null;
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
				if (age < cut.delay) continue;
				if (!cut.spawned){
					cut.spawned = true;
					sparks(mc, cut);
				}
				if (openness(cut, age - cut.delay) > 0.3D) suction(mc, cut);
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
				SlashEffects.block(mc, b[0], b[1], b[2], b[3], b[4], hit.blockNormals[i], hit.blockDirections[i]);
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

	/** Blood and sparks along the drawn line, once, when the cut splits open. */
	private static void sparks(Minecraft mc, Cut cut){
		int step = AMCore.config.LowGFX() ? 3 : 1;
		double depth = mid(cut);
		String spark = SPARKS[Math.max(0, Math.min(SPARKS.length - 1, cut.style))];
		for (double[][] stroke : cut.dirs){
			for (int i = 0; i < stroke.length; i += step){
				double[] p = point(cut, stroke[i], depth);
				mc.theWorld.spawnParticle("reddust", p[0], p[1], p[2], 0, 0, 0);
				mc.theWorld.spawnParticle("crit", p[0], p[1], p[2], (RANDOM.nextDouble() - 0.5D) * 0.6D, RANDOM.nextDouble() * 0.4D, (RANDOM.nextDouble() - 0.5D) * 0.6D);
				mc.theWorld.spawnParticle(spark, p[0], p[1], p[2], (RANDOM.nextDouble() - 0.5D) * 0.4D, RANDOM.nextDouble() * 0.3D, (RANDOM.nextDouble() - 0.5D) * 0.4D);
			}
		}
		if (mc.thePlayer != null){
			double distance = mc.thePlayer.getDistance(cut.ex, cut.ey, cut.ez);
			double reach = cut.golden ? 60.0D : 14.0D;
			if (distance < reach) FlightClient.shake(Math.min(cut.golden ? 0.8D : 0.3D, (cut.golden ? 0.6D : 0.25D) * (1.0D - distance / reach) + 0.12D));
		}
	}

	/** While the fissure is open, light is drawn into it. */
	private static void suction(Minecraft mc, Cut cut){
		int count = AMCore.config.LowGFX() ? 1 : (cut.golden ? 4 : 2);
		double depth = mid(cut);
		for (double[][] stroke : cut.dirs){
			if (stroke.length < 2) continue;
			for (int k = 0; k < count; k++){
				double[] p = point(cut, stroke[RANDOM.nextInt(stroke.length)], depth);
				double r = cut.golden ? 2.5D : 1.2D;
				mc.theWorld.spawnParticle("enchantmenttable", p[0], p[1], p[2], (RANDOM.nextDouble() - 0.5D) * r * 2.0D, (RANDOM.nextDouble() - 0.5D) * r * 2.0D, (RANDOM.nextDouble() - 0.5D) * r * 2.0D);
			}
		}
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
			for (Cut cut : cuts){
				try {
					draw(mc, cut, event.partialTicks);
				} catch (Throwable t){
					FMLLog.warning("[slash] the cut could not be drawn: %s", t);
					cut.born = -1.0E9D;
				}
			}
			SlashEffects.draw(mc, event.partialTicks);
		} finally {
			GL11.glPopAttrib();
			GL11.glColor4f(1, 1, 1, 1);
		}
	}

	private static void draw(Minecraft mc, Cut cut, float partial){
		double age = now() - cut.born;
		double camX = RenderManager.renderPosX, camY = RenderManager.renderPosY, camZ = RenderManager.renderPosZ;
		if (age < cut.delay){
			// first beat: a thin line of light where it was drawn, and a line across everything it crosses
			double progress = Math.max(0.0D, Math.min(1.0D, age / Math.max(0.05D, cut.delay)));
			ribbon(mc, cut, 0.05D + 0.07D * progress, progress, camX, camY, camZ, true);
			bodyLines(mc, cut, progress, partial, camX, camY, camZ);
			return;
		}
		double local = age - cut.delay, open = openness(cut, local);
		if (open <= 0.001D) return;
		Tessellator t = Tessellator.instance;
		// the surface that was cut: faint
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		t.startDrawingQuads();
		t.setColorRGBA_F(0.25F * cut.tint[0], 0.25F * cut.tint[1], 0.25F * cut.tint[2], (float)(0.22D * open));
		for (double[][] stroke : cut.dirs){
			for (int i = 0; i + 1 < stroke.length; i++){
				double[] a0 = point(cut, stroke[i], cut.near), a1 = point(cut, stroke[i], cut.far), b0 = point(cut, stroke[i + 1], cut.near), b1 = point(cut, stroke[i + 1], cut.far);
				t.addVertex(a0[0] - camX, a0[1] - camY, a0[2] - camZ);
				t.addVertex(a1[0] - camX, a1[1] - camY, a1[2] - camZ);
				t.addVertex(b1[0] - camX, b1[1] - camY, b1[2] - camZ);
				t.addVertex(b0[0] - camX, b0[1] - camY, b0[2] - camZ);
			}
		}
		t.draw();
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		ribbon(mc, cut, open, Math.min(1.0D, open * 1.2D), camX, camY, camZ, false);
		double depth = mid(cut);
		// the flash at the ends, as light
		double flash = 1.0D - local / (cut.golden ? 0.6D : 0.35D);
		if (flash > 0){
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
			mc.renderEngine.bindTexture(FLASH);
			double size = (cut.golden ? 5.0D : 1.8D) * (0.5D + flash);
			for (double[][] stroke : cut.dirs){
				if (stroke.length < 2) continue;
				for (double[] dir : new double[][]{stroke[0], stroke[stroke.length - 1]}){
					double[] p = point(cut, dir, depth);
					GL11.glPushMatrix();
					GL11.glTranslated(p[0] - camX, p[1] - camY, p[2] - camZ);
					GL11.glRotatef(-RenderManager.instance.playerViewY, 0.0F, 1.0F, 0.0F);
					GL11.glRotatef(RenderManager.instance.playerViewX, 1.0F, 0.0F, 0.0F);
					t.startDrawingQuads();
					t.setColorRGBA_F(0.5F + 0.5F * cut.tint[0], 0.5F + 0.5F * cut.tint[1], 0.5F + 0.5F * cut.tint[2], (float)Math.min(1.0D, flash));
					t.addVertexWithUV(-size, -size, 0, 0, 1);
					t.addVertexWithUV(size, -size, 0, 1, 1);
					t.addVertexWithUV(size, size, 0, 1, 0);
					t.addVertexWithUV(-size, size, 0, 0, 0);
					t.draw();
					GL11.glPopMatrix();
				}
			}
		}
		// World Slash: the sky itself is cracked above the line
		if (cut.golden) skyCracks(mc, cut, open, depth, camX, camY, camZ);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
	}

	private static void skyCracks(Minecraft mc, Cut cut, double open, double depth, double camX, double camY, double camZ){
		Tessellator t = Tessellator.instance;
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		mc.renderEngine.bindTexture(SKY);
		for (double[][] stroke : cut.dirs){
			if (stroke.length < 2) continue;
			int[] at = {0, stroke.length / 2, stroke.length - 1};
			for (int k = 0; k < at.length; k++){
				double[] p = point(cut, stroke[at[k]], depth);
				GL11.glPushMatrix();
				GL11.glTranslated(p[0] - camX, p[1] - camY, p[2] - camZ);
				GL11.glRotatef(-RenderManager.instance.playerViewY, 0.0F, 1.0F, 0.0F);
				double height = 38.0D * open, half = 5.0D;
				t.startDrawingQuads();
				t.setColorRGBA_F(0.6F + 0.4F * cut.tint[0], 0.6F + 0.4F * cut.tint[1], 0.6F + 0.4F * cut.tint[2], (float)(0.9D * open));
				t.addVertexWithUV(-half, -4.0D, 0, 0, 1);
				t.addVertexWithUV(half, -4.0D, 0, 1, 1);
				t.addVertexWithUV(half, height, 0, 1, 0);
				t.addVertexWithUV(-half, height, 0, 0, 0);
				t.draw();
				GL11.glPopMatrix();
			}
		}
	}

	/** The ribbon where it was drawn: dark core, tinted glow, and (on top, as light) a white-hot edge. */
	private static void ribbon(Minecraft mc, Cut cut, double width, double alpha, double camX, double camY, double camZ, boolean thin){
		Tessellator t = Tessellator.instance;
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		mc.renderEngine.bindTexture(RIFT);
		double depth = mid(cut), base = cut.golden ? 1.5D : 0.55D;
		for (int pass = 0; pass < 2; pass++){
			if (thin && pass == 0) continue;
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, pass == 0 ? GL11.GL_ONE_MINUS_SRC_ALPHA : GL11.GL_ONE);
			t.startDrawingQuads();
			if (pass == 0) t.setColorRGBA_F(cut.tint[0], cut.tint[1], cut.tint[2], (float)alpha);
			else t.setColorRGBA_F(0.7F + 0.3F * cut.tint[0], 0.7F + 0.3F * cut.tint[1], 0.7F + 0.3F * cut.tint[2], (float)(thin ? alpha : alpha * 0.4D));
			for (double[][] stroke : cut.dirs){
				int n = stroke.length;
				if (n < 2) continue;
				double[][] left = new double[n][], rightSide = new double[n][];
				for (int i = 0; i < n; i++){
					double[] p = point(cut, stroke[i], depth);
					double[] a = point(cut, stroke[Math.max(0, i - 1)], depth), b = point(cut, stroke[Math.min(n - 1, i + 1)], depth);
					double tx = b[0] - a[0], ty = b[1] - a[1], tz = b[2] - a[2];
					double vx = p[0] - camX, vy = p[1] - camY, vz = p[2] - camZ;
					double sx = ty * vz - tz * vy, sy = tz * vx - tx * vz, sz = tx * vy - ty * vx, length = Math.sqrt(sx * sx + sy * sy + sz * sz);
					if (length < 1.0E-9D){
						sx = 0;
						sy = 1;
						sz = 0;
						length = 1;
					}
					double taper = Math.pow(Math.sin(Math.PI * i / (n - 1)), 0.6D), half = base * width * Math.max(0.12D, taper) / 2.0D;
					left[i] = new double[]{p[0] - camX - sx / length * half, p[1] - camY - sy / length * half, p[2] - camZ - sz / length * half};
					rightSide[i] = new double[]{p[0] - camX + sx / length * half, p[1] - camY + sy / length * half, p[2] - camZ + sz / length * half};
				}
				for (int i = 0; i + 1 < n; i++){
					double u0 = i / (double)(n - 1), u1 = (i + 1) / (double)(n - 1);
					t.addVertexWithUV(left[i][0], left[i][1], left[i][2], u0, 0);
					t.addVertexWithUV(rightSide[i][0], rightSide[i][1], rightSide[i][2], u0, 1);
					t.addVertexWithUV(rightSide[i + 1][0], rightSide[i + 1][1], rightSide[i + 1][2], u1, 1);
					t.addVertexWithUV(left[i + 1][0], left[i + 1][1], left[i + 1][2], u1, 0);
				}
			}
			t.draw();
		}
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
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

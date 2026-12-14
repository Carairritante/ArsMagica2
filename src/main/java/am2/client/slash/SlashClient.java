package am2.client.slash;

import am2.AMCore;
import am2.network.AMDataReader;
import am2.spell.flight.FlightClient;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Dismantle and World Slash on the client: the screen to draw on (opened when the server asks), and the cut itself,
 * drawn for everyone near: a dark ribbon where the line was drawn, with a white-hot edge, that opens and closes, a
 * flash at its ends, and a faint sheet of the surface that was cut, seen from the side.
 */
public final class SlashClient {
	static final ResourceLocation RIFT = new ResourceLocation("arsmagica2", "textures/slash/rift.png");
	static final ResourceLocation FLASH = new ResourceLocation("arsmagica2", "textures/slash/flash.png");
	static final ResourceLocation STROKE = new ResourceLocation("arsmagica2", "textures/slash/gui_stroke.png");
	static final ResourceLocation VIGNETTE = new ResourceLocation("arsmagica2", "textures/slash/gui_vignette.png");

	private static final class Cut {
		double ex, ey, ez, near, far, born;
		boolean golden, spawned;
		double[][][] dirs;
	}

	private static final List<Cut> CUTS = new ArrayList<Cut>();
	private static volatile int[] pendingOpen;
	private static volatile float pendingSeconds;
	private static final Random RANDOM = new Random();

	private static double now(){
		return System.nanoTime() / 1.0E9D;
	}

	/** SLASH_OPEN packet. May come from the network thread: the screen is opened on the next tick. */
	public static void onOpen(AMDataReader data){
		int golden = data.getInt();
		float seconds = data.getFloat();
		int strokes = data.getInt(), points = data.getInt();
		pendingSeconds = seconds;
		pendingOpen = new int[]{golden, strokes, points};
	}

	/** SLASH_FX packet: someone's cut. */
	public static void onCut(AMDataReader data){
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
		cut.born = now();
		synchronized (CUTS){
			if (CUTS.size() < 12) CUTS.add(cut);
		}
	}

	private static double life(Cut cut){
		return cut.golden ? 3.5D : 1.6D;
	}

	/** How open the cut is at an age: opens at once, stays, then closes. 0..1. */
	private static double openness(Cut cut, double age){
		double open = cut.golden ? 0.25D : 0.10D, stay = cut.golden ? 2.0D : 0.9D, end = life(cut);
		if (age < open) return Math.sin(Math.PI / 2 * age / open);
		if (age < stay) return 1.0D;
		return Math.max(0.0D, 1.0D - (age - stay) / (end - stay));
	}

	@SubscribeEvent
	public void tick(TickEvent.ClientTickEvent event){
		if (event.phase != TickEvent.Phase.END) return;
		Minecraft mc = Minecraft.getMinecraft();
		int[] open = pendingOpen;
		if (open != null && mc.theWorld != null && mc.currentScreen == null){
			pendingOpen = null;
			mc.displayGuiScreen(new GuiSlash(open[0] != 0, pendingSeconds, open[1], open[2]));
		}
		if (mc.theWorld == null){
			synchronized (CUTS){
				CUTS.clear();
			}
			return;
		}
		synchronized (CUTS){
			for (Iterator<Cut> it = CUTS.iterator(); it.hasNext(); ){
				Cut cut = it.next();
				if (now() - cut.born > life(cut)){
					it.remove();
					continue;
				}
				if (cut.spawned) continue;
				cut.spawned = true;
				sparks(mc, cut);
			}
		}
	}

	private static double[] point(Cut cut, double[] dir, double depth){
		return new double[]{cut.ex + dir[0] * depth, cut.ey + dir[1] * depth, cut.ez + dir[2] * depth};
	}

	private static double mid(Cut cut){
		return Math.min(cut.far, cut.near + (cut.golden ? 14.0D : 6.0D));
	}

	/** Blood and sparks along the drawn line, once. */
	private static void sparks(Minecraft mc, Cut cut){
		int step = AMCore.config.LowGFX() ? 3 : 1;
		double depth = mid(cut);
		for (double[][] stroke : cut.dirs){
			for (int i = 0; i < stroke.length; i += step){
				double[] p = point(cut, stroke[i], depth);
				mc.theWorld.spawnParticle("reddust", p[0], p[1], p[2], 0, 0, 0);
				mc.theWorld.spawnParticle("crit", p[0], p[1], p[2], (RANDOM.nextDouble() - 0.5D) * 0.6D, RANDOM.nextDouble() * 0.4D, (RANDOM.nextDouble() - 0.5D) * 0.6D);
			}
		}
		if (cut.golden && mc.thePlayer != null){
			double distance = mc.thePlayer.getDistance(cut.ex, cut.ey, cut.ez);
			if (distance < 40.0D) FlightClient.shake(Math.min(0.7D, 0.5D * (1.0D - distance / 40.0D) + 0.15D));
		}
	}

	@SubscribeEvent
	public void draw(RenderWorldLastEvent event){
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.theWorld == null || AMCore.config.NoGFX()) return;
		List<Cut> cuts;
		synchronized (CUTS){
			if (CUTS.isEmpty()) return;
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
					draw(mc, cut);
				} catch (Throwable t){
					cut.born = -1.0E9D;
				}
			}
		} finally {
			GL11.glPopAttrib();
			GL11.glColor4f(1, 1, 1, 1);
		}
	}

	private static void draw(Minecraft mc, Cut cut){
		double age = now() - cut.born, open = openness(cut, age);
		if (open <= 0.001D) return;
		double camX = RenderManager.renderPosX, camY = RenderManager.renderPosY, camZ = RenderManager.renderPosZ;
		Tessellator t = Tessellator.instance;
		// the surface that was cut: faint, and a thin line from where the caster stands
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		t.startDrawingQuads();
		t.setColorRGBA_F(0.35F, 0.0F, 0.06F, (float)(0.22D * open));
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
		// the ribbon where it was drawn
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		mc.renderEngine.bindTexture(RIFT);
		double depth = mid(cut), base = cut.golden ? 1.5D : 0.55D;
		t.startDrawingQuads();
		t.setColorRGBA_F(1, 1, 1, (float)Math.min(1.0D, open * 1.2D));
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
				double taper = Math.pow(Math.sin(Math.PI * i / (n - 1)), 0.6D), half = base * open * Math.max(0.12D, taper) / 2.0D;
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
		// the flash at the ends, as light
		double flash = 1.0D - age / (cut.golden ? 0.6D : 0.35D);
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
					t.setColorRGBA_F(1, 1, 1, (float)Math.min(1.0D, flash));
					t.addVertexWithUV(-size, -size, 0, 0, 1);
					t.addVertexWithUV(size, -size, 0, 1, 1);
					t.addVertexWithUV(size, size, 0, 1, 0);
					t.addVertexWithUV(-size, size, 0, 0, 0);
					t.draw();
					GL11.glPopMatrix();
				}
			}
		}
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
	}
}

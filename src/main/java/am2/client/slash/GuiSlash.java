package am2.client.slash;

import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import am2.spell.slash.SlashRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the caster draws the cut of Dismantle or World Slash: the world stays visible and goes on, the mouse draws a
 * line with the left button, and a few seconds (or the last stroke) later what was drawn is sent to the server.
 * The camera cannot move while this is open, so what is drawn is what the player was looking at.
 */
final class GuiSlash extends GuiScreen {
	private final boolean golden;
	private final double seconds;
	private final int maxStrokes, maxPoints;
	private final double near, far;
	private final double[] eye;
	private final float[] tint;
	private long lastSound;
	private final List<List<float[]>> strokes = new ArrayList<List<float[]>>();
	private List<float[]> current;
	private long start;
	private boolean sent, cancelled;
	private int mouseX, mouseY;

	GuiSlash(boolean golden, double seconds, int maxStrokes, int maxPoints, double near, double far, double[] eye, float[] tint){
		this.near = near;
		this.far = far;
		this.eye = eye;
		this.tint = tint;
		this.golden = golden;
		this.seconds = Math.max(1.0D, seconds);
		this.maxStrokes = Math.max(1, maxStrokes);
		this.maxPoints = Math.max(8, maxPoints);
	}

	@Override
	public void initGui(){
		if (start == 0) start = System.nanoTime();
	}

	@Override
	public boolean doesGuiPauseGame(){
		return false;
	}

	private double elapsed(){
		return (System.nanoTime() - start) / 1.0E9D;
	}

	@Override
	public void drawScreen(int mx, int my, float partialTicks){
		mouseX = mx;
		mouseY = my;
		if (!sent && elapsed() >= seconds){
			finish();
			return;
		}
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
		try {
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
			Tessellator t = Tessellator.instance;
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			t.startDrawingQuads();
			t.setColorRGBA_F(0.20F * tint[0], 0.02F * tint[1], 0.04F * tint[2], golden ? 0.30F : 0.22F);
			t.addVertex(0, height, zLevel);
			t.addVertex(width, height, zLevel);
			t.addVertex(width, 0, zLevel);
			t.addVertex(0, 0, zLevel);
			t.draw();
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			mc.renderEngine.bindTexture(SlashClient.VIGNETTE);
			t.startDrawingQuads();
			t.setColorRGBA_F(1, 1, 1, 1);
			t.addVertexWithUV(0, height, zLevel, 0, 1);
			t.addVertexWithUV(width, height, zLevel, 1, 1);
			t.addVertexWithUV(width, 0, zLevel, 1, 0);
			t.addVertexWithUV(0, 0, zLevel, 0, 0);
			t.draw();
			// the lines, as light
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
			mc.renderEngine.bindTexture(SlashClient.STROKE);
			t.startDrawingQuads();
			for (List<float[]> stroke : strokes) line(t, stroke, false);
			if (current != null) line(t, current, true);
			t.draw();
			marks();
		} finally {
			GL11.glPopAttrib();
		}
		GL11.glColor4f(1, 1, 1, 1);
		String hint = StatCollector.translateToLocal(golden ? "am2.slash.hintGolden" : "am2.slash.hint");
		drawCenteredString(fontRendererObj, hint, width / 2, 14, 0xFFFFFF);
		drawCenteredString(fontRendererObj, StatCollector.translateToLocal("am2.slash.hintKeys"), width / 2, 28, 0xBBBBBB);
		int bar = (int)(width * 0.4D), left = (width - bar) / 2;
		double left01 = Math.max(0.0D, 1.0D - elapsed() / seconds);
		drawRect(left, height - 22, left + bar, height - 18, 0x88000000);
		drawRect(left, height - 22, left + (int)(bar * left01), height - 18, golden ? 0xCCFFCC33 : 0xCCDD2233);
	}

	private void line(Tessellator t, List<float[]> stroke, boolean live){
		int n = stroke.size();
		for (int i = 0; i < n; i++){
			float[] a = stroke.get(i);
			float[] b = i + 1 < n ? stroke.get(i + 1) : (live ? new float[]{mouseX, mouseY} : a);
			float dx = b[0] - a[0], dy = b[1] - a[1], length = (float)Math.sqrt(dx * dx + dy * dy);
			if (length < 0.5F) continue;
			float half = golden ? 5.0F : 3.5F, nx = -dy / length * half, ny = dx / length * half;
			t.setColorRGBA_F(0.55F + 0.45F * tint[0], 0.55F + 0.45F * tint[1], 0.55F + 0.45F * tint[2], 1.0F);
			t.addVertexWithUV(a[0] - nx, a[1] - ny, zLevel, 0, 0);
			t.addVertexWithUV(a[0] + nx, a[1] + ny, zLevel, 0, 1);
			t.addVertexWithUV(b[0] + nx, b[1] + ny, zLevel, 1, 1);
			t.addVertexWithUV(b[0] - nx, b[1] - ny, zLevel, 1, 0);
		}
	}

	@Override
	protected void mouseClicked(int x, int y, int button){
		if (button != 0 || current != null || strokes.size() >= maxStrokes) return;
		current = new ArrayList<float[]>();
		current.add(new float[]{x, y});
	}

	@Override
	protected void mouseClickMove(int x, int y, int button, long time){
		if (current == null) return;
		float[] last = current.get(current.size() - 1);
		if (Math.abs(x - last[0]) + Math.abs(y - last[1]) >= 4) current.add(new float[]{x, y});
		// a cut is a slash: when it grows too long or starts to scribble the stroke ends by itself and the
		// button has to be released and pressed again for the next one
		int keep = allowed(current);
		if (keep < current.size()){
			current = new ArrayList<float[]>(current.subList(0, keep));
			endStroke();
			return;
		}
		// the blade scrapes, higher the faster the hand goes
		long now = System.currentTimeMillis();
		double speed = Math.abs(x - last[0]) + Math.abs(y - last[1]);
		if (speed >= 6 && now - lastSound > 110){
			lastSound = now;
			float pitch = (float)Math.min(1.7D, 0.75D + speed / 70.0D);
			mc.getSoundHandler().playSound(PositionedSoundRecord.func_147674_a(new ResourceLocation("arsmagica2", "slash.draw"), pitch));
		}
	}

	/** Rings round the creatures the strokes drawn so far would cut, so the player does not draw blind. */
	private void marks(){
		if (mc.thePlayer == null || mc.theWorld == null) return;
		List<double[][]> drawn = new ArrayList<double[][]>();
		for (List<float[]> stroke : strokes) if (stroke.size() >= 2) drawn.add(arrays(stroke));
		if (current != null && current.size() >= 2) drawn.add(arrays(current));
		if (drawn.isEmpty()) return;
		double aspect = (double)mc.displayWidth / Math.max(1, mc.displayHeight);
		double[] forward = SlashRules.forward(mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch), right = SlashRules.right(mc.thePlayer.rotationYaw), up = SlashRules.up(right, forward);
		double tan = SlashRules.tanHalf(mc.gameSettings.fovSetting);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		GL11.glLineWidth(2.0F);
		double pulse = 0.75D + 0.25D * Math.sin(elapsed() * 12.0D);
		for (Object o : mc.theWorld.loadedEntityList){
			if (!(o instanceof EntityLivingBase) || o == mc.thePlayer) continue;
			EntityLivingBase e = (EntityLivingBase)o;
			if (e.isDead || e.getHealth() <= 0 || e.getDistance(eye[0], eye[1], eye[2]) > far + 2.0D) continue;
			double[] seen = SlashRules.project(forward, right, up, tan, e.posX - eye[0], e.posY + e.height / 2 - eye[1], e.posZ - eye[2], Math.max(e.width, e.height) / 2.0D);
			boolean hit = false;
			for (double[][] stroke : drawn) hit |= SlashRules.crosses(stroke[0], stroke[1], stroke[0].length, aspect, seen, near, far);
			if (!hit) continue;
			double px = ((seen[0] / aspect + 1.0D) / 2.0D) * width, py = ((1.0D - seen[1]) / 2.0D) * height, radius = Math.max(8.0D, Math.min(120.0D, seen[2] * height / 2.0D));
			GL11.glColor4f(1.0F, 0.25F + 0.2F * tint[1], 0.25F, (float)pulse);
			GL11.glBegin(GL11.GL_LINE_LOOP);
			for (int i = 0; i < 24; i++){
				double a = Math.PI * 2 * i / 24;
				GL11.glVertex2d(px + Math.cos(a) * radius, py + Math.sin(a) * radius);
			}
			GL11.glEnd();
			GL11.glBegin(GL11.GL_LINES);
			GL11.glVertex2d(px - radius * 1.3D, py);
			GL11.glVertex2d(px - radius * 0.7D, py);
			GL11.glVertex2d(px + radius * 0.7D, py);
			GL11.glVertex2d(px + radius * 1.3D, py);
			GL11.glVertex2d(px, py - radius * 1.3D);
			GL11.glVertex2d(px, py - radius * 0.7D);
			GL11.glVertex2d(px, py + radius * 0.7D);
			GL11.glVertex2d(px, py + radius * 1.3D);
			GL11.glEnd();
		}
		GL11.glLineWidth(1.0F);
		GL11.glColor4f(1, 1, 1, 1);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
	}

	private double[][] arrays(List<float[]> stroke){
		int n = stroke.size();
		double[][] out = new double[2][n];
		for (int i = 0; i < n; i++){
			out[0][i] = stroke.get(i)[0] / Math.max(1, width);
			out[1][i] = stroke.get(i)[1] / Math.max(1, height);
		}
		return out;
	}

	private int allowed(List<float[]> stroke){
		int n = stroke.size();
		double[] us = new double[n], vs = new double[n];
		for (int i = 0; i < n; i++){
			us[i] = stroke.get(i)[0] / Math.max(1, width);
			vs[i] = stroke.get(i)[1] / Math.max(1, height);
		}
		Minecraft mc = Minecraft.getMinecraft();
		return SlashRules.allowed(us, vs, n, (double)mc.displayWidth / Math.max(1, mc.displayHeight), golden);
	}

	private void endStroke(){
		if (current != null && current.size() >= 2) strokes.add(current);
		current = null;
		if (strokes.size() >= maxStrokes) finish();
	}

	@Override
	protected void mouseMovedOrUp(int x, int y, int which){
		if (which != 0 || current == null) return;
		current.add(new float[]{x, y});
		int keep = allowed(current);
		if (keep < current.size()) current = new ArrayList<float[]>(current.subList(0, keep));
		endStroke();
	}

	@Override
	protected void keyTyped(char c, int key){
		if (key == 1){
			// cancelled: nothing is cut and nothing is spent
			strokes.clear();
			current = null;
			cancelled = true;
			finish();
		}
	}

	@Override
	public void onGuiClosed(){
		if (!sent) finish();
	}

	private void finish(){
		if (sent) return;
		sent = true;
		int keep = current == null ? 0 : allowed(current);
		if (current != null && keep >= 2) strokes.add(new ArrayList<float[]>(current.subList(0, keep)));
		current = null;
		AMDataWriter writer = new AMDataWriter().add(strokes.size());
		for (List<float[]> stroke : strokes){
			List<float[]> points = resample(stroke, maxPoints);
			writer.add(points.size());
			for (float[] p : points) writer.add(p[0] / Math.max(1, width)).add(p[1] / Math.max(1, height));
		}
		Minecraft mc = Minecraft.getMinecraft();
		writer.add((float)mc.displayWidth / Math.max(1, mc.displayHeight)).add(mc.gameSettings.fovSetting);
		if (strokes.isEmpty() && !cancelled) mc.thePlayer.addChatMessage(new net.minecraft.util.ChatComponentTranslation("am2.slash.empty"));
		AMNetHandler.INSTANCE.sendPacketToServer(AMPacketIDs.SLASH_DRAW, writer.generate());
		if (mc.currentScreen == this) mc.displayGuiScreen(null);
	}

	private static List<float[]> resample(List<float[]> stroke, int max){
		if (stroke.size() <= max) return stroke;
		List<float[]> out = new ArrayList<float[]>();
		for (int i = 0; i < max; i++) out.add(stroke.get((int)Math.round(i * (stroke.size() - 1) / (double)(max - 1))));
		return out;
	}
}

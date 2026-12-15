package am2.client.slash;

import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import am2.spell.slash.SlashRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.Tessellator;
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
	private final List<List<float[]>> strokes = new ArrayList<List<float[]>>();
	private List<float[]> current;
	private long start;
	private boolean sent;
	private int mouseX, mouseY;

	GuiSlash(boolean golden, double seconds, int maxStrokes, int maxPoints){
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
		}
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

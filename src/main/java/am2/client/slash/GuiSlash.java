package am2.client.slash;

import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import am2.spell.slash.SlashRules;
import am2.spell.slash.SlashTargets;
import am2.cinematics.client.GoldenPose;
import am2.cinematics.scene.Pose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import org.lwjgl.input.Mouse;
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
	/** The button was pressed before the camera had arrived. */
	private boolean waiting;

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
		if (start == 0){
			start = System.nanoTime();
			if (golden) sound("slash.golden.open", 0.8F, 1.0F);
		}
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
		if (waiting && SlashCamera.settled()){
			waiting = false;
			if (Mouse.isButtonDown(0)) mouseClicked(mx, my, 0);
		}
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
			float shown = (float)SlashShapes.easeOut(elapsed() / 0.25D);
			t.setColorRGBA_F(0.10F * tint[0], 0.10F * tint[1], 0.10F * tint[2], (golden ? 0.20F : 0.28F) * shown);
			t.addVertex(0, height, zLevel);
			t.addVertex(width, height, zLevel);
			t.addVertex(width, 0, zLevel);
			t.addVertex(0, 0, zLevel);
			t.draw();
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			mc.renderEngine.bindTexture(SlashClient.VIGNETTE);
			t.startDrawingQuads();
			t.setColorRGBA_F(0.22F * tint[0], 0.22F * tint[1], 0.22F * tint[2], golden ? 0.7F * shown : shown);
			t.addVertexWithUV(0, height, zLevel, 0, 1);
			t.addVertexWithUV(width, height, zLevel, 1, 1);
			t.addVertexWithUV(width, 0, zLevel, 1, 0);
			t.addVertexWithUV(0, 0, zLevel, 0, 0);
			t.draw();
			// the lines, as light, with a star where the blade is now
			SlashDraw.additive();
			mc.renderEngine.bindTexture(SlashClient.FLARE);
			t.startDrawingQuads();
			for (List<float[]> stroke : strokes) line(t, stroke, false);
			if (current != null) line(t, current, true);
			t.draw();
			if (current != null){
				mc.renderEngine.bindTexture(SlashClient.FLASH);
				double size = height * (golden ? 0.10D : 0.07D) * (0.85D + 0.15D * Math.sin(elapsed() * 40.0D));
				t.startDrawingQuads();
				SlashDraw.colour(t, tint, 0.8D, 1.0D);
				t.addVertexWithUV(mouseX - size, mouseY + size, zLevel, 0, 1);
				t.addVertexWithUV(mouseX + size, mouseY + size, zLevel, 1, 1);
				t.addVertexWithUV(mouseX + size, mouseY - size, zLevel, 1, 0);
				t.addVertexWithUV(mouseX - size, mouseY - size, zLevel, 0, 0);
				t.draw();
			}
			SlashDraw.normal();
			marks();
			if (golden) SlashScreen.bars(width, height, shown);
		} finally {
			GL11.glPopAttrib();
		}
		GL11.glColor4f(1, 1, 1, 1);
		String hint = StatCollector.translateToLocal(golden ? "am2.slash.hintGolden" : "am2.slash.hint");
		int y = golden ? (int)(height * 0.075D) + 6 : 14;
		drawCenteredString(fontRendererObj, hint, width / 2, y, 0xFFFFFF);
		for (Object part : fontRendererObj.listFormattedStringToWidth(StatCollector.translateToLocal("am2.slash.hintKeys"), (int)(width * 0.7D))){
			y += 11;
			drawCenteredString(fontRendererObj, (String)part, width / 2, y, 0xBBBBBB);
		}
		int bar = (int)(width * 0.4D), left = (width - bar) / 2;
		double left01 = Math.max(0.0D, 1.0D - elapsed() / seconds);
		// the time left closes in from both sides, in the colour of the cut
		int low = golden ? (int)(height * 0.925D) - 8 : height - 20, half = (int)(bar * left01 / 2.0D);
		int colour = 0xDD000000 | (int)(255 * (0.4F + 0.6F * tint[0])) << 16 | (int)(255 * (0.4F + 0.6F * tint[1])) << 8 | (int)(255 * (0.4F + 0.6F * tint[2]));
		drawRect(left, low, left + bar, low + 2, 0x66000000);
		drawRect(width / 2 - half, low, width / 2 + half, low + 2, colour);
	}

	/** One brush stroke: thin where it began, thick where the hand is; a finished one is a blade, thin at both ends. */
	private void line(Tessellator t, List<float[]> stroke, boolean live){
		List<float[]> all = stroke;
		if (live){
			float[] last = stroke.get(stroke.size() - 1);
			all = new ArrayList<float[]>(stroke);
			if (Math.abs(last[0] - mouseX) + Math.abs(last[1] - mouseY) > 1) all.add(new float[]{mouseX, mouseY});
		}
		int n = all.size();
		if (n < 2) return;
		double[] thick = new double[n];
		for (int i = 0; i < n; i++){
			double f = i / (double)(n - 1);
			thick[i] = height * (golden ? 0.011D : 0.008D) * (live ? 0.15D + 0.85D * Math.sqrt(f) : 0.12D + 0.88D * Math.pow(Math.sin(Math.PI * f), 0.6D));
		}
		SlashDraw.colour(t, tint, 0.0D, 0.9D);
		brush(t, all, thick, 3.4D);
		SlashDraw.colour(t, tint, 1.0D, 1.0D);
		brush(t, all, thick, 1.0D);
	}

	private void brush(Tessellator t, List<float[]> points, double[] thick, double times){
		int n = points.size();
		double[] before = null;
		for (int i = 0; i < n; i++){
			float[] a = points.get(Math.max(0, i - 1)), p = points.get(i), b = points.get(Math.min(n - 1, i + 1));
			double dx = b[0] - a[0], dy = b[1] - a[1], length = Math.max(1.0E-3D, Math.sqrt(dx * dx + dy * dy)), half = thick[i] * times;
			double[] now = {p[0] + dy / length * half, p[1] - dx / length * half, p[0] - dy / length * half, p[1] + dx / length * half};
			if (before != null){
				t.addVertexWithUV(before[0], before[1], zLevel, 0, 0);
				t.addVertexWithUV(before[2], before[3], zLevel, 0, 1);
				t.addVertexWithUV(now[2], now[3], zLevel, 1, 1);
				t.addVertexWithUV(now[0], now[1], zLevel, 1, 0);
			}
			before = now;
		}
	}

	@Override
	protected void mouseClicked(int x, int y, int button){
		if (button != 0 || current != null || strokes.size() >= maxStrokes) return;
		if (golden && !SlashCamera.settled()){
			waiting = true;
			return;
		}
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
			if (golden) sound("slash.golden.draw", 0.42F, 0.6F + 0.4F * pitch);
			else mc.getSoundHandler().playSound(PositionedSoundRecord.func_147674_a(new ResourceLocation("arsmagica2", "slash.draw"), pitch));
		}
	}

	/** At the ear of the player, at the volume asked for: the sounds the game keeps for its screens are played at a quarter of it. */
	private void sound(String name, float volume, float pitch){
		if (mc.thePlayer == null) return;
		mc.getSoundHandler().playSound(new PositionedSoundRecord(new ResourceLocation("arsmagica2", name), volume, pitch, (float)mc.thePlayer.posX, (float)mc.thePlayer.posY, (float)mc.thePlayer.posZ));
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
		double tan = SlashRules.tanHalf(mc.gameSettings.fovSetting), back = golden ? SlashCamera.back() : 0;
		double[] from = eye;
		if (back > 0){
			double[] c = SlashRules.camera(mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch, back, SlashCamera.lift());
			from = new double[]{eye[0] + c[0], eye[1] + c[1], eye[2] + c[2]};
		}
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		GL11.glLineWidth(2.0F);
		double pulse = 0.75D + 0.25D * Math.sin(elapsed() * 12.0D);
		for (Object o : mc.theWorld.loadedEntityList){
			if (!(o instanceof EntityLivingBase) || o == mc.thePlayer) continue;
			EntityLivingBase e = (EntityLivingBase)o;
			if (e.isDead || e.getHealth() <= 0 || SlashTargets.tamed(e) || e.getDistance(eye[0], eye[1], eye[2]) > far + 2.0D) continue;
			double[] seen = SlashRules.project(forward, right, up, tan, e.posX - from[0], e.posY + e.height / 2 - from[1], e.posZ - from[2], Math.max(e.width, e.height) / 2.0D);
			boolean hit = false;
			for (double[][] stroke : drawn) hit |= SlashRules.crosses(stroke[0], stroke[1], stroke[0].length, aspect, seen, near + back, far + back);
			if (!hit) continue;
			double px = ((seen[0] / aspect + 1.0D) / 2.0D) * width, py = ((1.0D - seen[1]) / 2.0D) * height, radius = Math.max(8.0D, Math.min(120.0D, seen[2] * height / 2.0D));
			GL11.glColor4f(0.35F + 0.65F * tint[0], 0.35F + 0.65F * tint[1], 0.35F + 0.65F * tint[2], (float)pulse);
			// four arcs that turn and close in on what will be cut
			double turn = elapsed() * 1.6D, grip = radius * (1.0D + 0.08D * Math.sin(elapsed() * 9.0D));
			for (int arc = 0; arc < 4; arc++){
				GL11.glBegin(GL11.GL_LINE_STRIP);
				for (int i = 0; i <= 6; i++){
					double a = turn + Math.PI / 2 * arc + Math.PI / 3 * i / 6;
					GL11.glVertex2d(px + Math.cos(a) * grip, py + Math.sin(a) * grip);
				}
				GL11.glEnd();
				double a = turn + Math.PI / 2 * arc - Math.PI / 12;
				GL11.glBegin(GL11.GL_LINES);
				GL11.glVertex2d(px + Math.cos(a) * grip * 0.8D, py + Math.sin(a) * grip * 0.8D);
				GL11.glVertex2d(px + Math.cos(a) * grip * 1.25D, py + Math.sin(a) * grip * 1.25D);
				GL11.glEnd();
			}
		}
		GL11.glLineWidth(1.0F);
		GL11.glColor4f(1, 1, 1, 1);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
	}

	/** The arm of the caster follows the line while it is drawn. */
	boolean pose(Pose.Key k){
		if (!golden || sent) return false;
		double x = Math.max(-1.0D, Math.min(1.0D, 2.0D * mouseX / Math.max(1, width) - 1.0D)), y = Math.max(-1.0D, Math.min(1.0D, 1.0D - 2.0D * mouseY / Math.max(1, height)));
		GoldenPose.aim(k, elapsed() * 20.0D, x, y, current != null);
		return true;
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
		if (golden && !cancelled) SlashScreen.bars();
		if (golden) SlashCamera.release(!cancelled && !strokes.isEmpty());
		Minecraft mc = Minecraft.getMinecraft();
		// the connection was lost while drawing: there is no player any more and nobody to send it to
		if (mc.thePlayer == null || mc.theWorld == null) return;
		writer.add((float)mc.displayWidth / Math.max(1, mc.displayHeight)).add(mc.gameSettings.fovSetting);
		if (golden) writer.add((float)SlashCamera.back()).add((float)SlashCamera.lift());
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

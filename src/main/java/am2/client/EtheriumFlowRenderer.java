package am2.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import am2.network.AMDataReader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.opengl.GL11;

/**
 * Shows Etherium on its way: a beam along the conduits from where it is stored to the machine or battery drawing
 * it, with pulses running towards it. A crafting altar also gets how much of the amount asked for has arrived.
 */
public class EtheriumFlowRenderer {
	private static final long HOLD = 1500L;
	private static final double WIDTH = 0.045D, PULSE = 0.11D, SPACING = 1.4D, SPEED = 5.0D, RANGE = 48.0D;

	private static final class Flow {
		int x, y, z, type;
		float arrived, needed;
		/** From the source to the altar; just the altar when nothing is supplying it. */
		double[][] points;
		long until;
		World world;
	}

	private static final Map<String, Flow> FLOWS = new ConcurrentHashMap<String, Flow>();

	/** ETHERIUM_FLOW packet. */
	public static void onPacket(AMDataReader data){
		Flow flow = new Flow();
		flow.x = data.getInt();
		flow.y = data.getInt();
		flow.z = data.getInt();
		flow.type = data.getByte();
		flow.arrived = data.getFloat();
		flow.needed = data.getFloat();
		int count = data.getByte();
		flow.points = new double[count + 1][];
		flow.points[count] = new double[]{flow.x + 0.5D, flow.y + 0.5D, flow.z + 0.5D};
		// the packet lists the path from the altar outwards
		for (int i = count - 1; i >= 0; i--)
			flow.points[i] = new double[]{data.getInt() + 0.5D, data.getInt() + 0.5D, data.getInt() + 0.5D};
		flow.until = Minecraft.getSystemTime() + HOLD;
		flow.world = Minecraft.getMinecraft().theWorld;
		// an altar has one counter; anything else may draw several kinds at once
		FLOWS.put(flow.x + "," + flow.y + "," + flow.z + "," + (flow.needed > 0 ? 0 : flow.type), flow);
	}

	@SubscribeEvent
	public void onRenderWorld(RenderWorldLastEvent event){
		if (FLOWS.isEmpty()) return;
		Minecraft mc = Minecraft.getMinecraft();
		long now = Minecraft.getSystemTime();
		for (Map.Entry<String, Flow> entry : FLOWS.entrySet()){
			Flow flow = entry.getValue();
			if (flow.until < now || flow.world != mc.theWorld){
				FLOWS.remove(entry.getKey());
				continue;
			}
			if (mc.thePlayer.getDistanceSq(flow.x, flow.y, flow.z) > RANGE * RANGE) continue;
			if (flow.points.length > 1) drawLine(flow, now / 1000.0D);
			if (flow.needed > 0) drawCount(flow);
		}
	}

	/** The colours Ars Magica gives each kind: light aqua, neutral blue, dark red. */
	private static float[] colour(int type){
		if (type == 1) return new float[]{0.45F, 0.95F, 1F};
		if (type == 2) return new float[]{0.35F, 0.50F, 1F};
		if (type == 4) return new float[]{0.90F, 0.18F, 0.28F};
		return new float[]{0.65F, 0.65F, 0.65F};
	}

	private static void drawLine(Flow flow, double time){
		float[] colour = colour(flow.type);
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_LIGHTING_BIT
				| GL11.GL_CURRENT_BIT);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glDepthMask(false);
		GL11.glPushMatrix();
		GL11.glTranslated(-RenderManager.renderPosX, -RenderManager.renderPosY, -RenderManager.renderPosZ);
		Tessellator tessellator = Tessellator.instance;

		// a pale core inside a glow that swells in waves towards the destination, then the pulses
		float[] core = {colour[0] * 0.7F + 0.3F, colour[1] * 0.7F + 0.3F, colour[2] * 0.7F + 0.3F};
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		tessellator.startDrawingQuads();
		for (int i = 1; i < flow.points.length; i++){
			sheath(tessellator, flow.points[i - 1], flow.points[i], time, colour);
			ribbon(tessellator, flow.points[i - 1], flow.points[i], WIDTH, core, 0.9F);
		}
		tessellator.draw();

		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		double yaw = Math.toRadians(RenderManager.instance.playerViewY);
		double pitch = Math.toRadians(RenderManager.instance.playerViewX);
		double[] right = {Math.cos(yaw), 0, Math.sin(yaw)};
		double[] up = {-Math.sin(yaw) * Math.sin(pitch), Math.cos(pitch), Math.cos(yaw) * Math.sin(pitch)};
		float[] bright = {(colour[0] + 1F) / 2, (colour[1] + 1F) / 2, (colour[2] + 1F) / 2};
		tessellator.startDrawingQuads();
		double offset = time * SPEED % SPACING;
		for (int i = 1; i < flow.points.length; i++){
			double[] a = flow.points[i - 1], b = flow.points[i];
			double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
			double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
			// the spacing carries over the joints, so a pulse turns the corner and goes on
			for (; offset < length; offset += SPACING){
				double[] at = {a[0] + dx * offset / length, a[1] + dy * offset / length, a[2] + dz * offset / length};
				diamond(tessellator, at, right, up, PULSE, bright, 0.9F);
				diamond(tessellator, at, right, up, PULSE * 2.2D, colour, 0.3F);
			}
			offset -= length;
		}
		tessellator.draw();

		GL11.glPopMatrix();
		GL11.glDepthMask(true);
		GL11.glPopAttrib();
	}

	private static void sheath(Tessellator tessellator, double[] a, double[] b, double time, float[] colour){
		double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
		int pieces = Math.max(1, Math.min(32, (int)(Math.sqrt(dx * dx + dy * dy + dz * dz) * 3)));
		double[] from = a;
		for (int i = 1; i <= pieces; i++){
			double[] to = {a[0] + dx * i / pieces, a[1] + dy * i / pieces, a[2] + dz * i / pieces};
			double wave = Math.sin(i * 1.1D - time * 9.0D);
			ribbon(tessellator, from, to, WIDTH * (3.2D + 0.9D * wave), colour, (float)(0.26D + 0.1D * wave));
			from = to;
		}
	}

	/** A flat strip between two world points, turned to face the camera. */
	private static void ribbon(Tessellator tessellator, double[] a, double[] b, double width, float[] colour, float alpha){
		double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
		double cx = a[0] - RenderManager.renderPosX, cy = a[1] - RenderManager.renderPosY, cz = a[2] - RenderManager.renderPosZ;
		double sx = dy * cz - dz * cy, sy = dz * cx - dx * cz, sz = dx * cy - dy * cx;
		double length = Math.sqrt(sx * sx + sy * sy + sz * sz);
		if (length < 1.0E-6D) return;
		sx *= width / length;
		sy *= width / length;
		sz *= width / length;
		tessellator.setColorRGBA_F(colour[0], colour[1], colour[2], alpha);
		tessellator.addVertex(a[0] - sx, a[1] - sy, a[2] - sz);
		tessellator.addVertex(a[0] + sx, a[1] + sy, a[2] + sz);
		tessellator.addVertex(b[0] + sx, b[1] + sy, b[2] + sz);
		tessellator.addVertex(b[0] - sx, b[1] - sy, b[2] - sz);
	}

	private static void diamond(Tessellator tessellator, double[] at, double[] right, double[] up, double size,
			float[] colour, float alpha){
		tessellator.setColorRGBA_F(colour[0], colour[1], colour[2], alpha);
		tessellator.addVertex(at[0] + right[0] * size, at[1] + right[1] * size, at[2] + right[2] * size);
		tessellator.addVertex(at[0] + up[0] * size, at[1] + up[1] * size, at[2] + up[2] * size);
		tessellator.addVertex(at[0] - right[0] * size, at[1] - right[1] * size, at[2] - right[2] * size);
		tessellator.addVertex(at[0] - up[0] * size, at[1] - up[1] * size, at[2] - up[2] * size);
	}

	/** "12,500 / 25,000" just under the altar, readable from any side. */
	private static void drawCount(Flow flow){
		FontRenderer font = Minecraft.getMinecraft().fontRenderer;
		String text = String.format("%,d / %,d", (int)Math.min(flow.arrived, flow.needed), (int)flow.needed);
		if (flow.points.length == 1) text = text + " - " + StatCollector.translateToLocal("am2.etherium.nosource");
		float[] colour = colour(flow.type);
		int rgb = (int)((colour[0] + 1F) * 127) << 16 | (int)((colour[1] + 1F) * 127) << 8 | (int)((colour[2] + 1F) * 127);

		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_CURRENT_BIT);
		GL11.glPushMatrix();
		GL11.glTranslated(flow.x + 0.5D - RenderManager.renderPosX, flow.y - 0.35D - RenderManager.renderPosY,
				flow.z + 0.5D - RenderManager.renderPosZ);
		GL11.glRotatef(-RenderManager.instance.playerViewY, 0F, 1F, 0F);
		GL11.glRotatef(RenderManager.instance.playerViewX, 1F, 0F, 0F);
		GL11.glScalef(-0.022F, -0.022F, 0.022F);
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_DEPTH_TEST);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		font.drawStringWithShadow(text, -font.getStringWidth(text) / 2, 0, 0xFF000000 | rgb);
		GL11.glPopMatrix();
		GL11.glPopAttrib();
	}
}

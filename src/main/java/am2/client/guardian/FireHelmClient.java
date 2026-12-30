package am2.client.guardian;

import am2.armor.fire.FireHelm;
import am2.armor.fire.FireHelmRules;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderBlockOverlayEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import org.lwjgl.opengl.GL11;

/** What the wearer of the Fire Guardian's helm sees through it: their furnace as a flame beside the hotbar, clear lava, and no fire in their eyes. */
public final class FireHelmClient {
	private static final double SLOW = 0.12D;
	private double shown;

	private static ItemStack worn(){
		return FireHelm.worn(Minecraft.getMinecraft().thePlayer);
	}

	@SubscribeEvent
	public void burning(RenderBlockOverlayEvent event){
		if (event.overlayType == RenderBlockOverlayEvent.OverlayType.FIRE && FireHelm.worn(event.player) != null) event.setCanceled(true);
	}

	@SubscribeEvent
	public void fog(EntityViewRenderEvent.FogDensity event){
		if (event.block.getMaterial() != Material.lava || event.entity != Minecraft.getMinecraft().thePlayer || worn() == null) return;
		GL11.glFogi(GL11.GL_FOG_MODE, GL11.GL_EXP);
		event.density = 0.06F;
		event.setCanceled(true);
	}

	/** A flame that grows with the heat, over a coal that is alight while the helm can still save its wearer. */
	@SubscribeEvent
	public void gauge(RenderGameOverlayEvent.Post event){
		if (event.type != RenderGameOverlayEvent.ElementType.HOTBAR) return;
		ItemStack stack = worn();
		if (stack == null){
			shown = 0;
			return;
		}
		double heat = FireHelm.heat(stack), x = event.resolution.getScaledWidth() / 2 + 103, y = event.resolution.getScaledHeight() - 5;
		shown += (heat - shown) * SLOW;
		int hue = FireHelm.hue(stack);
		float[][] ink = FireInk.of(hue);
		boolean spent = FireHelm.spent(stack);
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT);
		try {
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glShadeModel(GL11.GL_SMOOTH);
			GuardianDraw.normal();
			Tessellator t = Tessellator.instance;
			// the shape of a full one behind, and the mark a breath needs
			flame(t, x, y, 1.0D, new float[][]{{0, 0, 0}}, 0.45D, 0);
			if (shown > 0.03D) flame(t, x, y, 0.25D + 0.75D * shown, ink, 1, FireInk.frame());
			double mark = y - 19 * (0.25D + 0.75D * FireHelmRules.BREATH_COST / FireHelmRules.MOST);
			t.startDrawingQuads();
			GuardianDraw.colour(t, GuardianDraw.WHITE, 1, heat * FireHelmRules.MOST >= FireHelmRules.BREATH_COST ? 0.9D : 0.35D);
			t.addVertex(x - 7, mark + 0.5D, 0);
			t.addVertex(x - 5, mark + 0.5D, 0);
			t.addVertex(x - 5, mark - 0.5D, 0);
			t.addVertex(x - 7, mark - 0.5D, 0);
			float[] coal = spent ? FireInk.ASH : ink[2];
			GuardianDraw.colour(t, new float[]{0.04F, 0.02F, 0.03F}, 0, 0.95D);
			diamond(t, x, y, 3.4D);
			GuardianDraw.colour(t, coal, 0, 1);
			diamond(t, x, y, 2.3D);
			t.draw();
		} finally {
			GL11.glPopAttrib();
			GL11.glColor4f(1, 1, 1, 1);
		}
	}

	private static void diamond(Tessellator t, double x, double y, double r){
		t.addVertex(x - r, y, 0);
		t.addVertex(x, y + r, 0);
		t.addVertex(x + r, y, 0);
		t.addVertex(x, y - r, 0);
	}

	private static void flame(Tessellator t, double x, double y, double size, float[][] ink, double alpha, long frame){
		if (ink.length > 1 && FireSheet.ready()){
			FireInk fire = new FireInk(false, 16);
			fire.flame(x, y + 1, 0, new double[]{1, 0, 0}, new double[]{0, -1, 0}, 4.2D * (0.5D + 0.5D * size), 20 * size, 0);
			fire.draw(t, ink, alpha);
			return;
		}
		double[] side = {1, 0, 0}, up = {0, -1, 0};
		double lean = frame == 0 ? 0 : (GuardianShapes.hash(frame, 1, 71) - 0.5D) * 5;
		for (int i = 0; i < ink.length; i++){
			double k = 1 - 0.24D * i;
			t.startDrawingQuads();
			GuardianDraw.colour(t, ink[i], 0, alpha);
			GuardianDraw.flame(t, new double[]{x, y, 0}, side, up, 4.6D * k * (0.5D + 0.5D * size), 19 * size * k, lean * k);
			t.draw();
		}
	}
}

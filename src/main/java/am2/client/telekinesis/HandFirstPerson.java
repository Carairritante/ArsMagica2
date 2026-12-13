package am2.client.telekinesis;

import am2.AMCore;
import am2.items.ItemSpellBook;
import am2.spell.SpellUtils;
import am2.spell.telekinesis.ArcaneHand;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;

/**
 * The player's own arm with the Arcane Hand, drawn in place of the held spell: resting with a faint aura,
 * reaching out while the spell is used, straining under the weight and shoving at a throw. The aura wraps the
 * arm; where the fist ends up on the screen is remembered, so the tether leaves from it.
 */
public final class HandFirstPerson {
	/** Middle of the fist and of the arm, in the arm model's own space. */
	private static final float FIST_X = -0.44F, FIST_Y = 0.74F, ARM_X = -0.38F, ARM_Y = 0.45F;

	private static double raise, grip, weight, last;
	private static double thrownAt = -100, grabbedAt = -100;
	private static boolean wasHolding;
	/** The fist on screen (normalised device coordinates) and when it was drawn. */
	private static double screenX, screenY, screenAt = -100;

	private static final FloatBuffer MODEL = BufferUtils.createFloatBuffer(16), PROJECTION = BufferUtils.createFloatBuffer(16),
			ENV = BufferUtils.createFloatBuffer(4);

	private HandFirstPerson(){}

	static void thrown(){
		thrownAt = HandAura.now();
	}

	/** The fist's place on screen this frame or the last, or null when the arm is not being drawn. */
	static double[] fist(){
		return HandAura.now() - screenAt < 0.25D ? new double[]{screenX, screenY} : null;
	}

	/**
	 * Draws the arm in place of the held item, from the item renderer.
	 *
	 * @return false when this item is not drawn as the Arcane Hand now
	 */
	public static boolean render(ItemStack held){
		Minecraft mc = Minecraft.getMinecraft();
		EntityClientPlayerMP player = mc.thePlayer;
		if (player == null || mc.gameSettings.thirdPersonView != 0 || !AMCore.config.telekinesisHand()) return false;
		// the drawn stack may lag a tick behind the one in use, so the item is compared
		boolean using = player.isUsingItem() && player.getItemInUse() != null && player.getItemInUse().getItem() == held.getItem();
		// a closed spell book keeps its own look; it becomes the hand while the spell is cast
		if (held.getItem() instanceof ItemSpellBook && !using) return false;
		if (!HandClient.isHandSpell(held)) return false;
		double now = HandAura.now(), dt = Math.max(0, Math.min(0.1D, now - last));
		last = now;
		boolean holding = HandClient.holds(player);
		if (holding && !wasHolding) grabbedAt = now;
		wasHolding = holding;
		raise = HandPose.approach(raise, using ? 1 : 0, 12.0D, dt);
		grip = HandPose.approach(grip, holding ? 1 : 0, 9.0D, dt);
		weight = HandPose.approach(weight, holding ? HandClient.weight(player) : 0, 5.0D, dt);
		double[] pose = HandPose.offsets(raise, grip, weight, now, now - thrownAt, now - grabbedAt);
		int colour = colour(held);

		GL11.glPushMatrix();
		try {
			// back from the held item's space to the space vanilla draws the empty hand in
			GL11.glTranslatef(0.5F, 0.5F, 0.5F);
			if (player.getItemInUseCount() > 0 && held.getItemUseAction() == EnumAction.block){
				GL11.glRotatef(-60.0F, 0.0F, 1.0F, 0.0F);
				GL11.glRotatef(80.0F, 1.0F, 0.0F, 0.0F);
				GL11.glRotatef(-30.0F, 0.0F, 1.0F, 0.0F);
				GL11.glTranslatef(0.5F, -0.2F, 0.0F);
			}
			GL11.glScalef(2.5F, 2.5F, 2.5F);
			GL11.glTranslatef(0.05657F, -0.08F, 0.05657F);
			// the gesture, in camera axes
			GL11.glRotatef(-45.0F, 0.0F, 1.0F, 0.0F);
			GL11.glTranslated(pose[0], pose[1], pose[2]);
			GL11.glRotated(pose[3], 1.0D, 0.0D, 0.0D);
			GL11.glRotated(pose[4], 0.0D, 1.0D, 0.0D);
			GL11.glRotatef(45.0F, 0.0F, 1.0F, 0.0F);
			// the vanilla empty hand
			GL11.glTranslatef(-1.0F, 3.6F, 3.5F);
			GL11.glRotatef(120.0F, 0.0F, 0.0F, 1.0F);
			GL11.glRotatef(200.0F, 1.0F, 0.0F, 0.0F);
			GL11.glRotatef(-135.0F, 0.0F, 1.0F, 0.0F);
			GL11.glTranslatef(5.6F, 0.0F, 0.0F);
			boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
			GL11.glDisable(GL11.GL_BLEND);
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
			arm(mc, player);
			if (blend) GL11.glEnable(GL11.GL_BLEND);
			remember(now);
			if (!AMCore.config.NoGFX()) aura(mc, player, colour, now, 0.30D + 0.25D * raise + 0.45D * grip);
		} finally {
			GL11.glPopMatrix();
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		}
		return true;
	}

	private static int colour(ItemStack held){
		ItemStack spell = held;
		if (spell.getItem() instanceof ItemSpellBook) spell = ((ItemSpellBook)spell.getItem()).GetActiveItemStack(spell);
		return spell != null && spell.hasTagCompound() ? ArcaneHand.color(SpellUtils.instance.constructSpellStack(spell)) : ArcaneHand.DEFAULT_COLOR;
	}

	private static void arm(Minecraft mc, EntityClientPlayerMP player){
		mc.renderEngine.bindTexture(player.getLocationSkin());
		Render render = RenderManager.instance.getEntityRenderObject(player);
		try {
			if (render instanceof RenderPlayer) ((RenderPlayer)render).renderFirstPersonArm(player);
		} catch (RuntimeException e){
			// a model mod's own arm may refuse this pose: the fist is drawn without it
			am2.LogHelper.warn("Arcane Hand: first person arm not drawn: %s", e.toString());
		}
	}

	/** Where the fist is drawn: through the hand's own matrices, to normalised device coordinates. */
	private static void remember(double now){
		MODEL.clear();
		PROJECTION.clear();
		GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MODEL);
		GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, PROJECTION);
		double[] eye = transform(MODEL, FIST_X, FIST_Y, 0, 1);
		double[] clip = transform(PROJECTION, eye[0], eye[1], eye[2], eye[3]);
		if (clip[3] > 1.0e-4D){
			screenX = clip[0] / clip[3];
			screenY = clip[1] / clip[3];
			screenAt = now;
		}
	}

	/** A column-major OpenGL matrix times a point. */
	private static double[] transform(FloatBuffer m, double x, double y, double z, double w){
		double[] out = new double[4];
		for (int row = 0; row < 4; row++)
			out[row] = m.get(row) * x + m.get(4 + row) * y + m.get(8 + row) * z + m.get(12 + row) * w;
		return out;
	}

	private static void aura(Minecraft mc, EntityClientPlayerMP player, int colour, double t, double strength){
		float r = ((colour >> 16) & 255) / 255F, g = ((colour >> 8) & 255) / 255F, b = (colour & 255) / 255F;
		float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
		MODEL.clear();
		GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MODEL);
		double[] fist = transform(MODEL, FIST_X, FIST_Y + 0.04D, 0, 1);
		GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
		try {
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
			GL11.glDepthMask(false);
			GL11.glAlphaFunc(GL11.GL_GREATER, 0.004F);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			// shells hugging the arm: its own shape, bigger, in one colour
			double pulse = 0.85D + 0.15D * Math.sin(t * 6.0D);
			HandAura.flat(ENV, r, g, b, (float)(0.24D * strength * pulse));
			shell(mc, player, 1.13F);
			HandAura.flat(ENV, r, g, b, (float)(0.10D * strength * (1.7D - pulse)));
			shell(mc, player, 1.30F);
			HandAura.unflat();
			// bands winding up the arm towards the fist
			mc.renderEngine.bindTexture(HandAura.STRAND);
			Tessellator tess = Tessellator.instance;
			tess.startDrawingQuads();
			for (int band = 0; band < 3; band++){
				int steps = 26;
				for (int k = 0; k < steps; k++){
					double s = k / (double)steps, n = (k + 1) / (double)steps;
					double[] a = winding(s, t, band), c = winding(n, t, band);
					double flow = 0.55D + 0.45D * Math.sin(s * 11.0D - t * 12.0D + band);
					tess.setColorRGBA_F(r * 0.7F + 0.3F, g * 0.7F + 0.3F, b * 0.7F + 0.3F,
							(float)Math.max(0, Math.min(1, strength * flow * (0.25D + 0.75D * s))));
					tess.addVertexWithUV(a[0], a[1] - 0.022D, a[2], 0, 0);
					tess.addVertexWithUV(a[0], a[1] + 0.022D, a[2], 1, 0);
					tess.addVertexWithUV(c[0], c[1] + 0.022D, c[2], 1, 1);
					tess.addVertexWithUV(c[0], c[1] - 0.022D, c[2], 0, 1);
				}
			}
			tess.draw();
			// the glow in the palm and sparks around it, facing the screen
			GL11.glPushMatrix();
			GL11.glLoadIdentity();
			GL11.glDisable(GL11.GL_DEPTH_TEST);
			mc.renderEngine.bindTexture(HandAura.GLOW);
			tess.startDrawingQuads();
			sprite(tess, fist[0], fist[1], fist[2], 0.12D + 0.08D * grip + 0.015D * Math.sin(t * 9.0D), r, g, b, 0.42D * strength);
			sprite(tess, fist[0], fist[1], fist[2], 0.045D + 0.025D * grip, r * 0.3F + 0.7F, g * 0.3F + 0.7F, b * 0.3F + 0.7F, 0.50D * strength);
			tess.draw();
			mc.renderEngine.bindTexture(HandAura.STAR);
			tess.startDrawingQuads();
			for (int k = 0; k < 6; k++){
				double angle = t * (2.4D + 1.6D * grip) + k * Math.PI / 3, reach = 0.13D + 0.04D * Math.sin(t * 5.0D + k * 2);
				sprite(tess, fist[0] + Math.cos(angle) * reach, fist[1] + Math.sin(angle) * reach * 0.65D, fist[2],
						0.018D + 0.008D * Math.sin(t * 11.0D + k), r * 0.4F + 0.6F, g * 0.4F + 0.6F, b * 0.4F + 0.6F, 0.9D * strength);
			}
			tess.draw();
			GL11.glPopMatrix();
		} finally {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
			GL11.glPopAttrib();
		}
	}

	private static void shell(Minecraft mc, EntityClientPlayerMP player, float size){
		GL11.glPushMatrix();
		GL11.glTranslatef(ARM_X, ARM_Y, 0.0F);
		GL11.glScalef(size, 1.0F + (size - 1.0F) * 0.35F, size);
		GL11.glTranslatef(-ARM_X, -ARM_Y, 0.0F);
		arm(mc, player);
		GL11.glPopMatrix();
	}

	private static double[] winding(double s, double t, int band){
		double angle = s * Math.PI * 3.0D - t * 5.0D + band * Math.PI * 2 / 3;
		double radius = 0.19D + 0.03D * Math.sin(s * 9.0D + t * 4.0D);
		// the arm leans a little: its middle line goes from the shoulder to the fist
		double x = -0.34D + (FIST_X + 0.34D) * s;
		return new double[]{x + Math.cos(angle) * radius, 0.12D + 0.68D * s, Math.sin(angle) * radius};
	}

	private static void sprite(Tessellator tess, double x, double y, double z, double half, float r, float g, float b, double alpha){
		tess.setColorRGBA_F(r, g, b, (float)Math.max(0, Math.min(1, alpha)));
		tess.addVertexWithUV(x - half, y - half, z, 0, 1);
		tess.addVertexWithUV(x + half, y - half, z, 1, 1);
		tess.addVertexWithUV(x + half, y + half, z, 1, 0);
		tess.addVertexWithUV(x - half, y + half, z, 0, 0);
	}
}

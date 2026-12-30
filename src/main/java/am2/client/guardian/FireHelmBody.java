package am2.client.guardian;

import am2.AMCore;
import am2.armor.fire.FireHelm;
import am2.armor.fire.FireHelmRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;
import org.lwjgl.opengl.GL11;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/**
 * Draws the Fire Guardian's helm: his own face as a war mask of basalt and gold, with his ears for horns and his mane of
 * fire behind. Like him it has no picture of its own: the boxes are the lines below, their skin is that of the game's
 * blocks, and the fire is FireInk. The hotter its furnace, the longer the mane; blue when it is full, a white star with a
 * crown of rays when it has just brought its wearer back. The gem on the brow is dark until it can do that again.
 * Everything is counted in dots of the head, y up from the neck and z forward.
 */
public final class FireHelmBody {
	private static final int LEAST = 9 << 4;
	/** The two kinds of plate: the dark behind the eyes, and lacquer, that takes the colour of the fire. */
	private static final int VOID = 0, LACQUER = 1;
	private static final FloatBuffer VIEW = ByteBuffer.allocateDirect(16 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
	/** What a turned box needs where GuardianModel expects a place on a texture. */
	private static final String NO_SKIN = new String(new char[24]).replace("\0", " 0");
	/** Of the mane: x, y, z, half its width, how tall, how much it leans back. */
	private static final double[][] MANE = {{0, 9.6D, -1.2D, 1.9D, 9.5D, 0.7D}, {1.7D, 9.0D, -2.4D, 1.7D, 8.5D, 1.0D}, {-1.7D, 9.0D, -2.4D, 1.7D, 8.5D, 1.0D}, {0, 8.6D, -4.2D, 2.0D, 10.5D, 1.5D},
			{2.9D, 7.2D, -4.4D, 1.8D, 9.0D, 1.7D}, {-2.9D, 7.2D, -4.4D, 1.8D, 9.0D, 1.7D}, {1.4D, 5.8D, -4.9D, 1.8D, 9.5D, 2.2D}, {-1.4D, 5.8D, -4.9D, 1.8D, 9.5D, 2.2D}, {3.2D, 4.2D, -4.7D, 1.5D, 7.5D, 2.4D}, {-3.2D, 4.2D, -4.7D, 1.5D, 7.5D, 2.4D}, {0, 3.4D, -5.2D, 1.7D, 8.0D, 2.8D}};

	private static GuardianModel model;

	private FireHelmBody(){}

	static GuardianModel build() throws IOException{
		StringBuilder s = new StringBuilder("bone head - 0 0 0\n");
		// ---- the bowl, its ridge, and the plates over the neck
		s.append("box head stone 0 6.9 -0.3 9.5 3.6 9.6 0 0 0\nbox head stone 0 4.2 -3.1 9.4 4.4 4.0 0 0 0\nbox head stone 0 8.8 -0.8 6.6 1.2 7.6 0 0 0\n");
		s.append("box head stone 0 9.7 2.2 1.7 1.6 3.4 -10 0 0\nbox head stone 0 10.0 -1.0 1.5 1.8 3.4 12 0 0\nbox head stone 0 9.0 -4.2 1.3 1.8 3.2 38 0 0\nbox head gold 0 10.3 0.6 0.7 1.2 5.4 0 0 0\n");
		s.append("box head plate1 0 2.4 -5.0 9.8 2.2 1.1 24 0 0\nbox head gold 0 1.3 -5.5 9.9 0.5 1.2 24 0 0\nbox head plate1 0 0.6 -5.9 10.4 2.0 1.1 32 0 0\nbox head gold 0 -0.4 -6.6 10.5 0.5 1.2 32 0 0\n");
		FireBody.both(s, "box headL plate1 4.9 1.4 -3.4 1.0 4.0 3.6 0 0 -12");
		// ---- the brow and its crest
		s.append("box head plate1 0 7.4 4.7 9.4 1.7 1.3 -12 0 0\nbox head gold 0 8.5 4.7 9.0 0.6 1.2 -12 0 0\n");
		FireBody.both(s, "box headL stone 2.6 6.5 5.0 5.2 1.3 1.2 0 14 16");
		s.append("box head gold 0 8.3 5.3 2.7 2.7 0.8 0 0 45\nbox head core 0 8.3 5.8 1.6 1.6 0.7 0 0 45\n");
		FireBody.both(s, "box headL gold 2.3 10.4 5.0 0.9 4.8 0.7 -8 0 -38");
		FireBody.both(s, "box headL gold 4.5 13.3 4.5 0.7 3.4 0.6 -10 0 -28");
		FireBody.both(s, "box headL crystal 5.6 15.7 4.0 0.45 2.2 0.45 -12 0 -22");
		// ---- the mask: a slit in the dark, eyes that slant, a snout with fangs
		s.append("box head plate0 0 4.8 3.7 8.4 3.0 1.5 0 0 0\n");
		FireBody.both(s, "box headL eye 2.3 4.9 4.6 2.7 0.95 0.5 0 0 17");
		s.append("box head stone 0 4.6 5.0 1.3 4.2 1.6 -10 0 0\nbox head gold 0 6.2 5.7 0.6 2.4 0.7 -14 0 0\nbox head stone 0 2.4 5.2 4.6 1.8 2.4 10 0 0\nbox head stone 0 3.3 5.9 2.6 0.9 2.0 16 0 0\n");
		s.append("box head core 0 1.2 4.7 4.0 1.2 1.4 0 0 0\nbox head stone 0 0.1 5.0 4.2 1.3 2.4 -8 0 0\nbox head stone 0 -0.6 6.0 1.6 1.7 0.9 16 0 0\n");
		FireBody.both(s, "box headL gold 1.5 1.3 6.2 0.6 1.7 0.6 -6 0 -4");
		FireBody.both(s, "box headL gold 0.6 0.9 6.2 0.45 1.0 0.5 0 0 0");
		FireBody.both(s, "box headL plate1 3.6 2.4 3.9 2.6 4.0 2.6 0 24 -6");
		FireBody.both(s, "box headL gold 4.3 3.6 4.3 0.5 3.6 2.4 0 24 -18");
		FireBody.both(s, "box headL plate1 4.9 3.0 0.8 1.1 5.6 5.4 0 0 -5");
		FireBody.both(s, "box headL crystal 5.4 2.2 2.0 0.4 2.6 0.7 0 0 -5");
		FireBody.both(s, "box headL crystal 5.4 2.6 0.6 0.4 2.6 0.7 0 0 -5");
		// ---- the ears of the Guardian, for horns
		FireBody.both(s, "box headL gold 5.2 6.4 -0.2 1.2 3.4 3.4 45 0 0");
		FireBody.both(s, "box headL core 5.8 6.4 -0.2 0.6 1.6 1.6 45 0 0");
		FireBody.both(s, "box headL stone 6.4 8.6 -1.4 2.3 5.0 2.8 -28 0 -34");
		FireBody.both(s, "box headL gold 7.2 9.9 -2.1 2.6 0.7 3.0 -28 0 -34");
		FireBody.both(s, "box headL stone 8.1 12.2 -3.7 1.8 4.8 2.1 -36 0 -18");
		FireBody.both(s, "box headL crystal 6.9 9.6 -0.6 1.1 4.4 0.7 -30 0 -30");
		FireBody.both(s, "box headL stone 8.7 15.8 -6.6 1.2 4.6 1.4 -46 0 -6");
		FireBody.both(s, "box headL crystal 8.6 18.6 -9.6 0.7 3.8 0.8 -54 0 6");
		StringBuilder out = new StringBuilder();
		for (String line : s.toString().split("\n")){
			// one bone for both sides
			line = line.replace("box headL ", "box head ").replace("box headR ", "box head ");
			out.append(line).append(line.startsWith("box") ? NO_SKIN : "").append('\n');
		}
		return GuardianModel.read(new BufferedReader(new StringReader(out.toString())));
	}

	private static GuardianModel model(){
		if (model == null){
			try {
				model = build();
			} catch (IOException e){
				throw new IllegalStateException(e);
			}
		}
		return model;
	}

	/** On someone's head, called from inside the drawing of their body: x to their left, y down, z back. */
	public static void worn(EntityLivingBase wearer, ItemStack stack, ModelRenderer head, boolean child, float scale){
		// the game draws every armour again for the glint and for the red of a wound: this one shows both by itself
		if (GL11.glGetInteger(GL11.GL_DEPTH_FUNC) == GL11.GL_EQUAL) return;
		GL11.glPushMatrix();
		if (child){
			GL11.glScalef(0.75F, 0.75F, 0.75F);
			GL11.glTranslatef(0, 16 * scale, 0);
		}
		GL11.glTranslatef(head.rotationPointX * scale, head.rotationPointY * scale, head.rotationPointZ * scale);
		GL11.glScalef(scale, -scale, -scale);
		double yaw = Math.toDegrees(head.rotateAngleY), pitch = Math.toDegrees(head.rotateAngleX);
		double[] turn = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(0, 0, 0), 1, -yaw), 0, pitch);
		// where the wind of their own running blows, as their body sees it
		double a = Math.toRadians(wearer.renderYawOffset), vx = wearer.posX - wearer.lastTickPosX, vy = wearer.posY - wearer.lastTickPosY, vz = wearer.posZ - wearer.lastTickPosZ;
		if (Math.abs(vx) + Math.abs(vy) + Math.abs(vz) > 6) vx = vy = vz = 0;
		double[] wind = {-(Math.cos(a) * vx + Math.sin(a) * vz), -Math.max(-1, Math.min(1, vy)), -(-Math.sin(a) * vx + Math.cos(a) * vz)};
		draw(turn, wind, FireHelm.heat(stack), FireHelm.hue(stack), FireHelm.spent(stack), wearer.hurtTime > 0 ? wearer.hurtTime / 10.0D : 0, wearer.getEntityId(), true);
		GL11.glPopMatrix();
	}

	/** As an item: in the inventory, in a hand, or lying on the ground. Lit as if it were half full, so that it is seen. */
	public static void item(ItemRenderType type, ItemStack stack){
		GL11.glPushMatrix();
		double size;
		switch (type){
		case INVENTORY:
			// back from how Forge holds a block there to the slot itself: 16 wide, y down
			GL11.glRotatef(-45, 0, 1, 0);
			GL11.glRotatef(-210, 1, 0, 0);
			GL11.glScalef(1, 1, -1);
			GL11.glTranslatef(-1, -0.5F, -1);
			GL11.glScaled(0.1D, 0.1D, 0.1D);
			GL11.glTranslatef(2, -3, 0);
			size = 0.70D;
			GL11.glTranslated(8.0D, 12.6D, 8.0D);
			GL11.glScaled(size, -size, size);
			GL11.glRotatef(-12, 1, 0, 0);
			GL11.glRotatef(24, 0, 1, 0);
			break;
		case ENTITY:
			size = 1 / 18.0D;
			GL11.glTranslated(0, 0.05D, 0);
			GL11.glScaled(size, size, size);
			break;
		case EQUIPPED_FIRST_PERSON:
			size = 1 / 24.0D;
			GL11.glTranslated(0.35D, 0.75D, 0.45D);
			GL11.glRotatef(-75, 0, 1, 0);
			GL11.glScaled(size, size, size);
			break;
		default:
			size = 1 / 18.0D;
			GL11.glTranslated(0.55D, 0.35D, 0.5D);
			GL11.glRotatef(135, 0, 1, 0);
			GL11.glScaled(size, size, size);
			break;
		}
		draw(GuardianShapes.at(0, 0, 0), new double[3], Math.max(0.35D, FireHelm.heat(stack)), FireHelm.hue(stack), FireHelm.spent(stack), 0, 0, type != ItemRenderType.INVENTORY);
		GL11.glPopMatrix();
	}

	/** The camera in the dots of the head, and what is right and up for it. */
	private static double[][] camera(){
		VIEW.clear();
		GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, VIEW);
		double[][] r = new double[3][3];
		double size = 0;
		for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) r[i][j] = VIEW.get(j * 4 + i);
		for (int j = 0; j < 3; j++) size += r[2][j] * r[2][j];
		double[] eye = new double[3];
		for (int j = 0; j < 3; j++) for (int i = 0; i < 3; i++) eye[j] -= r[i][j] * VIEW.get(12 + i) / Math.max(1.0E-9D, size);
		return new double[][]{GuardianShapes.unit(r[0]), GuardianShapes.unit(r[1]), eye};
	}

	private static double[] seen(double[] m, double x, double y, double z, double[] eye){
		double[] p = GuardianShapes.apply(m, x, y, z);
		return new double[]{p[0] - eye[0], p[1] - eye[1], p[2] - eye[2]};
	}

	private static void draw(double[] turn, double[] wind, double heat, int hue, boolean spent, double hurt, int seed, boolean light){
		GuardianModel model = model();
		int count = model.boxes.size();
		double[][] at = new double[count][];
		for (int i = 0; i < count; i++){
			GuardianModel.Box box = model.boxes.get(i);
			at[i] = GuardianShapes.times(GuardianShapes.moved(turn, box.x, box.y, box.z), box.turn);
		}
		float[] tint = FireInk.light(hue), wound = {1, 0.45F, 0.40F};
		double beat = 0.90D + 0.10D * Math.sin(GuardianDraw.now() * (3 + 4 * heat) + seed), glow = 0.30D + 0.70D * heat;
		Tessellator t = Tessellator.instance;
		float bx = OpenGlHelper.lastBrightnessX, by = OpenGlHelper.lastBrightnessY;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_POLYGON_BIT);
		try {
			RenderHelper.disableStandardItemLighting();
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_BLEND);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glEnable(GL11.GL_DEPTH_TEST);
			GL11.glDepthMask(true);
			GL11.glShadeModel(GL11.GL_SMOOTH);
			GL11.glEnable(GL11.GL_CULL_FACE);
			GL11.glCullFace(GL11.GL_BACK);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
			if (light) OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, Math.max(LEAST + (int)(80 * heat), bx), by);
			IIcon stone = Blocks.stone.getIcon(0, 0), gold = Blocks.gold_block.getIcon(0, 0);
			float[] rock = GuardianDraw.mix(new float[]{0.33F, 0.28F, 0.31F}, wound, hurt), lacquer = GuardianDraw.mix(hue == FireHelmRules.RED ? new float[]{0.72F, 0.13F, 0.09F} : hue == FireHelmRules.BLUE ? new float[]{0.16F, 0.24F, 0.66F} : new float[]{0.95F, 0.80F, 0.62F}, wound, hurt), trim = GuardianDraw.mix(hue == FireHelmRules.RED ? new float[]{0.98F, 0.76F, 0.46F} : hue == FireHelmRules.BLUE ? new float[]{0.92F, 0.88F, 0.90F} : new float[]{1.0F, 0.95F, 0.78F}, wound, hurt), dead = {0.16F, 0.14F, 0.15F};
			t.startDrawingQuads();
			for (int i = 0; i < count; i++){
				GuardianModel.Box box = model.boxes.get(i);
				if (box.material == GuardianModel.STONE) FireBody.sides(t, at[i], box, 0, stone, rock, tint, 0.45D * heat, true);
				else if (box.material == GuardianModel.GOLD) FireBody.sides(t, at[i], box, 0, gold, trim, tint, 0.25D * heat, true);
				else if (box.material == GuardianModel.PLATE && box.plate == LACQUER) FireBody.sides(t, at[i], box, 0, stone, lacquer, tint, 0.35D * heat, true);
				else if (spent && gem(box)) FireBody.sides(t, at[i], box, 0, stone, dead, tint, 0, true);
			}
			t.draw();
			// ink around every piece, and inside of the slit
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glCullFace(GL11.GL_FRONT);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++) GuardianModel.sides(t, at[i], model.boxes.get(i), 0.16D, false, 0.05D + 0.16D * tint[0] * heat, 0.02D + 0.06D * tint[1] * heat, 0.03D + 0.14D * tint[2] * heat, 1);
			t.draw();
			GL11.glCullFace(GL11.GL_BACK);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++) if (model.boxes.get(i).material == GuardianModel.PLATE && model.boxes.get(i).plate == VOID) GuardianModel.sides(t, at[i], model.boxes.get(i), 0, false, 0.05D, 0.02D, 0.03D, 1);
			t.draw();
			// ---- from here on it shines by itself
			if (light) OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			IIcon molten = hue == FireHelmRules.RED ? Blocks.lava.getIcon(1, 0) : hue == FireHelmRules.BLUE ? Blocks.water.getIcon(1, 0) : Blocks.glowstone.getIcon(1, 0);
			float k = (float)(0.55D + 0.45D * heat);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++) if (model.boxes.get(i).material == GuardianModel.CRYSTAL) FireBody.sides(t, at[i], model.boxes.get(i), 0, molten, new float[]{k, k, k}, tint, 0, false);
			t.draw();
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			float[][] ink = FireInk.of(hue);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++){
				GuardianModel.Box box = model.boxes.get(i);
				if (box.material != GuardianModel.CORE && box.material != GuardianModel.EYE || spent && gem(box)) continue;
				float[] c = box.material == GuardianModel.EYE ? ink[3] : GuardianDraw.mix(ink[1], ink[3], glow * beat);
				GuardianModel.sides(t, at[i], box, 0, false, c[0], c[1], c[2], 1);
			}
			t.draw();
			// ---- fire and light, measured from the camera
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glEnable(GL11.GL_BLEND);
			GuardianDraw.normal();
			double[][] camera = camera();
			double[] eye = camera[2];
			GL11.glTranslated(eye[0], eye[1], eye[2]);
			GL11.glDepthMask(false);
			mane(t, turn, wind, eye, heat, hue, seed);
			GuardianDraw.additive();
			if (hue == FireHelmRules.STAR) crown(t, turn, eye, ink);
			gaze(t, turn, wind, eye, tint, glow);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			Minecraft.getMinecraft().getTextureManager().bindTexture(GuardianDraw.STAR);
			t.startDrawingQuads();
			double[][] view = {camera[0], camera[1]};
			for (int s = -1; s <= 1; s += 2){
				double[] p = seen(turn, s * 2.4D, 4.95D, 5.3D, eye);
				GuardianDraw.colour(t, tint, 0.35D, 0.75D * front(turn, p));
				GuardianDraw.sprite(t, view, p[0], p[1], p[2], 2.4D * (0.7D + 0.5D * heat) * beat, 0);
			}
			if (!spent){
				double[] p = seen(turn, 0, 8.3D, 6.6D, eye);
				GuardianDraw.colour(t, tint, 0.4D, 0.8D * front(turn, p));
				GuardianDraw.sprite(t, view, p[0], p[1], p[2], 2.0D * beat * (0.7D + 0.6D * heat), 0);
			}
			t.draw();
		} finally {
			GL11.glPopAttrib();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
			GL11.glColor4f(1, 1, 1, 1);
			RenderHelper.enableStandardItemLighting();
		}
	}

	/** The gem of the crest: the only bright thing that high up in the middle. */
	private static boolean gem(GuardianModel.Box box){
		return box.material == GuardianModel.CORE && box.x == 0 && box.y > 7;
	}

	/** How much of its face something in front of the mask shows to the camera, 0..1. */
	private static double front(double[] m, double[] p){
		double[] n = GuardianShapes.unit(p);
		return GuardianShapes.clamp(-2.5D * (m[2] * n[0] + m[6] * n[1] + m[10] * n[2]));
	}

	/** Fire that burns on the back of the head comes out of it towards whoever looks from there, or the head would cut it. */
	private static double[] clear(double[] m, double[] p){
		double[] n = GuardianShapes.unit(p);
		double out = 3.0D * GuardianShapes.clamp(1.6D * (m[2] * n[0] + m[6] * n[1] + m[10] * n[2]));
		return new double[]{p[0] - n[0] * out, p[1] - n[1] * out, p[2] - n[2] * out};
	}

	private static void mane(Tessellator t, double[] m, double[] wind, double[] eye, double heat, int hue, int seed){
		FireInk ink = new FireInk(false, 16);
		boolean few = AMCore.config.LowGFX() || AMCore.config.NoGFX();
		double size = 0.50D + 0.75D * heat + (hue == FireHelmRules.RED ? 0 : hue == FireHelmRules.BLUE ? 0.25D : 0.55D), blown = 3.2D;
		for (int i = 0; i < MANE.length; i++){
			if (few && i % 3 != 0) continue;
			double[] r = MANE[i], p = clear(m, seen(m, r[0], r[1], r[2], eye));
			double tall = r[4] * size * (0.95D + 0.65D * FireInk.flick(seed * 50 + i, 1));
			double[] up = GuardianShapes.unit(new double[]{-m[2] * r[5] + m[0] * r[0] * 0.10D + wind[0] * blown, 1.05D - m[6] * r[5] + wind[1] * blown, -m[10] * r[5] + wind[2] * blown});
			ink.flame(p[0], p[1], p[2], GuardianShapes.unit(GuardianShapes.cross(up, p)), up, r[3] * (0.62D + 0.38D * Math.min(1.3D, size)), tall, (FireInk.flick(seed * 50 + i, 2) - 0.5D) * tall * 0.7D);
		}
		// a tongue at the tip of each horn, and one in each corner of the jaws
		if (heat > 0.25D) for (int s = -1; s <= 1; s += 2){
			double[] p = seen(m, s * 8.4D, 19.6D, -11.0D, eye), q = seen(m, s * 2.9D, 1.5D, 5.0D, eye);
			double[] up = GuardianShapes.unit(new double[]{-m[2] * 0.8D + wind[0] * blown, 1 - m[6] * 0.8D, -m[10] * 0.8D + wind[2] * blown}), out = GuardianShapes.unit(new double[]{m[0] * s * 1.2D - m[2] * 0.8D + wind[0] * blown, m[4] * s * 1.2D + 0.7D, m[8] * s * 1.2D - m[10] * 0.8D + wind[2] * blown});
			ink.flame(p[0], p[1], p[2], GuardianShapes.unit(GuardianShapes.cross(up, p)), up, 0.9D * size, 4.4D * size * (0.7D + 0.6D * FireInk.flick(seed * 50 + s + 3, 5)), 0);
			ink.flame(q[0], q[1], q[2], GuardianShapes.unit(GuardianShapes.cross(out, q)), out, 0.7D * size, 3.6D * size * (0.6D + 0.8D * FireInk.flick(seed * 50 + s + 3, 6)), 0);
		}
		ink.draw(t, FireInk.of(hue), 1);
	}

	/** The rays behind the head of whoever was just reborn. */
	private static void crown(Tessellator t, double[] m, double[] eye, float[][] ink){
		int n = 20;
		double turn = GuardianDraw.now() * 0.5D;
		if (FireSheet.ready()){
			// a wheel of fire: tongues that blow outwards, close enough to be one ring
			FireInk fire = new FireInk(false, 16);
			for (int i = 0; i < 38; i++){
				double a = Math.PI * 2 * i / 38 + turn, b = a + 0.35D, tall = (i % 2 == 0 ? 7.0D : 4.2D) * (0.8D + 0.5D * FireInk.flick(i, 41));
				double[] p = seen(m, Math.cos(a) * 11.5D, 7 + Math.sin(a) * 11.5D, -6.5D, eye), q = seen(m, Math.cos(a) * 11.5D + Math.cos(b), 7 + Math.sin(a) * 11.5D + Math.sin(b), -6.8D, eye);
				double[] go = GuardianShapes.unit(new double[]{q[0] - p[0], q[1] - p[1], q[2] - p[2]});
				fire.flame(p[0], p[1], p[2], GuardianShapes.unit(GuardianShapes.cross(go, p)), go, 1.8D, tall, tall * 0.25D);
			}
			fire.draw(t, ink, 1);
			return;
		}
		t.startDrawingQuads();
		for (int i = 0; i < n; i++){
			double a = Math.PI * 2 * i / n + turn, far = 16 + (i % 2 == 0 ? 9 : 3.5D) * (0.9D + 0.2D * FireInk.flick(i, 41));
			double[] p = seen(m, Math.cos(a) * 12.5D, 7 + Math.sin(a) * 12.5D, -6.5D, eye), q = seen(m, Math.cos(a) * far, 7 + Math.sin(a) * far, -7.5D, eye);
			GuardianDraw.colour(t, ink[2], 0.2D, 0.85D);
			GuardianDraw.line(t, p, q, 0.75D, 0);
			double b = a + Math.PI * 2 / n;
			GuardianDraw.colour(t, ink[1], 0.3D, 0.8D);
			GuardianDraw.line(t, seen(m, Math.cos(a) * 12, 7 + Math.sin(a) * 12, -6.5D, eye), seen(m, Math.cos(b) * 12, 7 + Math.sin(b) * 12, -6.5D, eye), 0.35D, 0.35D);
		}
		t.draw();
	}

	/** The light of the eyes, that stays behind for a moment when the head moves on. */
	private static void gaze(Tessellator t, double[] m, double[] wind, double[] eye, float[] tint, double glow){
		double run = Math.min(1.0D, Math.hypot(wind[0], wind[2]) * 3.0D);
		t.startDrawingQuads();
		for (int s = -1; s <= 1; s += 2){
			double[] p = GuardianShapes.apply(m, s * 3.4D, 5.3D, 4.9D), q = GuardianShapes.apply(m, s * (6.2D + 1.5D * glow), 6.6D + 0.5D * glow, 3.2D - 3.0D * run);
			for (int i = 0; i < 3; i++){
				p[i] -= eye[i];
				q[i] += wind[i] * 26 * run - eye[i];
			}
			GuardianDraw.colour(t, tint, 0.35D, 0.85D);
			GuardianDraw.line(t, p, q, 0.42D, 0);
			GuardianDraw.colour(t, tint, 0.8D, 0.9D);
			GuardianDraw.line(t, p, new double[]{(p[0] + q[0]) / 2, (p[1] + q[1]) / 2, (p[2] + q[2]) / 2}, 0.2D, 0);
		}
		t.draw();
	}
}

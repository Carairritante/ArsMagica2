package am2.client.guardian;

import am2.entities.EntityDryad;
import am2.entities.dryad.DryadMood;
import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

import java.nio.FloatBuffer;

/**
 * The dryad: a girl of the woods with antlers that bud, a braid and a skirt of leaves, written by tools/guardians/dryad.py.
 * Each bone is drawn once into a list of the graphics card and lit by the game like any other creature, so that several of
 * them at once stay cheap and shaders see her. How she moves is worked out from her age and her steps alone.
 */
@SideOnly(Side.CLIENT)
public final class DryadModel extends ModelBase{

	/** She is this tall, in blocks, from the sole to the top of the hair, which is 70 units of the model. */
	private static final double UNIT = 1.8D / 70.0D;
	private static final float[] SUN = {1.00F, 0.80F, 0.28F};

	private GuardianModel model;
	private boolean broken;
	private int[] lists;
	/** The front of her face is finer than the rest and is made smooth by the graphics card, near and far. */
	private static final ResourceLocation FACE = new ResourceLocation("arsmagica2", "textures/mobs/dryad_face.png"), SHUT = new ResourceLocation("arsmagica2", "textures/mobs/dryad_face_shut.png"), ANGRY = new ResourceLocation("arsmagica2", "textures/mobs/dryad_face_angry.png");
	private int sprout, hand, face;
	private final FloatBuffer matrix = BufferUtils.createFloatBuffer(16);
	/** Where the seed floats, how grown it is and how old she is, from the last time that she was drawn. */
	private double[] palm;
	private double grown, time;

	private boolean ready(){
		if (model == null && !broken){
			try {
				model = GuardianModel.load(new ResourceLocation("arsmagica2", "models/guardian/dryad.txt"));
				sprout = model.bone("sprout");
				hand = model.bone("handL");
				face = model.bone("face");
				int count = model.bones.size(), first = GLAllocation.generateDisplayLists(count);
				lists = new int[count];
				for (int i = 0; i < count; i++) compile(i, lists[i] = first + i);
			} catch (Exception e){
				broken = true;
				model = null;
				FMLLog.warning("[dryad] her body could not be read: %s", e);
			}
		}
		return model != null;
	}

	private void compile(int bone, int list){
		GL11.glNewList(list, GL11.GL_COMPILE);
		Tessellator t = Tessellator.instance;
		t.startDrawingQuads();
		for (GuardianModel.Box box : model.boxes){
			if (box.bone != bone) continue;
			double[] m = GuardianShapes.times(GuardianShapes.at(box.x, box.y, box.z), box.turn);
			for (int f = 0; f < 6; f++){
				double[] n = GuardianModel.NORMALS[f];
				t.setNormal((float)(m[0] * n[0] + m[1] * n[1] + m[2] * n[2]), (float)(m[4] * n[0] + m[5] * n[1] + m[6] * n[2]), (float)(m[8] * n[0] + m[9] * n[1] + m[10] * n[2]));
				for (int c = 0; c < 4; c++){
					int[] q = GuardianModel.CORNERS[f][c];
					double[] p = GuardianShapes.apply(m, q[0] * box.hx, q[1] * box.hy, q[2] * box.hz);
					t.addVertexWithUV(p[0], p[1], p[2], box.uv[c == 0 || c == 3 ? f * 4 : f * 4 + 2], box.uv[c < 2 ? f * 4 + 3 : f * 4 + 1]);
				}
			}
		}
		for (GuardianModel.Quad quad : model.quads){
			if (quad.bone != bone) continue;
			t.setNormal((float)quad.nx, (float)quad.ny, (float)quad.nz);
			for (double[] c : quad.corners) t.addVertexWithUV(c[0], c[1], c[2], c[3], c[4]);
		}
		t.draw();
		GL11.glEndList();
	}

	@Override
	public void render(Entity entity, float swing, float amount, float age, float yaw, float pitch, float scale){
		if (!ready()) return;
		// who is only shown, as in the Compendium, is always at it
		EntityDryad dryad = entity instanceof EntityDryad && entity.addedToChunk ? (EntityDryad)entity : null;
		double show = dryad == null ? 1 : GuardianShapes.smooth(dryad.handUp(Math.max(0, Math.min(1, age - dryad.ticksExisted))));
		// her stride matches the ground that she covers
		amount = Math.min(1, amount * 1.5F);
		show *= 1 - GuardianShapes.smooth(GuardianShapes.clamp(amount * 4 - 0.4D));
		double[][] bones = model.bones(GuardianShapes.at(0, 0, 0), turns(swing, amount, age, yaw, pitch, show, dryad != null, entity == null ? 0 : entity.getEntityId()));
		boolean shut = blink(age, entity == null ? 0 : entity.getEntityId());
		GL11.glPushMatrix();
		stand(scale);
		for (int i = 0; i < lists.length; i++){
			if (i == sprout || i == face) continue;
			GL11.glPushMatrix();
			multiply(bones[i]);
			GL11.glCallList(lists[i]);
			GL11.glPopMatrix();
		}
		drawFace(bones[face], dryad != null && dryad.shownMood() == DryadMood.HOSTILE ? ANGRY : shut ? SHUT : FACE);
		GL11.glPopMatrix();
		palm = GuardianShapes.apply(bones[hand], 8.6D, 30.6D, 1.4D);
		grown = show;
		time = age;
	}

	private void drawFace(double[] bone, ResourceLocation picture){
		int before = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
		Minecraft.getMinecraft().getTextureManager().bindTexture(picture);
		// once, and again when the resources were loaded anew
		if (GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER) != GL11.GL_LINEAR){
			boolean small = GLContext.getCapabilities().OpenGL30;
			if (small){
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 6);
				GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
			}
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, small ? GL11.GL_LINEAR_MIPMAP_LINEAR : GL11.GL_LINEAR);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
		}
		GL11.glPushMatrix();
		multiply(bone);
		GL11.glCallList(lists[face]);
		GL11.glPopMatrix();
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, before);
	}

	/** From the space of the game's models, upside down and looking back, to that of ours. */
	private static void stand(float scale){
		GL11.glTranslatef(0, 24 * scale, 0);
		double unit = UNIT * scale * 16;
		GL11.glScaled(unit, -unit, -unit);
	}

	private void multiply(double[] m){
		matrix.clear();
		for (int c = 0; c < 4; c++){
			for (int r = 0; r < 3; r++) matrix.put((float)m[r * 4 + c]);
			matrix.put(c == 3 ? 1 : 0);
		}
		matrix.flip();
		GL11.glMultMatrix(matrix);
	}

	/** What shines by itself: the seed over her palm, with a light behind it and motes around. After render, in the same place. */
	public void renderLight(float scale, ResourceLocation skin){
		if (model == null || palm == null || grown < 0.02D) return;
		float bx = OpenGlHelper.lastBrightnessX, by = OpenGlHelper.lastBrightnessY;
		double size = GuardianShapes.overshoot(grown), turn = time * 1.6D;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT);
		GL11.glPushMatrix();
		try {
			stand(scale);
			GL11.glTranslated(palm[0], palm[1] + 3.4D + 0.6D * Math.sin(time * 0.09D), palm[2]);
			GL11.glDisable(GL11.GL_LIGHTING);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			GL11.glColor4f(1, 1, 1, 1);
			Minecraft.getMinecraft().getTextureManager().bindTexture(skin);
			GL11.glPushMatrix();
			GL11.glRotated(20 * Math.sin(Math.toRadians(turn)), 0, 1, 0);
			GL11.glScaled(size, size, size);
			GL11.glCallList(lists[sprout]);
			GL11.glPopMatrix();

			GL11.glTranslated(0, 3.4D, 0);
			face();
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glDepthMask(false);
			GuardianDraw.additive();
			Tessellator t = Tessellator.instance;
			Minecraft.getMinecraft().getTextureManager().bindTexture(GuardianDraw.STAR);
			t.startDrawingQuads();
			GuardianDraw.colour(t, SUN, 0.1D, 0.42D * grown * (0.9D + 0.1D * Math.sin(time * 0.17D)));
			quad(t, 0, -1, 0, 13 * size);
			t.draw();
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			t.startDrawingQuads();
			for (int i = 0; i < 9; i++){
				double life = (time * 0.014D + GuardianShapes.hash(7, i, 1)) % 1, way = i * 2.4D + time * 0.02D, far = 4 + 5 * GuardianShapes.hash(7, i, 2);
				GuardianDraw.colour(t, SUN, 0.35D, grown * Math.sin(Math.PI * life));
				quad(t, Math.cos(way) * far, -6 + 15 * life, Math.sin(way) * far, 0.34D);
			}
			t.draw();
		} finally {
			GL11.glPopMatrix();
			GL11.glPopAttrib();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
			GL11.glColor4f(1, 1, 1, 1);
		}
	}

	/** Turns the place where we are towards the eye, in the world as in a window. */
	private void face(){
		matrix.clear();
		GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, matrix);
		double size = Math.sqrt(matrix.get(0) * matrix.get(0) + matrix.get(1) * matrix.get(1) + matrix.get(2) * matrix.get(2));
		for (int c = 0; c < 3; c++) for (int r = 0; r < 3; r++) matrix.put(c * 4 + r, c == r ? (float)size : 0);
		matrix.rewind();
		GL11.glLoadMatrix(matrix);
	}

	private static void quad(Tessellator t, double x, double y, double z, double half){
		t.addVertexWithUV(x - half, y - half, z, 0, 1);
		t.addVertexWithUV(x + half, y - half, z, 1, 1);
		t.addVertexWithUV(x + half, y + half, z, 1, 0);
		t.addVertexWithUV(x - half, y + half, z, 0, 0);
	}

	static boolean blink(double age, int id){
		double at = (age + id * 31) % 94;
		return at < 3.5D || id % 2 == 0 && at > 8 && at < 11;
	}

	// ---------------------------------------------------------------- how she moves

	/** The turn of every bone, in degrees. A leg that turns by less than 0 goes ahead. */
	private double[][] turns(float swing, float amount, float age, float yaw, float pitch, double show, boolean high, int id){
		double[][] r = new double[model.bones.size()][3];
		double a = age + id * 13, breath = Math.sin(a * 0.075D), breeze = Math.sin(a * 0.05D + 1), step = swing;
		double left = -Math.sin(step) * amount, right = -left, lift = Math.abs(Math.cos(step)) * amount;
		double hy = -Math.max(-55, Math.min(55, MathHelper.wrapAngleTo180_float(yaw))), hx = Math.max(-35, Math.min(35, pitch));
		// weight on one leg while she stands
		double rest = 1 - amount, lean = rest * Math.sin(a * 0.021D);
		set(r, "hips", 5 * amount, 5 * left, 1.2D * lean);
		set(r, "chest", 1.2D * breath + 3 * amount, -9 * left - 6 * show, -1.8D * lean);
		// she looks at what she grows
		set(r, "head", hx * (1 - 0.6D * show) - 1.2D * breath - 6 * amount + 5 * show, hy * (1 - 0.6D * show) + 4 * left + 12 * show, 2.5D * lean + 3 * show);
		set(r, "legL", 42 * left, 0, 3.5D * rest);
		set(r, "legR", 42 * right, 0, -3.5D * rest);
		set(r, "shinL", 8 * amount + 46 * Math.max(0, Math.cos(step)) * amount * (left < 0 ? 1 : 0.5D), 0, 0);
		set(r, "shinR", 8 * amount + 46 * Math.max(0, -Math.cos(step)) * amount * (right < 0 ? 1 : 0.5D), 0, 0);
		double up = show;
		// held before her in the Compendium, high over her head when she blesses
		set(r, "armL", mix(34 * right - 2, high ? -146 + 2 * breath : -16, up), mix(0, high ? 20 : 62, up), mix(17 + breath * 1.2D, high ? 14 : 26 + breath, up));
		set(r, "foreL", mix(-8 - 22 * amount, high ? -20 : -112 + 2 * breath, up), mix(0, high ? 0 : 14, up), 0);
		set(r, "handL", mix(0, high ? 76 : 44, up), 0, 0);
		set(r, "armR", 34 * left + 4 * rest, 0, -17 - breath * 1.2D);
		set(r, "foreR", -8 - 22 * amount, 0, 0);
		if (onGround > 0){
			// she strikes, picks or gives with her right hand
			double strike = Math.sin(Math.PI * Math.sqrt(onGround));
			r[model.bone("armR")][0] -= 95 * strike;
			r[model.bone("foreR")][0] -= 25 * strike;
			r[model.bone("chest")][1] += 14 * strike;
		}
		set(r, "padL", 0, 0, breath + 10 * up);
		set(r, "padR", 0, 0, -breath);
		set(r, "bag", 3 * left, 0, -2 * lift - breeze);
		// the braid hangs down whatever the head does, a little late
		set(r, "braid1", -hx * 0.75D + 8 * amount + 1.5D * breeze, 0, 4 * left + 2 * breeze + 0.12D * hy);
		set(r, "braid2", 7 * amount + 5 * lift, 0, 5 * Math.sin(step - 0.8D) * amount + 2 * Math.sin(a * 0.05D));
		set(r, "braid3", 9 * amount + 7 * lift, 0, 7 * Math.sin(step - 1.6D) * amount + 3 * Math.sin(a * 0.05D - 1));
		// the skirt gives way to the legs
		set(r, "front", -22 * Math.abs(left) + breeze, 0, 0);
		set(r, "back", 18 * Math.abs(left) + 5 * amount + breeze, 0, 0);
		set(r, "frontL", -26 * Math.max(0, -left) + breeze, 0, 5 * lift);
		set(r, "frontR", -26 * Math.max(0, -right) + breeze, 0, -5 * lift);
		set(r, "backL", 24 * Math.max(0, left) + 4 * amount + breeze, 0, 4 * lift);
		set(r, "backR", 24 * Math.max(0, right) + 4 * amount + breeze, 0, -4 * lift);
		set(r, "sideL", 8 * left, 0, 1.4D * breeze + 7 * lift);
		set(r, "sideR", 8 * right, 0, 1.4D * breeze - 7 * lift);
		return r;
	}

	private void set(double[][] r, String bone, double x, double y, double z){
		double[] at = r[model.bone(bone)];
		at[0] = x;
		at[1] = y;
		at[2] = z;
	}

	private static double mix(double a, double b, double t){
		return a + (b - a) * t;
	}
}

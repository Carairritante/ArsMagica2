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
	private int sprout, hand, face, flower, petal;
	/** The flowers that open besides the first one when she likes who is close: where on her head, turned how, how big, and how green and blue. */
	private static final double[][] MORE = {{6.6D, 68.6D, 8.6D, 24, 30, 0.95D, 0.62D, 0.78D}, {-9.6D, 65.9D, 2.4D, -78, 15, 1.05D, 0.86D, 0.40D}, {9.7D, 66.6D, 0.6D, 84, 50, 1.05D, 0.62D, 0.78D}, {2.2D, 70.6D, 8.6D, 4, 0, 0.7D, 0.86D, 0.40D}};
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
				flower = model.bone("flower");
				petal = model.bone("petal0");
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
		if (!ready() || entity == null) return;
		// who is only shown, as in the Compendium, is always at it
		EntityDryad dryad = entity instanceof EntityDryad && entity.addedToChunk ? (EntityDryad)entity : null;
		float part = Math.max(0, Math.min(1, age - entity.ticksExisted));
		double show = dryad == null ? 1 : GuardianShapes.smooth(dryad.posed(EntityDryad.BLESSES, part));
		// her stride matches the ground that she covers
		amount = Math.min(1, amount * 1.5F);
		show *= 1 - GuardianShapes.smooth(GuardianShapes.clamp(amount * 4 - 0.4D));
		double[][] turns = turns(swing, amount, age, yaw, pitch, show, dryad != null, entity.getEntityId());
		double[] body = dryad == null ? GuardianShapes.at(0, 0, 0) : pose(turns, dryad, part, age);
		double[][] bones = model.bones(body, turns);
		double open = dryad == null ? 1 : GuardianShapes.smooth(dryad.bloom(part)), dead = dryad == null ? 0 : GuardianShapes.smooth(dryad.wither(part));
		petals(bones, open, dead);
		boolean shut = blink(age, entity.getEntityId()) || dryad != null && dryad.posed(EntityDryad.SLEEPS, part) > 0.5F;
		// not when all of her is drawn once more in red
		boolean fade = dead > 0 && GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
		GL11.glPushMatrix();
		stand(scale);
		for (int i = 0; i < lists.length; i++){
			if (i == sprout || i == face) continue;
			GL11.glPushMatrix();
			multiply(bones[i]);
			if (fade && i >= petal && i < petal + 5){
				GL11.glPushAttrib(GL11.GL_CURRENT_BIT);
				GL11.glColor4d(1 - 0.45D * dead, 1 - 0.62D * dead, 1 - 0.78D * dead, 1);
				GL11.glCallList(lists[i]);
				GL11.glPopAttrib();
			}else GL11.glCallList(lists[i]);
			GL11.glPopMatrix();
		}
		if (dryad != null && open > 0.02D && dead < 0.5D) for (int n = 0; n < MORE.length; n++){
			double[] w = MORE[n], turned = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.moved(bones[model.bone("head")], w[0], w[1], w[2]), 1, w[3]), 2, w[4]);
			GuardianModel.Bone b = model.bones.get(flower);
			double size = w[5] * open;
			for (int i = flower; i < petal + 5; i = i == flower ? petal : i + 1){
				// the same turn that this petal has on the first flower
				double[] own = i == flower ? GuardianShapes.at(0, 0, 0) : bent(GuardianShapes.at(0, 0, 0), i - petal, open, 0);
				GL11.glPushMatrix();
				multiply(GuardianShapes.moved(GuardianShapes.times(GuardianShapes.scaled(turned, size), own), -b.x, -b.y, -b.z));
				GL11.glPushAttrib(GL11.GL_CURRENT_BIT);
				if (i != flower && GL11.glIsEnabled(GL11.GL_TEXTURE_2D)) GL11.glColor4d(1, w[6], w[7], 1);
				GL11.glCallList(lists[i]);
				GL11.glPopAttrib();
				GL11.glPopMatrix();
			}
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

	/** The flower in her hair is open for a friend, closed for a stranger, and withered and hanging when she is hostile. */
	private void petals(double[][] bones, double open, double dead){
		GuardianModel.Bone b = model.bones.get(flower);
		double[] m = GuardianShapes.moved(bones[flower], b.x, b.y, b.z);
		m = GuardianShapes.turned(m, 0, 58 * dead);
		for (int i = 0; i < 5; i++){
			bones[petal + i] = GuardianShapes.moved(bent(m, i, open, dead), -b.x, -b.y, -b.z);
		}
		bones[flower] = GuardianShapes.moved(m, -b.x, -b.y, -b.z);
	}

	private static double[] bent(double[] m, int i, double open, double dead){
		double way = i * 72 + 78, shut = GuardianShapes.lerp(GuardianShapes.lerp(74, 0, open), 48 + 26 * GuardianShapes.hash(5, i, 3), dead);
		return GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.turned(m, 2, way), 1, -shut), 2, -way);
	}

	/** Mixes in how she sits, sleeps, dances and kneels, and gives where her body is. */
	private double[] pose(double[][] r, EntityDryad dryad, float part, float age){
		double sleep = GuardianShapes.smooth(dryad.posed(EntityDryad.SLEEPS, part)), sit = GuardianShapes.smooth(dryad.posed(EntityDryad.SITS, part)), down = Math.max(sleep, sit);
		double kneel = GuardianShapes.smooth(dryad.posed(EntityDryad.TOUCHES, part)), dance = GuardianShapes.smooth(dryad.posed(EntityDryad.DANCES, part));
		double[] body = GuardianShapes.at(0, 0, 0);
		if (down > 0){
			double slow = Math.sin(age * 0.04D);
			body = GuardianShapes.moved(body, 0, -29.5D * down, -2 * down);
			to(r, "hips", down, -4 - 8 * sleep, 0, 0);
			to(r, "chest", down, 4 + 3 * sleep + 1.6D * slow, 0, 0);
			to(r, "head", sleep, 24 + 2 * slow, 10, 8);
			to(r, "legL", down, -82, -6, 5);
			to(r, "legR", down, -80, 6, -5);
			to(r, "shinL", down, sit > sleep ? 34 + 8 * Math.sin(age * 0.09D) : 10, 0, 0);
			to(r, "shinR", down, sit > sleep ? 34 - 8 * Math.sin(age * 0.09D) : 4, 0, 0);
			to(r, "armL", down, -24, 0, 10);
			to(r, "armR", down, -24, 0, -10);
			to(r, "foreL", down, -42, -26, 0);
			to(r, "foreR", down, -42, 26, 0);
			to(r, "front", down, -78, 0, 0);
			to(r, "frontL", down, -70, 0, 4);
			to(r, "frontR", down, -70, 0, -4);
			to(r, "sideL", down, -30, 0, 14);
			to(r, "sideR", down, -30, 0, -14);
			to(r, "back", down, 62, 0, 0);
			to(r, "backL", down, 40, 0, 10);
			to(r, "backR", down, 40, 0, -10);
			to(r, "bag", down, -20, 0, -24);
			to(r, "braid1", down, 4, 0, 0);
		}
		if (kneel > 0){
			double touch = Math.sin(age * 0.12D);
			body = GuardianShapes.moved(body, 0, -13.5D * kneel, 0);
			to(r, "hips", kneel, 10, 0, 0);
			to(r, "chest", kneel, 30, 8, 0);
			to(r, "head", kneel, 4 + 3 * touch, 6, 0);
			to(r, "legL", kneel, -86, 0, 6);
			to(r, "shinL", kneel, 76, 0, 0);
			to(r, "legR", kneel, -18, 0, -4);
			to(r, "shinR", kneel, 86, 0, 0);
			to(r, "armR", kneel, -72 + 5 * touch, -8, -4);
			to(r, "foreR", kneel, -14, 0, 0);
			to(r, "armL", kneel, -34, 0, 14);
			to(r, "foreL", kneel, -60, -20, 0);
			to(r, "front", kneel, -60, 0, 0);
			to(r, "frontL", kneel, -72, 0, 4);
		}
		if (dance > 0){
			double t = dryad.posedFor() + part, beat = t * Math.PI / 20;
			// two beats to the sides, and round once
			double round = 360 * GuardianShapes.smooth(GuardianShapes.clamp((t % 80 - 44) / 32));
			body = GuardianShapes.turned(GuardianShapes.moved(body, 1.6D * Math.sin(beat) * dance, 1.8D * Math.abs(Math.sin(beat)) * dance, 0), 1, round * dance);
			to(r, "hips", dance, 0, 10 * Math.sin(beat), 5 * Math.sin(beat));
			to(r, "chest", dance, -5, -14 * Math.sin(beat), -7 * Math.sin(beat));
			to(r, "head", dance, -12, 10 * Math.sin(beat), 9 * Math.sin(beat));
			to(r, "armL", dance, -30, 0, 112 + 24 * Math.sin(beat));
			to(r, "armR", dance, -30, 0, -112 + 24 * Math.sin(beat));
			to(r, "foreL", dance, -24 - 14 * Math.cos(beat), 0, 14);
			to(r, "foreR", dance, -24 + 14 * Math.cos(beat), 0, -14);
			to(r, "legL", dance, -30 * Math.max(0, Math.sin(beat)), 0, 5);
			to(r, "legR", dance, -30 * Math.max(0, -Math.sin(beat)), 0, -5);
			to(r, "shinL", dance, 50 * Math.max(0, Math.sin(beat)), 0, 0);
			to(r, "shinR", dance, 50 * Math.max(0, -Math.sin(beat)), 0, 0);
			for (String flap : new String[]{"front", "frontL", "frontR"}) to(r, flap, dance, -20 - 8 * Math.abs(Math.sin(beat)), 0, 0);
			for (String flap : new String[]{"back", "backL", "backR"}) to(r, flap, dance, 20 + 8 * Math.abs(Math.sin(beat)), 0, 0);
			to(r, "sideL", dance, 0, 0, 20);
			to(r, "sideR", dance, 0, 0, -20);
			to(r, "braid1", dance, 6, 0, -16 * Math.sin(beat - 0.6D));
		}
		return body;
	}

	private void to(double[][] r, String bone, double much, double x, double y, double z){
		double[] at = r[model.bone(bone)];
		at[0] = mix(at[0], x, much);
		at[1] = mix(at[1], y, much);
		at[2] = mix(at[2], z, much);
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

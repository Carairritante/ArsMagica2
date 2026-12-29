package am2.client.guardian;

import am2.entities.elemental.ElementalRules;
import am2.entities.elemental.EntityElemental;
import cpw.mods.fml.common.FMLLog;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;

/**
 * The body of an elemental, written by tools/guardians/elementals.py. Each bone is drawn once into a list of the graphics
 * card and lit by the game like any other creature, so that several at once stay cheap. How it moves is worked out from
 * its steps and from what it is doing.
 */
public final class ElementalModel extends ModelBase{

	final ElementalRules kind;
	private final String name;
	private GuardianModel model;
	private boolean broken;
	private int[] lists;
	private float partial;
	private final FloatBuffer matrix = BufferUtils.createFloatBuffer(16);
	/** Where every bone was the last time that it was drawn. */
	private double[][] bones;

	ElementalModel(ElementalRules kind){
		this.kind = kind;
		this.name = kind.name().toLowerCase(java.util.Locale.ENGLISH);
	}

	private boolean ready(){
		if (model == null && !broken){
			try {
				model = GuardianModel.load(new ResourceLocation("arsmagica2", "models/guardian/elemental_" + name + ".txt"));
				int count = model.bones.size(), first = GLAllocation.generateDisplayLists(count);
				lists = new int[count];
				for (int i = 0; i < count; i++) compile(i, lists[i] = first + i);
			} catch (Exception e){
				broken = true;
				model = null;
				FMLLog.warning("[elemental] the body of %s could not be read: %s", name, e);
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
		t.draw();
		GL11.glEndList();
	}

	@Override
	public void setLivingAnimations(EntityLivingBase entity, float swing, float amount, float partial){
		this.partial = partial;
	}

	@Override
	public void render(Entity entity, float swing, float amount, float age, float yaw, float pitch, float scale){
		if (!ready() || !(entity instanceof EntityElemental)) return;
		pose((EntityElemental)entity, swing, Math.min(1, amount * 1.4F), age, yaw, pitch);
		lists(scale);
	}

	/** All of it again where render left it: what shines, with its own picture. */
	void again(float scale){
		if (model != null && bones != null) lists(scale);
	}

	private void lists(float scale){
		GL11.glPushMatrix();
		GL11.glTranslatef(0, 24 * scale, 0);
		GL11.glScalef(scale, -scale, -scale);
		for (int i = 0; i < lists.length; i++){
			GL11.glPushMatrix();
			multiply(bones[i]);
			GL11.glCallList(lists[i]);
			GL11.glPopMatrix();
		}
		GL11.glPopMatrix();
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

	/** Where a point of a bone was drawn last, in units of the model from between its feet. Null before that. */
	double[] point(String bone, double x, double y, double z){
		return bones == null ? null : GuardianShapes.apply(bones[model.bone(bone)], x, y, z);
	}

	// ---------------------------------------------------------------- how it moves

	/** Values at moments, one after another, joined smoothly: t0, v0, t1, v1... */
	static double key(double t, double... k){
		if (t <= k[0]) return k[1];
		for (int i = 2; i < k.length; i += 2) if (t < k[i]) return k[i - 1] + (k[i + 1] - k[i - 1]) * GuardianShapes.smooth((t - k[i - 2]) / (k[i] - k[i - 2]));
		return k[k.length - 1];
	}

	/** An arm that turns by less than 0 around x goes ahead and up; around z, L goes out by more than 0. */
	private void pose(EntityElemental e, float swing, float amount, float age, float yaw, float pitch){
		double[][] r = new double[model.bones.size()][3];
		boolean floats = !model.has("legL");
		double a = age + e.getEntityId() * 13, breath = Math.sin(a * 0.07D), step = swing * 0.62D, stride = Math.sin(step) * amount;
		double hy = -Math.max(-45, Math.min(45, MathHelper.wrapAngleTo180_float(yaw))), hx = Math.max(-30, Math.min(30, pitch));
		set(r, "chest", 1.5D * breath + (floats ? 10 : 5) * amount, -5 * stride, floats ? 2 * Math.sin(a * 0.04D) : 3 * stride);
		set(r, "head", hx - 1.5D * breath - (floats ? 8 : 4) * amount, hy + 5 * stride, 0);
		for (int k = -1; k <= 1; k += 2){
			String s = k > 0 ? "L" : "R";
			set(r, "arm" + s, -4 + 26 * stride * k * (floats ? 0.4D : 1) + (floats ? 14 * amount : 0), 0, k * (7 + 1.6D * breath));
			set(r, "fore" + s, -14 - 10 * amount - 2 * breath, 0, 0);
			if (floats) continue;
			set(r, "leg" + s, -30 * stride * k, 0, 0);
			set(r, "shin" + s, 26 * Math.max(0, Math.cos(step) * k) * amount, 0, 0);
		}
		double act = e.actTime(partial), high = 0;
		if (e.act() == ElementalRules.STRIKE) strike(r, act, e.arm());
		else if (e.act() == ElementalRules.BURST) high = burst(r, act);
		else if (e.act() == ElementalRules.CAST) cast(r, act);
		double spin = a * (e.act() == ElementalRules.BURST && kind == ElementalRules.WATER ? 34 : 7);
		if (model.has("orbit")) set(r, "orbit", 0, spin % 360, 0);
		if (model.has("crown")) set(r, "crown", 3 * Math.sin(a * 0.05D), 0, 2 * Math.sin(a * 0.03D));
		if (model.has("spine")) set(r, "spine", 12 * amount + 3 * Math.sin(a * 0.05D), a * 3 % 360, 0);
		if (model.has("spout1")) for (int i = 1; i <= 3; i++) set(r, "spout" + i, i < 3 ? 5 * amount : 0, (i * spin * 0.5D) % 90, 3 * Math.sin(a * 0.09D + i));
		if (floats) high += kind == ElementalRules.MANA ? 2.5D + 1.6D * Math.sin(a * 0.06D) : 0;
		else high -= 1.4D * Math.abs(Math.sin(step)) * amount;
		bones = model.bones(GuardianShapes.at(0, high, 0), r);
		if (e.deathTime > 0) fall(e, GuardianShapes.clamp((e.deathTime + partial) / 20));
	}

	/** One arm goes up and back and comes down in front of it with the whole body behind. */
	private void strike(double[][] r, double t, int k){
		String s = k > 0 ? "L" : "R";
		add(r, "chest", key(t, 0, 0, 5, -8, 9, 20, 13, 17, 18, 0), key(t, 0, 0, 5, 24 * k, 9, -30 * k, 13, -26 * k, 18, 0), 0);
		add(r, "head", key(t, 0, 0, 5, 4, 9, -14, 18, 0), key(t, 0, 0, 5, -18 * k, 9, 22 * k, 13, 20 * k, 18, 0), 0);
		add(r, "arm" + s, key(t, 0, 0, 6, -160, 9, -62, 13, -48, 18, 0), 0, key(t, 0, 0, 6, 10 * k, 9, -14 * k, 18, 0));
		add(r, "fore" + s, key(t, 0, 0, 6, -46, 9, 4, 18, 0), 0, 0);
	}

	private double burst(double[][] r, double t){
		if (kind == ElementalRules.EARTH){
			// both fists over its head and into the ground
			add(r, "chest", key(t, 0, 0, 18, -18, 24, 40, 32, 38, 40, 0), 0, 0);
			add(r, "head", key(t, 0, 0, 18, 6, 24, -26, 32, -24, 40, 0), 0, 0);
			for (int k = -1; k <= 1; k += 2){
				String s = k > 0 ? "L" : "R";
				add(r, "arm" + s, key(t, 0, 0, 18, -168, 24, -72, 32, -70, 40, 0), 0, key(t, 0, 0, 18, -16 * k, 24, -10 * k, 32, -8 * k, 40, 0));
				add(r, "fore" + s, key(t, 0, 0, 18, -26, 24, 14, 32, 14, 40, 0), 0, 0);
				add(r, "leg" + s, key(t, 0, 0, 18, 0, 24, -26, 32, -26, 40, 0), 0, 4 * k * key(t, 0, 0, 24, 1, 32, 1, 40, 0));
				add(r, "shin" + s, key(t, 0, 0, 18, 0, 24, 36, 32, 36, 40, 0), 0, 0);
			}
			return key(t, 0, 0, 18, 0, 24, -3.4D, 32, -3.4D, 40, 0);
		}
		// it folds over what it gathers and throws itself open
		add(r, "chest", key(t, 0, 0, 14, 26, 21, 28, 24, -22, 32, -18, 40, 0), 0, 0);
		add(r, "head", key(t, 0, 0, 14, 12, 21, 14, 24, -24, 32, -20, 40, 0), 0, 0);
		for (int k = -1; k <= 1; k += 2){
			String s = k > 0 ? "L" : "R";
			add(r, "arm" + s, key(t, 0, 0, 14, -62, 21, -66, 24, -38, 32, -34, 40, 0), 0, key(t, 0, 0, 14, -22 * k, 21, -24 * k, 24, 88 * k, 32, 80 * k, 40, 0));
			add(r, "fore" + s, key(t, 0, 0, 14, -50, 21, -54, 24, 0, 32, -4, 40, 0), 0, 0);
			if (!model.has("leg" + s)) continue;
			add(r, "leg" + s, key(t, 0, 0, 14, -24, 21, -26, 24, 0, 40, 0), 0, 0);
			add(r, "shin" + s, key(t, 0, 0, 14, 36, 21, 40, 24, 0, 40, 0), 0, 0);
		}
		return kind == ElementalRules.FIRE ? key(t, 0, 0, 14, -3.4D, 21, -4, 24, 1, 30, 0) : key(t, 0, 0, 14, -2, 21, -3, 24, 7, 32, 5, 40, 0);
	}

	private void cast(double[][] r, double t){
		if (kind == ElementalRules.EARTH){
			// a fist dragged through the ground and up
			add(r, "chest", key(t, 0, 0, 12, 34, 18, -12, 26, -10, 34, 0), key(t, 0, 0, 12, -26, 18, 24, 26, 20, 34, 0), 0);
			add(r, "head", key(t, 0, 0, 12, -26, 18, 6, 34, 0), key(t, 0, 0, 12, 20, 18, -18, 34, 0), 0);
			add(r, "armR", key(t, 0, 0, 12, 34, 18, -138, 26, -130, 34, 0), 0, 0);
			add(r, "foreR", key(t, 0, 0, 12, 8, 18, -20, 34, 0), 0, 0);
			add(r, "armL", key(t, 0, 0, 12, -30, 18, 24, 34, 0), 0, 0);
			return;
		}
		if (kind == ElementalRules.FIRE){
			// one throw for each bolt: at 6, 12 and 18
			for (int i = 0; i < 3; i++){
				int k = i % 2 == 0 ? -1 : 1;
				double at = 6 * (i + 1), up = key(t, at - 7, 0, at - 3, 1, at + 7, 0), out = key(t, at - 3, 0, at, 1, at + 7, 0);
				String s = k > 0 ? "L" : "R";
				add(r, "arm" + s, -60 * up - 50 * out, 0, 0);
				add(r, "fore" + s, -70 * up + 80 * out, 0, 0);
				add(r, "chest", 6 * out, -22 * k * out, 0);
				add(r, "head", -6 * out, 20 * k * out, 0);
			}
			return;
		}
		boolean wave = kind == ElementalRules.WATER;
		add(r, "chest", key(t, 0, 0, 11, -16, 18, wave ? 24 : 8, 26, wave ? 20 : 6, 34, 0), 0, 0);
		add(r, "head", key(t, 0, 0, 11, 8, 18, wave ? -18 : -6, 26, -6, 34, 0), 0, 0);
		for (int k = -1; k <= 1; k += 2){
			String s = k > 0 ? "L" : "R";
			add(r, "arm" + s, wave ? key(t, 0, 0, 11, 44, 18, -96, 26, -90, 34, 0) : key(t, 0, 0, 7, -88, 24, -96, 34, 0), 0, k * (wave ? key(t, 0, 0, 11, 26, 18, -6, 34, 0) : key(t, 0, 0, 7, 16, 24, 10, 34, 0)));
			add(r, "fore" + s, wave ? key(t, 0, 0, 11, -40, 18, 10, 34, 0) : key(t, 0, 0, 7, 4, 24, 8, 34, 0), 0, 0);
		}
	}

	/** Its pieces let go of each other: each one falls by itself and is gone. */
	private void fall(EntityElemental e, double k){
		for (int i = 0; i < bones.length; i++){
			GuardianModel.Bone b = model.bones.get(i);
			double[] at = GuardianShapes.apply(bones[i], b.x, b.y, b.z);
			double way = GuardianShapes.hash(e.getEntityId(), i, 1) * Math.PI * 2, far = 26 * GuardianShapes.easeOut(k) * (0.4D + 0.6D * GuardianShapes.hash(e.getEntityId(), i, 2));
			double y = Math.max(3 - at[1], 14 * k - 90 * k * k), small = 1 - GuardianShapes.easeIn(GuardianShapes.clamp(k * 1.5D - 0.5D));
			double[] m = GuardianShapes.at(at[0] + Math.sin(way) * far, at[1] + y, at[2] + Math.cos(way) * far);
			m = GuardianShapes.turned(GuardianShapes.turned(m, 0, 110 * k * Math.cos(way)), 2, -110 * k * Math.sin(way));
			m = GuardianShapes.moved(GuardianShapes.scaled(m, Math.max(0.01D, small)), -at[0], -at[1], -at[2]);
			bones[i] = GuardianShapes.times(m, bones[i]);
		}
	}

	private void set(double[][] r, String bone, double x, double y, double z){
		double[] at = r[model.bone(bone)];
		at[0] = x;
		at[1] = y;
		at[2] = z;
	}

	private void add(double[][] r, String bone, double x, double y, double z){
		double[] at = r[model.bone(bone)];
		at[0] += x;
		at[1] += y;
		at[2] += z;
	}
}

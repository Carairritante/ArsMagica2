package am2.client.guardian;

import am2.AMCore;
import am2.armor.archmage.ArchmageRules;
import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/**
 * Draws the armour of the Archmage: porcelain, gold and a coat like the night sky, with the crown of the phoenix, a cape
 * that follows whoever wears it, and four stones that float behind, one of each piece. The game asks for one piece at a
 * time, on anybody that can wear armour; there is one of these for each. The boxes come from tools/armor/archmage_armor.py.
 */
@SideOnly(Side.CLIENT)
public final class ArchmageBody extends ModelBiped {
	/** Of each piece: the phoenix, the earth, the tide, the end. */
	static final float[][] TINTS = {{1.00F, 0.40F, 0.10F}, {0.36F, 1.00F, 0.44F}, {0.22F, 0.66F, 1.00F}, {0.78F, 0.32F, 1.00F}};
	static final float[] STARLIGHT = {1.00F, 0.86F, 0.52F};
	/** Where the stone of each piece floats behind the shoulders, in degrees from his left. */
	static final double[] FAN = {58, 122, 14, 166};
	/** Of each piece, helmet first: the bones that follow a limb. The other bones hang from them. */
	private static final String[][] LIMBS = {{"head"}, {"body", "armL", "armR"}, {"waist", "legL", "legR"}, {"bootL", "bootR"}};
	private static final ResourceLocation SKIN = new ResourceLocation("arsmagica2", "textures/guardian/archmage_armor.png"),
			CIRCLE = new ResourceLocation("arsmagica2", "textures/guardian/arcane_ring.png");
	private static final int LEAST = 5 << 4;
	private static final FloatBuffer MATRIX = ByteBuffer.allocateDirect(16 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
	private static final ArchmageBody[] PIECES = new ArchmageBody[4];

	private static GuardianModel model;
	private static boolean broken;
	/** Of each box, the piece it is of. */
	private static int[] piece;

	private final int slot;

	private ArchmageBody(int slot){
		super(0.0F);
		this.slot = slot;
	}

	/** slot: 0 helmet, 1 chest, 2 leggings, 3 boots. */
	public static ModelBiped of(int slot){
		if (PIECES[slot] == null) PIECES[slot] = new ArchmageBody(slot);
		return PIECES[slot];
	}

	private static boolean ready(){
		if (model == null && !broken){
			try {
				GuardianModel m = GuardianModel.load(new ResourceLocation("arsmagica2", "models/guardian/archmage.txt"));
				piece = pieces(m);
				model = m;
			} catch (Exception e){
				broken = true;
				FMLLog.warning("[armour] the armour of the Archmage could not be read: %s", e);
			}
		}
		return model != null;
	}

	/** Which piece each box is of: the one of the limb its bone hangs from. */
	static int[] pieces(GuardianModel m){
		int[] ofBone = new int[m.bones.size()], out = new int[m.boxes.size()];
		for (int i = 0; i < ofBone.length; i++) ofBone[i] = m.bones.get(i).parent < 0 ? -1 : ofBone[m.bones.get(i).parent];
		for (int p = 0; p < 4; p++){
			for (String name : LIMBS[p]) ofBone[m.bone(name)] = p;
			ofBone[m.bone("orb" + p)] = p;
			for (int i = 0; i < ofBone.length; i++) if (m.bones.get(i).parent >= 0) ofBone[i] = ofBone[m.bones.get(i).parent];
		}
		for (int i = 0; i < out.length; i++) out[i] = ofBone[m.boxes.get(i).bone];
		return out;
	}

	@Override
	public void render(Entity who, float swing, float swung, float age, float yaw, float pitch, float unit){
		// the second pass of the game, for enchantments and wounds, is of the same shape: it would only be drawn again
		if (!ready() || GL11.glGetInteger(GL11.GL_DEPTH_FUNC) == GL11.GL_EQUAL) return;
		hands(who);
		setRotationAngles(swing, swung, age, yaw, pitch, unit, who);
		float partial = who == null ? 0 : Math.max(0.0F, Math.min(1.0F, age - who.ticksExisted));
		ArchmageAura.State state = ArchmageAura.of(who);
		double time = GuardianDraw.now() * 20.0D, supreme = state.supreme();
		boolean full = who instanceof EntityLivingBase && ArchmageRules.full((EntityLivingBase)who);
		double[][] bones = model.bones(GuardianShapes.at(0, 0, 0), turns(who, partial, time, swing, swung));
		limbs(bones);
		bones[model.bone("orb" + slot)] = stone(slot, time, supreme, full);
		int count = model.boxes.size();
		double[][] at = new double[count][];
		for (int i = 0; i < count; i++){
			GuardianModel.Box box = model.boxes.get(i);
			if (piece[i] == slot) at[i] = GuardianShapes.times(GuardianShapes.moved(bones[box.bone], box.x, box.y, box.z), box.turn);
		}

		Tessellator t = Tessellator.instance;
		float bx = OpenGlHelper.lastBrightnessX, by = OpenGlHelper.lastBrightnessY;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_POLYGON_BIT);
		GL11.glPushMatrix();
		try {
			// from here on y goes up, the ground is at 0 and he looks along z
			GL11.glTranslatef(0, 24 * unit, 0);
			GL11.glRotatef(180, 1, 0, 0);
			GL11.glScalef(unit, unit, unit);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_BLEND);
			GL11.glEnable(GL11.GL_ALPHA_TEST);
			GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
			GL11.glShadeModel(GL11.GL_FLAT);
			GL11.glEnable(GL11.GL_CULL_FACE);
			GL11.glCullFace(GL11.GL_BACK);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, Math.max(LEAST, bx), by);
			double hurt = who instanceof EntityLivingBase && ((EntityLivingBase)who).hurtTime > 0 ? 0.45D : 0;
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			bind(SKIN);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++) if (at[i] != null && model.boxes.get(i).material <= GuardianModel.GOLD) GuardianModel.sides(t, at[i], model.boxes.get(i), 0, true, 1, 1 - hurt, 1 - hurt, 1);
			t.draw();
			// the line around everything, as in a drawing
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glCullFace(GL11.GL_FRONT);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++) if (at[i] != null) GuardianModel.sides(t, at[i], model.boxes.get(i), 0.13D, false, 0.05D + 0.5D * hurt, 0.04D, 0.10D, 1);
			t.draw();
			GL11.glCullFace(GL11.GL_BACK);
			// the stones shine by themselves
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++){
				GuardianModel.Box box = model.boxes.get(i);
				if (at[i] == null || box.material < GuardianModel.CRYSTAL) continue;
				double on = lit(box, state, time, supreme), white = 0.10D + 0.30D * supreme + 0.6D * state.flare(Math.max(0, box.plate) & 3);
				float[] c = TINTS[Math.max(0, box.plate)];
				GuardianModel.sides(t, at[i], box, 0, true, on * (c[0] + (1 - c[0]) * white), on * (c[1] + (1 - c[1]) * white), on * (c[2] + (1 - c[2]) * white), 1);
			}
			t.draw();
			lights(t, at, state, time, supreme, full);
		} finally {
			GL11.glPopMatrix();
			GL11.glPopAttrib();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
			GL11.glColor4f(1, 1, 1, 1);
		}
	}

	private static void bind(ResourceLocation texture){
		Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
	}

	// ---------------------------------------------------------------- how it moves

	/** What the game only tells its own armour: crouching, and what the hands hold. */
	private void hands(Entity who){
		heldItemRight = heldItemLeft = 0;
		aimedBow = false;
		isSneak = who != null && who.isSneaking();
		if (!(who instanceof EntityPlayer)) return;
		EntityPlayer player = (EntityPlayer)who;
		ItemStack held = player.inventory.getCurrentItem();
		if (held == null) return;
		heldItemRight = 1;
		if (player.getItemInUseCount() <= 0) return;
		EnumAction action = held.getItemUseAction();
		if (action == EnumAction.block) heldItemRight = 3;
		else if (action == EnumAction.bow) aimedBow = true;
	}

	/** Everything that hangs from a limb has to follow it. */
	private void limbs(double[][] bones){
		if (slot == 0) limb(bones, "head", bipedHead, 0, 0, 0);
		if (slot == 1){
			limb(bones, "body", bipedBody, 0, 0, 0);
			limb(bones, "armL", bipedLeftArm, 5, 2, 0);
			limb(bones, "armR", bipedRightArm, -5, 2, 0);
		}
		if (slot == 2){
			limb(bones, "waist", bipedBody, 0, 0, 0);
			limb(bones, "legL", bipedLeftLeg, 1.9D, 12, 0);
			limb(bones, "legR", bipedRightLeg, -1.9D, 12, 0);
		}
		if (slot == 3){
			limb(bones, "bootL", bipedLeftLeg, 1.9D, 12, 0);
			limb(bones, "bootR", bipedRightLeg, -1.9D, 12, 0);
		}
	}

	/** The game's own bodies hang head down and look the other way: x stays, y is 24 - y, z is -z. */
	private static final double[] OVER = {1, 0, 0, 0, 0, -1, 0, 24, 0, 0, -1, 0};

	private static void limb(double[][] bones, String name, ModelRenderer part, double x, double y, double z){
		double[] m = GuardianShapes.at(part.rotationPointX, part.rotationPointY, part.rotationPointZ);
		m = GuardianShapes.turned(m, 2, Math.toDegrees(part.rotateAngleZ));
		m = GuardianShapes.turned(m, 1, Math.toDegrees(part.rotateAngleY));
		m = GuardianShapes.turned(m, 0, Math.toDegrees(part.rotateAngleX));
		m = GuardianShapes.times(GuardianShapes.times(OVER, GuardianShapes.moved(m, -x, -y, -z)), OVER);
		int top = model.bone(name);
		boolean[] mine = new boolean[bones.length];
		for (int i = top; i < bones.length; i++){
			int parent = model.bones.get(i).parent;
			mine[i] = i == top || parent >= 0 && mine[parent];
			if (mine[i]) bones[i] = GuardianShapes.times(m, bones[i]);
		}
	}

	/** Turns of the cloth, in degrees. It trails behind as he goes, and it never stands still. */
	private double[][] turns(Entity who, float partial, double time, float swing, float swung){
		double[][] r = new double[model.bones.size()][];
		double back = 0, aside = 0, up = 0;
		if (who instanceof EntityPlayer){
			// as the game does with its own capes
			EntityPlayer p = (EntityPlayer)who;
			double x = GuardianShapes.lerp(p.field_71091_bM, p.field_71094_bP, partial) - GuardianShapes.lerp(p.prevPosX, p.posX, partial);
			double y = GuardianShapes.lerp(p.field_71096_bN, p.field_71095_bQ, partial) - GuardianShapes.lerp(p.prevPosY, p.posY, partial);
			double z = GuardianShapes.lerp(p.field_71097_bO, p.field_71085_bR, partial) - GuardianShapes.lerp(p.prevPosZ, p.posZ, partial);
			double a = Math.toRadians(p.prevRenderYawOffset + MathHelper.wrapAngleTo180_float(p.renderYawOffset - p.prevRenderYawOffset) * partial);
			back = Math.max(0, Math.min(1.3D, x * Math.sin(a) - z * Math.cos(a)));
			aside = Math.max(-0.6D, Math.min(0.6D, x * Math.cos(a) + z * Math.sin(a)));
			up = Math.max(-0.4D, Math.min(1.2D, y));
		}
		double wind = 0.5D + 0.5D * Math.min(1, back * 1.5D);
		if (slot == 0){
			r[model.bone("peak")] = new double[]{16 * back + 14 * up + 3 * Math.sin(time * 0.09D), 0, 0};
			r[model.bone("peak2")] = new double[]{22 * back + 20 * up + 6 * Math.sin(time * 0.09D - 0.9D), 5 * Math.sin(time * 0.06D), 0};
		}else if (slot == 1){
			double lean = isSneak ? 10 : 0;
			for (int s = 0; s < 2; s++) for (int j = 0; j < 4; j++){
				double wave = (1.5D + 2.2D * j) * wind * Math.sin(time * (0.10D + 0.12D * back) - j * 0.9D + s * 1.3D);
				r[model.bone("cape" + "LR".charAt(s) + "abcd".charAt(j))] = new double[]{(j == 0 ? 8 - lean + 26 * back + 24 * up : 4 + 13 * back + 11 * up) + wave, 0, (s == 0 ? 1 : -1) * (j == 0 ? 3 + 5 * back : 1.5D * back) + 8 * aside + 1.5D * Math.sin(time * 0.07D - j * 0.7D + s * 2)};
			}
		}else if (slot == 2){
			double left = Math.toDegrees(bipedLeftLeg.rotateAngleX), right = Math.toDegrees(bipedRightLeg.rotateAngleX), ahead = Math.min(0, Math.min(left, right)), behind = Math.max(0, Math.max(left, right));
			r[model.bone("tab")] = new double[]{ahead * 0.85D - 3 + 2 * Math.sin(time * 0.08D), 0, 2 * Math.sin(time * 0.06D)};
			r[model.bone("tab2")] = new double[]{-ahead * 0.5D + 6 * back + 4 * Math.sin(time * 0.08D - 1), 0, 0};
			for (int s = 0; s < 2; s++){
				int side = s == 0 ? 1 : -1;
				r[model.bone("coat" + "LR".charAt(s))] = new double[]{14 * back + 8 * up + 2.5D * Math.sin(time * 0.09D + s * 2) + 0.35D * (s == 0 ? left : right), 0, side * (5 + (behind - ahead) * 0.10D + 9 * Math.max(0, up))};
				r[model.bone("coat" + "LR".charAt(s) + "2")] = new double[]{10 * back + 6 * up + 4 * Math.sin(time * 0.09D - 1 + s * 2), 0, side * 5};
			}
		}
		return r;
	}

	/** Where the stone of a piece floats: a fan behind the shoulders, or a wheel that turns while his magic is supreme. */
	private static double[] stone(int which, double time, double supreme, boolean full){
		double a = Math.toRadians(FAN[which]), wheel = time * 0.16D + which * Math.PI / 2, r = 13.5D + 1.0D * supreme;
		// the whole set turns as a wheel; a single stone only rises and sinks
		double x = GuardianShapes.lerp(Math.cos(a), Math.cos(wheel), supreme) * r, y = GuardianShapes.lerp(Math.sin(a) * 0.95D, Math.sin(wheel), supreme) * r;
		double[] m = GuardianShapes.at(x, 21.5D + y + 0.8D * Math.sin(time * 0.08D + which * 1.7D), -9.5D - (full ? 0 : 0.5D));
		m = GuardianShapes.turned(m, 2, -Math.toDegrees(Math.atan2(x, y)) * (0.45D + 0.55D * supreme));
		return GuardianShapes.turned(m, 1, time * (2.0D + 9.0D * supreme) + which * 40);
	}

	// ---------------------------------------------------------------- light

	private static double lit(GuardianModel.Box box, ArchmageAura.State state, double time, double supreme){
		boolean floats = model.bones.get(box.bone).parent < 0 && box.bone >= model.bone("orb0");
		double beat = 0.88D + 0.12D * Math.sin(time * 0.14D + Math.max(0, box.plate));
		// a lit one is far brighter than one that waits
		return floats && !state.lit(box.plate) && supreme <= 0 ? 0.50D * beat : beat;
	}

	/** Light around the stones, the circle behind his back, and flames in four colours while his magic is supreme. */
	private void lights(Tessellator t, double[][] at, ArchmageAura.State state, double time, double supreme, boolean full){
		if (AMCore.config.NoGFX()) return;
		// where the eye is, and what is right and up for it, in the space of his body
		MATRIX.clear();
		GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
		double s2 = sq(MATRIX.get(0)) + sq(MATRIX.get(1)) + sq(MATRIX.get(2)), s = Math.sqrt(s2);
		if (s < 1.0E-7D) return;
		double[] eye = new double[3];
		double[][] view = new double[2][3];
		for (int c = 0; c < 3; c++){
			view[0][c] = MATRIX.get(c * 4) / s;
			view[1][c] = MATRIX.get(c * 4 + 1) / s;
			eye[c] = -(MATRIX.get(c * 4) * MATRIX.get(12) + MATRIX.get(c * 4 + 1) * MATRIX.get(13) + MATRIX.get(c * 4 + 2) * MATRIX.get(14)) / s2;
		}
		GL11.glTranslated(eye[0], eye[1], eye[2]);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glDepthMask(false);
		GL11.glShadeModel(GL11.GL_SMOOTH);
		GuardianDraw.additive();
		if (slot == 1 && full){
			bind(CIRCLE);
			t.startDrawingQuads();
			double z = -11 - eye[2], y = 21.5D - eye[1], x = -eye[0];
			for (int i = 0; i < 2; i++){
				double size = i == 0 ? 13.5D : 8.5D, turn = Math.toRadians(time * (i == 0 ? 0.9D : -1.6D) * (1 + 3 * supreme)), c = Math.cos(turn) * size, d = Math.sin(turn) * size;
				GuardianDraw.colour(t, STARLIGHT, 0.1D + 0.3D * supreme, 0.42D + 0.45D * supreme);
				t.addVertexWithUV(x - c + d, y - d - c, z, 0, 0);
				t.addVertexWithUV(x + c + d, y + d - c, z, 1, 0);
				t.addVertexWithUV(x + c - d, y + d + c, z, 1, 1);
				t.addVertexWithUV(x - c - d, y - d + c, z, 0, 1);
			}
			t.draw();
		}
		bind(GuardianDraw.STAR);
		t.startDrawingQuads();
		for (int i = 0; i < at.length; i++){
			GuardianModel.Box box = model.boxes.get(i);
			if (at[i] == null || box.plate < 0) continue;
			double most = Math.max(box.hx, Math.max(box.hy, box.hz));
			// the wings at the ankles and the soles have no star
			if (box.hy > 2.0D && box.hx < 0.5D || box.hy < 0.3D) continue;
			double on = lit(box, state, time, supreme), size = (box.hx == 1.0D && box.hy == 1.4D ? 5.5D : 2.4D + 1.2D * most) * (0.75D + 0.35D * on + 0.35D * supreme + 0.8D * state.flare(box.plate & 3));
			double[] p = {at[i][3] - eye[0], at[i][7] - eye[1], at[i][11] - eye[2]}, n = GuardianShapes.unit(p);
			GuardianDraw.colour(t, TINTS[box.plate], 0.15D, 0.8D * on * on);
			GuardianDraw.sprite(t, view, p[0] - n[0] * 1.6D, p[1] - n[1] * 1.6D, p[2] - n[2] * 1.6D, size, 0);
		}
		t.draw();
		if (supreme > 0) wheel(t, eye, time, supreme);
		if (supreme > 0 && slot == 1) flames(t, eye, view, supreme);
	}

	/** What the stone of this piece leaves behind as it turns. */
	private void wheel(Tessellator t, double[] eye, double time, double supreme){
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		double[][] s = new double[13][];
		double r = 13.5D + supreme;
		for (int i = 0; i < s.length; i++){
			double back = i / (s.length - 1.0D), a = time * 0.16D + slot * Math.PI / 2 - 1.35D * back;
			s[i] = new double[]{Math.cos(a) * r - eye[0], 21.5D + Math.sin(a) * r - eye[1], -9.5D - eye[2], 2.3D * (1 - back), 1 - back};
		}
		t.startDrawingQuads();
		ArchmageLight.ribbon(t, s, TINTS[slot], 0.1D, 0.8D * supreme);
		for (double[] p : s) p[3] *= 0.35D;
		ArchmageLight.ribbon(t, s, TINTS[slot], 0.8D, 0.9D * supreme);
		t.draw();
		GL11.glEnable(GL11.GL_TEXTURE_2D);
	}

	/** Tongues of flame all around him, one colour of each stone, that climb and go out at their tips. */
	private static void flames(Tessellator t, double[] eye, double[][] view, double supreme){
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		double now = GuardianDraw.now();
		double[] right = GuardianShapes.unit(new double[]{view[0][0], 0, view[0][2]}), away = GuardianShapes.unit(new double[]{-eye[0], 0, -eye[2]});
		int n = AMCore.config.LowGFX() ? 9 : 19;
		t.startDrawingQuads();
		for (int i = 0; i < n; i++){
			// each has its own short life, and is another flame in the next
			double beat = now * (1.5D + 0.7D * GuardianShapes.hash(7, i, 1)) + GuardianShapes.hash(7, i, 2), k = beat - Math.floor(beat);
			long turn = (long)Math.floor(beat);
			double side = (i / (n - 1.0D) * 2 - 1) * 16 + 2 * GuardianShapes.hash(turn, i, 3), far = Math.min(1, Math.abs(side) / 18);
			double foot = 12 * (1 - far) * GuardianShapes.hash(turn, i, 4) + 9 * k, tall = (26 + 18 * GuardianShapes.hash(turn, i, 5)) * (1.15D - 0.45D * far) * GuardianShapes.easeOut(k * 2.5D) * (1 - 0.45D * k) * supreme;
			double on = Math.sin(Math.PI * k) * supreme, bend = 5 * Math.sin(now * 5 + i * 1.9D) + side * 0.12D;
			double[] at = {right[0] * side + away[0] * 3 - eye[0], foot - eye[1], right[2] * side + away[2] * 3 - eye[2]};
			float[] tint = TINTS[(int)(turn + i) & 3];
			ArchmageLight.flame(t, at, right, 5.0D, tall, bend, tint, 0, 0.85D * on);
			ArchmageLight.flame(t, at, right, 2.0D, tall * 0.7D, bend * 0.5D, tint, 0.5D, 0.75D * on);
		}
		t.draw();
		GL11.glEnable(GL11.GL_TEXTURE_2D);
	}

	private static double sq(double v){
		return v * v;
	}
}

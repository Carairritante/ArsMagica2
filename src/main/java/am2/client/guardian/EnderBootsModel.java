package am2.client.guardian;

import am2.playerextensions.ExtendedProperties;
import com.google.common.collect.MapMaker;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The Ender Guardian's boots on a player: his black plates and pale claws over a leg of void, and a wing at each ankle
 * that opens when its wearer runs, falls or stands on the ceiling. Drawn like the Guardian, with the game's own textures.
 */
public final class EnderBootsModel extends ModelBiped {
	public static final EnderBootsModel INSTANCE = new EnderBootsModel();
	private static final int LEAST = 9 << 4, SIDES = 2;
	private static final double WING = 0.16D;
	/** The boot of the left leg, which is at +x: its toes at +z, the hip at 0 and the ground at -12, in units. */
	private static final List<GuardianModel.Box> LEFT = new ArrayList<GuardianModel.Box>(), RIGHT = new ArrayList<GuardianModel.Box>();
	private static final Map<Entity, double[]> SPREAD = new MapMaker().weakKeys().makeMap();
	private static final FloatBuffer MATRIX = GLAllocation.createDirectFloatBuffer(16);

	static {
		// the void that is the leg
		box(GuardianModel.CRYSTAL, 0.2D, -7.0D, 0, 4.5D, 7.2D, 4.7D, 0, 0, 0);
		// foot: heel, instep, toes and sole; all of it leans out, so that the two never meet
		box(GuardianModel.STONE, 0.45D, -10.4D, -0.3D, 4.6D, 2.6D, 5.4D, 0, 0, 0);
		box(GuardianModel.STONE, 0.45D, -9.4D, 2.3D, 3.6D, 1.6D, 3.4D, 27, 0, 0);
		box(GuardianModel.STONE, 0.45D, -10.8D, 3.6D, 4.2D, 1.7D, 3.0D, 9, 0, 0);
		box(GuardianModel.GOLD, 0.45D, -11.7D, 0.7D, 4.9D, 0.6D, 7.2D, 0, 0, 0);
		// claws
		for (int i = -1; i <= 1; i++){
			box(GuardianModel.GOLD, 0.5D + 1.45D * i, -10.7D, 5.5D, 0.95D, 1.2D, 1.8D, 18, 8 * i, 0);
			box(GuardianModel.GOLD, 0.5D + 1.6D * i, -11.2D, 6.8D, 0.65D, 0.8D, 1.7D, 32, 8 * i, 0);
			box(GuardianModel.GOLD, 0.5D + 1.75D * i, -11.65D, 7.8D, 0.35D, 0.45D, 1.2D, 26, 8 * i, 0);
		}
		// a spur at the heel
		box(GuardianModel.GOLD, 0.4D, -9.6D, -3.4D, 1.3D, 1.3D, 2.0D, 24, 0, 0);
		box(GuardianModel.GOLD, 0.4D, -8.5D, -4.8D, 0.8D, 0.8D, 2.1D, 46, 0, 0);
		box(GuardianModel.GOLD, 0.4D, -7.0D, -5.7D, 0.4D, 0.4D, 1.8D, 66, 0, 0);
		// shin: three plates, each over the one below, and the edge of a blade down the middle
		box(GuardianModel.STONE, 0.3D, -8.4D, 2.6D, 3.6D, 2.2D, 1.0D, 4, 0, 0);
		box(GuardianModel.STONE, 0.3D, -6.6D, 2.85D, 4.0D, 2.4D, 1.1D, 8, 0, 0);
		box(GuardianModel.STONE, 0.3D, -4.6D, 3.15D, 4.4D, 2.6D, 1.2D, 12, 0, 0);
		box(GuardianModel.GOLD, 0.3D, -8.0D, 3.3D, 0.6D, 2.6D, 0.8D, 6, 0, 0);
		// horns to the sides of the shin, swept up like those of his head
		for (int i = -1; i <= 1; i += 2){
			box(GuardianModel.GOLD, 0.3D + 1.95D * i, -3.2D, 3.5D, 0.8D, 2.0D, 0.9D, 20, 0, -20 * i);
			box(GuardianModel.GOLD, 0.3D + 2.4D * i, -1.8D, 4.0D, 0.45D, 1.6D, 0.5D, 26, 0, -8 * i);
		}
		// knee: a blade that points up
		box(GuardianModel.STONE, 0.3D, -2.9D, 3.7D, 1.9D, 1.9D, 0.9D, 16, 0, 45);
		box(GuardianModel.GOLD, 0.3D, -1.7D, 4.2D, 1.0D, 2.4D, 0.7D, 16, 0, 0);
		box(GuardianModel.GOLD, 0.3D, 0.0D, 4.65D, 0.45D, 1.8D, 0.4D, 16, 0, 0);
		// sides, open to the void in between
		box(GuardianModel.STONE, 2.8D, -5.6D, 0.2D, 0.9D, 4.6D, 3.2D, 0, 0, -6);
		box(GuardianModel.STONE, 2.7D, -8.6D, 0.4D, 0.7D, 1.4D, 2.2D, 0, 0, 6);
		box(GuardianModel.STONE, 0.3D, -6.4D, -2.7D, 3.2D, 4.4D, 0.9D, -4, 0, 0);
		// cuff
		box(GuardianModel.GOLD, 0.35D, -3.4D, 0, 4.9D, 0.6D, 5.4D, 0, 0, 0);
		box(GuardianModel.STONE, 3.2D, -2.3D, 0, 0.7D, 2.8D, 2.2D, 0, 0, -16);
		box(GuardianModel.GOLD, 3.75D, -0.6D, 0, 0.4D, 1.8D, 0.9D, 0, 0, -20);
		// the eye on the shin, and one on the outside where the wing comes from
		box(GuardianModel.CORE, 0.3D, -5.0D, 3.8D, 1.2D, 1.2D, 0.6D, 12, 0, 45);
		box(GuardianModel.CORE, 3.35D, -6.3D, 0.1D, 0.5D, 1.0D, 1.0D, 45, 0, -5);
		for (GuardianModel.Box b : LEFT) RIGHT.add(mirrored(b));
	}

	private EnderBootsModel(){
		super(0.0F);
	}

	private static void box(int material, double x, double y, double z, double sx, double sy, double sz, double rx, double ry, double rz){
		LEFT.add(box(new GuardianModel.Box(), material, x, y, z, sx / 2, sy / 2, sz / 2, rx, ry, rz, LEFT.size()));
	}

	private static GuardianModel.Box box(GuardianModel.Box b, int material, double x, double y, double z, double hx, double hy, double hz, double rx, double ry, double rz, int seed){
		b.material = material;
		b.x = x;
		b.y = y;
		b.z = z;
		b.hx = hx;
		b.hy = hy;
		b.hz = hz;
		b.turn = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(0, 0, 0), 2, rz), 1, ry), 0, rx);
		double[][] size = {{hx, hz}, {hx, hz}, {hx, hy}, {hx, hy}, {hz, hy}, {hz, hy}};
		for (int f = 0; f < 6; f++){
			// as fine as the skin of the player, from another corner of the block for each side
			double u = Math.floor(16 * GuardianShapes.hash(seed, f, 1)) / 16, v = Math.floor(16 * GuardianShapes.hash(seed, f, 2)) / 16;
			b.uv[f * 4] = u;
			b.uv[f * 4 + 1] = v;
			b.uv[f * 4 + 2] = u + size[f][0] / 8;
			b.uv[f * 4 + 3] = v + size[f][1] / 8;
		}
		return b;
	}

	private static GuardianModel.Box mirrored(GuardianModel.Box b){
		GuardianModel.Box m = new GuardianModel.Box();
		m.material = b.material;
		m.x = -b.x;
		m.y = b.y;
		m.z = b.z;
		m.hx = b.hx;
		m.hy = b.hy;
		m.hz = b.hz;
		m.turn = b.turn.clone();
		// a turn seen in a mirror across x
		for (int i : new int[]{1, 2, 4, 8}) m.turn[i] = -m.turn[i];
		System.arraycopy(b.uv, 0, m.uv, 0, b.uv.length);
		return m;
	}

	static List<GuardianModel.Box> boxes(int side){
		return side > 0 ? LEFT : RIGHT;
	}

	@Override
	public void render(Entity entity, float swing, float much, float age, float yaw, float pitch, float scale){
		// the game draws an armour again for the shine of its enchantment and for the red of a blow: this one has its own light
		if (GL11.glGetInteger(GL11.GL_DEPTH_FUNC) == GL11.GL_EQUAL || !GL11.glIsEnabled(GL11.GL_TEXTURE_2D)) return;
		isSneak = entity != null && entity.isSneaking();
		setRotationAngles(swing, much, age, yaw, pitch, scale, entity);
		double open = spread(entity, age);
		boolean hurt = entity instanceof net.minecraft.entity.EntityLivingBase && ((net.minecraft.entity.EntityLivingBase)entity).hurtTime > 0;
		for (int side = 1; side >= -1; side -= SIDES){
			ModelRenderer leg = side > 0 ? bipedLeftLeg : bipedRightLeg;
			GL11.glPushMatrix();
			leg.postRender(scale);
			GL11.glScalef(scale, scale, scale);
			GL11.glRotatef(180, 1, 0, 0);
			boot(side, open, age, hurt);
			GL11.glPopMatrix();
		}
	}

	/** How far the wings are open, 0..1, following slowly what the wearer does. */
	private static double spread(Entity e, double age){
		if (!(e instanceof EntityPlayer)) return 0.35D;
		double wanted = !e.onGround || ExtendedProperties.For((EntityPlayer)e).getIsFlipped() ? 1.0D : e.isSprinting() ? 0.8D : 0.3D;
		double[] s = SPREAD.get(e);
		if (s == null) SPREAD.put(e, s = new double[]{wanted, age});
		double k = 1 - Math.pow(0.78D, Math.max(0, Math.min(20, age - s[1])));
		s[0] += (wanted - s[0]) * k;
		s[1] = age;
		return s[0];
	}

	/** One boot, where the matrix has the hip at 0, up at +y and ahead at +z, in units. */
	static void boot(int side, double open, double age, boolean hurt){
		List<GuardianModel.Box> boxes = boxes(side);
		double[][] at = new double[boxes.size()][];
		for (int i = 0; i < at.length; i++) at[i] = GuardianShapes.times(GuardianShapes.at(boxes.get(i).x, boxes.get(i).y, boxes.get(i).z), boxes.get(i).turn);
		float[] pose = new float[EnderPose.SIZE], light = EnderBody.PURPLE;
		pose[EnderPose.WS] = (float)GuardianShapes.lerp(0.25D, 1.0D, open);
		pose[EnderPose.WF] = (float)GuardianShapes.lerp(26, 38, open);
		pose[EnderPose.WW] = (float)GuardianShapes.lerp(-66, -38, open);
		List<double[]> skin = new ArrayList<double[]>(), edge = new ArrayList<double[]>();
		double beat = (5 + 13 * open) * Math.sin(age * (0.14D + 0.22D * open));
		double[] root = GuardianShapes.moved(GuardianShapes.scaled(GuardianShapes.at(3.2D * side, -6.2D, -0.6D), WING), -3.5D * side, -49, 4);
		double[][] bones = EnderBody.wing(root, side, pose, beat, age, skin, edge);
		// light bones would vanish at this size
		for (double[] b : bones){
			b[6] *= 1.7D;
			b[7] *= 1.7D;
		}

		Tessellator t = Tessellator.instance;
		float bx = OpenGlHelper.lastBrightnessX, by = OpenGlHelper.lastBrightnessY;
		MATRIX.clear();
		GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, MATRIX);
		boolean world = MATRIX.get(11) != 0;
		double lens = MATRIX.get(0) * MATRIX.get(5) * MATRIX.get(10);
		MATRIX.clear();
		GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
		float[] m = new float[16];
		MATRIX.get(m);
		double[] right = GuardianShapes.unit(new double[]{m[0], m[4], m[8]}), up = GuardianShapes.unit(new double[]{m[1], m[5], m[9]});
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_POLYGON_BIT | GL11.GL_TEXTURE_BIT);
		try {
			RenderHelper.disableStandardItemLighting();
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_BLEND);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glDepthMask(true);
			GL11.glShadeModel(GL11.GL_FLAT);
			GL11.glEnable(GL11.GL_CULL_FACE);
			// a mirror among the turns or in the lens, as in the screens of the game, where y goes down, turns every side around
			boolean mirror = determinant(m) * lens > 0;
			int back = mirror ? GL11.GL_FRONT : GL11.GL_BACK, front = mirror ? GL11.GL_BACK : GL11.GL_FRONT;
			GL11.glCullFace(back);
			if (world) OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, Math.max(LEAST, bx), by);
			double red = hurt ? 0.45D : 1;
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			EnderBody.bind(EnderBody.PLATE);
			t.startDrawingQuads();
			for (int i = 0; i < at.length; i++) if (boxes.get(i).material == GuardianModel.STONE) GuardianModel.sides(t, at[i], boxes.get(i), 0, true, 1, red, red, 1);
			t.draw();
			EnderBody.bind(EnderBody.BONE);
			t.startDrawingQuads();
			for (int i = 0; i < at.length; i++) if (boxes.get(i).material == GuardianModel.GOLD) GuardianModel.sides(t, at[i], boxes.get(i), 0, true, 0.86D, 0.74D * red, red, 1);
			for (double[] r : bones) EnderBody.rod(t, r, 0, 0.72D, 0.60D * red, 0.90D * red);
			t.draw();
			// ink around everything
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glCullFace(front);
			t.startDrawingQuads();
			for (int i = 0; i < at.length; i++) if (boxes.get(i).material != GuardianModel.CRYSTAL) GuardianModel.sides(t, at[i], boxes.get(i), 0.16D, false, 0.10D, 0.02D, 0.15D, 1);
			for (double[] r : bones) EnderBody.rod(t, r, 0.10D, 0.10D, 0.02D, 0.15D);
			t.draw();
			GL11.glCullFace(back);
			// from here on it shines by itself
			if (world) OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			for (int i = 0; i < at.length; i++) if (boxes.get(i).material == GuardianModel.CRYSTAL) EnderBody.faces(skin, at[i], boxes.get(i));
			GL11.glDisable(GL11.GL_CULL_FACE);
			sky(skin, m, right, up, light, age, world);
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glDepthMask(false);
			GL11.glShadeModel(GL11.GL_SMOOTH);
			GuardianDraw.additive();
			t.startDrawingQuads();
			double pulse = 0.85D + 0.15D * Math.sin(age * 0.2D);
			t.setColorRGBA_F(0.80F, 0.45F, 1.0F, 0.95F);
			for (double[] e : edge) EnderBody.rod(t, new double[]{e[0], e[1], e[2], e[3], e[4], e[5], 0.11D, 0.11D}, 0.02D, 0.80D, 0.42D, 1.0D);
			flames(t, right, side, open, age);
			t.draw();
			// a rim of light, and the eyes
			GL11.glEnable(GL11.GL_CULL_FACE);
			GL11.glCullFace(front);
			t.startDrawingQuads();
			for (int i = 0; i < at.length; i++) if (boxes.get(i).material == GuardianModel.STONE) GuardianModel.sides(t, at[i], boxes.get(i), 0.42D, false, light[0], light[1], light[2], 0.42D * pulse);
			t.draw();
			GL11.glCullFace(back);
			GuardianDraw.normal();
			t.startDrawingQuads();
			for (int i = 0; i < at.length; i++) if (boxes.get(i).material == GuardianModel.CORE) GuardianModel.sides(t, at[i], boxes.get(i), 0.02D, false, 0.90D * pulse, 0.55D * pulse, pulse, 1);
			t.draw();
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			GuardianDraw.additive();
			EnderBody.bind(GuardianDraw.STAR);
			t.startDrawingQuads();
			GuardianDraw.colour(t, light, 0.25D, 0.75D * pulse);
			for (int i = 0; i < at.length; i++) if (boxes.get(i).material == GuardianModel.CORE) GuardianDraw.sprite(t, new double[][]{right, up}, at[i][3] + (Math.abs(at[i][3]) > 1 ? 0.5D * side : 0), at[i][7], at[i][11] + (Math.abs(at[i][3]) > 1 ? 0 : 0.6D), 2.2D * pulse, 0);
			t.draw();
		} finally {
			GL11.glPopAttrib();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
			GL11.glColor4f(1, 1, 1, 1);
		}
	}

	private static double determinant(float[] m){
		return m[0] * (m[5] * m[10] - m[6] * m[9]) - m[4] * (m[1] * m[10] - m[2] * m[9]) + m[8] * (m[1] * m[6] - m[2] * m[5]);
	}

	/** The sky of the End stays where it is behind the boots, however they are turned: in the world it is laid out from the eye. */
	private static void sky(List<double[]> quads, float[] m, double[] right, double[] up, float[] light, double age, boolean world){
		if (!world){
			double s = 0.35D;
			EnderBody.sky(quads, new double[][]{{right[0] * s, right[1] * s, right[2] * s}, {up[0] * s, up[1] * s, up[2] * s}}, light, age, false, 1);
			return;
		}
		List<double[]> seen = new ArrayList<double[]>();
		for (double[] q : quads){
			double[] e = new double[12];
			for (int i = 0; i < 12; i += 3) for (int c = 0; c < 3; c++) e[i + c] = m[c] * q[i] + m[4 + c] * q[i + 1] + m[8 + c] * q[i + 2] + m[12 + c];
			seen.add(e);
		}
		GL11.glPushMatrix();
		GL11.glLoadIdentity();
		EnderBody.sky(seen, new double[][]{{1, 0, 0}, {0, 1, 0}}, light, age, true, 1);
		GL11.glPopMatrix();
	}

	/** Void burning up out of the cuff and the heel, twelve drawings a second. */
	private static void flames(Tessellator t, double[] right, int side, double open, double age){
		long frame = (long)Math.floor(age * 0.6D);
		double[] flat = GuardianShapes.unit(new double[]{right[0], 0, right[2]}), up = {0, 1, 0};
		for (int i = 0; i < 9; i++){
			double a = i * Math.PI * 2 / 9, tall = (2.0D + 2.6D * GuardianShapes.hash(frame, i, side + 3)) * (0.7D + 0.6D * open);
			GuardianDraw.colour(t, EnderBody.PURPLE, 0.15D, 0.42D);
			GuardianDraw.flame(t, new double[]{Math.cos(a) * 2.7D, -3.6D, Math.sin(a) * 2.7D}, flat, up, 0.8D, tall, (GuardianShapes.hash(frame, i, side + 7) - 0.5D) * 1.8D);
		}
		for (int i = 0; i < 4; i++){
			double[] out = {0, 0.75D, -0.66D};
			GuardianDraw.colour(t, EnderBody.PURPLE, 0.1D, 0.38D);
			GuardianDraw.flame(t, new double[]{(i - 1.5D) * 1.1D, -10.5D, -2.8D}, flat, out, 0.7D, (2.0D + 3.0D * GuardianShapes.hash(frame, i, side + 11)) * (0.6D + 0.9D * open), (GuardianShapes.hash(frame, i, side + 13) - 0.5D) * 1.5D);
		}
	}
}

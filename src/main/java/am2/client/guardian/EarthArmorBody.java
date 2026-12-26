package am2.client.guardian;

import am2.AMCore;
import am2.armor.earth.EarthArmorPower;
import am2.armor.earth.EarthArmorState;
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
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;
import java.util.List;

/**
 * Draws the Earth Guardian's chestplate on whoever wears it, the way the Guardian itself is drawn: flat shades, an ink
 * line around each stone, and light in its runes, crystals and core. While its heart burns all of it is on fire.
 */
public final class EarthArmorBody extends ModelBiped {
	public static final EarthArmorBody INSTANCE = new EarthArmorBody();
	private static final ResourceLocation BODY = new ResourceLocation("arsmagica2", "textures/guardian/earth_body.png"), RUNES = new ResourceLocation("arsmagica2", "textures/guardian/earth_runes.png");
	/** Its own power lights it a little: it is never black, not even in a cave. */
	private static final float LEAST = 6 << 4;
	private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);

	private EarthArmorBody(){}

	@Override
	public void render(Entity entity, float swing, float swung, float age, float yaw, float pitch, float unit){
		// the game draws an armour again for its glint and when it is hurt, only over what is there already
		if (GL11.glGetInteger(GL11.GL_DEPTH_FUNC) == GL11.GL_EQUAL) return;
		ItemStack worn = entity == null ? null : EarthArmorPower.worn(entity);
		double[][] bones = {GuardianShapes.at(0, 0, 0), GuardianShapes.at(5, -2, 0), GuardianShapes.at(-5, -2, 0)};
		if (entity != null){
			pose(entity);
			setRotationAngles(swing, swung, age, yaw, pitch, unit, entity);
			bones = new double[][]{bone(bipedBody), bone(bipedRightArm), bone(bipedLeftArm)};
		}
		long now = Minecraft.getMinecraft().theWorld == null ? 0 : Minecraft.getMinecraft().theWorld.getTotalWorldTime();
		int plates = worn == null ? 0 : EarthArmorState.plates(worn), rage = worn == null ? 0 : EarthArmorState.rage(worn, now);
		boolean resting = worn != null && rage == 0 && EarthArmorState.rest(worn, now) > 0;
		float hurt = entity instanceof EntityLivingBase ? ((EntityLivingBase)entity).hurtTime / 10.0F : 0;
		draw(bones, plates, GuardianShapes.clamp(rage / 20.0D), resting, hurt, age, unit);
	}

	/** The held things and the stance, which the game only tells its own armour. */
	private void pose(Entity entity){
		isSneak = entity.isSneaking();
		aimedBow = false;
		heldItemRight = 0;
		if (!(entity instanceof EntityLivingBase)) return;
		ItemStack held = ((EntityLivingBase)entity).getHeldItem();
		heldItemRight = held == null ? 0 : 1;
		if (held == null || !(entity instanceof EntityPlayer) || ((EntityPlayer)entity).getItemInUseCount() <= 0) return;
		if (held.getItemUseAction() == EnumAction.block) heldItemRight = 3;
		aimedBow = held.getItemUseAction() == EnumAction.bow;
	}

	/** Where a bone of the player is, y up: the model of the game is this one upside down. */
	private static double[] bone(ModelRenderer r){
		double[] m = GuardianShapes.at(-r.rotationPointX, -r.rotationPointY, r.rotationPointZ);
		m = GuardianShapes.turned(m, 2, Math.toDegrees(r.rotateAngleZ));
		return GuardianShapes.turned(GuardianShapes.turned(m, 1, -Math.toDegrees(r.rotateAngleY)), 0, -Math.toDegrees(r.rotateAngleX));
	}

	private static void draw(double[][] bones, int plates, double rage, boolean resting, float hurt, double age, float unit){
		List<EarthArmorModel.Piece> pieces = EarthArmorModel.PIECES;
		double time = GuardianDraw.now() * 20.0D;
		double[][] at = new double[pieces.size()][];
		for (int i = 0; i < at.length; i++){
			EarthArmorModel.Piece piece = pieces.get(i);
			if (piece.plate >= plates) continue;
			GuardianModel.Box box = piece.box;
			at[i] = GuardianShapes.times(GuardianShapes.moved(piece.plate >= 0 ? plate(piece.plate, time, rage) : bones[piece.bone], box.x, box.y, box.z), box.turn);
		}
		float[] light = GuardianDraw.mix(GuardianDraw.JADE, GuardianDraw.EMBER, rage);
		double beat = 0.86D + 0.14D * Math.sin(time * (0.16D + 0.4D * rage));
		Tessellator t = Tessellator.instance;
		float bx = OpenGlHelper.lastBrightnessX, by = OpenGlHelper.lastBrightnessY;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_POLYGON_BIT);
		GL11.glPushMatrix();
		try {
			GL11.glScalef(-unit, -unit, unit);
			if (bx < LEAST) OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, LEAST, by);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_BLEND);
			GL11.glEnable(GL11.GL_ALPHA_TEST);
			GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
			GL11.glShadeModel(GL11.GL_FLAT);
			GL11.glEnable(GL11.GL_CULL_FACE);
			GL11.glCullFace(GL11.GL_BACK);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			Minecraft.getMinecraft().getTextureManager().bindTexture(BODY);
			t.startDrawingQuads();
			for (int i = 0; i < at.length; i++) if (at[i] != null && pieces.get(i).box.material <= GuardianModel.GOLD) GuardianModel.sides(t, at[i], pieces.get(i).box, 0, true, 1, 1 - 0.45D * hurt, 1 - 0.45D * hurt, 1);
			t.draw();
			// ink
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glCullFace(GL11.GL_FRONT);
			t.startDrawingQuads();
			for (int i = 0; i < at.length; i++){
				if (at[i] == null) continue;
				if (pieces.get(i).shard) shard(t, at[i], pieces.get(i).box, 0.16D, 0.06D + 0.5D * rage, 0.04D + 0.08D * rage, 0.06D);
				else GuardianModel.sides(t, at[i], pieces.get(i).box, 0.16D, false, 0.06D + 0.5D * rage, 0.04D + 0.08D * rage, 0.06D, 1);
			}
			t.draw();
			GL11.glCullFace(GL11.GL_BACK);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			// from here on it shines by itself
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			t.startDrawingQuads();
			for (int i = 0; i < at.length; i++){
				int material = pieces.get(i).box.material;
				if (at[i] == null || material < GuardianModel.CRYSTAL) continue;
				boolean core = material == GuardianModel.CORE;
				float[] c = core ? GuardianDraw.mix(GuardianDraw.GOLD, light, 0.6D * rage) : light;
				double white = core ? 0.35D : 0.10D, k = core && resting ? 0.35D : beat;
				double r = k * (c[0] + (1 - c[0]) * white), g = k * (c[1] + (1 - c[1]) * white), b = k * (c[2] + (1 - c[2]) * white);
				if (pieces.get(i).shard) shard(t, at[i], pieces.get(i).box, 0, r, g, b);
				else GuardianModel.sides(t, at[i], pieces.get(i).box, 0, !core, r, g, b, 1);
			}
			t.draw();
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glDepthMask(false);
			GuardianDraw.additive();
			Minecraft.getMinecraft().getTextureManager().bindTexture(RUNES);
			t.startDrawingQuads();
			for (int i = 0; i < at.length; i++) if (at[i] != null && pieces.get(i).rune) GuardianModel.sides(t, at[i], pieces.get(i).box, 0.03D, false, light[0] * 0.85D + 0.15D, light[1] * 0.85D + 0.15D, light[2] * 0.85D + 0.15D, 0.65D + 0.35D * beat);
			t.draw();
			double[][] view = view();
			Minecraft.getMinecraft().getTextureManager().bindTexture(GuardianDraw.STAR);
			t.startDrawingQuads();
			for (int i = 0; i < at.length; i++){
				if (at[i] == null || pieces.get(i).box.material != GuardianModel.CORE || resting) continue;
				double[] p = GuardianShapes.apply(at[i], 0, 0, 0);
				GuardianDraw.colour(t, GuardianDraw.mix(GuardianDraw.GOLD, light, 0.4D), 0.3D, 0.7D);
				GuardianDraw.sprite(t, view, p[0], p[1], p[2] - 1.2D, (6.0D + 5.0D * rage) * beat, 0);
			}
			t.draw();
			if (rage > 0 && !AMCore.config.NoGFX()) flames(t, view, light, rage);
		} finally {
			GL11.glPopMatrix();
			GL11.glPopAttrib();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
			GL11.glColor4f(1, 1, 1, 1);
		}
	}

	/** The plates float behind the shoulders, two on each side, like wings. While the heart burns they spread. */
	private static double[] plate(int i, double time, double rage){
		int side = i % 2 == 0 ? 1 : -1;
		boolean high = i < 2;
		double out = (high ? 12.5D : 11.0D) + 2.5D * rage, up = (high ? 4.0D : -5.5D) + 0.6D * Math.sin(time * 0.08D + i * 1.7D) + (high ? 1.5D : -0.5D) * rage;
		double[] m = GuardianShapes.turned(GuardianShapes.at(side * out, up, 7.5D), 1, side * (-24 + 4 * Math.sin(time * 0.05D + i)));
		return GuardianShapes.turned(m, 2, side * ((high ? -24 : -52) - 14 * rage));
	}

	/** A crystal: four sides that swell a little and four that close to a point. grow pushes them out, for its ink. */
	private static void shard(Tessellator t, double[] m, GuardianModel.Box box, double grow, double r, double g, double b){
		double[] high = {-box.hy - grow, box.hy * 0.25D, box.hy + grow * 2.5D}, wide = {0.72D, 1.0D, 0.0D};
		for (int f = 2; f < 6; f++){
			double[] n = GuardianModel.NORMALS[f];
			double s = grow > 0 ? 1.0D : 0.12D + GuardianModel.shade(m[0] * n[0] + m[2] * n[2], m[4] * n[0] + m[6] * n[2], m[8] * n[0] + m[10] * n[2]);
			for (int part = 0; part < 2; part++){
				double p = Math.min(1.0D, grow > 0 ? s : s * (part == 0 ? 0.80D : 1.15D));
				t.setColorOpaque_F((float)(p * r), (float)(p * g), (float)(p * b));
				for (int c = 0; c < 4; c++){
					int[] q = GuardianModel.CORNERS[f][c];
					int level = part + (q[1] > 0 ? 1 : 0);
					double x = q[0] * (box.hx * wide[level] + grow), y = high[level], z = q[2] * (box.hz * wide[level] + grow);
					t.addVertexWithUV(m[0] * x + m[1] * y + m[2] * z + m[3], m[4] * x + m[5] * y + m[6] * z + m[7], m[8] * x + m[9] * y + m[10] * z + m[11],
							c == 0 || c == 3 ? box.uv[f * 4] : box.uv[f * 4 + 2], c < 2 ? box.uv[f * 4 + 3] : box.uv[f * 4 + 1]);
				}
			}
		}
	}

	/** Right and up of whoever looks, as the model being drawn sees them: the world, a screen and a mirror alike. */
	private static double[][] view(){
		MATRIX.clear();
		GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
		return new double[][]{GuardianShapes.unit(new double[]{MATRIX.get(0), MATRIX.get(4), MATRIX.get(8)}), GuardianShapes.unit(new double[]{MATRIX.get(1), MATRIX.get(5), MATRIX.get(9)})};
	}

	/** Behind the wearer, twelve drawings a second. */
	private static void flames(Tessellator t, double[][] view, float[] light, double strength){
		long frame = (long)Math.floor(GuardianDraw.now() * 12.0D);
		double[] right = view[0], up = {0, 1, 0}, back = GuardianShapes.cross(view[1], view[0]);
		int n = AMCore.config.LowGFX() ? 9 : 19;
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GuardianDraw.normal();
		for (int layer = 0; layer < 2; layer++){
			t.startDrawingQuads();
			for (int i = 0; i < n; i++){
				double k = i / (n - 1.0D) * 2 - 1, r1 = GuardianShapes.hash(frame, i, layer), r2 = GuardianShapes.hash(frame / 2, i, layer + 5), side = k * 17.0D, foot = -22.0D + 24.0D * Math.sqrt(1 - k * k) * GuardianShapes.hash(9, i, 1);
				double tall = (12.0D + 13.0D * r1) * (1.15D - 0.45D * Math.abs(k)) * (layer == 0 ? 1.0D : 0.6D) * strength;
				GuardianDraw.colour(t, layer == 0 ? light : GuardianDraw.GOLD, layer * 0.25D, (layer == 0 ? 0.55D : 0.75D) * strength);
				GuardianDraw.flame(t, new double[]{right[0] * side + back[0] * 8, foot + back[1] * 8, right[2] * side + back[2] * 8}, right, up, layer == 0 ? 3.0D : 1.7D, tall, (r2 - 0.5D) * 7 + k * 4);
			}
			t.draw();
		}
	}
}

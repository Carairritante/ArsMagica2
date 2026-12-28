package am2.client.telekinesis;

import am2.AMCore;
import am2.spell.telekinesis.Bodies;
import am2.spell.telekinesis.ColossusRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The giant hand of one caster of the Colossus Hand: an arm of arcane light out of a rift, whose fingers close round
 * what is held and which does what the caster's own arm does. All of it is drawn in code, without shaders, so that it
 * looks the same with the mods that replace the renderer. Several things held get smaller hands of their own.
 */
final class ColossusView {
	private static final ResourceLocation[] RUNES = new ResourceLocation[8];
	private static final ResourceLocation SIGIL = new ResourceLocation("arsmagica2", "textures/misc/vfx/asas/sigilo.png");
	static {
		for (int i = 0; i < RUNES.length; i++) RUNES[i] = new ResourceLocation("arsmagica2", "textures/misc/vfx/asas/runa" + i + ".png");
	}
	private static final float[] GOLD = {1.0F, 0.80F, 0.34F};
	/** Ticks the hand takes to come together and to close, and to come apart. */
	private static final double FORM = 7.0D, REACH = 6.0D, CLOSE = 8.0D;
	static final int LEAVE = 16;
	/** How many hands beside the main one are drawn, and from how far away the simple skin will do. */
	private static final int MORE = 6;
	private static final double FAR = 38.0D;

	private static ColossusMesh fine, simple;
	private static float[] at = new float[0], normal = new float[0], tone = new float[0], seen = new float[0];

	/** Made on first use, once for the game. */
	private static ColossusMesh mesh(boolean rough){
		if (rough) return simple != null ? simple : (simple = ColossusMesh.build(0.115D));
		return fine != null ? fine : (fine = ColossusMesh.build(0.060D));
	}

	private final ColossusRig rig = new ColossusRig();
	/** A point of the skin and a way out for each splinter. */
	private final float[][] splinters = new float[96][];
	private final double seed;
	/** Where the middle of what is held was last, how big, and the hand's size. */
	private double[] centre;
	private double half = 0.3D, size = 1.7D;
	/** The last places of the five fingertips, newest first, and when the newest was. */
	private final List<double[][]> tips = new ArrayList<double[][]>();
	private double tipsAt = -1;
	/** Where it was when it was let go of, and how the caster looked. */
	private double[] parted, partedLook;
	/** Whether it is seen through the caster's own eyes. */
	private boolean eyes;

	ColossusView(){
		Random random = new Random();
		seed = random.nextDouble() * 100;
		for (int i = 0; i < splinters.length; i++)
			splinters[i] = new float[]{random.nextFloat(), random.nextFloat() - 0.5F, random.nextFloat() - 0.5F, random.nextFloat() - 0.5F, 0.6F + random.nextFloat() * 0.9F, random.nextFloat() * 6.28F};
	}

	private static double smooth(double t){
		double k = Math.max(0, Math.min(1, t));
		return k * k * (3 - 2 * k);
	}

	private static double[] mix(double[] a, double[] b, double t){
		return new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
	}

	private static double[] cross(double[] a, double[] b){
		return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
	}

	/** Which way the arm and the palm point, for a caster looking this way: rows of x (palm), y (thumb), z (fingers). */
	private static double[][] frame(double[] look, double yaw, byte phase, double tick, double swing){
		double[] ahead = {-Math.sin(yaw), 0, Math.cos(yaw)}, left = {Math.cos(yaw), 0, Math.sin(yaw)};
		double[] arm = {ahead[0] * 0.74D + left[0] * 0.50D, 0.36D + look[1] * 0.45D, ahead[2] * 0.74D + left[2] * 0.50D};
		if (phase == ColossusRules.WIND) arm = mix(arm, new double[]{left[0] * 0.30D - ahead[0] * 0.25D, 1.0D, left[2] * 0.30D - ahead[2] * 0.25D}, smooth(tick / (ColossusRules.WIND_TICKS - 1.0D)));
		if (phase == ColossusRules.SLAM){
			double k = smooth(tick / 5.0D) * (1.0D - smooth((tick - ColossusRules.SLAM_TICKS + 4) / 4.0D));
			arm = mix(arm, new double[]{ahead[0] * 0.42D + left[0] * 0.10D, -0.92D, ahead[2] * 0.42D + left[2] * 0.10D}, k);
		}
		if (swing >= 0){
			// the throw: from over the shoulder to straight ahead, and on downwards
			double[] cocked = {left[0] * 0.30D - ahead[0] * 0.25D, 1.0D, left[2] * 0.30D - ahead[2] * 0.25D}, out = {look[0] + left[0] * 0.12D, look[1] - 0.05D, look[2] + left[2] * 0.12D};
			arm = mix(cocked, out, smooth(swing));
		}
		double[] z = ColossusRig.unit(arm), side = left;
		double[] y = ColossusRig.unit(cross(z, side)), x = cross(y, z);
		return new double[][]{x, y, z};
	}

	/**
	 * Draws the hand holding.
	 *
	 * @param age ticks since it was called, and tick those since the order it carries out began
	 */
	void hold(Minecraft mc, EntityLivingBase caster, List<Entity> targets, int colour, double age, byte phase, double tick, double strain, float pt){
		eyes = caster == mc.renderViewEntity && mc.gameSettings.thirdPersonView == 0;
		double yaw = Math.toRadians(caster.prevRotationYawHead + (caster.rotationYawHead - caster.prevRotationYawHead) * pt);
		double[] look = HandAura.look(caster, pt);
		double[][] frame = frame(look, yaw, phase, tick, -1);
		boolean blocks = targets.get(0) instanceof am2.entities.EntityHeldBlock;
		int hands = blocks ? 1 : Math.min(targets.size(), 1 + MORE);
		for (int i = hands - 1; i >= 0; i--){
			Entity target = targets.get(i);
			double[] middle = HandAura.middle(target, pt);
			double boulder = blocks && targets.size() > 1 ? Math.max(0.7D, Math.pow(targets.size(), 1.0D / 3.0D) * 0.5D) : 0;
			double width = boulder > 0 ? boulder * 2 : Bodies.width(target), height = boulder > 0 ? boulder * 2 : Bodies.height(target);
			double wide = Math.max(0.2D, width * 0.5D), big = ColossusRules.size(width, height);
			if (i == 0){
				if (centre == null) size = big;
				centre = middle;
				half = wide;
				size += (big - size) * 0.2D;
				parted = null;
				partedLook = look;
			}
			double late = age - i * 1.5D, form = smooth(late / FORM), open = 1.0D - smooth((late - 3.0D) / (CLOSE - 3.0D));
			double squeeze = phase == ColossusRules.CRUSH ? smooth(tick / 7.0D) * (1.0D - 0.6D * smooth((tick - 7.0D) / 3.0D)) : 0;
			double radius = Math.max(0.06D, wide / (i == 0 ? size : big) * (1.0D - 0.55D * squeeze) + 0.012D * Math.sin(age * 0.23D + i));
			double shiver = 0.5D + 6.0D * strain * strain + 5.0D * squeeze + (phase == ColossusRules.SLAM && tick > 9.5D && tick < 13 ? 4.0D : 0);
			rig.pose(open, radius, shiver, age * 1.9D);
			double s = i == 0 ? size : big, back = 1.5D * s * (1.0D - smooth(late / REACH));
			double[] wrist = wrist(middle, frame, wide, s, back);
			boolean main = i == 0;
			draw(mc, wrist, frame, s, colour, age, form, strain, squeeze, main, open);
			if (main){
				trail(mc, wrist, frame, s, colour, phase == ColossusRules.WIND || phase == ColossusRules.SLAM && tick > 6);
				if (squeeze > 0.01D) gather(mc, middle, wide, s, colour, tick, squeeze);
			}
		}
	}

	private static double[] wrist(double[] middle, double[][] f, double wide, double s, double back){
		double x = wide + ColossusRig.PALM * s, z = ColossusRig.SEAT * s + back;
		return new double[]{middle[0] - f[0][0] * x - f[2][0] * z, middle[1] - f[0][1] * x - f[2][1] * z, middle[2] - f[0][2] * x - f[2][2] * z};
	}

	/** Draws the hand after it opened: following through, then coming apart. */
	void leave(Minecraft mc, EntityLivingBase caster, int colour, double age, double since, int how, double strain, float pt){
		if (centre == null || partedLook == null) return;
		if (parted == null) parted = centre;
		eyes = caster == mc.renderViewEntity && mc.gameSettings.thirdPersonView == 0;
		double yaw = Math.atan2(-partedLook[0], partedLook[2]);
		double form, open;
		double[] middle = parted;
		double[][] frame;
		if (how == ColossusRules.THREW){
			double swing = Math.min(1.0D, since / 3.0D);
			frame = frame(partedLook, yaw, ColossusRules.HOLD, 0, swing);
			double reach = (2.6D * size + 2.0D) * smooth(swing) + 0.25D * size * Math.min(4.0D, Math.max(0, since - 3.0D));
			middle = new double[]{parted[0] + partedLook[0] * reach, parted[1] + partedLook[1] * reach - 0.5D * size * smooth(swing), parted[2] + partedLook[2] * reach};
			open = smooth(since / 1.6D);
			form = 1.0D - smooth((since - 5.0D) / (LEAVE - 6.0D));
		}else{
			frame = frame(partedLook, yaw, ColossusRules.HOLD, 0, -1);
			open = smooth(since / (how == ColossusRules.BROKEN ? 1.5D : 5.0D)) * (how == ColossusRules.CRUSHED ? 0.35D : 1.0D);
			form = 1.0D - smooth((since - (how == ColossusRules.BROKEN ? 0.0D : 2.0D)) / (how == ColossusRules.BROKEN ? 9.0D : 12.0D));
		}
		rig.pose(open, Math.max(0.06D, how == ColossusRules.CRUSHED ? 0.10D : half / size), how == ColossusRules.BROKEN ? 9.0D : 0.5D, age * 1.9D);
		double[] wrist = wrist(middle, frame, half, size, how == ColossusRules.BROKEN ? size * 0.5D * smooth(since / 4.0D) : 0);
		draw(mc, wrist, frame, size, colour, age, form, how == ColossusRules.BROKEN ? 1.0D : strain, 0, true, open);
		if (how == ColossusRules.THREW) trail(mc, wrist, frame, size, colour, since < 5.0D);
	}

	// ------------------------------------------------------------------ one hand

	private void draw(Minecraft mc, double[] wrist, double[][] f, double s, int colour, double age, double form, double strain, double squeeze, boolean main, double open){
		if (form <= 0.001D) return;
		double ox = wrist[0] - RenderManager.renderPosX, oy = wrist[1] - RenderManager.renderPosY, oz = wrist[2] - RenderManager.renderPosZ;
		double away = Math.sqrt(ox * ox + oy * oy + oz * oz) / Math.max(1.0D, s / 2.0D);
		ColossusMesh m = mesh(!main || away > FAR || AMCore.config.LowGFX());
		if (at.length < m.count * 3){
			at = new float[m.count * 3];
			normal = new float[m.count * 3];
			tone = new float[m.count * 4];
			seen = new float[m.count];
		}
		rig.skin(m, at, normal);
		float[] tint = {(colour >> 16 & 255) / 255F, (colour >> 8 & 255) / 255F, (colour & 255) / 255F};
		double time = age / 20.0D;
		shade(m, f, s, ox, oy, oz, tint, time, form, strain, squeeze, main ? 0.0D : 0.34D);

		Tessellator t = Tessellator.instance;
		GL11.glShadeModel(GL11.GL_SMOOTH);
		if (main) rift(mc, t, f, s, ox, oy, oz, tint, time, form);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		if (main) marrow(t, f, s, ox, oy, oz, tint, time, form);
		// first only its depth, so that of the skin just the nearest side is seen and no finger shows through another
		GL11.glDepthMask(true);
		GL11.glColorMask(false, false, false, false);
		// a hair further than the skin itself, or roundings would open holes in it
		GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
		GL11.glPolygonOffset(1.5F, 6.0F);
		t.startDrawingQuads();
		for (int q = 0; q < m.quad.length; q += 4){
			if (seen[m.quad[q]] < 0.6F || seen[m.quad[q + 1]] < 0.6F || seen[m.quad[q + 2]] < 0.6F || seen[m.quad[q + 3]] < 0.6F) continue;
			for (int k = 0; k < 4; k++) t.addVertex(at[m.quad[q + k] * 3], at[m.quad[q + k] * 3 + 1], at[m.quad[q + k] * 3 + 2]);
		}
		t.draw();
		GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
		GL11.glColorMask(true, true, true, true);
		GL11.glDepthMask(false);
		// body and light in one drawing: the colours carry their own opacity
		GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
		t.startDrawingQuads();
		for (int q = 0; q < m.quad.length; q += 4){
			if (seen[m.quad[q]] + seen[m.quad[q + 1]] + seen[m.quad[q + 2]] + seen[m.quad[q + 3]] < 0.01F) continue;
			for (int k = 0; k < 4; k++){
				int i = m.quad[q + k];
				t.setColorRGBA_F(tone[i * 4], tone[i * 4 + 1], tone[i * 4 + 2], tone[i * 4 + 3]);
				t.addVertex(at[i * 3], at[i * 3 + 1], at[i * 3 + 2]);
			}
		}
		t.draw();
		if (main) splinters(t, m, s, tint, form, age);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		if (main) runes(mc, t, f, s, ox, oy, oz, time, form, squeeze, open);
	}

	/** Moves the skin into the world (relative to the camera) and gives each point its colour. */
	private static void shade(ColossusMesh m, double[][] f, double s, double ox, double oy, double oz, float[] tint, double time, double form, double strain, double squeeze, double from){
		for (int i = 0; i < m.count; i++){
			double hx = at[i * 3] * s, hy = at[i * 3 + 1] * s, hz = at[i * 3 + 2] * s, a = normal[i * 3], b = normal[i * 3 + 1], c = normal[i * 3 + 2];
			double x = ox + f[0][0] * hx + f[1][0] * hy + f[2][0] * hz, y = oy + f[0][1] * hx + f[1][1] * hy + f[2][1] * hz, z = oz + f[0][2] * hx + f[1][2] * hy + f[2][2] * hz;
			double nx = f[0][0] * a + f[1][0] * b + f[2][0] * c, ny = f[0][1] * a + f[1][1] * b + f[2][1] * c, nz = f[0][2] * a + f[1][2] * b + f[2][2] * c;
			at[i * 3] = (float)x;
			at[i * 3 + 1] = (float)y;
			at[i * 3 + 2] = (float)z;
			double far = Math.max(1.0E-6D, Math.sqrt(x * x + y * y + z * z)), facing = Math.min(1.0D, Math.abs(nx * x + ny * y + nz * z) / far), rim = (1 - facing) * (1 - facing);
			double along = m.along[i], noise = m.noise[i];
			// it comes together from the rift to the fingertips, with a ragged bright edge, and comes apart the other way
			double q = form * 1.32D - along - noise * 0.28D + 0.02D, vis = Math.max(0, Math.min(1, q * 14.0D)), edge = Math.max(0, 1.0D - Math.abs(q - 0.03D) * 14.0D) * (form < 0.999D ? 1 : 0);
			// the arm fades into the rift; the small hands end at the wrist
			vis *= smooth((along - from) * (from > 0 ? 7.0D : 8.0D) - noise * 0.25D);
			// a glint right before the eyes would fill the view
			vis *= Math.max(0, Math.min(1, (far - 0.5D) / 1.4D));
			double light = 0.5D + 0.5D * ny, flow = Math.max(0, Math.sin(along * 30.0D - time * 7.0D + noise * 6.0D));
			flow *= flow * flow;
			double worn = Math.max(strain, squeeze * 0.6D), crack = Math.max(0, Math.min(1, m.crack[i] - 1.0D + 1.25D * worn)) * (worn > 0.02D ? 1 : 0);
			// veins of light that run to the fingertips, which are the hottest
			double vein = Math.max(0, m.crack[i] - 0.66D) / 0.34D * (0.35D + 0.65D * flow), tip = Math.max(0, along - 0.72D) / 0.28D;
			double alpha = (0.80D + 0.18D * rim) * vis, body = 0.20D + 0.62D * light * light + 0.16D * facing;
			double glow = (rim * 0.70D + flow * 0.34D + squeeze * 0.35D * along + vein * 0.55D + tip * tip * 0.30D) * vis, white = (rim * rim * 0.75D + vein * 0.45D + tip * tip * 0.22D + edge * 0.9D + crack * 1.0D) * Math.max(vis, edge * 0.6D);
			for (int k = 0; k < 3; k++)
				tone[i * 4 + k] = (float)Math.min(1.0D, tint[k] * ((0.25D + 0.75D * tint[k]) * body * alpha + glow) + white * (0.55D + 0.45D * GOLD[k]));
			tone[i * 4 + 3] = (float)Math.min(1.0D, alpha);
			seen[i] = (float)vis;
		}
	}

	/** A point of the hand's own space, relative to the camera. */
	private static double[] place(double[][] f, double s, double ox, double oy, double oz, double x, double y, double z){
		return new double[]{ox + (f[0][0] * x + f[1][0] * y + f[2][0] * z) * s, oy + (f[0][1] * x + f[1][1] * y + f[2][1] * z) * s, oz + (f[0][2] * x + f[1][2] * y + f[2][2] * z) * s};
	}

	private static double[] place(double[][] f, double s, double ox, double oy, double oz, double[] p){
		return place(f, s, ox, oy, oz, p[0], p[1], p[2]);
	}

	/** The bones, seen through the skin as light. */
	private void marrow(Tessellator t, double[][] f, double s, double ox, double oy, double oz, float[] tint, double time, double form){
		float r = tint[0] * 0.4F + 0.6F, g = tint[1] * 0.4F + 0.6F, b = tint[2] * 0.4F + 0.6F;
		t.startDrawingQuads();
		for (int bone = 0; bone < ColossusMesh.BONES; bone++){
			double[] e = ColossusRig.SEGMENT[bone], m = rig.bones[bone];
			double[] p = place(f, s, ox, oy, oz, ColossusRig.apply(m, e[0], e[1], e[2])), q = place(f, s, ox, oy, oz, ColossusRig.apply(m, e[3], e[4], e[5]));
			double thick = (bone < 2 ? 0.10D : 0.05D) * s, pulse = 0.65D + 0.35D * Math.sin(time * 6.0D - bone);
			strip(t, p, q, thick, r, g, b, 0.85D * form * pulse);
		}
		t.draw();
	}

	/** A line facing the camera, bright in the middle and gone at its sides. */
	private static void strip(Tessellator t, double[] a, double[] b, double half, float r, float g, float bl, double alpha){
		double[] side = ColossusRig.unit(cross(new double[]{b[0] - a[0], b[1] - a[1], b[2] - a[2]}, a));
		float strong = (float)Math.max(0, Math.min(1, alpha));
		for (int w = -1; w <= 1; w += 2){
			t.setColorRGBA_F(r, g, bl, strong);
			t.addVertex(a[0], a[1], a[2]);
			t.setColorRGBA_F(r, g, bl, 0);
			t.addVertex(a[0] + side[0] * half * w, a[1] + side[1] * half * w, a[2] + side[2] * half * w);
			t.addVertex(b[0] + side[0] * half * w, b[1] + side[1] * half * w, b[2] + side[2] * half * w);
			t.setColorRGBA_F(r, g, bl, strong);
			t.addVertex(b[0], b[1], b[2]);
		}
	}

	/** The tear in space the arm comes out of. Through the caster's own eyes it is thin from behind, so that it never hides the hand. */
	private void rift(Minecraft mc, Tessellator t, double[][] f, double s, double ox, double oy, double oz, float[] tint, double time, double form){
		double wide = 1.05D * smooth(form * 3.0D), z = -ColossusMesh.ARM + 0.10D;
		double[] mid = place(f, s, ox, oy, oz, 0, 0, z);
		double far = Math.max(1.0E-6D, Math.sqrt(mid[0] * mid[0] + mid[1] * mid[1] + mid[2] * mid[2]));
		double front = -(mid[0] * f[2][0] + mid[1] * f[2][1] + mid[2] * f[2][2]) / far, least = eyes ? 0.25D : 0.88D, dark = least + (0.96D - least) * smooth(front * 3.0D + 0.4D);
		dark *= Math.max(0.15D, Math.min(1.0D, (far - 0.8D * s) / 2.5D));
		int n = 44;
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		double[][] rim = new double[n + 1][], out = new double[n + 1][];
		for (int i = 0; i <= n; i++){
			double a = i * Math.PI * 2 / n, jag = 1.0D + 0.10D * Math.sin(a * 5 + time * 2.1D + seed) + 0.07D * Math.sin(a * 11 - time * 3.7D) + 0.09D * Math.sin(a * 23 + seed * 3);
			rim[i] = place(f, s, ox, oy, oz, Math.cos(a) * wide * jag * 0.86D, Math.sin(a) * wide * jag, z);
			double o = jag * (1.24D + 0.10D * Math.sin(a * 17 + time * 9.0D));
			out[i] = place(f, s, ox, oy, oz, Math.cos(a) * wide * o * 0.86D, Math.sin(a) * wide * o, z);
		}
		t.startDrawing(GL11.GL_TRIANGLES);
		for (int i = 0; i < n; i++){
			t.setColorRGBA_F(tint[0] * 0.05F, tint[1] * 0.02F, tint[2] * 0.09F, (float)dark);
			t.addVertex(mid[0], mid[1], mid[2]);
			t.setColorRGBA_F(tint[0] * 0.22F, tint[1] * 0.12F, tint[2] * 0.30F, (float)dark);
			t.addVertex(rim[i][0], rim[i][1], rim[i][2]);
			t.addVertex(rim[i + 1][0], rim[i + 1][1], rim[i + 1][2]);
		}
		t.draw();
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		t.startDrawingQuads();
		for (int i = 0; i < n; i++){
			double[] ia = mix(rim[i], mid, 0.10D), ib = mix(rim[i + 1], mid, 0.10D);
			for (int side = 0; side < 2; side++){
				double[] a = side == 0 ? ia : out[i], b = side == 0 ? ib : out[i + 1];
				t.setColorRGBA_F(tint[0] * 0.35F + 0.65F, tint[1] * 0.35F + 0.55F, tint[2] * 0.35F + 0.60F, 0.95F);
				t.addVertex(rim[i][0], rim[i][1], rim[i][2]);
				t.addVertex(rim[i + 1][0], rim[i + 1][1], rim[i + 1][2]);
				t.setColorRGBA_F(tint[0], tint[1], tint[2], 0);
				t.addVertex(b[0], b[1], b[2]);
				t.addVertex(a[0], a[1], a[2]);
			}
		}
		t.draw();
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		// stars deep inside, and runes going round it
		mc.renderEngine.bindTexture(HandAura.STAR);
		t.startDrawingQuads();
		for (int i = 0; i < 14; i++){
			double a = i * 2.4D + time * 0.4D, d = Math.sqrt((i + 0.5D) / 14.0D) * wide * 0.86D;
			face(t, f, s, ox, oy, oz, Math.cos(a) * d, Math.sin(a) * d, z + 0.01D, 0.05D + 0.02D * Math.sin(time * 5 + i), 0, 1, 1, 1, 0.8D * dark * form);
		}
		t.draw();
		// painted, not added: gold light on a bright sky would only be white
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		for (int i = 0; i < 8; i++){
			mc.renderEngine.bindTexture(RUNES[i]);
			t.startDrawingQuads();
			double a = i * Math.PI / 4 - time * 0.9D;
			face(t, f, s, ox, oy, oz, Math.cos(a) * wide * 1.38D, Math.sin(a) * wide * 1.52D, z + 0.05D, 0.15D, a - Math.PI / 2, GOLD[0], GOLD[1], GOLD[2], 0.95D * form);
			t.draw();
		}
	}

	/** A square across the arm, turned round it. */
	private static void face(Tessellator t, double[][] f, double s, double ox, double oy, double oz, double x, double y, double z, double half, double turn, float r, float g, float b, double alpha){
		double c = Math.cos(turn) * half, d = Math.sin(turn) * half;
		t.setColorRGBA_F(r, g, b, (float)Math.max(0, Math.min(1, alpha)));
		double[][] corner = {{x - c + d, y - d - c, 0, 1}, {x + c + d, y + d - c, 1, 1}, {x + c - d, y + d + c, 1, 0}, {x - c - d, y - d + c, 0, 0}};
		for (double[] k : corner){
			double[] p = place(f, s, ox, oy, oz, k[0], k[1], z);
			t.addVertexWithUV(p[0], p[1], p[2], k[2], k[3]);
		}
	}

	/** Gold runes on the back of each finger and round the wrist, and the seal in the open palm. */
	private void runes(Minecraft mc, Tessellator t, double[][] f, double s, double ox, double oy, double oz, double time, double form, double squeeze, double open){
		double lit = smooth(form * 2.2D - 1.1D);
		if (lit <= 0.01D) return;
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		for (int k = 0; k < 8; k++){
			mc.renderEngine.bindTexture(RUNES[k]);
			t.startDrawingQuads();
			int finger = k % 4, joint = k / 4, bone = 2 + finger * 3 + joint;
			double[] e = ColossusRig.SEGMENT[bone], m = rig.bones[bone];
			double thick = ColossusMesh.THICK[finger] * (0.93D - 0.13D * joint), half = thick * 0.92D, shine = lit * (0.70D + 0.30D * Math.sin(time * 4.0D - k * 0.8D) + squeeze * 0.4D);
			double cx = (e[0] + e[3]) / 2 - thick - 0.03D, cy = (e[1] + e[4]) / 2, cz = (e[2] + e[5]) / 2;
			t.setColorRGBA_F(GOLD[0], GOLD[1], GOLD[2], (float)Math.min(1, shine));
			double[][] corner = {{-half, -half, 1, 1}, {half, -half, 0, 1}, {half, half, 0, 0}, {-half, half, 1, 0}};
			for (double[] c : corner){
				double[] p = place(f, s, ox, oy, oz, ColossusRig.apply(m, cx, cy + c[0], cz + c[1]));
				t.addVertexWithUV(p[0], p[1], p[2], c[2], c[3]);
			}
			// and the same ones as a bracelet turning round the wrist
			double a = k * Math.PI / 4 + time * 0.8D, up = 0.12D, w = 0.15D;
			t.setColorRGBA_F(GOLD[0], GOLD[1], GOLD[2], (float)(0.9D * lit));
			for (double[] c : corner){
				double angle = a + Math.signum(c[0]) * w / 0.48D;
				double[] p = place(f, s, ox, oy, oz, Math.cos(angle) * 0.42D, Math.sin(angle) * 0.50D, -0.42D + Math.signum(c[1]) * up);
				t.addVertexWithUV(p[0], p[1], p[2], c[2], c[3]);
			}
			t.draw();
		}
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		mc.renderEngine.bindTexture(HandAura.STRAND);
		t.startDrawingQuads();
		for (int ring = 0; ring < 2; ring++) band(t, f, s, ox, oy, oz, ring == 0 ? -0.24D : -0.60D, 0.41D, 0.49D, 0.030D, lit);
		t.draw();
		if (open < 0.05D) return;
		mc.renderEngine.bindTexture(SIGIL);
		t.startDrawingQuads();
		t.setColorRGBA_F(GOLD[0], GOLD[1], GOLD[2], (float)Math.min(1, 0.95D * lit * Math.min(1.0D, open * 2.0D)));
		double c = Math.cos(time * 1.5D) * 0.42D, d = Math.sin(time * 1.5D) * 0.42D;
		double[][] corner = {{-c + d, -d - c, 0, 1}, {c + d, d - c, 1, 1}, {c - d, d + c, 1, 0}, {-c - d, -d + c, 0, 0}};
		for (double[] k : corner){
			double[] p = place(f, s, ox, oy, oz, 0.30D, k[0], 0.55D + k[1]);
			t.addVertexWithUV(p[0], p[1], p[2], k[2], k[3]);
		}
		t.draw();
	}

	private static void band(Tessellator t, double[][] f, double s, double ox, double oy, double oz, double z, double rx, double ry, double half, double lit){
		int n = 28;
		t.setColorRGBA_F(GOLD[0], GOLD[1], GOLD[2], (float)lit);
		for (int i = 0; i < n; i++){
			double a = i * Math.PI * 2 / n, b = (i + 1) * Math.PI * 2 / n;
			double[] p = place(f, s, ox, oy, oz, Math.cos(a) * rx, Math.sin(a) * ry, z - half), q = place(f, s, ox, oy, oz, Math.cos(a) * rx, Math.sin(a) * ry, z + half),
					u = place(f, s, ox, oy, oz, Math.cos(b) * rx, Math.sin(b) * ry, z + half), v = place(f, s, ox, oy, oz, Math.cos(b) * rx, Math.sin(b) * ry, z - half);
			t.addVertexWithUV(p[0], p[1], p[2], 0, 0);
			t.addVertexWithUV(q[0], q[1], q[2], 1, 0);
			t.addVertexWithUV(u[0], u[1], u[2], 1, 1);
			t.addVertexWithUV(v[0], v[1], v[2], 0, 1);
		}
	}

	/** Splinters of light flying in to where the skin comes together, and off where it comes apart. */
	private void splinters(Tessellator t, ColossusMesh m, double s, float[] tint, double form, double age){
		if (form > 0.999D) return;
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		t.startDrawing(GL11.GL_TRIANGLES);
		for (float[] p : splinters){
			int i = Math.min(m.count - 1, (int)(p[0] * m.count));
			double q = (form * 1.32D - m.along[i] - m.noise[i] * 0.28D) * -2.2D * p[4];
			if (q <= 0 || q >= 1) continue;
			double out = q * s * 1.1D, half = s * 0.075D * (1.0D - 0.5D * q), turn = p[5] + age * 0.4D;
			double x = at[i * 3] + p[1] * out * 2, y = at[i * 3 + 1] + p[2] * out * 2 + q * q * s * 0.6D, z = at[i * 3 + 2] + p[3] * out * 2;
			t.setColorRGBA_F(tint[0] * 0.5F + 0.5F, tint[1] * 0.5F + 0.45F, tint[2] * 0.5F + 0.5F, (float)(1.0D - q));
			for (int k = 0; k < 3; k++){
				double a = turn + k * 2.1D;
				t.addVertex(x + Math.cos(a) * half, y + Math.sin(a) * half * (1.0D + p[1]), z + Math.sin(a + p[5]) * half);
			}
		}
		t.draw();
	}

	/** The way one fingertip came, rounded: a fast swing is only a few drawings long. */
	private double[][] curve(int finger){
		int last = tips.size() - 1, steps = 4;
		double[][] path = new double[last * steps + 1][];
		for (int k = 0; k < last; k++){
			double[] a = tips.get(Math.max(0, k - 1))[finger], b = tips.get(k)[finger], c = tips.get(k + 1)[finger], d = tips.get(Math.min(last, k + 2))[finger];
			for (int n = 0; n < steps; n++){
				double u = n / (double)steps, u2 = u * u, u3 = u2 * u;
				double[] p = path[k * steps + n] = new double[3];
				for (int i = 0; i < 3; i++) p[i] = 0.5D * (2 * b[i] + (c[i] - a[i]) * u + (2 * a[i] - 5 * b[i] + 4 * c[i] - d[i]) * u2 + (3 * b[i] - a[i] - 3 * c[i] + d[i]) * u3);
			}
		}
		path[last * steps] = tips.get(last)[finger];
		return path;
	}

	/** Lines behind the fingertips while the hand strikes. */
	private void trail(Minecraft mc, double[] wrist, double[][] f, double s, int colour, boolean fast){
		double now = HandAura.now();
		double[][] ends = new double[5][];
		for (int i = 0; i < 5; i++){
			double[] e = ColossusRig.SEGMENT[4 + i * 3];
			ends[i] = place(f, s, wrist[0], wrist[1], wrist[2], ColossusRig.apply(rig.bones[4 + i * 3], e[3], e[4], e[5]));
		}
		if (now - tipsAt > 0.012D){
			tips.add(0, ends);
			tipsAt = now;
			while (tips.size() > 16) tips.remove(tips.size() - 1);
		}
		if (!fast || tips.size() < 3) return;
		mc.renderEngine.bindTexture(HandAura.STRAND);
		Tessellator t = Tessellator.instance;
		t.startDrawingQuads();
		for (int i = 0; i < 5; i++){
			double[][] path = curve(i);
			HandAura.blade(t, path, 0.34D * s, (colour >> 16 & 255) / 255F, (colour >> 8 & 255) / 255F, (colour & 255) / 255F, 0.85D);
			HandAura.blade(t, path, 0.10D * s, 1.0F, 0.9F, 0.8F, 0.95D);
		}
		t.draw();
	}

	/** The crush: light drawn into the fist until it can hold no more. */
	private static void gather(Minecraft mc, double[] middle, double wide, double s, int colour, double tick, double squeeze){
		float r = (colour >> 16 & 255) / 255F, g = (colour >> 8 & 255) / 255F, b = (colour & 255) / 255F;
		double[] at = {middle[0], middle[1], middle[2]};
		Tessellator t = Tessellator.instance;
		mc.renderEngine.bindTexture(HandAura.STRAND);
		t.startDrawingQuads();
		for (int i = 0; i < 14; i++){
			double k = (tick / 7.0D + i * 0.37D) % 1.0D, a = i * 2.4D, e = Math.sin(i * 1.7D), c = Math.cos(e), far = (1.0D - k) * 2.6D * s + 0.2D * s;
			double[] way = {Math.cos(a) * c, Math.sin(e), Math.sin(a) * c};
			double[][] path = new double[5][];
			for (int n = 0; n < 5; n++){
				double d = far * (1.0D + 0.09D * n);
				path[n] = new double[]{at[0] + way[0] * d, at[1] + way[1] * d, at[2] + way[2] * d};
			}
			HandAura.ribbon(t, path, 0.10D * s, r * 0.5F + 0.5F, g * 0.5F + 0.45F, b * 0.5F + 0.4F, squeeze * k, tick, false);
		}
		t.draw();
		mc.renderEngine.bindTexture(HandAura.GLOW);
		t.startDrawingQuads();
		HandAura.billboard(t, at, (wide + 0.7D * s) * squeeze, r, g, b, 0.55D * squeeze);
		HandAura.billboard(t, at, (wide + 0.2D * s) * squeeze * 0.7D, 1.0F, 0.92F, 0.75F, 0.7D * squeeze);
		t.draw();
	}
}

package am2.client.guardian;

import am2.AMCore;
import am2.bosses.BossActions;
import am2.bosses.EntityEnderGuardian;
import am2.bosses.ender.EnderRules;
import am2.bosses.magic.SpellElement;
import cpw.mods.fml.common.FMLLog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the Ender Guardian: a horned skeleton in black plates, with the sky of the End where flesh and wings should be.
 * It has no texture of its own: the plates are the game's obsidian, the bones its end stone, and the void is the inside
 * of an end portal, which stays still behind him however he moves.
 */
public final class EnderBody {
	/** His purple, the pearl green of his second phase, and the red of his last. */
	static final float[] PURPLE = {0.68F, 0.22F, 1.00F}, PEARL = {0.10F, 0.96F, 0.80F}, CRIMSON = {1.00F, 0.10F, 0.40F}, PALE = {0.90F, 0.80F, 1.00F};
	private static final int LEAST = 9 << 4;
	static final ResourceLocation PLATE = new ResourceLocation("textures/blocks/obsidian.png"), BONE = new ResourceLocation("textures/blocks/end_stone.png"),
			SKY = new ResourceLocation("textures/environment/end_sky.png"), STARS = new ResourceLocation("textures/entity/end_portal.png");
	private static final double UNIT = 1.0D / 16.0D, BLEND = 4.0D;
	/** How deep he goes into the ground, in units: horns and all. */
	private static final double DEEP = 92.0D;

	private static GuardianModel model;
	private static boolean broken;

	private static final class Look {
		BossActions action;
		float[] from, now;
		double at;
		boolean dying;
	}

	private EnderBody(){}

	private static boolean ready(){
		if (model == null && !broken){
			try {
				model = GuardianModel.load(new ResourceLocation("arsmagica2", "models/guardian/ender.txt"));
			} catch (Exception e){
				broken = true;
				FMLLog.warning("[guardian] the body of the Ender Guardian could not be read: %s", e);
			}
		}
		return model != null;
	}

	static float[] tint(EntityEnderGuardian boss){
		return boss == null || !boss.isEnraged() ? PURPLE : boss.isUnbound() ? CRIMSON : PEARL;
	}

	/** The colour of what he remembers, as light. A blade is white. */
	static float[] tint(SpellElement element){
		if (element == SpellElement.DARK) return new float[]{0.55F, 0.25F, 0.85F};
		return element == SpellElement.NONE ? GuardianDraw.WHITE : GuardianDraw.rgb(element.colour);
	}

	/** How much of him is under the ground, 0 none, 1 all. */
	static double sunk(BossActions action, double tick){
		if (action == BossActions.SPINNING) return tick < EnderRules.STEP_OUT ? GuardianShapes.easeIn((tick - 1) / (EnderRules.STEP_GO - 1.0D)) : 1.0D - GuardianShapes.easeOut((tick - EnderRules.STEP_OUT) / 6.0D);
		if (action != BossActions.RISING) return 0;
		// he drags himself out in three pulls
		double k = GuardianShapes.clamp((tick - EnderRules.RISE_OUT + 6) / 30.0D) * 3, step = Math.floor(k);
		return k >= 3 ? 0 : 1.0D - (step + GuardianShapes.easeOut((k - step) * 1.25D)) / 3;
	}

	public static void render(EntityEnderGuardian boss, double x, double y, double z, float yaw, float partial){
		if (!ready()) return;
		boolean real = boss.addedToChunk, enraged = boss.isEnraged();
		double age = boss.ticksExisted + partial, tick = real ? boss.getTicksInCurrentAction() + partial : 0;
		BossActions action = real ? boss.getCurrentAction() : BossActions.IDLE;
		boolean dying = real && boss.getHealth() <= 0;
		double death = dying ? Math.max(0.0D, boss.getDyingTicks() - 1 + partial) : 0;
		if (dying && death >= EnderRules.DIE_BURST) return;
		double turn = real ? boss.prevBodyYaw + MathHelper.wrapAngleTo180_float(boss.bodyYaw - boss.prevBodyYaw) * partial : yaw, lift = 0;
		if (!dying && EnderRules.away(action, tick, enraged)){
			if (action != BossActions.CHARGE) return;
			double[] pass = EnderScenes.passing(boss.getEntityId());
			if (pass == null) return;
			x = pass[0] - RenderManager.renderPosX;
			y = pass[1] - RenderManager.renderPosY;
			z = pass[2] - RenderManager.renderPosZ;
			turn = pass[3];
		}else if (!dying && action == BossActions.CHARGE && tick < EnderRules.RUSH_UP) lift = 220 * GuardianShapes.easeIn((tick - 7) / (EnderRules.RUSH_UP - 7.0D));
		double sunk = dying ? 0 : sunk(action, tick);
		if (sunk >= 1) return;
		float[] pose = pose(boss, action, tick, dying, death, age, real, enraged);
		boolean unbound = boss.isUnbound();
		double turning = action == BossActions.ENRAGING ? GuardianShapes.clamp((tick - 12) / 20.0D) : 1.0D, grown = unbound ? action == BossActions.ENRAGING ? GuardianShapes.overshoot((tick - EnderRules.ENRAGE_BURST + 4) / 8.0D) : 1.0D : 0;
		float[] light = unbound ? GuardianDraw.mix(PEARL, CRIMSON, turning) : GuardianDraw.mix(PURPLE, PEARL, enraged ? turning : 0.0D);
		if (dying) light = GuardianDraw.mix(light, PALE, death / 80.0D);
		double rage = rage(boss, action, tick, dying, death, enraged), flash = boss.hurtTime > 0 && !dying ? (boss.hurtTime - partial) / 10.0D : 0;

		// ---- where everything is
		double size = real ? GuardianShapes.lerp(EnderRules.SIZE, EnderRules.SIZE_LAST, grown) : 1;
		double shiver = action == BossActions.ENRAGING && tick < EnderRules.ENRAGE_BURST ? 0.05D * tick / 30.0D : action == BossActions.SHIELD_BASH && tick > 36 && tick < EnderRules.COCOON_BURST ? 0.05D : action == BossActions.LONG_CASTING && tick > EnderRules.ROAR_AT && tick < 50 ? 0.04D : dying && death > 60 ? 0.04D : 0;
		double hover = 8 + pose[EnderPose.Y] + 2.0D * Math.sin(age * 0.08D) + lift - DEEP * sunk;
		if (action == BossActions.CHARGE && tick >= EnderRules.stuck(enraged) || action == BossActions.STAGGERED) hover -= 2.0D * Math.sin(age * 0.08D);
		double[] body = GuardianShapes.at(x + shake(shiver), y + hover * UNIT * size + shake(shiver), z + shake(shiver));
		body = GuardianShapes.scaled(GuardianShapes.turned(body, 1, -turn), UNIT * size);
		body = GuardianShapes.moved(GuardianShapes.turned(GuardianShapes.moved(body, 0, 36, 0), 0, pose[EnderPose.PITCH]), 0, -36, 0);
		double[] heart = GuardianShapes.apply(body, 0, 45, 0);
		// drawn into his own chest at the end
		double gone = dying ? GuardianShapes.easeIn((death - 92) / (EnderRules.DIE_BURST - 92.0D)) : 0;
		if (gone > 0){
			double[] m = GuardianShapes.scaled(body, 1 - 0.985D * gone);
			for (int i = 0; i < 3; i++) m[i * 4 + 3] = heart[i] + (body[i * 4 + 3] - heart[i]) * (1 - 0.985D * gone);
			body = m;
		}
		double[][] bones = model.bones(body, turns(boss, pose, age, partial, turn, real));
		int count = model.boxes.size();
		double[][] at = new double[count][];
		for (int i = 0; i < count; i++){
			GuardianModel.Box box = model.boxes.get(i);
			at[i] = GuardianShapes.times(GuardianShapes.moved(bones[box.bone], box.x, box.y, box.z), box.turn);
		}
		double beat = pose[EnderPose.WA] * Math.sin(age * (action == BossActions.IDLE ? 0.185D : 0.3D));
		double[][][] wings = new double[grown > 0.05D ? 4 : 2][][];
		List<double[]> skin = new ArrayList<double[]>(), edge = new ArrayList<double[]>();
		float[] under = pose.clone();
		under[EnderPose.WF] = pose[EnderPose.WF] * 0.6F - 46;
		under[EnderPose.WW] = pose[EnderPose.WW] - 14;
		for (int w = 0; w < wings.length; w++){
			// dying, one breaks and then the other
			if (dying && death > (w % 2 == 0 ? 24 : 44)) continue;
			double[] root = bones[model.bone(w % 2 == 0 ? "wingL" : "wingR")];
			// the second pair comes out from under the first
			wings[w] = wing(w < 2 ? root : GuardianShapes.moved(GuardianShapes.scaled(GuardianShapes.moved(root, 0, 44, -4), 0.72D * GuardianShapes.clamp(grown)), 0, -49, 4), w % 2 == 0 ? 1 : -1, w < 2 ? pose : under, w < 2 ? beat : -beat, age, skin, edge);
		}

		// ---- drawing
		Tessellator t = Tessellator.instance;
		float bx = OpenGlHelper.lastBrightnessX, by = OpenGlHelper.lastBrightnessY;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_POLYGON_BIT);
		try {
			RenderHelper.disableStandardItemLighting();
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_BLEND);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glShadeModel(GL11.GL_FLAT);
			GL11.glCullFace(GL11.GL_BACK);
			GL11.glEnable(GL11.GL_CULL_FACE);
			// he is never black, not even in a cave
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, Math.max(LEAST, bx), by);
			if (real && !dying && enraged && sunk <= 0) aura(t, x, y + (hover - 8) * UNIT * size, z, size, light, action == BossActions.ENRAGING ? GuardianShapes.clamp((tick - EnderRules.ENRAGE_BURST) / 6.0D) : 1.0D, Math.max(LEAST, bx), by);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			bind(PLATE);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++) if (model.boxes.get(i).material == GuardianModel.STONE) GuardianModel.sides(t, at[i], model.boxes.get(i), 0, true, 1, 1, 1, 1);
			t.draw();
			bind(BONE);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++) if (model.boxes.get(i).material == GuardianModel.GOLD) GuardianModel.sides(t, at[i], model.boxes.get(i), 0, true, 0.80D, 0.68D, 0.98D, 1);
			for (double[][] w : wings) if (w != null) for (double[] r : w) rod(t, r, 0, 0.62D, 0.52D, 0.80D);
			t.draw();
			// ink around everything
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glCullFace(GL11.GL_FRONT);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++) if (model.boxes.get(i).material != GuardianModel.CRYSTAL) GuardianModel.sides(t, at[i], model.boxes.get(i), 0.28D, false, 0.05D + 0.10D * light[0], 0.01D + 0.10D * light[1], 0.07D + 0.10D * light[2], 1);
			for (double[][] w : wings) if (w != null) for (double[] r : w) rod(t, r, 0.28D * UNIT * size, 0.05D + 0.10D * light[0], 0.01D + 0.10D * light[1], 0.07D + 0.10D * light[2]);
			t.draw();
			GL11.glCullFace(GL11.GL_BACK);
			// from here on it shines by itself
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			for (int i = 0; i < count; i++) if (model.boxes.get(i).material == GuardianModel.CRYSTAL) faces(skin, at[i], model.boxes.get(i));
			GL11.glDisable(GL11.GL_CULL_FACE);
			sky(skin, light, age, real, 1);
			GL11.glEnable(GL11.GL_CULL_FACE);
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_BLEND);
			GL11.glDepthMask(true);
			SpellElement known = real && !dying ? boss.getRemembered() : null;
			float[] core = known == null ? light : tint(known);
			double pulse = 0.84D + 0.16D * Math.sin(age * (0.16D + 0.3D * rage)), eyes = eyes(action, tick, dying, death);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++){
				GuardianModel.Box box = model.boxes.get(i);
				if (box.material != GuardianModel.CORE && box.material != GuardianModel.EYE) continue;
				float[] c = box.material == GuardianModel.EYE ? light : core;
				double white = box.material == GuardianModel.EYE ? 0.45D : 0.35D, k = box.material == GuardianModel.EYE ? eyes : pulse;
				GuardianModel.sides(t, at[i], box, 0, false, k * (c[0] + (1 - c[0]) * white), k * (c[1] + (1 - c[1]) * white), k * (c[2] + (1 - c[2]) * white), 1);
			}
			t.draw();
			// ---- light
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glDepthMask(false);
			GuardianDraw.additive();
			GL11.glCullFace(GL11.GL_FRONT);
			t.startDrawingQuads();
			double rim = (0.34D + 0.30D * rage) * (0.85D + 0.15D * pulse);
			for (int i = 0; i < count; i++) if (model.boxes.get(i).material == GuardianModel.STONE) GuardianModel.sides(t, at[i], model.boxes.get(i), 0.75D, false, light[0], light[1], light[2], rim);
			t.draw();
			GL11.glCullFace(GL11.GL_BACK);
			if (flash > 0 || rage > 0.75D){
				t.startDrawingQuads();
				float[] c = flash > 0 ? GuardianDraw.WHITE : light;
				for (int i = 0; i < count; i++) if (model.boxes.get(i).material <= GuardianModel.GOLD) GuardianModel.sides(t, at[i], model.boxes.get(i), 0.03D, false, c[0], c[1], c[2], flash > 0 ? 0.55D * flash : 0.5D * (rage - 0.75D));
				t.draw();
			}
			GL11.glDisable(GL11.GL_CULL_FACE);
			t.startDrawingQuads();
			GuardianDraw.colour(t, light, 0.25D, 0.75D);
			for (double[] e : edge) GuardianDraw.line(t, e, new double[]{e[3], e[4], e[5]}, 0.055D, 0.055D);
			GuardianDraw.colour(t, light, 0, 0.22D);
			for (double[] e : edge) GuardianDraw.line(t, e, new double[]{e[3], e[4], e[5]}, 0.14D, 0.14D);
			t.draw();
			if (dying) rays(t, heart, light, death);
			if (grown > 0.05D && gone <= 0) crown(t, bones[model.bone("chest")], light, age, GuardianShapes.clamp(grown), pulse);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			halos(t, at, light, core, pulse, eyes, action, tick, dying, death, known != null);
		} finally {
			GL11.glPopAttrib();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
			GL11.glColor4f(1, 1, 1, 1);
			RenderHelper.enableStandardItemLighting();
		}
	}

	static void bind(ResourceLocation texture){
		Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
	}

	private static double shake(double most){
		return most == 0 ? 0 : GuardianBits.jitter(most);
	}

	// ---------------------------------------------------------------- how he moves

	private static double[][] turns(EntityEnderGuardian boss, float[] pose, double age, float partial, double turn, boolean real){
		double[][] r = new double[model.bones.size()][];
		double breath = Math.sin(age * 0.08D), vx = real ? boss.posX - boss.lastTickPosX : 0, vz = real ? boss.posZ - boss.lastTickPosZ : 0, a = Math.toRadians(turn);
		double ahead = Math.max(-1, Math.min(1, (-Math.sin(a) * vx + Math.cos(a) * vz) * 4.0D)), aside = Math.max(-1, Math.min(1, (Math.cos(a) * vx + Math.sin(a) * vz) * 4.0D));
		float cx = pose[EnderPose.CX], cy = pose[EnderPose.CY];
		r[model.bone("hips")] = new double[]{cx * 0.25D + 8 * ahead, cy * 0.3D, pose[EnderPose.CZ] * 0.4D - 8 * aside};
		r[model.bone("chest")] = new double[]{cx * 0.75D + 1.4D * breath, cy * 0.7D, pose[EnderPose.CZ] * 0.6D};
		r[model.bone("neck")] = new double[]{pose[EnderPose.HX] * 0.4D - cx * 0.3D, pose[EnderPose.HY] * 0.4D - cy * 0.4D, 0};
		r[model.bone("head")] = new double[]{pose[EnderPose.HX] * 0.6D - cx * 0.2D, pose[EnderPose.HY] * 0.6D - cy * 0.4D, 0};
		r[model.bone("jaw")] = new double[]{pose[EnderPose.JAW], 0, 0};
		for (int s = 0; s < 2; s++){
			char c = "LR".charAt(s);
			int arm = s == 0 ? EnderPose.AL : EnderPose.AR, side = s == 0 ? 1 : -1;
			r[model.bone("arm" + c)] = new double[]{pose[arm] + breath * 1.5D, pose[arm + 1], pose[arm + 2] + breath * side};
			r[model.bone("fore" + c)] = new double[]{pose[EnderPose.FL + s], 0, 0};
			r[model.bone("hand" + c)] = new double[]{-10 - 4 * breath, 0, 0};
			r[model.bone("leg" + c)] = new double[]{pose[EnderPose.LL + s] + 14 * ahead + 2 * breath * side, 0, 4 * side - 8 * aside};
			r[model.bone("shin" + c)] = new double[]{pose[EnderPose.SL + s] + 10 * ahead, 0, 0};
			r[model.bone("foot" + c)] = new double[]{26, 0, 0};
		}
		for (int i = 0; i < 7; i++){
			// it hangs, and its end comes up again
			double curve = i == 0 ? -34 : i < 4 ? -10 + 0.5D * pose[EnderPose.TX] : pose[EnderPose.TX];
			r[model.bone("tail" + i)] = new double[]{curve * (i == 0 ? 1 : 0.8D) + 3 * Math.sin(age * 0.07D - i * 0.7D) - 5 * ahead, 9 * Math.sin(age * 0.09D - i * 0.75D) + 5 * aside, 0};
		}
		for (int i = 0; i < 4; i++) for (int j = 0; j < 3; j++)
			r[model.bone("cloth" + i + "abc".charAt(j))] = new double[]{(i < 2 ? -4 : 6) + (3 + 3 * j) * Math.sin(age * 0.1D - j * 0.9D + i * 1.3D) + (8 + 5 * j) * ahead, 0, (i % 2 == 0 ? -3 : 3) + (2 + 2 * j) * Math.sin(age * 0.08D - j * 0.8D + i) - (6 + 4 * j) * aside};
		return r;
	}

	private static double eyes(BossActions action, double tick, boolean dying, double death){
		if (dying) return death < 6 ? 1.0D : death > 80 ? 1.0D : 0.4D;
		if (action == BossActions.RISING) return tick < EnderRules.RISE_OUT + 14 ? 0.12D : 1.0D;
		if (action == BossActions.STAGGERED) return ((int)tick & 3) < 2 ? 0.2D : 0.55D;
		return 1.0D;
	}

	/** How much of the void gets out of him: 0..1 and a little over. */
	private static double rage(EntityEnderGuardian boss, BossActions action, double tick, boolean dying, double death, boolean enraged){
		if (dying) return 0.6D + GuardianShapes.clamp(death / 80.0D);
		if (action == BossActions.ENRAGING) return tick < EnderRules.ENRAGE_BURST ? tick / EnderRules.ENRAGE_BURST : 1.4D - 0.7D * GuardianShapes.clamp((tick - 38) / 16.0D);
		return enraged ? 0.7D : 0.3D * (1.0D - boss.getHealth() / Math.max(1.0F, boss.getMaxHealth()));
	}

	private static float[] pose(EntityEnderGuardian boss, BossActions action, double tick, boolean dying, double death, double age, boolean real, boolean enraged){
		float[] wanted = dying ? EnderPose.dying(death) : EnderPose.of(action, tick, enraged);
		if (!real) return wanted;
		if (!dying && action == BossActions.IDLE){
			float head = MathHelper.wrapAngleTo180_float(boss.rotationYawHead - boss.bodyYaw);
			wanted[EnderPose.HY] = -Math.max(-50, Math.min(50, head));
			wanted[EnderPose.HX] += Math.max(-30, Math.min(30, boss.rotationPitch));
		}
		Look look = boss.look instanceof Look ? (Look)boss.look : null;
		if (look == null){
			look = new Look();
			look.action = action;
			look.from = look.now = wanted;
			look.at = age - BLEND;
			boss.look = look;
		}
		if (look.action != action || look.dying != dying){
			look.action = action;
			look.dying = dying;
			look.from = look.now;
			look.at = age;
		}
		double t = (age - look.at) / BLEND;
		look.now = t >= 1 ? wanted : EnderPose.mix(look.from, wanted, GuardianShapes.smooth(t));
		return look.now;
	}

	// ---------------------------------------------------------------- the wings

	/** Bones as {ax, ay, az, bx, by, bz, half at a, half at b}; adds its skin as quads of four points and its free edge as lines. */
	static double[][] wing(double[] m, int side, float[] pose, double beat, double age, List<double[]> skin, List<double[]> edge){
		double[][] flat = EnderWing.flat(pose[EnderPose.WS] + 0.004D * beat);
		double lift = pose[EnderPose.WF] + beat, sweep = pose[EnderPose.WW] - beat * 0.7D, curl = pose[EnderPose.WC];
		double size = Math.sqrt(m[0] * m[0] + m[4] * m[4] + m[8] * m[8]);
		double[] thick = {1.5D, 1.25D, 0.9D};
		List<double[]> rods = new ArrayList<double[]>();
		rods.add(rod(point(m, flat[EnderWing.SHOULDER], side, lift, sweep, curl, 0), point(m, flat[EnderWing.ELBOW], side, lift, sweep, curl, 0), thick[0] * size, thick[1] * size));
		rods.add(rod(point(m, flat[EnderWing.ELBOW], side, lift, sweep, curl, 0), point(m, flat[EnderWing.WRIST], side, lift, sweep, curl, 0), thick[1] * size, thick[2] * size));
		// a claw on the wrist
		double[] w = flat[EnderWing.WRIST];
		rods.add(rod(point(m, w, side, lift, sweep, curl, 0), point(m, new double[]{w[0] + 1.5D, w[1] + 6.5D}, side, lift, sweep, curl, 2), 0.85D * size, 0.05D * size));
		int steps = 4;
		for (int i = 0; i < 4; i++){
			double[] tip = flat[EnderWing.TIP + i], before = point(m, w, side, lift, sweep, curl, 0);
			// a finger bends with the wing
			for (int j = 1; j <= steps; j++){
				double k = j / (double)steps;
				double[] now = point(m, new double[]{w[0] + (tip[0] - w[0]) * k, w[1] + (tip[1] - w[1]) * k}, side, lift, sweep, curl, 0);
				rods.add(rod(before, now, (0.8D - 0.68D * (k - 1.0D / steps)) * size, (0.8D - 0.68D * k) * size));
				before = now;
			}
		}
		for (int i = 0; i < 3; i++) panel(m, w, flat[EnderWing.TIP + i], flat[EnderWing.TIP + i + 1], side, lift, sweep, curl, age, i, skin, edge);
		panel(m, flat[EnderWing.ELBOW], flat[EnderWing.TIP + 3], flat[EnderWing.HIP], side, lift, sweep, curl, age, 3, skin, edge);
		// what is left between the arm and those
		double[][] gap = {w, flat[EnderWing.TIP + 3], flat[EnderWing.ELBOW], flat[EnderWing.HIP], flat[EnderWing.SHOULDER]};
		triangle(m, gap[0], gap[1], gap[2], side, lift, sweep, curl, skin);
		triangle(m, gap[2], gap[3], gap[4], side, lift, sweep, curl, skin);
		return rods.toArray(new double[rods.size()][]);
	}

	private static double[] point(double[] m, double[] flat, int side, double lift, double sweep, double curl, double bulge){
		double[] p = EnderWing.placed(flat, side, lift, sweep, curl, bulge);
		return GuardianShapes.apply(m, 3.5D * side + p[0], 49 + p[1], -4 + p[2]);
	}

	private static void triangle(double[] m, double[] a, double[] b, double[] c, int side, double lift, double sweep, double curl, List<double[]> skin){
		double[] p = point(m, a, side, lift, sweep, curl, 0), q = point(m, b, side, lift, sweep, curl, 0), r = point(m, c, side, lift, sweep, curl, 0);
		skin.add(new double[]{p[0], p[1], p[2], q[0], q[1], q[2], r[0], r[1], r[2], r[0], r[1], r[2]});
	}

	private static void panel(double[] m, double[] root, double[] a, double[] b, int side, double lift, double sweep, double curl, double age, int n, List<double[]> skin, List<double[]> edge){
		int across = 6, out = 4;
		double[][][] p = new double[across + 1][out + 1][];
		for (int i = 0; i <= across; i++) for (int j = 0; j <= out; j++){
			double k = i / (double)across, o = j / (double)out, bulge = -Math.sin(Math.PI * k) * o * (3.2D + 1.2D * Math.sin(age * 0.2D + n + o * 2));
			p[i][j] = point(m, EnderWing.skin(root, a, b, k, o), side, lift, sweep, curl, bulge);
		}
		for (int i = 0; i < across; i++){
			for (int j = 0; j < out; j++){
				double[] q = p[i][j], r = p[i + 1][j], s = p[i + 1][j + 1], u = p[i][j + 1];
				skin.add(new double[]{q[0], q[1], q[2], r[0], r[1], r[2], s[0], s[1], s[2], u[0], u[1], u[2]});
			}
			double[] q = p[i][out], r = p[i + 1][out];
			edge.add(new double[]{q[0], q[1], q[2], r[0], r[1], r[2]});
		}
	}

	private static double[] rod(double[] a, double[] b, double halfA, double halfB){
		return new double[]{a[0], a[1], a[2], b[0], b[1], b[2], halfA, halfB};
	}

	/** A bone from one point to another, four sided. Inside a batch of quads. */
	static void rod(Tessellator t, double[] r, double grow, double red, double green, double blue){
		double[] along = GuardianShapes.unit(new double[]{r[3] - r[0], r[4] - r[1], r[5] - r[2]}), side = GuardianShapes.unit(GuardianShapes.cross(along, Math.abs(along[1]) > 0.9D ? new double[]{1, 0, 0} : new double[]{0, 1, 0})), up = GuardianShapes.cross(side, along);
		double length = Math.sqrt((r[3] - r[0]) * (r[3] - r[0]) + (r[4] - r[1]) * (r[4] - r[1]) + (r[5] - r[2]) * (r[5] - r[2]));
		int[][] corners = {{1, 1}, {1, -1}, {-1, -1}, {-1, 1}};
		for (int i = 0; i < 4; i++){
			int[] p = corners[i], q = corners[(i + 1) % 4];
			double[] n = {side[0] * (p[0] + q[0]) / 2 + up[0] * (p[1] + q[1]) / 2, side[1] * (p[0] + q[0]) / 2 + up[1] * (p[1] + q[1]) / 2, side[2] * (p[0] + q[0]) / 2 + up[2] * (p[1] + q[1]) / 2};
			double s = grow > 0 ? 1 : GuardianModel.shade(n[0], n[1], n[2]);
			t.setColorRGBA_F((float)(red * s), (float)(green * s), (float)(blue * s), 1);
			end(t, r, 0, r[6] + grow, side, up, p, 0, 0);
			end(t, r, 0, r[6] + grow, side, up, q, r[6] * 2, 0);
			end(t, r, 3, r[7] + grow, side, up, q, r[7] * 2, length);
			end(t, r, 3, r[7] + grow, side, up, p, 0, length);
		}
	}

	private static void end(Tessellator t, double[] r, int at, double half, double[] side, double[] up, int[] c, double u, double v){
		t.addVertexWithUV(r[at] + (side[0] * c[0] + up[0] * c[1]) * half, r[at + 1] + (side[1] * c[0] + up[1] * c[1]) * half, r[at + 2] + (side[2] * c[0] + up[2] * c[1]) * half, u, v);
	}

	// ---------------------------------------------------------------- the void

	static void faces(List<double[]> quads, double[] m, GuardianModel.Box box){
		for (int[][] side : GuardianModel.CORNERS){
			double[] q = new double[12];
			for (int c = 0; c < 4; c++) System.arraycopy(GuardianShapes.apply(m, side[c][0] * box.hx, side[c][1] * box.hy, side[c][2] * box.hz), 0, q, c * 3, 3);
			quads.add(q);
		}
	}

	/**
	 * Fills quads, given from the camera, with the sky of the End as seen through them: it does not move with them.
	 * Leaves blending on, as light, and depth not written.
	 */
	static void sky(List<double[]> quads, float[] tint, double age, boolean world, double strength){
		sky(quads, GuardianDraw.view(), tint, age, world, strength);
	}

	/** The same, for quads given in another space, with what is right and up of the eye in it. */
	static void sky(List<double[]> quads, double[][] view, float[] tint, double age, boolean world, double strength){
		double[] ahead = GuardianShapes.cross(view[1], view[0]);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		bind(SKY);
		GL11.glColor4d(0.16D + 0.10D * tint[0], 0.10D + 0.10D * tint[1], 0.20D + 0.10D * tint[2], 1);
		layer(quads, view, ahead, world, 1.1D, 0, 0, 0);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glDepthMask(false);
		GuardianDraw.additive();
		bind(STARS);
		double[] scale = {1.6D, 0.95D, 0.6D}, bright = {0.55D, 0.8D, 1.0D};
		for (int i = 0; i < 3; i++){
			double w = i / 2.0D;
			GL11.glColor4d((tint[0] * (1 - w * 0.5D) + 0.5D * w) * bright[i], (tint[1] * (1 - w * 0.5D) + 0.5D * w) * bright[i], (tint[2] * (1 - w * 0.5D) + 0.5D * w) * bright[i], strength);
			layer(quads, view, ahead, world, scale[i], age * 0.0011D * (i + 1), age * 0.0017D * (3 - i), i * 37);
		}
	}

	private static void layer(List<double[]> quads, double[][] view, double[] ahead, boolean world, double scale, double du, double dv, double turn){
		double c = Math.cos(Math.toRadians(turn)) * scale, s = Math.sin(Math.toRadians(turn)) * scale;
		GL11.glBegin(GL11.GL_QUADS);
		for (double[] q : quads) for (int i = 0; i < 12; i += 3){
			double a = q[i] * view[0][0] + q[i + 1] * view[0][1] + q[i + 2] * view[0][2], b = q[i] * view[1][0] + q[i + 1] * view[1][1] + q[i + 2] * view[1][2], d = world ? q[i] * ahead[0] + q[i + 1] * ahead[1] + q[i + 2] * ahead[2] : 4.0D;
			GL11.glTexCoord4d(a * c - b * s + du * d, a * s + b * c + dv * d, 0, d);
			GL11.glVertex3d(q[i], q[i + 1], q[i + 2]);
		}
		GL11.glEnd();
	}

	// ---------------------------------------------------------------- light

	/** A soft star over the heart and the eyes. */
	private static void halos(Tessellator t, double[][] at, float[] light, float[] core, double pulse, double eyes, BossActions action, double tick, boolean dying, double death, boolean knows){
		double[][] view = GuardianDraw.view();
		bind(GuardianDraw.STAR);
		t.startDrawingQuads();
		for (int i = 0; i < at.length; i++){
			int m = model.boxes.get(i).material;
			if (m != GuardianModel.CORE && m != GuardianModel.EYE) continue;
			double[] p = at[i], n = GuardianShapes.unit(new double[]{-p[3], -p[7], -p[11]});
			double shown = Math.sqrt(p[1] * p[1] + p[5] * p[5] + p[9] * p[9]) / UNIT, s, off = 0.12D;
			if (m == GuardianModel.CORE){
				s = (knows ? 1.0D : 0.7D) * pulse * Math.max(shown, 0.2D);
				if (dying) s += 3.2D * GuardianShapes.easeIn((death - 60) / 50.0D);
				off = 0.35D;
				GuardianDraw.colour(t, core, 0.15D, 0.8D);
			}else{
				if (eyes < 0.3D) continue;
				s = (0.46D + (action == BossActions.RISING ? 2.6D * Math.max(0, 1 - Math.abs(tick - EnderRules.RISE_OUT - 16) / 4.0D) : 0) + (action == BossActions.JUDGEMENT ? 0.4D : 0) + (action == BossActions.SPINNING && tick > EnderRules.STEP_OUT && tick < EnderRules.STEP_CLAW ? 0.7D : 0)) * shown;
				GuardianDraw.colour(t, light, 0.25D, 0.85D * eyes);
			}
			GuardianDraw.sprite(t, view, p[3] + n[0] * off, p[7] + n[1] * off, p[11] + n[2] * off, s, 0);
		}
		t.draw();
	}

	/** What he wears behind his head in his last phase: the ring around a hole, and blades that turn with it. */
	private static void crown(Tessellator t, double[] m, float[] light, double age, double size, double pulse){
		t.startDrawing(GL11.GL_TRIANGLE_STRIP);
		for (int i = 0; i <= 48; i++){
			double a = Math.PI * 2 * i / 48, c = Math.cos(a), s = Math.sin(a);
			double[] p = GuardianShapes.apply(m, c * 23 * size, 70 + s * 23 * size, -13), q = GuardianShapes.apply(m, c * 25.5D * size, 70 + s * 25.5D * size, -13);
			GuardianDraw.colour(t, light, 0.8D, 0.95D * pulse);
			t.addVertex(p[0], p[1], p[2]);
			GuardianDraw.colour(t, light, 0, 0.3D);
			t.addVertex(q[0], q[1], q[2]);
		}
		t.draw();
		t.startDrawingQuads();
		for (int i = 0; i < 12; i++){
			double a = Math.PI * 2 * i / 12 + age * 0.018D, c = Math.cos(a), s = Math.sin(a), far = (i % 3 == 0 ? 44 : 34) * size;
			GuardianDraw.colour(t, light, 0.35D, 0.9D);
			GuardianDraw.line(t, GuardianShapes.apply(m, c * 27 * size, 70 + s * 27 * size, -13), GuardianShapes.apply(m, c * far, 70 + s * far, -13), 0.22D * size, 0.01D);
		}
		t.draw();
	}

	/** Dying: the light gets out of him in blades, one more at a time. */
	private static void rays(Tessellator t, double[] heart, float[] light, double death){
		t.startDrawingQuads();
		int n = (int)Math.min(18, Math.max(0, (death - 20) / 4.0D));
		for (int i = 0; i < n; i++){
			double a = GuardianShapes.hash(11, i, 1) * Math.PI * 2 + death * 0.012D * (i % 2 == 0 ? 1 : -1), b = (GuardianShapes.hash(11, i, 2) - 0.35D) * 2.2D, far = EnderRules.SIZE * (3 + 5 * GuardianShapes.hash(11, i, 3)) * GuardianShapes.easeOut((death - 24 - i * 4) / 10.0D) * (1 - 0.9D * GuardianShapes.easeIn((death - 92) / 20.0D));
			double[] to = {heart[0] + Math.cos(a) * Math.cos(b) * far, heart[1] + Math.sin(b) * far, heart[2] + Math.sin(a) * Math.cos(b) * far};
			GuardianDraw.beam(t, heart, to, 0.05D, 0.5D, light, 0.35D, 0.55D);
		}
		t.draw();
	}

	/** Dark flames behind him, twelve drawings a second. */
	private static void aura(Tessellator t, double x, double y, double z, double size, float[] light, double strength, float bx, float by){
		if (strength <= 0 || AMCore.config.NoGFX()) return;
		double[] right = GuardianDraw.view()[0], up = {0, 1, 0};
		long frame = (long)Math.floor(GuardianDraw.now() * 12.0D);
		double away = Math.sqrt(x * x + z * z), ox = away < 0.1D ? 0 : x / away * 1.4D * size, oz = away < 0.1D ? 0 : z / away * 1.4D * size;
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glDepthMask(false);
		OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
		GuardianDraw.normal();
		int n = AMCore.config.LowGFX() ? 11 : 21;
		float[] ink = {0.02F, 0.03F, 0.06F};
		for (int layer = 0; layer < 2; layer++){
			t.startDrawingQuads();
			for (int i = 0; i < n; i++){
				double k = i / (n - 1.0D) * 2 - 1, r1 = GuardianShapes.hash(frame, i, layer), r2 = GuardianShapes.hash(frame / 2, i, layer + 5);
				double foot = 0.5D + 3.2D * size * Math.sqrt(Math.max(0, 1 - k * k)) * GuardianShapes.hash(9, i, 1), tall = size * (1.3D + 1.8D * r1) * (1.15D - 0.45D * Math.abs(k)) * (layer == 0 ? 1.0D : 0.68D) * strength;
				GuardianDraw.colour(t, layer == 0 ? light : ink, 0, (layer == 0 ? 0.45D : 0.85D) * strength);
				GuardianDraw.flame(t, new double[]{x + ox + right[0] * k * 1.6D * size, y + foot, z + oz + right[2] * k * 1.6D * size}, right, up, (layer == 0 ? 0.42D : 0.28D) * size, tall, (r2 - 0.5D) * 1.1D + k * 0.6D);
			}
			t.draw();
		}
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glDepthMask(true);
		GL11.glEnable(GL11.GL_CULL_FACE);
		OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
	}
}

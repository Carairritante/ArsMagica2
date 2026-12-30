package am2.client.guardian;

import am2.AMCore;
import am2.bosses.BossActions;
import am2.bosses.EntityLightningGuardian;
import am2.bosses.lightning.LightningRules;
import am2.client.bolt.BoltClient;
import cpw.mods.fml.common.FMLLog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * Draws the Lightning Guardian: a body of lightning with no legs, in old bronze, and six thunder drums behind him. A
 * drum that is lit shines and is joined to the next by an arc: that is how one sees how much of the storm he still has.
 */
public final class LightningBody {
	/** The blue-white of the old one, the gold of his second phase, and white-hot. */
	static final float[] STORM = {0.30F, 0.70F, 1.00F}, THUNDER = {1.00F, 0.74F, 0.16F}, PALE = {0.80F, 0.94F, 1.00F};
	private static final int LEAST = 10 << 4;
	private static final ResourceLocation BODY = new ResourceLocation("arsmagica2", "textures/guardian/lightning_body.png"), MARKS = new ResourceLocation("arsmagica2", "textures/guardian/lightning_marks.png");
	private static final double UNIT = 1.0D / 16.0D, BLEND = 3.0D, SNAP = 4.0D;

	private static GuardianModel model;
	private static boolean broken;
	/** Of each box: the drum it is of, -1 for the body, -2 for the ring that holds the drums. */
	private static int[] drum;

	private static final class Look {
		BossActions action;
		float[] from, now;
		double at;
		boolean dying;
		/** Where his hands and his drums were last drawn, in the world, for what comes out of them. */
		double[] left, right;
		double[][] drums;
	}

	private LightningBody(){}

	private static boolean ready(){
		if (model == null && !broken){
			try {
				model = GuardianModel.load(new ResourceLocation("arsmagica2", "models/guardian/lightning.txt"));
				drum = new int[model.boxes.size()];
				for (int i = 0; i < drum.length; i++){
					int bone = model.boxes.get(i).bone;
					drum[i] = bone == model.bone("drums") ? -2 : -1;
					for (int d = 0; d < LightningRules.DRUMS; d++) if (bone == model.bone("drum" + d)) drum[i] = d;
				}
			} catch (Exception e){
				broken = true;
				FMLLog.warning("[guardian] the body of the Lightning Guardian could not be read: %s", e);
			}
		}
		return model != null;
	}

	static float[] tint(EntityLightningGuardian boss){
		return boss != null && boss.isEnraged() ? THUNDER : STORM;
	}

	/** The colour for BoltClient: -1 is its own blue-white. */
	static int bolt(EntityLightningGuardian boss){
		return boss != null && boss.isEnraged() ? 0xFFB92E : -1;
	}

	/** Where his right hand was last drawn, or about where it is. */
	static double[] right(EntityLightningGuardian boss){
		double[] at = boss.look instanceof Look ? ((Look)boss.look).right : null;
		return at == null ? boss.hand() : at.clone();
	}

	static double[] left(EntityLightningGuardian boss){
		double[] at = boss.look instanceof Look ? ((Look)boss.look).left : null;
		return at == null ? boss.hand() : at.clone();
	}

	/** The place of a drum, or null when it has not been drawn or is no more. */
	static double[] drum(EntityLightningGuardian boss, int which){
		double[][] all = boss.look instanceof Look ? ((Look)boss.look).drums : null;
		return all == null || which < 0 || which >= all.length || all[which] == null ? null : all[which].clone();
	}

	/** Ticks since he left for the other end of a line, while he is lightning and not a body; -1 when he is a body. */
	private static double gone(BossActions action, double tick, boolean enraged){
		if (action != BossActions.SPINNING) return -1;
		double since = tick - LightningRules.STEP_FIRST - LightningRules.STEP_WARN;
		int i = (int)Math.floor(since / LightningRules.STEP_EVERY);
		if (since < 0 || i >= LightningRules.steps(enraged)) return -1;
		double in = since - i * LightningRules.STEP_EVERY;
		return in < 3.0D ? in : -1;
	}

	public static void render(EntityLightningGuardian boss, double x, double y, double z, float yaw, float partial){
		if (!ready()) return;
		boolean real = boss.addedToChunk;
		double age = boss.ticksExisted + partial, tick = real ? boss.getTicksInCurrentAction() + partial : 0;
		BossActions action = real ? boss.getCurrentAction() : BossActions.IDLE;
		boolean dying = real && boss.getHealth() <= 0;
		double death = dying ? Math.max(0.0D, boss.getDyingTicks() - 1 + partial) : 0;
		if (dying && death >= LightningRules.DIE_BURST || !dying && gone(action, tick, boss.isEnraged()) >= 0) return;
		double turn = real ? boss.prevBodyYaw + MathHelper.wrapAngleTo180_float(boss.bodyYaw - boss.prevBodyYaw) * partial : yaw;
		float[] pose = pose(boss, action, tick, dying, death, age, partial, real);
		double rage = rage(boss, action, tick, dying, death);
		float[] light = GuardianDraw.mix(STORM, THUNDER, boss.isEnraged() ? action == BossActions.ENRAGING ? (tick - 16) / 20.0D : 1.0D : 0.0D);
		if (dying) light = GuardianDraw.mix(light, PALE, death / 80.0D);
		int charge = !real ? LightningRules.FULL : action == BossActions.RISING && !dying ? 2 * (int)GuardianShapes.lerp(0, LightningRules.DRUMS, GuardianShapes.clamp((tick - LightningRules.RISE_FIRST + LightningRules.RISE_EVERY) / (LightningRules.RISE_EVERY * (double)LightningRules.DRUMS))) : boss.getCharge();

		// ---- where everything is
		double shiver = action == BossActions.ENRAGING && tick < LightningRules.ENRAGE_BURST ? 0.05D * tick / 30.0D : action == BossActions.CHARGE && tick > 50 && tick < 106 ? 0.02D : action == BossActions.STAGGERED && tick < 60 ? 0.015D : dying && death > 80 ? 0.05D : 0;
		double[] body = GuardianShapes.at(x + shake(shiver), y + (pose[LightningPose.Y] + 4 + 2.6D * Math.sin(age * 0.085D)) * UNIT + shake(shiver), z + shake(shiver));
		body = GuardianShapes.scaled(GuardianShapes.turned(body, 1, -turn), UNIT);
		body = GuardianShapes.moved(GuardianShapes.turned(GuardianShapes.moved(body, 0, 36, 0), 0, pose[LightningPose.PITCH]), 0, -36, 0);
		double[][] bones = model.bones(body, turns(boss, pose, age, turn, real));
		int count = model.boxes.size();
		double[][] at = new double[count][];
		double[] middle = GuardianShapes.apply(bones[model.bone("drums")], 0, 47, -9), core = GuardianShapes.apply(bones[model.bone("chest")], 0, 39.4D, 0);
		for (int i = 0; i < count; i++){
			GuardianModel.Box box = model.boxes.get(i);
			at[i] = GuardianShapes.times(GuardianShapes.moved(bones[box.bone], box.x, box.y, box.z), box.turn);
			if (drum[i] >= 0) wide(at[i], bones, drum[i], middle, pose[LightningPose.WIDE]);
			if (action == BossActions.RISING && !dying) at[i] = formed(at[i], i, tick, core);
			if (dying) at[i] = undone(at[i], i, death, middle, core);
		}
		double[][] skins = new double[LightningRules.DRUMS][];
		for (int i = 0; i < count; i++) if (model.boxes.get(i).material == GuardianModel.PLATE && skins[drum[i]] == null) skins[drum[i]] = new double[]{at[i][3], at[i][7], at[i][11], size(at[i])};

		// ---- drawing
		Tessellator t = Tessellator.instance;
		float bx = OpenGlHelper.lastBrightnessX, by = OpenGlHelper.lastBrightnessY;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_POLYGON_BIT);
		try {
			RenderHelper.disableStandardItemLighting();
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_BLEND);
			GL11.glEnable(GL11.GL_ALPHA_TEST);
			GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
			GL11.glShadeModel(GL11.GL_FLAT);
			GL11.glCullFace(GL11.GL_BACK);
			GL11.glEnable(GL11.GL_CULL_FACE);
			// he is never black, not even in a cave
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, Math.max(LEAST, bx), by);
			double flash = boss.hurtTime > 0 && !dying ? (boss.hurtTime - partial) / 10.0D : 0;
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			bind(BODY);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++) if (model.boxes.get(i).material <= GuardianModel.GOLD) GuardianModel.sides(t, at[i], model.boxes.get(i), 0, true, 1, 1 - 0.35D * flash, 1 - 0.3D * flash, 1);
			t.draw();
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glCullFace(GL11.GL_FRONT);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++){
				// lightning is drawn with a line of its own colour, metal with ink
				double k = model.boxes.get(i).material == GuardianModel.CRYSTAL ? 0.34D : 0.04D;
				GuardianModel.sides(t, at[i], model.boxes.get(i), 0.36D, false, 0.02D + k * light[0], 0.02D + k * light[1], 0.07D + k * light[2], 1);
			}
			t.draw();
			GL11.glCullFace(GL11.GL_BACK);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			// from here on it shines by itself
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			bind(BODY);
			long frame = (long)Math.floor(GuardianDraw.now() * 14.0D);
			boolean dead = action == BossActions.STAGGERED && !dying && tick < 76;
			double beat = dead ? 0.42D + 0.2D * GuardianShapes.hash(frame, 3, 1) : 0.93D + 0.09D * GuardianShapes.hash(frame, 1, 1);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++){
				GuardianModel.Box box = model.boxes.get(i);
				if (box.material < GuardianModel.CRYSTAL) continue;
				double white = (boss.isEnraged() ? 0.30D : 0.44D) + 0.3D * flash, k = 1.25D * beat;
				if (box.material == GuardianModel.EYE){
					white = 0.75D;
					k = eyes(action, tick, dying, death);
				}else if (box.material == GuardianModel.CORE) white = 0.7D;
				else if (box.material == GuardianModel.PLATE){
					int lit = LightningRules.marks(charge, box.plate);
					white = lit == 2 ? 0.55D : 0.15D;
					k = lit == 2 ? 1.0D : lit == 1 ? 0.5D + 0.3D * GuardianShapes.hash(frame / 2, box.plate, 2) : 0.20D;
				}
				float[] c = light;
				GuardianModel.sides(t, at[i], box, 0, box.material == GuardianModel.CRYSTAL, k * (c[0] + (1 - c[0]) * white), k * (c[1] + (1 - c[1]) * white), k * (c[2] + (1 - c[2]) * white), 1);
			}
			t.draw();
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glDepthMask(false);
			GuardianDraw.additive();
			double lit = action == BossActions.RISING ? GuardianShapes.clamp((tick - LightningRules.RISE_BODY - 6) / 10.0D) : dead ? 0.3D : 1.0D;
			bind(MARKS);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++) if (model.boxes.get(i).material == GuardianModel.STONE) GuardianModel.sides(t, at[i], model.boxes.get(i), 0.03D, false, light[0] * 0.8D + 0.2D, light[1] * 0.8D + 0.2D, light[2] * 0.8D + 0.2D, lit * beat);
			t.draw();
			halos(t, at, skins, light, charge, action, tick, dying, death, beat);
		} finally {
			GL11.glPopAttrib();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
			GL11.glColor4f(1, 1, 1, 1);
			RenderHelper.enableStandardItemLighting();
		}
		if (real && boss.look instanceof Look){
			Look look = (Look)boss.look;
			look.right = world(bones, "handR", -13.6D, 20, 2);
			look.left = world(bones, "handL", 13.6D, 20, 2);
			look.drums = new double[skins.length][];
			for (int i = 0; i < skins.length; i++) if (skins[i] != null && skins[i][3] > 0.3D) look.drums[i] = new double[]{skins[i][0] + RenderManager.renderPosX, skins[i][1] + RenderManager.renderPosY, skins[i][2] + RenderManager.renderPosZ};
		}
		if (real) arcs(boss, bones, skins, charge, action, tick, dying, death, rage);
	}

	private static void bind(ResourceLocation texture){
		Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
	}

	private static double shake(double most){
		return most == 0 ? 0 : GuardianBits.jitter(most);
	}

	/** How large a piece is drawn now, 1 for its own size. */
	private static double size(double[] m){
		return Math.sqrt(m[1] * m[1] + m[5] * m[5] + m[9] * m[9]) / UNIT;
	}

	// ---------------------------------------------------------------- how he moves

	/** Moves a drum out from the middle of the ring, or in. */
	private static void wide(double[] place, double[][] bones, int which, double[] middle, double wide){
		GuardianModel.Bone b = model.bones.get(model.bone("drum" + which));
		double[] at = GuardianShapes.apply(bones[model.bone("drum" + which)], b.x, b.y, b.z);
		for (int i = 0; i < 3; i++) place[i * 4 + 3] += (at[i] - middle[i]) * (wide - 1);
	}

	private static double[][] turns(EntityLightningGuardian boss, float[] pose, double age, double turn, boolean real){
		double[][] r = new double[model.bones.size()][];
		double breath = Math.sin(age * 0.09D);
		double vx = real ? boss.posX - boss.lastTickPosX : 0, vz = real ? boss.posZ - boss.lastTickPosZ : 0, a = Math.toRadians(turn);
		double ahead = Math.max(-1, Math.min(1, (-Math.sin(a) * vx + Math.cos(a) * vz) * 4.0D)), aside = Math.max(-1, Math.min(1, (Math.cos(a) * vx + Math.sin(a) * vz) * 4.0D));
		r[model.bone("hips")] = new double[]{pose[LightningPose.CX] * 0.25D + 9 * ahead, pose[LightningPose.CY] * 0.3D, -9 * aside};
		r[model.bone("chest")] = new double[]{pose[LightningPose.CX] * 0.75D + breath, pose[LightningPose.CY] * 0.7D, pose[LightningPose.CZ]};
		r[model.bone("head")] = new double[]{pose[LightningPose.HX] - pose[LightningPose.CX] * 0.35D, pose[LightningPose.HY] - pose[LightningPose.CY] * 0.8D, 0};
		r[model.bone("armL")] = new double[]{pose[LightningPose.AL] + breath * 1.5D, pose[LightningPose.AL + 1], pose[LightningPose.AL + 2] + breath * 2};
		r[model.bone("armR")] = new double[]{pose[LightningPose.AR] + breath * 1.5D, pose[LightningPose.AR + 1], pose[LightningPose.AR + 2] - breath * 2};
		r[model.bone("foreL")] = new double[]{pose[LightningPose.FL], 0, 0};
		r[model.bone("foreR")] = new double[]{pose[LightningPose.FR], 0, 0};
		// the ring stays upright behind him while he bends
		r[model.bone("drums")] = new double[]{-pose[LightningPose.CX] * 0.55D, -pose[LightningPose.CY] * 0.5D, pose[LightningPose.SPIN]};
		double stand = pose[LightningPose.HAIR];
		for (int i = 0; i < 8; i++) r[model.bone("hair" + i)] = new double[]{-stand * 0.3D + 7 * Math.sin(age * 0.5D + i * 1.9D) - 14 * ahead, 0, 5 * Math.sin(age * 0.43D + i * 2.7D)};
		r[model.bone("plateF")] = new double[]{-stand * 0.6D + 3 * breath + 14 * ahead, 0, 0};
		r[model.bone("plateB")] = new double[]{stand * 0.6D - 3 * breath + 14 * ahead, 0, 0};
		r[model.bone("plateL")] = new double[]{8 * ahead, 0, stand * 0.6D + 3 * breath - 10 * aside};
		r[model.bone("plateR")] = new double[]{8 * ahead, 0, -stand * 0.6D - 3 * breath - 10 * aside};
		for (int i = 0; i < 4; i++) r[model.bone("tail" + "ABCD".charAt(i))] = new double[]{8 * Math.sin(age * 0.16D - i * 1.1D) + 13 * ahead, 24 * Math.sin(age * 0.12D - i), 10 * Math.sin(age * 0.19D - i * 1.3D) - 10 * aside};
		return r;
	}

	private static double eyes(BossActions action, double tick, boolean dying, double death){
		if (dying) return death < 6 ? 1.0D : death > 92 ? 1.0D : Math.max(0.2D, 1.0D - death / 40.0D);
		if (action == BossActions.RISING) return tick < LightningRules.RISE_BODY + 14 ? 0.0D : 1.0D;
		if (action == BossActions.STAGGERED) return tick > 74 ? 1.0D : ((int)tick & 3) < 2 ? 0.2D : 0.5D;
		return 1.0D;
	}

	/** How much lightning runs over him: 0 little, 1 all over. */
	private static double rage(EntityLightningGuardian boss, BossActions action, double tick, boolean dying, double death){
		if (dying) return 0.6D + death / 60.0D;
		double all = boss.isEnraged() ? 0.7D : 0.25D;
		if (action == BossActions.ENRAGING || action == BossActions.JUDGEMENT || action == BossActions.CHARGE) all += 0.6D;
		if (action == BossActions.STAGGERED) all = 0.8D;
		return all;
	}

	private static float[] pose(EntityLightningGuardian boss, BossActions action, double tick, boolean dying, double death, double age, float partial, boolean real){
		float[] wanted = dying ? LightningPose.dying(death) : LightningPose.of(action, tick);
		if (!real) return wanted;
		if (!dying && action == BossActions.IDLE){
			float head = MathHelper.wrapAngleTo180_float(boss.rotationYawHead - boss.bodyYaw);
			wanted[LightningPose.HY] = -Math.max(-50, Math.min(50, head));
			wanted[LightningPose.HX] += Math.max(-30, Math.min(30, boss.rotationPitch));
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
			look.from = look.now.clone();
			// six drums look the same every sixth of a turn
			look.from[LightningPose.SPIN] %= 60.0F;
			look.at = age;
		}
		double t = (age - look.at) / BLEND;
		look.now = t >= 1 ? wanted : LightningPose.mix(look.from, wanted, GuardianShapes.smooth(t));
		return look.now;
	}

	// ---------------------------------------------------------------- coming and going

	/** Each drum comes with its own bolt; then one strikes the middle, and the body springs out of it. */
	private static double[] formed(double[] place, int i, double tick, double[] core){
		double start = drum[i] >= 0 ? LightningRules.RISE_FIRST + LightningRules.RISE_EVERY * drum[i] : LightningRules.RISE_BODY + (drum[i] == -2 ? 0 : 5 * GuardianShapes.hash(3, i, 1));
		double k = (tick - start) / SNAP;
		if (k >= 1) return place;
		if (k <= 0) return GuardianShapes.scaled(place, 0);
		double[] out = GuardianShapes.scaled(place, GuardianShapes.overshoot(k));
		if (drum[i] == -1) for (int c = 0; c < 3; c++) out[c * 4 + 3] = GuardianShapes.lerp(core[c], place[c * 4 + 3], GuardianShapes.overshoot(k));
		return out;
	}

	/** Dying: a drum bursts, and another; the ring falls, the bronze falls, and what is left is only light, which goes up. */
	private static double[] undone(double[] place, int i, double death, double[] middle, double[] core){
		GuardianModel.Box box = model.boxes.get(i);
		if (drum[i] >= 0){
			double since = death - LightningRules.DIE_FIRST - LightningRules.DIE_EVERY * (LightningRules.DRUMS - 1 - drum[i]);
			return since <= 0 ? place : falling(place, i, since, 1.4D);
		}
		if (drum[i] == -2) return falling(place, i, death - LightningRules.DIE_FIRST - LightningRules.DIE_EVERY * (LightningRules.DRUMS - 1) - 6, 0.8D);
		if (box.material <= GuardianModel.GOLD) return falling(place, i, death - 90 - 8 * GuardianShapes.hash(5, i, 1), 1.0D);
		double k = GuardianShapes.easeIn((death - 98) / 14.0D);
		if (k <= 0) return place;
		double[] out = GuardianShapes.scaled(place, 1 - 0.7D * k);
		out[3] = GuardianShapes.lerp(place[3], core[0], 0.8D * k);
		out[7] = place[7] + 2.0D * k;
		out[11] = GuardianShapes.lerp(place[11], core[2], 0.8D * k);
		return out;
	}

	private static double[] falling(double[] place, int i, double since, double force){
		if (since <= 0) return place;
		double s = since / 20.0D, side = GuardianShapes.hash(5, i, 2) * Math.PI * 2, left = 1 - GuardianShapes.easeIn((since - 8) / 16.0D);
		if (left <= 0) return GuardianShapes.scaled(place, 0);
		double[] out = place.clone();
		out[3] = out[7] = out[11] = 0;
		out = GuardianShapes.scaled(GuardianShapes.times(GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(0, 0, 0), 2, since * 13 * (GuardianShapes.hash(5, i, 3) - 0.5D)), 0, since * 11), out), left);
		out[3] = place[3] + Math.cos(side) * 2.6D * force * s;
		out[7] = place[7] + 3.4D * force * s - 7.0D * s * s;
		out[11] = place[11] + Math.sin(side) * 2.6D * force * s;
		return out;
	}

	// ---------------------------------------------------------------- light

	/** A soft star over the core, the eyes and every lit drum. */
	private static void halos(Tessellator t, double[][] at, double[][] skins, float[] light, int charge, BossActions action, double tick, boolean dying, double death, double beat){
		double[][] view = GuardianDraw.view();
		bind(GuardianDraw.STAR);
		t.startDrawingQuads();
		for (int i = 0; i < at.length; i++){
			int m = model.boxes.get(i).material;
			if (m != GuardianModel.CORE && m != GuardianModel.EYE) continue;
			double[] p = at[i], n = GuardianShapes.unit(new double[]{-p[3], -p[7], -p[11]});
			double shown = size(p), s, off = 0.12D;
			if (shown < 0.05D) continue;
			if (m == GuardianModel.CORE){
				s = 0.24D * model.boxes.get(i).hx * beat * shown;
				if (dying) s *= 1 + 5 * GuardianShapes.easeIn(death / LightningRules.DIE_BURST);
				GuardianDraw.colour(t, light, 0.25D, 0.7D);
			}else{
				double on = eyes(action, tick, dying, death);
				if (on < 0.4D) continue;
				s = 0.40D + (action == BossActions.RISING ? 2.6D * Math.max(0, 1 - Math.abs(tick - LightningRules.RISE_BODY - 17) / 4.0D) : 0);
				GuardianDraw.colour(t, light, 0.4D, 0.8D * on);
			}
			GuardianDraw.sprite(t, view, p[3] + n[0] * off, p[7] + n[1] * off, p[11] + n[2] * off, s, 0);
		}
		for (int i = 0; i < skins.length; i++){
			int lit = LightningRules.marks(charge, i);
			if (lit == 0 || skins[i] == null || skins[i][3] < 0.2D) continue;
			GuardianDraw.colour(t, light, 0.1D, lit == 2 ? 0.38D * beat : 0.15D);
			GuardianDraw.sprite(t, view, skins[i][0], skins[i][1], skins[i][2], 0.95D * skins[i][3], 0.8D * i);
		}
		t.draw();
	}

	/** World place of a point of a bone. */
	private static double[] world(double[][] bones, String bone, double x, double y, double z){
		double[] p = GuardianShapes.apply(bones[model.bone(bone)], x, y, z);
		return new double[]{p[0] + RenderManager.renderPosX, p[1] + RenderManager.renderPosY, p[2] + RenderManager.renderPosZ};
	}

	/** The arcs that run over him, drawn with the lightning of the spells. */
	private static void arcs(EntityLightningGuardian boss, double[][] bones, double[][] skins, int charge, BossActions action, double tick, boolean dying, double death, double rage){
		int id = boss.getEntityId(), colour = bolt(boss);
		boolean low = AMCore.config.LowGFX();
		if (action == BossActions.RISING && tick < LightningRules.RISE_BODY + 6) rage = -1;
		// from a lit drum to the next one that is lit
		double[][] at = new double[skins.length][];
		for (int i = 0; i < skins.length; i++) if (skins[i] != null && skins[i][3] > 0.5D && LightningRules.marks(charge, i) > 0) at[i] = new double[]{skins[i][0] + RenderManager.renderPosX, skins[i][1] + RenderManager.renderPosY, skins[i][2] + RenderManager.renderPosZ};
		for (int i = 0; i < at.length; i++){
			double[] next = at[(i + 1) % at.length];
			if (at[i] != null && next != null && !(dying && death > 80)) BoltClient.arc(at[i], next, 0.030D, 0.85D, id * 31L + i, 11.0D, colour);
		}
		if (rage < 0) return;
		String[][] ends = {{"chest", "handL"}, {"chest", "handR"}, {"head", "armL"}, {"hips", "tailD"}, {"head", "armR"}, {"handL", "hips"}, {"handR", "hips"}, {"armL", "armR"}};
		long now = (long)Math.floor(GuardianDraw.now() * 9.0D);
		for (int i = 0; i < (low ? 4 : ends.length); i++){
			if (GuardianShapes.hash(now, i, id) > 0.18D + 0.6D * rage) continue;
			double[][] p = new double[2][];
			for (int e = 0; e < 2; e++){
				GuardianModel.Bone b = model.bones.get(model.bone(ends[i][e]));
				p[e] = world(bones, ends[i][e], b.x + 8 * (GuardianShapes.hash(now, i, 3 + e) - 0.5D), b.y - 2 + 6 * (GuardianShapes.hash(now, i, 5 + e) - 0.5D), b.z + 9 * (GuardianShapes.hash(now, i, 7 + e) - 0.35D));
			}
			BoltClient.arc(p[0], p[1], 0.022D, 0.8D, now * 17 + i, 9.0D, colour);
		}
		if (action == BossActions.JUDGEMENT){
			// what he calls down, held up to the sky
			double[] hand = world(bones, "handR", -13.6D, 20, 2), other = world(bones, "handL", 13.6D, 20, 2);
			for (int i = 0; i < 4; i++){
				double[] from = i % 2 == 0 ? hand : other;
				BoltClient.arc(from, new double[]{boss.posX + GuardianBits.jitter(0.4D), from[1] + 2.4D, boss.posZ + GuardianBits.jitter(0.4D)}, 0.045D, 0.9D, id * 7L + i, 16.0D, colour);
			}
		}

	}
}

package am2.client.guardian;

import am2.AMCore;
import am2.bosses.BossActions;
import am2.bosses.EntityAirGuardian;
import am2.bosses.air.AirRules;
import cpw.mods.fml.common.FMLLog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * Draws the Air Guardian: a slim body of porcelain that floats over two crossed cubes, as it always did, now with a
 * scarf that the wind never leaves alone and two wings of blades. A blade is there for each point of its concentration.
 */
public final class AirBody {
	/** The light of its gem, that of the storm of its second phase, and that of the clouds. */
	static final float[] SKY = {0.36F, 1.00F, 0.84F}, STORM = {0.42F, 0.56F, 1.00F}, CLOUD = {0.86F, 0.95F, 1.00F};
	private static final int LEAST = 10 << 4;
	private static final ResourceLocation BODY = new ResourceLocation("arsmagica2", "textures/guardian/air_body.png"),
			RUNES = new ResourceLocation("arsmagica2", "textures/guardian/air_runes.png"), TEARS = new ResourceLocation("arsmagica2", "textures/guardian/air_tears.png");
	private static final double UNIT = 1.0D / 16.0D, BLEND = 4.0D;
	/** Ticks: when the first piece of it is there and when the last one is. The feathers unfold after that, one by one. */
	static final double FIRST = 22.0D, LAST = 42.0D, SNAP = 9.0D;

	private static GuardianModel model;
	private static boolean broken;
	private static double[] order;
	/** Of each box: which feather it is of, or one of these. */
	private static int[] part;
	private static final int CLOTH = -1, CUBE = -2;

	private static final class Look {
		BossActions action;
		float[] from, now;
		double at, last;
		boolean dying;
		/** How much of each feather is there. */
		final double[] feathers = {1, 1, 1, 1, 1, 1, 1, 1};
	}

	private AirBody(){}

	private static boolean ready(){
		if (model == null && !broken){
			try {
				model = GuardianModel.load(new ResourceLocation("arsmagica2", "models/guardian/air.txt"));
				order = new double[model.boxes.size()];
				part = new int[order.length];
				int[] feathers = new int[AirRules.FOCUS];
				for (int i = 0; i < feathers.length; i++) feathers[i] = model.bone("feather" + (i < 4 ? "L" : "R") + i % 4);
				for (int i = 0; i < order.length; i++){
					GuardianModel.Box b = model.boxes.get(i);
					part[i] = b.bone == model.bone("cubeA") || b.bone == model.bone("cubeB") || b.bone == model.bone("seed") ? CUBE : CLOTH;
					for (int f = 0; f < feathers.length; f++) if (b.bone == feathers[f]) part[i] = f;
					// the cubes first, then the rest from the waist up
					order[i] = part[i] == CUBE ? 0.2D * GuardianShapes.hash(7, i, 1) : 0.2D + 0.65D * GuardianShapes.clamp((b.y - 22.0D) / 40.0D) + 0.15D * GuardianShapes.hash(7, i, 1);
				}
			} catch (Exception e){
				broken = true;
				FMLLog.warning("[guardian] the body of the Air Guardian could not be read: %s", e);
			}
		}
		return model != null;
	}

	static float[] tint(EntityAirGuardian boss){
		return boss != null && boss.isEnraged() ? STORM : SKY;
	}

	/** Whether this feather is still there with so much of its concentration left: the outer ones go first, from one side and the other. */
	static boolean has(int feather, int focus){
		return rank(feather) < focus;
	}

	/** 0 is the last one that it keeps. */
	static int rank(int feather){
		return (3 - feather % 4) * 2 + (feather < 4 ? 0 : 1);
	}

	/** When a feather unfolds as it appears, and when it falls as it dies. */
	private static double unfolds(int feather){
		return 42 + rank(feather) * 4;
	}

	private static double falls(int feather){
		return 20 + (7 - rank(feather)) * 6;
	}

	public static void render(EntityAirGuardian boss, double x, double y, double z, float yaw, float partial){
		if (!ready()) return;
		boolean real = boss.addedToChunk;
		double age = boss.ticksExisted + partial, tick = real ? boss.getTicksInCurrentAction() + partial : 0;
		BossActions action = real ? boss.getCurrentAction() : BossActions.IDLE;
		boolean dying = real && boss.getHealth() <= 0;
		double death = dying ? Math.max(0.0D, boss.getDyingTicks() - 1 + partial) : 0;
		if (dying && death >= AirRules.DIE_BURST) return;
		// up there nobody sees it; the comet that comes down is in AirScenes
		if (!dying && action == BossActions.LEAPING && tick >= AirRules.DIVE_UP + 1 && tick < AirRules.DIVE_LAND) return;
		double turn = real ? boss.prevBodyYaw + MathHelper.wrapAngleTo180_float(boss.bodyYaw - boss.prevBodyYaw) * partial : yaw;
		Look look = real ? look(boss, action, dying, age) : null;
		float[] pose = pose(boss, look, action, tick, dying, death, age);
		double rage = rage(boss, action, tick, dying, death);
		float[] light = GuardianDraw.mix(SKY, STORM, boss.isEnraged() ? action == BossActions.ENRAGING ? (tick - 14) / 20.0D : 1.0D : 0.0D);
		if (dying) light = GuardianDraw.mix(light, CLOUD, death / 80.0D);

		// ---- where everything is
		double shiver = action == BossActions.ENRAGING && tick < AirRules.ENRAGE_BURST ? 0.05D * tick / 30.0D : dying && death > 60 ? 0.025D : 0, bob = boss.grounded() || dying ? 0 : 2.6D * Math.sin(age * 0.09D);
		double[] body = GuardianShapes.at(x + shake(shiver), y + (pose[AirPose.Y] + bob) * UNIT + shake(shiver), z + shake(shiver));
		body = GuardianShapes.scaled(GuardianShapes.turned(body, 1, -turn), UNIT);
		double[] lean = lean(boss, real, turn, partial);
		double[] stand = body;
		body = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.moved(body, 0, 30, 0), 1, pose[AirPose.SPIN]), 0, pose[AirPose.PITCH] + 16 * lean[0]), 2, pose[AirPose.ROLL] - 16 * lean[1]);
		body = GuardianShapes.moved(body, 0, -30, 0);
		double[][] turns = turns(boss, pose, age, lean, action, tick, dying ? death : -1), bones = model.bones(body, turns);
		// the cubes stay upright below it
		double[][] below = model.bones(stand, turns);
		for (String name : new String[]{"cubeA", "cubeB", "seed"}) bones[model.bone(name)] = below[model.bone(name)];
		int count = model.boxes.size();
		double[][] at = new double[count][];
		for (int i = 0; i < count; i++){
			GuardianModel.Box box = model.boxes.get(i);
			at[i] = GuardianShapes.times(GuardianShapes.moved(bones[box.bone], box.x, box.y, box.z), box.turn);
			if (part[i] >= 0){
				double k = look == null ? 1 : look.feathers[part[i]];
				if (action == BossActions.RISING && !dying) k = GuardianShapes.overshoot((tick - unfolds(part[i])) / 7.0D);
				if (k < 1) at[i] = grown(at[i], bones[box.bone], box, k);
			}
			if (action == BossActions.RISING && !dying) at[i] = blown(at[i], i, tick, x, y, z);
			if (dying) at[i] = scattered(at[i], i, death, x, y, z);
		}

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
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, Math.max(LEAST, bx), by);
			double flash = boss.hurtTime > 0 && !dying ? (boss.hurtTime - partial) / 10.0D : 0;
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			bind(BODY);
			t.startDrawingQuads();
			// a little less red than the light of the world, so that its white stays cold at any hour
			for (int i = 0; i < count; i++) if (model.boxes.get(i).material <= GuardianModel.GOLD) GuardianModel.sides(t, at[i], model.boxes.get(i), 0, true, 0.90D + 0.10D * flash, 0.97D - 0.27D * flash, 1 - 0.25D * flash, 1);
			t.draw();
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glCullFace(GL11.GL_FRONT);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++) GuardianModel.sides(t, at[i], model.boxes.get(i), 0.32D, false, 0.05D + 0.2D * light[0] * rage * rage, 0.07D + 0.2D * light[1] * rage * rage, 0.20D + 0.25D * light[2] * rage * rage, 1);
			t.draw();
			GL11.glCullFace(GL11.GL_BACK);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			// from here on it shines by itself
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			bind(BODY);
			double beat = 0.86D + 0.14D * Math.sin(age * (0.18D + 0.25D * rage)), out = action == BossActions.STAGGERED ? 0.35D : 1.0D;
			t.startDrawingQuads();
			for (int i = 0; i < count; i++){
				GuardianModel.Box box = model.boxes.get(i);
				if (box.material < GuardianModel.CRYSTAL) continue;
				double white = box.material == GuardianModel.EYE ? 0.65D : box.material == GuardianModel.CORE ? 0.45D : 0.2D, k = box.material == GuardianModel.EYE ? eyes(action, tick, dying, death) : beat * out;
				GuardianModel.sides(t, at[i], box, 0, box.material == GuardianModel.CRYSTAL, k * (light[0] + (1 - light[0]) * white), k * (light[1] + (1 - light[1]) * white), k * (light[2] + (1 - light[2]) * white), 1);
			}
			t.draw();
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glDepthMask(false);
			GuardianDraw.additive();
			double lit = action == BossActions.RISING ? GuardianShapes.clamp((tick - 60) / 14.0D) : 1.0D;
			marks(t, RUNES, at, light, lit * out * (0.6D + 0.3D * beat), 0.03D);
			if (rage > 0.02D) marks(t, TEARS, at, light, Math.min(1.0D, rage) * beat, 0.05D);
			if (flash > 0) marks(t, TEARS, at, GuardianDraw.WHITE, flash * 0.8D, 0.06D);
			halos(t, at, light, beat * out, action, tick, dying, death);
			if (real && !dying && action != BossActions.RISING && action != BossActions.STAGGERED) winds(t, x, y, z, age, light, boss.isEnraged());
		} finally {
			GL11.glPopAttrib();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
			GL11.glColor4f(1, 1, 1, 1);
			RenderHelper.enableStandardItemLighting();
		}
	}

	private static void bind(ResourceLocation texture){
		Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
	}

	private static double shake(double most){
		return most == 0 ? 0 : GuardianBits.jitter(most);
	}

	// ---------------------------------------------------------------- how it moves

	/** How fast it goes, ahead and aside, -1..1. */
	private static double[] lean(EntityAirGuardian boss, boolean real, double turn, float partial){
		if (!real) return new double[2];
		double vx = boss.posX - boss.lastTickPosX, vz = boss.posZ - boss.lastTickPosZ, a = Math.toRadians(turn);
		return new double[]{Math.max(-1, Math.min(1, (-Math.sin(a) * vx + Math.cos(a) * vz) * 4.0D)), Math.max(-1, Math.min(1, (Math.cos(a) * vx + Math.sin(a) * vz) * 4.0D))};
	}

	/** The turn of every bone. The cloth streams behind it as if it were always in a gale. */
	private static double[][] turns(EntityAirGuardian boss, float[] pose, double age, double[] lean, BossActions action, double tick, double death){
		double[][] r = new double[model.bones.size()][];
		double breath = Math.sin(age * 0.09D), ahead = lean[0], aside = lean[1];
		// the cubes never stand still, until it falls
		double fast = boss.isEnraged() ? 1.7D : 1.0D, a = age * 2.4D * fast;
		if (action == BossActions.SPINNING && death < 0) a += pose[AirPose.SPIN];
		if (action == BossActions.STAGGERED) a = 20;
		if (death >= 0) a = 20 + 40 * Math.exp(-death / 14.0D);
		r[model.bone("cubeA")] = new double[]{35 + a * 0.35D, a, 45};
		r[model.bone("cubeB")] = new double[]{-35, -a * 1.2D, 45 + a * 0.4D};
		r[model.bone("seed")] = new double[]{0, a * 2, 0};
		r[model.bone("hips")] = new double[]{pose[AirPose.CX] * 0.25D, pose[AirPose.CY] * 0.3D, 0};
		r[model.bone("chest")] = new double[]{pose[AirPose.CX] * 0.75D + breath, pose[AirPose.CY] * 0.7D, pose[AirPose.CZ]};
		r[model.bone("head")] = new double[]{pose[AirPose.HX] - pose[AirPose.CX] * 0.35D, pose[AirPose.HY] - pose[AirPose.CY] * 0.8D, 0};
		for (int s = 0; s < 2; s++){
			int arm = s == 0 ? AirPose.AL : AirPose.AR, sign = s == 0 ? 1 : -1;
			String side = s == 0 ? "L" : "R";
			r[model.bone("pad" + side)] = new double[]{pose[arm] * 0.25D, 0, sign * (4 + 3 * Math.sin(age * 0.09D + 1)) + pose[arm + 2] * 0.35D};
			r[model.bone("arm" + side)] = new double[]{pose[arm] + breath * 1.5D, pose[arm + 1], pose[arm + 2] + sign * breath};
			r[model.bone("fore" + side)] = new double[]{pose[s == 0 ? AirPose.FL : AirPose.FR], 0, 0};
			double flap = 5 * Math.sin(age * 0.13D);
			r[model.bone("wing" + side)] = new double[]{-pose[AirPose.WP] - 8 * ahead, 0, 0};
			for (int f = 0; f < 4; f++) r[model.bone("feather" + side + f)] = new double[]{0, 0, -sign * (pose[AirPose.WS] + f * pose[AirPose.WF] + flap * (0.4D + 0.3D * f) + 2 * Math.sin(age * 0.21D + f * 1.3D))};
			for (int j = 0; j < 4; j++)
				r[model.bone("scarf" + side + "abcd".charAt(j))] = new double[]{(j == 0 ? 26 : 4) + 11 * Math.sin(age * 0.24D - j * 1.0D + s * 1.3D) - 10 * ahead * (j == 0 ? 1 : 0), sign * (j == 0 ? 16 : 3) + 12 * Math.sin(age * 0.17D - j * 0.9D + s * 2) + 10 * aside, 0};
		}
		for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++)
			r[model.bone("hair" + i + "abc".charAt(j))] = new double[]{(j == 0 ? -18 : -4) + (5 + 3 * j) * Math.sin(age * 0.2D - j * 0.9D + i) - pose[AirPose.CX] * (j == 0 ? 0.4D : 0), (i - 1) * -9 + 6 * Math.sin(age * 0.15D - j * 0.8D + i * 2), 0};
		for (int i = 0; i < 6; i++){
			double q = Math.toRadians(i * 60 + 30), sx = Math.sin(q), cz = Math.cos(q);
			for (int j = 0; j < 2; j++){
				double out = 16 + 9 * Math.sin(age * 0.16D - j * 1.0D + i * 1.1D) + (action == BossActions.SPINNING && death < 0 ? 30 * GuardianShapes.clamp(tick / 14.0D) * (1 - GuardianShapes.clamp((tick - AirRules.SPIN_BURST) / 6.0D)) : 0);
				r[model.bone("sash" + i + "ab".charAt(j))] = new double[]{-out * cz + 12 * ahead, 0, out * sx - 12 * aside};
			}
		}
		return r;
	}

	private static double eyes(BossActions action, double tick, boolean dying, double death){
		if (dying) return death < 4 ? 1.0D : Math.max(0.1D, 1.0D - death / 60.0D);
		if (action == BossActions.RISING) return tick < 72 ? 0.0D : 1.0D;
		if (action == BossActions.STAGGERED) return ((int)tick & 3) < 2 ? 0.2D : 0.5D;
		return 1.0D;
	}

	/** How much of the wind inside of it shows. */
	private static double rage(EntityAirGuardian boss, BossActions action, double tick, boolean dying, double death){
		if (dying) return 0.4D + GuardianShapes.clamp(death / 80.0D);
		if (action == BossActions.ENRAGING) return tick < AirRules.ENRAGE_BURST ? 0.9D * tick / AirRules.ENRAGE_BURST : 1.3D - 0.7D * GuardianShapes.clamp((tick - 38) / 16.0D);
		return (boss.isEnraged() ? 0.6D : 0.25D * (1.0D - boss.getHealth() / Math.max(1.0F, boss.getMaxHealth()))) + (action == BossActions.STAGGERED ? 0.35D : 0);
	}

	private static Look look(EntityAirGuardian boss, BossActions action, boolean dying, double age){
		Look look = boss.look instanceof Look ? (Look)boss.look : null;
		if (look == null){
			boss.look = look = new Look();
			look.action = action;
			look.from = look.now = AirPose.of(action, 0);
			look.at = age - BLEND;
			look.last = age;
		}
		if (look.action != action || look.dying != dying){
			look.action = action;
			look.dying = dying;
			look.from = look.now.clone();
			// a whole turn is no turn
			look.from[AirPose.SPIN] = MathHelper.wrapAngleTo180_float(look.from[AirPose.SPIN]);
			look.at = age;
		}
		double step = Math.max(0, Math.min(3, age - look.last));
		look.last = age;
		for (int i = 0; i < 8; i++) look.feathers[i] = has(i, boss.getFocus()) || dying ? Math.min(1, look.feathers[i] + step / 8.0D) : Math.max(0, look.feathers[i] - step / 1.5D);
		return look;
	}

	private static float[] pose(EntityAirGuardian boss, Look look, BossActions action, double tick, boolean dying, double death, double age){
		float[] wanted = dying ? AirPose.dying(death) : AirPose.of(action, tick);
		if (look == null) return wanted;
		if (!dying && action == BossActions.IDLE){
			float head = MathHelper.wrapAngleTo180_float(boss.rotationYawHead - boss.bodyYaw);
			wanted[AirPose.HY] = -Math.max(-50, Math.min(50, head));
			wanted[AirPose.HX] += Math.max(-30, Math.min(30, boss.rotationPitch));
		}
		double t = (age - look.at) / BLEND;
		look.now = t >= 1 ? wanted : AirPose.mix(look.from, wanted, GuardianShapes.smooth(t));
		return look.now;
	}

	// ---------------------------------------------------------------- coming and going with the wind

	/** A feather that is only partly there is a smaller one, on the same root. */
	private static double[] grown(double[] place, double[] bone, GuardianModel.Box box, double k){
		GuardianModel.Bone root = model.bones.get(box.bone);
		double[] foot = GuardianShapes.apply(bone, root.x, root.y, root.z), out = GuardianShapes.scaled(place, Math.max(0, k));
		for (int i = 0; i < 3; i++) out[i * 4 + 3] = GuardianShapes.lerp(foot[i], place[i * 4 + 3], k);
		return out;
	}

	/** A piece comes in on the wind, around and around, and turns into its place. */
	private static double[] blown(double[] place, int i, double tick, double x, double y, double z){
		double k = GuardianShapes.smooth((tick - FIRST - (LAST - FIRST) * order[i]) / SNAP / 1.6D);
		if (k >= 1 || part[i] >= 0) return place;
		if (k <= 0) return GuardianShapes.scaled(place, 0);
		double a = GuardianShapes.hash(21, i, 1) * Math.PI * 2 + (1 - k) * 5, r = 5.5D * (1 - k) * (1 - k);
		double[] out = place.clone();
		out[3] = out[7] = out[11] = 0;
		out = GuardianShapes.scaled(GuardianShapes.times(GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(0, 0, 0), 1, (1 - k) * 400), 0, (1 - k) * 200), out), GuardianShapes.overshoot(k));
		out[3] = place[3] + Math.cos(a) * r;
		out[7] = place[7] - (place[7] - y) * (1 - k) * 0.6D;
		out[11] = place[11] + Math.sin(a) * r;
		return out;
	}

	/** Dying: the feathers come loose one after another and drift down, and then the wind takes it apart from below. */
	private static double[] scattered(double[] place, int i, double death, double x, double y, double z){
		GuardianModel.Box box = model.boxes.get(i);
		if (part[i] >= 0){
			double since = death - falls(part[i]);
			if (since <= 0) return place;
			double gone = 1 - GuardianShapes.smooth((since - 22) / 10.0D), side = GuardianShapes.hash(5, part[i], 1) - 0.5D;
			// it falls as one piece, swaying as feathers do
			double[] root = GuardianShapes.at(x, y + 2.7D, z), swing = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(0, 0, 0), 2, 40 * side * Math.sin(since * 0.22D) + since * 3 * side), 0, since * 2.4D), local = place.clone();
			local[3] -= root[3];
			local[7] -= root[7];
			local[11] -= root[11];
			double[] out = GuardianShapes.scaled(GuardianShapes.times(swing, local), Math.max(0, gone));
			out[3] = root[3] + out[3] * gone + (part[i] < 4 ? 1 : -1) * 0.05D * since * Math.cos(since * 0.13D);
			out[7] = root[7] + out[7] * gone - 0.085D * since;
			out[11] = root[11] + out[11] * gone + side * 0.07D * since;
			return out;
		}
		double start = 70 + 24 * GuardianShapes.clamp(box.y / 60.0D) + 6 * GuardianShapes.hash(5, i, 3), k = (death - start) / 9.0D;
		if (k <= 0) return place;
		if (k >= 1) return GuardianShapes.scaled(place, 0);
		double[] out = place.clone();
		out[3] = out[7] = out[11] = 0;
		out = GuardianShapes.scaled(GuardianShapes.times(GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(0, 0, 0), 1, 260 * k), 0, 140 * k), out), 1 - GuardianShapes.easeIn(k));
		double dx = place[3] - x, dz = place[11] - z, a = Math.atan2(dz, dx) + 2.6D * k, r = Math.hypot(dx, dz) + 1.6D * k;
		out[3] = x + Math.cos(a) * r;
		out[7] = place[7] + 2.2D * k * k;
		out[11] = z + Math.sin(a) * r;
		return out;
	}

	// ---------------------------------------------------------------- light

	private static void marks(Tessellator t, ResourceLocation texture, double[][] at, float[] tint, double alpha, double grow){
		bind(texture);
		t.startDrawingQuads();
		for (int i = 0; i < at.length; i++)
			if (model.boxes.get(i).material == GuardianModel.STONE) GuardianModel.sides(t, at[i], model.boxes.get(i), grow, false, tint[0] * 0.8D + 0.2D, tint[1] * 0.8D + 0.2D, tint[2] * 0.8D + 0.2D, alpha);
		t.draw();
	}

	/** A soft star over the gems and the eyes. */
	private static void halos(Tessellator t, double[][] at, float[] light, double beat, BossActions action, double tick, boolean dying, double death){
		double[][] view = GuardianDraw.view();
		bind(GuardianDraw.STAR);
		t.startDrawingQuads();
		for (int i = 0; i < at.length; i++){
			int m = model.boxes.get(i).material;
			if (m != GuardianModel.CORE && m != GuardianModel.EYE) continue;
			double[] p = at[i], n = GuardianShapes.unit(new double[]{-p[3], -p[7], -p[11]});
			double shown = Math.sqrt(p[1] * p[1] + p[5] * p[5] + p[9] * p[9]) / UNIT, s, off = 0.1D;
			if (shown < 0.05D) continue;
			if (m == GuardianModel.CORE){
				s = (part[i] == CUBE ? 0.95D : 0.6D) * beat * shown;
				if (dying && part[i] != CUBE) s += 2.2D * GuardianShapes.easeIn((death - 50) / 50.0D);
				off = 0.25D;
				GuardianDraw.colour(t, light, 0.2D, 0.7D);
			}else{
				double on = eyes(action, tick, dying, death);
				if (on < 0.3D) continue;
				s = 0.34D + (action == BossActions.RISING ? 2.2D * Math.max(0, 1 - Math.abs(tick - 75) / 4.0D) : 0);
				GuardianDraw.colour(t, light, 0.4D, 0.8D * on);
			}
			GuardianDraw.sprite(t, view, p[3] + n[0] * off, p[7] + n[1] * off, p[11] + n[2] * off, s, 0);
		}
		t.draw();
	}

	/** Two or three thin winds that never stop going around it. */
	private static void winds(Tessellator t, double x, double y, double z, double age, float[] light, boolean enraged){
		if (AMCore.config.NoGFX()) return;
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glShadeModel(GL11.GL_SMOOTH);
		for (int i = 0; i < (enraged ? 5 : 3); i++){
			double lap = age * (0.13D + 0.02D * i) * (enraged ? 1.4D : 1.0D) + i * 2.1D, high = 0.6D + 0.75D * i + 0.3D * Math.sin(age * 0.05D + i * 2), r = 1.1D + 0.25D * Math.sin(age * 0.07D + i);
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int j = 0; j <= 18; j++){
				double k = j / 18.0D, a = lap - k * 2.4D, w = 0.05D * Math.sin(Math.PI * k), py = y + high + 0.35D * Math.sin(a * 1.0D + i) + 0.3D * k;
				GuardianDraw.colour(t, i % 2 == 0 ? CLOUD : light, 0.3D, 0.75D * (1 - k));
				t.addVertex(x + Math.cos(a) * r, py - w, z + Math.sin(a) * r);
				t.addVertex(x + Math.cos(a) * r, py + w, z + Math.sin(a) * r);
			}
			t.draw();
		}
		GL11.glEnable(GL11.GL_TEXTURE_2D);
	}
}

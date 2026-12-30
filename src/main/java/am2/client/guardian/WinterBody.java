package am2.client.guardian;

import am2.AMCore;
import am2.bosses.BossActions;
import am2.bosses.EntityWinterGuardian;
import am2.bosses.winter.WinterRules;
import cpw.mods.fml.common.FMLLog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * Draws the Winter Guardian: the golem of snow and ice it always was, with its helmet, its loose arms and the cage that
 * turns under it. Snow blows together into it when it appears, its shell melts under fire, its fists fly by
 * themselves, and it turns to ice when it dies.
 */
public final class WinterBody {
	/** Snow is never brown nor black, not by torches nor in a cave: it is lit white, this much at least. */
	private static final double LEAST = 0.66D;
	private static final ResourceLocation BODY = new ResourceLocation("arsmagica2", "textures/guardian/winter_body.png"), RUNES = new ResourceLocation("arsmagica2", "textures/guardian/winter_runes.png");
	private static final double UNIT = 1.0D / 16.0D, BLEND = 4.0D, FIRST = 26.0D, LAST = 74.0D, SNAP = 8.0D;
	private static final int PLATES = 6;

	private static GuardianModel model;
	private static boolean broken;
	private static double[] order;

	/** What it looked like in the last frame. */
	private static final class Look {
		BossActions action;
		float[] from, now;
		double at, last;
		boolean dying;
		/** How much of its shell is shown: it follows what there is. */
		double ice = 1;
		/** Where its hands are in the world. */
		final double[][] hands = new double[2][];
	}

	private WinterBody(){}

	private static boolean ready(){
		if (model == null && !broken){
			try {
				model = GuardianModel.load(new ResourceLocation("arsmagica2", "models/guardian/winter.txt"));
				order = new double[model.boxes.size()];
				// from the cage up, then the arms, the helmet last
				String[] bones = {"cubeB", "cubeA", "cage", "orn", "belly", "chest", "shL", "shR", "armL", "armR", "foreL", "foreR", "handL", "handR", "head"};
				double[] when = {0.02D, 0.06D, 0.10D, 0.16D, 0.22D, 0.30D, 0.46D, 0.50D, 0.54D, 0.58D, 0.62D, 0.66D, 0.72D, 0.76D, 0.84D};
				for (int i = 0; i < order.length; i++) for (int b = 0; b < bones.length; b++)
					if (model.bone(bones[b]) == model.boxes.get(i).bone) order[i] = model.boxes.get(i).plate >= 0 ? 0.90D : when[b] + 0.12D * GuardianShapes.hash(11, i, b);
			} catch (Exception e){
				broken = true;
				FMLLog.warning("[guardian] the body of the Winter Guardian could not be read: %s", e);
			}
		}
		return model != null;
	}

	public static void render(EntityWinterGuardian boss, double x, double y, double z, float yaw, float partial){
		if (!ready()) return;
		// one shown in a book is not in the world and does nothing
		boolean real = boss.addedToChunk;
		double age = boss.ticksExisted + partial, tick = real ? boss.getTicksInCurrentAction() + partial : 0;
		BossActions action = real ? boss.getCurrentAction() : BossActions.IDLE;
		boolean dying = real && boss.getHealth() <= 0;
		double death = dying ? Math.max(0.0D, boss.getDyingTicks() - 1 + partial) : 0;
		if (dying && death >= WinterRules.DIE_BURST) return;
		if (real && boss.isEnraged() && action != BossActions.ENRAGING && !dying) WinterEffects.storm(boss);
		// once the ice has it, nothing of it moves any more
		double alive = dying ? Math.min(age, age - death + Math.min(death, WinterRules.DIE_STILL)) : age;
		double turn = real ? boss.prevBodyYaw + MathHelper.wrapAngleTo180_float(boss.bodyYaw - boss.prevBodyYaw) * partial : yaw;
		float[] pose = pose(boss, action, tick, dying, death, age, partial, real);
		double shell = real ? shell(boss, age, dying) : 1, rage = action == BossActions.ENRAGING ? GuardianShapes.clamp((tick - 12) / 20.0D) : boss.isEnraged() ? 1 : 0;
		boolean soft = real && !dying && boss.isSoft();
		// the third phase: it grows, and the northern lights are in it
		double titan = !real || !boss.isTitan() ? 0 : action == BossActions.ENRAGING && !dying ? GuardianShapes.overshoot((tick - WinterRules.ENRAGE_BURST + 3) / 9.0D) : 1;
		if (boss.isTitan() && real) rage = 1;
		float[] light = GuardianDraw.mix(GuardianDraw.mix(WinterScenes.FROST, WinterScenes.STORM, rage), WinterScenes.AURORA, 0.8D * titan);
		if (soft) light = GuardianDraw.mix(light, WinterScenes.HEAT, 0.85D);
		double white = dying ? GuardianShapes.smooth((death - 8) / (WinterRules.DIE_STILL - 8.0D)) : 0;

		// ---- where everything is
		double shiver = action == BossActions.ENRAGING && tick < WinterRules.ENRAGE_BURST ? 0.05D * tick / 30.0D : action == BossActions.DOMAIN && tick > 60 && tick < WinterRules.ZERO_FREEZE ? 0.03D : action == BossActions.CHARGE && tick > 8 && tick < WinterRules.CHARGE_GO ? 0.03D : dying && death > 80 ? 0.05D : 0;
		double size = UNIT * (1.0D + 0.08D * rage + 0.52D * titan);
		double[] body = GuardianShapes.at(x + shake(shiver), y + (pose[EarthPose.Y] + 2.2D + 2.0D * Math.sin(alive * 0.08D)) * UNIT + shake(shiver), z + shake(shiver));
		body = GuardianShapes.scaled(GuardianShapes.turned(body, 1, -turn), size);
		body = GuardianShapes.moved(GuardianShapes.turned(GuardianShapes.moved(body, 0, 36, 0), 0, pose[EarthPose.PITCH]), 0, -36, 0);
		double[][] turns = new double[model.bones.size()][];
		double breath = Math.sin(alive * 0.08D + 0.8D), fast = action == BossActions.CHARGE && tick > WinterRules.CHARGE_GO - 6 ? 30 : boss.isEnraged() ? 7 : 3, spin = alive * fast;
		turns[model.bone("chest")] = new double[]{pose[EarthPose.CX] + breath * 1.2D, pose[EarthPose.CY], pose[EarthPose.CZ]};
		turns[model.bone("head")] = new double[]{pose[EarthPose.HX], pose[EarthPose.HY], 0};
		turns[model.bone("belly")] = new double[]{-pose[EarthPose.CX] * 0.6D, -pose[EarthPose.CY] * 0.6D, 0};
		turns[model.bone("cubeA")] = new double[]{0, spin, 0};
		turns[model.bone("cubeB")] = new double[]{0, -spin * 1.5D, 0};
		turns[model.bone("cage")] = new double[]{4 * breath, spin, 0};
		turns[model.bone("orn")] = new double[]{0, -spin * 0.8D, 5 * breath};
		turns[model.bone("shL")] = new double[]{0, spin * 0.5D, 0};
		turns[model.bone("shR")] = new double[]{0, -spin * 0.5D, 0};
		turns[model.bone("armL")] = new double[]{pose[EarthPose.AL] + breath * 2.0D, pose[EarthPose.AL + 1], pose[EarthPose.AL + 2] + breath};
		turns[model.bone("armR")] = new double[]{pose[EarthPose.AR] + breath * 2.0D, pose[EarthPose.AR + 1], pose[EarthPose.AR + 2] - breath};
		turns[model.bone("foreL")] = new double[]{pose[EarthPose.FL], 0, 0};
		turns[model.bone("foreR")] = new double[]{pose[EarthPose.FR], 0, 0};
		double[][] bones = model.bones(body, turns);
		if (real && !dying) for (int side = 0; side < 2; side++) away(boss, side, bones, size);
		int count = model.boxes.size();
		double[][] at = new double[count][];
		for (int i = 0; i < count; i++){
			GuardianModel.Box box = model.boxes.get(i);
			double[] m = GuardianShapes.moved(bones[box.bone], box.x, box.y, box.z);
			at[i] = GuardianShapes.times(m, box.turn);
			if (box.plate >= 0) at[i] = melted(at[i], shell * PLATES - (PLATES - 1 - box.plate), size);
			if (action == BossActions.RISING && !dying) at[i] = blown(at[i], i, tick, x, y, z);
		}

		if (real && boss.look instanceof Look) for (int side = 0; side < 2; side++) ((Look)boss.look).hands[side] = hand(at, model.bone(side == 0 ? "handL" : "handR"));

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
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			double day = Math.max(bx, by * (boss.worldObj == null ? 1.0F : boss.worldObj.getSunBrightness(partial))) / 240.0D, lamp = GuardianShapes.lerp(LEAST, 1, Math.max(white, GuardianShapes.clamp(day))), blue = lamp + (1 - lamp) * 0.45D;
			double flash = boss.hurtTime > 0 && !dying ? (boss.hurtTime - partial) / 10.0D : 0;
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			bind(BODY);
			// wet snow is dark and warm; frozen through, all of it is one pale block
			double r = soft ? 0.80D : 1 - 0.28D * white, g = (soft ? 0.72D : 1) * (1 - 0.30D * flash), b = (soft ? 0.74D : 1) * (1 - 0.30D * flash);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++){
				int m = model.boxes.get(i).material;
				if (m <= GuardianModel.GOLD || m == GuardianModel.PLATE) GuardianModel.sides(t, at[i], model.boxes.get(i), 0, true, r * lamp, g * (lamp + blue) / 2, b * blue, 1);
			}
			t.draw();
			// ink: the same boxes a little larger, only their far sides
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glCullFace(GL11.GL_FRONT);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++) GuardianModel.sides(t, at[i], model.boxes.get(i), 0.38D, false, 0.03D, 0.06D + 0.05D * rage, 0.14D + 0.16D * rage, 1);
			t.draw();
			GL11.glCullFace(GL11.GL_BACK);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			// from here on it shines by itself
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			bind(BODY);
			double beat = 0.86D + 0.14D * Math.sin(alive * (0.16D + 0.25D * rage));
			t.startDrawingQuads();
			for (int i = 0; i < count; i++){
				GuardianModel.Box box = model.boxes.get(i);
				if (box.material < GuardianModel.CRYSTAL || box.material == GuardianModel.PLATE) continue;
				double w = box.material == GuardianModel.EYE ? 0.55D : box.material == GuardianModel.CORE ? 0.45D : 0.12D, k = box.material == GuardianModel.EYE ? eyes(action, tick, dying, death) : dying ? Math.max(0.25D, 1 - death / 40.0D) : beat;
				GuardianModel.sides(t, at[i], box, 0, box.material == GuardianModel.CRYSTAL, k * (light[0] + (1 - light[0]) * w), k * (light[1] + (1 - light[1]) * w), k * (light[2] + (1 - light[2]) * w), 1);
			}
			t.draw();
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glDepthMask(false);
			GuardianDraw.additive();
			double lit = action == BossActions.RISING ? GuardianShapes.clamp((tick - LAST) / 10.0D) : dying ? 1 + death / 60.0D : 1;
			bind(RUNES);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++){
				int m = model.boxes.get(i).material;
				if (m == GuardianModel.STONE || m == GuardianModel.PLATE) GuardianModel.sides(t, at[i], model.boxes.get(i), 0.03D, false, light[0] * 0.85D + 0.15D, light[1] * 0.85D + 0.15D, light[2] * 0.85D + 0.15D, Math.min(1, lit * (0.6D + 0.4D * beat)));
			}
			t.draw();
			halos(t, at, light, beat, action, tick, dying, death, size, soft);
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			if (white > 0.01D) glaze(t, at, white, death);
			GL11.glShadeModel(GL11.GL_SMOOTH);
			GL11.glDisable(GL11.GL_CULL_FACE);
			if (real && !dying && action != BossActions.RISING) winds(t, x, y, z, age, light, 0.35D + 0.65D * rage);
			if (titan > 0.01D && !(dying && death > WinterRules.DIE_STILL)) crown(t, body, size, titan, alive);
			if (real && !dying && (action == BossActions.STRIKE || action == BossActions.RUNE_CUT)) claws(t, x, y + size * 34.0D, z, turn, action, tick, light);
		} finally {
			GL11.glPopAttrib();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
			GL11.glColor4f(1, 1, 1, 1);
			RenderHelper.enableStandardItemLighting();
		}
	}

	/** The middle of a hand, in the world. */
	private static double[] hand(double[][] at, int bone){
		double[] p = new double[3];
		int n = 0;
		for (int i = 0; i < at.length; i++) if (model.boxes.get(i).bone == bone){
			for (int a = 0; a < 3; a++) p[a] += at[i][3 + a * 4];
			n++;
		}
		if (n == 0) return null;
		return new double[]{p[0] / n + net.minecraft.client.renderer.entity.RenderManager.renderPosX, p[1] / n + net.minecraft.client.renderer.entity.RenderManager.renderPosY, p[2] / n + net.minecraft.client.renderer.entity.RenderManager.renderPosZ};
	}

	/** Where a hand was in the last frame (0 left, 1 right), or null when it is not there. */
	static double[] hand(EntityWinterGuardian boss, int side){
		if (!(boss.look instanceof Look) || !(side == 0 ? boss.hasLeftArm() : boss.hasRightArm())) return null;
		return ((Look)boss.look).hands[side];
	}

	private static void bind(ResourceLocation texture){
		Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
	}

	private static double shake(double most){
		return most == 0 ? 0 : GuardianBits.jitter(most);
	}

	private static double eyes(BossActions action, double tick, boolean dying, double death){
		if (dying) return death > WinterRules.DIE_STILL ? 0.10D : Math.max(0.10D, 1.0D - death / 30.0D);
		if (action == BossActions.RISING) return tick < 78 ? 0.10D : 1.0D;
		if (action == BossActions.STAGGERED) return ((int)tick & 3) < 2 ? 0.25D : 0.6D;
		return 1.0D;
	}

	private static double shell(EntityWinterGuardian boss, double age, boolean dying){
		if (!(boss.look instanceof Look)) return 1;
		Look look = (Look)boss.look;
		double want = dying ? look.ice : boss.getIce(), step = Math.max(0, Math.min(3, age - look.last)) * (want > look.ice ? 0.045D : 0.03D);
		look.last = age;
		look.ice += Math.max(-step, Math.min(step, want - look.ice));
		return look.ice;
	}

	private static float[] pose(EntityWinterGuardian boss, BossActions action, double tick, boolean dying, double death, double age, float partial, boolean real){
		float[] wanted = dying ? WinterPose.dying(death) : WinterPose.of(action, tick);
		if (!real) return wanted;
		if (!dying && action == BossActions.IDLE){
			// it glides: it leans into its way and its arms trail
			double pace = Math.min(1.0D, (boss.prevLimbSwingAmount + (boss.limbSwingAmount - boss.prevLimbSwingAmount) * partial) * 2.0D);
			wanted[EarthPose.CX] += 13 * pace;
			wanted[EarthPose.AL] += 22 * pace;
			wanted[EarthPose.AR] += 22 * pace;
			float head = MathHelper.wrapAngleTo180_float(boss.rotationYawHead - boss.bodyYaw);
			wanted[EarthPose.HY] = -Math.max(-50, Math.min(50, head)) - wanted[EarthPose.CY];
			wanted[EarthPose.HX] += Math.max(-30, Math.min(30, boss.rotationPitch)) - 12 * (float)pace;
		}
		Look look = boss.look instanceof Look ? (Look)boss.look : null;
		if (look == null){
			look = new Look();
			look.action = action;
			look.from = look.now = wanted;
			look.at = age - BLEND;
			look.last = age;
			look.ice = boss.getIce();
			boss.look = look;
		}
		if (look.action != action || look.dying != dying){
			look.action = action;
			look.dying = dying;
			look.from = look.now;
			look.at = age;
		}
		double t = (age - look.at) / BLEND;
		look.now = t >= 1 ? wanted : EarthPose.mix(look.from, wanted, GuardianShapes.smooth(t));
		return look.now;
	}

	// ---------------------------------------------------------------- its fists and its shell

	/** A fist that is away is drawn where it flies, claws first; one nobody saw leave is only gone. */
	private static void away(EntityWinterGuardian boss, int side, double[][] bones, double size){
		int fore = model.bone(side == 0 ? "foreL" : "foreR"), hand = model.bone(side == 0 ? "handL" : "handR");
		WinterScenes.Fist fist = WinterEffects.fist(boss, side);
		if (fist == null){
			if (side == 0 ? boss.hasLeftArm() : boss.hasRightArm()) return;
			bones[fore] = bones[hand] = GuardianShapes.scaled(bones[fore], 0);
			return;
		}
		if (fist.isHome()) return;
		double[] p = fist.place(), d = fist.points(), cam = {net.minecraft.client.renderer.entity.RenderManager.renderPosX, net.minecraft.client.renderer.entity.RenderManager.renderPosY, net.minecraft.client.renderer.entity.RenderManager.renderPosZ};
		double[][] c = ArcaneScenes.across(d);
		// down the arm is down in the model: y is against the way it flies, x and z across it
		double[] m = {c[0][0], -d[0], 0, p[0] - cam[0], c[0][1], -d[1], 0, p[1] - cam[1], c[0][2], -d[2], 0, p[2] - cam[2]};
		double[] third = GuardianShapes.cross(new double[]{m[0], m[4], m[8]}, new double[]{m[1], m[5], m[9]});
		for (int i = 0; i < 3; i++) m[i * 4 + 2] = third[i];
		m = GuardianShapes.turned(GuardianShapes.scaled(m, size), 1, fist.spin());
		bones[fore] = GuardianShapes.moved(m, side == 0 ? -26.5D : 26.5D, -14, -1);
		// open to grab, closed on whom it holds
		bones[hand] = bones[fore];
	}

	/** A piece of its shell: whole above 1, gone below 0; between, it is thinner and hangs lower. */
	private static double[] melted(double[] place, double left, double size){
		if (left >= 1) return place;
		if (left <= 0) return GuardianShapes.scaled(place, 0);
		double[] out = GuardianShapes.scaled(place, 0.35D + 0.65D * GuardianShapes.smooth(left));
		out[7] -= (1 - left) * 3.5D * size;
		return out;
	}

	/** Snow and ice go around with the storm, closer and closer, and freeze into their place. */
	private static double[] blown(double[] place, int i, double tick, double x, double y, double z){
		double snap = FIRST + (LAST - FIRST) * order[i], k = GuardianShapes.easeIn((tick - snap) / SNAP);
		if (k >= 1) return place;
		double born = 6 + 14 * GuardianShapes.hash(31, i, 0), in = GuardianShapes.smooth((tick - born) / 12.0D);
		if (in <= 0) return GuardianShapes.scaled(place, 0);
		double a = GuardianShapes.hash(31, i, 1) * Math.PI * 2 + tick * (0.17D + 0.08D * GuardianShapes.hash(31, i, 2)), r = 2.4D + 2.6D * GuardianShapes.hash(31, i, 3), up = 0.4D + 5.0D * GuardianShapes.hash(31, i, 4);
		double[] out = place.clone();
		out[3] = out[7] = out[11] = 0;
		double spin = (1 - k) * (tick * (7 + 6 * GuardianShapes.hash(31, i, 5)) + 90);
		out = GuardianShapes.scaled(GuardianShapes.times(GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(0, 0, 0), 1, spin), 0, spin * 0.6D), out), in * (0.7D + 0.3D * k));
		out[3] = GuardianShapes.lerp(x + Math.cos(a) * r, place[3], k);
		out[7] = GuardianShapes.lerp(y + up + 0.3D * Math.sin(tick * 0.2D + i), place[7], k);
		out[11] = GuardianShapes.lerp(z + Math.sin(a) * r, place[11], k);
		return out;
	}

	// ---------------------------------------------------------------- light

	/** A soft star over the core and the eyes. */
	private static void halos(Tessellator t, double[][] at, float[] light, double beat, BossActions action, double tick, boolean dying, double death, double size, boolean soft){
		double[][] view = GuardianDraw.view();
		bind(GuardianDraw.STAR);
		t.startDrawingQuads();
		for (int i = 0; i < at.length; i++){
			int m = model.boxes.get(i).material;
			if (m != GuardianModel.CORE && m != GuardianModel.EYE) continue;
			double[] p = at[i], n = GuardianShapes.unit(new double[]{-p[3], -p[7], -p[11]});
			double s, off;
			if (m == GuardianModel.CORE){
				s = (0.9D + (soft ? 1.3D : 0) + (action == BossActions.DOMAIN ? 1.6D * GuardianShapes.clamp(tick / WinterRules.ZERO_FREEZE) : 0)) * beat;
				if (action == BossActions.RISING) s *= GuardianShapes.clamp((tick - 20) / 30.0D) * 2;
				if (dying) s = 0.3D + 5.0D * GuardianShapes.easeIn((death - 44) / 52.0D);
				off = 0.35D;
				GuardianDraw.colour(t, light, 0.35D, 0.8D);
			}else{
				double on = eyes(action, tick, dying, death);
				if (on < 0.3D) continue;
				// the glint of the eyes as it wakes
				s = 0.6D + (action == BossActions.RISING ? 2.8D * Math.max(0, 1 - Math.abs(tick - 80) / 4.0D) : 0) + (action == BossActions.DOMAIN || action == BossActions.CHARGE ? 0.4D : 0);
				off = 0.10D;
				GuardianDraw.colour(t, light, 0.35D, 0.85D * on);
			}
			GuardianDraw.sprite(t, view, p[3] + n[0] * off, p[7] + n[1] * off, p[11] + n[2] * off, s * size * 16.0D, 0);
		}
		t.draw();
	}

	/** The ice that takes it as it dies: a clear skin over every piece, with cracks of light at the end. */
	private static void glaze(Tessellator t, double[][] at, double white, double death){
		GuardianDraw.normal();
		double glow = GuardianShapes.easeIn((death - 60) / 36.0D);
		t.startDrawingQuads();
		for (int i = 0; i < at.length; i++) GuardianModel.sides(t, at[i], model.boxes.get(i), 0.9D * white, true, 0.66D + 0.34D * glow, 0.90D + 0.1D * glow, 1, (0.55D + 0.35D * glow) * white);
		t.draw();
		GuardianDraw.additive();
	}

	/** The wind that never leaves it: ribbons of snow around it. */
	private static void winds(Tessellator t, double x, double y, double z, double age, float[] light, double strength){
		if (AMCore.config.NoGFX()) return;
		GuardianDraw.additive();
		int n = AMCore.config.LowGFX() ? 2 : 3 + (int)Math.round(4 * strength);
		for (int r = 0; r < n; r++){
			double start = age * (0.11D + 0.05D * strength) * (1 + 0.4D * GuardianShapes.hash(13, r, 0)) + r * 2.4D, low = 0.3D + 3.2D * GuardianShapes.hash(13, r, 1), wide = 1.9D + 0.9D * GuardianShapes.hash(13, r, 2);
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i <= 22; i++){
				double k = i / 22.0D, a = start + k * 2.6D, w = 0.10D * Math.sin(Math.PI * k) * (0.5D + strength), h = low + 0.7D * k + 0.2D * Math.sin(age * 0.07D + r);
				GuardianDraw.colour(t, light, 0.6D, 0.55D * strength * Math.sin(Math.PI * k));
				t.addVertex(x + Math.cos(a) * wide, y + h - w, z + Math.sin(a) * wide);
				t.addVertex(x + Math.cos(a) * wide, y + h + w, z + Math.sin(a) * wide);
			}
			t.draw();
		}
	}

	/** The great snowflake that turns behind it, with two more within. */
	private static void crown(Tessellator t, double[] body, double size, double grown, double age){
		GuardianDraw.additive();
		double[] c = GuardianShapes.apply(body, 0, 52, -17);
		double[] a = GuardianShapes.unit(new double[]{body[0], body[4], body[8]}), b = GuardianShapes.unit(new double[]{body[1], body[5], body[9]});
		t.startDrawingQuads();
		for (int i = 0; i < 3; i++){
			GuardianDraw.colour(t, i == 1 ? WinterScenes.STORM : WinterScenes.AURORA, i == 2 ? 0.9D : 0.25D, (i == 0 ? 0.55D : 0.8D) * GuardianShapes.clamp(grown));
			WinterScenes.flake(t, c, a, b, size * (i == 0 ? 80 : i == 1 ? 58 : 78) * grown, age * (i == 1 ? -0.022D : 0.013D), 1, i == 0 ? 2.4D : 0.9D, i == 1 ? 9 : 4);
		}
		t.draw();
	}

	/** Three lines side by side where its claws passed. */
	private static void claws(Tessellator t, double x, double y, double z, double yaw, BossActions action, double tick, float[] light){
		GuardianDraw.additive();
		int first = action == BossActions.STRIKE ? WinterRules.STRIKE_ONE : WinterRules.CUT_FIRST, every = action == BossActions.STRIKE ? WinterRules.STRIKE_TWO - WinterRules.STRIKE_ONE : WinterRules.CUT_EVERY;
		for (int hit = 0; hit < (action == BossActions.STRIKE ? 2 : 4); hit++){
			double k = (tick - first - hit * every + 2.5D) / 7.0D;
			if (k <= 0 || k >= 1) continue;
			double head = GuardianShapes.easeOut(k / 0.5D), tail = GuardianShapes.easeOut((k - 0.25D) / 0.75D), dir = hit % 2 == 0 ? 1 : -1, lean = action == BossActions.STRIKE ? hit == 0 ? 0.25D : 1.1D : hit == 0 ? 0 : 1.2D;
			for (int c = -1; c <= 1; c++) for (int layer = 0; layer < 2; layer++){
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int i = 0; i <= 20; i++){
					double p = i / 20.0D, q = Math.toRadians(-85 + 170 * GuardianShapes.lerp(tail, head, p)), a = Math.toRadians(yaw + 90) + dir * q * Math.cos(lean), up = -dir * Math.sin(q) * Math.sin(lean) * 2.6D + c * 0.42D;
					double out = 3.4D - 0.25D * Math.abs(c), half = (layer == 0 ? 0.26D : 0.09D) * Math.sin(Math.PI * Math.min(1, p * 0.7D + 0.02D));
					GuardianDraw.colour(t, layer == 0 ? light : GuardianDraw.WHITE, layer, (layer == 0 ? 0.7D : 1.0D) * p * (1 - k * 0.7D));
					t.addVertex(x + Math.cos(a) * out, y - 0.3D + up + half, z + Math.sin(a) * out);
					t.addVertex(x + Math.cos(a) * (out - half), y - 0.3D + up - half, z + Math.sin(a) * (out - half));
				}
				t.draw();
			}
		}
	}
}

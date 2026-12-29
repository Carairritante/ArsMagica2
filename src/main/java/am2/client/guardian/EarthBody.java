package am2.client.guardian;

import am2.AMCore;
import am2.bosses.BossActions;
import am2.bosses.EntityEarthGuardian;
import am2.bosses.earth.EarthRules;
import cpw.mods.fml.common.FMLLog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * Draws the Earth Guardian: poses it, puts it together piece by piece when it appears, opens its cracks as it is hurt
 * and takes it apart when it dies. Flat shades, an ink line around every stone, and light where its power shows.
 */
public final class EarthBody {
	/** Its own power lights it: it is never black, not even in a cave. */
	private static final int LEAST = 9 << 4;
	private static final ResourceLocation BODY = new ResourceLocation("arsmagica2", "textures/guardian/earth_body.png"),
			RUNES = new ResourceLocation("arsmagica2", "textures/guardian/earth_runes.png"), CRACKS = new ResourceLocation("arsmagica2", "textures/guardian/earth_cracks.png");
	private static final double UNIT = 1.0D / 16.0D, BLEND = 4.0D;
	/** Ticks: when the pieces come out of the ground, when the first one finds its place and when the last one does. */
	static final double OUT = 8.0D, FIRST = 30.0D, LAST = 66.0D, SNAP = 6.0D;

	private static GuardianModel model;
	private static boolean broken;
	private static double[] order;

	/** What it looked like in the last frame, to go smoothly from one move to the next. */
	private static final class Look {
		BossActions action;
		float[] from, now;
		double at;
		boolean dying;
		/** Plates of armour in the last frame, and when they last came back. */
		int plates = EarthRules.PLATES;
		double back = -99;
		/** Where its fists are in the world: left x, y, z, right x, y, z. */
		double[] hands;
		/** The last tick that threw sparks and dust, and how far it had come together. */
		int thrown;
		double gathered;
	}

	private EarthBody(){}

	private static boolean ready(){
		if (model == null && !broken){
			try {
				model = GuardianModel.load(new ResourceLocation("arsmagica2", "models/guardian/earth.txt"));
				order = new double[model.boxes.size()];
				String[] bones = {"chest", "spine", "orbit", "armL", "armR", "foreL", "foreR", "handL", "handR", "head"};
				double[] when = {0.02D, 0.26D, 0.34D, 0.40D, 0.46D, 0.56D, 0.62D, 0.70D, 0.76D, 0.88D};
				for (int i = 0; i < order.length; i++)
					for (int b = 0; b < bones.length; b++)
						if (model.bone(bones[b]) == model.boxes.get(i).bone) order[i] = i == 0 ? 0 : model.boxes.get(i).plate >= 0 ? 0.90D + 0.09D * model.boxes.get(i).plate / EarthRules.PLATES : when[b] + 0.12D * GuardianShapes.hash(11, i, b);
			} catch (Exception e){
				broken = true;
				FMLLog.warning("[guardian] the body of the Earth Guardian could not be read: %s", e);
			}
		}
		return model != null;
	}

	static float[] tint(EntityEarthGuardian boss){
		return learnt(boss, boss.isEnraged() ? GuardianDraw.EMBER : GuardianDraw.JADE);
	}

	/** The more it is used to an element, the more its light is the colour of that element. */
	private static float[] learnt(EntityEarthGuardian boss, float[] own){
		int level = boss.getLearntLevel();
		return level == 0 ? own : GuardianDraw.mix(own, GuardianDraw.rgb(boss.getLearnt().colour), 0.2D + 0.25D * level);
	}

	/** Where a fist was in the last frame, or null when it was not drawn. */
	static double[] hand(int id, boolean right){
		EntityEarthGuardian boss = EarthEffects.boss(id);
		double[] h = boss != null && boss.look instanceof Look ? ((Look)boss.look).hands : null;
		return h == null ? null : right ? new double[]{h[3], h[4], h[5]} : new double[]{h[0], h[1], h[2]};
	}

	/** What falls off it and flies out of it: sparks as a piece finds its place, dust under it as it walks, light out of its open core. */
	private static void shed(EntityEarthGuardian boss, double[][] at, double[][] bones, BossActions action, double tick, boolean open, float[] light, double x, double y, double z){
		Look look = (Look)boss.look;
		double cx = RenderManager.renderPosX, cy = RenderManager.renderPosY, cz = RenderManager.renderPosZ;
		double[] l = GuardianShapes.apply(bones[model.bone("handL")], 21, 15, 2), r = GuardianShapes.apply(bones[model.bone("handR")], -21, 15, 2);
		look.hands = new double[]{l[0] + cx, l[1] + cy, l[2] + cz, r[0] + cx, r[1] + cy, r[2] + cz};
		if (action == BossActions.RISING){
			for (int i = 0; i < at.length; i++){
				double when = snaps(i) + SNAP;
				if (look.gathered >= when || tick < when || tick > when + 4) continue;
				double[] p = {at[i][3] + cx, at[i][7] + cy, at[i][11] + cz};
				EarthEffects.add(new EarthScenes.Glint(p[0], p[1], p[2], 1.5D, light));
				for (int j = GuardianBits.many(5); j > 0; j--) GuardianBits.streak(p[0], p[1], p[2], GuardianBits.jitter(7), GuardianBits.jitter(6), GuardianBits.jitter(7), 0.35D, 0.06D, j % 2 == 0 ? GuardianDraw.GOLD : light);
			}
			look.gathered = tick;
		}
		if (look.thrown == boss.ticksExisted) return;
		look.thrown = boss.ticksExisted;
		double wx = x + cx, wy = y + cy, wz = z + cz, moved = Math.hypot(boss.posX - boss.prevPosX, boss.posZ - boss.prevPosZ);
		if (action == BossActions.IDLE && moved > 0.03D && boss.ticksExisted % 2 == 0){
			double px = wx + GuardianBits.jitter(0.7D), pz = wz + GuardianBits.jitter(0.7D), g = am2.bosses.earth.EarthShow.ground(boss.worldObj, px, wy, pz, 1, 3);
			GuardianRock.Look ground = GuardianRock.ground(boss.worldObj, px, g, pz);
			if (GuardianBits.many(1) > 0){
				GuardianBits.dust(px, g + 0.2D, pz, GuardianBits.jitter(1.2D), 0.6D, GuardianBits.jitter(1.2D), 0.7D, 0.55D, GuardianBits.dust(ground));
				GuardianBits.chip(boss.worldObj, ground, px, g + 0.2D, pz, GuardianBits.jitter(2), 3, GuardianBits.jitter(2), 0.8D, 0.08D);
			}
		}
		if (open) for (int i = GuardianBits.many(3); i > 0; i--) GuardianBits.streak(wx, wy + 3.2D, wz, GuardianBits.jitter(8), 1 + GuardianBits.jitter(5), GuardianBits.jitter(8), 0.45D, 0.05D, i == 1 ? GuardianDraw.WHITE : GuardianDraw.GOLD);
	}

	public static void render(EntityEarthGuardian boss, double x, double y, double z, float yaw, float partial){
		if (!ready()) return;
		// one shown in a book is not in the world and does nothing
		boolean real = boss.addedToChunk;
		double age = boss.ticksExisted + partial, tick = real ? boss.getTicksInCurrentAction() + partial : 0;
		BossActions action = real ? boss.getCurrentAction() : BossActions.IDLE;
		boolean dying = real && boss.getHealth() <= 0;
		double death = dying ? Math.max(0.0D, boss.getDyingTicks() - 1 + partial) : 0;
		if (dying && death >= EarthRules.DIE_BURST) return;
		double[] leap = action == BossActions.LEAPING && !dying ? EarthEffects.leaping(boss, tick) : null;
		if (leap != null){
			x = leap[0] - RenderManager.renderPosX;
			y = leap[1] - RenderManager.renderPosY;
			z = leap[2] - RenderManager.renderPosZ;
		}
		double turn = real ? boss.prevBodyYaw + net.minecraft.util.MathHelper.wrapAngleTo180_float(boss.bodyYaw - boss.prevBodyYaw) * partial : yaw;
		float[] pose = pose(boss, action, tick, dying, death, age, partial, real);
		double rage = rage(boss, action, tick, dying, death);
		float[] light = GuardianDraw.mix(GuardianDraw.JADE, GuardianDraw.EMBER, boss.isEnraged() ? action == BossActions.ENRAGING ? (tick - 12) / 20.0D : 1.0D : 0.0D);
		if (real) light = learnt(boss, light);
		if (dying) light = GuardianDraw.mix(light, GuardianDraw.GOLD, death / 60.0D);

		// ---- where everything is
		double shiver = action == BossActions.ENRAGING && tick < EarthRules.ENRAGE_BURST ? 0.05D * tick / 20.0D : action == BossActions.JUDGEMENT && tick < EarthRules.JUDGE_THROW ? 0.02D + 0.03D * tick / 90.0D : dying && death > 26 ? 0.04D : 0;
		double size = UNIT * (boss.isEnraged() ? 1.0D + 0.09D * (action == BossActions.ENRAGING ? GuardianShapes.overshoot((tick - EarthRules.ENRAGE_BURST) / 6.0D) : 1.0D) : 1.0D);
		double[] body = GuardianShapes.at(x + shake(shiver), y + (pose[EarthPose.Y] + 1.6D * Math.sin(age * 0.09D)) * UNIT + shake(shiver), z + shake(shiver));
		body = GuardianShapes.scaled(GuardianShapes.turned(body, 1, -turn), size);
		body = GuardianShapes.moved(GuardianShapes.turned(GuardianShapes.moved(body, 0, 40, 0), 0, pose[EarthPose.PITCH]), 0, -40, 0);
		double[][] turns = new double[model.bones.size()][];
		double breath = Math.sin(age * 0.09D + 0.8D);
		turns[model.bone("chest")] = new double[]{pose[EarthPose.CX] + breath * 1.2D, pose[EarthPose.CY], pose[EarthPose.CZ]};
		turns[model.bone("head")] = new double[]{pose[EarthPose.HX], pose[EarthPose.HY], 0};
		turns[model.bone("spine")] = new double[]{-pose[EarthPose.CX] * 0.7D, -pose[EarthPose.CY] * 0.6D, 0};
		turns[model.bone("orbit")] = new double[]{0, age * (boss.isEnraged() ? 9.0D : 4.0D), 0};
		turns[model.bone("armL")] = new double[]{pose[EarthPose.AL] + breath * 2.0D, pose[EarthPose.AL + 1], pose[EarthPose.AL + 2] + breath};
		turns[model.bone("armR")] = new double[]{pose[EarthPose.AR] + breath * 2.0D, pose[EarthPose.AR + 1], pose[EarthPose.AR + 2] - breath};
		turns[model.bone("foreL")] = new double[]{pose[EarthPose.FL], 0, 0};
		turns[model.bone("foreR")] = new double[]{pose[EarthPose.FR], 0, 0};
		double[][] bones = model.bones(body, turns);
		int count = model.boxes.size();
		double[][] at = new double[count][];
		for (int i = 0; i < count; i++){
			GuardianModel.Box box = model.boxes.get(i);
			at[i] = GuardianShapes.times(GuardianShapes.moved(bones[box.bone], box.x, box.y, box.z), box.turn);
			if (action == BossActions.RISING && !dying) at[i] = gathered(at[i], i, tick, x, y, z, boss.getEntityId());
			if (dying) at[i] = scattered(at[i], i, death, GuardianShapes.apply(bones[0], 0, 50, 0), size);
		}
		double[] plates = real ? plates(boss, at, age, dying, x, y, z) : null;
		boolean open = real && !dying && boss.isOpen();
		if (real) shed(boss, at, bones, action, tick, open, light, x, y, z);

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
			double flash = boss.hurtTime > 0 && !dying ? (boss.hurtTime - partial) / 10.0D : 0;
			if (real && !dying && (boss.isEnraged() || action == BossActions.JUDGEMENT)) aura(t, x, y, z, age, light, action == BossActions.ENRAGING ? GuardianShapes.clamp((tick - 30) / 8.0D) : 1.0D);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			Minecraft.getMinecraft().getTextureManager().bindTexture(BODY);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++){
				int m = model.boxes.get(i).material;
				if (m > GuardianModel.GOLD && m != GuardianModel.PLATE) continue;
				GuardianModel.sides(t, at[i], model.boxes.get(i), 0, true, 1, 1 - 0.35D * flash, 1 - 0.35D * flash, 1);
			}
			t.draw();
			// ink: the same boxes a little larger, only their far sides
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glCullFace(GL11.GL_FRONT);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++) GuardianModel.sides(t, at[i], model.boxes.get(i), 0.42D, false, 0.06D + 0.5D * light[0] * rage * rage * 0.5D, 0.04D + 0.5D * light[1] * rage * rage * 0.4D, 0.06D, 1);
			t.draw();
			GL11.glCullFace(GL11.GL_BACK);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			// from here on it shines by itself
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			Minecraft.getMinecraft().getTextureManager().bindTexture(BODY);
			double beat = 0.86D + 0.14D * Math.sin(age * (0.18D + 0.25D * rage));
			t.startDrawingQuads();
			for (int i = 0; i < count; i++){
				GuardianModel.Box box = model.boxes.get(i);
				if (box.material < GuardianModel.CRYSTAL || box.material == GuardianModel.PLATE) continue;
				float[] c = box.material == GuardianModel.CORE ? GuardianDraw.mix(GuardianDraw.GOLD, light, 0.35D * rage) : light;
				double white = box.material == GuardianModel.EYE ? 0.55D : box.material == GuardianModel.CORE ? 0.35D : 0.12D, k = box.material == GuardianModel.EYE ? eyes(action, tick, dying, death) : beat;
				GuardianModel.sides(t, at[i], box, 0, box.material == GuardianModel.CRYSTAL, k * (c[0] + (1 - c[0]) * white), k * (c[1] + (1 - c[1]) * white), k * (c[2] + (1 - c[2]) * white), 1);
			}
			t.draw();
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glDepthMask(false);
			GuardianDraw.additive();
			double lit = action == BossActions.RISING ? GuardianShapes.clamp((tick - LAST) / 12.0D) : 1.0D;
			marks(t, RUNES, at, light, lit * (0.75D + 0.25D * beat), 0.03D);
			if (rage > 0.02D) marks(t, CRACKS, at, light, Math.min(1.0D, rage) * beat, 0.05D);
			if (plates != null) for (int p = 0; p < plates.length; p++) if (plates[p] > 0) cracked(t, at, p, plates[p] * (0.75D + 0.25D * beat));
			if (flash > 0) marks(t, CRACKS, at, GuardianDraw.WHITE, flash * 0.8D, 0.06D);
			halos(t, at, light, rage, open ? 2.0D + 0.35D * Math.sin(age * 0.45D) : 1.0D, beat, action, tick, dying, death, size);
			if (action == BossActions.THROWING_ROCK && !dying) held(boss, t, bones, tick, size);
			if (action == BossActions.LEAPING && !dying) gauntlet(boss, t, bones, tick);
			if (action == BossActions.STRIKE && !dying) swings(t, x, y + size * 34.0D, z, turn, tick, light);
		} finally {
			GL11.glPopAttrib();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
			GL11.glColor4f(1, 1, 1, 1);
			RenderHelper.enableStandardItemLighting();
		}
	}

	private static double shake(double most){
		return most == 0 ? 0 : GuardianBits.jitter(most);
	}

	private static double eyes(BossActions action, double tick, boolean dying, double death){
		if (dying) return death < 4 ? 1.0D : Math.max(0.12D, 1.0D - death / 26.0D);
		if (action == BossActions.RISING) return tick < 72 ? 0.10D : 1.0D;
		if (action == BossActions.STAGGERED) return ((int)tick & 3) < 2 ? 0.25D : 0.6D;
		return 1.0D;
	}

	/** How far its cracks are open: 0 whole, 1 all alight. */
	private static double rage(EntityEarthGuardian boss, BossActions action, double tick, boolean dying, double death){
		if (dying) return 0.3D + 1.1D * GuardianShapes.clamp(death / 80.0D);
		if (action == BossActions.ENRAGING) return tick < 30 ? 0.9D * tick / 30.0D : 1.4D - 0.5D * GuardianShapes.clamp((tick - 36) / 20.0D);
		double wounds = boss.isEnraged() ? 0.85D : 0.45D * (1.0D - boss.getHealth() / Math.max(1.0F, boss.getMaxHealth()));
		if (action == BossActions.JUDGEMENT) wounds += 0.5D * GuardianShapes.clamp(tick / 80.0D);
		return wounds;
	}

	private static float[] pose(EntityEarthGuardian boss, BossActions action, double tick, boolean dying, double death, double age, float partial, boolean real){
		float[] wanted = dying ? EarthPose.dying(death) : EarthPose.of(action, tick);
		if (!real) return wanted;
		if (!dying && action == BossActions.IDLE){
			// walking: it sways and its arms swing
			double pace = Math.min(1.0D, (boss.prevLimbSwingAmount + (boss.limbSwingAmount - boss.prevLimbSwingAmount) * partial) * 2.0D), swing = Math.sin((boss.limbSwing - boss.limbSwingAmount * (1 - partial)) * 0.45D) * pace;
			wanted[EarthPose.CX] += 10 * pace;
			wanted[EarthPose.CY] += 9 * swing;
			wanted[EarthPose.CZ] += 4 * swing;
			wanted[EarthPose.AL] -= 24 * swing;
			wanted[EarthPose.AR] += 24 * swing;
			float head = net.minecraft.util.MathHelper.wrapAngleTo180_float(boss.rotationYawHead - boss.bodyYaw);
			wanted[EarthPose.HY] = -Math.max(-50, Math.min(50, head)) - wanted[EarthPose.CY];
			wanted[EarthPose.HX] += Math.max(-30, Math.min(30, boss.rotationPitch)) - 10 * (float)pace;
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
		look.now = t >= 1 ? wanted : EarthPose.mix(look.from, wanted, GuardianShapes.smooth(t));
		return look.now;
	}

	/**
	 * Hides the plates it has lost, throws the ones it loses now and brings them back when they grow again. How cracked
	 * each one is comes back.
	 */
	private static double[] plates(EntityEarthGuardian boss, double[][] at, double age, boolean dying, double x, double y, double z){
		Look look = (Look)boss.look;
		int left = dying ? 0 : (int)Math.ceil(boss.getPlates());
		if (left > look.plates) look.back = age;
		if (left < look.plates){
			double[] cam = {RenderManager.renderPosX, RenderManager.renderPosY, RenderManager.renderPosZ};
			RitualScenes.Torn torn = new RitualScenes.Torn(boss.worldObj, x + cam[0], y + cam[1] + 1, z + cam[2]);
			for (int i = 0; i < at.length; i++){
				GuardianModel.Box box = model.boxes.get(i);
				if (box.plate < EarthRules.PLATES - look.plates || box.plate >= EarthRules.PLATES - left) continue;
				double[] m = at[i].clone();
				for (int k = 0; k < 3; k++) m[k * 4 + 3] += cam[k];
				torn.piece(boss.worldObj, m, box.hx, box.hy, box.hz);
			}
			EarthEffects.add(torn);
		}
		look.plates = left;
		double[] cracks = new double[EarthRules.PLATES];
		if (left > 0) cracks[EarthRules.PLATES - left] = left - boss.getPlates();
		for (int i = 0; i < at.length; i++){
			int plate = model.boxes.get(i).plate;
			if (plate < 0) continue;
			double k = GuardianShapes.easeIn((age - look.back - plate * 2.0D) / 9.0D);
			if (plate < EarthRules.PLATES - left || k <= 0) at[i] = GuardianShapes.scaled(at[i], 0);
			else if (k < 1){
				// out of the ground around it and into its place
				double a = GuardianShapes.hash(21, i, 0) * Math.PI * 2;
				double[] m = GuardianShapes.turned(at[i], 1, (1 - k) * 260);
				m[3] = GuardianShapes.lerp(x + Math.cos(a) * 3.2D, at[i][3], k);
				m[7] = GuardianShapes.lerp(y + 0.4D, at[i][7], k);
				m[11] = GuardianShapes.lerp(z + Math.sin(a) * 3.2D, at[i][11], k);
				at[i] = m;
			}
		}
		return cracks;
	}

	// ---------------------------------------------------------------- coming together and coming apart

	/** When a piece finds its place, in ticks since it began to appear. */
	private static double snaps(int i){
		return FIRST + (LAST - FIRST) * order[i];
	}

	/** The piece breaks out of the ground, floats around, and shoots into its place. */
	private static double[] gathered(double[] place, int i, double tick, double x, double y, double z, int seed){
		double k = GuardianShapes.easeIn((tick - snaps(i)) / SNAP);
		if (k >= 1) return place;
		double a = GuardianShapes.hash(seed, i, 1) * Math.PI * 2 + 0.012D * tick * (1 + GuardianShapes.hash(seed, i, 2)), r = i == 0 ? 0 : 2.6D + 3.4D * GuardianShapes.hash(seed, i, 3);
		double up = i == 0 ? 3.0D : 0.8D + 4.2D * GuardianShapes.hash(seed, i, 4), start = i == 0 ? OUT : OUT + 16.0D * GuardianShapes.hash(seed, i, 5);
		double risen = GuardianShapes.easeOut((tick - start) / 16.0D);
		if (tick < start) return GuardianShapes.scaled(place, 0);
		double[] out = place.clone();
		double spin = (1 - k) * (tick * (3.0D + 5.0D * GuardianShapes.hash(seed, i, 6)) + 200);
		out[3] = out[7] = out[11] = 0;
		out = GuardianShapes.times(GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(0, 0, 0), 1, spin), 0, spin * 0.6D), out);
		out[3] = GuardianShapes.lerp(x + Math.cos(a) * r, place[3], k);
		out[7] = GuardianShapes.lerp(y - 0.8D + (up + 0.8D) * risen + 0.10D * Math.sin(tick * 0.12D + i), place[7], k);
		out[11] = GuardianShapes.lerp(z + Math.sin(a) * r, place[11], k);
		return out;
	}

	/** Dying: the stones come loose and float up, slower and slower, and then all of them are drawn into the core. */
	private static double[] scattered(double[] place, int i, double death, double[] core, double size){
		double loose = GuardianShapes.easeOut((death - 30 - 22 * GuardianShapes.hash(3, i, 0)) / 46.0D), back = GuardianShapes.easeIn((death - 86) / (EarthRules.DIE_BURST - 87.0D));
		if (loose <= 0) return place;
		double[] out = place.clone(), away = GuardianShapes.unit(new double[]{place[3] - core[0] + 0.01D, (place[7] - core[1]) * 0.6D + 0.5D, place[11] - core[2]});
		double far = (i == 0 ? 0 : 1.1D + 2.3D * GuardianShapes.hash(3, i, 1)) * loose, spin = loose * (GuardianShapes.hash(3, i, 2) - 0.5D) * 220;
		out[3] = out[7] = out[11] = 0;
		out = GuardianShapes.scaled(GuardianShapes.times(GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(0, 0, 0), 1, spin), 2, spin * 0.7D), out), 1 - 0.7D * back);
		out[3] = GuardianShapes.lerp(place[3] + away[0] * far, core[0], back);
		out[7] = GuardianShapes.lerp(place[7] + away[1] * far, core[1], back);
		out[11] = GuardianShapes.lerp(place[11] + away[2] * far, core[2], back);
		return out;
	}

	// ---------------------------------------------------------------- light

	private static void marks(Tessellator t, ResourceLocation texture, double[][] at, float[] tint, double alpha, double grow){
		Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
		t.startDrawingQuads();
		for (int i = 0; i < at.length; i++)
			if (model.boxes.get(i).material == GuardianModel.STONE || texture == RUNES && model.boxes.get(i).material == GuardianModel.PLATE) GuardianModel.sides(t, at[i], model.boxes.get(i), grow, false, tint[0] * 0.85D + 0.15D, tint[1] * 0.85D + 0.15D, tint[2] * 0.85D + 0.15D, alpha);
		t.draw();
	}

	/** One plate about to go: light through its cracks. */
	private static void cracked(Tessellator t, double[][] at, int plate, double alpha){
		Minecraft.getMinecraft().getTextureManager().bindTexture(CRACKS);
		t.startDrawingQuads();
		for (int i = 0; i < at.length; i++) if (model.boxes.get(i).plate == plate) GuardianModel.sides(t, at[i], model.boxes.get(i), 0.05D, false, 1, 0.95D, 0.8D, alpha);
		t.draw();
	}

	/** A soft star over the core and the eyes. */
	private static void halos(Tessellator t, double[][] at, float[] light, double rage, double open, double beat, BossActions action, double tick, boolean dying, double death, double size){
		double[][] view = GuardianDraw.view();
		Minecraft.getMinecraft().getTextureManager().bindTexture(GuardianDraw.STAR);
		t.startDrawingQuads();
		for (int i = 0; i < at.length; i++){
			int m = model.boxes.get(i).material;
			if (m != GuardianModel.CORE && m != GuardianModel.EYE) continue;
			double[] p = at[i], n = GuardianShapes.unit(new double[]{-p[3], -p[7], -p[11]});
			double s, a;
			if (m == GuardianModel.CORE){
				s = (0.9D + 0.7D * rage) * beat * open;
				if (action == BossActions.RISING) s *= 0.6D + 1.4D * GuardianShapes.clamp((tick - OUT) / 20.0D) * (1.0D - 0.5D * GuardianShapes.clamp((tick - LAST) / 10.0D));
				if (dying) s += 4.5D * GuardianShapes.easeIn((death - 40) / 58.0D);
				a = 0.75D;
				GuardianDraw.colour(t, GuardianDraw.mix(GuardianDraw.GOLD, light, 0.4D), open > 1 ? 0.5D : 0.25D, a);
			}else{
				double on = eyes(action, tick, dying, death);
				if (on < 0.3D) continue;
				// the glint of the eyes as it wakes
				s = 0.55D + (action == BossActions.RISING ? 2.6D * Math.max(0, 1 - Math.abs(tick - 74) / 4.0D) : 0) + (action == BossActions.JUDGEMENT ? 0.35D : 0);
				GuardianDraw.colour(t, light, 0.35D, 0.8D * on);
			}
			double off = m == GuardianModel.CORE ? 0.25D : 0.08D;
			GuardianDraw.sprite(t, view, p[3] + n[0] * off, p[7] + n[1] * off, p[11] + n[2] * off, s * size * 16.0D, 0);
		}
		t.draw();
	}

	/** Flames behind it, drawn twelve times a second like an animation and not every frame. */
	private static void aura(Tessellator t, double x, double y, double z, double age, float[] light, double strength){
		if (strength <= 0 || AMCore.config.NoGFX()) return;
		double[][] view = GuardianDraw.view();
		double[] right = view[0], up = {0, 1, 0};
		long frame = (long)Math.floor(GuardianDraw.now() * 12.0D);
		double away = Math.sqrt(x * x + z * z), bx = away < 0.1D ? 0 : x / away * 0.9D, bz = away < 0.1D ? 0 : z / away * 0.9D;
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glDepthMask(false);
		OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
		// painted over the sky, not added to it: flames added to a blue sky turn pink
		GuardianDraw.normal();
		int n = AMCore.config.LowGFX() ? 13 : 27;
		for (int layer = 0; layer < 2; layer++){
			t.startDrawingQuads();
			for (int i = 0; i < n; i++){
				double k = i / (n - 1.0D) * 2 - 1, r1 = GuardianShapes.hash(frame, i, layer), r2 = GuardianShapes.hash(frame / 2, i, layer + 5);
				double side = k * 2.05D, foot = 0.5D + 3.1D * Math.sqrt(Math.max(0, 1 - k * k)) * GuardianShapes.hash(9, i, 1);
				double tall = (1.5D + 1.9D * r1) * (1.15D - 0.45D * Math.abs(k)) * (layer == 0 ? 1.0D : 0.62D) * strength;
				GuardianDraw.colour(t, layer == 0 ? light : GuardianDraw.GOLD, layer * 0.25D, (layer == 0 ? 0.62D : 0.80D) * strength);
				double[] f = {x + bx + right[0] * side, y + foot, z + bz + right[2] * side};
				GuardianDraw.flame(t, f, right, up, layer == 0 ? 0.52D : 0.30D, tall, (r2 - 0.5D) * 1.2D + k * 0.7D);
			}
			t.draw();
		}
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glDepthMask(true);
		GL11.glEnable(GL11.GL_ALPHA_TEST);
		GL11.glEnable(GL11.GL_CULL_FACE);
		int c = Minecraft.getMinecraft().theWorld.getLightBrightnessForSkyBlocks(net.minecraft.util.MathHelper.floor_double(x + RenderManager.renderPosX), net.minecraft.util.MathHelper.floor_double(y + RenderManager.renderPosY + 1), net.minecraft.util.MathHelper.floor_double(z + RenderManager.renderPosZ), 0);
		OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, Math.max(LEAST, c % 65536), c / 65536);
	}

	/** The boulder between its hands before it is thrown. */
	private static void held(EntityEarthGuardian boss, Tessellator t, double[][] bones, double tick, double size){
		double grown = GuardianShapes.overshoot((tick - 6) / 5.0D);
		if (tick < 6 || tick >= EarthRules.ROCK_THROW || grown <= 0) return;
		double[] l = GuardianShapes.apply(bones[model.bone("handL")], 14, 10, 4), r = GuardianShapes.apply(bones[model.bone("handR")], -14, 10, 4);
		double[] m = GuardianShapes.scaled(GuardianShapes.at((l[0] + r[0]) / 2, (l[1] + r[1]) / 2, (l[2] + r[2]) / 2), grown);
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glDepthMask(true);
		Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
		t.startDrawingQuads();
		GuardianRock.boulder(t, GuardianShapes.turned(m, 1, tick * 4), 0.95D, 1.0D, boss.getEntityId(), EarthScenes.rock(boss.worldObj, boss.posX, boss.posY + 3, boss.posZ, 1));
		t.draw();
		GuardianRock.ink(t, 0.035D);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glDepthMask(false);
	}

	/** While it hangs in the air, stones fly from all around onto the fist it will come down with. */
	private static void gauntlet(EntityEarthGuardian boss, Tessellator t, double[][] bones, double tick){
		if (tick < 15 || tick > EarthRules.LEAP_LAND) return;
		double[] h = GuardianShapes.apply(bones[model.bone("handR")], -21, 15, 2);
		GuardianRock.Look[] looks = {EarthScenes.rock(boss.worldObj, boss.posX, boss.posY + 3, boss.posZ, 1), EarthScenes.rock(boss.worldObj, boss.posX, boss.posY + 3, boss.posZ, 0), EarthScenes.molten()};
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glDepthMask(true);
		Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
		t.startDrawingQuads();
		int n = 22, seed = boss.getEntityId();
		for (int i = 0; i < n; i++){
			double k = GuardianShapes.easeIn((tick - 15 - i * 0.6D) / 6.5D), up = 1 - 2 * (i + 0.5D) / n, round = Math.sqrt(1 - up * up), a = i * 2.399963D;
			if (k <= 0) continue;
			double r = GuardianShapes.lerp(6.0D + 3 * GuardianShapes.hash(seed, i, 41), 1.05D, k), s = (0.36D + 0.24D * GuardianShapes.hash(seed, i, 42)) * (0.4D + 0.6D * k);
			double[] m = GuardianShapes.at(h[0] + Math.cos(a) * round * r, h[1] + up * r - (1 - k) * 2, h[2] + Math.sin(a) * round * r);
			m = GuardianShapes.turned(GuardianShapes.turned(m, 1, GuardianShapes.hash(seed, i, 43) * 90 + (1 - k) * 300), 0, GuardianShapes.hash(seed, i, 44) * 90);
			GuardianRock.cube(t, m, s, s, s, looks[i % 5 == 2 ? 2 : i % 2], true);
		}
		t.draw();
		GuardianRock.ink(t, 0.035D);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glDepthMask(false);
	}

	/** The path of the fists, a crescent of light in front of it. */
	private static void swings(Tessellator t, double x, double y, double z, double yaw, double tick, float[] light){
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glShadeModel(GL11.GL_SMOOTH);
		GuardianDraw.additive();
		for (int punch = 0; punch < 2; punch++){
			double k = (tick - (punch == 0 ? EarthRules.PUNCH_ONE : EarthRules.PUNCH_TWO) + 2.2D) / 7.0D;
			if (k <= 0 || k >= 1) continue;
			double head = GuardianShapes.easeOut(k / 0.5D), tail = GuardianShapes.easeOut((k - 0.25D) / 0.75D), dir = punch == 0 ? 1 : -1;
			for (int layer = 0; layer < 2; layer++){
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				int n = 24;
				for (int i = 0; i <= n; i++){
					double p = i / (double)n, a = Math.toRadians(yaw + 90) + dir * Math.toRadians(-105 + 200 * GuardianShapes.lerp(tail, head, p)), half = (layer == 0 ? 0.85D : 0.32D) * Math.sin(Math.PI * Math.min(1, p * 0.62D + 0.02D)) * (1 - k * 0.6D);
					double out = 3.9D, c = Math.cos(a), s = Math.sin(a), h = y - 0.2D + dir * 0.9D * (p - 0.6D);
					GuardianDraw.colour(t, light, layer == 0 ? 0.1D : 0.85D, (layer == 0 ? 0.6D : 0.95D) * p * (1 - k));
					t.addVertex(x + c * out, h + half * 0.8D, z + s * out);
					t.addVertex(x + c * (out - half * 1.9D), h - half * 0.7D, z + s * (out - half * 1.9D));
				}
				t.draw();
			}
		}
	}
}

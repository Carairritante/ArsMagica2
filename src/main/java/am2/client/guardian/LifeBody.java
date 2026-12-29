package am2.client.guardian;

import am2.AMCore;
import am2.bosses.BossActions;
import am2.bosses.EntityLifeGuardian;
import am2.bosses.life.LifeRules;
import cpw.mods.fml.common.FMLLog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * Draws the Life Guardian: the golden seed it has always been, with its hand of marble and its four green seals, now with
 * an eye inside and wings of light. The marble and the gold are the old texture; everything else is drawn here.
 */
public final class LifeBody {
	private static final ResourceLocation SKIN = new ResourceLocation("arsmagica2", "textures/mobs/bosses/life_guardian.png");
	private static final double UNIT = 1.0D / 16.0D, BLEND = 5.0D;
	private static final int LEAST = 12 << 4;
	private static final float[] WHITE = {1.0F, 0.99F, 0.95F}, EMERALD = {0.25F, 0.95F, 0.42F};

	private static GuardianModel model;
	private static boolean broken;

	private static final class Look {
		BossActions action;
		float[] from, now;
		double at;
		boolean dying;
	}

	private LifeBody(){}

	private static boolean ready(){
		if (model == null && !broken){
			try {
				model = GuardianModel.load(new ResourceLocation("arsmagica2", "models/guardian/life.txt"));
			} catch (Exception e){
				broken = true;
				FMLLog.warning("[guardian] the body of the Life Guardian could not be read: %s", e);
			}
		}
		return model != null;
	}

	static float[] tint(EntityLifeGuardian boss){
		return boss != null && boss.isEnraged() ? LifeDraw.ROSE : LifeDraw.GOLD;
	}

	/** How far it has come out of its rest in this beat of its heart, 0..1. */
	static double pulse(double age, boolean enraged){
		double k = age / (enraged ? 18.0D : 28.0D) % 1.0D;
		return Math.max(Math.exp(-Math.pow((k - 0.08D) / 0.05D, 2)), 0.7D * Math.exp(-Math.pow((k - 0.28D) / 0.06D, 2)));
	}

	public static void render(EntityLifeGuardian boss, double x, double y, double z, float yaw, float partial){
		if (!ready()) return;
		boolean real = boss.addedToChunk;
		double age = boss.ticksExisted + partial, tick = real ? boss.getTicksInCurrentAction() + partial : 0;
		BossActions action = real ? boss.getCurrentAction() : BossActions.IDLE;
		boolean dying = real && boss.getHealth() <= 0;
		double death = dying ? Math.max(0.0D, boss.getDyingTicks() - 1 + partial) : 0;
		if (dying && death >= LifeRules.DIE_BURST) return;
		if (real) LifeScenes.threads(boss);
		if (real && !dying && action == BossActions.STAGGERED) LifeScenes.open(boss);
		double turn = real ? boss.prevBodyYaw + MathHelper.wrapAngleTo180_float(boss.bodyYaw - boss.prevBodyYaw) * partial : yaw;
		float[] pose = pose(boss, action, tick, dying, death, age, real);
		boolean enraged = boss.isEnraged();
		float[] light = GuardianDraw.mix(LifeDraw.GOLD, LifeDraw.ROSE, enraged ? action == BossActions.ENRAGING ? (tick - 10) / 26.0D : 1.0D : 0.0D);
		if (dying) light = GuardianDraw.mix(light, LifeDraw.PALE, death / 60.0D);
		double beat = dying ? Math.max(0, 1 - death / 50.0D) * pulse(age * (1 - death / 120.0D), false) : pulse(age, enraged);
		double rising = action == BossActions.RISING && !dying ? tick : 999;

		// ---- where everything is
		double shiver = action == BossActions.ENRAGING && tick < LifeRules.ENRAGE_BURST ? 0.05D * tick / 40.0D : dying && death > 12 && death < LifeRules.DIE_FALL ? 0.03D : 0;
		double float_ = dying || action == BossActions.STAGGERED ? 0 : 2.4D * Math.sin(age * 0.07D);
		double[] body = GuardianShapes.at(x + shake(shiver), y + (pose[LifePose.Y] + float_) * UNIT + shake(shiver), z + shake(shiver));
		body = GuardianShapes.scaled(GuardianShapes.turned(body, 1, -turn), UNIT);
		body = GuardianShapes.moved(GuardianShapes.turned(GuardianShapes.moved(body, 0, 40, 0), 0, pose[LifePose.PITCH]), 0, -40, 0);
		double[][] bones = model.bones(body, turns(pose, age, beat, enraged));
		int count = model.boxes.size();
		double[][] at = new double[count][];
		int cage = model.bone("cage"), heart = model.bone("heart");
		for (int i = 0; i < count; i++){
			GuardianModel.Box box = model.boxes.get(i);
			at[i] = GuardianShapes.times(GuardianShapes.moved(bones[box.bone], box.x, box.y, box.z), box.turn);
			if (box.bone == heart) at[i] = GuardianShapes.scaled(at[i], 1.0D + 0.22D * beat);
			else if (rising < 90){
				// the seed comes down whole; the marble comes from the four sides and takes hold of it
				double k = box.bone < cage ? GuardianShapes.overshoot((rising - 14) / 16.0D) : GuardianShapes.easeOut((rising - 54 - 14 * GuardianShapes.hash(3, i, 1)) / 14.0D);
				at[i] = arriving(at[i], k, box.bone >= cage, x, z, i);
			}else if (dying) at[i] = leaving(at[i], i, death, box.y);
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
			GL11.glShadeModel(GL11.GL_SMOOTH);
			GL11.glCullFace(GL11.GL_BACK);
			GL11.glEnable(GL11.GL_CULL_FACE);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, Math.max(LEAST, bx), by);
			double flash = boss.hurtTime > 0 && !dying ? (boss.hurtTime - partial) / 10.0D : 0;
			double shown = dying ? 1 - GuardianShapes.smooth((death - LifeRules.DIE_FALL - 6) / 14.0D) : rising < 100 ? 0 : 1;
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			Minecraft.getMinecraft().getTextureManager().bindTexture(SKIN);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++) if (model.boxes.get(i).material <= GuardianModel.GOLD) GuardianModel.sides(t, at[i], model.boxes.get(i), 0, true, 1, 1 - 0.35D * flash, 1 - 0.35D * flash, 1);
			t.draw();
			// the old gold was dark: the same picture again, as light
			GL11.glEnable(GL11.GL_BLEND);
			GuardianDraw.additive();
			GL11.glDepthMask(false);
			GL11.glDepthFunc(GL11.GL_LEQUAL);
			double warm = 1.0D + 0.25D * beat + 0.4D * flash;
			t.startDrawingQuads();
			for (int i = 0; i < count; i++) {
				int material = model.boxes.get(i).material;
				if (material == GuardianModel.STONE) GuardianModel.sides(t, at[i], model.boxes.get(i), 0, true, light[0] * warm * 1.15D, light[1] * warm * 0.78D, 0.4D * warm, 1);
				else if (material == GuardianModel.GOLD) GuardianModel.sides(t, at[i], model.boxes.get(i), 0, true, 0.45D, 0.42D, 0.36D, 1);
			}
			t.draw();
			GL11.glDepthMask(true);
			GL11.glDisable(GL11.GL_BLEND);
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glCullFace(GL11.GL_FRONT);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++) if (model.boxes.get(i).material < GuardianModel.CORE) GuardianModel.sides(t, at[i], model.boxes.get(i), 0.42D, false, LifeDraw.INK[0], LifeDraw.INK[1], LifeDraw.INK[2], 1);
			t.draw();
			GL11.glCullFace(GL11.GL_BACK);
			// from here on it shines by itself
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++){
				GuardianModel.Box box = model.boxes.get(i);
				if (box.material == GuardianModel.CRYSTAL) GuardianModel.sides(t, at[i], box, 0, true, EMERALD[0], EMERALD[1], EMERALD[2], 1);
				else if (box.material == GuardianModel.CORE){
					double w = 0.45D + 0.4D * beat;
					GuardianModel.sides(t, at[i], box, 0, true, light[0] + (1 - light[0]) * w, light[1] + (1 - light[1]) * w, light[2] + (1 - light[2]) * w, 1);
				}
			}
			t.draw();
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			if (shown > 0.02D) wings(t, body, pose, light, age, enraged, action, shown, action == BossActions.ENRAGING ? GuardianShapes.clamp((tick - LifeRules.ENRAGE_BURST + 2) / 6.0D) : 1);
			double[] m = GuardianShapes.apply(bones[heart], 0, 40, 0);
			double seen = pose[LifePose.EYE] * GuardianShapes.clamp((pose[LifePose.OPEN] - 4) / 14.0D);
			if (seen > 0.02D && !dying){
				double[][] view = GuardianDraw.view();
				double[] n = GuardianShapes.unit(new double[]{-m[0], -m[1], -m[2]});
				boolean blink = action == BossActions.IDLE && age % 90 < 4;
				t.startDrawingQuads();
				LifeDraw.eye(t, view, new double[]{m[0] + n[0] * 0.72D, m[1] + n[1] * 0.72D, m[2] + n[2] * 0.72D}, 0.46D, blink ? 0.12D : seen, enraged ? LifeDraw.ROSE : EMERALD);
				t.draw();
			}
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glDepthMask(false);
			GuardianDraw.additive();
			if (shown > 0.02D) seals(t, boss, body, age, action, shown, death, dying, real);
			halo(t, body, light, age, beat, shown * (rising < 900 ? GuardianShapes.clamp((rising - 100) / 10.0D) : 1), enraged, action);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			Minecraft.getMinecraft().getTextureManager().bindTexture(GuardianDraw.STAR);
			t.startDrawingQuads();
			GuardianDraw.colour(t, light, 0.35D, dying && death > 80 ? 1 - (death - 80) / 40.0D : 0.8D);
			GuardianDraw.sprite(t, GuardianDraw.view(), m[0], m[1], m[2], 1.5D + 0.7D * beat + pose[LifePose.OPEN] * 0.012D + (rising < 100 ? 1.2D : 0), age * 0.02D);
			t.draw();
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

	// ---------------------------------------------------------------- how it moves

	private static double[][] turns(float[] pose, double age, double beat, boolean enraged){
		double[][] r = new double[model.bones.size()][];
		double open = pose[LifePose.OPEN] + 3.0D * beat, grip = pose[LifePose.GRIP] + 2.0D * beat;
		r[model.bone("seed")] = new double[]{0, 0, 2.0D * Math.sin(age * 0.05D)};
		r[model.bone("heart")] = new double[]{0, age * 3, 0};
		// as it always did, it turns around the seed; the seed itself looks at whoever fights it
		r[model.bone("cage")] = new double[]{0, 45 + age * (enraged ? 1.6D : 0.9D), 0};
		for (int i = 0; i < 4; i++){
			// the two in front part to the sides, so that the eye looks out between them
			double a = i == 0 ? 74 : i == 1 ? 135 : i == 2 ? 225 : 286;
			r[model.bone("petal" + i)] = new double[]{i == 0 || i == 3 ? open + Math.min(16, open) : open, a, 0};
			r[model.bone("leaf" + i)] = new double[]{0, -a, 0};
			r[model.bone("finger" + i)] = new double[]{grip * 0.7D, i * 90, 0};
			r[model.bone("hold" + i)] = new double[]{0, -i * 90, 0};
			// closed, the nails meet over it; at rest they lean out, as they did
			r[model.bone("nail" + i)] = new double[]{grip < 0 ? 22 + grip * 6 : 22 - grip * 0.4D, i * 90, 0};
			r[model.bone("tip" + i)] = new double[]{0, -i * 90, 0};
		}
		return r;
	}

	private static float[] pose(EntityLifeGuardian boss, BossActions action, double tick, boolean dying, double death, double age, boolean real){
		float[] wanted = dying ? LifePose.dying(death) : LifePose.of(action, tick);
		if (!real) return wanted;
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
		look.now = t >= 1 ? wanted : LifePose.mix(look.from, wanted, GuardianShapes.smooth(t));
		return look.now;
	}

	// ---------------------------------------------------------------- coming and going

	private static double[] arriving(double[] place, double k, boolean marble, double x, double z, int i){
		if (k <= 0) return GuardianShapes.scaled(place, 0);
		if (k >= 1 && marble) return place;
		double[] out = GuardianShapes.scaled(place, marble ? 1 : k);
		if (marble){
			double[] d = GuardianShapes.unit(new double[]{place[3] - x, 0.05D, place[11] - z});
			double far = 7 * (1 - k);
			out[3] += d[0] * far;
			out[7] += far * 0.5D;
			out[11] += d[2] * far;
		}
		return out;
	}

	/** Dead: it crumbles into light from the top down, while the tree grows out of it. */
	private static double[] leaving(double[] place, int i, double death, double high){
		double k = (death - LifeRules.DIE_FALL - 22 - 26 * (1 - GuardianShapes.clamp(high / 64.0D)) - 6 * GuardianShapes.hash(5, i, 1)) / 12.0D;
		if (k <= 0) return place;
		if (k >= 1) return GuardianShapes.scaled(place, 0);
		double[] out = GuardianShapes.scaled(place, 1 - GuardianShapes.easeIn(k));
		out[7] += 1.2D * k * k;
		return out;
	}

	// ---------------------------------------------------------------- its wings

	/** Two wings, and six once it has flowered. Each is an arm of two bones with long feathers and, over them, short ones. */
	private static void wings(Tessellator t, double[] body, float[] pose, float[] light, double age, boolean enraged, BossActions action, double shown, double grown){
		int pairs = enraged && grown > 0.02D ? 3 : 1;
		float[] tip = GuardianDraw.mix(WHITE, light, 0.92D);
		GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
		for (int layer = 0; layer < 2; layer++){
			// ink first, a little larger and a little further
			GL11.glPolygonOffset(layer == 0 ? 2.0F : 0.0F, layer == 0 ? 4.0F : 0.0F);
			t.startDrawingQuads();
			for (int p = 0; p < pairs; p++) for (int s = -1; s <= 1; s += 2) wing(t, body, pose, age, p, s, layer == 0, WHITE, tip, shown * (p == 0 ? 1 : grown));
			t.draw();
		}
		GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
	}

	private static void wing(Tessellator t, double[] body, float[] pose, double age, int pair, int s, boolean ink, float[] from, float[] to, double size){
		double spread = pose[LifePose.SPREAD],
			// folded, they draw in, or they would hang through the ground
			big = (pair == 0 ? 1.0D : pair == 1 ? 0.84D : 0.72D) * size * GuardianShapes.lerp(0.55D, 1, GuardianShapes.clamp(spread / 0.45D)), flap = 7.0D * Math.sin(age * 0.11D - pair * 0.7D) * (0.4D + 0.6D * spread);
		double lift = pose[LifePose.LIFT] + (pair == 1 ? 34 : pair == 2 ? -30 : 0) * (0.3D + 0.7D * spread) + flap, back = Math.toRadians(pose[LifePose.SWEEP] + (pair == 1 ? 10 : pair == 2 ? -4 : 0) + 4 * Math.sin(age * 0.11D - 1.2D));
		double[] shoulder = {s * 8, 44 + (pair == 1 ? 7 : pair == 2 ? -8 : 0), -12 - pair}, right = {s * Math.cos(back), 0, -Math.sin(back)}, normal = {s * Math.sin(back), 0, Math.cos(back)};
		double a1 = Math.toRadians(lift + GuardianShapes.lerp(-52, 40, spread)), a2 = Math.toRadians(lift + flap + GuardianShapes.lerp(-78, 6, spread)), l1 = 17 * big, l2 = 30 * big;
		double ex = Math.cos(a1) * l1, ey = Math.sin(a1) * l1, wx = ex + Math.cos(a2) * l2, wy = ey + Math.sin(a2) * l2;
		boolean few = AMCore.config.LowGFX();
		for (int row = 0; row < 2; row++){
			int n = row == 0 ? few ? 8 : 13 : few ? 5 : 9;
			for (int i = 0; i < n; i++){
				double u = i / (n - 1.0D), px, py;
				if (u < 0.32D){
					px = ex * u / 0.32D;
					py = ey * u / 0.32D;
				}else {
					px = GuardianShapes.lerp(ex, wx, (u - 0.32D) / 0.68D);
					py = GuardianShapes.lerp(ey, wy, (u - 0.32D) / 0.68D);
				}
				double way = Math.toRadians(GuardianShapes.lerp(-98, GuardianShapes.lerp(-92, lift + flap * 1.6D + 14, spread), Math.pow(u, 1.35D)) + 2.5D * Math.sin(age * 0.2D + i * 0.8D));
				double length = (row == 0 ? 24 + 25 * Math.sin(Math.PI * (0.18D + 0.62D * u)) : 11 + 9 * u) * big, half = (row == 0 ? 3.7D : 3.1D) * big;
				double off = (row == 0 ? 0 : 1.3D) + i * 0.09D;
				double[] root = GuardianShapes.apply(body, shoulder[0] + right[0] * px + normal[0] * off, shoulder[1] + py, shoulder[2] + right[2] * px + normal[2] * off);
				double[] d = turn(body, right[0] * Math.cos(way), Math.sin(way), right[2] * Math.cos(way)), side = turn(body, -right[0] * Math.sin(way), Math.cos(way), -right[2] * Math.sin(way));
				if (ink){
					double g = 0.75D * size;
					root = new double[]{root[0] - d[0] * g, root[1] - d[1] * g, root[2] - d[2] * g};
					LifeDraw.feather(t, root, d, side, length + 2.6D * g, half + g, LifeDraw.INK, GuardianDraw.mix(LifeDraw.INK, to, 0.25D), 1);
				}else LifeDraw.feather(t, root, d, side, length, half, from, row == 0 ? to : GuardianDraw.mix(from, to, 0.45D), 1);
			}
		}
	}

	private static double[] turn(double[] m, double x, double y, double z){
		return new double[]{m[0] * x + m[1] * y + m[2] * z, m[4] * x + m[5] * y + m[6] * z, m[8] * x + m[9] * y + m[10] * z};
	}

	// ---------------------------------------------------------------- light

	/** The four green seals. They are bright while its children take the blows for it, and dim when nobody does. */
	private static void seals(Tessellator t, EntityLifeGuardian boss, double[] body, double age, BossActions action, double shown, double death, boolean dying, boolean real){
		boolean shield = !real || boss.getThreads().length() > 0;
		double a = (action == BossActions.STAGGERED ? 0.12D : shield ? 0.95D : 0.34D) * shown;
		double[] middle = GuardianShapes.apply(body, 0, 40, 0);
		for (int i = 0; i < 4; i++){
			// dying, they go out one by one
			if (dying && death > 8 + i * 8) continue;
			double q = Math.toRadians(age * 1.7D + i * 90), r = 2.05D;
			double[] m = {middle[0] + Math.cos(q) * r, middle[1] + 0.12D * Math.sin(age * 0.09D + i), middle[2] + Math.sin(q) * r}, side = {-Math.sin(q), 0, Math.cos(q)}, up = {0, 1, 0};
			LifeDraw.glow(t, m, side, up, 0.58D, Math.toRadians(age * 2.8D), LifeDraw.LEAF, a);
		}
	}

	/** A ring behind it with long and short rays. */
	private static void halo(Tessellator t, double[] body, float[] light, double age, double beat, double shown, boolean enraged, BossActions action){
		if (shown <= 0.02D) return;
		double dim = action == BossActions.STAGGERED ? 0.3D : 1;
		double[] m = GuardianShapes.apply(body, 0, 50, -17);
		double[] right = GuardianShapes.unit(turn(body, 1, 0, 0)), up = GuardianShapes.unit(turn(body, 0, 1, 0));
		int n = enraged ? 24 : 16;
		t.startDrawingQuads();
		for (int pass = 0; pass < 2; pass++) for (int i = 0; i < n * 3; i++){
			double a = Math.PI * 2 * i / (n * 3), b = Math.PI * 2 * (i + 1) / (n * 3), r = (1.72D + 0.07D * beat) * shown, w = pass == 0 ? 0.09D : 0.028D;
			GuardianDraw.colour(t, light, pass == 0 ? 0 : 0.35D, (pass == 0 ? 0.30D : 0.85D) * dim);
			double[][] c = {{Math.cos(a) * (r - w), Math.sin(a) * (r - w)}, {Math.cos(a) * (r + w), Math.sin(a) * (r + w)}, {Math.cos(b) * (r + w), Math.sin(b) * (r + w)}, {Math.cos(b) * (r - w), Math.sin(b) * (r - w)}};
			for (double[] p : c) t.addVertex(m[0] + right[0] * p[0] + up[0] * p[1], m[1] + right[1] * p[0] + up[1] * p[1], m[2] + right[2] * p[0] + up[2] * p[1]);
		}
		for (int i = 0; i < n; i++){
			double a = Math.PI * 2 * i / n + age * 0.012D, from = 1.84D * shown, to = from + (i % 2 == 0 ? 0.75D : 0.34D) * (1 + 0.35D * beat) * shown;
			double[] d = {right[0] * Math.cos(a) + up[0] * Math.sin(a), right[1] * Math.cos(a) + up[1] * Math.sin(a), right[2] * Math.cos(a) + up[2] * Math.sin(a)};
			GuardianDraw.colour(t, light, 0.1D, 0.8D * dim);
			GuardianDraw.line(t, new double[]{m[0] + d[0] * from, m[1] + d[1] * from, m[2] + d[2] * from}, new double[]{m[0] + d[0] * to, m[1] + d[1] * to, m[2] + d[2] * to}, 0.05D, 0);
		}
		t.draw();
	}
}

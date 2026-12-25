package am2.client.guardian;

import am2.AMCore;
import am2.bosses.BossActions;
import am2.bosses.EntityNatureGuardian;
import am2.bosses.nature.EntityNatureBlossom;
import am2.bosses.nature.NatureRules;
import cpw.mods.fml.common.FMLLog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;

/**
 * Draws the Nature Guardian: a reaper of logs on living roots, with the scythe and the shield he always had. He lives a
 * year in one fight: spring until half of his life, autumn after it, winter when he dies. The three are one picture,
 * coloured here when it is read.
 */
public final class NatureBody {
	static final float[] SPRING = {0.42F, 1.00F, 0.34F}, AUTUMN = {1.00F, 0.34F, 0.08F}, PETAL = {1.00F, 0.58F, 0.76F}, GOLDEN = {1.00F, 0.74F, 0.22F}, FROST = {0.74F, 0.92F, 1.00F};
	private static final int LEAST = 9 << 4, WHOLE = 0, FALL = 1, WINTER = 2;
	private static final ResourceLocation BODY = new ResourceLocation("arsmagica2", "textures/guardian/nature_body.png"), VEINS = new ResourceLocation("arsmagica2", "textures/guardian/nature_veins.png");
	private static final double UNIT = 1.0D / 16.0D, BLEND = 4.0D;

	private static GuardianModel model;
	private static boolean broken;
	private static final int[] SEASONS = new int[3];
	/** Of each box: whether it is a leaf or a flower, that winter takes. */
	private static boolean[] leaf;
	private static int scythe, shield, grip;

	private static final class Look {
		BossActions action;
		float[] from, now;
		double at;
		boolean dying;
		/** How much of the scythe and of the shield there is, and when that was last worked out. */
		double scythe = 1, shield = 1, then;
	}

	private NatureBody(){}

	private static boolean ready(){
		if (model == null && !broken){
			try {
				model = GuardianModel.load(new ResourceLocation("arsmagica2", "models/guardian/nature.txt"));
				scythe = model.bone("scythe");
				shield = model.bone("shield");
				grip = model.bone("handL");
				InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(BODY).getInputStream();
				BufferedImage picture;
				try {
					picture = ImageIO.read(in);
				} finally {
					in.close();
				}
				leaf = new boolean[model.boxes.size()];
				for (int i = 0; i < leaf.length; i++){
					GuardianModel.Box b = model.boxes.get(i);
					double u = (b.uv[12] + b.uv[14]) / 2, v = (b.uv[13] + b.uv[15]) / 2;
					int c = picture.getRGB((int)(u * picture.getWidth()), (int)(v * picture.getHeight())), r = c >> 16 & 255, g = c >> 8 & 255;
					leaf[i] = b.material == GuardianModel.STONE && g > r * 1.2D || b.material == GuardianModel.GOLD && r > g * 1.25D;
				}
				for (int s = 0; s < 3; s++) SEASONS[s] = new DynamicTexture(season(picture, s)).getGlTextureId();
			} catch (Exception e){
				broken = true;
				model = null;
				FMLLog.warning("[guardian] the body of the Nature Guardian could not be read: %s", e);
			}
		}
		return model != null;
	}

	/** The same picture in another season. Only what is green, or a petal, turns; in winter everything goes pale. */
	private static BufferedImage season(BufferedImage in, int season){
		BufferedImage out = new BufferedImage(in.getWidth(), in.getHeight(), BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < in.getHeight(); y++) for (int x = 0; x < in.getWidth(); x++){
			int c = in.getRGB(x, y), a = c >>> 24, r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
			if (season == FALL){
				if (g > r && g > b + 8){
					// the darker the green, the deeper the red
					int r2 = Math.min(255, g + 62), g2 = (int)(g * g / 255.0D * 0.92D + r * 0.12D), b2 = b / 3;
					r = r2;
					g = g2;
					b = b2;
				}else if (b > g + 14 && r > b){
					g = Math.min(255, g + 70);
					b = b / 4;
				}else r = Math.min(255, r + 10);
			}else if (season == WINTER){
				int grey = (r * 3 + g * 5 + b * 2) / 10;
				r = Math.min(255, (r + grey * 3) / 4 + 34);
				g = Math.min(255, (g + grey * 3) / 4 + 42);
				b = Math.min(255, (b + grey * 3) / 4 + 56);
			}
			out.setRGB(x, y, a << 24 | r << 16 | g << 8 | b);
		}
		return out;
	}

	/** 0 spring, 1 autumn, 2 winter. */
	static int season(EntityNatureGuardian boss){
		return boss == null || !boss.isEnraged() ? WHOLE : boss.isWinter() ? WINTER : FALL;
	}

	static float[] tint(EntityNatureGuardian boss){
		return light(season(boss));
	}

	static float[] light(int season){
		return season == WINTER ? FROST : season == FALL ? AUTUMN : SPRING;
	}

	/** The colours of what falls from him. */
	static float[][] leaves(EntityNatureGuardian boss){
		if (season(boss) == WINTER) return new float[][]{GuardianDraw.WHITE, {0.86F, 0.94F, 1.00F}, GuardianDraw.WHITE, {0.62F, 0.72F, 0.84F}};
		return boss != null && boss.isEnraged() ? new float[][]{AUTUMN, {0.86F, 0.14F, 0.10F}, GOLDEN, {0.98F, 0.50F, 0.12F}} : new float[][]{PETAL, {1.00F, 0.80F, 0.90F}, PETAL, {0.46F, 0.84F, 0.34F}};
	}

	public static void render(EntityNatureGuardian boss, double x, double y, double z, float yaw, float partial){
		if (!ready()) return;
		boolean real = boss.addedToChunk;
		double age = boss.ticksExisted + partial, tick = real ? boss.getTicksInCurrentAction() + partial : 0;
		BossActions action = real ? boss.getCurrentAction() : BossActions.IDLE;
		boolean dying = real && boss.getHealth() <= 0;
		double death = dying ? Math.max(0.0D, boss.getDyingTicks() - 1 + partial) : 0;
		if (dying && death >= NatureRules.DIE_BURST) return;
		if (real) NatureEffects.season(boss);
		float[] pose = pose(boss, action, tick, dying, death, age, real);
		if (pose[NaturePose.Y] < -96) return;
		double turn = real ? boss.prevBodyYaw + MathHelper.wrapAngleTo180_float(boss.bodyYaw - boss.prevBodyYaw) * partial : yaw;
		if (action == BossActions.SPINNING && !dying) turn += NaturePose.whirl(tick);
		if (action == BossActions.RUNE_CUT && !dying) turn -= NatureRules.reap(tick);
		double rage = rage(boss, action, tick, dying, death);
		int season = season(boss);
		if (season > WHOLE && action == BossActions.ENRAGING && tick < NatureRules.ENRAGE_BURST) season--;
		boolean autumn = season > WHOLE;
		float[] light = light(season);
		if (dying) light = GuardianDraw.mix(light, FROST, death / 60.0D);

		// ---- where everything is
		double shiver = action == BossActions.ENRAGING && tick < NatureRules.ENRAGE_BURST ? 0.05D * tick / 30.0D : action == BossActions.JUDGEMENT && tick > 20 && tick < NatureRules.HARVEST_CUT - 4 ? 0.02D : dying && death > 100 ? 0.03D : 0;
		double[] body = GuardianShapes.at(x + shake(shiver), y + (pose[NaturePose.Y] + 0.5D * Math.sin(age * 0.08D)) * UNIT + shake(shiver), z + shake(shiver));
		body = GuardianShapes.scaled(GuardianShapes.turned(body, 1, -turn), UNIT);
		body = GuardianShapes.moved(GuardianShapes.turned(GuardianShapes.moved(body, 0, 26, 0), 0, pose[NaturePose.PITCH]), 0, -26, 0);
		double[][] bones = model.bones(body, turns(boss, pose, age, partial, turn, real, dying ? death : 0));
		Look look = real && boss.look instanceof Look ? (Look)boss.look : null;
		if (look != null){
			// both grow back, and are gone at once
			double step = GuardianShapes.clamp((age - look.then) / 9.0D);
			look.then = age;
			// what he holds comes out with him
			boolean bud = action == BossActions.RISING && tick < NatureRules.RISE_OPEN;
			look.scythe = bud || !boss.hasScythe() ? 0 : Math.min(1, look.scythe + step);
			look.shield = bud || boss.shieldLeft() <= 0 ? 0 : Math.min(1, look.shield + step);
		}
		int count = model.boxes.size();
		double[][] at = new double[count][];
		for (int i = 0; i < count; i++){
			GuardianModel.Box box = model.boxes.get(i);
			at[i] = GuardianShapes.times(GuardianShapes.moved(bones[box.bone], box.x, box.y, box.z), box.turn);
			double part = look == null || box.bone != scythe && box.bone != shield ? 1 : GuardianShapes.overshoot(box.bone == scythe ? look.scythe : look.shield);
			if (part < 1) at[i] = GuardianShapes.scaled(at[i], Math.max(0, part));
			// the hand behind the shield would come out through it
			if (box.bone == grip && (look == null || look.shield > 0.3D)) at[i] = GuardianShapes.scaled(at[i], 0);
			if (season == WINTER && leaf[i]) at[i] = GuardianShapes.scaled(at[i], 0);
			else if (dying && leaf[i]) at[i] = fallen(at[i], i, death, y);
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
			// he is never black, not even in a cave
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, Math.max(LEAST, bx), by);
			double flash = boss.hurtTime > 0 && !dying ? (boss.hurtTime - partial) / 10.0D : 0;
			if (real && !dying && autumn) aura(t, x, y + Math.min(0, pose[NaturePose.Y] * UNIT), z, age, light, action == BossActions.ENRAGING ? GuardianShapes.clamp((tick - NatureRules.ENRAGE_BURST) / 6.0D) : 1.0D, Math.max(LEAST, bx), by);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			skin(season);
			// what is left of the shield shows on it: it chars as it is burned
			double worn = real ? 1 - 0.62D * (1 - boss.shieldLeft() / (double)NatureRules.SHIELD_FULL) : 1;
			solid(t, at, flash, worn, 1);
			if (dying){
				GL11.glEnable(GL11.GL_BLEND);
				GuardianDraw.normal();
				GL11.glDepthFunc(GL11.GL_LEQUAL);
				skin(WINTER);
				solid(t, at, 0, 1, GuardianShapes.smooth((death - 16) / 50.0D));
				GL11.glDisable(GL11.GL_BLEND);
			}
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			ink(t, at, 0.36D, light, rage);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			// from here on it shines by itself
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			skin(WHOLE);
			double beat = 0.86D + 0.14D * Math.sin(age * (0.16D + 0.22D * rage));
			shining(t, at, light, beat, action, tick, dying, death, -1);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glDepthMask(false);
			GuardianDraw.additive();
			bind(VEINS);
			marks(t, at, light, (0.35D + 0.55D * rage) * beat, 0.03D);
			if (flash > 0) marks(t, at, GuardianDraw.WHITE, flash * 0.8D, 0.06D);
			halos(t, at, light, beat, action, tick, dying, death);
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

	private static void skin(int season){
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, SEASONS[season]);
	}

	private static double shake(double most){
		return most == 0 ? 0 : GuardianBits.jitter(most);
	}

	private static void solid(Tessellator t, double[][] at, double flash, double worn, double alpha){
		if (alpha <= 0) return;
		t.startDrawingQuads();
		for (int i = 0; i < at.length; i++){
			GuardianModel.Box box = model.boxes.get(i);
			if (at[i] == null || box.material > GuardianModel.GOLD) continue;
			double k = box.bone == shield ? worn : 1;
			GuardianModel.sides(t, at[i], box, 0, true, k, k * (1 - 0.35D * flash), k * (1 - 0.35D * flash), alpha);
		}
		t.draw();
	}

	private static void ink(Tessellator t, double[][] at, double thick, float[] light, double rage){
		GL11.glCullFace(GL11.GL_FRONT);
		t.startDrawingQuads();
		for (int i = 0; i < at.length; i++) if (at[i] != null) GuardianModel.sides(t, at[i], model.boxes.get(i), thick, false, 0.05D + 0.18D * light[0] * rage * rage, 0.03D + 0.14D * light[1] * rage * rage, 0.02D + 0.14D * light[2] * rage * rage, 1);
		t.draw();
		GL11.glCullFace(GL11.GL_BACK);
	}

	private static void shining(Tessellator t, double[][] at, float[] light, double beat, BossActions action, double tick, boolean dying, double death, int only){
		t.startDrawingQuads();
		for (int i = 0; i < at.length; i++){
			GuardianModel.Box box = model.boxes.get(i);
			if (at[i] == null || box.material < GuardianModel.CRYSTAL || only >= 0 && box.bone != only) continue;
			double white = box.material == GuardianModel.EYE ? 0.55D : box.material == GuardianModel.CORE ? 0.45D : 0.15D, k = box.material == GuardianModel.EYE ? eyes(action, tick, dying, death) : beat;
			GuardianModel.sides(t, at[i], box, 0, box.material == GuardianModel.CRYSTAL, k * (light[0] + (1 - light[0]) * white), k * (light[1] + (1 - light[1]) * white), k * (light[2] + (1 - light[2]) * white), 1);
		}
		t.draw();
	}

	/** Only the scythe, wherever it is told to be: m is its middle, its staff along y, its blade along z. */
	static void scythe(Tessellator t, double[] m, int season){
		if (!ready()) return;
		GuardianModel.Bone bone = model.bones.get(scythe);
		double[] q = GuardianShapes.moved(GuardianShapes.scaled(m, UNIT), -bone.x, -48, -10);
		double[][] at = new double[model.boxes.size()][];
		for (int i = 0; i < at.length; i++){
			GuardianModel.Box box = model.boxes.get(i);
			if (box.bone == scythe) at[i] = GuardianShapes.times(GuardianShapes.moved(q, box.x, box.y, box.z), box.turn);
		}
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_POLYGON_BIT | GL11.GL_TEXTURE_BIT);
		GL11.glDepthMask(true);
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glEnable(GL11.GL_CULL_FACE);
		GL11.glCullFace(GL11.GL_BACK);
		GL11.glShadeModel(GL11.GL_FLAT);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		skin(season);
		solid(t, at, 0, 1, 1);
		shining(t, at, light(season), 1, BossActions.IDLE, 0, false, 0, scythe);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		ink(t, at, 0.5D, light(season), season == WINTER ? 0.4D : 0.8D);
		GL11.glPopAttrib();
	}

	// ---------------------------------------------------------------- how he moves

	/** The turn of every bone. The leaves trail behind him, and the roots feel their way over the ground. */
	private static double[][] turns(EntityNatureGuardian boss, float[] pose, double age, float partial, double turn, boolean real, double death){
		double[][] r = new double[model.bones.size()][];
		// in winter nothing moves any more
		double alive = 1 - GuardianShapes.smooth((death - 60) / 40.0D), breath = Math.sin(age * 0.07D) * alive;
		double vx = real ? boss.posX - boss.lastTickPosX : 0, vz = real ? boss.posZ - boss.lastTickPosZ : 0, a = Math.toRadians(turn);
		double ahead = Math.max(-1, Math.min(1, (-Math.sin(a) * vx + Math.cos(a) * vz) * 3.0D)), aside = Math.max(-1, Math.min(1, (Math.cos(a) * vx + Math.sin(a) * vz) * 3.0D));
		double walk = real ? boss.prevLimbSwingAmount + (boss.limbSwingAmount - boss.prevLimbSwingAmount) * partial : 0, step = real ? (boss.limbSwing - boss.limbSwingAmount * (1 - partial)) * 0.9D : 0;
		walk = Math.min(1, walk);
		double sway = Math.sin(step) * walk;
		r[model.bone("hips")] = new double[]{pose[NaturePose.CX] * 0.25D + 4 * ahead, pose[NaturePose.CY] * 0.3D, 3 * sway};
		r[model.bone("chest")] = new double[]{pose[NaturePose.CX] * 0.75D + 1.5D * breath, pose[NaturePose.CY] * 0.7D, pose[NaturePose.CZ] - 4 * sway};
		r[model.bone("head")] = new double[]{pose[NaturePose.HX] - pose[NaturePose.CX] * 0.4D, pose[NaturePose.HY] - pose[NaturePose.CY] * 0.7D, 2 * sway};
		r[model.bone("mane")] = new double[]{5 * breath + 0.3D * pose[NaturePose.FLARE] + 10 * Math.max(0, ahead), 0, 3 * Math.sin(age * 0.06D) * alive};
		r[model.bone("mane2")] = new double[]{8 * Math.sin(age * 0.07D - 0.9D) * alive + 0.35D * pose[NaturePose.FLARE] + 14 * Math.max(0, ahead), 0, 0};
		r[model.bone("armL")] = new double[]{pose[NaturePose.AL] + breath * 1.5D, pose[NaturePose.AL + 1], pose[NaturePose.AL + 2] + breath};
		r[model.bone("armR")] = new double[]{pose[NaturePose.AR] + breath * 1.5D, pose[NaturePose.AR + 1], pose[NaturePose.AR + 2] - breath};
		r[model.bone("foreL")] = new double[]{pose[NaturePose.FL], 0, 0};
		r[model.bone("foreR")] = new double[]{pose[NaturePose.FR], 0, 0};
		r[model.bone("handR")] = new double[]{pose[NaturePose.W], 0, -pose[NaturePose.AR + 2] * 0.7D};
		r[scythe] = new double[]{0, pose[NaturePose.R], 0};
		r[shield] = new double[]{-(pose[NaturePose.AL] + pose[NaturePose.FL]) * 0.92D - pose[NaturePose.CX] * 0.4D + pose[NaturePose.SX], pose[NaturePose.SY], -pose[NaturePose.AL + 2] * 0.8D};
		double flare = pose[NaturePose.FLARE];
		for (int i = 0; i < 7; i++){
			double q = Math.toRadians(i * 360 / 7.0D + 26), sx = Math.sin(q), cz = Math.cos(q);
			for (int j = 0; j < 2; j++){
				double out = flare * (0.7D + 0.3D * j) + (3 + 3 * j) * Math.sin(age * 0.09D - j * 0.9D + i * 0.9D) * alive;
				r[model.bone("leaf" + i + "ab".charAt(j))] = new double[]{-out * cz + (7 + 6 * j) * ahead, 0, out * sx - (7 + 6 * j) * aside};
			}
		}
		for (int i = 0; i < 8; i++){
			double q = Math.toRadians(i * 45 + 10), sx = Math.sin(q), cz = Math.cos(q);
			// each lifts, reaches ahead and pulls, one after another
			double phase = step * 1.3D + i * 2.4D, lift = Math.max(0, Math.sin(phase)) * walk, reach = Math.cos(phase) * walk;
			for (int j = 0; j < 3; j++){
				double out = (j == 0 ? 0.42D : j == 1 ? 0.05D : -0.25D) * flare + (j == 0 ? 16 : j == 1 ? -6 : 12) * lift + (j == 2 ? 7 : 1.6D) * Math.sin(age * 0.07D + i * 1.7D + j) * alive;
				r[model.bone("root" + i + "abc".charAt(j))] = new double[]{-out * cz - (j == 0 ? 13 : 5) * reach, 0, out * sx};
			}
		}
		return r;
	}

	private static double eyes(BossActions action, double tick, boolean dying, double death){
		if (dying) return death < 4 ? 1.0D : Math.max(0.12D, 1.0D - death / 40.0D);
		if (action == BossActions.RISING) return tick < NatureRules.RISE_OPEN - 2 ? 0.1D : 1.0D;
		if (action == BossActions.STAGGERED) return ((int)tick & 3) < 2 ? 0.25D : 0.6D;
		return 1.0D;
	}

	/** How much of the sap in him shines: 0 none, 1 in every crack. */
	private static double rage(EntityNatureGuardian boss, BossActions action, double tick, boolean dying, double death){
		if (dying) return death < 60 ? 0.6D * (1 - death / 60.0D) : GuardianShapes.easeIn((death - 80) / 36.0D) * 1.4D;
		if (action == BossActions.ENRAGING) return tick < NatureRules.ENRAGE_BURST ? 0.9D * tick / NatureRules.ENRAGE_BURST : 1.3D - 0.6D * GuardianShapes.clamp((tick - 38) / 16.0D);
		return (boss.isEnraged() ? 0.7D : 0.3D * (1.0D - boss.getHealth() / Math.max(1.0F, boss.getMaxHealth()))) + (action == BossActions.STAGGERED || action == BossActions.JUDGEMENT ? 0.3D : 0);
	}

	private static float[] pose(EntityNatureGuardian boss, BossActions action, double tick, boolean dying, double death, double age, boolean real){
		float[] wanted = dying ? NaturePose.dying(death) : NaturePose.of(action, tick);
		if (!real) return wanted;
		if (!dying && action == BossActions.IDLE){
			float head = MathHelper.wrapAngleTo180_float(boss.rotationYawHead - boss.bodyYaw);
			wanted[NaturePose.HY] = -Math.max(-50, Math.min(50, head));
			wanted[NaturePose.HX] += Math.max(-25, Math.min(25, boss.rotationPitch));
		}
		Look look = boss.look instanceof Look ? (Look)boss.look : null;
		if (look == null){
			look = new Look();
			look.action = action;
			look.from = look.now = wanted;
			look.at = age - BLEND;
			look.then = age;
			boss.look = look;
		}
		if (look.action != action || look.dying != dying){
			look.action = action;
			look.dying = dying;
			look.from = look.now;
			look.at = age;
		}
		double t = (age - look.at) / BLEND;
		look.now = t >= 1 ? wanted : NaturePose.mix(look.from, wanted, GuardianShapes.smooth(t));
		return look.now;
	}

	/** Winter: a leaf lets go, swings down, and is not there any more. */
	private static double[] fallen(double[] place, int i, double death, double ground){
		double since = death - 14 - 52 * GuardianShapes.hash(31, i, 1);
		if (since <= 0) return place;
		double k = since / 34.0D;
		if (k >= 1) return GuardianShapes.scaled(place, 0);
		double[] out = place.clone();
		out[3] = out[7] = out[11] = 0;
		out = GuardianShapes.scaled(GuardianShapes.times(GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(0, 0, 0), 2, 50 * Math.sin(since * 0.22D)), 1, since * 5), out), 1 - GuardianShapes.easeIn((k - 0.6D) / 0.4D));
		out[3] = place[3] + 0.8D * Math.sin(since * 0.16D) * k;
		out[7] = Math.max(Math.min(place[7], ground + 0.08D), place[7] - 0.075D * since * Math.min(1, since / 10.0D));
		out[11] = place[11] + 0.8D * (1 - Math.cos(since * 0.13D)) * k;
		return out;
	}

	// ---------------------------------------------------------------- light

	private static void marks(Tessellator t, double[][] at, float[] tint, double alpha, double grow){
		t.startDrawingQuads();
		for (int i = 0; i < at.length; i++)
			if (model.boxes.get(i).material <= GuardianModel.GOLD) GuardianModel.sides(t, at[i], model.boxes.get(i), grow, false, tint[0] * 0.8D + 0.2D, tint[1] * 0.8D + 0.2D, tint[2] * 0.8D + 0.2D, Math.min(1, alpha));
		t.draw();
	}

	/** A soft star over the seed in his chest, the joint of the scythe and the eyes. */
	private static void halos(Tessellator t, double[][] at, float[] light, double beat, BossActions action, double tick, boolean dying, double death){
		double[][] view = GuardianDraw.view();
		bind(GuardianDraw.STAR);
		t.startDrawingQuads();
		for (int i = 0; i < at.length; i++){
			GuardianModel.Box box = model.boxes.get(i);
			if (box.material != GuardianModel.CORE && box.material != GuardianModel.EYE) continue;
			double[] p = at[i], n = GuardianShapes.unit(new double[]{-p[3], -p[7], -p[11]});
			double shown = Math.sqrt(p[1] * p[1] + p[5] * p[5] + p[9] * p[9]) / UNIT, s, off = 0.1D;
			if (shown < 0.05D) continue;
			if (box.material == GuardianModel.CORE){
				boolean blade = box.bone == scythe;
				s = (blade ? 0.45D : 0.75D) * beat * shown;
				if (blade && action == BossActions.JUDGEMENT && tick < NatureRules.HARVEST_CUT) s += 1.9D * GuardianShapes.clamp(tick / NatureRules.HARVEST_CUT);
				if (dying && !blade) s = 0.35D + 3.4D * GuardianShapes.easeIn((death - 70) / 46.0D);
				off = 0.3D;
				GuardianDraw.colour(t, dying && !blade ? PETAL : light, 0.2D, 0.7D);
			}else{
				double on = eyes(action, tick, dying, death);
				if (on < 0.3D) continue;
				s = 0.4D + (action == BossActions.RISING ? 2.2D * Math.max(0, 1 - Math.abs(tick - NatureRules.RISE_OPEN - 3) / 5.0D) : 0);
				GuardianDraw.colour(t, light, 0.35D, 0.8D * on);
			}
			GuardianDraw.sprite(t, view, p[3] + n[0] * off, p[7] + n[1] * off, p[11] + n[2] * off, s, 0);
		}
		t.draw();
	}

	/** The last heat of the year, burning behind him: twelve drawings a second. */
	private static void aura(Tessellator t, double x, double y, double z, double age, float[] light, double strength, float bx, float by){
		if (strength <= 0 || AMCore.config.NoGFX()) return;
		double[] right = GuardianDraw.view()[0], up = {0, 1, 0};
		long frame = (long)Math.floor(GuardianDraw.now() * 12.0D);
		double away = Math.sqrt(x * x + z * z), ox = away < 0.1D ? 0 : x / away * 0.9D, oz = away < 0.1D ? 0 : z / away * 0.9D;
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glDepthMask(false);
		OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
		GuardianDraw.normal();
		int n = AMCore.config.LowGFX() ? 11 : 21;
		float[] ink = light == FROST ? new float[]{0.05F, 0.10F, 0.20F} : new float[]{0.20F, 0.03F, 0.02F};
		for (int layer = 0; layer < 2; layer++){
			t.startDrawingQuads();
			for (int i = 0; i < n; i++){
				double k = i / (n - 1.0D) * 2 - 1, r1 = GuardianShapes.hash(frame, i, layer), r2 = GuardianShapes.hash(frame / 2, i, layer + 5);
				double side = k * 1.6D, foot = 0.2D + 3.2D * Math.sqrt(Math.max(0, 1 - k * k)) * GuardianShapes.hash(9, i, 1), tall = (1.2D + 1.6D * r1) * (1.15D - 0.45D * Math.abs(k)) * (layer == 0 ? 1.0D : 0.68D) * strength;
				GuardianDraw.colour(t, layer == 0 ? light : ink, 0, (layer == 0 ? 0.52D : 0.80D) * strength);
				GuardianDraw.flame(t, new double[]{x + ox + right[0] * side, y + foot, z + oz + right[2] * side}, right, up, layer == 0 ? 0.42D : 0.28D, tall, (r2 - 0.5D) * 1.1D + k * 0.6D);
			}
			t.draw();
		}
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glDepthMask(true);
		GL11.glEnable(GL11.GL_ALPHA_TEST);
		GL11.glEnable(GL11.GL_CULL_FACE);
		OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
	}

	// ---------------------------------------------------------------- the flowers of his garden

	/** A lotus with the light of a dryad in it, and the thread of life that runs from it to him. */
	public static void blossom(EntityNatureBlossom flower, double x, double y, double z, float partial){
		double age = (flower.ticksExisted + partial) / 20.0D, open = GuardianShapes.overshoot((age - 0.15D) / 0.7D), left = flower.getHealth() / flower.getMaxHealth(), hurt = flower.hurtTime > 0 ? (flower.hurtTime - partial) / 10.0D : 0;
		if (open <= 0) return;
		Tessellator t = Tessellator.instance;
		float bx = OpenGlHelper.lastBrightnessX, by = OpenGlHelper.lastBrightnessY;
		double wave = 0.08D * Math.sin(age * 2.2D + flower.getEntityId()) + 0.12D * hurt, top = y + 1.15D * open;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_POLYGON_BIT);
		try {
			RenderHelper.disableStandardItemLighting();
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glShadeModel(GL11.GL_SMOOTH);
			GuardianDraw.normal();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, Math.max(12 << 4, bx), by);
			// leaves on the ground, then two rows of petals, each with a dark line around it
			for (int row = 0; row < 3; row++){
				int n = row == 0 ? 6 : row == 1 ? 7 : 5;
				double lean = row == 0 ? 1.32D : row == 1 ? 0.92D + wave : 0.45D + wave, length = (row == 0 ? 1.5D : row == 1 ? 1.35D : 1.1D) * open, half = row == 0 ? 0.42D : 0.46D;
				float[] c = row == 0 ? new float[]{0.45F, 0.20F, 0.08F} : row == 1 ? new float[]{0.86F, 0.12F, 0.16F} : new float[]{1.0F, 0.42F, 0.34F};
				for (int i = 0; i < n; i++) petal(t, x, row == 0 ? y + 0.06D : top - 0.45D, z, Math.PI * 2 * (i + 0.5D * row) / n + 0.1D * age, lean * (1.0D - 0.25D * hurt), length, half * open, c, 0.35D + 0.65D * left);
			}
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			t.setColorRGBA_F(0.24F, 0.13F, 0.06F, 1);
			for (int i = 0; i <= 8; i++){
				double a = Math.PI * 2 * i / 8;
				t.addVertex(x + Math.cos(a) * 0.26D, y, z + Math.sin(a) * 0.26D);
				t.addVertex(x + Math.cos(a) * 0.14D, top - 0.4D, z + Math.sin(a) * 0.14D);
			}
			t.draw();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			GL11.glDepthMask(false);
			GuardianDraw.additive();
			EntityNatureGuardian boss = flower.feeds();
			if (boss != null && !boss.isDead && boss.getHealth() > 0){
				double ax = boss.lastTickPosX + (boss.posX - boss.lastTickPosX) * partial - RenderManager.renderPosX, ay = boss.lastTickPosY + (boss.posY - boss.lastTickPosY) * partial + 2.6D - RenderManager.renderPosY, az = boss.lastTickPosZ + (boss.posZ - boss.lastTickPosZ) * partial - RenderManager.renderPosZ;
				t.startDrawingQuads();
				double[] before = null;
				for (int i = 0; i <= 18; i++){
					double k = i / 18.0D, high = 1.6D * Math.sin(Math.PI * k), w = 0.12D * Math.sin(age * 5 + k * 9);
					double[] now = {GuardianShapes.lerp(x, ax, k) + w, GuardianShapes.lerp(top + 0.4D, ay, k) + high, GuardianShapes.lerp(z, az, k) - w};
					// pulses run along it, toward him
					double pulse = Math.pow(0.5D + 0.5D * Math.sin((k * 3 - age * 1.6D) * Math.PI * 2), 4);
					if (before != null){
						GuardianDraw.colour(t, SPRING, 0.1D, 0.30D);
						GuardianDraw.line(t, before, now, 0.09D, 0.09D);
						GuardianDraw.colour(t, SPRING, 0.6D, 0.25D + 0.7D * pulse);
						GuardianDraw.line(t, before, now, 0.02D + 0.05D * pulse, 0.02D + 0.05D * pulse);
					}
					before = now;
				}
				t.draw();
			}
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			bind(GuardianDraw.STAR);
			double[][] view = GuardianDraw.view();
			double beat = 0.85D + 0.15D * Math.sin(age * 6);
			t.startDrawingQuads();
			GuardianDraw.colour(t, hurt > 0 ? GuardianDraw.WHITE : SPRING, 0.35D, 0.95D);
			GuardianDraw.sprite(t, view, x, top + 0.25D, z, 0.95D * open * beat, age);
			GuardianDraw.colour(t, GuardianDraw.WHITE, 1, 0.9D);
			GuardianDraw.sprite(t, view, x, top + 0.25D, z, 0.4D * open * beat, -age);
			t.draw();
		} finally {
			GL11.glPopAttrib();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
			GL11.glColor4f(1, 1, 1, 1);
			RenderHelper.enableStandardItemLighting();
		}
	}

	/** One petal, a boat shape that bends outward: first in ink and a little larger, then in two flat shades. */
	static void petal(Tessellator t, double x, double y, double z, double turn, double lean, double length, double half, float[] c, double bright){
		double ox = Math.cos(turn), oz = Math.sin(turn), sx = -oz, sz = ox;
		double[] wide = {0.25D, 0.85D, 1.0D, 0.62D, 0.0D};
		for (int layer = 0; layer < 3; layer++){
			double grow = layer == 0 ? 0.05D : 0;
			for (int side = -1; side <= 1; side += 2){
				if (layer == 2 && side < 0) continue;
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				double shade = layer == 0 ? 0.10D : bright * (side > 0 ? 1.0D : 0.80D);
				double px = x, py = y, pz = z;
				for (int i = 0; i < 5; i++){
					double k = i / 4.0D, a = lean * (0.55D + 0.75D * k), w = (half * wide[i] + grow) * (layer == 2 ? 0.12D : 1), up = Math.cos(a), out = Math.sin(a);
					if (i > 0){
						px += ox * out * (length + grow) / 4;
						py += up * (length + grow) / 4;
						pz += oz * out * (length + grow) / 4;
					}
					double pale = layer == 0 ? 1 : 0.72D + 0.4D * k + (layer == 2 ? 0.5D : 0);
					t.setColorRGBA_F((float)Math.min(1, c[0] * shade * pale), (float)Math.min(1, c[1] * shade * pale), (float)Math.min(1, c[2] * shade * pale), 1);
					// the ink lies behind the petal, and its rib before it, from wherever it is seen
					double seen = ox * up * (px - ActiveRenderInfo.objectX) - out * (py - ActiveRenderInfo.objectY) + oz * up * (pz - ActiveRenderInfo.objectZ), back = (seen > 0 ? 1 : -1) * (layer == 0 ? 0.03D : layer == 2 ? -0.012D : 0);
					double bx = px + ox * up * back, by = py - out * back, bz = pz + oz * up * back;
					// the edges stand higher than the middle
					double cup = 0.35D * w;
					t.addVertex(bx, by, bz);
					t.addVertex(bx + sx * w * side - ox * cup * up, by + cup * out, bz + sz * w * side - oz * cup * up);
				}
				t.draw();
			}
		}
	}
}

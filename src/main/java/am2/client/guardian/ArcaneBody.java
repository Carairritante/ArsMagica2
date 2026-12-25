package am2.client.guardian;

import am2.AMCore;
import am2.api.spell.enums.Affinity;
import am2.bosses.BossActions;
import am2.bosses.EntityArcaneGuardian;
import am2.bosses.arcane.ArcaneRules;
import cpw.mods.fml.common.FMLLog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * Draws the Arcane Guardian: a robe with nothing in it but two eyes, a staff, and a book that floats by itself. It is
 * put together out of the air when it appears, tears open as it is hurt, and is unwritten when it dies.
 */
public final class ArcaneBody {
	/** His violet, the magenta of his second phase, and the pale light of his letters. */
	static final float[] VIOLET = {0.60F, 0.28F, 1.00F}, MAGENTA = {1.00F, 0.20F, 0.66F}, PALE = {0.86F, 0.74F, 1.00F};
	private static final int LEAST = 9 << 4;
	private static final ResourceLocation BODY = new ResourceLocation("arsmagica2", "textures/guardian/arcane_body.png"),
			RUNES = new ResourceLocation("arsmagica2", "textures/guardian/arcane_runes.png"), TEARS = new ResourceLocation("arsmagica2", "textures/guardian/arcane_tears.png");
	private static final double UNIT = 1.0D / 16.0D, BLEND = 4.0D;
	/** Ticks: when the first piece of him is there and when the last one is. */
	static final double FIRST = 34.0D, LAST = 74.0D, SNAP = 7.0D;

	private static GuardianModel model;
	private static boolean broken;
	private static double[] order;
	/** Of each box: whether it is of the staff, of the book, or of the crown. */
	private static int[] part;
	private static final int CLOTH = 0, STAFF = 1, BOOK = 2, CROWN = 3;

	private static final class Look {
		BossActions action;
		float[] from, now;
		double at;
		boolean dying;
	}

	private ArcaneBody(){}

	private static boolean ready(){
		if (model == null && !broken){
			try {
				model = GuardianModel.load(new ResourceLocation("arsmagica2", "models/guardian/arcane.txt"));
				order = new double[model.boxes.size()];
				part = new int[order.length];
				for (int i = 0; i < order.length; i++){
					GuardianModel.Box b = model.boxes.get(i);
					part[i] = b.bone == model.bone("staff") ? STAFF : b.bone == model.bone("book") || b.bone == model.bone("coverL") || b.bone == model.bone("coverR") ? BOOK : b.bone == model.bone("halo") ? CROWN : CLOTH;
					// the book is there first, then the robe from the hem up, then the staff and the crown
					order[i] = part[i] == BOOK ? -0.6D : part[i] == CROWN ? 0.95D : part[i] == STAFF ? 0.88D : GuardianShapes.clamp(b.y / 66.0D) * 0.8D + 0.08D * GuardianShapes.hash(7, i, 1);
				}
			} catch (Exception e){
				broken = true;
				FMLLog.warning("[guardian] the body of the Arcane Guardian could not be read: %s", e);
			}
		}
		return model != null;
	}

	static float[] tint(EntityArcaneGuardian boss){
		return boss != null && boss.isEnraged() ? MAGENTA : VIOLET;
	}

	/** The colour of an affinity as light: the dark ones made bright enough to be seen. */
	static float[] tint(Affinity affinity){
		float r = (affinity.color >> 16 & 255) / 255.0F, g = (affinity.color >> 8 & 255) / 255.0F, b = (affinity.color & 255) / 255.0F, most = Math.max(0.01F, Math.max(r, Math.max(g, b)));
		return new float[]{0.06F + 0.94F * r / most, 0.06F + 0.94F * g / most, 0.06F + 0.94F * b / most};
	}

	public static void render(EntityArcaneGuardian boss, double x, double y, double z, float yaw, float partial){
		if (!ready()) return;
		boolean real = boss.addedToChunk;
		double age = boss.ticksExisted + partial, tick = real ? boss.getTicksInCurrentAction() + partial : 0;
		BossActions action = real ? boss.getCurrentAction() : BossActions.IDLE;
		boolean dying = real && boss.getHealth() <= 0;
		double death = dying ? Math.max(0.0D, boss.getDyingTicks() - 1 + partial) : 0;
		if (dying && death >= ArcaneRules.DIE_BURST) return;
		// in his veil he is as thin as a page seen from its edge
		double thin = 1.0D;
		if (action == BossActions.VEIL && !dying) thin = tick < ArcaneRules.VEIL_GO ? 1.0D - GuardianShapes.easeIn((tick - 2) / (ArcaneRules.VEIL_GO - 2)) : GuardianShapes.overshoot((tick - ArcaneRules.VEIL_BACK - 1) / 5.0D);
		if (action == BossActions.MIRRORS && !dying) thin = tick < ArcaneRules.MIRRORS_SPLIT ? 1.0D - GuardianShapes.easeIn((tick - 10) / 4.0D) : GuardianShapes.overshoot((tick - ArcaneRules.MIRRORS_SPLIT) / 5.0D);
		if (boss.isIllusion()) thin = GuardianShapes.overshoot(age / 6.0D);
		if (thin < 0.02D) return;
		double turn = real ? boss.prevBodyYaw + MathHelper.wrapAngleTo180_float(boss.bodyYaw - boss.prevBodyYaw) * partial : yaw;
		float[] pose = pose(boss, action, tick, dying, death, age, partial, real);
		double rage = rage(boss, action, tick, dying, death);
		float[] light = GuardianDraw.mix(VIOLET, MAGENTA, boss.isEnraged() ? action == BossActions.ENRAGING ? (tick - 14) / 20.0D : 1.0D : 0.0D);
		if (dying) light = GuardianDraw.mix(light, PALE, death / 70.0D);

		// ---- where everything is
		double shiver = action == BossActions.ENRAGING && tick < ArcaneRules.ENRAGE_BURST ? 0.05D * tick / 30.0D : action == BossActions.BEAM && tick > 20 && tick < ArcaneRules.BEAM_STOP ? 0.018D : dying && death > 30 ? 0.03D : 0;
		double[] body = GuardianShapes.at(x + shake(shiver), y + (pose[ArcanePose.Y] + 2.2D * Math.sin(age * 0.075D)) * UNIT + shake(shiver), z + shake(shiver));
		body = GuardianShapes.scaled(GuardianShapes.turned(body, 1, -turn), UNIT);
		if (thin != 1.0D) for (int i = 0; i < 12; i += 4) body[i] *= thin;
		body = GuardianShapes.moved(GuardianShapes.turned(GuardianShapes.moved(body, 0, 36, 0), 0, pose[ArcanePose.PITCH]), 0, -36, 0);
		double[][] bones = model.bones(body, turns(boss, pose, age, partial, turn, real, dying ? death : -1));
		// the book leaves its place for some moves
		double[] shift = GuardianShapes.at(pose[ArcanePose.BX], pose[ArcanePose.BY] + 1.6D * Math.sin(age * 0.11D + 2), pose[ArcanePose.BZ]);
		for (String name : new String[]{"book", "coverL", "coverR"}) bones[model.bone(name)] = GuardianShapes.times(GuardianShapes.times(body, shift), GuardianShapes.times(inverse(body), bones[model.bone(name)]));
		int count = model.boxes.size();
		double[][] at = new double[count][];
		double[] middle = GuardianShapes.apply(body, 0, 40, 0);
		for (int i = 0; i < count; i++){
			GuardianModel.Box box = model.boxes.get(i);
			at[i] = GuardianShapes.times(GuardianShapes.moved(bones[box.bone], box.x, box.y, box.z), box.turn);
			if (action == BossActions.RISING && !dying) at[i] = written(at[i], i, tick, x, y, z);
			if (dying) at[i] = unwritten(at[i], i, death, middle);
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
			if (real && !dying && boss.isEnraged()) aura(t, x, y, z, age, light, action == BossActions.ENRAGING ? GuardianShapes.clamp((tick - ArcaneRules.ENRAGE_BURST) / 6.0D) : 1.0D, Math.max(LEAST, bx), by);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			bind(BODY);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++) if (model.boxes.get(i).material <= GuardianModel.GOLD) GuardianModel.sides(t, at[i], model.boxes.get(i), 0, true, 1, 1 - 0.35D * flash, 1 - 0.2D * flash, 1);
			t.draw();
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glCullFace(GL11.GL_FRONT);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++) GuardianModel.sides(t, at[i], model.boxes.get(i), 0.34D, false, 0.05D + 0.25D * light[0] * rage * rage, 0.02D + 0.2D * light[1] * rage * rage, 0.08D + 0.25D * light[2] * rage * rage, 1);
			t.draw();
			GL11.glCullFace(GL11.GL_BACK);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			// from here on it shines by itself
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			bind(BODY);
			double beat = 0.86D + 0.14D * Math.sin(age * (0.18D + 0.25D * rage));
			float[] ward = boss.getWard() == Affinity.NONE ? light : tint(boss.getWard());
			t.startDrawingQuads();
			for (int i = 0; i < count; i++){
				GuardianModel.Box box = model.boxes.get(i);
				if (box.material < GuardianModel.CRYSTAL) continue;
				// what glows on him is the colour of his ward: that is how one sees what to cast
				float[] c = box.material == GuardianModel.EYE ? light : ward;
				double white = box.material == GuardianModel.EYE ? 0.6D : box.material == GuardianModel.CORE ? 0.45D : 0.15D, k = box.material == GuardianModel.EYE ? eyes(action, tick, dying, death) : beat;
				GuardianModel.sides(t, at[i], box, 0, box.material == GuardianModel.CRYSTAL, k * (c[0] + (1 - c[0]) * white), k * (c[1] + (1 - c[1]) * white), k * (c[2] + (1 - c[2]) * white), 1);
			}
			t.draw();
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glDepthMask(false);
			GuardianDraw.additive();
			double lit = action == BossActions.RISING ? GuardianShapes.clamp((tick - LAST) / 12.0D) : 1.0D;
			marks(t, RUNES, at, light, lit * (0.7D + 0.3D * beat), 0.03D);
			if (rage > 0.02D) marks(t, TEARS, at, light, Math.min(1.0D, rage) * beat, 0.05D);
			if (flash > 0) marks(t, TEARS, at, GuardianDraw.WHITE, flash * 0.8D, 0.06D);
			halos(t, at, light, ward, beat, action, tick, dying, death);
			if (real && !dying && boss.wardLeft() > 0) cards(t, boss, x, y + pose[ArcanePose.Y] * UNIT, z, age, thin);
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

	/** Undoes a place that has only turns, one size for each axis, and a move. */
	private static double[] inverse(double[] m){
		double[] out = new double[12];
		for (int c = 0; c < 3; c++){
			double s = m[c] * m[c] + m[4 + c] * m[4 + c] + m[8 + c] * m[8 + c];
			for (int r = 0; r < 3; r++) out[c * 4 + r] = m[r * 4 + c] / Math.max(1.0E-9D, s);
			out[c * 4 + 3] = -(out[c * 4] * m[3] + out[c * 4 + 1] * m[7] + out[c * 4 + 2] * m[11]);
		}
		return out;
	}

	// ---------------------------------------------------------------- how he moves

	/** The turn of every bone. The cloth follows him: it trails behind as he goes, and it never stands still. */
	private static double[][] turns(EntityArcaneGuardian boss, float[] pose, double age, float partial, double turn, boolean real, double death){
		double[][] r = new double[model.bones.size()][];
		double breath = Math.sin(age * 0.08D);
		double vx = real ? boss.posX - boss.lastTickPosX : 0, vz = real ? boss.posZ - boss.lastTickPosZ : 0, a = Math.toRadians(turn);
		double ahead = Math.max(-1, Math.min(1, (-Math.sin(a) * vx + Math.cos(a) * vz) * 4.0D)), aside = Math.max(-1, Math.min(1, (Math.cos(a) * vx + Math.sin(a) * vz) * 4.0D));
		r[model.bone("hips")] = new double[]{pose[ArcanePose.CX] * 0.25D + 7 * ahead, pose[ArcanePose.CY] * 0.3D, -7 * aside};
		r[model.bone("chest")] = new double[]{pose[ArcanePose.CX] * 0.75D + breath, pose[ArcanePose.CY] * 0.7D, pose[ArcanePose.CZ]};
		r[model.bone("head")] = new double[]{pose[ArcanePose.HX] - pose[ArcanePose.CX] * 0.35D, pose[ArcanePose.HY] - pose[ArcanePose.CY] * 0.8D, 0};
		r[model.bone("peak")] = new double[]{8 * Math.sin(age * 0.09D), 0, 0};
		r[model.bone("peak2")] = new double[]{12 * Math.sin(age * 0.09D - 0.8D) - 10 * ahead, 8 * Math.sin(age * 0.06D), 0};
		r[model.bone("armL")] = new double[]{pose[ArcanePose.AL] + breath * 1.5D, pose[ArcanePose.AL + 1], pose[ArcanePose.AL + 2] + breath};
		r[model.bone("armR")] = new double[]{pose[ArcanePose.AR] + breath * 1.5D, pose[ArcanePose.AR + 1], pose[ArcanePose.AR + 2] - breath};
		r[model.bone("foreL")] = new double[]{pose[ArcanePose.FL], 0, 0};
		r[model.bone("foreR")] = new double[]{pose[ArcanePose.FR], 0, 0};
		r[model.bone("handR")] = new double[]{pose[ArcanePose.W], 0, -pose[ArcanePose.AR + 2] * 0.7D};
		r[model.bone("halo")] = new double[]{0, 0, age * (boss.isEnraged() ? 5.0D : 2.0D)};
		double flare = pose[ArcanePose.FLARE];
		for (int i = 0; i < 8; i++){
			double q = Math.toRadians(i * 45), sx = Math.sin(q), cz = Math.cos(q);
			for (int j = 0; j < 3; j++){
				double wave = (2.5D + 2.5D * j) * Math.sin(age * 0.10D - j * 0.9D + i * 0.8D), out = flare * (0.55D + 0.25D * j) + wave;
				// out from the middle whatever side it hangs on, and away from where he goes
				r[model.bone("skirt" + i + "abc".charAt(j))] = new double[]{-out * cz + (6 + 5 * j) * ahead, 0, out * sx + (6 + 5 * j) * -aside};
			}
		}
		for (int s = 0; s < 2; s++) for (int j = 0; j < 4; j++)
			r[model.bone("tail" + "LR".charAt(s) + "abcd".charAt(j))] = new double[]{9 + 0.5D * flare + 7 * Math.sin(age * 0.09D - j * 0.8D + s * 1.4D) + 12 * ahead, 0, (s == 0 ? 1 : -1) * (3 + flare * 0.18D) + 5 * Math.sin(age * 0.07D - j * 0.7D + s * 2) - 8 * aside};
		double open = boss.isIllusion() ? 0 : pose[ArcanePose.OPEN];
		if (death > 60) open = 1;
		r[model.bone("book")] = new double[]{-14 + 3 * breath, 14 * Math.sin(age * 0.05D), 0};
		// the pages look at whoever is before him; closed, the covers meet
		r[model.bone("coverL")] = new double[]{-14 + 3 * breath, 14 * Math.sin(age * 0.05D) + (open < 0.5D ? -86 + 132 * open : -20 - 6 * breath) , 0};
		r[model.bone("coverR")] = new double[]{-14 + 3 * breath, 14 * Math.sin(age * 0.05D) + (open < 0.5D ? 86 - 132 * open : 20 + 6 * breath), 0};
		return r;
	}

	private static double eyes(BossActions action, double tick, boolean dying, double death){
		if (dying) return death < 4 ? 1.0D : Math.max(0.15D, 1.0D - death / 40.0D);
		if (action == BossActions.RISING) return tick < 78 ? 0.0D : 1.0D;
		if (action == BossActions.STAGGERED) return ((int)tick & 3) < 2 ? 0.25D : 0.6D;
		return 1.0D;
	}

	/** How torn he is: 0 whole, 1 light in every seam. */
	private static double rage(EntityArcaneGuardian boss, BossActions action, double tick, boolean dying, double death){
		if (dying) return 0.4D + GuardianShapes.clamp(death / 70.0D);
		if (action == BossActions.ENRAGING) return tick < ArcaneRules.ENRAGE_BURST ? 0.9D * tick / ArcaneRules.ENRAGE_BURST : 1.3D - 0.5D * GuardianShapes.clamp((tick - 38) / 16.0D);
		return (boss.isEnraged() ? 0.7D : 0.35D * (1.0D - boss.getHealth() / Math.max(1.0F, boss.getMaxHealth()))) + (action == BossActions.STAGGERED ? 0.3D : 0);
	}

	private static float[] pose(EntityArcaneGuardian boss, BossActions action, double tick, boolean dying, double death, double age, float partial, boolean real){
		float[] wanted = dying ? ArcanePose.dying(death) : ArcanePose.of(action, tick);
		if (!real) return wanted;
		if (!dying && action == BossActions.IDLE){
			float head = MathHelper.wrapAngleTo180_float(boss.rotationYawHead - boss.bodyYaw);
			wanted[ArcanePose.HY] = -Math.max(-50, Math.min(50, head));
			wanted[ArcanePose.HX] += Math.max(-30, Math.min(30, boss.rotationPitch));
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
		look.now = t >= 1 ? wanted : ArcanePose.mix(look.from, wanted, GuardianShapes.smooth(t));
		return look.now;
	}

	// ---------------------------------------------------------------- being written and unwritten

	/** When a piece finds its place, in ticks since he began to appear. */
	private static double snaps(int i){
		return FIRST + (LAST - FIRST) * order[i];
	}

	/** A piece comes down a spiral, flat as a page, and turns into its place. */
	private static double[] written(double[] place, int i, double tick, double x, double y, double z){
		double k = GuardianShapes.smooth((tick - snaps(i)) / SNAP);
		if (k >= 1) return place;
		if (k <= 0) return GuardianShapes.scaled(place, 0);
		double a = GuardianShapes.hash(21, i, 1) * Math.PI * 2 + (1 - k) * 2.6D, r = 4.5D * (1 - k) * (1 - k);
		double[] out = place.clone();
		out[3] = out[7] = out[11] = 0;
		out = GuardianShapes.scaled(GuardianShapes.times(GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(0, 0, 0), 1, (1 - k) * 260), 0, (1 - k) * 140), out), GuardianShapes.overshoot(k));
		out[3] = place[3] + Math.cos(a) * r;
		out[7] = place[7] + 2.4D * (1 - k);
		out[11] = place[11] + Math.sin(a) * r;
		return out;
	}

	/** Dying: the staff breaks and falls, the cloth goes from the hem up, and what is left is drawn into the book. */
	private static double[] unwritten(double[] place, int i, double death, double[] middle){
		GuardianModel.Box box = model.boxes.get(i);
		double[] out = place.clone();
		if (part[i] == STAFF){
			double since = death - 26;
			if (since <= 0) return place;
			double k = GuardianShapes.clamp(since / 22.0D), side = GuardianShapes.hash(5, i, 1) - 0.5D;
			out[3] = out[7] = out[11] = 0;
			out = GuardianShapes.scaled(GuardianShapes.times(GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(0, 0, 0), 2, side * since * 11), 0, since * 6 * side), out), 1 - GuardianShapes.easeIn((since - 14) / 22.0D));
			out[3] = place[3] + side * 1.6D * k;
			out[7] = place[7] + (box.y > 45 ? 0.7D : 0.2D) * Math.sin(Math.PI * k) - 1.7D * k * k;
			out[11] = place[11] + (GuardianShapes.hash(5, i, 2) - 0.5D) * 1.6D * k;
			return out;
		}
		double start = part[i] == BOOK ? 97 : part[i] == CROWN ? 46 : 58 + 30 * GuardianShapes.clamp(box.y / 66.0D) + 6 * GuardianShapes.hash(5, i, 3), k = (death - start) / (part[i] == BOOK ? 10.0D : 9.0D);
		if (k <= 0) return place;
		if (k >= 1) return GuardianShapes.scaled(place, 0);
		double e = GuardianShapes.easeIn(k);
		out[3] = out[7] = out[11] = 0;
		out = GuardianShapes.scaled(GuardianShapes.times(GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(0, 0, 0), 1, 200 * k), 0, 120 * k), out), 1 - e);
		double far = part[i] == BOOK ? 0 : 0.9D * Math.sin(Math.PI * k), a = GuardianShapes.hash(5, i, 4) * Math.PI * 2;
		out[3] = GuardianShapes.lerp(place[3], middle[0], e * 0.5D) + Math.cos(a) * far;
		out[7] = place[7] + 1.4D * e;
		out[11] = GuardianShapes.lerp(place[11], middle[2], e * 0.5D) + Math.sin(a) * far;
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

	/** A soft star over the core, the head of the staff and the eyes. */
	private static void halos(Tessellator t, double[][] at, float[] light, float[] ward, double beat, BossActions action, double tick, boolean dying, double death){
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
				boolean staff = part[i] == STAFF;
				s = (staff ? 0.85D : 0.6D) * beat * shown;
				if (staff && !dying){
					if (action == BossActions.BEAM) s += 1.6D * GuardianShapes.clamp(tick / ArcaneRules.BEAM_FIRE) * (tick < ArcaneRules.BEAM_STOP ? 1 : 0);
					if (action == BossActions.VOLLEY && tick < ArcaneRules.VOLLEY_FIRST) s += 1.1D * tick / ArcaneRules.VOLLEY_FIRST;
				}
				if (dying && !staff) s += 2.6D * GuardianShapes.easeIn((death - 40) / 60.0D);
				off = 0.25D;
				GuardianDraw.colour(t, ward, 0.2D, 0.75D);
			}else{
				double on = eyes(action, tick, dying, death);
				if (on < 0.3D) continue;
				// the glint as they open
				s = 0.42D + (action == BossActions.RISING ? 2.4D * Math.max(0, 1 - Math.abs(tick - 80) / 4.0D) : 0) + (action == BossActions.COUNTER ? 0.25D : 0);
				GuardianDraw.colour(t, light, 0.35D, 0.85D * on);
			}
			GuardianDraw.sprite(t, view, p[3] + n[0] * off, p[7] + n[1] * off, p[11] + n[2] * off, s, 0);
		}
		t.draw();
	}

	/** His ward: three cards around him with the essence of its element. Each is worth two points, and cracks before it goes. */
	private static void cards(Tessellator t, EntityArcaneGuardian boss, double x, double y, double z, double age, double thin){
		Affinity ward = boss.getWard();
		float[] tint = tint(ward);
		int left = boss.wardLeft();
		IIcon icon = ward.representItem == null ? null : ward.representItem.getIconFromDamage(ward.representMeta);
		GL11.glDisable(GL11.GL_CULL_FACE);
		for (int i = 0; i < 3; i++){
			int points = Math.min(2, left - i * 2);
			if (points <= 0) continue;
			double a = Math.toRadians(age * 2.6D + i * 120), r = 1.75D, cx = x + Math.cos(a) * r * thin, cy = y + 2.0D + 0.16D * Math.sin(age * 0.1D + i * 2), cz = z + Math.sin(a) * r;
			double[] side = {-Math.sin(a), 0, Math.cos(a)}, up = {0, 1, 0};
			double flicker = points == 1 ? 0.55D + 0.45D * GuardianShapes.hash((long)(age / 2), i, 1) : 1.0D;
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GuardianDraw.normal();
			t.startDrawingQuads();
			t.setColorRGBA_F(0.07F, 0.03F, 0.13F, 0.80F);
			quad(t, cx, cy, cz, side, up, 0.32D, 0.48D);
			t.draw();
			GuardianDraw.additive();
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.15D, 0.95D * flicker);
			frame(t, cx, cy, cz, side, up, 0.32D, 0.48D, 0.035D);
			GuardianDraw.colour(t, tint, 0.0D, 0.35D * flicker);
			frame(t, cx, cy, cz, side, up, 0.40D, 0.56D, 0.08D);
			if (points == 1){
				// it is about to break
				GuardianDraw.colour(t, tint, 0.8D, 0.95D);
				double[][] c = {{-0.30D, 0.40D}, {-0.05D, 0.12D}, {-0.12D, -0.06D}, {0.14D, -0.20D}, {0.28D, -0.46D}};
				for (int j = 1; j < c.length; j++) GuardianDraw.line(t, spot(cx, cy, cz, side, c[j - 1]), spot(cx, cy, cz, side, c[j]), 0.022D, 0.012D);
			}
			t.draw();
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			if (icon == null) continue;
			bind(TextureMap.locationItemsTexture);
			GuardianDraw.normal();
			t.startDrawingQuads();
			t.setColorRGBA_F(1, 1, 1, (float)flicker);
			double s = 0.24D;
			t.addVertexWithUV(cx - side[0] * s, cy - s, cz - side[2] * s, icon.getMinU(), icon.getMaxV());
			t.addVertexWithUV(cx + side[0] * s, cy - s, cz + side[2] * s, icon.getMaxU(), icon.getMaxV());
			t.addVertexWithUV(cx + side[0] * s, cy + s, cz + side[2] * s, icon.getMaxU(), icon.getMinV());
			t.addVertexWithUV(cx - side[0] * s, cy + s, cz - side[2] * s, icon.getMinU(), icon.getMinV());
			t.draw();
		}
	}

	private static double[] spot(double x, double y, double z, double[] side, double[] at){
		return new double[]{x + side[0] * at[0], y + at[1], z + side[2] * at[0]};
	}

	private static void quad(Tessellator t, double x, double y, double z, double[] a, double[] b, double w, double h){
		t.addVertex(x - a[0] * w - b[0] * h, y - a[1] * w - b[1] * h, z - a[2] * w - b[2] * h);
		t.addVertex(x + a[0] * w - b[0] * h, y + a[1] * w - b[1] * h, z + a[2] * w - b[2] * h);
		t.addVertex(x + a[0] * w + b[0] * h, y + a[1] * w + b[1] * h, z + a[2] * w + b[2] * h);
		t.addVertex(x - a[0] * w + b[0] * h, y - a[1] * w + b[1] * h, z - a[2] * w + b[2] * h);
	}

	/** Four bars just inside of a rectangle. b is up. */
	private static void frame(Tessellator t, double x, double y, double z, double[] a, double[] b, double w, double h, double thick){
		double k = thick / 2;
		quad(t, x, y + h - k, z, a, b, w, k);
		quad(t, x, y - h + k, z, a, b, w, k);
		quad(t, x + a[0] * (w - k), y, z + a[2] * (w - k), a, b, k, h - thick);
		quad(t, x - a[0] * (w - k), y, z - a[2] * (w - k), a, b, k, h - thick);
	}

	/** Dark flames behind him, twelve drawings a second. */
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
		int n = AMCore.config.LowGFX() ? 11 : 23;
		float[] ink = {0.10F, 0.02F, 0.16F};
		for (int layer = 0; layer < 2; layer++){
			t.startDrawingQuads();
			for (int i = 0; i < n; i++){
				double k = i / (n - 1.0D) * 2 - 1, r1 = GuardianShapes.hash(frame, i, layer), r2 = GuardianShapes.hash(frame / 2, i, layer + 5);
				double side = k * 1.5D, foot = 0.3D + 3.0D * Math.sqrt(Math.max(0, 1 - k * k)) * GuardianShapes.hash(9, i, 1), tall = (1.3D + 1.7D * r1) * (1.15D - 0.45D * Math.abs(k)) * (layer == 0 ? 1.0D : 0.68D) * strength;
				GuardianDraw.colour(t, layer == 0 ? light : ink, 0, (layer == 0 ? 0.60D : 0.85D) * strength);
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
}

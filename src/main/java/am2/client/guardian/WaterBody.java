package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.EntityWaterGuardian;
import am2.bosses.water.WaterRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.MathHelper;
import org.lwjgl.opengl.GL11;

/**
 * Draws the Water Guardian: a lantern of water with a bell for a head, a dark mask with two lights in it, hair of
 * tentacles, and the golden ring it always wore. Nothing of it is a picture or a model: it is poured anew for every
 * frame, so it can melt, freeze, and at the end become one drop.
 */
public final class WaterBody {
	/** Its blue, the green of its second phase, the pale of its foam, and its eyes when it is angry. */
	static final float[] BLUE = {0.16F, 0.62F, 1.00F}, GREEN = {0.06F, 0.95F, 0.76F}, PALE = {0.75F, 0.95F, 1.00F}, CORAL = {1.00F, 0.34F, 0.28F};
	private static final int LEAST = 9 << 4;
	private static final double BLEND = 4.0D;
	/** The bell: the middle of it, and how wide and how high it is. */
	private static final double BELL = 2.68D, WIDE = 0.64D, HIGH = 0.60D;
	/** Dying: it becomes a ball around this height. */
	static final double BALL = 2.0D;

	private static final class Look {
		BossActions action;
		float[] from, now;
		double at, time, last;
		boolean dying;
	}

	private WaterBody(){}

	static float[] tint(EntityWaterGuardian boss){
		return boss != null && boss.isEnraged() ? GREEN : BLUE;
	}

	static float[][] tones(EntityWaterGuardian boss){
		return boss != null && boss.isEnraged() ? WaterMesh.ABYSS : WaterMesh.SEA;
	}

	static float[][] mix(float[][] a, float[][] b, double k){
		if (k <= 0) return a;
		if (k >= 1) return b;
		float[][] out = new float[a.length][];
		for (int i = 0; i < out.length; i++) out[i] = GuardianDraw.mix(a[i], b[i], k);
		return out;
	}

	public static void render(EntityWaterGuardian boss, double x, double y, double z, float yaw, float partial){
		boolean real = boss.addedToChunk, frozen = real && boss.isFrozen(), dying = real && boss.getHealth() <= 0;
		double age = boss.ticksExisted + partial, tick = real ? boss.getTicksInCurrentAction() + partial : 0, death = dying ? Math.max(0.0D, boss.getDyingTicks() - 1 + partial) : 0;
		BossActions action = real ? boss.getCurrentAction() : BossActions.IDLE;
		if (dying && death >= WaterRules.DIE_BURST) return;
		Look look = look(boss, action, tick, dying, death, age, real, frozen);
		float[] pose = look.now;
		double melt = pose[WaterPose.MELT];
		if (boss.isClone()) melt = Math.max(melt, 1 - GuardianShapes.overshoot((age - 1) / 8.0D));
		if (melt > 0.97D) return;
		double time = look.time / 20.0D;
		double turn = (real ? boss.prevBodyYaw + MathHelper.wrapAngleTo180_float(boss.bodyYaw - boss.prevBodyYaw) * partial : yaw) + (frozen ? 0 : WaterPose.turn(action, tick));
		float[][] tones = mix(WaterMesh.SEA, WaterMesh.ABYSS, !boss.isEnraged() ? 0 : action == BossActions.ENRAGING ? (tick - 12) / 22.0D : 1);
		if (frozen) tones = WaterMesh.ICE;
		else if (real && boss.isChilled()) tones = mix(tones, WaterMesh.ICE, 0.35D);
		if (dying) tones = mix(tones, WaterMesh.SEA, death / 60.0D);

		// ---- all of its water
		double shiver = action == BossActions.ENRAGING && tick < WaterRules.ENRAGE_BURST ? 0.05D * tick / 34.0D : dying && death > 30 ? 0.035D : real && boss.isChilled() && !frozen ? 0.015D : 0;
		double[] body = GuardianShapes.at(x + GuardianBits.jitter(shiver), y + pose[WaterPose.Y] + (melt > 0.3D ? 0 : 0.07D * Math.sin(time * 1.7D)), z + GuardianBits.jitter(shiver));
		body = GuardianShapes.turned(body, 1, -turn);
		final double[] foot = {body[3], y, body[11]}, middle = {body[3], y + BALL, body[11]};
		final double m = melt, ball = dying ? GuardianShapes.smooth((death - 46) / 26.0D) : 0, wave = time, r = 1.05D - 0.6D * GuardianShapes.easeIn((death - 74) / 28.0D);
		body = GuardianShapes.turned(body, 0, pose[WaterPose.LEAN]);
		WaterMesh mesh = new WaterMesh();
		if (m != 0 || ball > 0) mesh.bend = new WaterMesh.Bend(){
			@Override
			public void bend(double[] p){
				if (m != 0){
					double high = p[1] - foot[1], out = 1 + Math.max(0, m) * (0.5D + 0.35D * Math.sin(high * 4 + wave * 9));
					p[0] = foot[0] + (p[0] - foot[0]) * out;
					p[1] = foot[1] + high * (1 - m);
					p[2] = foot[2] + (p[2] - foot[2]) * out;
				}
				if (ball > 0){
					double[] d = GuardianShapes.unit(new double[]{p[0] - middle[0], p[1] - middle[1], p[2] - middle[2]});
					double q = r * (1 + 0.10D * Math.sin(d[0] * 5 + wave * 11) * Math.sin(d[1] * 4 - wave * 8));
					for (int i = 0; i < 3; i++) p[i] += (middle[i] + d[i] * q - p[i]) * ball;
				}
			}
		};
		double[] head = GuardianShapes.moved(GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.moved(body, 0, 2.15D, 0), 1, real && action == BossActions.IDLE && !dying ? -Math.max(-55, Math.min(55, MathHelper.wrapAngleTo180_float(boss.rotationYawHead - boss.bodyYaw))) : 0), 0, pose[WaterPose.HEAD] - pose[WaterPose.LEAN] * 0.6D), 0, -2.15D, 0);
		double pulse = 1 + 0.035D * Math.sin(time * 2.6D);
		torso(mesh, body, pose, time);
		arm(mesh, body, 1, pose, time);
		arm(mesh, body, -1, pose, time);
		bell(mesh, head, pulse, pose, time, boss.isEnraged());
		double shown = 1 - ball;
		boolean eyes = !(action == BossActions.RISING && tick < WaterRules.RISE_FORM - 2) && ball < 0.4D;
		if (shown > 0.3D && melt < 0.5D){
			ring(mesh, body, time, boss.isClone() ? -1 : 1, shown);
			if (real && !dying) drops(mesh, boss, x, y + pose[WaterPose.Y], z, time);
		}

		// ---- drawing
		Tessellator t = Tessellator.instance;
		float bx = OpenGlHelper.lastBrightnessX, by = OpenGlHelper.lastBrightnessY;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_POLYGON_BIT);
		try {
			RenderHelper.disableStandardItemLighting();
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glDepthMask(false);
			GL11.glShadeModel(GL11.GL_SMOOTH);
			double[] core = GuardianShapes.apply(body, 0, 1.72D * (1 - melt), 0);
			if (ball > 0) for (int i = 0; i < 3; i++) core[i] = GuardianShapes.lerp(core[i], middle[i], ball);
			float[] light = frozen ? PALE : tint(boss);
			// its heart, seen through the water
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			double beat = frozen ? 0.5D : 0.85D + 0.15D * Math.sin(time * 5) + (dying ? 1.6D * GuardianShapes.easeIn(death / 100.0D) : 0);
			star(t, core, 1.25D * beat, light, 0.45D, 1.0D, time);
			star(t, core, 0.55D * beat, light, 1.0D, 1.0D, -time);
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, Math.max(LEAST, bx), by);
			double flash = boss.hurtTime > 0 && !dying ? 0.55D * (boss.hurtTime - partial) / 10.0D : dying ? 0.8D * GuardianShapes.easeIn((death - 84) / 20.0D) : 0;
			mesh.draw(t, tones, frozen ? 0.93D : 0.80D, 0.032D, time, flash);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			if (eyes) face(t, mesh, head, pulse, boss, action, tick, dying, death, frozen, time);
			GuardianDraw.additive();
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			star(t, core, 0.9D * beat, light, 0.2D, 0.35D, time);
			if (action == BossActions.VOLLEY || action == BossActions.BEAM && tick < WaterRules.DRAGON_FLY || action == BossActions.DOMAIN)
				for (int i = 0; i < 2; i++) star(t, GuardianShapes.apply(body, pose[WaterPose.L + 3 * i], pose[WaterPose.L + 3 * i + 1], pose[WaterPose.L + 3 * i + 2]), 0.7D + 0.2D * Math.sin(time * 20 + i), light, 0.5D, 0.8D, time * 3);
		} finally {
			GL11.glPopAttrib();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, bx, by);
			GL11.glColor4f(1, 1, 1, 1);
			RenderHelper.enableStandardItemLighting();
		}
	}

	private static void star(Tessellator t, double[] p, double size, float[] tint, double white, double alpha, double turn){
		GuardianDraw.additive();
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		Minecraft.getMinecraft().getTextureManager().bindTexture(GuardianDraw.STAR);
		t.startDrawingQuads();
		GuardianDraw.colour(t, tint, white, alpha);
		GuardianDraw.sprite(t, GuardianDraw.view(), p[0], p[1], p[2], size, turn);
		t.draw();
	}

	private static Look look(EntityWaterGuardian boss, BossActions action, double tick, boolean dying, double death, double age, boolean real, boolean frozen){
		float[] wanted = dying ? WaterPose.dying(death) : WaterPose.of(action, tick);
		Look look = real && boss.look instanceof Look ? (Look)boss.look : null;
		if (look == null){
			look = new Look();
			look.action = action;
			look.dying = dying;
			look.from = look.now = wanted;
			look.at = age - BLEND;
			look.time = look.last = age;
			if (real) boss.look = look;
			return look;
		}
		// ice does not move, and neither does its time
		double passed = Math.max(0, Math.min(5, age - look.last));
		look.last = age;
		if (frozen){
			look.action = action;
			look.from = look.now;
			look.at = age;
			return look;
		}
		look.time += passed;
		if (look.action != action || look.dying != dying){
			look.action = action;
			look.dying = dying;
			look.from = look.now;
			look.at = age;
		}
		double k = (age - look.at) / BLEND;
		look.now = k >= 1 ? wanted : WaterPose.mix(look.from, wanted, GuardianShapes.smooth(k));
		return look;
	}

	// ---------------------------------------------------------------- its parts

	/** From its neck to the hem, which never stands still. */
	private static void torso(WaterMesh mesh, double[] body, float[] pose, double time){
		double[] high = {0.10D, 0.42D, 0.78D, 1.10D, 1.38D, 1.66D, 1.92D, 2.08D, 2.24D}, wide = {0.62D, 0.60D, 0.50D, 0.40D, 0.33D, 0.42D, 0.50D, 0.34D, 0.20D};
		int n = high.length, sides = 16;
		double flare = pose[WaterPose.FLARE];
		double[][][] rings = new double[n + 1][sides][];
		for (int i = 0; i <= n; i++) for (int j = 0; j < sides; j++){
			// around by its left: +z is ahead
			double a = Math.PI * 2 * j / sides;
			// the first ring is the inside of the hem
			int k = Math.max(0, i - 1);
			double low = Math.max(0, 1 - high[k] / 1.2D), sway = low * (0.10D * Math.sin(a * 3 + time * 4 - k) + 0.05D * Math.sin(a * 5 - time * 6));
			double r = i == 0 ? 0.05D : wide[k] * (1 + 0.8D * flare * low) + sway, h = i == 0 ? 0.55D : high[k] + low * (0.16D * Math.sin(a * 4 + time * 5) + 0.35D * flare);
			rings[i][j] = GuardianShapes.apply(body, Math.sin(a) * r * 1.08D, h, Math.cos(a) * r * 0.86D);
		}
		mesh.loft(rings, WaterMesh.WATER, 0);
		// streams that hang below the hem
		for (int i = 0; i < 7; i++){
			double a = Math.PI * 2 * (i + 0.5D) / 7, out = 0.5D + 0.42D * flare, len = 0.55D + 0.2D * GuardianShapes.hash(3, i, 1);
			double[][] c = new double[6][];
			double[] r = {0.16D, 0.15D, 0.12D, 0.09D, 0.05D, 0};
			for (int j = 0; j < 6; j++){
				double k = j / 5.0D, s = 0.14D * k * Math.sin(time * 5 - j * 0.9D + i * 1.7D), d = out + k * (0.12D + 0.5D * flare);
				c[j] = new double[]{Math.sin(a) * d + Math.cos(a) * s, 0.42D + 0.32D * flare - len * k, Math.cos(a) * d - Math.sin(a) * s};
			}
			mesh.tube(body, c, r, 6, 1, WaterMesh.WATER, i);
		}
		// a collar of foam over its shoulders
		double[][] c = new double[17][];
		double[] r = new double[17];
		for (int i = 0; i <= 16; i++){
			double a = Math.PI * 2 * i / 16;
			c[i] = new double[]{Math.sin(a) * 0.47D, 2.0D + 0.05D * Math.sin(a * 4 + time * 3), Math.cos(a) * 0.40D};
			r[i] = 0.075D + 0.025D * Math.sin(a * 6 + time * 4);
		}
		mesh.tube(body, c, r, 6, 1, WaterMesh.FOAM, 0);
	}

	/** One arm, from its shoulder to a hand that ends in three claws of foam. */
	private static void arm(WaterMesh mesh, double[] body, int side, float[] pose, double time){
		int p = side > 0 ? WaterPose.L : WaterPose.R;
		double[] a = {side * 0.44D, 1.93D, 0}, d = {pose[p] + 0.03D * Math.sin(time * 2 + side), pose[p + 1] + 0.05D * Math.sin(time * 1.7D + side * 2), pose[p + 2]};
		double[] mid = {(a[0] + d[0]) / 2 + side * 0.34D, (a[1] + d[1]) / 2 - 0.22D, (a[2] + d[2]) / 2 - 0.30D};
		int n = 10;
		double[][] c = new double[n][];
		double[] r = new double[n];
		for (int i = 0; i < n; i++){
			double k = i / (n - 1.0D), q = 1 - k;
			c[i] = new double[3];
			for (int j = 0; j < 3; j++) c[i][j] = q * q * a[j] + 2 * q * k * mid[j] + k * k * d[j];
			// thin at the elbow, a wide sleeve before the hand
			r[i] = i == 0 || i == n - 1 ? 0.05D : 0.15D - 0.05D * Math.sin(Math.PI * k) + 0.10D * Math.exp(-Math.pow((k - 0.80D) / 0.12D, 2)) + 0.015D * Math.sin(k * 14 - time * 9);
		}
		mesh.tube(body, c, r, 8, 1, WaterMesh.WATER, side);
		double[] f = GuardianShapes.unit(new double[]{d[0] - mid[0], d[1] - mid[1], d[2] - mid[2]}), s = GuardianShapes.unit(GuardianShapes.cross(f, new double[]{0.2D, 1, 0.1D}));
		for (int i = -1; i <= 1; i++){
			double[][] claw = new double[4][];
			for (int j = 0; j < 4; j++){
				double k = j / 3.0D, out = i * (0.05D + 0.13D * k), far = -0.05D + 0.40D * k;
				claw[j] = new double[]{d[0] + f[0] * far + s[0] * out, d[1] + f[1] * far + s[1] * out - 0.10D * k * k, d[2] + f[2] * far + s[2] * out};
			}
			mesh.tube(body, claw, new double[]{0.07D, 0.075D, 0.05D, 0}, 5, 1, WaterMesh.FOAM, 0);
		}
	}

	/** Its head: a bell, a crown of thrown water, two fins, and hair that hangs from the rim. */
	private static void bell(WaterMesh mesh, double[] head, double pulse, float[] pose, double time, boolean enraged){
		int n = 9, sides = 16;
		double[][][] rings = new double[n + 2][sides][];
		for (int j = 0; j < sides; j++){
			double a = Math.PI * 2 * j / sides, frill = 0.03D * Math.sin(a * 8 + time * 5);
			rings[0][j] = GuardianShapes.apply(head, Math.sin(a) * 0.10D, BELL - 0.34D, Math.cos(a) * 0.10D);
			rings[1][j] = GuardianShapes.apply(head, Math.sin(a) * (0.56D * pulse + frill), BELL - 0.36D + frill, Math.cos(a) * (0.56D * pulse + frill));
			for (int i = 0; i < n; i++) rings[i + 2][j] = on(head, spot(a, Math.toRadians(-26 + 116.0D * i / (n - 1)), pulse, 1));
		}
		mesh.loft(rings, WaterMesh.WATER, 1);
		for (int i = 0; i < 7; i++){
			// tall ones at the sides of its brow
			double a = Math.PI * 2 * (i + 0.5D) / 7, tall = (enraged ? 0.72D : 0.48D) * (0.75D + 0.25D * Math.cos(a * 2)) + 0.05D * Math.sin(time * 4 + i * 2);
			double[] foot = spot(a, Math.toRadians(52), pulse, 0.93D), tip = {foot[0] * 1.9D, foot[1] + tall, foot[2] * 1.9D - 0.12D};
			double[][] c = new double[5][];
			for (int j = 0; j < 5; j++){
				double k = j / 4.0D;
				c[j] = new double[]{GuardianShapes.lerp(foot[0], tip[0], k * k), GuardianShapes.lerp(foot[1], tip[1], k), GuardianShapes.lerp(foot[2], tip[2], k * k)};
			}
			mesh.tube(head, c, new double[]{0.13D, 0.12D, 0.085D, 0.05D, 0}, 6, 1, WaterMesh.WATER, i);
		}
		for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 3; i++){
			double len = 0.62D - 0.12D * i, up = 0.62D - 0.42D * i + 0.08D * Math.sin(time * 2 + s);
			double[] foot = {s * 0.56D, BELL + 0.12D - 0.13D * i, -0.08D};
			double[][] c = new double[4][];
			for (int j = 0; j < 4; j++) c[j] = new double[]{foot[0] + s * len * j / 3.0D, foot[1] + up * len * j / 3.0D, foot[2] - 0.45D * len * j * j / 9.0D};
			mesh.tube(head, c, new double[]{0.10D, 0.095D, 0.06D, 0}, 6, 0.45D, i == 0 ? WaterMesh.FOAM : WaterMesh.WATER, i);
		}
		double fly = pose[WaterPose.HAIR];
		for (int i = 0; i < 9; i++){
			// none before its face
			double a = Math.toRadians(62 + 236.0D * i / 8), len = 1.45D + 0.45D * GuardianShapes.hash(5, i, 1);
			int m = 9;
			double[][] c = new double[m][];
			double[] r = new double[m];
			for (int j = 0; j < m; j++){
				double k = j / (m - 1.0D), out = 0.52D + 0.30D * k + fly * 0.95D * k, s = 0.20D * k * Math.sin(time * 3.4D - j * 0.75D + i * 1.3D);
				c[j] = new double[]{Math.sin(a) * out + Math.cos(a) * s, BELL - 0.30D - len * k * (1 - 0.45D * Math.min(1, fly)) + 0.35D * fly * Math.sin(k * 2), Math.cos(a) * out - Math.sin(a) * s};
				r[j] = j == m - 1 ? 0 : 0.105D * (1 - 0.65D * k) + 0.022D * Math.sin(j * 1.9D - time * 8);
			}
			mesh.tube(head, c, r, 6, 1, WaterMesh.WATER, i * 0.7D);
		}
	}

	/** A place on the bell: around from the front, and up. */
	private static double[] spot(double a, double up, double pulse, double grow){
		double r = Math.cos(up) * WIDE * pulse * grow;
		return new double[]{Math.sin(a) * r, BELL + Math.sin(up) * HIGH * grow, Math.cos(a) * r};
	}

	private static double[] on(double[] m, double[] p){
		return GuardianShapes.apply(m, p[0], p[1], p[2]);
	}

	/** The golden ring it always wore. That of a copy turns the other way. */
	private static void ring(WaterMesh mesh, double[] body, double time, int way, double shown){
		double[] at = GuardianShapes.scaled(GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.moved(body, 0, 1.22D, 0), 2, 9 * Math.sin(time * 0.9D)), 0, 10 + 5 * Math.sin(time * 0.7D)), shown);
		double[][] c = new double[25][];
		double[] r = new double[25];
		for (int i = 0; i <= 24; i++){
			double a = Math.PI * 2 * i / 24;
			c[i] = new double[]{Math.sin(a) * 1.02D, 0, Math.cos(a) * 1.02D};
			r[i] = 0.035D;
		}
		mesh.tube(at, c, r, 4, 1, WaterMesh.GOLD, 0);
		for (int i = 0; i < 4; i++){
			double a = way * time * 1.45D + i * Math.PI / 2, s = Math.sin(a) * 1.02D, k = Math.cos(a) * 1.02D;
			mesh.tube(at, new double[][]{{s, -0.27D, k}, {s, -0.02D, k}, {s, 0.10D, k}, {s, 0.24D, k}}, new double[]{0, 0.11D, 0.10D, 0}, 4, 1, WaterMesh.GOLD, 0);
			// a small fin behind each shows which way it goes
			double b = a - way * 0.20D, e = a - way * 0.46D;
			mesh.tube(at, new double[][]{{s, 0.02D, k}, {Math.sin(b) * 1.04D, 0.04D, Math.cos(b) * 1.04D}, {Math.sin(e) * 1.06D, 0.10D, Math.cos(e) * 1.06D}}, new double[]{0.09D, 0.07D, 0}, 5, 0.6D, WaterMesh.FOAM, 0);
		}
	}

	/** What is left of its flow: whole drops around it, and one that shrinks. */
	private static void drops(WaterMesh mesh, EntityWaterGuardian boss, double x, double y, double z, double time){
		int flow = boss.getFlow();
		for (int i = 0; i < WaterRules.drops(flow); i++){
			double part = Math.min(1.0D, (flow - i * WaterRules.DROP) / (double)WaterRules.DROP), a = -time * 1.1D + i * Math.PI * 2 / 5, r = 1.62D;
			double[] d = {Math.sin(a), 0.25D * Math.cos(time * 2 + i), -Math.cos(a)};
			mesh.drop(x + Math.cos(a) * r, y + 1.95D + 0.18D * Math.sin(time * 2 + i * 1.3D), z + Math.sin(a) * r, GuardianShapes.unit(d), 0.10D + 0.09D * part, 1.0D, WaterMesh.WATER);
		}
	}

	// ---------------------------------------------------------------- its face

	/** A dark mask on the bell and two slanted lights in it. */
	private static void face(Tessellator t, WaterMesh mesh, double[] head, double pulse, EntityWaterGuardian boss, BossActions action, double tick, boolean dying, double death, boolean frozen, double time){
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GuardianDraw.normal();
		float[] ink = boss.isEnraged() ? WaterMesh.ABYSS[4] : WaterMesh.SEA[4], light = boss.isEnraged() ? CORAL : PALE;
		t.startDrawingQuads();
		t.setColorRGBA_F(ink[0], ink[1], ink[2], 0.93F);
		int n = 14;
		for (int i = 0; i < n; i++){
			double a = i * 2.0D / n - 1, b = (i + 1) * 2.0D / n - 1;
			patch(t, mesh, head, pulse, 54 * a, low(a), high(a), 54 * b, low(b), high(b), 1.035D);
		}
		t.draw();
		double open = dying ? Math.max(0.15D, 1 - death / 40.0D) : action == BossActions.STAGGERED ? frozen ? 0.6D : 0.35D : action == BossActions.RISING ? GuardianShapes.overshoot((tick - WaterRules.RISE_FORM + 2) / 5.0D) : Math.sin(time * 1.3D) > 0.985D ? 0.1D : 1;
		boolean angry = boss.isEnraged() || action == BossActions.CASTING;
		if (action == BossActions.CASTING) light = CORAL;
		for (int layer = 0; layer < 2; layer++){
			if (layer == 0) GuardianDraw.additive();
			else GuardianDraw.normal();
			t.startDrawingQuads();
			GuardianDraw.colour(t, light, layer == 0 ? 0 : 0.45D, layer == 0 ? 0.55D : 1);
			for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 6; i++){
				double a = i / 6.0D, b = (i + 1) / 6.0D, grow = layer == 0 ? 1.7D : 1;
				patch(t, mesh, head, pulse, s * (12 + 28 * a), eye(a, -1, open * grow, angry), eye(a, 1, open * grow, angry), s * (12 + 28 * b), eye(b, -1, open * grow, angry), eye(b, 1, open * grow, angry), layer == 0 ? 1.05D : 1.06D);
			}
			t.draw();
		}
		// two drops of light under them, as if painted
		t.startDrawingQuads();
		GuardianDraw.colour(t, light, 0.1D, 0.9D);
		for (int s = -1; s <= 1; s += 2) patch(t, mesh, head, pulse, s * 23, -15, -9, s * 27, -20, -9, 1.055D);
		t.draw();
	}

	private static double low(double k){
		return -20 + 26 * k * k + (Math.abs(k) < 0.2D ? -7 * (1 - Math.abs(k) / 0.2D) : 0);
	}

	private static double high(double k){
		return 24 - 8 * Math.pow(Math.abs(k), 3) - (Math.abs(k) < 0.25D ? 9 * (1 - Math.abs(k) / 0.25D) : 0);
	}

	/** The rim of an eye, in degrees up: k goes from the nose outward. */
	private static double eye(double k, int side, double open, boolean angry){
		double line = angry ? -2 + 16 * k : 1 + 8 * k;
		return line + side * open * (side > 0 && angry ? 4.5D : 8) * Math.pow(Math.sin(Math.PI * Math.pow(k, 0.8D)), 0.8D);
	}

	private static void patch(Tessellator t, WaterMesh mesh, double[] head, double pulse, double a, double lowA, double highA, double b, double lowB, double highB, double grow){
		double[][] at = {{a, lowA}, {b, lowB}, {b, highB}, {a, highA}};
		for (double[] c : at){
			double[] p = on(head, spot(Math.toRadians(c[0]), Math.toRadians(c[1]), pulse, grow));
			if (mesh.bend != null) mesh.bend.bend(p);
			t.addVertex(p[0], p[1], p[2]);
		}
	}
}

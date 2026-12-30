package am2.client.guardian;

import am2.AMCore;
import am2.bosses.BossActions;
import am2.bosses.EntityFireGuardian;
import am2.bosses.fire.FireRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import org.lwjgl.opengl.GL11;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws the Fire Guardian: a floating bust of molten rock with a tail, in an armour of black basalt, with the furnace of
 * his chest behind its grate. There is no file behind him: his boxes are the lines below, their skin is the stone, the
 * gold and the lava of the game, and all of his fire is FireInk. How much heat he has left is how bright he is.
 */
public final class FireBody {
	private static final int LEAST = 9 << 4;
	private static final double UNIT = FireRules.GIANT / 16.0D, BLEND = 4.0D, GROWN = 1.2D;
	static final int TAIL = 7;
	/** Ticks: when the first piece of him leaves the ground and when the last one is in its place. */
	static final double FIRST = 22.0D, LAST = 66.0D, SNAP = 9.0D;

	private static GuardianModel model;
	private static double[] order;

	private static final class Look {
		BossActions action;
		float[] from, now;
		double at, heat = 1;
		boolean dying;
	}

	/** Where a flame grows from: a bone, a point on it, how wide, how tall, and how much it leans back. */
	private static final class Root {
		final String bone;
		final double x, y, z, half, tall, back;

		Root(String bone, double x, double y, double z, double half, double tall, double back){
			this.bone = bone;
			this.x = x;
			this.y = y;
			this.z = z;
			this.half = half;
			this.tall = tall;
			this.back = back;
		}
	}

	private static final List<Root> ROOTS = new ArrayList<Root>();

	private FireBody(){}

	/** Of both sides: every L becomes an R, with x the other way. */
	static void both(StringBuilder s, String line){
		s.append(line).append('\n');
		String[] w = line.split(" ");
		StringBuilder r = new StringBuilder(w[0]);
		boolean box = w[0].equals("box");
		for (int i = 1; i < w.length; i++){
			String v = i < 3 && (box ? i == 1 : true) ? w[i].replace('L', 'R') : w[i];
			// the place, and the turns around y and z
			if (i == 3 || box && (i == 10 || i == 11)) v = String.valueOf(-Double.parseDouble(v));
			r.append(' ').append(v);
		}
		s.append(r).append('\n');
	}

	static GuardianModel build() throws IOException{
		StringBuilder s = new StringBuilder();
		s.append("bone hips - 0 27 0\nbone chest hips 0 33 0\nbone head chest 0 51 4\nbone jaw head 0 53 6\n");
		for (int i = 0; i < TAIL; i++) s.append("bone tail").append(i).append(i == 0 ? " hips" : " tail" + (i - 1)).append(" 0 ").append(27 - i * 5).append(" 0\n");
		both(s, "bone earL head 4 61 0");
		both(s, "bone armL chest 13 47 0");
		both(s, "bone foreL armL 15 37 0");
		both(s, "bone gripL foreL 15.5 21 2");
		both(s, "bone wingL chest 5 47 -7");
		// ---- the furnace: its fire, its grate, and what holds it
		s.append("box chest core 0 40 1.5 9 10 7 0 0 0\n");
		for (int i = -1; i <= 1; i++) s.append("box chest stone ").append(i * 2.8D).append(" 40 6.4 1.1 11 1.2 0 0 0\n");
		s.append("box chest gold 0 46 6.6 12 1.4 1.8 0 0 0\nbox chest gold 0 34.4 6.2 10 1.4 1.8 0 0 0\n");
		both(s, "box chest stone 7.4 40.5 0.5 5 14 12 0 0 -7");
		s.append("box chest stone 0 41 -5.5 15 15 4 -4 0 0\nbox chest stone 0 49 0 19 4.5 12 0 0 0\nbox chest gold 0 51.6 5.2 9 1.2 2 0 0 0\n");
		s.append("box hips crystal 0 31.5 0 9 6 7 0 0 0\nbox hips stone 0 28.5 0 12 3.6 9.5 0 0 0\nbox hips gold 0 28.5 5 4 4 1 0 0 45\nbox hips core 0 28.5 5.6 1.8 1.8 0.8 0 0 45\n");
		// spikes along his back
		for (int i = 0; i < 3; i++) s.append("box chest stone 0 ").append(47.5D - i * 5).append(" -9 2.4 6 2.4 -52 0 0\n");
		// ---- shoulders with horns
		both(s, "box armL stone 15 49.5 0 11 7.5 12.5 0 0 -10");
		both(s, "box armL gold 15.5 46 0 11.6 1.3 13.1 0 0 -10");
		both(s, "box armL stone 18.5 55 -1 4 6.5 4 -8 0 -24");
		both(s, "box armL stone 20.8 60 -1.8 2.6 6 2.6 -12 0 -20");
		both(s, "box armL crystal 22.4 64.2 -2.8 1.3 4 1.3 -16 0 -16");
		both(s, "box armL stone 15.5 54 4.6 3 5 3 20 0 -14");
		// ---- arms: molten, in great gauntlets
		both(s, "box armL crystal 14.6 42 0 5.6 11 5.6 0 0 0");
		both(s, "box foreL stone 15.5 31 0 9.6 13 9.6 0 0 0");
		both(s, "box foreL gold 15.5 37.4 0 10.8 1.7 10.8 0 0 0");
		both(s, "box foreL gold 15.5 25.2 0 10.4 1.4 10.4 0 0 0");
		both(s, "box foreL crystal 15.5 31.3 4.7 2.2 9 0.8 0 0 0");
		both(s, "box foreL crystal 20.2 31.3 0 0.8 9 2.2 0 0 0");
		both(s, "box foreL stone 17 38 -5.4 3 8 2.6 -22 0 -8");
		both(s, "box foreL stone 15.5 22 0 8 5.2 8.6 0 0 0");
		for (int i = -1; i <= 1; i++){
			both(s, "box gripL stone " + (15.5D + i * 2.7D) + " 18.6 2.8 2.1 4.4 2.3 -10 0 " + (-i * 6));
			both(s, "box gripL crystal " + (15.5D + i * 3.1D) + " 14.6 3.2 1.3 4.6 1.4 8 0 " + (-i * 6));
		}
		both(s, "box gripL stone 11.2 19.5 0.5 2 4.6 2.2 0 0 28");
		both(s, "box gripL crystal 9.8 16.2 1.2 1.2 3.6 1.3 0 0 14");
		// ---- the head: a snout, long ears, eyes that slant
		s.append("box head crystal 0 56.5 2.5 9.5 8.4 9 0 0 0\nbox head stone 0 61 1.6 10.6 2.6 9.4 5 0 0\nbox head stone 0 57 9.5 6.2 4 7.6 8 0 0\n");
		s.append("box head stone 0 59.4 7.4 3 2 9 20 0 0\nbox head gold 0 62.2 5.4 2.2 3 3 30 0 0\nbox head core 0 54.6 7.6 4.6 0.9 7 8 0 0\nbox head stone 0 57.4 -3.4 8.6 8 3.4 0 0 0\n");
		both(s, "box head stone 4.9 56 2 2 6 7 0 0 0");
		both(s, "box head eye 3.5 58.5 7 2.6 1.3 0.9 0 14 18");
		both(s, "box head stone 3.4 60 6.9 4.4 1.3 2 0 12 20");
		both(s, "box head gold 2.4 54 12 0.9 2.4 0.9 -8 0 0");
		s.append("box jaw stone 0 52.2 8.6 5.4 2 8.6 0 0 0\nbox jaw stone 0 51.4 13 2 3.4 1.6 20 0 0\n");
		both(s, "box jaw gold 1.9 53.6 11.8 0.8 1.8 0.8 0 0 0");
		both(s, "box earL stone 5 65 -1 3 8 2.2 -20 0 -14");
		both(s, "box earL crystal 5 65 0.2 1.5 6 0.8 -20 0 -14");
		both(s, "box earL stone 6.6 71 -3.4 1.9 6 1.6 -28 0 -14");
		// ---- the tail
		double[] wide = {9.4D, 8.6D, 7.6D, 6.4D, 5.0D, 3.6D, 2.2D};
		for (int i = 0; i < TAIL; i++){
			double w = wide[i], y = 27 - i * 5 - 2.5D;
			s.append("box tail").append(i).append(" crystal 0 ").append(y).append(" 0 ").append(w).append(" 5.6 ").append(w * 0.86D).append(" 0 0 0\n");
			if (i < 5) s.append("box tail").append(i).append(" stone 0 ").append(y + 0.8D).append(" ").append(w * 0.42D).append(" ").append(w * 0.86D).append(" 3.8 1.8 -10 0 0\n");
			if (i < 5) both(s, "box tail" + i + " stone " + w * 0.5D + " " + (y + 1) + " 0 1.6 3.4 " + w * 0.6D + " 0 0 8");
		}
		StringBuilder out = new StringBuilder();
		for (String line : s.toString().split("\n")){
			out.append(line);
			if (line.startsWith("box")) for (int i = 0; i < 24; i++) out.append(" 0");
			out.append('\n');
		}
		return GuardianModel.read(new BufferedReader(new StringReader(out.toString())));
	}

	private static void roots(){
		// the mane: from his brow down his back
		double[][] mane = {{0, 62.5D, -1, 4.6, 20, 0.35}, {3.6, 61.5D, -2, 4, 17, 0.5}, {-3.6, 61.5D, -2, 4, 17, 0.5}, {0, 60, -4.5, 4.6, 19, 0.9}, {4.2, 57, -4, 4, 15, 0.9}, {-4.2, 57, -4, 4, 15, 0.9}, {5, 53, -3, 3.6, 12, 0.7}, {-5, 53, -3, 3.6, 12, 0.7}};
		for (double[] m : mane) ROOTS.add(new Root("head", m[0], m[1], m[2], m[3], m[4], m[5]));
		for (int i = 0; i < 4; i++) ROOTS.add(new Root("chest", (i % 2 * 2 - 1) * 2.5D, 50 - i * 4.5D, -7, 4.6D, 15 - i, 1.0D));
		for (int s = -1; s <= 1; s += 2){
			char c = s > 0 ? 'L' : 'R';
			ROOTS.add(new Root("arm" + c, s * 16, 52, -4, 4.6D, 17, 0.5D));
			ROOTS.add(new Root("arm" + c, s * 11, 51, -4, 4, 14, 0.5D));
			ROOTS.add(new Root("fore" + c, s * 15.5D, 36, -4.5D, 4.4D, 15, 0.7D));
			ROOTS.add(new Root("fore" + c, s * 20, 34, -1, 3.4D, 12, 0.5D));
			ROOTS.add(new Root("fore" + c, s * 11.4D, 34, -1, 3, 10, 0.5D));
			// and before him, so that he burns from every side
			ROOTS.add(new Root("arm" + c, s * 17, 53, 5, 3.6D, 11, 0.1D));
			ROOTS.add(new Root("chest", s * 7.5D, 49, 6.5D, 2.8D, 9, -0.1D));
			ROOTS.add(new Root("fore" + c, s * 19.5D, 33, 4, 3.0D, 9, 0));
			ROOTS.add(new Root("fore" + c, s * 13, 25, 5.5D, 2.6D, 8, -0.1D));
			ROOTS.add(new Root("ear" + c, s * 7.2D, 73, -4.4D, 1.8D, 9, 0.5D));
		}
		for (int i = 0; i < TAIL; i++) for (int s = -1; s <= 1; s += 2) ROOTS.add(new Root("tail" + i, s * (4 - i * 0.45D), 25 - i * 5, -1, 3.6D - 0.15D * i, 10 + 0.5D * i, 0.4D));
		ROOTS.add(new Root("tail6", 0, -7, 0, 3.4D, 11, 0.4D));
		ROOTS.add(new Root("tail6", 0, -5, 0, 3, 9, 1.2D));
	}

	private static boolean ready(){
		if (model == null){
			try {
				model = build();
			} catch (IOException e){
				throw new IllegalStateException(e);
			}
			roots();
			order = new double[model.boxes.size()];
			for (int i = 0; i < order.length; i++){
				GuardianModel.Box b = model.boxes.get(i);
				// from the furnace outwards
				order[i] = GuardianShapes.clamp(Math.sqrt(b.x * b.x + (b.y - 40) * (b.y - 40)) / 42.0D) * 0.9D + 0.1D * GuardianShapes.hash(7, i, 1);
			}
		}
		return true;
	}

	// ---------------------------------------------------------------- drawing

	public static void render(EntityFireGuardian boss, double x, double y, double z, float yaw, float partial){
		if (!ready()) return;
		boolean real = boss.addedToChunk;
		double age = boss.ticksExisted + partial, tick = real ? boss.getTicksInCurrentAction() + partial : 0;
		BossActions action = real ? boss.getCurrentAction() : BossActions.IDLE;
		boolean dying = real && boss.getHealth() <= 0;
		double death = dying ? Math.max(0.0D, boss.getDyingTicks() - 1 + partial) : 0;
		if (dying && death >= FireRules.DIE_BURST) return;
		if (!dying && action == BossActions.SPINNING){
			if (FireRules.under(tick)) return;
			y += FireRules.diveHeight(tick);
		}
		if (!dying && action == BossActions.LEAPING){
			// the bird is drawn by FireScenes
			double land = tick - FireRules.length(action, boss.life(), false) + FireRules.FLY_LAND;
			if (tick >= FireRules.FLY_UP && land < 0) return;
			y += FireRules.FLY_HEIGHT * (land < 0 ? GuardianShapes.easeIn(tick / FireRules.FLY_UP) : 1 - GuardianShapes.smooth(land / FireRules.FLY_LAND));
		}
		if (!dying && action == BossActions.DOMAIN){
			// and so is the star he is in
			if (tick > 50 && tick < FireRules.NOVA_BURST + 4) return;
			y += (FireRules.NOVA_UP - 3.3D) * (tick < 60 ? GuardianShapes.smooth(tick / FireRules.NOVA_PULL) : 1 - GuardianShapes.smooth((tick - FireRules.NOVA_BURST - 6) / 18.0D));
		}
		boolean out = real && !dying && boss.isOut();
		Look look = look(boss, action, age, dying);
		double turn = real ? boss.prevBodyYaw + MathHelper.wrapAngleTo180_float(boss.bodyYaw - boss.prevBodyYaw) * partial : yaw;
		if (action == BossActions.SPINNING && !dying) turn += tick > FireRules.DIVE_UP && tick < FireRules.DIVE_IN ? 540 * GuardianShapes.smooth((tick - FireRules.DIVE_UP) / (FireRules.DIVE_IN - FireRules.DIVE_UP)) : tick >= FireRules.DIVE_OUT ? 360 * GuardianShapes.easeOut((tick - FireRules.DIVE_OUT) / 12.0D) : 0;
		float[] pose = pose(boss, look, action, tick, dying, death, age, real, out);
		int hue = real ? boss.fire(tick) : 0;
		float[] light = FireInk.light(hue);
		// ---- how hot he looks
		double heat = !real ? 1 : out ? 0 : 0.42D + 0.58D * boss.getHeat();
		if (action == BossActions.RISING) heat = tick < FireRules.RISE_BURST ? 0.35D * GuardianShapes.smooth((tick - 56) / 30.0D) : 1;
		if (action == BossActions.ENRAGING) heat = tick < FireRules.ENRAGE_BURST ? 0.9D * (1 - GuardianShapes.smooth(tick / 22.0D)) + 0.2D * GuardianShapes.smooth((tick - 26) / 14.0D) : 1;
		if (dying) heat = death < 8 ? 1 : 1 - 0.85D * GuardianShapes.smooth((death - 10) / 50.0D) + 0.8D * GuardianShapes.easeIn((death - 74) / 30.0D);
		look.heat += (heat - look.heat) * (action == BossActions.RISING || !real ? 1 : 0.12D);
		heat = GuardianShapes.clamp(look.heat);
		double beat = 0.88D + 0.12D * Math.sin(age * (0.16D + 0.2D * (1 - heat)));

		// ---- where everything is
		double shiver = action == BossActions.ENRAGING && tick < FireRules.ENRAGE_BURST ? 0.05D * tick / 30.0D : action == BossActions.LONG_CASTING && tick > FireRules.BREATH_FIRE && tick < FireRules.BREATH_STOP ? 0.02D : out && tick > FireRules.OUT_END - 26 ? 0.04D : dying && death > 70 ? 0.04D : 0;
		double[] body = GuardianShapes.at(x + shake(shiver), y + (pose[FirePose.Y] + (out ? 0 : 1.8D * Math.sin(age * 0.09D))) * UNIT + shake(shiver), z + shake(shiver));
		body = GuardianShapes.scaled(GuardianShapes.turned(body, 1, -turn), UNIT * (hue < 2 ? 1 : 1.0D + (GROWN - 1.0D) * (action == BossActions.ENRAGING ? GuardianShapes.overshoot((tick - FireRules.ENRAGE_BURST) / 10.0D) : 1)));
		body = GuardianShapes.moved(GuardianShapes.turned(GuardianShapes.moved(body, 0, 34, 0), 0, pose[FirePose.PITCH]), 0, -34, 0);
		double[][] bones = model.bones(body, turns(boss, pose, age, turn, real));
		int count = model.boxes.size();
		double[][] at = new double[count][];
		double[] furnace = GuardianShapes.apply(bones[model.bone("chest")], 0, 40, 1);
		for (int i = 0; i < count; i++){
			GuardianModel.Box box = model.boxes.get(i);
			at[i] = GuardianShapes.times(GuardianShapes.moved(bones[box.bone], box.x, box.y, box.z), box.turn);
			if (dying) at[i] = burnt(at[i], i, death, y);
			else if (action == BossActions.RISING) at[i] = forged(at[i], i, tick, x, y, z);
			else if (action == BossActions.ENRAGING) at[i] = ember(at[i], i, tick, furnace);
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
			GL11.glShadeModel(GL11.GL_SMOOTH);
			GL11.glCullFace(GL11.GL_BACK);
			GL11.glEnable(GL11.GL_CULL_FACE);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
			double flash = boss.hurtTime > 0 && !dying ? (boss.hurtTime - partial) / 10.0D : 0;
			// his own fire lights his armour
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, Math.max(LEAST + (int)(80 * heat), bx), by);
			boolean cold = heat < 0.2D;
			IIcon stone = cold ? Blocks.stone.getIcon(0, 0) : Blocks.coal_block.getIcon(0, 0), gold = Blocks.gold_block.getIcon(0, 0), dead = Blocks.stone.getIcon(0, 0);
			float[] rock = cold ? new float[]{0.50F, 0.47F, 0.49F} : new float[]{1.0F, 0.97F, 1.0F}, trim = GuardianDraw.mix(new float[]{0.34F, 0.30F, 0.27F}, hue == 0 ? new float[]{0.92F, 0.66F, 0.42F} : hue == 1 ? new float[]{0.80F, 0.78F, 0.82F} : new float[]{1.0F, 0.92F, 0.70F}, 0.25D + 0.75D * heat);
			float[] hurt = {1, 0.72F, 0.62F};
			t.startDrawingQuads();
			for (int i = 0; i < count; i++){
				GuardianModel.Box box = model.boxes.get(i);
				if (box.material == GuardianModel.STONE) sides(t, at[i], box, 0, stone, GuardianDraw.mix(rock, hurt, flash), light, 0.5D * heat, true);
				else if (box.material == GuardianModel.GOLD) sides(t, at[i], box, 0, gold, GuardianDraw.mix(trim, hurt, flash), light, 0.3D * heat, true);
				else if (heat < 0.2D) sides(t, at[i], box, 0, dead, new float[]{0.34F, 0.31F, 0.32F}, FireInk.EMBER, 2.4D * heat, true);
			}
			t.draw();
			// ink
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glCullFace(GL11.GL_FRONT);
			t.startDrawingQuads();
			for (int i = 0; i < count; i++) GuardianModel.sides(t, at[i], model.boxes.get(i), 0.36D, false, 0.07D + 0.28D * light[0] * heat * 0.6D, 0.03D + 0.10D * light[1] * heat, 0.04D + 0.25D * light[2] * heat * 0.6D, 1);
			t.draw();
			GL11.glCullFace(GL11.GL_BACK);
			// from here on it shines by itself
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			if (heat >= 0.2D){
				IIcon molten = hue == 0 ? Blocks.lava.getIcon(1, 0) : hue == 1 ? Blocks.water.getIcon(1, 0) : Blocks.glowstone.getIcon(1, 0);
				double k = 0.35D + 0.65D * heat;
				t.startDrawingQuads();
				for (int i = 0; i < count; i++) if (model.boxes.get(i).material >= GuardianModel.CRYSTAL) sides(t, at[i], model.boxes.get(i), 0, molten, new float[]{(float)k, (float)(k * (0.7D + 0.3D * heat)), (float)k}, light, 0, false);
				t.draw();
			}
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glDepthMask(false);
			GuardianDraw.additive();
			t.startDrawingQuads();
			for (int i = 0; i < count; i++){
				GuardianModel.Box box = model.boxes.get(i);
				if (box.material < GuardianModel.CRYSTAL) continue;
				double on = box.material == GuardianModel.EYE ? eyes(action, tick, dying, death, out) : box.material == GuardianModel.CORE ? 0.75D * heat * beat : (hue == 0 ? 0.22D : hue == 1 ? 0.55D : 0.70D) * heat * beat, white = box.material == GuardianModel.EYE ? 0.7D : box.material == GuardianModel.CORE ? 0.45D : 0.1D;
				GuardianModel.sides(t, at[i], box, 0.05D, false, light[0] + (1 - light[0]) * white, light[1] + (1 - light[1]) * white, light[2] + (1 - light[2]) * white, on);
			}
			t.draw();
			if (out) cracks(t, at, light, tick);
			if (boss.isMelted()) melted(t, at, age);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GuardianDraw.normal();
			double whole = action == BossActions.RISING && tick < FireRules.RISE_BURST || action == BossActions.ENRAGING && tick < FireRules.ENRAGE_BURST ? 0 : 1;
			if (whole > 0 && heat > 0.12D) flames(t, boss, bones, pose, heat, hue, real, dying ? 1 - GuardianShapes.smooth((death - 24) / 40.0D) : 1);
			GuardianDraw.additive();
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			halos(t, at, light, heat, beat, action, tick, dying, death, out);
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

	/** The sides of a box with the picture of a block, one dot of it for each dot of him, and lit from below by his own fire. */
	static void sides(Tessellator t, double[] m, GuardianModel.Box box, double grow, IIcon icon, float[] c, float[] glow, double lit, boolean shaded){
		double size = Math.sqrt(m[0] * m[0] + m[4] * m[4] + m[8] * m[8]);
		if (size < 1.0E-6D) return;
		double du = (Math.abs(box.x) * 3.1D + Math.abs(box.y) * 1.7D) % 7;
		for (int f = 0; f < 6; f++){
			double[] n = GuardianModel.NORMALS[f];
			double s = shaded ? GuardianModel.shade((m[0] * n[0] + m[1] * n[1] + m[2] * n[2]) / size, (m[4] * n[0] + m[5] * n[1] + m[6] * n[2]) / size, (m[8] * n[0] + m[9] * n[1] + m[10] * n[2]) / size) : 1.0D;
			double w = Math.min(16.0D, 2 * (f < 4 ? box.hx : box.hz)), h = Math.min(16.0D, 2 * (f < 2 ? box.hz : box.hy)), u0 = Math.min(du, 16 - w), v0 = Math.min(du * 0.7D, 16 - h);
			for (int i = 0; i < 4; i++){
				int[] q = GuardianModel.CORNERS[f][i];
				double x = q[0] * (box.hx + grow), y = q[1] * (box.hy + grow), z = q[2] * (box.hz + grow), k = lit * (q[1] < 0 ? 0.55D : 0.12D);
				t.setColorOpaque_F((float)Math.min(1, c[0] * s + glow[0] * k), (float)Math.min(1, c[1] * s + glow[1] * k), (float)Math.min(1, c[2] * s + glow[2] * k));
				t.addVertexWithUV(m[0] * x + m[1] * y + m[2] * z + m[3], m[4] * x + m[5] * y + m[6] * z + m[7], m[8] * x + m[9] * y + m[10] * z + m[11],
						icon.getInterpolatedU(i == 0 || i == 3 ? u0 : u0 + w), icon.getInterpolatedV(i < 2 ? v0 + h : v0));
			}
		}
	}

	// ---------------------------------------------------------------- how he moves

	private static double[][] turns(EntityFireGuardian boss, float[] p, double age, double turn, boolean real){
		double[][] r = new double[model.bones.size()][];
		double breath = Math.sin(age * 0.09D) * (real && boss.isOut() ? 0.2D : 1);
		double vx = real ? boss.posX - boss.lastTickPosX : 0, vz = real ? boss.posZ - boss.lastTickPosZ : 0, a = Math.toRadians(turn);
		double ahead = Math.max(-1, Math.min(1, (-Math.sin(a) * vx + Math.cos(a) * vz) * 4.0D)), aside = Math.max(-1, Math.min(1, (Math.cos(a) * vx + Math.sin(a) * vz) * 4.0D));
		r[model.bone("hips")] = new double[]{p[FirePose.CX] * 0.3D + 12 * ahead, p[FirePose.CY] * 0.3D, p[FirePose.CZ] * 0.3D - 10 * aside};
		r[model.bone("chest")] = new double[]{p[FirePose.CX] * 0.7D + 1.6D * breath, p[FirePose.CY] * 0.7D, p[FirePose.CZ] * 0.7D};
		r[model.bone("head")] = new double[]{p[FirePose.HX] - p[FirePose.CX] * 0.35D + breath, p[FirePose.HY] - p[FirePose.CY] * 0.8D, 0};
		r[model.bone("jaw")] = new double[]{p[FirePose.JAW], 0, 0};
		for (int s = 0; s < 2; s++){
			String c = s == 0 ? "L" : "R";
			int m = s == 0 ? 1 : -1, arm = s == 0 ? FirePose.AL : FirePose.AR;
			r[model.bone("ear" + c)] = new double[]{-0.35D * p[FirePose.JAW] + 4 * Math.sin(age * 0.07D + s), 0, -m * (4 + 3 * Math.sin(age * 0.05D + s * 2))};
			r[model.bone("arm" + c)] = new double[]{p[arm] + breath * 2, p[arm + 1], p[arm + 2] + m * breath};
			r[model.bone("fore" + c)] = new double[]{p[s == 0 ? FirePose.FL : FirePose.FR], 0, 0};
			r[model.bone("grip" + c)] = new double[]{-p[FirePose.GRIP], 0, 0};
			double flap = Math.sin(age * 0.22D) * 10;
			r[model.bone("wing" + c)] = new double[]{0, m * (28 - 14 * p[FirePose.WING]), m * (flap - 6)};
		}
		// down from his hips, back, and round again: it swims behind him
		double curl = p[FirePose.TAIL];
		for (int i = 0; i < TAIL; i++) r[model.bone("tail" + i)] = new double[]{(i < 4 ? curl * (i == 0 ? 0.4D : 1.15D) : -curl * 0.55D) - (i == 0 ? p[FirePose.CX] * 0.3D : 0) + (2 + i) * Math.sin(age * 0.10D - i * 0.75D) + 5 * ahead, 0, (1.5D + 1.3D * i) * Math.sin(age * 0.075D - i * 0.7D) - 5 * aside};
		return r;
	}

	private static double eyes(BossActions action, double tick, boolean dying, double death, boolean out){
		if (dying) return death < 60 ? Math.max(0.1D, 1.0D - death / 50.0D) : GuardianShapes.clamp((death - 80) / 12.0D);
		if (action == BossActions.RISING) return tick < 78 ? 0.0D : 1.0D;
		if (action == BossActions.ENRAGING && tick < FireRules.ENRAGE_BURST) return Math.max(0, 1 - tick / 16.0D);
		if (out) return ((int)tick & 7) < 2 && tick > 60 ? 0.5D : 0.08D;
		if (action == BossActions.STAGGERED) return ((int)tick & 3) < 2 ? 0.25D : 0.7D;
		return 1.0D;
	}

	private static Look look(EntityFireGuardian boss, BossActions action, double age, boolean dying){
		if (boss.look instanceof Look) return (Look)boss.look;
		Look look = new Look();
		look.action = action;
		look.dying = dying;
		look.at = age - BLEND;
		boss.look = look;
		return look;
	}

	private static float[] pose(EntityFireGuardian boss, Look look, BossActions action, double tick, boolean dying, double death, double age, boolean real, boolean out){
		float[] wanted = dying ? FirePose.dying(death) : FirePose.of(action, tick, out);
		if (!real) return wanted;
		if (!dying && action == BossActions.IDLE){
			float head = MathHelper.wrapAngleTo180_float(boss.rotationYawHead - boss.bodyYaw);
			wanted[FirePose.HY] = -Math.max(-50, Math.min(50, head));
			wanted[FirePose.HX] += Math.max(-30, Math.min(30, boss.rotationPitch));
		}
		if (look.now == null) look.from = look.now = wanted;
		if (look.action != action || look.dying != dying){
			look.action = action;
			look.dying = dying;
			look.from = look.now;
			look.at = age;
		}
		double t = (age - look.at) / BLEND;
		look.now = t >= 1 ? wanted : FirePose.mix(look.from, wanted, GuardianShapes.smooth(t));
		return look.now;
	}

	// ---------------------------------------------------------------- made, burnt down, born again, and gone

	private static double[] spun(double[] place, int axis, double degrees, int other, double more, double size){
		double[] out = place.clone();
		out[3] = out[7] = out[11] = 0;
		return GuardianShapes.scaled(GuardianShapes.times(GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(0, 0, 0), axis, degrees), other, more), out), size);
	}

	/** Appearing: every piece leaps out of the ground, black, goes around and clamps on. */
	private static double[] forged(double[] place, int i, double tick, double x, double y, double z){
		double k = GuardianShapes.clamp((tick - FIRST - (LAST - FIRST) * order[i]) / SNAP);
		if (k >= 1) return place;
		if (k <= 0) return GuardianShapes.scaled(place, 0);
		double e = GuardianShapes.smooth(k), a = GuardianShapes.hash(21, i, 1) * Math.PI * 2 + e * 2.4D, r = 5.4D * (1 - e);
		double[] out = spun(place, 1, (1 - e) * 300, 0, (1 - e) * 220, Math.min(1, k * 4));
		out[3] = GuardianShapes.lerp(x, place[3], e) + Math.cos(a) * r;
		out[7] = GuardianShapes.lerp(y - 0.4D, place[7], GuardianShapes.easeOut(k * 1.1D)) + 1.3D * Math.sin(Math.PI * k);
		out[11] = GuardianShapes.lerp(z, place[11], e) + Math.sin(a) * r;
		return out;
	}

	/** Half dead: he falls into his own furnace until only a coal is left, and comes out of it again. */
	private static double[] ember(double[] place, int i, double tick, double[] c){
		double in = GuardianShapes.easeIn((tick - 14 - 8 * (1 - order[i])) / 12.0D), back = GuardianShapes.overshoot((tick - FireRules.ENRAGE_BURST - 2 * order[i]) / 6.0D), k = tick < FireRules.ENRAGE_BURST ? 1 - in : back;
		if (k == 1) return place;
		double[] out = spun(place, 1, (1 - k) * 200, 0, (1 - k) * 90, Math.max(0.05D, k));
		out[3] = GuardianShapes.lerp(c[0], place[3], k);
		out[7] = GuardianShapes.lerp(c[1], place[7], k);
		out[11] = GuardianShapes.lerp(c[2], place[11], k);
		return out;
	}

	/** Dying: his armour falls off piece by piece from the ends inwards, and lies there. The furnace is the last. */
	private static double[] burnt(double[] place, int i, double death, double ground){
		GuardianModel.Box box = model.boxes.get(i);
		double start = 40 + 46 * (1 - order[i]) - (box.material == GuardianModel.STONE || box.material == GuardianModel.GOLD ? 8 : 0), since = death - start;
		if (since <= 0) return place;
		if (box.material >= GuardianModel.CRYSTAL && box.material != GuardianModel.CORE) return GuardianShapes.scaled(place, 1 - GuardianShapes.easeIn(since / 14.0D));
		if (box.material == GuardianModel.CORE) return place;
		double s = since / 20.0D, side = GuardianShapes.hash(5, i, 1) - 0.5D, front = GuardianShapes.hash(5, i, 2) - 0.5D, floor = ground + box.hy * UNIT * 0.6D, fall = place[7] + 0.8D * s - 9.0D * s * s;
		double lands = Math.min(s, Math.max(0.1D, Math.sqrt(Math.max(0, place[7] - floor + 0.6D) / 9.0D)));
		double[] out = spun(place, 2, side * 260 * lands, 0, front * 260 * lands, 1 - GuardianShapes.easeIn((since - 26) / 26.0D));
		out[3] = place[3] + side * 2.6D * lands;
		out[7] = Math.max(floor, fall);
		out[11] = place[11] + front * 2.6D * lands;
		return out;
	}

	// ---------------------------------------------------------------- fire

	/** All his flames as one drawing: mane, back, arms, tail, and in his second life the wings. */
	private static void flames(Tessellator t, EntityFireGuardian boss, double[][] bones, float[] pose, double heat, int hue, boolean real, double strength){
		double size = heat * pose[FirePose.FLARE] * strength;
		if (size < 0.06D) return;
		FireInk ink = new FireInk(false, 1.5D);
		long frame = FireInk.frame();
		boolean few = AMCore.config.LowGFX() || AMCore.config.NoGFX();
		double vx = real ? boss.lastTickPosX - boss.posX : 0, vz = real ? boss.lastTickPosZ - boss.posZ : 0, vy = 0;
		if (real && boss.getCurrentAction() == BossActions.SPINNING && boss.getHealth() > 0){
			double q = boss.getTicksInCurrentAction();
			vy = Math.max(-2, Math.min(2, FireRules.diveHeight(q - 1) - FireRules.diveHeight(q)));
		}
		for (int i = 0; i < ROOTS.size(); i++){
			if (few && i % 2 == 1) continue;
			Root r = ROOTS.get(i);
			double[] m = bones[model.bone(r.bone)], p = GuardianShapes.apply(m, r.x, r.y, r.z), back = {-m[2] / UNIT, -m[6] / UNIT, -m[10] / UNIT};
			double r1 = FireInk.flick(i, 1), r2 = FireInk.flick(i, 2), tall = r.tall * UNIT * size * (1.05D + 0.8D * r1);
			double[] up = GuardianShapes.unit(new double[]{back[0] * r.back + vx * 2.5D, 1 + back[1] * r.back + vy * 1.6D, back[2] * r.back + vz * 2.5D});
			double[] side = GuardianShapes.unit(GuardianShapes.cross(up, p));
			ink.flame(p[0], p[1], p[2], side, up, r.half * 1.3D * UNIT * (0.55D + 0.45D * Math.min(1.4D, size)), tall, (r2 - 0.5D) * tall * 0.9D);
		}
		if (hue > 0 && pose[FirePose.WING] > 0.03D) for (int s = -1; s <= 1; s += 2){
			double[] m = bones[model.bone(s > 0 ? "wingL" : "wingR")];
			wing(ink, m, s, pose[FirePose.WING], Math.min(1.25D, 0.55D + 0.45D * size), 1, frame);
			if (hue > 1) wing(ink, m, s, pose[FirePose.WING] * 0.75D, Math.min(1.1D, 0.45D + 0.4D * size), -0.8D, frame);
		}
		if (hue > 1){
			// the crown of a star, behind his shoulders
			double[] m = bones[model.bone("chest")];
			for (int i = 0; i < 18; i++){
				double a = Math.PI * 2 * i / 18 + GuardianDraw.now() * 0.4D, r = 17;
				double[] p = GuardianShapes.apply(m, Math.cos(a) * r, 52 + Math.sin(a) * r, -13), q = GuardianShapes.apply(m, Math.cos(a) * (r + 10), 52 + Math.sin(a) * (r + 10), -14);
				double[] go = GuardianShapes.unit(new double[]{q[0] - p[0], q[1] - p[1], q[2] - p[2]});
				ink.flame(p[0], p[1], p[2], GuardianShapes.unit(GuardianShapes.cross(go, p)), go, 0.36D * size, (i % 3 == 0 ? 2.6D : 1.2D) * Math.min(1.3D, size) * (0.85D + 0.3D * FireInk.flick(i, 31)), 0);
				ink.puff(p[0], p[1], p[2], 0.30D * Math.min(1.2D, size), 0, i + 60);
			}
		}
		ink.draw(t, FireInk.of(hue), 1);
	}

	/** One wing: feathers of flame from an arm that nobody sees. */
	private static void wing(FireInk ink, double[] m, int s, double open, double size, double lift, long frame){
		int n = 10;
		for (int i = 0; i < n; i++){
			double k = Math.min(1, (i + 0.8D * GuardianShapes.hash(i, s + 3, 8)) / (n - 0.6D)), out = 3 + 34 * k * open, high = (lift > 0 ? 47 : 40) + 25 * Math.sin(k * 2.2D) * open * lift, a = Math.toRadians(-64 + 128 * Math.pow(k, 1.4D)) * lift;
			double[] p = GuardianShapes.apply(m, s * (5 + out), high, -8 - 5 * k), q = GuardianShapes.apply(m, s * (5 + out + Math.cos(a) * 10 * (0.35D + k)), high + Math.sin(a) * 10, -9.5D - 7 * k);
			double[] go = GuardianShapes.unit(new double[]{q[0] - p[0], q[1] - p[1], q[2] - p[2]});
			double tall = (1.95D + 2.0D * k) * open * size * (0.88D + 0.24D * FireInk.flick(i, s + 11));
			ink.flame(p[0], p[1], p[2], GuardianShapes.unit(GuardianShapes.cross(go, p)), go, (0.42D + 0.35D * GuardianShapes.hash(i, s + 3, 9)) * size, tall * (0.85D + 0.4D * GuardianShapes.hash(i, s + 3, 10)), (FireInk.flick(i, s + 21) - 0.5D) * 0.25D);
			ink.puff(p[0], p[1], p[2], 0.26D * size * Math.min(1, open * 1.5D), 0, i);
		}
	}

	/** Put out, he is stone with embers in its cracks. They beat, faster and faster, until he is on fire again. */
	private static void cracks(Tessellator t, double[][] at, float[] light, double tick){
		double k = GuardianShapes.clamp(tick / FireRules.OUT_END), beat = Math.pow(0.5D + 0.5D * Math.sin(tick * 0.30D + 14 * k * k * k), 2), hot = tick < 14 ? 1 - tick / 28.0D : 0.50D + 0.50D * k;
		t.startDrawingQuads();
		for (int i = 0; i < at.length; i++){
			GuardianModel.Box box = model.boxes.get(i);
			if (box.material == GuardianModel.GOLD || Math.min(box.hx, box.hy) < 1.4D) continue;
			for (int f = 0; f < 4; f++){
				// a jagged line over each of the four sides
				boolean flat = f < 2;
				double wide = flat ? box.hx : box.hz, deep = (flat ? box.hz : box.hx) + 0.10D, s = f % 2 == 0 ? 1 : -1, px = 0, py = 0;
				double on = (0.45D + 0.55D * beat) * hot * (0.6D + 0.6D * GuardianShapes.hash(i, f, 9));
				t.setColorRGBA_F(light[0], light[1], light[2], (float)Math.min(1, on));
				for (int n = 0; n <= 5; n++){
					double y = box.hy * (n / 2.5D - 1), x = wide * 0.85D * (GuardianShapes.hash(i * 7 + f, n, 3) * 1.5D - 0.75D), w = 0.34D + 0.42D * GuardianShapes.hash(i, n, f) * Math.sin(Math.PI * Math.min(1, n / 5.0D + 0.12D));
					if (n > 0) for (int c = 0; c < 4; c++){
						double a = (c == 0 || c == 3 ? -w : w) + (c < 2 ? px : x), b = c < 2 ? py : y, vx = flat ? a : deep * s, vz = flat ? deep * s : a;
						double[] m = at[i];
						t.addVertex(m[0] * vx + m[1] * b + m[2] * vz + m[3], m[4] * vx + m[5] * b + m[6] * vz + m[7], m[8] * vx + m[9] * b + m[10] * vz + m[11]);
					}
					px = x;
					py = y;
				}
			}
		}
		GL11.glDisable(GL11.GL_CULL_FACE);
		t.draw();
		GL11.glEnable(GL11.GL_CULL_FACE);
	}

	/** His own brand on him: his armour runs. */
	private static void melted(Tessellator t, double[][] at, double age){
		t.startDrawingQuads();
		for (int i = 0; i < at.length; i++) if (model.boxes.get(i).material == GuardianModel.STONE) GuardianModel.sides(t, at[i], model.boxes.get(i), 0.12D, false, 1, 0.42D, 0.10D, 0.30D + 0.18D * Math.sin(age * 0.25D + i));
		t.draw();
	}

	/** A soft star over the furnace, the throat and the eyes. */
	private static void halos(Tessellator t, double[][] at, float[] light, double heat, double beat, BossActions action, double tick, boolean dying, double death, boolean out){
		double[][] view = GuardianDraw.view();
		Minecraft.getMinecraft().getTextureManager().bindTexture(GuardianDraw.STAR);
		t.startDrawingQuads();
		for (int i = 0; i < at.length; i++){
			GuardianModel.Box box = model.boxes.get(i);
			if (box.material != GuardianModel.CORE && box.material != GuardianModel.EYE) continue;
			double[] p = at[i], n = GuardianShapes.unit(new double[]{-p[3], -p[7], -p[11]});
			double shown = Math.sqrt(p[1] * p[1] + p[5] * p[5] + p[9] * p[9]) / UNIT, s;
			if (shown < 0.03D) continue;
			if (box.material == GuardianModel.CORE){
				boolean furnace = box.hx > 4, throat = box.y > 50;
				s = (furnace ? 1.15D : throat ? 0.35D : 0.3D) * beat * heat * shown;
				if (action == BossActions.LONG_CASTING && tick < FireRules.BREATH_STOP) s += (throat ? 1.6D : 0.8D) * GuardianShapes.clamp(tick / FireRules.BREATH_FIRE);
				if (action == BossActions.ENRAGING && tick < FireRules.ENRAGE_BURST && furnace) s = 0.5D + 2.2D * GuardianShapes.easeIn(tick / FireRules.ENRAGE_BURST);
				if (dying && furnace) s += 3.0D * GuardianShapes.easeIn((death - 64) / 40.0D);
				if (action == BossActions.RISING && furnace) s += 2.0D * GuardianShapes.easeIn((tick - 60) / 26.0D) * (tick < FireRules.RISE_BURST ? 1 : 0);
				if (s < 0.05D) continue;
				GuardianDraw.colour(t, light, 0.25D, 0.8D);
			}else{
				double on = eyes(action, tick, dying, death, out);
				if (on < 0.3D) continue;
				s = 0.38D + (action == BossActions.RISING ? 2.2D * Math.max(0, 1 - Math.abs(tick - 80) / 4.0D) : 0);
				GuardianDraw.colour(t, light, 0.45D, 0.85D * on);
			}
			GuardianDraw.sprite(t, view, p[3] + n[0] * 0.5D, p[7] + n[1] * 0.5D, p[11] + n[2] * 0.5D, s * FireRules.GIANT, 0);
		}
		t.draw();
	}
}

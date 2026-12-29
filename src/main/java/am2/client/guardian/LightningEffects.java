package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.EntityLightningGuardian;
import am2.bosses.earth.EarthShow;
import am2.bosses.lightning.LightningRules;
import am2.bosses.lightning.LightningShow;
import am2.client.bolt.BoltClient;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import java.util.Locale;

/**
 * What the Lightning Guardian's moves do to the world around him, as the server tells them (LightningShow). They are
 * shown by EarthEffects, which draws for every Guardian; here is only which picture goes with what.
 */
final class LightningEffects {
	private LightningEffects(){}

	static EntityLightningGuardian boss(int id){
		World world = Minecraft.getMinecraft().theWorld;
		Entity e = world == null ? null : world.getEntityByID(id);
		return e instanceof EntityLightningGuardian ? (EntityLightningGuardian)e : null;
	}

	static void show(Minecraft mc, int id, int seed, double[] v){
		World world = mc.theWorld;
		EntityLightningGuardian boss = boss(id);
		float[] tint = LightningBody.tint(boss);
		int bolt = LightningBody.bolt(boss);
		double x = v[0], y = v[1], z = v[2], near = EarthEffects.felt(mc, x, y, z, 48);
		switch ((int)v[3]){
		case LightningShow.RISE:
			EarthEffects.add(new LightningScenes.Rise(id, x, EarthShow.ground(world, x, y, z, 2, 5), z));
			break;
		case LightningShow.NAME:
			roar(x, y, z, near, tint, bolt, 0.95D);
			name(near, "entity.arsmagica2.BossLightningGuardian.name", "am2.guardian.lightning.title", tint);
			break;
		case LightningShow.ENRAGE:
			EarthEffects.add(new EarthScenes.Gathering(id, x, y, z, LightningRules.ENRAGE_BURST / 20.0D, LightningBody.THUNDER));
			EarthEffects.add(new LightningScenes.Cloud(x, y + 9, z, 9, 4.0D, LightningBody.THUNDER));
			break;
		case LightningShow.ENRAGED:
			roar(x, y, z, near, LightningBody.THUNDER, 0xFFB92E, 1.2D);
			for (int i = 0; i < 6; i++) BoltClient.skyBolt(around(x, y, z, 5.5D, i / 6.0D), 1.1D, 0.05D * i, 0xFFB92E, 0);
			name(near, "am2.guardian.lightning.enraged", "am2.guardian.lightning.enraged.title", LightningBody.THUNDER);
			break;
		case LightningShow.DEATH:
			EarthEffects.add(new LightningScenes.Death(x, y, z, tint, bolt));
			GuardianScreen.hit(x, y + 2.5D, z, 0.9D * near, GuardianDraw.WHITE);
			break;
		case LightningShow.SHORT:
			BoltClient.burst(new double[]{x, y + 2.6D, z}, 5.5D, 16, 0, bolt);
			BoltClient.burst(new double[]{x, y + 2.6D, z}, 4.0D, 12, 0.25D, bolt);
			EarthEffects.add(new LightningScenes.Flash(new double[]{x, y + 2.6D, z}, 7.0D, LightningBody.PALE));
			for (int i = GuardianBits.many(60); i > 0; i--) GuardianBits.streak(x, y + 2.6D, z, GuardianBits.jitter(10), 3 + GuardianBits.jitter(8), GuardianBits.jitter(10), 0.9D, 0.06D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			for (int i = GuardianBits.many(16); i > 0; i--) GuardianBits.dust(x, y + 3, z, GuardianBits.jitter(3), 1.5D, GuardianBits.jitter(3), 1.6D, 0.8D, LightningScenes.SMOKE);
			EarthEffects.add(new LightningScenes.Broken(id, x, EarthShow.ground(world, x, y, z, 2, 6), z, tint, bolt));
			GuardianScreen.hit(x, y + 2.6D, z, 0.95D * near, LightningBody.PALE);
			break;
		case LightningShow.STATIC:
			EarthEffects.add(new LightningScenes.Static(id, x, EarthShow.ground(world, x, y, z, 2, 6), z, tint));
			break;
		case LightningShow.STATIC_END:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof LightningScenes.Static && ((LightningScenes.Static)s).boss == id) ((LightningScenes.Static)s).stop();
			break;
		case LightningShow.STATIC_PULSE: {
			double g = EarthShow.ground(world, x, y, z, 2, 6);
			for (int i = 0; i < 9; i++){
				double[] foot = around(x, y, z, 2.0D + 5.6D * GuardianShapes.hash(seed, i, 1), i / 9.0D + 0.06D * GuardianShapes.hash(seed, i, 2));
				BoltClient.discharge(new double[]{foot[0] * 0.6D + x * 0.4D, y + 7.4D, foot[2] * 0.6D + z * 0.4D}, foot, 0.085D, 3, 0.02D * i, bolt, i == 0 ? 0.8D : 0);
			}
			BoltClient.burst(new double[]{x, y + 2.6D, z}, LightningRules.STATIC_RADIUS * 0.8D, 14, 0, bolt);
			BoltClient.scar(new double[]{x, g, z}, LightningRules.STATIC_RADIUS, 1.0D, 0, bolt);
			EarthEffects.add(new EarthScenes.Blow(x, g, z, 0.72D, tint));
			// only the last of them stops the picture
			GuardianScreen.hit(x, y + 2, z, (v[4] > 0 ? 0.7D : 0.48D) * near, tint);
			break;
		}
		case LightningShow.RING:
			EarthEffects.add(new LightningScenes.Ring(x, y, z, tint, bolt));
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.4D, tint));
			GuardianScreen.hit(x, y + 1, z, 0.5D * near, tint);
			break;
		case LightningShow.RUNE:
			EarthEffects.add(new LightningScenes.Rune(id, (int)v[4], (int)v[5], x, y, z, tint, bolt));
			if (boss != null) BoltClient.discharge(boss.hand(), new double[]{x, y, z}, 0.05D, 1, 0.03D * v[4], bolt, 0);
			break;
		case LightningShow.RUNE_LIT:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof LightningScenes.Rune) ((LightningScenes.Rune)s).light(id, (int)v[4], v[5] / 20.0D);
			break;
		case LightningShow.RUNE_GONE:
		case LightningShow.RUNE_HIT:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof LightningScenes.Rune) ((LightningScenes.Rune)s).end(id, (int)v[4]);
			if ((int)v[3] == LightningShow.RUNE_GONE) break;
			BoltClient.skyBolt(new double[]{x, y, z}, 1.0D, 0, bolt, 0);
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.45D, tint));
			GuardianBits.burst(world, x, y, z, 0.45D, tint);
			GuardianScreen.hit(x, y + 1, z, 0.46D * near, tint);
			break;
		case LightningShow.MARK:
			EarthEffects.add(new LightningScenes.Mark(v[5] > 0 ? -1 : id, x, y, z, v[4] / 20.0D, tint, bolt));
			break;
		case LightningShow.LANCE: {
			double[] from = {x, y, z}, to = {v[4], v[5], v[6]};
			boolean back = v[7] > 0;
			if (back) tint = GuardianDraw.WHITE;
			BoltClient.discharge(from, to, 0.14D, 5, 0, back ? 0xB060FF : bolt, 0);
			BoltClient.burst(to, 2.4D, 9, 0, bolt);
			if (!back) BoltClient.scar(to, 2.4D, 0.9D, 0, bolt);
			EarthEffects.add(new LightningScenes.Lance(from, to, tint));
			EarthEffects.add(new EarthScenes.Blow(to[0], to[1], to[2], 0.32D, tint));
			for (int i = GuardianBits.many(16); i > 0; i--) GuardianBits.streak(to[0], to[1] + 0.2D, to[2], GuardianBits.jitter(8), 3 + GuardianBits.jitter(5), GuardianBits.jitter(8), 0.5D, 0.05D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			GuardianScreen.hit(to[0], to[1], to[2], 0.34D * EarthEffects.felt(mc, to[0], to[1], to[2], 24), tint);
			break;
		}
		case LightningShow.LIFT:
			EarthEffects.add(new LightningScenes.Lift(id, (int)v[4], x, y, z, tint, bolt));
			break;
		case LightningShow.LIFT_END:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof LightningScenes.Lift && ((LightningScenes.Lift)s).boss == id) ((LightningScenes.Lift)s).stop();
			if (v[5] > 0) EarthEffects.add(new LightningScenes.Thrown((int)v[4], x, y, z, tint, bolt));
			break;
		case LightningShow.STEP_LINE:
			EarthEffects.add(new LightningScenes.Line(new double[]{x, y, z}, new double[]{v[4], v[5], v[6]}, v[7] / 20.0D, tint));
			break;
		case LightningShow.STEP: {
			double[] from = {x, y + 1.6D, z}, to = {v[4], v[5] + 1.6D, v[6]};
			for (int i = 0; i < 3; i++) BoltClient.discharge(new double[]{from[0], from[1] + 0.8D * (i - 1), from[2]}, new double[]{to[0], to[1] + 0.8D * (i - 1), to[2]}, i == 1 ? 0.20D : 0.09D, 4, 0.03D * i, bolt, 0);
			BoltClient.burst(from, 2.6D, 8, 0, bolt);
			BoltClient.burst(to, 3.2D, 10, 0.05D, bolt);
			EarthEffects.add(new LightningScenes.Lance(from, to, tint));
			EarthEffects.add(new LightningScenes.Wake(new double[]{x, y, z}, new double[]{v[4], v[5], v[6]}, tint, bolt));
			EarthEffects.add(new EarthScenes.Blow(to[0], v[5], to[2], 0.4D, tint));
			for (int i = GuardianBits.many(30); i > 0; i--){
				double k = GuardianBits.RANDOM.nextDouble();
				GuardianBits.streak(x + (to[0] - x) * k, y + 0.3D, z + (to[2] - z) * k, GuardianBits.jitter(5), 4 + GuardianBits.jitter(4), GuardianBits.jitter(5), 0.6D, 0.05D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			}
			GuardianScreen.hit((x + to[0]) / 2, y + 1.5D, (z + to[2]) / 2, 0.47D * near, tint);
			break;
		}
		case LightningShow.SKY:
			BoltClient.skyBolt(new double[]{x, y, z}, v[4], 0, bolt, 0.8D);
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.3D * v[4], tint));
			GuardianScreen.hit(x, y + 1, z, 0.45D * v[4] * near, tint);
			break;
		case LightningShow.JUDGE:
			EarthEffects.add(new LightningScenes.Judgement(world, id, x, y, z, v[4], tint, bolt));
			break;
		case LightningShow.JUDGE_BREAK:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof LightningScenes.Judgement && ((LightningScenes.Judgement)s).boss == id) ((LightningScenes.Judgement)s).broken();
			break;
		case LightningShow.SPEAR:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof LightningScenes.Judgement && ((LightningScenes.Judgement)s).boss == id) ((LightningScenes.Judgement)s).fall(world);
			GuardianScreen.hit(x, y + 2, z, 1.2D * Math.min(1, 1.5D * near), tint);
			break;
		case LightningShow.DRUMS: {
			boolean out = v[4] < v[5];
			if (!out){
				EarthEffects.add(new EarthScenes.Shout(x, y + 3, z, tint, 0.35D));
				for (int i = GuardianBits.many(36); i > 0; i--) GuardianBits.inward(x, y + 3, z, 5, 0.4D, 0.07D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			}
			// what is seen is the drum itself, as it goes out or is lit
			for (int d = LightningRules.DRUMS - 1; d >= 0; d--){
				int before = LightningRules.marks((int)v[5], d), after = LightningRules.marks((int)v[4], d);
				double[] at = before == after || boss == null ? null : LightningBody.drum(boss, d);
				if (at == null) continue;
				EarthEffects.add(new LightningScenes.Flash(at, after == 0 ? 2.2D : 1.3D, tint));
				BoltClient.burst(at, after == 0 ? 1.9D : 1.1D, after == 0 ? 8 : 4, 0, bolt);
				if (out) for (int i = GuardianBits.many(9 * (before - after)); i > 0; i--) GuardianBits.streak(at[0], at[1], at[2], GuardianBits.jitter(6), 2 + GuardianBits.jitter(5), GuardianBits.jitter(6), 0.7D, 0.055D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
				if (after == 0) for (int i = GuardianBits.many(4); i > 0; i--) GuardianBits.dust(at[0], at[1], at[2], GuardianBits.jitter(1.2D), 1.4D, GuardianBits.jitter(1.2D), 1.1D, 0.4D, LightningScenes.SMOKE);
			}
			break;
		}
		case LightningShow.CALL: {
			if (v[4] >= 0 && v[4] < BossActions.values().length) EarthEffects.add(new LightningScenes.Windup(id, BossActions.values()[(int)v[4]], (int)v[5], (int)v[6], x, y, z, tint, bolt));
			if (near <= 0 || v[4] < 0 || v[4] >= BossActions.values().length) break;
			String key = "am2.guardian.lightning." + BossActions.values()[(int)v[4]].name().toLowerCase(Locale.ENGLISH), text = StatCollector.translateToLocal(key);
			if (!text.equals(key)) ArcaneEffects.say(text, tint);
			break;
		}
		default:
			break;
		}
	}

	private static double[] around(double x, double y, double z, double r, double turn){
		double px = x + Math.cos(turn * Math.PI * 2) * r, pz = z + Math.sin(turn * Math.PI * 2) * r;
		return new double[]{px, EarthShow.ground(Minecraft.getMinecraft().theWorld, px, y, pz, 3, 6), pz};
	}

	private static void name(double near, String who, String what, float[] tint){
		if (near > 0) GuardianScreen.name(StatCollector.translateToLocal(who), StatCollector.translateToLocal(what), tint);
	}

	private static void roar(double x, double y, double z, double near, float[] tint, int bolt, double power){
		EarthEffects.add(new EarthScenes.Shout(x, y + 3.2D, z, tint, power));
		EarthEffects.add(new EarthScenes.Blow(x, y, z, power, tint));
		BoltClient.burst(new double[]{x, y + 2.8D, z}, 7.0D * power, 18, 0, bolt);
		BoltClient.scar(new double[]{x, y, z}, 7.0D * power, 1.2D, 0, bolt);
		GuardianScreen.hit(x, y + 2.8D, z, power * near, tint);
	}
}

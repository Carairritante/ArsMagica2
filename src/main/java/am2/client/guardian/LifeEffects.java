package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.EntityLifeGuardian;
import am2.bosses.earth.EarthShow;
import am2.bosses.life.LifeRules;
import am2.bosses.life.LifeShow;
import net.minecraft.client.Minecraft;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import java.util.Locale;

/** Which picture goes with what the server tells of the Life Guardian (LifeShow). EarthEffects draws them. */
final class LifeEffects {
	private LifeEffects(){}

	static void show(Minecraft mc, int id, int seed, double[] v){
		World world = mc.theWorld;
		EntityLifeGuardian boss = LifeScenes.boss(id);
		float[] tint = LifeBody.tint(boss);
		double x = v[1], y = v[2], z = v[3], near = EarthEffects.felt(mc, x, y, z, 48), high = y + LifeRules.HEART;
		switch ((int)v[0]){
		case LifeShow.RISE:
			EarthEffects.add(new LifeScenes.Rise(x, EarthShow.ground(world, x, y, z, 2, 5), z));
			break;
		case LifeShow.NAME:
			hatched(x, y, z, near, LifeDraw.GOLD, 0.85D);
			if (near > 0) GuardianScreen.name(StatCollector.translateToLocal("entity.arsmagica2.BossLifeGuardian.name"), StatCollector.translateToLocal("am2.guardian.life.title"), LifeDraw.GOLD);
			break;
		case LifeShow.ENRAGE:
			EarthEffects.add(new LifeScenes.Egg(id, x, EarthShow.ground(world, x, y, z, 2, 5), z));
			break;
		case LifeShow.ENRAGED:
			hatched(x, y, z, near, LifeDraw.ROSE, 1.1D);
			EarthEffects.add(new ArcaneScenes.Shards(x, high, z, 1.6D, 80, 13, 0.4D, 1.4D, LifeDraw.GOLD));
			if (near > 0) GuardianScreen.name(StatCollector.translateToLocal("am2.guardian.life.enraged"), StatCollector.translateToLocal("am2.guardian.life.enraged.title"), LifeDraw.ROSE);
			break;
		case LifeShow.DEATH:
			EarthEffects.add(new LifeScenes.Death(seed, x, EarthShow.ground(world, x, y, z, 2, 6), z, LifeDraw.GOLD));
			GuardianScreen.hit(x, high, z, 0.9D * near, GuardianDraw.WHITE);
			break;
		case LifeShow.CHILD:
			EarthEffects.add(new LifeScenes.Child(x, y, z, v[4], v[5] > 0, tint));
			break;
		case LifeShow.PASSED: {
			LifeScenes.Threads threads = LifeScenes.of(id);
			if (threads != null) threads.pulse((int)v[4]);
			for (int i = GuardianBits.many(10); i > 0; i--) GuardianBits.streak(x, high, z, GuardianBits.jitter(8), GuardianBits.jitter(6), GuardianBits.jitter(8), 0.35D, 0.05D, tint);
			break;
		}
		case LifeShow.SEED:
			EarthEffects.add(new LifeScenes.Seed(new double[]{x, y, z}, new double[]{v[4], v[5], v[6]}, tint));
			break;
		case LifeShow.BEAT:
			EarthEffects.add(new LifeScenes.Beat(x, y, z, tint));
			GuardianScreen.hit(x, high, z, 0.32D * near, tint);
			break;
		case LifeShow.CLAP:
			EarthEffects.add(new LifeScenes.Clap(x, y, z, boss == null ? 0 : Math.toRadians(boss.bodyYaw), tint));
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.45D, tint));
			EarthEffects.add(new LifeScenes.Petals(x, high, z, 1, 30, 11, 3, 2.4D, tint, true));
			GuardianScreen.hit(x, high, z, 0.55D * EarthEffects.felt(mc, x, y, z, 16), tint);
			break;
		case LifeShow.RENEW:
			EarthEffects.add(new LifeScenes.Renew(id, x, EarthShow.ground(world, x, y, z, 2, 5), z));
			break;
		case LifeShow.RENEW_END:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof LifeScenes.Renew) ((LifeScenes.Renew)s).end();
			if (v[4] > 0) broken(x, high, z, near, LifeDraw.LEAF);
			else {
				EarthEffects.add(new EarthScenes.Shout(x, high, z, LifeDraw.LEAF, 0.7D));
				EarthEffects.add(new LifeScenes.Petals(x, high, z, 1, 30, 7, 4, 3, LifeDraw.LEAF, false));
			}
			break;
		case LifeShow.WOUND:
			EarthEffects.add(new ArcaneScenes.Shards(x, high, z, 0.5D, 12 + 6 * (int)v[4], 6, 0.2D, 0.7D, LifeDraw.LEAF));
			break;
		case LifeShow.SOUL:
			EarthEffects.add(new LifeScenes.Soul(id, x, y, z));
			break;
		case LifeShow.SOUL_END: {
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof LifeScenes.Soul && ((LifeScenes.Soul)s).ended(x, y, z)) break;
			boolean caught = v[4] > 0;
			for (int i = GuardianBits.many(caught ? 34 : 18); i > 0; i--){
				if (caught) GuardianBits.mote(x + GuardianBits.jitter(0.6D), y + GuardianBits.jitter(0.6D), z + GuardianBits.jitter(0.6D), GuardianBits.jitter(1.5D), 2.2D, GuardianBits.jitter(1.5D), 1.2D, 0.07D, i % 3 == 0 ? LifeDraw.PALE : LifeDraw.LEAF);
				else GuardianBits.inward(x, y, z, 2.5D, 0.35D, 0.06D, LifeDraw.LEAF);
			}
			if (caught) EarthEffects.add(new EarthScenes.Shout(x, y, z, LifeDraw.LEAF, 0.35D));
			break;
		}
		case LifeShow.TIE:
			EarthEffects.add(new LifeScenes.Tie(id, (int)v[4], x, y, z));
			GuardianScreen.hit(x, high, z, 0.45D * near, LifeDraw.ROSE);
			break;
		case LifeShow.TIE_END:
			untie(id);
			break;
		case LifeShow.CUT: {
			untie(id);
			LifeScenes.Threads threads = LifeScenes.of(id);
			if (threads != null) threads.cut();
			broken(x, high, z, near, LifeDraw.PALE);
			break;
		}
		case LifeShow.FEATHERS:
			EarthEffects.add(new LifeScenes.Sky(id, x, y, z, tint));
			break;
		case LifeShow.FEATHER:
			EarthEffects.add(new LifeScenes.Feather(x, y, z, v[4] / 20.0D, v.length > 5 && v[5] > 0, tint));
			break;
		case LifeShow.FED:
			for (int i = GuardianBits.many(16); i > 0; i--) GuardianBits.inward(x, high, z, 2.6D, 0.4D, 0.07D, i % 3 == 0 ? LifeDraw.PALE : LifeDraw.LEAF);
			EarthEffects.add(new LifeScenes.Fed(id, x, y, z));
			break;
		case LifeShow.DRINK:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof LifeScenes.Tie && ((LifeScenes.Tie)s).boss == id) ((LifeScenes.Tie)s).drink();
			break;
		case LifeShow.RETURNED: {
			double[] to = boss == null ? new double[]{x, y + 2, z} : new double[]{boss.posX, boss.posY + LifeRules.HEART, boss.posZ};
			for (int i = GuardianBits.many(40); i > 0; i--) GuardianBits.streak(x, y, z, (to[0] - x) * 3.5D + GuardianBits.jitter(2), (to[1] - y) * 3.5D + GuardianBits.jitter(2), (to[2] - z) * 3.5D + GuardianBits.jitter(2), 0.5D, 0.08D, i % 2 == 0 ? LifeDraw.PALE : LifeDraw.LEAF);
			broken(to[0], to[1], to[2], near, LifeDraw.LEAF);
			break;
		}
		case LifeShow.CALL: {
			int action = (int)v[4];
			if (near <= 0 || action < 0 || action >= BossActions.values().length) break;
			String key = "am2.guardian.life." + BossActions.values()[action].name().toLowerCase(Locale.ENGLISH), text = StatCollector.translateToLocal(key);
			if (!text.equals(key)) ArcaneEffects.say(text, tint);
			break;
		}
		default:
			break;
		}
	}

	private static void untie(int id){
		for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof LifeScenes.Tie && ((LifeScenes.Tie)s).boss == id) ((LifeScenes.Tie)s).end();
	}

	/** Something of it was undone. */
	private static void broken(double x, double y, double z, double near, float[] tint){
		EarthEffects.add(new EarthScenes.Shout(x, y, z, tint, 0.7D));
		EarthEffects.add(new ArcaneScenes.Shards(x, y, z, 1.0D, 50, 9, 0.32D, 1.1D, tint));
		GuardianScreen.hit(x, y, z, 0.65D * near, tint);
	}

	/** It opens: rings of air, light, petals and feathers. */
	private static void hatched(double x, double y, double z, double near, float[] tint, double power){
		EarthEffects.add(new EarthScenes.Shout(x, y + LifeRules.HEART, z, tint, power));
		EarthEffects.add(new EarthScenes.Blow(x, y, z, power, tint));
		EarthEffects.add(new LifeScenes.Petals(x, y + LifeRules.HEART, z, 1, 60, 11, 6, 3.8D, tint, false));
		EarthEffects.add(new LifeScenes.Petals(x, y + LifeRules.HEART, z, 1, 40, 9, 6, 4.2D, tint, true));
		GuardianScreen.hit(x, y + LifeRules.HEART, z, power * near, tint);
	}
}

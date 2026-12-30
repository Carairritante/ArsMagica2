package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.EntityWaterGuardian;
import am2.bosses.earth.EarthShow;
import am2.bosses.water.WaterRules;
import am2.bosses.water.WaterShow;
import net.minecraft.client.Minecraft;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import java.util.Locale;

/** Which picture goes with what the server tells of the Water Guardian (WaterShow). EarthEffects draws them. */
final class WaterEffects {
	private WaterEffects(){}

	/** v: which of WaterShow it is, a place, and what else there is. */
	static void show(Minecraft mc, int id, int seed, double[] v){
		if ((int)v[0] >= WaterShow.ORB_BURST){
			TideScenes.show(mc, id, v);
			return;
		}
		World world = mc.theWorld;
		EntityWaterGuardian boss = WaterScenes.boss(id);
		float[] tint = WaterBody.tint(boss);
		float[][] tones = WaterBody.tones(boss);
		double x = v[1], y = v[2], z = v[3], near = EarthEffects.felt(mc, x, y, z, 48);
		switch ((int)v[0]){
		case WaterShow.RISE:
			EarthEffects.add(new WaterScenes.Rise(id, x, EarthShow.ground(world, x, y, z, 2, 5), z));
			break;
		case WaterShow.NAME:
			opened(x, y, z, near, tint, tones, 0.95D);
			if (near > 0) GuardianScreen.name(StatCollector.translateToLocal("entity.arsmagica2.BossWaterGuardian.name"), StatCollector.translateToLocal("am2.guardian.water.title"), tint);
			break;
		case WaterShow.ENRAGE:
			EarthEffects.add(new WaterScenes.Deep(id, x, EarthShow.ground(world, x, y, z, 2, 5), z));
			break;
		case WaterShow.ENRAGED:
			opened(x, y, z, near, WaterBody.GREEN, WaterMesh.ABYSS, 1.2D);
			if (near > 0) GuardianScreen.name(StatCollector.translateToLocal("am2.guardian.water.enraged"), StatCollector.translateToLocal("am2.guardian.water.enraged.title"), WaterBody.GREEN);
			break;
		case WaterShow.DEATH:
			EarthEffects.add(new WaterScenes.Death(x, EarthShow.ground(world, x, y, z, 2, 5), z));
			GuardianScreen.hit(x, y + 2, z, 0.9D * near, GuardianDraw.WHITE);
			break;
		case WaterShow.CLONE_BURST:
			EarthEffects.add(new WaterScenes.Splash(x, y, z, 0.9D, tones));
			EarthEffects.add(new EarthScenes.Shout(x, y + 2, z, WaterBody.CORAL, 0.55D));
			GuardianScreen.hit(x, y + 2, z, 0.6D * near, WaterBody.CORAL);
			break;
		case WaterShow.CLONE_GONE:
			EarthEffects.add(new WaterScenes.Splash(x, y, z, 0.6D, tones));
			break;
		case WaterShow.SPIN:
			EarthEffects.add(new WaterScenes.Whirl(id, x, y, z, tones));
			break;
		case WaterShow.FLOOD_END:
		case WaterShow.FLOOD_ICE:
			for (EarthScenes.Scene s : EarthEffects.showing()){
				if (s instanceof WaterScenes.Flood) ((WaterScenes.Flood)s).end((int)v[0] == WaterShow.FLOOD_ICE);
				if (s instanceof WaterScenes.Geyser) s.life = Math.min(s.life, s.age());
			}
			break;
		case WaterShow.DRAWN:
			EarthEffects.add(new WaterScenes.Drawn(id, x, y, z, (int)v[4], tones));
			break;
		case WaterShow.NEEDLE:
			EarthEffects.add(new WaterScenes.Needle(new double[]{x, y, z}, new double[]{v[4], v[5], v[6]}, v[7], tones));
			break;
		case WaterShow.NEEDLE_END: {
			boolean found = false;
			for (EarthScenes.Scene s : EarthEffects.showing()) if (!found && s instanceof WaterScenes.Needle) found = ((WaterScenes.Needle)s).ended(x, y, z);
			for (EarthScenes.Scene s : EarthEffects.showing()) if (!found && s instanceof WaterScenes.Chaos) found = ((WaterScenes.Chaos)s).ended(x, z);
			EarthEffects.add(new WaterScenes.Splash(x, y, z, 0.28D, tones));
			break;
		}
		case WaterShow.CUT:
			EarthEffects.add(new WaterScenes.Cut(x, y, z, v[4], v[5], v[6] > 0, v[7], tones));
			break;
		case WaterShow.MELT:
			EarthEffects.add(new WaterScenes.Splash(x, y, z, 0.5D, tones));
			EarthEffects.add(new WaterScenes.Dive(id, x, y, z, tones));
			break;
		case WaterShow.GEYSER:
			EarthEffects.add(new WaterScenes.Geyser(x, y, z, v[4], v[5] / 20.0D, tones));
			break;
		case WaterShow.EMERGE:
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.45D, tint));
			break;
		case WaterShow.SPLIT:
			EarthEffects.add(new WaterScenes.Split(new double[]{x, y, z}, new double[]{v[4], v[5], v[6]}, tones));
			break;
		case WaterShow.CHAOS:
			EarthEffects.add(new WaterScenes.Chaos(id, x, y, z, (int)v[4], (int)v[5], tones));
			break;
		case WaterShow.WAVE:
			EarthEffects.add(new WaterScenes.Wave(x, y, z, v[4], v[5], v[6], v[7] / 20.0D, tones));
			break;
		case WaterShow.FLOOD:
			EarthEffects.add(new WaterScenes.Flood(id, x, y, z, v[4], v[5] / 20.0D, tones));
			GuardianScreen.hit(x, y + 1, z, 0.9D * near, tint);
			break;
		case WaterShow.WAVE_ICE:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof WaterScenes.Wave) ((WaterScenes.Wave)s).freeze();
			break;
		case WaterShow.DRAGON:
			EarthEffects.add(new WaterScenes.Dragon(id, x, y, z, tones));
			break;
		case WaterShow.DRAGON_AT:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof WaterScenes.Dragon && ((WaterScenes.Dragon)s).boss == id && !((WaterScenes.Dragon)s).over) ((WaterScenes.Dragon)s).at(v);
			break;
		case WaterShow.DRAGON_END:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof WaterScenes.Dragon && ((WaterScenes.Dragon)s).boss == id) ((WaterScenes.Dragon)s).end();
			EarthEffects.add(new WaterScenes.Splash(x, y - 0.8D, z, 1.3D, tones));
			EarthEffects.add(new EarthScenes.Blow(x, y - 0.8D, z, 0.75D, tint));
			GuardianScreen.hit(x, y, z, 0.9D * near, tint);
			break;
		case WaterShow.SPLASH: {
			float[] c = GuardianDraw.rgb((int)v[4]);
			EarthEffects.add(new WaterScenes.Splash(x, y + 1.6D, z, 0.29D, tones));
			if (v[5] <= 0) break;
			EarthEffects.add(new EarthScenes.Shout(x, y + 1.9D, z, c, 0.16D + 0.08D * v[5]));
			for (int i = GuardianBits.many((int)(14 * v[5])); i > 0; i--) GuardianBits.streak(x, y + 1.9D, z, GuardianBits.jitter(9), 2 + GuardianBits.jitter(6), GuardianBits.jitter(9), 0.5D, 0.06D, i % 3 == 0 ? GuardianDraw.WHITE : c);
			break;
		}
		case WaterShow.COLLAPSE:
			EarthEffects.add(new WaterScenes.Splash(x, y, z, 1.1D, tones));
			EarthEffects.add(new EarthScenes.Shout(x, y + 2, z, tint, 0.8D));
			GuardianScreen.hit(x, y + 2, z, 0.75D * near, tint);
			break;
		case WaterShow.ICE:
			if (v[4] == 1) EarthEffects.add(new ArcaneScenes.Shards(x, y + 1.8D, z, 0.9D, 24, 3, 0.20D, 0.8D, WaterBody.PALE));
			else if (v[4] == 2){
				EarthEffects.add(new WaterScenes.Spikes(id, x, EarthShow.ground(world, x, y, z, 2, 4), z));
				EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.5D, WaterBody.PALE));
				GuardianScreen.hit(x, y + 2, z, 0.8D * near, WaterBody.PALE);
			}else EarthEffects.add(new ArcaneScenes.Shards(x, y + 1.8D, z, 0.9D, 70, 8, 0.36D, 1.1D, WaterBody.PALE));
			break;
		case WaterShow.CALL:
			if (near > 0) call((int)v[4], tint);
			break;
		case WaterShow.DRANK:
			for (int i = GuardianBits.many(40); i > 0; i--) GuardianBits.inward(x, y + 2, z, 4, 0.45D, 0.07D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			break;
		default:
			break;
		}
	}

	private static void opened(double x, double y, double z, double near, float[] tint, float[][] tones, double power){
		EarthEffects.add(new EarthScenes.Shout(x, y + 2.4D, z, tint, power));
		EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.8D * power, tint));
		EarthEffects.add(new WaterScenes.Splash(x, y, z, 1.2D * power, tones));
		GuardianScreen.hit(x, y + 2.4D, z, power * near, tint);
	}

	private static void call(int action, float[] tint){
		if (action < 0 || action >= BossActions.values().length) return;
		String key = "am2.guardian.water." + BossActions.values()[action].name().toLowerCase(Locale.ENGLISH), text = StatCollector.translateToLocal(key);
		if (!text.equals(key)) ArcaneEffects.say(text, tint);
	}
}

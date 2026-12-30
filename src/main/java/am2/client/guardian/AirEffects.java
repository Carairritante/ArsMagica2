package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.EntityAirGuardian;
import am2.bosses.air.AirRules;
import am2.bosses.air.AirShow;
import am2.bosses.earth.EarthShow;
import net.minecraft.client.Minecraft;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import java.util.Locale;

/** Which picture goes with what the server tells of the Air Guardian (AirShow). They are drawn by EarthEffects, which draws for every Guardian. */
final class AirEffects {
	private AirEffects(){}

	/** The first value says what it is; the rest are as AirShow tells. */
	static void show(Minecraft mc, int id, int seed, double[] all){
		double[] v = new double[all.length - 1];
		System.arraycopy(all, 1, v, 0, v.length);
		World world = mc.theWorld;
		EntityAirGuardian boss = AirScenes.boss(id);
		float[] tint = AirBody.tint(boss);
		double x = v[0], y = v[1], z = v[2], near = EarthEffects.felt(mc, x, y, z, 48);
		switch ((int)all[0]){
		case AirShow.RISE:
			EarthEffects.add(new AirScenes.Rise(x, EarthShow.ground(world, x, y, z, 2, 5), z));
			break;
		case AirShow.OPEN:
			opened(x, y, z, near, AirBody.SKY, 0.85D);
			if (near > 0) GuardianScreen.name(StatCollector.translateToLocal("entity.arsmagica2.BossAirGuardian.name"), StatCollector.translateToLocal("am2.guardian.air.title"), AirBody.SKY);
			break;
		case AirShow.ENRAGE:
			EarthEffects.add(new AirScenes.Gather(x, y, z, AirRules.ENRAGE_BURST / 20.0D, AirBody.STORM));
			break;
		case AirShow.ENRAGED:
			opened(x, y, z, near, AirBody.STORM, 1.1D);
			if (near > 0) GuardianScreen.name(StatCollector.translateToLocal("am2.guardian.air.enraged"), StatCollector.translateToLocal("am2.guardian.air.enraged.title"), AirBody.STORM);
			break;
		case AirShow.DEATH:
			EarthEffects.add(new AirScenes.Death(x, EarthShow.ground(world, x, y, z, 2, 5), z, tint));
			GuardianScreen.hit(x, y + 2.5D, z, 0.9D * near, GuardianDraw.WHITE);
			break;
		case AirShow.CALL: {
			BossActions action = BossActions.values()[(int)v[3]];
			if (action == BossActions.SPINNING) EarthEffects.add(new AirScenes.Spin(id, x, y, z, tint));
			if (near > 0) ArcaneEffects.say(StatCollector.translateToLocal("am2.guardian.air." + action.name().toLowerCase(Locale.ENGLISH)), tint);
			break;
		}
		case AirShow.FOCUS: {
			int gone = (int)v[4];
			EarthEffects.add(new AirScenes.Feathers(x, y + 3.2D, z, gone * 3, 4, 3, 0.75D, 3.0D, tint));
			for (int i = GuardianBits.many(8 + 8 * gone); i > 0; i--) GuardianBits.streak(x, y + 3, z, GuardianBits.jitter(9), 2 + GuardianBits.jitter(6), GuardianBits.jitter(9), 0.45D, 0.06D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			if (gone > 1) GuardianScreen.hit(x, y + 3, z, 0.45D * near, tint);
			break;
		}
		case AirShow.STAGGER:
			EarthEffects.add(new AirScenes.Feathers(x, y + 3, z, 40, 9, 6, 0.6D, 3.0D, tint));
			EarthEffects.add(new ArcaneScenes.Shards(x, y + 2.4D, z, 1.0D, 60, 10, 0.36D, 1.2D, tint));
			EarthEffects.add(new EarthScenes.Shout(x, y + 2.4D, z, tint, 0.8D));
			GuardianScreen.hit(x, y + 2.4D, z, 0.85D * near, tint);
			EarthEffects.add(new AirScenes.Dizzy(id, x, y, z));
			break;
		case AirShow.WHIRL: {
			for (EarthScenes.Scene s : EarthEffects.showing())
				if (s instanceof AirScenes.Whirl && ((AirScenes.Whirl)s).number == (int)v[3]){
					((AirScenes.Whirl)s).at(x, y, z, v[4] > 0);
					return;
				}
			EarthEffects.add(new AirScenes.Whirl((int)v[3], x, y, z, tint));
			break;
		}
		case AirShow.WHIRL_END:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof AirScenes.Whirl && ((AirScenes.Whirl)s).number == (int)v[3]) ((AirScenes.Whirl)s).end();
			break;
		case AirShow.BLADE:
			EarthEffects.add(new AirScenes.Blade(new double[]{x, y, z}, new double[]{v[3], v[4], v[5]}, v[6], v[7] > 0, tint));
			break;
		case AirShow.BLADE_END:
			EarthEffects.add(new ArcaneScenes.Shards(x, y, z, 0.2D, 14, 7, 0.2D, 0.6D, tint));
			EarthEffects.add(new EarthScenes.Shout(x, y, z, tint, 0.18D));
			break;
		case AirShow.STEP:
			EarthEffects.add(new AirScenes.Step(x, EarthShow.ground(world, x, y, z, 1, 3), z, v[3], v[4], v[5], v[6], v.length < 8 || v[7] > 0, tint));
			break;
		case AirShow.SPIN_END:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof AirScenes.Spin) ((AirScenes.Spin)s).end();
			if (v[3] <= 0) break;
			EarthEffects.add(new AirScenes.Gale(x, y, z, 9, tint));
			EarthEffects.add(new EarthScenes.Blow(x, y - 0.3D, z, 0.75D, tint));
			EarthEffects.add(new AirScenes.Column(x, y, z, 14, 0.9D, tint));
			EarthEffects.add(new AirScenes.Feathers(x, y + 2, z, 26, 9, 9, 0.55D, 3.4D, tint));
			GuardianScreen.hit(x, y + 1.5D, z, 0.95D * near, tint);
			break;
		case AirShow.SOAR:
			EarthEffects.add(new AirScenes.Column(x, y, z, 18, 0.9D, tint));
			EarthEffects.add(new AirScenes.Gale(x, y, z, 3, tint));
			break;
		case AirShow.DIVE_AT: {
			for (EarthScenes.Scene s : EarthEffects.showing())
				if (s instanceof AirScenes.Dive && ((AirScenes.Dive)s).boss == id){
					((AirScenes.Dive)s).at(x, y, z, v[4] > 0);
					return;
				}
			EarthEffects.add(new AirScenes.Dive(id, x, y, z, tint));
			break;
		}
		case AirShow.DIVE_LAND:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof AirScenes.Dive && ((AirScenes.Dive)s).boss == id) ((AirScenes.Dive)s).end();
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.9D, tint));
			EarthEffects.add(new EarthScenes.Cracks(world, seed, x, y, z, 6, 8, tint, 3.0D));
			EarthEffects.add(new AirScenes.Gale(x, y, z, 8, tint));
			EarthEffects.add(new AirScenes.Feathers(x, y + 1, z, 16, 7, 8, 0.5D, 3.0D, tint));
			GuardianScreen.hit(x, y + 1, z, near, tint);
			break;
		case AirShow.STORM:
			EarthEffects.add(new AirScenes.Storm(id, x, y, z, v[3], tint));
			break;
		case AirShow.UPDRAFT:
			EarthEffects.add(new AirScenes.Column(x, y - 4, z, 20, 1.6D, tint));
			break;
		case AirShow.WAVE:
			EarthEffects.add(new AirScenes.Wave(x, y, z, AirRules.WAVE_REACH, tint));
			break;
		case AirShow.AIM:
			EarthEffects.add(new AirScenes.Aim(x, y, z, v[3], v[4], v[5], v[6] / 20.0D, v[7] > 0));
			break;
		case AirShow.STRUCK:
			EarthEffects.add(new ArcaneScenes.Shards(x, y + 1, z, 0.3D, 22, 9, 0.24D, 0.6D, tint));
			EarthEffects.add(new EarthScenes.Shout(x, y + 1, z, tint, 0.3D));
			EarthEffects.add(new AirScenes.Gale(x, y, z, 2, tint));
			break;
		case AirShow.GONE:
			EarthEffects.add(new AirScenes.Column(x, y, z, 8, 1.2D, tint));
			EarthEffects.add(new AirScenes.Feathers(x, y + 2, z, 40, 6, 5, 0.5D, 3.0D, tint));
			break;
		default:
			break;
		}
	}

	/** The wind that hid it goes in every direction, with feathers in it. */
	private static void opened(double x, double y, double z, double near, float[] tint, double power){
		EarthEffects.add(new EarthScenes.Shout(x, y + 2.8D, z, tint, power));
		EarthEffects.add(new EarthScenes.Blow(x, y - 0.3D, z, power * 0.8D, tint));
		EarthEffects.add(new AirScenes.Gale(x, y, z, 11 * power, tint));
		EarthEffects.add(new AirScenes.Feathers(x, y + 2.8D, z, 70, 12, 7, 0.5D, 3.8D, tint));
		GuardianScreen.hit(x, y + 2.8D, z, power * near, tint);
	}
}

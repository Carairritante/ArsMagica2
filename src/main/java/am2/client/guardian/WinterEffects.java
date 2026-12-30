package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.EntityWinterGuardian;
import am2.bosses.earth.EarthShow;
import am2.bosses.winter.WinterRules;
import am2.bosses.winter.WinterShow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import java.util.Arrays;
import java.util.Locale;

/** What the Winter Guardian's moves do to the world around it, as the server tells them (WinterShow). EarthEffects shows them; here is only which picture goes with what. */
final class WinterEffects {
	/** The long sound of a move that magic can break, and whose it is: it is played here so that it can be cut off. */
	private static PositionedSoundRecord gathering;
	private static int gathers = -1;

	private WinterEffects(){}

	private static void gather(int id, String sound, float volume, double x, double y, double z){
		hush(id);
		gathering = new PositionedSoundRecord(new ResourceLocation("arsmagica2", "guardian.winter." + sound), volume, 1.0F, (float)x, (float)y, (float)z);
		gathers = id;
		Minecraft.getMinecraft().getSoundHandler().playSound(gathering);
	}

	private static void hush(int id){
		if (gathering == null || gathers != id) return;
		Minecraft.getMinecraft().getSoundHandler().stopSound(gathering);
		gathering = null;
	}

	/** v as WinterShow.values makes it: x, y, z, what, and the rest. */
	static void show(Minecraft mc, int id, int seed, double[] v){
		World world = mc.theWorld;
		EntityWinterGuardian boss = WinterScenes.boss(id);
		float[] tint = WinterScenes.tint(boss);
		double x = v[0], y = v[1], z = v[2], near = EarthEffects.felt(mc, x, y, z, 48);
		double[] m = Arrays.copyOfRange(v, 4, v.length);
		switch ((int)v[3]){
		case WinterShow.EFFIGY:
			EarthEffects.add(new WinterScenes.Effigy(world, x, y, z));
			break;
		case WinterShow.RISE:
			EarthEffects.add(new WinterScenes.Rise(world, x, EarthShow.ground(world, x, y, z, 2, 5), z));
			break;
		case WinterShow.NAME:
			out(world, seed, x, y, z, near, tint, 0.9D);
			if (near > 0) GuardianScreen.name(StatCollector.translateToLocal("entity.arsmagica2.BossWinterGuardian.name"), StatCollector.translateToLocal("am2.guardian.winter.title"), tint);
			break;
		case WinterShow.ENRAGE:
			EarthEffects.add(new EarthScenes.Gathering(id, x, y, z, WinterRules.ENRAGE_BURST / 20.0D, WinterScenes.STORM));
			break;
		case WinterShow.ENRAGED:
			out(world, seed, x, y, z, near, WinterScenes.STORM, 1.15D);
			storm(boss);
			if (near > 0) GuardianScreen.name(StatCollector.translateToLocal("am2.guardian.winter.enraged"), StatCollector.translateToLocal("am2.guardian.winter.enraged.title"), WinterScenes.AURORA);
			break;
		case WinterShow.DEATH:
			EarthEffects.add(new WinterScenes.Death(seed, x, EarthShow.ground(world, x, y, z, 2, 5), z, tint));
			GuardianScreen.hit(x, y + 2.8D, z, 0.9D * near, GuardianDraw.WHITE);
			break;
		case WinterShow.IMPACT: {
			double power = m[0];
			EarthEffects.add(new EarthScenes.Blow(x, y, z, power, tint));
			if (power > 0.25D){
				EarthEffects.add(new WinterScenes.LateCracks(seed, x, y, z, 1.6D + 5.5D * power, 5 + (int)(6 * power), tint, 2.2D + 1.6D * power, boss != null && boss.isTitan() ? 0.3D : 0));
				EarthEffects.add(new EarthScenes.Slabs(world, seed, x, y, z, 1.2D + 3.4D * power));
			}
			WinterScenes.puff(x, y + 0.5D, z, (int)(14 + 60 * power), 4 + 8 * power, tint);
			WinterScenes.chunks(world, x, y + 0.4D, z, (int)(6 + 20 * power), 4 + 5 * power, 0.10D + 0.12D * power);
			GuardianScreen.hit(x, y, z, power * (0.25D + 0.75D * EarthEffects.felt(mc, x, y, z, 40)) * (near > 0 ? 1 : 0) * (m.length > 1 ? m[1] : 1), tint);
			break;
		}
		case WinterShow.SPIKES:
			EarthEffects.add(new WinterScenes.Road(world, seed, x, y, z, m[0], m[1], tint));
			break;
		case WinterShow.SPIKES_STOP:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof WinterScenes.Road) ((WinterScenes.Road)s).stop(x, z, m[0], m[1], m[2]);
			break;
		case WinterShow.FIST:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (fist(s, id, (int)m[3])) s.life = -1;
			EarthEffects.add(new WinterScenes.Fist(id, new double[]{x, y, z}, new double[]{m[0], m[1], m[2]}, (int)m[3], tint));
			EarthEffects.add(new EarthScenes.Shout(x, y, z, tint, 0.35D));
			GuardianScreen.hit(x, y, z, 0.35D * near, tint);
			break;
		case WinterShow.FIST_BACK:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (fist(s, id, (int)m[0])) ((WinterScenes.Fist)s).turn(new double[]{x, y, z}, (int)m[1]);
			if (m[1] < 0) break;
			// what drags someone over the ice is heard until it has them, or until they are free
			gather(id, "chain", 3.0F, x, y, z);
			EarthEffects.add(new EarthScenes.Shout(x, y, z, tint, 0.5D));
			EarthEffects.add(new ArcaneScenes.Shards(x, y, z, 0.5D, 26, 6, 0.22D, 0.8D, WinterScenes.PALE));
			GuardianScreen.hit(x, y, z, ((int)m[1] == mc.thePlayer.getEntityId() ? 1.0D : 0.6D) * near, tint);
			break;
		case WinterShow.FREED:
			hush(id);
			for (EarthScenes.Scene s : EarthEffects.showing()) if (fist(s, id, (int)m[0])) ((WinterScenes.Fist)s).free();
			break;
		case WinterShow.FIST_HOME:
			hush(id);
			for (EarthScenes.Scene s : EarthEffects.showing()) if (fist(s, id, (int)m[0])) ((WinterScenes.Fist)s).home();
			break;
		case WinterShow.CUT:
			EarthEffects.add(new WinterScenes.Cut(world, x, y, z, m[0], m[1], m[2], m[3], tint));
			break;
		case WinterShow.CUT_STOP:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof WinterScenes.Cut) ((WinterScenes.Cut)s).stop(x, z, m[0], m[1], m[2]);
			break;
		case WinterShow.CHARGE:
			EarthEffects.add(new WinterScenes.Charge(world, id, x, y, z, m[0], m[1], m[2], m[3] / 20.0D, tint));
			break;
		case WinterShow.HAIL:
			EarthEffects.add(new EarthScenes.Aim(x, y, z, m[0], m[1] / 20.0D));
			EarthEffects.add(new WinterScenes.Icicle(seed, x, y, z, m[1], 3.4D, 1.8D, tint));
			break;
		case WinterShow.ZERO:
			gather(id, "zero", 6.0F, x, y + 2, z);
			EarthEffects.add(new WinterScenes.Zero(id, x, EarthShow.ground(world, x, y, z, 2, 5), z, m[0], tint));
			for (int i = 0; i < 4; i++){
				double[] p = WinterRules.pillar(x, z, m[0], i);
				double g = EarthShow.ground(world, p[0], y, p[1], 3, 6), lands = WinterRules.ZERO_PILLARS + i * 5 - 1;
				EarthEffects.add(new EarthScenes.Aim(p[0], g, p[1], 2.0D, lands / 20.0D));
				EarthEffects.add(new WinterScenes.Icicle(seed + i, p[0], g, p[1], lands, 7.5D, (WinterRules.ZERO_SHATTER - lands) / 20.0D, tint));
			}
			break;
		case WinterShow.ZERO_ENDS:
			hush(id);
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof WinterScenes.Zero && ((WinterScenes.Zero)s).boss == id) ((WinterScenes.Zero)s).end(m[0] > 0);
			EarthEffects.add(new EarthScenes.Shout(x, y + 3.5D, z, tint, m[0] > 0 ? 0.9D : 1.6D));
			EarthEffects.add(new EarthScenes.Blow(x, y, z, m[0] > 0 ? 0.7D : 1.3D, tint));
			GuardianScreen.hit(x, y + 3.5D, z, (m[0] > 0 ? 0.8D : 1.2D) * near, WinterScenes.PALE);
			break;
		case WinterShow.ENCASED:
			EarthEffects.add(new WinterScenes.Encased((int)m[0], x, y, z, m[1], tint));
			break;
		case WinterShow.THAW:
			EarthEffects.add(new WinterScenes.Melt(id, x, y, z));
			EarthEffects.add(new EarthScenes.Shout(x, y, z, WinterScenes.HEAT, 0.8D));
			GuardianScreen.hit(x, y, z, 0.75D * near, WinterScenes.HEAT);
			break;
		case WinterShow.SHOCK:
			EarthEffects.add(new EarthScenes.Shout(x, y, z, WinterScenes.HEAT, 0.9D));
			EarthEffects.add(new EarthScenes.Shout(x, y, z, WinterScenes.FROST, 1.3D));
			EarthEffects.add(new EarthScenes.Blow(x, y - 2.4D, z, 0.9D, WinterScenes.FROST));
			EarthEffects.add(new ArcaneScenes.Shards(x, y, z, 1.2D, 90, 12, 0.40D, 1.4D, WinterScenes.PALE));
			WinterScenes.chunks(world, x, y, z, 26, 8, 0.22D);
			WinterScenes.puff(x, y, z, 50, 9, WinterScenes.HEAT);
			GuardianScreen.hit(x, y, z, 1.1D * near, WinterScenes.PALE);
			break;
		case WinterShow.FROZEN_OVER:
			for (int i = GuardianBits.many(50); i > 0; i--) GuardianBits.inward(x, y, z, 4.5D, 0.45D, 0.07D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			EarthEffects.add(new EarthScenes.Shout(x, y, z, tint, 0.45D));
			break;
		case WinterShow.ANSWER: {
			float[] c = GuardianDraw.rgb((int)m[0]);
			EarthEffects.add(new EarthScenes.Shout(x, y, z, c, 0.75D));
			for (int i = GuardianBits.many(46); i > 0; i--) GuardianBits.streak(x, y, z, GuardianBits.jitter(11), 2 + GuardianBits.jitter(9), GuardianBits.jitter(11), 0.6D, 0.07D, i % 3 == 0 ? GuardianDraw.WHITE : c);
			GuardianScreen.hit(x, y, z, 0.6D * near, c);
			break;
		}
		case WinterShow.TITAN_GATHER:
			EarthEffects.add(new EarthScenes.Gathering(id, x, y, z, WinterRules.ENRAGE_BURST / 20.0D, WinterScenes.AURORA));
			break;
		case WinterShow.TITAN:
			out(world, seed, x, y, z, near, WinterScenes.AURORA, 1.5D);
			EarthEffects.add(new WinterScenes.Throne(world, seed, x, y, z));
			storm(boss);
			if (near > 0) GuardianScreen.name(StatCollector.translateToLocal("am2.guardian.winter.titan"), StatCollector.translateToLocal("am2.guardian.winter.titan.title"), WinterScenes.AURORA);
			break;
		case WinterShow.GLACIER:
			EarthEffects.add(new WinterScenes.Glacier(world, seed, x, y, z, (int)m[1], Arrays.copyOfRange(m, 2, 2 + (int)m[0]), tint));
			break;
		case WinterShow.MOON:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof WinterScenes.Moon && ((WinterScenes.Moon)s).boss == id) s.life = -1;
			gather(id, "moon", 6.0F, x, y + 8, z);
			EarthEffects.add(new WinterScenes.Moon(id, seed, x, y, z));
			break;
		case WinterShow.MOON_AIMS:
			EarthEffects.add(new EarthScenes.Aim(x, y, z, m[0], m[1] / 20.0D));
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof WinterScenes.Moon && ((WinterScenes.Moon)s).boss == id) ((WinterScenes.Moon)s).aim(x, y, z);
			break;
		case WinterShow.MOON_ENDS:
			hush(id);
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof WinterScenes.Moon && ((WinterScenes.Moon)s).boss == id) ((WinterScenes.Moon)s).end(world, m[0] > 0);
			if (m[0] > 0){
				// where it would have fallen is safe now
				for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof EarthScenes.Aim && Math.hypot(s.x - x, s.z - z) < 0.5D) s.life = -1;
				GuardianScreen.hit(x, y + 14, z, 0.9D * near, WinterScenes.HEAT);
				break;
			}
			EarthEffects.add(new EarthScenes.Shout(x, y + 4, z, WinterScenes.AURORA, 2.2D));
			EarthEffects.add(new WinterScenes.Frostfall(x, y, z, 22));
			EarthEffects.add(new WinterScenes.LateCracks(seed, x, y, z, 14, 13, WinterScenes.AURORA, 7, 0.45D));
			GuardianScreen.hit(x, y + 2, z, 1.4D * near, WinterScenes.PALE);
			break;
		case WinterShow.TITAN_FIST:
			EarthEffects.add(new EarthScenes.Aim(x, y, z, m[0], m[1] / 20.0D));
			EarthEffects.add(new WinterScenes.TitanFist(seed, x, y, z, m[1] / 20.0D, (int)m[2], tint));
			break;
		case WinterShow.HANDS:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof WinterScenes.Hands && ((WinterScenes.Hands)s).boss == id) s.life = -1;
			EarthEffects.add(new WinterScenes.Hands(id, x, y, z, m[0] / 20.0D, m[1], tint));
			break;
		case WinterShow.CALL:
			if (near > 0) call((int)m[0], tint);
			break;
		default:
			break;
		}
	}

	private static boolean fist(EarthScenes.Scene s, int id, int side){
		return s instanceof WinterScenes.Fist && ((WinterScenes.Fist)s).boss == id && ((WinterScenes.Fist)s).side == side && !((WinterScenes.Fist)s).isHome();
	}

	/** The fist of a side that is away, or null. The last one: an older one may be on its way out of the list. */
	static WinterScenes.Fist fist(EntityWinterGuardian boss, int side){
		WinterScenes.Fist found = null;
		for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof WinterScenes.Fist && s.life > s.age() && ((WinterScenes.Fist)s).boss == boss.getEntityId() && ((WinterScenes.Fist)s).side == side) found = (WinterScenes.Fist)s;
		return found;
	}

	/** Its blizzard, also for whoever came when it was already blowing. */
	static void storm(EntityWinterGuardian boss){
		if (boss == null) return;
		for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof WinterScenes.Storm && ((WinterScenes.Storm)s).boss == boss.getEntityId()) return;
		boolean closed = boss.getArena().isOpen();
		EarthEffects.add(new WinterScenes.Storm(boss.getEntityId(), closed ? boss.getArena().x() : boss.posX, closed ? boss.getArena().y() : boss.posY, closed ? boss.getArena().z() : boss.posZ));
	}

	/** The storm it stood in flies apart. */
	private static void out(World world, int seed, double x, double y, double z, double near, float[] tint, double power){
		EarthEffects.add(new EarthScenes.Shout(x, y + 2.8D, z, tint, power));
		EarthEffects.add(new EarthScenes.Blow(x, y, z, power, tint));
		EarthEffects.add(new EarthScenes.Cracks(world, seed, x, y, z, 8.0D * power, 9, tint, 4.5D));
		EarthEffects.add(new ArcaneScenes.Shards(x, y + 2.4D, z, 2.0D, 90, 12, 0.38D, 1.4D, WinterScenes.PALE));
		WinterScenes.puff(x, y + 2, z, 120, 14, tint);
		WinterScenes.chunks(world, x, y + 1, z, 30, 9, 0.2D);
		GuardianScreen.hit(x, y + 2.8D, z, power * near, tint);
	}

	private static void call(int action, float[] tint){
		if (action < 0 || action >= BossActions.values().length) return;
		String key = "am2.guardian.winter." + BossActions.values()[action].name().toLowerCase(Locale.ENGLISH), text = StatCollector.translateToLocal(key);
		if (!text.equals(key)) ArcaneEffects.say(text, tint);
	}
}

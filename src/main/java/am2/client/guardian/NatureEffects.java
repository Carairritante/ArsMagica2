package am2.client.guardian;

import am2.AMCore;
import am2.bosses.BossActions;
import am2.bosses.EntityNatureGuardian;
import am2.bosses.earth.EarthShow;
import am2.bosses.nature.NatureRules;
import am2.bosses.nature.NatureShow;
import net.minecraft.client.Minecraft;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

/** Which picture goes with what the server tells of the Nature Guardian (NatureShow). EarthEffects draws them, as for every Guardian. */
final class NatureEffects {
	private NatureEffects(){}

	/** All: the first value says what, the others belong to it. */
	static void show(Minecraft mc, int id, int seed, double[] all){
		double[] v = new double[all.length - 1];
		System.arraycopy(all, 1, v, 0, v.length);
		World world = mc.theWorld;
		EntityNatureGuardian boss = NatureScenes.boss(id);
		int season = NatureBody.season(boss);
		float[] tint = NatureBody.tint(boss);
		float[][] leaves = NatureBody.leaves(boss);
		double x = v[0], y = v[1], z = v[2], near = EarthEffects.felt(mc, x, y, z, 48);
		switch ((int)all[0]){
		case NatureShow.RISE:
			EarthEffects.add(new NatureScenes.Rise(world, x, EarthShow.ground(world, x, y, z, 2, 5), z));
			break;
		case NatureShow.NAME:
			opened(world, seed, x, y, z, near, tint, leaves, 0.9D);
			if (near > 0) GuardianScreen.name(StatCollector.translateToLocal("entity.arsmagica2.BossNatureGuardian.name"), StatCollector.translateToLocal("am2.guardian.nature.title"), tint);
			break;
		case NatureShow.ENRAGE:
			EarthEffects.add(new EarthScenes.Gathering(id, x, y, z, NatureRules.ENRAGE_BURST / 20.0D, v[3] > 0 ? NatureBody.FROST : NatureBody.AUTUMN));
			EarthEffects.add(NatureScenes.Leaves.into(x, y + 2.7D, z, 11, 90, 1.0D, 0.8D, leaves));
			break;
		case NatureShow.ENRAGED:
			if (v[3] > 0){
				opened(world, seed, x, y, z, near, NatureBody.FROST, new float[][]{GuardianDraw.WHITE, NatureBody.FROST, {0.62F, 0.72F, 0.84F}}, 1.5D);
				EarthEffects.add(new ArcaneScenes.Shards(x, y + 2.6D, z, 1.5D, 90, 13, 0.3D, 1.6D, NatureBody.FROST));
				if (near > 0) GuardianScreen.name(StatCollector.translateToLocal("am2.guardian.nature.winter"), StatCollector.translateToLocal("am2.guardian.nature.winter.title"), NatureBody.FROST);
				break;
			}
			opened(world, seed, x, y, z, near, NatureBody.AUTUMN, new float[][]{NatureBody.AUTUMN, {0.86F, 0.14F, 0.10F}, NatureBody.GOLDEN}, 1.2D);
			if (near > 0) GuardianScreen.name(StatCollector.translateToLocal("am2.guardian.nature.enraged"), StatCollector.translateToLocal("am2.guardian.nature.enraged.title"), NatureBody.AUTUMN);
			break;
		case NatureShow.DEATH:
			EarthEffects.add(new NatureScenes.Death(world, x, EarthShow.ground(world, x, y, z, 2, 5), z));
			GuardianScreen.hit(x, y + 2.7D, z, 0.9D * near, GuardianDraw.WHITE);
			break;
		case NatureShow.CALL:
			if (near > 0) call((int)v[3], tint);
			break;
		case NatureShow.SWEEP:
			EarthEffects.add(new NatureScenes.Sweep(x, y, z, v[3], (int)v[4], tint, leaves));
			break;
		case NatureShow.SWEEP_WARN:
			EarthEffects.add(new NatureScenes.Fan(world, id, x, y, z, v[3] / 20.0D, v[4] > 1));
			break;
		case NatureShow.SINK:
			EarthEffects.add(new NatureScenes.Sink(world, seed, x, y, z, tint, leaves));
			break;
		case NatureShow.CRESCENT:
			EarthEffects.add(new NatureScenes.Crescent(world, x, y, z, v[3], v[4], v[5] / 20.0D, v[6], tint, leaves));
			break;
		case NatureShow.SCYTHE:
			EarthEffects.add(new NatureScenes.Flying(world, id, new double[]{x, y, z}, new double[]{v[3], v[4], v[5]}, v[6], v[7], v[8], season, tint));
			break;
		case NatureShow.SCYTHE_BACK:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof NatureScenes.Flying && ((NatureScenes.Flying)s).boss == id && ((NatureScenes.Flying)s).turned(x, y, z)) break;
			EarthEffects.add(new NatureScenes.Returned(new double[]{x, y, z}, new double[]{v[3], v[4], v[5]}, v[6], season));
			EarthEffects.add(new EarthScenes.Shout(x, y, z, ArcaneBody.PALE, 0.6D));
			EarthEffects.add(new ArcaneScenes.Shards(x, y, z, 0.6D, 26, 7, 0.2D, 0.8D, ArcaneBody.PALE));
			GuardianScreen.hit(x, y, z, 0.6D * near, ArcaneBody.PALE);
			break;
		case NatureShow.SPIN:
			EarthEffects.add(new NatureScenes.Whirl(id, x, y, z, tint, leaves));
			break;
		case NatureShow.SPIN_END:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof NatureScenes.Whirl) ((NatureScenes.Whirl)s).end(id);
			break;
		case NatureShow.CHARGE:
			EarthEffects.add(new NatureScenes.Charge(world, id, x, y, z, v[3], v[4], v[5] / 20.0D, v[6], tint));
			break;
		case NatureShow.BASH:
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.45D, tint));
			EarthEffects.add(new ArcaneScenes.Shards(x, y, z, 0.5D, 30, 8, 0.2D, 0.8D, GuardianDraw.WHITE));
			EarthEffects.add(NatureScenes.Leaves.thrown(x, y, z, 0.6D, 22, 7, 4, 1.8D, leaves));
			GuardianScreen.hit(x, y, z, 0.65D * near, tint);
			break;
		case NatureShow.ROOTS:
			EarthEffects.add(new NatureScenes.Roots(world, seed, x, y, z, v[3], v[4] / 20.0D, v[5] > 0, tint));
			break;
		case NatureShow.BURROW:
			EarthEffects.add(new NatureScenes.Burrow(world, new double[]{x, y, z}, new double[]{v[3], v[4], v[5]}, v[6], tint));
			break;
		case NatureShow.BLOOM:
			EarthEffects.add(new NatureScenes.Garden(id, x, EarthShow.ground(world, x, y, z, 2, 4), z));
			EarthEffects.add(new EarthScenes.Shout(x, y + 2.7D, z, NatureBody.SPRING, 0.8D));
			EarthEffects.add(NatureScenes.Leaves.thrown(x, y + 2.4D, z, 0.8D, 70, 9, 5, 3.0D, new float[][]{NatureBody.PETAL, NatureBody.AUTUMN, {0.46F, 0.84F, 0.34F}}).on(y));
			GuardianScreen.hit(x, y + 2.5D, z, 0.7D * near, NatureBody.SPRING);
			break;
		case NatureShow.BLOSSOM_END: {
			boolean cut = v[3] > 0;
			EarthEffects.add(NatureScenes.Leaves.thrown(x, y + 1.3D, z, 0.6D, cut ? 60 : 20, cut ? 6 : 2, cut ? 5 : 2, 2.6D, new float[][]{NatureBody.PETAL, {0.9F, 0.16F, 0.18F}, {1, 0.45F, 0.36F}}).on(y));
			if (!cut) break;
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.35D, NatureBody.PETAL));
			EarthEffects.add(new NatureScenes.Soul(x, y + 0.8D, z, seed, 0.6D, 2.4D));
			GuardianScreen.hit(x, y + 1, z, 0.35D * near, NatureBody.PETAL);
			break;
		}
		case NatureShow.HARVEST:
			EarthEffects.add(new NatureScenes.Harvest(id, x, y, z));
			break;
		case NatureShow.HARVEST_LINE:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof NatureScenes.Harvest && ((NatureScenes.Harvest)s).boss == id) ((NatureScenes.Harvest)s).aim(world, v);
			break;
		case NatureShow.HARVEST_CUT:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof NatureScenes.Harvest && ((NatureScenes.Harvest)s).boss == id) ((NatureScenes.Harvest)s).cut(world);
			break;
		case NatureShow.HARVEST_BREAK:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof NatureScenes.Harvest && ((NatureScenes.Harvest)s).boss == id) ((NatureScenes.Harvest)s).fail();
			break;
		case NatureShow.TREE:
			EarthEffects.add(new NatureScenes.Tree(world, id, x, y, z, v[3], v[4], v[5]));
			GuardianScreen.hit(x, y + 5, z, 0.6D * near, tint);
			break;
		case NatureShow.SLAM:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof NatureScenes.Tree && ((NatureScenes.Tree)s).boss == id) ((NatureScenes.Tree)s).slam((int)v[3], v[4] / 20.0D);
			break;
		case NatureShow.TREE_END:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof NatureScenes.Tree && ((NatureScenes.Tree)s).boss == id) ((NatureScenes.Tree)s).end(v[3] > 0);
			break;
		case NatureShow.REAP:
			EarthEffects.add(new NatureScenes.Reap(id, x, y, z, v[3], season, tint));
			break;
		case NatureShow.REAP_END:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof NatureScenes.Reap && ((NatureScenes.Reap)s).boss == id) ((NatureScenes.Reap)s).end();
			break;
		case NatureShow.SHIELD: {
			double yaw = boss == null ? 0 : Math.toRadians(boss.bodyYaw), px = x - Math.sin(yaw) * 1.3D, pz = z + Math.cos(yaw) * 1.3D;
			boolean gone = v[3] <= 0, fire = v[4] > 0;
			float[] c = fire ? GuardianDraw.EMBER : tint;
			EarthEffects.add(new ArcaneScenes.Shards(px, y + 2.2D, pz, 0.6D, gone ? 80 : 12, gone ? 10 : 5, gone ? 0.36D : 0.16D, gone ? 1.4D : 0.7D, c));
			if (fire) for (int i = GuardianBits.many(14); i > 0; i--) GuardianBits.mote(px + GuardianBits.jitter(0.8D), y + 1.2D + 2 * GuardianBits.RANDOM.nextDouble(), pz + GuardianBits.jitter(0.8D), GuardianBits.jitter(1), 2.4D, GuardianBits.jitter(1), 0.8D, 0.08D, i % 3 == 0 ? GuardianDraw.GOLD : GuardianDraw.EMBER);
			if (!gone) break;
			EarthEffects.add(new EarthScenes.Shout(px, y + 2.2D, pz, c, 0.85D));
			EarthEffects.add(NatureScenes.Leaves.thrown(px, y + 2.2D, pz, 0.6D, 50, 7, 5, 2.4D, leaves).on(y));
			if (world != null) for (int i = GuardianBits.many(24); i > 0; i--) GuardianBits.chip(world, NatureScenes.bark(world, px, y + 2, pz), px, y + 2.2D, pz, GuardianBits.jitter(7), 3 + 5 * GuardianBits.RANDOM.nextDouble(), GuardianBits.jitter(7), 1.8D, 0.16D);
			GuardianScreen.hit(px, y + 2.2D, pz, 0.8D * near, c);
			break;
		}
		case NatureShow.SHIELD_GROWN:
		case NatureShow.DRANK:
			EarthEffects.add(NatureScenes.Leaves.into(x, y + 2.3D, z, 5, 40, 0.3D, 0.6D, new float[][]{NatureBody.SPRING, {0.46F, 0.84F, 0.34F}, leaves[0]}));
			for (int i = GuardianBits.many(24); i > 0; i--) GuardianBits.inward(x, y + 2.4D, z, 4.5D, 0.45D, 0.06D, i % 3 == 0 ? GuardianDraw.WHITE : NatureBody.SPRING);
			break;
		case NatureShow.DRYAD: {
			int count = (int)v[3];
			double g = EarthShow.ground(world, x, y, z, 2, 5) ;
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof NatureScenes.Dryad && Math.abs(s.x - x) + Math.abs(s.z - z) < 40) s.life = Math.min(s.life, s.age() + 0.4D);
			EarthEffects.add(new NatureScenes.Dryad(x, g, z, count));
			EarthEffects.add(new NatureScenes.Soul(x, g + 0.4D, z, seed, 0.5D, 2.2D));
			EarthEffects.add(NatureScenes.Leaves.thrown(x, g + 1, z, 0.4D, 26, 3, 3, 2.4D, new float[][]{NatureBody.PETAL, {0.46F, 0.84F, 0.34F}}).on(g));
			if (count >= 4) GuardianScreen.hit(x, g + 1, z, 0.3D * near, NatureBody.AUTUMN);
			break;
		}
		default:
			break;
		}
	}

	/** He opens: rings of air, the ground breaks, and every leaf he has flies. */
	private static void opened(World world, int seed, double x, double y, double z, double near, float[] tint, float[][] leaves, double power){
		EarthEffects.add(new EarthScenes.Shout(x, y + 2.8D, z, tint, power));
		EarthEffects.add(new EarthScenes.Blow(x, y, z, power, tint));
		EarthEffects.add(new EarthScenes.Cracks(world, seed, x, y, z, 8.0D * power, 9, tint, 4.0D));
		EarthEffects.add(NatureScenes.Leaves.thrown(x, y + 2.6D, z, 1.2D, (int)(130 * power), 12, 7, 4.2D, leaves).on(y));
		GuardianScreen.hit(x, y + 2.8D, z, power * near, tint);
	}

	private static void call(int action, float[] tint){
		if (action < 0 || action >= BossActions.values().length) return;
		String key = "am2.guardian.nature." + BossActions.values()[action].name().toLowerCase(java.util.Locale.ENGLISH), text = StatCollector.translateToLocal(key);
		if (!text.equals(key)) ArcaneEffects.say(text, tint);
	}

	/** The air around a Guardian that is drawn is of his season. */
	static void season(EntityNatureGuardian boss){
		if (AMCore.config.NoGFX() || boss.getCurrentAction() == BossActions.RISING) return;
		for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof NatureScenes.Season && ((NatureScenes.Season)s).boss == boss.getEntityId()) return;
		EarthEffects.add(new NatureScenes.Season(boss.getEntityId()));
	}
}

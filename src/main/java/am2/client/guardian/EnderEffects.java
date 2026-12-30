package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.EntityEnderGuardian;
import am2.bosses.earth.EarthShow;
import am2.bosses.ender.EnderRules;
import am2.bosses.ender.EnderShow;
import am2.bosses.magic.SpellElement;
import net.minecraft.client.Minecraft;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

/**
 * What the Ender Guardian's moves do to the world around him, as the server tells them (EnderShow). They are shown by
 * EarthEffects, which draws for every Guardian; here is only which picture goes with what, and the names he calls.
 */
final class EnderEffects {
	private EnderEffects(){}

	static void show(Minecraft mc, int kind, int id, int seed, double[] v){
		World world = mc.theWorld;
		EntityEnderGuardian boss = EnderScenes.boss(id);
		boolean enraged = boss != null && boss.isEnraged();
		float[] tint = EnderBody.tint(boss);
		double size = boss == null ? EnderRules.SIZE : boss.size();
		double x = v[0], y = v[1], z = v[2], near = EarthEffects.felt(mc, x, y, z, 72);
		switch (kind){
		case EnderShow.RISE:
			EarthEffects.add(new EnderScenes.Rise(id, x, EarthShow.ground(world, x, y, z, 2, 5), z));
			break;
		case EnderShow.NAME:
			opened(x, y, z, near, tint, 1.4D);
			if (near > 0) GuardianScreen.name(StatCollector.translateToLocal("entity.arsmagica2.BossEnderGuardian.name"), StatCollector.translateToLocal("am2.guardian.ender.title"), tint);
			break;
		case EnderShow.ENRAGE:
			EarthEffects.add(new EarthScenes.Gathering(id, x, y, z, EnderRules.ENRAGE_BURST / 20.0D, EnderBody.PEARL));
			EarthEffects.add(new EnderScenes.Pool(x, EarthShow.ground(world, x, y, z, 2, 5), z, 7.5D, 1.4D, 0.8D, 0.5D, EnderBody.PEARL));
			break;
		case EnderShow.ENRAGED:
			opened(x, y, z, near, EnderBody.PEARL, 1.8D);
			if (near > 0) GuardianScreen.name(StatCollector.translateToLocal("am2.guardian.ender.enraged"), StatCollector.translateToLocal("am2.guardian.ender.enraged.title"), EnderBody.PEARL);
			break;
		case EnderShow.DEATH:
			EarthEffects.add(new EnderScenes.Death(x, EarthShow.ground(world, x, y, z, 2, 5), z, tint, size));
			GuardianScreen.hit(x, y + 2.5D, z, 0.9D * near, GuardianDraw.WHITE);
			break;
		case EnderShow.STEP:
			EarthEffects.add(new EnderScenes.Pool(x, y, z, 3.6D, 0.15D, 0.12D, 0.25D, tint));
			EarthEffects.add(new EnderScenes.Pool(v[3], v[4], v[5], 3.6D, 0.30D, v[6] / 20.0D, 0.3D, tint));
			EarthEffects.add(new EnderScenes.Seam(x, y, z, v[3], v[5], v[6] / 20.0D, tint));
			EarthEffects.add(new ArcaneScenes.Shards(x, y + 2.0D * size, z, 1.2D * size, 40, 5, 0.34D, 0.6D, tint));
			for (int i = GuardianBits.many(50); i > 0; i--) GuardianBits.inward(x, y + 0.3D, z, 5.5D, 0.35D, 0.07D, i % 3 == 0 ? EnderBody.PALE : tint);
			break;
		case EnderShow.CLAW:
			EarthEffects.add(new EnderScenes.Claw(x, y, z, v[3], v[4], tint));
			GuardianScreen.hit(x + v[3] * 3, y + 2.4D, z + v[4] * 3, 0.55D * EarthEffects.felt(mc, x, y, z, 20), tint);
			break;
		case EnderShow.CRESCENT:
			EarthEffects.add(new EnderScenes.Crescent(new double[]{x, y, z}, new double[]{v[3], v[4], v[5]}, v[6], (int)v[7], tint));
			break;
		case EnderShow.PEARL:
			EarthEffects.add(new EnderScenes.Pearl(new double[]{x, y, z}, new double[]{v[3], v[4], v[5]}, v[6], tint));
			break;
		case EnderShow.ENDED: {
			boolean pearl = v[3] > 0;
			for (EarthScenes.Scene s : EarthEffects.showing()) if (pearl ? s instanceof EnderScenes.Pearl && ((EnderScenes.Pearl)s).ended(x, y, z) : s instanceof EnderScenes.Crescent && ((EnderScenes.Crescent)s).ended(x, y, z)) break;
			EarthEffects.add(new ArcaneScenes.Shards(x, y, z, 0.4D, pearl ? 26 : 44, 11, 0.34D, 0.8D, tint));
			EarthEffects.add(new EarthScenes.Blow(x, y - 0.3D, z, 0.3D, tint));
			break;
		}
		case EnderShow.THROWN: {
			EarthEffects.add(new EnderScenes.Slit(x, y + 1, z, 1.6D, 0.8D, 0.6D, tint));
			EarthEffects.add(new EnderScenes.Slit(v[3], v[4] + 1, v[5], 1.6D, 0.8D, 0.8D, tint));
			for (int i = GuardianBits.many(24); i > 0; i--) GuardianBits.inward(v[3], v[4] + 1, v[5], 2.5D, 0.4D, 0.06D, i % 3 == 0 ? EnderBody.PALE : tint);
			GuardianScreen.hit(v[3], v[4] + 1, v[5], 0.45D * EarthEffects.felt(mc, v[3], v[4], v[5], 12), tint);
			break;
		}
		case EnderShow.HOLE:
			EarthEffects.add(new EnderScenes.Hole(id, x, y, z, tint));
			break;
		case EnderShow.HOLE_BREAK:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof EnderScenes.Hole) ((EnderScenes.Hole)s).end();
			EarthEffects.add(new EarthScenes.Shout(x, y + EnderRules.HOLE_HIGH, z, tint, 1.7D));
			EarthEffects.add(new ArcaneScenes.Shards(x, y + EnderRules.HOLE_HIGH, z, 3.0D, 150, 20, 0.7D, 1.7D, tint));
			GuardianScreen.hit(x, y + 4, z, 0.95D * near, tint);
			break;
		case EnderShow.ROAR:
			EarthEffects.add(new EarthScenes.Shout(x, y + 3.2D * size, z, tint, 1.7D));
			EarthEffects.add(new EnderScenes.Roar(x, EarthShow.ground(world, x, y, z, 2, 5), z, tint));
			GuardianScreen.hit(x, y + 3.2D, z, 0.95D * near, tint);
			break;
		case EnderShow.COCOON:
			EarthEffects.add(new EnderScenes.Cocoon(id, x, y, z, tint));
			break;
		case EnderShow.COCOON_BREAK:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof EnderScenes.Cocoon) ((EnderScenes.Cocoon)s).end();
			EarthEffects.add(new ArcaneScenes.Shards(x, y + 2.3D * size, z, 3.0D, 120, 13, 0.62D, 1.3D, EnderBody.PALE));
			EarthEffects.add(new EarthScenes.Shout(x, y + 2.3D * size, z, EnderBody.PALE, 1.3D));
			GuardianScreen.hit(x, y + 2.3D, z, 0.8D * near, EnderBody.PALE);
			break;
		case EnderShow.BURST:
			EarthEffects.add(new EarthScenes.Shout(x, y + 2.3D * size, z, tint, 1.2D));
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 1.25D, tint));
			EarthEffects.add(new ArcaneScenes.Shards(x, y + 2.3D * size, z, 2.0D, 90, 18, 0.55D, 1.0D, tint));
			GuardianBits.burst(world, x, y, z, 0.7D, tint);
			GuardianScreen.hit(x, y + 1.5D, z, 0.75D * near, tint);
			break;
		case EnderShow.LANE:
			EarthEffects.add(new EnderScenes.Lane(id, new double[]{x, y, z}, new double[]{v[3], v[4], v[5]}, v[6], v[7], tint));
			break;
		case EnderShow.HANDS:
			EarthEffects.add(new EnderScenes.Hands(seed, x, y, z, v[3], v[4], tint));
			break;
		case EnderShow.EYE:
			EarthEffects.add(new EnderScenes.Eye(x, y, z, v[3], tint));
			break;
		case EnderShow.GAZE:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof EnderScenes.Eye && Math.abs(s.x - x) + Math.abs(s.z - z) < 1) ((EnderScenes.Eye)s).gaze(v[3] > 0);
			GuardianScreen.hit(x, y, z, (v[3] > 0 ? 1.0D : 0.45D) * near, tint);
			break;
		case EnderShow.EYE_BREAK:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof EnderScenes.Eye) ((EnderScenes.Eye)s).end();
			EarthEffects.add(new ArcaneScenes.Shards(x, y, z, 3.4D, 170, 19, 0.8D, 1.6D, EnderBody.PALE));
			EarthEffects.add(new EarthScenes.Shout(x, y, z, EnderBody.PALE, 1.9D));
			GuardianScreen.hit(x, y, z, 1.0D * near, EnderBody.PALE);
			break;
		case EnderShow.MEMORY:
			EarthEffects.add(new EnderScenes.Memory(id, x, y, z, v[4] > 0, EnderBody.tint(SpellElement.byId((int)v[3]))));
			break;
		case EnderShow.STAGGER:
			EarthEffects.add(new ArcaneScenes.Shards(x, y + 2.8D * size, z, 1.3D, 70, 12, 0.5D, 1.0D, tint));
			EarthEffects.add(new EarthScenes.Shout(x, y + 2.8D * size, z, GuardianDraw.WHITE, 1.0D));
			GuardianScreen.hit(x, y + 2.8D, z, 0.6D * near, GuardianDraw.WHITE);
			break;
		case EnderShow.MORE:
			more(mc, world, (int)v[3], id, seed, v, x, y, z, near, tint);
			break;
		case EnderShow.CALL:
			if ((int)v[3] == BossActions.LAUNCHING.ordinal()) EarthEffects.add(new EnderScenes.Gathered(id, x, y, z, EnderRules.pearls(enraged), tint));
			if (near > 0) call((int)v[3], tint);
			break;
		default:
			break;
		}
	}

	/** What came with his last phase and the largest of his moves. */
	private static void more(Minecraft mc, World world, int which, int id, int seed, double[] v, double x, double y, double z, double near, float[] tint){
		switch (which){
		case EnderShow.GASHES:
			for (int i = -(EnderRules.GASH_LINES / 2); i <= EnderRules.GASH_LINES / 2; i++) EarthEffects.add(new EnderScenes.Gash(seed + i, x - v[5] * i * EnderRules.GASH_APART, y, z + v[4] * i * EnderRules.GASH_APART, v[4], v[5], v[6], tint));
			break;
		case EnderShow.PILLAR:
			EarthEffects.add(new EnderScenes.Pillar(seed, x, y, z, v[4], v[5], tint));
			break;
		case EnderShow.ALL:
			EarthEffects.add(new EnderScenes.Hole(id, x, y, z, tint, true));
			break;
		case EnderShow.LAST_BREAK:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof EnderScenes.Hole) ((EnderScenes.Hole)s).end();
			for (int i = 0; i < 3; i++) EarthEffects.add(new ArcaneScenes.Shards(x, y + EnderRules.LAST_HIGH, z, 3.0D + 4.0D * i, 110, 24 + 9 * i, 1.1D, 2.2D, i == 1 ? EnderBody.PALE : tint));
			EarthEffects.add(new EarthScenes.Shout(x, y + EnderRules.LAST_HIGH, z, EnderBody.PALE, 3.2D));
			GuardianScreen.hit(x, y + EnderRules.LAST_HIGH, z, near, EnderBody.PALE);
			break;
		case EnderShow.LAST_BLAST:
			EarthEffects.add(new EnderScenes.Blast(x, y, z, tint));
			EarthEffects.add(new EarthScenes.Shout(x, y + 4, z, tint, 3.6D));
			EarthEffects.add(new EarthScenes.Cracks(world, seed, x, y, z, 28, 20, tint, 6));
			EarthEffects.add(new ArcaneScenes.Shards(x, y + 4, z, 3.0D, 200, 44, 0.95D, 1.8D, tint));
			for (int i = 0; i < 8; i++) GuardianBits.burst(world, x + Math.cos(i * 0.785D) * 12, y, z + Math.sin(i * 0.785D) * 12, 1.0D, tint);
			GuardianScreen.hit(x, y + 4, z, 1.3D * near, tint);
			break;
		case EnderShow.UNBINDING:
			EarthEffects.add(new EarthScenes.Gathering(id, x, y, z, EnderRules.ENRAGE_BURST / 20.0D, EnderBody.CRIMSON));
			EarthEffects.add(new EnderScenes.Pool(x, EarthShow.ground(world, x, y, z, 2, 5), z, 11.0D, 1.4D, 0.9D, 0.6D, EnderBody.CRIMSON));
			break;
		case EnderShow.UNBOUND:
			opened(x, y, z, near, EnderBody.CRIMSON, 2.6D);
			EarthEffects.add(new EnderScenes.Slit(x, y + 11, z, 15.0D, 4.4D, 1.4D, EnderBody.CRIMSON));
			EarthEffects.add(new EarthScenes.Cracks(world, seed, x, y, z, 24, 18, EnderBody.CRIMSON, 5));
			if (near > 0) GuardianScreen.name(StatCollector.translateToLocal("am2.guardian.ender.unbound"), StatCollector.translateToLocal("am2.guardian.ender.unbound.title"), EnderBody.CRIMSON);
			break;
		default:
			EnderBootsScenes.show(mc, world, which, id, seed, v);
			break;
		}
	}

	/** He opens his wings and roars. */
	private static void opened(double x, double y, double z, double near, float[] tint, double power){
		EarthEffects.add(new EarthScenes.Shout(x, y + 3.2D * EnderRules.SIZE, z, tint, power));
		EarthEffects.add(new EarthScenes.Blow(x, y, z, power, tint));
		EarthEffects.add(new ArcaneScenes.Shards(x, y + 2.8D * EnderRules.SIZE, z, 2.0D, 120, 20, 0.65D, 1.5D, tint));
		GuardianScreen.hit(x, y + 3.2D, z, Math.min(1.3D, power) * near, tint);
	}

	private static void call(int action, float[] tint){
		if (action < 0 || action >= BossActions.values().length) return;
		String key = "am2.guardian.ender." + BossActions.values()[action].name().toLowerCase(java.util.Locale.ENGLISH), text = StatCollector.translateToLocal(key);
		if (!text.equals(key)) ArcaneEffects.say(text, tint);
	}
}

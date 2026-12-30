package am2.client.guardian;

import am2.armor.fire.FireHelmRules;
import am2.bosses.BossActions;
import am2.bosses.EntityFireGuardian;
import am2.bosses.earth.EarthShow;
import am2.bosses.fire.FireRules;
import am2.bosses.fire.FireShow;
import am2.bosses.magic.SpellElement;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;

import java.util.Locale;

/** What the Fire Guardian's moves do to the world around him, as the server tells them (FireShow): which picture goes with what. */
public final class FireEffects {
	/** How far this frame is between two ticks. */
	static float partial;
	private static double looked;

	static void show(Minecraft mc, int kind, int id, int seed, double[] v){
		World world = mc.theWorld;
		EntityFireGuardian boss = FireScenes.boss(id);
		int hue = boss == null ? 0 : boss.fire();
		float[] tint = FireInk.light(hue);
		double x = v[0], y = v[1], z = v[2], near = EarthEffects.felt(mc, x, y, z, 48);
		switch (kind){
		case FireShow.RISE:
			EarthEffects.add(new FireScenes.Rise(id, seed, x, EarthShow.ground(world, x, y, z, 2, 5), z));
			break;
		case FireShow.NAME:
			burst(world, seed, x, y, z, near, 0, 1.5D);
			if (near > 0) GuardianScreen.name(StatCollector.translateToLocal("entity.arsmagica2.BossFireGuardian.name"), StatCollector.translateToLocal("am2.guardian.fire.title"), tint);
			break;
		case FireShow.ENRAGE:
			EarthEffects.add(new EarthScenes.Gathering(id, x, y - 0.8D, z, FireRules.ENRAGE_BURST / 20.0D, FireInk.AZURE));
			for (int i = GuardianBits.many(30); i > 0; i--) GuardianBits.dust(x + GuardianBits.jitter(1), y + 1 + GuardianBits.RANDOM.nextDouble() * 2, z + GuardianBits.jitter(1), GuardianBits.jitter(4), 2, GuardianBits.jitter(4), 1.1D, 0.5D, FireInk.ASH);
			break;
		case FireShow.ENRAGED:
			burst(world, seed, x, y, z, near, 1, 1.8D);
			if (near > 0) GuardianScreen.name(StatCollector.translateToLocal("am2.guardian.fire.enraged"), StatCollector.translateToLocal("am2.guardian.fire.enraged.title"), FireInk.AZURE);
			break;
		case FireShow.DEATH:
			EarthEffects.add(new FireScenes.Death(x, EarthShow.ground(world, x, y, z, 2, 5), z, hue));
			GuardianScreen.hit(x, y + 2.5D, z, 0.9D * near, GuardianDraw.WHITE);
			break;
		case FireShow.BOLTS:
			EarthEffects.add(new FireScenes.Wheel(id, (int)v[3], hue));
			break;
		case FireShow.BOLT:
			EarthEffects.add(new FireScenes.Bolt(new double[]{x, y, z}, new double[]{v[3], v[4], v[5]}, v[6], hue));
			break;
		case FireShow.BURST: {
			double wide = v[3];
			boolean large = wide > 4.0D;
			if (!large) for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof FireScenes.Bolt && ((FireScenes.Bolt)s).ended(x, y, z)) break;
			EarthEffects.add(new FireScenes.Bloom(x, y, z, large ? 1.5D : 0.48D, hue));
			EarthEffects.add(new EarthScenes.Blow(x, y, z, large ? 1.1D : 0.25D, tint));
			if (large){
				EarthEffects.add(new EarthScenes.Cracks(world, seed, x, y, z, 7.5D, 10, tint, 3.5D));
				EarthEffects.add(new EarthScenes.Slabs(world, seed, x, y, z, 4.8D));
				GuardianBits.burst(world, x, y, z, 0.8D, tint);
			}
			GuardianScreen.hit(x, y, z, (large ? 0.8D : 0.25D) * near, tint);
			break;
		}
		case FireShow.CLAW:
			EarthEffects.add(new FireScenes.Claw(x, y, z, v[3], (int)v[4], hue));
			GuardianScreen.hit(x, y + 1.5D, z, (v[4] > 1 ? 0.5D : 0.25D) * near, tint);
			break;
		case FireShow.CRESCENT:
			EarthEffects.add(new FireScenes.Crescent(world, x, y, z, v[3], v[4], Math.max(1, v[5]), hue));
			break;
		case FireShow.BREATH:
			EarthEffects.add(new FireScenes.Breath(id, x, y, z, hue));
			break;
		case FireShow.BREATH_AT:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof FireScenes.Breath && ((FireScenes.Breath)s).boss == id && s.age() < 5) ((FireScenes.Breath)s).at(v);
			break;
		case FireShow.BREATH_END:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof FireScenes.Breath && ((FireScenes.Breath)s).boss == id) ((FireScenes.Breath)s).end();
			EarthEffects.add(new EarthScenes.Shout(x, y + 4.5D, z, FireInk.STEAM, 1.0D));
			steam(x, y + 4.5D, z, 40);
			GuardianScreen.hit(x, y + 3, z, 0.6D * near, FireInk.STEAM);
			break;
		case FireShow.DIVE:
			EarthEffects.add(new FireScenes.Dive(id, new double[]{x, y, z}, new double[]{v[3], v[4], v[5]}, hue));
			EarthEffects.add(new FireScenes.Bloom(x, y, z, 0.9D, hue));
			break;
		case FireShow.DIVE_OUT: {
			boolean thrown = v[3] > 0;
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof FireScenes.Dive && ((FireScenes.Dive)s).boss == id) ((FireScenes.Dive)s).ended();
			if (!thrown) EarthEffects.add(new FireScenes.Pillar(x, y, z, 1.5D, hue));
			EarthEffects.add(new EarthScenes.Blow(x, y, z, thrown ? 0.6D : 1.2D, thrown ? FireInk.STEAM : tint));
			EarthEffects.add(new EarthScenes.Slabs(world, seed, x, y, z, 5.4D));
			EarthEffects.add(new EarthScenes.Cracks(world, seed, x, y, z, 8.5D, 10, tint, 3.5D));
			GuardianBits.burst(world, x, y, z, 0.9D, tint);
			GuardianScreen.hit(x, y + 1, z, 0.9D * near, tint);
			break;
		}
		case FireShow.BRAND: {
			boolean told = false, back = (int)v[6] == id;
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof FireScenes.Brand && ((FireScenes.Brand)s).boss == id && s.life > 0){
				((FireScenes.Brand)s).tell(v, back);
				told = true;
			}
			if (!told){
				FireScenes.Brand brand = new FireScenes.Brand(id, v, hue);
				EarthEffects.add(brand);
				FireSounds.brand(brand);
			}
			break;
		}
		case FireShow.BRAND_END: {
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof FireScenes.Brand && ((FireScenes.Brand)s).boss == id) ((FireScenes.Brand)s).end();
			boolean struck = v[3] > 0;
			EarthEffects.add(new FireScenes.Bloom(x, y - 0.3D, z, struck ? 0.9D : 0.4D, hue));
			if (struck){
				EarthEffects.add(new EarthScenes.Shout(x, y, z, GuardianDraw.GOLD, v[3] > 1 ? 0.9D : 0.5D));
				for (int i = GuardianBits.many(40); i > 0; i--) GuardianBits.streak(x, y, z, GuardianBits.jitter(9), 1 + GuardianBits.jitter(7), GuardianBits.jitter(9), 0.7D, 0.07D, i % 2 == 0 ? GuardianDraw.WHITE : GuardianDraw.GOLD);
				GuardianScreen.hit(x, y, z, 0.6D * near, GuardianDraw.GOLD);
			}
			break;
		}
		case FireShow.METEOR:
			EarthEffects.add(new FireScenes.Meteor(seed, x, y, z, v[3] / 20.0D, v[4] / 20.0D, hue));
			break;
		case FireShow.SUN:
			EarthEffects.add(new FireScenes.Sun(world, id, x, y, z, v[3], hue));
			FireSounds.during(id, BossActions.JUDGEMENT, "sun", 6.0F);
			break;
		case FireShow.SUN_DIM:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof FireScenes.Sun && ((FireScenes.Sun)s).boss == id) ((FireScenes.Sun)s).dim(v[3]);
			steam(x, y + FireRules.SUN_UP, z, 14);
			break;
		case FireShow.SUN_END: {
			boolean burst = v[3] > 0;
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof FireScenes.Sun && ((FireScenes.Sun)s).boss == id) ((FireScenes.Sun)s).end(burst);
			if (burst){
				EarthEffects.add(new EarthScenes.Blow(x, y, z, 2.6D, tint));
				EarthEffects.add(new FireScenes.Bloom(x, y, z, 3.0D, hue));
				GuardianScreen.hit(x, y + 4, z, 1.4D * near, GuardianDraw.WHITE);
			}else {
				steam(x, y + FireRules.SUN_UP, z, 50);
				EarthEffects.add(new EarthScenes.Shout(x, y + FireRules.SUN_UP, z, FireInk.STEAM, 1.1D));
				GuardianScreen.hit(x, y + 6, z, 0.8D * near, FireInk.STEAM);
			}
			break;
		}
		case FireShow.HEAT:
			heat(id, x, y, z, near, (int)v[3], (int)v[4], hue);
			break;
		case FireShow.GREAT:
			great(world, id, seed, v, near, hue);
			break;
		case FireShow.CALL:
			if (near > 0) call((int)v[3], tint);
			break;
		default:
			break;
		}
	}

	private static void great(World world, int id, int seed, double[] v, double near, int hue){
		double x = v[0], y = v[1], z = v[2];
		float[] tint = FireInk.light(hue);
		switch ((int)v[3]){
		case FireShow.Great.ERUPTION:
			EarthEffects.add(new FireScenes.Eruption(world, seed, x, EarthShow.ground(world, x, y, z, 2, 5), z, v[4], (int)v[5], hue));
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 1.0D, tint));
			GuardianScreen.hit(x, y, z, 0.5D * near, tint);
			break;
		case FireShow.Great.FLIGHT:
			EarthEffects.add(new FireScenes.Flight(world, id, x, y, z, new double[]{v[4], v[5], v[6], v[7]}, hue));
			break;
		case FireShow.Great.FALL:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof FireScenes.Flight && ((FireScenes.Flight)s).boss == id) ((FireScenes.Flight)s).fall();
			steam(x, y + 2, z, 50);
			EarthEffects.add(new EarthScenes.Shout(x, y + 2, z, FireInk.STEAM, 1.0D));
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.8D, FireInk.STEAM));
			EarthEffects.add(new EarthScenes.Slabs(world, seed, x, y, z, 5.4D));
			EarthEffects.add(new EarthScenes.Cracks(world, seed, x, y, z, 9, 11, tint, 3.5D));
			GuardianScreen.hit(x, y + 1, z, 1.0D * near, FireInk.STEAM);
			break;
		case FireShow.Great.NOVA:
			EarthEffects.add(new FireScenes.Nova(id, seed, x, EarthShow.ground(world, x, y, z, 2, 5), z, hue));
			FireSounds.during(id, BossActions.DOMAIN, "nova", 8.0F);
			break;
		case FireShow.Great.NOVA_DIM:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof FireScenes.Nova && ((FireScenes.Nova)s).boss == id) ((FireScenes.Nova)s).dim(v[4]);
			steam(x, y + FireRules.NOVA_UP, z, 26);
			EarthEffects.add(new EarthScenes.Shout(x, y + FireRules.NOVA_UP, z, tint, 0.8D));
			break;
		case FireShow.Great.NOVA_END: {
			boolean burst = v[4] > 0;
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof FireScenes.Nova && ((FireScenes.Nova)s).boss == id) ((FireScenes.Nova)s).end(burst);
			if (!burst) break;
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 3.4D, tint));
			EarthEffects.add(new FireScenes.Pillar(x, y, z, 3.6D, hue));
			EarthEffects.add(new FireScenes.Bloom(x, y, z, 3.6D, hue));
			EarthEffects.add(new EarthScenes.Cracks(world, seed, x, y, z, 26, 16, tint, 7));
			EarthEffects.add(new EarthScenes.Slabs(world, seed, x, y, z, 13));
			GuardianBits.burst(world, x, y, z, 1.8D, tint);
			GuardianScreen.hit(x, y + 4, z, 2.0D * near, GuardianDraw.WHITE);
			break;
		}
		case FireShow.Great.RING:
			EarthEffects.add(new FireScenes.Ring(world, x, y, z, v[4], hue));
			break;
		case FireShow.Great.FLAMES:
			EarthEffects.add(new FireScenes.Flames(seed, x, y, z, v[4], v[5] / 20.0D, hue));
			break;
		case FireShow.Great.DAWN:
			EarthEffects.add(new EarthScenes.Gathering(id, x, y - 0.8D, z, FireRules.ENRAGE_BURST / 20.0D, FireInk.DAWN));
			break;
		case FireShow.Great.STAR:
			burst(world, seed, x, y, z, near, 2, 2.3D);
			if (near > 0) GuardianScreen.name(StatCollector.translateToLocal("am2.guardian.fire.star"), StatCollector.translateToLocal("am2.guardian.fire.star.title"), FireInk.DAWN);
			break;
		case FireShow.Great.HELM_BREATH:
			EarthEffects.add(new FireScenes.HelmBreath(id, x, y, z, (int)v[4]));
			call(id, "breath", (int)v[4]);
			break;
		case FireShow.Great.HELM_BREATH_END:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof FireScenes.HelmBreath && ((FireScenes.HelmBreath)s).wearer == id) ((FireScenes.HelmBreath)s).end();
			break;
		case FireShow.Great.HELM_BLUE:
			EarthEffects.add(new EarthScenes.Shout(x, y + 1.4D, z, FireInk.AZURE, 0.45D));
			EarthEffects.add(new FireScenes.Bloom(x, y + 0.2D, z, 0.35D, FireHelmRules.BLUE));
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.35D, FireInk.AZURE));
			call(id, "blue", FireHelmRules.BLUE);
			break;
		case FireShow.Great.HELM_REBORN:
			EarthEffects.add(new FireScenes.Reborn(id, x, y, z));
			EarthEffects.add(new EarthScenes.Shout(x, y + 1.4D, z, FireInk.DAWN, 1.1D));
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 1.2D, FireInk.DAWN));
			EarthEffects.add(new FireScenes.Pillar(x, y, z, 1.1D, FireHelmRules.STAR));
			EarthEffects.add(new FireScenes.Bloom(x, y, z, 1.3D, FireHelmRules.STAR));
			EarthEffects.add(new EarthScenes.Cracks(world, seed, x, y, z, 8, 11, FireInk.DAWN, 3));
			GuardianBits.burst(world, x, y, z, 1.1D, FireInk.DAWN);
			GuardianScreen.hit(x, y + 1.2D, z, 1.0D * near, FireInk.DAWN);
			call(id, "reborn", FireHelmRules.STAR);
			break;
		default:
			break;
		}
	}

	/** What the helm does, called out to whoever wears it. */
	private static void call(int id, String what, int hue){
		if (id == Minecraft.getMinecraft().thePlayer.getEntityId()) ArcaneEffects.say(StatCollector.translateToLocal("am2.fire_helm." + what), FireInk.light(hue));
	}

	private static void steam(double x, double y, double z, int count){
		for (int i = GuardianBits.many(count); i > 0; i--) GuardianBits.dust(x + GuardianBits.jitter(0.9D), y + GuardianBits.jitter(0.9D), z + GuardianBits.jitter(0.9D), GuardianBits.jitter(5), 1.5D + GuardianBits.jitter(2.5D), GuardianBits.jitter(5), 1.1D, 0.5D, FireInk.STEAM);
	}

	private static void heat(int id, double x, double y, double z, double near, int element, int what, int hue){
		SpellElement[] all = SpellElement.values();
		float[] c = element >= 0 && element < all.length ? GuardianDraw.rgb(all[element].colour) : GuardianDraw.WHITE;
		switch (what){
		case 0:
			// a hiss where it struck him
			steam(x, y + 3.6D, z, element == SpellElement.WATER.ordinal() ? 16 : 5);
			for (int i = GuardianBits.many(10); i > 0; i--) GuardianBits.streak(x, y + 3.6D, z, GuardianBits.jitter(8), 2 + GuardianBits.jitter(5), GuardianBits.jitter(8), 0.45D, 0.06D, c);
			break;
		case 1:
			steam(x, y + 3.4D, z, 60);
			EarthEffects.add(new FireScenes.Steam(id, x, y, z));
			FireSounds.during(id, BossActions.STAGGERED, "ember", 3.0F);
			EarthEffects.add(new EarthScenes.Shout(x, y + 3.6D, z, c, 1.0D));
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.6D, FireInk.STEAM));
			GuardianScreen.hit(x, y + 3.6D, z, 0.9D * near, c);
			break;
		case 2:
			for (int i = GuardianBits.many(30); i > 0; i--) GuardianBits.inward(x, y + 3.6D, z, 4, 0.4D, 0.07D, FireInk.light(hue));
			break;
		case 3:
			EarthEffects.add(new FireScenes.Bloom(x, y + 0.6D, z, 0.9D, hue));
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.6D, FireInk.light(hue)));
			GuardianScreen.hit(x, y + 2, z, 0.5D * near, FireInk.light(hue));
			break;
		case 4:
			EarthEffects.add(new ArcaneScenes.Shards(x, y + 3.5D, z, 0.9D, 46, 10, 0.34D, 1.1D, c));
			EarthEffects.add(new EarthScenes.Shout(x, y + 3.5D, z, c, 0.7D));
			GuardianScreen.hit(x, y + 3.5D, z, 0.7D * near, c);
			break;
		default:
			break;
		}
	}

	/** He opens his throat: rings of air, cracks that burn, and fire everywhere. */
	private static void burst(World world, int seed, double x, double y, double z, double near, int hue, double power){
		float[] tint = FireInk.light(hue);
		EarthEffects.add(new EarthScenes.Shout(x, y + 4.5D, z, tint, power));
		EarthEffects.add(new EarthScenes.Blow(x, y, z, power, tint));
		EarthEffects.add(new FireScenes.Pillar(x, y, z, power, hue));
		EarthEffects.add(new FireScenes.Bloom(x, y, z, power, hue));
		EarthEffects.add(new EarthScenes.Cracks(world, seed, x, y, z, 7 * power, 11, tint, 5));
		EarthEffects.add(new EarthScenes.Slabs(world, seed, x, y, z, 7.5D));
		GuardianBits.burst(world, x, y, z, power, tint);
		GuardianScreen.hit(x, y + 3, z, power * near, tint);
	}

	private static void call(int action, float[] tint){
		if (action < 0 || action >= BossActions.values().length) return;
		String key = "am2.guardian.fire." + BossActions.values()[action].name().toLowerCase(Locale.ENGLISH), text = StatCollector.translateToLocal(key);
		if (!text.equals(key)) ArcaneEffects.say(text, tint);
	}

	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void frame(RenderWorldLastEvent event){
		partial = event.partialTicks;
		World world = Minecraft.getMinecraft().theWorld;
		if (world != null) FireSheet.ready();
		if (world == null || GuardianDraw.now() < looked + 0.5D && GuardianDraw.now() >= looked) return;
		looked = GuardianDraw.now();
		// every one of them that is there warms the place he is in
		for (Object o : new java.util.ArrayList<Object>(world.loadedEntityList)){
			if (!(o instanceof EntityFireGuardian) || ((EntityFireGuardian)o).getHealth() <= 0) continue;
			EntityFireGuardian boss = (EntityFireGuardian)o;
			boolean shown = false;
			for (EarthScenes.Scene s : EarthEffects.showing()) shown |= s instanceof FireScenes.Hearth && ((FireScenes.Hearth)s).boss == boss.getEntityId();
			if (shown) continue;
			FireScenes.Hearth hearth = new FireScenes.Hearth(boss);
			EarthEffects.add(hearth);
			FireSounds.burning(hearth);
		}
	}
}

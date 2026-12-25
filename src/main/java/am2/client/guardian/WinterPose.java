package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.winter.WinterRules;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** How the Winter Guardian holds itself, by key poses written as EarthPose reads them. */
final class WinterPose {
	private static final class Key {
		final double at;
		final char ease;
		final float[] pose;

		Key(double at, char ease, float[] pose){
			this.at = at;
			this.ease = ease;
			this.pose = pose;
		}
	}

	private static final Map<BossActions, List<Key>> MOVES = new EnumMap<BossActions, List<Key>>(BossActions.class);
	private static final List<Key> DYING = new ArrayList<Key>();
	/** Its hands a little ahead and away from it, its head low. */
	private static final String REST = "a -14 0 10 f -20 ", ROAR = "y 16 cx -24 a -30 0 78 f -46 hx -30";

	/** Eases: s smooth, o fast then slow, i slow then fast, b too far and back. */
	private static void key(List<Key> keys, double at, char ease, String pose){
		keys.add(new Key(at, ease, EarthPose.parse(REST + pose)));
	}

	private static List<Key> move(BossActions action){
		List<Key> keys = new ArrayList<Key>();
		key(keys, 0, 's', "");
		MOVES.put(action, keys);
		return keys;
	}

	static {
		// a claw across, then the other fist from below
		List<Key> k = move(BossActions.STRIKE);
		key(k, 5, 'o', "cy 48 cx -4 aR -70 0 -74 fR -30 aL -30 0 20 fL -60");
		key(k, WinterRules.STRIKE_ONE, 'i', "cy -46 cx 16 aR -92 0 26 fR -8 aL 24 0 24 fL -60 y -3");
		key(k, 11, 's', "cy -52 cx 18 aR -86 0 34 fR -8 aL 34 0 26 fL -76 y -3");
		key(k, 15, 'o', "y -10 cy -58 cx 24 aL 56 0 24 fL -70 aR -40 0 -10 fR -50");
		key(k, WinterRules.STRIKE_TWO, 'i', "y 8 cy 44 cx -14 aL -128 0 -8 fL -22 aR 26 0 -26 fR -60");
		key(k, 22, 's', "y 10 cy 50 cx -18 aL -146 0 -10 fL -26 aR 30 0 -28 fR -64");
		key(k, WinterRules.STRIKE_END, 's', "");
		k = move(BossActions.SMASH);
		key(k, 12, 'o', "y 16 cx -24 a -174 0 16 f -30 hx -14");
		key(k, 15, 's', "y 18 cx -28 a -180 0 16 f -34 hx -16");
		key(k, WinterRules.SMASH_HIT, 'i', "y -8 cx 44 a -64 0 -2 f -4 hx -24");
		key(k, 30, 's', "y -8 cx 42 a -62 0 -2 f -4 hx -20");
		key(k, WinterRules.SMASH_END, 's', "");
		k = move(BossActions.LAUNCHING);
		key(k, 10, 'o', "cy 34 cx -8 aL 44 0 22 fL -104 aR -70 0 -8 fR -20");
		key(k, WinterRules.LAUNCH - 2, 's', "cy 40 cx -10 aL 50 0 22 fL -110 aR -72 0 -8 fR -20");
		key(k, WinterRules.LAUNCH, 'i', "cy -30 cx 16 aL -92 0 -6 fL -2 aR 30 0 -20 fR -90");
		key(k, 21, 's', "cy -36 cx 14 aL -90 0 -6 fL -2 aR 48 0 -22 fR -106");
		key(k, WinterRules.LAUNCH_SECOND, 'i', "cy 26 cx 16 aR -92 0 6 fR -2 aL -74 0 4 fL -6");
		key(k, 32, 's', "cy 22 cx 12 aR -90 0 6 fR -2 aL -70 0 4 fL -6");
		key(k, 42, 's', "");
		k = move(BossActions.RUNE_CUT);
		String[] back = {"cy 54 cx 4 aR -84 0 -86 fR -26 aL -30 0 20 fL -60", "cy -44 cx -16 aL -178 0 26 fL -20 aR -20 0 -20 fR -60",
				"cy 44 cx -16 aR -178 0 -26 fR -20 aL -20 0 20 fL -60", "y 14 cx -28 a -184 0 8 f -20 hx -8"},
				cut = {"cy -50 cx 14 aR -86 0 40 fR -4 aL 30 0 26 fL -60", "cy 34 cx 30 aL -56 0 -16 fL -4 aR 30 0 -24 fR -60",
				"cy -34 cx 30 aR -56 0 16 fR -4 aL 30 0 24 fL -60", "y -4 cx 40 a -60 0 -4 f -4 hx -20"};
		for (int i = 0; i < 4; i++){
			int at = WinterRules.CUT_FIRST + i * WinterRules.CUT_EVERY;
			key(k, at - (i == 0 ? 4 : 3), 'o', back[i]);
			key(k, at - 2, 's', back[i]);
			key(k, at + 1, 'i', cut[i]);
			key(k, at + 3, 's', cut[i]);
		}
		key(k, WinterRules.length(BossActions.RUNE_CUT, true), 's', "");
		k = move(BossActions.CHARGE);
		key(k, 9, 'o', "y -6 cx -22 rp -10 a 40 0 30 f -80 hx -10");
		key(k, WinterRules.CHARGE_GO - 2, 's', "y -8 cx -28 rp -14 a 48 0 30 f -90 hx -10");
		key(k, WinterRules.CHARGE_GO + 1, 'i', "y 2 rp 26 cx 26 a -104 0 -14 f -30 hx -40");
		key(k, WinterRules.CHARGE_GO + WinterRules.CHARGE_MOST, 's', "y 2 rp 28 cx 28 a -108 0 -14 f -34 hx -44");
		key(k, WinterRules.CHARGE_GO + WinterRules.CHARGE_MOST + WinterRules.CHARGE_REST, 's', "");
		k = move(BossActions.ROCK_RAIN);
		key(k, 9, 'o', "y -8 cx 30 a -30 0 26 f -70 hx 8");
		key(k, WinterRules.HAIL_FIRST - 2, 'b', "y 14 cx -22 a -166 0 34 f -16 hx -30");
		for (int i = 0; i < WinterRules.HAIL_COUNT; i++) key(k, WinterRules.HAIL_FIRST + i * WinterRules.HAIL_EVERY, 's', i % 2 == 0 ? "y 14 cx -14 a -150 0 40 f -30 hx -24" : "y 16 cx -22 a -170 0 30 f -14 hx -30");
		key(k, WinterRules.HAIL_END, 's', "");
		k = move(BossActions.FISSURE);
		key(k, 10, 'o', "y 8 cx -20 a -168 0 30 f -30 hx -20");
		key(k, WinterRules.GLACIER_GO - 5, 's', "y 18 cx -30 a -182 0 24 f -34 hx -24");
		for (int i = 0; i < 3; i++){
			int at = WinterRules.GLACIER_GO + i * WinterRules.GLACIER_EVERY_TITAN;
			key(k, at, 'i', "y -10 cx 48 a -58 0 30 f -6 hx -28");
			key(k, at + 5, 's', "y -10 cx 46 a -56 0 34 f -6 hx -26");
			if (i < 2) key(k, at + WinterRules.GLACIER_EVERY_TITAN - 5, 's', "y 6 cx -14 a -140 0 40 f -30 hx -20");
		}
		key(k, 80, 's', "y -6 cx 36 a -50 0 30 f -10 hx -20");
		key(k, WinterRules.GLACIER_END, 's', "");
		k = move(BossActions.JUDGEMENT);
		key(k, WinterRules.MOON_FORM, 'o', "y -8 cx 26 a -30 0 -8 f -80 hx 10");
		key(k, 34, 'b', "y 26 cx -26 a -172 0 40 f -14 hx -40");
		key(k, WinterRules.MOON_FALL - 6, 's', "y 34 cx -32 a -184 0 34 f -20 hx -46");
		key(k, WinterRules.MOON_FALL + 8, 'i', "y 0 cx 36 a -66 0 4 f -8 hx -20");
		key(k, 126, 's', "y -2 cx 34 a -62 0 6 f -8 hx -16");
		key(k, WinterRules.MOON_END, 's', "");
		k = move(BossActions.THROWING_ROCK);
		key(k, 12, 'b', "y 16 cx -20 a -170 0 28 f -30 hx -26");
		for (int i = 0; i < WinterRules.TITAN_COUNT; i++){
			// the arm falls with the fist in the sky
			int at = WinterRules.TITAN_FIRST + i * WinterRules.TITAN_EVERY + WinterRules.TITAN_FLIGHT;
			String up = i % 2 == 0 ? "aL -176 0 24 fL -30 aR -120 0 -30 fR -40" : "aR -176 0 -24 fR -30 aL -120 0 30 fL -40", down = i % 2 == 0 ? "aL -50 0 0 fL -6 aR -150 0 -30 fR -40" : "aR -50 0 0 fR -6 aL -150 0 30 fL -40";
			key(k, at - 5, 's', "y 14 cx -16 hx -20 " + up);
			key(k, at, 'i', "y 2 cx 22 hx -16 " + down);
			key(k, at + 3, 's', "y 2 cx 22 hx -16 " + down);
		}
		key(k, WinterRules.TITAN_END, 's', "");
		k = move(BossActions.DOMAIN);
		key(k, 12, 'o', "y -6 cx 34 a -40 0 -10 f -100 hx 12");
		key(k, 28, 'b', "y 30 cx -14 a -96 0 84 f -14 hx -20");
		key(k, 70, 's', "y 40 cx -18 a -104 0 88 f -12 hx -26");
		key(k, WinterRules.ZERO_FREEZE - 5, 's', "y 40 cx 30 a -64 0 -26 f -106 hx 16");
		key(k, WinterRules.ZERO_FREEZE, 'i', "y 34 cx -26 a -60 0 92 f -4 hx -34");
		key(k, WinterRules.ZERO_SHATTER - 5, 's', "y 30 cx -20 a -92 0 80 f -8 hx -24");
		key(k, WinterRules.ZERO_SHATTER, 'i', "y 10 cx 26 a -92 0 -24 f -40 hx -14");
		key(k, WinterRules.ZERO_SHATTER + 8, 's', "y 6 cx 24 a -88 0 -22 f -40 hx -10");
		key(k, WinterRules.ZERO_END, 's', "");
		k = move(BossActions.ENRAGING);
		key(k, 10, 'o', "y -12 cx 44 a -52 0 -22 f -98 hx 18");
		key(k, WinterRules.ENRAGE_BURST - 3, 's', "y -14 cx 54 a -58 0 -24 f -108 hx 24");
		key(k, WinterRules.ENRAGE_BURST, 'b', ROAR);
		key(k, 52, 's', ROAR);
		key(k, WinterRules.ENRAGE_END, 's', "");
		k = move(BossActions.STAGGERED);
		key(k, 5, 'o', "cx -28 cz 10 a -24 0 62 f -30 hx -26");
		key(k, 14, 's', "y -6 cx 40 cz -6 a -8 0 8 f -8 hx 30");
		key(k, 46, 's', "y -6 cx 38 cz -5 a -8 0 8 f -8 hx 28");
		key(k, WinterRules.STAGGER_END, 's', "");
		k = move(BossActions.RISING);
		key(k, 60, 's', "cx 14 hx 24");
		key(k, 80, 's', "y -8 cx 42 a -46 0 -18 f -90 hx 18");
		key(k, WinterRules.RISE_ROAR + 1, 'b', ROAR);
		key(k, 98, 's', ROAR);
		key(k, WinterRules.RISE_END, 's', "");
		k = move(BossActions.CASTING);
		key(k, 10, 'o', "cx -10 a -100 0 40 f -40 hx -10");
		key(k, 23, 's', "cx -10 a -100 0 40 f -40 hx -10");
		key(k, 200, 's', "");
		// it reaches out, and that is how the ice takes it
		key(DYING, 0, 's', "");
		key(DYING, 5, 'o', "cx -30 cz 6 a -14 0 54 f -30 hx -30");
		key(DYING, 22, 's', "cx 26 cy -10 aR -96 0 -4 fR -14 aL -20 0 20 fL -60 hx -14");
		key(DYING, WinterRules.DIE_STILL, 'o', "cx 24 cy -12 aR -104 0 -4 fR -10 aL -20 0 20 fL -60 hx -20");
		key(DYING, 300, 's', "cx 24 cy -12 aR -104 0 -4 fR -10 aL -20 0 20 fL -60 hx -20");
	}

	private WinterPose(){}

	/** The pose of a move at a tick. What has no poses of its own is the pose it rests in. */
	static float[] of(BossActions action, double tick){
		return sample(MOVES.get(action), tick);
	}

	static float[] dying(double tick){
		return sample(DYING, tick);
	}

	private static float[] sample(List<Key> keys, double tick){
		if (keys == null) return EarthPose.parse(REST);
		for (int i = 1; i < keys.size(); i++){
			Key b = keys.get(i);
			if (tick >= b.at) continue;
			Key a = keys.get(i - 1);
			double t = GuardianShapes.clamp((tick - a.at) / (b.at - a.at));
			return EarthPose.mix(a.pose, b.pose, b.ease == 'o' ? GuardianShapes.easeOut(t) : b.ease == 'i' ? GuardianShapes.easeIn(t) : b.ease == 'b' ? GuardianShapes.overshoot(t) : GuardianShapes.smooth(t));
		}
		return keys.get(keys.size() - 1).pose.clone();
	}
}

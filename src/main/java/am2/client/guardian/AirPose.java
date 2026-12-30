package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.air.AirRules;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * How the Air Guardian holds itself, by key poses. Angles in degrees; a raised arm is negative, leaning forward is
 * positive. The wings: how far they open from upright, how far apart the feathers are, and how far they are swept back.
 */
final class AirPose {
	/** SPIN: it turns around itself. ROLL: it banks. */
	static final int Y = 0, PITCH = 1, ROLL = 2, SPIN = 3, CX = 4, CY = 5, CZ = 6, HX = 7, HY = 8, AL = 9, AR = 12, FL = 15, FR = 16, WS = 17, WF = 18, WP = 19, SIZE = 20;
	private static final String[] NAMES = {"y", "rp", "rr", "spin", "cx", "cy", "cz", "hx", "hy", "", "", "", "", "", "", "fL", "fR", "ws", "wf", "wp"};
	private static final String REST = "aL 12 0 20 fL -34 aR 12 0 -20 fR -34 ws 30 wf 24 wp 14 ";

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
	/** Arms and wings as wide as they go. */
	private static final String GLORY = "y 12 cx -20 hx -18 aL -70 0 84 fL -14 aR -70 0 -84 fR -14 ws 34 wf 33 wp 2";
	private static final String CURLED = "y -4 cx 34 hx 26 aL -72 0 -40 fL -84 aR -72 0 40 fR -84 ws 10 wf 8 wp -46";

	/** Eases: s smooth, o fast then slow, i slow then fast, b too far and back. */
	private static void key(List<Key> keys, double at, char ease, String pose){
		keys.add(new Key(at, ease, parse(pose)));
	}

	private static List<Key> move(BossActions action){
		List<Key> keys = new ArrayList<Key>();
		key(keys, 0, 's', "");
		MOVES.put(action, keys);
		return keys;
	}

	static {
		List<Key> k = move(BossActions.LAUNCHING);
		key(k, 10, 'o', "y 4 cx 14 cy 0 hx -4 aL -40 0 -46 fL -70 aR -40 0 46 fR -70 ws 16 wf 12 wp -20");
		key(k, AirRules.WHIRL_FIRST, 'b', "y 8 cx -16 aL -64 0 74 fL -8 aR -64 0 -74 fR -8 ws 36 wf 30 wp 20");
		key(k, 34, 's', "y 8 cx -12 aL -60 0 70 fL -12 aR -60 0 -70 fR -12 ws 36 wf 28 wp 20");
		key(k, 46, 's', "");
		k = move(BossActions.VOLLEY);
		String upright = "y 6 cx 12 cy 26 aR -84 0 26 fR -4 aL 30 0 34 fL -30 ws 30 wf 30 wp 26", lying = "y 6 cx 8 cy -40 aR -70 0 -60 fR -6 aL -86 0 30 fL -6 ws 34 wf 22 wp 26";
		key(k, 8, 'o', "y 8 cx -16 cy -36 aR -168 0 -14 fR -20 aL -50 0 30 fL -40 ws 26 wf 26 wp 4");
		for (int i = 0; i < 5; i++){
			key(k, AirRules.BLADE_FIRST + i * AirRules.BLADE_EVERY + 1, 'o', AirRules.lies(i) ? lying : upright);
			if (i < 4) key(k, AirRules.BLADE_FIRST + i * AirRules.BLADE_EVERY + 7, 's', AirRules.lies(i) ? "y 8 cx -14 cy -30 aR -160 0 -14 fR -20 aL -50 0 30 fL -40" : "y 6 cx 4 cy 46 aR -80 0 40 fR -40 aL -40 0 -46 fL -70");
		}
		key(k, 64, 's', "");
		k = move(BossActions.CHARGE);
		for (int i = 0; i < 3; i++){
			int at = i * AirRules.STEP_EVERY;
			key(k, at + 9, 'o', "y -8 rp 20 cx 26 cy 40 hx -24 aL -40 0 -50 fL -70 aR 50 0 -20 fR -30 ws 8 wf 6 wp 62");
			key(k, at + AirRules.STEP_GO, 'i', "y -8 rp 44 cx 20 cy 46 hx -44 aL -40 0 -50 fL -70 aR 60 0 -20 fR -30 ws 4 wf 4 wp 76");
			key(k, at + AirRules.STEP_GO + 3, 'o', "y -4 rp 16 cx 14 cy -50 hx -10 aL 40 0 40 fL -20 aR -80 0 -70 fR -2 ws 24 wf 24 wp 40");
		}
		key(k, AirRules.length(BossActions.CHARGE, true), 's', "");
		k = move(BossActions.SPINNING);
		// as it always did: arms up, and around
		key(k, 8, 'i', "y 0 cx 10 aL -150 0 -14 fL -10 aR -150 0 14 fR -10 ws 10 wf 8 wp 10");
		key(k, 20, 's', "y 10 cx -4 hx -10 aL -172 0 14 fL -6 aR -172 0 -14 fR -6 ws 62 wf 22 wp 10 spin -360");
		key(k, AirRules.SPIN_BURST - 8, 'l', "y 18 cx -4 hx -10 aL -172 0 14 fL -6 aR -172 0 -14 fR -6 ws 62 wf 22 wp 10 spin -4680");
		key(k, AirRules.SPIN_BURST, 'o', "y 14 cx 24 hx 20 aL -80 0 -40 fL -90 aR -80 0 40 fR -90 ws 8 wf 6 wp -40 spin -5040");
		key(k, AirRules.SPIN_BURST + 3, 'b', GLORY + " spin -5040");
		key(k, AirRules.SPIN_END, 's', "spin -5040");
		k = move(BossActions.LEAPING);
		key(k, 7, 'o', "y -12 rp 10 cx 30 hx -20 aL 40 0 20 fL -20 aR 40 0 -20 fR -20 ws 66 wf 26 wp 10");
		key(k, AirRules.DIVE_UP, 'i', "y 30 cx -14 hx -40 aL 20 0 8 fL -4 aR 20 0 -8 fR -4 ws 6 wf 4 wp 60");
		key(k, AirRules.DIVE_LAND, 's', "y -10 cx 44 cy 18 hx -20 aL 40 0 40 fL -10 aR -60 0 -6 fR 0 ws 30 wf 30 wp 30");
		key(k, AirRules.DIVE_LAND + 3, 'o', "y -14 cx 52 cy 22 hx -14 aL 50 0 46 fL -10 aR -50 0 -4 fR 0 ws 40 wf 34 wp 20");
		key(k, AirRules.DIVE_LAND + 24, 's', "y -12 cx 44 cy 18 hx -6 aL 20 0 30 fL -20 aR -46 0 -4 fR -4 ws 34 wf 24 wp 30");
		key(k, AirRules.DIVE_END, 's', "");
		k = move(BossActions.DOMAIN);
		key(k, 10, 'o', CURLED);
		key(k, AirRules.EYE_OPEN - 5, 's', CURLED + " y 6");
		key(k, AirRules.EYE_OPEN, 'b', GLORY);
		// each blade of the storm is thrown by one of his arms
		for (int i = 0; i < AirRules.EYE_BLADES; i++){
			int at = AirRules.EYE_BLADE + i * AirRules.EYE_AGAIN;
			key(k, at - AirRules.EYE_AIM, 's', GLORY + " cx -26 y 16");
			key(k, at - 4, 'o', GLORY + (i % 2 == 0 ? " cx -22 cy -34 aR -170 0 -14 fR -20" : " cx -22 cy 34 aL -170 0 14 fL -20"));
			key(k, at + 1, 'o', GLORY + (i % 2 == 0 ? " cx 24 cy 30 aR -60 0 40 fR -4 wp 26" : " cx 24 cy -30 aL -60 0 -40 fL -4 wp 26"));
		}
		key(k, AirRules.EYE_STOP, 's', GLORY + " cx -26 y 16");
		key(k, AirRules.EYE_END, 's', "");
		k = move(BossActions.ENRAGING);
		key(k, 10, 'o', CURLED);
		key(k, AirRules.ENRAGE_BURST - 3, 's', CURLED + " cx 46 y -8");
		key(k, AirRules.ENRAGE_BURST, 'b', GLORY);
		key(k, 46, 's', GLORY);
		key(k, AirRules.ENRAGE_END, 's', "");
		k = move(BossActions.STAGGERED);
		key(k, 4, 'o', "y 4 cx -34 cz 12 hx -34 aL -60 0 80 fL -10 aR -40 0 -70 fR -10 ws 60 wf 20 wp 0");
		key(k, 14, 'i', "y -13 cx 48 cz -8 hx 34 aL -30 0 10 fL -20 aR -76 0 -8 fR -4 ws 118 wf 10 wp 30");
		key(k, 54, 's', "y -13 cx 42 cz -8 hx 28 aL -26 0 10 fL -20 aR -72 0 -8 fR -4 ws 114 wf 10 wp 30");
		key(k, AirRules.STAGGER_END, 's', "");
		k = move(BossActions.RISING);
		key(k, 1, 's', "y 16 " + CURLED.substring(5));
		key(k, 72, 'o', "y 10 " + CURLED.substring(5) + " spin 720");
		key(k, AirRules.RISE_OPEN - 4, 's', CURLED + " cx 40 y 2 spin 720");
		key(k, AirRules.RISE_OPEN, 'b', GLORY + " spin 720");
		key(k, 96, 's', GLORY + " spin 720");
		key(k, AirRules.RISE_END, 's', "spin 720");
		k = move(BossActions.CASTING);
		key(k, 10, 'o', "y 4 cx -8 aL -104 0 30 fL -20 aR 10 0 -40 fR -40");
		key(k, 23, 's', "y 4 cx -8 aL -104 0 30 fL -20 aR 10 0 -40 fR -40");
		key(k, 200, 's', "");
		key(DYING, 0, 's', "");
		key(DYING, 4, 'o', "y 6 cx -36 cz 8 hx -36 aL -60 0 84 fL -10 aR -50 0 -74 fR -10 ws 50 wf 30 wp 0");
		key(DYING, 22, 's', "y -6 cx 30 hx 24 aL -20 0 6 fL -20 aR -84 0 20 fR -80 ws 84 wf 16 wp 24");
		key(DYING, 66, 's', "y -10 cx 36 hx 30 aL -20 0 6 fL -20 aR -84 0 24 fR -84 ws 100 wf 10 wp 30");
		key(DYING, 88, 's', "y 14 cx -20 hx -34 aL -20 0 50 fL -10 aR -20 0 -50 fR -10 ws 50 wf 30 wp 0");
		key(DYING, 200, 's', "y 30 cx -30 hx -46 aL -16 0 74 fL -8 aR -16 0 -74 fR -8 ws 50 wf 30 wp 0");
	}

	private AirPose(){}

	/** What is not said is as at rest; what is said twice is as it was said last. */
	static float[] parse(String text){
		float[] p = new float[SIZE];
		String[] w = (REST + text).trim().split("\\s+");
		for (int i = 0; i < w.length; i++){
			if (w[i].equals("aL") || w[i].equals("aR")){
				int at = w[i].equals("aL") ? AL : AR;
				for (int j = 0; j < 3; j++) p[at + j] = Float.parseFloat(w[++i]);
				continue;
			}
			int at = -1;
			for (int j = 0; j < SIZE; j++) if (NAMES[j].equals(w[i])) at = j;
			if (at < 0) throw new IllegalArgumentException(w[i]);
			p[at] = Float.parseFloat(w[++i]);
		}
		return p;
	}

	static float[] of(BossActions action, double tick){
		return sample(MOVES.get(action), tick);
	}

	static float[] dying(double tick){
		return sample(DYING, tick);
	}

	private static float[] sample(List<Key> keys, double tick){
		if (keys == null) return parse("");
		for (int i = 1; i < keys.size(); i++){
			Key b = keys.get(i);
			if (tick >= b.at) continue;
			Key a = keys.get(i - 1);
			double t = GuardianShapes.clamp((tick - a.at) / (b.at - a.at));
			return mix(a.pose, b.pose, b.ease == 'l' ? t : b.ease == 'o' ? GuardianShapes.easeOut(t) : b.ease == 'i' ? GuardianShapes.easeIn(t) : b.ease == 'b' ? GuardianShapes.overshoot(t) : GuardianShapes.smooth(t));
		}
		return keys.get(keys.size() - 1).pose.clone();
	}

	static float[] mix(float[] a, float[] b, double t){
		float[] out = new float[SIZE];
		for (int i = 0; i < SIZE; i++) out[i] = (float)(a[i] + (b[i] - a[i]) * t);
		return out;
	}
}

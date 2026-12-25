package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.fire.FireRules;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** How the Fire Guardian holds himself, by key poses. Angles in degrees; a raised arm is negative, leaning forward is positive. */
final class FirePose {
	/** JAW: how open. GRIP: how closed the claws are. TAIL: how far it curls back. WING: how far his second wings are open. FLARE: how big his flames are. */
	static final int Y = 0, PITCH = 1, CX = 2, CY = 3, CZ = 4, HX = 5, HY = 6, JAW = 7, AL = 8, AR = 11, FL = 14, FR = 15, GRIP = 16, TAIL = 17, WING = 18, FLARE = 19, SIZE = 20;
	private static final String[] NAMES = {"y", "rp", "cx", "cy", "cz", "hx", "hy", "j", "", "", "", "", "", "", "fL", "fR", "g", "t", "w", "s"};
	private static final String REST = "y 3 cx 16 hx -12 j 6 aL -18 0 20 fL -42 aR -18 0 -20 fR -42 g 24 t 13 w 0.55 s 1 ";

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
	private static final List<Key> DYING = new ArrayList<Key>(), OUT = new ArrayList<Key>();
	/** Arms wide, throat to the sky. */
	private static final String GLORY = "y 12 cx -24 hx -34 j 44 aL -58 0 78 fL -34 aR -58 0 -78 fR -34 g -14 t 20 w 1.1 s 1.7", CURLED = "y -8 cx 58 hx 34 j 0 aL -56 0 -26 fL -92 aR -56 0 26 fR -92 g 60 t 30 w 0 s 0.6";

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
		List<Key> k = move(BossActions.VOLLEY);
		key(k, 9, 'o', "y 6 cx -14 hx -10 j 20 aL -34 0 74 fL -58 aR -34 0 -74 fR -58 g -10 w 0.9 s 1.3");
		key(k, 17, 's', "y 7 cx -18 cy 16 hx -10 j 20 aL -30 0 80 fL -70 aR -40 0 -84 fR -80 g 10 w 1 s 1.4");
		key(k, 21, 'i', "y 5 cx 26 cy -24 hx -20 j 38 aL 8 0 40 fL -40 aR -96 0 6 fR -4 g -14 w 0.8 s 1.3");
		key(k, 42, 's', "y 5 cx 24 cy -16 hx -20 j 30 aL 8 0 40 fL -40 aR -94 0 2 fR -8 g -14 w 0.8 s 1.2");
		key(k, 58, 's', "");
		k = move(BossActions.STRIKE);
		int[] c = FireRules.CLAWS;
		key(k, 5, 'o', "cx 2 cy 44 hx -8 j 20 aR -128 0 -56 fR -44 aL 16 0 30 fL -60 g -20");
		key(k, c[0] + 1, 'i', "y 0 cx 34 cy -46 hx -20 j 30 aR -58 0 44 fR -6 aL 26 0 36 fL -60 g -8 s 1.3");
		key(k, 14, 'o', "cx 4 cy -46 hx -8 j 20 aL -128 0 56 fL -44 aR 16 0 -20 fR -60 g -20");
		key(k, c[1] + 1, 'i', "y 0 cx 34 cy 46 hx -20 j 30 aL -58 0 -44 fL -6 aR 26 0 -36 fR -60 g -8 s 1.3");
		key(k, 27, 'o', "y 14 cx -30 hx -4 j 40 aL -164 0 26 fL -40 aR -164 0 -26 fR -40 g -24 w 1.1 s 1.5");
		key(k, c[2] + 1, 'i', "y -4 cx 52 hx -30 j 44 aL -52 0 4 fL -6 aR -52 0 -4 fR -6 g 4 t 22 w 0.7 s 1.5");
		key(k, 38, 's', "y -4 cx 50 hx -30 j 30 aL -48 0 4 fL -8 aR -48 0 -4 fR -8 g 4 t 20 w 0.6 s 1.2");
		key(k, FireRules.CLAW_END, 's', "");
		k = move(BossActions.LONG_CASTING);
		key(k, 12, 'o', "y 6 cx -20 hx -26 j 12 aL 26 0 34 fL -50 aR 26 0 -34 fR -50 g 40 w 0.9 s 1.3");
		key(k, 21, 's', "y 8 cx -28 hx -30 j 8 aL 34 0 38 fL -54 aR 34 0 -38 fR -54 g 50 w 1 s 1.6");
		key(k, FireRules.BREATH_FIRE + 1, 'i', "y 2 cx 34 hx -28 j 54 aL 34 0 48 fL -30 aR 34 0 -48 fR -30 g -10 t 18 w 1 s 1.5");
		key(k, FireRules.BREATH_STOP, 's', "y 2 cx 32 hx -26 j 50 aL 30 0 46 fL -30 aR 30 0 -46 fR -30 g -10 t 18 w 0.9 s 1.3");
		key(k, FireRules.BREATH_END, 's', "");
		k = move(BossActions.SPINNING);
		key(k, FireRules.DIVE_UP - 1, 'o', "y -6 cx 46 hx -10 aL 40 0 26 fL -40 aR 40 0 -26 fR -40 g 30 t 34 w 0 s 0.9");
		key(k, 12, 'i', "y 4 cx -14 hx -40 j 30 aL 30 0 10 fL -6 aR 30 0 -10 fR -6 t 4 w 0.2 s 1.7");
		key(k, 21, 's', "y 4 rp 20 cx -10 hx -30 j 30 aL -40 0 86 fL -14 aR -40 0 -86 fR -14 t 10 w 1.2 s 1.8");
		key(k, 27, 's', "y 4 rp 166 cx 4 hx -10 j 40 aL -172 0 -8 fL -4 aR -172 0 8 fR -4 t 2 w 0.1 s 2");
		key(k, FireRules.DIVE_IN, 's', "y 4 rp 172 cx 4 hx -10 j 40 aL -172 0 -8 fL -4 aR -172 0 8 fR -4 t 2 w 0 s 2");
		key(k, FireRules.DIVE_OUT - 1, 's', "y 4 cx -10 hx -50 j 50 aL -170 0 14 fL -10 aR -170 0 -14 fR -10 t 2 w 0.3 s 2");
		key(k, FireRules.DIVE_OUT + 5, 'o', "y 4 cx -16 hx -44 j 50 aL -160 0 40 fL -10 aR -160 0 -40 fR -10 g -20 t 6 w 1.2 s 2");
		key(k, FireRules.DIVE_END, 's', "");
		k = move(BossActions.CHARGE);
		key(k, 8, 'o', "cx 8 cy -14 hx 6 j 10 aL -70 0 -22 fL -60 aR -150 0 -20 fR -30 g 70 s 1.1");
		key(k, 13, 'i', "cx 30 cy 8 hx 6 j 10 aL -70 0 -24 fL -54 aR -64 0 22 fR -34 g 70 s 1.4");
		key(k, 18, 'o', "y 6 cx -12 cy 40 hx -14 j 20 aL -60 0 10 fL -40 aR -110 0 -70 fR -60 g -10 s 1.2");
		key(k, FireRules.BRAND_THROW + 1, 'i', "y 2 cx 28 cy -36 hx -18 j 34 aL 20 0 40 fL -40 aR -88 0 20 fR -4 g -20 s 1.3");
		key(k, FireRules.BRAND_END, 's', "");
		k = move(BossActions.ROCK_RAIN);
		key(k, 10, 'o', "y -6 cx 44 hx 20 aL -10 0 14 fL -50 aR -10 0 -14 fR -50 g 60 t 26 w 0.1");
		key(k, FireRules.RAIN_CALL, 'b', "y 12 cx -26 hx -44 j 50 aL -168 0 34 fL -8 aR -168 0 -34 fR -8 g -20 w 1.2 s 1.8");
		key(k, 31, 's', "y 12 cx -24 hx -42 j 40 aL -166 0 36 fL -8 aR -166 0 -36 fR -8 g -20 w 1.1 s 1.5");
		key(k, FireRules.RAIN_END, 's', "");
		k = move(BossActions.JUDGEMENT);
		key(k, 14, 'o', "y -4 cx 36 hx 22 aL -80 0 -34 fL -60 aR -80 0 34 fR -60 g 40 t 28 w 0.1");
		key(k, 26, 'b', "y 16 cx -20 hx -46 j 20 aL -172 0 30 fL -14 aR -172 0 -30 fR -14 g -24 w 1.2 s 1.4");
		key(k, FireRules.SUN_BURST - 12, 's', "y 20 cx -24 hx -50 j 30 aL -174 0 40 fL -12 aR -174 0 -40 fR -12 g -24 w 1.3 s 1.7");
		key(k, FireRules.SUN_BURST - 4, 'o', "y 24 cx -34 hx -50 j 50 aL -186 0 40 fL -24 aR -186 0 -40 fR -24 g 60 w 1.3 s 1.9");
		key(k, FireRules.SUN_BURST + 1, 'i', "y -6 cx 58 hx -20 j 50 aL -40 0 10 fL -4 aR -40 0 -10 fR -4 g 70 t 30 w 0.4 s 1.6");
		key(k, FireRules.SUN_BURST + 10, 's', "y -6 cx 54 hx -14 j 20 aL -36 0 10 fL -10 aR -36 0 -10 fR -10 g 60 t 28 w 0.3");
		key(k, FireRules.SUN_END, 's', "");
		k = move(BossActions.FISSURE);
		key(k, 9, 'o', "y 16 cx -28 hx -20 j 40 aL -172 0 14 fL -30 aR -172 0 -14 fR -30 g 70 w 1.1 s 1.5");
		key(k, FireRules.ERUPT_FIRST + 1, 'i', "y -12 cx 62 hx -34 j 50 aL -62 0 8 fL -8 aR -62 0 -8 fR -8 g 70 t 28 w 0.5 s 1.4");
		for (int i = 0; i < 4; i++){
			int at = FireRules.ERUPT_FIRST + i * FireRules.ERUPT_EVERY;
			key(k, at + 14, 's', "y -10 cx 56 hx -20 j 20 aL -58 0 10 fL -14 aR -58 0 -10 fR -14 g 70 t 26 w 0.4 s 1.1");
			key(k, at + FireRules.ERUPT_WARN + 2, 'i', "y 6 cx 4 hx -40 j 54 aL -30 0 62 fL -30 aR -30 0 -62 fR -30 g -20 t 16 w 1.2 s 1.8");
			key(k, at + FireRules.ERUPT_EVERY + 3, 's', "y -10 cx 56 hx -24 j 30 aL -60 0 10 fL -10 aR -60 0 -10 fR -10 g 70 t 26 w 0.4 s 1.2");
		}
		k = move(BossActions.LEAPING);
		key(k, 7, 'o', "y -10 cx 50 hx 10 aL 30 0 30 fL -40 aR 30 0 -30 fR -40 g 40 t 32 w 0.1");
		key(k, FireRules.FLY_UP, 'i', "y 8 rp 14 cx -12 hx -40 j 40 aL -60 0 90 fL -10 aR -60 0 -90 fR -10 t 6 w 1.3 s 2");
		k = move(BossActions.DOMAIN);
		key(k, FireRules.NOVA_PULL, 'o', "y 4 cx -20 hx -50 j 30 aL -70 0 80 fL -20 aR -70 0 -80 fR -20 g -20 t 12 w 1.3 s 1.8");
		key(k, 44, 's', "y 4 cx 40 hx 30 j 10 aL -70 0 -30 fL -90 aR -70 0 30 fR -90 g 60 t 34 w 0.4 s 1.6");
		key(k, FireRules.NOVA_BURST, 's', "y 4 cx -20 hx -50 j 50 aL -60 0 80 fL -20 aR -60 0 -80 fR -20 g -20 t 12 w 1.2 s 1.6");
		key(k, FireRules.NOVA_BURST + 14, 's', "y -6 cx 44 hx 24 j 24 aL -40 0 10 fL -10 aR -40 0 -10 fR -10 g 20 t 26 w 0.1 s 0.7");
		key(k, FireRules.NOVA_END, 's', "");
		k = move(BossActions.ENRAGING);
		key(k, 5, 'o', "y 4 cx -30 hx -40 j 40 aL -40 0 70 fL -20 aR -30 0 -66 fR -20 g -20 s 0.7");
		key(k, 18, 'i', CURLED);
		key(k, FireRules.ENRAGE_BURST - 1, 's', CURLED);
		key(k, FireRules.ENRAGE_BURST + 5, 'b', GLORY);
		key(k, 56, 's', GLORY);
		key(k, FireRules.ENRAGE_END, 's', "");
		k = move(BossActions.STAGGERED);
		String limp = "y -6 cx 46 cz -5 hx 26 j 24 aL -40 0 8 fL -6 aR -40 0 -8 fR -6 g 10 t 24 w 0 s 0.55";
		key(k, 4, 'o', "y 2 cx -30 cz 10 hx -36 j 46 aL -50 0 66 fL -20 aR -36 0 -60 fR -20 g -20 w 0.6");
		key(k, 13, 's', limp);
		key(k, 36, 's', limp);
		key(k, FireRules.STUN_END, 's', "");
		key(OUT, 0, 's', "");
		key(OUT, 5, 'o', "y 4 cx -34 cz 8 hx -44 j 54 aL -56 0 74 fL -20 aR -46 0 -66 fR -20 g -24 w 0.2 s 0");
		key(OUT, 16, 'i', "y -14 cx 54 cz -6 hx 34 j 10 aL -46 0 10 fL -8 aR -46 0 -10 fR -8 g 30 t 32 w 0 s 0");
		key(OUT, FireRules.OUT_END - 18, 's', "y -14 cx 50 cz -4 hx 32 j 10 aL -44 0 10 fL -8 aR -44 0 -10 fR -8 g 30 t 32 w 0 s 0");
		key(OUT, FireRules.OUT_END, 's', "y 0 cx 20 hx -4 j 20 s 0.4");
		k = move(BossActions.RISING);
		String asleep = "y -10 cx 50 hx 34 j 0 aL -40 0 -8 fL -60 aR -40 0 8 fR -60 g 40 t 30 w 0 s 0";
		key(k, 1, 's', asleep);
		key(k, FireRules.RISE_BURST - 12, 's', asleep);
		key(k, FireRules.RISE_BURST - 2, 's', "y -6 cx 40 hx 10 j 6 aL -50 0 -14 fL -80 aR -50 0 14 fR -80 g 60 t 26 w 0 s 0");
		key(k, FireRules.RISE_BURST + 4, 'b', GLORY);
		key(k, 102, 's', GLORY);
		key(k, FireRules.RISE_END, 's', "");
		k = move(BossActions.CASTING);
		key(k, 8, 'o', "cx 0 aL -120 0 40 fL -30 g -10 s 1.2");
		key(k, 23, 's', "cx 4 aL -110 0 36 fL -30 g -10 s 1.2");
		key(k, 34, 's', "");
		key(DYING, 0, 's', "");
		key(DYING, 6, 'o', "y 4 cx -34 cz 9 hx -44 j 54 aL -60 0 80 fL -16 aR -44 0 -70 fR -16 g -24 w 0.8 s 2");
		key(DYING, 26, 's', "y -10 cx 48 hx 20 j 20 aL -60 0 -20 fL -80 aR -44 0 6 fR -30 g 40 t 28 w 0.2 s 1");
		key(DYING, 58, 's', "y -12 cx 52 hx 30 j 8 aL -50 0 -20 fL -80 aR -44 0 -6 fR -14 g 30 t 30 w 0 s 0.5");
		key(DYING, 84, 's', "y -8 cx 10 hx -40 j 30 aL -100 0 20 fL -20 aR -100 0 -20 fR -20 g -10 t 26 w 0 s 0.2");
		key(DYING, 200, 's', "y -6 cx -6 hx -56 j 40 aL -130 0 30 fL -10 aR -130 0 -30 fR -10 g -10 t 24 w 0 s 0");
	}

	private FirePose(){}

	/** What is not said is as at rest. */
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

	static float[] of(BossActions action, double tick, boolean out){
		return sample(out && action == BossActions.STAGGERED ? OUT : MOVES.get(action), tick);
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
			return mix(a.pose, b.pose, b.ease == 'o' ? GuardianShapes.easeOut(t) : b.ease == 'i' ? GuardianShapes.easeIn(t) : b.ease == 'b' ? GuardianShapes.overshoot(t) : GuardianShapes.smooth(t));
		}
		return keys.get(keys.size() - 1).pose.clone();
	}

	static float[] mix(float[] a, float[] b, double t){
		float[] out = new float[SIZE];
		for (int i = 0; i < SIZE; i++) out[i] = (float)(a[i] + (b[i] - a[i]) * t);
		return out;
	}
}

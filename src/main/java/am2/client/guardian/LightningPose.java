package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.lightning.LightningRules;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * How the Lightning Guardian holds himself, by key poses. Angles in degrees; a raised arm is negative, leaning forward
 * is positive.
 */
final class LightningPose {
	/** WIDE: how far the drums are from the middle, 1 at rest. SPIN: degrees the ring of drums has turned. HAIR: how much the hair and the plates stand out. */
	static final int Y = 0, PITCH = 1, CX = 2, CY = 3, CZ = 4, HX = 5, HY = 6, AL = 7, AR = 10, FL = 13, FR = 14, WIDE = 15, SPIN = 16, HAIR = 17, SIZE = 18;
	private static final String[] NAMES = {"y", "rp", "cx", "cy", "cz", "hx", "hy", "", "", "", "", "", "", "fL", "fR", "w", "sp", "s"};
	private static final String REST = "aL -14 0 24 fL -46 aR -14 0 -24 fR -46 w 1 ";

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
	/** Arms wide, chest out, the drums thrown open. */
	private static final String GLORY = "y 12 cx -20 hx -18 aL -60 0 84 fL -34 aR -60 0 -84 fR -34 w 1.3 s 34";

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
		List<Key> k = move(BossActions.STRIKE);
		// the arm goes back as each lance is aimed, and throws as each one lands
		String back = "y 4 cx -10 cy -38 hx -4 aR -156 0 -22 fR -46 aL -72 0 18 fL -20 s 10", thrown = "y 2 cx 16 cy 30 hx -8 aR -86 0 10 fR -4 aL 22 0 40 fL -50 w 1.1 s 20";
		key(k, 6, 'o', back);
		int first = LightningRules.STRIKE_FIRST + LightningRules.STRIKE_WARN - LightningRules.STRIKE_FLIGHT;
		key(k, first - 2, 's', back);
		for (int i = 0; i < 6; i++){
			key(k, first + i * LightningRules.STRIKE_EVERY, 'i', thrown);
			key(k, first + i * LightningRules.STRIKE_EVERY + 5, 's', i < 5 ? back : "");
		}
		k = move(BossActions.CHARGE);
		key(k, 14, 'o', "y 2 cx 26 hx 14 aL -56 0 -26 fL -100 aR -56 0 26 fR -100 w 0.86 s 8");
		key(k, 66, 's', "y 8 cx 30 hx 16 aL -60 0 -30 fL -112 aR -60 0 30 fR -112 w 0.74 sp 120 s 26");
		for (int at : LightningRules.STATIC){
			key(k, at - 4, 's', "y 6 cx 22 hx 6 aL -120 0 6 fL -60 aR -120 0 -6 fR -60 w 0.84 sp 150 s 24");
			key(k, at, 'i', "y 0 cx 18 hx -12 aL -46 0 50 fL -10 aR -46 0 -50 fR -10 w 1.3 sp 180 s 40");
		}
		key(k, LightningRules.STATIC_END, 's', "sp 180");
		k = move(BossActions.LONG_CASTING);
		key(k, 12, 'o', "y 4 cx -6 cy -22 aR -84 0 -8 fR -14 aL -6 0 34 fL -60 s 8");
		key(k, LightningRules.ROD_GRAB, 'o', "y 6 cx -8 cy -26 hx -4 aR -92 0 -6 fR -4 aL -10 0 40 fL -66 s 14");
		key(k, LightningRules.ROD_TOP, 's', "y 12 cx -20 hx -22 aR -146 0 -16 fR -10 aL -100 0 34 fL -30 w 1.12 sp 60 s 20");
		key(k, LightningRules.ROD_BURN, 'o', "y 14 cx -22 hx -26 aR -150 0 -8 fR -4 aL -150 0 8 fL -4 w 1.2 sp 100 s 34");
		key(k, LightningRules.ROD_THROW - 5, 's', "y 16 cx -26 hx -26 aR -168 0 -10 fR -30 aL -168 0 10 fL -30 w 1.2 sp 170 s 36");
		key(k, LightningRules.ROD_THROW + 1, 'i', "y -4 cx 34 hx -10 aR -40 0 -6 fR -10 aL -40 0 6 fL -10 w 0.95 sp 180 s 14");
		key(k, LightningRules.ROD_BOLT, 's', "y -2 cx 26 hx -10 aR -36 0 -8 fR -16 aL -36 0 8 fL -16 sp 180 s 14");
		key(k, LightningRules.ROD_END, 's', "sp 180");
		k = move(BossActions.CASTING);
		key(k, 9, 'o', "y 8 cx -14 hx -8 aL -150 0 20 fL -30 aR -150 0 -20 fR -30 s 12");
		key(k, LightningRules.RUNE_CAST, 'i', "y -4 cx 34 hx -4 aL -66 0 14 fL -6 aR -66 0 -14 fR -6 w 1.14 s 22");
		key(k, 22, 's', "y -4 cx 32 hx -4 aL -64 0 16 fL -8 aR -64 0 -16 fR -8 w 1.1 s 16");
		key(k, 60, 's', "");
		k = move(BossActions.SMASH);
		key(k, 14, 'o', "y 6 cx -8 hx 8 aL -130 0 -34 fL -96 aR -130 0 34 fR -96 w 0.8 s 10");
		key(k, 22, 's', "y 14 cx -14 hx 6 aL -140 0 -34 fL -100 aR -140 0 34 fR -100 w 0.76 s 16");
		key(k, LightningRules.RING_GO, 'i', "y -10 cx 36 hx -14 aL -30 0 40 fL -10 aR -30 0 -40 fR -10 w 1.34 sp 60 s 40");
		key(k, LightningRules.RING_END, 's', "sp 60");
		k = move(BossActions.SPINNING);
		for (int i = 0; i < 4; i++){
			int at = LightningRules.STEP_FIRST + i * LightningRules.STEP_EVERY;
			key(k, at + 5, 'o', "y -4 rp 24 cx 20 cy 34 hx -26 aL -30 0 30 fL -90 aR 34 0 -30 fR -60 w 0.84 s 6");
			key(k, at + LightningRules.STEP_WARN, 's', "y -6 rp 30 cx 22 cy 42 hx -30 aL -30 0 30 fL -100 aR 44 0 -34 fR -70 w 0.8 s 4");
			key(k, at + LightningRules.STEP_WARN + 2, 'o', "y 2 rp 18 cx 10 cy -40 hx -14 aL -30 0 50 fL -30 aR -88 0 -40 fR -8 w 1.2 s 34");
		}
		key(k, LightningRules.STEP_FIRST + 4 * LightningRules.STEP_EVERY + 6, 's', "");
		k = move(BossActions.JUDGEMENT);
		key(k, 10, 'o', "y -6 cx 24 hx 14 aL -40 0 -20 fL -80 aR -40 0 20 fR -80 w 0.85 s -4");
		key(k, LightningRules.JUDGE_UP, 'b', GLORY);
		key(k, LightningRules.JUDGE_RODS, 's', "y 8 cx -16 hx -14 aL -100 0 66 fL -20 aR -100 0 -66 fR -20 w 1.3 sp 240 s 36");
		key(k, LightningRules.JUDGE_FALL - 30, 's', "y 12 cx -26 hx -30 aL -160 0 14 fL -10 aR -160 0 -14 fR -10 w 1.42 sp 420 s 44");
		key(k, LightningRules.JUDGE_FALL - 3, 's', "y 16 cx -30 hx -30 aL -172 0 10 fL -20 aR -172 0 -10 fR -20 w 1.5 sp 700 s 48");
		key(k, LightningRules.JUDGE_FALL + 1, 'i', "y -6 cx 40 hx 6 aL -40 0 12 fL -8 aR -40 0 -12 fR -8 w 1.0 sp 720 s 20");
		key(k, LightningRules.JUDGE_END, 's', "sp 720");
		k = move(BossActions.ENRAGING);
		key(k, 10, 'o', "y -8 cx 40 hx 24 aL -56 0 -30 fL -110 aR -56 0 30 fR -110 w 0.7 s -4");
		key(k, 32, 's', "y -10 cx 46 hx 28 aL -60 0 -32 fL -118 aR -60 0 32 fR -118 w 0.6 sp 120 s 10");
		key(k, LightningRules.ENRAGE_BURST, 'b', GLORY + " sp 180");
		key(k, 50, 's', GLORY + " sp 180");
		key(k, LightningRules.ENRAGE_END, 's', "sp 180");
		k = move(BossActions.STAGGERED);
		key(k, 4, 'o', "y -4 cx -34 cz 12 hx -30 aL -50 0 76 fL -14 aR -40 0 -76 fR -14 w 1.24 s 26");
		key(k, 14, 's', "y -20 cx 44 cz -6 hx 30 aL -24 0 6 fL -10 aR -18 0 -6 fR -16 w 0.9 sp -14 s -10");
		key(k, 70, 's', "y -20 cx 40 cz -6 hx 28 aL -24 0 6 fL -10 aR -18 0 -6 fR -16 w 0.9 sp -18 s -10");
		key(k, 78, 'i', "y 6 cx -18 hx -20 aL -40 0 60 fL -30 aR -40 0 -60 fR -30 w 1.2 s 34");
		key(k, LightningRules.STAGGER_END, 's', "");
		k = move(BossActions.RISING);
		key(k, 1, 's', "y 10 cx 30 hx 30 aL -56 0 -30 fL -110 aR -56 0 30 fR -110 w 1.0 s -4");
		key(k, 80, 's', "y 6 cx 34 hx 34 aL -56 0 -30 fL -114 aR -56 0 30 fR -114 w 0.8 s -4");
		key(k, LightningRules.RISE_NAME + 1, 'b', GLORY);
		key(k, 106, 's', GLORY);
		key(k, LightningRules.RISE_END, 's', "");
		key(DYING, 0, 's', "");
		key(DYING, 4, 'o', "y 2 cx -34 cz 8 hx -34 aL -50 0 80 fL -16 aR -40 0 -70 fR -16 w 1.2 s 30");
		key(DYING, 20, 's', "y -14 cx 36 hx 24 aL -60 0 -20 fL -70 aR -20 0 -8 fR -20 w 0.95 s 0");
		key(DYING, 84, 's', "y -16 cx 40 hx 26 aL -66 0 -24 fL -80 aR -30 0 -8 fR -30 w 1.0 s 4");
		key(DYING, 98, 'b', "y 14 cx -30 hx -46 aL -110 0 70 fL -14 aR -110 0 -70 fR -14 w 1.2 s 44");
		key(DYING, 200, 's', "y 30 cx -34 hx -50 aL -150 0 40 fL -8 aR -150 0 -40 fR -8 w 1.4 s 50");
	}

	private LightningPose(){}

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

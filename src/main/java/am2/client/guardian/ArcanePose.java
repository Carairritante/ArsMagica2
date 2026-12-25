package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.arcane.ArcaneRules;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * How the Arcane Guardian holds himself, by key poses. Angles in degrees; a raised arm is negative, leaning forward is
 * positive. The staff stands upright when aR + fR + w is 0, and points ahead at 90.
 */
final class ArcanePose {
	/** W: the hand with the staff. BX..BZ: how far the book is from its place. OPEN: how open it is. FLARE: how far the robe spreads. */
	static final int Y = 0, PITCH = 1, CX = 2, CY = 3, CZ = 4, HX = 5, HY = 6, AL = 7, AR = 10, FL = 13, FR = 14, W = 15, BX = 16, BY = 17, BZ = 18, OPEN = 19, FLARE = 20, SIZE = 21;
	private static final String[] NAMES = {"y", "rp", "cx", "cy", "cz", "hx", "hy", "", "", "", "", "", "", "fL", "fR", "w", "bx", "by", "bz", "o", "s"};
	private static final String REST = "aL -26 0 14 fL -58 aR -22 0 -14 fR -44 w 62 by 4 bz 5 o 1 s 0 ";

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
	/** Arms wide, book open before him, the robe blown out. */
	private static final String GLORY = "y 14 cx -16 hx -16 aL -70 0 72 fL -26 aR -80 0 -66 fR -24 w 104 by 10 bx -15 bz 6 s 26";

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
		key(k, 8, 'o', "y 8 cx -14 cy 22 hx -8 aR -168 0 -10 fR -8 w 170 aL -30 0 52 fL -30 s 12");
		key(k, 16, 's', "y 10 cx -18 cy 28 hx -8 aR -176 0 -12 fR -10 w 172 aL -26 0 58 fL -34 s 14");
		key(k, 20, 'i', "y 8 cx 16 cy -20 hx -10 aR -92 0 6 fR -4 w 150 aL 18 0 40 fL -40 s 20");
		key(k, 38, 's', "y 8 cx 14 cy -18 hx -10 aR -90 0 6 fR -4 w 146 aL 18 0 42 fL -40 s 16");
		key(k, 62, 's', "");
		k = move(BossActions.RUNE_CUT);
		String left = "y 6 cx 10 cy 44 aR -88 0 34 fR -8 w 152 aL 24 0 30 fL -50 s 18", right = "y 6 cx 8 cy -46 aR -84 0 -52 fR -6 w 150 aL -40 0 26 fL -60 s 18";
		key(k, 5, 'o', "y 4 cx -8 cy -50 aR -96 0 -60 fR -30 w 120 aL -40 0 26 fL -60 s 6");
		for (int i = 0; i < 5; i++) key(k, ArcaneRules.CUT_FIRST + i * ArcaneRules.CUT_EVERY + 1, 'o', i % 2 == 0 ? left : right);
		key(k, 46, 's', "y 4 cx -4 aR -60 0 -10 fR -50 w 110 aL -96 0 6 fL -16 s 8");
		key(k, 62, 's', "");
		k = move(BossActions.COUNTER);
		key(k, 7, 'o', "y 6 cx -6 cy -34 hx -4 aL -92 0 -22 fL -4 aR 26 0 -34 fR -50 w 40 by 6 bx 6 s 10");
		key(k, 50, 's', "y 9 cx -8 cy -38 hx -4 aL -94 0 -26 fL -4 aR 30 0 -36 fR -54 w 42 by 8 bx 6 s 14");
		key(k, ArcaneRules.COUNTER_END, 's', "");
		k = move(BossActions.VEIL);
		key(k, 5, 'i', "y -6 cx 26 cy 30 hx 10 aL -70 0 -46 fL -60 aR -60 0 42 fR -70 w 120 o 0 s -8");
		key(k, 10, 's', "y -4 cx 24 cy -30 hx 10 aL -70 0 -46 fL -60 aR -60 0 42 fR -70 w 120 o 0 s -8");
		key(k, 14, 'b', "y 6 cx -14 aL -40 0 56 fL -24 aR -46 0 -50 fR -20 w 66 s 24");
		key(k, ArcaneRules.VEIL_END, 's', "");
		k = move(BossActions.MIRRORS);
		key(k, 9, 'o', "y 8 cx 16 hx 14 aL -88 0 -40 fL -56 aR -84 0 40 fR -58 w 142 o 0.2 bx -15 by 6 bz 4 s 4");
		key(k, ArcaneRules.MIRRORS_SPLIT, 'i', GLORY);
		key(k, 21, 's', GLORY);
		key(k, ArcaneRules.MIRRORS_END, 's', "");
		k = move(BossActions.DOMAIN);
		// both hands together before the face, as one makes a sign, and then the world opens
		key(k, 10, 'o', "y 12 cx 8 hx 14 aL -86 0 -42 fL -76 aR -86 0 42 fR -76 w 162 o 0 bx -15 by -4 bz 8 s 8");
		key(k, 26, 's', "y 20 cx 10 hx 18 aL -90 0 -44 fL -80 aR -90 0 44 fR -80 w 170 o 0 bx -15 by -2 bz 8 s 14");
		key(k, ArcaneRules.DOMAIN_OPEN, 'b', "y 26 cx -22 hx -22 aL -96 0 84 fL -10 aR -96 0 -84 fR -10 w 106 bx -15 by 14 bz 10 s 40");
		key(k, 46, 's', "y 28 cx -20 hx -20 aL -94 0 82 fL -12 aR -94 0 -82 fR -12 w 106 bx -15 by 14 bz 10 s 34");
		key(k, ArcaneRules.DOMAIN_END, 's', "");
		k = move(BossActions.BEAM);
		key(k, 10, 'o', "y 10 cx -12 cy -30 hx -2 aR -30 0 -20 fR -76 w 196 aL -84 0 -20 fL -12 bx 4 by 8 s 10");
		key(k, 38, 's', "y 14 cx -18 cy -42 hx 0 aR -8 0 -24 fR -96 w 194 aL -86 0 -30 fL -10 bx 4 by 10 s 22");
		key(k, ArcaneRules.BEAM_FIRE, 'i', "y 10 cx 14 cy 6 hx -12 aR -84 0 14 fR -6 w 180 aL -78 0 -26 fL -20 bx 4 by 10 s 36");
		key(k, ArcaneRules.BEAM_STOP, 's', "y 12 cx 10 cy 8 hx -10 aR -80 0 14 fR -10 w 180 aL -76 0 -26 fL -24 bx 4 by 10 s 32");
		key(k, ArcaneRules.BEAM_END, 's', "");
		k = move(BossActions.ENRAGING);
		key(k, 10, 'o', "y -8 cx 40 hx 24 aL -60 0 -34 fL -96 aR -54 0 30 fR -90 w 128 o 0 s -6");
		key(k, 30, 's', "y -10 cx 48 hx 28 aL -64 0 -36 fL -104 aR -56 0 32 fR -98 w 136 o 0 s -8");
		key(k, ArcaneRules.ENRAGE_BURST, 'b', GLORY);
		key(k, 46, 's', GLORY);
		key(k, ArcaneRules.ENRAGE_END, 's', "");
		k = move(BossActions.STAGGERED);
		key(k, 4, 'o', "y -2 cx -30 cz 10 hx -30 aL -40 0 70 fL -20 aR -30 0 -66 fR -20 w 20 o 0 by 4 s 20");
		key(k, 14, 's', "y -10 cx 40 cz -6 hx 26 aL -12 0 8 fL -14 aR -62 0 -10 fR -20 w 90 o 0 by -26 s 10");
		key(k, 50, 's', "y -10 cx 36 cz -6 hx 24 aL -12 0 8 fL -14 aR -60 0 -10 fR -20 w 88 o 0 by -28 s 10");
		key(k, ArcaneRules.STAGGER_END, 's', "");
		k = move(BossActions.RISING);
		key(k, 1, 's', "y 20 cx 26 hx 30 aL -50 0 -30 fL -80 aR -50 0 30 fR -80 w 130 o 0 bx -15 by 2 bz 4 s -6");
		key(k, 76, 's', "y 16 cx 28 hx 32 aL -50 0 -30 fL -84 aR -50 0 30 fR -84 w 134 o 0 bx -15 by 2 bz 4 s -6");
		key(k, 84, 's', "y 14 cx 8 hx -4 aL -50 0 -30 fL -84 aR -50 0 30 fR -84 w 134 o 0.1 bx -15 by 4 bz 4 s -4");
		key(k, ArcaneRules.RISE_OPEN + 1, 'b', GLORY);
		key(k, 102, 's', GLORY);
		key(k, ArcaneRules.RISE_END, 's', "");
		k = move(BossActions.CASTING);
		key(k, 10, 'o', "y 4 cx -8 aL -104 0 30 fL -20 aR -40 0 -20 fR -40 w 80 s 8");
		key(k, 23, 's', "y 4 cx -8 aL -104 0 30 fL -20 aR -40 0 -20 fR -40 w 80 s 8");
		key(k, 200, 's', "");
		key(DYING, 0, 's', "");
		key(DYING, 4, 'o', "y 2 cx -34 cz 8 hx -34 aL -50 0 80 fL -16 aR -40 0 -70 fR -16 w 30 by 6 s 26");
		key(DYING, 24, 's', "y -10 cx 34 hx 22 aL -80 0 -30 fL -80 aR -58 0 -6 fR -30 w 88 bx -9 by -6 s 6");
		key(DYING, 60, 's', "y -6 cx 30 hx 14 aL -96 0 -20 fL -40 aR -50 0 -20 fR -30 w 80 bx -10 by 2 s 6");
		key(DYING, 84, 's', "y 14 cx -24 hx -40 aL -30 0 74 fL -10 aR -30 0 -74 fR -10 w 40 bx -15 by 16 bz 4 s 30");
		key(DYING, 200, 's', "y 24 cx -30 hx -46 aL -26 0 84 fL -8 aR -26 0 -84 fR -8 w 34 bx -15 by 20 bz 4 s 36");
	}

	private ArcanePose(){}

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

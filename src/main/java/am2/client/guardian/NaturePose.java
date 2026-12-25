package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.nature.NatureRules;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * How the Nature Guardian holds himself, by key poses. Angles in degrees; a raised arm is negative, leaning forward is
 * positive. The scythe stands upright when aR + fR + w is 0 and points ahead at 90; its blade then looks down when r is
 * 0, to his left at 90 and to his right at -90. The shield always stays upright, whatever the arm does.
 */
final class NaturePose {
	/** W: the hand with the scythe, R: its turn around its own staff, SY and SX: the turn of the shield. FLARE: how far the leaves and the roots spread. */
	static final int Y = 0, PITCH = 1, CX = 2, CY = 3, CZ = 4, HX = 5, HY = 6, AL = 7, AR = 10, FL = 13, FR = 14, W = 15, R = 16, SY = 17, SX = 18, FLARE = 19, SIZE = 20;
	private static final String[] NAMES = {"y", "rp", "cx", "cy", "cz", "hx", "hy", "", "", "", "", "", "", "fL", "fR", "w", "r", "sy", "sx", "s"};
	private static final String REST = "cx 6 hx -2 aL -34 0 8 fL -52 aR -20 0 -12 fR -40 w 66 r 0 sy -14 sx 0 s 0 ";
	/** Arms wide, everything of him open. */
	private static final String GLORY = "y 6 cx -20 hx -22 aL -80 0 74 fL -20 aR -92 0 -64 fR -14 w 98 r 0 sy 20 s 30";
	/** Folded, as a seed. */
	private static final String SEED = "cx 46 hx 34 aL -58 0 -20 fL -70 aR -56 0 22 fR -84 w 140 s -14";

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
		int[] cut = NatureRules.SWEEPS;
		List<Key> k = move(BossActions.STRIKE);
		key(k, 8, 'o', "cx 4 cy -66 cz 6 hy 30 aR -84 0 -44 fR -20 w 176 r 84 aL -46 0 22 fL -70 s 6");
		key(k, cut[0] - 2, 's', "cx 2 cy -72 cz 8 hy 32 aR -84 0 -48 fR -22 w 178 r 84 aL -46 0 22 fL -70 s 8");
		key(k, cut[0] + 2, 's', "cx 18 cy 62 cz -8 hy -26 aR -86 0 34 fR -6 w 178 r 88 aL -20 0 44 fL -50 s 20");
		key(k, cut[1] - 6, 's', "cx 12 cy 70 cz -8 hy -30 aR -88 0 42 fR -16 w 184 r -86 aL -20 0 46 fL -52 s 8");
		key(k, cut[1] - 2, 's', "cx 12 cy 74 cz -8 hy -32 aR -88 0 44 fR -18 w 186 r -88 aL -20 0 46 fL -52 s 8");
		key(k, cut[1] + 2, 's', "cx 18 cy -60 cz 8 hy 24 aR -86 0 -46 fR -6 w 174 r -88 aL -50 0 12 fL -60 s 20");
		key(k, cut[2] - 7, 's', "y 4 cx -30 cy -14 hx 14 aR -186 0 -10 fR -20 w 160 r 0 aL -90 0 30 fL -30 s 12");
		key(k, cut[2] - 3, 's', "y 6 cx -34 cy -16 hx 16 aR -192 0 -10 fR -24 w 162 r 0 aL -92 0 32 fL -30 s 14");
		key(k, cut[2] + 1, 'i', "y -8 cx 44 cy 8 hx -24 aR -78 0 8 fR -4 w 176 r 0 aL 10 0 52 fL -40 s 30");
		key(k, cut[2] + 9, 's', "y -6 cx 40 cy 8 hx -22 aR -76 0 8 fR -4 w 172 r 0 aL 8 0 50 fL -44 s 18");
		key(k, NatureRules.STRIKE_END, 's', "");
		k = move(BossActions.THROWING_SICKLE);
		key(k, NatureRules.THROW_GO - 5, 'o', "cx -10 cy -70 cz 8 hy 44 aR -96 0 -70 fR -30 w 190 r 80 aL -78 0 -14 fL -16 s 10");
		key(k, NatureRules.THROW_GO + 2, 'i', "cx 26 cy 60 cz -8 hy -30 aR -90 0 40 fR -4 w 176 r 88 aL 6 0 40 fL -50 s 22");
		key(k, NatureRules.THROW_END, 's', "cx 10 cy 10 aR -40 0 -20 fR -20 w 90");
		k = move(BossActions.SPINNING);
		key(k, 8, 'o', "y -6 cx 20 cy -80 hx 6 aR -80 0 -40 fR -30 w 186 r 86 aL -70 0 60 fL -30 s 4");
		key(k, NatureRules.SPIN_FROM, 's', "y 2 cx 10 cy 0 hx -8 aR -92 0 -30 fR -4 w 184 r 88 aL -84 0 70 fL -12 s 46");
		key(k, NatureRules.SPIN_TO, 's', "y 4 cx 6 cy 0 hx -10 aR -94 0 -34 fR -2 w 184 r 88 aL -86 0 74 fL -10 s 52");
		key(k, NatureRules.SPIN_TO + 6, 's', "y -6 cx 30 cz 14 hx 20 aR -40 0 -20 fR -20 w 120 r 40 aL -20 0 40 fL -30 s 12");
		key(k, NatureRules.SPIN_END, 's', "");
		k = move(BossActions.SHIELD_BASH);
		key(k, 10, 'o', "y -6 cx 14 cy -46 hy 40 hx 4 aL -30 0 -10 fL -110 aR 30 0 -30 fR -50 w 70 sy 46 s 6");
		key(k, NatureRules.CHARGE_GO - 2, 's', "y -8 cx 18 cy -50 hy 44 hx 4 aL -26 0 -10 fL -116 aR 34 0 -34 fR -50 w 70 sy 50 s 8");
		key(k, NatureRules.CHARGE_GO + 2, 'o', "y -4 cx 40 cy 26 hx -26 hy -20 aL -88 0 -18 fL -20 aR 50 0 -30 fR -30 w 60 sy -8 s 34");
		key(k, NatureRules.CHARGE_GO + NatureRules.CHARGE_FOR, 's', "y -4 cx 40 cy 28 hx -26 hy -22 aL -88 0 -18 fL -20 aR 52 0 -30 fR -30 w 60 sy -8 s 38");
		key(k, NatureRules.CHARGE_GO + NatureRules.CHARGE_FOR + 5, 's', "y -10 cx 48 cy 20 hx -4 aL -60 0 10 fL -30 aR -40 0 -14 fR -20 w 80 s 10");
		key(k, NatureRules.CHARGE_END, 's', "");
		k = move(BossActions.FISSURE);
		key(k, 5, 'o', "y 8 cx -18 hx 6 aR -130 0 -20 fR -40 w 170 aL -70 0 40 fL -30 s 10");
		key(k, 9, 'i', "y -8 cx 30 hx -12 aR -52 0 6 fR -40 w 92 aL -80 0 44 fL -10 s 26");
		key(k, 50, 's', "y -10 cx 34 hx -16 aR -50 0 6 fR -44 w 94 aL -86 0 50 fL -6 s 30");
		key(k, 200, 's', "y -10 cx 34 hx -16 aR -50 0 6 fR -44 w 94 aL -86 0 50 fL -6 s 30");
		k = move(BossActions.VEIL);
		key(k, 4, 's', "y -10 " + SEED);
		key(k, NatureRules.BURROW_IN + 3, 'i', "y -110 " + SEED);
		key(k, NatureRules.BURROW_OUT - 2, 's', "y -110 " + SEED);
		key(k, NatureRules.BURROW_OUT + 4, 'b', "y 14 cx -26 hx -20 aL -90 0 60 fL -10 aR -160 0 -20 fR -10 w 150 s 40");
		key(k, NatureRules.BURROW_END, 's', "");
		k = move(BossActions.DOMAIN);
		key(k, 12, 'o', "y -6 cx 24 hx 20 aL -80 0 -30 fL -60 aR -70 0 26 fR -60 w 130 s -8");
		key(k, NatureRules.BLOOM_SOW - 4, 's', "y -8 cx 28 hx 24 aL -84 0 -32 fL -64 aR -72 0 28 fR -64 w 136 s -10");
		key(k, NatureRules.BLOOM_SOW + 2, 'b', GLORY);
		key(k, NatureRules.BLOOM_SOW + 12, 's', GLORY);
		key(k, NatureRules.BLOOM_END, 's', "");
		k = move(BossActions.JUDGEMENT);
		key(k, 14, 'o', "y 4 cx -14 cy -40 hy 26 aR -170 0 -30 fR -16 w 176 r 60 aL -92 0 20 fL -10 s 16");
		key(k, NatureRules.HARVEST_AIM, 's', "y 8 cx -24 cy -56 hy 40 aR -178 0 -34 fR -20 w 178 r 40 aL -94 0 6 fL -4 s 26");
		key(k, NatureRules.HARVEST_CUT - 4, 's', "y 10 cx -32 cy -66 hy 46 hx 8 aR -188 0 -36 fR -26 w 178 r 20 aL -96 0 0 fL -2 s 34");
		key(k, NatureRules.HARVEST_CUT + 1, 'i', "y -12 cx 46 cy 40 cz -8 hx -26 hy -20 aR -74 0 24 fR -2 w 172 r 10 aL 30 0 50 fL -30 s 48");
		key(k, NatureRules.HARVEST_CUT + 12, 's', "y -12 cx 44 cy 40 cz -8 hx -22 hy -20 aR -72 0 24 fR -4 w 170 r 10 aL 28 0 48 fL -34 s 22");
		key(k, NatureRules.HARVEST_END, 's', "");
		k = move(BossActions.ROCK_RAIN);
		key(k, 10, 'o', "y -10 cx 34 hx 24 aL -70 0 -24 fL -64 aR -66 0 20 fR -64 w 130 s -10");
		key(k, NatureRules.TREE_UP, 's', GLORY);
		for (int i = 0; i < 3; i++){
			int slam = NatureRules.SLAMS[i];
			key(k, slam - 14, 's', "y 8 cx -26 hx -18 aL -150 0 34 fL -20 aR -160 0 -30 fR -20 w 170 s 40");
			key(k, slam - 4, 's', "y 10 cx -32 hx -20 aL -160 0 30 fL -20 aR -170 0 -28 fR -20 w 172 s 46");
			key(k, slam, 'i', "y -12 cx 42 hx -24 aL -60 0 40 fL -10 aR -60 0 -24 fR -20 w 110 s 24");
			key(k, slam + 8, 's', "y -12 cx 40 hx -22 aL -58 0 40 fL -12 aR -58 0 -24 fR -22 w 110 s 20");
		}
		key(k, NatureRules.TREE_END, 's', "");
		k = move(BossActions.RUNE_CUT);
		key(k, NatureRules.REAP_GROW, 'o', "y -4 cx 8 cy -50 hy 30 aR -90 0 -60 fR -10 w 180 aL -60 0 40 fL -40 s 10");
		key(k, NatureRules.REAP_FIRST - 4, 's', "y -10 cx 14 cy -66 hy 40 aR -84 0 -66 fR -4 w 180 aL -70 0 60 fL -30 s 26");
		key(k, NatureRules.REAP_FIRST + 6, 's', "y -8 cx 20 cy -30 hy 14 aR -86 0 -60 fR -2 w 180 aL -76 0 70 fL -14 s 44");
		key(k, NatureRules.REAP_FIRST + NatureRules.REAP_LAP, 's', "y -10 cx 22 cy -24 hy 10 aR -86 0 -58 fR -2 w 180 aL -78 0 72 fL -12 s 46");
		key(k, NatureRules.REAP_SECOND + NatureRules.REAP_LAP2, 's', "y -10 cx 18 cy -60 hy 34 aR -86 0 -64 fR -2 w 180 aL -78 0 72 fL -12 s 46");
		key(k, NatureRules.REAP_END, 's', "");
		k = move(BossActions.ENRAGING);
		key(k, 10, 'o', "y -8 " + SEED);
		key(k, NatureRules.ENRAGE_BURST - 5, 's', "y -12 " + SEED);
		key(k, NatureRules.ENRAGE_BURST + 1, 'b', GLORY);
		key(k, 50, 's', GLORY);
		key(k, NatureRules.ENRAGE_END, 's', "");
		k = move(BossActions.STAGGERED);
		key(k, 4, 'o', "cx -30 cz 12 hx -30 aL -40 0 74 fL -20 aR -40 0 -66 fR -20 w 40 s 26");
		key(k, 14, 's', "y -14 cx 44 cz -6 hx 28 aL -14 0 16 fL -16 aR -64 0 -6 fR -26 w 92 s 14");
		key(k, 58, 's', "y -14 cx 40 cz -6 hx 26 aL -14 0 16 fL -16 aR -62 0 -6 fR -26 w 90 s 14");
		key(k, NatureRules.STAGGER_END, 's', "");
		k = move(BossActions.RISING);
		key(k, 1, 's', "y -110 " + SEED);
		key(k, 48, 's', "y -110 " + SEED);
		key(k, 84, 's', "y -4 " + SEED);
		key(k, NatureRules.RISE_OPEN - 3, 's', "y -6 " + SEED);
		key(k, NatureRules.RISE_OPEN + 3, 'b', GLORY);
		key(k, NatureRules.RISE_OPEN + 15, 's', GLORY);
		key(k, NatureRules.RISE_END, 's', "");
		k = move(BossActions.CASTING);
		key(k, 10, 'o', "y 2 cx -8 aR -104 0 -30 fR -20 w 124 s 10");
		key(k, 23, 's', "y 2 cx -8 aR -104 0 -30 fR -20 w 124 s 10");
		key(k, 200, 's', "");
		key(DYING, 0, 's', "");
		key(DYING, 4, 'o', "cx -34 cz 10 hx -34 aL -50 0 80 fL -16 aR -40 0 -70 fR -16 w 50 s 26");
		key(DYING, 26, 's', "y -14 cx 40 hx 26 aL -30 0 10 fL -20 aR -62 0 -6 fR -30 w 92 s 10");
		key(DYING, 60, 's', "y -14 cx 34 hx 20 aL -30 0 10 fL -20 aR -60 0 -6 fR -30 w 90 s 10");
		// he lifts his face to the light, and stays like that, a tree
		key(DYING, 92, 's', "y -4 cx -14 hx -36 aL -130 0 40 fL -20 aR -120 0 -44 fR -20 w 60 s 22");
		key(DYING, 200, 's', "y -2 cx -16 hx -38 aL -138 0 44 fL -16 aR -126 0 -46 fR -16 w 60 s 24");
	}

	private NaturePose(){}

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

	/** How far he has turned around himself in his whirl, in degrees: it begins and ends gently. */
	static double whirl(double tick){
		double from = NatureRules.SPIN_FROM - 4, to = NatureRules.SPIN_TO + 6, most = 40.0D, t = Math.max(0, Math.min(to, tick) - from), run = to - from, in = 12, out = 14;
		double before = t < in ? t * t / (2 * in) : in / 2 + Math.min(t, run - out) - in, left = Math.max(0, t - (run - out));
		return -most * (before + left - left * left / (2 * out));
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

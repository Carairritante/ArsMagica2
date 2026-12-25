package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.ender.EnderRules;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * How the Ender Guardian holds himself, by key poses. Angles in degrees; a raised arm is negative, leaning forward is
 * positive. Of the wings: ws is how far they are spread, wf how high they are lifted, ww how far they are swept forward,
 * wc how much they curl around him, in degrees for each unit of their length, and wa how much they beat by themselves.
 */
final class EnderPose {
	static final int Y = 0, PITCH = 1, CX = 2, CY = 3, CZ = 4, HX = 5, HY = 6, JAW = 7, AL = 8, AR = 11, FL = 14, FR = 15, LL = 16, LR = 17, SL = 18, SR = 19, WS = 20, WF = 21, WW = 22, WC = 23, WA = 24, TX = 25, SIZE = 26;
	private static final String[] NAMES = {"y", "rp", "cx", "cy", "cz", "hx", "hy", "j", "", "", "", "", "", "", "fL", "fR", "lL", "lR", "sL", "sR", "ws", "wf", "ww", "wc", "wa", "tx"};
	private static final String REST = "cx 12 hx -8 j 4 aL -6 0 15 fL -26 aR -6 0 -15 fR -26 lL -16 sL 34 lR -2 sR 24 ws 0.62 wf 8 ww -24 wc 0 wa 11 tx 12 ";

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
	/** Everything he has, opened wide. */
	private static final String TERROR = "y 10 cx -14 hx -10 j 46 aL -46 0 74 fL -34 aR -46 0 -74 fR -34 lL -8 sL 20 lR 10 sR 30 ws 1 wf 22 ww -8 wa 3 tx 24 ";
	/** The wings closed around him, knees drawn up. */
	private static final String COCOON = "y 6 cx 26 hx 26 j 0 aL -26 0 -6 fL -128 aR -26 0 6 fR -128 lL -74 sL 112 lR -68 sR 108 ws 0.98 wf -13 ww -8 wc 4.3 wa 0 tx 60 ";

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
		List<Key> k = move(BossActions.SPINNING);
		String wound = "y 2 cx 14 cy 44 hx -10 j 26 aR -128 0 -46 fR -56 aL -30 0 30 fL -40 lL -30 sL 60 lR 8 sR 30 ws 0.9 wf 34 ww -30 wa 0 tx 30 ";
		key(k, EnderRules.STEP_GO, 'i', "cx 40 hx 10 aL -40 0 -20 fL -60 aR -40 0 20 fR -60 ws 0.1 wf 0 wa 0 tx -10");
		key(k, EnderRules.STEP_OUT - 1, 's', "cx 20 hx -20 j 10 aL -160 0 16 fL -10 aR -160 0 -16 fR -10 ws 0.1 wa 0");
		key(k, EnderRules.STEP_OUT + 5, 'o', wound);
		key(k, EnderRules.STEP_CLAW - 2, 's', wound);
		key(k, EnderRules.STEP_CLAW + 1, 'o', "y -4 cx 34 cy -52 hx -26 j 40 aR -46 0 40 fR -8 aL 30 0 40 fL -30 lL -50 sL 70 lR 20 sR 30 ws 1 wf -14 ww -50 wa 0 tx 6");
		key(k, 35, 's', "y -4 cx 30 cy -46 hx -24 j 20 aR -40 0 38 fR -14 aL 26 0 36 fL -30 lL -44 sL 64 lR 16 sR 30 ws 0.9 wf -8 ww -40 wa 0 tx 6");
		key(k, EnderRules.STEP_END, 's', "");
		k = move(BossActions.STRIKE);
		key(k, 6, 'o', "y 14 cx -14 hx -6 j 14 aL -20 0 46 fL -30 aR -20 0 -46 fR -30 ws 1 wf 48 ww -34 wa 0 tx 30");
		for (int i = 0; i < 5; i++){
			double at = EnderRules.WAVE_FIRST + i * EnderRules.WAVE_EVERY;
			boolean left = i % 2 == 0;
			key(k, at - 2, 's', "y 14 cx -8 cy " + (left ? 26 : -26) + " hx -8 j 20 aL -20 0 46 fL -30 aR -20 0 -46 fR -30 ws 1 wf 46 ww -34 wa 0 tx 30");
			key(k, at + 2, 'o', "y 10 cx 22 cy " + (left ? -26 : 26) + " cz " + (left ? -12 : 12) + " hx -24 j 34 aL 24 0 40 fL -20 aR 24 0 -40 fR -20 ws 1 wf -22 ww 46 wc 0.5 wa 0 tx 2");
		}
		key(k, 72, 's', "");
		k = move(BossActions.LAUNCHING);
		key(k, 10, 'o', "y 12 cx -12 hx -8 j 8 aL -96 0 60 fL -30 aR -96 0 -60 fR -30 ws 1 wf 30 ww -20 wa 4 tx 26");
		key(k, EnderRules.PEARL_FIRST - 2, 's', "y 14 cx -16 hx -8 j 12 aL -112 0 64 fL -36 aR -112 0 -64 fR -36 ws 1 wf 34 ww -24 wa 4 tx 28");
		for (int i = 0; i < 6; i++){
			boolean left = i % 2 == 0;
			key(k, EnderRules.PEARL_FIRST + i * EnderRules.PEARL_EVERY + 1, 'o', "y 12 cx 12 cy " + (left ? -30 : 30) + " hx -16 j 26 " + (left ? "aL -88 0 -8 fL -4 aR -70 0 -70 fR -50" : "aR -88 0 8 fR -4 aL -70 0 70 fL -50") + " ws 1 wf 20 ww -10 wa 2 tx 16");
		}
		key(k, 66, 's', "");
		k = move(BossActions.SMASH);
		key(k, 14, 'o', "y -6 cx 34 hx 20 j 0 aL -40 0 -20 fL -70 aR -40 0 20 fR -70 lL -40 sL 70 lR -30 sR 66 ws 0.3 wf 0 wa 0 tx 40");
		String held = "y 16 cx -16 hx -46 j 40 aL -156 0 26 fL -14 aR -156 0 -26 fR -14 lL -6 sL 16 lR 8 sR 28 ws 1 wf 40 ww -14 wa 4 tx 34 ";
		key(k, EnderRules.HOLE_OPEN, 'b', held);
		key(k, EnderRules.HOLE_STOP - 3, 's', held);
		key(k, EnderRules.HOLE_STOP + 2, 'o', "y -2 cx 40 hx -20 j 46 aL -30 0 40 fL -10 aR -30 0 -40 fR -10 lL -30 sL 60 lR -20 sR 50 ws 1 wf -26 ww 20 wa 0 tx -4");
		key(k, EnderRules.HOLE_END, 's', "");
		k = move(BossActions.LONG_CASTING);
		key(k, 14, 'o', "y -4 cx 34 hx 30 j 0 aL -50 0 -30 fL -80 aR -50 0 30 fR -80 lL -40 sL 74 lR -30 sR 70 ws 0.4 wf 0 ww 20 wc 1.4 wa 0 tx 40");
		key(k, EnderRules.ROAR_AT - 4, 's', "y 6 cx -30 hx -30 j 6 aL -30 0 40 fL -70 aR -30 0 -40 fR -70 ws 0.6 wf 40 ww -40 wa 0 tx 40");
		key(k, EnderRules.ROAR_AT + 1, 'o', "y 4 cx 26 hx -34 j 52 aL 26 0 62 fL -30 aR 26 0 -62 fR -30 lL -30 sL 40 lR 20 sR 30 ws 1 wf 18 ww 6 wa 2 tx 10");
		key(k, 50, 's', "y 4 cx 24 hx -34 j 50 aL 24 0 64 fL -30 aR 24 0 -64 fR -30 lL -30 sL 40 lR 20 sR 30 ws 1 wf 22 ww 0 wa 2 tx 10");
		key(k, EnderRules.ROAR_END, 's', "");
		k = move(BossActions.SHIELD_BASH);
		key(k, EnderRules.COCOON_FROM + 1, 'o', COCOON);
		key(k, EnderRules.COCOON_BURST - 5, 's', COCOON);
		key(k, EnderRules.COCOON_BURST - 1, 's', COCOON + "cx 36 wc 4.9");
		key(k, EnderRules.COCOON_BURST + 3, 'o', TERROR);
		key(k, EnderRules.COCOON_END, 's', "");
		k = move(BossActions.CHARGE);
		String dive = "y 4 rp 74 cx 4 hx -60 j 40 aL -150 0 14 fL -8 aR -150 0 -14 fR -8 lL 10 sL 8 lR 14 sR 10 ws 0.42 wf 6 ww -66 wa 0 tx 4 ";
		key(k, 6, 'o', "y -6 cx 40 hx -20 j 10 aL 30 0 30 fL -30 aR 30 0 -30 fR -30 lL -60 sL 90 lR -50 sR 86 ws 1 wf 58 ww -20 wa 0 tx 10");
		key(k, 10, 'i', "y 30 cx -10 hx -40 j 20 aL 10 0 14 fL -10 aR 10 0 -14 fR -10 ws 0.9 wf -40 ww -20 wa 0 tx 30");
		key(k, EnderRules.RUSH_UP, 'o', dive);
		key(k, EnderRules.stuck(true), 's', dive);
		k = move(BossActions.CASTING);
		key(k, 6, 'o', "y 14 cx -20 hx -20 j 10 aL -150 0 40 fL -20 aR -150 0 -40 fR -20 ws 0.9 wf 40 wa 0 tx 20");
		key(k, EnderRules.HANDS_FIRST, 'i', "y -4 cx 48 hx -30 j 30 aL -46 0 22 fL -4 aR -46 0 -22 fR -4 lL -50 sL 80 lR -40 sR 80 ws 0.8 wf 16 ww -30 wa 2 tx -10");
		key(k, 80, 's', "y -4 cx 46 hx -30 j 24 aL -50 0 26 fL -4 aR -50 0 -26 fR -4 lL -50 sL 80 lR -40 sR 80 ws 0.8 wf 20 ww -30 wa 3 tx -10");
		key(k, 104, 's', "");
		k = move(BossActions.JUDGEMENT);
		String gaze = "y 26 cx -10 hx -18 j 6 aL -100 0 84 fL -20 aR -100 0 -84 fR -20 lL -4 sL 10 lR 0 sR 14 ws 1 wf 26 ww -2 wa 3 tx 40 ";
		key(k, 5, 'o', "y 6 cx 24 hx 30 j 0 aL -86 0 -40 fL -70 aR -86 0 40 fR -70 ws 0.5 wf 10 ww 20 wa 0 tx 40");
		key(k, EnderRules.EYE_FIRST, 'b', gaze);
		key(k, EnderRules.length(BossActions.JUDGEMENT, true) - 8, 's', gaze);
		key(k, EnderRules.length(BossActions.JUDGEMENT, true), 's', "");
		k = move(BossActions.RUNE_CUT);
		key(k, 8, 'o', "y 10 cx -30 cy 30 hx -20 j 30 aR -160 0 -34 fR -30 aL -30 0 60 fL -40 ws 1 wf 46 ww -40 wa 0 tx 36");
		for (int i = 0; i < EnderRules.GASH_COUNT; i++){
			double at = EnderRules.GASH_FIRST + i * EnderRules.GASH_EVERY + EnderRules.GASH_WARN;
			boolean left = i % 2 == 1;
			key(k, at - 5, 's', "y 14 cx -34 cy " + (left ? -40 : 40) + " hx -20 j 34 " + (left ? "aL -166 0 34 fL -30 aR -20 0 -60 fR -40" : "aR -166 0 -34 fR -30 aL -20 0 60 fL -40") + " ws 1 wf 50 ww -44 wa 0 tx 38");
			key(k, at + 1, 'o', "y -6 cx 54 cy " + (left ? 46 : -46) + " hx -34 j 50 " + (left ? "aL -30 0 -34 fL -4 aR 40 0 -50 fR -30" : "aR -30 0 34 fR -4 aL 40 0 50 fL -30") + " lL -56 sL 80 lR 10 sR 40 ws 1 wf -20 ww -30 wa 0 tx -8");
			key(k, at + 8, 's', "y -4 cx 48 cy " + (left ? 38 : -38) + " hx -30 j 30 " + (left ? "aL -26 0 -30 fL -8 aR 36 0 -46 fR -30" : "aR -26 0 30 fR -8 aL 36 0 46 fL -30") + " lL -50 sL 76 lR 10 sR 40 ws 1 wf -12 ww -30 wa 0 tx -4");
		}
		key(k, EnderRules.length(BossActions.RUNE_CUT, true), 's', "");
		k = move(BossActions.VOLLEY);
		String called = "y 30 cx -26 hx -50 j 44 aL -166 0 34 fL -6 aR -166 0 -34 fR -6 lL -4 sL 14 lR 6 sR 24 ws 1 wf 40 ww -10 wa 5 tx 36 ";
		key(k, 8, 'o', "y -4 cx 36 hx 24 j 0 aL -20 0 20 fL -60 aR -20 0 -20 fR -60 lL -40 sL 70 lR -30 sR 66 ws 0.5 wf 10 wa 0 tx 40");
		key(k, EnderRules.PILLAR_FIRST, 'b', called);
		key(k, EnderRules.PILLAR_FIRST + EnderRules.PILLAR_EVERY * EnderRules.PILLAR_COUNT, 's', called);
		key(k, EnderRules.PILLAR_FIRST + EnderRules.PILLAR_EVERY * EnderRules.PILLAR_COUNT + 6, 'o', "y 4 cx 36 hx -20 j 40 aL -34 0 40 fL -8 aR -34 0 -40 fR -8 lL -20 sL 40 lR -10 sR 40 ws 1 wf -20 ww 10 wa 0 tx 0");
		key(k, EnderRules.length(BossActions.VOLLEY, true), 's', "");
		k = move(BossActions.DOMAIN);
		String crossed = "cx 30 hx 40 j 0 aL -64 0 -44 fL -84 aR -64 0 44 fR -84 lL -30 sL 60 lR -24 sR 56 ws 0.4 wf 10 ww 24 wc 1.8 wa 1 tx 50 ", opened = "cx -22 hx -40 j 36 aL -96 0 88 fL -10 aR -96 0 -88 fR -10 lL 4 sL 14 lR 12 sR 26 ws 1 wf 24 ww -6 wa 3 tx 34 ";
		key(k, 8, 'o', crossed);
		key(k, EnderRules.LAST_UP, 's', crossed);
		key(k, EnderRules.LAST_PILLARS + 6, 'b', opened);
		key(k, EnderRules.LAST_BLAST - 24, 's', opened);
		key(k, EnderRules.LAST_BLAST - 3, 's', crossed + "cx 44 wc 3.4");
		key(k, EnderRules.LAST_BLAST + 2, 'o', TERROR);
		key(k, EnderRules.LAST_BLAST + 14, 's', TERROR);
		key(k, EnderRules.LAST_END, 's', "");
		k = move(BossActions.ENRAGING);
		key(k, 8, 'o', "y -6 cx 46 hx 30 j 0 aL -110 0 -30 fL -100 aR -110 0 30 fR -100 lL -50 sL 90 lR -44 sR 86 ws 0.5 wf 0 ww 20 wc 2 wa 0 tx 50");
		key(k, EnderRules.ENRAGE_BURST - 3, 's', "y -8 cx 54 hx 34 j 0 aL -116 0 -34 fL -108 aR -116 0 34 fR -108 lL -56 sL 96 lR -50 sR 92 ws 0.46 wf 0 ww 24 wc 2.6 wa 0 tx 54");
		key(k, EnderRules.ENRAGE_BURST + 1, 'b', TERROR);
		key(k, 48, 's', TERROR);
		key(k, EnderRules.ENRAGE_END, 's', "");
		k = move(BossActions.STAGGERED);
		key(k, 4, 'o', "y 2 cx -34 cz 12 hx -40 j 44 aL -30 0 80 fL -10 aR -20 0 -80 fR -10 lL 10 sL 20 lR 24 sR 30 ws 0.9 wf 50 ww -50 wa 0 tx 40");
		key(k, 16, 's', "y -9 cx 52 cz -8 hx 34 j 18 aL -44 0 10 fL -6 aR -40 0 -6 fR -14 lL -60 sL 96 lR -30 sR 80 ws 0.5 wf -34 ww -10 wa 1 tx -8");
		key(k, 56, 's', "y -9 cx 48 cz -8 hx 32 j 22 aL -44 0 10 fL -6 aR -40 0 -6 fR -14 lL -60 sL 96 lR -30 sR 80 ws 0.5 wf -30 ww -10 wa 1 tx -8");
		key(k, EnderRules.STAGGER_END, 's', "");
		k = move(BossActions.RISING);
		String curled = "cx 40 hx 30 j 0 aL -166 0 20 fL -20 aR -120 0 -20 fR -70 lL 0 sL 10 lR 6 sR 14 ws 0.05 wf 0 ww 10 wa 0 tx -10 ";
		key(k, EnderRules.RISE_OUT, 's', curled);
		key(k, EnderRules.RISE_OUT + 10, 'o', "cx 36 hx 20 j 4 aL -76 0 40 fL -10 aR -140 0 -30 fR -40 lL 0 sL 10 lR 6 sR 14 ws 0.05 wf 0 ww 10 wa 0 tx -10");
		key(k, EnderRules.RISE_OUT + 26, 's', "y 4 cx 34 hx 34 j 0 aL -40 0 -16 fL -60 aR -40 0 16 fR -60 lL -30 sL 60 lR -20 sR 50 ws 0.3 wf 10 ww 24 wc 1.6 wa 0 tx 30");
		key(k, EnderRules.RISE_OPEN + 2, 'b', TERROR);
		key(k, EnderRules.RISE_OPEN + 16, 's', TERROR);
		key(k, EnderRules.RISE_END, 's', "");
		key(DYING, 0, 's', "");
		key(DYING, 5, 'o', "y 6 cx -36 cz 10 hx -44 j 50 aL -30 0 84 fL -10 aR -20 0 -84 fR -10 ws 1 wf 40 ww -40 wa 0 tx 40");
		key(DYING, 26, 's', "y -6 cx 46 cz -8 hx 30 j 20 aL -100 0 -20 fL -80 aR -60 0 -6 fR -20 lL -50 sL 90 lR -30 sR 80 ws 0.7 wf -10 ww -20 wa 2 tx -8");
		key(DYING, 66, 's', "y -4 cx 40 hx 20 j 30 aL -110 0 -24 fL -90 aR -100 0 20 fR -90 lL -46 sL 86 lR -34 sR 80 ws 0.6 wf 0 ww -10 wa 3 tx 0");
		key(DYING, 84, 'b', "y 16 cx -34 hx -50 j 54 aL -20 0 86 fL -10 aR -20 0 -86 fR -10 lL 10 sL 20 lR 20 sR 30 ws 1 wf 20 ww -10 wa 1 tx 30");
		key(DYING, 200, 's', "y 26 cx -40 hx -56 j 56 aL -10 0 90 fL -6 aR -10 0 -90 fR -6 lL 14 sL 20 lR 24 sR 30 ws 1 wf 26 ww -10 wa 1 tx 40");
	}

	/** When he comes down after the rush, and gets his claws out of the ground again. */
	private static final String STUCK = "y -10 cx 62 hx -44 j 12 aL -36 0 14 fL 0 aR -36 0 -14 fR 0 lL -66 sL 100 lR -40 sR 90 ws 0.8 wf 30 ww -46 wa 0 tx -14 ", PULL = "y -10 cx 54 cz 10 hx -36 j 26 aL -40 0 16 fL -4 aR -30 0 -14 fR -2 lL -60 sL 96 lR -44 sR 92 ws 0.9 wf 42 ww -40 wa 0 tx -10 ";

	private EnderPose(){}

	/** What is not said is as at rest; what is said twice counts as said last. */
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

	static float[] of(BossActions action, double tick, boolean enraged){
		if (action == BossActions.CHARGE && tick >= EnderRules.stuck(enraged)){
			double since = tick - EnderRules.stuck(enraged), end = EnderRules.RUSH_STUCK;
			float[] in = parse(STUCK), pull = parse(PULL);
			if (since > end - 8) return mix(in, parse(""), GuardianShapes.smooth((since - end + 8) / 8));
			return mix(in, pull, since < 8 ? 0 : 0.5D - 0.5D * Math.cos((since - 8) * 0.7D));
		}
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

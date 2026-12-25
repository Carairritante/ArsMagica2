package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.life.LifeRules;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** How the Life Guardian holds itself, by key poses: how far its petals are open, how its fingers hold them, and its wings. */
final class LifePose {
	/**
	 * Y in 1/16 of a block. OPEN: degrees each petal leans out. GRIP: the same of the fingers, negative when they close.
	 * SPREAD: 0 the wings are folded, 1 spread. LIFT: degrees they are raised. SWEEP: degrees they are bent back,
	 * negative when they close in front. EYE: 0 shut.
	 */
	static final int Y = 0, PITCH = 1, OPEN = 2, GRIP = 3, SPREAD = 4, LIFT = 5, SWEEP = 6, EYE = 7, SIZE = 8;
	private static final double[] REST = {0, 0, 17, 9, 0.72D, 2, 26, 1};
	private static final double[] SHUT = {0, 0, 0, -13, 0, -10, 40, 0};

	private static final class Key {
		final double at;
		final char ease;
		final float[] pose = new float[SIZE];

		Key(double at, char ease, double... pose){
			this.at = at;
			this.ease = ease;
			for (int i = 0; i < SIZE; i++) this.pose[i] = (float)pose[i];
		}
	}

	private static final Map<BossActions, List<Key>> MOVES = new EnumMap<BossActions, List<Key>>(BossActions.class);
	private static final List<Key> DYING = new ArrayList<Key>();

	/** Eases: s smooth, o fast then slow, i slow then fast, b too far and back. */
	private static List<Key> move(BossActions action){
		List<Key> keys = new ArrayList<Key>();
		keys.add(new Key(0, 's', REST));
		MOVES.put(action, keys);
		return keys;
	}

	static {
		List<Key> k = new ArrayList<Key>();
		MOVES.put(BossActions.RISING, k);
		k.add(new Key(0, 's', 150, 0, 0, -13, 0, -10, 40, 0));
		k.add(new Key(20, 's', 150, 0, 0, -13, 0, -10, 40, 0));
		k.add(new Key(78, 's', SHUT));
		// two beats before it opens
		k.add(new Key(82, 'o', 0, 0, 7, -5, 0, -10, 40, 0));
		k.add(new Key(87, 's', SHUT));
		k.add(new Key(91, 'o', 0, 0, 9, -3, 0, -10, 40, 0));
		k.add(new Key(97, 's', -3, 0, 0, -15, 0, -10, 40, 0));
		k.add(new Key(LifeRules.RISE_OPEN + 7, 'b', 14, -8, 62, 40, 1, 30, 10, 1));
		k.add(new Key(LifeRules.RISE_OPEN + 14, 's', 14, -8, 58, 36, 1, 26, 10, 1));
		k.add(new Key(LifeRules.RISE_END, 's', REST));

		k = move(BossActions.ENRAGING);
		k.add(new Key(14, 's', 12, 0, 0, -14, 0, -10, 45, 0));
		k.add(new Key(LifeRules.ENRAGE_BURST - 2, 's', 18, 0, 0, -15, 0, -10, 45, 0));
		k.add(new Key(LifeRules.ENRAGE_BURST + 5, 'b', 22, -10, 72, 46, 1, 34, 6, 1));
		k.add(new Key(LifeRules.ENRAGE_BURST + 13, 's', 20, -8, 66, 42, 1, 28, 8, 1));
		k.add(new Key(LifeRules.ENRAGE_END, 's', REST));

		k = move(BossActions.CLONE);
		k.add(new Key(14, 's', -4, 8, 3, -8, 0.25D, -25, 10, 1));
		k.add(new Key(20, 's', -5, 9, 2, -9, 0.2D, -28, 5, 1));
		k.add(new Key(LifeRules.SUMMON_AT + 4, 'b', 12, -8, 60, 36, 1, 30, 14, 1));
		k.add(new Key(LifeRules.SUMMON_END, 's', REST));

		k = move(BossActions.VOLLEY);
		k.add(new Key(LifeRules.SEED_FIRST - 3, 's', 8, -14, 46, 28, 0.95D, 14, 20, 1));
		k.add(new Key(LifeRules.SEED_FIRST + 30, 's', 9, -12, 50, 30, 1, 18, 18, 1));
		k.add(new Key(LifeRules.SEED_FIRST + 44, 's', REST));

		k = move(BossActions.SMASH);
		for (int i = 0; i < LifeRules.beats(true); i++){
			k.add(new Key(LifeRules.beat(i) - 2, 's', 3, 0, 2, -10, 0.8D, -6, 24, 1));
			k.add(new Key(LifeRules.beat(i) + 3, 'o', 6, 0, 44, 24, 1, 16, 18, 1));
		}
		k.add(new Key(LifeRules.beat(LifeRules.beats(true) - 1) + 16, 's', REST));

		k = move(BossActions.SHIELD_BASH);
		k.add(new Key(LifeRules.CLAP_AT - 4, 's', 4, -10, 6, -4, 1, 14, 62, 1));
		k.add(new Key(LifeRules.CLAP_AT + 1, 'i', 2, 12, 10, 0, 1, 0, -72, 1));
		k.add(new Key(LifeRules.CLAP_AT + 7, 's', 2, 8, 12, 2, 1, 0, -64, 1));
		k.add(new Key(LifeRules.CLAP_END, 's', REST));

		k = move(BossActions.LONG_CASTING);
		k.add(new Key(LifeRules.RENEW_FROM - 2, 's', -6, 0, 82, 54, 0.95D, 20, 16, 1));
		k.add(new Key(LifeRules.RENEW_TO, 's', -4, 0, 86, 58, 1, 26, 16, 1));
		k.add(new Key(LifeRules.RENEW_END, 's', REST));

		k = move(BossActions.BEAM);
		k.add(new Key(LifeRules.TIE_AT - 3, 's', 3, -10, 6, -6, 0.6D, 0, 40, 1));
		k.add(new Key(LifeRules.TIE_AT + 2, 'o', 5, 12, 40, 26, 0.9D, 10, 30, 1));
		k.add(new Key(LifeRules.TIE_TO, 's', 5, 9, 42, 26, 0.9D, 12, 30, 1));
		k.add(new Key(LifeRules.TIE_END, 's', REST));

		k = move(BossActions.JUDGEMENT);
		k.add(new Key(LifeRules.FEATHER_FIRST - 8, 's', 30, -14, 40, 24, 1, 40, 4, 1));
		k.add(new Key(LifeRules.length(BossActions.JUDGEMENT, true) - 18, 's', 34, -12, 54, 34, 1, 44, 4, 1));
		k.add(new Key(LifeRules.length(BossActions.JUDGEMENT, true), 's', REST));

		k = move(BossActions.STAGGERED);
		k.add(new Key(5, 'o', -12, 20, 78, 50, 0.3D, -34, 30, 0.3D));
		k.add(new Key(LifeRules.STAGGER_END - 14, 's', -14, 24, 84, 56, 0.2D, -42, 30, 0.35D));
		k.add(new Key(LifeRules.STAGGER_END, 's', REST));

		DYING.add(new Key(0, 's', REST));
		DYING.add(new Key(5, 'o', 6, -14, 70, 44, 0.9D, 24, 10, 0.6D));
		DYING.add(new Key(30, 's', 10, -4, 40, 24, 0.5D, -6, 24, 0.2D));
		DYING.add(new Key(LifeRules.DIE_FALL, 'i', -14, 0, 8, 0, 0.1D, -40, 40, 0));
		DYING.add(new Key(LifeRules.DIE_FALL + 14, 's', -16, 0, 0, -13, 0, -46, 45, 0));
	}

	private LifePose(){}

	static float[] of(BossActions action, double tick){
		List<Key> keys = MOVES.get(action);
		if (keys == null) return new Key(0, 's', REST).pose;
		return at(keys, tick);
	}

	static float[] dying(double tick){
		return at(DYING, tick);
	}

	private static float[] at(List<Key> keys, double tick){
		if (tick <= keys.get(0).at) return keys.get(0).pose.clone();
		for (int i = 1; i < keys.size(); i++){
			Key b = keys.get(i);
			if (tick > b.at) continue;
			Key a = keys.get(i - 1);
			double t = (tick - a.at) / (b.at - a.at);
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

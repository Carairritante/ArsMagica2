package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.earth.EarthRules;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * How the Earth Guardian holds itself, drawn by key poses the way animation is: a few strong poses, held for a moment,
 * and fast changes between them. Angles in degrees; a raised arm is negative, leaning forward is positive.
 */
final class EarthPose {
	static final int Y = 0, PITCH = 1, CX = 2, CY = 3, CZ = 4, HX = 5, HY = 6, AL = 7, AR = 10, FL = 13, FR = 14, SIZE = 15;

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
	private static final String ROAR = "y 12 cx -26 a 20 0 74 f -50 hx -32";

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
		key(k, 6, 'o', "cy 42 cx -4 aL 42 0 26 fL -85 aR -34 0 -12 fR -60");
		key(k, 9, 'i', "cy -46 cx 16 aL -96 0 -12 fL -4 aR 20 0 -26 fR -70 y -3");
		key(k, 12, 's', "cy -52 cx 18 aL -92 0 -16 fL -4 aR 30 0 -28 fR -80 y -3");
		key(k, 17, 'o', "cy -58 cx -2 aR 46 0 -26 fR -85 aL -34 0 12 fL -50");
		key(k, 20, 'i', "cy 46 cx 18 aR -96 0 12 fR -4 aL 26 0 26 fL -70 y -4");
		key(k, 24, 's', "cy 52 cx 20 aR -92 0 16 fR -4 aL 30 0 28 fL -75 y -4");
		key(k, EarthRules.PUNCH_END, 's', "");
		k = move(BossActions.SMASH);
		key(k, 11, 'o', "y 6 cx -20 a -172 0 14 f -24 hx -14");
		key(k, 13, 's', "y 7 cx -24 a -176 0 14 f -28 hx -16");
		key(k, 16, 'i', "y -8 cx 46 a -62 0 -4 f -4 hx -24");
		key(k, 28, 's', "y -8 cx 44 a -60 0 -4 f -4 hx -20");
		key(k, EarthRules.SMASH_END, 's', "");
		k = move(BossActions.THROWING_ROCK);
		key(k, 7, 'o', "y -8 cx 42 a -48 0 -8 f -18 hx -20");
		key(k, 14, 's', "y 4 cx -16 a -168 0 -4 f -16 hx -8");
		key(k, 17, 's', "y 4 cx -26 a -178 0 -4 f -26 hx -4");
		key(k, 20, 'i', "y -2 cx 32 a -84 0 -2 f -4 hx -16");
		key(k, 26, 's', "y -2 cx 36 a -70 0 0 f -6 hx -16");
		key(k, EarthRules.ROCK_END, 's', "");
		k = move(BossActions.LEAPING);
		key(k, 9, 'o', "y -14 cx 36 a 52 0 26 f -50 hx -30");
		key(k, 11, 's', "y -15 cx 38 a 56 0 26 f -52 hx -32");
		key(k, 14, 'o', "y 4 cx -18 a 34 0 12 f -10 hx -10");
		key(k, 26, 's', "cx -34 cy -30 aR -196 0 -16 fR -78 aL -64 0 12 fL -50 hx 14");
		key(k, EarthRules.LEAP_FALL, 's', "cx -42 cy -38 aR -212 0 -18 fR -88 aL -70 0 10 fL -40 hx 24");
		key(k, EarthRules.LEAP_LAND - 1, 'o', "rp 24 cx 34 cy 26 aR -112 0 6 fR -4 aL 44 0 30 fL -40 hx -14");
		key(k, EarthRules.LEAP_LAND, 'i', "y -12 cx 50 cy 22 aR -66 0 4 fR -2 aL 40 0 40 fL -30 hx -20");
		key(k, 51, 's', "y -12 cx 48 cy 20 aR -64 0 4 fR -2 aL 36 0 38 fL -30 hx -18");
		key(k, EarthRules.LEAP_END, 's', "");
		k = move(BossActions.FISSURE);
		key(k, 10, 'o', "y 5 cx -16 cy 26 aR -178 0 -10 fR -34 aL -26 0 22 fL -40 hx -4");
		key(k, 13, 's', "y 6 cx -22 cy 32 aR -186 0 -12 fR -42 aL -28 0 24 fL -44 hx -4");
		key(k, EarthRules.FISSURE_HIT, 'i', "y -9 cx 46 cy -18 aR -62 0 4 fR -2 aL 34 0 34 fL -40 hx -30");
		key(k, 32, 's', "y -9 cx 44 cy -18 aR -60 0 4 fR -2 aL 32 0 32 fL -40 hx -30");
		key(k, EarthRules.FISSURE_END, 's', "");
		k = move(BossActions.ROCK_RAIN);
		key(k, 13, 'o', "y -6 cx 30 a -34 0 26 f -58 hx 6");
		key(k, 26, 'b', "y 12 cx -16 a -118 0 58 f -30 hx -18");
		for (int i = 0; i < EarthRules.RAIN_COUNT; i++){
			int at = EarthRules.RAIN_FIRST + i * EarthRules.RAIN_EVERY;
			String side = i % 2 == 0 ? "cy -16 aL -96 0 30 fL -8 aR -122 0 -60 fR -34" : "cy 16 aR -96 0 -30 fR -8 aL -122 0 60 fL -34";
			key(k, at, 'i', "y 12 cx -8 hx -14 " + side);
		}
		key(k, 90, 's', "y 12 cx -16 a -118 0 58 f -30 hx -18");
		key(k, EarthRules.RAIN_END, 's', "");
		k = move(BossActions.JUDGEMENT);
		key(k, 10, 'o', "y -10 cx 34 a -30 0 24 f -60 hx 10");
		key(k, 22, 'b', "y 16 cx -14 a -172 0 22 f -12 hx -22");
		key(k, 82, 's', "y 24 cx -20 a -174 0 20 f -16 hx -24");
		key(k, 88, 's', "y 24 cx -36 a -186 0 18 f -30 hx -14");
		key(k, EarthRules.JUDGE_THROW, 'i', "y 6 cx 46 a -78 0 4 f -4 hx -20");
		key(k, 110, 's', "y 0 cx 44 a -70 0 6 f -6 hx -20");
		key(k, EarthRules.JUDGE_END, 's', "");
		k = move(BossActions.ENRAGING);
		key(k, 10, 'o', "y -12 cx 44 a -52 0 -22 f -98 hx 18");
		key(k, 32, 's', "y -15 cx 54 a -58 0 -24 f -108 hx 24");
		key(k, EarthRules.ENRAGE_BURST, 'b', ROAR);
		key(k, 50, 's', ROAR);
		key(k, EarthRules.ENRAGE_END, 's', "");
		k = move(BossActions.STAGGERED);
		key(k, 5, 'o', "cx -30 cz 8 a -24 0 62 f -30 hx -26");
		key(k, 15, 's', "y -18 cx 38 cz -4 a -14 0 6 f -8 hx 28");
		key(k, 50, 's', "y -18 cx 36 cz -4 a -14 0 6 f -8 hx 26");
		key(k, EarthRules.STAGGER_END, 's', "");
		k = move(BossActions.RISING);
		key(k, 64, 's', "cx 12 hx 20");
		key(k, 77, 's', "y -10 cx 42 a -46 0 -18 f -90 hx 18");
		key(k, 80, 's', "y -12 cx 46 a -48 0 -20 f -96 hx 20");
		key(k, EarthRules.RISE_ROAR + 1, 'b', ROAR);
		key(k, 95, 's', ROAR);
		key(k, EarthRules.RISE_END, 's', "");
		k = move(BossActions.CASTING);
		key(k, 10, 'o', "cx -10 a -100 0 40 f -40 hx -10");
		key(k, 23, 's', "cx -10 a -100 0 40 f -40 hx -10");
		key(k, 200, 's', "");
		key(DYING, 0, 's', "");
		key(DYING, 4, 'o', "cx -32 cz 6 a -14 0 54 f -30 hx -30");
		key(DYING, 26, 's', "y -20 cx 34 a -26 0 8 f -10 hx 30");
		key(DYING, 38, 's', "y -20 cx 34 a -26 0 8 f -10 hx 30");
		key(DYING, 70, 's', "y 12 cx -20 a -16 0 68 f -18 hx -38");
		key(DYING, 200, 's', "y 20 cx -24 a -16 0 74 f -16 hx -42");
	}

	private EarthPose(){}

	static float[] parse(String text){
		float[] p = new float[SIZE];
		p[AL] = p[AR] = -8;
		p[AL + 2] = 9;
		p[AR + 2] = -9;
		p[FL] = p[FR] = -22;
		String[] w = text.trim().split("\\s+");
		for (int i = 0; i < w.length; i++){
			String name = w[i];
			if (name.isEmpty()) continue;
			if (name.equals("a") || name.equals("aL") || name.equals("aR")){
				float x = Float.parseFloat(w[++i]), y = Float.parseFloat(w[++i]), z = Float.parseFloat(w[++i]);
				// both arms at once: the right one is the mirror of the left one
				if (!name.equals("aR")) set(p, AL, x, y, z);
				if (name.equals("aR")) set(p, AR, x, y, z);
				if (name.equals("a")) set(p, AR, x, -y, -z);
				continue;
			}
			float v = Float.parseFloat(w[++i]);
			if (name.equals("y")) p[Y] = v;
			else if (name.equals("rp")) p[PITCH] = v;
			else if (name.equals("cx")) p[CX] = v;
			else if (name.equals("cy")) p[CY] = v;
			else if (name.equals("cz")) p[CZ] = v;
			else if (name.equals("hx")) p[HX] = v;
			else if (name.equals("fL")) p[FL] = v;
			else if (name.equals("fR")) p[FR] = v;
			else if (name.equals("f")) p[FL] = p[FR] = v;
			else throw new IllegalArgumentException(name);
		}
		return p;
	}

	private static void set(float[] p, int at, float x, float y, float z){
		p[at] = x;
		p[at + 1] = y;
		p[at + 2] = z;
	}

	/** The pose of a move at a tick. What has no poses of its own is the pose it rests in. */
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

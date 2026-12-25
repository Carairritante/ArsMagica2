package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.water.WaterRules;

/** How the Water Guardian holds itself at each moment of each move. Its hands are places, in blocks: its left is +x and ahead is +z. */
final class WaterPose {
	/** Height, lean ahead and turn of the head up or down in degrees, its two hands, how wide its hem and its hair fly, and how much of it is a puddle. */
	static final int Y = 0, LEAN = 1, HEAD = 2, L = 3, R = 6, FLARE = 9, HAIR = 10, MELT = 11, SIZE = 12;

	private WaterPose(){}

	private static float[] pose(double... v){
		float[] out = new float[SIZE];
		for (int i = 0; i < SIZE; i++) out[i] = (float)v[i];
		return out;
	}

	static float[] mix(float[] a, float[] b, double t){
		float k = (float)GuardianShapes.clamp(t);
		float[] out = new float[SIZE];
		for (int i = 0; i < SIZE; i++) out[i] = a[i] + (b[i] - a[i]) * k;
		return out;
	}

	static final float[] REST = pose(0.12, 3, 0, 0.92, 1.28, 0.34, -0.92, 1.28, 0.34, 0.15, 0.1, 0);
	private static final float[] CALM = pose(0.18, -4, -8, 1.05, 2.30, 0.10, -1.05, 2.30, 0.10, 0.4, 0.5, 0);
	private static final float[] AIM = pose(0.22, 6, 4, 0.75, 1.35, -0.30, -0.45, 2.10, 1.15, 0.35, 0.5, 0);
	private static final float[] BACK = pose(0.22, -8, 0, 0.80, 1.60, 0.70, -1.05, 2.55, -0.55, 0.3, 0.4, 0);
	private static final float[] HIGH = pose(0.25, -10, -10, 0.80, 1.40, 0.50, -0.75, 3.25, -0.40, 0.3, 0.4, 0);
	private static final float[] DOWN = pose(0.05, 22, 6, 0.95, 1.50, -0.50, -0.05, 0.75, 1.10, 0.7, 0.8, 0);
	private static final float[] WIDE = pose(0.05, 16, 4, 0.90, 1.70, -0.55, 0.70, 1.15, 1.10, 0.7, 0.8, 0);
	private static final float[] SIDE = pose(0.12, 4, 0, 0.60, 1.50, 0.80, -1.35, 1.35, -0.30, 0.4, 0.4, 0);
	private static final float[] OUT = pose(0.35, 0, 0, 1.45, 1.90, 0.00, -1.45, 1.90, 0.00, 1.2, 1.1, 0);
	private static final float[] CLASP = pose(0.10, 14, 14, 0.14, 1.70, 0.62, -0.14, 1.70, 0.62, 0.0, 0.0, 0);
	private static final float[] WRATH = pose(0.55, -12, -24, 1.15, 3.05, 0.25, -1.15, 3.05, 0.25, 1.0, 1.3, 0);
	private static final float[] SCOOP = pose(0.00, 26, 10, 0.75, 0.55, 0.85, -0.75, 0.55, 0.85, 0.2, 0.2, 0);
	private static final float[] LIFT = pose(0.40, -14, -14, 0.80, 3.10, 0.10, -0.80, 3.10, 0.10, 0.6, 0.7, 0);
	private static final float[] PUSH = pose(0.15, 20, 4, 0.55, 1.85, 1.30, -0.55, 1.85, 1.30, 0.8, 0.9, 0);
	private static final float[] SAG = pose(-0.10, 24, 34, 0.80, 0.62, 0.50, -0.80, 0.62, 0.50, 0.5, 0.0, 0.34);
	private static final float[] PUDDLE = pose(0, 0, 0, 0.60, 1.10, 0.20, -0.60, 1.10, 0.20, 1.2, 0.4, 1);

	/** What it holds in a move at a tick. */
	static float[] of(BossActions action, double tick){
		switch (action){
		case RISING: {
			double up = GuardianShapes.overshoot((tick - 46) / 32.0D);
			float[] p = mix(PUDDLE, CLASP, GuardianShapes.clamp((tick - 46) / 24.0D));
			p[MELT] = (float)(1 - up);
			return mix(mix(p, OUT, GuardianShapes.easeOut((tick - WaterRules.RISE_FORM + 2) / 5.0D)), REST, GuardianShapes.smooth((tick - 92) / 14.0D));
		}
		case ENRAGING:
			return mix(mix(mix(REST, CLASP, GuardianShapes.smooth(tick / 10.0D)), WRATH, GuardianShapes.easeOut((tick - WaterRules.ENRAGE_BURST + 1) / 4.0D)), REST, GuardianShapes.smooth((tick - 44) / 10.0D));
		case STAGGERED:
			return mix(mix(OUT, SAG, GuardianShapes.easeOut(tick / 9.0D)), REST, GuardianShapes.smooth((tick - WaterRules.STAGGER_END + 14) / 14.0D));
		case VOLLEY: {
			float[] p = mix(REST, BACK, GuardianShapes.smooth(tick / 9.0D));
			if (tick < WaterRules.NEEDLE_FIRST - 1) return p;
			// the hand flicks with every needle
			double beat = (tick - WaterRules.NEEDLE_FIRST + 1) % WaterRules.NEEDLE_EVERY / WaterRules.NEEDLE_EVERY;
			p = mix(p, AIM, GuardianShapes.easeOut((tick - WaterRules.NEEDLE_FIRST + 1) / 2.0D));
			p[R + 2] += (float)(0.28D * (1 - beat));
			p[R + 1] += (float)(0.14D * beat);
			return p;
		}
		case RUNE_CUT: {
			int i = (int)Math.max(0, Math.floor((tick - WaterRules.CUT_FIRST + 7) / WaterRules.CUT_EVERY));
			double since = tick - WaterRules.CUT_FIRST - i * WaterRules.CUT_EVERY;
			float[] from = WaterRules.upright(i) ? HIGH : SIDE, to = WaterRules.upright(i) ? DOWN : WIDE, before = i == 0 ? REST : WaterRules.upright(i - 1) ? DOWN : WIDE;
			return since < -1.5D ? mix(before, from, GuardianShapes.smooth((since + 7) / 4.5D)) : mix(from, to, GuardianShapes.easeOut((since + 1.5D) / 2.5D));
		}
		case VEIL: {
			if (tick < WaterRules.DIVE_GO) return mix(REST, PUDDLE, GuardianShapes.easeIn(tick / WaterRules.DIVE_GO));
			if (tick < WaterRules.DIVE_OUT - 2) return PUDDLE.clone();
			double k = (tick - WaterRules.DIVE_OUT + 2) / 6.0D;
			float[] p = mix(WRATH, REST, GuardianShapes.smooth((tick - WaterRules.DIVE_OUT - 5) / 8.0D));
			p[Y] += (float)(1.5D * Math.sin(Math.PI * GuardianShapes.clamp((tick - WaterRules.DIVE_OUT + 2) / 13.0D)));
			p[MELT] = (float)Math.max(0, 1 - GuardianShapes.overshoot(k));
			return p;
		}
		case SPINNING:
			return mix(mix(mix(REST, CLASP, GuardianShapes.smooth(tick / 8.0D)), OUT, GuardianShapes.easeOut((tick - WaterRules.SPIN_FROM + 4) / 8.0D)), REST, GuardianShapes.smooth((tick - WaterRules.SPIN_TO - 3) / 9.0D));
		case CLONE: {
			float[] p = mix(mix(REST, CLASP, GuardianShapes.smooth(tick / 8.0D)), OUT, GuardianShapes.easeOut((tick - WaterRules.CLONE_SPLIT) / 4.0D));
			// it pours into a puddle and stands up somewhere else
			p[MELT] = (float)(tick < WaterRules.CLONE_SPLIT ? GuardianShapes.easeIn((tick - 9) / 7.0D) : Math.max(0, 1 - GuardianShapes.overshoot((tick - WaterRules.CLONE_SPLIT - 2) / 7.0D)));
			return p;
		}
		case CASTING:
			return mix(mix(REST, WRATH, GuardianShapes.overshoot(tick / 10.0D)), REST, GuardianShapes.smooth((tick - WaterRules.CHAOS_TO) / 12.0D));
		case FISSURE: {
			double since = (tick - WaterRules.WAVE_FIRST) % WaterRules.WAVE_AGAIN;
			if (tick < WaterRules.WAVE_FIRST) return mix(REST, SCOOP, GuardianShapes.smooth(tick / WaterRules.WAVE_FIRST));
			boolean again = tick >= WaterRules.WAVE_FIRST + WaterRules.WAVE_AGAIN;
			if (tick > WaterRules.WAVE_FIRST + WaterRules.WAVE_AGAIN * 2 - 2) since = 99;
			// the second is scooped from where the arms ended the first
			return mix(mix(again ? mix(PUSH, SCOOP, GuardianShapes.smooth(since / 5.0D)) : SCOOP, LIFT, GuardianShapes.smooth(since / 15.0D)), PUSH, GuardianShapes.easeOut((since - 18) / 4.0D));
		}
		case DOMAIN:
			return mix(mix(mix(REST, SCOOP, GuardianShapes.smooth(tick / 7.0D)), WRATH, GuardianShapes.smooth((tick - 8) / 17.0D)), REST, GuardianShapes.smooth((tick - 36) / 10.0D));
		case BEAM: {
			float[] p = mix(mix(REST, CALM, GuardianShapes.smooth(tick / 8.0D)), PUSH, GuardianShapes.easeOut((tick - WaterRules.DRAGON_FLY + 2) / 5.0D));
			// it winds the water over its head
			double wind = GuardianShapes.clamp(tick / 8.0D) * (1 - GuardianShapes.clamp((tick - WaterRules.DRAGON_FLY + 4) / 3.0D)), a = tick * 0.42D;
			p[L] += (float)(0.5D * Math.cos(a) * wind);
			p[L + 1] += (float)(0.7D * wind);
			p[L + 2] += (float)(0.5D * Math.sin(a) * wind);
			p[R] -= (float)(0.5D * Math.cos(a) * wind);
			p[R + 1] += (float)(0.7D * wind);
			p[R + 2] -= (float)(0.5D * Math.sin(a) * wind);
			return mix(p, REST, GuardianShapes.smooth((tick - 48) / 12.0D));
		}
		default:
			return REST.clone();
		}
	}

	static float[] dying(double death){
		return mix(mix(OUT, SAG, GuardianShapes.easeOut(death / 14.0D)), CLASP, GuardianShapes.smooth((death - 30) / 20.0D));
	}

	/** How far around it has turned, in degrees: a whole number of turns when the move is over. */
	static double turn(BossActions action, double tick){
		if (action == BossActions.SPINNING){
			double k = GuardianShapes.clamp((tick - 8) / (WaterRules.SPIN_END - 8.0D));
			return 3600.0D * (k + Math.sin(2 * Math.PI * k - Math.PI) / (2 * Math.PI) * 0.6D);
		}
		if (action == BossActions.CASTING) return 1440.0D * GuardianShapes.smooth((tick - 8) / (WaterRules.CHAOS_END - 8.0D));
		return 0;
	}
}

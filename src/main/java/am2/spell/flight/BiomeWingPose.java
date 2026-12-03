package am2.spell.flight;

/**
 * Movement of the ice, nature, fire and air wings added on top of their models (ports of
 * {@code sobreposicoes} in Prototipos/AsasArcanas/previa_{gelo,natureza,fogo,ar}.py), with the same flight
 * states as the arcane wing (ArcaneWingPose): hover, climb, brake, dive, turn and lying. Plain arithmetic.
 */
public final class BiomeWingPose {
	/** Receives one bone: offsets in pixels, rotations in degrees (added), scales (multiplied). */
	public interface Sink {
		void bone(String bone, float dx, float dy, float dz, float rx, float ry, float rz, float sx, float sy, float sz);
	}

	/** Air rings: a turn every three beats. */
	static final double RING_TURN = 360.0D / (ArcaneWingPose.PERIOD * 3);
	/** Fire: how many times a second each flame changes drawing. */
	static final double FLAME_SWAPS = 11.0D;

	private BiomeWingPose() {}

	static WingShapes.Blade[] blades(WingKind kind){
		switch (kind){
			case ICE: return WingShapes.ICE_BLADES;
			case NATURE: return WingShapes.NATURE_BLADES;
			case FIRE: return WingShapes.FIRE_BLADES;
			case AIR: return WingShapes.AIR_BLADES;
			default: return null;
		}
	}

	private static void bone(Sink out, String name, int sign, double dz, double rz, double ry){
		out.bone(name, 0, 0, (float)dz, 0, (float)(ry * sign), (float)(rz * sign), 1, 1, 1);
	}

	/**
	 * @param t seconds since the wing appeared (flames and rings)
	 * @param p beat phase, radians (accumulated)
	 */
	public static void pose(WingKind kind, double t, double p, double glide, double fold, double force, ArcaneWingPose.State st, Sink out){
		// beat amplitudes (rz, ry) of the three arm bones and the phase lag of forearm and hand
		double a1, b1, a2, b2, a3, b3, o1, o2, lag, lag1, lag2, core;
		switch (kind){
			case ICE: a1 = 11; b1 = 6; a2 = 7; b2 = 5; a3 = 9; b3 = 6; o1 = 0.7; o2 = 1.4; lag = 1.2; lag1 = 1.7; lag2 = 2.4; core = 6; break;
			case NATURE: a1 = 12; b1 = 7; a2 = 9; b2 = 6; a3 = 11; b3 = 7; o1 = 0.75; o2 = 1.5; lag = 4.6; lag1 = 1.8; lag2 = 2.5; core = 5; break;
			case FIRE: a1 = 13; b1 = 7; a2 = 9; b2 = 6; a3 = 11; b3 = 7; o1 = 0.75; o2 = 1.5; lag = 3.4; lag1 = 1.7; lag2 = 2.4; core = 6; break;
			default: a1 = 15; b1 = 8; a2 = 10; b2 = 7; a3 = 13; b3 = 8; o1 = 0.8; o2 = 1.6; lag = 4.2; lag1 = 1.8; lag2 = 2.5; core = 0; break;
		}
		double g = glide, d = st.dive, b = st.brake, turn = st.turn;
		double r = Math.max(fold, 0.45D * d);
		double both = force * ArcaneWingPose.beatStrength(glide, fold, st);
		if (core != 0) out.bone("nucleo", 0, 0, 0, 0, 0, (float)(core * Math.sin(p / 2)), 1, 1, 1);
		if (kind == WingKind.AIR){
			out.bone("anel_0", 0, 0, 0, 0, 0, (float)((t * RING_TURN) % 360.0D), 1, 1, 1);
			out.bone("anel_1", 0, 0, 0, 0, 0, (float)((-2.0D * t * RING_TURN) % 360.0D), 1, 1, 1);
		}
		WingShapes.Blade[] blades = blades(kind);
		for (int side = 0; side < 2; side++){
			int sign = side == 0 ? 1 : -1;
			String s = side == 0 ? "d" : "e";
			// flying sideways: this wing leads (towards that side) or pushes (away from it)
			double leads = Math.max(0, st.side * sign), pushes = Math.max(0, -st.side * sign);
			double beat = both * (1 + 0.50D * pushes - 0.45D * leads);
			// Rowing: the wing half folds at the wrist on the way up and reaches out on the way down.
			double stroke = st.rowing * Math.min(1.4D, beat), rise = ArcaneWingPose.rise(p - 0.4D);
			double up = stroke * Math.max(0, rise), down = stroke * Math.max(0, -rise);
			double gather = Math.min(1.0D, up + st.gather);
			bone(out, "asa_" + s, sign, 0,
					a1 * ArcaneWingPose.wave(p) * beat - 9.0D * g + 20.0D * r + 1.0D * Math.sin(p) * r + 18.0D * b - 12.0D * turn * sign + 15.0D * st.lying + 6.0D * st.back
							+ 14.0D * pushes - 12.0D * leads + st.kickArm,
					b1 * Math.cos(p) * beat - 30.0D * g - 16.0D * r + 38.0D * b - 42.0D * d + 30.0D * st.back - 14.0D * leads);
			bone(out, "antebraco_" + s, sign, 0.6D * r,
					a2 * ArcaneWingPose.wave(p - o1) * beat - 6.0D * g - 94.0D * r + 10.0D * b - 6.0D * turn * sign - 24.0D * leads
							+ st.kickFore - 5.0D * up,
					b2 * Math.cos(p - o1) * beat - 15.0D * g - 6.0D * r + 22.0D * b - 24.0D * d + 18.0D * st.back - 12.0D * gather + 3.0D * down);
			bone(out, "mao_" + s, sign, 0.5D * r,
					a3 * ArcaneWingPose.wave(p - o2) * beat - 8.0D * g - 34.0D * r - 10.0D * leads + st.kickHand - 18.0D * up,
					b3 * Math.cos(p - o2) * beat - 12.0D * g + 18.0D * b - 16.0D * d + 12.0D * st.back - 30.0D * gather + 8.0D * down);
			for (int k = 0; k < blades.length; k++){
				WingShapes.Blade bl = blades[k];
				String key = s + "_" + bl.name;
				double order = bl.order;
				double rz = lag * Math.sin(p - lag1 - lag2 * order) * beat
						+ (62.0D - bl.angle * 0.45D) * Math.max(g, 0.6D * d) * (0.35D + 0.65D * order) * 0.5D
						+ (bl.seg == 0 ? -16.0D : bl.seg == 1 ? 78.0D - bl.angle * 0.55D : 122.0D - bl.angle) * r
						+ 25.0D * order * b
						+ (62.0D - bl.angle * 0.45D) * 0.32D * gather * (0.35D + 0.65D * order);
				double rx = 0;
				if (kind == WingKind.NATURE){
					// soft leaves: they quiver, more in fast flight
					rz += (1.6D + 2.6D * g) * Math.sin(p * (g > 0.5D ? 4 : 2) + k * 1.7D);
					rx = 2.5D * Math.sin(p * 2 + k * 2.3D) * (0.3D + 0.7D * force);
				}
				out.bone("lamina_" + key, 0, 0, 0, (float)rx, 0, (float)(rz * sign), 1, 1, 1);
				if (kind == WingKind.FIRE){
					// one of the three drawings of each flame at a time; the flame stretches and sways
					int frame = (int)(t * FLAME_SWAPS + k * 1.37D + (sign > 0 ? 1.1D : 0)) % WingShapes.FIRE_FRAMES;
					for (int q = 0; q < WingShapes.FIRE_FRAMES; q++){
						float on = q == frame ? 1 : 0;
						out.bone("fogo_" + key + "_" + q, 0, 0, 0, 0, 0, 0, on, on, on);
					}
					double high = 1.0D + 0.11D * Math.sin(t * 13.0D + k * 2.1D) + 0.42D * g - 0.24D * r;
					double wide = 1.0D + 0.06D * Math.sin(t * 9.0D + k) - 0.14D * r;
					out.bone("chama_" + key, 0, 0, 0, (float)(-16.0D * g), 0, (float)(4.5D * Math.sin(t * 7.3D + k * 1.9D) * (1 - g)),
							(float)wide, (float)high, (float)wide);
				}
				if (kind == WingKind.AIR){
					double loose = (1 - 0.8D * r) * ("c".equals(bl.type) ? 0.35D : 1.0D);
					out.bone("pluma_" + key, 0, (float)(0.42D * Math.sin(p + k * 1.3D) * loose), (float)(0.34D * Math.sin(p * 2 + k * 0.9D) * loose),
							0, 0, (float)(2.4D * Math.sin(p * 2 + k * 2.1D) * loose * (1 + g)), 1, 1, 1);
				}
			}
			int[] extras = kind == WingKind.ICE ? WingShapes.ICE_CROWN_SEGS : kind == WingKind.NATURE ? WingShapes.NATURE_BUD_SEGS
					: kind == WingKind.FIRE ? WingShapes.FIRE_HORN_SEGS : WingShapes.AIR_SPIRAL_SEGS;
			String extra = kind == WingKind.ICE ? "coroa_" : kind == WingKind.NATURE ? "broto_" : kind == WingKind.FIRE ? "chifre_" : "espiral_";
			for (int k = 0; k < extras.length; k++){
				double folded = (extras[k] == 0 ? -20.0D : extras[k] == 1 ? 70.0D : 100.0D) * r;
				double rz;
				if (kind == WingKind.AIR) rz = 14.0D * Math.sin(p + k * 2.0D) + folded;
				else rz = folded - 10.0D * g + (kind == WingKind.NATURE ? 3.5D * Math.sin(p * 2 + k * 2.0D) : 0);
				out.bone(extra + s + k, 0, 0, 0, 0, 0, (float)(rz * sign), 1, 1, 1);
			}
		}
	}
}

package am2.spell.flight;

/**
 * The wings of AM2 Flight, chosen by the biome when Flight is turned on (WingBiomes). The id goes in the
 * WING_STATE packet, with the ground block for the earth wing.
 */
public enum WingKind {
	ARCANE(0, "arcana", 1.75D, 1.45D, WingBones.ARCANE_LIT, WingBones.ARCANE_GLASS),
	FIRE(1, "fogo", 1.90D, 1.80D, WingBones.FIRE_LIT, WingBones.FIRE_GLASS),
	ICE(2, "gelo", 1.85D, 1.55D, WingBones.ICE_LIT, WingBones.ICE_GLASS),
	NATURE(3, "natureza", 1.95D, 1.95D, WingBones.NATURE_LIT, WingBones.NATURE_GLASS),
	AIR(4, "ar", 1.85D, 1.60D, WingBones.AIR_LIT, WingBones.AIR_GLASS),
	/** Blocks of the ground, drawn by code ({@link EarthWing}): no model. */
	EARTH(5, "terra", 2.0D, 1.3D, new String[0], new String[0]);

	public final byte id;
	/** Name of the model (models/wings/NAME.bbmodel) and of the config. */
	public final String file;
	/** Seconds of the {@code surgir} and {@code sumir} animations. */
	public final double grow, vanish;
	final String[] lit, glass;

	WingKind(int id, String file, double grow, double vanish, String[] lit, String[] glass){
		this.id = (byte)id;
		this.file = file;
		this.grow = grow;
		this.vanish = vanish;
		this.lit = lit;
		this.glass = glass;
	}

	public static WingKind byId(int id){
		for (WingKind k : values()) if (k.id == id) return k;
		return ARCANE;
	}

	public static WingKind byName(String name){
		for (WingKind k : values()) if (k.file.equalsIgnoreCase(name) || k.name().equalsIgnoreCase(name)) return k;
		return null;
	}

	/** Animation clip and time to draw when nothing plays: the nature wing rests on the end of {@code surgir}. */
	String restClip(){
		return this == NATURE ? "surgir" : null;
	}

	double restTime(){
		return this == NATURE ? WingShapes.NATURE_GROWN : 0;
	}

	/**
	 * How strongly the wing beats (force) and how present the magic is, while growing or vanishing
	 * ({@code controles} of each preview). {force, presence}.
	 */
	double[] controls(String anim, double time){
		if (this == ARCANE) return new double[]{ArcaneWingPose.force(anim, time), ArcaneWingMagic.presence(anim, time)};
		if (this == EARTH){
			if ("surgir".equals(anim))
				return new double[]{ArcaneWingPose.smooth((time - 1.4D) / 0.6D), ArcaneWingPose.smooth(time / 1.6D)};
			if ("sumir".equals(anim))
				return new double[]{1 - ArcaneWingPose.smooth(time / 0.4D), 1 - ArcaneWingPose.smooth(time / 1.2D)};
			return new double[]{1, 1};
		}
		double[] grow, vanish;
		switch (this){
			case ICE: grow = new double[]{1.25, 0.6, 0.35, 1.2}; vanish = new double[]{0.3, 0.4, 0.9}; break;
			case NATURE: grow = new double[]{1.35, 0.6, 0.25, 1.4}; vanish = new double[]{0.35, 0.3, 1.4}; break;
			case FIRE: grow = new double[]{1.25, 0.6, 0.45, 1.1}; vanish = new double[]{0.3, 0.45, 1.1}; break;
			default: grow = new double[]{1.25, 0.55, 0.3, 1.2}; vanish = new double[]{0.3, 0.35, 1.05}; break;
		}
		if ("surgir".equals(anim))
			return new double[]{ArcaneWingPose.smooth((time - grow[0]) / grow[1]), ArcaneWingPose.smooth((time - grow[2]) / grow[3])};
		if ("sumir".equals(anim))
			return new double[]{1 - ArcaneWingPose.smooth(time / vanish[0]), 1 - ArcaneWingPose.smooth((time - vanish[1]) / vanish[2])};
		return new double[]{1, 1};
	}
}

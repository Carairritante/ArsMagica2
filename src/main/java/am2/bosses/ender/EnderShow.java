package am2.bosses.ender;

/** What the server tells everyone near to show of the Ender Guardian, sent through EarthShow.send. The kinds 100 to 127 are his. */
public final class EnderShow {
	public static final int FIRST = 100, LAST = 127;
	/** x, y, z */
	public static final int RISE = 100, NAME = 101, ENRAGE = 102, ENRAGED = 103, DEATH = 104, HOLE = 111, HOLE_BREAK = 112, ROAR = 113, COCOON = 114, COCOON_BREAK = 115, STAGGER = 124;
	/** from x, y, z, to x, y, z, ticks until he comes out */
	public static final int STEP = 105;
	/** x, y, z, direction x, z */
	public static final int CLAW = 106;
	/** from x, y, z, to x, y, z, ticks, number of the feather */
	public static final int CRESCENT = 107;
	/** from x, y, z, to x, y, z, ticks */
	public static final int PEARL = 109;
	/** x, y, z: a crescent (0) or a pearl (1) ended there */
	public static final int ENDED = 108;
	/** from x, y, z, to x, y, z: someone was thrown through the void */
	public static final int THROWN = 110;
	/** from x, y, z, to x, y, z, ticks until he passes, ticks he takes */
	public static final int LANE = 116;
	/** x, y, z, radius, ticks until they close */
	public static final int HANDS = 118;
	/** x, y, z of the eye, ticks until it looks */
	public static final int EYE = 119;
	/** x, y, z of the eye, 1 when someone met it */
	public static final int GAZE = 120;
	/** x, y, z: a mirror broke it */
	public static final int EYE_BREAK = 121;
	/** x, y, z, id of the element he knows now, how many times it was swallowed (0: he has just learnt it) */
	public static final int MEMORY = 122;
	/** x, y, z, the move whose name is called */
	public static final int CALL = 123;
	/** x, y, z: what the cocoon held in goes out */
	public static final int BURST = 125;

	/** x, y, z, which of the kinds below, and what it needs */
	public static final int MORE = 126;
	/** direction x, z of three gashes, ticks until they open */
	public static final int GASHES = 1;
	/** ticks until it lands, ticks it stands */
	public static final int PILLAR = 2;
	/** the End of All begins; it was broken; it came */
	public static final int ALL = 3, LAST_BREAK = 4, LAST_BLAST = 5;
	/** his last phase: he gathers, and then he is it */
	public static final int UNBINDING = 6, UNBOUND = 7;
	/** Of his boots (EnderBoots), the id is of who wears them: to x, y, z, yaw, upside down, doubled */
	public static final int BOOTS_STEP = 20;
	/** a blow went through: yaw, upside down */
	public static final int BOOTS_VOID = 21;
	/** landed: power 0..1, reach, upside down */
	public static final int BOOTS_FALL = 22;
	/** up and down changed places: upside down now */
	public static final int BOOTS_FLIP = 23;

	private EnderShow(){}
}

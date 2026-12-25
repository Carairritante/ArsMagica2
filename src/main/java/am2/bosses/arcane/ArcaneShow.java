package am2.bosses.arcane;

/** What the server tells everyone near to show of the Arcane Guardian, sent through EarthShow.send. The first 40 kinds are the Earth Guardian's. */
public final class ArcaneShow {
	public static final int FIRST = 40;
	/** x, y, z */
	public static final int RISE = 40, NAME = 41, ENRAGE = 42, ENRAGED = 43, DEATH = 44, MIRROR_POP = 53, MIRROR_FOUND = 54, DOMAIN_BREAK = 56, BEAM_BREAK = 60;
	/** x, y, z, how many */
	public static final int PORTALS = 45;
	/** from x, y, z, to x, y, z, ticks */
	public static final int LANCE = 46;
	/** x, y, z: a lance ended there */
	public static final int LANCE_END = 47;
	/** x, y, z, direction x, z, ticks until it cuts, number of the cut */
	public static final int CUT = 48;
	/** x, y, z */
	public static final int COUNTER = 49;
	/** x, y, z of who cast the spell that he swallowed */
	public static final int COUNTERED = 50;
	/** x, y, z: a blade went through the seal of his counterspell */
	public static final int COUNTER_BROKEN = 51;
	/** from x, y, z, to x, y, z */
	public static final int VEIL = 52;
	/** x, y, z, radius, ticks */
	public static final int DOMAIN = 55;
	/** x, y, z, radius, ticks until it strikes */
	public static final int STRIKE = 57;
	/** x, y, z */
	public static final int BEAM = 58;
	/** origin x, y, z, direction x, y, z, length, 1 while it burns */
	public static final int BEAM_AT = 59;
	/** x, y, z, id of its element, what is left of it: struck, broken (0) or raised (more than before) */
	public static final int WARD = 61;
	/** x, y, z, id of the element: it drank a spell */
	public static final int DRANK = 62;
	/** A move with a name to call: which one */
	public static final int CALL = 63;

	private ArcaneShow(){}
}

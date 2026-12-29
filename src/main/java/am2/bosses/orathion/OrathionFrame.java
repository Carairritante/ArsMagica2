package am2.bosses.orathion;

/**
 * How Orathion looks at one instant. Every weight goes from 0 to 1, they mix freely, and all of
 * them at 0 is the boss at rest. Shared by the entity, the cinematics and the server's anchors.
 */
public class OrathionFrame {
	/** Optional visual layer. Null for authoritative anchors and unmodified poses. */
	public OrathionActing acting;
	/** Front right arm stretched out, hand open to grab. */
	public float reach;
	/** All arms raised, pulling the planet with mana. */
	public float pull;
	/** The universe inside the mantle, his eyes and the ring go out. */
	public float drain;
	/** Exhausted: head and arms hang. */
	public float slump;
	/** Cracks open, then he comes apart in light; 1 is gone. */
	public float death;
	/** Front hands pushed forward, back ones wide open. */
	public float cast;
	/** The front left hand points ahead. */
	public float point;
	/** The hand that holds all magic closes. */
	public float fist;
	/** The front hands close round a small copy of a world, and what they do to it happens to the real one. */
	public float grip;
	/** Where that copy is held, seen from his chest, in degrees: aimX to his left, aimY upwards. */
	public float aimX, aimY;
	/** From the sides of the copy (0) to its top, pressing down (1). */
	public float over;
	/** How near his chest the copy has been dragged. */
	public float haul;
	/** -1 leaves the hands well open round it, 0 touches, 1 digs the fingers in. */
	public float squeeze;
	/** Arms given up for power, front pair and back pair: they crack, break into light and are gone at 1. */
	public float offer, offerBack;
	/** The helmet breaks away. */
	public float bare;
	/** Head turn in degrees: gazeX to his left, gazeY upwards. */
	public float gazeX, gazeY;
	/** Planets in orbit around him, 0 to 1. */
	public float planets = 1f;
	/** The planets do not fade with him: they were in the sky before he came. */
	public boolean ownSky;
	/** The clock of the orbits in ticks, one for everybody who draws them; not a number follows {@link #time}. */
	public double orbit = Double.NaN;
	/** The planet that is not drawn in its orbit (see OrathionRig.PLANETS), or -1. */
	public int pulledPlanet = -1;
	public float alpha = 1f;
	/** In ticks, partial ones included. */
	public double time;
}

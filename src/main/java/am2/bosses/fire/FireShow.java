package am2.bosses.fire;

/** What the server tells everyone near to show of the Fire Guardian, sent through EarthShow.send. His kinds are the ones below zero. */
public final class FireShow {
	public static final int LAST = -105;
	/** x, y, z */
	public static final int RISE = -128, NAME = -127, ENRAGE = -126, ENRAGED = -125, DEATH = -124;
	/** x, y, z, how many */
	public static final int BOLTS = -123;
	/** from x, y, z, to x, y, z, ticks */
	public static final int BOLT = -122;
	/** x, y, z, how wide: something of his burst there */
	public static final int BURST = -121;
	/** x, y, z, yaw, which of the three */
	public static final int CLAW = -120;
	/** x, y, z, direction x, z, how far it goes */
	public static final int CRESCENT = -119;
	/** x, y, z */
	public static final int BREATH = -118;
	/** mouth x, y, z, direction x, y, z, 1 while it burns */
	public static final int BREATH_AT = -117;
	/** x, y, z: water in his throat, or whatever ended it */
	public static final int BREATH_END = -116;
	/** from x, y, z, to x, y, z */
	public static final int DIVE = -115;
	/** x, y, z, 1 when he was thrown out by blows or Dig */
	public static final int DIVE_OUT = -114;
	/** x, y, z, direction x, y, z, id of who it follows; the seal of the forge, told again every few ticks */
	public static final int BRAND = -113;
	/** x, y, z, 0 it faded, 1 it struck someone, 2 it struck him */
	public static final int BRAND_END = -112;
	/** x, y, z, ticks until it falls, ticks its pool burns */
	public static final int METEOR = -111;
	/** x, y, z, turn of the pillars */
	public static final int SUN = -110;
	/** x, y, z, 0..1: a spell dimmed it */
	public static final int SUN_DIM = -109;
	/** x, y, z, 1 when it burst, 0 when it was put out */
	public static final int SUN_END = -108;
	/** x, y, z, id of the element, 0 cooled, 1 put out, 2 he drank fire, 3 lit again, 4 the cold broke him */
	public static final int HEAT = -107;
	/** x, y, z, which move he calls */
	public static final int CALL = -106;

	/** x, y, z, which of the great moves below, and what that one needs */
	public static final int GREAT = -105;
	/** The great moves. */
	public static final class Great {
		/** the wounds of the ground that open next. turn of the first, how many */
		public static final int ERUPTION = 0;
		/** one flight of the great bird. from x, z, to x, z, 1 when it is the last */
		public static final int FLIGHT = 1;
		/** something knocked him out of the air */
		public static final int FALL = 2;
		/** he becomes a star */
		public static final int NOVA = 3;
		/** 0..1, how much is left of what holds the star together */
		public static final int NOVA_DIM = 4;
		/** 1 it burst, 0 it was put out */
		public static final int NOVA_END = 5;
		/** his third life begins, and is there */
		public static final int DAWN = 6, STAR = 7;
		/** his fire runs over the ground in a ring. how far */
		public static final int RING = 8;
		/** ground that burns, with x, y, z of its own. how wide, ticks */
		public static final int FLAMES = 9;
		/** Not of him but of the helm made from him, on whoever wears it: which fire breathes out; the breath ends; it burns blue; it brought its wearer back */
		public static final int HELM_BREATH = 20, HELM_BREATH_END = 21, HELM_BLUE = 22, HELM_REBORN = 23;

		private Great(){}
	}

	private FireShow(){}
}

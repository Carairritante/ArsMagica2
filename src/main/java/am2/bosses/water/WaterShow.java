package am2.bosses.water;

import am2.bosses.earth.EarthShow;
import net.minecraft.entity.Entity;

/** What the server tells everyone near to show of the Water Guardian: all of it is one kind of EarthShow, and the first value says which of these. */
public final class WaterShow{
	public static final int KIND = 64;
	/** x, y, z */
	public static final int RISE = 0, NAME = 1, ENRAGE = 2, ENRAGED = 3, DEATH = 4, CLONE_BURST = 5, CLONE_GONE = 6, SPIN = 7, FLOOD_END = 8, FLOOD_ICE = 9;
	/** from x, y, z, to x, y, z, ticks */
	public static final int NEEDLE = 10;
	/** x, y, z: one ended there */
	public static final int NEEDLE_END = 11;
	/** x, y, z, direction x, z, 1 for an upright blade, how far it gets */
	public static final int CUT = 12;
	/** x, y, z: it melts into the ground */
	public static final int MELT = 13;
	/** x, y, z, radius, ticks until it bursts */
	public static final int GEYSER = 14;
	/** x, y, z: it came out of the ground */
	public static final int EMERGE = 15;
	/** from x, y, z, to x, y, z */
	public static final int SPLIT = 16;
	/** x, y, z, seed, arms */
	public static final int CHAOS = 17;
	/** x, y, z, direction x, z, middle of its gap, ticks until it goes */
	public static final int WAVE = 18;
	/** x, y, z, radius, ticks */
	public static final int FLOOD = 19;
	/** x, y, z */
	public static final int DRAGON = 20;
	/** head x, y, z, direction x, y, z */
	public static final int DRAGON_AT = 21;
	/** x, y, z, 1 when it was turned on him */
	public static final int DRAGON_END = 22;
	/** x, y, z, colour, how much: a blow went through it */
	public static final int SPLASH = 23;
	/** x, y, z: it lost its shape */
	public static final int COLLAPSE = 24;
	/** x, y, z, 1 chilled, 2 frozen, 3 the ice broke */
	public static final int ICE = 25;
	/** A move with a name to call: its ordinal. After x, y, z. */
	public static final int CALL = 26;
	/** x, y, z: it drank a spell */
	public static final int DRANK = 27;
	/** x, y, z: the waves that had not left yet are ice */
	public static final int WAVE_ICE = 28;
	/** x, y, z, how many: its drops wait to be needles */
	public static final int DRAWN = 29;

	/** From here on they are of the Water Orbs a player wears (TideOrbs). x, y, z, drops left */
	public static final int ORB_BURST = 40;
	/** x, y, z */
	public static final int ORB_BACK = 41, REBORN = 43, COPY_BURST = 44;
	/** x, y, z, direction x, z */
	public static final int SURF = 42;

	private WaterShow(){}

	public static void send(Entity boss, int what, double... values){
		double[] all = new double[values.length + 1];
		all[0] = what;
		System.arraycopy(values, 0, all, 1, values.length);
		EarthShow.send(boss, KIND, all);
	}
}

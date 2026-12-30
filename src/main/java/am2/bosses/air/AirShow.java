package am2.bosses.air;

import am2.bosses.earth.EarthShow;
import net.minecraft.entity.Entity;

/** What the server tells everyone near to show of the Air Guardian: through EarthShow, as the one kind AIR, with which of these it is as the first value. */
public final class AirShow {
	public static final int AIR = 66;
	/** x, y, z */
	public static final int RISE = 0, OPEN = 1, ENRAGE = 2, ENRAGED = 3, DEATH = 4, SOAR = 13, STAGGER = 17, GONE = 18;
	/** A move with a name to call: x, y, z, which one */
	public static final int CALL = 5;
	/** x, y, z, how many feathers are left, how many went */
	public static final int FOCUS = 6;
	/** x, y, z, number, 1 when it was sent back */
	public static final int WHIRL = 7;
	/** x, y, z, number: it is over */
	public static final int WHIRL_END = 8;
	/** from x, y, z, direction x, y, z, length, 1 when it lies flat */
	public static final int BLADE = 9;
	/** x, y, z: a blade ended there */
	public static final int BLADE_END = 10;
	/** from x, y, z, direction x, z, length, ticks until he goes, 1 when it is the last one */
	public static final int STEP = 11;
	/** x, y, z, 1 when it was let go and 0 when it was broken */
	public static final int SPIN_END = 12;
	/** x, y, z, radius: the mark of the dive; the same one while it moves */
	public static final int DIVE_AT = 14;
	/** x, y, z */
	public static final int DIVE_LAND = 15;
	/** middle x, y, z, seed: the storm opens */
	public static final int STORM = 16;
	/** x, y, z of who fell off and is carried back */
	public static final int UPDRAFT = 19;

	/** x, y, z: the ring of wind of his landing */
	public static final int WAVE = 20;
	/** from x, y, z, direction x, z, length, ticks, 1 when it lies flat: a blade is going to come this way */
	public static final int AIM = 21;
	/** x, y, z of who was struck */
	public static final int STRUCK = 22;

	private AirShow(){}

	public static void send(Entity boss, int what, double... values){
		double[] all = new double[values.length + 1];
		all[0] = what;
		System.arraycopy(values, 0, all, 1, values.length);
		EarthShow.send(boss, AIR, all);
	}
}

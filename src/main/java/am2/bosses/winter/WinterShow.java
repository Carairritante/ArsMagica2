package am2.bosses.winter;

import am2.bosses.earth.EarthShow;
import net.minecraft.entity.Entity;

/** What the server tells everyone near to show of the Winter Guardian. It goes the way of EarthShow, as one kind of it with its own first number. */
public final class WinterShow {
	/** The kind of EarthShow that is of this Guardian. */
	public static final int KIND = 69;

	/** x, y, z */
	public static final int RISE = 0, NAME = 1, ENRAGE = 2, ENRAGED = 3, DEATH = 4, FREED = 5, THAW = 6, SHOCK = 7, FROZEN_OVER = 8;
	/** x, y, z, power, how much of it reaches the picture */
	public static final int IMPACT = 9;
	/** x, y, z, direction x, z: a road of ice */
	public static final int SPIKES = 10;
	/** x, y, z, direction x, z, how far it got before a wall */
	public static final int SPIKES_STOP = 11;
	/** from x, y, z, to x, y, z, which hand (0 left, 1 right) */
	public static final int FIST = 12;
	/** x, y, z, which hand, whom it holds or -1: it turns back. */
	public static final int FIST_BACK = 13;
	/** x, y, z, which hand: it is on its arm again */
	public static final int FIST_HOME = 14;
	/** x, y, z, direction x, z, tilt in degrees, how far it goes */
	public static final int CUT = 15;
	/** x, y, z, direction x, z, how far it got */
	public static final int CUT_STOP = 16;
	/** x, y, z, direction x, z, how far, ticks until it goes */
	public static final int CHARGE = 17;
	/** x, y, z, radius, ticks */
	public static final int HAIL = 18;
	/** x, y, z, turn, x and z of each pillar's ground is worked out: absolute zero begins */
	public static final int ZERO = 19;
	/** x, y, z, 1 when it was broken, 0 when it froze everything */
	public static final int ZERO_ENDS = 20;
	/** x, y, z, who, ticks: someone is in a block of ice */
	public static final int ENCASED = 21;
	/** x, y, z, colour: the right magic met a move */
	public static final int ANSWER = 22;
	/** x, y, z, the move */
	public static final int CALL = 23;
	/** x, y, z, ticks: the effigy that called it, for as long as the ritual lasts */
	public static final int EFFIGY = 24;

	/** x, y, z: the third phase begins to gather, and is there */
	public static final int TITAN_GATHER = 25, TITAN = 26;
	/** x, y, z, how many rings, ticks between them, the angle of the first way through each */
	public static final int GLACIER = 27;
	/** x, y, z of where it hangs over: the moon forms */
	public static final int MOON = 28;
	/** x, y, z, radius, ticks: where it will fall */
	public static final int MOON_AIMS = 29;
	/** x, y, z, 1 when magic broke it in the air, 0 when it landed */
	public static final int MOON_ENDS = 30;
	/** x, y, z, radius, ticks, which hand: a fist of the titan */
	public static final int TITAN_FIST = 31;

	/** x, y, z, ticks, radius of what it will strike before it or 0: cold gathers in its hands */
	public static final int HANDS = 32;

	private WinterShow(){}

	public static void send(Entity boss, int what, double x, double y, double z, double... more){
		EarthShow.send(boss, KIND, values(what, x, y, z, more));
	}

	/** x, y, z stay first: that is where EarthShow says that it is. */
	public static double[] values(int what, double x, double y, double z, double... more){
		double[] all = new double[more.length + 4];
		all[0] = x;
		all[1] = y;
		all[2] = z;
		all[3] = what;
		System.arraycopy(more, 0, all, 4, more.length);
		return all;
	}
}

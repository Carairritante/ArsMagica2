package am2.bosses.lightning;

import am2.bosses.earth.EarthShow;
import net.minecraft.entity.Entity;

/**
 * What the server tells everyone near to show of the Lightning Guardian. All of it is one kind of EarthShow, so that no
 * other Guardian's numbers are touched: x, y, z, what it is (below), and then what is said of each.
 */
public final class LightningShow {
	public static final int KIND = 70;
	/** Nothing more. */
	public static final int RISE = 0, NAME = 1, ENRAGE = 2, ENRAGED = 3, DEATH = 4, SHORT = 5, STATIC = 6, STATIC_END = 7, STATIC_PULSE = 8, RING = 9, RUNE_GONE = 10, RUNE_HIT = 11, JUDGE_BREAK = 12, LIFT_END = 13;
	/** ticks until it is struck */
	public static final int MARK = 14;
	/** The lance, from x, y, z: to x, y, z, 1 when it was sent back */
	public static final int LANCE = 15;
	/** id of who is held */
	public static final int LIFT = 16;
	/** number of the rune, how many there are */
	public static final int RUNE = 17;
	/** to x, y, z, ticks until he goes */
	public static final int STEP_LINE = 18;
	/** to x, y, z */
	public static final int STEP = 19;
	/** A bolt from the sky: how big */
	public static final int SKY = 20;
	/** The judgement begins over x, y, z: how the four rods are turned */
	public static final int JUDGE = 21;
	/** The spear falls on x, y, z. */
	public static final int SPEAR = 22;
	/** marks left, marks before: a blow reached the drums */
	public static final int DRUMS = 23;
	/** A move with a name to call: which one */
	public static final int CALL = 24;

	private LightningShow(){}

	public static void send(Entity boss, int what, double x, double y, double z, double... more){
		double[] all = new double[4 + more.length];
		all[0] = x;
		all[1] = y;
		all[2] = z;
		all[3] = what;
		System.arraycopy(more, 0, all, 4, more.length);
		EarthShow.send(boss, KIND, all);
	}
}

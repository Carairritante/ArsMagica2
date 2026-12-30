package am2.bosses.life;

import am2.bosses.earth.EarthShow;
import net.minecraft.entity.Entity;

/** What the server tells everyone near to show of the Life Guardian. One kind of EarthShow; the first number says which. */
public final class LifeShow {
	/** The kind it has among those of EarthShow. */
	public static final int KIND = 67;

	/** x, y, z */
	public static final int RISE = 0, NAME = 1, ENRAGE = 2, ENRAGED = 3, DEATH = 4, CLAP = 9, RENEW = 10, CUT = 15, FEATHERS = 17;
	/** x, y, z, radius, height of a child that comes */
	public static final int CHILD = 5;
	/** x, y, z, id of the child that took the blow */
	public static final int PASSED = 6;
	/** from x, y, z, to x, y, z */
	public static final int SEED = 7;
	/** x, y, z */
	public static final int BEAT = 8;
	/** x, y, z, 1 when it was broken */
	public static final int RENEW_END = 11;
	/** from x, y, z: a life goes back */
	public static final int SOUL = 12;
	/** x, y, z, 1 when someone caught it: number of the soul is how many ticks ago it left */
	public static final int SOUL_END = 13;
	/** x, y, z, id of whoever is tied */
	public static final int TIE = 14;
	/** x, y, z: it let go */
	public static final int TIE_END = 16;
	/** x, y, z, ticks, 1 when it is the great one */
	public static final int FEATHER = 18;
	/** x, y, z, how much of a blow it was worth */
	public static final int WOUND = 19;
	/** x, y, z, ordinal of the move whose name is called */
	public static final int CALL = 20;
	/** x, y, z: a seed came back */
	public static final int RETURNED = 21;
	/** x, y, z: its own element fed it */
	public static final int FED = 22;
	/** x, y, z, id of whoever it drinks from */
	public static final int DRINK = 23;

	private LifeShow(){}

	public static void send(Entity boss, int what, double... values){
		double[] all = new double[values.length + 1];
		all[0] = what;
		System.arraycopy(values, 0, all, 1, values.length);
		EarthShow.send(boss, KIND, all);
	}
}

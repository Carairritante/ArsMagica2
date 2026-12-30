package am2.bosses.nature;

import am2.bosses.earth.EarthShow;
import net.minecraft.entity.Entity;

/** What the server tells everyone near to show of the Nature Guardian. All of it goes through EarthShow under one kind; the first value says which. */
public final class NatureShow {
	public static final int KIND = 68;
	/** x, y, z. Both of ENRAGE have 1 after that when it is winter that comes */
	public static final int RISE = 0, NAME = 1, ENRAGE = 2, ENRAGED = 3, DEATH = 4;
	/** A move with a name to call. x, y, z, which one */
	public static final int CALL = 5;
	/** A sweep of the scythe. x, y, z, yaw, which one of the three */
	public static final int SWEEP = 6;
	/** A crescent that runs along the ground. x, y, z, direction x, z, ticks before it goes, how far */
	public static final int CRESCENT = 7;
	/** The scythe flies. from x, y, z, to x, y, z, side, ticks before it goes, ticks it flies */
	public static final int SCYTHE = 8;
	/** It was sent back. from x, y, z, to x, y, z, ticks */
	public static final int SCYTHE_BACK = 9;
	/** x, y, z */
	public static final int SPIN = 10, SPIN_END = 11;
	/** x, y, z, direction x, z, ticks before it goes, how far */
	public static final int CHARGE = 12;
	/** x, y, z: somebody, or a wall, met the shield */
	public static final int BASH = 13;
	/** x, y, z, radius, ticks until the roots break out, 1 when it is he who comes out */
	public static final int ROOTS = 14;
	/** from x, y, z, to x, y, z, ticks: he goes under the ground */
	public static final int BURROW = 15;
	/** x, y, z: three flowers are sown */
	public static final int BLOOM = 16;
	/** x, y, z, 1 when it was destroyed, 0 when it withered */
	public static final int BLOSSOM_END = 17;
	/** x, y, z: he gathers the last harvest */
	public static final int HARVEST = 18;
	/** x, y, z, direction x, z, ticks: where it is going to fall */
	public static final int HARVEST_LINE = 19;
	/** x, y, z, direction x, z */
	public static final int HARVEST_CUT = 20;
	/** x, y, z: it was broken before it fell */
	public static final int HARVEST_BREAK = 21;
	/** x, y, z, what is left of the shield, 1 when fire took it */
	public static final int SHIELD = 22;
	/** x, y, z: it grew again */
	public static final int SHIELD_GROWN = 23;
	/** x, y, z: water made him grow */
	public static final int DRANK = 24;
	/** A dryad fell to a player. x, y, z, how many so far, then x, y, z of each one before it */
	public static final int DRYAD = 25;

	/** The tree at the end of the world. x, y, z of its foot, the angle of the first slice, direction x, z that he looks in */
	public static final int TREE = 26;
	/** x, y, z, which slices, a bit for each, ticks until the roots are down */
	public static final int SLAM = 27;
	/** x, y, z, 1 when it was cut down */
	public static final int TREE_END = 28;
	/** The great scythe. x, y, z, the angle where it begins */
	public static final int REAP = 29;
	/** x, y, z */
	public static final int REAP_END = 30;
	/** Where a sweep is going to cut, seen before it does. x, y, z, ticks, which one of the three */
	public static final int SWEEP_WARN = 31;
	/** x, y, z: he sinks into the ground */
	public static final int SINK = 32;

	private NatureShow(){}

	public static void send(Entity of, int what, double... values){
		EarthShow.send(of, KIND, with(what, values));
	}

	/** The spirit of a dryad stays where she fell: the fifth wakes him. */
	public static void dryad(Entity dryad, int count){
		if (dryad.worldObj.isRemote) return;
		send(dryad, DRYAD, dryad.posX, dryad.posY, dryad.posZ, count);
		dryad.worldObj.playSoundEffect(dryad.posX, dryad.posY, dryad.posZ, "arsmagica2:guardian.nature.free", 2.0F, 0.7F + 0.1F * count);
	}

	private static double[] with(int what, double[] values){
		double[] all = new double[values.length + 1];
		all[0] = what;
		System.arraycopy(values, 0, all, 1, values.length);
		return all;
	}
}

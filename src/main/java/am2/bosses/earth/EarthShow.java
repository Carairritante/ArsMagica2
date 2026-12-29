package am2.bosses.earth;

import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/** What the server tells everyone near to show of the Earth Guardian: a kind, who, a seed and a few numbers. */
public final class EarthShow {
	/** x, y, z */
	public static final int RISE = 0, ENRAGE = 2, GATHER = 9, SHATTER = 11, DEATH = 12, MONOLITHS = 13;
	/** x, y, z, power (0 when it appears, 1 when it is enraged) */
	public static final int ROAR = 1;
	/** x, y, z, power (0..1.5) */
	public static final int IMPACT = 3;
	/** x, y, z, how far it runs */
	public static final int WAVE = 4;
	/** from x, y, z, to x, y, z, height */
	public static final int LEAP = 5;
	/** x, y, z, direction x, z, ticks until the fist lands */
	public static final int FISSURE = 6;
	/** from x, y, z, to x, y, z, ticks */
	public static final int MONOLITH = 7, THROW = 10, BOULDER = 14;
	/** x, y, z, radius, ticks */
	public static final int AIM = 8;

	/** The ritual that calls a Guardian (BossRitual). x, y, z, colour, how many offerings, item and damage of each, x, y, z of each anchor */
	public static final int RITUAL = 15;
	/** x, y, z: it was interrupted */
	public static final int RITUAL_END = 16;
	/** x, y, z, colour, 1/2 fists shut in ice: the right magic met a move */
	public static final int ANSWER = 17;
	/** x, y, z, direction x, z, how far the fissure got before a wall stopped it, 0 when the fist never fell */
	public static final int STOPPED = 18;
	/** The chestplate it leaves behind, worn by a player. x, y, z, one of the ARMOR_ ones, three numbers of its own, 1 while its heart burns */
	public static final int ARMOR = 19;
	/** direction x, z, which blow of the row; for a plate: where the blow came from and how many are left; landing: how far it reaches, 0, how far they fell */
	public static final int ARMOR_PUNCH = 0, ARMOR_METEOR = 1, ARMOR_BREAKS = 2, ARMOR_GROWS = 3, ARMOR_LANDS = 4, ARMOR_WAKES = 5;
	/** It draws its fist back, or both. x, y, z, which (0 both, 1 the right one), ticks until the blow, how far around the point in front of it the blow reaches, 0 when it has a warning of its own */
	public static final int CHARGE = 20;
	/** A fist lands, or meets nothing but air. x, y, z, direction x, z, 0 the first or 1 the second */
	public static final int PUNCH = 21;
	/** From 40 on the kinds are of the Arcane Guardian. */

	private static final double REACH = 96.0D;

	private EarthShow(){}

	public static void send(Entity boss, int kind, double... values){
		if (boss.worldObj == null || boss.worldObj.isRemote) return;
		send(boss.worldObj, boss.getEntityId(), kind, boss.posX, boss.posY, boss.posZ, values);
	}

	/** Of no Guardian, or of one that is not in the world yet: the place is the first three values. */
	public static void at(World world, int id, int kind, double x, double y, double z, double... more){
		double[] values = new double[more.length + 3];
		values[0] = x;
		values[1] = y;
		values[2] = z;
		System.arraycopy(more, 0, values, 3, more.length);
		if (!world.isRemote) send(world, id, kind, x, y, z, values);
	}

	private static void send(World world, int id, int kind, double x, double y, double z, double[] values){
		AMDataWriter writer = new AMDataWriter().add((byte)kind).add(id).add(world.rand.nextInt()).add((byte)values.length);
		for (double v : values) writer.add(v);
		AMNetHandler.INSTANCE.sendPacketToAllClientsNear(world.provider.dimensionId, x, y, z, REACH, AMPacketIDs.GUARDIAN_FX, writer.generate());
	}

	/** The top of the ground near a height: looks a little up and further down. The same height when there is none. */
	public static double ground(World world, double x, double y, double z, int up, int down){
		int bx = MathHelper.floor_double(x), by = MathHelper.floor_double(y + 0.01D), bz = MathHelper.floor_double(z);
		if (!world.blockExists(bx, by, bz)) return y;
		boolean open = !solid(world, bx, by + up, bz);
		for (int h = by + up - 1; h >= by - down; h--){
			boolean solid = solid(world, bx, h, bz);
			if (solid && open) return h + 1;
			open = !solid;
		}
		return y;
	}

	public static boolean solid(World world, int x, int y, int z){
		return world.getBlock(x, y, z).getMaterial().blocksMovement();
	}
}

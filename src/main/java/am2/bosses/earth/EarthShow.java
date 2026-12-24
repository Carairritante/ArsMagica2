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

	private static final double REACH = 96.0D;

	private EarthShow(){}

	public static void send(Entity boss, int kind, double... values){
		if (boss.worldObj == null || boss.worldObj.isRemote) return;
		AMDataWriter writer = new AMDataWriter().add((byte)kind).add(boss.getEntityId()).add(boss.worldObj.rand.nextInt()).add((byte)values.length);
		for (double v : values) writer.add(v);
		AMNetHandler.INSTANCE.sendPacketToAllClientsNear(boss.worldObj.provider.dimensionId, boss.posX, boss.posY, boss.posZ, REACH, AMPacketIDs.GUARDIAN_FX, writer.generate());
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

package am2.bosses.orathion.fight;

import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import net.minecraft.world.World;

/** What the server tells everyone in his place to show of the fight; the clients draw it (OrathionEffects). Kinds of the Guardians' packet. */
public final class OrathionShow {
	public static final int FIRST = -100, LAST = -80;
	/** x, y, z, radius, ticks: get out of here */
	public static final int AIM = -100;
	/** x, y, z, power, how far the ring runs (0 for none), how far its weight is seen (0 for none) */
	public static final int IMPACT = -99;
	/** x, y, z where it lands, radius, ticks, kind */
	public static final int PLANET = -98;
	/** x, y, z of the middle, direction x, z, half length, half width, ticks, ticks that it stays after them */
	public static final int LINE = -97;
	/** x, y, z where he is looking, 0 while it only warns; sent again and again */
	public static final int GAZE = -96;
	/** x, y, z, radius, ticks: here it is safe */
	public static final int SHELTER = -95;
	/** x, y, z, radius, ticks; id is the player it follows */
	public static final int HUNT = -94;
	/** x, y, z; id is the Guardian he holds */
	public static final int THREAD = -93;
	/** x, y, z, size: something of his comes apart */
	public static final int BREAK = -92;
	/** x, y, z, ticks until it closes over everyone */
	public static final int STOP = -91;
	/** x, y, z, 1 if the players closed it */
	public static final int STOP_END = -90;
	/** x, y, z, which Law (OrathionFight.Law), element */
	public static final int LAW = -89;
	/** x, y, z, how much it took: a blow on him */
	public static final int HURT = -88;
	/** x, y, z, which Golden spell: its name on the screen */
	public static final int NAME = -87;

	private static final double RANGE = 320D;

	private OrathionShow() {}

	static void at(World world, int id, int kind, double x, double y, double z, double... more) {
		AMDataWriter writer = new AMDataWriter().add((byte)kind).add(id).add(world.rand.nextInt()).add((byte)(more.length + 3)).add(x).add(y).add(z);
		for (double v : more) writer.add(v);
		AMNetHandler.INSTANCE.sendPacketToAllClientsNear(world.provider.dimensionId, x, y, z, RANGE, AMPacketIDs.GUARDIAN_FX, writer.generate());
	}
}

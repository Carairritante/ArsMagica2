package am2.armor.archmage;

import am2.bosses.earth.EarthShow;
import net.minecraft.entity.Entity;

/** What the server tells everyone near about the Archmage's armour. It travels with the pictures of the Guardians. */
public final class ArchmageShow {
	/** The kind of EarthShow all of these are; which one it is follows the place. */
	public static final int KIND = 78;
	/** stones lit, ticks of supreme magic left, ticks until the domain */
	public static final int STATE = 0;
	/** nothing more */
	public static final int SUPREME = 1;
	/** ticks it lasts */
	public static final int DOMAIN = 2;
	/** which stone, how tall the creature is */
	public static final int BLOW = 3;
	/** nothing more: the last piece was put on */
	public static final int DRESS = 4;
	/** which stone has just been lit */
	public static final int STONE = 5;
	/** where the blow came from, along x and z */
	public static final int GUARD = 6;
	/** nothing more: his supreme magic is over */
	public static final int EASE = 7;
	/** nothing more: his domain ended before its time */
	public static final int SHUT = 8;

	private ArchmageShow(){}

	static void send(Entity who, int what, double x, double y, double z, double... more){
		double[] values = new double[more.length + 1];
		values[0] = what;
		System.arraycopy(more, 0, values, 1, more.length);
		EarthShow.at(who.worldObj, who.getEntityId(), KIND, x, y, z, values);
	}
}

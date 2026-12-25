package am2.armor.archmage;

import am2.bosses.earth.EarthShow;
import net.minecraft.entity.Entity;

/** What the server tells everyone near about the Archmage's armour. It travels with the pictures of the Guardians. */
public final class ArchmageShow {
	/** The kind of EarthShow all of these are; which one it is follows the place. */
	public static final int KIND = 78;
	/** stones lit, ticks of supreme magic left, ticks until the domain, ticks until the rebirth */
	public static final int STATE = 0;
	/** nothing more */
	public static final int SUPREME = 1, REBIRTH = 2;
	/** the way he slips aside, x and z */
	public static final int STEP = 3;
	/** ticks it lasts */
	public static final int DOMAIN = 4;
	/** which stone, how tall the creature is */
	public static final int BLOW = 5;

	private ArchmageShow(){}

	static void send(Entity who, int what, double x, double y, double z, double... more){
		double[] values = new double[more.length + 1];
		values[0] = what;
		System.arraycopy(more, 0, values, 1, more.length);
		EarthShow.at(who.worldObj, who.getEntityId(), KIND, x, y, z, values);
	}
}

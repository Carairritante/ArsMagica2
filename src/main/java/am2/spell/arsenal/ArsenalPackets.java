package am2.spell.arsenal;

import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import net.minecraft.entity.player.EntityPlayerMP;

/** What the server tells the caster's screen (ARSENAL packet). */
final class ArsenalPackets {
	/** The channel began: ticks it takes, swords and whether the infinite one is among them. */
	static final byte START = 0;
	/** The server did not accept the channel. */
	static final byte REFUSED = 1;
	/** Let go too soon. */
	static final byte CANCEL = 2;
	/** Completed. */
	static final byte FIRED = 3;

	/** ARSENAL_SHOW kinds, for everyone near. */
	static final byte SHOW_START = 0, SHOW_FIRE = 1, SHOW_STOP = 2, SHOW_CHAINS = 3, SHOW_FOCUS = 4, SHOW_AIM = 5;
	/** Blocks around the caster whose players see the show. */
	private static final double SHOW_RANGE = 220.0D;

	private ArsenalPackets(){}

	/** The gates open: everyone near gets the seed, the place and the swords and draws the show themselves. */
	static void showStart(EntityPlayerMP caster, ArsenalSwords.Arsenal arsenal, ArsenalChannel.Channel at){
		AMDataWriter writer = new AMDataWriter().add(SHOW_START).add(caster.getEntityId()).add(caster.worldObj.rand.nextLong())
				.add(caster.worldObj.provider.dimensionId).add(at.x).add(at.y).add(at.z).add(at.yaw)
				.add(arsenal.swords.size());
		for (ArsenalSwords.Sword sword : arsenal.swords){
			net.minecraft.nbt.NBTTagCompound look = am2.interop.ArsenalWeaponCompat.look(sword.stack);
			writer.add(net.minecraft.item.Item.getIdFromItem(sword.stack.getItem())).add(sword.meta).add(look != null);
			if (look != null) writer.add(look);
			boolean burns = net.minecraft.enchantment.EnchantmentHelper.getEnchantmentLevel(net.minecraft.enchantment.Enchantment.fireAspect.effectId, sword.stack) > 0;
			writer.add((byte)(burns ? ArsenalRules.FIRE : ArsenalRules.elementByName(sword.name)));
		}
		writer.add(arsenal.infinite).add((float)at.aimDist).add((float)Math.max(1.0D, Math.min(100.0D, arsenal.infinite ? am2.AMCore.config.arsenalInfinityRadius() : am2.AMCore.config.arsenalGiantRadius())));
		// the field, which also says that the swords left in the ground go off at the end
		writer.add((float)ArsenalRules.FIELD_FAR).add((float)ArsenalRules.FIELD_SIDE);
		broadcast(caster, writer.generate());
	}

	static void showFire(EntityPlayerMP caster, double power){
		broadcast(caster, new AMDataWriter().add(SHOW_FIRE).add(caster.getEntityId()).add((float)power).generate());
	}

	/** Where the giant is aimed now, in the caster's frame. */
	static void showAim(EntityPlayerMP caster, double side, double ahead){
		broadcast(caster, new AMDataWriter().add(SHOW_AIM).add(caster.getEntityId()).add((float)side).add((float)ahead).generate());
	}

	/** Who the golden chains hold, and for how long. */
	static void showChains(EntityPlayerMP caster, java.util.List<net.minecraft.entity.EntityLivingBase> held, int ticks){
		AMDataWriter writer = new AMDataWriter().add(SHOW_CHAINS).add(caster.getEntityId()).add(ticks).add(held.size());
		for (net.minecraft.entity.EntityLivingBase entity : held) writer.add(entity.getEntityId());
		broadcast(caster, writer.generate());
	}

	/** The boss the Arsenal turned on, and where it is from the caster's frame, for the storm and the giant. */
	static void showFocus(EntityPlayerMP caster, ArsenalChannel.Channel at){
		double yaw = Math.toRadians(at.yaw), dx = at.focus.posX - at.x, dz = at.focus.posZ - at.z;
		double side = dx * Math.cos(yaw) + dz * Math.sin(yaw), ahead = -dx * Math.sin(yaw) + dz * Math.cos(yaw);
		broadcast(caster, new AMDataWriter().add(SHOW_FOCUS).add(caster.getEntityId()).add(at.focus.getEntityId()).add((float)side).add((float)ahead).generate());
	}

	static void showStop(EntityPlayerMP caster){
		broadcast(caster, new AMDataWriter().add(SHOW_STOP).add(caster.getEntityId()).generate());
	}

	private static void broadcast(EntityPlayerMP caster, byte[] data){
		if (caster.playerNetServerHandler == null) return;
		AMNetHandler.INSTANCE.sendPacketToAllClientsNear(caster.worldObj.provider.dimensionId, caster.posX, caster.posY, caster.posZ, SHOW_RANGE,
				AMPacketIDs.ARSENAL_SHOW, data);
	}

	static void send(EntityPlayerMP player, byte kind, int ticks, int swords, boolean infinite){
		if (player.playerNetServerHandler == null) return;
		AMNetHandler.INSTANCE.sendPacketToClientPlayer(player, AMPacketIDs.ARSENAL,
				new AMDataWriter().add(kind).add(ticks).add(swords).add(infinite).generate());
	}
}

package am2.spell.flight;

import am2.buffs.BuffList;
import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Server side of the Flight wings: who shows wings (AM2 Flight on, by the spell or by the potion,
 * outside creative) and telling the player and everyone tracking them. Packet WING_STATE: entity id,
 * on/off, wing type, whether it is a new activation (late arrivals do not see it grow) and the ground
 * block of the earth wing ({@link WingGround}).
 */
public final class WingSync {
	/** Wing chosen at the last activation (WingKind id), kept in the player's data. */
	static final String KIND = "AM2WingKind";
	/** Ground of the earth wing: {block id, metadata, x, y, z}. */
	static final String GROUND = "AM2WingGround";

	private static final Map<EntityPlayerMP, Boolean> SENT = new WeakHashMap<EntityPlayerMP, Boolean>();
	/** Whether each winged player was flying on the last tick, and when they last jumped (world time). */
	private static final Map<EntityPlayerMP, Boolean> FLYING = new WeakHashMap<EntityPlayerMP, Boolean>();
	private static final Map<EntityPlayerMP, Long> JUMPED = new WeakHashMap<EntityPlayerMP, Long>();
	/** Ticks between two jump beats that are passed on. */
	private static final int JUMP_GAP = 6;

	private WingSync() {}

	static boolean hasWings(EntityPlayer player){
		if (player.capabilities.isCreativeMode) return false;
		// the Arsenal of Kings lifts its caster with the Arcane wing while the spell is channeled
		return FlightToggle.isOn(player) || player.isPotionActive(BuffList.flight.id) || am2.spell.arsenal.ArsenalLift.winged(player);
	}

	/** Every server tick: announces changes as new activations. */
	static void tick(EntityPlayerMP player){
		watch(player);
		boolean now = hasWings(player);
		Boolean before = SENT.get(player);
		if (before != null && before == now) return;
		// Turning on: the wing of the place (it stays the same until Flight turns off).
		if (now) choose(player);
		SENT.put(player, now);
		if (before == null && !now) return; // nothing to tell yet
		broadcast(player, now, true);
	}

	/** Take-offs and landings: the others are told (the player's own game sees them itself). */
	private static void watch(EntityPlayerMP player){
		boolean flies = hasWings(player) && player.capabilities.isFlying;
		Boolean before = FLYING.put(player, flies);
		if (before == null || before == flies || !hasWings(player)) return;
		if (flies) tellOthers(player, WingBeats.TAKEOFF);
		else if (!player.worldObj.getCollidingBoundingBoxes(player, player.boundingBox.getOffsetBoundingBox(0, -0.6D, 0)).isEmpty())
			tellOthers(player, WingBeats.LAND);
	}

	/** The player's game beat the wings for a jump in the air. */
	public static void jumped(EntityPlayerMP player){
		if (!hasWings(player) || !player.capabilities.isFlying) return;
		long now = player.worldObj.getTotalWorldTime();
		Long last = JUMPED.get(player);
		if (last != null && now - last >= 0 && now - last < JUMP_GAP) return;
		JUMPED.put(player, now);
		tellOthers(player, WingBeats.JUMP);
	}

	private static void tellOthers(EntityPlayerMP player, byte kind){
		if (!(player.worldObj instanceof WorldServer)) return;
		AMDataWriter writer = new AMDataWriter();
		writer.add(player.getEntityId());
		writer.add(kind);
		byte[] data = writer.generate();
		for (EntityPlayer viewer : ((WorldServer)player.worldObj).getEntityTracker().getTrackingPlayers(player))
			if (viewer instanceof EntityPlayerMP && viewer != player && ((EntityPlayerMP)viewer).playerNetServerHandler != null)
				AMNetHandler.INSTANCE.sendPacketToClientPlayer((EntityPlayerMP)viewer, AMPacketIDs.WING_BEAT, data);
	}

	/** Login, dimension change and respawn: the current state, without the growing animation. */
	static void resync(EntityPlayerMP player){
		boolean now = hasWings(player);
		if (now && missingChoice(player)) choose(player);
		SENT.put(player, now);
		broadcast(player, now, false);
	}

	/**
	 * A player started seeing {@code target}: tell only them, without the growing animation. "No wings" is
	 * told too, since they may have missed Flight being turned off while {@code target} was out of sight.
	 */
	static void startTracking(EntityPlayerMP viewer, EntityPlayer target){
		if (viewer.playerNetServerHandler == null) return;
		AMNetHandler.INSTANCE.sendPacketToClientPlayer(viewer, AMPacketIDs.WING_STATE, packet(target, hasWings(target), false));
	}

	private static byte[] packet(EntityPlayer player, boolean on, boolean fresh){
		AMDataWriter writer = new AMDataWriter();
		writer.add(player.getEntityId());
		writer.add(on);
		writer.add(player.getEntityData().getByte(KIND));
		writer.add(fresh);
		int[] ground = player.getEntityData().getIntArray(GROUND);
		for (int i = 0; i < 5; i++) writer.add(ground.length == 5 ? ground[i] : 0);
		return writer.generate();
	}

	private static boolean missingChoice(EntityPlayer player){
		NBTTagCompound data = player.getEntityData();
		return !data.hasKey(KIND) || data.getByte(KIND) == WingKind.EARTH.id && data.getIntArray(GROUND).length != 5;
	}

	/** The wing of the place; the earth wing also takes the ground block under the player. */
	private static void choose(EntityPlayer player){
		boolean flight = FlightToggle.isOn(player) || player.isPotionActive(BuffList.flight.id);
		WingKind kind = !flight && am2.spell.arsenal.ArsenalLift.winged(player) ? WingKind.ARCANE
				: WingBiomes.choose(player.worldObj, player.posX, player.posY, player.posZ);
		player.getEntityData().setByte(KIND, kind.id);
		if (kind == WingKind.EARTH)
			player.getEntityData().setIntArray(GROUND, WingGround.find(player.worldObj, player.posX, player.boundingBox.minY, player.posZ));
	}

	private static void broadcast(EntityPlayerMP player, boolean on, boolean fresh){
		if (player.playerNetServerHandler == null) return;
		byte[] data = packet(player, on, fresh);
		AMNetHandler.INSTANCE.sendPacketToClientPlayer(player, AMPacketIDs.WING_STATE, data);
		if (!(player.worldObj instanceof WorldServer)) return;
		for (EntityPlayer viewer : ((WorldServer)player.worldObj).getEntityTracker().getTrackingPlayers(player))
			if (viewer instanceof EntityPlayerMP && viewer != player && ((EntityPlayerMP)viewer).playerNetServerHandler != null)
				AMNetHandler.INSTANCE.sendPacketToClientPlayer((EntityPlayerMP)viewer, AMPacketIDs.WING_STATE, data);
	}
}

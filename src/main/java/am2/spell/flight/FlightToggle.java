package am2.spell.flight;

import am2.AMCore;
import am2.api.spell.component.interfaces.ISpellShape;
import am2.buffs.BuffList;
import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import am2.playerextensions.ExtendedProperties;
import am2.spell.SpellUtils;
import am2.spell.shapes.Beam;
import am2.spell.shapes.Channel;
import am2.spell.shapes.Contingency_Death;
import am2.spell.shapes.Contingency_Fall;
import am2.spell.shapes.Contingency_Fire;
import am2.spell.shapes.Contingency_Health;
import am2.spell.shapes.Contingency_Hit;
import am2.spell.shapes.Glyph;
import am2.spell.shapes.Rune;
import am2.spell.shapes.Wall;
import am2.spell.shapes.Wave;
import am2.spell.shapes.Zone;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;

/**
 * Toggled Flight (AM2.5): the spell switches a state instead of applying the Flight potion.
 * The state lives in the player's Forge entity data, so it survives logging out and changing
 * dimension but not death. While the player is airborne it takes a share of the player's own
 * mana bar (never from Mana Stones or links) and pauses mana regeneration.
 *
 * Flight given by someone else lasts at most {@code Flight_Received_Seconds}. The potion
 * ({@link am2.buffs.BuffEffectFlight}, used by the Playground sprinkler) keeps working as before.
 */
public final class FlightToggle {
	private static final String TAG = "AM2Flight";
	private static final String ON = "on";
	private static final String RECEIVED = "received";   // ticks left of flight given by another
	private static final String GIVER = "giver";         // UUID of whoever turned it on for us
	private static final String FREE = "free";           // ritual ticks: no cost, normal regen
	private static final String LAST = "last";           // world time of the last toggle
	private static final String WATCH = "watch";         // server speed check
	private static final String AIRBORNE = "airborne";   // flying on the last tick

	private static final int TOGGLE_COOLDOWN = 10;
	private static final int FALL_PROTECTION = 1024;
	private static final double SERVER_TOLERANCE = 1.5D;
	private static final int SERVER_STRIKES = 3;

	/** Client: the local player's state as last sent by the server. */
	static volatile boolean clientOn;
	static volatile int clientEntityId = Integer.MIN_VALUE;

	private FlightToggle() {}

	public static void register(){
		Object handler = new FlightToggleEvents();
		MinecraftForge.EVENT_BUS.register(handler);
		FMLCommonHandler.instance().bus().register(handler);
		if (FMLCommonHandler.instance().getSide().isClient()){
			try {
				Class.forName("am2.spell.flight.FlightClient").getMethod("register").invoke(null);
			} catch (Exception e) {
				throw new RuntimeException("AM2.5: could not start the Flight speed limiter", e);
			}
		}
	}

	// ------------------------------------------------------------------ state

	private static NBTTagCompound data(EntityPlayer player){
		NBTTagCompound root = player.getEntityData();
		if (!root.hasKey(TAG)) root.setTag(TAG, new NBTTagCompound());
		return root.getCompoundTag(TAG);
	}

	/** Whether the toggled spell (not the potion) is on for this entity. */
	public static boolean isOn(Entity entity){
		if (!(entity instanceof EntityPlayer)) return false;
		if (entity.worldObj != null && entity.worldObj.isRemote)
			return clientOn && entity.getEntityId() == clientEntityId;
		NBTTagCompound root = ((EntityPlayer)entity).getEntityData();
		return root.hasKey(TAG) && root.getCompoundTag(TAG).getBoolean(ON);
	}

	/** Any AM2 flight: the toggled spell or the Flight potion. Levitation does not count. */
	public static boolean hasAM2Flight(EntityPlayer player){
		return isOn(player) || player.isPotionActive(BuffList.flight.id);
	}

	/** True while flying on the paid toggled spell: mana regeneration waits for landing. */
	public static boolean pausesManaRegen(EntityLivingBase entity){
		if (!(entity instanceof EntityPlayer) || entity.worldObj == null || entity.worldObj.isRemote) return false;
		EntityPlayer player = (EntityPlayer)entity;
		if (player.capabilities.isCreativeMode || !player.capabilities.isFlying || player.onGround || !isOn(player)) return false;
		return data(player).getInteger(FREE) <= 0;
	}

	// ------------------------------------------------------------------ casting

	/** Shapes that repeat or fire on their own only turn Flight on, never off (no flicker). */
	private static boolean isRepeatingShape(ItemStack stack){
		ISpellShape shape = SpellUtils.instance.getShapeForStage(stack, 0);
		return shape instanceof Zone || shape instanceof Wall || shape instanceof Wave
				|| shape instanceof Channel || shape instanceof Beam || shape instanceof Rune
				|| shape instanceof Glyph || shape instanceof Contingency_Fall
				|| shape instanceof Contingency_Hit || shape instanceof Contingency_Health
				|| shape instanceof Contingency_Fire || shape instanceof Contingency_Death;
	}

	/**
	 * Server side of the Flight component. Returns true when something changed (the cast is
	 * then paid and shows particles); false leaves the cast without cost.
	 */
	public static boolean cast(ItemStack stack, EntityLivingBase caster, EntityPlayer target, int ritualTicks){
		// Players without a connection (machines' fake players) cannot receive the flight packets.
		if (target.worldObj.isRemote || !(target instanceof EntityPlayerMP)
				|| ((EntityPlayerMP)target).playerNetServerHandler == null) return false;
		NBTTagCompound d = data(target);
		long now = target.worldObj.getTotalWorldTime();
		if (d.hasKey(LAST) && now - d.getLong(LAST) < TOGGLE_COOLDOWN && ritualTicks <= 0) return false;

		boolean self = caster == target;
		boolean on = d.getBoolean(ON);

		if (on){
			if (ritualTicks > 0){
				d.setInteger(FREE, d.getInteger(FREE) + ritualTicks);
				d.setLong(LAST, now);
				return true;
			}
			if (isRepeatingShape(stack)) return false;
			if (self){
				turnOff(target, true, null);
			}else{
				String giver = d.getString(GIVER);
				if (giver.isEmpty() || !(caster instanceof EntityPlayer)
						|| !giver.equals(caster.getUniqueID().toString())) return false;
				turnOff(target, true, "am2.flight.offByCaster");
			}
			d.setLong(LAST, now);
			return true;
		}

		ExtendedProperties props = ExtendedProperties.For(target);
		if (!target.capabilities.isCreativeMode && ritualTicks <= 0
				&& props.getCurrentMana() < props.getMaxMana() * FlightRules.MIN_SHARE_TO_START){
			if (caster instanceof EntityPlayer)
				((EntityPlayer)caster).addChatMessage(new ChatComponentTranslation("am2.flight.lowMana", target.getCommandSenderName()));
			return false;
		}

		d.setBoolean(ON, true);
		d.setInteger(FREE, Math.max(0, ritualTicks));
		if (self){
			d.setInteger(RECEIVED, 0);
			d.removeTag(GIVER);
		}else{
			d.setInteger(RECEIVED, AMCore.config.getFlightReceivedSeconds() * 20);
			if (caster instanceof EntityPlayer) d.setString(GIVER, caster.getUniqueID().toString());
			else d.removeTag(GIVER);
		}
		d.removeTag(WATCH);
		d.setLong(LAST, now);
		grant(target);
		return true;
	}

	/** Dispel: turns the toggled flight off with fall protection. True when it was on. */
	public static boolean dispel(Entity target){
		if (!(target instanceof EntityPlayer) || target.worldObj.isRemote || !isOn(target)) return false;
		turnOff((EntityPlayer)target, true, "am2.flight.dispelled");
		return true;
	}

	// ------------------------------------------------------------------ on / off

	private static void grant(EntityPlayer player){
		player.capabilities.allowFlying = true;
		if (player instanceof EntityPlayerMP){
			AMNetHandler.INSTANCE.sendCapabilityChangePacket((EntityPlayerMP)player, 1, true);
			sendState((EntityPlayerMP)player);
		}
	}

	/** Turns the spell state off; flight itself is only removed when no other AM2 source keeps it. */
	public static void turnOff(EntityPlayer player, boolean protectFall, String message){
		NBTTagCompound d = data(player);
		d.setBoolean(ON, false);
		d.setInteger(RECEIVED, 0);
		d.setInteger(FREE, 0);
		d.removeTag(GIVER);
		d.removeTag(WATCH);
		d.removeTag(AIRBORNE);

		boolean keep = player.capabilities.isCreativeMode
				|| player.isPotionActive(BuffList.flight.id) || player.isPotionActive(BuffList.levitation.id);
		if (!keep){
			if (protectFall && !player.onGround){
				ExtendedProperties props = ExtendedProperties.For(player);
				props.setFallProtection(Math.max(props.getFallProtection(), FALL_PROTECTION));
			}
			player.fallDistance = 0;
			player.capabilities.allowFlying = false;
			player.capabilities.isFlying = false;
			if (player instanceof EntityPlayerMP){
				AMNetHandler.INSTANCE.sendCapabilityChangePacket((EntityPlayerMP)player, 1, false);
				AMNetHandler.INSTANCE.sendCapabilityChangePacket((EntityPlayerMP)player, 2, false);
			}
		}
		if (player instanceof EntityPlayerMP){
			sendState((EntityPlayerMP)player);
			if (message != null) player.addChatMessage(new ChatComponentTranslation(message));
		}
	}

	/** State packet to the player: on/off and the speed caps the client must apply. */
	static void sendState(EntityPlayerMP player){
		AMDataWriter writer = new AMDataWriter();
		writer.add(player.getEntityId());
		writer.add(isOn(player));
		writer.add((float)AMCore.config.getFlightMaxHorizontalSpeed());
		writer.add((float)AMCore.config.getFlightMaxVerticalSpeed());
		writer.add(AMCore.config.flightPhysics());
		writer.add((float)AMCore.config.getFlightCruiseSpeed());
		AMNetHandler.INSTANCE.sendPacketToClientPlayer(player, AMPacketIDs.FLIGHT_STATE, writer.generate());
	}

	/**
	 * Logging in and changing dimension make vanilla drop flying in survival: whoever was in the air with
	 * the spell goes on flying.
	 */
	private static void goOnFlying(EntityPlayerMP player){
		if (player.capabilities.isCreativeMode || !data(player).getBoolean(AIRBORNE)) return;
		player.capabilities.isFlying = true;
		AMNetHandler.INSTANCE.sendCapabilityChangePacket(player, 3, true);
	}

	// ------------------------------------------------------------------ ticking

	/** One server tick of a player with the toggled Flight (called for every online player). */
	public static void serverTick(EntityPlayerMP player){
		if (!isOn(player)) return;
		NBTTagCompound d = data(player);

		// World time, not ticksExisted: every player sees it advance once per tick.
		long now = player.worldObj.getTotalWorldTime();
		if (!player.capabilities.allowFlying || now % 20 == 0){
			player.capabilities.allowFlying = true;
			if (now % 20 == 0) AMNetHandler.INSTANCE.sendCapabilityChangePacket(player, 1, true);
		}
		d.setBoolean(AIRBORNE, player.capabilities.isFlying);

		int received = d.getInteger(RECEIVED);
		if (received > 0){
			if (--received <= 0){
				turnOff(player, true, "am2.flight.receivedEnded");
				return;
			}
			d.setInteger(RECEIVED, received);
		}

		int free = d.getInteger(FREE);
		if (free > 0) d.setInteger(FREE, free - 1);

		if (player.capabilities.isCreativeMode || !player.capabilities.isFlying) return;

		checkSpeed(player, d);
		// Touching the ground with Flight on costs nothing (wings folded).
		if (player.onGround || free > 0 || now % FlightRules.PAY_INTERVAL != 0) return;

		ExtendedProperties props = ExtendedProperties.For(player);
		double seconds = FlightRules.fullBarSeconds(props.getMagicLevel(),
				AMCore.config.getFlightFullBarSecondsMin(), AMCore.config.getFlightFullBarSecondsMax());
		float cost = FlightRules.payment(props.getMaxMana(), seconds, FlightRules.PAY_INTERVAL);
		float mana = props.getCurrentMana();
		if (mana <= cost){
			props.setCurrentMana(0);
			turnOff(player, true, "am2.flight.noMana");
		}else{
			props.setCurrentMana(mana - cost);
		}
	}

	/**
	 * Server check of the client's limiter: compares where the player is with where it was about a
	 * second (real time) ago. Several windows in a row above the tolerated cap pull it back.
	 */
	private static void checkSpeed(EntityPlayerMP player, NBTTagCompound d){
		long nowNs = System.nanoTime();
		if (!d.hasKey(WATCH) || d.getCompoundTag(WATCH).getInteger("dim") != player.dimension){
			startWindow(d, player, nowNs, 0);
			return;
		}
		NBTTagCompound w = d.getCompoundTag(WATCH);
		double seconds = (nowNs - w.getLong("ns")) / 1.0e9D;
		if (seconds < 1.0D) return;

		double dx = player.posX - w.getDouble("x"), dz = player.posZ - w.getDouble("z");
		double dy = Math.abs(player.posY - w.getDouble("y"));
		// never stricter than the configured cap, so a Speed potion running out inside the window is not punished
		net.minecraft.potion.PotionEffect speed = player.getActivePotionEffect(net.minecraft.potion.Potion.moveSpeed);
		double boost = Math.max(1.0D, FlightRules.speedFactor(speed == null ? 0 : speed.getAmplifier() + 1));
		boolean fast = FlightRules.tooFast(Math.sqrt(dx * dx + dz * dz), seconds, AMCore.config.getFlightMaxHorizontalSpeed() * boost, SERVER_TOLERANCE)
				|| FlightRules.tooFast(dy, seconds, AMCore.config.getFlightMaxVerticalSpeed() * boost, SERVER_TOLERANCE);
		int strikes = fast ? w.getInteger("strikes") + 1 : 0;
		if (strikes >= SERVER_STRIKES){
			player.setPositionAndUpdate(w.getDouble("x"), w.getDouble("y"), w.getDouble("z"));
			player.motionX = player.motionY = player.motionZ = 0;
			am2.LogHelper.warn("AM2.5 Flight: %s flew above the speed cap for %ds; pulled back",
					player.getCommandSenderName(), strikes);
			strikes = 0;
		}
		startWindow(d, player, nowNs, strikes);
	}

	private static void startWindow(NBTTagCompound d, EntityPlayer player, long nowNs, int strikes){
		NBTTagCompound w = new NBTTagCompound();
		w.setDouble("x", player.posX);
		w.setDouble("y", player.posY);
		w.setDouble("z", player.posZ);
		w.setInteger("dim", player.dimension);
		w.setLong("ns", nowNs);
		w.setInteger("strikes", strikes);
		d.setTag(WATCH, w);
	}

	/** Event subscribers, kept in their own class so the state helpers stay static. */
	public static final class FlightToggleEvents {
		/**
		 * Server tick, not PlayerTickEvent: on a server the player tick runs when movement packets
		 * arrive (sometimes two in one tick, sometimes none), which would skip or double payments.
		 */
		@SubscribeEvent
		public void onServerTick(TickEvent.ServerTickEvent event){
			if (event.phase != TickEvent.Phase.END) return;
			net.minecraft.server.MinecraftServer server = net.minecraft.server.MinecraftServer.getServer();
			if (server == null || server.getConfigurationManager() == null) return;
			for (Object o : server.getConfigurationManager().playerEntityList.toArray()){
				if (!(o instanceof EntityPlayerMP)) continue;
				serverTick((EntityPlayerMP)o);
				WingSync.tick((EntityPlayerMP)o);
			}
		}

		@SubscribeEvent
		public void onStartTracking(net.minecraftforge.event.entity.player.PlayerEvent.StartTracking event){
			if (event.entityPlayer instanceof EntityPlayerMP && event.target instanceof EntityPlayer)
				WingSync.startTracking((EntityPlayerMP)event.entityPlayer, (EntityPlayer)event.target);
		}

		@SubscribeEvent
		public void onLogin(PlayerEvent.PlayerLoggedInEvent event){
			resync(event.player);
		}

		@SubscribeEvent
		public void onDimension(PlayerEvent.PlayerChangedDimensionEvent event){
			resync(event.player);
		}

		@SubscribeEvent
		public void onRespawn(PlayerEvent.PlayerRespawnEvent event){
			resync(event.player);
		}

		@SubscribeEvent
		public void onDeath(LivingDeathEvent event){
			if (event.entityLiving instanceof EntityPlayer && !event.entityLiving.worldObj.isRemote
					&& isOn(event.entityLiving))
				turnOff((EntityPlayer)event.entityLiving, false, null);
		}

		private static void resync(EntityPlayer player){
			if (!(player instanceof EntityPlayerMP)) return;
			if (isOn(player)){
				data(player).removeTag(WATCH);
				grant(player);
				goOnFlying((EntityPlayerMP)player);
			}else{
				sendState((EntityPlayerMP)player);
			}
			WingSync.resync((EntityPlayerMP)player);
		}
	}
}

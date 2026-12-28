package am2.worldgen.orathion;

import am2.AMCore;
import am2.cinematics.ritual.FriendRole;
import am2.LogHelper;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.DamageSource;
import net.minecraft.world.Teleporter;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.event.entity.player.PlayerDropsEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.ExplosionEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Orathion's place: where things are, who goes in and how everyone goes home.
 * <p>
 * The same stage repeats every {@link #SLOT_SIZE} blocks along x, so each group of players has a
 * slot of its own. Orathion looks to +z, at the disc. Everything here runs on the server thread.
 */
public final class OrathionRealm {
	/** Where a player's feet are, on the disc. */
	public static final int FLOOR_Y = 80;
	public static final int ARENA_RADIUS = 45;
	public static final int SLOT_SIZE = 2048;
	/** Players arrive here, counted from the centre, looking at Orathion. */
	public static final int ENTRY_Z = 28;
	/** Under this the clouds give the player back to the disc. */
	public static final int FALL_Y = 38;

	private static final int BOSS_Y = 40, BOSS_Z = -110;
	private static final int LEASH = 260, SAFE_TICKS = 100;
	private static final String HOME = "am2OrathionHome";

	/** Players who have just arrived cannot be hurt until this tick of the server. */
	private static final Map<UUID, Integer> SAFE = new HashMap<UUID, Integer>();
	/** Players to send home on the next tick: a change of dimension inside an event breaks the game. */
	private static final List<UUID> GOING_HOME = new ArrayList<UUID>();
	/** Pieces of the islands to look at after someone goes in, a few on each tick: {slot, chunk x, chunk z}. */
	private static final ArrayDeque<int[]> REPAIRS = new ArrayDeque<int[]>();
	private static boolean ready;

	private OrathionRealm(){
	}

	/** Called once, while the game starts. */
	public static void register(){
		int id = dimension();
		if (DimensionManager.isDimensionRegistered(id) || !DimensionManager.registerProviderType(id, OrathionWorldProvider.class, false)){
			LogHelper.error("Dimension %d already belongs to another mod: Orathion's place is closed. Change OrathionDimensionID in AM2.cfg, on the server and on every client.", id);
			return;
		}
		DimensionManager.registerDimension(id, id);
		ready = true;
		Events events = new Events();
		MinecraftForge.EVENT_BUS.register(events);
		MinecraftForge.EVENT_BUS.register(new am2.bosses.orathion.fight.OrathionWeapons());
		FMLCommonHandler.instance().bus().register(events);
	}

	// ---------------------------------------------------------------- where things are

	public static int dimension(){
		return AMCore.config.getOrathionDimensionID();
	}

	public static boolean isRealm(World world){
		return ready && world != null && world.provider.dimensionId == dimension();
	}

	public static int centerX(int slot){
		return slot * SLOT_SIZE;
	}

	/** The slot a place belongs to. */
	public static int slotOf(double x){
		return (int)Math.floor(x / SLOT_SIZE + .5);
	}

	/** Orathion's feet, with rotationYaw 0. */
	public static double bossX(int slot){
		return centerX(slot);
	}

	public static double bossY(){
		return BOSS_Y;
	}

	public static double bossZ(){
		return BOSS_Z;
	}

	/** Living players inside one slot. */
	public static List<EntityPlayerMP> playersIn(int slot){
		List<EntityPlayerMP> inside = new ArrayList<EntityPlayerMP>();
		MinecraftServer server = MinecraftServer.getServer();
		if (!ready || server == null) return inside;
		for (Object o : server.getConfigurationManager().playerEntityList){
			EntityPlayerMP player = (EntityPlayerMP)o;
			if (player.dimension == dimension() && !player.isDead && player.getHealth() > 0 && slotOf(player.posX) == slot) inside.add(player);
		}
		return inside;
	}

	// ---------------------------------------------------------------- going in

	/** Takes the player to an empty slot, with the stage whole again. Returns the slot, or -1 if the place is closed. */
	public static int enter(EntityPlayerMP host){
		WorldServer world = ready ? MinecraftServer.getServer().worldServerForDimension(dimension()) : null;
		if (world == null || host.isDead || host.getHealth() <= 0) return -1;
		int slot = 0;
		while (!playersIn(slot).isEmpty()) slot++;
		loadStage(world, slot);
		for (Object o : new ArrayList<Object>(world.loadedEntityList)){
			Entity entity = (Entity)o;
			if (!(entity instanceof EntityPlayer) && slotOf(entity.posX) == slot) entity.setDead();
		}
		restore(world, slot);
		for (long key : OrathionStage.plan().keys()) REPAIRS.add(new int[] { slot, (int)(key >> 32), (int)key });
		return join(slot, host) ? slot : -1;
	}

	/** Takes one more player to a slot already in use. */
	public static boolean join(int slot, EntityPlayerMP player){
		WorldServer world = ready ? MinecraftServer.getServer().worldServerForDimension(dimension()) : null;
		if (world == null || slot < 0 || player.isDead || player.getHealth() <= 0) return false;
		if (player.dimension == dimension() && slotOf(player.posX) == slot) return true;
		List<EntityPlayerMP> here = playersIn(slot);
		if (here.size() >= 1 + FriendRole.MAX_GUESTS) return false;
		loadStage(world, slot);
		// Fill gaps left by a disconnect instead of stacking two arrivals on the same mark.
		double turn = 0;
		for (int i = 0; i <= FriendRole.MAX_GUESTS; i++){
			int side = (i + 1) / 2 * (i % 2 == 0 ? -1 : 1);
			turn = side * .11;
			double x = centerX(slot) + .5 + Math.sin(turn) * ENTRY_Z, z = Math.cos(turn) * ENTRY_Z + .5;
			boolean clear = true;
			for (EntityPlayerMP other : here) if (Math.hypot(x - other.posX, z - other.posZ) < 1.3) clear = false;
			if (clear) break;
		}
		if (player.dimension != dimension()) rememberHome(player);
		SAFE.put(player.getUniqueID(), MinecraftServer.getServer().getTickCounter() + SAFE_TICKS);
		travel(player, world, centerX(slot) + .5 + Math.sin(turn) * ENTRY_Z, FLOOR_Y, Math.cos(turn) * ENTRY_Z + .5, 180, -12);
		return true;
	}

	/** Takes the player back to where they came from. Safe to call twice, or for someone who is not there. */
	public static void leave(EntityPlayerMP player){
		if (!isRealm(player.worldObj)) return;
		if (player.isDead || player.getHealth() <= 0) return; // They go home when they are born again.
		sendHome(player);
	}

	/** The part of the stage where scenes happen, ready before anyone sees it. */
	private static void loadStage(WorldServer world, int slot){
		int middle = centerX(slot) >> 4;
		for (int x = -4; x <= 4; x++)
			for (int z = -4; z <= 4; z++) world.theChunkProviderServer.loadChunk(middle + x, z);
	}

	/** Puts the disc back together and takes away what was left on it. */
	public static void restore(World world, int slot){
		OrathionStage plan = OrathionStage.plan();
		int reach = ARENA_RADIUS + 4, x0 = centerX(slot);
		for (int x = -reach; x <= reach; x++)
			for (int z = -reach; z <= reach; z++)
				for (int y = OrathionStage.BOTTOM; y <= OrathionStage.CLEAR_Y; y++) restoreBlock(world, plan, x0, x, y, z);
	}

	/** The same for one chunk of the islands around. */
	private static void restoreChunk(World world, int[] piece){
		OrathionStage plan = OrathionStage.plan();
		int x0 = piece[1] << 4, z0 = piece[2] << 4, middle = centerX(piece[0]);
		for (int x = x0; x < x0 + 16; x++)
			for (int z = z0; z < z0 + 16; z++)
				for (int y = OrathionStage.BOTTOM; y < OrathionStage.TOP; y++) restoreBlock(world, plan, middle, x, y, z);
	}

	private static void restoreBlock(World world, OrathionStage plan, int middle, int x, int y, int z){
		byte id = plan.get(x, y, z);
		if (world.getBlock(middle + x, y, z) != OrathionStage.block(id) || world.getBlockMetadata(middle + x, y, z) != OrathionStage.meta(id))
			world.setBlock(middle + x, y, z, OrathionStage.block(id), OrathionStage.meta(id), 2);
	}

	// ---------------------------------------------------------------- going home

	private static NBTTagCompound kept(EntityPlayer player){
		NBTTagCompound data = player.getEntityData();
		if (!data.hasKey(EntityPlayer.PERSISTED_NBT_TAG)) data.setTag(EntityPlayer.PERSISTED_NBT_TAG, new NBTTagCompound());
		return data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
	}

	private static void rememberHome(EntityPlayerMP player){
		NBTTagCompound home = new NBTTagCompound();
		home.setInteger("dim", player.dimension);
		home.setDouble("x", player.posX);
		home.setDouble("y", player.posY);
		home.setDouble("z", player.posZ);
		home.setFloat("yaw", player.rotationYaw);
		home.setFloat("pitch", player.rotationPitch);
		kept(player).setTag(HOME, home);
	}

	/** The world the player came from, or null if there is no way back to it. */
	private static WorldServer homeWorld(NBTTagCompound home){
		int id = home.getInteger("dim");
		return id != dimension() && DimensionManager.isDimensionRegistered(id) ? MinecraftServer.getServer().worldServerForDimension(id) : null;
	}

	private static void sendHome(EntityPlayerMP player){
		NBTTagCompound home = kept(player).getCompoundTag(HOME);
		kept(player).removeTag(HOME);
		WorldServer world = home.hasNoTags() ? null : homeWorld(home);
		SAFE.put(player.getUniqueID(), MinecraftServer.getServer().getTickCounter() + SAFE_TICKS);
		if (world != null){
			travel(player, world, home.getDouble("x"), home.getDouble("y"), home.getDouble("z"), home.getFloat("yaw"), home.getFloat("pitch"));
		}else if (isRealm(player.worldObj)){
			WorldServer first = MinecraftServer.getServer().worldServerForDimension(0);
			net.minecraft.util.ChunkCoordinates spawn = first.getSpawnPoint();
			travel(player, first, spawn.posX + .5, first.getTopSolidOrLiquidBlock(spawn.posX, spawn.posZ) + .1, spawn.posZ + .5, 0, 0);
		}
	}

	private static void travel(EntityPlayerMP player, final WorldServer world, final double x, final double y, final double z, final float yaw, final float pitch){
		player.mountEntity(null);
		if (player.riddenByEntity != null) player.riddenByEntity.mountEntity(null);
		if (player.isPlayerSleeping()) player.wakeUpPlayer(true, true, false);
		player.closeScreen();
		int from = player.dimension;
		if (from != world.provider.dimensionId){
			player.mcServer.getConfigurationManager().transferPlayerToDimension(player, world.provider.dimensionId, new Teleporter(world) {
				@Override
				public void placeInPortal(Entity entity, double oldX, double oldY, double oldZ, float oldYaw){
					entity.setLocationAndAngles(x, y, z, yaw, pitch);
				}

				@Override
				public boolean placeInExistingPortal(Entity entity, double oldX, double oldY, double oldZ, float oldYaw){
					return false;
				}

				@Override
				public void removeStalePortalLocations(long time){
				}
			});
			// The game does not put in the new world who comes from the End.
			if (from == 1 && !world.loadedEntityList.contains(player)){
				player.setLocationAndAngles(x, y, z, yaw, pitch);
				world.spawnEntityInWorld(player);
				world.updateEntityWithOptionalForce(player, false);
			}
		}
		player.playerNetServerHandler.setPlayerLocation(x, y, z, yaw, pitch);
		player.motionX = player.motionY = player.motionZ = 0;
		player.fallDistance = 0;
	}

	// ---------------------------------------------------------------- the rules of the place

	public static final class Events {
		@SubscribeEvent
		public void tick(TickEvent.ServerTickEvent event){
			if (event.phase != TickEvent.Phase.END) return;
			int now = MinecraftServer.getServer().getTickCounter();
			for (Iterator<Integer> times = SAFE.values().iterator(); times.hasNext(); ){
				int until = times.next();
				// The counter starts again with another world.
				if (now > until || until - now > SAFE_TICKS) times.remove();
			}
			WorldServer realm = REPAIRS.isEmpty() && now % 10 != 0 ? null : DimensionManager.getWorld(dimension());
			if (realm == null && !REPAIRS.isEmpty()) REPAIRS.clear();
			for (int i = 0; i < 3 && !REPAIRS.isEmpty(); i++) restoreChunk(realm, REPAIRS.poll());
			if (realm != null && now % 10 == 0) catchItems(realm);
			if (GOING_HOME.isEmpty()) return;
			List<UUID> going = new ArrayList<UUID>(GOING_HOME);
			GOING_HOME.clear();
			for (Object o : new ArrayList<Object>(MinecraftServer.getServer().getConfigurationManager().playerEntityList)){
				EntityPlayerMP player = (EntityPlayerMP)o;
				if (going.contains(player.getUniqueID()) && player.getHealth() > 0) sendHome(player);
			}
		}

		/** What falls from a player's hand comes back to the disc too. */
		private void catchItems(WorldServer realm){
			for (Object o : new ArrayList<Object>(realm.loadedEntityList)){
				if (!(o instanceof EntityItem) || ((EntityItem)o).posY >= FALL_Y) continue;
				EntityItem item = (EntityItem)o;
				item.setPosition(centerX(slotOf(item.posX)) + .5, FLOOR_Y + .5, ENTRY_Z + .5);
				item.motionX = item.motionY = item.motionZ = 0;
			}
		}

		/** Falling costs a fifth of the health and never kills. */
		@SubscribeEvent
		public void playerTick(TickEvent.PlayerTickEvent event){
			if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP) || !isRealm(event.player.worldObj)) return;
			EntityPlayerMP player = (EntityPlayerMP)event.player;
			if (player.getHealth() <= 0) return;
			int slot = slotOf(player.posX);
			double x = player.posX - centerX(slot);
			boolean fell = player.posY < FALL_Y;
			if (!fell && x * x + player.posZ * player.posZ < LEASH * LEASH) return;
			travel(player, (WorldServer)player.worldObj, centerX(slot) + .5, FLOOR_Y, ENTRY_Z + .5, 180, -12);
			SAFE.put(player.getUniqueID(), MinecraftServer.getServer().getTickCounter() + 40);
			player.worldObj.playSoundAtEntity(player, "arsmagica2:orathion.fall", 1, 1);
			if (fell && !player.capabilities.disableDamage) player.setHealth(Math.max(1, player.getHealth() - .2F * player.getMaxHealth()));
		}

		@SubscribeEvent(priority = EventPriority.HIGHEST)
		public void attacked(LivingAttackEvent event){
			if (event.entity instanceof EntityPlayerMP && event.source != DamageSource.outOfWorld && SAFE.containsKey(event.entity.getUniqueID())) event.setCanceled(true);
		}

		@SubscribeEvent
		public void broken(BlockEvent.BreakEvent event){
			if (isRealm(event.world) && (event.getPlayer() == null || !event.getPlayer().capabilities.isCreativeMode)) event.setCanceled(true);
		}

		@SubscribeEvent
		public void placed(BlockEvent.PlaceEvent event){
			if (isRealm(event.world) && !event.player.capabilities.isCreativeMode) event.setCanceled(true);
		}

		@SubscribeEvent
		public void bucket(FillBucketEvent event){
			if (isRealm(event.world) && !event.entityPlayer.capabilities.isCreativeMode) event.setCanceled(true);
		}

		/** Explosions hurt, but the place only breaks where the fight itself says so. */
		@SubscribeEvent
		public void exploded(ExplosionEvent.Detonate event){
			if (isRealm(event.world)) event.getAffectedBlocks().clear();
		}

		/** Someone who died somewhere else is not sent to an old address. */
		@SubscribeEvent
		public void died(LivingDeathEvent event){
			if (event.entity instanceof EntityPlayerMP && !isRealm(event.entity.worldObj)) kept((EntityPlayerMP)event.entity).removeTag(HOME);
		}

		/** What a dead player drops waits where they came from, and not in a place they may never see again. */
		@SubscribeEvent(priority = EventPriority.LOWEST)
		public void drops(PlayerDropsEvent event){
			if (!isRealm(event.entity.worldObj)) return;
			NBTTagCompound home = kept(event.entityPlayer).getCompoundTag(HOME);
			WorldServer world = home.hasNoTags() ? null : homeWorld(home);
			if (world == null) return;
			world.theChunkProviderServer.loadChunk((int)Math.floor(home.getDouble("x")) >> 4, (int)Math.floor(home.getDouble("z")) >> 4);
			for (Iterator<EntityItem> items = event.drops.iterator(); items.hasNext(); ){
				EntityItem old = items.next();
				EntityItem item = new EntityItem(world, home.getDouble("x"), home.getDouble("y") + .5, home.getDouble("z"), old.getEntityItem());
				item.motionX = item.motionY = item.motionZ = 0;
				item.delayBeforeCanPickup = 10;
				if (world.spawnEntityInWorld(item)) items.remove();
			}
		}

		@SubscribeEvent
		public void bornAgain(PlayerEvent.PlayerRespawnEvent event){
			if (kept(event.player).hasKey(HOME)) GOING_HOME.add(event.player.getUniqueID());
		}

		/** Who comes back to the game in the middle of nothing goes home; who still has friends there stays. */
		@SubscribeEvent
		public void login(PlayerEvent.PlayerLoggedInEvent event){
			if (!(event.player instanceof EntityPlayerMP)) return;
			if (isRealm(event.player.worldObj)){
				List<EntityPlayerMP> friends = playersIn(slotOf(event.player.posX));
				friends.remove(event.player);
				if (friends.isEmpty()) GOING_HOME.add(event.player.getUniqueID());
			}
		}

		/** Left by some other way: the road home is no longer needed. */
		@SubscribeEvent
		public void changed(PlayerEvent.PlayerChangedDimensionEvent event){
			if (event.fromDim == dimension()) kept(event.player).removeTag(HOME);
		}
	}
}

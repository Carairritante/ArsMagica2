package am2.spell.phase;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import am2.AMCore;
import am2.buffs.BuffList;
import am2.playerextensions.ExtendedProperties;
import am2.spell.ClaimGuard;
import am2.spell.flight.FlightPhysics;
import am2.spell.flight.FlightToggle;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerChangedDimensionEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedOutEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.living.LivingAttackEvent;

/**
 * Prototype: a player walks through walls. The server never changes a block: it keeps a set of positions that
 * are not solid for that one player (see {@link am2.preloader.PhaseCollisionTransformer}) and tells the clients,
 * which hide those blocks locally while the mode lasts.
 */
public final class Phasing {
	public static final int DURATION_TICKS = 400;
	private static final double OPEN_RADIUS = 2.3D, KEEP_RADIUS = 3.0D;
	/** Walking, blocks topping out within step height of the feet are floor and stay. */
	static final double STEP = 0.6D;
	/**
	 * Flying with the wings there is no floor: a bubble around the player opens in every direction, and the way
	 * opens far ahead, enough to cover a server's latency at full speed, in a tube along the camera and along the
	 * motion. A position stays open a few ticks after leaving them. Ending the flight brings the floor back.
	 */
	private static final double AHEAD_MIN = 6.0D, AHEAD_PER_SPEED = 12.0D, AHEAD_MAX = 22.0D, TUBE_RADIUS = 2.2D, BUBBLE_RADIUS = 3.5D;
	private static final int LINGER = 8;
	/** Claim answers of the current update, by chunk: claims are per chunk and the tube asks a lot. */
	private static final Map<Long, Boolean> CLAIMS = new HashMap<Long, Boolean>();
	/** Lowest layer of the world of the current update. */
	private static int floorY;
	/** Ticks between closing a position and resending the real block, so the closing animation can finish. */
	private static final int RESYNC_DELAY = 15;

	private static final Map<UUID, State> STATES = new HashMap<UUID, State>();
	private static final List<Resync> RESYNCS = new ArrayList<Resync>();

	private static final class State {
		EntityPlayerMP player;
		int dimension, ticksLeft = DURATION_TICKS, age;
		/** Turned on by the Arcane Passage spell: no time limit, a little mana every second instead. */
		boolean spell;
		Set<ChunkPosition> open = new HashSet<ChunkPosition>();
		double freeX, freeY, freeZ;
		double lastX, lastY, lastZ, speedX, speedY, speedZ;
		boolean unsent, wasFlying, announced;
		final Map<ChunkPosition, Integer> lingering = new HashMap<ChunkPosition, Integer>();
	}

	private static final class Resync {
		final World world;
		final ChunkPosition at;
		int ticks = RESYNC_DELAY;

		Resync(World world, ChunkPosition at){
			this.world = world;
			this.at = at;
		}
	}

	/** Whether the passage is on for this entity (server side only: the clients only know what is open). */
	public static boolean isOn(Entity entity){
		return entity != null && !STATES.isEmpty() && STATES.containsKey(entity.getUniqueID());
	}

	/** The Arcane Passage spell: on until switched off, until the mana is gone, or until death or leaving the dimension. */
	public static boolean castToggle(EntityPlayerMP player){
		if (isOn(player)){
			stop(STATES.get(player.getUniqueID()), true);
			return false;
		}
		if (!begin(player, true)) return false;
		return true;
	}

	/** Returns true when the mode is now on (the timed one of the command). */
	public static boolean toggle(EntityPlayerMP player){
		State state = STATES.get(player.getUniqueID());
		if (state != null){
			stop(state, true);
			return false;
		}
		return begin(player, false);
	}

	private static boolean begin(EntityPlayerMP player, boolean spell){
		if (player.ridingEntity != null || player.isDead || player.getHealth() <= 0) return false;
		State state = new State();
		state.spell = spell;
		state.player = player;
		state.dimension = player.dimension;
		state.freeX = player.posX;
		state.freeY = player.boundingBox.minY;
		state.freeZ = player.posZ;
		state.lastX = player.posX;
		state.lastY = player.posY;
		state.lastZ = player.posZ;
		STATES.put(player.getUniqueID(), state);
		update(state);
		return true;
	}

	public static void reset(){
		STATES.clear();
		RESYNCS.clear();
	}

	/** Called from World.getCollidingBoundingBoxes: drops the boxes this player may walk through. */
	@SuppressWarnings({"unchecked", "rawtypes"})
	public static List filter(List boxes, Object world, Object entity){
		if (STATES.isEmpty() || !(entity instanceof EntityPlayerMP) || ((World)world).isRemote) return boxes;
		State state = STATES.get(((Entity)entity).getUniqueID());
		if (state == null || state.player != entity) return boxes;
		for (Iterator<AxisAlignedBB> it = boxes.iterator(); it.hasNext(); ){
			AxisAlignedBB box = it.next();
			if (state.open.contains(new ChunkPosition(MathHelper.floor_double((box.minX + box.maxX) / 2),
					MathHelper.floor_double(box.minY + 0.001D), MathHelper.floor_double((box.minZ + box.maxZ) / 2)))) it.remove();
		}
		return boxes;
	}

	/** The world's lowest layer: 0, or below it with AkashicBellow. Found by name, the mod is optional. */
	private static int lowestLayer(World world){
		try{
			return (Integer)Class.forName("com.akashiic.bellow.api.BellowAPI").getMethod("getMinY", World.class).invoke(null, world);
		}catch (Throwable absent){
			return 0;
		}
	}

	private static boolean passable(EntityPlayerMP player, int x, int y, int z, double floorTop){
		World world = player.worldObj;
		// the lowest layer stays: under it is the void
		if (y <= floorY || y > 255 || !world.blockExists(x, y, z)) return false;
		Block block = world.getBlock(x, y, z);
		if (block.getMaterial() == Material.air || block.getBlockHardness(world, x, y, z) < 0
				|| block.hasTileEntity(world.getBlockMetadata(x, y, z))) return false;
		AxisAlignedBB box = block.getCollisionBoundingBoxFromPool(world, x, y, z);
		// the floor stays (flying passes no floor at all)
		if (box == null || box.maxY <= floorTop) return false;
		MinecraftServer server = MinecraftServer.getServer();
		return server != null && world.canMineBlock(player, x, y, z) && !server.isBlockProtected(world, x, y, z, player)
				&& !claimed(player, x, y, z);
	}

	private static boolean claimed(EntityPlayerMP player, int x, int y, int z){
		Long chunk = (long)(x >> 4) << 32 | (z >> 4) & 0xFFFFFFFFL;
		Boolean known = CLAIMS.get(chunk);
		if (known == null) CLAIMS.put(chunk, known = ClaimGuard.isForeignClaim(player.worldObj, x, y, z, player));
		return known;
	}

	/** In the air on AM2's wings. */
	private static boolean flying(EntityPlayerMP player){
		return player.capabilities.isFlying && (FlightToggle.isOn(player) || player.isPotionActive(BuffList.flight.id));
	}

	/** Movement packets arrive unevenly on a server, so the speed is smoothed. Blocks per tick. */
	private static double measureSpeed(State state){
		EntityPlayerMP player = state.player;
		double dx = player.posX - state.lastX, dy = player.posY - state.lastY, dz = player.posZ - state.lastZ;
		state.lastX = player.posX;
		state.lastY = player.posY;
		state.lastZ = player.posZ;
		if (dx * dx + dy * dy + dz * dz > 64.0D) dx = dy = dz = 0; // a teleport
		state.speedX = (state.speedX + dx) / 2;
		state.speedY = (state.speedY + dy) / 2;
		state.speedZ = (state.speedZ + dz) / 2;
		return Math.sqrt(state.speedX * state.speedX + state.speedY * state.speedY + state.speedZ * state.speedZ);
	}

	private static void tube(EntityPlayerMP player, double[] direction, double length, double radius,
			Set<ChunkPosition> seen, Set<ChunkPosition> wanted){
		double feet = player.boundingBox.minY;
		for (double along = 0; along <= length; along += 1.0D){
			double cx = player.posX + direction[0] * along, cy = feet + 0.9D + direction[1] * along, cz = player.posZ + direction[2] * along;
			for (int x = MathHelper.floor_double(cx - radius); x <= MathHelper.floor_double(cx + radius); x++)
				for (int y = MathHelper.floor_double(cy - radius); y <= MathHelper.floor_double(cy + radius); y++)
					for (int z = MathHelper.floor_double(cz - radius); z <= MathHelper.floor_double(cz + radius); z++){
						double dx = x + 0.5D - cx, dy = y + 0.5D - cy, dz = z + 0.5D - cz;
						if (dx * dx + dy * dy + dz * dz > radius * radius) continue;
						ChunkPosition at = new ChunkPosition(x, y, z);
						if (seen.add(at) && passable(player, x, y, z, Double.NEGATIVE_INFINITY)) wanted.add(at);
					}
		}
	}

	private static Set<ChunkPosition> openAhead(State state, double speed){
		EntityPlayerMP player = state.player;
		double length = Math.min(AHEAD_MAX, AHEAD_MIN + speed * AHEAD_PER_SPEED);
		Set<ChunkPosition> wanted = new HashSet<ChunkPosition>();
		Set<ChunkPosition> seen = new HashSet<ChunkPosition>();
		tube(player, new double[3], 0, BUBBLE_RADIUS, seen, wanted);
		tube(player, FlightPhysics.look(player.rotationYaw, player.rotationPitch), length, TUBE_RADIUS, seen, wanted);
		if (speed > 0.15D)
			tube(player, new double[]{state.speedX / speed, state.speedY / speed, state.speedZ / speed}, length, TUBE_RADIUS, seen, wanted);

		for (ChunkPosition at : state.open)
			if (!state.lingering.containsKey(at)) state.lingering.put(at, LINGER);
		for (Iterator<Map.Entry<ChunkPosition, Integer>> it = state.lingering.entrySet().iterator(); it.hasNext(); ){
			Map.Entry<ChunkPosition, Integer> entry = it.next();
			if (wanted.contains(entry.getKey())) continue;
			if (entry.getValue() <= 1) it.remove();
			else entry.setValue(entry.getValue() - 1);
		}
		for (ChunkPosition at : wanted) state.lingering.put(at, LINGER);
		return new HashSet<ChunkPosition>(state.lingering.keySet());
	}

	private static void update(State state){
		EntityPlayerMP player = state.player;
		double feet = player.boundingBox.minY;
		double speed = measureSpeed(state);
		boolean flying = flying(player);
		CLAIMS.clear();
		floorY = lowestLayer(player.worldObj);
		Set<ChunkPosition> next;
		if (flying){
			next = openAhead(state, speed);
		}else{
			state.lingering.clear();
			next = openAround(state, feet, state.wasFlying);
		}
		state.unsent |= flying != state.wasFlying; // the bubble follows the flight even with nothing to open
		state.wasFlying = flying;
		state.unsent |= !next.equals(state.open);
		for (ChunkPosition at : state.open)
			if (!next.contains(at)) RESYNCS.add(new Resync(player.worldObj, at));
		state.open = next;
		// the flight tube changes every tick and is long: every other tick is enough
		if (state.unsent && (!flying || state.age % 2 == 0) || state.age % 20 == 0){
			PhaseSync.send(player, next, flying, !state.announced);
			state.announced = true;
			state.unsent = false;
		}
		if (!stuck(player)){
			state.freeX = player.posX;
			state.freeY = feet;
			state.freeZ = player.posZ;
		}
	}

	/** @param landing the flight has just ended: what is floor from here closes at once */
	private static Set<ChunkPosition> openAround(State state, double feet, boolean landing){
		EntityPlayerMP player = state.player;
		int base = MathHelper.floor_double(feet + 0.001D);
		Set<ChunkPosition> next = new HashSet<ChunkPosition>();
		for (ChunkPosition at : state.open)
			if (distanceSq(player, at.chunkPosX, at.chunkPosZ) <= KEEP_RADIUS * KEEP_RADIUS
					&& at.chunkPosY >= base - 1 && at.chunkPosY <= base + 2
					&& !(landing && at.chunkPosY + 1 <= feet + STEP)) next.add(at);
		for (int x = MathHelper.floor_double(player.posX - OPEN_RADIUS); x <= MathHelper.floor_double(player.posX + OPEN_RADIUS); x++)
			for (int z = MathHelper.floor_double(player.posZ - OPEN_RADIUS); z <= MathHelper.floor_double(player.posZ + OPEN_RADIUS); z++){
				if (distanceSq(player, x, z) > OPEN_RADIUS * OPEN_RADIUS) continue;
				for (int y = base; y <= base + 2; y++){
					ChunkPosition at = new ChunkPosition(x, y, z);
					if (!next.contains(at) && passable(player, x, y, z, feet + STEP)) next.add(at);
				}
			}
		return next;
	}

	/** One second of the spell, from the caster's own mana bar only. False when it cannot be paid. */
	private static boolean pay(State state){
		EntityPlayerMP player = state.player;
		if (player.capabilities.isCreativeMode || AMCore.config == null) return true;
		ExtendedProperties props = ExtendedProperties.For(player);
		float cost = (float)AMCore.config.passageManaPerSecond();
		if (cost <= 0) return true;
		if (props.getCurrentMana() < cost) return false;
		props.setCurrentMana(props.getCurrentMana() - cost);
		return true;
	}

	private static double distanceSq(Entity player, int x, int z){
		double dx = x + 0.5D - player.posX, dz = z + 0.5D - player.posZ;
		return dx * dx + dz * dz;
	}

	/** Inside a block, ignoring the phase set (this query does not pass through the hook). */
	private static boolean stuck(EntityPlayerMP player){
		return !player.worldObj.func_147461_a(player.boundingBox.contract(0.01D, 0.01D, 0.01D)).isEmpty();
	}

	private static void stop(State state, boolean unstick){
		EntityPlayerMP player = state.player;
		STATES.remove(player.getUniqueID());
		if (unstick && player.dimension == state.dimension && stuck(player)){
			player.setPositionAndUpdate(state.freeX, state.freeY + 0.05D, state.freeZ);
			player.fallDistance = 0;
		}
		for (ChunkPosition at : state.open) RESYNCS.add(new Resync(player.worldObj, at));
		state.open = new HashSet<ChunkPosition>();
		PhaseSync.sendEnd(player, state.dimension, state.lastX, state.lastY, state.lastZ);
	}

	@SubscribeEvent
	public void onServerTick(TickEvent.ServerTickEvent event){
		if (event.phase != TickEvent.Phase.END) return;
		for (State state : new ArrayList<State>(STATES.values())){
			EntityPlayerMP player = state.player;
			if (player.isDead || player.getHealth() <= 0 || player.dimension != state.dimension || player.ridingEntity != null){
				stop(state, false);
			}else if (state.spell){
				if (++state.age % 20 == 0 && !pay(state)){
					stop(state, true);
					player.addChatMessage(new ChatComponentTranslation("am2.passage.ended"));
				}else if (STATES.get(player.getUniqueID()) == state){
					update(state);
				}
			}else if (--state.ticksLeft <= 0){
				stop(state, true);
				player.addChatMessage(new ChatComponentText("Travessia encerrada."));
			}else{
				state.age++;
				update(state);
			}
		}
		for (Iterator<Resync> it = RESYNCS.iterator(); it.hasNext(); ){
			Resync resync = it.next();
			if (--resync.ticks > 0) continue;
			resync.world.markBlockForUpdate(resync.at.chunkPosX, resync.at.chunkPosY, resync.at.chunkPosZ);
			it.remove();
		}
	}

	@SubscribeEvent
	public void onLogout(PlayerLoggedOutEvent event){
		State state = STATES.get(event.player.getUniqueID());
		if (state != null) stop(state, true);
	}

	@SubscribeEvent
	public void onDimension(PlayerChangedDimensionEvent event){
		State state = STATES.get(event.player.getUniqueID());
		if (state != null) stop(state, false);
	}

	@SubscribeEvent
	public void onSuffocate(LivingAttackEvent event){
		if (event.source == DamageSource.inWall && STATES.containsKey(event.entityLiving.getUniqueID())) event.setCanceled(true);
	}
}

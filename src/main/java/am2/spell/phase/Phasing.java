package am2.spell.phase;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import am2.spell.ClaimGuard;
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
	private static final double OPEN_RADIUS = 2.3D, KEEP_RADIUS = 3.0D, STEP = 0.6D;
	/** Ticks between closing a position and resending the real block, so the closing animation can finish. */
	private static final int RESYNC_DELAY = 15;

	private static final Map<UUID, State> STATES = new HashMap<UUID, State>();
	private static final List<Resync> RESYNCS = new ArrayList<Resync>();

	private static final class State {
		EntityPlayerMP player;
		int dimension, ticksLeft = DURATION_TICKS;
		Set<ChunkPosition> open = new HashSet<ChunkPosition>();
		double freeX, freeY, freeZ;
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

	/** Returns true when the mode is now on. */
	public static boolean toggle(EntityPlayerMP player){
		State state = STATES.get(player.getUniqueID());
		if (state != null){
			stop(state, true);
			return false;
		}
		if (player.ridingEntity != null || player.isDead || player.getHealth() <= 0) return false;
		state = new State();
		state.player = player;
		state.dimension = player.dimension;
		state.freeX = player.posX;
		state.freeY = player.boundingBox.minY;
		state.freeZ = player.posZ;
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

	private static boolean passable(EntityPlayerMP player, int x, int y, int z, double feet){
		World world = player.worldObj;
		if (y < 1 || y > 255 || !world.blockExists(x, y, z)) return false;
		Block block = world.getBlock(x, y, z);
		if (block.getMaterial() == Material.air || block.getBlockHardness(world, x, y, z) < 0
				|| block.hasTileEntity(world.getBlockMetadata(x, y, z))) return false;
		AxisAlignedBB box = block.getCollisionBoundingBoxFromPool(world, x, y, z);
		// whatever tops out within step height of the feet is floor, and the floor stays
		if (box == null || box.maxY <= feet + STEP) return false;
		MinecraftServer server = MinecraftServer.getServer();
		return server != null && world.canMineBlock(player, x, y, z) && !server.isBlockProtected(world, x, y, z, player)
				&& !ClaimGuard.isForeignClaim(world, x, y, z, player);
	}

	private static void update(State state){
		EntityPlayerMP player = state.player;
		double feet = player.boundingBox.minY;
		int base = MathHelper.floor_double(feet + 0.001D);
		Set<ChunkPosition> next = new HashSet<ChunkPosition>();
		for (ChunkPosition at : state.open)
			if (distanceSq(player, at.chunkPosX, at.chunkPosZ) <= KEEP_RADIUS * KEEP_RADIUS
					&& at.chunkPosY >= base - 1 && at.chunkPosY <= base + 2) next.add(at);
		for (int x = MathHelper.floor_double(player.posX - OPEN_RADIUS); x <= MathHelper.floor_double(player.posX + OPEN_RADIUS); x++)
			for (int z = MathHelper.floor_double(player.posZ - OPEN_RADIUS); z <= MathHelper.floor_double(player.posZ + OPEN_RADIUS); z++){
				if (distanceSq(player, x, z) > OPEN_RADIUS * OPEN_RADIUS) continue;
				for (int y = base; y <= base + 2; y++){
					ChunkPosition at = new ChunkPosition(x, y, z);
					if (!next.contains(at) && passable(player, x, y, z, feet)) next.add(at);
				}
			}
		boolean changed = !next.equals(state.open);
		for (ChunkPosition at : state.open)
			if (!next.contains(at)) RESYNCS.add(new Resync(player.worldObj, at));
		state.open = next;
		if (changed || state.ticksLeft % 20 == 0) PhaseSync.send(player, next);
		if (!stuck(player)){
			state.freeX = player.posX;
			state.freeY = feet;
			state.freeZ = player.posZ;
		}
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
		PhaseSync.send(player, state.open);
	}

	@SubscribeEvent
	public void onServerTick(TickEvent.ServerTickEvent event){
		if (event.phase != TickEvent.Phase.END) return;
		for (State state : new ArrayList<State>(STATES.values())){
			EntityPlayerMP player = state.player;
			if (player.isDead || player.getHealth() <= 0 || player.dimension != state.dimension || player.ridingEntity != null){
				stop(state, false);
			}else if (--state.ticksLeft <= 0){
				stop(state, true);
				player.addChatMessage(new ChatComponentText("Travessia encerrada."));
			}else{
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

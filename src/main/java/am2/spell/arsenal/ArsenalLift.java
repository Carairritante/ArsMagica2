package am2.spell.arsenal;

import am2.AMCore;
import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import am2.spell.telekinesis.HeldPlayers;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * The jump of the Arsenal of Kings (server side): while the caster channels, they rise about 22 blocks with the
 * Arcane wing if the sky above is free, hover there, and come down slowly once the spell is cast or cancelled,
 * without a fall. The caster's own game moves its player (ARSENAL_LIFT packet, as the Arcane Hand does with a
 * held player); the server decides, keeps the fall from hurting and the floating from being kicked, and
 * says when it is over.
 */
public final class ArsenalLift {
	/** ARSENAL_LIFT kinds. */
	static final byte END = 0, UP = 1, DOWN = 2;
	/** Ticks between two repeats of what the player's game must do (it ends by itself if it hears nothing). */
	private static final int HEARTBEAT = 10;
	/** Ticks after the end in which a fall still does no harm (the last blocks, a late packet). */
	private static final long GRACE = 100L;

	private static final class Lift {
		final EntityPlayerMP player;
		final int dimension;
		final double goalY;
		int age, downAge, grounded, quiet;
		/** Ticks of hovering left after the cast; -1 while the channel goes on. */
		int hover = -1;
		boolean down;
		byte told = -1;

		Lift(EntityPlayerMP player, double goalY){
			this.player = player;
			this.dimension = player.dimension;
			this.goalY = goalY;
		}
	}

	private static final Map<UUID, Lift> LIFTED = new HashMap<UUID, Lift>();
	/** Tick of this class until which a player who was up still takes no fall damage. */
	private static final Map<UUID, Long> SOFT = new HashMap<UUID, Long>();
	/** Server ticks counted here, for the grace. */
	private static long clock;

	private ArsenalLift(){}

	/** Whether this player shows the Arcane wing because of the jump (WingSync). */
	public static boolean winged(EntityPlayer player){
		return !LIFTED.isEmpty() && LIFTED.containsKey(player.getUniqueID());
	}

	/** Whether a fall of this player is the end of the jump: no damage. */
	public static boolean protectsFall(EntityPlayer player){
		if (LIFTED.isEmpty() && SOFT.isEmpty()) return false;
		if (LIFTED.containsKey(player.getUniqueID())) return true;
		Long until = SOFT.get(player.getUniqueID());
		return until != null && clock <= until;
	}

	/** The channel began: rise if the player stands on the ground, is free to and has sky above. */
	static void begin(EntityPlayerMP player){
		int wanted = AMCore.config.arsenalLiftHeight();
		if (wanted <= 0 || player.playerNetServerHandler == null) return;
		if (player.capabilities.isCreativeMode || player.capabilities.isFlying || !player.onGround || player.ridingEntity != null
				|| player.isInWater() || player.isOnLadder() || player.isDead) return;
		Lift old = LIFTED.remove(player.getUniqueID());
		if (old != null) soften(player);
		int height = ArsenalRules.liftHeight(wanted, freeAbove(player, wanted + 1));
		if (height <= 0) return;
		Lift lift = new Lift(player, player.boundingBox.minY + height);
		LIFTED.put(player.getUniqueID(), lift);
		SOFT.remove(player.getUniqueID());
		send(lift, UP);
	}

	/**
	 * The channel is over. After a cast the caster hovers while the rain falls and then comes down; cancelled or
	 * lost, they come down at once.
	 */
	static void released(EntityPlayerMP player, boolean cast){
		Lift lift = LIFTED.get(player.getUniqueID());
		if (lift == null) return;
		if (cast) lift.hover = ArsenalRules.HOVER_AFTER_FIRE;
		else lift.down = true;
	}

	/** Blocks the player's body can rise from where it is, up to {@code limit}: the first one that collides stops the count. */
	static int freeAbove(EntityPlayerMP player, int limit){
		World world = player.worldObj;
		int free = 0;
		for (int h = 1; h <= limit; h++){
			AxisAlignedBB box = player.boundingBox.getOffsetBoundingBox(0.0D, h, 0.0D);
			if (box.maxY >= world.getHeight() - 1 || !world.getCollidingBoundingBoxes(player, box).isEmpty()) break;
			free = h;
		}
		return free;
	}

	/** One server tick, after the players moved. */
	static void tick(){
		clock++;
		if (LIFTED.isEmpty() && SOFT.isEmpty()) return;
		for (Iterator<Lift> it = LIFTED.values().iterator(); it.hasNext(); ){
			Lift lift = it.next();
			if (step(lift)){
				it.remove();
				finish(lift);
			}
		}
		if (!SOFT.isEmpty() && clock % 100L == 0L){
			for (Iterator<Long> it = SOFT.values().iterator(); it.hasNext(); )
				if (it.next() < clock) it.remove();
		}
	}

	/** @return true when the jump is over for this player */
	private static boolean step(Lift lift){
		EntityPlayerMP player = lift.player;
		if (player.isDead || player.getHealth() <= 0.0F || player.playerNetServerHandler == null || player.dimension != lift.dimension) return true;
		if (player.capabilities.isCreativeMode || player.capabilities.isFlying || player.ridingEntity != null) return true;
		HeldPlayers.support(player);
		lift.age++;
		if (!lift.down){
			if (lift.hover > 0 && --lift.hover == 0) lift.down = true;
			else if (lift.age > ArsenalRules.LIFT_MAX_TICKS) lift.down = true;
		}
		if (lift.down){
			lift.downAge++;
			if (player.isInWater() || player.handleLavaMovement() || player.isOnLadder() || lift.downAge > ArsenalRules.DESCENT_MAX_TICKS) return true;
			// still on the ground it never left (cancelled at once), or landed
			if (player.onGround && lift.downAge > 5){
				if (++lift.grounded >= 3) return true;
			}else{
				lift.grounded = 0;
			}
		}
		byte kind = lift.down ? DOWN : UP;
		if (kind != lift.told || ++lift.quiet >= HEARTBEAT) send(lift, kind);
		return false;
	}

	private static void send(Lift lift, byte kind){
		lift.told = kind;
		lift.quiet = 0;
		if (lift.player.playerNetServerHandler == null) return;
		AMNetHandler.INSTANCE.sendPacketToClientPlayer(lift.player, AMPacketIDs.ARSENAL_LIFT,
				new AMDataWriter().add(kind).add((float)lift.goalY).generate());
	}

	private static void finish(Lift lift){
		EntityPlayerMP player = lift.player;
		if (player.playerNetServerHandler != null){
			soften(player);
			AMNetHandler.INSTANCE.sendPacketToClientPlayer(player, AMPacketIDs.ARSENAL_LIFT,
					new AMDataWriter().add(END).add(0.0F).generate());
		}
	}

	/** No fall damage for a while after the jump. */
	private static void soften(EntityPlayerMP player){
		player.fallDistance = 0.0F;
		SOFT.put(player.getUniqueID(), clock + GRACE);
	}

	/** The player left, died or changed world: the jump is over without a word. */
	public static void forget(EntityPlayer player){
		LIFTED.remove(player.getUniqueID());
		SOFT.remove(player.getUniqueID());
	}

	/** A server world is unloading (leaving a single-player world, stopping the server). */
	static void forgetWorld(World world){
		for (Iterator<Lift> it = LIFTED.values().iterator(); it.hasNext(); )
			if (it.next().player.worldObj == world) it.remove();
		if (LIFTED.isEmpty()) SOFT.clear();
	}
}

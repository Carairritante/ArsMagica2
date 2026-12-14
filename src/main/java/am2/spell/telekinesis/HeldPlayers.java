package am2.spell.telekinesis;

import am2.AMCore;
import am2.buffs.BuffList;
import am2.damage.DamageSourceArcaneHand;
import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import cpw.mods.fml.relauncher.ReflectionHelper;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.AttackEntityEvent;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Players in the Arcane Hand (server side): who may be held, breaking free, the immunity afterwards, and the
 * fall once let go. A held player's own game moves them towards the goal the server sends (TK_HELD); the
 * server only checks and corrects. A player let go falls unhurt; a thrown one takes moderate damage where
 * they hit instead of the fall's.
 */
public final class HeldPlayers {
	/** How long a fall stays protected, and a throw is watched for its impact. */
	private static final int SOFT_TICKS = 200, THROWN_TICKS = 100;

	private static final class Falling {
		EntityPlayerMP player;
		/** Null when only let go; the thrower of a throw. */
		EntityPlayerMP thrower;
		double[] throwDirection;
		double speed;
		float bonus;
		int age, colour;
	}

	private static final Map<UUID, Falling> FALLING = new HashMap<UUID, Falling>();
	/** Server tick before which a player is not held again. */
	private static final Map<UUID, Long> IMMUNE = new HashMap<UUID, Long>();
	private static long clock;
	private static Field floating;
	private static boolean floatingMissing;

	private HeldPlayers(){}

	static boolean mayGrab(EntityPlayerMP caster, EntityPlayer target){
		if (target == caster || !(target instanceof EntityPlayerMP) || target instanceof FakePlayer) return false;
		if (((EntityPlayerMP)target).playerNetServerHandler == null) return false;
		if (target.isDead || target.getHealth() <= 0 || target.ridingEntity != null || target.riddenByEntity != null) return false;
		if (target.capabilities.isCreativeMode || target.capabilities.disableDamage) return false;
		if (target.isPotionActive(BuffList.astralDistortion.id) || target.isPotionActive(BuffList.spellReflect.id)) return false;
		if (isImmune(target)) return false;
		MinecraftServer server = MinecraftServer.getServer();
		boolean pvp = server != null && server.isPVPEnabled();
		boolean sameTeam = caster.getTeam() != null && caster.isOnSameTeam(target);
		HandRules.PlayerMode mode = HandRules.PlayerMode.parse(AMCore.config.telekinesisPlayers());
		if (!HandRules.playerAllowed(mode, pvp, sameTeam, target.isSneaking())) return false;
		// protection mods answer to attacks: whoever may not be hit may not be grabbed
		return !MinecraftForge.EVENT_BUS.post(new AttackEntityEvent(caster, target));
	}

	public static boolean isImmune(EntityPlayer player){
		Long until = IMMUNE.get(player.getUniqueID());
		return until != null && clock < until;
	}

	/** Whether the hold may go on: no creative, no protection gained. Time does not end it, only jumping free. Crouching only starts it. */
	static boolean stillHoldable(EntityPlayerMP target){
		return target.getHealth() > 0 && !target.capabilities.isCreativeMode
				&& !target.capabilities.disableDamage && !target.isPotionActive(BuffList.astralDistortion.id)
				&& target.playerNetServerHandler != null && target.playerNetServerHandler.netManager.isChannelOpen();
	}

	/** While held (or lifted by the Arsenal of Kings): no fall damage building up, no kick for floating. */
	public static void support(EntityPlayerMP player){
		player.fallDistance = 0;
		if (floatingMissing) return;
		try {
			if (floating == null){
				floating = ReflectionHelper.findField(NetHandlerPlayServer.class, "floatingTickCount", "field_147365_f");
			}
			floating.setInt(player.playerNetServerHandler, 0);
		} catch (Exception e){
			floatingMissing = true;
			am2.LogHelper.warn("Arcane Hand: cannot reset the floating counter, set allow-flight=true if held players get kicked: %s", e.toString());
		}
	}

	/** TK_HELD: where the hand wants them, in which dimension the caster is, and the escape so far. */
	static void tell(EntityPlayerMP held, EntityPlayerMP caster, double[] goal, int struggles, long ticksLeft, int colour){
		AMDataWriter writer = new AMDataWriter();
		writer.add(true);
		writer.add(caster.getEntityId());
		writer.add((float)goal[0]);
		writer.add((float)goal[1]);
		writer.add((float)goal[2]);
		writer.add(struggles);
		writer.add((int)Math.max(0, ticksLeft));
		writer.add(colour);
		send(held, writer);
	}

	private static void send(EntityPlayerMP player, AMDataWriter writer){
		if (player.playerNetServerHandler != null) AMNetHandler.INSTANCE.sendPacketToClientPlayer(player, AMPacketIDs.TK_HELD, writer.generate());
	}

	/** The hand opens: the player's game stops moving them, the fall is unhurt and they are immune for a while. */
	static void release(EntityPlayerMP player){
		free(player, false);
		Falling falling = new Falling();
		falling.player = player;
		FALLING.put(player.getUniqueID(), falling);
	}

	/** The fall is unhurt until the ground, with nothing taken from the player (the hand's net). */
	static void cushion(EntityPlayerMP player){
		Falling falling = new Falling();
		falling.player = player;
		FALLING.put(player.getUniqueID(), falling);
	}

	/** Thrown: free at once; the impact is watched. */
	static void thrown(EntityPlayerMP player, EntityPlayerMP thrower, double[] velocity, float bonus, int colour){
		free(player, true);
		Falling falling = new Falling();
		falling.player = player;
		falling.thrower = thrower;
		falling.bonus = bonus;
		falling.colour = colour;
		falling.speed = Math.sqrt(velocity[0] * velocity[0] + velocity[1] * velocity[1] + velocity[2] * velocity[2]);
		falling.throwDirection = new double[]{velocity[0] / Math.max(0.001D, falling.speed), velocity[2] / Math.max(0.001D, falling.speed)};
		FALLING.put(player.getUniqueID(), falling);
		player.addChatMessage(new ChatComponentTranslation("am2.telekinesis.thrown", thrower.getCommandSenderName()));
	}

	private static void free(EntityPlayerMP player, boolean thrown){
		IMMUNE.put(player.getUniqueID(), clock + HandRules.PLAYER_IMMUNITY_TICKS);
		AMDataWriter writer = new AMDataWriter();
		writer.add(false);
		writer.add(thrown);
		send(player, writer);
	}

	/** A player let go or thrown does not take the fall's damage. */
	static boolean protectsFall(EntityPlayer player){
		return FALLING.containsKey(player.getUniqueID());
	}

	/** One server tick. */
	static void tick(){
		clock++;
		for (Iterator<Falling> it = FALLING.values().iterator(); it.hasNext(); ){
			Falling falling = it.next();
			if (step(falling)) it.remove();
		}
		if (clock % 200 == 0){
			for (Iterator<Long> it = IMMUNE.values().iterator(); it.hasNext(); )
				if (it.next() <= clock) it.remove();
		}
	}

	/** @return true when the fall is over */
	private static boolean step(Falling falling){
		EntityPlayerMP player = falling.player;
		if (player.isDead || player.getHealth() <= 0 || player.playerNetServerHandler == null) return true;
		support(player);
		falling.age++;
		boolean soft = player.isInWater() || player.handleLavaMovement() || player.isOnLadder() || player.capabilities.isFlying
				|| player.worldObj.isMaterialInBB(player.boundingBox, Material.web);
		if (soft) return true;
		// a throw starts from the air; the first ticks may still read the ground it left
		if (falling.thrower == null) return falling.age > 3 && player.onGround || falling.age >= SOFT_TICKS;
		if (falling.age > 3 && (player.onGround || hitsWall(falling))){
			float damage = HandRules.withBonus(HandRules.impactDamage(falling.speed), falling.bonus, falling.speed);
			if (damage > 0 && !falling.thrower.isDead){
				player.attackEntityFrom(new DamageSourceArcaneHand(falling.thrower), damage);
				Impacts.impact(player.worldObj, player.posX, player.boundingBox.minY, player.posZ, falling.speed,
						HandRules.volume(player.width, player.height), player.getEntityId(), falling.colour);
			}
			// still in the air after a wall: the rest of the fall is unhurt
			if (player.onGround || player.getHealth() <= 0) return true;
			falling.thrower = null;
			falling.age = 0;
			return false;
		}
		return falling.age >= THROWN_TICKS;
	}

	private static boolean hitsWall(Falling falling){
		EntityPlayerMP player = falling.player;
		// only while the throw is still fast
		if (falling.age > 30) return false;
		AxisAlignedBB ahead = player.boundingBox.contract(0.0D, 0.15D, 0.0D)
				.getOffsetBoundingBox(falling.throwDirection[0] * 0.45D, 0.0D, falling.throwDirection[1] * 0.45D);
		return !player.worldObj.getCollidingBoundingBoxes(player, ahead).isEmpty();
	}

	static void forget(EntityPlayer player){
		FALLING.remove(player.getUniqueID());
	}

	static void clear(){
		FALLING.clear();
		IMMUNE.clear();
	}
}

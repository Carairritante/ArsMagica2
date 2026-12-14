package am2.spell.telekinesis;

import am2.entities.EntityHeldBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.World;

import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * What the Arcane Hand does with the Projectile and Beam shapes: it drags a creature, an item or a torn-out block
 * to the caster. Unlike a hold it needs no channel: each pull lasts a while by itself and is renewed by the beam.
 */
final class Hooks {
	/** What a pull does: drag to the caster, hold in the air where it is, or shove away from the caster. */
	static final int PULL = 0, FLOAT = 1, SHOVE = 2, PRISON = 3;

	private static final class Pull {
		final EntityPlayerMP caster;
		final Entity target;
		final long born;
		final int mode;
		final double startY;
		/** A prison: the point everything gathers at, and the colour of its hands. */
		double cx, cy, cz;
		int colour;
		long until;
		double speed;

		Pull(EntityPlayerMP caster, Entity target, long born, long until, double speed, int mode){
			this.caster = caster;
			this.target = target;
			this.born = born;
			this.until = until;
			this.speed = speed;
			this.mode = mode;
			this.startY = target.posY;
		}
	}

	private static final Map<Entity, Pull> PULLS = new IdentityHashMap<Entity, Pull>();
	/** Players pulled for as long as allowed are left alone until this world time. */
	private static final Map<Entity, Long> COOL = new IdentityHashMap<Entity, Long>();

	private Hooks(){}

	static boolean cooling(Entity target, long now){
		Long until = COOL.get(target);
		return until != null && now < until;
	}

	/** Starts or renews a pull; false when it was refused. */
	static boolean pull(EntityPlayerMP caster, Entity target, long now, int ticks, double speed){
		return pull(caster, target, now, ticks, speed, PULL);
	}

	static boolean pull(EntityPlayerMP caster, Entity target, long now, int ticks, double speed, int mode){
		if (cooling(target, now)) return false;
		Pull pull = PULLS.get(target);
		if (pull != null && pull.caster == caster){
			pull.until = Math.max(pull.until, now + ticks);
			pull.speed = speed;
			return true;
		}
		if (pull != null || ArcaneHand.isHeld(target)) return false;
		PULLS.put(target, new Pull(caster, target, now, now + ticks, speed, mode));
		return true;
	}

	/** Gathers a creature into the prison at this point; false when it is full, cooling down or held. */
	static boolean prison(EntityPlayerMP caster, Entity target, long now, int ticks, double speed, double cx, double cy, double cz, int colour, int limit){
		if (cooling(target, now)) return false;
		Pull pull = PULLS.get(target);
		if (pull == null){
			if (ArcaneHand.isHeld(target)) return false;
			int count = 0;
			for (Pull other : PULLS.values())
				if (other.mode == PRISON && other.caster == caster && Math.abs(other.cx - cx) < 1.5D && Math.abs(other.cz - cz) < 1.5D) count++;
			if (count >= limit) return false;
			pull = new Pull(caster, target, now, now + ticks, speed, PRISON);
			pull.cx = cx;
			pull.cy = cy;
			pull.cz = cz;
			pull.colour = colour;
			PULLS.put(target, pull);
			return true;
		}
		if (pull.caster != caster) return false;
		pull.until = Math.max(pull.until, now + ticks);
		pull.speed = speed;
		return true;
	}

	/** Lets a target go at once. */
	static void drop(Entity target){
		PULLS.remove(target);
	}

	private static final java.util.Set<String> CAGES = new java.util.HashSet<String>();

	static void tick(){
		if (PULLS.isEmpty() && COOL.isEmpty()) return;
		CAGES.clear();
		for (Iterator<Pull> it = PULLS.values().iterator(); it.hasNext(); ){
			Pull pull = it.next();
			Entity target = pull.target;
			EntityPlayerMP caster = pull.caster;
			long now = caster.worldObj.getTotalWorldTime();
			boolean player = target instanceof EntityPlayer;
			boolean over = target.isDead || caster.isDead || caster.getHealth() <= 0 || target.worldObj != caster.worldObj
					|| target.ridingEntity != null || now >= pull.until || ArcaneHand.isHeld(target)
					|| player && now - pull.born > HandRules.PLAYER_HOOK_MAX;
			if (pull.mode != PULL){
				if (over){
					finish(target, caster.worldObj, false);
					if (player && now - pull.born >= HandRules.PLAYER_HOOK_MAX) COOL.put(target, now + HandRules.PLAYER_HOOK_COOL);
					it.remove();
				}else if (pull.mode == FLOAT) hover(pull);
				else if (pull.mode == PRISON) cage(pull, now);
				else shove(pull);
				continue;
			}
			double[] at = ArcaneHand.centre(target);
			double dx = caster.posX - at[0], dy = caster.posY + caster.getEyeHeight() * 0.6D - at[1], dz = caster.posZ - at[2];
			double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
			boolean arrived = distance <= HandRules.HOOK_ARRIVE;
			if (over || arrived){
				finish(target, caster.worldObj, arrived);
				if (player && (now - pull.born >= HandRules.PLAYER_HOOK_MAX || arrived)) COOL.put(target, now + HandRules.PLAYER_HOOK_COOL);
				it.remove();
				continue;
			}
			double speed = Math.min(pull.speed, distance * 0.5D + 0.15D);
			ArcaneHand.push(target, new double[]{dx / distance * speed, dy / distance * speed, dz / distance * speed});
			target.fallDistance = 0;
			if (target instanceof EntityLiving){
				EntityLiving living = (EntityLiving)target;
				living.getNavigator().clearPathEntity();
				living.moveForward = living.moveStrafing = 0;
			}
		}
		for (Iterator<Map.Entry<Entity, Long>> it = COOL.entrySet().iterator(); it.hasNext(); ){
			Map.Entry<Entity, Long> entry = it.next();
			if (entry.getKey().isDead || entry.getKey().worldObj == null || entry.getKey().worldObj.getTotalWorldTime() >= entry.getValue()) it.remove();
		}
	}

	/** Held in the air where it is: rises gently, then hovers, and does what it was doing no more. */
	private static void hover(Pull pull){
		Entity target = pull.target;
		double lift = HandRules.floatLift(target.posY - pull.startY);
		ArcaneHand.push(target, new double[]{target.motionX * 0.3D, lift, target.motionZ * 0.3D});
		target.fallDistance = 0;
		stop(target);
	}

	/** In the prison: each creature goes to its own place in a slow ring round the point, and the ring of hands is drawn. */
	private static void cage(Pull pull, long now){
		Entity target = pull.target;
		double[] at = ArcaneHand.centre(target);
		int id = target.getEntityId();
		double angle = id * 2.399963D + (now - pull.born) * 0.05D;
		double ring = 0.35D + 0.3D * (id & 3) + target.width * 0.5D;
		double high = 0.25D * ((id >> 2) % 3);
		double ex = pull.cx + Math.cos(angle) * ring - at[0], ey = pull.cy + high - at[1], ez = pull.cz + Math.sin(angle) * ring - at[2];
		double distance = Math.sqrt(ex * ex + ey * ey + ez * ez);
		if (distance < 0.05D){
			ArcaneHand.push(target, new double[3]);
		}else{
			double speed = Math.min(pull.speed, distance * 0.35D);
			ArcaneHand.push(target, new double[]{ex / distance * speed, ey / distance * speed, ez / distance * speed});
		}
		target.fallDistance = 0;
		stop(target);
		if (now % 8 == 0 && CAGES.add(((int)Math.floor(pull.cx)) + ":" + ((int)Math.floor(pull.cz)) + ":" + pull.caster.getEntityId()))
			Impacts.fx(target.worldObj, Impacts.CAGE, pull.cx, pull.cy, pull.cz, 1.6D, 0, pull.colour, null, 0);
	}

	/** Shoved away from the caster, along the ground. */
	private static void shove(Pull pull){
		Entity target = pull.target;
		double dx = target.posX - pull.caster.posX, dz = target.posZ - pull.caster.posZ;
		double length = Math.sqrt(dx * dx + dz * dz);
		if (length < 0.05D){
			double yaw = Math.toRadians(pull.caster.rotationYaw);
			dx = -Math.sin(yaw);
			dz = Math.cos(yaw);
			length = 1.0D;
		}
		ArcaneHand.push(target, new double[]{dx / length * pull.speed, Math.max(target.motionY, 0.0D) + (target.onGround ? 0.18D : 0.0D), dz / length * pull.speed});
		target.fallDistance = 0;
		stop(target);
	}

	private static void stop(Entity target){
		if (target instanceof EntityLiving){
			EntityLiving living = (EntityLiving)target;
			living.getNavigator().clearPathEntity();
			living.moveForward = living.moveStrafing = 0;
		}
	}

	/** What is left of the speed when the pull ends: a torn-out block is let down where it stands. */
	private static void finish(Entity target, World world, boolean arrived){
		if (target.isDead || target.worldObj != world) return;
		if (target instanceof EntityHeldBlock){
			((EntityHeldBlock)target).release(new double[3]);
			return;
		}
		target.motionX *= 0.15D;
		target.motionY *= 0.15D;
		target.motionZ *= 0.15D;
		target.velocityChanged = true;
		target.fallDistance = 0;
		// a player let go in the air falls unhurt
		if (target instanceof net.minecraft.entity.player.EntityPlayerMP) HeldPlayers.cushion((net.minecraft.entity.player.EntityPlayerMP)target);
	}

	/** A caster left: their pulls stop, and their blocks go back where they were. */
	static void forget(EntityPlayer caster){
		for (Iterator<Pull> it = PULLS.values().iterator(); it.hasNext(); ){
			Pull pull = it.next();
			if (pull.caster != caster) continue;
			if (pull.target instanceof EntityHeldBlock) ((EntityHeldBlock)pull.target).goHome();
			it.remove();
		}
	}

	static void clear(World world){
		for (Iterator<Pull> it = PULLS.values().iterator(); it.hasNext(); ){
			Pull pull = it.next();
			if (pull.target.worldObj == world || pull.caster.worldObj == world) it.remove();
		}
		for (Iterator<Entity> it = COOL.keySet().iterator(); it.hasNext(); )
			if (it.next().worldObj == world) it.remove();
	}
}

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
	private static final class Pull {
		final EntityPlayerMP caster;
		final Entity target;
		final long born;
		long until;
		double speed;

		Pull(EntityPlayerMP caster, Entity target, long born, long until, double speed){
			this.caster = caster;
			this.target = target;
			this.born = born;
			this.until = until;
			this.speed = speed;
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
		if (cooling(target, now)) return false;
		Pull pull = PULLS.get(target);
		if (pull != null && pull.caster == caster){
			pull.until = Math.max(pull.until, now + ticks);
			pull.speed = speed;
			return true;
		}
		if (pull != null || ArcaneHand.isHeld(target)) return false;
		PULLS.put(target, new Pull(caster, target, now, now + ticks, speed));
		return true;
	}

	static void tick(){
		if (PULLS.isEmpty() && COOL.isEmpty()) return;
		for (Iterator<Pull> it = PULLS.values().iterator(); it.hasNext(); ){
			Pull pull = it.next();
			Entity target = pull.target;
			EntityPlayerMP caster = pull.caster;
			long now = caster.worldObj.getTotalWorldTime();
			boolean player = target instanceof EntityPlayer;
			boolean over = target.isDead || caster.isDead || caster.getHealth() <= 0 || target.worldObj != caster.worldObj
					|| target.ridingEntity != null || now >= pull.until || ArcaneHand.isHeld(target)
					|| player && now - pull.born > HandRules.PLAYER_HOOK_MAX;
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

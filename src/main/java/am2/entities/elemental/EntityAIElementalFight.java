package am2.entities.elemental;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;

/** Walks up to its target and lets the elemental choose what to do there. It stands still while it does it. */
final class EntityAIElementalFight extends EntityAIBase{
	private final EntityElemental host;
	private int again;

	EntityAIElementalFight(EntityElemental host){
		this.host = host;
		setMutexBits(3);
	}

	@Override
	public boolean shouldExecute(){
		EntityLivingBase target = host.getAttackTarget();
		return target != null && target.isEntityAlive() || host.act() != 0;
	}

	@Override
	public void startExecuting(){
		again = 0;
	}

	@Override
	public void resetTask(){
		host.getNavigator().clearPathEntity();
	}

	@Override
	public void updateTask(){
		EntityLivingBase target = host.getAttackTarget();
		if (host.act() != 0 || target == null || host.decide(target)){
			host.getNavigator().clearPathEntity();
			return;
		}
		host.getLookHelper().setLookPositionWithEntity(target, 30, 30);
		if (host.getDistanceToEntity(target) < (host.width + target.width) / 2 + 0.5D){
			host.getNavigator().clearPathEntity();
			return;
		}
		if (--again > 0) return;
		again = 6 + host.getRNG().nextInt(6);
		// far away or without a road it waits longer before it looks for one again
		if (!host.getNavigator().tryMoveToEntityLiving(target, 1.25D)) again += 15;
	}
}

package am2.bosses.ai;

import am2.bosses.BossActions;
import am2.bosses.EntityWinterGuardian;
import am2.bosses.winter.WinterRules;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;

/** The Winter Guardian walks to its target and picks one move after another; WinterMoves carries them out. */
public class EntityAIWinterMoves extends EntityAIBase{
	private final EntityWinterGuardian boss;
	private BossActions last = BossActions.IDLE;
	private int pause = 20, path;

	public EntityAIWinterMoves(EntityWinterGuardian boss){
		this.boss = boss;
		this.setMutexBits(3);
	}

	@Override
	public boolean shouldExecute(){
		EntityLivingBase target = boss.getAttackTarget();
		return target != null && target.isEntityAlive() && (boss.getCurrentAction() == BossActions.IDLE || WinterRules.length(boss.getCurrentAction(), boss.isEnraged()) > 0);
	}

	@Override
	public void updateTask(){
		EntityLivingBase target = boss.getAttackTarget();
		if (target == null) return;
		boss.getLookHelper().setLookPositionWithEntity(target, 30, 30);
		if (boss.getCurrentAction() != BossActions.IDLE) return;
		double distance = boss.getDistanceToEntity(target);
		if (--path <= 0){
			path = 8;
			if (distance > 3.0D) boss.getNavigator().tryMoveToEntityLiving(target, boss.isEnraged() ? 0.8D : 0.55D);
			else boss.getNavigator().clearPathEntity();
		}
		if (--pause > 0) return;
		boolean sees = distance < 5.0D || boss.getEntitySenses().canSee(target);
		BossActions next = sees ? WinterRules.choose(distance, boss.phase(), boss.getMoves().zeroReady(), boss.getMoves().moonReady(), boss.arms(), last, boss.getRNG().nextDouble()) : null;
		if (next == null){
			pause = 10;
			return;
		}
		if (!boss.mayStartMove(target, next)){
			pause = 3;
			return;
		}
		last = next;
		pause = WinterRules.pause(boss.phase());
		boss.getMoves().begin(next, target);
	}
}

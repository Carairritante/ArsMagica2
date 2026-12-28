package am2.bosses.ai;

import am2.bosses.BossActions;
import am2.bosses.EntityWaterGuardian;
import am2.bosses.water.WaterRules;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;

/** The Water Guardian flows around its target and picks one move after another; WaterMoves carries them out. */
public class EntityAIWaterMoves extends EntityAIBase{
	private final EntityWaterGuardian boss;
	private BossActions last = BossActions.IDLE;
	private int pause = 16, side = 1, turn, path;

	public EntityAIWaterMoves(EntityWaterGuardian boss){
		this.boss = boss;
		this.setMutexBits(3);
	}

	@Override
	public boolean shouldExecute(){
		EntityLivingBase target = boss.getAttackTarget();
		return target != null && target.isEntityAlive() && !boss.isClone();
	}

	@Override
	public void resetTask(){
		boss.glide(0, 0);
	}

	@Override
	public void updateTask(){
		EntityLivingBase target = boss.getAttackTarget();
		if (target == null) return;
		boss.getLookHelper().setLookPositionWithEntity(target, 30, 30);
		if (boss.getCurrentAction() != BossActions.IDLE) return;
		double distance = boss.getDistanceToEntity(target);
		boolean sees = distance < 5.0D || boss.getEntitySenses().canSee(target);
		if (!sees || distance > 15.0D){
			boss.glide(0, 0);
			if (--path <= 0){
				path = 8;
				boss.getNavigator().tryMoveToEntityLiving(target, boss.isEnraged() ? 0.9D : 0.7D);
			}
		}else{
			boss.getNavigator().clearPathEntity();
			if (--turn <= 0 || boss.isCollidedHorizontally){
				turn = 30 + boss.getRNG().nextInt(50);
				side = -side;
			}
			boss.circle(target, side, 5.5D, 10.0D, boss.isEnraged() ? 0.21D : 0.15D);
		}
		if (--pause > 0) return;
		BossActions next = sees ? WaterRules.choose(distance, boss.getMoves().state(), last, boss.getRNG().nextDouble()) : null;
		if (next == null){
			pause = 10;
			return;
		}
		if (!boss.mayStartMove(target, next)){
			pause = 3;
			return;
		}
		last = next;
		pause = WaterRules.pause(boss.isEnraged());
		boss.getMoves().begin(next, target);
	}
}

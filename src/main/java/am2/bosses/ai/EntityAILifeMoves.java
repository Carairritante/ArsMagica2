package am2.bosses.ai;

import am2.bosses.BossActions;
import am2.bosses.EntityLifeGuardian;
import am2.bosses.life.LifeRules;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;

/** The Life Guardian stays behind its children, slowly circling, and picks one move after another; LifeMoves carries them out. */
public class EntityAILifeMoves extends EntityAIBase{
	private final EntityLifeGuardian boss;
	private BossActions last = BossActions.IDLE;
	private int pause = 16, side = 1, turn, path;

	public EntityAILifeMoves(EntityLifeGuardian boss){
		this.boss = boss;
		this.setMutexBits(3);
	}

	@Override
	public boolean shouldExecute(){
		EntityLivingBase target = boss.getAttackTarget();
		return target != null && target.isEntityAlive() && (boss.getCurrentAction() == BossActions.IDLE || LifeRules.length(boss.getCurrentAction(), false) > 0);
	}

	@Override
	public void resetTask(){
		boss.drift(0, 0);
	}

	@Override
	public void updateTask(){
		EntityLivingBase target = boss.getAttackTarget();
		if (target == null) return;
		boss.getLookHelper().setLookPositionWithEntity(target, 30, 30);
		if (boss.getCurrentAction() != BossActions.IDLE){
			boss.drift(0, 0);
			return;
		}
		double distance = boss.getDistanceToEntity(target);
		boolean sees = distance < 5.0D || boss.getEntitySenses().canSee(target);
		if (!sees || distance > 15.0D){
			boss.drift(0, 0);
			if (--path <= 0){
				path = 8;
				boss.getNavigator().tryMoveToEntityLiving(target, boss.isEnraged() ? 0.85D : 0.65D);
			}
		}else{
			boss.getNavigator().clearPathEntity();
			boss.turnTo(target.posX, target.posZ, 10);
			if (--turn <= 0 || boss.isCollidedHorizontally){
				turn = 50 + boss.getRNG().nextInt(50);
				side = -side;
			}
			double dx = (target.posX - boss.posX) / Math.max(0.1D, distance), dz = (target.posZ - boss.posZ) / Math.max(0.1D, distance), in = distance < 6.0D ? -0.8D : distance > 11.0D ? 0.8D : 0.0D, speed = boss.isEnraged() ? 0.14D : 0.09D;
			boss.drift((dx * in - dz * side * 0.7D) * speed, (dz * in + dx * side * 0.7D) * speed);
		}
		if (--pause > 0) return;
		BossActions next = sees ? LifeRules.choose(distance, boss.getMoves().state(), last, boss.getRNG().nextDouble()) : null;
		if (next == null){
			pause = 10;
			return;
		}
		if (!boss.mayStartMove(target, next)){
			pause = 3;
			return;
		}
		last = next;
		pause = LifeRules.pause(boss.isEnraged());
		boss.drift(0, 0);
		boss.getMoves().begin(next, target);
	}
}

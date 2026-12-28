package am2.bosses.ai;

import am2.bosses.BossActions;
import am2.bosses.EntityFireGuardian;
import am2.bosses.fire.FireRules;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;

/** The Fire Guardian hunts: he comes at his prey, circles close, and picks one move after another; FireMoves carries them out. */
public class EntityAIFireMoves extends EntityAIBase{
	private final EntityFireGuardian boss;
	private BossActions last = BossActions.IDLE;
	private int pause = 12, side = 1, turn, path;

	public EntityAIFireMoves(EntityFireGuardian boss){
		this.boss = boss;
		this.setMutexBits(3);
	}

	@Override
	public boolean shouldExecute(){
		EntityLivingBase target = boss.getAttackTarget();
		return target != null && target.isEntityAlive() && (boss.getCurrentAction() == BossActions.IDLE || FireRules.length(boss.getCurrentAction(), 0, false) > 0);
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
		boolean sees = distance < 8.0D || boss.getEntitySenses().canSee(target);
		if (!sees || distance > 20.0D){
			boss.drift(0, 0);
			if (--path <= 0){
				path = 8;
				boss.getNavigator().tryMoveToEntityLiving(target, boss.isEnraged() ? 1.0D : 0.8D);
			}
		}else{
			boss.getNavigator().clearPathEntity();
			boss.turnTo(target.posX, target.posZ, 16);
			if (--turn <= 0 || boss.isCollidedHorizontally){
				turn = 30 + boss.getRNG().nextInt(40);
				side = -side;
			}
			double dx = (target.posX - boss.posX) / Math.max(0.1D, distance), dz = (target.posZ - boss.posZ) / Math.max(0.1D, distance), in = distance > 7.5D ? 1.0D : distance < 4.5D ? -0.4D : 0, speed = boss.isEnraged() ? 0.30D : 0.22D;
			boss.drift((dx * in - dz * side * 0.6D) * speed, (dz * in + dx * side * 0.6D) * speed);
		}
		if (--pause > 0) return;
		BossActions next = sees ? FireRules.choose(distance, boss.getMoves().state(), last, boss.getRNG().nextDouble()) : null;
		if (next == null){
			pause = 10;
			return;
		}
		if (!boss.mayStartMove(target, next)){
			pause = 3;
			return;
		}
		last = next;
		pause = FireRules.pause(boss.life());
		boss.drift(0, 0);
		boss.getMoves().begin(next, target);
	}
}

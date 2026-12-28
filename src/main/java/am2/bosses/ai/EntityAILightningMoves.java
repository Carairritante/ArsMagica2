package am2.bosses.ai;

import am2.bosses.BossActions;
import am2.bosses.EntityLightningGuardian;
import am2.bosses.lightning.LightningRules;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;

/** The Lightning Guardian floats at the edge of his static, never still for long, and picks one move after another; LightningMoves carries them out. */
public class EntityAILightningMoves extends EntityAIBase{
	private final EntityLightningGuardian boss;
	private BossActions last = BossActions.IDLE;
	private int pause = 14, side = 1, turn, path;

	public EntityAILightningMoves(EntityLightningGuardian boss){
		this.boss = boss;
		this.setMutexBits(3);
	}

	@Override
	public boolean shouldExecute(){
		EntityLivingBase target = boss.getAttackTarget();
		return target != null && target.isEntityAlive() && (boss.getCurrentAction() == BossActions.IDLE || LightningRules.length(boss.getCurrentAction(), false, 2) > 0);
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
		boolean sees = distance < 4.0D || boss.getEntitySenses().canSee(target);
		if (!sees || distance > 15.0D){
			// as before: he comes until he can strike
			boss.drift(0, 0);
			if (--path <= 0){
				path = 8;
				boss.getNavigator().tryMoveToEntityLiving(target, boss.isEnraged() ? 0.95D : 0.75D);
			}
		}else{
			boss.getNavigator().clearPathEntity();
			boss.face(target, 16);
			if (--turn <= 0 || boss.isCollidedHorizontally){
				turn = 24 + boss.getRNG().nextInt(36);
				side = -side;
			}
			double dx = (target.posX - boss.posX) / Math.max(0.1D, distance), dz = (target.posZ - boss.posZ) / Math.max(0.1D, distance), in = distance < 5.0D ? -0.6D : distance > 8.0D ? 0.9D : 0.0D, speed = boss.isEnraged() ? 0.2D : 0.14D;
			boss.drift((dx * in - dz * side * 0.7D) * speed, (dz * in + dx * side * 0.7D) * speed);
		}
		if (--pause > 0) return;
		BossActions next = sees ? LightningRules.choose(distance, boss.getMoves().state(), last, boss.getRNG().nextDouble()) : null;
		if (next == null){
			pause = 8;
			last = BossActions.IDLE;
			return;
		}
		if (!boss.mayStartMove(target, next)){
			pause = 3;
			return;
		}
		last = next;
		pause = LightningRules.pause(boss.isEnraged());
		boss.drift(0, 0);
		boss.getMoves().begin(next, target);
	}
}

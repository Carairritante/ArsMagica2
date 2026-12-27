package am2.bosses.ai;

import am2.bosses.BossActions;
import am2.bosses.EntityArcaneGuardian;
import am2.bosses.arcane.ArcaneRules;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;

/** The Arcane Guardian keeps his distance, circling, and picks one move after another; ArcaneMoves carries them out. */
public class EntityAIArcaneMoves extends EntityAIBase{
	private final EntityArcaneGuardian boss;
	private BossActions last = BossActions.IDLE;
	private int pause = 16, side = 1, turn, path;

	public EntityAIArcaneMoves(EntityArcaneGuardian boss){
		this.boss = boss;
		this.setMutexBits(3);
	}

	@Override
	public boolean shouldExecute(){
		EntityLivingBase target = boss.getAttackTarget();
		return target != null && target.isEntityAlive() && !boss.isIllusion() && (boss.getCurrentAction() == BossActions.IDLE || ArcaneRules.length(boss.getCurrentAction(), false) > 0);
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
		if (!sees || distance > 16.0D){
			// there is something between them, or it is far: he goes around it
			boss.drift(0, 0);
			if (--path <= 0){
				path = 8;
				boss.getNavigator().tryMoveToEntityLiving(target, boss.isEnraged() ? 0.9D : 0.7D);
			}
		}else{
			boss.getNavigator().clearPathEntity();
			boss.turnTo(target.posX, target.posZ, 14);
			if (--turn <= 0 || boss.isCollidedHorizontally){
				turn = 40 + boss.getRNG().nextInt(50);
				side = -side;
			}
			double dx = (target.posX - boss.posX) / Math.max(0.1D, distance), dz = (target.posZ - boss.posZ) / Math.max(0.1D, distance), in = distance < 7.0D ? -1.0D : distance > 11.0D ? 0.8D : 0.0D, speed = boss.isEnraged() ? 0.17D : 0.12D;
			boss.drift((dx * in - dz * side * 0.7D) * speed, (dz * in + dx * side * 0.7D) * speed);
		}
		if (--pause > 0) return;
		BossActions next = sees ? ArcaneRules.choose(distance, boss.getMoves().state(), last, boss.getRNG().nextDouble()) : null;
		if (next == null){
			pause = 10;
			return;
		}
		if (!boss.mayStartMove(target, next)){
			pause = 3;
			return;
		}
		last = next;
		pause = ArcaneRules.pause(boss.isEnraged());
		boss.drift(0, 0);
		boss.getMoves().begin(next, target);
	}
}

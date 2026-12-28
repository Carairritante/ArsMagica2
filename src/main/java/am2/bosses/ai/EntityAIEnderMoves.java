package am2.bosses.ai;

import am2.bosses.BossActions;
import am2.bosses.EntityEnderGuardian;
import am2.bosses.ender.EnderRules;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;

/** The Ender Guardian glides around his target and picks one move after another; EnderMoves carries them out. */
public class EntityAIEnderMoves extends EntityAIBase{
	private final EntityEnderGuardian boss;
	private BossActions last = BossActions.IDLE;
	private int pause = 14, side = 1, turn, path;

	public EntityAIEnderMoves(EntityEnderGuardian boss){
		this.boss = boss;
		this.setMutexBits(3);
	}

	@Override
	public boolean shouldExecute(){
		EntityLivingBase target = boss.getAttackTarget();
		return target != null && target.isEntityAlive();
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
			if (boss.getCurrentAction() == BossActions.RISING || boss.getCurrentAction() == BossActions.ENRAGING) pause = EnderRules.PAUSE_NAMED;
			boss.drift(0, 0);
			return;
		}
		double distance = boss.getDistanceToEntity(target);
		boolean sees = distance < 8.0D || boss.getEntitySenses().canSee(target);
		if (!sees || distance > 28.0D){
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
			double dx = (target.posX - boss.posX) / Math.max(0.1D, distance), dz = (target.posZ - boss.posZ) / Math.max(0.1D, distance), in = distance < 7.0D ? -0.8D : distance > 13.0D ? 1.0D : 0.0D, speed = boss.isEnraged() ? 0.27D : 0.20D;
			boss.drift((dx * in - dz * side * 0.8D) * speed, (dz * in + dx * side * 0.8D) * speed);
		}
		if (--pause > 0) return;
		// no wall keeps him out: from behind one he only has Shadowstep
		BossActions next = sees ? EnderRules.choose(distance, boss.getMoves().state(), last, boss.getRNG().nextDouble()) : distance < 60.0D ? BossActions.SPINNING : null;
		if (next == null){
			pause = 10;
			return;
		}
		if (!boss.mayStartMove(target, next)){
			pause = 3;
			return;
		}
		last = next;
		pause = EnderRules.pause(boss.isEnraged());
		boss.drift(0, 0);
		boss.getMoves().begin(next, target);
	}
}

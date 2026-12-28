package am2.bosses.ai;

import am2.bosses.BossActions;
import am2.bosses.EntityAirGuardian;
import am2.bosses.air.AirRules;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;

/** The Air Guardian is never still: he circles whoever he fights, and picks one move after another; AirMoves carries them out. */
public class EntityAIAirMoves extends EntityAIBase{
	private final EntityAirGuardian boss;
	private BossActions last = BossActions.IDLE;
	private int pause = 16, side = 1, turn;

	public EntityAIAirMoves(EntityAirGuardian boss){
		this.boss = boss;
		this.setMutexBits(3);
	}

	@Override
	public boolean shouldExecute(){
		EntityLivingBase target = boss.getAttackTarget();
		return target != null && target.isEntityAlive() && (boss.getCurrentAction() == BossActions.IDLE || AirRules.length(boss.getCurrentAction(), false) > 0);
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
		if (boss.getCurrentAction() != BossActions.IDLE) return;
		double dx = target.posX - boss.posX, dz = target.posZ - boss.posZ, distance = Math.max(0.1D, Math.hypot(dx, dz));
		boolean sees = distance < 5.0D || boss.getEntitySenses().canSee(target);
		boss.turnTo(target.posX, target.posZ, 16);
		if (--turn <= 0 || boss.isCollidedHorizontally){
			turn = 30 + boss.getRNG().nextInt(45);
			side = -side;
		}
		double in = !sees || distance > 12.0D ? 1.0D : distance < 5.0D ? -0.8D : 0.0D, speed = boss.isEnraged() ? 0.27D : 0.20D;
		boss.drift((dx * in - dz * side * 0.8D) / distance * speed, (dz * in + dx * side * 0.8D) / distance * speed);
		if (--pause > 0) return;
		BossActions next = sees ? AirRules.choose(distance, boss.getMoves().state(), last, boss.getRNG().nextDouble()) : null;
		if (next == null){
			pause = 8;
			return;
		}
		if (!boss.mayStartMove(target, next)){
			pause = 3;
			return;
		}
		last = next;
		pause = AirRules.pause(boss.isEnraged());
		boss.getMoves().begin(next, target);
	}
}

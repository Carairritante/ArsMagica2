package am2.bosses.ai;

import am2.bosses.BossActions;
import am2.bosses.EntityEarthGuardian;
import am2.bosses.earth.EarthRules;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;

/** The Earth Guardian walks to its target and picks one move after another; EarthMoves carries them out. */
public class EntityAIEarthMoves extends EntityAIBase{
	private final EntityEarthGuardian boss;
	private BossActions last = BossActions.IDLE;
	private int pause = 20, path;

	public EntityAIEarthMoves(EntityEarthGuardian boss){
		this.boss = boss;
		this.setMutexBits(3);
	}

	@Override
	public boolean shouldExecute(){
		EntityLivingBase target = boss.getAttackTarget();
		return target != null && target.isEntityAlive() && (boss.getCurrentAction() == BossActions.IDLE || EarthRules.length(boss.getCurrentAction()) > 0);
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
		BossActions next = sees ? EarthRules.choose(distance, boss.isEnraged(), boss.getMoves().judgementReady(), boss.getMoves().canLeap(), last, boss.getRNG().nextDouble()) : null;
		if (next == null){
			pause = 10;
			return;
		}
		if (!boss.mayStartMove(target, next)){
			pause = 3;
			return;
		}
		last = next;
		pause = EarthRules.pause(boss.isEnraged());
		boss.getMoves().begin(next, target);
	}
}

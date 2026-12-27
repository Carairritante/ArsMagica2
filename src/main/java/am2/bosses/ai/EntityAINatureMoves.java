package am2.bosses.ai;

import am2.bosses.BossActions;
import am2.bosses.EntityNatureGuardian;
import am2.bosses.nature.NatureRules;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;

/** The Nature Guardian walks at whoever he fights, as he always did, and picks one move after another; NatureMoves carries them out. */
public class EntityAINatureMoves extends EntityAIBase{
	private final EntityNatureGuardian boss;
	private BossActions last = BossActions.IDLE;
	private int pause = 14, path;

	public EntityAINatureMoves(EntityNatureGuardian boss){
		this.boss = boss;
		this.setMutexBits(3);
	}

	@Override
	public boolean shouldExecute(){
		EntityLivingBase target = boss.getAttackTarget();
		return target != null && target.isEntityAlive() && (boss.getCurrentAction() == BossActions.IDLE || NatureRules.length(boss.getCurrentAction(), false) > 0);
	}

	@Override
	public void updateTask(){
		EntityLivingBase target = boss.getAttackTarget();
		if (target == null) return;
		boss.getLookHelper().setLookPositionWithEntity(target, 30, 30);
		if (boss.getCurrentAction() != BossActions.IDLE) return;
		double distance = boss.getDistanceToEntity(target);
		boolean sees = distance < 4.0D || boss.getEntitySenses().canSee(target);
		if (sees && distance < 3.4D){
			boss.getNavigator().clearPathEntity();
			boss.turnTo(target.posX, target.posZ, 9);
		}else if (--path <= 0){
			path = 8;
			boss.getNavigator().tryMoveToEntityLiving(target, boss.isEnraged() ? 0.95D : 0.75D);
		}
		if (--pause > 0) return;
		BossActions next = NatureRules.choose(distance, boss.getMoves().state(sees), last, boss.getRNG().nextDouble());
		if (next == null){
			pause = 10;
			return;
		}
		if (!boss.mayStartMove(target, next)){
			pause = 3;
			return;
		}
		last = next;
		pause = NatureRules.pause(boss.isEnraged());
		boss.getMoves().begin(next, target);
	}
}

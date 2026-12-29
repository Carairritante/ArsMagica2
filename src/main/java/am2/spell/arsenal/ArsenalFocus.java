package am2.spell.arsenal;

import am2.bosses.AM2Boss;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.boss.IBossDisplayData;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

import java.util.ArrayList;

/**
 * The focused Arsenal (server): beginning the channel with a boss in the crosshair, or any creature when crouching, turns
 * every gate on it. It takes
 * fewer blows than the rain has waves, but each is the whole arsenal and they are far enough apart for a boss that
 * ignores whatever hits it within a second of the last.
 */
final class ArsenalFocus {
	/** Maximum health from which a creature without a boss bar counts as one. */
	private static final float BOSS_HEALTH = 200.0F;
	private static final double SIGHT = 160.0D, KEPT = 180.0D;

	private ArsenalFocus(){}

	/** The guardians take 7 a blow whatever is done, and the dragon only takes damage through its parts. */
	private static boolean boss(EntityLivingBase entity){
		if (entity instanceof EntityPlayer || entity instanceof AM2Boss || entity instanceof EntityDragon) return false;
		return entity instanceof IBossDisplayData || entity.getMaxHealth() >= BOSS_HEALTH;
	}

	/** The nearest boss (or, with {@code any}, the nearest creature) the caster is looking at and may hit, or null. */
	static EntityLivingBase aimed(EntityPlayerMP player, boolean any){
		Vec3 eye = Vec3.createVectorHelper(player.posX, player.posY + player.getEyeHeight(), player.posZ);
		Vec3 look = player.getLookVec();
		Vec3 end = Vec3.createVectorHelper(eye.xCoord + look.xCoord * SIGHT, eye.yCoord + look.yCoord * SIGHT, eye.zCoord + look.zCoord * SIGHT);
		// the trace moves the point it starts from
		MovingObjectPosition wall = player.worldObj.rayTraceBlocks(Vec3.createVectorHelper(eye.xCoord, eye.yCoord, eye.zCoord),
				Vec3.createVectorHelper(end.xCoord, end.yCoord, end.zCoord));
		// a boss may stand a little inside the ground it is looked at against
		double nearest = wall == null ? SIGHT : eye.distanceTo(wall.hitVec) + 3.0D;
		EntityLivingBase found = null;
		for (Object each : new ArrayList<Object>(player.worldObj.loadedEntityList)){
			if (!(each instanceof EntityLivingBase) || each == player) continue;
			if (any ? each instanceof AM2Boss || each instanceof EntityDragon : !boss((EntityLivingBase)each)) continue;
			EntityLivingBase entity = (EntityLivingBase)each;
			AxisAlignedBB box = entity.boundingBox.expand(1.0D, 1.0D, 1.0D);
			MovingObjectPosition hit = box.calculateIntercept(eye, end);
			double distance = box.isVecInside(eye) ? 0.0D : hit == null ? Double.MAX_VALUE : eye.distanceTo(hit.hitVec);
			if (distance >= nearest || !ArsenalProtect.mayHit(player, entity)) continue;
			nearest = distance;
			found = entity;
		}
		return found;
	}

	/** Whether the boss picked when the channel began can still be rained on when the button is let go. */
	static boolean stillThere(EntityPlayerMP caster, ArsenalChannel.Channel at){
		EntityLivingBase boss = at.focus;
		if (boss == null || boss.isDead || boss.worldObj != caster.worldObj) return false;
		double dx = boss.posX - at.x, dz = boss.posZ - at.z;
		return dx * dx + dz * dz <= KEPT * KEPT && ArsenalProtect.mayHit(caster, boss);
	}
}

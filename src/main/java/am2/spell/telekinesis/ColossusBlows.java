package am2.spell.telekinesis;

import am2.AMCore;
import am2.bosses.IArsMagicaBoss;
import am2.damage.DamageSourceArcaneHand;
import am2.spell.SpellImmunity;
import am2.spell.components.SpellDropConsolidator;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.boss.IBossDisplayData;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** What the Colossus Hand does to the world (server side): blows felt all round, its print on the ground, and bosses. */
final class ColossusBlows {
	/** Bosses that broke free, and until when they are left alone. */
	private static final Map<Entity, Long> RESTING = new WeakHashMap<Entity, Long>();

	private ColossusBlows(){}

	static boolean boss(Entity entity){
		return entity instanceof IBossDisplayData || entity instanceof IArsMagicaBoss;
	}

	/** A boss the hand may take: not the dragon of the End (it has no body of its own) nor Orathion. */
	static boolean mayGrabBoss(Entity entity){
		if (!AMCore.config.colossusGrabsBosses() || !(entity instanceof EntityLivingBase) || entity instanceof EntityPlayer) return false;
		if (entity instanceof EntityDragon || entity.getClass().getName().startsWith("am2.bosses.orathion.") || SpellImmunity.isNpc(entity)) return false;
		Long until = RESTING.get(entity);
		return until == null || entity.worldObj.getTotalWorldTime() >= until;
	}

	static void rest(Entity boss){
		RESTING.put(boss, boss.worldObj.getTotalWorldTime() + ColossusRules.BOSS_REST);
	}

	/** The ground a slam strikes: what is aimed at, or whatever lies below where the hand holds. Null over nothing. */
	static double[] ground(EntityPlayerMP caster, double[] eye, double[] look, double[] centre, double span, double range){
		World world = caster.worldObj;
		MovingObjectPosition hit = world.func_147447_a(Vec3.createVectorHelper(eye[0], eye[1], eye[2]),
				Vec3.createVectorHelper(eye[0] + look[0] * range, eye[1] + look[1] * range, eye[2] + look[2] * range), false, true, false);
		double x = centre[0], y = centre[1], z = centre[2];
		if (hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK){
			x = hit.hitVec.xCoord;
			y = hit.hitVec.yCoord + 0.05D;
			z = hit.hitVec.zCoord;
			// a wall: the ground before it
			if (hit.sideHit > 1){
				double flat = Math.max(1.0E-6D, Math.sqrt(look[0] * look[0] + look[2] * look[2]));
				x -= look[0] / flat * (0.3D + span);
				z -= look[2] / flat * (0.3D + span);
			}
		}
		// not on the caster
		double dx = x - eye[0], dz = z - eye[2], flat = Math.sqrt(dx * dx + dz * dz), least = 2.5D + 1.3D * span;
		if (flat < least){
			double lx = flat < 0.05D ? look[0] : dx, lz = flat < 0.05D ? look[2] : dz, length = Math.max(1.0E-6D, Math.sqrt(lx * lx + lz * lz));
			x = eye[0] + lx / length * least;
			z = eye[2] + lz / length * least;
			y = Math.max(y, eye[1]);
		}
		MovingObjectPosition below = world.func_147447_a(Vec3.createVectorHelper(x, y + 0.5D, z), Vec3.createVectorHelper(x, y - ColossusRules.SLAM_DROP, z), false, true, false);
		if (below == null || below.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) return null;
		return new double[]{x, below.hitVec.yCoord, z};
	}

	/** One blow to one creature. Nothing waits out the pain of the last one. */
	static boolean hurt(EntityPlayerMP caster, Entity target, float damage){
		if (damage <= 0 || !(target instanceof EntityLivingBase) || target.isDead) return false;
		target.hurtResistantTime = 0;
		// players are thrown about, not wiped out
		return target.attackEntityFrom(new DamageSourceArcaneHand(caster), (target instanceof EntityPlayer ? Math.min(damage, HandRules.MOST_DAMAGE) : damage) * am2.progression.GoldenStage.power(caster));
	}

	static boolean spared(EntityPlayerMP caster, Entity other){
		if (other == caster || other.isDead || !(other instanceof EntityLivingBase) || !other.canBeCollidedWith() && !Bodies.parted(other) || SpellImmunity.protects(other)) return true;
		if (other instanceof IEntityOwnable && caster.getUniqueID().toString().equals(((IEntityOwnable)other).func_152113_b())) return true;
		return other.ridingEntity == caster || other.riddenByEntity == caster;
	}

	/** Something landed: whoever is near is hurt and thrown outwards. */
	static void area(EntityPlayerMP caster, World world, double x, double y, double z, double span, float bonus, List<Entity> held){
		double radius = ColossusRules.areaRadius(span);
		for (Object o : world.getEntitiesWithinAABBExcludingEntity(caster, AxisAlignedBB.getBoundingBox(x - radius, y - radius * 0.6D, z - radius, x + radius, y + radius * 0.6D, z + radius))){
			Entity other = (Entity)o;
			if (held.contains(other) || spared(caster, other)) continue;
			double dx = other.posX - x, dz = other.posZ - z, away = Math.max(0, Math.sqrt(dx * dx + dz * dz) - other.width / 2.0D);
			float damage = ColossusRules.areaDamage(span, away, radius, ((EntityLivingBase)other).getMaxHealth(), boss(other));
			if (damage <= 0 || !hurt(caster, other, damage + bonus * 0.5F)) continue;
			double length = Math.max(0.2D, Math.sqrt(dx * dx + dz * dz)), push = (1.0D - 0.6D * away / radius) * (boss(other) ? 0.3D : 1.0D);
			other.addVelocity(dx / length * 0.9D * push, 0.55D * push, dz / length * 0.9D * push);
			other.velocityChanged = true;
		}
	}

	/**
	 * The hand's print pressed into the ground: only blocks the caster may break, and what they drop is gathered.
	 *
	 * @param yaw the way the fingers point, radians, 0 along z
	 */
	static void print(EntityPlayerMP caster, World world, double[] ground, double yaw, double size){
		if (!AMCore.config.colossusTerrain()) return;
		double s = Math.max(1.5D, Math.min(4.5D, size));
		int reach = (int)Math.ceil(s * 1.8D), gx = MathHelper.floor_double(ground[0]), gy = MathHelper.floor_double(ground[1] - 0.01D), gz = MathHelper.floor_double(ground[2]), broken = 0;
		double fx = -Math.sin(yaw), fz = Math.cos(yaw);
		SpellDropConsolidator.beginBatch(world, ground[0], ground[1] + 1.0D, ground[2], false);
		try {
			for (int dx = -reach; dx <= reach; dx++) for (int dz = -reach; dz <= reach; dz++){
				double px = gx + dx + 0.5D - ground[0], pz = gz + dz + 0.5D - ground[2];
				int deep = ColossusRules.print(px * fx + pz * fz, px * fz - pz * fx, s);
				if (deep == 0) continue;
				// the ground follows small steps up and down
				int top = gy + 2;
				while (top > gy - 2 && !world.getBlock(gx + dx, top, gz + dz).getMaterial().blocksMovement()) top--;
				for (int d = 0; d < deep; d++){
					if (broken >= ColossusRules.PRINT_MOST) return;
					int x = gx + dx, y = top - d, z = gz + dz;
					Block block = world.getBlock(x, y, z);
					if (y < 1 || !BlockGrab.mayLift(caster, x, y, z, 1)) break;
					int meta = world.getBlockMetadata(x, y, z);
					SpellDropConsolidator.recordBrokenBlock(world, block, meta, x, y, z);
					block.dropBlockAsItem(world, x, y, z, meta, 0);
					world.setBlockToAir(x, y, z);
					broken++;
				}
			}
		} finally {
			SpellDropConsolidator.endBatch(world);
		}
	}

	static void forget(World world){
		for (Iterator<Entity> it = RESTING.keySet().iterator(); it.hasNext(); )
			if (it.next().worldObj == world) it.remove();
	}
}

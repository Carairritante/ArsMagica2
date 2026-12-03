package am2.spell.portal;

import am2.AMCore;
import am2.bosses.IArsMagicaBoss;
import am2.buffs.BuffList;
import am2.entities.EntityAirSled;
import am2.entities.EntityArcaneTargetDummy;
import am2.entities.EntityBroom;
import am2.entities.EntityRiftStorage;
import am2.entities.EntityThrownRock;
import am2.entities.EntityThrownSickle;
import am2.entities.EntityWinterGuardianArm;
import am2.spell.SpellImmunity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IProjectile;
import net.minecraft.entity.boss.IBossDisplayData;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;

/**
 * Everything but players that the Recall portal carries: items and experience, projectiles and mobs.
 * Custom NPCs, bosses, vehicles, mounted pairs, objects of the mod built as living entities and whatever
 * is bigger than the portal stay. Each kind can be switched off in the config. Server side.
 */
public final class PortalCargo {
	public enum Kind { ITEM, PROJECTILE, MOB }

	private PortalCargo(){}

	/** What the entity counts as, or null when a portal never carries it (players are handled apart). */
	public static Kind kind(Entity entity){
		if (entity instanceof EntityItem || entity instanceof EntityXPOrb) return Kind.ITEM;
		// a boss's sickle and arm go back to their owner: nothing carries them off
		if (entity instanceof EntityThrownSickle || entity instanceof EntityWinterGuardianArm) return null;
		if (entity instanceof IProjectile || entity instanceof EntityFireball || entity instanceof EntityThrownRock) return Kind.PROJECTILE;
		if (!(entity instanceof EntityLiving)) return null;
		if (entity instanceof IBossDisplayData || entity instanceof IArsMagicaBoss || SpellImmunity.isNpc(entity)) return null;
		if (entity instanceof EntityRiftStorage || entity instanceof EntityBroom || entity instanceof EntityAirSled
				|| entity instanceof EntityArcaneTargetDummy) return null;
		return Kind.MOB;
	}

	/** Whether this portal would carry it now. */
	public static boolean mayPass(Entity entity, int size){
		Kind kind = kind(entity);
		if (kind == null || !allowed(kind) || entity.isDead || entity.ridingEntity != null || entity.riddenByEntity != null) return false;
		if (entity.width > PortalRules.width(size) || entity.height > PortalRules.height(size)) return false;
		return !(entity instanceof EntityLivingBase && ((EntityLivingBase)entity).isPotionActive(BuffList.astralDistortion.id));
	}

	private static boolean allowed(Kind kind){
		switch (kind){
		case ITEM:
			return AMCore.config.portalCarriesItems();
		case PROJECTILE:
			return AMCore.config.portalCarriesProjectiles();
		default:
			return AMCore.config.portalCarriesMobs();
		}
	}

	/**
	 * Puts the entity at the point, with its motion and facing turned by {@code turn} degrees. Within the dimension it is moved; to another one it is written out and
	 * created again there, and the original is removed only once the copy is in the world. Must not run
	 * while a world is updating its entities.
	 */
	static boolean deliver(Entity entity, int dimension, double x, double y, double z, float turn){
		World source = entity.worldObj;
		int cx = MathHelper.floor_double(x), cz = MathHelper.floor_double(z);
		if (source.provider.dimensionId == dimension){
			// the destination chunk must exist, or the entity would belong to none
			source.getChunkFromBlockCoords(cx, cz);
			if (entity instanceof EntityLiving) ((EntityLiving)entity).getNavigator().clearPathEntity();
			turn(entity, turn);
			entity.setLocationAndAngles(x, y, z, entity.rotationYaw, entity.rotationPitch);
			entity.velocityChanged = true;
			entity.fallDistance = 0;
			source.updateEntityWithOptionalForce(entity, false);
			return true;
		}
		if (!DimensionManager.isDimensionRegistered(dimension)) return false;
		WorldServer destination = DimensionManager.getWorld(dimension);
		if (destination == null){
			DimensionManager.initDimension(dimension);
			destination = DimensionManager.getWorld(dimension);
		}
		if (destination == null || y >= destination.getHeight()) return false;
		// a lead cannot stretch between dimensions: it drops here
		if (entity instanceof EntityLiving && ((EntityLiving)entity).getLeashed()) ((EntityLiving)entity).clearLeashed(true, true);
		NBTTagCompound data = new NBTTagCompound();
		if (!entity.writeToNBTOptional(data)) return false;
		destination.getChunkFromBlockCoords(cx, cz);
		Entity copy = EntityList.createEntityFromNBT(data, destination);
		if (copy == null) return false;
		copy.dimension = dimension;
		turn(copy, turn);
		copy.setLocationAndAngles(x, y, z, copy.rotationYaw, copy.rotationPitch);
		copy.fallDistance = 0;
		if (!destination.spawnEntityInWorld(copy)) return false;
		entity.setDead();
		return true;
	}

	private static void turn(Entity entity, float degrees){
		if (degrees == 0) return;
		double[] motion = PortalRules.rotate(entity.motionX, entity.motionZ, degrees);
		entity.motionX = motion[0];
		entity.motionZ = motion[1];
		entity.rotationYaw += degrees;
		entity.prevRotationYaw += degrees;
		if (entity instanceof EntityLivingBase){
			((EntityLivingBase)entity).rotationYawHead += degrees;
			((EntityLivingBase)entity).renderYawOffset += degrees;
		}
	}
}

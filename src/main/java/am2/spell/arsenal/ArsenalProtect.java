package am2.spell.arsenal;

import am2.AMCore;
import am2.buffs.BuffList;
import am2.spell.SpellImmunity;
import am2.utility.EntityUtilities;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.boss.IBossDisplayData;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.AttackEntityEvent;

/**
 * Who the Arsenal of Kings leaves alone. All of it is decided before any damage or any power: whoever may not be
 * hit by its caster is not touched.
 */
public final class ArsenalProtect {
	private ArsenalProtect(){}

	/** The rules that cannot change in the few seconds a rain lasts, and cost a call to the protection mods. */
	public static boolean mayHit(EntityPlayerMP caster, EntityLivingBase target){
		if (!stillHittable(caster, target)) return false;
		if (SpellImmunity.protects(target)) return false;
		if (caster.isOnSameTeam(target)) return false;
		if (AMCore.config.arsenalSpareTamed() && tamed(target)) return false;
		// the caster's own summons
		if (EntityUtilities.isSummon(target) && EntityUtilities.getOwner(target) == caster.getEntityId()) return false;
		if (target instanceof EntityPlayer){
			if (!caster.canAttackPlayer((EntityPlayer)target)) return false;
			if (((EntityPlayer)target).isPotionActive(BuffList.astralDistortion.id)) return false;
		}
		// protection mods answer to attacks: whoever may not be hit may not be rained on
		return !MinecraftForge.EVENT_BUS.post(new AttackEntityEvent(caster, target));
	}

	/** The Infinity Sword spares the bosses when the server says so. */
	static boolean sparedFromTheGiant(EntityLivingBase target){
		return AMCore.config.arsenalSpareBosses() && target instanceof IBossDisplayData;
	}

	/** What may change between the waves: alive, and nobody in creative or invulnerable. */
	static boolean stillHittable(EntityPlayerMP caster, EntityLivingBase target){
		if (am2.bosses.orathion.fight.OrathionWeapons.protectedTarget(target)) return false;
		if (target == null || target == caster || target.isDead || target.getHealth() <= 0.0F) return false;
		if (target instanceof EntityPlayer){
			EntityPlayer player = (EntityPlayer)target;
			if (player.capabilities.isCreativeMode || player.capabilities.disableDamage) return false;
		}
		return true;
	}

	/** A pet of anyone. */
	public static boolean tamed(EntityLivingBase target){
		if (target instanceof EntityTameable && ((EntityTameable)target).isTamed()) return true;
		if (target instanceof EntityHorse && ((EntityHorse)target).isTame()) return true;
		if (target instanceof IEntityOwnable){
			String owner = ((IEntityOwnable)target).func_152113_b();
			return owner != null && owner.length() > 0;
		}
		return false;
	}
}

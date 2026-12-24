package am2.spell.slash;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.passive.EntityHorse;

/** What both sides know about whom a cut leaves alone: the server decides, the screen only does not mark them. */
public final class SlashTargets {
	private SlashTargets(){}

	/** A pet of anyone. */
	public static boolean tamed(EntityLivingBase target){
		if (target instanceof EntityHorse) return ((EntityHorse)target).isTame();
		if (!(target instanceof IEntityOwnable)) return false;
		String owner = ((IEntityOwnable)target).func_152113_b();
		return owner != null && owner.length() > 0;
	}
}

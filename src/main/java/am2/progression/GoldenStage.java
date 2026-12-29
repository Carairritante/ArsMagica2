package am2.progression;

import am2.playerextensions.ExtendedProperties;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Golden spells that can be learnt before level 90 and grow into their full strength (off unless the server turns it on):
 * weak from 60, half grown from 75, whole at 90. The Guardians and the Silver spell are asked all the same.
 */
public final class GoldenStage{
	private GoldenStage(){}

	public static final int FULL = 90, HALF = 75, WEAK = 60;

	/** The magic level that opens the Golden spells on this server. */
	public static int firstLevel(){
		return ProgressConfig.goldenStages ? WEAK : FULL;
	}

	static float power(boolean stages, int level){
		return !stages || level >= FULL ? 1F : level >= HALF ? 0.75F : 0.5F;
	}

	/** What part of the damage a Golden spell of this caster keeps. */
	public static float power(EntityLivingBase caster){
		return caster instanceof EntityPlayer ? power(ProgressConfig.goldenStages, ExtendedProperties.For(caster).getMagicLevel()) : 1F;
	}

	static int tornado(boolean stages, int level, int tier){
		return !stages || level >= FULL ? tier : Math.min(tier, level >= HALF ? 4 : 2);
	}

	/** The Tornado grows by category instead: up to F2, then F4, then F5. */
	public static int tornado(EntityLivingBase caster, int tier){
		return caster instanceof EntityPlayer ? tornado(ProgressConfig.goldenStages, ExtendedProperties.For(caster).getMagicLevel(), tier) : tier;
	}
}

package am2.spell.components;

import am2.RitualShapeHelper;
import am2.api.blocks.MultiblockStructureDefinition;
import am2.api.spell.component.interfaces.IRitualInteraction;
import am2.api.spell.component.interfaces.ISpellComponent;
import am2.api.spell.enums.Affinity;
import am2.api.spell.enums.SpellModifiers;
import am2.buffs.BuffList;
import am2.items.ItemsCommonProxy;
import am2.spell.SpellUtils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import java.util.EnumSet;
import java.util.Random;

public class ManaShield implements ISpellComponent, IRitualInteraction{

	@Override
	public Object[] getRecipeItems(){
		return new Object[]{
				ItemsCommonProxy.manaFocus,
				ItemsCommonProxy.battlemageArmor,
				ItemsCommonProxy.mageArmor
		};
	}

	@Override
	public int getID(){
		return 68;
	}

	@Override
	public boolean applyEffectBlock(ItemStack stack, World world, int blockx, int blocky, int blockz, int blockFace, double impactX, double impactY, double impactZ, EntityLivingBase caster){
		return false;
	}

	@Override
	public boolean applyEffectEntity(ItemStack stack, World world, EntityLivingBase caster, Entity target){
		if (target instanceof EntityLivingBase){
			int duration = SpellUtils.instance.getModifiedInt_Mul(BuffList.default_buff_duration, stack, caster, target, world, 0, SpellModifiers.DURATION);
			duration = SpellUtils.instance.modifyDurationBasedOnArmor(caster, duration);

			int x = (int)Math.floor(target.posX);
			int y = (int)Math.floor(target.posY);
			int z = (int)Math.floor(target.posZ);
			int ritualTicks = 0;
			if (RitualShapeHelper.instance.checkForRitual(this, world, x, y, z) != null){
				ritualTicks = (3600 * (SpellUtils.instance.countModifiers(SpellModifiers.BUFF_POWER, stack, 0) + 1));
				RitualShapeHelper.instance.consumeRitualReagents(this, world, x, y, z);
			}

			if (world.isRemote) return true;
			// AM2.5: on yourself it switches a state; Duration only matters for a shield given to others.
			return am2.shield.ManaShieldWard.cast(stack, caster, (EntityLivingBase)target, duration,
					Math.max(0, SpellUtils.instance.countModifiers(SpellModifiers.BUFF_POWER, stack, 0) - 1), ritualTicks);
		}
		return false;
	}

	@Override
	public float manaCost(EntityLivingBase caster){
		return 380;
	}

	@Override
	public float burnout(EntityLivingBase caster){
		return 18;
	}

	@Override
	public ItemStack[] reagents(EntityLivingBase caster){
		return null;
	}

	@Override
	public void spawnParticles(World world, double x, double y, double z, EntityLivingBase caster, Entity target, Random rand, int colorModifier){
	}

	@Override
	public EnumSet<Affinity> getAffinity(){
		return EnumSet.of(Affinity.LIFE, Affinity.EARTH, Affinity.WATER);
	}

	@Override
	public float getAffinityShift(Affinity affinity){
		return 0.01f;
	}

	@Override
	public MultiblockStructureDefinition getRitualShape(){
		return RitualShapeHelper.instance.hourglass;
	}

	@Override
	public ItemStack[] getReagents(){
		return new ItemStack[]{
				new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_ARCANE),
				new ItemStack(ItemsCommonProxy.manaPotionBundle, 1, 1027)
		};
	}

	@Override
	public int getReagentSearchRadius(){
		return 3;
	}
}

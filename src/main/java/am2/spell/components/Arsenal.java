package am2.spell.components;

import am2.AMCore;
import am2.api.spell.component.interfaces.ISpellComponent;
import am2.api.spell.enums.Affinity;
import am2.items.ItemsCommonProxy;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import java.util.EnumSet;
import java.util.Random;

/**
 * Golden Spell, the Arsenal of Kings: gates in the sky throw copies of the swords kept in a linked chest. It
 * is not cast like the others: the spell item is held for 8 seconds ({@link am2.spell.arsenal.ArsenalChannel}),
 * so the component itself does nothing when a shape applies it.
 */
public class Arsenal implements ISpellComponent{

	public static final int COMPONENT_ID = 103;

	/** Whether this stage holds the Arsenal: it is priced by the component alone. */
	public static boolean isArsenalStage(am2.api.spell.component.interfaces.ISpellComponent[] components){
		if (components == null) return false;
		for (ISpellComponent component : components)
			if (component instanceof Arsenal) return true;
		return false;
	}

	@Override
	public Object[] getRecipeItems(){
		return new Object[]{
				new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_PURE),
				new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_HIGH_CORE),
				new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_ARCANE),
				new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_ENDER),
				Items.nether_star,
				Blocks.diamond_block,
				Items.diamond_sword,
				new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_PURE)
		};
	}

	@Override
	public int getID(){
		return COMPONENT_ID;
	}

	@Override
	public boolean applyEffectBlock(ItemStack stack, World world, int blockx, int blocky, int blockz, int blockFace, double impactX, double impactY, double impactZ, EntityLivingBase caster){
		return false;
	}

	@Override
	public boolean applyEffectEntity(ItemStack stack, World world, EntityLivingBase caster, Entity target){
		return false;
	}

	@Override
	public float manaCost(EntityLivingBase caster){
		return AMCore.config == null ? 20000.0f : (float)AMCore.config.arsenalManaCost();
	}

	@Override
	public float burnout(EntityLivingBase caster){
		return AMCore.config == null ? 700.0f : (float)AMCore.config.arsenalBurnout();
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
		return EnumSet.of(Affinity.ARCANE);
	}

	@Override
	public float getAffinityShift(Affinity affinity){
		return 0.1f;
	}
}

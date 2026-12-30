package am2.entities;

import am2.bosses.magic.SpellElement;
import am2.entities.elemental.ElementalRules;
import am2.entities.elemental.EntityElemental;
import am2.items.ItemEssence;
import am2.items.ItemOre;
import am2.items.ItemsCommonProxy;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Items;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

/** Slow, heavy, hard to hurt: a slam whose ring has to be jumped and a road of stone spikes. Frost breaks it, as it does its Guardian. */
public class EntityEarthElemental extends EntityElemental{

	public EntityEarthElemental(World world){
		super(world, ElementalRules.EARTH);
	}

	@Override
	protected int lesserLife(){
		return 12;
	}

	@Override
	public boolean hasRoad(){
		return true;
	}

	@Override
	public boolean hasRing(){
		return true;
	}

	@Override
	protected void struck(EntityLivingBase e){
		push(e, posX, posZ, isLesser() ? 0.2D : 0.9D, isLesser() ? 0.1D : 0.35D);
	}

	@Override
	protected void burst(EntityLivingBase e){
		push(e, posX, posZ, 0.4D, 0.75D);
		e.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 60, 1));
	}

	@Override
	protected void cast(EntityLivingBase e){
		push(e, posX, posZ, 0.2D, 0.6D);
	}

	@Override
	protected float feels(SpellElement element, DamageSource source){
		return element == SpellElement.FROST ? ElementalRules.WEAK : 1;
	}

	@Override
	protected void spoils(int looting){
		leaves(ItemsCommonProxy.essence, ItemEssence.META_EARTH, 1, 2, 1, looting);
		leaves(ItemsCommonProxy.itemOre, ItemOre.META_VINTEUMDUST, 2, 4, 1, looting);
		leaves(ItemsCommonProxy.itemOre, ItemOre.META_CHIMERITE, 1, 3, 0.7D, looting);
		leaves(Items.diamond, 0, 1, 1, 0.12D, looting);
	}

	@Override
	protected String voice(String what){
		return "arsmagica2:" + (what.equals("strike") ? "guardian.earth.whoosh" : what.equals("gather") || what.equals("cast") ? "guardian.earth.gather"
				: what.equals("hurt") ? "guardian.earth.crack" : what.equals("death") ? "guardian.earth.shatter" : what.equals("idle") ? "mob.earthguardian.idle" : "guardian.earth.impact");
	}
}

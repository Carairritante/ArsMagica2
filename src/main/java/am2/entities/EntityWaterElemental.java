package am2.entities;

import am2.bosses.magic.SpellElement;
import am2.buffs.BuffEffectWateryGrave;
import am2.entities.elemental.ElementalRules;
import am2.entities.elemental.EntityElemental;
import am2.items.ItemEssence;
import am2.items.ItemOre;
import am2.items.ItemsCommonProxy;
import am2.playerextensions.ExtendedProperties;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

/** Pushes and pulls: a whirlpool that drags you in before it bursts, a wave along the ground. Water heals it, lightning runs through it. */
public class EntityWaterElemental extends EntityElemental{

	public EntityWaterElemental(World world){
		super(world, ElementalRules.WATER);
		ExtendedProperties.For(this).setMagicLevel(5);
		ExtendedProperties.For(this).setMaxMana(300);
		ExtendedProperties.For(this).setCurrentMana(300);
	}

	@Override
	public boolean hasRoad(){
		return true;
	}

	@Override
	protected void preparing(int which, int tick, EntityLivingBase target){
		if (which != ElementalRules.BURST || tick < 4) return;
		for (EntityLivingBase e : near(posX, boundingBox.minY - 1, posZ, ElementalRules.PULL_RADIUS, height + 1)){
			if (e.getDistanceToEntity(this) < 2.2D || !getEntitySenses().canSee(e)) continue;
			// weaker than a run away from it
			push(e, posX, posZ, -0.075D, 0);
		}
	}

	@Override
	protected void struck(EntityLivingBase e){
		push(e, posX, posZ, 0.9D, 0.3D);
		e.addPotionEffect(new BuffEffectWateryGrave(100, 1));
	}

	@Override
	protected void burst(EntityLivingBase e){
		push(e, posX, posZ, 0.8D, 0.8D);
		e.addPotionEffect(new BuffEffectWateryGrave(100, 1));
	}

	@Override
	protected void cast(EntityLivingBase e){
		push(e, posX, posZ, 1.3D, 0.45D);
		e.extinguish();
	}

	@Override
	protected float feels(SpellElement element, DamageSource source){
		if (source == DamageSource.drown || element == SpellElement.WATER) return 0;
		return element == SpellElement.LIGHTNING ? ElementalRules.WEAK : element == SpellElement.FIRE ? ElementalRules.RESISTS : 1;
	}

	@Override
	public void onLivingUpdate(){
		if (!worldObj.isRemote && !isLesser() && ticksExisted % 20 == 0 && isWet()) heal(2);
		super.onLivingUpdate();
	}

	@Override
	public boolean canBreatheUnderwater(){
		return true;
	}

	@Override
	public boolean isInWater(){
		return worldObj.handleMaterialAcceleration(boundingBox.expand(0.0D, -0.6000000238418579D, 0.0D), Material.water, this);
	}

	@Override
	protected void spoils(int looting){
		leaves(ItemsCommonProxy.essence, ItemEssence.META_WATER, 1, 2, 1, looting);
		leaves(ItemsCommonProxy.itemOre, ItemOre.META_BLUETOPAZ, 1, 3, 1, looting);
		leaves(ItemsCommonProxy.itemOre, ItemOre.META_VINTEUMDUST, 1, 3, 0.7D, looting);
		leaves(ItemsCommonProxy.itemOre, ItemOre.META_MOONSTONE, 1, 1, 0.3D, looting);
	}

	@Override
	protected String voice(String what){
		return "arsmagica2:" + (what.equals("strike") ? "guardian.water.cut" : what.equals("gather") ? "guardian.water.spin" : what.equals("cast") ? "guardian.water.gather"
				: what.equals("hurt") ? "guardian.water.hurt" : what.equals("death") ? "guardian.water.collapse" : what.equals("idle") ? "mob.waterguardian.idle" : "guardian.water.hit");
	}
}

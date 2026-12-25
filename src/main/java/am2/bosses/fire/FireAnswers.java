package am2.bosses.fire;

import am2.api.events.SpellCastingEvent;
import am2.api.spell.component.interfaces.ISpellComponent;
import am2.api.spell.enums.SpellCastResult;
import am2.bosses.EntityFireGuardian;
import am2.playerextensions.ExtendedProperties;
import am2.spell.SpellUtils;
import am2.spell.components.Dig;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.EntityLivingBase;

/** Dig, cast near the Fire Guardian while he swims under the ground, brings him out. He is no block, so the spell itself cannot hit him. */
public final class FireAnswers{
	private static final double REACH = 9.0D;

	@SubscribeEvent
	public void onSpellCast(SpellCastingEvent.Post event){
		EntityLivingBase caster = event.caster;
		if (caster == null || caster.worldObj == null || caster.worldObj.isRemote || event.stack == null || event.manaCost <= 0) return;
		if (event.castResult != SpellCastResult.SUCCESS && event.castResult != SpellCastResult.EFFECT_FAILED) return;
		for (Object o : caster.worldObj.getEntitiesWithinAABB(EntityFireGuardian.class, caster.boundingBox.expand(REACH, REACH, REACH))){
			EntityFireGuardian boss = (EntityFireGuardian)o;
			if (!boss.isUnder() || boss.getDistanceSqToEntity(caster) > REACH * REACH || !digs(event) || !boss.getMoves().unearth()) continue;
			// a touch in the air fails and is free: it did something now
			if (event.castResult != SpellCastResult.SUCCESS) ExtendedProperties.For(caster).deductMana(event.manaCost);
			return;
		}
	}

	private static boolean digs(SpellCastingEvent.Post event){
		for (int i = SpellUtils.instance.numStages(event.stack) - 1; i >= 0; i--)
			for (ISpellComponent c : SpellUtils.instance.getComponentsForStage(event.stack, i)) if (c instanceof Dig) return true;
		return false;
	}
}

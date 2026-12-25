package am2.bosses.earth;

import am2.api.events.SpellCastingEvent;
import am2.api.spell.component.interfaces.ISpellComponent;
import am2.api.spell.enums.SpellCastResult;
import am2.bosses.EntityEarthGuardian;
import am2.playerextensions.ExtendedProperties;
import am2.spell.SpellUtils;
import am2.spell.components.Dig;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.Vec3;

import java.util.List;

/** Dig, cast at one of the Earth Guardian's boulders in the air, breaks it. The boulder is no entity, so the shape of the spell cannot hit it: where the caster looks counts. */
public final class EarthAnswers{
	@SubscribeEvent
	public void onSpellCast(SpellCastingEvent.Post event){
		EntityLivingBase caster = event.caster;
		if (caster == null || caster.worldObj == null || caster.worldObj.isRemote || event.stack == null) return;
		if (event.castResult != SpellCastResult.SUCCESS && event.castResult != SpellCastResult.EFFECT_FAILED) return;
		if (event.manaCost <= 0) return;
		List found = caster.worldObj.getEntitiesWithinAABB(EntityEarthGuardian.class, caster.boundingBox.expand(48, 32, 48));
		if (found.isEmpty() || !digs(event)) return;
		Vec3 look = caster.getLookVec();
		double[] eye = {caster.posX, caster.boundingBox.minY + caster.getEyeHeight(), caster.posZ}, dir = {look.xCoord, look.yCoord, look.zCoord};
		for (Object o : found){
			if (!((EntityEarthGuardian)o).getMoves().dig(eye, dir)) continue;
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

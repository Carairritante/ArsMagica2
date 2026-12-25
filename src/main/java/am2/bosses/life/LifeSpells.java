package am2.bosses.life;

import am2.api.events.SpellCastingEvent;
import am2.api.spell.component.interfaces.ISpellComponent;
import am2.api.spell.enums.SpellCastResult;
import am2.bosses.EntityLifeGuardian;
import am2.spell.SpellUtils;
import am2.spell.components.Dispel;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.player.EntityPlayer;

/** Dispel cast near a Life Guardian cuts the threads between it and others, also when it found nothing to take away. */
public final class LifeSpells {
	private static final double REACH = 24.0D;

	@SubscribeEvent
	public void after(SpellCastingEvent.Post event){
		if (!(event.caster instanceof EntityPlayer) || event.caster.worldObj.isRemote || event.castResult != SpellCastResult.SUCCESS && event.castResult != SpellCastResult.EFFECT_FAILED) return;
		boolean dispels = false;
		for (int stage = 0; stage < SpellUtils.instance.numStages(event.stack); stage++)
			for (ISpellComponent c : SpellUtils.instance.getComponentsForStage(event.stack, stage)) dispels |= c instanceof Dispel;
		if (!dispels) return;
		for (Object o : event.caster.worldObj.getEntitiesWithinAABB(EntityLifeGuardian.class, event.caster.boundingBox.expand(REACH, REACH, REACH))) ((EntityLifeGuardian)o).getMoves().dispelled();
	}
}

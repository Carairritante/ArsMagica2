package am2.bosses.lightning;

import am2.api.events.SpellCastingEvent;
import am2.api.spell.component.interfaces.ISpellComponent;
import am2.api.spell.enums.SpellCastResult;
import am2.bosses.EntityLightningGuardian;
import am2.spell.SpellUtils;
import am2.spell.components.Dispel;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

/** Dispel, cast near a Lightning Guardian, wipes his runes and frees whoever he holds, also when it finds nothing to take away from its target. */
public final class LightningDuel {
	private static final double REACH = 30.0D;

	@SubscribeEvent
	public void after(SpellCastingEvent.Post event){
		if (!(event.caster instanceof EntityPlayer) || event.caster.worldObj.isRemote || !(event.castResult == SpellCastResult.SUCCESS || event.castResult == SpellCastResult.EFFECT_FAILED) || !dispels(event.stack)) return;
		for (Object o : event.caster.worldObj.getEntitiesWithinAABB(EntityLightningGuardian.class, event.caster.boundingBox.expand(REACH, REACH, REACH))){
			EntityLightningGuardian boss = (EntityLightningGuardian)o;
			if (boss.getHealth() > 0 && boss.getMoves().hasWork(event.caster)) boss.getMoves().dispelled();
		}
	}

	private static boolean dispels(ItemStack stack){
		for (int stage = 0; stage < SpellUtils.instance.numStages(stack); stage++)
			for (ISpellComponent c : SpellUtils.instance.getComponentsForStage(stack, stage)) if (c instanceof Dispel) return true;
		return false;
	}
}

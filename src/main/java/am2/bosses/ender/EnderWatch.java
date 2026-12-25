package am2.bosses.ender;

import am2.api.events.SpellCastingEvent;
import am2.api.spell.component.interfaces.ISpellComponent;
import am2.api.spell.enums.SpellCastResult;
import am2.bosses.EntityEnderGuardian;
import am2.spell.SpellUtils;
import am2.spell.components.Dispel;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

/** Dispel cast near an Ender Guardian tears open the wings he hides in, also when it found nothing to take away. */
public final class EnderWatch {
	private static final double REACH = 26.0D;

	@SubscribeEvent
	public void after(SpellCastingEvent.Post event){
		if (!(event.caster instanceof EntityPlayer) || event.caster.worldObj.isRemote || !(event.castResult == SpellCastResult.SUCCESS || event.castResult == SpellCastResult.EFFECT_FAILED) || !dispels(event.stack)) return;
		for (Object o : event.caster.worldObj.getEntitiesWithinAABB(EntityEnderGuardian.class, event.caster.boundingBox.expand(REACH, REACH, REACH))) ((EntityEnderGuardian)o).getMoves().dispelled();
	}

	private static boolean dispels(ItemStack stack){
		for (int stage = 0; stage < SpellUtils.instance.numStages(stack); stage++)
			for (ISpellComponent c : SpellUtils.instance.getComponentsForStage(stack, stage)) if (c instanceof Dispel) return true;
		return false;
	}
}

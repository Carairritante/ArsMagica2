package am2.bosses.air;

import am2.api.events.SpellCastingEvent;
import am2.api.spell.component.interfaces.ISpellComponent;
import am2.api.spell.enums.SpellCastResult;
import am2.bosses.EntityAirGuardian;
import am2.spell.SpellUtils;
import am2.spell.components.Attract;
import am2.spell.components.Repel;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

/** The spells others cast near an Air Guardian that move the air: Repel turns his whirlwinds back, Attract pulls him down out of his storm. */
public final class AirDuel {
	@SubscribeEvent
	public void after(SpellCastingEvent.Post event){
		if (!(event.caster instanceof EntityPlayer) || event.caster.worldObj.isRemote || event.stack == null) return;
		if (event.castResult != SpellCastResult.SUCCESS && event.castResult != SpellCastResult.EFFECT_FAILED) return;
		for (Object o : event.caster.worldObj.getEntitiesWithinAABB(EntityAirGuardian.class, event.caster.boundingBox.expand(40, 40, 40))){
			EntityAirGuardian boss = (EntityAirGuardian)o;
			if (boss.getHealth() <= 0 || !boss.getArena().holds(event.caster)) continue;
			if (has(event.stack, Repel.class)) boss.getMoves().repel(event.caster);
			if (has(event.stack, Attract.class)) boss.getMoves().attract(event.caster);
		}
	}

	private static boolean has(ItemStack stack, Class<? extends ISpellComponent> kind){
		for (int stage = 0; stage < SpellUtils.instance.numStages(stack); stage++)
			for (ISpellComponent c : SpellUtils.instance.getComponentsForStage(stack, stage)) if (kind.isInstance(c)) return true;
		return false;
	}
}

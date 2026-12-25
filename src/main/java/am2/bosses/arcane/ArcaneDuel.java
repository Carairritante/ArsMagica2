package am2.bosses.arcane;

import am2.api.events.SpellCastingEvent;
import am2.api.spell.component.interfaces.ISpellComponent;
import am2.api.spell.enums.SpellCastResult;
import am2.bosses.EntityArcaneGuardian;
import am2.spell.SpellUtils;
import am2.spell.components.Dispel;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** The spells others cast near an Arcane Guardian: his counterspell swallows them, and Dispel breaks his domain. */
public final class ArcaneDuel {
	private static List<EntityArcaneGuardian> near(EntityLivingBase caster, double reach){
		List<EntityArcaneGuardian> found = new ArrayList<EntityArcaneGuardian>();
		if (caster == null || caster.worldObj == null) return found;
		for (Object o : caster.worldObj.getEntitiesWithinAABB(EntityArcaneGuardian.class, caster.boundingBox.expand(reach, reach, reach))) found.add((EntityArcaneGuardian)o);
		return found;
	}

	/** Both sides know what he is doing, so that the client does not show a spell that never was. */
	@SubscribeEvent
	public void before(SpellCastingEvent.Pre event){
		if (!(event.caster instanceof EntityPlayer)) return;
		for (EntityArcaneGuardian boss : near(event.caster, ArcaneRules.COUNTER_REACH)){
			if (!ArcaneMoves.listening(boss) || boss.getDistanceSqToEntity(event.caster) > ArcaneRules.COUNTER_REACH * ArcaneRules.COUNTER_REACH) continue;
			event.setCanceled(true);
			if (!boss.worldObj.isRemote) boss.getMoves().counter(event.caster);
			return;
		}
	}

	/** Dispel cast inside of the domain breaks it, also when it found nothing to take away from its target. */
	@SubscribeEvent
	public void after(SpellCastingEvent.Post event){
		if (!(event.caster instanceof EntityPlayer) || event.caster.worldObj.isRemote || !(event.castResult == SpellCastResult.SUCCESS || event.castResult == SpellCastResult.EFFECT_FAILED) || !dispels(event.stack)) return;
		for (EntityArcaneGuardian boss : near(event.caster, ArcaneRules.DOMAIN_RADIUS * 2.0D + 4.0D)){
			if (boss.isIllusion() || ArcaneMoves.listening(boss) || !boss.getMoves().insideDomain(event.caster)) continue;
			boss.getMoves().shatterDomain();
			boss.stagger();
		}
	}

	private static boolean dispels(ItemStack stack){
		for (int stage = 0; stage < SpellUtils.instance.numStages(stack); stage++)
			for (ISpellComponent c : SpellUtils.instance.getComponentsForStage(stack, stage)) if (c instanceof Dispel) return true;
		return false;
	}
}

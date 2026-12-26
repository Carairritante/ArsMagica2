package am2.bosses.orathion.fight;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;

/** Nobody dies in Orathion's place, and his echoes leave nothing behind. */
public class OrathionFightEvents {
	private static OrathionFight fight(Entity e) {
		return e.worldObj == null || e.worldObj.isRemote ? null : OrathionFight.of(e.worldObj, e.posX);
	}

	/** Before anything counts it as the death of a Guardian. */
	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void echoDies(LivingDeathEvent event) {
		if (event.entityLiving instanceof EntityPlayer) return;
		OrathionFight f = fight(event.entityLiving);
		if (f == null || !f.isEcho(event.entityLiving)) return;
		event.setCanceled(true);
		f.echoFell(event.entityLiving);
	}

	/** Last of all, so that whatever else saves a player from death goes first. */
	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void playerDies(LivingDeathEvent event) {
		if (!(event.entityLiving instanceof EntityPlayer) || event.source == DamageSource.outOfWorld) return;
		OrathionFight f = fight(event.entityLiving);
		if (f == null) return;
		event.setCanceled(true);
		f.fell((EntityPlayer)event.entityLiving);
	}

	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void attacked(LivingAttackEvent event) {
		EntityLivingBase hit = event.entityLiving;
		OrathionFight f = fight(hit);
		if (f == null || event.source == DamageSource.outOfWorld) return;
		Entity by = event.source.getEntity();
		// who has fallen neither hits nor is hit, and the echoes do not fight one another
		if (f.isFallen(hit) || by instanceof EntityPlayer && f.isFallen((EntityLivingBase)by)
				|| f.isEcho(hit) && by instanceof EntityLivingBase && !(by instanceof EntityPlayer)) event.setCanceled(true);
	}
}

package am2.spell.portal;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.world.WorldEvent;

/** Closes portals whose owner died or left, and delivers what went through them. Registered on both buses. */
public final class RecallPortalEvents {
	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void death(LivingDeathEvent event){
		if (event.entityLiving instanceof EntityPlayer && !event.entityLiving.worldObj.isRemote)
			RecallPortal.closeOwned(event.entityLiving.getUniqueID());
	}

	@SubscribeEvent
	public void logout(PlayerEvent.PlayerLoggedOutEvent event){
		RecallPortal.closeOwned(event.player.getUniqueID());
	}

	@SubscribeEvent
	public void tick(TickEvent.ServerTickEvent event){
		if (event.phase == TickEvent.Phase.END) RecallPortal.deliverCargo();
	}

	@SubscribeEvent
	public void unload(WorldEvent.Unload event){
		if (!event.world.isRemote) RecallPortal.forget(event.world);
	}
}

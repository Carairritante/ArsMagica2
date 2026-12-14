package am2.spell.telekinesis;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerUseItemEvent;
import net.minecraftforge.event.world.WorldEvent;

/** Moves the Arcane Hand every server tick and lets go when its caster or world leaves. */
public final class ArcaneHandEvents {
	@SubscribeEvent
	public void tick(TickEvent.ServerTickEvent event){
		if (event.phase == TickEvent.Phase.START){
			ArcaneHand.parry();
			return;
		}
		ArcaneHand.tick();
		Hooks.tick();
		HeldPlayers.tick();
		Impacts.tick();
	}

	/** A player let go or thrown by the hand takes no fall damage (a throw hurts where it hits instead). */
	@SubscribeEvent
	public void fall(LivingFallEvent event){
		if (event.entityLiving.worldObj.isRemote) return;
		if (event.entityLiving instanceof EntityPlayer ? HeldPlayers.protectsFall((EntityPlayer)event.entityLiving)
				: Impacts.judges(event.entityLiving)) event.setCanceled(true);
	}

	/** Letting go of the use button ends the press, even when it is pressed again at once. */
	@SubscribeEvent
	public void stoppedUsing(PlayerUseItemEvent.Stop event){
		if (!event.entityPlayer.worldObj.isRemote) ArcaneHand.released(event.entityPlayer);
	}

	@SubscribeEvent
	public void logout(PlayerEvent.PlayerLoggedOutEvent event){
		ArcaneHand.forget(event.player);
		Hooks.forget(event.player);
	}

	@SubscribeEvent
	public void unload(WorldEvent.Unload event){
		if (event.world.isRemote) return;
		ArcaneHand.forget(event.world);
		Hooks.clear(event.world);
		Impacts.clear(event.world);
	}
}

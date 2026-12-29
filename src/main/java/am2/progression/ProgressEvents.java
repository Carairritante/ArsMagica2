package am2.progression;

import am2.bosses.GuardianCredit;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

/** What the progression listens to. Registered on both buses by the common proxy. */
public final class ProgressEvents{

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void onHurt(LivingHurtEvent event){
		if (event.entity.worldObj.isRemote || event.ammount <= 0) return;
		Entity by = event.source.getEntity();
		if (event.entity instanceof EntityPlayerMP){
			if (by instanceof IMob) MageXp.fought((EntityPlayer)event.entity);
		}else if (event.entity instanceof IMob){
			EntityPlayerMP player = GuardianCredit.owner(by);
			if (player == null) player = GuardianCredit.owner(event.source.getSourceOfDamage());
			if (player != null) MageXp.fought(player);
		}
	}

	@SubscribeEvent
	public void onLogout(PlayerEvent.PlayerLoggedOutEvent event){
		MageXp.left(event.player);
	}
}

package am2.progression;

import am2.bosses.GuardianCredit;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;

/** What the progression listens to. Registered on both buses by the common proxy. */
public final class ProgressEvents{

	/** A Golden spell still growing: see {@link GoldenStage}. The Colossus Hand and the Tornado do it where they strike. */
	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void onGolden(LivingHurtEvent event){
		if (!ProgressConfig.goldenStages || !(event.source.getEntity() instanceof EntityPlayer)) return;
		if ("worldSlash".equals(event.source.damageType) || "arsenal".equals(event.source.damageType))
			event.ammount *= GoldenStage.power((EntityPlayer)event.source.getEntity());
	}

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void onHurt(LivingHurtEvent event){
		if (event.entity.worldObj.isRemote || event.ammount <= 0) return;
		Entity by = event.source.getEntity();
		if (event.entity instanceof EntityPlayerMP){
			if (by instanceof IMob) MageXp.fought((EntityPlayer)event.entity);
			else if (by instanceof EntityPlayerMP && by != event.entity) GuardianCredit.betrayed((EntityPlayerMP)by, event.entity);
		}else if (event.entity instanceof IMob){
			EntityPlayerMP player = GuardianCredit.owner(by);
			if (player == null) player = GuardianCredit.owner(event.source.getSourceOfDamage());
			if (player != null) MageXp.fought(player);
		}
	}

	@SubscribeEvent
	public void onTick(TickEvent.PlayerTickEvent event){
		if (event.phase == TickEvent.Phase.END && event.player.ticksExisted % 20 == 10 && event.player instanceof EntityPlayerMP
				&& !(event.player instanceof FakePlayer)) MageProgress.check((EntityPlayerMP)event.player);
	}

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void onPlace(BlockEvent.PlaceEvent event){
		used(event.player, event.placedBlock);
	}

	@SubscribeEvent
	public void onUse(PlayerInteractEvent event){
		if (event.action == PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) used(event.entityPlayer, event.world.getBlock(event.x, event.y, event.z));
	}

	private static void used(EntityPlayer player, Block block){
		String step = StepWatch.machine(block);
		if (step != null && player instanceof EntityPlayerMP && !(player instanceof FakePlayer) && !player.capabilities.isCreativeMode) MageProgress.mark(player, step);
	}

	// After PlayerTracker gave back what the player had.
	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void onRespawn(PlayerEvent.PlayerRespawnEvent event){
		if (event.player instanceof EntityPlayerMP) GuardianCredit.deliver((EntityPlayerMP)event.player);
	}

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void onLogin(PlayerEvent.PlayerLoggedInEvent event){
		if (event.player instanceof EntityPlayerMP && event.player.isEntityAlive()) GuardianCredit.deliver((EntityPlayerMP)event.player);
	}

	/** The server is going down: what was only in memory must not reach the next world. */
	public static void serverStopping(){
		MageXp.clear();
		GuardianCredit.forgetWaiting();
	}

	@SubscribeEvent
	public void onLogout(PlayerEvent.PlayerLoggedOutEvent event){
		MageXp.left(event.player);
	}
}

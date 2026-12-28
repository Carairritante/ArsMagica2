package am2.spell.arsenal;

import am2.api.events.SpellCastingEvent;
import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.event.entity.living.EnderTeleportEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import java.util.Map;
import java.util.WeakHashMap;

/** The two things the Arsenal needs to hear about on the Forge bus (server). */
public final class ArsenalEvents {
	private static final class Click {
		final int x, y, z;
		final boolean allowed;
		final long time;

		Click(int x, int y, int z, boolean allowed, long time){
			this.x = x;
			this.y = y;
			this.z = z;
			this.allowed = allowed;
			this.time = time;
		}
	}

	private static final Map<EntityPlayer, Click> CLICKS = new WeakHashMap<EntityPlayer, Click>();

	/**
	 * What the protection mods decided about the click on a block, heard last of all: the cancelled events too.
	 * Linking a chest is allowed to whoever could open it.
	 */
	@SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
	public void onInteract(PlayerInteractEvent event){
		if (event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK || event.world.isRemote) return;
		boolean allowed = !event.isCanceled() && event.useBlock != Event.Result.DENY;
		CLICKS.put(event.entityPlayer, new Click(event.x, event.y, event.z, allowed, event.world.getTotalWorldTime()));
	}

	static boolean allowed(EntityPlayerMP player, int x, int y, int z){
		Click click = CLICKS.get(player);
		return click != null && click.allowed && click.x == x && click.y == y && click.z == z
				&& player.worldObj.getTotalWorldTime() - click.time <= 2;
	}

	/** The rain's waves. */
	@SubscribeEvent
	public void onServerTick(TickEvent.ServerTickEvent event){
		if (event.phase != TickEvent.Phase.END) return;
		ArsenalRain.tick();
		ArsenalCrater.tick();
		ArsenalChains.tick();
		ArsenalLift.tick();
	}

	/** The end of the jump, and the way down, do not hurt. */
	@SubscribeEvent
	public void onFall(LivingFallEvent event){
		if (event.entityLiving instanceof EntityPlayer && !event.entityLiving.worldObj.isRemote
				&& ArsenalLift.protectsFall((EntityPlayer)event.entityLiving)) event.setCanceled(true);
	}

	/** A world that goes away takes the jumps of its players with it. */
	@SubscribeEvent
	public void onUnload(WorldEvent.Unload event){
		if (event.world.isRemote) return;
		ArsenalLift.forgetWorld(event.world);
		ArsenalChains.forgetWorld(event.world);
		ArsenalRain.forgetWorld(event.world);
		ArsenalCrater.forgetWorld(event.world);
	}

	/** Whatever the targets give back (thorns, reflection) does not reach the caster of the rain. */
	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void onAttacked(LivingAttackEvent event){
		if (ArsenalRain.dealingTo(event.entityLiving)) event.setCanceled(true);
	}

	/** A channel that ends by itself (another item in the hand, death) closes the gates for everyone. */
	@SubscribeEvent
	public void onPlayerTick(TickEvent.PlayerTickEvent event){
		if (event.phase != TickEvent.Phase.END || event.player.worldObj.isRemote || ArsenalChannel.holding().isEmpty()) return;
		if (!(event.player instanceof EntityPlayerMP) || !ArsenalChannel.holding().containsKey(event.player.getUniqueID())) return;
		if (event.player.isUsingItem() && !event.player.isDead && ArsenalChannel.isArsenal(event.player.getHeldItem())) return;
		ArsenalChannel.lost((EntityPlayerMP)event.player);
	}

	@SubscribeEvent
	public void onLogout(PlayerEvent.PlayerLoggedOutEvent event){
		if (event.player instanceof EntityPlayerMP) ArsenalChannel.lost((EntityPlayerMP)event.player);
		ArsenalLift.forget(event.player);
		ArsenalChains.forget(event.player);
	}

	/** No ender pearl, blink of an enderman or random teleport out of the golden chains. */
	@SubscribeEvent(priority = EventPriority.HIGH)
	public void onTeleport(EnderTeleportEvent event){
		if (!event.entityLiving.worldObj.isRemote && ArsenalChains.holds(event.entityLiving)) event.setCanceled(true);
	}

	/** Only the channel casts it: not a spell book, a rune or a zone. */
	@SubscribeEvent(priority = EventPriority.HIGH)
	public void onSpellCast(SpellCastingEvent.Pre event){
		if (ArsenalCast.casting() || !ArsenalChannel.isArsenal(event.stack)) return;
		event.setCanceled(true);
		if (event.caster instanceof EntityPlayerMP && !event.caster.worldObj.isRemote)
			ArsenalCast.tell((EntityPlayerMP)event.caster, EnumChatFormatting.RED, "onlyChannel");
	}
}

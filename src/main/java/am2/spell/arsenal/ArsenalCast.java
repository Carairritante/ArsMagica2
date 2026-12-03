package am2.spell.arsenal;

import am2.api.events.ManaCostEvent;
import am2.api.events.SpellCastingEvent;
import am2.api.spell.ItemSpellBase;
import am2.api.spell.enums.SpellCastResult;
import am2.playerextensions.ExtendedProperties;
import am2.spell.SpellUtils;
import am2.spell.SpellUtils.SpellRequirements;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.common.MinecraftForge;

/**
 * The cast of the Arsenal, done by hand rather than by a spell shape: the same checks and the same price as any
 * spell (events, mana, burnout), but only when the channel is complete.
 */
final class ArsenalCast {
	private static final ThreadLocal<Integer> OURS = new ThreadLocal<Integer>();

	private ArsenalCast(){}

	/** True while this class itself posts the casting event, which any other cast of this spell must not pass. */
	static boolean casting(){
		Integer depth = OURS.get();
		return depth != null && depth > 0;
	}

	private static ItemStack parsed(ItemStack stack){
		return SpellUtils.instance.constructSpellStack(stack);
	}

	/** The language key of what stops the cast, or null when it may go on. */
	static String check(EntityPlayerMP player, ItemStack stack){
		ItemStack spell = parsed(stack);
		SpellRequirements requirements = SpellUtils.instance.getSpellRequirements(spell, player);
		ManaCostEvent cost = new ManaCostEvent(spell, player, requirements.manaCost, requirements.burnout);
		MinecraftForge.EVENT_BUS.post(cost);
		SpellCastingEvent.Pre event = new SpellCastingEvent().new Pre(spell, (ItemSpellBase)spell.getItem(), player, cost.manaCost, cost.burnout, false);
		OURS.set(1);
		try {
			if (MinecraftForge.EVENT_BUS.post(event)) return "locked";
		} finally {
			OURS.remove();
		}
		return SpellUtils.instance.casterHasMana(player, cost.manaCost) ? null : "mana";
	}

	/** Pays for the spell. */
	private static void charge(EntityPlayerMP player, ItemStack stack){
		ItemStack spell = parsed(stack);
		SpellRequirements requirements = SpellUtils.instance.getSpellRequirements(spell, player);
		ManaCostEvent cost = new ManaCostEvent(spell, player, requirements.manaCost, requirements.burnout);
		MinecraftForge.EVENT_BUS.post(cost);
		ExtendedProperties.For(player).deductMana(cost.manaCost);
		ExtendedProperties.For(player).addBurnout(cost.burnout);
		MinecraftForge.EVENT_BUS.post(new SpellCastingEvent().new Post(spell, (ItemSpellBase)spell.getItem(), player, cost.manaCost, cost.burnout, false, SpellCastResult.SUCCESS));
	}

	static void tell(EntityPlayerMP player, EnumChatFormatting colour, String key, Object... args){
		// a fake player of some machine has no connection to talk to
		if (player.playerNetServerHandler == null) return;
		ChatComponentTranslation message = new ChatComponentTranslation("am2.arsenal." + key, args);
		message.getChatStyle().setColor(colour);
		player.addChatMessage(message);
	}

	/** Says why not (once in a while) and tells the screen to stop holding the item. */
	static boolean refuse(EntityPlayerMP player, String key, Object... args){
		if (ArsenalCooldown.shouldTell(player, key)) tell(player, EnumChatFormatting.RED, key, args);
		ArsenalPackets.send(player, ArsenalPackets.REFUSED, 0, 0, false);
		return false;
	}

	/** The channel was running and cannot end in a cast: refuse, and close the gates for everyone. */
	private static boolean abort(EntityPlayerMP player, String key){
		refuse(player, key);
		ArsenalPackets.showStop(player);
		return false;
	}

	/** The channel is complete: look again at the arsenal, pay, start the wait. */
	static boolean fire(EntityPlayerMP player, ItemStack stack, ArsenalChannel.Channel at){
		ArsenalLink.Resolved found = ArsenalLink.resolve(player, stack);
		if (found.status != ArsenalLink.Status.OK) return abort(player, found.status.key());
		ArsenalSwords.Arsenal arsenal = ArsenalSwords.collect(found);
		if (arsenal.isEmpty()) return abort(player, "noSwords");
		String problem = check(player, stack);
		if (problem != null) return abort(player, problem);
		charge(player, stack);
		ArsenalCooldown.start(player, arsenal.infinite);
		ArsenalCooldown.lock(player);
		ArsenalPackets.send(player, ArsenalPackets.FIRED, 0, arsenal.total(), arsenal.infinite);
		ArsenalPackets.showFire(player);
		ArsenalRain.begin(player, arsenal, at);
		tell(player, EnumChatFormatting.GOLD, arsenal.infinite ? "firedInfinity" : "fired", arsenal.total());
		return true;
	}
}

package am2.spell.arsenal;

import am2.AMCore;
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
	static String check(EntityPlayerMP player, ItemStack stack, double power){
		ItemStack spell = parsed(stack);
		SpellRequirements requirements = SpellUtils.instance.getSpellRequirements(spell, player);
		ManaCostEvent cost = new ManaCostEvent(spell, player, requirements.manaCost, requirements.burnout);
		MinecraftForge.EVENT_BUS.post(cost);
		float mana = (float)(cost.manaCost * power), burnout = exhaustion(player, cost.burnout * power);
		SpellCastingEvent.Pre event = new SpellCastingEvent().new Pre(spell, (ItemSpellBase)spell.getItem(), player, mana, burnout, false);
		OURS.set(1);
		try {
			if (MinecraftForge.EVENT_BUS.post(event)) return "locked";
		} finally {
			OURS.remove();
		}
		return SpellUtils.instance.casterHasMana(player, mana) ? null : "mana";
	}

	/** While the spell still grows it tires less too: whole, it is more than a mage of level 60 can take. */
	private static float exhaustion(EntityPlayerMP player, double whole){
		return (float)(whole * am2.progression.GoldenStage.power(player));
	}

	/** Pays for the spell, or for the part of it that goes off. */
	private static void charge(EntityPlayerMP player, ItemStack stack, double power){
		ItemStack spell = parsed(stack);
		SpellRequirements requirements = SpellUtils.instance.getSpellRequirements(spell, player);
		ManaCostEvent cost = new ManaCostEvent(spell, player, requirements.manaCost, requirements.burnout);
		MinecraftForge.EVENT_BUS.post(cost);
		float mana = (float)(cost.manaCost * power), burnout = exhaustion(player, cost.burnout * power);
		ExtendedProperties.For(player).deductMana(mana);
		ExtendedProperties.For(player).addBurnout(burnout);
		am2.progression.MageXp.cast(player, am2.spell.SkillManager.instance.getSkill("Arsenal"), mana);
		MinecraftForge.EVENT_BUS.post(new SpellCastingEvent().new Post(spell, (ItemSpellBase)spell.getItem(), player, mana, burnout, false, SpellCastResult.SUCCESS));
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
	private static int abort(EntityPlayerMP player, String key){
		refuse(player, key);
		ArsenalPackets.showStop(player);
		return 0;
	}

	/**
	 * The button was let go in time: look again at the arsenal, pay, start the wait. Below full power it is the quick
	 * rain, which costs and waits in proportion. Returns how many ticks the caster stays in the air, 0 when nothing was cast.
	 */
	static int fire(EntityPlayerMP player, ItemStack stack, ArsenalChannel.Channel at, double power){
		boolean whole = power >= 1.0D;
		ArsenalLink.Resolved found = ArsenalLink.resolve(player, stack);
		if (found.status != ArsenalLink.Status.OK) return abort(player, found.status.key());
		ArsenalSwords.Arsenal arsenal = ArsenalSwords.collect(found);
		// the Infinity Sword only comes with the whole spell
		if (arsenal.isEmpty() || !whole && arsenal.swords.isEmpty()) return abort(player, "noSwords");
		String problem = check(player, stack, power);
		if (problem != null) return abort(player, problem);
		charge(player, stack, power);
		boolean infinite = whole && arsenal.infinite, giant = whole && (arsenal.infinite || AMCore.config.arsenalGiantDamagePercent() > 0);
		ArsenalCooldown.start(player, infinite, power);
		ArsenalCooldown.lock(player);
		ArsenalPackets.send(player, ArsenalPackets.FIRED, giant && at.focus == null ? ArsenalRules.STEER_TICKS : 0, arsenal.total(), infinite);
		ArsenalPackets.showFire(player, power);
		ArsenalRain.begin(player, arsenal, at, power);
		if (whole) tell(player, EnumChatFormatting.GOLD, infinite ? "firedInfinity" : "fired", arsenal.total());
		else tell(player, EnumChatFormatting.GOLD, "firedQuick", (int)Math.round(power * 100.0D));
		return ArsenalRules.HOVER_AFTER_FIRE + (infinite ? ArsenalRules.INFINITY_LATE : 0);
	}
}

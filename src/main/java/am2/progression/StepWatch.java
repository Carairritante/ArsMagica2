package am2.progression;

import am2.blocks.BlocksCommonProxy;
import am2.cinematics.ritual.OrathionRitual;
import am2.items.ItemSpellBook;
import am2.items.ItemsCommonProxy;
import am2.soulbound.TrueSoulboundHelper;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

import java.util.HashSet;
import java.util.Set;

/** Notices the steps of the Journey that leave nothing behind in the player's data: something made, or a machine put to work. */
final class StepWatch{
	private StepWatch(){}

	/** What the player carries proves these. */
	static Set<String> carried(EntityPlayer player){
		Set<String> steps = new HashSet<String>();
		for (ItemStack stack : player.inventory.mainInventory) look(stack, steps);
		for (ItemStack stack : player.inventory.armorInventory) look(stack, steps);
		if (OrathionRitual.isVictor(player)) steps.add("orathion");
		return steps;
	}

	private static void look(ItemStack stack, Set<String> steps){
		if (stack == null || stack.getItem() == null) return;
		if (stack.getItem() == ItemsCommonProxy.spell){
			// a spell comes out of the altar, and its recipe out of the table
			steps.add("altar");
			steps.add("inscribe");
		}else if (stack.getItem() == Items.written_book){
			if (stack.hasTagCompound() && stack.getTagCompound().getBoolean("spellFinalized")) steps.add("inscribe");
		}else if (stack.getItem() instanceof ItemSpellBook){
			steps.add("spellbook");
		}else if (stack.getItem() == ItemsCommonProxy.astralCompass){
			steps.add("astral");
		}
		if (TrueSoulboundHelper.isTrueSoulbound(stack)) steps.add("soulbound");
	}

	/** Placing one of these, or using one that a ritual made, proves the step. */
	static String machine(Block block){
		if (block == BlocksCommonProxy.obelisk) return "obelisk";
		if (block == BlocksCommonProxy.essenceRefiner) return "refiner";
		if (block == BlocksCommonProxy.blackAurem) return "blackaurem";
		if (block == BlocksCommonProxy.celestialPrism) return "prism";
		if (block == BlocksCommonProxy.manaBattery) return "battery";
		return null;
	}
}

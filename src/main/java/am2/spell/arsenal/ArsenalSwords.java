package am2.spell.arsenal;

import am2.AMCore;
import am2.interop.ArsenalWeaponCompat;
import com.google.common.collect.Multimap;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the swords out of a container (a chest or an ME network). Only reads: it works on copies of one of each kind
 * and never touches what is stored.
 */
public final class ArsenalSwords {

	public static final class Sword {
		/** A copy, never the stored stack. */
		public final ItemStack stack;
		public final String name;
		public final int meta;
		public final double attack;

		Sword(ItemStack stack, String name, int meta, double attack){
			this.stack = stack;
			this.name = name;
			this.meta = meta;
			this.attack = attack;
		}
	}

	public static final class Arsenal {
		/** The strongest first, one of each kind, without the Infinity Sword. */
		public final List<Sword> swords;
		/** The Infinity Sword of Avaritia is there: it is always the last one, and alone. */
		public final boolean infinite;
		/** A copy of the Infinity Sword that was in the chest, or null. */
		public final ItemStack infinityStack;

		Arsenal(List<Sword> swords, boolean infinite, ItemStack infinityStack){
			this.swords = swords;
			this.infinite = infinite;
			this.infinityStack = infinityStack;
		}

		public boolean isEmpty(){
			return swords.isEmpty() && !infinite;
		}

		/** How many sword types are thrown, the infinite one included. */
		public int total(){
			return swords.size() + (infinite ? 1 : 0);
		}
	}

	private ArsenalSwords(){}

	/** What the Arsenal takes from a container: judged by item and damage alone, so a network can be asked before anything is copied. */
	public interface Wanted {
		boolean wants(Item item, int meta);
	}

	/** The swords, the Infinity Sword and what the options add, minus what the options block. */
	private static final class Choice implements Wanted {
		private final Item infinity = GameRegistry.findItem("Avaritia", "Infinity_Sword");
		private final String extra = AMCore.config.arsenalExtraWeapons(), blocked = AMCore.config.arsenalBlockedWeapons();

		@Override
		public boolean wants(Item item, int meta){
			// the cheap questions first: a network may be asked about thousands of items
			boolean weapon = item instanceof ItemSword || ArsenalWeaponCompat.tinkers(item);
			if (item != infinity && !weapon && extra.length() == 0) return false;
			String name = Item.itemRegistry.getNameForObject(item);
			if (name == null || ArsenalRules.listed(blocked, name, meta)) return false;
			return item == infinity || weapon || ArsenalRules.listed(extra, name, meta);
		}
	}

	/** The swords of whatever the link points at: a chest (or any inventory) or the stored items of an ME network. */
	public static Arsenal collect(ArsenalLink.Resolved found){
		if (found.network){
			List<ItemStack> stacks = ArsenalLink.networkStacks(found, new Choice());
			return collect(stacks);
		}
		return found.inventory == null ? collect(new ArrayList<ItemStack>()) : collect(found.inventory);
	}

	public static Arsenal collect(IInventory inventory){
		List<ItemStack> stacks = new ArrayList<ItemStack>(inventory.getSizeInventory());
		for (int slot = 0; slot < inventory.getSizeInventory(); slot++){
			ItemStack stored = inventory.getStackInSlot(slot);
			if (stored != null) stacks.add(stored);
		}
		return collect(stacks);
	}

	private static Arsenal collect(List<ItemStack> stacks){
		Choice choice = new Choice();
		Item infinity = choice.infinity;
		Map<String, Sword> best = new HashMap<String, Sword>();
		boolean infinite = false;
		ItemStack infinityStack = null;
		for (ItemStack stored : stacks){
			if (stored == null || stored.getItem() == null) continue;
			Item item = stored.getItem();
			int meta = stored.getItemDamage();
			if (!choice.wants(item, meta)) continue;
			String name = Item.itemRegistry.getNameForObject(item);
			if (item == infinity){
				infinite = true;
				if (infinityStack == null){
					infinityStack = stored.copy();
					infinityStack.stackSize = 1;
				}
				continue;
			}
			if (ArsenalWeaponCompat.broken(stored)) continue;
			// what a Tinkers' weapon calls its damage value is its wear: one of each shape, the strongest
			if (ArsenalWeaponCompat.tinkers(item)) meta = 0;
			ItemStack copy = stored.copy();
			copy.stackSize = 1;
			Sword sword = new Sword(copy, name, meta, attackOf(copy, null));
			String kind = name + "@" + meta;
			Sword had = best.get(kind);
			if (had == null || sword.attack > had.attack) best.put(kind, sword);
		}
		List<Sword> all = new ArrayList<Sword>(best.values());
		List<Sword> strongest = ArsenalRules.strongest(all, new Comparator<Sword>(){
			@Override
			public int compare(Sword a, Sword b){
				int byAttack = Double.compare(a.attack, b.attack);
				return byAttack != 0 ? byAttack : b.name.compareTo(a.name);
			}
		}, Math.min(ArsenalRules.MAX_TYPES, AMCore.config.arsenalMaxTypes()));
		return new Arsenal(strongest, infinite, infinityStack);
	}

	/**
	 * What the weapon adds to an attack: its own modifiers and its damage enchantments, as on a held weapon. Against a
	 * target, Smite and Bane of Arthropods count against their kind; it may be null.
	 */
	static double attackOf(ItemStack stack, EntityLivingBase target){
		Double own = ArsenalWeaponCompat.attack(stack, target);
		if (own != null) return own;
		EnumCreatureAttribute kind = target == null ? EnumCreatureAttribute.UNDEFINED : target.getCreatureAttribute();
		double attack = 0;
		try {
			Multimap modifiers = stack.getAttributeModifiers();
			for (Object each : modifiers.get(SharedMonsterAttributes.attackDamage.getAttributeUnlocalizedName())){
				AttributeModifier modifier = (AttributeModifier)each;
				if (modifier.getOperation() == 0) attack += modifier.getAmount();
			}
			attack += EnchantmentHelper.func_152377_a(stack, kind);
		} catch (RuntimeException e){
			am2.LogHelper.warn("Arsenal: cannot read the attack of %s: %s", stack.getUnlocalizedName(), e.toString());
		}
		return attack;
	}
}

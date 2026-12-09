package am2.interop;

import am2.LogHelper;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import java.lang.reflect.Method;
import java.util.List;

/**
 * The attack of weapons that do not keep it in the vanilla attribute, for the Arsenal: Tinkers' Construct (in the tool's
 * own NBT) and Draconic Evolution (which empties the attribute and deals the damage itself). By reflection, so neither
 * mod is needed.
 */
public final class ArsenalWeaponCompat {

	private static final Class<?> TINKERS_WEAPON = find("tconstruct.library.tools.Weapon");
	/** A weapon in all but its place in the class tree. */
	private static final Class<?> TINKERS_BATTLEAXE = find("tconstruct.items.tools.Battleaxe");
	private static final Class<?> DRACONIC_WEAPON = find("com.brandon3055.draconicevolution.common.items.weapons.IEnergyContainerWeaponItem");

	private static boolean warned;

	private ArsenalWeaponCompat(){}

	private static Class<?> find(String name){
		try {
			return Class.forName(name, false, ArsenalWeaponCompat.class.getClassLoader());
		} catch (Throwable e){
			return null;
		}
	}

	/** A melee weapon of Tinkers' Construct: not an ItemSword, and its look and strength are in its NBT. */
	public static boolean tinkers(Item item){
		return TINKERS_WEAPON != null && TINKERS_WEAPON.isInstance(item) || TINKERS_BATTLEAXE != null && TINKERS_BATTLEAXE.isInstance(item);
	}

	/** A Tinkers' weapon that is broken, or was never assembled: it hurts nobody. */
	public static boolean broken(ItemStack stack){
		if (!tinkers(stack.getItem())) return false;
		NBTTagCompound root = stack.getTagCompound();
		return root == null || !root.hasKey("InfiTool") || root.getCompoundTag("InfiTool").getBoolean("Broken");
	}

	/** What a client needs to draw the weapon, or null when the item alone is enough. */
	public static NBTTagCompound look(ItemStack stack){
		if (!tinkers(stack.getItem()) || stack.getTagCompound() == null) return null;
		NBTTagCompound look = new NBTTagCompound();
		look.setTag("InfiTool", stack.getTagCompound().getCompoundTag("InfiTool").copy());
		return look;
	}

	/** What the weapon deals, against the target when there is one; null when its mod has no say in it. */
	public static Double attack(ItemStack stack, EntityLivingBase target){
		Item item = stack.getItem();
		try {
			if (tinkers(item)) return tinkersAttack(stack, target);
			if (DRACONIC_WEAPON != null && DRACONIC_WEAPON.isInstance(item)) return draconicAttack(stack, target);
		} catch (Throwable e){
			if (!warned){
				warned = true;
				LogHelper.warn("Arsenal: cannot read the attack of %s the way its mod does: %s", stack.getUnlocalizedName(), e.toString());
			}
		}
		return null;
	}

	/** As AbilityHelper.calcDamage, without the wielder's potions and without the side effects of a real blow. */
	private static double tinkersAttack(ItemStack stack, EntityLivingBase target) throws Exception{
		if (broken(stack)) return 0.0D;
		Item item = stack.getItem();
		NBTTagCompound root = stack.getTagCompound();
		NBTTagCompound tags = root.getCompoundTag("InfiTool");
		Class<?> toolCore = find("tconstruct.library.tools.ToolCore");
		Method stonebound = find("tconstruct.library.tools.AbilityHelper").getMethod("calcStoneboundBonus", toolCore, NBTTagCompound.class);
		int damage = (int)(tags.getInteger("Attack") - (Float)stonebound.invoke(null, item, tags));

		Method extra = find("tconstruct.library.ActiveToolMod").getMethod("attackDamage", int.class, int.class, toolCore, NBTTagCompound.class,
				NBTTagCompound.class, ItemStack.class, EntityLivingBase.class, Entity.class);
		int bonus = 0;
		for (Object modifier : (List<?>)find("tconstruct.library.TConstructRegistry").getField("activeModifiers").get(null)){
			try {
				bonus = (Integer)extra.invoke(modifier, bonus, damage, item, root, tags, stack, null, target);
			} catch (Exception e){
				// one modifier that wants a wielder must not take the others with it
			}
		}
		damage += bonus;
		float shape = (Float)item.getClass().getMethod("getDamageModifier").invoke(item);
		EnumCreatureAttribute kind = target == null ? EnumCreatureAttribute.UNDEFINED : target.getCreatureAttribute();
		return Math.max(1, (int)(damage * shape)) + EnchantmentHelper.func_152377_a(stack, kind);
	}

	/** As ToolHandler.AOEAttack: the mod's own number, cut to what the stored energy pays for. Nothing is spent. */
	private static double draconicAttack(ItemStack stack, EntityLivingBase target) throws Exception{
		Method against = find("com.brandon3055.draconicevolution.common.items.tools.baseclasses.ToolHandler")
				.getMethod("getDamageAgainstEntity", ItemStack.class, Entity.class);
		float damage = (Float)against.invoke(null, stack, target);
		int perAttack = (Integer)DRACONIC_WEAPON.getMethod("getEnergyPerAttack").invoke(stack.getItem());
		int stored = (Integer)DRACONIC_WEAPON.getMethod("getEnergyStored", ItemStack.class).invoke(stack.getItem(), stack);
		if (perAttack > 0 && (long)damage * perAttack > stored) return stored / perAttack;
		return damage;
	}
}

package am2.armor.earth;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

/** What the chestplate remembers, in the item itself: everyone who sees it worn knows it too. */
public final class EarthArmorState {
	private static final String PLATES = "EarthPlates", RAGE = "EarthRage", HEART = "EarthHeart";

	private EarthArmorState(){}

	public static int plates(ItemStack stack){
		NBTTagCompound tag = stack.stackTagCompound;
		return tag == null || !tag.hasKey(PLATES) ? EarthArmorRules.PLATES : Math.max(0, Math.min(EarthArmorRules.PLATES, tag.getByte(PLATES)));
	}

	/** Ticks it goes on burning. */
	public static int rage(ItemStack stack, long now){
		return left(stack, RAGE, now, EarthArmorRules.RAGE);
	}

	/** Ticks until its heart can save its wearer again. */
	public static int rest(ItemStack stack, long now){
		return left(stack, HEART, now, EarthArmorRules.HEART_REST);
	}

	private static int left(ItemStack stack, String key, long now, int most){
		return stack.stackTagCompound == null ? 0 : EarthArmorRules.left(stack.stackTagCompound.getLong(key), now, most);
	}

	static void plates(ItemStack stack, int plates){
		tag(stack).setByte(PLATES, (byte)plates);
	}

	static void awake(ItemStack stack, long now){
		tag(stack).setLong(RAGE, now + EarthArmorRules.RAGE);
		tag(stack).setLong(HEART, now + EarthArmorRules.HEART_REST);
	}

	private static NBTTagCompound tag(ItemStack stack){
		if (stack.stackTagCompound == null) stack.stackTagCompound = new NBTTagCompound();
		return stack.stackTagCompound;
	}
}

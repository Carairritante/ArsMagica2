package am2.armor.archmage;

import am2.items.ItemsCommonProxy;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/** The numbers of the Archmage's armour, and who wears it. */
public final class ArchmageRules {
	/** As the game counts what one wears. */
	public static final int BOOTS = 0, LEGGINGS = 1, ROBE = 2, HOOD = 3;

	/** Hood: what whoever hits him takes back, and how much more he does to what burns. */
	public static final float RETALIATION = 6.0F, BURNING = 1.25F;
	public static final int RETALIATION_EVERY = 10, IGNITE_SECONDS = 5;
	/** Robe: absorption it builds up, how much each second, and what a blow of his hand adds. */
	public static final float SHELL = 60.0F, SHELL_EACH = 2.0F, FIST = 8.0F;
	/** Leggings: what is left of the mana and of the burnout a spell costs. */
	public static final float MANA = 0.80F, BURNOUT = 0.60F;
	/** Boots: how often a blow goes through him, and the ticks before it can again. */
	public static final float STEP_CHANCE = 0.30F;
	public static final int STEP_EVERY = 24;

	/** The whole set: strength and length of his spells, and the time his mana takes to come back. */
	public static final float SPELLS = 1.35F, DURATION = 2.5F, REGEN = 0.35F;
	/** Four spells light the four stones; then, for a while, his magic is supreme. A stone needs a moment between spells. */
	public static final int STONES = 4, STONE_EVERY = 8, SUPREME = 120;
	public static final float SUPREME_SPELLS = 2.0F;
	/** Ticks until he can rise from the ashes again, how much life he rises with, how far the fire goes and what it does. */
	public static final int REBIRTH_EVERY = 6000, REBIRTH_SAFE = 60;
	public static final float REBIRTH_LIFE = 0.6F, REBIRTH_FIRE = 20.0F;
	public static final double REBIRTH_REACH = 9.0D;
	/** His domain, in ticks and blocks. A blow takes a share of the life of a common creature, up to a limit, over the damage. */
	public static final int DOMAIN = 200, DOMAIN_FIRST = 20, DOMAIN_EVERY = 12, DOMAIN_AGAIN = 1200, DOMAIN_MOST = 12;
	public static final double DOMAIN_REACH = 14.0D, DOMAIN_HIGH = 8.0D;
	public static final float DOMAIN_DAMAGE = 12.0F, DOMAIN_SHARE = 0.04F, DOMAIN_SHARE_MOST = 40.0F, DOMAIN_SHELTER = 0.5F, DOMAIN_MANA = 0.02F;

	private ArchmageRules(){}

	private static Item item(int slot){
		return slot == BOOTS ? ItemsCommonProxy.archmageBoots : slot == LEGGINGS ? ItemsCommonProxy.archmageLeggings : slot == ROBE ? ItemsCommonProxy.archmageArmor : ItemsCommonProxy.archmageHood;
	}

	public static boolean wears(EntityLivingBase who, int slot){
		ItemStack stack = who == null ? null : who.getEquipmentInSlot(slot + 1);
		return stack != null && stack.getItem() == item(slot);
	}

	public static boolean full(EntityLivingBase who){
		for (int i = 0; i < 4; i++) if (!wears(who, i)) return false;
		return true;
	}

	/** What a blow of his domain does to a creature with this much life. The Guardians only take the plain damage. */
	public static float domainDamage(float maxHealth, boolean guardian){
		return guardian ? DOMAIN_DAMAGE : DOMAIN_DAMAGE + Math.min(DOMAIN_SHARE_MOST, Math.max(0, maxHealth) * DOMAIN_SHARE);
	}

	/** Which of the four stones strikes: they take turns. */
	public static int stone(int blow){
		return blow & 3;
	}
}

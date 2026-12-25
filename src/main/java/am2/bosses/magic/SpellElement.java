package am2.bosses.magic;

import am2.damage.DamageSourceFire;
import am2.damage.DamageSourceFrost;
import am2.damage.DamageSourceHoly;
import am2.damage.DamageSourceLightning;
import am2.damage.DamageSourceWind;
import am2.spell.SpellHelper;
import net.minecraft.util.DamageSource;

/** What kind of magic a blow is, as a Guardian feels it. NONE is a sword, a fall, anything that is not magic. */
public enum SpellElement{
	NONE(0xFFFFFF),
	FIRE(0xFF6A1E),
	FROST(0x7FE0FF),
	LIGHTNING(0xFFF04A),
	WIND(0xD6FFE8),
	WATER(0x2F7BFF),
	EARTH(0xB98046),
	HOLY(0xFFF2B0),
	DARK(0x7A3BB8),
	ARCANE(0xE04BFF);

	/** Red, green, blue. */
	public final int colour;

	SpellElement(int colour){
		this.colour = colour;
	}

	public static SpellElement of(DamageSource source){
		if (source.getEntity() == null && !SpellHelper.striking) return NONE;
		if (source instanceof DamageSourceFrost) return FROST;
		if (source instanceof DamageSourceLightning) return LIGHTNING;
		if (source instanceof DamageSourceWind) return WIND;
		if (source instanceof DamageSourceHoly) return HOLY;
		String type = source.getDamageType();
		if (source instanceof DamageSourceFire || source.isFireDamage()) return FIRE;
		if (type.equals("drown")) return WATER;
		if (type.equals("wither")) return DARK;
		if (source.isMagicDamage() || type.startsWith("arcanehand") || type.equals("arsenal") || type.equals("slash") || type.equals("worldSlash")) return ARCANE;
		// the physical damage of a spell has the source of a sword
		return SpellHelper.striking ? EARTH : NONE;
	}

	public static SpellElement byId(int id){
		SpellElement[] all = values();
		return id >= 0 && id < all.length ? all[id] : NONE;
	}
}

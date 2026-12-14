package am2.damage;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EntityDamageSource;

/**
 * Cut by the Dismantle (Silver) or World Slash (Golden) spell: counts as the caster's own attack, armour does not
 * help, and the death message says how.
 */
public class DamageSourceSlash extends EntityDamageSource{
	public DamageSourceSlash(EntityPlayer caster, boolean golden){
		super(golden ? "worldSlash" : "slash", caster);
		setDamageBypassesArmor();
		setMagicDamage();
	}
}

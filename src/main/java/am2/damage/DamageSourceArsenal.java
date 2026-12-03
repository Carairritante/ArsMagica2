package am2.damage;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EntityDamageSource;

/**
 * Hit by the Arsenal of Kings. It counts as the caster's attack (drops, PvP and team rules) and, being spell damage,
 * leaves Custom NPCs alone. The piercing half of every wave goes through armour, Protection and Resistance.
 */
public class DamageSourceArsenal extends EntityDamageSource{
	public DamageSourceArsenal(EntityPlayer caster, boolean piercing){
		super("arsenal", caster);
		if (piercing){
			setDamageBypassesArmor();
			setDamageIsAbsolute();
		}
	}
}

package am2.damage;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EntityDamageSource;

/**
 * Hit by something the Arcane Hand threw. It counts as the thrower's attack (drops, PvP and team rules) and,
 * being spell damage, leaves Custom NPCs alone.
 */
public class DamageSourceArcaneHand extends EntityDamageSource{
	public DamageSourceArcaneHand(EntityPlayer thrower){
		super("arcanehand", thrower);
	}
}

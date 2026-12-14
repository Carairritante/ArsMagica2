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

	/** @param tearing torn apart limb by limb by the Colossus Hand: its own death message, and armour does not help */
	public DamageSourceArcaneHand(EntityPlayer thrower, boolean tearing){
		super(tearing ? "arcanehandDismember" : "arcanehand", thrower);
		if (tearing) setDamageBypassesArmor();
	}
}

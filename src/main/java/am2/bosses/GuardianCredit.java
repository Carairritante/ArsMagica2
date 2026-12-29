package am2.bosses;

import am2.cinematics.AMCinematics;
import am2.entities.EntitySpellEffect;
import am2.entities.EntitySpellProjectile;
import am2.playerextensions.ExtendedProperties;
import am2.utility.EntityUtilities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.util.DamageSource;
import net.minecraftforge.common.util.FakePlayer;

/** Called after the Forge death hook returns. No nearby player, target or arena owner guesses. */
public final class GuardianCredit {
    private GuardianCredit() {}

    static void award(AM2Boss boss, DamageSource source, EntityPlayer last, int recent) {
        GuardianProgress guardian = GuardianProgress.of(boss);
        if (guardian == null || source == null) return;
        Entity actor = source.getEntity(), immediate = source.getSourceOfDamage();
        EntityPlayerMP player = owner(actor);
        if (player == null && immediate != actor) player = owner(immediate);
        if (player == null && residual(source, recent)) player = owner(last);
        if (player == null || player.worldObj != boss.worldObj || player.isDead
                || boss.worldObj.getEntityByID(player.getEntityId()) != player) return;

        ExtendedProperties props = ExtendedProperties.For(player);
        if (!guardian.record(props)) return;
        player.addChatMessage(guardian.status(props));
        AMCinematics.guardianDefeated(player, guardian, boss.posX, boss.posZ);
    }

    // Only source-less finishing damage may use Minecraft's own short player combat window.
    static boolean residual(DamageSource source, int recent) {
        return recent > 0 && source.getEntity() == null && source.getSourceOfDamage() == null
                && (source == DamageSource.onFire || source == DamageSource.wither || source == DamageSource.fall
                || source == DamageSource.drown || source.isMagicDamage() || source.isExplosion());
    }

    /** The real player behind a blow: its own hand, a projectile, a spell effect or a summon. */
    public static EntityPlayerMP owner(Entity actor) {
        // A projectile can belong to a summon. Bound the chain even for malformed mod entities.
        for (int depth = 0; actor != null && depth < 4; depth++) {
            if (actor instanceof EntityPlayer) {
                return actor instanceof EntityPlayerMP && !(actor instanceof FakePlayer) ? (EntityPlayerMP) actor : null;
            }
            if (actor instanceof EntitySpellProjectile) actor = ((EntitySpellProjectile) actor).thrownBy();
            else if (actor instanceof EntitySpellEffect) actor = byId(actor, ((EntitySpellEffect) actor).getCasterEntityID());
            else if (actor instanceof EntityArrow) actor = ((EntityArrow) actor).shootingEntity;
            else if (actor instanceof EntityThrowable) actor = ((EntityThrowable) actor).getThrower();
            else if (actor instanceof EntityFireball) actor = ((EntityFireball) actor).shootingEntity;
            else if (actor instanceof EntityLivingBase && EntityUtilities.isSummon((EntityLivingBase) actor))
                actor = byId(actor, EntityUtilities.getOwner((EntityLivingBase) actor));
            else if (actor instanceof EntityTameable) actor = ((EntityTameable) actor).getOwner();
            else return null;
        }
        return null;
    }

    private static Entity byId(Entity actor, int id) {
        return id > 0 ? actor.worldObj.getEntityByID(id) : null;
    }
}

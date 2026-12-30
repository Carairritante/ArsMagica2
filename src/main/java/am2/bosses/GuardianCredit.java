package am2.bosses;

import am2.cinematics.AMCinematics;
import am2.entities.EntitySpellEffect;
import am2.entities.EntitySpellProjectile;
import am2.progression.ProgressConfig;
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
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Called after the Forge death hook returns. The victory belongs to whoever landed the last blow and to everybody who
 * fought ({@link FightRoll}); standing nearby is never enough.
 */
public final class GuardianCredit {
    private GuardianCredit() {}

    /** Winners who could not get it at once (dead or gone): it waits for them until the server stops. */
    private static final Map<UUID, EnumSet<GuardianProgress>> WAITING = new HashMap<UUID, EnumSet<GuardianProgress>>();

    static void award(AM2Boss boss, DamageSource source, EntityPlayer last, int recent) {
        GuardianProgress guardian = GuardianProgress.of(boss);
        if (guardian == null || source == null) return;
        Entity actor = source.getEntity(), immediate = source.getSourceOfDamage();
        EntityPlayerMP player = owner(actor);
        if (player == null && immediate != actor) player = owner(immediate);
        if (player == null && residual(source, recent)) player = owner(last);
        if (player != null && (player.worldObj != boss.worldObj || player.isDead
                || boss.worldObj.getEntityByID(player.getEntityId()) != player)) player = null;

        Set<UUID> winners = new LinkedHashSet<UUID>();
        if (player != null) winners.add(player.getUniqueID());
        if (ProgressConfig.sharedVictory) winners.addAll(boss.roll.winners(boss.worldObj.getTotalWorldTime()));
        List<String> names = new ArrayList<String>();
        List<EntityPlayerMP> present = new ArrayList<EntityPlayerMP>();
        for (UUID id : winners) {
            EntityPlayerMP winner = online(id);
            if (winner != null) names.add(winner.getCommandSenderName());
            if (winner == null || !winner.isEntityAlive()) {
                EnumSet<GuardianProgress> waiting = WAITING.get(id);
                if (waiting == null) WAITING.put(id, waiting = EnumSet.noneOf(GuardianProgress.class));
                waiting.add(guardian);
            } else {
                present.add(winner);
            }
        }
        for (EntityPlayerMP winner : present) {
            if (names.size() > 1) {
                ChatComponentTranslation together = new ChatComponentTranslation("am2.guardian.together", join(names));
                together.getChatStyle().setColor(EnumChatFormatting.AQUA);
                winner.addChatMessage(together);
            }
            boolean near = winner.worldObj == boss.worldObj && winner.getDistanceSqToEntity(boss) < 128 * 128;
            if (grant(winner, guardian) && near) AMCinematics.guardianDefeated(winner, guardian, boss.posX, boss.posZ);
        }
    }

    static void wounded(AM2Boss boss, DamageSource source) {
        EntityPlayerMP player = owner(source.getEntity());
        if (player == null) player = owner(source.getSourceOfDamage());
        if (player != null) boss.roll.wounded(player.getUniqueID(), boss.worldObj.getTotalWorldTime());
    }

    /** @return whether it was the first time. */
    private static boolean grant(EntityPlayerMP player, GuardianProgress guardian) {
        ExtendedProperties props = ExtendedProperties.For(player);
        if (props == null || !guardian.record(props)) return false;
        player.addChatMessage(guardian.status(props));
        return true;
    }

    /** Called when somebody is back on their feet, after what they had was restored. */
    public static void deliver(EntityPlayerMP player) {
        EnumSet<GuardianProgress> waiting = WAITING.remove(player.getUniqueID());
        if (waiting != null) for (GuardianProgress guardian : waiting) grant(player, guardian);
    }

    public static void forgetWaiting() {
        WAITING.clear();
    }

    /** A spell of one player reached another: whoever helps somebody in the fight is in it too. */
    public static void helped(Entity caster, Entity target) {
        if (caster == target || caster.worldObj.isRemote || !(caster instanceof EntityPlayerMP) || caster instanceof FakePlayer
                || !(target instanceof EntityPlayerMP)) return;
        long now = caster.worldObj.getTotalWorldTime();
        for (AM2Boss boss : around(target))
            boss.roll.helped(caster.getUniqueID(), target.getUniqueID(), now);
    }

    public static void betrayed(EntityPlayerMP by, Entity target) {
        for (AM2Boss boss : around(target)) boss.roll.betrayed(by.getUniqueID());
    }

    @SuppressWarnings("unchecked")
    private static List<AM2Boss> around(Entity at) {
        return at.worldObj.getEntitiesWithinAABB(AM2Boss.class, at.boundingBox.expand(96, 96, 96));
    }

    private static EntityPlayerMP online(UUID id) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null) return null;
        for (Object o : server.getConfigurationManager().playerEntityList)
            if (id.equals(((EntityPlayerMP) o).getUniqueID())) return (EntityPlayerMP) o;
        return null;
    }

    private static String join(List<String> names) {
        StringBuilder text = new StringBuilder();
        for (String name : names) text.append(text.length() == 0 ? "" : ", ").append(name);
        return text.toString();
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

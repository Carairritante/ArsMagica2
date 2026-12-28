package am2.bosses;

import am2.playerextensions.ExtendedProperties;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;

/** One permanent flag per real Guardian. Keep the original fields for NBT, packets and addons. */
public enum GuardianProgress {
    WATER(1, "Water"), EARTH(2, "Earth"), AIR(3, "Air"), ARCANE(4, "Arcane"),
    LIFE(5, "Life"), NATURE(6, "Nature"), LIGHTNING(7, "Lightning"),
    WINTER(8, "Winter"), FIRE(9, "Fire"), ENDER(10, "Ender");

    final String tag;
    public final String translation;

    GuardianProgress(int id, String name) {
        tag = "guardian" + id;
        translation = "entity.arsmagica2.Boss" + name + "Guardian.name";
    }

    static GuardianProgress of(Entity entity) {
        if (entity instanceof EntityWaterGuardian) return ((EntityWaterGuardian) entity).isClone() ? null : WATER;
        if (entity instanceof EntityEarthGuardian) return EARTH;
        if (entity instanceof EntityAirGuardian) return AIR;
        if (entity instanceof EntityArcaneGuardian) return ((EntityArcaneGuardian) entity).isIllusion() ? null : ARCANE;
        if (entity instanceof EntityLifeGuardian) return LIFE;
        if (entity instanceof EntityNatureGuardian) return NATURE;
        if (entity instanceof EntityLightningGuardian) return LIGHTNING;
        if (entity instanceof EntityWinterGuardian) return WINTER;
        if (entity instanceof EntityFireGuardian) return FIRE;
        if (entity instanceof EntityEnderGuardian) return ENDER;
        return null;
    }

    public boolean beaten(ExtendedProperties p) {
        if (p == null) return false;
        switch (this) {
            case WATER: return p.guardian1;
            case EARTH: return p.guardian2;
            case AIR: return p.guardian3;
            case ARCANE: return p.guardian4;
            case LIFE: return p.guardian5;
            case NATURE: return p.guardian6;
            case LIGHTNING: return p.guardian7;
            case WINTER: return p.guardian8;
            case FIRE: return p.guardian9;
            case ENDER: return p.guardian10;
            default: throw new AssertionError(this);
        }
    }

    boolean record(ExtendedProperties p) {
        if (p == null || beaten(p)) return false;
        switch (this) {
            case WATER: p.guardian1 = true; break;
            case EARTH: p.guardian2 = true; break;
            case AIR: p.guardian3 = true; break;
            case ARCANE: p.guardian4 = true; break;
            case LIFE: p.guardian5 = true; break;
            case NATURE: p.guardian6 = true; break;
            case LIGHTNING: p.guardian7 = true; break;
            case WINTER: p.guardian8 = true; break;
            case FIRE: p.guardian9 = true; break;
            case ENDER: p.guardian10 = true; break;
            default: throw new AssertionError(this);
        }
        p.setUpdateFlag(ExtendedProperties.UPD_CURRENT_MANA_FATIGUE);
        p.forceSync();
        return true;
    }

    public static void copyVictories(ExtendedProperties old, ExtendedProperties current) {
        for (GuardianProgress g : values()) if (g.beaten(old)) g.record(current);
    }

    /** A death/dimension snapshot may predate the final hit. Merge only into that player's respawn data. */
    public static void preserveVictories(ExtendedProperties current, NBTTagCompound snapshot) {
        for (GuardianProgress g : values()) if (g.beaten(current)) snapshot.setBoolean(g.tag, true);
    }

    public ChatComponentTranslation status(ExtendedProperties p) {
        boolean won = beaten(p);
        ChatComponentTranslation line = new ChatComponentTranslation(won ? "am2.guardian.won" : "am2.guardian.missing",
                new ChatComponentTranslation(translation));
        line.getChatStyle().setColor(won ? EnumChatFormatting.GREEN : EnumChatFormatting.RED);
        return line;
    }

    public enum Golden {
        TORNADO("Tornado", AIR, LIGHTNING), ARSENAL("Arsenal", ARCANE, ENDER),
        COLOSSUS("ColossusHand", EARTH, FIRE), PASSAGE("Passage", EARTH, ENDER),
        SLASH("WorldSlash", FIRE, ENDER);

        final String skill;
        public final GuardianProgress first, second;

        Golden(String skill, GuardianProgress first, GuardianProgress second) {
            this.skill = skill;
            this.first = first;
            this.second = second;
        }

        public static Golden forSkill(String name) {
            for (Golden pair : values()) if (pair.skill.equalsIgnoreCase(name)) return pair;
            return null;
        }

        public boolean complete(ExtendedProperties p) {
            return first.beaten(p) && second.beaten(p);
        }
    }
}

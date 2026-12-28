package am2.bosses;

import am2.bosses.GuardianProgress.Golden;
import am2.cinematics.server.GuardianVictoryTrigger;
import am2.playerextensions.ExtendedProperties;
import am2.spell.SpellUnlockManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import org.junit.Test;
import static am2.bosses.GuardianProgress.*;
import static org.junit.Assert.*;

public class GuardianProgressTest {
    @Test public void firstKillSetsJustOneLegacyFlagAndQueuesSyncEvenWithoutCinematics() {
        GuardianProgress[] order = {WATER, EARTH, AIR, ARCANE, LIFE, NATURE, LIGHTNING, WINTER, FIRE, ENDER};
        assertEquals(order.length, GuardianProgress.values().length);
        for (int i = 0; i < order.length; i++) {
            GuardianProgress g = order[i];
            ExtendedProperties p = new ExtendedProperties();
            assertFalse(p.getHasUpdate());
            assertTrue(g.record(p));
            assertTrue(p.getHasUpdate());
            assertFalse(g.record(p));
            assertFalse(p.getHasUpdate());
            assertFalse(p.hasRitual);
            NBTTagCompound saved = new NBTTagCompound();
            p.saveNBTData(saved);
            assertEquals("guardian" + (i + 1), g.tag);
            ExtendedProperties loaded = new ExtendedProperties();
            loaded.loadNBTData(saved);
            for (GuardianProgress other : order) {
                assertEquals(g == other, saved.getBoolean(other.tag));
                assertEquals(g == other, other.beaten(loaded));
            }
            assertEquals(g.name(), GuardianVictoryTrigger.Guardian.valueOf(g.name()).name());
        }
    }

    @Test public void cloneRetainsNewerVictoryWhenAnOlderDimensionSnapshotIsLoaded() {
        ExtendedProperties current = new ExtendedProperties(), clone = new ExtendedProperties();
        WATER.record(current);
        NBTTagCompound snapshot = new NBTTagCompound();
        current.saveNBTData(snapshot);
        EARTH.record(current);
        copyVictories(current, clone);
        preserveVictories(clone, snapshot);
        clone.loadNBTData(snapshot);
        assertTrue(WATER.beaten(clone) && EARTH.beaten(clone));
        assertFalse(clone.hasRitual);
        assertFalse(FIRE.beaten(clone));
        assertFalse(WATER.beaten(new ExtendedProperties()));
    }

    @Test public void everyGoldenRequiresBothSpecificGuardiansAndStillChecksSilverAndLevel() {
        checkPair("Tornado", AIR, LIGHTNING);
        checkPair("Arsenal", ARCANE, ENDER);
        checkPair("ColossusHand", EARTH, FIRE);
        checkPair("WorldSlash", FIRE, ENDER);
        assertNull(Golden.forSkill("other"));
        // The Arcane Passage is a Silver spell: no Guardian is asked for it.
        assertNull(Golden.forSkill("Passage"));
        assertFalse(SpellUnlockManager.meetsGoldenEndgameRequirements(89, 1, true));
        assertFalse(SpellUnlockManager.meetsGoldenEndgameRequirements(90, 0, true));
        assertFalse(SpellUnlockManager.meetsGoldenEndgameRequirements(90, 1, false));
        assertTrue(SpellUnlockManager.meetsGoldenEndgameRequirements(90, 1, true));
    }

    private static void checkPair(String name, GuardianProgress first, GuardianProgress second) {
        Golden pair = Golden.forSkill(name);
        assertSame(first, pair.first);
        assertSame(second, pair.second);
        ExtendedProperties p = new ExtendedProperties();
        for (GuardianProgress g : GuardianProgress.values()) if (g != first && g != second) g.record(p);
        assertFalse(pair.complete(p));
        second.record(p);
        assertFalse(second.record(p));
        assertFalse(pair.complete(p));
        first.record(p);
        assertTrue(pair.complete(p));
        ExtendedProperties other = new ExtendedProperties();
        first.record(other);
        assertFalse(pair.complete(other));
    }

    @Test public void lingeringDamageRequiresRecentCombatAndNeverCreditsAdministrativeRemoval() {
        assertTrue(GuardianCredit.residual(DamageSource.onFire, 1));
        assertTrue(GuardianCredit.residual(DamageSource.wither, 20));
        assertTrue(GuardianCredit.residual(DamageSource.magic, 100));
        assertFalse(GuardianCredit.residual(DamageSource.onFire, 0));
        assertFalse(GuardianCredit.residual(DamageSource.generic, 100));
        assertFalse(GuardianCredit.residual(DamageSource.outOfWorld, 100));
        assertNull(GuardianProgress.of(null));
    }
}

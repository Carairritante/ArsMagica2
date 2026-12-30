package am2.entities;

import am2.api.spell.enums.Affinity;
import am2.spell.SpellUtils;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;

import java.lang.reflect.Field;

import static org.junit.Assert.*;

public class ObserverSpellEffectTest {
    private static final int WATCHER_STACK = 22;

    private static ItemStack spell(int affinity) {
        ItemStack stack = new ItemStack(Items.golden_apple);
        stack.setTagCompound(new NBTTagCompound());
        stack.stackTagCompound.setInteger("ForcedAffinity", affinity);
        return stack;
    }

    @Test public void renderQueriesLeaveCastingStateAloneAndFollowServerUpdates() throws Exception {
        EntitySpellEffect zone = new EntitySpellEffect(null);
        assertTrue(zone.isZone());
        assertEquals(-1, zone.getSpellColor());
        assertEquals(Affinity.NONE, zone.getZoneAffinity());
        assertFalse(zone.carriesStrike());
        assertFalse(zone.carriesArcs());

        zone.getDataWatcher().updateObject(WATCHER_STACK, spell(Affinity.LIGHTNING.ordinal()));
        assertEquals(Affinity.LIGHTNING, zone.getZoneAffinity());
        zone.getDataWatcher().updateObject(WATCHER_STACK, spell(Affinity.FIRE.ordinal()));
        assertEquals(Affinity.FIRE, zone.getZoneAffinity());

        // An observer's render pass used to populate the very field that starts a dummy caster.
        Field casting = EntitySpellEffect.class.getDeclaredField("spellStack");
        casting.setAccessible(true);
        assertNull(casting.get(zone));
    }

    @Test public void allValidAffinityOrdinalsStillRoundTrip() {
        for (Affinity affinity : Affinity.values()) {
            ItemStack stack = spell(affinity.ordinal());
            assertEquals(affinity, SpellUtils.instance.mainAffinityFor(stack));
            assertEquals(Float.valueOf(100F), SpellUtils.instance.AffinityFor(stack).get(affinity));
        }
    }

    @Test public void invalidAffinityFallsBackWithoutChangingTheReceivedSpell() {
        for (int id : new int[]{-1, Affinity.values().length, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            EntitySpellEffect wave = new EntitySpellEffect(null);
            ItemStack stack = spell(id);
            wave.setAoEShockwave(stack, 21F, 1);
            assertEquals(Affinity.NONE, wave.getZoneAffinity());
            assertEquals(Float.valueOf(100F), SpellUtils.instance.AffinityFor(stack).get(Affinity.NONE));
            assertEquals(id, stack.stackTagCompound.getInteger("ForcedAffinity"));
            assertEquals(21F, wave.getRadius(), 0F);
            assertEquals(14, wave.getTicksToExist());
        }
    }

    @Test public void noSpellMeansNoAffinity() {
        assertEquals(Affinity.NONE, SpellUtils.instance.mainAffinityFor(null));
        assertTrue(SpellUtils.instance.AffinityFor(null).isEmpty());
        assertTrue(SpellUtils.instance.AffinityFor(new ItemStack(Items.golden_apple)).isEmpty());
    }
}

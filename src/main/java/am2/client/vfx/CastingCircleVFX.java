package am2.client.vfx;

import am2.AMCore;
import am2.api.spell.ItemSpellBase;
import am2.api.spell.component.interfaces.ISpellComponent;
import am2.api.spell.component.interfaces.ISpellModifier;
import am2.api.spell.component.interfaces.ISkillTreeEntry;
import am2.api.spell.enums.Affinity;
import am2.items.ItemSpellBook;
import am2.items.ItemSpellStaff;
import am2.spell.SkillManager;
import am2.spell.SpellUtils;
import am2.spell.shapes.Beam;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * What each player is channeling, for CastingAtmosphereVFX. The rune circles that were drawn
 * around the caster are gone (30/12/2026); this class draws nothing.
 */
@SideOnly(Side.CLIENT)
public class CastingCircleVFX {

	// Super Tier Archetypes
	public enum SuperTierType {
		LUNAR_LIGHTNING(new float[]{0.30f, 0.25f, 0.85f}),
		BLIZZARD(new float[]{0.0f, 0.83f, 1.0f}),
		FIRESTORM(new float[]{1.0f, 0.25f, 0.04f}),
		STARFALL(new float[]{0.70f, 0.24f, 1.0f}),
		STORM_LIGHTNING(new float[]{0.0f, 0.88f, 1.0f});

		public final float[] primaryColor;

		SuperTierType(float[] primary) {
			this.primaryColor = primary;
		}
	}

    private static final int MAX_VISIBLE_CASTERS = 8;
    private static final Map<EntityPlayer, VisualState> visualStates = new WeakHashMap<EntityPlayer, VisualState>();

    private static final class VisualState {
        ItemStack held;
        int analyzedTick = Integer.MIN_VALUE, lastSeenTick = Integer.MIN_VALUE;
        int startedTick, lastUseDuration;
        ItemStack spell;
        SuperTierType tier;
    }

    private static VisualState visualStateFor(EntityPlayer player, ItemStack held) {
        VisualState state = visualStates.get(player);
        if (state == null) { state = new VisualState(); visualStates.put(player, state); }
        int now = player.ticksExisted;
        int useDuration = player.getItemInUseDuration();
        boolean changed = state.held != held || now < state.lastSeenTick || (long)now - state.lastSeenTick > 2
                || useDuration < state.lastUseDuration;
        state.lastUseDuration = useDuration;
        if (changed) { state.startedTick = now; state.analyzedTick = Integer.MIN_VALUE; }
        state.lastSeenTick = now;
        if (changed || (long)now - state.analyzedTick >= 4) {
            state.held = held; state.analyzedTick = now;
            state.spell = null; state.tier = null;
            try {
                ItemStack spell = null;
                if (held.getItem() instanceof ItemSpellBook) spell = ((ItemSpellBook)held.getItem()).GetActiveItemStack(held);
                else if (held.getItem() instanceof ItemSpellStaff) {
                    if (held.hasTagCompound() && held.stackTagCompound.hasKey("spell_to_cast", 10))
                        spell = ItemStack.loadItemStackFromNBT(held.stackTagCompound.getCompoundTag("spell_to_cast"));
                } else if (held.getItem() instanceof ItemSpellBase) spell = held;
                // The Arcane Hand shows the hand and its aura, and the Arsenal of Kings its own gates in the sky,
                // instead of an atmosphere.
                if (safeDefinition(spell) && !isArcaneHand(spell) && !isArsenal(spell)) {
                    state.spell = spell;
                    // Only the Silver / apocalypse spells change the sky; Beam and Tornado never do.
                    if (!hasAnyComponent(spell, am2.spell.components.Tornado.COMPONENT_ID) && !Beam.isBeamSpell(spell))
                        state.tier = determineSuperTierType(spell);
                }
            } catch (RuntimeException invalidSpell) {
                // A malformed visual description must never take down rendering.
                state.spell = null;
            }
        }
        return state;
    }

    /** Collect independently of visibility/FPS, on ticks before camera overrides. */
    public static void collectAtmosphere(Minecraft mc) {
        int reported = 0;
        if (mc.thePlayer != null && reportAtmosphere(mc.thePlayer, mc)) reported++;
        for (Object entity : mc.theWorld.playerEntities) {
            if (reported >= MAX_VISIBLE_CASTERS) break;
            if (entity instanceof EntityPlayer && entity != mc.thePlayer && reportAtmosphere((EntityPlayer)entity, mc)) reported++;
        }
    }

    private static boolean reportAtmosphere(EntityPlayer player, Minecraft mc) {
        if (player.isDead || player.isInvisible() || player.getDistanceSqToEntity(mc.thePlayer) > 64 * 64) return false;
        ItemStack held = player.getHeldItem();
        if (!CastingAnimationState.isCasting(player, held)) return false;
        VisualState state = visualStateFor(player, held);
        if (state.spell == null || state.tier == null) return false;
        int elapsed = Math.max(player.getItemInUseDuration(), player.ticksExisted - state.startedTick);
        CastingAtmosphereVFX.reportCasting(player, state.tier, elapsed);
        return true;
    }

    private static boolean isArcaneHand(ItemStack spell) {
        return AMCore.config.telekinesisHand()
                && am2.spell.telekinesis.ArcaneHand.isHandSpell(SpellUtils.instance.constructSpellStack(spell));
    }

    private static boolean isArsenal(ItemStack spell) {
        return am2.spell.arsenal.ArsenalChannel.isArsenal(spell);
    }

    private static boolean safeDefinition(ItemStack spell) {
        if (spell == null || !spell.hasTagCompound()) return false;
        int stages = SpellUtils.instance.numStages(spell), groups = SpellUtils.instance.numShapeGroups(spell);
        if (stages < 0 || stages > 64 || groups < 0 || groups > 32) return false;
        for (int i = 0; i < stages; i++) {
            if (spell.stackTagCompound.getIntArray("SpellModifierIDs_" + i).length > 256
                    || spell.stackTagCompound.getIntArray("SpellComponentIDs_" + i).length > 256) return false;
        }
        for (int i = 0; i < groups; i++) if (SpellUtils.instance.getShapeGroupParts(spell, i).length > 256) return false;
        return true;
    }

    public static Affinity safeAffinity(ItemStack spell) {
        if (!safeDefinition(spell)) return Affinity.NONE;
        try { return SpellUtils.instance.mainAffinityFor(spell); }
        catch (RuntimeException invalidAffinity) { return Affinity.NONE; }
    }

	// =========================================================================
	// Modifier Inspector (3 Lunar - Exhaustive Multi-Layer Detection)
	// =========================================================================
	public static int getLunarCount(ItemStack stack) {
		if (!safeDefinition(stack)) return 0;
		int count = 0;

		// 1. Check constructed classic stack
		try {
			ItemStack classic = SpellUtils.instance.constructSpellStack(stack);
			if (classic != null && classic.hasTagCompound()) {
				int numStages = SpellUtils.instance.numStages(classic);
				int classicCount = 0;
				for (int s = 0; s < numStages; s++) {
					ISpellModifier[] mods = SpellUtils.instance.getModifiersForStage(classic, s);
					if (mods != null) {
						for (ISpellModifier m : mods) {
							if (m instanceof am2.spell.modifiers.Lunar || (m != null && (m.getID() == 10 || m.getID() == 5010))) {
								classicCount++;
							}
						}
					}
				}
				count = Math.max(count, classicCount);
			}
		} catch (RuntimeException ignored) {}

		// 2. Check shape groups
		try {
			int numGroups = SpellUtils.instance.numShapeGroups(stack);
			int shapeGroupCount = 0;
			for (int g = 0; g < numGroups; g++) {
				int[] parts = SpellUtils.instance.getShapeGroupParts(stack, g);
				if (parts != null) {
					for (int id : parts) {
						if (id == 10 || id == 5010) {
							shapeGroupCount++;
						} else {
							ISkillTreeEntry entry = SkillManager.instance.getSkill(id);
							if (entry instanceof am2.spell.modifiers.Lunar || (entry != null && entry.getID() == 10)) {
								shapeGroupCount++;
							}
						}
					}
				}
			}
			count = Math.max(count, shapeGroupCount);
		} catch (RuntimeException ignored) {}

		// 3. Check base stack stages
		try {
			int numStages = SpellUtils.instance.numStages(stack);
			int baseStageCount = 0;
			for (int s = 0; s < numStages; s++) {
				ISpellModifier[] mods = SpellUtils.instance.getModifiersForStage(stack, s);
				if (mods != null) {
					for (ISpellModifier m : mods) {
						if (m instanceof am2.spell.modifiers.Lunar || (m != null && (m.getID() == 10 || m.getID() == 5010))) {
							baseStageCount++;
						}
					}
				}
			}
			count = Math.max(count, baseStageCount);
		} catch (RuntimeException ignored) {}

		// 4. Raw NBT integer array fallback
		try {
			NBTTagCompound tag = stack.stackTagCompound;
			int rawCount = 0;
			for (int s = 0; s < 12; s++) {
				int[] modIds = tag.getIntArray("SpellModifierIDs_" + s);
				if (modIds != null) {
					for (int id : modIds) {
						if (id == 10 || id == 5010) rawCount++;
					}
				}
			}
			count = Math.max(count, rawCount);
		} catch (RuntimeException ignored) {}

		return count;
	}

    private static boolean hasAnyComponent(ItemStack stack, int... ids) {
        if(stack==null||!stack.hasTagCompound())return false;
        try{
            ItemStack classic=SpellUtils.instance.constructSpellStack(stack);
            ItemStack[] sources=classic!=null&&classic!=stack?new ItemStack[]{classic,stack}:new ItemStack[]{stack};
            for(ItemStack source:sources){
                int stages=Math.max(0,Math.min(64,SpellUtils.instance.numStages(source)));
                for(int stage=0;stage<stages;stage++){
                    ISpellComponent[] parts=SpellUtils.instance.getComponentsForStage(source,stage);
                    if(parts!=null)for(ISpellComponent part:parts)if(part!=null)
                        for(int target:ids)if(part.getID()==target)return true;
                }
            }
        }catch(RuntimeException malformed){}
        // Component arrays store raw legacy IDs or SkillManager's verified +1000 IDs.
        // Do not treat unshifted shape IDs in shape groups as components.
        for(int stage=0;stage<12;stage++)for(int stored:stack.stackTagCompound.getIntArray("SpellComponentIDs_"+stage))
            for(int target:ids)if(stored==target||stored==target+1000)return true;
        return false;
    }


	private static SuperTierType determineSuperTierType(ItemStack stack) {
		// Strict Silver / apocalypse spell matching only (never trigger Super Tiers from generic affinity or 3x Lunar/Solar fallback):
		// Blizzard (63), FireRain (66), FallingStar (65), Storm (52) + LightningDamage (34),
		// and LightningStrike (100) + 3x Lunar (Fallen Down).
		if (hasAnyComponent(stack, 63)) return SuperTierType.BLIZZARD;
		if (hasAnyComponent(stack, 66)) return SuperTierType.FIRESTORM;
		if (hasAnyComponent(stack, 65)) return SuperTierType.STARFALL;
		if (hasAnyComponent(stack, 52) && hasAnyComponent(stack, 34)) return SuperTierType.STORM_LIGHTNING;
		if (hasAnyComponent(stack, 100) && getLunarCount(stack) >= 3) return SuperTierType.LUNAR_LIGHTNING;
		return null;
	}

	public static void clearAll() {
		visualStates.clear();
		CastingAnimationState.clear();
	}
}

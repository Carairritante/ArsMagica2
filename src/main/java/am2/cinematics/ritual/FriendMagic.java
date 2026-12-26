package am2.cinematics.ritual;

import am2.api.spell.enums.Affinity;
import am2.api.spell.ItemSpellBase;
import am2.items.ItemSpellBook;
import am2.playerextensions.AffinityData;
import am2.spell.SpellUtils;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

/** Descobre com que magia um amigo ajuda: a da mão, a do resto da barra ou a afinidade dele. */
final class FriendMagic {
    private static final int HOTBAR = 9;

    private FriendMagic() {}

    static FriendRole roleOf(EntityPlayer player) {
        FriendRole role = roleOf(player.getHeldItem());
        for (int slot = 0; role == FriendRole.MANA && slot < HOTBAR; slot++) role = roleOf(player.inventory.getStackInSlot(slot));
        if (role != FriendRole.MANA) return role;
        double deepest = 0;
        AffinityData affinities = AffinityData.For(player);
        for (Affinity affinity : Affinity.values()) {
            FriendRole one = roleOf(affinity);
            double depth = one == FriendRole.MANA ? 0 : affinities.getAffinityDepth(affinity);
            if (depth <= deepest) continue;
            deepest = depth;
            role = one;
        }
        return role;
    }

    private static FriendRole roleOf(ItemStack stack) {
        if (stack == null) return FriendRole.MANA;
        if (stack.getItem() instanceof ItemSpellBook) stack = ((ItemSpellBook) stack.getItem()).GetActiveItemStack(stack);
        if (stack == null || !(stack.getItem() instanceof ItemSpellBase)) return FriendRole.MANA;
        return roleOf(SpellUtils.instance.mainAffinityFor(stack));
    }

    private static FriendRole roleOf(Affinity affinity) {
        switch (affinity) {
        case WATER: return FriendRole.WATER;
        case ICE: return FriendRole.ICE;
        case EARTH: return FriendRole.EARTH;
        case NATURE: return FriendRole.NATURE;
        case AIR: return FriendRole.AIR;
        case LIGHTNING: return FriendRole.LIGHTNING;
        default: return FriendRole.MANA;
        }
    }
}

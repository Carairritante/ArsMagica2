package am2.cinematics.ritual;

import am2.items.ItemArcaneCompendium;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/** Os gestos que chamam os rituais, reconhecidos do mesmo jeito no cliente e no servidor. */
public final class Activation {
    /** {@code arsmagica2:rune} meta 19: Orbe Infinito vermelho. */
    public static final int RED_ORB_META = 19;

    private Activation() {}

    public static Item orb() {
        return GameRegistry.findItem("arsmagica2", "rune");
    }

    /** Agachado, com o Orbe vermelho na mão, sobre um bloco de esmeralda. */
    public static boolean matches(World world, EntityPlayer player, int x, int y, int z) {
        if (!player.isSneaking()) return false;
        ItemStack held = player.getCurrentEquippedItem();
        Item orb = orb();
        return orb != null && held != null && held.getItem() == orb && held.getItemDamage() == RED_ORB_META
                && world.getBlock(x, y, z) == Blocks.emerald_block;
    }

    /** O chamado do Orathion: agachado, com o Compêndio Arcano na mão, sobre um bloco de esmeralda. */
    public static boolean callsOrathion(World world, EntityPlayer player, int x, int y, int z) {
        if (!player.isSneaking()) return false;
        ItemStack held = player.getCurrentEquippedItem();
        return held != null && held.getItem() instanceof ItemArcaneCompendium
                && world.getBlock(x, y, z) == Blocks.emerald_block;
    }
}

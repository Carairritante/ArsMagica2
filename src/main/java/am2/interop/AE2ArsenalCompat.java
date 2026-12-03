package am2.interop;

import am2.spell.arsenal.ArsenalSwords;
import appeng.api.config.SecurityPermissions;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridHost;
import appeng.api.networking.IGridNode;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.networking.security.ISecurityGrid;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IItemList;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import java.util.ArrayList;
import java.util.List;

/**
 * Optional Applied Energistics 2 bridge for the Arsenal of Kings: a block of an ME network (a cable, a terminal, an
 * interface, a drive...) can be linked in place of a chest, and the swords are read from what the network stores.
 * Only reads the network's own list of stored items: nothing is extracted, injected or powered. Uses strictly public
 * {@code appeng.api.*} interfaces. Nothing outside this class names an AE2 type, so the mod works without AE2.
 */
public final class AE2ArsenalCompat {
	/** The block is not part of an ME network. */
	public static final int NOT_NETWORK = 0;
	/** The network is on and the player may take items out of it. */
	public static final int READY = 1;
	/** A network block, but not powered, not active or not built yet. */
	public static final int OFFLINE = 2;
	/** The network's security does not let this player extract. */
	public static final int DENIED = 3;

	private static final ForgeDirection[] SIDES = {ForgeDirection.UNKNOWN, ForgeDirection.UP, ForgeDirection.DOWN, ForgeDirection.NORTH,
			ForgeDirection.SOUTH, ForgeDirection.EAST, ForgeDirection.WEST};

	private AE2ArsenalCompat(){}

	/** The node of a tile of the network: the cable's, or the first side that has one. */
	private static IGridNode nodeOf(IGridHost host){
		for (ForgeDirection side : SIDES){
			IGridNode node = host.getGridNode(side);
			if (node != null) return node;
		}
		return null;
	}

	/**
	 * What the block at that place is to a player who wants the swords of its network: {@link #NOT_NETWORK},
	 * {@link #OFFLINE} (also when the network is not built yet), {@link #DENIED} or {@link #READY}.
	 * The chunk must be loaded (the caller checks): this never loads one.
	 */
	public static int check(World world, int x, int y, int z, EntityPlayer player){
		TileEntity tile = world.getTileEntity(x, y, z);
		if (!(tile instanceof IGridHost)) return NOT_NETWORK;
		IGridNode node = nodeOf((IGridHost)tile);
		if (node == null) return OFFLINE;
		IGrid grid = node.getGrid();
		if (grid == null) return OFFLINE;
		IEnergyGrid energy = grid.getCache(IEnergyGrid.class);
		if (energy == null || !energy.isNetworkPowered() || !node.isActive()) return OFFLINE;
		ISecurityGrid security = grid.getCache(ISecurityGrid.class);
		if (security != null && !security.hasPermission(player, SecurityPermissions.EXTRACT)) return DENIED;
		return READY;
	}

	/**
	 * The stacks of the network that the Arsenal wants (a copy of each, as the network keeps them), judged by item and
	 * damage before anything is copied. Empty when the network is gone or off.
	 */
	public static List<ItemStack> read(World world, int x, int y, int z, ArsenalSwords.Wanted wanted){
		List<ItemStack> found = new ArrayList<ItemStack>();
		TileEntity tile = world.getTileEntity(x, y, z);
		if (!(tile instanceof IGridHost)) return found;
		IGridNode node = nodeOf((IGridHost)tile);
		IGrid grid = node == null ? null : node.getGrid();
		if (grid == null) return found;
		IStorageGrid storage = grid.getCache(IStorageGrid.class);
		IMEMonitor<IAEItemStack> monitor = storage == null ? null : storage.getItemInventory();
		if (monitor == null) return found;
		IItemList<IAEItemStack> stored = monitor.getStorageList();
		if (stored == null) return found;
		for (IAEItemStack each : stored){
			Item item = each.getItem();
			if (item == null || !wanted.wants(item, each.getItemDamage())) continue;
			ItemStack stack = each.getItemStack();
			if (stack != null) found.add(stack);
		}
		return found;
	}
}

package am2.spell.arsenal;

import am2.AMCore;
import am2.interop.AE2ArsenalCompat;
import cpw.mods.fml.common.Loader;
import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Which container a spell draws its swords from: a chest, or a block of an Applied Energistics 2 network (then the
 * swords are read from what the whole network stores). Kept in the spell item itself with the owner: a spell
 * handed to someone else keeps pointing at the first owner's chest or network, which the new holder may not use.
 */
public final class ArsenalLink {
	private static final String KEY = "AM2ArsenalLink";

	public enum Status {
		OK("ok"), NO_LINK("noLink"), NOT_OWNER("notOwner"), OTHER_DIMENSION("otherDimension"), UNLOADED("unloaded"), MISSING("missing"),
		/** An ME network that is off, without power or not built yet. */
		OFFLINE("offline"),
		/** An ME network whose security does not let the player extract. */
		DENIED("denied");
		private final String key;
		Status(String key){
			this.key = key;
		}
		/** Last part of the language key that tells the player. */
		public String key(){
			return key;
		}
	}

	public static final class Resolved {
		public final Status status;
		public final IInventory inventory;
		/** The link points at an ME network: its stored items, not an inventory, are the swords. */
		public final boolean network;
		final World world;
		final int x, y, z;

		Resolved(Status status, IInventory inventory){
			this(status, inventory, false, null, 0, 0, 0);
		}

		Resolved(Status status, IInventory inventory, boolean network, World world, int x, int y, int z){
			this.status = status;
			this.inventory = inventory;
			this.network = network;
			this.world = world;
			this.x = x;
			this.y = y;
			this.z = z;
		}
	}

	/** Whether the options and the mods installed allow the link to an ME network. */
	private static boolean networks(){
		return AMCore.config.arsenalNetwork() && Loader.isModLoaded("appliedenergistics2");
	}

	private static boolean networkBroken;

	private ArsenalLink(){}

	public static void write(ItemStack stack, EntityPlayer owner, int dimension, int x, int y, int z){
		if (!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
		NBTTagCompound link = new NBTTagCompound();
		UUID id = owner.getUniqueID();
		link.setLong("OwnerMost", id.getMostSignificantBits());
		link.setLong("OwnerLeast", id.getLeastSignificantBits());
		link.setInteger("Dim", dimension);
		link.setInteger("X", x);
		link.setInteger("Y", y);
		link.setInteger("Z", z);
		stack.stackTagCompound.setTag(KEY, link);
	}

	public static boolean has(ItemStack stack){
		return stack != null && stack.hasTagCompound() && stack.stackTagCompound.hasKey(KEY, 10);
	}

	/** The container of that link, if its owner is the player and it can be read right now (never loads a chunk). */
	public static Resolved resolve(EntityPlayerMP player, ItemStack stack){
		if (!has(stack)) return new Resolved(Status.NO_LINK, null);
		NBTTagCompound link = stack.stackTagCompound.getCompoundTag(KEY);
		UUID owner = new UUID(link.getLong("OwnerMost"), link.getLong("OwnerLeast"));
		if (!owner.equals(player.getUniqueID())) return new Resolved(Status.NOT_OWNER, null);
		if (player.dimension != link.getInteger("Dim")) return new Resolved(Status.OTHER_DIMENSION, null);
		World world = player.worldObj;
		int x = link.getInteger("X"), y = link.getInteger("Y"), z = link.getInteger("Z");
		if (!world.blockExists(x, y, z)) return new Resolved(Status.UNLOADED, null);
		return at(world, x, y, z, player);
	}

	/**
	 * What is at that place for that player: a network block of Applied Energistics 2 (ready, off or refused), a
	 * container, or nothing the spell can use. Never loads a chunk: the caller knows the place is loaded.
	 */
	public static Resolved at(World world, int x, int y, int z, EntityPlayer player){
		if (networks() && !networkBroken){
			try {
				int state = AE2ArsenalCompat.check(world, x, y, z, player);
				if (state == AE2ArsenalCompat.READY) return new Resolved(Status.OK, null, true, world, x, y, z);
				if (state == AE2ArsenalCompat.OFFLINE) return new Resolved(Status.OFFLINE, null, true, world, x, y, z);
				if (state == AE2ArsenalCompat.DENIED) return new Resolved(Status.DENIED, null, true, world, x, y, z);
			} catch (LinkageError e){
				// another Applied Energistics 2 than the one this was made for: chests keep working
				networkBroken = true;
				am2.LogHelper.warn("Arsenal: the Applied Energistics 2 link is off, its API is not the expected one: %s", e.toString());
			}
		}
		IInventory inventory = inventoryAt(world, x, y, z);
		return inventory == null ? new Resolved(Status.MISSING, null) : new Resolved(Status.OK, inventory);
	}

	/** The stacks of a network that the Arsenal wants, now (an empty list if the network went away meanwhile). */
	static List<ItemStack> networkStacks(Resolved found, ArsenalSwords.Wanted wanted){
		if (!found.network || networkBroken) return new ArrayList<ItemStack>();
		try {
			return AE2ArsenalCompat.read(found.world, found.x, found.y, found.z, wanted);
		} catch (LinkageError e){
			networkBroken = true;
			am2.LogHelper.warn("Arsenal: the Applied Energistics 2 link is off, its API is not the expected one: %s", e.toString());
			return new ArrayList<ItemStack>();
		}
	}

	/** The container at that place (a double chest as one), or null. */
	public static IInventory inventoryAt(World world, int x, int y, int z){
		Block block = world.getBlock(x, y, z);
		if (block instanceof BlockChest){
			IInventory whole = ((BlockChest)block).func_149951_m(world, x, y, z);
			if (whole != null) return whole;
		}
		TileEntity tile = world.getTileEntity(x, y, z);
		return tile instanceof IInventory ? (IInventory)tile : null;
	}
}

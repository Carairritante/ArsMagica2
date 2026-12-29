package am2.entities.dryad;

import am2.AMCore;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** The fields that a dryad blessed for some days in return for a gift. They go on growing faster without her, and are saved with their world. */
public final class BlessedLands extends WorldSavedData {
	private static final String NAME = "am2_dryad_blessings";
	public static final int DAY = 24000, MOST = 7 * DAY;
	/** How often, in ticks, each plant gets some time. */
	private static final int EVERY = 200;

	static final class Land {
		int x, y, z, r;
		long until;

		boolean has(int px, int pz){
			return (px - x) * (px - x) + (pz - z) * (pz - z) <= r * r;
		}
	}

	private final List<Land> lands = new ArrayList<Land>();

	public BlessedLands(String name){
		super(name);
	}

	public static BlessedLands of(World world){
		BlessedLands all = (BlessedLands)world.perWorldStorage.loadData(BlessedLands.class, NAME);
		if (all == null) world.perWorldStorage.setData(NAME, all = new BlessedLands(NAME));
		return all;
	}

	/** How long the blessing here still lasts, in ticks. */
	public long left(int x, int y, int z, long now){
		Land land = at(x, y, z);
		return land == null ? 0 : Math.max(0, land.until - now);
	}

	private Land at(int x, int y, int z){
		for (Land land : lands) if (land.has(x, z) && Math.abs(y - land.y) <= 4) return land;
		return null;
	}

	/** Blesses the land around here, or makes the blessing that it already has last longer. How long it lasts now. */
	public long bless(int x, int y, int z, int r, int time, long now){
		Land land = at(x, y, z);
		if (land == null){
			lands.add(land = new Land());
			land.x = x;
			land.y = y;
			land.z = z;
			land.r = r;
		}
		land.until = Math.min(now + MOST, Math.max(now, land.until) + time);
		markDirty();
		return land.until - now;
	}

	public void tick(WorldServer world){
		if (lands.isEmpty()) return;
		long now = world.getTotalWorldTime();
		for (Iterator<Land> all = lands.iterator(); all.hasNext(); ) if (all.next().until <= now){
			all.remove();
			markDirty();
		}
		if (!AMCore.config.dryadsGrow()) return;
		Random random = world.rand;
		for (Land land : lands){
			if (!world.blockExists(land.x, land.y, land.z)) continue;
			int side = 2 * land.r + 1;
			double due = side * side / (double)EVERY;
			for (int n = (int)due + (random.nextDouble() < due % 1 ? 1 : 0); n > 0; n--){
				int x = land.x + random.nextInt(side) - land.r, z = land.z + random.nextInt(side) - land.r;
				// where two of them meet, the first one counts
				if (!land.has(x, z) || at(x, land.y, z) != land || !world.blockExists(x, land.y, z)) continue;
				for (int y = land.y - 3; y <= land.y + 4; y++){
					if (!Plants.canGrow(world, x, y, z)) continue;
					Plants.grow(world, x, y, z);
					if (random.nextInt(3) == 0) world.func_147487_a("happyVillager", x + 0.5D, y + 0.5D, z + 0.5D, 3, 0.3D, 0.2D, 0.3D, 0);
				}
			}
		}
	}

	@Override
	public void readFromNBT(NBTTagCompound tag){
		lands.clear();
		NBTTagList list = tag.getTagList("Lands", 10);
		for (int i = 0; i < list.tagCount(); i++){
			NBTTagCompound one = list.getCompoundTagAt(i);
			Land land = new Land();
			land.x = one.getInteger("X");
			land.y = one.getInteger("Y");
			land.z = one.getInteger("Z");
			land.r = Math.max(1, Math.min(32, one.getInteger("R")));
			land.until = one.getLong("Until");
			lands.add(land);
		}
	}

	@Override
	public void writeToNBT(NBTTagCompound tag){
		NBTTagList list = new NBTTagList();
		for (Land land : lands){
			NBTTagCompound one = new NBTTagCompound();
			one.setInteger("X", land.x);
			one.setInteger("Y", land.y);
			one.setInteger("Z", land.z);
			one.setInteger("R", land.r);
			one.setLong("Until", land.until);
			list.appendTag(one);
		}
		tag.setTag("Lands", list);
	}
}

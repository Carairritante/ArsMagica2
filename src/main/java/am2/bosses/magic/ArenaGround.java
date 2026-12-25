package am2.bosses.magic;

import am2.spell.ClaimGuard;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBasePressurePlate;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockCactus;
import net.minecraft.block.BlockCarpet;
import net.minecraft.block.BlockCocoa;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockDragonEgg;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockPistonBase;
import net.minecraft.block.BlockPistonExtension;
import net.minecraft.block.BlockRailBase;
import net.minecraft.block.BlockRedstoneDiode;
import net.minecraft.block.BlockSnow;
import net.minecraft.block.BlockVine;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.ChunkDataEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The ground of the arenas. A Guardian breaks and changes blocks only through this, only inside its arena, and every
 * one of them is written down first and put back when the fight is over: because it ended, because the Guardian is gone,
 * or after the world was closed in the middle of it. It is kept with the world, one for each dimension.
 *
 * What a player could lose or gain by it is left alone or taken care of: nothing with contents is touched, what is
 * broken drops nothing, and what a player built in a hole falls to them as an item.
 */
public final class ArenaGround extends WorldSavedData{
	private static final String NAME = "am2_arena_ground";
	/** How far below and above the floor of the arena blocks may be touched. */
	public static final int DEEP = 6, HIGH = 24;
	/** The most blocks of one fight. */
	public static final int MOST = 16000;
	/** Ticks without its Guardian after which a fight is over. */
	private static final int LOST = 100;
	/** About how many ticks the ground takes to come back, and the fewest blocks in one. */
	private static final int BACK = 60, FEWEST = 24;
	private static final Map<World, ArenaGround> LOADED = new WeakHashMap<World, ArenaGround>();

	/** One block: what it was, and what the Guardian left there. */
	private static final class Piece{
		final int x, y, z;
		final Block was;
		final int wasMeta;
		Block left;
		int leftMeta;

		Piece(int x, int y, int z, Block was, int wasMeta){
			this.x = x;
			this.y = y;
			this.z = z;
			this.was = was;
			this.wasMeta = wasMeta;
		}
	}

	private static final class Fight{
		final int x, y, z;
		final Map<Long, Piece> pieces = new LinkedHashMap<Long, Piece>();
		/** Ticks since its Guardian was last heard of. */
		int quiet;
		/** Of its arena, as its Guardian tells. */
		double radius = BossArena.RADIUS;
		boolean over;
		/** While it comes back: how many blocks a tick, and what is back already. */
		int rate, wait;
		final List<Piece> back = new ArrayList<Piece>();
		/** Chunks its players may change, asked again now and then. */
		final Map<Long, Boolean> free = new HashMap<Long, Boolean>();

		Fight(int x, int y, int z){
			this.x = x;
			this.y = y;
			this.z = z;
		}
	}

	private World world;
	private final List<Fight> fights = new ArrayList<Fight>();

	public ArenaGround(String name){
		super(name);
	}

	/** Server only. */
	static ArenaGround of(World world){
		ArenaGround ground = LOADED.get(world);
		if (ground == null){
			ground = (ArenaGround)world.perWorldStorage.loadData(ArenaGround.class, NAME);
			if (ground == null){
				ground = new ArenaGround(NAME);
				world.perWorldStorage.setData(NAME, ground);
			}
			ground.world = world;
			LOADED.put(world, ground);
		}
		return ground;
	}

	private static long key(int x, int y, int z){
		return (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | y & 0xFFFL;
	}

	private Fight fight(int x, int y, int z){
		for (Fight f : fights) if (f.x == x && f.y == y && f.z == z) return f;
		return null;
	}

	private Piece piece(int x, int y, int z){
		long key = key(x, y, z);
		for (Fight f : fights){
			Piece p = f.pieces.get(key);
			if (p != null) return p;
		}
		return null;
	}

	/** Whether the Guardians changed this block and it is not back yet. */
	boolean changed(int x, int y, int z){
		return piece(x, y, z) != null;
	}

	/** The Guardian of the arena around x, y, z is still there. */
	void alive(int x, int y, int z){
		Fight f = fight(x, y, z);
		if (f != null) f.quiet = 0;
	}

	/** The fight around x, y, z is over: the ground comes back. */
	void over(int x, int y, int z){
		Fight f = fight(x, y, z);
		if (f != null) f.over = true;
	}

	// ---------------------------------------------------------------- breaking

	/** Puts a block, or air, in the place of one, in the arena around ax, ay, az. False when that one has to stay. */
	boolean change(int ax, int ay, int az, double radius, int x, int y, int z, Block block, int meta){
		if (!world.getGameRules().getGameRuleBooleanValue("mobGriefing")) return false;
		if (block != Blocks.air && (block.getMaterial().isLiquid() || block.getMaterial() == Material.fire || block instanceof BlockFalling || block.hasTileEntity(meta))) return false;
		Fight f = fight(ax, ay, az);
		if (f == null){
			f = new Fight(ax, ay, az);
			fights.add(f);
		}
		f.radius = radius;
		f.over = false;
		f.quiet = 0;
		List<int[]> also = new ArrayList<int[]>();
		if (!may(f, x, y, z, block == Blocks.air, also, 0)) return false;
		// from the outside in, so that nothing is left hanging for a moment
		for (int i = also.size() - 1; i >= 0; i--) set(f, also.get(i)[0], also.get(i)[1], also.get(i)[2], Blocks.air, 0);
		set(f, x, y, z, block, meta);
		return true;
	}

	private void set(Fight f, int x, int y, int z, Block block, int meta){
		Piece p = piece(x, y, z);
		if (p == null){
			p = new Piece(x, y, z, world.getBlock(x, y, z), world.getBlockMetadata(x, y, z));
			f.pieces.put(key(x, y, z), p);
		}
		p.left = block;
		p.leftMeta = meta;
		markDirty();
		// the neighbours are not told: sand and water around the hole stay where they are
		world.setBlock(x, y, z, block, meta, 2);
	}

	/** Whether a block may go. also: what hangs on it and goes with it. */
	private boolean may(Fight f, int x, int y, int z, boolean gone, List<int[]> also, int deep){
		if (Math.hypot(x - f.x, z - f.z) > f.radius || y < f.y - DEEP || y > f.y + HIGH || deep > 12) return false;
		if (!loaded(x, z)) return false;
		Block now = world.getBlock(x, y, z);
		Piece known = piece(x, y, z);
		if (known != null){
			if (now != known.left) return false;
		}else{
			if (f.pieces.size() >= MOST || now.isAir(world, x, y, z) || !loose(now, world.getBlockMetadata(x, y, z)) || now.getBlockHardness(world, x, y, z) < 0 || !free(f, x, y, z)) return false;
		}
		if (!gone) return true;
		for (int side = 0; side < 6; side++){
			int nx = x + (side == 4 ? 1 : side == 5 ? -1 : 0), ny = y + (side == 0 ? 1 : side == 1 ? -1 : 0), nz = z + (side == 2 ? 1 : side == 3 ? -1 : 0);
			if (!loaded(nx, nz)) return false;
			Block n = world.getBlock(nx, ny, nz);
			if (n.getMaterial() == Material.air) continue;
			if (n.getMaterial().isLiquid() || n.getMaterial() == Material.portal) return false;
			if (side == 0 && (n instanceof BlockDoor || n instanceof BlockBed)) return false;
			if (!hangs(n, nx, ny, nz, side == 0) || listed(also, nx, ny, nz)) continue;
			also.add(new int[]{nx, ny, nz});
			if (!may(f, nx, ny, nz, true, also, deep + 1)) return false;
		}
		return true;
	}

	private static boolean listed(List<int[]> all, int x, int y, int z){
		for (int[] a : all) if (a[0] == x && a[1] == y && a[2] == z) return true;
		return false;
	}

	/** What can be taken away and put back as it was. Trees stay, because their leaves would wither meanwhile. */
	private boolean loose(Block b, int meta){
		Material m = b.getMaterial();
		return !b.hasTileEntity(meta) && !m.isLiquid() && m != Material.portal && m != Material.leaves && !(b instanceof net.minecraft.block.BlockLog)
				&& !(b instanceof BlockDoor) && !(b instanceof BlockBed) && !(b instanceof BlockPistonBase) && !(b instanceof BlockPistonExtension) && !(b instanceof BlockDragonEgg);
	}

	/** Whether a neighbour would fall without the block: above it, or on another side. */
	private boolean hangs(Block b, int x, int y, int z, boolean above){
		if (b.getMaterial() == Material.circuits || b instanceof BlockLadder || b instanceof BlockVine || b instanceof BlockCocoa) return true;
		return above && (b instanceof BlockFalling || b instanceof BlockCactus || b instanceof BlockSnow || b instanceof BlockCarpet || b instanceof BlockRailBase || b instanceof BlockRedstoneDiode
				|| b instanceof BlockBasePressurePlate || b.getCollisionBoundingBoxFromPool(world, x, y, z) == null);
	}

	private boolean loaded(int x, int z){
		return world.getChunkProvider().chunkExists(x >> 4, z >> 4);
	}

	/** Whether someone in the arena may change this chunk: in another's claim nothing breaks. */
	private boolean free(Fight f, int x, int y, int z){
		long chunk = key(x >> 4, 0, z >> 4);
		Boolean known = f.free.get(chunk);
		if (known != null) return known;
		boolean free = !ClaimGuard.isForeignClaim(world, x, y, z, null);
		for (Object o : free ? Collections.emptyList() : world.playerEntities){
			EntityPlayer p = (EntityPlayer)o;
			if (Math.hypot(p.posX - f.x, p.posZ - f.z) <= f.radius + 3 && !ClaimGuard.isForeignClaim(world, x, y, z, p)){
				free = true;
				break;
			}
		}
		f.free.put(chunk, free);
		return free;
	}

	// ---------------------------------------------------------------- putting back

	private void tick(){
		for (Iterator<Fight> it = fights.iterator(); it.hasNext(); ){
			Fight f = it.next();
			if (++f.quiet > LOST) f.over = true;
			if (f.quiet % 100 == 0 || world.getTotalWorldTime() % 200 == 0) f.free.clear();
			if (!f.over){
				f.rate = 0;
				continue;
			}
			if (f.wait > 0){
				f.wait--;
				continue;
			}
			mend(f);
			if (!f.pieces.isEmpty()) continue;
			// rails turn to their neighbours when they are put down
			for (Piece p : f.back) if (loaded(p.x, p.z) && world.getBlock(p.x, p.y, p.z) == p.was && world.getBlockMetadata(p.x, p.y, p.z) != p.wasMeta) world.setBlockMetadataWithNotify(p.x, p.y, p.z, p.wasMeta, 2);
			it.remove();
			markDirty();
		}
	}

	private void mend(Fight f){
		List<Piece> next = new ArrayList<Piece>();
		for (Piece p : f.pieces.values()) if (loaded(p.x, p.z)) next.add(p);
		if (next.isEmpty()){
			// it waits for someone to come near
			f.wait = f.pieces.isEmpty() ? 0 : 20;
			return;
		}
		if (f.rate == 0) f.rate = Math.max(FEWEST, f.pieces.size() / BACK + 1);
		// what holds comes before what hangs on it, and the depth before the surface
		Collections.sort(next, new Comparator<Piece>(){
			@Override
			public int compare(Piece a, Piece b){
				boolean x = holds(a.was), y = holds(b.was);
				return x != y ? x ? -1 : 1 : a.y < b.y ? -1 : a.y > b.y ? 1 : 0;
			}
		});
		int most = Math.min(f.rate, next.size());
		for (int i = 0; i < most; i++){
			Piece p = next.get(i);
			f.pieces.remove(key(p.x, p.y, p.z));
			putBack(p);
			f.back.add(p);
			if (i < 3 && p.was != Blocks.air) world.playAuxSFX(2001, p.x, p.y, p.z, Block.getIdFromBlock(p.was) + (p.wasMeta << 12));
		}
		markDirty();
	}

	private static boolean holds(Block b){
		return b.getMaterial().blocksMovement() && !(b instanceof BlockLadder) && !(b instanceof BlockCactus);
	}

	private void putBack(Piece p){
		Block now = world.getBlock(p.x, p.y, p.z);
		int meta = world.getBlockMetadata(p.x, p.y, p.z);
		if (now == p.was && meta == p.wasMeta) return;
		if (now != p.left && !now.getMaterial().isReplaceable() && now.getMaterial() != Material.fire && !now.isAir(world, p.x, p.y, p.z)){
			// somebody built here
			if (now.hasTileEntity(meta)){
				p.was.dropBlockAsItem(world, p.x, p.y + 1, p.z, p.wasMeta, 0);
				return;
			}
			now.dropBlockAsItem(world, p.x, p.y + 1, p.z, meta, 0);
		}
		world.setBlock(p.x, p.y, p.z, p.was, p.wasMeta, 2);
		if (!p.was.getMaterial().blocksMovement()) return;
		for (Object o : world.getEntitiesWithinAABB(EntityLivingBase.class, AxisAlignedBB.getBoundingBox(p.x, p.y, p.z, p.x + 1, p.y + 1, p.z + 1))){
			EntityLivingBase e = (EntityLivingBase)o;
			// nobody is buried: it lifts whoever stands in the hole
			if (e.boundingBox.minY < p.y + 0.99D) e.setPositionAndUpdate(e.posX, p.y + 1.01D + e.posY - e.boundingBox.minY, e.posZ);
		}
	}

	// ---------------------------------------------------------------- keeping

	@Override
	public void writeToNBT(NBTTagCompound compound){
		List<String> names = new ArrayList<String>();
		NBTTagList list = new NBTTagList();
		for (Fight f : fights){
			int[] all = new int[f.pieces.size() * 7];
			int i = 0;
			for (Piece p : f.pieces.values()){
				all[i++] = p.x;
				all[i++] = p.y;
				all[i++] = p.z;
				all[i++] = name(names, p.was);
				all[i++] = p.wasMeta;
				all[i++] = name(names, p.left);
				all[i++] = p.leftMeta;
			}
			NBTTagCompound tag = new NBTTagCompound();
			tag.setIntArray("At", new int[]{f.x, f.y, f.z});
			tag.setIntArray("Blocks", all);
			tag.setBoolean("Over", f.over);
			list.appendTag(tag);
		}
		compound.setTag("Fights", list);
		NBTTagList words = new NBTTagList();
		for (String s : names) words.appendTag(new NBTTagString(s));
		compound.setTag("Names", words);
	}

	private static int name(List<String> names, Block block){
		String name = Block.blockRegistry.getNameForObject(block);
		int at = names.indexOf(name);
		if (at >= 0) return at;
		names.add(name);
		return names.size() - 1;
	}

	@Override
	public void readFromNBT(NBTTagCompound compound){
		fights.clear();
		NBTTagList words = compound.getTagList("Names", 8), list = compound.getTagList("Fights", 10);
		Block[] blocks = new Block[words.tagCount()];
		for (int i = 0; i < blocks.length; i++) blocks[i] = Block.getBlockFromName(words.getStringTagAt(i));
		for (int n = 0; n < list.tagCount(); n++){
			NBTTagCompound tag = list.getCompoundTagAt(n);
			int[] at = tag.getIntArray("At"), all = tag.getIntArray("Blocks");
			if (at.length != 3) continue;
			Fight f = new Fight(at[0], at[1], at[2]);
			f.over = tag.getBoolean("Over");
			for (int i = 0; i + 6 < all.length; i += 7){
				Block was = blocks[all[i + 3]], left = blocks[all[i + 5]];
				// its mod is gone
				if (was == null) continue;
				Piece p = new Piece(all[i], all[i + 1], all[i + 2], was, all[i + 4]);
				p.left = left == null ? Blocks.air : left;
				p.leftMeta = all[i + 6];
				f.pieces.put(key(p.x, p.y, p.z), p);
			}
			fights.add(f);
		}
	}

	/** Registered on both buses. */
	public static final class Events{
		@SubscribeEvent
		public void onTick(TickEvent.WorldTickEvent event){
			if (event.phase == TickEvent.Phase.END && !event.world.isRemote) of(event.world).tick();
		}

		/** A chunk with a hole in it must never be on the disk before the note of what was there. */
		@SubscribeEvent
		public void onSave(ChunkDataEvent.Save event){
			ArenaGround ground = LOADED.get(event.world);
			if (ground != null && ground.isDirty()) event.world.perWorldStorage.saveAllData();
		}

		/** What a Guardian put there is not for mining. */
		@SubscribeEvent
		public void onDrops(BlockEvent.HarvestDropsEvent event){
			ArenaGround ground = LOADED.get(event.world);
			if (ground == null || ground.fights.isEmpty()) return;
			Piece p = ground.piece(event.x, event.y, event.z);
			if (p != null && p.left == event.block) event.drops.clear();
		}
	}
}

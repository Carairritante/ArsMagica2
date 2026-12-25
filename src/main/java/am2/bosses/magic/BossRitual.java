package am2.bosses.magic;

import am2.bosses.AM2Boss;
import am2.bosses.earth.EarthShow;
import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * The scene between the offerings and the Guardian: the offerings float up, the anchors around them (torches, or
 * whatever the structure has) light up one after another, the seal opens, and the Guardian comes with its arena. Break
 * an anchor meanwhile and it stops, and the offerings are given back.
 */
public final class BossRitual{
	/** In ticks: the first anchor, one after another, the seal, the offerings become one, and it ends. */
	public static final int ANCHOR = 14, EVERY = 11, SEAL = 60, MERGE = 84, LENGTH = 106;
	private static final List<BossRitual> RUNNING = new ArrayList<BossRitual>();

	private final World world;
	private final int x, y, z, colour;
	private final AM2Boss boss;
	private final List<ItemStack> offerings = new ArrayList<ItemStack>();
	private final int[][] anchors;
	private final Block[] blocks;
	private int tick;

	private BossRitual(World world, int x, int y, int z, AM2Boss boss, int colour, List<EntityItem> items, int[][] anchors){
		this.world = world;
		this.x = x;
		this.y = y;
		this.z = z;
		this.boss = boss;
		this.colour = colour;
		this.anchors = anchors;
		blocks = new Block[anchors.length];
		for (int i = 0; i < blocks.length; i++) blocks[i] = world.getBlock(anchors[i][0], anchors[i][1], anchors[i][2]);
		for (EntityItem item : items) offerings.add(item.getEntityItem().copy());
	}

	/**
	 * Server. Takes the items and begins, around the middle of the block x, y, z, that the offerings lie in. False when
	 * one is running there already. anchors are the blocks that light up, x, y, z each, at most eight.
	 */
	public static boolean start(World world, int x, int y, int z, AM2Boss boss, int colour, List<EntityItem> items, int[][] anchors){
		for (BossRitual r : RUNNING) if (r.world == world && Math.abs(r.x - x) < 8 && Math.abs(r.y - y) < 8 && Math.abs(r.z - z) < 8) return false;
		BossRitual ritual = new BossRitual(world, x, y, z, boss, colour, items, anchors);
		for (EntityItem item : items) item.setDead();
		RUNNING.add(ritual);
		ritual.show();
		return true;
	}

	/** Server, every tick. */
	public static void tickAll(){
		for (Iterator<BossRitual> it = new ArrayList<BossRitual>(RUNNING).iterator(); it.hasNext(); ){
			BossRitual r = it.next();
			if (r.tick()) RUNNING.remove(r);
		}
	}

	/** The server stops: what was offered must not be lost. */
	public static void stopAll(){
		for (BossRitual r : RUNNING) r.giveBack();
		RUNNING.clear();
	}

	private void show(){
		List<Double> v = new ArrayList<Double>();
		v.add((double)colour);
		v.add((double)offerings.size());
		for (ItemStack stack : offerings){
			v.add((double)Item.getIdFromItem(stack.getItem()));
			v.add((double)stack.getItemDamage());
		}
		for (int[] a : anchors) for (int n : a) v.add((double)n);
		// how far the barrier is going to reach
		v.add(boss instanceof IArenaBoss ? ((IArenaBoss)boss).getArena().radius() : BossArena.RADIUS);
		double[] all = new double[v.size()];
		for (int i = 0; i < all.length; i++) all[i] = v.get(i);
		EarthShow.at(world, 0, EarthShow.RITUAL, x + 0.5D, y, z + 0.5D, all);
		sound("guardian.earth.gather", 2.0F, 1.5F);
	}

	private void sound(String name, float volume, float pitch){
		world.playSoundEffect(x + 0.5D, y + 1.0D, z + 0.5D, "arsmagica2:" + name, volume, pitch);
	}

	private boolean whole(){
		for (int i = 0; i < anchors.length; i++) if (world.getBlock(anchors[i][0], anchors[i][1], anchors[i][2]) != blocks[i]) return false;
		return world.getClosestPlayer(x + 0.5D, y, z + 0.5D, 64.0D) != null;
	}

	private boolean tick(){
		tick++;
		if (tick % 5 == 0 && !whole()){
			EarthShow.at(world, 0, EarthShow.RITUAL_END, x + 0.5D, y, z + 0.5D);
			sound("guardian.earth.shatter", 1.5F, 1.5F);
			giveBack();
			return true;
		}
		int lit = (tick - ANCHOR) / EVERY;
		if (tick >= ANCHOR && (tick - ANCHOR) % EVERY == 0 && lit < anchors.length) sound("guardian.earth.crack", 1.6F, 1.2F + 0.15F * lit);
		if (tick == SEAL) sound("guardian.earth.rise", 2.0F, 1.6F);
		if (tick == MERGE) sound("guardian.earth.shatter", 1.5F, 1.8F);
		if (tick < LENGTH) return false;
		sound("guardian.earth.impact", 3.0F, 1.0F);
		boss.setPosition(x + 0.5D, y, z + 0.5D);
		if (world.spawnEntityInWorld(boss) && boss instanceof IArenaBoss) ((IArenaBoss)boss).getArena().open(x, y, z, colour);
		return true;
	}

	private void giveBack(){
		for (ItemStack stack : offerings){
			EntityItem item = new EntityItem(world, x + 0.5D, y + 1.0D, z + 0.5D, stack);
			item.motionX = item.motionZ = 0;
			item.delayBeforeCanPickup = 20;
			world.spawnEntityInWorld(item);
		}
	}
}

package am2.bosses.magic;

import am2.bosses.AM2Boss;
import am2.network.AMNetHandler;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MathHelper;

import java.util.HashSet;
import java.util.Set;

/**
 * The barrier a ritual raises around a Guardian. Whoever is inside is held in, anyone may come in, and nothing done from
 * outside reaches it. It falls with the Guardian, or when nobody is left inside for a while. The Guardian may tear up the
 * ground inside it with take, put, crater and ball: ArenaGround puts all of it back when the fight is over.
 */
public final class BossArena{
	/** Of most of them. The strongest Guardians ask for more. */
	public static final double RADIUS = 18.0D;
	/** Ticks with nobody inside after which it falls. */
	public static final int EMPTY = 600;
	private static final double EDGE = 3.0D;

	private final AM2Boss boss;
	private final int watcher;
	private final double radius;
	private final Set<Integer> inside = new HashSet<Integer>();
	private int empty;
	private String read = "";
	private int[] place;

	/** Made in the boss's entityInit, with a free id of its data watcher: that is how the clients know of it. */
	public BossArena(AM2Boss boss, int watcher){
		this(boss, watcher, RADIUS);
	}

	/** One of another size. It is the same for every Guardian of a kind, on both sides. */
	public BossArena(AM2Boss boss, int watcher, double radius){
		this.boss = boss;
		this.radius = radius;
		this.watcher = watcher;
		boss.getDataWatcher().addObject(watcher, "");
	}

	/** Block x, y, z and colour, or null when there is no barrier. */
	private int[] at(){
		String now = boss.getDataWatcher().getWatchableObjectString(watcher);
		if (!now.equals(read)){
			String[] w = now.split(" ");
			place = w.length == 4 ? new int[]{Integer.parseInt(w[0]), Integer.parseInt(w[1]), Integer.parseInt(w[2]), Integer.parseInt(w[3])} : null;
			read = now;
		}
		return place;
	}

	public boolean isOpen(){
		return at() != null;
	}

	public double x(){
		return at()[0] + 0.5D;
	}

	public double y(){
		return at()[1];
	}

	public double z(){
		return at()[2] + 0.5D;
	}

	public double radius(){
		return radius;
	}

	public int colour(){
		return at()[3];
	}

	/** Around the middle of a block, on its floor. */
	public void open(int x, int y, int z, int colour){
		boss.getDataWatcher().updateObject(watcher, x + " " + y + " " + z + " " + colour);
		inside.clear();
		empty = 0;
	}

	public void close(){
		if (!isOpen()) return;
		if (!boss.worldObj.isRemote) ArenaGround.of(boss.worldObj).over(at()[0], at()[1], at()[2]);
		boss.getDataWatcher().updateObject(watcher, "");
	}

	public double distance(Entity e){
		return Math.hypot(e.posX - x(), e.posZ - z());
	}

	/** Whether it is inside, or there is no barrier. */
	public boolean holds(Entity e){
		return !isOpen() || e.worldObj == boss.worldObj && distance(e) <= radius + EDGE;
	}

	/** Server, every tick. The clients hold their own player too: this is for whoever got past that. */
	public void tick(){
		if (!isOpen()) return;
		ArenaGround.of(boss.worldObj).alive(at()[0], at()[1], at()[2]);
		double off = distance(boss);
		if (off > radius - 1.5D){
			double k = (radius - 1.5D) / off;
			boss.setPosition(x() + (boss.posX - x()) * k, boss.posY, z() + (boss.posZ - z()) * k);
		}
		boolean any = false;
		for (Object o : boss.worldObj.playerEntities){
			EntityPlayer p = (EntityPlayer)o;
			double d = distance(p);
			if (d <= radius){
				inside.add(p.getEntityId());
				any |= p.isEntityAlive();
			}else if (d > radius + EDGE || !p.isEntityAlive()) inside.remove(p.getEntityId());
			else if (inside.contains(p.getEntityId()) && !p.capabilities.disableDamage && boss.ticksExisted % 4 == 0)
				AMNetHandler.INSTANCE.sendVelocityAddPacket(p.worldObj, p, (x() - p.posX) / d * 0.7D, 0.05D, (z() - p.posZ) / d * 0.7D);
		}
		empty = any ? 0 : empty + 1;
		if (empty >= EMPTY) close();
	}

	// ---------------------------------------------------------------- the ground: server only, and only while it is open

	/** Breaks a block. False when it has to stay: outside, air, unbreakable, with contents, beside water, in a claim. */
	public boolean take(int x, int y, int z){
		return put(x, y, z, Blocks.air, 0);
	}

	/** Changes a block into another, never a liquid, fire, sand or one with contents. */
	public boolean put(int x, int y, int z, Block block, int meta){
		return isOpen() && !boss.worldObj.isRemote && ArenaGround.of(boss.worldObj).change(at()[0], at()[1], at()[2], radius, x, y, z, block, meta);
	}

	/** Whether this block was broken or changed in a fight and is not back yet. */
	public boolean changed(int x, int y, int z){
		return !boss.worldObj.isRemote && ArenaGround.of(boss.worldObj).changed(x, y, z);
	}

	/** A bowl in the ground around a point on it, with a ragged rim. Clears two blocks above too. How many broke. */
	public int crater(double x, double y, double z, double radius, double depth){
		int broken = 0, floor = MathHelper.floor_double(y + 0.01D) - 1;
		for (int bx = MathHelper.floor_double(x - radius); bx <= x + radius; bx++) for (int bz = MathHelper.floor_double(z - radius); bz <= z + radius; bz++){
			double far = Math.hypot(bx + 0.5D - x, bz + 0.5D - z) / radius + ragged(bx, 0, bz) * 0.18D;
			if (far >= 1.0D) continue;
			int down = (int)Math.ceil(depth * (1.0D - far * far));
			for (int by = floor + 2; by > floor - down; by--) if (take(bx, by, bz)) broken++;
		}
		return broken;
	}

	/** A ragged ball around a point. How many broke. */
	public int ball(double x, double y, double z, double radius){
		int broken = 0;
		for (int by = MathHelper.floor_double(y + radius); by >= y - radius - 1; by--) for (int bx = MathHelper.floor_double(x - radius); bx <= x + radius; bx++) for (int bz = MathHelper.floor_double(z - radius); bz <= z + radius; bz++){
			double dx = bx + 0.5D - x, dy = by + 0.5D - y, dz = bz + 0.5D - z;
			if (Math.sqrt(dx * dx + dy * dy + dz * dz) / radius + ragged(bx, by, bz) * 0.18D < 1.0D && take(bx, by, bz)) broken++;
		}
		return broken;
	}

	/** 0..1, always the same for a place. */
	private static double ragged(int x, int y, int z){
		int h = x * 374761393 + y * 1103515245 + z * 668265263;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xFFFF) / 65535.0D;
	}

	public void write(NBTTagCompound compound){
		if (isOpen()) compound.setIntArray("Arena", at().clone());
	}

	public void read(NBTTagCompound compound){
		int[] saved = compound.getIntArray("Arena");
		if (saved.length == 4) open(saved[0], saved[1], saved[2], saved[3]);
	}
}

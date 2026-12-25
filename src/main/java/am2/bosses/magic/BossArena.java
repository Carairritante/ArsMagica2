package am2.bosses.magic;

import am2.bosses.AM2Boss;
import am2.network.AMNetHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;

import java.util.HashSet;
import java.util.Set;

/**
 * The barrier a ritual raises around a Guardian. No block is touched. Whoever is inside is held in, anyone may come in,
 * and nothing done from outside reaches it. It falls with the Guardian, or when nobody is left inside for a while.
 */
public final class BossArena{
	public static final double RADIUS = 18.0D;
	/** Ticks with nobody inside after which it falls. */
	public static final int EMPTY = 600;
	private static final double EDGE = 3.0D;

	private final AM2Boss boss;
	private final int watcher;
	private final Set<Integer> inside = new HashSet<Integer>();
	private int empty;
	private String read = "";
	private int[] place;

	/** Made in the boss's entityInit, with a free id of its data watcher: that is how the clients know of it. */
	public BossArena(AM2Boss boss, int watcher){
		this.boss = boss;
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
		if (isOpen()) boss.getDataWatcher().updateObject(watcher, "");
	}

	public double distance(Entity e){
		return Math.hypot(e.posX - x(), e.posZ - z());
	}

	/** Whether it is inside, or there is no barrier. */
	public boolean holds(Entity e){
		return !isOpen() || e.worldObj == boss.worldObj && distance(e) <= RADIUS + EDGE;
	}

	/** Server, every tick. The clients hold their own player too: this is for whoever got past that. */
	public void tick(){
		if (!isOpen()) return;
		double off = distance(boss);
		if (off > RADIUS - 1.5D){
			double k = (RADIUS - 1.5D) / off;
			boss.setPosition(x() + (boss.posX - x()) * k, boss.posY, z() + (boss.posZ - z()) * k);
		}
		boolean any = false;
		for (Object o : boss.worldObj.playerEntities){
			EntityPlayer p = (EntityPlayer)o;
			double d = distance(p);
			if (d <= RADIUS){
				inside.add(p.getEntityId());
				any |= p.isEntityAlive();
			}else if (d > RADIUS + EDGE || !p.isEntityAlive()) inside.remove(p.getEntityId());
			else if (inside.contains(p.getEntityId()) && !p.capabilities.disableDamage && boss.ticksExisted % 4 == 0)
				AMNetHandler.INSTANCE.sendVelocityAddPacket(p.worldObj, p, (x() - p.posX) / d * 0.7D, 0.05D, (z() - p.posZ) / d * 0.7D);
		}
		empty = any ? 0 : empty + 1;
		if (empty >= EMPTY) close();
	}

	public void write(NBTTagCompound compound){
		if (isOpen()) compound.setIntArray("Arena", at().clone());
	}

	public void read(NBTTagCompound compound){
		int[] saved = compound.getIntArray("Arena");
		if (saved.length == 4) open(saved[0], saved[1], saved[2], saved[3]);
	}
}

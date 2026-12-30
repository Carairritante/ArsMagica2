package am2.bosses.orathion.fight;

import am2.bosses.AM2Boss;
import am2.bosses.BossActions;
import am2.bosses.EntityAirGuardian;
import am2.bosses.EntityArcaneGuardian;
import am2.bosses.EntityEarthGuardian;
import am2.bosses.EntityEnderGuardian;
import am2.bosses.EntityFireGuardian;
import am2.bosses.EntityLifeGuardian;
import am2.bosses.EntityLightningGuardian;
import am2.bosses.EntityNatureGuardian;
import am2.bosses.EntityWaterGuardian;
import am2.bosses.EntityWinterGuardian;
import am2.worldgen.orathion.OrathionRealm;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayerMP;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.IdentityHashMap;
import java.util.List;

/**
 * The ten Guardians he calls back as echoes: they fight as they always did, with less health, and
 * leave nothing behind. They come in waves, the blue orbs first, and all ten together near the end.
 */
final class OrathionEchoes implements AM2Boss.MoveGate {
	static final int WATER = 0, EARTH = 1, AIR = 2, ARCANE = 3, LIFE = 4, LIGHTNING = 5, NATURE = 6, WINTER = 7, FIRE = 8, ENDER = 9, COUNT = 10;
	/** Orb of each: blue, green, red. */
	private static final int[] TIER = {0, 0, 1, 1, 1, 1, 2, 2, 2, 2};
	private static final int[][][] WAVES = {
		{{WATER, EARTH, AIR}},
		{{ARCANE, LIFE}, {LIGHTNING, NATURE}},
		{{WINTER, FIRE, ENDER}}};
	private static final double EDGE = OrathionRealm.ARENA_RADIUS - 4;

	private final OrathionFight fight;
	private final EchoCoordination timing = new EchoCoordination();
	private boolean regroup;
	private final Map<UUID, Integer> pressure = new HashMap<UUID, Integer>();
	private int lastStrike = -1000;
	private final IdentityHashMap<AM2Boss, SwordSupport> support = new IdentityHashMap<AM2Boss, SwordSupport>();
	private final List<AM2Boss> alive = new ArrayList<AM2Boss>();

	OrathionEchoes(OrathionFight fight) {
		this.fight = fight;
	}

	static int waves(int phase) { return WAVES[phase - 1].length; }

	int count() { return alive.size(); }

	boolean has(Entity entity) { return alive.contains(entity); }

	void call(int phase, int wave) {
		int[] who = WAVES[phase - 1][wave];
		for (int i = 0; i < who.length; i++) {
			double a = Math.PI * (who.length == 1 ? .5D : .25D + .5D * i / (who.length - 1));
			raise(who[i], Math.cos(a) * 24D, -Math.sin(a) * 24D, OrathionRules.echoLife(TIER[who[i]]));
		}
		fight.sound("fight.echo_call", 1F);
	}

	/** All ten in a ring around the players. */
	void callAll() {
		for (int i = 0; i < COUNT; i++) {
			double a = Math.PI * 2 * i / COUNT - Math.PI / 2;
			raise(i, Math.cos(a) * 30D, Math.sin(a) * 30D, OrathionRules.LAST_ECHO_LIFE);
		}
	}

	private void raise(int which, double x, double z, double life) {
		AM2Boss echo = make(which);
		life *= 1D + .5D * Math.max(0, fight.mages() - 1);
		echo.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(life);
		echo.setHealth((float)life);
		echo.setLocationAndAngles(fight.cx + x, OrathionRealm.FLOOR_Y, z, (float)Math.toDegrees(Math.atan2(x, -z)), 0F);
		echo.rotationYawHead = echo.renderYawOffset = echo.rotationYaw;
		if (!fight.world.spawnEntityInWorld(echo)) return;
		echo.coordinateSummon(this);
		alive.add(echo);
		support.put(echo, new SwordSupport(echo.getHealth()));
		regroup = true;
		OrathionShow.at(fight.world, echo.getEntityId(), OrathionShow.THREAD, echo.posX, echo.posY, echo.posZ);
	}

	private AM2Boss make(int which) {
		switch (which) {
			case WATER: return new EntityWaterGuardian(fight.world);
			case EARTH: return new EntityEarthGuardian(fight.world);
			case AIR: return new EntityAirGuardian(fight.world);
			case ARCANE: return new EntityArcaneGuardian(fight.world);
			case LIFE: return new EntityLifeGuardian(fight.world);
			case LIGHTNING: return new EntityLightningGuardian(fight.world);
			case NATURE: return new EntityNatureGuardian(fight.world);
			case WINTER: return new EntityWinterGuardian(fight.world);
			case FIRE: return new EntityFireGuardian(fight.world);
			default: return new EntityEnderGuardian(fight.world);
		}
	}

	void assist(AM2Boss echo) {
		SwordSupport pool = support.get(echo);
		if (pool == null) return;
		float amount = pool.take(echo.getHealth(), fight.time);
		if (amount <= 0) return;
		echo.setHealth(Math.max(1F, echo.getHealth() - amount));
		OrathionShow.at(fight.world, echo.getEntityId(), OrathionShow.HURT,
				echo.posX, echo.posY + echo.height / 2D, echo.posZ, amount);
	}

	void tick(List<EntityPlayerMP> ready) {
		if (alive.isEmpty()) return;
		for (Iterator<AM2Boss> it = alive.iterator(); it.hasNext(); ) {
			AM2Boss echo = it.next();
			if (echo.isDead) {
				support.remove(echo);
				it.remove();
				regroup = true;
				continue;
			}
			if (fight.time % 10 == 0) keepIn(echo);
			EntityLivingBase target = echo.getAttackTarget();
			if (target != null && !ready.contains(target)) {
				echo.setAttackTarget(null);
				echo.getNavigator().clearPathEntity();
				regroup = true;
			}
			if (echo.getAttackTarget() == null && echo.getCurrentAction() == BossActions.IDLE) regroup = true;
		}
		if (ready.isEmpty() || alive.isEmpty()) return;
		if (regroup || fight.time % 20 == 0) distribute(ready);
	}

	/** An attack already under way keeps its aim. Assign the idle ones to the least covered players. */
	private void distribute(List<EntityPlayerMP> ready) {
		regroup = false;
		int[] load = new int[ready.size()];
		for (AM2Boss echo : alive) {
			if (echo.getCurrentAction() == BossActions.IDLE) continue;
			int index = ready.indexOf(echo.getAttackTarget());
			if (index >= 0) load[index]++;
		}
		double[] distance = new double[ready.size()];
		for (AM2Boss echo : alive) {
			if (echo.getCurrentAction() != BossActions.IDLE) continue;
			// With more players than Guardians, distance alone leaves the same players untouched.
			// Reassign only idle echoes, favouring uncovered mages before comparing distance.
			boolean rotate = ready.size() > 5 && ready.size() > alive.size() && fight.time % 80 == 0;
			for (int i = 0; i < ready.size(); i++) {
				EntityPlayerMP player = ready.get(i);
				distance[i] = echo.getDistanceSqToEntity(player);
				if (rotate) {
					Integer hits = pressure.get(player.getUniqueID());
					if (hits != null) distance[i] += 16000D * hits;
				}
			}
			int index = EchoCoordination.choose(load, distance, ready.indexOf(echo.getAttackTarget()));
			load[index]++;
			if (echo.getAttackTarget() != ready.get(index)) {
				echo.getNavigator().clearPathEntity();
				echo.setAttackTarget(ready.get(index));
			}
		}
	}

	void markFloor(ArenaRoutes routes) {
		for (AM2Boss echo : alive) {
			if (echo instanceof EntityEarthGuardian) ((EntityEarthGuardian)echo).getMoves().markFloor(routes);
			if (echo instanceof EntityWinterGuardian) ((EntityWinterGuardian)echo).getMoves().markFloor(routes);
			if (echo instanceof EntityFireGuardian) ((EntityFireGuardian)echo).getMoves().markFloor(routes);
			if (echo instanceof EntityLightningGuardian) ((EntityLightningGuardian)echo).getMoves().markFloor(routes);
		}
	}

	boolean windingUp() {
		for (AM2Boss echo : alive) {
			if (EchoCoordination.attacking(echo.getCurrentAction())) return true;
			if (echo instanceof EntityFireGuardian && ((EntityFireGuardian)echo).getMoves().meteorPending()) return true;
		}
		return false;
	}

	int sinceStrike() { return fight.time - lastStrike; }

	@Override
	public boolean allowRain() { return !fight.protectRoute(); }

	@Override
	public boolean start(AM2Boss echo, EntityLivingBase target, BossActions action) {
		if (fight.isOver() || !alive.contains(echo) || !echo.isEntityAlive() || !(target instanceof EntityPlayerMP)
				|| target != echo.getAttackTarget() || !target.isEntityAlive() || target.worldObj != fight.world
				|| OrathionRealm.slotOf(target.posX) != fight.slot || fight.isFallen(target)) return false;
		if (fight.protectRoute() || fight.waitingForStrikeGap()) return false;
		int focused = 0;
		boolean largeActive = false;
		for (AM2Boss other : alive) {
			if (other == echo || other.isDead) continue;
			BossActions current = other.getCurrentAction();
			if (!EchoCoordination.attacking(current)) continue;
			if (other.getAttackTarget() == target) focused++;
			if (EchoCoordination.large(current)) largeActive = true;
		}
		if (!timing.begin(fight.time, target.getUniqueID(), action, alive.size(), focused, largeActive)) return false;
		UUID id = target.getUniqueID();
		Integer hits = pressure.get(id);
		pressure.put(id, hits == null ? 1 : hits + 1);
		if (action == BossActions.STRIKE || action == BossActions.VOLLEY) lastStrike = fight.time;
		return true;
	}

	/** They jump, dash and are thrown: the disc is all the ground there is. */
	private void keepIn(EntityLivingBase echo) {
		double x = echo.posX - fight.cx, z = echo.posZ, far = Math.sqrt(x * x + z * z);
		if (far <= OrathionRealm.ARENA_RADIUS + 1 && echo.posY > OrathionRealm.FLOOR_Y - 5 && echo.posY < OrathionRealm.FLOOR_Y + 45) return;
		double k = far > EDGE - 6 ? (EDGE - 6) / far : 1D;
		echo.setPositionAndUpdate(fight.cx + x * k, OrathionRealm.FLOOR_Y + .1D, z * k);
		echo.motionX = echo.motionY = echo.motionZ = 0D;
		echo.fallDistance = 0F;
	}

	/** Its health is gone: he loses the part of himself that he had put in it. */
	void fell(EntityLivingBase echo) {
		if (!alive.remove(echo)) return;
		support.remove(echo);
		regroup = true;
		dissolve(echo);
		fight.sound("fight.echo_gone", echo.posX, echo.posZ, 1F);
		fight.lose(OrathionRules.ECHO_PRICE);
	}

	void dismiss() {
		for (AM2Boss echo : alive) dissolve(echo);
		alive.clear();
		support.clear();
		timing.clear();
		pressure.clear();
		lastStrike = -1000;
		regroup = false;
	}

	private void dissolve(EntityLivingBase echo) {
		if (!echo.isDead) OrathionShow.at(fight.world, echo.getEntityId(), OrathionShow.BREAK, echo.posX, echo.posY + 2D, echo.posZ, 3D);
		echo.setDead();
	}
}

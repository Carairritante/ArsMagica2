package am2.bosses.orathion.fight;

import am2.bosses.AM2Boss;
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
import java.util.List;

/**
 * The ten Guardians he calls back as echoes: they fight as they always did, with less health, and
 * leave nothing behind. They come in waves, the blue orbs first, and all ten together near the end.
 */
final class OrathionEchoes {
	static final int WATER = 0, EARTH = 1, AIR = 2, ARCANE = 3, LIFE = 4, LIGHTNING = 5, NATURE = 6, WINTER = 7, FIRE = 8, ENDER = 9, COUNT = 10;
	/** Orb of each: blue, green, red. */
	private static final int[] TIER = {0, 0, 1, 1, 1, 1, 2, 2, 2, 2};
	private static final int[][][] WAVES = {
		{{WATER, EARTH, AIR}},
		{{ARCANE, LIFE}, {LIGHTNING, NATURE}},
		{{WINTER, FIRE, ENDER}}};
	private static final double EDGE = OrathionRealm.ARENA_RADIUS - 4;

	private final OrathionFight fight;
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
		alive.add(echo);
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

	void tick() {
		for (Iterator<AM2Boss> it = alive.iterator(); it.hasNext(); ) {
			AM2Boss echo = it.next();
			if (echo.isDead) {
				it.remove();
				continue;
			}
			if (fight.time % 10 == 0) keepIn(echo);
			if (fight.time % 20 == 0 && echo.getAttackTarget() == null) {
				EntityPlayerMP near = fight.nearest(echo.posX, echo.posZ);
				if (near != null) echo.setAttackTarget(near);
			}
		}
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
		dissolve(echo);
		fight.lose(OrathionRules.ECHO_PRICE);
	}

	void dismiss() {
		for (AM2Boss echo : alive) dissolve(echo);
		alive.clear();
	}

	private void dissolve(EntityLivingBase echo) {
		if (!echo.isDead) OrathionShow.at(fight.world, echo.getEntityId(), OrathionShow.BREAK, echo.posX, echo.posY + 2D, echo.posZ, 3D);
		echo.setDead();
	}
}

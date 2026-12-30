package am2.bosses.orathion.fight;

import am2.bosses.orathion.OrathionActing;
import cpw.mods.fml.common.registry.IEntityAdditionalSpawnData;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

/**
 * A part of Orathion that can be hit: the hand he brings down on the disc, the light in his chest,
 * the rune of a Law, the eye of his Tornado. It has no health of its own; the fight decides what a
 * blow does. Never saved, and gone with the fight.
 */
public class EntityOrathionLimb extends EntityLiving implements IEntityAdditionalSpawnData {
	public enum Kind {
		/** Hands: a fist from above, a palm across the disc, one from below, one that closes, one at rest. */
		FIST(13F, 13F), SWEEP(12F, 12F), RISE(11F, 22F), GRASP(11F, 13F), REST(13F, 7F),
		CORE(16F, 18F), RUNE(5F, 5F), STORM(10F, 20F), STOP(16F, 16F);

		final float width, height;

		Kind(float width, float height) {
			this.width = width;
			this.height = height;
		}

		public boolean hand() { return ordinal() <= REST.ordinal(); }
	}

	private Kind kind = Kind.CORE;
	/** Ticks of warning before it arrives, and ticks it stays. */
	private int warn, stay;
	/** Its own clock: the world counts ticksExisted by itself, and not always. */
	private int age;
	private static final int GAUGE = 20, CAPTIVE = 21, VETERAN = 22;
	private int released = -1;
	private OrathionFight fight;
	OrathionFight.Attack owner;

	@Override
	protected void entityInit() {
		super.entityInit();
		dataWatcher.addObject(GAUGE, -1); // pending until the server resolves the grab
		dataWatcher.addObject(CAPTIVE, -1);
		dataWatcher.addObject(VETERAN, 0);
	}

	// Set once per hand. The gauge, not proximity to the palm, controls release.
	void capture(int entityId, boolean veteran) {
		dataWatcher.updateObject(CAPTIVE, entityId);
		dataWatcher.updateObject(VETERAN, veteran ? 1 : 0);
	}

	public int captiveId() {
		return kind == Kind.GRASP && !isDead && here() && gauge() > 0
				? dataWatcher.getWatchableObjectInt(CAPTIVE) : -1;
	}

	public boolean captiveVeteran() { return dataWatcher.getWatchableObjectInt(VETERAN) != 0; }

	public double captureAge(float partial) { return age - warn + partial; }

	private double freed(double clock) {
		return released < 0 ? 0 : OrathionRules.smooth((clock - released) / 6D);
	}

	/** Use the same clock and interpolation as the projected hand, regardless of render order. */
	public void direct(OrathionActing acting, double centre, float partial) {
		if (isDead) return;
		double clock = age + (double)partial, t = clock - warn;
		switch (kind) {
			case FIST: acting.strike(t, false); break;
			case RISE: acting.strike(t, true); break;
			case GRASP: acting.grasp(t, freed(clock)); break;
			case SWEEP:
				double x = lastTickPosX + (posX - lastTickPosX) * partial;
				acting.sweep(t - OrathionStrike.SWEEP_LEAD, (x - centre) / OrathionStrike.SWEEP_EDGE,
						stay - OrathionStrike.SWEEP_LEAD);
				break;
			default: break;
		}
	}

	/** Server-only display snapshot, including for clients that start tracking mid-attack. */
	void signal(int goal, double earned) {
		dataWatcher.updateObject(GAUGE, OrathionStrike.gauge(goal, earned));
	}

	public int gauge() { return dataWatcher.getWatchableObjectInt(GAUGE); }

	public EntityOrathionLimb(World world) {
		super(world);
		noClip = true;
		ignoreFrustumCheck = true;
		isImmuneToFire = true;
		preventEntitySpawning = false;
		forceSpawn = true;
		experienceValue = 0;
		func_110163_bv();
	}

	EntityOrathionLimb(OrathionFight fight, OrathionFight.Attack owner, Kind kind, double x, double y, double z, int warn, int stay) {
		this(fight.world);
		this.fight = fight;
		this.owner = owner;
		this.warn = warn;
		this.stay = stay;
		become(kind);
		setPosition(x, y, z);
	}

	private void become(Kind kind) {
		this.kind = kind;
		setSize(kind.width, kind.height);
	}

	@Override
	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(1000D);
		getEntityAttribute(SharedMonsterAttributes.knockbackResistance).setBaseValue(1D);
	}

	public Kind getKind() { return kind; }

	/** Whether it is where a blow can reach it. */
	public boolean here() {
		if (kind == Kind.REST && fight != null && !fight.canHitRest(this)) return false;
		return age >= warn && (stay <= 0 || age <= warn + stay);
	}

	/** How far it is out of the tear it comes through, 0 when it has gone. */
	public double out(float partial) {
		double a = age + partial;
		return OrathionRules.smooth((a - warn + 12D) / 8D) * (1D - OrathionRules.smooth((a - warn - stay - 8D) / 14D));
	}

	/**
	 * Where the hand is, from the entity: x, y, z of its wrist, the turn about x and about z in degrees
	 * (fingers to +y and palm to +z before them), and how closed it is.
	 */
	public double[] hand(float partial) {
		double age = this.age + (double)partial, t = age - warn, leave = OrathionRules.smooth((t - stay) / 22D);
		switch (kind) {
			case FIST:
				return OrathionStrike.fist(t, leave);
			case GRASP:
				return OrathionStrike.grasp(t, leave, freed(age));
			case RISE:
				return OrathionStrike.passage(t, leave);
			case SWEEP:
				// down from above the edge, across, and up again before the other pass begins
				return new double[]{0, 6D + 34D * (1D - OrathionRules.smooth((t + 16D) / 9D)) + 60D * OrathionRules.smooth((t - stay) / 14D), -17D, 90D, 90D, .15D};
			default: {
				// palm up on the ground, spent
				double down = 1D - OrathionRules.smooth(age / Math.max(1, warn));
				double settle = OrathionRules.smooth(t / 3D) * (1D - OrathionRules.smooth((t - 3D) / 5D));
				// Place the centre of the palm (7.25 blocks from the wrist) over the hit box.
				return new double[]{0, 3.5D + 26D * down + .65D * settle + 40D * leave, -7.25D,
						88D - 10D * down + 3D * settle, 180D, .25D + .30D * down + .25D * leave};
			}
		}
	}

	// ------------------------------------------------------------------ blows

	// A limb is a hit zone. Its lifetime belongs to the attack, never to an item's execution hook.
	@Override
	public void setHealth(float value) {
		if (fight == null) super.setHealth(value);
	}

	@Override
	public void onDeath(DamageSource source) {
		if (fight == null) super.onDeath(source);
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount) {
		if (worldObj.isRemote || isDead || fight == null || !here()) return false;
		Entity by = source.getEntity();
		return by instanceof EntityPlayer && fight.struck(this, (EntityPlayer)by, source, amount);
	}

	@Override
	public boolean canBeCollidedWith() { return !isDead && here(); }

	@Override
	public void onUpdate() {
		age++;
		prevPosX = lastTickPosX = posX; prevPosY = lastTickPosY = posY; prevPosZ = lastTickPosZ = posZ;
		motionX = motionY = motionZ = 0D;
		if (worldObj.isRemote) {
			// The hand opens on a confirmed rescue or miss, even while its entity is still present.
			if (kind == Kind.GRASP && age >= warn && gauge() == 0 && released < 0) released = age;
			if (steps > 0) {
				setPosition(posX + (toX - posX) / steps, posY + (toY - posY) / steps, posZ + (toZ - posZ) / steps);
				steps--;
			}
		} else if (fight == null || fight.isOver() || stay > 0 && age > warn + stay + 24) setDead();
	}

	private double toX, toY, toZ;
	private int steps;

	@Override
	public void setPositionAndRotation2(double x, double y, double z, float yaw, float pitch, int steps) {
		toX = x;
		toY = y;
		toZ = z;
		this.steps = Math.max(1, steps);
	}

	// ------------------------------------------------------------------ something that is not a creature

	@Override
	public boolean canBePushed() { return false; }

	@Override
	protected void collideWithNearbyEntities() {}

	@Override
	public void addVelocity(double x, double y, double z) {}

	@Override
	public void knockBack(Entity by, float strength, double x, double z) {}

	@Override
	public boolean handleWaterMovement() { return false; }

	@Override
	protected void fall(float distance) {}

	@Override
	protected boolean canDespawn() { return false; }

	@Override
	protected void despawnEntity() {}

	@Override
	public void addPotionEffect(PotionEffect effect) {}

	@Override
	public boolean isInRangeToRenderDist(double distance) { return true; }

	@Override
	public boolean writeToNBTOptional(NBTTagCompound tag) { return false; }

	@Override
	public boolean writeMountToNBT(NBTTagCompound tag) { return false; }

	@Override
	public void writeSpawnData(ByteBuf data) {
		data.writeByte(kind.ordinal());
		data.writeShort(warn);
		data.writeShort(stay);
		data.writeShort(age);
	}

	@Override
	public void readSpawnData(ByteBuf data) {
		Kind[] all = Kind.values();
		int k = data.readByte();
		double x = posX, y = posY, z = posZ;
		become(all[k >= 0 && k < all.length ? k : Kind.CORE.ordinal()]);
		setPosition(x, y, z);
		warn = data.readShort();
		stay = data.readShort();
		age = data.readShort();
	}
}

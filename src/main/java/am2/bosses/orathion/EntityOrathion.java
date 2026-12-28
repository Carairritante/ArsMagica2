package am2.bosses.orathion;

import am2.AMCore;
import am2.bosses.orathion.fight.EntityOrathionLimb;
import am2.worldgen.orathion.OrathionRealm;
import java.util.ArrayList;
import java.util.List;
import cpw.mods.fml.common.ObfuscationReflectionHelper;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityTrackerEntry;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.boss.IBossDisplayData;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeChunkManager;

/**
 * Orathion, the First Mage: 180 blocks of him, feet at the entity's position, facing +z at yaw 0.
 * This is the body only: he stands still and holds poses. What he does and what hurts him is in the
 * package fight, where his hands and his core are entities of their own (EntityOrathionLimb).
 * He does not extend AM2Boss, which teleports a boss to whoever hits it from over 30 blocks.
 */
public class EntityOrathion extends EntityLiving implements IBossDisplayData {
	public static final double MAX_HEALTH = 10000D;
	/** How far away players still see him, in blocks. */
	public static final int RANGE = 512;

	private static final int POSE = 20, BLEND = 21, PULLED = 22, BARE = 23, VISIBLE = 24, GAZE_X = 25, GAZE_Y = 26, PLANETS = 27, FIGHT = 28;

	/** What is on screen now and a tick ago (client), or the pose held (server). */
	private final OrathionFrame now = new OrathionFrame(), before = new OrathionFrame();
	private float[] from = new float[8];
	private ForgeChunkManager.Ticket ticket;
	private double clock, clockBefore;
	private int seenPose = -1, blendAge;
	private boolean fresh = true, tracked, gazeHeld, managedHealth;
	private final OrathionActing.Fight acting = new OrathionActing.Fight();

	public EntityOrathion(World world) {
		super(world);
		setSize(4F, 8F);
		noClip = true;
		preventEntitySpawning = false;   // blocks can be placed at his feet
		ignoreFrustumCheck = true;
		isImmuneToFire = true;
		forceSpawn = true;   // told to players even when the ground under him is not loaded for them
		func_110163_bv();    // never despawns
		experienceValue = 0;
	}

	@Override
	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(MAX_HEALTH);
		getEntityAttribute(SharedMonsterAttributes.knockbackResistance).setBaseValue(1D);
	}

	@Override
	protected void entityInit() {
		super.entityInit();
		dataWatcher.addObject(POSE, (byte)0);
		dataWatcher.addObject(BLEND, (short)30);
		dataWatcher.addObject(PULLED, (byte)-1);
		dataWatcher.addObject(BARE, (byte)0);
		dataWatcher.addObject(VISIBLE, 1F);
		dataWatcher.addObject(GAZE_X, 0F);
		dataWatcher.addObject(GAZE_Y, 0F);
		dataWatcher.addObject(PLANETS, 1F);
		dataWatcher.addObject(FIGHT, 0);
	}

	// ------------------------------------------------------------------ what the fight and the scenes set (server)

	public void setPose(OrathionPose pose, int blendTicks) {
		if (pose != getPose() && !worldObj.isRemote) {
			switch (pose) {
				case CAST: sound("cast"); break;
				case POINT: sound("point"); break;
				case FIST: sound("fist"); break;
				case REACH: case PULL_PLANET: case EXHAUSTED: sound("arm"); break;
				default:
			}
		}
		dataWatcher.updateObject(BLEND, (short)Math.max(1, blendTicks));
		dataWatcher.updateObject(POSE, (byte)pose.ordinal());
	}

	public OrathionPose getPose() {
		int i = dataWatcher.getWatchableObjectByte(POSE);
		OrathionPose[] all = OrathionPose.values();
		return all[i >= 0 && i < all.length ? i : 0];
	}

	/** Takes a planet (an index of OrathionRig.PLANETS) out of its orbit, for a scene to draw it; -1 gives it back. */
	public void setPulledPlanet(int index) { dataWatcher.updateObject(PULLED, (byte)index); }

	/** Without the helmet, as in the third phase. */
	public void setBare(boolean bare) {
		if (bare && !isBare() && !worldObj.isRemote) sound("helm");
		dataWatcher.updateObject(BARE, (byte)(bare ? 1 : 0));
	}

	/** Heard across the whole arena. */
	private void sound(String name) {
		worldObj.playSoundEffect(posX, posY + 110, posZ, "arsmagica2:orathion." + name, 12F, .97F + rand.nextFloat() * .06F);
	}

	/** What OrathionFight tells the screens: part of the fight (0 for none), Law, element, spent, Guardians. */
	public void setFight(int packed) {
		managedHealth = (packed & 3) != 0;
		dataWatcher.updateObject(FIGHT, packed);
	}

	private int fight() { return dataWatcher.getWatchableObjectInt(FIGHT); }

	public int getFightPhase() { return fight() & 3; }

	public int getLaw() { return fight() >> 2 & 3; }

	public int getLawElement() { return fight() >> 4 & 15; }

	public int counterState() { return fight(); }

	public boolean isSpent() { return (fight() >> 8 & 1) != 0; }

	public int getGuardians() { return fight() >> 9 & 15; }

	public boolean isBare() { return dataWatcher.getWatchableObjectByte(BARE) != 0; }

	/** 0 is unseen, 1 solid. */
	public void setVisibility(float visibility) { dataWatcher.updateObject(VISIBLE, MathHelper.clamp_float(visibility, 0F, 1F)); }

	public void setPlanetsVisible(float visibility) { dataWatcher.updateObject(PLANETS, MathHelper.clamp_float(visibility, 0F, 1F)); }

	/** Turns his head towards a point of the world; null lets him watch the nearest player again. */
	public void setGaze(Vec3 point) {
		gazeHeld = point != null;
		if (gazeHeld) lookAt(point);
	}

	private boolean watchPlayer() {
		net.minecraft.entity.player.EntityPlayer near = null;
		double best = RANGE * RANGE;
		for (Object o : worldObj.playerEntities) {
			net.minecraft.entity.player.EntityPlayer p = (net.minecraft.entity.player.EntityPlayer)o;
			double d = p.getDistanceSqToEntity(this);
			if (d < best) { best = d; near = p; }
		}
		if (!gazeHeld) lookAt(near == null ? null : Vec3.createVectorHelper(near.posX, near.posY + 1.5, near.posZ));
		return near != null;
	}

	private void lookAt(Vec3 point) {
		float x = 0F, y = 0F;
		if (point != null) {
			double[] p = toBody(point.xCoord, point.yCoord, point.zCoord);
			double dy = p[1] - 13.8, flat = Math.sqrt(p[0] * p[0] + p[2] * p[2]);
			// no further than his neck goes, so that he does not lag behind when someone runs back into view
			x = MathHelper.clamp_float((float)Math.toDegrees(Math.atan2(p[0], p[2])), -55F, 55F);
			y = MathHelper.clamp_float((float)Math.toDegrees(Math.atan2(dy, flat)), -40F, 40F);
		}
		if (Math.abs(x - dataWatcher.getWatchableObjectFloat(GAZE_X)) > .5F) dataWatcher.updateObject(GAZE_X, x);
		if (Math.abs(y - dataWatcher.getWatchableObjectFloat(GAZE_Y)) > .5F) dataWatcher.updateObject(GAZE_Y, y);
	}

	// ------------------------------------------------------------------ where things are

	/** Centre of a palm in the world: 0 front right, 1 front left, 2 back right, 3 back left. */
	public Vec3 getPalm(int arm) {
		return toWorld(new OrathionRig().compute(frame(1F)).palm(arm));
	}

	public Vec3 getFace() {
		return toWorld(OrathionRig.apply(new OrathionRig().compute(frame(1F)).body[OrathionRig.HEAD], new double[]{0, 13.85, 1.4}));
	}

	/** The light in the middle of his chest. */
	public Vec3 getCore() {
		return toWorld(OrathionRig.apply(new OrathionRig().compute(frame(1F)).body[OrathionRig.CHEST], new double[]{0, 10.75, 1.7}));
	}

	private Vec3 toWorld(double[] p) {
		double a = Math.toRadians(rotationYaw), c = Math.cos(a) * OrathionRig.BLOCKS_PER_UNIT, s = Math.sin(a) * OrathionRig.BLOCKS_PER_UNIT;
		return Vec3.createVectorHelper(posX + p[0] * c - p[2] * s, posY + p[1] * OrathionRig.BLOCKS_PER_UNIT, posZ + p[0] * s + p[2] * c);
	}

	private double[] toBody(double x, double y, double z) {
		double a = Math.toRadians(rotationYaw), c = Math.cos(a) / OrathionRig.BLOCKS_PER_UNIT, s = Math.sin(a) / OrathionRig.BLOCKS_PER_UNIT;
		x -= posX; z -= posZ;
		return new double[]{x * c + z * s, (y - posY) / OrathionRig.BLOCKS_PER_UNIT, -x * s + z * c};
	}

	// Only the client populates this list. A hand can be drawn before or after its owner.
	private final List<EntityOrathionLimb> hands = new ArrayList<EntityOrathionLimb>();

	public void trackHands(List<EntityOrathionLimb> visible) {
		hands.clear();
		if (visible.isEmpty()) return;
		int arena = OrathionRealm.slotOf(posX);
		for (EntityOrathionLimb hand : visible)
			if (OrathionRealm.slotOf(hand.posX) == arena) hands.add(hand);
	}

	/** How he looks at this instant. */
	public OrathionFrame frame(float partial) {
		OrathionFrame f = new OrathionFrame();
		float[] a = OrathionPose.read(before), b = OrathionPose.read(now);
		for (int i = 0; i < a.length; i++) a[i] += (b[i] - a[i]) * partial;
		OrathionPose.write(f, a);
		f.gazeX = before.gazeX + (now.gazeX - before.gazeX) * partial;
		f.gazeY = before.gazeY + (now.gazeY - before.gazeY) * partial;
		f.alpha = before.alpha + (now.alpha - before.alpha) * partial;
		f.planets = before.planets + (now.planets - before.planets) * partial;
		f.bare = before.bare + (now.bare - before.bare) * partial;
		f.pulledPlanet = now.pulledPlanet;
		f.time = fresh ? worldObj.getTotalWorldTime() + partial : clockBefore + (clock - clockBefore) * partial;
		if (worldObj.isRemote) {
			acting.apply(f, partial);
			if (f.acting != null) for (EntityOrathionLimb hand : hands) hand.direct(f.acting, posX + .5, partial);
		}
		return f;
	}

	/** The world's time, without the jumps it makes on a client when the server is slow. */
	private void updateClock() {
		clockBefore = clock;
		double off = worldObj.getTotalWorldTime() - ++clock;
		clock += fresh || Math.abs(off) > 40D ? off : MathHelper.clamp_double(off * .05, -.5, .5);
		if (Math.abs(off) > 40D || fresh) clockBefore = clock - 1D;
	}

	private void updateFrame() {
		OrathionPose.write(before, OrathionPose.read(now));
		before.gazeX = now.gazeX; before.gazeY = now.gazeY; before.alpha = now.alpha; before.planets = now.planets; before.bare = now.bare;
		int pose = getPose().ordinal();
		if (pose != seenPose) {
			from = OrathionPose.read(now);
			blendAge = 0;
			seenPose = pose;
		}
		float[] to = getPose().weights(), w = new float[8];
		int blend = Math.max(1, dataWatcher.getWatchableObjectShort(BLEND));
		float k = fresh ? 1F : Math.min(1F, ++blendAge / (float)blend);
		for (int i = 0; i < 8; i++) w[i] = from[i] + (to[i] - from[i]) * k;
		OrathionPose.write(now, w);
		if (fresh) blendAge = blend;
		float turn = fresh ? 1F : .06F;
		now.gazeX += (dataWatcher.getWatchableObjectFloat(GAZE_X) - now.gazeX) * turn;
		now.gazeY += (dataWatcher.getWatchableObjectFloat(GAZE_Y) - now.gazeY) * turn;
		float step = fresh ? 1F : .05F;
		now.alpha = towards(now.alpha, dataWatcher.getWatchableObjectFloat(VISIBLE), step);
		now.planets = towards(now.planets, dataWatcher.getWatchableObjectFloat(PLANETS), step);
		now.bare = towards(now.bare, isBare() ? 1F : 0F, fresh ? 1F : .025F);
		now.pulledPlanet = dataWatcher.getWatchableObjectByte(PULLED);
		if (fresh) {
			fresh = false;
			updateFrame();
		}
	}

	private static float towards(float v, float to, float step) {
		return v < to ? Math.min(to, v + step) : Math.max(to, v - step);
	}

	// ------------------------------------------------------------------ an entity that only stands there

	@Override
	public void onUpdate() {
		if (!worldObj.isRemote && !tracked) tracked = trackFar();
		prevPosX = lastTickPosX = posX; prevPosY = lastTickPosY = posY; prevPosZ = lastTickPosZ = posZ;
		prevRotationYaw = rotationYaw; prevRotationPitch = rotationPitch = 0F;
		rotationYawHead = prevRotationYawHead = renderYawOffset = prevRenderYawOffset = rotationYaw;
		motionX = motionY = motionZ = 0D;
		if (!worldObj.isRemote && ticksExisted % 190 == 100 && getPose() != OrathionPose.DYING && dataWatcher.getWatchableObjectFloat(VISIBLE) > .5F) sound("idle");
		if (!worldObj.isRemote && ticksExisted % 10 == 0) stayLoaded(watchPlayer());
		updateClock();
		updateFrame();
		if (worldObj.isRemote) acting.tick(getFightPhase(), getHealth(), getPose(),
				dataWatcher.getWatchableObjectFloat(GAZE_X) - now.gazeX, dataWatcher.getWatchableObjectFloat(GAZE_Y) - now.gazeY);
	}

	/** From the far side of the arena his chunk is out of view: it would unload, and he with it. */
	private void stayLoaded(boolean watched) {
		if (watched && ticket == null) {
			ticket = ForgeChunkManager.requestTicket(AMCore.instance, worldObj, ForgeChunkManager.Type.ENTITY);
			if (ticket != null) {
				ticket.bindEntity(this);
				ForgeChunkManager.forceChunk(ticket, new ChunkCoordIntPair(MathHelper.floor_double(posX) >> 4, MathHelper.floor_double(posZ) >> 4));
			}
		} else if (!watched && ticket != null) release();
	}

	private void release() {
		if (ticket != null) ForgeChunkManager.releaseTicket(ticket);
		ticket = null;
	}

	@Override
	public void setDead() {
		super.setDead();
		if (!worldObj.isRemote) release();
	}

	/** The game caps what it tells players at their view distance, which is less than the length of the arena. */
	private boolean trackFar() {
		net.minecraft.util.IntHashMap entries = ObfuscationReflectionHelper.getPrivateValue(net.minecraft.entity.EntityTracker.class, ((WorldServer)worldObj).getEntityTracker(), "trackedEntityIDs", "field_72794_c");
		EntityTrackerEntry entry = (EntityTrackerEntry)entries.lookup(getEntityId());
		if (entry == null) return false;
		entry.blocksDistanceThreshold = RANGE;
		return true;
	}

	@Override
	public void setPositionAndRotation2(double x, double y, double z, float yaw, float pitch, int steps) {
		setPosition(x, y, z);
		rotationYaw = yaw % 360F;
	}

	@Override
	public boolean isInRangeToRender3d(double x, double y, double z) { return true; }

	@Override
	public boolean isInRangeToRenderDist(double distance) { return true; }

	/** Only encounter logic writes his health in combat. Some weapons call setHealth(0) directly. */
	public void encounterHealth(float value) { super.setHealth(value); }

	@Override
	public void setHealth(float value) {
		if (!managedHealth) super.setHealth(value);
	}

	@Override
	public void onDeath(DamageSource source) {
		if (!managedHealth) super.onDeath(source);
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount) { return false; }

	@Override
	public boolean isEntityInvulnerable() { return true; }

	@Override
	public boolean canBeCollidedWith() { return false; }

	@Override
	public boolean canBePushed() { return false; }

	@Override
	protected void collideWithNearbyEntities() {}

	@Override
	public void addVelocity(double x, double y, double z) {}

	@Override
	public void knockBack(net.minecraft.entity.Entity by, float strength, double x, double z) {}

	@Override
	public boolean handleWaterMovement() { return false; }

	@Override
	protected void fall(float distance) {}

	@Override
	protected boolean canDespawn() { return false; }

	@Override
	protected void despawnEntity() {}

	@Override
	public void addPotionEffect(net.minecraft.potion.PotionEffect effect) {}

	@Override
	public AxisAlignedBB getBoundingBox() { return null; }

	/** The body of a running fight belongs to the fight, which is not saved. */
	@Override
	public boolean writeToNBTOptional(NBTTagCompound tag) { return getFightPhase() == 0 && super.writeToNBTOptional(tag); }

	@Override
	public void writeEntityToNBT(NBTTagCompound tag) {
		super.writeEntityToNBT(tag);
		tag.setByte("OrathionPose", (byte)getPose().ordinal());
		tag.setBoolean("OrathionBare", isBare());
	}

	@Override
	public void readEntityFromNBT(NBTTagCompound tag) {
		super.readEntityFromNBT(tag);
		int pose = tag.getByte("OrathionPose");
		dataWatcher.updateObject(POSE, (byte)(pose >= 0 && pose < OrathionPose.values().length ? pose : 0));
		dataWatcher.updateObject(BARE, (byte)(tag.getBoolean("OrathionBare") ? 1 : 0));
	}
}

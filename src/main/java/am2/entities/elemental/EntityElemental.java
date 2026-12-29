package am2.entities.elemental;

import am2.bosses.earth.EarthShow;
import am2.bosses.magic.SpellElement;
import am2.entities.SpawnBlacklists;
import am2.network.AMNetHandler;
import am2.utility.EntityUtilities;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What the four elementals share: a giant that shows what it is about to do, does it and rests. The server decides; the
 * clients are only told which act begins, and work out its pictures from there.
 */
public abstract class EntityElemental extends EntityMob{

	private static final int LESSER = 20;
	/** What the client draws besides the body; nobody on a server. */
	public interface Pictures{
		void lives(EntityElemental e);

		void lands(EntityElemental e, int act);
	}

	public static Pictures pictures;

	/** Entity states of ours; the game uses the low ones. */
	private static final byte STATE = 60;

	public final ElementalRules rules;
	/** What it is doing, for how many ticks, and which arm strikes. */
	private int act, actTick, strikes;
	private boolean lesserSize;
	private int strikeWait, burstWait = 40, castWait = 30;

	/** What it left behind: a ring, a road. Both sides count it by themselves. */
	private int trail, trailTick = -1;
	private double trailX, trailY, trailZ, wayX, wayZ;
	private final Set<Integer> struck = new HashSet<Integer>();

	protected EntityElemental(World world, ElementalRules rules){
		super(world);
		this.rules = rules;
		this.stepHeight = 1.0F;
		this.experienceValue = 25;
		// applyEntityAttributes ran before the rules were there
		attributes(true);
		grow();
		tasks.addTask(0, new EntityAISwimming(this));
		tasks.addTask(2, new EntityAIElementalFight(this));
		tasks.addTask(7, new EntityAIWander(this, 0.7D));
		tasks.addTask(8, new EntityAIWatchClosest(this, EntityPlayer.class, 12.0F));
		tasks.addTask(8, new EntityAILookIdle(this));
		targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
		targetTasks.addTask(3, new EntityAINearestAttackableTarget(this, EntityPlayer.class, 0, true));
	}

	@Override
	protected boolean isAIEnabled(){
		return true;
	}

	@Override
	protected void entityInit(){
		super.entityInit();
		dataWatcher.addObject(LESSER, (byte)0);
	}

	private void attributes(boolean full){
		boolean lesser = isLesser();
		getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(lesser ? lesserLife() : rules.life);
		getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(rules.speed);
		getEntityAttribute(SharedMonsterAttributes.knockbackResistance).setBaseValue(lesser ? 0 : rules.steadiness);
		getEntityAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(lesser ? lesserStrike() : rules.strike);
		getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(24);
		if (full) setHealth(getMaxHealth());
	}

	private void grow(){
		lesserSize = isLesser();
		if (lesserSize) setSize(1.0F, 2.0F);
		else setSize(rules.width, rules.height);
	}

	/**
	 * The size and the strength that elementals had of old, without their great moves: for whoever calls several at once,
	 * as the Life Guardian does. Before it enters the world.
	 */
	public EntityElemental lesser(){
		dataWatcher.updateObject(LESSER, (byte)1);
		experienceValue = 5;
		attributes(true);
		grow();
		return this;
	}

	public final boolean isLesser(){
		return dataWatcher.getWatchableObjectByte(LESSER) == 1;
	}

	protected int lesserLife(){
		return 20;
	}

	@Override
	public int getTotalArmorValue(){
		return rules.armour;
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound tag){
		super.writeEntityToNBT(tag);
		tag.setBoolean("Lesser", isLesser());
	}

	@Override
	public void readEntityFromNBT(NBTTagCompound tag){
		super.readEntityFromNBT(tag);
		float life = getHealth(), most = getMaxHealth();
		dataWatcher.updateObject(LESSER, (byte)(tag.getBoolean("Lesser") ? 1 : 0));
		// one that was saved before they grew comes back whole
		attributes(false);
		if (most < getMaxHealth() && life >= most) setHealth(getMaxHealth());
		grow();
	}

	// ---------------------------------------------------------------- what it does

	public final int act(){
		return act;
	}

	/** Ticks since its act began. */
	public final double actTime(float partial){
		return act == 0 ? 0 : actTick - 1 + partial;
	}

	/** Which arm strikes now: 1 left, -1 right. */
	public final int arm(){
		return strikes % 2 == 0 ? -1 : 1;
	}

	/** What is left of a burst or a cast on the ground, or 0. */
	public final int trail(){
		return trailTick < 0 ? 0 : trail;
	}

	public final double trailTime(float partial){
		return trailTick - 1 + partial;
	}

	/** x, y, z of where it began and the way it goes. */
	public final double[] trailPlace(){
		return new double[]{trailX, trailY, trailZ, wayX, wayZ};
	}

	private void begin(int which){
		act = which;
		actTick = 0;
		if (which == ElementalRules.STRIKE) strikes++;
		if (which == ElementalRules.BURST || which == ElementalRules.CAST) ignoreFrustumCheck = true;
		if (worldObj.isRemote) return;
		worldObj.setEntityState(this, (byte)(STATE + which));
		if (which == ElementalRules.STRIKE) strikeWait = 26;
		else if (which == ElementalRules.BURST) burstWait = 130 + rand.nextInt(50);
		else castWait = isLesser() ? ElementalRules.length(which) : 90 + rand.nextInt(50);
		sound(which);
	}

	/** Chooses, or not, something to do about its target now. */
	final boolean decide(EntityLivingBase target){
		if (act != 0 || !isEntityAlive()) return false;
		double gap = getDistanceToEntity(target) - (width + target.width) / 2, up = target.boundingBox.minY - boundingBox.minY;
		boolean sees = getEntitySenses().canSee(target);
		if (!isLesser() && burstWait <= 0 && gap < 3.6D && Math.abs(up) < 3 && sees && (onGround || isInWater())) begin(ElementalRules.BURST);
		else if (strikeWait <= 0 && gap < 1.6D && up < height && up > -target.height - 0.5D) begin(ElementalRules.STRIKE);
		else if (castWait <= 0 && casts() && gap < castRange() && (gap > 3.0D || up > 2) && sees) begin(ElementalRules.CAST);
		return act != 0;
	}

	protected boolean casts(){
		return !isLesser();
	}

	protected double castRange(){
		return ElementalRules.CAST_RANGE - 2;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void handleHealthUpdate(byte state){
		if (state > STATE && state <= STATE + ElementalRules.CAST) begin(state - STATE);
		else super.handleHealthUpdate(state);
	}

	@Override
	public void onLivingUpdate(){
		if (lesserSize != isLesser()) grow();
		if (strikeWait > 0) strikeWait--;
		if (burstWait > 0) burstWait--;
		if (castWait > 0) castWait--;
		if (act != 0) acting();
		if (trailTick >= 0) trailing();
		super.onLivingUpdate();
		if (worldObj.isRemote && pictures != null) pictures.lives(this);
	}

	private void acting(){
		actTick++;
		int lands = ElementalRules.lands(act);
		EntityLivingBase target = getAttackTarget();
		if (!worldObj.isRemote){
			if (target != null && actTick < lands - ElementalRules.COMMITTED){
				// in steps that the clients are told exactly
				float yaw = (float)Math.toDegrees(Math.atan2(target.posZ - posZ, target.posX - posX)) - 90;
				rotationYaw = MathHelper.floor_float(yaw * 256 / 360) * 360 / 256.0F;
			}
			rotationYawHead = rotationYaw;
		}
		renderYawOffset = rotationYaw;
		if (isEntityAlive() && !worldObj.isRemote && actTick < lands) preparing(act, actTick, target);
		if (actTick == lands && isEntityAlive()){
			if (!worldObj.isRemote) land(act, target);
			if (act != ElementalRules.STRIKE) leave(act);
			if (worldObj.isRemote && pictures != null) pictures.lands(this, act);
		}
		if (actTick >= ElementalRules.length(act)) act = 0;
	}

	private void leave(int which){
		trail = which;
		trailTick = 0;
		trailX = posX;
		trailY = boundingBox.minY;
		trailZ = posZ;
		double yaw = Math.toRadians(rotationYaw);
		wayX = -Math.sin(yaw);
		wayZ = Math.cos(yaw);
		struck.clear();
	}

	private void trailing(){
		trailTick++;
		if (!worldObj.isRemote){
			if (trail == ElementalRules.CAST && hasRoad() && trailTick <= ElementalRules.LANE_TICKS) road();
			if (trail == ElementalRules.BURST && hasRing() && trailTick <= ElementalRules.RING_TICKS) ring();
		}
		if (trailTick > 44){
			trailTick = -1;
			ignoreFrustumCheck = false;
		}
	}

	/** If its cast runs along the ground, and if its burst is a ring that has to be jumped. */
	public boolean hasRoad(){
		return false;
	}

	public boolean hasRing(){
		return false;
	}

	/** Every tick of an act before it lands, on the server. */
	protected void preparing(int which, int tick, EntityLivingBase target){
	}

	/** The moment that an act lands, on the server. */
	protected void land(int which, EntityLivingBase target){
		if (which == ElementalRules.STRIKE){
			double yaw = Math.toRadians(rotationYaw), x = posX - Math.sin(yaw) * (width / 2 + 1), z = posZ + Math.cos(yaw) * (width / 2 + 1);
			for (EntityLivingBase e : near(x, boundingBox.minY, z, isLesser() ? 1.6D : 2.3D, height)){
				if (e != target && !getEntitySenses().canSee(e)) continue;
				if (hit(e, strength(), ElementalRules.STRIKE)) struck(e);
			}
		}else if (which == ElementalRules.BURST && !hasRing()){
			for (EntityLivingBase e : near(posX, boundingBox.minY - 1, posZ, ElementalRules.BURST_RADIUS, height + 1))
				if (getEntitySenses().canSee(e) && hit(e, rules.burst, ElementalRules.BURST)) burst(e);
		}
	}

	/** With what potions add to it. */
	private float strength(){
		return (float)getEntityAttribute(SharedMonsterAttributes.attackDamage).getAttributeValue();
	}

	protected float lesserStrike(){
		return 2;
	}

	private void ring(){
		double r = ElementalRules.ring(trailTick);
		for (EntityLivingBase e : near(trailX, trailY - 1, trailZ, r, 2.4D)){
			// who is in the air when it passes is spared
			if (!e.onGround && e.boundingBox.minY > trailY + 0.25D || !struck.add(e.getEntityId())) continue;
			if (hit(e, rules.burst, ElementalRules.BURST)) burst(e);
		}
	}

	private void road(){
		double along = trailTick * ElementalRules.LANE_SPEED, x = trailX + wayX * along, z = trailZ + wayZ * along;
		double y = EarthShow.ground(worldObj, x, trailY + 1, z, 2, 6);
		for (EntityLivingBase e : near(x, y - 1, z, ElementalRules.LANE_HALF + 1.5D, ElementalRules.LANE_HIGH + 1)){
			if (!ElementalRules.inLane(e.posX - trailX, e.posZ - trailZ, wayX, wayZ, trailTick, e.width / 2) || !struck.add(e.getEntityId())) continue;
			if (hit(e, rules.cast, ElementalRules.CAST)) cast(e);
		}
	}

	private boolean hit(EntityLivingBase e, float damage, int which){
		return e.attackEntityFrom(source(which), damage);
	}

	protected DamageSource source(int which){
		return DamageSource.causeMobDamage(this);
	}

	/** What each of its blows does besides the damage. */
	protected void struck(EntityLivingBase e){
	}

	protected void burst(EntityLivingBase e){
	}

	protected void cast(EntityLivingBase e){
	}

	/** Throws somebody away from a place, or towards it when away is less than 0. */
	protected final void push(EntityLivingBase e, double x, double z, double away, double up){
		double dx = e.posX - x, dz = e.posZ - z, d = Math.max(0.3D, Math.sqrt(dx * dx + dz * dz));
		if (e instanceof EntityPlayer){
			if (!((EntityPlayer)e).capabilities.disableDamage) AMNetHandler.INSTANCE.sendVelocityAddPacket(worldObj, e, dx / d * away, up, dz / d * away);
		}else e.addVelocity(dx / d * away, up, dz / d * away);
	}

	/** Its foes inside an upright cylinder. */
	protected final List<EntityLivingBase> near(double x, double y, double z, double radius, double tall){
		List<EntityLivingBase> out = new java.util.ArrayList<EntityLivingBase>();
		for (Object o : worldObj.getEntitiesWithinAABB(EntityLivingBase.class, net.minecraft.util.AxisAlignedBB.getBoundingBox(x - radius, y, z - radius, x + radius, y + tall, z + radius))){
			EntityLivingBase e = (EntityLivingBase)o;
			double dx = e.posX - x, dz = e.posZ - z, far = radius + e.width / 2;
			if (dx * dx + dz * dz <= far * far && isFoe(e)) out.add(e);
		}
		return out;
	}

	/** Whom its wide blows hurt: its target, and players and what they called; when a player called it, what hunts them. */
	private boolean isFoe(EntityLivingBase e){
		if (e == this || !e.isEntityAlive()) return false;
		boolean mine = servesPlayer(this);
		if (mine && EntityUtilities.getOwner(this) == e.getEntityId()) return false;
		if (e == getAttackTarget()) return true;
		boolean player = e instanceof EntityPlayer || servesPlayer(e);
		if (mine) return !player && e instanceof net.minecraft.entity.monster.IMob;
		return player;
	}

	private static boolean servesPlayer(EntityLivingBase e){
		return EntityUtilities.isSummon(e) && e.worldObj.getEntityByID(EntityUtilities.getOwner(e)) instanceof EntityPlayer;
	}

	// ---------------------------------------------------------------- what is done to it

	/** How much of a blow it feels, by the magic that is in it. */
	protected abstract float feels(SpellElement element, DamageSource source);

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount){
		float share = source.canHarmInCreative() ? 1 : feels(SpellElement.of(source), source);
		return share > 0 && super.attackEntityFrom(source, amount * share);
	}

	// ---------------------------------------------------------------- what it leaves

	/** So many of something, more with looting, or nothing at all by chance. */
	protected final void leaves(Item item, int meta, int least, int most, double chance, int looting){
		if (rand.nextDouble() >= chance * (1 + 0.15D * looting)) return;
		int count = least + rand.nextInt(most - least + 1) + (looting > 0 ? rand.nextInt(looting + 1) : 0);
		if (count > 0) entityDropItem(new ItemStack(item, count, meta), 0.5F);
	}

	/** What is worth something falls only for a player, or for what a player calls. */
	protected abstract void spoils(int looting);

	@Override
	protected final void dropFewItems(boolean byPlayer, int looting){
		if (byPlayer && !isLesser()) spoils(looting);
	}

	@Override
	protected void dropRareDrop(int kind){
	}

	// ---------------------------------------------------------------- the rest

	/** The family of sounds of the Guardian of its element. */
	protected abstract String voice(String what);

	private void sound(int which){
		playSound(voice(which == ElementalRules.STRIKE ? "strike" : which == ElementalRules.BURST ? "gather" : "cast"), which == ElementalRules.STRIKE ? 1.0F : 1.6F, 1.15F);
	}

	@Override
	protected float getSoundPitch(){
		return (isLesser() ? 1.5F : 1.1F) + (rand.nextFloat() - rand.nextFloat()) * 0.1F;
	}

	@Override
	protected String getLivingSound(){
		return voice("idle");
	}

	@Override
	protected String getHurtSound(){
		return voice("hurt");
	}

	@Override
	protected String getDeathSound(){
		return voice("death");
	}

	@Override
	protected void func_145780_a(int x, int y, int z, Block block){
		playSound(voice("step"), 0.25F, 0.8F);
	}

	@Override
	public int getTalkInterval(){
		return 160;
	}

	@Override
	public int getMaxSpawnedInChunk(){
		return 2;
	}

	@Override
	public boolean getCanSpawnHere(){
		return SpawnBlacklists.entityCanSpawnHere(posX, posZ, worldObj, this) && super.getCanSpawnHere();
	}

	/** Whoever it hits by touch, for the code of others that asks. */
	@Override
	public boolean attackEntityAsMob(Entity e){
		return e.attackEntityFrom(DamageSource.causeMobDamage(this), strength());
	}
}

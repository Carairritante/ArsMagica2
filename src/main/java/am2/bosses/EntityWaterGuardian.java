package am2.bosses;

import am2.bosses.ai.EntityAIWaterMoves;
import am2.bosses.earth.EarthShow;
import am2.bosses.magic.BossArena;
import am2.bosses.magic.IArenaBoss;
import am2.bosses.magic.SpellElement;
import am2.bosses.water.WaterMoves;
import am2.bosses.water.WaterRules;
import am2.bosses.water.WaterShow;
import am2.damage.DamageSourceFrost;
import am2.damage.DamageSourceLightning;
import am2.damage.DamageSources;
import am2.items.ItemsCommonProxy;
import am2.network.AMNetHandler;
import am2.playerextensions.ExtendedProperties;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import static am2.playerextensions.ExtendedProperties.UPD_CURRENT_MANA_FATIGUE;

/**
 * The Water Guardian: always flowing, so most of a blow goes through it, and always a trickster. Five drops around it
 * show how much of its flow is left; magic takes them, lightning two at a time, and frost makes it stand still. It
 * hides among copies of itself, and whoever strikes a copy sets its fury free. The moves are in WaterMoves; how it
 * looks is drawn by am2.client.guardian.
 */
public class EntityWaterGuardian extends AM2Boss implements IArenaBoss{
	/** Data watcher: see the values below. */
	private static final int STAGE = 20, IS_CLONE = 21, FLOW = 22, ARENA = 23, FROST = 24;
	private static final byte STAGE_RISING = 0, STAGE_WHOLE = 1, STAGE_ENRAGED = 2;
	private static final byte CHILLED = 1, FROZEN = 2;

	private WaterMoves moves;
	private BossArena arena;
	private int dying, flowWait, chill, freezeWait;
	private EntityWaterGuardian master;
	private double glideX, glideZ;
	private boolean gliding;

	/** Client: where the body points, turned smoothly. */
	public float bodyYaw, prevBodyYaw;
	/** Client: the pose it was in when the move changed, kept by its renderer. */
	public Object look;
	/** For the old model, which the Box of Illusions still wears. */
	private float orbitRotation;
	public float spinRotation = 0;

	public EntityWaterGuardian(World par1World){
		super(par1World);
		this.setSize(1.5f, 3.4f);
		this.ignoreFrustumCheck = true;
		this.currentAction = BossActions.RISING;
		ExtendedProperties.For(this).setMagicLevelWithMana(10);
	}

	@Override
	protected void entityInit(){
		super.entityInit();
		this.dataWatcher.addObject(STAGE, STAGE_RISING);
		this.dataWatcher.addObject(IS_CLONE, (byte)0);
		this.dataWatcher.addObject(FLOW, WaterRules.FLOW_FULL);
		this.dataWatcher.addObject(FROST, (byte)0);
		this.arena = new BossArena(this, ARENA);
	}

	@Override
	protected void initSpecificAI(){
		this.tasks.addTask(2, new EntityAIWaterMoves(this));
	}

	@Override
	protected void applyEntityAttributes(){
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(100D);
	}

	public WaterMoves getMoves(){
		if (moves == null) moves = new WaterMoves(this);
		return moves;
	}

	@Override
	public BossArena getArena(){
		return arena;
	}

	/** The place of its ritual stays as it was. */
	@Override
	protected boolean breaksBlocks(){
		return !isClone() && !arena.isOpen();
	}

	private byte stage(){
		return dataWatcher.getWatchableObjectByte(STAGE);
	}

	/** Second phase: below half of its life. */
	public boolean isEnraged(){
		return stage() == STAGE_ENRAGED;
	}

	public int getDyingTicks(){
		return dying;
	}

	/** Nothing hurts it while it appears or changes. */
	private boolean untouchable(){
		return currentAction == BossActions.RISING || currentAction == BossActions.ENRAGING;
	}

	/** It is a puddle that runs over the ground. */
	public boolean isMelted(){
		return currentAction == BossActions.VEIL && ticksInCurrentAction >= WaterRules.DIVE_GO && ticksInCurrentAction < WaterRules.DIVE_OUT;
	}

	/** What can be hit of it: its own box is as thin as a player's. */
	public AxisAlignedBB body(){
		return parts[0].boundingBox;
	}

	// ---------------------------------------------------------------- its flow

	/** What is left of its flow, in quarters of a drop. */
	public int getFlow(){
		return dataWatcher.getWatchableObjectInt(FLOW);
	}

	private void setFlow(int flow){
		dataWatcher.updateObject(FLOW, Math.max(0, Math.min(WaterRules.FLOW_FULL, flow)));
	}

	public boolean isFrozen(){
		return dataWatcher.getWatchableObjectByte(FROST) == FROZEN;
	}

	/** The next frost makes it stand still. */
	public boolean isChilled(){
		return dataWatcher.getWatchableObjectByte(FROST) == CHILLED;
	}

	private void frost(int state){
		dataWatcher.updateObject(FROST, (byte)state);
	}

	private void sound(String name, float volume, float pitch){
		worldObj.playSoundAtEntity(this, "arsmagica2:guardian.water." + name, volume, pitch);
	}

	/** It has no shape any more: nothing goes through it now. */
	public void collapse(){
		interrupt();
		setFlow(0);
		flowWait = WaterRules.FLOW_WAIT;
		setCurrentAction(BossActions.STAGGERED);
		WaterShow.send(this, WaterShow.COLLAPSE, posX, posY, posZ);
		sound("collapse", 3.5F, 1.0F);
	}

	/** Ice all through, and with it whatever it was doing. */
	public void freeze(){
		boolean flood = getMoves().freezeFlood();
		interrupt();
		chill = 0;
		freezeWait = WaterRules.FREEZE_AGAIN;
		frost(FROZEN);
		setCurrentAction(BossActions.STAGGERED);
		WaterShow.send(this, WaterShow.ICE, posX, posY, posZ, 2);
		sound("freeze", flood ? 5.0F : 3.5F, flood ? 0.8F : 1.0F);
	}

	private void interrupt(){
		getMoves().found();
		glide(0, 0);
		if (isFrozen()) frost(0);
	}

	/** Frost never hurt it. The first one chills it, and the next makes it ice; while it spins or floods the place one is enough. Water that still waits to be thrown falls as ice. */
	private void chill(){
		if (isFrozen() || untouchable()) return;
		if (getMoves().freezeWater()){
			sound("shatter", 2.5F, 1.4F);
			setFlow(getFlow() - 2 * WaterRules.DROP);
			if (getFlow() <= 0){
				collapse();
				return;
			}
		}
		if (freezeWait > 0){
			WaterShow.send(this, WaterShow.ICE, posX, posY, posZ, 1);
			sound("chill", 2.0F, 1.5F);
			return;
		}
		if (isChilled() || currentAction == BossActions.SPINNING || getMoves().floods()){
			freeze();
			return;
		}
		chill = WaterRules.CHILL_LAST;
		frost(CHILLED);
		WaterShow.send(this, WaterShow.ICE, posX, posY, posZ, 1);
		sound("chill", 2.5F, 1.0F);
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount){
		Entity by = source.getSourceOfDamage();
		if (by == this || by instanceof EntityWaterGuardian || source == DamageSource.drown) return false;
		SpellElement element = SpellElement.of(source);
		boolean absolute = source.canHarmInCreative() || by instanceof EntityPlayer && ((EntityPlayer)by).capabilities.isCreativeMode && element == SpellElement.NONE;
		if (isClone()) return !worldObj.isRemote && !source.canHarmInCreative() ? deceive(source) : super.attackEntityFrom(source, amount);
		if (untouchable() && !absolute) return false;
		if (worldObj.isRemote || absolute || getHealth() <= 0 || by == null && source.getEntity() == null) return super.attackEntityFrom(source, amount);
		if (!arena.holds(source.getEntity() == null ? by : source.getEntity())) return false;
		if (hurtResistantTime > maxHurtResistantTime / 2.0F) return false;
		if (element == SpellElement.FROST){
			hurtResistantTime = 30;
			chill();
			return false;
		}
		// under the ground only lightning finds it
		if (isMelted() && element != SpellElement.LIGHTNING) return false;
		if (element == SpellElement.WATER){
			hurtResistantTime = 30;
			heal(2.0F);
			setFlow(WaterRules.worn(getFlow(), element));
			WaterShow.send(this, WaterShow.DRANK, posX, posY, posZ);
			sound("drank", 2.5F, 1.0F);
			return false;
		}
		amount = Math.min(7.0F, amount);
		boolean open = currentAction == BossActions.STAGGERED;
		if (!open && (isMelted() || getMoves().found())){
			// the true one was found, or it was pulled out of the ground
			collapse();
			return super.attackEntityFrom(source, amount);
		}
		if (open || getFlow() <= 0) return super.attackEntityFrom(source, amount);
		int left = WaterRules.worn(getFlow(), element);
		boolean hurt = super.attackEntityFrom(source, amount * WaterRules.FLUID);
		if (getHealth() <= 0) return hurt;
		WaterShow.send(this, WaterShow.SPLASH, posX, posY, posZ, element.colour, element == SpellElement.NONE ? 0 : WaterRules.drops(getFlow()) - WaterRules.drops(left));
		sound("through", 2.0F, 0.9F + 0.3F * rand.nextFloat());
		setFlow(left);
		if (left <= 0) collapse();
		return hurt;
	}

	/** One of its own needles, or its dragon, came back. */
	public void struckByItsOwn(EntityLivingBase by, float damage, int drops){
		if (by == null || untouchable() || getHealth() <= 0) return;
		hurtResistantTime = 0;
		super.attackEntityFrom(DamageSources.causeEntityPhysicalDamage(by), 0.01F);
		setHealth(Math.max(1.0F, getHealth() - damage));
		if (currentAction == BossActions.STAGGERED || getFlow() <= 0) return;
		setFlow(getFlow() - drops * WaterRules.DROP);
		if (getFlow() <= 0) collapse();
	}

	@Override
	protected float modifyDamageAmount(DamageSource source, float damageAmt){
		if (source instanceof DamageSourceFrost) return 0;
		// what opens it was already counted, and AM2Boss cut it at 7
		if (source instanceof DamageSourceLightning) damageAmt *= 2.0f;
		return currentAction == BossActions.STAGGERED ? damageAmt * WaterRules.OPEN : damageAmt;
	}

	// ---------------------------------------------------------------- copies

	public boolean isClone(){
		return dataWatcher.getWatchableObjectByte(IS_CLONE) == 1;
	}

	/** Makes this one a copy of another. */
	public void copy(EntityWaterGuardian of){
		master = of;
		dataWatcher.updateObject(IS_CLONE, (byte)1);
		dataWatcher.updateObject(STAGE, of.stage());
		dataWatcher.updateObject(FLOW, of.getFlow());
		tasks.taskEntries.clear();
		targetTasks.taskEntries.clear();
		currentAction = BossActions.IDLE;
		setHealth(of.getHealth());
	}

	public void vanish(int how){
		if (isDead) return;
		WaterShow.send(this, how, posX, posY, posZ);
		setDead();
	}

	/** Someone fell for it: the copies burst, and the true one answers with its fury. */
	private boolean deceive(DamageSource source){
		if (source.getEntity() == null || isDead || master == null) return false;
		sound("burst", 3.0F, 1.2F);
		master.getMoves().deceived(source.getEntity());
		return true;
	}

	@Override
	public boolean writeToNBTOptional(NBTTagCompound compound){
		return !isClone() && super.writeToNBTOptional(compound);
	}

	// ---------------------------------------------------------------- living

	/** Server: the move is over. */
	public void finish(){
		if (stage() == STAGE_RISING) dataWatcher.updateObject(STAGE, STAGE_WHOLE);
		if (isFrozen()){
			frost(0);
			WaterShow.send(this, WaterShow.ICE, posX, posY, posZ, 3);
			sound("shatter", 3.0F, 1.0F);
		}
		setCurrentAction(BossActions.IDLE);
	}

	/** Turns toward a point, at most this many degrees. */
	public void turnTo(double x, double z, float most){
		double dx = x - posX, dz = z - posZ;
		if (dx * dx + dz * dz < 0.04D) return;
		float want = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
		rotationYaw += MathHelper.clamp_float(MathHelper.wrapAngleTo180_float(want - rotationYaw), -most, most);
		renderYawOffset = rotationYaw;
	}

	/** Flows this way until told otherwise; 0, 0 leaves it to its legs. */
	public void glide(double x, double z){
		glideX = x;
		glideZ = z;
		gliding = x != 0 || z != 0;
	}

	/** Around someone, between two distances, looking at them. */
	public void circle(EntityLivingBase target, int side, double least, double most, double speed){
		double dx = target.posX - posX, dz = target.posZ - posZ, distance = Math.max(0.1D, Math.hypot(dx, dz));
		dx /= distance;
		dz /= distance;
		double in = distance < least ? -1.0D : distance > most ? 0.8D : 0.0D;
		turnTo(target.posX, target.posZ, 14);
		glide((dx * in - dz * side * 0.75D) * speed, (dz * in + dx * side * 0.75D) * speed);
	}

	@Override
	protected boolean isMovementBlocked(){
		return super.isMovementBlocked() || untouchable() || currentAction == BossActions.STAGGERED;
	}

	@Override
	public void knockBack(Entity by, float amount, double x, double z){
		if (currentAction == BossActions.IDLE && !isClone() && getFlow() <= 0) super.knockBack(by, amount, x, z);
	}

	@Override
	public void setCurrentAction(BossActions action){
		super.setCurrentAction(action);
		this.spinRotation = 0;
		if (!worldObj.isRemote) AMNetHandler.INSTANCE.sendActionUpdateToAllAround(this);
	}

	@Override
	public void onUpdate(){
		if (motionY < 0) motionY *= 0.8D;
		if (!worldObj.isRemote && gliding && getHealth() > 0){
			motionX += (glideX - motionX) * 0.5D;
			motionZ += (glideZ - motionZ) * 0.5D;
		}
		super.onUpdate();
		if (worldObj.isRemote){
			client();
			return;
		}
		if (isDead || getHealth() <= 0) return;
		int guard = maxHurtResistantTime / 2 + (currentAction == BossActions.STAGGERED ? WaterRules.PAUSE_OPEN : WaterRules.PAUSE);
		if (hurtResistantTime > guard) hurtResistantTime = guard;
		if (isClone()){
			if (master == null || master.isDead || master.getHealth() <= 0 || ticksExisted > 400){
				vanish(WaterShow.CLONE_GONE);
				return;
			}
		}else{
			if (stage() == STAGE_WHOLE && getHealth() <= getMaxHealth() / 2.0F && !isMelted()){
				dataWatcher.updateObject(STAGE, STAGE_ENRAGED);
				frost(0);
				setFlow(WaterRules.FLOW_FULL);
				getMoves().begin(BossActions.ENRAGING, getAttackTarget());
			}
			flow();
		}
		arena.tick();
		getMoves().tick();
	}

	/** Its drops come back one by one, faster in its own flood. */
	private void flow(){
		if (freezeWait > 0) freezeWait--;
		if (chill > 0 && --chill == 0 && isChilled()) frost(0);
		if (currentAction == BossActions.STAGGERED || getFlow() >= WaterRules.FLOW_FULL) return;
		flowWait -= getMoves().floods() ? 2 : 1;
		if (flowWait > 0) return;
		flowWait = WaterRules.FLOW_EVERY;
		setFlow(getFlow() + WaterRules.DROP);
	}

	private void client(){
		// whoever comes near later was not told what it is doing, but the watcher says that it is up
		if (currentAction == BossActions.RISING && (stage() != STAGE_RISING || isClone())) currentAction = BossActions.IDLE;
		if (getHealth() <= 0) dying++;
		prevBodyYaw = bodyYaw;
		float want = MathHelper.wrapAngleTo180_float(rotationYaw - bodyYaw);
		bodyYaw += ticksExisted < 3 ? want : MathHelper.clamp_float(want * 0.5F, -30.0F, 30.0F);
		orbitRotation = (orbitRotation + (isClone() ? -2f : 2f)) % 360;
		if (currentAction == BossActions.SPINNING || currentAction == BossActions.CASTING) spinRotation = (spinRotation - 30) % 360;
	}

	public float getOrbitRotation(){
		return orbitRotation;
	}

	@Override
	protected void fall(float par1){
	}

	// ---------------------------------------------------------------- dying

	@Override
	public void onDeath(DamageSource src){
		super.onDeath(src);
		if (worldObj.isRemote || isClone() || !(src.getEntity() instanceof EntityPlayer)) return;
		EntityPlayer p = (EntityPlayer)src.getEntity();
		ExtendedProperties.For(p).guardian1 = true;
		ExtendedProperties.For(p).setUpdateFlag(UPD_CURRENT_MANA_FATIGUE);
	}

	/** It takes its time to die: it cannot hold its shape, the rain goes back up, and all of it becomes one drop. */
	@Override
	protected void onDeathUpdate(){
		motionX = motionZ = 0;
		if (worldObj.isRemote) return;
		dying++;
		if (dying == 1){
			getMoves().clear();
			glide(0, 0);
			frost(0);
			setCurrentAction(BossActions.IDLE);
			setFlow(0);
			WaterShow.send(this, WaterShow.DEATH, posX, posY, posZ);
			sound("dying", 5.0F, 1.0F);
		}
		if (dying == WaterRules.DIE_BURST) sound("burst", 5.0F, 0.7F);
		if (dying >= WaterRules.DIE_END){
			deathTime = 19;
			super.onDeathUpdate();
		}
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound compound){
		super.writeEntityToNBT(compound);
		compound.setBoolean("isClone", isClone());
		compound.setByte("WaterStage", stage());
		compound.setInteger("WaterFlow", getFlow());
		arena.write(compound);
	}

	/** One saved before this, or put in the world by a command, is already up. */
	@Override
	public void readEntityFromNBT(NBTTagCompound compound){
		super.readEntityFromNBT(compound);
		dataWatcher.updateObject(IS_CLONE, compound.getBoolean("isClone") ? (byte)1 : (byte)0);
		byte stage = compound.hasKey("WaterStage") ? compound.getByte("WaterStage") : STAGE_WHOLE;
		dataWatcher.updateObject(STAGE, stage);
		setFlow(compound.hasKey("WaterFlow") ? compound.getInteger("WaterFlow") : WaterRules.FLOW_FULL);
		arena.read(compound);
		currentAction = stage == STAGE_RISING ? BossActions.RISING : BossActions.IDLE;
	}

	@Override
	public boolean isInRangeToRenderDist(double distanceSq){
		return distanceSq < 16384.0D;
	}

	@Override
	public int getTotalArmorValue(){
		return 10;
	}

	@Override
	protected void dropFewItems(boolean par1, int par2){
		if (isClone()) return;
		if (par1)
			this.entityDropItem(new ItemStack(ItemsCommonProxy.rune, 1 + rand.nextInt(3), ItemsCommonProxy.rune.META_INF_ORB_BLUE), 0.0f);

		int i = rand.nextInt(4);

		for (int j = 0; j < i; j++){
			this.entityDropItem(new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_WATER), 0.0f);
		}

		i = rand.nextInt(10);

		if (i < 3){
			this.entityDropItem(ItemsCommonProxy.waterOrbsEnchanted.copy(), 0.0f);
		}
	}

	@Override
	protected String getHurtSound(){
		return "arsmagica2:guardian.water.hurt";
	}

	/** Its death has its own sounds. */
	@Override
	protected String getDeathSound(){
		return "arsmagica2:mob.waterguardian.death";
	}

	@Override
	protected String getLivingSound(){
		return "arsmagica2:mob.waterguardian.idle";
	}

	@Override
	public String getAttackSound(){
		return "arsmagica2:guardian.water.needle";
	}
}

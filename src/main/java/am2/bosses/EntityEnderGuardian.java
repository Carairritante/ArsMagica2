package am2.bosses;

import am2.AMCore;
import am2.api.math.AMVector3;
import am2.bosses.ai.EntityAIEnderMoves;
import am2.bosses.earth.EarthShow;
import am2.bosses.ender.EnderMoves;
import am2.bosses.ender.EnderRules;
import am2.bosses.ender.EnderShow;
import am2.bosses.magic.BossArena;
import am2.bosses.magic.IArenaBoss;
import am2.bosses.magic.SpellElement;
import am2.buffs.BuffList;
import am2.damage.DamageSources;
import am2.items.ItemsCommonProxy;
import am2.network.AMNetHandler;
import am2.playerextensions.ExtendedProperties;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import thehippomaster.AnimationAPI.IAnimatedEntity;

import static am2.playerextensions.ExtendedProperties.UPD_CURRENT_MANA_FATIGUE;

/**
 * The Ender Guardian, once Magnus Severinus. He fights as he always did: he steps through shadows to the back of whoever
 * he hunts, beats his wings, throws the void, roars, hides in his wings and rushes, and he remembers what struck him
 * last, so the same blow twice in a row does nothing to him. The moves are in EnderMoves, their times in EnderRules; how
 * he looks is drawn by am2.client.guardian.
 */
public class EntityEnderGuardian extends AM2Boss implements IArenaBoss, IAnimatedEntity{
	/** Data watcher. MEMORY is SpellElement id + 1 (0: nothing) and, from bit 8 on, how often it was swallowed. */
	private static final int ATTACK_TARGET = 20, STAGE = 21, MEMORY = 22, ARENA = 23;
	private static final byte STAGE_RISING = 0, STAGE_WHOLE = 1, STAGE_ENRAGED = 2, STAGE_UNBOUND = 3;

	private EnderMoves moves;
	private BossArena arena;
	private int wingFlapTime = 0;
	private int ticksSinceLastAttack = 0;
	private int dying;
	private String remembered = "";
	private int forgets;
	private AMVector3 spawn;
	private double driftX, driftZ;

	/** Client: where the body points, turned smoothly. */
	public float bodyYaw, prevBodyYaw;
	/** Client: the pose he was in when the move changed, kept by his renderer. */
	public Object look;

	public EntityEnderGuardian(World par1World){
		super(par1World);
		setSize(1.5F * (float)EnderRules.SIZE, 3.6F * (float)EnderRules.SIZE);
		this.ignoreFrustumCheck = true;
		this.currentAction = BossActions.RISING;
	}

	@Override
	protected void entityInit(){
		super.entityInit();
		this.dataWatcher.addObject(ATTACK_TARGET, -1);
		this.dataWatcher.addObject(STAGE, STAGE_RISING);
		this.dataWatcher.addObject(MEMORY, 0);
		this.arena = new BossArena(this, ARENA, EnderRules.ARENA);
	}

	@Override
	protected void initSpecificAI(){
		tasks.addTask(2, new EntityAIEnderMoves(this));
	}

	@Override
	protected void applyEntityAttributes(){
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(490D);
	}

	public EnderMoves getMoves(){
		if (moves == null) moves = new EnderMoves(this);
		return moves;
	}

	@Override
	public BossArena getArena(){
		return arena;
	}

	/** The place of his ritual stays as it was. */
	@Override
	protected boolean breaksBlocks(){
		return !arena.isOpen();
	}

	private byte stage(){
		return dataWatcher.getWatchableObjectByte(STAGE);
	}

	/** Second phase: below half of his life. */
	public boolean isEnraged(){
		return stage() >= STAGE_ENRAGED;
	}

	/** Third phase: his last quarter. He is larger, and has four wings. */
	public boolean isUnbound(){
		return stage() == STAGE_UNBOUND;
	}

	public int getDyingTicks(){
		return dying;
	}

	/** Nothing hurts him while he appears or changes. */
	private boolean untouchable(){
		return currentAction == BossActions.RISING || currentAction == BossActions.ENRAGING;
	}

	/** How much larger than his model he is now. */
	public double size(){
		return isUnbound() ? EnderRules.SIZE_LAST : EnderRules.SIZE;
	}

	/** What can be hit of him: his own box is as thin as a player's. */
	public AxisAlignedBB body(){
		return parts[0].boundingBox;
	}

	private void sound(String name, float volume, float pitch){
		worldObj.playSoundAtEntity(this, "arsmagica2:guardian.ender." + name, volume, pitch);
	}

	// ---------------------------------------------------------------- what he remembers

	/** What struck him last, NONE for a blade; null when he remembers nothing. */
	public SpellElement getRemembered(){
		int id = dataWatcher.getWatchableObjectInt(MEMORY) & 255;
		return id == 0 ? null : SpellElement.byId(id - 1);
	}

	/** How often he swallowed it. */
	public int getSwallowed(){
		return dataWatcher.getWatchableObjectInt(MEMORY) >> 8;
	}

	private void remember(SpellElement element, int swallowed){
		dataWatcher.updateObject(MEMORY, element == null ? 0 : element.ordinal() + 1 | swallowed << 8);
		if (element == null) remembered = "";
		else EarthShow.send(this, EnderShow.MEMORY, posX, posY, posZ, element.ordinal(), swallowed);
	}

	/** Defences down: struck harder, more often, and with anything. */
	public void stagger(){
		setCurrentAction(BossActions.STAGGERED);
		remember(null, 0);
		EarthShow.send(this, EnderShow.STAGGER, posX, posY, posZ);
		worldObj.playSoundAtEntity(this, getHurtSound(), 4.0F, 0.6F);
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount){
		Entity by = source.getSourceOfDamage();
		if (by instanceof EntityEnderman){
			if (worldObj.isRemote) return false;
			by.attackEntityFrom(DamageSources.wtfBoom, 5000);
			this.heal(10);
			return false;
		}
		if (by == this || by instanceof EntityEnderGuardian) return false;
		if (source.getDamageType().equals("outOfWorld") && by == null){
			fellOut();
			return false;
		}
		SpellElement element = SpellElement.of(source);
		boolean absolute = source.canHarmInCreative() || by instanceof EntityPlayer && ((EntityPlayer)by).capabilities.isCreativeMode && element == SpellElement.NONE;
		if (untouchable() && !absolute) return false;
		if (worldObj.isRemote || absolute || getHealth() <= 0) return super.attackEntityFrom(source, amount);
		if (EnderRules.away(currentAction, ticksInCurrentAction, isEnraged())) return false;
		if (by == null && source.getEntity() == null) return super.attackEntityFrom(source, amount);
		if (!arena.holds(source.getEntity() == null ? by : source.getEntity())) return false;
		if (hurtResistantTime > maxHurtResistantTime / 2.0F) return false;
		ticksSinceLastAttack = 0;
		if (currentAction == BossActions.STAGGERED) return super.attackEntityFrom(source, amount);
		if (EnderMoves.wrapped(this) && element != SpellElement.NONE){
			hurtResistantTime = 40;
			getMoves().returned(source.getEntity() instanceof EntityLivingBase ? (EntityLivingBase)source.getEntity() : null);
			return false;
		}
		if (EnderRules.parry(currentAction, ticksInCurrentAction)){
			stagger();
			return super.attackEntityFrom(source, amount);
		}
		// a blow of the same kind as the last one does nothing, and in the end it feeds him
		String kind = element == SpellElement.NONE ? source.getDamageType() : element.name();
		if (kind.equals(remembered)){
			int swallowed = Math.min(99, getSwallowed() + 1);
			hurtResistantTime = 40;
			remember(element, swallowed);
			if (swallowed >= EnderRules.FEEDS) heal(Math.min(7.0F, amount) / 4);
			sound("pearl", 2.0F, 0.55F);
			return false;
		}
		if (EnderMoves.wrapped(this)) amount = Math.min(7.0F, amount) / 2;
		boolean hurt = super.attackEntityFrom(source, amount);
		if (!hurt || getHealth() <= 0) return hurt;
		remembered = kind;
		forgets = EnderRules.REMEMBERS;
		remember(element, 0);
		if (element != SpellElement.NONE) getMoves().struckBySpell();
		return true;
	}

	/** Out of the world he only comes back. */
	private void fellOut(){
		if (worldObj.isRemote) return;
		if (arena.isOpen()) setPositionAndUpdate(arena.x(), arena.y() + 0.1D, arena.z());
		else if (spawn != null) setPositionAndUpdate(spawn.x, spawn.y, spawn.z);
		else{
			setDead();
			return;
		}
		motionY = 0;
		if (getHealth() <= 0) return;
		if (!untouchable()) setCurrentAction(BossActions.IDLE);
		AMCore.proxy.addDeferredTargetSet(this, null);
	}

	/** One of his own came back to him. He did not remember that. */
	public void struckByHisOwn(EntityLivingBase by, float damage){
		if (by == null || untouchable() || getHealth() <= 0 || EnderRules.away(currentAction, ticksInCurrentAction, isEnraged())) return;
		ticksSinceLastAttack = 0;
		hurtResistantTime = 0;
		remembered = "";
		super.attackEntityFrom(DamageSources.causeEntityPhysicalDamage(by), 0.01F);
		if (getHealth() > 0) setHealth(Math.max(1.0F, getHealth() - damage));
		worldObj.playSoundAtEntity(this, getHurtSound(), 2.5F, 0.9F);
	}

	@Override
	protected float modifyDamageAmount(DamageSource source, float damageAmt){
		if (source.isMagicDamage()) damageAmt *= 2f;
		return currentAction == BossActions.STAGGERED ? damageAmt * EnderRules.OPEN : damageAmt;
	}

	// ---------------------------------------------------------------- living

	/** Server: the move is over. */
	public void finish(){
		if (stage() == STAGE_RISING) dataWatcher.updateObject(STAGE, STAGE_WHOLE);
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

	/** Glides this way until told otherwise. */
	public void drift(double x, double z){
		driftX = x;
		driftZ = z;
	}

	@Override
	protected boolean isMovementBlocked(){
		return super.isMovementBlocked() || untouchable() || currentAction == BossActions.STAGGERED;
	}

	@Override
	public void knockBack(Entity by, float amount, double x, double z){
		if (currentAction == BossActions.IDLE) super.knockBack(by, amount, x, z);
	}

	@Override
	public void setCurrentAction(BossActions action){
		super.setCurrentAction(action);
		if (action == BossActions.LONG_CASTING) wingFlapTime = 0;
		if (!worldObj.isRemote) AMNetHandler.INSTANCE.sendActionUpdateToAllAround(this);
	}

	@Override
	public void onUpdate(){
		if (motionY < 0) motionY *= 0.8D;
		if (!worldObj.isRemote && currentAction == BossActions.IDLE && (driftX != 0 || driftZ != 0)){
			motionX += (driftX - motionX) * 0.4D;
			motionZ += (driftZ - motionZ) * 0.4D;
		}
		super.onUpdate();
		if (spawn == null) spawn = new AMVector3(this);
		if (isUnbound()){
			parts[0].width = 1.5F * (float)EnderRules.SIZE_LAST;
			parts[0].height = 3.6F * (float)EnderRules.SIZE_LAST;
		}
		wingFlapTime++;
		ticksSinceLastAttack++;
		if (worldObj.isRemote){
			// whoever comes near later was not told what he is doing, but the watcher says that he is up
			if (currentAction == BossActions.RISING && stage() != STAGE_RISING) currentAction = BossActions.IDLE;
			if (getHealth() <= 0) dying++;
			prevBodyYaw = bodyYaw;
			float want = MathHelper.wrapAngleTo180_float(rotationYaw - bodyYaw);
			bodyYaw += ticksExisted < 3 ? want : MathHelper.clamp_float(want * 0.5F, -30.0F, 30.0F);
			return;
		}
		if (isDead || getHealth() <= 0) return;
		int guard = maxHurtResistantTime / 2 + (currentAction == BossActions.STAGGERED ? EnderRules.PAUSE_OPEN : EnderRules.PAUSE);
		if (hurtResistantTime > guard) hurtResistantTime = guard;
		if (!remembered.isEmpty() && --forgets <= 0) remember(null, 0);
		boolean half = stage() == STAGE_WHOLE && getHealth() <= getMaxHealth() / 2.0F, last = stage() == STAGE_ENRAGED && getHealth() <= getMaxHealth() * EnderRules.LAST_PHASE;
		if ((half || last) && !untouchable() && !EnderRules.away(currentAction, ticksInCurrentAction, last)){
			getMoves().clear();
			dataWatcher.updateObject(STAGE, half ? STAGE_ENRAGED : STAGE_UNBOUND);
			getMoves().begin(BossActions.ENRAGING, getAttackTarget());
		}
		if (currentAction != BossActions.IDLE) motionX = motionZ = 0;
		else if (ticksExisted % 34 == 0) worldObj.playSoundAtEntity(this, "arsmagica2:mob.enderguardian.flap", getSoundVolume(), 1.0f);
		arena.tick();
		getMoves().tick();
	}

	public int getTicksSinceLastAttack(){
		return ticksSinceLastAttack;
	}

	@Override
	public void setAttackTarget(EntityLivingBase par1EntityLivingBase){
		super.setAttackTarget(par1EntityLivingBase);
		if (!worldObj.isRemote) this.dataWatcher.updateObject(ATTACK_TARGET, par1EntityLivingBase == null ? -1 : par1EntityLivingBase.getEntityId());
	}

	@Override
	public EntityLivingBase getAttackTarget(){
		if (!worldObj.isRemote) return super.getAttackTarget();
		Entity e = worldObj.getEntityByID(this.dataWatcher.getWatchableObjectInt(ATTACK_TARGET));
		return e instanceof EntityLivingBase ? (EntityLivingBase)e : null;
	}

	@Override
	public boolean isPotionActive(int id){
		return id == BuffList.spellReflect.id && EnderMoves.wrapped(this) || super.isPotionActive(id);
	}

	@Override
	public boolean isPotionActive(Potion potion){
		return potion == BuffList.spellReflect && EnderMoves.wrapped(this) || super.isPotionActive(potion);
	}

	@Override
	protected void fall(float par1){
	}

	@Override
	public float getEyeHeight(){
		return 4.0f;
	}

	@Override
	public int getTotalArmorValue(){
		return 16;
	}

	@Override
	public boolean isInRangeToRenderDist(double distanceSq){
		return distanceSq < 16384.0D;
	}

	// ---------------------------------------------------------------- dying

	@Override
	public void onDeath(DamageSource src){
		super.onDeath(src);
		if (worldObj.isRemote || !(src.getEntity() instanceof EntityPlayer)) return;
		EntityPlayer p = (EntityPlayer)src.getEntity();
		ExtendedProperties.For(p).guardian10 = true;
		ExtendedProperties.For(p).setUpdateFlag(UPD_CURRENT_MANA_FATIGUE);
	}

	/** He takes his time to die: his wings break, the void shows through the cracks, and it takes him back. */
	@Override
	protected void onDeathUpdate(){
		motionX = motionZ = 0;
		if (worldObj.isRemote) return;
		dying++;
		if (dying == 1){
			getMoves().clear();
			setCurrentAction(BossActions.IDLE);
			remember(null, 0);
			EarthShow.send(this, EnderShow.DEATH, posX, posY, posZ);
			worldObj.playSoundAtEntity(this, "arsmagica2:mob.enderguardian.roar", 5.0F, 0.55F);
		}
		if (dying == 24 || dying == 44 || dying == 62) sound("shatter", 4.0F, 0.7F + dying * 0.005F);
		if (dying == 72) sound("hole", 5.0F, 0.8F);
		if (dying == EnderRules.DIE_BURST) sound("blast", 6.0F, 0.8F);
		if (dying >= EnderRules.DIE_END){
			deathTime = 19;
			super.onDeathUpdate();
		}
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound compound){
		super.writeEntityToNBT(compound);
		compound.setByte("EnderStage", stage());
		arena.write(compound);
	}

	/** One saved before this, or put in the world by a command, is already up. */
	@Override
	public void readEntityFromNBT(NBTTagCompound compound){
		super.readEntityFromNBT(compound);
		byte stage = compound.hasKey("EnderStage") ? compound.getByte("EnderStage") : STAGE_WHOLE;
		dataWatcher.updateObject(STAGE, stage);
		arena.read(compound);
		currentAction = stage == STAGE_RISING ? BossActions.RISING : BossActions.IDLE;
	}

	@Override
	protected void dropFewItems(boolean par1, int par2){
		if (par1)
			this.entityDropItem(new ItemStack(ItemsCommonProxy.rune, 1, ItemsCommonProxy.rune.META_INF_ORB_RED), 0.0f);

		int i = rand.nextInt(4);

		for (int j = 0; j < i; j++){
			this.entityDropItem(new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_ENDER), 0.0f);
		}

		i = rand.nextInt(10);

		if (i < 3 && par1){
			this.entityDropItem(ItemsCommonProxy.enderBootsEnchanted.copy(), 0.0f);
		}
	}

	/** How far his voice reaches, 16 blocks for each 1: with the usual 1 it was almost gone at the edge of the arena. */
	@Override
	protected float getSoundVolume(){
		return 4.0F;
	}

	@Override
	protected String getHurtSound(){
		return "arsmagica2:mob.enderguardian.hit";
	}

	@Override
	protected String getDeathSound(){
		return "arsmagica2:mob.enderguardian.death";
	}

	@Override
	protected String getLivingSound(){
		return "arsmagica2:mob.enderguardian.idle";
	}

	@Override
	public String getAttackSound(){
		return "arsmagica2:mob.enderguardian.attack";
	}

	// ---------------------------------------------------------------- the old model, still worn by the Box of Illusions

	public int getWingFlapTime(){
		return wingFlapTime;
	}

	public float getWingFlapSpeed(){
		switch (this.currentAction){
		case CASTING:
			return 0.5f;
		case STRIKE:
			return 0.4f;
		case CHARGE:
			return ticksInCurrentAction < 15 ? 0.25f : 0.75f;
		default:
			return 0.25f;
		}
	}

	public boolean shouldFlapWings(){
		return currentAction != BossActions.LONG_CASTING && currentAction != BossActions.SHIELD_BASH;
	}

	@Override
	public void setAnimID(int id){
		setCurrentAction(BossActions.values()[id]);
	}

	@Override
	public void setAnimTick(int tick){
		this.ticksInCurrentAction = tick;
	}

	@Override
	public int getAnimID(){
		return currentAction.ordinal();
	}

	@Override
	public int getAnimTick(){
		return ticksInCurrentAction;
	}
}

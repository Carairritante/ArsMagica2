package am2.bosses;

import am2.bosses.ai.EntityAIDispel;
import am2.bosses.ai.EntityAINatureMoves;
import am2.bosses.earth.EarthShow;
import am2.bosses.magic.BossArena;
import am2.bosses.magic.IArenaBoss;
import am2.bosses.magic.SpellElement;
import am2.bosses.nature.NatureMoves;
import am2.bosses.nature.NatureRules;
import am2.bosses.nature.NatureShow;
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
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import static am2.playerextensions.ExtendedProperties.UPD_CURRENT_MANA_FATIGUE;

/**
 * The Nature Guardian: the reaper that comes for whoever cuts down the dryads. A scythe that he sweeps, throws and
 * spins with, and a shield that covers him from the front: it is burned down, or gone around. At half of his life
 * autumn comes, and he sows a garden that heals him; the last third is winter, when he takes the whole field. The moves are in NatureMoves; how he looks is drawn by
 * am2.client.guardian.
 */
public class EntityNatureGuardian extends AM2Boss implements IArenaBoss{
	/** Data watcher: see the values below. SHIELD is what is left of it, FLAGS what he has not now. */
	private static final int STAGE = 20, SHIELD = 21, FLAGS = 22, ARENA = 23;
	private static final byte STAGE_RISING = 0, STAGE_WHOLE = 1, STAGE_ENRAGED = 2, STAGE_WINTER = 3;
	private static final byte NO_SCYTHE = 1, HIDDEN = 2;

	private NatureMoves moves;
	private BossArena arena;
	private int dying, shieldWait;

	/** The thrown scythe of the players sets this on whoever threw it. */
	public boolean hasSickle = true;
	/** Only for the old boxes, that ModelPlantGuardian still draws for whoever asks for them. */
	public float tendrilRotation, spinRotation, last_rotation_x_main, last_rotation_x_shield, last_rotation_y_main, last_rotation_y_shield, last_rotation_z_main, last_rotation_z_shield;
	/** Client: where the body points, turned smoothly. */
	public float bodyYaw, prevBodyYaw;
	/** Client: the pose he was in when the move changed, kept by his renderer. */
	public Object look;

	public EntityNatureGuardian(World par1World){
		super(par1World);
		this.setSize(1.65f, 4.75f);
		this.ignoreFrustumCheck = true;
		this.currentAction = BossActions.RISING;
	}

	@Override
	protected void entityInit(){
		super.entityInit();
		this.dataWatcher.addObject(STAGE, STAGE_RISING);
		this.dataWatcher.addObject(SHIELD, NatureRules.SHIELD_FULL);
		this.dataWatcher.addObject(FLAGS, (byte)0);
		this.arena = new BossArena(this, ARENA);
	}

	@Override
	protected void initSpecificAI(){
		this.tasks.addTask(1, new EntityAIDispel(this));
		this.tasks.addTask(2, new EntityAINatureMoves(this));
	}

	@Override
	protected void applyEntityAttributes(){
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(500D);
	}

	public NatureMoves getMoves(){
		if (moves == null) moves = new NatureMoves(this);
		return moves;
	}

	@Override
	public BossArena getArena(){
		return arena;
	}

	/** The place where the dryads fell stays as it was. */
	@Override
	protected boolean breaksBlocks(){
		return !arena.isOpen() && !isHidden();
	}

	private byte stage(){
		return dataWatcher.getWatchableObjectByte(STAGE);
	}

	/** Below half of his life: autumn, and winter after it. */
	public boolean isEnraged(){
		return stage() >= STAGE_ENRAGED;
	}

	/** Third phase: the last third of his life. */
	public boolean isWinter(){
		return stage() == STAGE_WINTER;
	}

	public int getDyingTicks(){
		return dying;
	}

	/** Nothing hurts him while he appears, changes, or is under the ground. */
	private boolean untouchable(){
		return currentAction == BossActions.RISING || currentAction == BossActions.ENRAGING || isHidden();
	}

	private boolean flag(int which){
		return (dataWatcher.getWatchableObjectByte(FLAGS) & which) != 0;
	}

	private void flag(int which, boolean on){
		int now = dataWatcher.getWatchableObjectByte(FLAGS);
		dataWatcher.updateObject(FLAGS, (byte)(on ? now | which : now & ~which));
	}

	/** Whether the scythe is in his hand. */
	public boolean hasScythe(){
		return !flag(NO_SCYTHE);
	}

	public void arm(boolean scythe){
		flag(NO_SCYTHE, !scythe);
	}

	/** Whether he is under the ground. */
	public boolean isHidden(){
		return flag(HIDDEN);
	}

	public void hide(boolean under){
		flag(HIDDEN, under);
	}

	// ---------------------------------------------------------------- the shield

	public int shieldLeft(){
		return dataWatcher.getWatchableObjectInt(SHIELD);
	}

	public void growShield(){
		if (shieldLeft() < NatureRules.SHIELD_FULL){
			NatureShow.send(this, NatureShow.SHIELD_GROWN, posX, posY, posZ);
			sound("grow", 2.5F, 1.0F);
		}
		dataWatcher.updateObject(SHIELD, NatureRules.SHIELD_FULL);
	}

	/** Something struck the shield. When nothing is left of it he staggers. */
	public void wearShield(int by, boolean fire){
		if (shieldLeft() <= 0) return;
		int left = Math.max(0, shieldLeft() - by);
		dataWatcher.updateObject(SHIELD, left);
		NatureShow.send(this, NatureShow.SHIELD, posX, posY, posZ, left, fire ? 1 : 0);
		if (left > 0) return;
		sound("shatter", 4.0F, 1.0F);
		shieldWait = NatureRules.SHIELD_AGAIN;
		stagger();
	}

	/** Whether the shield is between him and whoever strikes. He does not hold it up while he spins, reaps or reels. */
	private boolean covered(Entity by){
		if (shieldLeft() <= 0 || by == null || currentAction == BossActions.STAGGERED || currentAction == BossActions.SPINNING || currentAction == BossActions.JUDGEMENT || currentAction == BossActions.ROCK_RAIN || currentAction == BossActions.RUNE_CUT) return false;
		return NatureRules.covers(rotationYaw, by.posX - posX, by.posZ - posZ);
	}

	public void stagger(){
		if (currentAction == BossActions.STAGGERED || untouchable() || getHealth() <= 0) return;
		getMoves().stop();
		setCurrentAction(BossActions.STAGGERED);
		sound("stagger", 3.0F, 1.0F);
	}

	private void sound(String name, float volume, float pitch){
		worldObj.playSoundAtEntity(this, "arsmagica2:guardian.nature." + name, volume, pitch);
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount){
		Entity by = source.getSourceOfDamage(), who = source.getEntity() == null ? by : source.getEntity();
		SpellElement element = SpellElement.of(source);
		boolean absolute = source.canHarmInCreative() || by instanceof EntityPlayer && ((EntityPlayer)by).capabilities.isCreativeMode && element == SpellElement.NONE;
		if (who == this) return false;
		if (untouchable() && !absolute) return false;
		if (worldObj.isRemote || absolute || getHealth() <= 0 || who == null) return super.attackEntityFrom(source, amount);
		if (!arena.holds(who)) return false;
		if (hurtResistantTime > maxHurtResistantTime / 2.0F) return false;
		amount = Math.min(7.0F, amount);
		if (element == SpellElement.WATER){
			// a plant drinks
			heal(4.0F);
			if (shieldLeft() > 0) dataWatcher.updateObject(SHIELD, Math.min(NatureRules.SHIELD_FULL, shieldLeft() + 2));
			hurtResistantTime = 30;
			NatureShow.send(this, NatureShow.DRANK, posX, posY, posZ);
			sound("grow", 2.5F, 1.4F);
			return false;
		}
		boolean covered = covered(who);
		if (covered) amount *= element == SpellElement.NONE ? NatureRules.SHIELD_BLADE : NatureRules.SHIELD_SPELL;
		boolean hurt = super.attackEntityFrom(source, amount);
		if (!hurt || getHealth() <= 0) return hurt;
		if (covered){
			wearShield(NatureRules.wear(element), element == SpellElement.FIRE);
			sound("block", 2.0F, 0.9F + 0.3F * rand.nextFloat());
		}
		if (element != SpellElement.NONE) getMoves().struckBySpell(element);
		return hurt;
	}

	/** His own scythe came back. */
	public void struckByHisOwn(EntityLivingBase by){
		arm(false);
		if (untouchable() || getHealth() <= 0) return;
		NatureShow.send(this, NatureShow.BASH, posX, posY + 2.6D, posZ);
		sound("shatter", 3.0F, 1.2F);
		hurtResistantTime = 0;
		// one that counts for nothing, so that it is known who did it, and what it really takes
		super.attackEntityFrom(DamageSources.causeEntityMagicDamage(by), 0.01F);
		if (getHealth() <= 0) return;
		setHealth(Math.max(1.0F, getHealth() - 24.0F));
		stagger();
	}

	/** Fire twice, frost half as much again: AM2Boss cut the blow at 7 before this. */
	@Override
	protected float modifyDamageAmount(DamageSource source, float damageAmt){
		return damageAmt * NatureRules.force(SpellElement.of(source)) * (currentAction == BossActions.STAGGERED ? NatureRules.OPEN : 1.0F);
	}

	// ---------------------------------------------------------------- living

	/** Server: the move is over. */
	public void finish(){
		if (stage() == STAGE_RISING) dataWatcher.updateObject(STAGE, STAGE_WHOLE);
		hide(false);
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

	@Override
	protected boolean isMovementBlocked(){
		return super.isMovementBlocked() || currentAction != BossActions.IDLE && currentAction != BossActions.CASTING;
	}

	/** Roots hold him: only when he has nothing in hand does he give way. */
	@Override
	public void knockBack(Entity by, float amount, double x, double z){
		if (currentAction == BossActions.IDLE && shieldLeft() <= 0) super.knockBack(by, amount, x, z);
	}

	@Override
	public void setCurrentAction(BossActions action){
		super.setCurrentAction(action);
		if (!worldObj.isRemote) AMNetHandler.INSTANCE.sendActionUpdateToAllAround(this);
	}

	@Override
	public boolean isActionValid(BossActions action){
		return hasScythe() || action != BossActions.STRIKE && action != BossActions.SPINNING && action != BossActions.THROWING_SICKLE;
	}

	@Override
	public void onUpdate(){
		super.onUpdate();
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
		int guard = maxHurtResistantTime / 2 + (currentAction == BossActions.STAGGERED ? NatureRules.PAUSE_OPEN : NatureRules.PAUSE);
		if (hurtResistantTime > guard) hurtResistantTime = guard;
		if (stage() == STAGE_WHOLE && getHealth() <= getMaxHealth() / 2.0F && currentAction != BossActions.VEIL){
			if (currentAction != BossActions.IDLE) getMoves().stop();
			dataWatcher.updateObject(STAGE, STAGE_ENRAGED);
			getMoves().begin(BossActions.ENRAGING, getAttackTarget());
		}else if (stage() == STAGE_ENRAGED && getHealth() <= getMaxHealth() * NatureRules.WINTER && currentAction != BossActions.VEIL && currentAction != BossActions.ENRAGING){
			if (currentAction != BossActions.IDLE) getMoves().stop();
			dataWatcher.updateObject(STAGE, STAGE_WINTER);
			getMoves().begin(BossActions.ENRAGING, getAttackTarget());
		}
		// what carries him in a move is his own
		if (currentAction == BossActions.RISING || currentAction == BossActions.ENRAGING || currentAction == BossActions.STAGGERED || currentAction == BossActions.ROCK_RAIN || currentAction == BossActions.RUNE_CUT) motionX = motionZ = 0;
		if (shieldLeft() <= 0 && currentAction != BossActions.STAGGERED && --shieldWait <= 0) growShield();
		arena.tick();
		getMoves().tick();
	}

	@Override
	protected void fall(float par1){
	}

	@Override
	public boolean handleWaterMovement(){
		return isHidden() ? false : super.handleWaterMovement();
	}

	// ---------------------------------------------------------------- dying

	@Override
	public void onDeath(DamageSource src){
		super.onDeath(src);
		if (worldObj.isRemote || !(src.getEntity() instanceof EntityPlayer)) return;
		EntityPlayer p = (EntityPlayer)src.getEntity();
		ExtendedProperties.For(p).guardian6 = true;
		ExtendedProperties.For(p).setUpdateFlag(UPD_CURRENT_MANA_FATIGUE);
	}

	/** Winter takes him slowly: the leaves fall, the wood goes pale, and at the end it is spring again without him. */
	@Override
	protected void onDeathUpdate(){
		motionX = motionZ = 0;
		if (worldObj.isRemote) return;
		dying++;
		if (dying == 1){
			getMoves().stop();
			getMoves().clear();
			setCurrentAction(BossActions.IDLE);
			NatureShow.send(this, NatureShow.DEATH, posX, EarthShow.ground(worldObj, posX, posY, posZ, 3, 6), posZ);
			sound("dying", 5.0F, 1.0F);
		}
		if (dying == NatureRules.DIE_BURST) sound("free", 5.0F, 0.8F);
		if (dying >= NatureRules.DIE_END){
			deathTime = 19;
			super.onDeathUpdate();
		}
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound compound){
		super.writeEntityToNBT(compound);
		compound.setByte("NatureStage", stage());
		compound.setInteger("NatureShield", shieldLeft());
		arena.write(compound);
	}

	/** One saved before this, or put in the world by a command, is already up. */
	@Override
	public void readEntityFromNBT(NBTTagCompound compound){
		super.readEntityFromNBT(compound);
		byte stage = compound.hasKey("NatureStage") ? compound.getByte("NatureStage") : STAGE_WHOLE;
		dataWatcher.updateObject(STAGE, stage);
		if (compound.hasKey("NatureShield")) dataWatcher.updateObject(SHIELD, compound.getInteger("NatureShield"));
		arena.read(compound);
		currentAction = stage == STAGE_RISING ? BossActions.RISING : BossActions.IDLE;
	}

	@Override
	public boolean isInRangeToRenderDist(double distanceSq){
		return distanceSq < 16384.0D;
	}

	@Override
	public int getTotalArmorValue(){
		// reeling, nothing covers him
		return currentAction == BossActions.STAGGERED ? 0 : 20;
	}

	@Override
	public ItemStack getHeldItem(){
		return null;
	}

	@Override
	public void setCurrentItemOrArmor(int i, ItemStack itemstack){
	}

	@Override
	public ItemStack[] getLastActiveItems(){
		return new ItemStack[0];
	}

	@Override
	protected void dropFewItems(boolean par1, int par2){
		if (par1)
			this.entityDropItem(new ItemStack(ItemsCommonProxy.rune, 1, ItemsCommonProxy.rune.META_INF_ORB_RED), 0.0f);

		int i = rand.nextInt(4);

		for (int j = 0; j < i; j++){
			this.entityDropItem(new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_NATURE), 0.0f);
		}

		i = rand.nextInt(10);

		if (i < 3 && par1){
			this.entityDropItem(ItemsCommonProxy.natureScytheEnchanted.copy(), 0.0f);
		}
	}

	@Override
	protected String getHurtSound(){
		return "arsmagica2:mob.natureguardian.hit";
	}

	@Override
	protected String getDeathSound(){
		return "arsmagica2:mob.natureguardian.death";
	}

	@Override
	protected String getLivingSound(){
		return "arsmagica2:mob.natureguardian.idle";
	}

	@Override
	public String getAttackSound(){
		return "arsmagica2:mob.natureguardian.attack";
	}
}

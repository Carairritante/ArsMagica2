package am2.bosses;

import am2.bosses.ai.EntityAIDispel;
import am2.bosses.ai.EntityAILightningMoves;
import am2.bosses.earth.EarthShow;
import am2.bosses.lightning.LightningMoves;
import am2.bosses.lightning.LightningRules;
import am2.bosses.lightning.LightningShow;
import am2.bosses.magic.BossArena;
import am2.bosses.magic.IArenaBoss;
import am2.bosses.magic.SpellElement;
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
 * The Lightning Guardian: a body of lightning in old armour, with six thunder drums at his back that hold the storm.
 * Lit drums make him strong and hard to hurt; lightning lights them, its opposites put them out, and with none he is
 * short-circuited. The moves are in LightningMoves; how he looks is drawn by am2.client.guardian.
 */
public class EntityLightningGuardian extends AM2Boss implements IArenaBoss{
	/** Data watcher: see the values below. */
	private static final int STAGE = 20, CHARGE = 21, ARENA = 22;
	private static final byte STAGE_RISING = 0, STAGE_WHOLE = 1, STAGE_ENRAGED = 2;

	private LightningMoves moves;
	private BossArena arena;
	private int dying, storm;
	private double driftX, driftZ;

	/** Client: where the body points, turned smoothly. */
	public float bodyYaw, prevBodyYaw;
	/** Client: the pose he was in when the move changed, kept by his renderer. */
	public Object look;

	public EntityLightningGuardian(World par1World){
		super(par1World);
		this.setSize(1.9f, 3.9f);
		this.ignoreFrustumCheck = true;
		this.currentAction = BossActions.RISING;
	}

	@Override
	protected void entityInit(){
		super.entityInit();
		this.dataWatcher.addObject(STAGE, STAGE_RISING);
		this.dataWatcher.addObject(CHARGE, LightningRules.FULL);
		this.arena = new BossArena(this, ARENA);
	}

	@Override
	public float getEyeHeight(){
		return 2.6f;
	}

	@Override
	protected void initSpecificAI(){
		this.tasks.addTask(1, new EntityAIDispel(this));
		this.tasks.addTask(2, new EntityAILightningMoves(this));
	}

	@Override
	protected void applyEntityAttributes(){
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(290D);
	}

	public LightningMoves getMoves(){
		if (moves == null) moves = new LightningMoves(this);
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
		return stage() == STAGE_ENRAGED;
	}

	public int getDyingTicks(){
		return dying;
	}

	/** Nothing hurts him while he appears or changes. */
	private boolean untouchable(){
		return currentAction == BossActions.RISING || currentAction == BossActions.ENRAGING;
	}

	/** Where a lance leaves him: the hand he throws with. */
	public double[] hand(){
		double yaw = Math.toRadians(rotationYaw), fx = -Math.sin(yaw), fz = Math.cos(yaw);
		return new double[]{posX + fx * 1.3D - fz * 0.7D, posY + 3.0D, posZ + fz * 1.3D + fx * 0.7D};
	}

	public void sound(String name, float volume, float pitch){
		worldObj.playSoundAtEntity(this, "arsmagica2:guardian.lightning." + name, volume, pitch);
	}

	// ---------------------------------------------------------------- the drums

	/** Lit marks of his drums, two on each. */
	public int getCharge(){
		return dataWatcher.getWatchableObjectInt(CHARGE);
	}

	public void charge(int marks){
		dataWatcher.updateObject(CHARGE, Math.max(0, Math.min(LightningRules.FULL, marks)));
	}

	/** Puts marks out, or lights them when it is less than nothing. With none left he is short-circuited. */
	public void drain(int marks){
		if (untouchable() || currentAction == BossActions.STAGGERED || getHealth() <= 0) return;
		int before = getCharge();
		charge(before - marks);
		if (getCharge() == before) return;
		LightningShow.send(this, LightningShow.DRUMS, posX, posY, posZ, getCharge(), before);
		sound("drum", 2.0F, marks > 0 ? 0.6F : 1.3F);
		if (getCharge() == 0) stagger();
	}

	/** The storm in him goes out: struck harder, and more often, until the sky lights him again. */
	public void stagger(){
		if (currentAction == BossActions.STAGGERED) return;
		getMoves().clear();
		charge(0);
		setCurrentAction(BossActions.STAGGERED);
		LightningShow.send(this, LightningShow.SHORT, posX, posY, posZ);
		sound("short", 5.0F, 1.0F);
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount){
		Entity by = source.getSourceOfDamage();
		SpellElement element = SpellElement.of(source);
		boolean absolute = source.canHarmInCreative() || by instanceof EntityPlayer && ((EntityPlayer)by).capabilities.isCreativeMode && element == SpellElement.NONE;
		if (by == this) return false;
		if (untouchable() && !absolute) return false;
		if (worldObj.isRemote || absolute || getHealth() <= 0 || by == null && source.getEntity() == null) return super.attackEntityFrom(source, amount);
		if (!arena.holds(source.getEntity() == null ? by : source.getEntity())) return false;
		if (hurtResistantTime > maxHurtResistantTime / 2.0F) return false;
		if (element == SpellElement.LIGHTNING){
			// what he is made of: it heals him and lights his drums
			super.attackEntityFrom(source, amount);
			hurtResistantTime = maxHurtResistantTime;
			drain(LightningRules.drains(element));
			return false;
		}
		if (element == SpellElement.NONE && source.getEntity() == null) return super.attackEntityFrom(source, amount);
		boolean open = currentAction == BossActions.STAGGERED;
		boolean hurt = super.attackEntityFrom(source, amount);
		if (!hurt || getHealth() <= 0 || open) return hurt;
		if (element != SpellElement.NONE && getMoves().struckBySpell(LightningRules.drains(element) > 2, element == SpellElement.WATER || element == SpellElement.FROST)) stagger();
		else drain(LightningRules.drains(element));
		return hurt;
	}

	/** One of his own lances came back: it breaks more than it hurts. */
	public void struckByHisOwn(EntityLivingBase by, float damage){
		if (by == null || untouchable()) return;
		hurtResistantTime = 0;
		attackEntityFrom(DamageSources.causeEntityPhysicalDamage(by), 0.01F);
		if (getHealth() <= 0) return;
		setHealth(Math.max(1.0F, getHealth() - damage));
		drain(4);
	}

	@Override
	protected float modifyDamageAmount(DamageSource source, float damageAmt){
		if (SpellElement.of(source) == SpellElement.LIGHTNING || source.damageType.equals("am2.lightning")) return -damageAmt;
		if (source.isMagicDamage() || source.damageType.equals("magic"))
			damageAmt *= 2;
		if (source.damageType.equals("drown"))
			damageAmt *= 4;
		return damageAmt * (currentAction == BossActions.STAGGERED ? LightningRules.OPEN : LightningRules.past(getCharge()));
	}

	// ---------------------------------------------------------------- living

	/** Server: the move is over. */
	public void finish(){
		if (stage() == STAGE_RISING) dataWatcher.updateObject(STAGE, STAGE_WHOLE);
		if (currentAction == BossActions.STAGGERED){
			// the sky lights him again
			charge(LightningRules.FULL);
			LightningShow.send(this, LightningShow.SKY, posX, posY, posZ, 1.4D);
			sound("bolt", 4.0F, 0.9F);
		}
		setCurrentAction(BossActions.IDLE);
	}

	/** Turns toward someone, at most this many degrees. */
	public void face(Entity e, float most){
		if (e == null) return;
		double dx = e.posX - posX, dz = e.posZ - posZ;
		if (dx * dx + dz * dz < 0.04D) return;
		float want = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
		rotationYaw += MathHelper.clamp_float(MathHelper.wrapAngleTo180_float(want - rotationYaw), -most, most);
		renderYawOffset = rotationYaw;
	}

	/** Floats this way until told otherwise. */
	public void drift(double x, double z){
		driftX = x;
		driftZ = z;
	}

	/** What can be hit of him: his own box is as thin as a player's. */
	public AxisAlignedBB body(){
		return parts[0].boundingBox;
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
		if (worldObj.isRemote){
			// whoever comes near later was not told what he is doing, but the watcher says that he is up
			if (currentAction == BossActions.RISING && stage() != STAGE_RISING) currentAction = BossActions.IDLE;
			if (getHealth() <= 0) dying++;
			prevBodyYaw = bodyYaw;
			float want = MathHelper.wrapAngleTo180_float(rotationYaw - bodyYaw);
			bodyYaw += ticksExisted < 3 ? want : MathHelper.clamp_float(want * 0.5F, -36.0F, 36.0F);
			return;
		}
		if (isDead || getHealth() <= 0) return;
		int guard = maxHurtResistantTime / 2 + (currentAction == BossActions.STAGGERED ? LightningRules.PAUSE_OPEN : LightningRules.PAUSE);
		if (hurtResistantTime > guard) hurtResistantTime = guard;
		if (stage() == STAGE_WHOLE && getHealth() <= getMaxHealth() / 2.0F){
			getMoves().clear();
			dataWatcher.updateObject(STAGE, STAGE_ENRAGED);
			getMoves().begin(BossActions.ENRAGING, getAttackTarget());
		}
		if (currentAction != BossActions.IDLE) motionX = motionZ = 0;
		if (currentAction == BossActions.STAGGERED) storm = 0;
		else if (getCharge() < LightningRules.FULL && ++storm >= LightningRules.RECHARGE){
			storm = 0;
			charge(getCharge() + 1);
		}
		arena.tick();
		getMoves().tick();
	}

	@Override
	protected void fall(float par1){
	}

	@Override
	public void setDead(){
		// nobody is left hanging in the air when he is taken out of the world
		if (!worldObj.isRemote && moves != null) moves.clear();
		super.setDead();
	}

	// ---------------------------------------------------------------- dying

	@Override
	public void onDeath(DamageSource src){
		if (!worldObj.isRemote) getMoves().clear();
		super.onDeath(src);
		if (src.getEntity() != null && src.getEntity() instanceof EntityPlayer) {
			EntityPlayer p = (EntityPlayer)src.getEntity();
			if (!worldObj.isRemote){
				ExtendedProperties.For(p).guardian7 = true;
				ExtendedProperties.For(p).setUpdateFlag(UPD_CURRENT_MANA_FATIGUE);
			}
		}
	}

	/** He takes his time to die: his drums burst one by one, and the last bolt goes back up. */
	@Override
	protected void onDeathUpdate(){
		motionX = motionZ = 0;
		if (worldObj.isRemote) return;
		dying++;
		if (dying == 1){
			setCurrentAction(BossActions.IDLE);
			charge(LightningRules.FULL);
			LightningShow.send(this, LightningShow.DEATH, posX, EarthShow.ground(worldObj, posX, posY, posZ, 3, 12), posZ);
			sound("dying", 5.0F, 1.0F);
		}
		int since = dying - LightningRules.DIE_FIRST;
		if (since >= 0 && since % LightningRules.DIE_EVERY == 0 && since / LightningRules.DIE_EVERY < LightningRules.DRUMS){
			charge(LightningRules.FULL - 2 - 2 * (since / LightningRules.DIE_EVERY));
			sound("short", 3.0F, 1.2F - 0.08F * since / LightningRules.DIE_EVERY);
		}
		if (dying == LightningRules.DIE_BURST) sound("spear", 6.0F, 0.9F);
		if (dying >= LightningRules.DIE_END){
			deathTime = 19;
			super.onDeathUpdate();
		}
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound compound){
		super.writeEntityToNBT(compound);
		compound.setByte("LightningStage", stage());
		compound.setInteger("LightningCharge", getCharge());
		arena.write(compound);
	}

	/** One saved before this, or put in the world by a command, is already up. */
	@Override
	public void readEntityFromNBT(NBTTagCompound compound){
		super.readEntityFromNBT(compound);
		byte stage = compound.hasKey("LightningStage") ? compound.getByte("LightningStage") : STAGE_WHOLE;
		dataWatcher.updateObject(STAGE, stage);
		charge(compound.hasKey("LightningCharge") ? Math.max(1, compound.getInteger("LightningCharge")) : LightningRules.FULL);
		arena.read(compound);
		currentAction = stage == STAGE_RISING ? BossActions.RISING : BossActions.IDLE;
	}

	@Override
	public boolean isInRangeToRenderDist(double distanceSq){
		return distanceSq < 16384.0D;
	}

	@Override
	public int getTotalArmorValue(){
		// short-circuited, the bronze is only weight
		return currentAction == BossActions.STAGGERED ? 0 : 18;
	}

	@Override
	protected String getHurtSound(){
		return "arsmagica2:mob.lightningguardian.hit";
	}

	@Override
	protected String getDeathSound(){
		return "arsmagica2:mob.lightningguardian.death";
	}

	@Override
	protected String getLivingSound(){
		return "arsmagica2:mob.lightningguardian.idle";
	}

	@Override
	public String getAttackSound(){
		return "arsmagica2:mob.lightningguardian.attack_static";
	}

	@Override
	protected void dropFewItems(boolean par1, int par2){
		if (par1)
			this.entityDropItem(new ItemStack(ItemsCommonProxy.rune, 1 + rand.nextInt(3), ItemsCommonProxy.rune.META_INF_ORB_GREEN), 0.0f);

		int i = rand.nextInt(4);

		for (int j = 0; j < i; j++){
			this.entityDropItem(new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_LIGHTNING), 0.0f);
		}

		i = rand.nextInt(10);

		if (i < 3 && par1){
			this.entityDropItem(ItemsCommonProxy.lightningCharmEnchanted.copy(), 0.0f);
		}
	}
}

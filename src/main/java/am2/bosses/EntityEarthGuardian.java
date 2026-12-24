package am2.bosses;

import am2.bosses.ai.EntityAIDispel;
import am2.bosses.ai.EntityAIEarthMoves;
import am2.bosses.earth.EarthMoves;
import am2.bosses.earth.EarthRules;
import am2.bosses.earth.EarthShow;
import am2.damage.DamageSourceFrost;
import am2.damage.DamageSourceLightning;
import am2.items.ItemsCommonProxy;
import am2.network.AMNetHandler;
import am2.playerextensions.ExtendedProperties;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import static am2.playerextensions.ExtendedProperties.UPD_CURRENT_MANA_FATIGUE;

/**
 * The Earth Guardian. It puts itself together out of the ground, fights with the moves of EarthMoves, cracks open at
 * half of its life and comes apart when it dies. How it looks is drawn by am2.client.guardian.
 */
public class EntityEarthGuardian extends AM2Boss{
	/** Data watcher: see the values below. */
	private static final int STAGE = 20;
	private static final byte STAGE_RISING = 0, STAGE_WHOLE = 1, STAGE_ENRAGED = 2;

	private EarthMoves moves;
	private int dying;

	/** Client: where the body points, turned smoothly. */
	public float bodyYaw, prevBodyYaw;
	/** Client: the pose it was in when the move changed, kept by its renderer. */
	public Object look;

	public EntityEarthGuardian(World par1World){
		super(par1World);
		this.setSize(2.4f, 4.4f);
		this.stepHeight = 1.02f;
		this.ignoreFrustumCheck = true;
		this.currentAction = BossActions.RISING;
	}

	@Override
	protected void entityInit(){
		super.entityInit();
		this.dataWatcher.addObject(STAGE, STAGE_RISING);
	}

	@Override
	protected void initSpecificAI(){
		this.tasks.addTask(1, new EntityAIDispel(this));
		this.tasks.addTask(2, new EntityAIEarthMoves(this));
	}

	public EarthMoves getMoves(){
		if (moves == null) moves = new EarthMoves(this);
		return moves;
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

	/** It stands still in every move: what moves it is the move itself. */
	@Override
	protected boolean isMovementBlocked(){
		return super.isMovementBlocked() || untouchable() || currentAction == BossActions.STAGGERED;
	}

	@Override
	public void knockBack(net.minecraft.entity.Entity by, float amount, double x, double z){
		if (currentAction == BossActions.IDLE) super.knockBack(by, amount, x, z);
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount){
		boolean absolute = source.canHarmInCreative() || source.getSourceOfDamage() instanceof EntityPlayer && ((EntityPlayer)source.getSourceOfDamage()).capabilities.isCreativeMode;
		if (untouchable() && !absolute) return false;
		// while it is stunned or gathers its boulder, blows land three times as often
		if ((currentAction == BossActions.STAGGERED || currentAction == BossActions.JUDGEMENT) && hurtResistantTime > 20) hurtResistantTime = 20;
		boolean hurt = super.attackEntityFrom(source, amount);
		if (hurt && !worldObj.isRemote) getMoves().struck();
		return hurt;
	}

	@Override
	public void onDeath(DamageSource src)
	{
		super.onDeath(src);
		if (src.getEntity() != null && src.getEntity() instanceof EntityPlayer) {
			EntityPlayer p = (EntityPlayer)src.getEntity();
			if (!worldObj.isRemote){
				ExtendedProperties.For(p).guardian2 = true;
				ExtendedProperties.For(p).setUpdateFlag(UPD_CURRENT_MANA_FATIGUE);
			}
		}
	}

	@Override
	protected void applyEntityAttributes(){
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(140D);
	}

	@Override
	public void setCurrentAction(BossActions action){
		super.setCurrentAction(action);
		if (!worldObj.isRemote) AMNetHandler.INSTANCE.sendActionUpdateToAllAround(this);
	}

	@Override
	public void onUpdate(){
		super.onUpdate();
		if (worldObj.isRemote){
			// whoever comes near later was not told what it is doing, but the watcher says that it is up
			if (currentAction == BossActions.RISING && stage() != STAGE_RISING) currentAction = BossActions.IDLE;
			if (getHealth() <= 0) dying++;
			prevBodyYaw = bodyYaw;
			float want = MathHelper.wrapAngleTo180_float((currentAction == BossActions.IDLE ? renderYawOffset : rotationYaw) - bodyYaw);
			bodyYaw += ticksExisted < 3 ? want : MathHelper.clamp_float(want * 0.5F, -24.0F, 24.0F);
			return;
		}
		if (isDead || getHealth() <= 0) return;
		if (stage() == STAGE_WHOLE && getHealth() <= getMaxHealth() / 2.0F && currentAction != BossActions.LEAPING){
			dataWatcher.updateObject(STAGE, STAGE_ENRAGED);
			getMoves().begin(BossActions.ENRAGING, getAttackTarget());
		}
		if (currentAction != BossActions.IDLE && currentAction != BossActions.CASTING){
			motionX = motionZ = 0;
		}
		getMoves().tick();
	}

	/** It takes its time to die: the body comes apart, is drawn back together, and bursts. */
	@Override
	protected void onDeathUpdate(){
		motionX = motionZ = 0;
		if (worldObj.isRemote) return;
		dying++;
		if (dying == 1){
			setCurrentAction(BossActions.IDLE);
			EarthShow.send(this, EarthShow.DEATH, posX, posY, posZ);
			worldObj.playSoundAtEntity(this, "arsmagica2:guardian.earth.crack", 3.0F, 0.6F);
			worldObj.playSoundAtEntity(this, "arsmagica2:guardian.earth.dying", 4.0F, 1.0F);
		}
		if (dying == EarthRules.DIE_BURST){
			worldObj.playSoundAtEntity(this, "arsmagica2:guardian.earth.shatter", 5.0F, 0.85F);
			worldObj.playSoundAtEntity(this, "arsmagica2:guardian.earth.impact", 4.0F, 0.7F);
		}
		if (dying >= EarthRules.DIE_END){
			deathTime = 19;
			super.onDeathUpdate();
		}
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound compound){
		super.writeEntityToNBT(compound);
		compound.setByte("EarthStage", stage());
	}

	/** One saved before this, or put in the world by a command, is already up. */
	@Override
	public void readEntityFromNBT(NBTTagCompound compound){
		super.readEntityFromNBT(compound);
		byte stage = compound.hasKey("EarthStage") ? compound.getByte("EarthStage") : STAGE_WHOLE;
		dataWatcher.updateObject(STAGE, stage);
		currentAction = stage == STAGE_RISING ? BossActions.RISING : BossActions.IDLE;
	}

	@Override
	public boolean isInRangeToRenderDist(double distanceSq){
		return distanceSq < 16384.0D;
	}

	@Override
	public int getTotalArmorValue(){
		return 23;
	}

	@Override
	protected void dropFewItems(boolean par1, int par2){
		if (par1)
			this.entityDropItem(new ItemStack(ItemsCommonProxy.rune, 1, ItemsCommonProxy.rune.META_INF_ORB_BLUE), 0.0f);

		int i = rand.nextInt(4);

		for (int j = 0; j < i; j++){
			this.entityDropItem(new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_EARTH), 0.0f);
		}

		i = rand.nextInt(10);

		if (i < 3){
			this.entityDropItem(ItemsCommonProxy.earthArmorEnchanted.copy(), 0.0f);
		}
	}

	@Override
	protected float modifyDamageAmount(DamageSource source, float damageAmt){
		if (source instanceof DamageSourceFrost){
			return damageAmt * 2;
		}else if (source instanceof DamageSourceLightning){
			return damageAmt / 4;
		}
		return damageAmt;
	}

	@Override
	protected String getHurtSound(){
		return "arsmagica2:mob.earthguardian.hit";
	}

	@Override
	protected String getDeathSound(){
		return "arsmagica2:mob.earthguardian.death";
	}

	@Override
	protected String getLivingSound(){
		return "arsmagica2:mob.earthguardian.idle";
	}

	@Override
	public String getAttackSound(){
		return "arsmagica2:mob.earthguardian.attack";
	}
}

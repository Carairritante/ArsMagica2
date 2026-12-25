package am2.bosses;

import am2.bosses.ai.EntityAIDispel;
import am2.bosses.ai.EntityAIWinterMoves;
import am2.bosses.magic.BossArena;
import am2.bosses.magic.IArenaBoss;
import am2.bosses.magic.SpellElement;
import am2.bosses.winter.WinterMoves;
import am2.bosses.winter.WinterRules;
import am2.bosses.winter.WinterShow;
import am2.buffs.BuffEffectFrostSlowed;
import am2.damage.DamageSourceFire;
import am2.damage.DamageSourceFrost;
import am2.items.ItemsCommonProxy;
import am2.network.AMNetHandler;
import am2.playerextensions.ExtendedProperties;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import java.util.List;

import static am2.playerextensions.ExtendedProperties.UPD_CURRENT_MANA_FATIGUE;

/**
 * The Winter Guardian: a golem of snow and ice that floats on a cage of ice and throws its own fists. It comes out of
 * a storm, fights with the moves of WinterMoves, calls the blizzard at half of its life, and its shell of ice melts
 * under fire. How it looks is drawn by am2.client.guardian.
 */
public class EntityWinterGuardian extends AM2Boss implements IArenaBoss{
	/** Data watcher: see the values below. */
	private static final int STAGE = 20;
	/** Data watchers: tenths of the ice left, 0 while it is soft; which hands are on their arms (1 left, 2 right); the arena. */
	private static final int ICE = 21, HANDS = 22, ARENA = 23;
	private static final byte STAGE_RISING = 0, STAGE_WHOLE = 1, STAGE_ENRAGED = 2, STAGE_TITAN = 3;

	private WinterMoves moves;
	private int dying;
	private BossArena arena;
	private float ice = WinterRules.ICE;
	/** Ticks it stays soft, ticks since fire last touched it, and ticks the snow does not heal it. */
	private int soft, cool, burnt;
	private float orbitRotation;

	/** Client: where the body points, turned smoothly. */
	public float bodyYaw, prevBodyYaw;
	/** Client: the pose it was in when the move changed, kept by its renderer. */
	public Object look;

	public EntityWinterGuardian(World par1World){
		super(par1World);
		this.setSize(2.0f, 4.0f);
		this.stepHeight = 1.02f;
		this.ignoreFrustumCheck = true;
		this.currentAction = BossActions.RISING;
	}

	@Override
	protected void entityInit(){
		super.entityInit();
		this.dataWatcher.addObject(STAGE, STAGE_RISING);
		this.dataWatcher.addObject(ICE, (byte)(WinterRules.ICE * 10));
		this.dataWatcher.addObject(HANDS, (byte)3);
		this.arena = new BossArena(this, ARENA);
	}

	@Override
	protected void initSpecificAI(){
		this.tasks.addTask(1, new EntityAIDispel(this));
		this.tasks.addTask(2, new EntityAIWinterMoves(this));
	}

	public WinterMoves getMoves(){
		if (moves == null) moves = new WinterMoves(this);
		return moves;
	}

	private byte stage(){
		return dataWatcher.getWatchableObjectByte(STAGE);
	}

	/** Second phase: below half of its life. */
	public boolean isEnraged(){
		return stage() >= STAGE_ENRAGED;
	}

	/** Third phase: with less than a third of its life the heart of winter wakes, and it grows. */
	public boolean isTitan(){
		return stage() == STAGE_TITAN;
	}

	/** 1, 2 or 3. */
	public int phase(){
		return Math.max(1, stage());
	}

	@Override
	public BossArena getArena(){
		return arena;
	}

	/** The place of its ritual stays as it was. */
	@Override
	protected boolean breaksBlocks(){
		return !arena.isOpen();
	}

	// ---------------------------------------------------------------- its hands

	private void hands(int now){
		if (!worldObj.isRemote) dataWatcher.updateObject(HANDS, (byte)now);
	}

	public boolean hasLeftArm(){
		return (dataWatcher.getWatchableObjectByte(HANDS) & 1) != 0;
	}

	public boolean hasRightArm(){
		return (dataWatcher.getWatchableObjectByte(HANDS) & 2) != 0;
	}

	public int arms(){
		return Integer.bitCount(dataWatcher.getWatchableObjectByte(HANDS) & 3);
	}

	/** side: 0 left, 1 right. */
	public void setArm(int side, boolean there){
		int now = dataWatcher.getWatchableObjectByte(HANDS);
		hands(there ? now | 1 << side : now & ~(1 << side));
	}

	/** For a fist that is an entity, as the ones players throw are. */
	public void returnOneArm(){
		if (!hasLeftArm()) setArm(0, true);
		else if (!hasRightArm()) setArm(1, true);
	}

	public void launchOneArm(){
		if (hasLeftArm()) setArm(0, false);
		else if (hasRightArm()) setArm(1, false);
	}

	// ---------------------------------------------------------------- its ice

	/** How much of its shell of ice is left, 0..1. */
	public float getIce(){
		return Math.max(0, dataWatcher.getWatchableObjectByte(ICE)) / (WinterRules.ICE * 10.0F);
	}

	/** Its ice has melted: it has no armour, and cold itself can hurt it. */
	public boolean isSoft(){
		return dataWatcher.getWatchableObjectByte(ICE) <= 0;
	}

	private void setIce(float left){
		ice = Math.max(0.0F, Math.min(WinterRules.ICE, left));
		dataWatcher.updateObject(ICE, (byte)Math.ceil(ice * 10.0F));
	}

	/** Server: heat takes ice away, and less than none brings it back. With the last of it, it is soft and reels. */
	public void heat(float amount){
		if (worldObj.isRemote || amount == 0 || soft > 0 || untouchable() || getHealth() <= 0) return;
		if (amount > 0) cool = 0;
		setIce(ice - amount);
		if (ice > 0.01F) return;
		setIce(0);
		soft = WinterRules.THAW;
		worldObj.playSoundAtEntity(this, "arsmagica2:guardian.winter.melt", 4.0F, 1.0F);
		WinterShow.send(this, WinterShow.THAW, posX, posY + 2.4D, posZ);
		getMoves().stun();
	}

	/** Server: it is hard again. */
	private void freeze(){
		soft = 0;
		cool = 0;
		setIce(WinterRules.ICE);
	}

	/** Server: cold on what was just hot. The rest of the ice flies off, and it is hard again when that is over. */
	private void shocked(){
		freeze();
		worldObj.playSoundAtEntity(this, "arsmagica2:guardian.winter.shatter", 5.0F, 0.75F);
		WinterShow.send(this, WinterShow.SHOCK, posX, posY + 2.4D, posZ);
		getMoves().stun();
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
		if (!worldObj.isRemote && !absolute && source.getEntity() != null && !arena.holds(source.getEntity())) return false;
		SpellElement element = SpellElement.of(source);
		boolean wasSoft = isSoft();
		if (element == SpellElement.FROST && !wasSoft){
			// cold is what it is made of
			if (hurtResistantTime <= 10){
				hurtResistantTime = 10 + WinterRules.PAUSE_SOFT;
				heat(WinterRules.heat(element));
			}
			return false;
		}
		// 10 of the ticks after a blow are the game's own: the rest is how long until the next one counts
		int pause = 10 + (wasSoft ? WinterRules.PAUSE_SOFT : currentAction == BossActions.STAGGERED || currentAction == BossActions.DOMAIN ? WinterRules.PAUSE_STUNNED : WinterRules.PAUSE);
		if (hurtResistantTime > pause) hurtResistantTime = pause;
		if (!super.attackEntityFrom(source, amount)) return false;
		hurtResistantTime = pause;
		if (worldObj.isRemote || getHealth() <= 0) return true;
		if (element == SpellElement.FIRE) burnt = WinterRules.BURNT;
		getMoves().struck(element);
		if (wasSoft && element == SpellElement.FROST) shocked();
		else heat(WinterRules.heat(element));
		return true;
	}

	@Override
	public void onDeath(DamageSource src)
	{
		super.onDeath(src);
		if (src.getEntity() != null && src.getEntity() instanceof EntityPlayer) {
			EntityPlayer p = (EntityPlayer)src.getEntity();
			if (!worldObj.isRemote){
				ExtendedProperties.For(p).guardian8 = true;
				ExtendedProperties.For(p).setUpdateFlag(UPD_CURRENT_MANA_FATIGUE);
			}
		}
	}

	@Override
	protected void applyEntityAttributes(){
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(340D);
	}

	@Override
	public int getTotalArmorValue(){
		return isSoft() ? 0 : 23;
	}

	@Override
	public void setCurrentAction(BossActions action){
		super.setCurrentAction(action);

		if (!worldObj.isRemote){
			AMNetHandler.INSTANCE.sendActionUpdateToAllAround(this);
		}
	}

	/** Snow falls on it: it heals, unless fire touched it a moment ago. */
	public boolean inSnow(){
		return worldObj.getBiomeGenForCoords(MathHelper.floor_double(posX), MathHelper.floor_double(posZ)).getEnableSnow() && worldObj.getWorldInfo().isRaining();
	}

	@Override
	public void onUpdate(){
		super.onUpdate();
		if (isTitan() && parts != null && parts[0].width < 3.0F){
			// what can be hit grows with it, what has to fit through doors does not
			parts[0].width = 3.0F;
			parts[0].height = 6.0F;
		}
		if (worldObj.isRemote){
			// its fists are drawn with it, and they may be in sight when it is not
			ignoreFrustumCheck = true;
			orbitRotation = (orbitRotation + 2f) % 360;
			// whoever comes near later was not told what it is doing, but the watcher says that it is up
			if (currentAction == BossActions.RISING && stage() != STAGE_RISING) currentAction = BossActions.IDLE;
			if (getHealth() <= 0) dying++;
			prevBodyYaw = bodyYaw;
			float want = MathHelper.wrapAngleTo180_float((currentAction == BossActions.IDLE && ticksExisted > 5 ? renderYawOffset : rotationYaw) - bodyYaw);
			bodyYaw += ticksExisted < 3 ? want : MathHelper.clamp_float(want * 0.5F, -24.0F, 24.0F);
			return;
		}
		if (isDead || getHealth() <= 0) return;
		// one blow may take it past both: the second phase comes first all the same
		if (stage() == STAGE_WHOLE && getHealth() <= getMaxHealth() * WinterRules.SECOND || stage() == STAGE_ENRAGED && currentAction != BossActions.ENRAGING && getHealth() <= getMaxHealth() * WinterRules.THIRD){
			dataWatcher.updateObject(STAGE, (byte)(stage() + 1));
			freeze();
			getMoves().recall();
			getMoves().begin(BossActions.ENRAGING, getAttackTarget());
		}
		if (currentAction != BossActions.IDLE && currentAction != BossActions.CASTING){
			motionX = motionZ = 0;
		}
		if (burnt > 0) burnt--;
		else if (inSnow()) heal(WinterRules.SNOW_HEALS);
		if (soft > 0){
			if (--soft == 0){
				freeze();
				worldObj.playSoundAtEntity(this, "arsmagica2:guardian.winter.freeze", 2.0F, 1.4F);
				WinterShow.send(this, WinterShow.FROZEN_OVER, posX, posY + 2.4D, posZ);
			}
		}else if (++cool > WinterRules.COOLS_AFTER && ice < WinterRules.ICE) setIce(ice + WinterRules.COOLS);
		if (ticksExisted % 100 == 0 && !untouchable()) chill();
		arena.tick();
		getMoves().tick();
	}

	/** The cold around it slows whoever stays near, and their hands. */
	private void chill(){
		double reach = isEnraged() ? WinterRules.AURA_ENRAGED : WinterRules.AURA;
		List<EntityLivingBase> entities = worldObj.getEntitiesWithinAABB(EntityLivingBase.class, this.boundingBox.expand(reach, 2, reach));
		for (EntityLivingBase entity : entities){
			if (entity == this)
				continue;
			entity.addPotionEffect(new BuffEffectFrostSlowed(220, 1));
			entity.addPotionEffect(new PotionEffect(Potion.digSlowdown.id, 220, 3));
		}
	}

	/** It takes its time to die: it freezes solid, light breaks through it, and it bursts into snow. */
	@Override
	protected void onDeathUpdate(){
		motionX = motionZ = 0;
		if (worldObj.isRemote) return;
		dying++;
		if (dying == 1){
			getMoves().recall();
			setCurrentAction(BossActions.IDLE);
			WinterShow.send(this, WinterShow.DEATH, posX, posY, posZ);
			worldObj.playSoundAtEntity(this, "arsmagica2:guardian.winter.dying", 4.0F, 1.0F);
		}
		if (dying == WinterRules.DIE_BURST) worldObj.playSoundAtEntity(this, "arsmagica2:guardian.winter.shatter", 5.0F, 0.8F);
		if (dying >= WinterRules.DIE_END){
			deathTime = 19;
			super.onDeathUpdate();
		}
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound compound){
		super.writeEntityToNBT(compound);
		compound.setByte("WinterStage", stage());
		compound.setFloat("WinterIce", ice);
		compound.setInteger("WinterSoft", soft);
		arena.write(compound);
	}

	/** One saved before this, or put in the world by a command, is already up. */
	@Override
	public void readEntityFromNBT(NBTTagCompound compound){
		super.readEntityFromNBT(compound);
		byte stage = compound.hasKey("WinterStage") ? compound.getByte("WinterStage") : STAGE_WHOLE;
		dataWatcher.updateObject(STAGE, stage);
		soft = compound.getInteger("WinterSoft");
		setIce(soft > 0 ? 0 : compound.hasKey("WinterIce") ? compound.getFloat("WinterIce") : WinterRules.ICE);
		arena.read(compound);
		currentAction = stage == STAGE_RISING ? BossActions.RISING : BossActions.IDLE;
	}

	@Override
	public boolean isInRangeToRenderDist(double distanceSq){
		return distanceSq < 16384.0D;
	}

	public float getOrbitRotation(){
		return this.orbitRotation;
	}

	@Override
	protected void dropFewItems(boolean par1, int par2){
		if (par1)
			this.entityDropItem(new ItemStack(ItemsCommonProxy.rune, 1, ItemsCommonProxy.rune.META_INF_ORB_RED), 0.0f);

		int i = rand.nextInt(4);

		for (int j = 0; j < i; j++){
			this.entityDropItem(new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_ICE), 0.0f);
		}

		i = rand.nextInt(10);

		if (i < 3){
			this.entityDropItem(ItemsCommonProxy.winterArmEnchanted.copy(), 0.0f);
		}
	}

	@Override
	protected float modifyDamageAmount(DamageSource source, float damageAmt){
		// what burns by itself, and no one's magic, is fire too
		SpellElement element = source instanceof DamageSourceFrost ? SpellElement.FROST : source instanceof DamageSourceFire || source.isFireDamage() ? SpellElement.FIRE : SpellElement.of(source);
		return damageAmt * WinterRules.force(element, isSoft());
	}

	@Override
	protected String getHurtSound(){
		return "arsmagica2:mob.winterguardian.hit";
	}

	@Override
	protected String getDeathSound(){
		return "arsmagica2:mob.winterguardian.death";
	}

	@Override
	protected String getLivingSound(){
		return "arsmagica2:mob.winterguardian.idle";
	}

	@Override
	public String getAttackSound(){
		return "arsmagica2:mob.winterguardian.attack";
	}
}

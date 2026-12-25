package am2.bosses;

import am2.bosses.ai.EntityAIDispel;
import am2.bosses.ai.EntityAIEarthMoves;
import am2.bosses.earth.EarthMoves;
import am2.bosses.earth.EarthRules;
import am2.bosses.earth.EarthShow;
import am2.bosses.magic.BossArena;
import am2.bosses.magic.IArenaBoss;
import am2.bosses.magic.SpellElement;
import am2.bosses.magic.SpellMemory;
import am2.damage.DamageSourceFrost;
import am2.damage.DamageSourceLightning;
import am2.damage.DamageSources;
import am2.items.ItemsCommonProxy;
import am2.network.AMNetHandler;
import am2.playerextensions.ExtendedProperties;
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
 * The Earth Guardian. It puts itself together out of the ground, fights with the moves of EarthMoves, cracks open at
 * half of its life and comes apart when it dies. How it looks is drawn by am2.client.guardian.
 */
public class EntityEarthGuardian extends AM2Boss implements IArenaBoss{
	/** Data watcher: see the values below. */
	private static final int STAGE = 20;
	/** Data watchers: tenths of a plate left, 0 while the core is open; the element it has learnt, and how well, times 16; the arena. */
	private static final int ARMOUR = 21, LEARNT = 22, ARENA = 23;
	private static final byte STAGE_RISING = 0, STAGE_WHOLE = 1, STAGE_ENRAGED = 2;

	private EarthMoves moves;
	private int dying;
	private BossArena arena;
	private final SpellMemory memory = new SpellMemory();
	private float plates = EarthRules.PLATES;
	/** Ticks the core stays open. */
	private int open;
	/** What the blow being dealt is made of, and whether it is Dig. */
	private SpellElement struckBy = SpellElement.NONE;
	private boolean digging;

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
		this.dataWatcher.addObject(ARMOUR, (byte)(EarthRules.PLATES * 10));
		this.dataWatcher.addObject(LEARNT, (byte)0);
		this.arena = new BossArena(this, ARENA);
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

	@Override
	public BossArena getArena(){
		return arena;
	}

	/** The place of its ritual stays as it was. */
	@Override
	protected boolean breaksBlocks(){
		return !arena.isOpen();
	}

	/** Plates of its armour that are left, with the part of the one that is cracking. */
	public float getPlates(){
		return dataWatcher.getWatchableObjectByte(ARMOUR) / 10.0F;
	}

	/** Its armour is gone and its core can be hurt. */
	public boolean isOpen(){
		return dataWatcher.getWatchableObjectByte(ARMOUR) <= 0;
	}

	/** The element it was hit with last. */
	public SpellElement getLearnt(){
		return SpellElement.byId(dataWatcher.getWatchableObjectByte(LEARNT) & 15);
	}

	/** 0..3: how much it is used to that element. */
	public int getLearntLevel(){
		return dataWatcher.getWatchableObjectByte(LEARNT) >> 4;
	}

	private void setPlates(float left){
		plates = Math.max(0.0F, Math.min(EarthRules.PLATES, left));
		dataWatcher.updateObject(ARMOUR, (byte)Math.ceil(plates * 10.0F));
	}

	private void showLearnt(){
		dataWatcher.updateObject(LEARNT, (byte)(memory.element().ordinal() | memory.level() << 4));
	}

	/** Server: its armour is whole again. */
	private void harden(){
		open = 0;
		setPlates(EarthRules.PLATES);
	}

	/** Server: takes plates off. With the last one the core is open, and it reels. */
	public void crack(float amount){
		if (worldObj.isRemote || open > 0 || untouchable() || getHealth() <= 0) return;
		int before = (int)Math.ceil(plates);
		setPlates(plates - amount);
		if (plates > 0.01F){
			if ((int)Math.ceil(plates) < before) worldObj.playSoundAtEntity(this, "arsmagica2:guardian.earth.crack", 2.5F, 0.9F);
			return;
		}
		setPlates(0);
		open = EarthRules.OPEN;
		memory.clear();
		showLearnt();
		worldObj.playSoundAtEntity(this, "arsmagica2:guardian.earth.shatter", 4.0F, 1.0F);
		EarthShow.send(this, EarthShow.ANSWER, posX, posY + 3.2D, posZ, 0xFFD070);
		getMoves().stun();
	}

	/** Server: Dig touched it. */
	public boolean dig(EntityLivingBase by){
		digging = true;
		try {
			return attackEntityFrom(DamageSources.causeEntityPhysicalDamage(by), 1.0F);
		} finally {
			digging = false;
		}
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
		// 10 of the ticks after a blow are the game's own: the rest is how long until the next one counts
		int pause = 10 + (open > 0 ? EarthRules.PAUSE_OPEN : currentAction == BossActions.STAGGERED || currentAction == BossActions.JUDGEMENT ? EarthRules.PAUSE_STUNNED : EarthRules.PAUSE);
		if (hurtResistantTime > pause) hurtResistantTime = pause;
		SpellElement element = digging ? SpellElement.EARTH : SpellElement.of(source);
		// while its fist is up frost always counts, unless it has learnt frost
		boolean freezes = !worldObj.isRemote && element == SpellElement.FROST && source.getEntity() != null && memory.force(element) >= 1.0F && getMoves().freezable();
		if (freezes) hurtResistantTime = 0;
		struckBy = element;
		if (!super.attackEntityFrom(source, amount)) return false;
		hurtResistantTime = pause;
		if (worldObj.isRemote) return true;
		float cracks = source.getEntity() == null ? 0 : EarthRules.cracks(element, memory.force(element), isEnraged()) * (digging ? 1.5F : 1.0F);
		memory.take(element);
		showLearnt();
		getMoves().struck();
		if (freezes && getHealth() > 0) getMoves().freeze();
		else crack(cracks);
		return true;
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
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(170D);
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
			harden();
			memory.clear();
			showLearnt();
			getMoves().begin(BossActions.ENRAGING, getAttackTarget());
		}
		if (currentAction != BossActions.IDLE && currentAction != BossActions.CASTING){
			motionX = motionZ = 0;
		}
		if (open > 0 && --open == 0){
			harden();
			worldObj.playSoundAtEntity(this, "arsmagica2:guardian.earth.gather", 2.0F, 1.7F);
		}
		int level = memory.level();
		memory.tick();
		if (memory.level() != level) showLearnt();
		arena.tick();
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
		compound.setFloat("EarthPlates", plates);
		compound.setInteger("EarthOpen", open);
		arena.write(compound);
	}

	/** One saved before this, or put in the world by a command, is already up. */
	@Override
	public void readEntityFromNBT(NBTTagCompound compound){
		super.readEntityFromNBT(compound);
		byte stage = compound.hasKey("EarthStage") ? compound.getByte("EarthStage") : STAGE_WHOLE;
		dataWatcher.updateObject(STAGE, stage);
		open = compound.getInteger("EarthOpen");
		setPlates(open > 0 ? 0 : compound.hasKey("EarthPlates") ? compound.getFloat("EarthPlates") : EarthRules.PLATES);
		arena.read(compound);
		currentAction = stage == STAGE_RISING ? BossActions.RISING : BossActions.IDLE;
	}

	@Override
	public boolean isInRangeToRenderDist(double distanceSq){
		return distanceSq < 16384.0D;
	}

	@Override
	public int getTotalArmorValue(){
		return isOpen() ? 0 : 23;
	}

	@Override
	protected void dropFewItems(boolean par1, int par2){
		if (par1)
			this.entityDropItem(new ItemStack(ItemsCommonProxy.rune, 1 + rand.nextInt(3), ItemsCommonProxy.rune.META_INF_ORB_BLUE), 0.0f);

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
			damageAmt *= 2;
		}else if (source instanceof DamageSourceLightning){
			damageAmt /= 4;
		}
		return damageAmt * memory.force(struckBy) * (isOpen() ? EarthRules.OPENED : EarthRules.ARMOURED);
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

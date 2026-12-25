package am2.bosses;

import am2.bosses.ai.EntityAIDispel;
import am2.bosses.ai.EntityAIFireMoves;
import am2.bosses.fire.FireMoves;
import am2.bosses.fire.FireRules;
import am2.bosses.fire.FireShow;
import am2.bosses.magic.BossArena;
import am2.bosses.magic.IArenaBoss;
import am2.bosses.magic.SpellElement;
import am2.items.ItemsCommonProxy;
import am2.network.AMNetHandler;
import am2.playerextensions.ExtendedProperties;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import static am2.playerextensions.ExtendedProperties.UPD_CURRENT_MANA_FATIGUE;

/**
 * The Fire Guardian: a furnace that walks. Fire feeds him and the cold melts before it touches him, but every other
 * magic takes some of his heat, water most of all; without it he is only black stone, for a while, and that is when the
 * cold breaks him. At half of his life he dies like a coal and is born again blue, and near his
 * end he is all light, a white star that burns itself up. The moves are in FireMoves; how he
 * looks is drawn by am2.client.guardian.
 */
public class EntityFireGuardian extends AM2Boss implements IArenaBoss{
	/** Data watcher: see the values below. HEATS: tenths of his heat, 0 while he is out, and what it is when full, times 256. MELTED: 1 while his own brand melts him. */
	private static final int STAGE = 20, HEATS = 21, MELTED = 22, ARENA = 23;
	private static final byte STAGE_RISING = 0, STAGE_WHOLE = 1, STAGE_ENRAGED = 2, STAGE_STAR = 3;

	private FireMoves moves;
	private BossArena arena;
	private float heat = FireRules.HEAT;
	/** Times he was put out; ticks since he was cooled; ticks his armour stays melted. */
	private int outs, warm, melted;
	private int dying, fed;
	private double driftX, driftZ;

	/** Client: where the body points, turned smoothly. */
	public float bodyYaw, prevBodyYaw;
	/** Client: the pose he was in when the move changed, kept by his renderer. */
	public Object look;

	public EntityFireGuardian(World par1World){
		super(par1World);
		this.setSize((float)(1.8D * FireRules.GIANT), (float)(4.2D * FireRules.GIANT));
		this.isImmuneToFire = true;
		this.ignoreFrustumCheck = true;
		this.currentAction = BossActions.RISING;
	}

	@Override
	protected void entityInit(){
		super.entityInit();
		this.dataWatcher.addObject(STAGE, STAGE_RISING);
		this.dataWatcher.addObject(HEATS, FireRules.HEAT * 10 | FireRules.HEAT * 10 << 8);
		this.dataWatcher.addObject(MELTED, (byte)0);
		this.arena = new BossArena(this, ARENA, FireRules.ARENA);
	}

	@Override
	protected void applyEntityAttributes(){
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(FireRules.LIFE);
	}

	@Override
	public int getTotalArmorValue(){
		if (isOut()) return FireRules.ARMOUR_OUT;
		return isMelted() ? FireRules.ARMOUR_MELTED : FireRules.ARMOUR;
	}

	@Override
	protected void initSpecificAI(){
		this.tasks.addTask(1, new EntityAIDispel(this));
		this.tasks.addTask(2, new EntityAIFireMoves(this));
	}

	public FireMoves getMoves(){
		if (moves == null) moves = new FireMoves(this);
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

	/** Below half of his life: his fire is blue, and in the end white. */
	public boolean isEnraged(){
		return stage() >= STAGE_ENRAGED;
	}

	/** His third and last life. */
	public boolean isStar(){
		return stage() >= STAGE_STAR;
	}

	/** 0 the first of his lives, 1 the blue one, 2 the white star. */
	public int life(){
		return Math.max(0, stage() - STAGE_WHOLE);
	}

	/** Client: which fire burns in him now, as life(); while he changes it is still the old one. */
	public int fire(double tick){
		return currentAction == BossActions.ENRAGING && tick < FireRules.ENRAGE_BURST ? Math.max(0, life() - 1) : life();
	}

	public int fire(){
		return fire(ticksInCurrentAction);
	}

	public int getDyingTicks(){
		return dying;
	}

	/** Nothing hurts him while he appears or changes. */
	private boolean untouchable(){
		return currentAction == BossActions.RISING || currentAction == BossActions.ENRAGING;
	}

	/** In his dive, under the ground. */
	public boolean isUnder(){
		return currentAction == BossActions.SPINNING && FireRules.under(ticksInCurrentAction);
	}

	/** Kept for the old model, that hides while this is true. */
	public boolean getIsUnderground(){
		return isUnder();
	}

	// ---------------------------------------------------------------- his heat

	/** 0..1: how much of his heat is left. */
	public float getHeat(){
		int w = dataWatcher.getWatchableObjectInt(HEATS);
		return (w & 255) / (float)Math.max(1, w >> 8 & 255);
	}

	/** His fire is out: black stone. */
	public boolean isOut(){
		return (dataWatcher.getWatchableObjectInt(HEATS) & 255) == 0;
	}

	public boolean isMelted(){
		return dataWatcher.getWatchableObjectByte(MELTED) != 0;
	}

	private void setHeat(float now){
		int full = FireRules.heat(outs);
		heat = Math.max(0, Math.min(full, now));
		dataWatcher.updateObject(HEATS, (int)Math.ceil(heat * 10) | full * 10 << 8);
	}

	/** Server: his fire catches again. */
	private void light(){
		setHeat(FireRules.HEAT_MOST);
		warm = 0;
		tell(SpellElement.FIRE, 3);
		sound("ignite", 4.0F, 0.8F);
	}

	private void cool(SpellElement element, float amount){
		warm = 0;
		if (amount <= 0) return;
		setHeat(heat - amount);
		if (heat > 0){
			tell(element, 0);
			if (element == SpellElement.WATER) sound("quench", 2.5F, 1.4F);
			return;
		}
		outs++;
		setHeat(0);
		tell(element, 1);
		sound("quench", 5.0F, 1.0F);
		stagger();
	}

	/** Server: his own brand came back. */
	public void melt(){
		if (untouchable() || getHealth() <= 0) return;
		melted = FireRules.MELTED;
		dataWatcher.updateObject(MELTED, (byte)1);
		if (currentAction != BossActions.STAGGERED) stun();
	}

	/** Server: he reels, still burning. */
	public void stun(){
		if (untouchable() || getHealth() <= 0) return;
		stagger();
	}

	/** Server: all of his magic was taken from him at once. */
	public void putOut(SpellElement element){
		cool(element, FireRules.HEAT_MOST);
	}

	/** Server: he gave away nearly all of his heat. */
	public void spend(float left){
		setHeat(Math.min(heat, left));
		warm = 0;
	}

	private void stagger(){
		getMoves().interrupted();
		setCurrentAction(BossActions.STAGGERED);
		sound("stagger", 3.5F, 1.0F);
	}

	private void tell(SpellElement element, int what){
		getMoves().show(FireShow.HEAT, posX, posY, posZ, element.ordinal(), what);
	}

	private void sound(String name, float volume, float pitch){
		worldObj.playSoundAtEntity(this, "arsmagica2:guardian.fire." + name, volume, pitch);
	}

	// ---------------------------------------------------------------- blows

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount){
		Entity by = source.getSourceOfDamage();
		if (by == this || source.getEntity() == this) return false;
		SpellElement element = SpellElement.of(source);
		boolean absolute = source.canHarmInCreative() || by instanceof EntityPlayer && ((EntityPlayer)by).capabilities.isCreativeMode && element == SpellElement.NONE;
		if (absolute) return super.attackEntityFrom(source, amount);
		if (untouchable()) return false;
		if (source.isFireDamage()){
			if (!worldObj.isRemote) feed(amount, source.getEntity() != null);
			return false;
		}
		if (worldObj.isRemote || getHealth() <= 0 || source.getEntity() == null) return super.attackEntityFrom(source, amount);
		if (!arena.holds(source.getEntity())) return false;
		if (hurtResistantTime > maxHurtResistantTime / 2.0F) return false;
		boolean out = isOut();
		amount = Math.min(7.0F, amount) * FireRules.force(element, out) * (isUnder() ? 0.5F : 1.0F);
		boolean stunned = currentAction == BossActions.STAGGERED;
		if (!super.attackEntityFrom(source, amount)) return false;
		hurtResistantTime = maxHurtResistantTime / 2 + (currentAction == BossActions.STAGGERED ? FireRules.PAUSE_OPEN : FireRules.PAUSE);
		if (getHealth() <= 0) return true;
		if (out){
			if (element == SpellElement.FROST){
				tell(element, 4);
				sound("shatter", 3.5F, 1.0F);
			}
			return true;
		}
		BossActions doing = currentAction;
		cool(element, FireRules.cools(element));
		if (isOut() || stunned || currentAction != doing) return true;
		if (getMoves().dimNova(element)){
			putOut(element);
			return true;
		}
		// water while he flies brings him down
		if (doing == BossActions.LEAPING && element == SpellElement.WATER){
			getMoves().show(FireShow.GREAT, posX, posY, posZ, FireShow.Great.FALL);
			sound("impact", 5.0F, 0.7F);
			stun();
			return true;
		}
		// water down his throat, spells at his sun, blows at whatever swims under the ground
		if (doing == BossActions.LONG_CASTING && element == SpellElement.WATER && ticksInCurrentAction < FireRules.BREATH_STOP || getMoves().dim(element)) stun();
		else getMoves().struckInDive();
		return true;
	}

	/** Fire is what he eats, and it lights him again when he is out. Lava and burning ground feed him four times slower than what somebody throws at him. */
	private void feed(float amount, boolean thrown){
		if (fed > 0 || getHealth() <= 0) return;
		fed = thrown ? 10 : 40;
		heal(Math.min(7.0F, amount));
		boolean out = isOut();
		if (out){
			light();
			if (currentAction == BossActions.STAGGERED) finish();
			return;
		}
		setHeat(heat + 1);
		tell(SpellElement.FIRE, 2);
	}

	@Override
	protected float modifyDamageAmount(DamageSource source, float damageAmt){
		return damageAmt;
	}

	// ---------------------------------------------------------------- living

	/** Server: the move is over. */
	public void finish(){
		if (stage() == STAGE_RISING) dataWatcher.updateObject(STAGE, STAGE_WHOLE);
		if (currentAction == BossActions.STAGGERED && isOut()) light();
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

	/** One step in the middle of a move. */
	public void lunge(double x, double z){
		moveEntity(x, 0, z);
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

	/** His own flames are drawn with him. */
	@Override
	public boolean isBurning(){
		return false;
	}

	/** He swims in lava as in water, and it does not feed him without end. */
	@Override
	public boolean handleLavaMovement(){
		return false;
	}

	@Override
	public void onUpdate(){
		if (!worldObj.isRemote && currentAction == BossActions.IDLE && (driftX != 0 || driftZ != 0)){
			motionX += (driftX - motionX) * 0.4D;
			motionZ += (driftZ - motionZ) * 0.4D;
		}
		super.onUpdate();
		// what can be hit of him goes with him into the air
		if (currentAction == BossActions.SPINNING && getHealth() > 0) parts[0].setPosition(posX, posY + Math.max(0, FireRules.diveHeight(ticksInCurrentAction)), posZ);
		if (currentAction == BossActions.LEAPING && getHealth() > 0 && FireRules.flight(ticksInCurrentAction, FireRules.flights(life())) >= 0) parts[0].setPosition(posX, posY + FireRules.flightHeight(FireRules.flown(ticksInCurrentAction)) - 1.5D, posZ);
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
		if (fed > 0) fed--;
		if (melted > 0 && --melted == 0) dataWatcher.updateObject(MELTED, (byte)0);
		byte next = stage() == STAGE_WHOLE && getHealth() <= getMaxHealth() / 2.0F ? STAGE_ENRAGED : stage() == STAGE_ENRAGED && getHealth() <= getMaxHealth() * FireRules.STAR ? STAGE_STAR : 0;
		if (next > 0 && currentAction != BossActions.SPINNING && currentAction != BossActions.LEAPING && currentAction != BossActions.ENRAGING){
			dataWatcher.updateObject(STAGE, next);
			getMoves().interrupted();
			setHeat(FireRules.HEAT_MOST);
			getMoves().begin(BossActions.ENRAGING, getAttackTarget());
		}
		if (!isOut() && heat < FireRules.heat(outs) && ++warm >= FireRules.WARMS){
			warm = 0;
			setHeat(heat + 1);
		}
		if (currentAction != BossActions.IDLE && currentAction != BossActions.CASTING) motionX = motionZ = 0;
		arena.tick();
		getMoves().tick();
	}

	@Override
	protected void fall(float par1){
	}

	// ---------------------------------------------------------------- dying

	@Override
	public void onDeath(DamageSource src){
		super.onDeath(src);
		if (worldObj.isRemote || !(src.getEntity() instanceof EntityPlayer)) return;
		EntityPlayer p = (EntityPlayer)src.getEntity();
		ExtendedProperties.For(p).guardian9 = true;
		ExtendedProperties.For(p).setUpdateFlag(UPD_CURRENT_MANA_FATIGUE);
	}

	/** He takes his time to die: he flares, burns down to a coal, and goes up as a bird of fire. */
	@Override
	protected void onDeathUpdate(){
		motionX = motionZ = 0;
		if (worldObj.isRemote) return;
		dying++;
		if (dying == 1){
			getMoves().interrupted();
			getMoves().clear();
			setCurrentAction(BossActions.IDLE);
			getMoves().show(FireShow.DEATH, posX, posY, posZ);
			sound("dying", 5.0F, 1.0F);
		}
		if (dying == FireRules.DIE_BURST){
			sound("burst", 5.0F, 0.8F);
			sound("phoenix", 5.0F, 1.0F);
		}
		if (dying >= FireRules.DIE_END){
			deathTime = 19;
			super.onDeathUpdate();
		}
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound compound){
		super.writeEntityToNBT(compound);
		compound.setByte("FireStage", stage());
		compound.setInteger("FireOuts", outs);
		compound.setFloat("FireHeat", heat);
		arena.write(compound);
	}

	/** One saved before this, or put in the world by a command, is already up. */
	@Override
	public void readEntityFromNBT(NBTTagCompound compound){
		super.readEntityFromNBT(compound);
		byte stage = compound.hasKey("FireStage") ? compound.getByte("FireStage") : STAGE_WHOLE;
		dataWatcher.updateObject(STAGE, stage);
		outs = compound.getInteger("FireOuts");
		// saved while he was out: he is lit again
		setHeat(compound.getFloat("FireHeat") > 0 ? compound.getFloat("FireHeat") : FireRules.HEAT_MOST);
		arena.read(compound);
		currentAction = stage == STAGE_RISING ? BossActions.RISING : BossActions.IDLE;
	}

	@Override
	public boolean isInRangeToRenderDist(double distanceSq){
		return distanceSq < 16384.0D;
	}

	@Override
	protected String getHurtSound(){
		return "arsmagica2:mob.fireguardian.hit";
	}

	@Override
	protected String getDeathSound(){
		return "arsmagica2:mob.fireguardian.death";
	}

	@Override
	protected String getLivingSound(){
		return "arsmagica2:mob.fireguardian.idle";
	}

	@Override
	public String getAttackSound(){
		return "arsmagica2:mob.fireguardian.attack";
	}

	@Override
	protected void dropFewItems(boolean par1, int par2){
		if (par1)
			this.entityDropItem(new ItemStack(ItemsCommonProxy.rune, 1, ItemsCommonProxy.rune.META_INF_ORB_RED), 0.0f);

		int i = rand.nextInt(4);

		for (int j = 0; j < i; j++){
			this.entityDropItem(new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_FIRE), 0.0f);
		}

		i = rand.nextInt(10);

		if (i < 3 && par1){
			this.entityDropItem(ItemsCommonProxy.fireEarsEnchanted.copy(), 0.0f);
		}
	}
}

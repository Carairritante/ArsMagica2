package am2.bosses;

import am2.bosses.ai.EntityAIAirMoves;
import am2.bosses.ai.EntityAIDispel;
import am2.bosses.air.AirMoves;
import am2.bosses.air.AirRules;
import am2.bosses.air.AirShow;
import am2.bosses.earth.EarthShow;
import am2.bosses.magic.BossArena;
import am2.bosses.magic.IArenaBoss;
import am2.bosses.magic.SpellElement;
import am2.damage.DamageSourceLightning;
import am2.damage.DamageSources;
import am2.items.ItemsCommonProxy;
import am2.network.AMNetHandler;
import am2.playerextensions.ExtendedProperties;
import am2.worldgen.orathion.OrathionRealm;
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
 * The Air Guardian: a being of wind that guards the place it was called to, high above the clouds. What it does takes
 * concentration, and its wings show how much is left: each blow costs a feather, lightning three, and without feathers
 * it falls. The moves are in AirMoves; how it looks is drawn by am2.client.guardian.
 */
public class EntityAirGuardian extends AM2Boss implements IArenaBoss{
	/** Data watcher: see the values below. */
	private static final int STAGE = 20, FOCUS = 21, ARENA = 23;
	private static final byte STAGE_RISING = 0, STAGE_WHOLE = 1, STAGE_ENRAGED = 2;

	private AirMoves moves;
	private BossArena arena;
	private int dying, focusWait;
	private double driftX, driftZ;
	/** The place it guards. */
	private double[] home;

	/** Client: where the body points, turned smoothly. */
	public float bodyYaw, prevBodyYaw;
	/** Client: the pose it was in when the move changed, kept by its renderer. */
	public Object look;

	public EntityAirGuardian(World par1World){
		super(par1World);
		this.setSize(1.3f, 3.3f);
		this.ignoreFrustumCheck = true;
		this.currentAction = BossActions.RISING;
	}

	@Override
	protected void entityInit(){
		super.entityInit();
		this.dataWatcher.addObject(STAGE, STAGE_RISING);
		this.dataWatcher.addObject(FOCUS, (byte)AirRules.FOCUS);
		this.arena = new BossArena(this, ARENA);
	}

	@Override
	protected void initSpecificAI(){
		this.tasks.addTask(1, new EntityAIDispel(this));
		this.tasks.addTask(2, new EntityAIAirMoves(this));
	}

	@Override
	protected void applyEntityAttributes(){
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(260D);
	}

	public AirMoves getMoves(){
		if (moves == null) moves = new AirMoves(this);
		return moves;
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

	/** Nothing hurts it while it appears or changes, nor where nobody can see it. */
	private boolean untouchable(){
		return currentAction == BossActions.RISING || currentAction == BossActions.ENRAGING || aloft();
	}

	/** Out of sight, before it dives. */
	public boolean aloft(){
		return currentAction == BossActions.LEAPING && ticksInCurrentAction >= AirRules.DIVE_UP && ticksInCurrentAction < AirRules.DIVE_LAND;
	}

	/** On the ground and open to any magic: staggered, or stuck after its dive. */
	public boolean grounded(){
		return currentAction == BossActions.STAGGERED || currentAction == BossActions.LEAPING && ticksInCurrentAction >= AirRules.DIVE_LAND;
	}

	// ---------------------------------------------------------------- the place it guards

	private double[] home(){
		return home == null ? new double[]{posX, posY, posZ} : home;
	}

	public double homeX(){
		return home()[0];
	}

	public double homeY(){
		return home()[1];
	}

	public double homeZ(){
		return home()[2];
	}

	/** The top of the ground below it, or where it guards when there is only sky. */
	public double floor(){
		double base = arena.isOpen() ? arena.y() : homeY(), found = EarthShow.ground(worldObj, posX, posY, posZ, 2, 16);
		return found < posY - 0.01D || EarthShow.solid(worldObj, MathHelper.floor_double(posX), MathHelper.floor_double(found - 0.5D), MathHelper.floor_double(posZ)) ? found : base;
	}

	/** How high it wants to be now. */
	private double height(){
		double floor = floor();
		if (grounded() || getHealth() <= 0) return floor;
		if (currentAction == BossActions.DOMAIN) return ticksInCurrentAction > 8 && ticksInCurrentAction < AirRules.EYE_STOP ? (arena.isOpen() ? arena.y() : homeY()) + AirRules.EYE_HIGH : floor + 0.4D;
		EntityLivingBase target = getAttackTarget();
		// it follows whoever flies
		if (target != null && target.posY > floor + 5.0D && !target.onGround && currentAction == BossActions.IDLE) return Math.min(floor + 14.0D, target.posY - 1.0D);
		return floor + 0.4D;
	}

	// ---------------------------------------------------------------- its concentration

	/** Feathers left on its wings. */
	public int getFocus(){
		return dataWatcher.getWatchableObjectByte(FOCUS);
	}

	public void focus(int left){
		dataWatcher.updateObject(FOCUS, (byte)Math.max(0, Math.min(AirRules.FOCUS, left)));
	}

	/** A blow costs it feathers. True when it was the last one. */
	private boolean lose(int count){
		int before = getFocus();
		if (before <= 0) return false;
		focus(before - count);
		focusWait = AirRules.FOCUS_BACK;
		AirShow.send(this, AirShow.FOCUS, posX, posY, posZ, getFocus(), Math.min(before, count));
		sound("feather", 2.2F, 1.3F - 0.06F * getFocus());
		return getFocus() <= 0;
	}

	/** Without a feather left it falls, and the wind that kept magic away from it is gone. */
	public void stagger(){
		getMoves().broken();
		setCurrentAction(BossActions.STAGGERED);
		AirShow.send(this, AirShow.STAGGER, posX, posY, posZ);
		worldObj.playSoundAtEntity(this, "arsmagica2:guardian.arcane.shatter", 4.0F, 1.25F);
	}

	private void sound(String name, float volume, float pitch){
		worldObj.playSoundAtEntity(this, "arsmagica2:guardian.air." + name, volume, pitch);
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount){
		Entity by = source.getSourceOfDamage();
		SpellElement element = SpellElement.of(source);
		boolean absolute = source.canHarmInCreative() || by instanceof EntityPlayer && ((EntityPlayer)by).capabilities.isCreativeMode && element == SpellElement.NONE;
		if (by == this || source.getEntity() == this) return false;
		if (untouchable() && !absolute) return false;
		if (worldObj.isRemote || absolute || getHealth() <= 0 || by == null && source.getEntity() == null) return super.attackEntityFrom(source, amount);
		if (!arena.holds(source.getEntity() == null ? by : source.getEntity())) return false;
		if (hurtResistantTime > maxHurtResistantTime / 2.0F) return false;
		// it is made of this
		if (element == SpellElement.WIND) return false;
		boolean hurt = super.attackEntityFrom(source, amount);
		if (!hurt || getHealth() <= 0 || currentAction == BossActions.STAGGERED) return hurt;
		if (lose(AirRules.costs(element == SpellElement.LIGHTNING, AirRules.held(currentAction)))) stagger();
		return true;
	}

	/** One of its own whirlwinds came back. */
	public void struckByHisOwn(EntityLivingBase by){
		if (by == null || untouchable() || getHealth() <= 0) return;
		hurtResistantTime = 0;
		// the wind does not hurt it, but it is thrown off balance
		if (super.attackEntityFrom(DamageSources.causeEntityPhysicalDamage(by), 4.0F) && getHealth() > 0 && currentAction != BossActions.STAGGERED && lose(2)) stagger();
	}

	/** The wind around it scatters half of any magic, but lightning runs through it. */
	@Override
	protected float modifyDamageAmount(DamageSource source, float damageAmt){
		if (source instanceof DamageSourceLightning) damageAmt *= 2;
		else if (source.isMagicDamage() && !grounded()) damageAmt /= 2;
		return currentAction == BossActions.STAGGERED ? damageAmt * AirRules.OPEN : damageAmt;
	}

	// ---------------------------------------------------------------- living

	/** Server: the move is over. */
	public void finish(){
		if (stage() == STAGE_RISING) dataWatcher.updateObject(STAGE, STAGE_WHOLE);
		if (currentAction == BossActions.STAGGERED) focus(AirRules.FOCUS);
		drift(0, 0);
		setCurrentAction(BossActions.IDLE);
	}

	/** Turns toward a point, at most this many degrees. */
	public void turnTo(double x, double z, float most){
		double dx = x - posX, dz = z - posZ;
		if (dx * dx + dz * dz < 0.04D) return;
		float want = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
		rotationYaw += MathHelper.clamp_float(MathHelper.wrapAngleTo180_float(want - rotationYaw), -most, most);
		renderYawOffset = rotationYawHead = rotationYaw;
	}

	/** Floats this way until told otherwise. */
	public void drift(double x, double z){
		driftX = x;
		driftZ = z;
	}

	@Override
	protected boolean isMovementBlocked(){
		return super.isMovementBlocked() || currentAction != BossActions.IDLE && currentAction != BossActions.CASTING;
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

	/** It flies: the ground is only what it floats over. */
	private void fly(){
		motionX += (driftX - motionX) * 0.35D;
		motionZ += (driftZ - motionZ) * 0.35D;
		double most = grounded() ? 0.9D : 0.42D;
		motionY = MathHelper.clamp_double((height() - posY) * 0.22D, -most, 0.42D);
		fallDistance = 0;
		if (!getMoves().within(posX + driftX * 4, posZ + driftZ * 4)){
			double dx = homeOrArenaX() - posX, dz = homeOrArenaZ() - posZ, d = Math.max(1, Math.hypot(dx, dz));
			motionX = dx / d * 0.15D;
			motionZ = dz / d * 0.15D;
		}
	}

	private double homeOrArenaX(){
		return arena.isOpen() ? arena.x() : homeX();
	}

	private double homeOrArenaZ(){
		return arena.isOpen() ? arena.z() : homeZ();
	}

	@Override
	public void onUpdate(){
		if (home == null && !worldObj.isRemote){
			home = new double[]{posX, posY, posZ};
		}
		if (!worldObj.isRemote) fly();
		super.onUpdate();
		if (worldObj.isRemote){
			// whoever comes near later was not told what it is doing, but the watcher says that it is up
			if (currentAction == BossActions.RISING && stage() != STAGE_RISING) currentAction = BossActions.IDLE;
			if (getHealth() <= 0) dying++;
			prevBodyYaw = bodyYaw;
			float want = MathHelper.wrapAngleTo180_float(rotationYaw - bodyYaw);
			bodyYaw += ticksExisted < 3 ? want : MathHelper.clamp_float(want * 0.5F, -40.0F, 40.0F);
			return;
		}
		if (isDead || getHealth() <= 0) return;
		if (posY < AirRules.LOWEST && !arena.isOpen() && !OrathionRealm.isRealm(worldObj)){
			AirShow.send(this, AirShow.GONE, posX, posY, posZ);
			setDead();
			return;
		}
		if (currentAction == BossActions.STAGGERED) hurtResistantTime = Math.min(hurtResistantTime, maxHurtResistantTime / 2 + AirRules.PAUSE_OPEN);
		else if (getFocus() < AirRules.FOCUS && --focusWait <= 0){
			// left alone, it finds its concentration again
			focus(getFocus() + 1);
			focusWait = 12;
		}
		if (stage() == STAGE_WHOLE && getHealth() <= getMaxHealth() / 2.0F && !aloft()){
			dataWatcher.updateObject(STAGE, STAGE_ENRAGED);
			getMoves().broken();
			getMoves().begin(BossActions.ENRAGING, getAttackTarget());
		}
		arena.tick();
		getMoves().tick();
	}

	@Override
	public boolean canBePushed(){
		return currentAction == BossActions.IDLE;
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
		ExtendedProperties.For(p).guardian3 = true;
		ExtendedProperties.For(p).setUpdateFlag(UPD_CURRENT_MANA_FATIGUE);
	}

	/** It takes its time to die: the feathers leave it one by one, and then the wind takes what is left. */
	@Override
	protected void onDeathUpdate(){
		motionX = motionZ = 0;
		if (worldObj.isRemote) return;
		dying++;
		if (dying == 1){
			drift(0, 0);
			getMoves().broken();
			getMoves().clear();
			setCurrentAction(BossActions.IDLE);
			AirShow.send(this, AirShow.DEATH, posX, floor(), posZ);
			sound("dying", 5.0F, 1.0F);
		}
		if (dying >= 20 && dying < 68 && (dying - 20) % 6 == 0) sound("feather", 2.0F, 1.3F - 0.06F * ((dying - 20) / 6));
		if (dying == AirRules.DIE_BURST) sound("open", 5.0F, 1.2F);
		if (dying >= AirRules.DIE_END){
			deathTime = 19;
			super.onDeathUpdate();
		}
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound compound){
		super.writeEntityToNBT(compound);
		compound.setByte("AirStage", stage());
		compound.setByte("AirFocus", (byte)getFocus());
		compound.setDouble("AirHomeX", homeX());
		compound.setDouble("AirHomeY", homeY());
		compound.setDouble("AirHomeZ", homeZ());
		arena.write(compound);
	}

	/** One saved before this, or put in the world by a command, is already up. */
	@Override
	public void readEntityFromNBT(NBTTagCompound compound){
		super.readEntityFromNBT(compound);
		byte stage = compound.hasKey("AirStage") ? compound.getByte("AirStage") : STAGE_WHOLE;
		dataWatcher.updateObject(STAGE, stage);
		if (compound.hasKey("AirFocus")) focus(Math.max(1, compound.getByte("AirFocus")));
		if (compound.hasKey("AirHomeX")) home = new double[]{compound.getDouble("AirHomeX"), compound.getDouble("AirHomeY"), compound.getDouble("AirHomeZ")};
		arena.read(compound);
		currentAction = stage == STAGE_RISING ? BossActions.RISING : BossActions.IDLE;
	}

	@Override
	public boolean isInRangeToRenderDist(double distanceSq){
		return distanceSq < 16384.0D;
	}

	@Override
	public int getTotalArmorValue(){
		return 14;
	}

	@Override
	protected void dropFewItems(boolean par1, int par2){
		if (par1)
			this.entityDropItem(new ItemStack(ItemsCommonProxy.rune, 1 + rand.nextInt(3), ItemsCommonProxy.rune.META_INF_ORB_GREEN), 0.0f);

		int i = rand.nextInt(4);

		for (int j = 0; j < i; j++){
			this.entityDropItem(new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_AIR), 0.0f);
		}

		i = rand.nextInt(10);

		if (i < 3 && par1){
			this.entityDropItem(ItemsCommonProxy.airSledEnchanted.copy(), 0.0f);
		}
	}

	@Override
	protected String getHurtSound(){
		return "arsmagica2:guardian.air.feather";
	}

	@Override
	protected String getDeathSound(){
		return null; // its scene has its own sound
	}

	@Override
	protected String getLivingSound(){
		return "arsmagica2:guardian.air.gust";
	}

	@Override
	public String getAttackSound(){
		return "arsmagica2:guardian.air.gust";
	}
}

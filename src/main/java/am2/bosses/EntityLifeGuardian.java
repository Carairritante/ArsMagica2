package am2.bosses;

import am2.bosses.ai.EntityAIDispel;
import am2.bosses.ai.EntityAILifeMoves;
import am2.bosses.earth.EarthShow;
import am2.bosses.life.LifeMoves;
import am2.bosses.life.LifeRules;
import am2.bosses.life.LifeShow;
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
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import static am2.playerextensions.ExtendedProperties.UPD_CURRENT_MANA_FATIGUE;

/**
 * The Life Guardian: a seed that hardly ever fights alone. It calls children and ties their lives to its own: what
 * strikes it, they take. When the last one falls its heart is open; when it opens by itself, to heal, anyone can reach
 * it. The moves are in LifeMoves; how it looks is drawn by am2.client.guardian.
 */
public class EntityLifeGuardian extends AM2Boss implements IArenaBoss{
	/** Data watcher: how many children, see the values below, the barrier, and the ids of whoever is tied to it. */
	private static final int DATA_MINION_COUNT = 20, STAGE = 21, ARENA = 22, THREADS = 23;
	private static final byte STAGE_RISING = 0, STAGE_WHOLE = 1, STAGE_ENRAGED = 2;

	private LifeMoves moves;
	private BossArena arena;
	private int dying;
	private double driftX, driftZ;

	/** Client: where the body points, turned smoothly. */
	public float bodyYaw, prevBodyYaw;
	/** Client: the pose it was in when the move changed, kept by its renderer. */
	public Object look;

	public EntityLifeGuardian(World par1World){
		super(par1World);
		this.setSize(2.2F, 4.2F);
		this.ignoreFrustumCheck = true;
		this.currentAction = BossActions.RISING;
	}

	@Override
	protected void entityInit(){
		super.entityInit();
		this.dataWatcher.addObject(DATA_MINION_COUNT, 0);
		this.dataWatcher.addObject(STAGE, STAGE_RISING);
		this.arena = new BossArena(this, ARENA);
		this.dataWatcher.addObject(THREADS, "");
	}

	@Override
	protected void initSpecificAI(){
		this.tasks.addTask(1, new EntityAIDispel(this));
		this.tasks.addTask(2, new EntityAILifeMoves(this));
	}

	@Override
	protected void applyEntityAttributes(){
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(240D);
	}

	public LifeMoves getMoves(){
		if (moves == null) moves = new LifeMoves(this);
		return moves;
	}

	@Override
	public BossArena getArena(){
		return arena;
	}

	/** The place where it was called stays as it was. */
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

	public int getNumMinions(){
		return this.dataWatcher.getWatchableObjectInt(DATA_MINION_COUNT);
	}

	/** Server: how many children it has, and the ids of those tied to it now, with a space between them. */
	public void setThreads(int children, String ids){
		dataWatcher.updateObject(DATA_MINION_COUNT, children);
		dataWatcher.updateObject(THREADS, ids);
	}

	public String getThreads(){
		return dataWatcher.getWatchableObjectString(THREADS);
	}

	/** Nothing hurts it while it appears or changes. */
	private boolean untouchable(){
		return currentAction == BossActions.RISING || currentAction == BossActions.ENRAGING;
	}

	public boolean canBeStaggered(){
		return !untouchable() && currentAction != BossActions.STAGGERED && getHealth() > 0;
	}

	/** Its heart is open: struck harder, and more often. */
	public void stagger(){
		if (!canBeStaggered()) return;
		setCurrentAction(BossActions.STAGGERED);
		sound("stagger", 4.0F, 1.0F);
	}

	private void sound(String name, float volume, float pitch){
		worldObj.playSoundAtEntity(this, "arsmagica2:guardian.life." + name, volume, pitch);
	}

	// ---------------------------------------------------------------- what strikes it

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount){
		Entity by = source.getSourceOfDamage();
		boolean absolute = source.canHarmInCreative() || by instanceof EntityPlayer && ((EntityPlayer)by).capabilities.isCreativeMode && SpellElement.of(source) == SpellElement.NONE;
		if (by == this) return false;
		if (untouchable() && !absolute) return false;
		if (worldObj.isRemote || absolute || getHealth() <= 0 || by == null && source.getEntity() == null) return super.attackEntityFrom(source, amount);
		if (!arena.holds(source.getEntity() == null ? by : source.getEntity())) return false;
		SpellElement element = SpellElement.of(source);
		if (element == SpellElement.HOLY){
			// its own element feeds it
			heal(3.0F);
			return false;
		}
		boolean open = currentAction == BossActions.STAGGERED || getMoves().heartBare();
		if (!open && getMoves().shielded()){
			getMoves().pass(source, amount);
			return false;
		}
		if (!super.attackEntityFrom(source, amount)) return false;
		if (getHealth() > 0) getMoves().wounded(LifeRules.harm(element));
		return true;
	}

	/** One of its own seeds came back. */
	public void struckByItsOwn(EntityLivingBase by, float damage){
		if (untouchable() || getHealth() <= 0) return;
		hurtResistantTime = 0;
		super.attackEntityFrom(DamageSources.causeEntityMagicDamage(by), damage);
	}

	@Override
	protected float modifyDamageAmount(DamageSource source, float damageAmt){
		return currentAction == BossActions.STAGGERED ? damageAmt * LifeRules.OPEN : damageAmt;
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

	/** Floats this way until told otherwise. */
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
			// whoever comes near later was not told what it is doing, but the watcher says that it is up
			if (currentAction == BossActions.RISING && stage() != STAGE_RISING) currentAction = BossActions.IDLE;
			if (getHealth() <= 0) dying++;
			prevBodyYaw = bodyYaw;
			float want = MathHelper.wrapAngleTo180_float(rotationYaw - bodyYaw);
			bodyYaw += ticksExisted < 3 ? want : MathHelper.clamp_float(want * 0.4F, -20.0F, 20.0F);
			return;
		}
		if (isDead || getHealth() <= 0) return;
		int guard = maxHurtResistantTime / 2 + (currentAction == BossActions.STAGGERED ? LifeRules.PAUSE_OPEN : LifeRules.PAUSE);
		if (hurtResistantTime > guard) hurtResistantTime = guard;
		if (ticksExisted % 40 == 0 && currentAction != BossActions.STAGGERED) heal(2.0F);
		if (stage() == STAGE_WHOLE && getHealth() <= getMaxHealth() / 2.0F){
			dataWatcher.updateObject(STAGE, STAGE_ENRAGED);
			getMoves().begin(BossActions.ENRAGING, getAttackTarget());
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
	public void onDeath(DamageSource src)
	{
		super.onDeath(src);
		if (src.getEntity() != null && src.getEntity() instanceof EntityPlayer) {
			EntityPlayer p = (EntityPlayer)src.getEntity();
			if (!worldObj.isRemote){
				ExtendedProperties.For(p).guardian5 = true;
				ExtendedProperties.For(p).setUpdateFlag(UPD_CURRENT_MANA_FATIGUE);
			}
		}
	}

	/** It takes its time to die: its heart slows down, the seed falls, and a tree of light grows out of it and flowers. */
	@Override
	protected void onDeathUpdate(){
		motionX = motionZ = 0;
		if (worldObj.isRemote) return;
		dying++;
		if (dying == 1){
			getMoves().clear();
			setCurrentAction(BossActions.IDLE);
			LifeShow.send(this, LifeShow.DEATH, posX, EarthShow.ground(worldObj, posX, posY, posZ, 2, 6), posZ);
			sound("dying", 5.0F, 1.0F);
		}
		if (dying == LifeRules.DIE_BURST) sound("open", 5.0F, 1.15F);
		if (dying >= LifeRules.DIE_END){
			deathTime = 19;
			super.onDeathUpdate();
		}
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound compound){
		super.writeEntityToNBT(compound);
		compound.setByte("LifeStage", stage());
		arena.write(compound);
	}

	/** One saved before this, or put in the world by a command, is already up. */
	@Override
	public void readEntityFromNBT(NBTTagCompound compound){
		super.readEntityFromNBT(compound);
		byte stage = compound.hasKey("LifeStage") ? compound.getByte("LifeStage") : STAGE_WHOLE;
		dataWatcher.updateObject(STAGE, stage);
		arena.read(compound);
		currentAction = stage == STAGE_RISING ? BossActions.RISING : BossActions.IDLE;
	}

	@Override
	public boolean isInRangeToRenderDist(double distanceSq){
		return distanceSq < 16384.0D;
	}

	@Override
	protected String getHurtSound(){
		return "arsmagica2:mob.lifeguardian.hit";
	}

	@Override
	protected String getDeathSound(){
		return "arsmagica2:mob.lifeguardian.death";
	}

	@Override
	protected String getLivingSound(){
		return "arsmagica2:mob.lifeguardian.idle";
	}

	@Override
	public String getAttackSound(){
		return "arsmagica2:mob.lifeguardian.heal";
	}

	@Override
	protected void dropFewItems(boolean par1, int par2){
		if (par1)
			this.entityDropItem(new ItemStack(ItemsCommonProxy.rune, 1 + rand.nextInt(3), ItemsCommonProxy.rune.META_INF_ORB_GREEN), 0.0f);

		int i = rand.nextInt(4);

		for (int j = 0; j < i; j++){
			this.entityDropItem(new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_LIFE), 0.0f);
		}

		i = rand.nextInt(10);

		if (i < 3 && par1){
			this.entityDropItem(ItemsCommonProxy.lifeWardEnchanted.copy(), 0.0f);
		}
	}

	@Override
	public float getEyeHeight(){
		return 2.5f;
	}
}

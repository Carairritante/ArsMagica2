package am2.bosses;

import am2.api.spell.enums.Affinity;
import am2.bosses.ai.EntityAIArcaneMoves;
import am2.bosses.ai.EntityAIDispel;
import am2.bosses.arcane.ArcaneMoves;
import am2.bosses.arcane.ArcaneRules;
import am2.bosses.arcane.ArcaneShow;
import am2.bosses.earth.EarthShow;
import am2.bosses.magic.BossArena;
import am2.bosses.magic.IArenaBoss;
import am2.bosses.magic.SpellElement;
import am2.damage.DamageSources;
import am2.items.ItemsCommonProxy;
import am2.network.AMNetHandler;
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

import java.util.EnumMap;
import java.util.Map;


/**
 * The Arcane Guardian: a duel of spells. He wears a ward of one element, which its opposites break and its own feeds;
 * he waits for a spell to swallow it; he hides among reflections, and at half of his life he shuts whoever fights him
 * into his library. The moves are in ArcaneMoves; how he looks is drawn by am2.client.guardian.
 */
public class EntityArcaneGuardian extends AM2Boss implements IArenaBoss{
	/** Data watcher: see the values below. */
	private static final int STAGE = 20, WARD = 21, ILLUSION = 22, ARENA = 23;
	private static final byte STAGE_RISING = 0, STAGE_WHOLE = 1, STAGE_ENRAGED = 2;

	private ArcaneMoves moves;
	private BossArena arena;
	private int dying, wardWait;
	private EntityArcaneGuardian original;
	private double driftX, driftZ;
	/** Client: where he comes out of the air, and when. */
	private double[] slit;
	private int slitIn;
	/** Blows taken of each element since the last ward. */
	private Map<Affinity, Integer> taken;
	private Affinity broken = Affinity.NONE;

	/** Client: where the body points, turned smoothly. */
	public float bodyYaw, prevBodyYaw;
	/** Client: the pose he was in when the move changed, kept by his renderer. */
	public Object look;

	public EntityArcaneGuardian(World par1World){
		super(par1World);
		this.setSize(1.5f, 3.6f);
		this.ignoreFrustumCheck = true;
		this.currentAction = BossActions.RISING;
	}

	@Override
	protected void entityInit(){
		super.entityInit();
		this.dataWatcher.addObject(STAGE, STAGE_RISING);
		this.dataWatcher.addObject(WARD, 0);
		this.dataWatcher.addObject(ILLUSION, (byte)0);
		this.arena = new BossArena(this, ARENA);
	}

	@Override
	protected void initSpecificAI(){
		this.tasks.addTask(1, new EntityAIDispel(this));
		this.tasks.addTask(2, new EntityAIArcaneMoves(this));
	}

	@Override
	protected void applyEntityAttributes(){
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(150D);
	}

	public ArcaneMoves getMoves(){
		if (moves == null) moves = new ArcaneMoves(this);
		return moves;
	}

	@Override
	public BossArena getArena(){
		return arena;
	}

	/** The place of his ritual stays as it was. */
	@Override
	protected boolean breaksBlocks(){
		return !isIllusion() && !arena.isOpen();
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

	/** What can be hit of him: his own box is as thin as a player's. */
	public AxisAlignedBB body(){
		return parts[0].boundingBox;
	}

	// ---------------------------------------------------------------- the ward

	/** The element of his ward, NONE when it is down. */
	public Affinity getWard(){
		return wardLeft() <= 0 ? Affinity.NONE : Affinity.getByID(dataWatcher.getWatchableObjectInt(WARD) & 255);
	}

	public int wardLeft(){
		return dataWatcher.getWatchableObjectInt(WARD) >> 8;
	}

	private void ward(Affinity element, int left){
		dataWatcher.updateObject(WARD, element.ID | left << 8);
	}

	public void raiseWard(Affinity element){
		ward(element, ArcaneRules.WARD_FULL);
		if (taken != null) taken.clear();
		amShow(ArcaneShow.WARD, element, ArcaneRules.WARD_FULL);
		sound("seal", 2.5F, 1.25F);
	}

	private void amShow(int kind, Affinity element, int left){
		EarthShow.send(this, kind, posX, posY, posZ, element.ID, left);
	}

	private void sound(String name, float volume, float pitch){
		worldObj.playSoundAtEntity(this, "arsmagica2:guardian.arcane." + name, volume, pitch);
	}

	/** The element of a blow; null when it is not a spell. */
	private static Affinity element(DamageSource source){
		switch (SpellElement.of(source)){
		case FIRE: return Affinity.FIRE;
		case FROST: return Affinity.ICE;
		case LIGHTNING: return Affinity.LIGHTNING;
		case WIND: return Affinity.AIR;
		case WATER: return Affinity.WATER;
		case EARTH: return Affinity.EARTH;
		case HOLY: return Affinity.LIFE;
		case DARK: return Affinity.ENDER;
		case ARCANE: return Affinity.ARCANE;
		default: return null;
		}
	}

	/** Ward down, defences down: struck harder, and more often. */
	public void stagger(){
		getMoves().found();
		getMoves().shatterDomain();
		if (getWard() != Affinity.NONE){
			broken = getWard();
			amShow(ArcaneShow.WARD, broken, 0);
		}
		ward(Affinity.NONE, 0);
		wardWait = ArcaneRules.WARD_AGAIN;
		setCurrentAction(BossActions.STAGGERED);
		sound("stagger", 3.0F, 1.0F);
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount){
		Entity by = source.getSourceOfDamage();
		boolean absolute = source.canHarmInCreative() || by instanceof EntityPlayer && ((EntityPlayer)by).capabilities.isCreativeMode && element(source) == null;
		if (by == this || by instanceof EntityArcaneGuardian) return false;
		if (isIllusion()) return !worldObj.isRemote && !absolute ? pop(source) : super.attackEntityFrom(source, amount);
		if (untouchable() && !absolute) return false;
		if (worldObj.isRemote || absolute || getHealth() <= 0 || by == null && source.getEntity() == null) return super.attackEntityFrom(source, amount);
		if (!arena.holds(source.getEntity() == null ? by : source.getEntity())) return false;
		boolean open = currentAction == BossActions.STAGGERED;
		if (hurtResistantTime > maxHurtResistantTime / 2.0F) return false;
		Affinity element = element(source);
		if (element == null && !source.isProjectile() && getMoves().pierced()) open = true;
		if (getMoves().found() && currentAction != BossActions.STAGGERED){
			stagger();
			open = true;
		}
		amount = Math.min(7.0F, amount);
		Affinity ward = getWard();
		if (open) return super.attackEntityFrom(source, amount);
		if (element == null){
			boolean hurt = super.attackEntityFrom(source, amount * (ward == Affinity.NONE ? 1.0F : ArcaneRules.WARD_BLADE));
			if (ward != Affinity.NONE) repel(by);
			return hurt;
		}
		if (taken == null) taken = new EnumMap<Affinity, Integer>(Affinity.class);
		taken.put(element, (taken.containsKey(element) ? taken.get(element) : 0) + 1);
		if (element == ward){
			// its own element feeds it
			heal(3.0F);
			hurtResistantTime = 30;
			amShow(ArcaneShow.DRANK, ward, wardLeft());
			sound("drank", 2.5F, 1.0F);
			return false;
		}
		getMoves().struckBySpell();
		if (currentAction == BossActions.STAGGERED) return super.attackEntityFrom(source, amount);
		if (ward == Affinity.NONE) return super.attackEntityFrom(source, amount);
		boolean weak = ArcaneRules.breaks(ward, element);
		int left = ArcaneRules.worn(wardLeft(), ward, element);
		boolean hurt = super.attackEntityFrom(source, amount * (weak ? 1.0F : ArcaneRules.WARD_SPELL));
		if (getHealth() <= 0) return hurt;
		if (left > 0){
			ward(ward, left);
			amShow(ArcaneShow.WARD, ward, left);
			sound("crack", 2.0F, weak ? 0.9F : 1.3F);
		}else{
			sound("shatter", 4.0F, 1.0F);
			stagger();
		}
		return hurt;
	}

	/** One of his own lances came back. */
	public void struckByHisOwn(EntityLivingBase by, float damage){
		if (by == null || untouchable()) return;
		hurtResistantTime = 0;
		attackEntityFrom(DamageSources.causeEntityPhysicalDamage(by), 0.01F);
		if (getHealth() <= 0) return;
		setHealth(Math.max(1.0F, getHealth() - damage));
		if (getWard() == Affinity.NONE) return;
		int left = wardLeft() - 1;
		if (left > 0){
			ward(getWard(), left);
			amShow(ArcaneShow.WARD, getWard(), left);
		}else stagger();
	}

	/** The sigil throws back whoever comes close enough to strike with a blade. */
	private void repel(Entity by){
		if (!(by instanceof EntityLivingBase) || getDistanceSqToEntity(by) > 16.0D) return;
		double dx = by.posX - posX, dz = by.posZ - posZ, length = Math.max(0.3D, Math.hypot(dx, dz)), speed = 1.2D;
		if (by instanceof EntityPlayer) AMNetHandler.INSTANCE.sendVelocityAddPacket(worldObj, (EntityLivingBase)by, dx / length * speed, 0.325D, dz / length * speed);
		else by.addVelocity(dx / length * speed, 0.325D, dz / length * speed);
		amShow(ArcaneShow.WARD, getWard(), wardLeft());
		sound("crack", 2.0F, 1.5F);
	}

	@Override
	protected float modifyDamageAmount(DamageSource source, float damageAmt){
		// what opens him was already counted, and AM2Boss cut it at 7
		return currentAction == BossActions.STAGGERED ? damageAmt * ArcaneRules.OPEN : damageAmt;
	}

	// ---------------------------------------------------------------- reflections

	public boolean isIllusion(){
		return dataWatcher.getWatchableObjectByte(ILLUSION) != 0;
	}

	/** Makes this one a reflection of another. */
	public void reflect(EntityArcaneGuardian of){
		original = of;
		dataWatcher.updateObject(ILLUSION, (byte)1);
		dataWatcher.updateObject(STAGE, of.stage());
		dataWatcher.updateObject(WARD, of.dataWatcher.getWatchableObjectInt(WARD));
		tasks.taskEntries.clear();
		targetTasks.taskEntries.clear();
		currentAction = BossActions.IDLE;
		setHealth(of.getHealth());
	}

	public void vanish(int how){
		if (isDead) return;
		EarthShow.send(this, how, posX, posY, posZ);
		setDead();
	}

	private boolean pop(DamageSource source){
		if (source.getEntity() == null || isDead) return false;
		sound("shatter", 2.5F, 1.4F);
		getMoves().popped(source.getEntity());
		vanish(ArcaneShow.MIRROR_POP);
		return true;
	}

	@Override
	public boolean writeToNBTOptional(NBTTagCompound compound){
		return !isIllusion() && super.writeToNBTOptional(compound);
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

	/** Client: he comes out of a slit in the air there, so many ticks from now, and does not slide over the ground to it. */
	public void comesOut(double x, double y, double z, int in){
		slit = new double[]{x, y, z};
		slitIn = in;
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
		if (currentAction == BossActions.IDLE && !isIllusion() && getWard() == Affinity.NONE) super.knockBack(by, amount, x, z);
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
			if (currentAction == BossActions.RISING && (stage() != STAGE_RISING || isIllusion())) currentAction = BossActions.IDLE;
			if (getHealth() <= 0) dying++;
			if (slit != null && --slitIn <= 0){
				setPosition(slit[0], slit[1], slit[2]);
				prevPosX = lastTickPosX = posX;
				prevPosY = lastTickPosY = posY;
				prevPosZ = lastTickPosZ = posZ;
				newPosRotationIncrements = 0;
				slit = null;
				slitIn = 8;
			}
			prevBodyYaw = bodyYaw;
			float want = MathHelper.wrapAngleTo180_float(rotationYaw - bodyYaw);
			bodyYaw += ticksExisted < 3 || slit == null && slitIn > 0 && slitIn-- > 0 ? want : MathHelper.clamp_float(want * 0.5F, -30.0F, 30.0F);
			return;
		}
		if (isDead || getHealth() <= 0) return;
		// a little over a second between two blows that count, less while he is staggered
		int guard = maxHurtResistantTime / 2 + (currentAction == BossActions.STAGGERED ? ArcaneRules.PAUSE_OPEN : ArcaneRules.PAUSE);
		if (hurtResistantTime > guard) hurtResistantTime = guard;
		if (isIllusion() && (original == null || original.isDead || original.getHealth() <= 0)){
			vanish(ArcaneShow.MIRROR_FOUND);
			return;
		}
		if (!isIllusion() && stage() == STAGE_WHOLE && getHealth() <= getMaxHealth() / 2.0F && currentAction != BossActions.VEIL){
			dataWatcher.updateObject(STAGE, STAGE_ENRAGED);
			getMoves().begin(BossActions.ENRAGING, getAttackTarget());
		}
		if (currentAction != BossActions.IDLE && currentAction != BossActions.CASTING) motionX = motionZ = 0;
		if (!isIllusion() && getWard() == Affinity.NONE && stage() != STAGE_RISING && currentAction != BossActions.STAGGERED && currentAction != BossActions.ENRAGING && --wardWait <= 0) raiseWard(ArcaneRules.nextWard(broken, most(), rand.nextDouble()));
		arena.tick();
		getMoves().tick();
	}

	/** What he was struck with the most since the last ward. */
	private Affinity most(){
		Affinity most = Affinity.NONE;
		int count = 0;
		if (taken != null) for (Map.Entry<Affinity, Integer> e : taken.entrySet()) if (e.getValue() > count){
			most = e.getKey();
			count = e.getValue();
		}
		return most;
	}

	@Override
	protected void fall(float par1){
	}

	// ---------------------------------------------------------------- dying

	/** He takes his time to die: his seals break one by one, the book loses its pages, and he goes with them. */
	@Override
	protected void onDeathUpdate(){
		motionX = motionZ = 0;
		if (worldObj.isRemote) return;
		dying++;
		if (dying == 1){
			getMoves().clear();
			setCurrentAction(BossActions.IDLE);
			ward(Affinity.NONE, 0);
			EarthShow.send(this, ArcaneShow.DEATH, posX, posY, posZ);
			sound("dying", 5.0F, 1.0F);
		}
		if (dying == 26 || dying == 46 || dying == 64) sound("shatter", 3.5F, 0.9F + dying * 0.004F);
		if (dying == ArcaneRules.DIE_BURST) sound("open", 5.0F, 0.7F);
		if (dying >= ArcaneRules.DIE_END){
			deathTime = 19;
			super.onDeathUpdate();
		}
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound compound){
		super.writeEntityToNBT(compound);
		compound.setByte("ArcaneStage", stage());
		compound.setInteger("ArcaneWard", dataWatcher.getWatchableObjectInt(WARD));
		arena.write(compound);
	}

	/** One saved before this, or put in the world by a command, is already up. */
	@Override
	public void readEntityFromNBT(NBTTagCompound compound){
		super.readEntityFromNBT(compound);
		byte stage = compound.hasKey("ArcaneStage") ? compound.getByte("ArcaneStage") : STAGE_WHOLE;
		dataWatcher.updateObject(STAGE, stage);
		dataWatcher.updateObject(WARD, compound.getInteger("ArcaneWard"));
		arena.read(compound);
		currentAction = stage == STAGE_RISING ? BossActions.RISING : BossActions.IDLE;
	}

	@Override
	public boolean isInRangeToRenderDist(double distanceSq){
		return distanceSq < 16384.0D;
	}

	@Override
	public int getTotalArmorValue(){
		return 9;
	}

	@Override
	protected void dropFewItems(boolean par1, int par2){
		if (isIllusion()) return;
		if (par1)
			this.entityDropItem(new ItemStack(ItemsCommonProxy.rune, 1 + rand.nextInt(3), ItemsCommonProxy.rune.META_INF_ORB_GREEN), 0.0f);

		int i = rand.nextInt(4);

		for (int j = 0; j < i; j++){
			this.entityDropItem(new ItemStack(ItemsCommonProxy.essence, 1, ItemsCommonProxy.essence.META_ARCANE), 0.0f);
		}

		i = rand.nextInt(10);

		if (i < 3 && par1){
			this.entityDropItem(ItemsCommonProxy.arcaneSpellBookEnchanted.copy(), 0.0f);
		}
	}

	@Override
	protected String getHurtSound(){
		return "arsmagica2:mob.arcaneguardian.hit";
	}

	@Override
	protected String getDeathSound(){
		return "arsmagica2:mob.arcaneguardian.death";
	}

	@Override
	protected String getLivingSound(){
		return "arsmagica2:mob.arcaneguardian.idle";
	}

	@Override
	public String getAttackSound(){
		return "arsmagica2:mob.arcaneguardian.spell";
	}
}

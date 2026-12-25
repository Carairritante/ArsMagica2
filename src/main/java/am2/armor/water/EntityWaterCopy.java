package am2.armor.water;

import am2.bosses.water.WaterShow;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.boss.IBossDisplayData;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

/** A false copy of who wears the Water Orbs. Monsters go for it, and it bursts on them. Bosses are not deceived. */
public class EntityWaterCopy extends EntityLiving{
	private static final int OWNER = 20;
	private int blows;
	private boolean burst;
	private double leapX, leapZ;

	public EntityWaterCopy(World world){
		super(world);
		setSize(0.6F, 1.8F);
		isImmuneToFire = true;
	}

	@Override
	protected void entityInit(){
		super.entityInit();
		dataWatcher.addObject(OWNER, "");
	}

	@Override
	protected void applyEntityAttributes(){
		super.applyEntityAttributes();
		getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(1000);
	}

	void of(EntityPlayer p){
		dataWatcher.updateObject(OWNER, p.getCommandSenderName());
		setCurrentItemOrArmor(0, p.getHeldItem() == null ? null : p.getHeldItem().copy());
	}

	/** Which way it jumps off. Not at once: a client that is told of it while it already moves would keep it out of place. */
	void leap(double x, double z){
		leapX = x;
		leapZ = z;
	}

	/** Who it is a copy of, or null when they are not here. */
	public EntityPlayer owner(){
		return worldObj.getPlayerEntityByName(dataWatcher.getWatchableObjectString(OWNER));
	}

	@Override
	public void onLivingUpdate(){
		updateArmSwingProgress();
		super.onLivingUpdate();
		if (worldObj.isRemote || burst) return;
		if (ticksExisted == 4){
			motionX = leapX;
			motionY = 0.25D;
			motionZ = leapZ;
		}
		EntityPlayer owner = owner();
		if (owner == null || ticksExisted >= TideRules.COPY_LIFE){
			burst(owner);
			return;
		}
		EntityLivingBase nearest = null;
		boolean call = ticksExisted % 5 == 1;
		for (EntityLivingBase e : TideOrbs.near(this, this, TideRules.COPY_CALLS)){
			if (!(e instanceof EntityLiving) || e instanceof IBossDisplayData) continue;
			EntityLiving mob = (EntityLiving)e;
			Entity after = mob.getAttackTarget() != null ? mob.getAttackTarget() : mob instanceof EntityCreature ? ((EntityCreature)mob).getEntityToAttack() : null;
			if (after == owner && call){
				mob.setAttackTarget(this);
				if (mob instanceof EntityCreature) ((EntityCreature)mob).setTarget(this);
				after = this;
			}
			if (after != this) continue;
			if (nearest == null || getDistanceSqToEntity(mob) < getDistanceSqToEntity(nearest)) nearest = mob;
			// many only know how to strike players, so it is told to come, and to strike
			if (call) mob.getNavigator().tryMoveToEntityLiving(this, 1.1D);
			if (ticksExisted % 20 == 11 && getDistanceSqToEntity(mob) < 4.5D){
				mob.swingItem();
				attackEntityFrom(DamageSource.causeMobDamage(mob), 1);
			}
		}
		if (nearest != null){
			rotationYaw = rotationYawHead = renderYawOffset = (float)(Math.toDegrees(Math.atan2(nearest.posZ - posZ, nearest.posX - posX)) - 90);
			if (ticksExisted % 14 == 0) swingItem();
		}
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount){
		if (worldObj.isRemote || burst) return false;
		EntityPlayer owner = owner();
		if (source.canHarmInCreative()){
			setDead();
			return true;
		}
		// one's own blows go through it, and it is not there to choke
		if (source.getEntity() == null || source.getEntity() == owner || ticksExisted < 10 || hurtResistantTime > 0) return false;
		hurtResistantTime = 10;
		hurtTime = maxHurtTime = 10;
		worldObj.setEntityState(this, (byte)2);
		WaterShow.send(this, WaterShow.SPLASH, posX, posY, posZ, 0x4FC3FF, 0);
		if (++blows >= TideRules.COPY_HITS) burst(owner);
		return true;
	}

	private void burst(EntityPlayer owner){
		burst = true;
		WaterShow.send(this, WaterShow.COPY_BURST, posX, posY, posZ);
		worldObj.playSoundAtEntity(this, "arsmagica2:guardian.water.burst", 0.8F, 1.2F);
		if (owner != null) for (EntityLivingBase e : TideOrbs.near(this, this, TideRules.BURST_REACH)){
			if (!TideOrbs.mayHurt(owner, e)) continue;
			TideOrbs.strike(owner, e, TideRules.BURST_HIT);
			e.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 80, 2));
		}
		setDead();
	}

	@Override
	protected boolean isAIEnabled(){
		return true;
	}

	@Override
	protected boolean canDespawn(){
		return false;
	}

	/** It is not kept with the world. */
	@Override
	public boolean writeToNBTOptional(NBTTagCompound tag){
		return false;
	}

	@Override
	public boolean canBeCollidedWith(){
		return !isDead;
	}

	@Override
	protected void collideWithEntity(Entity e){
	}

	@Override
	protected void fall(float distance){
	}

	@Override
	protected String getHurtSound(){
		return null;
	}

	@Override
	protected String getDeathSound(){
		return null;
	}

	@Override
	protected void dropEquipment(boolean byPlayer, int looting){
	}
}

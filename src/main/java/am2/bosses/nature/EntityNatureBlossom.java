package am2.bosses.nature;

import am2.bosses.EntityNatureGuardian;
import am2.bosses.magic.SpellElement;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

/** A flower of the Nature Guardian's garden, with the spirit of a dryad in it. While it stands he heals; cut it down and the dryad is free. */
public class EntityNatureBlossom extends EntityLiving{
	private static final int OWNER = 20;
	private EntityNatureGuardian boss;

	public EntityNatureBlossom(World world){
		super(world);
		setSize(1.5F, 2.4F);
		ignoreFrustumCheck = true;
	}

	@Override
	protected void entityInit(){
		super.entityInit();
		dataWatcher.addObject(OWNER, 0);
	}

	@Override
	protected void applyEntityAttributes(){
		super.applyEntityAttributes();
		getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(14.0D);
		getEntityAttribute(SharedMonsterAttributes.knockbackResistance).setBaseValue(1.0D);
	}

	void sow(EntityNatureGuardian boss){
		this.boss = boss;
		dataWatcher.updateObject(OWNER, boss.getEntityId());
	}

	/** The Guardian it feeds, on either side; null when he is not there. */
	public EntityNatureGuardian feeds(){
		if (boss != null) return boss;
		Entity e = worldObj.getEntityByID(dataWatcher.getWatchableObjectInt(OWNER));
		return e instanceof EntityNatureGuardian ? (EntityNatureGuardian)e : null;
	}

	@Override
	public void onUpdate(){
		super.onUpdate();
		motionX = motionZ = 0;
		if (!worldObj.isRemote && !isDead && (boss == null || boss.isDead || boss.getHealth() <= 0)) wither(false);
	}

	/** It ends: destroyed by somebody, or by itself. */
	void wither(boolean destroyed){
		if (isDead) return;
		NatureShow.send(this, NatureShow.BLOSSOM_END, posX, posY, posZ, destroyed ? 1 : 0);
		worldObj.playSoundAtEntity(this, "arsmagica2:guardian.nature." + (destroyed ? "free" : "leaves"), 2.5F, 1.0F);
		setDead();
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount){
		if (worldObj.isRemote || isDead || source.getEntity() instanceof EntityNatureGuardian) return false;
		if (source.getEntity() == null && !source.canHarmInCreative()) return false;
		if (boss != null && source.getEntity() != null && !boss.getArena().holds(source.getEntity())) return false;
		if (!super.attackEntityFrom(source, amount * NatureRules.force(SpellElement.of(source)))) return false;
		if (getHealth() <= 0) wither(true);
		return true;
	}

	@Override
	protected void updateEntityActionState(){}

	@Override
	public void addPotionEffect(PotionEffect effect){}

	@Override
	public void addVelocity(double x, double y, double z){}

	@Override
	public void knockBack(Entity by, float amount, double x, double z){}

	@Override
	protected void collideWithEntity(Entity e){}

	@Override
	public boolean canBePushed(){
		return false;
	}

	@Override
	protected boolean canDespawn(){
		return false;
	}

	/** It is only of this fight. */
	@Override
	public boolean writeToNBTOptional(NBTTagCompound compound){
		return false;
	}

	@Override
	protected String getHurtSound(){
		return "arsmagica2:guardian.nature.leaves";
	}

	@Override
	protected String getDeathSound(){
		return null;
	}
}

package am2.entities;

import am2.spell.telekinesis.ArcaneHand;
import am2.spell.telekinesis.HandRules;
import am2.spell.telekinesis.Projectiles;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

/**
 * A projectile stopped in the Arcane Hand. The real one is out of the world, so it neither flies, hits nor
 * counts down; this stands in for it and is drawn like it. Thrown, the same projectile goes back into the
 * world; let go, it fizzles. It is never saved: with the server closed there is nothing left to fly.
 */
public class EntityHeldProjectile extends Entity {
	private static final int SHOT = 16, EXTRA = 17, FLAG = 18, ICON = 19, SPELL = 20;

	/** Server: the projectile in the hand, and how fast it was flying. */
	private Entity original;
	private double speed;
	/** Client: where the server last said it is. */
	private double targetX, targetY, targetZ;
	private float targetYaw, targetPitch;
	private int steps;
	/** Client: a likeness for the renderer. */
	private Entity likeness;

	public EntityHeldProjectile(World world){
		super(world);
		setSize(0.5F, 0.5F);
		yOffset = height / 2.0F;
		preventEntitySpawning = false;
	}

	/**
	 * @param original the projectile, still where it was caught
	 * @param extra what its likeness needs: the potion, or the TNT's fuse
	 * @param flag a critical arrow or a blue skull
	 */
	public EntityHeldProjectile(World world, Entity original, HandRules.Shot shot, int extra, boolean flag){
		this(world);
		this.original = original;
		dataWatcher.updateObject(SHOT, (byte)shot.ordinal());
		dataWatcher.updateObject(EXTRA, extra);
		dataWatcher.updateObject(FLAG, (byte)(flag ? 1 : 0));
		fit();
		double x = (original.boundingBox.minX + original.boundingBox.maxX) / 2, y = (original.boundingBox.minY + original.boundingBox.maxY) / 2,
				z = (original.boundingBox.minZ + original.boundingBox.maxZ) / 2;
		setLocationAndAngles(x, y - height / 2.0F, z, original.rotationYaw, original.rotationPitch);
		setPosition(x, y, z);
		prevPosX = lastTickPosX = posX;
		prevPosY = lastTickPosY = posY;
		prevPosZ = lastTickPosZ = posZ;
	}

	@Override
	protected void entityInit(){
		dataWatcher.addObject(SHOT, (byte)0);
		dataWatcher.addObject(EXTRA, 0);
		dataWatcher.addObject(FLAG, (byte)0);
		dataWatcher.addObject(ICON, "");
		dataWatcher.addObjectByDataType(SPELL, 5);
	}

	/** What a caught spell needs beyond the rest: its pace, and what its likeness shows. */
	public void carry(double pace, String icon, ItemStack spell){
		speed = pace;
		dataWatcher.updateObject(ICON, icon == null ? "" : icon);
		if (spell != null) dataWatcher.updateObject(SPELL, spell.copy());
	}

	public double speed(){
		return speed;
	}

	public String icon(){
		return dataWatcher.getWatchableObjectString(ICON);
	}

	/** The spell a caught spell carries, or null. */
	public ItemStack spell(){
		return dataWatcher.getWatchableObjectItemStack(SPELL);
	}

	public HandRules.Shot shot(){
		int ordinal = dataWatcher.getWatchableObjectByte(SHOT);
		HandRules.Shot[] all = HandRules.Shot.values();
		return all[Math.max(0, Math.min(all.length - 1, ordinal))];
	}

	public int extra(){
		return dataWatcher.getWatchableObjectInt(EXTRA);
	}

	public boolean flag(){
		return dataWatcher.getWatchableObjectByte(FLAG) != 0;
	}

	public Entity original(){
		return original;
	}

	public Entity likeness(){
		return likeness;
	}

	public void likeness(Entity entity){
		likeness = entity;
	}

	/** TNT is a whole block; the rest are small. */
	private void fit(){
		float size = shot() == HandRules.Shot.TNT ? 0.98F : 0.5F;
		if (width == size) return;
		setSize(size, size);
		yOffset = height / 2.0F;
		setPosition(posX, posY, posZ);
	}

	/** Turns it to point where the hand aims (the way an arrow in flight is turned). */
	public void point(double[] look){
		rotationYaw = (float)(Math.atan2(look[0], look[2]) * 180.0D / Math.PI);
		rotationPitch = (float)(Math.atan2(look[1], Math.sqrt(look[0] * look[0] + look[2] * look[2])) * 180.0D / Math.PI);
	}

	public boolean inWorld(){
		return !isDead && worldObj.getEntityByID(getEntityId()) == this;
	}

	@Override
	public void onUpdate(){
		prevPosX = posX;
		prevPosY = posY;
		prevPosZ = posZ;
		prevRotationYaw = rotationYaw;
		prevRotationPitch = rotationPitch;
		if (worldObj.isRemote){
			fit();
			if (steps > 0){
				setPosition(posX + (targetX - posX) / steps, posY + (targetY - posY) / steps, posZ + (targetZ - posZ) / steps);
				float turn = net.minecraft.util.MathHelper.wrapAngleTo180_float(targetYaw - rotationYaw);
				rotationYaw += turn / steps;
				rotationPitch += (targetPitch - rotationPitch) / steps;
				steps--;
			}
			return;
		}
		if (original == null || !ArcaneHand.isHeld(this)){
			fizzle();
			return;
		}
		moveEntity(motionX, motionY, motionZ);
	}

	/** Back into the world, flying where the thrower aims; some spells can only be put out. */
	public void throwAt(EntityPlayerMP thrower, double[] look, int velocityModifiers, int colour){
		if (!inWorld() || original == null) return;
		if (!Projectiles.mayReturn(this)){
			thrower.addChatMessage(new ChatComponentTranslation("am2.telekinesis.cannotReturn"));
			fizzle();
			return;
		}
		Projectiles.send(thrower, this, look, velocityModifiers, colour);
		original = null;
		setDead();
	}

	/** Let go: it dies out without doing anything. */
	public void fizzle(){
		if (worldObj.isRemote || isDead) return;
		Projectiles.fizzle(this);
		original = null;
		setDead();
	}

	@Override
	public void setPositionAndRotation2(double x, double y, double z, float yaw, float pitch, int ticks){
		targetX = x;
		targetY = y;
		targetZ = z;
		targetYaw = yaw;
		targetPitch = pitch;
		steps = Math.max(1, ticks);
	}

	@Override
	public boolean canBeCollidedWith(){
		return false;
	}

	@Override
	protected boolean canTriggerWalking(){
		return false;
	}

	@Override
	public boolean attackEntityFrom(DamageSource source, float amount){
		return false;
	}

	@Override
	public void travelToDimension(int dimension){
		// it stays in its world
	}

	@Override
	public boolean writeToNBTOptional(NBTTagCompound tag){
		return false;
	}

	@Override
	public boolean writeMountToNBT(NBTTagCompound tag){
		return false;
	}

	@Override
	protected void writeEntityToNBT(NBTTagCompound tag){
	}

	@Override
	protected void readEntityFromNBT(NBTTagCompound tag){
	}
}

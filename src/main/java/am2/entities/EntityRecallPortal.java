package am2.entities;

import am2.AMCore;
import am2.spell.portal.PortalCargo;
import am2.spell.portal.PortalRules;
import am2.spell.portal.RecallPortal;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * The portal opened by Recall with Rift: an oval standing on the ground, 2 by 3 or bigger with Radius. It lives only for a short
 * while, is never saved, and takes whoever and whatever goes through it to the owner's mark: players who
 * walk through, and items, projectiles and mobs ({@link PortalCargo}).
 */
public class EntityRecallPortal extends Entity{
	private static final int DW_LIFETIME = 20, DW_COLOR = 21, DW_YAW = 22, DW_BIRTH = 23, DW_OWNER = 24, DW_PLACE = 25, DW_SIZE = 26, DW_RIPPLES = 27, DW_RIPPLE_SIDE = 28, DW_RIPPLE_UP = 29;
	private EntityPlayer owner;
	private double destinationX, destinationY, destinationZ;
	private int destinationDimension;
	/** The view of the mark when the portal opened. */
	private boolean hasView;
	private float viewYaw, viewPitch;
	private boolean closing, closeHeard;
	private int crossingHeard = -100;
	/** Client: the ripples on the surface, {sideways, up from the middle, age when they began}. */
	private final List<float[]> ripples = new ArrayList<float[]>();
	private int ripplesSeen = -1;
	/**
	 * Where each nearby entity was, relative to this portal, and at which age: {forward, sideways, height,
	 * age}, followed by the same four of the time before, when there is one.
	 */
	private final Map<Integer, double[]> seen = new HashMap<Integer, double[]>();
	private final Map<String, Long> told = new HashMap<String, Long>();

	public EntityRecallPortal(World world){
		super(world);
		setSize((float)PortalRules.WIDTH, (float)PortalRules.HEIGHT);
		noClip = true;
		isImmuneToFire = true;
	}

	public void setUp(EntityPlayer owner, double x, double y, double z, float yaw, int size, int lifetime, int color,
					  double destinationX, double destinationY, double destinationZ, int destinationDimension){
		this.owner = owner;
		this.destinationX = destinationX;
		this.destinationY = destinationY;
		this.destinationZ = destinationZ;
		this.destinationDimension = destinationDimension;
		setPosition(x, y, z);
		dataWatcher.updateObject(DW_SIZE, size);
		fitSize();
		dataWatcher.updateObject(DW_LIFETIME, lifetime);
		dataWatcher.updateObject(DW_COLOR, color);
		dataWatcher.updateObject(DW_YAW, yaw);
		dataWatcher.updateObject(DW_BIRTH, (int)worldObj.getTotalWorldTime());
		dataWatcher.updateObject(DW_OWNER, owner.getCommandSenderName());
		dataWatcher.updateObject(DW_PLACE, PortalRules.placeKey(destinationDimension, destinationX, destinationY, destinationZ));
	}

	public void setView(boolean hasView, float yaw, float pitch){
		this.hasView = hasView;
		this.viewYaw = yaw;
		this.viewPitch = pitch;
	}

	/** Degrees to turn what went in from that side ({@link PortalRules#turn}). */
	public float getTurn(boolean fromFront){
		return PortalRules.turn(getFacing(), fromFront, hasView, viewYaw);
	}

	public float getArrivalPitch(float own){
		return PortalRules.arrivalPitch(own, hasView, viewPitch);
	}

	@Override
	protected void entityInit(){
		dataWatcher.addObject(DW_LIFETIME, 0);
		dataWatcher.addObject(DW_COLOR, RecallPortal.DEFAULT_COLOR);
		dataWatcher.addObject(DW_YAW, 0.0F);
		dataWatcher.addObject(DW_BIRTH, 0);
		dataWatcher.addObject(DW_OWNER, "");
		dataWatcher.addObject(DW_PLACE, 0);
		dataWatcher.addObject(DW_SIZE, 0);
		dataWatcher.addObject(DW_RIPPLES, 0);
		dataWatcher.addObject(DW_RIPPLE_SIDE, 0.0F);
		dataWatcher.addObject(DW_RIPPLE_UP, 0.0F);
	}

	public int getLifetime(){
		return dataWatcher.getWatchableObjectInt(DW_LIFETIME);
	}

	public int getColor(){
		return dataWatcher.getWatchableObjectInt(DW_COLOR);
	}

	public float getFacing(){
		return dataWatcher.getWatchableObjectFloat(DW_YAW);
	}

	/** Something went through at that point of the surface (sideways and up from the middle). */
	private void ripple(double[] from, double[] to){
		double t = from[0] / (from[0] - to[0]);
		dataWatcher.updateObject(DW_RIPPLE_SIDE, (float)(from[1] + (to[1] - from[1]) * t));
		dataWatcher.updateObject(DW_RIPPLE_UP, (float)(from[2] + (to[2] - from[2]) * t + PortalRules.BODY_MIDDLE
				- PortalRules.middle(getPortalSize())));
		dataWatcher.updateObject(DW_RIPPLES, dataWatcher.getWatchableObjectInt(DW_RIPPLES) + 1);
	}

	public List<float[]> getRipples(){
		return ripples;
	}

	/** True at most every quarter second: many items at once make one sound. */
	public boolean crossingSoundDue(){
		if (getAge() - crossingHeard < 5) return false;
		crossingHeard = getAge();
		return true;
	}

	private void watchRipples(){
		int count = dataWatcher.getWatchableObjectInt(DW_RIPPLES);
		if (ripplesSeen >= 0 && count != ripplesSeen)
			ripples.add(new float[]{dataWatcher.getWatchableObjectFloat(DW_RIPPLE_SIDE),
					dataWatcher.getWatchableObjectFloat(DW_RIPPLE_UP), getAge()});
		ripplesSeen = count;
		for (Iterator<float[]> it = ripples.iterator(); it.hasNext(); )
			if (getAge() - it.next()[2] > 20) it.remove();
	}

	/** 0 for the 2 by 3 portal, up to {@link PortalRules#MAX_SIZE}; on both sides. */
	public int getPortalSize(){
		return PortalRules.size(dataWatcher.getWatchableObjectInt(DW_SIZE));
	}

	/** The box that decides when the portal is drawn follows its size, staying centred on the base. */
	private void fitSize(){
		float wide = (float)PortalRules.width(getPortalSize()), tall = (float)PortalRules.height(getPortalSize());
		if (width == wide && height == tall) return;
		double x = posX, y = posY, z = posZ;
		setSize(wide, tall);
		setPosition(x, y, z);
	}

	/** The owner's name, on both sides. */
	public String getOwnerName(){
		return dataWatcher.getWatchableObjectString(DW_OWNER);
	}

	/** {@link PortalRules#placeKey} of the destination, on both sides. */
	public int getPlaceKey(){
		return dataWatcher.getWatchableObjectInt(DW_PLACE);
	}

	/** Ticks since it opened, on both sides. */
	public int getAge(){
		return (int)worldObj.getTotalWorldTime() - dataWatcher.getWatchableObjectInt(DW_BIRTH);
	}

	public EntityPlayer getOwner(){
		return owner;
	}

	public double getDestinationX(){
		return destinationX;
	}

	public double getDestinationY(){
		return destinationY;
	}

	public double getDestinationZ(){
		return destinationZ;
	}

	public int getDestinationDimension(){
		return destinationDimension;
	}

	/** Shrinks away now; nobody else goes through. */
	public void close(){
		closing = true;
		int end = getAge() + PortalRules.CLOSE_TICKS;
		if (end < getLifetime()) dataWatcher.updateObject(DW_LIFETIME, end);
	}

	/** A chat message to a player at the portal, each message at most once every two seconds. */
	public void tell(EntityPlayer player, String key){
		long now = worldObj.getTotalWorldTime();
		String told = player.getEntityId() + " " + key;
		Long last = this.told.get(told);
		if (last != null && now - last < 40) return;
		this.told.put(told, now);
		player.addChatMessage(new ChatComponentTranslation(key));
	}

	@Override
	public void onUpdate(){
		prevPosX = posX;
		prevPosY = posY;
		prevPosZ = posZ;
		fitSize();
		if (worldObj.isRemote){
			watchRipples();
			AMCore.proxy.portalTick(this);
			return;
		}
		int age = getAge();
		if (owner == null || age >= getLifetime()){
			setDead();
			return;
		}
		int size = getPortalSize();
		if (!closeHeard && getLifetime() - age <= PortalRules.CLOSE_TICKS){
			closeHeard = true;
			worldObj.playSoundEffect(posX, posY + PortalRules.middle(size), posZ, "arsmagica2:portal.close",
					0.8F + 0.2F * size, 1.15F - 0.06F * size);
		}
		double watch = PortalRules.watchDistance(size);
		for (Object entry : worldObj.playerEntities.toArray()){
			if (!(entry instanceof EntityPlayerMP)) continue;
			EntityPlayerMP player = (EntityPlayerMP)entry;
			if (player.getDistanceSq(posX, posY, posZ) > watch * watch){
				seen.remove(player.getEntityId());
				continue;
			}
			double[] local = PortalRules.local(player.posX - posX, player.posZ - posZ, getFacing());
			double[] now = {local[0], local[1], player.boundingBox.minY - posY, age};
			double[] before = seen.get(player.getEntityId());
			seen.put(player.getEntityId(), remember(now, before));
			// only a step since the last tick counts: someone who left and came back has not walked through
			if (before != null && age - before[3] <= 1 && !closing && age >= PortalRules.openTicks(size) && PortalRules.crossed(before, now, size)){
				seen.remove(player.getEntityId());
				ripple(before, now);
				// the speed over the last two ticks where known: single server ticks are uneven
				double[] earlier = before.length > 4 && age - before[7] <= 3
						? new double[]{before[4], before[5], before[6], before[7]} : before;
				RecallPortal.travel(this, player, before[0] < 0, PortalRules.carriedSpeed(earlier, now, age - earlier[3], getFacing(),
						getTurn(before[0] < 0)));
			}
		}
		carryCargo(size, age);
	}

	private static double[] remember(double[] now, double[] before){
		if (before == null) return now;
		return new double[]{now[0], now[1], now[2], now[3], before[0], before[1], before[2], before[3]};
	}

	/** Items, projectiles and mobs that went through since the last tick. */
	private void carryCargo(int size, int age){
		double reach = PortalRules.width(size) / 2.0D + PortalRules.MAX_STEP;
		AxisAlignedBB around = AxisAlignedBB.getBoundingBox(posX - reach, posY - PortalRules.MAX_STEP, posZ - reach,
				posX + reach, posY + PortalRules.height(size) + PortalRules.MAX_STEP, posZ + reach);
		int carried = 0;
		for (Object entry : worldObj.getEntitiesWithinAABBExcludingEntity(this, around)){
			Entity entity = (Entity)entry;
			if (PortalCargo.kind(entity) == null) continue;
			double[] local = PortalRules.local(entity.posX - posX, entity.posZ - posZ, getFacing());
			// judged by the middle of its body, written as the feet of a player with the same middle
			double middle = (entity.boundingBox.minY + entity.boundingBox.maxY) / 2.0D;
			double[] now = {local[0], local[1], middle - PortalRules.BODY_MIDDLE - posY, age};
			double[] before = seen.put(entity.getEntityId(), now);
			boolean fromFront = before != null && before[0] < 0;
			if (before == null || age - before[3] > 1 || closing || age < PortalRules.openTicks(size)
					|| !PortalRules.crossed(before, now, size, PortalRules.CARGO_MIN_MIDDLE)) continue;
			if (carried < PortalRules.CARGO_PER_TICK && PortalCargo.mayPass(entity, size) && RecallPortal.carry(this, entity, getTurn(fromFront))){
				seen.remove(entity.getEntityId());
				ripple(before, now);
				carried++;
			}
		}
	}

	/**
	 * Takes the server's position as it is. Vanilla lifts an entity on top of any block inside its box on
	 * every position update (each three seconds for one that does not move); a big portal's box covers the
	 * ground and walls around it, so on the client it would jump away while still working on the server.
	 */
	@Override
	@SideOnly(Side.CLIENT)
	public void setPositionAndRotation2(double x, double y, double z, float yaw, float pitch, int increments){
		setPosition(x, y, z);
		setRotation(yaw, pitch);
	}

	@Override
	public boolean canBeCollidedWith(){
		return false;
	}

	@Override
	public boolean canBePushed(){
		return false;
	}

	/** Never saved with the chunk: a portal does not survive a restart. */
	@Override
	public boolean writeToNBTOptional(NBTTagCompound tag){
		return false;
	}

	@Override
	public boolean writeMountToNBT(NBTTagCompound tag){
		return false;
	}

	@Override
	protected void readEntityFromNBT(NBTTagCompound tag){
		setDead();
	}

	@Override
	protected void writeEntityToNBT(NBTTagCompound tag){
	}
}

package am2.blocks.tileentities;

import java.util.LinkedList;

import am2.api.math.AMVector3;
import am2.api.power.IPowerNode;
import am2.api.power.PowerTypes;
import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import am2.power.PowerNodeRegistry;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public abstract class TileEntityAMPower extends TileEntity implements IPowerNode{
	protected int capacity;
	private boolean canRequestPower = true;
	private int tickCounter;

	private static final int REQUEST_INTERVAL = 20;
	/** From a Mana Battery power travels ten times faster: two and a half times as much, four times as often. */
	private static final int BATTERY_INTERVAL = 4;
	private static final float BATTERY_FACTOR = 2.5F;
	private static final int FLOW_EVERY_TICKS = 20, FLOW_POINTS = 32;
	private boolean batteryFed;
	private long lastFlow;

	public TileEntityAMPower(int capacity){
		this.capacity = capacity;
	}

	protected void setNoPowerRequests(){
		canRequestPower = false;
	}

	protected void setPowerRequests(){
		canRequestPower = true;
	}

	/***
	 * Whether or not the tile entity is *capable* of providing power.
	 */
	@Override
	public boolean canProvidePower(PowerTypes type){
		return false;
	}

	@Override
	public void invalidate(){
		PowerNodeRegistry.For(this.worldObj).removePowerNode(this);
		super.invalidate();
	}

	@Override
	public void updateEntity(){
		int interval = batteryFed ? Math.min(BATTERY_INTERVAL, getRequestInterval()) : getRequestInterval();
		if (!worldObj.isRemote && this.canRequestPower() && tickCounter++ >= interval){
			tickCounter = 0;
			batteryFed = false;
			boolean show = !showsOwnFlow() && worldObj.getTotalWorldTime() - lastFlow >= FLOW_EVERY_TICKS;
			boolean shown = false;
			PowerNodeRegistry registry = PowerNodeRegistry.For(worldObj);
			for (PowerTypes type : this.getValidPowerTypes()){
				LinkedList<AMVector3> fromBattery = batteryPath(registry, type);
				float amount = this.getChargeRate();
				// never more than fits: whatever is drawn and not stored is lost
				if (fromBattery != null)
					amount = Math.min(amount * BATTERY_FACTOR, getCapacity() - registry.getPower(this, type));
				if (amount <= 0) continue;
				float amtObtained = registry.requestPower(this, type, amount);
				if (amtObtained <= 0) continue;
				registry.insertPower(this, type, amtObtained);
				if (fromBattery == null) continue;
				batteryFed = true;
				if (show){
					sendFlow(type, fromBattery, 0, 0);
					shown = true;
				}
			}
			if (shown) lastFlow = worldObj.getTotalWorldTime();
		}
	}

	/** The way to the Mana Battery this request would draw from, or null when it would draw from elsewhere. */
	private LinkedList<AMVector3> batteryPath(PowerNodeRegistry registry, PowerTypes type){
		LinkedList<AMVector3> path = registry.getSupplyPath(this, type);
		if (path == null) return null;
		AMVector3 end = path.getLast();
		return worldObj.getTileEntity((int)end.x, (int)end.y, (int)end.z) instanceof TileEntityManaBattery ? path : null;
	}

	/** True while the machine reports its own flow. */
	protected boolean showsOwnFlow(){
		return false;
	}

	/**
	 * Tells nearby players that power is arriving here and through which conduits; a needed amount adds a counter.
	 * Without a path nothing is supplying it.
	 */
	protected void sendFlow(PowerTypes type, LinkedList<AMVector3> path, float arrived, float needed){
		int points = path == null ? 0 : Math.min(FLOW_POINTS, path.size());
		AMDataWriter writer = new AMDataWriter().add(xCoord).add(yCoord).add(zCoord)
				.add((byte)(path == null ? PowerTypes.NONE.ID() : type.ID()))
				.add(arrived).add(needed).add((byte)points);
		// the far end, where the power is, always goes along
		for (int i = 0; i < points; i++){
			AMVector3 node = i == points - 1 ? path.getLast() : path.get(i);
			writer.add((int)node.x).add((int)node.y).add((int)node.z);
		}
		AMNetHandler.INSTANCE.sendPacketToAllClientsNear(worldObj.provider.dimensionId, xCoord, yCoord, zCoord, 48,
				AMPacketIDs.ETHERIUM_FLOW, writer.generate());
	}

	public int getRequestInterval(){
		return REQUEST_INTERVAL;
	}

	@Override
	public float particleOffset(int axis){
		return 0.5f;
	}

	@Override
	public void readFromNBT(NBTTagCompound nbttagcompound){
		super.readFromNBT(nbttagcompound);
	}

	@Override
	public void setWorldObj(World par1World){
		super.setWorldObj(par1World);
		PowerNodeRegistry.For(this.worldObj).registerPowerNode(this);
	}

	@Override
	public void writeToNBT(NBTTagCompound nbttagcompound){
		super.writeToNBT(nbttagcompound);
	}

	@Override
	public float getCapacity(){
		return this.capacity;
	}

	public void setPower(PowerTypes type, float amount){
		PowerNodeRegistry.For(this.worldObj).setPower(this, type, amount);
	}

	@Override
	public PowerTypes[] getValidPowerTypes(){
		return PowerTypes.all();
	}

	@Override
	public boolean canRequestPower(){
		return true;
	}

	@Override
	public boolean isSource(){
		return false;
	}
}

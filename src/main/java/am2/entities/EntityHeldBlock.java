package am2.entities;

import am2.spell.telekinesis.ArcaneHand;
import am2.spell.telekinesis.BlockGrab;
import am2.spell.telekinesis.HandRules;
import am2.spell.telekinesis.Impacts;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLeavesBase;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * A block lifted by the Arcane Hand. It is the block while it is out of the world: held it follows the hand,
 * let go it falls and becomes a block again where it stops, thrown it breaks where it hits. It goes back
 * where it came from when nobody holds it any more (the caster left, the server closed) and is never lost.
 */
public class EntityHeldBlock extends Entity {
	public static final int HELD = 0, FREE = 1, THROWN = 2;
	private static final int BLOCK = 16, META = 17, STATE = 18, WEIGHT = 19;
	/** Longest a free block flies before going home. */
	private static final int LONGEST_FLIGHT = 200;

	private int homeX, homeY, homeZ;
	private String owner = "";
	private int flying;
	/** Client: where the server last said it is. */
	private double targetX, targetY, targetZ;
	private int steps;

	public EntityHeldBlock(World world){
		super(world);
		setSize(0.98F, 0.98F);
		yOffset = height / 2.0F;
		preventEntitySpawning = false;
	}

	/** The block at {@code x y z}, not yet removed from the world. */
	public EntityHeldBlock(World world, int x, int y, int z, Block block, int meta, float hardness, EntityPlayer holder){
		this(world);
		homeX = x;
		homeY = y;
		homeZ = z;
		owner = holder.getUniqueID().toString();
		dataWatcher.updateObject(BLOCK, Block.getIdFromBlock(block));
		dataWatcher.updateObject(META, meta);
		dataWatcher.updateObject(WEIGHT, (float)HandRules.blockWeight(hardness));
		setPosition(x + 0.5D, y + 0.5D, z + 0.5D);
		prevPosX = lastTickPosX = posX;
		prevPosY = lastTickPosY = posY;
		prevPosZ = lastTickPosZ = posZ;
	}

	@Override
	protected void entityInit(){
		dataWatcher.addObject(BLOCK, 0);
		dataWatcher.addObject(META, 0);
		dataWatcher.addObject(STATE, (byte)HELD);
		dataWatcher.addObject(WEIGHT, 1.0F);
	}

	public Block block(){
		Block block = Block.getBlockById(dataWatcher.getWatchableObjectInt(BLOCK));
		return block == null ? Blocks.air : block;
	}

	public int meta(){
		return dataWatcher.getWatchableObjectInt(META);
	}

	public int state(){
		return dataWatcher.getWatchableObjectByte(STATE);
	}

	/** How heavy it is to the hand, on the scale of creature volumes. */
	public double weight(){
		return dataWatcher.getWatchableObjectFloat(WEIGHT);
	}

	public int[] home(){
		return new int[]{homeX, homeY, homeZ};
	}

	@Override
	public void onUpdate(){
		prevPosX = posX;
		prevPosY = posY;
		prevPosZ = posZ;
		ticksExisted = Math.max(ticksExisted, 0);
		if (worldObj.isRemote){
			if (steps > 0){
				setPosition(posX + (targetX - posX) / steps, posY + (targetY - posY) / steps, posZ + (targetZ - posZ) / steps);
				steps--;
			}
			return;
		}
		if (block() == Blocks.air){
			setDead();
			return;
		}
		fallDistance = 0;
		if (state() == HELD){
			if (!ArcaneHand.isHeld(this)){
				goHome();
				return;
			}
			moveEntity(motionX, motionY, motionZ);
		}else{
			fly();
		}
		if (!isDead && posY < -8.0D) goHome();
	}

	private void fly(){
		flying++;
		motionY -= 0.04D;
		double speed = Math.sqrt(motionX * motionX + motionY * motionY + motionZ * motionZ);
		moveEntity(motionX, motionY, motionZ);
		if (state() == THROWN){
			if (isCollidedHorizontally || isCollidedVertically){
				if (speed > HandRules.BLOCK_BREAK_SPEED){
					Impacts.impact(worldObj, posX, boundingBox.minY, posZ, speed, weight(), getEntityId(), ArcaneHand.DEFAULT_COLOR);
					shatter();
				}else settle();
				return;
			}
		}else if (onGround){
			settle();
			return;
		}
		motionX *= 0.98D;
		motionY *= 0.98D;
		motionZ *= 0.98D;
		if (flying >= LONGEST_FLIGHT) goHome();
	}

	/**
	 * The hand opens. Still by the place it came from it goes straight back, so a block grabbed by mistake
	 * does not move; moved, it keeps the swing but only flies free: it never breaks, only a throw (the attack
	 * button) does that.
	 */
	public void release(double[] swing){
		if (!inWorld()) return;
		double dx = posX - (homeX + 0.5D), dy = posY - (homeY + 0.5D), dz = posZ - (homeZ + 0.5D);
		double speed = Math.sqrt(swing[0] * swing[0] + swing[1] * swing[1] + swing[2] * swing[2]);
		if (speed < HandRules.BLOCK_FLUNG_SPEED && Math.sqrt(dx * dx + dy * dy + dz * dz) <= HandRules.BLOCK_HOME_DISTANCE
				&& place(homeX, homeY, homeZ, false)) return;
		launch(swing, FREE);
	}

	public void thrown(double[] velocity){
		launch(velocity, THROWN);
	}

	private void launch(double[] velocity, int state){
		motionX = velocity[0];
		motionY = velocity[1];
		motionZ = velocity[2];
		velocityChanged = true;
		flying = 0;
		dataWatcher.updateObject(STATE, (byte)state);
	}

	/** Becomes a block again where it is, or right by it; failing that it goes home. */
	private void settle(){
		int x = MathHelper.floor_double(posX), y = MathHelper.floor_double(posY), z = MathHelper.floor_double(posZ);
		int[][] around = {{0, 0, 0}, {0, 1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 2, 0}};
		for (int[] step : around)
			if (place(x + step[0], y + step[1], z + step[2], true)) return;
		goHome();
	}

	/** Back to where it was lifted from; if that is taken, just above, and at worst as an item there. */
	public void goHome(){
		if (worldObj.isRemote || !inWorld() || block() == Blocks.air) return;
		for (int up = 0; up <= 4; up++)
			if (place(homeX, homeY + up, homeZ, false)) return;
		ItemStack self = new ItemStack(block(), 1, block().damageDropped(meta()));
		if (self.getItem() != null)
			worldObj.spawnEntityInWorld(new EntityItem(worldObj, homeX + 0.5D, homeY + 5.5D, homeZ + 0.5D, self));
		setDead();
	}

	/** Breaks where it hit: the block's own break effect and what it drops when broken. */
	public void shatter(){
		if (!inWorld() || worldObj.isRemote) return;
		int x = MathHelper.floor_double(posX), y = MathHelper.floor_double(posY), z = MathHelper.floor_double(posZ);
		Block block = block();
		worldObj.playAuxSFX(2001, x, y, z, Block.getIdFromBlock(block) + (meta() << 12));
		block.dropBlockAsItem(worldObj, x, y, z, meta(), 0);
		setDead();
	}

	/**
	 * Whether this is still the block's one copy in the world. After its chunk unloads, an old reference must
	 * not put the block down too: the saved copy brings it back.
	 */
	public boolean inWorld(){
		return !isDead && worldObj.getEntityByID(getEntityId()) == this;
	}

	/** @param asked whether land protection has a say (not when the block only returns where it was) */
	private boolean place(int x, int y, int z, boolean asked){
		if (!inWorld() || y < 0 || y > 255) return false;
		int meta = block() instanceof BlockLeavesBase ? meta() | 4 : meta();
		if (!BlockGrab.place(worldObj, x, y, z, block(), meta, asked ? holder() : null, asked, this)) return false;
		setDead();
		return true;
	}

	private EntityPlayerMP holder(){
		MinecraftServer server = MinecraftServer.getServer();
		if (server == null) return null;
		for (Object o : server.getConfigurationManager().playerEntityList){
			EntityPlayerMP player = (EntityPlayerMP)o;
			if (player.getUniqueID().toString().equals(owner)) return player;
		}
		return null;
	}

	@Override
	public void setPositionAndRotation2(double x, double y, double z, float yaw, float pitch, int ticks){
		// the vanilla version pushes things out of blocks; this one only glides to the server's place
		targetX = x;
		targetY = y;
		targetZ = z;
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
		// a block stays in its world
	}

	@Override
	protected void writeEntityToNBT(NBTTagCompound tag){
		Object name = Block.blockRegistry.getNameForObject(block());
		tag.setString("Block", name == null ? "" : name.toString());
		tag.setInteger("Meta", meta());
		tag.setFloat("Weight", (float)weight());
		tag.setIntArray("Home", home());
		tag.setString("Owner", owner);
	}

	@Override
	protected void readEntityFromNBT(NBTTagCompound tag){
		Object found = Block.blockRegistry.getObject(tag.getString("Block"));
		if (found instanceof Block) dataWatcher.updateObject(BLOCK, Block.getIdFromBlock((Block)found));
		dataWatcher.updateObject(META, tag.getInteger("Meta"));
		dataWatcher.updateObject(WEIGHT, tag.getFloat("Weight"));
		int[] home = tag.getIntArray("Home");
		if (home.length == 3){
			homeX = home[0];
			homeY = home[1];
			homeZ = home[2];
		}else{
			homeX = MathHelper.floor_double(posX);
			homeY = MathHelper.floor_double(posY);
			homeZ = MathHelper.floor_double(posZ);
		}
		owner = tag.getString("Owner");
		// whatever it was doing when saved, nobody holds it now: the first update sends it home
		dataWatcher.updateObject(STATE, (byte)HELD);
	}
}

package am2.entities.dryad;

import am2.AMCore;
import am2.entities.EntityDryad;
import net.minecraft.block.Block;
import net.minecraft.block.BlockSapling;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityHopper;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/** What a dryad does by herself. */
public final class DryadAI {
	private static final double WALK = 0.45D, HURRY = 0.62D;

	private DryadAI(){
	}

	/** She runs from what hurts her, unless she fights it. */
	public static final class Flee extends EntityAIPanic {
		private final EntityDryad dryad;

		public Flee(EntityDryad dryad){
			super(dryad, HURRY);
			this.dryad = dryad;
		}

		@Override
		public boolean shouldExecute(){
			if (dryad.getAttackTarget() != null) return false;
			if (dryad.getAITarget() instanceof EntityPlayer && dryad.hates((EntityPlayer)dryad.getAITarget())) return false;
			return super.shouldExecute();
		}
	}

	/** Roots hold whoever she fights from afar. */
	public static final class Snare extends EntityAIBase {
		private final EntityDryad dryad;
		private int wait = 40;

		public Snare(EntityDryad dryad){
			this.dryad = dryad;
		}

		@Override
		public boolean shouldExecute(){
			EntityLivingBase target = dryad.getAttackTarget();
			if (target == null || !target.isEntityAlive() || --wait > 0) return false;
			double far = dryad.getDistanceSqToEntity(target);
			return far > 9 && far < 144 && target.onGround && dryad.getEntitySenses().canSee(target);
		}

		@Override
		public boolean continueExecuting(){
			return false;
		}

		@Override
		public void startExecuting(){
			// asked every third tick
			wait = 30;
			EntityLivingBase target = dryad.getAttackTarget();
			target.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 50, 3));
			dryad.swingItem();
			World world = dryad.worldObj;
			int x = MathHelper.floor_double(target.posX), y = MathHelper.floor_double(target.boundingBox.minY) - 1, z = MathHelper.floor_double(target.posZ);
			if (!world.isAirBlock(x, y, z)) world.playAuxSFX(2001, x, y, z, Block.getIdFromBlock(world.getBlock(x, y, z)));
		}
	}

	/** A wary one keeps some steps away from people who bring nothing. */
	public static final class KeepAway extends EntityAIBase {
		private final EntityDryad dryad;
		private Vec3 to;

		public KeepAway(EntityDryad dryad){
			this.dryad = dryad;
			setMutexBits(1);
		}

		@Override
		public boolean shouldExecute(){
			if (dryad.getAttackTarget() != null) return false;
			EntityPlayer player = dryad.worldObj.getClosestPlayerToEntity(dryad, 5);
			if (player == null || player.isSneaking() || dryad.moodTo(player) != DryadMood.WARY || holdsSapling(player)) return false;
			to = RandomPositionGenerator.findRandomTargetBlockAwayFrom(dryad, 10, 4, Vec3.createVectorHelper(player.posX, player.posY, player.posZ));
			return to != null && player.getDistanceSq(to.xCoord, to.yCoord, to.zCoord) > player.getDistanceSqToEntity(dryad);
		}

		@Override
		public void startExecuting(){
			dryad.getNavigator().tryMoveToXYZ(to.xCoord, to.yCoord, to.zCoord, WALK);
		}

		@Override
		public boolean continueExecuting(){
			return !dryad.getNavigator().noPath();
		}
	}

	static boolean holdsSapling(EntityPlayer player){
		ItemStack held = player.getCurrentEquippedItem();
		return held != null && Block.getBlockFromItem(held.getItem()) instanceof BlockSapling;
	}

	public static final class Follow extends EntityAIBase {
		private final EntityDryad dryad;
		private EntityPlayer friend;
		private int wait;

		public Follow(EntityDryad dryad){
			this.dryad = dryad;
			setMutexBits(3);
		}

		@Override
		public boolean shouldExecute(){
			if (dryad.order() != EntityDryad.FOLLOWS || dryad.getAttackTarget() != null) return false;
			friend = dryad.friend();
			return friend != null && dryad.getDistanceSqToEntity(friend) > 36;
		}

		@Override
		public boolean continueExecuting(){
			return dryad.order() == EntityDryad.FOLLOWS && friend.isEntityAlive() && dryad.getAttackTarget() == null && dryad.getDistanceSqToEntity(friend) > 9;
		}

		@Override
		public void startExecuting(){
			wait = 0;
		}

		@Override
		public void resetTask(){
			dryad.getNavigator().clearPathEntity();
		}

		@Override
		public void updateTask(){
			dryad.getLookHelper().setLookPositionWithEntity(friend, 10, dryad.getVerticalFaceSpeed());
			if (--wait > 0) return;
			wait = 10;
			if (dryad.getNavigator().tryMoveToEntityLiving(friend, HURRY) && dryad.getDistanceSqToEntity(friend) < 400 || !friend.onGround) return;
			if (dryad.getDistanceSqToEntity(friend) < 196) return;
			World world = dryad.worldObj;
			int x = MathHelper.floor_double(friend.posX), y = MathHelper.floor_double(friend.boundingBox.minY), z = MathHelper.floor_double(friend.posZ);
			for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++){
				if (Math.abs(dx) < 2 && Math.abs(dz) < 2) continue;
				if (!World.doesBlockHaveSolidTopSurface(world, x + dx, y - 1, z + dz) || world.getBlock(x + dx, y, z + dz).isNormalCube() || world.getBlock(x + dx, y + 1, z + dz).isNormalCube()) continue;
				dryad.setLocationAndAngles(x + dx + 0.5D, y, z + dz + 0.5D, dryad.rotationYaw, dryad.rotationPitch);
				dryad.getNavigator().clearPathEntity();
				return;
			}
		}
	}

	/** Takes what she picked to a chest by the field. Without a chest it is left on the ground. */
	public static final class Store extends EntityAIBase {
		private final EntityDryad dryad;
		private TileEntity chest;
		private int left, wait;

		public Store(EntityDryad dryad){
			this.dryad = dryad;
			setMutexBits(3);
		}

		@Override
		public boolean shouldExecute(){
			if (dryad.bag().isEmpty() || dryad.getAttackTarget() != null || --wait > 0) return false;
			wait = 20;
			// she goes when the bag is filling up, or when there is nothing else to pick
			if (dryad.home() != null && dryad.bag().size() < 5 && dryad.sincePicked() < 100) return false;
			chest = dryad.home() == null ? null : find(dryad.home());
			if (chest == null) dryad.emptyBag();
			return chest != null;
		}

		private TileEntity find(ChunkCoordinates home){
			TileEntity best = null;
			double near = Double.MAX_VALUE;
			for (Object o : dryad.worldObj.loadedTileEntityList){
				TileEntity tile = (TileEntity)o;
				if (tile.isInvalid() || !(tile instanceof IInventory) || tile instanceof ISidedInventory || tile instanceof TileEntityHopper || ((IInventory)tile).getSizeInventory() < 18) continue;
				if (Math.abs(tile.xCoord - home.posX) > EntityDryad.FIELD + 3 || Math.abs(tile.zCoord - home.posZ) > EntityDryad.FIELD + 3 || Math.abs(tile.yCoord - home.posY) > 4) continue;
				double far = dryad.getDistanceSq(tile.xCoord + 0.5D, tile.yCoord, tile.zCoord + 0.5D);
				if (far < near && room((IInventory)tile)){
					near = far;
					best = tile;
				}
			}
			return best;
		}

		private boolean room(IInventory in){
			for (ItemStack carried : dryad.bag()) for (int i = 0; i < in.getSizeInventory(); i++){
				if (!in.isItemValidForSlot(i, carried)) continue;
				ItemStack there = in.getStackInSlot(i);
				if (there == null || there.isItemEqual(carried) && ItemStack.areItemStackTagsEqual(there, carried) && there.stackSize < Math.min(there.getMaxStackSize(), in.getInventoryStackLimit())) return true;
			}
			return false;
		}

		@Override
		public void startExecuting(){
			left = 200;
		}

		@Override
		public boolean continueExecuting(){
			return left > 0 && !chest.isInvalid() && dryad.getAttackTarget() == null && !dryad.bag().isEmpty();
		}

		@Override
		public void updateTask(){
			left--;
			dryad.getLookHelper().setLookPosition(chest.xCoord + 0.5D, chest.yCoord + 0.5D, chest.zCoord + 0.5D, 10, 40);
			if (dryad.getDistanceSq(chest.xCoord + 0.5D, chest.yCoord, chest.zCoord + 0.5D) > 6 && left > 1){
				if (left % 20 == 19) dryad.getNavigator().tryMoveToXYZ(chest.xCoord + 0.5D, chest.yCoord, chest.zCoord + 0.5D, WALK);
				return;
			}
			left = 0;
			if (dryad.getDistanceSq(chest.xCoord + 0.5D, chest.yCoord, chest.zCoord + 0.5D) > 20) return;
			for (Iterator<ItemStack> all = dryad.bag().iterator(); all.hasNext(); ){
				ItemStack stack = all.next(), rest = TileEntityHopper.func_145889_a((IInventory)chest, stack, 1);
				if (rest == null || rest.stackSize <= 0) all.remove();
				else stack.stackSize = rest.stackSize;
			}
			((IInventory)chest).markDirty();
			dryad.swingItem();
			dryad.worldObj.playSoundEffect(chest.xCoord + 0.5D, chest.yCoord + 0.5D, chest.zCoord + 0.5D, "random.chestclosed", 0.4F, 1.1F);
		}
	}

	/** Goes to a plant and gives it, and those around it, some time to grow. In the field of a friend she also picks what is ripe. */
	public static final class Tend extends EntityAIBase {
		private static final int WORK = 60, PICK = 14;
		private final EntityDryad dryad;
		private int x, y, z, wait, walk, work;
		/** What she could not reach or pick. After a while she tries again. */
		private final Set<ChunkCoordinates> missed = new HashSet<ChunkCoordinates>();
		private int forgets;
		private boolean picks;

		public Tend(EntityDryad dryad){
			this.dryad = dryad;
			setMutexBits(3);
			wait = 60;
		}

		@Override
		public boolean shouldExecute(){
			if (--wait > 0 || dryad.getAttackTarget() != null) return false;
			wait = 20;
			return find();
		}

		private boolean find(){
			World world = dryad.worldObj;
			ChunkCoordinates home = dryad.home();
			boolean mayPick = home != null && AMCore.config.dryadsHarvest(), mayGrow = AMCore.config.dryadsGrow();
			int cx = home != null ? home.posX : MathHelper.floor_double(dryad.posX), cy = home != null ? home.posY : MathHelper.floor_double(dryad.posY), cz = home != null ? home.posZ : MathHelper.floor_double(dryad.posZ);
			int r = home != null ? EntityDryad.FIELD : 7;
			if (!world.checkChunksExist(cx - r, cy - 3, cz - r, cx + r, cy + 3, cz + r)) return false;
			double near = Double.MAX_VALUE;
			int seen = 0;
			if (dryad.ticksExisted > forgets){
				forgets = dryad.ticksExisted + 1200;
				missed.clear();
			}
			picks = false;
			for (int i = cx - r; i <= cx + r; i++) for (int k = cz - r; k <= cz + r; k++) for (int j = cy - 2; j <= cy + 3; j++){
				Block block = world.getBlock(i, j, k);
				if (block.getMaterial() == net.minecraft.block.material.Material.air) continue;
				if (mayPick && Plants.ripe(world, i, j, k)){
					double far = dryad.getDistanceSq(i + 0.5D, j, k + 0.5D);
					if (far < near && !missed.contains(new ChunkCoordinates(i, j, k))){
						near = far;
						picks = true;
						x = i;
						y = j;
						z = k;
					}
				}else if (!picks && mayGrow && Plants.isPlant(world, i, j, k, block) && !Plants.ripe(world, i, j, k) && dryad.getRNG().nextInt(++seen) == 0){
					x = i;
					y = j;
					z = k;
				}
			}
			return picks || seen > 0;
		}

		@Override
		public void startExecuting(){
			walk = 160;
			work = 0;
			dryad.getNavigator().tryMoveToXYZ(x + 0.5D, y, z + 0.5D, WALK);
		}

		@Override
		public boolean continueExecuting(){
			return walk > 0 && work < (picks ? PICK : WORK) && dryad.getAttackTarget() == null && !(dryad.order() == EntityDryad.FOLLOWS && far());
		}

		private boolean far(){
			EntityPlayer friend = dryad.friend();
			return friend != null && dryad.getDistanceSqToEntity(friend) > 100;
		}

		@Override
		public void resetTask(){
			dryad.setHands(EntityDryad.IDLE);
			dryad.getNavigator().clearPathEntity();
			// one after another while there is something to pick, and a rest between two spells
			wait = picks ? 2 : 40 + dryad.getRNG().nextInt(dryad.home() != null ? 40 : 160);
			if (picks && walk <= 0) missed.add(new ChunkCoordinates(x, y, z));
		}

		@Override
		public void updateTask(){
			dryad.getLookHelper().setLookPosition(x + 0.5D, y + 0.3D, z + 0.5D, 10, 40);
			double dx = x + 0.5D - dryad.posX, dz = z + 0.5D - dryad.posZ;
			boolean there = dx * dx + dz * dz < 5 && Math.abs(y - dryad.posY) < 3.5D;
			if (work == 0 && !there){
				if (--walk % 20 == 0) dryad.getNavigator().tryMoveToXYZ(x + 0.5D, y, z + 0.5D, WALK);
				return;
			}
			dryad.getNavigator().clearPathEntity();
			dryad.setHands(picks ? EntityDryad.PICKS : EntityDryad.GROWS);
			work++;
			if (picks && work == PICK) pick();
			else if (!picks && work % 20 == 0){
				for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) for (int j = -1; j <= 1; j++) Plants.grow(dryad.worldObj, x + i, y + j, z + k, 1);
			}
		}

		private void pick(){
			dryad.swingItem();
			List<ItemStack> picked = Plants.harvest(dryad.worldObj, x, y, z, dryad.friend());
			if (picked.isEmpty() && Plants.ripe(dryad.worldObj, x, y, z)){
				missed.add(new ChunkCoordinates(x, y, z));
				return;
			}
			for (ItemStack stack : picked) dryad.carry(stack);
			dryad.worldObj.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D, "dig.grass", 0.8F, 1.1F);
			dryad.picked();
		}
	}

	/** She strolls, but not away from her field. */
	public static final class Wander extends EntityAIWander {
		private final EntityDryad dryad;

		public Wander(EntityDryad dryad){
			super(dryad, WALK);
			this.dryad = dryad;
		}

		@Override
		public boolean shouldExecute(){
			ChunkCoordinates home = dryad.home();
			if (home == null) dryad.detachHome();
			else dryad.setHomeArea(home.posX, home.posY, home.posZ, EntityDryad.FIELD);
			return super.shouldExecute();
		}
	}

	/** She helps the friend whom she follows against monsters. */
	public static final class Defend extends EntityAIBase {
		private final EntityDryad dryad;
		private EntityLivingBase foe;

		public Defend(EntityDryad dryad){
			this.dryad = dryad;
		}

		@Override
		public boolean shouldExecute(){
			EntityPlayer friend = dryad.order() == EntityDryad.FOLLOWS ? dryad.friend() : null;
			if (friend == null) return false;
			for (EntityLivingBase one : new EntityLivingBase[]{friend.getAITarget(), friend.getLastAttacker()}){
				if (!(one instanceof IMob) || !one.isEntityAlive() || dryad.getDistanceSqToEntity(one) > 256) continue;
				foe = one;
				return true;
			}
			return false;
		}

		@Override
		public void startExecuting(){
			dryad.setAttackTarget(foe);
		}

		@Override
		public boolean continueExecuting(){
			return foe.isEntityAlive() && dryad.getAttackTarget() == foe && dryad.getDistanceSqToEntity(foe) < 576;
		}

		@Override
		public void resetTask(){
			dryad.setAttackTarget(null);
		}
	}

	public static final class Hate extends EntityAIBase {
		private final EntityDryad dryad;
		private EntityPlayer foe;

		public Hate(EntityDryad dryad){
			this.dryad = dryad;
		}

		@Override
		public boolean shouldExecute(){
			double near = 256;
			foe = null;
			for (Entity one : new ArrayList<Entity>((List<Entity>)(List<?>)dryad.worldObj.playerEntities)){
				EntityPlayer player = (EntityPlayer)one;
				double far = dryad.getDistanceSqToEntity(player);
				if (far >= near || !dryad.hates(player) || player.isInvisible() && far > 16 || !dryad.getEntitySenses().canSee(player)) continue;
				near = far;
				foe = player;
			}
			return foe != null;
		}

		@Override
		public void startExecuting(){
			dryad.setAttackTarget(foe);
		}

		@Override
		public boolean continueExecuting(){
			return dryad.getAttackTarget() == foe && dryad.hates(foe) && dryad.getDistanceSqToEntity(foe) < 576;
		}

		@Override
		public void resetTask(){
			dryad.setAttackTarget(null);
		}
	}
}

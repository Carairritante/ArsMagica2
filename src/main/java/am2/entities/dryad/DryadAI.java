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
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/** What a dryad does by herself. */
public final class DryadAI {
	static final double WALK = 0.45D, HURRY = 0.62D;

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
			if (dryad.weak() && dryad.order() == EntityDryad.FOLLOWS) return super.shouldExecute();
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

	/** She stops, raises her hand and blesses the plants for many blocks around her. Waves go out from her, and each gives every plant that it passes some time to grow. */
	public static final class Bless extends EntityAIBase {
		private final EntityDryad dryad;
		private int wait, time;

		public Bless(EntityDryad dryad){
			this.dryad = dryad;
			setMutexBits(3);
			wait = 20 + dryad.getRNG().nextInt(40);
		}

		@Override
		public boolean shouldExecute(){
			if (dryad.askedToBless()) wait = 0;
			// asked every third tick
			if (--wait > 0 || !dryad.onGround || dryad.getAttackTarget() != null || !AMCore.config.dryadsGrow()) return false;
			wait = 20;
			return anyToGrow();
		}

		private boolean anyToGrow(){
			int cx = MathHelper.floor_double(dryad.posX), cy = MathHelper.floor_double(dryad.posY), cz = MathHelper.floor_double(dryad.posZ), r = AMCore.config.dryadsBlessing();
			for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++){
				if ((x - cx) * (x - cx) + (z - cz) * (z - cz) > r * r || !dryad.worldObj.blockExists(x, cy, z)) continue;
				for (int y = cy - 3; y <= cy + 4; y++) if (Plants.canGrow(dryad.worldObj, x, y, z)) return true;
			}
			return false;
		}

		@Override
		public void startExecuting(){
			time = 0;
			dryad.getNavigator().clearPathEntity();
			dryad.setHands(EntityDryad.BLESSES);
			dryad.worldObj.playSoundAtEntity(dryad, "random.levelup", 0.35F, 1.7F);
		}

		@Override
		public boolean continueExecuting(){
			return time < EntityDryad.BLESSING && dryad.getAttackTarget() == null && dryad.hurtTime == 0;
		}

		@Override
		public void resetTask(){
			dryad.setHands(EntityDryad.IDLE);
			// about 15 seconds where she was asked to stay, longer when she is on her own
			wait = dryad.order() == EntityDryad.FREE ? 200 + dryad.getRNG().nextInt(200) : 90 + dryad.getRNG().nextInt(20);
		}

		@Override
		public void updateTask(){
			double from = EntityDryad.wave(time), to = EntityDryad.wave(++time);
			if (to <= from) return;
			// the rain makes it stronger
			int strength = dryad.inRain() ? 2 : 1;
			World world = dryad.worldObj;
			int cx = MathHelper.floor_double(dryad.posX), cy = MathHelper.floor_double(dryad.posY), cz = MathHelper.floor_double(dryad.posZ), r = AMCore.config.dryadsBlessing();
			for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++){
				double far = Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz)) / (r + 0.01D);
				if (far < from || far >= to || !world.blockExists(x, cy, z)) continue;
				for (int y = cy - 3; y <= cy + 4; y++) for (int n = 0; n < strength; n++) Plants.grow(world, x, y, z);
			}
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
			ChunkCoordinates tree = dryad.order() == EntityDryad.FREE ? dryad.tree() : null;
			if (tree != null) dryad.setHomeArea(tree.posX, tree.posY, tree.posZ, 12);
			else if (home == null) dryad.detachHome();
			else dryad.setHomeArea(home.posX, home.posY, home.posZ, EntityDryad.STROLL);
			return super.shouldExecute();
		}
	}

	/** She helps her best friend, whom she follows, against monsters, until she is badly hurt. */
	public static final class Defend extends EntityAIBase {
		private final EntityDryad dryad;
		private EntityLivingBase foe;

		public Defend(EntityDryad dryad){
			this.dryad = dryad;
		}

		@Override
		public boolean shouldExecute(){
			EntityPlayer friend = dryad.order() == EntityDryad.FOLLOWS ? dryad.friend() : null;
			if (friend == null || dryad.weak() || dryad.mood().trust(friend.getUniqueID()) < DryadMood.BEST) return false;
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
			return foe.isEntityAlive() && !dryad.weak() && dryad.getAttackTarget() == foe && dryad.getDistanceSqToEntity(foe) < 576;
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
				if (far >= near || dryad.hands() == EntityDryad.SLEEPS && far > 36 || !dryad.hates(player) || player.isInvisible() && far > 16 || !dryad.getEntitySenses().canSee(player)) continue;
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

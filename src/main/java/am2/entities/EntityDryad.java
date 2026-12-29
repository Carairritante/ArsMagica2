package am2.entities;

import am2.AMCore;
import am2.bosses.BossSpawnHelper;
import am2.entities.dryad.DryadAI;
import am2.entities.dryad.DryadMood;
import am2.entities.dryad.Plants;
import am2.items.ItemsCommonProxy;
import am2.particles.AMParticle;
import am2.particles.ParticleFloatUpward;
import am2.particles.ParticleOrbitEntity;
import am2.worldgen.BiomeWitchwoodForest;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFarmland;
import net.minecraft.block.BlockSapling;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A girl of the witchwoods. She makes plants grow wherever she lives. What she is to a player depends on her temper and on
 * how he treats her and the trees (DryadMood): wary, friendly or hostile. A friend can ask her to follow, or to stay and look
 * after a field: there she also harvests, sows again and puts what she picked in a chest close by.
 */
public class EntityDryad extends EntityCreature{

	public static final int FREE = 0, TENDS = 1, FOLLOWS = 2;
	/** What she is doing with her hands, for who sees her. */
	public static final int IDLE = 0, GROWS = 1, PICKS = 2;
	/** How far from the middle of her field she works, and how many different stacks she carries. */
	public static final int FIELD = 10, BAG = 9;
	private static final int MOOD = 20, HANDS = 21;

	private final DryadMood mood;
	private final List<ItemStack> bag = new ArrayList<ItemStack>();
	private int order = FREE;
	private UUID friend;
	private ChunkCoordinates home;
	private int giftWait, pickedAt = -1000;
	/** 0 to 1: how far her hand is up. Only where she is seen. */
	private float hand, handBefore;

	public EntityDryad(World par1World){
		super(par1World);
		setSize(0.6F, 1.8F);
		getNavigator().setAvoidsWater(true);
		mood = new DryadMood(DryadMood.randomTemper(rand));

		tasks.addTask(0, new EntityAISwimming(this));
		tasks.addTask(1, new DryadAI.Flee(this));
		tasks.addTask(2, new DryadAI.Snare(this));
		tasks.addTask(3, new EntityAIAttackOnCollide(this, 0.62D, false));
		tasks.addTask(4, new EntityAITempt(this, 0.5D, Item.getItemFromBlock(Blocks.sapling), false));
		tasks.addTask(5, new DryadAI.KeepAway(this));
		tasks.addTask(6, new DryadAI.Follow(this));
		tasks.addTask(7, new DryadAI.Store(this));
		tasks.addTask(8, new DryadAI.Tend(this));
		tasks.addTask(9, new DryadAI.Wander(this));
		tasks.addTask(10, new EntityAIWatchClosest(this, EntityPlayer.class, 6F));
		tasks.addTask(11, new EntityAILookIdle(this));
		targetTasks.addTask(1, new DryadAI.Defend(this));
		targetTasks.addTask(2, new DryadAI.Hate(this));
	}

	@Override
	protected void applyEntityAttributes(){
		super.applyEntityAttributes();
		getAttributeMap().registerAttribute(SharedMonsterAttributes.attackDamage).setBaseValue(5.0D);
		getEntityAttribute(SharedMonsterAttributes.followRange).setBaseValue(24.0D);
	}

	@Override
	protected void entityInit(){
		super.entityInit();
		dataWatcher.addObject(MOOD, (byte)0);
		dataWatcher.addObject(HANDS, (byte)0);
	}

	@Override
	public boolean isAIEnabled(){
		return true;
	}

	@Override
	public boolean canTriggerWalking(){
		return false;
	}

	// ---------------------------------------------------------------- what she thinks of people

	public DryadMood mood(){
		return mood;
	}

	public int moodTo(EntityPlayer player){
		return mood.mood(player.getUniqueID());
	}

	/** Towards the player who is closest, known on both sides. */
	public int shownMood(){
		return dataWatcher.getWatchableObjectByte(MOOD);
	}

	public void setHands(int doing){
		dataWatcher.updateObject(HANDS, (byte)doing);
	}

	public int hands(){
		return dataWatcher.getWatchableObjectByte(HANDS);
	}

	public float handUp(float partial){
		return handBefore + (hand - handBefore) * partial;
	}

	public int order(){
		return order;
	}

	/** The middle of the field that she was asked to look after, or null. */
	public ChunkCoordinates home(){
		return order == TENDS ? home : null;
	}

	/** Who asked her something, if he is in this world. */
	public EntityPlayer friend(){
		return friend == null ? null : worldObj.func_152378_a(friend);
	}

	/** Changes what she thinks of a player, and shows it. */
	public void change(EntityPlayer player, int by){
		if (worldObj.isRemote || by == 0) return;
		boolean turned = mood.change(player.getUniqueID(), by);
		worldObj.setEntityState(this, (byte)(by > 0 ? 18 : 13));
		if (!turned) return;
		int now = moodTo(player);
		if (now == DryadMood.HOSTILE && player.getUniqueID().equals(friend)) free();
		if (now != DryadMood.HOSTILE && getAttackTarget() == player) setAttackTarget(null);
		if (getDistanceSqToEntity(player) < 24 * 24) say(player, now == DryadMood.FRIENDLY ? "friendly" : now == DryadMood.HOSTILE ? "hostile" : "wary");
	}

	private void say(EntityPlayer player, String what){
		player.addChatMessage(new ChatComponentTranslation("am2.dryad." + what));
	}

	private void free(){
		order = FREE;
		friend = null;
		home = null;
	}

	@Override
	protected boolean interact(EntityPlayer player){
		ItemStack held = player.getCurrentEquippedItem();
		if (held != null && Block.getBlockFromItem(held.getItem()) instanceof BlockSapling){
			if (worldObj.isRemote) return true;
			if (giftWait > 0) return true;
			giftWait = 20;
			if (!player.capabilities.isCreativeMode && --held.stackSize <= 0) player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
			heal(4);
			change(player, DryadMood.GIFT);
			return true;
		}
		if (held != null || moodTo(player) != DryadMood.FRIENDLY && !worldObj.isRemote) return super.interact(player);
		if (worldObj.isRemote) return shownMood() == DryadMood.FRIENDLY;
		if (friend != null && !friend.equals(player.getUniqueID())){
			say(player, "busy");
			return true;
		}
		friend = player.getUniqueID();
		order = (order + 1) % 3;
		getNavigator().clearPathEntity();
		if (order == TENDS) home = new ChunkCoordinates(MathHelper.floor_double(posX), MathHelper.floor_double(posY), MathHelper.floor_double(posZ));
		say(player, order == TENDS ? "tends" : order == FOLLOWS ? "follows" : "free");
		if (order == FREE) free();
		return true;
	}

	@Override
	@SuppressWarnings("unchecked")
	public boolean attackEntityFrom(DamageSource source, float amount){
		if (source == DamageSource.cactus || source == DamageSource.magic && amongPlants()) return false;
		boolean hurt = super.attackEntityFrom(source, amount);
		if (hurt && !worldObj.isRemote && source.getEntity() instanceof EntityPlayer){
			EntityPlayer player = (EntityPlayer)source.getEntity();
			for (EntityDryad other : (List<EntityDryad>)worldObj.getEntitiesWithinAABB(EntityDryad.class, boundingBox.expand(24, 8, 24)))
				if (other != this && other.isEntityAlive()) other.change(player, DryadMood.SAW_STRUCK);
			if (isEntityAlive()) change(player, DryadMood.STRUCK);
		}
		return hurt;
	}

	/** Some crops hurt whoever touches them, and she spends her days among them. */
	private boolean amongPlants(){
		int y = MathHelper.floor_double(boundingBox.minY + 0.1D);
		for (int x = MathHelper.floor_double(boundingBox.minX); x <= MathHelper.floor_double(boundingBox.maxX); x++) for (int z = MathHelper.floor_double(boundingBox.minZ); z <= MathHelper.floor_double(boundingBox.maxZ); z++)
			if (Plants.isPlant(worldObj, x, y, z, worldObj.getBlock(x, y, z))) return true;
		return false;
	}

	@Override
	public boolean attackEntityAsMob(Entity target){
		boolean hit = target.attackEntityFrom(DamageSource.causeMobDamage(this), (float)getEntityAttribute(SharedMonsterAttributes.attackDamage).getAttributeValue());
		if (hit){
			swingItem();
			if (target instanceof EntityLivingBase) ((EntityLivingBase)target).addPotionEffect(new PotionEffect(Potion.poison.id, 60, 0));
		}
		return hit;
	}

	/** True when she would fight this player now. */
	public boolean hates(EntityPlayer player){
		return worldObj.difficultySetting != EnumDifficulty.PEACEFUL && !player.capabilities.disableDamage && player.isEntityAlive() && moodTo(player) == DryadMood.HOSTILE;
	}

	// ---------------------------------------------------------------- what she carries

	public List<ItemStack> bag(){
		return bag;
	}

	/** Puts it in her bag. What does not fit falls to the ground. */
	public void carry(ItemStack stack){
		for (ItemStack in : bag){
			if (!in.isItemEqual(stack) || !ItemStack.areItemStackTagsEqual(in, stack)) continue;
			int n = Math.min(stack.stackSize, in.getMaxStackSize() - in.stackSize);
			if (n <= 0) continue;
			in.stackSize += n;
			stack.stackSize -= n;
			if (stack.stackSize <= 0) return;
		}
		if (bag.size() < BAG) bag.add(stack);
		else entityDropItem(stack, 0.5F);
	}

	public void picked(){
		pickedAt = ticksExisted;
	}

	/** How long ago, in ticks, she picked something. */
	public int sincePicked(){
		return ticksExisted - pickedAt;
	}

	public void emptyBag(){
		for (ItemStack stack : bag) entityDropItem(stack, 0.5F);
		bag.clear();
	}

	@Override
	public void writeEntityToNBT(NBTTagCompound tag){
		super.writeEntityToNBT(tag);
		mood.write(tag);
		tag.setByte("DryadOrder", (byte)order);
		if (friend != null) tag.setString("DryadFriend", friend.toString());
		if (home != null) tag.setIntArray("DryadHome", new int[]{home.posX, home.posY, home.posZ});
		NBTTagList list = new NBTTagList();
		for (ItemStack stack : bag) list.appendTag(stack.writeToNBT(new NBTTagCompound()));
		tag.setTag("DryadBag", list);
	}

	@Override
	public void readEntityFromNBT(NBTTagCompound tag){
		super.readEntityFromNBT(tag);
		mood.read(tag);
		free();
		try {
			if (tag.hasKey("DryadFriend")) friend = UUID.fromString(tag.getString("DryadFriend"));
		} catch (IllegalArgumentException ignored){
			// she is nobody's then
		}
		int[] at = tag.getIntArray("DryadHome");
		if (at.length == 3) home = new ChunkCoordinates(at[0], at[1], at[2]);
		order = tag.getByte("DryadOrder");
		if (friend == null || order < FREE || order > FOLLOWS || order == TENDS && home == null) free();
		bag.clear();
		NBTTagList list = tag.getTagList("DryadBag", 10);
		for (int i = 0; i < list.tagCount(); i++){
			ItemStack stack = ItemStack.loadItemStackFromNBT(list.getCompoundTagAt(i));
			if (stack != null) bag.add(stack);
		}
	}

	// ---------------------------------------------------------------- from tick to tick

	@Override
	public void onLivingUpdate(){
		updateArmSwingProgress();
		super.onLivingUpdate();
	}

	@Override
	public void onUpdate(){
		super.onUpdate();
		if (worldObj.isRemote) show();
		else {
			if (giftWait > 0) giftWait--;
			if (ticksExisted % 400 == 0) mood.forgive();
			if (ticksExisted % 60 == 0 && getAttackTarget() == null) heal(0.5F);
			if (ticksExisted % 10 == 0){
				EntityPlayer near = worldObj.getClosestPlayerToEntity(this, 24);
				byte seen = (byte)(getAttackTarget() != null ? DryadMood.HOSTILE : near == null ? DryadMood.WARY : moodTo(near));
				dataWatcher.updateObject(MOOD, seen);
				EntityLivingBase target = getAttackTarget();
				if (target instanceof EntityPlayer && !hates((EntityPlayer)target)) setAttackTarget(null);
			}
		}
	}

	private void show(){
		handBefore = hand;
		hand = Math.max(0, Math.min(1, hand + (hands() == GROWS ? 0.08F : -0.08F)));
		if (rand.nextInt(100) == 3){
			AMParticle effect = (AMParticle)AMCore.proxy.particleManager.spawn(worldObj, "hr_sparkles_1", posX, posY + 2, posZ);
			if (effect != null){
				effect.AddParticleController(new ParticleOrbitEntity(effect, this, rand.nextDouble() * 0.2 + 0.2, 1, false));
				effect.setIgnoreMaxAge(false);
				boolean angry = shownMood() == DryadMood.HOSTILE;
				effect.setRGBColorF(angry ? 0.8f : 0.1f, angry ? 0.2f : 0.8f, 0.1f);
			}
		}
		if (hands() != IDLE && ticksExisted % 3 == 0){
			// leaves rise from the ground in front of her while she works
			double yaw = Math.toRadians(renderYawOffset), far = 1.2D;
			AMParticle leaf = (AMParticle)AMCore.proxy.particleManager.spawn(worldObj, "plant", posX - Math.sin(yaw) * far, posY + 0.2D, posZ + Math.cos(yaw) * far);
			if (leaf != null){
				leaf.addRandomOffset(2.4, 0.3, 2.4);
				leaf.AddParticleController(new ParticleFloatUpward(leaf, 0.02f, 0.05f, 1, false));
				leaf.setMaxAge(20);
				leaf.setParticleScale(0.1f);
			}
		}
	}

	@Override
	public void handleHealthUpdate(byte state){
		if (state != 18 && state != 13){
			super.handleHealthUpdate(state);
			return;
		}
		for (int i = 0; i < 6; i++)
			worldObj.spawnParticle(state == 18 ? "heart" : "angryVillager", posX + rand.nextFloat() - 0.5D, posY + 1.2D + rand.nextFloat(), posZ + rand.nextFloat() - 0.5D, 0, 0.05D, 0);
	}

	/** Her feet are light: she does not ruin a field by walking on it. */
	@Override
	protected void updateFallState(double fallen, boolean onGround){
		if (onGround && worldObj.getBlock(MathHelper.floor_double(posX), MathHelper.floor_double(posY - 0.2D), MathHelper.floor_double(posZ)) instanceof BlockFarmland) fallDistance = 0;
		super.updateFallState(fallen, onGround);
	}

	// ---------------------------------------------------------------- where she lives and how she ends

	@Override
	protected boolean canDespawn(){
		return AMCore.config.canDraydsDespawn() && friend == null && bag.isEmpty() && !atHome();
	}

	private boolean atHome(){
		return worldObj.getBiomeGenForCoords(MathHelper.floor_double(posX), MathHelper.floor_double(posZ)) == BiomeWitchwoodForest.instance;
	}

	@Override
	protected Item getDropItem(){
		return null;
	}

	@Override
	protected void dropFewItems(boolean par1, int par2){
		if (rand.nextInt(10) == 3) this.entityDropItem(new ItemStack(ItemsCommonProxy.essence, 1, 8), 0.0f);
	}

	@Override
	public void onDeath(DamageSource par1DamageSource){
		if (!worldObj.isRemote) emptyBag();
		// who defends himself from one that hates people does not call the reaper
		if (par1DamageSource.getSourceOfDamage() instanceof EntityPlayer && mood.temper() != DryadMood.HOSTILE){
			BossSpawnHelper.instance.onDryadKilled(this);
		}
		super.onDeath(par1DamageSource);
	}

	@Override
	public boolean getCanSpawnHere(){
		if (!SpawnBlacklists.entityCanSpawnHere(this.posX, this.posZ, worldObj, this))
			return false;
		return super.getCanSpawnHere();
	}
}

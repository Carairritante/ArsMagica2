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
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

import java.util.List;
import java.util.UUID;

/**
 * A girl of the witchwoods. She makes plants grow wherever she lives. What she is to a player depends on her temper and on
 * how he treats her and the trees (DryadMood): wary, friendly or hostile. A friend can ask her to follow, or to stay and look
 * after a field. She never picks anything: her blessing makes what grows around her grow faster.
 */
public class EntityDryad extends EntityCreature{

	public static final int FREE = 0, TENDS = 1, FOLLOWS = 2;
	/** What she is doing with her hands, for who sees her. */
	public static final int IDLE = 0, BLESSES = 1;
	/** How far from the place where she was asked to stay she strolls, how long a blessing takes, in ticks, and how many waves it sends. */
	public static final int STROLL = 5, BLESSING = 110, WAVES = 4;
	private static final int MOOD = 20, HANDS = 21;

	private final DryadMood mood;
	private int order = FREE;
	private UUID friend;
	private ChunkCoordinates home;
	private int giftWait;
	/** 0 to 1: how far her hand is up. Only where she is seen. */
	private float hand, handBefore;
	/** How long she has been blessing. Only where she is seen. */
	private int blessed;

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
		tasks.addTask(7, new DryadAI.Bless(this));
		tasks.addTask(8, new DryadAI.Wander(this));
		tasks.addTask(9, new EntityAIWatchClosest(this, EntityPlayer.class, 6F));
		tasks.addTask(10, new EntityAILookIdle(this));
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

	/** How far, from 0 to 1, the wave that is going out has gone after so many ticks of a blessing. */
	public static double wave(int time){
		int start = 14, each = (BLESSING - start) / WAVES;
		return time < start ? 0 : (time - start) % each / (double)(each - 1);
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

	@Override
	public void writeEntityToNBT(NBTTagCompound tag){
		super.writeEntityToNBT(tag);
		mood.write(tag);
		tag.setByte("DryadOrder", (byte)order);
		if (friend != null) tag.setString("DryadFriend", friend.toString());
		if (home != null) tag.setIntArray("DryadHome", new int[]{home.posX, home.posY, home.posZ});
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
		hand = Math.max(0, Math.min(1, hand + (hands() == BLESSES ? 0.08F : -0.08F)));
		if (rand.nextInt(100) == 3){
			AMParticle effect = (AMParticle)AMCore.proxy.particleManager.spawn(worldObj, "hr_sparkles_1", posX, posY + 2, posZ);
			if (effect != null){
				effect.AddParticleController(new ParticleOrbitEntity(effect, this, rand.nextDouble() * 0.2 + 0.2, 1, false));
				effect.setIgnoreMaxAge(false);
				boolean angry = shownMood() == DryadMood.HOSTILE;
				effect.setRGBColorF(angry ? 0.8f : 0.1f, angry ? 0.2f : 0.8f, 0.1f);
			}
		}
		if (hands() != BLESSES) blessed = 0;
		else showBlessing(blessed++);
	}

	/** The wave on the ground, and a glitter on every plant that it reaches. */
	private void showBlessing(int time){
		double reach = AMCore.config.dryadsBlessing(), far = wave(time) * reach;
		if (far <= 0) return;
		int n = 6 + (int)(far * 2.2D);
		double turn = rand.nextDouble() * Math.PI;
		for (int i = 0; i < n; i++){
			double way = turn + Math.PI * 2 * i / n, x = posX + Math.cos(way) * far, z = posZ + Math.sin(way) * far;
			int bx = MathHelper.floor_double(x), bz = MathHelper.floor_double(z), by = MathHelper.floor_double(posY) + 3, low = by - 6;
			while (by > low && !worldObj.getBlock(bx, by - 1, bz).getMaterial().blocksMovement()) by--;
			if (by == low) continue;
			boolean plant = Plants.isPlant(worldObj, bx, by, bz, worldObj.getBlock(bx, by, bz));
			if (plant) worldObj.spawnParticle("happyVillager", bx + rand.nextDouble(), by + 0.3D + rand.nextDouble() * 0.7D, bz + rand.nextDouble(), 0, 0.02D, 0);
			if (!plant && i % 2 != 0) continue;
			AMParticle light = (AMParticle)AMCore.proxy.particleManager.spawn(worldObj, i % 4 == 0 ? "plant" : "hr_sparkles_1", x, by + 0.15D, z);
			if (light == null) continue;
			light.AddParticleController(new ParticleFloatUpward(light, 0.01f, 0.03f, 1, false));
			light.setIgnoreMaxAge(false);
			light.setMaxAge(12 + rand.nextInt(8));
			light.setParticleScale(0.12f);
			if (i % 4 != 0) light.setRGBColorF(0.75f, 1f, 0.35f);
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
		return AMCore.config.canDraydsDespawn() && friend == null && !atHome();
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

package am2.entities;

import am2.AMCore;
import am2.bosses.BossSpawnHelper;
import am2.entities.dryad.*;
import am2.items.ItemEssence;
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
import net.minecraft.world.WorldServer;

import java.util.List;
import java.util.UUID;

/**
 * A girl of the witchwoods. She makes plants grow wherever she lives. What she is to a player depends on her temper and on
 * how he treats her and the trees (DryadMood): wary, friendly or hostile. A friend can ask her to follow, or to stay and look
 * after a field. She never picks anything: her blessing makes what grows around her grow faster. Left alone she guards a tree and
 * the land around it, and lives her own life (DryadLife); now and then she asks for something (DryadWish).
 */
public class EntityDryad extends EntityCreature{

	public static final int FREE = 0, TENDS = 1, FOLLOWS = 2;
	/** What she is doing, for who sees her. */
	public static final int IDLE = 0, BLESSES = 1, SITS = 2, SLEEPS = 3, DANCES = 4, TOUCHES = 5, POSES = 6;
	/** How far from the place where she was asked to stay she strolls, how long a blessing takes, in ticks, and how many waves it sends. */
	public static final int STROLL = 5, BLESSING = 110, WAVES = 4;
	/** How far the land goes that she guards around her tree. */
	public static final int LAND = 16;
	private static final int MOOD = 20, HANDS = 21;

	private final DryadMood mood;
	private int order = FREE;
	private UUID friend;
	private ChunkCoordinates home;
	private final DryadWish wish = new DryadWish(this);
	private ChunkCoordinates tree;
	private int giftWait, warnWait;
	private boolean blessSoon, weak;
	/** 0 to 1: how far she is in each pose, and how long she has been in it. Only where she is seen. */
	private final float[] pose = new float[POSES], poseBefore = new float[POSES];
	private int posed;
	/** How far the flower in her hair is open, and how withered it is. Only where she is seen. */
	private float bloom = -1, bloomBefore, wither, witherBefore;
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
		tasks.addTask(7, new DryadLife.Sleep(this));
		tasks.addTask(8, new DryadAI.Bless(this));
		tasks.addTask(9, new DryadLife.Dance(this));
		tasks.addTask(10, new DryadLife.Smell(this));
		tasks.addTask(11, new DryadLife.Bank(this));
		tasks.addTask(12, new DryadAI.Wander(this));
		tasks.addTask(13, new EntityAIWatchClosest(this, EntityPlayer.class, 6F));
		tasks.addTask(14, new EntityAILookIdle(this));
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

	public float posed(int which, float partial){
		return poseBefore[which] + (pose[which] - poseBefore[which]) * partial;
	}

	/** For how long she has been in the pose that she is in now, in ticks. */
	public int posedFor(){
		return posed;
	}

	public float bloom(float partial){
		return bloomBefore + (bloom - bloomBefore) * partial;
	}

	public float wither(float partial){
		return witherBefore + (wither - witherBefore) * partial;
	}

	public DryadWish wish(){
		return wish;
	}

	/** The tree that she guards, or null. */
	public ChunkCoordinates tree(){
		return tree;
	}

	public boolean guards(int x, int z){
		return tree != null && (x - tree.posX) * (x - tree.posX) + (z - tree.posZ) * (z - tree.posZ) <= LAND * LAND;
	}

	public void blessSoon(){
		blessSoon = true;
	}

	/** Whether somebody earned a blessing just now. Asked once. */
	public boolean askedToBless(){
		boolean soon = blessSoon;
		blessSoon = false;
		return soon;
	}

	/** Too badly hurt to go on fighting for somebody. */
	public boolean weak(){
		return weak;
	}

	public boolean inRain(){
		return worldObj.isRaining() && worldObj.canLightningStrikeAt(MathHelper.floor_double(posX), MathHelper.floor_double(posY + height), MathHelper.floor_double(posZ));
	}

	/** Turns all of her to a place. */
	public void turnTo(double x, double z){
		rotationYaw = rotationYawHead = renderYawOffset = (float)Math.toDegrees(Math.atan2(posX - x, z - posZ));
		rotationPitch = 0;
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

	/** She says one of several lines about something to a player. */
	public void speak(EntityPlayer player, String what, int ways, Object... with){
		player.addChatMessage(new ChatComponentTranslation("am2.dryad.says", func_145748_c_(), new ChatComponentTranslation("am2.dryad." + what + "." + rand.nextInt(ways), with)));
	}

	/** Who hears her when she speaks up: her friend, or else who is close and has not made her angry. */
	public EntityPlayer listener(){
		EntityPlayer friend = friend();
		if (friend != null && getDistanceSqToEntity(friend) < 24 * 24) return friend;
		EntityPlayer near = worldObj.getClosestPlayerToEntity(this, 10);
		return near == null || moodTo(near) == DryadMood.HOSTILE ? null : near;
	}

	/** Tells who fells a tree on her land to stop. */
	public void warn(EntityPlayer player){
		if (warnWait > 0 || moodTo(player) == DryadMood.HOSTILE) return;
		warnWait = 600;
		speak(player, "warn", 2);
	}

	private void free(){
		order = FREE;
		friend = null;
		home = null;
	}

	@Override
	protected boolean interact(EntityPlayer player){
		ItemStack held = player.getCurrentEquippedItem();
		int days = worth(held);
		if (days > 0){
			if (worldObj.isRemote || giftWait > 0) return true;
			giftWait = 20;
			accept(player, held, days);
			return true;
		}
		if (held != null || shownMood() == DryadMood.HOSTILE) return super.interact(player);
		if (worldObj.isRemote) return true;
		if (moodTo(player) == DryadMood.HOSTILE) return super.interact(player);
		if (player.isSneaking() || moodTo(player) != DryadMood.FRIENDLY){
			wish.talk(player);
			return true;
		}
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

	/** For how many days she blesses a field in return for this, or 0 when it is nothing to her. */
	private static int worth(ItemStack held){
		if (held == null) return 0;
		if (held.getItem() == ItemsCommonProxy.essence) return held.getItemDamage() <= ItemEssence.META_ENDER ? 3 : 0;
		Block block = Block.getBlockFromItem(held.getItem());
		return block instanceof BlockSapling || Plants.isFlower(block) ? 1 : 0;
	}

	/** Takes a gift. A friend gets a blessing for the field where she stands in return. */
	private void accept(EntityPlayer player, ItemStack held, int days){
		boolean sapling = Block.getBlockFromItem(held.getItem()) instanceof BlockSapling;
		int x = MathHelper.floor_double(posX), y = MathHelper.floor_double(posY), z = MathHelper.floor_double(posZ), r = AMCore.config.dryadsBlessing();
		boolean field = Plants.field(worldObj, x, y, z, r, 8) >= 8;
		BlessedLands lands = BlessedLands.of(worldObj);
		long now = worldObj.getTotalWorldTime();
		if (field && mood.trust(player.getUniqueID()) >= DryadMood.LIMIT && lands.left(x, y, z, now) > BlessedLands.MOST - BlessedLands.DAY / 2){
			speak(player, "enough", 1);
			return;
		}
		if (!player.capabilities.isCreativeMode && --held.stackSize <= 0) player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
		heal(4);
		change(player, sapling ? DryadMood.GIFT : days > 1 ? DryadMood.ESSENCE : DryadMood.FLOWER);
		if (moodTo(player) != DryadMood.FRIENDLY) return;
		if (!field){
			speak(player, "nofield", 1);
			return;
		}
		long left = lands.bless(x, y, z, r, days * BlessedLands.DAY, now);
		speak(player, "blessed", 1, (int)((left + BlessedLands.DAY / 2) / BlessedLands.DAY));
		blessSoon();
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
		if (tree != null) tag.setIntArray("DryadTree", new int[]{tree.posX, tree.posY, tree.posZ});
		wish.write(tag);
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
		at = tag.getIntArray("DryadTree");
		tree = at.length == 3 ? new ChunkCoordinates(at[0], at[1], at[2]) : null;
		wish.read(tag);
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
			if (warnWait > 0) warnWait--;
			weak = getHealth() < getMaxHealth() * (weak ? 0.6F : 0.3F);
			if (ticksExisted % 20 == 0) wish.second();
			if (ticksExisted % 50 == 0) mend();
			if (ticksExisted % 100 == 5) lookForTree();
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
		int now = hands();
		posed = now != IDLE && pose[now] > 0 ? posed + 1 : 0;
		for (int i = 0; i < POSES; i++){
			poseBefore[i] = pose[i];
			pose[i] = Math.max(0, Math.min(1, pose[i] + (i == now ? 0.08F : -0.08F)));
		}
		if (now == SLEEPS || now == SITS || now == TOUCHES) prevRenderYawOffset = renderYawOffset = rotationYaw;
		float open = shownMood() == DryadMood.FRIENDLY ? 1 : 0, dead = shownMood() == DryadMood.HOSTILE ? 1 : 0;
		if (bloom < 0){
			bloom = open;
			wither = dead;
		}
		bloomBefore = bloom;
		witherBefore = wither;
		bloom += Math.max(-0.04F, Math.min(0.04F, open - bloom));
		wither += Math.max(-0.04F, Math.min(0.04F, dead - wither));
		if (now == TOUCHES && ticksExisted % 6 == 0){
			double way = Math.toRadians(rotationYaw);
			worldObj.spawnParticle("happyVillager", posX - 0.9D * Math.sin(way) + rand.nextGaussian() * 0.2D, posY + 0.3D + rand.nextDouble() * 0.5D, posZ + 0.9D * Math.cos(way) + rand.nextGaussian() * 0.2D, 0, 0.02D, 0);
		}
		if (now == DANCES && ticksExisted % 4 == 0) worldObj.spawnParticle("splash", posX + rand.nextGaussian() * 0.5D, posY + 0.1D, posZ + rand.nextGaussian() * 0.5D, 0, 0.1D, 0);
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

	/** Slowly heals her best friend, whom she follows. */
	private void mend(){
		EntityPlayer friend = order == FOLLOWS ? friend() : null;
		if (friend == null || !friend.isEntityAlive() || friend.getHealth() >= friend.getMaxHealth() || mood.trust(friend.getUniqueID()) < DryadMood.BEST || getDistanceSqToEntity(friend) > 144) return;
		friend.heal(1);
		if (getAttackTarget() == null) swingItem();
		((WorldServer)worldObj).func_147487_a("heart", friend.posX, friend.boundingBox.maxY + 0.2D, friend.posZ, 1, 0.3D, 0.1D, 0.3D, 0);
	}

	/** Left to herself, she takes a tree close by as her own. When it falls she looks for another. */
	private void lookForTree(){
		if (tree != null){
			if (!worldObj.blockExists(tree.posX, tree.posY, tree.posZ) || worldObj.getBlock(tree.posX, tree.posY, tree.posZ).isWood(worldObj, tree.posX, tree.posY, tree.posZ)) return;
			tree = null;
		}
		if (order != FREE) return;
		int cx = MathHelper.floor_double(posX), cy = MathHelper.floor_double(posY), cz = MathHelper.floor_double(posZ);
		int near = Integer.MAX_VALUE;
		for (int x = cx - 10; x <= cx + 10; x++) for (int z = cz - 10; z <= cz + 10; z++){
			int far = (x - cx) * (x - cx) + (z - cz) * (z - cz);
			if (far >= near || !worldObj.blockExists(x, cy, z)) continue;
			for (int y = cy - 3; y <= cy + 3; y++){
				if (!worldObj.getBlock(x, y, z).isWood(worldObj, x, y, z) || !worldObj.getBlock(x, y + 1, z).isWood(worldObj, x, y + 1, z)) continue;
				near = far;
				tree = new ChunkCoordinates(x, y, z);
				break;
			}
		}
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

package am2.entities.dryad;

import am2.entities.EntityDryad;
import am2.items.ItemEssence;
import am2.items.ItemOre;
import am2.items.ItemsCommonProxy;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import java.util.UUID;

/** What a dryad asks of the people who come by, and what she has to say about where she is. */
public final class DryadWish {
	public static final int NOTHING = 0, TREES = 1, FIRE = 2;
	private static final int SAPLINGS = 5, SOON = 6000, LATER = 2 * BlessedLands.DAY;
	/** How long she puts up with a place before she says something, and how often she says it, in ticks. */
	public static final int PATIENCE = 3600;

	private final EntityDryad dryad;
	private int want, left;
	private UUID from;
	private long until, next, nextFire;
	/** For how long she has been away from the sun, and from everything green. */
	private int dark, barren;

	public DryadWish(EntityDryad dryad){
		this.dryad = dryad;
	}

	public int want(){
		return want;
	}

	/** Every second, on the server. */
	public void second(){
		World world = dryad.worldObj;
		int x = MathHelper.floor_double(dryad.posX), y = MathHelper.floor_double(dryad.posY), z = MathHelper.floor_double(dryad.posZ);
		boolean sun = !world.provider.hasNoSky && world.getSavedLightValue(net.minecraft.world.EnumSkyBlock.Sky, x, y + 1, z) >= 9;
		dark = sun ? Math.max(0, dark - 200) : dark + 20;
		if (dark >= PATIENCE && dark % PATIENCE < 20) speakAloud("dark", 3);
		if (dryad.ticksExisted % 100 >= 20) return;
		barren = green(world, x, y, z) ? 0 : barren + 100;
		if (barren >= PATIENCE && (barren + PATIENCE / 2) % PATIENCE < 100) speakAloud("barren", 3);
		wish(world, x, y, z);
	}

	private void speakAloud(String what, int ways){
		EntityPlayer to = dryad.listener();
		if (to != null) dryad.speak(to, what, ways);
	}

	private static boolean green(World world, int x, int y, int z){
		for (int i = x - 8; i <= x + 8; i++) for (int k = z - 8; k <= z + 8; k++){
			if (!world.blockExists(i, y, k)) return true;
			for (int j = y - 4; j <= y + 5; j++){
				Block block = world.getBlock(i, j, k);
				if (block.getMaterial() == Material.air) continue;
				Material material = block.getMaterial();
				if (material == Material.plants || material == Material.vine || material == Material.leaves || block.isWood(world, i, j, k)) return true;
			}
		}
		return false;
	}

	private void wish(World world, int x, int y, int z){
		long now = world.getTotalWorldTime();
		if (next == 0) next = now + 600 + dryad.getRNG().nextInt(SOON);
		if (want != NOTHING){
			EntityPlayer helper = helper();
			if (now > until || want == FIRE && helper == null && fires(world, x, y, z) == 0) give(NOTHING);
			else if (want == FIRE && fires(world, x, y, z) == 0) thank(helper);
			return;
		}
		if (dryad.order() == EntityDryad.FOLLOWS || dryad.getAttackTarget() != null || dryad.hands() == EntityDryad.SLEEPS) return;
		EntityPlayer to = dryad.listener();
		if (to == null) return;
		if (now >= nextFire && fires(world, x, y, z) > 0) ask(FIRE, 0, to, now + 2400);
		else if (now >= next && !DryadLife.night(world) && dryad.getRNG().nextInt(3) == 0) ask(TREES, SAPLINGS, to, now + BlessedLands.DAY);
	}

	/** Asks something of this player. */
	public void ask(int what, int many, EntityPlayer to, long until){
		want = what;
		left = many;
		from = to.getUniqueID();
		this.until = until;
		remind(to);
	}

	private void remind(EntityPlayer to){
		if (want == FIRE) dryad.speak(to, "fire", 1);
		else dryad.speak(to, "trees", 1, left);
	}

	private EntityPlayer helper(){
		EntityPlayer helper = from == null ? null : dryad.worldObj.func_152378_a(from);
		return helper != null && helper.getDistanceSqToEntity(dryad) < 24 * 24 ? helper : null;
	}

	private static int fires(World world, int x, int y, int z){
		int n = 0;
		for (int i = x - 10; i <= x + 10; i++) for (int k = z - 10; k <= z + 10; k++){
			if (!world.blockExists(i, y, k)) continue;
			for (int j = y - 4; j <= y + 6; j++) if (world.getBlock(i, j, k).getMaterial() == Material.fire) n++;
		}
		return n;
	}

	/** Somebody planted a sapling close to her, or took one away again. */
	public void planted(EntityPlayer player, int by){
		if (want != TREES || !player.getUniqueID().equals(from)) return;
		left = Math.min(SAPLINGS, left - by);
		if (left <= 0) thank(player);
		else if (by > 0) remind(player);
	}

	private void give(int nothing){
		want = nothing;
		from = null;
		next = Math.max(next, dryad.worldObj.getTotalWorldTime() + BlessedLands.DAY / 2);
	}

	/** Trust, and something rare from the woods. */
	private void thank(EntityPlayer player){
		long now = dryad.worldObj.getTotalWorldTime();
		if (want == FIRE) nextFire = now + LATER;
		else next = now + LATER;
		give(NOTHING);
		dryad.speak(player, "thanks", 2);
		dryad.change(player, DryadMood.HELPED);
		ItemStack[] rare = {
				new ItemStack(ItemsCommonProxy.essence, 3, ItemEssence.META_NATURE), new ItemStack(ItemsCommonProxy.essence, 2, ItemEssence.META_LIFE),
				new ItemStack(ItemsCommonProxy.itemOre, 2, ItemOre.META_SUNSTONE), new ItemStack(ItemsCommonProxy.itemOre, 2, ItemOre.META_MOONSTONE),
				new ItemStack(ItemsCommonProxy.itemOre, 1, ItemOre.META_IMBUEDMOONFLOWER), new ItemStack(ItemsCommonProxy.itemOre, 1, ItemOre.META_RAINROCKROSE)};
		dryad.swingItem();
		dryad.entityDropItem(rare[dryad.getRNG().nextInt(rare.length)], 1);
	}

	/** What is on her mind, for who talks to her. */
	public void talk(EntityPlayer to){
		World world = dryad.worldObj;
		if (want != NOTHING && to.getUniqueID().equals(from)) remind(to);
		else if (dark >= PATIENCE / 3) dryad.speak(to, "dark", 3);
		else if (barren >= PATIENCE / 3) dryad.speak(to, "barren", 3);
		else if (dryad.hands() == EntityDryad.SLEEPS) dryad.speak(to, "sleepy", 1);
		else if (dryad.inRain()) dryad.speak(to, "rain", 2);
		else if (dryad.mood().trust(to.getUniqueID()) >= DryadMood.BEST) dryad.speak(to, "talk.best", 2);
		else if (dryad.moodTo(to) == DryadMood.FRIENDLY) dryad.speak(to, "talk.friendly", 3);
		else dryad.speak(to, "talk.wary", 3);
	}

	public void write(NBTTagCompound tag){
		tag.setByte("DryadWant", (byte)want);
		tag.setByte("DryadWantLeft", (byte)left);
		if (from != null) tag.setString("DryadWantFrom", from.toString());
		tag.setLong("DryadWantUntil", until);
		tag.setLong("DryadNext", next);
		tag.setLong("DryadNextFire", nextFire);
		tag.setInteger("DryadDark", dark);
		tag.setInteger("DryadBarren", barren);
	}

	public void read(NBTTagCompound tag){
		want = tag.getByte("DryadWant");
		left = tag.getByte("DryadWantLeft");
		from = null;
		try {
			if (tag.hasKey("DryadWantFrom")) from = UUID.fromString(tag.getString("DryadWantFrom"));
		} catch (IllegalArgumentException ignored){
			// nobody then
		}
		if (from == null || want < NOTHING || want > FIRE) want = NOTHING;
		until = tag.getLong("DryadWantUntil");
		next = tag.getLong("DryadNext");
		nextFire = tag.getLong("DryadNextFire");
		dark = tag.getInteger("DryadDark");
		barren = tag.getInteger("DryadBarren");
	}
}

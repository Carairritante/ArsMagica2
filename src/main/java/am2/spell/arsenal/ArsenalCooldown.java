package am2.spell.arsenal;

import am2.AMCore;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** The wait between two Arsenals: kept on the player, so it survives death, logging out and handing the spell over. */
final class ArsenalCooldown {
	private static final String KEY = "AM2ArsenalReadyAt";

	/** Ticks after a cast in which the held button does not start another channel. */
	private static final int LOCKOUT = 60;
	/** Ticks the same refusal is not said again: a held button asks every few ticks. */
	private static final int QUIET = 40;
	private static final Map<UUID, Long> LOCKS = new HashMap<UUID, Long>();
	private static final Map<UUID, Object[]> SAID = new HashMap<UUID, Object[]>();

	private ArsenalCooldown(){}

	/** After the Arsenal fires the player is most likely still holding the button: that must not start another. */
	static void lock(EntityPlayer player){
		LOCKS.put(player.getUniqueID(), now() + LOCKOUT);
	}

	static boolean locked(EntityPlayer player){
		Long until = LOCKS.get(player.getUniqueID());
		return until != null && now() < until;
	}

	/** Whether this refusal is worth saying: not the same one again within two seconds. */
	static boolean shouldTell(EntityPlayer player, String key){
		Object[] last = SAID.get(player.getUniqueID());
		long now = now();
		if (last != null && last[0].equals(key) && now < (Long)last[1]) return false;
		SAID.put(player.getUniqueID(), new Object[]{key, now + QUIET});
		return true;
	}

	private static NBTTagCompound saved(EntityPlayer player){
		NBTTagCompound data = player.getEntityData();
		if (!data.hasKey(EntityPlayer.PERSISTED_NBT_TAG, 10)) data.setTag(EntityPlayer.PERSISTED_NBT_TAG, new NBTTagCompound());
		return data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
	}

	/** One clock for every dimension. */
	private static long now(){
		WorldServer overworld = MinecraftServer.getServer().worldServerForDimension(0);
		return overworld.getTotalWorldTime();
	}

	static long ticksLeft(EntityPlayer player){
		if (player.capabilities.isCreativeMode) return 0L;
		// a wait saved before the options were shortened does not outlast them
		long longest = 20L * Math.max(AMCore.config.arsenalCooldownSeconds(), AMCore.config.arsenalCooldownInfinitySeconds());
		return Math.min(longest, ArsenalRules.ticksLeft(saved(player).getLong(KEY), now()));
	}

	static void start(EntityPlayer player, boolean withInfinity, double power){
		if (player.capabilities.isCreativeMode) return;
		int seconds = withInfinity ? AMCore.config.arsenalCooldownInfinitySeconds() : AMCore.config.arsenalCooldownSeconds();
		saved(player).setLong(KEY, ArsenalRules.readyAt(now(), (int)Math.ceil(seconds * power)));
	}
}

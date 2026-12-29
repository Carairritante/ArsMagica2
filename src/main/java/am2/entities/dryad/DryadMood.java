package am2.entities.dryad;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * What a dryad thinks of each player: trust from -100 to 100. Each dryad is born with a temper, which is where her trust in a
 * stranger starts and where it slowly goes back to.
 */
public final class DryadMood {
	public static final int WARY = 0, FRIENDLY = 1, HOSTILE = 2;
	public static final int LIMIT = 100, FRIEND = 30, FOE = -30, BEST = 90;
	/** What changes her trust. */
	public static final int GIFT = 20, PLANTED = 5, STRUCK = -40, SAW_STRUCK = -20, FELLED = -3, FELLED_GUARDED = -10, HELPED = 25, FLOWER = 5, ESSENCE = 10;
	/** Where the trust in a stranger starts, by temper. */
	private static final int[] START = {0, 40, -50};

	private int temper;
	private final Map<UUID, Integer> trust = new HashMap<UUID, Integer>();

	public DryadMood(int temper){
		this.temper = temper;
	}

	/** Most are wary, one in four is friendly and one in seven hates people. */
	public static int randomTemper(Random random){
		int n = random.nextInt(28);
		return n < 7 ? FRIENDLY : n < 11 ? HOSTILE : WARY;
	}

	public int temper(){
		return temper;
	}

	public int trust(UUID player){
		Integer known = trust.get(player);
		return known == null ? START[temper] : known;
	}

	public int mood(UUID player){
		return moodOf(trust(player));
	}

	static int moodOf(int trust){
		return trust >= FRIEND ? FRIENDLY : trust <= FOE ? HOSTILE : WARY;
	}

	/** True when her mood towards the player is another one after this. */
	public boolean change(UUID player, int by){
		int before = mood(player);
		trust.put(player, Math.max(-LIMIT, Math.min(LIMIT, trust(player) + by)));
		return mood(player) != before;
	}

	public boolean knows(UUID player){
		return trust.containsKey(player);
	}

	/** She forgets an offence bit by bit. What friends did for her she keeps. */
	public void forgive(){
		for (Map.Entry<UUID, Integer> e : trust.entrySet()) if (e.getValue() < START[temper]) e.setValue(e.getValue() + 1);
	}

	public void write(NBTTagCompound tag){
		tag.setByte("DryadTemper", (byte)temper);
		NBTTagList list = new NBTTagList();
		for (Map.Entry<UUID, Integer> e : trust.entrySet()){
			NBTTagCompound one = new NBTTagCompound();
			one.setLong("Most", e.getKey().getMostSignificantBits());
			one.setLong("Least", e.getKey().getLeastSignificantBits());
			one.setInteger("Trust", e.getValue());
			list.appendTag(one);
		}
		tag.setTag("DryadTrust", list);
	}

	/** Dryads saved before they had moods keep the temper that they were just given. */
	public void read(NBTTagCompound tag){
		if (!tag.hasKey("DryadTemper")) return;
		temper = Math.max(0, Math.min(2, tag.getByte("DryadTemper")));
		trust.clear();
		NBTTagList list = tag.getTagList("DryadTrust", 10);
		for (int i = 0; i < list.tagCount(); i++){
			NBTTagCompound one = list.getCompoundTagAt(i);
			trust.put(new UUID(one.getLong("Most"), one.getLong("Least")), Math.max(-LIMIT, Math.min(LIMIT, one.getInteger("Trust"))));
		}
	}
}

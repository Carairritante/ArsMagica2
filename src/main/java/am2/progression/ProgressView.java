package am2.progression;

import net.minecraft.nbt.NBTTagCompound;

/** The client's copy of what only the server knows about its own player. Nothing here decides anything. */
public final class ProgressView{
	private ProgressView(){}

	private static NBTTagCompound seen = new NBTTagCompound();

	public static void receive(NBTTagCompound data){
		seen = data == null ? new NBTTagCompound() : data;
	}

	public static boolean step(String key){
		return seen.getCompoundTag("steps").getBoolean(key);
	}

	/** The step being followed, or "". */
	public static String goal(){
		return seen.getString("goal");
	}

	public static MageRank rank(){
		return MageRank.at(seen.getInteger("rank"));
	}

	public static float inspiration(){
		return seen.getFloat("inspiration");
	}

	/** New mixes of effects rewarded today, and how many a day can have (0: turned off). */
	public static int mixesToday(){
		return seen.getInteger("mixToday");
	}

	public static int mixLimit(){
		return seen.getInteger("mixLimit");
	}

	public static int goldenLevel(){
		return seen.hasKey("goldenLevel") ? seen.getInteger("goldenLevel") : GoldenStage.FULL;
	}

	public static int fusionLevel(){
		return seen.hasKey("fusionLevel") ? seen.getInteger("fusionLevel") : 50;
	}
}

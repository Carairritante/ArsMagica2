package am2.progression;

import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

/** The switches of the progression ("progression" in AMCore.cfg). The defaults stand alone, so the rules can be tested without the game. */
public final class ProgressConfig{
	private ProgressConfig(){}

	public static final String CATEGORY = "progression";

	public static float xpMultiplier = 1F;
	public static float fightBonus = 1.5F;
	public static boolean routine = true;
	public static boolean sharedVictory = true;
	public static boolean deeds = true, deedsRetroactive = false;
	public static float deedMultiplier = 1F;
	public static int redPointEvery = 4;
	public static float mixPercent = 10F;
	public static int mixDaily = 5;
	public static boolean ranks = true;
	public static boolean goldenStages = false, fusionGrows = false;

	public static void load(Configuration config){
		config.addCustomCategoryComment(CATEGORY, "The road from magic level 1 to 99. The server's values are used.");
		xpMultiplier = number(config, "XP_Multiplier", 1.0, 0, 100, "Multiplies all the experience of casting. 1 = as designed, 2 = twice as fast, 0 = casting teaches nothing.");
		fightBonus = number(config, "XP_Fight_Bonus", 1.5, 1, 10, "How much more a cast teaches while fighting monsters (a blow given or taken in the last 10 seconds).");
		routine = config.get(CATEGORY, "XP_Routine", true, "Out of a fight, repeating the same component teaches less and less, down to a quarter; ten minutes of rest or a fight restore it. False turns it off.").getBoolean(true);
		sharedVictory = config.get(CATEGORY, "Shared_Guardian_Victory", true, "A defeated Guardian counts for everybody who fought it (three blows, or healing and shielding whoever fights), not only for the last blow. False: last blow only.").getBoolean(true);
		deeds = config.get(CATEGORY, "First_Time_Rewards", true, "The first victory over each Guardian, the World Fusion, each Silver and Golden spell and the first mastered affinity give magic experience.").getBoolean(true);
		deedMultiplier = number(config, "First_Time_Rewards_Multiplier", 1.0, 0, 100, "Multiplies those rewards.");
		deedsRetroactive = config.get(CATEGORY, "First_Time_Rewards_Retroactive", false, "True: whoever had already done those things before this version gets the rewards too, at the next login. False: only what is done from now on.").getBoolean(false);
		mixPercent = number(config, "New_Mix_Percent", 10, 0, 100, "The first time a player makes a group of two or more effects work together in a spell, it gives this percent of the experience of their current level. 0 turns it off.");
		mixDaily = Math.max(0, config.get(CATEGORY, "New_Mix_Per_Day", 5, "How many new groups are rewarded per player per day (the server's clock). The ones past that still count on another day.").getInt(5));
		redPointEvery = config.get(CATEGORY, "Red_Point_Every_Levels", 4, "After magic level 50, one red skill point every this many levels (4 = levels 54, 58... 98, twelve in all). 0 turns it off.").getInt(4);
		ranks = config.get(CATEGORY, "Ranks", true, "The names a mage earns by deeds (Apprentice, Mage, Arcane Master, Archmage, Ascended), told to the server and shown in the Compendium. Nothing else depends on them.").getBoolean(true);
		goldenStages = config.get(CATEGORY, "Golden_In_Stages", false, "False: Golden spells ask for magic level 90, as always. True: they can be learnt from level 60 with half the strength (Tornado up to F2), grow at 75 (three quarters, up to F4) and are whole at 90. The Guardians and the Silver spell are asked either way.").getBoolean(false);
		fusionGrows = config.get(CATEGORY, "World_Fusion_Grows", false, "False: the World Fusion gives its 80,000 mana at once, as always. True: whoever completes it from then on gets 40,000 at once and the rest little by little until level 99. Who already had it keeps everything.").getBoolean(false);
	}

	private static float number(Configuration config, String key, double value, double min, double max, String comment){
		Property property = config.get(CATEGORY, key, value, comment);
		return (float)Math.max(min, Math.min(max, property.getDouble(value)));
	}
}

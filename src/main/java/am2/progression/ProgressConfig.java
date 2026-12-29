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

	public static void load(Configuration config){
		config.addCustomCategoryComment(CATEGORY, "The road from magic level 1 to 99. The server's values are used.");
		xpMultiplier = number(config, "XP_Multiplier", 1.0, 0, 100, "Multiplies all the experience of casting. 1 = as designed, 2 = twice as fast, 0 = casting teaches nothing.");
		fightBonus = number(config, "XP_Fight_Bonus", 1.5, 1, 10, "How much more a cast teaches while fighting monsters (a blow given or taken in the last 10 seconds).");
		routine = config.get(CATEGORY, "XP_Routine", true, "Out of a fight, repeating the same component teaches less and less, down to a quarter; ten minutes of rest or a fight restore it. False turns it off.").getBoolean(true);
		sharedVictory = config.get(CATEGORY, "Shared_Guardian_Victory", true, "A defeated Guardian counts for everybody who fought it (three blows, or healing and shielding whoever fights), not only for the last blow. False: last blow only.").getBoolean(true);
	}

	private static float number(Configuration config, String key, double value, double min, double max, String comment){
		Property property = config.get(CATEGORY, key, value, comment);
		return (float)Math.max(min, Math.min(max, property.getDouble(value)));
	}
}

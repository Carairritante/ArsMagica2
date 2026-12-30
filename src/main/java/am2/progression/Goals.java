package am2.progression;

import am2.api.spell.enums.Affinity;
import am2.api.spell.enums.SkillTrees;
import am2.bosses.GuardianProgress;
import am2.cinematics.AMCinematics;
import am2.playerextensions.AffinityData;
import am2.playerextensions.ExtendedProperties;
import am2.playerextensions.SkillData;
import am2.playerextensions.VoiceVaultStorage;
import am2.skills.VocalResonance;
import am2.spell.SkillManager;
import am2.spell.SkillTreeManager;
import am2.spell.SpellUnlockManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentTranslation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Each step of the Journey and what it asks, the same on the server and in the Compendium. The last need of a step is
 * the step itself; the ones before it are what must come first. A step is done only when it was really done.
 */
public final class Goals{
	private Goals(){}

	/** The order in which a mage usually meets them; the first one that can be done now is the suggestion. */
	public static final String[] ORDER = {"awaken", "oculus", "inscribe", "altar", "obelisk", "spellbook", "refiner", "boss_water", "boss_earth",
			"affinity", "blackaurem", "prism", "battery", "silver", "boss_air", "boss_arcane", "boss_winter", "astral", "fusion", "boss_life", "boss_nature",
			"soulbound", "boss_lightning", "boss_fire", "boss_ender", "tornado", "arsenal", "colossus", "slash", "vocal", "vocal_aura", "orathion"};

	public static final float AFFINITY_DEPTH = 0.5F;

	/** One thing a step asks. Arguments that are {@link Name} are translated where they are shown. */
	public static final class Need{
		public final boolean met;
		public final String key;
		public final Object[] args;

		Need(boolean met, String key, Object... args){
			this.met = met;
			this.key = "am2.progress.need." + key;
			this.args = args;
		}

		ChatComponentTranslation line(){
			Object[] shown = args.clone();
			for (int i = 0; i < shown.length; i++) if (shown[i] instanceof Name) shown[i] = new ChatComponentTranslation(((Name)shown[i]).key);
			return new ChatComponentTranslation(key, shown);
		}
	}

	public static final class Name{
		public final String key;

		Name(String key){
			this.key = key;
		}
	}

	public static boolean exists(String step){
		return Arrays.asList(ORDER).contains(step);
	}

	public static boolean done(String step, EntityPlayer player){
		List<Need> needs = needs(step, player);
		return !needs.isEmpty() && needs.get(needs.size() - 1).met;
	}

	/** Everything before the step itself is met. */
	public static boolean ready(List<Need> needs){
		for (int i = 0; i < needs.size() - 1; i++) if (!needs.get(i).met) return false;
		return true;
	}

	/** The next thing that can be done today, or null when all is done. */
	public static String suggest(EntityPlayer player){
		String waiting = null;
		for (String step : ORDER){
			List<Need> needs = needs(step, player);
			if (needs.isEmpty() || needs.get(needs.size() - 1).met) continue;
			if (ready(needs)) return step;
			if (waiting == null) waiting = step;
		}
		return waiting;
	}

	public static List<Need> needs(String step, EntityPlayer player){
		List<Need> needs = new ArrayList<Need>();
		ExtendedProperties props = ExtendedProperties.For(player);
		SkillData skills = SkillData.For(player);
		if (props == null || skills == null) return needs;
		int level = props.getMagicLevel();
		boolean remote = player.worldObj != null && player.worldObj.isRemote;

		if (step.startsWith("boss_")){
			GuardianProgress guardian = GuardianProgress.valueOf(step.substring(5).toUpperCase(java.util.Locale.ROOT));
			int fit = ProgressRules.recommendedLevel(guardian.name());
			needs.add(new Need(guardian.beaten(props) || level >= fit, "prepared", fit, level));
			needs.add(new Need(guardian.beaten(props), "guardian", new Name(guardian.translation)));
		}else if ("awaken".equals(step)){
			needs.add(new Need(level >= 1, "compendium"));
		}else if ("oculus".equals(step)){
			needs.add(new Need(skills.getKnownShapes().length + skills.getKnownComponents().length > 0, "skill"));
		}else if ("affinity".equals(step)){
			float best = 0;
			for (Affinity affinity : Affinity.values())
				if (affinity != Affinity.NONE) best = Math.max(best, AffinityData.For(player).getAffinityDepth(affinity));
			needs.add(new Need(best >= AFFINITY_DEPTH, "affinity", Math.round(AFFINITY_DEPTH * 100), (int)(best * 100)));
		}else if ("fusion".equals(step)){
			int asked = remote ? ProgressView.fusionLevel() : AMCinematics.fusionLevel();
			needs.add(new Need(level >= asked, "level", asked, level));
			needs.add(beaten(GuardianProgress.WATER, props));
			needs.add(beaten(GuardianProgress.EARTH, props));
			needs.add(new Need(props.hasRitual, "fusion"));
		}else if ("silver".equals(step)){
			int known = 0;
			for (SkillTrees tree : new SkillTrees[]{SkillTrees.Offense, SkillTrees.Defense, SkillTrees.Utility}) known += SpellUnlockManager.countKnownSilverSkillsInTree(player, tree);
			needs.add(new Need(known > 0, "silver", known));
		}else if ("tornado".equals(step)){
			golden(needs, "Tornado", SkillTrees.Offense, player, props, skills, level, remote);
		}else if ("arsenal".equals(step)){
			golden(needs, "Arsenal", SkillTrees.Offense, player, props, skills, level, remote);
		}else if ("colossus".equals(step)){
			golden(needs, "ColossusHand", SkillTrees.Utility, player, props, skills, level, remote);
		}else if ("slash".equals(step)){
			golden(needs, "WorldSlash", SkillTrees.Offense, player, props, skills, level, remote);
		}else if ("vocal".equals(step)){
			needs.add(new Need(level >= VocalResonance.REQUIRED_MAGIC_LEVEL, "level", VocalResonance.REQUIRED_MAGIC_LEVEL, level));
			needs.add(new Need(VocalResonance.isUnlocked(player), "vocal"));
		}else if ("vocal_aura".equals(step)){
			needs.add(new Need(VocalResonance.isUnlocked(player), "vocal"));
			needs.add(new Need(vault(player), "vocal_aura"));
		}else if ("orathion".equals(step)){
			needs.add(new Need(props.hasRitual, "fusion"));
			needs.add(new Need(knows("ManaShield", skills), "manaShield"));
			needs.add(new Need(step(step, player, remote), "orathion"));
		}else if (exists(step)){
			needs.add(new Need(step(step, player, remote), step));
		}
		return needs;
	}

	private static void golden(List<Need> needs, String skill, SkillTrees tree, EntityPlayer player, ExtendedProperties props, SkillData skills, int level, boolean remote){
		GuardianProgress.Golden pair = GuardianProgress.Golden.forSkill(skill);
		int asked = remote ? ProgressView.goldenLevel() : GoldenStage.firstLevel();
		needs.add(new Need(level >= asked, "level", asked, level));
		needs.add(new Need(SpellUnlockManager.countKnownSilverSkillsInTree(player, tree) > 0, "silver." + tree.name().toLowerCase(java.util.Locale.ROOT)));
		needs.add(beaten(pair.first, props));
		needs.add(beaten(pair.second, props));
		needs.add(new Need(knows(skill, skills), "discover"));
	}

	private static Need beaten(GuardianProgress guardian, ExtendedProperties props){
		return new Need(guardian.beaten(props), "guardian", new Name(guardian.translation));
	}

	private static boolean knows(String skill, SkillData skills){
		am2.api.SkillTreeEntry entry = SkillTreeManager.instance.getSkillTreeEntry(SkillManager.instance.getSkill(skill));
		return entry != null && skills.isEntryKnown(entry);
	}

	private static boolean step(String step, EntityPlayer player, boolean remote){
		return remote ? ProgressView.step(step) : MageProgress.step(player, step);
	}

	private static boolean vault(EntityPlayer player){
		VoiceVaultStorage vault = VoiceVaultStorage.For(player);
		if (vault == null) return false;
		for (int i = 0; i < VoiceVaultStorage.NUM_SLOTS; i++) if (vault.getStackInSlot(i) != null || !vault.getWord(i).isEmpty()) return true;
		return false;
	}
}

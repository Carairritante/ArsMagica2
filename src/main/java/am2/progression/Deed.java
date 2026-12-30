package am2.progression;

import am2.api.SkillTreeEntry;
import am2.api.spell.component.interfaces.ISkillTreeEntry;
import am2.api.spell.enums.Affinity;
import am2.api.spell.enums.SkillPointTypes;
import am2.api.spell.enums.SkillTrees;
import am2.bosses.GuardianProgress;
import am2.playerextensions.AffinityData;
import am2.playerextensions.ExtendedProperties;
import am2.playerextensions.SkillData;
import am2.spell.SkillManager;
import am2.spell.SkillTreeManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;

import java.util.ArrayList;
import java.util.List;

/** Something a mage does for the first time only once, and that teaches more than any cast: a Guardian, a Silver spell, the World Fusion... */
public final class Deed{
	public static final String FUSION = "fusion", AFFINITY = "affinity", GUARDIAN = "guardian.", SKILL = "skill.";

	public final String key;
	public final float xp;
	private final IChatComponent name;

	private Deed(String key, float xp, IChatComponent name){
		this.key = key;
		this.xp = xp;
		this.name = name;
	}

	public IChatComponent name(){
		return name.createCopy();
	}

	/** Everything this player has already done, read from where the mod keeps it, so no path to it can be missed. */
	static List<Deed> done(EntityPlayer player){
		List<Deed> done = new ArrayList<Deed>();
		ExtendedProperties props = ExtendedProperties.For(player);
		for (GuardianProgress guardian : GuardianProgress.values())
			if (guardian.beaten(props)) done.add(new Deed(GUARDIAN + guardian.name(), guardianXp(guardian), new ChatComponentTranslation(guardian.translation)));
		if (props.hasRitual) done.add(new Deed(FUSION, ProgressRules.DEED_FUSION, new ChatComponentTranslation("am2.progress.fusion")));
		AffinityData affinities = AffinityData.For(player);
		for (Affinity affinity : Affinity.values()){
			if (affinity != Affinity.NONE && affinities.getAffinityDepth(affinity) >= 1F){
				done.add(new Deed(AFFINITY, ProgressRules.DEED_AFFINITY, new ChatComponentTranslation("am2.progress.affinity")));
				break;
			}
		}
		for (ISkillTreeEntry skill : silverAndGolden(player)){
			boolean golden = SkillTreeManager.instance.isGoldenSkill(skill);
			String id = SkillManager.instance.getSkillName(skill);
			done.add(new Deed(SKILL + id, golden ? ProgressRules.DEED_GOLDEN : ProgressRules.DEED_SILVER,
					new ChatComponentTranslation(golden ? "am2.progress.golden" : "am2.progress.silver",
					new ChatComponentTranslation("am2.spell." + id.toLowerCase(java.util.Locale.ROOT)))));
		}
		return done;
	}

	private static List<ISkillTreeEntry> silverAndGolden(EntityPlayer player){
		List<ISkillTreeEntry> known = new ArrayList<ISkillTreeEntry>();
		SkillData skills = SkillData.For(player);
		for (SkillTrees tree : new SkillTrees[]{SkillTrees.Offense, SkillTrees.Defense, SkillTrees.Utility})
			for (SkillTreeEntry entry : SkillTreeManager.instance.getTree(tree))
				if (entry != null && entry.registeredItem != null && skills.isEntryKnown(entry)
						&& SkillTreeManager.instance.getSkillPointTypeForPart(entry.registeredItem) == SkillPointTypes.SILVER) known.add(entry.registeredItem);
		return known;
	}

	/** By the colour of the orb it drops: the red ones are the last and the hardest. */
	public static float guardianXp(GuardianProgress guardian){
		switch (guardian){
			case WATER: case EARTH: return ProgressRules.DEED_BLUE;
			case FIRE: case WINTER: case NATURE: case ENDER: return ProgressRules.DEED_RED;
			default: return ProgressRules.DEED_GREEN;
		}
	}
}

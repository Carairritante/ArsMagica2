package am2.progression;

import am2.api.ArsMagicaApi;
import am2.api.spell.component.interfaces.ISkillTreeEntry;
import am2.api.spell.component.interfaces.ISpellComponent;
import am2.api.spell.enums.Affinity;
import am2.armor.ArmorHelper;
import am2.armor.infusions.GenericImbuement;
import am2.playerextensions.AffinityData;
import am2.playerextensions.ExtendedProperties;
import am2.playerextensions.SkillData;
import am2.spell.SkillManager;
import am2.spell.SkillTreeManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.util.FakePlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The experience of casting: how much a spell that worked teaches whoever cast it. Server only. */
public final class MageXp{
	private MageXp(){}

	/** What is known of a player only while they are here. */
	static final class Student{
		final ProgressRules.Reserve reserve = new ProgressRules.Reserve();
		long fightUntil = Long.MIN_VALUE;
		/** Needs of the followed step already met, one bit each; -1 before the first look. */
		int goalMet = -1;
		NBTTagCompound sent;
		/** Mixes not rewarded yet, and which of their effects already worked. */
		final Map<String, Set<Integer>> mixes = new HashMap<String, Set<Integer>>();
	}

	private static final Map<UUID, Student> STUDENTS = new HashMap<UUID, Student>();

	static Student of(EntityPlayer player){
		Student student = STUDENTS.get(player.getUniqueID());
		if (student == null) STUDENTS.put(player.getUniqueID(), student = new Student());
		return student;
	}

	static void left(EntityPlayer player){
		STUDENTS.remove(player.getUniqueID());
	}

	static void clear(){
		STUDENTS.clear();
	}

	static long now(){
		MinecraftServer server = MinecraftServer.getServer();
		return server == null ? 0 : server.getTickCounter();
	}

	/** A monster and this player traded a blow. */
	static void fought(EntityPlayer player){
		of(player).fightUntil = now() + ProgressRules.FIGHT_TICKS;
	}

	static boolean fighting(EntityPlayer player){
		Student student = STUDENTS.get(player.getUniqueID());
		return student != null && now() < student.fightUntil;
	}

	/**
	 * A component worked.
	 *
	 * @param mana what the spell cost this caster, with the discount of the affinities still on
	 */
	public static void cast(EntityLivingBase caster, ISpellComponent component, boolean channeled, float mana){
		if (!(caster instanceof EntityPlayer) || caster instanceof FakePlayer || caster.worldObj.isRemote) return;
		EntityPlayer player = (EntityPlayer)caster;
		ExtendedProperties props = ExtendedProperties.For(player);
		if (props == null || props.getMagicLevel() >= ExtendedProperties.maxMagicLevel) return;

		float cost = ProgressRules.undiscounted(mana, depth(player, component));
		if (channeled) cost *= ProgressRules.CHANNEL_COST;
		float xp = of(player).reserve.cast(component.getID(), cost, fighting(player), ProgressConfig.fightBonus, ProgressConfig.routine, now());
		if (xp <= 0) return;

		if (SkillData.For(player).isEntryKnown(SkillTreeManager.instance.getSkillTreeEntry(SkillManager.instance.getSkill("AffinityGains")))) xp *= 0.9F;
		ItemStack chest = player.getCurrentArmor(2);
		if (chest != null && ArmorHelper.isInfusionPreset(chest, GenericImbuement.magicXP)) xp *= 1.25F;
		xp *= player.getAttributeMap().getAttributeInstance(ArsMagicaApi.xpGainModifier).getAttributeValue();
		xp *= ProgressConfig.xpMultiplier;
		if (xp > 0) props.addMagicXP(xp + MageProgress.inspired(player, xp));
	}

	/** The spells that charge on their own, after the cast: what was really paid is what teaches. */
	public static void cast(EntityLivingBase caster, ISkillTreeEntry skill, float mana){
		if (skill instanceof ISpellComponent) cast(caster, (ISpellComponent)skill, false, mana);
	}

	/** The mean depth of the affinities of the component, 0 to 1: about the discount the whole spell had. */
	private static float depth(EntityPlayer player, ISpellComponent component){
		AffinityData data = AffinityData.For(player);
		float sum = 0;
		int count = 0;
		for (Affinity affinity : component.getAffinity()){
			sum += data.getAffinityDepth(affinity);
			count++;
		}
		return count == 0 ? 0 : sum / count;
	}
}

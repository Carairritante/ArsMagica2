package am2.progression;

import am2.api.spell.component.interfaces.ISpellComponent;
import am2.playerextensions.ExtendedProperties;
import am2.spell.SkillManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraftforge.common.util.FakePlayer;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * A mix of effects never used before teaches a slice of the level, a few times a day. Only which effects are together
 * counts: neither their order, nor the shape, nor the modifiers. Every one of them has to have worked at least once.
 */
public final class NewMix{
	private NewMix(){}

	static final String MIXES = "mixes", DAY = "mixDay", TODAY = "mixToday";

	/** The same effects always give the same name; null when there are not two different ones. */
	static String key(Set<Integer> ids){
		if (ids.size() < 2) return null;
		StringBuilder key = new StringBuilder();
		for (int id : new TreeSet<Integer>(ids)) key.append(key.length() == 0 ? "" : "-").append(id);
		return key.toString();
	}

	/** How many were rewarded on the given day. */
	static int today(NBTTagCompound mine, long day){
		return mine.getLong(DAY) == day ? mine.getInteger(TODAY) : 0;
	}

	/** Writes a mix down. False, and nothing written, if it is not new or the day is full: then it still counts another day. */
	static boolean write(NBTTagCompound mine, String key, long day, int limit){
		int today = today(mine, day);
		if (today >= limit || mine.getCompoundTag(MIXES).hasKey(key)) return false;
		if (!mine.hasKey(MIXES, 10)) mine.setTag(MIXES, new NBTTagCompound());
		mine.getCompoundTag(MIXES).setBoolean(key, true);
		mine.setLong(DAY, day);
		mine.setInteger(TODAY, today + 1);
		return true;
	}

	/** The day of the server's clock. */
	static long day(){
		return LocalDate.now().toEpochDay();
	}

	/** An effect worked as part of this group of effects, cast by hand. */
	public static void worked(EntityLivingBase caster, ISpellComponent effect, ISpellComponent[] group){
		if (group.length < 2 || !(caster instanceof EntityPlayerMP) || caster instanceof FakePlayer || caster.worldObj.isRemote
				|| ProgressConfig.mixPercent <= 0 || ProgressConfig.mixDaily <= 0) return;
		EntityPlayerMP player = (EntityPlayerMP)caster;
		ExtendedProperties props = ExtendedProperties.For(player);
		if (props == null || player.capabilities.isCreativeMode || props.getMagicLevel() >= ExtendedProperties.maxMagicLevel) return;

		Map<Integer, ISpellComponent> effects = new HashMap<Integer, ISpellComponent>();
		for (ISpellComponent one : group) if (one != null && one != SkillManager.instance.missingComponent) effects.put(one.getID(), one);
		String key = key(effects.keySet());
		NBTTagCompound mine = MageProgress.read(player);
		if (key == null || mine.getCompoundTag(MIXES).hasKey(key) || today(mine, day()) >= ProgressConfig.mixDaily) return;

		Map<String, Set<Integer>> tried = MageXp.of(player).mixes;
		Set<Integer> did = tried.get(key);
		if (did == null){
			if (tried.size() >= 64) tried.clear();
			tried.put(key, did = new HashSet<Integer>());
		}
		did.add(effect.getID());
		if (!did.containsAll(effects.keySet())) return;
		tried.remove(key);

		mine = MageProgress.open(player);
		if (!write(mine, key, day(), ProgressConfig.mixDaily)) return;
		IChatComponent names = new ChatComponentText("");
		int said = 0;
		for (int id : new TreeSet<Integer>(effects.keySet())){
			if (said++ > 0) names.appendText(" + ");
			names.appendSibling(new ChatComponentTranslation("am2.spell." + SkillManager.instance.getSkillName(effects.get(id)).toLowerCase(java.util.Locale.ROOT)));
		}
		ChatComponentTranslation line = new ChatComponentTranslation("am2.progress.mix", names, Math.round(ProgressConfig.mixPercent), today(mine, day()), ProgressConfig.mixDaily);
		line.getChatStyle().setColor(EnumChatFormatting.LIGHT_PURPLE);
		player.addChatMessage(line);
		player.worldObj.playSoundAtEntity(player, "random.orb", 0.6F, 1.4F);
		props.addMagicXP(props.getXPToNextLevel() * ProgressConfig.mixPercent / 100F);
	}
}

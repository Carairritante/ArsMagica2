package am2.progression;

import am2.api.spell.enums.SkillPointTypes;
import am2.playerextensions.ExtendedProperties;
import am2.playerextensions.SkillData;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;

/**
 * What the progression remembers of one player, inside {@code PlayerPersisted}: it survives death and dimension changes
 * by itself, without the snapshots the older data needs.
 */
public final class MageProgress{
	private MageProgress(){}

	private static final String TAG = "am2progress", DEEDS = "deeds", INSPIRATION = "inspiration", RED = "redPoints";
	/** How a deed was written down: paid, or already done before the mod started to count. */
	private static final byte PAID = 1, OLD = 2;

	private static NBTTagCompound read(EntityPlayer player){
		return player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG).getCompoundTag(TAG);
	}

	/** The live tag, created if needed. */
	private static NBTTagCompound open(EntityPlayer player){
		NBTTagCompound data = player.getEntityData();
		if (!data.hasKey(EntityPlayer.PERSISTED_NBT_TAG, 10)) data.setTag(EntityPlayer.PERSISTED_NBT_TAG, new NBTTagCompound());
		data = data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
		if (!data.hasKey(TAG, 10)) data.setTag(TAG, new NBTTagCompound());
		return data.getCompoundTag(TAG);
	}

	/** Once a second for each living player on the server: notices what is new and rewards it. */
	static void check(EntityPlayerMP player){
		ExtendedProperties props = ExtendedProperties.For(player);
		// In creative every skill reads as known: nothing done there is a deed.
		if (props == null || player.capabilities.isCreativeMode || !player.isEntityAlive()) return;
		NBTTagCompound mine = open(player);
		boolean first = !mine.hasKey(DEEDS, 10);
		if (first) mine.setTag(DEEDS, new NBTTagCompound());
		NBTTagCompound deeds = mine.getCompoundTag(DEEDS);
		for (Deed deed : Deed.done(player)){
			byte state = deeds.getByte(deed.key);
			if (state == PAID) continue;
			if (!ProgressConfig.deeds || (first || state == OLD) && !ProgressConfig.deedsRetroactive){
				if (state == 0) deeds.setByte(deed.key, OLD);
				continue;
			}
			deeds.setByte(deed.key, PAID);
			reward(player, props, deed);
		}
		redPoints(player, props, mine);
	}

	/** Up to three levels at once; the rest waits as inspiration and doubles what each cast teaches until it is spent. */
	private static void reward(EntityPlayerMP player, ExtendedProperties props, Deed deed){
		int level = props.getMagicLevel();
		float xp = deed.xp * ProgressConfig.deedMultiplier;
		if (level >= ExtendedProperties.maxMagicLevel || xp <= 0) return;
		float now = Math.min(xp, ProgressRules.upTo(level, props.getMagicXP(), ProgressRules.DEED_LEVELS)), later = xp - now;
		ChatComponentTranslation line = new ChatComponentTranslation(later > 0.5F ? "am2.progress.first.inspired" : "am2.progress.first",
				deed.name(), Math.round(now), Math.round(later));
		line.getChatStyle().setColor(EnumChatFormatting.LIGHT_PURPLE);
		player.addChatMessage(line);
		if (later > 0) inspire(player, later);
		props.addMagicXP(now);
	}

	public static float inspiration(EntityPlayer player){
		return read(player).getFloat(INSPIRATION);
	}

	private static void inspire(EntityPlayer player, float xp){
		NBTTagCompound mine = open(player);
		mine.setFloat(INSPIRATION, mine.getFloat(INSPIRATION) + xp);
	}

	/** Takes from the inspiration as much as the cast itself taught. */
	static float inspired(EntityPlayer player, float xp){
		float left = inspiration(player);
		if (left <= 0 || xp <= 0) return 0;
		float taken = Math.min(left, xp);
		open(player).setFloat(INSPIRATION, left - taken);
		return taken;
	}

	/** After level 50 the levels gave nothing to spend. Counted, so nobody gets one twice and nobody who is past them loses one. */
	private static void redPoints(EntityPlayerMP player, ExtendedProperties props, NBTTagCompound mine){
		int due = ProgressRules.redPointsUntil(props.getMagicLevel(), ProgressConfig.redPointEvery), given = mine.getInteger(RED);
		if (due <= given) return;
		mine.setInteger(RED, due);
		for (int i = given; i < due; i++) SkillData.For(player).incrementSpellPoints(SkillPointTypes.RED);
		SkillData.For(player).forceSync();
		ChatComponentTranslation line = new ChatComponentTranslation(due - given == 1 ? "am2.progress.redPoint" : "am2.progress.redPoints", due - given);
		line.getChatStyle().setColor(EnumChatFormatting.RED);
		player.addChatMessage(line);
	}
}

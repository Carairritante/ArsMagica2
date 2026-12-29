package am2.progression;

import am2.api.spell.enums.SkillPointTypes;
import am2.cinematics.AMCinematics;
import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import am2.playerextensions.ExtendedProperties;
import am2.playerextensions.SkillData;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;

import java.util.List;

/**
 * What the progression remembers of one player, inside {@code PlayerPersisted}: it survives death and dimension changes
 * by itself, without the snapshots the older data needs.
 */
public final class MageProgress{
	private MageProgress(){}

	private static final String TAG = "am2progress", DEEDS = "deeds", INSPIRATION = "inspiration", RED = "redPoints", STEPS = "steps", GOAL = "goal", RANK = "rank";
	/** How a deed was written down: paid, or already done before the mod started to count. */
	private static final byte PAID = 1, OLD = 2;

	static NBTTagCompound read(EntityPlayer player){
		return player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG).getCompoundTag(TAG);
	}

	/** The live tag, created if needed. */
	static NBTTagCompound open(EntityPlayer player){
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
		if (player.ticksExisted % 40 < 20) for (String step : StepWatch.carried(player)) mark(player, step);
		rank(player, mine, first);
		followGoal(player, mine);
		sync(player);
	}

	public static MageRank rank(EntityPlayer player){
		return MageRank.at(read(player).getInteger(RANK));
	}

	/** Whoever was already something when the ranks came gets the name quietly; from then on the server hears of it. */
	private static void rank(EntityPlayerMP player, NBTTagCompound mine, boolean first){
		MageRank now = MageRank.of(player), before = MageRank.at(mine.getInteger(RANK));
		if (now.ordinal() <= before.ordinal()) return;
		boolean quiet = first || !mine.hasKey(RANK) && now != MageRank.APPRENTICE;
		mine.setInteger(RANK, now.ordinal());
		if (quiet || !ProgressConfig.ranks) return;
		ChatComponentTranslation name = new ChatComponentTranslation(now.nameKey()), line = new ChatComponentTranslation("am2.progress.rank.up", player.func_145748_c_(), name);
		name.getChatStyle().setColor(now.chat).setBold(true);
		if (now == MageRank.APPRENTICE) player.addChatMessage(line);
		else MinecraftServer.getServer().getConfigurationManager().sendChatMsg(line);
		player.worldObj.playSoundAtEntity(player, now == MageRank.APPRENTICE ? "random.levelup" : "arsmagica2:misc.event.magic_level_up", 1F, 0.75F);
		if (now.next() != null){
			ChatComponentTranslation next = new ChatComponentTranslation("am2.progress.rank.next", new ChatComponentTranslation(now.next().nameKey()), new ChatComponentTranslation(now.next().deedKey()));
			next.getChatStyle().setColor(EnumChatFormatting.GRAY);
			player.addChatMessage(next);
		}
	}

	// ------------------------------------------------------------------ steps and goal

	public static boolean step(EntityPlayer player, String step){
		return read(player).getCompoundTag(STEPS).getBoolean(step);
	}

	static void mark(EntityPlayer player, String step){
		if (step(player, step)) return;
		NBTTagCompound mine = open(player);
		if (!mine.hasKey(STEPS, 10)) mine.setTag(STEPS, new NBTTagCompound());
		mine.getCompoundTag(STEPS).setBoolean(step, true);
	}

	/** Asked by the Compendium: follow a step, or none with "". */
	public static void follow(EntityPlayerMP player, String step){
		if (!step.isEmpty() && (!Goals.exists(step) || Goals.done(step, player))) return;
		open(player).setString(GOAL, step);
		MageXp.of(player).goalMet = -1;
		sync(player);
	}

	/** Says what was just met of the followed step, what is still missing, and what could come next. */
	private static void followGoal(EntityPlayerMP player, NBTTagCompound mine){
		String goal = mine.getString(GOAL);
		if (goal.isEmpty()) return;
		if (!Goals.exists(goal)){
			mine.setString(GOAL, "");
			return;
		}
		List<Goals.Need> needs = Goals.needs(goal, player);
		int met = 0;
		for (int i = 0; i < needs.size(); i++) if (needs.get(i).met) met |= 1 << i;
		MageXp.Student student = MageXp.of(player);
		int before = student.goalMet;
		student.goalMet = met;
		ChatComponentTranslation name = new ChatComponentTranslation("am2.grimoire.j." + goal + ".name");
		if (needs.get(needs.size() - 1).met){
			mine.setString(GOAL, "");
			String next = Goals.suggest(player);
			ChatComponentTranslation line = next == null ? new ChatComponentTranslation("am2.progress.goal.done", name)
					: new ChatComponentTranslation("am2.progress.goal.doneNext", name, new ChatComponentTranslation("am2.grimoire.j." + next + ".name"));
			line.getChatStyle().setColor(EnumChatFormatting.GREEN);
			player.addChatMessage(line);
			return;
		}
		if (before == -1 || (met & ~before) == 0) return;
		for (int i = 0; i < needs.size(); i++){
			if ((met & ~before & 1 << i) == 0) continue;
			ChatComponentTranslation line = new ChatComponentTranslation("am2.progress.goal.met", name, needs.get(i).line(), Integer.bitCount(met), needs.size());
			line.getChatStyle().setColor(EnumChatFormatting.AQUA);
			player.addChatMessage(line);
		}
	}

	/** Sends the player their own page, only when something in it changed. */
	private static void sync(EntityPlayerMP player){
		if (player.playerNetServerHandler == null) return;
		NBTTagCompound mine = read(player), page = new NBTTagCompound();
		page.setTag(STEPS, mine.getCompoundTag(STEPS).copy());
		page.setString(GOAL, mine.getString(GOAL));
		page.setInteger(RANK, ProgressConfig.ranks ? mine.getInteger(RANK) : 0);
		page.setFloat(INSPIRATION, Math.round(mine.getFloat(INSPIRATION) * 10) / 10F);
		page.setInteger("fusionLevel", AMCinematics.fusionLevel());
		if (ProgressConfig.mixPercent > 0 && ProgressConfig.mixDaily > 0){
			page.setInteger("mixLimit", ProgressConfig.mixDaily);
			page.setInteger("mixToday", NewMix.today(mine, NewMix.day()));
		}
		page.setInteger("goldenLevel", GoldenStage.firstLevel());
		MageXp.Student student = MageXp.of(player);
		if (page.equals(student.sent)) return;
		student.sent = page;
		AMNetHandler.INSTANCE.sendPacketToClientPlayer(player, AMPacketIDs.MAGE_PROGRESS, new AMDataWriter().add(page).generate());
	}

	/** Up to three levels at once; the rest waits as inspiration and doubles what each cast teaches until it is spent. */
	private static void reward(EntityPlayerMP player, ExtendedProperties props, Deed deed){
		int level = props.getMagicLevel();
		float xp = deed.xp * ProgressConfig.deedMultiplier;
		if (level >= ExtendedProperties.maxMagicLevel || xp <= 0) return;
		float now = Math.min(xp, ProgressRules.upTo(level, props.getMagicXP(), ProgressRules.DEED_LEVELS) + 0.001F), later = xp - now;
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

package am2.progression;

import am2.bosses.GuardianProgress;
import am2.playerextensions.ExtendedProperties;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumChatFormatting;

/** What a mage is called, by what they did and never by their level alone. The best deed counts, and a rank is never lost. */
public enum MageRank{
	NONE(0x8E98C8, EnumChatFormatting.GRAY, null),
	APPRENTICE(0x7FE3FF, EnumChatFormatting.AQUA, "awaken"),
	MAGE(0x5CE67A, EnumChatFormatting.GREEN, "guardian"),
	MASTER(0xC79BFF, EnumChatFormatting.LIGHT_PURPLE, "fusion"),
	ARCHMAGE(0xFFE08C, EnumChatFormatting.GOLD, "golden"),
	ASCENDED(0xFF7A8A, EnumChatFormatting.RED, "orathion");

	public final int colour;
	final EnumChatFormatting chat;
	private final String deed;

	MageRank(int colour, EnumChatFormatting chat, String deed){
		this.colour = colour;
		this.chat = chat;
		this.deed = deed;
	}

	public String nameKey(){
		return "am2.progress.rank." + ordinal();
	}

	/** What makes somebody this rank. */
	public String deedKey(){
		return "am2.progress.rank.by." + deed;
	}

	public MageRank next(){
		return this == ASCENDED ? null : values()[ordinal() + 1];
	}

	public static MageRank at(int ordinal){
		return values()[Math.max(0, Math.min(values().length - 1, ordinal))];
	}

	static MageRank of(boolean awake, boolean guardian, boolean fused, boolean golden, boolean orathion){
		return orathion ? ASCENDED : golden ? ARCHMAGE : fused ? MASTER : guardian ? MAGE : awake ? APPRENTICE : NONE;
	}

	/** From the player's own data, on the server. */
	static MageRank of(EntityPlayer player){
		ExtendedProperties props = ExtendedProperties.For(player);
		boolean guardian = false;
		for (GuardianProgress g : GuardianProgress.values()) guardian |= g.beaten(props);
		boolean golden = Goals.done("tornado", player) || Goals.done("arsenal", player) || Goals.done("colossus", player) || Goals.done("slash", player);
		return of(props.getMagicLevel() > 0, guardian, props.hasRitual, golden, MageProgress.step(player, "orathion"));
	}
}

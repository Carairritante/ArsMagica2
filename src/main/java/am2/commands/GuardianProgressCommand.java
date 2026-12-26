package am2.commands;

import am2.bosses.GuardianProgress;
import am2.playerextensions.ExtendedProperties;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentTranslation;

/** Read only. The sender cannot query other players or change any flags. */
public final class GuardianProgressCommand extends CommandBase {
    @Override public String getCommandName() { return "amguardioes"; }
    @Override public int getRequiredPermissionLevel() { return 0; }
    @Override public String getCommandUsage(ICommandSender sender) { return "/amguardioes"; }

    @Override public void processCommand(ICommandSender sender, String[] args) {
        if (args.length != 0) throw new WrongUsageException(getCommandUsage(sender));
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        ExtendedProperties p = ExtendedProperties.For(player);
        int count = 0;
        for (GuardianProgress g : GuardianProgress.values()) {
            if (g.beaten(p)) count++;
            player.addChatMessage(g.status(p));
        }
        player.addChatMessage(new ChatComponentTranslation("am2.guardian.total", count, GuardianProgress.values().length));
    }
}

package am2.cinematics.client;

import am2.cinematics.server.SceneStore;
import net.minecraft.client.Minecraft;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;

/** Ensaio visual local. Não abre sessões no servidor. */
final class DirectorCommand extends CommandBase {
    private final ClientDirector director;

    DirectorCommand(ClientDirector director) {
        this.director = director;
    }

    @Override public String getCommandName() { return "amdiretor"; }
    @Override public int getRequiredPermissionLevel() { return 0; }
    @Override public String getCommandUsage(ICommandSender sender) {
        return "/amdiretor <cena> [tick] | disputa [tick] | lista | sair";
    }

    static boolean allowed(Minecraft mc) {
        return mc.thePlayer != null && mc.isSingleplayer() && mc.getIntegratedServer() != null
                && !mc.getIntegratedServer().getPublic() && mc.thePlayer.capabilities.isCreativeMode;
    }

    @Override public void processCommand(ICommandSender sender, String[] args) {
        if (args.length == 1 && "sair".equals(args[0])) {
            director.stopReview();
            return;
        }
        if (!allowed(Minecraft.getMinecraft())) throw new CommandException("Use o Criativo em um mundo solo fechado.");
        if (args.length == 1 && "lista".equals(args[0])) {
            sender.addChatMessage(new ChatComponentText(SceneStore.names() + " • disputa (ensaio solo)"));
            return;
        }
        if (args.length < 1 || args.length > 2) throw new CommandException(getCommandUsage(sender));
        String name = args[0];
        if (!"disputa".equals(name) && !SceneStore.names().contains(name)) name = "orathion_" + name;
        int tick = args.length == 2 ? parseInt(sender, args[1]) : 0;
        director.review(name, tick);
    }
}

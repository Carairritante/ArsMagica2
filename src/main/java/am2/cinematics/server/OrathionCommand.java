package am2.cinematics.server;

import am2.cinematics.AMCinematics;
import java.util.List;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentText;

/**
 * /orathion aceitar|recusar (qualquer jogador, é o que os botões do chat chamam) e
 * /orathion treino [cena] [jogador] (operador), que mostra as cenas sem requisitos.
 */
public class OrathionCommand extends CommandBase {
    @Override
    public String getCommandName() {
        return "orathion";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/orathion aceitar <chamado> | recusar <chamado> | treino [chamado|chegada|planeta|morte|derrota] [jogador]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public boolean canCommandSenderUseCommand(ICommandSender sender) {
        return true;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (AMCinematics.orathion() == null) throw new CommandException("O chamado do Orathion está desligado");
        if (args.length == 2 && ("aceitar".equals(args[0]) || "recusar".equals(args[0]))) {
            AMCinematics.orathion().queueAnswer(getCommandSenderAsPlayer(sender).getUniqueID(),
                    parseInt(sender, args[1]), "aceitar".equals(args[0]));
        } else if (args.length >= 1 && args.length <= 3 && "treino".equals(args[0])) {
            if (!sender.canCommandSenderUseCommand(2, "orathion")) throw new CommandException("commands.generic.permission");
            EntityPlayerMP player = args.length == 3 ? getPlayer(sender, args[2]) : getCommandSenderAsPlayer(sender);
            try {
                AMCinematics.orathion().practice(player, args.length > 1 ? args[1] : "chamado");
            } catch (IllegalArgumentException e) {
                throw new CommandException(e.getMessage());
            }
            sender.addChatMessage(new ChatComponentText("Cenas do Orathion iniciadas em " + player.getCommandSenderName()
                    + " (nada é consumido nem concedido)"));
        } else {
            throw new WrongUsageException(getCommandUsage(sender));
        }
    }

    @Override
    public List addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (args.length == 1) return getListOfStringsMatchingLastWord(args, "aceitar", "recusar", "treino");
        if (args.length == 2 && "treino".equals(args[0])) {
            return getListOfStringsMatchingLastWord(args, "chamado", "chegada", "planeta", "morte", "derrota");
        }
        return null;
    }
}

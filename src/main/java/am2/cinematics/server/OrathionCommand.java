package am2.cinematics.server;

import am2.cinematics.AMCinematics;
import am2.worldgen.orathion.OrathionRealm;
import java.util.List;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentText;

/**
 * /orathion aceitar|recusar (qualquer jogador, é o que os botões do chat chamam) e
 * /orathion treino [cena] [jogador] (operador), que mostra as cenas sem requisitos; "ajuda" põe dublês
 * no lugar dos amigos na cena do planeta e "chegada:..." na queda. Também
 * de operador: ir, sair e refazer, para visitar o lugar dele sem ritual; e ataque, para ver um
 * ataque da luta na hora (0 a 3 comuns, 10 a 14 magias Douradas, 20 Ponto Final, 30 a 32 Leis).
 */
public class OrathionCommand extends CommandBase {
    @Override
    public String getCommandName() {
        return "orathion";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/orathion aceitar <chamado> | recusar <chamado> | treino [voz|chamado|chegada[:15|:papel,papel]|planeta|corte|morte|derrota|luta|ajuda[:15|:papel,papel]] [jogador] | ataque <número> | ir | sair | refazer";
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
        if (args.length == 2 && "ataque".equals(args[0]) && AMCinematics.orathion() != null) {
            requireOperator(sender);
            try {
                AMCinematics.orathion().attack(getCommandSenderAsPlayer(sender), parseInt(sender, args[1]));
            } catch (IllegalArgumentException e) {
                throw new CommandException(e.getMessage());
            }
            return;
        }
        if (args.length == 1 && ("ir".equals(args[0]) || "sair".equals(args[0]) || "refazer".equals(args[0]))) {
            visit(sender, args[0]);
            return;
        }
        if (AMCinematics.orathion() == null) throw new CommandException("O chamado do Orathion está desligado");
        if (args.length == 2 && ("aceitar".equals(args[0]) || "recusar".equals(args[0]))) {
            AMCinematics.orathion().queueAnswer(getCommandSenderAsPlayer(sender).getUniqueID(),
                    parseInt(sender, args[1]), "aceitar".equals(args[0]));
        } else if (args.length >= 1 && args.length <= 3 && "treino".equals(args[0])) {
            requireOperator(sender);
            EntityPlayerMP player = args.length == 3 ? getPlayer(sender, args[2]) : getCommandSenderAsPlayer(sender);
            try {
                if (args.length > 1 && "voz".equals(args[1])) AMCinematics.orathion().practiceVoice(player);
                else AMCinematics.orathion().practice(player, args.length > 1 ? args[1] : "chamado");
            } catch (IllegalArgumentException e) {
                throw new CommandException(e.getMessage());
            }
            sender.addChatMessage(new ChatComponentText("Cenas do Orathion iniciadas em " + player.getCommandSenderName()
                    + " (nada é consumido nem concedido)"));
        } else {
            throw new WrongUsageException(getCommandUsage(sender));
        }
    }

    private void visit(ICommandSender sender, String where) {
        requireOperator(sender);
        EntityPlayerMP player = getCommandSenderAsPlayer(sender);
        if ("sair".equals(where)) {
            OrathionRealm.leave(player);
        } else if ("refazer".equals(where)) {
            if (!OrathionRealm.isRealm(player.worldObj)) throw new CommandException("Você não está no lugar dele");
            OrathionRealm.restore(player.worldObj, OrathionRealm.slotOf(player.posX));
        } else if (!OrathionRealm.isRealm(player.worldObj) && OrathionRealm.enter(player) < 0) {
            throw new CommandException("A dimensão do Orathion está fechada: veja o log do servidor");
        }
    }

    private static void requireOperator(ICommandSender sender) {
        if (!sender.canCommandSenderUseCommand(2, "orathion")) throw new CommandException("commands.generic.permission");
    }

    @Override
    public List addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (args.length == 1) return getListOfStringsMatchingLastWord(args, "aceitar", "recusar", "treino", "ir", "sair",
                "refazer", "ataque");
        if (args.length == 2 && "treino".equals(args[0])) {
            return getListOfStringsMatchingLastWord(args, "voz", "chamado", "chegada", "planeta", "corte", "morte", "derrota", "luta",
                    "chegada:15", "ajuda:15", "chegada:veterano,mana,terra,raio", "ajuda", "ajuda:agua,terra", "ajuda:gelo,natureza", "ajuda:ar,raio");
        }
        return null;
    }
}

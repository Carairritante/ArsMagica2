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
        return "/amdiretor <cena> [tick] [--grupo N] | gravar <cena> [opções] | sheet <cena> [opções] | disputa [tick] | lista | parar | sair";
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
        if (args.length == 1 && "parar".equals(args[0])) {
            director.stopCapture();
            return;
        }
        if (!allowed(Minecraft.getMinecraft())) throw new CommandException("Use o Criativo em um mundo solo fechado.");
        if (args.length == 1 && "lista".equals(args[0])) {
            sender.addChatMessage(new ChatComponentText(SceneStore.names() + " • disputa (ensaio solo)"));
            return;
        }
        if (args.length >= 2 && ("gravar".equals(args[0]) || "sheet".equals(args[0]))) {
            boolean sheetOnly = "sheet".equals(args[0]);
            CaptureOptions opt;
            try {
                opt = CaptureOptions.parse(args, 1, sheetOnly);
            } catch (IllegalArgumentException e) {
                throw new CommandException(e.getMessage());
            }
            String resolved = resolveSceneName(opt.sceneName);
            CaptureOptions normalized = new CaptureOptions(resolved);
            normalized.fps = opt.fps;
            normalized.width = opt.width;
            normalized.height = opt.height;
            normalized.scale = opt.scale;
            normalized.warmupTicks = opt.warmupTicks;
            normalized.fromTick = opt.fromTick;
            normalized.toTick = opt.toTick;
            normalized.cleanPass = opt.cleanPass;
            normalized.noText = opt.noText;
            normalized.lossless = opt.lossless;
            normalized.contactSheet = opt.contactSheet;
            normalized.sheetOnly = opt.sheetOnly;
            normalized.maxSheetCells = opt.maxSheetCells;
            normalized.muxAudio = opt.muxAudio;
            normalized.ffmpegBin = opt.ffmpegBin;
            normalized.groupCount = opt.groupCount;
            director.startCapture(normalized);
            return;
        }
        if (args.length < 1 || args.length > 4) throw new CommandException(getCommandUsage(sender));
        String name = resolveSceneName(args[0]);
        int tick = 0;
        int groupCount = 0;
        int i = 1;
        if (i < args.length && !args[i].startsWith("--") && !"grupo".equalsIgnoreCase(args[i])) {
            tick = parseInt(sender, args[i++]);
        }
        if (i < args.length) {
            if (("--grupo".equalsIgnoreCase(args[i]) || "--group".equalsIgnoreCase(args[i]) || "grupo".equalsIgnoreCase(args[i]))
                    && i + 1 < args.length && i + 2 == args.length) {
                groupCount = parseIntBounded(sender, args[i + 1], 0, 14);
            } else {
                throw new CommandException(getCommandUsage(sender));
            }
        }
        director.review(name, tick, groupCount);
    }

    private static String resolveSceneName(String name) {
        return !"disputa".equals(name) && !SceneStore.names().contains(name) ? "orathion_" + name : name;
    }
}

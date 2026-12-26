package am2.commands;

import am2.worldgen.orathion.OrathionRealm;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;

import java.util.List;

/** Visits Orathion's place without the ritual: /orathion ir | sair | refazer (operators only). */
public class OrathionCommand extends CommandBase{

	@Override
	public String getCommandName(){
		return "orathion";
	}

	@Override
	public String getCommandUsage(ICommandSender sender){
		return "/orathion ir | sair | refazer";
	}

	@Override
	public int getRequiredPermissionLevel(){
		return 2;
	}

	@Override
	public void processCommand(ICommandSender sender, String[] args){
		if (args.length != 1) throw new WrongUsageException(getCommandUsage(sender));
		EntityPlayerMP player = getCommandSenderAsPlayer(sender);
		if ("ir".equals(args[0])){
			if (OrathionRealm.isRealm(player.worldObj)) return;
			if (OrathionRealm.enter(player) < 0) throw new CommandException("A dimensão do Orathion está fechada: veja o log do servidor");
		}else if ("sair".equals(args[0])){
			OrathionRealm.leave(player);
		}else if ("refazer".equals(args[0]) && OrathionRealm.isRealm(player.worldObj)){
			OrathionRealm.restore(player.worldObj, OrathionRealm.slotOf(player.posX));
		}else throw new WrongUsageException(getCommandUsage(sender));
	}

	@Override
	public List addTabCompletionOptions(ICommandSender sender, String[] args){
		return args.length == 1 ? getListOfStringsMatchingLastWord(args, "ir", "sair", "refazer") : null;
	}
}

package am2.commands;

import am2.spell.phase.Phasing;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentText;

/** Test switch for the wall passing prototype. */
public class PhaseCommand extends CommandBase {

	@Override
	public String getCommandName(){
		return "am2atravessar";
	}

	@Override
	public String getCommandUsage(ICommandSender sender){
		return "/am2atravessar";
	}

	@Override
	public int getRequiredPermissionLevel(){
		return 2;
	}

	@Override
	public void processCommand(ICommandSender sender, String[] args){
		EntityPlayerMP player = getCommandSenderAsPlayer(sender);
		sender.addChatMessage(new ChatComponentText(Phasing.toggle(player)
				? "Travessia ligada por " + Phasing.DURATION_TICKS / 20 + " segundos." : "Travessia desligada."));
	}
}

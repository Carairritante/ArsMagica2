package am2.cinematics.network;

import am2.cinematics.AMCinematics;
import am2.cinematics.ritual.OrathionRitual;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/** Cliente -> servidor: aceitou ou recusou o chamado de mana. */
public class AnswerMessage implements IMessage {
    public int call;
    public boolean accepted;

    public AnswerMessage() {}

    public AnswerMessage(int call, boolean accepted) {
        this.call = call;
        this.accepted = accepted;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(call);
        buf.writeBoolean(accepted);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        call = buf.readInt();
        accepted = buf.readBoolean();
    }

    public static class Handler implements IMessageHandler<AnswerMessage, IMessage> {
        @Override
        public IMessage onMessage(AnswerMessage message, MessageContext context) {
            OrathionRitual ritual = AMCinematics.orathion();
            // Thread de rede: apenas enfileira.
            if (ritual != null) {
                ritual.queueAnswer(context.getServerHandler().playerEntity.getUniqueID(), message.call, message.accepted);
            }
            return null;
        }
    }
}

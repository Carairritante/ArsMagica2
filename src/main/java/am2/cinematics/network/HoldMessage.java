package am2.cinematics.network;

import am2.cinematics.server.CinematicServer;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/** Cliente -> servidor: o jogador segura (ou soltou) o botão que alimenta o Mana Shield gigante. */
public class HoldMessage implements IMessage {
    /** Chega ao controlador da sessão como uma tecla da pausa 0. */
    public static final int RELEASED = 100, HELD = 101;

    public int session;
    public boolean held;

    public HoldMessage() {}

    public HoldMessage(int session, boolean held) {
        this.session = session;
        this.held = held;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(session);
        buf.writeBoolean(held);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        session = buf.readInt();
        held = buf.readBoolean();
    }

    public static class Handler implements IMessageHandler<HoldMessage, IMessage> {
        @Override
        public IMessage onMessage(HoldMessage message, MessageContext context) {
            // Thread de rede: apenas enfileira.
            CinematicServer.INSTANCE.queueInput(context.getServerHandler().playerEntity.getUniqueID(),
                    new InputMessage(message.session, 0, message.held ? HELD : RELEASED, 0));
            return null;
        }
    }
}

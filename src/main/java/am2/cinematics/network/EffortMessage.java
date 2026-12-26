package am2.cinematics.network;

import am2.cinematics.AMCinematics;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/** Servidor -> cliente: como vai o Mana Shield contra o planeta, e quem está dando mana. */
public class EffortMessage implements IMessage {
    private static final int MAX_HELPERS = 16;

    public int session;
    /** Quanto o planeta já cedeu e quanto falta para ele cair, de 0 a 1. */
    public float push, danger;
    /** O dono do escudo está segurando agora. */
    public boolean held;
    /** Acabou: a cena continua. */
    public boolean released;
    /** Ids das entidades dos amigos que estão dando mana. */
    public int[] helpers = new int[0];

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(session);
        buf.writeFloat(push);
        buf.writeFloat(danger);
        buf.writeBoolean(held);
        buf.writeBoolean(released);
        int count = Math.min(MAX_HELPERS, helpers.length);
        buf.writeByte(count);
        for (int i = 0; i < count; i++) buf.writeInt(helpers[i]);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        session = buf.readInt();
        push = buf.readFloat();
        danger = buf.readFloat();
        held = buf.readBoolean();
        released = buf.readBoolean();
        helpers = new int[Math.min(MAX_HELPERS, buf.readUnsignedByte())];
        for (int i = 0; i < helpers.length; i++) helpers[i] = buf.readInt();
    }

    public static class Handler implements IMessageHandler<EffortMessage, IMessage> {
        @Override
        public IMessage onMessage(EffortMessage message, MessageContext context) {
            AMCinematics.proxy.effort(message);
            return null;
        }
    }
}

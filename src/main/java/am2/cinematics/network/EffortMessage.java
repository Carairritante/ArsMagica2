package am2.cinematics.network;

import am2.cinematics.AMCinematics;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/** Servidor -> cliente: como vai o Mana Shield contra o planeta, e o que cada amigo faz. */
public class EffortMessage implements IMessage {
    private static final int MAX_HELPERS = 16;

    public int session;
    /** Quanto o planeta já cedeu e quanto falta para ele cair, de 0 a 1. */
    public float push, danger;
    /** O dono do escudo está segurando agora. */
    public boolean held;
    /** Acabou: a cena continua. */
    public boolean released;
    /**
     * Os amigos: entidade (negativa num treino sem amigos de verdade), papel, ticks desde que a cena
     * dele começou (-1 = ainda não) e se está ajudando agora.
     */
    public int[] friends = new int[0], roles = new int[0], ages = new int[0];
    public boolean[] giving = new boolean[0];

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(session);
        buf.writeFloat(push);
        buf.writeFloat(danger);
        buf.writeBoolean(held);
        buf.writeBoolean(released);
        int count = Math.min(MAX_HELPERS, friends.length);
        buf.writeByte(count);
        for (int i = 0; i < count; i++) {
            buf.writeInt(friends[i]);
            buf.writeByte(roles[i]);
            buf.writeShort(Math.min(Short.MAX_VALUE, ages[i]));
            buf.writeBoolean(giving[i]);
        }
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        session = buf.readInt();
        push = buf.readFloat();
        danger = buf.readFloat();
        held = buf.readBoolean();
        released = buf.readBoolean();
        int count = Math.min(MAX_HELPERS, buf.readUnsignedByte());
        friends = new int[count];
        roles = new int[count];
        ages = new int[count];
        giving = new boolean[count];
        for (int i = 0; i < count; i++) {
            friends[i] = buf.readInt();
            roles[i] = buf.readByte();
            ages[i] = buf.readShort();
            giving[i] = buf.readBoolean();
        }
    }

    public static class Handler implements IMessageHandler<EffortMessage, IMessage> {
        @Override
        public IMessage onMessage(EffortMessage message, MessageContext context) {
            AMCinematics.proxy.effort(message);
            return null;
        }
    }
}

package am2.cinematics.network;

import am2.cinematics.AMCinematics;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Servidor -> cliente: o chamado de mana de quem foi levado pelo Orathion.
 * {@code ticks} zero apaga o chamado (respondido, vencido ou sem vagas).
 */
public class CallMessage implements IMessage {
    public int call, ticks;
    public String name = "";

    public CallMessage() {}

    public CallMessage(int call, int ticks, String name) {
        this.call = call;
        this.ticks = ticks;
        this.name = name;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(call);
        buf.writeInt(ticks);
        ByteBufUtils.writeUTF8String(buf, name);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        call = buf.readInt();
        ticks = buf.readInt();
        name = ByteBufUtils.readUTF8String(buf);
    }

    public static class Handler implements IMessageHandler<CallMessage, IMessage> {
        @Override
        public IMessage onMessage(CallMessage message, MessageContext context) {
            AMCinematics.proxy.call(message);
            return null;
        }
    }
}

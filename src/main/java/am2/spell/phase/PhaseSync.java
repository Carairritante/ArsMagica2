package am2.spell.phase;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.ChunkPosition;

/** Server to client: the positions currently open for one player. An empty list closes them. */
public final class PhaseSync {
	/** Client side store, written by the network thread: caster entity id to x,y,z triples. */
	public static final Map<Integer, int[]> OPEN = new ConcurrentHashMap<Integer, int[]>();
	private static SimpleNetworkWrapper channel;

	private PhaseSync(){
	}

	public static void init(){
		if (channel != null) return;
		channel = NetworkRegistry.INSTANCE.newSimpleChannel("AM2Phase");
		channel.registerMessage(Handler.class, Message.class, 0, Side.CLIENT);
	}

	static void send(EntityPlayerMP caster, Set<ChunkPosition> open){
		Message message = new Message();
		message.entityId = caster.getEntityId();
		message.positions = new int[open.size() * 3];
		int i = 0;
		for (ChunkPosition at : open){
			message.positions[i++] = at.chunkPosX;
			message.positions[i++] = at.chunkPosY;
			message.positions[i++] = at.chunkPosZ;
		}
		channel.sendToAllAround(message, new NetworkRegistry.TargetPoint(caster.dimension, caster.posX, caster.posY, caster.posZ, 96));
	}

	public static final class Message implements IMessage {
		int entityId;
		int[] positions = new int[0];

		@Override
		public void toBytes(ByteBuf buf){
			buf.writeInt(entityId);
			buf.writeShort(positions.length);
			for (int value : positions) buf.writeInt(value);
		}

		@Override
		public void fromBytes(ByteBuf buf){
			entityId = buf.readInt();
			positions = new int[buf.readShort()];
			for (int i = 0; i < positions.length; i++) positions[i] = buf.readInt();
		}
	}

	public static final class Handler implements IMessageHandler<Message, IMessage> {
		@Override
		public IMessage onMessage(Message message, MessageContext context){
			if (message.positions.length == 0) OPEN.remove(message.entityId);
			else OPEN.put(message.entityId, message.positions);
			return null;
		}
	}
}

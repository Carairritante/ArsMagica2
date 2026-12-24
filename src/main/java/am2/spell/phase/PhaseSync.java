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

/** Server to client: whether one player has the passage on, and the positions open for them. Repeated every second. */
public final class PhaseSync {
	/** Client side store, written by the network thread: caster entity id to x,y,z triples. */
	public static final Map<Integer, int[]> OPEN = new ConcurrentHashMap<Integer, int[]>();
	/** Client side too: the casters whose opening is a flight one. */
	public static final Map<Integer, Boolean> FLYING = new ConcurrentHashMap<Integer, Boolean>();
	/** Client side: everyone with the passage on, and the ticks left until the server has to say so again. */
	public static final Map<Integer, Integer> ON = new ConcurrentHashMap<Integer, Integer>();
	/** Client side: who turned it on, or off, and has not been shown doing it yet. */
	public static final Map<Integer, Boolean> STARTED = new ConcurrentHashMap<Integer, Boolean>(), ENDED = new ConcurrentHashMap<Integer, Boolean>();
	/** The server repeats itself every 20 ticks; it may be slow. */
	private static final int SILENCE = 120;
	static final int OFF = 0, STILL_ON = 1, JUST_ON = 2;
	private static SimpleNetworkWrapper channel;

	private PhaseSync(){
	}

	public static void init(){
		if (channel != null) return;
		channel = NetworkRegistry.INSTANCE.newSimpleChannel("AM2Phase");
		channel.registerMessage(Handler.class, Message.class, 0, Side.CLIENT);
	}

	/** Client side, once a tick: a caster who left without a word (too far away, another dimension) closes too. */
	public static void expire(){
		for (Map.Entry<Integer, Integer> on : ON.entrySet()){
			if (on.getValue() > 1) ON.replace(on.getKey(), on.getValue(), on.getValue() - 1);
			else if (ON.remove(on.getKey(), on.getValue())) forget(on.getKey());
		}
	}

	private static void forget(int entityId){
		OPEN.remove(entityId);
		FLYING.remove(entityId);
		STARTED.remove(entityId);
	}

	/** Client side: another world. */
	public static void clear(){
		OPEN.clear();
		FLYING.clear();
		ON.clear();
		STARTED.clear();
		ENDED.clear();
	}

	static void send(EntityPlayerMP caster, Set<ChunkPosition> open, boolean flying, boolean started){
		Message message = new Message();
		message.entityId = caster.getEntityId();
		message.flying = flying;
		message.state = started ? JUST_ON : STILL_ON;
		message.positions = new int[open.size() * 3];
		int i = 0;
		for (ChunkPosition at : open){
			message.positions[i++] = at.chunkPosX;
			message.positions[i++] = at.chunkPosY;
			message.positions[i++] = at.chunkPosZ;
		}
		channel.sendToAllAround(message, new NetworkRegistry.TargetPoint(caster.dimension, caster.posX, caster.posY, caster.posZ, 96));
	}

	/** It ended. The place is where it was on, which the caster may have left for another dimension. */
	static void sendEnd(EntityPlayerMP caster, int dimension, double x, double y, double z){
		Message message = new Message();
		message.entityId = caster.getEntityId();
		message.state = OFF;
		channel.sendToAllAround(message, new NetworkRegistry.TargetPoint(dimension, x, y, z, 96));
	}

	public static final class Message implements IMessage {
		int entityId;
		int[] positions = new int[0];
		boolean flying;
		int state;

		@Override
		public void toBytes(ByteBuf buf){
			buf.writeInt(entityId);
			buf.writeShort(positions.length);
			for (int value : positions) buf.writeInt(value);
			buf.writeBoolean(flying);
			buf.writeByte(state);
		}

		@Override
		public void fromBytes(ByteBuf buf){
			entityId = buf.readInt();
			positions = new int[buf.readShort()];
			for (int i = 0; i < positions.length; i++) positions[i] = buf.readInt();
			flying = buf.readableBytes() > 0 && buf.readBoolean(); // absent from an older server
			state = buf.readableBytes() > 0 ? buf.readByte() : positions.length > 0 ? STILL_ON : OFF; // this one too
		}
	}

	public static final class Handler implements IMessageHandler<Message, IMessage> {
		@Override
		public IMessage onMessage(Message message, MessageContext context){
			int id = message.entityId;
			if (message.state == OFF){
				if (ON.remove(id) != null) ENDED.put(id, Boolean.TRUE);
				forget(id);
				return null;
			}
			ENDED.remove(id);
			if (message.flying) FLYING.put(id, Boolean.TRUE);
			else FLYING.remove(id);
			if (message.positions.length == 0) OPEN.remove(id);
			else OPEN.put(id, message.positions);
			if (message.state == JUST_ON) STARTED.put(id, Boolean.TRUE);
			ON.put(id, SILENCE);
			return null;
		}
	}
}

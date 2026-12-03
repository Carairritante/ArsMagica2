package am2.client.arsenal;

import am2.network.AMDataReader;
import am2.spell.arsenal.ArsenalRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.world.World;

/**
 * The jump of the Arsenal of Kings on the caster's screen: this game moves its own player up to the height the
 * server chose, keeps it there with a slow bob while the spell is channeled and cast, and brings it down slowly
 * (ARSENAL_LIFT from the server, repeated while it lasts; with nothing heard for a while the jump ends by itself).
 */
public final class ArsenalLiftClient {
	/** What the server asks. */
	private static final byte END = 0, UP = 1, DOWN = 2;
	/** Ticks without hearing from the server before the jump is taken as over. */
	private static final int SILENCE = 30;

	private static byte mode = END;
	private static double goalY, speed;
	private static int silent, age;

	private ArsenalLiftClient(){}

	public static boolean active(){
		return mode != END;
	}

	/** ARSENAL_LIFT packet. */
	public static void onPacket(AMDataReader data){
		byte kind = data.getByte();
		float goal = data.getFloat();
		if (kind == END){
			mode = END;
			return;
		}
		if (mode == END){
			age = 0;
			speed = 0.0D;
		}
		mode = kind;
		goalY = goal;
		silent = 0;
	}

	/** At the start of a client tick, before the player moves. */
	static void tick(Minecraft mc){
		if (mode == END) return;
		EntityClientPlayerMP player = mc.thePlayer;
		if (player == null || mc.theWorld == null || player.isDead || ++silent > SILENCE
				|| player.capabilities.isFlying || player.capabilities.isCreativeMode || player.ridingEntity != null){
			mode = END;
			return;
		}
		age++;
		// the wing opens and the body crouches first, then the jump
		if (mode == UP && age <= ArsenalRules.LIFT_DELAY) return;
		double feet = player.boundingBox.minY;
		// the speed the jump asks for is kept here: what the player has left after gravity is not where to start from
		if (mode == UP){
			speed = ArsenalRules.liftSpeed(goalY + ArsenalRules.bob(age) - feet, speed);
		}else{
			speed = ArsenalRules.descentStep(above(mc.theWorld, player), speed);
		}
		player.motionY = speed;
		player.fallDistance = 0.0F;
	}

	/** Blocks of air below the feet, up to 4 (99 when nothing is there). */
	private static double above(World world, EntityClientPlayerMP player){
		double feet = player.boundingBox.minY;
		int x = (int)Math.floor(player.posX), z = (int)Math.floor(player.posZ);
		int top = (int)Math.floor(feet);
		for (int y = top; y >= top - 4; y--)
			if (world.getBlock(x, y, z).getMaterial().blocksMovement()) return Math.max(0.0D, feet - (y + 1));
		return 99.0D;
	}

	static void clear(){
		mode = END;
	}
}

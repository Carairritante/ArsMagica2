package am2.spell.telekinesis;

import net.minecraft.entity.Entity;
import net.minecraft.entity.IEntityMultiPart;
import net.minecraft.entity.boss.EntityDragonPart;
import net.minecraft.util.AxisAlignedBB;

/**
 * How big things are for the hands. The mod's bosses walk with a body that fits through doors and are hit on another
 * one, as big as they look: that is the one a hand closes on. Used by both sides.
 */
public final class Bodies {
	private Bodies(){}

	private static float side(Entity entity, boolean tall){
		float side = tall ? entity.height : entity.width;
		if (entity instanceof IEntityMultiPart && entity.getParts() != null)
			for (Entity part : entity.getParts()) if (part instanceof EntityDragonPart) side = Math.max(side, tall ? part.height : part.width);
		return side;
	}

	public static double width(Entity entity){
		return side(entity, false);
	}

	public static double height(Entity entity){
		return side(entity, true);
	}

	/** Whether it is hit on another body than the one it walks with. */
	public static boolean parted(Entity entity){
		return entity instanceof IEntityMultiPart && entity.getParts() != null;
	}

	/** Its box in the world, where it stands. */
	public static AxisAlignedBB box(Entity entity){
		AxisAlignedBB own = entity.boundingBox;
		if (!parted(entity)) return own;
		double wide = width(entity) / 2, x = (own.minX + own.maxX) / 2, z = (own.minZ + own.maxZ) / 2;
		return AxisAlignedBB.getBoundingBox(x - wide, own.minY, z - wide, x + wide, own.minY + height(entity), z + wide);
	}
}

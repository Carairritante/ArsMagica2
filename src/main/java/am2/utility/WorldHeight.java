package am2.utility;

import net.minecraft.world.World;

import java.lang.reflect.Method;

/**
 * The layers a world has: 0 to 255, or more with AkashicBellow (below zero and above 255). The mod is optional and
 * found by name.
 */
public final class WorldHeight {
	private static boolean looked;
	private static Method min, max;

	private WorldHeight(){}

	/** The lowest layer that can hold a block. */
	public static int min(World world){
		look();
		return ask(min, world, 0);
	}

	/** The first layer above the highest one that can hold a block. */
	public static int max(World world){
		look();
		return ask(max, world, 256);
	}

	private static synchronized void look(){
		if (looked) return;
		looked = true;
		try {
			Class<?> api = Class.forName("com.akashiic.bellow.api.BellowAPI");
			min = api.getMethod("getMinY", World.class);
			max = api.getMethod("getMaxY", World.class);
		} catch (Throwable absent){
			min = max = null;
		}
	}

	private static int ask(Method method, World world, int plain){
		if (method == null || world == null) return plain;
		try {
			return (Integer)method.invoke(null, world);
		} catch (Throwable failure){
			return plain;
		}
	}
}

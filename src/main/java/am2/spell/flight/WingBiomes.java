package am2.spell.flight;

import am2.AMCore;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeDictionary;

/**
 * Which wing a player gets when Flight turns on, by where they are (PEDIDO-ASAS.md, section 2). The first
 * rule that fits wins: magical biome → arcane; Nether → fire; cave (no sky, below y 50) → earth; snowy or
 * cold → ice; jungle, forest or swamp → nature; sandy, mesa, mountain or hills → earth; the rest → air.
 * The earth wing is made of the ground's blocks (WingGround). The config can set the wing of a biome by
 * name. Server side.
 */
public final class WingBiomes {
	/** Below this height without sky is a cave. */
	static final int CAVE_BELOW = 50;

	/** Places of the rules, independent of Minecraft (tested in WingBiomesTest). */
	enum Place { MAGICAL, NETHER, CAVE, COLD, GREEN, ROUGH, OTHER }

	private WingBiomes() {}

	static WingKind of(Place place){
		switch (place){
			case MAGICAL: return WingKind.ARCANE;
			case NETHER: return WingKind.FIRE;
			case CAVE: return WingKind.EARTH;
			case COLD: return WingKind.ICE;
			case GREEN: return WingKind.NATURE;
			case ROUGH: return WingKind.EARTH;
			default: return WingKind.AIR;
		}
	}

	static Place place(boolean magical, boolean nether, boolean cave, boolean cold, boolean green, boolean rough){
		if (magical) return Place.MAGICAL;
		if (nether) return Place.NETHER;
		if (cave) return Place.CAVE;
		if (cold) return Place.COLD;
		if (green) return Place.GREEN;
		if (rough) return Place.ROUGH;
		return Place.OTHER;
	}

	/** The configured wing of a biome name ("biome=wing" pairs), or null. */
	static WingKind configured(String biome, String[] pairs){
		if (biome == null || pairs == null) return null;
		for (String pair : pairs){
			int eq = pair.indexOf('=');
			if (eq <= 0) continue;
			if (pair.substring(0, eq).trim().equalsIgnoreCase(biome.trim())) return WingKind.byName(pair.substring(eq + 1).trim());
		}
		return null;
	}

	public static WingKind choose(World world, double x, double y, double z){
		int bx = MathHelper.floor_double(x), by = MathHelper.floor_double(y), bz = MathHelper.floor_double(z);
		BiomeGenBase biome = world.getBiomeGenForCoords(bx, bz);
		if (biome == null) return WingKind.AIR;
		WingKind set = configured(biome.biomeName, AMCore.config.flightWingBiomes());
		if (set != null) return set;
		boolean nether = is(biome, BiomeDictionary.Type.NETHER) || world.provider.isHellWorld;
		boolean cave = !world.provider.hasNoSky && by < CAVE_BELOW && !world.canBlockSeeTheSky(bx, by + 1, bz);
		return of(place(is(biome, BiomeDictionary.Type.MAGICAL), nether, cave,
				is(biome, BiomeDictionary.Type.SNOWY) || is(biome, BiomeDictionary.Type.COLD),
				is(biome, BiomeDictionary.Type.JUNGLE) || is(biome, BiomeDictionary.Type.FOREST) || is(biome, BiomeDictionary.Type.SWAMP),
				is(biome, BiomeDictionary.Type.SANDY) || is(biome, BiomeDictionary.Type.MESA) || is(biome, BiomeDictionary.Type.MOUNTAIN)
						|| is(biome, BiomeDictionary.Type.HILLS)));
	}

	private static boolean is(BiomeGenBase biome, BiomeDictionary.Type type){
		try {
			return BiomeDictionary.isBiomeOfType(biome, type);
		} catch (RuntimeException e) {
			return false;
		}
	}
}

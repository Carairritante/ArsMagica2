package am2.worldgen.orathion;

import am2.blocks.BlocksCommonProxy;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Every block of Orathion's place, for one group of players: the disc, the islands with their
 * ruined towers, the giant books and the loose rocks. Nothing here depends on the world, so the
 * same plan draws a new chunk and puts a broken disc back together.
 * x and z are counted from the centre of the disc; y is the real one.
 */
public final class OrathionStage {
	/** Above this, within {@link #CLEAR_RADIUS} of the centre, there is only air: scenes happen there. */
	public static final int CLEAR_Y = 90, CLEAR_RADIUS = 100;
	/** Lowest and highest blocks of the plan. */
	static final int BOTTOM = 32, TOP = 128;
	private static final int R = OrathionRealm.ARENA_RADIUS, FLOOR = OrathionRealm.FLOOR_Y - 1;

	// The palette: what one byte of the plan means.
	private static final List<Block> BLOCKS = new ArrayList<Block>();
	private static final List<Integer> METAS = new ArrayList<Integer>();
	private static final byte AIR = add(Blocks.air, 0), OBSIDIAN = add(Blocks.obsidian, 0), END = add(Blocks.end_stone, 0),
			VEIN = add(BlocksCommonProxy.manaVein, 0), GRASS = add(Blocks.grass, 0), DIRT = add(Blocks.dirt, 0),
			CLAY = add(Blocks.stained_hardened_clay, 12), STONE = add(Blocks.stone, 0), COBBLE = add(Blocks.cobblestone, 0),
			MOSSY = add(Blocks.mossy_cobblestone, 0), BRICK = add(Blocks.stonebrick, 0), BRICK_MOSS = add(Blocks.stonebrick, 1),
			BRICK_CRACK = add(Blocks.stonebrick, 2), GLOW = add(Blocks.glowstone, 0), GLASS = add(Blocks.stained_glass, 1),
			LEAVES = add(Blocks.leaves, 4), TALL = add(Blocks.tallgrass, 1), SHELF = add(Blocks.bookshelf, 0),
			PLANK = add(Blocks.planks, 5), LADDER = add(Blocks.ladder, 3), PURPLE = add(Blocks.stained_hardened_clay, 10),
			BLUE = add(Blocks.stained_hardened_clay, 11), RED = add(Blocks.stained_hardened_clay, 14),
			GOLD = add(Blocks.stained_hardened_clay, 4), PAGE = add(Blocks.quartz_block, 0), INK = add(Blocks.stained_hardened_clay, 15);

	private static byte add(Block block, int meta){
		BLOCKS.add(block);
		METAS.add(meta);
		return (byte)(BLOCKS.size() - 1);
	}

	private static OrathionStage plan;

	/** The plan is made once, the first time someone goes there. */
	static synchronized OrathionStage plan(){
		if (plan == null) plan = new OrathionStage();
		return plan;
	}

	/** False for a lone island, which has no disc to keep clear. */
	private final boolean whole;
	/** 16 x 16 x 128 blocks, by chunk. */
	private final Map<Long, byte[]> chunks = new HashMap<Long, byte[]>();

	/** One island alone, with its tower, to be seen from very far. */
	OrathionStage(int r, int seed, int height){
		whole = false;
		island(0, 80, 0, r, seed, height > 0, height);
	}

	Iterable<Long> keys(){
		return chunks.keySet();
	}

	Iterable<Map.Entry<Long, byte[]>> parts(){
		return chunks.entrySet();
	}

	private OrathionStage(){
		whole = true;
		// The two big islands of the picture, one on each side, and the smaller ones behind them.
		island(-110, 82, -30, 17, 11, true, 25);
		island(111, 79, -27, 16, 23, true, 24);
		island(-131, 97, -72, 9, 31, true, 14);
		island(132, 94, -76, 9, 43, true, 15);
		// Low grass islands close to the disc, without towers.
		island(-70, 71, 25, 11, 57, false, 0);
		island(71, 69, 19, 12, 61, false, 0);
		island(-44, 73, 72, 9, 71, false, 0);
		island(49, 74, 68, 8, 83, false, 0);
		library(0, 79, 124);
		closedBook(-62, 76, -14, 13, 17, 5, PURPLE);
		openBook(62, 80, -12, 9, 12);
		closedBook(22, 74, 66, 11, 15, 4, BLUE);
		openBook(-20, 77, 74, 8, 11);
		closedBook(-86, 80, 58, 12, 9, 4, RED);
		openBook(88, 78, 52, 9, 12);
		disc();
		// Stones to jump on, from the disc to the islands and books near it.
		steps(-44, 78, 14, -60, 72, 22);
		steps(45, 78, 11, 60, 70, 16);
		steps(-26, 78, 40, -38, 74, 64);
		steps(29, 78, 38, 43, 75, 61);
		steps(0, 78, 47, 0, 79, 104);
		rocks();
	}

	// ---------------------------------------------------------------- reading

	static long key(int chunkX, int chunkZ){
		return (long)chunkX << 32 | chunkZ & 0xffffffffL;
	}

	/** The plan of one chunk (counted from the centre), or null where there is only sky. */
	byte[] chunk(int chunkX, int chunkZ){
		return chunks.get(key(chunkX, chunkZ));
	}

	static int index(int x, int y, int z){
		return (x & 15) << 11 | (z & 15) << 7 | y - BOTTOM;
	}

	static Block block(byte id){
		return BLOCKS.get(id);
	}

	static int meta(byte id){
		return METAS.get(id);
	}

	byte get(int x, int y, int z){
		if (y < BOTTOM || y >= TOP) return AIR;
		byte[] part = chunk(x >> 4, z >> 4);
		return part == null ? AIR : part[index(x, y, z)];
	}

	private void put(int x, int y, int z, byte id){
		if (y < BOTTOM || y >= TOP) return;
		if (id != AIR && whole && y > CLEAR_Y && x * x + z * z < CLEAR_RADIUS * CLEAR_RADIUS) return;
		long key = key(x >> 4, z >> 4);
		byte[] part = chunks.get(key);
		if (part == null) chunks.put(key, part = new byte[1 << 15]);
		part[index(x, y, z)] = id;
	}

	/** The same number for the same place, from 0 to 1. */
	private static float hash(int x, int y, int z, int seed){
		int h = x * 374761393 + y * 668265263 + z * 1440662683 + seed * 1274126177;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xffffff) / (float)0x1000000;
	}

	/** Soft noise: neighbours are alike. */
	private static float noise(float x, float y, float z, int seed){
		int i = (int)Math.floor(x), j = (int)Math.floor(y), k = (int)Math.floor(z);
		float u = x - i, v = y - j, w = z - k, sum = 0;
		u *= u * (3 - 2 * u);
		v *= v * (3 - 2 * v);
		w *= w * (3 - 2 * w);
		for (int c = 0; c < 8; c++)
			sum += hash(i + (c & 1), j + (c >> 1 & 1), k + (c >> 2), seed)
					* ((c & 1) == 0 ? 1 - u : u) * ((c >> 1 & 1) == 0 ? 1 - v : v) * ((c >> 2) == 0 ? 1 - w : w);
		return sum;
	}

	// ---------------------------------------------------------------- the disc

	/** Obsidian and end stone in big square pieces, as in the picture, with veins of mana between them. */
	private void disc(){
		for (int x = -R - 4; x <= R + 4; x++){
			for (int z = -R - 4; z <= R + 4; z++){
				int px = Math.floorDiv(x + 2, 4), pz = Math.floorDiv(z + 2, 4);
				double middle = Math.sqrt(px * px * 16 + pz * pz * 16), d = Math.sqrt(x * x + z * z);
				if (middle > R + .5) continue;
				boolean rim = middle > R - 6;
				float piece = hash(px, 0, pz, 5);
				int top = FLOOR;
				if (rim && middle > R - 2) top -= piece < .22F ? 2 : piece < .5F ? 1 : 0;
				double inside = Math.max(0, 1 - d / (R + 3));
				int depth = (int)(5 + 24 * Math.pow(inside, .75) + 6 * noise(x * .16F, 0, z * .16F, 9) + 3 * hash(px, 1, pz, 5));
				boolean pale = rim && hash(px, 2, pz, 5) < .46F;
				for (int y = top; y > top - depth; y--){
					byte id = OBSIDIAN;
					int py = Math.floorDiv(y, 4);
					if (pale && y > top - 4 - (int)(5 * piece)) id = END;
					else if (y < FLOOR - 1 && hash(px, py, pz, 6) < .16F) id = END;
					if (id == OBSIDIAN && (y < FLOOR || d > 38)){
						// Veins run through the stone like threads, wider where they meet.
						float thread = Math.abs(noise(x * .21F, y * .21F, z * .21F, 21) - .5F);
						if (thread < .045F && noise(x * .11F, y * .11F, z * .11F, 22) > .42F) id = VEIN;
					}
					put(x, y, z, id);
				}
			}
		}
	}

	private void steps(int x0, int y0, int z0, int x1, int y1, int z1){
		double far = Math.sqrt((x1 - x0) * (x1 - x0) + (z1 - z0) * (z1 - z0));
		int count = Math.max(2, (int)Math.round(far / 5.5));
		for (int i = 1; i < count; i++){
			double f = i / (double)count;
			int x = (int)Math.round(x0 + (x1 - x0) * f + 3 * (hash(i, x1, z1, 3) - .5));
			int z = (int)Math.round(z0 + (z1 - z0) * f + 3 * (hash(i, x1, z1, 4) - .5));
			int y = (int)Math.round(y0 + (y1 - y0) * f);
			byte id = hash(i, x1, z1, 5) < .4F ? END : OBSIDIAN;
			for (int a = -1; a <= 1; a++)
				for (int b = -1; b <= 1; b++){
					put(x + a, y, z + b, id);
					if (hash(x + a, y, z + b, 6) < .5F) put(x + a, y - 1, z + b, id);
				}
			put(x, y - 1, z, VEIN);
			put(x, y - 2, z, id);
		}
	}

	private boolean empty(int x0, int y0, int z0, int reach){
		for (int x = -reach; x <= reach; x++)
			for (int y = -reach; y <= reach; y++)
				for (int z = -reach; z <= reach; z++) if (get(x0 + x, y0 + y, z0 + z) != AIR) return false;
		return true;
	}

	private void rocks(){
		Random random = new Random(7);
		for (int i = 0; i < 190; i++){
			double turn = random.nextDouble() * Math.PI * 2, far = 54 + 92 * random.nextDouble();
			double x = Math.sin(turn) * far, z = Math.cos(turn) * far;
			double y = far > CLEAR_RADIUS + 4 ? 58 + 58 * random.nextDouble() : 54 + 32 * random.nextDouble();
			double size = .7 + 1.9 * Math.pow(random.nextDouble(), 2.2);
			// Orathion stands on this side.
			if (z < -46 && Math.abs(x) < 125) continue;
			if (!empty((int)x, (int)y, (int)z, 5)) continue;
			boolean green = random.nextInt(3) == 0;
			byte body = random.nextInt(4) == 0 ? OBSIDIAN : random.nextBoolean() ? COBBLE : STONE;
			for (int a = -3; a <= 3; a++)
				for (int b = -3; b <= 3; b++)
					for (int c = -3; c <= 3; c++){
						if (a * a + b * b * 1.3 + c * c > size * size + .8 * (hash(a, b, c, i) - .5)) continue;
						boolean top = a * a + (b + 1) * (b + 1) * 1.3 + c * c > size * size;
						put((int)x + a, (int)y + b, (int)z + c, green && top && b >= 0 ? GRASS : hash(a, b, c, i + 500) < .25F ? MOSSY : body);
					}
		}
	}

	// ---------------------------------------------------------------- islands

	private void island(int x0, int y0, int z0, int r, int seed, boolean tower, int height){
		ground(x0, y0, z0, r, seed);
		if (tower){
			int half = r > 12 ? 4 : 2;
			tower(x0 + (x0 < 0 ? -1 : 1) * r / 5, y0 + 1, z0 - r / 5, half, height, seed);
		}
		// Broken pieces of wall and lone stones, like graves.
		Random random = new Random(seed);
		for (int i = 0; i < r / 2; i++){
			double turn = random.nextDouble() * Math.PI * 2, far = r * (.45 + .35 * random.nextDouble());
			int x = x0 + (int)(Math.sin(turn) * far), z = z0 + (int)(Math.cos(turn) * far), tall = 1 + random.nextInt(4);
			if (get(x, y0, z) != GRASS || get(x, y0 + 1, z) != AIR) continue;
			boolean wall = random.nextInt(3) == 0, turned = random.nextBoolean();
			for (int a = 0; a < (wall ? 4 : 1); a++){
				int wx = turned ? x + a : x, wz = turned ? z : z + a;
				if (get(wx, y0, wz) != GRASS) break;
				for (int y = 0; y < tall - (wall ? a * random.nextInt(2) : 0); y++) put(wx, y0 + 1 + y, wz, brick(wx, y, wz));
			}
		}
	}

	private void ground(int x0, int y0, int z0, int r, int seed){
		for (int x = -r - 2; x <= r + 2; x++){
			for (int z = -r - 2; z <= r + 2; z++){
				double d = Math.sqrt(x * x + z * z) / r + .34 * (noise(x * .28F, 0, z * .28F, seed) - .5) + .08 * (hash(x, 0, z, seed) - .5);
				if (d > 1) continue;
				double inside = 1 - d;
				int depth = (int)(2 + r * 1.25 * Math.pow(inside, .8) + 5 * noise(x * .4F, 0, z * .4F, seed + 1) * Math.min(1, inside * 4) + 2.5 * hash(x, 1, z, seed));
				for (int i = 0; i < depth; i++){
					byte id = i == 0 ? GRASS : i < 3 ? DIRT
							: i < depth * .45 + 2 * hash(x, i, z, seed) ? (noise(x * .3F, i * .5F, z * .3F, seed + 2) < .5F ? CLAY : DIRT)
							: noise(x * .35F, i * .35F, z * .35F, seed + 3) < .5F ? COBBLE : STONE;
					put(x0 + x, y0 - i, z0 + z, id);
				}
				float plant = hash(x, 2, z, seed);
				if (plant < .16F) put(x0 + x, y0 + 1, z0 + z, TALL);
				else if (plant > .985F && d < .8) put(x0 + x, y0 + 1, z0 + z, LEAVES);
			}
		}
	}

	private static byte brick(int x, int y, int z){
		float kind = hash(x, y, z, 77);
		return kind < .2F ? BRICK_CRACK : kind < .36F ? BRICK_MOSS : kind < .44F ? COBBLE : BRICK;
	}

	/** A square watchtower, open to climb inside, with one corner of its top fallen. */
	private void tower(int x0, int y0, int z0, int half, int height, int seed){
		int broken = seed % 4, wide = half + 1;
		for (int x = -wide; x <= wide; x++){
			for (int z = -wide; z <= wide; z++){
				boolean outer = Math.abs(x) == wide || Math.abs(z) == wide;
				boolean wall = !outer && (Math.abs(x) == half || Math.abs(z) == half);
				boolean corner = Math.abs(x) >= half && Math.abs(z) >= half;
				// How much is missing over this column: most at the broken corner.
				double fall = (((broken & 1) == 0 ? x : -x) + ((broken & 2) == 0 ? z : -z)) / (2.0 * wide);
				int stands = height - (int)Math.max(0, fall * height * .55 + 2.5 * (hash(x, 0, z, seed) - .5));
				// The ground may end under the foot of the tower.
				for (int y = -1; y > -5 && get(x0 + x, y0 + y, z0 + z) == AIR && !outer; y--) put(x0 + x, y0 + y, z0 + z, COBBLE);
				for (int y = 0; y < stands; y++){
					boolean foot = y < 3 - (corner ? 0 : 1), crown = y >= height - 4;
					byte id = AIR;
					if (outer){
						if (foot || corner && y < height - 4 && half > 2 && (Math.abs(x) + Math.abs(z)) < 2 * wide) id = brick(x, y, z);
						if (crown && (y < height - 2 || ((x + z) & 3) < 2)) id = brick(x, y, z);
					}else if (wall){
						if (!crown || y < height - 3) id = brick(x, y, z);
					}else if (y % 8 == 7 && y < height - 2) id = hash(x, y, z, seed) < .2F ? AIR : PLANK;
					else if (y == 0) id = brick(x, y, z);
					put(x0 + x, y0 + y, z0 + z, id);
				}
			}
		}
		// Lit windows, one on each side of each floor.
		for (int y = 4; y < height - 6; y += 8)
			for (int side = 0; side < 4; side++)
				for (int a = 0; a < 2; a++){
					int x = side == 0 ? half : side == 1 ? -half : 0, z = side == 2 ? half : side == 3 ? -half : 0;
					if (get(x0 + x, y0 + y + a, z0 + z) == AIR || hash(x, y, z, seed + 1) < .25F) continue;
					put(x0 + x, y0 + y + a, z0 + z, GLASS);
					if (half > 2) put(x0 + x - Integer.signum(x), y0 + y + a, z0 + z - Integer.signum(z), GLOW);
				}
		// A door that looks at the disc, and a ladder up to the top.
		int door = x0 < 0 ? 1 : -1;
		for (int a = half; a <= wide; a++)
			for (int y = 1; y < 4; y++)
				for (int b = 0; b < (half > 2 ? 2 : 1); b++) put(x0 + door * a, y0 + y, z0 + b, AIR);
		for (int y = 1; y < height - 3; y++)
			if (get(x0 + 1 - half, y0 + y, z0 - half) != AIR) put(x0 + 1 - half, y0 + y, z0 + 1 - half, LADDER);
	}

	/** Behind the players: a round of broken columns and shelves, all that is left of the first library. */
	private void library(int x0, int y0, int z0){
		ground(x0, y0, z0, 20, 97);
		for (int x = -13; x <= 13; x++)
			for (int z = -13; z <= 13; z++){
				double d = Math.sqrt(x * x + z * z);
				if (d < 12.5) put(x0 + x, y0, z0 + z, d > 11.3 || d < 3.2 && d > 1.8 ? END : hash(x, 0, z, 97) < .3F ? OBSIDIAN : brick(x, 0, z));
				if (d < 12.5) put(x0 + x, y0 + 1, z0 + z, AIR);
			}
		for (int i = 0; i < 12; i++){
			double turn = (i + .5) * Math.PI / 6;
			int x = x0 + (int)Math.round(Math.sin(turn) * 11), z = z0 + (int)Math.round(Math.cos(turn) * 11);
			int tall = 5 + (int)(8 * hash(i, 0, 0, 98));
			for (int y = 1; y <= tall; y++)
				for (int a = 0; a < 2; a++)
					for (int b = 0; b < 2; b++)
						if (y < tall || hash(a, i, b, 98) < .5F) put(x + a, y0 + y, z + b, y == 1 || y == tall ? END : brick(x + a, y, z + b));
			// Shelves between the columns, away from the disc.
			if (Math.cos(turn) < -.2) continue;
			double next = turn + Math.PI / 12;
			for (int a = -2; a <= 2; a++){
				int sx = x0 + (int)Math.round(Math.sin(next) * 10 + Math.cos(next) * a), sz = z0 + (int)Math.round(Math.cos(next) * 10 - Math.sin(next) * a);
				int shelves = 1 + (int)(5 * hash(a, i, 1, 98));
				for (int y = 1; y <= shelves; y++) if (get(sx, y0 + y, sz) == AIR) put(sx, y0 + y, sz, SHELF);
			}
		}
		put(x0, y0 + 1, z0, OBSIDIAN);
		put(x0, y0 + 2, z0, VEIN);
	}

	// ---------------------------------------------------------------- books as big as houses

	private void closedBook(int x0, int y0, int z0, int wide, int tall, int thick, byte cover){
		for (int x = 0; x < wide; x++)
			for (int z = 0; z < tall; z++)
				for (int y = 0; y < thick; y++){
					boolean board = y == 0 || y == thick - 1, edge = x == wide - 1 || z == 0 || z == tall - 1;
					byte id = board ? cover : x == 0 ? cover : edge ? AIR : PAGE;
					// Golden corners, bands on the spine and a mark in the middle of the cover.
					if (board && edge | x == 0 && (x < 2 || x > wide - 3) && (z < 2 || z > tall - 3)) id = GOLD;
					if (x == 0 && (z == 3 || z == tall - 4)) id = GOLD;
					int mx = Math.abs(2 * x - wide + 1), mz = Math.abs(2 * z - tall + 1);
					if (y == thick - 1 && (mx + mz == 6 || mx + mz == 7)) id = GOLD;
					if (y == thick - 1 && mx + mz < 2) id = VEIN;
					// It floats a little tilted.
					if (id != AIR) put(x0 + x - wide / 2, y0 + y + (int)Math.floor(x * .24), z0 + z - tall / 2, id);
				}
	}

	private void openBook(int x0, int y0, int z0, int half, int tall){
		for (int x = -half; x <= half; x++)
			for (int z = 0; z < tall; z++){
				int far = Math.abs(x), rise = far == 0 ? 0 : far < 3 ? 1 : 2 + (far - 3) / 4;
				boolean edge = far == half || z == 0 || z == tall - 1;
				put(x0 + x, y0 + rise - 1, z0 + z - tall / 2, far == 0 || edge && (z < 2 || z > tall - 3) && far > half - 2 ? GOLD : PURPLE);
				if (edge || far == 0) continue;
				// Lines of writing, each with its own length.
				boolean line = z % 2 == 0 && z > 1 && z < tall - 2 && far > 1 && far < half - 1
						&& far - 1 < (half - 2) * (.55 + .6 * hash(x < 0 ? 0 : 1, z, x0, 99));
				put(x0 + x, y0 + rise, z0 + z - tall / 2, line ? INK : PAGE);
			}
	}
}

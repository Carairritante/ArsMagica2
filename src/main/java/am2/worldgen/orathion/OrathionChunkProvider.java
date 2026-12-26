package am2.worldgen.orathion;

import net.minecraft.block.Block;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Blocks;
import net.minecraft.util.IProgressUpdate;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;

import java.util.Collections;
import java.util.List;

/** Draws the plan of {@link OrathionStage} once for every slot along x. All the rest is sky. */
public class OrathionChunkProvider implements IChunkProvider {
	private static final int SLOT = OrathionRealm.SLOT_SIZE >> 4;
	private final World world;

	public OrathionChunkProvider(World world){
		this.world = world;
	}

	@Override
	public Chunk provideChunk(int chunkX, int chunkZ){
		int stageX = Math.floorMod(chunkX + SLOT / 2, SLOT) - SLOT / 2;
		byte[] plan = OrathionStage.plan().chunk(stageX, chunkZ);
		Chunk chunk;
		if (plan == null){
			chunk = new Chunk(world, chunkX, chunkZ);
		}else{
			Block[] blocks = new Block[65536];
			byte[] metas = new byte[65536];
			for (int x = 0; x < 16; x++)
				for (int z = 0; z < 16; z++)
					for (int y = OrathionStage.BOTTOM; y < OrathionStage.TOP; y++){
						byte id = plan[OrathionStage.index(x, y, z)];
						if (OrathionStage.block(id) == Blocks.air) continue;
						int at = x << 12 | z << 8 | y;
						blocks[at] = OrathionStage.block(id);
						metas[at] = (byte)OrathionStage.meta(id);
					}
			chunk = new Chunk(world, blocks, metas, chunkX, chunkZ);
		}
		chunk.generateSkylightMap();
		// Already complete: no ore, tree or ruin of another mod is added to it.
		chunk.isTerrainPopulated = true;
		return chunk;
	}

	@Override
	public Chunk loadChunk(int chunkX, int chunkZ){
		return provideChunk(chunkX, chunkZ);
	}

	@Override
	public boolean chunkExists(int chunkX, int chunkZ){
		return true;
	}

	@Override
	public void populate(IChunkProvider provider, int chunkX, int chunkZ){
	}

	@Override
	public boolean saveChunks(boolean all, IProgressUpdate progress){
		return true;
	}

	@Override
	public boolean unloadQueuedChunks(){
		return false;
	}

	@Override
	public boolean canSave(){
		return true;
	}

	@Override
	public String makeString(){
		return "OrathionRealm";
	}

	/** Nothing is born there by itself. */
	@Override
	public List getPossibleCreatures(EnumCreatureType type, int x, int y, int z){
		return Collections.emptyList();
	}

	@Override
	public ChunkPosition func_147416_a(World world, String structure, int x, int y, int z){
		return null;
	}

	@Override
	public int getLoadedChunkCount(){
		return 0;
	}

	@Override
	public void recreateStructures(int chunkX, int chunkZ){
	}

	@Override
	public void saveExtraData(){
	}
}

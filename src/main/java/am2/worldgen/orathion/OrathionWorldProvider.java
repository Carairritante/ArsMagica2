package am2.worldgen.orathion;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.Entity;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.Vec3;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManagerHell;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.client.IRenderHandler;

/** The dimension of Orathion: always the same dim purple hour, no weather, nobody's home. */
public class OrathionWorldProvider extends WorldProvider {
	private static final float DAYLIGHT = .72F;

	@Override
	protected void registerWorldChunkManager(){
		// The End's biome, so that no biome id is spent.
		this.worldChunkMgr = new WorldChunkManagerHell(BiomeGenBase.sky, 0);
		this.hasNoSky = false;
	}

	@Override
	public IChunkProvider createChunkGenerator(){
		return new OrathionChunkProvider(worldObj);
	}

	@Override
	public String getDimensionName(){
		return "Orathion";
	}

	/** Even the underside of the islands can be read. */
	@Override
	protected void generateLightBrightnessTable(){
		float least = .16F;
		for (int i = 0; i <= 15; i++){
			float dark = 1 - i / 15F;
			lightBrightnessTable[i] = (1 - dark) / (dark * 3 + 1) * (1 - least) + least;
		}
	}

	@Override
	public float calculateCelestialAngle(long time, float partialTicks){
		return 0;
	}

	@Override
	public float getSunBrightnessFactor(float partialTicks){
		return DAYLIGHT;
	}

	@Override
	public boolean isSurfaceWorld(){
		return false;
	}

	@Override
	public boolean canRespawnHere(){
		return false;
	}

	@Override
	public int getRespawnDimension(net.minecraft.entity.player.EntityPlayerMP player){
		return 0;
	}

	@Override
	public boolean canCoordinateBeSpawn(int x, int z){
		return false;
	}

	@Override
	public ChunkCoordinates getEntrancePortalLocation(){
		return new ChunkCoordinates(0, OrathionRealm.FLOOR_Y, OrathionRealm.ENTRY_Z);
	}

	@Override
	public ChunkCoordinates getSpawnPoint(){
		return getEntrancePortalLocation();
	}

	@Override
	public ChunkCoordinates getRandomizedSpawnPoint(){
		return getEntrancePortalLocation();
	}

	@Override
	public int getAverageGroundLevel(){
		return OrathionRealm.FLOOR_Y;
	}

	@Override
	public void calculateInitialWeather(){
	}

	@Override
	public void updateWeather(){
		worldObj.prevRainingStrength = worldObj.rainingStrength = 0;
		worldObj.prevThunderingStrength = worldObj.thunderingStrength = 0;
	}

	@Override
	public boolean canDoLightning(Chunk chunk){
		return false;
	}

	@Override
	public boolean canDoRainSnowIce(Chunk chunk){
		return false;
	}

	@Override
	public boolean canBlockFreeze(int x, int y, int z, boolean byWater){
		return false;
	}

	@Override
	public boolean canSnowAt(int x, int y, int z, boolean checkLight){
		return false;
	}

	@Override
	public boolean getWorldHasVoidParticles(){
		return false;
	}

	@Override
	public double getVoidFogYFactor(){
		return 1;
	}

	// ---------------------------------------------------------------- what the player sees

	@Override
	@SideOnly(Side.CLIENT)
	public float getSunBrightness(float partialTicks){
		return DAYLIGHT;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public float getStarBrightness(float partialTicks){
		return 0;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public float[] calcSunriseSunsetColors(float angle, float partialTicks){
		return null;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public boolean doesXZShowFog(int x, int z){
		return false;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public Vec3 getFogColor(float angle, float partialTicks){
		return OrathionSky.haze();
	}

	@Override
	@SideOnly(Side.CLIENT)
	public Vec3 getSkyColor(Entity camera, float partialTicks){
		return OrathionSky.haze();
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IRenderHandler getSkyRenderer(){
		// The cinematics put theirs over it for as long as a scene lasts.
		IRenderHandler over = super.getSkyRenderer();
		return over == null ? OrathionSky.INSTANCE : over;
	}

	@Override
	@SideOnly(Side.CLIENT)
	public IRenderHandler getCloudRenderer(){
		return OrathionSky.NO_CLOUDS;
	}
}

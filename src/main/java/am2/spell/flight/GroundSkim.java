package am2.spell.flight;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EntityDiggingFX;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import java.util.ArrayDeque;
import java.util.Random;

/**
 * Flying fast close to the ground (client, for every winged player; water and lava are WaterFlight's):
 * chips of the ground's own block are torn off and thrown to the sides, a trail of dust in its colour
 * swells behind, snow sprays on snow, and the ground rustles. The particle setting of each player applies.
 */
public final class GroundSkim {
	/** Skimming: feet at most this high over the ground, and at least SKIM_SPEED blocks per second. */
	static final double SKIM_HEIGHT = 3.0D, SKIM_SPEED = 9.0D;
	static final double PUFF_SECONDS = 1.4D;
	private static final ResourceLocation DUST = new ResourceLocation("arsmagica2", "textures/misc/vfx/asas/poeira.png");
	private static final Random RANDOM = new Random();

	/** Per wing: the dust in the air and ticks since the last rustle. */
	public static final class State {
		final ArrayDeque<Puff> puffs = new ArrayDeque<Puff>();
		int sound;

		/** Drops what has settled and says whether nothing is left in the air. */
		public boolean empty(double now){
			while (!puffs.isEmpty() && now - puffs.peekFirst().born > PUFF_SECONDS) puffs.pollFirst();
			return puffs.isEmpty();
		}

		public void clear(){
			puffs.clear();
		}
	}

	/** One puff of dust: where it rose, how it drifts, its colour and strength. */
	static final class Puff {
		final double x, y, z, dx, dz, born, size, alpha;
		final float[] colour;

		Puff(double x, double y, double z, double dx, double dz, double born, double size, double alpha, float[] colour){
			this.x = x;
			this.y = y;
			this.z = z;
			this.dx = dx;
			this.dz = dz;
			this.born = born;
			this.size = size;
			this.alpha = alpha;
			this.colour = colour;
		}
	}

	private GroundSkim() {}

	/** How strong the skim is (0..1) for a height over the ground and a horizontal speed (blocks per second). */
	static double strength(double height, double speed){
		if (height != height || height < -0.2D || height > SKIM_HEIGHT) return 0;
		return ArcaneWingPose.smooth((speed - SKIM_SPEED) / 10.0D) * (1 - ArcaneWingPose.smooth(height / SKIM_HEIGHT));
	}

	private static int count(int n){
		int setting = Minecraft.getMinecraft().gameSettings.particleSetting;
		return setting == 0 ? n : setting == 1 ? Math.max(1, n / 2) : Math.max(0, n / 5);
	}

	/** Height of the block to raise dust from, looking 4 below the feet; -1 over air, water or lava. */
	private static int blockBelow(World world, int x, double feet, int z){
		int top = MathHelper.floor_double(feet);
		for (int y = top; y >= 0 && y >= top - 4; y--){
			Material m = world.getBlock(x, y, z).getMaterial();
			if (m.isLiquid()) return -1;
			if (m.blocksMovement() || m == Material.snow) return y;
		}
		return -1;
	}

	/**
	 * One client tick.
	 * @param v velocity, blocks per tick (smoothed for other players)
	 */
	static void tick(World world, Entity entity, State st, double[] v, boolean resting, double now){
		while (!st.puffs.isEmpty() && now - st.puffs.peekFirst().born > PUFF_SECONDS) st.puffs.pollFirst();
		double h = Math.sqrt(v[0] * v[0] + v[2] * v[2]) * 20.0D;
		if (resting || h <= SKIM_SPEED) return;
		double feet = entity.boundingBox.minY;
		int bx = MathHelper.floor_double(entity.posX), bz = MathHelper.floor_double(entity.posZ);
		int by = blockBelow(world, bx, feet, bz);
		if (by < 0) return;
		Block block = world.getBlock(bx, by, bz);
		int meta = world.getBlockMetadata(bx, by, bz);
		block.setBlockBoundsBasedOnState(world, bx, by, bz);
		double surface = by + Math.min(1.0D, block.getBlockBoundsMaxY());
		double strength = strength(feet - surface, h);
		if (strength <= 0.02D) return;
		boolean snow = block.getMaterial() == Material.snow || block.getMaterial() == Material.craftedSnow;
		double fx = v[0] / (h / 20.0D), fz = v[2] / (h / 20.0D);      // forward, unit
		double sx = -fz, sz = fx;                                    // to one side

		int chips = count(3 + (int)(11 * strength));
		for (int i = 0; i < chips; i++){
			double back = 0.4D + RANDOM.nextDouble() * 1.8D, out = (RANDOM.nextDouble() - 0.5D) * 2.6D;
			double side = out < 0 ? -1 : 1;
			double x = entity.posX - fx * back + sx * out, z = entity.posZ - fz * back + sz * out;
			double push = 0.05D + 0.16D * RANDOM.nextDouble();
			double vx = sx * side * push - fx * 0.08D, vz = sz * side * push - fz * 0.08D;
			double vy = (0.14D + 0.26D * RANDOM.nextDouble()) * (0.5D + 0.5D * strength);
			EntityDiggingFX chip = new EntityDiggingFX(world, x, surface + 0.1D, z, 0, 0, 0, block, meta);
			chip.applyColourMultiplier(bx, by, bz);
			chip.motionX = vx;
			chip.motionY = vy;
			chip.motionZ = vz;
			chip.multipleParticleScaleBy(0.8F + RANDOM.nextFloat() * 0.6F);
			Minecraft.getMinecraft().effectRenderer.addEffect(chip);
			if (snow) world.spawnParticle("snowshovel", x, surface + 0.2D, z, vx * 0.7D, vy * 0.7D, vz * 0.7D);
		}

		float[] colour = dustColour(block, meta);
		// one plume to each side and one right behind
		for (int side = -1; side <= 1; side++){
			double back = 0.5D + RANDOM.nextDouble() * 0.9D, out = side * (0.7D + RANDOM.nextDouble() * 1.1D);
			double drift = 1.2D + RANDOM.nextDouble() * 2.0D;
			st.puffs.addLast(new Puff(entity.posX - fx * back + sx * out, surface + 0.25D, entity.posZ - fz * back + sz * out,
					sx * side * drift - fx * 0.6D, sz * side * drift - fz * 0.6D, now - RANDOM.nextDouble() * 0.03D,
					0.65D + 0.85D * strength, 0.45D + 0.55D * strength, colour));
		}

		if (--st.sound <= 0){
			st.sound = 5;
			world.playSound(entity.posX, surface, entity.posZ, block.stepSound.getStepResourcePath(), (float)(0.15D + 0.35D * strength),
					0.65F + RANDOM.nextFloat() * 0.2F, false);
		}
	}

	/**
	 * One burst of dust and chips of a block all around a point, for something hitting it.
	 *
	 * @param strength 0 to 1
	 */
	public static void burst(World world, State st, double x, double y, double z, Block block, int meta, double strength, double now){
		float[] colour = dustColour(block, meta);
		int plumes = 10 + (int)(8 * strength);
		for (int i = 0; i < plumes; i++){
			double angle = i * Math.PI * 2 / plumes + RANDOM.nextDouble() * 0.5D, drift = (1.2D + 2.6D * RANDOM.nextDouble()) * (0.5D + strength);
			st.puffs.addLast(new Puff(x + Math.cos(angle) * 0.35D, y + 0.15D + RANDOM.nextDouble() * 0.3D, z + Math.sin(angle) * 0.35D,
					Math.cos(angle) * drift, Math.sin(angle) * drift, now - RANDOM.nextDouble() * 0.05D, 0.60D + 0.75D * strength,
					0.70D + 0.30D * strength, colour));
		}
		int chips = count(10 + (int)(26 * strength));
		int bx = MathHelper.floor_double(x), by = MathHelper.floor_double(y), bz = MathHelper.floor_double(z);
		for (int i = 0; i < chips; i++){
			double angle = RANDOM.nextDouble() * Math.PI * 2, push = 0.08D + 0.30D * RANDOM.nextDouble() * (0.5D + strength);
			EntityDiggingFX chip = new EntityDiggingFX(world, x + Math.cos(angle) * 0.3D, y + 0.2D, z + Math.sin(angle) * 0.3D, 0, 0, 0, block, meta);
			chip.applyColourMultiplier(bx, by, bz);
			chip.motionX = Math.cos(angle) * push;
			chip.motionY = 0.12D + 0.34D * RANDOM.nextDouble();
			chip.motionZ = Math.sin(angle) * push;
			chip.multipleParticleScaleBy(0.8F + RANDOM.nextFloat() * 0.8F);
			Minecraft.getMinecraft().effectRenderer.addEffect(chip);
		}
	}

	/** The map colour of the block, paler, as dust is. */
	private static float[] dustColour(Block block, int meta){
		int colour = block.getMapColor(meta).colorValue;
		if (colour == 0) colour = 0x9A8A74;
		// a little darker than the ground and a little paler: it must show against the ground it rose from
		float dark = 0.82F, pale = 0.16F;
		return new float[]{((colour >> 16) & 255) / 255F * dark * (1 - pale) + pale, ((colour >> 8) & 255) / 255F * dark * (1 - pale) + pale,
				(colour & 255) / 255F * dark * (1 - pale) + pale};
	}

	/** The dust trail, facing the camera. */
	public static void draw(Minecraft mc, State st, double now){
		if (st.puffs.isEmpty()) return;
		Puff first = st.puffs.peekLast();
		int light = mc.theWorld.getLightBrightnessForSkyBlocks(MathHelper.floor_double(first.x), MathHelper.floor_double(first.y + 1.0D),
				MathHelper.floor_double(first.z), 0);
		float prevX = OpenGlHelper.lastBrightnessX, prevY = OpenGlHelper.lastBrightnessY;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
		try {
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
			GL11.glDepthMask(false);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light % 65536, light / 65536);
			mc.renderEngine.bindTexture(DUST);
			float rx = ActiveRenderInfo.rotationX, rxz = ActiveRenderInfo.rotationXZ, rz = ActiveRenderInfo.rotationZ,
					ryz = ActiveRenderInfo.rotationYZ, rxy = ActiveRenderInfo.rotationXY;
			Tessellator tess = Tessellator.instance;
			tess.startDrawingQuads();
			for (Puff p : st.puffs){
				double age = Math.max(0, now - p.born), life = age / PUFF_SECONDS;
				if (life >= 1) continue;
				double half = p.size * (0.55D + 2.0D * ArcaneWingPose.smooth(life));
				double x = p.x + p.dx * age * (1 - 0.4D * life) - RenderManager.renderPosX;
				double y = p.y + 0.9D * age - RenderManager.renderPosY;
				double z = p.z + p.dz * age * (1 - 0.4D * life) - RenderManager.renderPosZ;
				// never a cloud right in front of the camera
				double alpha = p.alpha * (1 - life * life) * ArcaneWingPose.smooth(age / 0.08D)
						* ArcaneWingPose.smooth((Math.sqrt(x * x + y * y + z * z) - 0.9D) / 1.6D);
				if (alpha <= 0.004D) continue;
				tess.setColorRGBA_F(p.colour[0], p.colour[1], p.colour[2], (float)Math.min(1, alpha));
				// the texture is soft: a second, smaller layer gives the heart of the cloud body
				for (double layer = half; layer > half * 0.5D; layer *= 0.65D){
					tess.addVertexWithUV(x - rx * layer - ryz * layer, y - rxz * layer, z - rz * layer - rxy * layer, 1, 1);
					tess.addVertexWithUV(x - rx * layer + ryz * layer, y + rxz * layer, z - rz * layer + rxy * layer, 1, 0);
					tess.addVertexWithUV(x + rx * layer + ryz * layer, y + rxz * layer, z + rz * layer + rxy * layer, 0, 0);
					tess.addVertexWithUV(x + rx * layer - ryz * layer, y - rxz * layer, z + rz * layer - rxy * layer, 0, 1);
				}
			}
			tess.draw();
		} finally {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevX, prevY);
			GL11.glDepthMask(true);
			GL11.glPopAttrib();
			GL11.glColor4f(1, 1, 1, 1);
		}
	}
}

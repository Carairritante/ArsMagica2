package am2.client.phase;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import am2.spell.phase.PhaseSync;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.MathHelper;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/**
 * Hides the open blocks in the local world only and draws copies that slide aside and come back. A block update
 * from the server always wins: it replaces what was remembered for that position.
 */
public class PhaseRenderer {
	private static final float SPEED = 0.125F, FLIGHT_SPEED = 0.34F;
	/** Opening this far from the caster only happens flying: the blocks have to get out of the way at once. */
	private static final double FAR_SQ = 4.0D * 4.0D;
	/** Copies farther than this from the camera are not drawn. */
	private static final double DRAW_SQ = 16.0D * 16.0D;

	private static final class Piece {
		Block block;
		int meta;
		float progress, previous, pushX, pushZ, lift, speed = SPEED;
		boolean wanted;
	}

	private final Map<ChunkPosition, Piece> pieces = new HashMap<ChunkPosition, Piece>();
	private final RenderBlocks renderBlocks = new RenderBlocks();
	private World world;

	@SubscribeEvent
	public void onClientTick(TickEvent.ClientTickEvent event){
		if (event.phase != TickEvent.Phase.END) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.theWorld != world){
			// the old world is gone together with its hidden blocks
			pieces.clear();
			PhaseSync.OPEN.clear();
			world = mc.theWorld;
		}
		if (world == null || mc.isGamePaused()) return;

		for (Piece piece : pieces.values()) piece.wanted = false;
		for (Map.Entry<Integer, int[]> open : PhaseSync.OPEN.entrySet()){
			Entity caster = world.getEntityByID(open.getKey());
			int[] at = open.getValue();
			for (int i = 0; i + 2 < at.length; i += 3){
				ChunkPosition position = new ChunkPosition(at[i], at[i + 1], at[i + 2]);
				Piece piece = pieces.get(position);
				if (piece == null){
					if (world.getBlock(at[i], at[i + 1], at[i + 2]).getMaterial() == Material.air) continue;
					piece = create(position, caster);
					pieces.put(position, piece);
				}
				piece.wanted = true;
			}
		}

		for (Iterator<Map.Entry<ChunkPosition, Piece>> it = pieces.entrySet().iterator(); it.hasNext(); ){
			Map.Entry<ChunkPosition, Piece> entry = it.next();
			ChunkPosition at = entry.getKey();
			Piece piece = entry.getValue();
			Block now = world.getBlock(at.chunkPosX, at.chunkPosY, at.chunkPosZ);
			boolean present = now.getMaterial() != Material.air;
			if (present && !piece.wanted && piece.block != null){
				it.remove(); // the server already put the real block back
				continue;
			}
			if (present){
				piece.block = now;
				piece.meta = world.getBlockMetadata(at.chunkPosX, at.chunkPosY, at.chunkPosZ);
				world.setBlock(at.chunkPosX, at.chunkPosY, at.chunkPosZ, Blocks.air, 0, 2);
			}
			piece.previous = piece.progress;
			piece.progress = MathHelper.clamp_float(piece.progress + (piece.wanted ? piece.speed : -piece.speed), 0F, 1F);
			if (!piece.wanted && piece.progress <= 0F && piece.previous <= 0F){
				if (piece.block != null) world.setBlock(at.chunkPosX, at.chunkPosY, at.chunkPosZ, piece.block, piece.meta, 2);
				it.remove();
			}
		}
	}

	private Piece create(ChunkPosition at, Entity caster){
		Piece piece = new Piece();
		if (caster != null){
			if (caster.getDistanceSq(at.chunkPosX + 0.5D, at.chunkPosY + 0.5D, at.chunkPosZ + 0.5D) > FAR_SQ) piece.speed = FLIGHT_SPEED;
			// part the way sideways, like curtains, relative to where the caster is looking
			double rightX = -Math.cos(Math.toRadians(caster.rotationYaw)), rightZ = -Math.sin(Math.toRadians(caster.rotationYaw));
			double side = (at.chunkPosX + 0.5D - caster.posX) * rightX + (at.chunkPosZ + 0.5D - caster.posZ) * rightZ;
			int sign = side > 0.2D ? 1 : side < -0.2D ? -1 : ((at.chunkPosX + at.chunkPosZ) & 1) == 0 ? 1 : -1;
			float reach = Math.abs(side) < 0.6D ? 1.5F : 1F;
			piece.pushX = (float)(rightX * sign) * reach;
			piece.pushZ = (float)(rightZ * sign) * reach;
			piece.lift = at.chunkPosY >= MathHelper.floor_double(caster.boundingBox.minY) + 2 ? 0.8F : 0.15F;
		}
		return piece;
	}

	@SubscribeEvent
	public void onRenderWorld(RenderWorldLastEvent event){
		Minecraft mc = Minecraft.getMinecraft();
		if (pieces.isEmpty() || mc.theWorld != world) return;
		mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_LIGHTING_BIT);
		mc.entityRenderer.enableLightmap(event.partialTicks);
		RenderHelper.enableStandardItemLighting();
		GL11.glEnable(GL12.GL_RESCALE_NORMAL);
		GL11.glColor4f(1F, 1F, 1F, 1F);
		for (Map.Entry<ChunkPosition, Piece> entry : pieces.entrySet()){
			ChunkPosition at = entry.getKey();
			Piece piece = entry.getValue();
			if (piece.block == null || mc.renderViewEntity == null || mc.renderViewEntity.getDistanceSq(
					at.chunkPosX + 0.5D, at.chunkPosY + 0.5D, at.chunkPosZ + 0.5D) > DRAW_SQ) continue;
			float p = piece.previous + (piece.progress - piece.previous) * event.partialTicks;
			float eased = p * p * (3F - 2F * p);
			int light = world.getLightBrightnessForSkyBlocks(at.chunkPosX, at.chunkPosY, at.chunkPosZ, 0);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light % 65536, light / 65536);
			float scale = 1F - 0.6F * eased;
			GL11.glPushMatrix();
			GL11.glTranslated(at.chunkPosX + 0.5D + piece.pushX * 0.85F * eased - RenderManager.renderPosX,
					at.chunkPosY + 0.5D + piece.lift * eased - RenderManager.renderPosY,
					at.chunkPosZ + 0.5D + piece.pushZ * 0.85F * eased - RenderManager.renderPosZ);
			GL11.glRotatef(35F * eased, piece.pushZ, 0.2F, -piece.pushX);
			GL11.glScalef(scale, scale, scale);
			renderBlocks.renderBlockAsItem(piece.block, piece.meta, 1F);
			GL11.glPopMatrix();
		}
		RenderHelper.disableStandardItemLighting();
		mc.entityRenderer.disableLightmap(event.partialTicks);
		GL11.glPopAttrib();
	}
}

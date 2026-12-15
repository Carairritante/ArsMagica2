package am2.client.slash;

import am2.AMCore;
import am2.spell.flight.FlightClient;
import am2.spell.slash.SlashRules;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.DoubleBuffer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * What a cut does to the world, as the player sees it, once it has landed (SLASH_HIT): the creatures it killed fall
 * apart in two halves along the line, the blocks it broke are shown split in two, sliding apart and falling, the
 * ones that lived bleed, a burst of light marks every hit, and a player who was cut sees the line cross their own
 * screen. It is only a picture: nothing of it exists in the world, and anything odd about a model or a block just
 * leaves that piece out.
 */
final class SlashEffects {
	private static final double CORPSE_LIFE = 1.5D, PIECE_LIFE = 1.3D, BURST_LIFE = 0.45D, OVERLAY_LIFE = 0.6D;
	private static final int MAX_CORPSES = 8, MAX_PIECES = 90, MAX_BURSTS = 40;

	private static final class Corpse {
		EntityLivingBase entity;
		double x, y, z, born;
		float yaw;
		double[] normal, direction;
		float[] tint;
	}

	private static final class Piece {
		Block block;
		int meta, x, y, z;
		double born;
		double[] normal, direction;
		float spin;
	}

	private static final class Burst {
		double x, y, z, size, born;
		float[] tint;
	}

	private static final class Bleeding {
		int entity;
		double until;
	}

	private static final List<Corpse> CORPSES = new ArrayList<Corpse>();
	private static final List<Piece> PIECES = new ArrayList<Piece>();
	private static final List<Burst> BURSTS = new ArrayList<Burst>();
	private static final List<Bleeding> BLEEDING = new ArrayList<Bleeding>();
	private static final Random RANDOM = new Random();
	private static final DoubleBuffer PLANE = BufferUtils.createDoubleBuffer(4);
	private static double overlayStart = -1.0D, overlayAngle;
	private static float[] overlayTint = {1, 1, 1};
	private static boolean overlayGolden;

	private SlashEffects(){}

	static double now(){
		return System.nanoTime() / 1.0E9D;
	}

	static void clear(){
		CORPSES.clear();
		PIECES.clear();
		BURSTS.clear();
		BLEEDING.clear();
		overlayStart = -1.0D;
	}

	// ---------------------------------------------------------------- what arrives

	/** A creature was cut. Called on the client's own thread. */
	static void hit(Minecraft mc, int id, boolean killed, double[] normal, double[] direction, int bleedTicks, boolean golden, float[] tint){
		World world = mc.theWorld;
		if (world == null || mc.thePlayer == null) return;
		Entity entity = world.getEntityByID(id);
		if (entity == null) return;
		if (entity == mc.thePlayer){
			overlayStart = now();
			overlayGolden = golden;
			overlayTint = tint;
			double[] right = SlashRules.right(mc.thePlayer.rotationYaw), forward = SlashRules.forward(mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch);
			double[] up = SlashRules.up(right, forward);
			double dx = direction[0] * right[0] + direction[1] * right[1] + direction[2] * right[2];
			double dy = direction[0] * up[0] + direction[1] * up[1] + direction[2] * up[2];
			overlayAngle = Math.atan2(-dy, dx);
			FlightClient.shake(golden ? 0.6D : 0.3D);
		}
		Burst burst = new Burst();
		burst.x = entity.posX;
		burst.y = entity.posY + entity.height / 2.0D;
		burst.z = entity.posZ;
		burst.size = Math.max(1.0D, Math.max(entity.height, entity.width) * (golden ? 1.9D : 1.5D));
		burst.born = now();
		burst.tint = tint;
		if (BURSTS.size() < MAX_BURSTS) BURSTS.add(burst);
		for (int i = 0; i < 10; i++){
			world.spawnParticle("reddust", burst.x + (RANDOM.nextDouble() - 0.5D) * entity.width, burst.y + (RANDOM.nextDouble() - 0.5D) * entity.height * 0.6D, burst.z + (RANDOM.nextDouble() - 0.5D) * entity.width, 0, 0, 0);
		}
		if (killed && entity instanceof EntityLivingBase && entity != mc.thePlayer && CORPSES.size() < MAX_CORPSES && !AMCore.config.NoGFX()){
			EntityLivingBase living = (EntityLivingBase)entity;
			Corpse corpse = new Corpse();
			corpse.entity = living;
			corpse.x = living.posX;
			corpse.y = living.posY;
			corpse.z = living.posZ;
			corpse.yaw = living.rotationYaw;
			corpse.normal = normal;
			corpse.direction = direction;
			corpse.tint = tint;
			corpse.born = now();
			living.deathTime = 0;
			living.hurtTime = 0;
			CORPSES.add(corpse);
			// the creature itself is gone: its two halves take its place
			living.setDead();
			for (int i = 0; i < 24; i++){
				double a = (RANDOM.nextDouble() - 0.5D) * living.width * 1.6D, b = (RANDOM.nextDouble() - 0.5D) * living.height;
				double px = corpse.x + direction[0] * a + 0 + (RANDOM.nextDouble() - 0.5D) * 0.2D;
				double py = corpse.y + living.height / 2.0D + direction[1] * a + b * 0.6D;
				double pz = corpse.z + direction[2] * a + (RANDOM.nextDouble() - 0.5D) * 0.2D;
				world.spawnParticle("reddust", px, py, pz, 0, 0, 0);
			}
		}else if (!killed && bleedTicks > 0){
			Bleeding bleeding = new Bleeding();
			bleeding.entity = id;
			bleeding.until = now() + bleedTicks / 20.0D;
			synchronized (BLEEDING){
				for (Iterator<Bleeding> it = BLEEDING.iterator(); it.hasNext(); ) if (it.next().entity == id) it.remove();
				BLEEDING.add(bleeding);
			}
		}
	}

	/** A block was cut. */
	static void block(Minecraft mc, int x, int y, int z, int blockId, int meta, double[] normal, double[] direction){
		if (PIECES.size() >= MAX_PIECES || AMCore.config.NoGFX()) return;
		Block block = Block.getBlockById(blockId);
		if (block == null || block.getMaterial().isLiquid() || block.getRenderType() != 0) return;
		Piece piece = new Piece();
		piece.block = block;
		piece.meta = meta;
		piece.x = x;
		piece.y = y;
		piece.z = z;
		piece.normal = normal;
		piece.direction = direction;
		piece.born = now();
		piece.spin = 18.0F + RANDOM.nextFloat() * 30.0F;
		PIECES.add(piece);
	}

	// ---------------------------------------------------------------- every tick

	static void tick(Minecraft mc){
		World world = mc.theWorld;
		if (world == null){
			clear();
			return;
		}
		double now = now();
		for (Iterator<Corpse> it = CORPSES.iterator(); it.hasNext(); ) if (now - it.next().born > CORPSE_LIFE) it.remove();
		for (Iterator<Piece> it = PIECES.iterator(); it.hasNext(); ) if (now - it.next().born > PIECE_LIFE) it.remove();
		for (Iterator<Burst> it = BURSTS.iterator(); it.hasNext(); ) if (now - it.next().born > BURST_LIFE) it.remove();
		synchronized (BLEEDING){
			for (Iterator<Bleeding> it = BLEEDING.iterator(); it.hasNext(); ){
				Bleeding bleeding = it.next();
				Entity e = world.getEntityByID(bleeding.entity);
				if (now > bleeding.until || e == null || e.isDead){
					it.remove();
					continue;
				}
				if (mc.thePlayer != null && mc.thePlayer.ticksExisted % 2 == 0){
					world.spawnParticle("reddust", e.posX + (RANDOM.nextDouble() - 0.5D) * e.width, e.posY + RANDOM.nextDouble() * e.height, e.posZ + (RANDOM.nextDouble() - 0.5D) * e.width, 0, 0, 0);
				}
			}
		}
	}

	// ---------------------------------------------------------------- the picture

	/** Called while the world's last things are drawn, with the GL state of {@link SlashClient#draw} already set. */
	static void draw(Minecraft mc, float partial){
		if (CORPSES.isEmpty() && PIECES.isEmpty() && BURSTS.isEmpty()) return;
		double camX = RenderManager.renderPosX, camY = RenderManager.renderPosY, camZ = RenderManager.renderPosZ;
		double now = now();
		try {
			drawBursts(mc, now, camX, camY, camZ);
			if (!PIECES.isEmpty()) drawPieces(mc, now, camX, camY, camZ, partial);
			if (!CORPSES.isEmpty()) drawCorpses(mc, now, camX, camY, camZ, partial);
		} finally {
			GL11.glDisable(GL11.GL_CLIP_PLANE0);
			GL11.glColor4f(1, 1, 1, 1);
		}
	}

	private static void drawBursts(Minecraft mc, double now, double camX, double camY, double camZ){
		if (BURSTS.isEmpty()) return;
		Tessellator t = Tessellator.instance;
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		mc.renderEngine.bindTexture(SlashClient.IMPACT);
		for (Burst burst : BURSTS){
			double age = (now - burst.born) / BURST_LIFE;
			if (age < 0 || age > 1) continue;
			double size = burst.size * (0.55D + 0.6D * Math.sqrt(age)) / 2.0D, alpha = 1.0D - age * age;
			GL11.glPushMatrix();
			GL11.glTranslated(burst.x - camX, burst.y - camY, burst.z - camZ);
			GL11.glRotatef(-RenderManager.instance.playerViewY, 0.0F, 1.0F, 0.0F);
			GL11.glRotatef(RenderManager.instance.playerViewX, 1.0F, 0.0F, 0.0F);
			GL11.glRotatef((float)(burst.born * 97.0D % 90.0D), 0.0F, 0.0F, 1.0F);
			t.startDrawingQuads();
			t.setColorRGBA_F(0.55F + 0.45F * burst.tint[0], 0.55F + 0.45F * burst.tint[1], 0.55F + 0.45F * burst.tint[2], (float)alpha);
			t.addVertexWithUV(-size, -size, 0, 0, 1);
			t.addVertexWithUV(size, -size, 0, 1, 1);
			t.addVertexWithUV(size, size, 0, 1, 0);
			t.addVertexWithUV(-size, size, 0, 0, 0);
			t.draw();
			GL11.glPopMatrix();
		}
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
	}

	private static void clip(double nx, double ny, double nz){
		PLANE.clear();
		PLANE.put(nx).put(ny).put(nz).put(0.0D);
		PLANE.flip();
		GL11.glClipPlane(GL11.GL_CLIP_PLANE0, PLANE);
		GL11.glEnable(GL11.GL_CLIP_PLANE0);
	}

	/** The two halves of a block, each carried off along the cut. */
	private static void drawPieces(Minecraft mc, double now, double camX, double camY, double camZ, float partial){
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glEnable(GL11.GL_ALPHA_TEST);
		GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
		GL11.glDepthMask(true);
		mc.entityRenderer.enableLightmap(partial);
		RenderHelper.disableStandardItemLighting();
		mc.renderEngine.bindTexture(TextureMap.locationBlocksTexture);
		Tessellator t = Tessellator.instance;
		for (Piece piece : PIECES){
			double age = now - piece.born;
			if (age < 0 || age > PIECE_LIFE) continue;
			double fall = 4.5D * age * age;
			float shrink = (float)Math.min(1.0D, (PIECE_LIFE - age) / 0.3D);
			int light = mc.theWorld.getLightBrightnessForSkyBlocks(piece.x, piece.y, piece.z, 0);
			for (int half = -1; half <= 1; half += 2){
				double slide = half * (0.04D + 0.9D * age), along = half * 0.7D * age;
				GL11.glPushMatrix();
				GL11.glTranslated(piece.x + 0.5D + piece.normal[0] * slide + piece.direction[0] * along - camX,
						piece.y + 0.5D + piece.normal[1] * slide + piece.direction[1] * along - fall - camY,
						piece.z + 0.5D + piece.normal[2] * slide + piece.direction[2] * along - camZ);
				GL11.glRotatef((float)(half * piece.spin * age * 3.0D), (float)piece.direction[0], (float)piece.direction[1], (float)piece.direction[2]);
				GL11.glScalef(shrink, shrink, shrink);
				clip(piece.normal[0] * half, piece.normal[1] * half, piece.normal[2] * half);
				cube(t, piece.block, piece.meta, light);
				GL11.glDisable(GL11.GL_CLIP_PLANE0);
				GL11.glPopMatrix();
			}
		}
		mc.entityRenderer.disableLightmap(partial);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glDepthMask(false);
	}

	private static void cube(Tessellator t, Block block, int meta, int light){
		int colour = block.getRenderColor(meta);
		float r = (colour >> 16 & 255) / 255.0F, g = (colour >> 8 & 255) / 255.0F, b = (colour & 255) / 255.0F;
		t.startDrawingQuads();
		t.setBrightness(light);
		face(t, block.getIcon(1, meta), r, g, b, 1.0F, 0, 1, 0);
		face(t, block.getIcon(0, meta), r, g, b, 0.5F, 0, -1, 0);
		face(t, block.getIcon(2, meta), r, g, b, 0.8F, 0, 0, -1);
		face(t, block.getIcon(3, meta), r, g, b, 0.8F, 0, 0, 1);
		face(t, block.getIcon(4, meta), r, g, b, 0.6F, -1, 0, 0);
		face(t, block.getIcon(5, meta), r, g, b, 0.6F, 1, 0, 0);
		t.draw();
	}

	private static void face(Tessellator t, IIcon icon, float r, float g, float b, float shade, int nx, int ny, int nz){
		if (icon == null) return;
		double u0 = icon.getMinU(), u1 = icon.getMaxU(), v0 = icon.getMinV(), v1 = icon.getMaxV();
		t.setColorOpaque_F(r * shade, g * shade, b * shade);
		double h = 0.5D;
		if (ny != 0){
			double y = ny * h;
			t.addVertexWithUV(-h, y, -h, u0, v0);
			t.addVertexWithUV(ny > 0 ? -h : h, y, h, ny > 0 ? u0 : u1, v1);
			t.addVertexWithUV(h, y, h, u1, v1);
			t.addVertexWithUV(ny > 0 ? h : -h, y, -h, ny > 0 ? u1 : u0, v0);
		}else if (nz != 0){
			double z = nz * h;
			t.addVertexWithUV(-h, h, z, u0, v0);
			t.addVertexWithUV(-h, -h, z, u0, v1);
			t.addVertexWithUV(h, -h, z, u1, v1);
			t.addVertexWithUV(h, h, z, u1, v0);
		}else{
			double x = nx * h;
			t.addVertexWithUV(x, h, -h, u0, v0);
			t.addVertexWithUV(x, -h, -h, u0, v1);
			t.addVertexWithUV(x, -h, h, u1, v1);
			t.addVertexWithUV(x, h, h, u1, v0);
		}
	}

	/** A creature that was killed by the cut, as two halves sliding apart along it and falling. */
	private static void drawCorpses(Minecraft mc, double now, double camX, double camY, double camZ, float partial){
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glEnable(GL11.GL_ALPHA_TEST);
		GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
		GL11.glDepthMask(true);
		GL11.glEnable(GL11.GL_CULL_FACE);
		mc.entityRenderer.enableLightmap(partial);
		RenderHelper.enableStandardItemLighting();
		for (Corpse corpse : CORPSES){
			double age = now - corpse.born;
			if (age < 0 || age > CORPSE_LIFE) continue;
			EntityLivingBase e = corpse.entity;
			float shrink = (float)Math.min(1.0D, (CORPSE_LIFE - age) / 0.4D);
			double fall = Math.min(e.height * 0.4D, 3.0D * age * age);
			double[] n = corpse.normal, d = corpse.direction;
			double centreHeight = e.height / 2.0D;
			for (int half = -1; half <= 1; half += 2){
				double slide = half * (0.03D + 0.55D * Math.min(age, 0.8D) * Math.max(0.6D, e.width)), along = half * 0.4D * age;
				GL11.glPushMatrix();
				GL11.glTranslated(corpse.x + n[0] * slide + d[0] * along - camX, corpse.y + n[1] * slide + d[1] * along - fall - camY, corpse.z + n[2] * slide + d[2] * along - camZ);
				// the plane runs through the middle of the body, so it is placed in the creature's own frame
				GL11.glTranslated(0, centreHeight, 0);
				GL11.glRotatef((float)(half * 22.0D * Math.min(age, 1.0D)), (float)d[0], (float)d[1], (float)d[2]);
				GL11.glScalef(shrink, shrink, shrink);
				clip(n[0] * half, n[1] * half, n[2] * half);
				GL11.glTranslated(0, -centreHeight, 0);
				try {
					e.deathTime = 0;
					e.hurtTime = 0;
					RenderManager.instance.renderEntityWithPosYaw(e, 0.0D, 0.0D, 0.0D, corpse.yaw, partial);
				} catch (Throwable ignored){
					corpse.born = -1.0E9D;
				}
				GL11.glDisable(GL11.GL_CLIP_PLANE0);
				GL11.glPopMatrix();
			}
		}
		RenderHelper.disableStandardItemLighting();
		mc.entityRenderer.disableLightmap(partial);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glDepthMask(false);
	}

	// ---------------------------------------------------------------- the screen of someone who was cut

	/** A white line across the screen of a player who was cut. */
	static void overlay(Minecraft mc, ScaledResolution resolution){
		if (overlayStart < 0) return;
		double age = (now() - overlayStart) / OVERLAY_LIFE;
		if (age > 1.0D){
			overlayStart = -1.0D;
			return;
		}
		int w = resolution.getScaledWidth(), h = resolution.getScaledHeight();
		float alpha = (float)(1.0D - age);
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
		try {
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_DEPTH_TEST);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
			Tessellator t = Tessellator.instance;
			// a flash, then the line
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			double flash = Math.max(0.0D, 1.0D - age * 5.0D);
			if (flash > 0){
				t.startDrawingQuads();
				t.setColorRGBA_F(1, 1, 1, (float)(flash * (overlayGolden ? 0.5D : 0.3D)));
				t.addVertex(0, h, 0);
				t.addVertex(w, h, 0);
				t.addVertex(w, 0, 0);
				t.addVertex(0, 0, 0);
				t.draw();
			}
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			mc.renderEngine.bindTexture(SlashClient.BODYLINE);
			double cx = w / 2.0D + Math.sin(overlayStart * 13.0D) * w * 0.08D, cy = h / 2.0D + Math.cos(overlayStart * 7.0D) * h * 0.08D;
			double length = Math.sqrt((double)w * w + (double)h * h), dx = Math.cos(overlayAngle), dy = Math.sin(overlayAngle);
			double thick = (overlayGolden ? 14.0D : 8.0D) * (1.0D - 0.5D * age), nx = -dy * thick, ny = dx * thick;
			t.startDrawingQuads();
			t.setColorRGBA_F(0.6F + 0.4F * overlayTint[0], 0.6F + 0.4F * overlayTint[1], 0.6F + 0.4F * overlayTint[2], alpha);
			t.addVertexWithUV(cx - dx * length - nx, cy - dy * length - ny, 0, 0, 0);
			t.addVertexWithUV(cx - dx * length + nx, cy - dy * length + ny, 0, 0, 1);
			t.addVertexWithUV(cx + dx * length + nx, cy + dy * length + ny, 0, 1, 1);
			t.addVertexWithUV(cx + dx * length - nx, cy + dy * length - ny, 0, 1, 0);
			t.draw();
		} finally {
			GL11.glPopAttrib();
			GL11.glColor4f(1, 1, 1, 1);
		}
	}
}

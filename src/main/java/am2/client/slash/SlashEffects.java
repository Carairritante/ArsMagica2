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
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityGolem;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySlime;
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
 * apart in two halves along the line, the blocks it broke are shown split in two with a cut face that still glows, the
 * ones that lived bleed, a burst of light marks every hit, and a player who was cut sees the line cross their own
 * screen. Everything waits an instant before it moves: the cut is over before the thing that was cut knows it. It is only a picture: nothing of it exists in the world, and anything odd about a model or a block just
 * leaves that piece out.
 */
final class SlashEffects {
	private static final double CORPSE_LIFE = 2.1D, PIECE_LIFE = 1.7D, BURST_LIFE = 0.45D, OVERLAY_LIFE = 0.6D;
	/** Seconds that something cut stays whole before its halves move. */
	private static final double CORPSE_WAIT = 0.22D, PIECE_WAIT = 0.12D;
	private static final int MAX_CORPSES = 8, MAX_PIECES = 200, MAX_BURSTS = 40;

	private static final class Corpse {
		EntityLivingBase entity;
		double x, y, z, born;
		float yaw;
		double[] normal, direction;
		float[] tint;
		boolean bleeds, embers;
	}

	private static final class Piece {
		Block block;
		int meta, x, y, z;
		double born, wait, life, floor;
		/** Away from the wall, toward whoever cut, or null when it only falls apart where it stands. */
		double[] out;
		double[] normal, direction;
		float spin;
		float[] tint;
		List<double[]> face;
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
	private static final float[] OVERLAY_WHITE = {1, 1, 1};
	private static float[] overlayTint = OVERLAY_WHITE;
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
		SlashSparks.clear();
		SlashDebris.clear();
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
		boolean blood = bleeds(entity);
		spray(entity, normal, direction, blood, tint, SlashSparks.many(killed ? 46 : 20));
		if (killed && entity instanceof EntityLivingBase && entity != mc.thePlayer && !(entity instanceof am2.bosses.EntityEarthGuardian) && !(entity instanceof am2.bosses.EntityArcaneGuardian) && !(entity instanceof am2.bosses.EntityLightningGuardian) && !(entity instanceof am2.bosses.EntityAirGuardian) && !(entity instanceof am2.bosses.EntityNatureGuardian) && !(entity instanceof am2.bosses.EntityFireGuardian) && !(entity instanceof am2.bosses.EntityEnderGuardian) && CORPSES.size() < MAX_CORPSES && !AMCore.config.NoGFX()){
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
			corpse.bleeds = blood;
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

	/** Bones, metal, fire and slime do not bleed: light flies off them instead. */
	private static boolean bleeds(Entity entity){
		return entity instanceof EntityLivingBase && !(entity instanceof EntitySkeleton || entity instanceof EntityGolem || entity instanceof EntityBlaze || entity instanceof EntitySlime);
	}

	/** Two fans, thrown to both sides of the cut and carried along by the blade. */
	private static void spray(Entity entity, double[] normal, double[] direction, boolean blood, float[] tint, int count){
		double middle = entity.posY + entity.height / 2.0D;
		for (int i = 0; i < count; i++){
			double side = i % 2 == 0 ? 1 : -1, at = (RANDOM.nextDouble() - 0.5D) * entity.width, speed = 1.5D + 5.5D * RANDOM.nextDouble(), out = side * (0.3D + 0.9D * RANDOM.nextDouble());
			SlashSparks.add(blood && i % 5 != 0 ? SlashSparks.BLOOD : SlashSparks.LIGHT, entity.posX + direction[0] * at, middle + direction[1] * at, entity.posZ + direction[2] * at,
					(direction[0] * 0.9D + normal[0] * out) * speed + RANDOM.nextGaussian() * 0.5D, (direction[1] * 0.9D + normal[1] * out) * speed + 1.5D + RANDOM.nextGaussian() * 0.5D, (direction[2] * 0.9D + normal[2] * out) * speed + RANDOM.nextGaussian() * 0.5D,
					0.7D, 0.045D, tint);
		}
	}

	/** A block was cut. */
	static void block(Minecraft mc, int x, int y, int z, int blockId, int meta, double[] normal, double[] direction, boolean golden, float[] tint){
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
		piece.tint = tint;
		piece.face = SlashShapes.section(normal);
		piece.wait = PIECE_WAIT;
		piece.life = PIECE_LIFE;
		if (golden){
			// the view of whoever cut lies in the plane and across the line
			double[] ray = SlashShapes.unit(SlashShapes.cross(direction, normal));
			piece.out = new double[]{-ray[0], -ray[1], -ray[2]};
			piece.wait = 0.10D + 0.10D * RANDOM.nextDouble();
			piece.floor = SlashDebris.floor(mc, x + 0.5D + piece.out[0] * 2.0D, y, z + 0.5D + piece.out[2] * 2.0D);
			piece.life = Math.min(3.4D, piece.wait + Math.sqrt(Math.max(0.0D, y - piece.floor) / 5.0D) + 1.1D);
			SlashDebris.block(mc, x, y, z, block, meta, normal, piece.out);
		}
		PIECES.add(piece);
		// dust and chips blown out of the cut
		String chips = "blockdust_" + blockId + "_" + meta;
		for (int i = 0; i < (AMCore.config.LowGFX() ? 1 : 4); i++){
			double side = i % 2 == 0 ? 0.18D : -0.18D;
			mc.theWorld.spawnParticle(chips, x + RANDOM.nextDouble(), y + RANDOM.nextDouble(), z + RANDOM.nextDouble(), normal[0] * side + RANDOM.nextGaussian() * 0.04D, normal[1] * side + 0.05D, normal[2] * side + RANDOM.nextGaussian() * 0.04D);
		}
	}

	// ---------------------------------------------------------------- every tick

	static void tick(Minecraft mc){
		World world = mc.theWorld;
		if (world == null){
			clear();
			return;
		}
		double now = now();
		SlashSparks.tick();
		SlashDebris.tick();
		// in the end what is left of the halves goes up as embers
		for (Corpse corpse : CORPSES){
			if (corpse.embers || now - corpse.born < CORPSE_LIFE - 0.45D) continue;
			corpse.embers = true;
			double w = corpse.entity.width, h = corpse.entity.height;
			for (int i = SlashSparks.many(26); i > 0; i--)
				SlashSparks.add(SlashSparks.LIGHT, corpse.x + (RANDOM.nextDouble() - 0.5D) * w * 2.2D, corpse.y + RANDOM.nextDouble() * h * 0.6D, corpse.z + (RANDOM.nextDouble() - 0.5D) * w * 2.2D, RANDOM.nextGaussian() * 0.4D, 2.5D + RANDOM.nextDouble() * 2.5D, RANDOM.nextGaussian() * 0.4D, 0.8D, 0.03D, corpse.tint);
		}
		for (Iterator<Corpse> it = CORPSES.iterator(); it.hasNext(); ) if (now - it.next().born > CORPSE_LIFE) it.remove();
		for (Iterator<Piece> it = PIECES.iterator(); it.hasNext(); ) if (piecesOver(now, it.next())) it.remove();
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
					if (bleeds(e)) SlashSparks.add(SlashSparks.BLOOD, e.posX + (RANDOM.nextDouble() - 0.5D) * e.width, e.posY + e.height * (0.3D + 0.5D * RANDOM.nextDouble()), e.posZ + (RANDOM.nextDouble() - 0.5D) * e.width, RANDOM.nextGaussian() * 0.6D, 0.4D, RANDOM.nextGaussian() * 0.6D, 0.6D, 0.035D, OVERLAY_WHITE);
				}
			}
		}
	}

	private static boolean piecesOver(double now, Piece piece){
		return now - piece.born > piece.life;
	}

	// ---------------------------------------------------------------- the picture

	/** Called while the world's last things are drawn, with the GL state of {@link SlashClient#draw} already set. */
	static void draw(Minecraft mc, float partial){
		if (CORPSES.isEmpty() && PIECES.isEmpty() && BURSTS.isEmpty() && SlashDebris.isEmpty()) return;
		double camX = RenderManager.renderPosX, camY = RenderManager.renderPosY, camZ = RenderManager.renderPosZ;
		double now = now();
		try {
			drawBursts(mc, now, camX, camY, camZ);
			if (!PIECES.isEmpty() || !SlashDebris.isEmpty()) drawPieces(mc, now, camX, camY, camZ, partial);
			if (!CORPSES.isEmpty()) drawCorpses(mc, now, camX, camY, camZ, partial);
			SlashDebris.dust(now, camX, camY, camZ);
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
			if (age < 0 || age > piece.life) continue;
			double moved = Math.max(0.0D, age - piece.wait);
			float shrink = (float)Math.min(1.0D, (piece.life - age) / 0.3D);
			int light = SlashDebris.light(mc, piece.x, piece.y, piece.z, piece.out);
			double[] downhill = SlashShapes.slide(piece.normal, piece.direction);
			for (int half = -1; half <= 1; half += 2){
				// the half on top slides off first; the other one gives way a little later
				boolean top = downhill != null && piece.normal[1] * half > 0;
				double loose = downhill == null || top ? moved : Math.max(0.0D, moved - 0.18D), fall = 5.0D * loose * loose;
				double slide = half * (0.02D + (downhill == null ? 1.0D : 0.45D) * moved);
				double outward = 0;
				if (piece.out != null){
					// it leaves the wall while it falls, and stops where the ground is
					double most = Math.max(0.0D, piece.y - piece.floor), stops = Math.sqrt(most / 5.0D);
					if (fall > most){
						fall = most;
						loose = stops;
					}
					double free = Math.min(moved, stops + 0.25D);
					outward = 2.6D * free * free / (0.35D + free);
					slide = half * (0.02D + 0.9D * Math.min(moved, stops + 0.25D));
				}
				double[] along = downhill == null ? piece.direction : downhill;
				double run = downhill == null ? half * 0.5D * moved : (top ? 1.5D : 0.15D) * SlashShapes.easeIn(moved * 1.4D);
				GL11.glPushMatrix();
				GL11.glTranslated(piece.x + 0.5D + piece.normal[0] * slide + along[0] * run + (piece.out == null ? 0 : piece.out[0] * outward) - camX,
						piece.y + 0.5D + piece.normal[1] * slide + along[1] * run - fall - camY,
						piece.z + 0.5D + piece.normal[2] * slide + along[2] * run + (piece.out == null ? 0 : piece.out[2] * outward) - camZ);
				GL11.glRotatef((float)(half * piece.spin * loose * 3.0D), (float)piece.direction[0], (float)piece.direction[1], (float)piece.direction[2]);
				GL11.glScalef(shrink, shrink, shrink);
				clip(piece.normal[0] * half, piece.normal[1] * half, piece.normal[2] * half);
				cube(t, piece.block, piece.meta, light);
				GL11.glDisable(GL11.GL_CLIP_PLANE0);
				face(t, piece, light, 1.0D - age / 0.7D, half);
				GL11.glPopMatrix();
			}
		}
		mc.renderEngine.bindTexture(TextureMap.locationBlocksTexture);
		SlashDebris.chips(now, camX, camY, camZ);
		mc.entityRenderer.disableLightmap(partial);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glDepthMask(false);
	}

	/** The face the cut left, so that the half is solid; its rim is still hot for a moment. */
	private static void face(Tessellator t, Piece piece, int light, double hot, int half){
		IIcon icon = piece.block.getIcon(2, piece.meta);
		int n = piece.face.size();
		if (icon == null || n < 3) return;
		double[][] basis = SlashShapes.basis(piece.normal);
		double off = 0.002D * half;
		float shade = 0.55F;
		int colour = piece.block.getRenderColor(piece.meta);
		t.startDrawing(GL11.GL_TRIANGLE_FAN);
		t.setBrightness(light);
		t.setColorOpaque_F((colour >> 16 & 255) / 255.0F * shade, (colour >> 8 & 255) / 255.0F * shade, (colour & 255) / 255.0F * shade);
		for (double[] p : piece.face){
			double u = SlashShapes.clamp(SlashShapes.dot(p, basis[0]) * 0.7D + 0.5D), v = SlashShapes.clamp(SlashShapes.dot(p, basis[1]) * 0.7D + 0.5D);
			t.addVertexWithUV(p[0] + piece.normal[0] * off, p[1] + piece.normal[1] * off, p[2] + piece.normal[2] * off, icon.getMinU() + (icon.getMaxU() - icon.getMinU()) * u, icon.getMinV() + (icon.getMaxV() - icon.getMinV()) * v);
		}
		t.draw();
		if (hot <= 0) return;
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glEnable(GL11.GL_BLEND);
		SlashDraw.additive();
		t.startDrawingQuads();
		t.setBrightness(15728880);
		for (int i = 0; i < n; i++){
			double[] a = piece.face.get(i), b = piece.face.get((i + 1) % n);
			SlashDraw.colour(t, piece.tint, 0.5D * hot, hot);
			t.addVertex(a[0] + piece.normal[0] * off * 2, a[1] + piece.normal[1] * off * 2, a[2] + piece.normal[2] * off * 2);
			t.addVertex(b[0] + piece.normal[0] * off * 2, b[1] + piece.normal[1] * off * 2, b[2] + piece.normal[2] * off * 2);
			SlashDraw.colour(t, piece.tint, 0.0D, hot * 0.15D);
			t.addVertex(b[0] * 0.55D + piece.normal[0] * off * 2, b[1] * 0.55D + piece.normal[1] * off * 2, b[2] * 0.55D + piece.normal[2] * off * 2);
			t.addVertex(a[0] * 0.55D + piece.normal[0] * off * 2, a[1] * 0.55D + piece.normal[1] * off * 2, a[2] * 0.55D + piece.normal[2] * off * 2);
		}
		t.draw();
		SlashDraw.normal();
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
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

	/** The line of light where the body was cut, until its halves have come apart. */
	private static void seam(Minecraft mc, Corpse corpse, double age, double camX, double camY, double camZ, float partial){
		double left = 1.0D - age / (CORPSE_WAIT + 0.35D);
		if (left <= 0) return;
		double size = Math.max(corpse.entity.height, corpse.entity.width) * 0.75D;
		double[] d = corpse.direction, at = {corpse.x - camX, corpse.y + corpse.entity.height / 2.0D - camY, corpse.z - camZ};
		double[][] line = new double[5][];
		for (int i = 0; i < line.length; i++){
			double s = (i / 2.0D - 1.0D) * size;
			line[i] = new double[]{at[0] + d[0] * s, at[1] + d[1] * s, at[2] + d[2] * s};
		}
		GL11.glDisable(GL11.GL_LIGHTING);
		GL11.glDisable(GL11.GL_DEPTH_TEST);
		GL11.glEnable(GL11.GL_BLEND);
		mc.entityRenderer.disableLightmap(partial);
		SlashDraw.additive();
		mc.renderEngine.bindTexture(SlashClient.FLARE);
		Tessellator t = Tessellator.instance;
		t.startDrawingQuads();
		SlashDraw.colour(t, corpse.tint, 0.1D, left);
		SlashDraw.ribbon(t, line, SlashDraw.taper(line.length, size * 0.28D * left, 1.0D), 0, 1, false);
		SlashDraw.colour(t, corpse.tint, 1.0D, left);
		SlashDraw.ribbon(t, line, SlashDraw.taper(line.length, size * 0.09D, 1.0D), 0, 1, false);
		t.draw();
		SlashDraw.normal();
		mc.entityRenderer.enableLightmap(partial);
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glEnable(GL11.GL_DEPTH_TEST);
		GL11.glEnable(GL11.GL_LIGHTING);
	}

	/** A creature that was killed by the cut, as two halves sliding apart along it and falling. */
	private static void drawCorpses(Minecraft mc, double now, double camX, double camY, double camZ, float partial){
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glEnable(GL11.GL_ALPHA_TEST);
		GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
		GL11.glDepthMask(true);
		// what is seen through the cut is the inside of the model, not a hole
		GL11.glDisable(GL11.GL_CULL_FACE);
		mc.entityRenderer.enableLightmap(partial);
		RenderHelper.enableStandardItemLighting();
		for (Corpse corpse : CORPSES){
			double age = now - corpse.born;
			if (age < 0 || age > CORPSE_LIFE) continue;
			EntityLivingBase e = corpse.entity;
			float shrink = (float)Math.min(1.0D, (CORPSE_LIFE - age) / 0.4D);
			double moved = Math.max(0.0D, age - CORPSE_WAIT);
			double[] n = corpse.normal, d = corpse.direction;
			double centreHeight = e.height / 2.0D;
			double[] downhill = SlashShapes.slide(n, d);
			for (int half = -1; half <= 1; half += 2){
				double slide, run, fall, turn;
				double[] along = downhill == null ? d : downhill;
				if (downhill == null){
					// cut from head to foot: both halves fall away from each other
					slide = half * (0.02D + 0.75D * SlashShapes.easeIn(moved) * Math.max(0.6D, e.width));
					run = 0;
					fall = Math.min(e.height * 0.35D, 1.4D * moved * moved);
					turn = half * 55.0D * SlashShapes.easeIn(moved);
				}else if (n[1] * half > 0){
					// the upper half slips along the cut, slowly, then falls off
					double off = Math.max(0.0D, moved - 0.45D);
					slide = half * (0.02D + 0.12D * moved);
					run = Math.max(0.5D, e.width) * (0.25D * SlashShapes.easeOut(moved / 0.5D) + 1.1D * off);
					fall = Math.min(e.height * 0.5D, 4.5D * off * off);
					turn = 70.0D * Math.min(1.0D, off * 1.3D) + 6.0D * SlashShapes.clamp(moved / 0.45D);
				}else{
					// the lower half stands a moment longer, then goes down
					double off = Math.max(0.0D, moved - 0.8D);
					slide = 0;
					run = -0.35D * off;
					fall = Math.min(e.height * 0.3D, 2.0D * off * off);
					turn = -28.0D * Math.min(1.0D, off * 1.2D);
				}
				GL11.glPushMatrix();
				GL11.glTranslated(corpse.x + n[0] * slide + along[0] * run - camX, corpse.y + n[1] * slide + along[1] * run - fall - camY, corpse.z + n[2] * slide + along[2] * run - camZ);
				// the plane runs through the middle of the body, so it is placed in the creature's own frame
				GL11.glTranslated(0, centreHeight, 0);
				double[] axis = downhill == null ? d : SlashShapes.unit(SlashShapes.cross(n, along));
				GL11.glRotatef((float)turn, (float)axis[0], (float)axis[1], (float)axis[2]);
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
			seam(mc, corpse, age, camX, camY, camZ, partial);
		}
		RenderHelper.disableStandardItemLighting();
		mc.entityRenderer.disableLightmap(partial);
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

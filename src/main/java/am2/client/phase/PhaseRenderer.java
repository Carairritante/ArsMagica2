package am2.client.phase;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import am2.AMCore;
import am2.spell.flight.FlightPhysics;
import am2.spell.phase.PhaseSync;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.MathHelper;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraftforge.client.event.FOVUpdateEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/**
 * Hides the open blocks in the local world only and draws copies that burst aside, float around the way like debris and
 * come back. The walls left bare show arcane lines, and the hole has a burning outline. A block update from the server
 * always wins: it replaces what was remembered for that position. The rest of the show is in {@link PhaseEffects} and
 * {@link PhaseScreen}.
 */
public class PhaseRenderer implements PhaseShapes.Cells {
	private static final float SPEED = 0.15F, FLIGHT_SPEED = 0.34F;
	/** Copies farther than this from the camera are not drawn. */
	private static final double DRAW_SQ = 16.0D * 16.0D;
	/** And the arcane lines and the outline, farther than this. */
	private static final double LINES_SQ = 14.0D * 14.0D;
	/** Size of the floating copies, and seconds that the light of a block back in its place takes to go out. */
	private static final float SMALL = 0.30F;
	private static final double SCAR_LIFE = 0.45D;
	private static final int MAX_SCARS = 160;

	private static final class Piece {
		Block block;
		int meta;
		float progress, previous, pushX, pushZ, lift, speed = SPEED;
		boolean wanted;
		/** Ticks until it moves: the blocks go one after another, from the caster outwards. */
		int wait;
		float spin, bob;
		float[] tint = PhaseDraw.VIOLET;
		/** What is around it, worked out every tick. */
		List<Integer> walls;
		List<PhaseShapes.Edge> outline;
	}

	/** The light left on a block that has just come back. */
	private static final class Scar {
		ChunkPosition at;
		double born;
		float[] tint;
	}

	private final Map<ChunkPosition, Piece> pieces = new HashMap<ChunkPosition, Piece>();
	private final RenderBlocks renderBlocks = new RenderBlocks();
	private final List<Scar> scars = new java.util.ArrayList<Scar>();
	/** Casters shown last tick, so that the end of the passage is noticed: entity id to whether it was a flight. */
	private final Map<Integer, Boolean> casters = new HashMap<Integer, Boolean>();
	private final Random random = new Random();
	/** Floor put back here by the local player's landing, ahead of the server's answer. */
	private final Set<ChunkPosition> landed = new HashSet<ChunkPosition>();
	private boolean wasFlying;
	private World world;

	@SubscribeEvent
	public void onClientTick(TickEvent.ClientTickEvent event){
		if (event.phase != TickEvent.Phase.END) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.theWorld != world){
			// the old world is gone together with its hidden blocks
			pieces.clear();
			scars.clear();
			casters.clear();
			PhaseSync.clear();
			PhaseEffects.clear();
			landed.clear();
			world = mc.theWorld;
		}
		if (world == null || mc.isGamePaused()) return;

		EntityPlayer self = mc.thePlayer;
		PhaseSync.expire();
		if (self != null) land(self);
		for (Piece piece : pieces.values()) piece.wanted = false;
		for (Map.Entry<Integer, int[]> open : PhaseSync.OPEN.entrySet()){
			Entity caster = world.getEntityByID(open.getKey());
			int[] at = open.getValue();
			for (int i = 0; i + 2 < at.length; i += 3){
				ChunkPosition position = new ChunkPosition(at[i], at[i + 1], at[i + 2]);
				if (caster == self && landed.contains(position)) continue;
				Piece piece = pieces.get(position);
				if (piece == null){
					if (world.getBlock(at[i], at[i + 1], at[i + 2]).getMaterial() == Material.air) continue;
					piece = create(position, caster, PhaseSync.FLYING.containsKey(open.getKey()));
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
			if (piece.wait > 0 && piece.wanted) piece.wait--;
			else piece.progress = MathHelper.clamp_float(piece.progress + (piece.wanted ? piece.speed : -piece.speed), 0F, 1F);
			if (!piece.wanted && piece.progress <= 0F && piece.previous <= 0F){
				if (piece.block != null){
					world.setBlock(at.chunkPosX, at.chunkPosY, at.chunkPosZ, piece.block, piece.meta, 2);
					scar(at, piece);
				}
				it.remove();
			}
		}
		if (AMCore.config.NoGFX()){
			for (Piece piece : pieces.values()) piece.walls = null;
			return;
		}
		surroundings(mc);
		followCasters(mc, self);
	}

	private void scar(ChunkPosition at, Piece piece){
		if (scars.size() >= MAX_SCARS || AMCore.config.NoGFX()) return;
		Scar scar = new Scar();
		scar.at = at;
		scar.born = PhaseDraw.now();
		scar.tint = piece.tint;
		scars.add(scar);
	}

	/** The walls and the outline of the hole as it is now, with a few flecks of light coming off it. */
	private void surroundings(Minecraft mc){
		for (Map.Entry<ChunkPosition, Piece> entry : pieces.entrySet()){
			ChunkPosition at = entry.getKey();
			Piece piece = entry.getValue();
			piece.walls = null;
			piece.outline = null;
			if (far(mc, at, LINES_SQ)) continue;
			piece.walls = PhaseShapes.walls(at.chunkPosX, at.chunkPosY, at.chunkPosZ, this);
			piece.outline = PhaseShapes.outline(at.chunkPosX, at.chunkPosY, at.chunkPosZ, this);
			if (!piece.wanted || piece.progress < 0.4F) continue;
			for (PhaseShapes.Edge e : piece.outline){
				if (random.nextInt(AMCore.config.LowGFX() ? 60 : 16) != 0) continue;
				double f = random.nextDouble();
				PhaseSparks.add(PhaseSparks.FLECK, e.ax + (e.bx - e.ax) * f, e.ay + (e.by - e.ay) * f, e.az + (e.bz - e.az) * f,
						e.outX * 0.7D + PhaseSparks.jitter(0.4D), e.outY * 0.7D + 0.3D + PhaseSparks.jitter(0.4D), e.outZ * 0.7D + PhaseSparks.jitter(0.4D),
						0.9D, 0.045D, random.nextInt(3) == 0 ? PhaseDraw.GOLD : piece.tint);
			}
		}
	}

	private static boolean far(Minecraft mc, ChunkPosition at, double limit){
		return mc.renderViewEntity == null || mc.renderViewEntity.getDistanceSq(at.chunkPosX + 0.5D, at.chunkPosY + 0.5D, at.chunkPosZ + 0.5D) > limit;
	}

	@Override
	public boolean open(int x, int y, int z){
		return pieces.containsKey(new ChunkPosition(x, y, z));
	}

	@Override
	public boolean solid(int x, int y, int z){
		return world.getBlock(x, y, z).getMaterial().isSolid();
	}

	/** Beginnings, crossings and ends, for everyone with the passage on. */
	private void followCasters(Minecraft mc, EntityPlayer self){
		for (Integer id : PhaseSync.ON.keySet()){
			Entity caster = world.getEntityByID(id);
			if (caster == null || caster.isDead) continue;
			boolean flying = PhaseSync.FLYING.containsKey(id);
			if (PhaseSync.STARTED.remove(id) != null){
				am2.cinematics.client.GoldenCasting.passage(id);
				PhaseEffects.opened(mc, caster, flying);
			}
			casters.put(id, flying);
			Piece around = pieces.get(new ChunkPosition(MathHelper.floor_double(caster.posX),
					MathHelper.floor_double(caster.boundingBox.minY + 0.9D), MathHelper.floor_double(caster.posZ)));
			boolean inWall = around != null && around.wanted;
			PhaseEffects.tickCaster(mc, caster, flying, inWall);
			if (caster == self) PhaseScreen.tick(inWall, PhaseEffects.tint(id, flying));
		}
		for (Iterator<Map.Entry<Integer, Boolean>> it = casters.entrySet().iterator(); it.hasNext(); ){
			Map.Entry<Integer, Boolean> known = it.next();
			if (PhaseSync.ON.containsKey(known.getKey())) continue;
			Entity caster = world.getEntityByID(known.getKey());
			// one that only went out of sight just stops being shown
			if (PhaseSync.ENDED.remove(known.getKey()) != null && caster != null) PhaseEffects.closed(mc, caster, known.getValue());
			PhaseEffects.forget(known.getKey());
			it.remove();
		}
		if (self == null || !PhaseSync.ON.containsKey(self.getEntityId())) PhaseScreen.tick(false, null);
		PhaseEffects.tick();
		double now = PhaseDraw.now();
		for (Iterator<Scar> it = scars.iterator(); it.hasNext(); ) if (now - it.next().born > SCAR_LIFE) it.remove();
	}

	/**
	 * The moment the local player stops flying the floor has to be solid again: waiting for the server and the
	 * closing animation would drop them into the ground.
	 */
	private void land(EntityPlayer self){
		boolean flying = self.capabilities.isFlying;
		if (flying || !PhaseSync.OPEN.containsKey(self.getEntityId())) landed.clear();
		if (!flying && wasFlying){
			double floorTop = self.boundingBox.minY + 0.6D;
			for (Iterator<Map.Entry<ChunkPosition, Piece>> it = pieces.entrySet().iterator(); it.hasNext(); ){
				Map.Entry<ChunkPosition, Piece> entry = it.next();
				ChunkPosition at = entry.getKey();
				Piece piece = entry.getValue();
				if (at.chunkPosY + 1 > floorTop) continue;
				if (piece.block != null && world.getBlock(at.chunkPosX, at.chunkPosY, at.chunkPosZ).getMaterial() == Material.air)
					world.setBlock(at.chunkPosX, at.chunkPosY, at.chunkPosZ, piece.block, piece.meta, 2);
				landed.add(at);
				it.remove();
			}
		}
		wasFlying = flying;
	}

	/** Flying, the blocks part outwards from the line of flight, leaving a round tunnel. */
	private static void partRound(Piece piece, ChunkPosition at, Entity caster){
		double[] way = FlightPhysics.look(caster.rotationYaw, caster.rotationPitch);
		double x = at.chunkPosX + 0.5D - caster.posX, y = at.chunkPosY + 0.5D - (caster.boundingBox.minY + 0.9D),
				z = at.chunkPosZ + 0.5D - caster.posZ;
		double along = x * way[0] + y * way[1] + z * way[2];
		x -= way[0] * along;
		y -= way[1] * along;
		z -= way[2] * along;
		double length = Math.sqrt(x * x + y * y + z * z);
		if (length < 0.2D){
			// dead ahead: any side will do
			x = FlightPhysics.left(caster.rotationYaw)[0];
			y = 0;
			z = FlightPhysics.left(caster.rotationYaw)[2];
			length = 1;
		}
		double push = 1.75D + 0.1D * length - Math.min(length, 1.75D);
		// never quite in line, or the tunnel would look like a machine made it
		piece.pushX = (float)(x / length * push + PhaseSparks.jitter(0.3D));
		piece.lift = (float)(y / length * push + PhaseSparks.jitter(0.3D));
		piece.pushZ = (float)(z / length * push + PhaseSparks.jitter(0.3D));
		piece.speed = FLIGHT_SPEED;
	}

	private Piece create(ChunkPosition at, Entity caster, boolean flying){
		Piece piece = new Piece();
		if (caster != null && flying){
			partRound(piece, at, caster);
		}else if (caster != null){
			// part the way sideways, like curtains, relative to where the caster is looking
			double rightX = -Math.cos(Math.toRadians(caster.rotationYaw)), rightZ = -Math.sin(Math.toRadians(caster.rotationYaw));
			double side = (at.chunkPosX + 0.5D - caster.posX) * rightX + (at.chunkPosZ + 0.5D - caster.posZ) * rightZ;
			int sign = side > 0.2D ? 1 : side < -0.2D ? -1 : ((at.chunkPosX + at.chunkPosZ) & 1) == 0 ? 1 : -1;
			double push = PhaseShapes.aside(side, sign) - side, along = random.nextDouble() * 0.5D - 0.25D;
			piece.pushX = (float)(rightX * push + rightZ * along);
			piece.pushZ = (float)(rightZ * push - rightX * along);
			piece.lift = 0.12F * (at.chunkPosY - MathHelper.floor_double(caster.boundingBox.minY)) + random.nextFloat() * 0.3F - 0.1F;
		}
		piece.spin = (0.6F + random.nextFloat()) * (random.nextBoolean() ? 1F : -1F);
		piece.bob = random.nextFloat() * 6.28F;
		if (caster != null){
			piece.tint = PhaseEffects.tint(caster.getEntityId(), flying);
			if (!flying) piece.wait = (int)(0.8D * Math.sqrt(caster.getDistanceSq(at.chunkPosX + 0.5D, at.chunkPosY + 0.5D, at.chunkPosZ + 0.5D)));
		}
		return piece;
	}

	@SubscribeEvent
	public void onRenderWorld(RenderWorldLastEvent event){
		Minecraft mc = Minecraft.getMinecraft();
		if (world == null || mc.theWorld != world) return;
		if (!pieces.isEmpty()) drawPieces(mc, event.partialTicks);
		drawBubbles(mc, event.partialTicks);
		if (AMCore.config.NoGFX()) return;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT);
		try {
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glDisable(GL11.GL_FOG);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			GL11.glShadeModel(GL11.GL_SMOOTH);
			GL11.glDepthMask(false);
			PhaseDraw.additive();
			if (!pieces.isEmpty() || !scars.isEmpty()) drawLight(mc, event.partialTicks);
			PhaseDraw.normal();
			PhaseEffects.draw(mc, event.partialTicks);
		} finally {
			GL11.glPopAttrib();
			GL11.glColor4f(1F, 1F, 1F, 1F);
		}
	}

	@SubscribeEvent
	public void onOverlay(RenderGameOverlayEvent.Pre event){
		if (event.type == RenderGameOverlayEvent.ElementType.ALL) PhaseScreen.draw(Minecraft.getMinecraft(), event.resolution, event.partialTicks);
	}

	@SubscribeEvent
	public void onZoom(FOVUpdateEvent event){
		event.newfov *= PhaseScreen.zoom();
	}

	private void drawBubbles(Minecraft mc, float partialTicks){
		for (Integer flying : PhaseSync.FLYING.keySet()){
			Entity caster = world.getEntityByID(flying);
			if (caster == null || caster.isDead || caster.isInvisible()) continue;
			// the local player: gone the moment they stop flying, and not drawn over the first person view
			if (caster == mc.thePlayer && (!mc.thePlayer.capabilities.isFlying || mc.gameSettings.thirdPersonView == 0)) continue;
			PhaseBubble.draw(caster, partialTicks);
		}
	}

	/** How far a block has gone on its way aside: it shoots out a little too far and settles; coming back it speeds up. */
	private static float gone(Piece piece, float partialTicks){
		float p = piece.previous + (piece.progress - piece.previous) * partialTicks;
		return piece.wanted ? (float)PhaseShapes.overshoot(p) : p * p * (3F - 2F * p);
	}

	/** To where a block floats now, with its size and turn. */
	private static void place(ChunkPosition at, Piece piece, float gone, double now){
		float scale = Math.max(0.05F, 1F - (1F - SMALL) * gone), settled = Math.min(1F, gone);
		GL11.glTranslated(at.chunkPosX + 0.5D + piece.pushX * gone - RenderManager.renderPosX,
				at.chunkPosY + 0.5D + piece.lift * gone + 0.06D * settled * Math.sin(now * 2.2D + piece.bob) - RenderManager.renderPosY,
				at.chunkPosZ + 0.5D + piece.pushZ * gone - RenderManager.renderPosZ);
		GL11.glRotatef(settled * piece.spin * (120F + (float)(now % 3600.0D) * 40F), piece.pushZ, 0.8F, -piece.pushX);
		GL11.glScalef(scale, scale, scale);
	}

	private void drawPieces(Minecraft mc, float partialTicks){
		mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_LIGHTING_BIT);
		mc.entityRenderer.enableLightmap(partialTicks);
		RenderHelper.enableStandardItemLighting();
		GL11.glEnable(GL12.GL_RESCALE_NORMAL);
		GL11.glColor4f(1F, 1F, 1F, 1F);
		double now = PhaseDraw.now();
		for (Map.Entry<ChunkPosition, Piece> entry : pieces.entrySet()){
			ChunkPosition at = entry.getKey();
			Piece piece = entry.getValue();
			if (piece.block == null || far(mc, at, DRAW_SQ)) continue;
			int light = world.getLightBrightnessForSkyBlocks(at.chunkPosX, at.chunkPosY, at.chunkPosZ, 0);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light % 65536, light / 65536);
			GL11.glPushMatrix();
			place(at, piece, gone(piece, partialTicks), now);
			renderBlocks.renderBlockAsItem(piece.block, piece.meta, 1F);
			GL11.glPopMatrix();
		}
		RenderHelper.disableStandardItemLighting();
		mc.entityRenderer.disableLightmap(partialTicks);
		GL11.glPopAttrib();
	}

	/** Everything that shines about the hole: the lines on its walls, its outline, and the edges of the blocks. */
	private void drawLight(Minecraft mc, float partialTicks){
		Tessellator t = Tessellator.instance;
		double now = PhaseDraw.now();
		boolean low = AMCore.config.LowGFX();
		if (!low){
			mc.getTextureManager().bindTexture(PhaseDraw.VEIL);
			t.startDrawingQuads();
			for (Map.Entry<ChunkPosition, Piece> entry : pieces.entrySet()){
				Piece piece = entry.getValue();
				if (piece.walls != null) for (int side : piece.walls) veil(t, entry.getKey(), side, piece.tint, open(piece, partialTicks), now);
			}
			t.draw();
		}
		mc.getTextureManager().bindTexture(PhaseDraw.GLOW);
		t.startDrawingQuads();
		for (Piece piece : pieces.values())
			if (piece.outline != null) for (PhaseShapes.Edge edge : piece.outline) outline(t, edge, piece.tint, open(piece, partialTicks), now);
		t.draw();
		mc.getTextureManager().bindTexture(PhaseDraw.FRAME);
		// a flight opens hundreds: only the near ones get their edges
		double reach = low ? 36.0D : pieces.size() > 120 ? 81.0D : LINES_SQ;
		for (Map.Entry<ChunkPosition, Piece> entry : pieces.entrySet()){
			Piece piece = entry.getValue();
			if (piece.block == null || far(mc, entry.getKey(), reach)) continue;
			float gone = gone(piece, partialTicks);
			// a faint warning, hot as it leaves or arrives, then only its edges
			double part = open(piece, partialTicks), heat = piece.wanted ? Math.min(1.0D, part * 8.0D) * (1.0D - part) : 1.0D - part;
			GL11.glPushMatrix();
			place(entry.getKey(), piece, gone, now);
			frame(t, 0.51D, piece.tint, 0.05D + 0.5D * heat, 0.45D + 0.5D * heat);
			GL11.glPopMatrix();
		}
		for (Scar scar : scars){
			double left = 1.0D - (now - scar.born) / SCAR_LIFE;
			if (left <= 0) continue;
			GL11.glPushMatrix();
			GL11.glTranslated(scar.at.chunkPosX + 0.5D - RenderManager.renderPosX, scar.at.chunkPosY + 0.5D - RenderManager.renderPosY,
					scar.at.chunkPosZ + 0.5D - RenderManager.renderPosZ);
			frame(t, 0.503D, scar.tint, 0.7D * left * left, left);
			GL11.glPopMatrix();
		}
	}

	private static float open(Piece piece, float partialTicks){
		return piece.previous + (piece.progress - piece.previous) * partialTicks;
	}

	/** The six faces of a block, as a frame of light. */
	private static void frame(Tessellator t, double r, float[] tint, double white, double alpha){
		t.startDrawingQuads();
		PhaseDraw.colour(t, tint, white, alpha);
		for (int side = 0; side < 6; side++) face(t, 0, 0, 0, side, r, r, 0, 0);
		t.draw();
	}

	/** One face of a cube around a point: half is half its width, out how far from the middle it is. */
	private static void face(Tessellator t, double x, double y, double z, int side, double half, double out, double u, double v){
		int[] d = PhaseShapes.SIDES[side];
		int axis = side / 2; // 0 y, 1 z, 2 x
		for (int corner = 0; corner < 4; corner++){
			int a = corner == 1 || corner == 2 ? 1 : -1, b = corner >= 2 ? 1 : -1;
			t.addVertexWithUV(x + d[0] * out + (axis == 2 ? 0 : a * half), y + d[1] * out + (axis == 0 ? 0 : b * half),
					z + d[2] * out + (axis == 1 ? 0 : axis == 2 ? a * half : b * half), u + (a + 1) / 2, v + (b + 1) / 2);
		}
	}

	/** Arcane lines on a wall of the passage. Waves of light run along them away from the viewer. */
	private void veil(Tessellator t, ChunkPosition at, int side, float[] tint, float open, double now){
		int[] d = PhaseShapes.SIDES[side];
		double x = at.chunkPosX + 0.5D, y = at.chunkPosY + 0.5D, z = at.chunkPosZ + 0.5D;
		int axis = side / 2;
		for (int corner = 0; corner < 4; corner++){
			int a = corner == 1 || corner == 2 ? 1 : -1, b = corner >= 2 ? 1 : -1;
			double px = x + d[0] * 0.494D + (axis == 2 ? 0 : a * 0.5D), py = y + d[1] * 0.494D + (axis == 0 ? 0 : b * 0.5D),
					pz = z + d[2] * 0.494D + (axis == 1 ? 0 : axis == 2 ? a * 0.5D : b * 0.5D);
			double rx = px - RenderManager.renderPosX, ry = py - RenderManager.renderPosY, rz = pz - RenderManager.renderPosZ, away = Math.sqrt(rx * rx + ry * ry + rz * rz);
			double wave = Math.pow(0.5D + 0.5D * Math.sin(away * 2.2D - now * 6.0D), 3.0D);
			PhaseDraw.colour(t, tint, 0.15D + 0.6D * wave, open * (0.30D + 0.65D * wave) * PhaseShapes.clamp(1.4D - away / 12.0D));
			double u = axis == 2 ? pz : px, v = axis == 0 ? pz : py;
			t.addVertexWithUV(rx, ry, rz, u / 2.5D, v / 2.5D);
		}
	}

	/** One line of the outline: a wide glow, a gold one and a white core, redrawn by hand twelve times a second. */
	private static void outline(Tessellator t, PhaseShapes.Edge e, float[] tint, float open, double now){
		if (open <= 0.02F) return;
		int drawing = (int)(now * 12.0D % 100000.0D);
		double[] before = null;
		for (int i = 0; i <= 3; i++){
			double f = i / 3.0D;
			double x = e.ax + (e.bx - e.ax) * f, y = e.ay + (e.by - e.ay) * f, z = e.az + (e.bz - e.az) * f;
			// by place, so that two lines that meet still meet
			int hash = (int)(x * 31.0D) * 73856093 ^ (int)(y * 31.0D) * 19349663 ^ (int)(z * 31.0D) * 83492791 ^ drawing * 1299709;
			double shake = ((hash >> 7 & 255) / 255.0D - 0.5D) * 0.09D, lick = (hash >> 17 & 255) / 255.0D;
			double out = 0.03D + 0.05D * lick;
			double[] p = {x + e.outX * out + (e.outX == 0 ? shake : 0) - RenderManager.renderPosX, y + e.outY * out + (e.outY == 0 ? shake : 0) - RenderManager.renderPosY,
					z + e.outZ * out + (e.outZ == 0 ? shake : 0) - RenderManager.renderPosZ};
			if (before != null){
				PhaseDraw.colour(t, tint, 0.0D, 0.80D * open);
				PhaseDraw.line(t, before[0], before[1], before[2], p[0], p[1], p[2], 0.26D * open);
				PhaseDraw.colour(t, PhaseDraw.GOLD, 0.0D, 0.55D * open);
				PhaseDraw.line(t, before[0], before[1], before[2], p[0], p[1], p[2], 0.10D * open);
				PhaseDraw.colour(t, tint, 0.9D, open);
				PhaseDraw.line(t, before[0], before[1], before[2], p[0], p[1], p[2], (0.035D + 0.03D * lick) * open);
			}
			before = p;
		}
	}
}

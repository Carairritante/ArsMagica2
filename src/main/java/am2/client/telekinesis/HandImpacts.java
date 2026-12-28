package am2.client.telekinesis;

import am2.AMCore;
import am2.network.AMDataReader;
import am2.spell.flight.FlightClient;
import am2.spell.flight.GroundSkim;
import am2.spell.telekinesis.Impacts;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Random;

/**
 * What surrounds a throw of the Arcane Hand on the client (TK_FX): a trail behind what flies, and where it
 * hits, dust and chips of that ground, a shock ring, a flash, sparks and a shake of the camera nearby. A
 * grab gets a ring closing on the thing.
 */
final class HandImpacts {
	private static final double BURST_SECONDS = 0.55D;
	private static final int TRAIL_POINTS = 14, TRAIL_TICKS = 60;

	private static final net.minecraft.util.ResourceLocation SEAL = new net.minecraft.util.ResourceLocation("arsmagica2", "textures/misc/vfx/asas/sigilo.png");

	private static final class Trail {
		int entity, colour, ticks;
		boolean over;
		final LinkedList<double[]> points = new LinkedList<double[]>();
	}

	private static final class Burst {
		double x, y, z, strength, born;
		int colour;
		/** A grab: the ring closes in instead of spreading. */
		boolean closing;
		/** A landing or a crush of the Colossus Hand: longer, wider, with its seal on the ground. */
		boolean great, seal;
		double seconds = BURST_SECONDS;
		/** Which way the surface hit faces: the ring spreads across it. */
		double[] face = {0, 1, 0};
		/** Sparks flying out: direction and speed. */
		double[][] sparks;
	}

	private static final List<Trail> TRAILS = new ArrayList<Trail>();
	private static final List<Burst> BURSTS = new ArrayList<Burst>();
	private static final List<double[]> CAGES = new ArrayList<double[]>();
	/** How long one drawing of the prison lasts: the server sends it again a little before. */
	private static final double CAGE_SECONDS = 0.8D;
	private static final GroundSkim.State DUST = new GroundSkim.State();
	private static final Random RANDOM = new Random();

	private HandImpacts(){}

	/** TK_FX packet. */
	static void onPacket(AMDataReader data){
		byte kind = data.getByte();
		double x = data.getFloat(), y = data.getFloat(), z = data.getFloat(), strength = data.getFloat();
		int entity = data.getInt(), colour = data.getInt(), blockId = data.getInt(), meta = data.getInt();
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.theWorld == null || mc.thePlayer == null || AMCore.config.NoGFX()) return;
		if (kind == Impacts.THROW){
			end(entity);
			Trail trail = new Trail();
			trail.entity = entity;
			trail.colour = colour;
			TRAILS.add(trail);
			return;
		}
		if (kind == Impacts.DISMEMBER){
			HandGibs.request(entity, colour);
			return;
		}
		if (kind == Impacts.CAGE){
			// x, y, z, radius, colour, born
			CAGES.add(new double[]{x, y, z, Math.max(0.6D, strength), colour, HandAura.now()});
			return;
		}
		Burst burst = new Burst();
		burst.x = x;
		burst.y = y;
		burst.z = z;
		burst.colour = colour;
		burst.born = HandAura.now();
		burst.closing = kind == Impacts.GRAB;
		burst.strength = Math.max(0.2D, Math.min(2.6D, strength));
		burst.great = kind == Impacts.SLAM || kind == Impacts.LAND || kind == Impacts.CRUSH;
		if (burst.great){
			burst.seal = kind == Impacts.SLAM;
			burst.seconds = kind == Impacts.CRUSH ? 0.45D : 0.95D;
			burst.strength = Math.max(1.2D, Math.min(6.0D, (kind == Impacts.CRUSH ? 0.6D : 1.6D) + strength * 0.9D));
		}
		int sparks = burst.closing ? 10 : (int)(8 + 10 * Math.min(3.0D, burst.strength));
		if (AMCore.config.LowGFX()) sparks /= 2;
		burst.sparks = new double[sparks][];
		for (int i = 0; i < sparks; i++){
			double angle = RANDOM.nextDouble() * Math.PI * 2, up = RANDOM.nextDouble() * (burst.closing ? 1.6D : 1.1D) - (burst.closing ? 0.8D : 0.1D);
			double speed = 0.6D + RANDOM.nextDouble() * 0.8D, flat = Math.cos(Math.min(1.4D, Math.abs(up)));
			burst.sparks[i] = new double[]{Math.cos(angle) * flat * speed, Math.sin(up) * speed, Math.sin(angle) * flat * speed};
		}
		if (!burst.closing && !burst.great) burst.face = face(entity);
		BURSTS.add(burst);
		if (burst.closing) return;
		end(entity);
		Block block = Block.getBlockById(blockId);
		if (burst.great && kind != Impacts.CRUSH){
			// struck this hard, a meadow throws up its earth
			if (block == Blocks.grass) block = Blocks.dirt;
			quake(mc, burst, block, meta);
		}
		if (block != null && block != Blocks.air)
			GroundSkim.burst(mc.theWorld, DUST, x, y, z, block, meta, Math.min(1.0D, burst.strength / 1.8D), HandAura.now());
		double distance = mc.thePlayer.getDistance(x, y, z);
		if (distance < 12.0D) FlightClient.shake(Math.min(0.6D, 0.30D * burst.strength) * (1.0D - distance / 12.0D));
	}

	/** Dust thrown up in a ring round a great landing, and a shake felt from further away. */
	private static void quake(Minecraft mc, Burst burst, Block block, int meta){
		double distance = mc.thePlayer.getDistance(burst.x, burst.y, burst.z);
		if (distance < 40.0D) FlightClient.shake(Math.min(1.1D, 0.35D + 0.15D * burst.strength) * (1.0D - distance / 40.0D));
		if (block == null || block == Blocks.air) return;
		int round = AMCore.config.LowGFX() ? 3 : 7;
		for (int i = 0; i < round; i++){
			double a = i * Math.PI * 2 / round, far = 0.7D + 0.7D * burst.strength;
			GroundSkim.burst(mc.theWorld, DUST, burst.x + Math.cos(a) * far, burst.y + 0.1D, burst.z + Math.sin(a) * far, block, meta, 0.8D, HandAura.now());
		}
	}

	/** Flying flat it hit something upright, so the ring stands facing it; falling, it lies on the ground. */
	private static double[] face(int entity){
		for (Trail trail : TRAILS){
			if (trail.entity != entity || trail.points.size() < 2) continue;
			double[] from = trail.points.getFirst(), to = trail.points.getLast();
			double dx = to[0] - from[0], dy = to[1] - from[1], dz = to[2] - from[2], flat = Math.sqrt(dx * dx + dz * dz);
			if (flat > 0.3D && Math.abs(dy) < flat * 0.8D) return new double[]{-dx / flat, 0, -dz / flat};
		}
		return new double[]{0, 1, 0};
	}

	private static void end(int entity){
		for (Trail trail : TRAILS)
			if (trail.entity == entity) trail.over = true;
	}

	static void tick(Minecraft mc){
		double now = HandAura.now();
		for (Iterator<Burst> it = BURSTS.iterator(); it.hasNext(); ){
			Burst burst = it.next();
			if (now - burst.born > burst.seconds) it.remove();
		}
		for (Iterator<double[]> it = CAGES.iterator(); it.hasNext(); )
			if (now - it.next()[5] > CAGE_SECONDS) it.remove();
		for (Iterator<Trail> it = TRAILS.iterator(); it.hasNext(); ){
			Trail trail = it.next();
			Entity body = mc.theWorld.getEntityByID(trail.entity);
			trail.ticks++;
			if (!trail.over && body != null && !body.isDead && trail.ticks < TRAIL_TICKS){
				double[] centre = {(body.boundingBox.minX + body.boundingBox.maxX) / 2, (body.boundingBox.minY + body.boundingBox.maxY) / 2,
						(body.boundingBox.minZ + body.boundingBox.maxZ) / 2, Math.max(body.width, body.height)};
				// your own body: the trail stays at the feet, out of your eyes
				if (body == mc.thePlayer) centre[1] = body.boundingBox.minY + 0.2D;
				double[] last = trail.points.isEmpty() ? null : trail.points.getLast();
				double moved = last == null ? 1 : Math.abs(centre[0] - last[0]) + Math.abs(centre[1] - last[1]) + Math.abs(centre[2] - last[2]);
				if (moved < 0.12D && trail.ticks > 5) trail.over = true;
				else trail.points.add(centre);
			}else{
				trail.over = true;
			}
			// the tail catches up with what flies
			if (trail.points.size() > TRAIL_POINTS || trail.over && !trail.points.isEmpty()) trail.points.removeFirst();
			if (trail.over && trail.points.isEmpty()) it.remove();
		}
	}

	static void draw(Minecraft mc){
		double now = HandAura.now();
		if (!DUST.empty(now)) GroundSkim.draw(mc, DUST, now);
		if (TRAILS.isEmpty() && BURSTS.isEmpty() && CAGES.isEmpty()) return;
		float prevX = OpenGlHelper.lastBrightnessX, prevY = OpenGlHelper.lastBrightnessY;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
		try {
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
			GL11.glDepthMask(false);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			// first in solid colour, so it shows against a bright sky; then the light on top
			for (boolean light : new boolean[]{false, true}){
				GL11.glBlendFunc(GL11.GL_SRC_ALPHA, light ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA);
				for (Trail trail : TRAILS) trail(mc, trail, now, light);
				for (Burst burst : BURSTS) burst(mc, burst, now, light);
				for (double[] cage : CAGES) cage(mc, cage, now, light);
			}
		} finally {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevX, prevY);
			GL11.glDepthMask(true);
			GL11.glPopAttrib();
			GL11.glColor4f(1, 1, 1, 1);
		}
	}

	private static void trail(Minecraft mc, Trail trail, double now, boolean light){
		if (trail.points.size() < 2) return;
		float r = ((trail.colour >> 16) & 255) / 255F, g = ((trail.colour >> 8) & 255) / 255F, b = (trail.colour & 255) / 255F;
		// newest first: the ribbon thins towards its end
		double[][] path = new double[trail.points.size()][];
		int i = path.length;
		for (double[] point : trail.points) path[--i] = point;
		double size = Math.max(0.35D, path[0][3]);
		Tessellator tess = Tessellator.instance;
		// a comet's tail: soft lights close together along the way flown, smaller and fainter towards its end
		mc.renderEngine.bindTexture(HandAura.GLOW);
		tess.startDrawingQuads();
		for (int k = 0; k + 1 < path.length; k++){
			double[] a = path[k], c = path[k + 1];
			double length = Math.sqrt((c[0] - a[0]) * (c[0] - a[0]) + (c[1] - a[1]) * (c[1] - a[1]) + (c[2] - a[2]) * (c[2] - a[2]));
			int pieces = Math.max(1, Math.min(12, (int)Math.ceil(length / (size * 0.22D))));
			for (int n = 0; n < pieces; n++){
				double along = (k + n / (double)pieces) / (path.length - 1), fade = 1.0D - along, m = n / (double)pieces;
				double[] p = {a[0] + (c[0] - a[0]) * m, a[1] + (c[1] - a[1]) * m, a[2] + (c[2] - a[2]) * m};
				if (light) HandAura.billboard(tess, p, size * (0.08D + 0.22D * fade), r * 0.4F + 0.6F, g * 0.4F + 0.6F, b * 0.4F + 0.6F, 0.55D * fade);
				else HandAura.billboard(tess, p, size * (0.20D + 0.55D * fade), r, g, b, 0.42D * fade);
			}
		}
		tess.draw();
		if (!light) return;
		mc.renderEngine.bindTexture(HandAura.STAR);
		tess.startDrawingQuads();
		for (int k = 1; k < path.length; k++){
			double fade = 1.0D - k / (double)path.length, turn = now * 9.0D + k * 2.4D;
			double[] p = {path[k][0] + Math.cos(turn) * size * 0.5D, path[k][1] + Math.sin(turn * 1.3D) * size * 0.4D,
					path[k][2] + Math.sin(turn) * size * 0.5D};
			HandAura.billboard(tess, p, 0.09D * fade + 0.03D, r * 0.5F + 0.5F, g * 0.5F + 0.5F, b * 0.5F + 0.5F, 0.85D * fade);
		}
		tess.draw();
	}

	private static void burst(Minecraft mc, Burst burst, double now, boolean light){
		double life = (now - burst.born) / burst.seconds;
		if (life < 0 || life >= 1) return;
		float r = ((burst.colour >> 16) & 255) / 255F, g = ((burst.colour >> 8) & 255) / 255F, b = (burst.colour & 255) / 255F;
		double eased = 1.0D - (1.0D - life) * (1.0D - life), fade = 1.0D - life;
		double radius = burst.closing ? 1.5D * (1.0D - eased) + 0.25D : 0.3D + 2.2D * burst.strength * eased;
		double[] n = burst.face;
		boolean flat = n[1] > 0.5D;
		// an upright ring sits a little before the wall, at the height of what hit
		double[] centre = {burst.x + (flat ? 0 : n[0] * 0.45D), burst.y + (flat ? 0.08D : 0.4D), burst.z + (flat ? 0 : n[2] * 0.45D)};
		Tessellator tess = Tessellator.instance;
		mc.renderEngine.bindTexture(HandAura.STRAND);
		tess.startDrawingQuads();
		double[][] ring = new double[33][];
		for (int k = 0; k < ring.length; k++){
			double angle = k * Math.PI * 2 / (ring.length - 1);
			double c = Math.cos(angle) * radius, s = Math.sin(angle) * radius;
			ring[k] = flat ? new double[]{centre[0] + c, centre[1], centre[2] + s}
					: new double[]{centre[0] - n[2] * c, centre[1] + s, centre[2] + n[0] * c};
		}
		double thick = (burst.closing ? 0.16D : 0.45D * burst.strength) * (0.35D + 0.65D * fade);
		double strong = burst.closing ? 0.7D * life + 0.2D : 0.95D * fade;
		if (light) HandAura.ribbon(tess, ring, thick * 0.4D, r * 0.4F + 0.6F, g * 0.4F + 0.6F, b * 0.4F + 0.6F, strong, now, false);
		else HandAura.ribbon(tess, ring, thick, r, g, b, strong * 0.8D, now, false);
		tess.draw();
		if (burst.great) wave(mc, tess, burst, centre, eased, fade, r, g, b, light, now);
		if (!burst.closing){
			mc.renderEngine.bindTexture(HandAura.GLOW);
			tess.startDrawingQuads();
			double flash = Math.max(0, 1.0D - life * 2.6D);
			if (light) HandAura.billboard(tess, centre, 1.1D * burst.strength * (0.4D + eased), r * 0.4F + 0.6F, g * 0.4F + 0.6F, b * 0.4F + 0.6F, 0.95D * flash);
			else HandAura.billboard(tess, centre, 1.5D * burst.strength * (0.4D + eased), r, g, b, 0.65D * flash);
			tess.draw();
		}
		mc.renderEngine.bindTexture(HandAura.STAR);
		tess.startDrawingQuads();
		for (double[] spark : burst.sparks){
			double reach = burst.closing ? 1.6D * (1.0D - eased) : 1.7D * burst.strength * eased;
			double[] p = {centre[0] + spark[0] * reach, centre[1] + 0.1D + spark[1] * reach - (burst.closing ? 0 : 1.2D * life * life),
					centre[2] + spark[2] * reach};
			double shine = burst.closing ? 0.9D * Math.sin(Math.PI * life) : 0.95D * fade;
			if (light) HandAura.billboard(tess, p, 0.17D * (0.4D + 0.6D * fade), r * 0.4F + 0.6F, g * 0.4F + 0.6F, b * 0.4F + 0.6F, shine);
			else HandAura.billboard(tess, p, 0.20D * (0.4D + 0.6D * fade), r, g, b, shine * 0.8D);
		}
		tess.draw();
	}

	/** A great landing: rings one after another, spikes of light standing up from the ground and the seal burning on it. */
	private static void wave(Minecraft mc, Tessellator tess, Burst burst, double[] centre, double eased, double fade, float r, float g, float b, boolean light, double now){
		if (!burst.seal && burst.seconds < 0.5D) return;
		mc.renderEngine.bindTexture(HandAura.STRAND);
		tess.startDrawingQuads();
		float white = light ? 0.6F : 0.0F;
		for (int n = 1; n <= 2; n++){
			double radius = 2.2D * burst.strength * Math.max(0, eased - 0.16D * n) * 1.15D;
			double[][] ring = new double[41][];
			for (int k = 0; k < ring.length; k++){
				double a = k * Math.PI * 2 / (ring.length - 1);
				ring[k] = new double[]{centre[0] + Math.cos(a) * radius, centre[1] + 0.12D * n, centre[2] + Math.sin(a) * radius};
			}
			HandAura.ribbon(tess, ring, 0.35D * burst.strength * fade, r * (1 - white) + white, g * (1 - white) + white, b * (1 - white) + white, 0.8D * fade, now, false);
		}
		for (int k = 0; k < 18; k++){
			double a = k * 2.399963D, far = burst.strength * (0.5D + 0.09D * k) * (0.5D + 0.5D * eased), high = burst.strength * (1.9D - 0.07D * k) * Math.sin(Math.PI * Math.min(1, eased * 0.55D + 0.35D)) * fade;
			double[] foot = {centre[0] + Math.cos(a) * far, centre[1], centre[2] + Math.sin(a) * far}, tip = {foot[0] + Math.cos(a) * high * 0.45D, foot[1] + high, foot[2] + Math.sin(a) * high * 0.45D};
			HandAura.blade(tess, new double[][]{foot, {(foot[0] + tip[0]) / 2, (foot[1] + tip[1]) / 2, (foot[2] + tip[2]) / 2}, tip}, 0.42D * burst.strength * fade, r * (1 - white) + white, g * (1 - white) + white * 0.9F, b * (1 - white) + white * 0.8F, 0.95D * fade);
		}
		tess.draw();
		if (!burst.seal || !light) return;
		mc.renderEngine.bindTexture(SEAL);
		tess.startDrawingQuads();
		double half = 1.5D * burst.strength * (0.55D + 0.45D * eased), turn = now * 0.6D, c = Math.cos(turn) * half, s = Math.sin(turn) * half;
		tess.setColorRGBA_F(1.0F, 0.80F, 0.34F, (float)Math.min(1, fade * 1.4D));
		double[][] corner = {{-c + s, -s - c, 0, 0}, {-c - s, -s + c, 0, 1}, {c - s, s + c, 1, 1}, {c + s, s - c, 1, 0}};
		for (double[] k : corner)
			tess.addVertexWithUV(centre[0] + k[0] - RenderManager.renderPosX, centre[1] + 0.1D - RenderManager.renderPosY, centre[2] + k[1] - RenderManager.renderPosZ, k[2], k[3]);
		tess.draw();
	}

	/** The prison: rings turning round the point and five fingers closing over it. */
	private static void cage(Minecraft mc, double[] cage, double now, boolean light){
		double life = (now - cage[5]) / CAGE_SECONDS;
		if (life < 0 || life >= 1) return;
		int colour = (int)cage[4];
		float r = ((colour >> 16) & 255) / 255F, g = ((colour >> 8) & 255) / 255F, b = (colour & 255) / 255F;
		if (light){
			r = r * 0.4F + 0.6F;
			g = g * 0.4F + 0.6F;
			b = b * 0.4F + 0.6F;
		}
		double show = Math.min(1.0D, life * 5.0D) * Math.min(1.0D, (1.0D - life) * 4.0D);
		double reach = cage[3] * (1.0D - 0.12D * life);
		double thick = light ? 0.05D : 0.12D;
		double strong = (light ? 0.85D : 0.6D) * show;
		Tessellator tess = Tessellator.instance;
		mc.renderEngine.bindTexture(HandAura.STRAND);
		tess.startDrawingQuads();
		for (int k = 0; k < 3; k++){
			double height = cage[1] - 0.5D + 0.75D * k, radius = reach * (k == 1 ? 1.0D : 0.8D);
			double spin = now * (k % 2 == 0 ? 1.4D : -1.1D);
			double[][] path = new double[25][];
			for (int i = 0; i < path.length; i++){
				double angle = spin + i * Math.PI * 2 / (path.length - 1);
				path[i] = new double[]{cage[0] + Math.cos(angle) * radius, height, cage[2] + Math.sin(angle) * radius};
			}
			HandAura.ribbon(tess, path, thick, r, g, b, strong, now + k, false);
		}
		for (int f = 0; f < 5; f++){
			double base = f * Math.PI * 2 / 5 + now * 0.7D;
			double[][] path = new double[13][];
			for (int i = 0; i < path.length; i++){
				double t = i / 12.0D;
				double radius = reach * Math.sin(Math.PI * (0.1D + 0.8D * t));
				double angle = base + t * 1.3D;
				path[i] = new double[]{cage[0] + Math.cos(angle) * radius, cage[1] - 0.9D + 2.1D * t, cage[2] + Math.sin(angle) * radius};
			}
			HandAura.ribbon(tess, path, thick * 0.8D, r, g, b, strong * 0.9D, now + f * 0.3D, false);
		}
		tess.draw();
	}

	static void clear(){
		CAGES.clear();
		TRAILS.clear();
		BURSTS.clear();
		DUST.clear();
	}
}

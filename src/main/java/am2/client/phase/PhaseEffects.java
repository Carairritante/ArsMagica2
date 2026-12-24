package am2.client.phase;

import am2.AMCore;
import am2.spell.flight.FlightClient;
import am2.spell.flight.WingClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * What everyone sees around whoever has the passage on: the seal that opens under them, the seal that follows their
 * feet, the rings where they go through a surface, the images of light they leave behind, and the seal that closes.
 * It is only a picture: nothing of it exists in the world.
 */
final class PhaseEffects {
	private static final double SEAL_LIFE = 0.95D, CLOSE_LIFE = 0.60D, RING_LIFE = 0.55D, GHOST_LIFE = 0.50D;
	private static final int MAX_RINGS = 24, MAX_GHOSTS = 36;
	/** Ticks between two crossings by the same caster, so that a ragged wall does not repeat it. */
	private static final int CROSS_REST = 6;

	private static final class Caster {
		boolean inside;
		int rest, ticks;
		float seal, sealBefore;
		double ghostX, ghostY, ghostZ;
	}

	private static final class Seal {
		double x, y, z, born;
		boolean closing;
		float[] tint;
	}

	private static final class Ring {
		double x, y, z, born, size;
		double[] a, b;
		float[] tint;
	}

	private static final class Ghost {
		EntityLivingBase entity;
		double x, y, z, born;
		float yaw, head, pitch, swing, amount, height;
		float[] tint;
	}

	private static final Map<Integer, Caster> CASTERS = new HashMap<Integer, Caster>();
	private static final List<Seal> SEALS = new ArrayList<Seal>();
	private static final List<Ring> RINGS = new ArrayList<Ring>();
	private static final List<Ghost> GHOSTS = new ArrayList<Ghost>();
	private static ModelBiped body;

	private PhaseEffects(){}

	static void clear(){
		CASTERS.clear();
		SEALS.clear();
		RINGS.clear();
		GHOSTS.clear();
		PhaseSparks.clear();
		PhaseScreen.clear();
	}

	static float[] tint(int entity, boolean flying){
		return flying ? PhaseBubble.colour(WingClient.kindOf(entity)) : PhaseDraw.VIOLET;
	}

	/** Someone else who cannot be seen gives nothing away. */
	private static boolean hidden(Entity caster){
		return caster != Minecraft.getMinecraft().thePlayer && caster.isInvisible();
	}

	private static void sound(Entity at, String name, float volume, float pitch){
		at.worldObj.playSound(at.posX, at.boundingBox.minY + 0.9D, at.posZ, "arsmagica2:portal." + name, volume, pitch, false);
	}

	// ---------------------------------------------------------------- what happens

	/** The passage was turned on just now. */
	static void opened(Minecraft mc, Entity caster, boolean flying){
		if (hidden(caster)) return;
		float[] tint = tint(caster.getEntityId(), flying);
		double y = caster.boundingBox.minY;
		seal(caster, false, tint);
		sound(caster, "open", 0.8F, 1.35F);
		for (int i = PhaseSparks.many(46); i > 0; i--){
			double a = Math.PI * 2 * i / 46.0D, c = Math.cos(a), s = Math.sin(a);
			PhaseSparks.add(PhaseSparks.FLECK, caster.posX + c * 1.5D, y + 0.1D, caster.posZ + s * 1.5D, c * 1.2D + PhaseSparks.jitter(0.5D), 1.6D + PhaseSparks.jitter(1.4D), s * 1.2D + PhaseSparks.jitter(0.5D),
					0.9D, 0.055D, i % 3 == 0 ? PhaseDraw.GOLD : tint);
			if (i % 2 == 0) PhaseSparks.add(PhaseSparks.STREAK, caster.posX + c * 0.6D, y + 0.15D, caster.posZ + s * 0.6D, c * 9.0D, 0.6D, s * 9.0D, 0.4D, 0.03D, tint);
		}
		if (caster == mc.thePlayer){
			PhaseScreen.hit(PhaseScreen.OPEN, tint);
			FlightClient.shake(0.25D);
		}
	}

	/** The passage was turned off, or the mana ran out. */
	static void closed(Minecraft mc, Entity caster, boolean flying){
		if (hidden(caster)) return;
		float[] tint = tint(caster.getEntityId(), flying);
		seal(caster, true, tint);
		sound(caster, "close", 0.7F, 1.3F);
		for (int i = PhaseSparks.many(30); i > 0; i--)
			PhaseSparks.inward(caster.posX, caster.boundingBox.minY + 0.9D, caster.posZ, 2.4D, 0.4D, 0.03D, i % 3 == 0 ? PhaseDraw.GOLD : tint);
		if (caster == mc.thePlayer) PhaseScreen.hit(PhaseScreen.CLOSE, tint);
	}

	/** Through a surface, into the wall or out of it. */
	private static void crossed(Minecraft mc, Entity caster, float[] tint, boolean in){
		if (hidden(caster)) return;
		double mx = caster.posX - caster.lastTickPosX, my = caster.posY - caster.lastTickPosY, mz = caster.posZ - caster.lastTickPosZ;
		double ax = Math.abs(mx), ay = Math.abs(my), az = Math.abs(mz);
		// the surface faces the way the caster mostly moves
		double[] way = ay > ax && ay > az ? new double[]{0, Math.signum(my), 0} : ax > az ? new double[]{Math.signum(mx), 0, 0} : new double[]{0, 0, mz < 0 ? -1 : 1};
		double[] a = PhaseShapes.unit(PhaseShapes.cross(way, way[1] == 0 ? new double[]{0, 1, 0} : new double[]{1, 0, 0})), b = PhaseShapes.cross(way, a);
		double x = caster.posX, y = caster.boundingBox.minY + 0.9D, z = caster.posZ, now = PhaseDraw.now();
		for (int i = 0; i < 3 && RINGS.size() < MAX_RINGS; i++){
			Ring ring = new Ring();
			ring.x = x + way[0] * 0.1D * i;
			ring.y = y + way[1] * 0.1D * i;
			ring.z = z + way[2] * 0.1D * i;
			ring.a = a;
			ring.b = b;
			ring.size = 2.9D - 0.5D * i;
			ring.born = now + 0.07D * i;
			ring.tint = i == 1 ? PhaseDraw.GOLD : tint;
			RINGS.add(ring);
		}
		double back = in ? -1.0D : 1.0D;
		for (int i = PhaseSparks.many(34); i > 0; i--){
			double angle = PhaseSparks.jitter(Math.PI), c = Math.cos(angle), s = Math.sin(angle), speed = 3.0D + PhaseSparks.jitter(2.0D), push = back * (1.5D + PhaseSparks.jitter(1.2D));
			double vx = (a[0] * c + b[0] * s) * speed + way[0] * push, vy = (a[1] * c + b[1] * s) * speed + way[1] * push, vz = (a[2] * c + b[2] * s) * speed + way[2] * push;
			PhaseSparks.add(i % 2 == 0 ? PhaseSparks.STREAK : PhaseSparks.FLECK, x + (a[0] * c + b[0] * s) * 0.5D, y + (a[1] * c + b[1] * s) * 0.5D, z + (a[2] * c + b[2] * s) * 0.5D,
					vx, vy, vz, 0.5D, i % 2 == 0 ? 0.035D : 0.05D, i % 4 == 0 ? PhaseDraw.GOLD : tint);
		}
		sound(caster, "cross", 0.55F, in ? 1.15F : 1.45F);
		if (caster == mc.thePlayer) PhaseScreen.hit(PhaseScreen.CROSS, tint);
	}

	private static void seal(Entity caster, boolean closing, float[] tint){
		if (SEALS.size() >= 12) return;
		Seal seal = new Seal();
		seal.x = caster.posX;
		seal.y = caster.boundingBox.minY + 0.03D;
		seal.z = caster.posZ;
		seal.closing = closing;
		seal.tint = tint;
		seal.born = PhaseDraw.now();
		SEALS.add(seal);
	}

	// ---------------------------------------------------------------- every tick

	/** @param inWall whether the middle of the body is where a block was */
	static void tickCaster(Minecraft mc, Entity caster, boolean flying, boolean inWall){
		Caster state = CASTERS.get(caster.getEntityId());
		if (state == null){
			CASTERS.put(caster.getEntityId(), state = new Caster());
			state.inside = inWall;
		}
		float[] tint = tint(caster.getEntityId(), flying);
		state.ticks++;
		if (state.rest > 0) state.rest--;
		if (inWall != state.inside && state.rest == 0){
			state.inside = inWall;
			state.rest = CROSS_REST;
			crossed(mc, caster, tint, inWall);
		}
		state.sealBefore = state.seal;
		state.seal = (float)PhaseShapes.clamp(state.seal + (caster.onGround && !flying && !hidden(caster) ? 0.1F : -0.2F));
		// in flight there are the wings and the bubble, and the body does not stand upright
		if (!flying) ghost(mc, caster, state, tint);
	}

	private static void ghost(Minecraft mc, Entity caster, Caster state, float[] tint){
		if (!(caster instanceof EntityLivingBase) || state.ticks % 2 != 0 || AMCore.config.LowGFX() || hidden(caster) || GHOSTS.size() >= MAX_GHOSTS) return;
		if (caster == mc.thePlayer && mc.gameSettings.thirdPersonView == 0) return;
		double dx = caster.posX - state.ghostX, dy = caster.posY - state.ghostY, dz = caster.posZ - state.ghostZ;
		if (dx * dx + dy * dy + dz * dz < 0.09D) return;
		state.ghostX = caster.posX;
		state.ghostY = caster.posY;
		state.ghostZ = caster.posZ;
		EntityLivingBase living = (EntityLivingBase)caster;
		Ghost ghost = new Ghost();
		ghost.entity = living;
		ghost.x = caster.posX;
		ghost.y = caster.boundingBox.minY;
		ghost.z = caster.posZ;
		ghost.yaw = living.renderYawOffset;
		ghost.head = MathHelper.wrapAngleTo180_float(living.rotationYawHead - living.renderYawOffset);
		ghost.pitch = living.rotationPitch;
		ghost.swing = living.limbSwing;
		ghost.amount = Math.min(1.0F, living.limbSwingAmount);
		ghost.height = caster.height / 1.8F;
		ghost.tint = tint;
		ghost.born = PhaseDraw.now();
		GHOSTS.add(ghost);
	}

	static void forget(int entity){
		CASTERS.remove(entity);
	}

	static void tick(){
		double now = PhaseDraw.now();
		for (Iterator<Seal> it = SEALS.iterator(); it.hasNext(); ){
			Seal seal = it.next();
			if (now - seal.born > (seal.closing ? CLOSE_LIFE : SEAL_LIFE)) it.remove();
		}
		for (Iterator<Ring> it = RINGS.iterator(); it.hasNext(); ) if (now - it.next().born > RING_LIFE) it.remove();
		for (Iterator<Ghost> it = GHOSTS.iterator(); it.hasNext(); ) if (now - it.next().born > GHOST_LIFE) it.remove();
		PhaseSparks.tick();
	}

	// ---------------------------------------------------------------- drawing

	/** With blending on, and lighting, culling and depth writing off. Leaves textures on and normal blending. */
	static void draw(Minecraft mc, float partial){
		double camX = RenderManager.renderPosX, camY = RenderManager.renderPosY, camZ = RenderManager.renderPosZ, now = PhaseDraw.now();
		Tessellator t = Tessellator.instance;
		if (!GHOSTS.isEmpty()) ghosts(now, camX, camY, camZ);
		PhaseDraw.additive();
		for (Map.Entry<Integer, Caster> entry : CASTERS.entrySet()){
			Entity caster = mc.theWorld.getEntityByID(entry.getKey());
			Caster state = entry.getValue();
			double shown = state.sealBefore + (state.seal - state.sealBefore) * partial;
			if (caster == null || shown <= 0.01D) continue;
			double x = caster.lastTickPosX + (caster.posX - caster.lastTickPosX) * partial - camX, z = caster.lastTickPosZ + (caster.posZ - caster.lastTickPosZ) * partial - camZ;
			double y = caster.lastTickPosY + (caster.posY - caster.lastTickPosY) * partial - caster.yOffset + 0.025D - camY;
			double beat = 0.85D + 0.15D * Math.sin(now * 4.0D);
			twoSeals(mc, t, x, y, z, 1.05D * shown, now * 1.1D, PhaseDraw.VIOLET, (caster == mc.thePlayer && mc.gameSettings.thirdPersonView == 0 ? 0.45D : 0.75D) * shown * beat);
		}
		for (Seal seal : SEALS) seal(mc, t, seal, now - seal.born, seal.x - camX, seal.y - camY, seal.z - camZ);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		for (Ring ring : RINGS){
			double age = (now - ring.born) / RING_LIFE;
			if (age <= 0 || age >= 1) continue;
			double radius = 0.35D + ring.size * PhaseShapes.easeOut(age), left = 1.0D - age;
			PhaseDraw.ring(t, ring.x - camX, ring.y - camY, ring.z - camZ, ring.a, ring.b, radius, 0.30D * left + 0.04D, ring.tint, 0.25D * left, 0.95D * left);
			PhaseDraw.ring(t, ring.x - camX, ring.y - camY, ring.z - camZ, ring.a, ring.b, radius, 0.05D * left + 0.01D, ring.tint, 0.85D, left);
		}
		double yaw = Math.toRadians(RenderManager.instance.playerViewY), pitch = Math.toRadians(RenderManager.instance.playerViewX);
		double[] right = {Math.cos(yaw), 0, Math.sin(yaw)}, up = {Math.sin(yaw) * Math.sin(pitch), Math.cos(pitch), -Math.cos(yaw) * Math.sin(pitch)};
		PhaseSparks.draw(camX, camY, camZ, right, up);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		PhaseDraw.normal();
	}

	/** The rim in the colour of the passage, the figure inside it in gold, turning opposite ways. */
	private static void twoSeals(Minecraft mc, Tessellator t, double x, double y, double z, double size, double turn, float[] tint, double alpha){
		mc.getTextureManager().bindTexture(PhaseDraw.SEAL_OUTER);
		t.startDrawingQuads();
		PhaseDraw.colour(t, tint, 0.25D, alpha);
		PhaseDraw.flat(t, x, y, z, size, turn);
		t.draw();
		mc.getTextureManager().bindTexture(PhaseDraw.SEAL_INNER);
		t.startDrawingQuads();
		PhaseDraw.colour(t, PhaseDraw.GOLD, 0.15D, alpha);
		PhaseDraw.flat(t, x, y + 0.01D, z, size, -turn * 1.4D);
		t.draw();
	}

	private static void seal(Minecraft mc, Tessellator t, Seal seal, double age, double x, double y, double z){
		if (seal.closing){
			// it turns back faster and faster into a point, and the point goes off
			double gone = PhaseShapes.clamp(age / (CLOSE_LIFE * 0.6D)), size = 2.1D * (1.0D - gone * gone * gone);
			if (gone < 1) twoSeals(mc, t, x, y, z, size, -7.0D * gone * gone, seal.tint, 0.95D);
			double flash = PhaseShapes.bump((age - CLOSE_LIFE * 0.4D) / (CLOSE_LIFE * 0.6D));
			if (flash > 0){
				mc.getTextureManager().bindTexture(PhaseDraw.STAR);
				PhaseDraw.star(t, x, y + 0.9D, z, 2.2D * flash, 20.0D * age, seal.tint, 0.5D, flash);
			}
			return;
		}
		double grow = PhaseShapes.overshoot(age / 0.28D), left = PhaseShapes.clamp((SEAL_LIFE - age) / 0.45D);
		twoSeals(mc, t, x, y, z, 2.3D * grow, 5.0D * PhaseShapes.easeOut(age / SEAL_LIFE), seal.tint, left);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		double rise = PhaseShapes.easeOut(age / 0.35D), light = 1.0D - PhaseShapes.clamp(age / 0.65D);
		if (light > 0){
			PhaseDraw.pillar(t, x, y, z, 1.75D, 3.6D * rise, seal.tint, 0.2D, 0.55D * light);
			PhaseDraw.pillar(t, x, y, z, 1.05D, 2.5D * rise, PhaseDraw.GOLD, 0.3D, 0.40D * light);
			double[] a = {1, 0, 0}, b = {0, 0, 1};
			PhaseDraw.ring(t, x, y + 0.05D, z, a, b, 5.5D * PhaseShapes.easeOut(age / 0.55D), 0.55D * light, seal.tint, 0.4D, light);
		}
		GL11.glEnable(GL11.GL_TEXTURE_2D);
	}

	/** Bodies of light, each in the pose its caster had. A plain figure: whatever model the player uses is not drawn again. */
	private static void ghosts(double now, double camX, double camY, double camZ){
		if (body == null){
			body = new ModelBiped();
			body.isChild = false; // it is true until told otherwise
		}
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		PhaseDraw.additive();
		for (Ghost ghost : GHOSTS){
			double left = 1.0D - (now - ghost.born) / GHOST_LIFE;
			// it only shows once the caster has stepped out of it
			double shown = 0.6D * left * left * PhaseShapes.clamp((now - ghost.born) / 0.12D);
			double dx = ghost.x - camX, dy = ghost.y + 0.9D - camY, dz = ghost.z - camZ;
			shown *= PhaseShapes.clamp((Math.sqrt(dx * dx + dy * dy + dz * dz) - 1.5D) / 1.5D); // not right in the eye
			if (left <= 0 || shown <= 0.01D) continue;
			GL11.glPushMatrix();
			GL11.glTranslated(ghost.x - camX, ghost.y - camY, ghost.z - camZ);
			GL11.glRotatef(180.0F - ghost.yaw, 0.0F, 1.0F, 0.0F);
			float size = 0.9375F * ghost.height;
			GL11.glScalef(-size, -size, size);
			GL11.glTranslatef(0.0F, -1.5078125F, 0.0F);
			// first only its depth, so that the parts of the body do not show through each other
			GL11.glDepthMask(true);
			GL11.glColorMask(false, false, false, false);
			body.render(ghost.entity, ghost.swing, ghost.amount, 0.0F, ghost.head, ghost.pitch, 0.0625F);
			GL11.glColorMask(true, true, true, true);
			GL11.glDepthMask(false);
			GL11.glColor4f(ghost.tint[0], ghost.tint[1], ghost.tint[2], (float)shown);
			body.render(ghost.entity, ghost.swing, ghost.amount, 0.0F, ghost.head, ghost.pitch, 0.0625F);
			GL11.glPopMatrix();
		}
		GL11.glColor4f(1, 1, 1, 1);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
	}
}

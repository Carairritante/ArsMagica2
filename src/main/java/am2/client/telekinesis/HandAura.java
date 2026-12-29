package am2.client.telekinesis;

import cpw.mods.fml.common.Loader;
import am2.spell.telekinesis.Bodies;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.util.glu.GLU;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What everybody sees of the Arcane Hand in the world: the aura around the casting hands, the stream that
 * flows from the hand to what is held, and the aura that wraps it (a glow in its own shape, windings and
 * rings around its box). The wrapping takes a box, so it fits creatures, players, items and later blocks.
 */
public final class HandAura {
	private static final am2.cinematics.scene.Pose.Key grip = new am2.cinematics.scene.Pose.Key();
	static final ResourceLocation STRAND = new ResourceLocation("arsmagica2", "textures/misc/vfx/asas/fio.png");
	static final ResourceLocation GLOW = new ResourceLocation("arsmagica2", "textures/misc/vfx/asas/brilho.png");
	static final ResourceLocation STAR = new ResourceLocation("arsmagica2", "textures/misc/vfx/asas/estrela.png");
	private static final int SEGMENTS = 30;

	/** True while a held thing is being drawn again as its aura (name tags stay out of it). */
	static boolean silhouetting;
	/** Renderers that failed when drawn a second time. */
	private static final Set<Class<?>> BROKEN = new HashSet<Class<?>>();
	/** Player model mods (Futura3D) draw a player through an animator that keeps state: a second drawing in one frame is not safe. */
	private static final boolean MODEL_MOD = Loader.isModLoaded("futura3d");

	private static final FloatBuffer MODEL = BufferUtils.createFloatBuffer(16), PROJECTION = BufferUtils.createFloatBuffer(16),
			POINT = BufferUtils.createFloatBuffer(3), ENV = BufferUtils.createFloatBuffer(4);
	private static final IntBuffer VIEW = BufferUtils.createIntBuffer(16);

	private HandAura(){}

	static double now(){
		return System.nanoTime() / 1.0e9D;
	}

	/** Keeps the world's matrices of this frame, to place the first person fist in the world. */
	static void camera(){
		MODEL.clear();
		PROJECTION.clear();
		VIEW.clear();
		GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MODEL);
		GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, PROJECTION);
		GL11.glGetInteger(GL11.GL_VIEWPORT, VIEW);
	}

	/** Textured things drawn from here on take one colour, keeping only the shape of their textures. */
	static void flat(FloatBuffer env, float r, float g, float b, float a){
		env.clear();
		env.put(r).put(g).put(b).put(Math.max(0, Math.min(1, a))).flip();
		GL11.glTexEnv(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_COLOR, env);
		GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL13.GL_COMBINE);
		GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_RGB, GL11.GL_REPLACE);
		GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_RGB, GL13.GL_CONSTANT);
		GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND0_RGB, GL11.GL_SRC_COLOR);
		GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_ALPHA, GL11.GL_MODULATE);
		GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_ALPHA, GL11.GL_TEXTURE);
		GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND0_ALPHA, GL11.GL_SRC_ALPHA);
		GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE1_ALPHA, GL13.GL_CONSTANT);
		GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND1_ALPHA, GL11.GL_SRC_ALPHA);
	}

	static void unflat(){
		GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE);
	}

	// ------------------------------------------------------------------ one caster's hand

	/**
	 * @param targets the things held, the one aimed at first
	 * @param bend where the stream heads before curving to the thing (along the aim)
	 * @param grown 0 to 1 as the stream reaches out after grabbing
	 */
	static void draw(Minecraft mc, EntityLivingBase caster, List<Entity> targets, double[] bend, int colour, double t, double grown, float pt){
		float r = ((colour >> 16) & 255) / 255F, g = ((colour >> 8) & 255) / 255F, b = (colour & 255) / 255F;
		boolean own = caster == mc.thePlayer && mc.gameSettings.thirdPersonView == 0;
		double[] from = own ? ownHand(mc, caster, pt) : hand(mc, caster, pt, true);
		if (!own){
			handAura(mc, from, look(caster, pt), r, g, b, t, 1.0D);
			handAura(mc, hand(mc, caster, pt, false), look(caster, pt), r, g, b, t + 1.3D, 0.6D);
		}
		// the aura arrives with the stream, then closes around the thing
		double wrapped = Math.max(0, Math.min(1, (t - 0.16D) / 0.35D));
		double[] first = null;
		for (int i = 0; i < targets.size(); i++){
			Entity target = targets.get(i);
			AxisAlignedBB box = box(target, pt);
			double[] to = {(box.minX + box.maxX) / 2, (box.minY + box.maxY) / 2, (box.minZ + box.maxZ) / 2};
			boolean self = target == mc.thePlayer && mc.gameSettings.thirdPersonView == 0;
			// small things get a fine aura, so that they still show inside it
			double fine = target instanceof am2.entities.EntityHeldProjectile && target.width <= 0.6F ? 0.5D : 1.0D;
			// a block shows its own texture: a thin, pale aura, not a pink coat over it
			boolean solid = target instanceof am2.entities.EntityHeldBlock;
			if (solid) fine = 0.4D;
			float sr = solid ? r * 0.35F + 0.65F : r, sg = solid ? g * 0.35F + 0.65F : g, sb = solid ? b * 0.35F + 0.65F : b;
			if (i == 0){
				first = to;
				// to oneself the stream stops short of the eyes
				stream(mc, from, bend, self ? new double[]{to[0], box.minY + 0.5D, to[2]} : to, r, g, b, t, grown, own, fine);
			}else{
				strand(mc, first, to, r, g, b, t, grown);
			}
			if (wrapped <= 0) continue;
			if (!self){
				silhouette(target, pt, sr, sg, sb, (float)(0.34D * fine * wrapped * (0.85D + 0.15D * Math.sin(t * 6.0D + i))), 1.07F);
				silhouette(target, pt, sr, sg, sb, (float)(0.16D * (solid ? fine : 1.0D) * wrapped * (0.85D + 0.15D * Math.sin(t * 4.3D + i))), 1.18F);
				mc.renderEngine.bindTexture(GLOW);
				Tessellator tess = Tessellator.instance;
				tess.startDrawingQuads();
				double size = Math.max(box.maxX - box.minX, box.maxY - box.minY);
				billboard(tess, to, Math.max(0.28D, size * 0.8D), sr, sg, sb, 0.16D * fine * wrapped);
				tess.draw();
			}
			if (i == 0) wrap(mc, box, r, g, b, t, wrapped, self ? 0.55D : fine < 1 ? 0.6D : 1.0D, fine);
		}
	}

	/** Rings and sparks circling a casting hand, seen on the body. */
	private static void handAura(Minecraft mc, double[] at, double[] along, float r, float g, float b, double t, double strength){
		Tessellator tess = Tessellator.instance;
		mc.renderEngine.bindTexture(GLOW);
		tess.startDrawingQuads();
		billboard(tess, at, 0.24D + 0.025D * Math.sin(t * 9.0D), r, g, b, 0.65D * strength);
		billboard(tess, at, 0.09D, r * 0.3F + 0.7F, g * 0.3F + 0.7F, b * 0.3F + 0.7F, 0.80D * strength);
		tess.draw();
		double[] u = normal(cross(along, new double[]{0, 1, 0}), new double[]{1, 0, 0}), v = normal(cross(along, u), new double[]{0, 0, 1});
		mc.renderEngine.bindTexture(STRAND);
		tess.startDrawingQuads();
		for (int ring = 0; ring < 3; ring++){
			// rings slide along the forearm towards the hand
			double slide = (t * 0.9D + ring / 3.0D) % 1.0D;
			double back = 0.42D * (1.0D - slide), radius = 0.21D - 0.07D * slide;
			double[][] path = new double[19][];
			for (int k = 0; k < path.length; k++){
				double angle = k * Math.PI * 2 / (path.length - 1) + t * 3.0D;
				path[k] = new double[]{at[0] - along[0] * back + (u[0] * Math.cos(angle) + v[0] * Math.sin(angle)) * radius,
						at[1] - along[1] * back + (u[1] * Math.cos(angle) + v[1] * Math.sin(angle)) * radius,
						at[2] - along[2] * back + (u[2] * Math.cos(angle) + v[2] * Math.sin(angle)) * radius};
			}
			ribbon(tess, path, 0.035D, r, g, b, 0.75D * strength * Math.sin(Math.PI * slide), t, false);
		}
		tess.draw();
	}

	/** The stream from the hand to the thing: a core, two windings and motes flowing along it. */
	private static void stream(Minecraft mc, double[] from, double[] bend, double[] to, float r, float g, float b, double t, double grown,
			boolean near, double fine){
		double[][] path = new double[SEGMENTS + 1][];
		for (int k = 0; k <= SEGMENTS; k++) path[k] = along(from, bend, to, k / (double)SEGMENTS * grown, t);
		Tessellator tess = Tessellator.instance;
		mc.renderEngine.bindTexture(STRAND);
		tess.startDrawingQuads();
		ribbon(tess, path, 0.26D, r, g, b, 0.38D, t, near);
		ribbon(tess, path, 0.09D, r * 0.4F + 0.6F, g * 0.4F + 0.6F, b * 0.4F + 0.6F, 0.90D, t, near);
		for (int winding = 0; winding < 2; winding++){
			double[][] spiral = new double[SEGMENTS + 1][];
			for (int k = 0; k <= SEGMENTS; k++){
				double s = k / (double)SEGMENTS * grown;
				double[] p = path[k], next = along(from, bend, to, Math.min(1.0D, s + 0.03D), t);
				double[] ahead = normal(new double[]{next[0] - p[0], next[1] - p[1], next[2] - p[2]},
						new double[]{to[0] - from[0], to[1] - from[1], to[2] - from[2]});
				double[] u = normal(cross(ahead, new double[]{0, 1, 0}), new double[]{1, 0, 0}), v = normal(cross(ahead, u), new double[]{0, 0, 1});
				// thin at the hand, opening towards the thing
				double radius = (near ? 0.015D : 0.06D) + 0.13D * Math.sin(Math.PI * s) + 0.20D * s * s * (fine * 2 - 1);
				double angle = s * 15.0D - t * 9.0D + winding * Math.PI;
				spiral[k] = new double[]{p[0] + (u[0] * Math.cos(angle) + v[0] * Math.sin(angle)) * radius,
						p[1] + (u[1] * Math.cos(angle) + v[1] * Math.sin(angle)) * radius,
						p[2] + (u[2] * Math.cos(angle) + v[2] * Math.sin(angle)) * radius};
			}
			ribbon(tess, spiral, 0.065D, r, g, b, 0.68D, t + winding, near);
		}
		tess.draw();
		mc.renderEngine.bindTexture(GLOW);
		tess.startDrawingQuads();
		for (int mote = 0; mote < 7; mote++){
			double s = (t * 1.25D + mote / 7.0D) % 1.0D;
			if (s > grown) continue;
			billboard(tess, along(from, bend, to, s, t), (near ? 0.02D + 0.09D * s : 0.10D), r * 0.5F + 0.5F, g * 0.5F + 0.5F, b * 0.5F + 0.5F,
					0.75D * Math.sin(Math.PI * s));
		}
		// the head of the stream while it is still reaching out
		if (grown < 1.0D) billboard(tess, path[SEGMENTS], 0.30D, r, g, b, 0.9D);
		tess.draw();
	}

	/** A point of the stream: a curve that leaves along the aim and bends to the thing, trembling a little. */
	private static double[] along(double[] from, double[] bend, double[] to, double s, double t){
		double n = 1 - s, wave = 0.05D * Math.sin(Math.PI * s);
		return new double[]{n * n * from[0] + 2 * n * s * bend[0] + s * s * to[0] + wave * Math.sin(t * 19 - s * 21),
				n * n * from[1] + 2 * n * s * bend[1] + s * s * to[1] + wave * Math.sin(t * 23 - s * 17 + 2),
				n * n * from[2] + 2 * n * s * bend[2] + s * s * to[2] + wave * Math.sin(t * 17 - s * 25 + 4)};
	}

	/** A thin strand from the first thing of a handful to another. */
	private static void strand(Minecraft mc, double[] from, double[] to, float r, float g, float b, double t, double grown){
		if (from == null) return;
		double[][] path = new double[SEGMENTS / 2 + 1][];
		for (int k = 0; k < path.length; k++){
			double s = k / (double)(path.length - 1);
			path[k] = new double[]{from[0] + (to[0] - from[0]) * s, from[1] + (to[1] - from[1]) * s, from[2] + (to[2] - from[2]) * s};
		}
		mc.renderEngine.bindTexture(STRAND);
		Tessellator tess = Tessellator.instance;
		tess.startDrawingQuads();
		ribbon(tess, path, 0.03D, r, g, b, 0.55D * grown, t, false);
		tess.draw();
	}

	/** Windings and rings around a box, with sparks circling it. */
	static void wrap(Minecraft mc, AxisAlignedBB box, float r, float g, float b, double t, double grown, double strength, double fine){
		double cx = (box.minX + box.maxX) / 2, cz = (box.minZ + box.maxZ) / 2, height = box.maxY - box.minY;
		double radius = Math.max(0.34D, (box.maxX - box.minX) * 0.5D * 1.45D) * (fine < 1 ? 0.85D : 1.0D);
		Tessellator tess = Tessellator.instance;
		mc.renderEngine.bindTexture(STRAND);
		tess.startDrawingQuads();
		for (int winding = 0; winding < 3; winding++){
			double[][] path = new double[SEGMENTS + 1][];
			for (int k = 0; k <= SEGMENTS; k++){
				double s = k / (double)SEGMENTS * grown;
				double angle = s * Math.PI * 2.2D + t * 3.0D + winding * Math.PI * 2 / 3;
				double out = radius * (0.80D + 0.28D * Math.sin(Math.PI * s) + 0.05D * Math.sin(t * 7 + s * 12 + winding));
				path[k] = new double[]{cx + Math.cos(angle) * out, box.minY - 0.08D + (height + 0.18D) * s, cz + Math.sin(angle) * out};
			}
			ribbon(tess, path, 0.075D * fine, r, g, b, 0.70D * strength, t + winding, false);
		}
		for (int ring = 0; ring < 2; ring++){
			double[][] path = new double[SEGMENTS + 1][];
			double y = ring == 0 ? box.minY - 0.1D : box.maxY + 0.12D;
			for (int k = 0; k <= SEGMENTS; k++){
				double angle = k * Math.PI * 2 / SEGMENTS * grown - t * (ring == 0 ? 2.0D : 2.8D);
				double out = radius * (ring == 0 ? 1.08D : 0.78D);
				path[k] = new double[]{cx + Math.cos(angle) * out, y + 0.03D * Math.sin(t * 5 + angle * 3), cz + Math.sin(angle) * out};
			}
			ribbon(tess, path, 0.06D * fine, r * 0.6F + 0.4F, g * 0.6F + 0.4F, b * 0.6F + 0.4F, 0.65D * strength * grown, t, false);
		}
		tess.draw();
		mc.renderEngine.bindTexture(STAR);
		tess.startDrawingQuads();
		for (int k = 0; k < 8; k++){
			double angle = t * 2.6D + k * Math.PI / 4, rise = (t * 0.55D + k * 0.37D) % 1.0D;
			double[] p = {cx + Math.cos(angle) * radius * 1.2D, box.minY + height * rise, cz + Math.sin(angle) * radius * 1.2D};
			billboard(tess, p, (0.065D + 0.02D * Math.sin(t * 9 + k)) * fine, r * 0.5F + 0.5F, g * 0.5F + 0.5F, b * 0.5F + 0.5F,
					0.85D * grown * strength * Math.sin(Math.PI * rise));
		}
		tess.draw();
	}

	/**
	 * A white aura around a creature seen through True Sight: its own shape drawn again a little bigger and
	 * glowing, and a soft glow behind it. Players with a replaced model keep only the soft glow.
	 * Call from the world render, with the creature drawn for this frame.
	 */
	public static void halo(Entity target, float pt, float strength, double t){
		if (strength <= 0.01F) return;
		Minecraft mc = Minecraft.getMinecraft();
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
			float pulse = (float)(0.85D + 0.15D * Math.sin(t * 3.0D + target.getEntityId()));
			silhouette(target, pt, 1.0F, 1.0F, 1.0F, 0.34F * strength * pulse, 1.07F);
			silhouette(target, pt, 1.0F, 1.0F, 1.0F, 0.16F * strength * pulse, 1.18F);
			AxisAlignedBB box = box(target, pt);
			double[] centre = {(box.minX + box.maxX) / 2, (box.minY + box.maxY) / 2, (box.minZ + box.maxZ) / 2};
			double size = Math.max(Math.max(box.maxX - box.minX, box.maxZ - box.minZ), box.maxY - box.minY);
			mc.renderEngine.bindTexture(GLOW);
			Tessellator tess = Tessellator.instance;
			tess.startDrawingQuads();
			billboard(tess, centre, Math.max(0.5D, size * 0.9D), 1.0F, 1.0F, 1.0F, 0.22D * strength * pulse);
			tess.draw();
		} finally {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevX, prevY);
			GL11.glDepthMask(true);
			GL11.glPopAttrib();
			GL11.glColor4f(1, 1, 1, 1);
		}
	}

	/** The thing drawn again, a little bigger and in the aura's colour: a glow in its own shape. */
	private static void silhouette(Entity target, float pt, float r, float g, float b, float alpha, float scale){
		if (alpha <= 0.01F || target.isInvisible() || BROKEN.contains(target.getClass())) return;
		// a player with a replaced model keeps only the box, the glow and the windings of the aura
		if (MODEL_MOD && target instanceof EntityPlayer) return;
		Render render = RenderManager.instance.getEntityRenderObject(target);
		if (render == null) return;
		double x = target.lastTickPosX + (target.posX - target.lastTickPosX) * pt - RenderManager.renderPosX;
		double y = target.lastTickPosY + (target.posY - target.lastTickPosY) * pt - RenderManager.renderPosY;
		double z = target.lastTickPosZ + (target.posZ - target.lastTickPosZ) * pt - RenderManager.renderPosZ;
		float yaw = target.prevRotationYaw + (target.rotationYaw - target.prevRotationYaw) * pt;
		AxisAlignedBB box = Bodies.box(target);
		double cy = y + (box.minY + box.maxY) / 2 - target.posY;
		float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
		GL11.glPushMatrix();
		GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
		silhouetting = true;
		try {
			OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
			flat(ENV, r, g, b, alpha);
			GL11.glTranslated(x, cy, z);
			GL11.glScalef(scale, scale, scale);
			GL11.glTranslated(-x, -cy, -z);
			GL11.glDepthMask(false);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
			GL11.glAlphaFunc(GL11.GL_GREATER, 0.004F);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			render.doRender(target, x, y, z, yaw, pt);
		} catch (Throwable e){
			if (e instanceof ThreadDeath || e instanceof OutOfMemoryError) throw (Error)e;
			BROKEN.add(target.getClass());
			am2.LogHelper.warn("Arcane Hand: no aura shape for %s: %s", target.getClass().getName(), e.toString());
			// a half drawn model leaves the tessellator open
			try {
				Tessellator.instance.draw();
			} catch (IllegalStateException ignored){
			}
		} finally {
			silhouetting = false;
			unflat();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
			GL11.glPopAttrib();
			GL11.glPopMatrix();
		}
	}

	// ------------------------------------------------------------------ places

	private static AxisAlignedBB box(Entity target, float pt){
		return Bodies.box(target).getOffsetBoundingBox((target.lastTickPosX - target.posX) * (1 - pt),
				(target.lastTickPosY - target.posY) * (1 - pt), (target.lastTickPosZ - target.posZ) * (1 - pt));
	}

	/** The middle of a thing as it is drawn this frame. */
	static double[] middle(Entity target, float pt){
		AxisAlignedBB box = box(target, pt);
		return new double[]{(box.minX + box.maxX) / 2, (box.minY + box.maxY) / 2, (box.minZ + box.maxZ) / 2};
	}

	static double[] eye(Minecraft mc, EntityLivingBase caster, float pt){
		double x = caster.prevPosX + (caster.posX - caster.prevPosX) * pt, y = caster.prevPosY + (caster.posY - caster.prevPosY) * pt,
				z = caster.prevPosZ + (caster.posZ - caster.prevPosZ) * pt;
		// the local player's position is its eyes; others stand on theirs
		return new double[]{x, caster == mc.thePlayer ? y : y + 1.62D, z};
	}

	static double[] look(EntityLivingBase caster, float pt){
		double yaw = Math.toRadians(caster.prevRotationYawHead + (caster.rotationYawHead - caster.prevRotationYawHead) * pt);
		double pitch = Math.toRadians(caster.prevRotationPitch + (caster.rotationPitch - caster.prevRotationPitch) * pt);
		double flat = Math.cos(pitch);
		return new double[]{-Math.sin(yaw) * flat, -Math.sin(pitch), Math.cos(yaw) * flat};
	}

	/** The Colossus follows the posed wrist. Arcane Hand retains its aimed-bow anchors. */
	private static double[] hand(Minecraft mc, EntityLivingBase caster, float pt, boolean right){
		if (!(caster instanceof EntityPlayer)){
			double[] eye = eye(mc, caster, pt);
			return new double[]{eye[0], eye[1] - 0.5D, eye[2]};
		}
		if (HandClient.colossusPose((EntityPlayer)caster, pt, grip)){
			double[] at = new double[3];
			am2.cinematics.scene.Pose.hand(grip, right, at);
			float yaw = caster.prevRenderYawOffset + net.minecraft.util.MathHelper.wrapAngleTo180_float(caster.renderYawOffset - caster.prevRenderYawOffset) * pt;
			am2.cinematics.scene.Scene.rotate(at, yaw, at);
			at[0] += caster.lastTickPosX + (caster.posX - caster.lastTickPosX) * pt;
			at[1] += caster.lastTickPosY + (caster.posY - caster.lastTickPosY) * pt - caster.yOffset;
			at[2] += caster.lastTickPosZ + (caster.posZ - caster.lastTickPosZ) * pt;
			return at;
		}
		double[] eye = eye(mc, caster, pt), f = look(caster, pt);
		double body = Math.toRadians(caster.prevRenderYawOffset + (caster.renderYawOffset - caster.prevRenderYawOffset) * pt);
		double[] side = {-Math.cos(body), 0, -Math.sin(body)};
		double shoulder = right ? 0.30D : -0.30D, inwards = right ? 0.0D : 0.24D, reach = right ? 0.68D : 0.62D;
		return new double[]{eye[0] + side[0] * (shoulder + inwards) + f[0] * reach, eye[1] - 0.26D + f[1] * reach,
				eye[2] + side[2] * (shoulder + inwards) + f[2] * reach};
	}

	/** The first person fist, as a point of the world just in front of the camera that covers it on screen. */
	private static double[] ownHand(Minecraft mc, EntityLivingBase caster, float pt){
		double[] screen = HandFirstPerson.fist();
		if (screen != null){
			double depth = 0.75D;
			float p10 = PROJECTION.get(10), p14 = PROJECTION.get(14);
			float winZ = (float)(((p10 * -depth + p14) / depth + 1.0D) / 2.0D);
			float winX = (float)(VIEW.get(0) + (screen[0] + 1.0D) / 2.0D * VIEW.get(2));
			float winY = (float)(VIEW.get(1) + (screen[1] + 1.0D) / 2.0D * VIEW.get(3));
			MODEL.rewind();
			PROJECTION.rewind();
			VIEW.rewind();
			POINT.clear();
			if (GLU.gluUnProject(winX, winY, winZ, MODEL, PROJECTION, VIEW, POINT))
				return new double[]{POINT.get(0) + RenderManager.renderPosX, POINT.get(1) + RenderManager.renderPosY,
						POINT.get(2) + RenderManager.renderPosZ};
		}
		double[] eye = eye(mc, caster, pt), f = look(caster, pt);
		double yaw = Math.toRadians(caster.rotationYawHead);
		double[] right = {-Math.cos(yaw), 0, -Math.sin(yaw)};
		double[] up = cross(right, f);
		return new double[]{eye[0] + f[0] * 0.7D + right[0] * 0.30D - up[0] * 0.22D, eye[1] + f[1] * 0.7D + right[1] * 0.30D - up[1] * 0.22D,
				eye[2] + f[2] * 0.7D + right[2] * 0.30D - up[2] * 0.22D};
	}

	// ------------------------------------------------------------------ shapes

	/**
	 * A strip facing the camera along a path (world coordinates), with a pulse flowing from its start to its
	 * end. {@code near} narrows the start, which in first person is right before the eyes.
	 */
	static void ribbon(Tessellator tess, double[][] path, double width, float r, float g, float b, double alpha, double t,
			boolean near){
		double[] camera = {RenderManager.renderPosX + ActiveRenderInfo.objectX, RenderManager.renderPosY + ActiveRenderInfo.objectY,
				RenderManager.renderPosZ + ActiveRenderInfo.objectZ};
		for (int k = 0; k + 1 < path.length; k++){
			double[] a = path[k], c = path[k + 1];
			double[] direction = {c[0] - a[0], c[1] - a[1], c[2] - a[2]};
			double[] side = cross(direction, new double[]{camera[0] - a[0], camera[1] - a[1], camera[2] - a[2]});
			double length = Math.sqrt(side[0] * side[0] + side[1] * side[1] + side[2] * side[2]);
			if (length < 1e-6) continue;
			double s = k / (double)(path.length - 1);
			double thin = (near ? 0.18D + 0.82D * Math.min(1.0D, s * 2.2D) : 1.0D) * closeness(camera, a);
			double half = width * thin * (1.0D - 0.30D * s) / 2 / length;
			double pulse = 0.72D + 0.28D * Math.sin(s * 16 - t * 14);
			tess.setColorRGBA_F(r, g, b, (float)Math.max(0, Math.min(1, alpha * pulse)));
			vertex(tess, a[0] + side[0] * half, a[1] + side[1] * half, a[2] + side[2] * half, 0, 0);
			vertex(tess, a[0] - side[0] * half, a[1] - side[1] * half, a[2] - side[2] * half, 1, 0);
			vertex(tess, c[0] - side[0] * half, c[1] - side[1] * half, c[2] - side[2] * half, 1, 1);
			vertex(tess, c[0] + side[0] * half, c[1] + side[1] * half, c[2] + side[2] * half, 0, 1);
		}
	}

	/** A strip facing the camera that narrows to a point where its path ends. */
	static void blade(Tessellator tess, double[][] path, double width, float r, float g, float b, double alpha){
		double[] camera = {RenderManager.renderPosX + ActiveRenderInfo.objectX, RenderManager.renderPosY + ActiveRenderInfo.objectY,
				RenderManager.renderPosZ + ActiveRenderInfo.objectZ}, from = null, side = null;
		int n = path.length - 1;
		for (int k = 0; k <= n; k++){
			double[] p = path[k], a = path[Math.max(0, k - 1)], c = path[Math.min(n, k + 1)];
			double[] across = cross(new double[]{c[0] - a[0], c[1] - a[1], c[2] - a[2]}, new double[]{camera[0] - p[0], camera[1] - p[1], camera[2] - p[2]});
			double length = Math.max(1e-6, Math.sqrt(across[0] * across[0] + across[1] * across[1] + across[2] * across[2])), s = k / (double)n;
			double half = width * (1.0D - s) * closeness(camera, p) / 2 / length;
			for (int i = 0; i < 3; i++) across[i] *= half;
			if (from != null){
				tess.setColorRGBA_F(r, g, b, (float)Math.max(0, Math.min(1, alpha * (1.15D - (k - 1) / (double)n))));
				vertex(tess, from[0] + side[0], from[1] + side[1], from[2] + side[2], 0, 0);
				vertex(tess, from[0] - side[0], from[1] - side[1], from[2] - side[2], 1, 0);
				tess.setColorRGBA_F(r, g, b, (float)Math.max(0, Math.min(1, alpha * (1.0D - s))));
				vertex(tess, p[0] - across[0], p[1] - across[1], p[2] - across[2], 1, 1);
				vertex(tess, p[0] + across[0], p[1] + across[1], p[2] + across[2], 0, 1);
			}
			from = p;
			side = across;
		}
	}

	static void billboard(Tessellator tess, double[] p, double half, float r, float g, float b, double alpha){
		float rx = ActiveRenderInfo.rotationX, rxz = ActiveRenderInfo.rotationXZ, rz = ActiveRenderInfo.rotationZ,
				ryz = ActiveRenderInfo.rotationYZ, rxy = ActiveRenderInfo.rotationXY;
		double close = closeness(new double[]{RenderManager.renderPosX + ActiveRenderInfo.objectX, RenderManager.renderPosY + ActiveRenderInfo.objectY,
				RenderManager.renderPosZ + ActiveRenderInfo.objectZ}, p);
		half *= close;
		tess.setColorRGBA_F(r, g, b, (float)Math.max(0, Math.min(1, alpha * (0.4D + 0.6D * close))));
		vertex(tess, p[0] - (rx + ryz) * half, p[1] - rxz * half, p[2] - (rz + rxy) * half, 1, 1);
		vertex(tess, p[0] - (rx - ryz) * half, p[1] + rxz * half, p[2] - (rz - rxy) * half, 1, 0);
		vertex(tess, p[0] + (rx + ryz) * half, p[1] + rxz * half, p[2] + (rz + rxy) * half, 0, 0);
		vertex(tess, p[0] + (rx - ryz) * half, p[1] - rxz * half, p[2] + (rz - rxy) * half, 0, 1);
	}

	/** Shrinks what passes right by the camera (seen from the front, the stream goes past it). */
	private static double closeness(double[] camera, double[] p){
		double dx = p[0] - camera[0], dy = p[1] - camera[1], dz = p[2] - camera[2];
		return Math.max(0.15D, Math.min(1.0D, Math.sqrt(dx * dx + dy * dy + dz * dz) / 3.0D));
	}

	private static void vertex(Tessellator tess, double x, double y, double z, double u, double v){
		tess.addVertexWithUV(x - RenderManager.renderPosX, y - RenderManager.renderPosY, z - RenderManager.renderPosZ, u, v);
	}

	private static double[] cross(double[] a, double[] b){
		return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
	}

	private static double[] normal(double[] v, double[] otherwise){
		double length = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
		return length < 1e-6 ? otherwise : new double[]{v[0] / length, v[1] / length, v[2] / length};
	}
}

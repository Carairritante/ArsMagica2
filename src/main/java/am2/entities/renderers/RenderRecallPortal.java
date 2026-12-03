package am2.entities.renderers;

import am2.AMCore;
import am2.client.portal.PortalPhoto;
import am2.entities.EntityRecallPortal;
import am2.playerextensions.ExtendedProperties;
import am2.spell.portal.PortalRules;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;
import java.util.List;

/**
 * Look of the Recall portal: a vertical tear that grows and widens into an oval with a dark core, a turning
 * swirl, a thin glowing rim and runes circling it. Its owner sees the marked place inside it, like through
 * a window, when there is a picture of it ({@link PortalPhoto}), with nothing drawn over it. With NoGFX only
 * the core and the rim.
 */
@SideOnly(Side.CLIENT)
public class RenderRecallPortal extends Render{
	private static final ResourceLocation SWIRL = vfx("occulus_vortice");
	private static final ResourceLocation RUNES = vfx("occulus_runas");
	private static final int RINGS = 5, RUNE_COUNT = 14, WINDOW_RINGS = 8;
	private static final double FULL_TURN = Math.PI * 2.0D;

	private static ResourceLocation vfx(String name){
		return new ResourceLocation("arsmagica2", "textures/misc/vfx/" + name + ".png");
	}

	@Override
	public void doRender(Entity entity, double x, double y, double z, float yaw, float partial){
		EntityRecallPortal portal = (EntityRecallPortal)entity;
		float age = portal.getAge() + partial;
		int size = portal.getPortalSize();
		float shown = PortalRules.shown(age, portal.getLifetime(), size);
		if (shown <= 0) return;
		// first a thin tear grows to full height, then it widens
		double tall = smooth(clamp(shown / 0.4F));
		double wide = 0.035D + 0.965D * smooth(clamp((shown - 0.35F) / 0.65F));
		double fullWidth = PortalRules.width(size) / 2.0D, fullHeight = PortalRules.halfHeight(size);
		double halfWidth = fullWidth * wide, halfHeight = fullHeight * tall;
		// bigger portals: smoother edges, a rim that does not grow as fast as the oval
		int parts = 48 + 16 * size;
		double rim = 1.0D - Math.min(0.025D, 0.07D / fullWidth), halo = 1.0D + Math.min(0.07D, 0.2D / fullWidth);
		double time = age / 20.0D;
		int color = portal.getColor();
		int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
		boolean simple = AMCore.config.NoGFX();

		int shading = GL11.glGetInteger(GL11.GL_SHADE_MODEL);
		float prevX = OpenGlHelper.lastBrightnessX, prevY = OpenGlHelper.lastBrightnessY;
		GL11.glPushMatrix();
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
				| GL11.GL_CURRENT_BIT | GL11.GL_POLYGON_BIT);
		try {
			// entities are drawn flat shaded, where each quad takes one colour: the glows need it smooth
			GL11.glShadeModel(GL11.GL_SMOOTH);
			GL11.glTranslated(x, y + PortalRules.middle(size), z);
			GL11.glRotatef(-portal.getFacing(), 0.0F, 1.0F, 0.0F);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glEnable(GL11.GL_DEPTH_TEST);
			GL11.glDepthFunc(GL11.GL_LEQUAL);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			Tessellator tess = Tessellator.instance;

			// dark core, written to the depth buffer so that what is behind stays behind
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
			GL11.glDepthMask(true);
			band(tess, parts, halfWidth, halfHeight, 0.0D, 1.0D, r / 8, g / 8, b / 8, 245, 235);
			float picture = simple ? 0.0F : clamp((shown - 0.55F) / 0.35F);
			PortalPhoto.Picture photo = picture > 0 && leadsToViewersMark(portal) ? PortalPhoto.forMark() : null;

			GL11.glDepthMask(false);
			GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
			GL11.glPolygonOffset(-2.0F, -2.0F);
			if (photo != null){
				GL11.glEnable(GL11.GL_TEXTURE_2D);
				window(tess, parts, photo, halfWidth, halfHeight, rim, (int)(255 * picture));
				GL11.glDisable(GL11.GL_TEXTURE_2D);
			}
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
			// without a picture a soft glow inside the edge and the swirl; with one, nothing over it
			float bare = photo == null ? 1.0F : 1.0F - picture;
			if (bare > 0.01F) band(tess, parts, halfWidth, halfHeight, 0.85D, rim, r, g, b, 0, (int)(110 * bare));
			band(tess, parts, halfWidth, halfHeight, rim, 1.0D, brighter(r), brighter(g), brighter(b), 235, 255);
			band(tess, parts, halfWidth, halfHeight, 1.0D, halo, r, g, b, 170, 0);

			if (!simple){
				ripples(tess, portal.getRipples(), age, size, halfWidth, halfHeight, brighter(brighter(r)), brighter(brighter(g)), brighter(brighter(b)));
				GL11.glEnable(GL11.GL_TEXTURE_2D);
				bindTexture(SWIRL);
				if (bare > 0.01F){
					swirl(tess, parts, size, halfWidth, halfHeight, time, brighter(r), brighter(g), brighter(b), bare);
					swirl(tess, parts, size, halfWidth, halfHeight, -time * 0.6D, r, g, b, 0.7D * bare);
				}
				if (shown > 0.6F){
					bindTexture(RUNES);
					runes(tess, size, halfWidth, halfHeight, time, brighter(r), brighter(g), brighter(b), (int)(255 * (shown - 0.6F) / 0.4F));
				}
			}
		} finally {
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevX, prevY);
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
			GL11.glPopAttrib();
			GL11.glShadeModel(shading);
			GL11.glPopMatrix();
		}
	}

	private static boolean leadsToViewersMark(EntityRecallPortal portal){
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.thePlayer == null || !mc.thePlayer.getCommandSenderName().equals(portal.getOwnerName())) return false;
		ExtendedProperties mark = ExtendedProperties.For(mc.thePlayer);
		return mark.getMarkSet() && portal.getPlaceKey() == PortalRules.placeKey(mark.getMarkDimension(),
				mark.getMarkX(), mark.getMarkY(), mark.getMarkZ());
	}

	/** The picture across the oval, placed by where the eye is: it must be called with the portal's matrix. */
	private static void window(Tessellator tess, int parts, PortalPhoto.Picture photo, double halfWidth, double halfHeight,
							   double edge, int alpha){
		FloatBuffer view = BufferUtils.createFloatBuffer(16);
		GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, view);
		// the camera in the portal's coordinates: minus the transposed rotation times the translation
		double[] eye = new double[3];
		for (int i = 0; i < 3; i++)
			eye[i] = -(view.get(4 * i) * view.get(12) + view.get(4 * i + 1) * view.get(13) + view.get(4 * i + 2) * view.get(14));
		photo.bind();
		tess.startDrawingQuads();
		tess.setColorRGBA(255, 255, 255, alpha);
		// in rings, because the view bends near the edges of the picture
		for (int ring = 0; ring < WINDOW_RINGS; ring++){
			double inner = edge * ring / WINDOW_RINGS, outer = edge * (ring + 1) / WINDOW_RINGS;
			for (int i = 0; i < parts; i++){
				double a = FULL_TURN * i / parts, next = FULL_TURN * (i + 1) / parts;
				seen(tess, photo, eye, Math.cos(a) * halfWidth * inner, Math.sin(a) * halfHeight * inner);
				seen(tess, photo, eye, Math.cos(next) * halfWidth * inner, Math.sin(next) * halfHeight * inner);
				seen(tess, photo, eye, Math.cos(next) * halfWidth * outer, Math.sin(next) * halfHeight * outer);
				seen(tess, photo, eye, Math.cos(a) * halfWidth * outer, Math.sin(a) * halfHeight * outer);
			}
		}
		tess.draw();
	}

	private static void seen(Tessellator tess, PortalPhoto.Picture photo, double[] eye, double side, double up){
		double[] uv = PortalRules.window(eye[0], eye[1], eye[2], side, up, photo.tanX, photo.tanY);
		tess.addVertexWithUV(side, up, 0.0D, uv[0], uv[1]);
	}

	/** Rings spreading over the surface from where something went through, kept inside the oval. */
	private static void ripples(Tessellator tess, List<float[]> ripples, float age, int size, double halfWidth,
								double halfHeight, int r, int g, int b){
		for (float[] ripple : ripples){
			double t = (age - ripple[2]) / 18.0D;
			if (t < 0 || t >= 1) continue;
			// the point is kept a little inside, and the rings stop growing at the nearest edge
			double x = Math.max(-0.7D * halfWidth, Math.min(0.7D * halfWidth, ripple[0]));
			double y = Math.max(-0.7D * halfHeight, Math.min(0.7D * halfHeight, ripple[1]));
			double room = Math.max(0.4D, Math.min(halfWidth - Math.abs(x), halfHeight - Math.abs(y)));
			double width = 0.25D + 0.1D * size;
			GL11.glPushMatrix();
			GL11.glTranslated(x, y, 0.0D);
			for (int ring = 0; ring < 3; ring++){
				double radius = Math.min(room, 0.15D + t * (1.3D + 0.7D * size)) - ring * (0.3D + 0.1D * size);
				if (radius <= 0.05D) continue;
				int alpha = (int)(255 * (1.0D - t * t) / (1.0D + 0.5D * ring));
				double edge = Math.min(0.9D, width / radius);
				// a bright crest fading to both sides
				band(tess, 36, radius, radius, 1.0D - edge, 1.0D, r, g, b, 0, alpha);
				band(tess, 36, radius, radius, 1.0D, 1.0D + edge, r, g, b, alpha, 0);
			}
			GL11.glPopMatrix();
		}
	}

	/** An elliptic band between two radii (1 is the edge), with the alpha changing from inner to outer. */
	private static void band(Tessellator tess, int parts, double halfWidth, double halfHeight, double inner, double outer,
							 int r, int g, int b, int innerAlpha, int outerAlpha){
		tess.startDrawingQuads();
		for (int i = 0; i < parts; i++){
			double a = FULL_TURN * i / parts, next = FULL_TURN * (i + 1) / parts;
			tess.setColorRGBA(r, g, b, innerAlpha);
			vertex(tess, halfWidth, halfHeight, inner, a);
			vertex(tess, halfWidth, halfHeight, inner, next);
			tess.setColorRGBA(r, g, b, outerAlpha);
			vertex(tess, halfWidth, halfHeight, outer, next);
			vertex(tess, halfWidth, halfHeight, outer, a);
		}
		tess.draw();
	}

	private static void vertex(Tessellator tess, double halfWidth, double halfHeight, double radius, double angle){
		tess.addVertex(Math.cos(angle) * halfWidth * radius, Math.sin(angle) * halfHeight * radius, 0.0D);
	}

	/** The striped texture wound towards the centre and turning; repeated more across bigger portals. */
	private static void swirl(Tessellator tess, int parts, int size, double halfWidth, double halfHeight, double time,
							  int r, int g, int b, double strength){
		tess.startDrawingQuads();
		for (int ring = 0; ring < RINGS; ring++){
			double inner = (double)ring / RINGS * 0.96D, outer = (double)(ring + 1) / RINGS * 0.96D;
			for (int i = 0; i < parts; i++){
				double a = FULL_TURN * i / parts, next = FULL_TURN * (i + 1) / parts;
				swirlVertex(tess, size, halfWidth, halfHeight, inner, a, (double)i / parts, time, r, g, b, strength);
				swirlVertex(tess, size, halfWidth, halfHeight, inner, next, (double)(i + 1) / parts, time, r, g, b, strength);
				swirlVertex(tess, size, halfWidth, halfHeight, outer, next, (double)(i + 1) / parts, time, r, g, b, strength);
				swirlVertex(tess, size, halfWidth, halfHeight, outer, a, (double)i / parts, time, r, g, b, strength);
			}
		}
		tess.draw();
	}

	private static void swirlVertex(Tessellator tess, int size, double halfWidth, double halfHeight, double radius, double angle,
									double turn, double time, int r, int g, int b, double strength){
		tess.setColorRGBA(r, g, b, (int)(strength * (40 + 150 * radius)));
		double repeat = 1.0D + 0.5D * size;
		// a whole number of turns of the texture around the oval, so that there is no seam
		tess.addVertexWithUV(Math.cos(angle) * halfWidth * radius, Math.sin(angle) * halfHeight * radius, 0.0D,
				turn * (3 + 2 * size) + radius * 1.3D * repeat - time * 0.35D, radius * 1.2D * repeat - time * 0.2D);
	}

	private static void runes(Tessellator tess, int size, double halfWidth, double halfHeight, double time, int r, int g, int b, int alpha){
		tess.startDrawingQuads();
		int count = RUNE_COUNT * (1 + size);
		double scale = 1.0D + 0.3D * size;
		// just outside the rim
		double wide = halfWidth + 0.18D + 0.07D * size, tall = halfHeight + 0.16D + 0.07D * size;
		for (int k = 0; k < count; k++){
			double angle = FULL_TURN * k / count + time * 0.45D / (1.0D + 0.4D * size);
			double cx = Math.cos(angle) * wide, cy = Math.sin(angle) * tall;
			double half = (0.11D + 0.015D * Math.sin(time * 3.0D + k)) * scale;
			int cell = k * 5 % 16;
			double u = cell % 4 * 0.25D + 0.001D, v = cell / 4 * 0.25D + 0.001D, span = 0.248D;
			tess.setColorRGBA(r, g, b, Math.max(0, Math.min(255, alpha)));
			tess.addVertexWithUV(cx - half, cy - half, 0.0D, u, v + span);
			tess.addVertexWithUV(cx + half, cy - half, 0.0D, u + span, v + span);
			tess.addVertexWithUV(cx + half, cy + half, 0.0D, u + span, v);
			tess.addVertexWithUV(cx - half, cy + half, 0.0D, u, v);
		}
		tess.draw();
	}

	private static int brighter(int channel){
		return channel + (255 - channel) / 2;
	}

	private static float clamp(float value){
		return value < 0 ? 0 : value > 1 ? 1 : value;
	}

	private static double smooth(float value){
		return value * value * (3.0D - 2.0D * value);
	}

	@Override
	protected ResourceLocation getEntityTexture(Entity entity){
		return SWIRL;
	}
}

package am2.client.portal;

import am2.LogHelper;
import am2.playerextensions.ExtendedProperties;
import am2.spell.portal.PortalRules;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.Properties;

/**
 * The picture of the marked place that the Recall portal shows to its owner. Casting Mark photographs the
 * caster's view (without HUD, hand or casting effects) on the next frames; it stays on this computer, one
 * per world or server and player, in the game folder under {@code am2portal}.
 */
@SideOnly(Side.CLIENT)
public final class PortalPhoto {
	/** Ticks between the cast and the picture, so that the casting pose is over. */
	private static final int DELAY = 3;
	private static final int MAX_WIDTH = 1600;
	/** The picture is taken at least this wide (vertical degrees), for what a big portal shows around the middle. */
	private static final float MIN_FOV = 95.0F;

	/** A picture and where it was taken for. */
	public static final class Picture {
		private final BufferedImage image;
		private DynamicTexture texture;
		private final int dimension;
		private final double x, y, z;
		/** Tangents of half the horizontal and vertical field of view of the picture. */
		public final float tanX, tanY;

		private Picture(BufferedImage image, int dimension, double x, double y, double z, float tanX, float tanY){
			this.image = image;
			this.dimension = dimension;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tanX = tanX;
			this.tanY = tanY;
		}

		/** Binds the picture as the current texture, uploading it the first time. */
		public void bind(){
			if (texture == null){
				texture = new DynamicTexture(image);
				GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture.getGlTextureId());
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
			}
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture.getGlTextureId());
		}

		private void release(){
			if (texture != null) texture.deleteGlTexture();
			texture = null;
		}
	}

	private static int waiting;
	private static boolean armed, capturing;
	private static boolean hiddenGui;
	private static int view;
	private static float fov;
	private static float tanX, tanY;
	/** The loaded picture and the file it belongs to (null picture: none there). */
	private static Picture current;
	private static String currentFile;

	/** Mark was cast on this client: photograph the view shortly. */
	public static void request(EntityLivingBase caster){
		Minecraft mc = Minecraft.getMinecraft();
		if (caster != null && caster == mc.thePlayer){
			waiting = DELAY;
			armed = false;
		}
	}

	/** True during the frame being photographed: effects that should stay out of the picture check this. */
	public static boolean capturing(){
		return capturing;
	}

	/** The picture of this player's marked place, if there is one that matches the mark. */
	public static Picture forMark(){
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.thePlayer == null) return null;
		ExtendedProperties properties = ExtendedProperties.For(mc.thePlayer);
		if (!properties.getMarkSet()) return null;
		return forPlace(properties.getMarkDimension(), properties.getMarkX(), properties.getMarkY(), properties.getMarkZ());
	}

	/** This player's picture, if it was taken for about that place. */
	public static Picture forPlace(int dimension, double x, double y, double z){
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.thePlayer == null) return null;
		File file = file(mc);
		if (!file.getPath().equals(currentFile)) load(file);
		Picture picture = current;
		if (picture == null || !PortalRules.samePlace(picture.dimension, picture.x, picture.y, picture.z, dimension, x, y, z))
			return null;
		return picture;
	}

	@SubscribeEvent
	public void tick(TickEvent.ClientTickEvent event){
		if (event.phase == TickEvent.Phase.END && waiting > 0 && --waiting == 0) armed = true;
	}

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void frameStart(TickEvent.RenderTickEvent event){
		if (event.phase != TickEvent.Phase.START) return;
		Minecraft mc = Minecraft.getMinecraft();
		// a frame that never ended: put the settings back
		if (capturing) restore(mc);
		if (!armed || mc.theWorld == null || mc.thePlayer == null || mc.currentScreen != null) return;
		hiddenGui = mc.gameSettings.hideGUI;
		view = mc.gameSettings.thirdPersonView;
		fov = mc.gameSettings.fovSetting;
		mc.gameSettings.fovSetting = Math.max(fov, MIN_FOV);
		mc.gameSettings.hideGUI = true;
		mc.gameSettings.thirdPersonView = 0;
		tanX = tanY = 0;
		capturing = true;
	}

	@SubscribeEvent
	public void world(RenderWorldLastEvent event){
		if (!capturing) return;
		FloatBuffer projection = BufferUtils.createFloatBuffer(16);
		GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, projection);
		float x = Math.abs(projection.get(0)), y = Math.abs(projection.get(5));
		if (x > 0.01F && y > 0.01F){
			tanX = 1.0F / x;
			tanY = 1.0F / y;
		}
	}

	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void frameEnd(TickEvent.RenderTickEvent event){
		if (event.phase != TickEvent.Phase.END || !capturing) return;
		Minecraft mc = Minecraft.getMinecraft();
		try {
			if (tanX <= 0 && mc.displayHeight > 0){
				// the world pass did not report its projection: use the field of view option
				tanY = (float)Math.tan(Math.toRadians(mc.gameSettings.fovSetting) / 2.0D);
				tanX = tanY * mc.displayWidth / mc.displayHeight;
			}
			if (tanX > 0 && mc.thePlayer != null){
				ExtendedProperties properties = ExtendedProperties.For(mc.thePlayer);
				if (properties.getMarkSet()){
					Picture picture = new Picture(shrink(grab(mc)), properties.getMarkDimension(), properties.getMarkX(),
							properties.getMarkY(), properties.getMarkZ(), tanX, tanY);
					File file = file(mc);
					if (current != null) current.release();
					current = picture;
					currentFile = file.getPath();
					save(picture, file);
				}
			}
		} catch (Exception failure) {
			LogHelper.error("Could not photograph the marked place: %s", failure.toString());
		} finally {
			armed = false;
			restore(mc);
		}
	}

	private static void restore(Minecraft mc){
		mc.gameSettings.hideGUI = hiddenGui;
		mc.gameSettings.thirdPersonView = view;
		mc.gameSettings.fovSetting = fov;
		capturing = false;
	}

	/** The picture in the screen's frame buffer, read like a screenshot. */
	private static BufferedImage grab(Minecraft mc){
		Framebuffer buffer = mc.getFramebuffer();
		boolean framed = OpenGlHelper.isFramebufferEnabled();
		int width = framed ? buffer.framebufferTextureWidth : mc.displayWidth;
		int height = framed ? buffer.framebufferTextureHeight : mc.displayHeight;
		IntBuffer pixels = BufferUtils.createIntBuffer(width * height);
		int[] values = new int[width * height];
		GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
		GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
		if (framed){
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, buffer.framebufferTexture);
			GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, pixels);
		}else{
			GL11.glReadPixels(0, 0, width, height, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, pixels);
		}
		pixels.get(values);
		TextureUtil.func_147953_a(values, width, height);
		int seenWidth = framed ? buffer.framebufferWidth : width;
		int seenHeight = framed ? buffer.framebufferHeight : height;
		BufferedImage image = new BufferedImage(seenWidth, seenHeight, BufferedImage.TYPE_INT_RGB);
		// after the flip the visible part sits at the bottom of the (possibly larger) texture
		image.setRGB(0, 0, seenWidth, seenHeight, values, (height - seenHeight) * width, width);
		return image;
	}

	private static BufferedImage shrink(BufferedImage image){
		if (image.getWidth() <= MAX_WIDTH) return image;
		int height = Math.max(1, image.getHeight() * MAX_WIDTH / image.getWidth());
		BufferedImage small = new BufferedImage(MAX_WIDTH, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = small.createGraphics();
		graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		graphics.drawImage(image, 0, 0, MAX_WIDTH, height, null);
		graphics.dispose();
		return small;
	}

	private static File file(Minecraft mc){
		String place = "world";
		if (mc.isSingleplayer() && mc.getIntegratedServer() != null) place = "local_" + mc.getIntegratedServer().getFolderName();
		else {
			ServerData server = mc.func_147104_D();
			if (server != null) place = "server_" + server.serverIP;
		}
		return new File(new File(mc.mcDataDir, "am2portal"), safe(place) + "__" + safe(mc.thePlayer.getCommandSenderName()) + ".png");
	}

	private static String safe(String name){
		return name.replaceAll("[^A-Za-z0-9._-]", "_");
	}

	private static File details(File picture){
		return new File(picture.getPath().replaceAll("\\.png$", ".properties"));
	}

	/** Writes in the background so that casting does not stutter. */
	private static void save(final Picture picture, final File file){
		Thread writer = new Thread("AM2 portal picture"){
			@Override
			public void run(){
				synchronized (PortalPhoto.class){
					try {
						File folder = file.getParentFile();
						if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("cannot create " + folder);
						ImageIO.write(picture.image, "png", file);
						Properties data = new Properties();
						data.setProperty("dimension", Integer.toString(picture.dimension));
						data.setProperty("x", Double.toString(picture.x));
						data.setProperty("y", Double.toString(picture.y));
						data.setProperty("z", Double.toString(picture.z));
						data.setProperty("tanX", Float.toString(picture.tanX));
						data.setProperty("tanY", Float.toString(picture.tanY));
						try (OutputStream out = new FileOutputStream(details(file))){
							data.store(out, "Ars Magica 2: picture of the marked place");
						}
					} catch (Exception failure) {
						LogHelper.error("Could not save the picture of the marked place: %s", failure.toString());
					}
				}
			}
		};
		writer.setDaemon(true);
		writer.start();
	}

	private static synchronized void load(File file){
		if (current != null) current.release();
		current = null;
		currentFile = file.getPath();
		if (!file.isFile() || !details(file).isFile()) return;
		try (InputStream in = new FileInputStream(details(file))){
			Properties data = new Properties();
			data.load(in);
			BufferedImage image = ImageIO.read(file);
			if (image == null) return;
			current = new Picture(image, Integer.parseInt(data.getProperty("dimension")), Double.parseDouble(data.getProperty("x")),
					Double.parseDouble(data.getProperty("y")), Double.parseDouble(data.getProperty("z")),
					Float.parseFloat(data.getProperty("tanX")), Float.parseFloat(data.getProperty("tanY")));
		} catch (Exception failure) {
			LogHelper.error("Could not read the picture of the marked place: %s", failure.toString());
		}
	}
}

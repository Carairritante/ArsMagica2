package am2.client.arsenal;

import am2.AMCore;
import am2.client.arsenal.ArsenalRenderer.Show;
import am2.client.arsenal.ArsenalRenderer.View;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.world.WorldProvider;
import net.minecraftforge.client.IRenderHandler;
import org.lwjgl.opengl.GL11;

import java.util.List;
import java.util.Random;

/**
 * The world goes dark around the king while his gates are open: a night with an amber horizon and golden stars closes
 * over the sky, and the land dims, so the gold reads as gold even at noon. A client option (Arsenal_Sky).
 */
final class ArsenalSky {
	private static final int AROUND = 24;
	/** Height (sine) of every band of the dome, with its colour and how much of the sky it covers. */
	private static final double[][] BANDS = {
			{-0.35D, 26, 14, 30, 0.0D}, {-0.06D, 120, 58, 26, 0.55D}, {0.05D, 206, 110, 40, 0.80D}, {0.17D, 92, 46, 58, 0.86D}, {0.40D, 34, 20, 58, 0.90D},
			{0.75D, 14, 9, 36, 0.93D}, {1.0D, 8, 6, 26, 0.94D}};
	/** Beyond this many blocks from the king the sky is one's own. */
	private static final double FULL = 170.0D, NONE = 260.0D;
	private static final double[][] STARS = new double[150][];

	static {
		Random random = new Random(7);
		for (int i = 0; i < STARS.length; i++){
			double a = random.nextDouble() * Math.PI * 2, y = 0.12D + 0.85D * random.nextDouble(), flat = Math.sqrt(1 - y * y);
			STARS[i] = new double[]{Math.cos(a) * flat, y, Math.sin(a) * flat, 0.006D + 0.010D * random.nextDouble() * random.nextDouble(), random.nextDouble() * 6.28D};
		}
	}

	/** Stands in for the clouds of the game while the sky is ours: they would shine white over it. */
	private static final IRenderHandler NO_CLOUDS = new IRenderHandler(){
		@Override
		public void render(float partial, WorldClient world, Minecraft mc){
		}
	};

	private ArsenalSky(){}

	/** Every client tick: hides the game's clouds while it is dark, and gives them back after, also when the show was dropped. */
	static void clouds(Minecraft mc, List<Show> shows){
		if (mc.theWorld == null || mc.renderViewEntity == null) return;
		WorldProvider provider = mc.theWorld.provider;
		double force = 0.0D;
		if (AMCore.config.arsenalSky()){
			View view = new View();
			view.cx = mc.renderViewEntity.posX;
			view.cz = mc.renderViewEntity.posZ;
			for (Show show : shows)
				if (provider.dimensionId == show.dimension) force = Math.max(force, strength(view, show));
		}
		if (force > 0.55D){
			// a world with clouds of its own keeps them
			if (provider.getCloudRenderer() == null) provider.setCloudRenderer(NO_CLOUDS);
		}else if (provider.getCloudRenderer() == NO_CLOUDS) provider.setCloudRenderer(null);
	}

	/** How dark the show makes it: 0 to 1. */
	private static double strength(View view, Show show){
		if (!show.burst) return 0.0D;
		double anim = show.anim(view.partial), t = show.time(view.partial), end = show.quick ? ArsenalScene.QUICK_BURST + 1.0D : ArsenalScene.IMPACT + 1.4D;
		double force = ArsenalScene.smooth(anim / 3.0D) * (1.0D - ArsenalScene.smooth((t - end) / 1.9D));
		if (show.stopAt >= 0) force *= 1.0D - ArsenalScene.smooth((anim - show.stopAt) / 1.1D);
		double dx = view.cx - show.ox, dz = view.cz - show.oz;
		return force * (1.0D - ArsenalScene.smooth((Math.sqrt(dx * dx + dz * dz) - FULL) / (NONE - FULL)));
	}

	static void draw(Minecraft mc, View view, List<Show> shows){
		if (!AMCore.config.arsenalSky()) return;
		double force = 0.0D, clock = 0.0D;
		for (Show show : shows){
			if (mc.theWorld.provider.dimensionId != show.dimension) continue;
			double own = strength(view, show);
			if (own > force){
				force = own;
				clock = show.anim(view.partial);
			}
		}
		if (force <= 0.01D) return;
		Tessellator tess = Tessellator.instance;
		GL11.glDepthMask(false);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
		// the land: a dark glass right in front of the eye
		GL11.glDisable(GL11.GL_DEPTH_TEST);
		GL11.glMatrixMode(GL11.GL_PROJECTION);
		GL11.glPushMatrix();
		GL11.glLoadIdentity();
		GL11.glMatrixMode(GL11.GL_MODELVIEW);
		GL11.glPushMatrix();
		GL11.glLoadIdentity();
		tess.startDrawingQuads();
		tess.setColorRGBA_F(0.035F, 0.02F, 0.10F, (float)(0.40D * force));
		tess.addVertex(-1, -1, 0);
		tess.addVertex(1, -1, 0);
		tess.addVertex(1, 1, 0);
		tess.addVertex(-1, 1, 0);
		tess.draw();
		GL11.glMatrixMode(GL11.GL_PROJECTION);
		GL11.glPopMatrix();
		GL11.glMatrixMode(GL11.GL_MODELVIEW);
		GL11.glPopMatrix();
		GL11.glEnable(GL11.GL_DEPTH_TEST);
		// the sky: a dome behind everything that is loaded
		GL11.glShadeModel(GL11.GL_SMOOTH);
		double far = view.reach;
		tess.startDrawingQuads();
		for (int b = 0; b + 1 < BANDS.length; b++)
			for (int i = 0; i < AROUND; i++){
				corner(tess, BANDS[b], i, far, force);
				corner(tess, BANDS[b], i + 1, far, force);
				corner(tess, BANDS[b + 1], i + 1, far, force);
				corner(tess, BANDS[b + 1], i, far, force);
			}
		tess.draw();
		GL11.glShadeModel(GL11.GL_FLAT);
		GL11.glEnable(GL11.GL_TEXTURE_2D);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
		mc.getTextureManager().bindTexture(ArsenalRenderer.STAR);
		tess.startDrawingQuads();
		double turn = clock * 0.012D, c = Math.cos(turn), s = Math.sin(turn);
		for (double[] star : STARS){
			double x = star[0] * c - star[2] * s, z = star[0] * s + star[2] * c, near = far * 0.97D;
			double shine = force * (0.55D + 0.45D * Math.sin(clock * 1.7D + star[4]));
			ArsenalRenderer.billboard(tess, view, view.cx + x * near, view.cy + star[1] * near, view.cz + z * near, star[3] * near * 2.2D, ArsenalRenderer.PALE, shine);
		}
		tess.draw();
		GL11.glEnable(GL11.GL_ALPHA_TEST);
		GL11.glDepthMask(true);
		GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
	}

	private static void corner(Tessellator tess, double[] band, int i, double far, double force){
		double a = i % AROUND * Math.PI * 2 / AROUND, flat = Math.sqrt(Math.max(0.0D, 1 - band[0] * band[0]));
		tess.setColorRGBA_F((float)(band[1] / 255.0D), (float)(band[2] / 255.0D), (float)(band[3] / 255.0D), (float)(band[4] * force));
		tess.addVertex(Math.cos(a) * flat * far, band[0] * far, Math.sin(a) * flat * far);
	}

	/** The seal that turns behind the king, with rays of light: he is the one the gates answer to. Additive. */
	static void halo(Minecraft mc, View view, Show show, double t, double fade){
		if (!show.burst) return;
		double anim = show.anim(view.partial), grown = ArsenalScene.smooth((anim - 0.35D) / 1.6D);
		double force = grown * (1.0D - ArsenalScene.smooth((t - ArsenalScene.CLOSE_FROM) / 0.9D)) * fade;
		if (force <= 0.01D) return;
		double x = show.wx(0, -7.5D), y = show.oy + show.haloY, z = show.wz(0, -7.5D), fx = show.fx, fz = show.fz;
		force *= ArsenalScene.smooth((view.away(x, y, z) - 5.0D) / 10.0D);
		if (force <= 0.01D) return;
		Tessellator tess = Tessellator.instance;
		mc.getTextureManager().bindTexture(ArsenalRenderer.GATE);
		tess.startDrawingQuads();
		double pulse = show.fired ? 1.0D + 0.35D * Math.exp(-Math.max(0.0D, t - ArsenalScene.FIRE_AT) / 0.35D) : 1.0D + 0.03D * Math.sin(anim * 2.6D);
		ArsenalRenderer.disc(tess, view, x, y, z, 8.6D * grown * pulse, anim * 0.35D, fx, 0, fz, ArsenalRenderer.GOLD, 0.75D * force, false, 0);
		ArsenalRenderer.disc(tess, view, x + fx * 0.4D, y, z + fz * 0.4D, 5.2D * grown * pulse, -anim * 0.8D, fx, 0, fz, ArsenalRenderer.PALE, 0.55D * force, false, 0);
		tess.draw();
		mc.getTextureManager().bindTexture(ArsenalRenderer.STREAK);
		tess.startDrawingQuads();
		for (int i = 0; i < 16; i++){
			double a = i * Math.PI / 8 + anim * 0.10D, c = Math.cos(a), s = Math.sin(a), length = (i % 2 == 0 ? 7.5D : 4.5D) * grown * pulse;
			double out = 8.4D * grown * pulse + length;
			ArsenalRenderer.streak(tess, view, x + show.rx * c * out, y + s * out, z + show.rz * c * out, show.rx * c, s, show.rz * c, length, 0.30D,
					ArsenalRenderer.GOLD, 0.65D * force * (0.75D + 0.25D * Math.sin(anim * 2.0D + i * 2.4D)));
		}
		tess.draw();
		mc.getTextureManager().bindTexture(ArsenalRenderer.GLOW);
		tess.startDrawingQuads();
		ArsenalRenderer.billboard(tess, view, x, y, z, 20.0D * grown, ArsenalRenderer.EMBER, 0.22D * force);
		tess.draw();
	}
}

package am2.client.slash;

import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;

/**
 * The fissure of a World Slash for a scene: the same wound and the same air as the player's spell, but as large as the
 * sky, timed by the scene instead of the game. It is laid at a fixed distance from the camera, towards the places it
 * goes through: seen from there it is the same, however far those places are.
 */
public final class SceneRift {
	/** Seconds the line takes to run across before it opens. */
	public static final double DRAWN = 0.22D;
	private static final int POINTS = SlashAir.POINTS;
	private static final double AWAY = 30.0D, FAT = 1.9D;
	private static final float[] VIOLET = {0.62F, 0.34F, 1.0F};

	private SceneRift(){}

	/**
	 * @param a one end of the cut and b the other, from the camera
	 * @param age seconds since it opened, negative while the line is still drawn
	 * @param air how much the picture darkens and bends round it, 0 for not at all
	 */
	public static void draw(Minecraft mc, double[] a, double[] b, double age, double air, long seed){
		if (age < -DRAWN || age >= WorldRift.GONE) return;
		double[] from = {SlashDraw.renderX(), SlashDraw.renderY(), SlashDraw.renderZ()};
		double[][] dirs = new double[POINTS][], line = new double[POINTS][];
		double[] depths = new double[POINTS];
		for (int i = 0; i < POINTS; i++){
			double s = i / (double)(POINTS - 1);
			dirs[i] = SlashShapes.unit(new double[]{a[0] + (b[0] - a[0]) * s, a[1] + (b[1] - a[1]) * s, a[2] + (b[2] - a[2]) * s});
			depths[i] = AWAY;
			line[i] = new double[]{from[0] + dirs[i][0] * AWAY, from[1] + dirs[i][1] * AWAY, from[2] + dirs[i][2] * AWAY};
		}
		WorldRift rift = new WorldRift(from, dirs, depths, seed, FAT);
		SlashDraw.centre();
		GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
		try {
			if (air > 0 && age >= 0) SlashAir.paint(mc, line, age, air);
			GL11.glDisable(GL11.GL_DEPTH_TEST);
			GL11.glDepthMask(false);
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_FOG);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			GL11.glEnable(GL11.GL_BLEND);
			SlashDraw.normal();
			if (age < 0) rift.drawn(mc, VIOLET, 1.0D + age / DRAWN);
			else rift.draw(mc, VIOLET, age);
		} finally {
			GL11.glPopAttrib();
			GL11.glColor4f(1, 1, 1, 1);
		}
	}
}

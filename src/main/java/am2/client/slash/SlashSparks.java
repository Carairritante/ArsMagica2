package am2.client.slash;

import am2.AMCore;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * The small things that fly off a cut: streaks of light, drops of blood and shards of the broken air. Each one is only
 * a start, a speed and a moment of birth; where it is now is worked out when it is drawn.
 */
final class SlashSparks {
	static final int LIGHT = 0, BLOOD = 1, SHARD = 2;
	private static final int MAX = 700;

	private static final class Spark {
		int kind;
		double x, y, z, vx, vy, vz, gravity, drag, born, life, size, spin;
		float[] tint;
	}

	private static final List<Spark> SPARKS = new ArrayList<Spark>();
	private static final Random RANDOM = new Random();

	private SlashSparks(){}

	static void clear(){
		SPARKS.clear();
	}

	static boolean isEmpty(){
		return SPARKS.isEmpty();
	}

	/** How many of a number to really make with the player's graphics settings. */
	static int many(int count){
		return AMCore.config.NoGFX() ? 0 : AMCore.config.LowGFX() ? count / 3 : count;
	}

	static void add(int kind, double x, double y, double z, double vx, double vy, double vz, double life, double size, float[] tint){
		if (SPARKS.size() >= MAX) return;
		Spark s = new Spark();
		s.kind = kind;
		s.x = x;
		s.y = y;
		s.z = z;
		s.vx = vx;
		s.vy = vy;
		s.vz = vz;
		s.life = life * (0.7D + 0.6D * RANDOM.nextDouble());
		s.size = size * (0.6D + 0.8D * RANDOM.nextDouble());
		s.gravity = kind == BLOOD ? 14.0D : kind == SHARD ? 3.0D : 6.0D;
		s.drag = kind == SHARD ? 1.6D : kind == BLOOD ? 0.8D : 2.4D;
		s.spin = (RANDOM.nextDouble() - 0.5D) * 14.0D;
		s.born = SlashEffects.now();
		s.tint = tint;
		SPARKS.add(s);
	}

	/** Light that is drawn into a point: it starts away from it and gets there as it dies. */
	static void inward(double x, double y, double z, double reach, double life, double size, float[] tint){
		double dx = (RANDOM.nextDouble() - 0.5D) * 2 * reach, dy = (RANDOM.nextDouble() - 0.5D) * 2 * reach, dz = (RANDOM.nextDouble() - 0.5D) * 2 * reach;
		int before = SPARKS.size();
		add(LIGHT, x + dx, y + dy, z + dz, -dx / life, -dy / life, -dz / life, life, size, tint);
		if (SPARKS.size() == before) return;
		Spark s = SPARKS.get(SPARKS.size() - 1);
		s.gravity = 0;
		s.drag = 0;
		s.life = life;
	}

	static void tick(){
		double now = SlashEffects.now();
		for (Iterator<Spark> it = SPARKS.iterator(); it.hasNext(); ){
			Spark s = it.next();
			if (now - s.born > s.life) it.remove();
		}
	}

	private static void place(Spark s, double age, double camX, double camY, double camZ, double[] out){
		double t = Math.max(0.0D, age), run = s.drag <= 0 ? t : (1.0D - Math.exp(-s.drag * t)) / s.drag;
		out[0] = s.x + s.vx * run - camX;
		out[1] = s.y + s.vy * run - 0.5D * s.gravity * t * t - camY;
		out[2] = s.z + s.vz * run - camZ;
	}

	static void draw(double camX, double camY, double camZ){
		if (SPARKS.isEmpty()) return;
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		SlashDraw.normal();
		pass(BLOOD, camX, camY, camZ);
		SlashDraw.additive();
		pass(LIGHT, camX, camY, camZ);
		pass(SHARD, camX, camY, camZ);
		SlashDraw.normal();
		GL11.glEnable(GL11.GL_TEXTURE_2D);
	}

	private static void pass(int kind, double camX, double camY, double camZ){
		Tessellator t = Tessellator.instance;
		double now = SlashEffects.now();
		double[] head = new double[3], tail = new double[3];
		t.startDrawingQuads();
		for (Spark s : SPARKS){
			if (s.kind != kind) continue;
			double age = now - s.born, left = 1.0D - age / s.life;
			if (left <= 0) continue;
			place(s, age, camX, camY, camZ, head);
			if (kind == SHARD){
				// a triangle that tumbles, brightest when it turns its face to the light
				double a = s.spin * age, ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(a * 0.7D + s.x), sb = Math.sin(a * 0.7D + s.x), r = s.size * Math.min(1.0D, left * 2.5D);
				double ux = ca * r, uy = sa * r, wx = -sa * cb * r, wy = ca * cb * r, wz = sb * r;
				SlashDraw.colour(t, s.tint, 0.35D + 0.6D * Math.abs(cb), left * (0.25D + 0.5D * Math.abs(cb)));
				t.addVertex(head[0] + ux, head[1] + uy, head[2]);
				t.addVertex(head[0] - ux * 0.5D + wx, head[1] - uy * 0.5D + wy, head[2] + wz);
				t.addVertex(head[0] - ux * 0.7D, head[1] - uy * 0.7D, head[2]);
				t.addVertex(head[0] - ux * 0.2D - wx * 0.6D, head[1] - uy * 0.2D - wy * 0.6D, head[2] - wz * 0.6D);
				continue;
			}
			place(s, age - (kind == BLOOD ? 0.05D : 0.07D), camX, camY, camZ, tail);
			double[] side = SlashShapes.unit(SlashShapes.cross(new double[]{head[0] - tail[0], head[1] - tail[1], head[2] - tail[2]}, head));
			double w = s.size * (kind == BLOOD ? 1.0D : left);
			if (kind == BLOOD) t.setColorRGBA_F(0.42F, 0.01F, 0.03F, (float)Math.min(0.95D, left * 3.0D));
			else SlashDraw.colour(t, s.tint, 0.4D + 0.5D * left, Math.min(1.0D, left * 1.8D));
			double mx = head[0] * 0.75D + tail[0] * 0.25D, my = head[1] * 0.75D + tail[1] * 0.25D, mz = head[2] * 0.75D + tail[2] * 0.25D;
			t.addVertex(tail[0], tail[1], tail[2]);
			t.addVertex(mx - side[0] * w, my - side[1] * w, mz - side[2] * w);
			t.addVertex(head[0] + (head[0] - tail[0]) * 0.1D, head[1] + (head[1] - tail[1]) * 0.1D, head[2] + (head[2] - tail[2]) * 0.1D);
			t.addVertex(mx + side[0] * w, my + side[1] * w, mz + side[2] * w);
		}
		t.draw();
	}
}

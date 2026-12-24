package am2.client.phase;

import am2.AMCore;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * The small things that fly around the passage: streaks of light, and square flecks into which the blocks seem to come
 * undone. Each one is only a start, a speed and a moment of birth; where it is now is worked out when it is drawn.
 */
final class PhaseSparks {
	static final int STREAK = 0, FLECK = 1;
	private static final int MAX = 600;

	private static final class Spark {
		int kind;
		double x, y, z, vx, vy, vz, drag, born, life, size, spin;
		float[] tint;
	}

	private static final List<Spark> SPARKS = new ArrayList<Spark>();
	private static final Random RANDOM = new Random();

	private PhaseSparks(){}

	static void clear(){
		SPARKS.clear();
	}

	/** How many of a number to really make with the player's graphics settings. */
	static int many(int count){
		return AMCore.config.NoGFX() ? 0 : AMCore.config.LowGFX() ? count / 3 : count;
	}

	static double jitter(double most){
		return (RANDOM.nextDouble() - 0.5D) * 2.0D * most;
	}

	/** Flecks rise (their speed is what is left after the first push); streaks go straight. */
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
		s.drag = kind == FLECK ? 2.2D : 3.0D;
		s.spin = jitter(5.0D);
		s.born = PhaseDraw.now();
		s.tint = tint;
		SPARKS.add(s);
	}

	/** Light drawn into a point: it starts away from it and gets there as it dies. */
	static void inward(double x, double y, double z, double reach, double life, double size, float[] tint){
		double dx = jitter(reach), dy = jitter(reach), dz = jitter(reach);
		int before = SPARKS.size();
		add(STREAK, x + dx, y + dy, z + dz, -dx / life, -dy / life, -dz / life, life, size, tint);
		if (SPARKS.size() == before) return;
		Spark s = SPARKS.get(before);
		s.drag = 0;
		s.life = life;
	}

	static void tick(){
		double now = PhaseDraw.now();
		for (Iterator<Spark> it = SPARKS.iterator(); it.hasNext(); ){
			Spark s = it.next();
			if (now - s.born > s.life) it.remove();
		}
	}

	private static void place(Spark s, double age, double camX, double camY, double camZ, double[] out){
		double t = Math.max(0.0D, age), run = s.drag <= 0 ? t : (1.0D - Math.exp(-s.drag * t)) / s.drag;
		out[0] = s.x + s.vx * run - camX;
		out[1] = s.y + s.vy * run + (s.kind == FLECK ? 0.45D * t * t : 0.0D) - camY;
		out[2] = s.z + s.vz * run - camZ;
	}

	/** Without textures, as light. */
	static void draw(double camX, double camY, double camZ, double[] right, double[] up){
		if (SPARKS.isEmpty()) return;
		Tessellator t = Tessellator.instance;
		double now = PhaseDraw.now();
		double[] head = new double[3], tail = new double[3];
		t.startDrawingQuads();
		for (Spark s : SPARKS){
			double age = now - s.born, left = 1.0D - age / s.life;
			if (left <= 0) continue;
			place(s, age, camX, camY, camZ, head);
			if (s.kind == FLECK){
				double a = s.spin * age + s.x * 7.0D, r = s.size * Math.min(1.0D, left * 2.0D), c = Math.cos(a) * r, n = Math.sin(a) * r;
				PhaseDraw.colour(t, s.tint, 0.10D + 0.35D * left, 0.9D * Math.min(1.0D, left * 1.6D));
				corner(t, head, right, up, c, n);
				corner(t, head, right, up, -n, c);
				corner(t, head, right, up, -c, -n);
				corner(t, head, right, up, n, -c);
				continue;
			}
			place(s, age - 0.06D, camX, camY, camZ, tail);
			double[] side = PhaseShapes.unit(PhaseShapes.cross(new double[]{head[0] - tail[0], head[1] - tail[1], head[2] - tail[2]}, head));
			double w = s.size * left, mx = head[0] * 0.75D + tail[0] * 0.25D, my = head[1] * 0.75D + tail[1] * 0.25D, mz = head[2] * 0.75D + tail[2] * 0.25D;
			PhaseDraw.colour(t, s.tint, 0.4D + 0.5D * left, Math.min(1.0D, left * 1.8D));
			t.addVertex(tail[0], tail[1], tail[2]);
			t.addVertex(mx - side[0] * w, my - side[1] * w, mz - side[2] * w);
			t.addVertex(head[0], head[1], head[2]);
			t.addVertex(mx + side[0] * w, my + side[1] * w, mz + side[2] * w);
		}
		t.draw();
	}

	private static void corner(Tessellator t, double[] at, double[] right, double[] up, double a, double b){
		t.addVertex(at[0] + right[0] * a + up[0] * b, at[1] + right[1] * a + up[1] * b, at[2] + right[2] * a + up[2] * b);
	}
}

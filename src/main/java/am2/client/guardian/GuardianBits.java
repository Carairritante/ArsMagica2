package am2.client.guardian;

import am2.AMCore;
import am2.bosses.earth.EarthShow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * The small things: streaks of light, motes that rise, lumps of dust and pieces of the ground that fly and fall back.
 * Each one is only a start, a speed and a moment of birth; where it is now is worked out when it is drawn.
 */
final class GuardianBits {
	static final int STREAK = 0, MOTE = 1, DUST = 2, CHIP = 3;
	private static final int MAX = 900;

	private static final class Bit {
		int kind;
		double x, y, z, vx, vy, vz, gravity, drag, born, life, size, spin, floor, falls;
		float[] tint;
		GuardianRock.Look look;
	}

	private static final List<Bit> BITS = new ArrayList<Bit>();
	static final Random RANDOM = new Random();

	private GuardianBits(){}

	static void clear(){
		BITS.clear();
	}

	/** How many of a number to really make with the player's graphics settings. */
	static int many(int count){
		return AMCore.config.NoGFX() ? 0 : AMCore.config.LowGFX() ? (count + 2) / 3 : count;
	}

	static double jitter(double most){
		return (RANDOM.nextDouble() - 0.5D) * 2.0D * most;
	}

	private static Bit add(int kind, double x, double y, double z, double vx, double vy, double vz, double life, double size){
		Bit b = new Bit();
		b.kind = kind;
		b.x = x;
		b.y = y;
		b.z = z;
		b.vx = vx;
		b.vy = vy;
		b.vz = vz;
		b.life = life * (0.7D + 0.6D * RANDOM.nextDouble());
		b.size = size * (0.6D + 0.8D * RANDOM.nextDouble());
		b.spin = jitter(9.0D);
		b.born = GuardianDraw.now();
		if (BITS.size() < MAX) BITS.add(b);
		return b;
	}

	static void streak(double x, double y, double z, double vx, double vy, double vz, double life, double size, float[] tint){
		Bit b = add(STREAK, x, y, z, vx, vy, vz, life, size);
		b.gravity = 6.0D;
		b.drag = 2.2D;
		b.tint = tint;
	}

	/** Light drawn into a point: it starts away from it and gets there as it dies. */
	static void inward(double x, double y, double z, double reach, double life, double size, float[] tint){
		double[] d = GuardianShapes.unit(new double[]{jitter(1), jitter(1), jitter(1)});
		double r = reach * (0.6D + 0.4D * RANDOM.nextDouble());
		Bit b = add(STREAK, x + d[0] * r, y + d[1] * r, z + d[2] * r, -d[0] * r / life, -d[1] * r / life, -d[2] * r / life, life, size);
		b.life = life;
		b.tint = tint;
	}

	/** A square fleck of light that floats up. */
	static void mote(double x, double y, double z, double vx, double vy, double vz, double life, double size, float[] tint){
		Bit b = add(MOTE, x, y, z, vx, vy, vz, life, size);
		b.gravity = -0.5D;
		b.drag = 1.4D;
		b.tint = tint;
	}

	static void dust(double x, double y, double z, double vx, double vy, double vz, double life, double size, float[] tint){
		Bit b = add(DUST, x, y, z, vx, vy, vz, life, size);
		b.drag = 2.6D;
		b.spin *= 0.12D;
		b.tint = tint;
	}

	/** A piece of the ground: it flies, lands, rolls a little and shrinks away. */
	static void chip(World world, GuardianRock.Look look, double x, double y, double z, double vx, double vy, double vz, double life, double size){
		Bit b = add(CHIP, x, y, z, vx, vy, vz, life, size);
		b.gravity = 20.0D;
		b.drag = 0.4D;
		b.look = look;
		double far = b.life * 0.6D;
		b.floor = Math.min(y, EarthShow.ground(world, x + vx * far, y, z + vz * far, 3, 20)) + b.size;
		double h = Math.max(0.0D, y - b.floor);
		b.falls = (vy + Math.sqrt(Math.max(0.0D, vy * vy + 2 * b.gravity * h))) / b.gravity;
	}

	/** Dust, chips and sparks thrown out of a blow on the ground. */
	static void burst(World world, double x, double y, double z, double power, float[] tint){
		GuardianRock.Look look = GuardianRock.ground(world, x, y, z);
		float[] dust = dust(look);
		int n = many((int)(16 + 26 * power));
		for (int i = 0; i < n; i++){
			double a = Math.PI * 2 * i / n + jitter(0.2D), c = Math.cos(a), s = Math.sin(a), v = (4.0D + 7.0D * RANDOM.nextDouble()) * (0.5D + power * 0.8D);
			dust(x + c * 0.8D, y + 0.35D, z + s * 0.8D, c * v, 0.5D + 1.8D * RANDOM.nextDouble() * power, s * v, 0.75D + 0.4D * power, 0.6D + 0.75D * power, dust);
		}
		for (int i = many((int)(12 + 34 * power)); i > 0; i--){
			double a = RANDOM.nextDouble() * Math.PI * 2, v = (1.5D + 6.0D * RANDOM.nextDouble()) * (0.6D + 0.6D * power);
			chip(world, look, x + Math.cos(a), y + 0.4D, z + Math.sin(a), Math.cos(a) * v, 5.0D + 8.0D * RANDOM.nextDouble() * (0.5D + power * 0.7D), Math.sin(a) * v, 1.7D, 0.10D + 0.12D * power);
		}
		for (int i = many((int)(10 + 34 * power)); i > 0; i--){
			double a = RANDOM.nextDouble() * Math.PI * 2, v = (5.0D + 12.0D * RANDOM.nextDouble()) * (0.5D + 0.6D * power);
			streak(x, y + 0.4D, z, Math.cos(a) * v, 2.0D + 11.0D * RANDOM.nextDouble() * power, Math.sin(a) * v, 0.55D, 0.05D + 0.03D * power, i % 3 == 0 ? GuardianDraw.GOLD : tint);
		}
	}

	/** Dust the colour of the ground it comes from, light as it is drawn. */
	static float[] dust(GuardianRock.Look look){
		int c = look.block.getMapColor(look.meta).colorValue;
		return new float[]{0.42F + 0.45F * (c >> 16 & 255) / 255.0F, 0.38F + 0.45F * (c >> 8 & 255) / 255.0F, 0.34F + 0.42F * (c & 255) / 255.0F};
	}

	static void tick(){
		double now = GuardianDraw.now();
		for (Iterator<Bit> it = BITS.iterator(); it.hasNext(); ){
			Bit b = it.next();
			if (now - b.born > b.life) it.remove();
		}
	}

	private static double[] place(Bit b, double age, double[] cam){
		double t = Math.max(0.0D, age), fly = b.kind == CHIP ? Math.min(t, b.falls + 0.12D) : t, run = b.drag <= 0 ? fly : (1.0D - Math.exp(-b.drag * fly)) / b.drag;
		double y = b.kind == DUST ? b.y + b.vy * run : b.y + b.vy * t - 0.5D * b.gravity * t * t;
		if (b.kind == CHIP && t > b.falls) y = b.floor + 0.25D * Math.abs(Math.sin((t - b.falls) * 9.0D)) * Math.exp(-7.0D * (t - b.falls));
		return new double[]{b.x + b.vx * run - cam[0], y - cam[1], b.z + b.vz * run - cam[2]};
	}

	/** Pieces of ground, in the batch of the stones. */
	static void chips(Tessellator t, double[] cam){
		double now = GuardianDraw.now();
		for (Bit b : BITS){
			if (b.kind != CHIP) continue;
			double age = now - b.born, left = 1.0D - age / b.life;
			if (left <= 0) continue;
			double[] p = place(b, age, cam);
			double turn = b.spin * 60.0D * Math.min(age, b.falls + 0.1D), s = b.size * Math.min(1.0D, left * 4.0D);
			GuardianRock.cube(t, GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(p[0], p[1], p[2]), 1, turn), 0, turn * 0.7D), s, s, s, b.look, false);
		}
	}

	/** Lumps of dust: they swell at once and then shrink away, never see-through. Texture bound, normal blending. */
	static void lumps(Tessellator t, double[] cam, double[][] view, float light){
		double now = GuardianDraw.now();
		t.startDrawingQuads();
		for (Bit b : BITS){
			if (b.kind != DUST) continue;
			double age = now - b.born, k = age / b.life;
			if (k < 0 || k >= 1) continue;
			double[] p = place(b, age, cam);
			double near = Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]), s = b.size * (k < 0.25D ? 0.35D + 0.65D * GuardianShapes.easeOut(k / 0.25D) : 1.0D - GuardianShapes.smooth((k - 0.25D) / 0.75D));
			// dust right in front of the eyes would hide everything
			t.setColorRGBA_F(b.tint[0] * light, b.tint[1] * light, b.tint[2] * light, (float)(0.94D * GuardianShapes.clamp((near - 0.9D) / 1.6D)));
			GuardianDraw.sprite(t, view, p[0], p[1], p[2], s, b.x * 7.0D + b.spin * age);
		}
		t.draw();
	}

	/** Without a texture, as light. */
	static void lights(Tessellator t, double[] cam, double[][] view){
		double now = GuardianDraw.now();
		t.startDrawingQuads();
		for (Bit b : BITS){
			if (b.kind > MOTE) continue;
			double age = now - b.born, left = 1.0D - age / b.life;
			if (left <= 0) continue;
			double[] head = place(b, age, cam);
			if (b.kind == MOTE){
				double a = b.spin * 0.6D * age, r = b.size * Math.min(1.0D, left * 2.0D), c = Math.cos(a) * r, s = Math.sin(a) * r;
				GuardianDraw.colour(t, b.tint, 0.15D + 0.4D * left, 0.95D * Math.min(1.0D, left * 1.8D));
				spot(t, head, view, c, s);
				spot(t, head, view, -s, c);
				spot(t, head, view, -c, -s);
				spot(t, head, view, s, -c);
				continue;
			}
			double[] tail = place(b, age - 0.07D, cam), mid = {head[0] * 0.7D + tail[0] * 0.3D, head[1] * 0.7D + tail[1] * 0.3D, head[2] * 0.7D + tail[2] * 0.3D};
			GuardianDraw.colour(t, b.tint, 0.35D + 0.55D * left, Math.min(1.0D, left * 1.8D));
			GuardianDraw.line(t, tail, mid, 0, b.size * left);
			GuardianDraw.line(t, mid, head, b.size * left, 0);
		}
		t.draw();
	}

	private static void spot(Tessellator t, double[] at, double[][] v, double a, double b){
		t.addVertex(at[0] + v[0][0] * a + v[1][0] * b, at[1] + v[0][1] * a + v[1][1] * b, at[2] + v[0][2] * a + v[1][2] * b);
	}

	/** How bright the day is where the player stands, for dust. */
	static float day(Minecraft mc){
		return mc.theWorld == null ? 1.0F : 0.45F + 0.55F * mc.theWorld.getSunBrightness(1.0F);
	}
}

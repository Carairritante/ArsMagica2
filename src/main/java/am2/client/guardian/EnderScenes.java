package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.EntityEnderGuardian;
import am2.bosses.earth.EarthShow;
import am2.bosses.ender.EnderMoves;
import am2.bosses.ender.EnderRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Each thing the Ender Guardian does to the world around him: mostly he opens it, and the End is behind it. */
final class EnderScenes {
	private static final float[] INK = {0.02F, 0.00F, 0.05F};
	/** Where nothing reaches one. No other thing of his has this colour in his last phase. */
	private static final float[] SAFE = {0.35F, 1.0F, 0.85F};
	private static final double[] X = {1, 0, 0}, Y = {0, 1, 0}, Z = {0, 0, 1};

	/** Sizes about his body are of his model; this makes them his. */
	private static final double S = EnderRules.SIZE;

	private EnderScenes(){}

	private static double h(long seed, int a, int b){
		return GuardianShapes.hash(seed, a, b);
	}

	private static long frame(){
		return (long)Math.floor(GuardianDraw.now() * 12.0D);
	}

	private static double random(){
		return GuardianBits.RANDOM.nextDouble();
	}

	private static double ticks(){
		return GuardianDraw.now() * 20.0D;
	}

	static EntityEnderGuardian boss(int id){
		World world = Minecraft.getMinecraft().theWorld;
		Entity e = world == null ? null : world.getEntityByID(id);
		return e instanceof EntityEnderGuardian && !e.isDead ? (EntityEnderGuardian)e : null;
	}

	static boolean doing(int id, BossActions action){
		EntityEnderGuardian b = boss(id);
		return b != null && b.getHealth() > 0 && b.getCurrentAction() == action;
	}

	/** Where he is in this frame. */
	private static double[] at(EntityEnderGuardian b){
		float p = ArcaneEffects.partial;
		return new double[]{b.lastTickPosX + (b.posX - b.lastTickPosX) * p, b.lastTickPosY + (b.posY - b.lastTickPosY) * p, b.lastTickPosZ + (b.posZ - b.lastTickPosZ) * p};
	}

	// ---------------------------------------------------------------- holes in the world

	/** A torn loop around a point in the plane of a and b, from the camera. */
	static double[][] torn(double x, double y, double z, double[] a, double[] b, double ra, double rb, double ragged){
		int n = 44;
		double[][] p = new double[n][];
		for (int i = 0; i < n; i++){
			double w = Math.PI * 2 * i / n, k = 1 - ragged * h(frame(), i, 2) * (i % 2 == 0 ? 1 : 0.25D), c = Math.cos(w) * ra * k, s = Math.sin(w) * rb * k;
			p[i] = new double[]{x + a[0] * c + b[0] * s, y + a[1] * c + b[1] * s, z + a[2] * c + b[2] * s};
		}
		return p;
	}

	/** The End behind a loop, with a burning rim. Only while marks are drawn. */
	static void hole(Tessellator t, double[][] loop, double x, double y, double z, float[] tint, double alpha, double rim){
		List<double[]> quads = new ArrayList<double[]>();
		int n = loop.length;
		for (int i = 0; i < n; i++){
			double[] p = loop[i], q = loop[(i + 1) % n];
			quads.add(new double[]{x, y, z, p[0], p[1], p[2], q[0], q[1], q[2], q[0], q[1], q[2]});
		}
		EnderBody.sky(quads, tint, ticks(), true, alpha);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		for (int layer = 0; layer < 3; layer++){
			double in = layer == 0 ? 0.72D : 1.0D, out = layer == 0 ? 1.0D : layer == 1 ? 1.0D + rim : 1.0D + rim * 3.2D;
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i <= n; i++){
				double[] p = loop[i % n];
				GuardianDraw.colour(t, tint, layer == 1 ? 0.75D : 0.1D, layer == 0 ? 0 : (layer == 1 ? 1.0D : 0.55D) * alpha);
				t.addVertex(x + (p[0] - x) * in, y + (p[1] - y) * in, z + (p[2] - z) * in);
				GuardianDraw.colour(t, tint, layer == 1 ? 0.5D : 0.1D, layer == 0 ? 0.5D * alpha : layer == 1 ? 0.8D * alpha : 0);
				t.addVertex(x + (p[0] - x) * out, y + (p[1] - y) * out, z + (p[2] - z) * out);
			}
			t.draw();
		}
		GuardianDraw.normal();
	}

	/** A black pool on the ground with the sky of the End in it. */
	static final class Pool extends EarthScenes.Scene {
		private final double r, open, shut;

		Pool(double x, double y, double z, double r, double open, double hold, double shut, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.r = r;
			this.open = open;
			this.shut = shut;
			this.tint = tint;
			life = open + hold + shut;
		}

		private double wide(){
			return r * GuardianShapes.overshoot(age() / open) * (1 - GuardianShapes.easeIn((age() - life + shut) / shut));
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			for (int i = GuardianBits.many((int)(2 + r)); i > 0; i--){
				double a = random() * Math.PI * 2, w = wide();
				GuardianBits.mote(x + Math.cos(a) * w, y + 0.1D, z + Math.sin(a) * w, 0, 1.2D + 2 * random(), 0, 0.9D, 0.06D, i % 3 == 0 ? EnderBody.PALE : tint);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double w = wide(), px = x - cam[0], py = y + 0.035D - cam[1], pz = z - cam[2];
			if (w > 0.05D) hole(t, torn(px, py, pz, X, Z, w, w, 0.16D), px, py, pz, tint, 1, 0.05D);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double w = wide();
			if (w > 0.05D) GuardianDraw.wall(t, x - cam[0], y + 0.03D - cam[1], z - cam[2], w, w * 0.9D, 0.5D + 0.5D * r, tint, 0.1D, 0.45D, frame());
		}
	}

	/** An upright cut in the air, open for a moment. It faces whoever looks. */
	static final class Slit extends EarthScenes.Scene {
		private final double tall, half;

		Slit(double x, double y, double z, double tall, double half, double life, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.tall = tall;
			this.half = half;
			this.life = life;
			this.tint = tint;
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = age() / life, open = GuardianShapes.hold(k, 0.18D, 0.45D);
			if (open <= 0.01D) return;
			double[] side = GuardianDraw.view()[0];
			int n = 22;
			double[][] loop = new double[n * 2][];
			double px = x - cam[0], py = y - cam[1], pz = z - cam[2], high = tall * (0.5D + 0.5D * open);
			for (int i = 0; i < n * 2; i++){
				double p = (i < n ? i / (double)n : 2 - i / (double)n) * 2 - 1, w = (i < n ? 1 : -1) * half * open * (1 - p * p) * (0.75D + 0.25D * h(frame(), i, 1));
				loop[i] = new double[]{px + side[0] * w, py + p * high, pz + side[2] * w};
			}
			hole(t, loop, px, py, pz, tint, 1, 0.10D);
		}
	}

	// ---------------------------------------------------------------- appearing

	/** The Black Aurem falls into itself, the ground opens under it, and something takes hold of the edge. */
	static final class Rise extends EarthScenes.Scene {
		private final int boss;
		private boolean opened;

		Rise(int boss, double x, double y, double z){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			tint = EnderBody.PURPLE;
			life = EnderRules.RISE_END / 20.0D;
		}

		private double tick(){
			return age() * 20;
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			double tick = tick();
			if (tick < 32) for (int i = GuardianBits.many(8); i > 0; i--) GuardianBits.inward(x, y + 1.6D, z, 7, 0.45D, 0.07D, i % 3 == 0 ? EnderBody.PALE : tint);
			if (!opened && tick >= 32){
				opened = true;
				EarthEffects.add(new Pool(x, y, z, 6.0D, 0.45D, 2.0D, 0.6D, tint));
				EarthEffects.add(new EarthScenes.Blow(x, y, z, 1.0D, tint));
				EarthEffects.add(new EarthScenes.Cracks(world, 5, x, y, z, 15, 13, tint, 4));
				GuardianScreen.hit(x, y, z, 0.6D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 48), tint);
			}
			if (tick > EnderRules.RISE_OUT + 20 && tick < EnderRules.RISE_OPEN) for (int i = GuardianBits.many(6); i > 0; i--) GuardianBits.inward(x, y + 3 * S, z, 10, 0.35D, 0.06D, tint);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			// a black sun that shrinks to nothing
			double tick = tick(), s = tick < 20 ? 0.3D + 1.5D * GuardianShapes.smooth(tick / 20) : 1.8D * (1 - GuardianShapes.easeIn((tick - 20) / 12.0D));
			if (s <= 0.02D) return;
			double[][] v = GuardianDraw.view();
			double px = x - cam[0], py = y + 1.6D - cam[1], pz = z - cam[2];
			hole(t, torn(px, py, pz, v[0], v[1], s, s, 0.08D), px, py, pz, tint, 1, 0.07D);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double tick = tick();
			if (tick < 34){
				disc(t, x - cam[0], y + 1.6D - cam[1], z - cam[2], 1.7D, 5.0D * GuardianShapes.smooth(tick / 20), 18, tint, 0.7D * (1 - GuardianShapes.easeIn((tick - 24) / 10.0D)), 4.0D);
				return;
			}
			double a = GuardianShapes.clamp((tick - 32) / 6.0D) * (1 - GuardianShapes.smooth((tick - 74) / 16.0D));
			if (a > 0) GuardianDraw.wall(t, x - cam[0], y - cam[1], z - cam[2], 5.4D, 2.4D, 26, tint, 0.05D, 0.35D * a, frame() / 2);
		}

		@Override
		double dark(){
			return 0.85D * (1 - GuardianShapes.smooth((tick() - EnderRules.RISE_OPEN) / 14.0D));
		}
	}

	/** Matter that turns around a hole: arms of light in a tilted disc. */
	static void disc(Tessellator t, double x, double y, double z, double in, double out, double tilt, float[] tint, double alpha, double speed){
		double r = Math.toRadians(tilt), now = GuardianDraw.now();
		double[] a = {Math.cos(r), Math.sin(r), 0}, b = Z;
		for (int arm = 0; arm < 9; arm++){
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i <= 26; i++){
				double k = i / 26.0D, w = arm * Math.PI * 2 / 9 + now * speed - k * 3.6D, m = GuardianShapes.lerp(in, out, k), half = (0.05D + 0.14D * (out - in)) * (1 - k * 0.6D) * (0.5D + 0.5D * h(arm, 3, 1));
				double c = Math.cos(w), s = Math.sin(w);
				GuardianDraw.colour(t, tint, 0.65D * (1 - k), alpha * (1 - k) * (0.5D + 0.5D * h(arm, 1, 1)));
				t.addVertex(x + (a[0] * c + b[0] * s) * (m - half), y + (a[1] * c + b[1] * s) * (m - half), z + (a[2] * c + b[2] * s) * (m - half));
				t.addVertex(x + (a[0] * c + b[0] * s) * (m + half), y + (a[1] * c + b[1] * s) * (m + half), z + (a[2] * c + b[2] * s) * (m + half));
			}
			t.draw();
		}
	}

	/** Something runs under the ground from one pool to the other: the way he comes. */
	static final class Seam extends EarthScenes.Scene {
		private final Floor floor = new Floor();
		private final double[] d, side;
		private final double length, run;

		Seam(double x, double y, double z, double tx, double tz, double run, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			this.run = Math.max(0.1D, run);
			length = Math.max(0.1D, Math.hypot(tx - x, tz - z));
			d = new double[]{(tx - x) / length, 0, (tz - z) / length};
			side = new double[]{-d[2], 0, d[0]};
			life = this.run + 0.45D;
		}

		@Override
		boolean warns(){
			return true;
		}

		private double head(){
			return length * GuardianShapes.smooth(age() / run);
		}

		@Override
		void tick(World world){
			if (age() > run) return;
			double f = head(), px = x + d[0] * f, pz = z + d[2] * f, g = EarthShow.ground(world, px, y, pz, 4, 5);
			GuardianRock.Look look = GuardianRock.ground(world, px, g, pz);
			for (int i = GuardianBits.many(6); i > 0; i--) GuardianBits.chip(world, look, px + GuardianBits.jitter(0.8D), g + 0.2D, pz + GuardianBits.jitter(0.8D), GuardianBits.jitter(3), 4 + 4 * random(), GuardianBits.jitter(3), 0.7D, 0.08D + 0.12D * random());
			for (int i = GuardianBits.many(8); i > 0; i--) GuardianBits.streak(px, g + 0.3D, pz, d[0] * 5 + GuardianBits.jitter(3), 3 + 5 * random(), d[2] * 5 + GuardianBits.jitter(3), 0.35D, 0.06D, i % 3 == 0 ? EnderBody.PALE : tint);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double f = head(), from = length * GuardianShapes.smooth((age() - 0.45D) / run);
			floor.strip(t, cam, x, y, z, d, side, from, f, 0.55D, 0.03D, age(), INK, 0, 0.2D, 0.9D);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double f = head(), from = length * GuardianShapes.smooth((age() - 0.35D) / run);
			floor.strip(t, cam, x, y, z, d, side, from, f, 0.75D, 0.035D, age(), tint, 0.1D, 0, 0.6D);
			floor.strip(t, cam, x, y, z, d, side, from, f, 0.16D, 0.05D, age(), tint, 0.85D, 0, 1);
		}
	}

	// ---------------------------------------------------------------- claw and wings

	/** Four gashes one above another where the claw went through the air. */
	static final class Claw extends EarthScenes.Scene {
		private final double yaw, s;

		Claw(double x, double y, double z, double dx, double dz, float[] tint){
			this(x, y, z, dx, dz, tint, S);
		}

		/** s is how large the one is whose claw it is. */
		Claw(double x, double y, double z, double dx, double dz, float[] tint, double s){
			this.s = s;
			this.x = x;
			this.y = y;
			this.z = z;
			yaw = Math.atan2(dz, dx);
			this.tint = tint;
			life = 0.55D;
			for (int i = GuardianBits.many(44); i > 0; i--){
				double a = yaw + GuardianBits.jitter(1.2D);
				GuardianBits.streak(x + Math.cos(a) * 2.5D * s, y + (0.8D + 2 * random()) * s, z + Math.sin(a) * 2.5D * s, Math.cos(a) * 9 - Math.sin(a) * 7, GuardianBits.jitter(3), Math.sin(a) * 9 + Math.cos(a) * 7, 0.4D, 0.05D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			}
		}

		private void gash(Tessellator t, double[] cam, int i, double wide, float[] c, double white, double alpha){
			double k = age() / life, head = GuardianShapes.easeOut(k * 4), tail = GuardianShapes.easeIn((k - 0.2D) / 0.8D), r = (3.7D + 0.25D * (i % 2)) * s;
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int j = 0; j <= 28; j++){
				double p = GuardianShapes.lerp(tail, head, j / 28.0D), a = yaw - 1.35D + 2.7D * p, w = wide * s * Math.sin(Math.PI * j / 28.0D) * (0.5D + p), high = y + (2.9D - 0.55D * i - 1.5D * p) * s - cam[1];
				GuardianDraw.colour(t, c, white, alpha);
				t.addVertex(x + Math.cos(a) * (r - w) - cam[0], high + w * 0.5D, z + Math.sin(a) * (r - w) - cam[2]);
				t.addVertex(x + Math.cos(a) * (r + w) - cam[0], high - w * 0.5D, z + Math.sin(a) * (r + w) - cam[2]);
			}
			t.draw();
		}

		@Override
		void marks(Tessellator t, double[] cam){
			for (int i = 0; i < 4; i++) gash(t, cam, i, 0.30D, INK, 0, 0.95D);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			for (int i = 0; i < 4; i++){
				gash(t, cam, i, 0.42D, tint, 0, 0.55D);
				gash(t, cam, i, 0.09D, tint, 0.85D, 1);
			}
		}
	}

	/** A crescent as wide as his wing, black inside, that cuts through the air. */
	static final class Crescent extends EarthScenes.Scene {
		private static final double WIDE = EnderRules.WAVE_HALF / 2.5D;
		private final double[] from, d, side, up;
		private final double length, fly;
		private double over = -1;

		Crescent(double[] from, double[] to, double ticks, int number, float[] tint){
			this.from = from;
			this.tint = tint;
			x = from[0];
			y = from[1];
			z = from[2];
			d = GuardianShapes.unit(new double[]{to[0] - x, to[1] - y, to[2] - z});
			length = Math.sqrt(sq(to[0] - x) + sq(to[1] - y) + sq(to[2] - z));
			double[] level = ArcaneScenes.across(d)[0], high = GuardianShapes.cross(level, d);
			// each one leans to the side of the wing it came from
			double a = Math.toRadians(number % 2 == 0 ? 5 : -5), c = Math.cos(a), s = Math.sin(a);
			side = new double[]{level[0] * c + high[0] * s, level[1] * c + high[1] * s, level[2] * c + high[2] * s};
			up = GuardianShapes.cross(side, d);
			fly = Math.max(0.05D, ticks / 20.0D);
			life = fly + 0.35D;
		}

		boolean ended(double px, double py, double pz){
			if (over >= 0) return false;
			double far = length * Math.min(1, age() / fly);
			if (sq(from[0] + d[0] * far - px) + sq(from[1] + d[1] * far - py) + sq(from[2] + d[2] * far - pz) > 25) return false;
			over = age();
			life = age() + 0.2D;
			return true;
		}

		@Override
		boolean warns(){
			return true;
		}

		private double fade(){
			return 1 - GuardianShapes.clamp((age() - (over >= 0 ? over : fly)) / 0.2D);
		}

		private double head(){
			return length * Math.min(1, (over >= 0 ? over : age()) / fly);
		}

		@Override
		void tick(World world){
			if (fade() < 1) return;
			double far = head();
			for (int i = GuardianBits.many(9); i > 0; i--){
				double w = GuardianBits.jitter(EnderRules.WAVE_HALF);
				GuardianBits.streak(from[0] + d[0] * far + side[0] * w, from[1] + d[1] * far + side[1] * w, from[2] + d[2] * far + side[2] * w, -d[0] * 4, GuardianBits.jitter(1), -d[2] * 4, 0.35D, 0.05D, i % 3 == 0 ? EnderBody.PALE : tint);
			}
			// it is so low that it takes the skin off the ground
			for (int i = GuardianBits.many(7); i > 0; i--){
				double w = GuardianBits.jitter(EnderRules.WAVE_HALF * 0.8D), back = 2 * random(), px = from[0] + d[0] * (far - back) + side[0] * w, py = from[1] + d[1] * (far - back), pz = from[2] + d[2] * (far - back) + side[2] * w, g = EarthShow.ground(world, px, py, pz, 1, 3);
				if (py - g > 1.6D) continue;
				GuardianRock.Look look = GuardianRock.ground(world, px, g, pz);
				if (i % 2 == 0) GuardianBits.dust(px, g + 0.2D, pz, d[0] * 3 + side[0] * w * 0.5D, 1.6D, d[2] * 3 + side[2] * w * 0.5D, 0.55D, 0.55D, GuardianBits.dust(look));
				else GuardianBits.chip(world, look, px, g + 0.2D, pz, d[0] * 5 + GuardianBits.jitter(2), 3 + 3 * random(), d[2] * 5 + GuardianBits.jitter(2), 0.6D, 0.06D + 0.1D * random());
			}
		}

		private void blade(Tessellator t, double[] cam, double back, double grow, float[] c, double white, double alpha, double tail){
			double f = head() - back, half = (EnderRules.WAVE_HALF + 0.35D) * GuardianShapes.easeOut(age() / 0.12D) * grow;
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i <= 26; i++){
				double p = i / 26.0D * 2 - 1, bow = -1.5D * WIDE * p * p, thick = (1 - p * p) * (0.95D + tail) * WIDE * grow, wob = tail > 0 ? 0.35D * tail * h(frame(), i, 4) * (i % 2) : 0;
				double[] m = {from[0] + d[0] * (f + bow) + side[0] * p * half - cam[0], from[1] + d[1] * (f + bow) + side[1] * p * half - cam[1], from[2] + d[2] * (f + bow) + side[2] * p * half - cam[2]};
				GuardianDraw.colour(t, c, white, alpha);
				t.addVertex(m[0], m[1], m[2]);
				GuardianDraw.colour(t, c, white * 0.3D, tail > 0 ? 0 : alpha);
				t.addVertex(m[0] - d[0] * (thick + wob), m[1] - d[1] * (thick + wob), m[2] - d[2] * (thick + wob));
			}
			t.draw();
			if (tail > 0) return;
			// a second skin across the first, so that it is seen from the side as well
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i <= 26; i++){
				double p = i / 26.0D * 2 - 1, bow = -1.5D * WIDE * p * p, w = (1 - p * p) * 0.17D * WIDE * grow;
				double[] m = {from[0] + d[0] * (f + bow - 0.2D) + side[0] * p * half - cam[0], from[1] + d[1] * (f + bow - 0.2D) + side[1] * p * half - cam[1], from[2] + d[2] * (f + bow - 0.2D) + side[2] * p * half - cam[2]};
				GuardianDraw.colour(t, c, white, alpha);
				t.addVertex(m[0] + up[0] * w, m[1] + up[1] * w, m[2] + up[2] * w);
				t.addVertex(m[0] - up[0] * w, m[1] - up[1] * w, m[2] - up[2] * w);
			}
			t.draw();
		}

		@Override
		void marks(Tessellator t, double[] cam){
			blade(t, cam, 0, 1, INK, 0, 0.96D * fade(), 0);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double f = fade();
			blade(t, cam, 0.1D, 1.0D, tint, 0.2D, 0.75D * f, Math.min(3.4D, head() * 0.4D));
			// where it has been the air still shows it, twice, paler each time
			for (int i = 1; i < 3; i++) if (head() > 3.2D * i) blade(t, cam, 3.2D * i, 1 - 0.12D * i, tint, 0.1D, (0.34D - 0.11D * i) * f, 0.8D);
			// the edge
			for (int layer = 0; layer < 2; layer++){
				t.startDrawingQuads();
				GuardianDraw.colour(t, tint, layer == 0 ? 0 : 0.85D, (layer == 0 ? 0.6D : 1.0D) * f);
				double half = (EnderRules.WAVE_HALF + 0.35D) * GuardianShapes.easeOut(age() / 0.12D), far = head();
				double[] before = null;
				for (int i = 0; i <= 26; i++){
					double p = i / 26.0D * 2 - 1, bow = -1.5D * WIDE * p * p;
					double[] m = {from[0] + d[0] * (far + bow) + side[0] * p * half - cam[0], from[1] + d[1] * (far + bow) + side[1] * p * half - cam[1], from[2] + d[2] * (far + bow) + side[2] * p * half - cam[2]};
					double w = (layer == 0 ? 0.42D : 0.12D) * (1 - p * p * 0.8D);
					if (before != null) GuardianDraw.line(t, before, m, w, w);
					before = m;
				}
				t.draw();
			}
		}
	}

	private static double sq(double v){
		return v * v;
	}

	// ---------------------------------------------------------------- pearls

	/** A ball of the End. Marks first, then its light. */
	private static void ball(Tessellator t, double x, double y, double z, double r, float[] tint){
		double[][] v = GuardianDraw.view();
		hole(t, torn(x, y, z, v[0], v[1], r, r, 0.05D), x, y, z, tint, 1, 0.14D);
	}

	/** They gather over his wings, and each one goes when it is its turn. */
	static final class Gathered extends EarthScenes.Scene {
		private final int boss, count;

		Gathered(int boss, double x, double y, double z, int count, float[] tint){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.count = count;
			this.tint = tint;
			life = (EnderRules.PEARL_FIRST + EnderRules.PEARL_EVERY * count) / 20.0D;
		}

		private double[] place(int i){
			EntityEnderGuardian b = boss(boss);
			if (b == null || !doing(boss, BossActions.LAUNCHING)) return null;
			double[] p = at(b);
			return EnderMoves.pearl(i, count, p[0], p[1], p[2], b.bodyYaw);
		}

		private double size(int i){
			double tick = age() * 20;
			return tick >= EnderRules.PEARL_FIRST + i * EnderRules.PEARL_EVERY ? 0 : 0.66D * GuardianShapes.overshoot((tick - 2 - i * 2) / 7.0D);
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			for (int i = 0; i < count; i++){
				double[] p = place(i);
				if (p != null && size(i) > 0) for (int n = GuardianBits.many(2); n > 0; n--) GuardianBits.inward(p[0], p[1], p[2], 2.2D, 0.3D, 0.06D, tint);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			for (int i = 0; i < count; i++){
				double[] p = place(i);
				double s = size(i);
				if (p != null && s > 0.02D) ball(t, p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], s, tint);
			}
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			for (int i = 0; i < count; i++){
				double[] p = place(i);
				if (p == null || size(i) <= 0.02D) continue;
				GuardianDraw.colour(t, tint, 0.2D, 0.5D);
				GuardianDraw.sprite(t, view, p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], size(i) * 3.2D, 0);
			}
		}
	}

	static final class Pearl extends EarthScenes.Scene {
		private final double[] from, to;
		private final double fly;
		private double over = -1;

		Pearl(double[] from, double[] to, double ticks, float[] tint){
			this.from = from;
			this.to = to;
			this.tint = tint;
			x = from[0];
			y = from[1];
			z = from[2];
			fly = Math.max(0.05D, ticks / 20.0D);
			life = fly + 0.1D;
		}

		private double[] place(double age){
			double k = GuardianShapes.clamp(age / fly);
			return new double[]{GuardianShapes.lerp(from[0], to[0], k), GuardianShapes.lerp(from[1], to[1], k), GuardianShapes.lerp(from[2], to[2], k)};
		}

		boolean ended(double px, double py, double pz){
			double[] p = place(age());
			if (over >= 0 || sq(p[0] - px) + sq(p[1] - py) + sq(p[2] - pz) > 16) return false;
			over = age();
			life = 0;
			return true;
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			double[] p = place(age());
			for (int i = GuardianBits.many(5); i > 0; i--) GuardianBits.mote(p[0] + GuardianBits.jitter(0.3D), p[1] + GuardianBits.jitter(0.3D), p[2] + GuardianBits.jitter(0.3D), 0, 0, 0, 0.6D, 0.07D, i % 3 == 0 ? EnderBody.PALE : tint);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double[] p = place(age());
			ball(t, p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], 0.70D, tint);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double[] p = place(age()), q = place(age() - 0.28D), a = {p[0] - cam[0], p[1] - cam[1], p[2] - cam[2]}, b = {q[0] - cam[0], q[1] - cam[1], q[2] - cam[2]};
			if (age() < 0.05D) return;
			t.startDrawingQuads();
			GuardianDraw.beam(t, a, b, 0.76D, 0.03D, tint, 0.1D, 0.7D);
			GuardianDraw.beam(t, a, b, 0.28D, 0.0D, tint, 0.8D, 0.9D);
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double[] p = place(age());
			GuardianDraw.colour(t, tint, 0.25D, 0.6D);
			GuardianDraw.sprite(t, view, p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], 2.3D, 0);
		}
	}

	// ---------------------------------------------------------------- the black hole

	/** It hangs over his hands and pulls at everything. */
	static final class Hole extends EarthScenes.Scene {
		private final int boss;
		/** The great one, over the whole arena, or the one over his hands. */
		private final boolean great;
		private final double high, most, reach, open, stop, falls;
		private final Floor floor = new Floor();
		private double over = -1;
		private int beaten;

		Hole(int boss, double x, double y, double z, float[] tint){
			this(boss, x, y, z, tint, false);
		}

		Hole(int boss, double x, double y, double z, float[] tint, boolean great){
			this.boss = boss;
			this.great = great;
			high = great ? EnderRules.LAST_HIGH : EnderRules.HOLE_HIGH;
			most = great ? 11.0D : 3.0D;
			reach = great ? EnderRules.LAST_REACH : EnderRules.HOLE_REACH;
			open = great ? EnderRules.LAST_UP : EnderRules.HOLE_OPEN;
			stop = great ? EnderRules.LAST_BLAST : EnderRules.HOLE_STOP;
			falls = great ? EnderRules.LAST_FALLS : EnderRules.HOLE_STOP - 9;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			life = stop / 20.0D + 0.3D;
		}

		void end(){
			if (over >= 0) return;
			over = age();
			life = over + 0.25D;
		}

		private double size(){
			double tick = age() * 20, s = tick < open ? 0.35D * GuardianShapes.smooth(tick / 14.0D) : 0.35D + (great ? 0.45D + 0.55D * GuardianShapes.clamp((tick - open) / (stop - open)) : 1) * most * GuardianShapes.overshoot((tick - open) / (great ? 24.0D : 9.0D));
			double end = over >= 0 ? (age() - over) / 0.25D : (tick - stop) / 5.0D;
			// it falls into itself before it bursts
			if (over < 0) s *= 1 - (great ? 0.86D : 0.7D) * GuardianShapes.easeIn((tick - falls) / (stop - falls));
			if (great) s *= 1 - 0.16D * gulp();
			return s * (1 - GuardianShapes.easeIn(end)) * (1 + 0.03D * Math.sin(age() * 21));
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			if (over < 0 && age() > 0.5D && !doing(boss, great ? BossActions.DOMAIN : BossActions.SMASH)) end();
			double tick = age() * 20;
			if (tick < open || over >= 0) return;
			double hy = y + high;
			if (great) for (int beat = beaten + 1; beat <= tick; beat++){
				beaten = beat;
				if (!EnderRules.beat(beat)) continue;
				GuardianScreen.hit(x, hy, z, 0.55D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 48), tint);
				for (int i = GuardianBits.many(120); i > 0; i--){
					double a = random() * Math.PI * 2, r = 8 + 20 * random();
					GuardianBits.streak(x + Math.cos(a) * r, y + 0.4D + 2 * random(), z + Math.sin(a) * r, -Math.cos(a) * r * 1.6D, 3 + 5 * random(), -Math.sin(a) * r * 1.6D, 0.5D, 0.09D, i % 3 == 0 ? EnderBody.PALE : tint);
				}
			}
			for (int i = GuardianBits.many(great ? 22 : 14); i > 0; i--) GuardianBits.inward(x, hy, z, great ? 38 : 20, 0.55D, great ? 0.14D : 0.09D, i % 3 == 0 ? EnderBody.PALE : tint);
			for (int i = GuardianBits.many(great ? 9 : 4); i > 0; i--){
				// the ground comes loose and goes up
				double a = random() * Math.PI * 2, r = 2 + (great ? 26 : 16) * random(), px = x + Math.cos(a) * r, pz = z + Math.sin(a) * r, g = EarthShow.ground(world, px, y, pz, 3, 5);
				GuardianBits.chip(world, GuardianRock.ground(world, px, g, pz), px, g + 0.3D, pz, -Math.cos(a) * r * 0.9D - Math.sin(a) * 3, (great ? 34 : 21) + 2 * random(), -Math.sin(a) * r * 0.9D + Math.cos(a) * 3, great ? 1.3D : 0.8D, great ? 0.34D : 0.18D);
				GuardianBits.dust(px, g + 0.2D, pz, -Math.cos(a) * 5, 1.5D, -Math.sin(a) * 5, 0.8D, 0.5D, GuardianBits.dust(GuardianRock.ground(world, px, g, pz)));
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double s = size(), px = x - cam[0], py = y + high - cam[1], pz = z - cam[2];
			if (s < 0.03D) return;
			EnderHole.dark(t, px, py, pz, s, age(), tint, white());
		}

		/** How near it is to bursting: all of it turns white. */
		private double white(){
			return over < 0 ? GuardianShapes.smooth((age() * 20 - falls) / (stop - falls)) : 0;
		}

		/** The great one breathes in: 1 when a breath ends, then less. */
		private double gulp(){
			double tick = age() * 20, most = 0;
			for (int beat = EnderRules.LAST_PULL; beat < EnderRules.LAST_BLAST; beat++) if (EnderRules.beat(beat) && tick >= beat) most = Math.max(most, 1 - GuardianShapes.clamp((tick - beat) / 12.0D));
			return most;
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double s = size(), px = x - cam[0], py = y + high - cam[1], pz = z - cam[2], now = age();
			if (s < 0.03D) return;
			EnderHole.light(t, view, px, py, pz, s, now, tint, great, white());
			if (now * 20 < open) return;
			// what it reaches, and rings that run in
			double gy = y + 0.06D - cam[1];
			GuardianDraw.ring(t, px, gy, pz, reach - 0.15D, reach, tint, 0.3D, 0.7D, 0.7D);
			if (!great) GuardianDraw.ring(t, px, gy, pz, 0, EnderRules.HOLE_NEAR, GuardianDraw.DANGER, 0, 0.08D, 0.40D);
			for (int i = 0; i < 4; i++){
				double k = (now * 0.75D + i / 4.0D) % 1.0D, r = reach * (1 - k);
				GuardianDraw.ring(t, px, gy, pz, r, r + 0.9D, tint, 0.2D, 0.6D * Math.sin(Math.PI * k), 0);
			}
			if (great && over < 0){
				double breath = gulp(), shown = GuardianShapes.clamp((now * 20 - EnderRules.LAST_PULL) / 12.0D);
				if (breath > 0) GuardianDraw.wall(t, px, gy, pz, reach * breath, reach * breath * 0.96D, 5.0D * breath, tint, 0.4D, 0.8D * breath, frame());
				// where one is out of its reach: the shade of each pillar that stands
				for (EarthScenes.Scene other : EarthEffects.showing()){
					if (!(other instanceof Pillar) || !((Pillar)other).landed || shown <= 0) continue;
					double far = Math.max(0.1D, Math.hypot(other.x - x, other.z - z)), pulse = 0.75D + 0.25D * Math.sin(now * 9);
					double[] d = {(other.x - x) / far, 0, (other.z - z) / far}, side = {-d[2], 0, d[0]};
					double from = far + EnderRules.PILLAR_HALF, to = Math.min(EnderRules.ARENA - 1, from + 11 * shown);
					floor.strip(t, cam, x, y, z, d, side, from, to, EnderRules.SHELTER_WIDTH, 0.07D, now, SAFE, 0.2D, 0.5D * pulse, 0.12D);
					for (int e = -1; e <= 1; e += 2) floor.strip(t, cam, x + side[0] * EnderRules.SHELTER_WIDTH * e, y, z + side[2] * EnderRules.SHELTER_WIDTH * e, d, side, from, to, 0.07D, 0.08D, now, SAFE, 0.6D, pulse, 0.2D);
				}
			}
			t.startDrawingQuads();
			for (int i = 0; i < (great ? 30 : 14); i++){
				// threads of light that wind up from the ground into it
				double from = h(8, i, 2) * Math.PI * 2 + now * 0.7D, k = (now * 0.8D + h(8, i, 1)) % 1.0D;
				double[] before = null;
				for (int j = 0; j <= 9; j++){
					double q = Math.max(0, k - j * 0.028D), r = (great ? 28 : 16) * (1 - q) * (1 - q * 0.3D) + s * 0.8D * q, up = q * q * q * high, w = from + 2.6D * q * q;
					double[] at = {px + Math.cos(w) * r, gy + up, pz + Math.sin(w) * r};
					if (before != null){
						double wide = (great ? 0.11D : 0.055D) * (1 - j / 9.5D);
						GuardianDraw.colour(t, tint, 0.7D * (1 - j / 9.0D), 0.9D * Math.sin(Math.PI * k) * (1 - j / 10.0D));
						GuardianDraw.line(t, before, at, wide, wide * 0.85D);
					}
					before = at;
				}
			}
			t.draw();
		}

		@Override
		double dark(){
			return over >= 0 ? 0 : (great ? 1.0D : 0.75D) * GuardianShapes.smooth(age() * 1.2D) * (1 - GuardianShapes.smooth((age() * 20 - stop) / 6.0D));
		}
	}

	// ---------------------------------------------------------------- the largest of his moves

	/** The ground under a warning. It is drawn block by block, so that it is seen in the trenches and craters too. */
	private static final class Floor{
		private final Map<Long, Double> heights = new HashMap<Long, Double>();
		private double asked = -1;

		private double at(double x, double y, double z, double age){
			if (age - asked > 0.2D){
				asked = age;
				heights.clear();
			}
			long key = (long)MathHelper.floor_double(x) << 32 ^ MathHelper.floor_double(z) & 0xFFFFFFFFL;
			Double h = heights.get(key);
			if (h == null) heights.put(key, h = EarthShow.ground(Minecraft.getMinecraft().theWorld, x, y, z, 6, 6));
			return h;
		}

		/** From one distance to another along d, starting at x, y, z. The light goes from a0 to a1. */
		void strip(Tessellator t, double[] cam, double x, double y, double z, double[] d, double[] side, double from, double to, double half, double high, double age, float[] c, double white, double a0, double a1){
			if (to - from < 0.01D || half < 0.01D) return;
			int along = MathHelper.ceiling_double_int(to - from), across = MathHelper.ceiling_double_int(half * 2);
			t.startDrawingQuads();
			for (int i = 0; i < along; i++) for (int j = 0; j < across; j++){
				double f0 = from + (to - from) * i / along, f1 = from + (to - from) * (i + 1) / along, s0 = half * (2.0D * j / across - 1), s1 = half * (2.0D * (j + 1) / across - 1), f = (f0 + f1) / 2, s = (s0 + s1) / 2;
				double py = at(x + d[0] * f + side[0] * s, y, z + d[2] * f + side[2] * s, age) + high - cam[1];
				GuardianDraw.colour(t, c, white, a0 + (a1 - a0) * i / along);
				t.addVertex(x + d[0] * f0 + side[0] * s0 - cam[0], py, z + d[2] * f0 + side[2] * s0 - cam[2]);
				t.addVertex(x + d[0] * f0 + side[0] * s1 - cam[0], py, z + d[2] * f0 + side[2] * s1 - cam[2]);
				GuardianDraw.colour(t, c, white, a0 + (a1 - a0) * (i + 1) / along);
				t.addVertex(x + d[0] * f1 + side[0] * s1 - cam[0], py, z + d[2] * f1 + side[2] * s1 - cam[2]);
				t.addVertex(x + d[0] * f1 + side[0] * s0 - cam[0], py, z + d[2] * f1 + side[2] * s0 - cam[2]);
			}
			t.draw();
		}

		void ring(Tessellator t, double[] cam, double x, double y, double z, double inner, double outer, double high, double age, float[] c, double white, double alphaIn, double alphaOut){
			if (outer - inner < 0.01D) return;
			int n = 40, wide = MathHelper.ceiling_double_int((outer - inner) / 0.8D);
			t.startDrawingQuads();
			for (int j = 0; j < wide; j++) for (int i = 0; i < n; i++){
				double r0 = inner + (outer - inner) * j / wide, r1 = inner + (outer - inner) * (j + 1) / wide, a0 = Math.PI * 2 * i / n, a1 = Math.PI * 2 * (i + 1) / n, r = (r0 + r1) / 2, a = (a0 + a1) / 2;
				double px = x - cam[0], py = at(x + Math.cos(a) * r, y, z + Math.sin(a) * r, age) + high - cam[1], pz = z - cam[2];
				GuardianDraw.colour(t, c, white, alphaIn + (alphaOut - alphaIn) * j / wide);
				t.addVertex(px + Math.cos(a0) * r0, py, pz + Math.sin(a0) * r0);
				t.addVertex(px + Math.cos(a1) * r0, py, pz + Math.sin(a1) * r0);
				GuardianDraw.colour(t, c, white, alphaIn + (alphaOut - alphaIn) * (j + 1) / wide);
				t.addVertex(px + Math.cos(a1) * r1, py, pz + Math.sin(a1) * r1);
				t.addVertex(px + Math.cos(a0) * r1, py, pz + Math.sin(a0) * r1);
			}
			t.draw();
		}
	}

	/** A claw as long as the arena: a line on the ground, and then the world is open along it. */
	static final class Gash extends EarthScenes.Scene {
		private final Floor floor = new Floor();
		private final double[] d, side;
		private final double warn;
		private final int seed;
		private boolean cut;

		Gash(int seed, double x, double y, double z, double dx, double dz, double warn, float[] tint){
			this.seed = seed;
			this.x = x;
			this.y = y;
			this.z = z;
			this.warn = warn / 20.0D;
			this.tint = tint;
			d = new double[]{dx, 0, dz};
			side = new double[]{-dz, 0, dx};
			life = this.warn + 0.85D;
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			if (age() < warn) return;
			if (!cut){
				cut = true;
				GuardianScreen.hit(x, y + 1, z, 0.5D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 40), tint);
				for (int i = GuardianBits.many(60); i > 0; i--){
					double f = GuardianBits.jitter(EnderRules.GASH_HALF), px = x + d[0] * f, pz = z + d[2] * f, g = EarthShow.ground(world, px, y, pz, 2, 4), s = GuardianBits.jitter(5);
					GuardianBits.chip(world, GuardianRock.ground(world, px, g, pz), px, g + 0.3D, pz, side[0] * s, 7 + 7 * random(), side[2] * s, 1.1D, 0.12D + 0.2D * random());
					GuardianBits.dust(px, g + 0.3D, pz, side[0] * s, 2, side[2] * s, 0.9D, 1.0D, GuardianBits.dust(GuardianRock.ground(world, px, g, pz)));
				}
			}
			for (int i = GuardianBits.many(14); i > 0; i--){
				double f = GuardianBits.jitter(EnderRules.GASH_HALF);
				GuardianBits.streak(x + d[0] * f, y + 1, z + d[2] * f, d[0] * 6, 9 + 8 * random(), d[2] * 6, 0.5D, 0.08D, i % 3 == 0 ? EnderBody.PALE : tint);
			}
		}

		private void strip(Tessellator t, double[] cam, double from, double to, double half, double high, float[] c, double white, double alpha){
			floor.strip(t, cam, x, y, z, d, side, from, to, half, high, age(), c, white, alpha, alpha);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double half = EnderRules.GASH_HALF, w = EnderRules.GASH_WIDTH;
			if (age() < warn){
				strip(t, cam, -half, -half + 2 * half * GuardianShapes.easeOut(age() / 0.3D), w, 0.03D, INK, 0, 0.6D);
				return;
			}
			double p = (age() - warn) / 0.85D, open = GuardianShapes.easeOut(p * 7) * (1 - GuardianShapes.easeIn(p));
			if (open <= 0.02D) return;
			// open on the ground, and as a torn curtain over it
			int n = 30;
			double[][] flat = new double[n * 2][], tall = new double[n * 2][];
			double run = GuardianShapes.easeOut(p * 6);
			for (int i = 0; i < n * 2; i++){
				double q = (i < n ? i / (double)n : 2 - i / (double)n) * 2 - 1, f = half * run * q, bow = 1 - q * q, rough = 0.72D + 0.28D * h(frame() + seed, i, 1), s = (i < n ? 1 : -1) * w * open * bow * rough;
				flat[i] = new double[]{x + d[0] * f + side[0] * s - cam[0], y + 0.05D - cam[1], z + d[2] * f + side[2] * s - cam[2]};
				tall[i] = new double[]{x + d[0] * f - cam[0], y - cam[1] + (i < n ? 0.02D : 13.0D * open * bow * rough), z + d[2] * f - cam[2]};
			}
			hole(t, flat, x - cam[0], y + 0.05D - cam[1], z - cam[2], tint, 1, 0.10D);
			hole(t, tall, x - cam[0], y + 2.4D * open - cam[1], z - cam[2], tint, 0.9D, 0.07D);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double half = EnderRules.GASH_HALF, w = EnderRules.GASH_WIDTH;
			if (age() >= warn) return;
			double k = age() / warn, shown = -half + 2 * half * GuardianShapes.easeOut(age() / 0.3D);
			strip(t, cam, -half, shown, w, 0.04D, tint, 0, 0.14D + 0.16D * k);
			strip(t, cam, -half, shown, w * k, 0.045D, GuardianDraw.DANGER, 0.1D, 0.45D);
			for (int s = -1; s <= 1; s += 2) floor.strip(t, cam, x + side[0] * w * s, y, z + side[2] * w * s, d, side, -half, shown, 0.07D, 0.06D, age(), tint, 0.6D, 0.95D, 0.95D);
		}
	}

	/** A pillar of the End, crystal and all. It falls, it stands for a while, and it breaks. */
	static final class Pillar extends EarthScenes.Scene {
		private static final double HALF = EnderRules.PILLAR_HALF, TALL = HALF / 1.3D;
		private static final int PIECES = 6;
		private final Floor floor = new Floor();
		private final double falls, stands;
		private final int seed;
		private boolean landed, broken;

		Pillar(int seed, double x, double y, double z, double falls, double stands, float[] tint){
			this.seed = seed;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			this.falls = falls / 20.0D;
			this.stands = stands / 20.0D;
			life = this.falls + this.stands + 0.05D;
		}

		@Override
		boolean warns(){
			return true;
		}

		/** How high over the ground its foot is: it only comes into view in the last part. */
		private double height(){
			double k = GuardianShapes.clamp((age() - falls + 0.45D) / 0.45D);
			return 70 * (1 - k * k) - 0.8D * TALL * GuardianShapes.clamp((age() - falls) / 0.08D);
		}

		@Override
		void tick(World world){
			if (!landed && age() >= falls){
				landed = true;
				GuardianBits.burst(world, x, y, z, 1.3D, tint);
				EarthEffects.add(new EarthScenes.Blow(x, y, z, 1.25D, tint));
				EarthEffects.add(new EarthScenes.Cracks(world, seed, x, y, z, 9, 10, tint, 3));
				GuardianScreen.hit(x, y + 1, z, 0.5D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 26), tint);
			}
			if (!broken && age() >= falls + stands - 0.05D){
				broken = true;
				GuardianRock.Look look = look(world);
				for (int i = GuardianBits.many(40); i > 0; i--) GuardianBits.chip(world, look, x + GuardianBits.jitter(HALF), y + 14 * TALL * random(), z + GuardianBits.jitter(HALF), GuardianBits.jitter(6), 4 * random(), GuardianBits.jitter(6), 1.3D, 0.2D + 0.35D * random());
				EarthEffects.add(new ArcaneScenes.Shards(x, y + 14.5D * TALL, z, 0.6D, 30, 9, 0.4D, 1.0D, tint));
			}
			if (!landed && age() > falls - 0.45D) for (int i = GuardianBits.many(8); i > 0; i--) GuardianBits.streak(x + GuardianBits.jitter(HALF), y + height() + 14 * TALL * random(), z + GuardianBits.jitter(HALF), 0, 6, 0, 0.5D, 0.09D, i % 3 == 0 ? EnderBody.PALE : tint);
		}

		private static GuardianRock.Look look(World world){
			GuardianRock.Look look = new GuardianRock.Look();
			look.block = net.minecraft.init.Blocks.obsidian;
			// never quite black
			look.light = 11 << 20 | 11 << 4;
			return look;
		}

		@Override
		void stones(Tessellator t, double[] cam){
			if (age() < falls - 0.45D || broken) return;
			GuardianRock.Look look = look(Minecraft.getMinecraft().theWorld);
			double h = height();
			for (int i = 0; i < PIECES; i++){
				double s = HALF * (1.04D - 0.06D * i + 0.10D * h(seed, i, 1));
				GuardianRock.cube(t, GuardianShapes.turned(GuardianShapes.at(x - cam[0], y + h + HALF * (2 * i + 1) * 0.92D - cam[1], z - cam[2]), 1, 14 * (h(seed, i, 2) - 0.5D) + seed % 90), s, HALF, s, look, true);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			// its shadow gathers before it is seen
			if (age() < falls) floor.ring(t, cam, x, y, z, 0, EnderRules.PILLAR_RADIUS * GuardianShapes.easeOut(age() / 0.3D), 0.04D, age(), INK, 0, 0.75D, 0.45D);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double r = EnderRules.PILLAR_RADIUS, k = GuardianShapes.clamp(age() / falls), px = x - cam[0], py = y + 0.06D - cam[1], pz = z - cam[2];
			if (age() < falls){
				floor.ring(t, cam, x, y, z, r - 0.14D, r, 0.06D, age(), tint, 0.5D, 0.95D, 0.95D);
				floor.ring(t, cam, x, y, z, 0, r * k, 0.05D, age(), GuardianDraw.DANGER, 0.1D, 0.15D, 0.6D);
				t.startDrawingQuads();
				GuardianDraw.beam(t, new double[]{px, py, pz}, new double[]{px, py + 60, pz}, 0.08D + 0.4D * k, 1.0D * k, tint, 0.3D, 0.35D * k);
				t.draw();
				return;
			}
			// light runs up its edges while it stands
			t.startDrawingQuads();
			for (int i = 0; i < 4; i++){
				double a = Math.toRadians(45 + 90 * i - seed % 90), ox = px + Math.cos(a) * HALF * 1.46D, oz = pz + Math.sin(a) * HALF * 1.46D, f = (age() * 0.8D + i * 0.25D) % 1.0D * 12 * TALL;
				GuardianDraw.colour(t, tint, 0.5D, 0.9D);
				GuardianDraw.line(t, new double[]{ox, py + f, oz}, new double[]{ox, py + Math.min(13.5D * TALL, f + 5), oz}, 0.03D, 0.12D);
			}
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			if (age() < falls - 0.45D || broken) return;
			GuardianDraw.colour(t, tint, 0.35D, 0.9D);
			GuardianDraw.sprite(t, view, x - cam[0], y + height() + 15.4D * TALL - cam[1], z - cam[2], (3.4D + 0.4D * Math.sin(age() * 9)) * TALL, 0);
		}
	}

	/** The great hole falls in and everything it held goes out over the arena. */
	static final class Blast extends EarthScenes.Scene {
		Blast(double x, double y, double z, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			life = 2.1D;
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = GuardianShapes.easeOut(age() / 0.5D), a = 1 - GuardianShapes.smooth((age() - 0.35D) / 0.9D), r = 28 * k;
			if (a > 0) hole(t, torn(x - cam[0], y + 0.08D - cam[1], z - cam[2], X, Z, r, r, 0.10D), x - cam[0], y + 0.08D - cam[1], z - cam[2], tint, a, 0.05D);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double px = x - cam[0], py = y - cam[1], pz = z - cam[2];
			for (int i = 0; i < 5; i++){
				double k = (age() - i * 0.09D) / 0.8D;
				if (k <= 0 || k >= 1) continue;
				double r = 36 * GuardianShapes.easeOut(k);
				GuardianDraw.wall(t, px, py, pz, r, r * 1.08D, (24 - 3 * i) * (1 - 0.5D * k), i % 2 == 0 ? tint : EnderBody.PALE, 0.3D, 0.75D * (1 - k), frame() + i);
				GuardianDraw.ring(t, px, py + 0.1D, pz, r * 0.8D, r, tint, 0.5D, 0, 1 - k);
			}
			EnderHole.dome(t, px, py, pz, 34 * GuardianShapes.easeOut(age() / 0.7D), tint, 1 - GuardianShapes.smooth((age() - 0.1D) / 0.9D), frame());
			double a = 1 - GuardianShapes.smooth(age() / 1.3D);
			if (a <= 0) return;
			t.startDrawingQuads();
			GuardianDraw.beam(t, new double[]{px, py, pz}, new double[]{px, py + 90, pz}, 10.0D * a, 7.0D * a, tint, 0.2D, 0.5D * a);
			GuardianDraw.beam(t, new double[]{px, py, pz}, new double[]{px, py + 90, pz}, 4.0D * a, 2.8D * a, tint, 0.9D, a);
			t.draw();
		}

		@Override
		double dark(){
			return GuardianShapes.clamp(1 - age() / 1.2D);
		}
	}

	// ---------------------------------------------------------------- roar, cocoon, rush

	/** What the roar does to the air near the ground: walls of it, one behind another. */
	static final class Roar extends EarthScenes.Scene {
		Roar(double x, double y, double z, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			life = 1.1D;
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			for (int i = 0; i < 4; i++){
				double k = (age() - i * 0.14D) / 0.62D;
				if (k <= 0 || k >= 1) continue;
				double r = (EnderRules.ROAR_REACH + 1) * GuardianShapes.easeOut(k);
				GuardianDraw.ring(t, x - cam[0], y + 0.07D - cam[1], z - cam[2], r * 0.75D, r, tint, 0.3D, 0, 0.8D * (1 - k));
				GuardianDraw.wall(t, x - cam[0], y - cam[1], z - cam[2], r, r * 1.05D, 3.2D * (1 - 0.4D * k), tint, 0.25D, 0.5D * (1 - k), frame() + i);
			}
		}

		@Override
		double dark(){
			return 0.6D * (1 - age() / life);
		}
	}

	/** Rings that lock around his closed wings: magic comes back from them. */
	static final class Cocoon extends EarthScenes.Scene {
		private final int boss;
		private double over = -1;

		Cocoon(int boss, double x, double y, double z, float[] tint){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			life = EnderRules.COCOON_BURST / 20.0D + 0.1D;
		}

		void end(){
			if (over >= 0) return;
			over = age();
			life = over + 0.2D;
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			if (over < 0 && age() > 0.3D && !doing(boss, BossActions.SHIELD_BASH)) end();
			for (int i = GuardianBits.many(5); i > 0; i--) GuardianBits.inward(x, y + 2.4D * S, z, 8, 0.4D, 0.06D, i % 3 == 0 ? EnderBody.PALE : tint);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double tick = age() * 20, k = GuardianShapes.overshoot((tick - EnderRules.COCOON_FROM) / 6.0D), a = over >= 0 ? 1 - (age() - over) / 0.2D : 1, shut = GuardianShapes.clamp((tick - EnderRules.COCOON_FROM) / (EnderRules.COCOON_BURST - EnderRules.COCOON_FROM));
			if (tick < EnderRules.COCOON_FROM || a <= 0) return;
			double cx = x - cam[0], cy = y + 2.3D * S - cam[1], cz = z - cam[2];
			// what it will reach when it opens
			GuardianDraw.ring(t, cx, y + 0.06D - cam[1], cz, 0, EnderRules.COCOON_RADIUS * shut, tint, 0, 0.03D, 0.30D * a);
			GuardianDraw.ring(t, cx, y + 0.07D - cam[1], cz, EnderRules.COCOON_RADIUS - 0.12D, EnderRules.COCOON_RADIUS, tint, 0.4D, 0.8D * a, 0.8D * a);
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double tick = age() * 20, k = GuardianShapes.overshoot((tick - EnderRules.COCOON_FROM) / 6.0D), a = over >= 0 ? 1 - (age() - over) / 0.2D : 1, turn = age() * 3;
			if (tick < EnderRules.COCOON_FROM || a <= 0) return;
			ArcaneScenes.bind(ArcaneScenes.RING);
			for (int i = 0; i < 3; i++){
				double p = Math.toRadians(24 + i * 60 + age() * 30), c = Math.cos(p), s = Math.sin(p), l = Math.toRadians(20 * (i - 1));
				double[] u = {c, Math.sin(l), s}, v = {-s * Math.sin(l), Math.cos(l), c * Math.sin(l)};
				if (i == 2){
					u = X;
					v = Z;
				}
				ArcaneScenes.seal(t, x - cam[0], y + 2.3D * S - cam[1], z - cam[2], u, v, 2.75D * S * k, i % 2 == 0 ? turn : -turn, tint, 0.2D, 0.8D * a);
			}
			ArcaneScenes.bind(GuardianDraw.SEAL);
		}
	}

	/** Where he will pass, and the wound he leaves in the air when he has. */
	static final class Lane extends EarthScenes.Scene {
		final int boss;
		private final Floor floor = new Floor();
		private final double[] from, to, d, side;
		private final double warn, pass, length;
		private boolean gone;

		Lane(int boss, double[] from, double[] to, double warn, double pass, float[] tint){
			this.boss = boss;
			this.from = from;
			this.to = to;
			this.warn = warn / 20.0D;
			this.pass = pass / 20.0D;
			this.tint = tint;
			x = (from[0] + to[0]) / 2;
			y = from[1];
			z = (from[2] + to[2]) / 2;
			length = Math.max(0.1D, Math.hypot(to[0] - from[0], to[2] - from[2]));
			d = new double[]{(to[0] - from[0]) / length, 0, (to[2] - from[2]) / length};
			side = new double[]{-d[2], 0, d[0]};
			life = this.warn + this.pass + 0.9D;
		}

		/** Along the lane: 0..1 while he is on it, otherwise nothing is to be seen of him. */
		double on(){
			return (age() - warn) / pass;
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			double k = on();
			if (!gone && k >= 0){
				gone = true;
				EarthEffects.add(new Slit(from[0], from[1] + 2 * S, from[2], 3.4D * S, 1.5D * S, 0.7D, tint));
				EarthEffects.add(new Slit(to[0], to[1] + 2 * S, to[2], 3.4D * S, 1.5D * S, 0.9D, tint));
				GuardianScreen.hit(x, y + 1, z, 0.75D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 40), tint);
			}
			if (k < 0 || k > 1.2D) return;
			for (int i = GuardianBits.many(44); i > 0; i--){
				double p = GuardianShapes.clamp(k) - 0.25D * random(), s = GuardianBits.jitter(EnderRules.RUSH_WIDTH), px = from[0] + d[0] * length * p + side[0] * s, pz = from[2] + d[2] * length * p + side[2] * s;
				if (i % 3 == 0) GuardianBits.dust(px, y + 0.3D, pz, side[0] * s * 3, 1.5D, side[2] * s * 3, 0.7D, 0.7D, GuardianBits.dust(GuardianRock.ground(world, px, y, pz)));
				else GuardianBits.streak(px, y + 3 * S * random(), pz, d[0] * 14, GuardianBits.jitter(2), d[2] * 14, 0.45D, 0.06D, i % 2 == 0 ? EnderBody.PALE : tint);
			}
		}

		private void strip(Tessellator t, double[] cam, double from, double to, double half, double high, float[] c, double white, double a0, double a1){
			floor.strip(t, cam, this.from[0], y, this.from[2], d, side, from, to, half, high, age(), c, white, a0, a1);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = GuardianShapes.easeOut(age() / 0.25D);
			if (on() < 0) strip(t, cam, 0, length * k, EnderRules.RUSH_WIDTH, 0.03D, INK, 0, 0.72D, 0.72D);
			else {
				// the wound: long, narrow, open for a moment
				double p = (age() - warn) / 0.75D, open = GuardianShapes.easeOut(p * 5) * (1 - GuardianShapes.easeIn(p)), far = length * GuardianShapes.clamp(on());
				if (open <= 0.02D || far < 0.5D) return;
				int n = 24;
				double[][] loop = new double[n * 2][];
				for (int i = 0; i < n * 2; i++){
					double q = i < n ? i / (double)n : 2 - i / (double)n, e = q * 2 - 1, w = (i < n ? 1 : -1) * 1.15D * open * (1 - e * e) * (0.7D + 0.3D * h(frame(), i, 1)), f = far * q;
					loop[i] = new double[]{from[0] + d[0] * f - cam[0], y + 1.7D * S + w - cam[1], from[2] + d[2] * f - cam[2]};
				}
				double m = far / 2;
				hole(t, loop, from[0] + d[0] * m - cam[0], y + 1.7D * S - cam[1], from[2] + d[2] * m - cam[2], tint, 1, 0.12D);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double shown = length * GuardianShapes.easeOut(age() / 0.25D), w = EnderRules.RUSH_WIDTH;
			if (on() >= 0){
				double p = (age() - warn) / 0.5D;
				if (p < 1) strip(t, cam, 0, length * GuardianShapes.clamp(on()), w * (1 - p), 0.05D, tint, 0.5D, 0.4D * (1 - p), 0.9D * (1 - p));
				return;
			}
			double k = age() / warn;
			strip(t, cam, 0, shown, w, 0.04D, tint, 0, 0.10D + 0.2D * k, 0.10D + 0.2D * k);
			strip(t, cam, 0, shown * k, w, 0.045D, GuardianDraw.DANGER, 0.1D, 0.10D, 0.35D);
			// its edges, and arrows that run the way he will come
			for (int s = -1; s <= 1; s += 2) floor.strip(t, cam, from[0] + side[0] * w * s, y, from[2] + side[2] * w * s, d, side, 0, shown, 0.05D, 0.06D, age(), tint, 0.6D, 0.95D, 0.95D);
			t.startDrawingQuads();
			for (double f = (age() * 14) % 4.5D; f < shown - 1; f += 4.5D){
				double[] tip = {from[0] + d[0] * (f + 1.1D) - cam[0], floor.at(from[0] + d[0] * (f + 0.6D), y, from[2] + d[2] * (f + 0.6D), age()) + 0.06D - cam[1], from[2] + d[2] * (f + 1.1D) - cam[2]};
				GuardianDraw.colour(t, tint, 0.5D, 0.8D);
				for (int s = -1; s <= 1; s += 2) GuardianDraw.line(t, tip, new double[]{tip[0] - d[0] * 1.8D + side[0] * s * 1.8D, tip[1], tip[2] - d[2] * 1.8D + side[2] * s * 1.8D}, 0.20D, 0.04D);
			}
			t.draw();
		}
	}

	/** Where he is on his way through a lane, x, y, z and the way he looks, or null when he is not to be seen. */
	static double[] passing(int boss){
		List<EarthScenes.Scene> all = EarthEffects.showing();
		for (int i = all.size() - 1; i >= 0; i--){
			if (!(all.get(i) instanceof Lane) || ((Lane)all.get(i)).boss != boss) continue;
			Lane l = (Lane)all.get(i);
			double k = l.on();
			if (k < 0 || k > 1) return null;
			return new double[]{GuardianShapes.lerp(l.from[0], l.to[0], k), l.y, GuardianShapes.lerp(l.from[2], l.to[2], k), Math.toDegrees(Math.atan2(l.d[2], l.d[0])) - 90};
		}
		return null;
	}

	// ---------------------------------------------------------------- the Hands of the Dead

	/** A pool under someone's feet, and the arms that come out of it and close. */
	static final class Hands extends EarthScenes.Scene {
		private final Floor floor = new Floor();
		private final double r, close;
		private final int seed;
		private boolean shut;

		Hands(int seed, double x, double y, double z, double r, double ticks, float[] tint){
			this.seed = seed;
			this.x = x;
			this.y = y;
			this.z = z;
			this.r = r;
			this.tint = tint;
			close = ticks / 20.0D;
			life = close + 0.9D;
		}

		private double wide(){
			return r * GuardianShapes.easeOut(age() / 0.35D) * (1 - GuardianShapes.easeIn((age() - close - 0.55D) / 0.35D));
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			if (!shut && age() >= close){
				shut = true;
				EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.12D * r, tint));
				GuardianScreen.hit(x, y, z, 0.3D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 24), tint);
			}
			for (int i = GuardianBits.many(3); i > 0; i--){
				double a = random() * Math.PI * 2, w = wide() * Math.sqrt(random());
				GuardianBits.mote(x + Math.cos(a) * w, y + 0.1D, z + Math.sin(a) * w, 0, 1.5D, 0, 0.7D, 0.05D, tint);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double w = wide(), px = x - cam[0], py = y + 0.04D - cam[1], pz = z - cam[2];
			if (w < 0.05D) return;
			hole(t, torn(px, py, pz, X, Z, w, w, 0.14D), px, py, pz, tint, 1, 0.05D);
			t.startDrawingQuads();
			arms(t, cam, 0.055D, INK, 0, 1);
			t.draw();
			t.startDrawingQuads();
			arms(t, cam, 0, EnderBody.PALE, 0, 0.95D);
			t.draw();
		}

		/** Bones from the camera: forearm, palm, and four bent fingers for each hand. */
		private void arms(Tessellator t, double[] cam, double grow, float[] c, double white, double alpha){
			double rise = GuardianShapes.easeOut((age() - close * 0.35D) / (close * 0.65D)) * (1 - GuardianShapes.easeIn((age() - close - 0.4D) / 0.35D)), grab = GuardianShapes.easeOut((age() - close) / 0.1D), big = r / 2.6D;
			if (rise <= 0.02D) return;
			for (int i = 0; i < 9; i++){
				double a = Math.PI * 2 * (i + 0.6D * h(seed, i, 1)) / 9, far = r * (0.55D + 0.35D * h(seed, i, 2)), tall = (0.9D + 0.75D * h(seed, i, 3)) * rise * big, in = (0.15D + 0.75D * grab) * 0.7D * big, sway = 0.13D * big * Math.sin(age() * 11 + i * 2) * (1 - grab);
				double ca = Math.cos(a), sa = Math.sin(a), bx = x + ca * far - cam[0], by = y - cam[1], bz = z + sa * far - cam[2];
				double[] foot = {bx, by, bz}, wrist = {bx - ca * in * 0.6D - sa * sway, by + tall, bz - sa * in * 0.6D + ca * sway}, palm = {wrist[0] - ca * in * 0.25D, wrist[1] + 0.20D * rise * big, wrist[2] - sa * in * 0.25D};
				double shade = 0.75D + 0.25D * h(seed, i, 5);
				t.setColorRGBA_F((float)(c[0] * shade * 0.85D), (float)(c[1] * shade * 0.85D), (float)(c[2] * shade * 0.85D), (float)alpha);
				GuardianDraw.line(t, foot, wrist, 0.075D * big + grow, 0.05D * big + grow);
				GuardianDraw.line(t, wrist, palm, 0.09D * big + grow, 0.13D * big + grow);
				for (int f = 0; f < 4; f++){
					double s = (f - 1.5D) * 0.085D * big, spread = (f - 1.5D) * 0.10D * (1 - 0.7D * grab) * big;
					double[] root = {palm[0] - sa * s, palm[1], palm[2] + ca * s}, joint = {root[0] - sa * spread - ca * 0.10D * big, root[1] + (0.22D - 0.08D * grab) * rise * big, root[2] + ca * spread - sa * 0.10D * big}, tip = {joint[0] - ca * (0.10D + 0.12D * grab) * big, joint[1] + (0.16D - 0.30D * grab) * rise * big, joint[2] - sa * (0.10D + 0.12D * grab) * big};
					GuardianDraw.line(t, root, joint, 0.032D * big + grow, 0.028D * big + grow);
					GuardianDraw.line(t, joint, tip, 0.028D * big + grow, 0.004D * big + grow);
				}
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = GuardianShapes.clamp(age() / close), w = wide(), px = x - cam[0], py = y + 0.05D - cam[1], pz = z - cam[2];
			if (w < 0.05D) return;
			GuardianDraw.wall(t, px, py, pz, w, w, 0.4D + 0.7D * k, tint, 0.1D, 0.45D, frame());
			if (age() < close) {
				floor.ring(t, cam, x, y, z, w * (1 - k), w * (1 - k) + 0.12D, 0.05D, age(), GuardianDraw.DANGER, 0.3D, 0.9D, 0.9D);
				floor.ring(t, cam, x, y, z, w - 0.12D, w, 0.05D, age(), tint, 0.5D, 0.9D, 0.9D);
			}
			t.startDrawingQuads();
			arms(t, cam, 0.10D, tint, 0, 0.25D);
			t.draw();
		}
	}

	// ---------------------------------------------------------------- the Eye of the End

	/** The sky opens like an eyelid. Whoever still looks when the pupil is narrow is struck. */
	static final class Eye extends EarthScenes.Scene {
		static final double WIDE = 3.6D;
		private final double open;
		private double over = -1;
		private boolean met;

		Eye(double x, double y, double z, double ticks, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			open = ticks / 20.0D;
			life = open + 0.5D;
		}

		void gaze(boolean met){
			over = age();
			this.met = met;
			life = over + 0.45D;
		}

		void end(){
			over = age();
			life = over;
		}

		private double lid(){
			double k = GuardianShapes.overshoot((age() - 0.15D) / 0.4D);
			return over >= 0 ? 1.15D * (1 - GuardianShapes.easeIn((age() - over - 0.12D) / 0.28D)) : age() < 0.15D ? 0 : k * (h(frame() / 2, 1, 1) > 0.94D ? 0.7D : 1);
		}

		/** Its own right and up: it looks at whoever looks. */
		private double[][] plane(double[] cam){
			double[] d = GuardianShapes.unit(new double[]{cam[0] - x, cam[1] - y, cam[2] - z});
			double[][] a = ArcaneScenes.across(d);
			return new double[][]{a[0], a[1], d};
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			for (int i = GuardianBits.many(8); i > 0; i--) GuardianBits.inward(x, y, z, 15, 0.5D, 0.08D, i % 3 == 0 ? EnderBody.PALE : tint);
		}

		private double[] spot(double[][] p, double px, double py, double pz, double u, double v, double ahead){
			u *= EnderRules.EYE_SIZE;
			v *= EnderRules.EYE_SIZE;
			ahead *= EnderRules.EYE_SIZE;
			return new double[]{px + p[0][0] * u + p[1][0] * v + p[2][0] * ahead, py + p[0][1] * u + p[1][1] * v + p[2][1] * ahead, pz + p[0][2] * u + p[1][2] * v + p[2][2] * ahead};
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double l = lid(), px = x - cam[0], py = y - cam[1], pz = z - cam[2];
			if (l < 0.02D) return;
			double[][] p = plane(cam);
			int n = 26;
			double[][] loop = new double[n * 2][];
			for (int i = 0; i < n * 2; i++){
				double q = (i < n ? i / (double)n : 2 - i / (double)n) * 2 - 1, w = (i < n ? 1 : -1) * 1.75D * l * Math.pow(1 - q * q, 0.8D);
				loop[i] = spot(p, px, py, pz, q * WIDE, w, 0);
			}
			hole(t, loop, px, py, pz, tint, 1, 0.09D);
			// the iris, dark, then a pupil that narrows as it makes up its mind
			double r = Math.min(1.45D, 1.6D * l);
			t.startDrawing(GL11.GL_TRIANGLE_FAN);
			GuardianDraw.colour(t, INK, 0, 0.9D);
			double[] c = spot(p, px, py, pz, 0, 0, 0.03D);
			t.addVertex(c[0], c[1], c[2]);
			for (int i = 0; i <= 40; i++){
				double a = Math.PI * 2 * i / 40;
				double[] q = spot(p, px, py, pz, Math.cos(a) * r, Math.sin(a) * r, 0.03D);
				t.addVertex(q[0], q[1], q[2]);
			}
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double l = lid(), px = x - cam[0], py = y - cam[1], pz = z - cam[2], k = GuardianShapes.clamp(age() / open), flash = over >= 0 ? 1 - GuardianShapes.clamp((age() - over) / 0.4D) : 0;
			double[][] p = plane(cam);
			if (l > 0.02D){
				double r = Math.min(1.45D, 1.6D * l), slit = GuardianShapes.lerp(0.75D, 0.12D, GuardianShapes.smooth(k * 1.1D));
				for (int i = 0; i < 40; i++){
					// fibres of the iris
					double a = Math.PI * 2 * (i + 0.5D * h(4, i, 1)) / 40 + age() * 0.4D, in = 0.42D + 0.25D * h(4, i, 2);
					t.startDrawing(GL11.GL_TRIANGLES);
					GuardianDraw.colour(t, k > 0.7D ? GuardianDraw.mix(tint, GuardianDraw.WHITE, (k - 0.7D) * 1.5D) : tint, 0.2D, 0.9D);
					double[] a0 = spot(p, px, py, pz, Math.cos(a - 0.07D) * r, Math.sin(a - 0.07D) * r, 0.05D), a1 = spot(p, px, py, pz, Math.cos(a + 0.07D) * r, Math.sin(a + 0.07D) * r, 0.05D), a2 = spot(p, px, py, pz, Math.cos(a) * r * in, Math.sin(a) * r * in, 0.05D);
					t.addVertex(a0[0], a0[1], a0[2]);
					t.addVertex(a1[0], a1[1], a1[2]);
					t.addVertex(a2[0], a2[1], a2[2]);
					t.draw();
				}
				for (int layer = 0; layer < 2; layer++){
					t.startDrawing(GL11.GL_TRIANGLE_STRIP);
					GuardianDraw.colour(t, tint, layer == 0 ? 0.3D : 1, layer == 0 ? 0.6D : 1);
					for (int i = 0; i <= 16; i++){
						double q = i / 16.0D * 2 - 1, w = (slit + (layer == 0 ? 0.10D : 0)) * (1 - q * q) * r * 0.8D;
						double[] a = spot(p, px, py, pz, -w, q * r * 0.92D, 0.07D), b = spot(p, px, py, pz, w, q * r * 0.92D, 0.07D);
						t.addVertex(a[0], a[1], a[2]);
						t.addVertex(b[0], b[1], b[2]);
					}
					t.draw();
				}
			}
			// how long one still has to look away: a ring that closes on it
			if (over < 0){
				double m = 5.6D - 3.4D * k;
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int i = 0; i <= 48; i++){
					double a = Math.PI * 2 * i / 48;
					for (int e = 0; e < 2; e++){
						double[] q = spot(p, px, py, pz, Math.cos(a) * (m + 0.09D * e), Math.sin(a) * (m + 0.09D * e), 0);
						GuardianDraw.colour(t, k > 0.65D ? GuardianDraw.DANGER : tint, 0.4D, 0.8D);
						t.addVertex(q[0], q[1], q[2]);
					}
				}
				t.draw();
			}
			if (flash <= 0) return;
			t.startDrawingQuads();
			for (int i = 0; i < 26; i++){
				double a = Math.PI * 2 * (i + h(9, i, 1)) / 26, far = (5 + 9 * h(9, i, 2)) * GuardianShapes.easeOut((age() - over) / 0.15D);
				GuardianDraw.beam(t, spot(p, px, py, pz, Math.cos(a) * 0.4D, Math.sin(a) * 0.4D, 0.1D), spot(p, px, py, pz, Math.cos(a) * far, Math.sin(a) * far, 1.5D), 0.18D, 1.2D, tint, met ? 0.8D : 0.4D, 0.8D * flash);
			}
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			if (over < 0) return;
			double k = GuardianShapes.clamp((age() - over) / 0.35D);
			GuardianDraw.colour(t, tint, 0.8D, 1 - k);
			GuardianDraw.sprite(t, view, x - cam[0], y - cam[1], z - cam[2], 20 * (0.4D + 0.6D * GuardianShapes.easeOut(k * 2)), 0.4D);
		}

		@Override
		double dark(){
			return 0.8D * GuardianShapes.clamp(age() * 3) * (over >= 0 ? 1 - GuardianShapes.clamp((age() - over) / 0.4D) : 1);
		}
	}

	// ---------------------------------------------------------------- what he remembers, and his end

	/** A ring in the colour of what struck him: it closes around his heart, and he knows it. */
	static final class Memory extends EarthScenes.Scene {
		private final int boss;
		private final boolean swallowed;

		Memory(int boss, double x, double y, double z, boolean swallowed, float[] tint){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.swallowed = swallowed;
			this.tint = tint;
			life = swallowed ? 0.7D : 0.5D;
			if (swallowed) for (int i = GuardianBits.many(30); i > 0; i--) GuardianBits.inward(x, y + 3.1D * S, z, 5.5D, 0.4D, 0.07D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			EntityEnderGuardian b = boss(boss);
			double grown = b == null ? S : b.size();
			double[] p = b == null ? new double[]{x, y, z} : at(b);
			double px = p[0] - cam[0], py = p[1] + 3.2D * grown - cam[1], pz = p[2] - cam[2];
			for (int i = 0; i < (swallowed ? 3 : 1); i++){
				double k = age() / life * 1.3D - i * 0.15D;
				if (k <= 0 || k >= 1) continue;
				double r = grown * (swallowed ? 3.2D : 1.9D) * (1 - GuardianShapes.easeOut(k)) + 0.55D;
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int j = 0; j <= 44; j++){
					double a = Math.PI * 2 * j / 44, c = Math.cos(a), s = Math.sin(a);
					for (int e = 0; e < 2; e++){
						double q = r + e * (swallowed ? 0.28D : 0.16D);
						GuardianDraw.colour(t, tint, 0.35D, 0.95D * Math.sin(Math.PI * k));
						t.addVertex(px + (view[0][0] * c + view[1][0] * s) * q, py + (view[0][1] * c + view[1][1] * s) * q, pz + (view[0][2] * c + view[1][2] * s) * q);
					}
				}
				t.draw();
			}
		}
	}

	/** His wings go one after the other, the void shows through him, and it takes back what it gave. */
	static final class Death extends EarthScenes.Scene {
		private final double size;
		private int done;

		Death(double x, double y, double z, float[] tint, double size){
			this.size = size;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			life = (EnderRules.DIE_BURST + 40) / 20.0D;
		}

		private double tick(){
			return age() * 20;
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			double tick = tick(), hy = y + 3.4D * size;
			int[] when = {24, 44, 62, EnderRules.DIE_BURST};
			while (done < 4 && tick >= when[done]){
				double side = done == 0 ? 1 : done == 1 ? -1 : 0;
				if (done < 3){
					EarthEffects.add(new ArcaneScenes.Shards(x + side * 1.8D * size, hy + 0.6D, z, 1.6D * size, 90, 9, 0.42D, 1.6D, tint));
					EarthEffects.add(new EarthScenes.Shout(x, hy, z, tint, 0.9D));
					GuardianScreen.hit(x, hy, z, 0.55D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 48), tint);
				}else{
					EarthEffects.add(new EarthScenes.Shout(x, hy, z, EnderBody.PALE, 2.6D));
					EarthEffects.add(new EarthScenes.Blow(x, y, z, 2.2D, tint));
					EarthEffects.add(new ArcaneScenes.Shards(x, hy, z, 1.2D, 200, 26, 0.5D, 2.2D, tint));
					EarthEffects.add(new Slit(x, hy, z, 14, 3.2D, 1.6D, tint));
					GuardianBits.burst(world, x, y, z, 1.2D, tint);
					GuardianScreen.hit(x, hy, z, 1.2D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 64), GuardianDraw.WHITE);
				}
				done++;
			}
			if (tick > 70 && tick < EnderRules.DIE_BURST) for (int i = GuardianBits.many(14); i > 0; i--) GuardianBits.inward(x, hy, z, 15, 0.4D, 0.08D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			if (tick > EnderRules.DIE_BURST) for (int i = GuardianBits.many(4); i > 0; i--) GuardianBits.mote(x + GuardianBits.jitter(6), y + 5 * random(), z + GuardianBits.jitter(6), 0, 0.4D, 0, 1.8D, 0.07D, i % 2 == 0 ? EnderBody.PALE : tint);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			// behind him the way back opens
			double tick = tick(), s = 3.6D * size * GuardianShapes.overshoot((tick - 72) / 16.0D) * (1 - GuardianShapes.easeIn((tick - 98) / (EnderRules.DIE_BURST - 98.0D)));
			if (tick < 72 || s < 0.05D) return;
			double[] d = GuardianShapes.unit(new double[]{x - cam[0], 0, z - cam[2]});
			double px = x + d[0] * 1.6D * size - cam[0], py = y + 3.4D * size - cam[1], pz = z + d[2] * 1.6D * size - cam[2];
			hole(t, torn(px, py, pz, new double[]{-d[2], 0, d[0]}, Y, s, s, 0.12D), px, py, pz, tint, 1, 0.05D);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double tick = tick();
			if (tick > 72 && tick < EnderRules.DIE_BURST){
				double s = GuardianShapes.clamp((tick - 72) / 14.0D);
				disc(t, x - cam[0], y + 3.4D * size - cam[1], z - cam[2], 0.8D * size, 5.5D * size * s, 24, tint, 0.8D * s, 7);
			}
			double b = (tick - EnderRules.DIE_BURST) / 24.0D;
			if (b > 0 && b < 1) for (int i = 0; i < 3; i++){
				double r = (15 + 8 * i) * GuardianShapes.easeOut(b);
				GuardianDraw.ring(t, x - cam[0], y + 0.1D + i * 1.4D - cam[1], z - cam[2], r * 0.88D, r, tint, 0.5D, 0, 0.9D * (1 - b));
			}
		}

		@Override
		double dark(){
			double tick = tick();
			return tick < EnderRules.DIE_BURST ? 0.85D * GuardianShapes.smooth(tick / 30.0D) : 0.85D * (1 - GuardianShapes.smooth((tick - EnderRules.DIE_BURST) / 24.0D));
		}
	}
}

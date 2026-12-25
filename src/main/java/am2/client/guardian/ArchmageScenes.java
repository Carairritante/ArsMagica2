package am2.client.guardian;

import am2.armor.archmage.ArchmageRules;
import am2.bosses.earth.EarthShow;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** The powers of the Archmage's armour, as pictures that know their own age. EarthEffects draws them. */
final class ArchmageScenes {
	private static final ResourceLocation RING = new ResourceLocation("arsmagica2", "textures/guardian/arcane_ring.png"), STAR = new ResourceLocation("arsmagica2", "textures/guardian/arcane_seal.png");
	private static final double[] X = {1, 0, 0}, Y = {0, 1, 0}, Z = {0, 0, 1};

	private ArchmageScenes(){}

	private static double h(long seed, int a, int b){
		return GuardianShapes.hash(seed, a, b);
	}

	private static long frame(){
		return (long)Math.floor(GuardianDraw.now() * 12.0D);
	}

	/** Seals are drawn in the turn of the Guardians' own: their texture has to be back in place after. */
	private static void done(){
		ArcaneScenes.bind(GuardianDraw.SEAL);
	}

	// ---------------------------------------------------------------- four stones lit

	/** Two circles close on him, one from below and one from above, and open again as light. */
	static final class Supreme extends EarthScenes.Scene {
		private final int who;

		Supreme(int who, double x, double y, double z){
			this.who = who;
			this.x = x;
			this.y = y;
			this.z = z;
			tint = ArchmageBody.STARLIGHT;
			life = 1.0D;
		}

		@Override
		void tick(World world){
			Entity e = world.getEntityByID(who);
			if (e == null) return;
			x = e.posX;
			y = e.boundingBox.minY;
			z = e.posZ;
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double k = age() / life, in = GuardianShapes.easeOut(k / 0.45D), out = GuardianShapes.easeOut((k - 0.45D) / 0.55D), left = 1 - GuardianShapes.smooth((k - 0.5D) / 0.5D);
			for (int i = 0; i < 2; i++){
				double high = i == 0 ? 0.05D + 1.0D * in : 2.6D - 1.5D * in, size = 0.6D + 1.0D * in + 2.6D * out;
				ArcaneScenes.bind(i == 0 ? STAR : RING);
				ArcaneScenes.seal(t, x - cam[0], y + high - cam[1], z - cam[2], X, Z, size, (i == 0 ? 5 : -7) * k, tint, 0.35D, 0.95D * left);
			}
			done();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / life, out = GuardianShapes.easeOut((k - 0.3D) / 0.7D), left = 1 - k;
			if (k < 0.3D) return;
			for (int i = 0; i < 4; i++) GuardianDraw.ring(t, x - cam[0], y + 0.3D + 0.5D * i - cam[1], z - cam[2], (1.2D + 2.2D * i * 0.3D) * out * 2, (1.5D + 2.2D * i * 0.3D) * out * 2, ArchmageBody.TINTS[i], 0.25D, 0, 0.9D * left);
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double k = (age() - 0.3D) / 0.3D;
			if (k <= 0 || k >= 1) return;
			GuardianDraw.colour(t, tint, 0.7D, 1 - k);
			GuardianDraw.sprite(t, view, x - cam[0], y + 1.1D - cam[1], z - cam[2], 3.6D * GuardianShapes.easeOut(k * 2), 0.5D * k);
		}
	}

	// ---------------------------------------------------------------- the step of the end

	/** What was struck was not him: images of him slide aside and thin out. */
	static final class Step extends EarthScenes.Scene {
		private final double dx, dz;
		private final float turn;
		/** Middle and half sizes of a body, in blocks: head, chest, arms, legs. */
		private static final double[][] BODY = {{0, 1.70D, 0, 0.27D, 0.27D, 0.27D}, {0, 1.08D, 0, 0.26D, 0.37D, 0.15D}, {0.38D, 1.10D, 0, 0.13D, 0.37D, 0.14D}, {-0.38D, 1.10D, 0, 0.13D, 0.37D, 0.14D}, {0.13D, 0.36D, 0.05D, 0.13D, 0.36D, 0.14D}, {-0.13D, 0.36D, -0.05D, 0.13D, 0.36D, 0.14D}};

		Step(World world, int who, double x, double y, double z, double dx, double dz){
			Entity e = world.getEntityByID(who);
			this.x = x;
			this.y = e == null ? y : e.boundingBox.minY;
			this.z = z;
			this.dx = dx;
			this.dz = dz;
			turn = e instanceof EntityLivingBase ? ((EntityLivingBase)e).renderYawOffset : 0;
			tint = ArchmageBody.TINTS[3];
			life = 0.6D;
			for (int i = GuardianBits.many(26); i > 0; i--) GuardianBits.streak(x, this.y + 0.3D + 1.5D * GuardianBits.RANDOM.nextDouble(), z, dx * 7 * GuardianBits.RANDOM.nextDouble() + GuardianBits.jitter(2), GuardianBits.jitter(2), dz * 7 * GuardianBits.RANDOM.nextDouble() + GuardianBits.jitter(2), 0.45D, 0.05D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / life;
			t.startDrawingQuads();
			for (int i = 0; i < 4; i++){
				double off = (0.35D + 0.75D * i) * GuardianShapes.easeOut(k * 1.6D), left = (1 - k) * (1 - 0.18D * i);
				double[] m = GuardianShapes.turned(GuardianShapes.at(x + dx * off - cam[0], y - cam[1], z + dz * off - cam[2]), 1, -turn);
				GuardianDraw.colour(t, tint, i == 0 ? 0.35D : 0.05D, 0.42D * left);
				for (double[] b : BODY) for (int f = 0; f < 6; f++) for (int c = 0; c < 4; c++){
					int[] q = GuardianModel.CORNERS[f][c];
					double[] p = GuardianShapes.apply(m, b[0] + q[0] * b[3], b[1] + q[1] * b[4], b[2] + q[2] * b[5]);
					t.addVertex(p[0], p[1], p[2]);
				}
			}
			// the blow that met nothing
			GuardianDraw.colour(t, tint, 0.8D, 1 - k);
			double w = 1.6D * GuardianShapes.easeOut(k * 2);
			GuardianDraw.line(t, new double[]{x - dx * w - cam[0], y + 1.5D - cam[1], z - dz * w - cam[2]}, new double[]{x - cam[0], y + 1.15D - cam[1], z - cam[2]}, 0, 0.05D * (1 - k));
			GuardianDraw.line(t, new double[]{x + dx * w - cam[0], y + 0.8D - cam[1], z + dz * w - cam[2]}, new double[]{x - cam[0], y + 1.15D - cam[1], z - cam[2]}, 0, 0.05D * (1 - k));
			t.draw();
		}
	}

	// ---------------------------------------------------------------- the rebirth

	/** A phoenix opens its wings behind him, goes up and leaves a rain of embers. */
	static final class Rebirth extends EarthScenes.Scene {
		Rebirth(double x, double y, double z){
			this.x = x;
			this.y = y;
			this.z = z;
			tint = GuardianDraw.EMBER;
			life = 2.3D;
		}

		private double high(){
			return 1.6D + 1.2D * GuardianShapes.easeOut(age() / 0.5D) + 9 * GuardianShapes.easeIn((age() - 1.0D) / 1.3D);
		}

		@Override
		void tick(World world){
			for (int i = GuardianBits.many(9); i > 0; i--){
				double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, r = 3.5D * GuardianBits.RANDOM.nextDouble();
				GuardianBits.mote(x + Math.cos(a) * r, y + high() * GuardianBits.RANDOM.nextDouble(), z + Math.sin(a) * r, 0, 1.4D, 0, 1.3D, 0.07D, i % 3 == 0 ? GuardianDraw.GOLD : tint);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double age = age(), size = 1.9D * GuardianShapes.overshoot(age / 0.45D), left = 1 - GuardianShapes.smooth((age - 1.7D) / 0.6D), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			FireInk ink = new FireInk();
			ink.bird(cx, cy + high(), cz, Y, size, 0.5D + 0.5D * Math.sin(age * 7.0D));
			// a ring of fire runs out over the ground
			double r = ArchmageRules.REBIRTH_REACH * GuardianShapes.easeOut(age / 0.8D), tall = 2.0D * (1 - GuardianShapes.smooth(age / 1.0D));
			int n = GuardianBits.many(46);
			for (int i = 0; i < n && tall > 0.05D; i++){
				double a = Math.PI * 2 * i / n;
				ink.lick(cx + Math.cos(a) * r, cy, cz + Math.sin(a) * r, 0.45D, tall, i);
			}
			ink.draw(t, FireInk.HOT, left);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / 0.9D;
			if (k >= 1) return;
			GuardianDraw.ring(t, x - cam[0], y + 0.06D - cam[1], z - cam[2], 0, ArchmageRules.REBIRTH_REACH * GuardianShapes.easeOut(k), tint, 0.3D, 0.05D, 0.8D * (1 - k));
		}

		@Override
		double dark(){
			return 0.55D * GuardianShapes.hold(age() / life, 0.08D, 0.45D);
		}
	}

	// ---------------------------------------------------------------- the domain

	/** The ground becomes the night sky, written over with circles; four pillars of light stand around it. */
	static final class Domain extends EarthScenes.Scene {
		private final double last, reach = ArchmageRules.DOMAIN_REACH;
		private final List<double[]> floor = new ArrayList<double[]>();

		Domain(World world, double x, double y, double z, double last){
			this.x = x;
			this.y = y;
			this.z = z;
			this.last = last;
			tint = ArchmageBody.STARLIGHT;
			life = last + 0.7D;
			int n = (int)reach, bx = MathHelper.floor_double(x), bz = MathHelper.floor_double(z);
			for (int i = -n; i <= n; i++) for (int j = -n; j <= n; j++){
				double px = bx + i + 0.5D, pz = bz + j + 0.5D, d = Math.hypot(px - x, pz - z);
				if (d < reach - 0.3D) floor.add(new double[]{px, EarthShow.ground(world, px, y, pz, 3, 4) + 0.025D, pz, d});
			}
		}

		private double open(){
			return GuardianShapes.easeOut(age() / 0.8D);
		}

		private double fade(){
			return 1 - GuardianShapes.smooth((age() - last) / 0.7D);
		}

		@Override
		void tick(World world){
			if (age() > last) return;
			for (int i = GuardianBits.many(5); i > 0; i--){
				double a = GuardianBits.RANDOM.nextDouble() * Math.PI * 2, r = reach * Math.sqrt(GuardianBits.RANDOM.nextDouble()) * open();
				GuardianBits.mote(x + Math.cos(a) * r, y + 0.1D, z + Math.sin(a) * r, 0, 1.6D, 0, 1.8D, 0.06D, i == 0 ? tint : ArchmageBody.TINTS[i & 3]);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = open(), f = fade();
			t.startDrawingQuads();
			for (double[] c : floor){
				double in = GuardianShapes.clamp((reach * k - c[3]) * 0.7D) * f;
				if (in <= 0) continue;
				double v = 0.03D + 0.03D * h(MathHelper.floor_double(c[0]), MathHelper.floor_double(c[2]), 1), cx = c[0] - cam[0], cy = c[1] - cam[1], cz = c[2] - cam[2];
				t.setColorRGBA_F((float)(v * 0.9D), (float)v, (float)(v * 3.2D), (float)(0.84D * in));
				t.addVertex(cx - 0.5D, cy, cz - 0.5D);
				t.addVertex(cx - 0.5D, cy, cz + 0.5D);
				t.addVertex(cx + 0.5D, cy, cz + 0.5D);
				t.addVertex(cx + 0.5D, cy, cz - 0.5D);
			}
			t.draw();
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double k = GuardianShapes.overshoot((age() - 0.15D) / 0.6D), f = fade(), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			if (k <= 0) return;
			ArcaneScenes.bind(STAR);
			ArcaneScenes.seal(t, cx, cy + 0.06D, cz, X, Z, reach * 0.60D * k, age() * 0.35D, tint, 0.15D, 0.90D * f);
			ArcaneScenes.bind(RING);
			ArcaneScenes.seal(t, cx, cy + 0.08D, cz, X, Z, reach * k, -age() * 0.22D, tint, 0.05D, 0.75D * f);
			for (int i = 0; i < 4; i++){
				double a = Math.PI / 2 * i + age() * 0.35D, r = reach * 0.78D * k;
				float[] c = ArchmageBody.TINTS[i];
				ArcaneScenes.seal(t, cx + Math.cos(a) * r, cy + 0.10D, cz + Math.sin(a) * r, X, Z, 2.0D * k, age() * 1.5D, c, 0.2D, 0.95D * f);
				ArcaneScenes.seal(t, cx + Math.cos(a) * r, cy + 4.6D, cz + Math.sin(a) * r, X, Z, 1.3D * k, -age() * 2.0D, c, 0.2D, 0.7D * f);
			}
			done();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = open(), f = fade(), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			GuardianDraw.wall(t, cx, cy + 0.04D, cz, reach * k, reach * k + 0.25D, age() < 0.8D ? 5.5D : 1.5D, tint, 0.2D, 0.60D * f, frame());
			t.startDrawingQuads();
			for (int i = 0; i < 4; i++){
				double a = Math.PI / 2 * i + age() * 0.35D, r = reach * 0.78D * k, px = cx + Math.cos(a) * r, pz = cz + Math.sin(a) * r, tall = 11 * GuardianShapes.easeOut((age() - 0.2D - 0.08D * i) / 0.5D);
				float[] c = ArchmageBody.TINTS[i];
				double[] foot = {px, cy + 0.1D, pz}, top = {px, cy + 0.1D + tall, pz};
				GuardianDraw.beam(t, foot, top, 0.85D * f, 0.55D * f, c, 0.05D, 0.40D * f);
				GuardianDraw.beam(t, foot, top, 0.26D * f, 0.12D * f, c, 0.75D, 0.95D * f);
			}
			// stars in the sky under his feet
			for (int i = GuardianBits.many(110); i > 0; i--){
				double a = h(6, i, 1) * Math.PI * 2, r = reach * k * Math.sqrt(h(6, i, 2)), s = (0.03D + 0.10D * Math.pow(h(6, i, 3), 4)) * (0.6D + 0.4D * Math.sin(age() * 4 + i));
				double px = cx + Math.cos(a) * r, pz = cz + Math.sin(a) * r;
				GuardianDraw.colour(t, i % 3 == 0 ? ArchmageBody.TINTS[i & 3] : GuardianDraw.WHITE, 0.5D, 0.9D * f);
				t.addVertex(px - s, cy + 0.05D, pz);
				t.addVertex(px, cy + 0.05D, pz + s);
				t.addVertex(px + s, cy + 0.05D, pz);
				t.addVertex(px, cy + 0.05D, pz - s);
			}
			t.draw();
		}

		@Override
		double dark(){
			return 0.5D * GuardianShapes.hold(age() / life, 0.08D, 0.12D);
		}
	}

	/** One stone strikes a creature: a pillar of its colour comes down, with a ring at its foot. */
	static final class Blow extends EarthScenes.Scene {
		private final double tall;

		Blow(double x, double y, double z, int stone, double tall){
			this.x = x;
			this.y = y;
			this.z = z;
			this.tall = tall;
			tint = ArchmageBody.TINTS[stone];
			life = 0.5D;
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / life, left = 1 - k, down = GuardianShapes.easeOut(k * 4), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			double[] top = {cx, cy + tall + 9, cz}, foot = {cx, cy + (tall + 9) * (1 - down), cz};
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.05D, 0.55D * left);
			GuardianDraw.line(t, foot, top, (0.45D + 0.25D * tall) * left, 0);
			GuardianDraw.colour(t, tint, 0.85D, left);
			GuardianDraw.line(t, foot, top, (0.14D + 0.08D * tall) * left, 0);
			t.draw();
			double r = (1.0D + 0.6D * tall) * GuardianShapes.easeOut(k);
			GuardianDraw.ring(t, cx, cy + 0.12D, cz, r * 0.7D, r, tint, 0.4D, 0, 0.95D * left);
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double k = age() / life;
			GuardianDraw.colour(t, tint, 0.6D, 1 - k);
			GuardianDraw.sprite(t, view, x - cam[0], y + tall / 2 - cam[1], z - cam[2], (0.9D + 0.6D * tall) * (0.5D + 0.5D * GuardianShapes.easeOut(k * 3)), 0.6D * k);
		}
	}
}

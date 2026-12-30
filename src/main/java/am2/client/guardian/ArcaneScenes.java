package am2.client.guardian;

import am2.AMCore;
import am2.api.spell.enums.Affinity;
import am2.bosses.BossActions;
import am2.bosses.EntityArcaneGuardian;
import am2.bosses.arcane.ArcaneRules;
import am2.bosses.earth.EarthShow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** Each thing the Arcane Guardian does to the air around him, as a picture that knows its own age. */
final class ArcaneScenes {
	static final ResourceLocation SEAL = texture("seal"), RING = texture("ring"), EYE = texture("eye"), PAGE = texture("page"), LETTERS = texture("letters");
	private static final float[] INK = {0.05F, 0.01F, 0.10F};
	private static final double[] X = {1, 0, 0}, Z = {0, 0, 1};

	private ArcaneScenes(){}

	private static ResourceLocation texture(String name){
		return new ResourceLocation("arsmagica2", "textures/guardian/arcane_" + name + ".png");
	}

	static void bind(ResourceLocation texture){
		Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
	}

	private static double h(long seed, int a, int b){
		return GuardianShapes.hash(seed, a, b);
	}

	private static long frame(){
		return (long)Math.floor(GuardianDraw.now() * 12.0D);
	}

	private static double random(){
		return GuardianBits.RANDOM.nextDouble();
	}

	/** Two directions across a third: the first one level with the ground. */
	static double[][] across(double[] d){
		double[] side = Math.abs(d[1]) > 0.98D ? X : GuardianShapes.unit(new double[]{-d[2], 0, d[0]});
		return new double[][]{side, GuardianShapes.unit(GuardianShapes.cross(side, d))};
	}

	/** A square seal in any plane, turned by an angle in radians. Texture bound; a batch of its own. */
	static void seal(Tessellator t, double x, double y, double z, double[] a, double[] b, double size, double turn, float[] tint, double white, double alpha){
		if (size <= 0.01D || alpha <= 0.01D) return;
		double c = Math.cos(turn) * size, s = Math.sin(turn) * size;
		t.startDrawingQuads();
		GuardianDraw.colour(t, tint, white, alpha);
		put(t, x, y, z, a, b, -c + s, -s - c, 0, 1);
		put(t, x, y, z, a, b, c + s, s - c, 1, 1);
		put(t, x, y, z, a, b, c - s, s + c, 1, 0);
		put(t, x, y, z, a, b, -c - s, -s + c, 0, 0);
		t.draw();
	}

	private static void put(Tessellator t, double x, double y, double z, double[] a, double[] b, double p, double q, double u, double v){
		t.addVertexWithUV(x + a[0] * p + b[0] * q, y + a[1] * p + b[1] * q, z + a[2] * p + b[2] * q, u, v);
	}

	/** One of the eight letters, facing the camera. Inside a batch of quads with the letters bound. */
	private static void letter(Tessellator t, double[][] v, double x, double y, double z, double s, int which){
		double u = (which & 7) / 8.0D;
		put(t, x, y, z, v[0], v[1], -s, -s, u, 1);
		put(t, x, y, z, v[0], v[1], s, -s, u + 0.125D, 1);
		put(t, x, y, z, v[0], v[1], s, s, u + 0.125D, 0);
		put(t, x, y, z, v[0], v[1], -s, s, u, 0);
	}

	static EntityArcaneGuardian boss(int id){
		World world = Minecraft.getMinecraft().theWorld;
		Entity e = world == null ? null : world.getEntityByID(id);
		return e instanceof EntityArcaneGuardian && !e.isDead ? (EntityArcaneGuardian)e : null;
	}

	static boolean doing(int id, BossActions action){
		EntityArcaneGuardian b = boss(id);
		return b != null && b.getHealth() > 0 && b.getCurrentAction() == action;
	}

	/** Where he is in this frame. */
	private static double[] at(EntityArcaneGuardian b){
		float p = ArcaneEffects.partial;
		return new double[]{b.lastTickPosX + (b.posX - b.lastTickPosX) * p, b.lastTickPosY + (b.posY - b.lastTickPosY) * p, b.lastTickPosZ + (b.posZ - b.lastTickPosZ) * p};
	}

	// ---------------------------------------------------------------- pages and splinters

	/** A band of light that is strongest along its middle and nothing at its rims. Inside a batch of quads. */
	private static void soft(Tessellator t, double[] a, double[] b, double halfA, double halfB, float[] tint, double white, double alphaA, double alphaB){
		double[] s = GuardianShapes.unit(GuardianShapes.cross(new double[]{b[0] - a[0], b[1] - a[1], b[2] - a[2]}, a));
		for (int side = -1; side <= 1; side += 2){
			GuardianDraw.colour(t, tint, white, alphaA);
			t.addVertex(a[0], a[1], a[2]);
			GuardianDraw.colour(t, tint, white, 0);
			t.addVertex(a[0] + s[0] * halfA * side, a[1] + s[1] * halfA * side, a[2] + s[2] * halfA * side);
			t.addVertex(b[0] + s[0] * halfB * side, b[1] + s[1] * halfB * side, b[2] + s[2] * halfB * side);
			GuardianDraw.colour(t, tint, white, alphaB);
			t.addVertex(b[0], b[1], b[2]);
		}
	}

	private static double[] between(double[] a, double[] b, double k){
		return new double[]{GuardianShapes.lerp(a[0], b[0], k), GuardianShapes.lerp(a[1], b[1], k), GuardianShapes.lerp(a[2], b[2], k)};
	}

	/** Loose pages in the air. They are thrown, or drawn to a point, and flutter. */
	static final class Pages extends EarthScenes.Scene {
		private final List<double[]> sheets = new ArrayList<double[]>();
		private final boolean drawn;

		private Pages(double life, boolean drawn, float[] tint){
			this.life = life;
			this.drawn = drawn;
			this.tint = tint;
		}

		/** Thrown out of a point. */
		static Pages thrown(double x, double y, double z, int count, double speed, double up, double life, float[] tint){
			Pages p = new Pages(life, false, tint);
			p.x = x;
			p.y = y;
			p.z = z;
			for (int i = GuardianBits.many(count); i > 0; i--){
				double a = random() * Math.PI * 2, v = speed * (0.35D + 0.65D * random());
				p.sheets.add(new double[]{x + GuardianBits.jitter(0.4D), y + GuardianBits.jitter(0.7D), z + GuardianBits.jitter(0.4D), Math.cos(a) * v, up * (0.4D + 0.8D * random()), Math.sin(a) * v, random() * 9, 0.13D + 0.09D * random(), 0.12D * random(), life * (0.6D + 0.4D * random())});
			}
			return p;
		}

		/** From places around, along a curve, into a point. Each place is x, y, z. */
		static Pages into(double x, double y, double z, List<double[]> from, double over, double each, float[] tint){
			Pages p = new Pages(over + each + 0.1D, true, tint);
			p.x = x;
			p.y = y;
			p.z = z;
			for (double[] f : from) p.sheets.add(new double[]{f[0], f[1], f[2], GuardianBits.jitter(2.5D), 1.5D + 2.5D * random(), GuardianBits.jitter(2.5D), random() * 9, 0.13D + 0.08D * random(), over * random(), each});
			return p;
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double age = age();
			bind(PAGE);
			for (int layer = 0; layer < 2; layer++){
				if (layer == 0) GuardianDraw.normal();
				else GuardianDraw.additive();
				t.startDrawingQuads();
				for (double[] s : sheets){
					double since = age - s[8], k = since / s[9];
					if (since <= 0 || k >= 1) continue;
					double px, py, pz, size = s[7] * Math.min(1, k * 8) * Math.min(1, (1 - k) * 5);
					if (drawn){
						double e = GuardianShapes.easeIn(k) * 0.6D + 0.4D * k, arc = Math.sin(Math.PI * k), w = 0.7D * (1 - k);
						px = GuardianShapes.lerp(s[0], x, e) + s[3] * arc + Math.cos(age * 5 + s[6]) * w;
						py = GuardianShapes.lerp(s[1], y, e) + s[4] * arc;
						pz = GuardianShapes.lerp(s[2], z, e) + s[5] * arc + Math.sin(age * 5 + s[6]) * w;
					}else {
						double run = (1 - Math.exp(-1.9D * since)) / 1.9D, sway = 0.35D * Math.min(1, since) * Math.sin(since * 2.4D + s[6]);
						px = s[0] + s[3] * run + sway;
						py = s[1] + s[4] * run - 0.62D * since * Math.min(1, since) + 0.12D * Math.sin(since * 4.8D + s[6]);
						pz = s[2] + s[5] * run + sway * Math.cos(s[6]);
					}
					double a = s[6] + age * 2.1D, b = 0.9D * Math.sin(age * 3.2D + s[6]);
					double[] u = {Math.cos(a), 0, Math.sin(a)}, v = {-Math.sin(a) * Math.sin(b), Math.cos(b), Math.cos(a) * Math.sin(b)};
					if (layer == 0) t.setColorRGBA_F(1, 0.98F, 0.94F, 1);
					else GuardianDraw.colour(t, tint, 0.1D, 0.35D);
					put(t, px - cam[0], py - cam[1], pz - cam[2], u, v, -size, -size * 1.35D, 0, 1);
					put(t, px - cam[0], py - cam[1], pz - cam[2], u, v, size, -size * 1.35D, 1, 1);
					put(t, px - cam[0], py - cam[1], pz - cam[2], u, v, size, size * 1.35D, 1, 0);
					put(t, px - cam[0], py - cam[1], pz - cam[2], u, v, -size, size * 1.35D, 0, 0);
				}
				t.draw();
			}
			bind(GuardianDraw.SEAL);
		}
	}

	/** Splinters of something that was made of light: triangles that fly apart, turning. */
	static final class Shards extends EarthScenes.Scene {
		private final List<double[]> bits = new ArrayList<double[]>();

		Shards(double x, double y, double z, double radius, int count, double speed, double size, double life, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.life = life;
			this.tint = tint;
			for (int i = GuardianBits.many(count); i > 0; i--){
				double[] d = GuardianShapes.unit(new double[]{GuardianBits.jitter(1), GuardianBits.jitter(1), GuardianBits.jitter(1)});
				double v = speed * (0.4D + 0.8D * random());
				bits.add(new double[]{x + d[0] * radius, y + d[1] * radius, z + d[2] * radius, d[0] * v, d[1] * v, d[2] * v, random() * 9, size * (0.4D + random()), random() * 2 - 1, random()});
			}
		}

		private void draw(Tessellator t, double[] cam, double grow){
			double age = age();
			for (double[] b : bits){
				double k = age / (life * (0.6D + 0.4D * b[9]));
				if (k >= 1) continue;
				double run = (1 - Math.exp(-2.4D * age)) / 2.4D, s = b[7] * (1 - k * k) * grow, a = b[6] + b[8] * 7 * age, c = b[6] * 2 + b[9] * 6 * age;
				double px = b[0] + b[3] * run - cam[0], py = b[1] + b[4] * run - 2.2D * age * age - cam[1], pz = b[2] + b[5] * run - cam[2];
				double[] u = {Math.cos(a), 0, Math.sin(a)}, v = {-Math.sin(a) * Math.sin(c), Math.cos(c), Math.cos(a) * Math.sin(c)};
				t.addVertex(px + v[0] * s * 1.5D, py + v[1] * s * 1.5D, pz + v[2] * s * 1.5D);
				t.addVertex(px + u[0] * s * 0.7D - v[0] * s * 0.4D, py - v[1] * s * 0.4D, pz + u[2] * s * 0.7D - v[2] * s * 0.4D);
				t.addVertex(px - u[0] * s * 0.6D - v[0] * s * 0.9D, py - v[1] * s * 0.9D, pz - u[2] * s * 0.6D - v[2] * s * 0.9D);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			t.startDrawing(GL11.GL_TRIANGLES);
			t.setColorRGBA_F(tint[0] * 0.25F, tint[1] * 0.15F, tint[2] * 0.35F, 0.8F);
			draw(t, cam, 1.25D);
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			t.startDrawing(GL11.GL_TRIANGLES);
			GuardianDraw.colour(t, tint, 0.35D, 0.85D);
			draw(t, cam, 1.0D);
			t.draw();
		}
	}

	// ---------------------------------------------------------------- appearing

	/** Seals open one above another, every shelf around gives its pages, and he is written out of them. */
	static final class Rise extends EarthScenes.Scene {
		private final int boss;
		private final List<double[]> shelves = new ArrayList<double[]>();
		private int done;

		Rise(World world, int boss, double x, double y, double z){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			tint = ArcaneBody.VIOLET;
			life = ArcaneRules.RISE_END / 20.0D + 0.6D;
			int bx = MathHelper.floor_double(x), by = MathHelper.floor_double(y), bz = MathHelper.floor_double(z);
			for (int i = -7; i <= 7; i++) for (int j = -2; j <= 6; j++) for (int k = -7; k <= 7; k++)
				if (shelves.size() < 60 && world.getBlock(bx + i, by + j, bz + k) == Blocks.bookshelf) shelves.add(new double[]{bx + i + 0.5D, by + j + 0.5D, bz + k + 0.5D});
		}

		private double tick(){
			return age() * 20;
		}

		private double fade(){
			return 1 - GuardianShapes.smooth((tick() - ArcaneRules.RISE_OPEN - 6) / 18.0D);
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			double tick = tick();
			while (done < 5 && tick >= 10 + done * 12){
				done++;
				List<double[]> from = new ArrayList<double[]>();
				for (int i = GuardianBits.many(26); i > 0; i--){
					if (!shelves.isEmpty()){
						from.add(shelves.get(GuardianBits.RANDOM.nextInt(shelves.size())));
						continue;
					}
					double a = random() * Math.PI * 2, r = 5 + 5 * random();
					from.add(new double[]{x + Math.cos(a) * r, y + 0.3D + 5 * random(), z + Math.sin(a) * r});
				}
				EarthEffects.add(Pages.into(x, y + 0.6D + done * 0.55D, z, from, 0.6D, 1.0D, tint));
			}
			if (tick < ArcaneRules.RISE_OPEN) for (int i = GuardianBits.many(2); i > 0; i--){
				double a = random() * Math.PI * 2, r = 1 + 3.2D * random();
				GuardianBits.mote(x + Math.cos(a) * r, y + 0.1D, z + Math.sin(a) * r, 0, 1.8D, 0, 1.5D, 0.05D, i % 2 == 0 ? ArcaneBody.PALE : tint);
			}
			if (tick > 70 && tick < ArcaneRules.RISE_OPEN) for (int i = GuardianBits.many(6); i > 0; i--) GuardianBits.inward(x, y + 2.6D, z, 6, 0.35D, 0.06D, ArcaneBody.PALE);
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double tick = tick(), f = fade();
			if (f <= 0) return;
			double cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			bind(SEAL);
			seal(t, cx, cy + 0.05D, cz, X, Z, 5.2D * GuardianShapes.overshoot(tick / 14.0D), age() * 0.7D, tint, 0.15D, 0.95D * f);
			bind(RING);
			// a tower of rings, each one turning against the one below it, that closes over him before he opens
			double shut = GuardianShapes.smooth((tick - 74) / 14.0D), burst = GuardianShapes.easeOut((tick - ArcaneRules.RISE_OPEN) / 9.0D);
			for (int i = 0; i < 6; i++){
				double k = GuardianShapes.overshoot((tick - 10 - i * 7) / 10.0D), high = (0.9D + i * 0.85D) * k, wide = (3.1D - 0.32D * i + 0.5D * Math.sin(age() * 2 + i)) * k;
				if (tick < 10 + i * 7) continue;
				high = GuardianShapes.lerp(high, 2.6D, shut * 0.7D);
				wide = GuardianShapes.lerp(wide, 1.9D, shut) + burst * (5 + 2 * i);
				seal(t, cx, cy + high, cz, X, Z, wide, (i % 2 == 0 ? 1 : -1) * age() * (1.1D + 0.2D * i), i % 2 == 0 ? tint : ArcaneBody.PALE, 0.1D, 0.8D * f * (1 - burst));
			}
			bind(LETTERS);
			t.startDrawingQuads();
			double[][] view = GuardianDraw.view();
			for (int i = GuardianBits.many(36); i > 0; i--){
				double up = (age() * (0.35D + 0.25D * h(3, i, 1)) + h(3, i, 2)) % 1.0D, a = h(3, i, 3) * Math.PI * 2 + age() * 0.9D, r = 2.2D + 1.5D * h(3, i, 4);
				GuardianDraw.colour(t, i % 3 == 0 ? ArcaneBody.PALE : tint, 0.25D, f * 0.9D * Math.sin(Math.PI * up) * GuardianShapes.clamp(tick / 20.0D));
				letter(t, view, cx + Math.cos(a) * r, cy + 6 * up, cz + Math.sin(a) * r, 0.17D, i);
			}
			t.draw();
			bind(GuardianDraw.SEAL);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double tick = tick(), a = fade() * GuardianShapes.clamp(tick / 12.0D);
			if (a <= 0) return;
			GuardianDraw.wall(t, x - cam[0], y + 0.04D - cam[1], z - cam[2], 4.6D, 4.7D, 1.1D, tint, 0.1D, 0.35D * a, frame());
			GuardianDraw.wall(t, x - cam[0], y + 0.04D - cam[1], z - cam[2], 1.5D, 1.0D, 12, tint, 0.15D, 0.22D * a, frame() / 2);
		}

		@Override
		double dark(){
			return 0.75D * fade();
		}
	}

	// ---------------------------------------------------------------- lances

	/** The seals behind him that the lances come out of. */
	static final class Portals extends EarthScenes.Scene {
		private final int boss, count;
		private final boolean[] gone;

		Portals(int boss, int count, float[] tint){
			this.boss = boss;
			this.count = count;
			this.tint = tint;
			gone = new boolean[count];
			life = (ArcaneRules.VOLLEY_FIRST + ArcaneRules.VOLLEY_EVERY * count + 10) / 20.0D;
			EntityArcaneGuardian b = ArcaneScenes.boss(boss);
			if (b != null){
				x = b.posX;
				y = b.posY;
				z = b.posZ;
			}
		}

		@Override
		boolean warns(){
			return true;
		}

		private double tick(){
			return age() * 20 + ArcaneRules.VOLLEY_OPEN;
		}

		private double shown(int i){
			double order = i % 2 == 0 ? i / 2 : count - 1 - i / 2;
			return GuardianShapes.overshoot((tick() - ArcaneRules.VOLLEY_OPEN - order * 1.6D) / 6.0D) * (1 - GuardianShapes.easeIn((tick() - ArcaneRules.fires(i, count) - 3) / 7.0D));
		}

		private double[] ahead(EntityArcaneGuardian b){
			double yaw = Math.toRadians(b.bodyYaw);
			return new double[]{-Math.sin(yaw), -0.12D, Math.cos(yaw)};
		}

		@Override
		void tick(World world){
			EntityArcaneGuardian b = ArcaneScenes.boss(boss);
			if (b == null) return;
			x = b.posX;
			y = b.posY;
			z = b.posZ;
			for (int i = 0; i < count; i++){
				if (gone[i] || tick() < ArcaneRules.fires(i, count)) continue;
				gone[i] = true;
				double[] p = ArcaneRules.portal(i, count, x, y, z, b.bodyYaw), d = ahead(b);
				for (int n = GuardianBits.many(9); n > 0; n--) GuardianBits.streak(p[0], p[1], p[2], d[0] * 8 + GuardianBits.jitter(5), GuardianBits.jitter(5), d[2] * 8 + GuardianBits.jitter(5), 0.35D, 0.05D, tint);
			}
		}

		@Override
		void seals(Tessellator t, double[] cam){
			EntityArcaneGuardian b = ArcaneScenes.boss(boss);
			if (b == null || b.getHealth() <= 0) return;
			double[] me = at(b), d = ahead(b);
			double[][] s = across(GuardianShapes.unit(d));
			for (int i = 0; i < count; i++){
				double k = shown(i);
				if (k <= 0.01D) continue;
				double[] p = ArcaneRules.portal(i, count, me[0], me[1], me[2], b.bodyYaw);
				bind(SEAL);
				seal(t, p[0] - cam[0], p[1] - cam[1], p[2] - cam[2], s[0], s[1], 0.95D * k, age() * (i % 2 == 0 ? 2.4D : -2.4D), tint, 0.2D, 0.95D);
				bind(RING);
				seal(t, p[0] + d[0] * 0.25D - cam[0], p[1] - cam[1], p[2] + d[2] * 0.25D - cam[2], s[0], s[1], 0.65D * k, -age() * 3, ArcaneBody.PALE, 0.3D, 0.8D);
			}
			bind(GuardianDraw.SEAL);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			EntityArcaneGuardian b = ArcaneScenes.boss(boss);
			if (b == null || b.getHealth() <= 0) return;
			double[] me = at(b), d = GuardianShapes.unit(ahead(b));
			for (int i = 0; i < count; i++){
				double tick = tick(), out = GuardianShapes.smooth((tick - ArcaneRules.VOLLEY_OPEN - 5) / 10.0D);
				if (out <= 0 || tick >= ArcaneRules.fires(i, count)) continue;
				// the point of the lance waits in the seal
				double[] p = ArcaneRules.portal(i, count, me[0], me[1], me[2], b.bodyYaw);
				spear(t, new double[]{p[0] + d[0] * 1.5D * out - cam[0], p[1] + d[1] * 1.5D * out - cam[1], p[2] + d[2] * 1.5D * out - cam[2]}, d, 1.5D * out, 0.15D, tint, 1);
			}
		}
	}

	/** A spear of light whose point is at a place, seen from the camera at 0. */
	private static void spear(Tessellator t, double[] tip, double[] d, double length, double half, float[] tint, double alpha){
		double[] neck = {tip[0] - d[0] * half * 5, tip[1] - d[1] * half * 5, tip[2] - d[2] * half * 5}, tail = {tip[0] - d[0] * length, tip[1] - d[1] * length, tip[2] - d[2] * length};
		t.startDrawingQuads();
		soft(t, tail, neck, half, half * 5, tint, 0, 0, 0.6D * alpha);
		soft(t, neck, new double[]{tip[0] + d[0] * half * 2, tip[1] + d[1] * half * 2, tip[2] + d[2] * half * 2}, half * 5, half * 2, tint, 0, 0.6D * alpha, 0);
		GuardianDraw.colour(t, tint, 0.0D, 0.45D * alpha);
		GuardianDraw.line(t, tail, neck, 0, half * 2.6D);
		GuardianDraw.line(t, neck, tip, half * 2.6D, 0);
		GuardianDraw.colour(t, tint, 0.35D, 0.9D * alpha);
		GuardianDraw.line(t, tail, neck, half * 0.35D, half * 1.25D);
		GuardianDraw.line(t, neck, tip, half * 1.25D, 0);
		GuardianDraw.colour(t, tint, 1, alpha);
		GuardianDraw.line(t, tail, neck, half * 0.1D, half * 0.5D);
		GuardianDraw.line(t, neck, tip, half * 0.5D, 0);
		t.draw();
	}

	static final class Lance extends EarthScenes.Scene {
		private final double[] from, to, d;
		private final double fly, length;
		private boolean over;
		private double end;

		Lance(double[] from, double[] to, double ticks, float[] tint){
			this.from = from;
			this.to = to;
			this.tint = tint;
			fly = Math.max(0.05D, ticks / 20.0D);
			life = fly + 0.25D;
			end = fly;
			double[] v = {to[0] - from[0], to[1] - from[1], to[2] - from[2]};
			length = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
			d = GuardianShapes.unit(v);
			x = from[0];
			y = from[1];
			z = from[2];
		}

		/** The server says that a lance ended there: whether it is this one. */
		boolean ended(double px, double py, double pz){
			double gone = age() / fly * length, along = (px - from[0]) * d[0] + (py - from[1]) * d[1] + (pz - from[2]) * d[2];
			double off = Math.sqrt(Math.pow(px - from[0] - d[0] * along, 2) + Math.pow(py - from[1] - d[1] * along, 2) + Math.pow(pz - from[2] - d[2] * along, 2));
			if (over || off > 2.6D || Math.abs(along - gone) > 7) return false;
			over = true;
			end = age();
			life = end + 0.25D;
			return true;
		}

		@Override
		boolean warns(){
			return true;
		}

		private double[] point(double gone, double[] cam){
			return new double[]{from[0] + d[0] * gone - cam[0], from[1] + d[1] * gone - cam[1], from[2] + d[2] * gone - cam[2]};
		}

		@Override
		void tick(World world){
			if (age() > end) return;
			double gone = age() / fly * length;
			for (int i = GuardianBits.many(3); i > 0; i--){
				double g = Math.max(0, gone - 2 * random());
				GuardianBits.mote(from[0] + d[0] * g, from[1] + d[1] * g, from[2] + d[2] * g, GuardianBits.jitter(1.2D), GuardianBits.jitter(1.2D), GuardianBits.jitter(1.2D), 0.5D, 0.045D, i == 1 ? ArcaneBody.PALE : tint);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double age = Math.min(age(), end), gone = age / fly * length, left = 1 - GuardianShapes.clamp((age() - end) / 0.25D);
			if (age() <= end) spear(t, point(gone, cam), d, Math.min(gone + 1.5D, 3.4D), 0.17D, tint, 1);
			// what it leaves in the air
			double[] a = point(Math.max(0, gone - 11), cam), b = point(gone, cam);
			t.startDrawingQuads();
			GuardianDraw.colour(t, tint, 0.1D, 0.40D * left);
			GuardianDraw.line(t, a, b, 0, 0.11D * left);
			t.draw();
		}
	}

	// ---------------------------------------------------------------- cuts

	/** A line of letters on the ground, and then the world is cut along it. */
	static final class Cut extends EarthScenes.Scene {
		private final double dx, dz, wait;
		private final int number;
		private final double[] ground;
		private boolean cut;
		private double gone = -1;

		/** It will not fall after all. */
		void out(){
			if (cut || gone >= 0) return;
			gone = age();
			life = gone + 0.2D;
		}

		Cut(World world, double x, double y, double z, double dx, double dz, double wait, int number, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.dx = dx;
			this.dz = dz;
			this.wait = wait;
			this.number = number;
			this.tint = tint;
			life = wait + 1.5D;
			ground = new double[29];
			for (int i = 0; i < ground.length; i++) ground[i] = EarthShow.ground(world, x + dx * (i - 14), y, z + dz * (i - 14), 3, 4) + 0.03D;
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			if (cut || gone >= 0 || age() < wait) return;
			cut = true;
			double near = EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 40);
			GuardianScreen.hit(x, y + 1, z, 0.62D * near, tint);
			for (int i = GuardianBits.many(36); i > 0; i--){
				double g = GuardianBits.jitter(ArcaneRules.CUT_HALF), s = random() < 0.5D ? 1 : -1;
				GuardianBits.streak(x + dx * g, y + 0.2D, z + dz * g, -dz * s * (2 + 5 * random()) + dx * GuardianBits.jitter(6), 3 + 8 * random(), dx * s * (2 + 5 * random()) + dz * GuardianBits.jitter(6), 0.45D, 0.05D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
			}
		}

		/** A strip along the line, following the ground, as wide as it is told. from and to in blocks from its middle. */
		private void strip(Tessellator t, double[] cam, double half, double reach, double up){
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			for (int i = 0; i < ground.length; i++){
				double g = Math.max(-reach, Math.min(reach, i - 14)), w = half * (1 - Math.pow(Math.abs(g) / 14.0D, 4)), px = x + dx * g - cam[0], pz = z + dz * g - cam[2], py = ground[i] + up - cam[1];
				t.addVertex(px - dz * w, py, pz + dx * w);
				t.addVertex(px + dz * w, py, pz - dx * w);
			}
			t.draw();
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double since = age() - wait;
			if (gone >= 0) return;
			if (since < 0){
				GL11.glColor4f(INK[0], INK[1], INK[2], 0.55F);
				strip(t, cam, 0.62D, ArcaneRules.CUT_HALF * GuardianShapes.easeOut(age() / 0.28D), 0);
				return;
			}
			// a scar that closes
			GL11.glColor4f(0.02F, 0, 0.04F, 0.95F);
			strip(t, cam, 0.30D * (1 - GuardianShapes.smooth(since / 1.4D)), ArcaneRules.CUT_HALF, 0.004D);
			// ink: the blade is black before it is light
			if (since < 0.2D) blade(t, cam, 1.7D, since, INK, 0, 0.9D * (1 - since / 0.2D), 0);
		}

		/** An upright crescent that runs along the line: its head leaves first, and its tail comes after it. Bright at its edge. */
		private void blade(Tessellator t, double[] cam, double wide, double since, float[] tint, double white, double alpha, double low){
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			double head = GuardianShapes.easeOut(since / 0.09D), tail = GuardianShapes.smooth((since - 0.07D) / 0.34D), way = number % 2 == 0 ? 1 : -1;
			int n = 40;
			for (int i = 0; i <= n; i++){
				double q = i / (double)n, p = way * (GuardianShapes.lerp(tail, head, q) * 2 - 1), g = p * ArcaneRules.CUT_HALF, high = 4.8D * Math.sqrt(Math.max(0, 1 - p * p)), taper = Math.sin(Math.PI * q), thick = wide * taper, seen = Math.min(1, taper * 3);
				double px = x + dx * g - cam[0], pz = z + dz * g - cam[2], py = y - cam[1];
				GuardianDraw.colour(t, tint, white, low * seen);
				t.addVertex(px, py + Math.max(-0.2D, high - thick * 1.5D) - 0.2D, pz);
				GuardianDraw.colour(t, tint, white, alpha * seen);
				t.addVertex(px, py + high, pz);
			}
			t.draw();
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double age = age(), a = gone >= 0 ? 1 - (age - gone) / 0.2D : age < wait ? GuardianShapes.clamp(age / 0.15D) : 1 - (age - wait) / 0.12D;
			if (a <= 0) return;
			bind(LETTERS);
			t.startDrawingQuads();
			double reach = ArcaneRules.CUT_HALF * GuardianShapes.easeOut(age / 0.28D);
			double[] along = {dx, 0, dz}, side = {-dz, 0, dx};
			for (int i = -12; i <= 12; i++){
				if (Math.abs(i * 1.1D) > reach) continue;
				double g = i * 1.1D, s = 0.36D, u = (i * 5 + number * 3 & 7) / 8.0D, px = x + dx * g - cam[0], pz = z + dz * g - cam[2], py = ground[14 + (int)Math.round(g)] + 0.02D - cam[1];
				GuardianDraw.colour(t, tint, 0.35D + 0.5D * GuardianShapes.clamp((age - wait + 0.25D) / 0.25D), a);
				put(t, px, py, pz, along, side, -s, -s, u, 1);
				put(t, px, py, pz, along, side, s, -s, u + 0.125D, 1);
				put(t, px, py, pz, along, side, s, s, u + 0.125D, 0);
				put(t, px, py, pz, along, side, -s, s, u, 0);
			}
			t.draw();
			bind(GuardianDraw.SEAL);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double age = age(), since = age - wait;
			if (gone >= 0) return;
			if (since < 0){
				double k = age / wait, reach = ArcaneRules.CUT_HALF * GuardianShapes.easeOut(age / 0.28D);
				// the two edges close on the line as its time runs out
				GL11.glColor4f(tint[0], tint[1], tint[2], 0.35F);
				strip(t, cam, 0.85D * (1 - k) + 0.05D, reach, 0.01D);
				GL11.glColor4f(1, 0.85F, 1, (float)(0.35D + 0.6D * k));
				strip(t, cam, 0.05D + 0.03D * k, reach, 0.02D);
				return;
			}
			if (since < 0.41D){
				blade(t, cam, 2.6D, since, tint, 0, 0.75D, 0);
				blade(t, cam, 1.1D, since, tint, 0.45D, 0.9D, 0);
				blade(t, cam, 0.15D, since, tint, 1, 1, 0.2D);
			}
			double heat = 1 - since / 1.3D;
			if (heat <= 0) return;
			GL11.glColor4f(tint[0], tint[1], tint[2], (float)(0.7D * heat));
			strip(t, cam, 0.42D * heat, ArcaneRules.CUT_HALF, 0.012D);
			GL11.glColor4f(1, 0.9F, 1, (float)heat);
			strip(t, cam, 0.10D * heat, ArcaneRules.CUT_HALF, 0.02D);
		}
	}

	// ---------------------------------------------------------------- counterspell

	/** An eye opens before him, and looks for a spell. */
	static final class Counter extends EarthScenes.Scene {
		private final int boss;
		private double closed = -1;
		private final ArcaneSound hum;

		Counter(int boss, double x, double y, double z, float[] tint){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			life = ArcaneRules.COUNTER_END / 20.0D + 0.3D;
			hum = ArcaneSound.play("counter", boss, x, y, z, 3.0F, 1.0F, false);
		}

		@Override
		boolean warns(){
			return true;
		}

		void close(double in){
			if (closed < 0) closed = age() + in;
		}

		private double shown(){
			if (closed < 0 && (!doing(boss, BossActions.COUNTER) && age() > 0.3D || age() * 20 > ArcaneRules.COUNTER_TO)) closed = age();
			return GuardianShapes.overshoot(age() / 0.35D) * (closed < 0 ? 1 : 1 - GuardianShapes.easeIn((age() - closed) / 0.22D));
		}

		private double[][] place(){
			EntityArcaneGuardian b = ArcaneScenes.boss(boss);
			if (b == null) return new double[][]{{x, y + 2.4D, z}, {0, 0, 1}};
			double[] p = at(b);
			double yaw = Math.toRadians(b.bodyYaw), fx = -Math.sin(yaw), fz = Math.cos(yaw);
			return new double[][]{{p[0] + fx * 1.9D, p[1] + 2.5D, p[2] + fz * 1.9D}, {fx, 0, fz}};
		}

		@Override
		void tick(World world){
			if (closed >= 0 && age() >= closed) hum.fade();
			if (closed >= 0) return;
			double[] p = place()[0];
			for (int i = GuardianBits.many(3); i > 0; i--) GuardianBits.inward(p[0], p[1], p[2], 5, 0.5D, 0.05D, i == 1 ? ArcaneBody.PALE : tint);
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double k = shown();
			if (k <= 0.02D) return;
			double[][] p = place(), s = across(p[1]);
			// dark glass behind the eye, so that it reads against the sky
			t.startDrawing(GL11.GL_TRIANGLE_FAN);
			GuardianDraw.colour(t, INK, 0, 0.62D);
			double px = p[0][0] - p[1][0] * 0.08D - cam[0], py = p[0][1] - cam[1], pz = p[0][2] - p[1][2] * 0.08D - cam[2];
			t.addVertex(px, py, pz);
			for (int i = 0; i <= 40; i++){
				double a = Math.PI * 2 * i / 40;
				t.addVertex(px + s[0][0] * Math.cos(a) * 2.15D * k, py + Math.sin(a) * 2.15D * k, pz + s[0][2] * Math.cos(a) * 2.15D * k);
			}
			t.draw();
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double k = shown();
			if (k <= 0.02D) return;
			double[][] p = place(), s = across(p[1]);
			double px = p[0][0] - cam[0], py = p[0][1] - cam[1], pz = p[0][2] - cam[2], open = GuardianShapes.overshoot((age() - 0.25D) / 0.25D);
			bind(RING);
			seal(t, px, py, pz, s[0], s[1], 2.4D * k, age() * 1.3D, tint, 0.15D, 0.95D);
			seal(t, px - p[1][0] * 0.3D, py, pz - p[1][2] * 0.3D, s[0], s[1], 3.1D * k, -age() * 0.8D, tint, 0, 0.55D);
			bind(EYE);
			// the lids: it is as tall as it is open
			double[] up = {s[1][0] * open, s[1][1] * open, s[1][2] * open};
			seal(t, px + p[1][0] * 0.06D, py, pz + p[1][2] * 0.06D, s[0], up, 1.75D * k, 0, ArcaneBody.PALE, 0.35D, 1);
			bind(GuardianDraw.SEAL);
		}

		@Override
		double dark(){
			return 0.45D * GuardianShapes.clamp(shown());
		}
	}

	/** The spell he swallowed: chains of light from its caster into the eye, and the caster's seal breaks. */
	static final class Countered extends EarthScenes.Scene {
		private final int boss;

		Countered(int boss, double x, double y, double z, float[] tint){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			life = 0.9D;
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			EntityArcaneGuardian b = ArcaneScenes.boss(boss);
			double k = age() / 0.55D;
			if (b == null || k >= 1) return;
			double[] me = at(b), a = {x - cam[0], y + 1.1D - cam[1], z - cam[2]}, c = {me[0] - cam[0], me[1] + 2.5D - cam[1], me[2] - cam[2]};
			double head = GuardianShapes.easeOut(k * 3.5D), tail = GuardianShapes.easeIn((k - 0.35D) / 0.65D);
			t.startDrawingQuads();
			soft(t, between(a, c, tail), between(a, c, head), 0.55D, 0.95D, tint, 0.2D, 0.35D, 0.75D);
			for (int n = 0; n < 4; n++){
				double[] before = null;
				for (int i = 0; i <= 14; i++){
					double p = GuardianShapes.lerp(tail, head, i / 14.0D), bow = Math.sin(Math.PI * p), jx = (h(frame() + n, i, 1) - 0.5D) * 1.1D * bow, jy = (h(frame() + n, i, 2) - 0.5D) * 1.1D * bow, jz = (h(frame() + n, i, 3) - 0.5D) * 1.1D * bow;
					double[] now = {GuardianShapes.lerp(a[0], c[0], p) + jx, GuardianShapes.lerp(a[1], c[1], p) + jy, GuardianShapes.lerp(a[2], c[2], p) + jz};
					if (before != null){
						GuardianDraw.colour(t, tint, n == 0 ? 0.9D : 0.2D, 1 - k);
						GuardianDraw.line(t, before, now, n == 0 ? 0.07D : 0.10D, n == 0 ? 0.07D : 0.10D);
					}
					before = now;
				}
			}
			t.draw();
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double k = age() / life;
			bind(SEAL);
			seal(t, x - cam[0], y + 0.06D - cam[1], z - cam[2], X, Z, 2.2D + 0.8D * GuardianShapes.easeOut(k), 3 * (1 - GuardianShapes.easeOut(k)), GuardianDraw.DANGER, 0.2D, 0.9D * (1 - k));
			bind(GuardianDraw.SEAL);
		}
	}

	// ---------------------------------------------------------------- the veil

	/** He goes into a slit in the air, thin as the edge of a page, and comes out of another. */
	static final class Veil extends EarthScenes.Scene {
		private final double[] to;

		Veil(double[] from, double[] to, float[] tint){
			x = from[0];
			y = from[1];
			z = from[2];
			this.to = to;
			this.tint = tint;
			life = 0.75D;
			for (int i = GuardianBits.many(22); i > 0; i--){
				double k = random(), v = 9;
				double[] d = GuardianShapes.unit(new double[]{to[0] - x, to[1] - y, to[2] - z});
				GuardianBits.streak(GuardianShapes.lerp(x, to[0], k) + GuardianBits.jitter(0.6D), GuardianShapes.lerp(y, to[1], k) + 0.4D + 2.8D * random(), GuardianShapes.lerp(z, to[2], k) + GuardianBits.jitter(0.6D), d[0] * v, d[1] * v + 1, d[2] * v, 0.4D, 0.045D, i % 3 == 0 ? ArcaneBody.PALE : tint);
			}
		}

		private void slit(Tessellator t, double[] cam, double[][] view, double px, double py, double pz, double k, double half, float[] tint, double white, double alpha){
			if (k <= 0 || k >= 1) return;
			double open = Math.sin(Math.PI * Math.sqrt(k)), tall = 2.6D * (0.5D + 0.5D * open), cx = px - cam[0], cy = py + 2.0D - cam[1], cz = pz - cam[2];
			t.startDrawing(GL11.GL_TRIANGLE_STRIP);
			GuardianDraw.colour(t, tint, white, alpha);
			for (int i = 0; i <= 20; i++){
				double p = i / 20.0D * 2 - 1, w = half * open * (1 - p * p);
				t.addVertex(cx - view[0][0] * w, cy + p * tall, cz - view[0][2] * w);
				t.addVertex(cx + view[0][0] * w, cy + p * tall, cz + view[0][2] * w);
			}
			t.draw();
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double a = age() / 0.4D, b = (age() - 0.16D) / 0.5D;
			slit(t, cam, view, x, y, z, a, 0.62D, tint, 0.1D, 0.9D);
			slit(t, cam, view, to[0], to[1], to[2], b, 0.62D, tint, 0.1D, 0.9D);
			GuardianDraw.normal();
			slit(t, cam, view, x, y, z, a, 0.40D, INK, 0, 1);
			slit(t, cam, view, to[0], to[1], to[2], b, 0.40D, INK, 0, 1);
			GuardianDraw.additive();
			slit(t, cam, view, x, y, z, a, 0.10D, tint, 0.95D, 1);
			slit(t, cam, view, to[0], to[1], to[2], b, 0.10D, tint, 0.95D, 1);
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double k = (age() - 0.12D) / 0.55D;
			if (k <= 0 || k >= 1) return;
			bind(RING);
			seal(t, to[0] - cam[0], to[1] + 0.06D - cam[1], to[2] - cam[2], X, Z, 2.6D * GuardianShapes.easeOut(k), 2 * k, tint, 0.2D, 1 - k);
			bind(GuardianDraw.SEAL);
		}
	}

	/** A seal on the ground that bursts upward when its ring has closed. */
	static final class Strike extends EarthScenes.Scene {
		private final double radius, wait;
		private boolean burst;
		private double gone = -1;

		/** It will not burst after all. */
		void out(){
			if (burst || gone >= 0) return;
			gone = age();
			life = gone + 0.25D;
		}

		Strike(double x, double y, double z, double radius, double wait, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.radius = radius;
			this.wait = wait;
			this.tint = tint;
			life = wait + 0.6D;
		}

		@Override
		boolean warns(){
			return true;
		}

		@Override
		void tick(World world){
			if (burst || gone >= 0 || age() < wait) return;
			burst = true;
			GuardianScreen.hit(x, y + 1, z, 0.34D * EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 18), tint);
			for (int i = GuardianBits.many(22); i > 0; i--){
				double a = random() * Math.PI * 2, r = radius * Math.sqrt(random());
				GuardianBits.streak(x + Math.cos(a) * r, y + 0.2D, z + Math.sin(a) * r, GuardianBits.jitter(2), 7 + 9 * random(), GuardianBits.jitter(2), 0.5D, 0.055D, i % 3 == 0 ? ArcaneBody.PALE : tint);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			if (gone >= 0 || age() > wait) return;
			t.startDrawing(GL11.GL_TRIANGLE_FAN);
			GuardianDraw.colour(t, INK, 0, 0.5D * GuardianShapes.clamp(age() / 0.2D));
			t.addVertex(x - cam[0], y + 0.035D - cam[1], z - cam[2]);
			for (int i = 0; i <= 40; i++) t.addVertex(x + Math.cos(Math.PI * 2 * i / 40) * radius - cam[0], y + 0.035D - cam[1], z - Math.sin(Math.PI * 2 * i / 40) * radius - cam[2]);
			t.draw();
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double k = age() / wait, out = gone >= 0 ? (age() - gone) / 0.25D : (age() - wait) / 0.3D;
			if (out >= 1) return;
			bind(SEAL);
			seal(t, x - cam[0], y + 0.05D - cam[1], z - cam[2], X, Z, radius * 1.06D * GuardianShapes.overshoot(age() / 0.2D) * (out > 0 ? 1 + 0.4D * out : 1), age() * (1 + 3 * k), tint, 0.15D + 0.4D * GuardianShapes.clamp(k), out > 0 ? 1 - out : 0.9D);
			bind(GuardianDraw.SEAL);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			if (gone >= 0) return;
			double k = age() / wait, cx = x - cam[0], cy = y + 0.06D - cam[1], cz = z - cam[2];
			if (k < 1){
				double r = radius * (2.1D - 1.1D * k);
				GuardianDraw.ring(t, cx, cy, cz, radius * 0.94D, radius, GuardianDraw.DANGER, 0.25D, 0.2D, 0.9D);
				GuardianDraw.ring(t, cx, cy, cz, r - 0.09D, r, tint, 0.6D, 0.1D, 0.9D * k);
				return;
			}
			double o = (age() - wait) / 0.5D;
			if (o >= 1) return;
			GuardianDraw.wall(t, cx, cy, cz, radius * (0.9D - 0.4D * o), radius * (0.7D - 0.4D * o), 6.5D * GuardianShapes.easeOut(o * 2), tint, 0.3D, 0.9D * (1 - o), frame());
			t.startDrawingQuads();
			for (int i = 0; i < 2; i++){
				double w = radius * (i == 0 ? 0.95D : 0.42D) * (1 - o), top = 11 * GuardianShapes.easeOut(o * 2.5D);
				double[] foot = {cx, cy, cz}, waist = {cx, cy + top * 0.3D, cz}, tip = {cx, cy + top, cz};
				soft(t, foot, waist, w * 1.15D, w, tint, i == 0 ? 0.1D : 1, (i == 0 ? 0.8D : 1) * (1 - o), (i == 0 ? 0.8D : 1) * (1 - o));
				soft(t, waist, tip, w, w * 0.2D, tint, i == 0 ? 0.1D : 1, (i == 0 ? 0.8D : 1) * (1 - o), 0);
			}
			t.draw();
		}
	}

	// ---------------------------------------------------------------- the domain

	/** His library, without end: a night of ink around, shelves that turn, and his seals in the sky. */
	static final class Domain extends EarthScenes.Scene {
		private final int boss;
		private double alone;
		private final ArcaneSound hum;
		private final double radius;
		private final List<double[]> floor = new ArrayList<double[]>();
		private final GuardianRock.Look shelf = new GuardianRock.Look(), wood = new GuardianRock.Look();
		private double ending;

		Domain(World world, int boss, double x, double y, double z, double radius, double last, float[] tint){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.radius = radius;
			this.tint = tint;
			// the server says when it is over; this is for when it does not
			life = last + 1.5D;
			ending = last + 0.6D;
			hum = ArcaneSound.play("library", 0, x, y + 4, z, 2.5F, 1.0F, true);
			shelf.block = Blocks.bookshelf;
			wood.block = Blocks.planks;
			wood.meta = 5;
			int n = (int)radius, bx = MathHelper.floor_double(x), bz = MathHelper.floor_double(z);
			for (int i = -n; i <= n; i++) for (int j = -n; j <= n; j++){
				double px = bx + i + 0.5D, pz = bz + j + 0.5D, d = Math.hypot(px - x, pz - z);
				if (d < radius - 0.4D) floor.add(new double[]{px, EarthShow.ground(world, px, y, pz, 4, 5) + 0.025D, pz, d});
			}
		}

		@Override
		boolean warns(){
			return true;
		}

		void shatter(){
			if (age() > ending) return;
			ending = age();
			life = age() + 0.9D;
			hum.fade();
			double inside = EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 48);
			for (int i = 0; i < 3; i++) EarthEffects.add(new Shards(x, y + 1, z, radius * (0.95D - 0.2D * i), 90, i == 0 ? 6 : 3, 1.1D, 1.5D, i == 0 ? tint : ArcaneBody.PALE));
			EarthEffects.add(Pages.thrown(x, y + 7, z, 70, 14, 2, 4.0D, tint));
			GuardianScreen.hit(x, y + 6, z, 0.95D * inside, tint);
		}

		/** 0 closed, 1 whole. It spreads from him over the ground and closes overhead. */
		private double open(){
			return GuardianShapes.easeOut(age() / 0.7D);
		}

		private double fade(){
			return 1 - GuardianShapes.smooth((age() - ending) / 0.55D);
		}

		private double[] sphere(double[] cam, double r, double a, double up){
			return new double[]{x - cam[0] + Math.cos(a) * Math.cos(up) * r, y - cam[1] + Math.sin(up) * r, z - cam[2] + Math.sin(a) * Math.cos(up) * r};
		}

		@Override
		void tick(World world){
			if (age() > ending) hum.fade();
			// he was taken away in the middle of it: his library goes too
			if (ArcaneScenes.boss(boss) != null) alone = age();
			else if (age() - alone > 1.5D) shatter();
			for (int i = GuardianBits.many(3); i > 0; i--){
				double a = random() * Math.PI * 2, r = radius * Math.sqrt(random());
				GuardianBits.mote(x + Math.cos(a) * r, y + 0.2D, z + Math.sin(a) * r, 0, 0.9D, 0, 2.4D, 0.05D, i == 1 ? ArcaneBody.PALE : tint);
			}
		}

		@Override
		void marks(Tessellator t, double[] cam){
			double f = fade(), k = open(), top = Math.PI / 2 * GuardianShapes.smooth(age() / 0.75D), r = radius * (0.55D + 0.45D * k);
			if (f <= 0) return;
			int across = 40, high = 12;
			for (int j = 0; j < high; j++){
				double u0 = -0.32D + (top + 0.32D) * j / high, u1 = -0.32D + (top + 0.32D) * (j + 1) / high;
				t.startDrawing(GL11.GL_TRIANGLE_STRIP);
				for (int i = 0; i <= across; i++){
					double a = Math.PI * 2 * i / across, fog = 0.5D + 0.5D * Math.sin(a * 3 + 2 * Math.sin(u0 * 4) + age() * 0.35D);
					for (int e = 0; e < 2; e++){
						double u = e == 0 ? u0 : u1, low = Math.max(0, 1 - Math.max(0, u) / 0.75D), g = low * (0.30D + 0.25D * fog);
						double[] p = sphere(cam, r, a, u);
						t.setColorRGBA_F((float)(0.025D + 0.62D * tint[0] * g), (float)(0.008D + 0.45D * tint[1] * g), (float)(0.055D + 0.62D * tint[2] * g), (float)(0.985D * f));
						t.addVertex(p[0], p[1], p[2]);
					}
				}
				t.draw();
			}
			t.startDrawingQuads();
			for (double[] c : floor){
				double in = GuardianShapes.clamp((radius * k - c[3]) * 0.6D) * f;
				if (in <= 0) continue;
				double v = 0.03D + 0.025D * h(MathHelper.floor_double(c[0]), MathHelper.floor_double(c[2]), 1);
				t.setColorRGBA_F((float)(v * 1.3D), (float)(v * 0.5D), (float)(v * 2.6D), (float)(0.90D * in));
				double cx = c[0] - cam[0], cy = c[1] - cam[1], cz = c[2] - cam[2];
				t.addVertex(cx - 0.5D, cy, cz - 0.5D);
				t.addVertex(cx - 0.5D, cy, cz + 0.5D);
				t.addVertex(cx + 0.5D, cy, cz + 0.5D);
				t.addVertex(cx + 0.5D, cy, cz - 0.5D);
			}
			t.draw();
		}

		@Override
		void stones(Tessellator t, double[] cam){
			double f = fade();
			if (f <= 0.02D) return;
			int rings = AMCore.config.LowGFX() ? 2 : 4;
			for (int ring = 0; ring < rings; ring++){
				int n = 9 + ring * 2;
				double r = radius * (0.90D - 0.10D * ring), high = 2.6D + 3.4D * ring, way = ring % 2 == 0 ? 1 : -1;
				for (int i = 0; i < n; i++){
					double k = GuardianShapes.overshoot((age() - 0.35D - 0.05D * i - 0.1D * ring) / 0.4D) * f;
					if (k <= 0.02D) continue;
					double a = Math.PI * 2 * i / n + way * age() * 0.10D * (1 + 0.3D * ring), bob = 0.4D * Math.sin(age() * 1.1D + i * 1.7D);
					double[] m = GuardianShapes.scaled(GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(x + Math.cos(a) * r - cam[0], y + high + bob - cam[1], z + Math.sin(a) * r - cam[2]), 1, -Math.toDegrees(a)), 2, 9 * Math.sin(i * 2.3D + age() * 0.4D)), k);
					// a case of books, two wide and three high, between boards
					for (int b = 0; b < 6; b++) GuardianRock.cube(t, GuardianShapes.moved(m, 0, (b / 2 - 1) * 1.0D, b % 2 - 0.5D), 0.34D, 0.5D, 0.5D, shelf, false);
					GuardianRock.cube(t, GuardianShapes.moved(m, 0, 1.6D, 0), 0.44D, 0.1D, 1.12D, wood, true);
					GuardianRock.cube(t, GuardianShapes.moved(m, 0, -1.6D, 0), 0.44D, 0.1D, 1.12D, wood, true);
				}
			}
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double f = fade(), k = GuardianShapes.overshoot((age() - 0.3D) / 0.5D) * f;
			if (k <= 0) return;
			double cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			bind(SEAL);
			seal(t, cx, cy + radius * 0.86D, cz, X, Z, 8.5D * k, age() * 0.25D, tint, 0.2D, 0.85D * f);
			seal(t, cx, cy + 0.05D, cz, X, Z, radius * 0.62D * k, -age() * 0.18D, tint, 0.05D, 0.5D * f);
			bind(RING);
			seal(t, cx, cy + radius * 0.80D, cz, X, Z, 5.0D * k, -age() * 0.5D, ArcaneBody.PALE, 0.2D, 0.7D * f);
			for (int i = 0; i < 4; i++){
				double a = Math.PI / 2 * i + 0.6D + age() * 0.04D;
				double[] in = {-Math.cos(a), 0, -Math.sin(a)};
				double[][] s = across(in);
				bind(i % 2 == 0 ? EYE : RING);
				seal(t, cx - in[0] * radius * 0.93D, cy + 6.5D, cz - in[2] * radius * 0.93D, s[0], s[1], 4.0D * k, i % 2 == 0 ? 0 : age() * 0.4D, tint, 0.1D, 0.55D * f);
			}
			bind(LETTERS);
			double[][] view = GuardianDraw.view();
			t.startDrawingQuads();
			for (int i = GuardianBits.many(90); i > 0; i--){
				double up = (h(8, i, 1) + age() * 0.03D * (1 + h(8, i, 2))) % 1.0D, a = h(8, i, 3) * Math.PI * 2 + age() * 0.08D, r = radius * (0.45D + 0.45D * h(8, i, 4));
				double lx = cx + Math.cos(a) * r, ly = cy + 0.5D + 13 * up, lz = cz + Math.sin(a) * r, far = GuardianShapes.clamp((Math.sqrt(lx * lx + ly * ly + lz * lz) - 3.5D) / 4);
				// not in the face of whoever looks
				if (far <= 0) continue;
				GuardianDraw.colour(t, i % 4 == 0 ? GuardianDraw.GOLD : i % 2 == 0 ? ArcaneBody.PALE : tint, 0.2D, 0.75D * f * k * far * Math.sin(Math.PI * up));
				letter(t, view, lx, ly, lz, 0.2D + 0.2D * h(8, i, 5), i);
			}
			t.draw();
			bind(GuardianDraw.SEAL);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double f = fade(), k = open();
			if (f <= 0) return;
			// threads of light between the slabs of the floor
			t.startDrawingQuads();
			for (double[] c : floor){
				int gx = MathHelper.floor_double(c[0]), gz = MathHelper.floor_double(c[2]);
				if ((gx & 1) != 0 && (gz & 1) != 0) continue;
				double in = GuardianShapes.clamp((radius * k - c[3]) * 0.6D) * f, wave = Math.max(0, 1 - Math.abs(c[3] - (age() * 9) % (radius * 1.6D)) / 1.6D), cx = c[0] - 0.5D - cam[0], cy = c[1] + 0.006D - cam[1], cz = c[2] - 0.5D - cam[2], w = 0.022D;
				if (in <= 0) continue;
				GuardianDraw.colour(t, tint, 0.15D + 0.5D * wave, (0.30D + 0.6D * wave) * in);
				if ((gx & 1) == 0) quad(t, cx - w, cx + w, cy, cz, cz + 1);
				if ((gz & 1) == 0) quad(t, cx, cx + 1, cy, cz - w, cz + w);
			}
			for (int i = GuardianBits.many(240); i > 0; i--){
				double a = h(4, i, 1) * Math.PI * 2 + age() * 0.01D, up = Math.asin(h(4, i, 2)), s = (0.035D + 0.09D * Math.pow(h(4, i, 3), 5)) * (0.6D + 0.4D * Math.sin(age() * 3 + i));
				double[] p = sphere(cam, radius * 0.985D, a, up);
				GuardianDraw.colour(t, i % 3 == 0 ? tint : ArcaneBody.PALE, 0.6D, f * GuardianShapes.clamp((age() - 0.4D) * 2));
				for (int c = 0; c < 4; c++){
					double q = Math.PI / 2 * c;
					t.addVertex(p[0] + (view[0][0] * Math.cos(q) + view[1][0] * Math.sin(q)) * s, p[1] + view[1][1] * Math.sin(q) * s, p[2] + (view[0][2] * Math.cos(q) + view[1][2] * Math.sin(q)) * s);
				}
			}
			t.draw();
			// its edge
			GuardianDraw.wall(t, x - cam[0], y + 0.03D - cam[1], z - cam[2], radius * k - 0.15D, radius * k - 0.3D, age() < 0.7D ? 7 : 1.6D, tint, 0.2D, 0.55D * f, frame());
		}

		private static void quad(Tessellator t, double x0, double x1, double y, double z0, double z1){
			t.addVertex(x0, y, z0);
			t.addVertex(x0, y, z1);
			t.addVertex(x1, y, z1);
			t.addVertex(x1, y, z0);
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double k = age() / 0.5D;
			if (k >= 1) return;
			GuardianDraw.colour(t, tint, 0.7D, 1 - k);
			GuardianDraw.sprite(t, view, x - cam[0], y + 2.5D - cam[1], z - cam[2], 12 * GuardianShapes.easeOut(k), 0.3D * k);
		}
	}

	// ---------------------------------------------------------------- the beam

	/** It gathers behind three seals, looses, and follows. The server says where it goes. */
	static final class Beam extends EarthScenes.Scene {
		final int boss;
		private double[] was, now;
		private double told, ended = -1;
		private boolean burns, loosed;
		private ArcaneSound hum;
		private final double feet;
		/** Where it met something: x, y, z, when. */
		private final List<double[]> burnt = new ArrayList<double[]>();

		Beam(int boss, double x, double y, double z, float[] tint){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			life = ArcaneRules.BEAM_END / 20.0D + 0.5D;
			feet = y;
			// its sounds are played here, for they stop when it is broken; it swells for 2.4 s, and fires a little sooner
			hum = ArcaneSound.play("gather", boss, x, y, z, 4.0F, 1.12F, false);
		}

		@Override
		boolean warns(){
			return true;
		}

		/** origin x, y, z, direction x, y, z, length, 1 while it burns */
		void at(double[] v){
			was = now == null ? v : current();
			now = v;
			told = age();
			x = v[0];
			y = v[1];
			z = v[2];
			if (v[7] > 0 && !loosed){
				loosed = true;
				hum = ArcaneSound.play("beam", boss, v[0], v[1], v[2], 6.0F, 1.0F, false);
				GuardianScreen.hit(v[0], v[1], v[2], 0.9D * EarthEffects.felt(Minecraft.getMinecraft(), v[0], v[1], v[2], 48), tint);
				EarthEffects.add(new EarthScenes.Shout(v[0], v[1], v[2], tint, 0.6D));
			}
			burns = v[7] > 0;
		}

		void end(){
			if (ended < 0) ended = age();
		}

		/** How thick its heart is there. */
		private double heart(double g){
			return 0.62D + 0.13D * Math.sin(g * 1.9D - age() * 42) + 0.10D * Math.sin(g * 0.7D - age() * 27 + 2);
		}

		private double[] current(){
			double k = GuardianShapes.clamp((age() - told) / 0.1D);
			double[] out = new double[8];
			for (int i = 0; i < 8; i++) out[i] = GuardianShapes.lerp(was[i], now[i], k);
			return out;
		}

		private double strength(){
			if (ended < 0 && (loosed && age() - told > 0.3D || age() > 0.4D && !doing(boss, BossActions.BEAM))) ended = age();
			return ended < 0 ? 1 : 1 - GuardianShapes.smooth((age() - ended) / 0.3D);
		}

		@Override
		void tick(World world){
			if (strength() < 1) hum.fade();
			if (now == null || ended >= 0) return;
			double[] c = current();
			if (!burns){
				for (int i = GuardianBits.many(6); i > 0; i--) GuardianBits.inward(c[0], c[1], c[2], 5.5D, 0.4D, 0.06D, i % 3 == 0 ? ArcaneBody.PALE : tint);
				return;
			}
			double[] e = {c[0] + c[3] * c[6], c[1] + c[4] * c[6], c[2] + c[5] * c[6]};
			if (c[6] < ArcaneRules.BEAM_LENGTH - 0.5D) burnt.add(new double[]{e[0], e[1] + 0.05D, e[2], age()});
			for (int i = GuardianBits.many(9); i > 0; i--){
				GuardianBits.streak(e[0], e[1], e[2], GuardianBits.jitter(8) - c[3] * 5, GuardianBits.jitter(8) + 2, GuardianBits.jitter(8) - c[5] * 5, 0.4D, 0.06D, i % 3 == 0 ? GuardianDraw.WHITE : tint);
				double g = c[6] * random();
				GuardianBits.mote(c[0] + c[3] * g + GuardianBits.jitter(1), c[1] + c[4] * g + GuardianBits.jitter(1), c[2] + c[5] * g + GuardianBits.jitter(1), c[3] * 7, c[4] * 7, c[5] * 7, 0.5D, 0.05D, tint);
			}
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double s = strength();
			if (now == null || s <= 0) return;
			double[] c = current(), d = {c[3], c[4], c[5]};
			double[][] a = across(d);
			for (int i = 0; i < 4; i++){
				double k = GuardianShapes.overshoot((age() - 0.15D - i * 0.38D) / 0.3D) * s, off = 0.2D + i * 1.05D, size = (burns ? 1.25D : 1) * (i == 0 ? 1.0D : 1.0D + 0.55D * i);
				if (k <= 0) continue;
				bind(i % 2 == 0 ? SEAL : RING);
				seal(t, c[0] + d[0] * off - cam[0], c[1] + d[1] * off - cam[1], c[2] + d[2] * off - cam[2], a[0], a[1], size * k, (i % 2 == 0 ? 1 : -1) * age() * (burns ? 7 : 2), i % 2 == 0 ? tint : ArcaneBody.PALE, 0.2D, 0.9D);
			}
			bind(GuardianDraw.SEAL);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double s = strength();
			if (now == null || s <= 0) return;
			double[] c = current(), d = {c[3], c[4], c[5]}, a = {c[0] - cam[0], c[1] - cam[1], c[2] - cam[2]}, b = {a[0] + d[0] * c[6], a[1] + d[1] * c[6], a[2] + d[2] * c[6]};
			t.startDrawingQuads();
			if (!loosed){
				// where it will go
				double k = age() * 20 / ArcaneRules.BEAM_FIRE;
				GuardianDraw.colour(t, GuardianDraw.DANGER, 0.2D, 0.15D + 0.45D * k);
				GuardianDraw.line(t, a, b, 0.03D + 0.07D * k, 0.03D + 0.07D * k);
				t.draw();
				return;
			}
			double fired = age() - ArcaneRules.BEAM_FIRE / 20.0D, w = ArcaneRules.BEAM_WIDTH * s * (0.92D + 0.08D * h(frame(), 1, 1)) * (1 + 0.7D * Math.max(0, 1 - fired / 0.25D));
			double[] neck = between(a, b, Math.min(1, 2.5D / Math.max(2.5D, c[6])));
			for (double[] l : new double[][]{{3.4D, 0, 0.35D}, {2.0D, 0, 0.75D}, {1.35D, 0.35D, 0.9D}}){
				soft(t, a, neck, w * l[0] * 0.3D, w * l[0], tint, l[1], l[2] * s, l[2] * s);
				soft(t, neck, b, w * l[0], w * l[0], tint, l[1], l[2] * s, l[2] * s);
			}
			// its heart is never still: knots of light run down it
			int parts = AMCore.config.LowGFX() ? 16 : 40;
			for (int i = 0; i < parts; i++){
				double k0 = i / (double)parts, k1 = (i + 1.0D) / parts, g0 = k0 * c[6], g1 = k1 * c[6];
				double r0 = heart(g0) * w * Math.min(1, 0.3D + g0 * 0.28D), r1 = heart(g1) * w * Math.min(1, 0.3D + g1 * 0.28D);
				soft(t, between(a, b, k0), between(a, b, k1), r0, r1, tint, 1, s, s);
				GuardianDraw.colour(t, tint, 1, 0.9D * s);
				GuardianDraw.line(t, between(a, b, k0), between(a, b, k1), r0 * 0.42D, r1 * 0.42D);
			}
			// slivers that outrun it
			double[][] rim = across(d);
			for (int i = 0; i < 18; i++){
				double k = (h(6, i, 1) + age() * (1.6D + h(6, i, 2))) % 1.0D, p = h(6, i, 3) * Math.PI * 2, r = w * (0.75D + 0.5D * h(6, i, 4)), long1 = Math.min(1, k + 3.5D / Math.max(4, c[6]));
				double[] o = {(rim[0][0] * Math.cos(p) + rim[1][0] * Math.sin(p)) * r, (rim[0][1] * Math.cos(p) + rim[1][1] * Math.sin(p)) * r, (rim[0][2] * Math.cos(p) + rim[1][2] * Math.sin(p)) * r}, q0 = between(a, b, k), q1 = between(a, b, long1);
				for (int j = 0; j < 3; j++){
					q0[j] += o[j];
					q1[j] += o[j];
				}
				GuardianDraw.colour(t, i % 2 == 0 ? ArcaneBody.PALE : tint, 0.7D, 0.8D * s * Math.sin(Math.PI * k));
				GuardianDraw.line(t, q0, q1, 0, 0.05D);
			}
			// the ground under it is lit
			double floor = feet + 0.04D - cam[1];
			double[] low = {a[0], floor, a[2]}, out = {b[0], floor, b[2]}, flat = GuardianShapes.unit(new double[]{-(b[2] - a[2]), 0, b[0] - a[0]});
			for (int side = -1; side <= 1; side += 2){
				GuardianDraw.colour(t, tint, 0.1D, 0.5D * s);
				t.addVertex(low[0], floor, low[2]);
				GuardianDraw.colour(t, tint, 0, 0);
				t.addVertex(low[0] + flat[0] * 3.2D * side, floor, low[2] + flat[2] * 3.2D * side);
				t.addVertex(out[0] + flat[0] * 3.2D * side, floor, out[2] + flat[2] * 3.2D * side);
				GuardianDraw.colour(t, tint, 0.1D, 0.5D * s);
				t.addVertex(out[0], floor, out[2]);
			}
			// and where it met the ground it still burns
			for (int i = 1; i < burnt.size(); i++){
				double[] m = burnt.get(i - 1), n = burnt.get(i);
				double heat = 1 - (age() - n[3]) / 1.1D;
				if (heat <= 0 || Math.abs(m[0] - n[0]) + Math.abs(m[2] - n[2]) > 6) continue;
				double[] p = {m[0] - cam[0], m[1] - cam[1], m[2] - cam[2]}, q1 = {n[0] - cam[0], n[1] - cam[1], n[2] - cam[2]};
				soft(t, p, q1, 0.9D * heat, 0.9D * heat, tint, 0.2D, 0.9D * heat, 0.9D * heat);
				soft(t, p, q1, 0.25D * heat, 0.25D * heat, tint, 1, heat, heat);
			}
			// two threads wound around it
			double[][] q = across(d);
			for (int n = 0; n < 3; n++){
				double[] before = null;
				int steps = AMCore.config.LowGFX() ? 24 : 60;
				for (int i = 0; i <= steps; i++){
					double g = c[6] * i / steps, r = w * 1.45D * Math.min(1, g / 2.5D), p = g * 0.75D - age() * 26 + n * Math.PI * 2 / 3;
					double[] at = {a[0] + d[0] * g + (q[0][0] * Math.cos(p) + q[1][0] * Math.sin(p)) * r, a[1] + d[1] * g + (q[0][1] * Math.cos(p) + q[1][1] * Math.sin(p)) * r, a[2] + d[2] * g + (q[0][2] * Math.cos(p) + q[1][2] * Math.sin(p)) * r};
					GuardianDraw.colour(t, ArcaneBody.PALE, 0.4D, 0.55D * s);
					if (before != null) GuardianDraw.line(t, before, at, 0.028D, 0.028D);
					before = at;
				}
			}
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double s = strength();
			if (now == null || s <= 0) return;
			double[] c = current();
			double k = GuardianShapes.clamp(age() * 20 / ArcaneRules.BEAM_FIRE);
			GuardianDraw.colour(t, tint, 0.6D, s);
			GuardianDraw.sprite(t, view, c[0] - cam[0], c[1] - cam[1], c[2] - cam[2], (loosed ? 2.8D : 0.4D + 2.0D * k) * (0.85D + 0.3D * h(frame(), 2, 2)), age());
			if (loosed) GuardianDraw.sprite(t, view, c[0] + c[3] * c[6] - cam[0], c[1] + c[4] * c[6] - cam[1], c[2] + c[5] * c[6] - cam[2], 3.6D * (0.8D + 0.4D * h(frame(), 3, 2)), -age() * 2);
		}

		@Override
		double dark(){
			return (loosed ? 0.15D : 0.85D) * GuardianShapes.clamp(age()) * strength();
		}
	}

	// ---------------------------------------------------------------- the ward

	/** The sigil that stops a spell shows for a moment between him and whoever looks. */
	static final class Ward extends EarthScenes.Scene {
		private final int boss;
		/** 1 struck, 2 raised, 3 it drank the spell. */
		private final int what;

		Ward(int boss, double x, double y, double z, int what, float[] tint){
			this.boss = boss;
			this.x = x;
			this.y = y;
			this.z = z;
			this.what = what;
			this.tint = tint;
			life = what == 1 ? 0.45D : 0.9D;
		}

		@Override
		void seals(Tessellator t, double[] cam){
			EntityArcaneGuardian b = ArcaneScenes.boss(boss);
			double[] p = b == null ? new double[]{x, y, z} : at(b);
			double k = age() / life, cx = p[0] - cam[0], cy = p[1] + 2.1D - cam[1], cz = p[2] - cam[2];
			if (what == 2){
				// three rings that pass over him
				bind(RING);
				for (int i = 0; i < 3; i++) seal(t, cx, cy - 2 + 4.4D * GuardianShapes.smooth(k * 1.3D - i * 0.12D), cz, X, Z, 2.0D, age() * 3 * (i % 2 == 0 ? 1 : -1), tint, 0.25D, Math.sin(Math.PI * GuardianShapes.clamp(k)));
				bind(GuardianDraw.SEAL);
				return;
			}
			double[] d = GuardianShapes.unit(new double[]{-cx, -cy, -cz});
			double[][] s = across(d);
			bind(SEAL);
			double size = what == 1 ? 1.5D + 0.9D * GuardianShapes.easeOut(k) : 2.6D * (1 - GuardianShapes.easeIn(k));
			seal(t, cx + d[0] * 1.5D, cy + d[1] * 1.5D, cz + d[2] * 1.5D, s[0], s[1], size, (what == 1 ? 1 : -5) * age(), tint, 0.3D, what == 1 ? 1 - k : 0.95D);
			bind(GuardianDraw.SEAL);
		}
	}

	// ---------------------------------------------------------------- dying

	/** Three seals close around him and break one by one; his book gives up every page, and light takes the rest. */
	static final class Death extends EarthScenes.Scene {
		private static final int[] BREAKS = {26, 46, 64};
		private int broken;
		private boolean burst;

		Death(double x, double y, double z){
			this.x = x;
			this.y = y;
			this.z = z;
			tint = ArcaneBody.VIOLET;
			life = ArcaneRules.DIE_BURST / 20.0D + 4.5D;
		}

		private double tick(){
			return age() * 20;
		}

		@Override
		void tick(World world){
			double tick = tick(), near = EarthEffects.felt(Minecraft.getMinecraft(), x, y, z, 48);
			if (broken < 3 && tick >= BREAKS[broken]){
				EarthEffects.add(new Shards(x, y + 1.2D + broken, z, 2.4D, 46, 6, 0.42D, 1.2D, broken == 1 ? ArcaneBody.PALE : tint));
				EarthEffects.add(Pages.thrown(x, y + 1.6D, z, 34, 7, 4, 3.4D, tint));
				GuardianScreen.hit(x, y + 2, z, 0.42D * near, tint);
				broken++;
			}
			if (tick < ArcaneRules.DIE_BURST){
				if (tick > 56 && GuardianBits.many(1) > 0 && (int)tick % 3 == 0) EarthEffects.add(Pages.thrown(x, y + 0.6D + 3.4D * GuardianShapes.clamp((tick - 58) / 34.0D), z, 7, 3.5D, 5, 2.6D, tint));
				if (tick > 84) for (int i = GuardianBits.many(10); i > 0; i--) GuardianBits.inward(x, y + 3.4D, z, 8, 0.35D, 0.08D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
				return;
			}
			if (!burst){
				burst = true;
				double cy = y + 3.4D;
				EarthEffects.add(new EarthScenes.Shout(x, cy, z, ArcaneBody.PALE, 1.4D));
				EarthEffects.add(new EarthScenes.Blow(x, y, z, 1.1D, tint));
				EarthEffects.add(new Shards(x, cy, z, 0.5D, 110, 17, 0.5D, 1.8D, tint));
				EarthEffects.add(Pages.thrown(x, cy, z, 150, 15, 9, 4.4D, ArcaneBody.PALE));
				GuardianScreen.hit(x, cy, z, 1.1D * near, ArcaneBody.PALE);
			}
			if (tick < ArcaneRules.DIE_BURST + 60) for (int i = GuardianBits.many(2); i > 0; i--) GuardianBits.mote(x + GuardianBits.jitter(7), y + 0.2D, z + GuardianBits.jitter(7), 0, 0.8D, 0, 1.9D, 0.06D, i == 1 ? ArcaneBody.PALE : tint);
		}

		@Override
		void seals(Tessellator t, double[] cam){
			double tick = tick(), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			bind(RING);
			for (int i = 0; i < 3; i++){
				if (tick >= BREAKS[i]) continue;
				double k = GuardianShapes.overshoot((tick - 6 - i * 3) / 8.0D), late = GuardianShapes.clamp((tick - BREAKS[i] + 9) / 9.0D), j = late * 0.06D;
				double[] a = {1, 0.28D * (i - 1), 0}, b = {0, 0.28D * (1 - i) * (i == 1 ? 0 : 1), 1};
				seal(t, cx + GuardianBits.jitter(j), cy + 1.2D + i, cz + GuardianBits.jitter(j), GuardianShapes.unit(a), GuardianShapes.unit(b), 2.4D * k, age() * (i % 2 == 0 ? 2 : -2), i == 1 ? ArcaneBody.PALE : tint, 0.15D + 0.6D * late, 0.95D);
			}
			double k = GuardianShapes.overshoot((tick - 66) / 14.0D), a = 1 - GuardianShapes.smooth((tick - ArcaneRules.DIE_BURST - 26) / 40.0D);
			if (tick > 66 && a > 0){
				bind(SEAL);
				double shut = GuardianShapes.easeIn((tick - 92) / 15.0D);
				seal(t, cx, cy + 0.05D, cz, X, Z, tick > ArcaneRules.DIE_BURST ? 7.5D * GuardianShapes.easeOut((tick - ArcaneRules.DIE_BURST) / 8.0D) : 5.0D * k * (1 - 0.8D * shut), -age() * 0.9D, tint, 0.25D, 0.9D * a);
			}
			bind(GuardianDraw.SEAL);
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double tick = tick(), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			if (tick < ArcaneRules.DIE_BURST){
				t.startDrawingQuads();
				for (int i = 0; i < 12; i++){
					double k = GuardianShapes.easeOut((tick - 50 - i * 3) / 7.0D) * (1 - GuardianShapes.easeIn((tick - 96) / 11.0D));
					if (k <= 0) continue;
					double a = h(31, i, 0) * Math.PI * 2 + age() * 0.4D * (i % 2 == 0 ? 1 : -1), up = Math.asin(1.6D * h(31, i, 1) - 0.6D), far = (6 + 8 * h(31, i, 2)) * k;
					double[] d = {Math.cos(a) * Math.cos(up), Math.sin(up), Math.sin(a) * Math.cos(up)}, from = {cx + d[0] * 0.3D, cy + 2.8D + d[1] * 0.3D, cz + d[2] * 0.3D}, to = {cx + d[0] * far, cy + 2.8D + d[1] * far, cz + d[2] * far};
					soft(t, from, to, 0.12D, 1.5D * k, tint, 0.0D, 0.95D, 0);
					soft(t, from, to, 0.08D, 0.45D * k, tint, 0.8D, 1, 0);
				}
				t.draw();
				return;
			}
			double k = (tick - ArcaneRules.DIE_BURST) / 24.0D;
			if (k >= 1) return;
			double w = 1.7D * (1 - GuardianShapes.easeOut(k)) + 0.04D;
			t.startDrawingQuads();
			double[] low = {cx, cy, cz}, sky = {cx, cy + 60, cz};
			soft(t, low, sky, w * 3.2D, w * 1.8D, tint, 0, 0.6D * (1 - k), 0.2D * (1 - k));
			soft(t, low, sky, w * 1.5D, w * 0.9D, tint, 0.4D, 1 - k, 0.6D * (1 - k));
			soft(t, low, sky, w * 0.7D, w * 0.4D, tint, 1, 1 - k, 1 - k);
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double k = (tick() - 92) / 16.0D;
			if (k <= 0 || k >= 1) return;
			GuardianDraw.colour(t, tint, 0.8D, 0.9D);
			GuardianDraw.sprite(t, view, x - cam[0], y + 3.4D - cam[1], z - cam[2], 0.5D + 3.5D * GuardianShapes.easeIn(k), 2 * k);
		}

		@Override
		double dark(){
			double tick = tick();
			return tick < ArcaneRules.DIE_BURST ? 0.8D * GuardianShapes.clamp(tick / 24.0D) : 0;
		}
	}

	static float[] tint(int affinity){
		return ArcaneBody.tint(Affinity.getByID(affinity));
	}
}

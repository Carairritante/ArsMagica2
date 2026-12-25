package am2.client.guardian;

import am2.armor.water.TideRules;
import am2.bosses.water.WaterShow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/** What the Water Orbs of a player do to the world around, with the water of the Guardian (WaterScenes). */
final class TideScenes {
	private TideScenes(){}

	static void show(Minecraft mc, int id, double[] v){
		double x = v[1], y = v[2], z = v[3], near = EarthEffects.felt(mc, x, y, z, 32);
		boolean own = id == mc.thePlayer.getEntityId();
		switch ((int)v[0]){
		case WaterShow.ORB_BURST:
			EarthEffects.add(new WaterScenes.Splash(x, y + 0.7D, z, 0.29D, WaterMesh.SEA));
			EarthEffects.add(new EarthScenes.Shout(x, y + 1.0D, z, WaterBody.BLUE, 0.16D));
			for (int i = GuardianBits.many(12); i > 0; i--) GuardianBits.streak(x, y + 1, z, GuardianBits.jitter(6), 1 + GuardianBits.jitter(4), GuardianBits.jitter(6), 0.45D, 0.045D, i % 3 == 0 ? GuardianDraw.WHITE : WaterBody.BLUE);
			break;
		case WaterShow.ORB_BACK:
			for (int i = GuardianBits.many(10); i > 0; i--) GuardianBits.inward(x, y + 0.9D, z, 1.4D, 0.35D, 0.035D, i % 3 == 0 ? GuardianDraw.WHITE : WaterBody.BLUE);
			break;
		case WaterShow.SURF:
			EarthEffects.add(new WaterScenes.Splash(x, y, z, 0.45D, WaterMesh.SEA));
			EarthEffects.add(new Surf(id, x, y, z, v[4], v[5]));
			break;
		case WaterShow.REBORN:
			EarthEffects.add(new WaterScenes.Splash(x, y, z, 0.85D, WaterMesh.SEA));
			EarthEffects.add(new Column(x, y, z));
			EarthEffects.add(new EarthScenes.Shout(x, y + 1.0D, z, WaterBody.BLUE, 0.55D));
			for (int i = GuardianBits.many(40); i > 0; i--) GuardianBits.streak(x, y + 1, z, GuardianBits.jitter(12), 3 + GuardianBits.jitter(8), GuardianBits.jitter(12), 0.7D, 0.06D, i % 3 == 0 ? GuardianDraw.WHITE : WaterBody.BLUE);
			GuardianScreen.hit(x, y + 1, z, 0.6D * near, WaterBody.BLUE);
			if (own) ArcaneEffects.say(StatCollector.translateToLocal("am2.water_orbs.reborn"), WaterBody.BLUE);
			break;
		case WaterShow.COPY_BURST:
			EarthEffects.add(new WaterScenes.Splash(x, y, z, 0.6D, WaterMesh.SEA));
			EarthEffects.add(new EarthScenes.Shout(x, y + 1.0D, z, WaterBody.BLUE, 0.35D));
			GuardianScreen.hit(x, y + 1, z, 0.25D * near, WaterBody.BLUE);
			break;
		default:
			break;
		}
	}

	/** A wave that breaks around whoever it carries, and the road of foam it leaves. */
	static final class Surf extends WaterScenes.Wet {
		private static final double[][] BACK = {{-1.35D, -0.05D}, {-0.95D, 0.45D}, {-0.45D, 1.00D}, {0.05D, 1.45D}, {0.55D, 1.62D}, {0.95D, 1.45D}, {1.10D, 1.10D}, {0.80D, 1.18D}, {0.50D, 0.95D}, {0.38D, 0.55D}, {0.45D, 0.25D}, {0.70D, -0.05D}};
		private final int who;
		private final double dx, dz, carried = TideRules.SURF / 20.0D;
		private final List<double[]> road = new ArrayList<double[]>();

		Surf(int who, double x, double y, double z, double dx, double dz){
			this.who = who;
			this.x = x;
			this.y = y;
			this.z = z;
			this.dx = dx;
			this.dz = dz;
			tones(WaterMesh.SEA);
			life = carried + 0.45D;
			alpha = 0.78D;
			ink = 0.03D;
		}

		private void follow(){
			Entity e = Minecraft.getMinecraft().theWorld.getEntityByID(who);
			if (e == null || age() > carried) return;
			float p = ArcaneEffects.partial;
			x = e.lastTickPosX + (e.posX - e.lastTickPosX) * p;
			y = e.lastTickPosY + (e.boundingBox.minY - e.posY) + (e.posY - e.lastTickPosY) * p;
			z = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * p;
			double[] last = road.isEmpty() ? null : road.get(road.size() - 1);
			if (last == null || Math.hypot(x - last[0], z - last[2]) > 0.45D) road.add(new double[]{x, y, z});
		}

		private double[] at(double along, double across, double high, double[] cam){
			return new double[]{x + dx * along - dz * across - cam[0], y + high - cam[1], z + dz * along + dx * across - cam[2]};
		}

		@Override
		void tick(World world){
			if (age() > carried) return;
			for (int i = GuardianBits.many(9); i > 0; i--){
				double s = GuardianBits.jitter(1.8D);
				double[] p = at(0.6D, s, 0.3D + 1.2D * GuardianBits.RANDOM.nextDouble(), new double[3]);
				GuardianBits.streak(p[0], p[1], p[2], -dx * 3 - dz * s * 2, 2 + 2 * GuardianBits.RANDOM.nextDouble(), -dz * 3 + dx * s * 2, 0.45D, 0.05D, i % 2 == 0 ? GuardianDraw.WHITE : tint);
			}
		}

		@Override
		void pour(WaterMesh m, double[] cam){
			follow();
			double up = GuardianShapes.overshoot(age() / 0.14D) * (1 - GuardianShapes.smooth((age() - carried) / 0.4D));
			if (up < 0.04D) return;
			int n = 14, sides = BACK.length;
			double wide = 2.1D;
			double[][][] rings = new double[n + 1][sides][];
			for (int i = 0; i <= n; i++){
				double s = i * 2.0D / n - 1, end = Math.pow(Math.max(0, 1 - s * s), 0.55D) * 0.96D + 0.04D, lift = up * end * (1 + 0.08D * Math.sin(s * 9 + age() * 24)), sweep = -1.7D * s * s;
				for (int j = 0; j < sides; j++) rings[i][sides - 1 - j] = at(0.55D + sweep + BACK[j][0] * end, s * wide, BACK[j][1] * lift * (0.72D + 0.28D * Math.abs(s)), cam);
			}
			m.loft(rings, WaterMesh.WATER, 0);
			for (int i = 1; i < 2 * n; i++){
				double s = i / (double)n - 1, end = Math.pow(1 - s * s, 0.55D), lift = up * end * (0.72D + 0.28D * Math.abs(s)), sweep = 0.55D - 1.7D * s * s, len = 0.25D + 0.30D * GuardianShapes.hash(21, i, 1), w = 0.10D * (0.7D + 0.6D * GuardianShapes.hash(21, i, 2));
				m.tube(null, new double[][]{at(sweep + 0.7D * end, s * wide, 1.55D * lift, cam), at(sweep + 1.0D * end, s * wide, 1.48D * lift, cam), at(sweep + (1.05D + 0.3D * len) * end, s * wide, (1.35D - 0.4D * len) * lift, cam), at(sweep + (1.0D + 0.2D * len) * end, s * wide, (1.2D - 0.9D * len) * lift, cam)}, new double[]{w, w * 1.1D, w * 0.7D, 0}, 5, 1, WaterMesh.FOAM, 0);
			}
			// two ropes that wind around each other where it went
			int r = road.size();
			if (r > 2) for (int k = -1; k <= 1; k += 2){
				double[][] c = new double[r][];
				double[] w = new double[r];
				for (int i = 0; i < r; i++){
					double[] p = road.get(i);
					double f = i / (r - 1.0D), a = i * 1.1D - age() * 9, off = k * (0.45D + 0.18D * Math.sin(a));
					c[i] = new double[]{p[0] - dz * off - cam[0], p[1] + 0.30D + 0.22D * Math.cos(a) * k - cam[1], p[2] + dx * off - cam[2]};
					w[i] = i == 0 || i == r - 1 ? 0 : 0.24D * f * up;
				}
				m.tube(null, c, w, 6, 1, k < 0 ? WaterMesh.WATER : WaterMesh.FOAM, k);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double a = GuardianShapes.clamp((life - age()) / 0.4D);
			t.startDrawingQuads();
			for (int i = 0; i < 10; i++){
				double s = (i + 0.5D) / 5 - 1, h = 0.3D + 1.3D * GuardianShapes.hash((long)(GuardianDraw.now() * 12), i, 3);
				GuardianDraw.beam(t, at(-0.6D, s * 1.9D, h, cam), at(-3.2D - 2 * GuardianShapes.hash((long)(GuardianDraw.now() * 12), i, 1), s * 1.9D, h, cam), 0.035D, 0.005D, tint, 0.7D, 0.7D * a);
			}
			t.draw();
		}
	}

	/** Water that takes the place of a body, winds up and lets go. */
	static final class Column extends WaterScenes.Wet {
		Column(double x, double y, double z){
			this.x = x;
			this.y = y;
			this.z = z;
			tones(WaterMesh.SEA);
			life = 0.95D;
		}

		@Override
		void pour(WaterMesh m, double[] cam){
			double k = age() / life, up = GuardianShapes.easeOut(k * 2), thin = 1 - GuardianShapes.smooth((k - 0.45D) / 0.55D), cx = x - cam[0], cy = y - cam[1], cz = z - cam[2];
			if (thin <= 0.02D) return;
			for (int i = 0; i < 4; i++){
				int n = 16;
				double[][] c = new double[n][];
				double[] r = new double[n];
				for (int j = 0; j < n; j++){
					double q = j / (n - 1.0D), a = i * Math.PI / 2 + q * 4.2D - age() * 11, w = (0.55D + 0.75D * q * q + 1.1D * GuardianShapes.easeIn(k)) * (0.6D + 0.4D * up);
					c[j] = new double[]{cx + Math.cos(a) * w, cy + 0.05D + 3.4D * q * up, cz + Math.sin(a) * w};
					r[j] = j == n - 1 ? 0 : 0.24D * (1 - 0.6D * q) * thin;
				}
				m.tube(null, c, r, 6, 1, i % 2 == 0 ? WaterMesh.WATER : WaterMesh.FOAM, i);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / life;
			for (int i = 0; i < 3; i++){
				double r = 4.2D * GuardianShapes.easeOut(k * (1 - 0.18D * i));
				GuardianDraw.ring(t, x - cam[0], y + 0.05D + 0.02D * i - cam[1], z - cam[2], r * 0.88D, r, tint, 0.6D, 0, 0.8D * (1 - k));
			}
		}
	}

	/** Where a foot was on the water. */
	static final class Ripple extends EarthScenes.Scene {
		Ripple(double x, double y, double z){
			this.x = x;
			this.y = y;
			this.z = z;
			tint = WaterBody.PALE;
			life = 0.7D;
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double k = age() / life;
			for (int i = 0; i < 2; i++){
				double r = (0.25D + 1.0D * GuardianShapes.easeOut(k)) * (1 - 0.45D * i);
				GuardianDraw.ring(t, x - cam[0], y + 0.03D - cam[1], z - cam[2], r * 0.84D, r, tint, 0.5D, 0, 0.65D * (1 - k));
			}
		}
	}
}

package am2.client.guardian;

import am2.armor.earth.EarthArmorPower;
import am2.armor.earth.EarthArmorRules;
import am2.armor.earth.EarthArmorState;
import am2.bosses.earth.EarthShow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/** What the powers of the Earth Guardian's chestplate look like, made of the same things as the Guardian's own moves. */
final class EarthArmorEffects {
	private EarthArmorEffects(){}

	static void show(Minecraft mc, int id, int seed, double[] v){
		World world = mc.theWorld;
		double x = v[0], y = v[1], z = v[2], a = v[4], b = v[5], c = v[6];
		boolean rage = v[7] > 0;
		float[] tint = rage ? GuardianDraw.EMBER : GuardianDraw.JADE;
		switch ((int)v[3]){
		case EarthShow.ARMOR_PUNCH:
			EarthEffects.add(new Fist(world, seed, x, y + 1.0D, z, a, b, 0.5D, c == 2 ? -1 : 1, tint));
			sparks(x, y + 1.0D, z, a, b, 16, tint);
			GuardianScreen.hit(x, y + 1, z, 0.12D * EarthEffects.felt(mc, x, y, z, 12), tint);
			break;
		case EarthShow.ARMOR_METEOR:
			EarthEffects.add(new Fist(world, seed, x, y + 1.2D, z, a, b, 0.8D, 1, tint));
			sparks(x, y + 1.0D, z, a, b, 44, tint);
			strike(world, seed, x + a * 0.8D, y, z + b * 0.8D, 0.4D, EarthArmorRules.METEOR_RADIUS, 1.6D, tint);
			GuardianScreen.hit(x, y + 1, z, 0.42D * EarthEffects.felt(mc, x, y, z, 24), tint);
			break;
		case EarthShow.ARMOR_BREAKS: {
			double px = x + a * 0.9D, pz = z + b * 0.9D;
			GuardianRock.Look look = GuardianRock.stone(world, x, y, z, 1);
			for (int i = GuardianBits.many(22); i > 0; i--) GuardianBits.chip(world, look, px, y + GuardianBits.jitter(0.5D), pz, a * 4 + GuardianBits.jitter(4), 2.5D + GuardianBits.jitter(3), b * 4 + GuardianBits.jitter(4), 1.1D, 0.07D);
			sparks(px, y, pz, a, b, 22, tint);
			EarthEffects.add(new Shield(id, a, b, tint));
			break;
		}
		case EarthShow.ARMOR_GROWS:
			for (int i = GuardianBits.many(14); i > 0; i--) GuardianBits.inward(x, y + 0.9D, z, 1.6D, 0.4D, 0.04D, tint);
			break;
		case EarthShow.ARMOR_LANDS: {
			double power = Math.min(1.1D, 0.5D + c * 0.02D);
			strike(world, seed, x, y, z, power, a, a * 0.7D, tint);
			EarthEffects.add(new EarthScenes.Wave(x, y, z, a, tint));
			EarthEffects.add(new Crown(world, seed, x, y, z, a * 0.55D, 1.0D + power, tint));
			GuardianScreen.hit(x, y, z, 0.44D * power * EarthEffects.felt(mc, x, y, z, 32), tint);
			break;
		}
		case EarthShow.ARMOR_WAKES:
			strike(world, seed, x, y, z, 1.0D, EarthArmorRules.HEART_RADIUS, 4.9D, GuardianDraw.EMBER);
			EarthEffects.add(new EarthScenes.Wave(x, y, z, EarthArmorRules.HEART_RADIUS, GuardianDraw.EMBER));
			EarthEffects.add(new EarthScenes.Shout(x, y + 1.1D, z, GuardianDraw.EMBER, 0.8D));
			EarthEffects.add(new Crown(world, seed, x, y, z, 3.2D, 2.3D, GuardianDraw.EMBER));
			GuardianScreen.hit(x, y + 1, z, EarthEffects.felt(mc, x, y, z, 40), GuardianDraw.EMBER);
			break;
		default:
			break;
		}
	}

	private static void strike(World world, int seed, double x, double y, double z, double power, double reach, double slabs, float[] tint){
		double g = EarthShow.ground(world, x, y, z, 1, 4);
		EarthEffects.add(new EarthScenes.Blow(x, g, z, power, tint));
		EarthEffects.add(new EarthScenes.Cracks(world, seed, x, g, z, reach, 6 + (int)(4 * power), tint, 2.0D + 2.0D * power));
		EarthEffects.add(new EarthScenes.Slabs(world, seed, x, g, z, slabs));
		GuardianBits.burst(world, x, g, z, power, tint);
	}

	/** Light thrown forward by a blow. */
	private static void sparks(double x, double y, double z, double dx, double dz, int count, float[] tint){
		for (int i = GuardianBits.many(count); i > 0; i--){
			double v = 5 + 9 * GuardianBits.RANDOM.nextDouble();
			GuardianBits.streak(x, y, z, dx * v + GuardianBits.jitter(5), 1.5D + GuardianBits.jitter(5), dz * v + GuardianBits.jitter(5), 0.4D, 0.05D, i % 3 == 0 ? GuardianDraw.GOLD : tint);
		}
	}

	/** Those who dive leave a trail, and those whose heart burns leave embers. */
	static void tick(World world){
		for (Object o : world.playerEntities){
			EntityPlayer p = (EntityPlayer)o;
			ItemStack stack = EarthArmorPower.worn(p);
			if (stack == null || p.isInvisible()) continue;
			// where the feet are: the player of this machine stands at their eyes
			double foot = p.boundingBox.minY;
			boolean rage = EarthArmorState.rage(stack, world.getTotalWorldTime()) > 0;
			float[] tint = rage ? GuardianDraw.EMBER : GuardianDraw.JADE;
			if (EarthArmorPower.diving(p) || p.isSneaking() && !p.onGround && p.prevPosY - p.posY > 0.9D){
				for (int i = GuardianBits.many(10); i > 0; i--) GuardianBits.streak(p.posX + GuardianBits.jitter(0.6D), foot + 1 + GuardianBits.jitter(0.8D), p.posZ + GuardianBits.jitter(0.6D), GuardianBits.jitter(1.5D), 7 + GuardianBits.jitter(4), GuardianBits.jitter(1.5D), 0.45D, 0.08D, i % 3 == 0 ? GuardianDraw.GOLD : tint);
			}
			if (rage && world.getTotalWorldTime() % 2 == 0 && GuardianBits.many(1) > 0) GuardianBits.mote(p.posX + GuardianBits.jitter(0.7D), foot + 0.3D, p.posZ + GuardianBits.jitter(0.7D), GuardianBits.jitter(0.4D), 1.6D, GuardianBits.jitter(0.4D), 0.9D, 0.05D, GuardianDraw.EMBER);
		}
	}

	/** A fist of rock that shoots out in front of the wearer and falls apart. */
	private static final class Fist extends EarthScenes.Scene {
		/** Middle and half size of each stone, seen with the fist going towards -z: the palm, four fingers, the thumb, the wrist and its rim. */
		private static final double[][] STONES = {{0, 0, 0, 0.82, 0.78, 0.62}, {-0.62, 0.05, -0.72, 0.19, 0.62, 0.24}, {-0.21, 0.09, -0.78, 0.19, 0.66, 0.26}, {0.21, 0.09, -0.78, 0.19, 0.66, 0.26}, {0.62, 0.05, -0.72, 0.19, 0.62, 0.24}, {-0.86, -0.22, -0.42, 0.24, 0.30, 0.52}, {0, 0, 1.05, 0.44, 0.44, 0.50}, {0, 0, 0.72, 0.62, 0.62, 0.12}};
		private final double yaw, dx, dz, size;
		private final int side;
		private final GuardianRock.Look rock, dark;

		Fist(World world, int seed, double x, double y, double z, double dx, double dz, double size, int side, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.dx = dx;
			this.dz = dz;
			this.size = size;
			this.side = side;
			this.tint = tint;
			yaw = Math.toDegrees(Math.atan2(-dx, -dz));
			life = 0.24D + 0.2D * size;
			rock = GuardianRock.stone(world, x, y, z, 1);
			dark = GuardianRock.stone(world, x, y, z, 0);
			rock.r = 1.0F;
			rock.g = 0.92F;
			rock.b = 0.86F;
			dark.r = 1.0F;
			dark.g = 0.80F;
			dark.b = 0.40F;
			// a little light of its own, to be seen at night
			rock.light = dark.light = rock.light & 0xFFFF0000 | Math.max(rock.light & 0xFFFF, 0xB0);
		}

		/** How far along its way it is: it starts behind what it strikes, goes through and stays a moment. */
		private double along(){
			return GuardianShapes.lerp(-1.1D, 1.0D, GuardianShapes.easeOut(age() / 0.12D)) * (0.7D + size);
		}

		/** It comes from the side of its arm, a little low, and turns in: its wearer sees more of it than its back. */
		private double[] middle(double d){
			double off = side * (0.55D - 0.3D * GuardianShapes.clamp(age() / 0.12D)) * (0.5D + size);
			return new double[]{x + dx * d - dz * off, y - 0.12D, z + dz * d + dx * off};
		}

		@Override
		void stones(Tessellator t, double[] cam){
			double k = age() / life, s = size * GuardianShapes.easeOut(age() / 0.05D) * (1 - GuardianShapes.easeIn((k - 0.6D) / 0.4D)), d = along();
			double[] in = middle(d);
			double[] m = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(in[0] - cam[0], in[1] - cam[1], in[2] - cam[2]), 1, yaw + side * 24), 0, 10);
			m = GuardianShapes.scaled(GuardianShapes.turned(m, 2, side * (30 - 30 * GuardianShapes.easeOut(age() / 0.12D))), s);
			for (int i = 0; i < STONES.length; i++){
				double[] p = STONES[i];
				GuardianRock.cube(t, GuardianShapes.moved(m, p[0] * side, p[1], p[2]), p[3], p[4], p[5], i == 7 ? dark : rock, true);
			}
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			double left = 1 - age() / life, d = along();
			double[] in = middle(0);
			// lines of speed around it
			t.startDrawingQuads();
			for (int i = 0; i < 8; i++){
				double a = Math.PI * 2 * i / 8 + 0.3D, r = size * (1.0D + 0.35D * GuardianShapes.hash(3, i, 1)), ox = Math.cos(a) * r, oy = Math.sin(a) * r;
				double px = in[0] + dz * ox - cam[0], py = in[1] + oy - cam[1], pz = in[2] - dx * ox - cam[2];
				GuardianDraw.colour(t, tint, 0.5D, 0.85D * left);
				GuardianDraw.line(t, new double[]{px + dx * d, py, pz + dz * d}, new double[]{px + dx * (d - 3.2D * size), py, pz + dz * (d - 3.2D * size)}, 0.09D * size, 0);
			}
			t.draw();
		}

		@Override
		void stars(Tessellator t, double[] cam, double[][] view){
			double k = age() / 0.16D, d = along() + size;
			if (k >= 1) return;
			GuardianDraw.colour(t, tint, 0.8D, 1 - k);
			GuardianDraw.sprite(t, view, x + dx * d - cam[0], y - cam[1], z + dz * d - cam[2], size * 3.4D, 0.5D * k);
		}
	}

	/** Where a plate stopped a blow: a wall of light in the shape of a hexagon that cracks and goes. */
	private static final class Shield extends EarthScenes.Scene {
		private final int id;
		private final double dx, dz;

		Shield(int id, double dx, double dz, float[] tint){
			this.id = id;
			boolean from = dx * dx + dz * dz > 0.1D;
			this.dx = from ? dx : 0;
			this.dz = from ? dz : 1;
			this.tint = tint;
			life = 0.4D;
		}

		@Override
		void tick(World world){
			net.minecraft.entity.Entity e = world.getEntityByID(id);
			if (e == null) return;
			x = e.posX;
			y = e.boundingBox.minY + 1.0D;
			z = e.posZ;
		}

		@Override
		void lights(Tessellator t, double[] cam, double[][] view){
			// not on oneself in first person
			Minecraft mc = Minecraft.getMinecraft();
			if (y == 0 || mc.renderViewEntity != null && mc.renderViewEntity.getEntityId() == id && mc.gameSettings.thirdPersonView == 0) return;
			double k = age() / life, left = 1 - k, r = 1.15D * GuardianShapes.overshoot(k * 4), cx = x + dx * 0.95D - cam[0], cy = y - cam[1], cz = z + dz * 0.95D - cam[2];
			for (int layer = 0; layer < 2; layer++){
				t.startDrawing(org.lwjgl.opengl.GL11.GL_TRIANGLE_STRIP);
				for (int i = 0; i <= 6; i++){
					double a = Math.PI / 3 * i + Math.PI / 6, c = Math.cos(a), s = Math.sin(a), in = layer == 0 ? 0 : r * 0.9D;
					GuardianDraw.colour(t, tint, layer * 0.6D, layer == 0 ? 0.05D : 0.9D * left);
					t.addVertex(cx + dz * c * in, cy + s * in, cz - dx * c * in);
					GuardianDraw.colour(t, tint, layer * 0.6D, (layer == 0 ? 0.45D : 0.9D) * left);
					t.addVertex(cx + dz * c * r, cy + s * r, cz - dx * c * r);
				}
				t.draw();
			}
		}
	}

	/** Stone spikes that break out of the ground in a ring, leaning away from its middle. */
	private static final class Crown extends EarthScenes.Scene {
		private final double[][] spikes;
		private final GuardianRock.Look[] looks;

		Crown(World world, int seed, double x, double y, double z, double reach, double tall, float[] tint){
			this.x = x;
			this.y = y;
			this.z = z;
			this.tint = tint;
			life = 1.5D;
			int n = GuardianBits.many((int)(7 + reach * 2.2D));
			spikes = new double[n][];
			looks = new GuardianRock.Look[n];
			for (int i = 0; i < n; i++){
				double a = Math.PI * 2 * (i + 0.5D * GuardianShapes.hash(seed, i, 0)) / n, r = reach * (0.85D + 0.35D * GuardianShapes.hash(seed, i, 1)), px = x + Math.cos(a) * r, pz = z + Math.sin(a) * r;
				double g = EarthShow.ground(world, px, y, pz, 2, 3);
				spikes[i] = new double[]{px, g, pz, a, tall * (0.6D + 0.6D * GuardianShapes.hash(seed, i, 2)), 0.05D * GuardianShapes.hash(seed, i, 3), 24 + 16 * GuardianShapes.hash(seed, i, 4)};
				looks[i] = GuardianRock.ground(world, px, g, pz);
			}
		}

		@Override
		void stones(Tessellator t, double[] cam){
			for (int i = 0; i < spikes.length; i++){
				double[] p = spikes[i];
				double k = GuardianShapes.hold((age() - 0.04D - p[5]) / (life - 0.1D), 0.09D, 0.3D);
				if (k <= 0) continue;
				double[] m = GuardianShapes.turned(GuardianShapes.turned(GuardianShapes.at(p[0] - cam[0], p[1] - cam[1] - 0.15D, p[2] - cam[2]), 1, -Math.toDegrees(p[3])), 2, -p[6]);
				GuardianRock.spike(t, m, 0.16D + 0.13D * p[4], p[4] * k, 0.12D * p[4], looks[i], true);
			}
		}
	}
}

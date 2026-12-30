package am2.client.bolt;

import am2.entities.EntitySpellEffect;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.world.World;

import java.util.List;
import java.util.Random;

/**
 * The storm of Lightning Strike: a dark cloud over the area of a spell, from which bolts keep falling. A Zone, a Wall
 * and a Wave have one for as long as they last, round over the first and a long one over the others, and a wide AoE
 * gathers one for a moment.
 */
final class BoltStorm {
	private static int stacked;

	private BoltStorm(){}

	/** How high over a place the cloud hangs, lower under a ceiling. 0 when there is no room for one. */
	static double height(World world, double x, double y, double z, double reach){
		double want = Math.min(46.0D, 34.0D + 0.6D * reach), free = BoltEffect.ceiling(world, x, y, z, (int)want + 4) - y - 2.0D;
		double high = Math.min(want, free);
		return high < 5.0D ? 0.0D : high;
	}

	private static double reach(EntitySpellEffect e){
		return Math.max(1.5D, e.getRadius());
	}

	private static double base(World world, EntitySpellEffect e){
		double high = height(world, e.posX, e.posY + 0.3D, e.posZ, reach(e));
		return high == 0 ? Double.NaN : e.posY + high + layer(e, high);
	}

	/** Storms over one another hang at different heights, so that each is seen. */
	private static double layer(EntitySpellEffect e, double high){
		return high < 34.0D ? 0.0D : 4.5D * (e.getEntityId() % 5);
	}

	/** The cloud that hangs over a place, or not a number. */
	static double roof(List<EntitySpellEffect> holders, double[] at){
		double near = Double.MAX_VALUE, out = Double.NaN;
		for (EntitySpellEffect e : holders){
			if (e.isDead || !e.carriesStrike()) continue;
			double d = e.getDistanceSq(at[0], at[1], at[2]), r = reach(e) + 4.0D;
			if (d > near || d > r * r * 2) continue;
			near = d;
			out = base(e.worldObj, e) + 0.7D;
		}
		return out;
	}

	/** The small bolts between the strikes, which do nothing. Once a tick. */
	static void rain(World world, EntitySpellEffect e, Random random){
		if (e.ticksExisted < 3 || e.getTicksToExist() - e.ticksExisted < 6 && e.isZone()) return;
		double r = reach(e), base = base(world, e), many = e.isZone() ? Math.min(2.2D, 0.30D + r * r * 0.012D) : Math.min(1.4D, 0.45D + r * 0.09D);
		if (am2.AMCore.config.LowGFX()) many *= 0.4D;
		for (; many > 0; many--){
			if (random.nextDouble() > many) continue;
			double x, z;
			if (e.isZone()){
				double a = random.nextDouble() * Math.PI * 2, d = r * Math.sqrt(random.nextDouble());
				x = e.posX + Math.cos(a) * d;
				z = e.posZ + Math.sin(a) * d;
			}else {
				double yaw = Math.toRadians(e.rotationYaw), along = (random.nextDouble() * 2 - 1) * r, across = (random.nextDouble() - 0.5D) * (e.isWave() ? 1.6D : 0.5D);
				x = e.posX + Math.cos(yaw) * along - Math.sin(yaw) * across;
				z = e.posZ + Math.sin(yaw) * along + Math.cos(yaw) * across;
			}
			drop(world, x, e.posY, z, base, random.nextDouble() * 0.05D, BoltFrame.tint(e.getSpellColor()), random.nextInt(22) == 0 ? 0.35D : 0, random);
		}
	}

	private static void drop(World world, double x, double y, double z, double base, double delay, float[] tint, double loud, Random random){
		double[] to = {x, BoltEffect.ground(world, x, y + 0.3D, z, 3, 5) + 0.03D, z};
		BoltClient.fall(world, to, base + 0.4D, 0.032D + 0.028D * random.nextDouble(), 5, 3, 1, delay, tint, loud, 1.35D + 0.3D * random.nextDouble(), false);
	}

	/** A storm for one wide strike, with small bolts between the great ones. Tells how high it hangs. */
	static double gather(World world, double[][] points, double[] main, double lasts, int tier, float[] tint, Random random){
		double x = 0, z = 0, r = 3.0D;
		for (double[] p : points){
			x += p[0] / points.length;
			z += p[2] / points.length;
		}
		for (double[] p : points) r = Math.max(r, Math.sqrt((p[0] - x) * (p[0] - x) + (p[2] - z) * (p[2] - z)));
		double high = height(world, x, main[1] + 0.3D, z, r);
		if (high == 0) return Double.NaN;
		if (high >= 34.0D) high += 4.5D * (stacked++ % 5);
		// it stays for a while, so that casts in a row pile up
		lasts += 2.5D;
		double side = high >= 34.0D ? 0.35D * r : 0.0D;
		BoltClient.add(new Cloud(x + (random.nextDouble() * 2 - 1) * side, main[1] + high, z + (random.nextDouble() * 2 - 1) * side, main[1], r, lasts, random.nextInt(1 << 20)), 0, tint);
		int small = Math.min(48, (int)(6 * tier + r * 1.2D));
		if (am2.AMCore.config.LowGFX()) small /= 3;
		for (int i = 0; i < small; i++){
			double a = random.nextDouble() * Math.PI * 2, d = r * Math.sqrt(random.nextDouble());
			drop(world, x + Math.cos(a) * d, main[1], z + Math.sin(a) * d, main[1] + high, 0.1D + (lasts - 0.2D) * i / small, tint, 0, random);
		}
		return main[1] + high + 0.7D;
	}

	private static final class Cloud extends BoltEffect {
		private final double x, y, z, floor, r, lasts;
		private final int seed;

		Cloud(double x, double y, double z, double floor, double r, double lasts, int seed){
			this.x = x;
			this.y = y;
			this.z = z;
			this.floor = floor;
			this.r = r;
			this.lasts = lasts;
			this.seed = seed;
		}

		@Override
		double life(){
			return lasts + 0.9D;
		}

		@Override
		void draw(BoltFrame f, double age){
			double shown = BoltShapes.easeOut(age / 0.22D) * BoltShapes.clamp((life() - age) / 0.9D);
			cloud(f, net.minecraft.client.Minecraft.getMinecraft().theWorld, seed, x, y, z, floor, r, r, 1, 0, shown, BoltShapes.clamp(1.0D - age / lasts), tint);
		}
	}

	/** The storm of a Zone, a Wall or a Wave. */
	static void draw(BoltFrame f, World world, EntitySpellEffect e, double x, double y, double z, double shown, float[] tint){
		double high = height(world, e.posX, e.posY + 0.3D, e.posZ, reach(e)), r = reach(e), yaw = Math.toRadians(e.rotationYaw), dx = Math.cos(yaw), dz = Math.sin(yaw);
		// it charges until it strikes
		double charge = e.isZone() ? (e.ticksExisted % 30) / 30.0D : 0.6D;
		if (high > 0) cloud(f, world, e.getEntityId(), x, y + high + layer(e, high), z, y, r, e.isZone() ? r : e.isWave() ? 2.4D : 1.5D, dx, dz, shown, charge, tint);
		if (!e.isWall()) return;
		// where it stands, so that one knows not to cross it: a thin quiet line. A Zone has its own circle
		int parts = (int)Math.max(2, Math.min(32, r * 2));
		double[] p = new double[(parts + 1) * 3];
		for (int i = 0; i <= parts; i++){
			double along = -r + 2 * r * i / parts;
			p[i * 3] = x + dx * along;
			p[i * 3 + 2] = z + dz * along;
			p[i * 3 + 1] = BoltEffect.ground(world, p[i * 3], y + 0.3D, p[i * 3 + 2], 2, 4) + 0.06D;
		}
		f.line(p, p.length / 3, 0, 0, 0, 1.0D, 0.022D, 0.022D, 0.34D * shown, 0.34D * shown, 0.25D, 0.5D, tint);
	}

	/** One cloud, a along (dx, dz) and b across it. charge 0..1 is how much it flickers inside. */
	private static void cloud(BoltFrame f, World world, long seed, double x, double y, double z, double floor, double a, double b, double dx, double dz, double shown, double charge, float[] tint){
		if (shown <= 0.01D) return;
		double sun = world instanceof WorldClient ? 0.30D + 0.70D * world.getSunBrightness(1.0F) : 1.0D;
		double wide = 1.5D * a + 4.0D, deep = 1.5D * b + 4.0D, area = Math.PI * wide * deep;
		int n = (int)Math.max(12, Math.min(f.low || f.overcast() ? 20 : 54, area / 5.0D));
		double size = Math.max(1.5D, 1.25D * Math.sqrt(area / n));
		Random random = new Random(seed * 7919L + 17);
		for (int i = 0; i < n; i++){
			// evenly over the ellipse, thinner to its edge, turning slowly
			double far = Math.sqrt((i + 0.5D) / n), turn = i * 2.39996D + (a == b ? f.time % 3600.0D * 0.10D : 0), wave = Math.sin(f.time % 3600.0D * 0.9D + i * 1.7D);
			double u = Math.cos(turn) * far * wide * (0.35D + 0.65D * shown), v = Math.sin(turn) * far * deep * (0.35D + 0.65D * shown);
			double px = x + dx * u - dz * v, pz = z + dz * u + dx * v, big = size * (0.80D + 0.45D * random.nextDouble()) * (1.0D - 0.30D * far) * (0.6D + 0.4D * shown);
			double lift = 0.5D + 0.10D * wave + (1.0D - far) * size * 0.35D, shade = 0.6D + 1.1D * random.nextDouble() * random.nextDouble() + 0.35D * far;
			f.puff(px, y + lift, pz, big, (0.085D + 0.03D * tint[6]) * shade * sun, (0.09D + 0.03D * tint[7]) * shade * sun, (0.12D + 0.04D * tint[8]) * shade * sun, 0.80D * shown, false);
			// the top, lit by the sky
			if (i % 2 == 0) f.puff(px, y + lift + big * 0.55D, pz, big * 0.85D, 0.27D * shade * sun, 0.29D * shade * sun, 0.35D * shade * sun, 0.55D * shown, false);
			// lit from inside
			Random lit = BoltClient.flicker(seed * 29L + i, 7.0D);
			if (lit.nextDouble() < 0.06D + 0.14D * charge){
				double s = shown * (0.4D + 0.6D * lit.nextDouble());
				f.light(px, y + lift * 0.6D, pz, big * 1.5D, tint, 2, 0.55D * s);
				f.light(px, y + lift * 0.6D, pz, big * 0.8D, tint, 1, 0.45D * s);
			}
		}
		// lightning that crawls under it from one place to another
		for (int i = 0; i < (f.low ? 1 : 2 + (int)Math.min(3, area / 80)); i++){
			Random way = BoltClient.flicker(seed * 43L + i, 5.0D);
			if (way.nextDouble() > 0.25D + 0.5D * charge) continue;
			double u0 = (way.nextDouble() * 2 - 1) * a * 0.8D, v0 = (way.nextDouble() * 2 - 1) * b * 0.6D, u1 = u0 + (way.nextDouble() * 2 - 1) * Math.min(6.0D, a), v1 = v0 + (way.nextDouble() * 2 - 1) * Math.min(6.0D, b);
			f.line(BoltShapes.crooked(x + dx * u0 - dz * v0, y - 0.1D, z + dz * u0 + dx * v0, x + dx * u1 - dz * v1, y + 0.1D, z + dz * u1 + dx * v1, 4, 0.22D, way), 1.0D, 0.030D, 0.012D, 0.8D * shown, 0.2D * shown, tint);
		}
		// its shadow
		f.puff(x, floor + 0.07D, z, Math.min(a, b) * 1.25D, 0.02D, 0.02D, 0.05D, 0.34D * shown * sun, true);
	}
}

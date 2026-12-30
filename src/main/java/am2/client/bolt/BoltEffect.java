package am2.client.bolt;

import am2.client.bolt.BoltShapes.Strand;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Something a strike left in the world for a moment. It is all worked out once, when it starts. */
abstract class BoltEffect {
	/** When it starts, in the seconds of BoltClient.now(). */
	double born;
	float[] tint;
	/** How bold its lines are, see BoltFrame. */
	double bold = 1.0D;
	private boolean struck;

	/** Draws it at this age in seconds. */
	abstract void draw(BoltFrame f, double age);

	/** Seconds until it is over. */
	abstract double life();

	/** What happens once, when the current runs. */
	void strike(World world){}

	double contact(){
		return 0.0D;
	}

	final void tick(World world, double age){
		if (struck || age < contact()) return;
		struck = true;
		strike(world);
	}

	/** Lines of a tree lit as one: head is how far the leader got, trunk and branch how bright each is. */
	static void draw(BoltFrame f, List<Strand> tree, double half, double head, double trunk, double branch, double top, float[] tint){
		for (int i = 0; i < tree.size(); i++){
			Strand s = tree.get(i);
			if (s.from >= head) continue;
			boolean first = i == 0;
			double shown = Math.min(1.0D, (head - s.from) / Math.max(1.0E-3D, s.to - s.from)), a = first ? trunk : branch * (0.45D + 0.55D * s.size);
			if (f.low && s.size < 0.25D) continue;
			f.line(s.points, s.count(), 0, 0, 0, shown, half * s.size, half * (first ? 0.85D : s.size * 0.2D), first ? a * top : a, first ? a : a * 0.25D, 1.0D, 1.0D, tint);
		}
	}

	/**
	 * A bolt between two points: from the clouds to the ground, out of the ground, or from one creature to another.
	 * The sound, the flash of the sky and the shake come with it when it is the main one of its strike.
	 */
	static final class Stroke extends BoltEffect {
		private final double[] a, b;
		private final double half;
		private final boolean open;
		/** The same tree with its trunk a little moved, for each of the three currents. */
		private final List<List<Strand>> currents = new ArrayList<List<Strand>>();
		double loud, pitch = 1.0D;
		boolean flash;

		/** open: it comes out of the clouds, so its beginning is lost in them. */
		Stroke(double[] a, double[] b, double half, int levels, double rough, int forks, int depth, boolean open, Random random){
			this.a = a;
			this.b = b;
			this.half = half;
			this.open = open;
			List<Strand> tree = new ArrayList<Strand>();
			BoltShapes.tree(tree, a[0], a[1], a[2], b[0], b[1], b[2], levels, rough, forks, depth, random);
			currents.add(tree);
			Strand trunk = tree.get(0);
			double off = Math.min(0.22D, distance(a, b) * 0.02D);
			for (int k = 0; k < 2; k++){
				double[] p = trunk.points.clone();
				for (int i = 3; i < p.length - 3; i++) p[i] += (random.nextDouble() * 2 - 1) * off;
				List<Strand> next = new ArrayList<Strand>(tree);
				next.set(0, new Strand(p, 0, 1, 1));
				currents.add(next);
			}
		}

		@Override
		double life(){
			return BoltShapes.END;
		}

		@Override
		double contact(){
			return BoltShapes.LEADER;
		}

		@Override
		void draw(BoltFrame f, double age){
			double glow = BoltShapes.glow(age), branch = BoltShapes.branches(age);
			boolean leader = age < BoltShapes.LEADER;
			double head = leader ? age / BoltShapes.LEADER : 1.0D;
			double wide = half * (leader ? 0.45D : 0.55D + 0.75D * Math.min(1.0D, glow));
			draw(f, currents.get(BoltShapes.current(age)), wide, head, Math.min(1.0D, glow), branch, open ? 0.0D : 1.0D, tint);
			if (leader) return;
			f.light(b[0], b[1] + 0.4D, b[2], half * (9.0D + 16.0D * glow), tint, 1, 0.75D * Math.min(1.0D, glow));
			if (open){
				// the cloud lit from inside where the bolt leaves it
				f.light(a[0], a[1], a[2], half * 55.0D, tint, 2, 0.38D * glow);
				double[] p = currents.get(0).get(0).points;
				int i = p.length / 3 / 8 * 3;
				f.light(p[i], p[i + 1], p[i + 2], half * 34.0D, tint, 1, 0.26D * glow);
			}
		}

		@Override
		void strike(World world){
			BoltClient.thunder(world, b, loud, pitch, flash);
		}
	}

	/** What the current does to the ground it enters: it runs out over it in veins, which stay hot for a while. */
	static final class Ground extends BoltEffect {
		private final double[] at;
		private final double reach, power;
		private final List<Strand> veins = new ArrayList<Strand>();
		private final double[][] sparks;
		private final double wait;

		Ground(World world, double[] at, double reach, double power, double wait, Random random){
			this.at = at;
			this.reach = reach;
			this.power = power;
			this.wait = wait;
			int arms = 4 + (int)Math.round(3 * power);
			double turn = random.nextDouble() * Math.PI * 2;
			for (int i = 0; i < arms; i++){
				double angle = turn + Math.PI * 2 * (i + 0.6D * random.nextDouble()) / arms, far = reach * (0.55D + 0.45D * random.nextDouble());
				List<Strand> tree = new ArrayList<Strand>();
				BoltShapes.tree(tree, at[0], at[1], at[2], at[0] + Math.cos(angle) * far, at[1], at[2] + Math.sin(angle) * far, 4, 0.20D, 3, 1, random);
				for (Strand s : tree) lay(world, s, at[1]);
			}
			sparks = new double[(int)(8 + 14 * power)][];
			for (int i = 0; i < sparks.length; i++){
				double angle = random.nextDouble() * Math.PI * 2, v = 2.0D + 7.0D * random.nextDouble();
				sparks[i] = new double[]{Math.cos(angle) * v, 3.0D + 8.0D * random.nextDouble(), Math.sin(angle) * v, 0.35D + 0.4D * random.nextDouble()};
			}
		}

		/** Puts a line on the floor below it. It ends where the floor drops or rises too much. */
		private void lay(World world, Strand s, double y){
			double[] p = s.points;
			double before = y;
			int n = 0;
			for (; n < s.count(); n++){
				double floor = ground(world, p[n * 3], before + 0.2D, p[n * 3 + 2], 2, 3);
				if (Math.abs(floor - before) > 1.6D) break;
				p[n * 3 + 1] = floor + 0.05D + 0.015D * (1.0D - s.size);
				before = floor;
			}
			if (n < 2) return;
			veins.add(n == s.count() ? s : new Strand(java.util.Arrays.copyOf(p, n * 3), s.from, s.to, s.size));
		}

		@Override
		double contact(){
			return wait;
		}

		@Override
		double life(){
			return wait + 2.6D;
		}

		@Override
		void draw(BoltFrame f, double whole){
			double age = whole - wait;
			if (age < 0) return;
			double grown = BoltShapes.easeOut(age / 0.16D), flash = BoltShapes.glow(age + BoltShapes.LEADER);
			double heat = Math.exp(-age / 0.8D) * BoltShapes.clamp((2.6D - age) / 0.6D);
			double live = age < 0.55D ? (0.55D + 0.45D * Math.sin(age * 61.0D + at[0])) * (1.0D - age / 0.55D) : 0.0D;
			double half = 0.030D + 0.022D * power;
			for (Strand s : veins){
				if (s.from >= grown) continue;
				double head = Math.min(1.0D, (grown - s.from) / Math.max(1.0E-3D, s.to - s.from));
				// first the current, then the burnt line it leaves
				if (flash + live > 0.03D) f.line(s.points, s.count(), 0, 0, 0, head, half * 1.4D * s.size, half * 0.3D, Math.min(1.0D, flash + live), 0.25D * (flash + live), 1.0D, 0.6D, tint);
				if (age > 0.12D) f.line(s.points, s.count(), 0, 0.004D, 0, head, half * s.size, half * 0.3D, heat, heat * 0.3D, 0.5D * heat, 1.5D, BoltFrame.EMBER);
			}
			f.pool(at[0], at[1] + 0.06D, at[2], reach * 1.25D, tint, 1, 0.62D * flash);
			f.light(at[0], at[1] + 0.5D, at[2], 0.7D + 1.6D * power * flash, tint, 0, 0.8D * flash);
			double[] q = new double[6];
			for (double[] v : sparks){
				if (age > v[3]) continue;
				double t0 = Math.max(0.0D, age - 0.035D), left = 1.0D - age / v[3];
				put(q, 0, v, t0);
				put(q, 3, v, age + 0.002D);
				f.line(q, 1.0D, 0.012D, 0.022D, 0.0D, left, tint);
			}
		}

		private void put(double[] q, int i, double[] v, double t){
			q[i] = at[0] + v[0] * t;
			q[i + 1] = Math.max(at[1] + 0.05D, at[1] + 0.2D + v[1] * t - 11.0D * t * t);
			q[i + 2] = at[2] + v[2] * t;
		}

		@Override
		void strike(World world){
			BoltClient.dust(world, at, power);
		}
	}

	/** A charge that bursts in the air: short bolts out of a point, all ways but into the floor. */
	static final class Burst extends BoltEffect {
		private final double[] at;
		private final double reach, wait;
		private final List<List<Strand>> arms = new ArrayList<List<Strand>>();

		Burst(double[] at, double reach, int count, double wait, Random random){
			this.at = at;
			this.reach = reach;
			this.wait = wait;
			for (int i = 0; i < count; i++){
				// evenly around the point, from a little below its height up
				double up = -0.15D + 1.05D * (i + 0.5D) / count, side = Math.sqrt(Math.max(0.0D, 1.0D - up * up)), angle = i * 2.39996D + random.nextDouble() * 0.6D;
				double far = reach * (0.5D + 0.5D * random.nextDouble());
				List<Strand> tree = new ArrayList<Strand>();
				BoltShapes.tree(tree, at[0], at[1], at[2], at[0] + Math.cos(angle) * side * far, at[1] + up * far, at[2] + Math.sin(angle) * side * far, 4, 0.24D, 3, 1, random);
				arms.add(tree);
			}
		}

		@Override
		double life(){
			return wait + 0.55D;
		}

		@Override
		void draw(BoltFrame f, double whole){
			double age = whole - wait;
			if (age < 0) return;
			double grown = BoltShapes.easeOut(age / 0.09D);
			f.light(at[0], at[1], at[2], reach * (0.35D + 0.75D * grown), tint, 1, 0.7D * Math.exp(-age / 0.10D));
			f.light(at[0], at[1], at[2], reach * 0.35D, tint, 0, Math.exp(-age / 0.07D));
			for (int i = 0; i < arms.size(); i++){
				// each arm lives on its own time, so that the burst crackles
				double own = age - 0.05D * (i % 4), a = own < 0 ? 0 : Math.exp(-own / 0.13D) * (0.7D + 0.3D * Math.sin(own * 90.0D + i * 2.0D));
				if (a > 0.02D) draw(f, arms.get(i), 0.055D * (0.5D + 0.5D * a), BoltShapes.easeOut(own / 0.08D), a, a * 0.8D, 1.0D, tint);
			}
		}
	}

	/** The way a projectile came, lit once more from its end back to its beginning. */
	static final class Return extends BoltEffect {
		private final double[] path;

		Return(double[] path){
			this.path = path;
		}

		@Override
		double life(){
			return 0.5D;
		}

		@Override
		void draw(BoltFrame f, double age){
			double a = Math.exp(-age / 0.10D) + (age > 0.16D ? 0.7D * Math.exp(-(age - 0.16D) / 0.09D) : 0);
			// the path is stored from the impact on
			f.line(path, BoltShapes.clamp(age / 0.05D), 0.11D * (0.5D + 0.6D * Math.min(1, a)), 0.05D, Math.min(1, a), Math.min(1, a) * 0.5D, tint);
		}
	}

	/** Arcs that run over a creature that was struck and go with it. */
	static final class Body extends BoltEffect {
		private final Entity on;
		private final double wait, lasts;
		private final long seed;

		Body(Entity on, double wait, double lasts, Random random){
			this.on = on;
			this.wait = wait;
			this.lasts = lasts;
			seed = random.nextLong();
		}

		@Override
		double life(){
			return on.isDead ? 0.0D : wait + lasts;
		}

		@Override
		void draw(BoltFrame f, double whole){
			double age = whole - wait;
			if (age < 0 || BoltClient.eyesOf(on)) return;
			double x = BoltClient.between(on.lastTickPosX, on.posX), y = BoltClient.between(on.lastTickPosY, on.posY) + on.boundingBox.minY - on.posY, z = BoltClient.between(on.lastTickPosZ, on.posZ);
			double left = 1.0D - age / lasts, r = on.width * 0.62D, h = on.height;
			for (int i = 0; i < (f.low ? 2 : 5); i++){
				Random random = new Random(seed + i * 977L + (long)(age * 16.0D + i * 0.37D) * 31L);
				double a0 = random.nextDouble() * Math.PI * 2, a1 = a0 + 1.2D + random.nextDouble() * 1.6D, y0 = random.nextDouble() * h, y1 = random.nextDouble() * h, am = (a0 + a1) / 2;
				double[] p = new double[27];
				double[] one = BoltShapes.crooked(x + Math.cos(a0) * r, y + y0, z + Math.sin(a0) * r, x + Math.cos(am) * r * 1.35D, y + (y0 + y1) / 2, z + Math.sin(am) * r * 1.35D, 2, 0.3D, random);
				double[] two = BoltShapes.crooked(x + Math.cos(am) * r * 1.35D, y + (y0 + y1) / 2, z + Math.sin(am) * r * 1.35D, x + Math.cos(a1) * r, y + y1, z + Math.sin(a1) * r, 2, 0.3D, random);
				System.arraycopy(one, 0, p, 0, 15);
				System.arraycopy(two, 0, p, 12, 15);
				f.line(p, 1.0D, 0.024D, 0.012D, left, left * 0.6D, tint);
			}
		}
	}

	/** The top of the ground near a height, a little up or further down: what one can stand on, so runes and plants do not count. The same height when there is none. */
	static double ground(World world, double x, double y, double z, int up, int down){
		int bx = MathHelper.floor_double(x), by = MathHelper.floor_double(y + 0.01D), bz = MathHelper.floor_double(z);
		if (!world.blockExists(bx, by, bz)) return y;
		boolean open = top(world, bx, by + up, bz) < 0;
		for (int h = by + up - 1; h >= by - down; h--){
			double top = top(world, bx, h, bz);
			if (top >= 0 && open) return top;
			open = top < 0;
		}
		return y;
	}

	private static double top(World world, int x, int y, int z){
		net.minecraft.block.Block block = world.getBlock(x, y, z);
		if (!block.getMaterial().blocksMovement()) return -1.0D;
		net.minecraft.util.AxisAlignedBB box = block.getCollisionBoundingBoxFromPool(world, x, y, z);
		return box == null ? -1.0D : box.maxY;
	}

	static double distance(double[] a, double[] b){
		double x = a[0] - b[0], y = a[1] - b[1], z = a[2] - b[2];
		return Math.sqrt(x * x + y * y + z * z);
	}

	/** Height of the first thing over a point that would stop a bolt, or the point plus most when it is open sky. */
	static double ceiling(World world, double x, double y, double z, int most){
		int bx = MathHelper.floor_double(x), by = MathHelper.floor_double(y + 0.01D), bz = MathHelper.floor_double(z);
		for (int h = 2; h < most; h++){
			Material m = world.getBlock(bx, by + h, bz).getMaterial();
			if (m.blocksMovement() && m != Material.leaves) return by + h;
		}
		return y + most;
	}
}

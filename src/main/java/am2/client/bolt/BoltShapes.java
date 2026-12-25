package am2.client.bolt;

import java.util.List;
import java.util.Random;

/**
 * The shape of lightning, with nothing of the game in it. A stroke is a line broken in the middle again and again, each
 * time by a part of its length, so that it is as crooked from afar as from near; from it leave thinner ones that go the
 * same way and split again.
 */
final class BoltShapes {
	/**
	 * Seconds of a stroke that falls: the leader feels its way down, then the current runs through the whole channel,
	 * comes back twice weaker, and the channel cools.
	 */
	static final double LEADER = 0.09D, SECOND = 0.27D, THIRD = 0.43D, END = 0.85D;

	private BoltShapes(){}

	/** One line of a bolt. */
	static final class Strand {
		/** x, y, z of each point. */
		final double[] points;
		/** When the leader gets to its first and to its last point, 0..1 of the way of the trunk. */
		final double from, to;
		/** How thick it is: 1 for the trunk. */
		final double size;

		Strand(double[] points, double from, double to, double size){
			this.points = points;
			this.from = from;
			this.to = to;
			this.size = size;
		}

		int count(){
			return points.length / 3;
		}
	}

	static double clamp(double v){
		return v != v ? 0.0D : v < 0 ? 0.0D : v > 1 ? 1.0D : v;
	}

	static double easeOut(double t){
		double left = 1.0D - clamp(t);
		return 1.0D - left * left * left;
	}

	/** A crooked line between two points: 2^levels pieces, each break up to rough times the length of what it breaks. */
	static double[] crooked(double ax, double ay, double az, double bx, double by, double bz, int levels, double rough, Random random){
		int pieces = 1 << levels;
		double[] p = new double[(pieces + 1) * 3];
		p[0] = ax;
		p[1] = ay;
		p[2] = az;
		int last = pieces * 3;
		p[last] = bx;
		p[last + 1] = by;
		p[last + 2] = bz;
		for (int step = pieces; step > 1; step /= 2){
			for (int i = 0; i < pieces; i += step){
				int a = i * 3, b = (i + step) * 3, m = (i + step / 2) * 3;
				double dx = p[b] - p[a], dy = p[b + 1] - p[a + 1], dz = p[b + 2] - p[a + 2];
				double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
				if (length < 1.0E-9D) length = 1.0E-9D;
				double rx = random.nextDouble() * 2 - 1, ry = random.nextDouble() * 2 - 1, rz = random.nextDouble() * 2 - 1;
				// only sideways: along the line it would double back
				double along = (rx * dx + ry * dy + rz * dz) / (length * length);
				double by1 = length * rough;
				double where = 0.5D + (random.nextDouble() - 0.5D) * 0.24D;
				p[m] = p[a] + dx * where + (rx - dx * along) * by1;
				p[m + 1] = p[a + 1] + dy * where + (ry - dy * along) * by1;
				p[m + 2] = p[a + 2] + dz * where + (rz - dz * along) * by1;
			}
		}
		return p;
	}

	/** A bolt with its branches, added to the list, the trunk first. forks is how many leave the trunk. */
	static void tree(List<Strand> out, double ax, double ay, double az, double bx, double by, double bz, int levels, double rough, int forks, int depth, Random random){
		grow(out, crooked(ax, ay, az, bx, by, bz, levels, rough, random), levels, rough, forks, depth, 0.0D, 1.0D, 1.0D, random);
	}

	private static void grow(List<Strand> out, double[] p, int levels, double rough, int forks, int depth, double from, double to, double size, Random random){
		out.add(new Strand(p, from, to, size));
		if (depth <= 0 || levels < 2) return;
		int n = p.length / 3 - 1;
		double dx = p[n * 3] - p[0], dy = p[n * 3 + 1] - p[1], dz = p[n * 3 + 2] - p[2], length = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (length < 1.0E-6D) return;
		dx /= length;
		dy /= length;
		dz /= length;
		for (int k = 0; k < forks; k++){
			double at = 0.10D + 0.74D * (k + random.nextDouble()) / forks;
			int i = Math.max(1, Math.min(n - 1, (int)Math.round(at * n)));
			// away from the line it leaves, between 20 and 50 degrees
			double sx = random.nextDouble() * 2 - 1, sy = random.nextDouble() * 2 - 1, sz = random.nextDouble() * 2 - 1;
			double along = sx * dx + sy * dy + sz * dz;
			sx -= dx * along;
			sy -= dy * along;
			sz -= dz * along;
			double side = Math.sqrt(sx * sx + sy * sy + sz * sz);
			if (side < 1.0E-3D) continue;
			double angle = 0.35D + 0.55D * random.nextDouble(), c = Math.cos(angle), s = Math.sin(angle) / side;
			double reach = length * (1.0D - at * 0.75D) * (0.16D + 0.40D * random.nextDouble() * random.nextDouble() + 0.08D);
			double ox = p[i * 3], oy = p[i * 3 + 1], oz = p[i * 3 + 2];
			double start = from + (to - from) * i / n;
			double[] q = crooked(ox, oy, oz, ox + (dx * c + sx * s) * reach, oy + (dy * c + sy * s) * reach, oz + (dz * c + sz * s) * reach, levels - 1, rough * 1.15D, random);
			grow(out, q, levels - 1, rough, Math.max(1, forks / 2), depth - 1, start, Math.min(1.0D, start + (to - from) * reach / length), size * (0.42D + 0.2D * random.nextDouble()), random);
		}
	}

	/** How bright the channel of a fallen stroke is, this long after it was called. */
	static double glow(double age){
		if (age < 0 || age >= END) return 0.0D;
		if (age < LEADER) return 0.30D;
		double main = 1.35D * Math.exp(-(age - LEADER) / 0.085D);
		double second = age < SECOND ? 0 : 0.95D * Math.exp(-(age - SECOND) / 0.070D);
		double third = age < THIRD ? 0 : 0.62D * Math.exp(-(age - THIRD) / 0.100D);
		double cooling = 0.16D * (1.0D - clamp((age - LEADER) / (END - LEADER)));
		return Math.min(1.35D, main + second + third + cooling);
	}

	/** The branches carry only the first stroke: they go out while the trunk still flickers. */
	static double branches(double age){
		if (age < LEADER) return glow(age);
		return Math.min(1.0D, 1.25D * Math.exp(-(age - LEADER) / 0.075D)) + 0.10D * glow(age);
	}

	/** Which of its three currents the channel carries: the path shifts a little each time. */
	static int current(double age){
		return age < SECOND ? 0 : age < THIRD ? 1 : 2;
	}
}

package am2.bosses.orathion.fight;

import java.util.ArrayList;
import java.util.List;

/** A snapshot of announced impacts on one disc. Times are relative to the snapshot. */
public final class ArenaRoutes {
	private static final double STEP = .26D, EDGE = 44D;
	private final double cx;
	private final List<double[]> areas = new ArrayList<double[]>();
	private final List<double[]> players = new ArrayList<double[]>();

	ArenaRoutes(double center) { cx = center; }

	static int gripWarning(int players) { return players <= 1 ? 34 : 32; }

	void player(double x, double z) { players.add(new double[]{x, z}); }

	public void mark(double x, double z, double radius, int first, int last) {
		if (last >= 0) areas.add(new double[]{x, z, radius + .55D, first - 2, last + 2});
	}

	/** Check a straight run, including reaction and time remaining at the destination. */
	boolean clear(double x, double z, double tx, double tz, int delay, int deadline) {
		if (Math.hypot(tx - cx, tz) > EDGE) return false;
		double dx = tx - x, dz = tz - z, distance = Math.hypot(dx, dz);
		if (distance > (deadline - delay) * STEP) return false;
		for (double[] a : areas) {
			if (a[3] > deadline) continue;
			double first = Math.max(0, a[3] - delay) * STEP;
			double last = Math.max(0, Math.min(deadline, a[4]) - delay) * STEP;
			double along = distance == 0 ? 0 : ((a[0] - x) * dx + (a[1] - z) * dz) / distance;
			double k = distance == 0 ? 0 : Math.min(distance, Math.max(first, Math.min(last, along))) / distance;
			if (Math.hypot(x + dx * k - a[0], z + dz * k - a[1]) <= a[2]) return false;
		}
		return true;
	}

	/** Search from the rim inward. Everyone must be able to reach the same circle. */
	double[] shelter(double angle, int deadline) {
		int delay = players.size() <= 1 ? 10 : 7;
		for (int r = 34; r >= 0; r -= 2) {
			for (int i = 0; i < (r == 0 ? 1 : 16); i++) {
				double a = angle + i * Math.PI / 8;
				double x = cx + r * Math.cos(a), z = r * Math.sin(a);
				boolean ok = true;
				for (double[] p : players) {
					double d = Math.hypot(p[0] - x, p[1] - z);
					double k = Math.min(1, (OrathionRules.SHELTER_RADIUS - 1) / Math.max(.01D, d));
					if (!clear(p[0], p[1], x + (p[0] - x) * k, z + (p[1] - z) * k, delay, deadline)) {
						ok = false;
						break;
					}
				}
				if (ok) return new double[]{x, z};
			}
		}
		return null;
	}

	/** Run far enough to leave the locked circle, with half a block of clearance. */
	boolean escape(double x, double z, double aimX, double aimZ, int ticks) {
		double distance = OrathionRules.GRASP_RADIUS + .5D;
		double start = Math.atan2(z - aimZ, x - aimX);
		for (int i = 0; i < 72; i++) {
			double a = start + i * Math.PI / 36;
			double tx = aimX + distance * Math.cos(a), tz = aimZ + distance * Math.sin(a);
			if (clear(x, z, tx, tz, 5, ticks)) return true;
		}
		return false;
	}
}

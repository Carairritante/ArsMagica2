package am2.client.phase;

import java.util.ArrayList;
import java.util.List;

/** The curves and the outline behind the pictures of the passage, with nothing of the game in them so they can be tested. */
final class PhaseShapes {
	/** The six directions: down, up, north, south, west, east. */
	static final int[][] SIDES = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};

	/** What the outline has to know about a position. */
	interface Cells {
		/** It belongs to the passage. */
		boolean open(int x, int y, int z);
		/** It is a wall the passage goes through (never asked about an open position). */
		boolean solid(int x, int y, int z);
	}

	/** One side of a line of the outline: from (ax, ay, az) to (bx, by, bz), and the way out of the wall. */
	static final class Edge {
		final int ax, ay, az, bx, by, bz, outX, outY, outZ;

		Edge(int ax, int ay, int az, int bx, int by, int bz, int[] out){
			this.ax = ax;
			this.ay = ay;
			this.az = az;
			this.bx = bx;
			this.by = by;
			this.bz = bz;
			outX = out[0];
			outY = out[1];
			outZ = out[2];
		}
	}

	private PhaseShapes(){}

	static double clamp(double value){
		return Double.isNaN(value) ? 0.0D : Math.max(0.0D, Math.min(1.0D, value));
	}

	/** Fast, then slow. */
	static double easeOut(double t){
		double left = 1.0D - clamp(t);
		return 1.0D - left * left * left;
	}

	/** Fast, a little too far, and back: how things move in anime. */
	static double overshoot(double t){
		double left = clamp(t) - 1.0D;
		return 1.0D + 2.7D * left * left * left + 1.7D * left * left;
	}

	/** From 0 up to 1 and back to 0. */
	static double bump(double t){
		return t <= 0 || t >= 1 ? 0.0D : Math.sin(Math.PI * t);
	}

	/** Which sides of an open position are walls of the passage. */
	static List<Integer> walls(int x, int y, int z, Cells cells){
		List<Integer> found = new ArrayList<Integer>(6);
		for (int side = 0; side < 6; side++) if (wall(x, y, z, side, cells)) found.add(side);
		return found;
	}

	private static boolean wall(int x, int y, int z, int side, Cells cells){
		int[] d = SIDES[side];
		return !cells.open(x + d[0], y + d[1], z + d[2]) && cells.solid(x + d[0], y + d[1], z + d[2]);
	}

	/**
	 * The outline of the hole where an open position reaches the surface: the edges between a side that is a wall and
	 * a side that is open air.
	 */
	static List<Edge> outline(int x, int y, int z, Cells cells){
		List<Edge> found = new ArrayList<Edge>(4);
		for (int out = 0; out < 6; out++){
			int[] o = SIDES[out];
			if (cells.open(x + o[0], y + o[1], z + o[2]) || cells.solid(x + o[0], y + o[1], z + o[2])) continue;
			for (int side = 0; side < 6; side++){
				if (side / 2 == out / 2 || !wall(x, y, z, side, cells)) continue;
				int[] s = SIDES[side];
				// the corner both sides share, and the axis neither of them is on
				int px = x + (o[0] + s[0] + 1) / 2, py = y + (o[1] + s[1] + 1) / 2, pz = z + (o[2] + s[2] + 1) / 2;
				int dx = o[0] == 0 && s[0] == 0 ? 1 : 0, dy = o[1] == 0 && s[1] == 0 ? 1 : 0, dz = o[2] == 0 && s[2] == 0 ? 1 : 0;
				if (dx == 1) px = x;
				if (dy == 1) py = y;
				if (dz == 1) pz = z;
				found.add(new Edge(px, py, pz, px + dx, py + dy, pz + dz, o));
			}
		}
		return found;
	}

	/** Where the middle of a block that stepped aside ends up, sideways from the way: clear of it, on the side it was. */
	static double aside(double side, int sign){
		return sign * (1.30D + 0.26D * Math.abs(side));
	}

	static double[] cross(double[] a, double[] b){
		return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
	}

	static double[] unit(double[] v){
		double length = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
		return length < 1.0E-9D ? new double[]{0, 1, 0} : new double[]{v[0] / length, v[1] / length, v[2] / length};
	}
}

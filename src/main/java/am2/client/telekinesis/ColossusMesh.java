package am2.client.telekinesis;

import java.util.ArrayList;
import java.util.List;

/**
 * The skin of the Colossus Hand, made once in code: a right hand and forearm as one smooth surface, with how much
 * each point follows each bone of {@link ColossusRig}. Space of the hand: z from the wrist (0) to the fingertips,
 * y to the side of the thumb, x out of the palm; the palm is about one long. Nothing of the game in it.
 */
final class ColossusMesh {
	/** Fingers from the index to the little one: root, bone lengths, thickness and how far each fans out (degrees). */
	static final double[][] ROOT = {{0.02D, 0.51D, 0.98D}, {0.02D, 0.17D, 1.05D}, {0.02D, -0.17D, 1.01D}, {0.02D, -0.50D, 0.90D}};
	static final double[][] LENGTH = {{0.50D, 0.33D, 0.27D}, {0.55D, 0.37D, 0.29D}, {0.51D, 0.34D, 0.28D}, {0.40D, 0.27D, 0.24D}};
	static final double[] THICK = {0.158D, 0.166D, 0.157D, 0.138D}, FAN = {7.0D, 1.5D, -4.5D, -11.0D};
	static final double[] THUMB_ROOT = {0.10D, 0.34D, 0.20D}, THUMB_DIRECTION = {0.22D, 0.70D, 0.68D}, THUMB_LENGTH = {0.46D, 0.38D, 0.31D};
	static final double THUMB_THICK = 0.182D;
	/** Where the forearm goes into the rift, and the bones: forearm, palm, three for each finger, three for the thumb. */
	static final double ARM = 2.75D;
	static final int BONES = 17, THUMB = 14;

	final int count, faces;
	/** Three numbers for each point. */
	final float[] at, normal;
	/** Four bones and their shares for each point. */
	final byte[] bone;
	final float[] share;
	/** For each point: 0 at the rift to 1 at the fingertips, a random number and how near a crack it is (1 on it). */
	final float[] along, noise, crack;
	/** Four points for each face. */
	final int[] quad;

	private ColossusMesh(List<double[]> points, List<int[]> quads){
		count = points.size();
		faces = quads.size();
		at = new float[count * 3];
		normal = new float[count * 3];
		bone = new byte[count * 4];
		share = new float[count * 4];
		along = new float[count];
		noise = new float[count];
		crack = new float[count];
		quad = new int[faces * 4];
		for (int i = 0; i < faces; i++) System.arraycopy(quads.get(i), 0, quad, i * 4, 4);
		double[] reach = new double[BONES];
		for (int i = 0; i < count; i++){
			double[] p = points.get(i);
			double e = 0.02D, nx = distance(p[0] + e, p[1], p[2]) - distance(p[0] - e, p[1], p[2]),
					ny = distance(p[0], p[1] + e, p[2]) - distance(p[0], p[1] - e, p[2]), nz = distance(p[0], p[1], p[2] + e) - distance(p[0], p[1], p[2] - e);
			double length = Math.max(1.0E-9D, Math.sqrt(nx * nx + ny * ny + nz * nz));
			for (int k = 0; k < 3; k++) at[i * 3 + k] = (float)p[k];
			normal[i * 3] = (float)(nx / length);
			normal[i * 3 + 1] = (float)(ny / length);
			normal[i * 3 + 2] = (float)(nz / length);
			weigh(i, p, reach);
			along[i] = (float)Math.max(0, Math.min(1, (p[2] + ARM) / (ARM + 2.2D)));
			noise[i] = (float)noise(p[0] * 4.0D, p[1] * 4.0D, p[2] * 4.0D);
			crack[i] = (float)cracked(p[0] * 2.6D, p[1] * 2.6D, p[2] * 2.6D);
		}
	}

	/** The nearer a bone, the more a point follows it: only close to a joint two of them share it. */
	private void weigh(int i, double[] p, double[] reach){
		double total = 0;
		for (int b = 0; b < BONES; b++){
			double[] s = ColossusRig.SEGMENT[b];
			double d = b == 0 ? Math.max(0.05D, p[2] < 0 ? 0.05D : 0.05D + p[2] * 1.2D) : b == 1 ? Math.max(0.05D, palm(p[0], p[1], p[2]) + 0.09D + Math.max(0, -p[2]) * 1.2D)
					: Math.max(0.05D, capsule(p[0], p[1], p[2], s, 0, 0) - s[6] + 0.07D);
			reach[b] = 1.0D / Math.pow(d, 5);
			total += reach[b];
		}
		double kept = 0;
		for (int k = 0; k < 4; k++){
			int best = 0;
			for (int b = 1; b < BONES; b++) if (reach[b] > reach[best]) best = b;
			bone[i * 4 + k] = (byte)best;
			share[i * 4 + k] = (float)(reach[best] / total);
			kept += reach[best] / total;
			reach[best] = -1;
		}
		for (int k = 0; k < 4; k++) share[i * 4 + k] /= (float)kept;
	}

	// ---------------------------------------------------------------- the shape

	/** How far a point is from the surface, negative inside. */
	static double distance(double x, double y, double z){
		double best = 9.0D;
		for (int f = 0; f < 5; f++){
			double d = 9.0D;
			for (int j = 0; j < 3; j++){
				double[] s = ColossusRig.SEGMENT[2 + f * 3 + j];
				double c = capsule(x, y, z, s, s[6], s[7]);
				// knuckles: a little thicker where a bone begins
				double kx = x - s[0] + 0.02D, ky = y - s[1], kz = z - s[2];
				c = blend(c, Math.sqrt(kx * kx + ky * ky + kz * kz) - s[6] * 1.10D, 0.05D);
				d = blend(d, c, 0.04D);
			}
			best = Math.min(best, d);
		}
		double body = blend(palm(x, y, z), arm(x, y, z), 0.22D);
		return blend(best, body, 0.09D);
	}

	private static double palm(double x, double y, double z){
		// a rounded slab, narrower at the wrist and hollow in the middle
		double wide = 0.42D + 0.23D * Math.max(0, Math.min(1, z / 0.8D));
		double qx = Math.abs(x) - 0.06D, qy = Math.abs(y) - (wide - 0.12D), qz = Math.abs(z - 0.50D) - 0.36D;
		double ox = Math.max(qx, 0), oy = Math.max(qy, 0), oz = Math.max(qz, 0);
		double slab = Math.sqrt(ox * ox + oy * oy + oz * oz) + Math.min(0, Math.max(qx, Math.max(qy, qz))) - 0.14D;
		// the ball of the thumb and the heel on the other side
		slab = blend(slab, capsule(x, y, z, new double[]{0.10D, 0.26D, 0.18D, 0.14D, 0.40D, 0.48D}, 0.19D, 0.15D), 0.10D);
		return blend(slab, capsule(x, y, z, new double[]{0.08D, -0.30D, 0.15D, 0.07D, -0.38D, 0.60D}, 0.16D, 0.13D), 0.10D);
	}

	private static double arm(double x, double y, double z){
		double back = Math.max(0, Math.min(1, -z / ARM)), swell = Math.sin(Math.PI * Math.min(1, back * 1.15D));
		double rx = 0.21D + 0.10D * back + 0.12D * swell, ry = 0.29D + 0.09D * back + 0.12D * swell;
		double round = (Math.sqrt(x * x / (rx * rx) + y * y / (ry * ry)) - 1.0D) * Math.min(rx, ry);
		double ends = Math.max(z - 0.12D, -ARM - z);
		return Math.max(round, ends);
	}

	private static double capsule(double x, double y, double z, double[] s, double ra, double rb){
		double bx = s[3] - s[0], by = s[4] - s[1], bz = s[5] - s[2], px = x - s[0], py = y - s[1], pz = z - s[2];
		double t = Math.max(0, Math.min(1, (px * bx + py * by + pz * bz) / (bx * bx + by * by + bz * bz)));
		double dx = px - bx * t, dy = py - by * t, dz = pz - bz * t;
		return Math.sqrt(dx * dx + dy * dy + dz * dz) - (ra + (rb - ra) * t);
	}

	private static double blend(double a, double b, double k){
		double h = Math.max(k - Math.abs(a - b), 0) / k;
		return Math.min(a, b) - h * h * k * 0.25D;
	}

	// ---------------------------------------------------------------- patterns

	private static double hash(int x, int y, int z){
		int h = x * 374761393 + y * 668265263 + z * 1274126177;
		h = (h ^ h >>> 13) * 1103515245;
		return ((h ^ h >>> 16) & 0xFFFFFF) / (double)0x1000000;
	}

	private static double noise(double x, double y, double z){
		int ix = (int)Math.floor(x), iy = (int)Math.floor(y), iz = (int)Math.floor(z);
		double fx = x - ix, fy = y - iy, fz = z - iz, out = 0;
		for (int c = 0; c < 8; c++){
			int a = c & 1, b = c >> 1 & 1, d = c >> 2;
			out += hash(ix + a, iy + b, iz + d) * (a == 1 ? fx : 1 - fx) * (b == 1 ? fy : 1 - fy) * (d == 1 ? fz : 1 - fz);
		}
		return out;
	}

	/** Near 1 on the borders between the cells of a random mosaic. */
	private static double cracked(double x, double y, double z){
		int ix = (int)Math.floor(x), iy = (int)Math.floor(y), iz = (int)Math.floor(z);
		double first = 9, second = 9;
		for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) for (int c = -1; c <= 1; c++){
			int cx = ix + a, cy = iy + b, cz = iz + c;
			double dx = cx + hash(cx, cy, cz) - x, dy = cy + hash(cx + 71, cy, cz) - y, dz = cz + hash(cx, cy + 71, cz) - z;
			double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (d < first){
				second = first;
				first = d;
			}else if (d < second) second = d;
		}
		return Math.max(0, 1.0D - (second - first) / 0.22D);
	}

	// ---------------------------------------------------------------- from shape to faces

	/** One point in each cell of the grid the surface passes through, joined across every edge it crosses. */
	static ColossusMesh build(double cell){
		double x0 = -0.66D, y0 = -0.95D, z0 = -ARM - 0.12D;
		int nx = (int)Math.ceil(1.50D / cell), ny = (int)Math.ceil(2.45D / cell), nz = (int)Math.ceil((ARM + 0.12D + 2.55D) / cell);
		double[] value = new double[(nx + 1) * (ny + 1) * (nz + 1)];
		for (int k = 0, n = 0; k <= nz; k++) for (int j = 0; j <= ny; j++) for (int i = 0; i <= nx; i++, n++)
			value[n] = distance(x0 + i * cell, y0 + j * cell, z0 + k * cell);
		int sy = nx + 1, sz = (nx + 1) * (ny + 1);
		int[] index = new int[value.length];
		List<double[]> points = new ArrayList<double[]>();
		List<int[]> quads = new ArrayList<int[]>();
		int[] corner = {0, 1, sy, sy + 1, sz, sz + 1, sz + sy, sz + sy + 1};
		int[][] edges = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
		for (int k = 0; k < nz; k++) for (int j = 0; j < ny; j++) for (int i = 0; i < nx; i++){
			int n = i + j * sy + k * sz, crossed = 0;
			double px = 0, py = 0, pz = 0;
			for (int[] e : edges){
				double a = value[n + corner[e[0]]], b = value[n + corner[e[1]]];
				if (a < 0 == b < 0) continue;
				double t = a / (a - b);
				px += (e[0] & 1) + ((e[1] & 1) - (e[0] & 1)) * t;
				py += (e[0] >> 1 & 1) + ((e[1] >> 1 & 1) - (e[0] >> 1 & 1)) * t;
				pz += (e[0] >> 2) + ((e[1] >> 2) - (e[0] >> 2)) * t;
				crossed++;
			}
			index[n] = -1;
			if (crossed == 0) continue;
			index[n] = points.size();
			points.add(new double[]{x0 + (i + px / crossed) * cell, y0 + (j + py / crossed) * cell, z0 + (k + pz / crossed) * cell});
		}
		for (int k = 1; k < nz; k++) for (int j = 1; j < ny; j++) for (int i = 1; i < nx; i++){
			int n = i + j * sy + k * sz;
			boolean inside = value[n] < 0;
			if (inside != value[n + 1] < 0) face(quads, index, inside, n, n - sy, n - sy - sz, n - sz);
			if (inside != value[n + sy] < 0) face(quads, index, inside, n, n - sz, n - sz - 1, n - 1);
			if (inside != value[n + sz] < 0) face(quads, index, inside, n, n - 1, n - 1 - sy, n - sy);
		}
		return new ColossusMesh(points, quads);
	}

	private static void face(List<int[]> quads, int[] index, boolean inside, int a, int b, int c, int d){
		quads.add(inside ? new int[]{index[a], index[b], index[c], index[d]} : new int[]{index[d], index[c], index[b], index[a]});
	}
}

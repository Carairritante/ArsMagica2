package am2.client.telekinesis;

/**
 * The bones of the Colossus Hand and how it poses them: open, closed round something of any size, or clenched. Same
 * space as {@link ColossusMesh}. Plain arithmetic, unit tested.
 */
final class ColossusRig {
	/** At rest: from x y z, to x y z, thickness at both ends. */
	static final double[][] SEGMENT = new double[ColossusMesh.BONES][];
	static {
		SEGMENT[0] = new double[]{0, 0, -ColossusMesh.ARM, 0, 0, 0, 0.3D, 0.3D};
		SEGMENT[1] = new double[]{0, 0, 0, 0, 0, 0.95D, 0.3D, 0.3D};
		for (int f = 0; f < 4; f++){
			double fan = Math.toRadians(ColossusMesh.FAN[f]), thick = ColossusMesh.THICK[f];
			chain(2 + f * 3, ColossusMesh.ROOT[f], new double[]{0, Math.sin(fan), Math.cos(fan)}, ColossusMesh.LENGTH[f], thick);
		}
		chain(ColossusMesh.THUMB, ColossusMesh.THUMB_ROOT, unit(ColossusMesh.THUMB_DIRECTION), ColossusMesh.THUMB_LENGTH, ColossusMesh.THUMB_THICK);
	}

	private static void chain(int bone, double[] root, double[] way, double[] lengths, double thick){
		double[] p = root;
		for (int j = 0; j < 3; j++){
			double[] q = {p[0] + way[0] * lengths[j], p[1] + way[1] * lengths[j], p[2] + way[2] * lengths[j]};
			SEGMENT[bone + j] = new double[]{p[0], p[1], p[2], q[0], q[1], q[2], thick * (1 - 0.13D * j), thick * (0.87D - 0.13D * j)};
			p = q;
		}
	}

	/** The surface of the palm, and how far along it the thing held sits. */
	static final double PALM = 0.19D, SEAT = 0.80D;
	/** Which way the thumb's bones point: open, and closed over something. */
	private static final double[][] THUMB_OPEN = {{0.34D, 0.80D, 0.50D}, {0.20D, 0.80D, 0.56D}, {0.12D, 0.74D, 0.66D}},
			THUMB_SHUT = {{0.72D, 0.52D, 0.46D}, {0.93D, 0.02D, 0.36D}, {0.62D, -0.38D, 0.69D}};

	/** A turn and a move for each bone, as three rows of four. */
	final double[][] bones = new double[ColossusMesh.BONES][12];
	private final double[] angles = new double[12];

	ColossusRig(){
		pose(1, 0.6D, 0);
	}

	/**
	 * @param open 1 with the fingers spread, 0 closed round the thing
	 * @param radius half the width of the thing, in the hand's own size
	 * @param tremor how much the fingers shiver, in degrees, and where each is in it
	 */
	void pose(double open, double radius, double... tremor){
		identity(bones[0]);
		identity(bones[1]);
		double shake = tremor.length > 0 ? tremor[0] : 0, phase = tremor.length > 1 ? tremor[1] : 0;
		for (int f = 0; f < 4; f++){
			curl(f, radius, angles);
			double[] parent = bones[1];
			// the little finger leads as they close, the index leads as they open
			double lag = Math.max(0, Math.min(1, open * 1.35D - 0.35D * f / 3.0D));
			for (int j = 0; j < 3; j++){
				double loose = j == 0 ? -7 : 11 + 2 * f;
				double degrees = angles[j] + (loose - angles[j]) * lag + shake * Math.sin(phase * (1.0D + 0.13D * f) + f * 1.7D + j);
				double[] s = SEGMENT[2 + f * 3 + j];
				double fan = j == 0 ? -ColossusMesh.FAN[f] * 0.55D * (1 - lag) + ColossusMesh.FAN[f] * 0.9D * lag : 0;
				bend(parent, s, degrees, fan, bones[2 + f * 3 + j]);
				parent = bones[2 + f * 3 + j];
			}
		}
		thumb(open, radius, shake * Math.sin(phase * 1.21D));
	}

	/** How far each joint of a finger turns so that it lies on a round thing resting on the palm. */
	private static void curl(int f, double radius, double[] out){
		double thick = ColossusMesh.THICK[f], cx = PALM + radius, cz = SEAT, x = ColossusMesh.ROOT[f][0], z = ColossusMesh.ROOT[f][2], turn = 0;
		for (int j = 0; j < 3; j++){
			double length = ColossusMesh.LENGTH[f][j], keep = radius + thick * (0.92D - 0.13D * j), most = j == 0 ? 95 : 100, best = 0;
			for (double a = 0; a <= most; a += 1.5D){
				double w = Math.toRadians(turn + a), dx = Math.sin(w), dz = Math.cos(w);
				double t = Math.max(0, Math.min(length, (cx - x) * dx + (cz - z) * dz));
				double ox = x + dx * t - cx, oz = z + dz * t - cz;
				if (a > 0 && Math.sqrt(ox * ox + oz * oz) < keep) break;
				best = a;
			}
			out[j] = best;
			turn += best;
			x += Math.sin(Math.toRadians(turn)) * length;
			z += Math.cos(Math.toRadians(turn)) * length;
		}
	}

	private void thumb(double open, double radius, double shake){
		double[] p = ColossusMesh.THUMB_ROOT, rest = unit(ColossusMesh.THUMB_DIRECTION);
		// round something wide it stays further out
		double wide = Math.max(0, Math.min(1, (radius - 0.30D) / 0.9D));
		for (int j = 0; j < 3; j++){
			double[] way = new double[3];
			for (int k = 0; k < 3; k++){
				double shut = THUMB_SHUT[j][k] + (THUMB_OPEN[0][k] - THUMB_SHUT[j][k]) * wide * (j == 0 ? 0.25D : 0.45D);
				way[k] = shut + (THUMB_OPEN[j][k] - shut) * open;
			}
			way[1] += Math.toRadians(shake);
			way = unit(way);
			double[] m = bones[ColossusMesh.THUMB + j], s = SEGMENT[ColossusMesh.THUMB + j];
			between(rest, way, m);
			for (int r = 0; r < 3; r++) m[r * 4 + 3] = p[r] - (m[r * 4] * s[0] + m[r * 4 + 1] * s[1] + m[r * 4 + 2] * s[2]);
			p = apply(m, s[3], s[4], s[5]);
		}
	}

	/** The parent's turn, then towards the palm and sideways round the start of this bone. */
	private static void bend(double[] parent, double[] s, double degrees, double fan, double[] out){
		double a = Math.toRadians(degrees), b = Math.toRadians(-fan), ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b);
		// about y, then about x
		double[] m = {ca, sa * sb, sa * cb, 0, 0, cb, -sb, 0, -sa, ca * sb, ca * cb, 0};
		for (int r = 0; r < 3; r++) m[r * 4 + 3] = s[r] - (m[r * 4] * s[0] + m[r * 4 + 1] * s[1] + m[r * 4 + 2] * s[2]);
		for (int r = 0; r < 12; r += 4)
			for (int c = 0; c < 4; c++) out[r + c] = parent[r] * m[c] + parent[r + 1] * m[4 + c] + parent[r + 2] * m[8 + c] + (c == 3 ? parent[r + 3] : 0);
	}

	/** The shortest turn from one direction to another. */
	private static void between(double[] a, double[] b, double[] m){
		double x = a[1] * b[2] - a[2] * b[1], y = a[2] * b[0] - a[0] * b[2], z = a[0] * b[1] - a[1] * b[0], c = a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
		double k = 1.0D / Math.max(0.05D, 1.0D + c);
		m[0] = x * x * k + c; m[1] = x * y * k - z; m[2] = x * z * k + y;
		m[4] = x * y * k + z; m[5] = y * y * k + c; m[6] = y * z * k - x;
		m[8] = x * z * k - y; m[9] = y * z * k + x; m[10] = z * z * k + c;
	}

	static double[] apply(double[] m, double x, double y, double z){
		return new double[]{m[0] * x + m[1] * y + m[2] * z + m[3], m[4] * x + m[5] * y + m[6] * z + m[7], m[8] * x + m[9] * y + m[10] * z + m[11]};
	}

	private static void identity(double[] m){
		for (int i = 0; i < 12; i++) m[i] = i % 5 == 0 ? 1 : 0;
	}

	static double[] unit(double[] v){
		double length = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
		return length < 1.0E-9D ? new double[]{0, 0, 1} : new double[]{v[0] / length, v[1] / length, v[2] / length};
	}

	/** The points of the skin and which way they face, moved with the bones. */
	void skin(ColossusMesh mesh, float[] at, float[] normal){
		for (int i = 0; i < mesh.count; i++){
			float px = mesh.at[i * 3], py = mesh.at[i * 3 + 1], pz = mesh.at[i * 3 + 2], nx = mesh.normal[i * 3], ny = mesh.normal[i * 3 + 1], nz = mesh.normal[i * 3 + 2];
			double x = 0, y = 0, z = 0, u = 0, v = 0, w = 0;
			for (int k = 0; k < 4; k++){
				float s = mesh.share[i * 4 + k];
				if (s < 0.004F) continue;
				double[] m = bones[mesh.bone[i * 4 + k]];
				x += s * (m[0] * px + m[1] * py + m[2] * pz + m[3]);
				y += s * (m[4] * px + m[5] * py + m[6] * pz + m[7]);
				z += s * (m[8] * px + m[9] * py + m[10] * pz + m[11]);
				u += s * (m[0] * nx + m[1] * ny + m[2] * nz);
				v += s * (m[4] * nx + m[5] * ny + m[6] * nz);
				w += s * (m[8] * nx + m[9] * ny + m[10] * nz);
			}
			double length = Math.max(1.0E-6D, Math.sqrt(u * u + v * v + w * w));
			at[i * 3] = (float)x;
			at[i * 3 + 1] = (float)y;
			at[i * 3 + 2] = (float)z;
			normal[i * 3] = (float)(u / length);
			normal[i * 3 + 1] = (float)(v / length);
			normal[i * 3 + 2] = (float)(w / length);
		}
	}
}

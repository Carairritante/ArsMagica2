package am2.client.slash;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** The curves and the geometry behind the pictures of a cut, with nothing of the game in them so they can be tested. */
final class SlashShapes {
	/** Seconds: the picture comes apart, stays apart, and slides back. */
	static final double SPLIT_OPEN = 0.06D, SPLIT_HOLD = 0.26D, SPLIT_END = 0.80D;

	private SlashShapes(){}

	static double clamp(double value){
		return Double.isNaN(value) ? 0.0D : Math.max(0.0D, Math.min(1.0D, value));
	}

	/** Fast, then slow. */
	static double easeOut(double t){
		double left = 1.0D - clamp(t);
		return 1.0D - left * left * left;
	}

	/** Slow, then fast. */
	static double easeIn(double t){
		double c = clamp(t);
		return c * c;
	}

	/** How far apart the two halves of the screen are, 0..1, this long after the cut landed. */
	static double split(double age){
		if (age <= 0 || age >= SPLIT_END) return 0.0D;
		if (age < SPLIT_OPEN) return easeOut(age / SPLIT_OPEN);
		if (age < SPLIT_HOLD) return 1.0D;
		double back = (age - SPLIT_HOLD) / (SPLIT_END - SPLIT_HOLD);
		return 1.0D - back * back * (3.0D - 2.0D * back);
	}

	/**
	 * The part of a polygon (x, y pairs, in order) on the side of a line its normal points to. The line passes through
	 * (px, py). Empty when nothing is left.
	 */
	static double[] half(double[] polygon, double px, double py, double nx, double ny){
		int n = polygon.length / 2;
		double[] out = new double[(n * 2 + 2) * 2];
		int count = 0;
		for (int i = 0; i < n; i++){
			int k = (i + 1) % n;
			double ax = polygon[i * 2], ay = polygon[i * 2 + 1], bx = polygon[k * 2], by = polygon[k * 2 + 1];
			double a = (ax - px) * nx + (ay - py) * ny, b = (bx - px) * nx + (by - py) * ny;
			if (a >= 0){
				out[count++] = ax;
				out[count++] = ay;
			}
			if ((a > 0 && b < 0) || (a < 0 && b > 0)){
				double t = a / (a - b);
				out[count++] = ax + (bx - ax) * t;
				out[count++] = ay + (by - ay) * t;
			}
		}
		return count < 6 ? new double[0] : Arrays.copyOf(out, count);
	}

	/**
	 * Depths along a stroke kept from jumping: none is more than step away from its neighbour, and none is ever
	 * pushed further than it was (so the line never sinks into what stopped it).
	 */
	static double[] envelope(double[] depths, double step){
		double[] out = depths.clone();
		for (int i = 1; i < out.length; i++) out[i] = Math.min(out[i], out[i - 1] + step);
		for (int i = out.length - 2; i >= 0; i--) out[i] = Math.min(out[i], out[i + 1] + step);
		return out;
	}

	/** Two directions (unit) that lie in the plane with this normal. */
	static double[][] basis(double[] normal){
		double[] other = Math.abs(normal[1]) < 0.9D ? new double[]{0, 1, 0} : new double[]{1, 0, 0};
		double[] u = unit(cross(other, normal));
		return new double[][]{u, cross(normal, u)};
	}

	/** Where a plane through the middle of a unit cube (centred on 0) cuts it: the corners of that face, in order. */
	static List<double[]> section(final double[] normal){
		List<double[]> found = new ArrayList<double[]>();
		for (int axis = 0; axis < 3; axis++){
			int b = (axis + 1) % 3, c = (axis + 2) % 3;
			if (Math.abs(normal[axis]) < 1.0E-9D) continue;
			for (int corner = 0; corner < 4; corner++){
				double[] p = new double[3];
				p[b] = (corner & 1) == 0 ? -0.5D : 0.5D;
				p[c] = (corner & 2) == 0 ? -0.5D : 0.5D;
				p[axis] = -(normal[b] * p[b] + normal[c] * p[c]) / normal[axis];
				if (Math.abs(p[axis]) > 0.5D + 1.0E-9D) continue;
				boolean known = false;
				for (double[] q : found) known |= Math.abs(p[0] - q[0]) + Math.abs(p[1] - q[1]) + Math.abs(p[2] - q[2]) < 1.0E-6D;
				if (!known) found.add(p);
			}
		}
		final double[][] basis = basis(normal);
		Collections.sort(found, new Comparator<double[]>(){
			public int compare(double[] p, double[] q){
				return Double.compare(Math.atan2(dot(p, basis[1]), dot(p, basis[0])), Math.atan2(dot(q, basis[1]), dot(q, basis[0])));
			}
		});
		return found;
	}

	/**
	 * Which way the two halves of something cut go: the direction the upper half slides, along the cut and downhill.
	 * With a cut so upright that no half rests on the other, null: both fall outward.
	 */
	static double[] slide(double[] normal, double[] direction){
		if (Math.abs(normal[1]) < 0.35D) return null;
		double sign = direction[1] > 0 ? -1.0D : 1.0D;
		return new double[]{direction[0] * sign, direction[1] * sign, direction[2] * sign};
	}

	/** A smooth curve through four points: the place between b and c, f 0..1. */
	static double[] curve(double[] a, double[] b, double[] c, double[] d, double f){
		double[] out = new double[b.length];
		for (int i = 0; i < out.length; i++)
			out[i] = 0.5D * (2 * b[i] + (c[i] - a[i]) * f + (2 * a[i] - 5 * b[i] + 4 * c[i] - d[i]) * f * f + (3 * b[i] - a[i] - 3 * c[i] + d[i]) * f * f * f);
		return out;
	}

	static double dot(double[] a, double[] b){
		return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
	}

	static double[] cross(double[] a, double[] b){
		return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
	}

	static double[] unit(double[] v){
		double length = Math.sqrt(dot(v, v));
		return length < 1.0E-9D ? new double[]{0, 1, 0} : new double[]{v[0] / length, v[1] / length, v[2] / length};
	}
}

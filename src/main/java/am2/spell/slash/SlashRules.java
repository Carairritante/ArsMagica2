package am2.spell.slash;

/**
 * The numbers and the geometry of the Dismantle (Silver) and World Slash (Golden) spells, with nothing of the
 * game in them so that they can be tested. The player draws on the screen; a stroke is a list of points
 * (u, v) in 0..1 with v growing downward, and it is turned into the rays through those points of the player's own
 * camera. What lies along those rays, between a near and a far distance, is what is cut.
 */
public final class SlashRules {
	/** Strokes and points a cast may carry. */
	public static final int SILVER_STROKES = 3, GOLDEN_STROKES = 1, MAX_POINTS = 48;
	/** Nearest the cut reaches, and the farthest of each spell. */
	public static final double NEAR = 1.5D, SILVER_FAR = 14.0D, GOLDEN_FAR = 80.0D;
	/** However much Range a spell has, nothing is cut farther than this. */
	public static final double MAX_FAR = 160.0D;
	/** How long the screen waits for the drawing, in seconds, and how much each Duration modifier adds. */
	public static final double SILVER_SECONDS = 3.0D, GOLDEN_SECONDS = 4.0D, SECONDS_PER_DURATION = 1.0D, MAX_SECONDS = 8.0D;
	/** The server waits this much longer than the screen for the answer, in ticks. */
	public static final int GRACE_TICKS = 50;
	/** Ticks before the same player may open the screen again. */
	public static final int COOLDOWN_TICKS = 60;
	/** Blocks one cast may take out, and the hardest block it can cut. */
	public static final int SILVER_BLOCKS = 48, GOLDEN_BLOCKS = 1200;
	public static final double SILVER_HARDNESS = 5.0D, GOLDEN_HARDNESS = 60.0D;
	/** What the World Slash takes from a creature: this much, or this share of its health when that is more. */
	public static final double GOLDEN_DAMAGE = 100.0D, GOLDEN_SHARE = 0.75D;
	/** Where the World Slash is drawn from: blocks behind the eyes of the caster, and above them, on their own screen. */
	public static final double CAMERA_BACK = 16.0D, CAMERA_LIFT = 5.0D;
	/** Solid blocks one ray cuts through before it stops. */
	public static final int SILVER_DEPTH = 4, GOLDEN_DEPTH = 24;

	private SlashRules(){}

	/** Longest a single stroke may be, in screen units (the screen is 2 tall): a cut is a slash, not a scribble. */
	public static final double SILVER_STROKE = 1.0D, GOLDEN_STROKE = 3.6D;
	/** A stroke ends when its path is longer than this times the straight distance it has covered, plus a little slack. */
	public static final double WINDING = 1.35D, WINDING_SLACK = 0.12D;
	/** Most the Range, Radius and Duration modifiers (and Solar and Lunar, counted in the same units) may add. */
	public static final double MAX_LEVELS = 4.0D;

	public static int strokes(boolean golden){
		return golden ? GOLDEN_STROKES : SILVER_STROKES;
	}

	/** How far the cut reaches: each Range modifier adds half again. */
	public static double far(boolean golden, double rangeModifiers){
		return Math.min(MAX_FAR, (golden ? GOLDEN_FAR : SILVER_FAR) * (1.0D + 0.5D * levels(rangeModifiers)));
	}

	/** A number of modifiers, or what Solar and Lunar are worth in them, kept to what the spell can take. */
	public static double levels(double count){
		return Double.isNaN(count) ? 0.0D : Math.max(0.0D, Math.min(MAX_LEVELS, count));
	}

	/** How thick a slab round an aimed point the cut takes; the Radius modifier makes it thicker. */
	public static double slab(boolean golden, double radiusModifiers){
		return (golden ? 8.0D : 3.0D) + (golden ? 4.0D : 1.5D) * levels(radiusModifiers);
	}

	public static double seconds(boolean golden, double durationModifiers){
		return Math.min(MAX_SECONDS, (golden ? GOLDEN_SECONDS : SILVER_SECONDS) + SECONDS_PER_DURATION * Math.max(0.0D, Double.isNaN(durationModifiers) ? 0.0D : durationModifiers));
	}

	public static int blocks(boolean golden, double radiusModifiers){
		return (golden ? GOLDEN_BLOCKS : SILVER_BLOCKS) + (int)Math.round((golden ? 240 : 12) * levels(radiusModifiers));
	}

	public static int depth(boolean golden, double radiusModifiers){
		return (golden ? GOLDEN_DEPTH : SILVER_DEPTH) + (int)Math.round(levels(radiusModifiers));
	}

	public static double maxStroke(boolean golden){
		return golden ? GOLDEN_STROKE : SILVER_STROKE;
	}

	/**
	 * How many of a stroke's first points may stay: it ends where it grows longer than the spell allows, or where it
	 * winds back on itself (a scribble) instead of going somewhere. A cut that wanders is cut short, so holding the
	 * button and scrawling cannot cover the screen.
	 */
	public static int allowed(double[] us, double[] vs, int count, double aspect, boolean golden){
		if (count <= 1) return count;
		double[] first = screen(aspect, us[0], vs[0]);
		double path = 0, limit = maxStroke(golden);
		double[] previous = first;
		for (int i = 1; i < count; i++){
			double[] at = screen(aspect, us[i], vs[i]);
			path += Math.hypot(at[0] - previous[0], at[1] - previous[1]);
			double chord = Math.hypot(at[0] - first[0], at[1] - first[1]);
			if (path > limit || path > WINDING * chord + WINDING_SLACK) return i;
			previous = at;
		}
		return count;
	}

	public static double hardness(boolean golden){
		return golden ? GOLDEN_HARDNESS : SILVER_HARDNESS;
	}

	/** The distances of the cut: from nowhere (a cast on oneself) the whole way, else a slab round the aimed point. */
	public static double[] window(double center, double slab, double far){
		if (center < 0) return new double[]{NEAR, far};
		double near = Math.max(NEAR, center - slab), end = Math.min(far + slab, center + slab);
		if (end <= near) end = near + 1.0D;
		return new double[]{near, end};
	}

	// ------------------------------------------------------------------ the camera

	/** Where a player looking with this yaw and pitch (degrees) faces. */
	public static double[] forward(float yaw, float pitch){
		double y = Math.toRadians(yaw), p = Math.toRadians(pitch), cp = Math.cos(p);
		return new double[]{-Math.sin(y) * cp, -Math.sin(p), Math.cos(y) * cp};
	}

	/** Their right hand. */
	public static double[] right(float yaw){
		double y = Math.toRadians(yaw);
		return new double[]{-Math.cos(y), 0, -Math.sin(y)};
	}

	/** Above their head: the right hand crossed with where they face. */
	public static double[] up(double[] right, double[] forward){
		return new double[]{right[1] * forward[2] - right[2] * forward[1], right[2] * forward[0] - right[0] * forward[2], right[0] * forward[1] - right[1] * forward[0]};
	}

	/**
	 * From the eyes of the caster to the camera they draw through, which looks the same way: behind them and higher on
	 * their own screen, so that they stand small in the lower part of it.
	 */
	public static double[] camera(float yaw, float pitch, double back, double lift){
		double[] forward = forward(yaw, pitch), up = up(right(yaw), forward);
		return new double[]{up[0] * lift - forward[0] * back, up[1] * lift - forward[1] * back, up[2] * lift - forward[2] * back};
	}

	/** A distance that arrived over the network, kept to what the camera may really be. */
	public static double within(double value, double most){
		return Double.isNaN(value) ? 0.0D : Math.max(0.0D, Math.min(most, value));
	}

	/**
	 * The distances along one ray of a camera that stands back behind the caster. They are planes in front of the
	 * caster there, so that nothing beside or behind them is cut; a camera in their eyes measures along the ray.
	 */
	public static double along(double ahead, double back, double[] ray, double[] forward){
		if (back <= 0) return ahead;
		return ahead / Math.max(0.4D, ray[0] * forward[0] + ray[1] * forward[1] + ray[2] * forward[2]);
	}

	public static double tanHalf(double fovDegrees){
		return Math.tan(Math.toRadians(Math.max(20.0D, Math.min(120.0D, fovDegrees))) / 2.0D);
	}

	/** The ray (unit) through the screen point (u, v), 0..1 with v growing downward, of a camera. */
	public static double[] ray(double[] forward, double[] right, double[] up, double tanHalf, double aspect, double u, double v){
		double sx = (2.0D * u - 1.0D) * aspect * tanHalf, sy = (1.0D - 2.0D * v) * tanHalf;
		double x = forward[0] + right[0] * sx + up[0] * sy, y = forward[1] + right[1] * sx + up[1] * sy, z = forward[2] + right[2] * sx + up[2] * sy;
		double length = Math.sqrt(x * x + y * y + z * z);
		return new double[]{x / length, y / length, z / length};
	}

	/**
	 * Where something is on the screen: the point in the camera's own axes (right, up, forward) and its distance
	 * ahead. Returns the screen position and the apparent radius of a ball of the given radius there, all in units
	 * where the screen is 2 tall and 2 * aspect wide; null when it is behind the camera.
	 */
	public static double[] project(double[] forward, double[] right, double[] up, double tanHalf, double dx, double dy, double dz, double radius){
		double ahead = dx * forward[0] + dy * forward[1] + dz * forward[2];
		if (ahead < 0.1D) return null;
		double x = dx * right[0] + dy * right[1] + dz * right[2], y = dx * up[0] + dy * up[1] + dz * up[2];
		double scale = ahead * tanHalf;
		return new double[]{x / scale, y / scale, radius / scale, ahead};
	}

	/** The screen position, in the units of {@link #project}, of the point (u, v). */
	public static double[] screen(double aspect, double u, double v){
		return new double[]{(2.0D * u - 1.0D) * aspect, 1.0D - 2.0D * v};
	}

	/** Nearest distance from a screen position to a stroke (a line of points, or one point). */
	public static double distance(double[] us, double[] vs, int count, double aspect, double x, double y){
		if (count <= 0) return Double.MAX_VALUE;
		double best = Double.MAX_VALUE;
		for (int i = 0; i < count; i++){
			double[] a = screen(aspect, us[i], vs[i]);
			double[] b = i + 1 < count ? screen(aspect, us[i + 1], vs[i + 1]) : a;
			best = Math.min(best, segment(a[0], a[1], b[0], b[1], x, y));
		}
		return best;
	}

	private static double segment(double ax, double ay, double bx, double by, double x, double y){
		double dx = bx - ax, dy = by - ay, length = dx * dx + dy * dy;
		double t = length < 1.0E-9D ? 0 : Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / length));
		double px = ax + dx * t - x, py = ay + dy * t - y;
		return Math.sqrt(px * px + py * py);
	}

	/** Whether the stroke passes over something seen at this screen place, as big as its apparent radius. */
	public static boolean crosses(double[] us, double[] vs, int count, double aspect, double[] seen, double near, double far){
		if (seen == null || seen[3] < near || seen[3] > far) return false;
		return distance(us, vs, count, aspect, seen[0], seen[1]) <= seen[2] + 0.035D;
	}

	/** Length of a stroke in screen units. */
	public static double length(double[] us, double[] vs, int count, double aspect){
		double sum = 0;
		for (int i = 0; i + 1 < count; i++){
			double[] a = screen(aspect, us[i], vs[i]), b = screen(aspect, us[i + 1], vs[i + 1]);
			sum += Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]));
		}
		return sum;
	}

	/**
	 * Mana for a drawn line, beyond what the spell costs: long lines cost more. The Golden slash takes goldenFull for
	 * the longest line it can draw and half of that for the shortest.
	 */
	public static float mana(double totalLength, boolean golden, double goldenFull){
		if (golden) return (float)(goldenFull * (0.5D + 0.5D * Math.max(0.0D, Math.min(1.0D, totalLength / GOLDEN_STROKE))));
		return (float)(6.0D + 14.0D * Math.min(3.0D, totalLength));
	}

	/** What one stroke does to a creature. The Golden slash takes a share of its health, but a player only so much. */
	public static float damage(boolean golden, float bonus, double maxHealth, boolean player){
		float extra = Math.max(0, bonus);
		if (!golden) return 6.0F + extra;
		double share = (Math.max(GOLDEN_DAMAGE, GOLDEN_SHARE * maxHealth) * (1.0D + 0.04D * extra)) + extra;
		if (player) share = Math.min(share, 0.6D * maxHealth);
		return (float)share;
	}

	/** Ticks between the line appearing and the world falling apart: the pause that makes the cut land. */
	public static final int SILVER_DELAY = 8, GOLDEN_DELAY = 16;
	/** Most blocks of one cut that are shown split in two (the others just break). */
	public static final int MAX_PIECES = 40, GOLDEN_PIECES = 120;

	public static int pieces(boolean golden){
		return golden ? GOLDEN_PIECES : MAX_PIECES;
	}
	/** Ticks a creature that was cut but lived goes on bleeding, and how often it bleeds. */
	public static final int SILVER_BLEED = 60, GOLDEN_BLEED = 120, BLEED_EVERY = 10;

	public static int delay(boolean golden){
		return golden ? GOLDEN_DELAY : SILVER_DELAY;
	}

	public static int bleedTicks(boolean golden){
		return golden ? GOLDEN_BLEED : SILVER_BLEED;
	}

	/** One bleeding tick: it ignores armour and is small, the cut itself is what hurts. */
	public static float bleedDamage(boolean golden, float bonus, double maxHealth){
		float extra = Math.max(0, bonus) * 0.1F;
		return golden ? (float)Math.max(2.0D, 0.01D * maxHealth) + extra : 1.0F + extra;
	}

	/** The direction (unit, in screen units: x right, y up) of the stroke nearest to a screen place. */
	public static double[] tangent(double[] us, double[] vs, int count, double aspect, double x, double y){
		double best = Double.MAX_VALUE;
		double[] out = {1.0D, 0.0D};
		for (int i = 0; i + 1 < count; i++){
			double[] a = screen(aspect, us[i], vs[i]), b = screen(aspect, us[i + 1], vs[i + 1]);
			double d = segment(a[0], a[1], b[0], b[1], x, y);
			double dx = b[0] - a[0], dy = b[1] - a[1], length = Math.sqrt(dx * dx + dy * dy);
			if (d < best && length > 1.0E-9D){
				best = d;
				out = new double[]{dx / length, dy / length};
			}
		}
		return out;
	}

	/** A direction on the screen (x right, y up) as a direction in the world, for a camera. */
	public static double[] worldDirection(double[] right, double[] up, double x, double y){
		double dx = right[0] * x + up[0] * y, dy = right[1] * x + up[1] * y, dz = right[2] * x + up[2] * y;
		double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
		return length < 1.0E-9D ? new double[]{right[0], right[1], right[2]} : new double[]{dx / length, dy / length, dz / length};
	}

	/** The normal of the plane that holds a view ray and the direction of the stroke: the plane the cut lies in. */
	public static double[] planeNormal(double[] ray, double[] direction){
		double x = ray[1] * direction[2] - ray[2] * direction[1], y = ray[2] * direction[0] - ray[0] * direction[2], z = ray[0] * direction[1] - ray[1] * direction[0];
		double length = Math.sqrt(x * x + y * y + z * z);
		return length < 1.0E-9D ? new double[]{0, 1, 0} : new double[]{x / length, y / length, z / length};
	}

	/** Clamps a coordinate that arrived over the network. */
	public static double unit(double value){
		return Double.isNaN(value) ? 0.5D : Math.max(0.0D, Math.min(1.0D, value));
	}
}

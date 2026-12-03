package am2.spell.portal;

/** Numbers and geometry of the Recall portal. No Minecraft classes, so they are unit tested. */
public final class PortalRules {
	public static final double WIDTH = 2.0D, HEIGHT = 3.0D;
	/** Walking through counts only in the middle of the oval: half width, and heights of the body's middle. */
	public static final double PASS_HALF_WIDTH = 0.6D, PASS_MIN_MIDDLE = 0.2D, PASS_MAX_MIDDLE = 2.4D;
	/** A player is about 1.8 tall: the crossing is judged this far above the feet. */
	public static final double BODY_MIDDLE = 0.9D;
	/** Longer moves in one tick are teleports, not walking through. */
	public static final double MAX_STEP = 4.0D;
	public static final int OPEN_TICKS = 20, CLOSE_TICKS = 20, BASE_TICKS = 200, DURATION_TICKS = 100, MAX_TICKS = 600;
	/** Items and arrows travel low: their middle may be this close to the base, or a little under it. */
	public static final double CARGO_MIN_MIDDLE = -0.1D;
	/** Items, projectiles and mobs one portal carries in a single tick. */
	public static final int CARGO_PER_TICK = 20;
	/** After a trip the traveller ignores portals for this long. */
	public static final int COOLDOWN_TICKS = 60;

	/** Config Portal_Others: how players other than the owner go through. */
	public enum Others {
		SNEAK, FREE, TEAM, NONE;

		public static Others parse(String value){
			if (value != null)
				for (Others rule : values())
					if (rule.name().equalsIgnoreCase(value.trim())) return rule;
			return SNEAK;
		}
	}

	public enum Passage { ALLOWED, MUST_SNEAK, DENIED }

	/**
	 * Sizes: 0 is the small portal (cast while sneaking), {@link #BASE_SIZE} the normal one, and each Radius
	 * adds one up to {@link #MAX_SIZE}. The sizes between are used when there is not enough room.
	 */
	public static final int BASE_SIZE = 3, MAX_SIZE = 6;
	/** Width and height above the ground of each size. */
	private static final double[] WIDTHS = {WIDTH, 4.0D, 7.0D, 10.0D, 13.0D, 17.0D, 22.0D},
			HEIGHTS = {HEIGHT, 5.0D, 8.0D, 12.0D, 16.0D, 20.0D, 26.0D};
	/** Base mana of a portal stage, whatever its shape; modifiers multiply it. */
	public static final int BASE_MANA = 1000;
	/** Share of a big portal's height that is sunk into the ground, which makes its entrance wide. */
	private static final double SINK = 0.15D;
	/** A big portal takes whoever crosses this share of its oval. */
	private static final double PASS_SHARE = 0.95D;

	private PortalRules(){}

	/** A size within the table. */
	public static int size(int size){
		return Math.max(0, Math.min(size, MAX_SIZE));
	}

	/** The size a cast asks for. */
	public static int wanted(int radiusModifiers, boolean sneaking){
		return sneaking ? 0 : size(BASE_SIZE + Math.max(0, Math.min(radiusModifiers, MAX_SIZE - BASE_SIZE)));
	}

	/**
	 * Mana of a portal stage: Recall and Rift together cost {@link #BASE_MANA}, other components add their own
	 * cost, and the modifiers multiply the whole as they multiplied the components.
	 *
	 * @param parts    summed cost of the stage's components
	 * @param own      the share of Recall and Rift in it
	 * @param modified {@code parts} after the modifiers
	 */
	public static float manaCost(float parts, float own, float modified){
		float factor = parts > 0 ? modified / parts : 1.0F;
		return (Math.max(0.0F, parts - own) + BASE_MANA) * factor;
	}

	public static double width(int size){
		return WIDTHS[size(size)];
	}

	/** Height above the ground. */
	public static double height(int size){
		return HEIGHTS[size(size)];
	}

	private static double sink(int size){
		return size(size) == 0 ? 0.0D : SINK * height(size);
	}

	/** Half the height of the whole oval, including the part under the ground. */
	public static double halfHeight(int size){
		return (height(size) + sink(size)) / 2.0D;
	}

	/** Height of the middle of the oval above the base. */
	public static double middle(int size){
		return (height(size) - sink(size)) / 2.0D;
	}

	/** Bigger portals take longer to open. */
	public static int openTicks(int size){
		return OPEN_TICKS + 5 * size(size);
	}

	/** Players farther than this from the base cannot be about to cross. */
	public static double watchDistance(int size){
		return Math.max(8.0D, width(size) / 2.0D + height(size) + 4.0D);
	}

	/** Ticks the portal stays open after the opening animation. */
	public static int openTime(int durationModifiers){
		return Math.min(BASE_TICKS + DURATION_TICKS * Math.max(0, Math.min(durationModifiers, 100)), MAX_TICKS);
	}

	public static int lifetime(int durationModifiers, int size){
		return openTicks(size) + openTime(durationModifiers);
	}

	/** {forward, sideways} of a horizontal offset, for a portal facing {@code yaw} (Minecraft degrees). */
	public static double[] local(double dx, double dz, float yaw){
		double angle = Math.toRadians(yaw), sin = Math.sin(angle), cos = Math.cos(angle);
		return new double[]{dz * cos - dx * sin, dx * cos + dz * sin};
	}

	/** The opposite of {@link #local}: {dx, dz} of a point given as forward and sideways. */
	public static double[] offset(double forward, double side, float yaw){
		double angle = Math.toRadians(yaw), sin = Math.sin(angle), cos = Math.cos(angle);
		return new double[]{side * cos - forward * sin, forward * cos + side * sin};
	}

	/**
	 * Whether a move went through the passable part of the oval, from either side.
	 *
	 * @param from {forward, sideways, feet height above the portal base} on the last tick
	 * @param to   the same, now
	 */
	public static boolean crossed(double[] from, double[] to, int size){
		return crossed(from, to, size, PASS_MIN_MIDDLE);
	}

	/** {@link #crossed(double[], double[], int)} for a body whose middle may be as low as {@code minMiddle}. */
	public static boolean crossed(double[] from, double[] to, int size, double minMiddle){
		if (!(from[0] < 0 && to[0] >= 0 || from[0] > 0 && to[0] <= 0)) return false;
		double a = to[0] - from[0], b = to[1] - from[1], c = to[2] - from[2];
		if (a * a + b * b + c * c > MAX_STEP * MAX_STEP) return false;
		double t = from[0] / (from[0] - to[0]);
		double side = from[1] + b * t;
		double middle = from[2] + c * t + BODY_MIDDLE;
		if (size(size) == 0) return Math.abs(side) <= PASS_HALF_WIDTH && middle >= minMiddle && middle <= PASS_MAX_MIDDLE;
		if (middle < minMiddle || middle > height(size)) return false;
		double x = side / (PASS_SHARE * width(size) / 2.0D), y = (middle - middle(size)) / (PASS_SHARE * halfHeight(size));
		return x * x + y * y <= 1.0D;
	}

	/** Identifies a destination without telling others where it is. */
	public static int placeKey(int dimension, double x, double y, double z){
		long bits = 31L * (31L * (31L * dimension + Double.doubleToLongBits(x)) + Double.doubleToLongBits(y)) + Double.doubleToLongBits(z);
		return (int)(bits ^ bits >>> 32);
	}

	/**
	 * Whether a picture taken for one mark still shows another: the same dimension and about the same spot.
	 * The client may note the mark at eye height, so the height allows more.
	 */
	public static boolean samePlace(int dimension, double x, double y, double z, int otherDimension, double ox, double oy, double oz){
		return dimension == otherDimension && Math.abs(x - ox) <= 2.0D && Math.abs(y - oy) <= 3.0D && Math.abs(z - oz) <= 2.0D;
	}

	/** Above 1 the window shows a little more of the picture than a real opening would. */
	public static final double WINDOW_ZOOM = 1.25D;
	/** The eye is treated as at least this far from the plane, so that grazing views stay bounded. */
	private static final double MIN_EYE_DISTANCE = 0.4D;

	/**
	 * Picture coordinates {u, v} of a point of the oval, as seen from the eye: the picture lies infinitely
	 * far behind the portal, so it shifts as the viewer moves, like the view through a window. Coordinates
	 * are those of the portal: sideways, up and forward from its middle. Towards the edges of the picture the view bends
	 * like through a lens, so that it never runs outside it.
	 */
	public static double[] window(double eyeSide, double eyeUp, double eyeForward, double side, double up, double tanX, double tanY){
		double depth = -eyeForward;
		if (Math.abs(depth) < MIN_EYE_DISTANCE) depth = depth < 0 ? -MIN_EYE_DISTANCE : MIN_EYE_DISTANCE;
		// seen from behind, depth is negative and the picture is not mirrored
		double u = 0.5D - WINDOW_ZOOM * ((side - eyeSide) / depth) / (2.0D * tanX);
		double v = 0.5D - WINDOW_ZOOM * ((up - eyeUp) / Math.abs(depth)) / (2.0D * tanY);
		return new double[]{0.5D + within(u - 0.5D), 0.5D + within(v - 0.5D)};
	}

	/** Keeps an offset from the middle of the picture inside it, bending only beyond 70% of the way out. */
	private static double within(double offset){
		double share = Math.abs(offset) / 0.5D;
		if (share <= 0.7D) return offset;
		return Math.signum(offset) * 0.5D * (0.7D + 0.3D * Math.tanh((share - 0.7D) / 0.3D));
	}

	/** Fastest speed, blocks per tick, carried through a portal in each direction. */
	public static final double MAX_CARRIED_SPEED = 3.0D;

	/**
	 * Degrees to turn whatever goes through, so that going straight in leads out looking the way the mark
	 * was made. Zero for a mark without a view.
	 *
	 * @param facing    the portal's yaw
	 * @param fromFront went in along that yaw (from the side the portal's back faces), else against it
	 */
	public static float turn(float facing, boolean fromFront, boolean hasView, float viewYaw){
		if (!hasView) return 0.0F;
		float turn = (viewYaw - facing - (fromFront ? 0.0F : 180.0F)) % 360.0F;
		if (turn >= 180.0F) turn -= 360.0F;
		if (turn < -180.0F) turn += 360.0F;
		return turn;
	}

	/** {x, z} turned by that many degrees, in Minecraft's sense of yaw. */
	public static double[] rotate(double x, double z, float degrees){
		double angle = Math.toRadians(degrees), sin = Math.sin(angle), cos = Math.cos(angle);
		return new double[]{x * cos - z * sin, x * sin + z * cos};
	}

	/** Looking level into the portal shows the marked view, so its pitch adds to the traveller's. */
	public static float arrivalPitch(float own, boolean hasView, float viewPitch){
		return hasView ? Math.max(-90.0F, Math.min(90.0F, own + viewPitch)) : own;
	}

	/**
	 * The velocity, blocks per tick, that goes on at the other side.
	 *
	 * @param from  {forward, sideways, height} some ticks ago, in the portal's coordinates
	 * @param to    the same, now
	 * @param ticks between the two
	 */
	public static double[] carriedSpeed(double[] from, double[] to, double ticks, float facing, float turn){
		if (ticks <= 0) return new double[]{0, 0, 0};
		double[] flat = offset((to[0] - from[0]) / ticks, (to[1] - from[1]) / ticks, facing);
		double[] turned = rotate(flat[0], flat[1], turn);
		double length = Math.sqrt(turned[0] * turned[0] + turned[1] * turned[1]);
		double scale = length > MAX_CARRIED_SPEED ? MAX_CARRIED_SPEED / length : 1.0D;
		double up = Math.max(-MAX_CARRIED_SPEED, Math.min(MAX_CARRIED_SPEED, (to[2] - from[2]) / ticks));
		return new double[]{turned[0] * scale, up, turned[1] * scale};
	}

	/** Height above the mark at which a projectile leaves, from the height at which it went in. */
	public static double projectileHeight(double entered){
		return Math.max(1.2D, Math.min(2.0D, entered));
	}

	/** How much of the portal shows, 0 to 1: it grows while opening and shrinks while closing. */
	public static float shown(float age, int lifetime, int size){
		float shown = Math.min(age / openTicks(size), (lifetime - age) / CLOSE_TICKS);
		return shown < 0 ? 0 : shown > 1 ? 1 : shown;
	}

	public static Passage passage(Others rule, boolean owner, boolean sneaking, boolean sameTeam){
		if (owner || rule == Others.FREE) return Passage.ALLOWED;
		if (rule == Others.TEAM) return sameTeam ? Passage.ALLOWED : Passage.DENIED;
		if (rule == Others.NONE) return Passage.DENIED;
		return sneaking ? Passage.ALLOWED : Passage.MUST_SNEAK;
	}
}

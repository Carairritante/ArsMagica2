package am2.client.arsenal;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * The gates and the rain of the Arsenal of Kings, worked out from a seed and the time alone, as in the approved
 * preview: nothing here is an entity. Every client that got the same seed and swords lays out the same gates and
 * the same volleys. Units are blocks and seconds, in the caster's frame: x to the side, y up, z the way he faces,
 * the origin where he stood when the channel began. Nothing here touches the game, so it can be tested alone.
 */
public final class ArsenalScene {
	/** The gates open from the middle of the wall to its edges while the button is held. */
	public static final double OPEN_FROM = 0.9D, OPEN_TO = 7.35D;
	/** The channel is complete; a flash runs along the wall; the volleys. */
	public static final double FIRE_AT = 8.0D, WAVE_AT = 8.02D, SHOOT_FROM = 8.35D, SHOOT_TO = 12.95D;
	/** The gates close, and when everything is over. */
	public static final double CLOSE_FROM = 13.1D, END = 19.4D;
	/** The giant sword begins to fall, and lands. The last sword of every gate rises to the storm over the aimed point. */
	public static final double GIANT_FROM = 13.95D, IMPACT = 15.6D, RISE_TIME = 0.95D;
	/** Height the giant starts from, above the ground it falls on. */
	public static final double GIANT_START = 138.0D;
	/** Blocks around the aimed point that the Infinity Sword reaches by default (the server tells the real one). */
	public static final double INFINITY_RADIUS = 60.0D;
	/** Blocks per second of a sword in flight, and the length of one. */
	public static final double SPEED = 105.0D, LENGTH = 6.6D;
	/** How much of a sword shows while it waits in its gate. */
	public static final double EMERGE = 0.86D;
	/** The gates stand in arcs around this height, like the rays of a crown, and spread this wide and this high. */
	public static final double FLY_HEIGHT = 22.0D, HALF_WIDTH = 78.0D, LOW = 7.0D, HIGH = 65.0D;
	/** The innermost arc leaves this much room, up and down, for the king and the seal behind him. */
	private static final double INNER = 10.0D;
	/** The field the swords fall in: sideways and ahead. */
	public static final double FIELD_SIDE = 93.0D, FIELD_NEAR = 14.0D, FIELD_FAR = 157.0D;
	/** The field of a show that does not say its own (the one of Orathion). */
	public static final double OLD_SIDE = 66.0D, OLD_FAR = 116.0D;
	/** How long a sword left in the ground stays, and how much of the end of that it spends coming apart into dust. */
	public static final double STUCK = 4.8D, DUST = 1.1D;
	/** The swords in the ground go off in a wave this fast (blocks a second), from this moment when there is no giant to set them off. */
	public static final double BURST_SPEED = 90.0D, QUICK_BURST = 13.85D;
	/** The Infinity Sword leaves its rift slowly: between these two moments the show's clock takes this many seconds more. */
	public static final double SLOW_FROM = 13.1D, SLOW_TO = 14.2D, LATE = 2.6D;

	/** Gates, decoration gates and volleys per gate, for quality 0, 1 and 2. */
	private static final int[] GATES = {160, 300, 440}, FAKES = {0, 120, 300}, SHOTS = {1, 2, 3};

	/** What the scene needs to know of the world, in its own frame. */
	public interface Terrain {
		/** Height of the ground at that place, relative to where the caster stood. */
		double ground(double x, double z);

		/** Creatures a volley may aim at. */
		int creatures();

		double creatureX(int i);

		double creatureY(int i);

		double creatureZ(int i);
	}

	public static final class Gate {
		public final double x, y, z, radius, spin, opens, far, closeDelay, riseAngle, riseRadius;
		/** Which kind of sword it holds. */
		public final int sword;
		/** Where it faces, and where its waiting sword points (unit vectors). */
		public final double fx, fy, fz, wx, wy, wz;
		public final List<Shot> shots = new ArrayList<Shot>();

		Gate(double x, double y, double z, double radius, double spin, double opens, double far, double closeDelay, int sword, double riseAngle,
				double riseRadius){
			this.riseAngle = riseAngle;
			this.riseRadius = riseRadius;
			this.x = x;
			this.y = y;
			this.z = z;
			this.radius = radius;
			this.spin = spin;
			this.opens = opens;
			this.far = far;
			this.closeDelay = closeDelay;
			this.sword = sword;
			// the higher ones lean over, like a vault
			double lean = Math.max(0.0D, y - FLY_HEIGHT) / 110.0D;
			double[] face = unit(-x / 160.0D, -0.18D - lean, 1.0D), wait = unit(-x / 160.0D, -0.30D - lean, 1.0D);
			fx = face[0];
			fy = face[1];
			fz = face[2];
			wx = wait[0];
			wy = wait[1];
			wz = wait[2];
		}
	}

	/** A gate that only decorates: far, faint, never fires. */
	public static final class Fake {
		public final double x, y, z, radius, spin, opens, strength, fx, fy, fz;

		Fake(double x, double y, double z, double radius, double spin, double opens, double strength){
			this.x = x;
			this.y = y;
			this.z = z;
			this.radius = radius;
			this.spin = spin;
			this.opens = opens;
			this.strength = strength;
			double[] face = unit(-x / 160.0D, -0.18D, 1.0D);
			fx = face[0];
			fy = face[1];
			fz = face[2];
		}
	}

	public static final class Shot {
		public final Gate gate;
		/** When it leaves the gate. */
		public final double t;
		final boolean wantsCreature;
		/** A place of the field to fall on when there is no creature to aim at. */
		final double gx, gz, pick, jx, jy, jz;
		public boolean resolved, ground;
		/** Where it lands, which way it goes (unit), how far, and when it arrives. */
		public double tx, ty, tz, dx, dy, dz, dist, arrive;

		Shot(Gate gate, double t, boolean wantsCreature, double gx, double gz, double pick, double jx, double jy, double jz){
			this.gate = gate;
			this.t = t;
			this.wantsCreature = wantsCreature;
			this.gx = gx;
			this.gz = gz;
			this.pick = pick;
			this.jx = jx;
			this.jy = jy;
			this.jz = jz;
		}

		/** Settles where it goes, when it leaves: at a creature if one is there, else at the ground. */
		public void resolve(Terrain terrain){
			resolve(terrain, false);
		}

		/** The same, with every sword going for a creature when the Arsenal is turned on one. */
		public void resolve(Terrain terrain, boolean allAtCreatures){
			if (resolved) return;
			resolved = true;
			int creatures = terrain.creatures();
			if ((wantsCreature || allAtCreatures) && creatures > 0){
				int i = Math.min(creatures - 1, (int)(pick * creatures));
				tx = terrain.creatureX(i) + jx * 0.5D;
				ty = terrain.creatureY(i) + jy * 0.4D;
				tz = terrain.creatureZ(i) + jz * 0.5D;
				ground = false;
			}else{
				tx = gx;
				tz = gz;
				ty = terrain.ground(gx, gz);
				ground = true;
			}
			double ax = tx - gate.x, ay = ty - gate.y, az = tz - gate.z;
			dist = Math.max(1.0D, Math.sqrt(ax * ax + ay * ay + az * az));
			dx = ax / dist;
			dy = ay / dist;
			dz = az / dist;
			arrive = t + dist / SPEED;
		}
	}

	public final List<Gate> gates = new ArrayList<Gate>();
	public final List<Fake> fakes = new ArrayList<Fake>();
	/** The clouds of the storm over the aimed point: angle, radius, height, size, speed. */
	public final List<double[]> clouds = new ArrayList<double[]>();
	public final int swordTypes;
	/** Seconds after the first volley that every volley has landed and every sword in the ground is gone. */
	public final double over = END;
	public final long seed;
	/** Only the gates that opened before this moment took part: a quick rain lets go before the rest. */
	public volatile double limit = Double.MAX_VALUE;

	public ArsenalScene(long seed, int swordTypes, int quality){
		this(seed, swordTypes, quality, FIELD_FAR, FIELD_SIDE);
	}

	public ArsenalScene(long seed, int swordTypes, int quality, double fieldFar, double fieldSide){
		this.swordTypes = Math.max(0, swordTypes);
		this.seed = seed;
		int level = Math.max(0, Math.min(2, quality));
		int count = GATES[level], perGate = SHOTS[level];
		Random random = new Random(seed);

		List<double[]> cells = arcs(random, count);
		Collections.sort(cells, new Comparator<double[]>(){
			@Override
			public int compare(double[] a, double[] b){
				return Double.compare(Math.hypot(a[0], (a[1] - FLY_HEIGHT) * STRETCH), Math.hypot(b[0], (b[1] - FLY_HEIGHT) * STRETCH));
			}
		});
		cells = new ArrayList<double[]>(cells.subList(0, count));
		double farthest = 1.0D;
		for (double[] cell : cells) farthest = Math.max(farthest, Math.hypot(cell[0], (cell[1] - FLY_HEIGHT) * STRETCH));

		// every kind of sword shows at least once, the rest are drawn at random
		List<Integer> every = new ArrayList<Integer>();
		for (int i = 0; i < this.swordTypes; i++) every.add(i);
		Collections.shuffle(every, random);
		for (int k = 0; k < cells.size(); k++){
			double[] cell = cells.get(k);
			double x = cell[0], y = cell[1];
			double up = Math.max(0.0D, y - FLY_HEIGHT);
			double z = -13.0D + x * x / 430.0D + up * up / 190.0D + uniform(random, -0.8D, 0.8D);
			int sword = this.swordTypes == 0 ? -1 : k < every.size() ? every.get(k) : random.nextInt(this.swordTypes);
			double opens = OPEN_FROM + (OPEN_TO - OPEN_FROM) * Math.pow((k + 1) / (double)cells.size(), 0.62D) + uniform(random, 0, 0.08D);
			gates.add(new Gate(x, y, z, cell[2] + uniform(random, -0.15D, 0.15D), uniform(random, 0, Math.PI * 2), opens,
					Math.hypot(x, (y - FLY_HEIGHT) * STRETCH) / farthest, uniform(random, 0, 0.55D), sword, uniform(random, 0, Math.PI * 2), uniform(random, 4.0D, 22.0D)));
		}

		for (int i = 0; i < 70; i++)
			clouds.add(new double[]{uniform(random, 0, Math.PI * 2), uniform(random, 14.0D, 74.0D), uniform(random, -9.0D, 12.0D), uniform(random, 15.0D, 30.0D),
					uniform(random, -1.0D, 1.0D)});

		if (FAKES[level] > 0){
			List<double[]> far = grid(random, 1100, HALF_WIDTH * 1.9D, LOW, HIGH * 1.7D);
			List<double[]> outside = new ArrayList<double[]>();
			for (double[] cell : far)
				if (Math.abs(cell[0]) > HALF_WIDTH + 1 || cell[1] > HIGH + 2) outside.add(cell);
			Collections.shuffle(outside, random);
			for (double[] cell : outside){
				double edge = Math.max(Math.max((Math.abs(cell[0]) - HALF_WIDTH) / (HALF_WIDTH * 0.9D), (cell[1] - HIGH) / (HIGH * 0.7D)), 0.0D);
				if (random.nextDouble() < edge * 0.85D) continue;
				double z = -13.0D + cell[0] * cell[0] / 430.0D + uniform(random, -4.0D, 1.0D);
				double d = Math.hypot(cell[0], cell[1] - FLY_HEIGHT) / (HALF_WIDTH * 1.9D);
				fakes.add(new Fake(cell[0], cell[1], z, uniform(random, 1.8D, 2.8D), uniform(random, 0, Math.PI * 2),
						OPEN_FROM + 2.6D + (OPEN_FROM + 1.0D + d * 2.4D - OPEN_FROM - 1.0D) * 1.5D, Math.max(0.15D, 1.0D - edge)));
				if (fakes.size() >= FAKES[level]) break;
			}
		}

		if (this.swordTypes > 0){
			int total = count * perGate;
			List<Integer> order = new ArrayList<Integer>();
			for (int round = 0; round < perGate; round++){
				List<Integer> turn = new ArrayList<Integer>();
				for (int i = 0; i < count; i++) turn.add(i);
				Collections.shuffle(turn, random);
				order.addAll(turn);
			}
			for (int i = 0; i < total; i++){
				double t = i < 6 ? SHOOT_FROM + i * 0.07D
						: SHOOT_FROM + (SHOOT_TO - SHOOT_FROM) * Math.pow((i + random.nextDouble()) / total, 1 / 1.7D);
				Gate gate = gates.get(order.get(i));
				gate.shots.add(new Shot(gate, t, random.nextDouble() < 0.55D,
						uniform(random, -fieldSide, fieldSide), uniform(random, FIELD_NEAR, fieldFar), random.nextDouble(),
						uniform(random, -1, 1), uniform(random, -1, 1), uniform(random, -1, 1)));
			}
			for (Gate gate : gates){
				Collections.sort(gate.shots, new Comparator<Shot>(){
					@Override
					public int compare(Shot a, Shot b){
						return Double.compare(a.t, b.t);
					}
				});
			}
		}
	}

	/** How much wider than high the arcs are. */
	private static final double STRETCH = HALF_WIDTH / (HIGH - FLY_HEIGHT);

	/** At least {@code count} places on arcs around the king, the odd ones set between those of the arc before: x, y and size. */
	private static List<double[]> arcs(Random random, int count){
		double top = HIGH - FLY_HEIGHT, step = Math.sqrt(5200.0D / count);
		while (true){
			List<double[]> cells = new ArrayList<double[]>();
			int row = 0;
			for (double r = INNER; r <= top + 1.0E-6D; r += step, row++){
				// where the arc meets the lowest height
				double low = r <= FLY_HEIGHT - LOW ? Math.PI / 2 : Math.asin((FLY_HEIGHT - LOW) / r), from = -low, to = Math.PI + low;
				double length = 0;
				for (int i = 0; i < 64; i++) length += arc(r, from + (to - from) * (i + 0.5D) / 64) * (to - from) / 64;
				int n = Math.max(3, (int)(length / (step * 1.18D)));
				double each = length / n, walked = 0, next = each * (row % 2 == 0 ? 0.5D : 1.0D);
				for (int i = 0; i < 1024; i++){
					double a = from + (to - from) * (i + 0.5D) / 1024;
					walked += arc(r, a) * (to - from) / 1024;
					if (walked < next) continue;
					next += each;
					cells.add(new double[]{Math.cos(a) * r * STRETCH + uniform(random, -0.4D, 0.4D), FLY_HEIGHT + Math.sin(a) * r + uniform(random, -0.3D, 0.3D),
							row % 2 == 0 ? 2.5D : 1.95D});
				}
			}
			if (cells.size() >= count) return cells;
			step *= 0.985D;
		}
	}

	private static double arc(double r, double angle){
		return Math.hypot(Math.sin(angle) * r * STRETCH, Math.cos(angle) * r);
	}

	/** A staggered grid fitted to the rectangle, with at least {@code count} cells, each knocked a little off its place. */
	private static List<double[]> grid(Random random, int count, double half, double low, double high){
		double step = Math.sqrt(2 * half * (high - low) / (count * 0.866D));
		while (true){
			List<double[]> cells = new ArrayList<double[]>();
			for (int j = 0; low + j * step * 0.866D <= high; j++){
				double y = low + j * step * 0.866D;
				for (double x = -half + (j % 2) * step / 2; x <= half; x += step)
					cells.add(new double[]{x + uniform(random, -0.28D, 0.28D) * step, y + uniform(random, -0.24D, 0.24D) * step});
			}
			if (cells.size() >= count) return cells;
			step *= 0.98D;
		}
	}

	private static double uniform(Random random, double low, double high){
		return low + (high - low) * random.nextDouble();
	}

	/**
	 * Time on the show's timeline. The gates open for 8 seconds and then wait, ready, for as long as the caster holds
	 * the button; the volleys begin from the moment he lets go ({@code sinceFire}, negative while not yet).
	 */
	public static double sequence(double elapsed, double sinceFire){
		if (sinceFire < 0) return Math.min(elapsed, FIRE_AT - 0.001D);
		return FIRE_AT + sinceFire;
	}

	/** The show's clock with the Infinity Sword: the same, but slow while the sword leaves its rift. */
	public static double withInfinity(double t){
		if (t <= SLOW_FROM) return t;
		double part = SLOW_TO - SLOW_FROM, takes = part + LATE;
		if (t >= SLOW_FROM + takes) return t - LATE;
		double u = (t - SLOW_FROM) / takes, ends = 0.6D * takes, u2 = u * u, u3 = u2 * u;
		return SLOW_FROM + ends * (u3 - 2 * u2 + u) + part * (3 * u2 - 2 * u3) + ends * (u3 - u2);
	}

	public static double smooth(double x){
		x = Math.min(1.0D, Math.max(0.0D, x));
		return x * x * (3 - 2 * x);
	}

	public static double[] unit(double x, double y, double z){
		double n = Math.sqrt(x * x + y * y + z * z);
		return n < 1.0E-9D ? new double[]{0, 0, 1} : new double[]{x / n, y / n, z / n};
	}

	/** How open a gate is at that time (0 closed, 1 open): it opens in 0.35 s and, at the end, closes in 0.45 s. */
	public static double open(Gate gate, double t){
		return smooth((t - gate.opens) / 0.35D) * (1.0D - smooth((t - CLOSE_FROM - gate.closeDelay) / 0.45D));
	}

	/** How long a gate's last sword has been rising to the storm (seconds), or -1 if it is not yet. */
	public static double rise(Gate gate, double t){
		double since = t - (CLOSE_FROM + gate.closeDelay);
		return since > 0 ? since : -1.0D;
	}

	/** Height of the tip of the giant sword above the ground it falls on. */
	public static double giantTip(double t){
		double u = Math.min(1.0D, Math.max(0.0D, (t - GIANT_FROM) / (IMPACT - GIANT_FROM)));
		return GIANT_START * (1 - (0.50D * u + 0.50D * u * u * u)) - 9.0D * u * u * u * u;
	}

	/** How the tip of the Infinity Sword comes: out of its rift slowly, then down. {@code rift} is the height of the rift. */
	public static double infinityTip(double t, double rift){
		double out = smooth((t - SLOW_FROM - 0.15D) / (SLOW_TO - SLOW_FROM - 0.15D));
		double u = Math.min(1.0D, Math.max(0.0D, (t - SLOW_TO) / (IMPACT - SLOW_TO)));
		double from = rift + 4.0D - 40.0D * out;
		return from + (-9.0D - from) * (0.25D * u + 0.75D * u * u * u);
	}

	/** The flash that runs from the middle of the wall to its edges when the channel completes. */
	public static double wave(Gate gate, double t){
		double x = t - (WAVE_AT + gate.far * 0.35D);
		return Math.exp(-(x / 0.09D) * (x / 0.09D));
	}
}

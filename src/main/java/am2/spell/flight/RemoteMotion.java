package am2.spell.flight;

/**
 * Velocity of a player seen over the network, for the wing and body pose. Positions of other players
 * arrive every 2 ticks, late and bunched, and Minecraft eases towards each one: the per-tick step jumps
 * between 0 and twice the real speed, which made the pose tremble, fake brakes and barely bank in turns.
 * The average over the last WINDOW ticks keeps the real speed and heading with a lag of a few ticks.
 * A jump (teleport, respawn) starts over. Plain arithmetic, tested in RemoteMotionTest.
 */
final class RemoteMotion {
	static final int WINDOW = 8;
	/** Ticks of speed remembered to tell a hard stop from the jitter. */
	static final int STOP_LOOK = 8;
	/** A step longer than this (blocks in one tick) is a jump, not flight. */
	static final double JUMP = 2.5D;

	private final double[][] positions = new double[WINDOW + 1][];
	private int head = -1, count;
	private final double[] speeds = new double[STOP_LOOK];
	private int speedHead = -1, speedCount;

	/** Records where the player is this tick. */
	void add(double x, double y, double z){
		if (count > 0){
			double[] last = positions[head];
			double dx = x - last[0], dy = y - last[1], dz = z - last[2];
			if (dx * dx + dy * dy + dz * dz > JUMP * JUMP) count = speedCount = 0; // a jump is not a stop either
		}
		head = (head + 1) % positions.length;
		positions[head] = new double[]{x, y, z};
		if (count < positions.length) count++;
	}

	/**
	 * Records the horizontal speed (blocks per second) and tells whether it just fell under half of its
	 * recent top: a hard stop. The jitter of the network never halves the averaged speed.
	 */
	boolean hardStop(double speed){
		if (count < positions.length) return false; // just after a jump the average is still settling
		double top = speed;
		for (int i = 0; i < speedCount; i++) top = Math.max(top, speeds[i]);
		speedHead = (speedHead + 1) % speeds.length;
		speeds[speedHead] = speed;
		if (speedCount < speeds.length) speedCount++;
		return top > 10.0D && speed < 0.5D * top;
	}

	/** Average velocity in blocks per tick over the recorded ticks ({0,0,0} until two are known). */
	double[] velocity(){
		if (count < 2) return new double[3];
		double[] now = positions[head], old = positions[((head - (count - 1)) % positions.length + positions.length) % positions.length];
		int ticks = count - 1;
		return new double[]{(now[0] - old[0]) / ticks, (now[1] - old[1]) / ticks, (now[2] - old[2]) / ticks};
	}
}

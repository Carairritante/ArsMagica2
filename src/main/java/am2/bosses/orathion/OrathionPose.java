package am2.bosses.orathion;

/** Poses the entity can hold. The change from one to another is smooth, and is made on each client. */
public enum OrathionPose {
	IDLE, REACH, CAST, POINT, FIST, PULL_PLANET, STRAIN, EXHAUSTED, DYING;

	/** The frame of this pose, as weights in the order that read() gives. */
	float[] weights() {
		switch (this) {
			//                          reach pull  drain slump death cast  point fist
			case REACH: return new float[]{1f, 0f, 0f, 0f, 0f, 0f, 0f, 0f};
			case CAST: return new float[]{0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f};
			case POINT: return new float[]{0f, 0f, 0f, 0f, 0f, 0f, 1f, 0f};
			case FIST: return new float[]{0f, 0f, 0f, 0f, 0f, 0f, 0f, 1f};
			case PULL_PLANET: return new float[]{0f, 1f, .15f, 0f, 0f, 0f, 0f, 0f};
			case STRAIN: return new float[]{0f, 1f, .75f, .22f, 0f, 0f, 0f, 0f};
			case EXHAUSTED: return new float[]{0f, 0f, .85f, 1f, 0f, 0f, 0f, 0f};
			case DYING: return new float[]{0f, 0f, 1f, .35f, 1f, 0f, 0f, 0f};
			default: return new float[8];
		}
	}

	static void write(OrathionFrame f, float[] w) {
		f.reach = w[0]; f.pull = w[1]; f.drain = w[2]; f.slump = w[3]; f.death = w[4]; f.cast = w[5]; f.point = w[6]; f.fist = w[7];
	}

	static float[] read(OrathionFrame f) {
		return new float[]{f.reach, f.pull, f.drain, f.slump, f.death, f.cast, f.point, f.fist};
	}
}

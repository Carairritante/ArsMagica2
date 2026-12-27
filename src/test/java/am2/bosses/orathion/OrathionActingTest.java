package am2.bosses.orathion;

import org.junit.Test;
import static org.junit.Assert.*;

public class OrathionActingTest {
	private static final double EPS = 1e-5;
	private static final double[] CORE = {0, 10.75, 1.7}, FACE = {0, 13.85, 1.4};

	private static OrathionFrame frame(OrathionPose pose, double t) {
		OrathionFrame f = new OrathionFrame();
		OrathionPose.write(f, pose.weights());
		f.time = t;
		f.gazeX = 22;
		f.gazeY = -17;
		return f;
	}

	@Test public void battlePreservesEveryAnchorAndJoinsAtBothEndsOfTheForearm() {
		OrathionRig original = new OrathionRig(), visible = new OrathionRig();
		for (OrathionPose pose : OrathionPose.values()) {
			OrathionActing.Fight fight = new OrathionActing.Fight();
			fight.tick(3, 5000, OrathionPose.IDLE, 0, 0);
			for (int tick = 0; tick < 30; tick++) {
				fight.tick(3, tick < 5 ? 5000 : 4900, pose, 0, 0);
				for (int part = 0; part < 4; part++) {
					OrathionFrame f = frame(pose, tick + part * .25);
					original.compute(f);
					fight.apply(f, part * .25f);
					visible.compute(f);
					assertArrayEquals(OrathionRig.apply(original.body[1], CORE), OrathionRig.apply(visible.body[1], CORE), EPS);
					assertArrayEquals(OrathionRig.apply(original.body[2], FACE), OrathionRig.apply(visible.body[2], FACE), EPS);
					for (int arm = 0; arm < 4; arm++) {
						assertArrayEquals(original.palm(arm), visible.palm(arm), EPS);
						float[][] bones = visible.arms[arm];
						double[] elbow = {0, 3.5, 0}, wrist = {0, 6.7, 0};
						assertArrayEquals(OrathionRig.apply(bones[0], elbow), OrathionRig.apply(bones[1], elbow), EPS);
						assertArrayEquals(OrathionRig.apply(bones[1], wrist), OrathionRig.apply(bones[2], wrist), EPS);
					}
				}
			}
		}
	}

	@Test public void fourDifferentStartsAndLeftHandLeadsPointing() {
		for (OrathionPose pose : new OrathionPose[]{OrathionPose.FIST, OrathionPose.POINT}) {
			OrathionActing.Fight fight = new OrathionActing.Fight();
			fight.tick(2, 5000, OrathionPose.IDLE, 0, 0);
			for (int t = 0; t <= 11; t++) {
				fight.tick(2, 5000, pose, 0, 0);
				OrathionFrame f = frame(pose, t);
				fight.apply(f, .5f);
				int[] delay = pose == OrathionPose.POINT ? new int[]{4, 0, 7, 10} : new int[]{0, 4, 10, 7};
				for (int i = 0; i < 4; i++) {
					double angle = f.acting.arm(i, new double[13]);
					assertTrue((angle != 0) == (t >= delay[i]));
				}
			}
		}
	}

	@Test public void onlyHealthLossStartsRecoilAndASecondBossStaysIndependent() {
		OrathionActing.Fight a = new OrathionActing.Fight(), b = new OrathionActing.Fight();
		for (int i = 0; i < 20; i++) {
			a.tick(2, i == 0 ? 1000 : i == 1 ? 1100 : 1000, OrathionPose.IDLE, 0, 0);
			b.tick(2, 900, OrathionPose.IDLE, 0, 0);
			OrathionFrame f = frame(OrathionPose.IDLE, i);
			a.apply(f, 0);
			if (i <= 2 || i >= 18) assertEquals(0, f.acting.lean, EPS);
			if (i >= 4 && i <= 7) assertEquals(-3.8 * .81, f.acting.lean, EPS);
			b.apply(f, 0);
			assertEquals(0, f.acting.lean, EPS);
		}
		a.tick(3, 400, OrathionPose.IDLE, 0, 0);
		OrathionFrame f = frame(OrathionPose.IDLE, 0);
		a.apply(f, .5f);
		assertEquals(1.7, f.acting.lean, EPS);
	}

	@Test public void volleyDoesNotFreezeRecoveryAndGazeLeadIsBounded() {
		OrathionActing.Fight fight = new OrathionActing.Fight();
		fight.tick(3, 9500, OrathionPose.IDLE, 0, 0);
		double low = 10, high = -10;
		for (int tick = 0; tick < 60; tick++) {
			fight.tick(3, 9400 - tick * 100, OrathionPose.IDLE, -77, 57);
			OrathionFrame f = frame(OrathionPose.IDLE, tick);
			fight.apply(f, .5f);
			double lead = f.acting.look - 4.5 * (1.7 - f.acting.lean) / 3.8;
			assertTrue(lead < 0 && lead >= -6);
			if (tick == 0) assertTrue(lead > -1);
			if (tick > 30) assertTrue(lead < -5.9);
			if (tick > 18) {
				low = Math.min(low, f.acting.lean);
				high = Math.max(high, f.acting.lean);
			}
		}
		assertTrue(high - low > .7);
	}
}

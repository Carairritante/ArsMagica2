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

	private static OrathionActing held(OrathionPose pose, int phase) {
		OrathionActing.Fight fight = new OrathionActing.Fight();
		OrathionFrame f = frame(pose, 50);
		fight.tick(phase, 8000, pose, 0, 0);
		fight.apply(f, 0);
		return f.acting;
	}

	@Test public void eachFistLoadsHitsAndRecoversWithoutAnotherPoseChange() {
		OrathionActing.Fight fight = new OrathionActing.Fight();
		for (int tick = 0; tick <= 98; tick++) {
			fight.tick(3, 9000, OrathionPose.FIST, 0, 0);
			OrathionFrame f = frame(OrathionPose.FIST, tick);
			fight.apply(f, 0);
			for (int hit : new int[]{32, 58, 84}) f.acting.strike(tick - hit, false);
			if (tick < 20) assertEquals(0, f.acting.turn, EPS);
			if (tick < 26) continue;
			switch ((tick - 26) % 26) {
				case 0: assertTrue(f.acting.turn < -5); break;
				case 6:
				case 9: assertTrue(f.acting.turn > 7); break;
				case 20: assertEquals(0, f.acting.turn, EPS); break;
				default: break;
			}
		}
	}

	@Test public void projectedHandsKeepAllTargetsFixedAndElbowsConnected() {
		OrathionRig original = new OrathionRig(), visible = new OrathionRig();
		for (int move = 0; move < 4; move++) {
			double[][] previous = new double[4][];
			for (double t = -15; t <= 80; t += .25) {
				OrathionPose pose = move == 0 ? OrathionPose.FIST : OrathionPose.REACH;
				OrathionFrame f = frame(pose, t + 45);
				original.compute(f);
				f.acting = held(pose, 3);
				if (move < 2) f.acting.strike(t, move == 1);
				else if (move == 2) f.acting.sweep(t, t / 17 - 1, 34);
				else f.acting.grasp(t, Math.max(0, Math.min(1, (t - 35) / 6)));
				visible.compute(f);
				assertArrayEquals(OrathionRig.apply(original.body[1], CORE), OrathionRig.apply(visible.body[1], CORE), EPS);
				assertArrayEquals(OrathionRig.apply(original.body[2], FACE), OrathionRig.apply(visible.body[2], FACE), EPS);
				for (int i = 0; i < 4; i++) {
					assertArrayEquals(original.palm(i), visible.palm(i), EPS);
					float[][] bones = visible.arms[i];
					double[] elbow = {0, 3.5, 0}, wrist = {0, 6.7, 0};
					double[] now = OrathionRig.apply(bones[0], elbow);
					assertArrayEquals(now, OrathionRig.apply(bones[1], elbow), EPS);
					assertArrayEquals(OrathionRig.apply(bones[1], wrist), OrathionRig.apply(bones[2], wrist), EPS);
					if (previous[i] != null) {
						double[] last = previous[i];
						assertTrue(Math.hypot(now[0] - last[0], Math.hypot(now[1] - last[1], now[2] - last[2])) < .35);
					}
					previous[i] = now;
				}
			}
		}
	}

	@Test public void fourArmsShareTheLoadAndReleaseTheGrip() {
		OrathionActing punch = held(OrathionPose.FIST, 3), rise = held(OrathionPose.REACH, 3);
		punch.strike(3, false);
		rise.strike(3, true);
		assertEquals(-punch.bank, rise.bank, EPS);
		for (int i = 0; i < 4; i++) {
			double angle = punch.arm(i, new double[13]);
			assertTrue(Math.abs(angle) > 4);
			for (int j = 0; j < i; j++) assertTrue(Math.abs(angle - punch.arm(j, new double[13])) > 1);
		}
		OrathionActing grasp = held(OrathionPose.REACH, 2), free = held(OrathionPose.REACH, 2);
		grasp.grasp(30, 0);
		free.grasp(36, 1);
		double[] closed = new double[13], open = new double[13];
		grasp.arm(0, closed);
		assertEquals(0, free.arm(0, open), EPS);
		assertTrue(closed[12] > open[12] + .5);
		assertEquals(0, free.lean, EPS);
	}

	@Test public void sweepMirrorsAndLeavesPointingAlone() {
		OrathionActing a = held(OrathionPose.REACH, 3), b = held(OrathionPose.REACH, 3);
		a.sweep(4, -.7, 34);
		b.sweep(4, .7, 34);
		assertTrue(a.turn < -5);
		assertEquals(-a.turn, b.turn, EPS);
		assertEquals(-a.bank, b.bank, EPS);
		for (OrathionPose pose : new OrathionPose[]{OrathionPose.POINT, OrathionPose.EXHAUSTED}) {
			OrathionActing still = held(pose, 3);
			still.sweep(2, 1, 34);
			still.strike(1, true);
			assertEquals(0, still.bank, EPS);
			assertEquals(0, still.look, EPS);
		}
	}

	@Test public void tensionBreathesWhileThePlanetIsHeldAndResetsOnReplay() {
		OrathionActing a = new OrathionActing();
		OrathionFrame f = frame(OrathionPose.PULL_PLANET, 16);
		a.scene(f, 40, 0, 0, 0);
		double loaded = a.lean;
		f.time += 32;
		a.scene(f, 40, 0, 0, 0);
		assertTrue(a.lean > loaded + 1);
		f.time -= 32;
		a.scene(f, 40, 0, 0, 0);
		assertEquals(loaded, a.lean, EPS);
		f.slump = 1;
		a.scene(f, 40, 0, 0, 0);
		for (int i = 0; i < 4; i++) assertEquals(0, a.arm(i, new double[13]), EPS);
	}
}

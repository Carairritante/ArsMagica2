package am2.bosses.orathion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import am2.bosses.earth.EarthRules;
import am2.bosses.orathion.fight.OrathionRules;

public class OrathionRulesTest {
	private static final double E = 1E-6D;

	@Test
	public void moreMagesMeanMoreHealth() {
		assertEquals(OrathionRules.LIFE, OrathionRules.life(0), E);
		assertEquals(OrathionRules.LIFE, OrathionRules.life(1), E);
		assertTrue(OrathionRules.life(2) > OrathionRules.life(1));
		// a group still finds him weaker for each of them than who comes alone
		assertTrue(OrathionRules.life(5) / 5D < OrathionRules.life(1));
	}

	@Test
	public void noBlowPassesTheCap() {
		assertEquals(OrathionRules.BLOW_CAP, OrathionRules.blow(1E9D, true, false), E);
		assertEquals(40D, OrathionRules.blow(40D, true, true), E);
		assertTrue(OrathionRules.blow(1E9D, false, false) < OrathionRules.BLOW_CAP);
		assertTrue(OrathionRules.blow(50D, false, true) < OrathionRules.blow(50D, false, false));
		assertEquals(0D, OrathionRules.blow(-5D, true, false), E);
		assertEquals(0D, OrathionRules.blow(Double.NaN, true, false), E);
	}

	@Test
	public void eachPartEndsWhereItShould() {
		double most = OrathionRules.LIFE;
		for (int phase = 1; phase <= 3; phase++) assertEquals(most * OrathionRules.end(phase), OrathionRules.after(most, most * 5D, most, phase), E);
		assertTrue(OrathionRules.end(1) > OrathionRules.end(2) && OrathionRules.end(2) > OrathionRules.end(3) && OrathionRules.end(3) > 0D);
		assertTrue(OrathionRules.LAST_CALL > OrathionRules.end(3) && OrathionRules.LAST_CALL < OrathionRules.end(2));
		// losing never heals, not even below the end of the part
		assertEquals(10D, OrathionRules.after(10D, 5D, most, 1), E);
	}

	@Test
	public void noSingleBlowKillsAWholeMage() {
		double[] shares = {OrathionRules.FIST, OrathionRules.WAVE, OrathionRules.SWEEP, OrathionRules.PLANET, OrathionRules.GAZE, OrathionRules.STORM, OrathionRules.CUT, OrathionRules.CUTS, OrathionRules.SWORDS, OrathionRules.GIANT, OrathionRules.GRASP, OrathionRules.PASSAGE, OrathionRules.FULL_STOP};
		for (double share : shares) assertTrue(share > 0D && share < 1D);
	}

	@Test
	public void redOrbGuardiansAreTheStrongest() {
		assertTrue(OrathionRules.echoLife(0) < OrathionRules.echoLife(1));
		assertTrue(OrathionRules.echoLife(1) < OrathionRules.echoLife(2));
		assertTrue(OrathionRules.LAST_ECHO_LIFE < OrathionRules.echoLife(0));
	}

	@Test
	public void theWaveIsTheRingThatIsSeen() {
		for (int age = 0; age < 200; age++) {
			double r = EarthRules.wave(age);
			assertEquals(r <= OrathionRules.WAVE_REACH, OrathionRules.waveMeets(r, age));
			assertFalse(OrathionRules.waveMeets(r + 3D, age));
		}
	}

	@Test
	public void distanceFromALine() {
		assertEquals(3D, OrathionRules.fromLine(3D, 50D, 0D, 0D, 0D, 1D), E);
		assertEquals(0D, OrathionRules.fromLine(7D, 7D, 0D, 0D, Math.sqrt(.5D), Math.sqrt(.5D)), E);
	}

	@Test
	public void fiveElementsCloseTheSphere() {
		double done = 0D;
		for (int i = 0; i < 5; i++) done += OrathionRules.closing(true);
		assertTrue(done >= OrathionRules.STOP_NEEDS);
		assertTrue(5D * OrathionRules.closing(false) < OrathionRules.STOP_NEEDS);
	}

	@Test
	public void theHandLandsWhenTheWarningEnds() {
		assertEquals(0D, OrathionRules.drop(30D, 30D), E);
		assertTrue(OrathionRules.drop(20D, 30D) > 50D);
		for (int age = 1; age <= 30; age++) assertTrue(OrathionRules.drop(age, 30D) <= OrathionRules.drop(age - 1, 30D));
	}
}

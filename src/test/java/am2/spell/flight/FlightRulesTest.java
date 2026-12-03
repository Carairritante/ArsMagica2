package am2.spell.flight;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Toggled Flight arithmetic: bar duration by magic level, payments and the speed limiter. */
public class FlightRulesTest {
	@Test public void fullBarLastsFiveToTenMinutesByLevel(){
		assertEquals(300.0, FlightRules.fullBarSeconds(0, 300, 600), 1e-9);
		assertEquals(600.0, FlightRules.fullBarSeconds(99, 300, 600), 1e-9);
		// floating point division: level 50 is about 7.5 minutes, not rounded down to 5
		assertEquals(451.5, FlightRules.fullBarSeconds(50, 300, 600), 0.1);
		assertEquals(600.0, FlightRules.fullBarSeconds(250, 300, 600), 1e-9);
		assertEquals(300.0, FlightRules.fullBarSeconds(-3, 300, 600), 1e-9);
	}

	@Test public void paymentsEmptyAFullBarInTheConfiguredTime(){
		float max = 1000;
		double seconds = FlightRules.fullBarSeconds(0, 300, 600);
		float per = FlightRules.payment(max, seconds, FlightRules.PAY_INTERVAL);
		int payments = (int)Math.ceil(max / per);
		assertEquals(seconds, payments * FlightRules.PAY_INTERVAL / 20.0, 0.5);
		assertEquals(0f, FlightRules.payment(0, seconds, 10), 0f);
	}

	@Test public void limiterKeepsOneSecondUnderTheCap(){
		double cap = 12;
		double previous = 0;
		double moved = 0;
		double[] window = new double[FlightRules.WINDOW];
		// someone pushing 3 blocks per tick (60 blocks/s) for 40 ticks
		for (int t = 0; t < 40; t++){
			int slot = t % FlightRules.WINDOW;
			previous = 0;
			for (int i = 0; i < window.length; i++) if (i != slot) previous += window[i];
			double step = Math.min(3.0, FlightRules.allowedStep(previous, cap));
			window[slot] = step;
			moved += step;
			double sum = 0;
			for (double v : window) sum += v;
			assertTrue("window above cap at tick " + t, sum <= cap + 1e-9);
		}
		assertTrue(moved <= 2 * cap + 1e-9);
	}

	@Test public void serverCheckIgnoresTeleportsAndShortWindows(){
		assertFalse(FlightRules.tooFast(12, 1.0, 12, 1.5));
		assertTrue(FlightRules.tooFast(30, 1.0, 12, 1.5));
		assertFalse(FlightRules.tooFast(500, 1.0, 12, 1.5));
		assertFalse(FlightRules.tooFast(30, 0.1, 12, 1.5));
	}
	@Test public void learnsThePackThatMovesOnlyPartOfTheVerticalMotion(){
		FlightRules.VerticalShare share = new FlightRules.VerticalShare();
		share.sample(-0.45, -0.27);
		share.sample(-0.05, -0.001); // too small to tell
		share.sample(-0.45, 0.0);    // blocked: says nothing
		assertEquals("not yet", 1.0, share.get(), 1e-9);
		share.sample(-0.44, -0.264);
		share.sample(-0.43, -0.258);
		assertEquals(0.6, share.get(), 0.01);
		// asking velocity / share now moves the velocity, and the share holds
		for (int i = 0; i < 5; i++) share.sample(-0.8 / 0.6, -0.8);
		assertEquals(0.6, share.get(), 0.01);
		// back on a vanilla game it learns 1 again
		for (int i = 0; i < 3; i++) share.sample(0.5, 0.5);
		assertEquals(1.0, share.get(), 1e-9);
	}

}

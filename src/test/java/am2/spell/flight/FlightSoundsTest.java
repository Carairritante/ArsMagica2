package am2.spell.flight;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FlightSoundsTest {
	@Test public void windIsSilentSlowAndFullAtTopSpeed(){
		assertEquals(0, FlightSounds.windVolume(3), 1e-9);
		assertEquals(0, FlightSounds.windVolume(FlightSounds.WIND_START), 1e-9);
		assertEquals(1, FlightSounds.windVolume(FlightSounds.WIND_FULL), 1e-9);
		assertTrue(FlightSounds.windVolume(18) > FlightSounds.windVolume(12));
		assertTrue(FlightSounds.windPitch(28) > FlightSounds.windPitch(10));
	}

	@Test public void oneFlapPerBeat(){
		int flaps = 0;
		double phase = 0, step = Math.PI * 2 / 20.0D / ArcaneWingPose.PERIOD;
		for (int tick = 0; tick < 20 * 9; tick++){
			double prev = phase;
			phase += step;
			if (FlightSounds.downstroke(prev, phase)) flaps++;
		}
		assertEquals("9 s at 1.8 s per beat", 5, flaps);
		assertFalse(FlightSounds.downstroke(0.1, 0.2));
		assertTrue(FlightSounds.downstroke(Math.PI - 0.01, Math.PI + 0.01));
	}
}

package am2.client.bolt;

import net.minecraft.world.World;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class BoltLifetimeTest {
	private static final class Probe extends BoltEffect {
		int contacts;

		Probe(double start){
			born = start;
		}

		@Override double life(){ return 1.0D; }
		@Override double contact(){ return 0.25D; }
		@Override void strike(World world){ contacts++; }
		@Override void draw(BoltFrame frame, double age){ fail("Unexpected draw during tick"); }
	}

	@Test
	public void cleanupWithoutFramesPreservesLiveAndScheduledStrikes(){
		List<BoltEffect> effects = new ArrayList<BoltEffect>();
		Probe live = new Probe(1.75D), future = new Probe(3.0D);
		effects.add(live);
		for (int i = 0; i < 1498; i++) effects.add(new Probe(1.0D));
		effects.add(future);
		BoltClient.tickEffects(effects, null, 2.0D);
		assertEquals(Arrays.asList(live, future), effects);
		assertEquals(1, live.contacts);
		assertEquals(0, future.contacts);
		BoltClient.tickEffects(effects, null, 2.75D);
		assertEquals(Arrays.asList(future), effects);
		assertEquals(1, live.contacts);
		BoltClient.tickEffects(effects, null, 3.25D);
		assertEquals(1, future.contacts);
		BoltClient.tickEffects(effects, null, 4.0D);
		assertTrue(effects.isEmpty());
		assertEquals(1, future.contacts);
	}
}

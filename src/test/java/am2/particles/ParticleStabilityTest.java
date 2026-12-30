package am2.particles;

import net.minecraft.client.particle.EntityFX;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;

import static org.junit.Assert.*;

public class ParticleStabilityTest {
	private static final class Probe extends EntityFX {
		int ticks;
		final int lifetime;

		Probe(int lifetime){
			super(null, 0, 0, 0);
			this.lifetime = lifetime;
		}

		@Override
		public void onUpdate(){
			if (++ticks >= lifetime) setDead();
		}
	}

	@Test
	public void simultaneousDeathsDoNotSkipOrReorderSurvivors(){
		ArrayList<Probe> active = new ArrayList<Probe>();
		Probe first = new Probe(2), last = new Probe(3);
		active.add(first);
		for (int i = 0; i < 1024; i++) active.add(new Probe(1));
		active.add(last);
		ParticleRenderer.tickParticles(active);
		assertEquals(Arrays.asList(first, last), active);
		assertEquals(1, first.ticks);
		assertEquals(1, last.ticks);
		ParticleRenderer.tickParticles(active);
		assertEquals(Arrays.asList(last), active);
		ParticleRenderer.tickParticles(active);
		assertTrue(active.isEmpty());
	}

	@Test
	public void invalidArcStripsAreSkippedBeforeDrawing(){
		assertEquals(0, AMLineArc.arcLength(0.49F, 8, 1), 0);
		assertEquals(0, AMLineArc.arcLength(4, 0, 1), 0);
		assertEquals(0, AMLineArc.arcLength(4, 8, 0), 0);
		assertEquals(0, AMLineArc.arcLength(Float.NaN, 8, 1), 0);
		assertEquals(0, AMLineArc.arcLength(Float.POSITIVE_INFINITY, 8, 1), 0);
		assertEquals(0, AMLineArc.arcLength(4, 8, Double.MAX_VALUE), 0);
	}

	@Test
	public void validArcsKeepTheirOriginalRoundingAndDensity(){
		assertEquals(4, AMLineArc.arcLength(0.5F, 8, 1), 0);
		assertEquals(16, AMLineArc.arcLength(1.5F, 16, 0.5), 0);
		assertEquals(256, AMLineArc.arcLength(64, 8, 1), 0);
	}

	@Test
	public void auraLookupToleratesMissingAndOutOfRangeData(){
		String[] types = {"spark", null, "lightning_bolts1"};
		assertNull(ParticleManagerClient.auraType(null, 0));
		assertNull(ParticleManagerClient.auraType(types, -1));
		assertNull(ParticleManagerClient.auraType(types, 1));
		assertNull(ParticleManagerClient.auraType(types, types.length));
		assertEquals("spark", ParticleManagerClient.auraType(types, 0));
		assertEquals("lightning_bolts1", ParticleManagerClient.auraType(types, 2));
	}
}

package am2.bosses.earth;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import am2.bosses.magic.SpellElement;
import am2.bosses.magic.SpellMemory;

public class EarthArmourTest {
	/** Blows until the armour is gone, going through these elements in turn. */
	private static int blows(boolean enraged, SpellElement... turn){
		SpellMemory memory = new SpellMemory();
		float left = EarthRules.PLATES;
		int n = 0;
		while (left > 0.01F){
			SpellElement e = turn[n++ % turn.length];
			left -= EarthRules.cracks(e, memory.force(e), enraged);
			memory.take(e);
			assertTrue("it always breaks in the end", n < 60);
		}
		return n;
	}

	@Test
	public void magicBreaksTheArmourAndFrostBreaksItSooner(){
		assertTrue(blows(false, SpellElement.FROST, SpellElement.FIRE) < blows(false, SpellElement.ARCANE, SpellElement.FIRE));
		assertTrue(blows(false, SpellElement.ARCANE, SpellElement.FIRE) < blows(false, SpellElement.NONE));
		assertTrue(blows(true, SpellElement.ARCANE, SpellElement.FIRE) > blows(false, SpellElement.ARCANE, SpellElement.FIRE));
	}

	@Test
	public void twoElementsAreBetterThanOne(){
		assertTrue(blows(false, SpellElement.FIRE, SpellElement.ARCANE) < blows(false, SpellElement.FIRE));
		assertTrue(blows(false, SpellElement.FIRE) < 20);
	}

	@Test
	public void itForgetsWithAnotherElementOrWithTime(){
		SpellMemory memory = new SpellMemory();
		for (int i = 0; i < 5; i++) memory.take(SpellElement.FIRE);
		assertEquals(3, memory.level());
		assertTrue(memory.force(SpellElement.FIRE) < 0.5F);
		assertEquals(1.0F, memory.force(SpellElement.FROST), 0);
		assertEquals("a sword is never learnt", 1.0F, memory.force(SpellElement.NONE), 0);
		memory.take(SpellElement.NONE);
		assertEquals(3, memory.level());
		memory.take(SpellElement.FROST);
		assertEquals(0, memory.level());
		assertEquals(1.0F, memory.force(SpellElement.FIRE), 0);
		for (int i = 0; i < 5; i++) memory.take(SpellElement.FIRE);
		for (int i = 0; i < SpellMemory.FORGETS; i++) memory.tick();
		assertEquals(0, memory.level());
	}

	@Test
	public void aWallIsMetOnlyWhereItStands(){
		double[] wall = {-3, 5, 3, 5};
		assertEquals(5, EarthRules.meets(0, 0, 0, 1, wall), 1.0E-9);
		assertEquals(-1, EarthRules.meets(4, 0, 0, 1, wall), 1.0E-9);
		assertEquals(-1, EarthRules.meets(0, 0, 0, -1, wall), 1.0E-9);
		assertEquals(-1, EarthRules.meets(0, 0, 1, 0, wall), 1.0E-9);
	}

	@Test
	public void digIsAimedAtTheBoulder(){
		double[] eye = {0, 0, 0}, dir = {0, 0, 1};
		assertEquals(10, EarthRules.passes(eye, dir, new double[]{1, 0, 10}, 2, 28), 1.0E-9);
		assertEquals(-1, EarthRules.passes(eye, dir, new double[]{3, 0, 10}, 2, 28), 1.0E-9);
		assertEquals(-1, EarthRules.passes(eye, dir, new double[]{0, 0, -10}, 2, 28), 1.0E-9);
		assertEquals(-1, EarthRules.passes(eye, dir, new double[]{0, 0, 50}, 2, 28), 1.0E-9);
	}
}

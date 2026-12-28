package am2.client.arsenal;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ArsenalSceneTest {

	/** A flat field with a few creatures, in the scene's own frame. */
	private static final class Flat implements ArsenalScene.Terrain {
		final int count;

		Flat(int count){
			this.count = count;
		}

		@Override
		public double ground(double x, double z){
			return 0.0D;
		}

		@Override
		public int creatures(){
			return count;
		}

		@Override
		public double creatureX(int i){
			return -10.0D + 7 * i;
		}

		@Override
		public double creatureY(int i){
			return 1.0D;
		}

		@Override
		public double creatureZ(int i){
			return 40.0D + 5 * i;
		}
	}

	/** What is seen falling is where the damage is. */
	@Test
	public void theFieldOfTheShowIsTheFieldOfTheDamage(){
		assertEquals(am2.spell.arsenal.ArsenalRules.FIELD_NEAR, ArsenalScene.FIELD_NEAR, 0.0D);
		assertEquals(am2.spell.arsenal.ArsenalRules.FIELD_FAR, ArsenalScene.FIELD_FAR, 0.0D);
		assertEquals(am2.spell.arsenal.ArsenalRules.FIELD_SIDE, ArsenalScene.FIELD_SIDE, 0.0D);
	}

	@Test
	public void sameSeedSameShow(){
		ArsenalScene a = new ArsenalScene(77L, 12, 2), b = new ArsenalScene(77L, 12, 2), c = new ArsenalScene(78L, 12, 2);
		assertEquals(a.gates.size(), b.gates.size());
		for (int i = 0; i < a.gates.size(); i++){
			assertEquals(a.gates.get(i).x, b.gates.get(i).x, 0.0D);
			assertEquals(a.gates.get(i).opens, b.gates.get(i).opens, 0.0D);
			assertEquals(a.gates.get(i).sword, b.gates.get(i).sword);
			assertEquals(a.gates.get(i).shots.size(), b.gates.get(i).shots.size());
		}
		assertTrue(a.gates.get(0).x != c.gates.get(0).x || a.gates.get(5).y != c.gates.get(5).y);
	}

	@Test
	public void quantitiesFollowTheQuality(){
		assertEquals(440, new ArsenalScene(1L, 5, 2).gates.size());
		assertEquals(300, new ArsenalScene(1L, 5, 1).gates.size());
		assertEquals(160, new ArsenalScene(1L, 5, 0).gates.size());
		assertEquals(0, new ArsenalScene(1L, 5, 0).fakes.size());
		int shots = 0;
		for (ArsenalScene.Gate gate : new ArsenalScene(1L, 5, 2).gates) shots += gate.shots.size();
		assertEquals(1320, shots);
		assertEquals(440, new ArsenalScene(1L, 5, 99).gates.size());
	}

	@Test
	public void gatesOpenFromTheMiddleOutAndStayInTheWall(){
		ArsenalScene scene = new ArsenalScene(5L, 8, 2);
		ArsenalScene.Gate first = scene.gates.get(0), last = scene.gates.get(scene.gates.size() - 1);
		assertTrue(first.opens < last.opens);
		for (ArsenalScene.Gate gate : scene.gates){
			assertTrue(gate.opens >= ArsenalScene.OPEN_FROM && gate.opens <= ArsenalScene.OPEN_TO + 0.1D);
			assertTrue(Math.abs(gate.x) <= ArsenalScene.HALF_WIDTH + 25 && gate.y >= ArsenalScene.LOW - 12 && gate.y <= ArsenalScene.HIGH + 12);
			assertTrue(gate.z < 20.0D);
			assertTrue(gate.far >= 0.0D && gate.far <= 1.0D + 1.0E-9D);
		}
	}

	@Test
	public void everyKindOfSwordShows(){
		ArsenalScene scene = new ArsenalScene(9L, 40, 1);
		Set<Integer> shown = new HashSet<Integer>();
		for (ArsenalScene.Gate gate : scene.gates) shown.add(gate.sword);
		assertEquals(40, shown.size());
		for (int sword : shown) assertTrue(sword >= 0 && sword < 40);
	}

	@Test
	public void volleysFollowTheTimeline(){
		ArsenalScene scene = new ArsenalScene(3L, 6, 2);
		for (ArsenalScene.Gate gate : scene.gates){
			double before = -1;
			for (ArsenalScene.Shot shot : gate.shots){
				assertTrue(shot.t >= ArsenalScene.SHOOT_FROM - 1.0E-9D && shot.t <= ArsenalScene.SHOOT_TO + 1.0E-9D);
				assertTrue(shot.t >= before);
				before = shot.t;
			}
		}
	}

	@Test
	public void aShotLandsInTheFieldOrOnACreature(){
		ArsenalScene scene = new ArsenalScene(11L, 6, 2);
		Flat world = new Flat(3);
		int ground = 0, creature = 0;
		for (ArsenalScene.Gate gate : scene.gates)
			for (ArsenalScene.Shot shot : gate.shots){
				assertFalse(shot.resolved);
				shot.resolve(world);
				assertTrue(shot.resolved);
				assertEquals(1.0D, Math.sqrt(shot.dx * shot.dx + shot.dy * shot.dy + shot.dz * shot.dz), 1.0E-9D);
				assertTrue(shot.arrive > shot.t);
				assertEquals(shot.dist / ArsenalScene.SPEED, shot.arrive - shot.t, 1.0E-9D);
				if (shot.ground){
					ground++;
					assertTrue(Math.abs(shot.tx) <= ArsenalScene.FIELD_SIDE && shot.tz >= ArsenalScene.FIELD_NEAR && shot.tz <= ArsenalScene.FIELD_FAR);
					assertEquals(0.0D, shot.ty, 0.0D);
				}else{
					creature++;
				}
			}
		assertTrue(ground > 0 && creature > 0);
		// about 55% aim at a creature when there is one
		double share = creature / (double)(ground + creature);
		assertTrue("share " + share, share > 0.45D && share < 0.65D);
	}

	@Test
	public void withoutCreaturesEveryShotFallsOnTheGround(){
		ArsenalScene scene = new ArsenalScene(11L, 6, 0);
		for (ArsenalScene.Gate gate : scene.gates)
			for (ArsenalScene.Shot shot : gate.shots){
				shot.resolve(new Flat(0));
				assertTrue(shot.ground);
			}
	}

	@Test
	public void noSwordsNoVolleys(){
		ArsenalScene scene = new ArsenalScene(2L, 0, 1);
		assertEquals(300, scene.gates.size());
		for (ArsenalScene.Gate gate : scene.gates){
			assertEquals(-1, gate.sword);
			assertTrue(gate.shots.isEmpty());
		}
	}

	@Test
	public void theShowWaitsReadyUntilTheButtonIsLetGo(){
		assertEquals(3.0D, ArsenalScene.sequence(3.0D, -1.0D), 0.0D);
		assertEquals(ArsenalScene.FIRE_AT - 0.001D, ArsenalScene.sequence(8.0D, -1.0D), 1.0E-12D);
		assertEquals(ArsenalScene.FIRE_AT - 0.001D, ArsenalScene.sequence(95.0D, -1.0D), 1.0E-12D);
		assertEquals(ArsenalScene.FIRE_AT, ArsenalScene.sequence(95.0D, 0.0D), 1.0E-12D);
		assertEquals(ArsenalScene.FIRE_AT + 1.5D, ArsenalScene.sequence(96.5D, 1.5D), 1.0E-12D);
		// every gate is open by then
		ArsenalScene scene = new ArsenalScene(4L, 6, 2);
		for (ArsenalScene.Gate gate : scene.gates)
			assertEquals(1.0D, ArsenalScene.open(gate, ArsenalScene.sequence(95.0D, -1.0D)), 1.0E-9D);
	}

	@Test
	public void theGiantFallsAndLandsWhereTheServerHitsIt(){
		assertEquals(ArsenalScene.GIANT_START, ArsenalScene.giantTip(ArsenalScene.GIANT_FROM - 1.0D), 1.0E-9D);
		assertEquals(-9.0D, ArsenalScene.giantTip(ArsenalScene.IMPACT + 1.0D), 1.0E-9D);
		double before = Double.MAX_VALUE;
		for (double t = ArsenalScene.GIANT_FROM; t <= ArsenalScene.IMPACT; t += 0.05D){
			double tip = ArsenalScene.giantTip(t);
			assertTrue(tip <= before + 1.0E-9D);
			before = tip;
		}
		// the damage lands at the moment the giant does
		assertEquals(am2.spell.arsenal.ArsenalRules.IMPACT_TICK, Math.round((ArsenalScene.IMPACT - ArsenalScene.FIRE_AT) * 20));
		assertEquals(am2.spell.arsenal.ArsenalRules.INFINITY_RADIUS, ArsenalScene.INFINITY_RADIUS, 0.0D);
		assertTrue(ArsenalScene.END > ArsenalScene.IMPACT + 3.0D);
	}

	@Test
	public void theLastSwordOfEveryGateRisesAfterItCloses(){
		ArsenalScene scene = new ArsenalScene(8L, 6, 1);
		assertEquals(70, scene.clouds.size());
		for (ArsenalScene.Gate gate : scene.gates){
			assertEquals(-1.0D, ArsenalScene.rise(gate, ArsenalScene.CLOSE_FROM - 0.01D), 0.0D);
			assertTrue(ArsenalScene.rise(gate, ArsenalScene.CLOSE_FROM + 1.0D) > 0);
			assertTrue(gate.riseRadius >= 4.0D && gate.riseRadius <= 22.0D);
			// every sword is in the sky before the giant lands
			assertTrue(ArsenalScene.CLOSE_FROM + gate.closeDelay + ArsenalScene.RISE_TIME <= ArsenalScene.IMPACT);
		}
	}

	@Test
	public void gatesOpenAndCloseAndTheFlashRunsOutward(){
		ArsenalScene scene = new ArsenalScene(4L, 6, 2);
		ArsenalScene.Gate gate = scene.gates.get(10);
		assertEquals(0.0D, ArsenalScene.open(gate, gate.opens - 0.01D), 1.0E-9D);
		assertEquals(1.0D, ArsenalScene.open(gate, gate.opens + 1.0D), 1.0E-9D);
		assertEquals(0.0D, ArsenalScene.open(gate, ArsenalScene.CLOSE_FROM + 2.0D), 1.0E-9D);
		ArsenalScene.Gate middle = scene.gates.get(0), edge = scene.gates.get(scene.gates.size() - 1);
		assertTrue(middle.far < edge.far);
		assertTrue(ArsenalScene.wave(middle, ArsenalScene.WAVE_AT) > ArsenalScene.wave(edge, ArsenalScene.WAVE_AT));
		assertTrue(ArsenalScene.wave(edge, ArsenalScene.WAVE_AT + 0.35D) > 0.99D);
	}

	/** With the Infinity Sword the clock slows down, never goes back, and still lands with the server's blow. */
	@Test
	public void theInfinitySwordTakesItsTimeAndLandsWithTheDamage(){
		double before = -1.0D;
		for (double t = 12.0D; t < 22.0D; t += 0.01D){
			double slow = ArsenalScene.withInfinity(t);
			assertTrue(slow > before);
			before = slow;
		}
		double blow = ArsenalScene.FIRE_AT + am2.spell.arsenal.ArsenalRules.impactTick(true) / 20.0D;
		assertEquals(ArsenalScene.IMPACT, ArsenalScene.withInfinity(blow), 1.0E-9D);
		assertEquals(-9.0D, ArsenalScene.infinityTip(ArsenalScene.IMPACT, 104.0D), 1.0E-9D);
		double tip = Double.MAX_VALUE;
		for (double t = ArsenalScene.SLOW_FROM; t <= ArsenalScene.IMPACT; t += 0.02D){
			double now = ArsenalScene.infinityTip(t, 104.0D);
			assertTrue(now <= tip + 1.0E-9D);
			tip = now;
		}
	}

	/** The swords go off where and when the server hurts. */
	@Test
	public void theBurstIsSeenWhenItHurts(){
		assertEquals(am2.spell.arsenal.ArsenalRules.QUICK_BURST_TICK, Math.round((ArsenalScene.QUICK_BURST - ArsenalScene.FIRE_AT) * 20));
		assertEquals(am2.spell.arsenal.ArsenalRules.BURST_SPEED * 20.0D, ArsenalScene.BURST_SPEED, 1.0E-9D);
	}

	/** Orathion's own rain keeps the field its rules know. */
	@Test
	public void aShowWithTheOldFieldStaysInIt(){
		ArsenalScene scene = new ArsenalScene(11L, 6, 2, ArsenalScene.OLD_FAR, ArsenalScene.OLD_SIDE);
		for (ArsenalScene.Gate gate : scene.gates)
			for (ArsenalScene.Shot shot : gate.shots){
				shot.resolve(new Flat(0));
				assertTrue(Math.abs(shot.tx) <= ArsenalScene.OLD_SIDE && shot.tz <= ArsenalScene.OLD_FAR);
			}
	}
}

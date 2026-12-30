package am2.spell.components;

import am2.spell.shapes.AoE;
import am2.spell.shapes.Beam;
import am2.spell.shapes.Chain;
import am2.spell.shapes.Channel;
import am2.spell.shapes.Projectile;
import am2.spell.shapes.Self;
import am2.spell.shapes.Touch;
import am2.spell.telekinesis.ArcaneHand;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.*;

public class StrikeFormTest {

	@Test
	public void eachShapeHasItsOwnForm() {
		assertEquals(StrikeForm.PROJECTILE, StrikeForm.of(0, new Projectile()));
		assertEquals(StrikeForm.BEAM, StrikeForm.of(0, new Beam()));
		assertEquals(StrikeForm.TOUCH, StrikeForm.of(0, new Touch()));
		assertEquals(StrikeForm.AOE, StrikeForm.of(0, new AoE()));
		assertEquals(StrikeForm.CHAIN, StrikeForm.of(0, new Chain()));
		assertEquals(StrikeForm.SELF, StrikeForm.of(0, new Self()));
		assertEquals(StrikeForm.SELF, StrikeForm.of(0, new Channel()));
		assertEquals(StrikeForm.SKY, StrikeForm.of(0, null));
	}

	@Test
	public void whatHoldsTheSpellComesBeforeTheShapeInside() {
		assertEquals(StrikeForm.ZONE, StrikeForm.of(ArcaneHand.ZONE, new Touch()));
		assertEquals(StrikeForm.WALL, StrikeForm.of(ArcaneHand.WALL, new Touch()));
		assertEquals(StrikeForm.WAVE, StrikeForm.of(ArcaneHand.WAVE, null));
		assertEquals(StrikeForm.RUNE, StrikeForm.of(ArcaneHand.RUNE, new AoE()));
	}

	@Test
	public void creaturesAreStruckFirstThenTheMiddleAndNoPlaceTwice() {
		double[][] points = new double[51][];
		for (int i = 0; i < 49; i++) points[i] = new double[]{i % 7, 64, i / 7, 0};
		points[49] = new double[]{5.5D, 64, 5.5D, 1};
		points[50] = points[24];
		int[] chosen = StrikeForm.spread(points, 8);
		assertEquals(8, chosen.length);
		assertEquals(49, chosen[0]);
		Set<String> places = new HashSet<String>();
		for (int i : chosen) assertTrue(places.add(points[i][0] + "," + points[i][2]));
	}

	@Test
	public void pointsOfAChainKeepTheirOrderAndTheListIsLimited() {
		List<double[]> points = new ArrayList<double[]>();
		assertEquals(0, StrikeForm.choose(StrikeForm.AOE, points).length);
		for (int i = 0; i < 40; i++) points.add(new double[]{40 - i, 64, 0, i % 2});
		int[] chain = StrikeForm.choose(StrikeForm.CHAIN, points);
		assertEquals(StrikeForm.POINTS, chain.length);
		for (int i = 0; i < chain.length; i++) assertEquals(i, chain[i]);
		assertEquals(StrikeForm.POINTS, StrikeForm.choose(StrikeForm.ZONE, points).length);
		assertArrayEquals(chain, StrikeForm.choose((byte)(StrikeForm.CHAIN | StrikeForm.ARC), points));
	}
}

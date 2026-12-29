package am2.progression;

import org.junit.Test;

import static org.junit.Assert.*;

/** Plays the road from level to level with the rules alone and measures it in hours of casting. */
public class ProgressRulesTest{

	private static final int[] A = {1};

	/** Hours of casting from one level to another: the components in turn, one every {@code every} ticks. */
	static double hours(int from, int to, float mana, int every, boolean fight, int... components){
		ProgressRules.Reserve reserve = new ProgressRules.Reserve();
		double xp = 0;
		long tick = 0;
		int level = from;
		while (level < to){
			xp += reserve.cast(components[(int)(tick / every) % components.length], mana, fight, 1.5F, true, tick);
			tick += every;
			while (level < to && xp >= ProgressRules.xpToNext(level)) xp -= ProgressRules.xpToNext(level++);
		}
		return tick / 72000D;
	}

	@Test
	public void wholeRoadIsKnown(){
		assertEquals(4814.5, ProgressRules.xpUntil(99), 1);
		assertEquals(861.9, ProgressRules.xpUntil(50), 1);
	}

	@Test
	public void clickingFasterPaysTheSamePerMinute(){
		double calm = hours(50, 60, 100, 60, true, A), fast = hours(50, 60, 100, 10, true, A);
		assertEquals(calm, fast, calm * 0.03);
	}

	@Test
	public void cheapSpellsTeachAndDearOnesStillTeachMore(){
		assertEquals(0.316, ProgressRules.costFactor(30), 0.001);
		assertEquals(1, ProgressRules.costFactor(300), 0.001);
		double cheap = hours(50, 90, 30, 60, true, A), dear = hours(50, 90, 300, 60, true, A);
		assertTrue("the cheap one is slower: " + cheap + " / " + dear, cheap > dear * 2);
		assertTrue("but not ten times slower", cheap < dear * 4);
	}

	@Test
	public void fightingBeatsStandingStill(){
		double fight = hours(50, 90, 100, 60, true, A), wall = hours(50, 90, 100, 60, false, A);
		assertTrue(fight + " / " + wall, wall > fight * 4);
	}

	@Test
	public void varietyPaysUpToThreeComponents(){
		double one = hours(50, 60, 100, 20, true, 1), three = hours(50, 60, 100, 20, true, 1, 2, 3);
		double six = hours(50, 60, 100, 5, true, 1, 2, 3, 4, 5, 6);
		assertEquals(3, one / three, 0.1);
		assertEquals("a fourth adds nothing", three, six, three * 0.05);
	}

	@Test
	public void aBigSpellTakesWhatItRestedFor(){
		ProgressRules.Reserve reserve = new ProgressRules.Reserve();
		float first = reserve.cast(1, 20000, true, 1, true, 0), at = reserve.cast(1, 20000, true, 1, true, 1);
		assertEquals(0.05 * 6 * Math.sqrt(20000 / 300D), first, 0.01);
		assertTrue("nothing right after", at < first * 0.01);
		assertEquals("a minute later it is whole", first, reserve.cast(1, 20000, true, 1, true, 1300), 0.01);
	}

	@Test
	public void aStrongMageTakesAboutTenHoursFromFiftyToNinety(){
		double three = hours(50, 90, 1851, 40, true, 1, 2, 3), faster = hours(50, 90, 1851, 20, true, 1, 2, 3);
		double giant = hours(50, 90, 23387, 100, true, 1, 2);
		System.out.println(String.format("[progression] strong, 50-90: three elements %.1f h, giant area %.1f h", three, giant));
		assertEquals(10, three, 1);
		assertEquals("clicking faster does not help", three, faster, 0.3);
		assertTrue("the giant one is still the best: " + giant, giant < three && giant > 6);
	}

	@Test
	public void simpleSpellsTeachWhatTheyDidBeforeTheStrongLimit(){
		assertEquals(46.8, hours(50, 90, 100, 60, true, A), 1);
		assertEquals(23.7, hours(50, 90, 389, 60, true, A), 0.5);
		assertEquals(13.4, hours(50, 90, 1218, 60, true, A), 0.3);
		assertEquals("three small elements too", 15.6, hours(50, 90, 100, 20, true, 1, 2, 3), 0.4);
	}

	@Test
	public void routineRestsAndFightsForget(){
		ProgressRules.Reserve reserve = new ProgressRules.Reserve();
		float first = 0, last = 0;
		long tick = 0;
		for (int i = 0; i < 200; i++, tick += 60){
			last = reserve.cast(1, 300, false, 1, true, tick);
			if (i == 0) first = last;
		}
		assertEquals(0.25, last / first, 0.03);
		assertEquals("ten minutes later it is new again", first, reserve.cast(1, 300, false, 1, true, tick + 12000), 0.001);
		assertEquals("another component was never tired", first, reserve.cast(2, 300, false, 1, true, tick + 12000), 0.001);
	}

	@Test
	public void theAffinityDiscountDoesNotLowerTheLesson(){
		assertEquals(100, ProgressRules.undiscounted(50, 1), 0.001);
		assertEquals(100, ProgressRules.undiscounted(100, 0), 0.001);
	}

	@Test
	public void aDeedGivesThreeLevelsAtMostAndNeverPastTheLast(){
		float three = ProgressRules.xpToNext(10) + ProgressRules.xpToNext(11) + ProgressRules.xpToNext(12);
		assertEquals(three, ProgressRules.upTo(10, 0, 3), 0.001);
		assertEquals(three - 2, ProgressRules.upTo(10, 2, 3), 0.001);
		assertEquals(ProgressRules.xpToNext(98), ProgressRules.upTo(98, 0, 3), 0.001);
		assertEquals(0, ProgressRules.upTo(99, 0, 3), 0);
	}

	@Test
	public void deedsAreAboutTwoFifthsOfTheRoad(){
		double deeds = 2 * ProgressRules.DEED_BLUE + 4 * ProgressRules.DEED_GREEN + 4 * ProgressRules.DEED_RED
				+ ProgressRules.DEED_FUSION + ProgressRules.DEED_AFFINITY + 16 * ProgressRules.DEED_SILVER + 4 * ProgressRules.DEED_GOLDEN;
		assertEquals(0.39, deeds / ProgressRules.xpUntil(99), 0.01);
	}

	@Test
	public void redPointsComeAfterFiftyAndStopAtNinetyEight(){
		assertEquals(0, ProgressRules.redPointsUntil(50, 4));
		assertEquals(0, ProgressRules.redPointsUntil(53, 4));
		assertEquals(1, ProgressRules.redPointsUntil(54, 4));
		assertEquals(11, ProgressRules.redPointsUntil(97, 4));
		assertEquals(12, ProgressRules.redPointsUntil(99, 4));
		assertEquals("turned off", 0, ProgressRules.redPointsUntil(99, 0));
	}

	@Test
	public void goldenSpellsOpenAtSixtyAndGrowUntilNinety(){
		assertTrue("on by default", ProgressConfig.goldenStages);
		assertEquals(60, GoldenStage.firstLevel());
		assertEquals(0.5F, GoldenStage.power(true, 60), 0);
		assertEquals(0.5F, GoldenStage.power(true, 74), 0);
		assertEquals(0.75F, GoldenStage.power(true, 75), 0);
		assertEquals(0.75F, GoldenStage.power(true, 89), 0);
		assertEquals(1F, GoldenStage.power(true, 90), 0);
		assertEquals(2, GoldenStage.tornado(true, 74, 5));
		assertEquals(4, GoldenStage.tornado(true, 89, 5));
		assertEquals(1, GoldenStage.tornado(true, 60, 1));
		assertEquals(5, GoldenStage.tornado(true, 90, 5));
	}

	@Test
	public void theOldGoldenRuleComesBackWhenTurnedOff(){
		assertEquals(1F, GoldenStage.power(false, 60), 0);
		assertEquals(5, GoldenStage.tornado(false, 60, 5));
		ProgressConfig.goldenStages = false;
		try {
			assertEquals(90, GoldenStage.firstLevel());
			assertFalse(am2.spell.SpellUnlockManager.meetsGoldenEndgameRequirements(89, 1, true));
			assertTrue(am2.spell.SpellUnlockManager.meetsGoldenEndgameRequirements(90, 1, true));
		} finally {
			ProgressConfig.goldenStages = true;
		}
	}

	@Test
	public void theFusionGivesEverythingUnlessItGrows(){
		assertFalse("off by default", ProgressConfig.fusionGrows);
		assertEquals(80000, ProgressRules.fusionMana(false, 50));
		assertEquals(40000, ProgressRules.fusionMana(true, 50));
		assertEquals(60408, ProgressRules.fusionMana(true, 75));
		assertEquals(80000, ProgressRules.fusionMana(true, 99));
	}

	@Test
	public void theBarFillsFasterWithTheLevel(){
		assertEquals(1800, ProgressRules.regenTicks(0));
		assertEquals(1497, ProgressRules.regenTicks(50));
		assertEquals(1200, ProgressRules.regenTicks(99));
	}

	@Test
	public void theRoadTakesAReasonableTime(){
		// mana 100 every 3 s, one component, fighting: it was 122 hours from 50 to 90
		double middle = hours(50, 90, 100, 60, true, A);
		System.out.println(String.format("[progression] 1-50 %.1f h, 50-90 %.1f h, 90-99 %.1f h (100 mana, one component); two components %.1f h; 30 mana %.1f h; wall %.1f h; 6500 mana every 15 s %.1f h",
				hours(1, 50, 60, 60, true, A), middle, hours(90, 99, 300, 60, true, A), hours(50, 90, 100, 30, true, 1, 2), hours(50, 90, 30, 60, true, A), hours(50, 90, 100, 60, false, A), hours(50, 90, 6500, 300, true, A)));
		assertTrue("" + middle, middle < 60 && middle > 20);
	}
}

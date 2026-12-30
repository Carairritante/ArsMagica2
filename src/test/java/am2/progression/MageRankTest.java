package am2.progression;

import org.junit.Test;

import static org.junit.Assert.*;

public class MageRankTest{
	@Test
	public void theBestDeedCountsWhateverWasSkipped(){
		assertSame(MageRank.NONE, MageRank.of(false, false, false, false, false));
		assertSame(MageRank.APPRENTICE, MageRank.of(true, false, false, false, false));
		assertSame(MageRank.MAGE, MageRank.of(true, true, false, false, false));
		assertSame(MageRank.MASTER, MageRank.of(true, true, true, false, false));
		assertSame("a Golden without the Fusion", MageRank.ARCHMAGE, MageRank.of(true, true, false, true, false));
		assertSame(MageRank.ASCENDED, MageRank.of(true, true, true, false, true));
	}

	@Test
	public void theLadderHasFiveNamesAndAnEnd(){
		int steps = 0;
		for (MageRank rank = MageRank.NONE; rank.next() != null; rank = rank.next()) steps++;
		assertEquals(5, steps);
		assertSame(MageRank.ASCENDED, MageRank.at(99));
		assertSame(MageRank.NONE, MageRank.at(-1));
	}
}

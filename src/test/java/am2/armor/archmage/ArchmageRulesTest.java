package am2.armor.archmage;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ArchmageRulesTest {
	@Test
	public void theDomainTakesAShareOfCommonCreaturesOnly(){
		assertEquals(12.8F, ArchmageRules.domainDamage(20, false), 1.0E-4F);
		assertEquals("up to a limit", ArchmageRules.DOMAIN_DAMAGE + ArchmageRules.DOMAIN_SHARE_MOST, ArchmageRules.domainDamage(100000, false), 1.0E-4F);
		assertEquals("a Guardian loses no share", ArchmageRules.DOMAIN_DAMAGE, ArchmageRules.domainDamage(500, true), 1.0E-4F);
		assertEquals(ArchmageRules.DOMAIN_DAMAGE, ArchmageRules.domainDamage(-5, false), 1.0E-4F);
	}

	@Test
	public void theFourStonesTakeTurns(){
		for (int i = 0; i < 12; i++) assertEquals(i % 4, ArchmageRules.stone(i));
	}

	@Test
	public void theDomainEndsLongBeforeItOpensAgain(){
		assertTrue(ArchmageRules.DOMAIN * 2 < ArchmageRules.DOMAIN_AGAIN);
		assertTrue("each stone strikes at least twice", (ArchmageRules.DOMAIN - ArchmageRules.DOMAIN_FIRST) / ArchmageRules.DOMAIN_EVERY >= 8);
	}

	@Test
	public void eachPieceHoldsMoreThanTheOneItWasMadeFromAndTheSetIsNotImmune(){
		assertTrue(ArchmageRules.holds(ArchmageRules.BOOTS) > am2.armor.ender.EnderBootsRules.ABSORB);
		double through = 1;
		java.util.Set<Integer> priorities = new java.util.HashSet<Integer>();
		for (int i = 0; i < 4; i++){
			through *= 1 - ArchmageRules.holds(i);
			assertTrue("the same priority would add up", priorities.add(ArchmageRules.priority(i)));
		}
		assertEquals(0.039D, through, 0.001D);
	}
}

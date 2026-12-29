package am2.bosses;

import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.*;

public class FightRollTest{
	private final UUID one = new UUID(0, 1), two = new UUID(0, 2), healer = new UUID(0, 3);
	private final FightRoll roll = new FightRoll();

	@Test
	public void everyoneWhoFoughtWinsAndAStrayBlowDoesNot(){
		for (int i = 0; i < 3; i++) roll.wounded(one, i);
		roll.wounded(two, 5);
		assertTrue(roll.winners(10).contains(one));
		assertFalse(roll.winners(10).contains(two));
	}

	@Test
	public void healingAFighterCountsAndHealingABystanderDoesNot(){
		for (int i = 0; i < 5; i++) assertFalse(roll.helped(healer, one, i));
		assertFalse(roll.winners(5).contains(healer));
		roll.wounded(one, 6);
		for (int i = 0; i < 3; i++) assertTrue(roll.helped(healer, one, 7 + i));
		assertTrue(roll.winners(10).contains(healer));
		roll.betrayed(healer);
		assertFalse("a blow against a friend is no help", roll.winners(10).contains(healer));
		assertFalse("nor is one's own", roll.helped(one, one, 11));
	}

	@Test
	public void whoLeftLongAgoDoesNotWin(){
		for (int i = 0; i < 5; i++) roll.wounded(one, i);
		assertTrue(roll.winners(FightRoll.FORGET_TICKS).contains(one));
		assertFalse(roll.winners(FightRoll.FORGET_TICKS + 5).contains(one));
		roll.wounded(one, FightRoll.FORGET_TICKS + 10);
		assertFalse("coming back starts again", roll.winners(FightRoll.FORGET_TICKS + 11).contains(one));
	}
}

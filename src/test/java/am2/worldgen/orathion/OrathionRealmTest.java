package am2.worldgen.orathion;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class OrathionRealmTest {
	@Test
	public void everyPlaceOfAStageBelongsToItsSlot(){
		for (int slot = 0; slot < 5; slot++){
			int middle = OrathionRealm.centerX(slot);
			assertEquals(slot, OrathionRealm.slotOf(middle));
			assertEquals(slot, OrathionRealm.slotOf(middle - 300.5));
			assertEquals(slot, OrathionRealm.slotOf(middle + 300.5));
		}
	}

	@Test
	public void slotsStartOnChunkEdgesAndPlayersArriveOnTheDisc(){
		assertEquals(0, OrathionRealm.SLOT_SIZE % 32);
		assertTrue(OrathionRealm.ENTRY_Z < OrathionRealm.ARENA_RADIUS);
		assertTrue(OrathionRealm.FALL_Y < OrathionRealm.FLOOR_Y);
		assertTrue(OrathionRealm.bossZ() < -OrathionRealm.ARENA_RADIUS);
	}
}

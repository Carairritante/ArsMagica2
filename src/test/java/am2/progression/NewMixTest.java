package am2.progression;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.Assert.*;

public class NewMixTest{
	private static Set<Integer> ids(Integer... ids){
		return new LinkedHashSet<Integer>(Arrays.asList(ids));
	}

	@Test
	public void orderDoesNotMakeANewMixAndOneEffectIsNotOne(){
		assertEquals("4-17-200", NewMix.key(ids(200, 4, 17)));
		assertEquals(NewMix.key(ids(4, 17)), NewMix.key(ids(17, 4)));
		assertNotEquals(NewMix.key(ids(4, 17)), NewMix.key(ids(4, 17, 200)));
		assertNull(NewMix.key(ids(4, 4)));
		assertNull(NewMix.key(ids()));
	}

	@Test
	public void eachMixPaysOnceAndTheDayHasALimit(){
		NBTTagCompound mine = new NBTTagCompound();
		assertTrue(NewMix.write(mine, "1-2", 100, 2));
		assertFalse("not new", NewMix.write(mine, "1-2", 100, 2));
		assertTrue(NewMix.write(mine, "1-3", 100, 2));
		assertFalse("the day is full", NewMix.write(mine, "1-4", 100, 2));
		assertEquals(2, NewMix.today(mine, 100));
		assertEquals(0, NewMix.today(mine, 101));
		assertTrue("what did not fit still counts the next day", NewMix.write(mine, "1-4", 101, 2));
		assertFalse("old ones never again", NewMix.write(mine, "1-2", 101, 2));
		assertEquals(1, NewMix.today(mine, 101));
	}
}

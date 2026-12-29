package am2.entities.dryad;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;

import static org.junit.Assert.*;

public class BlessedLandsTest {
	private static final int DAY = BlessedLands.DAY;

	@Test
	public void giftsAddDaysToTheSameFieldUpToAWeek(){
		BlessedLands lands = new BlessedLands("test");
		assertEquals(DAY, lands.bless(10, 64, 10, 12, DAY, 1000));
		// a few steps away is the same field
		assertEquals(4L * DAY, lands.bless(15, 65, 6, 12, 3 * DAY, 1000));
		assertEquals(7L * DAY, lands.bless(10, 64, 10, 12, 9 * DAY, 1000));
		assertEquals(0, lands.left(40, 64, 10, 1000));
		assertEquals(DAY, lands.bless(40, 64, 10, 12, DAY, 1000));
	}

	@Test
	public void itEndsAndIsSaved(){
		BlessedLands lands = new BlessedLands("test"), read = new BlessedLands("test");
		lands.bless(-5, 70, 3, 8, 2 * DAY, 500);
		NBTTagCompound tag = new NBTTagCompound();
		lands.writeToNBT(tag);
		read.readFromNBT(tag);
		assertEquals(DAY, read.left(-5, 70, 3, 500 + DAY));
		assertEquals(0, read.left(-5, 70, 3, 500 + 3 * DAY));
		assertEquals(0, read.left(4, 70, 3, 500));
	}
}

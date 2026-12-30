package am2.entities.dryad;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;

import java.util.Random;
import java.util.UUID;

import static org.junit.Assert.*;

public class DryadMoodTest {
	private final UUID ana = new UUID(1, 2), leo = new UUID(3, 4);

	@Test
	public void giftsWinAWaryDryadAndOnlyForWhoGaveThem(){
		DryadMood mood = new DryadMood(DryadMood.WARY);
		assertEquals(DryadMood.WARY, mood.mood(ana));
		assertFalse(mood.change(ana, DryadMood.GIFT));
		assertTrue(mood.change(ana, DryadMood.GIFT));
		assertEquals(DryadMood.FRIENDLY, mood.mood(ana));
		assertEquals(DryadMood.WARY, mood.mood(leo));
	}

	@Test
	public void oneBlowTurnsAWaryDryadAndHerSistersNeedToSeeTwo(){
		DryadMood mood = new DryadMood(DryadMood.WARY), sister = new DryadMood(DryadMood.WARY);
		mood.change(ana, DryadMood.STRUCK);
		assertEquals(DryadMood.HOSTILE, mood.mood(ana));
		sister.change(ana, DryadMood.SAW_STRUCK);
		assertEquals(DryadMood.WARY, sister.mood(ana));
		sister.change(ana, DryadMood.SAW_STRUCK);
		assertEquals(DryadMood.HOSTILE, sister.mood(ana));
	}

	@Test
	public void anOffenceIsForgottenButNotAFriendship(){
		DryadMood mood = new DryadMood(DryadMood.WARY);
		mood.change(ana, DryadMood.STRUCK);
		mood.change(leo, 60);
		for (int i = 0; i < 200; i++) mood.forgive();
		assertEquals(0, mood.trust(ana));
		assertEquals(60, mood.trust(leo));
	}

	@Test
	public void trustStaysInItsLimitsAndIsSaved(){
		DryadMood mood = new DryadMood(DryadMood.HOSTILE);
		assertEquals(DryadMood.HOSTILE, mood.mood(leo));
		for (int i = 0; i < 20; i++) mood.change(ana, DryadMood.GIFT);
		assertEquals(DryadMood.LIMIT, mood.trust(ana));
		NBTTagCompound tag = new NBTTagCompound();
		mood.write(tag);
		DryadMood read = new DryadMood(DryadMood.WARY);
		read.read(tag);
		assertEquals(DryadMood.HOSTILE, read.temper());
		assertEquals(DryadMood.LIMIT, read.trust(ana));
		read = new DryadMood(DryadMood.FRIENDLY);
		read.read(new NBTTagCompound());
		assertEquals(DryadMood.FRIENDLY, read.temper());
	}

	@Test
	public void everyTemperIsBornAndMostAreWary(){
		int[] count = new int[3];
		Random random = new Random(3);
		for (int i = 0; i < 2800; i++) count[DryadMood.randomTemper(random)]++;
		assertTrue(count[DryadMood.WARY] > count[DryadMood.FRIENDLY]);
		assertTrue(count[DryadMood.FRIENDLY] > count[DryadMood.HOSTILE]);
		assertTrue(count[DryadMood.HOSTILE] > 200);
	}
}

package am2.spell;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SpellImmunityTest {
	static class Base {}
	static class Npc extends Base {}
	static class CustomNpcSubclass extends Npc {}

	@Test public void matchesTheNamedClassAndItsSubclasses(){
		String npc = Npc.class.getName();
		assertTrue(SpellImmunity.extendsNamed(Npc.class, npc));
		assertTrue(SpellImmunity.extendsNamed(CustomNpcSubclass.class, npc));
		assertFalse(SpellImmunity.extendsNamed(Base.class, npc));
		assertFalse("other entities are not Custom NPCs", SpellImmunity.isCustomNpc(CustomNpcSubclass.class));
		assertEquals("noppes.npcs.entity.EntityNPCInterface", SpellImmunity.CUSTOM_NPC);
	}

	@Test public void filterKeepsEverythingThatIsNotAnNpc(){
		List<Object> targets = new ArrayList<Object>(Arrays.<Object>asList("a", "b"));
		assertEquals(Arrays.<Object>asList("a", "b"), SpellImmunity.filter(targets));
	}
}

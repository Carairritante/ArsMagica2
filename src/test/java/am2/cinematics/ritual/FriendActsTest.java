package am2.cinematics.ritual;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FriendActsTest {
    private static void run(FriendActs acts, int ticks, boolean... giving) {
        for (int i = 0; i < ticks; i++) acts.tick(giving);
    }

    @Test
    public void umDeCadaVez() {
        FriendActs acts = new FriendActs(2, false);
        run(acts, 1, true, true);
        assertEquals(0, acts.age(0));
        assertEquals(-1, acts.age(1));
        run(acts, FriendActs.ACT_TICKS, true, true);
        assertEquals(FriendActs.ACT_TICKS, acts.age(0));
        assertEquals(0, acts.age(1));
    }

    @Test
    public void veteranoFechaAFila() {
        FriendActs acts = new FriendActs(3, true);
        run(acts, 1, true, true, true);
        assertEquals(0, acts.age(1));
        run(acts, 2 * FriendActs.ACT_TICKS, true, true, true);
        assertEquals(0, acts.age(0));
    }

    @Test
    public void veteranoSozinhoTemAVezDele() {
        FriendActs acts = new FriendActs(1, true);
        run(acts, 1, true);
        assertEquals(0, acts.age(0));
    }

    @Test
    public void soAcabaDepoisDoDescanso() {
        FriendActs acts = new FriendActs(1, false);
        run(acts, 1, true);
        assertFalse(acts.done());
        run(acts, FriendActs.ACT_TICKS, true);
        assertFalse(acts.done());
        run(acts, FriendActs.REST_TICKS, true);
        assertTrue(acts.done());
    }

    @Test
    public void quemNaoAjudaNaoPrende() {
        FriendActs acts = new FriendActs(2, false);
        run(acts, 1, false, false);
        assertTrue(acts.done());
        assertEquals(-1, acts.age(0));
    }
}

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

    @Test
    public void quemComecouSeguraSozinhoAntesDoPrimeiro() {
        FriendActs acts = new FriendActs(2, false, FriendActs.ALONE_TICKS);
        run(acts, FriendActs.ALONE_TICKS, true, true);
        assertEquals(-1, acts.age(0));
        // Com ajuda a caminho o planeta espera; sem ninguém, a disputa segue.
        assertFalse(acts.done());
        run(acts, 1, true, true);
        assertEquals(0, acts.age(0));
        FriendActs nobody = new FriendActs(2, false, FriendActs.ALONE_TICKS);
        run(nobody, 5, false, false);
        assertTrue(nobody.done());
    }

    @Test
    public void quatorzeConvidadosUsamQuatroGruposEUmVeterano() {
        assertEquals(14, FriendRole.MAX_GUESTS);
        for (int count = 1; count <= FriendRole.MAX_GUESTS; count++) {
            for (boolean veteran : new boolean[]{false, true}) {
                FriendActs acts = new FriendActs(count, veteran);
                boolean[] giving = new boolean[count];
                java.util.Arrays.fill(giving, true);
                int started = 0, t = 0;
                do {
                    acts.tick(giving);
                    int simultaneous = 0;
                    for (int i = 0; i < count; i++) {
                        if (acts.age(i) < 0 || acts.age(i) >= FriendActs.ACT_TICKS) continue;
                        if (acts.age(i) == 0) started++;
                        simultaneous++;
                    }
                    if (veteran && acts.age(0) == 0) {
                        assertEquals(1, simultaneous);
                        assertEquals(count, started);
                    }
                    assertTrue(simultaneous <= (count <= 4 ? 1 : 4));
                    assertTrue(++t <= 5 * FriendActs.ACT_TICKS + FriendActs.REST_TICKS);
                } while (!acts.done());
                assertEquals(count, started);
            }
        }
    }

    @Test
    public void marcasSeparadasNoDisco() {
        for (int i = 0; i < FriendRole.MAX_GUESTS; i++) {
            double[] a = FriendRole.MARKS[i];
            assertTrue(Math.hypot(a[0], a[1]) < 42);
            assertTrue(Math.hypot(a[0], a[1] + 28) > 6);
            for (int j = 0; j < i; j++) {
                double[] b = FriendRole.MARKS[j];
                assertTrue(Math.hypot(a[0] - b[0], a[1] - b[1]) > 6);
            }
        }
    }
}

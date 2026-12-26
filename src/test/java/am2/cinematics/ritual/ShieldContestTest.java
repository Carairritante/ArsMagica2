package am2.cinematics.ritual;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ShieldContestTest {
    /** @return ticks até o fim, segurando sem parar */
    private static int hold(ShieldContest contest, int helpers) {
        int ticks = 0;
        while (!contest.won() && !contest.lost() && ticks < 10000) {
            contest.tick(true, helpers);
            ticks++;
        }
        return ticks;
    }

    @Test
    public void sozinhoVenceComManaDeSobra() {
        ShieldContest contest = new ShieldContest();
        int ticks = hold(contest, 0);
        assertTrue(contest.won());
        assertEquals(ShieldContest.SOLO_TICKS, ticks);
        assertTrue(ticks * ShieldContest.HOLDER_COST <= 0.76);
    }

    @Test
    public void amigosAceleram() {
        assertTrue(hold(new ShieldContest(), 1) < ShieldContest.SOLO_TICKS);
        assertTrue(hold(new ShieldContest(), 4) < hold(new ShieldContest(), 1));
    }

    @Test
    public void soltarDeixaOPlanetaCair() {
        ShieldContest contest = new ShieldContest();
        contest.tick(true, 0);
        for (int i = 0; i < ShieldContest.FALL_TICKS - 1; i++) contest.tick(false, 4);
        assertFalse(contest.lost());
        contest.tick(false, 4);
        assertTrue(contest.lost());
        assertFalse(contest.won());
    }

    @Test
    public void haTempoDeAcharOBotao() {
        ShieldContest contest = new ShieldContest();
        for (int i = 0; i < ShieldContest.GRACE_TICKS; i++) contest.tick(false, 0);
        assertEquals(0, contest.danger(), 0);
        contest.tick(false, 0);
        assertTrue(contest.danger() > 0);
    }

    @Test
    public void segurarDeNovoRecupera() {
        ShieldContest contest = new ShieldContest();
        contest.tick(true, 0);
        for (int i = 0; i < 40; i++) contest.tick(false, 0);
        double before = contest.danger();
        contest.tick(true, 0);
        assertTrue(contest.danger() < before);
    }

    @Test
    public void esperaOsAmigosAparecerem() {
        ShieldContest contest = new ShieldContest();
        for (int i = 0; i < 1000; i++) contest.tick(true, 2, 1, 1, false);
        assertFalse(contest.won());
        assertTrue(contest.waiting(false));
        assertFalse(contest.waiting(true));
        for (int i = 0; i < ShieldContest.SOLO_TICKS; i++) contest.tick(true, 0, 1, 1, true);
        assertTrue(contest.won());
    }

    @Test
    public void pilaresSeguramAQueda() {
        ShieldContest contest = new ShieldContest();
        contest.tick(true, 0, 1, 1, true);
        for (int i = 0; i < ShieldContest.FALL_TICKS; i++) contest.tick(false, 0, 0.5, 1, true);
        assertFalse(contest.lost());
        assertEquals(0.5, contest.danger(), 1e-6);
    }
}

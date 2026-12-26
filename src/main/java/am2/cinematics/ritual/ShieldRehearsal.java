package am2.cinematics.ritual;

/** Entrada local para medir a mesma disputa em qualquer ponto do Modo Diretor. */
public final class ShieldRehearsal {
    public static final int LET_GO = 96, RESUME = LET_GO + 20;
    public static final int END = ShieldContest.SOLO_TICKS + RESUME - LET_GO;
    private final ShieldContest contest = new ShieldContest();
    private int tick;

    public static boolean holding(int tick) {
        return tick < LET_GO || tick >= RESUME;
    }

    public void advance() {
        contest.tick(holding(tick++), 0);
    }

    public double push() { return contest.push(); }
    public double danger() { return contest.danger(); }
}

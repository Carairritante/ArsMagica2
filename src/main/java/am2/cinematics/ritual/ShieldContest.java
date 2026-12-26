package am2.cinematics.ritual;

/**
 * A conta do planeta contra o Mana Shield, um tick por vez. Segurando sozinho, leva
 * oito segundos e três quartos da mana; cada amigo dando mana acelera pela metade.
 */
final class ShieldContest {
    static final int SOLO_TICKS = 160;
    /** Parte da mana máxima gasta por tick. */
    static final double HOLDER_COST = 0.75 / SOLO_TICKS, HELPER_COST = 0.5 / SOLO_TICKS;
    static final double HELP = 0.5;
    /** Tempo para achar o botão antes de o planeta começar a descer. */
    static final int GRACE_TICKS = 40;
    /** Ticks sem segurar até o planeta cair, e segurando até recuperar o que cedeu. */
    static final int FALL_TICKS = 80, RECOVER_TICKS = 140;

    private double push, danger;
    private int age;
    private boolean started;

    void tick(boolean held, int helpers) {
        if (won() || lost()) return;
        age++;
        started |= held;
        if (held) {
            push = Math.min(1, push + (1 + HELP * helpers) / SOLO_TICKS);
            danger = Math.max(0, danger - 1.0 / RECOVER_TICKS);
        } else if (started || age > GRACE_TICKS) {
            danger = Math.min(1, danger + 1.0 / FALL_TICKS);
        }
    }

    double push() {
        return push;
    }

    double danger() {
        return danger;
    }

    boolean won() {
        // Somar 1/160 cento e sessenta vezes fica um fio abaixo de 1.
        return push > 1 - 1e-9;
    }

    boolean lost() {
        return danger > 1 - 1e-9;
    }
}

package am2.cinematics.ritual;

/**
 * Até quatro convidados, cada um tem sua cena. Grupos maiores conjuram em conjunto
 * para não prolongar a espera. O veterano mantém seu próprio plano no fim.
 */
final class FriendActs {
    /** Duração da cena de um amigo, e o tempo que a vista geral ainda fica depois da última. */
    static final int ACT_TICKS = FriendRole.ACT_TICKS, REST_TICKS = 66;
    /** Tempo em que quem começou segura sozinho, e a tela quase se parte, antes do primeiro amigo. */
    static final int ALONE_TICKS = 72;

    private final int[] ages;
    private final boolean firstWaits;
    private final int batch;
    private int current = -1, rest = REST_TICKS, alone;
    private boolean coming;

    /** @param firstWaits o primeiro é o veterano: a cena dele fecha a fila */
    FriendActs(int friends, boolean firstWaits) {
        this(friends, firstWaits, 0);
    }

    FriendActs(int friends, boolean firstWaits, int alone) {
        this.firstWaits = firstWaits;
        this.alone = alone;
        int others = friends - (firstWaits ? 1 : 0);
        batch = friends <= 4 ? 1 : (others + 3) / 4;
        ages = new int[friends];
        java.util.Arrays.fill(ages, -1);
    }

    /** @param giving quem está segurando o botão agora */
    void tick(boolean[] giving) {
        if (alone > 0) {
            alone--;
            coming = false;
            for (boolean one : giving) coming |= one;
            return;
        }
        coming = false;
        for (int i = 0; i < ages.length; i++) if (ages[i] >= 0) ages[i]++;
        if (current >= 0 && ages[current] >= ACT_TICKS) {
            current = -1;
            rest = 0;
        }
        if (current >= 0) return;
        int started = 0;
        for (int i = firstWaits ? 1 : 0; i < ages.length && started < batch; i++) {
            if (!giving[i] || ages[i] >= 0) continue;
            if (started++ == 0) current = i;
            ages[i] = 0;
        }
        if (started > 0) return;
        if (firstWaits && ages.length > 0 && giving[0] && ages[0] < 0) {
            current = 0;
            ages[0] = 0;
        } else rest++;
    }

    /** Ticks desde que a cena deste amigo começou, ou -1 se ainda não é a vez dele. */
    int age(int friend) {
        return ages[friend];
    }

    /** Ninguém está em cena nem na fila. */
    boolean done() {
        return !coming && current < 0 && rest >= REST_TICKS;
    }
}

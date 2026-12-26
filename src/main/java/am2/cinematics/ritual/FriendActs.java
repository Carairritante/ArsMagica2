package am2.cinematics.ritual;

/**
 * A vez de cada amigo: quem começa a ajudar entra na fila, e a câmera mostra um de cada vez
 * fazendo a pose e soltando a magia. O planeta só é vencido depois que todos apareceram.
 */
final class FriendActs {
    /** Duração da cena de um amigo, e o tempo que a vista geral ainda fica depois da última. */
    static final int ACT_TICKS = FriendRole.ACT_TICKS, REST_TICKS = 50;

    private final int[] ages;
    private final boolean firstWaits;
    private int current = -1, rest = REST_TICKS;

    /** @param firstWaits o primeiro é o veterano: a cena dele fecha a fila */
    FriendActs(int friends, boolean firstWaits) {
        this.firstWaits = firstWaits;
        ages = new int[friends];
        java.util.Arrays.fill(ages, -1);
    }

    /** @param giving quem está segurando o botão agora */
    void tick(boolean[] giving) {
        for (int i = 0; i < ages.length; i++) if (ages[i] >= 0) ages[i]++;
        if (current >= 0 && ages[current] >= ACT_TICKS) {
            current = -1;
            rest = 0;
        }
        if (current >= 0) return;
        for (int n = 0; n < ages.length; n++) {
            int i = firstWaits ? (n + 1) % ages.length : n;
            if (!giving[i] || ages[i] >= 0) continue;
            current = i;
            ages[i] = 0;
            return;
        }
        rest++;
    }

    /** Ticks desde que a cena deste amigo começou, ou -1 se ainda não é a vez dele. */
    int age(int friend) {
        return ages[friend];
    }

    /** Ninguém está em cena nem na fila. */
    boolean done() {
        return current < 0 && rest >= REST_TICKS;
    }
}

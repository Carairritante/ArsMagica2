package am2.cinematics.client;

import am2.cinematics.ritual.FriendRole;
import java.util.List;

/**
 * O desgaste da tela na disputa. Cada amigo que chega encontra menos hexágonos, e os que caíram não voltam:
 * a magia dele segura o que sobrou, sem consertar nada. Só imagem; quem decide a disputa é o servidor.
 */
final class WardCrisis {
    /** Ticks que a força do amigo leva para percorrer a tela, e quanto ela alivia antes de ceder de novo. */
    static final int REACH = 20, RELIEF = 30;
    /** A parte dos hexágonos perdida antes do primeiro amigo, a que falta quando todos já chegaram, e a de quem está só. */
    static final double FIRST = .34, LAST = .8, SOLO = .7;
    /** Tick da cena de cada um em que a tela quebra mais um pouco, com ele já à vista. */
    static final int ARRIVES = 5;
    /** Sozinho: a parte da disputa em que a tela quase se parte, até quem segura achar força para travá-la. */
    private static final double BREAKS = .2, RALLIES = .68;
    private WardCrisis() {}

    static double alone(double push) {
        return push < BREAKS || push >= RALLIES ? 0 : .93;
    }

    static boolean rallied(double push) {
        return push >= RALLIES;
    }

    /** Tick da cena de cada um em que a magia já sustenta a tela, combinado com as poses. */
    static int holds(FriendRole role) {
        switch (role) {
        case WATER: case ICE: return 54;
        case EARTH: case NATURE: return 46;
        case AIR: case LIGHTNING: return 41;
        case VETERAN: return 38;
        default: return 34;
        }
    }

    /** A parte dos hexágonos que já deve ter caído, de 0 a 1. Só cresce, porque ninguém deixa de ter chegado. */
    static double wear(List<Friends.Friend> friends, int held) {
        int all = 0, here = 0;
        for (Friends.Friend friend : friends) {
            if (friend.id == -1) continue;
            all++;
            if (friend.age >= ARRIVES) here++;
        }
        if (all == 0) return 0;
        return FIRST * SoloEffort.ease(held, 8, 66) + (LAST - FIRST) * here / all;
    }

    /** O mesmo para quem segura sozinho: perde placas até reagir, e termina com a tela que sobrou. */
    static double wear(double push) {
        return SOLO * SoloEffort.ease(push, .03, RALLIES);
    }

    /** O aperto da tela agora, de 0 a 1: pose, brilho e lascas. Este alivia; os buracos ficam. */
    static double target(List<Friends.Friend> friends, double push) {
        int waiting = 0, holding = 0, since = Integer.MAX_VALUE;
        for (Friends.Friend friend : friends) {
            if (friend.id == -1) continue;
            int age = friend.age < 0 ? -1 : friend.age - holds(friend.role);
            if (age < 0) waiting++;
            else {
                holding++;
                since = Math.min(since, age);
            }
        }
        if (waiting == 0) return 0;
        // Com menos placas, a crise seguinte é um pouco pior, e entre uma e outra ela nunca parece segura.
        double worst = since < RELIEF ? .22 : .85 + .04 * Math.min(3, holding);
        return worst * (1 - SoloEffort.ease(push, .82, 1));
    }

    /** Quem acabou de firmar a tela, ou nulo. */
    static Friends.Friend holding(List<Friends.Friend> friends) {
        for (Friends.Friend friend : friends) {
            int age = friend.age < 0 || friend.id == -1 ? -1 : friend.age - holds(friend.role);
            if (age >= 0 && age < REACH) return friend;
        }
        return null;
    }
}

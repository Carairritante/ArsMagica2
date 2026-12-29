package am2.cinematics.client;

import am2.cinematics.ritual.FriendRole;
import java.util.List;

/**
 * A tela por um fio, na disputa em grupo: racha até quase partir antes de cada amigo, e a magia dele a remenda
 * a partir do lugar em que toca. Só imagem; quem decide a disputa é o servidor.
 */
final class WardCrisis {
    /** Ticks que o remendo leva para atravessar a tela inteira, e quanto ela fica inteira antes de ceder de novo. */
    static final int MEND = 20, WHOLE = 30;
    /** Sozinho: a parte da disputa em que a tela quase se parte, até quem segura achar força para fechá-la. */
    private static final double BREAKS = .34, RALLIES = .68;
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

    /** Para onde o dano da tela vai agora, de 0 a 1. */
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
        if (waiting == 0 || since < WHOLE) return 0;
        // Cada apoio que já existe deixa a próxima crise um pouco menor, sem nunca parecer segura.
        return (.97 - .06 * Math.min(3, holding)) * (1 - SoloEffort.ease(push, .82, 1));
    }

    /** Quem está remendando a tela agora, ou nulo. */
    static Friends.Friend mending(List<Friends.Friend> friends) {
        for (Friends.Friend friend : friends) {
            int age = friend.age < 0 || friend.id == -1 ? -1 : friend.age - holds(friend.role);
            if (age >= 0 && age < MEND) return friend;
        }
        return null;
    }
}

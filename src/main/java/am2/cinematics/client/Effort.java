package am2.cinematics.client;

import am2.cinematics.network.EffortMessage;

/** O esforço contra o planeta neste cliente: segue o servidor aos poucos, sem dar saltos. */
final class Effort {
    static final class View {
        /** Quanto o planeta já cedeu, quanto falta para cair e a força do escudo agora, de 0 a 1. */
        double push, danger, grip = 1;
        /** Os amigos em cena; vazio se não há nenhum. */
        java.util.List<Friends.Friend> friends = java.util.Collections.emptyList();
        Friends cast;
        /** Fração do quadro, para os relógios dos amigos. */
        float partial;

        /** Algum amigo está dando mana agora. */
        boolean fed() {
            for (Friends.Friend friend : friends) if (friend.giving && friend.role == am2.cinematics.ritual.FriendRole.MANA) return true;
            return false;
        }

        /** Algum amigo está ajudando agora. */
        boolean helped() {
            for (Friends.Friend friend : friends) if (friend.giving) return true;
            return false;
        }
    }

    private static final double FOLLOW = 0.18;

    private final View now = new View(), before = new View(), out = new View();
    private double push, danger, grip = 1;
    final Friends friends = new Friends();

    void receive(EffortMessage message) {
        push = message.push;
        danger = message.danger;
        grip = message.held ? 1 : 0.35;
    }

    void tick() {
        before.push = now.push;
        before.danger = now.danger;
        before.grip = now.grip;
        now.push += (push - now.push) * FOLLOW;
        now.danger += (danger - now.danger) * FOLLOW;
        now.grip += (grip - now.grip) * FOLLOW;
    }

    View view(float partial) {
        out.push = before.push + (now.push - before.push) * partial;
        out.danger = before.danger + (now.danger - before.danger) * partial;
        out.grip = before.grip + (now.grip - before.grip) * partial;
        out.friends = friends.all;
        out.cast = friends;
        out.partial = partial;
        return out;
    }
}

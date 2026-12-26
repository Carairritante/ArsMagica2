package am2.cinematics.client;

import am2.cinematics.network.EffortMessage;

/** O esforço contra o planeta neste cliente: segue o servidor aos poucos, sem dar saltos. */
final class Effort {
    static final class View {
        /** Quanto o planeta já cedeu, quanto falta para cair e a força do escudo agora, de 0 a 1. */
        double push, danger, grip = 1;
        int[] helpers = new int[0];
    }

    private static final double FOLLOW = 0.18;

    private final View now = new View(), before = new View(), out = new View();
    private double push, danger, grip = 1;

    void receive(EffortMessage message) {
        push = message.push;
        danger = message.danger;
        grip = message.held ? 1 : 0.35;
        now.helpers = message.helpers;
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
        out.helpers = now.helpers;
        return out;
    }
}

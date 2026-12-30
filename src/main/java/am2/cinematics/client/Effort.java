package am2.cinematics.client;

import am2.cinematics.network.EffortMessage;
import am2.cinematics.ritual.FriendRole;
import am2.cinematics.scene.PlanetPressure;
import am2.cinematics.scene.PlanetWard;
import am2.cinematics.scene.Pose;
import am2.cinematics.scene.Scene;

/** O esforço contra o planeta neste cliente: segue o servidor aos poucos, sem dar saltos. */
final class Effort {
    static final int REACTION = FriendRole.ACT_TICKS - 26;
    // Dois ticks de carga no plano de reação antes de o mago sentir a ajuda.
    static final int RELIEF = REACTION + 2;

    static final class View {
        /** Quanto o planeta já cedeu, quanto falta para cair e a força do escudo agora, de 0 a 1. */
        double push, danger, grip = 1, support, pulse;
        /** Quanto quem segura se volta para o amigo que chegou, de -1 a 1 (o lado dele). */
        double beside;
        final WardStress stress = new WardStress();
        /** Os amigos que ajudam; vazio se não há nenhum. O veterano, que só observa, não conta. */
        java.util.List<Friends.Friend> friends = java.util.Collections.emptyList();
        Friends cast;
        /** Fração do quadro, para os relógios dos amigos. */
        float partial;

        double wave(Scene scene, double time, double anim) {
            if (scene.sustain < 0 || time < scene.sustain || !friends.isEmpty()) return 0;
            return PlanetPressure.wave(anim - time, time - scene.sustain);
        }

        void follow(View previous, double targetPush, double targetDanger, double targetGrip) {
            follow(previous, targetPush, targetDanger, targetGrip, 0, 0);
        }

        void follow(View previous, double targetPush, double targetDanger, double targetGrip, double crisis, double wear) {
            push = previous.push + (targetPush - previous.push) * FOLLOW;
            danger = previous.danger + (targetDanger - previous.danger) * FOLLOW;
            grip = previous.grip + (targetGrip - previous.grip) * (targetGrip < previous.grip ? .35 : FOLLOW);
            stress.follow(previous.stress, grip, danger, support, crisis, wear);
        }

        void interpolate(View a, View b, double u) {
            stress.interpolate(a.stress, b.stress, u);
            push = a.push + (b.push - a.push) * u;
            danger = a.danger + (b.danger - a.danger) * u;
            grip = a.grip + (b.grip - a.grip) * u;
        }

        /** Corpo e efeitos amostram o mesmo instante, inclusive enquanto a cena está parada. */
        Pose.Key body(Scene scene, double time, double anim, Pose.Key out) {
            if (!Pose.sample(scene.pose, time, out)) return null;
            double held = anim - time, released = time - scene.sustain;
            if (scene.sustain < 0 || released < 0) return out;
            if (friends.isEmpty() && released > SoloEffort.LAUNCH - 13 && released < SoloEffort.LAUNCH
                    && SoloEffort.launchScene(scene)) SoloEffort.launch(out, released);
            if (held <= 0 || released >= 9) return out;
            if (PlanetPressure.planted(out)) {
                double wave = wave(scene, time, anim);
                // Por um fio, ele cede como se estivesse perdendo, com a ajuda que já tem ou não.
                double crisis = stress.crisis;
                PlanetPressure.apply(out, held, released, Math.max(danger, .95 * crisis), grip, push * (1 - .8 * crisis),
                        support * (1 - crisis), pulse, wave);
                // O tronco se volta para quem acabou de chegar com a ajuda.
                out.chestYaw += 8 * beside;
                out.hipYaw += 4 * beside;
                out.headYaw += 24 * beside;
                if (friends.isEmpty()) SoloEffort.brace(out, held, released, danger, grip, wave);
            } else if (released == 0) {
                // Roteiros locais anteriores, sem alvos para as solas.
                double ramp = Math.max(0, Math.min(1, held / 20)), breath = Math.sin(anim * 0.13) + 0.5 * Math.sin(anim * 0.31 + 1);
                double weight = 1 + ramp * (0.10 * breath + 0.55 * danger - 0.45 * push);
                out.waist *= weight;
                for (double[] leg : new double[][] { out.rightLeg, out.leftLeg }) {
                    leg[Pose.X] *= weight;
                    leg[Pose.KNEE] *= weight;
                }
                out.right[Pose.ELBOW] *= weight;
                out.left[Pose.ELBOW] *= weight;
                out.tremor *= 1 + 1.5 * danger;
            }
            return out;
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
    private boolean released;
    /** Ticks desde que quem segura sozinho conseguiu travar a tela, ou -1; e ticks da disputa. */
    private int rally = -1, held;
    final Friends friends = new Friends();

    void receive(EffortMessage message) {
        released = message.released;
        push = message.push;
        danger = message.danger;
        // Antes do primeiro comando existe uma janela de graça. Evitar uma falsa falha.
        grip = message.held || (push == 0 && danger == 0) ? 1 : .35;
    }

    void tick() {
        double support = 0, pulse = 0;
        for (Friends.Friend friend : friends.helpers) {
            if (!friend.giving || friend.age < RELIEF) continue;
            support = 1;
            if (friend.age < FriendRole.ACT_TICKS - 4) pulse = 1;
        }
        boolean solo = friends.helpers.isEmpty();
        rally = solo && WardCrisis.rallied(push) ? rally + 1 : -1;
        if (rally >= 0 && rally < WardCrisis.REACH) pulse = 1;
        before.support = now.support;
        before.pulse = now.pulse;
        now.support += (support - now.support) * FOLLOW;
        now.pulse += (pulse - now.pulse) * FOLLOW;
        before.stress.interpolate(now.stress, now.stress, 1);
        before.push = now.push;
        before.danger = now.danger;
        before.grip = now.grip;
        now.follow(before, push, danger, grip, solo ? WardCrisis.alone(push) : WardCrisis.target(friends.helpers, push),
                solo ? WardCrisis.wear(push) : WardCrisis.wear(friends.helpers, held++));
    }

    View view(float partial) {
        // Depois da vitória os valores param de receber ticks. Não repetir a última interpolação.
        float frame = partial;
        if (released) partial = 1;
        out.interpolate(before, now, partial);
        out.support = before.support + (now.support - before.support) * partial;
        out.pulse = before.pulse + (now.pulse - before.pulse) * partial;
        out.friends = friends.helpers;
        out.cast = friends;
        out.partial = frame;
        out.beside = friends.beside(frame);
        Friends.Friend holding = WardCrisis.holding(friends.helpers);
        out.stress.hold = holding == null ? -1 : (holding.at(frame) - WardCrisis.holds(holding.role)) / WardCrisis.REACH;
        if (holding != null) {
            out.stress.holdX = holding.mark[0];
            out.stress.holdZ = holding.mark[1];
        } else if (rally >= 0 && rally < WardCrisis.REACH) {
            out.stress.hold = (rally + frame) / WardCrisis.REACH;
            out.stress.holdX = 0;
            out.stress.holdZ = PlanetWard.HOLDER;
        }
        return out;
    }
}

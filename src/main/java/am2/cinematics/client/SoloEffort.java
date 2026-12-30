package am2.cinematics.client;

import am2.cinematics.scene.PlanetPressure;
import am2.cinematics.scene.Pose;
import am2.cinematics.scene.Scene;

/** Disputa sem aliados. O relógio da sustentação para quando o roteiro volta a avançar. */
final class SoloEffort {
    // Ticks depois da sustentação. No roteiro original, extensão no 433 e corte de câmera no 437.
    static final int LAUNCH = 31;
    private SoloEffort() {}

    static double ease(double x, double from, double to) {
        double u = Math.max(0, Math.min(1, (x - from) / (to - from)));
        return u * u * (3 - 2 * u);
    }

    static double strain(double held, double danger, double grip, double wave) {
        double load = .16 + .24 * ease(held, 15, 155) + .48 * danger
                + .32 * PlanetPressure.slip(grip) + .30 * wave;
        return ease(held, 0, 12) * Math.min(1, load);
    }

    /** Alterar a pelve antes da solução das duas pernas. O tremor é local, não depende do FPS. */
    static void brace(Pose.Key k, double held, double released, double danger, double grip, double wave) {
        double t = held + released;
        double strength = strain(held, danger, grip, wave) * (1 - ease(released, 0, 9));
        if (strength <= 0) return;
        double right = Math.sin(1.57 * t) + .35 * Math.sin(2.21 * t);
        double left = Math.sin(1.83 * t + 1.2) + .29 * Math.sin(2.43 * t);
        double give = strength * (.35 + .56 * danger + .30 * wave);
        // Os alvos das solas são fixos. Limitar a descida antes de atingir o limite da IK.
        k.rootDrop += Math.min(Math.max(0, 7.35 - k.rootDrop), give * (1 + .08 * right));
        k.hipYaw += 2.8 * give;
        k.waist += 3.6 * give;
        k.chestRoll += strength * (.7 * left - .32 * right);
        k.right[Pose.ELBOW] += strength * (2.4 * right - .7 * left);
        k.left[Pose.ELBOW] += strength * 3.1 * left;
        k.right[Pose.Z] += strength * 1.55 * Math.sin(t * 1.57 - .7);
        k.left[Pose.Z] -= strength * 1.85 * Math.sin(t * 1.83 + .4);
    }

    // Cenas antigas e cortes com o veterano não têm esta sequência de chaves.
    static boolean launchScene(Scene scene) {
        if (scene.sustain < 0 || scene.stand == null || !scene.second.isEmpty()) return false;
        int at = scene.sustain + LAUNCH;
        boolean extended = false;
        for (Pose.Key key : scene.pose) {
            if (key.t == at) extended = PlanetPressure.planted(key);
            if (key.t == at + 3) return extended && PlanetPressure.planted(key);
        }
        return false;
    }

    /** A base comprime primeiro. O peito e as palmas ficam atrás até a extensão do roteiro. */
    static void launch(Pose.Key k, double released) {
        double t = released - LAUNCH;
        if (t <= -13 || t >= 0 || !PlanetPressure.planted(k)) return;
        double legs = ease(t, -13, -7) * (1 - ease(t, -5, -2));
        double chest = ease(t, -11, -6) * (1 - ease(t, -4, -1));
        double hands = ease(t, -10, -5) * (1 - ease(t, -2, 0));
        k.rootDrop += .72 * legs;
        k.hipYaw += 3.5 * legs;
        k.waist += 5 * chest;
        k.chestYaw -= 4 * chest;
        k.right[Pose.ELBOW] -= 7 * hands;
        k.left[Pose.ELBOW] -= 10 * hands;
        k.tremor *= 1 - ease(t, -8, -4);
    }

    /** Entre estes ticks da sustentação solo, a câmera é o que o planeta vê: o rosto de quem segura. */
    static final int FACE = 86, FACE_END = 120;

    /** De cima, porque ele olha para o alto: de baixo só se vê o queixo. Segue o pescoço, e não a origem do jogador. */
    static void closeUp(Scene.Sample camera, double age, double[] stand, double[] neck, double danger) {
        double u = ease(age, FACE, FACE_END);
        double near = 1 - .1 * u - .05 * danger;
        camera.look[0] = stand[0] + neck[0];
        camera.look[1] = stand[1] + neck[1] + .2;
        camera.look[2] = stand[2] + neck[2];
        camera.pos[0] = camera.look[0] + (-1.15 + .8 * u) * near;
        camera.pos[1] = camera.look[1] + (1.3 + .15 * u) * near;
        camera.pos[2] = camera.look[2] + 2 * near;
        camera.fov = 52 - 4 * u;
        camera.roll = -3 + 5 * u;
    }

    /** Abrir espaço para a batida apenas na camada contínua do escudo. */
    static float holdGain(int age, boolean solo) {
        if (!solo || age < PlanetPressure.FIRST - 5) return .16F;
        int phase = (age - PlanetPressure.FIRST + 5) % PlanetPressure.PERIOD;
        double hush = ease(phase, 0, 3) * (1 - ease(phase, 5, 10));
        return (float) (.16 * (1 - hush));
    }

    /** Intensidade para o chão e os antebraços. A carga não salta ao passar da pausa para o roteiro. */
    static double energy(double held, double released, double danger, double grip, double wave) {
        double hold = strain(held, danger, grip, wave) * (1 - ease(released, 0, 9));
        double charge = ease(released, LAUNCH - 13, LAUNCH - 6);
        return Math.max(hold, charge * (1 - ease(released, LAUNCH, LAUNCH + 4)));
    }

    /** Lascas nos dois flancos. Após o impulso seguem em arco, sem tocar no mundo. */
    static void shard(double[] p, int i, double clock, double strength, double released) {
        double sign = (i & 1) == 0 ? 1 : -1;
        double phase = i * 2.4;
        double t = Math.max(0, released - LAUNCH);
        double origin = clock - t;
        double radius = .66 + .11 * (i % 5) + .08 * Math.sin(phase + origin * .16);
        p[0] = sign * (radius + t * (.16 + .02 * (i % 3)));
        p[1] = .07 + (t > 0 ? 1 : strength) * (.54 + .29 * Math.sin(phase + origin * .18) + .13 * (i % 4))
                + t * (.26 + .035 * (i % 4) - .018 * t);
        p[2] = .52 * Math.cos(phase) + .16 * Math.sin(origin * .13 + phase) + .06 * t * Math.cos(phase);
    }

    /** A frente de mana sai do cotovelo, passa pela palma e escapa para fora da silhueta. */
    static void stream(double[] out, double[] elbow, double[] palm, int side, double u,
            double clock, double strength, double burst) {
        double sign = side == 0 ? 1 : -1;
        double along = ease(u, 0, .55);
        double run = ease(u, .47, 1);
        double curl = Math.sin(u * Math.PI) * (.07 + .065 * strength);
        double spin = u * 6.28 - clock * .47 + side * 2;
        for (int n = 0; n < 3; n++) out[n] = elbow[n] + along * (palm[n] - elbow[n]);
        out[0] += sign * (run * (.24 + .31 * strength + .67 * burst) + curl * (1 + .55 * Math.cos(spin)));
        out[1] += run * (.17 + .34 * strength + .68 * burst);
        out[2] += curl * Math.sin(spin) + .18 * run;
    }
}

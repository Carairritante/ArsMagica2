package am2.cinematics.scene;

import am2.cinematics.ritual.FriendRole;
import java.util.List;

/** Corte do veterano em blocos locais. Sem relógio próprio para permitir saltos e repetição. */
public final class PlanetCut {
    public static final double TILT = 16;
    public static final double CONTACT = .35;
    private static final double SIN = Math.sin(Math.toRadians(TILT)), COS = Math.cos(Math.toRadians(TILT));
    private static final double ARC = .14;

    private PlanetCut() {}

    /** O tick do golpe: antes dele o ator só junta mana, com a onda ainda fechada. */
    public static int release(Scene.Actor slash) {
        int at = slash.keys.get(0).t;
        for (Scene.ActorKey k : slash.keys) {
            if (k.open > 0) break;
            at = k.t;
        }
        return at;
    }

    public static void origin(List<Pose.Key> second, int release, double[] out) {
        Pose.Key pose = new Pose.Key();
        if (Pose.sample(second, release, pose)) Pose.hand(pose, true, out);
        else {
            out[0] = out[2] = 0;
            out[1] = 1.4;
        }
        out[0] += FriendRole.MARKS[0][0];
        out[2] += FriendRole.MARKS[0][1];
    }

    /** Projeção das duas últimas posições da palma no plano do disparo, em frações da tela. */
    public static double[] stroke(Scene scene, int release, double aspect) {
        Scene.Sample camera = new Scene.Sample();
        scene.sample(release, camera);
        double x = camera.look[0] - camera.pos[0], y = camera.look[1] - camera.pos[1], z = camera.look[2] - camera.pos[2];
        double flat = Math.hypot(x, z), length = Math.hypot(flat, y);
        if (flat < .001 || aspect <= 0) return null;
        double lens = .5 / Math.tan(Math.toRadians(camera.fov / 2));
        double[] line = new double[4], p = new double[3];
        for (int i = 0; i < 2; i++) {
            origin(scene.second, release - 1 + i, p);
            for (int n = 0; n < 3; n++) p[n] -= camera.pos[n];
            double forward = (x * p[0] + z * p[2]) / flat;
            double depth = (forward * flat + y * p[1]) / length;
            if (depth <= .05) return null;
            line[2 * i] = .5 + lens * (z * p[0] - x * p[2]) / (flat * depth * aspect);
            line[2 * i + 1] = .5 - lens * (flat * p[1] - y * forward) / (length * depth);
        }
        return Math.hypot(line[2] - line[0], line[3] - line[1]) < .02 ? null : line;
    }

    private static double wrap(double open) {
        return Math.max(0, (open - CONTACT) / (1 - CONTACT));
    }

    /** Meia abertura angular atingida pela onda, em radianos. */
    public static double span(double open) {
        return ARC + (Math.PI - ARC) * wrap(open);
    }

    public static double width(double radius, double open) {
        double peak = radius * .028;
        return open < CONTACT ? .06 + (peak - .06) * open / CONTACT : peak * (1 - .56 * wrap(open));
    }

    /** O arco começa na palma e chega tangente à superfície, sem trocar de centro ou largura no contato. */
    public static double[][] wave(double[] start, double[] center, double radius, double open) {
        double fly = Math.min(1, open / CONTACT), run = wrap(open);
        int steps = run > 0 ? 96 : 40;
        double[][] line = new double[steps + 1][3];
        double r = radius * 1.012;
        double span = span(open);
        for (int i = 0; i <= steps; i++) {
            double u = 2.0 * i / steps - 1, a = span * u;
            double down = r * Math.cos(a);
            double[] p = line[i];
            p[0] = start[0] + (center[0] - SIN * down - start[0]) * fly;
            p[1] = start[1] + (center[1] - COS * down - start[1]) * fly;
            p[2] = start[2] + (center[2] + r * Math.sin(a) - start[2]) * fly;
            // A ponta da mão abre um leque curto antes da onda ganhar escala.
            p[2] += .45 * u * (1 - fly);
        }
        return line;
    }
}

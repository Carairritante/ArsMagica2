package am2.cinematics.scene;

/** Camada visual da disputa. Aplicar uma vez sobre a pose recém-amostrada, nunca sobre o quadro anterior. */
public final class PlanetPressure {
    private PlanetPressure() {}

    public static boolean planted(Pose.Key k) {
        return k != null && k.rightFoot.plant == 1 && k.leftFoot.plant == 1;
    }

    public static final int FIRST = 30, PERIOD = 44;

    public static boolean impact(int tick) {
        return tick >= FIRST && (tick - FIRST) % PERIOD == 0;
    }

    public static double wave(double held, double released) {
        return wave(held) * (1 - Scene.Ease.IN_OUT.at(released / 9, null));
    }

    /** Pulso visual de Orathion. Três ticks de pressão máxima, depois a carga se dissipa. */
    public static double wave(double held) {
        if (held < FIRST - 4) return 0;
        double phase = (held - FIRST + 4) % PERIOD;
        return Scene.Ease.IN_OUT.at(phase / 4, null) * (1 - Scene.Ease.IN_OUT.at((phase - 7) / 11, null));
    }

    public static double slip(double grip) {
        return Scene.Ease.IN_OUT.at((1 - grip) / .65, null);
    }

    public static void apply(Pose.Key k, double held, double released, double danger, double grip,
            double push, double support, double pulse) {
        apply(k, held, released, danger, grip, push, support, pulse, 0);
    }

    public static void apply(Pose.Key k, double held, double released, double danger, double grip,
            double push, double support, double pulse, double wave) {
        // O tempo da cena para, mas a respiração continua. Ao soltar, devolver a pose ao roteiro em nove ticks.
        double age = held + released;
        double mix = Scene.Ease.IN_OUT.at(held / 10, null) * (1 - Scene.Ease.IN_OUT.at(released / 9, null));
        double slip = slip(grip);
        double load = Math.min(1.23, .78 * danger + .64 * slip + .48 * wave - .45 * push - .32 * support - .55 * pulse);
        double breath = Math.sin(age * .16);
        double shake = Math.sin(age * 1.37) * (.35 + .65 * danger);
        k.rootDrop += mix * (1.85 * load + .15 * breath + .055 * shake);
        k.move[0] -= mix * .042 * slip;
        k.move[2] -= mix * .045 * load;
        k.hipYaw += mix * 3 * load;
        k.waist += mix * (12 * load + 1.8 * Math.sin(age * .16 - .35));
        k.chestRoll += mix * (4 * load + 9 * slip + .65 * shake);
        k.chestYaw -= mix * 5 * load;
        k.head += mix * (10 * load + 1.25 * Math.sin(age * .16 - .65));
        k.right[Pose.ELBOW] -= mix * (21 * load + 1.8 * shake);
        // A mão esquerda perde altura e o braço direito tenta manter a coluna.
        k.left[Pose.X] += mix * (19 * slip + 5 * wave);
        k.left[Pose.ELBOW] -= mix * (13 * load + 23 * slip - shake);
        k.tremor *= 1 + mix * danger * .6;
    }

    /** Depois do perfil, mostrar o rosto e as duas mãos acima dos ombros por dois segundos. */
    public static void brace(Scene.Sample camera, double held) {
        double u = Scene.Ease.IN_OUT.at((held - 92) / 40, null);
        camera.pos[0] = -1.78 + .44 * u;
        camera.pos[1] = .45 + .1 * u;
        camera.pos[2] = -24.58 - .15 * u;
        camera.look[0] = 0;
        camera.look[1] = .85;
        camera.look[2] = -27.65;
        camera.fov = 56 - 2 * u;
        camera.roll = 0;
    }

    /** A origem da coluna acompanha o ponto entre as palmas, inclusive no recuo lateral. */
    public static void center(Pose.Key k, double[] out) {
        double[] left = new double[3];
        Pose.hand(k, true, out);
        Pose.hand(k, false, left);
        for (int n = 0; n < 3; n++) out[n] = (out[n] + left[n]) * .5;
    }

    /** Enquadra o mago em primeiro plano e o aliado do outro lado da coluna. */
    public static void reaction(Scene.Sample camera, double[] stand, double[] mark) {
        double x = mark[0] - stand[0], z = mark[1] - stand[2], distance = Math.hypot(x, z);
        if (distance < .01) return;
        x /= distance;
        z /= distance;
        double side = x < 0 ? -1 : 1;
        camera.pos[0] = stand[0] - 3.15 * x + side * 1.9 * z;
        camera.pos[1] = stand[1] + .59;
        camera.pos[2] = stand[2] - 3.15 * z - side * 1.9 * x;
        camera.look[0] = stand[0] + .7 * x + side * .48 * z;
        camera.look[1] = stand[1] + .86;
        camera.look[2] = stand[2] + .7 * z - side * .48 * x;
        camera.fov = 51;
        camera.roll = 0;
    }
}

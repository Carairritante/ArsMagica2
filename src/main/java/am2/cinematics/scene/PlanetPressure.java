package am2.cinematics.scene;

/** Camada visual da disputa. Aplicar uma vez sobre a pose recém-amostrada, nunca sobre o quadro anterior. */
public final class PlanetPressure {
    private PlanetPressure() {}

    public static boolean planted(Pose.Key k) {
        return k != null && k.rightFoot.plant == 1 && k.leftFoot.plant == 1;
    }

    public static void apply(Pose.Key k, double held, double released, double danger, double grip,
            double push, double support, double pulse) {
        // O tempo da cena para, mas a respiração continua. Ao soltar, devolver a pose ao roteiro em nove ticks.
        double age = held + released;
        double mix = Scene.Ease.IN_OUT.at(held / 10, null) * (1 - Scene.Ease.IN_OUT.at(released / 9, null));
        double load = danger + .24 * (1 - grip) - .45 * push - .32 * support - .38 * pulse;
        double breath = Math.sin(age * .16);
        double shake = Math.sin(age * 1.37) * (.35 + .65 * danger);
        k.rootDrop += mix * (1.85 * load + .15 * breath + .055 * shake);
        k.move[2] -= mix * .045 * load;
        k.hipYaw += mix * 3 * load;
        k.waist += mix * (12 * load + 1.8 * Math.sin(age * .16 - .35));
        k.chestRoll += mix * (4 * load + .65 * shake);
        k.chestYaw -= mix * 5 * load;
        k.head += mix * (10 * load + 1.25 * Math.sin(age * .16 - .65));
        k.right[Pose.ELBOW] -= mix * (21 * load + 1.8 * shake);
        k.left[Pose.ELBOW] -= mix * (13 * load - shake);
        k.tremor *= 1 + mix * danger * .6;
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

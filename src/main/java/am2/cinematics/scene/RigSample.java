package am2.cinematics.scene;

/** Pontos da pose roteirizada em blocos locais. Não lê estado de renderização. */
public final class RigSample {
    public static final int HIP = 0, NECK = 1, SHOULDER = 2, ELBOW = 3, HAND = 4,
            THIGH = 5, KNEE = 6, FOOT = 7, LEFT = 6, CENTER = 14;
    public final double[][] points = new double[CENTER + 1][3];
    private final double[] tmp = new double[3];

    public void sample(Pose.Key k) {
        torso(k, HIP, 0, Pose.HIP, 0);
        torso(k, NECK, 0, 0, 0);
        side(k, 0, 1, k.right, k.rightLeg);
        side(k, LEFT, -1, k.left, k.leftLeg);
        // Estimativa visual. Metade da massa no tronco, um quarto nas duas pernas,
        // um oitavo nos braços e outro na região da cabeça.
        for (int i = 0; i < 3; i++) {
            points[CENTER][i] = (2 * points[HIP][i] + 3 * points[NECK][i]
                    + points[KNEE][i] + points[KNEE + LEFT][i]
                    + .5 * (points[ELBOW][i] + points[ELBOW + LEFT][i])) / 8;
        }
    }

    private void torso(Pose.Key k, int index, double x, double y, double z) {
        Pose.fromTorso(k, x, y, z, points[index]);
        Pose.carry(k, points[index]);
    }

    private void side(Pose.Key k, int offset, int sign, double[] arm, double[] leg) {
        double w = k.weight;
        boolean right = offset == 0;
        torso(k, SHOULDER + offset, -sign * 5, 2, 0);
        tmp[0] = -sign;
        tmp[1] = 4;
        tmp[2] = 0;
        Pose.rotateX(tmp, arm[Pose.X] * w + (right ? Pose.HOLDING_X * (1 - w) : 0));
        Pose.rotateY(tmp, arm[Pose.Y] * w);
        Pose.rotateZ(tmp, arm[Pose.Z] * w);
        torso(k, ELBOW + offset, tmp[0] - sign * 5, tmp[1] + 2, tmp[2]);
        Pose.hand(k, right, points[HAND + offset]);

        double hipY = Pose.HIP + Pose.drop(k);
        for (int joint = THIGH; joint <= FOOT; joint++) {
            tmp[0] = tmp[2] = 0;
            tmp[1] = joint == FOOT ? Pose.HALF_LEG : 0;
            Pose.rotateX(tmp, leg[Pose.KNEE] * w);
            if (joint != THIGH) tmp[1] += Pose.HALF_LEG;
            Pose.rotateX(tmp, leg[Pose.X] * w);
            Pose.rotateZ(tmp, sign * leg[Pose.SPREAD] * w);
            double[] out = points[joint + offset];
            Pose.toLocal(tmp[0] - sign * 1.9, tmp[1] + hipY, tmp[2], out);
            Pose.carry(k, out);
        }
    }
}

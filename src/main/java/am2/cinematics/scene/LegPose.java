package am2.cinematics.scene;

/** Duas barras de mesmo comprimento. Usado tanto no desenho quanto na inspeção do rig. */
public final class LegPose {
    private static final double MAX_KNEE = 145;
    private final double[] local = new double[3];
    public double hipX, pitch, spread, knee;

    /** Ângulos finais em graus com abertura já orientada para o lado correto. */
    public void solve(Pose.Key k, boolean right) {
        int side = right ? 1 : -1;
        hipX = -side * 1.9;
        double[] leg = right ? k.rightLeg : k.leftLeg;
        pitch = leg[Pose.X] * k.weight;
        spread = side * leg[Pose.SPREAD] * k.weight;
        knee = leg[Pose.KNEE] * k.weight;
        Pose.Foot foot = right ? k.rightFoot : k.leftFoot;
        double blend = k.weight * foot.plant;
        if (blend <= 0) return;

        Pose.toPelvis(k, foot.target, local);
        double x = local[0] - hipX, y = local[1], z = local[2];
        double radius = Math.hypot(x, y);
        double length = Math.hypot(radius, z);
        // Sem esticar a malha ou dobrar o joelho sobre si mesmo quando o alvo sai do alcance.
        double bend = Math.min(MAX_KNEE, 2 * Math.toDegrees(Math.acos(Math.min(1, length / (2 * Pose.HALF_LEG)))));
        double goal = Math.toDegrees(Math.atan2(z, radius)) - bend * .5;
        pitch += (goal - pitch) * blend;
        spread += (Math.toDegrees(Math.atan2(-x, y)) - spread) * blend;
        knee += (bend - knee) * blend;
    }

    /** Ponto na perna antes da rotação e do deslocamento globais. */
    void point(Pose.Key k, boolean thigh, boolean foot, double[] out) {
        out[0] = out[2] = 0;
        out[1] = foot ? Pose.HALF_LEG : 0;
        Pose.rotateX(out, knee);
        if (!thigh) out[1] += Pose.HALF_LEG;
        Pose.rotateX(out, pitch);
        Pose.rotateZ(out, spread);
        out[0] += hipX;
        if (k.hipYaw != 0) Pose.rotateY(out, k.hipYaw * k.weight);
        Pose.toLocal(out[0], out[1] + Pose.HIP + Pose.drop(k), out[2], out);
        Pose.carry(k, out);
    }
}

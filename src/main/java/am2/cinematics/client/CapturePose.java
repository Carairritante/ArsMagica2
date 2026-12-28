package am2.cinematics.client;

import am2.cinematics.scene.Pose;
import java.util.Arrays;
import java.util.List;

/** Reações à Mão do Colosso. O tempo zero é o contato confirmado pelo servidor. */
final class CapturePose {
    private CapturePose() {}

    private static Pose.Key key(int tick, double lean, double roll, double turn, double waist,
            double head, double headYaw, double chestYaw, double chestRoll,
            double[] right, double[] left, double[] rightLeg, double[] leftLeg) {
        Pose.Key k = new Pose.Key();
        k.t = tick;
        k.weight = 1;
        k.lean = lean;
        k.roll = roll;
        k.turn = turn;
        k.waist = waist;
        k.head = head;
        k.headYaw = headYaw;
        k.chestYaw = chestYaw;
        k.chestRoll = chestRoll;
        System.arraycopy(right, 0, k.right, 0, 4);
        System.arraycopy(left, 0, k.left, 0, 4);
        System.arraycopy(rightLeg, 0, k.rightLeg, 0, 3);
        System.arraycopy(leftLeg, 0, k.leftLeg, 0, 3);
        return k;
    }

    private static double[] arm(int x, int y, int z, int elbow) {
        return new double[]{x, y, z, elbow};
    }

    private static double[] leg(int x, int spread, int knee) {
        return new double[]{x, spread, knee};
    }

    // Firma o tronco e tenta abrir a mão por um lado de cada vez.
    private static final List<Pose.Key> VETERAN = Arrays.asList(
            key(0, 8, 11, -8, 26, 0, 5, -16, 6,
                    arm(-11, 5, 32, -85), arm(-40, -7, -18, -65), leg(-54, 9, 73), leg(-6, 7, 45)),
            key(1, 10, 13, -11, 33, 16, 5, -19, 8,
                    arm(-9, 7, 35, -94), arm(-46, -9, -19, -68), leg(-70, 10, 92), leg(-6, 7, 54)),
            key(4, 10, 13, -11, 33, 16, 5, -19, 8,
                    arm(-9, 7, 35, -94), arm(-46, -9, -19, -68), leg(-70, 10, 92), leg(-6, 7, 54)),
            key(10, 5, -10, 6, 14, -18, -22, 17, -6,
                    arm(-27, -17, 18, -95), arm(-6, 19, -30, -80), leg(-22, 6, 50), leg(-56, 11, 79)),
            key(16, 11, -5, 2, 18, 2, -9, 10, 0,
                    arm(-15, 6, 29, -106), arm(-29, 9, -18, -92), leg(-36, 9, 58), leg(-52, 11, 81)),
            key(23, -14, -12, -13, 5, -25, 20, -21, 0,
                    arm(-124, -3, 36, -11), arm(-44, 2, -24, -76), leg(-55, 12, 73), leg(-9, 9, 33)),
            key(29, -18, -16, -17, 7, -20, 28, -28, 0,
                    arm(-132, -8, 42, -14), arm(-35, 4, -27, -74), leg(-62, 13, 92), leg(-12, 6, 33)),
            key(36, 10, 13, -11, 33, 16, 5, -19, 8,
                    arm(-9, 7, 35, -94), arm(-46, -9, -19, -68), leg(-70, 10, 92), leg(-6, 7, 54)),
            key(41, 5, -10, 6, 14, -18, -22, 17, -6,
                    arm(-27, -17, 18, -95), arm(-6, 19, -30, -80), leg(-22, 6, 50), leg(-56, 11, 79)),
            key(49, -18, 12, 18, 3, -33, -14, 23, 0,
                    arm(-27, 0, 26, -84), arm(-117, 8, -42, -16), leg(-9, 8, 33), leg(-54, 10, 80)),
            key(55, -12, 9, 12, 7, -28, -13, 19, 0,
                    arm(-36, 2, 29, -77), arm(-130, 4, -30, -12), leg(-16, 8, 36), leg(-49, 6, 72)),
            key(61, 5, -10, 6, 14, -18, -22, 17, -6,
                    arm(-27, -17, 18, -95), arm(-6, 19, -30, -80), leg(-22, 6, 50), leg(-56, 11, 79)),
            key(68, 10, 13, -11, 33, 16, 5, -19, 8,
                    arm(-9, 7, 35, -94), arm(-46, -9, -19, -68), leg(-70, 10, 92), leg(-6, 7, 54)),
            key(70, 18, 11, -6, 22, 5, 8, -4, 4,
                    arm(-8, 6, 59, -56), arm(-40, 2, -48, -38), leg(-62, 8, 82), leg(-12, 7, 53)));

    // Recua e perde o equilíbrio. Os joelhos alternam sem acompanhar os braços em espelho.
    private static final List<Pose.Key> NOVICE = Arrays.asList(
            key(0, -19, 14, -12, 7, -8, 15, -16, 0,
                    arm(-28, 5, 78, -35), arm(-57, 1, -74, -35), leg(-47, 8, 84), leg(22, 10, 14)),
            key(3, -19, 14, -12, 7, -8, 15, -16, 0,
                    arm(-28, 5, 78, -35), arm(-57, 1, -74, -35), leg(-47, 8, 84), leg(22, 10, 14)),
            key(9, -12, -35, 28, 17, -15, -18, 17, 0,
                    arm(28, 4, 84, -27), arm(-147, 4, -44, -25), leg(9, 5, 33), leg(-79, 12, 99)),
            key(15, 9, 21, -14, 27, -8, 13, -10, 0,
                    arm(-66, 5, 52, -86), arm(-14, 7, -64, -44), leg(-76, 12, 95), leg(16, 11, 33)),
            key(22, -17, -13, 10, 10, -36, -11, 18, -4,
                    arm(-148, 2, 16, -19), arm(-27, 0, -26, -76), leg(-10, 4, 33), leg(-42, 7, 78)),
            key(28, 13, 31, -34, 25, 5, -10, -29, 0,
                    arm(-44, 2, 91, -65), arm(19, 3, -45, -54), leg(-87, 8, 95), leg(6, 10, 31)),
            key(36, -19, 14, -12, 7, -8, 15, -16, 0,
                    arm(-28, 5, 78, -35), arm(-57, 1, -74, -35), leg(-47, 8, 84), leg(22, 10, 14)),
            key(44, -8, -22, 32, 15, -39, -17, 27, 0,
                    arm(20, 5, 64, -28), arm(-146, 9, -30, -24), leg(18, 7, 18), leg(-79, 13, 84)),
            key(50, 27, -13, 7, 24, 18, -9, 13, 0,
                    arm(-6, 2, 42, -72), arm(-31, 14, -39, -83), leg(-67, 15, 90), leg(-33, 6, 75)),
            key(55, 31, -11, 14, 23, 21, -12, 24, 0,
                    arm(-14, 1, 31, -69), arm(-41, 11, -46, -78), leg(-54, 9, 85), leg(-37, 7, 85)),
            key(63, -26, 23, -22, 7, -31, 1, -20, 0,
                    arm(-158, 8, 38, -12), arm(-88, -5, -60, -31), leg(-78, 13, 88), leg(19, 7, 34)),
            key(70, 10, 13, -11, 33, 16, 5, -19, 8,
                    arm(-9, 7, 35, -94), arm(-46, -9, -19, -68), leg(-70, 10, 92), leg(-6, 7, 54)));

    static void sample(boolean veteran, double age, Pose.Key out) {
        Pose.sample(veteran ? VETERAN : NOVICE, age, out);
        // Compensa a descida automática das pernas. No ar, o apoio é a cintura.
        Pose.anchorHip(out, 0, .71, 0);
    }
}

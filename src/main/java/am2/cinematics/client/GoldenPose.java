package am2.cinematics.client;

import am2.cinematics.scene.Pose;
import am2.spell.arsenal.ArsenalRules;
import java.util.Arrays;
import java.util.List;

/** Upper body in player model degrees. Legs, root motion and flight stay with the game. */
public final class GoldenPose {
    private GoldenPose() {}

    private static Pose.Key key(int tick, double weight, double waist, double yaw, double roll, double head,
                                double rx, double ry, double rz, double re, double lx, double ly, double lz, double le) {
        Pose.Key k = new Pose.Key();
        k.t = tick;
        k.weight = weight;
        k.waist = waist;
        k.chestYaw = yaw;
        k.chestRoll = roll;
        k.head = head;
        k.right[0] = rx; k.right[1] = ry; k.right[2] = rz; k.right[3] = re;
        k.left[0] = lx; k.left[1] = ly; k.left[2] = lz; k.left[3] = le;
        return k;
    }

    private static Pose.Key rest(int t) {
        return key(t, 0, 0, 0, 0, 0, -18, 0, 0, 0, 0, 0, 0, 0);
    }

    // Draw in, open the left shoulder, then unfold the commanding arm. No second lift.
    private static final List<Pose.Key> GATES = Arrays.asList(
            rest(0),
            key(6, .82, 12, -9, 4, 8, 10, 8, 20, -86, -16, -4, -13, -49),
            key(18, 1, -3, 8, -4, -9, -28, 8, 34, -56, -15, -10, -62, -24),
            key(39, 1, -7, 5, -2, -10, -13, 14, 71, -18, -9, -14, -82, -12),
            key(95, 1, -4, 2, 1, -4, -7, 10, 82, -13, -10, -9, -74, -15),
            key(142, 1, -7, -8, 3, -6, -18, 10, 98, -22, -9, -6, -71, -11),
            key(ArsenalRules.CHANNEL_TICKS, 1, -5, -14, 4, -3, -22, 13, 103, -26, -9, -7, -65, -14));
    private static final List<Pose.Key> ORDER = Arrays.asList(
            rest(0),
            key(3, 1, -2, -6, 1, -2, -54, 18, 72, -36, -11, -10, -69, -12),
            key(7, 1, 10, 19, -5, 3, -95, -12, 10, -6, 21, -12, -45, -16),
            key(10, 1, 12, 21, -4, 4, -94, -13, 7, -6, 26, -10, -36, -23),
            key(15, .89, 5, 10, -2, 1, -65, 1, 13, -21, 13, -6, -22, -20),
            rest(21));

    private static final List<Pose.Key> GRAB = Arrays.asList(
            rest(0),
            key(3, .92, 9, 16, -6, 3, -103, -8, 12, -4, 9, 5, -23, -38),
            key(6, 1, 5, 12, -3, 1, -94, -6, 13, -9, -19, 3, -28, -47),
            key(12, 1, -3, 7, 2, -3, -75, -2, 16, -22, -28, -4, -27, -49));
    private static final List<Pose.Key> THROW = Arrays.asList(
            rest(0),
            key(3, 1, 15, 22, -8, 5, -99, -13, 12, -4, 24, 4, -34, -19),
            key(6, 1, 13, 23, -7, 3, -97, -14, 14, -6, 32, 8, -24, -21),
            rest(15));
    private static final List<Pose.Key> CRUSH = Arrays.asList(
            rest(0),
            key(4, 1, 18, 4, -3, 8, -49, -18, 18, -64, -46, 16, -21, -68),
            key(7, 1, 16, 4, -3, 6, -51, -18, 18, -64, -47, 16, -21, -68),
            rest(16));
    private static final List<Pose.Key> CUT = Arrays.asList(
            rest(-16),
            key(-9, .96, 6, -17, 4, 1, -38, -9, 43, -72, -33, -3, -18, -31),
            key(-4, 1, 9, -29, 6, 3, -71, 12, 60, -39, -57, 11, -16, -29),
            key(-2, 1, 5, -11, 3, 0, -87, 8, 29, -14, -40, 7, -26, -25),
            key(0, 1, 12, 24, -6, 4, -84, -27, 4, -8, 12, 1, -44, -24),
            key(3, 1, 13, 27, -7, 4, -78, -33, 4, -10, 25, -4, -34, -21),
            key(8, .91, 6, 16, -3, 0, -53, -22, 10, -22, 15, -4, -22, -17),
            rest(14));
    private static final List<Pose.Key> WIND = Arrays.asList(
            rest(0),
            key(6, .98, 11, -22, 9, 4, 12, 6, 47, -54, -51, 17, -15, -36),
            key(12, 1, 4, 5, -4, -3, -65, 12, 56, -34, -74, 11, -42, -12),
            key(17, 1, -7, 23, -10, -12, -135, 12, 32, -19, -27, -6, -68, -16),
            key(21, 1, -6, 19, -7, -11, -143, 10, 25, -16, 8, 3, -72, -11),
            key(27, .92, 3, 9, -4, -3, -90, 4, 51, -12, 14, 5, -49, -16),
            rest(36));
    private static final List<Pose.Key> VEIL = Arrays.asList(
            rest(0),
            key(5, .95, 2, -10, 3, -3, -40, -15, 13, -64, -18, -9, -29, -28),
            key(9, 1, 10, 15, -7, 3, -94, -8, 16, -8, 21, 1, -37, -16),
            key(12, .94, 12, 18, -5, 2, -87, -1, 21, -9, 28, 5, -26, -17),
            rest(19));

    private static double ease(double t, double end) {
        double u = Math.max(0, Math.min(1, t / end));
        return u * u * (3 - 2 * u);
    }

    /** release < 0 during charge. The gates wait at 160 but the caster keeps breathing. */
    public static void arsenal(Pose.Key k, double age, double release, boolean fired) {
        double held = age - Math.max(0, release);
        Pose.sample(GATES, held, k);
        double breath = Math.sin(held * Math.PI / 30) * ease(held, 20);
        k.waist += 1.6 * breath;
        k.left[2] += 3 * breath;
        k.right[2] += 2 * Math.sin((held - 5) * Math.PI / 30) * ease(held, 20);
        if (release < 0) return;
        if (fired) transition(k, ORDER, release);
        else k.weight *= 1 - ease(release, 8);
    }

    /** Release begins at the exact interrupted pose, even for short holds. */
    private static void transition(Pose.Key k, List<Pose.Key> finish, double t) {
        Pose.Key next = finish.get(1);
        if (t >= next.t) {
            Pose.sample(finish, t, k);
            return;
        }
        double u = ease(t, next.t), arm = ease(t - .5, next.t - .5);
        k.weight += (next.weight - k.weight) * u;
        k.waist += (next.waist - k.waist) * u;
        k.chestYaw += (next.chestYaw - k.chestYaw) * u;
        k.chestRoll += (next.chestRoll - k.chestRoll) * u;
        k.head += (next.head - k.head) * u;
        for (int i = 0; i < 4; i++) {
            k.right[i] += (next.right[i] - k.right[i]) * arm;
            k.left[i] += (next.left[i] - k.left[i]) * arm;
        }
    }

    public static void colossus(Pose.Key k, double age, double release, double mass, double pitch, int action) {
        double held = age - Math.max(0, release);
        Pose.sample(GRAB, held, k);
        double load = ease(held - 3, 9) * Math.max(0, Math.min(1, mass));
        double breath = Math.sin(held * .17) * ease(held, 12);
        k.waist += 1.5 * breath - 7 * load;
        k.right[0] += 13 * load + Math.max(-55, Math.min(55, pitch)) - k.waist;
        k.right[3] -= 15 * load;
        k.left[0] -= 31 * load + 4 * breath;
        k.left[3] -= 12 * load;
        if (release < 0) return;
        if (action == 1 || action == 2) transition(k, action == 1 ? THROW : CRUSH, release);
        else k.weight *= 1 - ease(release, 7);
    }

    public static void slash(Pose.Key k, double contact, double slope) {
        slash(k, contact, slope, 1);
    }

    /**
     * slope: 1 cuts straight down, -1 straight up. across: positive toward the left of the caster (a forehand),
     * negative toward the right (a backhand). The two diagonals must not look alike from afar.
     */
    public static void slash(Pose.Key k, double contact, double slope, double across) {
        Pose.sample(CUT, contact, k);
        double s = Math.max(-1, Math.min(1, slope)), swing = 2 * ease(contact + 5, 7) - 1;
        double hand = Math.max(-1, Math.min(1, across * 4));
        if (Math.abs(hand) < .35) hand = hand < 0 ? -.35 : .35;
        k.chestYaw *= hand;
        k.right[1] *= hand;
        k.chestRoll = k.chestRoll * hand + 7 * s * swing * k.weight;
        // up from a crouch, or down from above the head
        k.waist += 9 * s * swing * k.weight;
        k.right[0] += s * 42 * swing;
        if (hand < 0) k.right[2] *= 1 + .5 * hand;
    }

    /** The arm out toward the end of the line while it is drawn. x, y: -1..1 on the screen, right and up. */
    public static void aim(Pose.Key k, double age, double x, double y, boolean drawing) {
        double breath = Math.sin(age * Math.PI / 24), grip = drawing ? 1 : .72;
        k.copy(rest(0));
        k.weight = ease(age, 6);
        k.waist = 3 - 6 * y + breath;
        k.chestYaw = -4 - 15 * x;
        k.chestRoll = 4 * x;
        k.head = -8 * y;
        k.right[0] = -88 * grip - 48 * y * grip + 1.5 * breath;
        k.right[1] = 34 * x - 6;
        k.right[2] = 8 + 10 * Math.max(0, x);
        k.right[3] = drawing ? -5 : -28;
        k.left[0] = 16 + 5 * y;
        k.left[2] = -24 - 2 * breath;
        k.left[3] = -26;
    }

    /** From one pose into another. u 0..1. */
    public static void from(Pose.Key a, Pose.Key k, double u) {
        double f = ease(u, 1);
        k.weight = a.weight + (k.weight - a.weight) * f;
        k.waist = a.waist + (k.waist - a.waist) * f;
        k.chestYaw = a.chestYaw + (k.chestYaw - a.chestYaw) * f;
        k.chestRoll = a.chestRoll + (k.chestRoll - a.chestRoll) * f;
        k.head = a.head + (k.head - a.head) * f;
        for (int i = 0; i < 4; i++) {
            k.right[i] = a.right[i] + (k.right[i] - a.right[i]) * f;
            k.left[i] = a.left[i] + (k.left[i] - a.left[i]) * f;
        }
    }

    public static void tornado(Pose.Key k, double age) { Pose.sample(WIND, age, k); }

    public static void passage(Pose.Key k, double age) { Pose.sample(VEIL, age, k); }
}

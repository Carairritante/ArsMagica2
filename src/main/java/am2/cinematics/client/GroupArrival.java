package am2.cinematics.client;

import am2.cinematics.scene.Pose;
import am2.cinematics.scene.Scene;
import java.util.Arrays;
import java.util.List;

/** Coreografia da chegada. Os papéis daqui são visuais e independem das magias do planeta. */
final class GroupArrival {
    static final int VETERAN = 0;
    // Direita, frente e altura de voo. Três fileiras intercaladas sobre o disco inicial.
    private static final double[][] LANES = {
        {1.85, -.45, .86}, {-1.85, -.45, -.39}, {3.7, -.92, -.58}, {-3.7, -.92, .64},
        {.96, -2.74, 3.05}, {-.96, -2.74, 2.5}, {2.86, -2.74, 2.63}, {-2.86, -2.74, 3.12},
        {4.76, -2.74, 3.31}, {-4.76, -2.74, 2.48},
        {1.9, -4.65, 5.6}, {-1.9, -4.65, 5.25}, {3.8, -4.65, 5.1}, {-3.8, -4.65, 5.65}
    };
    private static final Pose.Key REST = new Pose.Key();

    // Ombros e cotovelos em alturas diferentes para sobrepor os pulsos à frente do peito.
    private static final Pose.Key FOLDED = air(6, 0, 14, 4,
            arm(-95, -16, 87, -82), arm(-85, 57, -75, -68), leg(-9, 2, 14), leg(-33, 4, 48));
    private static final Pose.Key DIVE = air(73, -13, -46, 5,
            arm(26, 8, 34, -17), arm(39, -8, -20, -12), leg(-6, 7, 32), leg(-29, 4, 56));
    private static final Pose.Key BALANCE = air(31, 17, -12, 8,
            arm(-27, 8, 65, -29), arm(-9, 8, -41, -13), leg(-40, 8, 50), leg(-5, 10, 28));
    private static final Pose.Key TUCK = air(15, -8, 4, 9,
            arm(15, -9, 17, -32), arm(-32, 14, -18, -61), leg(-63, 7, 73), leg(-18, 7, 38));
    private static final Pose.Key BACK = air(17, 5, 2, 5,
            arm(33, 8, 7, -9), arm(31, -7, -8, -11), leg(-17, 6, 45), leg(-10, 5, 28));
    private static final List<List<Pose.Key>> TRACKS = Arrays.asList(
            track(FOLDED, 78, 11), track(DIVE, 60, -12), track(BALANCE, 66, 9),
            track(TUCK, 69, -8), track(BACK, 72, 7));

    static int novice(int order) {
        return 1 + order % (TRACKS.size() - 1);
    }

    private GroupArrival() {}

    private static double[] arm(double pitch, double yaw, double roll, double elbow) {
        return new double[] { pitch, yaw, roll, elbow };
    }

    private static double[] leg(double pitch, double spread, double knee) {
        return new double[] { pitch, spread, knee };
    }

    private static Pose.Key air(double lean, double roll, double head, double waist,
            double[] right, double[] left, double[] rLeg, double[] lLeg) {
        Pose.Key k = new Pose.Key();
        k.weight = k.light = 1;
        k.lean = lean;
        k.roll = roll;
        k.head = head;
        k.waist = waist;
        System.arraycopy(right, 0, k.right, 0, 4);
        System.arraycopy(left, 0, k.left, 0, 4);
        System.arraycopy(rLeg, 0, k.rightLeg, 0, 3);
        System.arraycopy(lLeg, 0, k.leftLeg, 0, 3);
        return k;
    }

    private static Pose.Key key(Pose.Key from, int tick) {
        Pose.Key k = new Pose.Key();
        k.copy(from);
        k.t = tick;
        return k;
    }

    private static List<Pose.Key> track(Pose.Key flight, int release, int twist) {
        boolean calm = flight == FOLDED;
        Pose.Key enter = key(flight, 0);
        enter.lean *= .58;
        enter.roll -= twist;
        enter.head += 8;
        Pose.Key glide = key(flight, release);
        glide.roll += twist * .6;
        glide.chestYaw = twist;
        glide.headYaw = -twist;
        glide.rightLeg[2] += 12;
        Pose.Key brake = key(calm ? FOLDED : BALANCE, 89);
        brake.lean = calm ? 4 : 15;
        brake.roll = -twist * .55;
        brake.head = 9;
        brake.rightLeg[0] = -42;
        brake.leftLeg[0] = -12;
        Pose.Key touch = air(0, 0, 12, 14, arm(-12, 0, 36, -24), arm(9, 0, -27, -18),
                leg(-21, 6, 37), leg(-8, 5, 26));
        touch.t = 104;
        touch.rootDrop = 1;
        touch.rightFoot.plant = touch.leftFoot.plant = 1;
        touch.rightFoot.target[0] = .20;
        touch.rightFoot.target[2] = .14;
        touch.leftFoot.target[0] = -.19;
        touch.leftFoot.target[2] = -.12;
        Pose.Key down = key(touch, 107);
        down.waist = calm ? 24 : 45;
        down.chestYaw = twist;
        down.head = calm ? 9 : 24;
        down.rootDrop = calm ? 1.7 : 3.6;
        down.right[0] = -38;
        down.left[0] = 32;
        Pose.Key rise = key(touch, 123);
        rise.waist = 7;
        rise.head = -14;
        Pose.Key watch = key(BACK, 142);
        watch.lean = watch.roll = 0;
        watch.head = -31;
        watch.right[0] = -19;
        watch.left[0] = 3;
        Arrays.fill(watch.leftLeg, 0);
        Arrays.fill(watch.rightLeg, 0);
        Pose.Key brace = key(watch, 157);
        brace.waist = 25;
        brace.head = -5;
        brace.right[0] = -96;
        brace.right[3] = -64;
        brace.rootDrop = 1;
        Pose.Key look = key(watch, 212);
        look.head = -42;
        look.light = 0;
        // A explosão de luz: protegem o rosto e só depois olham de novo.
        Pose.Key shield = key(look, 375);
        shield.waist = calm ? 8 : 20;
        shield.head = 6;
        shield.right[0] = calm ? -96 : -122;
        shield.right[1] = -34;
        shield.right[3] = -78;
        return Arrays.asList(enter, key(flight, 26), glide, brake, touch, down, key(down, 110),
                rise, watch, brace, look, key(look, 358), shield, key(shield, 390), key(look, 412), key(look, 559), key(REST, 581));
    }

    /** O portal se abre em leque. A altura volta a ser comum antes de tocar o disco. */
    static void pose(Scene scene, double time, int lane, int style, Pose.Key out) {
        Pose.sample(scene.pose, time, out);
        double height = out.move[1];
        Pose.sample(TRACKS.get(style), time, out);
        double flight = 1 - ramp(time, 74, 102);
        double[] mark = LANES[lane];
        double side = Math.signum(mark[0]);
        out.turn = -side * 12 * flight;
        out.headYaw += side * 8 * flight;
        if (lane >= 4) {
            double sway = Math.sin(.11 * time + 2.3 * lane) * flight;
            out.roll += 6 * sway;
            out.chestYaw += side * 5 * flight;
            out.leftLeg[2] += 7 * sway;
            out.rightLeg[2] -= 6 * sway;
        }
        out.move[0] = mark[0] * (.63 + .37 * ramp(time, 0, 27));
        out.move[1] = Math.max(0, height) + flight * (mark[2] + .10 * Math.sin(.12 * time + lane));
        out.move[2] = mark[1];
        shiftFeet(out, out.move[0], 0, out.move[2]);
    }

    /** Inversa de Scene.rotate. A câmera abre no levantamento e devolve os atores às marcas reais. */
    static void anchor(Pose.Key out, double[] stand, double time, double yaw, double x, double y, double z) {
        double rad = Math.toRadians(yaw), c = Math.cos(rad), s = Math.sin(rad);
        double dx = stand[0] + c * x + s * z, dy = stand[1] - y, dz = stand[2] + s * x - c * z;
        double blend = 1 - ramp(time, 158, 208);
        out.move[0] = (out.move[0] + dx) * blend;
        out.move[1] = (out.move[1] + dy) * blend;
        out.move[2] = (out.move[2] + dz) * blend;
        shiftFeet(out, dx, dy, dz);
    }

    private static void shiftFeet(Pose.Key k, double x, double y, double z) {
        if (k.rightFoot.plant <= 0) return;
        k.rightFoot.target[0] += x;
        k.rightFoot.target[1] += y;
        k.rightFoot.target[2] += z;
        k.leftFoot.target[0] += x;
        k.leftFoot.target[1] += y;
        k.leftFoot.target[2] += z;
    }

    /** Plano geral na chegada e abertura controlada nos planos amplos para grupos. Reserva margem em 4:3. */
    static void frame(Scene.Sample camera, double time, int count, double aspect) {
        if (count == 0) return;
        if (time >= 123) {
            frameGroupWide(camera, time, count, aspect);
            return;
        }
        if (count > 4) {
            // O plano sobe durante a freada para separar as fileiras quando os pés se alinham.
            double high = count > 10 ? 5.6 : 3.1;
            double flight = 1 - ramp(time, 74, 102);
            double tan = Math.tan(Math.toRadians(camera.fov * .5));
            double distance = Math.max((4.5 + high * .54) / tan, 7.2 / (Math.max(.45, aspect) * tan));
            double arc = time < 39 ? .09 : time < 77 ? -.1 + .114 * ramp(time, 39, 77) : .055;
            camera.look[1] += high * .41 * flight;
            camera.look[2] -= count > 10 ? 2.17 : 1.47;
            camera.pos[0] = arc * distance;
            camera.pos[1] = camera.look[1] + distance * (.09 + .58 * ramp(time, 69, 103));
            camera.pos[2] = camera.look[2] + distance;
            return;
        }
        double center = count == 1 ? .9 : count == 3 ? .92 : 0;
        double width = count < 2 ? 2.4 : count < 3 ? 3.3 : count < 4 ? 4.55 : 5.6;
        double distance = Math.max(5.05, width / (Math.max(.45, aspect) * Math.tan(Math.toRadians(camera.fov * .5))));
        camera.look[0] = center;
        camera.look[1] += .24 * (1 - ramp(time, 74, 100));
        camera.look[2] -= .26;
        double arc = time < 39 ? .19 : time < 77 ? -.16 + .19 * ramp(time, 39, 77) : .12;
        camera.pos[0] = center + arc * distance;
        camera.pos[2] = camera.look[2] + distance + (time < 39 ? 1.05 : 0);
        camera.pos[1] = Math.max(.6, camera.look[1] + (time < 39 ? -1.3 : time < 77 ? 1 : -.62));
    }

    /**
     * Nos planos abertos depois da chegada (olhar para o céu e frente a frente com o Orathion),
     * recua suavemente a câmera conforme o tamanho do grupo para manter aliados legíveis sem cortar o boss.
     */
    private static void frameGroupWide(Scene.Sample camera, double time, int count, double aspect) {
        double spread = Math.min(count, 8) / 8.0;
        double narrowBoost = aspect < 1.5 ? 1.2 : 1.0;
        if (time >= 216 && time <= 252) {
            // Plano olhando para o céu logo após o disco se erguer.
            camera.pos[2] -= (1.4 + 2.2 * spread) * narrowBoost;
            camera.pos[1] += 0.25 * spread;
            camera.fov = Math.min(88, camera.fov + 3.0 * spread);
        } else if (time >= 424 && time <= 469) {
            // Contra-plongée do grupo diante do Orathion recém-formado.
            camera.pos[2] -= (1.6 + 2.8 * spread) * narrowBoost;
            camera.pos[1] += 0.35 * spread;
            camera.fov = Math.min(84, camera.fov + 2.5 * spread);
        } else if (time >= 546) {
            // Plano final antes de entrar em combate: enquadra o grupo ombro a ombro perante o colosso.
            camera.pos[2] -= (1.3 + 2.4 * spread) * narrowBoost;
            camera.pos[1] += 0.30 * spread;
            camera.fov = Math.min(82, camera.fov + 2.0 * spread);
        }
    }

    /** Plano de conjunto para até quatro magias simultâneas. O veterano mantém sua câmera. */
    static void shieldFrame(Scene.Sample c, double minX, double maxX, double minZ, double maxZ,
            double age, double aspect) {
        c.look[0] = c.pos[0] = .5 * (minX + maxX);
        c.look[1] = 2.4;
        c.look[2] = .5 * (minZ + maxZ);
        c.roll = 0;
        c.fov = 57 - 3 * ramp(age, 0, 68);
        double span = Math.max((maxX - minX + 7) / Math.max(.45, aspect), .7 * (maxZ - minZ) + 14);
        c.pos[2] = maxZ + span;
        c.pos[1] = 4 + .44 * span;
    }

    private static double ramp(double t, double a, double b) {
        double u = Math.max(0, Math.min(1, (t - a) / (b - a)));
        return u * u * (3 - 2 * u);
    }
}

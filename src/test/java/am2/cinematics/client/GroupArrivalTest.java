package am2.cinematics.client;

import am2.cinematics.ritual.FriendRole;
import am2.cinematics.scene.Pose;
import am2.cinematics.scene.RigSample;
import am2.cinematics.scene.Scene;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;
import static org.junit.Assert.*;

public class GroupArrivalTest {
    private static Scene read(String name) throws Exception {
        byte[] bytes = Files.readAllBytes(Paths.get("src/main/resources/assets/amcinematics/scenes/orathion_" + name + ".json"));
        return Scene.parse(new String(bytes, Scene.UTF8));
    }

    @Test public void bothCallsPullWithBentLegsAndReleaseAtTheSameTime() throws Exception {
        Scene a = read("chamado"), b = read("voz");
        Pose.Key x = new Pose.Key(), y = new Pose.Key();
        for (double t = 284; t <= 464; t += .5) {
            Pose.sample(a.pose, t, x);
            Pose.sample(b.pose, t, y);
            assertTrue(Pose.bends(x) && x.hidden == (t >= 464));
            assertEquals(0, x.kick, 0);
            assertArrayEquals(x.move, y.move, 1e-7);
            assertArrayEquals(x.right, y.right, 1e-7);
            assertArrayEquals(x.leftLeg, y.leftLeg, 1e-7);
        }
        Pose.sample(a.pose, 418, x);
        Pose.sample(a.pose, 430, y);
        assertTrue(y.lean - x.lean > 25 && y.right[0] - x.right[0] > 25);
    }

    @Test public void captureKeepsTheBodyInsideTheBarsDuringTheCall() throws Exception {
        Scene.Sample c = new Scene.Sample();
        Pose.Key k = new Pose.Key();
        RigSample r = new RigSample();
        for (String name : new String[]{"chamado", "voz"}) {
            Scene s = read(name);
            for (double t = 300; t < 464; t += .25) {
                s.sample(t, c);
                Pose.sample(s.pose, t, k);
                r.sample(k);
                for (int i = 0; i < RigSample.CENTER; i++) {
                    // Closed, the hand covers the legs: the frame then belongs to the trunk, the arms and the face.
                    boolean leg = i >= RigSample.THIGH && i <= RigSample.FOOT || i >= RigSample.THIGH + RigSample.LEFT;
                    if (leg && t >= 356 && t < 418) continue;
                    visible(c, s, r.points[i], 4./3, i == RigSample.NECK ? .53 : .15);
                }
            }
        }
    }

    @Test public void veteranFoldsArmsAndNoviceDives() throws Exception {
        Scene s = read("chegada");
        assertTrue(s.groupArrival);
        Pose.Key k = new Pose.Key();
        RigSample r = new RigSample();
        GroupArrival.pose(s, 32, 0, GroupArrival.VETERAN, k);
        r.sample(k);
        double[] right = r.points[RigSample.HAND], left = r.points[RigSample.HAND + RigSample.LEFT];
        assertTrue(k.lean < 10 && right[0] < left[0] && right[1] - left[1] > .15);
        assertTrue(right[2] > r.points[RigSample.NECK][2] + .14);
        GroupArrival.pose(s, 32, 0, GroupArrival.novice(0), k);
        r.sample(k);
        assertTrue(k.lean > 65 && r.points[RigSample.NECK][2] > r.points[RigSample.HIP][2] + .5);
        assertTrue((right[2] + left[2]) * .5 < r.points[RigSample.NECK][2] - .45);
    }

    @Test public void landOnTheDiscEvenWithAnOffsetPlayerAndReturnToTheRealMark() throws Exception {
        Scene s = read("chegada");
        Pose.Key k = new Pose.Key();
        RigSample r = new RigSample();
        for (int style = -1; style <= 4; style++) {
            double[][] start = new double[2][3];
            for (double t = 104; t <= 122; t += .25) {
                if (style < 0) Pose.sample(s.pose, t, k);
                else {
                    GroupArrival.pose(s, t, style % 4, style, k);
                    GroupArrival.anchor(k, s.stand, t, 180, 5.3, .15, 27.6);
                }
                r.sample(k);
                for (int side = 0; side < 2; side++) {
                    double[] foot = r.points[RigSample.FOOT + side * RigSample.LEFT];
                    if (t == 104) start[side] = foot.clone();
                    assertEquals(style < 0 ? 0 : -.15, foot[1], 1e-6);
                    assertArrayEquals(start[side], foot, 1e-6);
                }
            }
        }
        GroupArrival.pose(s, 208, 2, 3, k);
        GroupArrival.anchor(k, s.stand, 208, 180, 5.3, .15, 27.6);
        assertArrayEquals(new double[3], k.move, 0);
        Pose.sample(s.pose, 128, k);
        assertTrue(!Pose.bends(k));
    }

    @Test public void cameraContainsTheCastInsideTheBlackBars() throws Exception {
        Scene s = read("chegada");
        Scene.Sample c = new Scene.Sample();
        RigSample r = new RigSample();
        Pose.Key k = new Pose.Key();
        for (double aspect : new double[] { 4./3, 16./9, 21./9 }) {
            for (int count = 0; count <= FriendRole.MAX_GUESTS; count++) {
                for (double t = 0; t < 123; t += .5) {
                    s.sample(t, c);
                    GroupArrival.frame(c, t, count, aspect);
                    for (int lane = -1; lane < count; lane++) {
                        if (lane < 0) Pose.sample(s.pose, t, k);
                        else GroupArrival.pose(s, t, lane, lane == 0 ? 0 : GroupArrival.novice(lane - 1), k);
                        r.sample(k);
                        for (int i = 0; i < RigSample.CENTER; i++) {
                            visible(c, s, r.points[i], aspect, i == RigSample.NECK ? .53 : .15);
                        }
                    }
                }
            }
        }
    }

    private static void visible(Scene.Sample c, Scene scene, double[] p, double aspect, double pad) {
        double dx = c.look[0] - c.pos[0], dy = c.look[1] - c.pos[1], dz = c.look[2] - c.pos[2];
        double flat = Math.hypot(dx, dz), length = Math.hypot(flat, dy);
        double x = p[0] + scene.stand[0] - c.pos[0], y = p[1] - c.pos[1], z = p[2] + scene.stand[2] - c.pos[2];
        double depth = (x * dx + y * dy + z * dz) / length;
        double half = depth * Math.tan(Math.toRadians(c.fov / 2));
        assertTrue(Math.abs(x * dz - z * dx) / flat + pad < half * aspect);
        assertTrue(Math.abs(y * length - depth * dy) / flat + pad < half * (1 - 2 * scene.letterbox));
    }

    @Test public void allFifteenLandOnSeparateBlocksAndRepeatedStylesStayInRange() throws Exception {
        Scene s = read("chegada");
        Pose.Key k = new Pose.Key();
        RigSample r = new RigSample();
        double[][] marks = new double[FriendRole.MAX_GUESTS + 1][2];
        for (int lane = 0; lane < FriendRole.MAX_GUESTS; lane++) {
            int style = GroupArrival.novice(lane);
            assertTrue(style != GroupArrival.VETERAN);
            GroupArrival.pose(s, 104, lane, style, k);
            marks[lane + 1] = new double[]{k.move[0], k.move[2]};
            for (int i = 0; i <= lane; i++) {
                assertTrue(Math.hypot(k.move[0] - marks[i][0], k.move[2] - marks[i][1]) > 1.6);
            }
            for (double t = 104; t <= 122; t += .5) {
                GroupArrival.pose(s, t, lane, style, k);
                r.sample(k);
                for (int j : new int[]{RigSample.FOOT, RigSample.FOOT + RigSample.LEFT}) {
                    double[] foot = r.points[j];
                    assertEquals(0, foot[1], 1e-6);
                    assertTrue(Math.hypot(Math.floor(foot[0]) + .5, Math.floor(-foot[2]) + .5) < 6.5);
                }
            }
        }
    }

    @Test public void shieldCameraKeepsEachBatchInFrame() throws Exception {
        Scene s = read("chegada");
        Scene.Sample c = new Scene.Sample();
        double[][] marks = FriendRole.MARKS;
        for (int first = 0; first < marks.length - 1; first++) {
            double minX = marks[first][0], maxX = minX, minZ = marks[first][1], maxZ = minZ;
            for (int last = first + 1; last < Math.min(first + 4, marks.length); last++) {
                minX = Math.min(minX, marks[last][0]);
                maxX = Math.max(maxX, marks[last][0]);
                minZ = Math.min(minZ, marks[last][1]);
                maxZ = Math.max(maxZ, marks[last][1]);
                for (double aspect : new double[] { 4./3, 16./9, 21./9 }) {
                    GroupArrival.shieldFrame(c, minX, maxX, minZ, maxZ, 68, aspect);
                    for (int i = first; i <= last; i++) {
                        for (double y : new double[]{0, 2}) {
                            visible(c, s, new double[]{marks[i][0] - s.stand[0], y, marks[i][1] - s.stand[2]}, aspect, .35);
                        }
                    }
                }
            }
        }
    }
}

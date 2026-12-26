package am2.cinematics.client;

import am2.cinematics.ritual.ShieldRehearsal;
import am2.cinematics.scene.PlanetPressure;
import am2.cinematics.scene.Pose;
import am2.cinematics.scene.RigSample;
import am2.cinematics.scene.Scene;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;
import static org.junit.Assert.*;

public class ShieldReviewTest {
    private static final double EPS = 1e-8;

    @Test public void lettingGoPausesPushForOneSecond() {
        ShieldRehearsal take = new ShieldRehearsal();
        assertEquals(180, ShieldReview.END);
        for (int i = 0; i < 96; i++) take.advance();
        assertEquals(.6, take.push(), EPS);
        for (int i = 96; i < 116; i++) take.advance();
        assertEquals(.6, take.push(), EPS);
        assertEquals(.25, take.danger(), EPS);
        for (int i = 116; i < ShieldReview.END; i++) take.advance();
        assertEquals(1, take.push(), EPS);
        assertEquals(0, take.danger(), EPS);
    }

    @Test public void scrubbingRestoresHandsAndBothFeetStayPlanted() throws Exception {
        Scene scene = Scene.parse(new String(Files.readAllBytes(Paths.get(
                "src/main/resources/assets/amcinematics/scenes/orathion_planeta.json")), Scene.UTF8));
        ShieldReview review = new ShieldReview();
        assertEquals(1, review.view(95).grip, EPS);
        assertTrue(review.view(115).grip < .36);
        assertTrue(review.view(116).danger > .18);
        assertTrue(review.view(150).grip > .99);
        assertTrue(review.view(180).danger < .001);
        Pose.Key key = new Pose.Key();
        RigSample rig = new RigSample();
        int hand = RigSample.HAND + RigSample.LEFT;
        assertTrue(review.pose(scene, 95, key));
        rig.sample(key);
        double[] before = rig.points[hand].clone();
        assertTrue(review.pose(scene, 115, key));
        rig.sample(key);
        assertTrue(before[1] - rig.points[hand][1] > .15);
        for (int i = ShieldReview.END * 4; i >= 0; i--) {
            assertTrue(review.pose(scene, i / 4., key));
            assertTrue(PlanetPressure.planted(key));
            rig.sample(key);
            assertArrayEquals(key.rightFoot.target, rig.points[RigSample.FOOT], EPS);
            assertArrayEquals(key.leftFoot.target, rig.points[RigSample.FOOT + RigSample.LEFT], EPS);
            if (i == 95 * 4) assertArrayEquals(before, rig.points[hand], EPS);
        }
    }

    @Test public void loopAndMarkersUseHoldAgeInsteadOfSceneTime() {
        int[] marks = {0, 30, 54, 74, 92, 96, 116, 118, 132, 162, 180};
        for (int i = 1; i < marks.length; i++) {
            assertEquals(marks[i], ShieldReview.next(marks[i - 1], 1));
            assertEquals(marks[i - 1], ShieldReview.next(marks[i], -1));
        }
        ReviewClock c = new ReviewClock(ShieldReview.END, 95);
        c.markIn();
        c.seek(118);
        c.markOut();
        c.toggleLoop();
        c.speed(true);
        c.togglePlay();
        assertEquals(2, c.advance());
        assertEquals(96, c.tick());
        assertFalse(ShieldRehearsal.holding(c.tick()));
    }
}

package am2.cinematics.client;

import am2.cinematics.scene.Pose;
import am2.cinematics.scene.RigSample;
import org.junit.Test;
import static org.junit.Assert.*;

public class DirectorReviewTest {
    private static final double EPS = 1e-8;

    @Test public void fractionalTicksDoNotRepeatCues() {
        ReviewClock c = new ReviewClock(442, 329);
        c.speed(false);
        c.speed(false);
        c.togglePlay();
        assertEquals(329.125, c.sample(.5F), EPS);
        for (int i = 0; i < 3; i++) assertEquals(0, c.advance());
        assertEquals(1, c.advance());
        assertEquals(330, c.tick());
        c.seek(332);
        assertFalse(c.playing());
        assertEquals(332, c.sample(.8F), EPS);
        assertEquals(0, c.advance());
        c.seek(-3);
        assertEquals(0, c.tick());
        c.seek(999);
        assertEquals(442, c.tick());
    }

    @Test public void loopCrossesBothEndpointsAndResizes() {
        ReviewClock c = new ReviewClock(442, 329);
        c.markIn();
        c.seek(332);
        c.markOut();
        c.toggleLoop();
        c.speed(true);
        c.togglePlay();
        assertEquals(2, c.advance());
        assertEquals(330, c.tick());
        assertEquals(2, c.advance());
        assertEquals(332, c.tick());
        c.resize(80);
        assertFalse(c.looping());
        assertFalse(c.playing());
        assertEquals(80, c.tick());
        c.togglePlay();
        assertEquals(0, c.tick());
        c.seek(79);
        c.togglePlay();
        assertEquals(1, c.advance());
        assertFalse(c.playing());
        assertEquals(80, c.tick());
    }

    @Test public void fastTwoTickLoopCountsEventsEvenAtSamePosition() {
        ReviewClock c = new ReviewClock(2, 1);
        c.markIn();
        c.toggleLoop();
        c.togglePlay();
        c.speed(true);
        assertEquals(2, c.advance());
        assertEquals(1, c.tick());
    }

    @Test public void rigTracksTheScriptedPalmsAndGround() {
        RigSample r = new RigSample();
        Pose.Key k = new Pose.Key();
        k.weight = 1;
        r.sample(k);
        assertEquals(0, r.points[RigSample.CENTER][0], EPS);
        double ground = r.points[RigSample.FOOT][1];
        k.rightLeg[0] = k.leftLeg[0] = -40;
        k.rightLeg[2] = k.leftLeg[2] = 80;
        k.waist = 42;
        k.right[0] = -144;
        k.right[3] = -64;
        r.sample(k);
        assertEquals(ground, r.points[RigSample.FOOT][1], EPS);
        assertEquals(ground, r.points[RigSample.FOOT + RigSample.LEFT][1], EPS);
        k.turn = 93;
        k.roll = 20;
        k.move[1] = 1.2;
        r.sample(k);
        double[] palm = new double[3];
        Pose.hand(k, true, palm);
        assertArrayEquals(palm, r.points[RigSample.HAND], EPS);
    }
}

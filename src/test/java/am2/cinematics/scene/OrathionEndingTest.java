package am2.cinematics.scene;

import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;
import static org.junit.Assert.*;

public class OrathionEndingTest {
    private static final double EPS = 1e-7;
    private static final double[] ZERO = new double[3];

    private static Scene read(String name) throws Exception {
        byte[] bytes = Files.readAllBytes(Paths.get("src/main/resources/assets/amcinematics/scenes/orathion_" + name + ".json"));
        return Scene.parse(new String(bytes, Scene.UTF8));
    }

    private static Scene.Actor actor(Scene s, Scene.ActorType type, int meta) {
        for (Scene.Actor a : s.actors) if (a.type == type && a.meta == meta) return a;
        throw new AssertionError(type + " " + meta);
    }

    private static void sound(Scene s, int t, String name) {
        for (Scene.Event e : s.events)
            if (e.t == t && e.type == Scene.Type.SOUND && e.sound.equals("arsmagica2:orathion." + name)) return;
        throw new AssertionError(name + " " + t);
    }

    // Projeção no plano da câmera, com margem para as barras de cinema.
    private static void visible(Scene.Sample c, double[] base, double[] p) {
        double x = p[0] + base[0] - c.pos[0], y = p[1] + base[1] - c.pos[1], z = p[2] + base[2] - c.pos[2];
        double a = c.look[0] - c.pos[0], b = c.look[1] - c.pos[1], d = c.look[2] - c.pos[2];
        double flat = Math.hypot(a, d), length = Math.hypot(flat, b);
        double half = (x * a + y * b + z * d) / length * Math.tan(Math.toRadians(c.fov / 2));
        assertTrue(half > 0);
        assertTrue(Math.abs(y * flat - (x * a + z * d) * b / flat) < .72 * half * length);
        for (double aspect : new double[] { 4. / 3, 16. / 9 })
            assertTrue(Math.abs(x * d - z * a) < .9 * half * flat * aspect);
    }

    @Test public void bothEndingsKeepTheFeetAndTheOriginalClock() throws Exception {
        for (String name : new String[] { "morte", "derrota" }) {
            Scene s = read(name);
            boolean win = name.equals("morte");
            assertTrue(s.duration == (win ? 560 : 282) && s.sustain < 0 && s.gates.isEmpty());
            boolean title = false;
            for (Scene.Event e : s.events) {
                if (e.type != Scene.Type.TITLE) continue;
                assertTrue(e.t == (win ? 328 : 182));
                assertTrue(e.voice == (win ? Scene.Voice.UNKNOWN : Scene.Voice.ORATHION));
                title = true;
            }
            assertTrue(title);
            Pose.Key k = new Pose.Key();
            RigSample rig = new RigSample();
            Scene.Sample c = new Scene.Sample();
            for (double t = s.duration; t >= 0; t -= .25) {
                s.sample(t, c);
                assertTrue(Math.hypot(Math.hypot(c.pos[0], c.pos[1]), c.pos[2]) <= Scene.MAX_CAMERA_DISTANCE);
                assertTrue(Pose.sample(s.pose, t, k));
                rig.sample(k);
                assertArrayEquals(s.pose.get(0).rightFoot.target, rig.points[RigSample.FOOT], EPS);
                assertArrayEquals(s.pose.get(0).leftFoot.target, rig.points[RigSample.FOOT + RigSample.LEFT], EPS);
                assertTrue(rig.points[RigSample.KNEE][1] > 0 && rig.points[RigSample.KNEE + RigSample.LEFT][1] > 0);
                if (!win && t < 22 || win && t >= 237 && t <= 300) {
                    visible(c, s.stand, rig.points[RigSample.NECK]);
                    visible(c, s.stand, rig.points[RigSample.HAND]);
                    visible(c, s.stand, rig.points[RigSample.HAND + RigSample.LEFT]);
                }
            }
        }
    }

    @Test public void heGivesHisArmsAndFleesBeforeTheShieldOpens() throws Exception {
        Scene s = read("planeta");
        Scene.ActorKey k = new Scene.ActorKey();
        Scene.Actor thrower = actor(s, Scene.ActorType.COLOSSUS, 0);
        assertTrue(thrower.sample(189, k) && k.get(Scene.Channel.OFFER) == 0);
        assertTrue(thrower.sample(243, k) && k.get(Scene.Channel.OFFER) == 1);
        assertTrue(thrower.sample(262, k) && k.get(Scene.Channel.OFFERBACK) == 1);
        for (double t = 0; t <= 303; t += .5) assertTrue(thrower.sample(t, k) && k.get(Scene.Channel.DEATH) < .5);
        assertTrue(actor(s, Scene.ActorType.SKYRIFT, 0).sample(290, k) && k.open > .5);
        // Dali em diante só as mãos que ele deixou seguem no planeta.
        for (double t = 303; t <= s.duration; t += .5) assertTrue(thrower.sample(t, k) && k.alpha == 0);
        assertTrue(thrower.sample(s.sustain, k) && k.get(Scene.Channel.GRIP) == 1 && k.get(Scene.Channel.OFFER) == 1);
        assertTrue(actor(s, Scene.ActorType.WARD, 2).keys.get(0).t > 303);
        for (String name : new String[] { "corte", "derrota" }) {
            Scene after = read(name);
            for (double t = 0; t <= after.duration; t += .5) {
                if (actor(after, Scene.ActorType.COLOSSUS, 0).sample(t, k)) assertEquals(0, k.alpha, 0);
            }
        }
        for (Scene.Actor a : read("morte").actors) assertTrue(a.type != Scene.ActorType.SKYRIFT);
    }

    /** O fim é do jogador. Só depois da tela preta ele aparece, vivo, sem os braços que deu. */
    @Test public void heIsSeenAgainOnlyAfterTheScreenGoesBlack() throws Exception {
        Scene s = read("morte");
        Scene.Actor him = actor(s, Scene.ActorType.COLOSSUS, 0);
        Scene.ActorKey k = new Scene.ActorKey();
        for (double t = 0; t < 446; t += .5) assertFalse(him.sample(t, k));
        for (double t = 446; t <= s.duration; t += .5) {
            assertTrue(him.sample(t, k));
            assertTrue(k.get(Scene.Channel.OFFER) == 1 && k.get(Scene.Channel.OFFERBACK) == 1 && k.get(Scene.Channel.DEATH) < .5);
        }
        for (double t = 422; t < 448; t += .5) {
            boolean black = false;
            for (Scene.Event e : s.events) black |= e.type == Scene.Type.FADE && t >= e.t && t < e.t + e.duration && e.from == 1 && e.color == 0;
            assertTrue("t=" + t, black);
        }
    }

    @Test public void fiveWorldsRecoverOnTheAudioCues() throws Exception {
        Scene s = read("morte");
        Scene.Sample camera = new Scene.Sample();
        Scene.ActorKey k = new Scene.ActorKey();
        int t = 144;
        for (int meta : new int[] { 1, 2, 3, 4, 6 }) {
            sound(s, t, "world_lit");
            Scene.Actor strand = actor(s, Scene.ActorType.STRANDS, meta);
            assertTrue(strand.sample(t - .25, k) && k.open * 1.05 < 1);
            assertTrue(strand.sample(t, k) && k.open * 1.05 >= 1 - EPS);
            assertTrue(actor(s, Scene.ActorType.PLANET, meta).sample(t, k));
            assertEquals(1, k.pulse, EPS);
            s.sample(t, camera);
            visible(camera, ZERO, k.pos);
            t += 16;
        }
    }

    @Test public void bookStopsInRightPalmAndStaysAttachedWhenScrubbing() throws Exception {
        Scene s = read("morte");
        sound(s, 247, "book_back");
        Scene.Actor book = actor(s, Scene.ActorType.BOOK, 1), glow = actor(s, Scene.ActorType.GLOW, 0);
        Scene.ActorKey b = new Scene.ActorKey(), g = new Scene.ActorKey();
        Pose.Key body = new Pose.Key();
        Scene.Sample c = new Scene.Sample();
        assertTrue(book.sample(247, b));
        double[] contact = b.pos.clone(), palm = new double[3];
        for (double t = 430; t >= 237; t -= .125) {
            assertTrue(book.sample(t, b));
            if (t <= 267) {
                assertTrue(glow.sample(t, g));
                assertArrayEquals(b.pos, g.pos, EPS);
            }
            if (t <= 300) {
                s.sample(t, c);
                visible(c, ZERO, b.pos);
            }
            if (t < 247) continue;
            if (t <= 250) assertArrayEquals(contact, b.pos, EPS);
            assertTrue(Pose.sample(s.pose, t, body));
            Pose.hand(body, true, palm);
            assertEquals(s.stand[0] + palm[0], b.pos[0], EPS);
            assertEquals(s.stand[1] + palm[1] + .10, b.pos[1], EPS);
            assertEquals(s.stand[2] + palm[2] + .07, b.pos[2], EPS);
        }
        assertTrue(book.sample(253, b) && b.pos[1] < contact[1] - .2);
    }

    @Test public void defeatReleasesTheWardBeforeThePlanetHits() throws Exception {
        Scene s = read("derrota");
        Scene.Actor shield = actor(s, Scene.ActorType.WARD, 2), planet = actor(s, Scene.ActorType.PLANET, 0);
        Scene.ActorKey k = new Scene.ActorKey();
        Scene.Sample c = new Scene.Sample();
        sound(s, 18, "shield_crack");
        sound(s, 80, "planet_hit");
        assertTrue(shield.sample(18, k) && k.get(Scene.Channel.CRACK) == 1);
        assertTrue(shield.sample(72, k) && k.alpha == 0 && k.get(Scene.Channel.BEAM) == 0);
        for (double t = 0; t < 80; t += .125) {
            assertTrue(planet.sample(t, k) && k.pos[1] - k.scale - 13 > 0);
        }
        for (double t = 80; t <= 83; t += .125) {
            assertTrue(planet.sample(t, k));
            assertEquals(0, k.pos[1] - k.scale - 13, EPS);
            assertTrue(Math.hypot(k.pos[0], k.pos[2]) <= 45);
            s.sample(t, c);
            visible(c, ZERO, new double[] { k.pos[0], 0, k.pos[2] });
        }
        for (Scene.Event e : s.events)
            if (e.type == Scene.Type.FADE) assertTrue(e.t >= 84);
    }
}

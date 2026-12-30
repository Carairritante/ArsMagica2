package am2.cinematics.client;

import am2.cinematics.ritual.FriendRole;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class WardCrisisTest {
    private static Friends.Friend friend(FriendRole role, int age) {
        Friends.Friend friend = new Friends.Friend();
        friend.id = -2;
        friend.role = role;
        friend.age = age;
        return friend;
    }

    private static List<Friends.Friend> group(int size) {
        List<Friends.Friend> friends = new ArrayList<Friends.Friend>();
        for (int i = 0; i < size; i++) friends.add(friend(FriendRole.MANA, -1));
        return friends;
    }

    @Test public void eachFriendFindsFewerPlatesAndNoneComesBack() {
        for (int size = 1; size <= 4; size++) {
            List<Friends.Friend> friends = group(size);
            WardStress now = new WardStress();
            int held = 0;
            double before = 0;
            for (int turn = -1; turn < size; turn++) {
                for (int t = 0; t < (turn < 0 ? 72 : FriendRole.ACT_TICKS); t++) {
                    for (Friends.Friend friend : friends) if (friend.age >= 0) friend.age++;
                    if (turn >= 0 && t == 0) friends.get(turn).age = 0;
                    WardStress next = new WardStress();
                    next.follow(now, 1, 0, 0, WardCrisis.target(friends, 0), WardCrisis.wear(friends, held++));
                    assertTrue(next.worn >= now.worn);
                    now = next;
                }
                assertTrue("grupo de " + size + ", vez " + turn, now.worn > before + .1);
                before = now.worn;
            }
            assertEquals(WardCrisis.LAST, now.worn, .01);
        }
    }

    @Test public void theHelpEasesTheStrainButNotTheHoles() {
        List<Friends.Friend> friends = group(2);
        assertEquals(0, WardCrisis.target(new ArrayList<Friends.Friend>(), 0), 0);
        double first = WardCrisis.target(friends, 0);
        assertTrue(first > .8);
        assertNull(WardCrisis.holding(friends));
        Friends.Friend one = friends.get(0), two = friends.get(1);
        one.age = WardCrisis.holds(one.role);
        assertTrue(WardCrisis.target(friends, .5) < .3);
        assertSame(one, WardCrisis.holding(friends));
        // Volta a ceder antes do segundo, um pouco pior.
        one.age = FriendRole.ACT_TICKS;
        assertTrue(WardCrisis.target(friends, .5) > first);
        two.age = WardCrisis.holds(two.role);
        assertEquals(0, WardCrisis.target(friends, .8), 0);
        assertEquals(WardCrisis.LAST, WardCrisis.wear(friends, 400), 1e-9);
    }

    @Test public void whoNeverHelpsDoesNotKeepTheScreenUnderStrain() {
        List<Friends.Friend> friends = group(1);
        assertEquals(0, WardCrisis.target(friends, 1), 1e-9);
        friends.get(0).id = -1;
        assertEquals(0, WardCrisis.target(friends, 0), 0);
        assertEquals(0, WardCrisis.wear(friends, 400), 0);
    }

    @Test public void aloneTheScreenAlsoStaysBroken() {
        WardStress now = new WardStress();
        for (int t = 0; t < 260; t++) {
            // Quem solta o botão no meio perde terreno, e nem por isso a tela se refaz.
            double push = t < 120 ? t / 160. : t < 160 ? .75 - (t - 120) / 80. : .25 + (t - 160) / 130.;
            WardStress next = new WardStress();
            next.follow(now, 1, 0, 0, WardCrisis.alone(push), WardCrisis.wear(push));
            assertTrue(next.worn >= now.worn);
            now = next;
        }
        assertEquals(WardCrisis.SOLO, now.worn, .01);
    }

    @Test public void platesFallOnceAndInOrder() {
        int lost = 0, all = 0;
        for (int n = -50; n <= 50; n++) for (int m = -29; m <= 29; m++) {
            if ((n + m & 1) != 0) continue;
            double level = WardStress.level(n, m);
            assertTrue(level > 0 && level < 1);
            all++;
            if (level < .5) lost++;
        }
        assertEquals(.5, lost / (double) all, .12);
        WardStress now = new WardStress(), mid = new WardStress();
        double last = -1;
        for (int t = 0; t < 120; t++) {
            WardStress next = new WardStress();
            next.follow(now, 1, 0, 0, 0, t < 20 ? 0 : .6);
            for (double u = 0; u < 1; u += .25) {
                mid.interpolate(now, next, u);
                double age = mid.fallen(.4);
                if (last >= 0 && last < WardStress.FALL - 1) assertEquals(last + .25, age, 1e-6);
                last = age;
            }
            now = next;
        }
        assertEquals(WardStress.FALL, last, 0);
    }

    @Test public void everyRoleHoldsBeforeTheReactionShot() {
        for (FriendRole role : FriendRole.values()) assertTrue(WardCrisis.holds(role) + 10 <= Effort.REACTION);
    }

    @Test public void strainRisesAndTheHelpEasesIt() {
        WardStress now = new WardStress(), next;
        int surges = 0;
        for (int t = 0; t < 110; t++) {
            next = new WardStress();
            next.follow(now, 1, 0, 0, t < 72 ? .97 : 0, 0);
            now = next;
            if (now.sound(t, false) == WardStress.SURGE) {
                surges++;
                assertTrue(t >= 72 && t < 82);
            }
            if (t == 71) assertTrue(now.fracture > .9);
        }
        assertEquals(1, surges);
        assertTrue(now.fracture < .05);
    }
}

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

    @Test public void screenAlmostBreaksUntilTheFriendHoldsIt() {
        List<Friends.Friend> friends = new ArrayList<Friends.Friend>();
        assertEquals(0, WardCrisis.target(friends, 0), 0);
        Friends.Friend one = friend(FriendRole.MANA, -1), two = friend(FriendRole.EARTH, -1);
        friends.add(one);
        friends.add(two);
        assertTrue(WardCrisis.target(friends, 0) > .9);
        assertNull(WardCrisis.mending(friends));
        one.age = WardCrisis.holds(one.role);
        assertEquals(0, WardCrisis.target(friends, .5), 0);
        assertSame(one, WardCrisis.mending(friends));
        // Volta a ceder antes do segundo, um pouco menos, e termina inteira.
        one.age = FriendRole.ACT_TICKS;
        double again = WardCrisis.target(friends, .5);
        assertTrue(again > .8 && again < .97);
        two.age = WardCrisis.holds(two.role);
        assertEquals(0, WardCrisis.target(friends, .8), 0);
        two.age = 10000;
        assertEquals(0, WardCrisis.target(friends, .8), 0);
        assertNull(WardCrisis.mending(friends));
    }

    @Test public void whoNeverHelpsDoesNotKeepTheScreenBroken() {
        List<Friends.Friend> friends = new ArrayList<Friends.Friend>();
        friends.add(friend(FriendRole.MANA, -1));
        assertEquals(0, WardCrisis.target(friends, 1), 1e-9);
        friends.get(0).id = -1;
        assertEquals(0, WardCrisis.target(friends, 0), 0);
    }

    @Test public void everyRoleHoldsBeforeTheReactionShot() {
        for (FriendRole role : FriendRole.values()) assertTrue(WardCrisis.holds(role) + 10 <= Effort.REACTION);
    }

    @Test public void crisisCracksAndTheHelpClosesIt() {
        WardStress now = new WardStress(), next;
        int surges = 0;
        for (int t = 0; t < 110; t++) {
            next = new WardStress();
            next.follow(now, 1, 0, 0, t < 72 ? .97 : 0);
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

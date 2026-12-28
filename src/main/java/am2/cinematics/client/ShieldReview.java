package am2.cinematics.client;

import am2.cinematics.ritual.ShieldRehearsal;
import am2.cinematics.scene.PlanetPressure;
import am2.cinematics.scene.Pose;
import am2.cinematics.scene.Scene;

/** Tempo local da sustentação. Buscar um instante nunca depende do último quadro exibido. */
final class ShieldReview {
    static final int END = ShieldRehearsal.END;
    private final Effort.View[] frames = new Effort.View[END + 1];
    private final Effort.View out = new Effort.View();

    ShieldReview() {
        ShieldRehearsal take = new ShieldRehearsal();
        frames[0] = new Effort.View();
        for (int i = 1; i <= END; i++) {
            take.advance();
            Effort.View frame = frames[i] = new Effort.View();
            frame.follow(frames[i - 1], take.push(), take.danger(), ShieldRehearsal.holding(i - 1) ? 1 : .35);
        }
    }

    Effort.View view(double age) {
        double time = Math.max(0, Math.min(END, age));
        int tick = (int) time;
        out.interpolate(frames[tick], frames[Math.min(tick + 1, END)], time - tick);
        return out;
    }

    boolean pose(Scene scene, double age, Pose.Key key) {
        return view(age).body(scene, scene.sustain, scene.sustain + age, key) != null;
    }

    static boolean mark(int tick) {
        return PlanetPressure.impact(tick) || tick == 54 || tick == 92 || tick == 132
                || tick == ShieldRehearsal.LET_GO || tick == ShieldRehearsal.RESUME;
    }

    static int next(int tick, int direction) {
        for (int i = tick + direction; i > 0 && i < END; i += direction) if (mark(i)) return i;
        return direction < 0 ? 0 : END;
    }
}

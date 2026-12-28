package am2.cinematics.client;

import am2.cinematics.scene.Pose;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** Short one-shot gestures. The debris channel repeats and can arrive off the render thread. */
final class GoldenTimeline {
    private static final class Gesture {
        final int source;
        final long start;
        final boolean wind;

        Gesture(int source, long start, boolean wind) {
            this.source = source;
            this.start = start;
            this.wind = wind;
        }
    }

    private final Map<Integer, Gesture> gestures = new HashMap<Integer, Gesture>();
    private long ticks;

    synchronized void clear() {
        gestures.clear();
    }

    synchronized void tick() {
        ticks++;
        if (gestures.isEmpty()) return;
        for (Iterator<Gesture> it = gestures.values().iterator(); it.hasNext(); ) {
            Gesture g = it.next();
            if (ticks - g.start >= (g.wind ? 36 : 19)) it.remove();
        }
    }

    synchronized void tornado(int caster, int source, int age) {
        if (age < 0 || age >= 36) return;
        Gesture g = gestures.get(caster);
        if (g != null && ((g.wind && g.source == source) || g.start >= ticks - age)) return;
        gestures.put(caster, new Gesture(source, ticks - age, true));
    }

    synchronized void passage(int caster) {
        gestures.put(caster, new Gesture(0, ticks, false));
    }

    synchronized boolean sample(int caster, float partial, Pose.Key out) {
        Gesture g = gestures.get(caster);
        if (g == null) return false;
        double age = ticks - g.start + (double)partial;
        if (g.wind) GoldenPose.tornado(out, age);
        else GoldenPose.passage(out, age);
        return out.weight > .001;
    }
}

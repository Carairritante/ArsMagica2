package am2.cinematics.client;

import am2.bosses.orathion.OrathionActing;
import am2.bosses.orathion.OrathionFrame;
import am2.cinematics.scene.Scene;
import am2.cinematics.scene.Scene.Channel;

/** Mesma pose para o corpo e os feixes. O tempo do roteiro para na disputa, o de respiração continua. */
final class OrathionDirection {
    private OrathionDirection() {}

    static void sample(OrathionFrame f, Scene scene, Scene.ActorKey k, double time, double anim, double wave) {
        f.reach = (float) (k.get(Channel.REACH) + .36 * wave);
        f.pull = (float) (k.get(Channel.PULL) * (1 - .18 * wave));
        f.drain = (float) k.get(Channel.DRAIN);
        f.slump = (float) k.get(Channel.SLUMP);
        f.death = (float) k.get(Channel.DEATH);
        f.planets = (float) k.get(Channel.PLANETS);
        f.gazeX = (float) k.get(Channel.GAZEX);
        f.gazeY = (float) (k.get(Channel.GAZEY) - 6 * wave);
        f.grip = (float) k.get(Channel.GRIP);
        f.aimX = (float) k.get(Channel.AIMX);
        f.aimY = (float) (k.get(Channel.AIMY) - 7 * wave);
        f.offer = (float) k.get(Channel.OFFER);
        f.offerBack = (float) k.get(Channel.OFFERBACK);
        f.bare = (float) k.get(Channel.BARE);
        f.over = (float) k.get(Channel.OVER);
        f.haul = (float) k.get(Channel.HAUL);
        f.squeeze = (float) (k.get(Channel.SQUEEZE) + .3 * wave);
        f.alpha = (float) k.alpha;
        f.time = anim;

        // Usar as marcas mesmo no ensaio mudo. Nada depende do último quadro nem dispara sons aqui.
        double age = 40, power = 0, recoil = -.34 * wave, focus = 0;
        for (Scene.Event cue : scene.events) {
            double t = time - cue.t;
            if (cue.type != Scene.Type.SOUND || t < -12 || t > 22) continue;
            String name = cue.sound;
            if (name.equals("arsmagica2:orathion.pull") || name.equals("arsmagica2:orathion.gather") || name.equals("arsmagica2:orathion.scene.grip")) {
                // No corte, a carga e a puxada são um único gesto. Evitar reiniciar no meio dele.
                if (name.endsWith(".gather") && !scene.second.isEmpty()) continue;
                age = t + 10;
                power = name.endsWith(".pull") ? 1 : .52;
            } else if (name.equals("arsmagica2:slash.rift")) {
                age = t + 8;
                power = .84;
                focus = 11 * SoloEffort.ease(t, -12, -3) * (1 - SoloEffort.ease(t, 3, 18));
                recoil += .8 * OrathionActing.impact(t);
            } else if (name.equals("arsmagica2:orathion.shield_crack")) {
                recoil += .46 * OrathionActing.impact(t);
            } else if (name.equals("arsmagica2:orathion.planet_hit") || name.equals("arsmagica2:orathion.pierce")
                    || name.equals("arsmagica2:orathion.unravel")) {
                recoil += OrathionActing.impact(t);
            }
        }
        if (f.acting == null) f.acting = new OrathionActing();
        f.acting.scene(f, age, power, Math.min(1, recoil), focus);
    }
}

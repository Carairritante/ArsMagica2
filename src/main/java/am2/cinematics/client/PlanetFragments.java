package am2.cinematics.client;

import am2.cinematics.scene.PlanetCut;
import am2.cinematics.scene.PlanetWard;
import am2.cinematics.scene.Scene;
import am2.cinematics.scene.Scene.Channel;
import java.util.Random;

/** Trajetórias locais, calculadas na preparação da cena. Nenhuma entidade ou simulação por quadro. */
final class PlanetFragments {
    private static final double TILT = Math.toRadians(PlanetCut.TILT);
    private static final double NX = Math.cos(TILT), NY = Math.sin(TILT);
    private static final int CHIPS = 48, SLABS = 20, RING = 36;
    final Piece[] pieces;
    final double start, end;
    final boolean solo;

    static PlanetFragments prepare(Scene scene) {
        Scene.Actor planet = null, slash = null;
        for (Scene.Actor a : scene.actors) {
            if (a.type == Scene.ActorType.PLANET && a.meta == 0) planet = a;
            if (a.type == Scene.ActorType.SLASH) slash = a;
        }
        if (planet == null) return null;
        if (slash == null) {
            if (!SoloEffort.launchScene(scene)) return null;
            double wide = scene.sustain + SoloEffort.LAUNCH + 4;
            return new PlanetFragments(planet, null, wide, wide + 31);
        }
        int contact = -1;
        for (Scene.ActorKey k : slash.keys) {
            if (k.open >= PlanetCut.CONTACT) { contact = k.t; break; }
        }
        if (contact < 0) return null;
        for (Scene.ActorKey k : planet.keys) {
            if (k.t > contact && k.get(Channel.SPLIT) > .01)
                return new PlanetFragments(planet, slash, contact, k.t);
        }
        return null;
    }

    private PlanetFragments(Scene.Actor planet, Scene.Actor slash, double first, double breakAt) {
        solo = slash == null;
        start = first;
        end = solo ? breakAt : breakAt + 27;
        pieces = new Piece[solo ? RING : CHIPS + SLABS];
        Random random = new Random(91027);
        Scene.ActorKey key = new Scene.ActorKey();
        for (int i = 0; i < pieces.length; i++) {
            boolean heavy = !solo && i >= CHIPS;
            int count = solo ? RING : heavy ? SLABS : CHIPS;
            double angle = (heavy ? i - CHIPS : i + .5) * 2 * Math.PI / count;
            if (angle > Math.PI) angle -= 2 * Math.PI;
            double born;
            if (solo) born = first + 9 * random.nextDouble();
            else if (heavy) born = breakAt + 3 * random.nextDouble();
            else born = crossing(slash, key, first, breakAt, Math.abs(angle));
            if (!solo && !heavy && (!slash.sample(born, key) || PlanetCut.span(key.open) < Math.abs(angle))) continue;
            if (!planet.sample(born, key) || key.get(Channel.BLOCKS) <= .5) continue;
            double life = Math.min(end - born, (heavy ? 22 : solo ? 19 : 11) + 7 * random.nextDouble());
            pieces[i] = new Piece(key, born, life, angle, solo, heavy, random);
        }
    }

    // Inverter a curva do próprio roteiro para acompanhar a frente mesmo ao buscar um tick no diretor.
    private static double crossing(Scene.Actor slash, Scene.ActorKey k, double lo, double hi, double angle) {
        if (angle <= PlanetCut.span(PlanetCut.CONTACT)) return lo;
        hi = Math.min(hi, slash.keys.get(slash.keys.size() - 1).t);
        for (int i = 0; i < 18; i++) {
            double mid = (lo + hi) * .5;
            if (slash.sample(mid, k) && PlanetCut.span(k.open) >= angle) hi = mid;
            else lo = mid;
        }
        return hi;
    }

    static final class Piece {
        final double born, life, size, spin, angle;
        final boolean heavy;
        final double[] origin = new double[3], velocity = new double[3];
        final double[] head = new double[3], tail = new double[3];
        double width, heat, turn;

        Piece(Scene.ActorKey p, double born, double life, double angle, boolean solo, boolean heavy, Random r) {
            this.born = born;
            this.life = life;
            this.angle = angle;
            this.heavy = heavy;
            double radius = p.scale * 1.012;
            double c = Math.cos(angle), s = Math.sin(angle);
            size = radius * (heavy ? .042 : solo ? .018 : .011) * (.75 + .75 * r.nextDouble());
            spin = (.08 + .17 * r.nextDouble()) * (heavy ? .45 : 1) * (r.nextBoolean() ? 1 : -1);
            double speed = radius * (.015 + .012 * r.nextDouble());
            if (solo) {
                // A faixa de crosta fica atrás do mundo que sobe, fora do eixo das mãos.
                double ring = .48 + .32 * r.nextDouble();
                origin[0] = c * ring * radius;
                origin[1] = -Math.sqrt(1 - ring * ring) * radius;
                origin[2] = s * ring * radius;
                velocity[0] = c * speed;
                velocity[1] = speed * (.04 + .24 * r.nextDouble());
                velocity[2] = s * speed;
            } else {
                int side = r.nextBoolean() ? 1 : -1;
                // Mesma ordem de rotação das metades. O X do modelo é o inverso do X da cena.
                double gap = p.get(Channel.SPLIT);
                double y = Math.toRadians(side * PlanetCut.turn(gap)), z = Math.toRadians(-side * PlanetCut.roll(gap));
                double x = NY * c * Math.cos(y) + s * Math.sin(y);
                origin[0] = -radius * (x * Math.cos(z) + NX * c * Math.sin(z)) - side * NX * gap / 2;
                origin[1] = radius * (x * Math.sin(z) - NX * c * Math.cos(z)) + side * NY * gap / 2;
                origin[2] = radius * (s * Math.cos(y) - NY * c * Math.sin(y));
                double lateral = side * speed * (heavy ? .77 : 1.18);
                velocity[0] = -NY * c * speed - NX * lateral;
                velocity[1] = -NX * c * speed + NY * lateral;
                velocity[2] = s * speed;
            }
            for (int n = 0; n < 3; n++) origin[n] += p.pos[n];
        }

        private void at(double age, double shift, double[] out) {
            double distance = age * (1 - .22 * age / life);
            for (int n = 0; n < 3; n++) out[n] = origin[n] + velocity[n] * distance;
            out[1] += shift - .052 * age * age;
        }

        /** Já nos eixos do mundo. Deslizar sobre a folha e voltar a cair ao passar da borda. */
        void deflect(PlanetWard ward, double wide) {
            if (wide <= 0) return;
            lift(head, ward, wide);
            lift(tail, ward, wide);
        }

        private void lift(double[] point, PlanetWard ward, double wide) {
            double x = point[0], z = point[2];
            double past = Math.max(0, Math.hypot(x - ward.x(), z - ward.z()) - wide);
            double floor = ward.height(wide, x, z) + width * (heavy ? 1.4 : .87) - .003 * past * past;
            point[1] = Math.max(point[1], floor);
        }

        boolean sample(double time, double shift) {
            width = 0;
            double age = time - born;
            if (age < 0 || age >= life) return false;
            double u = age / life;
            width = size * (.28 + .72 * SoloEffort.ease(age, 0, 2)) * (1 - SoloEffort.ease(u, .63, 1));
            heat = (1 - SoloEffort.ease(u, .12, .88)) * (heavy ? .76 : 1);
            turn = angle + spin * age;
            at(age, shift, head);
            at(Math.max(0, age - (heavy ? 4 : 3)), shift, tail);
            return true;
        }
    }
}

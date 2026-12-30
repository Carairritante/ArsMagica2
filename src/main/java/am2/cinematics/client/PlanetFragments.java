package am2.cinematics.client;

import am2.cinematics.scene.PlanetCuts;
import am2.cinematics.scene.PlanetWard;
import am2.cinematics.scene.Scene;
import am2.cinematics.scene.Scene.Channel;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Trajetórias locais, calculadas na preparação da cena. Nenhuma entidade ou simulação por quadro. */
final class PlanetFragments {
    /** Pedaços por corte, os da explosão, e quanto estes ficam no ar. */
    private static final int CHIPS = 16, SLABS = 84, RING = 36, FALL = 76;
    final Piece[] pieces;
    final double start, end;
    final boolean solo;

    static PlanetFragments prepare(Scene scene) {
        Scene.Actor planet = null;
        for (Scene.Actor a : scene.actors) if (a.type == Scene.ActorType.PLANET && a.meta == 0) planet = a;
        if (planet == null) return null;
        PlanetCuts cuts = new PlanetCuts(scene);
        if (!cuts.all.isEmpty()) return cut(planet, cuts);
        if (!SoloEffort.launchScene(scene)) return null;
        double wide = scene.sustain + SoloEffort.LAUNCH + 4;
        return shed(planet, wide, wide + 31);
    }

    private PlanetFragments(List<Piece> pieces, double start, double end, boolean solo) {
        this.pieces = pieces.toArray(new Piece[pieces.size()]);
        this.start = start;
        this.end = end;
        this.solo = solo;
    }

    /** A crosta de baixo que se solta quando o mundo é devolvido. */
    private static PlanetFragments shed(Scene.Actor planet, double first, double end) {
        List<Piece> out = new ArrayList<Piece>();
        Random random = new Random(91027);
        Scene.ActorKey key = new Scene.ActorKey();
        for (int i = 0; i < RING; i++) {
            double angle = (i + .5) * 2 * Math.PI / RING, born = first + 9 * random.nextDouble();
            if (!planet.sample(born, key) || key.get(Channel.BLOCKS) <= .5) continue;
            Piece p = new Piece(born, Math.min(end - born, 19 + 7 * random.nextDouble()), key.scale * .018, angle, false, random);
            double c = Math.cos(angle), s = Math.sin(angle), radius = key.scale * 1.012, speed = radius * (.015 + .012 * random.nextDouble());
            // A faixa de crosta fica atrás do mundo que sobe, fora do eixo das mãos.
            double ring = .48 + .32 * random.nextDouble();
            p.origin[0] = c * ring * radius + key.pos[0];
            p.origin[1] = -Math.sqrt(1 - ring * ring) * radius + key.pos[1];
            p.origin[2] = s * ring * radius + key.pos[2];
            p.velocity[0] = c * speed;
            p.velocity[1] = speed * (.04 + .24 * random.nextDouble());
            p.velocity[2] = s * speed;
            out.add(p);
        }
        return new PlanetFragments(out, first, end, true);
    }

    /** As lascas de cada corte, que saltam das bordas do vão, e as placas da explosão, que chovem depois dela. */
    private static PlanetFragments cut(Scene.Actor planet, PlanetCuts cuts) {
        List<Piece> out = new ArrayList<Piece>();
        Random random = new Random(91027);
        Scene.ActorKey key = new Scene.ActorKey();
        double start = Double.MAX_VALUE, end = 0;
        double[] point = new double[3], away = new double[3];
        for (PlanetCuts.Cut cut : cuts.all) {
            start = Math.min(start, cut.land);
            double wide = Math.sqrt(Math.max(0, 1 - cut.depth * cut.depth));
            for (int i = 0; i < CHIPS; i++) {
                double born = cut.land + 5 * random.nextDouble(), side = random.nextBoolean() ? 1 : -1, angle = random.nextDouble() * 2 * Math.PI;
                if (!planet.sample(born, key) || key.get(Channel.BLOCKS) <= .5) continue;
                cuts.sample(born, key.scale);
                double[] round = cut.around(angle);
                for (int n = 0; n < 3; n++) point[n] = cut.normal[n] * (cut.depth + .004 * side) + round[n] * wide;
                cuts.place(point, away);
                Piece p = new Piece(born, 13 + 12 * random.nextDouble(), key.scale * .013, angle, false, random);
                double speed = key.scale * (.010 + .013 * random.nextDouble());
                p.set(key.pos, away, key.scale * 1.012);
                for (int n = 0; n < 3; n++) p.velocity[n] = speed * (round[n] + .8 * side * cut.normal[n]);
                p.velocity[0] = -p.velocity[0];
                end = Math.max(end, born + p.life);
                out.add(p);
            }
        }
        double blast = blast(planet);
        for (int i = 0; blast >= 0 && i < SLABS; i++) {
            double born = blast + 3 * random.nextDouble(), up = 1 - 2 * (i + .5) / SLABS, round = i * 2.399963, flat = Math.sqrt(1 - up * up);
            if (!planet.sample(born, key) || key.get(Channel.BLOCKS) <= .5) continue;
            point[0] = Math.cos(round) * flat;
            point[1] = up;
            point[2] = Math.sin(round) * flat;
            Piece p = new Piece(born, FALL * (.62 + .38 * random.nextDouble()), key.scale * .040, round, true, random);
            p.set(key.pos, point, key.scale * .8);
            double speed = key.scale * (.022 + .030 * random.nextDouble());
            for (int n = 0; n < 3; n++) p.velocity[n] = speed * (n == 0 ? -point[n] : point[n]);
            end = Math.max(end, born + p.life);
            out.add(p);
        }
        return out.isEmpty() ? null : new PlanetFragments(out, start, end, false);
    }

    /** O tick em que a crosta começa a voar, ou -1. */
    static double blast(Scene.Actor planet) {
        for (int i = 1; i < planet.keys.size(); i++) if (planet.keys.get(i).get(Channel.BURST) > 0) return planet.keys.get(i - 1).t;
        return -1;
    }

    static final class Piece {
        final double born, life, size, spin, angle;
        final boolean heavy;
        /** Nos eixos da cena. */
        final double[] origin = new double[3], velocity = new double[3];
        final double[] head = new double[3], tail = new double[3];
        double width, heat, turn;

        Piece(double born, double life, double size, double angle, boolean heavy, Random r) {
            this.born = born;
            this.life = life;
            this.angle = angle;
            this.heavy = heavy;
            this.size = size * (.75 + .75 * r.nextDouble());
            spin = (.08 + .17 * r.nextDouble()) * (heavy ? .45 : 1) * (r.nextBoolean() ? 1 : -1);
        }

        /** @param at lugar nos eixos do planeta, cujo x é o contrário do x da cena */
        private void set(double[] centre, double[] at, double radius) {
            origin[0] = centre[0] - at[0] * radius;
            origin[1] = centre[1] + at[1] * radius;
            origin[2] = centre[2] + at[2] * radius;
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

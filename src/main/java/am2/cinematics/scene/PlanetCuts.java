package am2.cinematics.scene;

import am2.cinematics.scene.Scene.Channel;
import java.util.ArrayList;
import java.util.List;

/**
 * Os cortes que atravessam o planeta. Cada ator slash é um plano; os que já se abriram partem o mundo em pedaços, e
 * cada pedaço se afasta conforme o lado em que está de cada plano. O shader dos blocos faz a mesma conta.
 *
 * Tudo aqui fica nos eixos do planeta (o x é o contrário do x da cena), com o raio valendo 1.
 */
public final class PlanetCuts {
    /** Quantos planos o shader aceita. */
    public static final int MOST = 6;
    /** Quanto cada pedaço tomba, em radianos por raio de afastamento, e o eixo do tombo antes de cair no plano. */
    public static final double TUMBLE = .5;
    private static final double[] LEAN = { .36, .48, .8 };
    private static final int SIDES = 48;

    /** Um corte: o plano dele e o que está acontecendo agora. */
    public static final class Cut {
        public final Scene.Actor actor;
        /** Tick em que o espaço se abre, e em que o planeta começa a se separar. */
        public final int land;
        public final double[] normal = new double[3];
        /** Distância do plano até o centro. */
        public final double depth;
        /** O vão aberto e o brilho da linha. */
        public double gap, heat;
        private final double[] axis;

        private Cut(Scene.Actor actor, Scene.Actor planet) {
            this.actor = actor;
            int land = actor.keys.get(actor.keys.size() - 1).t;
            for (int i = 1; i < actor.keys.size(); i++) {
                if (actor.keys.get(i).get(Channel.SPLIT) <= 0) continue;
                land = actor.keys.get(i - 1).t;
                break;
            }
            this.land = land;
            Scene.ActorKey at = new Scene.ActorKey(), centre = new Scene.ActorKey();
            actor.sample(land, at);
            double tilt = Math.toRadians(at.tilt), yaw = Math.toRadians(at.yaw), flat = Math.cos(tilt), d = 0;
            normal[0] = -flat * Math.cos(yaw);
            normal[1] = -Math.sin(tilt);
            normal[2] = flat * Math.sin(yaw);
            if (planet != null && planet.sample(land, centre)) {
                d = (-(at.pos[0] - centre.pos[0]) * normal[0] + (at.pos[1] - centre.pos[1]) * normal[1]
                        + (at.pos[2] - centre.pos[2]) * normal[2]) / centre.scale;
            }
            depth = d;
            axis = cross(normal, LEAN);
        }

        /** Uma direção dentro do plano. */
        public double[] around(double angle) {
            double[] u = unit(axis), v = cross(normal, u);
            double c = Math.cos(angle), s = Math.sin(angle);
            return new double[] { u[0] * c + v[0] * s, u[1] * c + v[1] * s, u[2] * c + v[2] * s };
        }
    }

    /** Recebe cada face do miolo que ficou à mostra: um polígono convexo, já no lugar do pedaço dele. */
    public interface Faces {
        /** @param points pontos no espaço; @param flat os mesmos no plano do corte, medidos a partir do pé do centro */
        void face(Cut cut, double[][] points, double[][] flat);
    }

    public final List<Cut> all = new ArrayList<Cut>();

    public PlanetCuts(Scene scene) {
        Scene.Actor planet = null;
        for (Scene.Actor a : scene.actors) if (a.type == Scene.ActorType.PLANET && a.meta == 0) planet = a;
        for (Scene.Actor a : scene.actors) if (a.type == Scene.ActorType.SLASH && all.size() < MOST) all.add(new Cut(a, planet));
    }

    /** @param radius o raio do planeta agora, em blocos */
    public void sample(double time, double radius) {
        Scene.ActorKey key = new Scene.ActorKey();
        for (Cut cut : all) {
            // Depois do último ponto o plano continua aberto como estava.
            boolean past = time > cut.actor.keys.get(cut.actor.keys.size() - 1).t;
            boolean here = cut.actor.sample(past ? cut.actor.keys.get(cut.actor.keys.size() - 1).t : time, key);
            cut.gap = here ? key.get(Channel.SPLIT) / radius : 0;
            cut.heat = here ? key.get(Channel.HEAT) : 0;
        }
    }

    /** Se o planeta já está aberto em algum lugar. */
    public boolean open() {
        for (Cut cut : all) if (cut.gap > 0) return true;
        return false;
    }

    /** O corte que acabou de se abrir, ou nulo. */
    public Cut landed(double time) {
        Cut last = null;
        for (Cut cut : all) if (time >= cut.land && (last == null || cut.land >= last.land)) last = cut;
        return last;
    }

    /** Leva um ponto do planeta inteiro para onde o pedaço dele está. */
    public void place(double[] point, double[] out) {
        double[] sides = new double[all.size()];
        for (int i = 0; i < sides.length; i++) sides[i] = dot(point, all.get(i).normal) < all.get(i).depth ? -1 : 1;
        move(point, sides, out);
    }

    private void move(double[] point, double[] sides, double[] out) {
        double x = 0, y = 0, z = 0, a = 0, b = 0, c = 0;
        for (int i = 0; i < sides.length; i++) {
            Cut cut = all.get(i);
            double s = sides[i] * cut.gap * .5;
            x += s * cut.normal[0];
            y += s * cut.normal[1];
            z += s * cut.normal[2];
            a += s * TUMBLE * cut.axis[0];
            b += s * TUMBLE * cut.axis[1];
            c += s * TUMBLE * cut.axis[2];
        }
        double[] p = turned(point, a, b, c);
        out[0] = p[0] + x;
        out[1] = p[1] + y;
        out[2] = p[2] + z;
    }

    private static double[] turned(double[] p, double a, double b, double c) {
        double angle = Math.sqrt(a * a + b * b + c * c);
        if (angle < 1e-7) return p.clone();
        double[] k = { a / angle, b / angle, c / angle }, kp = cross(k, p);
        double cos = Math.cos(angle), sin = Math.sin(angle), along = dot(k, p) * (1 - cos);
        return new double[] { p[0] * cos + kp[0] * sin + k[0] * along, p[1] * cos + kp[1] * sin + k[1] * along,
                p[2] * cos + kp[2] * sin + k[2] * along };
    }

    /** Todas as faces do miolo: em cada plano, o disco dele repartido pelos outros, dos dois lados do vão. */
    public void faces(Faces out) {
        for (int i = 0; i < all.size(); i++) {
            Cut cut = all.get(i);
            if (cut.gap <= 0 || Math.abs(cut.depth) >= 1) continue;
            double[] u = unit(cut.axis), v = cross(cut.normal, u);
            double wide = Math.sqrt(1 - cut.depth * cut.depth);
            double[][] disc = new double[SIDES][];
            for (int k = 0; k < SIDES; k++) {
                double angle = 2 * Math.PI * k / SIDES, a = wide * Math.cos(angle), b = wide * Math.sin(angle);
                disc[k] = new double[] { u[0] * a + v[0] * b + cut.normal[0] * cut.depth, u[1] * a + v[1] * b + cut.normal[1] * cut.depth,
                        u[2] * a + v[2] * b + cut.normal[2] * cut.depth };
            }
            divide(out, cut, u, v, disc, new double[all.size()], 0);
        }
    }

    private void divide(Faces out, Cut cut, double[] u, double[] v, double[][] part, double[] sides, int next) {
        if (part.length < 3) return;
        if (next == all.size()) {
            for (int side = -1; side <= 1; side += 2) {
                sides[all.indexOf(cut)] = side;
                double[][] points = new double[part.length][3], flat = new double[part.length][];
                for (int k = 0; k < part.length; k++) {
                    flat[k] = new double[] { dot(part[k], u), dot(part[k], v) };
                    move(part[k], sides, points[k]);
                }
                out.face(cut, points, flat);
            }
            return;
        }
        Cut other = all.get(next);
        if (other == cut || other.gap <= 0) {
            // Um plano fechado não separa nada, e o lado não muda a conta.
            divide(out, cut, u, v, part, sides, next + 1);
            return;
        }
        for (int side = -1; side <= 1; side += 2) {
            sides[next] = side;
            divide(out, cut, u, v, half(part, other, side), sides, next + 1);
        }
    }

    /** A parte do polígono de um lado do plano. */
    private static double[][] half(double[][] part, Cut cut, int side) {
        List<double[]> kept = new ArrayList<double[]>();
        for (int k = 0; k < part.length; k++) {
            double[] a = part[k], b = part[(k + 1) % part.length];
            double da = side * (dot(a, cut.normal) - cut.depth), db = side * (dot(b, cut.normal) - cut.depth);
            if (da >= 0) kept.add(a);
            if (da >= 0 == db >= 0) continue;
            double s = da / (da - db);
            kept.add(new double[] { a[0] + (b[0] - a[0]) * s, a[1] + (b[1] - a[1]) * s, a[2] + (b[2] - a[2]) * s });
        }
        return kept.toArray(new double[kept.size()][]);
    }

    /**
     * A linha do corte pelo céu: passa na frente do planeta, no plano, de um lado ao outro de quem olha.
     *
     * @param eye a câmera nos eixos do planeta; @param reach meio comprimento, em raios
     * @return as duas pontas, ou nulo se a câmera está no próprio plano
     */
    public static double[][] line(Cut cut, double[] eye, double reach) {
        double[] n = cut.normal, look = unit(new double[] { -eye[0], -eye[1], -eye[2] });
        double along = dot(look, n);
        double[] in = { look[0] - along * n[0], look[1] - along * n[1], look[2] - along * n[2] };
        if (dot(in, in) < 1e-4) return null;
        in = unit(in);
        double[] run = cross(n, in);
        double[][] ends = new double[2][3];
        for (int k = 0; k < 3; k++) {
            double middle = n[k] * cut.depth - in[k];
            ends[0][k] = middle - run[k] * reach;
            ends[1][k] = middle + run[k] * reach;
        }
        return ends;
    }

    /** O mesmo corte na tela, em frações a partir do alto, para a câmera do roteiro; nulo se não aparece. */
    public double[] stroke(Scene scene, Cut cut, double time, double aspect) {
        Scene.ActorKey planet = new Scene.ActorKey();
        for (Scene.Actor a : scene.actors) if (a.type == Scene.ActorType.PLANET && a.meta == 0) a.sample(time, planet);
        Scene.Sample camera = new Scene.Sample();
        scene.sample(time, camera);
        double r = planet.scale;
        double[][] ends = line(cut, new double[] { (planet.pos[0] - camera.pos[0]) / r, (camera.pos[1] - planet.pos[1]) / r,
                (camera.pos[2] - planet.pos[2]) / r }, .5);
        if (ends == null) return null;
        double[] out = new double[4];
        for (int i = 0; i < 2; i++) {
            double[] at = ScreenLook.project(camera, new double[] { planet.pos[0] - ends[i][0] * r, planet.pos[1] + ends[i][1] * r,
                    planet.pos[2] + ends[i][2] * r }, aspect);
            if (at[2] <= 0) return null;
            out[2 * i] = at[0];
            out[2 * i + 1] = 1 - at[1];
        }
        return Math.hypot(out[2] - out[0], out[3] - out[1]) < .02 ? null : out;
    }

    static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    static double[] cross(double[] a, double[] b) {
        return new double[] { a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0] };
    }

    static double[] unit(double[] a) {
        double length = Math.sqrt(dot(a, a));
        return new double[] { a[0] / length, a[1] / length, a[2] / length };
    }
}

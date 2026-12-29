package am2.cinematics.scene;

import java.util.List;

/** Tratamento da imagem de uma cena: luz que transborda, raios, paleta e o tempo dos golpes. Não depende do jogo. */
public final class ScreenLook {
    /** Velocidade da imagem enquanto o golpe a segura. */
    private static final double HELD = .15;

    private ScreenLook() {}

    public static final class Key {
        public int t;
        /** Brilho que transborda do que é claro, raios que saem de {@link #sun}, cantos escuros e força da paleta. */
        public double bloom, shafts, vignette, grade;
        /** Cor para onde vão as sombras e as luzes, em 0..1. */
        public final double[] shadow = { .1, .03, .22 }, light = { 1, .95, .88 };
        public final double[] sun = new double[3];
        /** Luz da cena sobre quem atua, desfoque do que está fora de foco, borrão do movimento, lente e câmera na mão. */
        public double cast, blur, motion, lens, hand;
        /** Cor da luz que vem de {@link #sun} e da que recorta quem atua por trás. */
        public final double[] key = { 1, .9, .75 }, rim = { .5, .4, 1 };
        /** O que flutua no ar: quanto, se é poeira (0) ou brasa (1), a cor e o vento em blocos por tick. */
        public double air, ember;
        public final double[] mote = { 1, .9, .75 }, wind = new double[3];
        /** Ponto em foco; sem ele, quem atua. */
        public final double[] focus = new double[3];
        public boolean focused;
        /** Vale desde já, sem passar aos poucos da chave anterior: para as trocas de plano. */
        public boolean cut;

        void copy(Key k) {
            t = k.t;
            bloom = k.bloom;
            shafts = k.shafts;
            vignette = k.vignette;
            grade = k.grade;
            cast = k.cast;
            blur = k.blur;
            motion = k.motion;
            lens = k.lens;
            hand = k.hand;
            air = k.air;
            ember = k.ember;
            focused = k.focused;
            for (int i = 0; i < 3; i++) {
                shadow[i] = k.shadow[i];
                light[i] = k.light[i];
                sun[i] = k.sun[i];
                key[i] = k.key[i];
                rim[i] = k.rim[i];
                focus[i] = k.focus[i];
                mote[i] = k.mote[i];
                wind[i] = k.wind[i];
            }
        }
    }

    static void rgb(int color, double[] out) {
        for (int i = 0; i < 3; i++) out[i] = (color >> 16 - 8 * i & 255) / 255.0;
    }

    /** @return falso se a cena não trata a imagem neste instante */
    public static boolean sample(List<Key> keys, double time, Key out) {
        if (keys.isEmpty() || time < keys.get(0).t) return false;
        int i = 0;
        while (i + 1 < keys.size() && keys.get(i + 1).t <= time) i++;
        Key a = keys.get(i), b = keys.get(Math.min(i + 1, keys.size() - 1));
        out.copy(a);
        if (b == a || b.cut) return true;
        double u = (time - a.t) / (b.t - a.t);
        u = u * u * (3 - 2 * u);
        out.bloom += (b.bloom - a.bloom) * u;
        out.shafts += (b.shafts - a.shafts) * u;
        out.vignette += (b.vignette - a.vignette) * u;
        out.grade += (b.grade - a.grade) * u;
        out.cast += (b.cast - a.cast) * u;
        out.blur += (b.blur - a.blur) * u;
        out.motion += (b.motion - a.motion) * u;
        out.lens += (b.lens - a.lens) * u;
        out.hand += (b.hand - a.hand) * u;
        out.air += (b.air - a.air) * u;
        out.ember += (b.ember - a.ember) * u;
        for (int n = 0; n < 3; n++) {
            out.shadow[n] += (b.shadow[n] - a.shadow[n]) * u;
            out.light[n] += (b.light[n] - a.light[n]) * u;
            out.sun[n] += (b.sun[n] - a.sun[n]) * u;
            out.key[n] += (b.key[n] - a.key[n]) * u;
            out.rim[n] += (b.rim[n] - a.rim[n]) * u;
            out.mote[n] += (b.mote[n] - a.mote[n]) * u;
            // O vento não muda aos poucos: cada grão dá um salto quando ele muda, então só nas trocas de plano.
            if (a.focused && b.focused) out.focus[n] += (b.focus[n] - a.focus[n]) * u;
        }
        return true;
    }

    /**
     * O desfoque de uma lente focada em {@code point}: quanto borra o que está no infinito, em alturas de tela, e a
     * distância em foco (0 = foco no infinito). Quanto mais perto o assunto e mais fechado o plano, mais o fundo se
     * desfaz; num plano aberto, nada muda. Fora do quadro, quem atua deixa de mandar no foco.
     */
    public static double[] lens(Key look, Scene.Sample camera, double[] point, double aspect) {
        double[] at = project(camera, look.focused ? look.focus : point, aspect);
        double out = Math.max(Math.abs(at[0] - .5), Math.abs(at[1] - .5)) - .5;
        double sure = at[2] <= .3 ? 0 : look.focused ? 1 : Math.max(0, Math.min(1, 1 - out / .25));
        if (sure <= 0 || look.blur <= 0) return new double[] { 0, 0 };
        double reach = at[2] / sure, wide = Math.tan(Math.toRadians(camera.fov / 2));
        return new double[] { Math.min(.022, look.blur * .028 / (reach * wide)), reach };
    }

    /** O balanço de uma câmera segura na mão: guinada, altura e inclinação em graus. Igual para todos. */
    public static void sway(double clock, double amount, double[] out) {
        out[0] = amount * (.42 * Math.sin(clock * .091) + .22 * Math.sin(clock * .237 + 1.1) + .07 * Math.sin(clock * .71 + 2.3));
        out[1] = amount * (.30 * Math.sin(clock * .117 + .7) + .17 * Math.sin(clock * .283 + 2.9) + .06 * Math.sin(clock * .83));
        out[2] = amount * (.26 * Math.sin(clock * .073 + 1.9) + .10 * Math.sin(clock * .191));
    }

    /** Matrizes por colunas, como as do OpenGL. */
    public static double[] times(double[] a, double[] b) {
        double[] m = new double[16];
        for (int c = 0; c < 4; c++) for (int r = 0; r < 4; r++) for (int i = 0; i < 4; i++) m[c * 4 + r] += a[i * 4 + r] * b[c * 4 + i];
        return m;
    }

    /** @return nulo se a matriz não tem inversa */
    public static double[] inverse(double[] m) {
        double[][] w = new double[4][8];
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 4; c++) w[r][c] = m[c * 4 + r];
            w[r][4 + r] = 1;
        }
        for (int c = 0; c < 4; c++) {
            int best = c;
            for (int r = c + 1; r < 4; r++) if (Math.abs(w[r][c]) > Math.abs(w[best][c])) best = r;
            if (Math.abs(w[best][c]) < 1e-12) return null;
            double[] row = w[best];
            w[best] = w[c];
            w[c] = row;
            double by = row[c];
            for (int i = 0; i < 8; i++) row[i] /= by;
            for (int r = 0; r < 4; r++) {
                double f = w[r][c];
                if (r == c || f == 0) continue;
                for (int i = 0; i < 8; i++) w[r][i] -= f * row[i];
            }
        }
        double[] out = new double[16];
        for (int r = 0; r < 4; r++) for (int c = 0; c < 4; c++) out[c * 4 + r] = w[r][4 + c];
        return out;
    }

    /** O tremor de um impacto: ondas que nunca se repetem juntas, em vez de um zumbido parelho. Entre -1 e 1. */
    public static void quake(double clock, double[] out) {
        out[0] = .52 * Math.sin(clock * 1.13) + .31 * Math.sin(clock * 1.97 + 2.1) + .17 * Math.sin(clock * 3.31 + .4);
        out[1] = .50 * Math.sin(clock * 1.41 + 1.3) + .32 * Math.sin(clock * 2.29 + 4.2) + .18 * Math.sin(clock * 3.83);
        out[2] = .60 * Math.sin(clock * .97 + 2.7) + .40 * Math.sin(clock * 1.73 + .9);
    }

    /**
     * O tempo da imagem durante os golpes: anda devagar por {@code stop} ticks e recupera o atraso em outros tantos
     * vezes dois, sem voltar nem saltar.
     */
    public static double struck(Scene scene, double time) {
        for (Scene.Event e : scene.events) {
            if (e.type != Scene.Type.IMPACT || e.stop <= 0) continue;
            double age = time - e.t, back = e.stop * 2;
            if (age <= 0 || age >= e.stop + back) continue;
            if (age <= e.stop) return e.t + HELD * age;
            double u = (age - e.stop) / back;
            return e.t + HELD * e.stop + (e.stop + back - HELD * e.stop) * u;
        }
        return time;
    }

    /**
     * Onde um ponto local da cena aparece na tela: x e y em 0..1 a partir de baixo, e a distância até ele.
     * Negativa quando fica atrás da câmera.
     */
    public static double[] project(Scene.Sample camera, double[] point, double aspect) {
        double[] f = new double[3], d = new double[3];
        for (int i = 0; i < 3; i++) {
            f[i] = camera.look[i] - camera.pos[i];
            d[i] = point[i] - camera.pos[i];
        }
        double flat = Math.max(1e-4, Math.hypot(f[0], f[2])), length = Math.hypot(flat, f[1]);
        double ahead = (f[0] * d[0] + f[2] * d[2]) / flat;
        double depth = (ahead * flat + f[1] * d[1]) / length;
        double lens = .5 / Math.tan(Math.toRadians(camera.fov / 2)), near = Math.max(.05, Math.abs(depth));
        double right = (f[2] * d[0] - f[0] * d[2]) / flat, up = (flat * d[1] - f[1] * ahead) / length;
        double roll = Math.toRadians(camera.roll), c = Math.cos(roll), s = Math.sin(roll);
        return new double[] { .5 + lens * (right * c + up * s) / (near * aspect), .5 + lens * (up * c - right * s) / near, depth };
    }
}

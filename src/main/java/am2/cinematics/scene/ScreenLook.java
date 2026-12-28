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

        void copy(Key k) {
            t = k.t;
            bloom = k.bloom;
            shafts = k.shafts;
            vignette = k.vignette;
            grade = k.grade;
            for (int i = 0; i < 3; i++) {
                shadow[i] = k.shadow[i];
                light[i] = k.light[i];
                sun[i] = k.sun[i];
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
        if (b == a) return true;
        double u = (time - a.t) / (b.t - a.t);
        u = u * u * (3 - 2 * u);
        out.bloom += (b.bloom - a.bloom) * u;
        out.shafts += (b.shafts - a.shafts) * u;
        out.vignette += (b.vignette - a.vignette) * u;
        out.grade += (b.grade - a.grade) * u;
        for (int n = 0; n < 3; n++) {
            out.shadow[n] += (b.shadow[n] - a.shadow[n]) * u;
            out.light[n] += (b.light[n] - a.light[n]) * u;
            out.sun[n] += (b.sun[n] - a.sun[n]) * u;
        }
        return true;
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

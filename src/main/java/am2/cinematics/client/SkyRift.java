package am2.cinematics.client;

import java.util.Random;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;

/**
 * O céu partido ao meio: uma rachadura do horizonte da frente ao de trás, passando pelo
 * alto, cujas metades se afastam. É desenhada junto com o céu, em volta da câmera, então
 * fica atrás de todos os blocos e parece tão longe quanto as estrelas.
 *
 * Um ponto do céu é dado por dois ângulos: ao longo do corte (0 no horizonte da frente,
 * 90 no alto, 180 no de trás) e para o lado dele.
 */
final class SkyRift {
    private static final double RADIUS = 700;
    private static final int STEPS = 110, COLUMNS = 14, STARS = 420, BRANCHES = 34, SHARDS = 54;
    private static final double START = -7, END = 187;

    private final double[] wander = new double[STEPS + 1];
    private final double[][] jag = new double[2][STEPS + 1];
    private final double[][] stars = new double[STARS][];
    private final double[][] left = new double[STEPS + 1][2];
    private double sin, cos, open, run;

    SkyRift() {
        Random random = new Random(1907);
        for (int i = 0; i <= STEPS; i++) {
            // Ziguezague largo com lascas finas por cima.
            wander[i] = (i % 6 < 3 ? 1 : -1) * (0.5 + 1.3 * random.nextDouble()) + 1.6 * Math.sin(i * 0.21);
            for (double[] side : jag) side[i] = random.nextDouble() * (i % 3 == 0 ? 1 : 0.45);
        }
        for (int i = 0; i < STARS; i++) {
            stars[i] = new double[] { random.nextDouble(), random.nextDouble() * 2 - 1, random.nextDouble(),
                    random.nextDouble() * 6.283 };
        }
    }

    /**
     * @param run quanto da rachadura já correu pelo céu (0 a 1)
     * @param open o quanto as metades já se afastaram (0 a 1)
     */
    void draw(double run, double open, double alpha, int color, double anim, float yaw) {
        if (run <= 0 || alpha <= 0.01 || GraphicsCompat.isShadowPass()) return;
        this.run = run;
        this.open = open;
        sin = Math.sin(Math.toRadians(yaw));
        cos = Math.cos(Math.toRadians(yaw));
        for (int i = 0; i <= STEPS; i++) {
            left[i][0] = edge(i, -1);
            left[i][1] = edge(i, 1);
        }
        boolean shaderPack = GraphicsCompat.isShaderPackActive();
        int[] prevBlend = GraphicsCompat.saveBlend();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_LIGHTING_BIT | GL11.GL_POLYGON_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_CULL_FACE);
            if (!shaderPack) GL11.glDisable(GL11.GL_DEPTH_TEST);
            else {
                GL11.glEnable(GL11.GL_DEPTH_TEST);
                GL11.glDepthFunc(GL11.GL_LEQUAL);
            }
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GraphicsCompat.normalBlend();
            GL11.glShadeModel(GL11.GL_SMOOTH);
            halo(alpha, color);
            GraphicsCompat.normalBlend();
            if (open > 0.002) inside(alpha, anim);
            shards(alpha, anim);
            OrathionStage.additive();
            if (open > 0.02) sparkle(alpha, anim);
            rim(alpha, color, anim);
            branches(alpha, color, anim);
        } finally {
            GL11.glShadeModel(GL11.GL_FLAT);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(true);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glPopAttrib();
            GraphicsCompat.restoreBlend(prevBlend);
            GL11.glColor4f(1F, 1F, 1F, 1F);
        }
    }

    private static double along(double i) {
        return START + (END - START) * i / STEPS;
    }

    /** Onde a borda está, em graus para o lado (-1 esquerda, 1 direita). */
    private double edge(int i, int side) {
        double arch = Math.pow(Math.max(0, Math.sin(Math.toRadians(Math.max(0, Math.min(180, along(i)))))), 0.7);
        double half = open * (5 + 13 * arch) + 0.1;
        // As lascas aparecem conforme as metades se separam.
        half += jag[side < 0 ? 0 : 1][i] * (0.25 + 2.6 * Math.min(1, open * 2));
        // A ponta que ainda corre termina fina.
        half *= Math.max(0, Math.min(1, (run * (STEPS + 8) - i) / 8));
        return wander[i] + side * half;
    }

    private int reached() {
        return (int) Math.min(STEPS, Math.ceil(run * (STEPS + 8)));
    }

    private void point(double alongDegrees, double aside, double radius, double[] out) {
        double a = Math.toRadians(alongDegrees), b = Math.toRadians(aside);
        double ahead = Math.cos(a) * Math.cos(b), right = Math.sin(b);
        out[0] = (-cos * right - sin * ahead) * radius;
        out[1] = Math.sin(a) * Math.cos(b) * radius;
        out[2] = (-sin * right + cos * ahead) * radius;
    }

    private final double[] p = new double[3];

    private void vertex(Tessellator tess, double a, double b, int color, double alpha) {
        point(a, b, RADIUS, p);
        tess.setColorRGBA_I(color, (int) Math.max(0, Math.min(255, alpha)));
        tess.addVertex(p[0], p[1], p[2]);
    }

    /** O céu em volta escurece e se tinge, para o corte saltar mesmo de dia. */
    private void halo(double alpha, int color) {
        Tessellator tess = Tessellator.instance;
        int last = reached();
        double power = alpha * (0.25 + 0.75 * open);
        for (int side = 0; side < 2; side++) {
            int sign = side == 0 ? -1 : 1;
            tess.startDrawing(GL11.GL_TRIANGLE_STRIP);
            for (int i = 0; i <= last; i++) {
                vertex(tess, along(i), left[i][side], OrathionStage.blend(0x0A0418, color, 0.25), 190 * power);
                vertex(tess, along(i), left[i][side] + sign * 34, 0x0A0418, 0);
            }
            tess.draw();
        }
    }

    /** O lugar de onde ele olha: escuro, com nuvens de mana roubada. */
    private void inside(double alpha, double anim) {
        Tessellator tess = Tessellator.instance;
        int last = reached();
        for (int c = 0; c < COLUMNS; c++) {
            tess.startDrawing(GL11.GL_TRIANGLE_STRIP);
            for (int i = 0; i <= last; i++) {
                for (int k = 0; k < 2; k++) {
                    double u = (c + k) / (double) COLUMNS, b = left[i][0] + (left[i][1] - left[i][0]) * u;
                    vertex(tess, along(i), b, nebula(along(i), b, u, anim), 255 * alpha);
                }
            }
            tess.draw();
        }
    }

    private static int nebula(double a, double b, double u, double anim) {
        double t = anim * 0.004;
        double cloud = noise(a * 0.055 + t, b * 0.09, 3) * 0.6 + noise(a * 0.13 - t, b * 0.21 + t, 11) * 0.4;
        double hue = noise(a * 0.03 + 40, b * 0.05 - t, 23);
        int light = OrathionStage.blend(OrathionStage.blend(0x2F5BFF, 0x9A2BFF, hue * 1.6), 0xFF4FD0, hue * 1.8 - 1);
        double wall = Math.min(1, 6 * Math.min(u, 1 - u));
        return OrathionStage.blend(0x04010B, light, Math.max(0, cloud * 1.9 - 0.62) * (0.35 + 0.65 * wall));
    }

    private static double noise(double x, double y, int seed) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        double fx = x - ix, fy = y - iy;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        double top = hash(ix, iy, seed) * (1 - fx) + hash(ix + 1, iy, seed) * fx;
        double bottom = hash(ix, iy + 1, seed) * (1 - fx) + hash(ix + 1, iy + 1, seed) * fx;
        return top * (1 - fy) + bottom * fy;
    }

    private static double hash(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 144665;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535.0;
    }

    private void sparkle(double alpha, double anim) {
        int last = reached();
        for (double[] s : stars) {
            int i = (int) (s[0] * STEPS);
            if (i > last) continue;
            double middle = (left[i][0] + left[i][1]) / 2, half = (left[i][1] - left[i][0]) / 2 - 0.8, b = s[1] * 19;
            if (Math.abs(b) > half) continue;
            double light = 0.5 + 0.5 * Math.sin(anim * 0.17 + s[3]);
            point(along(s[0] * STEPS), middle + b, RADIUS, p);
            OrathionStage.star(p, 1.6 + 5.5 * s[2] * s[2] * s[2] + 1.2 * light,
                    s[2] > 0.8 ? 0xE9B8FF : s[2] > 0.4 ? 0xFFFFFF : 0x8FC8FF, (int) (alpha * (110 + 145 * light)));
        }
    }

    /** As bordas em brasa: um fio branco, a cor em volta e a luz que vaza. */
    private void rim(double alpha, int color, double anim) {
        Tessellator tess = Tessellator.instance;
        int last = reached();
        double shine = alpha * (0.8 + 0.2 * Math.sin(anim * 0.5));
        double[] out = { 9, 1.7, 0.42 }, in = { 2.5, 0.8, 0.22 }, power = { 90, 190, 255 };
        int[] colors = { color, 0xC98BFF, 0xFFFFFF };
        for (int side = 0; side < 2; side++) {
            int sign = side == 0 ? -1 : 1;
            for (int pass = 0; pass < 3; pass++) {
                double grow = 0.45 + 0.55 * Math.min(1, open * 3);
                for (int half = 0; half < 2; half++) {
                    double reach = half == 0 ? sign * out[pass] * grow : -sign * in[pass] * grow;
                    tess.startDrawing(GL11.GL_TRIANGLE_STRIP);
                    for (int i = 0; i <= last; i++) {
                        double run = 0.75 + 0.25 * Math.sin(i * 0.7 - anim * 0.45 + side * 2);
                        vertex(tess, along(i), left[i][side], colors[pass], power[pass] * shine * run);
                        vertex(tess, along(i), left[i][side] + reach, colors[pass], 0);
                    }
                    tess.draw();
                }
            }
        }
    }

    /** Rachaduras menores que saem do corte e quebram as duas metades. */
    private void branches(double alpha, int color, double anim) {
        for (int n = 0; n < BRANCHES; n++) {
            Random random = new Random(n * 7717L + 5);
            int i = 4 + random.nextInt(STEPS - 8), side = n % 2;
            double grown = Math.max(0, Math.min(1, (run * (STEPS + 8) - i) / 26));
            if (grown <= 0) continue;
            double a = along(i), b = left[i][side], heading = (side == 0 ? Math.PI : 0) + (random.nextDouble() - 0.5) * 1.5;
            double step = (0.9 + 2.1 * random.nextDouble()) * grown * (0.7 + 0.5 * open);
            double[][] line = new double[11][3];
            for (double[] at : line) {
                point(a, b, RADIUS, at);
                double turn = heading + (random.nextDouble() - 0.5) * 1.7;
                b += Math.cos(turn) * step;
                a += Math.sin(turn) * step;
            }
            double flick = 0.6 + 0.4 * Math.sin(anim * 0.6 + n * 1.9);
            OrathionStage.ribbon(line, 11, color, 110 * alpha * flick, anim, n, false);
            OrathionStage.ribbon(line, 2.6, 0xF2DDFF, 235 * alpha * flick, anim, n, false);
        }
    }

    /** Cacos do próprio céu, soltos das bordas, girando para dentro do corte. */
    private void shards(double alpha, double anim) {
        if (open < 0.02) return;
        Tessellator tess = Tessellator.instance;
        int last = reached();
        for (int n = 0; n < SHARDS; n++) {
            Random random = new Random(n * 9311L + 77);
            int i = 3 + random.nextInt(STEPS - 6), side = n % 2, sign = side == 0 ? 1 : -1;
            if (i > last) continue;
            double drift = (random.nextDouble() * 0.55 + 0.02) * (left[i][1] - left[i][0]) * Math.min(1, open * 1.4);
            double size = (0.35 + 1.5 * Math.pow(random.nextDouble(), 2)) * Math.min(1, open * 3);
            double a = along(i) + 1.4 * Math.sin(anim * 0.012 + n), b = left[i][side] + sign * drift;
            double spin = random.nextDouble() * 6.283 + anim * 0.014 * (random.nextDouble() - 0.5) * 3;
            double flat = 0.35 + 0.65 * Math.abs(Math.cos(anim * 0.02 + n * 1.3));
            double[][] corner = new double[5][];
            for (int c = 0; c < 5; c++) {
                double w = spin + c * 1.2566, r = size * (0.55 + 0.6 * random.nextDouble());
                corner[c] = new double[] { a + Math.sin(w) * r * flat, b + Math.cos(w) * r };
            }
            tess.startDrawing(GL11.GL_TRIANGLE_FAN);
            for (int c = 0; c < 5; c++) {
                vertex(tess, corner[c][0], corner[c][1], c < 2 ? 0x2A3D78 : 0x0B1030, 245 * alpha);
            }
            tess.draw();
            GL11.glLineWidth(1.6F);
            tess.startDrawing(GL11.GL_LINE_LOOP);
            for (double[] c : corner) vertex(tess, c[0], c[1], 0xD9B0FF, 210 * alpha);
            tess.draw();
        }
        GL11.glLineWidth(1);
    }
}

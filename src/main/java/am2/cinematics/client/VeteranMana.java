package am2.cinematics.client;

import java.util.Random;

/**
 * Toda a mana em volta correndo para a mão do veterano antes do Corte do Mundo: ela vem do ar, do chão e da tela,
 * enrola-se no braço e se aperta até caber num fio. Tudo depende só do tempo da cena.
 */
final class VeteranMana {
    private static final double TWO_PI = 2 * Math.PI;
    private static final int STREAMS = 44, STEPS = 22;
    private static final int[] COLORS = { 0x6FC8FF, 0xC77DFF, 0xFFD27A, 0x9FF0FF, 0xE6B8FF };

    private VeteranMana() {}

    /**
     * @param palm a palma, a partir da câmera; @param floor os pés
     * @param charge 0 a 1: até .7 ela se junta, daí em diante se aperta
     */
    static void draw(double[] palm, double[] floor, double charge, double anim) {
        if (charge <= .01) return;
        double come = SoloEffort.ease(charge, 0, .25), tight = SoloEffort.ease(charge, .7, 1), flow = come * (1 - .85 * tight);
        OrathionStage.additive();
        Random random = new Random(4417);
        double[][] line = new double[STEPS + 1][3];
        for (int i = 0; i < STREAMS; i++) {
            double round = random.nextDouble() * TWO_PI, high = random.nextDouble(), far = 9 + 34 * random.nextDouble();
            double spin = 1.6 + 2.6 * random.nextDouble(), own = random.nextDouble(), pace = .016 + .014 * random.nextDouble();
            boolean ground = i % 4 == 0;
            // Cada fio é uma ponta que corre de longe até a palma, com a cauda atrás.
            double head = (own + anim * pace * (1 + 1.4 * charge)) % 1, tail = .34;
            for (int k = 0; k <= STEPS; k++) {
                double s = Math.max(0, Math.min(1, head * (1 + tail) - tail + tail * k / STEPS));
                double left = (1 - s) * (1 - s), reach = far * left, turn = round + spin * s * s;
                double rise = ground ? .15 + (palm[1] - floor[1]) * s * s : (palm[1] - floor[1]) + (2 + 30 * high) * left;
                line[k][0] = palm[0] + Math.cos(turn) * reach;
                line[k][1] = floor[1] + rise;
                line[k][2] = palm[2] + Math.sin(turn) * reach;
            }
            double shine = Math.sin(Math.PI * Math.min(1, head * 1.1)) * flow;
            int color = COLORS[i % COLORS.length];
            OrathionStage.ribbon(line, .05 + .16 * (1 - head), color, 150 * shine, anim, i, false);
            OrathionStage.ribbon(line, .016 + .045 * (1 - head), 0xFFFFFF, 220 * shine, anim, i, false);
        }
        // O chão responde: anéis que se fecham nos pés dele.
        for (int ring = 0; ring < 4; ring++) {
            double u = (anim * .022 + ring / 4.) % 1, wide = .5 + 11 * (1 - u) * (1 - u);
            circle(floor, wide, .04, .05 + .10 * (1 - u), ring % 2 == 0 ? 0xC77DFF : 0x6FC8FF, 190 * flow * Math.sin(Math.PI * u), anim, ring);
        }
        // Na palma: cresce, treme, e de repente cabe num ponto.
        double size = (.10 + .26 * SoloEffort.ease(charge, .05, .7)) * (1 - .72 * tight) * (1 + .07 * Math.sin(anim * 1.7));
        OrathionStage.star(palm, size * 4, 0x8A3CFF, light(120 * come));
        OrathionStage.star(palm, size * 1.9, 0x8FD8FF, light(170 * come));
        OrathionStage.star(palm, size, 0xFFFFFF, light(255 * come));
        for (int k = 0; k < 7; k++) {
            // Faíscas curtas que trocam de lugar a cada dois ticks.
            Random spark = new Random(k * 977L + (long) (anim / 2) * 31L);
            double[][] bolt = new double[5][3];
            double round = spark.nextDouble() * TWO_PI, up = spark.nextDouble() * 2 - 1, reach = size * (1.5 + 2.4 * spark.nextDouble());
            for (int p = 0; p < 5; p++) {
                double s = p / 4., jag = p == 0 ? 0 : .22 * reach;
                bolt[p][0] = palm[0] + Math.cos(round) * reach * s + jag * (spark.nextDouble() - .5);
                bolt[p][1] = palm[1] + up * reach * s + jag * (spark.nextDouble() - .5);
                bolt[p][2] = palm[2] + Math.sin(round) * reach * s + jag * (spark.nextDouble() - .5);
            }
            OrathionStage.ribbon(bolt, .035, 0xD8C4FF, 235 * come, anim, k, false);
        }
        if (tight <= 0) return;
        // O fio: uma linha fina de luz que atravessa a palma, já do feitio do corte.
        double[][] blade = new double[9][];
        double reach = 2.6 * tight;
        for (int k = 0; k <= 8; k++) {
            double s = k / 4. - 1;
            blade[k] = new double[] { palm[0] + s * reach * .35, palm[1] + s * reach, palm[2] };
        }
        OrathionStage.ribbon(blade, .16, 0x8A3CFF, 200 * tight, anim, 1, false);
        OrathionStage.ribbon(blade, .045, 0xFFFFFF, 255 * tight, anim, 2, false);
    }

    private static void circle(double[] floor, double radius, double up, double width, int color, double alpha, double anim, int seed) {
        double[][] line = new double[41][];
        for (int i = 0; i <= 40; i++) {
            double a = TWO_PI * i / 40;
            line[i] = new double[] { floor[0] + Math.cos(a) * radius, floor[1] + up, floor[2] + Math.sin(a) * radius };
        }
        OrathionStage.ribbon(line, width, color, alpha, anim, seed, false);
    }

    private static int light(double alpha) {
        return (int) Math.max(0, Math.min(255, alpha));
    }
}

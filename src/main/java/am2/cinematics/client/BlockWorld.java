package am2.cinematics.client;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * O mundo vivo feito de blocos: os mesmos continentes do planeta liso (sai do mesmo ruído), com
 * mares, praias, florestas, desertos, montanhas nevadas e aldeias, tudo de pé para fora do centro.
 * Só contas e memória, sem placa de vídeo, para ser montado em outra thread.
 *
 * Perto do ponto de baixo, que é o que chega ao jogador, uma célula é um bloco do jogo. Mais longe elas
 * têm dois e quatro blocos de lado, senão um planeta deste tamanho não caberia na memória.
 */
final class BlockWorld {
    /** Raio do nível do mar, em blocos. */
    static final int RADIUS = 320;
    /** Altura do que pode haver acima do mar e fundura do que é guardado abaixo dele, em blocos. */
    private static final int ABOVE = 54, BELOW = 6;
    /** Lado, em células, de cada pedaço desenhado de uma vez. */
    private static final int PIECE = 38;
    static final int STRIDE = 20;
    /** Lado de um bloco de nuvem. */
    static final int CLOUD = 9;
    /**
     * Inclinação do planeta liso ({@link OrathionStage}) e o instante dele que estes blocos copiam. Escolhidos
     * para o lado de baixo, o que o jogador vê de perto, ser terra verde com costa e montanhas.
     */
    static final double TILT = 110, TIME = 5080;
    /** Lado da célula e o ângulo, a partir do ponto de baixo, em que cada nível de detalhe acaba. */
    private static final int[] UNITS = { 1, 2, 4 };
    private static final double[] ENDS = { Math.toRadians(32), Math.toRadians(72), Math.PI };

    static final int GRASS = 1, DIRT = 2, STONE = 3, SAND = 4, WATER = 5, SNOWY = 6, GRAVEL = 7, LOG = 8, LEAVES = 9,
            SPRUCE_LOG = 10, SPRUCE_LEAVES = 11, PLANKS = 12, COBBLE = 13, LAMP = 14, SANDSTONE = 15, ICE = 16, SNOW = 17,
            COAL = 18, IRON = 19, BIRCH_LOG = 20, BIRCH_LEAVES = 21, ROOF = 22, CACTUS = 23, HAY = 24, FOREST = 25, KINDS = 26;
    /** Cor de cada tipo; branco quando a textura já vem colorida. */
    private static final int[] TOP_TINT = new int[KINDS], TINT = new int[KINDS];

    static {
        java.util.Arrays.fill(TOP_TINT, 0xFFFFFF);
        java.util.Arrays.fill(TINT, 0xFFFFFF);
        TOP_TINT[GRASS] = 0x91C95A;
        TOP_TINT[FOREST] = 0x6DB84A;
        TINT[LEAVES] = TOP_TINT[LEAVES] = 0x58B233;
        TINT[SPRUCE_LEAVES] = TOP_TINT[SPRUCE_LEAVES] = 0x619961;
        TINT[BIRCH_LEAVES] = TOP_TINT[BIRCH_LEAVES] = 0x8CB85C;
    }

    /** Um pedaço do planeta: onde está, o tamanho e quais vértices são dele. */
    static final class Piece {
        float x, y, z, reach;
        int unit, first, count;
    }

    final List<Piece> pieces = new ArrayList<Piece>();
    ByteBuffer vertices, clouds;
    int cloudCount;

    /** O nível de detalhe sendo montado: lado da célula, tamanho da caixa e onde fica o centro dentro dela. */
    private int unit;
    private final int[] size = new int[3], middle = new int[3];
    private double from, to;
    private byte[] cells;
    private final float[] noise;
    private final int grain;
    /** Por tipo e lado (0 cima, 1 lado, 2 baixo): u e v mínimos e máximos no atlas do jogo. */
    private final float[][][] looks;
    private final Random random = new Random(41);

    /** @param noise cubo de ruído do planeta liso, com {@code grain} pontos de lado */
    BlockWorld(float[] noise, int grain, float[][][] looks) {
        this.noise = noise;
        this.grain = grain;
        this.looks = looks;
        ByteBuffer out = ByteBuffer.allocate(64000000).order(ByteOrder.nativeOrder());
        for (int level = 0; level < UNITS.length; level++) {
            box(level);
            terrain();
            if (unit < 4) {
                villages();
                trees();
            } else {
                bushes();
            }
            mesh(out);
        }
        cells = null;
        out.flip();
        vertices = ByteBuffer.allocateDirect(out.remaining()).order(ByteOrder.nativeOrder());
        vertices.put(out).flip();
        cloudMesh();
    }

    // ---------------------------------------------------------------- o terreno

    /** Guarda só a caixa onde este nível aparece. */
    private void box(int level) {
        unit = UNITS[level];
        from = level == 0 ? 0 : ENDS[level - 1];
        to = ENDS[level];
        double outer = RADIUS + ABOVE, wide = (to > Math.PI / 2 ? 1 : Math.sin(to)) * outer + 4 * unit;
        double top = to > 3 ? outer + 4 : -Math.cos(to) * (RADIUS - BELOW) + 4 * unit, bottom = -outer - 4;
        middle[0] = middle[2] = (int) Math.ceil(wide / unit);
        middle[1] = (int) Math.ceil(-bottom / unit);
        size[0] = size[2] = middle[0] * 2;
        size[1] = (int) Math.ceil(top / unit) + middle[1];
        cells = new byte[size[0] * size[1] * size[2]];
    }

    private int at(int x, int y, int z) {
        return (z * size[1] + y) * size[0] + x;
    }

    private double centre(int cell, int axis) {
        return (cell + .5 - middle[axis]) * unit;
    }

    private boolean inside(int[] p, int margin) {
        for (int k = 0; k < 3; k++) if (p[k] < margin || p[k] >= size[k] - margin) return false;
        return true;
    }

    /** O mesmo que texture3D com filtro linear e repetição, no shader do planeta. */
    private double texture(double x, double y, double z) {
        x = x * grain - 0.5;
        y = y * grain - 0.5;
        z = z * grain - 0.5;
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y), z0 = (int) Math.floor(z), mask = grain - 1;
        double fx = x - x0, fy = y - y0, fz = z - z0, sum = 0;
        for (int k = 0; k < 8; k++) {
            int cx = x0 + (k & 1) & mask, cy = y0 + (k >> 1 & 1) & mask, cz = z0 + (k >> 2) & mask;
            sum += noise[(cz * grain + cy) * grain + cx] * ((k & 1) == 0 ? 1 - fx : fx) * ((k & 2) == 0 ? 1 - fy : fy)
                    * ((k & 4) == 0 ? 1 - fz : fz);
        }
        return sum;
    }

    private double fbm(double x, double y, double z) {
        return texture(x * .11, y * .11, z * .11) * .62 + texture(x * .37 + .3, y * .37 + .3, z * .37 + .3) * .25
                + texture(x * 1.21 + .7, y * 1.21 + .7, z * 1.21 + .7) * .13;
    }

    private double field(double[] q, double size, double shift) {
        return fbm(q[0] * size + shift, q[1] * size + shift, q[2] * size + shift);
    }

    private static final double COS = Math.cos(Math.toRadians(TILT)), SIN = Math.sin(Math.toRadians(TILT)),
            TURN_COS = Math.cos(TIME * .00109083), TURN_SIN = Math.sin(TIME * .00109083);

    /** De uma direção nos eixos dos blocos para o ponto do ruído que o shader usa. Deixa a latitude em q[3]. */
    private static void look(double x, double y, double z, double[] q) {
        double mx = x * COS - y * SIN, my = x * SIN + y * COS;
        q[0] = TURN_COS * mx + TURN_SIN * z + 13.7;
        q[1] = my + 21.3;
        q[2] = -TURN_SIN * mx + TURN_COS * z + 9.1;
        q[3] = my;
    }

    /** Altura do chão acima do mar; negativa no fundo dele. */
    private static double height(double h) {
        double land = h - .512;
        if (land < 0) return -1;
        double rise = Math.min(1, land / .012) * 1.4 + land * 46;
        if (h > .595) rise += (h - .595) * (h - .595) * 3600;
        return Math.min(36, rise);
    }

    private void terrain() {
        double[] q = new double[4];
        for (int z = 0; z < size[2]; z++) for (int y = 0; y < size[1]; y++) for (int x = 0; x < size[0]; x++) {
            double cx = centre(x, 0), cy = centre(y, 1), cz = centre(z, 2), r = Math.sqrt(cx * cx + cy * cy + cz * cz);
            if (r > RADIUS + 40) continue;
            double angle = Math.acos(Math.max(-1, Math.min(1, -cy / r))), spare = 6.0 * unit / RADIUS;
            if (r < RADIUS - BELOW || angle < from - spare || angle > to + spare) {
                if (r < RADIUS) cells[at(x, y, z)] = STONE;
                continue;
            }
            look(cx / r, cy / r, cz / r, q);
            double h = field(q, 2.6, 3), up = height(h);
            // Colinas e ondas, para as planícies não serem lisas demais.
            if (up > 0) up = Math.max(.6, up + ((field(q, 11, 5) - .5) * 22 + (field(q, 34, 8) - .5) * 6) * Math.min(1, up / 5));
            // Perto do ponto de baixo não há montanhas: elas furariam o escudo e a arena.
            double most = 6 + 30 * Math.max(0, Math.min(1, (angle - .22) / .4));
            if (up > most * .5) up = most * (1 - .25 * most / up);
            double depth = RADIUS + up - r;
            boolean frozen = Math.max(q[3], -.76 * q[3]) + .1 * h > .83;
            if (depth < 0) {
                if (r < RADIUS - .5 * unit) cells[at(x, y, z)] = (byte) (frozen ? ICE : WATER);
                continue;
            }
            if (up < 0) {
                cells[at(x, y, z)] = (byte) (r > RADIUS - 1.6 * unit ? frozen ? ICE : WATER : SAND);
                continue;
            }
            boolean top = depth < 1.1 * unit, soil = depth < 3.5 * unit;
            double heat = field(q, 1.7, 11), wet = field(q, 2.9, 40);
            int kind;
            if (up < 2.1) kind = soil ? SAND : STONE;
            else if (up > 21 || frozen && up > 12) kind = soil ? SNOW : STONE;
            else if (up > 13.5) kind = STONE;
            else if (frozen) kind = top ? SNOWY : soil ? DIRT : STONE;
            else if (heat > .60) kind = depth < 2.2 * unit ? SAND : SANDSTONE;
            else kind = top ? wet > .5 ? FOREST : GRASS : soil ? DIRT : STONE;
            if (kind == STONE) {
                int luck = random.nextInt(90);
                if (luck < 3) kind = COAL;
                else if (luck == 3) kind = IRON;
                else if (luck < 7) kind = GRAVEL;
            }
            cells[at(x, y, z)] = (byte) kind;
        }
    }

    // ---------------------------------------------------------------- o que fica de pé no chão

    /** Um lugar no chão: o eixo que é "para cima" ali e o topo da coluna. */
    private final int[] spot = new int[3];
    private int axis, side;

    /** Acha o chão na direção dada. @return o tipo do bloco de cima, ou 0 se é inclinado demais */
    private int ground(double x, double y, double z) {
        double angle = Math.acos(Math.max(-1, Math.min(1, -y)));
        if (angle < from || angle > to) return 0;
        double ax = Math.abs(x), ay = Math.abs(y), az = Math.abs(z), most = Math.max(ax, Math.max(ay, az));
        if (most < .66) return 0;
        axis = most == ax ? 0 : most == ay ? 1 : 2;
        side = (axis == 0 ? x : axis == 1 ? y : z) > 0 ? 1 : -1;
        spot[0] = (int) Math.floor(x * RADIUS / unit) + middle[0];
        spot[1] = (int) Math.floor(y * RADIUS / unit) + middle[1];
        spot[2] = (int) Math.floor(z * RADIUS / unit) + middle[2];
        return drop();
    }

    private int drop() {
        spot[axis] = side > 0 ? size[axis] - 2 : 1;
        if (!inside(spot, 1)) return 0;
        for (; spot[axis] > 0 && spot[axis] < size[axis] - 1; spot[axis] -= side) {
            int kind = cells[at(spot[0], spot[1], spot[2])];
            if (kind != 0) return kind;
        }
        return 0;
    }

    /** Põe um bloco a partir de {@link #spot}: dois passos pelo chão e um para cima. */
    private void put(int i, int j, int up, int kind, boolean over) {
        int[] p = spot.clone();
        p[(axis + 1) % 3] += i;
        p[(axis + 2) % 3] += j;
        p[axis] += up * side;
        if (!inside(p, 1)) return;
        int index = at(p[0], p[1], p[2]);
        if (over || cells[index] == 0) cells[index] = (byte) kind;
    }

    private void trees() {
        double low = -Math.cos(from), high = -Math.cos(to);
        int tries = (int) (2 * Math.PI * RADIUS * RADIUS * (high - low) / (unit * unit) / 17);
        double[] q = new double[4];
        for (int i = 0; i < tries; i++) {
            double y = low + (high - low) * (i + .5) / tries, flat = Math.sqrt(1 - y * y), a = i * 2.399963 + random.nextDouble() * .02;
            double x = flat * Math.cos(a), z = flat * Math.sin(a);
            int soil = ground(x, y, z);
            if (soil == SAND) {
                look(x, y, z, q);
                if (random.nextInt(9) == 0 && field(q, 1.7, 11) > .60) for (int up = 1; up < 3 + random.nextInt(2); up++) put(0, 0, up, CACTUS, false);
                continue;
            }
            if (soil != GRASS && soil != FOREST && soil != SNOWY) continue;
            if (random.nextInt(100) >= (soil == FOREST ? 62 : soil == GRASS ? 9 : 26)) continue;
            boolean pine = soil == SNOWY, birch = !pine && random.nextInt(5) == 0;
            int trunk = pine ? 6 + random.nextInt(2) : 4 + random.nextInt(2);
            int log = pine ? SPRUCE_LOG : birch ? BIRCH_LOG : LOG, leaf = pine ? SPRUCE_LEAVES : birch ? BIRCH_LEAVES : LEAVES;
            for (int up = 1; up <= trunk; up++) put(0, 0, up, log, true);
            for (int up = pine ? 2 : trunk - 1; up <= trunk + 1; up++) {
                int wide = pine ? up > trunk ? 0 : (trunk - up) % 2 + 1 : up >= trunk ? 1 : 2;
                if (pine && up == trunk + 1) wide = 0;
                if (!pine && up == trunk - 1) for (int c = 0; c < 25; c++) put(c / 5 - 2, c % 5 - 2, up - 1, leaf, false);
                for (int m = -wide; m <= wide; m++) for (int n = -wide; n <= wide; n++) {
                    boolean corner = Math.abs(m) == wide && Math.abs(n) == wide && wide > 0;
                    if (corner && (pine || up > trunk || random.nextInt(3) == 0)) continue;
                    put(m, n, up, leaf, false);
                }
            }
        }
    }

    /** De longe, uma floresta é só um relevo de folhas. */
    private void bushes() {
        int[] p = new int[3];
        for (int z = 1; z < size[2] - 1; z++) for (int y = 1; y < size[1] - 1; y++) for (int x = 1; x < size[0] - 1; x++) {
            int kind = cells[at(x, y, z)];
            if (kind != FOREST && kind != SNOWY || random.nextInt(100) >= (kind == FOREST ? 42 : 18)) continue;
            double cx = centre(x, 0), cy = centre(y, 1), cz = centre(z, 2), ax = Math.abs(cx), ay = Math.abs(cy), az = Math.abs(cz);
            int up = ax >= ay && ax >= az ? 0 : ay >= az ? 1 : 2;
            p[0] = x;
            p[1] = y;
            p[2] = z;
            p[up] += (up == 0 ? cx : up == 1 ? cy : cz) > 0 ? 1 : -1;
            if (inside(p, 1) && cells[at(p[0], p[1], p[2])] == 0) cells[at(p[0], p[1], p[2])] = (byte) (kind == FOREST ? LEAVES : SPRUCE_LEAVES);
        }
    }

    private void villages() {
        double low = -Math.cos(from), high = -Math.cos(to);
        int tries = (int) (2 * Math.PI * RADIUS * RADIUS * (high - low) / (unit * unit) / 5200);
        for (int i = 0; i < tries; i++) {
            double y = low + (high - low) * (i + .5) / tries, flat = Math.sqrt(1 - y * y), a = i * 2.399963;
            double x = flat * Math.cos(a), z = flat * Math.sin(a);
            int soil = ground(x, y, z);
            if (soil != GRASS && soil != FOREST) continue;
            int homeAxis = axis, homeSide = side, houses = 0;
            int[] home = spot.clone();
            for (int n = 0; n < 16 && houses < 7; n++) {
                double turn = n * 2.399963, far = 5 + 3.6 * Math.sqrt(n * 2);
                int di = (int) (Math.cos(turn) * far), dj = (int) (Math.sin(turn) * far);
                axis = homeAxis;
                side = homeSide;
                if (!level(home, di, dj)) continue;
                house(n);
                houses++;
                path(home, di, dj);
            }
        }
    }

    /** Vai para um lugar a passos da aldeia e diz se cabe uma casa ali. */
    private boolean level(int[] home, int di, int dj) {
        int low = 99, high = -99;
        for (int m = -3; m <= 3; m += 3) for (int n = -3; n <= 3; n += 3) {
            if (!step(home, di + m, dj + n)) return false;
            int soil = drop(), up = (spot[axis] - home[axis]) * side;
            if (soil != GRASS && soil != FOREST && soil != GRAVEL) return false;
            low = Math.min(low, up);
            high = Math.max(high, up);
        }
        if (high - low > 3) return false;
        step(home, di, dj);
        spot[axis] = home[axis] + high * side;
        return true;
    }

    private boolean step(int[] home, int di, int dj) {
        System.arraycopy(home, 0, spot, 0, 3);
        spot[(axis + 1) % 3] += di;
        spot[(axis + 2) % 3] += dj;
        return inside(spot, 5);
    }

    private void house(int seed) {
        boolean tower = seed % 6 == 5;
        int tall = tower ? 7 : 3, roof = seed % 3 == 1 ? ROOF : SPRUCE_LOG;
        for (int m = -2; m <= 2; m++) for (int n = -2; n <= 2; n++) {
            for (int up = -4; up <= 0; up++) put(m, n, up, COBBLE, true);
            boolean edge = Math.abs(m) == 2 || Math.abs(n) == 2, corner = Math.abs(m) == 2 && Math.abs(n) == 2;
            if (!edge) continue;
            for (int up = 1; up <= tall; up++) {
                int wall = corner ? LOG : tower ? COBBLE : PLANKS;
                if (!corner && (m == 0 || n == 0) && up % 3 == 2) wall = LAMP;
                if (m == 2 && n == 0 && up < 3) wall = SPRUCE_LOG;
                put(m, n, up, wall, true);
            }
        }
        for (int layer = 0; layer < 4; layer++) {
            int wide = 3 - layer;
            for (int m = -wide; m <= wide; m++) for (int n = -wide; n <= wide; n++) put(m, n, tall + 1 + layer, roof, true);
        }
        if (seed % 4 == 2) for (int c = 0; c < 4; c++) put(4 + c % 2, -1 + c / 2, 1, HAY, false);
    }

    private void path(int[] home, int di, int dj) {
        for (int s = 0; s <= 20; s++) {
            if (!step(home, di * s / 20, dj * s / 20)) return;
            int soil = drop();
            if (soil == GRASS || soil == FOREST) cells[at(spot[0], spot[1], spot[2])] = GRAVEL;
        }
    }

    // ---------------------------------------------------------------- a malha

    private static boolean leafy(int kind) {
        return kind == LEAVES || kind == SPRUCE_LEAVES || kind == BIRCH_LEAVES;
    }

    private boolean solid(int x, int y, int z) {
        int kind = cells[at(x, y, z)];
        return kind != 0 && !leafy(kind);
    }

    private static final int[][] STEP = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };

    /** Linhas de rachadura com a mesma espessura em toda parte, como no shader. */
    private double line(double[] q, double size, double shift) {
        double e = .12 / size, f = field(q, size, shift), slope = 0;
        for (int k = 0; k < 3; k++) {
            q[k] += e;
            double d = (field(q, size, shift) - f) / .12;
            q[k] -= e;
            slope += d * d;
        }
        return Math.abs(f - .5) / Math.max(Math.sqrt(slope), .22);
    }

    private int crack(double x, double y, double z, double[] q) {
        double r = Math.sqrt(x * x + y * y + z * z);
        look(x / r, y / r, z / r, q);
        double v = Math.min(line(q, 3.7, 20) / 3.7, line(q, 8.3, 31) / 8.3 * 2.2);
        return (int) (255 * Math.max(0, 1 - v / .04));
    }

    private void mesh(ByteBuffer out) {
        double[] q = new double[4];
        int[] shade = new int[4];
        for (int pz = 0; pz < size[2]; pz += PIECE) for (int py = 0; py < size[1]; py += PIECE) for (int px = 0; px < size[0]; px += PIECE) {
            Piece piece = new Piece();
            piece.unit = unit;
            piece.first = out.position() / STRIDE;
            for (int z = Math.max(1, pz); z < Math.min(size[2] - 1, pz + PIECE); z++)
                for (int y = Math.max(1, py); y < Math.min(size[1] - 1, py + PIECE); y++)
                    for (int x = Math.max(1, px); x < Math.min(size[0] - 1, px + PIECE); x++) {
                        int kind = cells[at(x, y, z)], crack = -1;
                        if (kind == 0) continue;
                        double cx = centre(x, 0), cy = centre(y, 1), cz = centre(z, 2), r = Math.sqrt(cx * cx + cy * cy + cz * cz);
                        if (r < RADIUS - BELOW) continue;
                        // Um passo de sobra: os níveis se cobrem, e não aparece fresta entre eles.
                        double angle = Math.acos(Math.max(-1, Math.min(1, -cy / r)));
                        if (angle < from - 1.0 * unit / RADIUS || angle > to + 1.0 * unit / RADIUS) continue;
                        for (int f = 0; f < 6; f++) {
                            int[] s = STEP[f];
                            int next = cells[at(x + s[0], y + s[1], z + s[2])];
                            if (next != 0 && (!leafy(next) || leafy(kind))) continue;
                            if (crack < 0) crack = leafy(kind) ? 0 : crack(cx, cy, cz, q);
                            if (out.remaining() < STRIDE * 4) throw new IllegalStateException("planeta grande demais");
                            face(out, x, y, z, f, kind, crack, shade);
                        }
                    }
            piece.count = out.position() / STRIDE - piece.first;
            if (piece.count == 0) continue;
            piece.x = (px + PIECE / 2F - middle[0]) * unit;
            piece.y = (py + PIECE / 2F - middle[1]) * unit;
            piece.z = (pz + PIECE / 2F - middle[2]) * unit;
            piece.reach = PIECE * .8661F * unit;
            pieces.add(piece);
        }
    }

    private void face(ByteBuffer out, int x, int y, int z, int f, int kind, int crack, int[] shade) {
        int a = f / 2, u = (a + 1) % 3, v = (a + 2) % 3, sign = f % 2 == 0 ? 1 : -1;
        double[] c = { centre(x, 0), centre(y, 1), centre(z, 2) };
        double r = Math.sqrt(c[0] * c[0] + c[1] * c[1] + c[2] * c[2]), facing = c[a] * sign / r;
        int up = Math.abs(c[0]) >= Math.abs(c[1]) && Math.abs(c[0]) >= Math.abs(c[2]) ? 0 : Math.abs(c[1]) >= Math.abs(c[2]) ? 1 : 2;
        boolean high = c[up] > 0;
        int part = up != a ? 1 : sign > 0 == high ? 0 : 2;
        // No lado redondo o "para cima" muda de eixo: a grama cobre os dois lados do degrau.
        if (part == 1 && (kind == GRASS || kind == FOREST || kind == SNOWY) && facing > .5) part = 0;
        float[] look = looks[kind][part];
        int tint = part == 0 ? TOP_TINT[kind] : TINT[kind];
        double light = kind == WATER ? 1 : .60 + .40 * Math.max(0, facing) - (part == 2 ? .12 : 0) + (a == 0 ? -.05 : a == 2 ? .03 : 0);
        int[] n = { x, y, z };
        n[a] += sign;
        for (int k = 0; k < 4; k++) {
            int du = k == 1 || k == 2 ? 1 : 0, dv = k > 1 ? 1 : 0, su = du * 2 - 1, sv = dv * 2 - 1;
            int[] p = n.clone();
            p[u] += su;
            boolean s1 = solid(p[0], p[1], p[2]);
            p[v] += sv;
            boolean s3 = solid(p[0], p[1], p[2]);
            p[u] -= su;
            boolean s2 = solid(p[0], p[1], p[2]);
            int open = s1 && s2 ? 0 : 3 - (s1 ? 1 : 0) - (s2 ? 1 : 0) - (s3 ? 1 : 0);
            shade[k] = (int) (255 * light * (kind == WATER || kind == LAMP ? 1 : .52 + .16 * open));
        }
        // A diagonal passa pelos cantos mais claros, senão a sombra fica torta.
        int start = shade[0] + shade[2] < shade[1] + shade[3] ? 1 : 0;
        int extra = kind == LAMP ? 8 : kind == WATER ? 16 : 0;
        for (int step = 0; step < 4; step++) {
            int k = (sign > 0 ? step + start : 7 - step - start) % 4;
            int du = k == 1 || k == 2 ? 1 : 0, dv = k > 1 ? 1 : 0;
            int[] p = { x - middle[0], y - middle[1], z - middle[2] };
            if (sign > 0) p[a]++;
            p[u] += du;
            p[v] += dv;
            double tu = up == u ? dv : du, tv = up == u ? du : dv;
            if (part == 1 && high) tv = 1 - tv;
            vertex(out, p[0] * unit, p[1] * unit, p[2] * unit, look, tu, tv, tint, shade[k], du, dv, crack, f + extra);
        }
    }

    private static void vertex(ByteBuffer out, int x, int y, int z, float[] look, double tu, double tv, int tint,
            int shade, int du, int dv, int crack, int face) {
        out.putShort((short) x).putShort((short) y).putShort((short) z).putShort((short) 0);
        out.putShort((short) (int) (65535 * (look[0] + (look[2] - look[0]) * tu)));
        out.putShort((short) (int) (65535 * (look[1] + (look[3] - look[1]) * tv)));
        out.put((byte) (tint >> 16)).put((byte) (tint >> 8)).put((byte) tint).put((byte) shade);
        out.put((byte) du).put((byte) dv).put((byte) crack).put((byte) face);
    }

    // ---------------------------------------------------------------- nuvens

    private void cloudMesh() {
        int half = (RADIUS + 70) / CLOUD, n = half * 2;
        boolean[] on = new boolean[n * n * n];
        double[] q = new double[4];
        for (int z = 1; z < n - 1; z++) for (int y = 1; y < n - 1; y++) for (int x = 1; x < n - 1; x++) {
            double cx = (x + .5 - half) * CLOUD, cy = (y + .5 - half) * CLOUD, cz = (z + .5 - half) * CLOUD;
            double r = Math.sqrt(cx * cx + cy * cy + cz * cz);
            // Nada de nuvens onde o escudo encosta.
            if (Math.abs(r - RADIUS - 46) > 5 || cy / r < -.80) continue;
            look(cx / r, cy / r, cz / r, q);
            on[(z * n + y) * n + x] = field(q, 8.4, 9) > .60;
        }
        ByteBuffer out = ByteBuffer.allocate(8000000).order(ByteOrder.nativeOrder());
        float[] white = looks[SNOW][0];
        for (int z = 1; z < n - 1; z++) for (int y = 1; y < n - 1; y++) for (int x = 1; x < n - 1; x++) {
            if (!on[(z * n + y) * n + x]) continue;
            for (int f = 0; f < 6; f++) {
                int[] s = STEP[f];
                if (on[((z + s[2]) * n + y + s[1]) * n + x + s[0]] || out.remaining() < STRIDE * 4) continue;
                int a = f / 2, u = (a + 1) % 3, v = (a + 2) % 3;
                for (int step = 0; step < 4; step++) {
                    int k = f % 2 == 0 ? step : 3 - step, du = k == 1 || k == 2 ? 1 : 0, dv = k > 1 ? 1 : 0;
                    int[] p = { x - half, y - half, z - half };
                    if (f % 2 == 0) p[a]++;
                    p[u] += du;
                    p[v] += dv;
                    vertex(out, p[0] * CLOUD, p[1] * CLOUD, p[2] * CLOUD, white, .5, .5, 0xFFFFFF, a == 1 ? 255 : 232, du, dv, 0, f);
                }
            }
        }
        out.flip();
        cloudCount = out.remaining() / STRIDE;
        clouds = ByteBuffer.allocateDirect(Math.max(STRIDE, out.remaining())).order(ByteOrder.nativeOrder());
        clouds.put(out).flip();
    }
}

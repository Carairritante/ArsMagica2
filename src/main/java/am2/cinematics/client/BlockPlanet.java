package am2.cinematics.client;

import am2.bosses.orathion.client.OrathionBody;
import am2.cinematics.scene.PlanetCuts;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;

/**
 * Desenha o mundo vivo feito de blocos ({@link BlockWorld}) com as texturas do jogo. A malha é montada
 * em outra thread quando a cena começa e fica na placa de vídeo; enquanto não está pronta, ou se a placa
 * não tem shaders, {@link #ready} é falso e a cena segue com o planeta liso.
 */
final class BlockPlanet {
    private static final String SHADERS = "/assets/arsmagica2/shaders/";
    private static final String[] ATTRIBUTES = { "aPos", "aUv", "aColor", "aInfo" };
    /** Quando a frente passa deste ângulo, todos os blocos já assentaram. */
    private static final double WHOLE = 3.6;
    /** A luz do planeta liso, que gira junto com a inclinação dele. */
    private static final float[] HOME_LIGHT = { 0.46F, -0.80F, -0.38F };
    private boolean home;
    private static final float[] LIGHT = light(Math.toRadians(BlockWorld.TILT));

    private final FloatBuffer sixteen = BufferUtils.createFloatBuffer(16);
    private final float[] view = new float[16], projection = new float[16], eye = new float[3];
    private final float[][] planes = new float[4][4];
    private volatile BlockWorld built;
    private BlockWorld world;
    private Thread builder;
    private int program, ground, sky;
    private boolean failed;

    private static float[] light(double tilt) {
        double c = Math.cos(tilt), s = Math.sin(tilt), x = .5025, y = .6852;
        return new float[] { (float) (x * c + y * s), (float) (y * c - x * s), .5272F };
    }

    /** Começa a montar, se ainda não começou. Chamar na thread do jogo, que é a dona das texturas. */
    void prepare() {
        if (failed || world != null || builder != null || !OrathionBody.load()) return;
        final float[][][] looks = looks();
        builder = new Thread("Orathion: mundo de blocos") {
            @Override
            public void run() {
                try {
                    built = new BlockWorld(OrathionBody.ground(), OrathionBody.NOISE, looks);
                } catch (Throwable e) {
                    LogManager.getLogger("AM2").error("O planeta do Orathion fica liso", e);
                }
            }
        };
        builder.setDaemon(true);
        builder.setPriority(Thread.MIN_PRIORITY);
        builder.start();
    }

    /** Devolve a memória da placa de vídeo. */
    void release() {
        if (ground != 0) GL15.glDeleteBuffers(ground);
        if (sky != 0) GL15.glDeleteBuffers(sky);
        ground = sky = 0;
        world = null;
        built = null;
        builder = null;
    }

    boolean ready() {
        if (failed) return false;
        if (world != null) return true;
        BlockWorld done = built;
        if (done == null) return false;
        try {
            if (program == 0) program = compile("orathion_blocks", ATTRIBUTES);
        } catch (IOException e) {
            LogManager.getLogger("AM2").error("O planeta do Orathion fica liso", e);
            failed = true;
            return false;
        }
        ground = upload(done.vertices);
        sky = upload(done.clouds);
        done.vertices = done.clouds = null;
        world = done;
        return true;
    }

    private static int upload(ByteBuffer data) {
        int id = GL15.glGenBuffers();
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, id);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, data, GL15.GL_STATIC_DRAW);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        return id;
    }

    // ---------------------------------------------------------------- texturas

    static float[] icon(Block block, int side, int meta) {
        return icon(block.getIcon(side, meta));
    }

    private static float[] icon(IIcon i) {
        // Uma beirada mínima para dentro: o vizinho no atlas não aparece nas emendas.
        float du = (i.getMaxU() - i.getMinU()) * .004F, dv = (i.getMaxV() - i.getMinV()) * .004F;
        return new float[] { i.getMinU() + du, i.getMinV() + dv, i.getMaxU() - du, i.getMaxV() - dv };
    }

    private static float[][][] looks() {
        Block[] blocks = new Block[BlockWorld.KINDS];
        int[] metas = new int[BlockWorld.KINDS];
        blocks[BlockWorld.GRASS] = blocks[BlockWorld.FOREST] = blocks[BlockWorld.SNOWY] = Blocks.grass;
        blocks[BlockWorld.DIRT] = Blocks.dirt;
        blocks[BlockWorld.STONE] = Blocks.stone;
        blocks[BlockWorld.SAND] = Blocks.sand;
        blocks[BlockWorld.WATER] = Blocks.water;
        blocks[BlockWorld.GRAVEL] = Blocks.gravel;
        blocks[BlockWorld.LOG] = blocks[BlockWorld.SPRUCE_LOG] = blocks[BlockWorld.BIRCH_LOG] = Blocks.log;
        blocks[BlockWorld.LEAVES] = blocks[BlockWorld.SPRUCE_LEAVES] = blocks[BlockWorld.BIRCH_LEAVES] = Blocks.leaves;
        metas[BlockWorld.SPRUCE_LOG] = metas[BlockWorld.SPRUCE_LEAVES] = 1;
        metas[BlockWorld.BIRCH_LOG] = metas[BlockWorld.BIRCH_LEAVES] = 2;
        blocks[BlockWorld.PLANKS] = Blocks.planks;
        blocks[BlockWorld.COBBLE] = Blocks.cobblestone;
        blocks[BlockWorld.LAMP] = Blocks.glowstone;
        blocks[BlockWorld.SANDSTONE] = Blocks.sandstone;
        blocks[BlockWorld.ICE] = Blocks.packed_ice;
        blocks[BlockWorld.SNOW] = Blocks.snow;
        blocks[BlockWorld.COAL] = Blocks.coal_ore;
        blocks[BlockWorld.IRON] = Blocks.iron_ore;
        blocks[BlockWorld.ROOF] = Blocks.brick_block;
        blocks[BlockWorld.CACTUS] = Blocks.cactus;
        blocks[BlockWorld.HAY] = Blocks.hay_block;
        float[][][] looks = new float[BlockWorld.KINDS][3][];
        int[] sides = { 1, 2, 0 };
        for (int kind = 1; kind < blocks.length; kind++) {
            for (int part = 0; part < 3; part++) looks[kind][part] = icon(blocks[kind], sides[part], metas[kind]);
        }
        looks[BlockWorld.SNOWY][0] = icon(Blocks.snow, 1, 0);
        looks[BlockWorld.SNOWY][1] = icon(Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite("grass_side_snowed"));
        return looks;
    }

    // ---------------------------------------------------------------- desenho

    /**
     * Com a matriz do jogo no centro do planeta e os eixos dele alinhados aos blocos.
     *
     * @param blocks quanto já virou blocos (0 a 1)
     * @param touch força da luz do escudo, encostado embaixo
     */
    void draw(double radius, double blocks, double crack, double anim, double alpha, double touch) {
        draw(radius, blocks, crack, anim, alpha, touch, null, 0);
    }

    /** O mundo do jogador: inteiro, com o sol do lado que se vê daqui. */
    void drawHome(double radius, double blocks, double anim, double alpha) {
        home = true;
        try {
            draw(radius, blocks, 0, anim, alpha, 0, null, 0);
        } finally {
            home = false;
        }
    }

    /**
     * @param cuts os cortes que o partem em pedaços, ou nulo para o planeta inteiro
     * @param burst até onde a crosta estilhaçada já voou, em blocos da cena
     */
    void draw(double radius, double blocks, double crack, double anim, double alpha, double touch, PlanetCuts cuts, double burst) {
        Minecraft mc = Minecraft.getMinecraft();
        read(GL11.GL_MODELVIEW_MATRIX, view);
        read(GL11.GL_PROJECTION_MATRIX, projection);
        float cell = (float) (radius / BlockWorld.RADIUS);
        for (int i = 0; i < 12; i++) view[i] *= cell;
        double k = 0;
        for (int i = 0; i < 3; i++) k += view[i] * view[i];
        for (int i = 0; i < 3; i++) {
            eye[i] = (float) (-(view[i * 4] * view[12] + view[i * 4 + 1] * view[13] + view[i * 4 + 2] * view[14]) / k);
        }
        clip();
        int before = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM), unit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_POLYGON_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT);
        try {
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
            GL11.glEnable(GL11.GL_CULL_FACE);
            GL11.glCullFace(GL11.GL_BACK);
            GL11.glFrontFace(GL11.GL_CCW);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDepthMask(true);
            GL20.glUseProgram(program);
            GL20.glUniform1i(at("uAtlas"), 0);
            matrix("uView", view);
            matrix("uProj", projection);
            GL20.glUniform3f(at("uEye"), eye[0], eye[1], eye[2]);
            float[] sun = home ? HOME_LIGHT : LIGHT;
            GL20.glUniform3f(at("uLight"), sun[0], sun[1], sun[2]);
            GL20.glUniform1f(at("uHome"), home ? 1 : 0);
            float[] lava = icon(Blocks.lava, 1, 0);
            GL20.glUniform4f(at("uLava"), lava[0], lava[1], lava[2] - lava[0], lava[3] - lava[1]);
            GL20.glUniform4f(at("uTouch"), 0, -BlockWorld.RADIUS - 6, 0, (float) touch);
            float apart = (float) (burst / cell) * 2.4F;
            for (int i = 0; i < PlanetCuts.MOST; i++) {
                PlanetCuts.Cut cut = cuts == null || i >= cuts.all.size() ? null : cuts.all.get(i);
                if (cut == null) {
                    GL20.glUniform4f(at("uCuts[" + i + "]"), 0, 0, 0, 0);
                    GL20.glUniform2f(at("uGaps[" + i + "]"), 0, 0);
                    continue;
                }
                GL20.glUniform4f(at("uCuts[" + i + "]"), (float) cut.normal[0], (float) cut.normal[1], (float) cut.normal[2],
                        (float) (cut.depth * BlockWorld.RADIUS));
                GL20.glUniform2f(at("uGaps[" + i + "]"), (float) (cut.gap * BlockWorld.RADIUS), (float) cut.heat);
                apart += cut.gap * BlockWorld.RADIUS;
            }
            GL20.glUniform1f(at("uBurst"), (float) (burst / cell));
            GL20.glUniform1f(at("uCracks"), (float) crack);
            GL20.glUniform1f(at("uAlpha"), (float) alpha);
            GL20.glUniform1f(at("uTime"), (float) (anim % 24000));
            GL20.glUniform1f(at("uFront"), (float) (blocks * WHOLE));
            GL20.glUniform1f(at("uCloud"), 0);
            array(ground);
            int side = 0, size = at("uSize");
            for (BlockWorld.Piece piece : world.pieces) {
                if (!seen(piece, blocks < 1, apart)) continue;
                if (piece.unit != side) GL20.glUniform1f(size, side = piece.unit);
                GL11.glDrawArrays(GL11.GL_QUADS, piece.first, piece.count);
            }
            // Só a face mais perto de cada nuvem: primeiro a profundidade, depois a cor.
            array(sky);
            GL20.glUniform1f(at("uCloud"), 1);
            GL20.glUniform1f(at("uSize"), BlockWorld.CLOUD);
            GL11.glColorMask(false, false, false, false);
            GL11.glDrawArrays(GL11.GL_QUADS, 0, world.cloudCount);
            GL11.glColorMask(true, true, true, true);
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            GL11.glDrawArrays(GL11.GL_QUADS, 0, world.cloudCount);
        } finally {
            for (int i = 0; i < ATTRIBUTES.length; i++) GL20.glDisableVertexAttribArray(i);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
            GL20.glUseProgram(before);
            GL11.glPopAttrib();
            GL13.glActiveTexture(unit);
        }
    }

    /** O ângulo, a partir do ponto mais baixo, em que o planeta liso já deu lugar aos blocos. */
    static float gone(double blocks) {
        return (float) Math.max(0, blocks * WHOLE - .12);
    }

    private static void array(int buffer) {
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, buffer);
        for (int i = 0; i < ATTRIBUTES.length; i++) GL20.glEnableVertexAttribArray(i);
        GL20.glVertexAttribPointer(0, 3, GL11.GL_SHORT, false, BlockWorld.STRIDE, 0L);
        GL20.glVertexAttribPointer(1, 2, GL11.GL_UNSIGNED_SHORT, true, BlockWorld.STRIDE, 8L);
        GL20.glVertexAttribPointer(2, 4, GL11.GL_UNSIGNED_BYTE, true, BlockWorld.STRIDE, 12L);
        GL20.glVertexAttribPointer(3, 4, GL11.GL_UNSIGNED_BYTE, false, BlockWorld.STRIDE, 16L);
    }

    /** Os quatro lados do que a câmera vê, nas unidades dos blocos. */
    private void clip() {
        float[] m = new float[16];
        for (int c = 0; c < 4; c++) for (int r = 0; r < 4; r++) {
            for (int k = 0; k < 4; k++) m[c * 4 + r] += projection[k * 4 + r] * view[c * 4 + k];
        }
        for (int i = 0; i < 4; i++) {
            int row = i / 2, sign = i % 2 == 0 ? 1 : -1;
            for (int c = 0; c < 4; c++) planes[i][c] = m[c * 4 + 3] + sign * m[c * 4 + row];
            double length = Math.sqrt(planes[i][0] * planes[i][0] + planes[i][1] * planes[i][1] + planes[i][2] * planes[i][2]);
            for (int c = 0; c < 4; c++) planes[i][c] /= length;
        }
    }

    /** @param apart até onde um bloco pode ter ido com o pedaço dele */
    private boolean seen(BlockWorld.Piece p, boolean settling, float apart) {
        // Um bloco que ainda está chegando fica fora do lugar.
        float reach = p.reach + (settling ? 60 : 1) + apart;
        for (float[] plane : planes) {
            if (plane[0] * p.x + plane[1] * p.y + plane[2] * p.z + plane[3] < -reach) return false;
        }
        // Pelos vãos aparece o outro lado.
        if (apart > 0) return true;
        // Além do horizonte: a curva do planeta esconde.
        double from = Math.sqrt(eye[0] * eye[0] + eye[1] * eye[1] + eye[2] * eye[2]), inner = BlockWorld.RADIUS - 4;
        if (from <= inner) return true;
        double away = Math.sqrt(p.x * p.x + p.y * p.y + p.z * p.z), outer = BlockWorld.RADIUS + 60;
        double angle = Math.acos(Math.max(-1, Math.min(1, (eye[0] * p.x + eye[1] * p.y + eye[2] * p.z) / (from * away))));
        return angle < Math.acos(inner / from) + Math.acos(inner / outer) + Math.asin(Math.min(1, reach / away));
    }

    private int at(String name) {
        return GL20.glGetUniformLocation(program, name);
    }

    private void read(int what, float[] into) {
        sixteen.clear();
        GL11.glGetFloat(what, sixteen);
        for (int i = 0; i < 16; i++) into[i] = sixteen.get(i);
    }

    private void matrix(String name, float[] m) {
        sixteen.clear();
        sixteen.put(m).flip();
        GL20.glUniformMatrix4(at(name), false, sixteen);
    }

    static int compile(String name, String... attributes) throws IOException {
        int id = GL20.glCreateProgram();
        for (int i = 0; i < 2; i++) {
            InputStream in = BlockPlanet.class.getResourceAsStream(SHADERS + name + (i == 0 ? ".vert" : ".frag"));
            if (in == null) throw new IOException("falta o shader " + name);
            ByteArrayOutputStream text = new ByteArrayOutputStream();
            try {
                byte[] part = new byte[4096];
                for (int n; (n = in.read(part)) > 0;) text.write(part, 0, n);
            } finally {
                in.close();
            }
            int shader = GL20.glCreateShader(i == 0 ? GL20.GL_VERTEX_SHADER : GL20.GL_FRAGMENT_SHADER);
            GL20.glShaderSource(shader, text.toString("UTF-8"));
            GL20.glCompileShader(shader);
            if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) throw new IOException(GL20.glGetShaderInfoLog(shader, 4000));
            GL20.glAttachShader(id, shader);
        }
        for (int i = 0; i < attributes.length; i++) GL20.glBindAttribLocation(id, i, attributes[i]);
        GL20.glLinkProgram(id);
        if (GL20.glGetProgrami(id, GL20.GL_LINK_STATUS) == 0) throw new IOException(GL20.glGetProgramInfoLog(id, 4000));
        return id;
    }

    // ---------------------------------------------------------------- blocos soltos

    /** Começa a desenhar cubos soltos; a câmera está na origem. */
    static void cubes(Minecraft mc) {
        mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDepthMask(true);
        Tessellator.instance.startDrawingQuads();
    }

    /** Um bloco do jogo solto no ar, girando. {@code heat} (0 a 1) o deixa em brasa. */
    static void cube(double[] at, double size, double turn, double tip, Block block, int meta, int tint, double heat) {
        Tessellator tess = Tessellator.instance;
        double c = Math.cos(turn), s = Math.sin(turn), d = Math.cos(tip), e = Math.sin(tip), h = size / 2;
        double[][] axes = { { c, s * e, s * d }, { 0, d, -e }, { -s, c * e, c * d } };
        for (int f = 0; f < 6; f++) {
            int a = f / 2, u = a == 1 ? 0 : a == 0 ? 2 : 0, v = a == 1 ? 2 : 1, sign = f % 2 == 0 ? 1 : -1;
            float[] look = icon(block, a == 1 ? sign > 0 ? 1 : 0 : 2, meta);
            double light = .72 + .28 * axes[a][1] * sign + .08 * axes[a][0] * sign;
            int color = a == 1 && sign > 0 || block != Blocks.grass ? tint : 0xFFFFFF, out = 0;
            for (int shift = 16; shift >= 0; shift -= 8) {
                double glow = shift == 16 ? 255 : shift == 8 ? 120 : 30;
                double full = (color >> shift & 255) * light;
                out |= (int) Math.max(0, Math.min(255, full + (glow - full * .5) * heat)) << shift;
            }
            tess.setColorOpaque_I(out);
            for (int k = 0; k < 4; k++) {
                int du = k == 1 || k == 2 ? 1 : 0, dv = k > 1 ? 1 : 0;
                double[] p = new double[3];
                for (int n = 0; n < 3; n++) {
                    p[n] = at[n] + h * (axes[a][n] * sign + axes[u][n] * (du * 2 - 1) + axes[v][n] * (dv * 2 - 1));
                }
                tess.addVertexWithUV(p[0], p[1], p[2], look[0] + (look[2] - look[0]) * du, look[3] + (look[1] - look[3]) * dv);
            }
        }
    }
}

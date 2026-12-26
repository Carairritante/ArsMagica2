package am2.cinematics.client;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;

/**
 * O Mana Shield do tamanho do mundo: uma tela de energia que fecha em volta da arena inteira, por cima e
 * por baixo, e afunda onde o planeta encosta. As contas da forma também estão no shader.
 */
final class WorldScreen {
    /** Quanto a tela sobe e desce em relação à largura dela, quando nada a empurra. */
    private static final double ABOVE = 0.49, BELOW = 0.36;
    /** Folga entre o nível do mar do planeta e a tela: cabem o relevo e as árvores do lado de baixo. */
    private static final double GAP = 13;
    private static final int ROWS = 110, COLUMNS = 180;

    private final FloatBuffer sixteen = BufferUtils.createFloatBuffer(16);
    private final double[] planet = new double[4];
    private int program, mesh;
    private boolean failed;

    /** O planeta que empurra a tela, relativo ao centro dela; raio 0 se não há nenhum. */
    void press(double x, double y, double z, double radius) {
        planet[0] = x;
        planet[1] = y;
        planet[2] = z;
        planet[3] = radius <= 0 ? 0 : radius + GAP;
    }

    /** Altura da tela sobre um ponto, relativa ao centro dela. */
    double height(double wide, double x, double z) {
        double free = Math.sqrt(Math.max(0, 1 - (x * x + z * z) / (wide * wide))) * wide * ABOVE;
        double dx = x - planet[0], dz = z - planet[2], left = planet[3] * planet[3] - dx * dx - dz * dz;
        return left <= 0 ? free : Math.min(free, planet[1] - Math.sqrt(left));
    }

    boolean ready() {
        if (failed) return false;
        if (program != 0) return true;
        try {
            program = BlockPlanet.compile("orathion_screen", "aAt");
            ByteBuffer data = BufferUtils.createByteBuffer(ROWS * COLUMNS * 4 * 8).order(ByteOrder.nativeOrder());
            for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLUMNS; c++) for (int k = 0; k < 4; k++) {
                data.putFloat((float) (Math.PI * (r + (k == 1 || k == 2 ? 1 : 0)) / ROWS));
                data.putFloat((float) (2 * Math.PI * (c + (k > 1 ? 1 : 0)) / COLUMNS));
            }
            data.flip();
            mesh = GL15.glGenBuffers();
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, mesh);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, data, GL15.GL_STATIC_DRAW);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        } catch (Exception e) {
            LogManager.getLogger("AM2").error("O Mana Shield da cena fica sem a tela", e);
            failed = true;
        }
        return !failed;
    }

    /**
     * Com a câmera na origem e os eixos do mundo.
     *
     * @param open quanto da tela já se fechou em volta do mundo, a partir do alto
     * @param heat o clarão onde o planeta encosta
     */
    void draw(double[] at, double wide, double open, double alpha, double heat, double hurt, double anim) {
        draw(at, wide, open, alpha, heat, hurt, anim, 0, 0);
    }

    /**
     * @param lower quantos blocos fica por dentro da primeira tela
     * @param golden 1 para a tela de um veterano
     */
    void draw(double[] at, double wide, double open, double alpha, double heat, double hurt, double anim, double lower, double golden) {
        draw(at, wide, open, alpha, heat, hurt, anim, lower, golden, false);
    }

    /** A mesma tela fechada em volta do mundo do jogador: uma esfera inteira, que nada empurra. */
    void wrap(double[] at, double radius, double open, double alpha, double hurt, double anim) {
        draw(at, radius, open, alpha, 0, hurt, anim, 0, 0, true);
    }

    private void draw(double[] at, double wide, double open, double alpha, double heat, double hurt, double anim, double lower, double golden,
            boolean ball) {
        int before = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_POLYGON_BIT);
        try {
            GL11.glEnable(GL11.GL_BLEND);
            // Cor já multiplicada: a luz soma e o corpo da tela cobre um pouco.
            GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL20.glUseProgram(program);
            matrix("uView", GL11.GL_MODELVIEW_MATRIX);
            matrix("uProj", GL11.GL_PROJECTION_MATRIX);
            set("uAt", at[0], at[1], at[2], wide);
            set("uPlanet", planet[0], planet[1], planet[2], ball || planet[3] <= 0 ? 0 : planet[3] + lower);
            set("uShape", ball ? 1 : ABOVE, ball ? 1 : BELOW, open, anim % 24000);
            set("uLook", alpha, heat, hurt, golden);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, mesh);
            GL20.glEnableVertexAttribArray(0);
            GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 8, 0L);
            GL11.glDrawArrays(GL11.GL_QUADS, 0, ROWS * COLUMNS * 4);
        } finally {
            GL20.glDisableVertexAttribArray(0);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
            GL20.glUseProgram(before);
            GL11.glPopAttrib();
        }
    }

    private void set(String name, double a, double b, double c, double d) {
        GL20.glUniform4f(GL20.glGetUniformLocation(program, name), (float) a, (float) b, (float) c, (float) d);
    }

    private void matrix(String name, int what) {
        sixteen.clear();
        GL11.glGetFloat(what, sixteen);
        sixteen.rewind();
        GL20.glUniformMatrix4(GL20.glGetUniformLocation(program, name), false, sixteen);
    }
}

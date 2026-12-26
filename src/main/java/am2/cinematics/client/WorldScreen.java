package am2.cinematics.client;

import am2.cinematics.scene.PlanetWard;
import net.minecraft.client.renderer.Tessellator;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;

/** Uma única folha sob o planeta. O reforço dourado acompanha a mesma superfície. */
final class WorldScreen {
    private static final int ROWS = 64, COLUMNS = 144;
    final PlanetWard surface = new PlanetWard();
    private final FloatBuffer sixteen = BufferUtils.createFloatBuffer(16);
    private int program, mesh;
    private boolean failed;

    double height(double wide, double x, double z) {
        return surface.height(wide, x, z);
    }

    private boolean ready() {
        if (failed) return false;
        if (program != 0) return true;
        try {
            program = BlockPlanet.compile("orathion_screen", "aAt");
            ByteBuffer data = BufferUtils.createByteBuffer(ROWS * COLUMNS * 4 * 8).order(ByteOrder.nativeOrder());
            for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLUMNS; c++) for (int k = 0; k < 4; k++) {
                data.putFloat((float) ((r + (k == 1 || k == 2 ? 1.0 : 0.0)) / ROWS));
                data.putFloat((float) (2 * Math.PI * (c + (k > 1 ? 1 : 0)) / COLUMNS));
            }
            data.flip();
            mesh = GL15.glGenBuffers();
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, mesh);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, data, GL15.GL_STATIC_DRAW);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        } catch (Exception e) {
            LogManager.getLogger("AM2").error("Usando malha simples na barreira do planeta", e);
            failed = true;
        }
        return !failed;
    }

    void draw(double[] at, double wide, double open, double alpha, double heat, double hurt, double anim, boolean gold) {
        if (open <= 0 || alpha <= .01) return;
        double lower = gold ? PlanetWard.GOLD_GAP : 0;
        double x = at[0] + surface.x(), y = at[1] + PlanetWard.RIM - lower, z = at[2] + surface.z();
        boolean gpu = ready();
        int before = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_POLYGON_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glEnable(GL11.GL_BLEND);
            // Cor já multiplicada: a luz soma e o corpo da tela cobre um pouco.
            GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            if (!gpu) {
                GL20.glUseProgram(0);
                fallback(x, y, z, wide, open, alpha, hurt, gold);
                return;
            }
            GL20.glUseProgram(program);
            matrix("uView", GL11.GL_MODELVIEW_MATRIX);
            matrix("uProj", GL11.GL_PROJECTION_MATRIX);
            set("uAt", x, y, z, wide);
            set("uShape", surface.depth(), gold ? .94 : 1, open, anim % 24000);
            set("uLook", alpha, heat, hurt, gold ? 1 : 0);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, mesh);
            GL20.glEnableVertexAttribArray(0);
            GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 8, 0L);
            GL11.glDrawArrays(GL11.GL_QUADS, 0, ROWS * COLUMNS * 4);
        } finally {
            if (gpu) {
                GL20.glDisableVertexAttribArray(0);
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
            }
            GL20.glUseProgram(before);
            GL11.glPopAttrib();
        }
    }

    /** Sem GLSL a geometria e o contato continuam iguais, com anéis em vez de hexágonos. */
    private void fallback(double x, double y, double z, double wide, double open, double alpha, double hurt, boolean gold) {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        Tessellator tess = Tessellator.instance;
        double reach = wide * open * (gold ? .94 : 1);
        int color = gold ? 0xFFBF4A : hurt > .65 ? 0xFF8866 : 0x6BCBFF;
        for (int ring = 0; ring < 24; ring++) {
            tess.startDrawing(GL11.GL_QUAD_STRIP);
            for (int col = 0; col <= 72; col++) {
                double a = Math.PI * col / 36;
                for (int k = 0; k < 2; k++) {
                    double r = reach * (ring + k) / 24, dx = r * Math.cos(a), dz = r * Math.sin(a);
                    tess.setColorRGBA_I(color, (int) (alpha * (k == 0 ? 25 : ring == 23 ? 215 : 84)));
                    tess.addVertex(x + dx, y + surface.height(wide, surface.x() + dx, surface.z() + dz) - PlanetWard.RIM, z + dz);
                }
            }
            tess.draw();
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

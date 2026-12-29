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

    void draw(double[] at, double wide, double open, double alpha, double heat, double hurt, double anim, boolean gold,
            WardStress stress, boolean solo, double held, double released) {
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
                traces(x, y, z, wide, open, alpha, stress, solo, held, released);
                return;
            }
            GL20.glUseProgram(program);
            matrix("uView", GL11.GL_MODELVIEW_MATRIX);
            matrix("uProj", GL11.GL_PROJECTION_MATRIX);
            set("uAt", x, y, z, wide);
            set("uShape", surface.depth(), gold ? .94 : 1, open, anim % 24000);
            set("uLook", alpha, heat, hurt, gold ? 1 : 0);
            boolean mending = stress != null && stress.mend >= 0;
            set("uMend", mending ? stress.mendX : 0, mending ? stress.mendZ : 0, mending ? mended(stress, wide) : -1, mending ? 1 - FriendSpells.ramp(stress.mend, .8, 1) : 0);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, mesh);
            GL20.glEnableVertexAttribArray(0);
            GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 8, 0L);
            try {
                GL11.glDrawArrays(GL11.GL_QUADS, 0, ROWS * COLUMNS * 4);
            } finally {
                GL20.glDisableVertexAttribArray(0);
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
            }
            traces(x, y, z, wide, open, alpha, stress, solo, held, released);
        } finally {
            GL20.glUseProgram(before);
            GL11.glPopAttrib();
        }
    }

    /** Até onde o remendo do amigo já chegou, em blocos a partir do lugar dele. */
    private static double mended(WardStress stress, double wide) {
        double u = stress.mend;
        return 2.1 * wide * u * (.35 + .65 * u);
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

    /** Mesma malha curva com e sem shader. Uma chamada para todas as fitas, sem objetos por vértice. */
    private void traces(double x, double y, double z, double wide, double open, double alpha,
            WardStress stress, boolean solo, double held, double released) {
        if (stress == null || released < 0 || released >= 9 || held <= 0 || wide <= 0) return;
        double front = WardStress.front(held, solo);
        double heal = stress.recovery / WardStress.TRAVEL;
        double damage = stress.fracture;
        if (front < 0 && heal >= 1 && damage < .025) return;
        GL20.glUseProgram(0);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        Tessellator t = Tessellator.instance;
        t.startDrawingQuads();
        double opacity = alpha * (1 - FriendSpells.ramp(released, 0, 9));
        double reach = wide * open;
        if (damage >= .025) {
            // As linhas crescem pelos mesmos caminhos ao voltar no tempo. A cura fecha de dentro para fora.
            for (int i = 0; i < 9; i++) {
                double angle = i * 2 * Math.PI / 9 + .16 * Math.sin(i * 7.1);
                double length = damage * (.80 + .18 * Math.sin(i * 2.4));
                double start = heal < 1 ? .035 + .93 * (1 - (1 - heal) * (1 - heal)) : .01;
                for (int j = 0; j < 16; j++) {
                    double a = Math.max(start, j / 16.), b = Math.min(length, (j + 1) / 16.);
                    if (b <= a) continue;
                    double jag = .10 + .09 * stress.crisis, bend = jag * Math.sin(13 * i + 4.7 * j);
                    double next = jag * Math.sin(13 * i + 4.7 * (j + 1));
                    double aa = angle + bend + (next - bend) * (16 * a - j);
                    double ab = angle + bend + (next - bend) * (16 * b - j);
                    double ax = reach * a * Math.cos(aa), az = reach * a * Math.sin(aa);
                    double bx = reach * b * Math.cos(ab), bz = reach * b * Math.sin(ab);
                    double left = stress.mend < 0 ? 1 : FriendSpells.ramp(Math.hypot(ax - stress.mendX, az - stress.mendZ) - mended(stress, wide), -4, 10);
                    if (left <= 0) continue;
                    double width = wide * (.002 + .004 * damage) * (1 - .55 * stress.crisis) * (1 - .65 * a) * FriendSpells.ramp(damage, .025, .22);
                    strip(t, x, y, z, wide, ax, az, bx, bz, width * 3, 0xFF5022, opacity * 80 * left);
                    strip(t, x, y, z, wide, ax, az, bx, bz, width, 0xFFCA82, opacity * 235 * left);
                    // Por um fio, cada rachadura solta ramos curtos para os lados.
                    double branch = FriendSpells.ramp(stress.crisis, .3 + .03 * j, .6 + .03 * j) * left;
                    if (branch <= 0 || b < (j + 1) / 16.) continue;
                    double out = reach * (.05 + .04 * Math.sin(5.1 * i + 2.3 * j)) * branch, to = ab + ((i + j) % 2 == 0 ? .8 : -.8);
                    double cx = bx + out * Math.cos(to), cz = bz + out * Math.sin(to), dx = cx + .7 * out * Math.cos(ab), dz = cz + .7 * out * Math.sin(ab);
                    strip(t, x, y, z, wide, bx, bz, cx, cz, width * 1.8, 0xFF5022, opacity * 70 * branch);
                    strip(t, x, y, z, wide, bx, bz, cx, cz, width * .6, 0xFFCA82, opacity * 225 * branch);
                    strip(t, x, y, z, wide, cx, cz, dx, dz, width * .4, 0xFFCA82, opacity * 210 * branch);
                }
            }
        }
        if (front >= 0) ring(t, x, y, z, wide, reach, front, opacity * .63, 0x84DFFF);
        if (heal < 1) ring(t, x, y, z, wide, reach, heal, opacity, 0x91FFEB);
        t.draw();
    }

    private void ring(Tessellator t, double x, double y, double z, double wide, double reach,
            double age, double opacity, int color) {
        double radius = reach * (.035 + .93 * (1 - (1 - age) * (1 - age)));
        double light = opacity * (1 - FriendSpells.ramp(age, .65, 1));
        double ax = radius, az = 0;
        for (int i = 1; i <= 96; i++) {
            double angle = i * Math.PI / 48;
            double bx = radius * Math.cos(angle), bz = radius * Math.sin(angle);
            strip(t, x, y, z, wide, ax, az, bx, bz, .032 * reach, color, 68 * light);
            strip(t, x, y, z, wide, ax, az, bx, bz, .007 * reach, color, 230 * light);
            ax = bx;
            az = bz;
        }
    }

    private void strip(Tessellator t, double x, double y, double z, double wide,
            double ax, double az, double bx, double bz, double width, int color, double alpha) {
        double dx = bx - ax, dz = bz - az;
        double k = width / Math.max(.001, Math.sqrt(dx * dx + dz * dz));
        t.setColorRGBA_I(color, (int) Math.min(255, alpha));
        vertex(t, x, y, z, wide, ax - dz * k, az + dx * k);
        vertex(t, x, y, z, wide, bx - dz * k, bz + dx * k);
        vertex(t, x, y, z, wide, bx + dz * k, bz - dx * k);
        vertex(t, x, y, z, wide, ax + dz * k, az - dx * k);
    }

    private void vertex(Tessellator t, double x, double y, double z, double wide, double dx, double dz) {
        double h = surface.height(wide, surface.x() + dx, surface.z() + dz);
        t.addVertex(x + dx, y + h - PlanetWard.RIM, z + dz);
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

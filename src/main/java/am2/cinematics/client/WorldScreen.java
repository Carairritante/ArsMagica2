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

/** Uma única folha sob o planeta. O reforço dourado acompanha a mesma superfície e as placas que restam nela. */
final class WorldScreen {
    private static final int ROWS = 64, COLUMNS = 144;
    final PlanetWard surface = new PlanetWard();
    private final FloatBuffer sixteen = BufferUtils.createFloatBuffer(16);
    private int program, mesh;
    private boolean failed;
    /** As placas que faltam na tela principal, e quem está embaixo dela: o reforço não tapa os buracos. */
    private double worn, standX, standZ;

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

    void draw(double[] at, double wide, double open, double alpha, double heat, double hurt, double anim,
            WardStress stress, boolean solo, double held, double released) {
        if (GraphicsCompat.isShadowPass()) return;
        // Nas cenas sem disputa, as placas que faltam vêm da rachadura do roteiro.
        worn = Math.max(stress.worn, held > 0 ? 0 : (hurt - .45) * 2);
        standX = stress.standX;
        standZ = stress.standZ;
        if (open <= 0 || alpha <= .01) return;
        double x = at[0] + surface.x(), y = at[1] + PlanetWard.RIM, z = at[2] + surface.z();
        boolean shaderPack = GraphicsCompat.preferShaderPackSafeWorldPath();
        boolean gpu = !shaderPack && ready();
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
                // Com shaderpack ativo, preserva o programa de GBuffer do Iris em vez de forçar 0.
                if (!shaderPack) GL20.glUseProgram(before);
                fallback(x, y, z, wide, open, alpha, hurt);
                traces(x, y, z, wide, open, alpha, stress, solo, held, released, before);
                return;
            }
            GL20.glUseProgram(program);
            matrix("uView", GL11.GL_MODELVIEW_MATRIX);
            matrix("uProj", GL11.GL_PROJECTION_MATRIX);
            set("uAt", x, y, z, wide);
            set("uShape", surface.depth(), 1, open, anim % 24000);
            set("uLook", alpha, heat, hurt, 0);
            boolean holding = stress != null && stress.hold >= 0;
            set("uHold", holding ? stress.holdX : 0, holding ? stress.holdZ : 0, holding ? reached(stress, wide) : -1, holding ? 1 - FriendSpells.ramp(stress.hold, .8, 1) : 0);
            set("uWorn", standX, standZ, worn, 0);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, mesh);
            GL20.glEnableVertexAttribArray(0);
            GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 8, 0L);
            try {
                GL11.glDrawArrays(GL11.GL_QUADS, 0, ROWS * COLUMNS * 4);
            } finally {
                GL20.glDisableVertexAttribArray(0);
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
            }
            traces(x, y, z, wide, open, alpha, stress, solo, held, released, before);
        } finally {
            GL20.glUseProgram(before);
            GL11.glDepthMask(true);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glPopAttrib();
            GraphicsCompat.normalBlend();
        }
    }

    /** Até onde a força do amigo já chegou, em blocos a partir do lugar dele. */
    private static double reached(WardStress stress, double wide) {
        double u = stress.hold;
        return 2.1 * wide * u * (.35 + .65 * u);
    }

    /** Sem GLSL a geometria e o contato continuam iguais, com anéis em vez de hexágonos. */
    private void fallback(double x, double y, double z, double wide, double open, double alpha, double hurt) {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GraphicsCompat.normalBlend();
        Tessellator tess = Tessellator.instance;
        double reach = wide * open;
        int color = hurt > .65 ? 0xFF8866 : 0x6BCBFF;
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
            WardStress stress, boolean solo, double held, double released, int restoreProgram) {
        if (stress == null || released < 0 || released >= 9 || held <= 0 || wide <= 0) return;
        double front = WardStress.front(held, solo);
        double heal = stress.recovery / WardStress.TRAVEL;
        // As rachaduras acompanham as placas perdidas e também não fecham; o aperto só muda o brilho delas.
        double damage = Math.min(1, 1.15 * stress.worn), hot = .4 + .6 * Math.max(stress.crisis, stress.fracture);
        if (front < 0 && heal >= 1 && damage < .025) return;
        GL20.glUseProgram(restoreProgram);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        Tessellator t = Tessellator.instance;
        t.startDrawingQuads();
        double opacity = alpha * (1 - FriendSpells.ramp(released, 0, 9));
        double reach = wide * open;
        if (damage >= .025) {
            // As linhas crescem pelos mesmos caminhos ao voltar no tempo.
            for (int i = 0; i < 9; i++) {
                double angle = i * 2 * Math.PI / 9 + .16 * Math.sin(i * 7.1);
                double length = damage * (.80 + .18 * Math.sin(i * 2.4));
                double start = .01;
                for (int j = 0; j < 16; j++) {
                    double a = Math.max(start, j / 16.), b = Math.min(length, (j + 1) / 16.);
                    if (b <= a) continue;
                    double jag = .14, bend = jag * Math.sin(13 * i + 4.7 * j);
                    double next = jag * Math.sin(13 * i + 4.7 * (j + 1));
                    double aa = angle + bend + (next - bend) * (16 * a - j);
                    double ab = angle + bend + (next - bend) * (16 * b - j);
                    double ax = reach * a * Math.cos(aa), az = reach * a * Math.sin(aa);
                    double bx = reach * b * Math.cos(ab), bz = reach * b * Math.sin(ab);
                    double width = wide * (.002 + .004 * damage) * (1 - .55 * damage) * (1 - .65 * a) * FriendSpells.ramp(damage, .025, .22);
                    strip(t, x, y, z, wide, ax, az, bx, bz, width * 3, 0xFF5022, opacity * 80 * hot);
                    strip(t, x, y, z, wide, ax, az, bx, bz, width, 0xFFCA82, opacity * 235 * hot);
                    // Por um fio, cada rachadura solta ramos curtos para os lados.
                    double branch = FriendSpells.ramp(damage, .3 + .03 * j, .6 + .03 * j);
                    if (branch <= 0 || b < (j + 1) / 16.) continue;
                    double out = reach * (.05 + .04 * Math.sin(5.1 * i + 2.3 * j)) * branch, to = ab + ((i + j) % 2 == 0 ? .8 : -.8);
                    double cx = bx + out * Math.cos(to), cz = bz + out * Math.sin(to), dx = cx + .7 * out * Math.cos(ab), dz = cz + .7 * out * Math.sin(ab);
                    strip(t, x, y, z, wide, bx, bz, cx, cz, width * 1.8, 0xFF5022, opacity * 70 * branch * hot);
                    strip(t, x, y, z, wide, bx, bz, cx, cz, width * .6, 0xFFCA82, opacity * 225 * branch * hot);
                    strip(t, x, y, z, wide, cx, cz, dx, dz, width * .4, 0xFFCA82, opacity * 210 * branch * hot);
                }
            }
        }
        if (front >= 0) ring(t, x, y, z, wide, reach, front, opacity * .63, 0x84DFFF);
        if (heal < 1) ring(t, x, y, z, wide, reach, heal, opacity, 0x91FFEB);
        t.draw();
        plates(t, x, y, z, wide, open, opacity, stress);
    }

    /** Lado do hexágono da tela e o passo da grade, em blocos: os mesmos números do shader. */
    private static final double CELL = 8.5, STEP = 1.7320508;

    /** As placas que se soltaram: cada hexágono se abre em seis cacos que giram e caem sobre a arena. */
    private void plates(Tessellator t, double x, double y, double z, double wide, double open, double opacity, WardStress stress) {
        if (stress.worn <= 0) return;
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        t.startDrawing(GL11.GL_TRIANGLES);
        double reach = wide * open;
        int rows = (int) (2 * reach / CELL / STEP), columns = (int) (2 * reach / CELL);
        for (int m = -rows; m <= rows; m++) for (int n = -columns; n <= columns; n++) {
            if ((n + m & 1) != 0) continue;
            double cx = .5 * n * CELL, cz = .5 * m * STEP * CELL;
            if (cx * cx + cz * cz > reach * reach) continue;
            double age = stress.fallen(stress.level(n, m, cx, cz));
            if (age < 0 || age >= WardStress.FALL) continue;
            double u = age / WardStress.FALL, own = Math.floorMod(n * 37 + m * 59, 97) / 97.;
            double top = y + surface.height(wide, surface.x() + cx, surface.z() + cz) - PlanetWard.RIM;
            double size = CELL / STEP * (1 - .45 * u), flash = Math.max(0, 1 - age / 5), light = opacity * (1 - FriendSpells.ramp(u, .7, 1));
            for (int k = 0; k < 6; k++) {
                double a = Math.PI / 6 + k * Math.PI / 3, b = a + Math.PI / 3, mid = a + Math.PI / 6, own2 = (own * 7 + k * .37) % 1;
                double out = .5 * size + age * (.05 + .10 * own2), drop = age * age * (.014 + .008 * own2);
                double spin = age * (.05 + .13 * own2), cos = Math.cos(spin), sin = Math.sin(spin);
                double px = x + cx + out * Math.cos(mid), pz = z + cz + out * Math.sin(mid), py = top - .1 - drop;
                double shine = .5 + .5 * Math.abs(Math.sin(spin + own2 * 3));
                int dark = flash > .3 ? 0xFFF4DC : 0x4FA8F0, edge = own2 < .3 ? 0xFFC58C : 0xDDF5FF;
                for (int c = 0; c < 3; c++) {
                    double r = c == 0 ? 0 : size, to = c == 1 ? a : b;
                    double lx = r * Math.cos(to) - .5 * size * Math.cos(mid), lz = r * Math.sin(to) - .5 * size * Math.sin(mid);
                    // Gira em torno do lado de fora do caco, com a borda mais clara que o miolo, como vidro.
                    double along = lx * Math.cos(mid) + lz * Math.sin(mid), side = -lx * Math.sin(mid) + lz * Math.cos(mid);
                    t.setColorRGBA_I(c == 0 ? dark : edge, (int) Math.min(255, light * (c == 0 ? 60 + 150 * flash : 190 * shine + 65 * flash)));
                    t.addVertex(px + along * cos * Math.cos(mid) - side * Math.sin(mid), py - along * sin, pz + along * cos * Math.sin(mid) + side * Math.cos(mid));
                }
            }
        }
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

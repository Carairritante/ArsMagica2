package am2.cinematics.client;

import am2.AMCore;
import am2.cinematics.AMCinematics;
import am2.cinematics.scene.Scene;
import am2.cinematics.scene.ScreenLook;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;

/**
 * O acabamento da imagem: a luz transborda do que é claro, raios saem do rasgo, a cena ganha uma paleta e o golpe vira
 * tinta por um instante. Trabalha sobre a tela pronta, sem outro framebuffer: cópias pequenas são desenhadas num canto,
 * guardadas em textura e cobertas no fim pela imagem inteira.
 */
final class ScreenPass {
    private static final int FULL = 0, NEAR = 1, WIDE = 2, RAYS = 3, COUNT = 4;
    /** Segundos de tinta do golpe; depois dela vem o clarão. */
    private static final double INK = 1.7;

    private static final int[] textures = new int[COUNT];
    private static final ScreenLook.Key look = new ScreenLook.Key();
    private static final Scene.Sample camera = new Scene.Sample();
    private static int program, width, height;
    private static boolean tried;

    private ScreenPass() {}

    static void draw(Minecraft mc, Scene scene, double time, double clock) {
        if (AMCore.config.NoGFX()) return;
        boolean treated = ScreenLook.sample(scene.look, time, look);
        Scene.Event blow = null;
        if (AMCore.config.slashImpactFrames()) {
            for (Scene.Event e : scene.events) {
                if (e.type == Scene.Type.IMPACT && clock >= e.t && clock < e.t + e.duration) blow = e;
            }
        }
        if (!treated && blow == null || !load()) return;
        if (!treated) look.bloom = look.shafts = look.vignette = look.grade = 0;

        int w = mc.displayWidth, h = mc.displayHeight;
        int program0 = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM), unit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        int[] bound = new int[COUNT];
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_VIEWPORT_BIT | GL11.GL_CURRENT_BIT);
        for (int i = 0; i < COUNT; i++) {
            GL13.glActiveTexture(GL13.GL_TEXTURE0 + i);
            bound[i] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        }
        try {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glDepthMask(false);
            GL11.glColorMask(true, true, true, false);
            size(w, h);
            copy(FULL, w, h);
            GL20.glUseProgram(program);
            for (int i = 0; i < COUNT; i++) GL20.glUniform1i(at("uTex" + i), i);
            double aspect = w / (double) Math.max(1, h);
            GL20.glUniform1f(at("uAspect"), (float) aspect);
            scene.sample(time, camera);

            boolean glows = !AMCore.config.LowGFX() && look.bloom + look.shafts > .01;
            if (glows) glow(w, h, aspect);
            blow(blow, clock, aspect);
            GL20.glUniform2f(at("uLight"), glows ? (float) look.bloom : 0, (float) shafts);
            GL20.glUniform2f(at("uTone"), (float) look.grade, (float) look.vignette);
            GL20.glUniform3f(at("uShadow"), (float) look.shadow[0], (float) look.shadow[1], (float) look.shadow[2]);
            GL20.glUniform3f(at("uBright"), (float) look.light[0], (float) look.light[1], (float) look.light[2]);
            GL20.glUniform1f(at("uTime"), (float) (clock % 1000));
            pass(4, w, h, 0, 0);
        } finally {
            GL20.glUseProgram(program0);
            for (int i = 0; i < COUNT; i++) {
                GL13.glActiveTexture(GL13.GL_TEXTURE0 + i);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, bound[i]);
            }
            GL13.glActiveTexture(unit);
            GL11.glPopAttrib();
        }
    }

    private static double shafts;

    private static void glow(int w, int h, double aspect) {
        int nw = quarter(w), nh = quarter(h), ww = quarter(nw), wh = quarter(nh);
        // 0 separa o claro, 1 espalha para os lados e depois para cima, 2 reduz, 3 puxa os raios a partir da luz.
        step(0, NEAR, nw, nh, 0, 0);
        step(1, NEAR, nw, nh, 1f / nw, 0);
        step(1, NEAR, nw, nh, 0, 1f / nh);
        step(2, WIDE, ww, wh, .5f / nw, .5f / nh);
        for (int i = 1; i <= 2; i++) {
            GL20.glUniform1i(at("uSource"), WIDE);
            step(1, WIDE, ww, wh, (float) i / ww, 0);
            step(1, WIDE, ww, wh, 0, (float) i / wh);
        }
        GL20.glUniform1i(at("uSource"), NEAR);
        double[] sun = ScreenLook.project(camera, look.sun, aspect);
        // A luz fora do quadro ainda manda raios para dentro, até certo ponto; atrás da câmera, não.
        double out = Math.max(Math.abs(sun[0] - .5), Math.abs(sun[1] - .5)) - .5;
        shafts = sun[2] <= 0 ? 0 : look.shafts * Math.max(0, Math.min(1, 1 - out / .6));
        if (shafts < .01) return;
        GL20.glUniform2f(at("uSun"), (float) sun[0], (float) sun[1]);
        step(3, RAYS, nw, nh, 0, 0);
    }

    private static int quarter(int v) { return Math.max(1, v / 4); }

    private static void blow(Scene.Event e, double clock, double aspect) {
        float ink = 0, flash = 0, smear = 0;
        if (e != null) {
            double age = clock - e.t;
            ink = age < INK / 2 ? 1 : age < INK ? 2 : 0;
            double after = Math.max(0, age - INK), fade = 1 - age / e.duration;
            flash = (float) (e.strength * .85 * Math.exp(-after / 2.2) * fade);
            smear = (float) (e.strength * Math.exp(-after / 3) * fade);
            double[] at = ScreenLook.project(camera, e.pos, aspect);
            GL20.glUniform2f(at("uFocus"), (float) at[0], (float) at[1]);
            GL20.glUniform3f(at("uFlash"), (e.color >> 16 & 255) / 255f, (e.color >> 8 & 255) / 255f, (e.color & 255) / 255f);
        } else GL20.glUniform2f(at("uFocus"), .5f, .5f);
        GL20.glUniform3f(at("uBlow"), ink, flash, smear);
    }

    /** Desenha um passo no canto da tela e o guarda numa textura. */
    private static void step(int mode, int into, int w, int h, float dx, float dy) {
        pass(mode, w, h, dx, dy);
        copy(into, w, h);
    }

    private static void pass(int mode, int w, int h, float dx, float dy) {
        GL11.glViewport(0, 0, w, h);
        GL20.glUniform1i(at("uMode"), mode);
        GL20.glUniform2f(at("uStep"), dx, dy);
        GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
        GL11.glVertex2f(-1, -1);
        GL11.glVertex2f(1, -1);
        GL11.glVertex2f(-1, 1);
        GL11.glVertex2f(1, 1);
        GL11.glEnd();
    }

    private static void copy(int texture, int w, int h) {
        GL13.glActiveTexture(GL13.GL_TEXTURE0 + texture);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
    }

    private static void size(int w, int h) {
        boolean fresh = w != width || h != height;
        for (int i = 0; i < COUNT; i++) {
            GL13.glActiveTexture(GL13.GL_TEXTURE0 + i);
            if (textures[i] == 0) textures[i] = GL11.glGenTextures();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, textures[i]);
            if (!fresh) continue;
            int tw = i == FULL ? w : i == WIDE ? quarter(quarter(w)) : quarter(w), th = i == FULL ? h : i == WIDE ? quarter(quarter(h)) : quarter(h);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB8, tw, th, 0, GL11.GL_RGB, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        }
        width = w;
        height = h;
    }

    private static int at(String uniform) {
        return GL20.glGetUniformLocation(program, uniform);
    }

    private static boolean load() {
        if (tried) return program != 0;
        tried = true;
        try {
            program = BlockPlanet.compile("cinematic_look");
        } catch (Exception e) {
            AMCinematics.log.error("A cena segue sem o tratamento da imagem", e);
        }
        return program != 0;
    }
}

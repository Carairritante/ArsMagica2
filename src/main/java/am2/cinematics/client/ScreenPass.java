package am2.cinematics.client;

import am2.AMCore;
import am2.cinematics.AMCinematics;
import am2.cinematics.scene.Pose;
import am2.cinematics.scene.Scene;
import am2.cinematics.scene.ScreenLook;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;

/**
 * Pós-processamento cinematográfico (bloom, god-rays, paleta, DoF, motion blur e
 * quadros de impacto). Usa um FBO auxiliar offscreen via {@link OpenGlHelper} quando
 * disponível (evitando sujar o framebuffer principal/Iris) e aplica fallback seguro
 * quando shaderpacks modernos (Angelica/Iris/OptiFine) estão ativos.
 */
final class ScreenPass {
    private static final int FULL = 0, NEAR = 1, WIDE = 2, RAYS = 3, STREAK = 4, DEPTH = 5, COUNT = 6;
    /** Segundos de tinta do golpe; depois dela vem o clarão. */
    private static final double INK = 1.7;

    private static final int[] textures = new int[COUNT];
    private static int tempTexture, scratchFbo;
    private static boolean fboChecked, fboUsable;

    private static final ScreenLook.Key look = new ScreenLook.Key();
    private static final Scene.Sample camera = new Scene.Sample();
    private static int program, width, height;
    private static boolean tried;

    /** Quanto tempo o obturador fica aberto: metade de um quadro de cinema, em segundos. */
    private static final double SHUTTER = 1 / 48.;
    private static final FloatBuffer floats = BufferUtils.createFloatBuffer(16);
    private static final IntBuffer viewportBuf = BufferUtils.createIntBuffer(16);
    private static final double[] view = new double[16], past = new double[16], eye = new double[3], subject = new double[3];
    private static final Pose.Key body = new Pose.Key();
    private static double near10, near14, shot = -1;
    private static long last;
    private static int deepWidth, deepHeight;
    private static boolean deep, deepFailed, moved;

    private ScreenPass() {}

    /** A câmera de agora, que na disputa do escudo não é a do roteiro, e quem atua, que pode estar voando. */
    static void from(Scene.Sample now, Scene scene, double time) {
        if (!Pose.sample(scene.pose, time, body)) for (int i = 0; i < 3; i++) body.move[i] = 0;
        for (int i = 0; i < 3; i++) {
            subject[i] = (scene.stand == null ? 0 : scene.stand[i]) + body.move[i] + (i == 1 ? 1.4 : 0);
            camera.pos[i] = now.pos[i];
            camera.look[i] = now.look[i];
        }
        camera.fov = now.fov;
        camera.roll = now.roll;
    }

    /** Limpa o histórico de movimento (início de captura ou troca brusca). */
    static void resetMotion() {
        shot = -1;
        moved = false;
        deep = false;
    }

    /** Com o mundo pronto e a câmera ainda na matriz, antes de a mão do jogador limpar a profundidade. */
    static void capture(Minecraft mc, Scene scene, double time, double x, double y, double z) {
        capture(mc, scene, time, x, y, z, -1);
    }

    /** Versão com passo fixo opcional ({@code fixedDeltaSeconds > 0}) para captura determinística offline. */
    static void capture(Minecraft mc, Scene scene, double time, double x, double y, double z, double fixedDeltaSeconds) {
        deep = false;
        if (deepFailed || GraphicsCompat.isShadowPass() || GraphicsCompat.postPolicy() != GraphicsCompat.PostPolicy.FULL
                || AMCore.config.NoGFX() || AMCore.config.LowGFX()
                || !ScreenLook.sample(scene.look, time, look) || look.blur + look.motion <= 0) return;

        int w = mc.displayWidth, h = mc.displayHeight;
        if (w <= 0 || h <= 0) return;
        int unit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        while (GL11.glGetError() != 0) {}
        GraphicsCompat.activeTexture(GL13.GL_TEXTURE0 + DEPTH);
        int bound = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        if (textures[DEPTH] == 0) textures[DEPTH] = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, textures[DEPTH]);
        if (w != deepWidth || h != deepHeight) {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL14.GL_DEPTH_COMPONENT24, w, h, 0, GL11.GL_DEPTH_COMPONENT, GL11.GL_UNSIGNED_INT, (ByteBuffer) null);
            deepWidth = w;
            deepHeight = h;
        }
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, bound);
        GraphicsCompat.activeTexture(unit);
        int error = GL11.glGetError();
        if (error != 0) {
            deepFailed = true;
            AMCinematics.log.warn("A cena segue sem foco e sem borrão de movimento: a placa não copia a profundidade (" + error + ")");
            return;
        }
        deep = true;

        double[] lens = matrix(GL11.GL_PROJECTION_MATRIX);
        near10 = lens[10];
        near14 = lens[14];
        double[] now = ScreenLook.times(lens, matrix(GL11.GL_MODELVIEW_MATRIX));
        long clock = System.nanoTime();
        double seconds = fixedDeltaSeconds > 0 ? fixedDeltaSeconds : (clock - last) / 1e9;
        double step = Math.sqrt(square(x - eye[0]) + square(y - eye[1]) + square(z - eye[2]));
        // Numa troca de plano, ou depois de um engasgo, o quadro anterior não serve de comparação.
        moved = seconds > 1e-4 && (fixedDeltaSeconds > 0 || seconds < .2) && scene.shotStart(time) == shot && step < 1 + 160 * seconds;
        if (moved) {
            double[] shift = { 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, x - eye[0], y - eye[1], z - eye[2], 1 };
            double[] back = ScreenLook.inverse(now);
            moved = back != null;
            if (moved) System.arraycopy(ScreenLook.times(ScreenLook.times(view, shift), back), 0, past, 0, 16);
            shutter = Math.min(1.5, SHUTTER / seconds);
        }
        System.arraycopy(now, 0, view, 0, 16);
        eye[0] = x;
        eye[1] = y;
        eye[2] = z;
        shot = scene.shotStart(time);
        last = clock;
    }

    private static double shutter;

    private static double square(double v) { return v * v; }

    private static double[] matrix(int which) {
        floats.clear();
        GL11.glGetFloat(which, floats);
        double[] m = new double[16];
        for (int i = 0; i < 16; i++) m[i] = floats.get(i);
        return m;
    }

    static void draw(Minecraft mc, Scene scene, double time, double clock) {
        draw(mc, scene, time, clock, 1F);
    }

    /** Versão com atenuação ({@code intensity} 0..1) usada no blend-out para dissolver o tratamento sem flash. */
    static void draw(Minecraft mc, Scene scene, double time, double clock, float intensity) {
        if (scene == null || intensity <= 0.01F) return;
        GraphicsCompat.PostPolicy policy = GraphicsCompat.postPolicy();
        if (policy == GraphicsCompat.PostPolicy.OFF || GraphicsCompat.isShadowPass()) return;
        boolean treated = ScreenLook.sample(scene.look, time, look);
        Scene.Event blow = null;
        if (intensity >= 0.99F && AMCore.config.slashImpactFrames()) {
            for (Scene.Event e : scene.events) {
                if (e.type == Scene.Type.IMPACT && clock >= e.t && clock < e.t + e.duration) blow = e;
            }
        }
        boolean impactOnly = policy == GraphicsCompat.PostPolicy.IMPACT_ONLY;
        if (impactOnly && blow == null && (!treated || look.vignette * intensity <= 0.01)) return;
        if (!treated && blow == null || !load()) return;
        if (!treated || impactOnly) {
            double savedVignette = treated ? Math.min(0.45, look.vignette) : 0;
            look.bloom = look.shafts = look.grade = look.lens = look.blur = look.motion = 0;
            look.vignette = savedVignette;
        }
        if (intensity < 0.999F) {
            look.bloom *= intensity;
            look.shafts *= intensity;
            look.grade *= intensity;
            look.vignette *= intensity;
            look.lens *= intensity;
            look.blur = 0;
            look.motion = 0;
            if (look.bloom + look.shafts + look.grade + look.vignette <= 0.008 && blow == null) return;
        }

        int w = mc.displayWidth, h = mc.displayHeight;
        if (w <= 0 || h <= 0) return;

        int prevFbo = GraphicsCompat.currentFramebuffer();
        viewportBuf.clear();
        GL11.glGetInteger(GL11.GL_VIEWPORT, viewportBuf);
        int vpX = viewportBuf.get(0), vpY = viewportBuf.get(1), vpW = viewportBuf.get(2), vpH = viewportBuf.get(3);
        int program0 = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int unit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        int[] prevBlend = GraphicsCompat.saveBlend();
        int[] bound = new int[COUNT];
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_VIEWPORT_BIT | GL11.GL_CURRENT_BIT);
        for (int i = 0; i < COUNT; i++) {
            GraphicsCompat.activeTexture(GL13.GL_TEXTURE0 + i);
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
            GL20.glUniform2f(at("uTexel"), 1f / w, 1f / h);

            boolean useFbo = ensureOffscreenFbo(w, h, prevFbo);
            if (!impactOnly && intensity >= 0.99F && deep && deepWidth == w && deepHeight == h) optics(w, h, aspect, useFbo, prevFbo);
            deep = false;
            boolean glows = !impactOnly && !AMCore.config.LowGFX() && look.bloom + look.shafts > .01;
            shafts = 0;
            if (glows) glow(w, h, aspect, useFbo);

            // Sempre devolve o framebuffer original antes de compor a imagem final.
            if (useFbo) GraphicsCompat.bindFramebuffer(prevFbo);
            GL20.glUniform1f(at("uLens"), glows ? (float) look.lens : 0);
            blow(blow, clock, aspect);
            GL20.glUniform2f(at("uLight"), glows ? (float) look.bloom : 0, (float) shafts);
            GL20.glUniform2f(at("uTone"), (float) look.grade, (float) look.vignette);
            GL20.glUniform3f(at("uShadow"), (float) look.shadow[0], (float) look.shadow[1], (float) look.shadow[2]);
            GL20.glUniform3f(at("uBright"), (float) look.light[0], (float) look.light[1], (float) look.light[2]);
            GL20.glUniform1f(at("uTime"), (float) (clock % 1000));
            GL11.glViewport(vpX, vpY, vpW > 0 ? vpW : w, vpH > 0 ? vpH : h);
            drawQuad(4, 0, 0);
        } finally {
            GraphicsCompat.bindFramebuffer(prevFbo);
            GL20.glUseProgram(program0);
            for (int i = 0; i < COUNT; i++) {
                GraphicsCompat.activeTexture(GL13.GL_TEXTURE0 + i);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, bound[i]);
            }
            GraphicsCompat.activeTexture(unit);
            GL11.glColorMask(true, true, true, true);
            GL11.glDepthMask(true);
            GL11.glViewport(vpX, vpY, vpW > 0 ? vpW : w, vpH > 0 ? vpH : h);
            GL11.glPopAttrib();
            GraphicsCompat.restoreBlend(prevBlend);
        }
    }

    /** O foco e o movimento, sobre a imagem ainda sem brilho. */
    private static void optics(int w, int h, double aspect, boolean useFbo, int prevFbo) {
        GL20.glUniform2f(at("uDepth"), (float) near10, (float) near14);
        double[] focus = ScreenLook.lens(look, camera, subject, aspect);
        if (focus[0] * h > .7) {
            GL20.glUniform2f(at("uFocal"), (float) focus[0], (float) focus[1]);
            fullScreenStep(5, w, h, useFbo, prevFbo);
        }
        if (!moved || look.motion <= 0) return;
        // O quanto o centro da tela andou; um giro maior que isto é outro plano, não um movimento.
        double[] far = new double[4];
        for (int r = 0; r < 4; r++) far[r] = past[8 + r] + past[12 + r];
        if (far[3] <= 0 || Math.hypot(far[0] / far[3], far[1] / far[3]) > .6) return;
        floats.clear();
        for (int i = 0; i < 16; i++) floats.put(i, (float) past[i]);
        GL20.glUniformMatrix4(at("uPast"), false, floats);
        GL20.glUniform1f(at("uShutter"), (float) (shutter * look.motion));
        fullScreenStep(6, w, h, useFbo, prevFbo);
    }

    private static void fullScreenStep(int mode, int w, int h, boolean useFbo, int prevFbo) {
        if (useFbo) {
            // Renderiza em tempTexture dentro do FBO auxiliar e troca a textura FULL em O(1), sem cópia de pixels.
            attachOffscreen(tempTexture, w, h);
            drawQuad(mode, 0, 0);
            int swap = textures[FULL];
            textures[FULL] = tempTexture;
            tempTexture = swap;
            GraphicsCompat.activeTexture(GL13.GL_TEXTURE0 + FULL);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, textures[FULL]);
            GraphicsCompat.bindFramebuffer(prevFbo);
        } else {
            pass(mode, w, h, 0, 0);
            copy(FULL, w, h);
        }
    }

    private static double shafts;

    private static void glow(int w, int h, double aspect, boolean useFbo) {
        int nw = quarter(w), nh = quarter(h), ww = quarter(nw), wh = quarter(nh);
        // 0 separa o claro, 1 espalha para os lados e depois para cima, 2 reduz, 3 puxa os raios a partir da luz.
        step(0, NEAR, nw, nh, 0, 0, useFbo);
        step(1, NEAR, nw, nh, 1f / nw, 0, useFbo);
        step(1, NEAR, nw, nh, 0, 1f / nh, useFbo);
        step(2, WIDE, ww, wh, .5f / nw, .5f / nh, useFbo);
        for (int i = 1; i <= 2; i++) {
            GL20.glUniform1i(at("uSource"), WIDE);
            step(1, WIDE, ww, wh, (float) i / ww, 0, useFbo);
            step(1, WIDE, ww, wh, 0, (float) i / wh, useFbo);
        }
        GL20.glUniform1i(at("uSource"), NEAR);
        if (look.lens > 0) step(7, STREAK, nw, nh, 1f / nw, 0, useFbo);
        double[] sun = ScreenLook.project(camera, look.sun, aspect);
        // A luz fora do quadro ainda manda raios para dentro, até certo ponto; atrás da câmera, não.
        double out = Math.max(Math.abs(sun[0] - .5), Math.abs(sun[1] - .5)) - .5;
        shafts = sun[2] <= 0 ? 0 : look.shafts * Math.max(0, Math.min(1, 1 - out / .6));
        if (shafts < .01) return;
        GL20.glUniform2f(at("uSun"), (float) sun[0], (float) sun[1]);
        step(3, RAYS, nw, nh, 0, 0, useFbo);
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

    /** Desenha um passo no FBO offscreen (ou no canto da tela no fallback legado) e atualiza a textura alvo. */
    private static void step(int mode, int into, int w, int h, float dx, float dy, boolean useFbo) {
        if (useFbo) {
            // Se o passo lê da mesma textura alvo (ex.: blur 1 em NEAR/WIDE), usa tempTexture para evitar feedback loop.
            boolean selfRead = (mode == 1) && (into == NEAR || into == WIDE);
            if (selfRead) {
                attachOffscreen(tempTexture, w, h);
                drawQuad(mode, dx, dy);
                GraphicsCompat.activeTexture(GL13.GL_TEXTURE0 + into);
                GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
            } else {
                attachOffscreen(textures[into], w, h);
                drawQuad(mode, dx, dy);
            }
        } else {
            pass(mode, w, h, dx, dy);
            copy(into, w, h);
        }
    }

    private static boolean ensureOffscreenFbo(int w, int h, int prevFbo) {
        if (!OpenGlHelper.isFramebufferEnabled()) return false;
        if (fboChecked) return fboUsable;
        fboChecked = true;
        try {
            scratchFbo = OpenGlHelper.func_153165_e();
            GraphicsCompat.bindFramebuffer(scratchFbo);
            OpenGlHelper.func_153188_a(OpenGlHelper.field_153198_e, OpenGlHelper.field_153200_g,
                    GL11.GL_TEXTURE_2D, tempTexture, 0);
            int status = OpenGlHelper.func_153167_i(OpenGlHelper.field_153198_e);
            fboUsable = status == OpenGlHelper.field_153202_i;
            if (!fboUsable) {
                AMCinematics.log.warn("ScreenPass: FBO auxiliar incompleto (" + status + "), usando fallback direto.");
                OpenGlHelper.func_153174_h(scratchFbo);
                scratchFbo = 0;
            }
        } catch (Throwable t) {
            fboUsable = false;
            AMCinematics.log.warn("ScreenPass: FBO auxiliar indisponível, usando fallback direto: " + t);
        } finally {
            GraphicsCompat.bindFramebuffer(prevFbo);
        }
        return fboUsable;
    }

    private static void attachOffscreen(int textureId, int w, int h) {
        GraphicsCompat.bindFramebuffer(scratchFbo);
        OpenGlHelper.func_153188_a(OpenGlHelper.field_153198_e, OpenGlHelper.field_153200_g,
                GL11.GL_TEXTURE_2D, textureId, 0);
        GL11.glViewport(0, 0, w, h);
    }

    private static void pass(int mode, int w, int h, float dx, float dy) {
        GL11.glViewport(0, 0, w, h);
        drawQuad(mode, dx, dy);
    }

    private static void drawQuad(int mode, float dx, float dy) {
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
        GraphicsCompat.activeTexture(GL13.GL_TEXTURE0 + texture);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
    }

    private static int fullWidth, fullHeight;

    /**
     * Passe leve de micro-impacto de combate (uMode == 8): apenas 1 cópia de cor + 1 quad
     * direto no framebuffer ativo, sem alocar FBOs de bloom/DoF e com restauração total de estado.
     */
    static void drawCombatImpact(Minecraft mc, CombatImpactState.Sample sample) {
        if (sample == null || !sample.active) return;
        GraphicsCompat.PostPolicy policy = GraphicsCompat.postPolicy();
        if (policy == GraphicsCompat.PostPolicy.OFF || GraphicsCompat.isShadowPass()) return;
        if (!load()) return;

        int w = mc.displayWidth, h = mc.displayHeight;
        if (w <= 0 || h <= 0) return;

        int prevFbo = GraphicsCompat.currentFramebuffer();
        viewportBuf.clear();
        GL11.glGetInteger(GL11.GL_VIEWPORT, viewportBuf);
        int vpX = viewportBuf.get(0), vpY = viewportBuf.get(1), vpW = viewportBuf.get(2), vpH = viewportBuf.get(3);
        int program0 = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int unit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        int[] prevBlend = GraphicsCompat.saveBlend();
        GraphicsCompat.activeTexture(GL13.GL_TEXTURE0 + FULL);
        int boundFull = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_VIEWPORT_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glDepthMask(false);
            GL11.glColorMask(true, true, true, false);
            ensureFullTexture(w, h);
            copy(FULL, w, h);
            GL20.glUseProgram(program);
            GL20.glUniform1i(at("uTex0"), FULL);
            GL20.glUniform1f(at("uAspect"), (float) (w / (double) Math.max(1, h)));
            GL20.glUniform2f(at("uTexel"), 1f / w, 1f / h);
            // OpenGL UV tem origem embaixo; GuardianScreen usa v=0 no topo.
            GL20.glUniform2f(at("uFocus"), sample.u, 1f - sample.v);
            GL20.glUniform3f(at("uFlash"), sample.r, sample.g, sample.b);
            GL20.glUniform3f(at("uShock"), sample.radius, sample.thickness, sample.warp);
            GL20.glUniform3f(at("uPulse"), sample.chroma, sample.flash, sample.vignette);
            GL20.glUniform1f(at("uTime"), sample.clock);
            GL11.glViewport(vpX, vpY, vpW > 0 ? vpW : w, vpH > 0 ? vpH : h);
            drawQuad(8, 0, 0);
        } finally {
            GraphicsCompat.bindFramebuffer(prevFbo);
            GL20.glUseProgram(program0);
            GraphicsCompat.activeTexture(GL13.GL_TEXTURE0 + FULL);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, boundFull);
            GraphicsCompat.activeTexture(unit);
            GL11.glColorMask(true, true, true, true);
            GL11.glDepthMask(true);
            GL11.glViewport(vpX, vpY, vpW > 0 ? vpW : w, vpH > 0 ? vpH : h);
            GL11.glPopAttrib();
            GraphicsCompat.restoreBlend(prevBlend);
        }
    }

    private static void ensureFullTexture(int w, int h) {
        GraphicsCompat.activeTexture(GL13.GL_TEXTURE0 + FULL);
        boolean fresh = textures[FULL] == 0 || w != fullWidth || h != fullHeight;
        if (textures[FULL] == 0) textures[FULL] = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, textures[FULL]);
        if (fresh) {
            configureColorTexture(w, h);
            fullWidth = w;
            fullHeight = h;
        }
    }

    private static void size(int w, int h) {
        boolean fresh = w != width || h != height;
        ensureFullTexture(w, h);
        for (int i = 1; i < COUNT; i++) {
            GraphicsCompat.activeTexture(GL13.GL_TEXTURE0 + i);
            if (textures[i] == 0) textures[i] = GL11.glGenTextures();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, textures[i]);
            if (!fresh || i == DEPTH) continue;
            int tw = i == WIDE ? quarter(quarter(w)) : quarter(w);
            int th = i == WIDE ? quarter(quarter(h)) : quarter(h);
            configureColorTexture(tw, th);
        }
        if (tempTexture == 0 || fresh) {
            GraphicsCompat.activeTexture(GL13.GL_TEXTURE0 + FULL);
            if (tempTexture == 0) tempTexture = GL11.glGenTextures();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, tempTexture);
            configureColorTexture(w, h);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, textures[FULL]);
        }
        width = w;
        height = h;
    }

    private static void configureColorTexture(int tw, int th) {
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB8, tw, th, 0, GL11.GL_RGB, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
    }

    private static int at(String uniform) {
        return GL20.glGetUniformLocation(program, uniform);
    }

    private static boolean load() {
        if (tried) return program != 0;
        tried = true;
        try {
            program = SceneShader.compile("cinematic_look");
        } catch (Exception e) {
            AMCinematics.log.error("A cena segue sem o tratamento da imagem", e);
        }
        return program != 0;
    }
}

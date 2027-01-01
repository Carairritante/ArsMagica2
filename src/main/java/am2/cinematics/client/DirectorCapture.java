package am2.cinematics.client;

import am2.bosses.orathion.client.OrathionSounds;
import am2.cinematics.AMCinematics;
import am2.cinematics.scene.Scene;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.util.ChatComponentText;
import org.lwjgl.opengl.GL11;

/**
 * Orquestra o ciclo completo de captura offline determinística no {@code /amdiretor}:
 * warm-up de chunks e malha do planeta -> gravação em passo fixo -> dreno de PBO ->
 * contact sheet -> manifest e mux final de áudio via FFmpeg.
 */
final class DirectorCapture {
    enum State { WARMING_UP, RECORDING, DONE, ABORTED }

    interface Notifier {
        void chat(String message);
    }

    private static final int MAX_BLOCKS_EXTRA_WAIT = 120;
    private static final int SHEET_SETTLE_FRAMES = 2;

    final CaptureOptions options;
    final int fromTick, toTick;
    private final Notifier notifier;
    private final File outputDir, rawVideoFile, finalVideoFile, sheetFile, manifestFile, ffmpegLog, muxLog;
    private final ContactSheet sheet;
    private final AudioManifest audio;

    private State state = State.WARMING_UP;
    private int warmupElapsed;
    private int lastEmittedTick;

    private VideoPipe pipe;
    private boolean customFbo;
    private int windowW, windowH, capW, capH, outW, outH;
    private int sheetSlotIndex, sheetSettle;
    private final Scene.ActorKey loopProbe = new Scene.ActorKey();
    private final VideoPipe.FrameConsumer sheetConsumer;

    DirectorCapture(CaptureOptions options, Scene scene, int duration, File mcDataDir, Notifier notifier) {
        this.options = options;
        this.notifier = notifier;
        int limit = Math.max(1, duration);
        this.fromTick = Math.max(0, Math.min(limit - 1, options.fromTick));
        int requestedEnd = options.toTick > 0 ? options.toTick : limit;
        this.toTick = Math.max(this.fromTick + 1, Math.min(limit, requestedEnd));
        this.lastEmittedTick = this.fromTick - 1;

        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date());
        String safeName = options.sceneName.replaceAll("[^A-Za-z0-9_-]", "_");
        File base = new File(mcDataDir, "amcinematics_captures");
        this.outputDir = new File(base, safeName + "_" + stamp);
        this.rawVideoFile = new File(outputDir, safeName + "_raw.mp4");
        this.finalVideoFile = new File(outputDir, safeName + ".mp4");
        this.sheetFile = new File(outputDir, "contact_sheet.png");
        this.manifestFile = new File(outputDir, "audio_manifest.json");
        this.ffmpegLog = new File(outputDir, "ffmpeg.log");
        this.muxLog = new File(outputDir, "ffmpeg_mux.log");

        this.sheet = options.contactSheet
                ? new ContactSheet(scene, fromTick, toTick, options.fps, options.maxSheetCells)
                : null;
        this.audio = options.sheetOnly
                ? null
                : new AudioManifest(options.sceneName, options.fps, fromTick, toTick, OrathionSounds.language());
        this.sheetConsumer = this.sheet == null ? null : new VideoPipe.FrameConsumer() {
            @Override
            public void onFrame(int frameIndex, byte[] rgb24BottomUp, int width, int height) {
                sheet.onVideoFrame(frameIndex, rgb24BottomUp, width, height);
            }
        };
    }

    State state() { return state; }
    boolean isWarmingUp() { return state == State.WARMING_UP; }
    boolean isRecording() { return state == State.RECORDING; }
    boolean isFinished() { return state == State.DONE || state == State.ABORTED; }
    boolean cleanPass() { return options.cleanPass; }
    boolean hideTitles() { return options.noText; }
    AudioManifest audio() { return audio; }
    File outputDir() { return outputDir; }

    double fixedDeltaSeconds() {
        return isRecording() && !options.sheetOnly ? 1.0 / options.fps : -1;
    }

    /** Conta ticks reais durante o warm-up (chunks e construção assíncrona do planeta). */
    void onWarmupTick(boolean blocksPending) {
        if (state != State.WARMING_UP) return;
        warmupElapsed++;
        if (warmupReady(warmupElapsed, options.warmupTicks, blocksPending)) {
            // A transição efetiva ocorre no fim do próximo quadro renderizado (fronteira limpa de frame).
        }
    }

    static boolean warmupReady(int elapsed, int targetTicks, boolean blocksPending) {
        if (elapsed < targetTicks) return false;
        if (!blocksPending) return true;
        return elapsed >= targetTicks + MAX_BLOCKS_EXTRA_WAIT;
    }

    /** Chamado em RenderTickEvent.START: garante resolução FBO de captura e ticks pendentes. */
    void beforeRender(Minecraft mc, ReviewClock clock) {
        if (state == State.RECORDING && customFbo) {
            mc.displayWidth = capW;
            mc.displayHeight = capH;
        }
        if (state == State.RECORDING && options.sheetOnly && sheet != null && sheetSlotIndex < sheet.slots().size()) {
            clock.seek(sheet.slots().get(sheetSlotIndex).tick);
        }
    }

    /** Ticks inteiros que ainda precisam disparar sons/score/partículas antes do quadro atual. */
    int nextDueTick(int targetTick) {
        if (state != State.RECORDING || options.sheetOnly) return -1;
        if (lastEmittedTick < targetTick) {
            lastEmittedTick++;
            return lastEmittedTick;
        }
        return -1;
    }

    /** Amostra loops contínuos da cena (ex.: rasgo no céu) para o manifest de áudio. */
    void sampleLoops(Scene scene, int tick) {
        if (audio == null) return;
        for (Scene.Actor actor : scene.actors) {
            if ((actor.type == Scene.ActorType.TEAR || actor.type == Scene.ActorType.SKYRIFT)
                    && actor.sample(tick, loopProbe)) {
                double vol = (scene.sustain >= 0 ? 0.14 : 0.8) * loopProbe.open;
                audio.tickLoop(tick, "rift", vol, 1.0);
            }
        }
    }

    /**
     * Chamado em RenderTickEvent.END logo após o overlay cinematográfico.
     * Retorna {@code true} quando a captura terminou (ou foi abortada) e o ensaio deve encerrar.
     */
    boolean afterOverlay(Minecraft mc, DirectorReview review, boolean blocksPending) {
        if (state == State.WARMING_UP) {
            drawStatus(mc, "Aquecendo chunks " + Math.min(warmupElapsed, options.warmupTicks) + "/" + options.warmupTicks
                    + (blocksPending ? " (aguardando planeta de blocos...)" : ""));
            if (warmupReady(warmupElapsed, options.warmupTicks, blocksPending)) {
                startRecording(mc, review);
            }
            return isFinished();
        }
        if (state != State.RECORDING) return isFinished();

        if (options.sheetOnly) {
            stepSheetOnly(mc, review);
            return isFinished();
        }

        try {
            int frameIdx = review.clock.captureFrame();
            pipe.captureFrame(frameIdx, sheetConsumer);
            drawStatus(mc, String.format("Gravando %s  %d/%d (%d%%)  %dx%d@%dfps  [Backspace cancelar]",
                    options.sceneName, frameIdx + 1, review.clock.captureTotalFrames(),
                    (frameIdx + 1) * 100 / Math.max(1, review.clock.captureTotalFrames()),
                    capW, capH, options.fps));
            restoreWindowSizeForBlit(mc);
            review.clock.stepCaptureFrame();
            if (review.clock.captureDone()) {
                finish(mc, review, false);
            }
        } catch (Throwable t) {
            AMCinematics.log.error("Erro durante captura de vídeo", t);
            notifyUser("§cCaptura interrompida: " + t.getMessage());
            finish(mc, review, true);
        }
        return isFinished();
    }

    private void startRecording(Minecraft mc, DirectorReview review) {
        windowW = Math.max(2, mc.displayWidth);
        windowH = Math.max(2, mc.displayHeight);
        int[] capSize = options.resolveCaptureSize(windowW, windowH);
        int[] outSize = options.resolveOutputSize(windowW, windowH);
        capW = capSize[0];
        capH = capSize[1];
        outW = outSize[0];
        outH = outSize[1];

        if ((capW != windowW || capH != windowH)) {
            if (OpenGlHelper.isFramebufferEnabled() && mc.getFramebuffer() != null) {
                mc.getFramebuffer().createBindFramebuffer(capW, capH);
                customFbo = true;
            } else {
                capW = windowW & ~1;
                capH = windowH & ~1;
                outW = capW;
                outH = capH;
                notifyUser("§eFBO desativado; usando resolução da janela (" + capW + "x" + capH + ").");
            }
        }

        if (!outputDir.isDirectory() && !outputDir.mkdirs()) {
            notifyUser("§cNão foi possível criar pasta de captura: " + outputDir.getAbsolutePath());
            state = State.ABORTED;
            return;
        }

        ScreenPass.resetMotion();
        if (options.sheetOnly) {
            sheetSlotIndex = 0;
            sheetSettle = 0;
            if (sheet == null || sheet.slots().isEmpty()) {
                state = State.DONE;
                return;
            }
            review.clock.seek(sheet.slots().get(0).tick);
            state = State.RECORDING;
            notifyUser("§bGerando contact sheet de §f" + options.sceneName + "§b (" + sheet.slots().size() + " quadros)...");
            return;
        }

        try {
            pipe = new VideoPipe(options, capW, capH, outW, outH, rawVideoFile, ffmpegLog);
        } catch (IOException e) {
            AMCinematics.log.error("Falha ao abrir FFmpeg", e);
            restoreFbo(mc);
            notifyUser("§c" + e.getMessage());
            state = State.ABORTED;
            return;
        }
        review.clock.startCapture(fromTick, toTick, options.fps);
        FixedTimer.install(mc, options.fps);
        lastEmittedTick = fromTick - 1;
        state = State.RECORDING;
        notifyUser("§aGravando §f" + options.sceneName + "§a (" + capW + "x" + capH
                + (outW != capW || outH != capH ? " -> " + outW + "x" + outH : "")
                + " @ " + options.fps + " fps" + (pipe.usingPbo ? ", PBO" : ", sync")
                + (options.cleanPass ? ", passe limpo" : "") + ")...");
    }

    private void stepSheetOnly(Minecraft mc, DirectorReview review) {
        if (sheet == null || sheetSlotIndex >= sheet.slots().size()) {
            finish(mc, review, false);
            return;
        }
        if (sheetSettle < SHEET_SETTLE_FRAMES) {
            sheetSettle++;
            drawStatus(mc, "Contact sheet " + (sheetSlotIndex + 1) + "/" + sheet.slots().size() + "...");
            restoreWindowSizeForBlit(mc);
            return;
        }
        byte[] pixels = VideoPipe.readSingleFrameRgb24(capW, capH);
        sheet.acceptRgb24(sheetSlotIndex, pixels, capW, capH);
        drawStatus(mc, "Contact sheet " + (sheetSlotIndex + 1) + "/" + sheet.slots().size() + " capturado");
        restoreWindowSizeForBlit(mc);
        sheetSlotIndex++;
        sheetSettle = 0;
        if (sheetSlotIndex >= sheet.slots().size()) {
            finish(mc, review, false);
        } else {
            review.clock.seek(sheet.slots().get(sheetSlotIndex).tick);
        }
    }

    void abort(Minecraft mc, DirectorReview review) {
        if (isFinished()) return;
        notifyUser("§eCaptura de §f" + options.sceneName + "§e cancelada.");
        finish(mc, review, true);
    }

    private void finish(Minecraft mc, DirectorReview review, boolean abort) {
        if (isFinished()) return;
        state = abort ? State.ABORTED : State.DONE;
        FixedTimer.uninstall(mc);
        if (review != null) review.clock.stopCapture();

        int exit = 0;
        if (pipe != null) {
            if (!abort) {
                try {
                    pipe.drain(sheetConsumer);
                } catch (IOException e) {
                    AMCinematics.log.error("Falha ao drenar último quadro do PBO", e);
                }
            }
            exit = pipe.finish(abort);
            pipe = null;
        }
        restoreFbo(mc);
        if (abort) {
            if (rawVideoFile.isFile() && !rawVideoFile.delete()) {
                AMCinematics.log.warn("Não foi possível remover arquivo parcial " + rawVideoFile.getAbsolutePath());
            }
            return;
        }

        if (sheet != null && sheet.capturedCount() > 0) {
            try {
                sheet.writePng(sheetFile, options.sceneName, outW, outH, options.fps);
            } catch (IOException e) {
                AMCinematics.log.error("Falha ao salvar contact sheet", e);
                notifyUser("§cFalha ao salvar contact_sheet.png: " + e.getMessage());
            }
        }

        if (options.sheetOnly) {
            notifyUser("§aContact sheet salva em: §f" + sheetFile.getAbsolutePath());
            return;
        }

        if (exit != 0) {
            notifyUser("§cFFmpeg terminou com código " + exit + ". Veja " + ffmpegLog.getAbsolutePath());
            return;
        }

        if (audio != null) {
            List<AudioManifest.MixTrack> tracks = audio.resolveAndExtract(
                    mc.getResourceManager(), new File(outputDir, "audio"));
            try {
                audio.writeJson(manifestFile);
            } catch (IOException e) {
                AMCinematics.log.error("Falha ao gravar audio_manifest.json", e);
            }
            if (options.muxAudio && !tracks.isEmpty()) {
                notifyUser("§bVídeo mudo pronto (" + rawVideoFile.getName() + "). Mixando "
                        + tracks.size() + " faixa(s) de áudio em segundo plano...");
                startAsyncMux(tracks);
                return;
            }
        }

        notifyUser("§aCaptura concluída: §f" + rawVideoFile.getAbsolutePath()
                + (sheetFile.isFile() ? " §7(+ contact_sheet.png)" : ""));
    }

    private void startAsyncMux(final List<AudioManifest.MixTrack> tracks) {
        final List<String> cmd = AudioManifest.buildMuxCommand(
                options.ffmpegExecutable(), rawVideoFile, finalVideoFile, tracks, audio.totalSeconds());
        Thread muxer = new Thread("AMCinematics-FFmpeg-Mux") {
            @Override
            public void run() {
                AMCinematics.log.info("Executando mux de áudio FFmpeg: " + cmd);
                try {
                    Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
                    drainToFile(p.getInputStream(), muxLog);
                    int code = p.waitFor();
                    if (code == 0 && finalVideoFile.isFile()) {
                        notifier.chat("§aVídeo final com áudio salvo em: §f" + finalVideoFile.getAbsolutePath());
                    } else {
                        notifier.chat("§cFalha no mux de áudio (código " + code + "). Vídeo mudo preservado em "
                                + rawVideoFile.getName() + "; veja " + muxLog.getAbsolutePath());
                    }
                } catch (Throwable t) {
                    AMCinematics.log.error("Erro no mux de áudio", t);
                    notifier.chat("§cErro no mux de áudio: " + t.getMessage());
                }
            }
        };
        muxer.setDaemon(true);
        muxer.start();
    }

    private static void drainToFile(InputStream in, File file) {
        OutputStream out = null;
        try {
            out = new BufferedOutputStream(new FileOutputStream(file));
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) >= 0) {
                if (n > 0) out.write(buf, 0, n);
            }
        } catch (IOException ignored) {
        } finally {
            if (out != null) try { out.close(); } catch (IOException ignored) {}
            try { in.close(); } catch (IOException ignored) {}
        }
    }

    private void restoreWindowSizeForBlit(Minecraft mc) {
        if (customFbo) {
            mc.displayWidth = windowW;
            mc.displayHeight = windowH;
        }
    }

    private void restoreFbo(Minecraft mc) {
        if (!customFbo) return;
        customFbo = false;
        mc.displayWidth = windowW;
        mc.displayHeight = windowH;
        if (OpenGlHelper.isFramebufferEnabled() && mc.getFramebuffer() != null) {
            mc.getFramebuffer().createBindFramebuffer(windowW, windowH);
        }
    }

    /** Desenhado sempre APÓS a leitura dos pixels, para aparecer na janela mas nunca no vídeo gravado. */
    private void drawStatus(Minecraft mc, String message) {
        ScaledResolution res = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
        int width = res.getScaledWidth();
        mc.entityRenderer.setupOverlayRendering();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            Gui.drawRect(4, 4, width - 4, 18, 0xC8101426);
            mc.fontRenderer.drawStringWithShadow(mc.fontRenderer.trimStringToWidth(message, width - 16), 8, 7, 0x70FFFF);
        } finally {
            GL11.glPopAttrib();
            GL11.glColor4f(1, 1, 1, 1);
        }
    }

    private void notifyUser(String text) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && mc.thePlayer != null) {
            mc.thePlayer.addChatMessage(new ChatComponentText(text));
        } else if (notifier != null) {
            notifier.chat(text);
        }
    }
}

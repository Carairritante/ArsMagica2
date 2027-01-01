package am2.cinematics.client;

import am2.cinematics.AMCinematics;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GLContext;

/**
 * Captura o framebuffer em {@code rgb24} (PBO em ping-pong quando OpenGL 2.1 está
 * disponível, ou {@code glReadPixels} síncrono como fallback) e envia os quadros via
 * {@code stdin} para o FFmpeg em uma thread dedicada.
 */
final class VideoPipe {
    interface FrameConsumer {
        void onFrame(int frameIndex, byte[] rgb24BottomUp, int width, int height);
    }

    private static final int QUEUE_CAPACITY = 4;
    private static final byte[] POISON = new byte[0];

    final int width, height, frameBytes;
    final boolean usingPbo;
    private final int[] pbos = new int[2];
    private final ByteBuffer syncBuffer;
    private int writeSlot;
    private boolean hasPending;
    private int pendingFrame = -1;

    private final Process process;
    private final BlockingQueue<byte[]> toEncode = new ArrayBlockingQueue<byte[]>(QUEUE_CAPACITY);
    private final BlockingQueue<byte[]> pool = new ArrayBlockingQueue<byte[]>(QUEUE_CAPACITY + 2);
    private final Thread writerThread, stderrThread;
    private volatile Throwable ioError;
    private volatile boolean closed;
    private int submittedFrames, writtenFrames;

    VideoPipe(CaptureOptions opt, int capW, int capH, int outW, int outH, File outputVideo, File ffmpegLog) throws IOException {
        this.width = capW;
        this.height = capH;
        this.frameBytes = capW * capH * 3;
        this.usingPbo = GLContext.getCapabilities().OpenGL21;

        List<String> cmd = buildFfmpegCommand(opt, capW, capH, outW, outH, outputVideo);
        AMCinematics.log.info("Iniciando captura FFmpeg: " + cmd);
        ProcessBuilder pb = new ProcessBuilder(cmd);
        try {
            this.process = pb.start();
        } catch (IOException e) {
            throw new IOException("Não foi possível executar '" + opt.ffmpegExecutable()
                    + "'. Instale o FFmpeg no PATH ou use --ffmpeg <caminho>. (" + e.getMessage() + ")", e);
        }

        if (usingPbo) {
            syncBuffer = null;
            for (int i = 0; i < 2; i++) {
                pbos[i] = GL15.glGenBuffers();
                GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, pbos[i]);
                GL15.glBufferData(GL21.GL_PIXEL_PACK_BUFFER, (long) frameBytes, GL15.GL_STREAM_READ);
            }
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
        } else {
            syncBuffer = BufferUtils.createByteBuffer(frameBytes);
        }

        for (int i = 0; i < QUEUE_CAPACITY + 1; i++) pool.offer(new byte[frameBytes]);

        this.stderrThread = startStderrDrain(process.getErrorStream(), ffmpegLog);
        this.writerThread = startWriter(process.getOutputStream());
    }

    /** Monta a linha de comando do FFmpeg para vídeo mudo ({@code -an}), testável sem GL. */
    static List<String> buildFfmpegCommand(CaptureOptions opt, int capW, int capH, int outW, int outH, File outputVideo) {
        List<String> cmd = new ArrayList<String>();
        cmd.add(opt.ffmpegExecutable());
        cmd.add("-y");
        cmd.add("-f");
        cmd.add("rawvideo");
        cmd.add("-pix_fmt");
        cmd.add("rgb24");
        cmd.add("-s");
        cmd.add(capW + "x" + capH);
        cmd.add("-r");
        cmd.add(Integer.toString(opt.fps));
        cmd.add("-i");
        cmd.add("-");
        cmd.add("-an");

        StringBuilder vf = new StringBuilder("vflip");
        if (outW != capW || outH != capH) {
            vf.append(",scale=").append(outW).append(':').append(outH).append(":flags=lanczos");
        }
        cmd.add("-vf");
        cmd.add(vf.toString());

        if (opt.lossless) {
            cmd.add("-c:v");
            cmd.add("libx264rgb");
            cmd.add("-qp");
            cmd.add("0");
            cmd.add("-preset");
            cmd.add("ultrafast");
        } else {
            cmd.add("-c:v");
            cmd.add("libx264");
            cmd.add("-qp");
            cmd.add("10");
            cmd.add("-preset");
            cmd.add("fast");
            cmd.add("-pix_fmt");
            cmd.add("yuv420p");
        }
        cmd.add("-movflags");
        cmd.add("+faststart");
        cmd.add(outputVideo.getAbsolutePath());
        return cmd;
    }

    /** Lê o framebuffer atual e enfileira para o FFmpeg; notifica {@code consumer} com os bytes prontos. */
    void captureFrame(int frameIndex, FrameConsumer consumer) throws IOException {
        checkError();
        if (closed) return;
        int prevAlign = GL11.glGetInteger(GL11.GL_PACK_ALIGNMENT);
        int prevPbo = usingPbo ? GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING) : 0;
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
        try {
            if (!usingPbo) {
                syncBuffer.clear();
                GL11.glReadPixels(0, 0, width, height, GL11.GL_RGB, GL11.GL_UNSIGNED_BYTE, syncBuffer);
                byte[] frame = acquireBuffer();
                syncBuffer.rewind();
                syncBuffer.get(frame, 0, frameBytes);
                dispatch(frameIndex, frame, consumer);
                return;
            }
            int readSlot = 1 - writeSlot;
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, pbos[writeSlot]);
            GL11.glReadPixels(0, 0, width, height, GL11.GL_RGB, GL11.GL_UNSIGNED_BYTE, 0L);

            if (hasPending) {
                readPboSlot(readSlot, pendingFrame, consumer);
            }
            pendingFrame = frameIndex;
            hasPending = true;
            writeSlot = readSlot;
        } finally {
            if (usingPbo) GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, prevPbo);
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, prevAlign);
        }
    }

    /** Drena o último quadro pendente no PBO antes de encerrar o pipe. */
    void drain(FrameConsumer consumer) throws IOException {
        if (!usingPbo || !hasPending || closed) return;
        checkError();
        int prevPbo = GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING);
        try {
            int lastSlot = 1 - writeSlot;
            readPboSlot(lastSlot, pendingFrame, consumer);
            hasPending = false;
            pendingFrame = -1;
        } finally {
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, prevPbo);
        }
    }

    /** Leitura síncrona única de {@code rgb24} para o modo {@code /amdiretor sheet} (sem FFmpeg). */
    static byte[] readSingleFrameRgb24(int width, int height) {
        int bytes = width * height * 3;
        ByteBuffer buf = BufferUtils.createByteBuffer(bytes);
        int prevAlign = GL11.glGetInteger(GL11.GL_PACK_ALIGNMENT);
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
        try {
            GL11.glReadPixels(0, 0, width, height, GL11.GL_RGB, GL11.GL_UNSIGNED_BYTE, buf);
        } finally {
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, prevAlign);
        }
        byte[] out = new byte[bytes];
        buf.rewind();
        buf.get(out, 0, bytes);
        return out;
    }

    private void readPboSlot(int slot, int frameIndex, FrameConsumer consumer) throws IOException {
        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, pbos[slot]);
        ByteBuffer mapped = GL15.glMapBuffer(GL21.GL_PIXEL_PACK_BUFFER, GL15.GL_READ_ONLY, null);
        if (mapped == null) {
            throw new IOException("glMapBuffer retornou nulo ao ler PBO (GL error=" + GL11.glGetError() + ")");
        }
        byte[] frame;
        try {
            frame = acquireBuffer();
            mapped.get(frame, 0, frameBytes);
        } finally {
            GL15.glUnmapBuffer(GL21.GL_PIXEL_PACK_BUFFER);
        }
        dispatch(frameIndex, frame, consumer);
    }

    private void dispatch(int frameIndex, byte[] frame, FrameConsumer consumer) throws IOException {
        if (consumer != null) consumer.onFrame(frameIndex, frame, width, height);
        submittedFrames++;
        try {
            while (!toEncode.offer(frame, 200, TimeUnit.MILLISECONDS)) {
                checkError();
                if (closed) return;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Captura interrompida ao enviar quadro ao FFmpeg", e);
        }
    }

    private byte[] acquireBuffer() {
        byte[] buf = pool.poll();
        return buf != null ? buf : new byte[frameBytes];
    }

    private void checkError() throws IOException {
        Throwable err = ioError;
        if (err != null) {
            throw new IOException("Falha no pipe do FFmpeg: " + err.getMessage(), err);
        }
    }

    /** Fecha o pipe e aguarda o FFmpeg finalizar. Retorna o exit code (0 = sucesso). */
    int finish(boolean abort) {
        if (closed) return -1;
        closed = true;
        releaseGl();
        if (abort) {
            toEncode.clear();
            toEncode.offer(POISON);
            process.destroy();
        } else {
            try {
                toEncode.put(POISON);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        try {
            writerThread.join(abort ? 2000 : 15000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        int exit = waitForProcess(process, abort ? 3000L : 15000L);
        try {
            stderrThread.join(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return exit;
    }

    /** Aguarda o encerramento do processo externo com limite de tempo (Java 8 compatível, sem travar o cliente). */
    private static int waitForProcess(Process proc, long timeoutMs) {
        long deadline = System.nanoTime() + timeoutMs * 1000000L;
        while (true) {
            try {
                return proc.exitValue();
            } catch (IllegalThreadStateException running) {
                if (System.nanoTime() >= deadline) {
                    AMCinematics.log.warn("FFmpeg excedeu o tempo limite (" + timeoutMs + " ms); encerrando processo.");
                    proc.destroy();
                    try {
                        Thread.sleep(200L);
                        return proc.exitValue();
                    } catch (Throwable ignored) {
                        return -1;
                    }
                }
                try {
                    Thread.sleep(50L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    proc.destroy();
                    return -1;
                }
            }
        }
    }

    int writtenFrames() { return writtenFrames; }
    int submittedFrames() { return submittedFrames; }
    Throwable error() { return ioError; }

    private void releaseGl() {
        if (!usingPbo) return;
        for (int i = 0; i < pbos.length; i++) {
            if (pbos[i] != 0) {
                GL15.glDeleteBuffers(pbos[i]);
                pbos[i] = 0;
            }
        }
    }

    private Thread startWriter(final OutputStream stdin) {
        Thread t = new Thread("AMCinematics-FFmpeg-Writer") {
            @Override
            public void run() {
                OutputStream out = new BufferedOutputStream(stdin, 1 << 18);
                try {
                    while (true) {
                        byte[] frame = toEncode.take();
                        if (frame == POISON) break;
                        out.write(frame, 0, frameBytes);
                        writtenFrames++;
                        pool.offer(frame);
                    }
                    out.flush();
                } catch (Throwable e) {
                    if (!closed) ioError = e;
                } finally {
                    try { out.close(); } catch (IOException ignored) {}
                }
            }
        };
        t.setDaemon(true);
        t.start();
        return t;
    }

    private static Thread startStderrDrain(final InputStream stderr, final File logFile) {
        Thread t = new Thread("AMCinematics-FFmpeg-Log") {
            @Override
            public void run() {
                OutputStream out = null;
                try {
                    if (logFile != null) {
                        File parent = logFile.getParentFile();
                        if (parent != null && !parent.isDirectory()) parent.mkdirs();
                        out = new BufferedOutputStream(new FileOutputStream(logFile));
                    }
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = stderr.read(buf)) >= 0) {
                        if (out != null && n > 0) out.write(buf, 0, n);
                    }
                } catch (IOException ignored) {
                } finally {
                    if (out != null) try { out.close(); } catch (IOException ignored) {}
                    try { stderr.close(); } catch (IOException ignored) {}
                }
            }
        };
        t.setDaemon(true);
        t.start();
        return t;
    }
}

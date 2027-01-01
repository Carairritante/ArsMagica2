package am2.cinematics.client;

/** Relógio local em quartos de tick, com modo de passo fixo para captura determinística. */
final class ReviewClock {
    private int duration, quarter, speed = 4;
    private int first = 0, last;
    private boolean playing, loop;
    private boolean capture;
    private int captureFps = 60, captureFrom, captureTo, captureFrame, captureTotalFrames;

    ReviewClock(int duration, int tick) {
        this.duration = last = duration;
        seek(tick);
    }

    int tick() {
        if (capture) return Math.min(duration, (int) Math.floor(captureTime()));
        return quarter / 4;
    }

    double rate() { return speed / 4.0; }
    boolean playing() { return playing; }
    boolean looping() { return loop; }
    int first() { return first; }
    int last() { return last; }

    boolean capturing() { return capture; }
    int captureFps() { return captureFps; }
    int captureFrom() { return captureFrom; }
    int captureTo() { return captureTo; }
    int captureFrame() { return captureFrame; }
    int captureTotalFrames() { return captureTotalFrames; }
    double captureDeltaSeconds() { return 1.0 / captureFps; }
    boolean captureDone() { return !capture || captureFrame >= captureTotalFrames; }

    double captureTime() {
        if (!capture) return sample(0);
        return frameTime(captureFrom, captureTo, captureFrame, captureFps);
    }

    float capturePartial() {
        double t = captureTime();
        return (float) (t - Math.floor(t));
    }

    /** Tempo exato do quadro {@code frameIndex} em ticks, sem erro acumulado de ponto flutuante. */
    static double frameTime(int fromTick, int toTick, int frameIndex, int fps) {
        if (frameIndex <= 0) return fromTick;
        double t = fromTick + (frameIndex * 20.0) / fps;
        return Math.min(toTick, t);
    }

    /** Total de quadros para cobrir o intervalo {@code [fromTick, toTick)} no FPS desejado. */
    static int totalFrames(int fromTick, int toTick, int fps) {
        int ticks = Math.max(0, toTick - fromTick);
        if (ticks == 0) return 1;
        return Math.max(1, (int) Math.round((ticks * (double) fps) / 20.0));
    }

    void startCapture(int fromTick, int toTick, int fps) {
        captureFps = Math.max(10, Math.min(240, fps));
        captureFrom = Math.max(0, Math.min(duration, fromTick));
        captureTo = Math.max(captureFrom, Math.min(duration, toTick));
        captureTotalFrames = totalFrames(captureFrom, captureTo, captureFps);
        captureFrame = 0;
        capture = true;
        playing = false;
        loop = false;
        quarter = captureFrom * 4;
    }

    void stopCapture() {
        if (!capture) return;
        int current = tick();
        capture = false;
        quarter = 4 * Math.max(0, Math.min(duration, current));
    }

    /** Avança exatamente 1 quadro determinístico e retorna quantos ticks inteiros foram cruzados. */
    int stepCaptureFrame() {
        if (!capture || captureFrame >= captureTotalFrames) return 0;
        int before = (int) Math.floor(captureTime());
        captureFrame++;
        int after = captureFrame >= captureTotalFrames ? captureTo : (int) Math.floor(captureTime());
        quarter = 4 * Math.max(0, Math.min(duration, after));
        return Math.max(0, after - before);
    }

    double sample(float partial) {
        if (capture) return captureTime();
        double t = (quarter + (playing ? partial * speed : 0)) / 4.0;
        return Math.min(loop ? last : duration, t);
    }

    void resize(int length) {
        if (last == duration) last = length;
        duration = length;
        last = Math.min(length, last);
        if (first >= last) {
            first = 0;
            loop = false;
        }
        if (capture) stopCapture();
        seek(tick());
    }

    void seek(int tick) {
        if (capture) return;
        playing = false;
        quarter = 4 * Math.max(0, Math.min(duration, tick));
        if (tick() < first || tick() > last) loop = false;
    }

    void markIn() {
        if (capture) return;
        first = Math.min(tick(), duration - 1);
        if (last <= first) last = duration;
    }

    void markOut() {
        if (capture) return;
        last = Math.max(1, tick());
        if (first >= last) first = 0;
    }

    void toggleLoop() {
        if (capture) return;
        loop = !loop;
        if (loop && (tick() < first || tick() > last)) quarter = first * 4;
    }

    void togglePlay() {
        if (capture) return;
        if (!playing && !loop && tick() == duration) quarter = 0;
        playing = !playing;
    }

    void speed(boolean faster) {
        if (capture) return;
        speed = faster ? Math.min(8, speed * 2) : Math.max(1, speed / 2);
    }

    /** Quantidade de ticks cruzados, inclusive ao voltar para o início do trecho. */
    int advance() {
        if (capture) return 0;
        int before = tick();
        if (playing) {
            quarter += speed;
            if (loop && tick() > last) {
                int crossed = tick() - before;
                quarter = first * 4 + quarter - (last + 1) * 4;
                return crossed;
            } else if (!loop && tick() >= duration) {
                seek(duration);
            }
        }
        return tick() - before;
    }
}

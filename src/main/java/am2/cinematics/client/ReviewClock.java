package am2.cinematics.client;

/** Relógio local em quartos de tick. O fim do intervalo de repetição é inclusivo. */
final class ReviewClock {
    private int duration, quarter, speed = 4;
    private int first = 0, last;
    private boolean playing, loop;

    ReviewClock(int duration, int tick) {
        this.duration = last = duration;
        seek(tick);
    }

    int tick() { return quarter / 4; }
    double rate() { return speed / 4.0; }
    boolean playing() { return playing; }
    boolean looping() { return loop; }
    int first() { return first; }
    int last() { return last; }

    double sample(float partial) {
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
        seek(tick());
    }

    void seek(int tick) {
        playing = false;
        quarter = 4 * Math.max(0, Math.min(duration, tick));
        if (tick() < first || tick() > last) loop = false;
    }

    void markIn() {
        first = Math.min(tick(), duration - 1);
        if (last <= first) last = duration;
    }

    void markOut() {
        last = Math.max(1, tick());
        if (first >= last) first = 0;
    }

    void toggleLoop() {
        loop = !loop;
        if (loop && (tick() < first || tick() > last)) quarter = first * 4;
    }

    void togglePlay() {
        if (!playing && !loop && tick() == duration) quarter = 0;
        playing = !playing;
    }

    void speed(boolean faster) {
        speed = faster ? Math.min(8, speed * 2) : Math.max(1, speed / 2);
    }

    /** Quantidade de ticks cruzados, inclusive ao voltar para o início do trecho. */
    int advance() {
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

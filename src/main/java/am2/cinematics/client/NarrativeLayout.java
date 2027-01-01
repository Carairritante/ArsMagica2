package am2.cinematics.client;

/**
 * Regras puras de posicionamento seguro (respeitando o letterbox) e curvas de
 * entrada/saída sincronizadas aos ticks da cena para balões, legendas e prompts.
 */
final class NarrativeLayout {
    static final int BAR_TICKS = 10;
    static final int SAFE_MARGIN = 8;

    private NarrativeLayout() {}

    /** Altura atual de cada faixa do letterbox em pixels escalados. */
    static int letterboxBar(int screenHeight, double letterboxRatio, double time, int duration, boolean showLetterbox) {
        if (!showLetterbox || letterboxRatio <= 0 || screenHeight <= 0) return 0;
        double slide = Math.max(0.0, Math.min(1.0, Math.min(time, duration - time) / BAR_TICKS));
        return (int) Math.round(screenHeight * letterboxRatio * slide);
    }

    /**
     * Garante que um bloco de altura {@code boxHeight} nunca invada as faixas superior
     * ou inferior do letterbox, preservando a área central quando há folga.
     */
    static float clampTop(float requestedTop, float boxHeight, int screenHeight, int letterboxBar) {
        float safeTop = letterboxBar + SAFE_MARGIN;
        float safeBottom = screenHeight - letterboxBar - SAFE_MARGIN;
        float available = safeBottom - safeTop;
        if (available <= 0F) return Math.max(0F, (screenHeight - boxHeight) * 0.5F);
        if (boxHeight >= available) return safeTop + (available - boxHeight) * 0.5F;
        return Math.max(safeTop, Math.min(safeBottom - boxHeight, requestedTop));
    }

    /** Posição vertical limpa para o painel de Mana Shield logo acima do letterbox inferior. */
    static float effortTop(float panelHeight, int screenHeight, int letterboxBar) {
        float target = screenHeight - letterboxBar - SAFE_MARGIN - panelHeight - 4F;
        return clampTop(target, panelHeight, screenHeight, letterboxBar);
    }

    /** Envelope suave (0..1) sincronizado aos ticks da cena (ease-out na entrada, ease-in na saída). */
    static float envelope(double localTicks, int durationTicks, double inTicks, double outTicks) {
        if (durationTicks <= 0 || localTicks < 0 || localTicks >= durationTicks) return 0F;
        double enter = inTicks <= 0 ? 1.0 : easeOutCubic(localTicks / inTicks);
        double exit = outTicks <= 0 ? 1.0 : easeOutCubic((durationTicks - localTicks) / outTicks);
        return (float) Math.max(0.0, Math.min(1.0, Math.min(enter, exit)));
    }

    /** Deslocamento vertical sutil na entrada (chega de baixo) e saída (sobe levemente). */
    static float slideY(double localTicks, int durationTicks, double inTicks, double outTicks, float distance) {
        double enter = inTicks <= 0 ? 1.0 : easeOutCubic(localTicks / inTicks);
        double exit = outTicks <= 0 ? 1.0 : easeOutCubic((durationTicks - localTicks) / outTicks);
        return (float) ((1.0 - enter) * distance - (1.0 - exit) * distance * 0.35);
    }

    static double easeOutCubic(double u) {
        double c = Math.max(0.0, Math.min(1.0, u));
        double v = 1.0 - c;
        return 1.0 - v * v * v;
    }
}

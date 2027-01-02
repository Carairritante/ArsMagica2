package am2.cinematics.client;

/**
 * Estado puro e curva temporal dos micro-impactos de tela em combate
 * (onda de choque radial, aberração cromática direcional e pulso nas bordas).
 * Mantido sem dependências OpenGL para ser validado em testes unitários.
 */
public final class CombatImpactState {
    public enum Kind {
        /** Golpe pesado de Guardião ou Orathion projetado na posição do impacto. */
        BLOW(1, 0.26D, 0.20D, 0.06F, 1.05F, 0.065F, 0.015F, 0.0085F, 0.36F, 0.22F),
        /** Quebra de uma Lei do Orathion (estilhaço arcano). */
        LAW_BREAK(3, 0.36D, 0.14D, 0.04F, 1.24F, 0.080F, 0.019F, 0.0110F, 0.48F, 0.28F),
        /** Abertura de janela de contra-ataque (pulso dourado ressonante, sem cegar). */
        COUNTER(2, 0.34D, 0.22D, 0.08F, 1.18F, 0.095F, 0.010F, 0.0055F, 0.34F, 0.18F),
        /** Transição de fase em combate ao vivo. */
        PHASE(4, 0.42D, 0.28D, 0.05F, 1.30F, 0.100F, 0.017F, 0.0095F, 0.42F, 0.34F),
        /** Quebra do Mana Shield do jogador local (fratura ciano nas bordas). */
        SHIELD_BREAK(3, 0.30D, 0.16D, 0.18F, 1.20F, 0.110F, 0.013F, 0.0145F, 0.46F, 0.36F);

        final int priority;
        final double duration;
        final double cooldown;
        final float radiusStart, radiusEnd, thickness;
        final float warp, chroma, flash, vignette;

        Kind(int priority, double duration, double cooldown,
                float radiusStart, float radiusEnd, float thickness,
                float warp, float chroma, float flash, float vignette) {
            this.priority = priority;
            this.duration = duration;
            this.cooldown = cooldown;
            this.radiusStart = radiusStart;
            this.radiusEnd = radiusEnd;
            this.thickness = thickness;
            this.warp = warp;
            this.chroma = chroma;
            this.flash = flash;
            this.vignette = vignette;
        }
    }

    public static final class Sample {
        public boolean active;
        public float u, v;
        public float r, g, b;
        public float radius, thickness, warp;
        public float chroma, flash, vignette;
        public float clock;
    }

    private Kind kind;
    private double startedAt = -10D;
    private double lastTriggerAt = -10D;
    private float strength;
    private float u = 0.5F, v = 0.5F;
    private float r = 1F, g = 0.82F, b = 0.35F;

    public void clear() {
        kind = null;
        startedAt = -10D;
        lastTriggerAt = -10D;
        strength = 0F;
    }

    /**
     * Dispara um pulso de micro-impacto. Respeita cooldown para evitar sobreposição
     * caótica em golpes múltiplos, permitindo upgrade imediato por eventos de maior
     * prioridade ou força significativamente maior.
     */
    public boolean trigger(double now, Kind nextKind, float nextStrength, double screenU, double screenV, float[] tint) {
        if (nextKind == null || nextStrength <= 0.05F) return false;
        float clamped = Math.max(0F, Math.min(1.25F, nextStrength));
        if (kind != null) {
            double age = now - startedAt;
            if (age >= 0D && age < kind.duration) {
                double remaining = Math.max(0D, 1D - age / kind.duration);
                double effectiveCurrent = strength * remaining;
                boolean higherPriority = nextKind.priority > kind.priority;
                boolean strongerUpgrade = nextKind.priority == kind.priority
                        && (now - lastTriggerAt >= nextKind.cooldown || clamped > effectiveCurrent * 1.25D);
                if (!higherPriority && !strongerUpgrade) return false;
            } else if (now - lastTriggerAt < nextKind.cooldown && nextKind.priority <= kind.priority) {
                return false;
            }
        }
        kind = nextKind;
        startedAt = now;
        lastTriggerAt = now;
        strength = clamped;
        u = clamp01((float) screenU);
        v = clamp01((float) screenV);
        if (tint != null && tint.length >= 3) {
            r = clamp01(tint[0]);
            g = clamp01(tint[1]);
            b = clamp01(tint[2]);
        } else {
            r = 1F;
            g = 0.82F;
            b = 0.35F;
        }
        return true;
    }

    /** Atualiza o foco projetado em tela (ex.: enquanto a câmera gira durante um golpe). */
    public void updateFocus(double screenU, double screenV) {
        if (kind == null) return;
        u = clamp01((float) screenU);
        v = clamp01((float) screenV);
    }

    /** Amostra os parâmetros do shader no instante {@code now} (em segundos). */
    public boolean sample(double now, Sample out) {
        out.active = false;
        if (kind == null) return false;
        double age = now - startedAt;
        if (age < 0D || age >= kind.duration) {
            kind = null;
            return false;
        }
        double t = age / kind.duration;
        // Expansão rápida no início com desaceleração natural (ease-out cúbico).
        double easeOut = 1D - Math.pow(1D - t, 3D);
        // Ataque quase instantâneo (8%) seguido de queda suave até 0.
        double attack = t < 0.08D ? (t / 0.08D) : 1D;
        double decay = Math.pow(1D - t, 1.55D);
        double env = attack * decay;
        double fastDecay = attack * Math.pow(1D - t, 2.35D);

        out.active = true;
        out.u = u;
        out.v = v;
        out.r = r;
        out.g = g;
        out.b = b;
        out.radius = (float) (kind.radiusStart + (kind.radiusEnd - kind.radiusStart) * easeOut);
        out.thickness = (float) (kind.thickness * (0.75D + 0.55D * t));
        out.warp = (float) (kind.warp * strength * env);
        out.chroma = (float) (kind.chroma * strength * fastDecay);
        out.flash = (float) (kind.flash * strength * fastDecay);
        out.vignette = (float) (kind.vignette * strength * env);
        out.clock = (float) (now % 1000D);
        return true;
    }

    public boolean isActive(double now) {
        return kind != null && now >= startedAt && (now - startedAt) < kind.duration;
    }

    private static float clamp01(float value) {
        return value < 0F ? 0F : value > 1F ? 1F : value;
    }
}

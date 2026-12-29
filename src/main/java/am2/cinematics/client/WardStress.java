package am2.cinematics.client;

import am2.cinematics.scene.PlanetPressure;

/** Estado local da folha do planeta. A prévia guarda uma cópia por tick, inclusive os disparos de áudio. */
final class WardStress {
    static final int NONE = 0, SNAP = 1, SURGE = 2, HIT = 3;
    static final int TRAVEL = 14;
    double fracture, recovery = TRAVEL;
    /** Na disputa em grupo: quanto falta para a tela se partir, de 0 a 1. */
    double crisis;
    /** O remendo de um amigo: de onde sai, a partir do centro da tela, e quanto já andou; negativo sem nenhum. */
    double mendX, mendZ, mend = -1;
    private int cooldown, band;
    private boolean strained;
    private int cue;

    void follow(WardStress previous, double grip, double danger, double support) {
        follow(previous, grip, danger, support, 0);
    }

    void follow(WardStress previous, double grip, double danger, double support, double strain) {
        // Usar também o sinal suavizado da mão: um segundo sem sustentar já deve ser visível.
        double slip = PlanetPressure.slip(grip);
        crisis = previous.crisis + (strain - previous.crisis) * (strain > previous.crisis ? .075 : .22);
        double target = Math.max(crisis, Math.min(1, .78 * slip + .86 * danger) * (1 - .30 * support));
        fracture = previous.fracture + (target - previous.fracture) * (target > previous.fracture ? .22 : .30);
        recovery = Math.min(TRAVEL, previous.recovery + 1);
        cooldown = Math.max(0, previous.cooldown - 1);
        band = previous.band;
        strained = previous.strained;
        cue = NONE;
        if (fracture >= .36 && slip >= .55 || crisis >= .6) strained = true;
        if (slip >= .55) recovery = TRAVEL;
        if (strained && slip < .42 && danger < .45 && crisis < .5 && fracture < previous.fracture) {
            recovery = 0;
            strained = false;
            band = 0;
            if (cooldown == 0) cue = SURGE;
            cooldown = 10;
        } else if (fracture >= .28 + .44 * band && band < 2 && recovery >= TRAVEL) {
            if (cooldown == 0) {
                band++;
                cue = SNAP;
                cooldown = 10;
            }
        } else if (fracture < .12) band = 0;
    }

    void interpolate(WardStress a, WardStress b, double u) {
        fracture = a.fracture + (b.fracture - a.fracture) * u;
        crisis = a.crisis + (b.crisis - a.crisis) * u;
        // O pulso nasce no tick da recuperação, nunca viaja ao contrário entre 14 e 0.
        boolean jump = b.recovery < a.recovery || b.recovery > a.recovery + 1;
        recovery = jump && u < 1 ? a.recovery : a.recovery + (b.recovery - a.recovery) * u;
        WardStress current = u < 1 ? a : b;
        cue = current.cue;
        cooldown = current.cooldown;
        band = current.band;
        strained = current.strained;
    }

    int sound(int tick, boolean solo) {
        if (cue != NONE) return cue;
        return solo && PlanetPressure.impact(tick) && cooldown <= 5 ? HIT : NONE;
    }

    static double front(double held, boolean solo) {
        if (!solo || held < PlanetPressure.FIRST) return -1;
        double age = (held - PlanetPressure.FIRST) % PlanetPressure.PERIOD;
        return age < TRAVEL ? age / TRAVEL : -1;
    }
}

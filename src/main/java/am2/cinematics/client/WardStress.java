package am2.cinematics.client;

import am2.cinematics.scene.PlanetPressure;

/** Estado local da folha do planeta. A prévia guarda uma cópia por tick, inclusive os disparos de áudio. */
final class WardStress {
    static final int NONE = 0, SNAP = 1, SURGE = 2, HIT = 3;
    static final int TRAVEL = 14;
    double fracture, recovery = TRAVEL;
    /** Na disputa em grupo: quanto falta para a tela se partir, de 0 a 1. */
    double crisis;
    /** A parte dos hexágonos que já caiu, de 0 a 1. Nunca diminui. */
    double worn;
    /** A força de um amigo: de onde sai, a partir do centro da tela, e quanto já andou; negativo sem nenhuma. */
    double holdX, holdZ, hold = -1;
    /** Onde quem segura a tela está, a partir do centro dela: a placa em cima dele é a última a cair. */
    double standX, standZ;
    /** Ticks que uma placa leva para cair. */
    static final int FALL = 44;
    /** O desgaste nos últimos ticks, do mais novo ao mais velho: diz há quanto tempo cada placa se soltou. */
    private final double[] past = new double[FALL];
    private double next, part, wear;
    private int cooldown, band;
    private boolean strained;
    private int cue;

    void follow(WardStress previous, double grip, double danger, double support) {
        follow(previous, grip, danger, support, 0, 0);
    }

    void follow(WardStress previous, double grip, double danger, double support, double strain, double wear) {
        // Usar também o sinal suavizado da mão: um segundo sem sustentar já deve ser visível.
        double slip = PlanetPressure.slip(grip);
        crisis = previous.crisis + (strain - previous.crisis) * (strain > previous.crisis ? .075 : .22);
        double target = Math.max(crisis, Math.min(1, .78 * slip + .86 * danger) * (1 - .30 * support));
        fracture = previous.fracture + (target - previous.fracture) * (target > previous.fracture ? .22 : .30);
        // Soltar o botão também custa placas, e segurar de novo não as traz de volta.
        double lost = Math.max(wear, Math.max(.9 * danger, .3 * slip));
        worn = Math.max(previous.worn, previous.worn + (lost - previous.worn) * .11);
        past[0] = next = worn;
        System.arraycopy(previous.past, 0, past, 1, FALL - 1);
        part = 0;
        this.wear = wear;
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
        // Mais um chegou, e mais um pedaço se foi.
        if (cue == NONE && cooldown == 0 && previous.wear > 0 && wear > previous.wear + .04) {
            cue = SNAP;
            cooldown = 10;
        }
    }

    /** Ticks desde que a placa deste nível se soltou, ou -1 se ela ainda está na tela. */
    double fallen(double level) {
        if (worn < level) return -1;
        double newer = next;
        for (int k = 0; k < FALL; k++) {
            if (past[k] < level) return Math.max(0, k + part - (level - past[k]) / Math.max(1e-9, newer - past[k]));
            newer = past[k];
        }
        return FALL;
    }

    /** O tranco de um pedaço que acabou de se soltar, de 0 a 1. */
    double breaking() {
        return Math.min(1, 7 * (worn - past[5]));
    }

    /**
     * A ordem em que a placa cai, de 0 a 1, a mesma do shader. As contas do sorteio são inteiras para dar igual
     * nos dois; a onda larga faz os buracos crescerem em manchas.
     */
    static double level(int n, int m) {
        double luck = Math.floorMod(n * n * 7 + m * m * 13 + n * m * 5 + n * 31 + m * 17, 101) / 101.;
        double patch = .5 + .5 * Math.sin(n * .43 + 1.7 * Math.sin(m * .31)) * Math.cos(m * .37 + .9 * Math.sin(n * .23));
        double u = Math.max(0, Math.min(1, (.55 * luck + .45 * patch - .12) / .76));
        return .02 + .97 * u * u * (3 - 2 * u);
    }

    /** O mesmo, contando com quem segura: a placa em cima da coluna dele resiste até o fim. */
    double level(int n, int m, double x, double z) {
        double dx = x - standX, dz = z - standZ;
        return level(n, m) + Math.exp(-(dx * dx + dz * dz) / 60);
    }

    void interpolate(WardStress a, WardStress b, double u) {
        fracture = a.fracture + (b.fracture - a.fracture) * u;
        crisis = a.crisis + (b.crisis - a.crisis) * u;
        worn = a.worn + (b.worn - a.worn) * u;
        next = b.worn;
        part = u < 1 ? u : 0;
        // O pulso nasce no tick da recuperação, nunca viaja ao contrário entre 14 e 0.
        boolean jump = b.recovery < a.recovery || b.recovery > a.recovery + 1;
        recovery = jump && u < 1 ? a.recovery : a.recovery + (b.recovery - a.recovery) * u;
        WardStress current = u < 1 ? a : b;
        System.arraycopy(current.past, 0, past, 0, FALL);
        wear = current.wear;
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

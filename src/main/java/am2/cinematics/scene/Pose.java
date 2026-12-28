package am2.cinematics.scene;

import java.util.List;

/**
 * Pose roteirizada do jogador-âncora: cabeça, ombros e cotovelos. Não depende do
 * Minecraft. Ângulos em graus, com os eixos do ModelBiped: X negativo leva o
 * braço para a frente e, no cotovelo, dobra o antebraço para a frente.
 */
public final class Pose {
    /** Índices de um braço. */
    public static final int X = 0, Y = 1, Z = 2, ELBOW = 3;
    /** Índices de uma perna, além de {@link #X}: abrir para o lado e dobrar o joelho. */
    public static final int SPREAD = 1, KNEE = 2;
    /** Ângulo do braço direito parado segurando um item (ModelBiped). */
    static final double HOLDING_X = -18;
    /** Distância do cotovelo até a palma, em pixels do modelo. */
    private static final double FOREARM = 5.5;

    /** Altura do meio do corpo, em volta do qual ele gira. */
    public static final double MIDDLE = 0.95;

    /** Alvo da sola em blocos, relativo à marca do ator antes do deslocamento move. */
    public static final class Foot {
        public final double[] target = new double[3];
        public double plant;

        void copy(Foot from) {
            plant = from.plant;
            System.arraycopy(from.target, 0, target, 0, 3);
        }

        void sample(Foot a, Foot b, double u) {
            plant = mix(a.plant, b.plant, u);
            if (plant == 0) return;
            // Ao soltar/apoiar, variar o peso sem puxar a sola para a origem.
            for (int n = 0; n < 3; n++) {
                target[n] = a.plant == 0 ? b.target[n] : b.plant == 0 ? a.target[n] : mix(a.target[n], b.target[n], u);
            }
        }
    }

    public static final class Key {
        public int t;
        /** 0 = pose normal do jogo, 1 = pose do roteiro. */
        public double weight;
        /** Inclinação da cabeça (negativo olha para cima) e tremor em graus. */
        public double head, tremor;
        /** Quantos blocos o corpo flutua (só no desenho). */
        public double lift;
        /** O corpo levado para longe (direita, cima, frente), também só no desenho. */
        public final double[] move = new double[3];
        /** Graus em volta do meio do corpo: deitar para a frente, tombar de lado e virar. */
        public double lean, roll, turn;
        /** Pernas se debatendo (0 a 1) e corpo fora de vista. */
        public double kick;
        public boolean hidden;
        /** Luz no corpo, para ele não sumir numa cena escura (0 = a do lugar, 1 = cheia). */
        public double light;
        public final double[] right = new double[4], left = new double[4];
        /** Tronco dobrado para a frente a partir do quadril, em graus. */
        public double waist;
        /** Descida extra em pixels. Os ângulos são locais ao respectivo pai. */
        public double rootDrop, hipYaw, chestYaw, chestRoll, headYaw;
        public final Foot rightFoot = new Foot(), leftFoot = new Foot();
        /** Propriedades do segmento de chegada. Não são herdadas pela chave seguinte. */
        Scene.Ease ease = Scene.Ease.IN_OUT;
        double[] controls;
        double delay, inertia;
        /** Pernas: {@link #X} (negativo leva a coxa para a frente), {@link #SPREAD} e {@link #KNEE} (dobra para trás). */
        public final double[] rightLeg = new double[3], leftLeg = new double[3];
        /** Chega a este ponto em velocidade constante ("ease": "linear"), em vez de parar nele. */
        public boolean even;

        public void copy(Key from) {
            weight = from.weight;
            head = from.head;
            tremor = from.tremor;
            lift = from.lift;
            lean = from.lean;
            roll = from.roll;
            turn = from.turn;
            kick = from.kick;
            hidden = from.hidden;
            light = from.light;
            waist = from.waist;
            rootDrop = from.rootDrop;
            hipYaw = from.hipYaw;
            chestYaw = from.chestYaw;
            chestRoll = from.chestRoll;
            headYaw = from.headYaw;
            rightFoot.copy(from.rightFoot);
            leftFoot.copy(from.leftFoot);
            System.arraycopy(from.rightLeg, 0, rightLeg, 0, 3);
            System.arraycopy(from.leftLeg, 0, leftLeg, 0, 3);
            System.arraycopy(from.move, 0, move, 0, 3);
            System.arraycopy(from.right, 0, right, 0, 4);
            System.arraycopy(from.left, 0, left, 0, 4);
        }
    }

    /** Altura do quadril no modelo e comprimento de meia perna, em pixels. */
    public static final double HIP = 12, HALF_LEG = 6;

    private Pose() {}

    /** O corpo se dobra: tronco e pernas são desenhados articulados, com os pés no chão. */
    public static boolean bends(Key key) {
        if (key == null) return false;
        double sum = Math.abs(key.waist) + key.rootDrop + Math.abs(key.hipYaw)
                + Math.abs(key.chestYaw) + Math.abs(key.chestRoll) + key.rightFoot.plant + key.leftFoot.plant;
        for (int n = 0; n < 3; n++) sum += Math.abs(key.rightLeg[n]) + Math.abs(key.leftLeg[n]);
        return sum * key.weight > 0.01;
    }

    /** Quantos pixels o quadril desce para a perna mais esticada (ou o joelho dela) tocar o chão. */
    public static double drop(Key key) {
        if (!bends(key)) return 0;
        double auto = 2 * HALF_LEG - Math.max(reach(key.rightLeg, key.weight), reach(key.leftLeg, key.weight));
        return key.rootDrop == 0 ? auto : Math.min(2 * HALF_LEG, auto + key.rootDrop * key.weight);
    }

    private static double reach(double[] leg, double weight) {
        double thigh = Math.cos(Math.toRadians(leg[X] * weight));
        double shin = Math.max(0, Math.cos(Math.toRadians((leg[X] + leg[KNEE]) * weight)));
        return HALF_LEG * (thigh + shin) * Math.cos(Math.toRadians(leg[SPREAD] * weight));
    }

    /** Fora do intervalo vale o primeiro ou o último ponto. @return falso se não há pose */
    public static boolean sample(List<Key> keys, double time, Key out) {
        if (keys.isEmpty()) return false;
        int i = 0;
        while (i + 2 < keys.size() && keys.get(i + 1).t <= time) i++;
        Key a = keys.get(i), b = keys.get(Math.min(i + 1, keys.size() - 1));
        double t = b.t == a.t ? 0 : (time - a.t) / (b.t - a.t);
        Scene.Ease curve = b.even ? Scene.Ease.LINEAR : b.ease;
        double u = curve.at(t, b.controls);
        double safe = Math.max(0, Math.min(1, u));
        // Retardar a saída das extremidades sem atrasar o contato agendado.
        double chest = b.delay == 0 ? u : curve.at((t - .5 * b.delay) / (1 - .5 * b.delay), b.controls);
        double arm = b.delay == 0 ? u : curve.at((t - b.delay) / (1 - b.delay), b.controls);
        out.weight = mix(a.weight, b.weight, safe);
        out.head = mix(a.head, b.head, chest);
        out.headYaw = mix(a.headYaw, b.headYaw, chest);
        out.tremor = mix(a.tremor, b.tremor, safe);
        out.lift = mix(a.lift, b.lift, safe);
        out.lean = mix(a.lean, b.lean, u);
        out.roll = mix(a.roll, b.roll, u);
        out.turn = mix(a.turn, b.turn, u);
        out.kick = mix(a.kick, b.kick, safe);
        out.light = mix(a.light, b.light, safe);
        out.waist = mix(a.waist, b.waist, chest);
        out.rootDrop = mix(a.rootDrop, b.rootDrop, safe);
        out.hipYaw = mix(a.hipYaw, b.hipYaw, u);
        out.chestYaw = mix(a.chestYaw, b.chestYaw, chest);
        out.chestRoll = mix(a.chestRoll, b.chestRoll, chest);
        out.hidden = time >= b.t ? b.hidden : a.hidden;
        out.rightFoot.sample(a.rightFoot, b.rightFoot, safe);
        out.leftFoot.sample(a.leftFoot, b.leftFoot, safe);
        for (int n = 0; n < 3; n++) {
            out.move[n] = mix(a.move[n], b.move[n], u);
            out.rightLeg[n] = mix(a.rightLeg[n], b.rightLeg[n], safe);
            out.leftLeg[n] = mix(a.leftLeg[n], b.leftLeg[n], safe);
        }
        for (int n = 0; n < 4; n++) {
            out.right[n] = mix(a.right[n], b.right[n], arm);
            out.left[n] = mix(a.left[n], b.left[n], arm);
        }
        followThrough(keys, i, time, out);
        return true;
    }

    private static double mix(double a, double b, double u) {
        return a + (b - a) * u;
    }

    /** Cauda de oito ticks calculada a partir das chaves, sem integrar por frame. */
    private static void followThrough(List<Key> keys, int i, double time, Key out) {
        if (i + 1 < keys.size() && time >= keys.get(i + 1).t) i++;
        for (; i > 0; i--) {
            Key b = keys.get(i);
            double age = time - b.t;
            if (age >= 8 || b.hidden) break;
            if (age <= 0 || b.inertia == 0) continue;
            Key a = keys.get(i - 1);
            double fade = 1 - age / 8;
            double strength = b.inertia * Math.min(1, 4.0 / (b.t - a.t))
                    * Math.sin(Math.PI * age / 4) * fade * fade;
            out.waist += impulse(b.waist - a.waist, strength * .4);
            out.chestYaw += impulse(b.chestYaw - a.chestYaw, strength * .5);
            out.chestRoll += impulse(b.chestRoll - a.chestRoll, strength * .5);
            for (int n = 0; n < 4; n++) {
                out.right[n] += impulse(b.right[n] - a.right[n], strength);
                out.left[n] += impulse(b.left[n] - a.left[n], strength);
            }
        }
    }

    private static double impulse(double degrees, double strength) {
        return Math.max(-18, Math.min(18, degrees * .22)) * strength;
    }

    /**
     * Posição da palma no espaço local da cena (direita, cima, frente), com o
     * jogador na âncora olhando para a frente. {@code key} pode ser nulo.
     */
    public static void hand(Key key, boolean right, double[] out) {
        double weight = key == null ? 0 : key.weight;
        double[] arm = key == null ? new double[4] : right ? key.right : key.left;
        double idle = right ? HOLDING_X : 0;
        double x = idle + (arm[X] - idle) * weight;
        double[] p = { 0, FOREARM, 0 };
        rotateX(p, arm[ELBOW] * weight);
        p[0] += right ? -1 : 1;
        p[1] += 4;
        rotateX(p, x);
        rotateY(p, arm[Y] * weight);
        rotateZ(p, arm[Z] * weight);
        fromTorso(key, p[0] + (right ? -5 : 5), p[1] + 2, p[2], out);
        carry(key, out);
    }

    /** Posição do coração no mesmo espaço de {@link #hand}. {@code key} pode ser nulo. */
    public static void heart(Key key, double[] out) {
        fromTorso(key, 1.4, 3.6, -2.2, out);
        carry(key, out);
    }

    /** Um ponto do tronco, em pixels do modelo, com o corpo dobrado. */
    static void fromTorso(Key key, double x, double y, double z, double[] out) {
        double[] p = { x, y - HIP, z };
        if (bends(key)) {
            rotateX(p, key.waist * key.weight);
            if (key.chestRoll != 0) rotateZ(p, key.chestRoll * key.weight);
            if (key.hipYaw + key.chestYaw != 0) rotateY(p, (key.hipYaw + key.chestYaw) * key.weight);
        }
        toLocal(p[0], p[1] + HIP + drop(key), p[2], out);
    }

    /** Leva junto o que está preso a um corpo que gira, flutua ou foi levado. */
    static void carry(Key key, double[] out) {
        if (key == null) return;
        // Nos eixos do desenho, em que x cresce para a esquerda da cena.
        double[] p = { -out[0], out[1] - MIDDLE, out[2] };
        rotateZ(p, key.roll);
        rotateX(p, key.lean);
        rotateY(p, -key.turn);
        out[0] = -p[0];
        out[1] = p[1] + MIDDLE + key.lift;
        out[2] = p[2];
        for (int n = 0; n < 3; n++) out[n] += key.move[n];
    }

    /** Reposiciona apenas o desenho para manter a pelve presa durante uma captura no ar. */
    public static void anchorHip(Key key, double x, double y, double z) {
        double[] hip = new double[3];
        fromTorso(key, 0, HIP, 0, hip);
        carry(key, hip);
        key.move[0] += x - hip[0];
        key.move[1] += y - hip[1];
        key.move[2] += z - hip[2];
    }

    /** Inversa de carry e toLocal, até a base da pelve. */
    static void toPelvis(Key k, double[] point, double[] out) {
        out[0] = k.move[0] - point[0];
        out[1] = point[1] - k.move[1] - MIDDLE - k.lift;
        out[2] = point[2] - k.move[2];
        rotateY(out, k.turn);
        rotateX(out, -k.lean);
        rotateZ(out, -k.roll);
        out[0] *= 16 / 0.9375;
        out[1] = 16 * (1.5078125 - (out[1] + MIDDLE) / 0.9375) - HIP - drop(k);
        out[2] *= -16 / 0.9375;
        rotateY(out, -k.hipYaw * k.weight);
    }

    /** Converte um ponto do modelo do jogador (pixels, Y para baixo, frente -Z) em local. */
    public static void toLocal(double x, double y, double z, double[] out) {
        out[0] = -0.9375 * x / 16;
        out[1] = 0.9375 * (1.5078125 - y / 16);
        out[2] = -0.9375 * z / 16;
    }

    // Mesma convenção de glRotatef; ModelRenderer aplica X, depois Y, depois Z ao vértice.
    public static void rotateX(double[] p, double degrees) {
        double c = Math.cos(Math.toRadians(degrees)), s = Math.sin(Math.toRadians(degrees));
        double y = p[1] * c - p[2] * s, z = p[1] * s + p[2] * c;
        p[1] = y;
        p[2] = z;
    }

    public static void rotateY(double[] p, double degrees) {
        double c = Math.cos(Math.toRadians(degrees)), s = Math.sin(Math.toRadians(degrees));
        double x = p[0] * c + p[2] * s, z = -p[0] * s + p[2] * c;
        p[0] = x;
        p[2] = z;
    }

    static void rotateZ(double[] p, double degrees) {
        double c = Math.cos(Math.toRadians(degrees)), s = Math.sin(Math.toRadians(degrees));
        double x = p[0] * c - p[1] * s, y = p[0] * s + p[1] * c;
        p[0] = x;
        p[1] = y;
    }
}

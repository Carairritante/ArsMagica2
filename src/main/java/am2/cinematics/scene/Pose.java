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
    private static final double HOLDING_X = -18;
    /** Distância do cotovelo até a palma, em pixels do modelo. */
    private static final double FOREARM = 5.5;

    /** Altura do meio do corpo, em volta do qual ele gira. */
    public static final double MIDDLE = 0.95;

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
        double sum = Math.abs(key.waist);
        for (int n = 0; n < 3; n++) sum += Math.abs(key.rightLeg[n]) + Math.abs(key.leftLeg[n]);
        return sum * key.weight > 0.01;
    }

    /** Quantos pixels o quadril desce para a perna mais esticada (ou o joelho dela) tocar o chão. */
    public static double drop(Key key) {
        return bends(key) ? 2 * HALF_LEG - Math.max(reach(key.rightLeg, key.weight), reach(key.leftLeg, key.weight)) : 0;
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
        double u = b.t == a.t ? 0 : Math.max(0, Math.min(1, (time - a.t) / (b.t - a.t)));
        if (!b.even) u = u * u * (3 - 2 * u);
        out.weight = a.weight + (b.weight - a.weight) * u;
        out.head = a.head + (b.head - a.head) * u;
        out.tremor = a.tremor + (b.tremor - a.tremor) * u;
        out.lift = a.lift + (b.lift - a.lift) * u;
        out.lean = a.lean + (b.lean - a.lean) * u;
        out.roll = a.roll + (b.roll - a.roll) * u;
        out.turn = a.turn + (b.turn - a.turn) * u;
        out.kick = a.kick + (b.kick - a.kick) * u;
        out.light = a.light + (b.light - a.light) * u;
        out.waist = a.waist + (b.waist - a.waist) * u;
        out.hidden = time >= b.t ? b.hidden : a.hidden;
        for (int n = 0; n < 3; n++) {
            out.move[n] = a.move[n] + (b.move[n] - a.move[n]) * u;
            out.rightLeg[n] = a.rightLeg[n] + (b.rightLeg[n] - a.rightLeg[n]) * u;
            out.leftLeg[n] = a.leftLeg[n] + (b.leftLeg[n] - a.leftLeg[n]) * u;
        }
        for (int n = 0; n < 4; n++) {
            out.right[n] = a.right[n] + (b.right[n] - a.right[n]) * u;
            out.left[n] = a.left[n] + (b.left[n] - a.left[n]) * u;
        }
        return true;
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
    private static void fromTorso(Key key, double x, double y, double z, double[] out) {
        double[] p = { x, y - HIP, z };
        if (bends(key)) rotateX(p, key.waist * key.weight);
        toLocal(p[0], p[1] + HIP + drop(key), p[2], out);
    }

    /** Leva junto o que está preso a um corpo que gira, flutua ou foi levado. */
    private static void carry(Key key, double[] out) {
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

    private static void rotateY(double[] p, double degrees) {
        double c = Math.cos(Math.toRadians(degrees)), s = Math.sin(Math.toRadians(degrees));
        double x = p[0] * c + p[2] * s, z = -p[0] * s + p[2] * c;
        p[0] = x;
        p[2] = z;
    }

    private static void rotateZ(double[] p, double degrees) {
        double c = Math.cos(Math.toRadians(degrees)), s = Math.sin(Math.toRadians(degrees));
        double x = p[0] * c - p[1] * s, y = p[0] * s + p[1] * c;
        p[0] = x;
        p[1] = y;
    }
}

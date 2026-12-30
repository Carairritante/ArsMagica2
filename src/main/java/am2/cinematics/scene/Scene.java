package am2.cinematics.scene;

import am2.cinematics.ritual.Minigame;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Linha do tempo de uma cinemática. Não depende do Minecraft: o servidor valida,
 * o cliente valida de novo e toca. Posições são locais à âncora
 * (x = direita, y = cima, z = frente).
 */
public final class Scene {
    public static final Charset UTF8 = Charset.forName("UTF-8");
    public static final int MAX_BYTES = 48000;
    public static final int MAX_DURATION = 20 * 180;
    public static final int MAX_ENTRIES = 256;
    public static final int MAX_TEXT = 128;
    /** De longe o bastante para caberem dois planetas no quadro. */
    public static final double MAX_CAMERA_DISTANCE = 1400.0;
    /** Um ator pode ser um planeta: maior e mais longe do que a câmera vai. */
    public static final double MAX_ACTOR_DISTANCE = 1500.0, MAX_ACTOR_SCALE = 400.0;
    public static final double MAX_LOOK_DISTANCE = 400.0;
    public static final int MAX_ACTORS = 48;
    public static final int MAX_POINTS = 64;
    public static final int MAX_PARTICLES_PER_TICK = 20;
    public static final int MAX_RUNES = 64;
    public static final int MAX_GATES = 8;
    /** Intervalo entre batidas do coração (orbe e veias). */
    public static final int HEARTBEAT_TICKS = 18;

    public enum Voice { NARRATOR, ORATHION, UNKNOWN }
    public enum Ease {
        LINEAR, IN, OUT, IN_OUT, IN_EXPO, OUT_EXPO, OUT_CUBIC, IN_OUT_QUINT, OUT_BACK, SPRING, BEZIER;

        /** A interpolação é função do tempo da cena, inclusive ao voltar ou saltar no editor. */
        double at(double u, double[] controls) {
            if (u <= 0) return 0;
            if (u >= 1) return 1;
            double v = 1 - u;
            switch (this) {
                case LINEAR: return u;
                case IN: return u * u;
                case OUT: return u * (2 - u);
                case IN_OUT: return u * u * (3 - 2 * u);
                case IN_EXPO: return (Math.pow(2, 10 * u) - 1) / 1023;
                case OUT_EXPO: return 1 - (Math.pow(2, 10 * v) - 1) / 1023;
                case OUT_CUBIC: return 1 - v * v * v;
                case IN_OUT_QUINT: return u < .5 ? 16 * Math.pow(u, 5) : 1 - 16 * Math.pow(v, 5);
                case OUT_BACK: return 1 + v * v * (1.70158 - 2.70158 * v);
                case SPRING: return 1 - v * v * Math.exp(-3 * u)
                        * (Math.cos(12 * u) + 5.0 / 12 * Math.sin(12 * u));
                case BEZIER:
                    // Inverter x(t) antes de avaliar y(t). x é monotônico pelos limites do parser.
                    double lo = 0, hi = 1;
                    for (int i = 0; i < 24; i++) {
                        double t = (lo + hi) * .5;
                        if (cubic(t, controls[0], controls[2]) < u) lo = t;
                        else hi = t;
                    }
                    return cubic((lo + hi) * .5, controls[1], controls[3]);
                default: throw new AssertionError(this);
            }
        }

        private static double cubic(double t, double a, double b) {
            double v = 1 - t;
            return 3 * v * t * (v * a + t * b) + t * t * t;
        }
    }
    public enum Type { FADE, TITLE, SHAKE, SOUND, PARTICLES, RUNES, LIGHTNING, IMPACT }
    public enum ActorType { BOOK, CIRCLE, GLOW, ORB, VEINS, EYES, CHALK, CANDLES, ITEM, ROOTS, RING, NIGHT, WORLDVEINS, PILLAR, WAVE, RAIN,
        /** Orathion: rasgo no espaço, mão gigante, corpo, planeta, raios de mana, escudo, GIFT (só de roteiros antigos, não desenha nada) e páginas. */
        TEAR, HAND, COLOSSUS, PLANET, STRANDS, WARD, GIFT, PAGES,
        /** O céu partido ao meio e as asas arcanas do jogador-âncora. */
        SKYRIFT, WINGS,
        /** O Corte do Mundo do amigo veterano: um plano que abre o espaço e parte o planeta; {@code meta} 1 sai da mão dele. */
        SLASH,
        /** O mundo do jogador, atrás dele: o que o Orathion quer destruir. */
        HOME,
        /** O disco do Orathion erguido pela magia do jogador; {@code reach} é até onde ela já chegou, em blocos. */
        ARENA;
        /** Efeitos presos ao corpo do jogador, sem posição própria. */
        public boolean onBody() {
            return this == VEINS || this == EYES || this == WINGS;
        }

        /** Tem um lugar no mundo ({@code pos} ou {@code attach}). */
        public boolean placed() {
            return !onBody() && this != NIGHT && this != ARENA;
        }

        /** Tão grande e longe que é desenhado junto com o céu, atrás de todos os blocos. */
        public boolean beyond() {
            return this == COLOSSUS || this == PLANET || this == STRANDS || this == SKYRIFT || this == SLASH || this == HOME;
        }
    }
    /** Valores extras dos atores do Orathion; no JSON, o nome em minúsculas. */
    public enum Channel {
        /** colossus: braço que agarra, braços que puxam, manto apagando, exaustão, morte, planetas em volta. */
        REACH, PULL, DRAIN, SLUMP, DEATH, PLANETS,
        /** colossus: para onde a cabeça olha, em graus. */
        GAZEX, GAZEY,
        /**
         * colossus com {@code grip}: as mãos da frente cercam uma cópia do planeta. Para onde ela fica, em graus,
         * a partir do peito; dos lados para cima dela; quanto já foi puxada; e o aperto (-1 aberto, 1 cravado).
         */
        AIMX, AIMY, OVER, HAUL, SQUEEZE,
        /** colossus: braços da frente e de trás dados em sacrifício (1 = já não existem), e o elmo que se quebra. */
        OFFER, OFFERBACK, BARE,
        /** planet: o ar em chamas embaixo dele enquanto cai; slash: o brilho da linha no planeta (0 a 1). */
        HEAT,
        /** planet e ward: rachaduras. */
        CRACK,
        /** planet: quanto do mundo vivo já virou blocos, começando pelo lado de baixo (0 a 1). */
        BLOCKS,
        /** slash: quanto os pedaços dos dois lados deste corte já se afastaram, em blocos (0 = inteiro). */
        SPLIT,
        /** planet: até onde a crosta estilhaçada já voou, em blocos (0 = nada explodiu). */
        BURST,
        /** ward: a coluna de mana que sai das mãos de quem segura; slash: a mana juntada na mão, antes do golpe (0 a 1). */
        BEAM,
        /** hand: 0 aberta, 1 fechada (no colossus, as mãos no planeta); e giro em volta do antebraço, em graus. */
        GRIP, ROLL,
        /** hand: quanto a manga continua para trás do ombro, em blocos na escala 1. */
        ARM,
        /** hand: quanto os dedos se fecham em volta do corpo do jogador até encostar nele (0 a 1). */
        HOLD,
        /** wings: planando, recolhidas junto do corpo e quebradas (0 a 1). */
        GLIDE, FOLD, BROKEN,
        /** Céu da arena: 0 calmo, 1 em fúria. */
        MOOD;

        final String key = name().toLowerCase(java.util.Locale.ROOT);
    }
    /** Onde um ponto de ator se prende; {@code pos} passa a ser o deslocamento. */
    public enum Attach { NONE, RIGHT_HAND, LEFT_HAND, HEART }

    public static final class Key {
        public int t;
        public final double[] pos = new double[3];
        public final double[] look = new double[3];
        public double fov = 70, roll = 0;
        public boolean cut;
        public Ease ease = Ease.LINEAR;
        double[] controls;
    }

    public static final class Event {
        public Type type;
        public int t, duration;
        /** fade: alfa inicial/final. */
        public double from, to;
        public int color;
        public String text = "", subtitle = "", sound = "";
        public double y = 0.72, strength = 1, pitch = 1;
        /** sound: a altura escolhida na mixagem da cena, de 0 a 1; negativo quando o roteiro não diz. */
        public double volume = -1;
        public boolean glitch;
        /** title: letras de ouro no céu (as frases do Orathion) ou a letra estranha de quem fala no fim. */
        public Voice voice = Voice.NARRATOR;
        /** particles: nome vanilla, origem local, variações e quantidade por tick. */
        public String particle = "";
        public final double[] pos = new double[3], spread = new double[3];
        public final double[] velocity = new double[3], velocitySpread = new double[3];
        public int count;
        /** runes: saem de {@code pos} (com {@code spread}) e voam em arco até {@code target} ("to" no JSON). */
        public final double[] target = new double[3];
        public int travel;
        public double arc, scale;
        /** impact: por quantos ticks o golpe quase congela a cena; {@code pos} é o centro das linhas. */
        public double stop;
    }

    /** Pausa para um minigame, usada só quando a cena é um ritual de verdade. */
    public static final class Gate {
        public final int t;
        public final Minigame.Type game;

        private Gate(int t, Minigame.Type game) {
            this.t = t;
            this.game = game;
        }
    }

    /** Estado de um ator em um instante. */
    public static final class ActorKey {
        public int t;
        public final double[] pos = new double[3];
        /** scale é o tamanho (no círculo e no brilho, o raio em blocos). */
        public double scale = 1, alpha = 1;
        /** open: abertura do livro ou fração desenhada do círculo. */
        public double open = 1;
        /** Livro: para onde as páginas olham (0 = de volta para a âncora) e inclinação para cima. */
        public double yaw = 0, tilt = 65;
        public Attach attach = Attach.NONE;
        /** worldveins: posição do pulso que volta (0 = nas pontas, 1 = no centro; -1 = sem pulso). */
        public double pulse = -1;
        Ease ease = Ease.IN_OUT;
        double[] controls;
        final double[] extra = new double[Channel.values().length];

        public double get(Channel channel) {
            return extra[channel.ordinal()];
        }
    }

    /** Objeto 3D que existe só durante a cena e só para quem assiste. */
    public static final class Actor {
        public final ActorType type;
        public final int color;
        /** Graus por tick, para o círculo. */
        public final double spin;
        public final List<ActorKey> keys;
        /** chalk e candles: posições [x, z] no chão, relativas ao ator. */
        public final List<double[]> points;
        /** item: nome de registro ("mod:nome") e metadado. */
        public final String item;
        public final int meta;
        /** worldveins: cor do pulso que volta. */
        public final int pulseColor;
        private final List<Pose.Key> pose;
        private final double[] stand;

        private Actor(ActorType type, int color, double spin, List<ActorKey> keys, List<Pose.Key> pose, double[] stand,
                List<double[]> points, String item, int meta, int pulseColor) {
            this.pulseColor = pulseColor;
            this.pose = pose;
            this.stand = stand;
            this.points = Collections.unmodifiableList(points);
            this.item = item;
            this.meta = meta;
            this.type = type;
            this.color = color;
            this.spin = spin;
            this.keys = Collections.unmodifiableList(keys);
        }

        /** @return falso se o ator não está em cena (antes do primeiro ou depois do último ponto). */
        public boolean sample(double time, ActorKey out) {
            if (time < keys.get(0).t || time > keys.get(keys.size() - 1).t) return false;
            int i = 0;
            while (i + 2 < keys.size() && keys.get(i + 1).t <= time) i++;
            ActorKey a = keys.get(i), b = keys.get(Math.min(i + 1, keys.size() - 1));
            double u = b.t == a.t ? 0 : b.ease.at((time - a.t) / (b.t - a.t), b.controls);
            // Pontos presos à mão são resolvidos agora, então o ator acompanha o gesto.
            double[] from = resolve(a, time), to = resolve(b, time);
            for (int axis = 0; axis < 3; axis++) out.pos[axis] = mix(from[axis], to[axis], u);
            // Permitir ultrapassagem em posição e ângulos, nunca em opacidade e estados.
            double bounded = Math.max(0, Math.min(1, u));
            out.scale = mix(a.scale, b.scale, bounded);
            out.alpha = mix(a.alpha, b.alpha, bounded);
            out.open = mix(a.open, b.open, bounded);
            out.yaw = mix(a.yaw, b.yaw, u);
            out.tilt = mix(a.tilt, b.tilt, u);
            // Ligar ou desligar o pulso é instantâneo; só o percurso é interpolado.
            out.pulse = a.pulse < 0 || b.pulse < 0 ? a.pulse : mix(a.pulse, b.pulse, bounded);
            for (int c = 0; c < out.extra.length; c++) out.extra[c] = mix(a.extra[c], b.extra[c], bounded);
            return true;
        }

        private double[] resolve(ActorKey key, double time) {
            if (key.attach == Attach.NONE) return key.pos;
            Pose.Key now = new Pose.Key();
            double[] point = new double[3];
            Pose.Key body = Pose.sample(pose, time, now) ? now : null;
            if (key.attach == Attach.HEART) Pose.heart(body, point);
            else Pose.hand(body, key.attach == Attach.RIGHT_HAND, point);
            for (int axis = 0; axis < 3; axis++) point[axis] += key.pos[axis] + (stand == null ? 0 : stand[axis]);
            return point;
        }

        private static double mix(double a, double b, double u) {
            return a + (b - a) * u;
        }
    }

    /** Resultado de uma amostragem; reutilizável entre frames. */
    public static final class Sample {
        public final double[] pos = new double[3];
        public final double[] look = new double[3];
        public double fov, roll;
    }

    public final int duration;
    public final double letterbox;
    public final boolean collide;
    /** A chegada do Orathion pode enquadrar os convidados junto com o mago. */
    public final boolean groupArrival;
    /** O servidor vira a cena (e o jogador-âncora) para o lado com mais espaço. */
    public final boolean align;
    public final List<Key> keys;
    public final List<Event> events;
    public final List<Actor> actors;
    /** Pose do jogador-âncora (vazia = animação normal do jogo). */
    public final List<Pose.Key> pose;
    /** Pose do amigo veterano, na primeira marca (vazia = a da magia dele). */
    public final List<Pose.Key> second;
    /** Esconde armadura e item na mão do jogador-âncora, só no visual. */
    public final boolean hideGear;
    /**
     * Se não for nulo, o jogador-âncora é colocado neste ponto local (o servidor o
     * leva até lá) e a cena se alinha aos blocos.
     */
    public final double[] stand;
    /** Bloco (nome de registro) que o comando procura por perto para ancorar a cena, ou vazio. */
    public final String altar;
    /** Tick em que a cena para enquanto o jogador-âncora sustenta o Mana Shield, ou -1. */
    public final int sustain;
    /** Pausas declaradas pela cena; o ritual usa {@link #ritualGates()}. */
    public final List<Gate> gates;
    /** Luz e cor da tela ao longo da cena (vazia = a imagem do jogo, sem tratamento). */
    public final List<ScreenLook.Key> look;
    /** A trilha: qual música vale a partir de cada tick. */
    public final List<Cue> score;

    public static final class Cue {
        public int t;
        public String name;
        public double volume;
        /** Volta ao começo quando acaba: para as pausas que duram o quanto o jogador aguentar. */
        public boolean loop;
    }

    /** A música deste instante, ou nulo no silêncio. */
    public Cue cue(int time) {
        Cue now = null;
        for (Cue c : score) if (c.t <= time) now = c;
        return now == null || now.name.isEmpty() ? null : now;
    }

    private Scene(int duration, double letterbox, boolean collide, boolean align, List<Key> keys,
            List<Event> events, List<Actor> actors, List<Pose.Key> pose, boolean hideGear, double[] stand,
            String altar, List<Gate> gates, int sustain, List<Pose.Key> second, boolean groupArrival,
            List<ScreenLook.Key> look, List<Cue> score) {
        this.score = Collections.unmodifiableList(score);
        this.look = Collections.unmodifiableList(look);
        this.groupArrival = groupArrival && stand != null && !pose.isEmpty();
        this.second = Collections.unmodifiableList(second);
        this.sustain = sustain;
        this.gates = Collections.unmodifiableList(gates);
        this.altar = altar;
        this.stand = stand;
        this.pose = Collections.unmodifiableList(pose);
        this.hideGear = hideGear;
        this.duration = duration;
        this.letterbox = letterbox;
        this.collide = collide;
        this.align = align;
        this.keys = Collections.unmodifiableList(keys);
        this.events = Collections.unmodifiableList(events);
        this.actors = Collections.unmodifiableList(actors);
    }

    /** Pulso duplo, como um coração: 0 em repouso, perto de 1 no pico. */
    public static double heartbeat(double ticks) {
        double phase = ((ticks % HEARTBEAT_TICKS) + HEARTBEAT_TICKS) % HEARTBEAT_TICKS;
        double first = Math.min(phase, HEARTBEAT_TICKS - phase), second = phase - 5;
        return Math.min(1, Math.exp(-first * first / 3) + 0.7 * Math.exp(-second * second / 3));
    }

    /**
     * Posição local de uma runa. A trajetória depende só do índice e do tempo,
     * então é a mesma em qualquer FPS e para todos.
     *
     * @return quanto do caminho ela já fez (0 a 1), ou -1 se não está no ar
     */
    public static double rune(Event e, int index, double time, double[] out) {
        double stagger = e.count < 2 ? 0 : (double) (e.duration - e.travel) / (e.count - 1);
        double u = (time - e.t - index * stagger) / e.travel;
        if (u < 0 || u > 1) return -1;
        Random random = new Random(index * 7919L + e.color);
        // Acelera ao chegar, como se fosse puxada para dentro.
        double s = u * u * (1.6 - 0.6 * u);
        double angle = random.nextDouble() * Math.PI * 2, bend = e.arc * (0.4 + 0.6 * random.nextDouble());
        double[] lift = { Math.cos(angle) * bend, (0.25 + 0.75 * Math.abs(Math.sin(angle))) * bend, Math.sin(angle) * bend * 0.5 };
        for (int axis = 0; axis < 3; axis++) {
            double start = e.pos[axis] + (random.nextDouble() * 2 - 1) * e.spread[axis];
            double control = (start + e.target[axis]) / 2 + lift[axis];
            out[axis] = (1 - s) * (1 - s) * start + 2 * (1 - s) * s * control + s * s * e.target[axis];
        }
        return u;
    }

    public boolean splitsSky() {
        for (Actor actor : actors) {
            if (actor.type == ActorType.SKYRIFT) return true;
        }
        return false;
    }

    /** A câmera sobe tanto que nuvens e neblina atrapalhariam a visão. */
    public boolean looksFromAbove() {
        for (Key k : keys) {
            if (k.pos[1] > 40) return true;
        }
        return false;
    }

    /** A cena mexe no corpo do jogador-âncora (pose, equipamento ou efeitos nele)? */
    public boolean actsOnBody() {
        if (hideGear || !pose.isEmpty()) return true;
        for (Actor actor : actors) {
            if (actor.type.onBody()) return true;
        }
        return false;
    }

    /** Converte um deslocamento local (direita, cima, frente) em deslocamento no mundo. */
    public static void rotate(double[] local, double yawDegrees, double[] out) {
        double sin = Math.sin(Math.toRadians(yawDegrees)), cos = Math.cos(Math.toRadians(yawDegrees));
        double right = local[0], up = local[1], forward = local[2];
        out[0] = -cos * right - sin * forward;
        out[1] = up;
        out[2] = -sin * right + cos * forward;
    }

    public static Scene parse(String json) {
        if (json == null || json.getBytes(UTF8).length > MAX_BYTES) {
            throw new IllegalArgumentException("cena ausente ou maior que " + MAX_BYTES + " bytes");
        }
        try {
            return parseObject(new JsonParser().parse(json).getAsJsonObject());
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("JSON inválido: " + e.getMessage());
        }
    }

    private static Scene parseObject(JsonObject root) {
        int duration = (int) number(root, "duration", -1, 1, MAX_DURATION);
        double letterbox = number(root, "letterbox", 0.12, 0, 0.3);
        boolean collide = bool(root, "collide", true);

        JsonArray cameraArray = array(root, "camera");
        if (cameraArray.size() == 0) throw new IllegalArgumentException("camera precisa de ao menos um ponto");
        List<Key> keys = new ArrayList<Key>();
        int previous = -1;
        for (JsonElement element : cameraArray) {
            JsonObject o = element.getAsJsonObject();
            Key k = new Key();
            k.t = (int) number(o, "t", -1, 0, duration);
            if (k.t <= previous) throw new IllegalArgumentException("camera.t deve ser crescente (t=" + k.t + ")");
            if (keys.isEmpty() && k.t != 0) throw new IllegalArgumentException("o primeiro ponto da camera deve ter t=0");
            previous = k.t;
            vector(o, "pos", k.pos, MAX_CAMERA_DISTANCE);
            vector(o, "look", k.look, MAX_LOOK_DISTANCE);
            k.fov = number(o, "fov", 70, 10, 150);
            k.roll = number(o, "roll", 0, -180, 180);
            k.cut = bool(o, "cut", false);
            k.ease = ease(string(o, "ease", "linear"));
            k.controls = controls(o, k.ease);
            keys.add(k);
        }

        List<Event> events = new ArrayList<Event>();
        if (root.has("events")) {
            for (JsonElement element : array(root, "events")) {
                events.add(parseEvent(element.getAsJsonObject(), duration));
            }
        }
        // Older installs keep a local copy of the arrival. Retire the stock line in memory only.
        if (duration == 491) removeLegacyGreeting(events);
        List<Pose.Key> pose = parsePoses(root, "pose", duration);

        double[] stand = null;
        if (root.has("stand")) {
            stand = new double[3];
            vector(root, "stand", stand, 64);
        }

        List<Actor> actors = new ArrayList<Actor>();
        if (root.has("actors")) {
            JsonArray actorArray = array(root, "actors");
            if (actorArray.size() > MAX_ACTORS) throw new IllegalArgumentException("mais de " + MAX_ACTORS + " atores");
            for (JsonElement element : actorArray) {
                actors.add(parseActor(element.getAsJsonObject(), duration, pose, stand));
            }
        }
        return new Scene(duration, letterbox, collide, bool(root, "align", false), keys, events, actors, pose,
                bool(root, "hideGear", false), stand, altarName(root), parseGates(root, duration),
                root.has("sustain") ? (int) number(root, "sustain", -1, 1, duration - 1) : -1,
                parsePoses(root, "second", duration), bool(root, "groupArrival", false),
                parseLook(root, duration), parseScore(root, duration));
    }

    private static List<Cue> parseScore(JsonObject root, int duration) {
        List<Cue> cues = new ArrayList<Cue>();
        if (!root.has("score")) return cues;
        int last = -1;
        for (JsonElement element : array(root, "score")) {
            JsonObject o = element.getAsJsonObject();
            Cue c = new Cue();
            c.t = (int) number(o, "t", -1, 0, duration);
            if (c.t <= last) throw new IllegalArgumentException("score.t deve ser crescente (t=" + c.t + ")");
            last = c.t;
            c.name = string(o, "name", "");
            c.volume = number(o, "volume", 1, 0, 1);
            c.loop = bool(o, "loop", false);
            cues.add(c);
        }
        return cues;
    }

    private static List<ScreenLook.Key> parseLook(JsonObject root, int duration) {
        List<ScreenLook.Key> keys = new ArrayList<ScreenLook.Key>();
        if (!root.has("look")) return keys;
        ScreenLook.Key last = new ScreenLook.Key();
        last.t = -1;
        for (JsonElement element : array(root, "look")) {
            JsonObject o = element.getAsJsonObject();
            ScreenLook.Key k = new ScreenLook.Key();
            k.copy(last);
            k.t = (int) number(o, "t", -1, 0, duration);
            if (k.t <= last.t) throw new IllegalArgumentException("look.t deve ser crescente (t=" + k.t + ")");
            k.bloom = number(o, "bloom", last.bloom, 0, 2);
            k.shafts = number(o, "shafts", last.shafts, 0, 2);
            k.vignette = number(o, "vignette", last.vignette, 0, 1);
            k.grade = number(o, "grade", last.grade, 0, 1);
            if (o.has("shadow")) ScreenLook.rgb(colorField(o, "shadow", "000000"), k.shadow);
            if (o.has("light")) ScreenLook.rgb(colorField(o, "light", "ffffff"), k.light);
            if (o.has("sun")) vector(o, "sun", k.sun, MAX_LOOK_DISTANCE);
            k.cast = number(o, "cast", last.cast, 0, 1);
            k.blur = number(o, "blur", last.blur, 0, 3);
            k.motion = number(o, "motion", last.motion, 0, 1);
            k.lens = number(o, "lens", last.lens, 0, 1);
            k.hand = number(o, "hand", last.hand, 0, 4);
            k.air = number(o, "air", last.air, 0, 3);
            k.ember = number(o, "ember", last.ember, 0, 1);
            if (o.has("mote")) ScreenLook.rgb(colorField(o, "mote", "ffffff"), k.mote);
            if (o.has("wind")) vector(o, "wind", k.wind, 1);
            if (o.has("key")) ScreenLook.rgb(colorField(o, "key", "ffffff"), k.key);
            if (o.has("rim")) ScreenLook.rgb(colorField(o, "rim", "ffffff"), k.rim);
            // "focus": [] devolve o foco a quem atua.
            if (o.has("focus")) {
                k.focused = array(o, "focus").size() > 0;
                if (k.focused) vector(o, "focus", k.focus, MAX_LOOK_DISTANCE);
            }
            k.cut = bool(o, "cut", false);
            keys.add(k);
            last = k;
        }
        return keys;
    }

    private static void removeLegacyGreeting(List<Event> events) {
        boolean found = false;
        for (int i = events.size() - 1; i >= 0; i--) {
            Event e = events.get(i);
            if (e.type != Type.TITLE || e.voice != Voice.ORATHION || e.t != 389 || !e.subtitle.isEmpty()) continue;
            if ("Enfim, maduro.".equals(e.text) || "At last… ripe.".equals(e.text)) {
                events.remove(i);
                found = true;
            }
        }
        if (!found) return;
        for (int i = events.size() - 1; i >= 0; i--) {
            Event e = events.get(i);
            if (e.type == Type.SOUND && e.t == 387 && "arsmagica2:orathion.phrase".equals(e.sound))
                events.remove(i);
        }
    }

    private static List<Pose.Key> parsePoses(JsonObject root, String name, int duration) {
        List<Pose.Key> pose = new ArrayList<Pose.Key>();
        if (!root.has(name)) return pose;
        for (JsonElement element : array(root, name)) {
            pose.add(parsePose(element.getAsJsonObject(), duration, pose.isEmpty() ? null : pose.get(pose.size() - 1)));
        }
        return pose;
    }

    private static List<Gate> parseGates(JsonObject root, int duration) {
        List<Gate> gates = new ArrayList<Gate>();
        if (!root.has("gates")) return gates;
        JsonArray array = array(root, "gates");
        if (array.size() > MAX_GATES) throw new IllegalArgumentException("mais de " + MAX_GATES + " pausas");
        int previous = 0;
        for (JsonElement element : array) {
            JsonObject o = element.getAsJsonObject();
            int t = (int) number(o, "t", -1, 1, duration - 1);
            if (t <= previous) throw new IllegalArgumentException("gates.t deve ser crescente (t=" + t + ")");
            previous = t;
            String name = string(o, "game", "");
            Minigame.Type game = null;
            for (Minigame.Type type : Minigame.Type.values()) {
                if (type.name().equalsIgnoreCase(name)) game = type;
            }
            if (game == null) throw new IllegalArgumentException("minigame desconhecido: " + name);
            gates.add(new Gate(t, game));
        }
        return gates;
    }

    /**
     * As pausas do ritual. Os minigames estão desligados: o ritual não para em
     * nenhum momento, mesmo que a cena (ou uma cena editada) declare pausas.
     * Cliente e servidor consultam este método.
     */
    public List<Gate> ritualGates() {
        return Collections.<Gate>emptyList();
    }

    private static String altarName(JsonObject root) {
        String name = string(root, "altar", "");
        if (!name.isEmpty() && !name.matches("[A-Za-z0-9_.|-]{1,64}:[A-Za-z0-9_./|-]{1,64}")) {
            throw new IllegalArgumentException("altar precisa ser \"mod:bloco\": " + name);
        }
        return name;
    }

    private static Pose.Key parsePose(JsonObject o, int duration, Pose.Key previous) {
        Pose.Key key = new Pose.Key();
        if (previous != null) key.copy(previous);
        key.t = (int) number(o, "t", -1, 0, duration);
        if (previous != null && key.t <= previous.t) {
            throw new IllegalArgumentException("pose.t deve ser crescente (t=" + key.t + ")");
        }
        key.weight = number(o, "w", key.weight, 0, 1);
        key.head = number(o, "head", key.head, -80, 80);
        key.tremor = number(o, "tremor", key.tremor, 0, 10);
        key.lift = number(o, "lift", key.lift, 0, 8);
        if (o.has("move")) vector(o, "move", key.move, 128);
        key.lean = number(o, "lean", key.lean, -360, 360);
        key.roll = number(o, "roll", key.roll, -360, 360);
        key.turn = number(o, "turn", key.turn, -1080, 1080);
        key.kick = number(o, "kick", key.kick, 0, 1);
        key.light = number(o, "light", key.light, 0, 1);
        key.hidden = bool(o, "hidden", key.hidden);
        key.ease = bodyEase(o);
        key.even = key.ease == Ease.LINEAR;
        key.controls = controls(o, key.ease);
        key.delay = number(o, "delay", 0, 0, .75);
        key.inertia = number(o, "inertia", 0, 0, 1);
        key.rootDrop = number(o, "rootDrop", key.rootDrop, 0, 10);
        key.hipYaw = number(o, "hipYaw", key.hipYaw, -90, 90);
        key.chestYaw = number(o, "chestYaw", key.chestYaw, -90, 90);
        key.chestRoll = number(o, "chestRoll", key.chestRoll, -60, 60);
        key.headYaw = number(o, "headYaw", key.headYaw, -85, 85);
        foot(o, "rightFoot", key.rightFoot);
        foot(o, "leftFoot", key.leftFoot);
        arm(o, "right", key.right);
        arm(o, "left", key.left);
        key.waist = number(o, "waist", key.waist, -90, 120);
        leg(o, "rightLeg", key.rightLeg);
        leg(o, "leftLeg", key.leftLeg);
        return key;
    }

    private static void foot(JsonObject o, String name, Pose.Foot foot) {
        if (!o.has(name)) return;
        foot.plant = o.get(name).isJsonNull() ? 0 : 1;
        if (foot.plant > 0) vector(o, name, foot.target, 128);
    }

    private static void arm(JsonObject o, String name, double[] out) {
        angles(o, name, out, "[x, y, z, cotovelo]");
    }

    private static void leg(JsonObject o, String name, double[] out) {
        angles(o, name, out, "[x, abertura, joelho]");
    }

    private static void angles(JsonObject o, String name, double[] out, String expected) {
        if (!o.has(name)) return;
        JsonArray a = array(o, name);
        if (a.size() != out.length) throw new IllegalArgumentException(name + " precisa de " + expected);
        for (int i = 0; i < out.length; i++) {
            double v = a.get(i).getAsDouble();
            if (!(v >= -180 && v <= 180)) throw new IllegalArgumentException(name + ": ângulo fora de -180 a 180");
            out[i] = v;
        }
    }

    private static Actor parseActor(JsonObject o, int duration, List<Pose.Key> pose, double[] stand) {
        String name = string(o, "type", "");
        ActorType type;
        if ("book".equals(name)) type = ActorType.BOOK;
        else if ("circle".equals(name)) type = ActorType.CIRCLE;
        else if ("glow".equals(name)) type = ActorType.GLOW;
        else if ("orb".equals(name)) type = ActorType.ORB;
        else if ("veins".equals(name)) type = ActorType.VEINS;
        else if ("eyes".equals(name)) type = ActorType.EYES;
        else if ("chalk".equals(name)) type = ActorType.CHALK;
        else if ("candles".equals(name)) type = ActorType.CANDLES;
        else if ("item".equals(name)) type = ActorType.ITEM;
        else if ("rain".equals(name)) type = ActorType.RAIN;
        else if ("roots".equals(name)) type = ActorType.ROOTS;
        else if ("ring".equals(name)) type = ActorType.RING;
        else if ("night".equals(name)) type = ActorType.NIGHT;
        else if ("worldveins".equals(name)) type = ActorType.WORLDVEINS;
        else if ("pillar".equals(name)) type = ActorType.PILLAR;
        else if ("wave".equals(name)) type = ActorType.WAVE;
        else if ("tear".equals(name)) type = ActorType.TEAR;
        else if ("hand".equals(name)) type = ActorType.HAND;
        else if ("colossus".equals(name)) type = ActorType.COLOSSUS;
        else if ("planet".equals(name)) type = ActorType.PLANET;
        else if ("strands".equals(name)) type = ActorType.STRANDS;
        else if ("ward".equals(name)) type = ActorType.WARD;
        else if ("gift".equals(name)) type = ActorType.GIFT;
        else if ("pages".equals(name)) type = ActorType.PAGES;
        else if ("skyrift".equals(name)) type = ActorType.SKYRIFT;
        else if ("wings".equals(name)) type = ActorType.WINGS;
        else if ("slash".equals(name)) type = ActorType.SLASH;
        else if ("home".equals(name)) type = ActorType.HOME;
        else if ("arena".equals(name)) type = ActorType.ARENA;
        else throw new IllegalArgumentException("tipo de ator desconhecido: " + name);

        JsonArray array = array(o, "keys");
        if (array.size() == 0) throw new IllegalArgumentException("ator sem pontos");
        List<ActorKey> keys = new ArrayList<ActorKey>();
        ActorKey previous = null;
        for (JsonElement element : array) {
            JsonObject k = element.getAsJsonObject();
            ActorKey key = new ActorKey();
            key.t = (int) number(k, "t", -1, 0, duration);
            if (previous != null && key.t <= previous.t) {
                throw new IllegalArgumentException("os pontos do ator devem ter t crescente (t=" + key.t + ")");
            }
            // Campos omitidos repetem o ponto anterior.
            ActorKey base = previous == null ? new ActorKey() : previous;
            if (k.has("pos")) {
                vector(k, "pos", key.pos, MAX_ACTOR_DISTANCE);
                key.attach = attach(string(k, "attach", ""));
            } else if (k.has("attach")) {
                key.attach = attach(string(k, "attach", ""));
            } else if (previous != null) {
                System.arraycopy(base.pos, 0, key.pos, 0, 3);
                key.attach = base.attach;
            } else if (type.placed()) {
                throw new IllegalArgumentException("o primeiro ponto do ator precisa de pos ou attach");
            }
            key.ease = bodyEase(k);
            key.controls = controls(k, key.ease);
            key.scale = number(k, "scale", base.scale, 0, MAX_ACTOR_SCALE);
            key.alpha = number(k, "alpha", base.alpha, 0, 1);
            key.open = number(k, "open", base.open, 0, 1);
            key.yaw = number(k, "yaw", base.yaw, -3600, 3600);
            key.tilt = number(k, "tilt", base.tilt, -180, 180);
            key.pulse = number(k, "pulse", base.pulse, -1, 1);
            for (Channel c : Channel.values()) {
                key.extra[c.ordinal()] = number(k, c.key, base.extra[c.ordinal()], -360, 360);
            }
            keys.add(key);
            previous = key;
        }
        List<double[]> points = new ArrayList<double[]>();
        if (type == ActorType.CHALK || type == ActorType.CANDLES) {
            JsonArray list = array(o, "points");
            if (list.size() == 0 || list.size() > MAX_POINTS) {
                throw new IllegalArgumentException("points precisa de 1 a " + MAX_POINTS + " posições");
            }
            for (JsonElement element : list) {
                JsonArray p = element.getAsJsonArray();
                double x = p.get(0).getAsDouble(), z = p.get(1).getAsDouble();
                if (p.size() != 2 || !(x * x + z * z <= 32 * 32)) throw new IllegalArgumentException("ponto [x, z] inválido");
                points.add(new double[] { x, z });
            }
        }
        String item = string(o, "item", "");
        if (type == ActorType.ITEM && !item.matches("[A-Za-z0-9_.|-]{1,64}:[A-Za-z0-9_./|-]{1,64}")) {
            throw new IllegalArgumentException("item precisa ser \"mod:nome\": " + item);
        }
        return new Actor(type, color(o, "ffffff"), number(o, "spin", 0, -30, 30), keys, pose, stand, points, item,
                (int) number(o, "meta", 0, 0, 32767), colorField(o, "pulseColor", "ffffff"));
    }

    private static Attach attach(String name) {
        if (name.isEmpty()) return Attach.NONE;
        if ("right_hand".equals(name)) return Attach.RIGHT_HAND;
        if ("left_hand".equals(name)) return Attach.LEFT_HAND;
        if ("heart".equals(name)) return Attach.HEART;
        throw new IllegalArgumentException("attach desconhecido: " + name);
    }

    private static int color(JsonObject o, String fallback) {
        return colorField(o, "color", fallback);
    }

    private static int colorField(JsonObject o, String name, String fallback) {
        String color = string(o, name, fallback);
        if (!color.matches("[0-9a-fA-F]{6}")) throw new IllegalArgumentException("cor deve ser RRGGBB: " + color);
        return Integer.parseInt(color, 16);
    }

    private static Event parseEvent(JsonObject o, int duration) {
        Event e = new Event();
        String type = string(o, "type", "");
        e.t = (int) number(o, "t", -1, 0, duration);
        if ("fade".equals(type)) {
            e.type = Type.FADE;
            e.duration = (int) number(o, "duration", -1, 1, duration);
            e.from = number(o, "from", -1, 0, 1);
            e.to = number(o, "to", -1, 0, 1);
            e.color = color(o, "000000");
        } else if ("title".equals(type)) {
            e.type = Type.TITLE;
            e.duration = (int) number(o, "duration", -1, 1, duration);
            e.text = string(o, "text", "");
            e.subtitle = string(o, "subtitle", "");
            e.y = number(o, "y", 0.72, 0, 1);
            e.glitch = bool(o, "glitch", false);
            String voice = string(o, "voice", "");
            if ("orathion".equals(voice)) e.voice = Voice.ORATHION;
            else if ("unknown".equals(voice)) e.voice = Voice.UNKNOWN;
            else if (!voice.isEmpty()) throw new IllegalArgumentException("voz desconhecida: " + voice);
        } else if ("shake".equals(type)) {
            e.type = Type.SHAKE;
            e.duration = (int) number(o, "duration", -1, 1, duration);
            e.strength = number(o, "strength", 1, 0, 10);
        } else if ("impact".equals(type)) {
            e.type = Type.IMPACT;
            e.duration = (int) number(o, "duration", 12, 1, duration);
            e.strength = number(o, "strength", 1, 0, 1);
            e.stop = number(o, "stop", 0, 0, 6);
            e.color = color(o, "ffffff");
            vector(o, "pos", e.pos, MAX_LOOK_DISTANCE);
        } else if ("particles".equals(type)) {
            e.type = Type.PARTICLES;
            e.duration = (int) number(o, "duration", -1, 1, duration);
            e.particle = string(o, "name", "");
            if (!e.particle.matches("[A-Za-z0-9_]{1,32}")) throw new IllegalArgumentException("partícula inválida: " + e.particle);
            e.count = (int) number(o, "count", 1, 1, MAX_PARTICLES_PER_TICK);
            vector(o, "pos", e.pos, MAX_LOOK_DISTANCE);
            optionalVector(o, "spread", e.spread);
            optionalVector(o, "velocity", e.velocity);
            optionalVector(o, "velocitySpread", e.velocitySpread);
        } else if ("lightning".equals(type)) {
            e.type = Type.LIGHTNING;
            // Só a coluna importa: o raio cai na superfície.
            vector(o, "pos", e.pos, MAX_LOOK_DISTANCE);
        } else if ("runes".equals(type)) {
            e.type = Type.RUNES;
            e.duration = (int) number(o, "duration", -1, 1, duration);
            e.travel = (int) number(o, "travel", -1, 1, e.duration);
            e.count = (int) number(o, "count", 1, 1, MAX_RUNES);
            e.arc = number(o, "arc", 1, 0, 8);
            e.scale = number(o, "scale", 0.25, 0.01, 2);
            e.color = color(o, "ffffff");
            vector(o, "pos", e.pos, MAX_LOOK_DISTANCE);
            vector(o, "to", e.target, MAX_CAMERA_DISTANCE);
            optionalVector(o, "spread", e.spread);
        } else if ("sound".equals(type)) {
            e.type = Type.SOUND;
            e.sound = string(o, "name", "");
            if (!e.sound.matches("[a-z0-9_.:/-]{1,128}")) throw new IllegalArgumentException("nome de som inválido: " + e.sound);
            e.pitch = number(o, "pitch", 1, 0.5, 2);
            if (o.has("volume")) e.volume = number(o, "volume", 1, 0.05, 1);
        } else {
            throw new IllegalArgumentException("tipo de evento desconhecido: " + type);
        }
        return e;
    }

    /** Primeiro tick do plano (trecho entre cortes) que está no ar em {@code time}. */
    public int shotStart(double time) {
        int start = 0;
        for (Key k : keys) {
            if (k.cut && k.t <= time) start = k.t;
        }
        return start;
    }

    /** Último tick do plano que está no ar em {@code time}. */
    public int shotEnd(double time) {
        for (Key k : keys) {
            if (k.cut && k.t > time) return k.t - 1;
        }
        return duration;
    }

    /** Amostra a câmera no instante {@code time} (em ticks, fracionário). */
    public void sample(double time, Sample out) {
        int i = 0;
        while (i + 1 < keys.size() && keys.get(i + 1).t <= time) i++;
        Key a = keys.get(i);
        Key b = i + 1 < keys.size() ? keys.get(i + 1) : null;
        // Antes de um corte, o plano anterior fica parado no último ponto.
        if (b == null || b.cut || time <= a.t) {
            copy(a, out);
            return;
        }
        double h = b.t - a.t;
        double u = b.ease.at((time - a.t) / h, b.controls);
        for (int axis = 0; axis < 3; axis++) {
            out.pos[axis] = hermite(i, axis, false, u, h);
            out.look[axis] = hermite(i, axis, true, u, h);
        }
        out.fov = Math.max(10, Math.min(150, a.fov + (b.fov - a.fov) * u));
        out.roll = a.roll + (b.roll - a.roll) * u;
    }

    private static void copy(Key k, Sample out) {
        System.arraycopy(k.pos, 0, out.pos, 0, 3);
        System.arraycopy(k.look, 0, out.look, 0, 3);
        out.fov = k.fov;
        out.roll = k.roll;
    }

    private double hermite(int i, int axis, boolean look, double u, double h) {
        double p0 = value(i, axis, look), p1 = value(i + 1, axis, look);
        double m0 = tangent(i, axis, look, (p1 - p0) / h);
        double m1 = tangent(i + 1, axis, look, (p1 - p0) / h);
        double u2 = u * u, u3 = u2 * u;
        return (2 * u3 - 3 * u2 + 1) * p0 + (u3 - 2 * u2 + u) * h * m0
                + (-2 * u3 + 3 * u2) * p1 + (u3 - u2) * h * m1;
    }

    /** Velocidade no ponto: média com os vizinhos do mesmo plano; zero ao entrar ou sair de uma pausa. */
    private double tangent(int i, int axis, boolean look, double segmentSlope) {
        Key k = keys.get(i);
        Key before = i > 0 && !k.cut ? keys.get(i - 1) : null;
        Key after = i + 1 < keys.size() && !keys.get(i + 1).cut ? keys.get(i + 1) : null;
        if (before != null && same(before, k, look)) return 0;
        if (after != null && same(k, after, look)) return 0;
        if (before == null || after == null) return segmentSlope;
        return (value(i + 1, axis, look) - value(i - 1, axis, look)) / (after.t - before.t);
    }

    private double value(int i, int axis, boolean look) {
        return look ? keys.get(i).look[axis] : keys.get(i).pos[axis];
    }

    private static boolean same(Key a, Key b, boolean look) {
        double[] x = look ? a.look : a.pos, y = look ? b.look : b.pos;
        return x[0] == y[0] && x[1] == y[1] && x[2] == y[2];
    }

    // O leitor original tratava in e out como inOut nas poses e nos atores.
    private static Ease bodyEase(JsonObject o) {
        Ease e = ease(string(o, "ease", "inOut"));
        return e == Ease.IN || e == Ease.OUT ? Ease.IN_OUT : e;
    }

    private static double[] controls(JsonObject o, Ease ease) {
        if (ease != Ease.BEZIER) return null;
        JsonArray a = array(o, "bezier");
        if (a.size() != 4) throw new IllegalArgumentException("bezier precisa de [x1,y1,x2,y2]");
        double[] values = new double[4];
        for (int i = 0; i < 4; i++) {
            values[i] = a.get(i).getAsDouble();
            if (!(values[i] >= 0 && values[i] <= 1)) throw new IllegalArgumentException("bezier fora de 0 a 1");
        }
        return values;
    }

    private static Ease ease(String name) {
        if ("linear".equals(name)) return Ease.LINEAR;
        if ("in".equals(name)) return Ease.IN;
        if ("out".equals(name)) return Ease.OUT;
        if ("inOut".equals(name)) return Ease.IN_OUT;
        if ("easeInExpo".equals(name)) return Ease.IN_EXPO;
        if ("easeOutExpo".equals(name)) return Ease.OUT_EXPO;
        if ("easeOutCubic".equals(name)) return Ease.OUT_CUBIC;
        if ("easeInOutQuint".equals(name)) return Ease.IN_OUT_QUINT;
        if ("easeOutBack".equals(name)) return Ease.OUT_BACK;
        if ("spring".equals(name)) return Ease.SPRING;
        if ("bezier".equals(name)) return Ease.BEZIER;
        throw new IllegalArgumentException("ease desconhecido: " + name);
    }

    private static JsonArray array(JsonObject o, String name) {
        if (!o.has(name) || !o.get(name).isJsonArray()) throw new IllegalArgumentException("falta a lista " + name);
        JsonArray a = o.getAsJsonArray(name);
        if (a.size() > MAX_ENTRIES) throw new IllegalArgumentException(name + " passa de " + MAX_ENTRIES + " itens");
        return a;
    }

    private static double number(JsonObject o, String name, double fallback, double min, double max) {
        double v = o.has(name) ? o.get(name).getAsDouble() : fallback;
        // A comparação negada também rejeita NaN.
        if (!(v >= min && v <= max)) {
            throw new IllegalArgumentException(name + " deve estar entre " + min + " e " + max + " (veio " + v + ")");
        }
        return v;
    }

    private static void vector(JsonObject o, String name, double[] out, double maxDistance) {
        JsonArray a = array(o, name);
        if (a.size() != 3) throw new IllegalArgumentException(name + " precisa de [x, y, z]");
        double sum = 0;
        for (int i = 0; i < 3; i++) {
            out[i] = a.get(i).getAsDouble();
            sum += out[i] * out[i];
        }
        if (!(sum <= maxDistance * maxDistance)) {
            throw new IllegalArgumentException(name + " passa de " + maxDistance + " blocos da âncora");
        }
    }

    private static void optionalVector(JsonObject o, String name, double[] out) {
        if (o.has(name)) vector(o, name, out, MAX_CAMERA_DISTANCE);
    }

    private static String string(JsonObject o, String name, String fallback) {
        String v = o.has(name) ? o.get(name).getAsString() : fallback;
        if (v.length() > MAX_TEXT) throw new IllegalArgumentException(name + " passa de " + MAX_TEXT + " caracteres");
        return v;
    }

    private static boolean bool(JsonObject o, String name, boolean fallback) {
        return o.has(name) ? o.get(name).getAsBoolean() : fallback;
    }
}

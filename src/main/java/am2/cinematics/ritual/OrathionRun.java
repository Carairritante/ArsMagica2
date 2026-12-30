package am2.cinematics.ritual;

import am2.bosses.orathion.fight.OrathionFight;
import am2.cinematics.AMCinematics;
import am2.cinematics.network.CallMessage;
import am2.cinematics.network.EffortMessage;
import am2.cinematics.network.HoldMessage;
import am2.cinematics.network.Net;
import am2.cinematics.scene.Scene;
import am2.cinematics.server.CinematicServer;
import am2.cinematics.server.SceneStore;
import am2.cinematics.server.SessionController;
import am2.playerextensions.ExtendedProperties;
import am2.worldgen.orathion.OrathionRealm;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.WorldServer;

/**
 * Um chamado ao Orathion em andamento: quem foi levado, quem aceitou ajudar e em que
 * cena estão. Tudo na thread do servidor.
 *
 * As cenas da arena têm a âncora no meio do disco, viradas para ele.
 */
final class OrathionRun {
    enum Stage {
        CALL("orathion_chamado", "chamado"), ARRIVAL("orathion_chegada", "chegada"),
        PLANET("orathion_planeta", "planeta"), DEATH("orathion_morte", "morte"),
        DEFEAT("orathion_derrota", "derrota"),
        /** Só com um veterano: a tela não aguenta, e o amigo que só observava corta o planeta em pedaços. No fim porque a ordem é gravada. */
        CUT("orathion_corte", "corte"),
        /** Não é uma cena: é a luta inteira, com as dela. No fim da lista porque a ordem é gravada. */
        FIGHT(null, "luta");

        final String scene, title;

        Stage(String scene, String title) {
            this.scene = scene;
            this.title = title;
        }

        static Stage named(String title) {
            for (Stage s : values()) {
                if (s.title.equals(title)) return s;
            }
            return null;
        }

        static String names() {
            StringBuilder out = new StringBuilder();
            for (Stage s : values()) out.append(out.length() > 0 ? ", " : "").append(s.title);
            return out.toString();
        }
    }

    private static final String HEARD_SCENE = "orathion_voz";
    /** O final de quem viu o planeta explodir: em vez de se curar, o que sobrou dele devolve a mana. */
    private static final String BROKEN_SCENE = "orathion_morte_pedacos";
    /** Tick da primeira cena em que a mana dele parte para os outros jogadores. */
    static final int CALL_AT = 394;
    /** Todos na arena assistem: o disco inteiro cabe no raio. */
    private static final int AUDIENCE = 50;
    /** Ticks entre chegar e a cena, para o cliente receber os blocos. */
    private static final int SETTLE_TICKS = 5;

    final OrathionRitual ritual;
    final int call;
    final UUID host;
    final String name;
    final int dimension, x, y, z;
    final boolean practice;
    /** Veio da voz depois da World Fusion: a primeira cena é a que não tem o Compêndio. */
    private final boolean heard;
    private final Map<Stage, String> scenes = new EnumMap<Stage, String>(Stage.class);
    private String broken;
    private final Set<UUID> guests = new LinkedHashSet<UUID>(), invited = new HashSet<UUID>();
    private Stage stage, next;
    private int slot = -1, session, wait, callLeft = -1;
    private boolean ended;
    private OrathionFight fight;
    private final String[] fightScenes = new String[OrathionFight.SCENES.length];
    /** Quem ajuda a parar o planeta, na ordem das marcas; nulo num treino sem amigos de verdade. */
    private final List<UUID> cast = new ArrayList<UUID>();
    private final List<FriendRole> roles = new ArrayList<FriendRole>();
    /** Treino: os papéis pedidos, feitos por dublês que só existem na tela. */
    private final List<FriendRole> doubles;

    OrathionRun(OrathionRitual ritual, int call, EntityPlayerMP host, int x, int y, int z, boolean practice,
            List<FriendRole> doubles, boolean heard) {
        this.doubles = doubles;
        this.ritual = ritual;
        this.call = call;
        this.host = host.getUniqueID();
        this.name = host.getCommandSenderName();
        this.dimension = host.dimension;
        this.x = x;
        this.y = y;
        this.z = z;
        this.practice = practice;
        this.heard = heard;
    }

    /** Confere todas as cenas antes de qualquer coisa ser consumida. */
    boolean ready() {
        for (Stage s : Stage.values()) {
            if (s.scene == null) continue;
            String json = read(heard && s == Stage.CALL ? HEARD_SCENE : s.scene);
            if (json == null) return false;
            scenes.put(s, json);
        }
        broken = read(BROKEN_SCENE);
        if (broken == null) return false;
        for (int i = 0; i < fightScenes.length; i++) {
            fightScenes[i] = read(OrathionFight.SCENES[i]);
            if (fightScenes[i] == null) return false;
        }
        return true;
    }

    private static String read(String scene) {
        try {
            String json = SceneStore.read(scene);
            Scene.parse(json.replace("{player}", "x"));
            return json;
        } catch (IOException e) {
            AMCinematics.log.error("Cena " + scene + " indisponível: " + e.getMessage());
        } catch (IllegalArgumentException e) {
            AMCinematics.log.error("Cena " + scene + " inválida: " + e.getMessage());
        }
        return null;
    }

    boolean has(UUID player) {
        return host.equals(player) || guests.contains(player);
    }

    boolean invited(UUID player) {
        return callLeft > 0 && invited.contains(player);
    }

    void forget(UUID player) {
        invited.remove(player);
    }

    /** Vai para uma cena; as da arena esperam o jogador chegar. */
    void begin(Stage to) {
        next = to;
        // O planeta continua na tela: a cena seguinte entra no mesmo tick, sem mostrar o jogo no meio.
        boolean same = stage == Stage.PLANET || stage == Stage.CUT;
        wait = to == Stage.CALL || same ? 0 : SETTLE_TICKS;
        if (to != Stage.CALL && slot < 0) enter();
        else if (wait == 0) play();
    }

    void update() {
        if (ended) return;
        if (callLeft > 0 && --callLeft == 0) closeCall();
        if (next != null && --wait <= 0) play();
        if (fight == null) return;
        OrathionFight.State state = fight.tick();
        if (state == OrathionFight.State.RUNNING) return;
        endFight();
        done(Stage.FIGHT, state == OrathionFight.State.WON);
    }

    /** Ele deixa de existir aqui: na cena seguinte quem aparece é o ator dela. */
    private void endFight() {
        if (fight != null) fight.close();
        fight = null;
    }

    /** A luta em que o jogador está agora, ou nulo. */
    OrathionFight fight() {
        return fight;
    }

    private void enter() {
        EntityPlayerMP player = CinematicServer.find(host);
        if (player != null) slot = OrathionRealm.enter(player);
        if (slot < 0) {
            if (player != null) OrathionRitual.tell(player, EnumChatFormatting.GRAY, "amcinematics.orathion.cheio");
            finish();
            return;
        }
        for (UUID id : new LinkedHashSet<UUID>(guests)) {
            EntityPlayerMP guest = CinematicServer.find(id);
            if (guest == null || !guest.isEntityAlive() || !bring(guest)) guests.remove(id);
        }
    }

    private boolean bring(EntityPlayerMP guest) {
        if (guest.ridingEntity != null) guest.mountEntity(null);
        return OrathionRealm.join(slot, guest);
    }

    private void play() {
        EntityPlayerMP player = CinematicServer.find(host);
        if (player == null || !player.isEntityAlive()) {
            finish();
            return;
        }
        stage = next;
        next = null;
        if (stage == Stage.FIGHT) {
            fight = new OrathionFight((WorldServer) player.worldObj, slot, host, fightScenes,
                    practice || OrathionRitual.seen(player, Stage.FIGHT));
            fight.start();
            return;
        }
        double[] at;
        if (stage == Stage.CALL) {
            at = new double[] { x + 0.5, y, z + 0.5 };
        } else {
            at = new double[] { OrathionRealm.centerX(slot), OrathionRealm.FLOOR_Y, 0 };
            // Para o norte, onde ele está.
            player.rotationYaw = 180;
        }
        if (stage == Stage.PLANET || stage == Stage.CUT && roles.isEmpty()) gather();
        Director director = stage == Stage.PLANET
                ? new Shield(stage, Scene.parse(scenes.get(stage).replace("{player}", "x")).sustain)
                : stage == Stage.CUT ? new Cut(stage)
                : stage == Stage.ARRIVAL && Scene.parse(scenes.get(stage)).groupArrival
                        ? new Arrival(stage) : new Director(stage);
        session = director.session = CinematicServer.INSTANCE.playRitual(player, scenes.get(stage), AUDIENCE, at, director);
    }

    private void done(Stage finished, boolean won) {
        if (ended) return;
        EntityPlayerMP player = CinematicServer.find(host);
        if (player == null || !player.isEntityAlive()) {
            finish();
            return;
        }
        if (finished == Stage.CALL) {
            // Pulou a cena antes de a mana partir: o chamado sai do mesmo jeito.
            if (callLeft < 0) openCall();
            begin(Stage.ARRIVAL);
        } else if (finished == Stage.ARRIVAL) {
            begin(Stage.FIGHT);
        } else if (finished == Stage.FIGHT) {
            // As cenas da luta só se pulam depois de uma luta inteira.
            OrathionRitual.markSeen(player, Stage.FIGHT);
            begin(won ? Stage.PLANET : Stage.DEFEAT);
        } else if (finished == Stage.PLANET) {
            begin(!won ? Stage.DEFEAT : roles.contains(FriendRole.VETERAN) && present(roles.indexOf(FriendRole.VETERAN))
                    ? Stage.CUT : Stage.DEATH);
        } else if (finished == Stage.CUT) {
            scenes.put(Stage.DEATH, broken);
            begin(Stage.DEATH);
        } else {
            // Só o ritual de verdade faz um veterano.
            if (finished == Stage.DEATH && !practice) OrathionRitual.markVictor(player);
            finish();
        }
    }

    // ---------------------------------------------------------------- amigos

    /** Escolhe o papel de cada amigo e o leva para o lugar dele na cena. */
    private void gather() {
        cast.clear();
        roles.clear();
        for (FriendRole role : doubles) add(null, role);
        if (doubles.isEmpty() && stage == Stage.CUT) add(null, FriendRole.VETERAN);
        for (UUID id : guests) {
            EntityPlayerMP guest = CinematicServer.find(id);
            if (guest == null || !guest.isEntityAlive() || !OrathionRealm.playersIn(slot).contains(guest)) continue;
            boolean victor = OrathionRitual.isVictor(guest) && !roles.contains(FriendRole.VETERAN);
            add(id, victor ? FriendRole.VETERAN : FriendMagic.roleOf(guest));
        }
        for (int i = 0; i < cast.size(); i++) {
            EntityPlayerMP guest = cast.get(i) == null ? null : CinematicServer.find(cast.get(i));
            if (guest == null) continue;
            if (guest.ridingEntity != null) guest.mountEntity(null);
            double[] mark = { FriendRole.MARKS[i][0], 0, FriendRole.MARKS[i][1] }, offset = new double[3];
            Scene.rotate(mark, 180, offset);
            guest.playerNetServerHandler.setPlayerLocation(OrathionRealm.centerX(slot) + offset[0], OrathionRealm.FLOOR_Y,
                    offset[2], 180, -20);
        }
    }

    private void add(UUID id, FriendRole role) {
        if (cast.size() >= FriendRole.MARKS.length) return;
        // O veterano fica sempre na primeira marca: a cena dele tem lugar certo.
        int at = role == FriendRole.VETERAN ? 0 : cast.size();
        cast.add(at, id);
        roles.add(at, role);
    }

    /** O amigo desta marca ainda está aqui e vivo; um dublê está sempre. */
    private boolean present(int i) {
        if (i < 0 || i >= cast.size()) return false;
        if (cast.get(i) == null) return true;
        EntityPlayerMP guest = CinematicServer.find(cast.get(i));
        return guest != null && guest.isEntityAlive() && guest.dimension == OrathionRealm.dimension();
    }

    private EffortMessage describe(int session, FriendActs acts, boolean[] giving) {
        EffortMessage message = new EffortMessage();
        message.session = session;
        int count = cast.size();
        message.friends = new int[count];
        message.roles = new int[count];
        message.ages = new int[count];
        message.giving = giving;
        for (int i = 0; i < count; i++) {
            EntityPlayerMP guest = cast.get(i) == null ? null : CinematicServer.find(cast.get(i));
            message.friends[i] = cast.get(i) == null ? -2 - i : guest == null ? -1 : guest.getEntityId();
            message.roles[i] = roles.get(i).ordinal();
            message.ages[i] = !present(i) ? -1 : acts == null ? 10000 : acts.age(i);
        }
        return message;
    }

    // ---------------------------------------------------------------- chamado

    private void openCall() {
        callLeft = OrathionRitual.CALL_TICKS;
        for (Object o : MinecraftServer.getServer().getConfigurationManager().playerEntityList) {
            EntityPlayerMP player = (EntityPlayerMP) o;
            if (player.getUniqueID().equals(host) || ritual.busy(player.getUniqueID()) || !OrathionRitual.isMage(player)) continue;
            invited.add(player.getUniqueID());
            OrathionRitual.invite(player, this);
        }
    }

    void accept(EntityPlayerMP guest) {
        if (!invited.remove(guest.getUniqueID()) || guest.getUniqueID().equals(host)
                || guests.size() >= OrathionRitual.MAX_GUESTS || guests.contains(guest.getUniqueID())) return;
        if (slot >= 0 && !bring(guest)) {
            OrathionRitual.tell(guest, EnumChatFormatting.GRAY, "amcinematics.orathion.agora_nao");
            return;
        }
        guests.add(guest.getUniqueID());
        OrathionRitual.tell(guest, EnumChatFormatting.AQUA, "amcinematics.orathion.aceitou", name);
        EntityPlayerMP player = CinematicServer.find(host);
        if (player != null) {
            OrathionRitual.tell(player, EnumChatFormatting.AQUA, "amcinematics.orathion.vem", guest.getCommandSenderName());
        }
        if (guests.size() >= OrathionRitual.MAX_GUESTS) closeCall();
    }

    /** Venceu ou lotou: quem ainda não respondeu deixa de ver o chamado. */
    private void closeCall() {
        callLeft = 0;
        for (UUID id : invited) {
            EntityPlayerMP player = CinematicServer.find(id);
            if (player != null) Net.channel.sendTo(new CallMessage(call, 0, ""), player);
        }
        invited.clear();
    }

    // ---------------------------------------------------------------- fim

    void loggedOut(EntityPlayerMP player) {
        UUID id = player.getUniqueID();
        invited.remove(id);
        if (guests.remove(id)) {
            if (slot >= 0) OrathionRealm.leave(player);
        } else if (host.equals(id)) {
            // Volta para casa antes de ser salvo; a oferta espera ele entrar de novo.
            if (slot >= 0) OrathionRealm.leave(player);
            abort();
        }
    }

    void abort() {
        if (ended) return;
        finish();
        CinematicServer.INSTANCE.close(session);
    }

    private void finish() {
        if (ended) return;
        ended = true;
        closeCall();
        endFight();
        if (slot >= 0) {
            for (UUID id : guests) {
                EntityPlayerMP guest = CinematicServer.find(id);
                if (guest != null) OrathionRealm.leave(guest);
            }
            EntityPlayerMP player = CinematicServer.find(host);
            if (player != null) OrathionRealm.leave(player);
        }
        ritual.finished(this);
    }

    /** Uma cena comum: só avança; quem chamou pode pular se já a viu inteira. */
    private class Director implements SessionController {
        final Stage at;
        final boolean mayskip;
        int session;
        private boolean skipped;

        Director(Stage at) {
            this.at = at;
            EntityPlayerMP player = CinematicServer.find(host);
            this.mayskip = practice || player != null && OrathionRitual.seen(player, at);
        }

        @Override
        public Step tick(int age) {
            if (ended || skipped) return Step.STOP;
            if (at == Stage.CALL && age >= CALL_AT && callLeft < 0) openCall();
            return Step.ADVANCE;
        }

        @Override
        public void input(UUID player, int gate, int key, int tick) {}

        @Override
        public void left(UUID player) {
            if (host.equals(player)) skipped = true;
        }

        @Override
        public void admitted(EntityPlayerMP viewer) {}

        @Override
        public int gate() {
            return 0;
        }

        @Override
        public boolean practice() {
            return mayskip;
        }

        /** Se o que esta cena decide deu certo. */
        boolean won() {
            return true;
        }

        @Override
        public void closed(boolean completed) {
            EntityPlayerMP player = CinematicServer.find(host);
            if (completed && player != null) OrathionRitual.markSeen(player, at);
            done(at, won());
        }
    }

    /**
     * O convite ainda vale durante a chegada. Mantém cada convidado na mesma faixa,
     * mesmo se um veterano entrar depois. Aqui ninguém é teleportado para o planeta,
     * consome mana ou recebe um papel de combate.
     */
    private final class Arrival extends Director {
        private final UUID[] slots = new UUID[OrathionRitual.MAX_GUESTS];
        private EffortMessage lineup;

        Arrival(Stage at) {
            super(at);
            refresh();
        }

        private boolean refresh() {
            int count = Math.min(slots.length, doubles.size());
            for (int i = count; i < slots.length; i++) {
                if (!guests.contains(slots[i])) slots[i] = null;
            }
            for (UUID id : guests) {
                int free = -1;
                for (int i = count; i < slots.length; i++) {
                    if (id.equals(slots[i])) {
                        free = -1;
                        break;
                    }
                    if (free < 0 && slots[i] == null) free = i;
                }
                if (free >= 0) slots[free] = id;
            }
            int[] ids = new int[slots.length];
            java.util.Arrays.fill(ids, -1);
            for (int i = 0; i < slots.length; i++) {
                if (i < doubles.size()) ids[i] = -2 - i;
                else if (slots[i] != null) {
                    EntityPlayerMP guest = CinematicServer.find(slots[i]);
                    if (guest == null || !guest.isEntityAlive() || guest.dimension != OrathionRealm.dimension()
                            || OrathionRealm.slotOf(guest.posX) != slot) continue;
                    ids[i] = guest.getEntityId();
                    count = i + 1;
                }
            }
            ids = java.util.Arrays.copyOf(ids, count);
            if (lineup != null && java.util.Arrays.equals(lineup.friends, ids)) return false;
            lineup = new EffortMessage();
            lineup.friends = ids;
            lineup.roles = new int[count];
            lineup.ages = new int[count];
            java.util.Arrays.fill(lineup.ages, -1);
            lineup.giving = new boolean[count];
            for (int i = 0; i < count; i++) {
                if (i < doubles.size()) lineup.roles[i] = doubles.get(i).ordinal();
                else if (ids[i] >= 0 && OrathionRitual.isVictor(CinematicServer.find(slots[i]))) {
                    lineup.roles[i] = FriendRole.VETERAN.ordinal();
                } else lineup.roles[i] = FriendRole.MANA.ordinal();
            }
            return true;
        }

        @Override
        public Step tick(int age) {
            Step step = super.tick(age);
            if (step == Step.ADVANCE && refresh()) {
                lineup.session = session;
                CinematicServer.INSTANCE.sendToViewers(session, lineup, null);
            }
            return step;
        }

        @Override
        public void admitted(EntityPlayerMP viewer) {
            lineup.session = CinematicServer.INSTANCE.sessionOf(this);
            Net.channel.sendTo(lineup, viewer);
        }
    }

    /** Depois do planeta: todos continuam com a magia que já fizeram, e quem age é o veterano. */
    private final class Cut extends Director {
        Cut(Stage at) {
            super(at);
        }

        @Override
        public void admitted(EntityPlayerMP viewer) {
            boolean[] giving = new boolean[cast.size()];
            java.util.Arrays.fill(giving, true);
            EffortMessage message = describe(CinematicServer.INSTANCE.sessionOf(this), null, giving);
            message.held = message.released = true;
            Net.channel.sendTo(message, viewer);
        }
    }

    /**
     * O planeta contra o Mana Shield. A cena para no impacto, e só anda quando quem
     * começou segura o escudo por tempo bastante. Soltar deixa o planeta descer.
     */
    private final class Shield extends Director {
        private final int sustain;
        private final ShieldContest contest = new ShieldContest();
        private final Set<UUID> holding = new HashSet<UUID>();
        private final FriendActs acts;
        private boolean charged;

        Shield(Stage at, int sustain) {
            super(at);
            this.sustain = sustain;
            this.acts = new FriendActs(cast.size(), roles.contains(FriendRole.VETERAN),
                    FriendActs.ALONE_TICKS + (roles.contains(FriendRole.VETERAN) ? FriendRole.WATCH_TICKS : 0));
        }

        @Override
        public Step tick(int age) {
            Step step = super.tick(age);
            if (step == Step.STOP || age < sustain || contest.won()) return step;
            EntityPlayerMP holder = CinematicServer.find(host);
            if (holder == null) return Step.STOP;
            if (!charged) {
                // A luta já gastou a mana dele: o escudo começa cheio.
                charged = true;
                ExtendedProperties.For(holder).setCurrentMana(ExtendedProperties.For(holder).getMaxMana());
                for (UUID id : guests) {
                    EntityPlayerMP guest = CinematicServer.find(id);
                    if (guest != null) {
                        ExtendedProperties.For(guest).setCurrentMana(ExtendedProperties.For(guest).getMaxMana());
                    }
                }
            }
            // Parado à espera das cenas dos amigos, o escudo não gasta mana.
            boolean free = contest.waiting(acts.done());
            boolean[] giving = new boolean[cast.size()];
            double help = 0, cost = ShieldContest.HOLDER_COST, fall = 1, recover = 1;
            for (int i = 0; i < giving.length; i++) {
                FriendRole role = roles.get(i);
                if (!role.helps()) continue;
                EntityPlayerMP guest = cast.get(i) != null && holding.contains(cast.get(i)) ? CinematicServer.find(cast.get(i)) : null;
                giving[i] = present(i) && (cast.get(i) == null ? holding.contains(host)
                        : guest != null && (free || pay(guest, ShieldContest.HELPER_COST)));
                if (!giving[i]) continue;
                help += ShieldContest.HELP;
                // Cada tipo de ajuda conta uma vez, mesmo com dois amigos iguais.
                if (role.cools()) cost = ShieldContest.HOLDER_COST * FriendRole.COOLED;
                if (role.props()) fall = FriendRole.PROPPED;
                if (role.clears()) recover = FriendRole.CLEARED;
            }
            // No máximo a velocidade de quatro aliados.
            help = Math.min(help, 4 * ShieldContest.HELP);
            boolean held = holding.contains(host) && (free || pay(holder, cost));
            acts.tick(giving);
            contest.tick(held, help, fall, recover, acts.done());
            EffortMessage message = describe(session, acts, giving);
            message.push = (float) contest.push();
            message.danger = (float) contest.danger();
            message.held = held;
            message.released = contest.won();
            CinematicServer.INSTANCE.sendToViewers(session, message, null);
            if (contest.lost()) return Step.STOP;
            if (!contest.won()) return Step.HOLD;
            // Com um veterano, o que vem depois é outra cena.
            return present(roles.indexOf(FriendRole.VETERAN)) ? Step.STOP : Step.ADVANCE;
        }

        @Override
        public void admitted(EntityPlayerMP viewer) {
            // Os amigos já aparecem no lugar deles antes de começarem a ajudar.
            EffortMessage message = describe(CinematicServer.INSTANCE.sessionOf(this), acts, new boolean[cast.size()]);
            message.push = (float) contest.push();
            message.danger = (float) contest.danger();
            message.held = true;
            message.released = contest.won();
            Net.channel.sendTo(message, viewer);
        }

        @Override
        public void input(UUID player, int gate, int key, int tick) {
            if (key == HoldMessage.HELD && has(player)) holding.add(player);
            else holding.remove(player);
        }

        @Override
        public int gate() {
            return contest.won() ? 1 : 0;
        }

        // O planeta não se pula: quem começou precisa segurar.
        @Override
        public boolean practice() {
            return false;
        }

        @Override
        boolean won() {
            return contest.won();
        }

        /** Desconta uma parte da mana máxima; no criativo é de graça. */
        private boolean pay(EntityPlayerMP player, double share) {
            if (player.capabilities.isCreativeMode) return true;
            ExtendedProperties magic = ExtendedProperties.For(player);
            float cost = (float) (magic.getMaxMana() * share);
            if (magic.getCurrentMana() < cost) return false;
            magic.setCurrentMana(magic.getCurrentMana() - cost);
            return true;
        }
    }
}

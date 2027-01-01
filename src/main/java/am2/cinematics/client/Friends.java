package am2.cinematics.client;

import am2.cinematics.AMCinematics;
import am2.cinematics.network.EffortMessage;
import am2.cinematics.ritual.FriendRole;
import am2.cinematics.scene.Pose;
import am2.cinematics.scene.Scene;
import am2.cinematics.server.SceneStore;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;

/**
 * Os amigos na cena do planeta: o papel de cada um, a pose do momento e a vez dele na câmera. As
 * poses, a câmera e os sons de cada magia vêm de uma cena pequena, "orathion_ajuda_...", com a
 * âncora na marca do amigo.
 */
final class Friends {
    /** Diferença tolerada entre o relógio daqui e o do servidor. */
    private static final int DRIFT = 4;

    static final class Friend {
        int id = -1;
        FriendRole role = FriendRole.MANA;
        /** Ticks desde o começo da cena dele, ou -1. */
        int age = -1;
        boolean giving;
        /** Lugar dele: direita e frente. */
        double[] mark;
        int lane, style;
        private Entity body, unculled;
        private int heard = -1;

        /** Ticks desde o começo da cena dele, com a fração do quadro; negativo se ainda não começou. */
        double at(float partial) {
            return age < 0 ? -1 : age + partial;
        }
    }

    /** Todos em cena, e só os que ajudam a segurar a tela. */
    final List<Friend> all = new ArrayList<Friend>(), helpers = new ArrayList<Friend>();
    private final Map<FriendRole, Scene> acts = new EnumMap<FriendRole, Scene>(FriendRole.class);
    private World world;

    void receive(EffortMessage message, World world, double x, double y, double z, float yaw) {
        this.world = world;
        while (all.size() > message.friends.length) dismiss(all.remove(all.size() - 1));
        for (int i = 0; i < message.friends.length && i < FriendRole.MARKS.length; i++) {
            if (i == all.size()) all.add(new Friend());
            Friend friend = all.get(i);
            if (friend.id != message.friends[i]) dismiss(friend);
            friend.lane = i;
            friend.id = message.friends[i];
            friend.role = FriendRole.at(message.roles[i]);
            friend.mark = FriendRole.MARKS[i];
            friend.giving = message.giving[i];
            int age = message.ages[i];
            if (age < 0 || friend.age < 0 || Math.abs(age - friend.age) > DRIFT) {
                friend.age = age;
                friend.heard = age < 0 ? -1 : age - 1;
            }
            if (friend.id < -1 && friend.body == null) friend.body = enter(friend, world, x, y, z, yaw);
            if (friend.body == null && friend.id >= 0) friend.body = world.getEntityByID(friend.id);
        }
        helpers.clear();
        for (Friend friend : all) if (friend.role.helps()) helpers.add(friend);
    }

    /** Quem já completou o ritual, ou nulo. */
    Friend veteran() {
        for (Friend friend : all) if (friend.id != -1 && !friend.role.helps()) return friend;
        return null;
    }

    /** A posição real dos amigos continua no chão, fora do campo da câmera aérea. */
    void keepAirborne() {
        for (Friend f : all) {
            Entity actor = f.id == -1 ? null : world.getEntityByID(f.id);
            if (actor == f.unculled) continue;
            restoreVisibility(f);
            if (actor != null && !actor.ignoreFrustumCheck) {
                actor.ignoreFrustumCheck = true;
                f.unculled = actor;
            }
        }
    }

    private static void restoreVisibility(Friend f) {
        if (f.unculled != null) f.unculled.ignoreFrustumCheck = false;
        f.unculled = null;
    }

    /** O ensaio não recebe a lista de atores pela rede. A segunda faixa precisa de um dublê local. */
    void reviewVeteran(World world, double x, double y, double z, float yaw) {
        this.world = world;
        Friend f = new Friend();
        f.id = -2;
        while (world.getEntityByID(f.id) != null) f.id--;
        f.role = FriendRole.VETERAN;
        f.lane = 0;
        f.style = GroupArrival.VETERAN;
        f.mark = FriendRole.MARKS[0];
        f.body = enter(f, world, x, y, z, yaw);
        all.add(f);
    }

    /** Cria dublês locais para ensaiar ou gravar enquadramentos multiplayer (groupArrival) em solo. */
    void reviewGroup(World world, double x, double y, double z, float yaw, int guests) {
        int count = Math.max(0, Math.min(FriendRole.MAX_GUESTS, guests));
        if (count == 0) return;
        this.world = world;
        FriendRole[] roles = FriendRole.values();
        int nextId = -2;
        for (int i = 0; i < count; i++) {
            while (world.getEntityByID(nextId) != null) nextId--;
            Friend f = new Friend();
            f.id = nextId--;
            f.lane = i;
            f.style = i == 0 ? GroupArrival.VETERAN : GroupArrival.novice(i - 1);
            f.role = i == 0 ? FriendRole.VETERAN : roles[1 + ((i - 1) % (roles.length - 1))];
            f.mark = FriendRole.MARKS[i];
            f.body = enter(f, world, x, y, z, yaw);
            all.add(f);
            if (f.role.helps()) helpers.add(f);
        }
    }

    private static Entity enter(Friend friend, World world, double x, double y, double z, float yaw) {
        double[] offset = new double[3];
        Scene.rotate(new double[] { friend.mark[0], 0, friend.mark[1] }, yaw, offset);
        StageDouble body = new StageDouble(world, friend.role, friend.lane);
        body.setPositionAndRotation(x + offset[0], y + body.yOffset + offset[1], z + offset[2], yaw, -20);
        body.rotationYawHead = body.prevRotationYawHead = body.renderYawOffset = body.prevRenderYawOffset = yaw;
        ((WorldClient) world).addEntityToWorld(friend.id, body);
        return body;
    }

    /** Um dublê sai do mundo; um amigo de verdade fica. */
    private void dismiss(Friend friend) {
        restoreVisibility(friend);
        if (friend.body instanceof StageDouble && world.getEntityByID(friend.id) == friend.body) {
            ((WorldClient) world).removeEntityFromWorld(friend.id);
        }
        friend.body = null;
    }

    void clear() {
        for (Friend friend : all) dismiss(friend);
        all.clear();
        helpers.clear();
    }

    /** @param sounds quem toca um som de cena, ou nulo */
    void tick(Sounds sounds) {
        Friend focus = all.size() > 4 ? onStage() : null;
        for (Friend friend : all) {
            if (friend.age < 0) continue;
            friend.age++;
            Scene act = act(friend.role);
            if ((focus == null || focus == friend) && act != null && friend.age <= act.duration + DRIFT) {
                for (Scene.Event e : act.events) {
                    if (e.type == Scene.Type.SOUND && e.t > friend.heard && e.t <= friend.age) sounds.play(e);
                }
            }
            friend.heard = friend.age;
        }
    }

    interface Sounds {
        void play(Scene.Event event);
    }

    Friend of(Entity player) {
        for (Friend friend : all) if (friend.id != -1 && friend.id == player.getEntityId()) return friend;
        return null;
    }

    /** Enquadrar juntos os aliados que começaram a conjurar no mesmo intervalo. */
    boolean groupShot(Scene.Sample camera, Friend focus, float partial, double aspect) {
        if (all.size() <= 4 || focus.role == FriendRole.VETERAN) return false;
        double minX = 100, maxX = -100, minZ = 100, maxZ = -100;
        int count = 0;
        for (Friend f : all) {
            if (f.id == -1 || f.age < 0 || Math.abs(f.age - focus.age) > DRIFT) continue;
            minX = Math.min(minX, f.mark[0]);
            maxX = Math.max(maxX, f.mark[0]);
            minZ = Math.min(minZ, f.mark[1]);
            maxZ = Math.max(maxZ, f.mark[1]);
            count++;
        }
        if (count < 2) return false;
        GroupArrival.shieldFrame(camera, minX, maxX, minZ, maxZ, focus.at(partial), aspect);
        return true;
    }

    /** De quem é a vez na câmera, ou nulo. */
    Friend onStage() {
        for (Friend friend : helpers) {
            if (friend.age >= 0 && friend.age < FriendRole.ACT_TICKS && act(friend.role) != null) return friend;
        }
        return null;
    }

    /** De que lado de quem segura está o amigo que acabou de ajudar, e quanto isso ainda chama a atenção. */
    double beside(float partial) {
        Friend friend = onStage();
        if (friend == null || !friend.giving) return 0;
        double age = friend.at(partial);
        return Math.signum(friend.mark[0]) * SoloEffort.ease(age, Effort.RELIEF, Effort.RELIEF + 7)
                * (1 - SoloEffort.ease(age, FriendRole.ACT_TICKS - 8, FriendRole.ACT_TICKS));
    }

    /** Ticks desde que o último amigo terminou a cena dele, ou -1 se ainda falta alguém ou alguém está em cena. */
    double together(float partial) {
        double since = Double.MAX_VALUE;
        for (Friend friend : helpers) {
            if (friend.id == -1) continue;
            if (friend.age < FriendRole.ACT_TICKS) return -1;
            since = Math.min(since, friend.at(partial) - FriendRole.ACT_TICKS);
        }
        return since == Double.MAX_VALUE ? -1 : since;
    }

    /** Há amigos, e nenhum começou a ajudar ainda. */
    boolean unaided() {
        for (Friend friend : helpers) if (friend.age >= 0) return false;
        return !helpers.isEmpty();
    }

    /** A cena da magia dele, ou nulo se o arquivo está com erro. */
    Scene act(FriendRole role) {
        if (!acts.containsKey(role)) {
            Scene scene = null;
            try {
                scene = Scene.parse(SceneStore.read("orathion_ajuda_" + role.title));
            } catch (Exception e) {
                AMCinematics.log.error("Cena do amigo indisponível (" + role.title + "): " + e.getMessage());
            }
            acts.put(role, scene);
        }
        return acts.get(role);
    }

    /** Esperando a vez: um braço na frente do rosto, contra a luz e o vento. */
    private static final Pose.Key NEUTRAL = new Pose.Key();

    private static void waiting(Pose.Key out, double anim) {
        // O mesmo destino pode ter acabado de receber a pose de outro ator.
        out.copy(NEUTRAL);
        out.weight = 1;
        out.head = -34;
        out.waist = 8 + 2 * Math.sin(anim * 0.09);
        set(out.right, -118, -34, 0, -58);
        set(out.left, 14, 0, -10, -24);
        set(out.rightLeg, 12, 5, 10);
        set(out.leftLeg, -20, 5, 26);
        out.tremor = 0.8;
    }

    private static void set(double[] out, double... values) {
        System.arraycopy(values, 0, out, 0, out.length);
    }

    /** O veterano de mãos nas costas, respirando: a pose vai e volta enquanto a disputa durar. */
    private void watching(double anim, Pose.Key out) {
        Scene act = act(FriendRole.VETERAN);
        if (act == null || !Pose.sample(act.pose, act.duration * (.5 - .5 * Math.cos(anim * .035)), out)) waiting(out, anim);
    }

    /** @param time posição na linha do tempo da cena principal, para a pose que ela dá ao veterano */
    void pose(Friend friend, Scene scene, double time, float partial, double anim, Pose.Key out) {
        if (!friend.role.helps()) {
            if (!Pose.sample(scene.second, time, out)) watching(anim, out);
            return;
        }
        Scene act = friend.age < 0 ? null : act(friend.role);
        if (act == null || !Pose.sample(act.pose, friend.at(partial), out)) waiting(out, anim);
    }
}

package am2.cinematics.client;

import am2.client.slash.SceneRift;
import am2.bosses.orathion.OrathionRig;
import am2.bosses.orathion.client.OrathionBody;
import am2.bosses.orathion.client.OrathionSounds;
import am2.cinematics.ritual.FriendRole;
import am2.cinematics.scene.PlanetPressure;
import am2.cinematics.scene.PlanetCut;
import am2.cinematics.scene.PlanetCuts;
import am2.cinematics.scene.PlanetWard;
import am2.cinematics.scene.Pose;
import am2.cinematics.scene.RigSample;
import am2.cinematics.scene.Scene;
import am2.cinematics.scene.Scene.Channel;
import am2.worldgen.orathion.OrathionFarIslands;
import am2.worldgen.orathion.OrathionSky;
import java.nio.DoubleBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/**
 * O que é do Orathion numa cena. Ele e os planetas são desenhados junto com o céu,
 * numa projeção própria: o jogo corta tudo além da distância de visão, e nada na
 * arena fica atrás deles. O rasgo, a mão e o Mana Shield estão entre os blocos.
 *
 * Todas as contas são relativas à câmera, nos eixos do mundo.
 */
final class OrathionStage {
    private static final double TWO_PI = Math.PI * 2;
    private static final double NEAR = 0.5, FAR = 3000;
    private static final double[] CORE = { 0, 10.75, 1.75 };
    private final OrathionRig origins = new OrathionRig();
    private boolean originsReady;
    /** {@code meta} da mão que ainda está longe demais para os limites do jogo. */
    private static final int FAR_HAND = 1;
    /** Barreira sob o planeta. */
    private static final int WORLD_WARD = 2;
    /** Daqui para fora o jogo não mostra mais a arena inteira. */
    private static final double OUTSIDE = 100;
    /** Fim da manga do modelo do braço, em blocos na escala 1, com o pulso na origem. */
    private static final double SHOULDER_Y = -67, SHOULDER_RADIUS = 7.9;
    private static final int EDGE = 40, STRAND_STEPS = 36, DOME_RINGS = 15;
    private static final int[] STRAND_COLORS = { 0xFFFFFF, 0xC77DFF, 0x7FE0FF, 0xE08CFF, 0x9FB4FF };

    private final Scene.ActorKey key = new Scene.ActorKey(), other = new Scene.ActorKey();
    private final Pose.Key pose = new Pose.Key();
    private final RigSample soloRig = new RigSample(), heldRig = new RigSample();
    private final Pose.Key heldPose = new Pose.Key();
    private final double[] chip = new double[3];
    private final double[][] stream = new double[15][3], shock = new double[41][3];
    private final double[] offset = new double[3];
    private final FloatBuffer projection = BufferUtils.createFloatBuffer(16);
    private final DoubleBuffer plane = BufferUtils.createDoubleBuffer(4);
    private final OrathionBody.Frame frame = new OrathionBody.Frame();
    /** -1 enquanto desenha a metade de baixo de uma esfera. */
    private int under = 1;
    private final double[] jag = new double[EDGE];
    private final SkyRift rift = new SkyRift();
    private final BlockPlanet blocks = new BlockPlanet();
    private final WorldScreen screen = new WorldScreen();
    private final FriendSpells spells = new FriendSpells(screen);
    private final Pose.Key friendPose = new Pose.Key();
    private PlanetFragments fragments;
    /** Os cortes do veterano, ou nulo nas cenas que não têm nenhum. */
    private PlanetCuts cuts;
    private int coreProgram;
    /** A cena que terminou espera pela próxima com o mesmo mundo de blocos. */
    private boolean keepBlocks;
    /** Relógio da animação quando o mundo do jogador começou a virar blocos. */
    private double homeSince;
    private final double[][] stars = new double[90][];

    OrathionStage() {
        Random random = new Random(1907);
        for (int i = 0; i < EDGE; i++) jag[i] = 0.72 + 0.5 * random.nextDouble();
        for (int i = 0; i < stars.length; i++) {
            stars[i] = new double[] { random.nextDouble() * 2 - 1, random.nextDouble() * 2 - 1, random.nextDouble(),
                    random.nextDouble() * TWO_PI };
        }
    }

    static boolean owns(Scene.ActorType type) {
        return type.beyond() || type == Scene.ActorType.TEAR || type == Scene.ActorType.HAND
                || type == Scene.ActorType.WARD || type == Scene.ActorType.PAGES;
    }


    /** Carrega o corpo antes do primeiro quadro, para a cena não engasgar. */
    void prepare(Scene scene) {
        boolean split = false;
        for (Scene.Actor actor : scene.actors) {
            if (owns(actor.type)) OrathionBody.load();
            if (turnsToBlocks(actor) || actor.type == Scene.ActorType.HOME) blocks.prepare();
            for (Scene.ActorKey k : actor.keys) split |= k.get(Channel.SPLIT) > 0 || k.get(Channel.BURST) > 0;
        }
        // Depois do planeta e do corte ainda vem uma cena com o mesmo mundo.
        keepBlocks = scene.sustain >= 0 || split;
        cuts = split ? new PlanetCuts(scene) : null;
        fragments = PlanetFragments.prepare(scene);
    }

    boolean blocksPending() {
        return blocks.pending();
    }

    /** A cada tick do cliente: o que dura no som e no céu da arena. */
    void tick(Scene scene, double time) {
        for (Scene.Actor actor : scene.actors) {
            if (actor.type != Scene.ActorType.TEAR && actor.type != Scene.ActorType.SKYRIFT && actor.type != Scene.ActorType.COLOSSUS
                    || !actor.sample(time, key)) continue;
            if (actor.type != Scene.ActorType.COLOSSUS) OrathionSounds.loop("rift", (float) ((scene.sustain >= 0 ? .14 : .8) * key.open), 1);
            else OrathionSky.setMood((float) key.get(Channel.MOOD));
        }
    }

    /** Versão silenciosa para captura offline: atualiza apenas o céu, sem disparar OpenAL. */
    void tickVisual(Scene scene, double time) {
        for (Scene.Actor actor : scene.actors) {
            if (actor.type == Scene.ActorType.COLOSSUS && actor.sample(time, key)) {
                OrathionSky.setMood((float) key.get(Channel.MOOD));
            }
        }
    }

    void calm() {
        OrathionSky.setMood(0);
        if (!keepBlocks) blocks.release();
    }

    // ---------------------------------------------------------------- atrás do mundo

    /** Com a matriz da câmera ativa e o céu já desenhado; termina com a profundidade limpa. */
    void beyond(Minecraft mc, Scene scene, double time, double anim, Effort.View effort, Entity camera, double x,
            double y, double z, float yaw) {
        beyond(mc, scene, time, anim, effort, camera, x, y, z, yaw, false);
    }

    /**
     * Quando {@code shaderPackMode} é verdadeiro (Iris/OptiFine com shaderpack ativo), roda em
     * {@code RenderWorldLastEvent} usando {@code glDepthRange(0.9990, 0.9999)} sem limpar a
     * profundidade do terreno, evitando que o céu deferred do shaderpack apague o Orathion,
     * os planetas e a fenda.
     */
    void beyond(Minecraft mc, Scene scene, double time, double anim, Effort.View effort, Entity camera, double x,
            double y, double z, float yaw, boolean shaderPackMode) {
        if (GraphicsCompat.isShadowPass()) return;
        double ox = x - camera.posX, oy = y - camera.posY, oz = z - camera.posZ;
        int prevProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int prevUnit = GL11.glGetInteger(org.lwjgl.opengl.GL13.GL_ACTIVE_TEXTURE);
        int[] prevBlend = GraphicsCompat.saveBlend();
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        projection.clear();
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, projection);
        projection.put(10, (float) (-(FAR + NEAR) / (FAR - NEAR)));
        projection.put(14, (float) (-2 * FAR * NEAR / (FAR - NEAR)));
        projection.rewind();
        GL11.glLoadMatrix(projection);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        try {
            if (shaderPackMode && prevProgram != 0) GL20.glUseProgram(0);
            GL11.glDisable(GL11.GL_FOG);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            GL11.glDepthMask(true);
            if (shaderPackMode) {
                GL11.glDepthRange(0.9990, 0.9999);
            } else {
                GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
            }
            for (Scene.Actor actor : scene.actors) {
                if (actor.type != Scene.ActorType.SKYRIFT || !place(actor, time, ox, oy, oz, yaw)) continue;
                rift.draw(key.get(Channel.REACH), key.open, key.alpha, actor.color, anim, yaw);
            }
            hands(scene, FAR_HAND, time, anim, ox, oy, oz, yaw);
            Scene.Actor veil = worldWard(scene);
            if (veil != null) press(scene, time, anim, effort, yaw);
            backlight(scene, time, anim, ox, oy, oz, yaw);
            for (Scene.Actor actor : scene.actors) {
                if (actor.type == Scene.ActorType.HOME && place(actor, time, ox, oy, oz, yaw)) home(anim, yaw);
            }
            for (Scene.Actor actor : scene.actors) {
                if (actor.type != Scene.ActorType.PLANET || !place(actor, time, ox, oy, oz, yaw)) continue;
                planet(actor, time, anim, effort, scene.sustain >= 0 && time >= scene.sustain, yaw);
                if (key.get(Channel.HEAT) > .01) blaze(offset, key.scale, key.get(Channel.HEAT) * key.alpha, anim);
            }
            rubble(mc, scene, time, anim, effort, ox, oy, oz, yaw);
            fragments(mc, scene, time, effort, ox, oy, oz, yaw);
            for (Scene.Actor actor : scene.actors) {
                if (actor.type != Scene.ActorType.COLOSSUS || !place(actor, time, ox, oy, oz, yaw)) continue;
                colossus(scene, time, anim, yaw, effort.wave(scene, time, anim));
            }
            originsReady = false;
            for (Scene.Actor actor : scene.actors) {
                if (actor.type != Scene.ActorType.STRANDS || !place(actor, time, ox, oy, oz, yaw)) continue;
                strands(scene, actor, time, anim, effort, ox, oy, oz, yaw);
            }
            if (veil != null) {
                if (outside(ox, oy, oz)) {
                    arena(ox, oy, oz);
                    if (place(veil, time, ox, oy, oz, yaw)) beam(scene, time, anim, effort, ox, oy, oz, yaw);
                    friends(mc, scene, veil, time, anim, effort, ox, oy, oz, yaw);
                }
                if (place(veil, time, ox, oy, oz, yaw)) {
                    brace(effort.stress, scene.stand, yaw);
                    screen.draw(offset, key.scale, key.open, key.alpha * (0.45 + 0.55 * effort.grip) * flicker(effort.stress.crisis, anim),
                            key.get(Channel.MOOD), Math.min(1, key.get(Channel.CRACK) + effort.danger + .84 * effort.stress.crisis), anim,
                            effort.stress, effort.friends.isEmpty(), anim - time, time - scene.sustain);
                }
                for (Scene.Actor actor : scene.actors) {
                    if (actor.type == Scene.ActorType.SLASH && actor.meta == 1 && place(actor, time, ox, oy, oz, yaw)) slash(scene, actor, anim, yaw, ox, oy, oz);
                }
            }
            rifts(mc, scene, time, ox, oy, oz, yaw);
        } finally {
            if (shaderPackMode) GL11.glDepthRange(0.0, 1.0);
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopMatrix();
            GL20.glUseProgram(prevProgram);
            GL11.glPopAttrib();
            GL11.glColor4f(1, 1, 1, 1);
            GraphicsCompat.activeTexture(prevUnit);
            GraphicsCompat.restoreBlend(prevBlend);
            if (!shaderPackMode) {
                // Os blocos são desenhados por cima de tudo isto no passe de céu.
                GL11.glDepthMask(true);
                GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
            }
        }
    }

    /** Amostra o ator em {@link #key} e deixa em {@link #offset} a posição relativa à câmera. */
    private boolean place(Scene.Actor actor, double time, double ox, double oy, double oz, float yaw) {
        if (!actor.sample(time, key)) return false;
        // Sem ele, os planetas dele continuam no céu.
        boolean sky = actor.type == Scene.ActorType.COLOSSUS && key.get(Channel.PLANETS) > 0;
        if (key.alpha <= 0.01 && !sky) return false;
        Scene.rotate(key.pos, yaw, offset);
        offset[0] += ox;
        offset[1] += oy;
        offset[2] += oz;
        return true;
    }

    /** O mundo do jogador. O lado mais bem feito da malha, o de baixo, fica virado para a arena. */
    private void home(double anim, float yaw) {
        GL11.glPushMatrix();
        GL11.glTranslated(offset[0], offset[1], offset[2]);
        glow(key.scale * 1.28, 0x5FB8FF, (int) (120 * key.alpha));
        double far = Math.sqrt(key.pos[0] * key.pos[0] + key.pos[2] * key.pos[2]);
        GL11.glRotated(-yaw - Math.toDegrees(Math.atan2(-key.pos[0], -key.pos[2])) + 180, 0, 1, 0);
        GL11.glRotated(90 + Math.toDegrees(Math.atan2(-key.pos[1], far)), 1, 0, 0);
        boolean built = blocks.ready();
        if (!built) homeSince = anim;
        // O relógio recomeça a cada cena; o mundo que já estava pronto continua pronto.
        else if (anim < homeSince) homeSince = anim - 24;
        double solid = Math.max(0, Math.min(1, (anim - homeSince) / 24));
        if (solid < 1) {
            double tilt = Math.toRadians(BlockWorld.TILT);
            GL11.glPushMatrix();
            GL11.glRotated(-BlockWorld.TILT, 0, 0, 1);
            OrathionBody.drawPlanet(0, key.scale, 0, BlockWorld.TIME, (float) key.alpha, solid > 0 ? BlockPlanet.gone(solid) : -1,
                    (float) Math.sin(tilt), (float) -Math.cos(tilt), 0);
            GL11.glPopMatrix();
        }
        if (built && solid > 0) blocks.drawHome(key.scale, solid, anim, key.alpha);
        GL11.glPopMatrix();
    }

    static Scene.Actor worldWard(Scene scene) {
        for (Scene.Actor a : scene.actors) if (a.type == Scene.ActorType.WARD && a.meta == WORLD_WARD) return a;
        return null;
    }

    /** O lugar do amigo que firma a tela, e o de quem a segura, saem das marcas para o plano dela. */
    private void brace(WardStress stress, double[] stand, float yaw) {
        double[] at = new double[3];
        Scene.rotate(new double[] { stand == null ? 0 : stand[0], 0, stand == null ? PlanetWard.HOLDER : stand[2] }, yaw, at);
        stress.standX = at[0] - screen.surface.x();
        stress.standZ = at[2] - screen.surface.z();
        if (stress.hold < 0) return;
        Scene.rotate(new double[] { stress.holdX, 0, stress.holdZ }, yaw, at);
        stress.holdX = at[0] - screen.surface.x();
        stress.holdZ = at[2] - screen.surface.z();
    }

    /** Uma lâmpada prestes a queimar: a tela falha em trancos curtos, cada vez mais perto uns dos outros. */
    static double flicker(double crisis, double anim) {
        double beat = Math.sin(anim * 1.9) * Math.sin(anim * .73 + 1);
        return 1 - .5 * crisis * crisis * FriendSpells.ramp(beat, .25, .6);
    }

    /** As magias dos amigos, enquanto a tela existe. */
    private void friends(Minecraft mc, Scene scene, Scene.Actor veil, double time, double anim, Effort.View effort, double ox,
            double oy, double oz, float yaw) {
        if (!veil.sample(time, key)) return;
        // Com o planeta partido não há mais o que escorar: as magias se desfazem e abrem a vista.
        PlanetCuts.Cut first = cuts == null ? null : cuts.landed(time);
        double left = first == null ? 1 : 1 - FriendSpells.ramp(time - cuts.all.get(0).land, 4, 24);
        spells.place(key.scale, ox, oy, oz, yaw, anim, key.alpha * left);
        for (Friends.Friend friend : effort.friends) {
            effort.cast.pose(friend, scene, time, effort.partial, anim, friendPose);
            spells.draw(mc, friend, friendPose, effort.partial, scene.stand);
        }
        gathered(scene, time, effort, anim);
        spells.shards(effort.stress.crisis, scene.stand);
        GL11.glDepthMask(true);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
    }

    /** A mana que o veterano junta na mão, no corte. */
    private void gathered(Scene scene, double time, Effort.View effort, double anim) {
        if (cuts == null || cuts.all.isEmpty() || effort.cast == null || scene.second.isEmpty()) return;
        Friends.Friend veteran = effort.cast.veteran();
        if (veteran == null || !cuts.all.get(0).actor.sample(time, other)) return;
        double charge = other.get(Channel.BEAM);
        if (charge <= 0) return;
        effort.cast.pose(veteran, scene, time, effort.partial, anim, friendPose);
        spells.gathered(veteran, friendPose, charge);
    }

    private static boolean outside(double ox, double oy, double oz) {
        return ox * ox + oy * oy + oz * oz > OUTSIDE * OUTSIDE;
    }

    /** O céu e o passe próximo podem ser desenhados separadamente. Amostrar sem acumular carga. */
    private void press(Scene scene, double time, double anim, Effort.View effort, float yaw) {
        Scene.Actor falling = blockWorld(scene, time);
        screen.surface.sample(falling, other, scene.sustain, time, anim, effort.push, effort.danger, yaw, effort.wave(scene, time, anim));
    }

    /** Com o planeta em cima, sobra uma fresta no horizonte: a luz entra azul de um lado e em brasa do outro. */
    private void backlight(Scene scene, double time, double anim, double ox, double oy, double oz, float yaw) {
        if (worldWard(scene) == null || blockWorld(scene, time) == null || other.open <= 0.01) return;
        double light = other.open * other.alpha * (0.9 + 0.1 * Math.sin(anim * 0.31));
        double[] at = new double[3];
        additive();
        for (int side = -1; side <= 1; side += 2) {
            Scene.rotate(new double[] { side * 620, 30, 760 }, yaw, at);
            star(seen(at, ox, oy, oz), 900, side < 0 ? 0x18C8D8 : 0xFF7A1E, (int) (225 * light));
            star(seen(at, ox, oy, oz), 330, side < 0 ? 0xC8FFFF : 0xFFE0A0, (int) (200 * light));
        }
        GL11.glDepthMask(true);
    }

    /** A arena e as ilhas desenhadas por nós, para uma câmera longe demais para o jogo mostrar o chão. */
    private static void arena(double ox, double oy, double oz) {
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glDepthMask(true);
        GL11.glPushMatrix();
        GL11.glTranslated(ox, oy, oz);
        OrathionFarIslands.drawWorld();
        GL11.glPopMatrix();
        GL11.glPopAttrib();
    }

    /** De muito longe, quem segura é só um ponto de luz entre os dois mundos: aceso o bastante para o olho achá-lo. */
    private static void spark(Scene scene, double light, double ox, double oy, double oz, float yaw) {
        double far = Math.sqrt(ox * ox + oy * oy + oz * oz), seen = light * FriendSpells.ramp(far, 260, 620);
        if (seen <= .01 || scene.stand == null) return;
        double[] at = new double[3];
        Scene.rotate(new double[] { scene.stand[0], 8, scene.stand[2] }, yaw, at);
        locate(at, ox, oy, oz);
        additive();
        star(at, far * .070, 0x2F8CFF, (int) (150 * seen));
        star(at, far * .022, 0xAEE8FF, (int) (255 * seen));
        star(at, far * .008, 0xFFFFFF, (int) (255 * seen));
        GL11.glDepthMask(true);
    }

    /**
     * A coluna de mana que segura a tela: sai das mãos do jogador e explode quando ele empurra. Usa o
     * escudo que está em {@link #key}.
     */
    private void beam(Scene scene, double time, double anim, Effort.View effort, double ox, double oy, double oz, float yaw) {
        double force = key.get(Channel.BEAM);
        if (force <= 0.01) return;
        double light = key.alpha * (0.45 + 0.55 * effort.grip), wide = key.scale, burst = Math.max(0, force - 0.4) / 0.6;
        spark(scene, light, ox, oy, oz, yaw);
        double[] hands = new double[3], stand = new double[3], centre = new double[3];
        Pose.Key body = effort.body(scene, time, anim, pose);
        if (scene.stand != null) Scene.rotate(scene.stand, yaw, stand);
        boolean fixed = PlanetPressure.planted(body);
        boolean planted = scene.sustain >= 0 && fixed;
        double[] palms = new double[3];
        if (planted) PlanetPressure.center(body, hands);
        else Pose.hand(body, true, hands);
        // Na ruptura, só a palma direita ainda alimenta a coluna. O veterano tem outra faixa.
        if (planted || fixed && scene.second.isEmpty()) {
            Scene.rotate(hands, yaw, palms);
            stand[0] += palms[0];
            stand[2] += palms[2];
        }
        Scene.rotate(key.pos, yaw, centre);
        double base = stand[1] + hands[1];
        boolean close = planted && !outside(ox, oy, oz);
        if (close) base += .46;
        // A coluna nasce vertical. Quando o planeta baixa, ela toca a folha sobre o mago
        // e a energia segue pela superfície, sem cruzar a câmera atrás dos ombros.
        double dx = centre[0] + screen.surface.x() - stand[0], dz = centre[2] + screen.surface.z() - stand[2];
        double top = centre[1] + screen.height(wide, stand[0] - centre[0], stand[2] - centre[2]);
        double[][] line = new double[25][];
        for (int i = 0; i <= 24; i++) {
            double u = i / 24., turn = FriendSpells.ramp(u, .38, 1);
            double px = stand[0] + dx * turn, pz = stand[2] + dz * turn;
            double ceiling = centre[1] + screen.height(wide, px - centre[0], pz - centre[2]);
            line[i] = new double[] { px + ox, base + (ceiling - base) * (1 - (1 - u) * (1 - u)) + oy, pz + oz };
        }
        additive();
        double thick = (0.25 + 0.6 * force + 2.6 * burst * burst) * (outside(ox, oy, oz) ? 2.2 : 1) * (1 + 0.08 * Math.sin(anim * 1.7));
        if (close) {
            thick = Math.min(.38, thick * .54);
            light *= .8;
            if (time > scene.sustain + 20) light *= 1 - .45 * FriendSpells.ramp(time - scene.sustain, 20, 30);
            if (effort.helped() && effort.cast.onStage() != null) {
                light *= .68;
                thick *= .75;
            }
            for (int side = 0; side < 2; side++) {
                double[] palm = new double[3], start = new double[3];
                Pose.hand(body, side == 0, palm);
                Scene.rotate(palm, yaw, start);
                for (int n = 0; n < 3; n++) start[n] += line[0][n] - palms[n];
                start[1] -= .46;
                double[] mid = { start[0], start[1] + .21, start[2] };
                double strand = side == 0 ? 1 : 1 - .91 * PlanetPressure.slip(effort.grip);
                ribbon(new double[][] { start, mid, line[0] }, .085, 0x93EEFF, 210 * light * strand, anim, side, false);
            }
        }
        ribbon(line, thick * 3, 0x2FA8FF, (110 - 40 * burst) * light, anim, 1, false);
        ribbon(line, thick, 0x9FE6FF, 230 * light, anim, 2, true);
        ribbon(line, thick * 0.4, 0xFFFFFF, 255 * light, anim, 3, false);
        star(line[24], (close ? 2 : 5) + (close ? 4 : 22) * burst, 0x4FB8FF, (int) ((190 - 60 * burst) * light));
        // Laços que saem com a coluna, abrem para os lados e para a frente (nunca na câmera) e se fecham na tela.
        int loops = 4 + (int) (12 * burst);
        for (int k = 0; k < loops; k++) {
            double clock = anim * 0.045 + k * 0.618034, u = clock - Math.floor(clock), round = Math.toRadians(yaw) + Math.PI * ((k * 0.381966 + Math.floor(clock) * 0.27) % 1);
            double out = (2.5 + 26 * burst) * (0.5 + 0.5 * Math.sin(k * 1.9 + 1)) * (0.35 + 0.65 * u), shine = Math.sin(Math.PI * u);
            double[][] arc = new double[29][];
            for (int i = 0; i <= 28; i++) {
                double s = i / 28.0, swell = Math.sin(Math.PI * s) * out, turn = round + (s - 0.5) * 0.9;
                arc[i] = new double[] { stand[0] + Math.cos(turn) * swell + ox, base + (top - base) * s * (0.5 + 0.5 * u) + oy,
                        stand[2] + Math.sin(turn) * swell + oz };
            }
            int color = k % 3 == 2 ? 0xFFB23A : 0x4FB4FF;
            ribbon(arc, 0.25 + 1.2 * burst, color, 150 * light * shine, anim, k, false);
            ribbon(arc, 0.07 + 0.3 * burst, k % 3 == 2 ? 0xFFE9B0 : 0xE0F6FF, 220 * light * shine, anim, k, true);
        }
        GL11.glDepthMask(true);
    }

    private static boolean turnsToBlocks(Scene.Actor actor) {
        if (actor.type != Scene.ActorType.PLANET || actor.meta != 0) return false;
        for (Scene.ActorKey k : actor.keys) if (k.get(Channel.BLOCKS) > 0) return true;
        return false;
    }

    private void planet(Scene.Actor actor, double time, double anim, Effort.View effort, boolean pressed, float yaw) {
        GL11.glPushMatrix();
        // Só o que vem contra o escudo: é o único que racha.
        double crack = key.get(Channel.CRACK) * (1 - 0.72 * FriendSpells.cooled(effort)), solid = key.get(Channel.BLOCKS), burst = key.get(Channel.BURST);
        double sink = pressed && crack > 0 ? screen.surface.shift() : 0;
        GL11.glTranslated(offset[0], offset[1] + sink, offset[2]);
        if (crack > 0) glow(key.scale * 1.35, 0xFF9A4A, (int) (90 * Math.min(1, crack) * key.alpha));
        // A mana roubada voltando: o mundo se acende.
        if (key.pulse > 0) {
            glow(key.scale * (1.5 + 1.6 * key.pulse), actor.color, (int) (190 * key.pulse * key.alpha));
            glow(key.scale * (1.1 + 0.5 * key.pulse), 0xFFFFFF, (int) (230 * key.pulse * key.alpha));
        }
        if (burst > 0) blast(burst, anim);
        if (turnsToBlocks(actor)) {
            // Os dois mundos são o mesmo: parados no mesmo instante, um cobre o outro terra por terra.
            boolean built = solid > 0 && blocks.ready();
            if (built && cuts != null) {
                pieces(crack, burst, anim, yaw, time);
                GL11.glPopMatrix();
                return;
            }
            double tilt = Math.toRadians(BlockWorld.TILT);
            GL11.glRotated(-(yaw + key.yaw), 0, 1, 0);
            GL11.glPushMatrix();
            GL11.glRotated(-BlockWorld.TILT, 0, 0, 1);
            OrathionBody.drawPlanet(0, key.scale, (float) crack, BlockWorld.TIME, (float) key.alpha,
                    built ? BlockPlanet.gone(solid) : -1, (float) Math.sin(tilt), (float) -Math.cos(tilt), 0);
            GL11.glPopMatrix();
            if (built) blocks.draw(key.scale, solid, Math.min(1, crack + 0.35 * effort.danger), anim, key.alpha, key.open);
        } else {
            GL11.glRotated(key.tilt - 65, 0, 0, 1);
            OrathionBody.drawPlanet(actor.meta, key.scale, (float) crack, anim, (float) key.alpha);
        }
        GL11.glPopMatrix();
    }

    /** Partido pelos cortes: cada pedaço vai para o seu lado, com o miolo aceso à mostra em todas as faces. */
    private void pieces(double crack, double burst, final double anim, float yaw, double time) {
        final double alpha = key.alpha * (1 - FriendSpells.ramp(burst, 2, 60));
        cuts.sample(time, key.scale);
        GL11.glRotated(-(yaw + key.yaw), 0, 1, 0);
        blocks.draw(key.scale, 1, crack, anim, key.alpha, key.open, cuts, burst);
        if (!cuts.open() || alpha <= .02 || !coreReady()) return;
        GL11.glScaled(key.scale, key.scale, key.scale);
        int before = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        try {
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDepthMask(true);
            GL20.glUseProgram(coreProgram);
            GL20.glUniform4f(GL20.glGetUniformLocation(coreProgram, "uLook"), BlockWorld.RADIUS, (float) (anim % 24000), (float) alpha, 7);
            final int deep = GL20.glGetUniformLocation(coreProgram, "uDeep");
            final Tessellator tess = Tessellator.instance;
            cuts.faces(new PlanetCuts.Faces() {
                @Override
                public void face(PlanetCuts.Cut cut, double[][] points, double[][] flat) {
                    GL20.glUniform1f(deep, (float) (cut.depth * BlockWorld.RADIUS));
                    tess.startDrawing(GL11.GL_TRIANGLE_FAN);
                    for (int i = 0; i < points.length; i++) {
                        tess.addVertexWithUV(points[i][0], points[i][1], points[i][2], flat[i][0] * BlockWorld.RADIUS, flat[i][1] * BlockWorld.RADIUS);
                    }
                    tess.draw();
                }
            });
        } finally {
            GL20.glUseProgram(before);
            GL11.glPopAttrib();
        }
    }

    private boolean coreReady() {
        try {
            if (coreProgram == 0) coreProgram = BlockPlanet.compile("orathion_core");
        } catch (java.io.IOException e) {
            coreProgram = -1;
            org.apache.logging.log4j.LogManager.getLogger("AM2").error("O miolo do planeta fica sem desenho", e);
        }
        return coreProgram > 0;
    }

    /** O planeta explode: o clarão do miolo, os raios e as ondas que passam pelos dois mundos. */
    private void blast(double burst, double anim) {
        double r = key.scale, white = Math.exp(-burst / 45), warm = Math.exp(-burst / 130);
        glow(r * (1.5 + burst / 90), 0xFF7A2E, (int) (225 * warm * key.alpha));
        glow(r * (.7 + burst / 160), 0xFFD9A0, (int) (250 * warm * key.alpha));
        glow(r * (.9 + burst / 60), 0xFFFFFF, (int) (255 * white * key.alpha));
        GL11.glPushMatrix();
        GL11.glTranslated(-offset[0], -offset[1], -offset[2]);
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        additive();
        for (int ring = 0; ring < 3; ring++) {
            double wide = r * .5 + burst * (4.2 - ring * .9), left = 1 - FriendSpells.ramp(burst, 60, 330), tilt = Math.toRadians(ring * 58 - 32);
            double[][] line = new double[73][];
            for (int i = 0; i <= 72; i++) {
                double a = TWO_PI * i / 72, x = Math.cos(a) * wide, z = Math.sin(a) * wide;
                line[i] = new double[] { offset[0] + x * Math.cos(tilt), offset[1] + x * Math.sin(tilt), offset[2] + z };
            }
            ribbon(line, r * .16, ring == 1 ? 0xC77DFF : 0xFF9A4A, 200 * left * key.alpha, anim, ring, false);
            ribbon(line, r * .035, 0xFFFFFF, 255 * left * key.alpha, anim, ring, false);
        }
        Random random = new Random(733);
        for (int i = 0; i < 22; i++) {
            double round = random.nextDouble() * TWO_PI, up = random.nextDouble() * 2 - 1, flat = Math.sqrt(1 - up * up), far = r * .3 + burst * (3 + 5 * random.nextDouble());
            double[][] ray = new double[7][];
            for (int k = 0; k <= 6; k++) {
                double at = far * (.25 + .75 * k / 6.);
                ray[k] = new double[] { offset[0] + Math.cos(round) * flat * at, offset[1] + up * at, offset[2] + Math.sin(round) * flat * at };
            }
            ribbon(ray, r * .03, 0xFFE2B0, 190 * Math.exp(-burst / 80) * key.alpha, anim, i, false);
        }
        GL11.glPopAttrib();
        GL11.glPopMatrix();
    }

    /** As fendas que os cortes abrem no espaço, de um lado ao outro do céu, por cima de tudo que está atrás da arena. */
    private void rifts(Minecraft mc, Scene scene, double time, double ox, double oy, double oz, float yaw) {
        if (cuts == null || blockWorld(scene, time) == null || other.get(Channel.BURST) > 0) return;
        double[] centre = new double[3];
        Scene.rotate(other.pos, yaw, centre);
        locate(centre, ox, oy, oz);
        double turn = Math.toRadians(yaw + other.yaw), sin = Math.sin(turn), cos = Math.cos(turn), radius = other.scale;
        double[] eye = { (-centre[0] * cos - centre[2] * sin) / radius, -centre[1] / radius, (centre[0] * sin - centre[2] * cos) / radius };
        PlanetCuts.Cut last = cuts.landed(time);
        for (PlanetCuts.Cut cut : cuts.all) {
            double age = (time - cut.land) / 20;
            if (age < -SceneRift.DRAWN || cut.actor.meta == 1 && age < 0) continue;
            double[][] ends = PlanetCuts.line(cut, eye, 2.6);
            if (ends == null) continue;
            for (double[] end : ends) {
                double x = end[0] * radius, z = end[2] * radius;
                end[0] = centre[0] + x * cos - z * sin;
                end[1] = centre[1] + end[1] * radius;
                end[2] = centre[2] + x * sin + z * cos;
            }
            SceneRift.draw(mc, ends[0], ends[1], age, cut == last ? .8 : 0, 91 + 7 * cut.land);
        }
    }

    /** A onda se desprende da palma no disparo. O plano da fenda é o das duas metades. */
    private void slash(Scene scene, Scene.Actor actor, double anim, float yaw, double ox, double oy, double oz) {
        double[] start = new double[3];
        if (key.open <= 0) return;
        PlanetCut.origin(scene.second, PlanetCut.release(actor), start);
        double[][] line = PlanetCut.wave(start, key.pos, key.scale, key.open);
        for (double[] point : line) {
            Scene.rotate(point, yaw, point);
            point[0] += ox;
            point[1] += oy;
            point[2] += oz;
        }
        additive();
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        try {
            riftEdge(line, PlanetCut.width(key.scale, key.open), 255 * key.alpha, anim);
        } finally {
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(true);
        }
    }

    /** Miolo preto com as bordas brancas e violeta, como a magia do jogador. */
    private static void riftEdge(double[][] line, double width, double alpha, double anim) {
        ribbon(line, width * 4, 0x8A3CFF, alpha * 0.5, anim, 0, false);
        ribbon(line, width * 1.9, 0xE8D0FF, alpha, anim, 0, false);
        ribbon(line, width * 1.2, 0xFFFFFF, alpha, anim, 0, false);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        ribbon(line, width * 0.7, 0x05000C, alpha, anim, 0, false);
        ribbon(line, width * 0.45, 0x05000C, alpha, anim, 0, false);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
    }

    /** O mundo de blocos da cena, amostrado em {@link #other}, ou nulo. */
    private Scene.Actor blockWorld(Scene scene, double time) {
        for (Scene.Actor a : scene.actors) {
            if (turnsToBlocks(a) && a.sample(time, other) && other.get(Channel.BLOCKS) > 0.5) return a;
        }
        return null;
    }

    /** Duas chamadas de desenho para o conjunto inteiro, com o próprio planeta ocultando o lado distante. */
    private void fragments(Minecraft mc, Scene scene, double time, Effort.View effort, double ox, double oy,
            double oz, float yaw) {
        if (fragments == null || time < fragments.start || time >= fragments.end
                || fragments.solo && !effort.friends.isEmpty() || !blocks.ready()
                || blockWorld(scene, time) == null || other.alpha <= 0) return;
        Scene.Actor ward = worldWard(scene);
        double wide = ward != null && ward.sample(time, key) && key.alpha > .01 ? key.scale * key.open : 0;
        double shift = fragments.solo ? screen.surface.shift() : 0;
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        try {
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            BlockPlanet.cubes(mc);
            for (PlanetFragments.Piece p : fragments.pieces) {
                if (p == null || !p.sample(time, shift)) continue;
                Scene.rotate(p.head, yaw, p.head);
                Scene.rotate(p.tail, yaw, p.tail);
                p.deflect(screen.surface, wide);
                locate(p.head, ox, oy, oz);
                locate(p.tail, ox, oy, oz);
                double[] h = p.head;
                double distance = Math.sqrt(h[0] * h[0] + h[1] * h[1] + h[2] * h[2]);
                p.width *= other.alpha * SoloEffort.ease(distance, 35, 105);
                if (p.width < .05) continue;
                double turn = p.turn - Math.toRadians(yaw);
                BlockPlanet.cube(h, p.width, turn, p.turn * .61, p.heavy ? Blocks.stone : Blocks.cobblestone,
                        0, 0xFFE2C7, p.heat);
                if (p.heavy) {
                    // Duas faces presas no mesmo eixo formam uma placa irregular que gira inteira.
                    double dx = p.width * Math.cos(turn), dz = -p.width * Math.sin(turn);
                    for (int side = -1; side <= 1; side += 2) {
                        chip[0] = h[0] + side * .65 * dx;
                        chip[1] = h[1];
                        chip[2] = h[2] + side * .65 * dz;
                        BlockPlanet.cube(chip, p.width * (side < 0 ? .76 : .53), turn, p.turn * .61,
                                Blocks.cobblestone, 0, 0xC8A28E, p.heat * .65);
                    }
                }
            }
            Tessellator tess = Tessellator.instance;
            tess.draw();
            additive();
            tess.startDrawingQuads();
            for (PlanetFragments.Piece p : fragments.pieces) {
                if (p == null || p.width < .05 || p.heat < .02) continue;
                trail(tess, p.head, p.tail, p.width, p.heat);
            }
            tess.draw();
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static void locate(double[] point, double ox, double oy, double oz) {
        point[0] += ox;
        point[1] += oy;
        point[2] += oz;
    }

    /** Fita afilada na direção da velocidade projetada, sem criar listas de vértices. */
    private static void trail(Tessellator tess, double[] h, double[] t, double width, double heat) {
        double x = h[1] * t[2] - h[2] * t[1], y = h[2] * t[0] - h[0] * t[2], z = h[0] * t[1] - h[1] * t[0];
        double length = Math.sqrt(x * x + y * y + z * z);
        if (length < .001) return;
        for (int i = 0; i < 2; i++) {
            double w = width * (i == 0 ? .92 : .38) / length;
            int color = i == 0 ? 0xFF581B : 0xFFDE8A;
            tess.setColorRGBA_I(color, (int) (heat * (i == 0 ? 140 : 215)));
            tess.addVertex(h[0] - w * x, h[1] - w * y, h[2] - w * z);
            tess.addVertex(h[0] + w * x, h[1] + w * y, h[2] + w * z);
            tess.setColorRGBA_I(color, 0);
            w *= .14;
            tess.addVertex(t[0] + w * x, t[1] + w * y, t[2] + w * z);
            tess.addVertex(t[0] - w * x, t[1] - w * y, t[2] - w * z);
        }
    }

    private static final net.minecraft.block.Block[] CRUST = { Blocks.grass, Blocks.dirt, Blocks.stone, Blocks.grass,
            Blocks.cobblestone, Blocks.log, Blocks.leaves, Blocks.dirt, Blocks.stone };
    private static final int[] CRUST_TINT = { 0x91C95A, 0xFFFFFF, 0xFFFFFF, 0x6DB84A, 0xFFFFFF, 0xFFFFFF, 0x58B233, 0xFFFFFF, 0xFFFFFF };
    private static final int RUBBLE = 64;

    /** Pedaços do planeta que se soltam, caem em brasa e se quebram no escudo (ou na arena, antes dele). */
    private void rubble(Minecraft mc, Scene scene, double time, double anim, Effort.View effort, double ox, double oy,
            double oz, float yaw) {
        if (scene.sustain >= 0 && !blocks.ready() || blockWorld(scene, time) == null) return;
        if (cuts != null && (cuts.landed(time) != null || other.get(Channel.BURST) > 0)) return;
        double crack = other.get(Channel.CRACK), radius = other.scale * 1.01;
        int count = (int) (RUBBLE * Math.min(1, (crack - 0.12 + 0.4 * effort.danger) * 2.4));
        if (count <= 0) return;
        double[] centre = new double[3], floor = { 0, 0, 0 };
        Scene.rotate(other.pos, yaw, centre);
        double dome = 0, wide = 0;
        for (Scene.Actor a : scene.actors) {
            if (a.type != Scene.ActorType.WARD || a.meta == 1 || !a.sample(time, key)) continue;
            Scene.rotate(key.pos, yaw, floor);
            if (key.open > 0.7 && key.alpha > 0.4) {
                if (a.meta == WORLD_WARD) wide = key.scale;
                else dome = key.scale + 0.6;
            }
            // O planeta já foi embora: nada mais cai aqui.
            if (scene.sustain >= 0 && time > scene.sustain && key.alpha < 0.95) return;
        }
        centre[1] += scene.sustain >= 0 && time >= scene.sustain ? screen.surface.shift() : 0;
        List<double[]> trails = new ArrayList<double[]>();
        Friends.Friend gunner = wide > 0 ? FriendSpells.clearing(effort) : null;
        double[] muzzle = null;
        List<double[]> shots = new ArrayList<double[]>();
        if (gunner != null) {
            effort.cast.pose(gunner, scene, time, effort.partial, anim, friendPose);
            spells.place(wide, ox, oy, oz, yaw, anim, 1);
            muzzle = spells.palm(gunner, friendPose, true);
        }
        BlockPlanet.cubes(mc);
        for (int i = 0; i < count; i++) {
            double clock = anim / (34 + i % 7 * 5) + i * 0.618034, beat = Math.floor(clock), u = clock - beat;
            Random random = new Random((long) beat * 7919L + i * 104729L);
            double angle = 0.05 + 0.40 * Math.sqrt(random.nextDouble()), round = random.nextDouble() * TWO_PI;
            double[] start = { centre[0] + radius * Math.sin(angle) * Math.cos(round), centre[1] - radius * Math.cos(angle),
                    centre[2] + radius * Math.sin(angle) * Math.sin(round) };
            double[] end = new double[3];
            if (dome > 0) {
                double[] way = new double[3];
                double far = 0;
                for (int n = 0; n < 3; n++) far += (way[n] = start[n] - floor[n]) * way[n];
                far = Math.sqrt(far);
                for (int n = 0; n < 3; n++) end[n] = floor[n] + way[n] / far * dome;
            } else {
                double spread = 10 + 34 * random.nextDouble();
                end[0] = floor[0] + spread * Math.cos(round);
                end[2] = floor[2] + spread * Math.sin(round);
            }
            int kind = random.nextInt(CRUST.length);
            if (wide > 0) {
                slide(random, i, u, crack, wide, floor, anim, CRUST[kind], CRUST_TINT[kind], trails, ox, oy, oz,
                        muzzle == null ? null : shots);
                continue;
            }
            double size = 1.3 + 5 * random.nextDouble() * random.nextDouble(), spin = random.nextDouble() * 0.5 - 0.25;
            double fall = u / 0.8, heat = Math.max(0, Math.min(1, crack * 2 - 0.4)) * Math.min(1, fall * 1.4);
            double[] at = new double[3];
            if (fall < 1) {
                double s = fall * fall;
                for (int n = 0; n < 3; n++) at[n] = start[n] + (end[n] - start[n]) * s;
                double[] here = seen(at, ox, oy, oz);
                BlockPlanet.cube(here, size, anim * spin + i, anim * spin * 0.7, CRUST[kind], 0, CRUST_TINT[kind], heat * 0.7);
                double[] back = new double[3];
                double tail = Math.max(0, s - 0.10 - 0.12 * fall);
                for (int n = 0; n < 3; n++) back[n] = start[n] + (end[n] - start[n]) * tail;
                back = seen(back, ox, oy, oz);
                trails.add(new double[] { here[0], here[1], here[2], back[0], back[1], back[2], size, heat, 0 });
            } else {
                double b = (fall - 1) / 0.25;
                for (int bit = 0; bit < 8; bit++) {
                    double turn = TWO_PI * bit / 8 + round, out = size * (0.6 + 4.2 * b) * (0.6 + 0.6 * random.nextDouble());
                    at[0] = end[0] + Math.cos(turn) * out;
                    at[1] = end[1] + size * (0.4 + 5 * b - 7 * b * b) * (0.5 + random.nextDouble());
                    at[2] = end[2] + Math.sin(turn) * out;
                    BlockPlanet.cube(seen(at, ox, oy, oz), size * 0.36 * (1 - b), turn + anim * 0.4, anim * 0.3, CRUST[kind], 0,
                            CRUST_TINT[kind], heat * (1 - b));
                }
                double[] here = seen(end, ox, oy, oz);
                trails.add(new double[] { here[0], here[1], here[2], 0, 0, 0, size, heat, 1 - b });
            }
        }
        Tessellator.instance.draw();
        additive();
        boolean windy = gunner != null && gunner.role == FriendRole.AIR;
        for (double[] s : shots) {
            double[] hit = { s[0], s[1], s[2] };
            star(hit, s[3] * (2 + 7 * s[4]), windy ? 0xBFFFE9 : 0xFFE070, (int) (230 * (1 - s[4])));
            star(hit, s[3] * 2, 0xFFFFFF, (int) (255 * (1 - s[4]) * (1 - s[4])));
            if (s[4] > 0.45) continue;
            if (windy) crescent(muzzle, hit, s[4] / 0.45, anim);
            else FriendSpells.bolt(muzzle, hit, 0.12, 1.2, 240 * (1 - s[4]), (long) (anim / 2) * 31 + (long) s[5]);
        }
        for (double[] t : trails) {
            double[] here = { t[0], t[1], t[2] };
            if (t[8] > 0) {
                star(here, t[6] * (2.6 - 0.9 * t[8]), dome > 0 ? 0x6FD0FF : 0xFF8A3A, (int) (235 * t[8]));
                star(here, t[6] * 1.5, 0xFFFFFF, (int) (235 * t[8] * t[8]));
            } else if (t[7] > 0.02) {
                double[][] line = new double[7][3];
                for (int k = 0; k < 7; k++) for (int n = 0; n < 3; n++) line[k][n] = t[n] + (t[n + 3] - t[n]) * k / 6;
                ribbon(line, t[6] * 0.75, 0xFF6A1E, 170 * t[7], anim, 0, false);
                ribbon(line, t[6] * 0.3, 0xFFD890, 210 * t[7], anim, 0, false);
                star(here, t[6] * 1.7, 0xFF7A2A, (int) (120 * t[7]));
            }
        }
        GL11.glDepthMask(true);
    }

    /** Uma lâmina de vento a caminho do pedaço que ela corta. */
    private static void crescent(double[] from, double[] to, double u, double anim) {
        double[] middle = new double[3], across = new double[3];
        for (int n = 0; n < 3; n++) middle[n] = from[n] + (to[n] - from[n]) * u;
        across[0] = -(to[2] - from[2]);
        across[2] = to[0] - from[0];
        double flat = Math.max(1e-6, Math.sqrt(across[0] * across[0] + across[2] * across[2])), size = 1 + 4 * u;
        double[][] line = new double[17][3];
        for (int i = 0; i <= 16; i++) {
            double a = Math.PI * i / 16, c = Math.cos(a) * size, s = Math.sin(a) * size * 0.5;
            for (int n = 0; n < 3; n++) line[i][n] = middle[n] + across[n] / flat * c + (n == 1 ? s : 0);
        }
        ribbon(line, 1.1, 0x8FFFE0, 150, anim, 0, false);
        ribbon(line, 0.4, 0xFFFFFF, 240, anim, 0, false);
    }

    /** Um pedaço em brasa que cai na tela, escorre por cima dela e se apaga perto da beirada. */
    private void slide(Random random, int i, double u, double crack, double wide, double[] floor, double anim,
            net.minecraft.block.Block block, int tint, List<double[]> trails, double ox, double oy, double oz, List<double[]> shots) {
        double round = random.nextDouble() * TWO_PI, near = 14 + 90 * random.nextDouble(), size = 1.2 + 4 * random.nextDouble() * random.nextDouble();
        double spin = random.nextDouble() * 0.4 - 0.2, heat = Math.min(1, 0.45 + crack) * (1 - 0.5 * u);
        double[][] spots = new double[2][];
        for (int n = 0; n < 2; n++) {
            double v = Math.max(0, u - 0.09 * n), far = near + 75 * v * v;
            double x = floor[0] + screen.surface.x() + Math.cos(round) * far, z = floor[2] + screen.surface.z() + Math.sin(round) * far;
            double y = floor[1] + screen.height(wide, x - floor[0], z - floor[2]) + size * 0.6;
            double drop = Math.max(0, 1 - v / 0.22);
            spots[n] = seen(new double[] { x, y + 11 * (1 - (1 - drop) * (1 - drop)), z }, ox, oy, oz);
        }
        double[] here = spots[0], back = spots[1];
        // Quem limpa o céu acerta quase todos antes de eles escorrerem.
        double fated = 0.16 + 0.3 * random.nextDouble();
        if (shots != null && i % 6 != 0 && u > fated) {
            double b = (u - fated) / 0.16;
            if (b >= 1) return;
            for (int bit = 0; bit < 7; bit++) {
                double a = bit * 0.9 + round, out = size * (0.4 + 4 * b);
                BlockPlanet.cube(new double[] { here[0] + Math.cos(a) * out, here[1] + size * (0.3 + 3 * b - 4 * b * b) * (0.4 + random.nextDouble()),
                        here[2] + Math.sin(a) * out }, size * 0.34 * (1 - b), a + anim * 0.4, anim * 0.3, block, 0, tint, heat * (1 - b));
            }
            shots.add(new double[] { here[0], here[1], here[2], size, b, i });
            return;
        }
        size *= Math.min(1, Math.min(u * 10, (1 - u) * 5));
        BlockPlanet.cube(here, size, anim * spin + i, anim * spin * 0.7, block, 0, tint, heat * 0.8);
        trails.add(new double[] { here[0], here[1], here[2], back[0], back[1], back[2], size, heat, 0 });
    }

    private static double[] seen(double[] at, double ox, double oy, double oz) {
        return new double[] { at[0] + ox, at[1] + oy, at[2] + oz };
    }

    /** O mundo é tão grande que puxa a arena: pedras do chão sobem em volta de quem está embaixo dele. */
    private void lifted(Minecraft mc, Scene scene, double time, double anim, double ox, double oy, double oz,
            float yaw, Effort.View effort) {
        if (scene.sustain < 0 || blockWorld(scene, time) == null) return;
        double force = Math.min(1, (other.get(Channel.BLOCKS) - 0.5) * 2), high = 24, wide = 0;
        double[] middle = { 0, 0, 0 };
        for (Scene.Actor a : scene.actors) {
            if (a.type != Scene.ActorType.WARD || a.meta == 1) continue;
            Scene.rotate(a.keys.get(0).pos, yaw, middle);
            high = a.meta == WORLD_WARD ? 34 : a.keys.get(0).scale;
            if (a.meta == WORLD_WARD) wide = a.keys.get(0).scale;
            if (a.sample(time, key) && time > scene.sustain) force *= Math.max(0, key.alpha * 2 - 1);
        }
        if (force <= 0.01) return;
        BlockPlanet.cubes(mc);
        if (wide > 0 && time >= scene.sustain && scene.stand != null && effort.friends.isEmpty()
                && !outside(ox, oy, oz)) {
            double released = time - scene.sustain;
            double strength = soloEnergy(scene, time, anim, effort);
            // Compartilha o lote dos blocos distantes e não abre nenhuma entidade de partícula.
            if (strength > .02) for (int i = 0; i < 12; i++) {
                SoloEffort.shard(chip, i, anim, strength, released);
                placeLocal(chip, scene.stand, ox, oy, oz, yaw);
                double distance = Math.sqrt(chip[0] * chip[0] + chip[1] * chip[1] + chip[2] * chip[2]);
                double size = (.045 + .018 * (i % 4)) * strength * FriendSpells.ramp(distance, .7, 1.5);
                if (size > .002) BlockPlanet.cube(chip, size, anim * .09 + i, anim * .06,
                        i % 3 == 0 ? Blocks.end_stone : Blocks.obsidian, 0, 0xA9D9FF, .12 * strength);
            }
        }
        for (int i = 0; i < 34; i++) {
            double clock = anim / (80 + i % 6 * 16) + i * 0.618034, beat = Math.floor(clock), u = clock - beat;
            Random random = new Random((long) beat * 6131L + i * 15485863L);
            double round = random.nextDouble() * TWO_PI, far = 5 + (high - 7) * Math.sqrt(random.nextDouble());
            // Até quase encostar no escudo.
            double top = Math.sqrt(Math.max(1, high * high - far * far)) * 0.9;
            if (wide > 0) top = Math.min(26, screen.height(wide, far * Math.cos(round), far * Math.sin(round)) - 1);
            double up = -0.4 + top * u * u;
            double size = (0.2 + 0.5 * random.nextDouble()) * force * Math.min(1, Math.min(u * 8, (1 - u) * 6));
            double[] at = { middle[0] + far * Math.cos(round) + ox, middle[1] + up + oy, middle[2] + far * Math.sin(round) + oz };
            // Perto da câmera ela encolhe, para não tapar quem está em cena.
            size *= FriendSpells.ramp(Math.sqrt(at[0] * at[0] + at[1] * at[1] + at[2] * at[2]), 1.5, 6);
            BlockPlanet.cube(at, size, anim * 0.03 + i, anim * 0.021, i % 3 == 0 ? Blocks.end_stone : Blocks.obsidian, 0, 0xFFFFFF, 0);
        }
        Tessellator.instance.draw();
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
    }

    private void colossus(Scene scene, double time, double anim, float yaw, double wave) {
        OrathionDirection.sample(frame, scene, key, time, anim, wave);
        // O mundo vivo sai da órbita quando a cena tem o dela.
        frame.ownSky = true;
        frame.orbit = OrathionSky.orbit();
        frame.pulledPlanet = -1;
        for (Scene.Actor a : scene.actors) {
            if (a.type == Scene.ActorType.PLANET && a.meta == 0) frame.pulledPlanet = 0;
        }
        GL11.glPushMatrix();
        GL11.glTranslated(offset[0], offset[1], offset[2]);
        // A frente do modelo é +z; o yaw 0 do ator olha para a frente da cena.
        GL11.glRotated(-(yaw + key.yaw), 0, 1, 0);
        GL11.glScaled(key.scale, key.scale, key.scale);
        OrathionBody.draw(frame);
        if (frame.grip > .05F && frame.offer < 1 && frame.pulledPlanet == 0) copy(scene, time, anim);
        GL11.glPopMatrix();
    }

    /** A cópia do planeta entre as mãos dele: o que ele faz com ela, as mãos de mana fazem com o mundo de verdade. */
    private void copy(Scene scene, double time, double anim) {
        double u = OrathionRig.BLOCKS_PER_UNIT, crack = 0;
        for (Scene.Actor a : scene.actors) {
            if (a.type != Scene.ActorType.PLANET || a.meta != 0) continue;
            if (!a.sample(time, other)) return;
            crack = other.get(Channel.CRACK);
        }
        double[] at = origins.compute(frame).ball;
        originsReady = false;
        double[] centre = { at[0] * u, at[1] * u, at[2] * u };
        GL11.glPushMatrix();
        GL11.glTranslated(centre[0], centre[1], centre[2]);
        float shown = Math.min(1, frame.grip * 1.4F) * frame.alpha * (1 - frame.offer);
        glow(OrathionRig.BALL * u * 1.5, 0x8FD8FF, (int) (110 * shown));
        OrathionBody.drawPlanet(0, OrathionRig.BALL * u * .94, (float) Math.min(1, crack * 1.3), anim, shown);
        GL11.glPopMatrix();
    }

    /**
     * A mana dele: feixes que saem das palmas, prendem o planeta e o arrastam. {@code open} é
     * o alcance e o {@code meta} do ator diz qual planeta. Os outros mundos, que ele já comeu,
     * recebem a mana de volta direto do peito.
     */
    private void strands(Scene scene, Scene.Actor actor, double time, double anim, Effort.View effort, double ox,
            double oy, double oz, float yaw) {
        if (actor.meta == GATHER) {
            gather(scene, time, anim, ox, oy, oz, yaw);
            return;
        }
        double reach = key.open, alpha = key.alpha;
        double[] world = new double[3], centre = null;
        double radius = 0;
        for (Scene.Actor a : scene.actors) {
            if (a.type != Scene.ActorType.PLANET || a.meta != actor.meta || !a.sample(time, other)) continue;
            Scene.rotate(other.pos, yaw, world);
            centre = new double[] { world[0] + ox, world[1] + oy, world[2] + oz };
            if (actor.meta == 0 && scene.sustain >= 0 && time >= scene.sustain) centre[1] += screen.surface.shift();
            radius = other.scale;
            break;
        }
        if (centre == null) return;
        if (actor.meta != 0 && !present(scene, Scene.ActorType.COLOSSUS, time)) {
            // Ele já fugiu: a mana volta do mundo que ele jogou.
            for (Scene.Actor a : scene.actors) {
                if (a.type != Scene.ActorType.PLANET || a.meta != 0 || !place(a, time, ox, oy, oz, yaw)) continue;
                double[] from = offset.clone();
                additive();
                for (int i = 0; i < 6; i++) strand(from, centre, radius, i, reach, alpha, anim);
                coils(centre, radius, reach, alpha, anim);
                return;
            }
            return;
        }
        for (Scene.Actor a : scene.actors) {
            if (a.type != Scene.ActorType.COLOSSUS || !a.sample(time, key)) continue;
            // Depois da fuga, os braços que ele deu continuam no planeta, sem ele e sem os feixes.
            boolean here = place(a, time, ox, oy, oz, yaw) && key.alpha > .01;
            if (!here && (actor.meta != 0 || key.get(Channel.GRIP) <= .02)) continue;
            double presence = Math.min(1, key.alpha);
            // Todos os feixes do quadro saem do primeiro colosso visível.
            if (!originsReady) {
                OrathionDirection.sample(frame, scene, key, time, anim, effort.wave(scene, time, anim));
                origins.compute(frame);
                originsReady = true;
            }
            double turn = Math.toRadians(yaw + key.yaw), sin = Math.sin(turn), cos = Math.cos(turn);
            additive();
            boolean giving = actor.meta != 0, holding = !giving && frame.grip > .02;
            double[][] wrists = new double[2][];
            if (holding) {
                double form = Math.max(0, Math.min(1, reach * 1.6 - .6)) * alpha * Math.min(1, frame.grip * 1.5);
                manaHands(centre, radius, key.scale, yaw + key.yaw, form, anim, wrists);
                additive();
            }
            for (int arm = 0; here && arm < (giving ? 1 : 4); arm++) {
                double[] palm = giving ? OrathionRig.apply(origins.body[OrathionRig.CHEST], CORE) : origins.burning(arm, arm < 2 ? frame.offer : frame.offerBack);
                double scale = key.scale * OrathionRig.BLOCKS_PER_UNIT;
                double px = palm[0] * scale, pz = palm[2] * scale;
                double[] from = { offset[0] + px * cos - pz * sin, offset[1] + palm[1] * scale,
                        offset[2] + px * sin + pz * cos };
                double pulse = 1 + 0.2 * Math.sin(anim * 0.9 + arm);
                star(from, 9 * pulse, 0xC77DFF, (int) (200 * alpha * presence));
                star(from, 3.6 * pulse, 0xFFFFFF, (int) (255 * alpha * presence));
                if (holding && arm < 2) for (int i = 0; i < 4; i++) strand(from, wrists[arm], radius * .16, arm * 6 + i, reach, alpha * presence, anim);
                else for (int i = 0; i < (holding ? 3 : 6); i++) strand(from, centre, radius, arm * 6 + i, reach, alpha * presence, anim);
            }
            coils(centre, radius, reach, holding ? alpha * .35 : alpha, anim);
            return;
        }
    }

    /** Se um ator desse tipo já entrou em cena neste tick. */
    private static boolean present(Scene scene, Scene.ActorType type, double time) {
        for (Scene.Actor a : scene.actors) if (a.type == type && a.keys.get(0).t <= time) return true;
        return false;
    }

    /** As mãos dele, do tamanho do planeta: a mesma pose em volta da cópia, ampliada em volta do mundo de verdade. */
    private void manaHands(double[] centre, double radius, double size, double turn, double alpha, double anim, double[][] wrists) {
        double unit = OrathionRig.BLOCKS_PER_UNIT, grow = radius / (OrathionRig.BALL * unit);
        double a = Math.toRadians(turn), sin = Math.sin(a), cos = Math.cos(a);
        for (int arm = 0; arm < 2; arm++) {
            double[] w = OrathionRig.apply(origins.arms[arm][OrathionRig.HAND], new double[] { 0, 6.7, 0 });
            double x = (w[0] - origins.ball[0]) * unit * grow, z = (w[2] - origins.ball[2]) * unit * grow;
            wrists[arm] = new double[] { centre[0] + x * cos - z * sin, centre[1] + (w[1] - origins.ball[1]) * unit * grow, centre[2] + x * sin + z * cos };
        }
        if (alpha <= .01) return;
        GL11.glPushMatrix();
        GL11.glTranslated(centre[0], centre[1], centre[2]);
        GL11.glRotated(-turn, 0, 1, 0);
        GL11.glScaled(grow, grow, grow);
        GL11.glTranslated(-origins.ball[0] * unit, -origins.ball[1] * unit, -origins.ball[2] * unit);
        for (int arm = 0; arm < 2; arm++) OrathionBody.drawManaHand(origins, arm, anim, (float) alpha, .6F * frame.offer + .4F * frame.offerBack);
        GL11.glPopMatrix();
        double dig = Math.max(0, frame.squeeze) * alpha;
        if (dig <= .02) return;
        // Onde cada dedo entra, a crosta acende e solta brasas.
        additive();
        for (int arm = 0; arm < 2; arm++) {
            for (int finger = 0; finger < 4; finger++) {
                double[] tip = OrathionRig.apply(origins.arms[arm][OrathionRig.FINGERS + 3 * finger + 2],
                        new double[] { (-.33 + finger * .22) * 1.45, 6.7 + 1.9 * 1.45, 0 });
                double dx = tip[0] - origins.ball[0], dy = tip[1] - origins.ball[1], dz = tip[2] - origins.ball[2];
                double far = Math.max(1e-6, Math.sqrt(dx * dx + dy * dy + dz * dz));
                double ox = (dx * cos - dz * sin) / far, oy = dy / far, oz = (dx * sin + dz * cos) / far;
                double[] at = { centre[0] + ox * radius * 1.02, centre[1] + oy * radius * 1.02, centre[2] + oz * radius * 1.02 };
                star(at, radius * .20, 0xFF6A1E, (int) (170 * dig));
                star(at, radius * .07, 0xFFE9B0, (int) (230 * dig));
                for (int n = 0; n < 5; n++) {
                    double clock = anim * .035 + n * .2 + finger * .13 + arm * .07, u = clock - Math.floor(clock), seed = Math.floor(clock) * 2.4 + n * 5.1 + finger * 1.7 + arm;
                    double go = radius * (.05 + .75 * u), fan = radius * .5 * u;
                    double[] chip = { at[0] + ox * go + Math.sin(seed) * fan, at[1] + oy * go + Math.cos(seed * 1.3) * fan, at[2] + oz * go + Math.sin(seed * 1.9) * fan };
                    star(chip, radius * .035 * (1 - .5 * u), n % 2 == 0 ? 0xFF9A3C : 0xFFD9A0, (int) (230 * dig * (1 - u)));
                }
            }
        }
    }

    /** O ar que o planeta comprime ao cair: uma capa de fogo na barriga dele, com línguas que sobem pelos lados. */
    private static void blaze(double[] centre, double radius, double heat, double anim) {
        additive();
        // O lado de dia do planeta já é claro: somar luz só o deixaria branco. A capa cobre, e as línguas somam.
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        int round = 48, rings = 12;
        Tessellator tess = Tessellator.instance;
        for (int i = 0; i < rings; i++) {
            tess.startDrawing(GL11.GL_TRIANGLE_STRIP);
            for (int k = 0; k <= round; k++) {
                double a = TWO_PI * k / round;
                for (int e = 0; e < 2; e++) {
                    double v = (i + e) / (double) rings, polar = v * 1.75;
                    double lick = .5 + .5 * Math.sin(a * 7 + anim * .21 + 2.4 * Math.sin(a * 3 - anim * .13)), r = radius * (1.05 + .015 * lick + .16 * v * v);
                    double light = Math.pow(v, .8) * (1 - v) * 3.2 * (.35 + .65 * lick);
                    tess.setColorRGBA_I(blend(0xFFA43C, 0xE8280A, v * 1.4), (int) Math.min(200, 210 * heat * light));
                    tess.addVertex(centre[0] + Math.sin(polar) * Math.cos(a) * r, centre[1] - Math.cos(polar) * r, centre[2] + Math.sin(polar) * Math.sin(a) * r);
                }
            }
            tess.draw();
        }
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        for (int k = 0; k < 30; k++) {
            double clock = anim * .05 + k * .618, u = clock - Math.floor(clock), a = k * 2.39996 + Math.floor(clock) * .7;
            double[][] line = new double[13][];
            for (int i = 0; i < line.length; i++) {
                double v = .25 + .5 * u + .75 * i / 12., polar = v * 1.7, r = radius * (1.06 + .2 * v * v);
                double s = a + .06 * Math.sin(i * .8 + anim * .2);
                line[i] = new double[] { centre[0] + Math.sin(polar) * Math.cos(s) * r, centre[1] - Math.cos(polar) * r, centre[2] + Math.sin(polar) * Math.sin(s) * r };
            }
            ribbon(line, radius * .03, k % 3 == 0 ? 0xFFE0A0 : 0xFF6A18, 170 * heat * Math.sin(Math.PI * u), anim, k, true);
        }
        GL11.glDepthMask(true);
    }

    /** strands: em vez de sair dele, a mana de todos os planetas em órbita corre para o ponto do ator. */
    private static final int GATHER = 9;

    private void gather(Scene scene, double time, double anim, double ox, double oy, double oz, float yaw) {
        double reach = key.open, alpha = key.alpha, orbit = OrathionSky.orbit();
        double[] core = offset.clone();
        for (Scene.Actor a : scene.actors) {
            if (a.type != Scene.ActorType.COLOSSUS || !place(a, time, ox, oy, oz, yaw)) continue;
            double turn = Math.toRadians(yaw + key.yaw), sin = Math.sin(turn), cos = Math.cos(turn), scale = key.scale * OrathionRig.BLOCKS_PER_UNIT;
            additive();
            for (int i = 0; i < OrathionRig.PLANETS.length; i++) {
                double[] p = OrathionRig.planet(i, orbit);
                double px = p[0] * scale, pz = p[2] * scale;
                double[] world = { offset[0] + px * cos - pz * sin, offset[1] + p[1] * scale, offset[2] + px * sin + pz * cos };
                // Um depois do outro: o céu se apaga aos poucos na direção dele.
                double own = Math.max(0, Math.min(1, reach * 1.8 - i * .08));
                if (own <= 0) continue;
                star(world, p[3] * scale * 2.4 * own, STRAND_COLORS[i % STRAND_COLORS.length], (int) (120 * alpha * own));
                for (int n = 0; n < 2; n++) strand(world, core, 3, i * 2 + n, own, alpha * .85, anim);
            }
            return;
        }
    }

    private void strand(double[] from, double[] centre, double radius, int index, double reach, double alpha,
            double anim) {
        double[] out = new double[3], to = new double[3], bend = new double[3];
        double distance = 0;
        for (int n = 0; n < 3; n++) {
            out[n] = from[n] - centre[n];
            distance += out[n] * out[n];
        }
        distance = Math.sqrt(distance);
        double a = index * 2.39996 + anim * 0.012, spread = 0.55 + 0.35 * Math.sin(index * 1.7);
        // Um ponto na metade do planeta virada para a mão.
        double[] side = perpendicular(out, distance, a);
        double size = 0;
        for (int n = 0; n < 3; n++) {
            to[n] = out[n] / distance + side[n] * spread;
            size += to[n] * to[n];
        }
        size = Math.sqrt(size);
        double sway = distance * (0.13 + 0.07 * Math.sin(index * 3.1)), wave = Math.sin(anim * 0.13 + index);
        for (int n = 0; n < 3; n++) {
            to[n] = centre[n] + to[n] / size * radius * 1.01;
            bend[n] = (from[n] + to[n]) / 2 + side[n] * sway * (1 + 0.3 * wave);
        }
        bend[1] += distance * 0.12;
        double[][] line = new double[STRAND_STEPS + 1][];
        for (int i = 0; i <= STRAND_STEPS; i++) {
            double s = Math.min(1, reach * 1.05) * i / STRAND_STEPS;
            line[i] = new double[3];
            for (int n = 0; n < 3; n++) {
                line[i][n] = (1 - s) * (1 - s) * from[n] + 2 * (1 - s) * s * bend[n] + s * s * to[n];
            }
        }
        int color = STRAND_COLORS[index % STRAND_COLORS.length];
        double thick = 0.55 + 0.35 * (index % 3);
        ribbon(line, thick * 3.4, color, 60 * alpha, anim, index, false);
        ribbon(line, thick, color, 235 * alpha, anim, index, true);
    }

    /** Laços de mana em volta do planeta preso. */
    private void coils(double[] centre, double radius, double reach, double alpha, double anim) {
        double hold = Math.max(0, Math.min(1, reach * 4 - 3));
        if (hold <= 0) return;
        for (int coil = 0; coil < 7; coil++) {
            double tilt = coil * 0.9 + 0.3, spin = anim * (0.02 + 0.004 * coil) * (coil % 2 == 0 ? 1 : -1);
            double ct = Math.cos(tilt), st = Math.sin(tilt), r = radius * (1.03 + 0.012 * coil);
            double[][] line = new double[65][];
            for (int i = 0; i <= 64; i++) {
                double a = spin + hold * TWO_PI * 0.72 * i / 64;
                double cx = Math.cos(a) * r, cy = Math.sin(a) * r * st, cz = Math.sin(a) * r * ct;
                line[i] = new double[] { centre[0] + cx, centre[1] + cy, centre[2] + cz };
            }
            int color = STRAND_COLORS[(coil + 1) % STRAND_COLORS.length];
            ribbon(line, radius * 0.035, color, 60 * alpha * hold, anim, coil, false);
            ribbon(line, radius * 0.009, color, 230 * alpha * hold, anim, coil, true);
        }
    }

    private static double[] perpendicular(double[] v, double length, double angle) {
        double x = v[0] / length, y = v[1] / length, z = v[2] / length;
        double ux, uy, uz;
        if (Math.abs(y) < 0.95) {
            double flat = Math.sqrt(x * x + z * z);
            ux = z / flat;
            uy = 0;
            uz = -x / flat;
        } else {
            double flat = Math.sqrt(y * y + z * z);
            ux = 0;
            uy = -z / flat;
            uz = y / flat;
        }
        double wx = y * uz - z * uy, wy = z * ux - x * uz, wz = x * uy - y * ux;
        double c = Math.cos(angle), s = Math.sin(angle);
        return new double[] { ux * c + wx * s, uy * c + wy * s, uz * c + wz * s };
    }

    // ---------------------------------------------------------------- entre os blocos

    /** Chamar em RenderWorldLastEvent, depois dos outros atores. */
    void near(Minecraft mc, Scene scene, double time, double anim, Effort.View effort, Entity subject, float partial,
            double x, double y, double z, float yaw) {
        double ox = x - RenderManager.renderPosX, oy = y - RenderManager.renderPosY, oz = z - RenderManager.renderPosZ;
        if (worldWard(scene) != null) press(scene, time, anim, effort, yaw);
        for (Scene.Actor actor : scene.actors) {
            if (actor.type == Scene.ActorType.TEAR && place(actor, time, ox, oy, oz, yaw)) tear(actor, anim, yaw);
        }
        hands(scene, 0, time, anim, ox, oy, oz, yaw);
        lifted(mc, scene, time, anim, ox, oy, oz, yaw, effort);
        if (scene.sustain >= 0 && time >= scene.sustain && scene.stand != null && effort.friends.isEmpty()
                && !outside(ox, oy, oz) && worldWard(scene) != null) {
            streams(scene, time, anim, effort, ox, oy, oz, yaw);
        }
        if (scene.sustain >= 0 && scene.stand != null && time >= scene.sustain && time < scene.sustain + 9
                && effort.friends.isEmpty()) {
            fissures(scene, time, anim, effort, ox, oy, oz, yaw);
        }
        for (Scene.Actor actor : scene.actors) {
            if (!actor.type.placed() || actor.type.beyond() || !owns(actor.type)
                    || !place(actor, time, ox, oy, oz, yaw)) continue;
            if (actor.type == Scene.ActorType.WARD) {
                if (actor.meta == WORLD_WARD) {
                    if (!outside(ox, oy, oz)) {
                        beam(scene, time, anim, effort, ox, oy, oz, yaw);
                        friends(mc, scene, actor, time, anim, effort, ox, oy, oz, yaw);
                    }
                    continue;
                }
                ward(actor, anim, effort);
            }
            else if (actor.type == Scene.ActorType.PAGES) pages(anim);
        }
    }

    private static void placeLocal(double[] p, double[] stand, double ox, double oy, double oz, float yaw) {
        for (int n = 0; n < 3; n++) p[n] += stand[n];
        Scene.rotate(p, yaw, p);
        p[0] += ox;
        p[1] += oy;
        p[2] += oz;
    }

    private static double soloEnergy(Scene scene, double time, double anim, Effort.View effort) {
        double released = time - scene.sustain;
        if (released >= 9 && !SoloEffort.launchScene(scene)) return 0;
        return SoloEffort.energy(anim - time, released, effort.danger, effort.grip, effort.wave(scene, time, anim));
    }

    private void streams(Scene scene, double time, double anim, Effort.View effort, double ox, double oy,
            double oz, float yaw) {
        double strength = soloEnergy(scene, time, anim, effort);
        if (strength < .02 || !PlanetPressure.planted(effort.body(scene, time, anim, pose))) return;
        double age = time - scene.sustain - SoloEffort.LAUNCH;
        double burst = SoloEffort.ease(age, -.8, 1.5);
        soloRig.sample(pose);
        additive();
        if (age >= -3 && age < 4) {
            // O chão responde à extensão das pernas antes da descarga pelas mãos.
            double u = (age + 3) / 7, radius = .32 + 2.7 * u * (2 - u);
            for (int i = 0; i < shock.length; i++) {
                double a = TWO_PI * i / (shock.length - 1);
                double[] q = shock[i];
                q[0] = radius * Math.cos(a);
                q[1] = .035 + .07 * u;
                q[2] = radius * Math.sin(a);
                placeLocal(q, scene.stand, ox, oy, oz, yaw);
            }
            ribbon(shock, .058, 0x87DEFF, 154 * Math.sin(Math.PI * u), anim, 3, true);
        }
        for (int side = 0; side < 2; side++) {
            int offset = side * RigSample.LEFT;
            double[] elbow = soloRig.points[RigSample.ELBOW + offset], palm = soloRig.points[RigSample.HAND + offset];
            for (int i = 0; i < stream.length; i++) {
                SoloEffort.stream(stream[i], elbow, palm, side, i / (stream.length - 1.), anim, strength, burst);
                placeLocal(stream[i], scene.stand, ox, oy, oz, yaw);
            }
            double pulse = .78 + .22 * Math.sin(anim * .54 + side);
            int color = blend(0x62DBFF, 0xFF9956, effort.danger);
            ribbon(stream, .065 + .045 * burst, color, 96 * strength * pulse, anim, side, true);
            ribbon(stream, .016 + .012 * burst, 0xCCF9FF, 205 * strength * pulse, anim, side, true);
        }
        GL11.glDepthMask(true);
    }

    /** Riscos locais nascem nas solas. Sem alterações de blocos ou partículas persistentes. */
    private void fissures(Scene scene, double time, double anim, Effort.View effort, double ox, double oy, double oz, float yaw) {
        double pressure = Math.min(1, .7 * effort.wave(scene, time, anim) + effort.danger
                + .55 * PlanetPressure.slip(effort.grip)) * (1 - FriendSpells.ramp(time - scene.sustain, 0, 9));
        if (pressure < .02 || !PlanetPressure.planted(effort.body(scene, time, anim, pose))) return;
        additive();
        for (int side : new int[]{-1, 1}) {
            double[] foot = side > 0 ? pose.rightFoot.target : pose.leftFoot.target;
            for (int branch = -1; branch <= 1; branch++) {
                double[][] points = new double[6][3];
                for (int i = 0; i < points.length; i++) {
                    double u = i / 5., r = (.22 + 1.16 * pressure) * u;
                    double[] p = points[i];
                    p[0] = scene.stand[0] + foot[0] + side * r;
                    p[1] = scene.stand[1] + .026;
                    p[2] = scene.stand[2] + foot[2] + branch * r + .09 * u * Math.sin(7 * branch + 4 * i);
                    Scene.rotate(p, yaw, p);
                    p[0] += ox;
                    p[1] += oy;
                    p[2] += oz;
                }
                ribbon(points, .045, 0x81DEFF, 220 * pressure, anim, branch, false);
            }
        }
        GL11.glDepthMask(true);
    }

    /** O espaço rasgado: {@code scale} é a meia altura e {@code open} a largura; dentro, o lugar de onde ele olha. */
    private void tear(Scene.Actor actor, double anim, float yaw) {
        double tall = key.scale, wide = tall * 0.62 * key.open + 0.03;
        double[] right = new double[3], ahead = new double[3];
        Scene.rotate(new double[] { 1, 0, 0 }, yaw, right);
        Scene.rotate(new double[] { 0, 0, 1 }, yaw, ahead);
        double[][] rim = new double[EDGE + 1][2];
        for (int i = 0; i <= EDGE; i++) {
            double a = TWO_PI * i / EDGE, shiver = 0.05 * Math.sin(anim * 0.7 + i * 2.3);
            double rough = 1 - (1 - jag[i % EDGE]) * 0.55 + shiver;
            // Pontudo em cima e embaixo, como um corte que foi puxado para os lados.
            rim[i][0] = Math.signum(Math.sin(a)) * Math.pow(Math.abs(Math.sin(a)), 1.7) * wide * rough;
            rim[i][1] = Math.cos(a) * tall * (Math.abs(Math.cos(a)) > 0.98 ? 1.12 : 0.96 + 0.08 * rough);
        }
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDepthMask(true);
        int alpha = (int) (255 * key.alpha);
        Tessellator tess = Tessellator.instance;
        tess.startDrawing(GL11.GL_TRIANGLE_FAN);
        tess.setColorRGBA_I(0x2A0D52, alpha);
        tess.addVertex(offset[0], offset[1], offset[2]);
        tess.setColorRGBA_I(0x07020F, alpha);
        for (double[] p : rim) vertex(tess, right, p[0], p[1]);
        tess.draw();

        additive();
        // Estrelas em profundidades diferentes: andam menos que o corte quando a câmera se move.
        double side = -(offset[0] * right[0] + offset[2] * right[2]), up = -offset[1];
        for (int i = 0; i < stars.length; i++) {
            double[] s = stars[i];
            double deep = 0.25 + 0.6 * s[2];
            double u = wrap(s[0] * tall * 1.4 + side * deep, tall * 1.4), v = wrap(s[1] * tall * 1.2 + up * deep, tall * 1.2);
            double limit = wide * 0.62 * (1 - v * v / (tall * tall));
            if (limit <= 0 || Math.abs(u) > limit) continue;
            double size = (0.03 + 0.05 * (1 - s[2])) * tall * 0.16;
            double light = 0.55 + 0.45 * Math.sin(anim * 0.2 + s[3]);
            double[] at = { offset[0] + right[0] * u - ahead[0] * 0.03, offset[1] + v,
                    offset[2] + right[2] * u - ahead[2] * 0.03 };
            star(at, size * 2.6, i % 4 == 0 ? 0xC77DFF : 0x8FC8FF, (int) (alpha * light));
        }
        // A borda em brasa branca e violeta.
        for (int pass = 0; pass < 3; pass++) {
            double out = pass == 0 ? 0.42 : pass == 1 ? 0.13 : 0.035, in = pass == 0 ? 0.16 : 0.04;
            int color = pass == 0 ? actor.color : pass == 1 ? 0xD9A8FF : 0xFFFFFF;
            double grow = Math.min(1, 0.25 + key.open) * tall * 0.32;
            tess.startDrawing(GL11.GL_QUADS);
            for (int i = 0; i < EDGE; i++) {
                edge(tess, right, ahead, rim[i], rim[i + 1], in * grow, out * grow, color,
                        (int) (alpha * (pass == 0 ? 0.6 : 0.95)));
            }
            tess.draw();
        }
        // Rachaduras que correm da borda para o mundo.
        for (int bolt = 0; bolt < 9; bolt++) {
            int beat = (int) Math.floor(anim / 3 + bolt * 0.37);
            Random random = new Random(beat * 31L + bolt * 977L);
            double[] start = rim[random.nextInt(EDGE)];
            double[][] line = new double[7][];
            double u = start[0], v = start[1], dir = Math.atan2(v / tall, u / Math.max(0.2, wide));
            double step = tall * (0.09 + 0.1 * random.nextDouble()) * (0.4 + 0.6 * key.open);
            for (int i = 0; i < line.length; i++) {
                line[i] = new double[] { offset[0] + right[0] * u, offset[1] + v, offset[2] + right[2] * u };
                dir += (random.nextDouble() - 0.5) * 1.5;
                u += Math.cos(dir) * step;
                v += Math.sin(dir) * step;
            }
            double flick = 1 - (anim / 3 + bolt * 0.37 - beat);
            ribbon(line, tall * 0.022, actor.color, 130 * key.alpha * flick, anim, bolt, false);
            ribbon(line, tall * 0.007, 0xFFFFFF, 255 * key.alpha * flick, anim, bolt, false);
        }
        GL11.glDepthMask(true);
    }

    private static double wrap(double v, double range) {
        double w = (v + range) % (2 * range);
        return (w < 0 ? w + 2 * range : w) - range;
    }

    private void vertex(Tessellator tess, double[] right, double u, double v) {
        tess.addVertex(offset[0] + right[0] * u, offset[1] + v, offset[2] + right[2] * u);
    }

    private void edge(Tessellator tess, double[] right, double[] ahead, double[] a, double[] b, double in, double out,
            int color, int alpha) {
        double[][] ends = { a, b };
        double[][][] quads = new double[2][2][];
        for (int e = 0; e < 2; e++) {
            double u = ends[e][0], v = ends[e][1];
            double nx = u * 2.2, ny = v * 0.35, length = Math.max(1e-6, Math.sqrt(nx * nx + ny * ny));
            quads[e][0] = new double[] { u - nx / length * in, v - ny / length * in };
            quads[e][1] = new double[] { u + nx / length * out, v + ny / length * out };
        }
        for (int half = 0; half < 2; half++) {
            for (int c = 0; c < 4; c++) {
                int e = c == 0 || c == 3 ? 0 : 1;
                boolean middle = c < 2;
                double[] p = middle ? ends[e] : quads[e][half];
                tess.setColorRGBA_I(color, middle ? alpha : 0);
                tess.addVertex(offset[0] + right[0] * p[0] - ahead[0] * 0.05, offset[1] + p[1],
                        offset[2] + right[2] * p[0] - ahead[2] * 0.05);
            }
        }
    }

    /**
     * As mãos deste passe: com {@code meta} {@link #FAR_HAND} a mão é desenhada junto com o céu. O que ainda
     * está do lado de lá não aparece: além do plano do rasgo, ou do ponto do céu partido por onde o braço passa.
     */
    private void hands(Scene scene, int meta, double time, double anim, double ox, double oy, double oz, float yaw) {
        double[] cut = null, ahead = new double[3];
        for (Scene.Actor actor : scene.actors) {
            boolean sky = actor.type == Scene.ActorType.SKYRIFT;
            if (!sky && actor.type != Scene.ActorType.TEAR || !place(actor, time, ox, oy, oz, yaw)) continue;
            cut = offset.clone();
            double[] way = { 0, 0, 1 };
            if (sky) {
                double far = Math.sqrt(key.pos[0] * key.pos[0] + key.pos[1] * key.pos[1] + key.pos[2] * key.pos[2]);
                if (far > 0) way = new double[] { key.pos[0] / far, key.pos[1] / far, key.pos[2] / far };
            }
            Scene.rotate(way, yaw, ahead);
        }
        for (Scene.Actor actor : scene.actors) {
            if (actor.type != Scene.ActorType.HAND || actor.meta != meta || !place(actor, time, ox, oy, oz, yaw)) continue;
            hand(scene, time, cut, ahead, anim, yaw);
        }
    }

    /** Raios do corpo, em blocos: tronco, coxas e canelas. */
    private static final double TRUNK = .24, LIMB = .15;
    /** Onde o quadril fica dentro da mão, em blocos de escala 1 a partir do pulso: ao longo dos nós, para os dedos, fora da palma. */
    private static final double[] SEAT = { 7.2, 10.4, 3.6 };

    /** Até aqui {@code hold} leva a palma ao corpo; daqui até 1 fecha os dedos nele. */
    private static final double REACHED = .4;

    /**
     * O corpo do jogador visto pela mão, para os dedos pararem nele. Com o corpo seguro, a mão vai junto do quadril:
     * muda {@link #offset} pelo quanto {@code hold} manda.
     */
    private double[][] held(Scene scene, double time, double hold, float yaw) {
        if (hold <= 0 || scene.stand == null || !Pose.sample(scene.pose, time, heldPose)) return null;
        heldRig.sample(heldPose);
        double[][] p = heldRig.points;
        int[][] parts = { { RigSample.HIP, RigSample.NECK }, { RigSample.THIGH, RigSample.KNEE }, { RigSample.KNEE, RigSample.FOOT },
                { RigSample.THIGH + RigSample.LEFT, RigSample.KNEE + RigSample.LEFT }, { RigSample.KNEE + RigSample.LEFT, RigSample.FOOT + RigSample.LEFT } };
        double lock = Math.min(1, hold / REACHED);
        lock *= lock * (3 - 2 * lock);
        double[] seat = new double[3], shift = new double[3];
        for (int i = 0; i < 3; i++) seat[i] = SEAT[i] * key.scale;
        turned(seat, true, yaw);
        double[] hip = new double[3];
        for (int i = 0; i < 3; i++) hip[i] = p[RigSample.HIP][i] + scene.stand[i];
        Scene.rotate(hip, yaw, hip = new double[3]);
        double[] wrist = new double[3];
        Scene.rotate(key.pos, yaw, wrist);
        for (int i = 0; i < 3; i++) {
            shift[i] = (hip[i] - seat[i] - wrist[i]) * lock;
            offset[i] += shift[i];
        }
        double unit = 1 / (key.scale * OrathionRig.BLOCKS_PER_UNIT);
        double[][] out = new double[parts.length][7];
        for (int n = 0; n < parts.length; n++) {
            for (int end = 0; end < 2; end++) {
                double[] at = new double[3];
                for (int i = 0; i < 3; i++) at[i] = p[parts[n][end]][i] + scene.stand[i];
                Scene.rotate(at, yaw, at = new double[3]);
                for (int i = 0; i < 3; i++) at[i] -= wrist[i] + shift[i];
                turned(at, false, yaw);
                for (int i = 0; i < 3; i++) out[n][3 * end + i] = at[i] * unit;
            }
            out[n][6] = (n == 0 ? TRUNK : LIMB) * unit;
        }
        return out;
    }

    /** O giro da mão ({@code key}) aplicado a um vetor do mundo, ou desfeito. */
    private void turned(double[] v, boolean out, float yaw) {
        if (out) {
            Pose.rotateY(v, key.get(Channel.ROLL));
            Pose.rotateX(v, key.tilt);
            Pose.rotateY(v, -(yaw + key.yaw));
        } else {
            Pose.rotateY(v, yaw + key.yaw);
            Pose.rotateX(v, -key.tilt);
            Pose.rotateY(v, -key.get(Channel.ROLL));
        }
    }

    private void hand(Scene scene, double time, double[] cut, double[] ahead, double anim, float yaw) {
        double hold = key.get(Channel.HOLD);
        double[][] body = held(scene, time, hold, yaw);
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        try {
            if (cut != null) {
                double pa = -ahead[0], pb = -ahead[1], pc = -ahead[2];
                double pd = ahead[0] * cut[0] + ahead[1] * cut[1] + ahead[2] * cut[2];
                plane.clear();
                plane.put(pa).put(pb).put(pc).put(pd).flip();
                GL11.glClipPlane(GL11.GL_CLIP_PLANE0, plane);
                GL11.glEnable(GL11.GL_CLIP_PLANE0);
                OrathionBody.setClipPlane(pa, pb, pc, pd);
            }
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDepthMask(true);
            GL11.glTranslated(offset[0], offset[1], offset[2]);
            GL11.glRotated(-(yaw + key.yaw), 0, 1, 0);
            // tilt 0: dedos para cima; -90: dedos apontando de volta para o jogador.
            GL11.glRotated(key.tilt, 1, 0, 0);
            GL11.glRotated(key.get(Channel.ROLL), 0, 1, 0);
            GL11.glScaled(key.scale, key.scale, key.scale);
            OrathionBody.drawHand(anim, (float) key.get(Channel.GRIP), (float) key.alpha,
                    Math.max(0, (hold - REACHED) / (1 - REACHED)), body);
            if (key.get(Channel.ARM) > 0) sleeve(key.get(Channel.ARM), anim);
        } finally {
            OrathionBody.clearClipPlane();
            GL11.glDisable(GL11.GL_CLIP_PLANE0);
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }

    /** A manga continua para trás do ombro, até o lugar de onde ele estende o braço. */
    private static void sleeve(double length, double anim) {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        Tessellator tess = Tessellator.instance;
        int sides = 40, rings = 48;
        for (int r = 0; r < rings; r++) {
            tess.startDrawing(GL11.GL_TRIANGLE_STRIP);
            for (int i = 0; i <= sides; i++) {
                for (int k = 0; k < 2; k++) {
                    double v = (r + k) / (double) rings, a = TWO_PI * i / sides, y = SHOULDER_Y - v * length;
                    double radius = SHOULDER_RADIUS * (1 + 0.5 * v) + 0.3 * Math.sin(a * 9 + y * 0.13);
                    double cloud = 0.5 + 0.28 * Math.sin(a * 2 + y * 0.11 + anim * 0.01) + 0.22 * Math.sin(a * 5 - y * 0.07);
                    double facing = 0.55 + 0.45 * Math.cos(a - 0.7);
                    tess.setColorOpaque_I(blend(blend(0x120530, 0x5A22B8, cloud), 0x8A5CFF, facing * cloud - 0.35));
                    tess.addVertex(radius * Math.sin(a), y, radius * Math.cos(a));
                }
            }
            tess.draw();
        }
        // Uma argola de ouro esconde a emenda, e outras se repetem até o céu.
        for (double y = SHOULDER_Y + 1; y > SHOULDER_Y - length; y -= 26) {
            double radius = SHOULDER_RADIUS * (1 + 0.5 * (SHOULDER_Y - y) / length);
            for (int part = 0; part < 10; part++) {
                double b0 = TWO_PI * part / 10, b1 = TWO_PI * (part + 1) / 10;
                tess.startDrawing(GL11.GL_TRIANGLE_STRIP);
                for (int i = 0; i <= sides; i++) {
                    double a = TWO_PI * i / sides;
                    for (int k = 0; k < 2; k++) {
                        double b = k == 0 ? b0 : b1, out = radius + 0.35 + 0.8 * Math.cos(b);
                        tess.setColorOpaque_I(blend(0x7A4A10, 0xFFE08A, 0.5 + 0.35 * Math.cos(b - 0.8) + 0.2 * Math.cos(a - 0.7)));
                        tess.addVertex(out * Math.sin(a), y + 1.3 * Math.sin(b), out * Math.cos(a));
                    }
                }
                tess.draw();
            }
        }
    }

    /**
     * O Mana Shield gigante: hexágonos numa cúpula de raio {@code scale}, que cresce do
     * alto para as bordas com {@code open} e perde placas com as rachaduras. Com
     * {@code meta} 1 é uma esfera pequena em volta do jogador.
     */
    private void ward(Scene.Actor actor, double anim, Effort.View effort) {
        boolean ball = actor.meta == 1;
        int rings = ball ? 7 : DOME_RINGS;
        double radius = key.scale, cell = Math.PI / 2 / rings;
        double hurt = Math.min(1, key.get(Channel.CRACK) + effort.danger), strength = key.alpha * (0.45 + 0.55 * effort.grip);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        Tessellator tess = Tessellator.instance;
        for (int pass = 0; pass < (ball ? 4 : 2); pass++) {
            boolean glow = pass % 2 == 1;
            under = pass > 1 ? -1 : 1;
            additive();
            if (!glow) GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            tess.startDrawing(GL11.GL_TRIANGLES);
            for (int q = -rings; q <= rings; q++) {
                for (int r = -rings; r <= rings; r++) {
                    if (Math.abs(q + r) > rings) continue;
                    double px = (q + r * 0.5) * cell, pz = r * cell * 0.8660254;
                    double polar = Math.sqrt(px * px + pz * pz);
                    // Cada anel de placas nasce um pouco depois do anterior.
                    double born = Math.max(0, Math.min(1, (key.open * 1.25 - polar / (Math.PI / 2)) * 6));
                    if (born <= 0) continue;
                    int seed = (q * 73856093 ^ r * 19349663) >>> 3;
                    double luck = (seed % 1000) / 1000.0;
                    double broken = Math.max(0, Math.min(1, (hurt - 0.35 - 0.55 * luck) * 6)) * (polar < 1.1 ? 1 : 0.4);
                    double wave = Math.max(0, 1 - Math.abs((anim * 0.05) % 1.6 - polar) * 5);
                    double light = strength * born * (1 - broken) * (0.62 + 0.18 * Math.sin(anim * 0.25 + luck * 6) + 0.5 * wave);
                    // O ponto onde o planeta bate fica branco de calor.
                    double heat = Math.max(0, 1 - polar / 0.55) * Math.min(1, key.get(Channel.MOOD));
                    plate(tess, px, pz, cell * 0.555 * (0.6 + 0.4 * born) * (1 - 0.3 * broken), radius, light, heat,
                            hurt * luck, glow);
                }
            }
            tess.draw();
        }
        GL11.glDepthMask(true);
    }

    private void plate(Tessellator tess, double px, double pz, double size, double radius, double light, double heat,
            double hurt, boolean glow) {
        int alpha = (int) (255 * Math.min(1, light));
        if (alpha < 3) return;
        int fill = blend(blend(0x3AA0FF, 0xFFFFFF, heat), 0xFF6A5A, hurt * 0.5);
        int rim = blend(blend(0x9FE2FF, 0xFFFFFF, heat), 0xFFB08A, hurt * 0.5);
        double[] centre = dome(px, pz, radius), a = null, inner = null;
        for (int i = 0; i <= 6; i++) {
            double angle = Math.PI / 6 + i * Math.PI / 3, cos = Math.cos(angle), sin = Math.sin(angle);
            double[] corner = dome(px + cos * size, pz + sin * size, radius);
            double[] close = dome(px + cos * size * 0.86, pz + sin * size * 0.86, radius);
            if (i > 0) {
                if (!glow) {
                    tess.setColorRGBA_I(fill, (int) (alpha * (0.1 + 0.4 * heat)));
                    add(tess, centre);
                    tess.setColorRGBA_I(fill, (int) (alpha * 0.34));
                    add(tess, inner);
                    add(tess, close);
                }
                tess.setColorRGBA_I(rim, (int) (alpha * (glow ? 0.5 : 0.75)));
                add(tess, inner);
                add(tess, a);
                add(tess, corner);
                add(tess, inner);
                add(tess, corner);
                add(tess, close);
            }
            a = corner;
            inner = close;
        }
    }

    /** Ponto da cúpula a uma distância angular do alto, na direção (px, pz). */
    private double[] dome(double px, double pz, double radius) {
        double polar = Math.min(Math.PI / 2, Math.sqrt(px * px + pz * pz));
        double ring = polar < 1e-6 ? 0 : Math.sin(polar) / Math.sqrt(px * px + pz * pz);
        return new double[] { offset[0] + px * ring * radius, offset[1] + under * Math.cos(polar) * radius,
                offset[2] + pz * ring * radius };
    }

    private static void add(Tessellator tess, double[] p) {
        tess.addVertex(p[0], p[1], p[2]);
    }

    private static double[] seen(Entity e, float partial, double up) {
        return new double[] { e.lastTickPosX + (e.posX - e.lastTickPosX) * partial - RenderManager.renderPosX,
                e.lastTickPosY + (e.posY - e.lastTickPosY) * partial - e.yOffset - RenderManager.renderPosY + up,
                e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * partial - RenderManager.renderPosZ };
    }

    /** As cinco páginas douradas girando; {@code open} é a distância do centro e {@code scale} o tamanho. */
    private void pages(double anim) {
        GL11.glDisable(GL11.GL_CULL_FACE);
        for (int i = 0; i < 5; i++) {
            double a = TWO_PI * i / 5 + anim * 0.09, r = key.open * key.scale * 4;
            double[] at = { offset[0] + Math.cos(a) * r, offset[1] + Math.sin(anim * 0.11 + i * 1.3) * 0.25 * key.scale,
                    offset[2] + Math.sin(a) * r };
            additive();
            star(at, key.scale * 1.7, 0xFFB52E, (int) (150 * key.alpha));
            GL11.glPushMatrix();
            GL11.glTranslated(at[0], at[1], at[2]);
            GL11.glRotated(-Math.toDegrees(a) + 90, 0, 1, 0);
            GL11.glRotated(12 * Math.sin(anim * 0.2 + i), 1, 0, 0);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            double w = key.scale * 0.42, h = key.scale * 0.58;
            int alpha = (int) (255 * key.alpha);
            quad(-w, -h, w, h, 0, 0xFFE9A8, alpha);
            for (int row = 0; row < 6; row++) {
                double y = h * (0.7 - row * 0.27), end = w * (0.72 - 0.3 * ((i * 7 + row * 5) % 4) / 4.0);
                quad(-w * 0.75, y - h * 0.045, end, y + h * 0.045, 0.004, 0xB8741A, alpha);
                quad(-w * 0.75, y - h * 0.045, end, y + h * 0.045, -0.004, 0xB8741A, alpha);
            }
            GL11.glPopMatrix();
        }
        GL11.glDepthMask(true);
    }

    private static void quad(double x0, double y0, double x1, double y1, double z, int color, int alpha) {
        Tessellator tess = Tessellator.instance;
        tess.startDrawingQuads();
        tess.setColorRGBA_I(color, alpha);
        tess.addVertex(x0, y0, z);
        tess.addVertex(x1, y0, z);
        tess.addVertex(x1, y1, z);
        tess.addVertex(x0, y1, z);
        tess.draw();
    }

    // ---------------------------------------------------------------- traços

    static void additive() {
        ActorRenderer.additive();
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glShadeModel(GL11.GL_SMOOTH);
    }

    static int blend(int a, int b, double u) {
        double k = Math.max(0, Math.min(1, u));
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int from = a >> shift & 255, to = b >> shift & 255;
            out |= (int) (from + (to - from) * k) << shift;
        }
        return out;
    }

    /** Fita voltada para a câmera, que está na origem. {@code flow} faz a luz correr por ela. */
    static void ribbon(double[][] line, double width, int color, double alpha, double anim, int seed,
            boolean flow) {
        if (alpha < 2) return;
        Tessellator tess = Tessellator.instance;
        int last = line.length - 1;
        double[][] side = new double[line.length][];
        for (int i = 0; i <= last; i++) {
            double[] p = line[i], a = line[Math.max(0, i - 1)], b = line[Math.min(last, i + 1)];
            double tx = b[0] - a[0], ty = b[1] - a[1], tz = b[2] - a[2];
            double nx = ty * p[2] - tz * p[1], ny = tz * p[0] - tx * p[2], nz = tx * p[1] - ty * p[0];
            double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
            double w = length < 1e-9 ? 0 : width / length * Math.min(1, Math.min(i, last - i) / (last * 0.12) + 0.25);
            side[i] = new double[] { nx * w, ny * w, nz * w };
        }
        // Meio aceso e bordas apagadas, dos dois lados.
        for (int half = -1; half <= 1; half += 2) {
            tess.startDrawing(GL11.GL_TRIANGLE_STRIP);
            for (int i = 0; i <= last; i++) {
                double s = i / (double) last;
                double run = flow ? 0.6 + 0.4 * Math.sin(s * 26 - anim * 0.9 + seed * 1.9) : 1;
                double[] p = line[i];
                tess.setColorRGBA_I(color, (int) Math.min(255, alpha * run));
                tess.addVertex(p[0], p[1], p[2]);
                tess.setColorRGBA_I(color, 0);
                tess.addVertex(p[0] + side[i][0] * half, p[1] + side[i][1] * half, p[2] + side[i][2] * half);
            }
            tess.draw();
        }
    }

    /** Disco de luz num ponto, voltado para a câmera na origem. */
    static void star(double[] at, double radius, int color, int alpha) {
        if (alpha < 2) return;
        double length = Math.sqrt(at[0] * at[0] + at[1] * at[1] + at[2] * at[2]);
        if (length < 1e-6) return;
        double[] u = perpendicular(at, length, 0), v = perpendicular(at, length, Math.PI / 2);
        Tessellator tess = Tessellator.instance;
        tess.startDrawing(GL11.GL_TRIANGLE_FAN);
        tess.setColorRGBA_I(color, Math.min(255, alpha));
        tess.addVertex(at[0], at[1], at[2]);
        tess.setColorRGBA_I(color, 0);
        for (int i = 0; i <= 20; i++) {
            double a = TWO_PI * i / 20, c = Math.cos(a) * radius, s = Math.sin(a) * radius;
            tess.addVertex(at[0] + u[0] * c + v[0] * s, at[1] + u[1] * c + v[1] * s, at[2] + u[2] * c + v[2] * s);
        }
        tess.draw();
    }

    /** Clarão atrás de algo na posição da matriz. */
    private void glow(double radius, int color, int alpha) {
        GL11.glPushMatrix();
        GL11.glTranslated(-offset[0], -offset[1], -offset[2]);
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        additive();
        star(offset, radius, color, alpha);
        GL11.glPopAttrib();
        GL11.glPopMatrix();
    }
}

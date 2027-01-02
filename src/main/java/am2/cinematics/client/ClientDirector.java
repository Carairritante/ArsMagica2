package am2.cinematics.client;

import am2.bosses.orathion.EntityOrathion;
import am2.bosses.orathion.client.OrathionSounds;
import am2.bosses.orathion.fight.EntityOrathionLimb;
import am2.AMCore;
import am2.cinematics.AMCinematics;
import am2.cinematics.Space;
import am2.cinematics.ritual.ShieldRehearsal;
import am2.cinematics.network.EffortMessage;
import am2.cinematics.network.GameMessage;
import am2.cinematics.network.HoldMessage;
import am2.cinematics.network.InputMessage;
import am2.cinematics.network.LeaveMessage;
import am2.cinematics.network.Net;
import am2.cinematics.network.PlayMessage;
import am2.cinematics.network.StopMessage;
import am2.cinematics.ritual.FriendRole;
import am2.cinematics.ritual.Minigame;
import am2.cinematics.scene.Clearance;
import am2.cinematics.scene.PlanetPressure;
import am2.cinematics.scene.PlanetWard;
import am2.cinematics.scene.Pose;
import am2.cinematics.scene.RigSample;
import am2.cinematics.scene.Scene;
import am2.cinematics.scene.ScreenLook;
import am2.spell.flight.WingClient;
import am2.worldgen.orathion.OrathionRealm;
import am2.worldgen.orathion.OrathionSky;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import cpw.mods.fml.relauncher.ReflectionHelper;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGameOver;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MouseHelper;
import net.minecraft.util.MovementInput;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraftforge.client.IRenderHandler;
import net.minecraftforge.client.event.DrawBlockHighlightEvent;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.FOVUpdateEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent17;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

/**
 * Toca uma cinemática neste cliente. Tudo o que é alterado no jogo é guardado em
 * {@link Playback} e devolvido em {@link #end(boolean)}.
 */
public final class ClientDirector {
    /** Quanto tempo uma cena espera o mundo ficar pronto antes de ser descartada. */
    private static final int PENDING_TIMEOUT = 100;
    /** Atraso tolerado para um som ainda tocar (a cena sempre chega alguns ticks depois). */
    private static final int LATE_SOUND_TICKS = 10;
    /** Estes sons são estéreo e tocam no volume cheio. */
    private static final String ORATHION = "arsmagica2:orathion.", FLIGHT = "arsmagica2:flight.";
    /** Quanto a tela fica preta ao chegar à arena, se nenhuma cena começar antes. */
    private static final int VEIL_TICKS = 24, WAKE_TICKS = 30;
    private static final Object DISCONNECTED = new Object();

    private static ClientDirector current;

    ClientDirector() {
        current = this;
    }

    /** Verdadeiro enquanto uma cena ou blend-out de câmera está controlando a tela. */
    static boolean isScreenControlled() {
        return current != null && (current.active != null || current.cameraBlend.active());
    }

    final KeyBinding skipKey = new KeyBinding("key.amcinematics.skip", Keyboard.KEY_BACK, "key.categories.amcinematics");

    /** O último mundo visto, e os ticks de tela preta que faltam. */
    private World seenWorld;
    private final RigSample closeRig = new RigSample();
    private final Pose.Key closePose = new Pose.Key();
    private int veil;
    /** Ticks que faltam para a vista voltar depois de uma cena que terminou no escuro. */
    private int wake;

    private static final class Playback {
        int session, elapsed, lastSoundTick, subject;
        double x, y, z;
        float yaw;
        Scene scene;
        DirectorReview review;
        World world;
        EntityClientPlayerMP player;
        CameraEntity camera;
        MovementInput savedInput, idleInput;
        MouseHelper savedMouse, frozenMouse;
        int savedPerspective;
        float userFovScale = 1;
        float lastRoll;
        /** Recuo necessário por tick, calculado sob demanda (negativo = ainda não). */
        double[] blocked;
        final SkyClock sky = new SkyClock();
        /** Nuvens escondidas durante uma vista do alto; guarda o que havia antes. */
        boolean cloudsHidden;
        IRenderHandler savedClouds;
        /** Ritual de verdade: a cena para nas pausas até o minigame ser vencido. */
        boolean interactive, practice;
        List<Scene.Gate> gates;
        int resolved;
        /** Ticks parados no total (o ambiente continua se mexendo) e na pausa atual. */
        int held, holdAge;
        MinigameView game;
        int demo = -1;
        /** O planeta contra o Mana Shield: o que o servidor disse por último, e o que está na tela. */
        final Effort effort = new Effort();
        /** Ticks seguidos com o botão apertado, para o aviso sair do caminho. */
        int steady;
        final int[] reviewSoundDelay = new int[4];
        boolean freed, pressing;
        float partial;
        /** Quem está em cena é desenhado mesmo com o corpo longe de onde o jogador está de verdade. */
        Entity unculled;
        IRenderHandler savedSky, stageSky;

        /** Parada enquanto o jogador-âncora sustenta o Mana Shield gigante. */
        boolean sustaining() {
            return interactive && scene.sustain >= 0 && !freed && elapsed >= scene.sustain;
        }

        /** Tick da linha do tempo em que a cena está parada. */
        int heldAt() {
            return sustaining() ? scene.sustain : gates.get(resolved).t;
        }

        boolean rehearsing() {
            return review != null && review.shield != null;
        }

        Effort.View effortAt(float frame) {
            return rehearsing() ? review.shield.view(review.clock.sample(frame)) : effort.view(frame);
        }

        boolean holding() {
            return sustaining() || interactive && resolved < gates.size() && elapsed >= gates.get(resolved).t;
        }

        /** Este jogador faz o ritual: joga os minigames. */
        boolean locked() {
            return interactive && player.getEntityId() == subject;
        }

        /** Este jogador é o veterano: na disputa ele só observa. */
        boolean watching() {
            Friends.Friend me = effort.friends.of(player);
            return me != null && !me.role.helps();
        }

        /** Só quem faz um ritual de verdade não pode pular. */
        boolean canSkip() {
            return practice || !locked();
        }
    }

    private static final IRenderHandler NO_CLOUDS = new IRenderHandler() {
        @Override
        public void render(float partialTicks, WorldClient world, Minecraft minecraft) {}
    };

    private final Minecraft mc = Minecraft.getMinecraft();
    private final ConcurrentLinkedQueue<Object> inbox = new ConcurrentLinkedQueue<Object>();
    private final ConcurrentLinkedQueue<String> notices = new ConcurrentLinkedQueue<String>();
    private final DirectorCapture.Notifier captureNotifier = new DirectorCapture.Notifier() {
        @Override
        public void chat(String message) {
            if (message != null) notices.add(message);
        }
    };
    private final Scene.Sample sample = new Scene.Sample();
    private final Scene.Sample probe = new Scene.Sample();
    private final ActorRenderer actors = new ActorRenderer();
    private final BodyPerformer performer = new BodyPerformer();
    private final Map<EntityPlayer, EntityOrathionLimb> captures = new IdentityHashMap<EntityPlayer, EntityOrathionLimb>();
    private final List<EntityOrathion> colossi = new ArrayList<EntityOrathion>();
    private final List<EntityOrathionLimb> hands = new ArrayList<EntityOrathionLimb>();
    private EntityPlayer posingCaptive;
    private final GoldenModel golden = new GoldenModel();
    private EntityPlayer posingGolden;

    private void beginGolden(RenderPlayerEvent.Pre event) {
        EntityPlayer player = event.entityPlayer;
        if (player.worldObj != mc.theWorld || !player.isEntityAlive() || player.isInvisible()
                || player.isPlayerSleeping() || event.renderer.modelBipedMain == null || am2.AMCore.config.NoGFX()) return;
        try {
            if (!GoldenCasting.sample(player, event.partialRenderTick, bodyPose)) return;
            posingGolden = player;
            modelMod.suspend();
            golden.begin(event.renderer, bodyPose);
        } catch (RuntimeException ex) {
            finishGolden();
            AMCinematics.log.error("Erro na pose de conjuração", ex);
        }
    }

    private void finishGolden() {
        if (posingGolden == null) return;
        posingGolden = null;
        golden.end();
        modelMod.restore();
    }

    private final ModelModSwitch modelMod = new ModelModSwitch();
    private final Random random = new Random();
    private Playback active;
    private PlayMessage pending;
    private int pendingAge;
    /** Mensagens de minigame que chegaram antes de a cena começar. */
    private final List<GameMessage> waiting = new ArrayList<GameMessage>();
    /** O mesmo para quem está em cena com o escudo. */
    private EffortMessage early;
    private final Pose.Key bodyPose = new Pose.Key();

    private boolean lookBorrowed;
    private float realYaw, realPitch;
    private Field camRoll, prevCamRoll, fovHand, prevFovHand;
    private boolean rollUnavailable;
    private boolean fovUnavailable;
    private final ScreenLook.Key screenLook = new ScreenLook.Key();
    private final double[] sway = new double[3];
    private final ActorLight actorLight = new ActorLight();
    private final CameraBlend cameraBlend = new CameraBlend();
    private final CameraBlend.Sample blendSample = new CameraBlend.Sample();
    private boolean hideGuiBorrowed, savedHideGui;

    /** Chamado pela thread de rede. */
    void enqueue(Object message) {
        inbox.add(message);
    }

    // ---------------------------------------------------------------- ciclo

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        inbox.add(DISCONNECTED);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        String notice;
        while ((notice = notices.poll()) != null) {
            if (mc.thePlayer != null) mc.thePlayer.addChatMessage(new ChatComponentText(notice));
        }
        Object message;
        while ((message = inbox.poll()) != null) {
            if (message == DISCONNECTED) {
                pending = null;
                end(false);
                cancelBlend();
            } else if (message instanceof PlayMessage) {
                pending = (PlayMessage) message;
                pendingAge = 0;
                waiting.clear();
                early = null;
            } else if (message instanceof StopMessage) {
                int session = ((StopMessage) message).session;
                if (pending != null && pending.session == session) pending = null;
                if (active != null && active.session == session) end(false);
            } else if (message instanceof GameMessage) {
                GameMessage game = (GameMessage) message;
                if (pending != null && pending.session == game.session) waiting.add(game);
                else apply(game);
            } else if (message instanceof EffortMessage) {
                EffortMessage effort = (EffortMessage) message;
                if (pending != null && pending.session == effort.session) early = effort;
                else apply(effort);
            }
        }
        if (pending != null) startPending();
        if (mc.theWorld != seenWorld) {
            seenWorld = mc.theWorld;
            cancelBlend();
            GoldenCasting.clear();
            veil = OrathionRealm.isRealm(seenWorld) ? VEIL_TICKS : 0;
        } else if (veil > 0) {
            veil--;
        }
        if (wake > 0) wake--;
        if (!mc.isGamePaused()) GoldenCasting.tick();
        captures.clear();
        hands.clear();
        // Soltar as referências da arena anterior também na entrada de uma cena ou troca de mundo.
        for (EntityOrathion boss : colossi) boss.trackHands(hands);
        colossi.clear();
        if (active == null) {
            if (cameraBlend.active() && !mc.isGamePaused() && !cameraBlend.tick(mc)) {
                finishBlendState();
            }
            // Uma passagem por tick na dimensão da luta, independentemente do número de câmeras ou jogadores.
            if (OrathionRealm.isRealm(mc.theWorld)) {
                for (Object o : mc.theWorld.loadedEntityList) {
                    if (o instanceof EntityOrathion) colossi.add((EntityOrathion) o);
                    if (!(o instanceof EntityOrathionLimb)) continue;
                    EntityOrathionLimb hand = (EntityOrathionLimb) o;
                    if (hand.getKind().hand() && !hand.isDead) hands.add(hand);
                    int id = hand.captiveId();
                    if (id == -1) continue;
                    Entity target = mc.theWorld.getEntityByID(id);
                    if (target instanceof EntityPlayer) captures.put((EntityPlayer) target, hand);
                }
                for (EntityOrathion boss : colossi) boss.trackHands(hands);
            }
            return;
        }
        veil = wake = 0;
        if (!isStillValid()) {
            end(true);
            return;
        }
        // Reafirma os bloqueios caso o jogo ou outro mod os tenha trocado.
        active.player.movementInput = active.idleInput;
        mc.gameSettings.thirdPersonView = 0;
        keepDrawn(active);
        if (active.review != null) {
            if (!DirectorCommand.allowed(mc)) end(false);
            else if (active.review.capture != null) {
                if (active.review.capture.isWarmingUp() && !mc.isGamePaused() && mc.currentScreen == null) {
                    active.review.capture.onWarmupTick(actors.blocksPending());
                }
            } else if (!mc.isGamePaused() && mc.currentScreen == null) {
                try {
                    tickReview(active);
                } catch (RuntimeException e) {
                    fail(e);
                }
            }
            return;
        }
        if (!mc.isGamePaused()) {
            playDueEvents();
            playScore();
            active.effort.friends.tick(friendSounds);
            spawnParticles();
            actors.tick(active.scene, time(0));
            if (active.holding()) {
                hold();
            } else {
                active.holdAge = 0;
                if (++active.elapsed >= active.scene.duration) end(false);
            }
        }
    }

    // ---------------------------------------------------------------- minigames

    private void hold() {
        active.held++;
        active.holdAge++;
        if (active.sustaining()) {
            sustain();
            return;
        }
        MinigameView game = active.game;
        if (game == null) return;
        game.tick();
        int demo = game.game.demo(game.age);
        if (demo >= 0 && demo != active.demo) sound("note.harp", new float[] { 1.19F, 1.0F, 0.84F, 0.94F }[demo]);
        active.demo = demo;
        if (game.cleared()) {
            active.resolved = game.gate + 1;
            active.game = null;
        }
    }

    /** O botão de lançar magia alimenta o escudo; o servidor desconta a mana e decide. */
    private void sustain() {
        active.effort.tick();
        contestSounds(active.effort.view(1));
        boolean pressing = mc.currentScreen == null && isDown(mc.gameSettings.keyBindUseItem.getKeyCode());
        // Repete de vez em quando, para uma mensagem perdida na troca de estado não travar ninguém.
        active.steady = pressing ? active.steady + 1 : 0;
        if (pressing == active.pressing && active.holdAge % 10 != 1) return;
        active.pressing = pressing;
        Net.channel.sendToServer(new HoldMessage(active.session, pressing));
    }

    /** Um ataque por instante, com prioridade para a resposta do escudo. */
    private static void wardSound(Effort.View effort, int tick) {
        switch (effort.stress.sound(tick, effort.friends.isEmpty())) {
            case WardStress.SNAP:
                OrathionSounds.scene("ward_fracture", .46F, (float) (1.10 - .24 * effort.stress.fracture));
                break;
            case WardStress.SURGE:
                OrathionSounds.scene("ward_surge", .50F, 1);
                break;
            case WardStress.HIT:
                OrathionSounds.scene("ward_pulse", .43F, (tick / PlanetPressure.PERIOD % 2 == 0) ? .94F : 1.04F);
                break;
        }
    }

    private void contestSounds(Effort.View effort) {
        OrathionSounds.loop("hold", SoloEffort.holdGain(active.held, effort.friends.isEmpty()), 1);
        wardSound(effort, active.held);
    }

    private static boolean isDown(int code) {
        return code < 0 ? code + 100 >= 0 && Mouse.isButtonDown(code + 100) : code > 0 && Keyboard.isKeyDown(code);
    }

    private void apply(EffortMessage effort) {
        if (active == null || active.session != effort.session) return;
        active.effort.receive(effort);
        Friends cast = active.effort.friends;
        cast.receive(effort, active.world, active.x, active.y, active.z, active.yaw);
        if (active.scene.groupArrival) {
            int novice = 0;
            for (Friends.Friend f : cast.all) {
                if (f.id == -1) continue;
                f.style = f.role == FriendRole.VETERAN
                        ? GroupArrival.VETERAN : GroupArrival.novice(novice++);
            }
            cast.keepAirborne();
        }
        if (effort.released) active.freed = true;
    }

    private final Friends.Sounds friendSounds = new Friends.Sounds() {
        @Override
        public void play(Scene.Event event) {
            ClientDirector.this.play(event);
        }
    };

    private void apply(GameMessage message) {
        if (active == null || active.session != message.session || !active.interactive) return;
        if (message.kind == GameMessage.START) {
            Minigame.Type[] types = Minigame.Type.values();
            if (message.gate < 0 || message.gate >= active.gates.size() || message.type < 0
                    || message.type >= types.length) return;
            active.resolved = message.gate;
            active.elapsed = active.gates.get(message.gate).t;
            Entity caster = active.world.getEntityByID(active.subject);
            active.game = new MinigameView(new Minigame(types[message.type], message.seed), message.gate,
                    message.age, active.locked(), caster == null ? "?" : caster.getCommandSenderName());
            active.demo = -1;
        } else if (active.game != null && active.game.gate == message.gate) {
            if (message.kind == GameMessage.INPUT) {
                if (!active.game.mine) feedback(active.game.press(message.key, message.tick));
            } else {
                active.game.end(message.passed);
                if (message.passed) sound("random.levelup", 1.4F);
            }
        } else if (message.kind == GameMessage.END && message.passed) {
            active.resolved = Math.max(active.resolved, message.gate + 1);
        }
    }

    /** Tecla ou botão do mouse de quem está jogando. */
    private void playKey(int code) {
        MinigameView game = active.game;
        if (game == null || game.over()) return;
        GameSettings settings = mc.gameSettings;
        int key = -1;
        if (game.game.type != Minigame.Type.CANDLES) {
            if (code == settings.keyBindJump.getKeyCode() || code == Keyboard.KEY_SPACE) key = Minigame.ACTION;
        } else if (code == settings.keyBindForward.getKeyCode() || code == Keyboard.KEY_UP) {
            key = Minigame.UP;
        } else if (code == settings.keyBindRight.getKeyCode() || code == Keyboard.KEY_RIGHT) {
            key = Minigame.RIGHT;
        } else if (code == settings.keyBindBack.getKeyCode() || code == Keyboard.KEY_DOWN) {
            key = Minigame.DOWN;
        } else if (code == settings.keyBindLeft.getKeyCode() || code == Keyboard.KEY_LEFT) {
            key = Minigame.LEFT;
        }
        int tick = game.playTick();
        if (key < 0 || tick < 0) return;
        int result = game.press(key, tick);
        if (result == Minigame.PENDING) return;
        Net.channel.sendToServer(new InputMessage(active.session, game.gate, key, tick));
        feedback(result);
    }

    private void feedback(int result) {
        Minigame game = active.game.game;
        if (result == Minigame.MISS) {
            sound("note.bass", 0.6F);
        } else if (result != Minigame.HIT) {
            return;
        } else if (game.type == Minigame.Type.CANDLES) {
            sound("note.pling", 0.7F + 0.2F * game.progress());
        } else if (game.type == Minigame.Type.PULSE) {
            sound("note.bd", 0.7F);
            sound("random.orb", 0.6F);
        } else {
            // O acerto chama um raio de verdade na frente do altar.
            Scene.Event bolt = new Scene.Event();
            bolt.pos[0] = jitter(14);
            bolt.pos[2] = 12 + jitter(6);
            strike(bolt);
            sound("ambient.weather.thunder", 1.1F);
        }
    }

    private void sound(String name, float pitch) {
        mc.getSoundHandler().playSound(PositionedSoundRecord.func_147674_a(new ResourceLocation(name), pitch));
    }

    private void startPending() {
        if (mc.theWorld != null && mc.thePlayer != null && mc.thePlayer.dimension == pending.dimension
                && mc.thePlayer.getHealth() > 0) {
            PlayMessage message = pending;
            pending = null;
            start(message, message.elapsed + pendingAge);
            for (GameMessage game : waiting) apply(game);
            waiting.clear();
            if (early != null) apply(early);
            early = null;
        } else if (++pendingAge > PENDING_TIMEOUT) {
            Net.channel.sendToServer(new LeaveMessage(pending.session));
            pending = null;
        }
    }

    void stopReview() {
        if (active != null && active.review != null) end(false);
    }

    void stopCapture() {
        if (active != null && active.review != null && active.review.capture != null) end(false);
    }

    void startCapture(CaptureOptions options) {
        cancelBlend();
        if (active != null || pending != null || mc.renderViewEntity != mc.thePlayer) {
            throw new net.minecraft.command.CommandException("Outra câmera já está em uso.");
        }
        if (!mc.thePlayer.onGround || mc.thePlayer.ridingEntity != null) {
            throw new net.minecraft.command.CommandException("Fique em pé no chão para gravar.");
        }
        DirectorReview review;
        try {
            review = new DirectorReview(options.sceneName, mc.thePlayer.getCommandSenderName(), options.fromTick);
        } catch (java.io.IOException | RuntimeException e) {
            throw new net.minecraft.command.CommandException("Cena recusada. " + e.getMessage());
        }
        review.groupCount = options.groupCount;
        review.capture = new DirectorCapture(options, review.scene(), review.duration(), mc.mcDataDir, captureNotifier);
        openReview(review, mc.thePlayer.rotationYaw);
    }

    void review(String name, int tick) {
        review(name, tick, 0);
    }

    void review(String name, int tick, int groupCount) {
        cancelBlend();
        if (active != null || pending != null || mc.renderViewEntity != mc.thePlayer) {
            throw new net.minecraft.command.CommandException("Outra câmera já está em uso.");
        }
        if (!mc.thePlayer.onGround || mc.thePlayer.ridingEntity != null) {
            throw new net.minecraft.command.CommandException("Fique em pé no chão para ensaiar.");
        }
        DirectorReview review;
        try {
            review = new DirectorReview(name, mc.thePlayer.getCommandSenderName(), tick);
        } catch (java.io.IOException | RuntimeException e) {
            throw new net.minecraft.command.CommandException("Cena recusada. " + e.getMessage());
        }
        review.groupCount = Math.max(0, Math.min(FriendRole.MAX_GUESTS, groupCount));
        openReview(review, mc.thePlayer.rotationYaw);
    }

    private void emitCaptureTicks(Playback p, DirectorCapture capture) {
        int tick;
        while ((tick = capture.nextDueTick(p.review.clock.tick())) >= 0) {
            p.elapsed = tick;
            p.lastSoundTick = tick - 1;
            recordCaptureEvents(p, capture);
            if (capture.audio() != null) {
                capture.audio().tickScore(tick, p.scene.cue(tick));
                capture.sampleLoops(p.scene, tick);
            }
            if (p.review.particles) spawnParticles();
            actors.tickVisual(p.scene, tick);
        }
    }

    private void recordCaptureEvents(Playback p, DirectorCapture capture) {
        AudioManifest audio = capture.audio();
        for (Scene.Event e : p.scene.events) {
            if (e.t <= p.lastSoundTick || e.t > p.elapsed) continue;
            if (e.type == Scene.Type.SOUND && audio != null) {
                audio.recordSound(e.t, e.sound, effectiveVolume(p, e), e.pitch);
            } else if (e.type == Scene.Type.LIGHTNING) {
                strike(e);
            }
        }
        int launch = p.scene.sustain + SoloEffort.LAUNCH;
        if (p.lastSoundTick < launch && p.elapsed == launch && p.effort.friends.helpers.isEmpty()
                && SoloEffort.launchScene(p.scene) && audio != null) {
            audio.recordSound(p.elapsed, "arsmagica2:orathion.ward_pulse", 0.38, 0.82);
        }
        p.lastSoundTick = p.elapsed;
    }

    private static double effectiveVolume(Playback p, Scene.Event e) {
        if (e.volume >= 0) return e.volume;
        if (e.sound.startsWith(FLIGHT)) return 1.0;
        if (e.sound.startsWith(ORATHION)) {
            if (p.scene.sustain >= 0) {
                boolean quiet = e.t >= p.scene.sustain + 18 && e.t < p.scene.sustain + 31;
                double volume = quiet ? 0.19 : 0.34;
                if (p.sustaining()) volume = 0.23;
                return volume;
            }
            return 1.0;
        }
        return 0.25;
    }

    private void openReview(DirectorReview review, float yaw) {
        EntityClientPlayerMP player = mc.thePlayer;
        double[] offset = new double[3];
        if (review.scene().stand != null) Scene.rotate(review.scene().stand, yaw, offset);
        PlayMessage local = new PlayMessage(-1, player.dimension, player.posX - offset[0],
                player.boundingBox.minY - offset[1], player.posZ - offset[2], yaw, 0, new byte[0], player.getEntityId());
        start(local, review.sceneTick(), review);
    }

    private void tickReview(Playback p) {
        DirectorReview review = p.review;
        review.move();
        ReviewClock clock = review.clock;
        if (!clock.playing()) return;
        for (int i = 1; i < p.reviewSoundDelay.length; i++) {
            if (p.reviewSoundDelay[i] > 0) p.reviewSoundDelay[i]--;
        }
        int previous = clock.tick();
        // Só emitir ao cruzar um tick durante reprodução, nunca ao buscar ou comparar.
        int steps = clock.advance();
        for (int i = 0; i < steps; i++) {
            previous++;
            if (clock.looping() && previous > clock.last()) previous = clock.first();
            if (review.shield != null) {
                if (review.effects) {
                    Effort.View view = review.shield.view(previous);
                    int cue = view.stress.sound(previous, true);
                    if (cue != WardStress.NONE && p.reviewSoundDelay[cue] == 0) {
                        wardSound(view, previous);
                        p.reviewSoundDelay[cue] = 5;
                    }
                }
                continue;
            }
            p.elapsed = previous;
            p.lastSoundTick = previous - 1;
            playDueEvents();
            if (review.particles) spawnParticles();
        }
    }

    private void start(PlayMessage message, int elapsed) {
        start(message, elapsed, null);
    }

    private void start(PlayMessage message, int elapsed, DirectorReview review) {
        cancelBlend();
        end(false);
        Playback p = new Playback();
        try {
            p.review = review;
            p.scene = review == null ? Scene.parse(new String(message.json, Scene.UTF8)) : review.scene();
            if (review == null && (elapsed < 0 || elapsed >= p.scene.duration)) return;
            p.camera = new CameraEntity(mc.theWorld);
        } catch (RuntimeException e) {
            AMCinematics.log.error("Cinemática recusada: " + e);
            if (review == null) Net.channel.sendToServer(new LeaveMessage(message.session));
            return;
        }
        p.session = message.session;
        p.subject = message.subject;
        p.interactive = message.interactive;
        p.practice = message.practice;
        p.gates = p.scene.ritualGates();
        p.resolved = Math.max(0, message.gate);
        // Nunca passa de uma pausa por resolver, mesmo que o mundo tenha demorado a carregar.
        if (p.interactive && p.resolved < p.gates.size()) elapsed = Math.min(elapsed, p.gates.get(p.resolved).t);
        // Numa cena com o escudo, a pausa 1 quer dizer que o planeta já foi vencido.
        p.freed = p.scene.sustain < 0 || message.gate > 0;
        if (p.interactive && !p.freed) elapsed = Math.min(elapsed, p.scene.sustain);
        p.elapsed = elapsed;
        p.blocked = new double[p.scene.duration + 1];
        Arrays.fill(p.blocked, -1);
        p.lastSoundTick = Math.max(-1, elapsed - LATE_SOUND_TICKS - 1);
        p.x = message.x;
        p.y = message.y;
        p.z = message.z;
        p.yaw = message.yaw;
        p.world = mc.theWorld;
        p.player = mc.thePlayer;
        p.sky.remember(p.world, elapsed);
        actors.prepare(p.world, p.y);
        if (review != null) actors.prepareReview(p.scene);
        // Do alto elas tapam a vista; e o que está no céu partido passaria por trás delas.
        if (p.scene.looksFromAbove() || p.scene.splitsSky()) {
            p.savedClouds = p.world.provider.getCloudRenderer();
            p.world.provider.setCloudRenderer(NO_CLOUDS);
            p.cloudsHidden = true;
        }
        if (mc.currentScreen instanceof GuiContainer) p.player.closeScreen();
        if (review == null) actors.prepare(p.scene, p.world, p.x, p.y, p.z, p.yaw);
        for (Scene.Actor actor : p.scene.actors) {
            if (p.stageSky != null || !actor.type.beyond()) continue;
            p.savedSky = p.world.provider.getSkyRenderer();
            p.stageSky = new StageSky(p);
            p.world.provider.setSkyRenderer(p.stageSky);
        }
        double fromAnchorX = p.player.posX - p.x, fromAnchorZ = p.player.posZ - p.z;
        if (review == null && (p.scene.align || p.scene.stand != null) && p.player.getEntityId() == p.subject
                && fromAnchorX * fromAnchorX + fromAnchorZ * fromAnchorZ < 1) {
            // O servidor virou o jogador-âncora; sem isto o corpo demora a acompanhar a cabeça.
            p.player.renderYawOffset = p.player.prevRenderYawOffset = p.yaw;
            p.player.rotationYawHead = p.player.prevRotationYawHead = p.yaw;
        }

        p.savedInput = p.player.movementInput;
        p.savedMouse = mc.mouseHelper;
        p.savedPerspective = mc.gameSettings.thirdPersonView;
        p.idleInput = new MovementInput();
        p.frozenMouse = new FrozenMouse();

        active = p;
        if (review == null && OrathionRealm.isRealm(p.world)) am2.client.guardian.OrathionEffects.onCutsceneStart();
        KeyBinding.unPressAllKeys();
        if (review == null) {
            p.player.clearItemInUse();
            mc.playerController.resetBlockRemoving();
        }
        p.player.movementInput = p.idleInput;
        mc.mouseHelper = p.frozenMouse;
        mc.gameSettings.thirdPersonView = 0;
        keepDrawn(p);
        try {
            if (review != null && review.groupCount > 0) {
                p.effort.friends.reviewGroup(p.world, p.x, p.y, p.z, p.yaw, review.groupCount);
                if (p.scene.groupArrival) p.effort.friends.keepAirborne();
            } else if (review != null && !p.scene.second.isEmpty()) {
                p.effort.friends.reviewVeteran(p.world, p.x, p.y, p.z, p.yaw);
            }
            pose(p, p.elapsed);
            mc.renderViewEntity = p.camera;
        } catch (RuntimeException e) {
            AMCinematics.log.error("Cinemática interrompida por erro", e);
            end(true);
        }
    }

    /** O jogo corta quem está fora da tela pela posição de verdade, que a pose da cena não muda. */
    private static void keepDrawn(Playback p) {
        if (p.scene.groupArrival) p.effort.friends.keepAirborne();
        Entity subject = p.world.getEntityByID(p.subject);
        if (subject == p.unculled) return;
        releaseDrawn(p);
        // As asas dele são as da cena; as de verdade, se abertas, esperam ela acabar.
        for (Scene.Actor actor : p.scene.actors) {
            if (actor.type == Scene.ActorType.WINGS) WingClient.stage(p.subject);
        }
        if (subject == null || subject.ignoreFrustumCheck) return;
        subject.ignoreFrustumCheck = true;
        p.unculled = subject;
    }

    private static void releaseDrawn(Playback p) {
        WingClient.stage(-1);
        if (p.unculled != null) p.unculled.ignoreFrustumCheck = false;
        p.unculled = null;
    }

    private boolean isStillValid() {
        return mc.theWorld == active.world && mc.thePlayer == active.player && active.player.getHealth() > 0
                && mc.renderViewEntity == active.camera;
    }

    /** Devolve o jogo ao jogador. Seguro chamar a qualquer momento. */
    private void end(boolean tellServer) {
        Playback p = active;
        if (p == null) return;
        active = null;
        returnHideGui();
        if (p.review != null && p.review.capture != null) {
            p.review.capture.abort(mc, p.review);
        }
        releaseDrawn(p);
        p.effort.friends.clear();
        returnLook();
        performer.restore();
        modelMod.restore();
        boolean naturalEnd = p.review == null && p.elapsed >= p.scene.duration - 2;
        boolean blendOut = naturalEnd && !dark(p.scene) && mc.theWorld == p.world
                && mc.renderViewEntity == p.camera && p.savedPerspective == 0 && mc.thePlayer != null && mc.thePlayer.isEntityAlive();
        if (p.player.movementInput == p.idleInput) p.player.movementInput = p.savedInput;
        if (mc.mouseHelper == p.frozenMouse) mc.mouseHelper = p.savedMouse;
        mc.gameSettings.thirdPersonView = p.savedPerspective;
        if (blendOut) {
            cameraBlend.start(mc, p.world, p.scene, p.elapsed, p.camera, p.lastRoll, p.userFovScale, p.scene.letterbox);
        } else {
            // Se outro código já trocou a câmera (ex.: descarregar o mundo), respeita.
            if (mc.renderViewEntity == p.camera) mc.renderViewEntity = mc.thePlayer;
            setRoll(0);
        }
        if (mc.theWorld == p.world) p.sky.restore(p.world, p.elapsed);
        actors.calm();
        if (p.stageSky != null && p.world.provider.getSkyRenderer() == p.stageSky) {
            p.world.provider.setSkyRenderer(p.savedSky);
        }
        if (p.cloudsHidden) p.world.provider.setCloudRenderer(p.savedClouds);
        KeyBinding.unPressAllKeys();
        // A cena que termina no escuro devolve o mundo aos poucos.
        if (naturalEnd && dark(p.scene)) wake = WAKE_TICKS;
        if (p.review == null && OrathionRealm.isRealm(p.world)) am2.client.guardian.OrathionEffects.onCutsceneExit();
        if (p.review == null && tellServer && mc.getNetHandler() != null && mc.theWorld != null) {
            Net.channel.sendToServer(new LeaveMessage(p.session));
        }
    }

    private void cancelBlend() {
        if (!cameraBlend.active()) return;
        cameraBlend.cancel(mc);
        finishBlendState();
    }

    private void finishBlendState() {
        setRoll(0);
        setFovRaw(1F);
        blendSample.letterbox = 0;
        blendSample.postFade = 0F;
    }

    /** @return se o último quadro da cena é uma tela preta */
    static boolean dark(Scene scene) {
        for (Scene.Event e : scene.events) {
            if (e.type == Scene.Type.FADE && e.t + e.duration >= scene.duration && e.to >= 1 && e.color == 0) return true;
        }
        return false;
    }

    /** O céu de sempre e, por cima dele, o que é grande e distante demais para os limites do jogo. */
    private final class StageSky extends IRenderHandler {
        private final Playback playback;

        StageSky(Playback playback) {
            this.playback = playback;
        }

        @Override
        public void render(float partialTicks, WorldClient world, Minecraft minecraft) {
            if (playback.savedSky != null) {
                // Os planetas da arena são da cena enquanto ela dura.
                OrathionSky.stage(true);
                try {
                    playback.savedSky.render(partialTicks, world, minecraft);
                } finally {
                    OrathionSky.stage(false);
                }
            } else {
                // Sem céu próprio, o jogo desenha o dele quando não há um renderizador.
                world.provider.setSkyRenderer(null);
                try {
                    minecraft.renderGlobal.renderSky(partialTicks);
                } finally {
                    world.provider.setSkyRenderer(this);
                }
            }
            if (active != playback || playback.review != null && !playback.review.effects) return;
            // Sob shaderpack Iris/OptiFine, o céu deferred sobrescreveria depth==1; desenhamos em RenderWorldLastEvent.
            if (GraphicsCompat.isShaderPackActive()) return;
            try {
                actors.drawBeyond(minecraft, playback.scene, time(partialTicks), animation(partialTicks),
                        playback.effortAt(partialTicks), playback.camera, playback.x, playback.y, playback.z,
                        playback.yaw);
            } catch (RuntimeException e) {
                fail(e);
            }
        }
    }

    private void playScore() {
        Scene.Cue cue = active.scene.cue(active.elapsed);
        if (cue != null) OrathionSounds.score(cue.name, (float) cue.volume, cue.loop, active.elapsed - cue.t);
    }

    /** A música comum do jogo espera a da cena acabar. */
    @SubscribeEvent
    public void onMusic(PlaySoundEvent17 event) {
        if (active != null && !active.scene.score.isEmpty() && event.name != null && event.name.startsWith("music.")) event.result = null;
    }

    /** Sons e raios que acontecem em um instante exato. */
    private void playDueEvents() {
        for (Scene.Event e : active.scene.events) {
            if (e.t <= active.lastSoundTick || e.t > active.elapsed) continue;
            if (e.type == Scene.Type.SOUND) {
                play(e);
            } else if (active.review == null && e.type == Scene.Type.LIGHTNING) {
                strike(e);
            }
        }
        int launch = active.scene.sustain + SoloEffort.LAUNCH;
        if (active.lastSoundTick < launch && active.elapsed == launch && active.effort.friends.helpers.isEmpty()
                && (active.review == null || active.review.effects && active.reviewSoundDelay[WardStress.HIT] == 0)
                && SoloEffort.launchScene(active.scene)) {
            OrathionSounds.scene("ward_pulse", .38F, .82F);
            if (active.review != null) active.reviewSoundDelay[WardStress.HIT] = 8;
        }
        active.lastSoundTick = active.elapsed;
    }

    private void play(Scene.Event e) {
        if (e.volume >= 0) {
            // Mixado no roteiro. O caminho comum do jogo toca a um quarto do volume.
            OrathionSounds.scene(e.sound.startsWith(ORATHION) ? e.sound.substring(ORATHION.length()) : e.sound, (float) e.volume, (float) e.pitch);
        } else if (e.sound.startsWith(FLIGHT)) {
            OrathionSounds.scene(e.sound, 1, (float) e.pitch);
        } else if (e.sound.startsWith(ORATHION)) {
            float volume = 1;
            if (active.scene.sustain >= 0) {
                // A disputa combina o ambiente, o pulso do planeta e os atos dos amigos.
                boolean quiet = e.t >= active.scene.sustain + 18 && e.t < active.scene.sustain + 31;
                volume = quiet ? .19F : .34F;
                if (active.sustaining()) volume = .23F;
            }
            OrathionSounds.scene(e.sound.substring(ORATHION.length()), volume, (float) e.pitch);
        } else {
            sound(e.sound, (float) e.pitch);
        }
    }

    /** Raio só visual: criado no cliente, não incendeia nem machuca. */
    private void strike(Scene.Event e) {
        double[] offset = new double[3];
        Scene.rotate(e.pos, active.yaw, offset);
        int x = MathHelper.floor_double(active.x + offset[0]), z = MathHelper.floor_double(active.z + offset[2]);
        int y = active.world.getPrecipitationHeight(x, z);
        if (y <= 0) y = MathHelper.floor_double(active.y);
        EntityLightningBolt bolt = new EntityLightningBolt(active.world, x + 0.5, y, z + 0.5);
        // Sem isto os raios distantes não seriam desenhados.
        bolt.renderDistanceWeight = 12;
        active.world.addWeatherEffect(bolt);
    }

    // Vista do alto: afasta a neblina para o terreno continuar visível.
    @SubscribeEvent
    public void onFogDistance(EntityViewRenderEvent.RenderFogEvent event) {
        if (active == null || !active.scene.looksFromAbove() || event.fogMode < 0) return;
        double high = Math.max(0, Math.min(1, (active.camera.posY - active.y - 12) / 30));
        if (high <= 0) return;
        GL11.glFogf(GL11.GL_FOG_START, (float) (event.farPlaneDistance * (0.75 + 0.5 * high)));
        GL11.glFogf(GL11.GL_FOG_END, (float) (event.farPlaneDistance * (1 + 0.9 * high)));
    }

    private void spawnParticles() {
        double[] local = new double[3], motion = new double[3], offset = new double[3], speed = new double[3];
        for (Scene.Event e : active.scene.events) {
            if (e.type != Scene.Type.PARTICLES || active.elapsed < e.t || active.elapsed >= e.t + e.duration) continue;
            for (int i = 0; i < e.count; i++) {
                for (int axis = 0; axis < 3; axis++) {
                    local[axis] = e.pos[axis] + jitter(e.spread[axis]);
                    motion[axis] = e.velocity[axis] + jitter(e.velocitySpread[axis]);
                }
                Scene.rotate(local, active.yaw, offset);
                Scene.rotate(motion, active.yaw, speed);
                // Nomes desconhecidos são ignorados pelo próprio jogo.
                active.world.spawnParticle(e.particle, active.x + offset[0], active.y + offset[1],
                        active.z + offset[2], speed[0], speed[1], speed[2]);
            }
        }
    }

    private double jitter(double range) {
        return (random.nextDouble() * 2 - 1) * range;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onRenderGround(RenderWorldLastEvent event) {
        if (active == null) return;
        try {
            if (active.stageSky != null && GraphicsCompat.isShaderPackActive()
                    && (active.review == null || active.review.effects)) {
                actors.drawBeyondShaderPack(mc, active.scene, time(event.partialTicks), animation(event.partialTicks),
                        active.effortAt(event.partialTicks), active.camera, active.x, active.y, active.z, active.yaw);
            }
            actors.drawArena(mc, time(event.partialTicks), event.partialTicks);
        } catch (RuntimeException e) {
            fail(e);
        }
    }

    @SubscribeEvent
    public void onRenderWorld(RenderWorldLastEvent event) {
        if (active == null) return;
        try {
            int flare = active.game == null ? -1 : active.game.lit();
            DirectorReview review = active.review;
            if (review == null || review.effects) {
                actors.draw(mc, active.scene, time(event.partialTicks), animation(event.partialTicks), flare,
                        active.effortAt(event.partialTicks), active.world.getEntityByID(active.subject), event.partialTicks,
                        active.x, active.y, active.z, active.yaw);
            }
            if ((review == null || review.effects) && ScreenLook.sample(active.scene.look, time(event.partialTicks), screenLook)) {
                AirMotes.draw(screenLook, animation(event.partialTicks), active.yaw,
                        active.camera.posX, active.camera.posY, active.camera.posZ);
            }
            if (review != null && review.capture == null) review.rig.draw(review, review.clock.sample(event.partialTicks), active.player.posX,
                    active.player.boundingBox.minY, active.player.posZ, active.yaw);
        } catch (RuntimeException e) {
            AMCinematics.log.error("Cinemática interrompida por erro", e);
            end(true);
        }
    }

    /** Depois de tudo o que a cena desenha no mundo: a profundidade dá o foco e o movimento da lente. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onWorldDone(RenderWorldLastEvent event) {
        if (active == null || active.review != null && !active.review.effects) return;
        double fixedDelta = active.review != null && active.review.capture != null
                ? active.review.capture.fixedDeltaSeconds() : -1;
        ScreenPass.capture(mc, active.scene, time(event.partialTicks), active.camera.posX, active.camera.posY,
                active.camera.posZ, fixedDelta);
    }

    // ---------------------------------------------------------------- corpo

    /** Um dos amigos que ajudam a parar o planeta, ou nulo. */
    private Friends.Friend friend(EntityPlayer player) {
        return active == null || isSubject(player) ? null : active.effort.friends.of(player);
    }

    private boolean isActing(EntityPlayer player) {
        return isSubject(player) || friend(player) != null;
    }

    private Pose.Key poseOf(EntityPlayer player, float partial) {
        Friends.Friend friend = friend(player);
        if (friend != null) {
            if (active.scene.groupArrival) {
                double t = time(partial);
                GroupArrival.pose(active.scene, t, friend.lane, friend.style, bodyPose);
                // A marca virtual independe da posição física e do atraso de interpolação da entidade.
                double x = player.lastTickPosX + partial * (player.posX - player.lastTickPosX) - active.x;
                double y = player.lastTickPosY + partial * (player.posY - player.lastTickPosY) - player.yOffset - active.y;
                double z = player.lastTickPosZ + partial * (player.posZ - player.lastTickPosZ) - active.z;
                GroupArrival.anchor(bodyPose, active.scene.stand, t, active.yaw, x, y, z);
            } else active.effort.friends.pose(friend, active.scene, time(partial), partial, animation(partial), bodyPose);
            return bodyPose;
        }
        return active.effortAt(partial).body(active.scene, time(partial), animation(partial), bodyPose);
    }

    private boolean isSubject(EntityPlayer player) {
        return active != null && player.getEntityId() == active.subject;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerBefore(RenderPlayerEvent.Pre event) {
        // Se o Post anterior não veio, não deixa o próximo jogador sem o modelo dele.
        finishGolden();
        if (posingCaptive != null) finishCapture();
        modelMod.restore();
        if (active == null) {
            if (cameraBlend.active() && event.entityPlayer == mc.thePlayer) {
                // Esconde o próprio corpo enquanto a câmera pousa nos olhos, evitando atravessar o interior da cabeça.
                event.setCanceled(true);
                return;
            }
            EntityPlayer player = event.entityPlayer;
            EntityOrathionLimb hand = captures.get(player);
            if (hand == null || hand.worldObj != mc.theWorld || player.worldObj != mc.theWorld
                    || !player.isEntityAlive() || hand.captiveId() != player.getEntityId()) {
                beginGolden(event);
                return;
            }
            try {
                double age = hand.captureAge(event.partialRenderTick);
                CapturePose.sample(hand.captiveVeteran(), age, bodyPose);
                posingCaptive = player;
                modelMod.suspend();
                performer.before(bodyPose, age, event.partialRenderTick, player, event.renderer, player.renderYawOffset);
            } catch (RuntimeException ex) {
                finishCapture();
                AMCinematics.log.error("Erro na pose da Mão do Colosso", ex);
            }
            return;
        }
        if (!isActing(event.entityPlayer)) {
            if (active != null && actors.alone(time(event.partialRenderTick))) event.setCanceled(true);
            return;
        }
        try {
            // O Futura3D desenha depois deste evento: aqui ainda dá para usar o dublê.
            if (active.scene.actsOnBody()) modelMod.suspend();
            Pose.Key acting = poseOf(event.entityPlayer, event.partialRenderTick);
            // Antes da pose: as luzes seguem a matriz da câmera, e não a do corpo que gira.
            light(event, acting);
            if (!performer.before(acting,
                    active.holding() || active.rehearsing() ? animation(event.partialRenderTick) : time(event.partialRenderTick), event.partialRenderTick,
                    event.entityPlayer, event.renderer, active.yaw)) {
                event.setCanceled(true);
                modelMod.restore();
                actorLight.end();
            }
        } catch (RuntimeException e) {
            fail(e);
        }
    }

    private void light(RenderPlayerEvent.Pre event, Pose.Key acting) {
        if (!ScreenLook.sample(active.scene.look, time(event.partialRenderTick), screenLook)) return;
        // Os amigos ficam a poucos passos; a mesma luz serve para todos.
        double[] stand = active.scene.stand == null ? new double[3] : active.scene.stand.clone();
        for (int i = 0; i < 3; i++) stand[i] += acting == null ? 0 : acting.move[i] * acting.weight;
        // Num plano feito para um amigo, é dele a posição que a luz procura.
        double[] shown = screenLook.focused ? screenLook.focus : null;
        if (shown != null && Math.abs(shown[0] - stand[0]) + Math.abs(shown[1] - stand[1]) + Math.abs(shown[2] - stand[2]) < 24) {
            stand = new double[] { shown[0], stand[1], shown[2] };
        }
        actorLight.begin(screenLook, stand, sample, active.yaw);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerGear(RenderPlayerEvent.Specials.Pre event) {
        if (posingCaptive != event.entityPlayer && (!isActing(event.entityPlayer) || !active.scene.hideGear)) return;
        event.renderItem = false;
        event.renderHelmet = false;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerArmor(RenderPlayerEvent.SetArmorModel event) {
        // 0 faz o renderizador pular a peça; nada muda no inventário.
        if (posingCaptive == event.entityPlayer || (isActing(event.entityPlayer) && active.scene.hideGear)) event.result = 0;
    }

    @SubscribeEvent
    public void onPlayerDrawn(RenderPlayerEvent.Specials.Post event) {
        if (posingCaptive == event.entityPlayer) {
            try {
                performer.during(mc, null, 0, 0, event.entityPlayer, event.renderer);
            } catch (RuntimeException ex) {
                // Post ainda precisa desfazer a matriz externa, mesmo sem a pose.
                performer.restore();
                modelMod.restore();
                AMCinematics.log.error("Erro ao desenhar a captura", ex);
            }
            return;
        }
        if (!isActing(event.entityPlayer)) return;
        try {
            boolean show = isSubject(event.entityPlayer) && (active.review == null || active.review.effects);
            performer.during(mc, show ? active.scene : null, time(event.partialRenderTick), animation(event.partialRenderTick),
                    event.entityPlayer, event.renderer);
        } catch (RuntimeException e) {
            fail(e);
        }
    }

    private void finishCapture() {
        posingCaptive = null;
        performer.land();
        performer.restore();
        modelMod.restore();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onPlayerAfter(RenderPlayerEvent.Post event) {
        if (posingGolden == event.entityPlayer) {
            finishGolden();
            return;
        }
        if (posingCaptive != null) {
            if (posingCaptive == event.entityPlayer) finishCapture();
            return;
        }
        if (isSubject(event.entityPlayer) && (active.review == null || active.review.effects)) {
            performer.wings(active.scene, time(event.partialRenderTick), animation(event.partialRenderTick),
                    event.entityPlayer, event.partialRenderTick);
        }
        performer.land();
        actorLight.end();
        performer.restore();
        modelMod.restore();
    }

    private void fail(RuntimeException e) {
        AMCinematics.log.error("Cinemática interrompida por erro", e);
        end(true);
    }

    // ---------------------------------------------------------------- câmera

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.END) finishGolden();
        if (event.phase == TickEvent.Phase.END && posingCaptive != null) finishCapture();
        if (active == null) {
            returnLook();
            returnHideGui();
            if (event.phase == TickEvent.Phase.START && cameraBlend.active()) {
                if (cameraBlend.apply(mc, event.renderTickTime, blendSample)) {
                    setRoll(blendSample.roll);
                    setFovRaw(blendSample.fovScale);
                } else {
                    finishBlendState();
                }
            }
            return;
        }
        try {
            if (event.phase == TickEvent.Phase.START) {
                if (!isStillValid()) {
                    end(true);
                    return;
                }
                DirectorCapture capture = active.review != null ? active.review.capture : null;
                if (capture != null) {
                    if (mc.currentScreen != null) {
                        end(false);
                        return;
                    }
                    capture.beforeRender(mc, active.review.clock);
                    emitCaptureTicks(active, capture);
                }
                mc.gameSettings.thirdPersonView = 0;
                if (mc.currentScreen == null) borrowHideGui();
                else returnHideGui();
                active.partial = capture != null && active.review.clock.capturing()
                        ? active.review.clock.capturePartial() : event.renderTickTime;
                pose(active, time(active.partial));
                if (active.review == null || capture != null) {
                    active.sky.apply(active.world, active.scene, time(active.partial), active.elapsed);
                }
                borrowLook(active.camera);
            } else {
                returnLook();
                returnHideGui();
                // Rede de segurança caso o evento Post do jogador não tenha vindo.
                performer.restore();
                modelMod.restore();
                if (mc.currentScreen == null) {
                    if (active.review != null) {
                        DirectorCapture capture = active.review.capture;
                        if (capture != null) {
                            double t = time(active.partial);
                            double clk = active.review.clock.capturing() ? active.review.clock.captureTime() : t;
                            if (active.review.effects) {
                                CinematicOverlay.draw(mc, active.scene, t, clk, null,
                                        !capture.cleanPass(), !capture.hideTitles());
                            }
                            if (active.rehearsing() && active.review.effects && !capture.cleanPass()) {
                                int age = active.review.clock.tick();
                                EffortOverlay.rehearsal(mc, active.effortAt(active.partial), ShieldRehearsal.holding(age), age);
                            }
                            if (capture.afterOverlay(mc, active.review, actors.blocksPending())) {
                                end(false);
                            }
                            return;
                        }
                        if (active.review.effects) CinematicOverlay.draw(mc, active.scene, time(event.renderTickTime), time(event.renderTickTime), null);
                        if (active.rehearsing() && active.review.effects) {
                            int age = active.review.clock.tick();
                            EffortOverlay.rehearsal(mc, active.effortAt(event.renderTickTime), ShieldRehearsal.holding(age), age);
                        }
                        active.review.hud(mc);
                        return;
                    }
                    CinematicOverlay.draw(mc, active.scene, time(event.renderTickTime), active.elapsed + event.renderTickTime, active.canSkip()
                            ? GameSettings.getKeyDisplayString(skipKey.getKeyCode()) : null);
                    if (active.sustaining()) {
                        Entity holder = active.world.getEntityByID(active.subject);
                        EffortOverlay.draw(mc, active.effort.view(event.renderTickTime), active.locked(), active.pressing,
                                holder == null ? "?" : holder.getCommandSenderName(), active.holdAge, active.steady, active.watching());
                    }
                    if (active.game != null) MinigameOverlay.draw(mc, active.game, event.renderTickTime);
                }
            }
        } catch (RuntimeException e) {
            AMCinematics.log.error("Cinemática interrompida por erro", e);
            end(true);
        }
    }

    /** Posição na linha do tempo; parada durante uma pausa. */
    private double time(float partial) {
        if (active.rehearsing()) return active.scene.sustain;
        if (active.review != null) {
            if (active.review.capture != null && active.review.clock.capturing()) {
                return Math.min(active.scene.duration, struck(active.review.clock.captureTime()));
            }
            return active.review.clock.sample(partial);
        }
        if (active.holding()) return active.heldAt();
        return Math.min(active.scene.duration, struck(active.elapsed + (double) partial));
    }

    /** O golpe quase congela a imagem; som e servidor seguem no tempo real. */
    private double struck(double time) {
        return AMCore.config.slashImpactFrames() ? ScreenLook.struck(active.scene, time) : time;
    }

    /** Relógio do que se mexe sozinho (chamas, chuva, batidas): não para nas pausas. */
    private double animation(float partial) {
        if (active.rehearsing()) return active.scene.sustain + active.review.clock.sample(partial);
        return time(partial) + active.held + (active.holding() ? partial : 0);
    }

    /** O rosto de quem segura, na altura em que a pose o deixou. `shot` é o momento dentro do plano. */
    private void face(Playback p, double time, double age, double shot) {
        Effort.View v = p.effortAt(p.partial);
        Pose.Key key = v.body(p.scene, time, time + age, closePose);
        if (p.scene.stand != null && PlanetPressure.planted(key)) {
            closeRig.sample(key);
            SoloEffort.closeUp(sample, shot, p.scene.stand, closeRig.points[RigSample.NECK], v.danger);
        } else PlanetPressure.brace(sample, shot);
    }

    private void pose(Playback p, double time) {
        if (p.review != null && p.review.free) {
            p.review.apply(p.camera);
            setRoll(0);
            setFov(p, 1);
            return;
        }
        p.scene.sample(time, sample);
        if (p.scene.groupArrival && !p.effort.friends.all.isEmpty()) {
            GroupArrival.frame(sample, time, p.effort.friends.all.size(), mc.displayWidth / (double) Math.max(1, mc.displayHeight));
        }
        boolean rehearsal = p.rehearsing();
        double age = rehearsal ? p.review.clock.sample(p.partial) : p.holdAge + p.partial;
        Friends.Friend friend = p.sustaining() ? p.effort.friends.onStage() : null;
        if (friend != null) {
            if (friend.giving && friend.age >= Effort.REACTION && p.scene.stand != null) {
                // De um amigo para outro, a reação alterna entre o lugar dele e o rosto de quem segura.
                if (p.effort.friends.helpers.indexOf(friend) % 2 == 0) PlanetPressure.reaction(sample, p.scene.stand, friend.mark);
                else face(p, time, age, SoloEffort.FACE + 8 + friend.age - Effort.REACTION + p.partial);
            } else if (!p.effort.friends.groupShot(sample, friend, (float) p.partial, mc.displayWidth / (double) Math.max(1, mc.displayHeight))) {
                lookAt(p, friend, friend.at((float) p.partial));
            }
        } else if ((rehearsal || p.sustaining()) && OrathionStage.worldWard(p.scene) != null) {
            Friends.Friend veteran = p.effort.friends.veteran();
            boolean solo = p.effort.friends.helpers.isEmpty();
            // Ele está ali e não faz nada: sozinho com quem segura, depois da primeira volta; em grupo, antes da primeira ajuda.
            double watch = veteran == null || !solo && !p.effort.friends.unaided() ? -1 : age - (solo ? 54 : 72);
            if (watch >= 0 && watch < FriendRole.WATCH_TICKS) lookAt(p, veteran, watch);
            else if (p.effort.friends.unaided()) {
                // Antes do primeiro amigo: a tela se partindo de ponta a ponta, e quem a segura cedendo embaixo dela.
                if (age < 20) PlanetWard.skim(sample, 54 + age * 1.6);
                else if (age < 44) PlanetWard.breaking(sample, age - 20);
                else if (age < 90) face(p, time, age, SoloEffort.FACE + (age - 44) * 1.1);
                else PlanetWard.orbit(sample, age);
            } else if (p.effort.friends.together((float) p.partial) >= 0) PlanetWard.together(sample, p.effort.friends.together((float) p.partial));
            else if (!solo || age >= 190) PlanetWard.orbit(sample, age);
            else if (age < 54) PlanetWard.crane(sample, age);
            else if (age < 71) PlanetWard.skim(sample, 54 + (age - 54) * 1.8);
            else if (age < SoloEffort.FACE) PlanetWard.breaking(sample, age - 71);
            else if (age < 112) face(p, time, age, SoloEffort.FACE + (age - SoloEffort.FACE) * 1.2);
            else PlanetWard.rally(sample, age - 112);
        }
        Vec3 pos = toWorld(p, sample.pos);
        Vec3 look = toWorld(p, sample.look);
        if (p.scene.collide) pos = lerp(pos, look, pullAt(p, time));

        double dx = look.xCoord - pos.xCoord, dy = look.yCoord - pos.yCoord, dz = look.zCoord - pos.zCoord;
        double yaw = Math.toDegrees(Math.atan2(-dx, dz));
        double pitch = -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        double roll = sample.roll;

        for (Scene.Event e : p.scene.events) {
            if (p.review != null && !p.review.shake) break;
            if (e.type != Scene.Type.SHAKE || time < e.t || time >= e.t + e.duration) continue;
            // Tremor determinístico (igual para todos), enfraquecendo até o fim.
            double left = 1 - (time - e.t) / e.duration, power = e.strength * left * Math.sqrt(left);
            ScreenLook.quake(time + 11.3 * e.t, sway);
            yaw += power * sway[0];
            pitch += power * sway[1];
            roll += power * 0.6 * sway[2];
        }
        if (p.holding() || rehearsal && p.review.shake) {
            // Um leve balanço para a pausa não parecer travamento.
            double clock = time + (rehearsal ? age : p.held);
            double ramp = Math.min(1, (rehearsal ? age : p.holdAge) / 20.0);
            if (p.sustaining() || rehearsal) {
                // O peso do planeta: quanto mais perto de cair, mais a tela treme.
                Effort.View effort = p.effortAt(p.partial);
                double wave = effort.wave(p.scene, time, rehearsal ? clock : clock + p.partial);
                sample.fov += 3.2 * wave;
                double hit = effort.stress.hold < 0 ? 0 : Math.pow(1 - effort.stress.hold, 2);
                sample.fov += 4 * hit;
                double strain = ramp * (.13 + .42 * effort.danger + .58 * wave + .34 * effort.stress.crisis + 1.5 * hit
                        + .9 * effort.stress.breaking());
                ScreenLook.quake(clock, sway);
                yaw += strain * sway[0];
                pitch += strain * sway[1];
                roll += 0.5 * strain * sway[2];
            }
            yaw += 0.35 * ramp * Math.sin(clock * 0.07);
            pitch += 0.2 * ramp * Math.sin(clock * 0.05 + 1.3);
        }
        ScreenPass.from(sample, p.scene, time);
        if (ScreenLook.sample(p.scene.look, time, screenLook) && screenLook.hand > 0 && (p.review == null || p.review.shake)) {
            // Cada plano começa num ponto diferente do balanço; de longe ou com zoom, a mão pesa o que o quadro mostra.
            ScreenLook.sway(animation(p.partial) + 37 * p.scene.shotStart(time), screenLook.hand * sample.fov / 60, sway);
            yaw += sway[0];
            pitch += sway[1];
            roll += sway[2];
        }
        p.camera.setPose(pos.xCoord, pos.yCoord, pos.zCoord, (float) yaw,
                MathHelper.clamp_float((float) pitch, -90, 90));
        p.lastRoll = (float) roll;
        setRoll(p.lastRoll);

        float userFov = Math.max(1, mc.gameSettings.fovSetting);
        setFov(p, (float) (sample.fov / userFov));
    }

    /** A vez de um amigo: a câmera da cena dele, com a âncora na marca, espelhada para quem está à esquerda. */
    private void lookAt(Playback p, Friends.Friend friend, double age) {
        Scene act = p.effort.friends.act(friend.role);
        if (act == null) return;
        act.sample(age, sample);
        int side = friend.mark[0] < 0 ? -1 : 1;
        for (double[] point : new double[][] { sample.pos, sample.look }) {
            point[0] = point[0] * side + friend.mark[0];
            point[2] += friend.mark[1];
        }
        sample.roll *= side;
    }

    private static Vec3 toWorld(Playback p, double[] local) {
        double[] offset = new double[3];
        Scene.rotate(local, p.yaw, offset);
        return Vec3.createVectorHelper(p.x + offset[0], p.y + offset[1], p.z + offset[2]);
    }

    // Blocos entre a câmera e o ponto observado são ignorados de propósito: a câmera
    // só recua quando o próprio caminho dela entra em um bloco opaco.
    private double pullAt(final Playback p, double time) {
        return Clearance.pull(new Clearance.Needed() {
            @Override
            public double at(int tick) {
                if (p.blocked[tick] < 0) p.blocked[tick] = blockedFraction(p, tick);
                return p.blocked[tick];
            }
        }, time, p.scene.shotStart(time), p.scene.shotEnd(time));
    }

    /** Menor fração em direção ao ponto observado em que a câmera fica fora de blocos. */
    private double blockedFraction(Playback p, int tick) {
        p.scene.sample(tick, probe);
        Vec3 pos = toWorld(p, probe.pos);
        Vec3 look = toWorld(p, probe.look);
        double length = pos.distanceTo(look);
        for (double step = 0; step <= length - 1; step += 0.25) {
            double fraction = step / length;
            Vec3 point = lerp(pos, look, fraction);
            if (Space.isClear(p.world, point.xCoord, point.yCoord, point.zCoord)) return fraction;
        }
        // Sem ponto livre no caminho: é melhor manter o enquadramento da cena.
        return 0;
    }

    private static Vec3 lerp(Vec3 from, Vec3 to, double fraction) {
        return Vec3.createVectorHelper(
                from.xCoord + (to.xCoord - from.xCoord) * fraction,
                from.yCoord + (to.yCoord - from.yCoord) * fraction,
                from.zCoord + (to.zCoord - from.zCoord) * fraction);
    }

    /** O jogo suaviza a abertura por uns ticks, e num corte sobrava o zoom do plano anterior. Aqui ela vale na hora. */
    private void setFov(Playback p, float scale) {
        p.userFovScale = scale;
        setFovRaw(scale);
    }

    private void setFovRaw(float scale) {
        if (fovUnavailable) return;
        try {
            if (fovHand == null) {
                prevFovHand = ReflectionHelper.findField(EntityRenderer.class, "fovModifierHandPrev", "field_78506_S");
                fovHand = ReflectionHelper.findField(EntityRenderer.class, "fovModifierHand", "field_78507_R");
            }
            fovHand.setFloat(mc.entityRenderer, scale);
            prevFovHand.setFloat(mc.entityRenderer, scale);
        } catch (Exception e) {
            fovUnavailable = true;
            AMCinematics.log.warn("Abertura imediata da câmera indisponível: " + e);
        }
    }

    private void setRoll(float roll) {
        if (rollUnavailable) return;
        try {
            if (camRoll == null) {
                camRoll = ReflectionHelper.findField(EntityRenderer.class, "camRoll", "field_78495_O");
                prevCamRoll = ReflectionHelper.findField(EntityRenderer.class, "prevCamRoll", "field_78505_P");
            }
            camRoll.setFloat(mc.entityRenderer, roll);
            prevCamRoll.setFloat(mc.entityRenderer, roll);
        } catch (Exception e) {
            rollUnavailable = true;
            AMCinematics.log.warn("Rotação lateral da câmera indisponível: " + e);
        }
    }

    // As partículas são orientadas pela rotação do jogador (ActiveRenderInfo),
    // então ele a empresta da câmera até o primeiro ajuste de neblina do frame,
    // que acontece antes de as entidades serem desenhadas.
    private void borrowLook(CameraEntity camera) {
        returnLook();
        realYaw = mc.thePlayer.rotationYaw;
        realPitch = mc.thePlayer.rotationPitch;
        mc.thePlayer.rotationYaw = camera.rotationYaw;
        mc.thePlayer.rotationPitch = camera.rotationPitch;
        lookBorrowed = true;
    }

    private void returnLook() {
        if (!lookBorrowed) return;
        lookBorrowed = false;
        if (mc.thePlayer != null) {
            mc.thePlayer.rotationYaw = realYaw;
            mc.thePlayer.rotationPitch = realPitch;
        }
    }

    @SubscribeEvent(receiveCanceled = true)
    public void onFogSetup(EntityViewRenderEvent.FogDensity event) {
        returnLook();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onFov(FOVUpdateEvent event) {
        if (active != null) event.newfov = active.userFovScale;
        else if (cameraBlend.active()) event.newfov = blendSample.fovScale;
    }

    // ---------------------------------------------------------------- bloqueios

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) {
        if (active == null) return;
        boolean pressed = Keyboard.getEventKeyState();
        int code = Keyboard.getEventKey();
        KeyBinding.unPressAllKeys();
        if (pressed && mc.currentScreen == null && active.review != null && code != skipKey.getKeyCode()) {
            if (code == Keyboard.KEY_BACK) {
                end(false);
                return;
            }
            try {
                DirectorReview review = active.review;
                if (review.key(code, active.camera, active.player.getCommandSenderName())) openReview(review, active.yaw);
                else active.elapsed = review.sceneTick();
            } catch (RuntimeException e) {
                fail(e);
            }
        } else if (pressed) handle(code);
    }

    /** Tecla ou botão do mouse apertado durante a cena. */
    private void handle(int code) {
        if (code == skipKey.getKeyCode() && active.canSkip()) end(true);
        else if (active.locked()) playKey(code);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onMouse(MouseEvent event) {
        // Com uma tela aberta, o evento precisa chegar até ela.
        if (active == null || mc.currentScreen != null) return;
        event.setCanceled(true);
        // Botões do mouse usam códigos negativos (botão - 100).
        if (event.buttonstate && event.button >= 0) handle(event.button - 100);
    }

    @SubscribeEvent
    public void onGui(GuiOpenEvent event) {
        if (active == null) return;
        if (active.review != null && active.review.capturing() && event.gui != null) {
            end(false);
            return;
        }
        if (event.gui instanceof GuiContainer && active.locked()) event.setCanceled(true);
        else if (event.gui instanceof GuiGameOver || event.gui instanceof GuiContainer) end(true);
    }

    /** Tela preta entre chegar ao lugar do Orathion e a cena, e recolhimento suave do letterbox no blend-out. */
    @SubscribeEvent
    public void onVeil(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) return;
        int w = event.resolution.getScaledWidth(), h = event.resolution.getScaledHeight();
        if (veil > 0 || wake > 0) {
            double left = Math.max(0, wake - event.partialTicks) / WAKE_TICKS;
            int alpha = (int) (255 * Math.max(Math.min(1, veil / 6.0), left * left * (3 - 2 * left)));
            Gui.drawRect(0, 0, w, h, alpha << 24);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glColor4f(1, 1, 1, 1);
        }
        if (active == null && cameraBlend.active() && blendSample.letterbox > 0.002) {
            int bar = (int) Math.round(h * blendSample.letterbox);
            if (bar > 0) {
                Gui.drawRect(0, 0, w, bar, 0xFF000000);
                Gui.drawRect(0, h - bar, w, h, 0xFF000000);
                GL11.glEnable(GL11.GL_BLEND);
                GL11.glColor4f(1, 1, 1, 1);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onHud(RenderGameOverlayEvent.Pre event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) return;
        if (active == null) {
            if (cameraBlend.active() && blendSample.postFade > 0.01F && cameraBlend.scene() != null) {
                ScreenPass.draw(mc, cameraBlend.scene(), cameraBlend.endTick(), cameraBlend.endTick(), blendSample.postFade);
                mc.entityRenderer.setupOverlayRendering();
            }
            return;
        }
        event.setCanceled(true);
        // É o HUD que prepara a projeção 2D. Sem isto, o menu aberto com Esc seria
        // desenhado na projeção 3D e apareceria só como uma mancha preta.
        mc.entityRenderer.setupOverlayRendering();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onHand(RenderHandEvent event) {
        if (active != null || cameraBlend.active()) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onBlockOutline(DrawBlockHighlightEvent event) {
        if (active != null || cameraBlend.active()) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onNameTag(RenderLivingEvent.Specials.Pre event) {
        if (active != null || cameraBlend.active()) event.setCanceled(true);
    }

    /** Esconde a mão/HUD no pipeline de mundo (incl. Iris HandRenderer) sem alterar a preferência do jogador. */
    private void borrowHideGui() {
        if (hideGuiBorrowed || mc.gameSettings == null) return;
        savedHideGui = mc.gameSettings.hideGUI;
        mc.gameSettings.hideGUI = true;
        hideGuiBorrowed = true;
    }

    private void returnHideGui() {
        if (!hideGuiBorrowed) return;
        hideGuiBorrowed = false;
        if (mc.gameSettings != null) mc.gameSettings.hideGUI = savedHideGui;
    }
}

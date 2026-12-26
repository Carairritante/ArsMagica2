package am2.cinematics.ritual;

import am2.cinematics.network.CallMessage;
import am2.cinematics.network.Net;
import am2.cinematics.network.RitualReportMessage;
import am2.cinematics.network.RitualReportMessage.Line;
import am2.cinematics.server.CinematicServer;
import am2.network.AMNetHandler;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;

/**
 * A voz que quem termina a World Fusion escuta. Ouvir mais leva direto ao Orathion, sem
 * o ritual dele; ir embora, demorar ou ainda não estar pronto deixa só o nome dele anotado
 * no Compêndio, e é pelo ritual que se volta a chamá-lo.
 */
final class OrathionVoice {
    /** A página do Compêndio: só o nome dele, o nível recomendado e a mão. */
    static final String ENTRY = "BossOrathion";
    /** Entre a fusão e a voz; entre a resposta e a anotação; e depois de entrar no jogo. */
    private static final int SPEAK_TICKS = 50, NOTE_TICKS = 40, LOGIN_TICKS = 100;
    /** Até onde o jogador pode se afastar do altar sem calar a voz. */
    private static final int EARSHOT = 24;
    private static final String NOTED_TAG = "amcinematicsOrathionAnotado";

    private enum State { SILENT, SPEAKING, NOTING }

    private static final class Whisper {
        State state = State.SILENT;
        int ticks, call, dimension, x, y, z;
        boolean practice;
    }

    private final OrathionRitual ritual;
    private final Map<UUID, Whisper> whispers = new HashMap<UUID, Whisper>();

    OrathionVoice(OrathionRitual ritual) {
        this.ritual = ritual;
    }

    /** O jogador acabou a fusão neste altar. */
    void speak(EntityPlayerMP player, int x, int y, int z, boolean practice) {
        Whisper w = new Whisper();
        w.ticks = SPEAK_TICKS;
        w.dimension = player.dimension;
        w.x = x;
        w.y = y;
        w.z = z;
        w.practice = practice;
        whispers.put(player.getUniqueID(), w);
    }

    void tick() {
        for (Map.Entry<UUID, Whisper> e : new ArrayList<Map.Entry<UUID, Whisper>>(whispers.entrySet())) {
            EntityPlayerMP player = CinematicServer.find(e.getKey());
            Whisper w = e.getValue();
            if (player == null) {
                // Saiu do jogo: a anotação espera ele voltar.
                whispers.remove(e.getKey());
            } else if (w.state == State.NOTING) {
                // Quem foi levado só anota quando volta para casa.
                if (player.isEntityAlive() && !ritual.busy(e.getKey()) && --w.ticks <= 0) {
                    whispers.remove(e.getKey());
                    if (!w.practice) note(player);
                }
            } else if (!near(player, w)) {
                if (w.state == State.SPEAKING) hush(player, w);
                writeDown(w);
            } else if (--w.ticks <= 0) {
                if (w.state == State.SILENT) {
                    w.state = State.SPEAKING;
                    w.ticks = OrathionRitual.CALL_TICKS;
                    w.call = ritual.nextCall();
                    Net.channel.sendTo(new CallMessage(w.call, w.ticks, player.getCommandSenderName(), true), player);
                    OrathionRitual.ask(player, new ChatComponentTranslation("amcinematics.orathion.voz.fala"),
                            EnumChatFormatting.GOLD, "amcinematics.orathion.voz.ouvir", "amcinematics.orathion.voz.partir", w.call);
                } else {
                    leave(player, w);
                }
            }
        }
    }

    /** A resposta do jogador; falso se ela não era para a voz. */
    boolean answer(EntityPlayerMP player, int call, boolean accepted) {
        Whisper w = whispers.get(player.getUniqueID());
        if (w == null || w.state != State.SPEAKING || w.call != call) return false;
        if (!accepted) {
            leave(player, w);
            return true;
        }
        hush(player, w);
        writeDown(w);
        List<Line> missing = w.practice ? new ArrayList<Line>() : ritual.unready(player);
        if (missing.isEmpty()) {
            ritual.take(player, w.x, w.y, w.z, w.practice);
        } else {
            OrathionRitual.tell(player, EnumChatFormatting.GOLD, "amcinematics.orathion.voz.verde");
            Net.channel.sendTo(new RitualReportMessage(missing), player);
        }
        return true;
    }

    /** Quem já tinha feito a fusão antes de a voz existir também recebe a anotação. */
    void loggedIn(EntityPlayerMP player, boolean fused) {
        if (!fused || persisted(player).getBoolean(NOTED_TAG)) return;
        Whisper w = new Whisper();
        w.state = State.NOTING;
        w.ticks = LOGIN_TICKS;
        whispers.put(player.getUniqueID(), w);
    }

    void clear() {
        whispers.clear();
    }

    private void leave(EntityPlayerMP player, Whisper w) {
        hush(player, w);
        OrathionRitual.tell(player, EnumChatFormatting.GRAY, "amcinematics.orathion.voz.cala");
        writeDown(w);
    }

    private static void hush(EntityPlayerMP player, Whisper w) {
        Net.channel.sendTo(new CallMessage(w.call, 0, "", true), player);
    }

    private static void writeDown(Whisper w) {
        w.state = State.NOTING;
        w.ticks = NOTE_TICKS;
    }

    private static boolean near(EntityPlayerMP player, Whisper w) {
        return player.isEntityAlive() && player.dimension == w.dimension
                && player.getDistanceSq(w.x + 0.5, w.y, w.z + 0.5) < EARSHOT * EARSHOT;
    }

    private static void note(EntityPlayerMP player) {
        NBTTagCompound data = persisted(player);
        boolean known = data.getBoolean(NOTED_TAG);
        data.setBoolean(NOTED_TAG, true);
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, data);
        // O Compêndio guarda isto no computador do jogador: repetir não faz mal.
        AMNetHandler.INSTANCE.sendCompendiumUnlockPacket(player, ENTRY, false);
        if (!known) OrathionRitual.tell(player, EnumChatFormatting.LIGHT_PURPLE, "amcinematics.orathion.voz.anotou");
    }

    private static NBTTagCompound persisted(EntityPlayer player) {
        return player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
    }
}

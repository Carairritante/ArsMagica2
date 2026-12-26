package am2.cinematics.ritual;

import am2.cinematics.network.CallMessage;
import am2.cinematics.network.Net;
import am2.cinematics.network.RitualReportMessage;
import am2.cinematics.network.RitualReportMessage.Line;
import am2.cinematics.server.CinematicServer;
import am2.items.ItemsCommonProxy;
import am2.playerextensions.ExtendedProperties;
import am2.playerextensions.SkillData;
import am2.spell.SkillManager;
import am2.spell.SkillTreeManager;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.event.ClickEvent;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

/**
 * O chamado do Orathion: agachado, clique na esmeralda do círculo de World Fusion com
 * o Compêndio Arcano. Ele parte o céu, leva o jogador, e a mana dele chama os outros
 * magos do servidor, que podem recusar. A primeira vez é no fim da própria World
 * Fusion, sem este ritual ({@link OrathionVoice}).
 *
 * Só quem começa precisa cumprir os requisitos, e é ele quem segura o planeta
 * ({@link OrathionRun}). Depois da luta, ganhando ou perdendo, tudo o que o ritual pegou
 * ainda é devolvido: o prêmio dele não existe.
 */
public final class OrathionRitual {
    static final int CALL_TICKS = 20 * 30, MAX_GUESTS = 4;
    private static final int ESSENCES = 11, NOTICE_TICKS = 20, ALTAR_SPACING = 8, GUARDIANS = 10;
    private static final String OFFERING_TAG = "amcinematicsOfertaOrathion";
    private static final String SEEN_TAG = "amcinematicsOrathionVistas", VICTOR_TAG = "amcinematicsOrathionVencido";

    private static final class Answer {
        final UUID player;
        final int call;
        final boolean accepted;

        Answer(UUID player, int call, boolean accepted) {
            this.player = player;
            this.call = call;
            this.accepted = accepted;
        }
    }

    private final Am2Ritual am2;
    private final int minimumLevel;
    private final List<OrathionRun> runs = new ArrayList<OrathionRun>();
    private final ConcurrentLinkedQueue<Answer> answers = new ConcurrentLinkedQueue<Answer>();
    private final Map<UUID, Integer> noticed = new java.util.HashMap<UUID, Integer>();
    private final OrathionVoice voice = new OrathionVoice(this);
    private int lastCall;

    public OrathionRitual(FusionReward reward, int minimumLevel) {
        this.am2 = reward.am2;
        this.minimumLevel = minimumLevel;
    }

    // LOW: proteções de área e a própria cinemática cancelam antes.
    @SubscribeEvent(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent event) {
        if (event.world.isRemote || event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK
                || !(event.entityPlayer instanceof EntityPlayerMP) || event.entityPlayer instanceof FakePlayer
                || !Activation.callsOrathion(event.world, event.entityPlayer, event.x, event.y, event.z)) return;
        event.setCanceled(true);
        attempt((EntityPlayerMP) event.entityPlayer, event.x, event.y, event.z);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Answer answer;
        while ((answer = answers.poll()) != null) answer(answer);
        for (OrathionRun run : new ArrayList<OrathionRun>(runs)) run.update();
        voice.tick();
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        for (OrathionRun run : new ArrayList<OrathionRun>(runs)) run.loggedOut((EntityPlayerMP) event.player);
    }

    /** Uma oferta sem ritual em andamento só sobra se o servidor caiu: devolve tudo. */
    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.player instanceof EntityPlayerMP && find(event.player.getUniqueID()) == null) {
            refund((EntityPlayerMP) event.player);
            voice.loggedIn((EntityPlayerMP) event.player, ExtendedProperties.For(event.player).hasRitual);
        }
    }

    /** Resposta ao chamado; vem da thread de rede ou do comando. */
    public void queueAnswer(UUID player, int call, boolean accepted) {
        answers.add(new Answer(player, call, accepted));
    }

    private void answer(Answer answer) {
        EntityPlayerMP player = CinematicServer.find(answer.player);
        if (player == null || voice.answer(player, answer.call, answer.accepted)) return;
        for (OrathionRun run : runs) {
            if (run.call != answer.call || !run.invited(answer.player)) continue;
            Net.channel.sendTo(new CallMessage(run.call, 0, ""), player);
            if (!answer.accepted) {
                run.forget(answer.player);
                tell(player, EnumChatFormatting.GRAY, "amcinematics.orathion.recusou");
            } else if (!player.isEntityAlive() || find(answer.player) != null) {
                tell(player, EnumChatFormatting.GRAY, "amcinematics.orathion.agora_nao");
            } else {
                run.accept(player);
            }
            return;
        }
        tell(player, EnumChatFormatting.GRAY, "amcinematics.orathion.tarde");
    }

    private void attempt(EntityPlayerMP player, int x, int y, int z) {
        if (find(player.getUniqueID()) != null) return;
        refund(player);
        for (OrathionRun run : runs) {
            if (run.dimension == player.dimension && Math.abs(run.x - x) < ALTAR_SPACING
                    && Math.abs(run.z - z) < ALTAR_SPACING) {
                if (mayNotify(player)) tell(player, EnumChatFormatting.GRAY, "amcinematics.ritual.ocupado");
                return;
            }
        }
        List<Line> missing = unready(player);
        if (!player.worldObj.canBlockSeeTheSky(x, y + 1, z)) missing.add(Line.text("amcinematics.ritual.falta.ceu"));
        if (!am2.circleComplete(player.worldObj, x, y, z)) missing.add(Line.text("amcinematics.ritual.falta.circulo"));
        Map<EntityItem, Integer> offering = new IdentityHashMap<EntityItem, Integer>();
        for (ItemStack lacking : gather(player.worldObj, x, y, z, offering)) missing.add(Line.item(lacking));
        if (!missing.isEmpty()) {
            if (mayNotify(player)) Net.channel.sendTo(new RitualReportMessage(missing), player);
            return;
        }
        OrathionRun run = new OrathionRun(this, nextCall(), player, x, y, z, false, Collections.<FriendRole>emptyList(), false);
        if (!run.ready()) {
            tell(player, EnumChatFormatting.RED, "amcinematics.ritual.cena");
            return;
        }
        // O círculo e os blocos ficam: só as essências e o Compêndio saem.
        NBTTagCompound data = persisted(player);
        data.setTag(OFFERING_TAG, Offering.take(null, player, player.worldObj, x, y, z, offering,
                !player.capabilities.isCreativeMode));
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, data);
        runs.add(run);
        run.begin(OrathionRun.Stage.CALL);
    }

    /** O que falta ao próprio jogador para enfrentar o Orathion; vazio se ele está pronto. */
    List<Line> unready(EntityPlayerMP player) {
        List<Line> missing = new ArrayList<Line>();
        ExtendedProperties magic = ExtendedProperties.For(player);
        if (magic.getMagicLevel() < minimumLevel) {
            missing.add(Line.text("amcinematics.ritual.falta.nivel", minimumLevel, magic.getMagicLevel()));
        }
        if (!magic.hasRitual) missing.add(Line.text("amcinematics.orathion.falta.fusao"));
        int beaten = guardiansBeaten(magic);
        if (beaten < GUARDIANS) missing.add(Line.text("amcinematics.orathion.falta.guardioes", beaten, GUARDIANS));
        if (!knowsManaShield(player)) missing.add(Line.text("amcinematics.orathion.falta.escudo"));
        return missing;
    }

    int nextCall() {
        return ++lastCall;
    }

    /** A World Fusion terminou neste altar: a voz fala com quem a fez. */
    void fused(EntityPlayerMP player, int x, int y, int z) {
        if (find(player.getUniqueID()) == null) voice.speak(player, x, y, z, false);
    }

    /** Quem quis ouvir a voz é levado sem ritual nem oferta. */
    void take(EntityPlayerMP player, int x, int y, int z, boolean practice) {
        if (find(player.getUniqueID()) != null) return;
        OrathionRun run = new OrathionRun(this, nextCall(), player, x, y, z, practice, Collections.<FriendRole>emptyList(), true);
        if (!run.ready()) {
            tell(player, EnumChatFormatting.RED, "amcinematics.ritual.cena");
            return;
        }
        runs.add(run);
        run.begin(OrathionRun.Stage.CALL);
    }

    /** Faz a voz falar como se a fusão tivesse acabado agora, sem requisitos (comando de operador). */
    public void practiceVoice(EntityPlayerMP player) {
        if (find(player.getUniqueID()) != null) {
            throw new IllegalArgumentException(player.getCommandSenderName() + " já está com o Orathion");
        }
        double[] at = CinematicServer.findAltar(player, "minecraft:emerald_block");
        voice.speak(player, (int) Math.floor(at[0]), (int) at[1], (int) Math.floor(at[2]), true);
    }

    /**
     * Mostra as cenas sem requisitos nem oferta, a partir de uma delas (comando de operador).
     *
     * @throws IllegalArgumentException se não der para começar
     */
    public void practice(EntityPlayerMP player, String from) {
        if (find(player.getUniqueID()) != null) {
            throw new IllegalArgumentException(player.getCommandSenderName() + " já está com o Orathion");
        }
        List<FriendRole> doubles = doubles(from);
        OrathionRun.Stage stage = doubles == null ? OrathionRun.Stage.named(from) : OrathionRun.Stage.PLANET;
        if (doubles == null) doubles = Collections.emptyList();
        if (stage == null) throw new IllegalArgumentException("cenas: " + OrathionRun.Stage.names());
        int x = (int) Math.floor(player.posX), y = (int) Math.floor(player.boundingBox.minY), z = (int) Math.floor(player.posZ);
        if (stage == OrathionRun.Stage.CALL) {
            double[] at = CinematicServer.findAltar(player, "minecraft:emerald_block");
            x = (int) Math.floor(at[0]);
            y = (int) at[1];
            z = (int) Math.floor(at[2]);
        }
        OrathionRun run = new OrathionRun(this, nextCall(), player, x, y, z, true, doubles, false);
        if (!run.ready()) throw new IllegalArgumentException("uma das cenas está com erro; veja o log");
        runs.add(run);
        run.begin(stage);
    }

    /**
     * Faz o Orathion da luta em que o jogador está usar um ataque agora (comando de operador).
     *
     * @throws IllegalArgumentException se não houver luta
     */
    public void attack(EntityPlayerMP player, int which) {
        OrathionRun run = find(player.getUniqueID());
        if (run == null || run.fight() == null) throw new IllegalArgumentException("comece com /orathion treino luta");
        run.fight().force(which);
    }

    /**
     * "ajuda" ou "ajuda:agua,terra": a cena do planeta com dublês nos papéis dos amigos.
     *
     * @return nulo se não é isso que foi pedido
     */
    private static List<FriendRole> doubles(String from) {
        if (!from.equals("ajuda") && !from.startsWith("ajuda:")) return null;
        List<FriendRole> out = new ArrayList<FriendRole>();
        for (String name : (from.equals("ajuda") ? "veterano,agua,terra,raio" : from.substring(6)).split(",")) {
            FriendRole role = FriendRole.named(name.trim());
            if (role == null) throw new IllegalArgumentException("papéis: mana, agua, gelo, terra, natureza, ar, raio, veterano");
            out.add(role);
        }
        return out;
    }

    /** Quem já completou o ritual e venceu o Orathion. */
    static boolean isVictor(EntityPlayer player) {
        return persisted(player).getBoolean(VICTOR_TAG);
    }

    static void markVictor(EntityPlayer player) {
        NBTTagCompound data = persisted(player);
        data.setBoolean(VICTOR_TAG, true);
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, data);
    }

    /** O ritual em que o jogador está, chamando ou ajudando, ou nulo. */
    private OrathionRun find(UUID player) {
        for (OrathionRun run : runs) {
            if (run.has(player)) return run;
        }
        return null;
    }

    boolean busy(UUID player) {
        return find(player) != null;
    }

    /** Todos já saíram da arena. Ninguém perde nada: ainda não há prêmio. */
    void finished(OrathionRun run) {
        runs.remove(run);
        EntityPlayerMP host = CinematicServer.find(run.host);
        if (host == null) return;
        refund(host);
        tell(host, EnumChatFormatting.GOLD, "amcinematics.orathion.fim");
    }

    private void refund(EntityPlayerMP player) {
        NBTTagCompound data = persisted(player);
        if (!data.hasKey(OFFERING_TAG)) return;
        Offering.refund(player, data.getCompoundTag(OFFERING_TAG));
        data.removeTag(OFFERING_TAG);
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, data);
    }

    static boolean seen(EntityPlayer player, OrathionRun.Stage stage) {
        return (persisted(player).getInteger(SEEN_TAG) & 1 << stage.ordinal()) != 0;
    }

    static void markSeen(EntityPlayer player, OrathionRun.Stage stage) {
        NBTTagCompound data = persisted(player);
        data.setInteger(SEEN_TAG, data.getInteger(SEEN_TAG) | 1 << stage.ordinal());
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, data);
    }

    /** O chamado chega como um cartão na tela e uma linha clicável no chat. */
    static void invite(EntityPlayerMP player, OrathionRun run) {
        Net.channel.sendTo(new CallMessage(run.call, CALL_TICKS, run.name), player);
        ask(player, new ChatComponentTranslation("amcinematics.orathion.chamado.texto", run.name), EnumChatFormatting.AQUA,
                "amcinematics.orathion.aceitar", "amcinematics.orathion.recusar", run.call);
    }

    /** Uma pergunta no chat com os dois botões que a respondem. */
    static void ask(EntityPlayerMP player, ChatComponentTranslation text, EnumChatFormatting color, String yes, String no,
            int call) {
        text.getChatStyle().setColor(color);
        text.appendText(" ");
        text.appendSibling(button(yes, EnumChatFormatting.GREEN, "/orathion aceitar " + call));
        text.appendText(" ");
        text.appendSibling(button(no, EnumChatFormatting.RED, "/orathion recusar " + call));
        player.addChatMessage(text);
    }

    private static ChatComponentTranslation button(String key, EnumChatFormatting color, String command) {
        ChatComponentTranslation text = new ChatComponentTranslation(key);
        text.getChatStyle().setColor(color).setBold(true)
                .setChatClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command));
        return text;
    }

    /** Quem já começou no Ars Magica: tem ao menos o primeiro nível mágico. */
    static boolean isMage(EntityPlayer player) {
        return ExtendedProperties.For(player).getMagicLevel() >= 1;
    }

    private static boolean knowsManaShield(EntityPlayer player) {
        return SkillData.For(player).isEntryKnown(
                SkillTreeManager.instance.getSkillTreeEntry(SkillManager.instance.getSkill("ManaShield")));
    }

    private static int guardiansBeaten(ExtendedProperties p) {
        boolean[] all = { p.guardian1, p.guardian2, p.guardian3, p.guardian4, p.guardian5, p.guardian6, p.guardian7,
                p.guardian8, p.guardian9, p.guardian10 };
        int count = 0;
        for (boolean beaten : all) {
            if (beaten) count++;
        }
        return count;
    }

    /** Uma essência de cada um dos dez elementos e uma Essência Pura, soltas junto do altar. */
    private List<ItemStack> gather(World world, int x, int y, int z, Map<EntityItem, Integer> offering) {
        int r = am2.reagentRadius();
        List<?> dropped = world.getEntitiesWithinAABB(EntityItem.class,
                AxisAlignedBB.getBoundingBox(x - r, y, z - r, x + r + 1, y + 2, z + r + 1));
        List<ItemStack> missing = new ArrayList<ItemStack>();
        for (int meta = 0; meta < ESSENCES; meta++) {
            boolean found = false;
            for (Object o : dropped) {
                EntityItem entity = (EntityItem) o;
                ItemStack stack = entity.getEntityItem();
                if (entity.isDead || offering.containsKey(entity) || stack.getItem() != ItemsCommonProxy.essence
                        || stack.getItemDamage() != meta) continue;
                offering.put(entity, 1);
                found = true;
                break;
            }
            if (!found) missing.add(new ItemStack(ItemsCommonProxy.essence, 1, meta));
        }
        return missing;
    }

    private boolean mayNotify(EntityPlayerMP player) {
        Integer last = noticed.get(player.getUniqueID());
        // ticksExisted recomeça quando o jogador renasce ou reconecta.
        if (last != null && player.ticksExisted >= last && player.ticksExisted - last < NOTICE_TICKS) return false;
        noticed.put(player.getUniqueID(), player.ticksExisted);
        return true;
    }

    private static NBTTagCompound persisted(EntityPlayer player) {
        return player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
    }

    /** Antes de o servidor salvar e fechar: todos voltam para casa com o que era deles. */
    public void shutdown() {
        for (OrathionRun run : new ArrayList<OrathionRun>(runs)) run.abort();
        runs.clear();
        voice.clear();
        answers.clear();
        noticed.clear();
    }

    static void tell(EntityPlayer player, EnumChatFormatting color, String key, Object... args) {
        ChatComponentTranslation text = new ChatComponentTranslation(key, args);
        text.getChatStyle().setColor(color);
        player.addChatMessage(text);
    }
}

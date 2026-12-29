package am2.bosses.orathion.client;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.audio.PositionedSound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Random;

/**
 * What the game's own way of playing sounds cannot do for Orathion: be heard from over a hundred blocks away,
 * go on for as long as something lasts, and give his place an air of its own.
 * Made by tools/guardians/orathion_sounds.py. Client thread only.
 */
@SideOnly(Side.CLIENT)
public final class OrathionSounds {
	/** The class of his dimension's provider, by name: the sounds do not need it to be there. */
	private static final String REALM = "am2.worldgen.orathion.OrathionWorldProvider";
	private static final String PREFIX = "arsmagica2:orathion.";
	/** From here on distance counts for a fifth. */
	private static final double NEAR = 24;
	private static final float REACH = 12;

	private static final Map<String, Loop> LOOPS = new HashMap<String, Loop>();
	private static final Random RANDOM = new Random();
	private static OrathionSounds instance;

	private int untilFar = 200;
	private static int chimeDelay, hitDelay, scoreIdle;
	private static Loop score;

	public static String language() {
		return OrathionLines.language(Minecraft.getMinecraft().gameSettings.language);
	}

	public static void confirm() {
		if (chimeDelay > 0) return;
		chimeDelay = 5;
		scene("impact.chime", .31F, 1F);
	}

	public static void slam() {
		if (hitDelay > 0) return;
		hitDelay = 4;
		scene("impact.fist", .48F, 1F);
	}

	private OrathionSounds(){
	}

	/** Called once, while the client starts. */
	public static void register(){
		if (instance != null) return;
		instance = new OrathionSounds();
		FMLCommonHandler.instance().bus().register(instance);
	}

	/** Heard everywhere at the same loudness and from no side: what belongs to a scene. A name with ":" is taken as it is. */
	public static void scene(String name, float volume, float pitch){
		Minecraft.getMinecraft().getSoundHandler().playSound(new Once(name, volume, pitch));
	}

	/** Heard from the side it comes from, across the whole arena. */
	public static void play(String name, double x, double y, double z, float pitch){
		Entity ear = Minecraft.getMinecraft().renderViewEntity;
		if (ear == null) return;
		double dx = x - ear.posX, dy = y - ear.posY, dz = z - ear.posZ;
		double distance = Math.sqrt(dx * dx + dy * dy + dz * dz), scale = distance < 1 ? 1 : heardFrom(distance) / distance;
		Minecraft.getMinecraft().getSoundHandler().playSound(new PositionedSoundRecord(new ResourceLocation(PREFIX + name), REACH, pitch,
				(float)(ear.posX + dx * scale), (float)(ear.posY + dy * scale), (float)(ear.posZ + dz * scale)));
	}

	/** How far away something at this distance sounds. */
	static double heardFrom(double distance){
		return distance <= NEAR ? distance : NEAR + (distance - NEAR) * 0.2D;
	}

	/**
	 * Keeps a sound going ("rift", "hold" or "void"). Call it every client tick for as long as it lasts, with the volume (0 to 1) and
	 * pitch (0.5 to 2) of the moment: it eases to them, and fades out by itself when the calls stop.
	 */
	public static void loop(String name, float volume, float pitch){
		Loop loop = LOOPS.get(name);
		// a change of world stops every sound without telling it, and one asked for with the volume at zero never starts
		if (loop != null && (loop.isDonePlaying() || loop.asked > 20 && !Minecraft.getMinecraft().getSoundHandler().isSoundPlaying(loop))) loop = null;
		if (loop == null){
			loop = new Loop(name, pitch);
			LOOPS.put(name, loop);
			Minecraft.getMinecraft().getSoundHandler().playSound(loop);
		}
		loop.wanted = Math.max(0, Math.min(1, volume));
		loop.wantedPitch = pitch;
		loop.sinceCall = 0;
		loop.asked++;
	}

	/**
	 * The music of a scene. Call it every client tick with what should be heard: another name, or the end of the calls, fades the last
	 * one out. A piece is timed to its scene, so one that would start more than {@code late} ticks after its place stays silent.
	 */
	public static void score(String name, float volume, boolean loop, int late){
		if (score == null || !score.name.equals(name)){
			score = new Loop(name, 1);
			score.name = name;
			score.ease = 30;
			score.repeat(loop);
			// it starts at its full loudness: the first beat is written, not eased in
			score.start(volume);
			if (late <= 4) Minecraft.getMinecraft().getSoundHandler().playSound(score);
		}
		score.wanted = volume;
		score.sinceCall = 0;
		scoreIdle = 0;
	}

	/** While a scene has music the game does not start one of its own. */
	public static boolean scoring(){
		return score != null;
	}

	@SubscribeEvent
	public void tick(TickEvent.ClientTickEvent event){
		if (event.phase != TickEvent.Phase.END) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (score != null && !mc.isGamePaused() && ++scoreIdle > 3) score = null;
		if (!mc.isGamePaused()) {
			if (chimeDelay > 0) chimeDelay--;
			if (hitDelay > 0) hitDelay--;
		}
		for (Iterator<Loop> it = LOOPS.values().iterator(); it.hasNext();) if (it.next().isDonePlaying()) it.remove();
		if (mc.theWorld == null || mc.thePlayer == null || mc.isGamePaused()) return;
		if (!REALM.equals(mc.theWorld.provider.getClass().getName())){
			untilFar = 200;
			return;
		}
		loop("void", 1, 1);
		if (--untilFar > 0) return;
		untilFar = 240 + RANDOM.nextInt(480);
		double angle = RANDOM.nextDouble() * Math.PI * 2;
		play("far", mc.thePlayer.posX + Math.cos(angle) * 110, mc.thePlayer.posY + 10, mc.thePlayer.posZ + Math.sin(angle) * 110,
				0.85F + RANDOM.nextFloat() * 0.3F);
	}

	/** Has no place. The game's own (func_147674_a) plays at a quarter of the volume. */
	private static final class Once extends PositionedSound {
		Once(String name, float volume, float pitch){
			super(new ResourceLocation(name.indexOf(':') < 0 ? PREFIX + name : name));
			this.volume = volume;
			field_147663_c = pitch;
			field_147666_i = ISound.AttenuationType.NONE;
		}
	}

	/** Has no place: the loops are made in stereo. */
	private static final class Loop extends MovingSound {
		/** Ticks from silence to full, and back. */
		private static final float EASE = 12;

		private String name;
		private float ease = EASE;

		float wanted, wantedPitch;
		/** Ticks since the last call, and calls since it was given to the game. */
		int sinceCall, asked;

		Loop(String name, float pitch){
			super(new ResourceLocation(PREFIX + name));
			repeat = true;
			field_147665_h = 0; // ticks between one time and the next
			field_147666_i = ISound.AttenuationType.NONE;
			field_147663_c = wantedPitch = pitch; // pitch
			volume = 0.01F; // the game does not start a silent sound
		}

		private void repeat(boolean again){
			repeat = again;
		}

		private void start(float loudness){
			volume = Math.max(0.01F, loudness);
		}

		@Override
		public void update(){
			// two ticks: whoever calls may come before or after the sounds in a tick
			boolean going = ++sinceCall <= 2;
			float to = going ? wanted : 0;
			volume = volume < to ? Math.min(to, volume + 1 / ease) : Math.max(to, volume - 1 / ease);
			field_147663_c += (wantedPitch - field_147663_c) * 0.2F;
			if (!going && volume <= 0) donePlaying = true;
		}
	}
}

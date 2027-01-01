package am2.client.guardian;

import am2.bosses.magic.SpellElement;
import am2.bosses.orathion.EntityOrathion;
import am2.bosses.orathion.client.OrathionLines;
import am2.bosses.orathion.client.OrathionSounds;
import am2.bosses.orathion.fight.CounterWindow;
import am2.bosses.orathion.fight.EntityOrathionLimb;
import am2.bosses.orathion.fight.OrathionRules;
import am2.bosses.orathion.fight.OrathionShow;
import am2.worldgen.orathion.OrathionRealm;
import am2.worldgen.orathion.OrathionSky;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import org.lwjgl.opengl.GL11;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

/** What the fight against Orathion does on the screen: the pictures its server asks for (OrathionShow), his bar and the colour of the sky. */
public final class OrathionEffects {
	static final float[] GOLD = {1F, .80F, .30F}, VIOLET = {.62F, .28F, 1F}, NIGHT = {.30F, .10F, .62F}, CYAN = {.38F, .86F, 1F};
	private static final int LAW_BREAKS = OrathionRules.LAW_BLOWS;

	private static World world;
	private static EntityOrathion boss;
	private static final Set<Integer> LIMBS = new HashSet<Integer>();
	private static double shownHealth = 1D, spentSince = -1D;
	private static int phase;

	/** Seconds between two blows that may turn the picture to ink, and what the others may do at most. */
	private static final double INK_REST = 4D, CALM = .45D;
	private static double inked = -INK_REST;
	private static String who = "", what = "";
	private static float[] whose = GOLD;
	private static double named = -10D, bannerDuration = 2.8D;
	private static double shieldPromptAt = -10D;
	private static final double SHIELD_PROMPT_SECONDS = 5.5D;
	private static int pendingPhaseBanner;
	private static int lastPhaseBannerShown;
	private static boolean inCutscene;

	private static boolean fighting() { return boss() != null && boss.getFightPhase() > 0; }

	/** Chamado quando uma cinemática começa na arena do Orathion para segurar banners de fase enquanto o HUD está oculto. */
	public static void onCutsceneStart() {
		inCutscene = true;
		if (phase >= 1 && phase <= 3 && (lastPhaseBannerShown != phase || GuardianDraw.now() - named < 2.0D)) {
			pendingPhaseBanner = phase;
			named = -10D;
		}
	}

	/** Chamado ao sair de uma cena na arena do Orathion para mostrar o banner de fase pendente e lembrar do Mana Shield. */
	public static void onCutsceneExit() {
		inCutscene = false;
		shieldPromptAt = GuardianDraw.now();
		int target = pendingPhaseBanner;
		if (target == 0 && phase >= 1 && phase <= 3 && lastPhaseBannerShown != phase) {
			target = phase;
		}
		if (target >= 1 && target <= 3) {
			pendingPhaseBanner = 0;
			showPhaseBannerNow(target);
		}
	}

	private static void showPhaseBannerNow(int p) {
		float[] tint = p == 1 ? VIOLET : p == 2 ? GOLD : CYAN;
		lastPhaseBannerShown = p;
		who = say("phase." + p + ".banner");
		what = say("phase." + p + ".hint");
		whose = tint;
		bannerDuration = 4.8D;
		named = GuardianDraw.now();
	}

	/** Helper puro para testes unitários: decide se um banner de fase deve abrir imediatamente ou aguardar a saída da cena. */
	static boolean shouldDeferPhaseBanner(boolean cutsceneActive) {
		return cutsceneActive;
	}

	/** How hard a blow may hit the screen here. With all the Guardians on the disc none of them flashes it. */
	static double bearable(double strength) {
		if (strength < .5D || !fighting()) return strength;
		double now = GuardianDraw.now();
		if (boss.getGuardians() > 3 || now - inked < INK_REST) return CALM;
		inked = now;
		return strength;
	}

	/** A name shown under his bar. False when he is not fighting: then it takes the whole screen. */
	static boolean banner(String name, String title, float[] colour) {
		return banner(name, title, colour, 2.8D);
	}

	private static boolean banner(String name, String title, float[] colour, double duration) {
		if (!fighting()) return false;
		who = name;
		what = title;
		whose = colour;
		bannerDuration = duration;
		named = GuardianDraw.now();
		return true;
	}

	/** Orathion in this world, or null. */
	static EntityOrathion boss() { return boss != null && !boss.isDead && boss.worldObj == Minecraft.getMinecraft().theWorld ? boss : null; }

	private static String say(String key, Object... args) { return StatCollector.translateToLocalFormatted("am2.orathion." + key, args); }

	static void show(Minecraft mc, int kind, int id, int seed, double[] v) {
		World world = mc.theWorld;
		double x = v[0], y = v[1], z = v[2];
		switch (kind) {
			case OrathionShow.AIM:
				EarthEffects.add(new OrathionScenes.Landing(x, y, z, v[3], v[4] / 20D));
				break;
			case OrathionShow.IMPACT: {
				double power = v[3];
				if (v[4] > 0) {
					OrathionSounds.slam();
					EarthEffects.add(new OrathionSparks(x, y, z));
				}
				EarthEffects.add(new EarthScenes.Blow(x, y, z, power, GOLD));
				EarthEffects.add(new EarthScenes.Cracks(world, seed, x, y, z, 6D + 8D * power, 10 + (int)(4 * power), GOLD, 4D));
				EarthEffects.add(new EarthScenes.Slabs(world, seed, x, y, z, 3D + 4D * power));
				if (v[4] > 0) EarthEffects.add(new EarthScenes.Wave(x, y, z, v[4], GOLD));
				GuardianBits.burst(world, x, y, z, Math.min(2D, power), GOLD);
				if (v.length > 5 && v[5] > 0) EarthEffects.add(new OrathionBlows.Weight(x, y, z, v[5], GOLD));
				GuardianScreen.hit(x, y, z, Math.min(1.1D, power * .75D) * EarthEffects.felt(mc, x, y, z, 70), GOLD);
				break;
			}
			case OrathionShow.PLANET:
				EarthEffects.add(new EarthScenes.Aim(x, y, z, v[3], v[4] / 20D));
				EarthEffects.add(new OrathionScenes.Planet(seed, x, y, z, v[4], (int)v[5]));
				break;
			case OrathionShow.LINE:
				EarthEffects.add(new OrathionScenes.Line(x, y, z, v[3], v[4], v[5], v[6], v[7] / 20D, v.length > 8 ? v[8] / 20D : 0));
				break;
			case OrathionShow.GAZE: {
				OrathionScenes.Gaze gaze = null;
				for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof OrathionScenes.Gaze) gaze = (OrathionScenes.Gaze)s;
				if (gaze == null) EarthEffects.add(gaze = new OrathionScenes.Gaze(x, y, z));
				gaze.look(x, y, z, v[3] > 0);
				break;
			}
			case OrathionShow.SHELTER:
				EarthEffects.add(new OrathionScenes.Shelter(x, y, z, v[3], v[4] / 20D));
				break;
			case OrathionShow.HUNT:
				EarthEffects.add(new OrathionScenes.Hunt(id, x, y, z, v[3], v[4] / 20D));
				break;
			case OrathionShow.THREAD:
				EarthEffects.add(new OrathionScenes.Thread(id, x, y, z));
				EarthEffects.add(new EarthScenes.Blow(x, y, z, .9D, GOLD));
				break;
			case OrathionShow.BREAK:
				EarthEffects.add(new ArcaneScenes.Shards(x, y, z, .5D * v[3], (int)(26 * v[3]), 4D + 2.2D * v[3], .16D + .09D * v[3], 1.3D, GOLD));
				EarthEffects.add(new EarthScenes.Blow(x, y - 1D, z, .22D * v[3], GOLD));
				for (int i = GuardianBits.many((int)(18 * v[3])); i > 0; i--) GuardianBits.mote(x + GuardianBits.jitter(v[3]), y + GuardianBits.jitter(v[3]), z + GuardianBits.jitter(v[3]), GuardianBits.jitter(3), 2.5D, GuardianBits.jitter(3), 1.6D, .10D, GOLD);
				break;
			case OrathionShow.STOP:
				EarthEffects.add(new OrathionScenes.Stop(x, y, z, v[3] / 20D));
				break;
			case OrathionShow.STOP_END:
				for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof OrathionScenes.Stop) ((OrathionScenes.Stop)s).end(v[3] > 0);
				if (v[3] <= 0) GuardianScreen.hit(x, y, z, 1.2D, VIOLET);
				break;
			case OrathionShow.LAW: {
				int law = (int)v[3];
				float[] tint = v[4] > 0 ? GuardianDraw.rgb(SpellElement.byId((int)v[4]).colour) : law == 2 ? VIOLET : GOLD;
				GuardianScreen.name(say("law." + law), say("law." + law + ".text", element((int)v[4])), tint);
				if (law > 0) EarthEffects.add(new OrathionBlows.Writ(law, tint, x, y, z));
				break;
			}
			case OrathionShow.HURT:
				for (int i = GuardianBits.many(14); i > 0; i--) GuardianBits.streak(x + GuardianBits.jitter(3), y + GuardianBits.jitter(3), z + GuardianBits.jitter(3), GuardianBits.jitter(12), 3 + GuardianBits.jitter(9), GuardianBits.jitter(12), .5D, .09D, i % 3 == 0 ? VIOLET : GOLD);
				break;
			case OrathionShow.NAME:
				String cue = OrathionLines.spell((int)v[3]);
				if (cue != null) {
					EarthEffects.add(new OrathionSeal((int)v[3], cue));
				}
				GuardianScreen.name(say("name." + (int)v[3]), say("name." + (int)v[3] + ".text"), GOLD);
				break;
			default:
		}
	}

	private static String element(int id) { return id > 0 ? say("element." + id) : ""; }

	// Same partial tick as the world render. Do not advance warnings during a single-player pause.
	static long ticks;
	static float partial;

	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void frame(RenderWorldLastEvent event) {
		partial = event.partialTicks;
	}

	@SubscribeEvent
	public void tick(TickEvent.ClientTickEvent event) {
		if (event.phase == TickEvent.Phase.START) {
			partial = 0;
			if (!Minecraft.getMinecraft().isGamePaused()) ticks++;
			return;
		}
		if (event.phase != TickEvent.Phase.END) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.theWorld != world) {
			world = mc.theWorld;
			boss = null;
			spentSince = -1D;
			phase = 0;
			pendingPhaseBanner = 0;
			lastPhaseBannerShown = 0;
			inCutscene = false;
			LIMBS.clear();
		}
		if (world == null || !OrathionRealm.isRealm(world)) return;
		if (boss != null && boss.isDead) boss = null;
		// An unloaded target may return under the same id. Retain only currently tracked limbs.
		for (Iterator<Integer> it = LIMBS.iterator(); it.hasNext(); ) {
			Entity target = world.getEntityByID(it.next());
			if (!(target instanceof EntityOrathionLimb) || target.isDead) it.remove();
		}
		for (Object o : world.loadedEntityList) {
			if (boss == null && o instanceof EntityOrathion && !((Entity)o).isDead) boss = (EntityOrathion)o;
			if (!(o instanceof EntityOrathionLimb) || ((Entity)o).isDead || !LIMBS.add(((Entity)o).getEntityId())) continue;
			EntityOrathionLimb limb = (EntityOrathionLimb)o;
			EntityOrathionLimb.Kind kind = limb.getKind();
			if (kind == EntityOrathionLimb.Kind.STORM || kind == EntityOrathionLimb.Kind.GRASP || kind == EntityOrathionLimb.Kind.STOP)
				EarthEffects.add(new OrathionScenes.Counter(limb));
			if (kind == EntityOrathionLimb.Kind.FIST || kind == EntityOrathionLimb.Kind.GRASP) EarthEffects.add(new OrathionBlows.Fall(limb));
			else if (kind == EntityOrathionLimb.Kind.SWEEP) EarthEffects.add(new OrathionBlows.Furrow(limb));
			else if (kind == EntityOrathionLimb.Kind.RISE) EarthEffects.add(new OrathionBlows.Chasm(limb));
			if (kind == EntityOrathionLimb.Kind.RUNE) EarthEffects.add(new OrathionScenes.Rune(limb));
			else if (kind.hand() && kind != EntityOrathionLimb.Kind.RISE) EarthEffects.add(new OrathionScenes.Tear(limb));
		}
		int now = boss == null ? 0 : boss.getFightPhase();
		if (now != phase) {
			if (phase > 0 && now == 0) {
				for (EarthScenes.Scene s : EarthEffects.showing())
					if (s instanceof OrathionScenes.Warning) s.life = -1;
				shieldPromptAt = -10D;
				pendingPhaseBanner = 0;
				lastPhaseBannerShown = 0;
			}
			int previous = phase;
			phase = now;
			if (now == 1) {
				shownHealth = 0D;
				if (!inCutscene && mc.renderViewEntity == mc.thePlayer) shieldPromptAt = GuardianDraw.now();
			}
			if (now >= 1 && now <= 3 && now != previous) {
				boolean cutsceneActive = inCutscene || (mc.thePlayer != null && mc.renderViewEntity != mc.thePlayer);
				if (shouldDeferPhaseBanner(cutsceneActive)) {
					pendingPhaseBanner = now;
				} else {
					showPhaseBannerNow(now);
				}
			}
		}
		// every tick, because a scene that ends leaves the sky calm
		if (now > 0) OrathionSky.setMood(now == 1 ? .2F : now == 2 ? .5F : 1F);
		if (boss == null) return;
		double share = boss.getHealth() / Math.max(1F, boss.getMaxHealth());
		shownHealth += Math.max(-.004D, Math.min(.02D, share - shownHealth));
		if (!boss.isSpent()) spentSince = -1D;
		else if (spentSince < 0) {
			spentSince = GuardianDraw.now();
			OrathionSounds.confirm();
		}
	}

	// ---------------------------------------------------------------- his bar

	/** In place of the game's own, which would jump from one Guardian to another. */
	@SubscribeEvent
	public void bar(RenderGameOverlayEvent.Pre event) {
		if (event.type != RenderGameOverlayEvent.ElementType.BOSSHEALTH || boss() == null || boss.getFightPhase() == 0) return;
		event.setCanceled(true);
		draw(Minecraft.getMinecraft(), event.resolution.getScaledWidth(), event.resolution.getScaledHeight());
	}

	private static void draw(Minecraft mc, int width, int height) {
		double half = Math.min(150D, width * .32D), x0 = width / 2D - half, x1 = width / 2D + half, share = boss.getHealth() / Math.max(1F, boss.getMaxHealth()), now = GuardianDraw.now();
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT);
		try {
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glShadeModel(GL11.GL_SMOOTH);
			GuardianDraw.normal();
			fill(x0 - 2, 15, x1 + 2, 24, .05, .02, .10, .85, .05, .02, .10, .85);
			fill(x0, 17, x0 + (x1 - x0) * shownHealth, 22, 1, 1, 1, .55, 1, 1, 1, .55);
			boolean spent = boss.isSpent();
			double beat = spent ? .5D + .5D * Math.sin((now - spentSince) * 12D) : 0;
			fill(x0, 17, x0 + (x1 - x0) * share, 22, .45 + .5 * beat, .16 + .7 * beat, .85, 1, 1, .74 + .2 * beat, .26 + .6 * beat, 1);
			// Shrink towards the centre. The server snapshot also works for a late observer.
			if (spent) {
				double middle = width / 2D, reach = half * CounterWindow.fraction(boss.counterState());
				fill(x0, 25, x1, 27, .05, .02, .10, .88, .05, .02, .10, .88);
				fill(middle - reach, 25, middle + reach, 27, 1, .64, .16, 1, 1, .96, .58, 1);
			}
			// where each part of the fight ends
			for (int i = 1; i <= 2; i++) {
				double x = x0 + (x1 - x0) * OrathionRules.end(i);
				fill(x - .5, 15, x + .5, 24, 1, .85, .4, 1, 1, .85, .4, 1);
			}
			for (int side = 0; side < 2; side++) {
				double y = side == 0 ? 14 : 24;
				fill(x0 - 10, y, width / 2D, y + 1, 1, .78, .3, 0, 1, .78, .3, 1);
				fill(width / 2D, y, x1 + 10, y + 1, 1, .78, .3, 1, 1, .78, .3, 0);
			}
		} finally {
			GL11.glPopAttrib();
			GL11.glColor4f(1, 1, 1, 1);
		}
		GL11.glEnable(GL11.GL_BLEND);
		FontRenderer font = mc.fontRenderer;
		centre(font, StatCollector.translateToLocal("entity.arsmagica2.Orathion.name") + " §7" + say("phase." + boss.getFightPhase()), width, 3, 0xFFD76A);
		int y = 30;
		if (boss.isSpent()) {
			int state = boss.counterState();
			String cue = !CounterWindow.present(state) ? "core" : CounterWindow.ready(state) ? "ready" : "fall";
			if (boss.getLaw() == 3 && !"fall".equals(cue)) cue = "mirror";
			int tenths = (CounterWindow.left(state) + 1) / 2;
			String seconds = tenths / 10 + ("pt".equals(OrathionSounds.language()) ? "," : ".") + tenths % 10;
			pill(font, say("counter." + cue) + "  §6" + seconds + " s", width, y, 0xFFF5DC, GOLD);
			y += 14;
		}
		if (boss.getLaw() > 0) {
			int law = boss.getLaw();
			pill(font, say("law." + law) + ": §f" + say("law." + law + ".text", element(boss.getLawElement()))
					+ "  §6(" + say("law.break", LAW_BREAKS) + ")", width, y, 0xD5B4FF, VIOLET);
			y += 14;
		}
		if (boss.getGuardians() > 0) {
			pill(font, say("guardians", boss.getGuardians()), width, y, 0xD6E4FF, CYAN);
			y += 14;
		}
		name(font, width, y + 6);
		shieldPrompt(font, width, height);
		mc.getTextureManager().bindTexture(net.minecraft.client.gui.Gui.icons);
	}

	/** Cartão compacto escuro com borda luminosa para manter leitura dos avisos táticos sobre o céu. */
	private static void pill(FontRenderer font, String text, int width, int y, int colour, float[] accent) {
		int textW = font.getStringWidth(text);
		if (textW <= 0) return;
		float fit = Math.min(1F, (width - 28F) / textW);
		double half = textW * fit * 0.5D + 10D, mid = width * 0.5D;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT);
		try {
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glShadeModel(GL11.GL_SMOOTH);
			GuardianDraw.normal();
			for (int side = -1; side <= 1; side += 2) {
				double a = side < 0 ? mid - half - 8D : mid, b = side < 0 ? mid : mid + half + 8D;
				double l = side < 0 ? 0 : 1, r = 1 - l;
				fill(a, y - 2, b, y + 10, .04, .02, .09, .78 * l, .04, .02, .09, .78 * r);
				fill(a, y - 2.5, b, y - 1.7, accent[0], accent[1], accent[2], .85 * l, accent[0], accent[1], accent[2], .85 * r);
			}
		} finally {
			GL11.glPopAttrib();
			GL11.glColor4f(1, 1, 1, 1);
		}
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glPushMatrix();
		GL11.glTranslated(mid - textW * fit * 0.5D, y, 0);
		GL11.glScalef(fit, fit, 1F);
		font.drawStringWithShadow(text, 0, 0, colour);
		GL11.glPopMatrix();
	}

	/** Prompt tático de Mana Shield logo acima da hotbar na saída da cutscene para o combate. */
	private static void shieldPrompt(FontRenderer font, int width, int height) {
		double age = GuardianDraw.now() - shieldPromptAt;
		if (age < 0 || age > SHIELD_PROMPT_SECONDS) return;
		double k = GuardianShapes.hold(age / SHIELD_PROMPT_SECONDS, .07D, .18D);
		if (k <= .04D) return;
		String title = say("prompt.shield");
		String hint = say("prompt.shield.text");
		float hintScale = Math.min(0.95F, (width - 36F) / Math.max(1, font.getStringWidth(hint)));
		double contentW = Math.max(font.getStringWidth(title) * 1.05D, font.getStringWidth(hint) * hintScale);
		double half = Math.min(width * 0.44D, contentW * 0.5D + 16D), mid = width * 0.5D;
		double slide = (1D - GuardianShapes.easeOut(age / 0.30D)) * 8D;
		double y = Math.max(height * 0.62D, height - 68D) + slide;
		int alpha = Math.max(8, (int) (255 * k)) << 24;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT);
		try {
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glShadeModel(GL11.GL_SMOOTH);
			GuardianDraw.normal();
			for (int side = -1; side <= 1; side += 2) {
				double a = side < 0 ? mid - half - 14D : mid, b = side < 0 ? mid : mid + half + 14D;
				double l = side < 0 ? 0 : 1, r = 1 - l;
				fill(a, y - 3, b, y + 23, .04, .03, .11, .84 * k * l, .04, .03, .11, .84 * k * r);
				fill(a, y - 3.5, b, y - 2.5, CYAN[0], CYAN[1], CYAN[2], .95 * k * l, CYAN[0], CYAN[1], CYAN[2], .95 * k * r);
				fill(a, y + 22.5, b, y + 23.5, GOLD[0], GOLD[1], GOLD[2], .65 * k * l, GOLD[0], GOLD[1], GOLD[2], .65 * k * r);
			}
		} finally {
			GL11.glPopAttrib();
			GL11.glColor4f(1, 1, 1, 1);
		}
		GL11.glEnable(GL11.GL_BLEND);
		centre(font, title, width, (int) y, alpha | 0x7FE3FF);
		GL11.glPushMatrix();
		GL11.glTranslated(mid - font.getStringWidth(hint) * hintScale * 0.5D, y + 11.5D, 0);
		GL11.glScalef(hintScale, hintScale, 1F);
		font.drawStringWithShadow(hint, 0, 0, alpha | 0xF2F6FF);
		GL11.glPopMatrix();
	}

	/** The name of what comes, large and short, where the floor is not. */
	private static void name(FontRenderer font, int width, double y) {
		double age = GuardianDraw.now() - named, k = GuardianShapes.hold(age / Math.max(1.0D, bannerDuration), .08D, .20D);
		if (age < 0 || k <= .03D) return;
		// not in capitals: the game's font squeezes the ones with an accent
		String big = who;
		double size = Math.min(2.2D, width * .6D / Math.max(1, font.getStringWidth(big))) * (1 + .9D * (1 - GuardianShapes.easeOut(age / .22D)));
		float subScale = Math.min(1.0F, (width - 36F) / Math.max(1, font.getStringWidth(what)));
		double half = Math.max(font.getStringWidth(big) * 1.1D, font.getStringWidth(what) * subScale * .5D) + 26, middle = width / 2D;
		int alpha = Math.max(5, (int)(255 * k)) << 24;
		int tint = (int)(255 * (.45D + .55D * whose[0])) << 16 | (int)(255 * (.45D + .55D * whose[1])) << 8 | (int)(255 * (.45D + .55D * whose[2]));
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glEnable(GL11.GL_BLEND);
		GL11.glShadeModel(GL11.GL_SMOOTH);
		GuardianDraw.normal();
		for (int side = -1; side <= 1; side += 2) {
			double a = side < 0 ? middle - half : middle, b = side < 0 ? middle : middle + half, l = side < 0 ? 0 : 1, r = 1 - l;
			fill(a, y - 2, b, y + 32, .03, .01, .07, .76 * k * l + 0, .03, .01, .07, .76 * k * r);
			for (int line = 0; line < 2; line++) fill(a, line == 0 ? y - 3 : y + 32, b, line == 0 ? y - 2 : y + 33, whose[0], whose[1], whose[2], k * l, whose[0], whose[1], whose[2], k * r);
		}
		GL11.glPopAttrib();
		GL11.glEnable(GL11.GL_BLEND);
		GuardianDraw.normal();
		GL11.glPushMatrix();
		GL11.glTranslated(middle, y + 9.5D, 0);
		GL11.glScaled(size, size, 1);
		font.drawStringWithShadow(big, -font.getStringWidth(big) / 2, -4, alpha | tint);
		GL11.glPopMatrix();
		GL11.glPushMatrix();
		GL11.glTranslated(middle - font.getStringWidth(what) * subScale * 0.5D, y + 21D, 0);
		GL11.glScalef(subScale, subScale, 1F);
		font.drawStringWithShadow(what, 0, 0, alpha | 0xF4EBDD);
		GL11.glPopMatrix();
	}

	private static void centre(FontRenderer font, String text, int width, int y, int colour) {
		font.drawStringWithShadow(text, (width - font.getStringWidth(text)) / 2, y, colour);
	}

	private static void fill(double x0, double y0, double x1, double y1, double r0, double g0, double b0, double a0, double r1, double g1, double b1, double a1) {
		if (x1 <= x0) return;
		Tessellator t = Tessellator.instance;
		t.startDrawingQuads();
		t.setColorRGBA_F((float)r1, (float)g1, (float)b1, (float)a1);
		t.addVertex(x1, y1, 0);
		t.addVertex(x1, y0, 0);
		t.setColorRGBA_F((float)r0, (float)g0, (float)b0, (float)a0);
		t.addVertex(x0, y0, 0);
		t.addVertex(x0, y1, 0);
		t.draw();
	}
}

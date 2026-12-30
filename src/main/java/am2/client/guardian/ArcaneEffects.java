package am2.client.guardian;

import am2.bosses.BossActions;
import am2.bosses.EntityArcaneGuardian;
import am2.bosses.arcane.ArcaneRules;
import am2.bosses.arcane.ArcaneShow;
import am2.bosses.earth.EarthShow;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.opengl.GL11;

/**
 * What the Arcane Guardian's moves do to the world around him, as the server tells them (ArcaneShow). They are shown by
 * EarthEffects, which draws for every Guardian; here is only which picture goes with what, and the names he calls.
 */
public final class ArcaneEffects {
	/** How far this frame is between two ticks. */
	static float partial;
	private static final double CALL = 1.5D;
	private static double called = -1.0D;
	private static String call = "";
	private static float[] callTint = ArcaneBody.VIOLET;

	static void show(Minecraft mc, int kind, int id, int seed, double[] v){
		World world = mc.theWorld;
		EntityArcaneGuardian boss = ArcaneScenes.boss(id);
		float[] tint = ArcaneBody.tint(boss);
		double x = v[0], y = v[1], z = v[2], near = EarthEffects.felt(mc, x, y, z, 48);
		switch (kind){
		case ArcaneShow.RISE:
			EarthEffects.add(new ArcaneScenes.Rise(world, id, x, EarthShow.ground(world, x, y, z, 2, 5), z));
			break;
		case ArcaneShow.NAME:
			opened(x, y, z, near, tint, 0.85D);
			if (near > 0) GuardianScreen.name(StatCollector.translateToLocal("entity.arsmagica2.BossArcaneGuardian.name"), StatCollector.translateToLocal("am2.guardian.arcane.title"), tint);
			break;
		case ArcaneShow.ENRAGE:
			silence(x, z, 48, true);
			EarthEffects.add(new EarthScenes.Gathering(id, x, y, z, ArcaneRules.ENRAGE_BURST / 20.0D, ArcaneBody.MAGENTA));
			break;
		case ArcaneShow.ENRAGED:
			opened(x, y, z, near, ArcaneBody.MAGENTA, 1.1D);
			EarthEffects.add(new ArcaneScenes.Shards(x, y + 2.5D, z, 1.5D, 80, 14, 0.4D, 1.4D, ArcaneBody.MAGENTA));
			if (near > 0) GuardianScreen.name(StatCollector.translateToLocal("am2.guardian.arcane.enraged"), StatCollector.translateToLocal("am2.guardian.arcane.enraged.title"), ArcaneBody.MAGENTA);
			break;
		case ArcaneShow.DEATH:
			silence(x, z, 48, true);
			EarthEffects.add(new ArcaneScenes.Death(x, EarthShow.ground(world, x, y, z, 2, 5), z));
			GuardianScreen.hit(x, y + 2.5D, z, 0.9D * near, GuardianDraw.WHITE);
			break;
		case ArcaneShow.PORTALS:
			EarthEffects.add(new ArcaneScenes.Portals(id, (int)v[3], tint));
			break;
		case ArcaneShow.LANCE:
			EarthEffects.add(new ArcaneScenes.Lance(new double[]{x, y, z}, new double[]{v[3], v[4], v[5]}, v[6], tint));
			break;
		case ArcaneShow.LANCE_END:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof ArcaneScenes.Lance && ((ArcaneScenes.Lance)s).ended(x, y, z)) break;
			EarthEffects.add(new EarthScenes.Blow(x, y - 0.1D, z, 0.16D, tint));
			EarthEffects.add(new ArcaneScenes.Shards(x, y, z, 0.1D, 12, 7, 0.16D, 0.6D, tint));
			break;
		case ArcaneShow.CUT:
			EarthEffects.add(new ArcaneScenes.Cut(world, x, y, z, v[3], v[4], v[5] / 20.0D, (int)v[6], tint));
			break;
		case ArcaneShow.COUNTER:
			EarthEffects.add(new ArcaneScenes.Counter(id, x, y, z, tint));
			break;
		case ArcaneShow.COUNTERED:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof ArcaneScenes.Counter) ((ArcaneScenes.Counter)s).close(0.55D);
			EarthEffects.add(new ArcaneScenes.Countered(id, x, y, z, tint));
			EarthEffects.add(new ArcaneScenes.Shards(x, y + 1.0D, z, 0.6D, 30, 6, 0.22D, 0.8D, GuardianDraw.DANGER));
			GuardianScreen.hit(x, y + 1, z, 0.75D * near, GuardianDraw.DANGER);
			break;
		case ArcaneShow.COUNTER_BROKEN: {
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof ArcaneScenes.Counter) ((ArcaneScenes.Counter)s).close(0);
			double yaw = boss == null ? 0 : Math.toRadians(boss.bodyYaw);
			EarthEffects.add(new ArcaneScenes.Shards(x - Math.sin(yaw) * 1.9D, y + 2.5D, z + Math.cos(yaw) * 1.9D, 1.4D, 60, 7, 0.36D, 1.1D, ArcaneBody.PALE));
			GuardianScreen.hit(x, y + 2.5D, z, 0.7D * near, ArcaneBody.PALE);
			break;
		}
		case ArcaneShow.VEIL:
			if (boss != null && v.length > 6 && v[6] >= 0) boss.comesOut(v[3], v[4], v[5], (int)v[6]);
			EarthEffects.add(new ArcaneScenes.Veil(new double[]{x, y, z}, new double[]{v[3], v[4], v[5]}, tint));
			break;
		case ArcaneShow.MIRROR_POP:
			EarthEffects.add(new ArcaneScenes.Shards(x, y + 2, z, 0.9D, 50, 8, 0.34D, 1.1D, ArcaneBody.PALE));
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.4D, tint));
			EarthEffects.add(ArcaneScenes.Pages.thrown(x, y + 2, z, 24, 7, 4, 2.4D, tint));
			break;
		case ArcaneShow.MIRROR_FOUND:
			EarthEffects.add(new ArcaneScenes.Shards(x, y + 2, z, 0.9D, 40, 4, 0.34D, 1.1D, ArcaneBody.PALE));
			EarthEffects.add(ArcaneScenes.Pages.thrown(x, y + 2, z, 30, 4, 2, 2.6D, tint));
			break;
		case ArcaneShow.DOMAIN:
			EarthEffects.add(new ArcaneScenes.Domain(world, id, x, y, z, v[3], v[4] / 20.0D, tint));
			GuardianScreen.hit(x, y + 2.5D, z, 1.0D * near, tint);
			break;
		case ArcaneShow.DOMAIN_BREAK:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof ArcaneScenes.Domain && Math.abs(s.x - x) + Math.abs(s.z - z) < 2) ((ArcaneScenes.Domain)s).shatter();
			silence(x, z, 24, false);
			break;
		case ArcaneShow.STRIKE:
			EarthEffects.add(new ArcaneScenes.Strike(x, y, z, v[3], v[4] / 20.0D, tint));
			break;
		case ArcaneShow.BEAM:
			EarthEffects.add(new ArcaneScenes.Beam(id, x, y, z, tint));
			break;
		case ArcaneShow.BEAM_AT:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof ArcaneScenes.Beam && ((ArcaneScenes.Beam)s).boss == id && s.age() < 7) ((ArcaneScenes.Beam)s).at(v);
			break;
		case ArcaneShow.BEAM_BREAK:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof ArcaneScenes.Beam && ((ArcaneScenes.Beam)s).boss == id) ((ArcaneScenes.Beam)s).end();
			EarthEffects.add(new EarthScenes.Shout(x, y + 2.5D, z, tint, 1.0D));
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 0.8D, tint));
			EarthEffects.add(new ArcaneScenes.Shards(x, y + 2.5D, z, 1.0D, 80, 12, 0.4D, 1.3D, tint));
			GuardianScreen.hit(x, y + 2.5D, z, 0.95D * near, tint);
			break;
		case ArcaneShow.WARD: {
			float[] c = ArcaneScenes.tint((int)v[3]);
			int left = (int)v[4];
			if (left > 0){
				EarthEffects.add(new ArcaneScenes.Ward(id, x, y, z, left >= ArcaneRules.WARD_FULL ? 2 : 1, c));
				if (left < ArcaneRules.WARD_FULL) EarthEffects.add(new ArcaneScenes.Shards(x, y + 2.1D, z, 1.4D, 14, 5, 0.18D, 0.7D, c));
				break;
			}
			EarthEffects.add(new ArcaneScenes.Shards(x, y + 2.1D, z, 1.6D, 90, 10, 0.42D, 1.4D, c));
			EarthEffects.add(new EarthScenes.Shout(x, y + 2.2D, z, c, 0.8D));
			GuardianScreen.hit(x, y + 2.2D, z, 0.7D * near, c);
			break;
		}
		case ArcaneShow.DRANK: {
			float[] c = ArcaneScenes.tint((int)v[3]);
			EarthEffects.add(new ArcaneScenes.Ward(id, x, y, z, 3, c));
			for (int i = GuardianBits.many(40); i > 0; i--) GuardianBits.inward(x, y + 2.5D, z, 4.5D, 0.45D, 0.07D, i % 3 == 0 ? GuardianDraw.WHITE : c);
			break;
		}
		case ArcaneShow.CALL:
			if (near > 0) call((int)v[3], tint);
			break;
		default:
			break;
		}
	}

	/** The server forgot the blows that were on their way: what warned of them goes out without falling. */
	private static void silence(double x, double z, double reach, boolean all){
		for (EarthScenes.Scene s : EarthEffects.showing()){
			if (Math.hypot(s.x - x, s.z - z) > reach) continue;
			if (s instanceof ArcaneScenes.Strike) ((ArcaneScenes.Strike)s).out();
			if (all && s instanceof ArcaneScenes.Cut) ((ArcaneScenes.Cut)s).out();
			if (all && s instanceof ArcaneScenes.Lance) s.life = Math.min(s.life, s.age());
		}
	}

	/** The book opens: rings of air, light, and every page he was made of. */
	private static void opened(double x, double y, double z, double near, float[] tint, double power){
		EarthEffects.add(new EarthScenes.Shout(x, y + 2.8D, z, tint, power));
		EarthEffects.add(new EarthScenes.Blow(x, y, z, power, tint));
		EarthEffects.add(ArcaneScenes.Pages.thrown(x, y + 2.4D, z, 80, 12, 6, 3.6D, tint));
		GuardianScreen.hit(x, y + 2.8D, z, power * near, tint);
	}

	/** The name of a move of any Guardian, already in the player's language. */
	static void say(String text, float[] tint){
		call = text;
		callTint = tint;
		called = GuardianDraw.now();
	}

	private static void call(int action, float[] tint){
		if (action < 0 || action >= BossActions.values().length) return;
		String key = "am2.guardian.arcane." + BossActions.values()[action].name().toLowerCase(java.util.Locale.ENGLISH), text = StatCollector.translateToLocal(key);
		if (text.equals(key)) return;
		call = text;
		callTint = tint;
		called = GuardianDraw.now();
	}

	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void frame(RenderWorldLastEvent event){
		partial = event.partialTicks;
	}

	/** The name of a move, called out: a stroke of ink over the hotbar, and it is gone. */
	@SubscribeEvent
	public void screen(RenderGameOverlayEvent.Pre event){
		if (event.type != RenderGameOverlayEvent.ElementType.ALL || called < 0) return;
		double age = GuardianDraw.now() - called;
		if (age > CALL || age < 0){
			called = -1.0D;
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		FontRenderer font = mc.fontRenderer;
		mc.entityRenderer.setupOverlayRendering();
		double w = event.resolution.getScaledWidth_double(), h = event.resolution.getScaledHeight_double();
		double in = GuardianShapes.easeOut(age / 0.16D), out = GuardianShapes.easeIn((age - CALL + 0.3D) / 0.3D), a = in * (1 - out), scale = h * 0.052D / 9.0D * (1 + 0.8D * (1 - in)), wide = font.getStringWidth(call) * scale, y = h * 0.70D;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_LIGHTING_BIT);
		try {
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_DEPTH_TEST);
			GL11.glDepthMask(false);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glShadeModel(GL11.GL_SMOOTH);
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GuardianDraw.normal();
			Tessellator t = Tessellator.instance;
			double half = h * 0.045D, run = wide * 0.5D + h * 0.10D, slide = w * 0.12D * out;
			band(t, w / 2 + slide, y, run * in, half, new float[]{0.03F, 0.01F, 0.06F}, 0.82D * a);
			band(t, w / 2 + slide, y + half * 1.05D, run * 1.05D * in, h * 0.004D, callTint, 0.95D * a);
			band(t, w / 2 + slide, y - half * 1.05D, run * 0.8D * in, h * 0.003D, callTint, 0.95D * a);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			if (a > 0.05D){
				GL11.glPushMatrix();
				GL11.glTranslated(w / 2 + slide, y, 0);
				GL11.glScaled(scale, scale, 1);
				int alpha = Math.max(5, (int)(a * 255)) << 24;
				font.drawString(call, -font.getStringWidth(call) / 2 + 1, -3, alpha | (int)(140 * callTint[0]) << 16 | (int)(140 * callTint[1]) << 8 | (int)(140 * callTint[2]));
				font.drawString(call, -font.getStringWidth(call) / 2, -4, alpha | 0xF7EEFF);
				GL11.glPopMatrix();
			}
		} finally {
			GL11.glPopAttrib();
			GL11.glColor4f(1, 1, 1, 1);
		}
	}

	/** A slanted band that fades at both ends. */
	private static void band(Tessellator t, double x, double y, double run, double half, float[] tint, double alpha){
		double[] at = {-1, -0.7D, 0.7D, 1};
		t.startDrawing(GL11.GL_TRIANGLE_STRIP);
		for (int i = 0; i < 4; i++){
			GuardianDraw.colour(t, tint, 0, i == 0 || i == 3 ? 0 : alpha);
			t.addVertex(x + at[i] * run + half * 0.4D, y - half, 0);
			t.addVertex(x + at[i] * run - half * 0.4D, y + half, 0);
		}
		t.draw();
	}
}

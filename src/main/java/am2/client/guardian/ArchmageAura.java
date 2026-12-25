package am2.client.guardian;

import am2.armor.archmage.ArchmageRules;
import am2.armor.archmage.ArchmageShow;
import am2.bosses.earth.EarthShow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.Map;

/** What this client knows of everyone who wears the armour of the Archmage, and which picture goes with what the server tells. */
final class ArchmageAura {
	static final class State {
		private int lit;
		/** Moments of GuardianDraw.now(). */
		private double from = -100, until = -100, domain = -100, rebirth = -100;

		/** Whether a stone, 0 to 3, is lit. */
		boolean lit(int stone){
			return stone < lit;
		}

		/** How supreme his magic is, 0 not at all, 1 wholly. */
		double supreme(){
			double now = GuardianDraw.now();
			return now >= until ? 0 : GuardianShapes.overshoot((now - from) / 0.35D) * GuardianShapes.clamp((until - now) / 0.5D);
		}
	}

	private static final State NONE = new State();
	private static final Map<Integer, State> STATES = new HashMap<Integer, State>();
	private static World world;

	private ArchmageAura(){}

	static State of(Entity who){
		State s = who == null || who.worldObj != world ? null : STATES.get(who.getEntityId());
		return s == null ? NONE : s;
	}

	private static State make(int id){
		State s = STATES.get(id);
		if (s == null) STATES.put(id, s = new State());
		return s;
	}

	/** v: a place, which of ArchmageShow it is, and what else there is. */
	static void show(Minecraft mc, int id, int seed, double[] v){
		if (world != mc.theWorld){
			world = mc.theWorld;
			STATES.clear();
		}
		double x = v[0], y = v[1], z = v[2], near = EarthEffects.felt(mc, x, y, z, 40), now = GuardianDraw.now();
		switch ((int)v[3]){
		case ArchmageShow.STATE: {
			State s = make(id);
			s.lit = (int)v[4];
			if (v[5] <= 0) s.until = Math.min(s.until, now + 0.5D);
			else {
				if (now >= s.until) s.from = now;
				s.until = now + v[5] / 20.0D;
			}
			s.domain = now + v[6] / 20.0D;
			s.rebirth = now + v[7] / 20.0D;
			break;
		}
		case ArchmageShow.SUPREME:
			EarthEffects.add(new ArchmageScenes.Supreme(id, x, y, z));
			for (int i = GuardianBits.many(60); i > 0; i--) GuardianBits.streak(x, y + 1.1D, z, GuardianBits.jitter(9), 1 + GuardianBits.jitter(7), GuardianBits.jitter(9), 0.55D, 0.06D, ArchmageBody.TINTS[i & 3]);
			if (id == mc.thePlayer.getEntityId()) GuardianScreen.hit(x, y + 1, z, 0.35D, ArchmageBody.STARLIGHT);
			break;
		case ArchmageShow.STEP:
			EarthEffects.add(new ArchmageScenes.Step(world, id, x, y, z, v[4], v[5]));
			break;
		case ArchmageShow.REBIRTH:
			EarthEffects.add(new ArchmageScenes.Rebirth(x, EarthShow.ground(world, x, y, z, 2, 4), z));
			EarthEffects.add(new EarthScenes.Blow(x, y, z, 1.0D, GuardianDraw.EMBER));
			EarthEffects.add(new EarthScenes.Cracks(world, seed, x, y, z, (float)ArchmageRules.REBIRTH_REACH * 0.8D, 9, GuardianDraw.EMBER, 4.0D));
			GuardianBits.burst(world, x, y, z, 0.8D, GuardianDraw.EMBER);
			GuardianScreen.hit(x, y + 1, z, 0.95D * near, GuardianDraw.EMBER);
			break;
		case ArchmageShow.DOMAIN:
			EarthEffects.add(new ArchmageScenes.Domain(world, x, EarthShow.ground(world, x, y, z, 2, 4), z, v[4] / 20.0D));
			GuardianScreen.hit(x, y + 1, z, 0.6D * near, ArchmageBody.STARLIGHT);
			break;
		case ArchmageShow.BLOW: {
			int stone = (int)v[4] & 3;
			EarthEffects.add(new ArchmageScenes.Blow(x, y, z, stone, Math.max(0.6D, Math.min(6, v[5]))));
			for (int i = GuardianBits.many(14); i > 0; i--) GuardianBits.streak(x, y + v[5] / 2, z, GuardianBits.jitter(6), 2 + GuardianBits.jitter(5), GuardianBits.jitter(6), 0.45D, 0.05D, ArchmageBody.TINTS[stone]);
			break;
		}
		default:
			break;
		}
	}

	// ---------------------------------------------------------------- for whoever wears it, on the screen

	/** Four stones beside the hotbar, and under them how far the domain (gold) and the rebirth (orange) are. */
	static void screen(Minecraft mc, ScaledResolution resolution){
		if (mc.thePlayer == null || mc.gameSettings.hideGUI || !ArchmageRules.full(mc.thePlayer)) return;
		State s = of(mc.thePlayer);
		double now = GuardianDraw.now(), supreme = s.supreme(), x = resolution.getScaledWidth() / 2.0D + 102, y = resolution.getScaledHeight() - 14;
		Tessellator t = Tessellator.instance;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
		GL11.glDisable(GL11.GL_TEXTURE_2D);
		GL11.glDisable(GL11.GL_ALPHA_TEST);
		GL11.glDisable(GL11.GL_CULL_FACE);
		GL11.glEnable(GL11.GL_BLEND);
		GuardianDraw.normal();
		t.startDrawingQuads();
		for (int i = 0; i < 4; i++){
			boolean on = s.lit(i) || supreme > 0;
			double cx = x + i * 10, r = on ? 4.4D + 0.5D * Math.sin(now * 6 + i) : 3.8D;
			float[] c = ArchmageBody.TINTS[i];
			t.setColorRGBA_F(0.05F, 0.04F, 0.10F, 0.85F);
			diamond(t, cx, y, r + 1.3D);
			if (on) GuardianDraw.colour(t, c, 0.25D + 0.4D * supreme, 1);
			else t.setColorRGBA_F(c[0] * 0.35F, c[1] * 0.35F, c[2] * 0.35F, 0.9F);
			diamond(t, cx, y, r);
		}
		bar(t, x - 4, y + 7, 38, 1 - Math.max(0, s.domain - now) * 20 / ArchmageRules.DOMAIN_AGAIN, ArchmageBody.STARLIGHT);
		bar(t, x - 4, y + 10, 38, 1 - Math.max(0, s.rebirth - now) * 20 / ArchmageRules.REBIRTH_EVERY, GuardianDraw.EMBER);
		t.draw();
		GL11.glPopAttrib();
		GL11.glColor4f(1, 1, 1, 1);
	}

	private static void diamond(Tessellator t, double x, double y, double r){
		t.addVertex(x - r, y, 0);
		t.addVertex(x, y + r, 0);
		t.addVertex(x + r, y, 0);
		t.addVertex(x, y - r, 0);
	}

	private static void bar(Tessellator t, double x, double y, double wide, double full, float[] tint){
		double k = GuardianShapes.clamp(full);
		t.setColorRGBA_F(0.05F, 0.04F, 0.10F, 0.85F);
		rect(t, x - 0.5D, y - 0.5D, wide + 1, 3);
		// not ready is dull
		GuardianDraw.colour(t, tint, k >= 1 ? 0.25D : 0, k >= 1 ? 1 : 0.55D);
		rect(t, x, y, wide * k, 2);
	}

	private static void rect(Tessellator t, double x, double y, double w, double h){
		t.addVertex(x, y + h, 0);
		t.addVertex(x + w, y + h, 0);
		t.addVertex(x + w, y, 0);
		t.addVertex(x, y, 0);
	}
}

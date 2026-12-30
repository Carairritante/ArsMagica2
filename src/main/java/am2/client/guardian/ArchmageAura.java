package am2.client.guardian;

import am2.armor.archmage.ArchmageRules;
import am2.armor.archmage.ArchmageShow;
import am2.bosses.earth.EarthShow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.Map;

/** What this client knows of everyone who wears the armour of the Archmage, and which picture goes with what the server tells. */
final class ArchmageAura {
	static final class State {
		private int lit;
		/** Moments of GuardianDraw.now(). */
		private double from = -100, until = -100, domain = -100;
		/** When each stone was lit, and when the domain became ready again. */
		private final double[] flare = {-100, -100, -100, -100};
		private double ready = -100;
		private boolean waiting;

		/** Whether a stone, 0 to 3, is lit. */
		boolean lit(int stone){
			return stone < lit;
		}

		/** Of a stone just lit, 1 falling to 0. */
		double flare(int stone){
			double k = (GuardianDraw.now() - flare[stone]) / 0.8D;
			return k < 0 || k >= 1 ? 0 : (1 - k) * (1 - k);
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
			if (v[6] > 0) s.waiting = true;
			break;
		}
		case ArchmageShow.SUPREME:
			EarthEffects.add(new ArchmageScenes.Supreme(id, x, y, z));
			EarthEffects.add(new ArchmageScenes.Aura(id, x, y, z));
			for (int i = GuardianBits.many(36); i > 0; i--) GuardianBits.inward(x, y + 1.1D, z, 5.5D, ArchmageScenes.Supreme.BURST, 0.05D, ArchmageBody.TINTS[i & 3]);
			break;
		case ArchmageShow.EASE:
			EarthEffects.add(new ArchmageScenes.Ease(id, x, y, z));
			break;
		case ArchmageShow.DRESS:
			EarthEffects.add(new ArchmageScenes.Dress(id, x, y, z));
			for (int i = GuardianBits.many(24); i > 0; i--) GuardianBits.mote(x + GuardianBits.jitter(1.4D), y + 0.1D, z + GuardianBits.jitter(1.4D), 0, 2.2D, 0, 1.3D, 0.05D, i % 3 == 0 ? ArchmageBody.STARLIGHT : ArchmageBody.TINTS[i & 3]);
			break;
		case ArchmageShow.STONE: {
			int stone = (int)v[4] & 3;
			// it flares when the light gets there
			make(id).flare[stone] = now + 0.28D;
			EarthEffects.add(new ArchmageScenes.Stone(id, x, y, z, stone));
			break;
		}
		case ArchmageShow.GUARD:
			EarthEffects.add(new ArchmageScenes.Guard(id, seed, x, y, z, v[4], v[5]));
			break;
		case ArchmageShow.SHUT:
			for (EarthScenes.Scene s : EarthEffects.showing()) if (s instanceof ArchmageScenes.Domain && ((ArchmageScenes.Domain)s).at(x, z)) ((ArchmageScenes.Domain)s).shut();
			break;
		case ArchmageShow.DOMAIN:
			EarthEffects.add(new ArchmageScenes.Domain(world, x, EarthShow.ground(world, x, y, z, 2, 4), z, v[4] / 20.0D));
			GuardianScreen.hit(x, y + 1, z, 0.6D * near, ArchmageBody.STARLIGHT);
			break;
		case ArchmageShow.BLOW: {
			int stone = (int)v[4] & 3;
			EarthEffects.add(new ArchmageScenes.Blow(seed, x, y, z, stone, Math.max(0.6D, Math.min(6, v[5]))));
			break;
		}
		default:
			break;
		}
	}

	/** Each tick: starlight falls from the capes of those who move, and he is told when his domain is ready again. */
	static void tick(Minecraft mc){
		if (world != mc.theWorld) return;
		State mine = STATES.get(mc.thePlayer.getEntityId());
		double now = GuardianDraw.now();
		if (mine != null && mine.waiting && now >= mine.domain){
			mine.waiting = false;
			if (ArchmageRules.full(mc.thePlayer)){
				mine.ready = now;
				mc.thePlayer.playSound("arsmagica2:archmage.ready", 0.5F, 1.0F);
			}
		}
		for (Object o : world.playerEntities){
			EntityPlayer p = (EntityPlayer)o;
			if (p.isInvisible() || p == mc.renderViewEntity && mc.gameSettings.thirdPersonView == 0 || p.ticksExisted % 2 != 0) continue;
			double dx = p.posX - p.lastTickPosX, dz = p.posZ - p.lastTickPosZ;
			if (dx * dx + dz * dz < 0.004D || !ArchmageRules.full(p) || mc.thePlayer.getDistanceSqToEntity(p) > 1600) continue;
			double yaw = Math.toRadians(p.renderYawOffset), aside = GuardianBits.jitter(0.45D);
			if (GuardianBits.many(1) > 0) GuardianBits.mote(p.posX + Math.sin(yaw) * 0.6D + Math.cos(yaw) * aside, p.boundingBox.minY + 0.25D + 0.5D * GuardianBits.RANDOM.nextDouble(), p.posZ - Math.cos(yaw) * 0.6D + Math.sin(yaw) * aside, GuardianBits.jitter(0.2D), 0.3D, GuardianBits.jitter(0.2D), 1.1D, 0.035D, GuardianBits.RANDOM.nextInt(3) == 0 ? ArchmageBody.TINTS[GuardianBits.RANDOM.nextInt(4)] : ArchmageBody.STARLIGHT);
		}
	}

	// ---------------------------------------------------------------- for whoever wears it, on the screen

	/** Four stones over the bar of mana, and under them how far the domain is. */
	static void screen(Minecraft mc, ScaledResolution resolution){
		if (mc.thePlayer == null || mc.gameSettings.hideGUI || !ArchmageRules.full(mc.thePlayer)) return;
		State s = of(mc.thePlayer);
		double now = GuardianDraw.now(), supreme = s.supreme(), x = resolution.getScaledWidth() / 2.0D + 110, y = resolution.getScaledHeight() - 28;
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
			double flare = Math.max(s.flare(i), 0.5D * supreme * Math.max(0, Math.sin(now * 5 - i * 1.57D)));
			if (flare > 0){
				GuardianDraw.colour(t, c, 0.7D, 0.9D * flare);
				diamond(t, cx, y, r + 5.5D * (1 - flare));
			}
		}
		double ready = 1 - (now - s.ready) / 0.9D;
		if (ready > 0 && ready <= 1){
			GuardianDraw.colour(t, ArchmageBody.STARLIGHT, 0.6D, 0.8D * ready);
			rect(t, x - 5 - 5 * (1 - ready), y + 6 - 3 * (1 - ready), 40 + 10 * (1 - ready), 4 + 6 * (1 - ready));
		}
		bar(t, x - 4, y + 7, 38, 1 - Math.max(0, s.domain - now) * 20 / ArchmageRules.DOMAIN_AGAIN, ArchmageBody.STARLIGHT);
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

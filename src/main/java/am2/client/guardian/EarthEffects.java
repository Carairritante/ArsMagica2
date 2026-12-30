package am2.client.guardian;

import am2.AMCore;
import am2.bosses.BossActions;
import am2.bosses.EntityAirGuardian;
import am2.bosses.air.AirRules;
import am2.bosses.air.AirShow;
import am2.bosses.arcane.ArcaneRules;
import am2.bosses.arcane.ArcaneShow;
import am2.bosses.EntityArcaneGuardian;
import am2.bosses.EntityEarthGuardian;
import am2.bosses.EntityFireGuardian;
import am2.bosses.EntityWinterGuardian;
import am2.bosses.EntityWaterGuardian;
import am2.bosses.earth.EarthRules;
import am2.bosses.earth.EarthShow;
import am2.bosses.fire.FireRules;
import am2.bosses.fire.FireShow;
import am2.bosses.EntityLifeGuardian;
import am2.bosses.life.LifeRules;
import am2.bosses.life.LifeShow;
import am2.bosses.magic.IArenaBoss;
import am2.bosses.magic.SpellElement;
import am2.bosses.winter.WinterRules;
import am2.bosses.winter.WinterShow;
import am2.bosses.water.WaterRules;
import am2.bosses.water.WaterShow;
import am2.network.AMDataReader;
import cpw.mods.fml.common.FMLLog;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.client.event.FOVUpdateEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * What the Earth Guardian's moves do to the world around it, as the server tells them (EarthShow). It is only a
 * picture: no block is touched and nothing of it is an entity. The shapes themselves are in EarthScenes.
 */
public final class EarthEffects {
	private static final List<double[]> ARRIVED = new ArrayList<double[]>();
	private static final List<EarthScenes.Scene> SCENES = new ArrayList<EarthScenes.Scene>();
	private static World world;

	/** Any thread: kept until the client's own tick or frame. */
	public static void onPacket(AMDataReader reader){
		int kind = reader.getByte(), id = reader.getInt(), seed = reader.getInt(), n = reader.getByte();
		double[] all = new double[n + 3];
		all[0] = kind;
		all[1] = id;
		all[2] = seed;
		for (int i = 0; i < n; i++) all[i + 3] = reader.getDouble();
		synchronized (ARRIVED){
			if (ARRIVED.size() < 256) ARRIVED.add(all);
		}
	}

	private static void clear(){
		synchronized (ARRIVED){
			ARRIVED.clear();
		}
		SCENES.clear();
		GuardianBits.clear();
		GuardianScreen.clear();
	}

	static void add(EarthScenes.Scene scene){
		if (SCENES.size() < 160 && (scene.warns() || !AMCore.config.NoGFX())) SCENES.add(scene);
	}

	/** A copy, for whoever may add another meanwhile. */
	static List<EarthScenes.Scene> showing(){
		return new ArrayList<EarthScenes.Scene>(SCENES);
	}

	private static void arrive(Minecraft mc){
		List<double[]> all;
		synchronized (ARRIVED){
			if (ARRIVED.isEmpty()) return;
			all = new ArrayList<double[]>(ARRIVED);
			ARRIVED.clear();
		}
		for (double[] a : all){
			double[] v = new double[a.length - 3];
			System.arraycopy(a, 3, v, 0, v.length);
			try {
				show(mc, (int)a[0], (int)a[1], (int)a[2], v);
			} catch (RuntimeException e){
				FMLLog.warning("[guardian] effect %d could not be shown: %s", (int)a[0], e);
			}
		}
	}

	static EntityEarthGuardian boss(int id){
		Entity e = world == null ? null : world.getEntityByID(id);
		return e instanceof EntityEarthGuardian ? (EntityEarthGuardian)e : null;
	}

	/** How strongly something this far is felt, 0..1. */
	static double felt(Minecraft mc, double x, double y, double z, double reach){
		return Math.max(0.0D, 1.0D - Math.sqrt(mc.thePlayer.getDistanceSq(x, y, z)) / reach);
	}

	private static void show(Minecraft mc, int kind, int id, int seed, double[] v){
		if (kind >= am2.bosses.ender.EnderShow.FIRST){
			EnderEffects.show(mc, kind, id, seed, v);
			return;
		}
		if (kind <= FireShow.LAST){
			FireEffects.show(mc, kind, id, seed, v);
			return;
		}
		if (kind <= am2.bosses.orathion.fight.OrathionShow.LAST){
			OrathionEffects.show(mc, kind, id, seed, v);
			return;
		}
		if (kind == WinterShow.KIND){
			WinterEffects.show(mc, id, seed, v);
			return;
		}
		if (kind == am2.bosses.nature.NatureShow.KIND){
			NatureEffects.show(mc, id, seed, v);
			return;
		}
		if (kind == WaterShow.KIND){
			WaterEffects.show(mc, id, seed, v);
			return;
		}
		if (kind == AirShow.AIR){
			AirEffects.show(mc, id, seed, v);
			return;
		}
		if (kind == am2.armor.archmage.ArchmageShow.KIND){
			ArchmageAura.show(mc, id, seed, v);
			return;
		}
		if (kind == 70){
			LightningEffects.show(mc, id, seed, v);
			return;
		}
		if (kind == LifeShow.KIND){
			LifeEffects.show(mc, id, seed, v);
			return;
		}
		if (kind >= ArcaneShow.FIRST){
			ArcaneEffects.show(mc, kind, id, seed, v);
			return;
		}
		if (kind == EarthShow.ARMOR){
			EarthArmorEffects.show(mc, id, seed, v);
			return;
		}
		EntityEarthGuardian boss = boss(id);
		float[] tint = boss != null ? EarthBody.tint(boss) : GuardianDraw.JADE;
		double x = v[0], y = v[1], z = v[2];
		switch (kind){
		case EarthShow.RISE:
			add(new EarthScenes.Rise(id, seed, x, EarthShow.ground(world, x, y, z, 2, 5), z));
			break;
		case EarthShow.ROAR: {
			boolean enraged = v[3] > 0;
			float[] c = enraged ? GuardianDraw.EMBER : GuardianDraw.JADE;
			add(new EarthScenes.Shout(x, y + 3.6D, z, c, enraged ? 1.3D : 1.0D));
			add(new EarthScenes.Cracks(world, seed, x, y, z, enraged ? 11.0D : 7.5D, enraged ? 11 : 8, c, 5.0D));
			add(new EarthScenes.Slabs(world, seed, x, y, z, enraged ? 6.0D : 5.0D));
			if (enraged) add(new EarthScenes.Vents(world, seed, x, y, z, 8.0D, 11));
			GuardianBits.burst(world, x, y, z, enraged ? 1.4D : 1.0D, c);
			GuardianScreen.hit(x, y + 3.6D, z, (enraged ? 1.1D : 0.85D) * felt(mc, x, y, z, 48), c);
			if (!enraged && felt(mc, x, y, z, 48) > 0) GuardianScreen.name(StatCollector.translateToLocal("entity.arsmagica2.BossEarthGuardian.name"), StatCollector.translateToLocal("am2.guardian.earth.title"), c);
			if (enraged && felt(mc, x, y, z, 48) > 0) GuardianScreen.name(StatCollector.translateToLocal("am2.guardian.earth.enraged"), StatCollector.translateToLocal("am2.guardian.earth.enraged.title"), c);
			break;
		}
		case EarthShow.ENRAGE:
			add(new EarthScenes.Gathering(id, x, y, z, EarthRules.ENRAGE_BURST / 20.0D, GuardianDraw.EMBER));
			break;
		case EarthShow.IMPACT: {
			double power = v[3];
			for (EarthScenes.Scene s : showing()) if (s instanceof EarthScenes.Boulder) ((EarthScenes.Boulder)s).broken(id, x, y, z);
			add(new EarthScenes.Blow(x, y, z, power, tint));
			if (power > 0.2D) add(new EarthScenes.Cracks(world, seed, x, y, z, 2.0D + 6.5D * power, 5 + (int)(6 * power), tint, 2.5D + 2.0D * power));
			if (power > 0.25D) add(new EarthScenes.Slabs(world, seed, x, y, z, 1.4D + 4.2D * power));
			if (power > 1.4D) add(new EarthScenes.Vents(world, seed, x, y, z, 7.0D, 9));
			GuardianBits.burst(world, x, y, z, power, tint);
			GuardianScreen.hit(x, y, z, power * (0.25D + 0.75D * felt(mc, x, y, z, 40)) * (felt(mc, x, y, z, 64) > 0 ? 1 : 0), tint);
			break;
		}
		case EarthShow.WAVE:
			add(new EarthScenes.Wave(x, y, z, v[3], tint));
			break;
		case EarthShow.LEAP:
			add(new EarthScenes.Leap(id, new double[]{x, y, z}, new double[]{v[3], v[4], v[5]}, v[6], tint));
			break;
		case EarthShow.FISSURE:
			add(new EarthScenes.Fissure(world, seed, x, y, z, v[3], v[4], v[5] / 20.0D, tint));
			break;
		case EarthShow.MONOLITHS:
			add(new EarthScenes.Monoliths(id, seed, x, y, z, tint));
			break;
		case EarthShow.MONOLITH:
			add(new EarthScenes.Falling(seed, new double[]{x, y, z}, new double[]{v[3], v[4] + 0.6D, v[5]}, v[6] / 20.0D, tint));
			break;
		case EarthShow.BOULDER:
			add(new EarthScenes.Boulder(id, seed, new double[]{x, y, z}, new double[]{v[3], v[4], v[5]}, v[6] / 20.0D, tint));
			break;
		case EarthShow.AIM:
			add(new EarthScenes.Aim(x, y, z, v[3], v[4] / 20.0D));
			break;
		case EarthShow.GATHER:
			add(new EarthScenes.Judgement(world, id, seed, x, y, z));
			break;
		case EarthShow.THROW:
			for (EarthScenes.Scene s : showing()) if (s instanceof EarthScenes.Judgement && ((EarthScenes.Judgement)s).boss == id) ((EarthScenes.Judgement)s).thrown(new double[]{v[3], v[4], v[5]}, v[6] / 20.0D);
			break;
		case EarthShow.SHATTER:
			for (EarthScenes.Scene s : showing()) if (s instanceof EarthScenes.Judgement && ((EarthScenes.Judgement)s).boss == id) ((EarthScenes.Judgement)s).shatter(world);
			GuardianScreen.hit(x, y + 9, z, 0.8D * felt(mc, x, y, z, 48), GuardianDraw.WHITE);
			break;
		case EarthShow.RITUAL:
			add(new RitualScenes.Ritual(v));
			break;
		case EarthShow.RITUAL_END:
			for (EarthScenes.Scene s : showing()) if (s instanceof RitualScenes.Ritual) ((RitualScenes.Ritual)s).end(x, z);
			break;
		case EarthShow.ANSWER: {
			float[] c = GuardianDraw.rgb((int)v[3]);
			add(new EarthScenes.Shout(x, y, z, c, 0.75D));
			if (v.length > 4 && v[4] > 0) add(new EarthScenes.Frozen(id, seed, x, y, z, v[4] > 1, c));
			for (int i = GuardianBits.many(46); i > 0; i--) GuardianBits.streak(x, y, z, GuardianBits.jitter(11), 2 + GuardianBits.jitter(9), GuardianBits.jitter(11), 0.6D, 0.07D, i % 3 == 0 ? GuardianDraw.WHITE : c);
			GuardianScreen.hit(x, y, z, 0.6D * felt(mc, x, y, z, 48), c);
			break;
		}
		case EarthShow.CHARGE:
			add(new EarthScenes.Charge(id, x, y, z, v[3] > 0, v[4] / 20.0D, v[5], tint));
			break;
		case EarthShow.PUNCH:
			add(new EarthScenes.Punch(world, x, y, z, v[3], v[4], v[5] > 0, tint));
			GuardianScreen.hit(x, y, z, (v[5] > 0 ? 0.40D : 0.28D) * felt(mc, x, y, z, 20), tint);
			break;
		case EarthShow.STOPPED:
			for (EarthScenes.Scene s : showing()) if (s instanceof EarthScenes.Fissure) ((EarthScenes.Fissure)s).stop(x, z, v[3], v[4], v[5]);
			break;
		case EarthShow.DEATH:
			add(new EarthScenes.Death(world, id, seed, x, EarthShow.ground(world, x, y, z, 2, 5), z, boss == null || boss.getLearnt() == SpellElement.NONE ? GuardianDraw.GOLD : GuardianDraw.rgb(boss.getLearnt().colour)));
			GuardianScreen.hit(x, y + 3, z, 0.9D * felt(mc, x, y, z, 48), GuardianDraw.WHITE);
			break;
		default:
			break;
		}
	}

	/** A barrier for every Guardian that has one. */
	private static void arenas(){
		for (Object o : world.loadedEntityList){
			if (!(o instanceof IArenaBoss) || !((IArenaBoss)o).getArena().isOpen() || ((EntityLivingBase)o).getHealth() <= 0) continue;
			int id = ((Entity)o).getEntityId();
			boolean shown = false;
			for (EarthScenes.Scene s : SCENES) shown |= s instanceof RitualScenes.Arena && ((RitualScenes.Arena)s).boss == id;
			if (!shown) add(new RitualScenes.Arena(world, id, ((IArenaBoss)o).getArena()));
		}
	}

	/** The barrier stands until a dying Guardian bursts. */
	static boolean dying(Entity e){
		return e instanceof EntityEarthGuardian && ((EntityEarthGuardian)e).getDyingTicks() < EarthRules.DIE_BURST
				|| e instanceof am2.bosses.EntityEnderGuardian && ((am2.bosses.EntityEnderGuardian)e).getDyingTicks() < am2.bosses.ender.EnderRules.DIE_BURST
				|| e instanceof EntityWinterGuardian && ((EntityWinterGuardian)e).getDyingTicks() < WinterRules.DIE_BURST
				|| e instanceof am2.bosses.EntityNatureGuardian && ((am2.bosses.EntityNatureGuardian)e).getDyingTicks() < am2.bosses.nature.NatureRules.DIE_BURST
				|| e instanceof EntityWaterGuardian && ((EntityWaterGuardian)e).getDyingTicks() < WaterRules.DIE_BURST
				|| e instanceof EntityLifeGuardian && ((EntityLifeGuardian)e).getDyingTicks() < LifeRules.DIE_BURST
				|| e instanceof EntityArcaneGuardian && ((EntityArcaneGuardian)e).getDyingTicks() < ArcaneRules.DIE_BURST
				|| e instanceof am2.bosses.EntityLightningGuardian && ((am2.bosses.EntityLightningGuardian)e).getDyingTicks() < am2.bosses.lightning.LightningRules.DIE_BURST
				|| e instanceof EntityAirGuardian && ((EntityAirGuardian)e).getDyingTicks() < AirRules.DIE_BURST
				|| e instanceof EntityFireGuardian && ((EntityFireGuardian)e).getDyingTicks() < FireRules.DIE_BURST;
	}

	/** Where it is in its jump, exactly, or null when it is not jumping or it was not seen to jump. */
	static double[] leaping(EntityEarthGuardian boss, double tick){
		if (tick > EarthRules.LEAP_LAND + 2) return null;
		for (int i = SCENES.size() - 1; i >= 0; i--){
			EarthScenes.Scene s = SCENES.get(i);
			if (s instanceof EarthScenes.Leap && ((EarthScenes.Leap)s).boss == boss.getEntityId() && s.age() < 2.6D) return EarthRules.leap(tick, ((EarthScenes.Leap)s).from, ((EarthScenes.Leap)s).to, ((EarthScenes.Leap)s).height);
		}
		return null;
	}

	// ---------------------------------------------------------------- the game's events

	@SubscribeEvent
	public void tick(TickEvent.ClientTickEvent event){
		if (event.phase != TickEvent.Phase.END) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.theWorld != world){
			// packets of the new world may be waiting already; what is on show is of the old one
			world = mc.theWorld;
			SCENES.clear();
			GuardianBits.clear();
			GuardianScreen.clear();
		}
		if (world == null || mc.thePlayer == null){
			clear();
			return;
		}
		arrive(mc);
		GuardianBits.tick();
		double dark = 0;
		float[] tint = GuardianDraw.EMBER;
		for (Iterator<EarthScenes.Scene> it = SCENES.iterator(); it.hasNext(); ){
			EarthScenes.Scene s = it.next();
			if (s.age() > s.life) it.remove();
		}
		arenas();
		EarthArmorEffects.tick(world);
		ArchmageAura.tick(mc);
		// a scene may add others while it is asked
		for (EarthScenes.Scene s : showing()){
			s.tick(world);
			double d = s.dark() * Math.min(1.0D, 1.6D * felt(mc, s.x, s.y, s.z, 56));
			if (d > dark){
				dark = d;
				tint = s.tint;
			}
		}
		GuardianScreen.darken(dark, tint);
	}

	@SubscribeEvent
	public void frame(TickEvent.RenderTickEvent event){
		Minecraft mc = Minecraft.getMinecraft();
		if (event.phase == TickEvent.Phase.START && world != null && world == mc.theWorld && mc.thePlayer != null) arrive(mc);
	}

	@SubscribeEvent
	public void screen(RenderGameOverlayEvent.Pre event){
		if (event.type != RenderGameOverlayEvent.ElementType.ALL) return;
		GuardianScreen.draw(Minecraft.getMinecraft(), event.resolution, event.partialTicks);
	}

	@SubscribeEvent
	public void screen(RenderGameOverlayEvent.Post event){
		if (event.type == RenderGameOverlayEvent.ElementType.HOTBAR) ArchmageAura.screen(Minecraft.getMinecraft(), event.resolution);
	}

	@SubscribeEvent
	public void zoom(FOVUpdateEvent event){
		event.newfov *= GuardianScreen.zoom();
	}

	@SubscribeEvent
	public void draw(RenderWorldLastEvent event){
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.theWorld == null) return;
		double[] cam = {RenderManager.renderPosX, RenderManager.renderPosY, RenderManager.renderPosZ};
		GuardianScreen.project(cam);
		GuardianDraw.partial = event.partialTicks;
		double[][] view = GuardianDraw.view();
		Tessellator t = Tessellator.instance;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_POLYGON_BIT);
		try {
			GL11.glDisable(GL11.GL_LIGHTING);
			GL11.glDisable(GL11.GL_BLEND);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			GL11.glEnable(GL11.GL_CULL_FACE);
			GL11.glCullFace(GL11.GL_BACK);
			GL11.glDepthMask(true);
			// stone
			mc.entityRenderer.enableLightmap(event.partialTicks);
			mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
			t.startDrawingQuads();
			for (EarthScenes.Scene s : SCENES) s.stones(t, cam);
			GuardianBits.chips(t, cam);
			t.draw();
			mc.entityRenderer.disableLightmap(event.partialTicks);
			GuardianRock.ink(t, 0.045D);
			// marks on the ground, dark first
			GL11.glDisable(GL11.GL_CULL_FACE);
			GL11.glEnable(GL11.GL_ALPHA_TEST);
			mc.getTextureManager().bindTexture(TextureMap.locationItemsTexture);
			t.startDrawingQuads();
			for (EarthScenes.Scene s : SCENES) s.items(t, cam, view);
			t.draw();
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glEnable(GL11.GL_BLEND);
			GL11.glDepthMask(false);
			GL11.glShadeModel(GL11.GL_SMOOTH);
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GuardianDraw.normal();
			for (EarthScenes.Scene s : SCENES) s.marks(t, cam);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			GuardianDraw.additive();
			mc.getTextureManager().bindTexture(GuardianDraw.SEAL);
			for (EarthScenes.Scene s : SCENES) s.seals(t, cam);
			GuardianDraw.normal();
			mc.getTextureManager().bindTexture(GuardianDraw.DUST);
			GuardianBits.lumps(t, cam, view, GuardianBits.day(mc));
			GuardianDraw.additive();
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			for (EarthScenes.Scene s : SCENES) s.lights(t, cam, view);
			GuardianBits.lights(t, cam, view);
			GL11.glEnable(GL11.GL_TEXTURE_2D);
			mc.getTextureManager().bindTexture(GuardianDraw.STAR);
			t.startDrawingQuads();
			for (EarthScenes.Scene s : SCENES) s.stars(t, cam, view);
			t.draw();
			GuardianDraw.normal();
		} finally {
			GL11.glPopAttrib();
			GL11.glColor4f(1, 1, 1, 1);
		}
	}

	/** The core of a living Guardian near a point, or that point. */
	static double[] core(int id, double x, double y, double z){
		EntityEarthGuardian boss = boss(id);
		return boss == null || boss.isDead ? new double[]{x, y + 3.2D, z} : new double[]{boss.posX, boss.posY + 3.2D, boss.posZ};
	}

	/** Whether it is still doing this. */
	static boolean doing(int id, BossActions action){
		EntityEarthGuardian boss = boss(id);
		return boss != null && !boss.isDead && boss.getHealth() > 0 && boss.getCurrentAction() == action;
	}
}

package am2.spell.slash;

import am2.AMCore;
import am2.api.spell.component.interfaces.ISpellModifier;
import am2.api.spell.enums.Affinity;
import am2.api.spell.enums.SpellModifiers;
import am2.damage.DamageSourceSlash;
import am2.network.AMDataReader;
import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import am2.playerextensions.ExtendedProperties;
import am2.spell.ClaimGuard;
import am2.spell.SpellImmunity;
import am2.spell.SpellUtils;
import am2.spell.modifiers.Colour;
import am2.utility.EntityUtilities;
import am2.utility.WorldHeight;
import cpw.mods.fml.common.FMLLog;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.S0BPacketAnimation;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.world.BlockEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dismantle (Silver) and World Slash (Golden), on the server. The spell asks the caster's game to open a screen
 * where they draw (SLASH_OPEN); what they draw comes back (SLASH_DRAW) and is checked. The cut then happens in two
 * beats, like the real thing: first the line appears and whatever it crosses is held still (SLASH_FX), then a moment
 * later the world falls apart: creatures take the damage, blocks break, and everyone near is told what to show
 * (SLASH_HIT). Everything that touches the world is done on the server's own tick.
 */
public final class SlashCasting {
	private static final class Session {
		boolean golden;
		/** Distance of the aimed point, or -1 for the whole way. */
		double center;
		long expires;
		double far, slab;
		int strokes, blocks, depth;
		float bonus;
		/** How the cut looks: see {@link #style}, and a custom colour or -1. */
		int style, color;
	}

	/** What was drawn and checked, waiting for the server's tick. */
	private static final class Drawn {
		EntityPlayerMP caster;
		Session session;
		double[][] us, vs;
		int[] counts;
		double aspect, fov;
		/** How far behind and above the caster's eyes the camera they drew through was. */
		double back, lift;
	}

	private static final class Victim {
		EntityLivingBase entity;
		int strokes;
		double[] direction, normal;
	}

	/** A cut that has been drawn and is waiting for its second beat. */
	private static final class Plan {
		UUID caster;
		int dimension;
		long at;
		boolean golden;
		float bonus;
		int style, color;
		double[] middle;
		double hardest;
		int maxBlocks;
		List<Victim> victims = new ArrayList<Victim>();
		/** Candidate blocks, nearest first: x, y, z, distance squared, then the normal of the cut plane there. */
		List<double[]> blocks = new ArrayList<double[]>();
	}

	private static final class Bleed {
		EntityLivingBase entity;
		UUID caster;
		long until, next;
		float damage;
	}

	private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<UUID, Session>();
	private static final Map<UUID, Long> READY = new ConcurrentHashMap<UUID, Long>();
	private static final List<Drawn> INBOX = new ArrayList<Drawn>();
	private static final List<Plan> PLANS = new ArrayList<Plan>();
	private static final List<Bleed> BLEEDS = new ArrayList<Bleed>();
	private static long ticks;

	private SlashCasting(){}

	/**
	 * The spell is cast: asks the caster to draw.
	 *
	 * @param center how far away the aimed point is, or a negative number for a cast on oneself
	 * @return false when it may not be cast now (still cooling down, no way to draw)
	 */
	public static boolean open(EntityPlayerMP caster, ItemStack stack, double center, boolean golden){
		long now = caster.worldObj.getTotalWorldTime();
		Session open = SESSIONS.get(caster.getUniqueID());
		if (open != null && now <= open.expires) return true;
		Long ready = READY.get(caster.getUniqueID());
		if (ready != null && now < ready && ready - now <= SlashRules.COOLDOWN_TICKS){
			caster.addChatMessage(new ChatComponentTranslation("am2.slash.cooling"));
			return false;
		}
		// told before drawing, not after: the shortest line already costs this
		float least = SlashRules.mana(0, golden, AMCore.config.worldSlashManaCost());
		if (golden && !caster.capabilities.isCreativeMode && ExtendedProperties.For(caster).getCurrentMana() < least){
			caster.addChatMessage(new ChatComponentTranslation("am2.slash.noManaOpen", (int)Math.ceil(least)));
			return false;
		}
		// the real values of the modifiers, so that Solar and Lunar count too, each in units of its plain modifier
		double range = levelOf(stack, caster, SpellModifiers.RANGE, 4.0D);
		double radius = levelOf(stack, caster, SpellModifiers.RADIUS, 0.7D);
		double duration = levelOf(stack, caster, SpellModifiers.DURATION, 2.2D);
		Session session = new Session();
		session.golden = golden;
		session.center = center;
		session.far = SlashRules.far(golden, range);
		session.slab = SlashRules.slab(golden, radius);
		session.strokes = SlashRules.strokes(golden);
		session.blocks = SlashRules.blocks(golden, radius);
		session.depth = SlashRules.depth(golden, radius);
		session.bonus = SpellUtils.instance.countModifiers(SpellModifiers.DAMAGE, stack, 0) == 0 ? 0
				: (float)SpellUtils.instance.getModifiedDouble_Add(0, stack, caster, caster, caster.worldObj, 0, SpellModifiers.DAMAGE);
		session.color = -1;
		session.style = styleOf(stack, session);
		double seconds = SlashRules.seconds(golden, duration);
		session.expires = now + (long)(seconds * 20.0D) + SlashRules.GRACE_TICKS;
		SESSIONS.put(caster.getUniqueID(), session);
		double[] window = SlashRules.window(center, session.slab, session.far);
		AMNetHandler.INSTANCE.sendPacketToClientPlayer(caster, AMPacketIDs.SLASH_OPEN,
				new AMDataWriter().add(golden ? 1 : 0).add((float)seconds).add(session.strokes).add(SlashRules.MAX_POINTS)
						.add((float)window[0]).add((float)window[1])
						.add((float)caster.posX).add((float)(caster.posY + caster.getEyeHeight())).add((float)caster.posZ)
						.add(session.style).add(session.color).generate());
		return true;
	}

	/**
	 * How the cut looks: 0 plain, 1 fire, 2 ice, 3 lightning, 4 solar, 5 lunar, 6 ender, 7 nature, 8 arcane, 9 water,
	 * 10 earth, 11 air. Solar and Lunar come first, then the spell's own affinity. A Colour modifier sets the colour.
	 */
	private static int styleOf(ItemStack stack, Session session){
		boolean solar = false, lunar = false;
		try {
			for (ISpellModifier modifier : SpellUtils.instance.getModifiersForStage(stack, 0)){
				if (modifier == null) continue;
				if (modifier.getID() == 12) solar = true;
				else if (modifier.getID() == 10) lunar = true;
				if (modifier instanceof Colour && session.color == -1){
					byte[] meta = SpellUtils.instance.getModifierMetadataFromStack(stack, modifier, 0, 0);
					session.color = (int)modifier.getModifier(SpellModifiers.COLOR, null, null, null, meta);
				}
			}
		} catch (RuntimeException e){
			FMLLog.warning("[slash] could not read the modifiers: %s", e);
		}
		if (solar) return 4;
		if (lunar) return 5;
		Affinity affinity = SpellUtils.instance.mainAffinityFor(stack);
		if (affinity == null) return 0;
		switch (affinity){
		case FIRE: return 1;
		case ICE: return 2;
		case LIGHTNING: return 3;
		case ENDER: return 6;
		case NATURE:
		case LIFE: return 7;
		case ARCANE: return 8;
		case WATER: return 9;
		case EARTH: return 10;
		case AIR: return 11;
		default: return 0;
		}
	}

	/** What the modifiers of one kind add up to, in units of the plain modifier (Range 4, Radius 0.7, Duration 2.2). */
	private static double levelOf(ItemStack stack, EntityPlayerMP caster, SpellModifiers kind, double plain){
		if (SpellUtils.instance.countModifiers(kind, stack, 0) == 0) return 0.0D;
		double sum = SpellUtils.instance.getModifiedDouble_Add(0, stack, caster, caster, caster.worldObj, 0, kind);
		return Double.isNaN(sum) || Double.isInfinite(sum) ? 0.0D : Math.max(0.0D, sum / plain);
	}

	/** The caster's game sends what was drawn. */
	public static void draw(EntityPlayerMP caster, AMDataReader data){
		Session session = SESSIONS.remove(caster.getUniqueID());
		World world = caster.worldObj;
		long now = world.getTotalWorldTime();
		if (session == null || now > session.expires){
			FMLLog.info("[slash] a drawing arrived from %s but there was no open screen for it (session=%s)", caster.getCommandSenderName(), session == null ? "none" : "expired");
			return;
		}
		double[][] us, vs;
		int[] counts;
		double aspect, fov, back = 0, lift = 0;
		int strokes;
		try {
			strokes = Math.max(0, Math.min(session.strokes, data.getInt()));
			us = new double[strokes][];
			vs = new double[strokes][];
			counts = new int[strokes];
			for (int s = 0; s < strokes; s++){
				int n = data.getInt();
				if (n < 0 || n > SlashRules.MAX_POINTS * 4){
					FMLLog.info("[slash] a drawing with %d points was refused", n);
					return;
				}
				int keep = Math.min(n, SlashRules.MAX_POINTS);
				us[s] = new double[keep];
				vs[s] = new double[keep];
				for (int i = 0; i < n; i++){
					double u = SlashRules.unit(data.getFloat()), v = SlashRules.unit(data.getFloat());
					if (i < keep){
						us[s][i] = u;
						vs[s][i] = v;
					}
				}
				counts[s] = keep;
			}
			aspect = Math.max(1.0D, Math.min(3.5D, data.getFloat()));
			fov = Math.max(30.0D, Math.min(110.0D, data.getFloat()));
			if (session.golden && data.remaining() >= 8){
				back = SlashRules.within(data.getFloat(), SlashRules.CAMERA_BACK);
				lift = SlashRules.within(data.getFloat(), SlashRules.CAMERA_LIFT * 1.5D);
			}
			for (int s = 0; s < strokes; s++){
				// the same limit the screen applies: nothing longer or more tangled than a slash is cut
				counts[s] = SlashRules.allowed(us[s], vs[s], counts[s], aspect, session.golden);
			}
		} catch (RuntimeException e){
			FMLLog.warning("[slash] a drawing could not be read: %s", e);
			return;
		}
		StringBuilder shape = new StringBuilder();
		for (int s = 0; s < counts.length; s++) shape.append(s == 0 ? "" : ",").append(counts[s]);
		FMLLog.info("[slash] drawing received: %d strokes, points kept [%s], aspect %.2f, fov %.0f", strokes, shape, aspect, fov);
		READY.put(caster.getUniqueID(), now + SlashRules.COOLDOWN_TICKS);
		Drawn drawn = new Drawn();
		drawn.caster = caster;
		drawn.session = session;
		drawn.us = us;
		drawn.vs = vs;
		drawn.counts = counts;
		drawn.aspect = aspect;
		drawn.fov = fov;
		drawn.back = back;
		drawn.lift = lift;
		synchronized (INBOX){
			INBOX.add(drawn);
		}
	}

	/** Every server tick, at its end: new drawings become plans, plans reach their second beat, wounds bleed. */
	public static void tick(){
		ticks++;
		List<Drawn> incoming = null;
		synchronized (INBOX){
			if (!INBOX.isEmpty()){
				incoming = new ArrayList<Drawn>(INBOX);
				INBOX.clear();
			}
		}
		if (incoming != null){
			for (Drawn drawn : incoming){
				try {
					plan(drawn);
				} catch (RuntimeException e){
					FMLLog.warning("[slash] the cut could not be planned: %s", e);
				}
			}
		}
		for (Iterator<Plan> it = PLANS.iterator(); it.hasNext(); ){
			Plan plan = it.next();
			if (ticks < plan.at){
				hold(plan);
				continue;
			}
			it.remove();
			try {
				execute(plan);
			} catch (RuntimeException e){
				FMLLog.warning("[slash] the cut could not be finished: %s", e);
			}
		}
		if (!BLEEDS.isEmpty()) bleed();
	}

	// ---------------------------------------------------------------- first beat: the line appears

	private static void plan(Drawn drawn){
		EntityPlayerMP caster = drawn.caster;
		Session session = drawn.session;
		if (caster.isDead || caster.worldObj == null) return;
		double total = 0;
		int drawnStrokes = 0;
		for (int s = 0; s < drawn.counts.length; s++){
			if (drawn.counts[s] < 2) continue;
			total += SlashRules.length(drawn.us[s], drawn.vs[s], drawn.counts[s], drawn.aspect);
			drawnStrokes++;
		}
		if (drawnStrokes == 0){
			FMLLog.info("[slash] nothing to cut: no stroke was long enough");
			caster.addChatMessage(new ChatComponentTranslation("am2.slash.empty"));
			return;
		}
		float cost = SlashRules.mana(total, session.golden, AMCore.config.worldSlashManaCost());
		if (!caster.capabilities.isCreativeMode){
			ExtendedProperties props = ExtendedProperties.For(caster);
			if (props.getCurrentMana() < cost){
				caster.addChatMessage(new ChatComponentTranslation("am2.slash.noMana"));
				return;
			}
			props.deductMana(cost);
		}
		am2.progression.MageXp.cast(caster, session.golden ? am2.spell.SkillManager.instance.getSkill("WorldSlash") : am2.spell.SkillManager.instance.getSkill("Dismantle"), cost);
		World world = caster.worldObj;
		double[] forward = SlashRules.forward(caster.rotationYaw, caster.rotationPitch), right = SlashRules.right(caster.rotationYaw), up = SlashRules.up(right, forward);
		double tan = SlashRules.tanHalf(drawn.fov);
		double[] eye = {caster.posX, caster.posY + caster.getEyeHeight(), caster.posZ};
		double[] window = SlashRules.window(session.center, session.slab, session.far);
		double near = window[0] + drawn.back, far = window[1] + drawn.back;
		// everything is measured from where it was drawn
		double[] camera = SlashRules.camera(caster.rotationYaw, caster.rotationPitch, drawn.back, drawn.lift);
		for (int i = 0; i < 3; i++) eye[i] += camera[i];

		Plan plan = new Plan();
		plan.caster = caster.getUniqueID();
		plan.dimension = world.provider.dimensionId;
		plan.at = ticks + SlashRules.delay(session.golden);
		plan.golden = session.golden;
		plan.bonus = session.bonus;
		plan.style = session.style;
		plan.color = session.color;
		plan.hardest = SlashRules.hardness(session.golden);
		plan.maxBlocks = session.blocks;

		// creatures: whatever the strokes pass over, between the distances. They are held still until the cut lands.
		AxisAlignedBB area = AxisAlignedBB.getBoundingBox(eye[0] - far, eye[1] - far, eye[2] - far, eye[0] + far, eye[1] + far, eye[2] + far);
		for (Object o : world.getEntitiesWithinAABB(EntityLivingBase.class, area)){
			EntityLivingBase other = (EntityLivingBase)o;
			if (plan.victims.size() >= 60) break;
			if (other == caster || other.isDead || other.getHealth() <= 0) continue;
			double cx = other.posX - eye[0], cy = other.posY + other.height / 2 - eye[1], cz = other.posZ - eye[2];
			double[] seen = SlashRules.project(forward, right, up, tan, cx, cy, cz, Math.max(other.width, other.height) / 2.0D);
			int hits = 0, first = -1;
			for (int s = 0; s < drawn.counts.length; s++){
				if (drawn.counts[s] >= 2 && SlashRules.crosses(drawn.us[s], drawn.vs[s], drawn.counts[s], drawn.aspect, seen, near, far)){
					hits++;
					if (first < 0) first = s;
				}
			}
			if (hits == 0 || !mayTarget(caster, other)) continue;
			Victim victim = new Victim();
			victim.entity = other;
			victim.strokes = hits;
			double[] tangent = SlashRules.tangent(drawn.us[first], drawn.vs[first], drawn.counts[first], drawn.aspect, seen[0], seen[1]);
			victim.direction = SlashRules.worldDirection(right, up, tangent[0], tangent[1]);
			double length = Math.max(1.0E-6D, Math.sqrt(cx * cx + cy * cy + cz * cz));
			victim.normal = SlashRules.planeNormal(new double[]{cx / length, cy / length, cz / length}, victim.direction);
			plan.victims.add(victim);
			other.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, SlashRules.delay(session.golden) + 10, 6, true));
		}

		// blocks: along rays through the strokes, nearest first
		if (AMCore.config.slashBlocks()) collectBlocks(caster, session, drawn, plan, tan, forward, right, up, eye, near, far);

		// the middle of the cut, for the sound of the rift
		int longest = 0;
		for (int s = 1; s < drawn.counts.length; s++) if (drawn.counts[s] > drawn.counts[longest]) longest = s;
		int mid = drawn.counts[longest] / 2;
		double[] ray = SlashRules.ray(forward, right, up, tan, drawn.aspect, drawn.us[longest][mid], drawn.vs[longest][mid]);
		double depth = SlashRules.along(Math.min(far, near + (session.golden ? 14.0D : 6.0D)), drawn.back, ray, forward);
		plan.middle = new double[]{eye[0] + ray[0] * depth, eye[1] + ray[1] * depth, eye[2] + ray[2] * depth};
		PLANS.add(plan);
		// the hand that cuts, for everyone who sees the caster and for the caster too
		caster.swingItem();
		caster.playerNetServerHandler.sendPacket(new S0BPacketAnimation(caster, 0));
		FMLLog.info("[slash] planned: %d strokes, %d creatures, %d candidate blocks, lands in %d ticks", drawnStrokes, plan.victims.size(), plan.blocks.size(), SlashRules.delay(session.golden));

		// everyone near sees the line appear
		AMDataWriter writer = new AMDataWriter().add(caster.getEntityId()).add(session.golden ? 1 : 0).add((float)eye[0]).add((float)eye[1]).add((float)eye[2])
				.add((float)near).add((float)far).add(drawnStrokes);
		for (int s = 0; s < drawn.counts.length; s++){
			if (drawn.counts[s] < 2) continue;
			int points = Math.min(drawn.counts[s], 32);
			writer.add(points);
			for (int i = 0; i < points; i++){
				int k = points == drawn.counts[s] ? i : (int)Math.round(i * (drawn.counts[s] - 1) / (double)(points - 1));
				double[] r = SlashRules.ray(forward, right, up, tan, drawn.aspect, drawn.us[s][k], drawn.vs[s][k]);
				writer.add((float)r[0]).add((float)r[1]).add((float)r[2]);
			}
		}
		writer.add(session.style).add(session.color).add(SlashRules.delay(session.golden)).add(plan.victims.size());
		for (Victim v : plan.victims) writer.add(v.entity.getEntityId()).add((float)v.direction[0]).add((float)v.direction[1]).add((float)v.direction[2]);
		writer.add((float)drawn.back).add((float)forward[0]).add((float)forward[1]).add((float)forward[2]);
		AMNetHandler.INSTANCE.sendPacketToAllClientsNear(world.provider.dimensionId, eye[0], eye[1], eye[2], reach(session.golden), AMPacketIDs.SLASH_FX, writer.generate());
		world.playSoundEffect(eye[0], eye[1], eye[2], session.golden ? "arsmagica2:slash.golden.line" : "arsmagica2:slash.anticipation", session.golden ? 6.0F : 1.4F, 1.0F);
	}

	/** The golden cut lands tens of blocks away from its caster: the game fades a sound to nothing at 16 blocks for each unit of this. */
	private static final float GOLDEN_VOLUME = 14.0F;

	private static double reach(boolean golden){
		return golden ? 256.0D : 96.0D;
	}

	/** While the line is there and the cut has not landed yet, what it crosses does not move. */
	private static void hold(Plan plan){
		for (Victim victim : plan.victims){
			EntityLivingBase e = victim.entity;
			if (e.isDead) continue;
			e.motionX = 0;
			e.motionZ = 0;
			if (e.motionY > 0) e.motionY = 0;
			e.fallDistance = 0;
		}
	}

	/**
	 * Whom the cut may touch at all, asked once when it is planned. Pets (anyone's) and the caster's own team and
	 * summons are left alone, and so is whoever stands in a claim where the caster may not edit: the claim mod does not
	 * see the damage of a spell on a creature, only the attack event of a real blow.
	 */
	public static boolean mayTarget(EntityPlayerMP caster, EntityLivingBase other){
		if (!mayHurt(caster, other) || SpellImmunity.protects(other)) return false;
		if (caster.isOnSameTeam(other) || SlashTargets.tamed(other)) return false;
		if (EntityUtilities.isSummon(other) && EntityUtilities.getOwner(other) == caster.getEntityId()) return false;
		if (ClaimGuard.isForeignClaim(other, caster)) return false;
		return !MinecraftForge.EVENT_BUS.post(new AttackEntityEvent(caster, other));
	}

	/** What may still have changed when the cut lands. */
	private static boolean mayHurt(EntityPlayerMP caster, EntityLivingBase other){
		if (other instanceof EntityPlayer){
			EntityPlayer player = (EntityPlayer)other;
			if (player.capabilities.disableDamage) return false;
			MinecraftServer server = MinecraftServer.getServer();
			if (server == null || !server.isPVPEnabled() || !caster.canAttackPlayer(player)) return false;
		}
		return true;
	}

	private static void collectBlocks(EntityPlayerMP caster, Session session, Drawn drawn, Plan plan, double tan,
			double[] forward, double[] right, double[] up, double[] eye, double near, double far){
		World world = caster.worldObj;
		int bottom = WorldHeight.min(world), top = WorldHeight.max(world);
		final Map<Long, double[]> found = new LinkedHashMap<Long, double[]>();
		for (int s = 0; s < drawn.counts.length; s++){
			int count = drawn.counts[s];
			if (count < 2) continue;
			double[] us = drawn.us[s], vs = drawn.vs[s];
			double length = SlashRules.length(us, vs, count, drawn.aspect);
			// close enough together to leave no block whole between two rays, as far as a long golden cut goes
			int samples = session.golden ? Math.max(4, Math.min(900, (int)(length * tan * far / 0.6D))) : Math.max(4, Math.min(160, (int)(length / 0.03D)));
			for (int k = 0; k <= samples; k++){
				double at = k * (count - 1) / (double)samples;
				int i = Math.min(count - 2, (int)Math.floor(at));
				double f = at - i;
				double u = us[i] + (us[i + 1] - us[i]) * f, v = vs[i] + (vs[i + 1] - vs[i]) * f;
				double[] ray = SlashRules.ray(forward, right, up, tan, drawn.aspect, u, v);
				double[] direction = SlashRules.worldDirection(right, up, 2.0D * drawn.aspect * (us[i + 1] - us[i]), -2.0D * (vs[i + 1] - vs[i]));
				double[] normal = SlashRules.planeNormal(ray, direction);
				int solid = 0;
				double end = SlashRules.along(far, drawn.back, ray, forward);
				for (double t = SlashRules.along(near, drawn.back, ray, forward); t <= end && solid < session.depth; t += 0.45D){
					int x = MathHelper.floor_double(eye[0] + ray[0] * t), y = MathHelper.floor_double(eye[1] + ray[1] * t), z = MathHelper.floor_double(eye[2] + ray[2] * t);
					if (y < bottom || y >= top || !world.blockExists(x, y, z)) continue;
					Block block = world.getBlock(x, y, z);
					if (block.isAir(world, x, y, z) || block.getMaterial().isLiquid()) continue;
					long key = ((long)x & 0x3FFFFFFL) << 38 | ((long)z & 0x3FFFFFFL) << 12 | ((long)y & 0xFFFL);
					if (!found.containsKey(key)){
						double dx = x + 0.5D - eye[0], dy = y + 0.5D - eye[1], dz = z + 0.5D - eye[2];
						found.put(key, new double[]{x, y, z, dx * dx + dy * dy + dz * dz, normal[0], normal[1], normal[2], direction[0], direction[1], direction[2]});
					}
					solid++;
				}
			}
		}
		plan.blocks = new ArrayList<double[]>(found.values());
		Collections.sort(plan.blocks, new Comparator<double[]>(){
			public int compare(double[] a, double[] b){
				return Double.compare(a[3], b[3]);
			}
		});
	}

	// ---------------------------------------------------------------- second beat: the world falls apart

	private static void execute(Plan plan){
		MinecraftServer server = MinecraftServer.getServer();
		if (server == null) return;
		World world = server.worldServerForDimension(plan.dimension);
		if (world == null) return;
		EntityPlayerMP caster = (EntityPlayerMP)world.func_152378_a(plan.caster);
		if (caster == null || caster.isDead) return;
		int delay = SlashRules.delay(plan.golden);

		List<Object[]> hits = new ArrayList<Object[]>();
		int kills = 0;
		for (Victim victim : plan.victims){
			EntityLivingBase other = victim.entity;
			if (other.isDead || other.getHealth() <= 0 || other.worldObj != world || !mayHurt(caster, other)) continue;
			other.removePotionEffect(Potion.moveSlowdown.id);
			for (int i = 0; i < victim.strokes; i++){
				float damage = SlashRules.damage(plan.golden, plan.bonus, other.getMaxHealth(), other instanceof EntityPlayer);
				other.hurtResistantTime = 0;
				other.attackEntityFrom(new DamageSourceSlash(caster, plan.golden), damage);
				if (other.isDead || other.getHealth() <= 0) break;
			}
			boolean killed = other.isDead || other.getHealth() <= 0;
			int bleedTicks = 0;
			if (killed){
				if (kills++ < 6) world.playSoundEffect(other.posX, other.posY + other.height / 2, other.posZ, "arsmagica2:slash.split", 1.2F, 1.0F);
			}else{
				bleedTicks = SlashRules.bleedTicks(plan.golden);
				startBleeding(other, caster, plan, bleedTicks);
			}
			hits.add(new Object[]{other.getEntityId(), killed, victim.normal, victim.direction, bleedTicks});
		}

		// blocks, nearest first, up to the limit; some of them are shown split in two
		List<double[]> pieces = new ArrayList<double[]>();
		List<int[]> pieceBlocks = new ArrayList<int[]>();
		int planned = Math.min(plan.blocks.size(), plan.maxBlocks);
		int shown = SlashRules.pieces(plan.golden), pieceStep = Math.max(1, (planned + shown - 1) / shown);
		Map<Long, Heap> drops = new LinkedHashMap<Long, Heap>();
		int taken = 0;
		for (double[] at : plan.blocks){
			if (taken >= plan.maxBlocks) break;
			int x = (int)at[0], y = (int)at[1], z = (int)at[2];
			if (!world.blockExists(x, y, z)) continue;
			Block block = world.getBlock(x, y, z);
			int meta = world.getBlockMetadata(x, y, z);
			if (!mayCut(caster, world, x, y, z, plan.hardest)) continue;
			if (taken % pieceStep == 0 && pieces.size() < shown && block.getRenderType() == 0){
				pieces.add(at);
				pieceBlocks.add(new int[]{Block.getIdFromBlock(block), meta});
			}
			if (plan.golden) clear(world, x, y, z, block, meta, taken < 48, drops);
			else world.func_147480_a(x, y, z, true);
			taken++;
		}
		for (Heap heap : drops.values()) for (ItemStack item : heap.items){
			EntityItem entity = new EntityItem(world, heap.x + 0.5D, heap.y + 0.5D, heap.z + 0.5D, item);
			entity.delayBeforeCanPickup = 10;
			world.spawnEntityInWorld(entity);
		}

		double[] centre = pieces.isEmpty() ? plan.middle : new double[]{pieces.get(0)[0] + 0.5D, pieces.get(0)[1] + 0.5D, pieces.get(0)[2] + 0.5D};
		AMDataWriter writer = new AMDataWriter().add(caster.getEntityId()).add(plan.golden ? 1 : 0).add(plan.style).add(plan.color).add(delay).add(hits.size());
		for (Object[] hit : hits){
			double[] normal = (double[])hit[2], direction = (double[])hit[3];
			writer.add(((Integer)hit[0]).intValue()).add(((Boolean)hit[1]).booleanValue() ? (byte)1 : (byte)0)
					.add((float)normal[0]).add((float)normal[1]).add((float)normal[2])
					.add((float)direction[0]).add((float)direction[1]).add((float)direction[2]).add(((Integer)hit[4]).intValue());
		}
		writer.add(pieces.size());
		for (int i = 0; i < pieces.size(); i++){
			double[] at = pieces.get(i);
			writer.add((int)at[0]).add((int)at[1]).add((int)at[2]).add(pieceBlocks.get(i)[0]).add(pieceBlocks.get(i)[1])
					.add((float)at[4]).add((float)at[5]).add((float)at[6]).add((float)at[7]).add((float)at[8]).add((float)at[9]);
		}
		FMLLog.info("[slash] landed: %d creatures hit, %d blocks broken (%d shown split)", hits.size(), taken, pieces.size());
		AMNetHandler.INSTANCE.sendPacketToAllClientsNear(plan.dimension, plan.middle[0], plan.middle[1], plan.middle[2], reach(plan.golden), AMPacketIDs.SLASH_HIT, writer.generate());
		world.playSoundEffect(plan.middle[0], plan.middle[1], plan.middle[2], plan.golden ? "arsmagica2:slash.golden.world" : "arsmagica2:slash.cut", plan.golden ? GOLDEN_VOLUME : 1.8F, 1.0F);
		world.playSoundEffect(plan.middle[0], plan.middle[1], plan.middle[2], plan.golden ? "arsmagica2:slash.golden.rift" : "arsmagica2:slash.rift", plan.golden ? GOLDEN_VOLUME : 1.2F, plan.golden ? 1.0F : 1.1F);
		if (taken > 0) world.playSoundEffect(centre[0], centre[1], centre[2], plan.golden ? "arsmagica2:slash.golden.debris" : "arsmagica2:slash.stone", plan.golden ? GOLDEN_VOLUME : 1.4F, 1.0F);
	}

	/**
	 * Takes out one block of a golden cut. A thousand blocks at once would leave a thousand items on the ground and as
	 * many bursts of particles: only some burst, and what they drop is gathered, one heap for every few blocks.
	 */
	private static void clear(World world, int x, int y, int z, Block block, int meta, boolean burst, Map<Long, Heap> drops){
		if (burst) world.playAuxSFX(2001, x, y, z, Block.getIdFromBlock(block) + (meta << 12));
		if (world.getGameRules().getGameRuleBooleanValue("doTileDrops") && !world.restoringBlockSnapshots){
			ArrayList<ItemStack> items = block.getDrops(world, x, y, z, meta, 0);
			float chance = ForgeEventFactory.fireBlockHarvesting(items, world, block, x, y, z, meta, 0, 1.0F, false, null);
			long key = ((long)(x >> CELL) & 0x3FFFFFFL) << 38 | ((long)(z >> CELL) & 0x3FFFFFFL) << 12 | ((long)(y >> CELL) & 0xFFFL);
			Heap heap = drops.get(key);
			if (heap == null) drops.put(key, heap = new Heap(x, y, z));
			for (ItemStack item : items) if (item != null && world.rand.nextFloat() <= chance) gather(heap.items, item.copy());
		}
		world.setBlock(x, y, z, Blocks.air, 0, 3);
	}

	/** Blocks that share a heap: a cube of two to this power. */
	private static final int CELL = 3;

	/** What the blocks of one place dropped, left where the first of them was. */
	private static final class Heap {
		final int x, y, z;
		final List<ItemStack> items = new ArrayList<ItemStack>();

		Heap(int x, int y, int z){
			this.x = x;
			this.y = y;
			this.z = z;
		}
	}

	private static void gather(List<ItemStack> heap, ItemStack item){
		for (ItemStack there : heap){
			if (!there.isItemEqual(item) || !ItemStack.areItemStackTagsEqual(there, item)) continue;
			int moved = Math.min(item.stackSize, there.getMaxStackSize() - there.stackSize);
			if (moved <= 0) continue;
			there.stackSize += moved;
			item.stackSize -= moved;
			if (item.stackSize <= 0) return;
		}
		heap.add(item);
	}

	private static void startBleeding(EntityLivingBase entity, EntityPlayerMP caster, Plan plan, int duration){
		Bleed bleed = new Bleed();
		bleed.entity = entity;
		bleed.caster = caster.getUniqueID();
		bleed.until = ticks + duration;
		bleed.next = ticks + SlashRules.BLEED_EVERY;
		bleed.damage = SlashRules.bleedDamage(plan.golden, plan.bonus, entity.getMaxHealth());
		for (Iterator<Bleed> it = BLEEDS.iterator(); it.hasNext(); ) if (it.next().entity == entity) it.remove();
		BLEEDS.add(bleed);
	}

	private static void bleed(){
		MinecraftServer server = MinecraftServer.getServer();
		for (Iterator<Bleed> it = BLEEDS.iterator(); it.hasNext(); ){
			Bleed bleed = it.next();
			EntityLivingBase e = bleed.entity;
			if (ticks > bleed.until || e.isDead || e.getHealth() <= 0 || server == null){
				it.remove();
				continue;
			}
			if (ticks < bleed.next) continue;
			bleed.next += SlashRules.BLEED_EVERY;
			EntityPlayer caster = e.worldObj == null ? null : e.worldObj.func_152378_a(bleed.caster);
			if (caster == null){
				it.remove();
				continue;
			}
			e.hurtResistantTime = 0;
			e.attackEntityFrom(new DamageSourceSlash(caster, false), bleed.damage);
		}
	}

	private static boolean mayCut(EntityPlayerMP caster, World world, int x, int y, int z, double hardest){
		Block block = world.getBlock(x, y, z);
		int meta = world.getBlockMetadata(x, y, z);
		float hardness = block.getBlockHardness(world, x, y, z);
		if (hardness < 0 || hardness > hardest || block.hasTileEntity(meta) || !caster.capabilities.allowEdit) return false;
		MinecraftServer server = MinecraftServer.getServer();
		if (server != null && server.isBlockProtected(world, x, y, z, caster)) return false;
		if (!world.canMineBlock(caster, x, y, z) || !caster.canPlayerEdit(x, y, z, 1, caster.getCurrentEquippedItem())) return false;
		return !MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(x, y, z, world, block, meta, caster));
	}

	/** A player died or changed dimension: the screen they had open, or a drawing not planned yet, is worth nothing now. */
	public static void interrupt(EntityPlayer player){
		SESSIONS.remove(player.getUniqueID());
		synchronized (INBOX){
			for (Iterator<Drawn> it = INBOX.iterator(); it.hasNext(); )
				if (it.next().caster.getUniqueID().equals(player.getUniqueID())) it.remove();
		}
	}

	/** A player left the game: nothing of theirs is kept. */
	public static void left(EntityPlayer player){
		interrupt(player);
		READY.remove(player.getUniqueID());
	}

	/** The world was closed. In singleplayer the next one runs in the same game and must not inherit anything. */
	public static void reset(){
		SESSIONS.clear();
		READY.clear();
		synchronized (INBOX){
			INBOX.clear();
		}
		PLANS.clear();
		BLEEDS.clear();
	}
}

package am2.spell.slash;

import am2.AMCore;
import am2.damage.DamageSourceSlash;
import am2.network.AMDataReader;
import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import am2.playerextensions.ExtendedProperties;
import am2.spell.SpellImmunity;
import am2.spell.SpellUtils;
import am2.api.spell.enums.SpellModifiers;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.BlockEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Dismantle (Silver) and World Slash (Golden), on the server. The spell asks the caster's game to open a screen
 * where they draw (SLASH_OPEN); what they draw comes back (SLASH_DRAW) and is checked, turned into rays of the
 * caster's own camera, and cuts creatures and blocks along them; everyone near is shown the cut (SLASH_FX).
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
	}

	private static final Map<UUID, Session> SESSIONS = new HashMap<UUID, Session>();
	private static final Map<UUID, Long> READY = new HashMap<UUID, Long>();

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
		double seconds = SlashRules.seconds(golden, duration);
		session.expires = now + (long)(seconds * 20.0D) + SlashRules.GRACE_TICKS;
		SESSIONS.put(caster.getUniqueID(), session);
		AMNetHandler.INSTANCE.sendPacketToClientPlayer(caster, AMPacketIDs.SLASH_OPEN,
				new AMDataWriter().add(golden ? 1 : 0).add((float)seconds).add(session.strokes).add(SlashRules.MAX_POINTS).generate());
		return true;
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
		if (session == null || now > session.expires) return;
		double[][] us, vs;
		int[] counts;
		double aspect, fov;
		int strokes;
		try {
			strokes = Math.max(0, Math.min(session.strokes, data.getInt()));
			us = new double[strokes][];
			vs = new double[strokes][];
			counts = new int[strokes];
			for (int s = 0; s < strokes; s++){
				int n = data.getInt();
				if (n < 0 || n > SlashRules.MAX_POINTS * 4) return;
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
			for (int s = 0; s < strokes; s++){
				// the same limit the screen applies: nothing longer or more tangled than a slash is cut
				counts[s] = SlashRules.allowed(us[s], vs[s], counts[s], aspect, session.golden);
			}
		} catch (RuntimeException e){
			return;
		}
		READY.put(caster.getUniqueID(), now + SlashRules.COOLDOWN_TICKS);
		double total = 0;
		int drawn = 0;
		for (int s = 0; s < counts.length; s++){
			if (counts[s] < 2) continue;
			total += SlashRules.length(us[s], vs[s], counts[s], aspect);
			drawn++;
		}
		if (drawn == 0) return;
		float cost = SlashRules.mana(total, session.golden);
		if (!caster.capabilities.isCreativeMode){
			ExtendedProperties props = ExtendedProperties.For(caster);
			if (props.getCurrentMana() < cost){
				caster.addChatMessage(new ChatComponentTranslation("am2.slash.noMana"));
				return;
			}
			props.deductMana(cost);
		}
		cut(caster, session, us, vs, counts, aspect, fov);
	}

	private static void cut(EntityPlayerMP caster, Session session, double[][] us, double[][] vs, int[] counts, double aspect, double fov){
		World world = caster.worldObj;
		double[] forward = SlashRules.forward(caster.rotationYaw, caster.rotationPitch), right = SlashRules.right(caster.rotationYaw), up = SlashRules.up(right, forward);
		double tan = SlashRules.tanHalf(fov);
		double[] eye = {caster.posX, caster.posY + caster.getEyeHeight(), caster.posZ};
		double[] window = SlashRules.window(session.center, session.slab, session.far);
		double near = window[0], far = window[1];

		// creatures: whatever the strokes pass over, between the distances
		AxisAlignedBB area = AxisAlignedBB.getBoundingBox(eye[0] - far, eye[1] - far, eye[2] - far, eye[0] + far, eye[1] + far, eye[2] + far);
		int hurt = 0;
		for (Object o : world.getEntitiesWithinAABB(EntityLivingBase.class, area)){
			EntityLivingBase other = (EntityLivingBase)o;
			if (other == caster || other.isDead || other.getHealth() <= 0 || SpellImmunity.protects(other) || !mayHurt(caster, other)) continue;
			double[] seen = SlashRules.project(forward, right, up, tan, other.posX - eye[0], other.posY + other.height / 2 - eye[1], other.posZ - eye[2],
					Math.max(other.width, other.height) / 2.0D);
			int strokes = 0;
			for (int s = 0; s < counts.length; s++)
				if (counts[s] >= 2 && SlashRules.crosses(us[s], vs[s], counts[s], aspect, seen, near, far)) strokes++;
			for (int i = 0; i < strokes; i++){
				float damage = SlashRules.damage(session.golden, session.bonus, other.getMaxHealth(), other instanceof EntityPlayer);
				other.hurtResistantTime = 0;
				other.attackEntityFrom(new DamageSourceSlash(caster, session.golden), damage);
				if (other.isDead || other.getHealth() <= 0) break;
			}
			if (strokes > 0) hurt++;
		}

		// blocks: along rays through the strokes, nearest first, up to the limit
		int cutBlocks = AMCore.config.slashBlocks() ? cutBlocks(caster, session, us, vs, counts, aspect, tan, forward, right, up, eye, near, far) : 0;

		// everyone near sees it
		AMDataWriter writer;
		int strokesSent = 0;
		for (int s = 0; s < counts.length; s++) if (counts[s] >= 2) strokesSent++;
		writer = new AMDataWriter().add(caster.getEntityId()).add(session.golden ? 1 : 0).add((float)eye[0]).add((float)eye[1]).add((float)eye[2])
				.add((float)near).add((float)far).add(strokesSent);
		for (int s = 0; s < counts.length; s++){
			if (counts[s] < 2) continue;
			int points = Math.min(counts[s], 32);
			writer.add(points);
			for (int i = 0; i < points; i++){
				int k = points == counts[s] ? i : (int)Math.round(i * (counts[s] - 1) / (double)(points - 1));
				double[] ray = SlashRules.ray(forward, right, up, tan, aspect, us[s][k], vs[s][k]);
				writer.add((float)ray[0]).add((float)ray[1]).add((float)ray[2]);
			}
		}
		AMNetHandler.INSTANCE.sendPacketToAllClientsNear(world.provider.dimensionId, eye[0], eye[1], eye[2], 96.0D, AMPacketIDs.SLASH_FX, writer.generate());
		world.playSoundAtEntity(caster, "arsmagica2:tk.impact", session.golden ? 1.3F : 0.9F, session.golden ? 1.9F : 1.6F);
		world.playSoundAtEntity(caster, session.golden ? "random.explode" : "mob.zombie.woodbreak", session.golden ? 0.6F : 0.8F, session.golden ? 1.8F : 1.4F);
	}

	private static boolean mayHurt(EntityPlayerMP caster, EntityLivingBase other){
		if (other instanceof EntityPlayer){
			EntityPlayer player = (EntityPlayer)other;
			if (player.capabilities.disableDamage) return false;
			MinecraftServer server = MinecraftServer.getServer();
			if (server == null || !server.isPVPEnabled() || !caster.canAttackPlayer(player)) return false;
		}
		return true;
	}

	private static int cutBlocks(EntityPlayerMP caster, Session session, double[][] us, double[][] vs, int[] counts, double aspect, double tan,
			double[] forward, double[] right, double[] up, double[] eye, double near, double far){
		World world = caster.worldObj;
		final Map<Long, double[]> found = new java.util.LinkedHashMap<Long, double[]>();
		for (int s = 0; s < counts.length; s++){
			if (counts[s] < 2) continue;
			int samples = Math.max(4, Math.min(160, (int)(SlashRules.length(us[s], vs[s], counts[s], aspect) / 0.03D)));
			for (int k = 0; k <= samples; k++){
				double at = k * (counts[s] - 1) / (double)samples;
				int i = Math.min(counts[s] - 2, (int)Math.floor(at));
				double f = at - i;
				double u = us[s][i] + (us[s][i + 1] - us[s][i]) * f, v = vs[s][i] + (vs[s][i + 1] - vs[s][i]) * f;
				double[] ray = SlashRules.ray(forward, right, up, tan, aspect, u, v);
				int solid = 0;
				for (double t = near; t <= far && solid < session.depth; t += 0.45D){
					int x = MathHelper.floor_double(eye[0] + ray[0] * t), y = MathHelper.floor_double(eye[1] + ray[1] * t), z = MathHelper.floor_double(eye[2] + ray[2] * t);
					if (y < 1 || y > 255 || !world.blockExists(x, y, z)) continue;
					Block block = world.getBlock(x, y, z);
					if (block.isAir(world, x, y, z) || block.getMaterial().isLiquid()) continue;
					long key = ((long)x & 0x3FFFFFFL) << 38 | ((long)z & 0x3FFFFFFL) << 12 | (long)y;
					if (!found.containsKey(key)){
						double dx = x + 0.5D - eye[0], dy = y + 0.5D - eye[1], dz = z + 0.5D - eye[2];
						found.put(key, new double[]{x, y, z, dx * dx + dy * dy + dz * dz});
					}
					solid++;
				}
			}
		}
		List<double[]> blocks = new ArrayList<double[]>(found.values());
		java.util.Collections.sort(blocks, new java.util.Comparator<double[]>(){
			public int compare(double[] a, double[] b){
				return Double.compare(a[3], b[3]);
			}
		});
		int taken = 0;
		double hardest = SlashRules.hardness(session.golden);
		for (double[] at : blocks){
			if (taken >= session.blocks) break;
			int x = (int)at[0], y = (int)at[1], z = (int)at[2];
			if (!mayCut(caster, world, x, y, z, hardest)) continue;
			world.func_147480_a(x, y, z, true);
			taken++;
		}
		return taken;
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

	static void forget(EntityPlayer player){
		SESSIONS.remove(player.getUniqueID());
		READY.remove(player.getUniqueID());
	}

	/** A player left or died. */
	public static void clear(EntityPlayer player){
		forget(player);
	}
}

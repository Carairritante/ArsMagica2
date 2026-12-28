package am2.spell.telekinesis;

import am2.AMCore;
import am2.api.spell.component.interfaces.ISpellComponent;
import am2.api.spell.component.interfaces.ISpellModifier;
import am2.api.spell.component.interfaces.ISpellShape;
import am2.api.spell.enums.SpellModifiers;
import am2.entities.EntityHeldBlock;
import am2.entities.EntityHeldProjectile;
import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import am2.playerextensions.ExtendedProperties;
import am2.spell.SpellUtils;
import am2.spell.components.ArcaneHandComponent;
import am2.spell.modifiers.Colour;
import am2.spell.portal.PortalCargo;
import am2.spell.shapes.Channel;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.AttackEntityEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Arcane Hand: Channel + Telekinesis grabs what the caster aims at (a creature, a player, a block, a
 * projectile, or a handful of items and experience), holds it in the air following the aim, and throws it. An
 * empty hand also catches projectiles coming at the caster. While nothing can be grabbed the spell keeps
 * pulling items as before. Server side; the clients draw it from the TK_HAND packet. The rules for players are
 * in {@link HeldPlayers}, those for blocks in {@link BlockGrab}, for projectiles in {@link Projectiles}.
 */
public final class ArcaneHand {
	/** TK_ACTION: the caster throws or turns the wheel; a held player struggles. */
	public static final byte THROW = 0, WHEEL = 1, STRUGGLE = 2, DISMEMBER = 3, SLAM = 4;
	public static final int DEFAULT_COLOR = 0xCC4CB3;

	private static final class Hold {
		boolean colossus;
		/** The Colossus Hand: how the hold ended, what it is doing, since when, and the ground it strikes. */
		byte gesture, phase;
		long phaseSince;
		double[] ground;
		/** Blows given while holding a boss, which wear the hand, and when each creature was last hit by what is swung. */
		int blows;
		boolean boss;
		double span;
		final Map<Integer, Long> clubbed = new HashMap<Integer, Long>();
		EntityPlayerMP caster;
		World world;
		final List<Entity> targets = new ArrayList<Entity>();
		double distance, range;
		int color, velocityModifiers;
		/** Extra impact damage from Damage modifiers. */
		float damageBonus;
		long refreshed, started;
		/** Touch: the world time it is thrown at, or 0 when it lasts as long as the channel does. */
		long until;
		/** How far from the caster a target may be before the hold lets it go. */
		double reach;
		/** Why the hold ended, for the log. */
		String ended = "";
		/** AoE and Chain: several creatures of one cast in the same hold; AoE lets them go together, Chain throws them. */
		boolean group, drop;
		/** The Colossus Hand with Dismembering: a throw crushes instead; the number of Dismembering parts. */
		boolean crush;
		int crushParts;
		int limit;
		/** Velocity given on the last tick, what it leaves with when let go. */
		double[] swing = new double[3];
		/** Where the hand last wanted the thing aimed at. */
		double[] lastGoal;
		/** A held player's escape, and for how long their game has not followed. */
		int struggles, straySoft, strayHard;
		long struggled;
	}

	private static final Map<UUID, Hold> HOLDS = new HashMap<UUID, Hold>();
	/** World time before which a caster does not grab again, and the last warning. */
	private static final Map<UUID, Long> WAIT = new HashMap<UUID, Long>(), WARNED = new HashMap<UUID, Long>();
	/** Each caster's current press of the spell. */
	private static final Map<UUID, Press> PRESSES = new HashMap<UUID, Press>();

	private static final class Press {
		long started, heard;
		/** The button was let go since: the next call is a new press. */
		boolean over;
		EntityPlayerMP caster;
		ItemStack spell;
	}

	private ArcaneHand(){}

	/** The Arcane Hand part is in the first stage, with any shape. */
	public static boolean isHandPart(ItemStack stack){
		if (stack == null || !stack.hasTagCompound()) return false;
		for (ISpellComponent component : SpellUtils.instance.getComponentsForStage(stack, 0))
			if (component instanceof ArcaneHandComponent) return true;
		return false;
	}

	/** One line in the log about what the hand decided, so a test that does nothing can be explained. */
	public static void trace(String format, Object... data){
		am2.LogHelper.info("[ArcaneHand] " + format, data);
	}

	/** Channel + the Arcane Hand part on the same stage. */
	public static boolean isHandSpell(ItemStack stack){
		if (stack == null || !stack.hasTagCompound()) return false;
		ISpellShape shape = SpellUtils.instance.getShapeForStage(stack, 0);
		if (!(shape instanceof Channel)) return false;
		for (ISpellComponent component : SpellUtils.instance.getComponentsForStage(stack, 0))
			if (component instanceof ArcaneHandComponent) return true;
		return false;
	}

	/**
	 * One channel tick of the spell.
	 *
	 * @return true when the hand is busy (holding, or just threw), so the item pull must not run
	 */
	public static boolean channel(ItemStack stack, EntityPlayerMP caster){
		if (!AMCore.config.telekinesisHand()) return false;
		UUID id = caster.getUniqueID();
		long now = caster.worldObj.getTotalWorldTime();
		Press press = PRESSES.get(id);
		// a lagging game goes silent without letting go: a new press is one that started counting again
		if (press == null || press.over || HandRules.silent(now - press.heard, true)){
			PRESSES.put(id, press = new Press());
			press.started = now;
			// pressing again starts over: no waiting after the last throw
			if (!HOLDS.containsKey(id)) WAIT.remove(id);
		}
		press.heard = now;
		press.caster = caster;
		press.spell = stack;
		Hold hold = HOLDS.get(id);
		if (hold != null){
			hold.refreshed = now;
			return true;
		}
		Long wait = WAIT.get(id);
		if (wait != null && now < wait && wait - now <= HandRules.AFTER_THROW) return true;
		// pressed as something comes in: that is caught first, whatever lies under the aim
		if (catchComing(caster, stack)) return true;
		double range = reach(stack);
		Entity aimed = aim(caster, range);
		if (aimed != null && !mayGrab(caster, aimed)){
			warn(caster, now, aimed instanceof EntityPlayer ? "am2.telekinesis.playerProtected" : "am2.telekinesis.cantGrab");
			return false;
		}
		if (aimed == null && now - press.started < HandRules.PRESS_TICKS) aimed = aimBlock(caster, range, now);
		if (aimed == null) return false;
		if (Projectiles.catchable(aimed, caster)) return catchOne(caster, stack, aimed, -1);
		start(caster, stack, aimed, -1);
		return true;
	}

	private static double reach(ItemStack stack){
		int modifiers = SpellUtils.instance.countModifiers(SpellModifiers.RANGE, stack, 0);
		return grand ? ColossusRules.range(modifiers) : HandRules.range(modifiers);
	}

	/**
	 * The hand closes on something.
	 *
	 * @param near how far from the eyes to hold it, or -1 to hold it where it is
	 */
	private static Hold start(EntityPlayerMP caster, ItemStack stack, Entity aimed, double near){
		UUID id = caster.getUniqueID();
		long now = caster.worldObj.getTotalWorldTime();
		double range = reach(stack);
		Hold hold = new Hold();
		hold.colossus = grand;
		hold.caster = caster;
		hold.world = caster.worldObj;
		hold.range = range;
		hold.reach = Math.max(range * 1.5D + 4.0D, aimed.getDistanceToEntity(caster) + 6.0D);
		hold.color = color(stack);
		hold.velocityModifiers = SpellUtils.instance.countModifiers(SpellModifiers.VELOCITY_ADDED, stack, 0);
		hold.damageBonus = SpellUtils.instance.countModifiers(SpellModifiers.DAMAGE, stack, 0) == 0 ? 0
				: (float)SpellUtils.instance.getModifiedDouble_Add(0, stack, caster, aimed, caster.worldObj, 0, SpellModifiers.DAMAGE);
		hold.refreshed = hold.started = hold.phaseSince = now;
		hold.crushParts = grand ? SpellUtils.instance.countModifiers(SpellModifiers.DISMEMBERING_LEVEL, stack, 0) : 0;
		hold.crush = hold.crushParts > 0;
		hold.targets.add(aimed);
		if (isCargo(aimed)) gather(caster, aimed, hold.targets);
		else area(caster, stack, hold.targets, aimed, now);
		double[] centre = centre(aimed);
		double dx = centre[0] - caster.posX, dy = centre[1] - (caster.posY + caster.getEyeHeight()), dz = centre[2] - caster.posZ;
		double away = near > 0 ? near : Math.sqrt(dx * dx + dy * dy + dz * dz);
		hold.span = isCargo(aimed) ? 0.3D : aimed instanceof EntityHeldBlock && hold.targets.size() > 1 ? 1.5D : ColossusRules.span(Bodies.width(aimed), Bodies.height(aimed));
		hold.boss = grand && ColossusBlows.boss(aimed);
		hold.distance = grand && !isCargo(aimed) && !(aimed instanceof EntityHeldProjectile) ? ColossusRules.wheel(away, 0, hold.span, range) : HandRules.wheel(away, 0, range);
		if (aimed instanceof EntityHeldProjectile) ((EntityHeldProjectile)aimed).point(look(caster));
		HOLDS.put(id, hold);
		show(hold, true);
		caster.worldObj.playSoundAtEntity(caster, "arsmagica2:tk.grab", 0.8F, (float)(1.15D - 0.06D * Math.min(6.0D, volume(aimed))));
		double[] grabbed = centre(aimed);
		Impacts.fx(caster.worldObj, Impacts.GRAB, grabbed[0], grabbed[1], grabbed[2], 1.0D, aimed.getEntityId(), hold.color, null, 0);
		return hold;
	}

	/**
	 * Empty hands that are held out catch what is coming at their casters. Runs before the world moves, so a
	 * projectile is stopped before the tick in which it would hit.
	 */
	static void parry(){
		if (PRESSES.isEmpty()) return;
		for (Press press : new ArrayList<Press>(PRESSES.values())){
			EntityPlayerMP caster = press.caster;
			if (caster == null || caster.isDead || caster.getHealth() <= 0) continue;
			if (!caster.isUsingItem()) press.over = true;
			if (HOLDS.containsKey(caster.getUniqueID())) continue;
			if (press.over || HandRules.silent(caster.worldObj.getTotalWorldTime() - press.heard, true) || !AMCore.config.telekinesisHand()) continue;
			catchComing(caster, press.spell);
		}
	}

	/** The caster's game let go of the use button. */
	static void released(EntityPlayer caster){
		Press press = PRESSES.get(caster.getUniqueID());
		if (press != null) press.over = true;
	}

	/** Catches the projectile coming at the caster, if one is and there is mana for it. */
	private static boolean catchComing(EntityPlayerMP caster, ItemStack stack){
		if (!AMCore.config.telekinesisProjectiles()) return false;
		Entity coming = incoming(caster);
		return coming != null && catchOne(caster, stack, coming, HandRules.CATCH_HOLD);
	}

	/** Takes one projectile into the hand if there is mana for it. */
	private static boolean catchOne(EntityPlayerMP caster, ItemStack stack, Entity projectile, double near){
		ExtendedProperties props = ExtendedProperties.For(caster);
		boolean free = caster.capabilities.isCreativeMode;
		float cost = Projectiles.cost(projectile, caster);
		if (!free && props.getCurrentMana() < cost) return false;
		EntityHeldProjectile caught = Projectiles.take(projectile);
		if (caught == null) return false;
		if (!free) props.deductMana(cost);
		start(caster, stack, caught, near);
		return true;
	}

	/** The nearest projectile about to enter the catching cone, with nothing solid between it and the caster. */
	private static Entity incoming(EntityPlayerMP caster){
		double[] eye = {caster.posX, caster.posY + caster.getEyeHeight(), caster.posZ}, look = look(caster);
		double r = HandRules.CATCH_RANGE + 10.0D;
		Entity best = null;
		double nearest = Double.MAX_VALUE;
		for (Object o : caster.worldObj.getEntitiesWithinAABBExcludingEntity(caster, AxisAlignedBB.getBoundingBox(eye[0] - r, eye[1] - r,
				eye[2] - r, eye[0] + r, eye[1] + r, eye[2] + r))){
			Entity entity = (Entity)o;
			if (!Projectiles.catchable(entity, caster)) continue;
			double[] at = centre(entity), motion = {entity.motionX, entity.motionY, entity.motionZ};
			if (!HandRules.incoming(eye, look, at, motion)) continue;
			double distance = (at[0] - eye[0]) * (at[0] - eye[0]) + (at[1] - eye[1]) * (at[1] - eye[1]) + (at[2] - eye[2]) * (at[2] - eye[2]);
			if (distance >= nearest) continue;
			if (caster.worldObj.rayTraceBlocks(Vec3.createVectorHelper(eye[0], eye[1], eye[2]), Vec3.createVectorHelper(at[0], at[1], at[2])) != null) continue;
			nearest = distance;
			best = entity;
		}
		return best;
	}

	private static void warn(EntityPlayerMP caster, long now, String key){
		Long warned = WARNED.get(caster.getUniqueID());
		if (warned != null && now - warned < 40 && now >= warned) return;
		WARNED.put(caster.getUniqueID(), now);
		caster.addChatMessage(new ChatComponentTranslation(key));
	}

	/**
	 * Nothing alive or loose is aimed at, but a block is: items lying right by it are taken, else the block
	 * itself is lifted out of the world.
	 */
	private static Entity aimBlock(EntityPlayerMP caster, double range, long now){
		World world = caster.worldObj;
		double[] look = look(caster);
		Vec3 eye = Vec3.createVectorHelper(caster.posX, caster.posY + caster.getEyeHeight(), caster.posZ);
		Vec3 far = Vec3.createVectorHelper(eye.xCoord + look[0] * range, eye.yCoord + look[1] * range, eye.zCoord + look[2] * range);
		// grass, flowers and other things without a body are looked through
		MovingObjectPosition hit = world.func_147447_a(eye, far, false, true, false);
		if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) return null;
		double r = HandRules.ITEM_PREFERENCE;
		Entity loose = null;
		double nearest = r * r;
		for (Object o : world.getEntitiesWithinAABBExcludingEntity(caster, AxisAlignedBB.getBoundingBox(hit.hitVec.xCoord - r,
				hit.hitVec.yCoord - r, hit.hitVec.zCoord - r, hit.hitVec.xCoord + r, hit.hitVec.yCoord + r, hit.hitVec.zCoord + r))){
			Entity entity = (Entity)o;
			if (entity.isDead || !isCargo(entity) || isHeld(entity)) continue;
			double distance = entity.getDistanceSq(hit.hitVec.xCoord, hit.hitVec.yCoord, hit.hitVec.zCoord);
			if (distance < nearest){
				nearest = distance;
				loose = entity;
			}
		}
		if (loose != null) return loose;
		if (!AMCore.config.telekinesisBlocks()) return null;
		return liftBlock(caster, hit.blockX, hit.blockY, hit.blockZ, hit.sideHit, now);
	}

	/** The block torn out of the world as a held block, or null (and a warning) when it may not be. */
	private static Entity liftBlock(EntityPlayerMP caster, int x, int y, int z, int side, long now){
		return liftBlock(caster, x, y, z, side, now, false);
	}

	private static Entity liftBlock(EntityPlayerMP caster, int x, int y, int z, int side, long now, boolean quiet){
		if (!AMCore.config.telekinesisBlocks()) return null;
		World world = caster.worldObj;
		if (!BlockGrab.mayLift(caster, x, y, z, side)){
			if (!quiet) warn(caster, now, "am2.telekinesis.cantGrabBlock");
			return null;
		}
		Block block = world.getBlock(x, y, z);
		int meta = world.getBlockMetadata(x, y, z);
		EntityHeldBlock lifted = new EntityHeldBlock(world, x, y, z, block, meta, block.getBlockHardness(world, x, y, z), caster);
		if (!world.setBlockToAir(x, y, z)) return null;
		if (!world.spawnEntityInWorld(lifted)){
			world.setBlock(x, y, z, block, meta, 3);
			return null;
		}
		return lifted;
	}

	/** Throw or wheel asked by the caster's own game, or a struggle by a held player's. */
	public static void action(EntityPlayerMP caster, byte action, int notches){
		if (action == STRUGGLE){
			struggle(caster);
			return;
		}
		Hold hold = HOLDS.get(caster.getUniqueID());
		if (hold == null) return;
		if (action == WHEEL){
			hold.distance = strong(hold) ? ColossusRules.wheel(hold.distance, notches, hold.span, hold.range) : HandRules.wheel(hold.distance, notches, hold.range);
			show(hold, true);
		}else if (strong(hold)){
			if (caster.worldObj.getTotalWorldTime() - hold.started >= 4) order(hold, action);
		}else if (action == THROW){
			// a throw needs the thing to have been held for a moment, so one click cannot grab and throw
			if (caster.worldObj.getTotalWorldTime() - hold.started < 2) return;
			throwAll(caster, hold);
			WAIT.put(caster.getUniqueID(), caster.worldObj.getTotalWorldTime() + HandRules.AFTER_THROW);
			end(caster.getUniqueID(), hold);
		}else if (action == DISMEMBER){
			// only the Colossus Hand with Dismembering tears what it holds apart
			if (!hold.crush || caster.worldObj.getTotalWorldTime() - hold.started < 2) return;
			dismemberAll(caster, hold);
			WAIT.put(caster.getUniqueID(), caster.worldObj.getTotalWorldTime() + HandRules.AFTER_THROW);
			end(caster.getUniqueID(), hold);
		}
	}

	/** Whether this is the Colossus Hand with something it can swing, not a handful of items or a caught shot. */
	private static boolean strong(Hold hold){
		if (!hold.colossus) return false;
		for (Entity target : hold.targets)
			if (target instanceof EntityLivingBase || target instanceof EntityHeldBlock) return true;
		return false;
	}

	/** The caster's order to the Colossus Hand; the one it is carrying out is finished first. */
	private static void order(Hold hold, byte action){
		if (hold.phase != ColossusRules.HOLD || hold.world.getTotalWorldTime() - hold.phaseSince < ColossusRules.REST_TICKS) return;
		EntityPlayerMP caster = hold.caster;
		if (action == THROW){
			phase(hold, ColossusRules.WIND);
			caster.worldObj.playSoundAtEntity(caster, "arsmagica2:guardian.earth.whoosh", 0.7F, 0.8F);
		}else if (action == SLAM){
			double[] eye = {caster.posX, caster.posY + caster.getEyeHeight(), caster.posZ};
			double[] ground = ColossusBlows.ground(caster, eye, look(caster), centre(hold.targets.get(0)), hold.span, hold.range);
			if (ground == null || !charge(caster, ColossusRules.SLAM_COST)) return;
			hold.ground = ground;
			phase(hold, ColossusRules.SLAM);
			caster.worldObj.playSoundAtEntity(caster, "arsmagica2:guardian.earth.whoosh", 0.9F, 0.65F);
		}else if (action == DISMEMBER){
			// tearing apart is paid for by the health of each; a plain crush has one price
			if (!hold.crush && !charge(caster, ColossusRules.CRUSH_COST)) return;
			phase(hold, ColossusRules.CRUSH);
			caster.worldObj.playSoundAtEntity(caster, "arsmagica2:guardian.earth.gather", 0.8F, 1.3F);
		}
	}

	private static void phase(Hold hold, byte phase){
		hold.phase = phase;
		hold.phaseSince = hold.world.getTotalWorldTime();
		show(hold, true);
	}

	/**
	 * One tick of what the Colossus Hand is carrying out.
	 *
	 * @return true when the hold is over
	 */
	private static boolean carryOut(Hold hold){
		if (hold.phase == ColossusRules.HOLD) return false;
		long at = hold.world.getTotalWorldTime() - hold.phaseSince;
		if (hold.phase == ColossusRules.WIND){
			if (at < ColossusRules.WIND_TICKS) return false;
			throwAll(hold.caster, hold);
			return true;
		}
		if (hold.phase == ColossusRules.SLAM){
			if (at == ColossusRules.RAISE_TICKS + ColossusRules.FALL_TICKS) strike(hold);
			if (at >= ColossusRules.SLAM_TICKS) phase(hold, ColossusRules.HOLD);
			return false;
		}
		if (at == ColossusRules.CRUSH_TICKS - 2) crush(hold);
		if (hold.targets.isEmpty()) return true;
		if (at >= ColossusRules.CRUSH_TICKS){
			hold.gesture = ColossusRules.RELEASED;
			phase(hold, ColossusRules.HOLD);
		}
		return false;
	}

	/** What is held meets the ground: it is hurt, and so is everyone near; the hand leaves its print. */
	private static void strike(Hold hold){
		double[] g = hold.ground;
		EntityPlayerMP caster = hold.caster;
		Impacts.fx(hold.world, Impacts.SLAM, g[0], g[1], g[2], hold.span, hold.targets.get(0).getEntityId(), hold.color, hold.world.getBlock((int)Math.floor(g[0]), (int)Math.floor(g[1] - 0.01D), (int)Math.floor(g[2])),
				hold.world.getBlockMetadata((int)Math.floor(g[0]), (int)Math.floor(g[1] - 0.01D), (int)Math.floor(g[2])));
		hold.world.playSoundEffect(g[0], g[1], g[2], "arsmagica2:guardian.earth.impact", 2.0F, (float)(1.0D - 0.05D * Math.min(5.0D, hold.span)));
		for (Entity target : new ArrayList<Entity>(hold.targets))
			if (target instanceof EntityLivingBase)
				ColossusBlows.hurt(caster, target, ColossusRules.slamDamage(((EntityLivingBase)target).getMaxHealth(), ColossusBlows.boss(target)) + hold.damageBonus);
		ColossusBlows.area(caster, hold.world, g[0], g[1], g[2], hold.span, hold.damageBonus, hold.targets);
		double yaw = Math.atan2(-(g[0] - caster.posX), g[2] - caster.posZ);
		Entity first = hold.targets.get(0);
		ColossusBlows.print(caster, hold.world, g, yaw, first instanceof EntityHeldBlock ? 2.0D : ColossusRules.size(Bodies.width(first), Bodies.height(first)));
		hold.blows++;
	}

	/** The fingers close: with Dismembering what can be is torn apart, the rest is only crushed and stays held. */
	private static void crush(Hold hold){
		EntityPlayerMP caster = hold.caster;
		for (Entity target : new ArrayList<Entity>(hold.targets)){
			if (target.isDead) continue;
			double[] at = centre(target);
			if (target instanceof EntityHeldBlock){
				Impacts.fx(hold.world, Impacts.CRUSH, at[0], at[1], at[2], 0.8D, target.getEntityId(), hold.color, ((EntityHeldBlock)target).block(), ((EntityHeldBlock)target).meta());
				((EntityHeldBlock)target).shatter();
				hold.targets.remove(target);
				continue;
			}
			if (!(target instanceof EntityLivingBase)) continue;
			EntityLivingBase living = (EntityLivingBase)target;
			Impacts.fx(hold.world, Impacts.CRUSH, at[0], at[1], at[2], ColossusRules.span(Bodies.width(living), Bodies.height(living)), living.getEntityId(), hold.color, null, 0);
			if (hold.crush && dismember(caster, hold, living)){
				if (living.isDead || living.getHealth() <= 0) hold.targets.remove(target);
				continue;
			}
			ColossusBlows.hurt(caster, living, ColossusRules.crushDamage(living.getMaxHealth(), ColossusBlows.boss(living)) + hold.damageBonus);
			if (living.isDead || living.getHealth() <= 0) hold.targets.remove(target);
		}
		hold.world.playSoundAtEntity(caster, "arsmagica2:guardian.earth.crack", 1.0F, 0.8F);
		hold.gesture = ColossusRules.CRUSHED;
		hold.blows++;
	}

	/** What is swung fast enough hits whoever it goes through. */
	private static void club(Hold hold, Entity body){
		double speed = Math.sqrt(body.motionX * body.motionX + body.motionY * body.motionY + body.motionZ * body.motionZ);
		if (speed < ColossusRules.CLUB_SPEED || hold.world.getTotalWorldTime() - hold.started < 8) return;
		long now = hold.world.getTotalWorldTime();
		for (Object o : hold.world.getEntitiesWithinAABBExcludingEntity(body, Bodies.box(body).addCoord(body.motionX, body.motionY, body.motionZ).expand(0.3D, 0.3D, 0.3D))){
			Entity other = (Entity)o;
			if (hold.targets.contains(other) || ColossusBlows.spared(hold.caster, other)) continue;
			Long last = hold.clubbed.get(other.getEntityId());
			if (last != null && now - last < ColossusRules.CLUB_GAP) continue;
			hold.clubbed.put(other.getEntityId(), now);
			if (!ColossusBlows.hurt(hold.caster, other, ColossusRules.throwDamage(speed, ((EntityLivingBase)other).getMaxHealth(), ColossusBlows.boss(other)) * 0.7F + hold.damageBonus * 0.5F)) continue;
			other.addVelocity(body.motionX * 1.2D, 0.35D, body.motionZ * 1.2D);
			other.velocityChanged = true;
			Impacts.impact(hold.world, other.posX, (other.boundingBox.minY + other.boundingBox.maxY) / 2, other.posZ, speed, volume(body), -1, hold.color);
		}
	}

	/** Throws everything the hand holds, along the caster's look. */
	private static void throwAll(EntityPlayerMP caster, Hold hold){
		hold.gesture = 1;
		double[] look = look(caster);
		for (Entity target : hold.targets){
			if (target.isDead) continue;
			boolean great = strong(hold);
			double[] v = great ? ColossusRules.throwVelocity(look, volume(target), hold.velocityModifiers) : HandRules.throwVelocity(look, hold.swing, volume(target), hold.velocityModifiers);
			if (target instanceof EntityPlayerMP){
				HandRules.cap(v, HandRules.PLAYER_THROW_MAX);
				// told first: their game must stop following before the velocity arrives
				HeldPlayers.thrown((EntityPlayerMP)target, caster, v, hold.damageBonus, hold.color);
			}
			if (target instanceof EntityHeldProjectile){
				// it flies and hits as the projectile it is
				((EntityHeldProjectile)target).throwAt(caster, look, hold.velocityModifiers, hold.color);
				continue;
			}
			if (target instanceof EntityHeldBlock) ((EntityHeldBlock)target).thrown(v);
			else push(target, v);
			// items and experience only fly: there is nothing to hit with
			if (!isCargo(target)) Impacts.launch(target, caster, v, hold.damageBonus, hold.color, great);
		}
	}

	/** Tears apart what the hand holds; what cannot be torn apart is let go where it is. */
	private static void dismemberAll(EntityPlayerMP caster, Hold hold){
		List<Entity> rest = new ArrayList<Entity>();
		for (Entity target : new ArrayList<Entity>(hold.targets)){
			if (target.isDead) continue;
			if (!dismember(caster, hold, target)) rest.add(target);
		}
		hold.targets.clear();
		hold.targets.addAll(rest);
		hold.swing[0] = hold.swing[1] = hold.swing[2] = 0;
		if (!rest.isEmpty()) letGo(hold);
	}

	/**
	 * The Colossus Hand's dismembering. Weak creatures are killed on the spot, in pieces everyone nearby sees, and
	 * lose their head; the strong are badly hurt. A player (only if the server allows it) is killed the same way, and
	 * the chat tells how.
	 *
	 * @return false when it did not: not alive, not allowed, no mana
	 */
	private static boolean dismember(EntityPlayerMP caster, Hold hold, Entity target){
		if (!(target instanceof EntityLivingBase)) return false;
		boolean player = target instanceof EntityPlayer;
		if (player && (!AMCore.config.telekinesisCrushPlayers() || ((EntityPlayer)target).capabilities.disableDamage)) return false;
		EntityLivingBase living = (EntityLivingBase)target;
		double max = living.getMaxHealth();
		if (!charge(caster, HandRules.crushCost(max))) return false;
		hold.gesture = 2;
		int level = ExtendedProperties.For(caster).getMagicLevel();
		boolean kills = player || HandRules.crushKills(max, level, hold.crushParts);
		living.hurtResistantTime = 0;
		if (kills){
			double[] at = centre(living);
			living.attackEntityFrom(new am2.damage.DamageSourceArcaneHand(caster, true), (float)(max * 10.0D + 100.0D));
			if (living.getHealth() <= 0 || living.isDead){
				Impacts.fx(living.worldObj, Impacts.DISMEMBER, at[0], at[1], at[2], volume(living), living.getEntityId(), hold.color, null, 0);
				am2.spell.SpellHelper.instance.dismember(living, living.worldObj);
				living.worldObj.playSoundAtEntity(living, "mob.zombie.woodbreak", 1.0F, 0.7F);
			}
		}else{
			living.attackEntityFrom(new am2.damage.DamageSourceArcaneHand(caster), HandRules.crushDamage(max, level));
		}
		Impacts.impact(living.worldObj, living.posX, living.boundingBox.minY, living.posZ, 2.5D, volume(living), living.getEntityId(), hold.color);
		living.worldObj.playSoundAtEntity(living, "arsmagica2:tk.impact", 1.0F, 0.6F);
		return true;
	}

	/** The Colossus Hand is the one reaching now: no size limit, a bigger handful. */
	private static boolean grand;

	public static void inGrand(boolean on){
		grand = on;
	}

	/** One server tick: holds move, or are let go. */
	static void tick(){
		for (Iterator<Map.Entry<UUID, Hold>> it = HOLDS.entrySet().iterator(); it.hasNext(); ){
			Map.Entry<UUID, Hold> entry = it.next();
			Hold hold = entry.getValue();
			// Touch: held for a set time, then thrown
			if (hold.until > 0 && hold.world.getTotalWorldTime() >= hold.until && keep(hold)){
				if (strong(hold) && !(hold.drop && !hold.crush)){
					if (hold.phase == ColossusRules.HOLD) phase(hold, ColossusRules.WIND);
					move(hold);
					if (carryOut(hold)) finish(it, hold);
					continue;
				}
				if (hold.drop && !hold.crush) letGo(hold);
				else throwAll(hold.caster, hold);
				WAIT.put(hold.caster.getUniqueID(), hold.world.getTotalWorldTime() + HandRules.AFTER_THROW);
				it.remove();
				show(hold, false);
				continue;
			}
			if (!keep(hold)){
				trace("hold of %s ended after %d ticks: %s", hold.caster.getCommandSenderName(), hold.world.getTotalWorldTime() - hold.started, hold.ended);
				letGo(hold);
				it.remove();
				show(hold, false);
				continue;
			}
			move(hold);
			if (carryOut(hold)) finish(it, hold);
		}
	}

	private static void finish(Iterator<Map.Entry<UUID, Hold>> it, Hold hold){
		WAIT.put(hold.caster.getUniqueID(), hold.world.getTotalWorldTime() + HandRules.AFTER_THROW);
		it.remove();
		show(hold, false);
	}

	/** A held player presses jump: enough presses open the hand. */
	private static void struggle(EntityPlayerMP held){
		for (Iterator<Hold> it = HOLDS.values().iterator(); it.hasNext(); ){
			Hold hold = it.next();
			if (!hold.targets.contains(held)) continue;
			long now = hold.world.getTotalWorldTime();
			if (hold.struggles > 0 && now - hold.struggled < HandRules.STRUGGLE_GAP && now >= hold.struggled) return;
			hold.struggled = now;
			if (++hold.struggles < HandRules.STRUGGLES){
				tellHeld(hold, held);
				return;
			}
			hold.targets.remove(held);
			HeldPlayers.release(held);
			if (hold.targets.isEmpty()){
				it.remove();
				// the channel goes on: it waits before grabbing again
				WAIT.put(hold.caster.getUniqueID(), now + HandRules.AFTER_THROW);
				show(hold, false);
			}
			held.worldObj.playSoundAtEntity(held, "arsmagica2:tk.break", 0.9F, 1.0F);
			return;
		}
	}

	private static boolean keep(Hold hold){
		EntityPlayerMP caster = hold.caster;
		if (caster.isDead || caster.getHealth() <= 0 || caster.worldObj != hold.world){
			hold.ended = "caster gone";
			return false;
		}
		if (hold.boss && ColossusRules.strain(hold.world.getTotalWorldTime() - hold.started, hold.blows) >= 1 && hold.phase == ColossusRules.HOLD){
			for (Entity target : hold.targets) if (ColossusBlows.boss(target)) ColossusBlows.rest(target);
			hold.gesture = ColossusRules.BROKEN;
			hold.ended = "the boss broke free";
			hold.world.playSoundAtEntity(caster, "arsmagica2:tk.break", 1.0F, 0.6F);
			WAIT.put(caster.getUniqueID(), hold.world.getTotalWorldTime() + HandRules.AFTER_THROW);
			return false;
		}
		// an order once given is carried out, even if the button is let go meanwhile
		if (hold.until == 0 && hold.phase == ColossusRules.HOLD && HandRules.silent(hold.world.getTotalWorldTime() - hold.refreshed, caster.isUsingItem())){
			hold.ended = "channel stopped";
			return false;
		}
		for (Iterator<Entity> it = hold.targets.iterator(); it.hasNext(); ){
			Entity target = it.next();
			// unloaded with its chunk: the saved block looks after itself
			if (target instanceof EntityHeldBlock && !((EntityHeldBlock)target).inWorld()
					|| target instanceof EntityHeldProjectile && !((EntityHeldProjectile)target).inWorld()){
				it.remove();
				continue;
			}
			boolean gone = target.isDead || target.worldObj != hold.world || target.ridingEntity != null
					|| target.getDistanceToEntity(caster) > hold.reach
					// a caught spell does not stay for good
					|| target instanceof EntityHeldProjectile && ((EntityHeldProjectile)target).shot().magic()
					&& hold.world.getTotalWorldTime() - hold.started >= HandRules.SPELL_HOLD_TICKS;
			if (target instanceof EntityPlayerMP){
				EntityPlayerMP held = (EntityPlayerMP)target;
				if (gone || !HeldPlayers.stillHoldable(held)
						|| hold.strayHard > HandRules.STRAY_HARD_TICKS){
					HeldPlayers.release(held);
					if (held.worldObj == hold.world) push(held, capped(hold.swing, HandRules.PLAYER_THROW_MAX));
					WAIT.put(caster.getUniqueID(), hold.world.getTotalWorldTime() + HandRules.AFTER_THROW);
					it.remove();
				}
			}else if (gone){
				if (target instanceof EntityHeldProjectile) ((EntityHeldProjectile)target).fizzle();
				if (target instanceof EntityHeldBlock && !target.isDead && target.worldObj == hold.world)
					((EntityHeldBlock)target).release(hold.swing);
				it.remove();
			}
		}
		if (hold.targets.isEmpty()){
			hold.ended = "nothing left to hold (too far, dead or gone)";
			return false;
		}
		float cost = 0;
		for (Entity target : hold.targets)
			cost += (hold.colossus ? ColossusRules.holdCost(volume(target), isCargo(target), ColossusBlows.boss(target)) : HandRules.weightCost(volume(target), isCargo(target))) * (target instanceof EntityPlayer ? HandRules.PLAYER_COST : 1.0F);
		if (cost > 0 && !caster.capabilities.isCreativeMode){
			ExtendedProperties props = ExtendedProperties.For(caster);
			if (props.getCurrentMana() < cost){
				hold.ended = "out of mana";
				return false;
			}
			props.deductMana(cost);
		}
		return true;
	}

	private static void move(Hold hold){
		double[] eye = {hold.caster.posX, hold.caster.posY + hold.caster.getEyeHeight(), hold.caster.posZ};
		boolean great = strong(hold);
		double[] goal = great ? ColossusRules.goal(eye, look(hold.caster), hold.distance, hold.span, hold.phase, hold.world.getTotalWorldTime() - hold.phaseSince + 1, hold.ground)
				: HandRules.goal(eye, look(hold.caster), hold.distance);
		double wide = 0;
		if (great) for (Entity target : hold.targets) wide = Math.max(wide, Bodies.width(target));
		int index = 0;
		for (Entity target : hold.targets){
			double[] spread = !great ? HandRules.spread(index) : target instanceof EntityHeldBlock ? ColossusRules.boulder(index) : ColossusRules.spread(index, wide);
			index++;
			double[] wanted = {goal[0] + spread[0], goal[1] + spread[1], goal[2] + spread[2]};
			if (index == 1) hold.lastGoal = wanted;
			if (target instanceof EntityHeldProjectile) ((EntityHeldProjectile)target).point(look(hold.caster));
			if (target instanceof EntityPlayerMP){
				movePlayer(hold, (EntityPlayerMP)target, wanted);
				continue;
			}
			double[] motion = {target.motionX, target.motionY, target.motionZ};
			double[] v = great ? ColossusRules.pull(centre(target), wanted, motion, volume(target), hold.phase) : HandRules.pull(centre(target), wanted, motion, volume(target));
			if (index == 1) hold.swing = v;
			// items fall before they move; this tick's fall is made up for
			push(target, new double[]{v[0], v[1] + (target instanceof EntityItem || target instanceof EntityXPOrb ? 0.04D : 0), v[2]});
			target.fallDistance = 0;
			if (great && hold.phase == ColossusRules.HOLD) club(hold, target);
			if (target instanceof EntityLiving){
				EntityLiving living = (EntityLiving)target;
				living.getNavigator().clearPathEntity();
				living.moveForward = living.moveStrafing = 0;
			}
		}
		if (hold.world.getTotalWorldTime() % 20 == 0) show(hold, true);
	}

	/**
	 * A held player moves in their own game; here they are told where, and pushed only when far behind. The
	 * swing for a throw or a let go comes from how they trail the goal.
	 */
	private static void movePlayer(Hold hold, EntityPlayerMP held, double[] wanted){
		HeldPlayers.support(held);
		double[] centre = centre(held);
		double dx = wanted[0] - centre[0], dy = wanted[1] - centre[1], dz = wanted[2] - centre[2];
		double stray = Math.sqrt(dx * dx + dy * dy + dz * dz);
		hold.swing = HandRules.pull(centre, wanted, hold.swing, volume(held));
		hold.straySoft = stray > HandRules.STRAY_SOFT ? hold.straySoft + 1 : 0;
		hold.strayHard = stray > HandRules.STRAY_HARD ? hold.strayHard + 1 : 0;
		if (hold.straySoft > HandRules.STRAY_SOFT_TICKS && hold.straySoft % 4 == 0) push(held, capped(hold.swing, 1.0D));
		if ((hold.world.getTotalWorldTime() - hold.started) % 2 == 0) tellHeld(hold, held);
	}

	private static void tellHeld(Hold hold, EntityPlayerMP held){
		HeldPlayers.tell(held, hold.caster, hold.lastGoal != null ? hold.lastGoal : centre(held), hold.struggles,
				0, hold.color);
	}

	private static double[] capped(double[] v, double max){
		double[] copy = {v[0], v[1], v[2]};
		HandRules.cap(copy, max);
		return copy;
	}

	static void push(Entity target, double[] v){
		target.motionX = v[0];
		target.motionY = v[1];
		target.motionZ = v[2];
		target.velocityChanged = true;
		target.isAirBorne = true;
		if (target instanceof EntityItem) ((EntityItem)target).delayBeforeCanPickup = Math.max(((EntityItem)target).delayBeforeCanPickup, 10);
		if (target instanceof EntityXPOrb) ((EntityXPOrb)target).field_70532_c = Math.max(((EntityXPOrb)target).field_70532_c, 10);
	}

	/** Let go: things keep the swing they had, so a quick turn of the aim tosses them. */
	private static void letGo(Hold hold){
		double[] swing = {hold.swing[0], hold.swing[1], hold.swing[2]};
		HandRules.cap(swing, HandRules.LET_GO_MAX);
		if (!hold.targets.isEmpty() && !hold.caster.isDead)
			hold.world.playSoundAtEntity(hold.caster, "arsmagica2:tk.release", 0.6F, 1.0F);
		for (Entity target : hold.targets){
			if (target instanceof EntityPlayerMP){
				// told first: their game must stop following before the velocity arrives
				HeldPlayers.release((EntityPlayerMP)target);
				if (!target.isDead && target.worldObj == hold.world) push(target, capped(swing, HandRules.PLAYER_THROW_MAX));
				continue;
			}
			if (target.isDead || target.worldObj != hold.world) continue;
			if (target instanceof EntityHeldProjectile){
				((EntityHeldProjectile)target).fizzle();
				continue;
			}
			if (target instanceof EntityHeldBlock) ((EntityHeldBlock)target).release(swing);
			else push(target, new double[]{swing[0], swing[1], swing[2]});
			// flung by a quick turn of the aim, a creature hits like a throw; a block only flies free
			if (!isCargo(target) && !(target instanceof EntityHeldBlock) && Math.sqrt(swing[0] * swing[0] + swing[1] * swing[1] + swing[2] * swing[2]) >= HandRules.BLOCK_FLUNG_SPEED)
				Impacts.launch(target, hold.caster, swing, hold.damageBonus, hold.color);
		}
	}

	private static void end(UUID caster, Hold hold){
		HOLDS.remove(caster);
		show(hold, false);
	}

	/** A player left: nothing stays held by them, and nobody holds them. */
	static void forget(EntityPlayer caster){
		for (Hold other : HOLDS.values()) other.targets.remove(caster);
		HeldPlayers.forget(caster);
		Hold hold = HOLDS.remove(caster.getUniqueID());
		if (hold != null){
			// their blocks go back where they were
			for (Iterator<Entity> it = hold.targets.iterator(); it.hasNext(); ){
				Entity target = it.next();
				if (!(target instanceof EntityHeldBlock)) continue;
				((EntityHeldBlock)target).goHome();
				it.remove();
			}
			letGo(hold);
			show(hold, false);
		}
		WAIT.remove(caster.getUniqueID());
		WARNED.remove(caster.getUniqueID());
		PRESSES.remove(caster.getUniqueID());
	}

	static void forget(World world){
		for (Iterator<Hold> it = HOLDS.values().iterator(); it.hasNext(); )
			if (it.next().world == world) it.remove();
		ColossusBlows.forget(world);
	}

	/** What a caster currently holds (tests). */
	public static List<Entity> held(EntityPlayer caster){
		Hold hold = HOLDS.get(caster.getUniqueID());
		return hold == null ? new ArrayList<Entity>() : new ArrayList<Entity>(hold.targets);
	}

	// ------------------------------------------------------------------ the other shapes

	/** Whether the Arcane Hand part does anything with this shape. */
	public static boolean supports(ISpellShape shape){
		if (effect != 0) return true;
		return shape instanceof Channel || shape instanceof am2.spell.shapes.Touch || shape instanceof am2.spell.shapes.Projectile
				|| shape instanceof am2.spell.shapes.Beam || shape instanceof am2.spell.shapes.Chain
				|| shape instanceof am2.spell.shapes.Self && contingency == 2;
	}

	/** The part met a shape it cannot work with yet. */
	public static void unsupported(EntityPlayerMP caster, ISpellShape shape){
		warn(caster, caster.worldObj.getTotalWorldTime(), shape instanceof am2.spell.shapes.AoE ? "am2.arcanehand.noAoE" : "am2.arcanehand.shapeNotYet");
	}

	/** Already holding, or just threw and still waiting: another grab does not start. */
	private static boolean busy(EntityPlayerMP caster, long now){
		if (HOLDS.containsKey(caster.getUniqueID())) return true;
		Long wait = WAIT.get(caster.getUniqueID());
		return wait != null && now < wait && wait - now <= HandRules.AFTER_THROW;
	}

	/** Touch: what is touched is held for a moment, following the aim, and thrown where the caster looks. */
	public static boolean touch(ItemStack stack, EntityPlayerMP caster, Entity target){
		if (!AMCore.config.telekinesisHand() || target == null || target == caster) return false;
		if (!(target instanceof EntityLivingBase || isCargo(target))) return false;
		long now = caster.worldObj.getTotalWorldTime();
		if (busy(caster, now)) return true;
		if (!mayGrab(caster, target)){
			warn(caster, now, target instanceof EntityPlayer ? "am2.telekinesis.playerProtected" : "am2.telekinesis.cantGrab");
			return false;
		}
		held(stack, caster, target, now);
		return true;
	}

	/** Touch on a block: it is torn out and held the same way. */
	public static boolean touchBlock(ItemStack stack, EntityPlayerMP caster, int x, int y, int z, int side){
		if (!AMCore.config.telekinesisHand()) return false;
		long now = caster.worldObj.getTotalWorldTime();
		if (busy(caster, now)) return true;
		Entity lifted = liftBlock(caster, x, y, z, side, now);
		if (lifted == null) return false;
		held(stack, caster, lifted, now);
		return true;
	}

	private static void held(ItemStack stack, EntityPlayerMP caster, Entity target, long now){
		int ticks = SpellUtils.instance.getModifiedInt_Mul(HandRules.TOUCH_TICKS, stack, caster, target, caster.worldObj, SpellModifiers.DURATION);
		Hold hold = start(caster, stack, target, HandRules.TOUCH_DISTANCE);
		hold.until = now + Math.max(HandRules.TOUCH_TICKS / 2, Math.min(HandRules.TIMED_MAX, ticks));
	}

	/**
	 * AoE (lifts what is in the area and lets all go together) and Chain (grabs the chain and throws it). The
	 * shape calls once for each creature, all in the same tick: the first starts the hold, the rest join it.
	 */
	public static boolean group(ItemStack stack, EntityPlayerMP caster, Entity target, boolean chain){
		if (!AMCore.config.telekinesisHand() || target == null || target == caster) return false;
		if (!(target instanceof EntityLivingBase || isCargo(target))){
			trace("group: %s is neither alive nor an item", target.getClass().getSimpleName());
			return false;
		}
		long now = caster.worldObj.getTotalWorldTime();
		Hold hold = HOLDS.get(caster.getUniqueID());
		if (hold != null){
			// busy with something else; or a call of another tick, or one that may not be taken
			if (!hold.group) return true;
			if (hold.started != now || isHeld(target) || !mayGrab(caster, target)){
				trace("group: %s not joined (started %d, now %d)", target.getClass().getSimpleName(), hold.started, now);
				return false;
			}
			return join(hold, target);
		}
		if (busy(caster, now)) return true;
		if (!mayGrab(caster, target)){
			trace("group: may not grab %s", target.getClass().getSimpleName());
			warn(caster, now, target instanceof EntityPlayer ? "am2.telekinesis.playerProtected" : "am2.telekinesis.cantGrab");
			return false;
		}
		trace("group: %s starts a hold with %s, %.1f blocks away", caster.getCommandSenderName(), target.getClass().getSimpleName(), (double)target.getDistanceToEntity(caster));
		startGroup(stack, caster, target, chain, now);
		return true;
	}

	private static Hold startGroup(ItemStack stack, EntityPlayerMP caster, Entity first, boolean chain, long now){
		Hold hold = start(caster, stack, first, HandRules.AOE_DISTANCE);
		hold.group = true;
		hold.drop = !chain;
		hold.limit = grand ? HandRules.COLOSSUS_MAX : chain ? HandRules.CLUSTER_MAX : HandRules.AOE_MAX;
		int ticks = SpellUtils.instance.getModifiedInt_Mul(HandRules.AOE_TICKS, stack, caster, first, caster.worldObj, SpellModifiers.DURATION);
		hold.until = now + Math.max(HandRules.AOE_TICKS / 2, Math.min(HandRules.TIMED_MAX, ticks));
		return hold;
	}

	/** Creatures and blocks share the limit; items and experience have their own. */
	private static boolean full(Hold hold, boolean cargo){
		int living = 0;
		for (Entity held : hold.targets) if (!isCargo(held)) living++;
		return cargo ? hold.targets.size() >= HandRules.CLUSTER_MAX : living >= hold.limit;
	}

	private static boolean join(Hold hold, Entity target){
		if (full(hold, isCargo(target))){
			if (target instanceof EntityHeldBlock) ((EntityHeldBlock)target).goHome();
			return false;
		}
		hold.targets.add(target);
		show(hold, true);
		return true;
	}

	/** What an effect left on the ground is doing now, so the hand knows how it was reached: 0 nothing, else one of these. */
	public static final int ZONE = 1, WALL = 2, WAVE = 3, RUNE = 4;
	private static int effect;

	public static void inEffect(int kind){
		effect = kind;
	}

	/** Where the zone is, for what it holds: set with the kind. */
	private static double effectX, effectY, effectZ;

	public static void inEffect(int kind, double x, double y, double z){
		effect = kind;
		effectX = x;
		effectY = y;
		effectZ = z;
	}

	public static int effectKind(){
		return effect;
	}

	/**
	 * Zone and Rune hold a creature in the air where it is; Wave and Wall shove it away. The effect keeps coming
	 * back for the same creature, so one pull is renewed rather than started again.
	 */
	public static boolean field(ItemStack stack, EntityPlayerMP caster, Entity target, int kind){
		if (!AMCore.config.telekinesisHand() || target == null || target == caster) return false;
		if (!(target instanceof EntityLivingBase || isCargo(target))) return false;
		long now = caster.worldObj.getTotalWorldTime();
		if (Hooks.cooling(target, now)) return false;
		if (!mayGrab(caster, target)){
			warn(caster, now, target instanceof EntityPlayer ? "am2.telekinesis.playerProtected" : "am2.telekinesis.cantGrab");
			return false;
		}
		int ticks = kind == RUNE ? HandRules.RUNE_TICKS : kind == WAVE ? HandRules.WAVE_TICKS : kind == WALL ? HandRules.WALL_TICKS : HandRules.FIELD_TICKS;
		boolean hold = kind == ZONE || kind == RUNE;
		double weight = volume(target);
		if (kind == ZONE){
			// a prison: everything in the zone gathers at one point, in a ring of hands
			int mods = SpellUtils.instance.countModifiers(SpellModifiers.VELOCITY_ADDED, stack, 0);
			boolean taken = Hooks.prison(caster, target, now, ticks, HandRules.hookSpeed(HandRules.HOOK_SPEED, weight, mods), effectX, effectY, effectZ, color(stack), grand ? HandRules.COLOSSUS_MAX : HandRules.AOE_MAX);
			if (taken && !charge(caster, HandRules.hookCost(weight, isCargo(target), ticks, target instanceof EntityPlayer))){
				Hooks.drop(target);
				return false;
			}
			return taken;
		}
		if (!charge(caster, HandRules.hookCost(weight, isCargo(target), ticks, target instanceof EntityPlayer))) return false;
		int mods = SpellUtils.instance.countModifiers(SpellModifiers.VELOCITY_ADDED, stack, 0);
		double speed = hold ? 0.0D : HandRules.shoveSpeed(kind == WAVE ? HandRules.WAVE_SPEED : HandRules.WALL_SPEED, mods);
		return Hooks.pull(caster, target, now, ticks, speed, hold ? Hooks.FLOAT : Hooks.SHOVE);
	}

	/** The contingency being run now, or -1: 2 is the fall (see ExtendedProperties.procContingency). */
	private static int contingency = -1;

	public static void inContingency(int num){
		contingency = num;
	}

	/** The Fall contingency with the hand: a net of hands slows the fall and spares the landing. */
	public static boolean cushion(ItemStack stack, EntityPlayerMP caster){
		if (contingency != 2 || !AMCore.config.telekinesisHand()) return false;
		double push = HandRules.cushionPush(caster.fallDistance);
		caster.fallDistance = 0;
		HeldPlayers.cushion(caster);
		AMNetHandler.INSTANCE.sendVelocityAddPacket(caster.worldObj, caster, 0, push, 0);
		caster.worldObj.playSoundAtEntity(caster, "arsmagica2:tk.grab", 0.8F, 1.3F);
		Impacts.fx(caster.worldObj, Impacts.GRAB, caster.posX, caster.boundingBox.minY, caster.posZ, 1.0D, caster.getEntityId(), color(stack), null, 0);
		return true;
	}

	/** Projectile (a hook that pulls what it hits all the way) and Beam (a tractor that pulls while it stays on it). */
	public static boolean hook(ItemStack stack, EntityPlayerMP caster, Entity target, boolean beam){
		if (!AMCore.config.telekinesisHand() || target == null || target == caster) return false;
		if (!(target instanceof EntityLivingBase || isCargo(target))) return false;
		long now = caster.worldObj.getTotalWorldTime();
		if (Hooks.cooling(target, now)) return false;
		if (!mayGrab(caster, target)){
			warn(caster, now, target instanceof EntityPlayer ? "am2.telekinesis.playerProtected" : "am2.telekinesis.cantGrab");
			return false;
		}
		double weight = volume(target);
		int ticks = beam ? HandRules.BEAM_HOLD : HandRules.HOOK_TICKS;
		float cost = HandRules.hookCost(weight, isCargo(target), beam ? 10 : HandRules.HOOK_CHARGE_TICKS, target instanceof EntityPlayer);
		if (!charge(caster, cost)) return false;
		int mods = SpellUtils.instance.countModifiers(SpellModifiers.VELOCITY_ADDED, stack, 0);
		boolean pulled = Hooks.pull(caster, target, now, ticks, HandRules.hookSpeed(beam ? HandRules.BEAM_SPEED : HandRules.HOOK_SPEED, weight, mods));
		if (pulled && spread(stack) > 0){
			// the Radius modifier: the creatures round it come too
			for (Entity other : nearbyLiving(caster, target, spread(stack), capacity() - 1)){
				if (Hooks.cooling(other, now)) continue;
				double w = volume(other);
				if (!charge(caster, HandRules.hookCost(w, false, beam ? 10 : HandRules.HOOK_CHARGE_TICKS, other instanceof EntityPlayer))) break;
				Hooks.pull(caster, other, now, ticks, HandRules.hookSpeed(beam ? HandRules.BEAM_SPEED : HandRules.HOOK_SPEED, w, mods));
			}
		}
		return pulled;
	}

	/** A hook that hits a block tears it out and brings it. */
	public static boolean hookBlock(ItemStack stack, EntityPlayerMP caster, int x, int y, int z, int side){
		if (!AMCore.config.telekinesisHand()) return false;
		long now = caster.worldObj.getTotalWorldTime();
		Entity lifted = liftBlock(caster, x, y, z, side, now);
		if (lifted == null) return false;
		int mods = SpellUtils.instance.countModifiers(SpellModifiers.VELOCITY_ADDED, stack, 0);
		boolean pulled = Hooks.pull(caster, lifted, now, HandRules.HOOK_TICKS, HandRules.hookSpeed(HandRules.HOOK_SPEED, volume(lifted), mods));
		if (pulled && spread(stack) > 0){
			// the Radius modifier: the blocks round it come too
			List<Entity> more = new ArrayList<Entity>();
			area(caster, stack, more, lifted, now);
			for (Entity block : more)
				Hooks.pull(caster, block, now, HandRules.HOOK_TICKS, HandRules.hookSpeed(HandRules.HOOK_SPEED, volume(block), mods));
		}
		return pulled;
	}

	// ------------------------------------------------------------------ the Radius modifier

	/** How many Radius modifiers the spell has: how far the hand reaches for more than the aimed thing. */
	private static int spread(ItemStack stack){
		return SpellUtils.instance.countModifiers(SpellModifiers.RADIUS, stack, 0);
	}

	/** How many creatures and blocks one cast may take: the Colossus Hand takes many more. */
	private static int capacity(){
		return grand ? HandRules.COLOSSUS_MAX : HandRules.AOE_MAX;
	}

	/**
	 * The Radius modifier: round the aimed creature, the creatures nearest to it; round a torn-out block, the blocks
	 * nearest to where it was. Up to the capacity, counting what the hold already has.
	 */
	private static void area(EntityPlayerMP caster, ItemStack stack, List<Entity> into, Entity aimed, long now){
		int spread = spread(stack);
		// the Colossus Hand tears out a boulder; crouching, a single block
		if (grand && aimed instanceof EntityHeldBlock && !caster.isSneaking()) spread++;
		if (spread <= 0) return;
		int room = capacity();
		for (Entity held : into) if (!isCargo(held)) room--;
		if (room <= 0) return;
		if (aimed instanceof EntityHeldBlock){
			int[] home = ((EntityHeldBlock)aimed).home();
			for (int[] at : nearbyBlocks(home[0], home[1], home[2], HandRules.blockHalf(spread), room)){
				if (caster.worldObj.isAirBlock(at[0], at[1], at[2])) continue;
				Entity block = liftBlock(caster, at[0], at[1], at[2], 1, now, true);
				if (block != null) into.add(block);
			}
		}else if (aimed instanceof EntityLivingBase){
			for (Entity other : nearbyLiving(caster, aimed, spread, room))
				if (!into.contains(other)) into.add(other);
		}
	}

	private static List<Entity> nearbyLiving(EntityPlayerMP caster, final Entity first, int spread, int room){
		List<Entity> out = new ArrayList<Entity>();
		if (room <= 0) return out;
		double r = HandRules.spreadRadius(spread);
		final double[] c = centre(first);
		for (Object o : caster.worldObj.getEntitiesWithinAABBExcludingEntity(first, first.boundingBox.expand(r, r, r))){
			Entity other = (Entity)o;
			if (other == caster || other.isDead || !(other instanceof EntityLivingBase) || isHeld(other)) continue;
			double[] at = centre(other);
			double dx = at[0] - c[0], dy = at[1] - c[1], dz = at[2] - c[2];
			if (dx * dx + dy * dy + dz * dz > r * r || !mayGrab(caster, other)) continue;
			out.add(other);
		}
		java.util.Collections.sort(out, new java.util.Comparator<Entity>(){
			public int compare(Entity a, Entity b){
				return Double.compare(a.getDistanceSqToEntity(first), b.getDistanceSqToEntity(first));
			}
		});
		return out.size() > room ? new ArrayList<Entity>(out.subList(0, room)) : out;
	}

	private static List<int[]> nearbyBlocks(int x, int y, int z, int half, int room){
		List<int[]> out = new ArrayList<int[]>();
		if (half <= 0 || room <= 0) return out;
		for (int dx = -half; dx <= half; dx++)
			for (int dy = -half; dy <= half; dy++)
				for (int dz = -half; dz <= half; dz++)
					if (dx != 0 || dy != 0 || dz != 0) out.add(new int[]{x + dx, y + dy, z + dz, dx * dx + dy * dy + dz * dz});
		java.util.Collections.sort(out, new java.util.Comparator<int[]>(){
			public int compare(int[] a, int[] b){
				return a[3] != b[3] ? a[3] - b[3] : a[1] - b[1];
			}
		});
		return out.size() > room ? new ArrayList<int[]>(out.subList(0, room)) : out;
	}

	private static boolean charge(EntityPlayerMP caster, float cost){
		if (cost <= 0 || caster.capabilities.isCreativeMode) return true;
		ExtendedProperties props = ExtendedProperties.For(caster);
		if (props.getCurrentMana() < cost) return false;
		props.deductMana(cost);
		return true;
	}

	// ------------------------------------------------------------------ targets

	static boolean isCargo(Entity entity){
		return entity instanceof EntityItem || entity instanceof EntityXPOrb;
	}

	/** The nearest grabbable-looking thing on the line of sight, not behind blocks. */
	static Entity aim(EntityPlayerMP caster, double range){
		World world = caster.worldObj;
		double[] look = look(caster);
		double ex = caster.posX, ey = caster.posY + caster.getEyeHeight(), ez = caster.posZ;
		Vec3 eye = Vec3.createVectorHelper(ex, ey, ez);
		Vec3 far = Vec3.createVectorHelper(ex + look[0] * range, ey + look[1] * range, ez + look[2] * range);
		// the ray trace changes the vectors it is given
		MovingObjectPosition block = world.rayTraceBlocks(Vec3.createVectorHelper(ex, ey, ez),
				Vec3.createVectorHelper(far.xCoord, far.yCoord, far.zCoord));
		double reach = block == null ? range : Math.min(range, block.hitVec.distanceTo(eye) + 0.3D);
		Entity best = null;
		double nearest = reach;
		AxisAlignedBB area = AxisAlignedBB.getBoundingBox(Math.min(ex, far.xCoord), Math.min(ey, far.yCoord), Math.min(ez, far.zCoord),
				Math.max(ex, far.xCoord), Math.max(ey, far.yCoord), Math.max(ez, far.zCoord)).expand(2, 2, 2);
		for (Object o : world.getEntitiesWithinAABBExcludingEntity(caster, area)){
			Entity entity = (Entity)o;
			boolean projectile = Projectiles.catchable(entity, caster);
			if (entity.isDead || !(entity instanceof EntityLivingBase || isCargo(entity) || projectile)) continue;
			double margin = projectile ? 0.6D : isCargo(entity) ? 0.4D : 0.15D + entity.getCollisionBorderSize();
			AxisAlignedBB box = Bodies.box(entity).expand(margin, margin, margin);
			MovingObjectPosition hit = box.calculateIntercept(eye, far);
			double distance = box.isVecInside(eye) ? 0 : hit == null ? -1 : hit.hitVec.distanceTo(eye);
			if (distance >= 0 && distance < nearest){
				nearest = distance;
				best = entity;
			}
		}
		return best;
	}

	/** Whether the hand may take this now. */
	public static boolean mayGrab(EntityPlayerMP caster, Entity target){
		if (target == null || target.isDead) return false;
		if (isCargo(target) || Projectiles.catchable(target, caster)) return true;
		if (target instanceof EntityPlayer) return !isHeld(target) && HeldPlayers.mayGrab(caster, (EntityPlayer)target);
		// the same creatures a portal carries: no Custom NPCs, bosses, vehicles or training dummies
		boolean boss = grand && ColossusBlows.boss(target);
		if (boss ? !ColossusBlows.mayGrabBoss(target) : PortalCargo.kind(target) != PortalCargo.Kind.MOB) return false;
		if (target.ridingEntity != null || target.riddenByEntity != null) return false;
		if (!grand && volume(target) > AMCore.config.telekinesisMaxSize()) return false;
		String owner = owner(target);
		if (owner != null && owner.length() > 0 && !owner.equals(caster.getUniqueID().toString())) return false;
		if (isHeld(target)) return false;
		// protection mods answer to attacks: whoever may not be hit may not be grabbed
		return !MinecraftForge.EVENT_BUS.post(new AttackEntityEvent(caster, target));
	}

	/** Whether any hand holds it. */
	public static boolean isHeld(Entity target){
		for (Hold hold : HOLDS.values())
			if (hold.targets.contains(target)) return true;
		return false;
	}

	private static String owner(Entity target){
		if (target instanceof IEntityOwnable) return ((IEntityOwnable)target).func_152113_b();
		if (target instanceof EntityHorse && ((EntityHorse)target).isTame()) return ((EntityHorse)target).func_152119_ch();
		return null;
	}

	/** The other items and experience lying by the one aimed at. */
	private static void gather(EntityPlayerMP caster, Entity first, List<Entity> into){
		double r = HandRules.CLUSTER_RADIUS;
		for (Object o : caster.worldObj.getEntitiesWithinAABBExcludingEntity(first, first.boundingBox.expand(r, r, r))){
			if (into.size() >= HandRules.CLUSTER_MAX) return;
			Entity entity = (Entity)o;
			if (!entity.isDead && isCargo(entity) && !isHeld(entity)) into.add(entity);
		}
	}

	static double volume(Entity entity){
		if (entity instanceof EntityHeldBlock) return ((EntityHeldBlock)entity).weight();
		if (entity instanceof EntityHeldProjectile) return ((EntityHeldProjectile)entity).shot() == HandRules.Shot.TNT ? 0.9D : 0.1D;
		return HandRules.volume(Bodies.width(entity), Bodies.height(entity));
	}

	static double[] centre(Entity entity){
		AxisAlignedBB b = Bodies.box(entity);
		return new double[]{(b.minX + b.maxX) / 2, (b.minY + b.maxY) / 2, (b.minZ + b.maxZ) / 2};
	}

	private static double[] look(EntityLivingBase caster){
		double yaw = Math.toRadians(caster.rotationYawHead), pitch = Math.toRadians(caster.rotationPitch);
		double flat = Math.cos(pitch);
		return new double[]{-Math.sin(yaw) * flat, -Math.sin(pitch), Math.cos(yaw) * flat};
	}

	// ------------------------------------------------------------------ what the clients draw

	/** TK_HAND: caster, holding or not, distance, colour and the ids held; to the caster and those who see them. */
	private static void show(Hold hold, boolean holding){
		EntityPlayerMP caster = hold.caster;
		AMDataWriter writer = new AMDataWriter();
		writer.add(caster.getEntityId());
		writer.add(holding);
		writer.add((float)hold.distance);
		writer.add(hold.color);
		int count = holding ? Math.min(HandRules.COLOSSUS_MAX, hold.targets.size()) : 0;
		writer.add(count);
		for (int i = 0; i < count; i++) writer.add(hold.targets.get(i).getEntityId());
		if (hold.colossus){
			writer.add(hold.gesture);
			writer.add(hold.phase);
			writer.add((int)(hold.world.getTotalWorldTime() - hold.phaseSince));
			double[] ground = hold.ground == null ? new double[3] : hold.ground;
			for (double part : ground) writer.add((float)part);
			writer.add((float)(hold.boss ? ColossusRules.strain(hold.world.getTotalWorldTime() - hold.started, hold.blows) : 0));
		}
		byte[] data = writer.generate();
		if (caster.playerNetServerHandler != null) AMNetHandler.INSTANCE.sendPacketToClientPlayer(caster, AMPacketIDs.TK_HAND, data);
		if (!(hold.world instanceof WorldServer)) return;
		for (EntityPlayer viewer : ((WorldServer)hold.world).getEntityTracker().getTrackingPlayers(caster))
			if (viewer instanceof EntityPlayerMP && viewer != caster && ((EntityPlayerMP)viewer).playerNetServerHandler != null)
				AMNetHandler.INSTANCE.sendPacketToClientPlayer((EntityPlayerMP)viewer, AMPacketIDs.TK_HAND, data);
	}

	/** The colour of the spell's hand. */
	public static int color(ItemStack stack){
		int color = DEFAULT_COLOR;
		if (SpellUtils.instance.modifierIsPresent(SpellModifiers.COLOR, stack, 0)){
			int ordinal = 0;
			for (ISpellModifier modifier : SpellUtils.instance.getModifiersForStage(stack, 0)){
				if (modifier instanceof Colour){
					byte[] meta = SpellUtils.instance.getModifierMetadataFromStack(stack, modifier, 0, ordinal++);
					color = (int)modifier.getModifier(SpellModifiers.COLOR, null, null, null, meta);
				}
			}
		}
		return color;
	}
}

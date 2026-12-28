package am2.spell.telekinesis;

import am2.damage.DamageSourceArcaneHand;
import am2.entities.EntityHeldBlock;
import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import am2.spell.SpellImmunity;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Things in flight after the Arcane Hand threw them (server side): whoever they run into is hurt, a thrown
 * creature is hurt where it hits ground or wall, and the clients are told what to show and play. A thrown
 * player's own impact is watched by {@link HeldPlayers}; a block breaks by itself.
 */
public final class Impacts {
	/** TK_FX kinds. */
	public static final byte THROW = 0, IMPACT = 1, GRAB = 2, CAGE = 3, DISMEMBER = 4, SLAM = 5, CRUSH = 6, LAND = 7;
	/** Longest a flight is watched, and how far its effects are told. */
	private static final int LONGEST = 80;
	private static final double SEEN = 64.0D;

	private static final class Flight {
		Entity body;
		World world;
		EntityPlayerMP thrower;
		float bonus;
		/** Thrown by the Colossus Hand: it ploughs through whoever it meets and lands like a meteor. */
		boolean great;
		int colour, age;
		double x, y, z, speed;
		final Set<Integer> hit = new HashSet<Integer>();
	}

	private static final List<Flight> FLIGHTS = new ArrayList<Flight>();

	private Impacts(){}

	/**
	 * Watches something just thrown.
	 *
	 * @param bonus extra damage from the spell's Damage modifiers
	 */
	static void launch(Entity body, EntityPlayerMP thrower, double[] velocity, float bonus, int colour){
		launch(body, thrower, velocity, bonus, colour, false);
	}

	static void launch(Entity body, EntityPlayerMP thrower, double[] velocity, float bonus, int colour, boolean great){
		forget(body);
		Flight flight = new Flight();
		flight.body = body;
		flight.world = body.worldObj;
		flight.thrower = thrower;
		flight.bonus = bonus;
		flight.colour = colour;
		flight.great = great;
		flight.x = body.posX;
		flight.y = body.posY;
		flight.z = body.posZ;
		flight.speed = Math.sqrt(velocity[0] * velocity[0] + velocity[1] * velocity[1] + velocity[2] * velocity[2]);
		FLIGHTS.add(flight);
		fx(flight.world, THROW, body.posX, body.posY, body.posZ, flight.speed, body.getEntityId(), colour, null, 0);
		thrower.worldObj.playSoundAtEntity(thrower, "arsmagica2:tk.throw", 0.9F, (float)(1.15D - 0.05D * Math.min(6.0D, size(body))));
	}

	/** Whether this thrower has this body in a flight of its own: what is thrown together does not hit each other. */
	private static boolean sameThrow(Flight flight, Entity other){
		for (Flight f : FLIGHTS)
			if (f != flight && f.body == other && f.thrower == flight.thrower) return true;
		return false;
	}

	/** Whether this creature is in a watched flight: its fall is judged here, not by the usual fall damage. */
	static boolean judges(Entity body){
		if (body instanceof EntityPlayer) return false;
		for (Flight flight : FLIGHTS)
			if (flight.body == body) return true;
		return false;
	}

	static void forget(Entity body){
		for (Iterator<Flight> it = FLIGHTS.iterator(); it.hasNext(); )
			if (it.next().body == body) it.remove();
	}

	static void clear(){
		FLIGHTS.clear();
		landedBy = null;
	}

	static void clear(World world){
		for (Iterator<Flight> it = FLIGHTS.iterator(); it.hasNext(); )
			if (it.next().world == world) it.remove();
	}

	/** One server tick, after everything moved. */
	static void tick(){
		for (Flight flight : new ArrayList<Flight>(FLIGHTS))
			if (step(flight)) FLIGHTS.remove(flight);
	}

	/** @return true when the flight is over */
	private static boolean step(Flight flight){
		Entity body = flight.body;
		if (++flight.age > LONGEST || body.worldObj != flight.world) return true;
		boolean block = body instanceof EntityHeldBlock, player = body instanceof EntityPlayer;
		// a block breaks or settles by itself: only what it runs into on the way matters here
		if (body.isDead && !block) return true;
		double dx = body.posX - flight.x, dy = body.posY - flight.y, dz = body.posZ - flight.z;
		double moved = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (!body.isDead && runInto(flight, dx, dy, dz)) return true;
		flight.x = body.posX;
		flight.y = body.posY;
		flight.z = body.posZ;
		if (block && flight.great && body.isDead){
			land(flight, flight.x, flight.y - 0.5D, flight.z);
			return true;
		}
		if (block) return body.isDead || ((EntityHeldBlock)body).state() != EntityHeldBlock.THROWN;
		if (player){
			flight.speed *= 0.95D;
			// the thrown player's flight ends when their fall does
			return !HeldPlayers.protectsFall((EntityPlayer)body) || flight.age > 4 && body.onGround;
		}
		if (body.isInWater() || body.handleLavaMovement() || flight.world.isMaterialInBB(body.boundingBox, Material.web)) return true;
		if (flight.age >= 2 && (body.isCollidedHorizontally || body.onGround)){
			if (flight.great && flight.speed >= HandRules.HIT_SPEED){
				if (body instanceof EntityLivingBase)
					ColossusBlows.hurt(flight.thrower, body, ColossusRules.throwDamage(flight.speed, ((EntityLivingBase)body).getMaxHealth(), ColossusBlows.boss(body)) + flight.bonus);
				land(flight, body.posX, body.boundingBox.minY, body.posZ);
				return true;
			}
			float damage = HandRules.withBonus(HandRules.bodyDamage(flight.speed), flight.bonus, flight.speed);
			if (damage > 0){
				body.attackEntityFrom(new DamageSourceArcaneHand(flight.thrower), damage);
				hitFx(flight, body.posX, body.boundingBox.minY, body.posZ, flight.speed);
			}
			return true;
		}
		flight.speed = Math.max(moved, Math.sqrt(body.motionX * body.motionX + body.motionY * body.motionY + body.motionZ * body.motionZ));
		return flight.age > 4 && flight.speed < 0.15D;
	}

	/** Hurts the first creature on the way travelled this tick. @return true when the flight ends there */
	private static boolean runInto(Flight flight, double dx, double dy, double dz){
		if (flight.speed < HandRules.HIT_SPEED) return false;
		Entity body = flight.body;
		AxisAlignedBB now = body.boundingBox;
		AxisAlignedBB path = now.func_111270_a(now.getOffsetBoundingBox(-dx, -dy, -dz)).expand(0.2D, 0.2D, 0.2D);
		for (Object o : flight.world.getEntitiesWithinAABBExcludingEntity(body, path)){
			Entity other = (Entity)o;
			if (!(other instanceof EntityLivingBase) || other.isDead || other == flight.thrower || flight.hit.contains(other.getEntityId())
					|| other == body.ridingEntity || other == body.riddenByEntity || !other.canBeCollidedWith() && !Bodies.parted(other) || SpellImmunity.protects(other)
					|| sameThrow(flight, other))
				continue;
			// the box around the whole way is generous at a slant: the way itself must come close
			if (!crosses(other, body, dx, dy, dz)) continue;
			flight.hit.add(other.getEntityId());
			if (flight.great){
				if (!ColossusBlows.spared(flight.thrower, other) && ColossusBlows.hurt(flight.thrower, other,
						ColossusRules.throwDamage(flight.speed, ((EntityLivingBase)other).getMaxHealth(), ColossusBlows.boss(other)) + flight.bonus)){
					other.addVelocity(dx * 0.6D, 0.4D, dz * 0.6D);
					other.velocityChanged = true;
					hitFx(flight, other.posX, (other.boundingBox.minY + other.boundingBox.maxY) / 2, other.posZ, flight.speed);
				}
				continue;
			}
			boolean block = body instanceof EntityHeldBlock;
			float base = block ? HandRules.blockDamage(flight.speed, ((EntityHeldBlock)body).weight())
					: HandRules.hitDamage(flight.speed, size(body));
			float damage = HandRules.withBonus(base, flight.bonus, flight.speed);
			if (damage <= 0) continue;
			// each thing thrown hits in full: a handful of blocks adds up instead of the last one waiting out the pain
			other.hurtResistantTime = 0;
			if (!other.attackEntityFrom(new DamageSourceArcaneHand(flight.thrower), damage)) continue;
			double length = Math.max(0.001D, Math.sqrt(dx * dx + dy * dy + dz * dz));
			other.addVelocity(dx / length * 0.45D, 0.2D, dz / length * 0.45D);
			other.velocityChanged = true;
			hitFx(flight, other.posX, (other.boundingBox.minY + other.boundingBox.maxY) / 2, other.posZ, flight.speed);
			if (block){
				((EntityHeldBlock)body).shatter();
			}else{
				// what was thrown feels it too, and stops short
				if (!(body instanceof EntityPlayer))
					body.attackEntityFrom(new DamageSourceArcaneHand(flight.thrower), damage * 0.5F);
				body.motionX *= 0.25D;
				body.motionY *= 0.25D;
				body.motionZ *= 0.25D;
				body.velocityChanged = true;
			}
			return true;
		}
		return false;
	}

	/** The end of a throw of the Colossus Hand. Many thrown together land as one: only the first is felt all round. */
	private static void land(Flight flight, double x, double y, double z){
		double span = ColossusRules.span(Bodies.width(flight.body), Bodies.height(flight.body));
		int bx = MathHelper.floor_double(x), by = MathHelper.floor_double(y - 0.2D), bz = MathHelper.floor_double(z);
		Block ground = flight.world.getBlock(bx, by, bz);
		fx(flight.world, LAND, x, y, z, span, flight.body.getEntityId(), flight.colour, ground.getMaterial().blocksMovement() ? ground : null, flight.world.getBlockMetadata(bx, by, bz));
		long now = flight.world.getTotalWorldTime();
		if (flight.thrower == landedBy && now - landedAt < 4) return;
		landedBy = flight.thrower;
		landedAt = now;
		flight.world.playSoundEffect(x, y, z, "arsmagica2:guardian.earth.impact", 1.8F, (float)(1.1D - 0.05D * Math.min(6.0D, span)));
		ColossusBlows.area(flight.thrower, flight.world, x, y, z, span, flight.bonus, java.util.Collections.<Entity>singletonList(flight.body));
	}

	private static EntityPlayerMP landedBy;
	private static long landedAt;

	private static boolean crosses(Entity other, Entity body, double dx, double dy, double dz){
		double grow = Math.max(Bodies.width(body), Bodies.height(body)) / 2.0D + 0.15D;
		AxisAlignedBB target = Bodies.box(other).expand(grow, grow, grow);
		double cx = (body.boundingBox.minX + body.boundingBox.maxX) / 2, cy = (body.boundingBox.minY + body.boundingBox.maxY) / 2,
				cz = (body.boundingBox.minZ + body.boundingBox.maxZ) / 2;
		int steps = 1 + (int)(Math.sqrt(dx * dx + dy * dy + dz * dz) / 0.25D);
		for (int i = 0; i <= steps; i++){
			double s = i / (double)steps;
			if (cx - dx * s > target.minX && cx - dx * s < target.maxX && cy - dy * s > target.minY && cy - dy * s < target.maxY
					&& cz - dz * s > target.minZ && cz - dz * s < target.maxZ) return true;
		}
		return false;
	}

	private static double size(Entity body){
		return body instanceof EntityHeldBlock ? ((EntityHeldBlock)body).weight() : HandRules.volume(Bodies.width(body), Bodies.height(body));
	}

	private static void hitFx(Flight flight, double x, double y, double z, double speed){
		impact(flight.world, x, y, z, speed, size(flight.body), flight.body.getEntityId(), flight.colour);
	}

	/** An impact at a point: the thud, and dust in the colour of the block there or right below. */
	public static void impact(World world, double x, double y, double z, double speed, double weight, int entity, int colour){
		int bx = MathHelper.floor_double(x), bz = MathHelper.floor_double(z), by = MathHelper.floor_double(y);
		Block ground = null;
		int meta = 0;
		// below first, then to the sides: a wall
		int[][] around = {{0, 0, 0}, {0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, -2, 0}};
		for (int[] step : around){
			Block block = world.getBlock(bx + step[0], by + step[1], bz + step[2]);
			if (!block.getMaterial().blocksMovement()) continue;
			ground = block;
			meta = world.getBlockMetadata(bx + step[0], by + step[1], bz + step[2]);
			break;
		}
		float volume = (float)Math.max(0.35D, Math.min(1.2D, speed * 0.7D));
		world.playSoundEffect(x, y, z, "arsmagica2:tk.impact", volume, (float)(1.2D - 0.08D * Math.min(6.0D, weight)));
		fx(world, IMPACT, x, y, z, Math.min(2.0D, speed) * Math.min(1.6D, 0.7D + weight * 0.2D), entity, colour, ground, meta);
	}

	/** TK_FX: kind, place, strength, entity, colour and the block for the dust. */
	static void fx(World world, byte kind, double x, double y, double z, double strength, int entity, int colour, Block block, int meta){
		AMDataWriter writer = new AMDataWriter();
		writer.add(kind);
		writer.add((float)x);
		writer.add((float)y);
		writer.add((float)z);
		writer.add((float)strength);
		writer.add(entity);
		writer.add(colour);
		writer.add(block == null ? 0 : Block.getIdFromBlock(block));
		writer.add(meta);
		AMNetHandler.INSTANCE.sendPacketToAllClientsNear(world.provider.dimensionId, x, y, z, SEEN, AMPacketIDs.TK_FX, writer.generate());
	}
}

package am2.armor.ender;

import am2.armor.ItemEnderBoots;
import am2.items.ItemsCommonProxy;
import am2.bosses.earth.EarthShow;
import am2.bosses.ender.EnderShow;
import am2.playerextensions.ExtendedProperties;
import am2.spell.slash.SlashCasting;
import com.google.common.collect.MapMaker;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.IBossDisplayData;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.EnderTeleportEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerFlyableFallEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

/**
 * What the Ender Guardian's boots do for who wears them: his Shadowstep, a fall that opens the ground, blows that go
 * through a body of void, and the way back out of the void. The server decides all of it; the client asks for a step
 * (EnderBootsClient) and moves its own player down when it dives.
 */
public final class EnderBoots {
	/** By the player itself and not by its id, which the player of the client and that of the server share. */
	private static final Map<EntityPlayer, State> STATES = new MapMaker().weakKeys().makeMap();

	private static final class State {
		volatile boolean asked;
		boolean stepped, flipped;
		int step, body, answer, through, rescue;
		int dimension;
		final LinkedList<int[]> safe = new LinkedList<int[]>();
	}

	/** Who has the powers. Whatever else should give them only has to be named here. */
	public static boolean worn(EntityPlayer player){
		ItemStack boots = player.inventory.armorInventory[0];
		return boots != null && (boots.getItem() instanceof ItemEnderBoots || boots.getItem() == ItemsCommonProxy.archmageBoots);
	}

	private static State state(EntityPlayer player){
		State s = STATES.get(player);
		if (s == null){
			s = new State();
			STATES.put(player, s);
		}
		return s;
	}

	/** From the network's own thread: only noted, and done in the player's next tick. */
	public static void ask(EntityPlayerMP player){
		state(player).asked = true;
	}

	// ---------------------------------------------------------------- the game's events

	@SubscribeEvent
	public void tick(LivingUpdateEvent event){
		if (!(event.entityLiving instanceof EntityPlayer)) return;
		EntityPlayer player = (EntityPlayer)event.entityLiving;
		boolean worn = worn(player);
		if (!worn && !STATES.containsKey(player)) return;
		State s = state(player);
		stride(player, s, worn);
		if (player.worldObj.isRemote || !(player instanceof EntityPlayerMP)) return;
		if (!worn){
			STATES.remove(player);
			return;
		}
		if (s.step > 0) s.step--;
		if (s.body > 0) s.body--;
		if (s.answer > 0) s.answer--;
		if (s.through > 0) s.through--;
		if (s.rescue > 0) s.rescue--;
		boolean flipped = ExtendedProperties.For(player).getIsFlipped();
		if (flipped != s.flipped){
			s.flipped = flipped;
			show(player, EnderShow.BOOTS_FLIP, player.posX, player.posY, player.posZ, flipped ? 1 : 0);
			player.worldObj.playSoundAtEntity(player, "arsmagica2:guardian.ender.tear", 0.6F, flipped ? 1.3F : 1.0F);
		}
		if (s.asked){
			s.asked = false;
			if (s.step == 0 && player.isEntityAlive() && player.ridingEntity == null && !player.isPlayerSleeping()) step((EntityPlayerMP)player, s);
		}
		remember(player, s);
		if (player.posY < EnderBootsRules.RESCUE_BELOW && s.rescue == 0 && player.isEntityAlive()) rescue((EntityPlayerMP)player, s);
	}

	/** One walks up a whole block, unless one sneaks. */
	private static void stride(EntityPlayer player, State s, boolean worn){
		boolean wanted = worn && !player.isSneaking();
		if (wanted && player.stepHeight < 1.0F){
			player.stepHeight = 1.0F;
			s.stepped = true;
		}else if (!wanted && s.stepped){
			player.stepHeight = 0.5F;
			s.stepped = false;
		}
	}

	@SubscribeEvent(priority = EventPriority.HIGH)
	public void jump(LivingJumpEvent event){
		// before AMEventHandler, which turns the whole jump around for who is upside down
		if (event.entityLiving instanceof EntityPlayer && worn((EntityPlayer)event.entityLiving) && !event.entityLiving.isSneaking()) event.entityLiving.motionY += EnderBootsRules.JUMP;
	}

	@SubscribeEvent(priority = EventPriority.HIGH)
	public void fall(LivingFallEvent event){
		if (!(event.entityLiving instanceof EntityPlayer) || !worn((EntityPlayer)event.entityLiving)) return;
		event.setCanceled(true);
		landed((EntityPlayer)event.entityLiving, event.distance);
		event.entityLiving.fallDistance = 0;
	}

	/** Who may fly is never told of a fall in the other way. */
	@SubscribeEvent
	public void fall(PlayerFlyableFallEvent event){
		if (worn(event.entityPlayer) && !event.entityPlayer.capabilities.isFlying) landed(event.entityPlayer, event.distance);
	}

	@SubscribeEvent(priority = EventPriority.LOW)
	public void struck(LivingAttackEvent event){
		if (!(event.entityLiving instanceof EntityPlayerMP) || event.entityLiving.worldObj.isRemote) return;
		EntityPlayerMP player = (EntityPlayerMP)event.entityLiving;
		if (!worn(player)) return;
		if (event.source == DamageSource.fall){
			// also what an ender pearl costs
			event.setCanceled(true);
			return;
		}
		Entity by = event.source.getEntity();
		if (!(by instanceof EntityLivingBase) || by == player || player.capabilities.disableDamage || event.ammount < 1.0F) return;
		State s = state(player);
		if (s.through > 0){
			event.setCanceled(true);
			return;
		}
		// a blow that would not count anyway is not worth it
		if (s.body > 0 || player.hurtResistantTime > player.maxHurtResistantTime / 2) return;
		event.setCanceled(true);
		s.body = EnderBootsRules.VOID_PAUSE;
		s.through = EnderBootsRules.VOID_LASTS;
		s.answer = EnderBootsRules.VOID_ANSWER;
		s.step = 0;
		show(player, EnderShow.BOOTS_VOID, player.posX, player.posY, player.posZ, player.renderYawOffset, s.flipped ? 1 : 0);
		player.worldObj.playSoundAtEntity(player, "arsmagica2:guardian.ender.step", 0.8F, 1.5F);
	}

	// ---------------------------------------------------------------- Shadowstep

	/** Where the player gets to looking this way: slides along the ground, climbs a block, and stops at a wall. */
	private static double[] way(EntityPlayer player){
		World world = player.worldObj;
		Vec3 look = player.getLookVec();
		double p = EnderBootsRules.STEP_PACE, x = 0, y = 0, z = 0;
		for (double gone = 0; gone < EnderBootsRules.STEP_REACH; gone += p){
			double[][] tries = {{look.xCoord * p, look.yCoord * p, look.zCoord * p}, {look.xCoord * p, 0, look.zCoord * p}, {look.xCoord * p, 1, look.zCoord * p}, {look.xCoord * p, -1, look.zCoord * p}};
			boolean moved = false;
			// the last one is for who stands on the ceiling
			for (int i = 0; i < 4 && !moved; i++){
				if (i == 1 && Math.abs(look.xCoord) + Math.abs(look.zCoord) < 0.2D) break;
				if (i == 3 && !ExtendedProperties.For(player).getIsFlipped()) break;
				double nx = x + tries[i][0], ny = y + tries[i][1], nz = z + tries[i][2];
				if (!world.blockExists(MathHelper.floor_double(player.posX + nx), 64, MathHelper.floor_double(player.posZ + nz))) return new double[]{x, y, z};
				if (!world.getCollidingBoundingBoxes(player, player.boundingBox.getOffsetBoundingBox(nx, ny, nz)).isEmpty()) continue;
				x = nx;
				y = ny;
				z = nz;
				moved = true;
			}
			if (!moved) break;
		}
		return new double[]{x, y, z};
	}

	private static void step(EntityPlayerMP player, State s){
		double[] way = way(player);
		if (Math.sqrt(way[0] * way[0] + way[1] * way[1] + way[2] * way[2]) < EnderBootsRules.STEP_LEAST) return;
		double[] from = {player.posX, player.posY, player.posZ};
		double[] to = move(player, from[0] + way[0], from[1] + way[1], from[2] + way[2]);
		if (to == null) return;
		boolean answers = s.answer > 0;
		s.answer = 0;
		s.step = EnderBootsRules.STEP_PAUSE;
		Vec3 look = player.getLookVec();
		push(player, look.xCoord * 0.45D, s.flipped ? -0.12D : 0.12D, look.zCoord * 0.45D);
		show(player, EnderShow.BOOTS_STEP, from[0], from[1], from[2], to[0], to[1], to[2], player.rotationYaw, s.flipped ? 1 : 0, answers ? 1 : 0);
		player.worldObj.playSoundEffect(from[0], from[1], from[2], "arsmagica2:guardian.ender.step", 0.7F, 1.35F);
		player.worldObj.playSoundEffect(to[0], to[1], to[2], "arsmagica2:guardian.ender.claw", answers ? 1.0F : 0.6F, answers ? 0.95F : 1.3F);
		double[] a = {from[0], from[1] + 1, from[2]}, b = {to[0], to[1] + 1, to[2]};
		boolean killed = false;
		for (EntityLivingBase e : near(player, AxisAlignedBB.getBoundingBox(Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.min(a[2], b[2]), Math.max(a[0], b[0]), Math.max(a[1], b[1]), Math.max(a[2], b[2])).expand(EnderBootsRules.CLAW_REACH, EnderBootsRules.CLAW_REACH, EnderBootsRules.CLAW_REACH))){
			double[] at = {e.posX, Math.max(e.boundingBox.minY, Math.min(e.boundingBox.maxY, b[1])), e.posZ}, along = {e.posX, Math.max(e.boundingBox.minY, Math.min(e.boundingBox.maxY, a[1])), e.posZ};
			double wide = e.width / 2;
			if (EnderBootsRules.fromWay(at, b, b) - wide > EnderBootsRules.CLAW_REACH && EnderBootsRules.fromWay(along, a, b) - wide > EnderBootsRules.CLAW_WAY && EnderBootsRules.fromWay(at, a, b) - wide > EnderBootsRules.CLAW_WAY) continue;
			hurt(player, e, EnderBootsRules.CLAW * (answers ? 2 : 1));
			killed |= !e.isEntityAlive();
		}
		// a kill lets one step on at once
		if (killed) s.step = 0;
	}

	/** Other mods may forbid it or send the player somewhere else. Null when it was forbidden. */
	private static double[] move(EntityPlayerMP player, double x, double y, double z){
		EnderTeleportEvent event = new EnderTeleportEvent(player, x, y, z, 0);
		if (MinecraftForge.EVENT_BUS.post(event)) return null;
		player.setPositionAndUpdate(event.targetX, event.targetY, event.targetZ);
		player.fallDistance = 0;
		return new double[]{event.targetX, event.targetY, event.targetZ};
	}

	private static void push(EntityPlayerMP player, double x, double y, double z){
		player.motionX = x;
		player.motionY = y;
		player.motionZ = z;
		player.playerNetServerHandler.sendPacket(new S12PacketEntityVelocity(player.getEntityId(), x, y, z));
	}

	// ---------------------------------------------------------------- Fall of the Abyss

	private static void landed(EntityPlayer who, double fallen){
		if (who.worldObj.isRemote || !(who instanceof EntityPlayerMP) || !who.isSneaking() || fallen < EnderBootsRules.FALL_LEAST || !who.isEntityAlive()) return;
		EntityPlayerMP player = (EntityPlayerMP)who;
		boolean flipped = ExtendedProperties.For(player).getIsFlipped();
		double y = player.posY + (flipped ? player.height : 0), reach = EnderBootsRules.fallReach(fallen);
		show(player, EnderShow.BOOTS_FALL, player.posX, y, player.posZ, EnderBootsRules.power(fallen), reach, flipped ? 1 : 0);
		player.worldObj.playSoundEffect(player.posX, y, player.posZ, "arsmagica2:guardian.ender.dash", 1.2F, 0.8F);
		for (EntityLivingBase e : near(player, AxisAlignedBB.getBoundingBox(player.posX, y, player.posZ, player.posX, y, player.posZ).expand(reach, 3.5D, reach))){
			double x = e.posX - player.posX, z = e.posZ - player.posZ, away = Math.max(0, Math.sqrt(x * x + z * z) - e.width / 2), share = EnderBootsRules.fallShare(away, reach);
			if (share <= 0) continue;
			hurt(player, e, (float)(EnderBootsRules.fallDamage(fallen) * share));
			double l = Math.max(0.3D, Math.sqrt(x * x + z * z));
			e.addVelocity(x / l * 0.5D, 0.45D, z / l * 0.5D);
			e.velocityChanged = true;
		}
	}

	// ---------------------------------------------------------------- the way back

	/** The last places where the player stood on something, newest first. */
	private static void remember(EntityPlayer player, State s){
		if (s.dimension != player.dimension){
			s.dimension = player.dimension;
			s.safe.clear();
		}
		if (player.ticksExisted % 10 != 0 || !player.onGround || s.flipped || player.ridingEntity != null) return;
		int x = MathHelper.floor_double(player.posX), y = MathHelper.floor_double(player.boundingBox.minY + 0.01D), z = MathHelper.floor_double(player.posZ);
		if (!stands(player.worldObj, x, y, z)) return;
		int[] last = s.safe.peekFirst();
		if (last != null && last[0] == x && last[1] == y && last[2] == z) return;
		s.safe.addFirst(new int[]{x, y, z});
		if (s.safe.size() > 12) s.safe.removeLast();
	}

	private static boolean stands(World world, int x, int y, int z){
		return y > 0 && EarthShow.solid(world, x, y - 1, z) && !EarthShow.solid(world, x, y, z) && !EarthShow.solid(world, x, y + 1, z) && !world.getBlock(x, y, z).getMaterial().isLiquid();
	}

	private static void rescue(EntityPlayerMP player, State s){
		double[] from = {player.posX, player.posY, player.posZ};
		for (Iterator<int[]> it = s.safe.iterator(); it.hasNext(); ){
			int[] p = it.next();
			if (!stands(player.worldObj, p[0], p[1], p[2])){
				it.remove();
				continue;
			}
			double[] to = move(player, p[0] + 0.5D, p[1], p[2] + 0.5D);
			if (to == null) return;
			s.rescue = EnderBootsRules.RESCUE_PAUSE;
			push(player, 0, 0, 0);
			show(player, EnderShow.BOOTS_STEP, from[0], from[1], from[2], to[0], to[1], to[2], player.rotationYaw, 0, 0);
			player.worldObj.playSoundEffect(to[0], to[1], to[2], "arsmagica2:guardian.ender.tear", 1.0F, 0.9F);
			return;
		}
	}

	// ---------------------------------------------------------------- whom it hurts

	/** Monsters, bosses and players one may fight: nobody loses a villager or a pet by walking. */
	private static List<EntityLivingBase> near(EntityPlayerMP player, AxisAlignedBB box){
		List<EntityLivingBase> out = new ArrayList<EntityLivingBase>();
		for (Object o : player.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, box)){
			EntityLivingBase e = (EntityLivingBase)o;
			if (e == player || !e.isEntityAlive() || !(e instanceof IMob || e instanceof IBossDisplayData || e instanceof EntityPlayer)) continue;
			if (SlashCasting.mayTarget(player, e)) out.add(e);
		}
		return out;
	}

	private static void hurt(EntityPlayerMP player, EntityLivingBase e, float damage){
		e.attackEntityFrom(DamageSource.causeIndirectMagicDamage(player, player), damage);
	}

	private static void show(EntityPlayer player, int which, double x, double y, double z, double... more){
		double[] v = new double[more.length + 4];
		v[0] = x;
		v[1] = y;
		v[2] = z;
		v[3] = which;
		System.arraycopy(more, 0, v, 4, more.length);
		EarthShow.send(player, EnderShow.MORE, v);
	}
}

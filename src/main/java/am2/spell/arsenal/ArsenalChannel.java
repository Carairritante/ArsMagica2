package am2.spell.arsenal;

import am2.AMCore;
import am2.buffs.BuffList;
import am2.spell.SpellUtils;
import am2.spell.components.Arsenal;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Arsenal of Kings is cast by holding the spell item for 8 seconds, not by a shape. SpellBase hands the right
 * click, every tick of use and the release to this class when the spell holds the Arsenal component. Letting go
 * before 3 seconds casts nothing and charges nothing.
 */
public final class ArsenalChannel {
	/** Who is holding the spell right now, to tell the others when it stops without being let go (death, another item, leaving). */
	private static final Map<UUID, Channel> HOLDING = new HashMap<UUID, Channel>();

	/** Where the caster stood and which way he faced when the channel began: the show and the rain are laid out from here. */
	static final class Channel {
		final double x, y, z, aimDist, aimY;
		final float yaw;
		/** The boss the whole Arsenal turns on, or null. */
		EntityLivingBase focus;
		/** Where the giant is aimed, in the caster's frame, and the height there: the caster moves it by looking. */
		double landAhead, landSide, landY;

		Channel(double x, double y, double z, float yaw, double aimDist, double aimY){
			this.x = x;
			this.y = y;
			this.z = z;
			this.yaw = yaw;
			this.aimDist = aimDist;
			this.aimY = aimY;
			landAhead = aimDist;
			landY = aimY;
		}

		/** A place of the caster's frame, in the world: {x, z}. */
		double[] world(double ahead, double side){
			double turn = Math.toRadians(yaw), sin = Math.sin(turn), cos = Math.cos(turn);
			return new double[]{x - sin * ahead + cos * side, z + cos * ahead + sin * side};
		}

		/** A place of the world in the caster's frame: {ahead, side}. */
		double[] local(double worldX, double worldZ){
			double turn = Math.toRadians(yaw), sin = Math.sin(turn), cos = Math.cos(turn), dx = worldX - x, dz = worldZ - z;
			return new double[]{dz * cos - dx * sin, dx * cos + dz * sin};
		}

		/** Where he looks, up to 160 blocks away: the height of the field. In the sky, the field is centred 65 blocks ahead. */
		static Channel of(EntityPlayerMP player){
			double x = player.posX, y = player.posY - player.yOffset, z = player.posZ;
			Vec3 eye = Vec3.createVectorHelper(player.posX, player.posY + player.getEyeHeight(), player.posZ);
			Vec3 look = player.getLookVec();
			MovingObjectPosition hit = player.worldObj.rayTraceBlocks(eye, Vec3.createVectorHelper(eye.xCoord + look.xCoord * 160.0D,
					eye.yCoord + look.yCoord * 160.0D, eye.zCoord + look.zCoord * 160.0D));
			if (hit == null) return new Channel(x, y, z, player.rotationYaw, 65.0D, y);
			double flat = Math.sqrt((hit.hitVec.xCoord - x) * (hit.hitVec.xCoord - x) + (hit.hitVec.zCoord - z) * (hit.hitVec.zCoord - z));
			return new Channel(x, y, z, player.rotationYaw, Math.max(ArsenalRules.FIELD_NEAR, Math.min(ArsenalRules.FIELD_FAR, flat)), hit.hitVec.yCoord);
		}
	}

	private ArsenalChannel(){}

	/** The players holding the channel: for the tick check of {@link ArsenalEvents}. */
	static Map<UUID, Channel> holding(){
		return HOLDING;
	}

	/** Whether the spell on this item holds the Arsenal component. */
	public static boolean isArsenal(ItemStack stack){
		if (stack == null || !stack.hasTagCompound()) return false;
		try {
			ItemStack spell = SpellUtils.instance.constructSpellStack(stack);
			if (spell == null) return false;
			for (int stage = 0; stage < SpellUtils.instance.numStages(spell); stage++)
				if (SpellUtils.instance.componentIsPresent(spell, Arsenal.class, stage)) return true;
		} catch (RuntimeException e){
			return false;
		}
		return false;
	}

	/** Right click in the air with the spell (server): it starts only when everything is ready. */
	public static void begin(EntityPlayerMP player, ItemStack stack, int maxUse){
		// the button is still held from the cast that just ended: nothing to say, only let go of the item
		if (ArsenalCooldown.locked(player)){
			ArsenalPackets.send(player, ArsenalPackets.REFUSED, 0, 0, false);
			return;
		}
		if (!AMCore.config.arsenalEnabled()){
			ArsenalCast.refuse(player, "disabled");
			return;
		}
		if (player.isPotionActive(BuffList.silence.id)){
			ArsenalCast.refuse(player, "silenced");
			return;
		}
		long wait = ArsenalCooldown.ticksLeft(player);
		if (wait > 0){
			ArsenalCast.refuse(player, "cooldown", ArsenalRules.clock(wait));
			return;
		}
		ArsenalLink.Resolved found = ArsenalLink.resolve(player, stack);
		if (found.status != ArsenalLink.Status.OK){
			ArsenalCast.refuse(player, found.status.key());
			return;
		}
		ArsenalSwords.Arsenal arsenal = ArsenalSwords.collect(found);
		if (arsenal.isEmpty()){
			ArsenalCast.refuse(player, "noSwords");
			return;
		}
		String problem = ArsenalCast.check(player, stack, 1.0D);
		if (problem != null){
			ArsenalCast.refuse(player, problem);
			return;
		}
		player.setItemInUse(stack, maxUse);
		Channel channel = Channel.of(player);
		HOLDING.put(player.getUniqueID(), channel);
		if (AMCore.config.arsenalFocus() && !arsenal.swords.isEmpty()){
			// crouching, any creature will do; otherwise only a boss calls the whole Arsenal on itself
			channel.focus = ArsenalFocus.aimed(player, player.isSneaking());
			if (channel.focus != null) ArsenalCast.tell(player, EnumChatFormatting.GOLD, "focus", channel.focus.getCommandSenderName());
		}
		ArsenalPackets.send(player, ArsenalPackets.START, ArsenalRules.CHANNEL_TICKS, arsenal.total(), arsenal.infinite);
		ArsenalPackets.showStart(player, arsenal, channel);
		// the field and the aim are fixed from the ground, the jump only lifts the caster to watch it
		ArsenalLift.begin(player);
	}

	/**
	 * Every tick of use. The 8 seconds are only the least the button must be held for the whole spell: nothing happens when
	 * they are over, the gates wait and the spell goes off when the button is let go ({@link #stopped}).
	 */
	public static void tick(ItemStack stack, EntityPlayer player, int remaining, int maxUse){
	}

	/**
	 * The button was released (server). After the 8 seconds that is the cast; from 3 seconds on, a quick rain in
	 * proportion to the time held; before that, a cancel that casts and charges nothing.
	 */
	public static void stopped(ItemStack stack, EntityPlayer player, int remaining, int maxUse){
		if (player.worldObj.isRemote || !(player instanceof EntityPlayerMP)) return;
		EntityPlayerMP caster = (EntityPlayerMP)player;
		Channel channel = HOLDING.remove(caster.getUniqueID());
		if (channel == null) return;
		double power = ArsenalRules.power(ArsenalRules.held(maxUse, remaining));
		if (power > 0.0D){
			ArsenalLift.released(caster, ArsenalCast.fire(caster, stack, channel, power));
			return;
		}
		ArsenalLift.released(caster, 0);
		ArsenalCast.tell(caster, EnumChatFormatting.YELLOW, "cancelled");
		ArsenalPackets.send(caster, ArsenalPackets.CANCEL, 0, 0, false);
		ArsenalPackets.showStop(caster);
	}

	/** The channel ended without the button being let go: another item, death, leaving. Everyone near is told. */
	static void lost(EntityPlayerMP player){
		if (HOLDING.remove(player.getUniqueID()) == null) return;
		ArsenalLift.released(player, 0);
		ArsenalPackets.send(player, ArsenalPackets.CANCEL, 0, 0, false);
		ArsenalPackets.showStop(player);
	}

	/**
	 * Crouching and right-clicking a chest with the spell links it to that chest. True when it was this, so the
	 * click does nothing else.
	 */
	public static boolean link(EntityPlayer player, ItemStack stack, World world, int x, int y, int z){
		if (!player.isSneaking() || !isArsenal(stack)) return false;
		// a chest, or a block of an ME network (an AE2 network block is always a link attempt, ready or not)
		ArsenalLink.Resolved target = ArsenalLink.at(world, x, y, z, player);
		if (target.status == ArsenalLink.Status.MISSING) return false;
		// the server decides
		if (world.isRemote || !(player instanceof EntityPlayerMP)) return true;
		EntityPlayerMP caster = (EntityPlayerMP)player;
		if (!ArsenalEvents.allowed(caster, x, y, z) || target.status == ArsenalLink.Status.DENIED){
			ArsenalCast.tell(caster, EnumChatFormatting.RED, target.status == ArsenalLink.Status.DENIED ? "denied" : "noPermission");
			return true;
		}
		if (target.status != ArsenalLink.Status.OK){
			ArsenalCast.tell(caster, EnumChatFormatting.RED, target.status.key());
			return true;
		}
		ArsenalLink.write(stack, caster, world.provider.dimensionId, x, y, z);
		ArsenalSwords.Arsenal arsenal = ArsenalSwords.collect(target);
		String key = target.network ? "linkedNetwork" : "linked";
		ArsenalCast.tell(caster, EnumChatFormatting.GREEN, arsenal.infinite ? key + "Infinity" : key, arsenal.total());
		return true;
	}
}

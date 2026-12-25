package am2.client.guardian;

import am2.AMCore;
import am2.AMKeyBindings;
import am2.armor.ender.EnderBoots;
import am2.armor.ender.EnderBootsRules;
import am2.items.ItemSoulspike;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import am2.playerextensions.ExtendedProperties;
import com.google.common.collect.MapMaker;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;

import java.util.Map;

/** The Ender Boots on the client: the keys of who wears them, and what is seen around everyone who does. */
public final class EnderBootsClient {
	private static final class Walk {
		double x, z, gone;
		int side = 1, idle;
	}

	private static final Map<EntityPlayer, Walk> WALKS = new MapMaker().weakKeys().makeMap();
	private boolean jumped;
	private int air;

	@SubscribeEvent
	public void tick(TickEvent.ClientTickEvent event){
		if (event.phase != TickEvent.Phase.END) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.theWorld == null || mc.thePlayer == null || mc.isGamePaused()) return;
		keys(mc, mc.thePlayer);
		if (AMCore.config.NoGFX()) return;
		for (Object o : mc.theWorld.playerEntities){
			EntityPlayer player = (EntityPlayer)o;
			if (EnderBoots.worn(player) && !player.isInvisible() && !ItemSoulspike.bootsHaveEtherealTag(player.inventory.armorInventory[0]) && EarthEffects.felt(mc, player.posX, player.posY, player.posZ, 48) > 0) trail(mc.theWorld, player);
		}
	}

	/** Standing on something: for who is upside down that is above, and the game does not say so by itself. */
	static boolean stands(EntityPlayer player){
		if (!ExtendedProperties.For(player).getIsFlipped()) return player.onGround;
		return !player.worldObj.getCollidingBoundingBoxes(player, player.boundingBox.getOffsetBoundingBox(0, 0.2D, 0)).isEmpty();
	}

	private void keys(Minecraft mc, EntityClientPlayerMP player){
		boolean jump = mc.currentScreen == null && mc.gameSettings.keyBindJump.getIsKeyPressed(), pressed = jump && !jumped, asked = false;
		jumped = jump;
		while (AMKeyBindings.EnderStepKey.isPressed()) asked = true;
		boolean floats = stands(player) || player.isInWater() || player.handleLavaMovement() || player.isOnLadder() || player.ridingEntity != null || player.capabilities.isFlying;
		int before = air;
		air = floats ? 0 : air + 1;
		if (!EnderBoots.worn(player) || !player.isEntityAlive()) return;
		// in creative a second jump means flying, and with wings a beat of them
		// a jump that began on the ground is over by now, and has already let go of it
		// those of the archmage go up while the key is held
		boolean flies = player.capabilities.allowFlying || am2.armor.archmage.ArchmageRules.wears(player, am2.armor.archmage.ArchmageRules.BOOTS);
		boolean ground = before == 0 && (floats || air == 1) && !player.capabilities.isFlying && player.ridingEntity == null;
		if (pressed && player.isSneaking() && (ground || !flies)) ExtendedProperties.For(player).toggleFlipped();
		else if (pressed && air > 1 && !flies) asked = true;
		if (asked) AMNetHandler.INSTANCE.sendPacketToServer(AMPacketIDs.ENDER_STEP, new byte[0]);
		if (air > 3 && player.isSneaking() && player.fallDistance > 1.5F){
			double way = ExtendedProperties.For(player).getIsFlipped() ? 1 : -1;
			if (player.motionY * way < EnderBootsRules.FALL_SPEED) player.motionY = way * EnderBootsRules.FALL_SPEED;
		}
	}

	/** Every step leaves a small hole behind that closes, and a fall leaves lines. */
	private static void trail(World world, EntityPlayer player){
		Walk w = WALKS.get(player);
		if (w == null){
			WALKS.put(player, w = new Walk());
			w.x = player.posX;
			w.z = player.posZ;
		}
		// who one sees is where the eyes of the game are: the own player's position is of its eyes
		double foot = player.boundingBox.minY, dx = player.posX - w.x, dz = player.posZ - w.z, went = Math.sqrt(dx * dx + dz * dz), dy = player.posY - player.prevPosY;
		boolean flipped = ExtendedProperties.For(player).getIsFlipped();
		w.x = player.posX;
		w.z = player.posZ;
		if (went > 6) return;
		if (Math.abs(dy) > 1.0D && player.isSneaking() && !stands(player)){
			for (int i = GuardianBits.many(6); i > 0; i--) GuardianBits.streak(player.posX + GuardianBits.jitter(0.8D), foot + (flipped ? player.height : 0) + GuardianBits.jitter(0.4D), player.posZ + GuardianBits.jitter(0.8D), 0, -dy * 6, 0, 0.35D, 0.05D, i % 3 == 0 ? EnderBody.PALE : EnderBody.PURPLE);
			EarthEffects.add(new EnderBootsScenes.Shade(player.posX, foot, player.posZ, player.renderYawOffset, flipped, 0.22D, EnderBody.PURPLE));
			return;
		}
		if (!stands(player)) return;
		double y = flipped ? foot + player.height - 0.07D : foot;
		w.gone += went;
		if (w.gone > 1.0D){
			w.gone = 0;
			w.side = -w.side;
			double a = Math.toRadians(player.renderYawOffset);
			EarthEffects.add(new EnderBootsScenes.Print(player.posX + Math.cos(a) * 0.16D * w.side, y, player.posZ + Math.sin(a) * 0.16D * w.side, player.isSprinting() ? 0.42D : 0.30D, 0.8D, EnderBody.PURPLE));
			if (player.isSprinting()) for (int i = GuardianBits.many(5); i > 0; i--) GuardianBits.streak(player.posX, foot + 0.2D, player.posZ, GuardianBits.jitter(1.5D), flipped ? -2 : 2, GuardianBits.jitter(1.5D), 0.4D, 0.035D, i % 2 == 0 ? EnderBody.PALE : EnderBody.PURPLE);
		}
		// standing on a ceiling, the void holds one there
		if (flipped && went < 0.05D && ++w.idle % 14 == 0) EarthEffects.add(new EnderBootsScenes.Print(player.posX, y, player.posZ, 0.85D, 1.0D, EnderBody.PURPLE));
	}
}

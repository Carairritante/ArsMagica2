package am2.network;

import am2.LogHelper;
import am2.api.math.AMVector3;
import am2.api.power.IPowerNode;
import am2.blocks.tileentities.TileEntityArmorImbuer;
import am2.blocks.tileentities.TileEntityCalefactor;
import am2.blocks.tileentities.TileEntityObelisk;
import am2.bosses.IArsMagicaBoss;
import am2.buffs.BuffList;
import am2.entities.EntityHecate;
import am2.items.ItemsCommonProxy;
import am2.power.PowerNodeRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.network.FMLEventChannel;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.NetworkRegistry.TargetPoint;
import cpw.mods.fml.common.network.internal.FMLProxyPacket;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public class AMNetHandler{

	private static final String ChannelLabel = "AM2DataTunnel";
	private static FMLEventChannel Channel;

	private boolean registeredChannels = false;

	private AMNetHandler(){

	}

	public static final AMNetHandler INSTANCE = new AMNetHandler();

	public void init(){
		Channel = NetworkRegistry.INSTANCE.newEventDrivenChannel(ChannelLabel);
	}

	public void registerChannels(AMPacketProcessorServer proc){
		if (!registeredChannels){
			registeredChannels = true;
			Channel.register(proc);
			FMLCommonHandler.instance().bus().register(proc);
		}else{
			LogHelper.info("Redundant call to register channels.");
		}
	}

	public void sendPacketToClientPlayer(EntityPlayerMP player, byte packetID, byte[] data){

		//first byte is ID, followed by data
		byte[] pkt_data = new byte[data.length + 1];
		pkt_data[0] = packetID;

		//copy the data
		for (int i = 0; i < data.length; ++i){
			pkt_data[i + 1] = data[i];
		}

		FMLProxyPacket packet = new FMLProxyPacket(Unpooled.copiedBuffer(pkt_data), ChannelLabel);
		packet.setTarget(Side.CLIENT);
		Channel.sendTo(packet, player);
	}

	public void sendPacketToServer(byte packetID, byte[] data){
		byte[] pkt_data = new byte[data.length + 1];
		//first byte is ID
		pkt_data[0] = packetID;

		//copy the data
		for (int i = 0; i < data.length; ++i){
			pkt_data[i + 1] = data[i];
		}

		FMLProxyPacket packet = new FMLProxyPacket(Unpooled.copiedBuffer(pkt_data), ChannelLabel);
		packet.setTarget(Side.SERVER);
		Channel.sendToServer(packet);
	}

	public void sendPacketToAllClientsNear(int dimension, double ox, double oy, double oz, double radius, byte packetID, byte[] data){
		//first byte is ID, followed by data
		byte[] pkt_data = new byte[data.length + 1];
		pkt_data[0] = packetID;

		//copy the data
		for (int i = 0; i < data.length; ++i){
			pkt_data[i + 1] = data[i];
		}

		FMLProxyPacket packet = new FMLProxyPacket(Unpooled.copiedBuffer(pkt_data), ChannelLabel);
		packet.setTarget(Side.CLIENT);
		Channel.sendToAllAround(packet, new TargetPoint(dimension, ox, oy, oz, radius));
	}

	public void sendPacketToAllClients(byte packetID, byte[] data){
		//first byte is ID, followed by data
		byte[] pkt_data = new byte[data.length + 1];
		pkt_data[0] = packetID;

		//copy the data
		for (int i = 0; i < data.length; ++i){
			pkt_data[i + 1] = data[i];
		}

		FMLProxyPacket packet = new FMLProxyPacket(Unpooled.copiedBuffer(pkt_data), ChannelLabel);
		packet.setTarget(Side.CLIENT);
		Channel.sendToAll(packet);
	}

	public void sendVelocityAddPacket(World world, EntityLivingBase target, double velX, double velY, double velZ){
		if (world.isRemote){
			return;
		}

		byte[] data = new AMDataWriter().add(target.getEntityId()).add(velX).add(velY).add(velZ).generate();

		sendPacketToAllClientsNear(world.provider.dimensionId, target.posX, target.posY, target.posZ, 50, AMPacketIDs.PLAYER_VELOCITY_ADD, data);
	}

	@SideOnly(Side.CLIENT)
	public void requestAuras(EntityPlayer player){
		AMDataWriter writer = new AMDataWriter();
		EntityPlayer localPlayer = Minecraft.getMinecraft().thePlayer;
		if (localPlayer == null) return;
		writer.add(localPlayer.getEntityId());
		writer.add(player.getEntityId());

		sendPacketToServer(AMPacketIDs.REQUEST_BETA_PARTICLES, writer.generate());
	}

	public void requestClientAuras(EntityPlayerMP player){
		sendPacketToClientPlayer((EntityPlayerMP)player, AMPacketIDs.SYNC_BETA_PARTICLES, new byte[0]);
	}

	public void syncWorldName(EntityPlayerMP player, String name){
		sendPacketToClientPlayer((EntityPlayerMP)player, AMPacketIDs.SYNC_WORLD_NAME, new AMDataWriter().add(name).generate());
	}

	public void syncLoginData(EntityPlayerMP player, byte[] data){
		sendPacketToClientPlayer((EntityPlayerMP)player, AMPacketIDs.PLAYER_LOGIN_DATA, data);
	}

	public void sendSpellbookSlotChange(EntityPlayer player, int inventoryIndex, byte subID){
		sendPacketToServer(AMPacketIDs.SPELLBOOK_CHANGE_ACTIVE_SLOT,
				new AMDataWriter()
						.add(subID)
						.add(player.getEntityId())
						.add(inventoryIndex)
						.generate());
	}

	public void sendSpellbookSlotSelect(EntityPlayer player, int inventoryIndex, int bookSlot){
		sendPacketToServer(AMPacketIDs.SPELLBOOK_CHANGE_ACTIVE_SLOT,
				new AMDataWriter()
						.add(am2.items.ItemSpellBook.ID_SET_SPELL)
						.add(player.getEntityId())
						.add(inventoryIndex)
						.add(bookSlot)
						.generate());
	}

	public void sendShapeGroupChangePacket(int newCastingMode, int entityid){
		byte[] packetData = new AMDataWriter().add(newCastingMode).add(entityid).generate();
		sendPacketToServer(AMPacketIDs.SPELL_SHAPE_GROUP_CHANGE, packetData);
	}

	public <T extends EntityLivingBase & IArsMagicaBoss> void sendActionUpdateToAllAround(T boss){
		if (boss.worldObj != null && !boss.worldObj.isRemote){
			AMDataWriter writer = new AMDataWriter();
			writer.add(boss.getEntityId());
			writer.add(boss.getCurrentAction().ordinal());

			sendPacketToAllClientsNear(boss.worldObj.provider.dimensionId, boss.posX, boss.posY, boss.posZ, 64, AMPacketIDs.ENTITY_ACTION_UPDATE, writer.generate());
		}
	}

	public void sendStarImpactToClients(double x, double y, double z, World world, ItemStack spellStack, int mergeCount){
		AMDataWriter writer = new AMDataWriter().add(x).add(y).add(z);
		if (spellStack != null)
			writer.add(true).add(spellStack);
		else
			writer.add(false);
		writer.add(mergeCount);

		sendPacketToAllClientsNear(world.provider.dimensionId, x, y, z, 96, AMPacketIDs.STAR_FALL, writer.generate());
	}

	public void sendExplosionImpactToClients(double x, double y, double z, World world, ItemStack spellStack, int mergeCount){
		AMDataWriter writer = new AMDataWriter().add(x).add(y).add(z);
		if (spellStack != null)
			writer.add(true).add(spellStack);
		else
			writer.add(false);
		writer.add(mergeCount);

		sendPacketToAllClientsNear(world.provider.dimensionId, x, y, z, 96, AMPacketIDs.EXPLOSION_IMPACT, writer.generate());
	}

	public void sendLightningImpactToClients(double x, double y, double z, World world, ItemStack spellStack, int mergeCount, double radius,
			byte form, int casterId, double[] origin, java.util.List<double[]> points){
		AMDataWriter writer = new AMDataWriter().add(x).add(y).add(z);
		if (spellStack != null)
			writer.add(true).add(spellStack);
		else
			writer.add(false);
		writer.add(mergeCount);
		writer.add(radius);
		writer.add(form).add(casterId);
		double[] from = origin == null ? new double[]{x, y, z} : origin;
		writer.add(from[0]).add(from[1]).add(from[2]);
		int[] chosen = am2.spell.components.StrikeForm.choose(form, points);
		writer.add((byte)chosen.length);
		for (int i : chosen){
			double[] p = points.get(i);
			writer.add((float)(p[0] - x)).add((float)(p[1] - y)).add((float)(p[2] - z)).add(p[3] > 0);
		}

		sendPacketToAllClientsNear(world.provider.dimensionId, x, y, z, 128, AMPacketIDs.LIGHTNING_IMPACT, writer.generate());
	}

	public void sendOrbitalStormToClients(
			World world, int stormEntityId,
			double cx, double cy, double cz,
			float radius, int remainingTicks, int totalDuration,
			int customColor, boolean overcharged,
			double[] sx, double[] sy, double[] sz, boolean[] hitMob, int count
	){
		if (world == null || world.isRemote) return;
		AMDataWriter writer = new AMDataWriter()
				.add(stormEntityId)
				.add(cx).add(cy).add(cz)
				.add(radius)
				.add(remainingTicks)
				.add(totalDuration)
				.add(customColor)
				.add(overcharged)
				.add((byte) Math.min(count, 48));
		int limit = Math.min(count, 48);
		for (int i = 0; i < limit; i++){
			writer.add((float) sx[i]).add((float) sy[i]).add((float) sz[i]).add(hitMob[i]);
		}
		sendPacketToAllClientsNear(world.provider.dimensionId, cx, cy, cz, 240, AMPacketIDs.ORBITAL_STORM_STRIKE, writer.generate());
	}

	public void sendTornadoDebrisToClients(
			World world, int tornadoEntityId,
			double cx, double cy, double cz,
			float radius, int remainingTicks, int totalDuration, int customColor, byte element,
			byte fujitaTier, byte celestialMode,
			int[] blockIds, int[] metas, int[] bx, int[] by, int[] bz, int count
	){
		sendTornadoDebrisToClients(world, tornadoEntityId, cx, cy, cz, radius, remainingTicks, totalDuration,
				customColor, element, fujitaTier, celestialMode, blockIds, metas, bx, by, bz, count, -1, -1, 0);
	}

	public void sendTornadoDebrisToClients(
			World world, int tornadoEntityId,
			double cx, double cy, double cz,
			float radius, int remainingTicks, int totalDuration, int customColor, byte element,
			byte fujitaTier, byte celestialMode,
			int[] blockIds, int[] metas, int[] bx, int[] by, int[] bz, int count,
			int caster, int age, int formation
	){
		if (world == null || world.isRemote) return;
		int capped = Math.min(count, 24);
		AMDataWriter writer = new AMDataWriter()
				.add(tornadoEntityId)
				.add(cx).add(cy).add(cz)
				.add(radius)
				.add(remainingTicks).add(totalDuration)
				.add(customColor)
				.add(element)
				.add(fujitaTier)
				.add(celestialMode)
				.add((byte) capped);
		for (int i = 0; i < capped; i++){
			writer.add(blockIds[i]).add((byte) (metas[i] & 0xF)).add(bx[i]).add(by[i]).add(bz[i]);
		}
		// Optional trailer: the age places every client in the same moment of the formation, even one that
		// arrives late. The owner matters only to the opening gesture.
		if (age >= 0){
			boolean gesture = age < 36 && caster >= 0 && world.getEntityByID(caster) instanceof EntityPlayer;
			writer.add(gesture ? caster : -1).add(age).add(formation);
		}
		sendPacketToAllClientsNear(world.provider.dimensionId, cx, cy, cz, 320, AMPacketIDs.TORNADO_DEBRIS, writer.generate());
	}

	public void sendAoEShockwaveToClients(double x, double y, double z, int side, float radius, World world, ItemStack spellStack){
		if (world == null || world.isRemote) return;
		AMDataWriter writer = new AMDataWriter().add(x).add(y).add(z).add((byte) side).add(radius);
		if (spellStack != null)
			writer.add(true).add(spellStack);
		else
			writer.add(false);
		double range = Math.max(96.0D, radius * 2.5D);
		sendPacketToAllClientsNear(world.provider.dimensionId, x, y, z, range, AMPacketIDs.AOE_SHOCKWAVE, writer.generate());
	}

	public void sendStarImpactToClients(double x, double y, double z, World world, ItemStack spellStack){
		sendStarImpactToClients(x, y, z, world, spellStack, 1);
	}

	public void sendSilverSkillPointPacket(EntityPlayerMP player){
		sendPacketToClientPlayer(player, AMPacketIDs.HIDDEN_COMPONENT_UNLOCK, new byte[0]);
	}

	public void sendSpellApplyEffectToAllAround(EntityLivingBase caster, Entity target, double x, double y, double z, World world, ItemStack spellStack){
		AMDataWriter writer = new AMDataWriter().add(x).add(y).add(z);
		if (spellStack != null)
			writer.add(true).add(spellStack);
		else
			writer.add(false);
		writer.add(caster.getEntityId());
		writer.add(target.getEntityId());

		sendPacketToAllClientsNear(world.provider.dimensionId, x, y, z, 64, AMPacketIDs.SPELL_APPLY_EFFECT, writer.generate());
	}

	public void sendHecateDeathToAllAround(EntityHecate hecate){
		AMDataWriter writer = new AMDataWriter();
		writer.add(hecate.posX).add(hecate.posY).add(hecate.posZ);

		sendPacketToAllClientsNear(hecate.worldObj.provider.dimensionId, hecate.posX, hecate.posY, hecate.posZ, 32, AMPacketIDs.HECATE_DEATH, writer.generate());
	}

	public void syncPowerPaths(IPowerNode node, EntityPlayerMP player){
		AMDataWriter writer = new AMDataWriter();
		if (((TileEntity)node).getWorldObj().isRemote){
			writer.add((byte)0);
			writer.add(((TileEntity)node).getWorldObj().provider.dimensionId);
			writer.add(((TileEntity)node).xCoord);
			writer.add(((TileEntity)node).yCoord);
			writer.add(((TileEntity)node).zCoord);

			sendPacketToServer(AMPacketIDs.REQUEST_PWR_PATHS, writer.generate());
		}else{
			NBTTagCompound compound = PowerNodeRegistry.For(((TileEntity)node).getWorldObj()).getDataCompoundForNode(node);
			if (compound != null){
				writer.add((byte)0);
				writer.add(compound);

				sendPacketToClientPlayer(player, AMPacketIDs.REQUEST_PWR_PATHS, writer.generate());
			}
		}
	}

	public void sendImbueToServer(TileEntityArmorImbuer tileEntity, String hoveredID){
		AMDataWriter writer = new AMDataWriter();
		writer.add(tileEntity.xCoord);
		writer.add(tileEntity.yCoord);
		writer.add(tileEntity.zCoord);
		writer.add(hoveredID);

		sendPacketToServer(AMPacketIDs.IMBUE_ARMOR, writer.generate());
	}

	public void sendPowerRequestToServer(AMVector3 location){
		AMDataWriter writer = new AMDataWriter();
		writer.add((byte)1);
		writer.add(location.x);
		writer.add(location.y);
		writer.add(location.z);

		sendPacketToServer(AMPacketIDs.REQUEST_PWR_PATHS, writer.generate());
	}

	public void sendPowerResponseToClient(NBTTagCompound powerData, EntityPlayerMP player, TileEntity te){
		AMDataWriter writer = new AMDataWriter();
		writer.add((byte)1);
		writer.add(powerData);
		writer.add(te.xCoord);
		writer.add(te.yCoord);
		writer.add(te.zCoord);

		sendPacketToClientPlayer(player, AMPacketIDs.REQUEST_PWR_PATHS, writer.generate());
	}

	/**
	 * Sets a property remotely for capabilities
	 *
	 * @param player     The player
	 * @param capability The capability.  1 == AllowFlying, 2 == IsFlying
	 * @param state      True or False
	 */
	public void sendCapabilityChangePacket(EntityPlayerMP player, int capability, boolean state){
		AMDataWriter writer = new AMDataWriter();
		writer.add(capability);
		writer.add(state);

		sendPacketToClientPlayer(player, AMPacketIDs.CAPABILITY_CHANGE, writer.generate());
	}

	public void sendExPropCommandToServer(int flag){
		AMDataWriter writer = new AMDataWriter();
		writer.add(flag);
		sendPacketToServer(AMPacketIDs.SYNC_EXTENDED_PROPS, writer.generate());
	}

	public void sendCompendiumUnlockPacket(EntityPlayerMP player, String id, boolean isCategory){
		// fractals, if psychedelic: 3rd way to obtain
		if (player.worldObj != null && player.isPotionActive(BuffList.psychedelic)){
			if (player.worldObj.provider.dimensionId == 1 && player.getActivePotionEffect(BuffList.psychedelic).getAmplifier() == 1) {
				if (player.ticksExisted > 5000 && (player.getRNG().nextInt(10) == 0)) player.dropPlayerItemWithRandomChoice(new ItemStack(ItemsCommonProxy.itemOre, 1, ItemsCommonProxy.itemOre.META_FRACTALFRAGMENT), false);
			}
		}
		AMDataWriter writer = new AMDataWriter();
		writer.add(id);
		writer.add(isCategory);

		sendPacketToClientPlayer(player, AMPacketIDs.COMPENDIUM_UNLOCK, writer.generate());
	}

	public void sendCalefactorCookUpdate(TileEntityCalefactor calefactor, byte[] data){
		AMDataWriter writer = new AMDataWriter();
		writer.add(calefactor.xCoord);
		writer.add(calefactor.yCoord);
		writer.add(calefactor.zCoord);
		writer.add(data);
		sendPacketToAllClientsNear(calefactor.getWorldObj().provider.dimensionId, calefactor.xCoord, calefactor.yCoord, calefactor.zCoord, 32, AMPacketIDs.CALEFACTOR_DATA, writer.generate());
	}

	public void sendObeliskUpdate(TileEntityObelisk obelisk, byte[] data){
		AMDataWriter writer = new AMDataWriter();
		writer.add(obelisk.xCoord);
		writer.add(obelisk.yCoord);
		writer.add(obelisk.zCoord);
		writer.add(data);
		sendPacketToAllClientsNear(obelisk.getWorldObj().provider.dimensionId, obelisk.xCoord, obelisk.yCoord, obelisk.zCoord, 32, AMPacketIDs.OBELISK_DATA, writer.generate());
	}

	public void sendAffinityActivate(){
		sendPacketToServer(AMPacketIDs.AFFINITY_ACTIVATE, new byte[0]);
	}

	public void sendArcaneStrikerAction(int x, int y, int z, int action, int param){
		AMDataWriter writer = new AMDataWriter().add(x).add(y).add(z).add(action).add(param);
		sendPacketToServer(AMPacketIDs.ARCANE_STRIKER_ACTION, writer.generate());
	}

	public void sendDummyDamagePopup(int dimension, double x, double y, double z, float damage, String damageType){
		AMDataWriter writer = new AMDataWriter()
				.add(x).add(y).add(z).add(damage)
				.add(damageType == null ? "generic" : damageType);
		sendPacketToAllClientsNear(dimension, x, y, z, 48.0, AMPacketIDs.DUMMY_DAMAGE_POPUP, writer.generate());
	}

	public void sendVoiceSpellCast(int inventorySlot, int spellBookSlot, String spokenWord){
		AMDataWriter writer = new AMDataWriter()
				.add(inventorySlot)
				.add(spellBookSlot)
				.add(spokenWord == null ? "" : spokenWord);
		sendPacketToServer(AMPacketIDs.VOICE_SPELL_CAST, writer.generate());
	}

	public void sendVoiceVaultWordUpdate(int slot, String word){
		AMDataWriter writer = new AMDataWriter()
				.add(slot)
				.add(word == null ? "" : word);
		sendPacketToServer(AMPacketIDs.VOICE_VAULT_ACTION, writer.generate());
	}

	public void sendVoiceCastFx(int dimension, double x, double y, double z){
		AMDataWriter writer = new AMDataWriter().add(x).add(y).add(z);
		sendPacketToAllClientsNear(dimension, x, y, z, 32.0, AMPacketIDs.VOICE_CAST_FX, writer.generate());
	}
}

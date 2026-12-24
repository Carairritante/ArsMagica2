package am2.network;

import am2.AMCore;
import am2.LogHelper;
import am2.api.power.IPowerNode;
import am2.api.power.PowerTypes;
import am2.api.spell.component.interfaces.ISpellModifier;
import am2.api.spell.enums.SpellModifiers;
import am2.blocks.tileentities.*;
import am2.bosses.BossActions;
import am2.bosses.IArsMagicaBoss;
import am2.entities.EntitySpellEffect;
import am2.buffs.BuffList;
import am2.containers.ContainerMagiciansWorkbench;
import am2.customdata.CustomWorldData;
import am2.guis.AMGuiHelper;
import am2.guis.ArsMagicaGuiIdList;
import am2.guis.GuiHudCustomization;
import am2.lore.ArcaneCompendium;
import am2.particles.*;
import am2.playerextensions.AffinityData;
import am2.playerextensions.ExtendedProperties;
import am2.playerextensions.SkillData;
import am2.power.PowerNodeEntry;
import am2.power.PowerNodeRegistry;
import am2.proxy.tick.ClientTickHandler;
import am2.spell.SkillTreeManager;
import am2.spell.SpellHelper;
import am2.spell.SpellUtils;
import am2.spell.modifiers.Colour;
import am2.utility.MathUtilities;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent.ClientCustomPacketEvent;
import cpw.mods.fml.common.network.internal.FMLNetworkHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.server.FMLServerHandler;
import io.netty.buffer.ByteBufInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentText;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.tclproject.mysteriumlib.asm.fixes.MysteriumPatchesFixesMagicka;

import java.io.File;
import java.io.IOException;

public class AMPacketProcessorClient extends AMPacketProcessorServer{

	@SubscribeEvent
	public void onPacketData(ClientCustomPacketEvent event){
		ByteBufInputStream bbis = new ByteBufInputStream(event.packet.payload());
		byte packetID = -1;
		try{
			if (event.packet.getTarget() != Side.CLIENT){
				return;
			}

			//constant details all packets share:  ID, player, and remaining data
			packetID = bbis.readByte();
			EntityPlayer player = Minecraft.getMinecraft().thePlayer;
			byte[] remaining = new byte[bbis.available()];
			bbis.readFully(remaining);

			switch (packetID){
			case AMPacketIDs.SPELL_CAST:
				handleSpellCast(remaining);
				break;
			case AMPacketIDs.CLOAKING:
				handleCloaking(remaining);
				break;
			case AMPacketIDs.DEAFEN:
				handleDeafen(remaining);
				break;
			case AMPacketIDs.SYNCMAPTOCLIENTS:
				handleSyncMap(remaining);
				break;
			case AMPacketIDs.SYNCCOMPENDIUMRESPONSE:
				handleCompendiumSync(remaining);
				break;
			case AMPacketIDs.SYNCWORLDDATATOCLIENTS:
				handleSyncWorldData(remaining);
				break;
			case AMPacketIDs.MAGIC_LEVEL_UP:
				handleMagicLevelUpResponse(remaining);
				break;
			case AMPacketIDs.PARTICLE_SPAWN_SPECIAL:
				AMCore.instance.proxy.particleManager.handleClientPacketData(Minecraft.getMinecraft().theWorld, remaining);
				break;
			case AMPacketIDs.PLAYER_VELOCITY_ADD:
				handleVelocityAdd(remaining);
				break;
			case AMPacketIDs.FLASH_ARMOR_PIECE:
				handleFlashArmor(remaining);
				break;
			case AMPacketIDs.REMOVE_BUFF_EFFECT:
				handleRemoveBuffEffect(remaining);
				break;
			case AMPacketIDs.SYNC_EXTENDED_PROPS:
				handleSyncProps(remaining);
				break;
			case AMPacketIDs.SYNC_BETA_PARTICLES:
				handleSyncBetaParticles(remaining);
				break;
			case AMPacketIDs.REQUEST_BETA_PARTICLES:
				handleRequestBetaParticles(remaining);
				break;
			case AMPacketIDs.CASTER_BLOCK_UPDATE:
				handleCasterUpdate(remaining);
				break;
			case AMPacketIDs.ENERVATOR_BLOCK_UPDATE:
				handleEnervatorUpdate(remaining);
				break;
			case AMPacketIDs.SYNC_AIR_CHANGE:
				handleSyncAir(remaining);
				break;
			case AMPacketIDs.SYNC_AFFINITY_DATA:
				handleSyncAffinity(remaining);
				break;
			case AMPacketIDs.SYNC_SPELL_KNOWLEDGE:
				handleSyncSpellKnowledge(remaining);
				break;
			case AMPacketIDs.ENTITY_ACTION_UPDATE:
				handleEntityActionUpdate(remaining, player);
				break;
			case AMPacketIDs.PLAYER_LOGIN_DATA:
				handlePlayerLoginData(remaining, player);
				break;
			case AMPacketIDs.NBT_DUMP:
				handleNBTDump(player);
				break;
			case AMPacketIDs.SET_MAG_WORK_REC:
				handleSetMagicicansWorkbenchRecipe(player);
				break;
			case AMPacketIDs.COMPENDIUM_UNLOCK:
				handleCompendiumUnlock(remaining);
				break;
			case AMPacketIDs.SYNC_WORLD_NAME:
				handleSyncWorldName(remaining);
				break;
			case AMPacketIDs.STAR_FALL:
				handleStarFall(remaining);
				break;
			case AMPacketIDs.EXPLOSION_IMPACT:
				handleExplosionImpact(remaining);
				break;
			case AMPacketIDs.ETHERIUM_FLOW:
				am2.client.EtheriumFlowRenderer.onPacket(new AMDataReader(remaining, false));
				break;
			case AMPacketIDs.MANA_SHIELD_HIT:
				handleManaShieldHit(remaining);
				break;
			case AMPacketIDs.LIGHTNING_IMPACT:
				handleLightningImpact(remaining);
				break;
			case AMPacketIDs.ORBITAL_STORM_STRIKE:
				handleOrbitalStormStrike(remaining);
				break;
			case AMPacketIDs.AOE_SHOCKWAVE:
				handleAoEShockwave(remaining);
				break;
			case AMPacketIDs.TORNADO_DEBRIS:
				handleTornadoDebris(remaining);
				break;
			case AMPacketIDs.HIDDEN_COMPONENT_UNLOCK:
				Minecraft.getMinecraft().guiAchievement.func_146256_a(ArcaneCompendium.componentUnlock);
				break;
			case AMPacketIDs.SPELL_APPLY_EFFECT:
				handleSpellApplyEffect(remaining);
				break;
			case AMPacketIDs.HECATE_DEATH:
				handleHecateDeath(remaining);
				break;
			case AMPacketIDs.REQUEST_PWR_PATHS:
				handleRcvPowerPaths(remaining);
				break;
			case AMPacketIDs.CAPABILITY_CHANGE:
				handleCapabilityChange(remaining);
				break;
			case AMPacketIDs.FLIGHT_STATE: {
				AMDataReader flight = new AMDataReader(remaining, false);
				am2.spell.flight.FlightClient.onState(flight.getInt(), flight.getBoolean(), flight.getFloat(), flight.getFloat(), flight.getBoolean(), flight.getFloat());
				break;
			}
			case AMPacketIDs.WING_STATE: {
				AMDataReader wing = new AMDataReader(remaining, false);
				am2.spell.flight.WingClient.onState(wing.getInt(), wing.getBoolean(), wing.getByte(), wing.getBoolean(),
						new int[]{wing.getInt(), wing.getInt(), wing.getInt(), wing.getInt(), wing.getInt()});
				break;
			}
			case AMPacketIDs.WING_BEAT: {
				AMDataReader beat = new AMDataReader(remaining, false);
				am2.spell.flight.WingClient.beat(beat.getInt(), beat.getByte());
				break;
			}
			case AMPacketIDs.TK_HAND:
				am2.client.telekinesis.HandClient.onState(new AMDataReader(remaining, false));
				break;
			case AMPacketIDs.ARSENAL_SHOW:
				am2.client.arsenal.ArsenalRenderer.onPacket(new AMDataReader(remaining, false));
				break;
			case AMPacketIDs.ARSENAL:
				am2.client.arsenal.ArsenalClient.onPacket(new AMDataReader(remaining, false));
				break;
			case AMPacketIDs.ARSENAL_LIFT:
				am2.client.arsenal.ArsenalLiftClient.onPacket(new AMDataReader(remaining, false));
				break;
			case AMPacketIDs.TK_FX:
				am2.client.telekinesis.HandClient.onEffect(new AMDataReader(remaining, false));
				break;
			case AMPacketIDs.SLASH_OPEN:
				am2.client.slash.SlashClient.onOpen(new AMDataReader(remaining, false));
				break;
			case AMPacketIDs.SLASH_FX:
				am2.client.slash.SlashClient.onCut(new AMDataReader(remaining, false));
				break;
			case AMPacketIDs.SLASH_HIT:
				am2.client.slash.SlashClient.onHit(new AMDataReader(remaining, false));
				break;
			case AMPacketIDs.GUARDIAN_FX:
				am2.client.guardian.EarthEffects.onPacket(new AMDataReader(remaining, false));
				break;
			case AMPacketIDs.TK_HELD:
				am2.client.telekinesis.HeldClient.onState(new AMDataReader(remaining, false));
				break;
			case AMPacketIDs.PORTAL_ARRIVAL:
				am2.client.portal.PortalTransition.onArrival(new AMDataReader(remaining, false));
				break;
			case AMPacketIDs.CRAFTING_ALTAR_DATA:
				handleCraftingAltarData(remaining);
				break;
			case AMPacketIDs.LECTERN_DATA:
				handleLecternData(remaining);
				break;
			case AMPacketIDs.CALEFACTOR_DATA:
				handleCalefactorData(remaining);
				break;
			case AMPacketIDs.OBELISK_DATA:
				handleObeliskData(remaining);
				break;
			case AMPacketIDs.DUMMY_DAMAGE_POPUP:
				handleDummyDamagePopup(remaining);
				break;
			case AMPacketIDs.ASTRAL_COMPASS_ACTION:
				handleAstralCompassCatalogSync(remaining);
				break;
			case AMPacketIDs.ASTRAL_COMPASS_STATUS:
                if (remaining.length >= 6 && remaining.length <= 396) {
                    java.io.DataInputStream input = new java.io.DataInputStream(new java.io.ByteArrayInputStream(remaining));
                    int state = input.readInt(); String id = input.readUTF();
                    if (input.available() == 0 && id.length() <= 128)
                        am2.items.ItemAstralCompass.setClientSearchStatus(state, id);
                }
                break;
            case AMPacketIDs.ASTRAL_COMPASS_PROGRESS:
                if(remaining.length==12) {
                    java.io.DataInputStream input=new java.io.DataInputStream(new java.io.ByteArrayInputStream(remaining));
                    am2.items.ItemAstralCompass.setClientSearchProgress(input.readInt(),input.readInt(),input.readInt());
                }
                break;
            case AMPacketIDs.VOICE_VAULT_SYNC:
                if (Minecraft.getMinecraft().thePlayer != null) {
                    am2.playerextensions.VoiceVaultStorage.For(Minecraft.getMinecraft().thePlayer).handleClientSyncPacket(remaining);
                }
                break;
            case AMPacketIDs.COMPENDIUM_BOOK_STATE:
                if (remaining.length >= 5) {
                    AMDataReader book = new AMDataReader(remaining, false);
                    am2.items.renderers.CompendiumBookState.onRemoteState(book.getInt(), book.getBoolean());
                }
                break;
            case AMPacketIDs.VOICE_CAST_FX:
                am2.interop.voice.VoiceSpellController.spawnClientVoiceCastParticles(remaining);
                break;
			}
		}catch (Throwable t){
			LogHelper.error("Client Packet Failed to Handle!");
			LogHelper.error("Packet Type: " + packetID);
			t.printStackTrace();
		}finally{
			try{
				if (bbis != null)
					bbis.close();
			}catch (Throwable t){
				t.printStackTrace();
			}
		}
	}

	private void handleCompendiumSync(byte[] remaining) {
		ExtendedProperties.For(Minecraft.getMinecraft().thePlayer).onSyncCompendiumDataPacket(remaining);
	}

	private void handleSyncWorldData(byte[] remaining) {
		AMDataReader rdr = new AMDataReader(remaining, false);
		NBTTagCompound data = rdr.getNBTTagCompound();
		World world = DimensionManager.getWorld(data.getInteger("dimensionid"));
		for (int j = 0; j < data.getInteger("datasize"); j++) {
			CustomWorldData.setWorldVarNoSync(world, data.getString("dataentryname" + j), data.getString("dataentry" + j));
		}
	}

	private void handleSyncMap(byte[] remaining) {
		AMDataReader rdr = new AMDataReader(remaining, false);
		int size = rdr.getInt();
		EntityPlayer localPlayer = Minecraft.getMinecraft().thePlayer;
		String localName = localPlayer != null ? localPlayer.getCommandSenderName() : null;
		boolean remoteHadStaleLocalIllusion = false;
		for (int i = 0; i < size; i++) {
			String key = rdr.getString();
			String value = rdr.getString();
			if (key == null || key.isEmpty()) {
				continue;
			}
			if (localName != null && key.equals(localName)) {
				String desired = am2.items.renderers.RenderItemBoxOfIllusions.localPlayerModel;
				if (desired == null || !am2.items.renderers.RenderItemBoxOfIllusions.isValidIllusionModel(desired)) {
					MysteriumPatchesFixesMagicka.playerModelMap.remove(localName);
					if (value != null && !value.isEmpty() && !value.equalsIgnoreCase("human") && !value.equalsIgnoreCase("none")) {
						remoteHadStaleLocalIllusion = true;
					}
				} else {
					MysteriumPatchesFixesMagicka.playerModelMap.put(localName, desired);
				}
				continue;
			}
			if (value == null || value.isEmpty() || value.equalsIgnoreCase("human") || value.equalsIgnoreCase("none") || !am2.items.renderers.RenderItemBoxOfIllusions.isValidIllusionModel(value)) {
				MysteriumPatchesFixesMagicka.playerModelMap.remove(key);
			} else {
				MysteriumPatchesFixesMagicka.playerModelMap.put(key, value);
			}
		}
		if (remoteHadStaleLocalIllusion && localName != null) {
			am2.items.renderers.RenderItemBoxOfIllusions.syncLocalModelToServer(localName, "");
		}
	}

	private void handleCloaking(byte[] remaining) {
		AMDataReader rdr = new AMDataReader(remaining, false);
		int duration = rdr.getInt();
		cloaking = duration;
	}

	private void handleDeafen(byte[] remaining) {
		AMDataReader rdr = new AMDataReader(remaining, false);
		int duration = rdr.getInt();
		deaf = duration;
	}

	public static int cloaking = 0;
	public static int deaf = 0;

	private void handleEnervatorUpdate(byte[] remaining){
		AMDataReader rdr = new AMDataReader(remaining, false);
		TileEntity te = Minecraft.getMinecraft().theWorld.getTileEntity(rdr.getInt(), rdr.getInt(), rdr.getInt());
		if (te == null || !(te instanceof TileEntityEntropicEnervator)) return;
		te.readFromNBT(rdr.getNBTTagCompound());
	}

	private void handleCasterUpdate(byte[] remaining){
		AMDataReader rdr = new AMDataReader(remaining, false);
		TileEntity te = Minecraft.getMinecraft().theWorld.getTileEntity(rdr.getInt(), rdr.getInt(), rdr.getInt());
		if (te == null || !(te instanceof TileEntityBlockCaster)) return;
		PowerNodeRegistry.For(Minecraft.getMinecraft().theWorld).setPower(((TileEntityBlockCaster)te), PowerTypes.LIGHT, rdr.getFloat());
		PowerNodeRegistry.For(Minecraft.getMinecraft().theWorld).setPower(((TileEntityBlockCaster)te), PowerTypes.NEUTRAL, rdr.getFloat());
		PowerNodeRegistry.For(Minecraft.getMinecraft().theWorld).setPower(((TileEntityBlockCaster)te), PowerTypes.DARK, rdr.getFloat());
	}

	private void handleObeliskData(byte[] remaining){
		AMDataReader rdr = new AMDataReader(remaining, false);
		TileEntity te = Minecraft.getMinecraft().theWorld.getTileEntity(rdr.getInt(), rdr.getInt(), rdr.getInt());
		if (te == null || !(te instanceof TileEntityObelisk)) return;
		((TileEntityObelisk)te).handlePacket(rdr.getRemainingBytes());
	}

	private void handleCalefactorData(byte[] remaining){
		AMDataReader rdr = new AMDataReader(remaining, false);
		TileEntity te = Minecraft.getMinecraft().theWorld.getTileEntity(rdr.getInt(), rdr.getInt(), rdr.getInt());
		if (te == null || !(te instanceof TileEntityCalefactor)) return;
		((TileEntityCalefactor)te).handlePacket(rdr.getRemainingBytes());
	}

	private void handleLecternData(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		TileEntity te = Minecraft.getMinecraft().theWorld.getTileEntity(rdr.getInt(), rdr.getInt(), rdr.getInt());
		if (te == null || !(te instanceof TileEntityLectern)) return;
		if (rdr.getBoolean())
			((TileEntityLectern)te).setStack(rdr.getItemStack());
		else
			((TileEntityLectern)te).setStack(null);
	}

	private void handleCraftingAltarData(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		TileEntity te = Minecraft.getMinecraft().theWorld.getTileEntity(rdr.getInt(), rdr.getInt(), rdr.getInt());
		if (te == null || !(te instanceof TileEntityCraftingAltar)) return;
		((TileEntityCraftingAltar)te).HandleUpdatePacket(rdr.getRemainingBytes());
	}

	private void handleCapabilityChange(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		int capability = rdr.getInt();
		boolean flag = rdr.getBoolean();

		switch (capability){
		case 1: //canfly
			Minecraft.getMinecraft().thePlayer.capabilities.allowFlying = flag;
			break;
		case 2: //isflying
			Minecraft.getMinecraft().thePlayer.capabilities.isFlying = flag;
			break;
		case 3: //goes on flying after a login or a dimension change, without the take-off beat
			Minecraft.getMinecraft().thePlayer.capabilities.isFlying = flag;
			if (flag) am2.spell.flight.FlightClient.resume(0, 0, 0);
			break;
		}
	}

	private void handleRcvPowerPaths(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		byte bite = rdr.getByte();
		NBTTagCompound compound = rdr.getNBTTagCompound();
		if (bite == 0){
			PowerNodeEntry pnd = PowerNodeRegistry.For(Minecraft.getMinecraft().theWorld).parseFromNBT(compound);
			AMCore.proxy.receivePowerPathVisuals(pnd.getNodePaths());
		}else if (bite == 1){
			int x = rdr.getInt();
			int y = rdr.getInt();
			int z = rdr.getInt();
			AMCore.proxy.setTrackedPowerCompound((NBTTagCompound)compound.copy());
			TileEntity te = Minecraft.getMinecraft().theWorld.getTileEntity(x, y, z);
			if (te != null && te instanceof IPowerNode)
				PowerNodeRegistry.For(Minecraft.getMinecraft().theWorld).setDataCompoundForNode((IPowerNode)te, compound);
		}
	}

	private void handleHecateDeath(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		double x = rdr.getDouble();
		double y = rdr.getDouble();
		double z = rdr.getDouble();

		World world = Minecraft.getMinecraft().theWorld;

		for (int i = 0; i < 10 * AMCore.config.getGFXLevel(); ++i){
			world.spawnParticle("flame", x, y + 1, z, world.rand.nextDouble() - 0.5, world.rand.nextDouble() - 0.5, world.rand.nextDouble() - 0.5);
		}
	}

	private void handleSpellApplyEffect(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		double x = rdr.getDouble();
		double y = rdr.getDouble();
		double z = rdr.getDouble();
		ItemStack spellStack = rdr.getBoolean() ? rdr.getItemStack() : null;
		if (spellStack == null)
			return;

		int casterID = rdr.getInt();
		int targetID = rdr.getInt();

		Entity caster = Minecraft.getMinecraft().theWorld.getEntityByID(casterID);
		Entity target = Minecraft.getMinecraft().theWorld.getEntityByID(targetID);

		if (caster == null || target == null || !(caster instanceof EntityLivingBase) || !(target instanceof EntityLivingBase))
			return;

		SpellHelper.instance.applyStackStage(spellStack, (EntityLivingBase)caster, (EntityLivingBase)target, x, y, z, 0, Minecraft.getMinecraft().theWorld, false, false, 0);
	}

	private static long lastStarSoundTime = 0;
	private static double lastStarSoundX = 0;
	private static double lastStarSoundZ = 0;

	private void handleStarFall(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		double x = rdr.getDouble();
		double y = rdr.getDouble();
		double z = rdr.getDouble();

		ItemStack spellStack = null;
		if (rdr.getBoolean())
			spellStack = rdr.getItemStack();

		int mergeCount = 1;
		try{
			mergeCount = rdr.getInt();
		}catch(Exception ignored){}

		if (Minecraft.getMinecraft().theWorld != null){
			EntitySpellEffect impact = new EntitySpellEffect(Minecraft.getMinecraft().theWorld);
			impact.setPosition(x, y, z);
			impact.setStarfallImpact(spellStack, mergeCount);
			Minecraft.getMinecraft().theWorld.spawnEntityInWorld(impact);

			long now = Minecraft.getMinecraft().theWorld.getTotalWorldTime();
			if (now != lastStarSoundTime || Math.abs(x - lastStarSoundX) > 14.0 || Math.abs(z - lastStarSoundZ) > 14.0){
				lastStarSoundTime = now;
				lastStarSoundX = x;
				lastStarSoundZ = z;
				float pitch = mergeCount >= 25 ? 0.60f : (mergeCount >= 10 ? 0.72f : (mergeCount >= 5 ? 0.85f : 1.0f));
				float volume = mergeCount >= 25 ? 3.8f : (mergeCount >= 10 ? 3.0f : 2.0f);
				Minecraft.getMinecraft().theWorld.playSound(x, y, z, "arsmagica2:spell.special.starfall", volume, pitch, false);
			}
		}
	}

	private static long lastExplosionSoundTime = 0;
	private static double lastExplosionSoundX = 0;
	private static double lastExplosionSoundZ = 0;

	private void handleManaShieldHit(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		int entityId = rdr.getInt();
		am2.client.shield.ManaShieldRenderer.onPacket(entityId, rdr.getByte(), rdr.getFloat(), rdr.getFloat(), rdr.getFloat());
	}

	private void handleLightningImpact(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		double x = rdr.getDouble();
		double y = rdr.getDouble();
		double z = rdr.getDouble();

		ItemStack spellStack = null;
		if (rdr.getBoolean())
			spellStack = rdr.getItemStack();

		int mergeCount = 1;
		try{
			mergeCount = rdr.getInt();
		}catch(Exception ignored){}

		double radius = 8.0;
		try{
			radius = rdr.getDouble();
		}catch(Exception ignored){}

		if (Minecraft.getMinecraft().theWorld != null){
			EntitySpellEffect impact = new EntitySpellEffect(Minecraft.getMinecraft().theWorld);
			impact.setPosition(x, y, z);
			impact.setLightningImpact(spellStack, mergeCount, radius);
			Minecraft.getMinecraft().theWorld.spawnEntityInWorld(impact);

			float pitch = mergeCount >= 30 ? 0.60f : (mergeCount >= 15 ? 0.75f : (mergeCount >= 5 ? 0.88f : 1.0f));
			float volume = mergeCount >= 30 ? 5.0f : (mergeCount >= 15 ? 3.5f : (mergeCount >= 5 ? 2.5f : 1.8f));
			Minecraft.getMinecraft().theWorld.playSound(x, y, z, "ambient.weather.thunder", volume, pitch, false);
		}
	}

	private static long lastOrbitalThunderMs = 0L;
	private static long lastOrbitalZapMs = 0L;
	private static long lastTornadoRoarMs = 0L;

	private void handleTornadoDebris(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		int entityId = rdr.getInt();
		double cx = rdr.getDouble();
		double cy = rdr.getDouble();
		double cz = rdr.getDouble();
		float radius = rdr.getFloat();
		int remainingTicks = rdr.getInt();
		int totalDuration = rdr.getInt();
		int customColor = rdr.getInt();
		byte element = rdr.getByte();
		byte fujitaTier = rdr.getByte();
		byte celestialMode = rdr.getByte();
		int count = rdr.getByte() & 0xFF;

		int[] blockIds = new int[count];
		int[] metas = new int[count];
		int[] bx = new int[count];
		int[] by = new int[count];
		int[] bz = new int[count];
		for (int i = 0; i < count; i++){
			blockIds[i] = rdr.getInt();
			metas[i] = rdr.getByte() & 0xFF;
			bx[i] = rdr.getInt();
			by[i] = rdr.getInt();
			bz[i] = rdr.getInt();
		}

		am2.client.vfx.TornadoVFX.handleTornadoPacket(
				entityId, cx, cy, cz, radius, remainingTicks, totalDuration, customColor, element, fujitaTier, celestialMode,
				blockIds, metas, bx, by, bz, count
		);

		Minecraft mc = Minecraft.getMinecraft();
		if (mc != null && mc.theWorld != null){
			long now = Minecraft.getSystemTime();
			if (now - lastTornadoRoarMs > 850L){
				lastTornadoRoarMs = now;
				float pitch = 0.52f + mc.theWorld.rand.nextFloat() * 0.16f;
				mc.theWorld.playSound(cx, cy + 4.0, cz, "ambient.weather.rain", 1.85f, pitch, false);
			}
			if (count > 0 && mc.theWorld.rand.nextFloat() < 0.45f){
				mc.theWorld.playSound(bx[0] + 0.5, by[0] + 0.5, bz[0] + 0.5, "dig.gravel", 0.65f, 0.72f + mc.theWorld.rand.nextFloat() * 0.25f, false);
			}
		}
	}

	private void handleOrbitalStormStrike(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		int stormId = rdr.getInt();
		double cx = rdr.getDouble();
		double cy = rdr.getDouble();
		double cz = rdr.getDouble();
		float radius = rdr.getFloat();
		int remainingTicks = rdr.getInt();
		int totalDuration = rdr.getInt();
		int customColor = rdr.getInt();
		boolean overcharged = rdr.getBoolean();
		int count = rdr.getByte() & 0xFF;

		double[] sx = new double[count];
		double[] sy = new double[count];
		double[] sz = new double[count];
		boolean[] hitMob = new boolean[count];
		for (int i = 0; i < count; i++){
			sx[i] = rdr.getFloat();
			sy[i] = rdr.getFloat();
			sz[i] = rdr.getFloat();
			hitMob[i] = rdr.getBoolean();
		}

		am2.client.vfx.OrbitalStormVFX.handleOrbitalStormPacket(stormId, cx, cy, cz, radius, remainingTicks, totalDuration, customColor, overcharged, sx, sy, sz, hitMob);

		Minecraft mc = Minecraft.getMinecraft();
		if (mc != null && mc.theWorld != null && count > 0){
			long now = Minecraft.getSystemTime();
			if (now - lastOrbitalThunderMs > 1100L){
				lastOrbitalThunderMs = now;
				float pitch = overcharged ? (0.60f + mc.theWorld.rand.nextFloat() * 0.25f) : (0.72f + mc.theWorld.rand.nextFloat() * 0.25f);
				mc.theWorld.playSound(cx, cy, cz, "ambient.weather.thunder", overcharged ? 2.8f : 1.9f, pitch, false);
			}
			if (now - lastOrbitalZapMs > 280L){
				lastOrbitalZapMs = now;
				double zX = sx[0], zY = sy[0], zZ = sz[0];
				float zapPitch = 0.85f + mc.theWorld.rand.nextFloat() * 0.35f;
				mc.theWorld.playSound(zX, zY, zZ, "arsmagica2:spell.cast.lightning", 1.2f, zapPitch, false);
			}
		}
	}

	private void handleExplosionImpact(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		double x = rdr.getDouble();
		double y = rdr.getDouble();
		double z = rdr.getDouble();

		ItemStack spellStack = null;
		if (rdr.getBoolean())
			spellStack = rdr.getItemStack();

		int mergeCount = 1;
		try{
			mergeCount = rdr.getInt();
		}catch(Exception ignored){}

		if (Minecraft.getMinecraft().theWorld != null){
			EntitySpellEffect impact = new EntitySpellEffect(Minecraft.getMinecraft().theWorld);
			impact.setPosition(x, y, z);
			impact.setExplosionImpact(spellStack, mergeCount);
			Minecraft.getMinecraft().theWorld.spawnEntityInWorld(impact);

			long now = Minecraft.getMinecraft().theWorld.getTotalWorldTime();
			if (now != lastExplosionSoundTime || Math.abs(x - lastExplosionSoundX) > 16.0 || Math.abs(z - lastExplosionSoundZ) > 16.0){
				lastExplosionSoundTime = now;
				lastExplosionSoundX = x;
				lastExplosionSoundZ = z;
				float pitch = mergeCount >= 25 ? 0.55f : (mergeCount >= 10 ? 0.70f : (mergeCount >= 5 ? 0.85f : 1.0f));
				float volume = mergeCount >= 25 ? 4.0f : (mergeCount >= 10 ? 3.0f : (mergeCount >= 5 ? 2.2f : 1.5f));
				Minecraft.getMinecraft().theWorld.playSound(x, y, z, "random.explode", volume, pitch, false);
			}
		}
	}

	private void handleAoEShockwave(byte[] data){
		if (AMCore.config.NoGFX()){
			return;
		}
		AMDataReader rdr = new AMDataReader(data, false);
		double x = rdr.getDouble();
		double y = rdr.getDouble();
		double z = rdr.getDouble();
		int side = rdr.getByte();
		float radius = rdr.getFloat();

		ItemStack spellStack = null;
		if (rdr.getBoolean())
			spellStack = rdr.getItemStack();

		World world = Minecraft.getMinecraft().theWorld;
		if (world == null){
			return;
		}
		@SuppressWarnings("unchecked")
		java.util.List<EntitySpellEffect> nearby = world.getEntitiesWithinAABB(
				EntitySpellEffect.class,
				net.minecraft.util.AxisAlignedBB.getBoundingBox(x - 1.5D, y - 1.5D, z - 1.5D, x + 1.5D, y + 1.5D, z + 1.5D)
		);
		for (int i = 0; i < nearby.size(); i++){
			EntitySpellEffect existing = nearby.get(i);
			if (!existing.isDead && existing.isAoEShockwave() && existing.ticksExisted < 5 && existing.getAoESide() == side){
				return;
			}
		}

		EntitySpellEffect impact = new EntitySpellEffect(world);
		impact.setPosition(x, y, z);
		impact.setAoEShockwave(spellStack, radius, side);
		world.spawnEntityInWorld(impact);
	}

	private void handleSyncWorldName(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		String worldName = rdr.getString();
		ClientTickHandler.worldName = worldName;
	}

	private void handleCompendiumUnlock(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		String s = rdr.getString();
		boolean category = rdr.getBoolean();
		if (category)
			ArcaneCompendium.instance.unlockCategory(s);
		else
			ArcaneCompendium.instance.unlockEntry(s);
	}

	private void handleSetMagicicansWorkbenchRecipe(EntityPlayer player){
		if (player.openContainer != null && player.openContainer instanceof ContainerMagiciansWorkbench){
			((ContainerMagiciansWorkbench)player.openContainer).updateCraftingMatrices();
			((ContainerMagiciansWorkbench)player.openContainer).onCraftMatrixChanged(((ContainerMagiciansWorkbench)player.openContainer).getWorkbench());
		}
	}

	private void handleNBTDump(EntityPlayer player){
		ItemStack stack = player.getCurrentEquippedItem();
		if (stack == null || !stack.hasTagCompound()) return;
		NBTTagCompound compound = stack.writeToNBT(new NBTTagCompound());

		String fileName = "NBTDump_" + System.currentTimeMillis() + ".dat";

		File file = new File(fileName);

		try{
			CompressedStreamTools.write(compound, file);
		}catch (IOException e){
			e.printStackTrace();
			player.addChatMessage(new ChatComponentText("An error occurred while attempting to write the NBT, check the console for more information."));
			return;
		}

		player.addChatMessage(new ChatComponentText("NBT Saved to " + file.getAbsolutePath()));
	}

	private void handlePlayerLoginData(byte[] data, EntityPlayer player){
		AMDataReader rdr = new AMDataReader(data, false);
		int skillTreeLock = rdr.getInt();
		AMCore.config.setSkillTreeSecondaryTierCap(skillTreeLock);
		int[] disabledSkills = rdr.getIntArray();
		double manaCap = rdr.getDouble();

		AMCore.config.setManaCap(manaCap);

		LogHelper.info("Received player login packet.");
		LogHelper.debug("Secondary tree cap: %d", skillTreeLock);
		LogHelper.debug("Disabled skills: %d", disabledSkills.length);
		LogHelper.debug("Mana cap: %.2f", manaCap);

		SkillTreeManager.instance.disableAllSkillsIn(disabledSkills);
	}

	private void handleEntityActionUpdate(byte[] data, EntityPlayer player){
		AMDataReader rdr = new AMDataReader(data, false);
		int entityID = rdr.getInt();
		int actionOrdinal = rdr.getInt();

		Entity ent = player.worldObj.getEntityByID(entityID);
		if (ent == null || ent.isDead || !(ent instanceof IArsMagicaBoss)) return;
		((IArsMagicaBoss)ent).setCurrentAction(BossActions.values()[actionOrdinal]);
	}

	private void openUICustomization(){
		Minecraft.getMinecraft().displayGuiScreen(new GuiHudCustomization());
	}

	private void handleSyncSpellKnowledge(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		byte sub = rdr.getByte();
		int entityID = rdr.getInt();

		EntityLivingBase ent = AMCore.proxy.getEntityByID(entityID);
		if (ent == null || !(ent instanceof EntityPlayer)) return;

		if (!SkillData.For((EntityPlayer)ent).handlePacketData(data)){
			LogHelper.error("Critical Error Handling Spell Knowledge Sync Packet!");
		}
	}

	private void handleSyncAffinity(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		int entityID = rdr.getInt();

		EntityLivingBase ent = AMCore.proxy.getEntityByID(entityID);
		if (ent == null || !(ent instanceof EntityPlayer)) return;

		if (!AffinityData.For(ent).handlePacketData(data)){
			LogHelper.error("Critical Error Handling Affinity Sync Packet!");
		}
	}

	private void handleSyncAir(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);

		int entityID = rdr.getInt();
		int air = rdr.getInt();

		EntityLivingBase ent = AMCore.proxy.getEntityByID(entityID);
		if (ent == null) return;

		ent.setAir(air);
	}

	private void handleRequestBetaParticles(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);

		int entityID = rdr.getInt();
		byte[] expropData = rdr.getRemainingBytes();

		EntityLivingBase ent = AMCore.proxy.getEntityByID(entityID);
		if (ent == null) return;

		ExtendedProperties.For(ent).readAuraData(expropData);
	}

	private void handleKeystoneGuiOpen(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		int x = rdr.getInt();
		int y = rdr.getInt();
		int z = rdr.getInt();

		EntityPlayer player = Minecraft.getMinecraft().thePlayer;

		FMLNetworkHandler.openGui(player, AMCore.instance, ArsMagicaGuiIdList.GUI_KEYSTONE_CHEST, Minecraft.getMinecraft().theWorld, x, y, z);
	}

	private void handlePotionReplace(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		int id = rdr.getInt();
		int duration = rdr.getInt();
		int amplifier = rdr.getInt();

		EntityPlayer localPlayer = Minecraft.getMinecraft().thePlayer;

		PotionEffect pe = BuffList.buffEffectFromPotionID(id, duration, amplifier);
		if (pe != null){
			localPlayer.removePotionEffect(id);
			localPlayer.addPotionEffect(pe);
		}
	}

	private void handleSyncBetaParticles(byte[] data){
		EntityPlayer localPlayer = Minecraft.getMinecraft().thePlayer;
		if (!AMCore.proxy.playerTracker.hasAA(localPlayer))
			return;

		ExtendedProperties e = ExtendedProperties.For(localPlayer);

		AMDataWriter writer = new AMDataWriter();
		writer.add(e.getAuraIndex());
		writer.add(e.getAuraBehaviour());
		writer.add(e.getAuraScale());
		writer.add(e.getAuraAlpha());
		writer.add(e.getAuraColorRandomize());
		writer.add(e.getAuraColorDefault());
		writer.add(e.getAuraColor());
		writer.add(e.getAuraDelay());
		writer.add(e.getAuraQuantity());
		writer.add(e.getAuraSpeed());

		AMNetHandler.INSTANCE.sendPacketToServer(AMPacketIDs.SYNC_BETA_PARTICLES, writer.generate());
	}

	private void handleSyncProps(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		int entityID = rdr.getInt();

		EntityLivingBase ent = AMCore.proxy.getEntityByID(entityID);
		if (ent == null) return;

		if (!ExtendedProperties.For(ent).handleDataPacket(data)){
			LogHelper.error("Critical Error Handling Sync Packet!");
		}
	}

	private void handleRemoveBuffEffect(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		int buffID = rdr.getInt();
		EntityClientPlayerMP localPlayer = Minecraft.getMinecraft().thePlayer;
		if (buffID == BuffList.temporalAnchor.id){
			localPlayer.prevTimeInPortal = 1f;
			localPlayer.timeInPortal = 1f;
		}else if (buffID == BuffList.flight.id || buffID == BuffList.levitation.id){
			localPlayer.capabilities.allowFlying = false;
			localPlayer.capabilities.isFlying = false;
			localPlayer.fallDistance = 0f;
		}
		localPlayer.removePotionEffect(buffID);
	}

	private void handleFlashArmor(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		AMGuiHelper.instance.blackoutArmorPiece(rdr.getInt(), rdr.getInt());
	}

	private void handleVelocityAdd(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		int entityID = rdr.getInt();
		double velX = rdr.getDouble();
		double velY = rdr.getDouble();
		double velZ = rdr.getDouble();

		Entity ent = AMCore.proxy.getEntityByID(entityID);
		EntityLivingBase localPlayer = Minecraft.getMinecraft().thePlayer;
		//this is only really required for the local player, as other entities seem to work across the network.
		if (ent.getEntityId() != localPlayer.getEntityId()){
			return;
		}
		if (localPlayer.motionY > 0) return;

		localPlayer.addVelocity(velX, velY, velZ);
	}

	private void handleMagicLevelUpResponse(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		boolean success = rdr.getBoolean();
		int newXPLevel = rdr.getInt();
		if (success){
			EntityPlayer player = Minecraft.getMinecraft().thePlayer;
			player.experienceLevel = newXPLevel;
			ExtendedProperties.For(player).setMagicLevelWithMana(ExtendedProperties.For(player).getMagicLevel() + 1);
		}
	}

	private void handleSpellCast(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		World world = Minecraft.getMinecraft().theWorld;

		ItemStack stack = rdr.getItemStack();
		int casterID = rdr.getInt();
		int targetID = -1;
		if (rdr.getBoolean())
			targetID = rdr.getInt();
		double x = rdr.getDouble();
		double y = rdr.getDouble();
		double z = rdr.getDouble();
		int side = rdr.getInt();
		int ticksUsed = rdr.getInt();

		Entity caster = world.getEntityByID(casterID);

		if (caster == null || !(caster instanceof EntityLivingBase))
			return;

		Entity target = null;

		if (targetID != -1){
			target = world.getEntityByID(targetID);

			if (target == null || !(target instanceof EntityLivingBase))
				return;
		}

		SpellHelper.instance.applyStackStage(stack, (EntityLivingBase)caster, (EntityLivingBase)target, x, y, z, side, world, false, false, ticksUsed);
	}

	private void handleDummyDamagePopup(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		double x = rdr.getDouble();
		double y = rdr.getDouble();
		double z = rdr.getDouble();
		float damage = rdr.getFloat();
		String damageType = rdr.getString();
		World world = Minecraft.getMinecraft().theWorld;
		if (world == null) return;
		am2.entities.renderers.RenderArcaneTargetDummy.spawnDamagePopup(x, y, z, damage, damageType);
		int count = Math.min(8, Math.max(2, (int) Math.ceil(damage / 12.0f)));
		for (int i = 0; i < count; i++){
			double ox = (world.rand.nextDouble() - 0.5) * 0.55;
			double oy = world.rand.nextDouble() * 0.35;
			double oz = (world.rand.nextDouble() - 0.5) * 0.55;
			AMParticle p = (AMParticle) AMCore.proxy.particleManager.spawn(world, "arcane", x + ox, y + oy, z + oz);
			if (p != null){
				p.AddParticleController(new ParticleFloatUpward(p, 0.04f, 0.04f, 1, false));
				p.setIgnoreMaxAge(false);
				p.setMaxAge(12 + world.rand.nextInt(8));
				p.setParticleScale(0.18f + Math.min(0.22f, damage * 0.004f));
				if ("magic".equalsIgnoreCase(damageType) || "indirectMagic".equalsIgnoreCase(damageType)){
					p.setRGBColorF(0.45f, 0.85f, 1.0f);
				} else if (damage >= 40.0f){
					p.setRGBColorF(1.0f, 0.80f, 0.25f);
				} else {
					p.setRGBColorF(0.85f, 0.45f, 1.0f);
				}
			}
		}
	}

	private void handleAstralCompassCatalogSync(byte[] data){
		AMDataReader rdr = new AMDataReader(data, false);
		int count = Math.max(0, Math.min(256, rdr.getInt()));
		java.util.List<am2.compass.StructureTargetInfo> list = new java.util.ArrayList<am2.compass.StructureTargetInfo>(count);
		for (int i = 0; i < count; i++){
			String id = rdr.getString();
			String rawName = rdr.getString();
			String category = rdr.getString();
			int prefDim = rdr.getInt();
			boolean dimRestricted = rdr.getBoolean();
			int glyph = rdr.getInt();
			list.add(new am2.compass.StructureTargetInfo(id, rawName, category, prefDim, dimRestricted, glyph));
		}
		am2.items.ItemAstralCompass.setClientCatalog(list);
        am2.items.ItemAstralCompass.setClientSearchProtocol(0);
		try {
            if(rdr.dataStream.available() >= 10 && rdr.dataStream.readInt() == 0x414d3244) {
                int dimension = rdr.dataStream.readInt(); String name = rdr.dataStream.readUTF();
                if(name.length() <= 128) am2.compass.client.AstralCompassPreferences.acceptDimensionNames(java.util.Collections.singletonMap(dimension, name));
                am2.items.ItemAstralCompass.setClientSearchProtocol(1);
                if(rdr.dataStream.available()>=4&&rdr.dataStream.readInt()>=2)am2.items.ItemAstralCompass.setClientSearchProtocol(2);
                if(rdr.dataStream.available()>=4) {
                    am2.compass.AstralDimensionMetadata.Decoded dimensions=am2.compass.AstralDimensionMetadata.read(rdr.dataStream,list);
                    am2.compass.client.AstralCompassPreferences.acceptDimensionNames(dimensions.names);
                    am2.items.ItemAstralCompass.setClientCatalog(dimensions.catalog);
                }
            }
        } catch(java.io.IOException ignored) { /* Catalog remains usable with legacy servers. */ }
	}

	public WorldServer[] getWorldServers(){
		return FMLServerHandler.instance().getServer().worldServers;
	}

	public EntityLivingBase getEntityByID(int entityID){
		return AMCore.proxy.getEntityByID(entityID);
	}
}

package am2.spell;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

import cpw.mods.fml.common.FMLLog;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * Optional FTB Chunks support for effects that move or hurt entities without firing an event the claim mod
 * listens to. Reached by reflection: AM2 neither compiles against nor requires FTB Chunks.
 *
 * The query is the claim's block edit permission, which has no side effects (no chat warning, no access log).
 */
public final class ClaimGuard {
	private static boolean looked;
	private static Api api;

	private ClaimGuard(){
	}

	/**
	 * True when {@code target} stands in a claimed chunk where {@code actor} may not edit blocks.
	 * An offline player ({@code actor} null or not a server player) is allowed in no claim.
	 */
	public static boolean isForeignClaim(Entity target, EntityPlayer actor){
		if (target == null || target.worldObj == null || target.worldObj.isRemote || target == actor) return false;
		Api found = api();
		if (found == null) return false;
		try {
			return found.isForeign(target.worldObj, MathHelper.floor_double(target.posX), MathHelper.floor_double(target.posY),
					MathHelper.floor_double(target.posZ), actor instanceof EntityPlayerMP ? (EntityPlayerMP)actor : null);
		} catch (Exception e){
			api = null;
			FMLLog.warning("[AM2] FTB Chunks claim query failed, entity claim protection disabled: %s", e);
			return false;
		}
	}

	/** Same question for a block position. False when FTB Chunks is absent. */
	public static boolean isForeignClaim(World world, int x, int y, int z, EntityPlayer actor){
		if (world == null || world.isRemote) return false;
		Api found = api();
		if (found == null) return false;
		try {
			return found.isForeign(world, x, y, z, actor instanceof EntityPlayerMP ? (EntityPlayerMP)actor : null);
		} catch (Exception e){
			api = null;
			FMLLog.warning("[AM2] FTB Chunks claim query failed, claim protection disabled: %s", e);
			return false;
		}
	}

	private static Api api(){
		if (!looked){
			looked = true;
			try {
				Class.forName("dev.ftb.mods.ftbchunks.api.FTBChunksAPI");
			} catch (ClassNotFoundException e){
				return null;
			}
			try {
				api = new Api();
			} catch (Exception e){
				FMLLog.warning("[AM2] Unsupported FTB Chunks version, entity claim protection disabled: %s", e);
			}
		}
		return api;
	}

	private static final class Api {
		private final Method api, isManagerLoaded, getManager, getChunk, getBypass, getTeamData, canPlayerUse, disabledGet;
		private final Constructor<?> blockPos, chunkDimPos;
		private final Object blockEdit, disabled;

		Api() throws Exception {
			Class<?> root = Class.forName("dev.ftb.mods.ftbchunks.api.FTBChunksAPI");
			Class<?> access = Class.forName("dev.ftb.mods.ftbchunks.api.FTBChunksAPI$API");
			Class<?> manager = Class.forName("dev.ftb.mods.ftbchunks.api.ClaimedChunkManager");
			Class<?> chunk = Class.forName("dev.ftb.mods.ftbchunks.api.ClaimedChunk");
			Class<?> team = Class.forName("dev.ftb.mods.ftbchunks.api.ChunkTeamData");
			Class<?> pos = Class.forName("dev.ftb.mods.ftblibrary.modern.core.BlockPos");
			Class<?> dimPos = Class.forName("dev.ftb.mods.ftblibrary.math.ChunkDimPos");
			this.api = root.getMethod("api");
			this.isManagerLoaded = access.getMethod("isManagerLoaded");
			this.getManager = access.getMethod("getManager");
			this.getChunk = manager.getMethod("getChunk", dimPos);
			this.getBypass = manager.getMethod("getBypassProtection", java.util.UUID.class);
			this.getTeamData = chunk.getMethod("getTeamData");
			this.canPlayerUse = named(team, "canPlayerUse");
			this.blockPos = pos.getConstructor(int.class, int.class, int.class);
			this.chunkDimPos = dimPos.getConstructor(World.class, pos);
			this.blockEdit = Class.forName("dev.ftb.mods.ftbchunks.api.FTBChunksProperties").getField("BLOCK_EDIT_MODE").get(null);
			this.disabled = Class.forName("dev.ftb.mods.ftbchunks.config.FTBChunksWorldConfig").getField("DISABLE_PROTECTION").get(null);
			this.disabledGet = this.disabled.getClass().getMethod("get");
		}

		private static Method named(Class<?> owner, String name) throws NoSuchMethodException {
			for (Method method : owner.getMethods())
				if (method.getName().equals(name) && method.getParameterTypes().length == 2) return method;
			throw new NoSuchMethodException(owner.getName() + "." + name);
		}

		boolean isForeign(World world, int x, int y, int z, EntityPlayerMP actor) throws Exception {
			Object access = api.invoke(null);
			if (access == null || !(Boolean)isManagerLoaded.invoke(access) || (Boolean)disabledGet.invoke(disabled)) return false;
			Object manager = getManager.invoke(access);
			Object chunk = getChunk.invoke(manager, chunkDimPos.newInstance(world, blockPos.newInstance(x, y, z)));
			if (chunk == null) return false;
			if (actor == null) return true;
			if ((Boolean)getBypass.invoke(manager, actor.getUniqueID())) return false;
			return !(Boolean)canPlayerUse.invoke(getTeamData.invoke(chunk), actor, blockEdit);
		}
	}
}

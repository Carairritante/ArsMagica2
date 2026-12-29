package am2.entities.dryad;

import am2.entities.EntityDryad;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.block.BlockSapling;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.world.BlockEvent;

import java.util.List;

/** Dryads see who fells a tree and who plants one, most of all around their own tree. Also keeps the blessed fields growing. */
public final class DryadEvents {

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void onBreak(BlockEvent.BreakEvent event){
		EntityPlayer player = event.getPlayer();
		if (event.world.isRemote || player == null || player instanceof FakePlayer) return;
		if (event.block.isWood(event.world, event.x, event.y, event.z)){
			List<EntityDryad> all = near(event.world, event.x, event.y, event.z);
			boolean guarded = false;
			for (EntityDryad dryad : all) guarded |= dryad.guards(event.x, event.z);
			for (EntityDryad dryad : all){
				// one who works for a friend knows that he needs wood
				if (dryad.friend() == player) continue;
				if (guarded && dryad.guards(event.x, event.z)) dryad.warn(player);
				dryad.change(player, guarded ? DryadMood.FELLED_GUARDED : DryadMood.FELLED);
			}
		}else if (event.block instanceof BlockSapling) for (EntityDryad dryad : near(event.world, event.x, event.y, event.z)){
			dryad.change(player, -DryadMood.PLANTED);
			dryad.wish().planted(player, -1);
		}
	}

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void onPlace(BlockEvent.PlaceEvent event){
		if (event.world.isRemote || !(event.placedBlock instanceof BlockSapling) || event.player == null || event.player instanceof FakePlayer) return;
		for (EntityDryad dryad : near(event.world, event.x, event.y, event.z)){
			dryad.change(event.player, DryadMood.PLANTED);
			dryad.wish().planted(event.player, 1);
			// who plants on her land has her blessing
			if (dryad.guards(event.x, event.z) && dryad.moodTo(event.player) != DryadMood.HOSTILE) dryad.blessSoon();
		}
	}

	@SuppressWarnings("unchecked")
	private static List<EntityDryad> near(World world, int x, int y, int z){
		return (List<EntityDryad>)world.getEntitiesWithinAABB(EntityDryad.class, AxisAlignedBB.getBoundingBox(x - EntityDryad.LAND, y - 16, z - EntityDryad.LAND, x + EntityDryad.LAND + 1, y + 12, z + EntityDryad.LAND + 1));
	}

	@SubscribeEvent
	public void onWorldTick(TickEvent.WorldTickEvent event){
		if (event.phase == TickEvent.Phase.END && event.world instanceof WorldServer) BlessedLands.of(event.world).tick((WorldServer)event.world);
	}
}

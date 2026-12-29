package am2.entities.dryad;

import am2.entities.EntityDryad;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.block.BlockSapling;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.world.BlockEvent;

import java.util.List;

/** Dryads see who fells a tree and who plants one. */
public final class DryadEvents {

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void onBreak(BlockEvent.BreakEvent event){
		if (!event.world.isRemote && event.block.isWood(event.world, event.x, event.y, event.z)) seen(event.world, event.x, event.y, event.z, event.getPlayer(), DryadMood.FELLED);
	}

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void onPlace(BlockEvent.PlaceEvent event){
		if (!event.world.isRemote && event.placedBlock instanceof BlockSapling) seen(event.world, event.x, event.y, event.z, event.player, DryadMood.PLANTED);
	}

	@SuppressWarnings("unchecked")
	private static void seen(World world, int x, int y, int z, EntityPlayer player, int change){
		if (player == null || player instanceof FakePlayer) return;
		for (EntityDryad dryad : (List<EntityDryad>)world.getEntitiesWithinAABB(EntityDryad.class, AxisAlignedBB.getBoundingBox(x - 12, y - 12, z - 12, x + 13, y + 9, z + 13))){
			// one who works for a friend knows that he needs wood
			if (change < 0 && dryad.friend() == player) continue;
			dryad.change(player, change);
		}
	}
}

package am2.bosses.orathion;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.event.entity.EntityEvent;

/** The game freezes an entity whose neighbouring chunks are not loaded; at the edge of view that is Orathion. */
public class OrathionEvents {
	@SubscribeEvent
	public void onCanUpdate(EntityEvent.CanUpdate event) {
		if (event.entity instanceof EntityOrathion) event.canUpdate = true;
	}
}

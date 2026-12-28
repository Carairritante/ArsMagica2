package am2.client.arsenal;

import am2.network.AMDataReader;
import am2.spell.arsenal.ArsenalRules;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.StatCollector;
import net.minecraftforge.client.event.RenderGameOverlayEvent;

import java.util.Locale;

/** The Arsenal of Kings on the caster's screen: a bar that fills over the 8 seconds. */
public final class ArsenalClient {
	private static boolean active, infinite;
	private static int ticks, needed, swords;
	/** Ticks left in which the caster may still aim the giant sword with a look. */
	private static int steering;

	/** ARSENAL packet: what the server says about the channel. */
	public static void onPacket(AMDataReader data){
		byte kind = data.getByte();
		int length = data.getInt();
		int count = data.getInt();
		boolean withInfinity = data.getBoolean();
		Minecraft mc = Minecraft.getMinecraft();
		if (kind == 0){
			active = true;
			ticks = 0;
			needed = Math.max(1, length);
			swords = count;
			infinite = withInfinity;
			return;
		}
		active = false;
		steering = kind == 3 ? length : 0;
		// the server ended the channel: the item stops being held here too
		if ((kind == 1 || kind == 3) && mc.thePlayer != null) mc.thePlayer.clearItemInUse();
	}

	@SubscribeEvent
	public void tick(TickEvent.ClientTickEvent event){
		Minecraft mc = Minecraft.getMinecraft();
		if (event.phase == TickEvent.Phase.START){
			// the jump of the channel: the player's own game moves it before it moves itself
			ArsenalLiftClient.tick(mc);
			if (mc.theWorld == null) ArsenalLiftClient.clear();
			return;
		}
		if (steering > 0 && !mc.isGamePaused()) steering--;
		if (!active) return;
		if (mc.thePlayer == null || mc.thePlayer.getItemInUse() == null){
			active = false;
			return;
		}
		if (ticks < needed) ticks++;
	}

	/** A dark band behind a line of text: there are hundreds of lights behind it. */
	private static void back(ScaledResolution screen, FontRenderer font, String text, int top){
		int half = font.getStringWidth(text) / 2 + 3, middle = screen.getScaledWidth() / 2;
		Gui.drawRect(middle - half, top - 2, middle + half, top + 9, 0xA0100818);
	}

	@SubscribeEvent
	public void overlay(RenderGameOverlayEvent.Post event){
		if (!active && steering <= 0 || event.type != RenderGameOverlayEvent.ElementType.ALL) return;
		Minecraft mc = Minecraft.getMinecraft();
		FontRenderer font = mc.fontRenderer;
		ScaledResolution screen = event.resolution;
		if (!active){
			String hint = StatCollector.translateToLocal("am2.arsenal.hudSteer");
			back(screen, font, hint, screen.getScaledHeight() - 90);
			font.drawStringWithShadow(hint, screen.getScaledWidth() / 2 - font.getStringWidth(hint) / 2, screen.getScaledHeight() - 90, 0xFFD890);
			return;
		}
		int width = 182, height = 12;
		int left = screen.getScaledWidth() / 2 - width / 2, top = screen.getScaledHeight() - 78;
		float done = Math.min(1.0F, ticks / (float)needed);
		Gui.drawRect(left - 2, top - 2, left + width + 2, top + height + 2, 0xE0FFC850);
		Gui.drawRect(left - 1, top - 1, left + width + 1, top + height + 1, 0xF0120C1E);
		int fill = ticks >= needed && (Minecraft.getMinecraft().thePlayer.ticksExisted / 5) % 2 == 0 ? 0xFFFFD870 : 0xFFFFB428;
		Gui.drawRect(left, top, left + (int)(width * done), top + height, fill);
		Gui.drawRect(left, top, left + (int)(width * done), top + 3, 0xFFFFE8A0);
		// from this mark on, letting go casts the quick rain
		int mark = left + width * ArsenalRules.QUICK_TICKS / needed;
		if (!infinite) Gui.drawRect(mark, top - 1, mark + 1, top + height + 1, 0xFFFFFFFF);
		String seconds = String.format(Locale.ROOT, "%.1f", ArsenalRules.seconds(ticks));
		String total = String.format(Locale.ROOT, "%d", needed / 20);
		boolean ready = ticks >= needed;
		String line = ready ? StatCollector.translateToLocal("am2.arsenal.hudRelease")
				: !infinite && ticks >= ArsenalRules.QUICK_TICKS
				? StatCollector.translateToLocalFormatted("am2.arsenal.hudQuick", seconds, total, (int)Math.round(ArsenalRules.power(ticks) * 100.0D))
				: StatCollector.translateToLocalFormatted("am2.arsenal.hud", seconds, total);
		back(screen, font, line, top - 12);
		font.drawStringWithShadow(line, screen.getScaledWidth() / 2 - font.getStringWidth(line) / 2, top - 12, 0xFFF2D8);
		String below = StatCollector.translateToLocalFormatted(infinite ? "am2.arsenal.hudInfinity" : "am2.arsenal.hudSwords", swords);
		back(screen, font, below, top + height + 5);
		font.drawStringWithShadow(below, screen.getScaledWidth() / 2 - font.getStringWidth(below) / 2, top + height + 5, infinite ? 0x7FF0FF : 0xE8D8B0);
	}
}

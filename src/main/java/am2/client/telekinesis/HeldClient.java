package am2.client.telekinesis;

import am2.network.AMDataReader;
import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import am2.spell.flight.FlightClient;
import am2.spell.telekinesis.ArcaneHand;
import am2.spell.telekinesis.HandRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.StatCollector;
import org.lwjgl.opengl.GL11;

/**
 * Being held by someone's Arcane Hand: this game moves its own player towards where the hand wants them
 * (TK_HELD from the server), counts the jump presses that break free, and says so on the screen.
 */
public final class HeldClient {
	/** Ticks without hearing from the server before the hold is taken as over. */
	private static final int SILENCE = 12;

	private static boolean held, wasFlying, jumpWasDown;
	private static int silent, casterId, struggles, presses, ticksLeft, colour;
	private static double[] goal;

	private HeldClient(){}

	public static boolean isHeld(){
		return held;
	}

	/** TK_HELD packet. */
	public static void onState(AMDataReader data){
		Minecraft mc = Minecraft.getMinecraft();
		if (!data.getBoolean()){
			end(mc, data.getBoolean());
			return;
		}
		casterId = data.getInt();
		goal = new double[]{data.getFloat(), data.getFloat(), data.getFloat()};
		struggles = data.getInt();
		ticksLeft = data.getInt();
		colour = data.getInt();
		silent = 0;
		if (!held){
			held = true;
			presses = 0;
			jumpWasDown = true;
			EntityClientPlayerMP player = mc.thePlayer;
			wasFlying = player != null && player.capabilities.isFlying;
		}
	}

	/** At the start of a client tick, before the player moves. */
	static void tick(Minecraft mc){
		if (!held) return;
		EntityClientPlayerMP player = mc.thePlayer;
		if (player == null || mc.theWorld == null || player.isDead || ++silent > SILENCE){
			end(mc, false);
			return;
		}
		// flight (creative-like or the AM2 spell) lets go of the body while the hand has it
		if (player.capabilities.isFlying){
			player.capabilities.isFlying = false;
			player.sendPlayerAbilities();
		}
		AxisAlignedBB box = player.boundingBox;
		double[] centre = {(box.minX + box.maxX) / 2, (box.minY + box.maxY) / 2, (box.minZ + box.maxZ) / 2};
		double[] motion = HandRules.pull(centre, goal, new double[]{player.motionX, player.motionY, player.motionZ},
				HandRules.volume(player.width, player.height));
		player.motionX = motion[0];
		player.motionY = motion[1];
		player.motionZ = motion[2];
		player.fallDistance = 0;
		boolean jump = mc.gameSettings.keyBindJump.getIsKeyPressed();
		if (jump && !jumpWasDown && mc.currentScreen == null){
			presses++;
			AMNetHandler.INSTANCE.sendPacketToServer(AMPacketIDs.TK_ACTION, new AMDataWriter().add(ArcaneHand.STRUGGLE).add(0).generate());
		}
		jumpWasDown = jump;
		if (ticksLeft > 0) ticksLeft--;
	}

	private static void end(Minecraft mc, boolean thrown){
		if (!held) return;
		held = false;
		EntityClientPlayerMP player = mc.thePlayer;
		// let go softly, someone who was flying flies on; thrown, they fall until they take off again
		if (!thrown && wasFlying && player != null && player.capabilities.allowFlying && !player.capabilities.isFlying){
			player.capabilities.isFlying = true;
			player.sendPlayerAbilities();
			FlightClient.resume(player.motionX, player.motionY, player.motionZ);
		}
	}

	/** The notice on the screen: a glow at the edges, who holds, how to break free and how long is left. */
	static void overlay(Minecraft mc, ScaledResolution screen){
		if (!held) return;
		int w = screen.getScaledWidth(), h = screen.getScaledHeight();
		double t = HandAura.now();
		float r = ((colour >> 16) & 255) / 255F, g = ((colour >> 8) & 255) / 255F, b = (colour & 255) / 255F;
		GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_DEPTH_BUFFER_BIT);
		try {
			GL11.glDisable(GL11.GL_DEPTH_TEST);
			GL11.glDepthMask(false);
			GL11.glDisable(GL11.GL_TEXTURE_2D);
			GL11.glDisable(GL11.GL_ALPHA_TEST);
			GL11.glEnable(GL11.GL_BLEND);
			OpenGlHelper.glBlendFunc(770, 771, 1, 0);
			GL11.glShadeModel(GL11.GL_SMOOTH);
			float edge = (float)(0.42D + 0.10D * Math.sin(t * 5.0D));
			double deep = h * 0.22D;
			Tessellator tess = Tessellator.instance;
			tess.startDrawingQuads();
			fade(tess, r, g, b, edge, 0, 0, w, 0, w - deep, deep, deep, deep);
			fade(tess, r, g, b, edge, w, h, 0, h, deep, h - deep, w - deep, h - deep);
			fade(tess, r, g, b, edge, 0, h, 0, 0, deep, deep, deep, h - deep);
			fade(tess, r, g, b, edge, w, 0, w, h, w - deep, h - deep, w - deep, deep);
			tess.draw();
			// the escape: one mark for each press needed
			int marks = HandRules.STRUGGLES, done = Math.min(marks, Math.max(struggles, presses));
			int size = 10, gap = 4, left = w / 2 - (marks * size + (marks - 1) * gap) / 2, top = h / 2 + 46;
			tess.startDrawingQuads();
			for (int i = 0; i < marks; i++){
				boolean full = i < done;
				rect(tess, left + i * (size + gap) - 1, top - 1, size + 2, 5 + 2, 0, 0, 0, 0.55F);
				rect(tess, left + i * (size + gap), top, size, 5, full ? 1.0F : r * 0.35F, full ? 1.0F : g * 0.35F, full ? 1.0F : b * 0.35F, 0.95F);
			}
			double share = Math.min(1.0D, ticksLeft / (double)HandRules.PLAYER_MAX_TICKS);
			int span = marks * size + (marks - 1) * gap;
			rect(tess, left, top + 10, span, 2, 0, 0, 0, 0.55F);
			rect(tess, left, top + 10, span * share, 2, r, g, b, 0.95F);
			tess.draw();
		} finally {
			GL11.glShadeModel(GL11.GL_FLAT);
			GL11.glDepthMask(true);
			GL11.glPopAttrib();
			GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
		}
		Entity caster = mc.theWorld.getEntityByID(casterId);
		String title = caster == null ? StatCollector.translateToLocal("am2.telekinesis.heldUnknown")
				: StatCollector.translateToLocalFormatted("am2.telekinesis.held", caster.getCommandSenderName());
		String key = GameSettings.getKeyDisplayString(mc.gameSettings.keyBindJump.getKeyCode());
		String how = StatCollector.translateToLocalFormatted("am2.telekinesis.escape", key);
		FontRenderer font = mc.fontRenderer;
		font.drawStringWithShadow(title, w / 2 - font.getStringWidth(title) / 2, h / 2 + 22, 0xFFFFFF);
		font.drawStringWithShadow(how, w / 2 - font.getStringWidth(how) / 2, h / 2 + 33, 0xFFE9A0);
		GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
	}

	/** A band from an edge of the screen (coloured) to an inner line (clear). */
	private static void fade(Tessellator tess, float r, float g, float b, float a, double x1, double y1, double x2, double y2,
			double x3, double y3, double x4, double y4){
		tess.setColorRGBA_F(r, g, b, a);
		tess.addVertex(x1, y1, 0);
		tess.setColorRGBA_F(r, g, b, 0);
		tess.addVertex(x4, y4, 0);
		tess.addVertex(x3, y3, 0);
		tess.setColorRGBA_F(r, g, b, a);
		tess.addVertex(x2, y2, 0);
	}

	private static void rect(Tessellator tess, double x, double y, double width, double height, float r, float g, float b, float a){
		tess.setColorRGBA_F(r, g, b, a);
		tess.addVertex(x, y + height, 0);
		tess.addVertex(x + width, y + height, 0);
		tess.addVertex(x + width, y, 0);
		tess.addVertex(x, y, 0);
	}

	static void clear(){
		held = false;
	}
}

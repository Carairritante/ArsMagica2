package am2.client.telekinesis;

import am2.cinematics.client.ColossusPose;
import am2.cinematics.client.GoldenPose;
import am2.cinematics.scene.Pose;
import am2.AMCore;
import am2.AMKeyBindings;
import am2.api.spell.ItemSpellBase;
import am2.entities.EntityHeldBlock;
import am2.items.ItemSpellBook;
import am2.items.ItemSpellStaff;
import am2.network.AMDataReader;
import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import am2.spell.SpellUtils;
import am2.spell.telekinesis.ArcaneHand;
import am2.spell.telekinesis.Bodies;
import am2.spell.telekinesis.ColossusRules;
import am2.spell.telekinesis.HandRules;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.StatCollector;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * The Arcane Hand on the client: which casters are holding what (TK_HAND), the throw (attack while using the
 * spell) and the wheel, held things following the aim smoothly, the casters' raised arms, and when to draw the
 * aura ({@link HandAura}) and the notice of being held ({@link HeldClient}).
 */
public final class HandClient {
	/** A hand not heard of for this long is gone (the server repeats it every second). */
	private static final int FORGET_TICKS = 50;

	private static final class Hand {
		double distance;
		int colour;
		int[] targets;
		int silent;
		boolean colossus;
		int age, release = -1, action;
		double mass;
		float pitch;
		/** The Colossus Hand: the order it carries out, the age it began at, the ground it strikes and how worn it is. */
		byte phase;
		int phaseFrom;
		double[] ground;
		double strain;
		boolean strong;
		final ColossusView view = new ColossusView();
		final double born = HandAura.now();
		HandHum hum;
	}

	private static final Map<Integer, Hand> HANDS = new HashMap<Integer, Hand>();
	private static final Map<Integer, Hand> RELEASING = new HashMap<Integer, Hand>();

	public static boolean colossusPose(EntityPlayer player, float partial, Pose.Key pose){
		synchronized (HANDS){
			int id = player.getEntityId();
			Hand hand = HANDS.get(id);
			if (hand == null) hand = RELEASING.get(id);
			if (hand == null || !hand.colossus) return false;
			double time = hand.age + (double)partial;
			double pitch = hand.release < 0 ? player.prevRotationPitch + (player.rotationPitch - player.prevRotationPitch) * partial : hand.pitch;
			GoldenPose.colossus(pose, time, hand.release < 0 ? -1 : time - hand.release, hand.mass, pitch, hand.action);
			// a throw leaves the drawn back arm behind in a moment
			ColossusPose.order(pose, hand.phase, time - hand.phaseFrom, pitch, hand.release < 0 ? 1 : 1 - (time - hand.release) / 2.5D);
			return pose.weight > .001;
		}
	}

	private boolean attackWasDown = true, tearWasDown = true;
	private static boolean drawFailed;
	private static final int HINTS = 5, HINT_TICKS = 90;
	private boolean hinting;
	private int hints;

	/** TK_FX packet. */
	public static void onEffect(AMDataReader data){
		HandImpacts.onPacket(data);
	}

	/** TK_HAND packet. */
	public static void onState(AMDataReader data){
		int caster = data.getInt();
		boolean holding = data.getBoolean();
		double distance = data.getFloat();
		int colour = data.getInt();
		int count = Math.max(0, Math.min(HandRules.COLOSSUS_MAX, data.getInt()));
		int[] targets = new int[count];
		for (int i = 0; i < count; i++) targets[i] = data.getInt();
		int gesture = data.remaining() > 0 ? data.getByte() : -1;
		byte phase = 0;
		int since = 0;
		double[] ground = null;
		double strain = 0;
		if (data.remaining() >= 21){
			phase = data.getByte();
			since = data.getInt();
			ground = new double[]{data.getFloat(), data.getFloat(), data.getFloat()};
			strain = data.getFloat();
		}
		synchronized (HANDS){
			if (!holding || count == 0){
				Hand old = HANDS.remove(caster);
				if (old != null && old.colossus){
					old.action = gesture;
					old.release = old.age;
					if (gesture == ColossusRules.THREW && Minecraft.getMinecraft().thePlayer != null && caster == Minecraft.getMinecraft().thePlayer.getEntityId()) HandFirstPerson.thrown();
					RELEASING.put(caster, old);
				}
				return;
			}
			Hand hand = HANDS.get(caster);
			if (hand == null) HANDS.put(caster, hand = new Hand());
			RELEASING.remove(caster);
			hand.colossus = gesture >= 0;
			hand.distance = distance;
			hand.colour = colour;
			hand.targets = targets;
			hand.silent = 0;
			if (phase != hand.phase || phase != 0 && Math.abs(hand.age - hand.phaseFrom - since) > 3){
				hand.phase = phase;
				hand.phaseFrom = hand.age - since;
			}
			hand.ground = ground;
			hand.strain = Math.max(hand.strain, strain);
		}
	}

	/** Whether this item (or the active spell of a spell book) is the Arcane Hand. */
	public static boolean isHandSpell(ItemStack stack){
		ItemStack spell = spellOf(stack);
		return spell != null && ArcaneHand.isHandPart(spell);
	}

	/** The cast spell of what is held: a spell item, the active spell of a book or the one stored in a staff. */
	public static ItemStack spellOf(ItemStack stack){
		if (stack == null) return null;
		if (stack.getItem() instanceof ItemSpellBook) stack = ((ItemSpellBook)stack.getItem()).GetActiveItemStack(stack);
		if (stack == null) return null;
		if (stack.getItem() instanceof ItemSpellStaff) return ((ItemSpellStaff)stack.getItem()).getSpellStack(stack);
		if (!(stack.getItem() instanceof ItemSpellBase) || !stack.hasTagCompound()) return null;
		return SpellUtils.instance.constructSpellStack(stack);
	}

	/** The wheel turned while the hand spell is in use. */
	public static void wheel(int notches){
		AMNetHandler.INSTANCE.sendPacketToServer(AMPacketIDs.TK_ACTION, new AMDataWriter().add(ArcaneHand.WHEEL).add(notches).generate());
	}

	@SubscribeEvent
	public void tick(TickEvent.ClientTickEvent event){
		Minecraft mc = Minecraft.getMinecraft();
		if (event.phase == TickEvent.Phase.START){
			// attack while holding right click: throw. Read from the key itself, the game ignores it while an item is used.
			boolean down = mc.gameSettings.keyBindAttack.getIsKeyPressed();
			// a channelled hold needs the item in use; Touch, AoE and Chain holds go on by themselves after the cast
			if (down && !attackWasDown && mc.thePlayer != null && mc.currentScreen == null && holds(mc.thePlayer)
					&& (mc.thePlayer.isUsingItem() && isHandSpell(mc.thePlayer.getItemInUse()) || isHandSpell(mc.thePlayer.getHeldItem()))){
				boolean great = great(mc.thePlayer);
				// the Colossus Hand: crouching, the click slams instead of throwing
				byte action = great && mc.gameSettings.keyBindSneak.getIsKeyPressed() ? ArcaneHand.SLAM : ArcaneHand.THROW;
				AMNetHandler.INSTANCE.sendPacketToServer(AMPacketIDs.TK_ACTION, new AMDataWriter().add(action).add(0).generate());
				if (!great) HandFirstPerson.thrown();
			}
			attackWasDown = down;
			// the dismember key: tears apart what the Colossus Hand holds
			boolean tear = AMKeyBindings.HandDismemberKey.getIsKeyPressed();
			if (tear && !tearWasDown && mc.thePlayer != null && mc.currentScreen == null && holds(mc.thePlayer)
					&& (mc.thePlayer.isUsingItem() && isHandSpell(mc.thePlayer.getItemInUse()) || isHandSpell(mc.thePlayer.getHeldItem())))
				AMNetHandler.INSTANCE.sendPacketToServer(AMPacketIDs.TK_ACTION, new AMDataWriter().add(ArcaneHand.DISMEMBER).add(0).generate());
			tearWasDown = tear;
			HeldClient.tick(mc);
			return;
		}
		synchronized (HANDS){
			if (mc.theWorld == null){
				HANDS.clear();
				RELEASING.clear();
				HeldClient.clear();
				HandImpacts.clear();
				HandGibs.clear();
				return;
			}
			for (Iterator<Hand> it = RELEASING.values().iterator(); it.hasNext(); ){
				Hand h = it.next();
				if (++h.age - h.release >= ColossusView.LEAVE) it.remove();
			}
			HandImpacts.tick(mc);
			HandGibs.tick(mc);
			for (Iterator<Map.Entry<Integer, Hand>> it = HANDS.entrySet().iterator(); it.hasNext(); ){
				Map.Entry<Integer, Hand> e = it.next();
				if (++e.getValue().silent > FORGET_TICKS){
					it.remove();
					continue;
				}
				Hand h = e.getValue();
				if (h.colossus){
					h.age++;
					Entity player = mc.theWorld.getEntityByID(e.getKey());
					if (player != null){
						h.mass = weight(player);
						h.pitch = player.rotationPitch;
						if (h.phase == ColossusRules.SLAM && h.age - h.phaseFrom == ColossusRules.RAISE_TICKS && player == mc.thePlayer) HandFirstPerson.thrown();
					}
				}
				follow(mc, e.getKey(), e.getValue());
				hum(mc, e.getKey(), e.getValue());
			}
		}
	}

	/** The drone of a holding hand, started again if the sound system dropped it. */
	private static void hum(Minecraft mc, int casterId, Hand hand){
		Entity caster = mc.theWorld.getEntityByID(casterId);
		if (caster == null) return;
		if (hand.hum == null || hand.hum.ticks > 40 && !mc.getSoundHandler().isSoundPlaying(hand.hum)){
			hand.hum = new HandHum(caster);
			mc.getSoundHandler().playSound(hand.hum);
		}
	}

	public static boolean holds(Entity caster){
		if (caster == null) return false;
		synchronized (HANDS){
			return HANDS.containsKey(caster.getEntityId());
		}
	}

	/** Whether this caster's Colossus Hand has something it can swing. */
	private static boolean great(Entity caster){
		synchronized (HANDS){
			Hand hand = HANDS.get(caster.getEntityId());
			return hand != null && hand.colossus && hand.strong;
		}
	}

	/** Ticks the local player's Colossus Hand has held something it can swing, or -1. */
	static int greatFor(Entity caster){
		synchronized (HANDS){
			Hand hand = caster == null ? null : HANDS.get(caster.getEntityId());
			return hand != null && hand.colossus && hand.strong ? hand.age : -1;
		}
	}

	/** How heavy what a caster holds feels to the arm: 0 for items, 1 from a golem up. */
	static double weight(Entity caster){
		synchronized (HANDS){
			Hand hand = HANDS.get(caster.getEntityId());
			if (hand == null || hand.targets.length == 0) return 0;
			Entity target = caster.worldObj.getEntityByID(hand.targets[0]);
			return target == null ? 0 : Math.min(1.0D, HandRules.volume(Bodies.width(target), Bodies.height(target)) / 4.0D);
		}
	}

	/** Held things move towards the aim here too: the server's positions come a few times a second. */
	private static void follow(Minecraft mc, int casterId, Hand hand){
		Entity caster = mc.theWorld.getEntityByID(casterId);
		if (!(caster instanceof EntityLivingBase)) return;
		double[] eye = HandAura.eye(mc, (EntityLivingBase)caster, 1.0F);
		Entity first = mc.theWorld.getEntityByID(hand.targets[0]);
		hand.strong = hand.colossus && (first instanceof EntityLivingBase || first instanceof EntityHeldBlock);
		double span = first == null ? 0.5D : first instanceof EntityHeldBlock && hand.targets.length > 1 ? 1.5D : ColossusRules.span(Bodies.width(first), Bodies.height(first)), wide = 0;
		if (hand.strong) for (int id : hand.targets){
			Entity target = mc.theWorld.getEntityByID(id);
			if (target != null) wide = Math.max(wide, Bodies.width(target));
		}
		double[] goal = hand.strong ? ColossusRules.goal(eye, HandAura.look((EntityLivingBase)caster, 1.0F), hand.distance, span, hand.phase, hand.age - hand.phaseFrom + 1, hand.ground)
				: HandRules.goal(eye, HandAura.look((EntityLivingBase)caster, 1.0F), hand.distance);
		for (int i = 0; i < hand.targets.length; i++){
			Entity target = mc.theWorld.getEntityByID(hand.targets[i]);
			// players move in their own game (HeldClient for this one)
			if (target == null || target.isDead || target instanceof EntityPlayer) continue;
			double[] spread = !hand.strong ? HandRules.spread(i) : target instanceof EntityHeldBlock ? ColossusRules.boulder(i) : ColossusRules.spread(i, wide);
			AxisAlignedBB b = Bodies.box(target);
			double dx = goal[0] + spread[0] - (b.minX + b.maxX) / 2, dy = goal[1] + spread[1] - (b.minY + b.maxY) / 2,
					dz = goal[2] + spread[2] - (b.minZ + b.maxZ) / 2;
			double share = !hand.strong ? 0.30D / (1.0D + 0.09D * HandRules.volume(Bodies.width(target), Bodies.height(target))) : hand.phase == ColossusRules.WIND || hand.phase == ColossusRules.SLAM ? 0.72D : 0.32D;
			target.setPosition(target.posX + dx * share, target.posY + dy * share, target.posZ + dz * share);
			target.motionX = target.motionY = target.motionZ = 0;
		}
	}

	/** Whoever holds something raises the arms along the look; the player renderer lowers them again. */
	@SubscribeEvent(priority = EventPriority.LOW)
	public void raiseArms(RenderPlayerEvent.Pre event){
		synchronized (HANDS){
			Hand h = HANDS.get(event.entityPlayer.getEntityId());
			if (h == null || (h.colossus && !AMCore.config.NoGFX())) return;
		}
		// model mods replace parts of the renderer: whatever is missing is left alone
		if (event.renderer.modelBipedMain != null) event.renderer.modelBipedMain.aimedBow = true;
		if (event.renderer.modelArmorChestplate != null) event.renderer.modelArmorChestplate.aimedBow = true;
		if (event.renderer.modelArmor != null) event.renderer.modelArmor.aimedBow = true;
	}

	/** The aura's second drawing of a held creature leaves its name out. */
	@SubscribeEvent
	public void names(RenderLivingEvent.Specials.Pre event){
		if (HandAura.silhouetting) event.setCanceled(true);
	}

	@SubscribeEvent
	public void overlay(RenderGameOverlayEvent.Post event){
		if (event.type != RenderGameOverlayEvent.ElementType.ALL) return;
		HeldClient.overlay(Minecraft.getMinecraft(), event.resolution);
		hint(Minecraft.getMinecraft(), event.resolution);
	}

	/** What the Colossus Hand can do with what it holds, told for a few seconds the first times it holds. */
	private void hint(Minecraft mc, ScaledResolution screen){
		int held = greatFor(mc.thePlayer);
		if (held < 0){
			hinting = false;
			return;
		}
		if (!hinting){
			hinting = true;
			hints++;
		}
		if (hints > HINTS || held >= HINT_TICKS || mc.currentScreen != null || mc.gameSettings.hideGUI) return;
		String attack = GameSettings.getKeyDisplayString(mc.gameSettings.keyBindAttack.getKeyCode()), sneak = GameSettings.getKeyDisplayString(mc.gameSettings.keyBindSneak.getKeyCode()),
				crush = GameSettings.getKeyDisplayString(AMKeyBindings.HandDismemberKey.getKeyCode());
		String[] lines = {StatCollector.translateToLocalFormatted("am2.colossus.hint.throw", attack), StatCollector.translateToLocalFormatted("am2.colossus.hint.slam", sneak, attack),
				StatCollector.translateToLocalFormatted("am2.colossus.hint.crush", crush)};
		int alpha = (int)(255 * Math.min(1.0D, Math.min(held / 5.0D, (HINT_TICKS - held) / 15.0D)));
		// the font takes a nearly clear colour for an opaque one
		if (alpha < 8) return;
		GL11.glEnable(GL11.GL_BLEND);
		OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
		for (int i = 0; i < lines.length; i++)
			mc.fontRenderer.drawStringWithShadow(lines[i], (screen.getScaledWidth() - mc.fontRenderer.getStringWidth(lines[i])) / 2, screen.getScaledHeight() - 92 + i * 11, 0xFFE2A0 | alpha << 24);
		GL11.glDisable(GL11.GL_BLEND);
		GL11.glColor4f(1, 1, 1, 1);
	}

	@SubscribeEvent
	public void draw(RenderWorldLastEvent event){
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.theWorld == null || AMCore.config.NoGFX()) return;
		HandGibs.draw(mc, event.partialTicks);
		HandImpacts.draw(mc);
		synchronized (HANDS){
			if (HANDS.isEmpty() && RELEASING.isEmpty()) return;
			float pt = event.partialTicks;
			float prevX = OpenGlHelper.lastBrightnessX, prevY = OpenGlHelper.lastBrightnessY;
			HandAura.camera();
			GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
			try {
				GL11.glEnable(GL11.GL_TEXTURE_2D);
				GL11.glDisable(GL11.GL_LIGHTING);
				GL11.glDisable(GL11.GL_CULL_FACE);
				GL11.glDisable(GL11.GL_ALPHA_TEST);
				GL11.glEnable(GL11.GL_BLEND);
				GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
				GL11.glDepthMask(false);
				OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
				List<Map.Entry<Integer, Hand>> all = new ArrayList<Map.Entry<Integer, Hand>>(RELEASING.entrySet());
				all.addAll(HANDS.entrySet());
				for (Map.Entry<Integer, Hand> e : all){
					Entity caster = mc.theWorld.getEntityByID(e.getKey());
					if (!(caster instanceof EntityLivingBase)) continue;
					try {
						draw(mc, (EntityLivingBase)caster, e.getValue(), pt);
					} catch (Throwable t){
						// drawing the hand must never take the game down, whatever other mods did to the models
						if (t instanceof ThreadDeath || t instanceof OutOfMemoryError) throw (Error)t;
						GL11.glColorMask(true, true, true, true);
						GL11.glDepthMask(false);
						if (!drawFailed){
							drawFailed = true;
							am2.LogHelper.warn("Arcane Hand: drawing failed, going on without it for this frame: %s", t.toString());
						}
						try {
							net.minecraft.client.renderer.Tessellator.instance.draw();
						} catch (IllegalStateException ignored){
						}
					}
				}
			} finally {
				OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, prevX, prevY);
				GL11.glDepthMask(true);
				GL11.glShadeModel(GL11.GL_FLAT);
				GL11.glPopAttrib();
				GL11.glColor4f(1, 1, 1, 1);
			}
		}
	}

	private static void draw(Minecraft mc, EntityLivingBase caster, Hand hand, float pt){
		if (hand.release >= 0){
			if (hand.strong) hand.view.leave(mc, caster, hand.colour, hand.age + pt, hand.age + pt - hand.release, hand.action, hand.strain, pt);
			return;
		}
		List<Entity> targets = new ArrayList<Entity>();
		for (int id : hand.targets){
			Entity target = mc.theWorld.getEntityByID(id);
			if (target != null && !target.isDead) targets.add(target);
		}
		if (targets.isEmpty()) return;
		if (hand.strong){
			hand.view.hold(mc, caster, targets, hand.colour, hand.age + pt, hand.phase, hand.age - hand.phaseFrom + pt, hand.strain, pt);
			return;
		}
		double t = HandAura.now() - hand.born;
		double grown = Math.min(1.0D, t / 0.22D);
		// the stream leaves along the aim and bends to the thing
		double[] bend = HandRules.goal(HandAura.eye(mc, caster, pt), HandAura.look(caster, pt), hand.distance * 0.55D);
		bend[1] -= HandRules.LIFT;
		HandAura.draw(mc, caster, targets, bend, hand.colour, t, grown, pt);
	}
}

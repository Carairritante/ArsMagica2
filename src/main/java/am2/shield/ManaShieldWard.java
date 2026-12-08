package am2.shield;

import am2.network.AMDataWriter;
import am2.network.AMNetHandler;
import am2.network.AMPacketIDs;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Vec3;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.Explosion;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.world.ExplosionEvent;
import am2.buffs.BuffEffectManaShield;
import am2.buffs.BuffList;
import am2.playerextensions.ExtendedProperties;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.AbstractCollection;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;

/** Authoritative ward. The potion is a display mirror, never the source of truth. */
public final class ManaShieldWard {
    private static final String KEY = "AM2ManaShieldWard";
    private static final Map<EntityLivingBase, State> STATES = Collections.synchronizedMap(new WeakHashMap<EntityLivingBase, State>());
    private static final ThreadLocal<ArrayDeque<Entity>> ACTORS = new ThreadLocal<ArrayDeque<Entity>>() {
        protected ArrayDeque<Entity> initialValue() { return new ArrayDeque<Entity>(); }
    };
    private static final ThreadLocal<ArrayDeque<Integer>> PACKET_DEPTHS = new ThreadLocal<ArrayDeque<Integer>>() {
        protected ArrayDeque<Integer> initialValue() { return new ArrayDeque<Integer>(); }
    };
    private static final ThreadLocal<ArrayDeque<DamageFrame>> DAMAGE = new ThreadLocal<ArrayDeque<DamageFrame>>() {
        protected ArrayDeque<DamageFrame> initialValue() { return new ArrayDeque<DamageFrame>(); }
    };
    private static final ThreadLocal<Integer> INTERNAL = new ThreadLocal<Integer>() {
        protected Integer initialValue() { return 0; }
    };
    private static final ThreadLocal<ArrayDeque<EntityLivingBase>> HEALTH_COSTS = new ThreadLocal<ArrayDeque<EntityLivingBase>>() {
        protected ArrayDeque<EntityLivingBase> initialValue() { return new ArrayDeque<EntityLivingBase>(); }
    };
    private static Field badEffectField;
    /** Stands for "on until switched off": the mirrored potion shows it as endless. */
    private static final int TOGGLED_TICKS = 32767, MIRROR_SLACK = 600;
    private static final int BROKEN_TICKS = 100, GUARD_TICKS = 10, TOGGLE_COOLDOWN = 10;
    /** What the clients are told, in the MANA_SHIELD_HIT packet. */
    public static final byte HIT_SIDE = 0, HIT_AROUND = 1, HIT_SHATTER = 2, NOTICE_ON = 3, NOTICE_OFF = 4, NOTICE_BACK = 5, HIT_FULL = 6;
    private static final int FULL_EVERY = 8;

    private static final class State {
        int lastTick = Integer.MIN_VALUE;
        long numericDeathTick = Long.MIN_VALUE;
        boolean leaving, breaking;
        long guardUntil = Long.MIN_VALUE, lastShown = Long.MIN_VALUE / 2, fireFreeUntil = Long.MIN_VALUE;
        long lastFull = Long.MIN_VALUE / 2;
        float guardAmount;
        final Map<String, Long> resisted = new HashMap<String, Long>();
    }
    private static final class DamageFrame {
        final EntityLivingBase target;
        final DamageSource source;
        DamageFrame(EntityLivingBase target, DamageSource source) { this.target = target; this.source = source; }
    }
    public ManaShieldWard() {}

    private static NBTTagCompound data(EntityLivingBase target) {
        return target.getEntityData().getCompoundTag(KEY);
    }
    private static State state(EntityLivingBase target) {
        synchronized (STATES) {
            State state = STATES.get(target);
            if (state == null) { state = new State(); STATES.put(target, state); }
            return state;
        }
    }
    private static boolean server(EntityLivingBase target) {
        return target != null && target.worldObj != null && !target.worldObj.isRemote;
    }
    public static boolean active(EntityLivingBase target) {
        if (!server(target) || INTERNAL.get() > 0 || HEALTH_COSTS.get().contains(target)
                || !target.getEntityData().hasKey(KEY, 10)) return false;
        return data(target).getInteger("remaining") > 0 && data(target).getInteger("broken") <= 0
                && !state(target).leaving;
    }
    /**
     * The Mana Shield component. A player casting on themselves switches a shield that lasts until switched off;
     * on anyone else it is a timed one. False when nothing changed, which leaves the cast free.
     */
    public static boolean cast(ItemStack stack, EntityLivingBase caster, EntityLivingBase target, int duration,
            int amplifier, int ritualTicks) {
        if (!server(target)) return false;
        boolean toggled = data(target).getInteger("remaining") > 0 && data(target).getBoolean("toggled");
        if (caster != target || !(target instanceof EntityPlayer)) {
            if (toggled) return false;
            activate(target, duration + ritualTicks, amplifier);
            return true;
        }
        long now = target.worldObj.getTotalWorldTime();
        if (ritualTicks <= 0 && data(target).hasKey("lastToggle")
                && now - data(target).getLong("lastToggle") < TOGGLE_COOLDOWN) return false;
        if (toggled && ritualTicks <= 0) {
            // shapes that repeat or fire on their own only turn it on, never off
            if (am2.spell.flight.FlightToggle.isRepeatingShape(stack)) return false;
            end(target);
            mirror(target);
            tell(target, NOTICE_OFF);
        } else {
            activate(target, TOGGLED_TICKS, amplifier);
            data(target).setBoolean("toggled", true);
            // the hourglass ritual halves the price for a while
            data(target).setInteger("ritual", data(target).getInteger("ritual") + ritualTicks);
            if (!toggled) tell(target, NOTICE_ON);
        }
        data(target).setLong("lastToggle", now);
        return true;
    }
    public static void activate(EntityLivingBase target, int duration, int amplifier) {
        if (!server(target) || duration <= 0) return;
        NBTTagCompound tag = data(target);
        int previous = tag.getInteger("remaining") > 0 ? tag.getInteger("amplifier") : 0;
        tag.setInteger("remaining", Math.max(duration, tag.getInteger("remaining")));
        tag.setInteger("amplifier", Math.max(Math.max(0, Math.min(4, amplifier)), previous));
        target.getEntityData().setTag(KEY, tag);
        state(target).leaving = false;
        mirror(target);
        cleanse(target);
    }
    private static void end(EntityLivingBase target) {
        // Keep a tombstone: an old visible potion must not resurrect a dispelled ward.
        NBTTagCompound tag = data(target); tag.setInteger("remaining", 0);
        tag.setBoolean("toggled", false); tag.setInteger("broken", 0); tag.setInteger("ritual", 0);
        target.getEntityData().setTag(KEY, tag);
        state(target).resisted.clear();
        state(target).breaking = false;
    }
    private static void mirror(EntityLivingBase target) {
        NBTTagCompound tag = data(target);
        int duration = tag.getInteger("remaining"), amp = tag.getInteger("amplifier");
        PotionEffect existing = target.getActivePotionEffect(BuffList.manaShield);
        if (duration <= 0 && existing == null) return;
        if (duration > 0 && existing != null && existing.getAmplifier() == amp
                && Math.abs(existing.getDuration() - duration) <= (tag.getBoolean("toggled") ? MIRROR_SLACK : 2)) return;
        INTERNAL.set(INTERNAL.get() + 1);
        try {
            target.removePotionEffect(BuffList.manaShield.id);
            if (duration > 0) target.addPotionEffect(new BuffEffectManaShield(duration, amp + 1));
        } finally { INTERNAL.set(INTERNAL.get() - 1); }
    }
    @SubscribeEvent public void update(LivingEvent.LivingUpdateEvent event) {
        EntityLivingBase target = event.entityLiving;
        if (!server(target)) return;
        if (!target.getEntityData().hasKey(KEY, 10)) {
            PotionEffect old = target.getActivePotionEffect(BuffList.manaShield);
            if (old != null) activate(target, old.getDuration(), old.getAmplifier());
        }
        if (!target.getEntityData().hasKey(KEY, 10)) return;
        wrapFire(target);
        State state = state(target);
        if (state.lastTick == target.ticksExisted || state.leaving) return;
        state.lastTick = target.ticksExisted;
        NBTTagCompound tag = data(target);
        if (!tag.getBoolean("toggled")) tag.setInteger("remaining", Math.max(0, tag.getInteger("remaining") - 1));
        if (tag.getInteger("ritual") > 0) tag.setInteger("ritual", tag.getInteger("ritual") - 1);
        if (target.isDead) end(target);
        recover(target, state, tag);
        // Some mods remove potion entries through a raw map rather than the public API.
        if (tag.getInteger("remaining") > 0 && target.getActivePotionEffect(BuffList.manaShield) == null
                && !resist(target, ManaShieldRules.Action.DISPEL)) end(target);
        mirror(target);
    }
    /**
     * Flames go to the shield, not to the body. Runs every call: walking through fire raises the fire counter
     * directly, without setFire. The damage of the fire or lava itself is still blocked and charged.
     */
    private static void wrapFire(EntityLivingBase target) {
        if (!active(target) || target.isImmuneToFire()) return;
        if (!target.isBurning() && !target.handleLavaMovement()
                && !target.worldObj.func_147470_e(target.boundingBox.contract(0.001D, 0.001D, 0.001D))) return;
        ExtendedProperties properties = ExtendedProperties.For(target);
        if (properties == null || !(properties.getCurrentMana() > 0)) return;
        target.extinguish();
        full(target);
    }
    /** Raises (or keeps up) the shell around the whole body. */
    private static void full(EntityLivingBase target) {
        State state = state(target);
        long now = target.worldObj.getTotalWorldTime();
        if (now - state.lastFull < FULL_EVERY) return;
        state.lastFull = now;
        send(target, HIT_FULL, 0, 0, 0);
    }
    /** Breaks a shield that could not pay for a hit, and brings a broken one back. */
    private static void recover(EntityLivingBase target, State state, NBTTagCompound tag) {
        if (state.breaking) {
            state.breaking = false;
            if (tag.getInteger("remaining") <= 0) return;
            tag.setInteger("broken", BROKEN_TICKS);
            send(target, HIT_SHATTER, 0, 0, 0);
            target.worldObj.playSoundAtEntity(target, "dig.glass", 1.0F, 0.6F);
            return;
        }
        int broken = tag.getInteger("broken");
        if (broken <= 0) return;
        if (broken == 1) {
            // it does not come back empty only to break on the next hit
            ExtendedProperties properties = ExtendedProperties.For(target);
            if (properties == null || properties.getCurrentMana() < properties.getMaxMana() * 0.05F) {
                tag.setInteger("broken", 20);
                return;
            }
            tell(target, NOTICE_BACK);
        }
        tag.setInteger("broken", broken - 1);
    }

    // ------------------------------------------------------------------ stopping a hit before it happens

    @SubscribeEvent(priority = EventPriority.LOW) public void attacked(LivingAttackEvent event) {
        if (!blockable(event.entityLiving, event.source)) return;
        if (block(event.entityLiving, event.source, scaled(event.entityLiving, event.source, event.ammount), null))
            event.setCanceled(true);
    }

    /** Explosions push whoever they list whatever the damage hook says, so a blocked one leaves the list. */
    @SubscribeEvent(priority = EventPriority.LOW) public void detonate(ExplosionEvent.Detonate event) {
        if (event.world.isRemote) return;
        Explosion explosion = event.explosion;
        float size = explosion.explosionSize; // vanilla has already doubled it here
        Vec3 centre = Vec3.createVectorHelper(explosion.explosionX, explosion.explosionY, explosion.explosionZ);
        DamageSource source = DamageSource.setExplosionSource(explosion);
        for (Iterator<Entity> it = event.getAffectedEntities().iterator(); it.hasNext(); ) {
            Entity entity = it.next();
            if (!(entity instanceof EntityLivingBase)) continue;
            EntityLivingBase target = (EntityLivingBase)entity;
            double distance = target.getDistance(centre.xCoord, centre.yCoord, centre.zCoord) / size;
            if (distance > 1.0D || !blockable(target, source)) continue;
            double exposure = (1.0D - distance) * event.world.getBlockDensity(centre, target.boundingBox);
            float damage = (int)((exposure * exposure + exposure) / 2.0D * 8.0D * size + 1.0D);
            if (block(target, source, scaled(target, source, damage), centre)) it.remove();
        }
    }

    private static boolean blockable(EntityLivingBase target, DamageSource source) {
        if (!active(target) || target.getHealth() <= 0 || target.isEntityInvulnerable()) return false;
        // not attacks: the health hook still pays for these
        if (source == DamageSource.outOfWorld || source == DamageSource.starve || source == DamageSource.drown
                || source == DamageSource.inWall) return false;
        if (target instanceof EntityPlayer && ((EntityPlayer)target).capabilities.disableDamage
                && !source.canHarmInCreative()) return false;
        return !source.isFireDamage() || !(target.isImmuneToFire() || target.isPotionActive(Potion.fireResistance));
    }
    private static float scaled(EntityLivingBase target, DamageSource source, float amount) {
        if (!(target instanceof EntityPlayer) || !source.isDifficultyScaled()) return amount;
        EnumDifficulty difficulty = target.worldObj.difficultySetting;
        if (difficulty == EnumDifficulty.PEACEFUL) return 0;
        if (difficulty == EnumDifficulty.EASY) return amount / 2.0F + 1.0F;
        return difficulty == EnumDifficulty.HARD ? amount * 1.5F : amount;
    }
    /** What armour, protection, Resistance and Magic Shield would have left of the hit, so blocking early costs about what it did. */
    private static float afterArmour(EntityLivingBase target, DamageSource source, float amount) {
        if (!source.isUnblockable()) amount *= (25 - Math.min(20, target.getTotalArmorValue())) / 25.0F;
        if (!source.isDamageAbsolute()) {
            int protection = EnchantmentHelper.getEnchantmentModifierDamage(target.getLastActiveItems(), source);
            amount *= (25 - Math.max(0, Math.min(20, protection))) / 25.0F;
            PotionEffect resistance = target.getActivePotionEffect(Potion.resistance);
            if (resistance != null) amount *= Math.max(0, 25 - (resistance.getAmplifier() + 1) * 5) / 25.0F;
        }
        PotionEffect magicShield = target.getActivePotionEffect(BuffList.magicShield);
        if (magicShield != null) amount *= 0.5F / (magicShield.getAmplifier() + 1);
        return amount;
    }
    /**
     * Stops a whole hit. As with vanilla's invulnerability frames, only what a hit exceeds a recent one by is
     * charged. False when the mana does not cover it: the shield breaks and the health hook pays what it can.
     */
    private static boolean block(EntityLivingBase target, DamageSource source, float amount, Vec3 from) {
        State state = state(target);
        if (state.breaking || !(amount > 0)) return false;
        long now = target.worldObj.getTotalWorldTime();
        float covered = now < state.guardUntil ? state.guardAmount : 0;
        if (amount > covered) {
            ExtendedProperties properties = ExtendedProperties.For(target);
            if (properties == null) return false;
            double rate = ManaShieldRules.manaPerDamage(data(target).getInteger("amplifier"));
            if (data(target).getInteger("ritual") > 0) rate *= 0.5D;
            double price = afterArmour(target, source, amount) * rate * (amount - covered) / amount;
            if (!(properties.getCurrentMana() >= price)) {
                state.breaking = true;
                return false;
            }
            if (price > 0) { properties.deductMana((float)price); properties.forceSync(); }
            state.guardUntil = now + GUARD_TICKS;
            state.guardAmount = amount;
        } else if (now - state.lastShown < 4) {
            return true;
        }
        state.lastShown = now;
        show(target, source, from);
        return true;
    }
    /** Tells the clients which side to raise the hexagons on. */
    private static void show(EntityLivingBase target, DamageSource source, Vec3 from) {
        // blasts and flames come from everywhere at once
        if (source.isExplosion() || source.isFireDamage() && !source.isProjectile()) {
            full(target);
            target.worldObj.playSoundAtEntity(target, "dig.glass", source.isExplosion() ? 0.8F : 0.25F,
                    1.6F + target.getRNG().nextFloat() * 0.3F);
            return;
        }
        if (from == null) {
            Entity attacker = source.getSourceOfDamage() != null ? source.getSourceOfDamage() : source.getEntity();
            if (attacker != null && attacker != target)
                from = Vec3.createVectorHelper(attacker.posX, attacker.boundingBox.minY + attacker.height / 2, attacker.posZ);
        }
        double x = 0, y = source == DamageSource.fall ? -1 : 0, z = 0;
        if (from != null) {
            x = from.xCoord - target.posX;
            y = from.yCoord - (target.boundingBox.minY + target.height / 2);
            z = from.zCoord - target.posZ;
        }
        double length = Math.sqrt(x * x + y * y + z * z);
        if (length > 0.01D) send(target, HIT_SIDE, (float)(x / length), (float)(y / length), (float)(z / length));
        else send(target, HIT_AROUND, 0, 0, 0);
        target.worldObj.playSoundAtEntity(target, "dig.glass", length > 0.01D ? 0.6F : 0.25F,
                1.6F + target.getRNG().nextFloat() * 0.3F);
    }
    private static byte[] message(EntityLivingBase target, byte kind, float x, float y, float z) {
        return new AMDataWriter().add(target.getEntityId()).add(kind).add(x).add(y).add(z).generate();
    }
    private static void send(EntityLivingBase target, byte kind, float x, float y, float z) {
        AMNetHandler.INSTANCE.sendPacketToAllClientsNear(target.dimension, target.posX, target.posY, target.posZ, 64,
                AMPacketIDs.MANA_SHIELD_HIT, message(target, kind, x, y, z));
    }
    private static void tell(EntityLivingBase target, byte notice) {
        if (target instanceof EntityPlayerMP && ((EntityPlayerMP)target).playerNetServerHandler != null)
            AMNetHandler.INSTANCE.sendPacketToClientPlayer((EntityPlayerMP)target, AMPacketIDs.MANA_SHIELD_HIT,
                    message(target, notice, 0, 0, 0));
    }

    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        State state = STATES.get(event.player);
        if (state != null) state.leaving = true;
    }
    @SubscribeEvent public void login(PlayerEvent.PlayerLoggedInEvent event) {
        State state = STATES.get(event.player);
        if (state != null) state.leaving = false;
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public void died(LivingDeathEvent event) {
        if (!event.isCanceled() && server(event.entityLiving)
                && event.entityLiving.getEntityData().hasKey(KEY, 10)) end(event.entityLiving);
    }

    public static void enterActor(Object actor) {
        if (actor instanceof Entity) ACTORS.get().push((Entity)actor);
    }
    public static void exitActor(Object actor) {
        ArrayDeque<Entity> stack = ACTORS.get();
        if (!stack.isEmpty() && stack.peek() == actor) stack.pop();
    }
    public static void enterPacket(Object handler) {
        if (!(handler instanceof NetHandlerPlayServer)) return;
        PACKET_DEPTHS.get().push(ACTORS.get().size());
        enterActor(((NetHandlerPlayServer)handler).playerEntity);
    }
    public static void exitPacket(Object handler) {
        if (!(handler instanceof NetHandlerPlayServer)) return;
        // Respawn can replace handler.playerEntity before this packet returns.
        Integer previousDepth = PACKET_DEPTHS.get().poll();
        if (previousDepth == null) return;
        ArrayDeque<Entity> actors = ACTORS.get();
        while (actors.size() > previousDepth) actors.pop();
    }
    public static void enterDamage(Object target, Object source) {
        if (target instanceof EntityLivingBase && source instanceof DamageSource)
            DAMAGE.get().push(new DamageFrame((EntityLivingBase)target, (DamageSource)source));
    }
    public static void exitDamage(Object target, Object source) {
        ArrayDeque<DamageFrame> stack = DAMAGE.get();
        if (!stack.isEmpty() && stack.peek().target == target && stack.peek().source == source) stack.pop();
    }
    private static DamageFrame damageFor(EntityLivingBase target) {
        for (DamageFrame frame : DAMAGE.get()) if (frame.target == target) return frame;
        return null;
    }
    private static boolean voluntary(EntityLivingBase target) {
        return origin(ACTORS.get().peek()) == target;
    }
    private static Entity origin(Entity actor) {
        if (actor instanceof EntityThrowable) {
            EntityLivingBase owner = ((EntityThrowable)actor).getThrower();
            if (owner != null) return owner;
        }
        if (actor instanceof EntityArrow && ((EntityArrow)actor).shootingEntity != null)
            return ((EntityArrow)actor).shootingEntity;
        return actor;
    }
    private static String actorKey(EntityLivingBase target, ManaShieldRules.Action kind) {
        Entity actor = ACTORS.get().peek();
        return kind.name() + ":" + (actor == null ? -1 : actor.getEntityId());
    }
    public static boolean resist(EntityLivingBase target, ManaShieldRules.Action kind) {
        if (!active(target)) return false;
        ExtendedProperties properties = ExtendedProperties.For(target);
        if (properties == null) return false;
        float mana = properties.getCurrentMana();
        State state = state(target);
        long now = target.worldObj.getTotalWorldTime();
        String key = actorKey(target, kind);
        Long last = state.resisted.get(key);
        // Coalesce repeated writes in a single hostile operation/continuous effect.
        if (last != null && now == last) return true;
        if (Float.isNaN(mana) || Float.isInfinite(mana) || mana <= 0) return false;
        double price = ManaShieldRules.actionCost(properties.getMaxMana(), kind);
        if (mana < price) return false;
        properties.deductMana((float)price); properties.forceSync();
        if (state.resisted.size() >= 64) state.resisted.clear();
        state.resisted.put(key, now);
        return true;
    }
    public static float filterHealth(Object object, float requested) {
        if (!(object instanceof EntityLivingBase)) return requested;
        EntityLivingBase target = (EntityLivingBase)object;
        if (!active(target) || Float.isNaN(requested) || requested >= target.getHealth()) return requested;
        DamageFrame frame = damageFor(target);
        if (frame == null && requested <= 0) {
            return resist(target, ManaShieldRules.Action.DIRECT_DEATH) ? target.getHealth() : requested;
        }
        ExtendedProperties properties = ExtendedProperties.For(target);
        if (properties == null) return requested;
        float loss = target.getHealth() - requested;
        ManaShieldRules.Absorption result = ManaShieldRules.absorb(loss, properties.getCurrentMana(),
                data(target).getInteger("amplifier"));
        float health = Math.min(target.getHealth(), requested + result.absorbed);
        if (frame != null && health <= 0) state(target).numericDeathTick = target.worldObj.getTotalWorldTime();
        if (result.manaSpent <= 0) return requested;
        properties.deductMana(result.manaSpent); properties.forceSync();
        return health;
    }
    public static boolean preventDeath(Object object, Object source) {
        if (!(object instanceof EntityLivingBase)) return false;
        EntityLivingBase target = (EntityLivingBase)object;
        if (!active(target) || damageFor(target) != null) return false;
        // An unpaid numeric lethal hit cannot purchase a cheaper second chance,
        // including a cached direct-death defense from earlier in this same tick.
        if (target.getHealth() <= 0 && state(target).numericDeathTick == target.worldObj.getTotalWorldTime()) return false;
        if (!resist(target, ManaShieldRules.Action.DIRECT_DEATH)) return false;
        if (target.getHealth() <= 0) {
            INTERNAL.set(INTERNAL.get() + 1);
            try { target.setHealth(1); } finally { INTERNAL.set(INTERNAL.get() - 1); }
        }
        target.deathTime = 0;
        return true;
    }
    public static boolean preventSetDead(Object object) {
        if (!(object instanceof EntityLivingBase)) return false;
        EntityLivingBase target = (EntityLivingBase)object;
        Entity actor = origin(ACTORS.get().peek());
        // Do not turn logout, unloading or ordinary lifecycle cleanup into combat.
        return actor != null && actor != target && preventDeath(target, null);
    }
    public static boolean preventPotion(Object object, Object effect) {
        if (!(object instanceof EntityLivingBase) || !(effect instanceof PotionEffect)) return false;
        EntityLivingBase target = (EntityLivingBase)object;
        PotionEffect potion = (PotionEffect)effect;
        if (server(target) && INTERNAL.get() == 0 && BuffList.manaShield != null
                && potion.getPotionID() == BuffList.manaShield.id) {
            // An explicit NEW potion application from an addon is a fresh cast;
            // a previously dispelled ward's tombstone must not block it forever.
            activate(target, potion.getDuration(), potion.getAmplifier()); return true;
        }
        if (!active(target)) return false;
        return harmful(potion.getPotionID()) && resist(target, ManaShieldRules.Action.STATUS);
    }
    private static boolean harmful(int id) {
        if (id < 0 || id >= Potion.potionTypes.length || Potion.potionTypes[id] == null) return false;
        boolean harmful;
        try {
            if (badEffectField == null) {
                badEffectField = cpw.mods.fml.relauncher.ReflectionHelper.findField(Potion.class, "isBadEffect", "field_76418_K");
            }
            harmful = badEffectField.getBoolean(Potion.potionTypes[id]);
        } catch (RuntimeException invalid) { return false;
        } catch (IllegalAccessException invalid) { return false; }
        return harmful;
    }
    private static void cleanse(EntityLivingBase target) {
        for (Object raw : new ArrayList(target.getActivePotionEffects())) {
            PotionEffect effect = (PotionEffect)raw;
            if (!harmful(effect.getPotionID())) continue;
            if (!resist(target, ManaShieldRules.Action.STATUS)) return;
            if (effect instanceof am2.buffs.BuffEffect) ((am2.buffs.BuffEffect)effect).stopEffect(target);
            target.removePotionEffect(effect.getPotionID());
        }
    }
    public static boolean preventClear(Object object) {
        if (!(object instanceof EntityLivingBase)) return false;
        EntityLivingBase target = (EntityLivingBase)object;
        if (!active(target)) return false;
        if (voluntary(target)) { end(target); return false; }
        if (resist(target, ManaShieldRules.Action.DISPEL)) return true;
        end(target); return false;
    }
    public static boolean preventRemove(Object object, int potionId) {
        if (!(object instanceof EntityLivingBase)) return false;
        EntityLivingBase target = (EntityLivingBase)object;
        if (!active(target) || !target.isPotionActive(potionId)) return false;
        // Removing a harmful effect helps its recipient; it is not an attack.
        if (harmful(potionId)) return false;
        if (voluntary(target)) {
            if (potionId == BuffList.manaShield.id) end(target);
            return false;
        }
        if (resist(target, ManaShieldRules.Action.DISPEL)) return true;
        end(target); return false;
    }
    /** An explicit health-for-resource trade must not turn into a free mana loop. */
    public static boolean healthCostAttack(EntityLivingBase caster, Entity target, DamageSource source, float amount) {
        if (caster != target) return target.attackEntityFrom(source, amount);
        HEALTH_COSTS.get().push(caster);
        try { return target.attackEntityFrom(source, amount); }
        finally { HEALTH_COSTS.get().pop(); }
    }
    public static boolean hostileAction(EntityLivingBase caster, Entity target, ManaShieldRules.Action kind) {
        return target instanceof EntityLivingBase && caster != target && resist((EntityLivingBase)target, kind);
    }

    public static boolean preventControlFrom(Object object, Object attacker) {
        return object instanceof EntityLivingBase && attacker instanceof Entity && object != origin((Entity)attacker)
            && resist((EntityLivingBase)object, ManaShieldRules.Action.CONTROL);
    }
    public static boolean preventControl(Object object) {
        return preventControlFrom(object, ACTORS.get().peek());
    }
    public static boolean preventDrop(Object object) {
        return object instanceof EntityLivingBase && ACTORS.get().peek() != null
            && ACTORS.get().peek() != object && resist((EntityLivingBase)object, ManaShieldRules.Action.THEFT);
    }
    public static boolean preventTheft(Object object) {
        return object instanceof EntityLivingBase && !voluntary((EntityLivingBase)object)
            && resist((EntityLivingBase)object, ManaShieldRules.Action.THEFT);
    }
    public static Object filterHeldItem(Object target, Object held) {
        return held != null && preventTheft(target) ? null : held;
    }

    public static void openTelekinesisInventory(Object caster, Object mod, int gui, Object world,
                                                int targetId, int y, int z) {
        EntityPlayer player = (EntityPlayer)caster;
        net.minecraft.world.World targetWorld = (net.minecraft.world.World)world;
        Entity target = targetWorld.getEntityByID(targetId);
        if (!preventTheft(target)) player.openGui(mod, gui, targetWorld, targetId, y, z);
    }
    public static boolean preventFire(Object object, int seconds) {
        if (seconds <= 0 || !(object instanceof EntityLivingBase) || voluntary((EntityLivingBase)object)) return false;
        EntityLivingBase target = (EntityLivingBase)object;
        if (!active(target)) return false;
        // standing in fire asks every tick: one payment holds it off for a second
        long now = target.worldObj.getTotalWorldTime();
        if (now < state(target).fireFreeUntil) return true;
        if (!resist(target, ManaShieldRules.Action.STATUS)) return false;
        state(target).fireFreeUntil = now + 20;
        return true;
    }
    /** Preserve the view's read semantics while intercepting hostile iterator/collection removal. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static Collection guardEffects(final Collection effects, Object object) {
        if (!(object instanceof EntityLivingBase) || !active((EntityLivingBase)object)) return effects;
        final EntityLivingBase target = (EntityLivingBase)object;
        return new AbstractCollection() {
            public int size() { return effects.size(); }
            public boolean contains(Object value) { return effects.contains(value); }
            public void clear() { if (!preventClear(target)) effects.clear(); }
            public boolean remove(Object value) {
                if (!effects.contains(value)) return false;
                return !(value instanceof PotionEffect && preventRemove(target, ((PotionEffect)value).getPotionID()))
                    && effects.remove(value);
            }
            public Iterator iterator() {
                final Iterator delegate = effects.iterator();
                return new Iterator() {
                    Object current; boolean removable;
                    public boolean hasNext() { return delegate.hasNext(); }
                    public Object next() { current = delegate.next(); removable = true; return current; }
                    public void remove() {
                        if (!removable) throw new IllegalStateException();
                        removable = false;
                        if (!(current instanceof PotionEffect) || !preventRemove(target, ((PotionEffect)current).getPotionID())) delegate.remove();
                    }
                };
            }
        };
    }
}

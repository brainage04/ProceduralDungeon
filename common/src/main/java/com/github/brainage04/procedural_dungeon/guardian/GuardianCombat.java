package com.github.brainage04.procedural_dungeon.guardian;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * How a guardian answers a party that hits it from outside its own melee reach.
 *
 * <p>A guardian's own reach is about 1.4 blocks while a player's sword reaches 3.0, so a party that
 * keeps its distance is never in danger from one: the owner's floors 4 and 5 were exactly that.
 * Three hits from outside the guardian's reach within {@link #WINDOW_TICKS} make it answer, at most
 * once per {@link #ANSWER_COOLDOWN_TICKS}. The boss fires a soul shockwave at every player within
 * {@link #SHOCKWAVE_RADIUS} blocks; the miniboss charges with Speed and a short leap.
 *
 * <p>Guardians are answered here rather than by new AI goals: the pulse and the charge are plain
 * effects, so the outcome does not depend on pathfinding and a GameTest can measure it.
 */
public final class GuardianCombat {
    /** Hits from outside the guardian's reach that provoke an answer. */
    public static final int HITS_TO_ANSWER = 3;

    /** Ticks those hits must land inside. */
    public static final int WINDOW_TICKS = 100;

    /** Ticks before the guardian answers again. */
    public static final int ANSWER_COOLDOWN_TICKS = 100;

    /** Blocks the boss's shockwave reaches. */
    public static final double SHOCKWAVE_RADIUS = 5.0;

    /** Damage a shockwave deals before the guardian's tier is added: {@code 2 + tier}. */
    public static final float SHOCKWAVE_DAMAGE = 2.0F;

    /** Knockback a shockwave gives each victim. */
    public static final double SHOCKWAVE_KNOCKBACK = 0.6;

    /** Ticks the miniboss's charge lasts. */
    public static final int CHARGE_TICKS = 30;

    /** Speed the miniboss's charge adds, in blocks per tick. */
    public static final double CHARGE_IMPULSE = 0.45;

    /** Upward speed of the miniboss's charge, so it clears a block. */
    public static final double CHARGE_LIFT = 0.3;

    /** Health fraction at or below which a guardian enrages. */
    public static final float ENRAGE_HEALTH_FRACTION = 0.5F;

    /** Speed an enraged guardian adds, as a share of its base speed. */
    public static final double ENRAGE_SPEED = 0.3;

    /** Attack damage an enraged guardian adds. */
    public static final double ENRAGE_DAMAGE = 2.0;

    /**
     * The attack damage an enraged guardian's hit may reach: 19 on Hard, where every mob hit is
     * multiplied by 1.5, is 12.67 of attribute, so a full-health player with no armour survives any
     * single hit. Normal and Easy hit for less.
     */
    public static final double MAX_ENRAGED_ATTACK_DAMAGE = 19.0 / 1.5;

    /** Ticks an enraged guardian waits before it answers again. */
    public static final int ENRAGED_ANSWER_COOLDOWN_TICKS = 50;

    private static final int SHOCKWAVE_PARTICLE_COUNT = 40;
    private static final double SHOCKWAVE_PARTICLE_HORIZONTAL_SPREAD_FACTOR = 0.5;
    private static final double SHOCKWAVE_PARTICLE_VERTICAL_SPREAD = 0.5;
    private static final double SHOCKWAVE_PARTICLE_SPEED = 0.05;
    private static final double MIN_CHARGE_DIRECTION_LENGTH = 1.0E-4;

    private static final @NotNull Identifier ENRAGE_SPEED_ID =
            ProceduralDungeon.of("guardian_enrage_speed");
    private static final @NotNull Identifier ENRAGE_DAMAGE_ID =
            ProceduralDungeon.of("guardian_enrage_damage");

    private static final @NotNull Map<UUID, State> STATES = new HashMap<>();

    private GuardianCombat() {}

    /**
     * Records a hit that landed on {@code guardian} and answers it once the party has landed enough
     * of them from outside the guardian's own reach. Every guardian hit is seen here, so a hit from
     * inside its reach clears what was counted: a party that closes in is not answered.
     */
    public static void recordHit(
            final @NotNull ServerLevel level,
            final @NotNull Mob guardian,
            final @NotNull LivingEntity attacker) {
        final Optional<EnumDungeonGuardian> kind = EnumDungeonGuardian.of(guardian);
        if (kind.isEmpty() || guardian.isRemoved() || !guardian.isAlive()) {
            return;
        }
        updateEnrage(guardian);
        final State state = STATES.computeIfAbsent(guardian.getUUID(), id -> new State());
        final long now = level.getGameTime();
        if (guardian.isWithinMeleeAttackRange(attacker)) {
            state.outOfReach.clear();
            return;
        }
        state.outOfReach.addLast(now);
        while (!state.outOfReach.isEmpty() && state.outOfReach.getFirst() <= now - WINDOW_TICKS) {
            state.outOfReach.removeFirst();
        }
        if (state.outOfReach.size() < HITS_TO_ANSWER) {
            return;
        }
        final int cooldown =
                enraged(guardian) ? ENRAGED_ANSWER_COOLDOWN_TICKS : ANSWER_COOLDOWN_TICKS;
        if (state.answered && now - state.lastAnswer < cooldown) {
            return;
        }
        if (kind.get() == EnumDungeonGuardian.MINIBOSS && guardian.getTarget() == null) {
            // Nothing to charge at: keep the count, and the answer, for when it has a target.
            return;
        }
        state.outOfReach.clear();
        state.answered = true;
        state.lastAnswer = now;
        if (kind.get() == EnumDungeonGuardian.BOSS) {
            shockwave(level, guardian);
        } else {
            charge(guardian);
        }
    }

    /**
     * Enrages a guardian down to {@link #ENRAGE_HEALTH_FRACTION} of its health: it moves faster and
     * hits harder, so a fight that drags on gets more dangerous instead of staying a slow, safe
     * grind. Both modifiers are permanent, so they are saved with the guardian and a reload keeps
     * it enraged, and they are re-applied idempotently, so a guardian healed back above the line
     * loses them again. The extra damage stops short of {@link #MAX_ENRAGED_ATTACK_DAMAGE}: a
     * tier-5 guardian already hits for 18 on Hard, so its enrage adds only what keeps one hit from
     * killing a full-health player who wears nothing. A guardian past the built tiers has that cap
     * raised by its own attack bonus ({@link EnumDungeonGuardian#attackBonus(Mob)}), so it enrages
     * as much as a tier-5 one and its deep-tier hits stay harder.
     */
    public static void updateEnrage(final @NotNull Mob guardian) {
        final AttributeInstance speed = guardian.getAttribute(Attributes.MOVEMENT_SPEED);
        final AttributeInstance damage = guardian.getAttribute(Attributes.ATTACK_DAMAGE);
        if (speed == null || damage == null) {
            return;
        }
        if (guardian.getHealth() > guardian.getMaxHealth() * ENRAGE_HEALTH_FRACTION) {
            speed.removeModifier(ENRAGE_SPEED_ID);
            damage.removeModifier(ENRAGE_DAMAGE_ID);
            return;
        }
        speed.addOrReplacePermanentModifier(
                new AttributeModifier(
                        ENRAGE_SPEED_ID,
                        ENRAGE_SPEED,
                        AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        damage.removeModifier(ENRAGE_DAMAGE_ID);
        final double cap = MAX_ENRAGED_ATTACK_DAMAGE + EnumDungeonGuardian.attackBonus(guardian);
        final double bonus = Math.clamp(cap - hitDamage(guardian), 0.0, ENRAGE_DAMAGE);
        damage.addOrReplacePermanentModifier(
                new AttributeModifier(
                        ENRAGE_DAMAGE_ID, bonus, AttributeModifier.Operation.ADD_VALUE));
    }

    /**
     * The attack damage a guardian hits with before it enrages: its own attribute, and the sword in
     * its hand and its deep-tier bonus whether or not it has ticked since it was armed (the sword's
     * modifier only applies on the guardian's next tick).
     */
    private static double hitDamage(final @NotNull Mob guardian) {
        final double[] sword = {0.0};
        guardian.getMainHandItem()
                .forEachModifier(
                        EquipmentSlotGroup.MAINHAND,
                        (attribute, modifier, display) -> {
                            if (attribute.equals(Attributes.ATTACK_DAMAGE)
                                    && modifier.operation()
                                            == AttributeModifier.Operation.ADD_VALUE) {
                                sword[0] += modifier.amount();
                            }
                        });
        return Math.max(
                guardian.getAttributeValue(Attributes.ATTACK_DAMAGE),
                guardian.getAttributeBaseValue(Attributes.ATTACK_DAMAGE)
                        + sword[0]
                        + EnumDungeonGuardian.attackBonus(guardian));
    }

    /** Whether a guardian is enraged, read from the modifier the enrage applies. */
    public static boolean enraged(final @NotNull Mob guardian) {
        final AttributeInstance speed = guardian.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && speed.hasModifier(ENRAGE_SPEED_ID);
    }

    /** Drops what was recorded for a guardian that is gone. */
    public static void forget(final @NotNull Mob guardian) {
        STATES.remove(guardian.getUUID());
    }

    /** How many guardians have a record, for tests and diagnostics. */
    public static int tracked() {
        return STATES.size();
    }

    /** Drops every record, when the server stops. */
    public static void clear() {
        STATES.clear();
    }

    /**
     * The boss's answer: every player within {@link #SHOCKWAVE_RADIUS} blocks takes {@code 2 +
     * tier} damage through the normal hurt path and is knocked away from the boss.
     */
    private static void shockwave(final @NotNull ServerLevel level, final @NotNull Mob guardian) {
        final float damage = SHOCKWAVE_DAMAGE + EnumDungeonGuardian.tier(guardian);
        final DamageSource source = level.damageSources().mobAttack(guardian);
        final List<Player> victims =
                new ArrayList<>(
                        level.getEntitiesOfClass(
                                Player.class,
                                guardian.getBoundingBox().inflate(SHOCKWAVE_RADIUS),
                                player -> player.isAlive() && !player.isSpectator()));
        for (final Player player : victims) {
            // Vanilla's knockback pushes its victim along the negative of the vector it is given,
            // which is meant to point from the victim to the attacker, as an attack's own does.
            final double dx = guardian.getX() - player.getX();
            final double dz = guardian.getZ() - player.getZ();
            player.hurtServer(level, source, damage);
            player.knockback(SHOCKWAVE_KNOCKBACK, dx, dz, source, damage);
        }
        level.sendParticles(
                ParticleTypes.SOUL,
                guardian.getX(),
                guardian.getY() + 1.0,
                guardian.getZ(),
                SHOCKWAVE_PARTICLE_COUNT,
                SHOCKWAVE_RADIUS * SHOCKWAVE_PARTICLE_HORIZONTAL_SPREAD_FACTOR,
                SHOCKWAVE_PARTICLE_VERTICAL_SPREAD,
                SHOCKWAVE_RADIUS * SHOCKWAVE_PARTICLE_HORIZONTAL_SPREAD_FACTOR,
                SHOCKWAVE_PARTICLE_SPEED);
    }

    /** The miniboss's answer: Speed and a short leap toward its target. */
    private static void charge(final @NotNull Mob guardian) {
        final LivingEntity target = guardian.getTarget();
        if (target == null) {
            return;
        }
        guardian.addEffect(new MobEffectInstance(MobEffects.SPEED, CHARGE_TICKS, 1));
        final double dx = target.getX() - guardian.getX();
        final double dz = target.getZ() - guardian.getZ();
        final double length = Math.max(MIN_CHARGE_DIRECTION_LENGTH, Math.sqrt(dx * dx + dz * dz));
        guardian.setDeltaMovement(
                guardian.getDeltaMovement().x + dx / length * CHARGE_IMPULSE,
                CHARGE_LIFT,
                guardian.getDeltaMovement().z + dz / length * CHARGE_IMPULSE);
        guardian.needsSync = true;
    }

    /** One guardian's unanswered hits from outside its reach and when it last answered. */
    private static final class State {
        private final @NotNull ArrayDeque<Long> outOfReach = new ArrayDeque<>();
        private long lastAnswer;
        private boolean answered;
    }
}

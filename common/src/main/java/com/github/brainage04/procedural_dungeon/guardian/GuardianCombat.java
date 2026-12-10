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

public final class GuardianCombat {
    public static final int HITS_TO_ANSWER = 3;

    public static final int WINDOW_TICKS = 100;

    public static final int ANSWER_COOLDOWN_TICKS = 100;

    public static final double SHOCKWAVE_RADIUS = 5.0;

    public static final float SHOCKWAVE_DAMAGE = 2.0F;

    public static final double SHOCKWAVE_KNOCKBACK = 0.6;

    public static final int CHARGE_TICKS = 30;

    public static final double CHARGE_IMPULSE = 0.45;

    public static final double CHARGE_LIFT = 0.3;

    public static final float ENRAGE_HEALTH_FRACTION = 0.5F;

    public static final double ENRAGE_SPEED = 0.3;

    public static final double ENRAGE_DAMAGE = 2.0;

    public static final double MAX_ENRAGED_ATTACK_DAMAGE = 19.0 / 1.5;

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

    public static boolean enraged(final @NotNull Mob guardian) {
        final AttributeInstance speed = guardian.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && speed.hasModifier(ENRAGE_SPEED_ID);
    }

    public static void forget(final @NotNull Mob guardian) {
        STATES.remove(guardian.getUUID());
    }

    public static int tracked() {
        return STATES.size();
    }

    public static void clear() {
        STATES.clear();
    }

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

    private static final class State {
        private final @NotNull ArrayDeque<Long> outOfReach = new ArrayDeque<>();
        private long lastAnswer;
        private boolean answered;
    }
}

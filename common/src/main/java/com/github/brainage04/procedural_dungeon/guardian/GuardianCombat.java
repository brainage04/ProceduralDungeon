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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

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

    private static final Map<UUID, State> STATES = new HashMap<>();

    private GuardianCombat() {}

    /**
     * Records a hit that landed on {@code guardian} and answers it once the party has landed
     * enough of them from outside the guardian's own reach. Every guardian hit is seen here, so a
     * hit from inside its reach clears what was counted: a party that closes in is not answered.
     */
    public static void recordHit(ServerLevel level, Mob guardian, LivingEntity attacker) {
        Optional<DungeonGuardian> kind = DungeonGuardian.of(guardian);
        if (kind.isEmpty() || guardian.isRemoved()) {
            return;
        }
        State state = STATES.computeIfAbsent(guardian.getUUID(), id -> new State());
        long now = level.getGameTime();
        if (guardian.isWithinMeleeAttackRange(attacker)) {
            state.outOfReach.clear();
            return;
        }
        state.outOfReach.addLast(now);
        while (!state.outOfReach.isEmpty()
                && state.outOfReach.getFirst() <= now - WINDOW_TICKS) {
            state.outOfReach.removeFirst();
        }
        if (state.outOfReach.size() < HITS_TO_ANSWER) {
            return;
        }
        if (state.answered && now - state.lastAnswer < ANSWER_COOLDOWN_TICKS) {
            return;
        }
        state.outOfReach.clear();
        state.answered = true;
        state.lastAnswer = now;
        if (kind.get() == DungeonGuardian.BOSS) {
            shockwave(level, guardian);
        } else {
            charge(guardian);
        }
    }

    /** Drops what was recorded for a guardian that is gone. */
    public static void forget(Mob guardian) {
        STATES.remove(guardian.getUUID());
    }

    /** Drops every record, when the server stops. */
    public static void clear() {
        STATES.clear();
    }

    /**
     * The boss's answer: every player within {@link #SHOCKWAVE_RADIUS} blocks takes
     * {@code 2 + tier} damage through the normal hurt path and is knocked away from the boss.
     */
    private static void shockwave(ServerLevel level, Mob guardian) {
        float damage = SHOCKWAVE_DAMAGE + DungeonGuardian.tier(guardian);
        DamageSource source = level.damageSources().mobAttack(guardian);
        List<Player> victims =
                new ArrayList<>(
                        level.getEntitiesOfClass(
                                Player.class,
                                guardian.getBoundingBox().inflate(SHOCKWAVE_RADIUS),
                                player -> player.isAlive() && !player.isSpectator()));
        for (Player player : victims) {
            double dx = player.getX() - guardian.getX();
            double dz = player.getZ() - guardian.getZ();
            player.hurtServer(level, source, damage);
            player.knockback(SHOCKWAVE_KNOCKBACK, dx, dz, source, damage);
        }
        level.sendParticles(
                ParticleTypes.SOUL,
                guardian.getX(),
                guardian.getY() + 1.0,
                guardian.getZ(),
                40,
                SHOCKWAVE_RADIUS * 0.5,
                0.5,
                SHOCKWAVE_RADIUS * 0.5,
                0.05);
    }

    /** The miniboss's answer: Speed and a short leap toward its target. */
    private static void charge(Mob guardian) {
        LivingEntity target = guardian.getTarget();
        if (target == null) {
            return;
        }
        guardian.addEffect(new MobEffectInstance(MobEffects.SPEED, CHARGE_TICKS, 1));
        double dx = target.getX() - guardian.getX();
        double dz = target.getZ() - guardian.getZ();
        double length = Math.max(1.0E-4, Math.sqrt(dx * dx + dz * dz));
        guardian.setDeltaMovement(
                guardian.getDeltaMovement().x + dx / length * CHARGE_IMPULSE,
                CHARGE_LIFT,
                guardian.getDeltaMovement().z + dz / length * CHARGE_IMPULSE);
        guardian.needsSync = true;
    }

    /** One guardian's unanswered hits from outside its reach and when it last answered. */
    private static final class State {
        private final ArrayDeque<Long> outOfReach = new ArrayDeque<>();
        private long lastAnswer;
        private boolean answered;
    }
}

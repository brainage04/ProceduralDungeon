package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.guardian.EnumDungeonGuardian;
import com.github.brainage04.procedural_dungeon.guardian.GuardianCombat;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * What a guardian does when a party hits it from outside its own reach, measured one rule at a
 * time: the hits are reported to {@link GuardianCombat} directly, so no pathfinding or timing of a
 * real fight decides the outcome. Each test names the rule it holds.
 */
public enum GuardianAnswerGameTests {
    ;

    /** Blocks between a guardian and a player who hits it from outside its reach. */
    private static final double FAR = 3.2;

    /** Blocks between a guardian and a player standing inside its reach. */
    private static final double NEAR = 1.0;

    public static @NotNull List<DungeonGameTestSuite.TestCase> tests() {
        return List.of(
                new DungeonGameTestSuite.TestCase(
                        "boss_shockwave_pushes_players_away_from_the_boss",
                        GuardianAnswerGameTests::bossShockwavePushesPlayersAwayFromTheBoss),
                new DungeonGameTestSuite.TestCase(
                        "enraged_guardians_never_kill_a_full_health_player_in_one_hit",
                        GuardianAnswerGameTests
                                ::enragedGuardiansNeverKillAFullHealthPlayerInOneHit),
                new DungeonGameTestSuite.TestCase(
                        "guardian_records_are_freed_on_every_way_out",
                        GuardianAnswerGameTests::guardianRecordsAreFreedOnEveryWayOut),
                new DungeonGameTestSuite.TestCase(
                        "miniboss_keeps_its_answer_until_it_has_a_target",
                        GuardianAnswerGameTests::minibossKeepsItsAnswerUntilItHasATarget),
                new DungeonGameTestSuite.TestCase(
                        "enraged_guardian_stays_enraged_after_a_reload",
                        GuardianAnswerGameTests::enragedGuardianStaysEnragedAfterAReload),
                new DungeonGameTestSuite.TestCase(
                        "shockwave_damage_grows_with_the_boss_tier",
                        GuardianAnswerGameTests::shockwaveDamageGrowsWithTheBossTier),
                new DungeonGameTestSuite.TestCase(
                        "a_hit_from_inside_its_reach_clears_the_count",
                        GuardianAnswerGameTests::aHitFromInsideItsReachClearsTheCount),
                new DungeonGameTestSuite.TestCase(
                        "an_enraged_guardian_answers_again_sooner",
                        GuardianAnswerGameTests::anEnragedGuardianAnswersAgainSooner),
                new DungeonGameTestSuite.TestCase(
                        "a_healed_guardian_is_no_longer_enraged",
                        GuardianAnswerGameTests::aHealedGuardianIsNoLongerEnraged),
                new DungeonGameTestSuite.TestCase(
                        "miniboss_charges_at_its_target",
                        GuardianAnswerGameTests::minibossChargesAtItsTarget));
    }

    /**
     * The boss's shockwave pushes a player away from the boss, on either side of it: vanilla's
     * knockback runs along the negative of the vector it is given, so a vector that points the
     * wrong way drags the player into the melee reach the party was keeping out of.
     */
    public static void bossShockwavePushesPlayersAwayFromTheBoss(
            final @NotNull GameTestHelper helper) {
        withBoss(
                helper,
                3,
                (boss, player) -> {
                    for (final double side : new double[] {1.0, -1.0}) {
                        placePlayer(boss, player, side * FAR);
                        player.setDeltaMovement(Vec3.ZERO);
                        player.setHealth(20.0F);
                        player.damageCooldownTime = 0;
                        hitFromOutOfReach(helper, boss, player, GuardianCombat.HITS_TO_ANSWER);
                        helper.assertTrue(
                                player.getHealth() < 20.0F,
                                "The shockwave must have hit the player at "
                                        + side * FAR
                                        + " blocks, health "
                                        + player.getHealth());
                        final double pushed = player.getDeltaMovement().x * side;
                        helper.assertTrue(
                                pushed > 0.3,
                                "The shockwave must push a player standing "
                                        + (side > 0 ? "east" : "west")
                                        + " of the boss away from it by more than 0.3 blocks a"
                                        + " tick, but the push along the way out was "
                                        + pushed);
                        GuardianCombat.forget(boss);
                    }
                    helper.succeed();
                });
    }

    /**
     * An enraged guardian's hit stops short of killing a full-health player who wears nothing, on
     * Hard where every mob hit is half as much again: a tier-5 miniboss hits for 18 there before it
     * enrages, and +2 attack damage on top was 21. Each kind at each tier is enraged, ticked so its
     * sword's modifier applies, and made to hit a player at 20 health.
     */
    public static void enragedGuardiansNeverKillAFullHealthPlayerInOneHit(
            final @NotNull GameTestHelper helper) {
        withPlayer(
                helper,
                player -> {
                    final ServerLevel level = helper.getLevel();
                    level.getServer().setDifficulty(Difficulty.HARD, true);
                    for (final EnumDungeonGuardian kind : EnumDungeonGuardian.values()) {
                        for (int tier = 1; tier <= 5; tier++) {
                            final Mob guardian = spawn(helper, kind, tier);
                            guardian.tick();
                            final float calm = hitDamage(level, guardian, player);
                            guardian.setHealth(guardian.getMaxHealth() * 0.4F);
                            GuardianCombat.updateEnrage(guardian);
                            helper.assertTrue(
                                    GuardianCombat.enraged(guardian),
                                    "A " + kind + " at 40% health must be enraged");
                            final float enraged = hitDamage(level, guardian, player);
                            helper.assertTrue(
                                    enraged <= 19.0F,
                                    "An enraged tier-"
                                            + tier
                                            + " "
                                            + kind
                                            + " must not kill a full-health player in one hit on"
                                            + " Hard, but it hits for "
                                            + enraged);
                            helper.assertTrue(
                                    enraged >= calm,
                                    "An enraged tier-"
                                            + tier
                                            + " "
                                            + kind
                                            + " must hit at least as hard as it did before: "
                                            + calm
                                            + " then "
                                            + enraged);
                            if (tier == 1) {
                                helper.assertTrue(
                                        enraged >= calm + 3.0F,
                                        "A tier-1 "
                                                + kind
                                                + " has room under the cap, so its enrage must add"
                                                + " its full 2 attack damage (3 on Hard): "
                                                + calm
                                                + " then "
                                                + enraged);
                            }
                            guardian.discard();
                        }
                    }
                    level.getServer().setDifficulty(Difficulty.NORMAL, true);
                    helper.succeed();
                });
    }

    /**
     * A guardian's record of unanswered hits is freed when the guardian is: killed by the very hit
     * that was being counted, discarded, or unloaded with its chunk. The record used to live until
     * the server stopped, and the lethal hit even put a dead boss's record back.
     */
    public static void guardianRecordsAreFreedOnEveryWayOut(final @NotNull GameTestHelper helper) {
        withPlayer(
                helper,
                player -> {
                    final ServerLevel level = helper.getLevel();
                    final int before = GuardianCombat.tracked();
                    final Mob killed = spawn(helper, EnumDungeonGuardian.BOSS, 1);
                    placePlayer(killed, player, FAR);
                    hitFromOutOfReach(helper, killed, player, 2);
                    helper.assertTrue(
                            GuardianCombat.tracked() == before + 1,
                            "A hit guardian must have a record: " + GuardianCombat.tracked());
                    killed.hurtServer(
                            level, level.damageSources().playerAttack(player), 100_000.0F);
                    helper.assertTrue(!killed.isAlive(), "The lethal hit must kill the boss");
                    helper.assertTrue(
                            GuardianCombat.tracked() == before,
                            "A guardian killed by a counted hit must leave no record, but "
                                    + (GuardianCombat.tracked() - before)
                                    + " remain");
                    for (final Entity.RemovalReason reason :
                            List.of(
                                    Entity.RemovalReason.DISCARDED,
                                    Entity.RemovalReason.UNLOADED_TO_CHUNK)) {
                        final Mob gone = spawn(helper, EnumDungeonGuardian.MINIBOSS, 1);
                        hitFromOutOfReach(helper, gone, player, 1);
                        helper.assertTrue(
                                GuardianCombat.tracked() == before + 1,
                                "A hit miniboss must have a record: " + GuardianCombat.tracked());
                        gone.setRemoved(reason);
                        helper.assertTrue(
                                GuardianCombat.tracked() == before,
                                "A guardian removed as "
                                        + reason
                                        + " must leave no record, but "
                                        + (GuardianCombat.tracked() - before)
                                        + " remain");
                    }
                    helper.succeed();
                });
    }

    /**
     * A miniboss with nothing to charge at does not spend its answer: the hits it took stay counted
     * and its cooldown stays unstarted, so the party gets the charge it earned the moment the
     * miniboss has a target, instead of a free window.
     */
    public static void minibossKeepsItsAnswerUntilItHasATarget(
            final @NotNull GameTestHelper helper) {
        with(
                helper,
                EnumDungeonGuardian.MINIBOSS,
                2,
                (miniboss, player) -> {
                    placePlayer(miniboss, player, FAR);
                    miniboss.setTarget(null);
                    hitFromOutOfReach(helper, miniboss, player, GuardianCombat.HITS_TO_ANSWER);
                    helper.assertTrue(
                            !miniboss.hasEffect(MobEffects.SPEED)
                                    && miniboss.getDeltaMovement().horizontalDistance() < 0.01,
                            "A miniboss with no target has nothing to charge at");
                    miniboss.setTarget(player);
                    hitFromOutOfReach(helper, miniboss, player, 1);
                    helper.assertTrue(
                            miniboss.hasEffect(MobEffects.SPEED)
                                    && miniboss.getDeltaMovement().x
                                            >= GuardianCombat.CHARGE_IMPULSE * 0.9,
                            "A miniboss that gains a target after the hits it counted must charge"
                                    + " on the next one, but speed="
                                    + miniboss.hasEffect(MobEffects.SPEED)
                                    + ", push="
                                    + miniboss.getDeltaMovement().x);
                    helper.succeed();
                });
    }

    /**
     * An enraged guardian that is saved and loaded is still enraged: its speed and damage bonuses
     * are saved with it, where transient ones came back calm until its next hit.
     */
    public static void enragedGuardianStaysEnragedAfterAReload(
            final @NotNull GameTestHelper helper) {
        withPlayer(
                helper,
                player -> {
                    final ServerLevel level = helper.getLevel();
                    final Mob boss = spawn(helper, EnumDungeonGuardian.BOSS, 1);
                    final double calmSpeed = boss.getAttributeValue(Attributes.MOVEMENT_SPEED);
                    final double calmDamage = boss.getAttributeValue(Attributes.ATTACK_DAMAGE);
                    boss.setHealth(boss.getMaxHealth() * 0.4F);
                    GuardianCombat.updateEnrage(boss);
                    final Mob back = DungeonGameTestSuite.reloaded(level, boss);
                    helper.assertTrue(
                            back.getAttributeValue(Attributes.MOVEMENT_SPEED) > calmSpeed,
                            "A reloaded enraged boss must still be faster: calm "
                                    + calmSpeed
                                    + ", now "
                                    + back.getAttributeValue(Attributes.MOVEMENT_SPEED));
                    helper.assertTrue(
                            back.getAttributeValue(Attributes.ATTACK_DAMAGE) >= calmDamage + 2.0,
                            "A reloaded enraged boss must still hit harder: calm "
                                    + calmDamage
                                    + ", now "
                                    + back.getAttributeValue(Attributes.ATTACK_DAMAGE));
                    helper.assertTrue(
                            GuardianCombat.enraged(back),
                            "A reloaded enraged boss must still report itself enraged");
                    helper.succeed();
                });
    }

    /**
     * The shockwave's damage is {@code 2 + tier} at every tier: 3 at tier 1, 7 at tier 5, through
     * the normal hurt path on Normal, where a mob's damage is not scaled.
     */
    public static void shockwaveDamageGrowsWithTheBossTier(final @NotNull GameTestHelper helper) {
        withPlayer(
                helper,
                player -> {
                    for (final int tier : new int[] {1, 5}) {
                        final Mob boss = spawn(helper, EnumDungeonGuardian.BOSS, tier);
                        placePlayer(boss, player, FAR);
                        player.setHealth(20.0F);
                        player.damageCooldownTime = 0;
                        hitFromOutOfReach(helper, boss, player, GuardianCombat.HITS_TO_ANSWER);
                        final float lost = 20.0F - player.getHealth();
                        helper.assertTrue(
                                lost == GuardianCombat.SHOCKWAVE_DAMAGE + tier,
                                "A tier-"
                                        + tier
                                        + " shockwave must deal "
                                        + (GuardianCombat.SHOCKWAVE_DAMAGE + tier)
                                        + " damage, but dealt "
                                        + lost);
                        boss.discard();
                    }
                    helper.succeed();
                });
    }

    /**
     * A hit from inside the guardian's own reach clears the hits counted from outside it: a party
     * that closes in is not answered with the long-range answer for hits it landed up close.
     */
    public static void aHitFromInsideItsReachClearsTheCount(final @NotNull GameTestHelper helper) {
        withBoss(
                helper,
                2,
                (boss, player) -> {
                    final int needed = GuardianCombat.HITS_TO_ANSWER;
                    placePlayer(boss, player, FAR);
                    hitFromOutOfReach(helper, boss, player, needed - 1);
                    placePlayer(boss, player, NEAR);
                    hitFromOutOfReach(helper, boss, player, 1);
                    placePlayer(boss, player, FAR);
                    hitFromOutOfReach(helper, boss, player, needed - 1);
                    helper.assertTrue(
                            player.getHealth() == 20.0F,
                            "Hits counted before one from inside the reach must not count after"
                                    + " it, but the shockwave fired: health "
                                    + player.getHealth());
                    hitFromOutOfReach(helper, boss, player, 1);
                    helper.assertTrue(
                            player.getHealth() < 20.0F,
                            "The third hit from outside the reach after that must be answered");
                    helper.succeed();
                });
    }

    /**
     * An enraged guardian answers again after {@link GuardianCombat#ENRAGED_ANSWER_COOLDOWN_TICKS}
     * ticks, where a calm one waits {@link GuardianCombat#ANSWER_COOLDOWN_TICKS}: 60 ticks after
     * its first answer the enraged boss answers a second time and the calm one does not.
     */
    public static void anEnragedGuardianAnswersAgainSooner(final @NotNull GameTestHelper helper) {
        withBoss(
                helper,
                2,
                (boss, player) -> {
                    boss.setHealth(boss.getMaxHealth() * 0.4F);
                    answerTwice(
                            helper,
                            boss,
                            player,
                            true,
                            () -> {
                                boss.discard();
                                final Mob calm = spawn(helper, EnumDungeonGuardian.BOSS, 2);
                                answerTwice(helper, calm, player, false, helper::succeed);
                            });
                });
    }

    /**
     * Answers {@code guardian} once, 60 ticks later hits it again, and checks for a second answer.
     */
    private static void answerTwice(
            final @NotNull GameTestHelper helper,
            final @NotNull Mob guardian,
            final @NotNull ServerPlayer player,
            final boolean expectSecond,
            final @NotNull Runnable then) {
        placePlayer(guardian, player, FAR);
        player.setHealth(20.0F);
        player.damageCooldownTime = 0;
        hitFromOutOfReach(helper, guardian, player, GuardianCombat.HITS_TO_ANSWER);
        helper.assertTrue(player.getHealth() < 20.0F, "The first answer must fire");
        helper.runAfterDelay(
                60,
                () -> {
                    player.setHealth(20.0F);
                    player.damageCooldownTime = 0;
                    hitFromOutOfReach(helper, guardian, player, GuardianCombat.HITS_TO_ANSWER);
                    helper.assertTrue(
                            (player.getHealth() < 20.0F) == expectSecond,
                            "60 ticks after an answer a "
                                    + (expectSecond ? "enraged" : "calm")
                                    + " guardian must "
                                    + (expectSecond ? "" : "not ")
                                    + "answer again, health "
                                    + player.getHealth());
                    then.run();
                });
    }

    /** A guardian healed back above half its health loses its enrage. */
    public static void aHealedGuardianIsNoLongerEnraged(final @NotNull GameTestHelper helper) {
        withBoss(
                helper,
                1,
                (boss, player) -> {
                    final double calmSpeed = boss.getAttributeValue(Attributes.MOVEMENT_SPEED);
                    final double calmDamage = boss.getAttributeValue(Attributes.ATTACK_DAMAGE);
                    boss.setHealth(boss.getMaxHealth() * 0.4F);
                    GuardianCombat.updateEnrage(boss);
                    helper.assertTrue(GuardianCombat.enraged(boss), "The boss must enrage first");
                    boss.setHealth(boss.getMaxHealth());
                    placePlayer(boss, player, FAR);
                    hitFromOutOfReach(helper, boss, player, 1);
                    helper.assertTrue(
                            !GuardianCombat.enraged(boss)
                                    && boss.getAttributeValue(Attributes.MOVEMENT_SPEED)
                                            == calmSpeed
                                    && boss.getAttributeValue(Attributes.ATTACK_DAMAGE)
                                            == calmDamage,
                            "A guardian healed above half its health must lose its enrage: speed "
                                    + boss.getAttributeValue(Attributes.MOVEMENT_SPEED)
                                    + " (calm "
                                    + calmSpeed
                                    + "), damage "
                                    + boss.getAttributeValue(Attributes.ATTACK_DAMAGE)
                                    + " (calm "
                                    + calmDamage
                                    + ")");
                    helper.succeed();
                });
    }

    /**
     * The miniboss answers with a charge: Speed II and an impulse toward its target, and no
     * shockwave, so the party standing outside its reach takes no damage from the answer itself.
     */
    public static void minibossChargesAtItsTarget(final @NotNull GameTestHelper helper) {
        with(
                helper,
                EnumDungeonGuardian.MINIBOSS,
                2,
                (miniboss, player) -> {
                    placePlayer(miniboss, player, FAR);
                    miniboss.setTarget(player);
                    hitFromOutOfReach(helper, miniboss, player, GuardianCombat.HITS_TO_ANSWER);
                    final MobEffectInstance speed = miniboss.getEffect(MobEffects.SPEED);
                    helper.assertTrue(
                            speed != null && speed.getAmplifier() == 1,
                            "The miniboss's answer must give it Speed II");
                    helper.assertTrue(
                            miniboss.getDeltaMovement().x >= GuardianCombat.CHARGE_IMPULSE * 0.9
                                    && miniboss.getDeltaMovement().y
                                            >= GuardianCombat.CHARGE_LIFT * 0.9,
                            "The miniboss must lunge toward its target, but moves "
                                    + miniboss.getDeltaMovement());
                    helper.assertTrue(
                            player.getHealth() == 20.0F,
                            "The miniboss's answer is a charge, not a shockwave: health "
                                    + player.getHealth());
                    helper.succeed();
                });
    }

    /**
     * The health one hit from {@code guardian} takes off a full-health player standing next to it.
     */
    private static float hitDamage(
            final @NotNull ServerLevel level,
            final @NotNull Mob guardian,
            final @NotNull ServerPlayer player) {
        player.teleportTo(guardian.getX() + NEAR, guardian.getY(), guardian.getZ());
        player.setHealth(20.0F);
        player.damageCooldownTime = 0;
        player.removeAllEffects();
        guardian.doHurtTarget(level, player);
        return 20.0F - player.getHealth();
    }

    /**
     * Reports {@code hits} hits on {@code guardian} from {@code player}, who stands outside its
     * reach.
     */
    private static void hitFromOutOfReach(
            final @NotNull GameTestHelper helper,
            final @NotNull Mob guardian,
            final @NotNull ServerPlayer player,
            final int hits) {
        for (int hit = 0; hit < hits; hit++) {
            GuardianCombat.recordHit(helper.getLevel(), guardian, player);
        }
    }

    /**
     * Puts {@code player} {@code eastOfGuardian} blocks east of {@code guardian}, level with it.
     */
    private static void placePlayer(
            final @NotNull Mob guardian,
            final @NotNull ServerPlayer player,
            final double eastOfGuardian) {
        player.teleportTo(guardian.getX() + eastOfGuardian, guardian.getY(), guardian.getZ());
    }

    /** Runs {@code body} with a tier-{@code tier} boss and a vulnerable survival player. */
    private static void withBoss(
            final @NotNull GameTestHelper helper,
            final int tier,
            final @NotNull BiConsumer<Mob, ServerPlayer> body) {
        with(helper, EnumDungeonGuardian.BOSS, tier, body);
    }

    /**
     * Runs {@code body} with a guardian of {@code kind} and a vulnerable survival player. The
     * guardian has no AI and no gravity, so it stays where it is put; the world is on Normal, where
     * a mob hit is its attack damage unchanged.
     */
    private static void with(
            final @NotNull GameTestHelper helper,
            final @NotNull EnumDungeonGuardian kind,
            final int tier,
            final @NotNull BiConsumer<Mob, ServerPlayer> body) {
        withPlayer(helper, player -> body.accept(spawn(helper, kind, tier), player));
    }

    /** Runs {@code body} with a vulnerable survival player, once the world is on Normal. */
    private static void withPlayer(
            final @NotNull GameTestHelper helper, final @NotNull Consumer<ServerPlayer> body) {
        helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
        final ServerPlayer player = GameTestPlayers.mockSurvivalPlayerInLevel(helper);
        player.getAbilities().invulnerable = false;
        whenVulnerable(helper, player, 0, () -> body.accept(player));
    }

    /** A tier-{@code tier} guardian of {@code kind} with no AI and no gravity, where it is put. */
    private static @NotNull Mob spawn(
            final @NotNull GameTestHelper helper,
            final @NotNull EnumDungeonGuardian kind,
            final int tier) {
        final BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        final Mob guardian =
                kind.spawn(helper.getLevel(), pos, Rotation.NONE, tier)
                        .orElseThrow(() -> new AssertionError("A " + kind + " must spawn"));
        guardian.setNoAi(true);
        guardian.setNoGravity(true);
        return guardian;
    }

    /**
     * Waits out the join invulnerability a mock player carries: a player whose client never loads
     * refuses every damage source for 60 ticks, so a hit before then measures nothing.
     */
    private static void whenVulnerable(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerPlayer player,
            final int waited,
            final @NotNull Runnable action) {
        if (player.connection.hasClientLoaded()) {
            action.run();
            return;
        }
        helper.assertTrue(waited < 100, "The mock player never became vulnerable");
        helper.runAfterDelay(1, () -> whenVulnerable(helper, player, waited + 1, action));
    }
}

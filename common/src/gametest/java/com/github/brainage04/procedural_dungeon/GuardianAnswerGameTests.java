package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.guardian.DungeonGuardian;
import com.github.brainage04.procedural_dungeon.guardian.GuardianCombat;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

/**
 * What a guardian does when a party hits it from outside its own reach, measured one rule at a
 * time: the hits are reported to {@link GuardianCombat} directly, so no pathfinding or timing of a
 * real fight decides the outcome. Each test names the rule it holds.
 */
public final class GuardianAnswerGameTests {
    /** Blocks between a guardian and a player who hits it from outside its reach. */
    private static final double FAR = 3.2;

    /** Blocks between a guardian and a player standing inside its reach. */
    private static final double NEAR = 1.0;

    private GuardianAnswerGameTests() {}

    public static List<DungeonGameTestSuite.TestCase> tests() {
        return List.of(new DungeonGameTestSuite.TestCase("boss_shockwave_pushes_players_away_from_the_boss", GuardianAnswerGameTests::bossShockwavePushesPlayersAwayFromTheBoss),
                new DungeonGameTestSuite.TestCase("enraged_guardians_never_kill_a_full_health_player_in_one_hit", GuardianAnswerGameTests::enragedGuardiansNeverKillAFullHealthPlayerInOneHit));
    }

    /**
     * The boss's shockwave pushes a player away from the boss, on either side of it: vanilla's
     * knockback runs along the negative of the vector it is given, so a vector that points the
     * wrong way drags the player into the melee reach the party was keeping out of.
     */
    public static void bossShockwavePushesPlayersAwayFromTheBoss(GameTestHelper helper) {
        withBoss(
                helper,
                3,
                (boss, player) -> {
                    for (double side : new double[] {1.0, -1.0}) {
                        placePlayer(boss, player, side * FAR);
                        player.setDeltaMovement(Vec3.ZERO);
                        player.setHealth(20.0F);
                        player.invulnerableTime = 0;
                        hitFromOutOfReach(helper, boss, player, GuardianCombat.HITS_TO_ANSWER);
                        helper.assertTrue(
                                player.getHealth() < 20.0F,
                                "The shockwave must have hit the player at "
                                        + side * FAR
                                        + " blocks, health "
                                        + player.getHealth());
                        double pushed = player.getDeltaMovement().x * side;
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
     * Hard where every mob hit is half as much again: a tier-5 miniboss hits for 18 there before
     * it enrages, and +2 attack damage on top was 21. Each kind at each tier is enraged, ticked so
     * its sword's modifier applies, and made to hit a player at 20 health.
     */
    public static void enragedGuardiansNeverKillAFullHealthPlayerInOneHit(GameTestHelper helper) {
        withPlayer(
                helper,
                player -> {
                    ServerLevel level = helper.getLevel();
                    level.getServer().setDifficulty(Difficulty.HARD, true);
                    for (DungeonGuardian kind : DungeonGuardian.values()) {
                        for (int tier = 1; tier <= 5; tier++) {
                            Mob guardian = spawn(helper, kind, tier);
                            guardian.tick();
                            float calm = hitDamage(level, guardian, player);
                            guardian.setHealth(guardian.getMaxHealth() * 0.4F);
                            GuardianCombat.updateEnrage(guardian);
                            helper.assertTrue(
                                    GuardianCombat.enraged(guardian),
                                    "A " + kind + " at 40% health must be enraged");
                            float enraged = hitDamage(level, guardian, player);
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

    /** The health one hit from {@code guardian} takes off a full-health player standing next to it. */
    private static float hitDamage(ServerLevel level, Mob guardian, ServerPlayer player) {
        player.teleportTo(guardian.getX() + NEAR, guardian.getY(), guardian.getZ());
        player.setHealth(20.0F);
        player.invulnerableTime = 0;
        player.removeAllEffects();
        guardian.doHurtTarget(level, player);
        return 20.0F - player.getHealth();
    }

    /** Reports {@code hits} hits on {@code guardian} from {@code player}, who stands outside its reach. */
    private static void hitFromOutOfReach(
            GameTestHelper helper, Mob guardian, ServerPlayer player, int hits) {
        for (int hit = 0; hit < hits; hit++) {
            GuardianCombat.recordHit(helper.getLevel(), guardian, player);
        }
    }

    /** Puts {@code player} {@code eastOfGuardian} blocks east of {@code guardian}, level with it. */
    private static void placePlayer(Mob guardian, ServerPlayer player, double eastOfGuardian) {
        player.teleportTo(guardian.getX() + eastOfGuardian, guardian.getY(), guardian.getZ());
    }

    /** Runs {@code body} with a tier-{@code tier} boss and a vulnerable survival player. */
    private static void withBoss(
            GameTestHelper helper, int tier, BiConsumer<Mob, ServerPlayer> body) {
        with(helper, DungeonGuardian.BOSS, tier, body);
    }

    /**
     * Runs {@code body} with a guardian of {@code kind} and a vulnerable survival player. The
     * guardian has no AI and no gravity, so it stays where it is put; the world is on Normal, where
     * a mob hit is its attack damage unchanged.
     */
    private static void with(
            GameTestHelper helper,
            DungeonGuardian kind,
            int tier,
            BiConsumer<Mob, ServerPlayer> body) {
        withPlayer(helper, player -> body.accept(spawn(helper, kind, tier), player));
    }

    /** Runs {@code body} with a vulnerable survival player, once the world is on Normal. */
    private static void withPlayer(GameTestHelper helper, Consumer<ServerPlayer> body) {
        helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
        ServerPlayer player = GameTestPlayers.mockSurvivalPlayerInLevel(helper);
        player.getAbilities().invulnerable = false;
        whenVulnerable(helper, player, 0, () -> body.accept(player));
    }

    /** A tier-{@code tier} guardian of {@code kind} with no AI and no gravity, where it is put. */
    private static Mob spawn(GameTestHelper helper, DungeonGuardian kind, int tier) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        Mob guardian =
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
            GameTestHelper helper, ServerPlayer player, int waited, Runnable action) {
        if (player.connection.hasClientLoaded()) {
            action.run();
            return;
        }
        helper.assertTrue(waited < 100, "The mock player never became vulnerable");
        helper.runAfterDelay(1, () -> whenVulnerable(helper, player, waited + 1, action));
    }
}

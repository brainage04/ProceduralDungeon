package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.guardian.DungeonGuardian;
import com.github.brainage04.procedural_dungeon.guardian.GuardianCombat;
import java.util.List;
import java.util.function.BiConsumer;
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
        return List.of(new DungeonGameTestSuite.TestCase("boss_shockwave_pushes_players_away_from_the_boss", GuardianAnswerGameTests::bossShockwavePushesPlayersAwayFromTheBoss));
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
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        ServerPlayer player = GameTestPlayers.mockSurvivalPlayerInLevel(helper);
        player.getAbilities().invulnerable = false;
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        Mob guardian =
                kind.spawn(level, pos, Rotation.NONE, tier)
                        .orElseThrow(() -> new AssertionError("A " + kind + " must spawn"));
        guardian.setNoAi(true);
        guardian.setNoGravity(true);
        whenVulnerable(helper, player, 0, () -> body.accept(guardian, player));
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

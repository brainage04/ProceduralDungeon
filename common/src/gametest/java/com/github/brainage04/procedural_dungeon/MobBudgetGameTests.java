package com.github.brainage04.procedural_dungeon;

import static com.github.brainage04.procedural_dungeon.DungeonGameTestUtil.hitOnACow;

import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawnerCaps;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawners;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.lock.PuzzleWrongAnswers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;

public enum MobBudgetGameTests {
    ;

    public static @NotNull List<DungeonGameTestSuite.TestCase> tests() {
        return List.of(
                new DungeonGameTestSuite.TestCase(
                        "mob_counts_stop_at_the_budget_tier",
                        MobBudgetGameTests::mobCountsStopAtTheBudgetTier),
                new DungeonGameTestSuite.TestCase(
                        "mob_strength_keeps_growing_past_the_budget_tier",
                        MobBudgetGameTests::mobStrengthKeepsGrowingPastTheBudgetTier),
                new DungeonGameTestSuite.TestCase(
                        "tiers_one_to_five_gain_a_little_strength",
                        MobBudgetGameTests::tiersOneToFiveGainALittleStrength),
                new DungeonGameTestSuite.TestCase(
                        "forget_drops_a_tier_one_spawner_mob_too",
                        MobBudgetGameTests::forgetDropsATierOneSpawnerMobToo));
    }

    public static void mobCountsStopAtTheBudgetTier(final @NotNull GameTestHelper helper) {
        final int budget = EnumDungeonTier.MOB_BUDGET_TIER;
        final EnumDungeonTheme theme = EnumDungeonTheme.find("cobblestone").orElseThrow();
        final CompoundTag atBudget =
                DungeonSpawners.spawnerTag(theme, budget, 1, RandomSource.create(47L));
        for (final int tier : new int[] {budget + 1, 50, 100, 150}) {
            final CompoundTag deep =
                    DungeonSpawners.spawnerTag(theme, tier, 1, RandomSource.create(47L));
            for (final String count : List.of("SpawnCount", "MaxNearbyEntities", "SpawnRange")) {
                helper.assertTrue(
                        deep.getIntOr(count, -1) == atBudget.getIntOr(count, -2),
                        "A tier %d spawner's %s must stay at tier %d's %d, got %d"
                                .formatted(
                                        tier,
                                        count,
                                        budget,
                                        atBudget.getIntOr(count, -2),
                                        deep.getIntOr(count, -1)));
            }
            helper.assertTrue(
                    deep.getIntOr("RequiredPlayerRange", -1)
                                    > atBudget.getIntOr("RequiredPlayerRange", -2)
                            && deep.getIntOr("MinSpawnDelay", -1)
                                    <= atBudget.getIntOr("MinSpawnDelay", -2),
                    "A tier %d spawner must still reach further and wait less than tier %d's: %s"
                            .formatted(tier, budget, deep));
        }
        final CompoundTag below =
                DungeonSpawners.spawnerTag(theme, budget - 1, 1, RandomSource.create(47L));
        helper.assertTrue(
                atBudget.getIntOr("SpawnCount", -1) > below.getIntOr("SpawnCount", -2)
                        && atBudget.getIntOr("MaxNearbyEntities", -1)
                                > below.getIntOr("MaxNearbyEntities", -2),
                "Tier %d, the budget, must still hold more than tier %d: %s against %s"
                        .formatted(budget, budget - 1, atBudget, below));
        final int budgetCap = EnumDungeonTier.countValue(budget, t -> t.spawnerAreaMobCap);
        final int budgetWave = PuzzleWrongAnswers.waveSize(budget);
        for (final int tier : new int[] {budget, budget + 1, 50, 100}) {
            final int cap = EnumDungeonTier.countValue(tier, t -> t.spawnerAreaMobCap);
            final int wave = PuzzleWrongAnswers.waveSize(tier);
            helper.assertTrue(
                    cap == budgetCap && wave == budgetWave,
                    "A tier %d area cap and wave must stay at tier %d's %d and %d, got %d and %d"
                            .formatted(tier, budget, budgetCap, budgetWave, cap, wave));
        }
        helper.assertTrue(
                PuzzleWrongAnswers.waveSize(budget) == 60
                        && PuzzleWrongAnswers.maxLive(budget) == 120
                        && EnumDungeonTier.countValue(budget, t -> t.spawnerAreaMobCap) == 69,
                "Tier 30 keeps its own crowd: %d a wave, %d live, area cap %d"
                        .formatted(
                                PuzzleWrongAnswers.waveSize(budget),
                                PuzzleWrongAnswers.maxLive(budget),
                                EnumDungeonTier.countValue(budget, t -> t.spawnerAreaMobCap)));
        helper.succeed();
    }

    public static void mobStrengthKeepsGrowingPastTheBudgetTier(
            final @NotNull GameTestHelper helper) {
        final int budget = EnumDungeonTier.MOB_BUDGET_TIER;
        double last = 0.0;
        for (final int tier : new int[] {budget, budget + 1, 50, 100, 150}) {
            final double share = DungeonMobEffects.strengthShare(tier);
            helper.assertTrue(
                    share > last,
                    "A tier %d mob's strength must pass tier %d's, got %s and %s"
                            .formatted(tier, tier - 1, share, last));
            helper.assertTrue(
                    Math.abs(DungeonMobEffects.healthFor(tier) - (share - 1.0)) < 1.0E-9,
                    "A tier %d mob's health gain is its strength share less 1, got %s and %s"
                            .formatted(tier, DungeonMobEffects.healthFor(tier), share - 1.0));
            last = share;
        }
        helper.assertTrue(
                Math.abs(DungeonMobEffects.strengthShare(100) - 29.94) < 0.01
                        && Math.abs(DungeonMobEffects.strengthShare(150) - 66.1) < 0.01,
                "Tier 100 must ask 29.94 times a vanilla mob's strength and tier 150 66.1, got %s, %s"
                        .formatted(
                                DungeonMobEffects.strengthShare(100),
                                DungeonMobEffects.strengthShare(150)));

        final ServerLevel level = helper.getLevel();
        final BlockPos spawner = DungeonGameTestSuite.darkSpawnerRoom(level, helper);
        final ServerPlayer player =
                DungeonGameTestSuite.joinMockPlayer(helper, spawner.offset(1, 0, 0));
        DungeonGameTestSuite.whenSpawnerTicks(
                helper,
                level,
                spawner,
                () -> {
                    final float atBudget =
                            hitOnACow(
                                    level,
                                    spawner,
                                    DungeonGameTestSuite.spawnFromSpawner(
                                            level, spawner, "minecraft:zombie", budget, null));
                    final float deeper =
                            hitOnACow(
                                    level,
                                    spawner,
                                    DungeonGameTestSuite.spawnFromSpawner(
                                            level, spawner, "minecraft:zombie", 100, null));
                    helper.assertTrue(
                            deeper > atBudget * 2.0F,
                            "A tier 100 zombie's hit must pass a tier %d one's by 2 times, got %s"
                                    .formatted(budget, deeper / atBudget));
                    clearSpawnerRoom(level, spawner);
                    DungeonGameTestSuite.leaveMockPlayers(helper, player);
                    helper.succeed();
                });
    }

    public static void tiersOneToFiveGainALittleStrength(final @NotNull GameTestHelper helper) {
        final double[] share = {1.0, 1.04, 1.08, 1.12, 1.16};
        for (int tier = 1; tier <= 5; tier++) {
            helper.assertTrue(
                    Math.abs(DungeonMobEffects.strengthShare(tier) - share[tier - 1]) < 1.0E-9,
                    "A tier %d mob's strength must be %s, got %s"
                            .formatted(
                                    tier, share[tier - 1], DungeonMobEffects.strengthShare(tier)));
        }
        helper.assertTrue(
                DungeonMobEffects.armourFor(5) == 2.0 && DungeonMobEffects.speedFor(5) == 0.06,
                "Tier 5's armour and speed stay 2 and 0.06, got %s and %s"
                        .formatted(DungeonMobEffects.armourFor(5), DungeonMobEffects.speedFor(5)));

        final int[][] today = {
            {4, 8, 10},
            {8, 10, 12},
            {12, 12, 14},
            {14, 14, 16},
            {16, 16, 18},
        };
        for (int tier = 1; tier <= 5; tier++) {
            final int[] before = today[tier - 1];
            final int near = EnumDungeonTier.countValue(tier, t -> t.spawnerMaxNearbyEntities);
            final int room = EnumDungeonTier.countValue(tier, t -> t.spawnerRoomMobCap);
            final int area = EnumDungeonTier.countValue(tier, t -> t.spawnerAreaMobCap);
            final int crowd = Math.min(near, room);
            helper.assertTrue(
                    crowd == before[0] + 1 && room == before[1] + 1 && area == before[2] + 1,
                    "A tier %d crowd must be today's plus one: %d/%d/%d, got %d/%d/%d"
                            .formatted(
                                    tier,
                                    before[0] + 1,
                                    before[1] + 1,
                                    before[2] + 1,
                                    crowd,
                                    room,
                                    area));
        }

        final ServerLevel level = helper.getLevel();
        final BlockPos spawner = DungeonGameTestSuite.darkSpawnerRoom(level, helper);
        final ServerPlayer player =
                DungeonGameTestSuite.joinMockPlayer(helper, spawner.offset(1, 0, 0));
        DungeonGameTestSuite.whenSpawnerTicks(
                helper,
                level,
                spawner,
                () -> {
                    Mob five = null;
                    for (int attempt = 0; attempt < 40 && five == null; attempt++) {
                        final Mob rolled =
                                DungeonGameTestSuite.spawnFromSpawner(
                                        level, spawner, "minecraft:zombie", 5, null);
                        final AttributeInstance health = rolled.getAttribute(Attributes.MAX_HEALTH);
                        if (health != null
                                && !health.hasModifier(
                                        Identifier.withDefaultNamespace("leader_zombie_bonus"))) {
                            five = rolled;
                        }
                    }
                    helper.assertTrue(five != null, "40 tier 5 spawns all rolled a leader bonus");
                    helper.assertTrue(
                            Math.abs(five.getMaxHealth() - 20.0F * 1.16F) < 0.01F,
                            "A tier 5 zombie must have 23.2 health, got " + five.getMaxHealth());
                    final float dealt = hitOnACow(level, spawner, five);
                    helper.assertTrue(
                            Math.abs(dealt - 4.0F * 1.16F) < 0.01F,
                            "A tier 5 zombie's 4-damage hit must deal 4.64, got " + dealt);
                    clearSpawnerRoom(level, spawner);
                    DungeonGameTestSuite.leaveMockPlayers(helper, player);
                    helper.succeed();
                });
    }

    public static void forgetDropsATierOneSpawnerMobToo(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos spawner = DungeonGameTestSuite.darkSpawnerRoom(level, helper);
        final ServerPlayer player =
                DungeonGameTestSuite.joinMockPlayer(helper, spawner.offset(1, 0, 0));
        DungeonGameTestSuite.whenSpawnerTicks(
                helper,
                level,
                spawner,
                () -> {
                    final Mob shallow =
                            DungeonGameTestSuite.spawnFromSpawner(
                                    level, spawner, "minecraft:zombie", 1, null);
                    helper.assertTrue(
                            DungeonMobEffects.tierOf(shallow) == 1,
                            "A tier 1 mob carries its tier, got "
                                    + DungeonMobEffects.tierOf(shallow));
                    final BlockPos at = shallow.blockPosition();
                    ProceduralDungeonApi.forget(
                            level,
                            BoundingBox.fromCorners(at.offset(-8, -8, -8), at.offset(8, 8, 8)));
                    helper.assertTrue(
                            shallow.isRemoved(),
                            "forget must drop the tier 1 spawner mob it tagged");
                    clearSpawnerRoom(level, spawner);
                    DungeonGameTestSuite.leaveMockPlayers(helper, player);
                    helper.succeed();
                });
    }

    private static void clearSpawnerRoom(
            final @NotNull ServerLevel level, final @NotNull BlockPos spawner) {
        for (final Mob leftover :
                level.getEntitiesOfClass(
                        Mob.class, new AABB(spawner).inflate(DungeonSpawnerCaps.AREA_RADIUS))) {
            leftover.discard();
        }
        level.setBlock(spawner, Blocks.AIR.defaultBlockState(), 3);
    }
}

package com.github.brainage04.procedural_dungeon;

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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;

/**
 * The mob budget (A-1047, Thomas 16 Nov 2026: grow the count a little, stop it before a floor takes
 * the server under 20 TPS, and put every later tier into the mobs' strength). The tier and the
 * measurement behind it are {@link EnumDungeonTier#MOB_BUDGET_TIER}'s.
 *
 * <p>Every count a floor's crowd comes from stops at the budget tier, and every tier past it
 * multiplies the mobs' health and damage by that tier's own {@link EnumDungeonTier#crowdGrowth}.
 */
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

    /**
     * Every count that decides how many mobs stand stops at the budget tier: the spawner's own
     * count, its room budget, its range and the area cap a room's spawners share, and a puzzle
     * wave's size and live cap. The delays and the reach a spawner needs still grow, so a deep
     * floor's spawners are not left waiting longer than a shallow one's.
     */
    public static void mobCountsStopAtTheBudgetTier(final @NotNull GameTestHelper helper) {
        final int budget = EnumDungeonTier.MOB_BUDGET_TIER;
        final EnumDungeonTheme theme = EnumDungeonTheme.find("cobblestone").orElseThrow();
        final CompoundTag atBudget =
                DungeonSpawners.spawnerTag(theme, budget, 1, RandomSource.create(47L));
        // Past the budget, never at it: the budget tier is where the growth stops, so it must still
        // differ from the tier before it.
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
        // The budget tier's own crowd is still the curve's: 60 mobs a wave, 120 live, and an area
        // cap 50 past tier 5's 19, which is the count that stops.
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

    /**
     * Past the budget tier the crowd stops but the strength does not: a marked mob's health and the
     * damage it deals rise with every tier, by {@link EnumDungeonTier#crowdGrowth} on top of the
     * built tiers' 10% a tier, and the area cap a spawner checks is the budget's.
     */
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
        // Tier 100: 9.5 deep steps of 10% on the count curve's 3.03, so 29.94 times a vanilla mob's
        // health and damage; tier 150 asks 66.1 times.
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

    /**
     * Tiers 1-5 gain a little strength, not a different fight: 4% a tier, so 0% at tier 1, 4% at 2,
     * 8% at 3, 12% at 4 and 16% at 5. A 4-damage hit at tier 5 deals 4.64.
     */
    public static void tiersOneToFiveGainALittleStrength(final @NotNull GameTestHelper helper) {
        final double[] share = {1.0, 1.04, 1.08, 1.12, 1.16};
        for (int tier = 1; tier <= 5; tier++) {
            helper.assertTrue(
                    Math.abs(DungeonMobEffects.strengthShare(tier) - share[tier - 1]) < 1.0E-9,
                    "A tier %d mob's strength must be %s, got %s"
                            .formatted(
                                    tier, share[tier - 1], DungeonMobEffects.strengthShare(tier)));
        }
        // Tier 5 keeps today's armour and speed; only health and damage moved.
        helper.assertTrue(
                DungeonMobEffects.armourFor(5) == 2.0 && DungeonMobEffects.speedFor(5) == 0.06,
                "Tier 5's armour and speed stay 2 and 0.06, got %s and %s"
                        .formatted(DungeonMobEffects.armourFor(5), DungeonMobEffects.speedFor(5)));

        // A tier's crowd is today's plus one, at every tier of 1-5: no tier may lose mobs, and none
        // may gain more than the "a little" the owner asked for. The crowd a room really holds is
        // the room cap, clamped by the spawner's own near cap, so that is what is compared; the
        // room and area caps are their own ladders and are compared on their own.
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
                    // A zombie rolls vanilla's leader bonus on 5% of spawns at this difficulty: a
                    // random 1 to 4 times its health, ADD_MULTIPLIED_TOTAL (Zombie.java:521-529).
                    // The plain mob's numbers are what this test is about, so a leader is thrown
                    // away and rolled again. A null theme means no elite is rolled here at all
                    // (DungeonMobEffects.apply guards it on the theme), so the leader is the only
                    // thing that varies.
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

    /**
     * Every dungeon mob carries its tier tag, so {@code ProceduralDungeonApi.forget} drops a tier-1
     * spawner mob as it drops a guardian: the tag is what its predicate reads, and before the
     * budget change only summoners and mobs past the built tiers carried one.
     */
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

    /**
     * Empties the test's spawner room: the mobs it holds and the spawner block itself. A spawner
     * left standing keeps spawning after its test ends, and the mobs it makes count towards the
     * area cap of whichever test runs next on the grid, which then cannot place the mob it waits
     * for.
     */
    private static void clearSpawnerRoom(
            final @NotNull ServerLevel level, final @NotNull BlockPos spawner) {
        for (final Mob leftover :
                level.getEntitiesOfClass(
                        Mob.class, new AABB(spawner).inflate(DungeonSpawnerCaps.AREA_RADIUS))) {
            leftover.discard();
        }
        level.setBlock(spawner, Blocks.AIR.defaultBlockState(), 3);
    }

    /** The damage a {@code mob}'s 4-damage hit deals a cow that cannot die of it. */
    private static float hitOnACow(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos spawner,
            final @NotNull Mob mob) {
        final Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
        cow.snapTo(spawner.getX() + 0.5, spawner.getY() + 8, spawner.getZ() + 0.5, 0.0F, 0.0F);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        cow.setHealth(cow.getMaxHealth());
        level.addFreshEntity(cow);
        final float before = cow.getHealth();
        final DamageSource source = level.damageSources().mobAttack(mob);
        cow.hurtServer(level, source, 4.0F);
        final float dealt = before - cow.getHealth();
        cow.discard();
        return dealt;
    }
}

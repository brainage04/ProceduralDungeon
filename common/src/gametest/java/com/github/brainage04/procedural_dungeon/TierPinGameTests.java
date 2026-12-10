package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonMobEffects;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpawners;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.guardian.EnumDungeonGuardian;
import com.github.brainage04.procedural_dungeon.worldgen.processor.FusedDungeonProcessor;
import com.github.brainage04.procedural_dungeon.worldgen.structure.EnumDungeonPieceKind;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jetbrains.annotations.NotNull;

/**
 * Today's numbers of tiers 1-5, held before tiers 6-10 arrive (A-1047). Some of them are derived
 * from how many tiers {@link EnumDungeonTier} has: the book levels of the boss and miniboss chests
 * (LootTableUtils.bookLevel, given {@code DungeonTier.values().length} by the loot datagen) and the
 * difficulty floor a spawner mob's vanilla gear is rolled at ({@link
 * DungeonSpawners#difficultyFor}). Adding a tier would change those on tiers 1-5 too, so each value
 * here is written out per tier instead of being computed from the tier count.
 */
public enum TierPinGameTests {
    ;

    private static final int TIERS = 5;

    public static @NotNull List<DungeonGameTestSuite.TestCase> tests() {
        return List.of(
                new DungeonGameTestSuite.TestCase(
                        "tier_book_levels_hold_for_tiers_one_to_five",
                        TierPinGameTests::tierBookLevelsHoldForTiersOneToFive),
                new DungeonGameTestSuite.TestCase(
                        "tier_gear_floor_holds_for_tiers_one_to_five",
                        TierPinGameTests::tierGearFloorHoldsForTiersOneToFive),
                new DungeonGameTestSuite.TestCase(
                        "tier_numbers_hold_for_tiers_one_to_five",
                        TierPinGameTests::tierNumbersHoldForTiersOneToFive));
    }

    /**
     * The levels of every enchanted book and of every {@code enchant_with_levels} roll in the boss
     * and miniboss chests of tiers 1-5, as the generated tables hold them on 15 Nov 2026.
     */
    public static void tierBookLevelsHoldForTiersOneToFive(final @NotNull GameTestHelper helper) {
        final Map<String, int[]> bossBooks = new LinkedHashMap<>();
        bossBooks.put("minecraft:sharpness", new int[] {1, 2, 3, 4, 5});
        bossBooks.put("minecraft:power", new int[] {1, 2, 3, 4, 5});
        bossBooks.put("minecraft:efficiency", new int[] {1, 2, 3, 4, 5});
        bossBooks.put("minecraft:protection", new int[] {1, 2, 3, 3, 4});
        bossBooks.put("minecraft:feather_falling", new int[] {1, 2, 3, 3, 4});
        bossBooks.put("minecraft:unbreaking", new int[] {1, 2, 2, 3, 3});
        bossBooks.put("minecraft:fortune", new int[] {1, 2, 2, 3, 3});
        bossBooks.put("minecraft:looting", new int[] {1, 2, 2, 3, 3});
        bossBooks.put("minecraft:mending", new int[] {1, 1, 1, 1, 1});
        bossBooks.put("minecraft:silk_touch", new int[] {1, 1, 1, 1, 1});
        bossBooks.put("procedural_dungeon:annihilation", new int[] {1, 2, 3, 4, 5});
        bossBooks.put("procedural_dungeon:cataclysm", new int[] {1, 2, 2, 3, 3});
        bossBooks.put("procedural_dungeon:stormcaller", new int[] {1, 2, 2, 3, 3});
        bossBooks.put("procedural_dungeon:soulbound", new int[] {1, 1, 1, 1, 1});

        final Map<String, int[]> minibossBooks = new LinkedHashMap<>();
        // Over-max books: one level above vanilla's maximum on every tier.
        minibossBooks.put("minecraft:sharpness", new int[] {6, 6, 6, 6, 6});
        minibossBooks.put("minecraft:power", new int[] {6, 6, 6, 6, 6});
        minibossBooks.put("minecraft:efficiency", new int[] {6, 6, 6, 6, 6});
        minibossBooks.put("minecraft:protection", new int[] {5, 5, 5, 5, 5});
        minibossBooks.put("minecraft:feather_falling", new int[] {5, 5, 5, 5, 5});
        minibossBooks.put("minecraft:unbreaking", new int[] {4, 4, 4, 4, 4});
        minibossBooks.put("minecraft:fortune", new int[] {4, 4, 4, 4, 4});
        minibossBooks.put("minecraft:looting", new int[] {4, 4, 4, 4, 4});
        minibossBooks.put("procedural_dungeon:duelist", new int[] {1, 2, 3, 4, 5});
        minibossBooks.put("procedural_dungeon:blinding", new int[] {1, 2, 2, 3, 3});
        minibossBooks.put("procedural_dungeon:siphon", new int[] {1, 1, 2, 2, 2});
        minibossBooks.put("procedural_dungeon:bloodlust", new int[] {1, 1, 2, 2, 2});

        // The boss chest rolls a curated book's stand-in at tier × 10 and its gear at the tier's
        // levels × 2; the miniboss chest rolls its gear at the tier's levels × 1.5, rounded.
        final int[][] bossRolls = {{10, 20}, {20, 30}, {30, 40}, {40, 50}, {50, 60}};
        final int[][] minibossRolls = {{15}, {23}, {30}, {38}, {45}};

        final ServerLevel level = helper.getLevel();
        for (int tier = 1; tier <= TIERS; tier++) {
            checkTable(helper, level, "boss_room/tier_" + tier, tier, bossBooks, bossRolls);
            checkTable(
                    helper,
                    level,
                    "miniboss_room/tier_" + tier,
                    tier,
                    minibossBooks,
                    minibossRolls);
        }
        helper.succeed();
    }

    /**
     * The difficulty a tier's spawner finalizes its mobs at in an easy world: effective difficulty
     * 2.0 at tier 1, half a point more per tier, 4.0 (vanilla's hardest gear multiplier) at tier 5.
     */
    public static void tierGearFloorHoldsForTiersOneToFive(final @NotNull GameTestHelper helper) {
        final DifficultyInstance easy = new DifficultyInstance(Difficulty.EASY, 0L, 0L, 0.0F);
        final float[] effective = {2.0F, 2.5F, 3.0F, 3.5F, 4.0F};
        final float[] multiplier = {0.0F, 0.25F, 0.5F, 0.75F, 1.0F};
        for (int tier = 1; tier <= TIERS; tier++) {
            final DifficultyInstance floor = DungeonSpawners.difficultyFor(easy, tier);
            helper.assertTrue(
                    Math.abs(floor.getEffectiveDifficulty() - effective[tier - 1]) < 1.0E-6F,
                    "Tier %d must floor a mob's difficulty at %s, got %s"
                            .formatted(tier, effective[tier - 1], floor.getEffectiveDifficulty()));
            helper.assertTrue(
                    Math.abs(floor.getSpecialMultiplier() - multiplier[tier - 1]) < 1.0E-6F,
                    "Tier %d must roll vanilla gear at multiplier %s, got %s"
                            .formatted(tier, multiplier[tier - 1], floor.getSpecialMultiplier()));
        }
        helper.succeed();
    }

    /**
     * Every other per-tier number of tiers 1-5: spawner settings (tiers.json and what {@link
     * DungeonSpawners#spawnerTag} writes), loot rolls and spread, the loot-tier mix, the undead's
     * armour and speed, guardian health, the room reach and the branch limits.
     */
    public static void tierNumbersHoldForTiersOneToFive(final @NotNull GameTestHelper helper) {
        final int[] maxNearby = {5, 9, 13, 15, 17};
        final int[] playerRange = {16, 20, 24, 28, 32};
        final int[] spawnCount = {1, 2, 3, 4, 5};
        final int[] spawnRange = {4, 5, 6, 7, 8};
        final int[] minDelay = {180, 158, 135, 113, 90};
        final int[] maxDelay = {720, 585, 450, 315, 180};
        final int[] roomCap = {9, 11, 13, 15, 17};
        final int[] areaCap = {11, 13, 15, 17, 19};
        final int[] levels = {10, 15, 20, 25, 30};
        final int[] goodRolls = {1, 2, 3, 4, 5};
        final int[] badRolls = {5, 4, 3, 2, 1};
        final int[] spread = {48, 56, 64, 72, 72};
        final int[][] lootMix = {
            {80, 16, 4, 0, 0},
            {12, 70, 15, 3, 0},
            {3, 12, 70, 12, 3},
            {0, 3, 12, 70, 15},
            {0, 0, 4, 16, 80}
        };
        final double[] armour = {0.0, 0.0, 1.0, 2.0, 2.0};
        final double[] speed = {0.0, 0.0, 0.03, 0.06, 0.06};
        final double[] bossHealth = {100.0, 140.0, 180.0, 220.0, 260.0};
        final double[] minibossHealth = {45.0, 60.0, 75.0, 90.0, 105.0};
        final int[] maxRooms = {30, 50, 80, 100, 100};
        final Map<EnumDungeonPieceKind.EnumBranchRole, int[]> branches = new LinkedHashMap<>();
        branches.put(EnumDungeonPieceKind.EnumBranchRole.START, new int[] {1, 2, 3, 4, 4});
        branches.put(EnumDungeonPieceKind.EnumBranchRole.PRIMARY, new int[] {1, 2, 2, 3, 4});
        branches.put(EnumDungeonPieceKind.EnumBranchRole.SECONDARY, new int[] {1, 1, 2, 2, 3});

        for (int tier = 1; tier <= TIERS; tier++) {
            final int at = tier - 1;
            final String where = "Tier " + tier;
            final CompoundTag spawner =
                    DungeonSpawners.spawnerTag(Identifier.parse("minecraft:zombie"), tier, 1);
            equal(
                    helper,
                    where + " MaxNearbyEntities",
                    maxNearby[at],
                    spawner.getIntOr("MaxNearbyEntities", -1));
            equal(
                    helper,
                    where + " RequiredPlayerRange",
                    playerRange[at],
                    spawner.getIntOr("RequiredPlayerRange", -1));
            equal(
                    helper,
                    where + " SpawnCount",
                    spawnCount[at],
                    spawner.getIntOr("SpawnCount", -1));
            equal(
                    helper,
                    where + " SpawnRange",
                    spawnRange[at],
                    spawner.getIntOr("SpawnRange", -1));
            equal(
                    helper,
                    where + " MinSpawnDelay",
                    minDelay[at],
                    spawner.getIntOr("MinSpawnDelay", -1));
            equal(
                    helper,
                    where + " MaxSpawnDelay",
                    maxDelay[at],
                    spawner.getIntOr("MaxSpawnDelay", -1));
            equal(
                    helper,
                    where + " spawner tier tag",
                    tier,
                    spawner.getCompoundOrEmpty("SpawnData")
                            .getCompoundOrEmpty("entity")
                            .getIntOr(FusedDungeonProcessor.SPAWNER_TIER_TAG, -1));

            final EnumDungeonTier spec = EnumDungeonTier.values()[at];
            equal(helper, where + " id", tier, spec.tier);
            equal(helper, where + " room mob cap", roomCap[at], spec.spawnerRoomMobCap);
            equal(helper, where + " area mob cap", areaCap[at], spec.spawnerAreaMobCap);
            equal(helper, where + " enchantment levels", levels[at], spec.levels);
            equal(helper, where + " good rolls", goodRolls[at], spec.goodRolls);
            equal(helper, where + " bad rolls", badRolls[at], spec.badRolls);
            equal(helper, where + " spread", spread[at], spec.maxDistanceFromCenter);

            final int[] mix = new int[TIERS];
            for (final EnumDungeonTier.WeightedTier weighted : spec.weightedLootTiers()) {
                mix[weighted.tier().ordinal()] = weighted.weight();
            }
            helper.assertTrue(
                    Arrays.equals(mix, lootMix[at]),
                    where
                            + " must mix loot tiers "
                            + Arrays.toString(lootMix[at])
                            + ", got "
                            + Arrays.toString(mix));

            close(helper, where + " undead armour", armour[at], DungeonMobEffects.armourFor(tier));
            close(helper, where + " undead speed", speed[at], DungeonMobEffects.speedFor(tier));
            close(
                    helper,
                    where + " boss health",
                    bossHealth[at],
                    EnumDungeonGuardian.BOSS.maxHealth(tier));
            close(
                    helper,
                    where + " miniboss health",
                    minibossHealth[at],
                    EnumDungeonGuardian.MINIBOSS.maxHealth(tier));
            equal(helper, where + " room reach", maxRooms[at], ProceduralDungeonApi.maxRooms(tier));
            for (final Map.Entry<EnumDungeonPieceKind.EnumBranchRole, int[]> role :
                    branches.entrySet()) {
                equal(
                        helper,
                        where + " " + role.getKey() + " branch limit",
                        role.getValue()[at],
                        role.getKey().limit(tier));
            }
        }
        helper.succeed();
    }

    private static void checkTable(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull String path,
            final int tier,
            final @NotNull Map<String, int[]> books,
            final int @NotNull [][] rolls) {
        final LootTable table =
                level.getServer()
                        .reloadableRegistries()
                        .getLootTable(
                                ResourceKey.create(
                                        Registries.LOOT_TABLE, ProceduralDungeon.of(path)));
        final JsonElement json =
                LootTable.DIRECT_CODEC
                        .encodeStart(
                                level.registryAccess().createSerializationContext(JsonOps.INSTANCE),
                                table)
                        .getOrThrow();
        final Map<String, Set<Integer>> found = new TreeMap<>();
        final Set<Integer> levelRolls = new TreeSet<>();
        collect(json, found, levelRolls);
        helper.assertTrue(!found.isEmpty(), path + " must hold enchanted books");
        for (final Map.Entry<String, int[]> book : books.entrySet()) {
            final Set<Integer> expected = Set.of(book.getValue()[tier - 1]);
            helper.assertTrue(
                    expected.equals(found.get(book.getKey())),
                    "%s must hold %s at level %s, holds %s"
                            .formatted(path, book.getKey(), expected, found.get(book.getKey())));
        }
        final Set<Integer> expectedRolls = new TreeSet<>();
        for (final int value : rolls[tier - 1]) {
            expectedRolls.add(value);
        }
        helper.assertTrue(
                expectedRolls.equals(levelRolls),
                "%s must enchant with levels %s, does with %s"
                        .formatted(path, expectedRolls, levelRolls));
    }

    /**
     * Every set_enchantments level and every enchant_with_levels value anywhere in {@code json}.
     */
    private static void collect(
            final @NotNull JsonElement json,
            final @NotNull Map<String, Set<Integer>> books,
            final @NotNull Set<Integer> levelRolls) {
        if (json.isJsonArray()) {
            for (final JsonElement element : json.getAsJsonArray()) {
                collect(element, books, levelRolls);
            }
            return;
        }
        if (!json.isJsonObject()) {
            return;
        }
        final JsonObject object = json.getAsJsonObject();
        final String type =
                object.has("type") && object.get("type").isJsonPrimitive()
                        ? object.get("type").getAsString()
                        : "";
        if (type.equals("minecraft:set_enchantments") && object.has("enchantments")) {
            for (final Map.Entry<String, JsonElement> entry :
                    object.getAsJsonObject("enchantments").entrySet()) {
                books.computeIfAbsent(entry.getKey(), key -> new TreeSet<>())
                        .add(constant(entry.getValue()));
            }
        }
        if (type.equals("minecraft:enchant_with_levels") && object.has("levels")) {
            levelRolls.add(constant(object.get("levels")));
        }
        for (final Map.Entry<String, JsonElement> entry : object.entrySet()) {
            collect(entry.getValue(), books, levelRolls);
        }
    }

    /** A constant number provider, written as a bare number or as {@code {"value": n}}. */
    private static int constant(final @NotNull JsonElement value) {
        if (value.isJsonPrimitive()) {
            return value.getAsInt();
        }
        final JsonObject object = value.getAsJsonObject();
        return object.has("value") ? object.get("value").getAsInt() : -1;
    }

    private static void equal(
            final @NotNull GameTestHelper helper,
            final @NotNull String what,
            final int expected,
            final int actual) {
        helper.assertTrue(
                expected == actual, "%s must be %d, is %d".formatted(what, expected, actual));
    }

    private static void close(
            final @NotNull GameTestHelper helper,
            final @NotNull String what,
            final double expected,
            final double actual) {
        helper.assertTrue(
                Math.abs(expected - actual) < 1.0E-9,
                "%s must be %s, is %s".formatted(what, expected, actual));
    }
}

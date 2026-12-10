package com.github.brainage04.procedural_dungeon.dungeon;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Random;
import java.util.function.ToIntFunction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.NotNull;

public enum EnumDungeonTier {
    TIER_1,
    TIER_2,
    TIER_3,
    TIER_4,
    TIER_5;

    private static final int @NotNull [][] LOOT_TIER_WEIGHTS = {
        {80, 16, 4, 0, 0},
        {12, 70, 15, 3, 0},
        {3, 12, 70, 12, 3},
        {0, 3, 12, 70, 15},
        {0, 0, 4, 16, 80}
    };

    public int tier;
    public int size;
    public int worldgenSize;
    public int surfaceOffset;
    public int maxDistanceFromCenter;
    public int spacing;
    public int separation;
    public @NotNull Item[] resourceItems;
    public @NotNull Item helmet;
    public @NotNull Item chestplate;
    public @NotNull Item leggings;
    public @NotNull Item boots;
    public @NotNull Item sword;
    public @NotNull Item axe;
    public @NotNull Item shovel;
    public @NotNull Item pickaxe;
    public @NotNull Item hoe;
    public int goodRolls;
    public int badRolls;
    public int levels;
    public int spawnerMaxNearbyEntities;
    public int spawnerMinSpawnDelay;
    public int spawnerMaxSpawnDelay;
    public int spawnerRequiredPlayerRange;
    public int spawnerSpawnCount;
    public int spawnerSpawnRange;

    /**
     * Hostile mobs one spawner piece may hold; its spawners share it as their MaxNearbyEntities.
     */
    public int spawnerRoomMobCap;

    /**
     * Hostile mobs allowed around any dungeon spawner before it stops spawning; see
     * DungeonSpawnerCaps.
     */
    public int spawnerAreaMobCap;

    /**
     * The deepest tier whose mob counts still grow: a floor past it keeps this tier's spawner
     * counts and wave size, and every tier past it scales the mobs' strength instead (Thomas, 16
     * Nov 2026: grow the count a little, stop it before a floor drops the server below 20 TPS, and
     * put the rest into strength).
     *
     * <p>Measured with Skyport Minigames' {@code DungeonDeepTickBenchmark}, which builds a floor
     * with this jar and holds four players on it, on a boat.dev large sandbox with nothing else in
     * its slots: a 20-room floor, 400 ticks after 200 warm ticks. Its javadoc carries the command
     * that reproduces the run. With the counts unbounded, tier 5 held 15 mobs at 0.84 ms a tick,
     * tier 30 240 at 7.54 ms, tier 50 420 at 48.53 ms, tier 100 1,019 at 441.71 ms and tier 150 792
     * at 1,189.63 ms. Tier 30 is the last tier at a small fraction of the 50 ms a 20 TPS server
     * has, and its 7.54 ms leaves most of that budget for the strength the deeper tiers add, so the
     * count stops there.
     *
     * <p>Most of the cost past tier 30 turned out to be the spawn range rather than the crowd:
     * vanilla scans a box of {@code (2 * SpawnRange + 1)^3} around a spawner for every mob it
     * places (BaseSpawner.java:143-149), and the range grows with the tier. Both stop here. The
     * same command on this branch (86a0c273) measured 1.24 ms a tick at tier 5 with 18 mobs, 7.81
     * at 30 with 255, 4.96 at 50 with 242, 4.13 at 100 with 240 and 4.95 at 150 with 244: the count
     * is held at about tier 30's, and every tier's mean stays far inside the 50 ms a 20 TPS server
     * has (the worst single tick measured 37.27 ms, at tier 100 with a wave).
     */
    public static final int MOB_BUDGET_TIER = 30;

    /**
     * The area cap at {@link #MOB_BUDGET_TIER} and the step the count curve takes a tier there,
     * read once: {@link #crowdGrowth} runs on the per-hit path of every deep mob.
     */
    private static final int crowdBudget;

    private static final int crowdStep;

    static {
        final JsonArray tiers = DungeonSpecLoader.load("tiers.json").getAsJsonArray("tiers");
        if (tiers.size() != values().length) {
            throw new IllegalStateException("Tier spec count does not match DungeonTier count");
        }

        for (final JsonElement element : tiers) {
            final JsonObject spec = element.getAsJsonObject();
            final EnumDungeonTier tier = getById(spec.get("id").getAsInt());
            tier.load(spec);
        }
        crowdStep =
                values()[values().length - 1].spawnerAreaMobCap
                        - values()[values().length - 2].spawnerAreaMobCap;
        crowdBudget = spawnerValue(MOB_BUDGET_TIER, t -> t.spawnerAreaMobCap);
    }

    /**
     * One spawner number, {@code value}, at any dungeon tier from 1: the tier's own up to the last
     * tier, and past it the last tier's plus the step from the tier before it, once for each tier
     * past it, with no top. Vanilla saves a spawner's numbers as shorts (BaseSpawner.java:228-233),
     * so the value stops at {@link Short#MAX_VALUE}.
     */
    public static int spawnerValue(
            final int tier, final @NotNull ToIntFunction<EnumDungeonTier> value) {
        final EnumDungeonTier[] tiers = values();
        if (tier <= tiers.length) {
            return value.applyAsInt(tiers[Math.max(1, tier) - 1]);
        }
        final long last = value.applyAsInt(tiers[tiers.length - 1]);
        final long step = last - value.applyAsInt(tiers[tiers.length - 2]);
        return (int) Math.min(Short.MAX_VALUE, last + step * (tier - tiers.length));
    }

    /**
     * One spawner number that decides how many mobs stand, at any tier from 1: {@link
     * #spawnerValue} up to {@link #MOB_BUDGET_TIER}, and that tier's value past it. A floor past
     * the budget keeps the budget tier's crowd and scales its mobs' strength instead.
     */
    public static int countValue(
            final int tier, final @NotNull ToIntFunction<EnumDungeonTier> value) {
        return spawnerValue(Math.min(Math.max(1, tier), MOB_BUDGET_TIER), value);
    }

    /**
     * How many times the crowd a tier would have had with no budget, over the crowd {@link
     * #MOB_BUDGET_TIER} holds, by the area cap's own curve: 1 up to the budget tier, then two mobs
     * a tier, and no more once the curve reaches what a spawner's short holds. 1.58 at tier 50,
     * 3.03 at tier 100 and 4.48 at tier 150.
     *
     * <p>This is the count PD itself sets, the only count curve it has, not the crowd a floor
     * really reaches: a floor holds a spawner or several per room, each with its own area, so a
     * measured 20-room floor at tier 100 held 1,019 mobs against this cap of 69. A floor past the
     * budget puts this share into its mobs' health and damage ({@link
     * DungeonMobEffects#strengthShare}), so the growth the crowd used to carry still arrives.
     */
    public static double crowdGrowth(final int tier) {
        if (tier <= MOB_BUDGET_TIER) {
            return 1.0;
        }
        final long budget = crowdBudget;
        final long grown = budget + (long) crowdStep * (tier - MOB_BUDGET_TIER);
        // The crowd itself cannot grow past what a spawner's short can hold
        // (BaseSpawner.java:230-233).
        return Math.min(grown, Short.MAX_VALUE) / (double) budget;
    }

    private static @NotNull EnumDungeonTier getById(final int id) {
        for (final EnumDungeonTier tier : values()) {
            if (tier.ordinal() + 1 == id) {
                return tier;
            }
        }

        throw new IllegalArgumentException("Unsupported dungeon tier: " + id);
    }

    public @NotNull WeightedTier[] weightedLootTiers() {
        final int[] weights = LOOT_TIER_WEIGHTS[this.ordinal()];
        int count = 0;
        for (final int weight : weights) {
            if (weight > 0) {
                count++;
            }
        }

        final WeightedTier[] weightedTiers = new WeightedTier[count];
        int index = 0;
        for (int i = 0; i < weights.length; i++) {
            if (weights[i] > 0) {
                weightedTiers[index++] = new WeightedTier(values()[i], weights[i]);
            }
        }
        return weightedTiers;
    }

    public @NotNull EnumDungeonTier randomLootTier(final @NotNull Random random) {
        final int[] weights = LOOT_TIER_WEIGHTS[this.ordinal()];
        int total = 0;
        for (final int weight : weights) {
            total += weight;
        }

        int roll = random.nextInt(total);
        for (int i = 0; i < weights.length; i++) {
            roll -= weights[i];
            if (roll < 0) {
                return values()[i];
            }
        }
        return this;
    }

    private void load(final @NotNull JsonObject spec) {
        this.tier = spec.get("id").getAsInt();
        this.size = spec.get("size").getAsInt();
        this.worldgenSize = spec.get("worldgenSize").getAsInt();
        this.surfaceOffset = spec.get("surfaceOffset").getAsInt();
        this.maxDistanceFromCenter = spec.get("maxDistanceFromCenter").getAsInt();
        this.spacing = spec.get("spacing").getAsInt();
        this.separation = spec.get("separation").getAsInt();

        final JsonObject loot = spec.getAsJsonObject("loot");
        this.resourceItems = items(loot.getAsJsonArray("resources"));
        this.goodRolls = loot.get("goodRolls").getAsInt();
        this.badRolls = loot.get("badRolls").getAsInt();
        this.levels = loot.get("levels").getAsInt();

        final JsonObject equipment = loot.getAsJsonObject("equipment");
        this.helmet = item(equipment.get("helmet").getAsString());
        this.chestplate = item(equipment.get("chestplate").getAsString());
        this.leggings = item(equipment.get("leggings").getAsString());
        this.boots = item(equipment.get("boots").getAsString());
        this.sword = item(equipment.get("sword").getAsString());
        this.axe = item(equipment.get("axe").getAsString());
        this.shovel = item(equipment.get("shovel").getAsString());
        this.pickaxe = item(equipment.get("pickaxe").getAsString());
        this.hoe = item(equipment.get("hoe").getAsString());

        final JsonObject spawner = spec.getAsJsonObject("spawner");
        this.spawnerMaxNearbyEntities = spawner.get("maxNearbyEntities").getAsInt();
        this.spawnerMinSpawnDelay = spawner.get("minSpawnDelay").getAsInt();
        this.spawnerMaxSpawnDelay = spawner.get("maxSpawnDelay").getAsInt();
        this.spawnerRequiredPlayerRange = spawner.get("requiredPlayerRange").getAsInt();
        this.spawnerSpawnCount = spawner.get("spawnCount").getAsInt();
        this.spawnerSpawnRange = spawner.get("spawnRange").getAsInt();
        this.spawnerRoomMobCap = spawner.get("roomMobCap").getAsInt();
        this.spawnerAreaMobCap = spawner.get("areaMobCap").getAsInt();
    }

    private static @NotNull Item[] items(final @NotNull JsonArray ids) {
        final Item[] items = new Item[ids.size()];
        for (int i = 0; i < ids.size(); i++) {
            items[i] = item(ids.get(i).getAsString());
        }
        return items;
    }

    private static @NotNull Item item(final @NotNull String id) {
        final Identifier identifier = Identifier.parse(id);
        if (!BuiltInRegistries.ITEM.containsKey(identifier)) {
            throw new IllegalArgumentException("Unknown tier item: " + id);
        }
        return BuiltInRegistries.ITEM.getValue(identifier);
    }

    public record WeightedTier(@NotNull EnumDungeonTier tier, int weight) {}
}

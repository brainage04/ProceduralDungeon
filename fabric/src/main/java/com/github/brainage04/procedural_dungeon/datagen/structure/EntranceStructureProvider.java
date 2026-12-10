package com.github.brainage04.procedural_dungeon.datagen.structure;

import static com.github.brainage04.procedural_dungeon.datagen.structure.StructureBuilder.properties;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.SkullBlock;
import org.jetbrains.annotations.NotNull;

public final class EntranceStructureProvider implements DataProvider {
    private static final int MAX_DECORATIVE_ENTRANCE_DEPTH = 22;
    private static final int BASE_DECORATIVE_ENTRANCE_DEPTH = 12;
    private static final int SHAFT_RADIUS = 2;
    private static final int FOOTPRINT_TIER_STEP = 4;
    private static final int BASE_SURFACE_RADIUS = 4;
    private static final int ARCHWAY_BASE_FOOTPRINT = 13;
    private static final int ARCHWAY_SURFACE_HEADROOM = 10;
    private static final int WIDE_ENTRANCE_BASE_FOOTPRINT = 15;
    private static final int COURTYARD_SURFACE_HEADROOM = 9;
    private static final int RITUAL_SURFACE_HEADROOM = 10;

    private static final int ARCHWAY_SURFACE_SEED_FACTOR = 13;
    private static final int ARCHWAY_EAST_WALL_GAP_PERIOD = 3;
    private static final int ARCHWAY_EAST_WALL_SEED_OFFSET = 3;
    private static final int ARCHWAY_BASE_PILLAR_HEIGHT = 4;
    private static final int ARCHWAY_SOUTH_PILLAR_STONE_SEED = 7;
    private static final int ARCHWAY_FULL_SOUTH_PILLAR_MIN_TIER = 3;
    private static final int ARCHWAY_SHORT_SOUTH_PILLAR_HEIGHT = 3;
    private static final int ARCHWAY_CROSSBEAM_BASE_HEIGHT = 5;
    private static final int ARCHWAY_LINTEL_MIN_TIER = 4;
    private static final int ARCHWAY_LINTEL_EAST_EXTENT = 3;
    private static final int ARCHWAY_LINTEL_HEIGHT = 4;
    private static final int ARCHWAY_FEATURE_SEED = 11;
    private static final int ARCHWAY_LANTERN_WEST_INSET = 3;
    private static final int ARCHWAY_LANTERN_NORTH_INSET = 4;
    private static final int ARCHWAY_SOUL_LANTERN_MIN_TIER = 3;
    private static final int ARCHWAY_SOUL_LANTERN_EAST_INSET = 4;

    private static final int COURTYARD_SURFACE_SEED_FACTOR = 19;
    private static final int COURTYARD_NORTH_WALL_GAP_PERIOD = 4;
    private static final int COURTYARD_NORTH_WALL_TIER_MOD = 3;
    private static final int COURTYARD_SOUTH_WALL_GAP_PERIOD = 5;
    private static final int COURTYARD_SOUTH_WALL_SEED_OFFSET = 4;
    private static final int COURTYARD_SIDE_WALL_SOUTH_INSET = 3;
    private static final int COURTYARD_WEST_WALL_GAP_PERIOD = 4;
    private static final int COURTYARD_WEST_WALL_SEED_OFFSET = 9;
    private static final int COURTYARD_EAST_WALL_GAP_PERIOD = 5;
    private static final int COURTYARD_FULL_EAST_WALL_MIN_TIER = 4;
    private static final int COURTYARD_LANTERN_WEST_INSET = 3;
    private static final int COURTYARD_LANTERN_NORTH_INSET = 4;
    private static final int COURTYARD_SECOND_LANTERN_EAST_INSET = 4;
    private static final int COURTYARD_SECOND_LANTERN_SOUTH_OFFSET = 3;
    private static final int COURTYARD_SOUL_LANTERN_MIN_TIER = 4;
    private static final int COURTYARD_FEATURE_SEED = 23;
    private static final int COURTYARD_SKULL_NORTH_INSET = 3;

    private static final int RITUAL_SURFACE_SEED_FACTOR = 29;
    private static final int RITUAL_BASE_INNER_RING = 3;
    private static final int RITUAL_CLOSED_NORTH_WALL_MIN_TIER = 3;
    private static final int RITUAL_WEST_WALL_GAP_PERIOD = 3;
    private static final int RITUAL_BASE_PILLAR_HEIGHT = 3;
    private static final int RITUAL_CHISELED_BAND_HEIGHT = 4;
    private static final int RITUAL_LANTERN_BASE_HEIGHT = 4;
    private static final int RITUAL_INNER_SLAB_PERIOD = 3;
    private static final int RITUAL_FEATURE_SEED = 37;

    private static final int UNEVEN_HEIGHT_SEED_FACTOR = 7;
    private static final int UNEVEN_HEIGHT_TIER_FACTOR = 3;
    private static final int SURFACE_HASH_X_FACTOR = 31;
    private static final int SURFACE_HASH_Z_FACTOR = 17;
    private static final int SURFACE_NOISE_MODULUS = 11;
    private static final int EDGE_SURFACE_FILL_THRESHOLD = 7;
    private static final int SURFACE_CLUSTER_X_FACTOR = 13;
    private static final int EDGE_SLAB_NOISE_THRESHOLD = 3;
    private static final int MOSSY_EDGE_SLAB_PERIOD = 3;
    private static final int WALL_HASH_X_FACTOR = 17;
    private static final int WALL_HASH_Y_FACTOR = 7;
    private static final int RUBBLE_BASE_COUNT = 8;
    private static final int RUBBLE_PER_TIER_COUNT = 8;
    private static final int RUBBLE_X_STEP = 5;
    private static final int RUBBLE_X_TIER_FACTOR = 3;
    private static final int RUBBLE_Z_STEP = 7;
    private static final int RUBBLE_NOISE_X_FACTOR = 19;
    private static final int RUBBLE_NOISE_Z_FACTOR = 23;
    private static final int RUBBLE_NOISE_MODULUS = 10;
    private static final int RUBBLE_SLAB_NOISE_THRESHOLD = 5;
    private static final int RUBBLE_STONE_NOISE_THRESHOLD = 8;

    private static final int SKULL_ROTATION_COUNT = SkullBlock.MAX + 1;
    private static final int SKULL_ROTATION_EAST = 4;
    private static final int SKULL_ROTATION_SOUTH = 8;
    private static final int SKULL_ROTATION_WEST = 12;
    private static final int CARDINAL_DIRECTION_COUNT = 4;
    private static final int DIRECTION_WEST_INDEX = 3;

    private static final int CAMPFIRE_CORNER_INSET = 4;
    private static final int SUPPLY_CACHE_CORNER_INSET = 4;
    private static final int MARKET_STALL_MIN_TIER = 3;
    private static final int FIRST_STALL_WEST_INSET = 5;
    private static final int FIRST_STALL_NORTH_INSET = 4;
    private static final int LARGE_MARKET_STALL_MIN_TIER = 5;
    private static final int STABLE_AND_RACK_MIN_TIER = 4;
    private static final int STABLE_CORNER_INSET = 7;
    private static final int RACK_AREA_EAST_INSET = 6;
    private static final int SECOND_CAMP_MIN_TIER = 5;
    private static final int SECOND_CAMPFIRE_CORNER_INSET = 5;
    private static final int SECOND_STALL_SOUTH_INSET = 8;

    private static final int LARGE_STALL_WIDTH = 5;
    private static final int SMALL_STALL_WIDTH = 3;
    private static final int LARGE_STALL_DEPTH = 4;
    private static final int SMALL_STALL_DEPTH = 3;
    private static final int STALL_ROOF_HEIGHT = 3;
    private static final int LARGE_STALL_CAULDRON_OFFSET_X = 3;

    private static final int STABLE_MAX_OFFSET_X = 5;
    private static final int STABLE_MAX_OFFSET_Z = 4;
    private static final int STABLE_INTERIOR_MAX_OFFSET_Z = 3;
    private static final int STABLE_CAULDRON_OFFSET_X = 4;
    private static final int STABLE_CAULDRON_OFFSET_Z = 3;
    private static final int STABLE_GATE_OFFSET_X = 3;
    private static final int STABLE_CHAIN_OFFSET_X = 3;
    private static final int RACK_BARS_OFFSET_X = 3;

    private static final int RITUAL_GRAVEL_SOUTH_INSET = 3;
    private static final int RITUAL_BONE_WEST_INSET = 3;
    private static final int RITUAL_CANDLE_WEST_INSET = 4;
    private static final int RITUAL_SKULL_MIN_TIER = 3;
    private static final int RITUAL_SKULL_CORNER_INSET = 3;
    private static final int RITUAL_ANVIL_MIN_TIER = 5;
    private static final int RITUAL_ANVIL_EAST_INSET = 5;

    private static final int SURFACE_GRAVEL_CASE = 3;
    private static final int EDGE_COARSE_DIRT_PERIOD = 3;
    private static final int STONE_PALETTE_MODULUS = 5;

    /**
     * Surface blocks that may fall into the shaft they roof: gravel itself, and coarse and rooted
     * dirt, which the desert tomb, frozen and ocean ruin themes weather into sand or gravel
     * (themes.json). Over the shaft they become mud, which every theme weathers into a block that
     * stays put.
     */
    private static final @NotNull Set<String> FALLING_ROOF_BLOCKS =
            Set.of("minecraft:gravel", "minecraft:coarse_dirt", "minecraft:rooted_dirt");

    private final PackOutput.@NotNull PathProvider structureResolver;

    public EntranceStructureProvider(final @NotNull FabricPackOutput output) {
        this.structureResolver =
                output.createPathProvider(PackOutput.Target.DATA_PACK, "structure");
    }

    @Override
    public @NotNull CompletableFuture<?> run(final @NotNull CachedOutput writer) {
        final List<CompletableFuture<?>> futures = new ArrayList<>();
        for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
            futures.add(
                    StructureBuilder.save(
                            writer,
                            ruinedArchway(tier),
                            this.structurePath(tier, "ruined_archway")));
            futures.add(
                    StructureBuilder.save(
                            writer,
                            sunkenCourtyard(tier),
                            this.structurePath(tier, "sunken_courtyard")));
            futures.add(
                    StructureBuilder.save(
                            writer,
                            ritualDescent(tier),
                            this.structurePath(tier, "ritual_descent")));
        }

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    private @NotNull Path structurePath(
            final @NotNull EnumDungeonTier tier, final @NotNull String name) {
        final Identifier id =
                ProceduralDungeon.of("dungeon/entrance/tier_%d/%s".formatted(tier.tier, name));
        return this.structureResolver.file(id, "nbt");
    }

    private static @NotNull CompoundTag ruinedArchway(final @NotNull EnumDungeonTier tier) {
        final int depth = decorativeEntranceDepth(tier);
        final int surfaceY = depth;
        final int size = entranceFootprint(tier, ARCHWAY_BASE_FOOTPRINT);
        final StructureBuilder builder =
                new StructureBuilder(size, depth + ARCHWAY_SURFACE_HEADROOM, size);
        final int center = size / 2;
        final int radius = surfaceRadius(tier);

        carveVerticalShaft(builder, center, center, surfaceY, SHAFT_RADIUS);
        buildBrokenSurface(
                builder,
                center - radius,
                center + radius,
                surfaceY,
                center - radius,
                center + radius,
                tier.tier * ARCHWAY_SURFACE_SEED_FACTOR);

        final int westX = center - radius + 2;
        final int eastX = center + radius - 1;
        final int northZ = center - radius + 2;
        final int southZ = center + radius - 2;
        for (int z = northZ; z <= southZ; z++) {
            if (z != center + 1) {
                buildLowRuinWall(builder, westX, surfaceY + 1, z, unevenHeight(tier, z, 2));
            }
            if (z % ARCHWAY_EAST_WALL_GAP_PERIOD != 0) {
                buildLowRuinWall(
                        builder,
                        eastX,
                        surfaceY + 1,
                        z,
                        unevenHeight(tier, z + ARCHWAY_EAST_WALL_SEED_OFFSET, 1));
            }
        }

        for (int y = surfaceY + 1;
                y <= surfaceY + ARCHWAY_BASE_PILLAR_HEIGHT + tier.tier / 2;
                y++) {
            builder.block(westX, y, northZ, "minecraft:stone_bricks");
            if (y < surfaceY + ARCHWAY_BASE_PILLAR_HEIGHT + tier.tier / 2) {
                builder.block(eastX, y, northZ + 1, pickStone(y + tier.tier));
            }
            builder.block(westX + 1, y, southZ, pickStone(y + ARCHWAY_SOUTH_PILLAR_STONE_SEED));
            if (tier.tier >= ARCHWAY_FULL_SOUTH_PILLAR_MIN_TIER
                    || y <= surfaceY + ARCHWAY_SHORT_SOUTH_PILLAR_HEIGHT) {
                builder.block(eastX, y, southZ - 1, "minecraft:mossy_cobblestone");
            }
        }
        for (int x = westX + 1; x <= eastX - 1; x++) {
            if (x != center + tier.tier % 2) {
                builder.block(
                        x,
                        surfaceY + ARCHWAY_CROSSBEAM_BASE_HEIGHT + tier.tier / 2,
                        northZ,
                        pickStone(x + tier.tier));
            }
        }
        if (tier.tier >= ARCHWAY_LINTEL_MIN_TIER) {
            for (int x = center - 2; x <= center + ARCHWAY_LINTEL_EAST_EXTENT; x++) {
                builder.block(
                        x,
                        surfaceY + ARCHWAY_LINTEL_HEIGHT,
                        southZ,
                        "minecraft:stone_brick_slab",
                        properties("type", "top", "waterlogged", "false"));
            }
        }

        scatterRubble(
                builder, center, surfaceY + 1, center, radius, tier.tier, ARCHWAY_FEATURE_SEED);
        placeTierSkulls(
                builder, center - radius + 2, surfaceY + 1, center + radius - 2, tier, "east");
        addTierCampFeatures(
                builder, center, surfaceY + 1, center, radius, tier, ARCHWAY_FEATURE_SEED);
        builder.block(
                center - radius + ARCHWAY_LANTERN_WEST_INSET,
                surfaceY + 1,
                center - radius + ARCHWAY_LANTERN_NORTH_INSET,
                "minecraft:lantern",
                properties("hanging", "false", "waterlogged", "false"));
        if (tier.tier >= ARCHWAY_SOUL_LANTERN_MIN_TIER) {
            builder.block(
                    center + radius - ARCHWAY_SOUL_LANTERN_EAST_INSET,
                    surfaceY + 1,
                    center + 2,
                    "minecraft:soul_lantern",
                    properties("hanging", "false", "waterlogged", "false"));
        }

        for (int y = 1; y < surfaceY; y++) {
            builder.block(
                    center,
                    y,
                    center - 2,
                    "minecraft:ladder",
                    properties("facing", "south", "waterlogged", "false"));
        }

        startJigsaw(builder, center, surfaceY + 1, center);
        shaftAccess(builder, center, surfaceY);
        return builder.build();
    }

    private static @NotNull CompoundTag sunkenCourtyard(final @NotNull EnumDungeonTier tier) {
        final int depth = decorativeEntranceDepth(tier);
        final int surfaceY = depth;
        final int size = entranceFootprint(tier, WIDE_ENTRANCE_BASE_FOOTPRINT);
        final StructureBuilder builder =
                new StructureBuilder(size, depth + COURTYARD_SURFACE_HEADROOM, size);
        final int center = size / 2;
        final int radius = surfaceRadius(tier) + 1;

        carveVerticalShaft(builder, center, center, surfaceY, SHAFT_RADIUS);
        buildBrokenSurface(
                builder,
                center - radius,
                center + radius,
                surfaceY,
                center - radius,
                center + radius,
                tier.tier * COURTYARD_SURFACE_SEED_FACTOR);

        final int min = center - radius;
        final int max = center + radius;
        for (int x = min + 1; x <= max - 1; x++) {
            if (x % COURTYARD_NORTH_WALL_GAP_PERIOD != tier.tier % COURTYARD_NORTH_WALL_TIER_MOD) {
                buildLowRuinWall(builder, x, surfaceY + 1, min + 1, unevenHeight(tier, x, 1));
            }
            if (x % COURTYARD_SOUTH_WALL_GAP_PERIOD != 1) {
                buildLowRuinWall(
                        builder,
                        x,
                        surfaceY + 1,
                        max - 2,
                        unevenHeight(tier, x + COURTYARD_SOUTH_WALL_SEED_OFFSET, 1));
            }
        }
        for (int z = min + 2; z <= max - COURTYARD_SIDE_WALL_SOUTH_INSET; z++) {
            if (z % COURTYARD_WEST_WALL_GAP_PERIOD != 0) {
                buildLowRuinWall(
                        builder,
                        min + 2,
                        surfaceY + 1,
                        z,
                        unevenHeight(tier, z + COURTYARD_WEST_WALL_SEED_OFFSET, 1));
            }
            if (z % COURTYARD_EAST_WALL_GAP_PERIOD != 2
                    || tier.tier >= COURTYARD_FULL_EAST_WALL_MIN_TIER) {
                buildLowRuinWall(builder, max - 1, surfaceY + 1, z, unevenHeight(tier, z + 2, 1));
            }
        }

        final int ring = 2 + tier.tier / 2;
        for (int x = center - ring; x <= center + ring; x++) {
            builder.block(
                    x,
                    surfaceY + 1,
                    center - ring,
                    "minecraft:stone_brick_slab",
                    properties("type", "bottom", "waterlogged", "false"));
            if (x != center + ring - 1) {
                builder.block(
                        x,
                        surfaceY + 1,
                        center + ring,
                        "minecraft:stone_brick_slab",
                        properties("type", "bottom", "waterlogged", "false"));
            }
        }
        for (int z = center - ring + 1; z <= center + ring - 1; z++) {
            builder.block(
                    center - ring,
                    surfaceY + 1,
                    z,
                    "minecraft:stone_brick_slab",
                    properties("type", "bottom", "waterlogged", "false"));
            if (z != center - 1) {
                builder.block(
                        center + ring,
                        surfaceY + 1,
                        z,
                        "minecraft:stone_brick_slab",
                        properties("type", "bottom", "waterlogged", "false"));
            }
        }

        builder.block(center, surfaceY - 1, center, "minecraft:water", properties("level", "0"));
        builder.block(
                center + 1, surfaceY - 1, center, "minecraft:water", properties("level", "0"));
        builder.block(center - 1, surfaceY + 1, center + 2, "minecraft:stone_bricks");
        builder.block(
                min + COURTYARD_LANTERN_WEST_INSET,
                surfaceY + 1,
                min + COURTYARD_LANTERN_NORTH_INSET,
                "minecraft:lantern",
                properties("hanging", "false", "waterlogged", "false"));
        builder.block(
                max - COURTYARD_SECOND_LANTERN_EAST_INSET,
                surfaceY + 1,
                center + COURTYARD_SECOND_LANTERN_SOUTH_OFFSET,
                tier.tier >= COURTYARD_SOUL_LANTERN_MIN_TIER
                        ? "minecraft:soul_lantern"
                        : "minecraft:lantern",
                properties("hanging", "false", "waterlogged", "false"));
        scatterRubble(
                builder,
                center,
                surfaceY + 1,
                center,
                radius,
                tier.tier + 1,
                COURTYARD_FEATURE_SEED);
        placeTierSkulls(
                builder,
                center - tier.tier,
                surfaceY + 1,
                min + COURTYARD_SKULL_NORTH_INSET,
                tier,
                "south");
        addTierCampFeatures(
                builder, center, surfaceY + 1, center, radius, tier, COURTYARD_FEATURE_SEED);

        startJigsaw(builder, center, surfaceY + 1, center);
        shaftAccess(builder, center, surfaceY);
        return builder.build();
    }

    private static @NotNull CompoundTag ritualDescent(final @NotNull EnumDungeonTier tier) {
        final int depth = decorativeEntranceDepth(tier);
        final int surfaceY = depth;
        final int size = entranceFootprint(tier, WIDE_ENTRANCE_BASE_FOOTPRINT);
        final StructureBuilder builder =
                new StructureBuilder(size, depth + RITUAL_SURFACE_HEADROOM, size);
        final int center = size / 2;
        final int radius = surfaceRadius(tier) + 1;

        carveVerticalShaft(builder, center, center, surfaceY, SHAFT_RADIUS);
        buildBrokenSurface(
                builder,
                center - radius,
                center + radius,
                surfaceY,
                center - radius,
                center + radius,
                tier.tier * RITUAL_SURFACE_SEED_FACTOR);

        final int inner = RITUAL_BASE_INNER_RING + tier.tier / 2;
        final int outer = Math.min(radius - 2, inner + 2 + tier.tier / 2);
        for (int offset = -outer; offset <= outer; offset++) {
            if (Math.abs(offset) > 1 || tier.tier >= RITUAL_CLOSED_NORTH_WALL_MIN_TIER) {
                builder.block(
                        center + offset,
                        surfaceY + 1,
                        center - outer,
                        "minecraft:cobbled_deepslate_wall",
                        wall());
            }
            if (offset != -outer + 1) {
                builder.block(
                        center + offset,
                        surfaceY + 1,
                        center + outer,
                        "minecraft:cobbled_deepslate_wall",
                        wall());
            }
            if (offset % RITUAL_WEST_WALL_GAP_PERIOD != 0) {
                builder.block(
                        center - outer,
                        surfaceY + 1,
                        center + offset,
                        "minecraft:cobbled_deepslate_wall",
                        wall());
            }
            if (offset != outer - 2) {
                builder.block(
                        center + outer,
                        surfaceY + 1,
                        center + offset,
                        "minecraft:cobbled_deepslate_wall",
                        wall());
            }
        }
        for (final int[] pillar :
                List.of(
                        new int[] {center - outer, center - outer},
                        new int[] {center - outer + 1, center + outer},
                        new int[] {center + outer, center - outer + 2},
                        new int[] {center + outer - 1, center + outer - 1})) {
            for (int y = surfaceY + 1;
                    y <= surfaceY + RITUAL_BASE_PILLAR_HEIGHT + tier.tier / 2;
                    y++) {
                builder.block(
                        pillar[0],
                        y,
                        pillar[1],
                        y == surfaceY + RITUAL_CHISELED_BAND_HEIGHT
                                ? "minecraft:chiseled_stone_bricks"
                                : "minecraft:deepslate_bricks");
            }
            builder.block(
                    pillar[0],
                    surfaceY + RITUAL_LANTERN_BASE_HEIGHT + tier.tier / 2,
                    pillar[1],
                    "minecraft:soul_lantern",
                    properties("hanging", "false", "waterlogged", "false"));
        }

        for (int y = 1; y <= surfaceY; y++) {
            final int ring = Math.floorMod(surfaceY - y, CARDINAL_DIRECTION_COUNT);
            final int x =
                    switch (ring) {
                        case 0 -> center;
                        case 1 -> center + 1;
                        case 2 -> center;
                        default -> center - 1;
                    };
            final int z =
                    switch (ring) {
                        case 0 -> center - 1;
                        case 1 -> center;
                        case 2 -> center + 1;
                        default -> center;
                    };
            final String facing =
                    switch (ring) {
                        case 0 -> "south";
                        case 1 -> "west";
                        case 2 -> "north";
                        default -> "east";
                    };
            builder.block(
                    x,
                    y - 1,
                    z,
                    "minecraft:deepslate_brick_stairs",
                    properties(
                            "facing",
                            facing,
                            "half",
                            "bottom",
                            "shape",
                            "straight",
                            "waterlogged",
                            "false"));
        }

        for (int offset = -inner; offset <= inner; offset++) {
            if (Math.abs(offset) == inner
                    || Math.floorMod(offset + tier.tier, RITUAL_INNER_SLAB_PERIOD) == 0) {
                builder.block(
                        center + offset,
                        surfaceY + 1,
                        center - inner,
                        "minecraft:deepslate_tile_slab",
                        properties("type", "bottom", "waterlogged", "false"));
                builder.block(
                        center - inner,
                        surfaceY + 1,
                        center + offset,
                        "minecraft:deepslate_tile_slab",
                        properties("type", "bottom", "waterlogged", "false"));
            }
        }
        scatterRubble(
                builder, center, surfaceY + 1, center, radius, tier.tier + 2, RITUAL_FEATURE_SEED);
        placeTierSkulls(builder, center + inner + 1, surfaceY + 1, center - inner, tier, "west");
        addTierCampFeatures(
                builder, center, surfaceY + 1, center, radius, tier, RITUAL_FEATURE_SEED);
        startJigsaw(builder, center, surfaceY + 2, center);
        shaftAccess(builder, center, surfaceY);
        return builder.build();
    }

    private static void startJigsaw(
            final @NotNull StructureBuilder builder, final int x, final int y, final int z) {
        builder.jigsaw(
                x,
                y,
                z,
                "down_north",
                "minecraft:start",
                "minecraft:empty",
                "minecraft:empty",
                "minecraft:air",
                "aligned");
    }

    /**
     * Connects the bottom of the shaft to the ceiling of the start room below it and fills the
     * shaft centre with a scaffolding column, which continues down through the start room's ceiling
     * hole to its floor.
     */
    private static void shaftAccess(
            final @NotNull StructureBuilder builder, final int center, final int surfaceY) {
        builder.jigsaw(
                center,
                0,
                center,
                "down_north",
                "procedural_dungeon:entrance",
                "procedural_dungeon:dungeon/shaft_start",
                "procedural_dungeon:shaft",
                DungeonShaft.SCAFFOLDING,
                "aligned");
        for (int y = 1; y <= surfaceY; y++) {
            builder.block(
                    center,
                    y,
                    center,
                    "minecraft:scaffolding",
                    DungeonShaft.SCAFFOLDING_PROPERTIES);
        }
    }

    private static void carveVerticalShaft(
            final @NotNull StructureBuilder builder,
            final int centerX,
            final int centerZ,
            final int surfaceY,
            final int radius) {
        for (int y = 0; y <= surfaceY; y++) {
            for (int x = centerX - radius; x <= centerX + radius; x++) {
                for (int z = centerZ - radius; z <= centerZ + radius; z++) {
                    builder.block(x, y, z, "minecraft:air");
                }
            }
            for (int x = centerX - radius - 1; x <= centerX + radius + 1; x++) {
                builder.block(x, y, centerZ - radius - 1, "minecraft:cobblestone");
                builder.block(x, y, centerZ + radius + 1, "minecraft:cobblestone");
            }
            for (int z = centerZ - radius - 1; z <= centerZ + radius + 1; z++) {
                builder.block(centerX - radius - 1, y, z, "minecraft:cobblestone");
                builder.block(centerX + radius + 1, y, z, "minecraft:cobblestone");
            }
        }
    }

    private static int decorativeEntranceDepth(final @NotNull EnumDungeonTier tier) {
        return Math.min(
                BASE_DECORATIVE_ENTRANCE_DEPTH + tier.tier * 2, MAX_DECORATIVE_ENTRANCE_DEPTH);
    }

    private static int entranceFootprint(final @NotNull EnumDungeonTier tier, final int baseSize) {
        return Math.min(
                baseSize + tier.tier * FOOTPRINT_TIER_STEP,
                StructureBuilder.MAX_STRUCTURE_BLOCK_AXIS);
    }

    private static int surfaceRadius(final @NotNull EnumDungeonTier tier) {
        return BASE_SURFACE_RADIUS + tier.tier * 2;
    }

    private static int unevenHeight(
            final @NotNull EnumDungeonTier tier, final int seed, final int minimum) {
        return minimum
                + Math.floorMod(
                        seed * UNEVEN_HEIGHT_SEED_FACTOR + tier.tier * UNEVEN_HEIGHT_TIER_FACTOR,
                        2 + tier.tier / 2);
    }

    /** The surface layer, centred on the shaft it roofs. */
    private static void buildBrokenSurface(
            final @NotNull StructureBuilder builder,
            final int minX,
            final int maxX,
            final int y,
            final int minZ,
            final int maxZ,
            final int seed) {
        final int centerX = (minX + maxX) / 2;
        final int centerZ = (minZ + maxZ) / 2;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                final int edgeDistance =
                        Math.min(Math.min(x - minX, maxX - x), Math.min(z - minZ, maxZ - z));
                final int noise =
                        Math.floorMod(
                                x * SURFACE_HASH_X_FACTOR + z * SURFACE_HASH_Z_FACTOR + seed,
                                SURFACE_NOISE_MODULUS);
                if (edgeDistance > 0 || noise < EDGE_SURFACE_FILL_THRESHOLD) {
                    if (noise == 0 && edgeDistance > 1) {
                        builder.block(
                                x,
                                y,
                                z,
                                "minecraft:stone_brick_slab",
                                properties("type", "bottom", "waterlogged", "false"));
                    } else {
                        String surface =
                                pickSurface(x * SURFACE_HASH_X_FACTOR + z + seed, edgeDistance);
                        final boolean overShaft =
                                Math.abs(x - centerX) <= SHAFT_RADIUS
                                        && Math.abs(z - centerZ) <= SHAFT_RADIUS;
                        if (overShaft && FALLING_ROOF_BLOCKS.contains(surface)) {
                            surface = "minecraft:mud";
                        }
                        builder.block(x, y, z, surface);
                    }
                    if (noise == 1 && edgeDistance > 1) {
                        builder.block(
                                x,
                                y + 1,
                                z,
                                "minecraft:stone_brick_slab",
                                properties("type", "bottom", "waterlogged", "false"));
                    }
                    if (noise == 2 && edgeDistance > 2) {
                        builder.block(
                                x, y + 1, z, pickStone(x * SURFACE_CLUSTER_X_FACTOR + z + seed));
                        builder.block(
                                x + 1,
                                y + 1,
                                z,
                                "minecraft:stone_brick_slab",
                                properties("type", "bottom", "waterlogged", "false"));
                        builder.block(
                                x,
                                y + 1,
                                z + 1,
                                "minecraft:stone_brick_slab",
                                properties("type", "bottom", "waterlogged", "false"));
                    }
                }
                if (edgeDistance == 1 && noise < EDGE_SLAB_NOISE_THRESHOLD) {
                    builder.block(
                            x,
                            y + 1,
                            z,
                            Math.floorMod(seed + x + z, MOSSY_EDGE_SLAB_PERIOD) == 0
                                    ? "minecraft:mossy_cobblestone_slab"
                                    : "minecraft:stone_brick_slab",
                            properties("type", "bottom", "waterlogged", "false"));
                }
            }
        }
    }

    private static void buildRoughFloor(
            final @NotNull StructureBuilder builder,
            final int minX,
            final int maxX,
            final int y,
            final int minZ,
            final int maxZ) {
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                builder.block(x, y, z, pickStone(x * SURFACE_HASH_X_FACTOR + z));
            }
        }
    }

    private static void buildLowRuinWall(
            final @NotNull StructureBuilder builder,
            final int x,
            final int y,
            final int z,
            final int height) {
        for (int offset = 0; offset < height; offset++) {
            builder.block(
                    x,
                    y + offset,
                    z,
                    pickStone(x * WALL_HASH_X_FACTOR + y * WALL_HASH_Y_FACTOR + z + offset));
        }
    }

    private static void scatterRubble(
            final @NotNull StructureBuilder builder,
            final int centerX,
            final int y,
            final int centerZ,
            final int radius,
            final int tier,
            final int seed) {
        final int count = RUBBLE_BASE_COUNT + tier * RUBBLE_PER_TIER_COUNT;
        for (int i = 0; i < count; i++) {
            final int x =
                    centerX
                            - radius
                            + 1
                            + Math.floorMod(
                                    seed + i * RUBBLE_X_STEP + tier * RUBBLE_X_TIER_FACTOR,
                                    Math.max(1, radius * 2 - 2));
            final int z =
                    centerZ
                            - radius
                            + 1
                            + Math.floorMod(
                                    seed * 2 + i * RUBBLE_Z_STEP + tier,
                                    Math.max(1, radius * 2 - 2));
            if (Math.abs(x - centerX) <= 2 && Math.abs(z - centerZ) <= 2) {
                continue;
            }

            final int noise =
                    Math.floorMod(
                            x * RUBBLE_NOISE_X_FACTOR + z * RUBBLE_NOISE_Z_FACTOR + seed + i,
                            RUBBLE_NOISE_MODULUS);
            if (noise < RUBBLE_SLAB_NOISE_THRESHOLD) {
                builder.block(
                        x,
                        y,
                        z,
                        "minecraft:cobblestone_slab",
                        properties("type", noise < 2 ? "top" : "bottom", "waterlogged", "false"));
            } else if (noise < RUBBLE_STONE_NOISE_THRESHOLD) {
                builder.block(x, y, z, pickStone(noise + x + z));
            } else {
                builder.block(x, y, z, "minecraft:cobblestone_wall", wall());
            }
        }
    }

    private static void placeTierSkulls(
            final @NotNull StructureBuilder builder,
            final int startX,
            final int y,
            final int startZ,
            final @NotNull EnumDungeonTier tier,
            final @NotNull String direction) {
        final int dx =
                switch (direction) {
                    case "east" -> 1;
                    case "west" -> -1;
                    default -> 0;
                };
        final int dz =
                switch (direction) {
                    case "south" -> 1;
                    case "north" -> -1;
                    default -> 0;
                };
        final int rotation =
                switch (direction) {
                    case "east" -> SKULL_ROTATION_EAST;
                    case "south" -> SKULL_ROTATION_SOUTH;
                    case "west" -> SKULL_ROTATION_WEST;
                    default -> 0;
                };

        for (int i = 0; i < tier.tier; i++) {
            builder.block(
                    startX + dx * i,
                    y,
                    startZ + dz * i,
                    "minecraft:skeleton_skull",
                    properties(
                            "rotation",
                            Integer.toString(Math.floorMod(rotation + i, SKULL_ROTATION_COUNT))));
        }
    }

    private static void addTierCampFeatures(
            final @NotNull StructureBuilder builder,
            final int centerX,
            final int y,
            final int centerZ,
            final int radius,
            final @NotNull EnumDungeonTier tier,
            final int seed) {
        addCampfire(
                builder,
                centerX - radius + CAMPFIRE_CORNER_INSET,
                y,
                centerZ + radius - CAMPFIRE_CORNER_INSET,
                Math.floorMod(seed, CARDINAL_DIRECTION_COUNT));

        if (tier.tier >= 2) {
            addSupplyCache(
                    builder,
                    centerX + radius - SUPPLY_CACHE_CORNER_INSET,
                    y,
                    centerZ - radius + SUPPLY_CACHE_CORNER_INSET);
        }
        if (tier.tier >= MARKET_STALL_MIN_TIER) {
            addMarketStall(
                    builder,
                    centerX - radius + FIRST_STALL_WEST_INSET,
                    y,
                    centerZ - radius + FIRST_STALL_NORTH_INSET,
                    tier.tier >= LARGE_MARKET_STALL_MIN_TIER);
        }
        if (tier.tier >= STABLE_AND_RACK_MIN_TIER) {
            addStable(
                    builder,
                    centerX + radius - STABLE_CORNER_INSET,
                    y,
                    centerZ + radius - STABLE_CORNER_INSET);
            addRackArea(builder, centerX + radius - RACK_AREA_EAST_INSET, y, centerZ - 1);
        }
        if (tier.tier >= SECOND_CAMP_MIN_TIER) {
            addCampfire(
                    builder,
                    centerX + radius - SECOND_CAMPFIRE_CORNER_INSET,
                    y,
                    centerZ + radius - SECOND_CAMPFIRE_CORNER_INSET,
                    2);
            addMarketStall(
                    builder, centerX - 1, y, centerZ + radius - SECOND_STALL_SOUTH_INSET, true);
        }
        addRitualMarkers(builder, centerX, y, centerZ, radius, tier, seed);
    }

    private static void addCampfire(
            final @NotNull StructureBuilder builder,
            final int x,
            final int y,
            final int z,
            final int rotation) {
        builder.block(
                x,
                y,
                z,
                "minecraft:campfire",
                properties(
                        "facing", direction(rotation),
                        "lit", "true",
                        "signal_fire", "false",
                        "waterlogged", "false"));
        builder.block(x - 2, y, z, "minecraft:spruce_stairs", stairs("east"));
        builder.block(x + 2, y, z, "minecraft:dark_oak_stairs", stairs("west"));
        builder.block(x, y, z - 2, "minecraft:spruce_slab", slab("bottom"));
        builder.block(x + 1, y, z + 2, "minecraft:dark_oak_slab", slab("top"));
        builder.block(x - 1, y, z + 2, "minecraft:spruce_slab", slab("bottom"));
    }

    private static void addSupplyCache(
            final @NotNull StructureBuilder builder, final int x, final int y, final int z) {
        builder.block(x, y, z, "minecraft:barrel", properties("facing", "north", "open", "false"));
        builder.block(x + 1, y, z, "minecraft:barrel", properties("facing", "up", "open", "false"));
        builder.block(x, y, z + 1, "minecraft:crafting_table");
        builder.block(x + 2, y, z + 1, "minecraft:bone_block", properties("axis", "x"));
        builder.block(
                x + 2,
                y + 1,
                z + 1,
                "minecraft:candle",
                properties("candles", "2", "lit", "false", "waterlogged", "false"));
        builder.block(x + 1, y, z + 2, "minecraft:coarse_dirt");
    }

    private static void addMarketStall(
            final @NotNull StructureBuilder builder,
            final int x,
            final int y,
            final int z,
            final boolean large) {
        final int width = large ? LARGE_STALL_WIDTH : SMALL_STALL_WIDTH;
        final int depth = large ? LARGE_STALL_DEPTH : SMALL_STALL_DEPTH;
        for (final int dx : List.of(0, width - 1)) {
            for (final int dz : List.of(0, depth - 1)) {
                final String post =
                        Math.floorMod(dx + dz, 2) == 0
                                ? "minecraft:dark_oak_fence"
                                : "minecraft:spruce_fence";
                builder.block(x + dx, y, z + dz, post, fence());
                builder.block(x + dx, y + 1, z + dz, post, fence());
                builder.block(x + dx, y + 2, z + dz, post, fence());
            }
        }
        for (int dx = 0; dx < width; dx++) {
            builder.block(
                    x + dx,
                    y + STALL_ROOF_HEIGHT,
                    z,
                    dx % 2 == 0 ? "minecraft:dark_oak_slab" : "minecraft:spruce_slab",
                    slab("bottom"));
            builder.block(
                    x + dx,
                    y + STALL_ROOF_HEIGHT,
                    z + depth - 1,
                    dx % 2 == 0 ? "minecraft:spruce_slab" : "minecraft:dark_oak_slab",
                    slab("bottom"));
        }
        for (int dz = 1; dz < depth - 1; dz++) {
            builder.block(
                    x, y + STALL_ROOF_HEIGHT, z + dz, "minecraft:spruce_slab", slab("bottom"));
            if (large) {
                builder.block(
                        x + width - 1,
                        y + STALL_ROOF_HEIGHT,
                        z + dz,
                        "minecraft:dark_oak_slab",
                        slab("bottom"));
            }
        }
        builder.block(
                x + 1,
                y,
                z + 1,
                "minecraft:barrel",
                properties("facing", "south", "open", "false"));
        builder.block(x + width - 2, y, z + depth - 2, "minecraft:smithing_table");
        builder.block(x + 1, y + 2, z + depth - 1, "minecraft:chain", chain("y"));
        builder.block(
                x + 1,
                y + 1,
                z + depth - 1,
                "minecraft:lantern",
                properties("hanging", "true", "waterlogged", "false"));
        if (large) {
            builder.block(
                    x + 2,
                    y,
                    z + 1,
                    "minecraft:grindstone",
                    properties("face", "floor", "facing", "north"));
            builder.block(x + LARGE_STALL_CAULDRON_OFFSET_X, y, z + 1, "minecraft:cauldron");
            builder.block(
                    x + width - 2, y + 2, z, "minecraft:iron_bars", bars(false, true, false, true));
            builder.block(
                    x + width - 2,
                    y + 1,
                    z,
                    "minecraft:soul_lantern",
                    properties("hanging", "true", "waterlogged", "false"));
        }
    }

    private static void addStable(
            final @NotNull StructureBuilder builder, final int x, final int y, final int z) {
        for (int dx = 0; dx <= STABLE_MAX_OFFSET_X; dx++) {
            builder.block(
                    x + dx,
                    y,
                    z,
                    dx % 2 == 0 ? "minecraft:spruce_fence" : "minecraft:dark_oak_fence",
                    fence());
            if (dx != 2) {
                builder.block(
                        x + dx,
                        y,
                        z + STABLE_MAX_OFFSET_Z,
                        dx % 2 == 0 ? "minecraft:dark_oak_fence" : "minecraft:spruce_fence",
                        fence());
            }
        }
        for (int dz = 1; dz <= STABLE_INTERIOR_MAX_OFFSET_Z; dz++) {
            builder.block(x, y, z + dz, "minecraft:spruce_fence", fence());
            builder.block(x + STABLE_MAX_OFFSET_X, y, z + dz, "minecraft:dark_oak_fence", fence());
        }
        builder.block(x + 1, y, z + 1, "minecraft:rooted_dirt");
        builder.block(x + 2, y, z + 1, "minecraft:bone_block", properties("axis", "x"));
        builder.block(
                x + STABLE_CAULDRON_OFFSET_X,
                y,
                z + STABLE_CAULDRON_OFFSET_Z,
                "minecraft:cauldron");
        builder.block(
                x + STABLE_GATE_OFFSET_X,
                y,
                z + STABLE_MAX_OFFSET_Z,
                "minecraft:dark_oak_fence_gate",
                properties(
                        "facing", "south", "in_wall", "false", "open", "true", "powered", "false"));
        builder.block(x + STABLE_CHAIN_OFFSET_X, y + 1, z + 1, "minecraft:chain", chain("y"));
    }

    private static void addRackArea(
            final @NotNull StructureBuilder builder, final int x, final int y, final int z) {
        builder.block(x, y, z, "minecraft:smithing_table");
        builder.block(
                x + 1, y, z, "minecraft:grindstone", properties("face", "floor", "facing", "east"));
        builder.block(x + 2, y, z, "minecraft:chipped_anvil", properties("facing", "north"));
        builder.block(x + 2, y + 1, z - 1, "minecraft:chain", chain("y"));
        builder.block(x + 2, y + 2, z - 1, "minecraft:chain", chain("y"));
        for (int dz = -1; dz <= 1; dz++) {
            builder.block(
                    x + RACK_BARS_OFFSET_X,
                    y,
                    z + dz,
                    "minecraft:iron_bars",
                    bars(false, dz < 1, dz > -1, false));
        }
    }

    private static void addRitualMarkers(
            final @NotNull StructureBuilder builder,
            final int centerX,
            final int y,
            final int centerZ,
            final int radius,
            final @NotNull EnumDungeonTier tier,
            final int seed) {
        builder.block(centerX - radius + 2, y, centerZ - radius + 2, "minecraft:rooted_dirt");
        builder.block(
                centerX + radius - 2,
                y,
                centerZ + radius - RITUAL_GRAVEL_SOUTH_INSET,
                "minecraft:gravel");
        if (tier.tier >= 2) {
            builder.block(
                    centerX - radius + RITUAL_BONE_WEST_INSET,
                    y,
                    centerZ - radius + 2,
                    "minecraft:bone_block",
                    properties("axis", "x"));
            builder.block(
                    centerX - radius + RITUAL_CANDLE_WEST_INSET,
                    y,
                    centerZ - radius + 2,
                    "minecraft:candle",
                    properties(
                            "candles",
                            Integer.toString(Math.min(CandleBlock.MAX_CANDLES, tier.tier)),
                            "lit",
                            "false",
                            "waterlogged",
                            "false"));
        }
        if (tier.tier >= RITUAL_SKULL_MIN_TIER) {
            final int x = centerX + radius - RITUAL_SKULL_CORNER_INSET;
            final int z = centerZ - radius + RITUAL_SKULL_CORNER_INSET;
            builder.block(x, y, z, "minecraft:bone_block", properties("axis", "z"));
            builder.block(
                    x,
                    y + 1,
                    z,
                    "minecraft:skeleton_skull",
                    properties(
                            "rotation",
                            Integer.toString(
                                    Math.floorMod(seed + tier.tier, SKULL_ROTATION_COUNT))));
            builder.block(
                    x + 1,
                    y,
                    z,
                    "minecraft:soul_lantern",
                    properties("hanging", "false", "waterlogged", "false"));
        }
        if (tier.tier >= RITUAL_ANVIL_MIN_TIER) {
            final int x = centerX + radius - RITUAL_ANVIL_EAST_INSET;
            final int z = centerZ + radius - 2;
            builder.block(x, y, z, "minecraft:damaged_anvil", properties("facing", "east"));
            builder.block(x + 1, y, z, "minecraft:iron_bars", bars(true, false, false, true));
            builder.block(x + 2, y, z, "minecraft:iron_bars", bars(true, false, false, true));
        }
    }

    private static @NotNull String direction(final int rotation) {
        return switch (Math.floorMod(rotation, CARDINAL_DIRECTION_COUNT)) {
            case 1 -> "east";
            case 2 -> "south";
            case DIRECTION_WEST_INDEX -> "west";
            default -> "north";
        };
    }

    private static @NotNull Map<String, String> stairs(final @NotNull String facing) {
        return properties(
                "facing", facing, "half", "bottom", "shape", "straight", "waterlogged", "false");
    }

    private static @NotNull Map<String, String> slab(final @NotNull String type) {
        return properties("type", type, "waterlogged", "false");
    }

    private static @NotNull Map<String, String> fence() {
        return properties(
                "east",
                "false",
                "north",
                "false",
                "south",
                "false",
                "waterlogged",
                "false",
                "west",
                "false");
    }

    private static @NotNull Map<String, String> bars(
            final boolean east, final boolean north, final boolean south, final boolean west) {
        return properties(
                "east", Boolean.toString(east),
                "north", Boolean.toString(north),
                "south", Boolean.toString(south),
                "waterlogged", "false",
                "west", Boolean.toString(west));
    }

    private static @NotNull Map<String, String> chain(final @NotNull String axis) {
        return properties("axis", axis, "waterlogged", "false");
    }

    private static @NotNull String pickSurface(final int value, final int edgeDistance) {
        if (edgeDistance > 0) {
            return switch (Math.floorMod(value, SURFACE_NOISE_MODULUS)) {
                case 0 -> "minecraft:mud";
                case 1 -> "minecraft:coarse_dirt";
                case 2 -> "minecraft:rooted_dirt";
                case SURFACE_GRAVEL_CASE -> "minecraft:gravel";
                default -> pickStone(value);
            };
        }
        return Math.floorMod(value, EDGE_COARSE_DIRT_PERIOD) == 0
                ? "minecraft:coarse_dirt"
                : pickStone(value);
    }

    private static @NotNull String pickStone(final int value) {
        return switch (Math.floorMod(value, STONE_PALETTE_MODULUS)) {
            case 0 -> "minecraft:mossy_cobblestone";
            case 1 -> "minecraft:cracked_stone_bricks";
            case 2 -> "minecraft:stone_bricks";
            default -> "minecraft:cobblestone";
        };
    }

    private static @NotNull Map<String, String> wall() {
        return properties(
                "east",
                "none",
                "north",
                "none",
                "south",
                "none",
                "up",
                "true",
                "waterlogged",
                "false",
                "west",
                "none");
    }

    @Override
    public @NotNull String getName() {
        return "Procedural Dungeon Entrance Structures";
    }
}

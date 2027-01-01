package com.github.brainage04.procedural_dungeon.datagen.structure;

import static com.github.brainage04.procedural_dungeon.datagen.structure.StructureBuilder.properties;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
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

    private static final int SURFACE_WALL_INSET = 2;
    private static final int WALL_BASE_HEIGHT = 2;
    private static final int CORNER_POST_EXTRA_HEIGHT = 1;
    private static final int ENTRANCE_GAP_HALF_WIDTH = 1;
    private static final int ARCHWAY_BEAM_BASE_HEIGHT = 5;
    private static final int ARCHWAY_SOUL_LANTERN_MIN_TIER = 3;
    private static final int COURTYARD_RING_BASE_RADIUS = 2;
    private static final int COURTYARD_SOUL_LANTERN_MIN_TIER = 4;
    private static final int RITUAL_BASE_PILLAR_HEIGHT = 3;
    private static final int CARDINAL_DIRECTION_COUNT = 4;
    private static final int SURFACE_FOUNDATION_DEPTH = 2;

    private static final @NotNull String SUPPORT_BLOCK = "minecraft:stone_bricks";
    private static final @NotNull String BASE_BLOCK = "minecraft:cobblestone";
    private static final @NotNull String BASE_SLAB = "minecraft:cobblestone_slab";
    private static final @NotNull String BASE_STAIRS = "minecraft:cobblestone_stairs";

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
        final int westX = center - radius + SURFACE_WALL_INSET;
        final int eastX = center + radius - SURFACE_WALL_INSET;
        final int northZ = center - radius + SURFACE_WALL_INSET;
        final int southZ = center + radius - SURFACE_WALL_INSET;
        final int wallHeight = WALL_BASE_HEIGHT + tier.tier / 2;
        final int beamY = surfaceY + ARCHWAY_BEAM_BASE_HEIGHT + tier.tier / 2;

        carveVerticalShaft(builder, center, center, surfaceY, SHAFT_RADIUS);
        shaftRim(builder, center, surfaceY, SHAFT_RADIUS);

        for (int z = northZ; z <= southZ; z++) {
            buildWallColumn(builder, westX, z, surfaceY, wallHeight);
            buildWallColumn(builder, eastX, z, surfaceY, wallHeight);
        }
        for (int y = surfaceY + 1; y < beamY; y++) {
            builder.block(westX, y, northZ, SUPPORT_BLOCK);
            builder.block(eastX, y, northZ, SUPPORT_BLOCK);
        }
        for (int x = westX; x <= eastX; x++) {
            builder.block(x, beamY, northZ, SUPPORT_BLOCK);
        }
        final int gatePostHeight = wallHeight + CORNER_POST_EXTRA_HEIGHT;
        buildSupportColumn(builder, westX, southZ, surfaceY, gatePostHeight);
        buildSupportColumn(builder, eastX, southZ, surfaceY, gatePostHeight);
        builder.block(
                westX,
                surfaceY + gatePostHeight + 1,
                southZ,
                "minecraft:lantern",
                properties("hanging", "false", "waterlogged", "false"));
        builder.block(
                eastX,
                surfaceY + gatePostHeight + 1,
                southZ,
                tier.tier >= ARCHWAY_SOUL_LANTERN_MIN_TIER
                        ? "minecraft:soul_lantern"
                        : "minecraft:lantern",
                properties("hanging", "false", "waterlogged", "false"));

        for (int y = 1; y < surfaceY; y++) {
            builder.block(
                    center,
                    y,
                    center - 2,
                    "minecraft:ladder",
                    properties("facing", "south", "waterlogged", "false"));
        }

        builder.supportSurfaceColumns(
                center, center, surfaceY, SHAFT_RADIUS, SURFACE_FOUNDATION_DEPTH, SUPPORT_BLOCK);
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
        final int outer = radius - SURFACE_WALL_INSET;
        final int wallHeight = WALL_BASE_HEIGHT + tier.tier / 2;

        carveVerticalShaft(builder, center, center, surfaceY, SHAFT_RADIUS);
        shaftRim(builder, center, surfaceY, SHAFT_RADIUS);

        buildOpenPerimeter(builder, center, center, outer, surfaceY, wallHeight);
        buildCornerPosts(
                builder, center, center, outer, surfaceY, wallHeight + CORNER_POST_EXTRA_HEIGHT);

        final int gatePostOffset = ENTRANCE_GAP_HALF_WIDTH + 1;
        final String gateLantern =
                tier.tier >= COURTYARD_SOUL_LANTERN_MIN_TIER
                        ? "minecraft:soul_lantern"
                        : "minecraft:lantern";
        final int gatePostHeight = wallHeight + CORNER_POST_EXTRA_HEIGHT;
        for (final int dx : List.of(-gatePostOffset, gatePostOffset)) {
            final int gateX = center + dx;
            final int gateZ = center + outer;
            buildSupportColumn(builder, gateX, gateZ, surfaceY, gatePostHeight);
            builder.block(
                    gateX,
                    surfaceY + gatePostHeight + 1,
                    gateZ,
                    gateLantern,
                    properties("hanging", "false", "waterlogged", "false"));
        }

        final int ring = COURTYARD_RING_BASE_RADIUS + tier.tier / 2;
        final Map<String, String> bottomSlab = properties("type", "bottom", "waterlogged", "false");
        for (int offset = -ring; offset <= ring; offset++) {
            builder.block(center + offset, surfaceY + 1, center - ring, BASE_SLAB, bottomSlab);
            builder.block(center + offset, surfaceY + 1, center + ring, BASE_SLAB, bottomSlab);
            builder.block(center - ring, surfaceY + 1, center + offset, BASE_SLAB, bottomSlab);
            builder.block(center + ring, surfaceY + 1, center + offset, BASE_SLAB, bottomSlab);
        }

        builder.block(center, surfaceY - 1, center, "minecraft:water", properties("level", "0"));
        builder.block(
                center + 1, surfaceY - 1, center, "minecraft:water", properties("level", "0"));
        builder.supportSurfaceColumns(
                center, center, surfaceY, SHAFT_RADIUS, SURFACE_FOUNDATION_DEPTH, SUPPORT_BLOCK);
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
        final int outer = radius - SURFACE_WALL_INSET;
        final int wallHeight = WALL_BASE_HEIGHT + tier.tier / 2;
        final int pillarHeight = RITUAL_BASE_PILLAR_HEIGHT + tier.tier / 2;

        carveVerticalShaft(builder, center, center, surfaceY, SHAFT_RADIUS);
        shaftRim(builder, center, surfaceY, SHAFT_RADIUS);

        buildOpenPerimeter(builder, center, center, outer, surfaceY, wallHeight);
        buildCornerPosts(builder, center, center, outer, surfaceY, pillarHeight);
        for (final int dx : List.of(-outer, outer)) {
            for (final int dz : List.of(-outer, outer)) {
                builder.block(
                        center + dx,
                        surfaceY + pillarHeight + 1,
                        center + dz,
                        "minecraft:soul_lantern",
                        properties("hanging", "false", "waterlogged", "false"));
            }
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
                    BASE_STAIRS,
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

        builder.supportSurfaceColumns(
                center, center, surfaceY, SHAFT_RADIUS, SURFACE_FOUNDATION_DEPTH, SUPPORT_BLOCK);
        startJigsaw(builder, center, surfaceY + 1, center);
        shaftAccess(builder, center, surfaceY);
        return builder.build();
    }

    private static void buildOpenPerimeter(
            final @NotNull StructureBuilder builder,
            final int centerX,
            final int centerZ,
            final int outer,
            final int surfaceY,
            final int wallHeight) {
        for (int offset = -outer + 1; offset <= outer - 1; offset++) {
            buildWallColumn(builder, centerX + offset, centerZ - outer, surfaceY, wallHeight);
            if (Math.abs(offset) > ENTRANCE_GAP_HALF_WIDTH) {
                buildWallColumn(builder, centerX + offset, centerZ + outer, surfaceY, wallHeight);
            }
            buildWallColumn(builder, centerX - outer, centerZ + offset, surfaceY, wallHeight);
            buildWallColumn(builder, centerX + outer, centerZ + offset, surfaceY, wallHeight);
        }
    }

    private static void buildCornerPosts(
            final @NotNull StructureBuilder builder,
            final int centerX,
            final int centerZ,
            final int outer,
            final int surfaceY,
            final int postHeight) {
        for (final int dx : List.of(-outer, outer)) {
            for (final int dz : List.of(-outer, outer)) {
                buildSupportColumn(builder, centerX + dx, centerZ + dz, surfaceY, postHeight);
            }
        }
    }

    private static void buildSupportColumn(
            final @NotNull StructureBuilder builder,
            final int x,
            final int z,
            final int surfaceY,
            final int height) {
        for (int offset = 0; offset < height; offset++) {
            builder.block(x, surfaceY + 1 + offset, z, SUPPORT_BLOCK);
        }
    }

    private static void buildWallColumn(
            final @NotNull StructureBuilder builder,
            final int x,
            final int z,
            final int surfaceY,
            final int height) {
        for (int offset = 0; offset < height; offset++) {
            builder.block(x, surfaceY + 1 + offset, z, BASE_BLOCK);
        }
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
                builder.block(x, y, centerZ - radius - 1, SUPPORT_BLOCK);
                builder.block(x, y, centerZ + radius + 1, SUPPORT_BLOCK);
            }
            for (int z = centerZ - radius - 1; z <= centerZ + radius + 1; z++) {
                builder.block(centerX - radius - 1, y, z, SUPPORT_BLOCK);
                builder.block(centerX + radius + 1, y, z, SUPPORT_BLOCK);
            }
        }
    }

    private static void shaftRim(
            final @NotNull StructureBuilder builder,
            final int center,
            final int surfaceY,
            final int radius) {
        for (int x = center - radius; x <= center + radius; x++) {
            for (int z = center - radius; z <= center + radius; z++) {
                if (Math.abs(x - center) == radius || Math.abs(z - center) == radius) {
                    builder.block(x, surfaceY, z, SUPPORT_BLOCK);
                }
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

    @Override
    public @NotNull String getName() {
        return "Procedural Dungeon Entrance Structures";
    }
}

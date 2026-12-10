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

public class EntranceStructureProvider implements DataProvider {
    private static final int MAX_DECORATIVE_ENTRANCE_DEPTH = 22;
    private static final int SHAFT_RADIUS = 2;

    /**
     * Surface blocks that may fall into the shaft they roof: gravel itself, and coarse and rooted
     * dirt, which the desert tomb, frozen and ocean ruin themes weather into sand or gravel
     * (themes.json). Over the shaft they become mud, which every theme weathers into a block that
     * stays put.
     */
    private static final Set<String> FALLING_ROOF_BLOCKS =
            Set.of("minecraft:gravel", "minecraft:coarse_dirt", "minecraft:rooted_dirt");

    private final PackOutput.PathProvider structureResolver;

    public EntranceStructureProvider(final FabricPackOutput output) {
        this.structureResolver =
                output.createPathProvider(PackOutput.Target.DATA_PACK, "structure");
    }

    @Override
    public CompletableFuture<?> run(final CachedOutput writer) {
        final List<CompletableFuture<?>> futures = new ArrayList<>();
        for (EnumDungeonTier tier : EnumDungeonTier.values()) {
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

    private Path structurePath(final EnumDungeonTier tier, final String name) {
        final Identifier id =
                ProceduralDungeon.of("dungeon/entrance/tier_%d/%s".formatted(tier.tier, name));
        return this.structureResolver.file(id, "nbt");
    }

    private static CompoundTag ruinedArchway(final EnumDungeonTier tier) {
        final int depth = decorativeEntranceDepth(tier);
        final int surfaceY = depth;
        final int size = entranceFootprint(tier, 13);
        final StructureBuilder builder = new StructureBuilder(size, depth + 10, size);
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
                tier.tier * 13);

        final int westX = center - radius + 2;
        final int eastX = center + radius - 1;
        final int northZ = center - radius + 2;
        final int southZ = center + radius - 2;
        for (int z = northZ; z <= southZ; z++) {
            if (z != center + 1) {
                buildLowRuinWall(builder, westX, surfaceY + 1, z, unevenHeight(tier, z, 2));
            }
            if (z % 3 != 0) {
                buildLowRuinWall(builder, eastX, surfaceY + 1, z, unevenHeight(tier, z + 3, 1));
            }
        }

        for (int y = surfaceY + 1; y <= surfaceY + 4 + tier.tier / 2; y++) {
            builder.block(westX, y, northZ, "minecraft:stone_bricks");
            if (y < surfaceY + 4 + tier.tier / 2) {
                builder.block(eastX, y, northZ + 1, pickStone(y + tier.tier));
            }
            builder.block(westX + 1, y, southZ, pickStone(y + 7));
            if (tier.tier >= 3 || y <= surfaceY + 3) {
                builder.block(eastX, y, southZ - 1, "minecraft:mossy_cobblestone");
            }
        }
        for (int x = westX + 1; x <= eastX - 1; x++) {
            if (x != center + tier.tier % 2) {
                builder.block(x, surfaceY + 5 + tier.tier / 2, northZ, pickStone(x + tier.tier));
            }
        }
        if (tier.tier >= 4) {
            for (int x = center - 2; x <= center + 3; x++) {
                builder.block(
                        x,
                        surfaceY + 4,
                        southZ,
                        "minecraft:stone_brick_slab",
                        properties("type", "top", "waterlogged", "false"));
            }
        }

        scatterRubble(builder, center, surfaceY + 1, center, radius, tier.tier, 11);
        placeTierSkulls(
                builder, center - radius + 2, surfaceY + 1, center + radius - 2, tier, "east");
        addTierCampFeatures(builder, center, surfaceY + 1, center, radius, tier, 11);
        builder.block(
                center - radius + 3,
                surfaceY + 1,
                center - radius + 4,
                "minecraft:lantern",
                properties("hanging", "false", "waterlogged", "false"));
        if (tier.tier >= 3) {
            builder.block(
                    center + radius - 4,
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

    private static CompoundTag sunkenCourtyard(final EnumDungeonTier tier) {
        final int depth = decorativeEntranceDepth(tier);
        final int surfaceY = depth;
        final int size = entranceFootprint(tier, 15);
        final StructureBuilder builder = new StructureBuilder(size, depth + 9, size);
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
                tier.tier * 19);

        final int min = center - radius;
        final int max = center + radius;
        for (int x = min + 1; x <= max - 1; x++) {
            if (x % 4 != tier.tier % 3) {
                buildLowRuinWall(builder, x, surfaceY + 1, min + 1, unevenHeight(tier, x, 1));
            }
            if (x % 5 != 1) {
                buildLowRuinWall(builder, x, surfaceY + 1, max - 2, unevenHeight(tier, x + 4, 1));
            }
        }
        for (int z = min + 2; z <= max - 3; z++) {
            if (z % 4 != 0) {
                buildLowRuinWall(builder, min + 2, surfaceY + 1, z, unevenHeight(tier, z + 9, 1));
            }
            if (z % 5 != 2 || tier.tier >= 4) {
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
                min + 3,
                surfaceY + 1,
                min + 4,
                "minecraft:lantern",
                properties("hanging", "false", "waterlogged", "false"));
        builder.block(
                max - 4,
                surfaceY + 1,
                center + 3,
                tier.tier >= 4 ? "minecraft:soul_lantern" : "minecraft:lantern",
                properties("hanging", "false", "waterlogged", "false"));
        scatterRubble(builder, center, surfaceY + 1, center, radius, tier.tier + 1, 23);
        placeTierSkulls(builder, center - tier.tier, surfaceY + 1, min + 3, tier, "south");
        addTierCampFeatures(builder, center, surfaceY + 1, center, radius, tier, 23);

        startJigsaw(builder, center, surfaceY + 1, center);
        shaftAccess(builder, center, surfaceY);
        return builder.build();
    }

    private static CompoundTag ritualDescent(final EnumDungeonTier tier) {
        final int depth = decorativeEntranceDepth(tier);
        final int surfaceY = depth;
        final int size = entranceFootprint(tier, 15);
        final StructureBuilder builder = new StructureBuilder(size, depth + 10, size);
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
                tier.tier * 29);

        final int inner = 3 + tier.tier / 2;
        final int outer = Math.min(radius - 2, inner + 2 + tier.tier / 2);
        for (int offset = -outer; offset <= outer; offset++) {
            if (Math.abs(offset) > 1 || tier.tier >= 3) {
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
            if (offset % 3 != 0) {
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
        for (int[] pillar :
                List.of(
                        new int[] {center - outer, center - outer},
                        new int[] {center - outer + 1, center + outer},
                        new int[] {center + outer, center - outer + 2},
                        new int[] {center + outer - 1, center + outer - 1})) {
            for (int y = surfaceY + 1; y <= surfaceY + 3 + tier.tier / 2; y++) {
                builder.block(
                        pillar[0],
                        y,
                        pillar[1],
                        y == surfaceY + 4
                                ? "minecraft:chiseled_stone_bricks"
                                : "minecraft:deepslate_bricks");
            }
            builder.block(
                    pillar[0],
                    surfaceY + 4 + tier.tier / 2,
                    pillar[1],
                    "minecraft:soul_lantern",
                    properties("hanging", "false", "waterlogged", "false"));
        }

        for (int y = 1; y <= surfaceY; y++) {
            final int ring = Math.floorMod(surfaceY - y, 4);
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
            if (Math.abs(offset) == inner || Math.floorMod(offset + tier.tier, 3) == 0) {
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
        scatterRubble(builder, center, surfaceY + 1, center, radius, tier.tier + 2, 37);
        placeTierSkulls(builder, center + inner + 1, surfaceY + 1, center - inner, tier, "west");
        addTierCampFeatures(builder, center, surfaceY + 1, center, radius, tier, 37);
        startJigsaw(builder, center, surfaceY + 2, center);
        shaftAccess(builder, center, surfaceY);
        return builder.build();
    }

    private static void startJigsaw(
            final StructureBuilder builder, final int x, final int y, final int z) {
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
            final StructureBuilder builder, final int center, final int surfaceY) {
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
            final StructureBuilder builder,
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

    private static int decorativeEntranceDepth(final EnumDungeonTier tier) {
        return Math.min(12 + tier.tier * 2, MAX_DECORATIVE_ENTRANCE_DEPTH);
    }

    private static int entranceFootprint(final EnumDungeonTier tier, final int baseSize) {
        return Math.min(baseSize + tier.tier * 4, StructureBuilder.MAX_STRUCTURE_BLOCK_AXIS);
    }

    private static int surfaceRadius(final EnumDungeonTier tier) {
        return 4 + tier.tier * 2;
    }

    private static int unevenHeight(final EnumDungeonTier tier, final int seed, final int minimum) {
        return minimum + Math.floorMod(seed * 7 + tier.tier * 3, 2 + tier.tier / 2);
    }

    /** The surface layer, centred on the shaft it roofs. */
    private static void buildBrokenSurface(
            final StructureBuilder builder,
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
                final int noise = Math.floorMod(x * 31 + z * 17 + seed, 11);
                if (edgeDistance > 0 || noise < 7) {
                    if (noise == 0 && edgeDistance > 1) {
                        builder.block(
                                x,
                                y,
                                z,
                                "minecraft:stone_brick_slab",
                                properties("type", "bottom", "waterlogged", "false"));
                    } else {
                        String surface = pickSurface(x * 31 + z + seed, edgeDistance);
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
                        builder.block(x, y + 1, z, pickStone(x * 13 + z + seed));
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
                if (edgeDistance == 1 && noise < 3) {
                    builder.block(
                            x,
                            y + 1,
                            z,
                            Math.floorMod(seed + x + z, 3) == 0
                                    ? "minecraft:mossy_cobblestone_slab"
                                    : "minecraft:stone_brick_slab",
                            properties("type", "bottom", "waterlogged", "false"));
                }
            }
        }
    }

    private static void buildRoughFloor(
            final StructureBuilder builder,
            final int minX,
            final int maxX,
            final int y,
            final int minZ,
            final int maxZ) {
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                builder.block(x, y, z, pickStone(x * 31 + z));
            }
        }
    }

    private static void buildLowRuinWall(
            final StructureBuilder builder,
            final int x,
            final int y,
            final int z,
            final int height) {
        for (int offset = 0; offset < height; offset++) {
            builder.block(x, y + offset, z, pickStone(x * 17 + y * 7 + z + offset));
        }
    }

    private static void scatterRubble(
            final StructureBuilder builder,
            final int centerX,
            final int y,
            final int centerZ,
            final int radius,
            final int tier,
            final int seed) {
        final int count = 8 + tier * 8;
        for (int i = 0; i < count; i++) {
            final int x =
                    centerX
                            - radius
                            + 1
                            + Math.floorMod(seed + i * 5 + tier * 3, Math.max(1, radius * 2 - 2));
            final int z =
                    centerZ
                            - radius
                            + 1
                            + Math.floorMod(seed * 2 + i * 7 + tier, Math.max(1, radius * 2 - 2));
            if (Math.abs(x - centerX) <= 2 && Math.abs(z - centerZ) <= 2) {
                continue;
            }

            final int noise = Math.floorMod(x * 19 + z * 23 + seed + i, 10);
            if (noise < 5) {
                builder.block(
                        x,
                        y,
                        z,
                        "minecraft:cobblestone_slab",
                        properties("type", noise < 2 ? "top" : "bottom", "waterlogged", "false"));
            } else if (noise < 8) {
                builder.block(x, y, z, pickStone(noise + x + z));
            } else {
                builder.block(x, y, z, "minecraft:cobblestone_wall", wall());
            }
        }
    }

    private static void placeTierSkulls(
            final StructureBuilder builder,
            final int startX,
            final int y,
            final int startZ,
            final EnumDungeonTier tier,
            final String direction) {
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
                    case "east" -> 4;
                    case "south" -> 8;
                    case "west" -> 12;
                    default -> 0;
                };

        for (int i = 0; i < tier.tier; i++) {
            builder.block(
                    startX + dx * i,
                    y,
                    startZ + dz * i,
                    "minecraft:skeleton_skull",
                    properties("rotation", Integer.toString(Math.floorMod(rotation + i, 16))));
        }
    }

    private static void addTierCampFeatures(
            final StructureBuilder builder,
            final int centerX,
            final int y,
            final int centerZ,
            final int radius,
            final EnumDungeonTier tier,
            final int seed) {
        addCampfire(builder, centerX - radius + 4, y, centerZ + radius - 4, Math.floorMod(seed, 4));

        if (tier.tier >= 2) {
            addSupplyCache(builder, centerX + radius - 4, y, centerZ - radius + 4);
        }
        if (tier.tier >= 3) {
            addMarketStall(builder, centerX - radius + 5, y, centerZ - radius + 4, tier.tier >= 5);
        }
        if (tier.tier >= 4) {
            addStable(builder, centerX + radius - 7, y, centerZ + radius - 7);
            addRackArea(builder, centerX + radius - 6, y, centerZ - 1);
        }
        if (tier.tier >= 5) {
            addCampfire(builder, centerX + radius - 5, y, centerZ + radius - 5, 2);
            addMarketStall(builder, centerX - 1, y, centerZ + radius - 8, true);
        }
        addRitualMarkers(builder, centerX, y, centerZ, radius, tier, seed);
    }

    private static void addCampfire(
            final StructureBuilder builder,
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
            final StructureBuilder builder, final int x, final int y, final int z) {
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
            final StructureBuilder builder,
            final int x,
            final int y,
            final int z,
            final boolean large) {
        final int width = large ? 5 : 3;
        final int depth = large ? 4 : 3;
        for (int dx : List.of(0, width - 1)) {
            for (int dz : List.of(0, depth - 1)) {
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
                    y + 3,
                    z,
                    dx % 2 == 0 ? "minecraft:dark_oak_slab" : "minecraft:spruce_slab",
                    slab("bottom"));
            builder.block(
                    x + dx,
                    y + 3,
                    z + depth - 1,
                    dx % 2 == 0 ? "minecraft:spruce_slab" : "minecraft:dark_oak_slab",
                    slab("bottom"));
        }
        for (int dz = 1; dz < depth - 1; dz++) {
            builder.block(x, y + 3, z + dz, "minecraft:spruce_slab", slab("bottom"));
            if (large) {
                builder.block(
                        x + width - 1, y + 3, z + dz, "minecraft:dark_oak_slab", slab("bottom"));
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
            builder.block(x + 3, y, z + 1, "minecraft:cauldron");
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
            final StructureBuilder builder, final int x, final int y, final int z) {
        for (int dx = 0; dx <= 5; dx++) {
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
                        z + 4,
                        dx % 2 == 0 ? "minecraft:dark_oak_fence" : "minecraft:spruce_fence",
                        fence());
            }
        }
        for (int dz = 1; dz <= 3; dz++) {
            builder.block(x, y, z + dz, "minecraft:spruce_fence", fence());
            builder.block(x + 5, y, z + dz, "minecraft:dark_oak_fence", fence());
        }
        builder.block(x + 1, y, z + 1, "minecraft:rooted_dirt");
        builder.block(x + 2, y, z + 1, "minecraft:bone_block", properties("axis", "x"));
        builder.block(x + 4, y, z + 3, "minecraft:cauldron");
        builder.block(
                x + 3,
                y,
                z + 4,
                "minecraft:dark_oak_fence_gate",
                properties(
                        "facing", "south", "in_wall", "false", "open", "true", "powered", "false"));
        builder.block(x + 3, y + 1, z + 1, "minecraft:chain", chain("y"));
    }

    private static void addRackArea(
            final StructureBuilder builder, final int x, final int y, final int z) {
        builder.block(x, y, z, "minecraft:smithing_table");
        builder.block(
                x + 1, y, z, "minecraft:grindstone", properties("face", "floor", "facing", "east"));
        builder.block(x + 2, y, z, "minecraft:chipped_anvil", properties("facing", "north"));
        builder.block(x + 2, y + 1, z - 1, "minecraft:chain", chain("y"));
        builder.block(x + 2, y + 2, z - 1, "minecraft:chain", chain("y"));
        for (int dz = -1; dz <= 1; dz++) {
            builder.block(
                    x + 3, y, z + dz, "minecraft:iron_bars", bars(false, dz < 1, dz > -1, false));
        }
    }

    private static void addRitualMarkers(
            final StructureBuilder builder,
            final int centerX,
            final int y,
            final int centerZ,
            final int radius,
            final EnumDungeonTier tier,
            final int seed) {
        builder.block(centerX - radius + 2, y, centerZ - radius + 2, "minecraft:rooted_dirt");
        builder.block(centerX + radius - 2, y, centerZ + radius - 3, "minecraft:gravel");
        if (tier.tier >= 2) {
            builder.block(
                    centerX - radius + 3,
                    y,
                    centerZ - radius + 2,
                    "minecraft:bone_block",
                    properties("axis", "x"));
            builder.block(
                    centerX - radius + 4,
                    y,
                    centerZ - radius + 2,
                    "minecraft:candle",
                    properties(
                            "candles",
                            Integer.toString(Math.min(4, tier.tier)),
                            "lit",
                            "false",
                            "waterlogged",
                            "false"));
        }
        if (tier.tier >= 3) {
            final int x = centerX + radius - 3;
            final int z = centerZ - radius + 3;
            builder.block(x, y, z, "minecraft:bone_block", properties("axis", "z"));
            builder.block(
                    x,
                    y + 1,
                    z,
                    "minecraft:skeleton_skull",
                    properties("rotation", Integer.toString(Math.floorMod(seed + tier.tier, 16))));
            builder.block(
                    x + 1,
                    y,
                    z,
                    "minecraft:soul_lantern",
                    properties("hanging", "false", "waterlogged", "false"));
        }
        if (tier.tier >= 5) {
            final int x = centerX + radius - 5;
            final int z = centerZ + radius - 2;
            builder.block(x, y, z, "minecraft:damaged_anvil", properties("facing", "east"));
            builder.block(x + 1, y, z, "minecraft:iron_bars", bars(true, false, false, true));
            builder.block(x + 2, y, z, "minecraft:iron_bars", bars(true, false, false, true));
        }
    }

    private static String direction(final int rotation) {
        return switch (Math.floorMod(rotation, 4)) {
            case 1 -> "east";
            case 2 -> "south";
            case 3 -> "west";
            default -> "north";
        };
    }

    private static Map<String, String> stairs(final String facing) {
        return properties(
                "facing", facing, "half", "bottom", "shape", "straight", "waterlogged", "false");
    }

    private static Map<String, String> slab(final String type) {
        return properties("type", type, "waterlogged", "false");
    }

    private static Map<String, String> fence() {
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

    private static Map<String, String> bars(
            final boolean east, final boolean north, final boolean south, final boolean west) {
        return properties(
                "east", Boolean.toString(east),
                "north", Boolean.toString(north),
                "south", Boolean.toString(south),
                "waterlogged", "false",
                "west", Boolean.toString(west));
    }

    private static Map<String, String> chain(final String axis) {
        return properties("axis", axis, "waterlogged", "false");
    }

    private static String pickSurface(final int value, final int edgeDistance) {
        if (edgeDistance > 0) {
            return switch (Math.floorMod(value, 11)) {
                case 0 -> "minecraft:mud";
                case 1 -> "minecraft:coarse_dirt";
                case 2 -> "minecraft:rooted_dirt";
                case 3 -> "minecraft:gravel";
                default -> pickStone(value);
            };
        }
        return Math.floorMod(value, 3) == 0 ? "minecraft:coarse_dirt" : pickStone(value);
    }

    private static String pickStone(final int value) {
        return switch (Math.floorMod(value, 5)) {
            case 0 -> "minecraft:mossy_cobblestone";
            case 1 -> "minecraft:cracked_stone_bricks";
            case 2 -> "minecraft:stone_bricks";
            default -> "minecraft:cobblestone";
        };
    }

    private static Map<String, String> wall() {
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
    public String getName() {
        return "Procedural Dungeon Entrance Structures";
    }
}

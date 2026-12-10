package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.worldgen.structure.EnumDungeonPieceKind;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonPieceSpec;
import com.github.brainage04.procedural_dungeon.worldgen.structure.VariantSinglePoolElement;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Liquids appear only where a template puts them on purpose (owner, 3 Nov 2026: random lava and
 * water flows made the staircases very hard to climb). The deliberate ones are the smiths' forges,
 * the start room's and start shaft's lava, the parkour room's lava pit, the sluice room's water and
 * the sunken courtyard entrance's pool; no theme rule adds one. A flooded theme (Drowned Depths)
 * fills its pieces with water on purpose, and {@link DrownedDepthsGameTests} checks its floors.
 */
public enum FloorLiquidGameTests {
    ;

    /** How close to a staircase's air no liquid outside a trap may come. */
    private static final int STAIRS_DISTANCE = 2;

    /**
     * How close to a corridor's air no liquid outside a trap may come: next to it, where it would
     * spill in. The start room's forge stands two blocks from the corridors that leave the room.
     */
    private static final int CORRIDOR_DISTANCE = 1;

    private static final int SETTLE_TICKS = 100;

    public static @NotNull List<DungeonGameTestSuite.TestCase> tests() {
        return List.of(
                new DungeonGameTestSuite.TestCase(
                        "floor_liquids_only_where_templates_put_them",
                        FloorLiquidGameTests::liquidsOnlyWhereTemplatesPutThem),
                new DungeonGameTestSuite.TestCase(
                        "floor_liquids_passages_keep_out_the_water_around_them",
                        FloorLiquidGameTests::passagesKeepOutTheWaterAroundThem),
                new DungeonGameTestSuite.TestCase(
                        "floor_liquids_rooms_keep_out_the_water_around_them",
                        FloorLiquidGameTests::roomsKeepOutTheWaterAroundThem));
    }

    /**
     * A tier 2 floor of every theme is carved into stone and placed, and left to tick so any liquid
     * flows. Afterwards every liquid cell is one its piece's template holds, or lies in a trap or a
     * puzzle room that keeps its own; and none, outside a trap, is within {@link #STAIRS_DISTANCE}
     * blocks of a staircase's air or {@link #CORRIDOR_DISTANCE} of a corridor's.
     */
    public static void liquidsOnlyWhereTemplatesPutThem(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();

        // Step 1: place the floors and let their chunks tick.
        final List<StagedDungeonLayout> floors = new ArrayList<>();
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            if (!theme.flooded) {
                floors.add(PlacedFloors.placeFloor(level, theme, EnumDungeonTier.TIER_2));
            }
        }
        for (final StagedDungeonLayout floor : floors) {
            PlacedFloors.forceChunks(level, floor, true);
        }

        helper.runAfterDelay(
                SETTLE_TICKS,
                () -> {
                    final List<String> strays = new ArrayList<>();
                    final List<String> besideWalkways = new ArrayList<>();
                    int walkwayCells = 0;
                    for (final StagedDungeonLayout floor : floors) {
                        // Step 2: the cells each template fills with a liquid on purpose.
                        final Set<BlockPos> deliberate = new HashSet<>();
                        final List<BoundingBox> keepTheirOwn = new ArrayList<>();
                        final Set<BlockPos> stairsAir = new HashSet<>();
                        final Set<BlockPos> corridorAir = new HashSet<>();
                        for (final StagedDungeonPieceSpec piece : floor.pieces()) {
                            final EnumDungeonPieceKind kind =
                                    EnumDungeonPieceKind.of(piece.element());
                            if (kind == EnumDungeonPieceKind.TRAP
                                    || kind == EnumDungeonPieceKind.PUZZLE_ROOM) {
                                keepTheirOwn.add(piece.boundingBox());
                            }
                            if (piece.element() instanceof VariantSinglePoolElement variant) {
                                final StructureTemplate template =
                                        level.getStructureTemplateManager()
                                                .getOrCreate(variant.templateLocation());
                                final StructurePlaceSettings settings =
                                        new StructurePlaceSettings().setRotation(piece.rotation());
                                for (final Block liquid : new Block[] {Blocks.WATER, Blocks.LAVA}) {
                                    for (final StructureTemplate.StructureBlockInfo cell :
                                            template.filterBlocks(
                                                    piece.position(), settings, liquid)) {
                                        deliberate.add(cell.pos());
                                    }
                                }
                            }
                            if (kind == EnumDungeonPieceKind.CORRIDOR
                                    || kind == EnumDungeonPieceKind.STAIRS) {
                                final BoundingBox box = piece.boundingBox();
                                for (final BlockPos cell :
                                        BlockPos.betweenClosed(
                                                box.minX(),
                                                box.minY(),
                                                box.minZ(),
                                                box.maxX(),
                                                box.maxY(),
                                                box.maxZ())) {
                                    if (level.getBlockState(cell).isAir()) {
                                        (kind == EnumDungeonPieceKind.STAIRS
                                                        ? stairsAir
                                                        : corridorAir)
                                                .add(cell.immutable());
                                    }
                                }
                            }
                        }
                        walkwayCells += stairsAir.size() + corridorAir.size();

                        // Step 3: read every liquid cell of the floor's pieces (the rock between
                        // them holds none, and reading it would generate its empty chunks).
                        final Set<BlockPos> liquids = new HashSet<>();
                        for (final StagedDungeonPieceSpec piece : floor.pieces()) {
                            final BoundingBox box = piece.boundingBox();
                            for (final BlockPos cell :
                                    BlockPos.betweenClosed(
                                            box.minX(),
                                            box.minY(),
                                            box.minZ(),
                                            box.maxX(),
                                            box.maxY(),
                                            box.maxZ())) {
                                if (!level.getFluidState(cell).isEmpty()) {
                                    liquids.add(cell.immutable());
                                }
                            }
                        }
                        for (final BlockPos at : liquids) {
                            final boolean ownedByTrapOrPuzzle =
                                    keepTheirOwn.stream().anyMatch(box -> box.isInside(at));
                            if (!deliberate.contains(at) && !ownedByTrapOrPuzzle) {
                                strays.add(
                                        "stray "
                                                + level.getBlockState(at).getBlock()
                                                + " at "
                                                + at);
                                continue;
                            }
                            if (ownedByTrapOrPuzzle) {
                                continue;
                            }
                            BlockPos near = nearest(at, stairsAir, STAIRS_DISTANCE);
                            if (near == null) {
                                near = nearest(at, corridorAir, CORRIDOR_DISTANCE);
                            }
                            if (near != null) {
                                besideWalkways.add(
                                        level.getBlockState(at).getBlock()
                                                + " at "
                                                + at
                                                + " is beside the walkway at "
                                                + near);
                            }
                        }
                        PlacedFloors.forceChunks(level, floor, false);
                    }
                    helper.assertTrue(
                            strays.isEmpty() && besideWalkways.isEmpty(),
                            strays.size()
                                    + " stray liquid cells "
                                    + strays.subList(0, Math.min(8, strays.size()))
                                    + " and "
                                    + besideWalkways.size()
                                    + " beside a walkway "
                                    + besideWalkways.subList(
                                            0, Math.min(8, besideWalkways.size())));
                    helper.assertTrue(
                            walkwayCells > 10000,
                            "Too few corridor and staircase cells read: " + walkwayCells);
                    helper.succeed();
                });
    }

    /**
     * A tier 2 floor of every theme is carved into water, as a natural dungeon can be carved into
     * an aquifer, and read in the tick it is placed, before any water flows: no cell the template
     * of the start room, a corridor, a trap or a staircase defines holds a liquid that no template
     * puts there, so none of them kept the water it was placed into. (Cells a template leaves out
     * lie outside its walls and keep the world's block by design.)
     */
    public static void passagesKeepOutTheWaterAroundThem(final @NotNull GameTestHelper helper) {
        templateCellsKeepOutTheWater(helper, EnumDungeonPieceKind::placedWhole, "passage");
    }

    /**
     * As {@link #passagesKeepOutTheWaterAroundThem}, for every other piece: rooms, nooks, the boss
     * room and the key vault. A room still rots, and a rotted wall, floor or ceiling cell that kept
     * the world's block let the aquifer's water or lava into the room.
     *
     * <p>A cell a template puts a structure block in is read like any other: the placement drops
     * structure blocks ({@code BlockIgnoreProcessor.STRUCTURE_BLOCK}, added by {@code
     * SinglePoolElement#getSettings}), and vanilla's {@code handleDataMarker} does nothing with a
     * marker ({@code StructurePoolElement.java:68}), so the cell keeps the world's block unless the
     * mod writes it when it consumes the marker. Those are a puzzle room's lane and clue markers, a
     * guardian's spawn point and the frames room's frame markers.
     */
    public static void roomsKeepOutTheWaterAroundThem(final @NotNull GameTestHelper helper) {
        templateCellsKeepOutTheWater(helper, kind -> !kind.placedWhole(), "room");
    }

    private static void templateCellsKeepOutTheWater(
            final @NotNull GameTestHelper helper,
            final @NotNull Predicate<EnumDungeonPieceKind> read,
            final @NotNull String pieces) {
        final ServerLevel level = helper.getLevel();
        final List<String> faults = new ArrayList<>();
        int cells = 0;
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            if (theme.flooded) {
                continue;
            }
            // Step 1: place the floor into water.
            final StagedDungeonLayout floor =
                    PlacedFloors.placeFloor(level, theme, EnumDungeonTier.TIER_2, Blocks.WATER);

            // Step 2: the cells the templates fill with a liquid on purpose, and the cells the
            // templates of the pieces read define.
            final Set<BlockPos> deliberate = new HashSet<>();
            final Map<BlockPos, StagedDungeonPieceSpec> defined = new HashMap<>();
            for (final StagedDungeonPieceSpec piece : floor.pieces()) {
                if (!(piece.element() instanceof VariantSinglePoolElement variant)) {
                    continue;
                }
                final StructurePlaceSettings settings =
                        new StructurePlaceSettings().setRotation(piece.rotation());
                final boolean readPiece = read.test(EnumDungeonPieceKind.of(piece.element()));
                for (final StructureTemplate.StructureBlockInfo info :
                        level.getStructureTemplateManager()
                                .getOrCreate(variant.templateLocation())
                                .palettes
                                .getFirst()
                                .blocks()) {
                    final BlockPos cell =
                            StructureTemplate.calculateRelativePosition(settings, info.pos())
                                    .offset(piece.position());
                    if (!placedState(level, info).getFluidState().isEmpty()) {
                        deliberate.add(cell);
                    }
                    if (readPiece) {
                        defined.put(cell, piece);
                    }
                }
            }

            // Step 3: read those cells.
            for (final Map.Entry<BlockPos, StagedDungeonPieceSpec> entry : defined.entrySet()) {
                final BlockPos cell = entry.getKey();
                cells++;
                if (!level.getFluidState(cell).isEmpty() && !deliberate.contains(cell)) {
                    faults.add(
                            "%s %s holds %s at %s"
                                    .formatted(
                                            theme.getSerializedName(),
                                            DeadEndGameTests.name(entry.getValue()),
                                            level.getBlockState(cell).getBlock(),
                                            cell));
                }
            }
        }
        helper.assertTrue(
                faults.isEmpty(),
                faults.size()
                        + " cells kept the water: "
                        + faults.subList(0, Math.min(8, faults.size())));
        helper.assertTrue(cells > 10000, "Too few " + pieces + " cells read: " + cells);
        helper.succeed();
    }

    /** The block {@code info} places: a jigsaw's final state, or its own state. */
    private static @NotNull BlockState placedState(
            final @NotNull ServerLevel level,
            final @NotNull StructureTemplate.StructureBlockInfo info) {
        if (!info.state().is(Blocks.JIGSAW) || info.nbt() == null) {
            return info.state();
        }
        try {
            return BlockStateParser.parseForBlock(
                            level.registryAccess().lookupOrThrow(Registries.BLOCK),
                            info.nbt().getStringOr("final_state", "minecraft:air"),
                            false)
                    .blockState();
        } catch (CommandSyntaxException e) {
            throw new AssertionError("Unreadable jigsaw final state in " + info, e);
        }
    }

    /** A cell of {@code cells} within {@code distance} blocks of {@code at}, or null. */
    private static @Nullable BlockPos nearest(
            final @NotNull BlockPos at, final @NotNull Set<BlockPos> cells, final int distance) {
        for (final BlockPos near :
                BlockPos.betweenClosed(
                        at.offset(-distance, -distance, -distance),
                        at.offset(distance, distance, distance))) {
            if (cells.contains(near)) {
                return near.immutable();
            }
        }
        return null;
    }
}

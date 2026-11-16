package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonTier;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPieceKind;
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
import org.jspecify.annotations.Nullable;

/**
 * Liquids appear only where a template puts them on purpose (owner, 3 Nov 2026: random lava and
 * water flows made the staircases very hard to climb). The deliberate ones are the smiths' forges,
 * the start room's and start shaft's lava, the parkour room's lava pit, the sluice room's water and
 * the sunken courtyard entrance's pool; no theme rule adds one.
 */
public final class FloorLiquidGameTests {
    /** How close to a staircase's air no liquid outside a trap may come. */
    private static final int STAIRS_DISTANCE = 2;

    /**
     * How close to a corridor's air no liquid outside a trap may come: next to it, where it would
     * spill in. The start room's forge stands two blocks from the corridors that leave the room.
     */
    private static final int CORRIDOR_DISTANCE = 1;

    private static final int SETTLE_TICKS = 100;

    private FloorLiquidGameTests() {}

    public static List<DungeonGameTestSuite.TestCase> tests() {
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
    public static void liquidsOnlyWhereTemplatesPutThem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();

        // Step 1: place the floors and let their chunks tick.
        List<StagedDungeonLayout> floors = new ArrayList<>();
        for (DungeonTheme theme : DungeonTheme.values()) {
            floors.add(PlacedFloors.placeFloor(level, theme, DungeonTier.TIER_2));
        }
        for (StagedDungeonLayout floor : floors) {
            PlacedFloors.forceChunks(level, floor, true);
        }

        helper.runAfterDelay(
                SETTLE_TICKS,
                () -> {
                    List<String> strays = new ArrayList<>();
                    List<String> besideWalkways = new ArrayList<>();
                    int walkwayCells = 0;
                    for (StagedDungeonLayout floor : floors) {
                        // Step 2: the cells each template fills with a liquid on purpose.
                        Set<BlockPos> deliberate = new HashSet<>();
                        List<BoundingBox> keepTheirOwn = new ArrayList<>();
                        Set<BlockPos> stairsAir = new HashSet<>();
                        Set<BlockPos> corridorAir = new HashSet<>();
                        for (StagedDungeonPieceSpec piece : floor.pieces()) {
                            DungeonPieceKind kind = DungeonPieceKind.of(piece.element());
                            if (kind == DungeonPieceKind.TRAP
                                    || kind == DungeonPieceKind.PUZZLE_ROOM) {
                                keepTheirOwn.add(piece.boundingBox());
                            }
                            if (piece.element() instanceof VariantSinglePoolElement variant) {
                                StructureTemplate template =
                                        level.getStructureTemplateManager()
                                                .getOrCreate(variant.templateLocation());
                                StructurePlaceSettings settings =
                                        new StructurePlaceSettings().setRotation(piece.rotation());
                                for (Block liquid : new Block[] {Blocks.WATER, Blocks.LAVA}) {
                                    for (StructureTemplate.StructureBlockInfo cell :
                                            template.filterBlocks(
                                                    piece.position(), settings, liquid)) {
                                        deliberate.add(cell.pos());
                                    }
                                }
                            }
                            if (kind == DungeonPieceKind.CORRIDOR
                                    || kind == DungeonPieceKind.STAIRS) {
                                BoundingBox box = piece.boundingBox();
                                for (BlockPos cell :
                                        BlockPos.betweenClosed(
                                                box.minX(),
                                                box.minY(),
                                                box.minZ(),
                                                box.maxX(),
                                                box.maxY(),
                                                box.maxZ())) {
                                    if (level.getBlockState(cell).isAir()) {
                                        (kind == DungeonPieceKind.STAIRS ? stairsAir : corridorAir)
                                                .add(cell.immutable());
                                    }
                                }
                            }
                        }
                        walkwayCells += stairsAir.size() + corridorAir.size();

                        // Step 3: read every liquid cell of the floor's pieces (the rock between
                        // them holds none, and reading it would generate its empty chunks).
                        Set<BlockPos> liquids = new HashSet<>();
                        for (StagedDungeonPieceSpec piece : floor.pieces()) {
                            BoundingBox box = piece.boundingBox();
                            for (BlockPos cell :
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
                        for (BlockPos at : liquids) {
                            boolean ownedByTrapOrPuzzle =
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
    public static void passagesKeepOutTheWaterAroundThem(GameTestHelper helper) {
        templateCellsKeepOutTheWater(helper, DungeonPieceKind::placedWhole, "passage");
    }

    /**
     * As {@link #passagesKeepOutTheWaterAroundThem}, for every other piece: rooms, nooks, the boss
     * room and the key vault. A room still rots, and a rotted wall, floor or ceiling cell that kept
     * the world's block let the aquifer's water or lava into the room.
     *
     * <p>A cell a template puts a structure block in is not read: the placement drops structure
     * blocks ({@code BlockIgnoreProcessor.STRUCTURE_BLOCK}, added by {@code
     * SinglePoolElement#getSettings}), so such a cell is never written and keeps whatever the world
     * held there. Those are a puzzle room's lane and clue markers, a guardian's spawn point and the
     * frames room's frame markers: the first run of this test reported 43 cells, all of them the 7
     * markers of one tier 2 bookshelves room.
     */
    public static void roomsKeepOutTheWaterAroundThem(GameTestHelper helper) {
        templateCellsKeepOutTheWater(helper, kind -> !kind.placedWhole(), "room");
    }

    private static void templateCellsKeepOutTheWater(
            GameTestHelper helper, Predicate<DungeonPieceKind> read, String pieces) {
        ServerLevel level = helper.getLevel();
        List<String> faults = new ArrayList<>();
        int cells = 0;
        for (DungeonTheme theme : DungeonTheme.values()) {
            // Step 1: place the floor into water.
            StagedDungeonLayout floor =
                    PlacedFloors.placeFloor(level, theme, DungeonTier.TIER_2, Blocks.WATER);

            // Step 2: the cells the templates fill with a liquid on purpose, and the cells the
            // templates of the pieces read define.
            Set<BlockPos> deliberate = new HashSet<>();
            Map<BlockPos, StagedDungeonPieceSpec> defined = new HashMap<>();
            for (StagedDungeonPieceSpec piece : floor.pieces()) {
                if (!(piece.element() instanceof VariantSinglePoolElement variant)) {
                    continue;
                }
                StructurePlaceSettings settings =
                        new StructurePlaceSettings().setRotation(piece.rotation());
                boolean readPiece = read.test(DungeonPieceKind.of(piece.element()));
                for (StructureTemplate.StructureBlockInfo info :
                        level.getStructureTemplateManager()
                                .getOrCreate(variant.templateLocation())
                                .palettes
                                .getFirst()
                                .blocks()) {
                    if (info.state().is(Blocks.STRUCTURE_BLOCK)) {
                        // The placement drops structure blocks, so this cell is never written and
                        // keeps the world's block: it is a data marker, not a cell the template
                        // defines.
                        continue;
                    }
                    BlockPos cell =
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
            for (Map.Entry<BlockPos, StagedDungeonPieceSpec> entry : defined.entrySet()) {
                BlockPos cell = entry.getKey();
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
    private static BlockState placedState(
            ServerLevel level, StructureTemplate.StructureBlockInfo info) {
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
    private static @Nullable BlockPos nearest(BlockPos at, Set<BlockPos> cells, int distance) {
        for (BlockPos near :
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

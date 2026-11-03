package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonTier;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPieceKind;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonPieceSpec;
import com.github.brainage04.procedural_dungeon.worldgen.structure.VariantSinglePoolElement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jspecify.annotations.Nullable;

/**
 * Liquids appear only where a template puts them on purpose (owner, 3 Nov 2026: random lava and
 * water flows made the staircases very hard to climb). The deliberate ones are the lava trap's
 * strip, the smiths' forges, the start room's and start shaft's lava, the parkour room's lava pit,
 * the sluice room's water and the sunken courtyard entrance's pool; no theme rule adds one.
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
                        FloorLiquidGameTests::liquidsOnlyWhereTemplatesPutThem));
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

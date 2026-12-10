package com.github.brainage04.procedural_dungeon.worldgen.structure;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CartographyTableBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.DecoratedPotBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.LoomBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.SmithingTableBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.StonecutterBlock;
import net.minecraft.world.level.block.TargetBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;

/**
 * Template air in front of an interactive block must come out as air.
 *
 * <p>Map generation fills the ground first and pastes each piece into it, and a template air cell
 * that a processor drops (the rot pass keeps 98% of them) is simply not written: the terrain that
 * was there stays standing. Where that happens next to a chest, a crafting table, a furnace, a
 * door, a lever or a puzzle part, the block ends up buried and cannot be used. This clears exactly
 * those cells: the air cells that the template itself places face to face with an interactive
 * block.
 *
 * <p>Cells are read from the template and transformed with the piece's rotation, so a cell is
 * cleared only where the template asked for air; no block the template placed is ever removed, and
 * cells outside the placement box (another piece's ground) are left alone.
 */
enum DungeonInteractionClearance {
    ;

    private static final int HORIZONTAL_NEIGHBOUR_CELL_COUNT = 5;

    /**
     * The template-local air cells that must not be filled by leftover ground: the walkway a player
     * walks on and the space above it, the cells face to face with an interactive block, and the
     * two cells above every stair. A staircase is one block wide, so a single dropped air cell
     * there seals the route between two floors; the walkway of every piece is protected for the
     * same reason.
     */
    static @NotNull List<BlockPos> cells(final @NotNull StructureTemplate template) {
        final Map<BlockPos, BlockState> states = new HashMap<>();
        for (final StructureTemplate.Palette palette : template.palettes) {
            for (final StructureTemplate.StructureBlockInfo info : palette.blocks()) {
                states.put(info.pos(), info.state());
            }
        }

        final List<BlockPos> cells = new ArrayList<>(walkway(states));
        for (final Map.Entry<BlockPos, BlockState> entry : states.entrySet()) {
            final BlockPos pos = entry.getKey();
            if (entry.getValue().getBlock() instanceof StairBlock) {
                for (int step = 1; step <= 2; step++) {
                    final BlockPos above = pos.above(step);
                    final BlockState state = states.get(above);
                    if (state != null && state.isAir()) {
                        cells.add(above);
                    }
                }
            }
            if (!interactive(entry.getValue())) {
                continue;
            }
            for (final Direction direction : Direction.values()) {
                final BlockPos open = pos.relative(direction);
                final BlockState state = states.get(open);
                if (state != null && state.isAir()) {
                    cells.add(open);
                }
            }
        }
        return cells;
    }

    /**
     * The template's own walkway: the air cells a player can stand in and walk between, seeded at
     * the jigsaw sockets, together with the headroom above each. Read from the template alone,
     * treating every non-air cell as solid, which is all a walkway needs to be protected.
     */
    private static @NotNull List<BlockPos> walkway(
            final @NotNull Map<BlockPos, BlockState> states) {
        final List<BlockPos> seeds = new ArrayList<>();
        final List<BlockPos> walk = new ArrayList<>();
        for (final Map.Entry<BlockPos, BlockState> entry : states.entrySet()) {
            if (entry.getValue().getBlock() instanceof JigsawBlock) {
                for (final BlockPos candidate : neighbours(entry.getKey().above())) {
                    if (standable(states, candidate)) {
                        seeds.add(candidate);
                    }
                }
            }
        }
        final Map<BlockPos, Boolean> seen = new HashMap<>();
        final ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (final BlockPos seed : seeds) {
            if (seen.putIfAbsent(seed, Boolean.TRUE) == null) {
                queue.add(seed);
            }
        }
        while (!queue.isEmpty()) {
            final BlockPos pos = queue.poll();
            walk.add(pos);
            final BlockPos head = pos.above();
            if (states.get(head) != null && states.get(head).isAir()) {
                walk.add(head);
            }
            for (final Direction direction : Direction.Plane.HORIZONTAL) {
                final BlockPos next = pos.relative(direction);
                for (int dy = -1; dy <= 1; dy++) {
                    final BlockPos candidate = next.offset(0, dy, 0);
                    if (seen.containsKey(candidate) || !standable(states, candidate)) {
                        continue;
                    }
                    seen.put(candidate, Boolean.TRUE);
                    queue.add(candidate);
                }
            }
        }
        return walk;
    }

    private static @NotNull List<BlockPos> neighbours(final @NotNull BlockPos pos) {
        final List<BlockPos> cells = new ArrayList<>(HORIZONTAL_NEIGHBOUR_CELL_COUNT);
        cells.add(pos);
        for (final Direction direction : Direction.Plane.HORIZONTAL) {
            cells.add(pos.relative(direction));
        }
        return cells;
    }

    /**
     * A cell a player stands in, judged from the template alone: solid below, air for feet and
     * head.
     */
    private static boolean standable(
            final @NotNull Map<BlockPos, BlockState> states, final @NotNull BlockPos pos) {
        final BlockState floor = states.get(pos.below());
        final BlockState feet = states.get(pos);
        final BlockState head = states.get(pos.above());
        return floor != null
                && !floor.isAir()
                && floor.getFluidState().isEmpty()
                && feet != null
                && feet.isAir()
                && head != null
                && head.isAir();
    }

    /**
     * Clears the leftover ground in the template's clearance cells of one placed part. {@code clip}
     * is the box the part was placed into: cells outside it belong to another part, which clears
     * its own. A cleared cell drops its block record too, since what the placement recorded there
     * (a cobweb the air rule hung over the walkway, or rubble) is gone.
     */
    static void clear(
            final @NotNull WorldGenLevel world,
            final @NotNull List<BlockPos> templateCells,
            final @NotNull BlockPos pos,
            final @NotNull Rotation rotation,
            final @NotNull BoundingBox clip) {
        if (templateCells.isEmpty()) {
            return;
        }
        final StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation);
        final BlockState air = Blocks.AIR.defaultBlockState();
        final DungeonBlockRecords records = StagedPlacementContext.currentRecords();
        for (final BlockPos cell : templateCells) {
            final BlockPos worldPos =
                    StructureTemplate.calculateRelativePosition(settings, cell).offset(pos);
            if (!clip.isInside(worldPos)) {
                continue;
            }
            final BlockState state = world.getBlockState(worldPos);
            if (state.isAir()
                    || state.getBlock() instanceof JigsawBlock
                    || world.getBlockEntity(worldPos) != null) {
                continue;
            }
            world.setBlock(worldPos, air, Block.UPDATE_CLIENTS);
            if (records != null) {
                records.forget(worldPos);
            }
        }
    }

    /**
     * Blocks a player interacts with: containers and crafting stations, doors, and the redstone and
     * mechanisms of puzzle rooms. A cell in front of one of these must stay open, or the block
     * cannot be used.
     */
    static boolean interactive(final @NotNull BlockState state) {
        final Block block = state.getBlock();
        return block instanceof ChestBlock
                || block instanceof BarrelBlock
                || block instanceof AbstractFurnaceBlock
                || block instanceof BrewingStandBlock
                || block instanceof HopperBlock
                || block instanceof DispenserBlock
                || block instanceof ShulkerBoxBlock
                || block instanceof CrafterBlock
                || block instanceof ChiseledBookShelfBlock
                || block instanceof LecternBlock
                || block instanceof DecoratedPotBlock
                || block instanceof CraftingTableBlock
                || block instanceof SmithingTableBlock
                || block instanceof CartographyTableBlock
                || block instanceof LoomBlock
                || block instanceof StonecutterBlock
                || block instanceof GrindstoneBlock
                || block instanceof AnvilBlock
                || block instanceof EnchantingTableBlock
                || block instanceof DoorBlock
                || block instanceof LeverBlock
                || block instanceof ButtonBlock
                || block instanceof BasePressurePlateBlock
                || block instanceof RepeaterBlock
                || block instanceof ComparatorBlock
                || block instanceof TargetBlock
                || block instanceof NoteBlock
                || block instanceof JukeboxBlock
                || block instanceof PistonBaseBlock
                || block instanceof TripWireHookBlock;
    }
}

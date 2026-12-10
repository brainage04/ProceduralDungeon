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

public enum DungeonInteractionClearance {
    ;

    private static final int HORIZONTAL_NEIGHBOUR_CELL_COUNT = 5;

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

    public static boolean interactive(final @NotNull BlockState state) {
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

package com.github.brainage04.procedural_dungeon.worldgen.processor;

import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedPlacementContext;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Floods a flooded theme's pieces: every air cell of a template becomes a water source, except the
 * top cell of each column of open cells at least {@link #POCKET_MIN_HEIGHT} tall, which stays air
 * as a pocket to breathe in under a room's ceiling. Corridors and staircases, lower than that,
 * flood to the top. Puzzle rooms stay dry: their machines (note blocks, redstone, targets) need
 * air.
 *
 * <p>The list puts this processor before {@link FusedDungeonProcessor}, which drops a template air
 * cell where the world is already air: a water cell is never dropped that way, and the pockets are
 * chosen in {@link #finalizeProcessing} from the cells the other processors kept.
 */
public final class FloodProcessor implements StructureProcessor {
    public static final @NotNull FloodProcessor INSTANCE = new FloodProcessor();
    public static final @NotNull MapCodec<FloodProcessor> CODEC = MapCodec.unit(INSTANCE);

    /** The fewest open cells a column needs before its top one stays air. */
    public static final int POCKET_MIN_HEIGHT = 4;

    private static final @NotNull BlockState WATER = Blocks.WATER.defaultBlockState();
    private static final @NotNull BlockState AIR = Blocks.AIR.defaultBlockState();

    private FloodProcessor() {}

    @Override
    public StructureTemplate.@Nullable StructureBlockInfo processBlock(
            final @NotNull LevelReader world,
            final @NotNull BlockPos pos,
            final @NotNull BlockPos pivot,
            final @NotNull BlockPos originalBlockPos,
            final StructureTemplate.@NotNull StructureBlockInfo currentBlockInfo,
            final @NotNull StructurePlaceSettings data) {
        if (!currentBlockInfo.state().isAir() || StagedPlacementContext.placingPuzzleTemplate()) {
            return currentBlockInfo;
        }
        return new StructureTemplate.StructureBlockInfo(currentBlockInfo.pos(), WATER, null);
    }

    @Override
    public @NotNull List<StructureTemplate.StructureBlockInfo> finalizeProcessing(
            final @NotNull ServerLevelAccessor level,
            final @NotNull BlockPos position,
            final @NotNull BlockPos referencePos,
            final @NotNull List<StructureTemplate.StructureBlockInfo> originalBlockInfoList,
            final @NotNull List<StructureTemplate.StructureBlockInfo> processedBlockInfoList,
            final @NotNull StructurePlaceSettings settings) {
        if (StagedPlacementContext.placingPuzzleTemplate()) {
            return processedBlockInfoList;
        }
        final Map<BlockPos, Integer> indices = new HashMap<>();
        for (int i = 0; i < processedBlockInfoList.size(); i++) {
            indices.put(processedBlockInfoList.get(i).pos(), i);
        }
        final List<StructureTemplate.StructureBlockInfo> result =
                new ArrayList<>(processedBlockInfoList);
        for (final StructureTemplate.StructureBlockInfo cell : processedBlockInfoList) {
            if (!cell.state().is(Blocks.WATER)
                    || open(processedBlockInfoList, indices, cell.pos().above())) {
                continue;
            }
            int height = 1;
            BlockPos below = cell.pos().below();
            while (height < POCKET_MIN_HEIGHT && open(processedBlockInfoList, indices, below)) {
                height++;
                below = below.below();
            }
            if (height >= POCKET_MIN_HEIGHT) {
                result.set(
                        indices.get(cell.pos()),
                        new StructureTemplate.StructureBlockInfo(cell.pos(), AIR, null));
            }
        }
        return result;
    }

    private static boolean open(
            final @NotNull List<StructureTemplate.StructureBlockInfo> cells,
            final @NotNull Map<BlockPos, Integer> indices,
            final @NotNull BlockPos pos) {
        final Integer index = indices.get(pos);
        if (index == null) {
            return false;
        }
        final BlockState state = cells.get(index).state();
        return state.isAir() || state.is(Blocks.WATER);
    }

    @Override
    public @NotNull MapCodec<? extends StructureProcessor> codec() {
        return CODEC;
    }
}

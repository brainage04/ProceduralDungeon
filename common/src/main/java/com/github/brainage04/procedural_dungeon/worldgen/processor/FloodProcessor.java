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
public class FloodProcessor implements StructureProcessor {
    public static final FloodProcessor INSTANCE = new FloodProcessor();
    public static final MapCodec<FloodProcessor> CODEC = MapCodec.unit(INSTANCE);

    /** The fewest open cells a column needs before its top one stays air. */
    public static final int POCKET_MIN_HEIGHT = 4;

    private static final BlockState WATER = Blocks.WATER.defaultBlockState();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private FloodProcessor() {}

    @Override
    public StructureTemplate.StructureBlockInfo processBlock(
            LevelReader world,
            BlockPos pos,
            BlockPos pivot,
            BlockPos originalBlockPos,
            StructureTemplate.StructureBlockInfo currentBlockInfo,
            StructurePlaceSettings data) {
        if (!currentBlockInfo.state().isAir() || StagedPlacementContext.placingPuzzleTemplate()) {
            return currentBlockInfo;
        }
        return new StructureTemplate.StructureBlockInfo(currentBlockInfo.pos(), WATER, null);
    }

    @Override
    public List<StructureTemplate.StructureBlockInfo> finalizeProcessing(
            ServerLevelAccessor level,
            BlockPos position,
            BlockPos referencePos,
            List<StructureTemplate.StructureBlockInfo> originalBlockInfoList,
            List<StructureTemplate.StructureBlockInfo> processedBlockInfoList,
            StructurePlaceSettings settings) {
        if (StagedPlacementContext.placingPuzzleTemplate()) {
            return processedBlockInfoList;
        }
        Map<BlockPos, Integer> indices = new HashMap<>();
        for (int i = 0; i < processedBlockInfoList.size(); i++) {
            indices.put(processedBlockInfoList.get(i).pos(), i);
        }
        List<StructureTemplate.StructureBlockInfo> result =
                new ArrayList<>(processedBlockInfoList);
        for (StructureTemplate.StructureBlockInfo cell : processedBlockInfoList) {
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
            List<StructureTemplate.StructureBlockInfo> cells,
            Map<BlockPos, Integer> indices,
            BlockPos pos) {
        Integer index = indices.get(pos);
        if (index == null) {
            return false;
        }
        BlockState state = cells.get(index).state();
        return state.isAir() || state.is(Blocks.WATER);
    }

    @Override
    public MapCodec<? extends StructureProcessor> codec() {
        return CODEC;
    }
}

package com.github.brainage04.procedural_dungeon.worldgen.processor;

import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonGenerationProfiler;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

public class StripInvalidBlockEntityProcessor implements StructureProcessor {
    public static final StripInvalidBlockEntityProcessor INSTANCE =
            new StripInvalidBlockEntityProcessor();
    public static final MapCodec<StripInvalidBlockEntityProcessor> CODEC = MapCodec.unit(INSTANCE);

    private StripInvalidBlockEntityProcessor() {}

    @Override
    public StructureTemplate.StructureBlockInfo processBlock(
            LevelReader world,
            BlockPos pos,
            BlockPos pivot,
            BlockPos originalBlockPos,
            StructureTemplate.StructureBlockInfo currentBlockInfo,
            StructurePlaceSettings data) {
        long start = DungeonGenerationProfiler.start();
        try {
            if (currentBlockInfo.nbt() == null
                    || currentBlockInfo.state().getBlock() instanceof EntityBlock) {
                return currentBlockInfo;
            }

            return new StructureTemplate.StructureBlockInfo(
                    currentBlockInfo.pos(), currentBlockInfo.state(), null);
        } finally {
            if (start != 0L) {
                DungeonGenerationProfiler.recordProcessor(
                        "procedural_dungeon:strip_invalid_block_entity", System.nanoTime() - start);
            }
        }
    }

    @Override
    public MapCodec<? extends StructureProcessor> codec() {
        return CODEC;
    }
}

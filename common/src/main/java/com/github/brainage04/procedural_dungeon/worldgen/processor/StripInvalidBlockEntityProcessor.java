package com.github.brainage04.procedural_dungeon.worldgen.processor;

import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonGenerationProfiler;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class StripInvalidBlockEntityProcessor implements StructureProcessor {
    public static final @NotNull StripInvalidBlockEntityProcessor INSTANCE =
            new StripInvalidBlockEntityProcessor();
    public static final @NotNull MapCodec<StripInvalidBlockEntityProcessor> CODEC =
            MapCodec.unit(INSTANCE);

    private StripInvalidBlockEntityProcessor() {}

    @Override
    public StructureTemplate.@Nullable StructureBlockInfo processBlock(
            final @NotNull LevelReader world,
            final @NotNull BlockPos pos,
            final @NotNull BlockPos pivot,
            final @NotNull BlockPos originalBlockPos,
            final StructureTemplate.@NotNull StructureBlockInfo currentBlockInfo,
            final @NotNull StructurePlaceSettings data) {
        final long start = DungeonGenerationProfiler.start();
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
    public @NotNull MapCodec<? extends StructureProcessor> codec() {
        return CODEC;
    }
}

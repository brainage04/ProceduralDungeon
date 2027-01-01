package com.github.brainage04.procedural_dungeon.worldgen.processor;

import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonGenerationProfiler;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ReplaceJigsawPoolProcessor implements StructureProcessor {
    public static final @NotNull MapCodec<ReplaceJigsawPoolProcessor> CODEC =
            RecordCodecBuilder.mapCodec(
                    instance ->
                            instance.group(
                                            Codec.unboundedMap(Identifier.CODEC, Identifier.CODEC)
                                                    .fieldOf("replacements")
                                                    .forGetter(processor -> processor.replacements))
                                    .apply(instance, ReplaceJigsawPoolProcessor::new));

    private final @NotNull Map<Identifier, Identifier> replacements;

    public ReplaceJigsawPoolProcessor(final @NotNull Map<Identifier, Identifier> replacements) {
        this.replacements = replacements;
    }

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
            if (!currentBlockInfo.state().is(Blocks.JIGSAW) || currentBlockInfo.nbt() == null) {
                return currentBlockInfo;
            }

            final CompoundTag copy = currentBlockInfo.nbt().copy();
            boolean changed = this.replacePool(copy, "pool");
            changed |= this.replacePool(copy, "target_pool");

            if (!changed) {
                return currentBlockInfo;
            }

            return new StructureTemplate.StructureBlockInfo(
                    currentBlockInfo.pos(), currentBlockInfo.state(), copy);
        } finally {
            if (start != 0L) {
                DungeonGenerationProfiler.recordProcessor(
                        "procedural_dungeon:replace_jigsaw_pools", System.nanoTime() - start);
            }
        }
    }

    private boolean replacePool(final @NotNull CompoundTag nbt, final @NotNull String key) {
        final String oldPool = nbt.getString(key).orElse(null);
        if (oldPool == null) {
            return false;
        }

        final Identifier oldId = Identifier.tryParse(oldPool);
        if (oldId == null) {
            return false;
        }

        final Identifier newId = this.replacements.get(oldId);
        if (newId == null) {
            return false;
        }

        nbt.putString(key, newId.toString());
        return true;
    }

    @Override
    public @NotNull MapCodec<? extends StructureProcessor> codec() {
        return CODEC;
    }
}

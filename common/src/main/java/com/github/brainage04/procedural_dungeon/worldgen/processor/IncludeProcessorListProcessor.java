package com.github.brainage04.procedural_dungeon.worldgen.processor;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class IncludeProcessorListProcessor implements StructureProcessor {
    public static final @NotNull MapCodec<IncludeProcessorListProcessor> CODEC =
            RecordCodecBuilder.mapCodec(
                    instance ->
                            instance.group(
                                            ResourceKey.codec(Registries.PROCESSOR_LIST)
                                                    .listOf()
                                                    .fieldOf("processors")
                                                    .forGetter(
                                                            processor -> processor.processorLists))
                                    .apply(instance, IncludeProcessorListProcessor::new));

    private final @NotNull List<ResourceKey<StructureProcessorList>> processorLists;
    private volatile @Nullable List<StructureProcessor> cachedProcessors;

    public IncludeProcessorListProcessor(
            final @NotNull List<ResourceKey<StructureProcessorList>> processorLists) {
        this.processorLists = List.copyOf(processorLists);
    }

    @Override
    public StructureTemplate.@Nullable StructureBlockInfo processBlock(
            final @NotNull LevelReader world,
            final @NotNull BlockPos pos,
            final @NotNull BlockPos pivot,
            final @NotNull BlockPos originalBlockPos,
            final StructureTemplate.@NotNull StructureBlockInfo currentBlockInfo,
            final @NotNull StructurePlaceSettings data) {
        StructureTemplate.StructureBlockInfo result = currentBlockInfo;
        for (final StructureProcessor processor : this.resolveProcessors(world)) {
            if (result == null) {
                return null;
            }
            result = processor.processBlock(world, pos, pivot, originalBlockPos, result, data);
        }
        return result;
    }

    @Override
    public @NotNull List<StructureTemplate.StructureBlockInfo> finalizeProcessing(
            final @NotNull ServerLevelAccessor world,
            final @NotNull BlockPos pos,
            final @NotNull BlockPos pivot,
            final @NotNull List<StructureTemplate.StructureBlockInfo> originalBlockInfos,
            final @NotNull List<StructureTemplate.StructureBlockInfo> processedBlockInfos,
            final @NotNull StructurePlaceSettings data) {
        List<StructureTemplate.StructureBlockInfo> result = processedBlockInfos;
        for (final StructureProcessor processor : this.resolveProcessors(world)) {
            result =
                    processor.finalizeProcessing(
                            world, pos, pivot, originalBlockInfos, result, data);
        }
        return result;
    }

    private @NotNull List<StructureProcessor> resolveProcessors(final @NotNull LevelReader world) {
        List<StructureProcessor> processors = this.cachedProcessors;
        if (processors == null) {
            final Registry<StructureProcessorList> registry =
                    world.registryAccess().lookupOrThrow(Registries.PROCESSOR_LIST);
            final List<StructureProcessor> resolved = new ArrayList<>();
            final Deque<ResourceKey<StructureProcessorList>> stack = new ArrayDeque<>();
            for (final ResourceKey<StructureProcessorList> key : this.processorLists) {
                flatten(registry, key, stack, resolved);
            }
            processors = List.copyOf(resolved);
            this.cachedProcessors = processors;
        }
        return processors;
    }

    private static void flatten(
            final @NotNull Registry<StructureProcessorList> registry,
            final @NotNull ResourceKey<StructureProcessorList> processorList,
            final @NotNull Deque<ResourceKey<StructureProcessorList>> stack,
            final @NotNull List<StructureProcessor> output) {
        if (stack.contains(processorList)) {
            throw new IllegalStateException(
                    "Recursive processor list include: " + stack + " -> " + processorList);
        }

        stack.push(processorList);
        try {
            for (final StructureProcessor processor :
                    registry.getValueOrThrow(processorList).list()) {
                if (processor instanceof IncludeProcessorListProcessor include) {
                    for (final ResourceKey<StructureProcessorList> nestedKey :
                            include.processorLists) {
                        flatten(registry, nestedKey, stack, output);
                    }
                } else {
                    output.add(processor);
                }
            }
        } finally {
            stack.pop();
        }
    }

    @Override
    public @NotNull MapCodec<? extends StructureProcessor> codec() {
        return CODEC;
    }
}

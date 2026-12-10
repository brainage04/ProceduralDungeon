package com.github.brainage04.procedural_dungeon.worldgen.processor;

import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonGenerationProfiler;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ReplaceLootTableProcessor implements StructureProcessor {
    public static final @NotNull MapCodec<ReplaceLootTableProcessor> CODEC =
            RecordCodecBuilder.mapCodec(
                    instance ->
                            instance.group(
                                            Codec.unboundedMap(Identifier.CODEC, Identifier.CODEC)
                                                    .fieldOf("replacements")
                                                    .forGetter(processor -> processor.replacements))
                                    .apply(instance, ReplaceLootTableProcessor::new));

    private final @NotNull Map<Identifier, Identifier> replacements;

    public ReplaceLootTableProcessor(final @NotNull Map<Identifier, Identifier> replacements) {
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
            final CompoundTag nbt = currentBlockInfo.nbt();
            if (nbt == null) {
                return currentBlockInfo;
            }

            return replaceFromIdentifiers(currentBlockInfo, nbt, this.replacements, data);
        } finally {
            if (start != 0L) {
                DungeonGenerationProfiler.recordProcessor(
                        "procedural_dungeon:replace_loot_tables", System.nanoTime() - start);
            }
        }
    }

    static @NotNull Map<String, String> toStringMap(
            final @NotNull Map<Identifier, Identifier> replacements) {
        return replacements.entrySet().stream()
                .collect(
                        Collectors.toUnmodifiableMap(
                                entry -> entry.getKey().toString(),
                                entry -> entry.getValue().toString()));
    }

    static StructureTemplate.@NotNull StructureBlockInfo replaceFromStrings(
            final StructureTemplate.@NotNull StructureBlockInfo blockInfo,
            final @NotNull CompoundTag nbt,
            final @NotNull Map<String, String> replacements,
            final @NotNull StructurePlaceSettings data) {
        final String oldLootTable = nbt.getString("LootTable").orElse(null);
        if (oldLootTable == null) {
            return blockInfo;
        }
        final String newLootTable = replacements.get(oldLootTable);
        return newLootTable == null ? blockInfo : withLootTable(blockInfo, nbt, newLootTable, data);
    }

    private static StructureTemplate.@NotNull StructureBlockInfo replaceFromIdentifiers(
            final StructureTemplate.@NotNull StructureBlockInfo blockInfo,
            final @NotNull CompoundTag nbt,
            final @NotNull Map<Identifier, Identifier> replacements,
            final @NotNull StructurePlaceSettings data) {
        final String oldLootTable = nbt.getString("LootTable").orElse(null);
        if (oldLootTable == null) {
            return blockInfo;
        }
        final Identifier oldId = Identifier.tryParse(oldLootTable);
        if (oldId == null) {
            return blockInfo;
        }
        final Identifier newId = replacements.get(oldId);
        return newId == null ? blockInfo : withLootTable(blockInfo, nbt, newId.toString(), data);
    }

    private static StructureTemplate.@NotNull StructureBlockInfo withLootTable(
            final StructureTemplate.@NotNull StructureBlockInfo blockInfo,
            final @NotNull CompoundTag nbt,
            final @NotNull String newLootTable,
            final @NotNull StructurePlaceSettings data) {
        final CompoundTag copy = nbt.copy();
        copy.putString("LootTable", newLootTable);
        copy.putLong("LootTableSeed", data.getRandom(blockInfo.pos()).nextLong());
        return new StructureTemplate.StructureBlockInfo(blockInfo.pos(), blockInfo.state(), copy);
    }

    @Override
    public @NotNull MapCodec<? extends StructureProcessor> codec() {
        return CODEC;
    }
}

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

            final String oldLootTable = nbt.getString("LootTable").orElse(null);
            if (oldLootTable == null) {
                return currentBlockInfo;
            }

            final Identifier oldId = Identifier.tryParse(oldLootTable);
            if (oldId == null) {
                return currentBlockInfo;
            }

            final Identifier newId = this.replacements.get(oldId);
            if (newId == null) {
                return currentBlockInfo;
            }

            final CompoundTag copy = nbt.copy();
            copy.putString("LootTable", newId.toString());
            copy.putLong("LootTableSeed", data.getRandom(currentBlockInfo.pos()).nextLong());
            return new StructureTemplate.StructureBlockInfo(
                    currentBlockInfo.pos(), currentBlockInfo.state(), copy);
        } finally {
            if (start != 0L) {
                DungeonGenerationProfiler.recordProcessor(
                        "procedural_dungeon:replace_loot_tables", System.nanoTime() - start);
            }
        }
    }

    @Override
    public @NotNull MapCodec<? extends StructureProcessor> codec() {
        return CODEC;
    }
}

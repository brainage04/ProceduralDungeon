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
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class LootTableAndBlockEntityProcessor implements StructureProcessor {
    public static final @NotNull MapCodec<LootTableAndBlockEntityProcessor> CODEC =
            RecordCodecBuilder.mapCodec(
                    instance ->
                            instance.group(
                                            Codec.unboundedMap(Identifier.CODEC, Identifier.CODEC)
                                                    .fieldOf("loot_table_replacements")
                                                    .forGetter(
                                                            processor ->
                                                                    processor
                                                                            .lootTableReplacements))
                                    .apply(instance, LootTableAndBlockEntityProcessor::new));

    private final @NotNull Map<Identifier, Identifier> lootTableReplacements;
    private final @NotNull Map<String, String> lootTableReplacementStrings;

    public LootTableAndBlockEntityProcessor(
            final @NotNull Map<Identifier, Identifier> lootTableReplacements) {
        this.lootTableReplacements = lootTableReplacements;
        this.lootTableReplacementStrings =
                ReplaceLootTableProcessor.toStringMap(lootTableReplacements);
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

            if (!(currentBlockInfo.state().getBlock() instanceof EntityBlock)) {
                return new StructureTemplate.StructureBlockInfo(
                        currentBlockInfo.pos(), currentBlockInfo.state(), null);
            }

            return ReplaceLootTableProcessor.replaceFromStrings(
                    currentBlockInfo, nbt, this.lootTableReplacementStrings, data);
        } finally {
            if (start != 0L) {
                DungeonGenerationProfiler.recordProcessor(
                        "procedural_dungeon:loot_tables_and_block_entities",
                        System.nanoTime() - start);
            }
        }
    }

    @Override
    public @NotNull MapCodec<? extends StructureProcessor> codec() {
        return CODEC;
    }
}

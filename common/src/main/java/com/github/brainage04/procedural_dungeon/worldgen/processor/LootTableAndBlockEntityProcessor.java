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
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

public class LootTableAndBlockEntityProcessor implements StructureProcessor {
    public static final MapCodec<LootTableAndBlockEntityProcessor> CODEC =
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

    private final Map<Identifier, Identifier> lootTableReplacements;
    private final Map<String, String> lootTableReplacementStrings;

    public LootTableAndBlockEntityProcessor(Map<Identifier, Identifier> lootTableReplacements) {
        this.lootTableReplacements = lootTableReplacements;
        this.lootTableReplacementStrings =
                lootTableReplacements.entrySet().stream()
                        .collect(
                                Collectors.toUnmodifiableMap(
                                        entry -> entry.getKey().toString(),
                                        entry -> entry.getValue().toString()));
    }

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
            CompoundTag nbt = currentBlockInfo.nbt();
            if (nbt == null) {
                return currentBlockInfo;
            }

            if (!(currentBlockInfo.state().getBlock() instanceof EntityBlock)) {
                return new StructureTemplate.StructureBlockInfo(
                        currentBlockInfo.pos(), currentBlockInfo.state(), null);
            }

            String oldLootTable = nbt.getString("LootTable").orElse(null);
            if (oldLootTable == null) {
                return currentBlockInfo;
            }

            String newLootTable = lootTableReplacementStrings.get(oldLootTable);
            if (newLootTable == null) {
                return currentBlockInfo;
            }

            CompoundTag copy = nbt.copy();
            copy.putString("LootTable", newLootTable);
            copy.putLong("LootTableSeed", data.getRandom(currentBlockInfo.pos()).nextLong());
            return new StructureTemplate.StructureBlockInfo(
                    currentBlockInfo.pos(), currentBlockInfo.state(), copy);
        } finally {
            if (start != 0L) {
                DungeonGenerationProfiler.recordProcessor(
                        "procedural_dungeon:loot_tables_and_block_entities",
                        System.nanoTime() - start);
            }
        }
    }

    @Override
    public MapCodec<? extends StructureProcessor> codec() {
        return CODEC;
    }
}

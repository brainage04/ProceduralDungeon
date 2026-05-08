package com.github.brainage04.procedural_dungeon.datagen.core;

import com.github.brainage04.procedural_dungeon.dungeon.DungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonTier;
import com.github.brainage04.procedural_dungeon.datagen.loot_table.DungeonLootTableProvider;
import com.github.brainage04.procedural_dungeon.worldgen.processor.LootTableAndBlockEntityProcessor;
import com.github.brainage04.procedural_dungeon.worldgen.processor.ThemeShapeReplacementProcessor;
import com.github.brainage04.procedural_dungeon.util.RegistryKeyUtils;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricDynamicRegistryProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.AlwaysTrueTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockAgeProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockRotProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.ProcessorRule;
import net.minecraft.world.level.levelgen.structure.templatesystem.RandomBlockMatchTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;

public class ProceduralDungeonGenerator extends FabricDynamicRegistryProvider {
    public static final List<String> BASE_STRUCTURES = List.of(
            "dungeon/start",
            "dungeon/hallway/small",
            "dungeon/hallway/medium",
            "dungeon/hallway/large",
            "dungeon/hallway/end/small",
            "dungeon/hallway/end/medium",
            "dungeon/hallway/end/large",
            "dungeon/hallway/loot/small",
            "dungeon/hallway/loot/medium",
            "dungeon/hallway/loot/large",
            "dungeon/hallway/room/armorsmith",
            "dungeon/hallway/room/enchanter",
            "dungeon/hallway/room/spawner_corridor",
            "dungeon/hallway/room/staircase_diagonal_down",
            "dungeon/hallway/room/staircase_diagonal_up",
            "dungeon/hallway/room/staircase_spiral_down",
            "dungeon/hallway/room/staircase_spiral_up",
            "dungeon/hallway/room/toolsmith",
            "dungeon/hallway/room/weaponsmith",
            "dungeon/hallway/trap/dripstone",
            "dungeon/hallway/trap/lava",
            "dungeon/hallway/trap/negative_potions",
            "dungeon/hallway/trap/spawners"
    );
    private static final Set<String> THEME_SHAPE_INPUTS = Set.of(
            BuiltInRegistries.BLOCK.getKey(Blocks.COBBLESTONE_STAIRS).toString(),
            BuiltInRegistries.BLOCK.getKey(Blocks.STONE_BRICK_STAIRS).toString(),
            BuiltInRegistries.BLOCK.getKey(Blocks.MOSSY_STONE_BRICK_STAIRS).toString(),
            BuiltInRegistries.BLOCK.getKey(Blocks.COBBLESTONE_SLAB).toString(),
            BuiltInRegistries.BLOCK.getKey(Blocks.STONE_SLAB).toString(),
            BuiltInRegistries.BLOCK.getKey(Blocks.STONE_BRICK_SLAB).toString(),
            BuiltInRegistries.BLOCK.getKey(Blocks.MOSSY_STONE_BRICK_SLAB).toString(),
            BuiltInRegistries.BLOCK.getKey(Blocks.COBBLESTONE_WALL).toString(),
            BuiltInRegistries.BLOCK.getKey(Blocks.MOSSY_STONE_BRICK_WALL).toString()
    );
    private static final Map<String, TemplateCapabilities> TEMPLATE_CAPABILITIES = BASE_STRUCTURES.stream()
            .collect(Collectors.toUnmodifiableMap(structure -> structure, ProceduralDungeonGenerator::readTemplateCapabilities));

    private static final List<String> TIERED_LOOT_TABLES = List.of(
            "hallway_end",
            "hallway_loot",
            "armorsmith",
            "weaponsmith",
            "toolsmith",
            "enchanter",
            "hallway/trap/negative_potions"
    );

    public ProceduralDungeonGenerator(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registriesFuture) {
        super(output, registriesFuture);
    }

    private static StructureProcessorList createLootTable(DungeonTier tier) {
        return create(List.of(new LootTableAndBlockEntityProcessor(createLootTableReplacements(tier))));
    }

    private static Map<Identifier, Identifier> createLootTableReplacements(DungeonTier tier) {
        return TIERED_LOOT_TABLES.stream().collect(Collectors.toUnmodifiableMap(
                DungeonLootTableProvider::getLootTableId,
                table -> DungeonLootTableProvider.getLootTableId(table, tier)
        ));
    }

    private static StructureProcessorList create(List<StructureProcessor> rules) {
        return new StructureProcessorList(rules);
    }

    private static StructureProcessorList createBasic(List<DungeonTheme.ProcessorRuleSpec> rules) {
        List<ProcessorRule> processorRules = new ArrayList<>(rules.size());

        for (DungeonTheme.ProcessorRuleSpec rule : rules) {
            processorRules.add(new ProcessorRule(
                    new RandomBlockMatchTest(block(rule.input()), rule.probability()),
                    AlwaysTrueTest.INSTANCE,
                    block(rule.output()).defaultBlockState()
            ));
        }

        return create(List.of(new RuleProcessor(processorRules)));
    }

    private static StructureProcessorList createDecay() {
        return create(List.of(
                new BlockAgeProcessor(DungeonTheme.ageChance()),
                new BlockRotProcessor(DungeonTheme.rotChance())
        ));
    }

    private static StructureProcessorList createThemeShapes(DungeonTheme theme) {
        DungeonTheme.ShapeReplacementSpec replacements = theme.shapeReplacements;
        return create(List.of(new ThemeShapeReplacementProcessor(
                Identifier.parse(replacements.fallback()),
                optionalIdentifier(replacements.stairs()),
                optionalIdentifier(replacements.slab()),
                optionalIdentifier(replacements.wall())
        )));
    }

    private static Optional<Identifier> optionalIdentifier(String id) {
        return id == null ? Optional.empty() : Optional.of(Identifier.parse(id));
    }

    private static Block block(String id) {
        Identifier identifier = Identifier.parse(id);
        if (!BuiltInRegistries.BLOCK.containsKey(identifier)) {
            throw new IllegalArgumentException("Unknown processor rule block: " + id);
        }
        return BuiltInRegistries.BLOCK.getValue(identifier);
    }

    @Override
    protected void configure(HolderLookup.Provider registries, Entries entries) {
        for (DungeonTheme theme : DungeonTheme.values()) {
            for (DungeonTier tier : DungeonTier.values()) {
                String key = RegistryKeyUtils.getKeyString(theme, tier);
                generateProcessorList(entries, key, tier, theme, TemplateCapabilities.full());
                for (String structure : BASE_STRUCTURES) {
                    generateProcessorList(entries, templateProcessorKey(key, structure), tier, theme, TEMPLATE_CAPABILITIES.get(structure));
                }
            }
        }
    }

    private static void generateProcessorList(Entries entries, String key, DungeonTier tier, DungeonTheme theme, TemplateCapabilities capabilities) {
        List<StructureProcessor> processors = new ArrayList<>();
        addBasic(processors, DungeonTheme.bookshelfRules(), capabilities);
        addBasic(processors, DungeonTheme.mineralRules(), capabilities);
        addBasic(processors, DungeonTheme.airRules(), capabilities);
        processors.addAll(createDecay().list());
        if (capabilities.hasThemeShapes()) {
            processors.addAll(createThemeShapes(theme).list());
        }
        addBasic(processors, theme.processorRules, capabilities);
        if (capabilities.hasNbt()) {
            processors.addAll(createLootTable(tier).list());
        }

        StructureProcessorList structureProcessorList = new StructureProcessorList(
                List.copyOf(processors)
        );

        var processorListKey = RegistryKeyUtils.create(Registries.PROCESSOR_LIST, key);
        entries.add(processorListKey, structureProcessorList);
    }

    public static String templateProcessorKey(String key, String structure) {
        return "%s/template/%s".formatted(key, structure.substring("dungeon/".length()));
    }

    private static void addBasic(List<StructureProcessor> processors, List<DungeonTheme.ProcessorRuleSpec> rules, TemplateCapabilities capabilities) {
        List<DungeonTheme.ProcessorRuleSpec> matchingRules = rules.stream()
                .filter(rule -> capabilities.hasBlock(rule.input()))
                .toList();
        if (!matchingRules.isEmpty()) {
            processors.addAll(createBasic(matchingRules).list());
        }
    }

    private static TemplateCapabilities readTemplateCapabilities(String structure) {
        String resource = "data/procedural_dungeon/structure/%s.nbt".formatted(structure);
        InputStream input = ProceduralDungeonGenerator.class.getClassLoader().getResourceAsStream(resource);
        if (input == null) {
            throw new IllegalStateException("Missing source structure resource: " + resource);
        }

        try (input) {
            CompoundTag tag = NbtIo.readCompressed(input, NbtAccounter.unlimitedHeap());
            Set<String> paletteBlocks = new HashSet<>();
            List<String> paletteBlockList = new ArrayList<>();
            ListTag palette = tag.getListOrEmpty("palette");
            for (int i = 0; i < palette.size(); i++) {
                String block = palette.getCompoundOrEmpty(i).getString("Name").orElse(null);
                if (block != null) {
                    paletteBlocks.add(block);
                }
                paletteBlockList.add(block);
            }

            boolean needsNbtProcessor = false;
            ListTag blocks = tag.getListOrEmpty("blocks");
            for (int i = 0; i < blocks.size(); i++) {
                CompoundTag block = blocks.getCompoundOrEmpty(i);
                int stateIndex = block.getIntOr("state", -1);
                if (block.contains("nbt")
                        && stateIndex >= 0
                        && stateIndex < paletteBlockList.size()
                        && isRelevantNbtBlock(paletteBlockList.get(stateIndex))) {
                    needsNbtProcessor = true;
                    break;
                }
            }

            return new TemplateCapabilities(Set.copyOf(paletteBlocks), needsNbtProcessor);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read source structure resource: " + resource, e);
        }
    }

    private static boolean isRelevantNbtBlock(String blockId) {
        return blockId != null
                && !blockId.equals("minecraft:jigsaw")
                && !blockId.equals("minecraft:structure_block");
    }

    @Override
    public String getName() {
        return "Procedural Dungeon Generator";
    }

    private record TemplateCapabilities(Set<String> paletteBlocks, boolean hasNbt) {
        private static TemplateCapabilities full() {
            return new TemplateCapabilities(Set.of(), true);
        }

        private boolean hasBlock(String id) {
            return paletteBlocks.isEmpty() || paletteBlocks.contains(id);
        }

        private boolean hasThemeShapes() {
            return paletteBlocks.isEmpty() || THEME_SHAPE_INPUTS.stream().anyMatch(paletteBlocks::contains);
        }
    }
}

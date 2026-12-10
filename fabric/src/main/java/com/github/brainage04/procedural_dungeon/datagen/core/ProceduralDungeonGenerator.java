package com.github.brainage04.procedural_dungeon.datagen.core;

import com.github.brainage04.procedural_dungeon.datagen.loot_table.DungeonLootTableProvider;
import com.github.brainage04.procedural_dungeon.dungeon.DungeonSpecLoader;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.util.RegistryKeyUtils;
import com.github.brainage04.procedural_dungeon.worldgen.processor.FloodProcessor;
import com.github.brainage04.procedural_dungeon.worldgen.processor.FusedDungeonProcessor;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricDynamicRegistryProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ProceduralDungeonGenerator extends FabricDynamicRegistryProvider {
    public static final @NotNull List<String> BASE_STRUCTURES =
            List.of(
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
                    "dungeon/hallway/room/staircase_spiral_down",
                    "dungeon/hallway/room/toolsmith",
                    "dungeon/hallway/room/weaponsmith",
                    "dungeon/hallway/trap/dripstone",
                    "dungeon/hallway/trap/lava",
                    "dungeon/hallway/trap/negative_potions",
                    "dungeon/hallway/trap/spawners");
    private static final @NotNull Map<String, TemplateCapabilities> TEMPLATE_CAPABILITIES =
            BASE_STRUCTURES.stream()
                    .collect(
                            Collectors.toUnmodifiableMap(
                                    structure -> structure,
                                    ProceduralDungeonGenerator::readTemplateCapabilities));

    private static final @NotNull List<String> TIERED_LOOT_TABLES =
            List.of(
                    "starter_loot",
                    "hallway_end",
                    "hallway_loot",
                    "armorsmith",
                    "weaponsmith",
                    "toolsmith",
                    "enchanter",
                    "hallway/trap/negative_potions",
                    "boss_key_vault",
                    "boss_room",
                    "miniboss_room",
                    "puzzle_room",
                    "trial_spawner",
                    "trial_spawner/ominous");

    public ProceduralDungeonGenerator(
            final @NotNull FabricPackOutput output,
            final @NotNull CompletableFuture<HolderLookup.Provider> registriesFuture) {
        super(output, registriesFuture);
    }

    private static @NotNull Map<Identifier, Identifier> createLootTableReplacements(
            final @NotNull EnumDungeonTheme theme, final @NotNull EnumDungeonTier tier) {
        return TIERED_LOOT_TABLES.stream()
                .collect(
                        Collectors.toUnmodifiableMap(
                                DungeonLootTableProvider::getLootTableId,
                                table ->
                                        DungeonLootTableProvider.getLootTableReplacementId(
                                                table, theme, tier)));
    }

    private static @NotNull StructureProcessorList create(
            final @NotNull List<StructureProcessor> rules) {
        return new StructureProcessorList(rules);
    }

    private static @NotNull Optional<Identifier> optionalIdentifier(final @Nullable String id) {
        return id == null ? Optional.empty() : Optional.of(Identifier.parse(id));
    }

    @Override
    protected void configure(
            final HolderLookup.@NotNull Provider registries, final @NotNull Entries entries) {
        final Set<String> generatedKeys = new HashSet<>();
        final Map<String, TemplateList> templateLists = new HashMap<>();
        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
                final String key = RegistryKeyUtils.getKeyString(theme, tier);
                addProcessorList(
                        entries,
                        generatedKeys,
                        key,
                        createFusedProcessorList(tier, theme, TemplateCapabilities.full()));
                // Every template keeps its lists, also the lava trap, which no pool offers any
                // more (owner, 5 Nov 2026): dungeons saved before name its lists, and vanilla drops
                // a pending piece whose list is missing (see addLegacyProcessorLists).
                for (final String structure : BASE_STRUCTURES) {
                    final TemplateCapabilities capabilities = TEMPLATE_CAPABILITIES.get(structure);
                    final String templateKey =
                            templateListKey(theme, tier.tier, structure, capabilities);
                    templateLists.putIfAbsent(
                            templateKey, new TemplateList(theme, tier, capabilities));
                    addProcessorList(
                            entries,
                            generatedKeys,
                            templateKey,
                            createFusedProcessorList(tier, theme, capabilities));
                }
            }
        }
        addLegacyProcessorLists(entries, generatedKeys, templateLists);
    }

    /** The theme, tier and template a template's processor list is built for. */
    private record TemplateList(
            @NotNull EnumDungeonTheme theme,
            @NotNull EnumDungeonTier tier,
            @NotNull TemplateCapabilities capabilities) {}

    /**
     * Keeps the processor-list ids of earlier releases resolvable. Saved structure pieces and
     * staged jobs name their pool element's processor list by id, and vanilla drops a piece whose
     * list is missing ({@code PoolElementStructurePiece}, {@code PiecesContainer}), so a dungeon
     * generated before an id changed would lose every piece not yet placed. Up to 0f433eff the
     * template lists were named by a hash of their contents, which changed with every rule change;
     * {@code legacy_processor_lists.json} maps each such id of every release that ran live to the
     * template lists that used it ({@code tools/legacy-processor-lists.py} builds it from the
     * releases' jars), and each old id gets the current list for those templates. Templates that
     * shared an old id had the same rules, so the old id gets the rules of all their blocks and
     * markers (before 0f433eff a hallway and the lava trap shared one list); only a theme or, for
     * loot, a tier the users disagree on stops datagen.
     */
    private static void addLegacyProcessorLists(
            final @NotNull Entries entries,
            final @NotNull Set<String> generatedKeys,
            final @NotNull Map<String, TemplateList> templateLists) {
        final JsonObject legacy =
                DungeonSpecLoader.load("legacy_processor_lists.json", Path.of("").toAbsolutePath());
        for (final Map.Entry<String, JsonElement> entry :
                legacy.getAsJsonObject("ids").entrySet()) {
            final List<TemplateList> users = new ArrayList<>();
            for (final JsonElement key : entry.getValue().getAsJsonArray()) {
                final TemplateList user = templateLists.get(key.getAsString());
                if (user == null) {
                    throw new IllegalStateException(
                            "Legacy processor list %s names %s, which is no longer generated"
                                    .formatted(entry.getKey(), key.getAsString()));
                }
                users.add(user);
            }
            if (users.isEmpty()) {
                throw new IllegalStateException(
                        "Legacy processor list %s maps to no template list"
                                .formatted(entry.getKey()));
            }
            final TemplateList first = users.getFirst();
            final Set<String> blocks = new HashSet<>();
            boolean lootNbt = false;
            boolean spawnerMarkers = false;
            boolean smoothStone = false;
            EnumDungeonTier lootTier = null;
            for (final TemplateList user : users) {
                final TemplateCapabilities capabilities = user.capabilities();
                if (user.theme() != first.theme()
                        || (capabilities.hasLootNbt()
                                && lootTier != null
                                && user.tier() != lootTier)) {
                    throw new IllegalStateException(
                            "Legacy processor list %s was shared by templates of different themes or loot tiers"
                                    .formatted(entry.getKey()));
                }
                if (capabilities.hasLootNbt()) {
                    lootTier = user.tier();
                }
                blocks.addAll(capabilities.paletteBlocks());
                lootNbt |= capabilities.hasLootNbt();
                spawnerMarkers |= capabilities.hasSpawnerMarkers();
                smoothStone |= capabilities.themesSmoothStone();
            }
            addProcessorList(
                    entries,
                    generatedKeys,
                    entry.getKey(),
                    createFusedProcessorList(
                            lootTier != null ? lootTier : first.tier(),
                            first.theme(),
                            new TemplateCapabilities(
                                    Set.copyOf(blocks), lootNbt, spawnerMarkers, smoothStone)));
        }
    }

    private static @NotNull StructureProcessorList createFusedProcessorList(
            final @NotNull EnumDungeonTier tier,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull TemplateCapabilities capabilities) {
        return create(
                theme,
                List.of(
                        new FusedDungeonProcessor(
                                List.of(
                                                fusedRules(
                                                        EnumDungeonTheme.bookshelfRules(),
                                                        capabilities),
                                                fusedRules(theme.frameRules(), capabilities),
                                                fusedRules(theme.weatheringRules(), capabilities),
                                                fusedRules(theme.mineralRules(), capabilities),
                                                fusedRules(
                                                        EnumDungeonTheme.airRules(), capabilities))
                                        .stream()
                                        .filter(rules -> !rules.isEmpty())
                                        .toList(),
                                List.of(
                                                fusedRules(theme.processorRules, capabilities),
                                                smoothStoneRules(theme, capabilities))
                                        .stream()
                                        .filter(rules -> !rules.isEmpty())
                                        .toList(),
                                EnumDungeonTheme.ageChance(),
                                EnumDungeonTheme.rotChance(),
                                // Every list names the theme's shapes, also for a template
                                // with no stair, slab or wall: a rotted air cell places the
                                // fallback rock as rubble, where a list without shapes kept
                                // the host world's block (stone, dirt or terracotta lumps in a
                                // sandstone room, netherrack in a bastion, aquifer water in a
                                // room).
                                Optional.of(fusedShapes(theme)),
                                capabilities.hasLootNbt()
                                        ? createLootTableReplacements(theme, tier)
                                        : Map.of(),
                                theme.getSerializedName(),
                                capabilities.hasSpawnerMarkers())));
    }

    /**
     * {@code rules} for a piece of {@code theme}, after the flood of a flooded theme: the flood
     * comes first, so the fused processor never drops a cell the flood fills.
     */
    private static @NotNull StructureProcessorList create(
            final @NotNull EnumDungeonTheme theme, final @NotNull List<StructureProcessor> rules) {
        if (!theme.flooded) {
            return create(rules);
        }
        final List<StructureProcessor> flooded = new ArrayList<>();
        flooded.add(FloodProcessor.INSTANCE);
        flooded.addAll(rules);
        return create(flooded);
    }

    /**
     * The hallway lava trap's smooth-stone slab takes the floor's theme like the rest of its frame,
     * so a themed corridor no longer shows a raw grey patch in the middle. Only the trap template
     * opts in, so the puzzle rooms' stepping stones keep the smooth stone the parkour square is
     * built on. The lava itself is untouched.
     */
    private static @NotNull List<FusedDungeonProcessor.FusedRule> smoothStoneRules(
            final @NotNull EnumDungeonTheme theme,
            final @NotNull TemplateCapabilities capabilities) {
        if (!capabilities.themesSmoothStone()) {
            return List.of();
        }
        return List.of(
                new FusedDungeonProcessor.FusedRule(
                        Identifier.parse("minecraft:smooth_stone"),
                        1.0F,
                        Identifier.parse(theme.shapeReplacements.fallback())));
    }

    private static @NotNull List<FusedDungeonProcessor.FusedRule> fusedRules(
            final @NotNull List<EnumDungeonTheme.ProcessorRuleSpec> rules,
            final @NotNull TemplateCapabilities capabilities) {
        return matchingRules(rules, capabilities).stream()
                .map(
                        rule ->
                                new FusedDungeonProcessor.FusedRule(
                                        Identifier.parse(rule.input()),
                                        rule.probability(),
                                        Identifier.parse(rule.output())))
                .toList();
    }

    private static FusedDungeonProcessor.@NotNull ShapeReplacements fusedShapes(
            final @NotNull EnumDungeonTheme theme) {
        final EnumDungeonTheme.ShapeReplacementSpec replacements = theme.shapeReplacements;
        return new FusedDungeonProcessor.ShapeReplacements(
                Identifier.parse(replacements.fallback()),
                optionalIdentifier(replacements.stairs()),
                optionalIdentifier(replacements.slab()),
                optionalIdentifier(replacements.wall()));
    }

    private static void addProcessorList(
            final @NotNull Entries entries,
            final @NotNull Set<String> generatedKeys,
            final @NotNull String key,
            final @NotNull StructureProcessorList structureProcessorList) {
        if (generatedKeys.add(key)) {
            entries.add(
                    RegistryKeyUtils.create(Registries.PROCESSOR_LIST, key),
                    structureProcessorList);
        }
    }

    /** The processor list of {@code structure}'s pool elements in {@code theme}'s tier. */
    public static @NotNull String templateProcessorKey(
            final @NotNull String structure,
            final @NotNull EnumDungeonTheme theme,
            final int tier) {
        final TemplateCapabilities capabilities = TEMPLATE_CAPABILITIES.get(structure);
        if (capabilities == null) {
            throw new IllegalArgumentException("Unknown base structure: " + structure);
        }

        return templateListKey(theme, tier, structure, capabilities);
    }

    /**
     * A template's processor list is named after what it is built for, never after its contents, so
     * a rule change keeps the id that saved pieces name. Only templates with loot depend on the
     * tier, so the others share one list across the tiers.
     */
    private static @NotNull String templateListKey(
            final @NotNull EnumDungeonTheme theme,
            final int tier,
            final @NotNull String structure,
            final @NotNull TemplateCapabilities capabilities) {
        final String template = structure.substring("dungeon/".length());
        return capabilities.hasLootNbt()
                ? "dungeon/profile/%s/tier_%d/%s"
                        .formatted(theme.getSerializedName(), tier, template)
                : "dungeon/profile/%s/%s".formatted(theme.getSerializedName(), template);
    }

    private static @NotNull List<EnumDungeonTheme.ProcessorRuleSpec> matchingRules(
            final @NotNull List<EnumDungeonTheme.ProcessorRuleSpec> rules,
            final @NotNull TemplateCapabilities capabilities) {
        return rules.stream().filter(rule -> capabilities.hasBlock(rule.input())).toList();
    }

    private static @NotNull TemplateCapabilities readTemplateCapabilities(
            final @NotNull String structure) {
        final String resource = "data/procedural_dungeon/structure/%s.nbt".formatted(structure);
        final InputStream input =
                ProceduralDungeonGenerator.class.getClassLoader().getResourceAsStream(resource);
        if (input == null) {
            throw new IllegalStateException("Missing source structure resource: " + resource);
        }

        try (input) {
            final CompoundTag tag = NbtIo.readCompressed(input, NbtAccounter.unlimitedHeap());
            final Set<String> paletteBlocks = new HashSet<>();
            final List<String> paletteBlockList = new ArrayList<>();
            final ListTag palette = tag.getListOrEmpty("palette");
            for (int index = 0; index < palette.size(); index++) {
                // The hand-authored templates name their palette entries "Name"; the generated ones
                // use 26.3's
                // "id". Reading only one of them left the generated templates (boss, miniboss,
                // puzzle, entrance,
                // smith variants) with no palette at all, so no theme rule, shape replacement, or
                // loot replacement
                // was ever attached to them.
                final CompoundTag entry = palette.getCompoundOrEmpty(index);
                final String block =
                        entry.getString("Name").or(() -> entry.getString("id")).orElse(null);
                if (block != null) {
                    paletteBlocks.add(block);
                }
                paletteBlockList.add(block);
            }

            boolean hasLootNbt = false;
            boolean hasSpawnerMarkers = false;
            final ListTag blocks = tag.getListOrEmpty("blocks");
            for (int i = 0; i < blocks.size(); i++) {
                final CompoundTag block = blocks.getCompoundOrEmpty(i);
                final int stateIndex = block.getIntOr("state", -1);
                if (!block.contains("nbt")
                        || stateIndex < 0
                        || stateIndex >= paletteBlockList.size()) {
                    continue;
                }

                final String blockId = paletteBlockList.get(stateIndex);
                final CompoundTag nbt = block.getCompoundOrEmpty("nbt");
                if (isSpawnerMarker(blockId, nbt)) {
                    hasSpawnerMarkers = true;
                } else if (isRelevantNbtBlock(blockId)) {
                    hasLootNbt = true;
                }
            }

            return new TemplateCapabilities(
                    Set.copyOf(paletteBlocks),
                    hasLootNbt,
                    hasSpawnerMarkers,
                    structure.equals("dungeon/hallway/trap/lava"));
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Failed to read source structure resource: " + resource, e);
        }
    }

    private static boolean isSpawnerMarker(
            final @Nullable String blockId, final @NotNull CompoundTag nbt) {
        return blockId != null
                && blockId.equals("minecraft:spawner")
                && FusedDungeonProcessor.isSpawnerMarkerNbt(nbt);
    }

    private static boolean isRelevantNbtBlock(final @Nullable String blockId) {
        return blockId != null
                && !blockId.equals("minecraft:jigsaw")
                && !blockId.equals("minecraft:structure_block");
    }

    @Override
    public @NotNull String getName() {
        return "Procedural Dungeon Generator";
    }

    private record TemplateCapabilities(
            @NotNull Set<String> paletteBlocks,
            boolean hasLootNbt,
            boolean hasSpawnerMarkers,
            boolean themesSmoothStone) {
        private static @NotNull TemplateCapabilities full() {
            return new TemplateCapabilities(Set.of(), true, false, false);
        }

        private boolean hasBlock(final @NotNull String id) {
            return this.paletteBlocks.isEmpty() || this.paletteBlocks.contains(id);
        }
    }
}

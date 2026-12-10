package com.github.brainage04.procedural_dungeon.datagen.structure;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.datagen.core.ProceduralDungeonGenerator;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.util.RegistryKeyUtils;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonProgressionRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonSwarmRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.EnumDungeonPieceKind;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

public final class DungeonWorldgenProvider implements DataProvider {
    private static final int PLACEMENT_SPACING = EnumDungeonTier.TIER_1.spacing;
    private static final int PLACEMENT_SEPARATION = EnumDungeonTier.TIER_1.separation;
    private static final int ENTRANCE_POOL_WEIGHT = 3;
    private static final int HALLWAY_SMALL_WEIGHT = 6;
    private static final int HALLWAY_MEDIUM_WEIGHT = 3;
    private static final int HALLWAY_END_SMALL_WEIGHT = 3;
    private static final int HALLWAY_LOOT_SMALL_WEIGHT = 3;
    private static final int DOWNWARD_STAIRCASE_WEIGHT = 16;
    private static final int NETHER_START_HEIGHT = 48;
    private static final int NETHER_SOLID_DENSITY_MIN_Y = 24;
    private static final int NETHER_SOLID_DENSITY_MAX_Y = 104;
    private static final int NETHER_MIN_SOLID_DENSITY_WINDOW = 24;
    private static final int NETHER_SOLID_DENSITY_STEP = 4;
    private static final int NETHER_SOLID_DENSITY_HORIZONTAL_RADIUS = 16;
    // EndCityStructure.java:34 uses bare literal 60 (no public vanilla constant).
    private static final int END_MIN_SURFACE_Y = 60;
    private static final int STRUCTURE_SET_TIER_WEIGHT_SCALE = 144;

    private final @NotNull FabricPackOutput output;
    private final PackOutput.@NotNull PathProvider templatePoolResolver;
    private final PackOutput.@NotNull PathProvider structureResolver;
    private final PackOutput.@NotNull PathProvider structureSetResolver;
    private final PackOutput.@NotNull PathProvider biomeTagResolver;

    public DungeonWorldgenProvider(final @NotNull FabricPackOutput output) {
        this.output = output;
        this.templatePoolResolver =
                output.createPathProvider(PackOutput.Target.DATA_PACK, "worldgen/template_pool");
        this.structureResolver =
                output.createPathProvider(PackOutput.Target.DATA_PACK, "worldgen/structure");
        this.structureSetResolver =
                output.createPathProvider(PackOutput.Target.DATA_PACK, "worldgen/structure_set");
        this.biomeTagResolver =
                output.createPathProvider(PackOutput.Target.DATA_PACK, "tags/worldgen/biome");
    }

    @Override
    public @NotNull CompletableFuture<?> run(final @NotNull CachedOutput writer) {
        final List<CompletableFuture<?>> futures = new ArrayList<>();
        final Map<Identifier, List<WeightedStructure>> structureSets = new LinkedHashMap<>();

        for (final EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            futures.add(
                    DataProvider.saveStable(
                            writer,
                            createBiomeTagJson(theme),
                            this.biomeTagResolver.json(biomeTagId(theme))));
            for (final EnumDungeonTier tier : EnumDungeonTier.values()) {
                final String key = RegistryKeyUtils.getKeyString(theme, tier);
                final Identifier id = ProceduralDungeon.of(key);

                this.addTemplatePools(writer, futures, key, id, theme);
                futures.add(
                        DataProvider.saveStable(
                                writer,
                                createStructureJson(key, tier, theme),
                                this.structureResolver.json(id)));
                if (!theme.hidden) {
                    structureSets
                            .computeIfAbsent(
                                    createStructureSetId(theme), ignored -> new ArrayList<>())
                            .add(new WeightedStructure(id, getTierWeight(tier)));
                }
            }
        }

        for (final Map.Entry<Identifier, List<WeightedStructure>> entry :
                structureSets.entrySet()) {
            futures.add(
                    DataProvider.saveStable(
                            writer,
                            createStructureSetJson(entry.getKey(), entry.getValue()),
                            this.structureSetResolver.json(entry.getKey())));
        }

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    private void addTemplatePools(
            final @NotNull CachedOutput writer,
            final @NotNull List<CompletableFuture<?>> futures,
            final @NotNull String key,
            final @NotNull Identifier variantId,
            final @NotNull EnumDungeonTheme theme) {
        final int tier = getTier(variantId);
        if (!theme.dimension.equals(Level.NETHER)) {
            this.addTemplatePool(
                    writer,
                    futures,
                    "%s/entrance".formatted(key),
                    List.of(
                            poolElement(
                                    "dungeon/entrance/tier_%d/ruined_archway".formatted(tier),
                                    variantId,
                                    ENTRANCE_POOL_WEIGHT,
                                    Integer.MAX_VALUE),
                            poolElement(
                                    "dungeon/entrance/tier_%d/sunken_courtyard".formatted(tier),
                                    variantId,
                                    ENTRANCE_POOL_WEIGHT,
                                    Integer.MAX_VALUE),
                            poolElement(
                                    "dungeon/entrance/tier_%d/ritual_descent".formatted(tier),
                                    variantId,
                                    ENTRANCE_POOL_WEIGHT,
                                    Integer.MAX_VALUE)));
            this.addTemplatePool(
                    writer,
                    futures,
                    "%s/shaft_start".formatted(key),
                    List.of(
                            templatePoolElement(
                                    "dungeon/start",
                                    "dungeon/start_shaft",
                                    theme,
                                    tier,
                                    variantId,
                                    1,
                                    startBranchLimit(variantId))));
        }

        this.addTemplatePool(
                writer,
                futures,
                "%s/start".formatted(key),
                List.of(
                        templatePoolElement(
                                "dungeon/start",
                                theme,
                                tier,
                                variantId,
                                1,
                                startBranchLimit(variantId))));

        this.addTemplatePool(
                writer,
                futures,
                "%s/hallway".formatted(key),
                List.of(
                        templatePoolElement(
                                "dungeon/hallway/small",
                                theme,
                                tier,
                                variantId,
                                HALLWAY_SMALL_WEIGHT,
                                primaryBranchLimit(variantId)),
                        templatePoolElement(
                                "dungeon/hallway/medium",
                                theme,
                                tier,
                                variantId,
                                HALLWAY_MEDIUM_WEIGHT,
                                primaryBranchLimit(variantId)),
                        templatePoolElement(
                                "dungeon/hallway/large",
                                theme,
                                tier,
                                variantId,
                                1,
                                primaryBranchLimit(variantId))));

        this.addTemplatePool(
                writer,
                futures,
                "%s/hallway/end".formatted(key),
                List.of(
                        templatePoolElement(
                                "dungeon/hallway/end/small",
                                theme,
                                tier,
                                variantId,
                                HALLWAY_END_SMALL_WEIGHT,
                                secondaryBranchLimit(variantId)),
                        templatePoolElement(
                                "dungeon/hallway/end/medium",
                                theme,
                                tier,
                                variantId,
                                2,
                                secondaryBranchLimit(variantId)),
                        templatePoolElement(
                                "dungeon/hallway/end/large",
                                theme,
                                tier,
                                variantId,
                                1,
                                secondaryBranchLimit(variantId))));

        this.addTemplatePool(
                writer,
                futures,
                "%s/hallway/loot".formatted(key),
                List.of(
                        templatePoolElement(
                                "dungeon/hallway/loot/small",
                                theme,
                                tier,
                                variantId,
                                HALLWAY_LOOT_SMALL_WEIGHT,
                                secondaryBranchLimit(variantId)),
                        templatePoolElement(
                                "dungeon/hallway/loot/medium",
                                theme,
                                tier,
                                variantId,
                                2,
                                secondaryBranchLimit(variantId)),
                        templatePoolElement(
                                "dungeon/hallway/loot/large",
                                theme,
                                tier,
                                variantId,
                                1,
                                secondaryBranchLimit(variantId))));

        final List<JsonObject> roomElements = new ArrayList<>();
        addRoomElement(
                roomElements,
                "armorsmith",
                "dungeon/hallway/room/armorsmith",
                "dungeon/hallway/room/armorsmith/tier_%d".formatted(tier),
                theme,
                tier,
                variantId,
                2);
        addRoomElement(
                roomElements,
                "enchanter",
                "dungeon/hallway/room/enchanter",
                theme,
                tier,
                variantId,
                2);
        addRoomElement(
                roomElements,
                "spawner_corridor",
                "dungeon/hallway/room/spawner_corridor",
                theme,
                tier,
                variantId,
                2);
        addRoomElement(
                roomElements,
                "staircase_diagonal_down",
                "dungeon/hallway/room/staircase_diagonal_down",
                theme,
                tier,
                variantId,
                DOWNWARD_STAIRCASE_WEIGHT);
        addRoomElement(
                roomElements,
                "staircase_diagonal_up",
                "dungeon/hallway/room/staircase_diagonal_down",
                "dungeon/hallway/room/staircase_diagonal_up",
                theme,
                tier,
                variantId,
                1);
        addRoomElement(
                roomElements,
                "staircase_spiral_down",
                "dungeon/hallway/room/staircase_spiral_down",
                theme,
                tier,
                variantId,
                DOWNWARD_STAIRCASE_WEIGHT);
        addRoomElement(
                roomElements,
                "staircase_spiral_up",
                "dungeon/hallway/room/staircase_spiral_down",
                "dungeon/hallway/room/staircase_spiral_up",
                theme,
                tier,
                variantId,
                1);
        addRoomElement(
                roomElements,
                "miniboss",
                DungeonProgressionRooms.MINIBOSS_ROOM,
                theme,
                variantId,
                1);
        if (tier >= DungeonSwarmRooms.PHANTOM_ROOST_MIN_TIER) {
            addRoomElement(
                    roomElements,
                    DungeonSwarmRooms.PHANTOM_ROOST,
                    DungeonSwarmRooms.phantomRoost(tier),
                    theme,
                    variantId,
                    0);
        }
        for (final DungeonPuzzleRooms.EnumPuzzle puzzle : DungeonPuzzleRooms.EnumPuzzle.values()) {
            // The stealth room can summon the Warden, so only themes that opt in through their room
            // weights get it.
            final int weight = puzzle == DungeonPuzzleRooms.EnumPuzzle.STEALTH ? 0 : 1;
            addRoomElement(
                    roomElements,
                    puzzle.roomName(),
                    puzzle.template(tier),
                    theme,
                    variantId,
                    weight);
        }
        addRoomElement(
                roomElements,
                "toolsmith",
                "dungeon/hallway/room/toolsmith",
                "dungeon/hallway/room/toolsmith/tier_%d".formatted(tier),
                theme,
                tier,
                variantId,
                2);
        addRoomElement(
                roomElements,
                "weaponsmith",
                "dungeon/hallway/room/weaponsmith",
                "dungeon/hallway/room/weaponsmith/tier_%d".formatted(tier),
                theme,
                tier,
                variantId,
                2);
        this.addTemplatePool(writer, futures, "%s/hallway/room".formatted(key), roomElements);

        final List<JsonObject> trapElements = new ArrayList<>();
        addTrapElement(trapElements, "dripstone", theme, tier, variantId);
        addTrapElement(trapElements, "negative_potions", theme, tier, variantId);
        addTrapElement(trapElements, "spawners", theme, tier, variantId);
        this.addTemplatePool(writer, futures, "%s/hallway/trap".formatted(key), trapElements);

        this.addTemplatePool(
                writer,
                futures,
                "%s/%s".formatted(key, DungeonProgressionRooms.BOSS_ROOM_POOL),
                List.of(
                        poolElement(
                                DungeonProgressionRooms.BOSS_ROOM.getPath(),
                                variantId,
                                1,
                                Integer.MAX_VALUE)));
        this.addTemplatePool(
                writer,
                futures,
                "%s/%s".formatted(key, DungeonProgressionRooms.BOSS_KEY_VAULT_POOL),
                List.of(
                        poolElement(
                                DungeonProgressionRooms.BOSS_KEY_VAULT.getPath(),
                                variantId,
                                1,
                                Integer.MAX_VALUE)));
    }

    /**
     * A generated room template, processed with the full variant processor list like the generated
     * entrances.
     */
    private static void addRoomElement(
            final @NotNull List<JsonObject> elements,
            final @NotNull String room,
            final @NotNull Identifier template,
            final @NotNull EnumDungeonTheme theme,
            final @NotNull Identifier variantId,
            final int defaultWeight) {
        final int weight = theme.profile.roomWeight(room, defaultWeight);
        if (weight > 0) {
            elements.add(
                    poolElement(
                            template.getPath(),
                            variantId,
                            weight,
                            secondaryBranchLimit(variantId)));
        }
    }

    private static void addRoomElement(
            final @NotNull List<JsonObject> elements,
            final @NotNull String room,
            final @NotNull String structure,
            final @NotNull EnumDungeonTheme theme,
            final int tier,
            final @NotNull Identifier variantId,
            final int defaultWeight) {
        addRoomElement(elements, room, structure, structure, theme, tier, variantId, defaultWeight);
    }

    private static void addRoomElement(
            final @NotNull List<JsonObject> elements,
            final @NotNull String room,
            final @NotNull String processorStructure,
            final @NotNull String locationStructure,
            final @NotNull EnumDungeonTheme theme,
            final int tier,
            final @NotNull Identifier variantId,
            final int defaultWeight) {
        final int weight = theme.profile.roomWeight(room, defaultWeight);
        if (weight > 0) {
            elements.add(
                    templatePoolElement(
                            processorStructure,
                            locationStructure,
                            theme,
                            tier,
                            variantId,
                            weight,
                            secondaryBranchLimit(variantId)));
        }
    }

    private static void addTrapElement(
            final @NotNull List<JsonObject> elements,
            final @NotNull String trap,
            final @NotNull EnumDungeonTheme theme,
            final int tier,
            final @NotNull Identifier variantId) {
        final int weight = theme.profile.trapWeight(trap);
        if (weight > 0) {
            elements.add(
                    templatePoolElement(
                            "dungeon/hallway/trap/%s".formatted(trap),
                            theme,
                            tier,
                            variantId,
                            weight,
                            secondaryBranchLimit(variantId)));
        }
    }

    private void addTemplatePool(
            final @NotNull CachedOutput writer,
            final @NotNull List<CompletableFuture<?>> futures,
            final @NotNull String path,
            final @NotNull List<JsonObject> elements) {
        final JsonObject pool = new JsonObject();
        pool.addProperty("fallback", "minecraft:empty");

        final JsonArray array = new JsonArray();
        for (final JsonObject element : elements) {
            array.add(element);
        }
        pool.add("elements", array);

        futures.add(
                DataProvider.saveStable(
                        writer, pool, this.templatePoolResolver.json(ProceduralDungeon.of(path))));
    }

    private static @NotNull JsonObject poolElement(
            final @NotNull String structure,
            final @NotNull Identifier variantId,
            final int weight,
            final int branchLimit) {
        return poolElement(structure, variantId, variantId, weight, branchLimit);
    }

    private static @NotNull JsonObject templatePoolElement(
            final @NotNull String structure,
            final @NotNull EnumDungeonTheme theme,
            final int tier,
            final @NotNull Identifier variantId,
            final int weight,
            final int branchLimit) {
        return templatePoolElement(
                structure, structure, theme, tier, variantId, weight, branchLimit);
    }

    private static @NotNull JsonObject templatePoolElement(
            final @NotNull String processorStructure,
            final @NotNull String locationStructure,
            final @NotNull EnumDungeonTheme theme,
            final int tier,
            final @NotNull Identifier variantId,
            final int weight,
            final int branchLimit) {
        return poolElement(
                locationStructure,
                ProceduralDungeon.of(
                        ProceduralDungeonGenerator.templateProcessorKey(
                                processorStructure, theme, tier)),
                variantId,
                weight,
                branchLimit);
    }

    private static @NotNull JsonObject poolElement(
            final @NotNull String structure,
            final @NotNull Identifier processorId,
            final @NotNull Identifier variantId,
            final int weight,
            final int branchLimit) {
        final JsonObject element = new JsonObject();
        element.addProperty(
                "element_type", ProceduralDungeon.of("variant_single_pool_element").toString());
        element.addProperty("location", ProceduralDungeon.of(structure).toString());
        element.addProperty("processors", processorId.toString());
        element.addProperty("projection", "rigid");
        element.addProperty("override_liquid_settings", "ignore_waterlogging");
        element.addProperty("variant", variantId.toString());
        element.addProperty("spawner_tier", getTier(variantId));
        element.addProperty("branch_limit", branchLimit);

        final JsonObject weightedElement = new JsonObject();
        weightedElement.add("element", element);
        weightedElement.addProperty("weight", weight);
        return weightedElement;
    }

    private static int getTier(final @NotNull Identifier variantId) {
        final String path = variantId.getPath();
        final int index = path.lastIndexOf("tier_");
        if (index < 0) {
            throw new IllegalArgumentException(
                    "Variant id does not end in a tier path: " + variantId);
        }

        return Integer.parseInt(path.substring(index + "tier_".length()));
    }

    private static int startBranchLimit(final @NotNull Identifier variantId) {
        return EnumDungeonPieceKind.EnumBranchRole.START.limit(getTier(variantId));
    }

    private static int primaryBranchLimit(final @NotNull Identifier variantId) {
        return EnumDungeonPieceKind.EnumBranchRole.PRIMARY.limit(getTier(variantId));
    }

    private static int secondaryBranchLimit(final @NotNull Identifier variantId) {
        return EnumDungeonPieceKind.EnumBranchRole.SECONDARY.limit(getTier(variantId));
    }

    private static @NotNull JsonObject createStructureJson(
            final @NotNull String key,
            final @NotNull EnumDungeonTier tier,
            final @NotNull EnumDungeonTheme theme) {
        final JsonObject structure = new JsonObject();
        structure.addProperty("type", ProceduralDungeon.of("staged_dungeon").toString());
        structure.addProperty("biomes", getBiomeTag(theme));
        structure.addProperty("step", "underground_structures");
        structure.addProperty("terrain_adaptation", "bury");
        final boolean nether = theme.dimension.equals(Level.NETHER);
        final boolean entrance = !nether;
        structure.addProperty(
                "start_pool",
                ProceduralDungeon.of("%s/%s".formatted(key, entrance ? "entrance" : "start"))
                        .toString());
        structure.addProperty("start_jigsaw_name", "minecraft:start");
        structure.addProperty("size", tier.worldgenSize + (entrance ? 1 : 0));
        if (nether) {
            structure.add("start_height", absoluteHeight(NETHER_START_HEIGHT));
            structure.addProperty("placement_height_mode", "solid_density");
            structure.addProperty("solid_density_min_y", NETHER_SOLID_DENSITY_MIN_Y);
            structure.addProperty("solid_density_max_y", NETHER_SOLID_DENSITY_MAX_Y);
            structure.addProperty(
                    "solid_density_window",
                    Math.max(NETHER_MIN_SOLID_DENSITY_WINDOW, Math.abs(tier.surfaceOffset) / 2));
            structure.addProperty("solid_density_step", NETHER_SOLID_DENSITY_STEP);
            structure.addProperty(
                    "solid_density_horizontal_radius", NETHER_SOLID_DENSITY_HORIZONTAL_RADIUS);
        } else {
            structure.add("start_height", absoluteHeight(0));
            structure.addProperty("project_start_to_heightmap", theme.startHeightmap);
            if (theme.dimension.equals(Level.END)) {
                // Same floor End cities use, so the entrance sits on island ground rather than over
                // the void.
                structure.addProperty("min_surface_y", END_MIN_SURFACE_Y);
            }
        }
        structure.addProperty("max_distance_from_center", tier.maxDistanceFromCenter);
        structure.addProperty("liquid_settings", "ignore_waterlogging");
        structure.add("spawn_overrides", new JsonObject());
        return structure;
    }

    private static @NotNull String getBiomeTag(final @NotNull EnumDungeonTheme theme) {
        return "#" + biomeTagId(theme);
    }

    /**
     * The biomes a theme's natural dungeons start in, as a tag of their own (like vanilla's {@code
     * has_structure} tags), so a data pack can move a theme without rewriting its structures.
     */
    private static @NotNull Identifier biomeTagId(final @NotNull EnumDungeonTheme theme) {
        return ProceduralDungeon.of(
                "has_structure/dungeon/%s".formatted(theme.getSerializedName()));
    }

    private static @NotNull JsonObject createBiomeTagJson(final @NotNull EnumDungeonTheme theme) {
        final JsonArray values = new JsonArray();
        theme.biomes.forEach(values::add);
        final JsonObject tag = new JsonObject();
        tag.add("values", values);
        return tag;
    }

    private static @NotNull JsonObject createStructureSetJson(
            final @NotNull Identifier id,
            final @NotNull List<WeightedStructure> weightedStructures) {
        final JsonArray structures = new JsonArray();
        for (final WeightedStructure structure : weightedStructures) {
            final JsonObject weightedStructure = new JsonObject();
            weightedStructure.addProperty("structure", structure.id().toString());
            weightedStructure.addProperty("weight", structure.weight());
            structures.add(weightedStructure);
        }

        final JsonObject placement = new JsonObject();
        placement.addProperty("type", "minecraft:random_spread");
        placement.addProperty("spacing", PLACEMENT_SPACING);
        placement.addProperty("separation", PLACEMENT_SEPARATION);
        placement.addProperty("salt", deterministicSalt(id.toString()));

        final JsonObject structureSet = new JsonObject();
        structureSet.add("structures", structures);
        structureSet.add("placement", placement);
        return structureSet;
    }

    private static @NotNull Identifier createStructureSetId(final @NotNull EnumDungeonTheme theme) {
        return ProceduralDungeon.of("dungeon/%s".formatted(theme.dimension.identifier().getPath()));
    }

    private static int getTierWeight(final @NotNull EnumDungeonTier tier) {
        final double relativeFrequency =
                Math.pow((double) EnumDungeonTier.TIER_1.spacing / tier.spacing, 2);
        return Math.max(1, (int) Math.round(relativeFrequency * STRUCTURE_SET_TIER_WEIGHT_SCALE));
    }

    private static @NotNull JsonObject absoluteHeight(final int y) {
        final JsonObject height = new JsonObject();
        height.addProperty("absolute", y);
        return height;
    }

    private static int deterministicSalt(final @NotNull String key) {
        return Math.floorMod(key.hashCode(), Integer.MAX_VALUE);
    }

    private record WeightedStructure(@NotNull Identifier id, int weight) {}

    @Override
    public @NotNull String getName() {
        return "Procedural Dungeon Worldgen";
    }
}

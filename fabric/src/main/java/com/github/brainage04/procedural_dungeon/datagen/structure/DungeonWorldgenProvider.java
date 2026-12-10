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

public class DungeonWorldgenProvider implements DataProvider {
    private static final int PLACEMENT_SPACING = EnumDungeonTier.TIER_1.spacing;
    private static final int PLACEMENT_SEPARATION = EnumDungeonTier.TIER_1.separation;

    private final FabricPackOutput output;
    private final PackOutput.PathProvider templatePoolResolver;
    private final PackOutput.PathProvider structureResolver;
    private final PackOutput.PathProvider structureSetResolver;
    private final PackOutput.PathProvider biomeTagResolver;

    public DungeonWorldgenProvider(final FabricPackOutput output) {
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
    public CompletableFuture<?> run(final CachedOutput writer) {
        final List<CompletableFuture<?>> futures = new ArrayList<>();
        final Map<Identifier, List<WeightedStructure>> structureSets = new LinkedHashMap<>();

        for (EnumDungeonTheme theme : EnumDungeonTheme.values()) {
            futures.add(
                    DataProvider.saveStable(
                            writer,
                            createBiomeTagJson(theme),
                            this.biomeTagResolver.json(biomeTagId(theme))));
            for (EnumDungeonTier tier : EnumDungeonTier.values()) {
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

        for (Map.Entry<Identifier, List<WeightedStructure>> entry : structureSets.entrySet()) {
            futures.add(
                    DataProvider.saveStable(
                            writer,
                            createStructureSetJson(entry.getKey(), entry.getValue()),
                            this.structureSetResolver.json(entry.getKey())));
        }

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    private void addTemplatePools(
            final CachedOutput writer,
            final List<CompletableFuture<?>> futures,
            final String key,
            final Identifier variantId,
            final EnumDungeonTheme theme) {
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
                                    3,
                                    Integer.MAX_VALUE),
                            poolElement(
                                    "dungeon/entrance/tier_%d/sunken_courtyard".formatted(tier),
                                    variantId,
                                    3,
                                    Integer.MAX_VALUE),
                            poolElement(
                                    "dungeon/entrance/tier_%d/ritual_descent".formatted(tier),
                                    variantId,
                                    3,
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
                                6,
                                primaryBranchLimit(variantId)),
                        templatePoolElement(
                                "dungeon/hallway/medium",
                                theme,
                                tier,
                                variantId,
                                3,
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
                                3,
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
                                3,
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
                16);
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
                16);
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
        for (DungeonPuzzleRooms.EnumPuzzle puzzle : DungeonPuzzleRooms.EnumPuzzle.values()) {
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
            final List<JsonObject> elements,
            final String room,
            final Identifier template,
            final EnumDungeonTheme theme,
            final Identifier variantId,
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
            final List<JsonObject> elements,
            final String room,
            final String structure,
            final EnumDungeonTheme theme,
            final int tier,
            final Identifier variantId,
            final int defaultWeight) {
        addRoomElement(elements, room, structure, structure, theme, tier, variantId, defaultWeight);
    }

    private static void addRoomElement(
            final List<JsonObject> elements,
            final String room,
            final String processorStructure,
            final String locationStructure,
            final EnumDungeonTheme theme,
            final int tier,
            final Identifier variantId,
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
            final List<JsonObject> elements,
            final String trap,
            final EnumDungeonTheme theme,
            final int tier,
            final Identifier variantId) {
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
            final CachedOutput writer,
            final List<CompletableFuture<?>> futures,
            final String path,
            final List<JsonObject> elements) {
        final JsonObject pool = new JsonObject();
        pool.addProperty("fallback", "minecraft:empty");

        final JsonArray array = new JsonArray();
        for (JsonObject element : elements) {
            array.add(element);
        }
        pool.add("elements", array);

        futures.add(
                DataProvider.saveStable(
                        writer, pool, this.templatePoolResolver.json(ProceduralDungeon.of(path))));
    }

    private static JsonObject poolElement(
            final String structure,
            final Identifier variantId,
            final int weight,
            final int branchLimit) {
        return poolElement(structure, variantId, variantId, weight, branchLimit);
    }

    private static JsonObject templatePoolElement(
            final String structure,
            final EnumDungeonTheme theme,
            final int tier,
            final Identifier variantId,
            final int weight,
            final int branchLimit) {
        return templatePoolElement(
                structure, structure, theme, tier, variantId, weight, branchLimit);
    }

    private static JsonObject templatePoolElement(
            final String processorStructure,
            final String locationStructure,
            final EnumDungeonTheme theme,
            final int tier,
            final Identifier variantId,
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

    private static JsonObject poolElement(
            final String structure,
            final Identifier processorId,
            final Identifier variantId,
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

    private static int getTier(final Identifier variantId) {
        final String path = variantId.getPath();
        final int index = path.lastIndexOf("tier_");
        if (index < 0) {
            throw new IllegalArgumentException(
                    "Variant id does not end in a tier path: " + variantId);
        }

        return Integer.parseInt(path.substring(index + "tier_".length()));
    }

    private static int startBranchLimit(final Identifier variantId) {
        return EnumDungeonPieceKind.EnumBranchRole.START.limit(getTier(variantId));
    }

    private static int primaryBranchLimit(final Identifier variantId) {
        return EnumDungeonPieceKind.EnumBranchRole.PRIMARY.limit(getTier(variantId));
    }

    private static int secondaryBranchLimit(final Identifier variantId) {
        return EnumDungeonPieceKind.EnumBranchRole.SECONDARY.limit(getTier(variantId));
    }

    private static JsonObject createStructureJson(
            final String key, final EnumDungeonTier tier, final EnumDungeonTheme theme) {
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
            structure.add("start_height", absoluteHeight(48));
            structure.addProperty("placement_height_mode", "solid_density");
            structure.addProperty("solid_density_min_y", 24);
            structure.addProperty("solid_density_max_y", 104);
            structure.addProperty(
                    "solid_density_window", Math.max(24, Math.abs(tier.surfaceOffset) / 2));
            structure.addProperty("solid_density_step", 4);
            structure.addProperty("solid_density_horizontal_radius", 16);
        } else {
            structure.add("start_height", absoluteHeight(0));
            structure.addProperty("project_start_to_heightmap", theme.startHeightmap);
            if (theme.dimension.equals(Level.END)) {
                // Same floor End cities use, so the entrance sits on island ground rather than over
                // the void.
                structure.addProperty("min_surface_y", 60);
            }
        }
        structure.addProperty("max_distance_from_center", tier.maxDistanceFromCenter);
        structure.addProperty("liquid_settings", "ignore_waterlogging");
        structure.add("spawn_overrides", new JsonObject());
        return structure;
    }

    private static String getBiomeTag(final EnumDungeonTheme theme) {
        return "#" + biomeTagId(theme);
    }

    /**
     * The biomes a theme's natural dungeons start in, as a tag of their own (like vanilla's {@code
     * has_structure} tags), so a data pack can move a theme without rewriting its structures.
     */
    private static Identifier biomeTagId(final EnumDungeonTheme theme) {
        return ProceduralDungeon.of(
                "has_structure/dungeon/%s".formatted(theme.getSerializedName()));
    }

    private static JsonObject createBiomeTagJson(final EnumDungeonTheme theme) {
        final JsonArray values = new JsonArray();
        theme.biomes.forEach(values::add);
        final JsonObject tag = new JsonObject();
        tag.add("values", values);
        return tag;
    }

    private static JsonObject createStructureSetJson(
            final Identifier id, final List<WeightedStructure> weightedStructures) {
        final JsonArray structures = new JsonArray();
        for (WeightedStructure structure : weightedStructures) {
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

    private static Identifier createStructureSetId(final EnumDungeonTheme theme) {
        return ProceduralDungeon.of("dungeon/%s".formatted(theme.dimension.identifier().getPath()));
    }

    private static int getTierWeight(final EnumDungeonTier tier) {
        final double relativeFrequency =
                Math.pow((double) EnumDungeonTier.TIER_1.spacing / tier.spacing, 2);
        return Math.max(1, (int) Math.round(relativeFrequency * 144));
    }

    private static JsonObject absoluteHeight(final int y) {
        final JsonObject height = new JsonObject();
        height.addProperty("absolute", y);
        return height;
    }

    private static int deterministicSalt(final String key) {
        return Math.floorMod(key.hashCode(), Integer.MAX_VALUE);
    }

    private record WeightedStructure(Identifier id, int weight) {}

    @Override
    public String getName() {
        return "Procedural Dungeon Worldgen";
    }
}

package com.github.brainage04.procedural_dungeon.dungeon;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.util.StringUtils;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;

public enum DungeonTheme implements StringRepresentable {
    COBBLESTONE,
    DEEPSLATE,
    SCULK,
    DESERT_TOMB,
    LUSH,
    DRIPSTONE,
    FROZEN,
    OCEAN_RUIN,
    AMETHYST_GEODE,
    COPPER,
    STRONGHOLD,
    NETHER_WASTES,
    CRIMSON_FOREST,
    WARPED_FOREST,
    BASALT_DELTAS,
    SOUL_SAND_VALLEY,
    NETHER_FORTRESS,
    BASTION,
    END_STONE,
    END_CITY,
    DROWNED_DEPTHS;

    public String id;
    public ResourceKey<Level> dimension;

    /**
     * The biomes (ids, or {@code #tags}) a natural dungeon of this theme may start in. Datagen
     * writes them as the theme's biome tag, which its structures name, so a desert tomb only spawns
     * in dry biomes and a soul sand valley dungeon only in a soul sand valley.
     */
    public List<String> biomes;

    /**
     * The heightmap a natural dungeon's entrance stands on: the world surface, or for a sunken
     * theme the ocean floor, so an ocean ruin lies on the sea bed instead of on a mound of dirt
     * that the burying raises out of the water.
     */
    public String startHeightmap;

    /**
     * An unfinished theme: {@link
     * com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi#themes()} leaves it out, so
     * no caller's rotation offers it, and datagen gives it no structure set, so it never generates
     * naturally. {@code /generatedungeon} and a request that names it still build it.
     */
    public boolean hidden;

    /**
     * Whether the theme's pieces are flooded: every air cell becomes water, with a pocket of air
     * under each room's ceiling ({@link
     * com.github.brainage04.procedural_dungeon.worldgen.processor.FloodProcessor}).
     */
    public boolean flooded;

    public List<ProcessorRuleSpec> processorRules;
    private List<ProcessorRuleSpec> weatheringRules;
    public ShapeReplacementSpec shapeReplacements;
    public GenerationProfile profile;

    private static final Set<String> VALID_TRAPS =
            Set.of("dripstone", "negative_potions", "spawners");
    private static final Set<String> VALID_ROOMS =
            Set.of(
                    "armorsmith",
                    "enchanter",
                    "miniboss",
                    "phantom_roost",
                    "puzzle_bookshelves",
                    "puzzle_chord",
                    "puzzle_crafter",
                    "puzzle_frames",
                    "puzzle_parkour",
                    "puzzle_sluice",
                    "puzzle_stealth",
                    "puzzle_targets",
                    "spawner_corridor",
                    "staircase_diagonal_down",
                    "staircase_diagonal_up",
                    "staircase_spiral_down",
                    "staircase_spiral_up",
                    "toolsmith",
                    "weaponsmith");
    private static List<ProcessorRuleSpec> bookshelfRules;

    /**
     * Mineral decoration rules per dimension: Nether and End themes must not turn their ores into
     * deepslate.
     */
    private static Map<String, List<ProcessorRuleSpec>> mineralRulesByDimension;

    private static List<ProcessorRuleSpec> airRules;

    private static float ageChance;
    private static float rotChance;

    static {
        JsonObject spec = DungeonSpecLoader.load("themes.json");
        JsonObject generic = spec.getAsJsonObject("generic");
        bookshelfRules = rules(generic.getAsJsonArray("bookshelf"));
        mineralRulesByDimension = rulesByDimension(generic.getAsJsonObject("minerals"));
        airRules = rules(generic.getAsJsonArray("air"));
        ageChance = generic.getAsJsonObject("decay").get("age").getAsFloat();
        rotChance = generic.getAsJsonObject("decay").get("rot").getAsFloat();

        JsonArray themes = spec.getAsJsonArray("themes");
        if (themes.size() != values().length) {
            throw new IllegalStateException("Theme spec count does not match DungeonTheme count");
        }

        for (JsonElement element : themes) {
            JsonObject themeSpec = element.getAsJsonObject();
            DungeonTheme theme = getById(themeSpec.get("name").getAsString());
            theme.id = themeSpec.get("name").getAsString();
            theme.dimension =
                    ResourceKey.create(
                            Registries.DIMENSION,
                            Identifier.parse(themeSpec.get("dimension").getAsString()));
            theme.processorRules = rules(themeSpec.getAsJsonArray("rules"));
            theme.weatheringRules =
                    themeSpec.has("weathering")
                            ? rules(themeSpec.getAsJsonArray("weathering"))
                            : List.of();
            theme.biomes = biomes(theme, themeSpec.getAsJsonArray("biomes"));
            theme.startHeightmap =
                    themeSpec.has("start_heightmap")
                            ? themeSpec.get("start_heightmap").getAsString()
                            : "WORLD_SURFACE_WG";
            theme.hidden = themeSpec.has("hidden") && themeSpec.get("hidden").getAsBoolean();
            theme.flooded = themeSpec.has("flooded") && themeSpec.get("flooded").getAsBoolean();
            theme.shapeReplacements = shapes(themeSpec.getAsJsonObject("shapes"));
            theme.profile = profile(theme, themeSpec.getAsJsonObject("profile"));
        }
    }

    private static DungeonTheme getById(String id) {
        for (DungeonTheme theme : values()) {
            if (theme.name().equalsIgnoreCase(id)) {
                return theme;
            }
        }

        throw new IllegalArgumentException("Unsupported dungeon theme: " + id);
    }

    public static List<ProcessorRuleSpec> bookshelfRules() {
        return bookshelfRules;
    }

    /**
     * The mineral decoration rules of this theme's dimension, so every ore stays the block of its
     * own rock.
     */
    public List<ProcessorRuleSpec> mineralRules() {
        List<ProcessorRuleSpec> rules =
                mineralRulesByDimension.get(dimension.identifier().getPath());
        return rules != null ? rules : mineralRulesByDimension.getOrDefault("overworld", List.of());
    }

    /**
     * The stone-brick frames of progression and puzzle rooms, carved from this theme's own rock.
     * Applied before the age pass, so no grey stone brick or its cracked, mossy, or stair forms
     * survive in a theme of another colour.
     */
    public List<ProcessorRuleSpec> frameRules() {
        String rock = shapeReplacements.fallback();
        return List.of(
                new ProcessorRuleSpec("minecraft:stone_bricks", 1.0F, rock),
                new ProcessorRuleSpec("minecraft:chiseled_stone_bricks", 1.0F, rock),
                new ProcessorRuleSpec("minecraft:deepslate_bricks", 1.0F, rock));
    }

    /**
     * The weathered surface blocks of the entrance ruins (mossy cobblestone, cracked bricks, the
     * dirt, mud and gravel of their courtyards) in this theme's own materials, so a desert tomb's
     * entrance is sand and sandstone rather than mud and moss. Empty for a theme whose biomes those
     * blocks already suit.
     */
    public List<ProcessorRuleSpec> weatheringRules() {
        return weatheringRules;
    }

    public static List<ProcessorRuleSpec> airRules() {
        return airRules;
    }

    private static Map<String, List<ProcessorRuleSpec>> rulesByDimension(JsonObject spec) {
        Map<String, List<ProcessorRuleSpec>> byDimension = new LinkedHashMap<>();
        for (String dimension : spec.keySet()) {
            byDimension.put(dimension, rules(spec.getAsJsonArray(dimension)));
        }
        return Map.copyOf(byDimension);
    }

    public static float ageChance() {
        return ageChance;
    }

    public static float rotChance() {
        return rotChance;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    public Identifier getId() {
        return Identifier.fromNamespaceAndPath(ProceduralDungeon.MOD_ID, this.getSerializedName());
    }

    public Component getName() {
        return Component.literal(StringUtils.snakeCaseToHumanReadable(this.getSerializedName()));
    }

    /**
     * The theme segment of a dungeon variant id, whose path is {@code
     * dungeon/<dimension>/<theme>/tier_<n>}: the segment before the tier. A puzzle room placed from
     * that variant belongs to that theme, and its wrong-answer wave uses that theme's spawner mobs.
     */
    public static String variantTheme(Identifier variant) {
        String[] parts = variant.getPath().split("/");
        if (parts.length < 4) {
            throw new IllegalArgumentException(
                    "Dungeon variant id does not include a theme path: " + variant);
        }
        return parts[parts.length - 2];
    }

    /**
     * The theme {@code name} names, as {@code /generatedungeon} accepts it: its id ({@code
     * procedural_dungeon:sculk}), its serialized name ({@code sculk}) or its constant name, in any
     * case.
     */
    public static Optional<DungeonTheme> find(String name) {
        Identifier id = Identifier.tryParse(name);
        String path = id == null ? name : id.getPath();
        for (DungeonTheme theme : values()) {
            if (theme.getId().equals(id)
                    || theme.getSerializedName().equals(path)
                    || theme.name().equalsIgnoreCase(path)) {
                return Optional.of(theme);
            }
        }
        return Optional.empty();
    }

    private static List<String> biomes(DungeonTheme theme, JsonArray specs) {
        if (specs == null || specs.isEmpty()) {
            throw new IllegalStateException("Missing biomes for dungeon theme: " + theme.name());
        }
        return specs.asList().stream().map(JsonElement::getAsString).toList();
    }

    private static List<ProcessorRuleSpec> rules(JsonArray specs) {
        return specs.asList().stream()
                .map(JsonElement::getAsJsonObject)
                .map(
                        spec ->
                                new ProcessorRuleSpec(
                                        spec.get("input").getAsString(),
                                        spec.get("probability").getAsFloat(),
                                        spec.get("output").getAsString()))
                .toList();
    }

    private static ShapeReplacementSpec shapes(JsonObject spec) {
        return new ShapeReplacementSpec(
                spec.get("fallback").getAsString(),
                optionalString(spec, "stairs"),
                optionalString(spec, "slab"),
                optionalString(spec, "wall"));
    }

    private static String optionalString(JsonObject spec, String key) {
        return spec.has(key) ? spec.get(key).getAsString() : null;
    }

    private static GenerationProfile profile(DungeonTheme theme, JsonObject spec) {
        if (spec == null) {
            throw new IllegalStateException(
                    "Missing generation profile for dungeon theme: " + theme.name());
        }

        GenerationProfile profile =
                new GenerationProfile(
                        trapWeights(spec.getAsJsonArray("traps")),
                        optionalWeightMap(
                                spec.getAsJsonObject("room_weights"), VALID_ROOMS, "room"),
                        weightedEntities(spec.getAsJsonArray("spawner_mobs")),
                        tieredEntities(spec.getAsJsonArray("tier_mobs")),
                        weightedItems(spec.getAsJsonArray("loot_flavour")));
        validateProfile(theme, profile);
        return profile;
    }

    private static void validateProfile(DungeonTheme theme, GenerationProfile profile) {
        if (profile.allowsTrap("spawners") && profile.spawnerMobs().isEmpty()) {
            throw new IllegalStateException(
                    "Theme allows spawner traps but has no spawner mobs: "
                            + theme.getSerializedName());
        }
    }

    private static Map<String, Integer> trapWeights(JsonArray specs) {
        if (specs == null || specs.isEmpty()) {
            throw new IllegalStateException("Theme profile must declare at least one trap");
        }
        LinkedHashMap<String, Integer> weights = new LinkedHashMap<>();
        for (JsonElement element : specs) {
            JsonObject spec = element.getAsJsonObject();
            String name = spec.get("name").getAsString();
            if (!VALID_TRAPS.contains(name)) {
                throw new IllegalArgumentException("Unsupported dungeon trap: " + name);
            }
            int weight = spec.has("weight") ? spec.get("weight").getAsInt() : 1;
            if (weight > 0) {
                weights.put(name, weight);
            }
        }
        return Map.copyOf(weights);
    }

    private static Map<String, Integer> optionalWeightMap(
            JsonObject spec, Set<String> validKeys, String label) {
        if (spec == null) {
            return Map.of();
        }
        LinkedHashMap<String, Integer> weights = new LinkedHashMap<>();
        for (String key : spec.keySet()) {
            if (!validKeys.contains(key)) {
                throw new IllegalArgumentException("Unsupported dungeon " + label + ": " + key);
            }
            int weight = spec.get(key).getAsInt();
            if (weight >= 0) {
                weights.put(key, weight);
            }
        }
        return Map.copyOf(weights);
    }

    private static List<WeightedEntitySpec> weightedEntities(JsonArray specs) {
        if (specs == null || specs.isEmpty()) {
            throw new IllegalStateException("Theme profile must declare at least one spawner mob");
        }
        return specs.asList().stream()
                .map(JsonElement::getAsJsonObject)
                .map(
                        spec ->
                                new WeightedEntitySpec(
                                        spec.get("entity").getAsString(),
                                        positiveWeight(spec, "entity")))
                .toList();
    }

    private static List<TieredEntitySpec> tieredEntities(JsonArray specs) {
        if (specs == null) {
            return List.of();
        }
        return specs.asList().stream()
                .map(JsonElement::getAsJsonObject)
                .map(
                        spec ->
                                new TieredEntitySpec(
                                        new WeightedEntitySpec(
                                                spec.get("entity").getAsString(),
                                                positiveWeight(spec, "tier mob"),
                                                optionalString(spec, "rider"),
                                                optionalString(spec, "equipment"),
                                                spec.has("any_light")
                                                        && spec.get("any_light").getAsBoolean()),
                                        minTier(spec)))
                .toList();
    }

    /** A tier mob's first tier: from tier 2 (a tier-1 mob is a spawner mob) to the last tier. */
    private static int minTier(JsonObject spec) {
        int tier = spec.get("min_tier").getAsInt();
        if (tier < 2 || tier > DungeonTier.values().length) {
            throw new IllegalArgumentException(
                    "Dungeon tier mob min_tier must be from 2 to "
                            + DungeonTier.values().length
                            + ": "
                            + spec);
        }
        return tier;
    }

    private static List<WeightedItemSpec> weightedItems(JsonArray specs) {
        if (specs == null) {
            return List.of();
        }
        return specs.asList().stream()
                .map(JsonElement::getAsJsonObject)
                .map(
                        spec ->
                                new WeightedItemSpec(
                                        spec.get("item").getAsString(),
                                        positiveWeight(spec, "loot flavour item")))
                .toList();
    }

    private static int positiveWeight(JsonObject spec, String label) {
        int weight = spec.has("weight") ? spec.get("weight").getAsInt() : 1;
        if (weight <= 0) {
            throw new IllegalArgumentException(
                    "Dungeon " + label + " weight must be positive: " + spec);
        }
        return weight;
    }

    public record ProcessorRuleSpec(String input, float probability, String output) {}

    public record ShapeReplacementSpec(String fallback, String stairs, String slab, String wall) {}

    public record GenerationProfile(
            Map<String, Integer> trapWeights,
            Map<String, Integer> roomWeights,
            List<WeightedEntitySpec> spawnerMobs,
            List<TieredEntitySpec> tierMobs,
            List<WeightedItemSpec> lootFlavour) {
        public boolean allowsTrap(String trap) {
            return trapWeight(trap) > 0;
        }

        public int trapWeight(String trap) {
            return trapWeights.getOrDefault(trap, 0);
        }

        public int roomWeight(String room, int fallback) {
            return roomWeights.getOrDefault(room, fallback);
        }
    }

    /**
     * A mob a theme's spawners roll with {@code weight}. A non-null {@code rider} is a mob that
     * spawns riding it, a non-null {@code equipment} is an equipment loot table the spawner dresses
     * it from, and {@code anyLight} lets it spawn at any light level instead of by its vanilla
     * spawn rules.
     */
    public record WeightedEntitySpec(
            String entity, int weight, String rider, String equipment, boolean anyLight) {
        public WeightedEntitySpec(String entity, int weight) {
            this(entity, weight, null, null, false);
        }

        /** Whether {@code other} spawns the same thing, whatever its weight. */
        public boolean sameMob(WeightedEntitySpec other) {
            return this.entity.equals(other.entity)
                    && Objects.equals(this.rider, other.rider)
                    && Objects.equals(this.equipment, other.equipment)
                    && this.anyLight == other.anyLight;
        }

        public WeightedEntitySpec withWeight(int weight) {
            return new WeightedEntitySpec(
                    this.entity, weight, this.rider, this.equipment, this.anyLight);
        }
    }

    /** A mob a theme's spawners roll from {@code minTier} on. */
    public record TieredEntitySpec(WeightedEntitySpec mob, int minTier) {
        public String entity() {
            return this.mob.entity();
        }

        public int weight() {
            return this.mob.weight();
        }
    }

    public record WeightedItemSpec(String item, int weight) {}
}

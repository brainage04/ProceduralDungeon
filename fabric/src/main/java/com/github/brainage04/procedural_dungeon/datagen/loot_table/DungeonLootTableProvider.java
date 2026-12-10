package com.github.brainage04.procedural_dungeon.datagen.loot_table;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.enchantment.DungeonEnchantments;
import com.github.brainage04.procedural_dungeon.lock.EnumDungeonKeyType;
import com.github.brainage04.procedural_dungeon.reward.DungeonRelics;
import com.github.brainage04.procedural_dungeon.reward.Reward;
import com.github.brainage04.procedural_dungeon.util.LootTableUtils;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.SimpleFabricLootTableSubProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

public class DungeonLootTableProvider extends SimpleFabricLootTableSubProvider {
    private static final Gson GSON = new Gson();
    private static final Path SPEC_PATH =
            Path.of("common/src/main/datagen/procedural_dungeon/loot_tables.json");
    private static final String[] TIERED_TABLE_ORDER = {
        "starter_loot",
        "hallway_end",
        "hallway_end/key_source",
        "hallway_end/miniboss_key_source",
        "hallway_loot",
        "hallway_loot/key_source",
        "hallway_loot/miniboss_key_source",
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
        "trial_spawner/ominous"
    };
    private static final Set<String> THEME_FLAVOURED_TABLES =
            Set.of(
                    "hallway_end",
                    "hallway_end/key_source",
                    "hallway_end/miniboss_key_source",
                    "hallway_loot",
                    "hallway_loot/key_source",
                    "hallway_loot/miniboss_key_source",
                    "enchanter",
                    "boss_room",
                    "miniboss_room");

    private final CompletableFuture<HolderLookup.Provider> registryLookup;
    private final JsonObject lootTableSpecs;

    public DungeonLootTableProvider(
            final FabricPackOutput output,
            final CompletableFuture<HolderLookup.Provider> registryLookup) {
        super(output, registryLookup, LootContextParamSets.CHEST);
        this.registryLookup = registryLookup;
        this.lootTableSpecs = loadLootTableSpecs();
    }

    public static Identifier getLootTableId(final String tableName) {
        return ProceduralDungeon.of(tableName);
    }

    public static Identifier getLootTableId(final String tableName, final EnumDungeonTier tier) {
        return ProceduralDungeon.of("%s/tier_%d".formatted(tableName, tier.tier));
    }

    public static Identifier getLootTableId(
            final String tableName, final EnumDungeonTheme theme, final EnumDungeonTier tier) {
        return ProceduralDungeon.of(
                "%s/%s/tier_%d".formatted(tableName, theme.getSerializedName(), tier.tier));
    }

    public static Identifier getLootTableReplacementId(
            final String tableName, final EnumDungeonTheme theme, final int tier) {
        return getLootTableReplacementId(tableName, theme, EnumDungeonTier.values()[tier - 1]);
    }

    public static Identifier getLootTableReplacementId(
            final String tableName, final EnumDungeonTheme theme, final EnumDungeonTier tier) {
        return THEME_FLAVOURED_TABLES.contains(tableName) && !theme.profile.lootFlavour().isEmpty()
                ? getLootTableId(tableName, theme, tier)
                : getLootTableId(tableName, tier);
    }

    private static ResourceKey<LootTable> getLootTableRegistryKey(
            final String tableName, final EnumDungeonTier tier) {
        return ResourceKey.create(Registries.LOOT_TABLE, getLootTableId(tableName, tier));
    }

    private static ResourceKey<LootTable> getLootTableRegistryKey(
            final String tableName, final EnumDungeonTheme theme, final EnumDungeonTier tier) {
        return ResourceKey.create(Registries.LOOT_TABLE, getLootTableId(tableName, theme, tier));
    }

    private static JsonObject loadLootTableSpecs() {
        final Path specPath = resolveSpecPath();
        try (Reader reader = Files.newBufferedReader(specPath)) {
            return GSON.fromJson(reader, JsonObject.class).getAsJsonObject("tables");
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read loot table spec: " + specPath, e);
        }
    }

    private static Path resolveSpecPath() {
        Path currentDirectory = Path.of("").toAbsolutePath();
        while (currentDirectory != null) {
            final Path specPath = currentDirectory.resolve(SPEC_PATH);
            if (Files.exists(specPath)) {
                return specPath;
            }

            currentDirectory = currentDirectory.getParent();
        }

        throw new IllegalStateException("Failed to find loot table spec: " + SPEC_PATH);
    }

    private static LootTable.Builder fromSpec(
            final JsonObject allSpecs,
            final JsonArray specs,
            final EnumDungeonTier dungeonTier,
            final CompletableFuture<HolderLookup.Provider> registryLookup) {
        return fromSpec(allSpecs, specs, dungeonTier, registryLookup, null, null);
    }

    private static LootTable.Builder fromSpec(
            final JsonObject allSpecs,
            final JsonArray specs,
            final EnumDungeonTier dungeonTier,
            final CompletableFuture<HolderLookup.Provider> registryLookup,
            final EnumDungeonTheme theme,
            final String tableName) {
        LootTable.Builder builder = new LootTable.Builder();

        for (JsonElement element : specs) {
            builder =
                    applySpec(
                            allSpecs,
                            builder,
                            element.getAsJsonObject(),
                            dungeonTier,
                            registryLookup);
        }

        return theme == null ? builder : addThemeFlavour(builder, theme, tableName);
    }

    private static LootTable.Builder applySpec(
            final JsonObject allSpecs,
            LootTable.Builder builder,
            final JsonObject spec,
            final EnumDungeonTier dungeonTier,
            final CompletableFuture<HolderLookup.Provider> registryLookup) {
        if (spec.has("copy")) {
            for (JsonElement element : allSpecs.getAsJsonArray(spec.get("copy").getAsString())) {
                builder =
                        applySpec(
                                allSpecs,
                                builder,
                                element.getAsJsonObject(),
                                dungeonTier,
                                registryLookup);
            }
            return builder;
        }

        if (spec.has("each")) {
            final int[] count = countRange(spec);
            final int[] rolls = rollsRange(spec, dungeonTier);
            for (JsonElement item : spec.getAsJsonArray("each")) {
                builder =
                        LootTableUtils.addPool(
                                builder,
                                item(item.getAsString()),
                                count[0],
                                count[1],
                                rolls[0],
                                rolls[1]);
            }
            return builder;
        }

        if (spec.has("items")) {
            final int[] count = countRange(spec);
            final int[] rolls = rollsRange(spec, dungeonTier);
            final JsonArray items = spec.getAsJsonArray("items");
            final LootTableUtils.WeightedItem[] weightedItems =
                    new LootTableUtils.WeightedItem[items.size()];

            for (int i = 0; i < items.size(); i++) {
                final JsonObject itemSpec = items.get(i).getAsJsonObject();
                weightedItems[i] =
                        new LootTableUtils.WeightedItem(
                                item(itemSpec.get("item").getAsString()),
                                intValue(itemSpec.get("weight"), dungeonTier));
            }

            return LootTableUtils.addWeightedPool(
                    builder, weightedItems, count[0], count[1], rolls[0], rolls[1]);
        }

        if (spec.has("tierItems")) {
            final int[] count = countRange(spec);
            final int[] rolls = rollsRange(spec, dungeonTier);
            return LootTableUtils.addWeightedPool(
                    builder,
                    weightedTierItems(spec.get("tierItems").getAsString(), dungeonTier),
                    count[0],
                    count[1],
                    rolls[0],
                    rolls[1]);
        }

        if (spec.has("tierEquipment")) {
            final TagKey<Enchantment> enchant = enchantTag(spec.get("enchant").getAsString());
            final int levels = intValue(spec.get("levels"), dungeonTier);
            final int[] rolls = rollsRange(spec, dungeonTier);
            final List<LootTableUtils.WeightedEnchantedItem> items = new ArrayList<>();
            final List<LootTableUtils.WeightedEnchantedItem[]> itemGroups = new ArrayList<>();
            for (JsonElement equipment : spec.getAsJsonArray("tierEquipment")) {
                final LootTableUtils.WeightedItem[] weightedItems =
                        weightedTierItems(equipment.getAsString(), dungeonTier);
                final LootTableUtils.WeightedEnchantedItem[] enchantedItems =
                        enchantedItems(weightedItems, enchant);
                itemGroups.add(enchantedItems);
                addEnchantedItems(items, enchantedItems);
            }
            if (spec.has("distinct") && spec.get("distinct").getAsBoolean()) {
                return LootTableUtils.addDistinctWeightedEnchantedItemGroups(
                        builder, itemGroups, levels, registryLookup);
            }
            return LootTableUtils.addWeightedEnchantedItemPool(
                    builder,
                    items.toArray(LootTableUtils.WeightedEnchantedItem[]::new),
                    levels,
                    rolls[0],
                    rolls[1],
                    registryLookup);
        }

        if (spec.has("equipmentChoices")) {
            final int levels = intValue(spec.get("levels"), dungeonTier);
            final int[] rolls = rollsRange(spec, dungeonTier);
            final List<LootTableUtils.WeightedEnchantedItem> items = new ArrayList<>();
            final List<LootTableUtils.WeightedEnchantedItem[]> itemGroups = new ArrayList<>();
            for (JsonElement choiceElement : spec.getAsJsonArray("equipmentChoices")) {
                final JsonObject choice = choiceElement.getAsJsonObject();
                final TagKey<Enchantment> enchant = enchantTag(choice.get("enchant").getAsString());
                if (choice.has("tierEquipment")) {
                    for (JsonElement equipment : choice.getAsJsonArray("tierEquipment")) {
                        final LootTableUtils.WeightedItem[] weightedItems =
                                weightedTierItems(equipment.getAsString(), dungeonTier);
                        final LootTableUtils.WeightedEnchantedItem[] enchantedItems =
                                enchantedItems(weightedItems, enchant);
                        itemGroups.add(enchantedItems);
                        addEnchantedItems(items, enchantedItems);
                    }
                } else if (choice.has("item")) {
                    final LootTableUtils.WeightedEnchantedItem enchantedItem =
                            new LootTableUtils.WeightedEnchantedItem(
                                    item(choice.get("item").getAsString()),
                                    choice.has("weight")
                                            ? intValue(choice.get("weight"), dungeonTier)
                                            : 100,
                                    enchant);
                    items.add(enchantedItem);
                    itemGroups.add(new LootTableUtils.WeightedEnchantedItem[] {enchantedItem});
                } else {
                    throw new IllegalArgumentException("Unsupported equipment choice: " + choice);
                }
            }
            if (spec.has("distinct") && spec.get("distinct").getAsBoolean()) {
                return LootTableUtils.addDistinctWeightedEnchantedItemGroups(
                        builder, itemGroups, levels, registryLookup);
            }
            return LootTableUtils.addWeightedEnchantedItemPool(
                    builder,
                    items.toArray(LootTableUtils.WeightedEnchantedItem[]::new),
                    levels,
                    rolls[0],
                    rolls[1],
                    registryLookup);
        }

        if (spec.has("dungeonKey")) {
            final EnumDungeonKeyType key =
                    EnumDungeonKeyType.CODEC.byName(spec.get("dungeonKey").getAsString());
            if (key == null) {
                throw new IllegalArgumentException("Unknown dungeon key: " + spec);
            }
            return LootTableUtils.addRewardPool(
                    builder, List.of(new Reward(key.item(), key.components())), 1, 1, 1, 1);
        }

        if (spec.has("relics")) {
            if (!spec.get("relics").getAsString().equals("boss")) {
                throw new IllegalArgumentException("Unknown relic pool: " + spec);
            }
            final int[] rolls = rollsRange(spec, dungeonTier);
            return LootTableUtils.addRewardPool(
                    builder,
                    DungeonRelics.bossRelics(dungeonTier, registryLookup.join()),
                    1,
                    1,
                    rolls[0],
                    rolls[1]);
        }

        if (spec.has("reward")) {
            if (!spec.get("reward").getAsString().equals("victors_feast")) {
                throw new IllegalArgumentException("Unknown reward: " + spec);
            }
            final int[] count = countRange(spec);
            final int[] rolls = rollsRange(spec, dungeonTier);
            return LootTableUtils.addRewardPool(
                    builder,
                    List.of(DungeonRelics.victorsFeast(dungeonTier)),
                    count[0],
                    count[1],
                    rolls[0],
                    rolls[1]);
        }

        if (spec.has("exclusiveBooks")) {
            final List<LootTableUtils.ExclusiveBook> books = new ArrayList<>();
            for (JsonElement element : spec.getAsJsonArray("exclusiveBooks")) {
                final JsonObject book = element.getAsJsonObject();
                books.add(
                        new LootTableUtils.ExclusiveBook(
                                Identifier.parse(book.get("enchantment").getAsString()),
                                intValue(book.get("weight"), dungeonTier),
                                book.has("overMax") && book.get("overMax").getAsBoolean()));
            }
            final int[] rolls = rollsRange(spec, dungeonTier);
            return LootTableUtils.addExclusiveBookPool(
                    builder,
                    books,
                    dungeonTier.tier,
                    EnumDungeonTier.values().length,
                    rolls[0],
                    rolls[1],
                    registryLookup);
        }

        if (spec.has("chance")) {
            return LootTableUtils.addChancePool(
                    builder,
                    item(spec.get("item").getAsString()),
                    spec.get("chance").getAsDouble());
        }

        if (spec.has("netheriteUpgradeSmithingTemplate")) {
            return LootTableUtils.addChancePool(
                    builder,
                    Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE,
                    smithingTemplateChance(dungeonTier));
        }

        if (spec.has("enchantedBooks")) {
            final JsonArray enchantments = spec.getAsJsonArray("enchantedBooks");
            final LootTableUtils.WeightedEnchantment[] weightedEnchantments =
                    new LootTableUtils.WeightedEnchantment[enchantments.size()];
            for (int i = 0; i < enchantments.size(); i++) {
                final JsonObject enchantment = enchantments.get(i).getAsJsonObject();
                weightedEnchantments[i] =
                        new LootTableUtils.WeightedEnchantment(
                                Identifier.parse(enchantment.get("enchantment").getAsString()),
                                intValue(enchantment.get("weight"), dungeonTier));
            }
            final int[] rolls = rollsRange(spec, dungeonTier);
            return LootTableUtils.addEnchantedBookPool(
                    builder,
                    weightedEnchantments,
                    dungeonTier.tier,
                    EnumDungeonTier.values().length,
                    rolls[0],
                    rolls[1],
                    registryLookup);
        }

        if (spec.has("splashPotionsByTier")) {
            final JsonArray potions =
                    spec.getAsJsonArray("splashPotionsByTier")
                            .get(dungeonTier.tier - 1)
                            .getAsJsonArray();
            for (JsonElement potion : potions) {
                builder =
                        LootTableUtils.addPotionPool(
                                builder,
                                Items.SPLASH_POTION,
                                Identifier.parse(potion.getAsString()),
                                registryLookup);
            }
            return builder;
        }

        if (spec.has("enchant")) {
            return LootTableUtils.addEnchantedItemPool(
                    builder,
                    item(spec.get("item").getAsString()),
                    enchantTag(spec.get("enchant").getAsString()),
                    intValue(spec.get("levels"), dungeonTier),
                    registryLookup);
        }

        if (spec.has("item")) {
            final int[] count = countRange(spec);
            final int[] rolls = rollsRange(spec, dungeonTier);
            return LootTableUtils.addPool(
                    builder,
                    item(spec.get("item").getAsString()),
                    count[0],
                    count[1],
                    rolls[0],
                    rolls[1]);
        }

        throw new IllegalArgumentException("Unsupported loot table spec: " + spec);
    }

    private static int[] countRange(final JsonObject spec) {
        final JsonElement count = spec.get("count");

        if (count.isJsonArray()) {
            final JsonArray range = count.getAsJsonArray();
            return new int[] {range.get(0).getAsInt(), range.get(1).getAsInt()};
        }

        final int exactCount = count.getAsInt();
        return new int[] {exactCount, exactCount};
    }

    private static int[] rollsRange(final JsonObject spec, final EnumDungeonTier dungeonTier) {
        if (!spec.has("rolls")) {
            return new int[] {1, 1};
        }

        final JsonElement rolls = spec.get("rolls");
        if (rolls.isJsonArray()) {
            final JsonArray range = rolls.getAsJsonArray();
            return new int[] {
                intValue(range.get(0), dungeonTier), intValue(range.get(1), dungeonTier)
            };
        }

        final int exactRolls = intValue(rolls, dungeonTier);
        return new int[] {exactRolls, exactRolls};
    }

    private static double smithingTemplateChance(final EnumDungeonTier dungeonTier) {
        int totalWeight = 0;
        int netheriteWeight = 0;
        for (EnumDungeonTier.WeightedTier weightedTier : dungeonTier.weightedLootTiers()) {
            totalWeight += weightedTier.weight();
            if (weightedTier.tier() == EnumDungeonTier.TIER_5) {
                netheriteWeight += weightedTier.weight();
            }
        }
        if (netheriteWeight <= 0 || totalWeight <= 0) {
            return 0.0D;
        }

        final double netheriteItemChance = netheriteWeight / (double) totalWeight;
        final double oneItemChestChance = netheriteItemChance;
        final double twoItemChestChance = 1.0D - Math.pow(1.0D - netheriteItemChance, 2.0D);
        return (oneItemChestChance + twoItemChestChance) * 0.05D;
    }

    private static Item item(final String id) {
        final Identifier identifier = Identifier.parse(id);
        if (!BuiltInRegistries.ITEM.containsKey(identifier)) {
            throw new IllegalArgumentException("Unknown loot table item: " + id);
        }
        return BuiltInRegistries.ITEM.getValue(identifier);
    }

    private static LootTable.Builder addThemeFlavour(
            final LootTable.Builder builder, final EnumDungeonTheme theme, final String tableName) {
        final List<EnumDungeonTheme.WeightedItemSpec> flavour = theme.profile.lootFlavour();
        if (flavour.isEmpty()) {
            return builder;
        }

        final LootTableUtils.WeightedItem[] items = new LootTableUtils.WeightedItem[flavour.size()];
        for (int i = 0; i < flavour.size(); i++) {
            final EnumDungeonTheme.WeightedItemSpec item = flavour.get(i);
            items[i] = new LootTableUtils.WeightedItem(item(item.item()), item.weight());
        }

        if (tableName.startsWith("hallway_end")) {
            return LootTableUtils.addWeightedPool(builder, items, 1, 2, 1, 1);
        }
        if (tableName.equals("enchanter")) {
            return LootTableUtils.addWeightedPool(builder, items, 1, 1, 0, 1);
        }
        return LootTableUtils.addWeightedPool(builder, items, 1, 2, 0, 1);
    }

    private static LootTableUtils.WeightedItem[] weightedTierItems(
            final String key, final EnumDungeonTier dungeonTier) {
        final List<LootTableUtils.WeightedItem> items = new ArrayList<>();
        for (EnumDungeonTier.WeightedTier weightedTier : dungeonTier.weightedLootTiers()) {
            addDistributedWeight(items, tierItems(key, weightedTier.tier()), weightedTier.weight());
        }
        return items.toArray(LootTableUtils.WeightedItem[]::new);
    }

    private static void addEnchantedItems(
            final List<LootTableUtils.WeightedEnchantedItem> output,
            final LootTableUtils.WeightedItem[] items,
            final TagKey<Enchantment> enchant) {
        addEnchantedItems(output, enchantedItems(items, enchant));
    }

    private static void addEnchantedItems(
            final List<LootTableUtils.WeightedEnchantedItem> output,
            final LootTableUtils.WeightedEnchantedItem[] items) {
        output.addAll(List.of(items));
    }

    private static LootTableUtils.WeightedEnchantedItem[] enchantedItems(
            final LootTableUtils.WeightedItem[] items, final TagKey<Enchantment> enchant) {
        final LootTableUtils.WeightedEnchantedItem[] enchantedItems =
                new LootTableUtils.WeightedEnchantedItem[items.length];
        for (int i = 0; i < items.length; i++) {
            final LootTableUtils.WeightedItem item = items[i];
            enchantedItems[i] =
                    new LootTableUtils.WeightedEnchantedItem(item.item(), item.weight(), enchant);
        }
        return enchantedItems;
    }

    private static void addDistributedWeight(
            final List<LootTableUtils.WeightedItem> output, final Item[] items, final int weight) {
        final int baseWeight = weight / items.length;
        final int remainder = weight % items.length;
        for (int i = 0; i < items.length; i++) {
            final int itemWeight = baseWeight + (i < remainder ? 1 : 0);
            if (itemWeight > 0) {
                output.add(new LootTableUtils.WeightedItem(items[i], itemWeight));
            }
        }
    }

    private static Item[] tierItems(final String key, final EnumDungeonTier dungeonTier) {
        return switch (key) {
            case "resources" -> dungeonTier.resourceItems;
            default -> new Item[] {tierItem(key, dungeonTier)};
        };
    }

    private static Item tierItem(final String key, final EnumDungeonTier dungeonTier) {
        return switch (key) {
            case "helmet" -> dungeonTier.helmet;
            case "chestplate" -> dungeonTier.chestplate;
            case "leggings" -> dungeonTier.leggings;
            case "boots" -> dungeonTier.boots;
            case "sword" -> dungeonTier.sword;
            case "axe" -> dungeonTier.axe;
            case "shovel" -> dungeonTier.shovel;
            case "pickaxe" -> dungeonTier.pickaxe;
            case "hoe" -> dungeonTier.hoe;
            default -> throw new IllegalArgumentException("Unknown tier item: " + key);
        };
    }

    private static TagKey<Enchantment> enchantTag(final String key) {
        return switch (key) {
            case "armor" -> EnchantmentTags.ARMOR_EXCLUSIVE;
            // Vanilla damage enchantments only; the dungeon banes share their exclusive set but
            // stay reward-only.
            case "damage" -> DungeonEnchantments.LOOT_DAMAGE_OPTIONS;
            case "bow" -> EnchantmentTags.BOW_EXCLUSIVE;
            case "crossbow" -> EnchantmentTags.CROSSBOW_EXCLUSIVE;
            case "mining" -> EnchantmentTags.MINING_EXCLUSIVE;
            default -> throw new IllegalArgumentException("Unknown enchantment tag alias: " + key);
        };
    }

    private static int intValue(final JsonElement element, final EnumDungeonTier dungeonTier) {
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
            return element.getAsInt();
        }

        final String expression = element.getAsString().replace(" ", "");
        if (!expression.startsWith("$")) {
            return Integer.parseInt(expression);
        }

        final String[] parts = expression.substring(1).split("\\*", 2);
        final int value =
                switch (parts[0]) {
                    case "goodRolls" -> dungeonTier.goodRolls;
                    case "badRolls" -> dungeonTier.badRolls;
                    case "levels" -> dungeonTier.levels;
                    default ->
                            throw new IllegalArgumentException(
                                    "Unknown tier variable: " + parts[0]);
                };

        return parts.length == 2 ? (int) Math.round(value * Double.parseDouble(parts[1])) : value;
    }

    @Override
    public void generate(final BiConsumer<ResourceKey<LootTable>, LootTable.Builder> biConsumer) {
        for (EnumDungeonTier dungeonTier : EnumDungeonTier.values()) {
            for (String tableName : TIERED_TABLE_ORDER) {
                biConsumer.accept(
                        getLootTableRegistryKey(tableName, dungeonTier),
                        fromSpec(
                                this.lootTableSpecs,
                                this.lootTableSpecs.getAsJsonArray(tableName),
                                dungeonTier,
                                this.registryLookup));
            }

            for (EnumDungeonTheme theme : EnumDungeonTheme.values()) {
                for (String tableName : THEME_FLAVOURED_TABLES) {
                    biConsumer.accept(
                            getLootTableRegistryKey(tableName, theme, dungeonTier),
                            fromSpec(
                                    this.lootTableSpecs,
                                    this.lootTableSpecs.getAsJsonArray(tableName),
                                    dungeonTier,
                                    this.registryLookup,
                                    theme,
                                    tableName));
                }
            }
        }
    }
}

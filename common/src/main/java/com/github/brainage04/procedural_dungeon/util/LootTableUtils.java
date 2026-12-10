package com.github.brainage04.procedural_dungeon.util;

import com.github.brainage04.procedural_dungeon.reward.Reward;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;
import net.minecraft.world.level.storage.loot.entries.UniformContainerBase;
import net.minecraft.world.level.storage.loot.functions.EnchantWithLevelsFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.functions.SetAttributesFunction;
import net.minecraft.world.level.storage.loot.functions.SetComponentsFunction;
import net.minecraft.world.level.storage.loot.functions.SetEnchantmentsFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.functions.SetPotionFunction;
import net.minecraft.world.level.storage.loot.providers.number.floats.ContextFloatProviders;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProvider;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public enum LootTableUtils {
    ;

    private static final float WEIGHT_SCALE = 1000.0F;
    private static final int RANDOM_BOOK_ENCHANT_LEVELS_PER_TIER = 10;
    private static final int CHANCE_WEIGHT_PRECISION = 10_000;

    public static LootTable.@NotNull Builder addEnchantedItemPool(
            final LootTable.@NotNull Builder input,
            final @NotNull Item item,
            final @NotNull TagKey<Enchantment> options,
            final int levels,
            final @NotNull CompletableFuture<HolderLookup.Provider> registryLookup) {
        return addWeightedEnchantedItemPool(
                input,
                new WeightedItem[] {new WeightedItem(item, 1)},
                options,
                levels,
                registryLookup);
    }

    public static LootTable.@NotNull Builder addWeightedEnchantedItemPool(
            final LootTable.@NotNull Builder input,
            final @NotNull WeightedItem[] items,
            final @NotNull TagKey<Enchantment> options,
            final int levels,
            final @NotNull CompletableFuture<HolderLookup.Provider> registryLookup) {
        final WeightedEnchantedItem[] enchantedItems = new WeightedEnchantedItem[items.length];
        for (int i = 0; i < items.length; i++) {
            enchantedItems[i] = new WeightedEnchantedItem(items[i].item, items[i].weight, options);
        }
        return addWeightedEnchantedItemPool(input, enchantedItems, levels, 1, 1, registryLookup);
    }

    public static LootTable.@NotNull Builder addWeightedEnchantedItemPool(
            final LootTable.@NotNull Builder input,
            final @NotNull WeightedEnchantedItem[] items,
            final int levels,
            final int minRolls,
            final int maxRolls,
            final @NotNull CompletableFuture<HolderLookup.Provider> registryLookup) {
        final HolderLookup.Provider registries;
        try {
            registries = registryLookup.get();
        } catch (ExecutionException e) {
            return input;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return input;
        }

        final Map<TagKey<Enchantment>, HolderSet<Enchantment>> enchantmentOptions = new HashMap<>();
        LootPool.Builder builder =
                LootPool.lootPool()
                        .setRolls(
                                minRolls == maxRolls
                                        ? ContextIntProviders.exactly(minRolls)
                                        : ContextIntProviders.between(minRolls, maxRolls));
        for (final WeightedEnchantedItem item : items) {
            final HolderSet<Enchantment> options;
            try {
                options =
                        enchantmentOptions.computeIfAbsent(
                                item.enchantments,
                                key ->
                                        registries
                                                .lookupOrThrow(Registries.ENCHANTMENT)
                                                .getOrThrow(key));
            } catch (IllegalStateException e) {
                return input;
            }
            builder =
                    builder.add(
                            LootItem.lootTableItem(item.item)
                                    .setWeight(item.weight)
                                    .apply(
                                            EnchantWithLevelsFunction.enchantWithLevels(
                                                            registries.lookupOrThrow(
                                                                    Registries.ENCHANTMENT),
                                                            ContextIntProviders.exactly(levels))
                                                    .withOptions(options)));
        }

        return input.withPool(builder);
    }

    public static LootTable.@NotNull Builder addDistinctWeightedEnchantedItemPool(
            final LootTable.@NotNull Builder input,
            final @NotNull WeightedEnchantedItem[] items,
            final int levels,
            final @NotNull CompletableFuture<HolderLookup.Provider> registryLookup) {
        final List<WeightedEnchantedItem[]> itemGroups = new ArrayList<>();
        for (final WeightedEnchantedItem item : items) {
            itemGroups.add(new WeightedEnchantedItem[] {item});
        }
        return addDistinctWeightedEnchantedItemGroups(input, itemGroups, levels, registryLookup);
    }

    public static LootTable.@NotNull Builder addDistinctWeightedEnchantedItemGroups(
            final LootTable.@NotNull Builder input,
            final @NotNull List<WeightedEnchantedItem[]> itemGroups,
            final int levels,
            final @NotNull CompletableFuture<HolderLookup.Provider> registryLookup) {
        final HolderLookup.Provider registries;
        try {
            registries = registryLookup.get();
        } catch (ExecutionException e) {
            return input;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return input;
        }

        if (itemGroups.isEmpty()) {
            return input;
        }

        final Map<TagKey<Enchantment>, HolderSet<Enchantment>> enchantmentOptions = new HashMap<>();
        int singleWeightTotal = 0;
        int pairWeightTotal = 0;
        for (final WeightedEnchantedItem[] group : itemGroups) {
            for (final WeightedEnchantedItem item : group) {
                singleWeightTotal += item.weight;
            }
        }
        for (int firstGroup = 0; firstGroup < itemGroups.size(); firstGroup++) {
            for (int secondGroup = firstGroup + 1; secondGroup < itemGroups.size(); secondGroup++) {
                for (final WeightedEnchantedItem first : itemGroups.get(firstGroup)) {
                    for (final WeightedEnchantedItem second : itemGroups.get(secondGroup)) {
                        pairWeightTotal += first.weight * second.weight;
                    }
                }
            }
        }

        LootPool.Builder builder = LootPool.lootPool().setRolls(ContextIntProviders.exactly(1));
        for (final WeightedEnchantedItem[] group : itemGroups) {
            for (final WeightedEnchantedItem item : group) {
                final LootTable table = inlineTable(enchantmentOptions, registries, levels, item);
                if (table == null) {
                    return input;
                }
                builder =
                        builder.add(
                                NestedLootTable.inlineLootTable(table)
                                        .setWeight(scaledWeight(item.weight, singleWeightTotal)));
            }
        }

        if (pairWeightTotal > 0) {
            for (int firstGroup = 0; firstGroup < itemGroups.size(); firstGroup++) {
                for (int secondGroup = firstGroup + 1;
                        secondGroup < itemGroups.size();
                        secondGroup++) {
                    for (final WeightedEnchantedItem first : itemGroups.get(firstGroup)) {
                        for (final WeightedEnchantedItem second : itemGroups.get(secondGroup)) {
                            final LootTable table =
                                    inlineTable(
                                            enchantmentOptions, registries, levels, first, second);
                            if (table == null) {
                                return input;
                            }
                            builder =
                                    builder.add(
                                            NestedLootTable.inlineLootTable(table)
                                                    .setWeight(
                                                            scaledWeight(
                                                                    first.weight * second.weight,
                                                                    pairWeightTotal)));
                        }
                    }
                }
            }
        }

        return input.withPool(builder);
    }

    private static int scaledWeight(final int weight, final int total) {
        if (total <= 0) {
            return 1;
        }
        return Math.max(1, Math.round(weight * WEIGHT_SCALE / total));
    }

    private static @Nullable LootTable inlineTable(
            final @NotNull Map<TagKey<Enchantment>, HolderSet<Enchantment>> enchantmentOptions,
            final HolderLookup.@NotNull Provider registries,
            final int levels,
            final @NotNull WeightedEnchantedItem... items) {
        LootTable.Builder table = LootTable.lootTable();
        for (final WeightedEnchantedItem item : items) {
            final LootPoolEntryContainer.Builder<?> entry =
                    enchantedEntry(enchantmentOptions, registries, levels, item);
            if (entry == null) {
                return null;
            }
            table =
                    table.withPool(
                            LootPool.lootPool()
                                    .setRolls(ContextIntProviders.exactly(1))
                                    .add(entry));
        }
        return table.build();
    }

    private static LootPoolEntryContainer.@Nullable Builder<?> enchantedEntry(
            final @NotNull Map<TagKey<Enchantment>, HolderSet<Enchantment>> enchantmentOptions,
            final HolderLookup.@NotNull Provider registries,
            final int levels,
            final @NotNull WeightedEnchantedItem item) {
        final HolderSet<Enchantment> options;
        try {
            options =
                    enchantmentOptions.computeIfAbsent(
                            item.enchantments,
                            key ->
                                    registries
                                            .lookupOrThrow(Registries.ENCHANTMENT)
                                            .getOrThrow(key));
        } catch (IllegalStateException e) {
            return null;
        }
        return LootItem.lootTableItem(item.item)
                .apply(
                        EnchantWithLevelsFunction.enchantWithLevels(
                                        registries.lookupOrThrow(Registries.ENCHANTMENT),
                                        ContextIntProviders.exactly(levels))
                                .withOptions(options));
    }

    public static LootTable.@NotNull Builder addEnchantedBookPool(
            final LootTable.@NotNull Builder input,
            final @NotNull WeightedEnchantment[] enchantments,
            final int tier,
            final int tierCount,
            final int minRolls,
            final int maxRolls,
            final @NotNull CompletableFuture<HolderLookup.Provider> registryLookup) {
        final HolderLookup.Provider registries;
        final HolderLookup.RegistryLookup<Enchantment> registry;
        try {
            registries = registryLookup.get();
            registry = registries.lookupOrThrow(Registries.ENCHANTMENT);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Failed to look up enchantment registry", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while looking up enchantment registry", e);
        }

        LootPool.Builder builder = LootPool.lootPool().setRolls(rolls(minRolls, maxRolls));
        int curatedWeight = 0;
        for (final WeightedEnchantment enchantment : enchantments) {
            final Holder<Enchantment> holder =
                    registry.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, enchantment.id));
            curatedWeight += enchantment.weight;
            builder =
                    builder.add(
                            LootItem.lootTableItem(Items.BOOK)
                                    .setWeight(enchantment.weight)
                                    .apply(
                                            new SetEnchantmentsFunction.Builder()
                                                    .withEnchantment(
                                                            holder,
                                                            ContextIntProviders.exactly(
                                                                    bookLevel(
                                                                            holder.value(),
                                                                            tier,
                                                                            tierCount)))));
        }
        builder =
                builder.add(
                        LootItem.lootTableItem(Items.BOOK)
                                .setWeight(curatedWeight)
                                .apply(
                                        EnchantWithLevelsFunction.enchantWithLevels(
                                                registry,
                                                ContextIntProviders.exactly(
                                                        tier
                                                                * RANDOM_BOOK_ENCHANT_LEVELS_PER_TIER))));

        return input.withPool(builder);
    }

    public static LootTable.@NotNull Builder addEnchantedBookPool(
            final LootTable.@NotNull Builder input,
            final @NotNull WeightedEnchantment[] enchantments,
            final int tier,
            final int tierCount,
            final int rolls,
            final @NotNull CompletableFuture<HolderLookup.Provider> registryLookup) {
        return addEnchantedBookPool(
                input, enchantments, tier, tierCount, rolls, rolls, registryLookup);
    }

    private static int bookLevel(
            final @NotNull Enchantment enchantment, final int tier, final int tierCount) {
        if (tierCount <= 1 || enchantment.getMinLevel() == enchantment.getMaxLevel()) {
            return enchantment.getMinLevel();
        }

        final int range = enchantment.getMaxLevel() - enchantment.getMinLevel();
        return enchantment.getMinLevel() + Math.round((tier - 1) * range / (float) (tierCount - 1));
    }

    /**
     * One book per roll, only from {@code books}; an {@code overMax} book carries its enchantment
     * one level above the vanilla maximum, the rest scale with tier like {@link
     * #addEnchantedBookPool}.
     */
    public static LootTable.@NotNull Builder addExclusiveBookPool(
            final LootTable.@NotNull Builder input,
            final @NotNull List<ExclusiveBook> books,
            final int tier,
            final int tierCount,
            final int minRolls,
            final int maxRolls,
            final @NotNull CompletableFuture<HolderLookup.Provider> registryLookup) {
        final HolderLookup.RegistryLookup<Enchantment> registry;
        try {
            registry = registryLookup.get().lookupOrThrow(Registries.ENCHANTMENT);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Failed to look up enchantment registry", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while looking up enchantment registry", e);
        }

        LootPool.Builder builder = LootPool.lootPool().setRolls(rolls(minRolls, maxRolls));
        for (final ExclusiveBook book : books) {
            final Holder<Enchantment> holder =
                    registry.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, book.id()));
            final int level =
                    book.overMax()
                            ? holder.value().getMaxLevel() + 1
                            : bookLevel(holder.value(), tier, tierCount);
            builder =
                    builder.add(
                            LootItem.lootTableItem(Items.BOOK)
                                    .setWeight(book.weight())
                                    .apply(
                                            new SetEnchantmentsFunction.Builder()
                                                    .withEnchantment(
                                                            holder,
                                                            ContextIntProviders.exactly(level))));
        }
        return input.withPool(builder);
    }

    /**
     * Picks one of {@code rewards} per roll by weight, as {@code minCount}–{@code maxCount} of its
     * item with its components.
     */
    public static LootTable.@NotNull Builder addRewardPool(
            final LootTable.@NotNull Builder input,
            final @NotNull List<Reward> rewards,
            final int minCount,
            final int maxCount,
            final int minRolls,
            final int maxRolls) {
        LootPool.Builder builder = LootPool.lootPool().setRolls(rolls(minRolls, maxRolls));
        for (final Reward reward : rewards) {
            final UniformContainerBase.Builder<?> entry =
                    LootItem.lootTableItem(reward.item()).setWeight(reward.weight());
            for (final TypedDataComponent<?> component : reward.components()) {
                entry.apply(setComponent(component));
            }
            if (!reward.bonuses().isEmpty()) {
                // Not replacing keeps the item's own modifiers, such as a weapon's base attack
                // damage.
                final SetAttributesFunction.Builder attributes =
                        new SetAttributesFunction.Builder(false);
                for (final Reward.AttributeBonus bonus : reward.bonuses()) {
                    attributes.withModifier(
                            new SetAttributesFunction.ModifierBuilder(
                                            bonus.id(),
                                            bonus.attribute(),
                                            bonus.operation(),
                                            ContextFloatProviders.exactly((float) bonus.amount()))
                                    .forSlot(bonus.slot()));
                }
                entry.apply(attributes);
            }
            if (minCount != 1 || maxCount != 1) {
                entry.apply(
                        SetItemCountFunction.setCount(
                                ContextIntProviders.between(minCount, maxCount)));
            }
            builder = builder.add(entry);
        }
        return input.withPool(builder);
    }

    public static LootTable.@NotNull Builder addWeightedPool(
            final LootTable.@NotNull Builder input,
            final @NotNull WeightedItem[] items,
            final int min,
            final int max,
            final int rolls) {
        return addWeightedPool(input, items, min, max, rolls, rolls);
    }

    public static LootTable.@NotNull Builder addWeightedPool(
            final LootTable.@NotNull Builder input,
            final @NotNull WeightedItem[] items,
            final int min,
            final int max,
            final int minRolls,
            final int maxRolls) {
        LootPool.Builder builder = LootPool.lootPool().setRolls(rolls(minRolls, maxRolls));

        for (final WeightedItem item : items) {
            builder =
                    builder.add(
                            LootItem.lootTableItem(item.item)
                                    .setWeight(item.weight)
                                    .apply(
                                            SetItemCountFunction.setCount(
                                                    ContextIntProviders.between(min, max))));
        }

        return input.withPool(builder);
    }

    public static LootTable.@NotNull Builder addPool(
            final LootTable.@NotNull Builder input,
            final @NotNull Item[] items,
            final int min,
            final int max,
            final int rolls) {
        return addPool(input, items, min, max, rolls, rolls);
    }

    private static <T> LootItemFunction.@NotNull Builder setComponent(
            final @NotNull TypedDataComponent<T> component) {
        return SetComponentsFunction.setComponent(component.type(), component.value());
    }

    public static LootTable.@NotNull Builder addPool(
            final LootTable.@NotNull Builder input,
            final @NotNull Item[] items,
            final int min,
            final int max,
            final int minRolls,
            final int maxRolls) {
        LootPool.Builder builder = LootPool.lootPool().setRolls(rolls(minRolls, maxRolls));

        for (final Item item : items) {
            builder =
                    builder.add(
                            LootItem.lootTableItem(item)
                                    .apply(
                                            SetItemCountFunction.setCount(
                                                    ContextIntProviders.between(min, max))));
        }

        return input.withPool(builder);
    }

    public static LootTable.@NotNull Builder addPool(
            final LootTable.@NotNull Builder input,
            final @NotNull Item item,
            final int min,
            final int max,
            final int rolls) {
        return addPool(input, item, min, max, rolls, rolls);
    }

    public static LootTable.@NotNull Builder addPool(
            final LootTable.@NotNull Builder input,
            final @NotNull Item item,
            final int min,
            final int max,
            final int minRolls,
            final int maxRolls) {
        return input.withPool(
                LootPool.lootPool()
                        .setRolls(rolls(minRolls, maxRolls))
                        .add(
                                LootItem.lootTableItem(item)
                                        .apply(
                                                SetItemCountFunction.setCount(
                                                        ContextIntProviders.between(min, max)))));
    }

    public static LootTable.@NotNull Builder addChancePool(
            final LootTable.@NotNull Builder input, final @NotNull Item item, final double chance) {
        final int itemWeight = (int) Math.round(chance * CHANCE_WEIGHT_PRECISION);
        if (itemWeight <= 0) {
            return input;
        }
        if (itemWeight >= CHANCE_WEIGHT_PRECISION) {
            return addPool(input, item, 1, 1, 1);
        }

        return input.withPool(
                LootPool.lootPool()
                        .setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(item).setWeight(itemWeight))
                        .add(
                                EmptyLootItem.emptyItem()
                                        .setWeight(CHANCE_WEIGHT_PRECISION - itemWeight)));
    }

    private static @NotNull Holder<ContextIntProvider> rolls(
            final int minRolls, final int maxRolls) {
        return minRolls == maxRolls
                ? ContextIntProviders.exactly(minRolls)
                : ContextIntProviders.between(minRolls, maxRolls);
    }

    public static LootTable.@NotNull Builder addPotionPool(
            final LootTable.@NotNull Builder input,
            final @NotNull Item item,
            final @NotNull Identifier potionId,
            final @NotNull CompletableFuture<HolderLookup.Provider> registryLookup) {
        final Holder<Potion> potion;
        try {
            potion =
                    registryLookup
                            .get()
                            .lookupOrThrow(Registries.POTION)
                            .getOrThrow(ResourceKey.create(Registries.POTION, potionId));
        } catch (ExecutionException e) {
            throw new IllegalStateException("Failed to look up potion: " + potionId, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while looking up potion: " + potionId, e);
        }

        return input.withPool(
                LootPool.lootPool()
                        .add(
                                LootItem.lootTableItem(item)
                                        .apply(SetPotionFunction.setPotion(potion))));
    }

    public record ExclusiveBook(@NotNull Identifier id, int weight, boolean overMax) {}

    public record WeightedItem(@NotNull Item item, int weight) {}

    public record WeightedEnchantedItem(
            @NotNull Item item, int weight, @NotNull TagKey<Enchantment> enchantments) {}

    public record WeightedEnchantment(@NotNull Identifier id, int weight) {}
}

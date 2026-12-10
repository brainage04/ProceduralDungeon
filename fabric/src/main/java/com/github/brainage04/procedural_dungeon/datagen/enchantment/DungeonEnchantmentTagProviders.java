package com.github.brainage04.procedural_dungeon.datagen.enchantment;

import com.github.brainage04.procedural_dungeon.enchantment.DungeonDamageTypes;
import com.github.brainage04.procedural_dungeon.enchantment.DungeonEnchantments;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricTagsProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.tags.TagAppender;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import org.jetbrains.annotations.NotNull;

/**
 * Tags the dungeon enchantments rely on. They are deliberately left out of the enchanting table,
 * trading, and random loot tags so dungeon reward chests stay their only source.
 */
public enum DungeonEnchantmentTagProviders {
    ;

    public static final class ItemTagProvider extends FabricTagsProvider<Item> {
        public ItemTagProvider(
                final @NotNull FabricPackOutput output,
                final @NotNull CompletableFuture<HolderLookup.Provider> registries) {
            super(output, Registries.ITEM, registries);
        }

        @Override
        protected void addTags(final HolderLookup.@NotNull Provider registries) {
            // Vanilla tags are absent from the datagen lookup, so they are referenced as optional;
            // they always exist at runtime.
            this.builder(DungeonEnchantments.AFFLICTION_ENCHANTABLE)
                    .addOptionalTag(ItemTags.WEAPON_ENCHANTABLE)
                    .addOptionalTag(ItemTags.BOW_ENCHANTABLE)
                    .addOptionalTag(ItemTags.CROSSBOW_ENCHANTABLE)
                    .addOptionalTag(ItemTags.TRIDENT_ENCHANTABLE);
        }
    }

    public static final class EntityTypeTagProvider extends FabricTagsProvider<EntityType<?>> {
        public EntityTypeTagProvider(
                final @NotNull FabricPackOutput output,
                final @NotNull CompletableFuture<HolderLookup.Provider> registries) {
            super(output, Registries.ENTITY_TYPE, registries);
        }

        @Override
        protected void addTags(final HolderLookup.@NotNull Provider registries) {
            this.builder(DungeonEnchantments.SENSITIVE_TO_BANE_OF_THE_DEEP)
                    .add(key(EntityTypes.WARDEN));
            this.builder(DungeonEnchantments.SENSITIVE_TO_BANE_OF_THE_NETHER)
                    .addAll(
                            List.of(
                                    key(EntityTypes.BLAZE),
                                    key(EntityTypes.GHAST),
                                    key(EntityTypes.MAGMA_CUBE),
                                    key(EntityTypes.PIGLIN),
                                    key(EntityTypes.PIGLIN_BRUTE),
                                    key(EntityTypes.ZOMBIFIED_PIGLIN),
                                    key(EntityTypes.HOGLIN),
                                    key(EntityTypes.ZOGLIN),
                                    key(EntityTypes.WITHER),
                                    key(EntityTypes.WITHER_SKELETON)));
            this.builder(DungeonEnchantments.SENSITIVE_TO_BANE_OF_THE_END)
                    .addAll(
                            List.of(
                                    key(EntityTypes.ENDER_DRAGON),
                                    key(EntityTypes.ENDERMAN),
                                    key(EntityTypes.ENDERMITE),
                                    key(EntityTypes.SHULKER)));
            this.builder(DungeonEnchantments.SENSITIVE_TO_BANE_OF_ILLAGERS)
                    .addOptionalTag(EntityTypeTags.RAIDERS)
                    .add(key(EntityTypes.VEX));
        }

        private static @NotNull ResourceKey<EntityType<?>> key(final @NotNull EntityType<?> type) {
            return BuiltInRegistries.ENTITY_TYPE.getResourceKey(type).orElseThrow();
        }
    }

    public static final class EnchantmentTagProvider extends FabricTagsProvider<Enchantment> {
        public EnchantmentTagProvider(
                final @NotNull FabricPackOutput output,
                final @NotNull CompletableFuture<HolderLookup.Provider> registries) {
            super(output, Registries.ENCHANTMENT, registries);
        }

        @Override
        protected void addTags(final HolderLookup.@NotNull Provider registries) {
            this.builder(DungeonEnchantments.LOOT_DAMAGE_OPTIONS)
                    .addAll(
                            List.of(
                                    Enchantments.SHARPNESS,
                                    Enchantments.SMITE,
                                    Enchantments.BANE_OF_ARTHROPODS,
                                    Enchantments.IMPALING,
                                    Enchantments.DENSITY,
                                    Enchantments.BREACH));
            final TagAppender<Enchantment> damageExclusive =
                    this.builder(EnchantmentTags.DAMAGE_EXCLUSIVE)
                            .add(DungeonEnchantments.ANNIHILATION);
            DungeonEnchantments.BANES.forEach(bane -> damageExclusive.add(bane.key()));
            this.builder(DungeonEnchantments.DETONATION_EXCLUSIVE)
                    .addAll(List.of(DungeonEnchantments.VOLATILE, DungeonEnchantments.CATACLYSM));
        }
    }

    public static final class DamageTypeTagProvider extends FabricTagsProvider<DamageType> {
        public DamageTypeTagProvider(
                final @NotNull FabricPackOutput output,
                final @NotNull CompletableFuture<HolderLookup.Provider> registries) {
            super(output, Registries.DAMAGE_TYPE, registries);
        }

        @Override
        protected void addTags(final HolderLookup.@NotNull Provider registries) {
            this.builder(DungeonDamageTypes.SPARES_ALLIES).add(DungeonDamageTypes.DUNGEON_BLAST);
            this.builder(DamageTypeTags.IS_EXPLOSION).add(DungeonDamageTypes.DUNGEON_BLAST);
        }
    }
}

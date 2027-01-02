package com.github.brainage04.procedural_dungeon.reward;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import com.github.brainage04.procedural_dungeon.platform.mixin.world.level.storage.loot.LootTableAccessMixin;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.ReloadableServerRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.Validatable;
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public enum DeepBossTables {
    ;

    private static final @NotNull String BOSS_ROOM = "boss_room/";
    private static final @NotNull String TIER = "/tier_";

    public static @NotNull ResourceKey<LootTable> key(
            final @NotNull ResourceKey<LootTable> key, final int tier) {
        final Identifier id = key.identifier();
        if (tier <= ProceduralDungeonApi.MAX_BUILT_TIER || builtPrefix(id) == null) {
            return key;
        }
        return ResourceKey.create(
                Registries.LOOT_TABLE, ProceduralDungeon.of(builtPrefix(id) + tier));
    }

    public static @Nullable LootTable table(
            final @NotNull ReloadableServerRegistries.Holder registries,
            final @NotNull ResourceKey<LootTable> key) {
        final Identifier id = key.identifier();
        final String prefix = builtPrefix(id);
        if (prefix == null) {
            return null;
        }
        final int tier;
        try {
            tier = Integer.parseInt(id.getPath().substring(prefix.length()));
        } catch (final NumberFormatException notATier) {
            return null;
        }
        if (tier <= ProceduralDungeonApi.MAX_BUILT_TIER) {
            return null;
        }
        final LootTable built =
                registries.getLootTable(
                        ResourceKey.create(
                                Registries.LOOT_TABLE,
                                ProceduralDungeon.of(
                                        prefix + ProceduralDungeonApi.MAX_BUILT_TIER)));
        if (built == LootTable.EMPTY) {
            return null;
        }
        final LootTableAccessMixin parts = (LootTableAccessMixin) built;
        return LootTableAccessMixin.procedural_dungeon$create(
                parts.procedural_dungeon$paramSet(),
                parts.procedural_dungeon$randomSequence(),
                parts.procedural_dungeon$pools(),
                Optional.of(Holder.direct(new Deepen(tier, parts.procedural_dungeon$modifier()))));
    }

    private static @Nullable String builtPrefix(final @NotNull Identifier id) {
        final String path = id.getPath();
        final int tier = path.lastIndexOf(TIER);
        if (!id.getNamespace().equals(ProceduralDungeon.MOD_ID)
                || !path.startsWith(BOSS_ROOM)
                || tier < 0) {
            return null;
        }
        return path.substring(0, tier + TIER.length());
    }

    private record Deepen(int tier, @NotNull Optional<Holder<LootItemFunction>> inner)
            implements LootItemFunction {
        @Override
        public @NotNull ItemStack apply(
                final @NotNull ItemStack stack, final @NotNull LootContext context) {
            final ItemStack rolled =
                    this.inner
                            .map(function -> function.value().apply(stack, context))
                            .orElse(stack);
            return DungeonRelics.deepen(rolled, this.tier, context.getLevel().registryAccess());
        }

        @Override
        public void validate(final @NotNull ValidationContext context) {
            Validatable.validateHolder(context, "inner", this.inner);
        }

        @Override
        public @NotNull MapCodec<Deepen> codec() {
            return MapCodec.unit(this);
        }
    }
}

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
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Boss chests past the built tiers. A boss chest of a deeper job is placed with the job's tier in
 * its key ({@code boss_room/<theme>/tier_8}), and no table is stored under that key, since the
 * tiers have no top: looking it up gives the deepest built tier's table of the same path, whose
 * modifier remakes each relic and Victor's Feast it rolls for the key's tier ({@link
 * DungeonRelics#deepen}). The pools stay the built tier's, so a seed rolls the same stacks into the
 * same slots.
 */
public enum DeepBossTables {
    ;

    private static final @NotNull String BOSS_ROOM = "boss_room/";
    private static final @NotNull String TIER = "/tier_";

    /**
     * The key a boss chest placed with {@code key} carries in a job of {@code tier}: the same path
     * at {@code tier} past the built tiers. Any other key, and any tier up to the built tiers,
     * keeps {@code key}.
     */
    public static @NotNull ResourceKey<LootTable> key(
            final @NotNull ResourceKey<LootTable> key, final int tier) {
        final Identifier id = key.identifier();
        if (tier <= ProceduralDungeonApi.MAX_BUILT_TIER || builtPrefix(id) == null) {
            return key;
        }
        return ResourceKey.create(
                Registries.LOOT_TABLE, ProceduralDungeon.of(builtPrefix(id) + tier));
    }

    /**
     * The table of a boss key past the built tiers, made from the deepest built tier's table of the
     * same path, or null for any other key or when that table is missing.
     */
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

    /**
     * The path of a ProceduralDungeon boss key up to and including {@code /tier_}, or null for any
     * other key.
     */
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

    /**
     * The modifier of a deep boss table: the built table's own modifier, then {@link
     * DungeonRelics#deepen} for {@code tier}. It lives only in a table made at lookup, so it is
     * never encoded.
     */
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
        public @NotNull MapCodec<Deepen> codec() {
            return MapCodec.unit(this);
        }
    }
}

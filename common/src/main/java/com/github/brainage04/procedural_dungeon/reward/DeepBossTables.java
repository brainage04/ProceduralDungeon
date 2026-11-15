package com.github.brainage04.procedural_dungeon.reward;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import com.github.brainage04.procedural_dungeon.mixin.LootTableAccessor;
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
import org.jspecify.annotations.Nullable;

/**
 * Boss chests past the built tiers. A boss chest of a deeper job is placed with the job's tier in
 * its key ({@code boss_room/<theme>/tier_8}), and no table is stored under that key, since the
 * tiers have no top: looking it up gives the deepest built tier's table of the same path, whose
 * modifier remakes each relic and Victor's Feast it rolls for the key's tier ({@link
 * DungeonRelics#deepen}). The pools stay the built tier's, so a seed rolls the same stacks into the
 * same slots.
 */
public final class DeepBossTables {
    private static final String BOSS_ROOM = "boss_room/";
    private static final String TIER = "/tier_";

    private DeepBossTables() {}

    /**
     * The key a boss chest placed with {@code key} carries in a job of {@code tier}: the same path
     * at {@code tier} past the built tiers. Any other key, and any tier up to the built tiers,
     * keeps {@code key}.
     */
    public static ResourceKey<LootTable> key(ResourceKey<LootTable> key, int tier) {
        Identifier id = key.identifier();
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
            ReloadableServerRegistries.Holder registries, ResourceKey<LootTable> key) {
        Identifier id = key.identifier();
        String prefix = builtPrefix(id);
        if (prefix == null) {
            return null;
        }
        int tier;
        try {
            tier = Integer.parseInt(id.getPath().substring(prefix.length()));
        } catch (NumberFormatException notATier) {
            return null;
        }
        if (tier <= ProceduralDungeonApi.MAX_BUILT_TIER) {
            return null;
        }
        LootTable built =
                registries.getLootTable(
                        ResourceKey.create(
                                Registries.LOOT_TABLE,
                                ProceduralDungeon.of(
                                        prefix + ProceduralDungeonApi.MAX_BUILT_TIER)));
        if (built == LootTable.EMPTY) {
            return null;
        }
        LootTableAccessor parts = (LootTableAccessor) built;
        return LootTableAccessor.proceduralDungeon$create(
                parts.proceduralDungeon$paramSet(),
                parts.proceduralDungeon$randomSequence(),
                parts.proceduralDungeon$pools(),
                Optional.of(Holder.direct(new Deepen(tier, parts.proceduralDungeon$modifier()))));
    }

    /**
     * The path of a ProceduralDungeon boss key up to and including {@code /tier_}, or null for any
     * other key.
     */
    private static @Nullable String builtPrefix(Identifier id) {
        String path = id.getPath();
        int tier = path.lastIndexOf(TIER);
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
    private record Deepen(int tier, Optional<Holder<LootItemFunction>> inner)
            implements LootItemFunction {
        @Override
        public ItemStack apply(ItemStack stack, LootContext context) {
            ItemStack rolled =
                    inner.map(function -> function.value().apply(stack, context)).orElse(stack);
            return DungeonRelics.deepen(rolled, tier, context.getLevel().registryAccess());
        }

        @Override
        public MapCodec<Deepen> codec() {
            return MapCodec.unit(this);
        }
    }
}

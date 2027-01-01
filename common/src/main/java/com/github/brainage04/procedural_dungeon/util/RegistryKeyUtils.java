package com.github.brainage04.procedural_dungeon.util;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import org.jetbrains.annotations.NotNull;

public enum RegistryKeyUtils {
    ;

    public static @NotNull String getKeyString(
            final @NotNull EnumDungeonTheme theme, final @NotNull EnumDungeonTier tier) {
        return "dungeon/%s/%s/tier_%s"
                .formatted(
                        theme.dimension.identifier().getPath(),
                        theme.getSerializedName(),
                        tier.tier);
    }

    public static <T> @NotNull ResourceKey<T> create(
            final @NotNull ResourceKey<Registry<T>> registry, final @NotNull String name) {
        return ResourceKey.create(registry, ProceduralDungeon.of(name));
    }
}

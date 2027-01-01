package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

public enum DungeonJigsawPoolReplacements {
    ;

    private static final @NotNull String DUNGEON_PREFIX = "dungeon/";
    private static final @NotNull String START_POOL = "dungeon/start";
    private static final @NotNull String SHAFT_START_POOL = "dungeon/shaft_start";
    private static final @NotNull String HALLWAY_PREFIX = "dungeon/hallway";

    private static final @NotNull List<Identifier> BASE_POOLS =
            List.of(
                    ProceduralDungeon.of(START_POOL),
                    ProceduralDungeon.of(SHAFT_START_POOL),
                    ProceduralDungeon.of("dungeon/hallway"),
                    ProceduralDungeon.of("dungeon/hallway/end"),
                    ProceduralDungeon.of("dungeon/hallway/loot"),
                    ProceduralDungeon.of("dungeon/hallway/room"),
                    ProceduralDungeon.of("dungeon/hallway/trap"));

    public static @NotNull Map<Identifier, Identifier> create(
            final @NotNull String key, final @NotNull EnumDungeonTier tier) {
        return BASE_POOLS.stream()
                .collect(
                        Collectors.toUnmodifiableMap(
                                pool -> pool,
                                pool ->
                                        getReplacement(
                                                pool, ProceduralDungeon.of(key), tier.tier)));
    }

    static @NotNull Identifier getReplacement(
            final @NotNull Identifier pool,
            final @NotNull Identifier variant,
            final int spawnerTier) {
        if (!pool.getNamespace().equals(ProceduralDungeon.MOD_ID)) {
            return pool;
        }

        final String path = pool.getPath();
        if (path.equals(START_POOL) || path.equals(SHAFT_START_POOL)) {
            return Identifier.fromNamespaceAndPath(
                    variant.getNamespace(),
                    "%s/%s".formatted(variant.getPath(), path.substring(DUNGEON_PREFIX.length())));
        }

        if (path.equals(HALLWAY_PREFIX) || path.startsWith(HALLWAY_PREFIX + "/")) {
            return Identifier.fromNamespaceAndPath(
                    variant.getNamespace(),
                    "%s/%s".formatted(variant.getPath(), path.substring(DUNGEON_PREFIX.length())));
        }

        return pool;
    }
}

package com.github.brainage04.procedural_dungeon.api;

import org.jetbrains.annotations.NotNull;

public record DungeonRequest(
        @NotNull String theme, int tier, int depth, long seed, boolean surfaceEntrance, int rooms) {
    public DungeonRequest(
            final @NotNull String theme,
            final int tier,
            final int depth,
            final long seed,
            final boolean surfaceEntrance) {
        this(theme, tier, depth, seed, surfaceEntrance, 0);
    }
}

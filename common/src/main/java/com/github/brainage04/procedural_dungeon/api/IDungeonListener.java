package com.github.brainage04.procedural_dungeon.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface IDungeonListener {
    default void progressed(@NotNull IDungeonHandle dungeon, int placedPieces, int totalPieces) {}

    default void completed(@NotNull IDungeonHandle dungeon) {}

    default void failed(@NotNull IDungeonHandle dungeon, @NotNull String reason) {}

    default void cancelled(@NotNull IDungeonHandle dungeon) {}

    default void guardianSpawned(
            @NotNull IDungeonHandle dungeon, @NotNull Mob guardian, boolean boss) {}

    default void guardianKilled(
            @NotNull IDungeonHandle dungeon,
            @NotNull Mob guardian,
            @Nullable ServerPlayer killer,
            boolean boss) {}

    default void unlocked(
            @NotNull IDungeonHandle dungeon,
            @NotNull ServerPlayer player,
            @NotNull String key,
            @NotNull BlockPos pos) {}

    default void puzzleSolved(@NotNull IDungeonHandle dungeon, @NotNull BlockPos chest) {}

    default void keyDestroyed(@NotNull IDungeonHandle dungeon, @NotNull String key) {}
}

package com.github.brainage04.procedural_dungeon.api;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.NotNull;

public interface IDungeonHandle {
    @NotNull
    UUID id();

    @NotNull
    ServerLevel level();

    @NotNull
    BoundingBox bounds();

    @NotNull
    BlockPos startSpawn();

    @NotNull
    BoundingBox startRoom();

    @NotNull
    Optional<BlockPos> bossDoor();

    int placedPieces();

    int totalPieces();

    @NotNull
    EnumDungeonState state();

    @NotNull
    Optional<String> failure();

    default boolean complete() {
        return this.state() == EnumDungeonState.COMPLETE;
    }

    default boolean isBreakable(@NotNull BlockPos pos) {
        return false;
    }

    default boolean blocksBuilding(@NotNull BlockPos pos) {
        return true;
    }

    default void forgetBreakable(@NotNull BlockPos pos) {}

    long advance(long budgetNanos);

    void cancel();
}

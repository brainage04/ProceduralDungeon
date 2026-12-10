package com.github.brainage04.procedural_dungeon.api;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.NotNull;

/**
 * One built dungeon. A handle is a view: every call reads the build's current state, so a handle
 * kept across ticks stays accurate. Use {@link ProceduralDungeonApi#handle} to find a persistent
 * build again after a restart. Once {@link ProceduralDungeonApi#forget} or {@link
 * ProceduralDungeonApi#reset} drops the build, every method except {@link #id()} and {@link
 * #level()} throws {@link IllegalStateException}. Server thread only.
 */
public interface IDungeonHandle {
    @NotNull
    UUID id();

    @NotNull
    ServerLevel level();

    /** World coordinates of every block the dungeon occupies. */
    @NotNull
    BoundingBox bounds();

    /**
     * Where a player can stand in the start room (or at the bottom of the entrance shaft): the
     * lowest floor block in the start piece's middle column with two blocks of air above it, once
     * the build is complete. Before that, the middle of the start piece.
     */
    @NotNull
    BlockPos startSpawn();

    /** The start piece's box: the entrance room the party arrives in. */
    @NotNull
    BoundingBox startRoom();

    /** Lower half of the boss room's door, which the boss key unlocks. */
    @NotNull
    Optional<BlockPos> bossDoor();

    int placedPieces();

    int totalPieces();

    @NotNull
    EnumDungeonState state();

    /** The piece and cause when {@link #state()} is {@link EnumDungeonState#FAILED}. */
    @NotNull
    Optional<String> failure();

    /** Whether {@link #state()} is {@link EnumDungeonState#COMPLETE}. */
    default boolean complete() {
        return this.state() == EnumDungeonState.COMPLETE;
    }

    /**
     * Whether a player may break the block at {@code pos}: one of the dungeon's obstacles, cobwebs,
     * spawners, free-standing functional blocks (workstations, containers, beds) or the decoration
     * a room is furnished with (its bookshelves, a loot room's mineral pile, its lanterns, and the
     * campfire and cauldron of a surface entrance), never a wall, floor, ceiling, door, puzzle
     * mechanism, locked container or boss-room block. Answers false for a build read back after a
     * restart, whose records are not saved.
     */
    default boolean isBreakable(@NotNull BlockPos pos) {
        return false;
    }

    /**
     * Whether players must not place a block at {@code pos}: any block the dungeon placed, a
     * doorway cell on either side of a door, or a puzzle room's interior.
     */
    default boolean blocksBuilding(@NotNull BlockPos pos) {
        return true;
    }

    /**
     * Forgets that {@code pos} held one of the dungeon's obstacles, once its block has been broken.
     * Without this a block a game later puts into the empty cell would still answer {@link
     * #isBreakable}. Records of a forgotten or reloaded build are empty, so the call does nothing.
     */
    default void forgetBreakable(@NotNull BlockPos pos) {}

    /**
     * Places pieces until {@code budgetNanos} is spent or no piece is ready (its chunks still
     * load). Only for builds with {@link BuildOptions#callerDrivesBudget()}; others are advanced by
     * Procedural Dungeon's own tick and return 0 here.
     *
     * @return nanoseconds used
     */
    long advance(long budgetNanos);

    /**
     * Stops placing and releases this build's chunk tickets. Placed blocks, locks and guardians
     * stay; use {@link ProceduralDungeonApi#forget} to drop the records too.
     */
    void cancel();
}

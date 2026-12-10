package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.lock.DungeonLockPlan;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.NotNull;

public record StagedDungeonLayout(
        @NotNull ChunkPos startChunk,
        @NotNull BlockPos locator,
        @NotNull BoundingBox boundingBox,
        @NotNull List<StagedDungeonPieceSpec> pieces,
        @NotNull DungeonLockPlan lockPlan,
        @NotNull List<Integer> parents) {
    public StagedDungeonLayout(
            final @NotNull ChunkPos startChunk,
            final @NotNull BlockPos locator,
            final @NotNull BoundingBox boundingBox,
            final @NotNull List<StagedDungeonPieceSpec> pieces) {
        this(startChunk, locator, boundingBox, pieces, DungeonLockPlan.EMPTY, List.of());
    }

    public @NotNull StagedDungeonLayout moved(final int dx, final int dy, final int dz) {
        final BlockPos movedLocator = this.locator.offset(dx, dy, dz);
        return new StagedDungeonLayout(
                ChunkPos.containing(movedLocator),
                movedLocator,
                this.boundingBox.moved(dx, dy, dz),
                this.pieces.stream().map(piece -> piece.moved(dx, dy, dz)).toList(),
                this.lockPlan.moved(dx, dy, dz),
                this.parents);
    }
}

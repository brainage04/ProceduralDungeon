package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.lock.DungeonLockPlan;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.NotNull;

/**
 * A compiled dungeon. {@code parents} holds, for each piece, the index of the piece it was attached
 * to, or -1 for the root; it is empty for layouts built without the compiler.
 */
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

    /**
     * The same layout moved by the given offset, as the public API builds a plan compiled at a
     * canonical origin. The start chunk follows the locator.
     */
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

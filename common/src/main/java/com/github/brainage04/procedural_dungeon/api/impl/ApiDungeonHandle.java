package com.github.brainage04.procedural_dungeon.api.impl;

import com.github.brainage04.procedural_dungeon.api.EnumDungeonState;
import com.github.brainage04.procedural_dungeon.api.IDungeonHandle;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockManager;
import com.github.brainage04.procedural_dungeon.lock.EnumDungeonKeyType;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonPieceSpec;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.NotNull;

/** A live view of one API build's job record in {@link StagedDungeonGenerationManager}. */
public record ApiDungeonHandle(@NotNull ServerLevel level, @NotNull UUID id)
        implements IDungeonHandle {
    @Override
    public @NotNull BoundingBox bounds() {
        return this.view().bounds();
    }

    @Override
    public @NotNull BoundingBox startRoom() {
        return startPiece(this.layout()).boundingBox();
    }

    @Override
    public @NotNull BlockPos startSpawn() {
        final BoundingBox box = startPiece(this.layout()).boundingBox();
        final BlockPos middle = box.getCenter();
        if (this.state() == EnumDungeonState.COMPLETE) {
            for (int y = box.minY() + 1; y < box.maxY(); y++) {
                final BlockPos feet = new BlockPos(middle.getX(), y, middle.getZ());
                if (this.standable(feet)) {
                    return feet;
                }
            }
        }
        return middle;
    }

    @Override
    public @NotNull Optional<BlockPos> bossDoor() {
        return this.layout().lockPlan().doors().stream()
                .filter(door -> door.lock().equals(Optional.of(EnumDungeonKeyType.BOSS)))
                .map(door -> BlockPos.of(door.pos()))
                .findFirst();
    }

    @Override
    public int placedPieces() {
        return this.view().placedPieces();
    }

    @Override
    public int totalPieces() {
        return this.view().totalPieces();
    }

    @Override
    public @NotNull EnumDungeonState state() {
        return ApiDungeons.state(this.view().state());
    }

    @Override
    public @NotNull Optional<String> failure() {
        return Optional.ofNullable(this.view().failure());
    }

    @Override
    public boolean isBreakable(final @NotNull BlockPos pos) {
        return StagedDungeonGenerationManager.blockRecords(this.level, this.id).isBreakable(pos);
    }

    @Override
    public boolean blocksBuilding(final @NotNull BlockPos pos) {
        // A record that is gone with its job says nothing about the cell: refuse, as the
        // interface's
        // default does, rather than open a forgotten build's whole volume to building.
        if (StagedDungeonGenerationManager.job(this.level, this.id).isEmpty()) {
            return true;
        }
        // A guardian's room stays sealed while it lives, and a puzzle room while its chest is shut:
        // neither may be walled off or bridged around, and its doorway cells are already recorded.
        return StagedDungeonGenerationManager.blockRecords(this.level, this.id).blocksBuilding(pos)
                || DungeonLockManager.isProtectedFrom(this.level, pos, null);
    }

    @Override
    public void forgetBreakable(final @NotNull BlockPos pos) {
        StagedDungeonGenerationManager.blockRecords(this.level, this.id).forget(pos);
    }

    @Override
    public long advance(final long budgetNanos) {
        ApiDungeons.requireServerThread(this.level);
        if (!this.view().options().callerDrivesBudget()) {
            return 0L;
        }
        return StagedDungeonGenerationManager.advance(this.level, this.id, budgetNanos);
    }

    @Override
    public void cancel() {
        ApiDungeons.requireServerThread(this.level);
        StagedDungeonGenerationManager.cancel(this.level, this.id);
    }

    private StagedDungeonGenerationManager.@NotNull JobView view() {
        return StagedDungeonGenerationManager.job(this.level, this.id)
                .orElseThrow(
                        () -> new IllegalStateException("Dungeon " + this.id + " was forgotten"));
    }

    private @NotNull StagedDungeonLayout layout() {
        return StagedDungeonGenerationManager.layout(this.level, this.id)
                .orElseThrow(
                        () -> new IllegalStateException("Dungeon " + this.id + " was forgotten"));
    }

    private static @NotNull StagedDungeonPieceSpec startPiece(
            final @NotNull StagedDungeonLayout layout) {
        return layout.pieces().stream()
                .filter(StagedDungeonPieceSpec::startPiece)
                .findFirst()
                .orElse(layout.pieces().getFirst());
    }

    private boolean standable(final @NotNull BlockPos feet) {
        final BlockPos floor = feet.below();
        return this.level.getBlockState(floor).isFaceSturdy(this.level, floor, Direction.UP)
                && this.level.getBlockState(feet).getCollisionShape(this.level, feet).isEmpty()
                && this.level
                        .getBlockState(feet.above())
                        .getCollisionShape(this.level, feet.above())
                        .isEmpty();
    }
}

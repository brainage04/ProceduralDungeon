package com.github.brainage04.procedural_dungeon.platform.mixin.world.level.block;

import com.github.brainage04.procedural_dungeon.lock.DungeonLockManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.Orientation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DoorBlock.class)
public class DoorBlockMixin {
    @Inject(method = "neighborChanged", at = @At("HEAD"), cancellable = true)
    private void neighborChanged$holdLockedDoor(
            final @NotNull BlockState state,
            final @NotNull Level level,
            final @NotNull BlockPos pos,
            final @NotNull Block source,
            final @Nullable Orientation orientation,
            final boolean moved,
            final @NotNull CallbackInfo ci) {
        if (level instanceof ServerLevel serverLevel
                && DungeonLockManager.isDoorLocked(serverLevel, pos)) {
            ci.cancel();
        }
    }

    @Inject(method = "updateShape", at = @At("RETURN"), cancellable = true)
    private void updateShape$keepLockedDoorStanding(
            final @NotNull BlockState state,
            final @NotNull LevelReader level,
            final @NotNull ScheduledTickAccess ticks,
            final @NotNull BlockPos pos,
            final @NotNull Direction direction,
            final @NotNull BlockPos neighborPos,
            final @NotNull BlockState neighborState,
            final @NotNull RandomSource random,
            final @NotNull CallbackInfoReturnable<BlockState> cir) {
        if (!cir.getReturnValue().is(state.getBlock())
                && level instanceof ServerLevel serverLevel
                && DungeonLockManager.isDoorLocked(serverLevel, pos)) {
            cir.setReturnValue(state);
        }
    }
}

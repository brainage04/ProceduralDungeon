package com.github.brainage04.procedural_dungeon.platform.mixin.world.level.block;

import com.github.brainage04.procedural_dungeon.lock.DungeonLockManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FireBlock.class)
public class FireBlockMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void tick$noFireInProtectedRooms(
            final @NotNull BlockState state,
            final @NotNull ServerLevel level,
            final @NotNull BlockPos pos,
            final @NotNull RandomSource random,
            final @NotNull CallbackInfo ci) {
        if (DungeonLockManager.isInProtectedRoom(level, pos)) {
            level.removeBlock(pos, false);
            ci.cancel();
        }
    }
}

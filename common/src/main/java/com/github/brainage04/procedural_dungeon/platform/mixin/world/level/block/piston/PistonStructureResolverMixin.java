package com.github.brainage04.procedural_dungeon.platform.mixin.world.level.block.piston;

import com.github.brainage04.procedural_dungeon.lock.DungeonLockManager;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A piston outside a protected dungeon room cannot push, pull or break blocks inside it; the room's
 * own pistons (the sluice puzzle's gates) still work.
 */
@Mixin(PistonStructureResolver.class)
public class PistonStructureResolverMixin {
    @Shadow @Final private @NotNull Level level;
    @Shadow @Final private @NotNull BlockPos pistonPos;
    @Shadow @Final private @NotNull Direction pushDirection;
    @Shadow @Final private @NotNull List<BlockPos> toPush;
    @Shadow @Final private @NotNull List<BlockPos> toDestroy;

    @Inject(method = "resolve", at = @At("RETURN"), cancellable = true)
    private void resolve$spareProtectedRooms(final @NotNull CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || !(this.level instanceof ServerLevel serverLevel)) {
            return;
        }
        for (final BlockPos pos : this.toPush) {
            if (DungeonLockManager.isProtectedFrom(serverLevel, pos, this.pistonPos)
                    || DungeonLockManager.isProtectedFrom(
                            serverLevel, pos.relative(this.pushDirection), this.pistonPos)) {
                cir.setReturnValue(false);
                return;
            }
        }
        for (final BlockPos pos : this.toDestroy) {
            if (DungeonLockManager.isProtectedFrom(serverLevel, pos, this.pistonPos)) {
                cir.setReturnValue(false);
                return;
            }
        }
    }
}

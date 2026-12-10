package com.github.brainage04.procedural_dungeon.platform.mixin.gametest.framework;

import com.github.brainage04.procedural_dungeon.GameTestBatching;
import java.util.List;
import net.minecraft.gametest.framework.GameTestBatch;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Replaces the GameTest server's batches with {@link GameTestBatching}'s.
 *
 * <p>Vanilla 26.3 runs up to 50 tests of one environment side by side ({@code
 * GameTestBatchFactory.divideIntoBatches} partitions by its {@code MAX_TESTS_PER_BATCH}) and offers
 * no setting for fewer, and {@code GameTestRunner.runBatch} unforces a batch's chunks only once the
 * whole batch has ended. A batch of 50 dungeon builds kept the server thousands of ticks behind and
 * ran a 2 GiB heap out of memory.
 */
@Mixin(GameTestServer.class)
abstract class GameTestServerBatchesMixin {
    @Inject(method = "evaluateTestsToRun", at = @At("RETURN"), cancellable = true)
    private void evaluateTestsToRun$arrangeBatches(
            final @NotNull MinecraftServer server,
            final @NotNull CallbackInfoReturnable<List<GameTestBatch>> cir) {
        cir.setReturnValue(GameTestBatching.arrange(cir.getReturnValue()));
    }
}

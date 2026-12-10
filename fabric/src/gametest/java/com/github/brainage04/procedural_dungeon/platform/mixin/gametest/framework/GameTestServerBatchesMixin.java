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

// Vanilla runs 50 tests per batch and holds chunks forced until batch end.
@Mixin(GameTestServer.class)
abstract class GameTestServerBatchesMixin {
    @Inject(method = "evaluateTestsToRun", at = @At("RETURN"), cancellable = true)
    private void evaluateTestsToRun$arrangeBatches(
            final @NotNull MinecraftServer server,
            final @NotNull CallbackInfoReturnable<List<GameTestBatch>> cir) {
        cir.setReturnValue(GameTestBatching.arrange(cir.getReturnValue()));
    }
}

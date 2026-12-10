package com.github.brainage04.procedural_dungeon.platform.mixin.server;

import com.github.brainage04.procedural_dungeon.GameTestExit;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ends a finished GameTest run before the server saves its world ({@link GameTestExit}). */
@Mixin(MinecraftServer.class)
abstract class GameTestServerExitMixin {
    @Inject(method = "stopServer", at = @At("HEAD"))
    private void stopServer$exitWithoutSaving(final @NotNull CallbackInfo ci) {
        GameTestExit.haltIfTestsDone((MinecraftServer) (Object) this);
    }
}

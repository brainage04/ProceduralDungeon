package com.github.brainage04.procedural_dungeon.mixin.gametest;

import com.github.brainage04.procedural_dungeon.GameTestExit;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ends a finished GameTest run before the server saves its world ({@link GameTestExit}). */
@Mixin(MinecraftServer.class)
abstract class GameTestServerExitMixin {
    @Inject(method = "stopServer", at = @At("HEAD"))
    private void proceduralDungeon$exitWithoutSaving(final CallbackInfo ci) {
        GameTestExit.haltIfTestsDone((MinecraftServer) (Object) this);
    }
}

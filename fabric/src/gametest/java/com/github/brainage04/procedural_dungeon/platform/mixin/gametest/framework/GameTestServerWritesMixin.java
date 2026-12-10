package com.github.brainage04.procedural_dungeon.platform.mixin.gametest.framework;

import net.minecraft.gametest.framework.GameTestServer;
import org.spongepowered.asm.mixin.Mixin;

// GameTestServer defaults to DSYNC writes, stalling shutdown by 11-18 min.
@Mixin(GameTestServer.class)
abstract class GameTestServerWritesMixin {
    public boolean forceSynchronousWrites() {
        return false;
    }
}

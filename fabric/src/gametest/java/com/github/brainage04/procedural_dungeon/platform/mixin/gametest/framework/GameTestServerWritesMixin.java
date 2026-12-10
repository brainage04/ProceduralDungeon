package com.github.brainage04.procedural_dungeon.platform.mixin.gametest.framework;

import net.minecraft.gametest.framework.GameTestServer;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Lets the GameTest server write region files without {@code DSYNC}.
 *
 * <p>{@code MinecraftServer.forceSynchronousWrites} is {@code true} and 26.3's {@code
 * GameTestServer} does not override it (the dedicated and integrated servers read it from {@code
 * sync-chunk-writes} and the client's {@code syncChunkWrites}), so every chunk the tests' dungeon
 * builds generate is written with {@code StandardOpenOption.DSYNC} ({@code RegionFile}'s
 * constructor). The test world is deleted before each run, and a save and reload inside the same
 * JVM reads the same bytes either way: syncing only guards against losing the machine. Synced, the
 * chunk writes queued by the end of a full run kept the server saving for 11 to 18 minutes after
 * the last test.
 */
@Mixin(GameTestServer.class)
abstract class GameTestServerWritesMixin {
    public boolean forceSynchronousWrites() {
        return false;
    }
}

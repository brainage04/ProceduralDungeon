package com.github.brainage04.procedural_dungeon.neoforge;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import java.lang.reflect.Field;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.storage.IOWorker;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Lets the NeoForge GameTest server write chunk region files without {@code DSYNC}, as the Fabric
 * GameTest mod's {@code GameTestServerWritesMixin} does.
 *
 * <p>{@code MinecraftServer.forceSynchronousWrites} is {@code true} and 26.3's {@code
 * GameTestServer} does not override it, so every chunk the dungeon builds generate was written with
 * {@code DSYNC}. The synced writes fell so far behind that at shutdown the chunk IO worker's queue
 * held 3.0 GB and the chunk map 2.3 GB of a 6 GB heap (heap dump of the hung run, 10 Nov 2026), and
 * the server spent the rest of its life in full collections. The test world is deleted before each
 * run: syncing only guards against losing the machine.
 *
 * <p>NeoForge reads mixin configs only from the release jar's {@code neoforge.mods.toml}, which
 * cannot name one that exists only in the GameTest source set, so this clears the flag the chunk
 * storage was built with ({@code RegionFileStorage.sync}) once the levels exist ({@code
 * ServerStartingEvent} follows {@code loadLevel} in {@code GameTestServer.initServer}) and before
 * the first test. Region files the storage opens from then on are opened without {@code DSYNC}.
 */
@EventBusSubscriber(modid = ProceduralDungeon.MOD_ID)
public enum NeoForgeGameTestChunkWrites {
    ;

    @SubscribeEvent
    public static void serverStarting(final @NotNull ServerStartingEvent event) {
        if (!(event.getServer() instanceof GameTestServer)) {
            return;
        }
        try {
            final Field worker = SimpleRegionStorage.class.getDeclaredField("worker");
            final Field storage = IOWorker.class.getDeclaredField("storage");
            final Field sync = RegionFileStorage.class.getDeclaredField("sync");
            worker.setAccessible(true);
            storage.setAccessible(true);
            sync.setAccessible(true);
            for (final ServerLevel level : event.getServer().getAllLevels()) {
                sync.setBoolean(storage.get(worker.get(level.getChunkSource().chunkMap)), false);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot turn off synced chunk writes", e);
        }
    }
}

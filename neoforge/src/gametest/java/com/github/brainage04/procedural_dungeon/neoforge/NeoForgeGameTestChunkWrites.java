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

// Turns off RegionFileStorage DSYNC on GameTestServer to prevent 11-18 min stalls.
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

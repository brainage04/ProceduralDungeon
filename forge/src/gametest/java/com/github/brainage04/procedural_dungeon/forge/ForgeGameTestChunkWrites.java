package com.github.brainage04.procedural_dungeon.forge;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import java.lang.reflect.Field;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.storage.IOWorker;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;

// Turns off RegionFileStorage DSYNC on GameTestServer to prevent 11-18 min stalls.
@Mod.EventBusSubscriber(modid = ProceduralDungeon.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public enum ForgeGameTestChunkWrites {
    ;

    @SubscribeEvent
    public static void serverStarting(final @NotNull ServerStartingEvent event) {
        disableSyncWrites(event.getServer());
    }

    @SubscribeEvent
    public static void serverStarted(final @NotNull ServerStartedEvent event) {
        disableSyncWrites(event.getServer());
    }

    private static void disableSyncWrites(final @NotNull MinecraftServer server) {
        if (!(server instanceof GameTestServer)) {
            return;
        }
        try {
            final Field worker = SimpleRegionStorage.class.getDeclaredField("worker");
            final Field storage = IOWorker.class.getDeclaredField("storage");
            final Field sync = RegionFileStorage.class.getDeclaredField("sync");
            worker.setAccessible(true);
            storage.setAccessible(true);
            sync.setAccessible(true);
            for (final ServerLevel level : server.getAllLevels()) {
                sync.setBoolean(storage.get(worker.get(level.getChunkSource().chunkMap)), false);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot turn off synced chunk writes", e);
        }
    }
}

package com.github.brainage04.procedural_dungeon;

import java.lang.reflect.Field;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.gametest.framework.MultipleTestTracker;
import net.minecraft.server.MinecraftServer;
import org.apache.logging.log4j.LogManager;
import org.jetbrains.annotations.NotNull;

public enum GameTestExit {
    ;

    public static void haltIfTestsDone(final @NotNull MinecraftServer server) {
        if (!(server instanceof GameTestServer)) {
            return;
        }
        final MultipleTestTracker tracker;
        try {
            final Field field = GameTestServer.class.getDeclaredField("testTracker");
            field.setAccessible(true);
            tracker = (MultipleTestTracker) field.get(server);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot read the GameTest tracker", e);
        }
        if (tracker == null || !tracker.isDone()) {
            return;
        }
        final int failed = tracker.getFailedRequiredCount();
        ProceduralDungeon.LOGGER.info(
                "GameTest server: every test has run; exiting with {} without saving the test world",
                failed);
        LogManager.shutdown();
        Runtime.getRuntime().halt(failed);
    }
}

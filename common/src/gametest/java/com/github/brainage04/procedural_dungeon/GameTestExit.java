package com.github.brainage04.procedural_dungeon;

import java.lang.reflect.Field;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.gametest.framework.MultipleTestTracker;
import net.minecraft.server.MinecraftServer;
import org.apache.logging.log4j.LogManager;
import org.jetbrains.annotations.NotNull;

/**
 * Ends a GameTest server whose tests have all run without saving its world (docs/DEVELOPMENT.md,
 * "Test tiers").
 *
 * <p>Vanilla 26.3's {@code GameTestServer} writes its report and summary, stops the loop, saves
 * every loaded chunk, then exits with the number of failed required tests ({@code
 * GameTestServer.java:256-258,309-312}). The test world is deleted before the next run, so the save
 * checks nothing: an exception while saving is only logged and the exit code stays the same ({@code
 * MinecraftServer.java:775-777}). Saving every loaded chunk took minutes and once ran a 6 GiB
 * NeoForge heap out. This exits with the same code at the point the save would begin.
 */
public enum GameTestExit {
    ;

    /**
     * Called as the server starts to stop; does nothing unless it is a GameTest server whose tests
     * are done.
     */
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

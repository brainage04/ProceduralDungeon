package com.github.brainage04.procedural_dungeon.lock;

import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.NotNull;

/**
 * Watches every puzzle reward chest that a room's mechanism still holds shut, and starts the
 * fanfare of a room that has no submit button the moment its mechanism powers the chest: the solve,
 * not the opening of the chest. A room with a submit button plays its fanfare when its answer is
 * submitted ({@link DungeonLockManager#acceptSubmission}), so a right answer nobody has handed in
 * is silent.
 *
 * <p>The check is the room's own rule, {@link DungeonPuzzleRooms#isSolvedIfLoaded}: one reading of
 * the mechanism's repeater per locked chest per tick, and only of the chunks already loaded. A
 * mechanism cell in an unloaded chunk reads as unsolved and is never loaded to read it: the check
 * runs every tick, so a loading read of a cell across a chunk edge would hold that chunk loaded for
 * ever. Nothing is saved: a chest first seen already solved (the server restarted between the solve
 * and the chest's opening) plays nothing, and a room whose mechanism is released and solved again
 * plays nothing the second time, so one solve is one fanfare. A chest's memory goes with its lock
 * when the chest opens.
 */
final class PuzzleSolveWatcher {
    /** What each level's live checks remember, by chest position; dropped when the level stops. */
    private static final @NotNull Map<ServerLevel, Long2ObjectMap<Watch>> WATCHES =
            new IdentityHashMap<>();

    private PuzzleSolveWatcher() {}

    /** Checks every locked puzzle chest of every level for a solve that has just happened. */
    static void tick(final @NotNull MinecraftServer server) {
        for (final ServerLevel level : server.getAllLevels()) {
            watchLevel(level);
        }
    }

    /** Drops every level's memory; the next solve is found from the world again. */
    static void clear() {
        WATCHES.clear();
    }

    private static void watchLevel(final @NotNull ServerLevel level) {
        final DungeonLockSaveData data = DungeonLockManager.existingData(level);
        if (data == null || !data.hasPuzzleChests()) {
            WATCHES.remove(level);
            return;
        }
        final Long2ObjectMap<Watch> watches =
                WATCHES.computeIfAbsent(level, ignored -> new Long2ObjectOpenHashMap<>());
        data.forEachPuzzleChest(pos -> watch(level, data, watches, pos));
        watches.keySet().removeIf(pos -> !data.isPuzzleLocked(pos));
    }

    private static void watch(
            final @NotNull ServerLevel level,
            final @NotNull DungeonLockSaveData data,
            final @NotNull Long2ObjectMap<Watch> watches,
            final long pos) {
        final BlockPos chest = BlockPos.of(pos);
        if (!level.isLoaded(chest)) {
            return;
        }
        final boolean solved = DungeonPuzzleRooms.isSolvedIfLoaded(level, chest);
        final Watch watch = watches.get(pos);
        if (watch == null) {
            // A chest already solved when it is first seen was solved before anyone was watching.
            watches.put(pos, new Watch(solved, solved));
            return;
        }
        if (solved && !watch.solved && !watch.announced) {
            watch.announced = true;
            if (!DungeonLockManager.awaitsSubmission(level, data, chest)) {
                data.puzzleRoomBox(pos)
                        .ifPresent(room -> PuzzleSolveFanfare.play(level, room, chest));
            }
        }
        watch.solved = solved;
    }

    /** What the watcher remembers about one locked puzzle chest. */
    private static final class Watch {
        /** Whether the mechanism powered the chest the last time it was read. */
        private boolean solved;

        /** Whether that solve has already been answered with its fanfare. */
        private boolean announced;

        private Watch(final boolean solved, final boolean announced) {
            this.solved = solved;
            this.announced = announced;
        }
    }
}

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

final class PuzzleSolveWatcher {
    private static final @NotNull Map<ServerLevel, Long2ObjectMap<Watch>> WATCHES =
            new IdentityHashMap<>();

    private PuzzleSolveWatcher() {}

    static void tick(final @NotNull MinecraftServer server) {
        for (final ServerLevel level : server.getAllLevels()) {
            watchLevel(level);
        }
    }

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

    private static final class Watch {
        private boolean solved;

        private boolean announced;

        private Watch(final boolean solved, final boolean announced) {
            this.solved = solved;
            this.announced = announced;
        }
    }
}

package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.lock.DungeonLockManager;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockPlan;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager.EnumJobState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/**
 * Consistency check of staged jobs after a crash: every (piece, chunk) part before the cursor has
 * its marker, no PD-spawned entity exists twice, and every planned lock matches a closed, locked
 * door. Loads chunks synchronously, so it is a development and soak-test tool.
 */
public final class StagedDungeonVerifier {
    private StagedDungeonVerifier() {}

    public static List<Report> verifyAll(final ServerLevel level) {
        final StagedDungeonSaveData data = StagedDungeonGenerationManager.existingData(level);
        if (data == null) {
            return List.of();
        }
        final List<Report> reports = new ArrayList<>();
        for (StagedDungeonJob job : List.copyOf(data.jobList())) {
            reports.add(verify(level, job));
        }
        return reports;
    }

    static Report verify(final ServerLevel level, final StagedDungeonJob job) {
        final int placedPieces =
                job.state() == EnumJobState.COMPLETE ? job.pieces.size() : job.cursor();
        int checkedParts = 0;
        int missingMarkers = 0;
        for (int index = 0; index < placedPieces; index++) {
            final BoundingBox box = job.pieces.get(index).boundingBox();
            for (int chunkX = SectionPos.blockToSectionCoord(box.minX());
                    chunkX <= SectionPos.blockToSectionCoord(box.maxX());
                    chunkX++) {
                for (int chunkZ = SectionPos.blockToSectionCoord(box.minZ());
                        chunkZ <= SectionPos.blockToSectionCoord(box.maxZ());
                        chunkZ++) {
                    final LevelChunk chunk = level.getChunk(chunkX, chunkZ);
                    checkedParts++;
                    if (!DungeonChunkLedger.isPlaced(chunk, job.id, index)) {
                        missingMarkers++;
                    }
                }
            }
        }

        final String jobTag = StagedPlacementContext.JOB_TAG + job.id;
        final Map<String, Integer> spawns = new HashMap<>();
        for (Entity entity :
                level.getEntities(
                        (Entity) null,
                        AABB.of(job.bounds),
                        candidate -> candidate.entityTags().contains(jobTag))) {
            final String key =
                    entity.entityTags().stream()
                            .filter(
                                    tag ->
                                            tag.startsWith(StagedPlacementContext.PIECE_TAG)
                                                    || tag.startsWith(
                                                            StagedPlacementContext.MARKER_TAG))
                            .sorted()
                            .toList()
                            .toString();
            spawns.merge(key, 1, Integer::sum);
        }
        final int duplicateEntities = spawns.values().stream().mapToInt(count -> count - 1).sum();

        int lockMismatches = 0;
        for (DungeonLockPlan.Door door : job.lockPlan.doors()) {
            if (door.lock().isEmpty()
                    || !placedBefore(job, BlockPos.of(door.pos()), placedPieces)) {
                continue;
            }
            final BlockPos pos = BlockPos.of(door.pos());
            final BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof DoorBlock)
                    || state.getValue(DoorBlock.OPEN)
                    || !DungeonLockManager.isDoorLocked(level, pos)) {
                lockMismatches++;
            }
        }

        return new Report(
                job.id,
                job.state(),
                placedPieces,
                checkedParts,
                missingMarkers,
                job.skippedParts(),
                spawns.size(),
                duplicateEntities,
                lockMismatches);
    }

    private static boolean placedBefore(
            final StagedDungeonJob job, final BlockPos pos, final int placedPieces) {
        for (int index = 0; index < placedPieces; index++) {
            if (job.pieces.get(index).boundingBox().isInside(pos)) {
                return true;
            }
        }
        return false;
    }

    /**
     * @param missingMarkers parts before the cursor without a marker (players' chunks the job
     *     skipped count here too)
     * @param spawnedEntities distinct (piece, marker) entities found
     */
    public record Report(
            UUID job,
            EnumJobState state,
            int placedPieces,
            int checkedParts,
            int missingMarkers,
            int skippedParts,
            int spawnedEntities,
            int duplicateEntities,
            int lockMismatches) {
        public boolean ok() {
            return this.missingMarkers <= this.skippedParts
                    && this.duplicateEntities == 0
                    && this.lockMismatches == 0;
        }

        @Override
        public String toString() {
            return "%s %s %s: %d pieces, %d parts, %d missing markers (%d skipped), %d entities, %d duplicates, %d lock mismatches"
                    .formatted(
                            this.ok() ? "OK" : "FAIL",
                            this.job,
                            this.state,
                            this.placedPieces,
                            this.checkedParts,
                            this.missingMarkers,
                            this.skippedParts,
                            this.spawnedEntities,
                            this.duplicateEntities,
                            this.lockMismatches);
        }
    }
}

package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockPlan;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.TimeUtil;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class StagedDungeonGenerationManager {
    private static final long MIN_BUDGET_NANOS = 2_000_000L;
    private static final long MAX_BUDGET_NANOS = 20_000_000L;
    static final int MAX_ACTIVE_JOBS_PER_LEVEL = 4;
    private static final int TICK_AVERAGE_WINDOW = SharedConstants.TICKS_PER_SECOND;
    private static final long @NotNull [] TICK_TIMES = new long[TICK_AVERAGE_WINDOW];
    private static int tickTimeIndex;
    private static int tickTimeCount;
    private static long tickTimeTotal;
    private static long serverTickStartNanos;
    private static int levelCursor;
    private static final @NotNull List<ServerLevel> ACTIVE_LEVELS = new ArrayList<>();
    private static @NotNull IStagedJobListener listener = new IStagedJobListener() {};
    private static @NotNull LongSupplier nanoClock = System::nanoTime;
    private static long budgetOverrideNanos = -1L;

    private StagedDungeonGenerationManager() {}

    public static void beginServerTick() {
        serverTickStartNanos = nanoClock.getAsLong();
    }

    public static void resetSession() {
        resetTickWindow();
        levelCursor = 0;
        ACTIVE_LEVELS.clear();
        DungeonChunkTickets.clear();
    }

    public static void resetTickWindow() {
        tickTimeIndex = 0;
        tickTimeCount = 0;
        tickTimeTotal = 0L;
        Arrays.fill(TICK_TIMES, 0L);
        serverTickStartNanos = 0L;
    }

    public static void serverStopping(final @NotNull MinecraftServer server) {
        for (final ServerLevel level : server.getAllLevels()) {
            final StagedDungeonSaveData data = existingData(level);
            if (data != null) {
                data.markStopping();
            }
        }
        resetSession();
    }

    public static void setListener(final @Nullable IStagedJobListener jobListener) {
        listener = jobListener == null ? new IStagedJobListener() {} : jobListener;
    }

    public static void setNanoClock(final @Nullable LongSupplier clock) {
        nanoClock = clock == null ? System::nanoTime : clock;
    }

    public static void setBudgetOverride(final long nanos) {
        budgetOverrideNanos = nanos;
    }

    public static @NotNull EnqueueResult enqueue(
            final @NotNull ServerLevel level,
            final @NotNull ChunkPos startChunk,
            final @NotNull List<StagedDungeonPieceSpec> pieces,
            final @NotNull LiquidSettings liquidSettings) {
        return enqueue(level, startChunk, pieces, liquidSettings, DungeonLockPlan.EMPTY);
    }

    public static @NotNull EnqueueResult enqueue(
            final @NotNull ServerLevel level,
            final @NotNull ChunkPos startChunk,
            final @NotNull List<StagedDungeonPieceSpec> pieces,
            final @NotNull LiquidSettings liquidSettings,
            final @NotNull DungeonLockPlan lockPlan) {
        return enqueue(
                level,
                startChunk,
                pieces,
                liquidSettings,
                lockPlan,
                false,
                false,
                JobOptions.DEFAULT);
    }

    public static @NotNull EnqueueResult enqueue(
            final @NotNull ServerLevel level,
            final @NotNull StagedDungeonLayout layout,
            final @NotNull LiquidSettings liquidSettings,
            final @NotNull JobOptions options) {
        return enqueue(
                level,
                layout.startChunk(),
                layout.pieces(),
                liquidSettings,
                layout.lockPlan(),
                false,
                true,
                options);
    }

    public static void enqueueFromWorldgenMarker(
            final @NotNull ServerLevel level,
            final @NotNull ChunkPos startChunk,
            final @NotNull List<StagedDungeonPieceSpec> pieces,
            final @NotNull LiquidSettings liquidSettings,
            final @NotNull DungeonLockPlan lockPlan) {
        enqueue(
                level,
                startChunk,
                pieces,
                liquidSettings,
                lockPlan,
                true,
                false,
                JobOptions.DEFAULT);
    }

    private static @NotNull EnqueueResult enqueue(
            final @NotNull ServerLevel level,
            final @NotNull ChunkPos startChunk,
            final @NotNull List<StagedDungeonPieceSpec> pieces,
            final @NotNull LiquidSettings liquidSettings,
            final @NotNull DungeonLockPlan lockPlan,
            final boolean tracked,
            final boolean retain,
            final @NotNull JobOptions options) {
        if (pieces.isEmpty()) {
            return EnqueueResult.rejected("the layout has no pieces");
        }
        final StagedDungeonSaveData existing = existingData(level);
        if (tracked && existing != null) {
            if (existing.isComplete(startChunk.pack())) {
                return EnqueueResult.rejected("this natural dungeon is already built");
            }
            for (final StagedDungeonJob job : existing.jobList()) {
                if (job.tracked && job.startChunk.equals(startChunk)) {
                    return EnqueueResult.rejected("this natural dungeon is already queued");
                }
            }
        }

        final StagedDungeonSaveData data =
                level.getDataStorage().computeIfAbsent(StagedDungeonSaveData.TYPE);
        final StagedDungeonJob job =
                new StagedDungeonJob(
                        UUID.randomUUID(),
                        startChunk,
                        pieces,
                        liquidSettings,
                        lockPlan,
                        tracked,
                        retain,
                        options);
        data.jobs().put(job.id, job);
        data.jobChanged(job);
        if (options.persistent()) {
            level.getDataStorage().scheduleSave().join();
        }
        return EnqueueResult.accepted(job.id);
    }

    public static @NotNull Status status(final @NotNull ServerLevel level) {
        final StagedDungeonSaveData data = existingData(level);
        if (data == null) {
            return Status.EMPTY;
        }
        int running = 0;
        int failed = data.unreadableJobs().size();
        int pendingPieces = 0;
        for (final StagedDungeonJob job : data.jobList()) {
            if (job.state() == EnumJobState.RUNNING) {
                running++;
                pendingPieces += job.remainingPieces();
            } else if (job.state() == EnumJobState.FAILED) {
                failed++;
            }
        }
        return new Status(running, pendingPieces, failed);
    }

    public static @NotNull Optional<JobView> job(
            final @NotNull ServerLevel level, final @NotNull UUID id) {
        final StagedDungeonSaveData data = existingData(level);
        final StagedDungeonJob job = data == null ? null : data.jobs().get(id);
        return job == null ? Optional.empty() : Optional.of(job.view());
    }

    public static @NotNull List<JobView> jobs(final @NotNull ServerLevel level) {
        final StagedDungeonSaveData data = existingData(level);
        return data == null
                ? List.of()
                : data.jobList().stream().map(StagedDungeonJob::view).toList();
    }

    public static @NotNull DungeonBlockRecords blockRecords(
            final @NotNull ServerLevel level, final @NotNull UUID id) {
        final StagedDungeonSaveData data = existingData(level);
        final StagedDungeonJob job = data == null ? null : data.jobs().get(id);
        return job == null ? DungeonBlockRecords.EMPTY : job.blockRecords();
    }

    public static @NotNull Tag snapshot(final @NotNull ServerLevel level, final @NotNull UUID id) {
        final StagedDungeonSaveData data = existingData(level);
        final StagedDungeonJob job = data == null ? null : data.jobs().get(id);
        if (job == null) {
            throw new IllegalArgumentException("No staged job " + id);
        }
        return StagedDungeonJob.CODEC
                .encodeStart(
                        level.registryAccess().createSerializationContext(NbtOps.INSTANCE), job)
                .getOrThrow();
    }

    public static void restore(
            final @NotNull ServerLevel level,
            final @NotNull Tag record,
            final boolean cleanShutdown) {
        final StagedDungeonJob job =
                StagedDungeonJob.CODEC
                        .parse(
                                level.registryAccess().createSerializationContext(NbtOps.INSTANCE),
                                record)
                        .getOrThrow();
        final StagedDungeonSaveData data =
                level.getDataStorage().computeIfAbsent(StagedDungeonSaveData.TYPE);
        final StagedDungeonJob previous = data.jobs().put(job.id, job);
        if (previous != null) {
            previous.releaseTickets(level);
        }
        if (!cleanShutdown) {
            job.rewindForUncleanShutdown();
        }
        data.setDirty();
    }

    public static @NotNull Optional<StagedDungeonLayout> layout(
            final @NotNull ServerLevel level, final @NotNull UUID id) {
        final StagedDungeonSaveData data = existingData(level);
        final StagedDungeonJob job = data == null ? null : data.jobs().get(id);
        if (job == null) {
            return Optional.empty();
        }
        final BlockPos locator =
                job.pieces.stream()
                        .filter(StagedDungeonPieceSpec::startPiece)
                        .findFirst()
                        .orElse(job.pieces.getFirst())
                        .position();
        return Optional.of(
                new StagedDungeonLayout(
                        job.startChunk, locator, job.bounds, job.pieces, job.lockPlan, List.of()));
    }

    public static int heldChunks(final @NotNull ServerLevel level, final @NotNull UUID id) {
        final StagedDungeonSaveData data = existingData(level);
        final StagedDungeonJob job = data == null ? null : data.jobs().get(id);
        return job == null ? 0 : job.heldChunks().size();
    }

    public static @NotNull List<String> unreadableJobs(final @NotNull ServerLevel level) {
        final StagedDungeonSaveData data = existingData(level);
        return data == null
                ? List.of()
                : data.unreadableJobs().stream()
                        .map(StagedDungeonSaveData.UnreadableJob::error)
                        .toList();
    }

    public static boolean cancel(final @NotNull ServerLevel level, final @NotNull UUID id) {
        final StagedDungeonSaveData data = existingData(level);
        final StagedDungeonJob job = data == null ? null : data.jobs().get(id);
        if (job == null || job.state() != EnumJobState.RUNNING) {
            return false;
        }
        job.cancel(level);
        return true;
    }

    public static boolean retry(final @NotNull ServerLevel level, final @NotNull UUID id) {
        final StagedDungeonSaveData data = existingData(level);
        final StagedDungeonJob job = data == null ? null : data.jobs().get(id);
        if (job == null || !job.retry()) {
            return false;
        }
        data.jobChanged(job);
        return true;
    }

    public static long advance(
            final @NotNull ServerLevel level, final @NotNull UUID id, final long budgetNanos) {
        final long start = nanoClock.getAsLong();
        final StagedDungeonSaveData data = existingData(level);
        final StagedDungeonJob job = data == null ? null : data.jobs().get(id);
        if (job == null || !job.options.callerDrivesBudget()) {
            return 0L;
        }
        final long deadline = start + budgetNanos;
        while (nanoClock.getAsLong() < deadline) {
            final StagedDungeonJob.EnumStepResult result = job.step(level);
            if (result != StagedDungeonJob.EnumStepResult.IDLE) {
                data.jobChanged(job);
            }
            if (result != StagedDungeonJob.EnumStepResult.PLACED) {
                break;
            }
        }
        return nanoClock.getAsLong() - start;
    }

    public static int forget(final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        final StagedDungeonSaveData data = existingData(level);
        if (data == null) {
            return 0;
        }
        final List<StagedDungeonJob> dropped = new ArrayList<>();
        for (Iterator<StagedDungeonJob> iterator = data.jobList().iterator();
                iterator.hasNext(); ) {
            final StagedDungeonJob job = iterator.next();
            if (job.bounds.intersects(box)) {
                job.releaseTickets(level);
                iterator.remove();
                dropped.add(job);
            }
        }
        if (dropped.isEmpty()) {
            return 0;
        }
        for (int chunkX = SectionPos.blockToSectionCoord(box.minX());
                chunkX <= SectionPos.blockToSectionCoord(box.maxX());
                chunkX++) {
            for (int chunkZ = SectionPos.blockToSectionCoord(box.minZ());
                    chunkZ <= SectionPos.blockToSectionCoord(box.maxZ());
                    chunkZ++) {
                final LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk != null) {
                    dropped.forEach(job -> DungeonChunkLedger.forget(chunk, job.id));
                }
            }
        }
        data.setDirty();
        return dropped.size();
    }

    public static void runServerTick(final @NotNull MinecraftServer server) {
        final long start = nanoClock.getAsLong();
        final long budgetNanos = budgetNanos(server);
        final long deadline = start + budgetNanos;
        int placedParts = 0;

        ACTIVE_LEVELS.clear();
        for (final ServerLevel level : server.getAllLevels()) {
            final StagedDungeonSaveData data = existingData(level);
            if (data == null) {
                continue;
            }
            if (hasBackgroundWork(data)) {
                ACTIVE_LEVELS.add(level);
            }
        }

        final int levels = ACTIVE_LEVELS.size();
        int idleLevels = 0;
        while (levels > 0 && idleLevels < levels && nanoClock.getAsLong() < deadline) {
            final ServerLevel level = ACTIVE_LEVELS.get(Math.floorMod(levelCursor++, levels));
            if (stepLevel(level, existingData(level))) {
                idleLevels = 0;
                placedParts++;
            } else {
                idleLevels++;
            }
        }

        recordServerTickTime();
        logBudgetUse(server, budgetNanos, nanoClock.getAsLong() - start, placedParts);
    }

    private static boolean hasBackgroundWork(final @NotNull StagedDungeonSaveData data) {
        for (final StagedDungeonJob job : data.jobList()) {
            if (job.state() == EnumJobState.RUNNING && !job.options.callerDrivesBudget()) {
                return true;
            }
        }
        return false;
    }

    private static boolean stepLevel(
            final @NotNull ServerLevel level, final @NotNull StagedDungeonSaveData data) {
        final List<StagedDungeonJob> admitted = new ArrayList<>(MAX_ACTIVE_JOBS_PER_LEVEL);
        for (final StagedDungeonJob job : data.jobList()) {
            if (job.state() == EnumJobState.RUNNING && !job.options.callerDrivesBudget()) {
                admitted.add(job);
                if (admitted.size() == MAX_ACTIVE_JOBS_PER_LEVEL) {
                    break;
                }
            }
        }
        for (int tried = 0; tried < admitted.size(); tried++) {
            final StagedDungeonJob job =
                    admitted.get(Math.floorMod(data.jobCursor++, admitted.size()));
            final StagedDungeonJob.EnumStepResult result = job.step(level);
            if (result != StagedDungeonJob.EnumStepResult.WAITING
                    && result != StagedDungeonJob.EnumStepResult.IDLE) {
                data.jobChanged(job);
            }
            if (result == StagedDungeonJob.EnumStepResult.PLACED) {
                return true;
            }
        }
        return false;
    }

    static void progressed(final @NotNull ServerLevel level, final @NotNull StagedDungeonJob job) {
        listener.progressed(level, job.id, job.cursor(), job.pieces.size());
    }

    static void finished(final @NotNull ServerLevel level, final @NotNull StagedDungeonJob job) {
        final StagedDungeonSaveData data = existingData(level);
        if (data == null) {
            return;
        }
        if (job.state() == EnumJobState.COMPLETE && job.tracked) {
            data.markComplete(job.startChunk.pack());
        }
        if ((job.state() == EnumJobState.COMPLETE || job.state() == EnumJobState.CANCELLED)
                && !job.retain) {
            data.jobs().remove(job.id);
        }
        data.setDirty();
        switch (job.state()) {
            case COMPLETE -> listener.completed(level, job.id);
            case CANCELLED -> listener.cancelled(level, job.id);
            case FAILED -> listener.failed(level, job.id, job.failure());
            case RUNNING -> {}
        }
    }

    private static long budgetNanos(final @NotNull MinecraftServer server) {
        if (budgetOverrideNanos >= 0L) {
            return budgetOverrideNanos;
        }
        final long target = server.tickRateManager().nanosecondsPerTick();
        final long remaining = Math.max(0L, target - averageTickNanos());
        return Math.clamp(remaining / 2L, MIN_BUDGET_NANOS, MAX_BUDGET_NANOS);
    }

    private static void recordServerTickTime() {
        if (serverTickStartNanos == 0L) {
            return;
        }

        final long elapsed = Math.max(0L, nanoClock.getAsLong() - serverTickStartNanos);
        if (tickTimeCount < TICK_TIMES.length) {
            tickTimeCount++;
        } else {
            tickTimeTotal -= TICK_TIMES[tickTimeIndex];
        }

        TICK_TIMES[tickTimeIndex] = elapsed;
        tickTimeTotal += elapsed;
        tickTimeIndex = (tickTimeIndex + 1) % TICK_TIMES.length;
    }

    public static long averageTickNanos() {
        return tickTimeCount == 0 ? 0L : tickTimeTotal / tickTimeCount;
    }

    private static void logBudgetUse(
            final @NotNull MinecraftServer server,
            final long budgetNanos,
            final long usedNanos,
            final int placedParts) {
        if (!ProceduralDungeon.LOGGER.isDebugEnabled() || placedParts == 0) {
            return;
        }

        int jobCount = 0;
        int pendingPieces = 0;
        for (final ServerLevel level : server.getAllLevels()) {
            final Status status = status(level);
            jobCount += status.jobs();
            pendingPieces += status.pendingPieces();
        }
        ProceduralDungeon.LOGGER.debug(
                "Staged dungeon generation tick: avg MSPT {}, budget {} ms, used {} ms, placed {} part(s), jobs {}, pending pieces {}.",
                "%.2f"
                        .formatted(
                                (double) averageTickNanos() / TimeUtil.NANOSECONDS_PER_MILLISECOND),
                "%.2f".formatted((double) budgetNanos / TimeUtil.NANOSECONDS_PER_MILLISECOND),
                "%.2f".formatted((double) usedNanos / TimeUtil.NANOSECONDS_PER_MILLISECOND),
                placedParts,
                jobCount,
                pendingPieces);
    }

    static @Nullable StagedDungeonSaveData existingData(final @NotNull ServerLevel level) {
        return level.getDataStorage().get(StagedDungeonSaveData.TYPE);
    }

    public static int placeSynchronously(
            final @NotNull ServerLevel level,
            final @NotNull List<StagedDungeonPieceSpec> pieces,
            final @NotNull LiquidSettings liquidSettings) {
        int placed = 0;
        final RandomSource random = RandomSource.create(0L);
        final List<List<BlockPos>> closures =
                DungeonDoorways.closures(pieces, level.getStructureTemplateManager());
        for (int i = 0; i < pieces.size(); i++) {
            final StagedDungeonPieceSpec piece = pieces.get(i);
            if (placePiece(
                    level,
                    piece,
                    piece.boundingBox(),
                    closures.get(i),
                    liquidSettings,
                    random,
                    null)) {
                placed++;
            }
        }

        return placed;
    }

    static boolean placePiece(
            final @NotNull ServerLevel level,
            final @NotNull StagedDungeonPieceSpec piece,
            final @NotNull BoundingBox box,
            final @NotNull List<BlockPos> closure,
            final @NotNull LiquidSettings liquidSettings,
            final @NotNull RandomSource random,
            final @Nullable StagedPlacementContext context) {
        final long start = System.nanoTime();
        random.setSeed(level.getSeed() ^ piece.position().asLong());
        StagedPlacementContext.set(context);
        final boolean placed;
        try {
            placed =
                    piece.element()
                            .place(
                                    level.getStructureTemplateManager(),
                                    level,
                                    level.structureManager(),
                                    level.getChunkSource().getGenerator(),
                                    piece.position(),
                                    BlockPos.ZERO,
                                    piece.rotation(),
                                    box,
                                    random,
                                    liquidSettings,
                                    false);
        } finally {
            StagedPlacementContext.set(null);
        }
        if (placed && !closure.isEmpty()) {
            final BlockState rock = DungeonDoorways.closingBlock(piece);
            for (final BlockPos cell : closure) {
                if (box.isInside(cell)) {
                    level.setBlock(cell, rock, Block.UPDATE_CLIENTS);
                    if (context != null && context.records() != null) {
                        context.records().record(cell, DungeonBlockRecords.STRUCTURE);
                    }
                }
            }
        }
        final long elapsed = System.nanoTime() - start;
        if (elapsed > MAX_BUDGET_NANOS) {
            ProceduralDungeon.LOGGER.debug(
                    "Staged dungeon piece {} at {} (box {}) exceeded max dynamic budget: {} ms",
                    StagedDungeonJob.templateName(piece),
                    piece.position().toShortString(),
                    box,
                    "%.2f".formatted((double) elapsed / TimeUtil.NANOSECONDS_PER_MILLISECOND));
        }
        return placed;
    }

    public enum EnumJobState implements StringRepresentable {
        RUNNING,
        FAILED,
        CANCELLED,
        COMPLETE;

        public static final @NotNull Codec<EnumJobState> CODEC =
                StringRepresentable.fromEnum(EnumJobState::values);

        @Override
        public @NotNull String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public record JobOptions(
            boolean callerDrivesBudget,
            boolean persistent,
            long placementSeed,
            double guardianHealthScale,
            int tier) {
        public static final @NotNull JobOptions DEFAULT = new JobOptions(false, true, 0L, 1.0, 0);
        public static final @NotNull Codec<JobOptions> CODEC =
                RecordCodecBuilder.create(
                        instance ->
                                instance.group(
                                                Codec.BOOL
                                                        .optionalFieldOf(
                                                                "caller_drives_budget", false)
                                                        .forGetter(JobOptions::callerDrivesBudget),
                                                Codec.BOOL
                                                        .optionalFieldOf("persistent", true)
                                                        .forGetter(JobOptions::persistent),
                                                Codec.LONG
                                                        .optionalFieldOf("placement_seed", 0L)
                                                        .forGetter(JobOptions::placementSeed),
                                                Codec.DOUBLE
                                                        .optionalFieldOf(
                                                                "guardian_health_scale", 1.0)
                                                        .forGetter(JobOptions::guardianHealthScale),
                                                Codec.INT
                                                        .optionalFieldOf("tier", 0)
                                                        .forGetter(JobOptions::tier))
                                        .apply(instance, JobOptions::new));
    }

    public record EnqueueResult(@Nullable UUID id, @Nullable String rejection) {
        static @NotNull EnqueueResult accepted(final @NotNull UUID id) {
            return new EnqueueResult(id, null);
        }

        static @NotNull EnqueueResult rejected(final @NotNull String reason) {
            return new EnqueueResult(null, reason);
        }

        public boolean accepted() {
            return this.id != null;
        }
    }

    public record JobView(
            @NotNull UUID id,
            @NotNull EnumJobState state,
            int placedPieces,
            int totalPieces,
            @NotNull BoundingBox bounds,
            @Nullable String failure,
            @NotNull JobOptions options,
            boolean retained) {}

    public record Status(int jobs, int pendingPieces, int failedJobs) {
        static final @NotNull Status EMPTY = new Status(0, 0, 0);
    }

    public interface IStagedJobListener {
        default void progressed(
                @NotNull ServerLevel level, @NotNull UUID job, int placedPieces, int totalPieces) {}

        default void completed(@NotNull ServerLevel level, @NotNull UUID job) {}

        default void failed(
                @NotNull ServerLevel level, @NotNull UUID job, @Nullable String reason) {}

        default void cancelled(@NotNull ServerLevel level, @NotNull UUID job) {}
    }
}

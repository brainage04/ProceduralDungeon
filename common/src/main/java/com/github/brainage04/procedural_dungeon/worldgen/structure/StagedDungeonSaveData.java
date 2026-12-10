package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.RecordBuilder;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jetbrains.annotations.NotNull;

/**
 * Staged dungeon jobs of one level. Each job's layout is encoded once per save, through {@link
 * StagedDungeonJob#CODEC}; placing a piece only moves the job's cursor and marks this data dirty.
 */
public final class StagedDungeonSaveData extends SavedData {
    static final int FORMAT_VERSION = 2;

    /** The codec {@link #TYPE} saves with; NeoForge deprecates {@code SavedDataType#codec()}. */
    public static final @NotNull Codec<StagedDungeonSaveData> CODEC =
            new Codec<>() {
                @Override
                public <T> @NotNull DataResult<Pair<StagedDungeonSaveData, T>> decode(
                        final @NotNull DynamicOps<T> ops, final @NotNull T input) {
                    return DataResult.success(
                            Pair.of(
                                    StagedDungeonSaveData.decode(new Dynamic<>(ops, input)),
                                    ops.empty()));
                }

                @Override
                public <T> @NotNull DataResult<T> encode(
                        final @NotNull StagedDungeonSaveData data,
                        final @NotNull DynamicOps<T> ops,
                        final @NotNull T prefix) {
                    return data.encode(ops, prefix);
                }
            };

    /**
     * {@code command_storage} holds arbitrary NBT, so no vanilla data fix will rewrite PD's
     * records; PD versions its own format with {@code format_version}.
     */
    public static final @NotNull SavedDataType<StagedDungeonSaveData> TYPE =
            new SavedDataType<>(
                    ProceduralDungeon.of("staged_dungeon_generation"),
                    StagedDungeonSaveData::new,
                    CODEC,
                    DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private final @NotNull LongSet completedStartChunks = new LongOpenHashSet();
    private final @NotNull Map<UUID, StagedDungeonJob> jobs = new LinkedHashMap<>();

    /**
     * Job records that could not be read, kept verbatim so nothing is lost; each counts as a failed
     * job.
     */
    private final @NotNull List<UnreadableJob> unreadableJobs = new ArrayList<>();

    /** Whether the last save was the final save of a clean stop. */
    private final boolean loadedAfterCleanShutdown;

    private boolean stopping;
    int jobCursor;

    public StagedDungeonSaveData() {
        this.loadedAfterCleanShutdown = true;
    }

    private StagedDungeonSaveData(
            final @NotNull List<Long> completedStartChunks,
            final @NotNull List<StagedDungeonJob> jobs,
            final @NotNull List<UnreadableJob> unreadableJobs,
            final boolean cleanShutdown) {
        this.completedStartChunks.addAll(completedStartChunks);
        for (final StagedDungeonJob job : jobs) {
            this.jobs.putIfAbsent(job.id, job);
        }
        this.unreadableJobs.addAll(unreadableJobs);
        this.loadedAfterCleanShutdown = cleanShutdown;
        if (!cleanShutdown) {
            this.jobs.values().forEach(StagedDungeonJob::rewindForUncleanShutdown);
            // The next save must not claim a clean shutdown.
            this.setDirty();
        }
    }

    private static <T> @NotNull StagedDungeonSaveData decode(final @NotNull Dynamic<T> input) {
        final List<Long> completed =
                input.get("completed_start_chunks").asList(chunk -> chunk.asLong(0L));
        final List<StagedDungeonJob> jobs = new ArrayList<>();
        final List<UnreadableJob> unreadable = new ArrayList<>();
        for (final Dynamic<T> entry : input.get("jobs").asList(Function.identity())) {
            StagedDungeonJob.CODEC
                    .parse(entry)
                    .ifSuccess(jobs::add)
                    .ifError(error -> unreadable.add(UnreadableJob.of(entry, error.message())));
        }
        for (final Dynamic<T> entry : input.get("unreadable_jobs").asList(Function.identity())) {
            unreadable.add(
                    new UnreadableJob(
                            entry.get("record")
                                    .orElseEmptyMap()
                                    .convert(NbtOps.INSTANCE)
                                    .getValue(),
                            entry.get("error").asString("")));
        }
        for (final UnreadableJob job : unreadable) {
            ProceduralDungeon.LOGGER.error(
                    "Kept an unreadable staged dungeon job as failed: {}", job.error());
        }
        final boolean clean = input.get("clean_shutdown").asBoolean(false);
        return new StagedDungeonSaveData(completed, jobs, unreadable, clean);
    }

    private <T> @NotNull DataResult<T> encode(
            final @NotNull DynamicOps<T> ops, final @NotNull T prefix) {
        final RecordBuilder<T> builder = ops.mapBuilder();
        builder.add("format_version", ops.createInt(FORMAT_VERSION));
        builder.add("clean_shutdown", ops.createBoolean(this.stopping));
        builder.add(
                "completed_start_chunks",
                ops.createLongList(this.completedStartChunks.longStream()));
        final List<T> encodedJobs = new ArrayList<>(this.jobs.size());
        for (final StagedDungeonJob job : this.jobs.values()) {
            if (!job.options.persistent()) {
                continue;
            }
            final DataResult<T> encoded = StagedDungeonJob.CODEC.encodeStart(ops, job);
            if (encoded.isError()) {
                return encoded;
            }
            encodedJobs.add(encoded.getOrThrow());
        }
        builder.add("jobs", ops.createList(encodedJobs.stream()));
        if (!this.unreadableJobs.isEmpty()) {
            builder.add(
                    "unreadable_jobs",
                    ops.createList(
                            this.unreadableJobs.stream()
                                    .map(
                                            job ->
                                                    ops.createMap(
                                                            Map.of(
                                                                    ops.createString("record"),
                                                                            NbtOps.INSTANCE
                                                                                    .convertTo(
                                                                                            ops,
                                                                                            job
                                                                                                    .record()),
                                                                    ops.createString("error"),
                                                                            ops.createString(
                                                                                    job
                                                                                            .error()))))));
        }
        return builder.build(prefix);
    }

    public boolean isComplete(final long startChunk) {
        return this.completedStartChunks.contains(startChunk);
    }

    public void markComplete(final long startChunk) {
        if (this.completedStartChunks.add(startChunk)) {
            this.setDirty();
        }
    }

    @NotNull
    Map<UUID, StagedDungeonJob> jobs() {
        return this.jobs;
    }

    @NotNull
    Collection<StagedDungeonJob> jobList() {
        return this.jobs.values();
    }

    @NotNull
    List<UnreadableJob> unreadableJobs() {
        return this.unreadableJobs;
    }

    boolean loadedAfterCleanShutdown() {
        return this.loadedAfterCleanShutdown;
    }

    /**
     * Called on server stopping, before the final save: the record and every chunk are then saved
     * together.
     */
    void markStopping() {
        this.stopping = true;
        this.setDirty();
    }

    void jobChanged(final @NotNull StagedDungeonJob job) {
        if (job.options.persistent()) {
            this.setDirty();
        }
    }

    /** A record that failed to decode, with the raw tag and the decoder's message. */
    record UnreadableJob(@NotNull Tag record, @NotNull String error) {
        static <T> @NotNull UnreadableJob of(
                final @NotNull Dynamic<T> record, final @NotNull String error) {
            return new UnreadableJob(record.convert(NbtOps.INSTANCE).getValue(), error);
        }
    }
}

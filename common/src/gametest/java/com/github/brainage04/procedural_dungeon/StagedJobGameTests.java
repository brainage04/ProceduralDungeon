package com.github.brainage04.procedural_dungeon;

import com.github.brainage04.procedural_dungeon.DungeonGameTestSuite.TestCase;
import com.github.brainage04.procedural_dungeon.command.GenerateDungeonCommand;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.guardian.EnumDungeonGuardian;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockManager;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockPlan;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockSaveData;
import com.github.brainage04.procedural_dungeon.lock.EnumDungeonKeyType;
import com.github.brainage04.procedural_dungeon.util.RegistryKeyUtils;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonChunkLedger;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonChunkTickets;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonGenerationProfiler;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonProgressionRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonPuzzleRooms;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager.EnqueueResult;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager.EnumJobState;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager.JobOptions;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager.JobView;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonPieceSpec;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonSaveData;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedPlacementContext;
import com.github.brainage04.procedural_dungeon.worldgen.structure.VariantSinglePoolElement;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.SavedDataStorage;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;

/**
 * Staged generation and persistence: job records, tickets, failures, budget, chunk-wise placement
 * and crash recovery. Each test builds far from the test grid, in a region of its own, so tests
 * running together never share chunks.
 */
public final class StagedJobGameTests {
    private static final @NotNull AtomicInteger REGIONS = new AtomicInteger();
    private static final int REGION_X = -16384 - 2048 * new Random().nextInt(2048);
    private static final int REGION_SPACING = 1024;
    private static final @NotNull JobOptions KEPT = JobOptions.DEFAULT;
    private static final int UPDATE_SILENTLY =
            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private StagedJobGameTests() {}

    public static @NotNull List<TestCase> tests() {
        return List.of(
                new TestCase(
                        "job_records_encode_each_piece_once_per_save",
                        StagedJobGameTests::jobRecordsEncodeEachPieceOncePerSave),
                new TestCase(
                        "shared_chunks_keep_their_ticket_until_the_last_job",
                        StagedJobGameTests::sharedChunksKeepTheirTicketUntilTheLastJob),
                new TestCase(
                        "staged_jobs_never_force_load_chunks",
                        StagedJobGameTests::stagedJobsNeverForceLoadChunks),
                new TestCase(
                        "a_failed_piece_fails_the_job_and_skips_its_locks",
                        StagedJobGameTests::aFailedPieceFailsTheJobAndSkipsItsLocks),
                new TestCase(
                        "unreadable_job_records_are_kept_as_failed",
                        StagedJobGameTests::unreadableJobRecordsAreKeptAsFailed),
                new TestCase(
                        "two_jobs_in_one_chunk_both_run",
                        StagedJobGameTests::twoJobsInOneChunkBothRun),
                new TestCase(
                        "round_robin_serves_every_level_under_a_tight_budget",
                        StagedJobGameTests::roundRobinServesEveryLevelUnderATightBudget),
                new TestCase(
                        "a_piece_places_the_chunks_that_are_loaded",
                        StagedJobGameTests::aPiecePlacesTheChunksThatAreLoaded),
                new TestCase(
                        "replay_after_chunks_saved_first_reverts_nothing",
                        StagedJobGameTests::replayAfterChunksSavedFirstRevertsNothing),
                new TestCase(
                        "replay_after_progress_saved_first_restores_lost_rooms",
                        StagedJobGameTests::replayAfterProgressSavedFirstRestoresLostRooms),
                new TestCase(
                        "replay_after_progress_saved_first_keeps_a_saved_guardian",
                        StagedJobGameTests::replayAfterProgressSavedFirstKeepsASavedGuardian),
                new TestCase(
                        "replay_places_only_the_missing_half_of_a_piece",
                        StagedJobGameTests::replayPlacesOnlyTheMissingHalfOfAPiece),
                new TestCase(
                        "replay_with_a_tagged_guardian_spawns_no_second",
                        StagedJobGameTests::replayWithATaggedGuardianSpawnsNoSecond),
                new TestCase(
                        "delayed_jobs_leave_player_builds_alone",
                        StagedJobGameTests::delayedJobsLeavePlayerBuildsAlone),
                new TestCase(
                        "levels_without_jobs_keep_no_staged_data",
                        StagedJobGameTests::levelsWithoutJobsKeepNoStagedData),
                new TestCase(
                        "only_a_clean_stop_resumes_from_the_cursor",
                        StagedJobGameTests::onlyACleanStopResumesFromTheCursor),
                new TestCase(
                        "a_new_session_restarts_the_tick_window",
                        StagedJobGameTests::aNewSessionRestartsTheTickWindow),
                new TestCase(
                        "new_job_records_reach_the_disk_before_any_piece",
                        StagedJobGameTests::newJobRecordsReachTheDiskBeforeAnyPiece),
                new TestCase(
                        "template_block_lookups_are_thread_safe",
                        StagedJobGameTests::templateBlockLookupsAreThreadSafe));
    }

    /**
     * Layouts compile on worldgen workers while the server thread places the same templates, and
     * both look blocks up by type in the template's palette. Fresh copies of a dungeon template are
     * queried by several threads at once; none may throw.
     */
    public static void templateBlockLookupsAreThreadSafe(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final StagedDungeonPieceSpec piece = smallPiece(level, region(level, 64));
        final Identifier id = ((VariantSinglePoolElement) piece.element()).templateLocation();
        final CompoundTag saved =
                level.getStructureTemplateManager().getOrCreate(id).save(new CompoundTag());
        final List<Block> types = BuiltInRegistries.BLOCK.stream().limit(128).toList();
        final StructurePlaceSettings settings = new StructurePlaceSettings();
        final int threads = 8;
        final ExecutorService pool = Executors.newFixedThreadPool(threads);
        String failure = null;
        try {
            for (int round = 0; round < 200 && failure == null; round++) {
                final StructureTemplate template = new StructureTemplate();
                template.load(level.registryAccess().lookupOrThrow(Registries.BLOCK), saved);
                final CountDownLatch start = new CountDownLatch(1);
                final List<Future<?>> lookups = new ArrayList<>();
                for (int thread = 0; thread < threads; thread++) {
                    final int offset = thread * types.size() / threads;
                    lookups.add(
                            pool.submit(
                                    () -> {
                                        start.await();
                                        for (int i = 0; i < types.size(); i++) {
                                            template.filterBlocks(
                                                    BlockPos.ZERO,
                                                    settings,
                                                    types.get((offset + i) % types.size()));
                                        }
                                        return null;
                                    }));
                }
                start.countDown();
                for (final Future<?> lookup : lookups) {
                    try {
                        lookup.get();
                    } catch (ExecutionException exception) {
                        failure = "round " + round + ": " + exception.getCause();
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                        failure = "interrupted";
                    }
                }
            }
        } finally {
            pool.shutdownNow();
        }
        helper.assertTrue(failure == null, "Concurrent palette lookups must not throw: " + failure);
        helper.succeed();
    }

    /**
     * A new job's record is on disk when {@code enqueue} returns, before the job places anything: a
     * crash before the next autosave must not leave a half-built dungeon no job knows about.
     */
    public static void newJobRecordsReachTheDiskBeforeAnyPiece(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final StagedDungeonPieceSpec piece = smallPiece(level, region(level, 64));
        final JobOptions callerDriven = new JobOptions(true, true, 0L, 1.0, 0);
        final UUID id =
                StagedDungeonGenerationManager.enqueue(
                                level,
                                layout(List.of(piece), DungeonLockPlan.EMPTY),
                                LiquidSettings.IGNORE_WATERLOGGING,
                                callerDriven)
                        .id();
        final Path file =
                StagedDungeonSaveData.TYPE
                        .id()
                        .withSuffix(".dat")
                        .resolveAgainst(
                                DimensionType.getStorageFolder(
                                                level.dimension(),
                                                level.getServer().getWorldPath(LevelResource.ROOT))
                                        .resolve("data"));
        String onDisk;
        try {
            onDisk = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).toString();
        } catch (IOException exception) {
            onDisk = "unreadable: " + exception;
        }
        StagedDungeonGenerationManager.forget(level, piece.boundingBox());
        helper.assertTrue(
                onDisk.contains(id.toString()),
                "The job's record must be on disk once enqueue returns");
        helper.succeed();
    }

    /** P13: placing pieces only moves the cursor; the layout is encoded when the level saves. */
    public static void jobRecordsEncodeEachPieceOncePerSave(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos origin = region(level, 64);
        final StagedDungeonPieceSpec piece = smallPiece(level, origin);
        final List<StagedDungeonPieceSpec> pieces = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            pieces.add(piece);
        }
        holdChunks(level, piece.boundingBox());
        DungeonGenerationProfiler.begin();
        final UUID id = enqueue(helper, level, pieces, DungeonLockPlan.EMPTY);
        helper.succeedWhen(
                () -> {
                    helper.assertTrue(
                            state(level, id) == EnumJobState.COMPLETE,
                            "The 200-piece job must finish");
                    final int encodes = DungeonGenerationProfiler.finish().pieceEncodes();
                    helper.assertTrue(
                            encodes <= 400,
                            "Placing 200 pieces must not re-encode the queue; encoded "
                                    + encodes
                                    + " pieces");
                    StagedDungeonGenerationManager.forget(level, piece.boundingBox());
                    releaseChunks(level, piece.boundingBox());
                });
    }

    /**
     * P02 (a): a chunk two jobs need keeps PD's ticket until the second one is done. The long job
     * starts first and holds the chunk; the short one then shares it and finishes.
     */
    public static void sharedChunksKeepTheirTicketUntilTheLastJob(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos origin = region(level, 64);
        final StagedDungeonPieceSpec piece = smallPiece(level, origin);
        final long chunk = ChunkPos.containing(piece.position()).pack();
        holdChunks(level, piece.boundingBox());
        final List<StagedDungeonPieceSpec> many = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            many.add(piece);
        }
        final JobOptions callerDriven = new JobOptions(true, true, 0L, 1.0, 0);
        final UUID second =
                StagedDungeonGenerationManager.enqueue(
                                level,
                                layout(many, DungeonLockPlan.EMPTY),
                                LiquidSettings.IGNORE_WATERLOGGING,
                                callerDriven)
                        .id();
        stepOnce(level, second);
        helper.assertTrue(
                state(level, second) == EnumJobState.RUNNING && hasStagedTicket(level, chunk),
                "The long job must be running and hold the chunk");
        final UUID first =
                StagedDungeonGenerationManager.enqueue(
                                level,
                                layout(List.of(piece), DungeonLockPlan.EMPTY),
                                LiquidSettings.IGNORE_WATERLOGGING,
                                callerDriven)
                        .id();
        // succeedWhen retries a failed assertion, so a one-time check keeps its failure.
        final AtomicBoolean checkedOverlap = new AtomicBoolean();
        final AtomicReference<String> overlapFailure = new AtomicReference<>();
        helper.succeedWhen(
                () -> {
                    if (!checkedOverlap.get()) {
                        StagedDungeonGenerationManager.advance(level, first, 50_000_000L);
                        helper.assertTrue(
                                state(level, first) == EnumJobState.COMPLETE,
                                "The short job must finish" + describeJobs(level));
                        checkedOverlap.set(true);
                        if (state(level, second) != EnumJobState.RUNNING
                                || !hasStagedTicket(level, chunk)) {
                            overlapFailure.set(
                                    "The second job's chunk must keep its ticket after the first"
                                            + " job finishes");
                        }
                    }
                    helper.assertTrue(
                            overlapFailure.get() == null, String.valueOf(overlapFailure.get()));
                    StagedDungeonGenerationManager.advance(level, second, 50_000_000L);
                    helper.assertTrue(
                            state(level, second) == EnumJobState.COMPLETE,
                            "The second job must finish" + describeJobs(level));
                    helper.assertTrue(
                            !hasStagedTicket(level, chunk),
                            "No ticket may remain once both jobs are done");
                    StagedDungeonGenerationManager.forget(level, piece.boundingBox());
                    releaseChunks(level, piece.boundingBox());
                });
    }

    /**
     * Places exactly one part of a caller-driven job: a fake clock gives {@link
     * StagedDungeonGenerationManager#advance} room for one step. The test body runs synchronously
     * on the server thread, so no other job sees the fake clock.
     */
    private static void stepOnce(final @NotNull ServerLevel level, final @NotNull UUID id) {
        final AtomicLong clock = new AtomicLong();
        StagedDungeonGenerationManager.setNanoClock(() -> clock.addAndGet(1_000_000L));
        try {
            StagedDungeonGenerationManager.advance(level, id, 1_500_000L);
        } finally {
            StagedDungeonGenerationManager.setNanoClock(null);
        }
    }

    /**
     * P02 (b): jobs load chunks with PD's own non-persistent ticket, never a forced one, and leave
     * none behind. The test holds the pieces' chunks itself (see {@link #holdChunks}); PD still
     * takes its own tickets on them.
     */
    public static void stagedJobsNeverForceLoadChunks(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos origin = region(level, 64);
        final StagedDungeonPieceSpec piece = smallPiece(level, origin);
        final List<StagedDungeonPieceSpec> pieces = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            pieces.add(moved(piece, 40 * i, 0, 0));
        }
        for (final StagedDungeonPieceSpec each : pieces) {
            holdChunks(level, each.boundingBox());
        }
        final BoundingBox bounds = bounds(pieces);
        final UUID id = enqueue(helper, level, pieces, DungeonLockPlan.EMPTY);
        // succeedWhen retries a failed assertion, so a forced chunk seen once stays a failure.
        final AtomicReference<String> forced = new AtomicReference<>();
        helper.succeedWhen(
                () -> {
                    for (final long chunk : chunks(bounds)) {
                        if (level.getForceLoadedChunks().contains(chunk)) {
                            forced.compareAndSet(
                                    null,
                                    "A staged job must never force-load chunk "
                                            + ChunkPos.unpack(chunk));
                        }
                    }
                    helper.assertTrue(forced.get() == null, String.valueOf(forced.get()));
                    helper.assertTrue(
                            state(level, id) == EnumJobState.COMPLETE,
                            "The job must finish" + describeJobs(level));
                    for (final long chunk : chunks(bounds)) {
                        helper.assertTrue(
                                !hasStagedTicket(level, chunk),
                                "A finished job must leave no ticket at " + ChunkPos.unpack(chunk));
                    }
                    StagedDungeonGenerationManager.forget(level, bounds);
                    for (final StagedDungeonPieceSpec each : pieces) {
                        releaseChunks(level, each.boundingBox());
                    }
                });
    }

    /** P03: a piece whose template is missing fails the job, and its locks are not applied. */
    public static void aFailedPieceFailsTheJobAndSkipsItsLocks(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos origin = region(level, 64);
        final StagedDungeonPieceSpec first = smallPiece(level, origin);
        final StagedDungeonPieceSpec third = moved(first, 64, 0, 0);
        final BlockPos missingAt = origin.offset(32, 0, 0);
        final BoundingBox missingBox =
                new BoundingBox(
                        missingAt.getX(),
                        missingAt.getY(),
                        missingAt.getZ(),
                        missingAt.getX() + 4,
                        missingAt.getY() + 4,
                        missingAt.getZ() + 4);
        final StructurePoolElement missing =
                StructurePoolElement.single(ProceduralDungeon.of("missing/template").toString())
                        .apply(StructureTemplatePool.Projection.RIGID);
        final StagedDungeonPieceSpec broken =
                new StagedDungeonPieceSpec(missing, missingAt, Rotation.NONE, missingBox, 0);
        final BlockPos door = missingAt.offset(1, 1, 1);
        holdChunks(level, bounds(List.of(first, broken, third)));
        level.setBlock(
                door,
                Blocks.IRON_DOOR
                        .defaultBlockState()
                        .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER),
                UPDATE_SILENTLY);
        level.setBlock(
                door.above(),
                Blocks.IRON_DOOR
                        .defaultBlockState()
                        .setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER),
                UPDATE_SILENTLY);
        final DungeonLockPlan plan =
                new DungeonLockPlan(
                        List.of(),
                        List.of(),
                        List.of(
                                new DungeonLockPlan.Door(
                                        door.asLong(), Optional.of(EnumDungeonKeyType.BOSS))),
                        List.of());
        final UUID id = enqueue(helper, level, List.of(first, broken, third), plan);
        helper.succeedWhen(
                () -> {
                    // The missing template is not one of PD's elements, so its part waits for the
                    // chunk's entities (see pace).
                    pace();
                    final JobView view =
                            StagedDungeonGenerationManager.job(level, id)
                                    .orElseThrow(
                                            () ->
                                                    new AssertionError(
                                                            "A failed job must keep its record"));
                    helper.assertTrue(
                            view.state() == EnumJobState.FAILED,
                            "A missing template must fail the job, not complete it: "
                                    + view.state());
                    helper.assertTrue(
                            view.placedPieces() == 1
                                    && view.failure() != null
                                    && view.failure().contains("missing/template"),
                            "The failure must name the piece: " + view);
                    helper.assertTrue(
                            !DungeonLockManager.isDoorLocked(level, door),
                            "The failed piece's door must not be locked");
                    helper.assertTrue(
                            StagedDungeonGenerationManager.heldChunks(level, id) == 0,
                            "A failed job must release its tickets");
                    StagedDungeonGenerationManager.forget(
                            level, bounds(List.of(first, broken, third)));
                    releaseChunks(level, bounds(List.of(first, broken, third)));
                });
    }

    /**
     * P03: a record that cannot be read stays in the level's file and counts as a failed job, also
     * after another job in the same level runs and the records are written again.
     */
    public static void unreadableJobRecordsAreKeptAsFailed(final @NotNull GameTestHelper helper) {
        final ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        final RegistryOps<Tag> ops =
                nether.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        final CompoundTag broken = new CompoundTag();
        broken.putString("id", "not-a-uuid");
        broken.putString("note", "kept verbatim");
        final CompoundTag data = new CompoundTag();
        data.putInt("format_version", 2);
        final ListTag jobs = new ListTag();
        jobs.add(broken);
        data.put("jobs", jobs);
        nether.getDataStorage()
                .set(
                        StagedDungeonSaveData.TYPE,
                        StagedDungeonSaveData.CODEC.parse(ops, data).getOrThrow());
        final StagedDungeonPieceSpec piece = smallPiece(helper.getLevel(), region(nether, 100));
        holdChunks(nether, piece.boundingBox());
        final UUID id = enqueue(helper, nether, List.of(piece), DungeonLockPlan.EMPTY);
        helper.succeedWhen(
                () -> {
                    helper.assertTrue(
                            state(nether, id) != EnumJobState.RUNNING,
                            "The other job must finish" + describeJobs(nether));
                    final CompoundTag encoded =
                            (CompoundTag)
                                    StagedDungeonSaveData.CODEC
                                            .encodeStart(
                                                    ops,
                                                    nether.getDataStorage()
                                                            .get(StagedDungeonSaveData.TYPE))
                                            .getOrThrow();
                    final ListTag unreadable = encoded.getListOrEmpty("unreadable_jobs");
                    helper.assertTrue(
                            unreadable.size() == 1
                                    && unreadable
                                            .getCompoundOrEmpty(0)
                                            .getCompoundOrEmpty("record")
                                            .equals(broken),
                            "The unreadable record must be kept verbatim: " + encoded);
                    helper.assertTrue(
                            StagedDungeonGenerationManager.status(nether).failedJobs() >= 1,
                            "The unreadable record must count as a failed job");
                    StagedDungeonGenerationManager.forget(nether, piece.boundingBox());
                    releaseChunks(nether, piece.boundingBox());
                });
    }

    /** P12: jobs are keyed by id, so a second dungeon scheduled in the same chunk is built too. */
    public static void twoJobsInOneChunkBothRun(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos origin = region(level, 64);
        final StagedDungeonPieceSpec first = smallPiece(level, origin);
        final StagedDungeonPieceSpec second = moved(first, 0, 24, 0);
        final BoundingBox both = bounds(List.of(first, second));
        holdChunks(level, both);
        final ChunkPos chunk = ChunkPos.containing(origin);
        final EnqueueResult a =
                StagedDungeonGenerationManager.enqueue(
                        level, chunk, List.of(first), LiquidSettings.IGNORE_WATERLOGGING);
        final EnqueueResult b =
                StagedDungeonGenerationManager.enqueue(
                        level, chunk, List.of(second), LiquidSettings.IGNORE_WATERLOGGING);
        helper.assertTrue(
                a.accepted() && b.accepted() && !a.id().equals(b.id()),
                "Both requests in one chunk must be accepted as separate jobs");
        helper.succeedWhen(
                () -> {
                    helper.assertTrue(
                            StagedDungeonGenerationManager.job(level, a.id()).isEmpty()
                                    && StagedDungeonGenerationManager.job(level, b.id()).isEmpty(),
                            "Both jobs must finish" + describeJobs(level));
                    final LevelChunk placed = level.getChunk(chunk.x(), chunk.z());
                    helper.assertTrue(
                            DungeonChunkLedger.isPlaced(placed, a.id(), 0)
                                    && DungeonChunkLedger.isPlaced(placed, b.id(), 0),
                            "Both dungeons must be built");
                    releaseChunks(level, both);
                });
    }

    /**
     * P14: with a tight budget, levels and jobs take turns instead of the first level using every
     * tick. The overworld always has more ready work than the budget covers (eight jobs), so a loop
     * that starts from the first level each tick never reaches the Nether.
     */
    public static void roundRobinServesEveryLevelUnderATightBudget(
            final @NotNull GameTestHelper helper) {
        final ServerLevel overworld = helper.getLevel();
        final ServerLevel nether = overworld.getServer().getLevel(Level.NETHER);
        final BlockPos origin = region(overworld, 64);
        final StagedDungeonPieceSpec piece = smallPiece(overworld, origin);
        final StagedDungeonPieceSpec netherPiece =
                moved(piece, 0, 100 - piece.position().getY(), 0);
        final List<StagedDungeonPieceSpec> overworldPieces = new ArrayList<>();
        final List<StagedDungeonPieceSpec> netherPieces = new ArrayList<>();
        for (int i = 0; i < 400; i++) {
            overworldPieces.add(piece);
            netherPieces.add(netherPiece);
        }
        holdChunks(overworld, piece.boundingBox());
        holdChunks(nether, netherPiece.boundingBox());
        final AtomicLong clock = new AtomicLong(System.nanoTime());
        StagedDungeonGenerationManager.setNanoClock(() -> clock.addAndGet(500_000L));
        StagedDungeonGenerationManager.setBudgetOverride(2_000_000L);
        final List<UUID> overworldJobs = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            overworldJobs.add(
                    enqueue(
                            helper,
                            overworld,
                            overworldPieces.subList(0, 50),
                            DungeonLockPlan.EMPTY));
        }
        final UUID netherJob = enqueue(helper, nether, netherPieces, DungeonLockPlan.EMPTY);
        helper.runAfterDelay(
                10,
                () -> {
                    StagedDungeonGenerationManager.setNanoClock(null);
                    StagedDungeonGenerationManager.setBudgetOverride(-1L);
                    final int overworldPlaced =
                            overworldJobs.stream()
                                    .mapToInt(
                                            id ->
                                                    StagedDungeonGenerationManager.job(
                                                                    overworld, id)
                                                            .map(JobView::placedPieces)
                                                            .orElse(0))
                                    .sum();
                    final int netherPlaced =
                            StagedDungeonGenerationManager.job(nether, netherJob)
                                    .map(JobView::placedPieces)
                                    .orElse(0);
                    StagedDungeonGenerationManager.forget(overworld, piece.boundingBox());
                    StagedDungeonGenerationManager.forget(nether, netherPiece.boundingBox());
                    releaseChunks(overworld, piece.boundingBox());
                    releaseChunks(nether, netherPiece.boundingBox());
                    helper.assertTrue(
                            overworldPlaced > 0 && netherPlaced > 0,
                            "Both levels must place pieces within 10 ticks: overworld %d, nether %d"
                                    .formatted(overworldPlaced, netherPlaced));
                    helper.succeed();
                });
    }

    /**
     * P15: a piece over four chunks places its part in a loaded chunk without waiting for the other
     * three. The job is caller-driven, so the check runs right after the one step that took the
     * other chunks' tickets: they cannot have loaded yet, and only the loaded part may be in.
     */
    public static void aPiecePlacesTheChunksThatAreLoaded(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos origin = region(level, 64);
        final StagedDungeonPieceSpec template = smallPiece(level, origin);
        final BoundingBox box = template.boundingBox();
        // Straddle a chunk corner: the min corner sits in the last column of its chunk on both
        // axes.
        final int cornerX =
                SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(origin.getX()) + 1)
                        - 1;
        final int cornerZ =
                SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(origin.getZ()) + 1)
                        - 1;
        final StagedDungeonPieceSpec piece =
                moved(template, cornerX - box.minX(), 0, cornerZ - box.minZ());
        final ChunkPos loaded = ChunkPos.containing(new BlockPos(cornerX, 0, cornerZ));
        // Hold the loaded chunk alone (radius 0: its neighbours stay below full status).
        level.getChunkSource().addTicketWithRadius(TicketType.PLAYER_LOADING, loaded, 0);
        level.getChunk(loaded.x(), loaded.z());
        final UUID id =
                StagedDungeonGenerationManager.enqueue(
                                level,
                                layout(List.of(piece), DungeonLockPlan.EMPTY),
                                LiquidSettings.IGNORE_WATERLOGGING,
                                new JobOptions(true, true, 0L, 1.0, 0))
                        .id();
        // succeedWhen retries a failed assertion, so the one-time check keeps its failure.
        final AtomicBoolean checked = new AtomicBoolean();
        final AtomicReference<String> failure = new AtomicReference<>();
        helper.succeedWhen(
                () -> {
                    if (!checked.get()) {
                        checked.set(true);
                        StagedDungeonGenerationManager.advance(level, id, 50_000_000L);
                        int otherParts = 0;
                        for (final long other : chunks(piece.boundingBox())) {
                            final LevelChunk otherChunk =
                                    level.getChunkSource()
                                            .getChunkNow(
                                                    ChunkPos.getX(other), ChunkPos.getZ(other));
                            if (other != loaded.pack()
                                    && otherChunk != null
                                    && DungeonChunkLedger.isPlaced(otherChunk, id, 0)) {
                                otherParts++;
                            }
                        }
                        if (!DungeonChunkLedger.isPlaced(
                                        level.getChunk(loaded.x(), loaded.z()), id, 0)
                                || state(level, id) != EnumJobState.RUNNING
                                || otherParts > 0) {
                            failure.set(
                                    "The loaded part alone must be placed while the job waits for"
                                            + " the other chunks: %s, %d other part(s) placed"
                                                    .formatted(state(level, id), otherParts));
                        }
                        // The check is done; load the rest now so the job need not wait for
                        // asynchronous worldgen against the sprinting tick deadline.
                        holdChunks(level, piece.boundingBox());
                    }
                    helper.assertTrue(failure.get() == null, String.valueOf(failure.get()));
                    StagedDungeonGenerationManager.advance(level, id, 50_000_000L);
                    helper.assertTrue(
                            state(level, id) == EnumJobState.COMPLETE,
                            "The whole piece must finish" + describeJobs(level));
                    StagedDungeonGenerationManager.forget(level, piece.boundingBox());
                    releaseChunks(level, piece.boundingBox());
                    level.getChunkSource()
                            .removeTicketWithRadius(TicketType.PLAYER_LOADING, loaded, 0);
                });
    }

    /**
     * P04 T1: the record is older than the chunks (chunks saved, progress not). The replay skips
     * every part already in the world, so nothing a player did is reverted and nothing spawns
     * twice.
     */
    public static void replayAfterChunksSavedFirstRevertsNothing(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Fixture fixture = Fixture.build(helper);
        final Tag atStart = StagedDungeonGenerationManager.snapshot(level, fixture.id);
        final AtomicInteger phase = new AtomicInteger();
        final AtomicInteger frames = new AtomicInteger();
        final AtomicReference<BlockPos> wall = new AtomicReference<>();
        helper.succeedWhen(
                () -> {
                    pace();
                    if (phase.get() == 0) {
                        helper.assertTrue(
                                state(level, fixture.id) == EnumJobState.COMPLETE,
                                "The fixture must finish" + describeJobs(level));
                        frames.set(fixture.taggedFrames(level));
                        fixture.assertWaveRecorded(helper, level);
                        helper.assertTrue(
                                frames.get() > 0 && fixture.guardians(level).size() == 1,
                                "The fixture must hang frames and spawn one guardian");
                        fixture.lootChest(level);
                        fixture.unlockDoor(helper, level);
                        fixture.guardians(level).forEach(Entity::discard);
                        wall.set(fixture.breakWall(level));
                        StagedDungeonGenerationManager.restore(level, atStart, true);
                        phase.set(1);
                    }
                    helper.assertTrue(
                            state(level, fixture.id) == EnumJobState.COMPLETE,
                            "The replayed job must finish" + describeJobs(level));
                    fixture.assertLooted(helper, level);
                    fixture.assertDoorOpen(helper, level);
                    helper.assertTrue(
                            level.getBlockState(wall.get()).isAir(),
                            "A broken wall must stay broken");
                    helper.assertTrue(
                            fixture.guardians(level).isEmpty(),
                            "A killed guardian must not come back");
                    helper.assertTrue(
                            fixture.taggedFrames(level) == frames.get(),
                            "No frame may be hung twice");
                    fixture.assertNoTickets(helper, level);
                    fixture.clear(level);
                });
    }

    /**
     * P04 T2 (a): the record is newer than the chunks (progress saved, chunks lost with their
     * guardian). An unclean restart walks every part and places the lost room again, guardian
     * included.
     */
    public static void replayAfterProgressSavedFirstRestoresLostRooms(
            final @NotNull GameTestHelper helper) {
        replayAfterLostBossRoom(helper, true);
    }

    /**
     * P04 T2 (b): as (a), but the guardian's entity file was saved while the blocks were lost: no
     * second guardian.
     */
    public static void replayAfterProgressSavedFirstKeepsASavedGuardian(
            final @NotNull GameTestHelper helper) {
        replayAfterLostBossRoom(helper, false);
    }

    private static void replayAfterLostBossRoom(
            final @NotNull GameTestHelper helper, final boolean guardianLost) {
        final ServerLevel level = helper.getLevel();
        final Fixture fixture = Fixture.build(helper);
        final AtomicInteger phase = new AtomicInteger();
        helper.succeedWhen(
                () -> {
                    pace();
                    if (phase.get() == 0) {
                        helper.assertTrue(
                                state(level, fixture.id) == EnumJobState.COMPLETE,
                                "The fixture must finish" + describeJobs(level));
                        final Tag finished =
                                StagedDungeonGenerationManager.snapshot(level, fixture.id);
                        fixture.revertBossRoom(level);
                        if (guardianLost) {
                            fixture.guardians(level).forEach(Entity::discard);
                        }
                        StagedDungeonGenerationManager.restore(level, finished, false);
                        phase.set(1);
                    }
                    helper.assertTrue(
                            state(level, fixture.id) == EnumJobState.COMPLETE,
                            "The replayed job must finish" + describeJobs(level));
                    fixture.assertBossRoomPlaced(helper, level);
                    helper.assertTrue(
                            fixture.guardians(level).size() == 1,
                            "Exactly one guardian must guard the room: "
                                    + fixture.guardians(level).size());
                    fixture.assertNoTickets(helper, level);
                    fixture.clear(level);
                });
    }

    /**
     * P04 T3: a piece over a chunk border whose marker survived in one chunk only. The replay
     * places the missing half and leaves the present half, with a player's edit, alone.
     */
    public static void replayPlacesOnlyTheMissingHalfOfAPiece(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos origin = region(level, 64);
        final StagedDungeonPieceSpec template = largestPiece(level, origin, 6);
        final BoundingBox templateBox = template.boundingBox();
        final int borderX =
                SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(origin.getX()) + 1);
        final StagedDungeonPieceSpec piece =
                moved(template, borderX - 3 - templateBox.minX(), 0, 0);
        final BoundingBox box = piece.boundingBox();
        helper.assertTrue(
                SectionPos.blockToSectionCoord(box.minZ())
                        == SectionPos.blockToSectionCoord(box.maxZ()),
                "The test piece must span two chunks along x only");
        final ChunkPos present = ChunkPos.containing(new BlockPos(box.minX(), 0, box.minZ()));
        final ChunkPos lost = ChunkPos.containing(new BlockPos(box.maxX(), 0, box.minZ()));
        holdChunks(level, box);
        final BoundingBox lostPart =
                new BoundingBox(
                        lost.getMinBlockX(),
                        box.minY(),
                        box.minZ(),
                        box.maxX(),
                        box.maxY(),
                        box.maxZ());
        final Map<BlockPos, BlockState> before = states(level, lostPart);
        final UUID id = enqueue(helper, level, List.of(piece), DungeonLockPlan.EMPTY);
        final AtomicInteger phase = new AtomicInteger();
        final AtomicReference<Map<BlockPos, BlockState>> placed = new AtomicReference<>();
        final BlockPos edited = new BlockPos(box.minX(), box.minY() + 1, box.minZ() + 1);
        helper.succeedWhen(
                () -> {
                    if (phase.get() == 0) {
                        helper.assertTrue(
                                state(level, id) == EnumJobState.COMPLETE,
                                "The piece must be placed" + describeJobs(level));
                        final Tag finished = StagedDungeonGenerationManager.snapshot(level, id);
                        placed.set(states(level, lostPart));
                        level.setBlock(
                                edited, Blocks.GOLD_BLOCK.defaultBlockState(), UPDATE_SILENTLY);
                        before.forEach((pos, state) -> level.setBlock(pos, state, UPDATE_SILENTLY));
                        DungeonChunkLedger.unmark(level.getChunk(lost.x(), lost.z()), id, 0);
                        StagedDungeonGenerationManager.restore(level, finished, false);
                        phase.set(1);
                    }
                    helper.assertTrue(
                            state(level, id) == EnumJobState.COMPLETE,
                            "The replayed piece must finish" + describeJobs(level));
                    helper.assertTrue(
                            DungeonChunkLedger.isPlaced(level.getChunk(lost.x(), lost.z()), id, 0),
                            "The lost half must be marked again");
                    helper.assertTrue(
                            states(level, lostPart).equals(placed.get()),
                            "The lost half must be placed again");
                    helper.assertTrue(
                            level.getBlockState(edited).is(Blocks.GOLD_BLOCK),
                            "The present half must keep the player's edit");
                    helper.assertTrue(
                            DungeonChunkLedger.isPlaced(
                                    level.getChunk(present.x(), present.z()), id, 0),
                            "The present half keeps its marker");
                    StagedDungeonGenerationManager.forget(level, box);
                    releaseChunks(level, box);
                });
    }

    /**
     * P04 T4: the guardian was saved but the boss room's markers were not. The room is placed
     * again; the tagged guardian is found, so no second one spawns.
     */
    public static void replayWithATaggedGuardianSpawnsNoSecond(
            final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Fixture fixture = Fixture.build(helper);
        final AtomicInteger phase = new AtomicInteger();
        final AtomicReference<BlockPos> wall = new AtomicReference<>();
        final AtomicReference<BlockState> wallState = new AtomicReference<>();
        helper.succeedWhen(
                () -> {
                    pace();
                    if (phase.get() == 0) {
                        helper.assertTrue(
                                state(level, fixture.id) == EnumJobState.COMPLETE,
                                "The fixture must finish" + describeJobs(level));
                        final Tag finished =
                                StagedDungeonGenerationManager.snapshot(level, fixture.id);
                        final BlockPos broken = fixture.wallPos(level);
                        wall.set(broken);
                        wallState.set(level.getBlockState(broken));
                        level.setBlock(broken, Blocks.AIR.defaultBlockState(), UPDATE_SILENTLY);
                        fixture.unmarkBossRoom(level);
                        StagedDungeonGenerationManager.restore(level, finished, false);
                        phase.set(1);
                    }
                    helper.assertTrue(
                            state(level, fixture.id) == EnumJobState.COMPLETE,
                            "The replayed job must finish" + describeJobs(level));
                    helper.assertTrue(
                            level.getBlockState(wall.get()).equals(wallState.get()),
                            "The unmarked room must be placed again");
                    helper.assertTrue(
                            fixture.guardians(level).size() == 1,
                            "The saved guardian must not get a twin: "
                                    + fixture.guardians(level).size());
                    fixture.clear(level);
                });
    }

    /**
     * P06: a part whose chunk saw players for a long time while the job waited is left alone. The
     * first piece sits in a chunk that still has to generate, so the job waits there while the
     * second piece's (loaded) chunk is already in its window.
     */
    public static void delayedJobsLeavePlayerBuildsAlone(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final BlockPos origin = region(level, 64);
        final StagedDungeonPieceSpec first = smallPiece(level, origin);
        final StagedDungeonPieceSpec second = moved(first, 48, 0, 0);
        loadChunks(level, second.boundingBox());
        final BlockPos build = writtenPos(level, second);
        final JobOptions callerDriven = new JobOptions(true, true, 0L, 1.0, 0);
        final EnqueueResult result =
                StagedDungeonGenerationManager.enqueue(
                        level,
                        layout(List.of(first, second), DungeonLockPlan.EMPTY),
                        LiquidSettings.IGNORE_WATERLOGGING,
                        callerDriven);
        final UUID id = result.id();
        // The job takes its window (both chunks) and waits for the first piece's chunk.
        StagedDungeonGenerationManager.advance(level, id, 50_000_000L);
        helper.assertTrue(
                StagedDungeonGenerationManager.job(level, id).orElseThrow().placedPieces() == 0,
                "The first piece must still wait for its chunk");
        // A player builds in the next piece's chunk while the job waits.
        level.setBlock(build, Blocks.GOLD_BLOCK.defaultBlockState(), UPDATE_SILENTLY);
        final ChunkAccess buildChunk = level.getChunkAt(build);
        buildChunk.setInhabitedTime(buildChunk.getInhabitedTime() + 20L * 60L * 5L);
        // Then the waited-for chunk arrives (loaded here: GameTest servers sprint, so asynchronous
        // worldgen would race the tick deadline).
        holdChunks(level, first.boundingBox());
        helper.succeedWhen(
                () -> {
                    StagedDungeonGenerationManager.advance(level, id, 50_000_000L);
                    helper.assertTrue(
                            state(level, id) == EnumJobState.COMPLETE,
                            "The job must finish" + describeJobs(level));
                    helper.assertTrue(
                            level.getBlockState(build).is(Blocks.GOLD_BLOCK),
                            "The player's block must survive the delayed piece");
                    StagedDungeonGenerationManager.forget(level, bounds(List.of(first, second)));
                    releaseChunks(level, first.boundingBox());
                });
    }

    /**
     * P08: a level without staged data does not get any from ticks or read paths. The GameTest
     * world is shared and slice C's natural-start tests build in the End, so the test makes the End
     * look fresh: it swaps the storage's cached entry for "no data" and restores it after.
     */
    public static void levelsWithoutJobsKeepNoStagedData(final @NotNull GameTestHelper helper) {
        final ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        final Map<SavedDataType<?>, Optional<SavedData>> cache = savedDataCache(end);
        final Optional<SavedData> previous =
                cache.put(StagedDungeonSaveData.TYPE, Optional.empty());
        helper.runAfterDelay(
                20,
                () -> {
                    final Optional<SavedData> after = cache.get(StagedDungeonSaveData.TYPE);
                    if (previous == null) {
                        cache.remove(StagedDungeonSaveData.TYPE);
                    } else {
                        cache.put(StagedDungeonSaveData.TYPE, previous);
                    }
                    helper.assertTrue(
                            after != null && after.isEmpty(),
                            "A level without jobs must not get staged job data");
                    helper.succeed();
                });
    }

    @SuppressWarnings("unchecked")
    private static @NotNull Map<SavedDataType<?>, Optional<SavedData>> savedDataCache(
            final @NotNull ServerLevel level) {
        try {
            final Field field = SavedDataStorage.class.getDeclaredField("cache");
            field.setAccessible(true);
            return (Map<SavedDataType<?>, Optional<SavedData>>) field.get(level.getDataStorage());
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(
                    "SavedDataStorage must keep its cache in a field named cache", exception);
        }
    }

    /**
     * P04: the shutdown flag decides between resuming from the cursor and walking every part again.
     */
    public static void onlyACleanStopResumesFromTheCursor(final @NotNull GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final RegistryOps<Tag> ops =
                level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        final StagedDungeonPieceSpec piece = smallPiece(level, region(level, 64));
        final CompoundTag job = new CompoundTag();
        job.putString("id", UUID.randomUUID().toString());
        job.putLong("start_chunk", 0L);
        job.store(
                "pieces", StagedDungeonPieceSpec.CODEC.listOf(), ops, List.of(piece, piece, piece));
        job.putInt("cursor", 2);
        for (final boolean clean : List.of(true, false)) {
            final CompoundTag data = new CompoundTag();
            data.putInt("format_version", 2);
            data.putBoolean("clean_shutdown", clean);
            final ListTag jobs = new ListTag();
            jobs.add(job.copy());
            data.put("jobs", jobs);
            final CompoundTag encoded =
                    (CompoundTag)
                            StagedDungeonSaveData.CODEC
                                    .encodeStart(
                                            ops,
                                            StagedDungeonSaveData.CODEC
                                                    .parse(ops, data)
                                                    .getOrThrow())
                                    .getOrThrow();
            final int cursor =
                    encoded.getListOrEmpty("jobs").getCompoundOrEmpty(0).getIntOr("cursor", 0);
            helper.assertTrue(
                    cursor == (clean ? 2 : 0),
                    "clean_shutdown=%s must resume from %d, got %d"
                            .formatted(clean, clean ? 2 : 0, cursor));
            helper.assertTrue(
                    !encoded.getBooleanOr("clean_shutdown", true),
                    "The next save must not claim a clean stop");
        }
        helper.succeed();
    }

    /**
     * P11: the tick-time window does not carry over into the next integrated-server session (both
     * loaders call {@link StagedDungeonGenerationManager#resetSession} on start and stop, which
     * empties it).
     */
    public static void aNewSessionRestartsTheTickWindow(final @NotNull GameTestHelper helper) {
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(
                            StagedDungeonGenerationManager.averageTickNanos() > 0L,
                            "Ticks must be sampled");
                    StagedDungeonGenerationManager.resetTickWindow();
                    helper.assertTrue(
                            StagedDungeonGenerationManager.averageTickNanos() == 0L,
                            "A new session must start with an empty tick window");
                    helper.succeed();
                });
    }

    /**
     * A tier-3 cobblestone layout's boss room and vault plus a frame puzzle room, as one kept job.
     */
    private record Fixture(
            @NotNull UUID id,
            @NotNull StagedDungeonLayout layout,
            @NotNull StagedDungeonPieceSpec bossRoom,
            @NotNull StagedDungeonPieceSpec vault,
            @NotNull StagedDungeonPieceSpec puzzle,
            @NotNull Map<BlockPos, BlockState> bossRoomBefore,
            @NotNull BlockPos door) {
        static @NotNull Fixture build(final @NotNull GameTestHelper helper) {
            final ServerLevel level = helper.getLevel();
            final BlockPos origin = region(level, 40);
            final EnumDungeonTier tier = EnumDungeonTier.TIER_3;
            final StagedDungeonLayout compiled =
                    GenerateDungeonCommand.compileLayout(
                                    level, EnumDungeonTheme.COBBLESTONE, tier, tier.size, origin)
                            .orElseThrow(() -> new AssertionError("Layout must compile"));
            final StagedDungeonPieceSpec bossRoom =
                    pieces(compiled, DungeonProgressionRooms.BOSS_ROOM).getFirst();
            final StagedDungeonPieceSpec vault =
                    pieces(compiled, DungeonProgressionRooms.BOSS_KEY_VAULT).getFirst();
            final StagedDungeonPieceSpec puzzle = framePuzzle(level, origin.offset(-200, 0, 0));
            final List<StagedDungeonPieceSpec> pieces = List.of(vault, bossRoom, puzzle);
            // The pieces lie far apart, so hold only their own chunks: the guardian and frames must
            // stay loaded after the job releases its tickets.
            for (final StagedDungeonPieceSpec piece : pieces) {
                holdChunks(level, piece.boundingBox());
            }
            final BlockPos door =
                    BlockPos.of(
                            compiled.lockPlan().doors().stream()
                                    .filter(
                                            planned ->
                                                    planned.lock()
                                                            .equals(
                                                                    Optional.of(
                                                                            EnumDungeonKeyType
                                                                                    .BOSS)))
                                    .findFirst()
                                    .orElseThrow()
                                    .pos());
            final Map<BlockPos, BlockState> before = states(level, bossRoom.boundingBox());
            final StagedDungeonLayout layout =
                    StagedJobGameTests.layout(pieces, compiled.lockPlan());
            final UUID id =
                    StagedDungeonGenerationManager.enqueue(
                                    level, layout, LiquidSettings.IGNORE_WATERLOGGING, KEPT)
                            .id();
            return new Fixture(id, layout, bossRoom, vault, puzzle, before, door);
        }

        @NotNull
        List<Mob> guardians(final @NotNull ServerLevel level) {
            return level.getEntitiesOfClass(
                    Mob.class,
                    AABB.of(this.layout.boundingBox()).inflate(16.0),
                    mob -> mob.entityTags().contains(EnumDungeonGuardian.TAG));
        }

        /**
         * The job records its puzzle room with the tier of its template, the theme of its variant
         * and its submit button, so the room can send a wrong-answer wave.
         */
        void assertWaveRecorded(
                final @NotNull GameTestHelper helper, final @NotNull ServerLevel level) {
            final DungeonLockSaveData data = level.getDataStorage().get(DungeonLockSaveData.TYPE);
            final long button = this.puzzle.position().offset(1, 3, 9).asLong();
            helper.assertTrue(
                    data.puzzleRooms().stream()
                            .anyMatch(
                                    room ->
                                            room.tier() == 1
                                                    && room.theme().equals("sculk")
                                                    && room.submit().equals(Optional.of(button))),
                    "The staged job must record the puzzle room's tier, theme and button: "
                            + data.puzzleRooms());
        }

        int taggedFrames(final @NotNull ServerLevel level) {
            return level.getEntitiesOfClass(
                            ItemFrame.class,
                            AABB.of(this.puzzle.boundingBox()).inflate(1.0),
                            frame ->
                                    frame.entityTags()
                                            .contains(StagedPlacementContext.JOB_TAG + this.id))
                    .size();
        }

        void lootChest(final @NotNull ServerLevel level) {
            final ChestBlockEntity chest = this.bossChest(level);
            chest.setLootTable(null);
            chest.clearContent();
            chest.setChanged();
        }

        void assertLooted(final @NotNull GameTestHelper helper, final @NotNull ServerLevel level) {
            final List<ChestBlockEntity> chests = chests(level, this.bossRoom.boundingBox());
            helper.assertTrue(
                    chests.stream()
                            .anyMatch(chest -> chest.getLootTable() == null && chest.isEmpty()),
                    "A looted chest must stay empty, not refill");
        }

        void unlockDoor(final @NotNull GameTestHelper helper, final @NotNull ServerLevel level) {
            final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            // The door opens only for the Boss Key bound to it, which the vault holds.
            final BlockPos vaultChest =
                    BlockPos.of(
                            this.layout.lockPlan().keySources().stream()
                                    .filter(DungeonLockPlan::isBossKeyVault)
                                    .findFirst()
                                    .orElseThrow()
                                    .pos());
            final ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(vaultChest);
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                if (EnumDungeonKeyType.BOSS.matches(chest.getItem(slot))) {
                    player.getInventory().add(chest.removeItemNoUpdate(slot));
                }
            }
            DungeonLockManager.useBlock(player, level, this.door);
            helper.assertTrue(
                    level.getBlockState(this.door).getValue(DoorBlock.OPEN),
                    "The boss key must open the door");
        }

        void assertDoorOpen(
                final @NotNull GameTestHelper helper, final @NotNull ServerLevel level) {
            helper.assertTrue(
                    level.getBlockState(this.door).is(Blocks.IRON_DOOR)
                            && level.getBlockState(this.door).getValue(DoorBlock.OPEN)
                            && !DungeonLockManager.isDoorLocked(level, this.door),
                    "An unlocked door must stay open and unlocked");
        }

        @NotNull
        BlockPos wallPos(final @NotNull ServerLevel level) {
            final BoundingBox box = this.bossRoom.boundingBox();
            for (final BlockPos pos :
                    BlockPos.betweenClosed(
                            box.minX(),
                            box.minY(),
                            box.minZ(),
                            box.maxX(),
                            box.maxY(),
                            box.maxZ())) {
                final BlockState state = level.getBlockState(pos);
                if (state.is(Blocks.COBBLESTONE)
                        || state.is(Blocks.STONE_BRICKS)
                        || state.is(Blocks.MOSSY_COBBLESTONE)) {
                    return pos.immutable();
                }
            }
            throw new AssertionError("The boss room must have a stone wall");
        }

        @NotNull
        BlockPos breakWall(final @NotNull ServerLevel level) {
            final BlockPos pos = this.wallPos(level);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), UPDATE_SILENTLY);
            return pos;
        }

        void revertBossRoom(final @NotNull ServerLevel level) {
            this.bossRoomBefore.forEach(
                    (pos, state) -> {
                        level.removeBlockEntity(pos);
                        level.setBlock(pos, state, UPDATE_SILENTLY);
                    });
            this.unmarkBossRoom(level);
        }

        void unmarkBossRoom(final @NotNull ServerLevel level) {
            final int index = this.layout.pieces().indexOf(this.bossRoom);
            for (final long chunk : chunks(this.bossRoom.boundingBox())) {
                DungeonChunkLedger.unmark(
                        level.getChunk(ChunkPos.getX(chunk), ChunkPos.getZ(chunk)), this.id, index);
            }
        }

        void assertBossRoomPlaced(
                final @NotNull GameTestHelper helper, final @NotNull ServerLevel level) {
            helper.assertTrue(
                    level.getBlockState(this.door).is(Blocks.IRON_DOOR)
                            && DungeonLockManager.isDoorLocked(level, this.door),
                    "The lost boss room must be placed again with its door locked");
            helper.assertTrue(
                    chests(level, this.bossRoom.boundingBox()).stream()
                                    .filter(chest -> chest.getLootTable() != null)
                                    .count()
                            == 2,
                    "The lost boss room must get its two loot chests back");
        }

        void assertNoTickets(
                final @NotNull GameTestHelper helper, final @NotNull ServerLevel level) {
            helper.assertTrue(
                    StagedDungeonGenerationManager.heldChunks(level, this.id) == 0,
                    "The finished job must hold no tickets");
            for (final long chunk : chunks(this.layout.boundingBox())) {
                helper.assertTrue(
                        !hasStagedTicket(level, chunk),
                        "No PD ticket may remain at " + ChunkPos.unpack(chunk));
            }
        }

        void clear(final @NotNull ServerLevel level) {
            this.guardians(level).forEach(Entity::discard);
            StagedDungeonGenerationManager.forget(level, this.layout.boundingBox());
            for (final StagedDungeonPieceSpec piece :
                    List.of(this.vault, this.bossRoom, this.puzzle)) {
                releaseChunks(level, piece.boundingBox());
            }
        }

        private @NotNull ChestBlockEntity bossChest(final @NotNull ServerLevel level) {
            return chests(level, this.bossRoom.boundingBox()).stream()
                    .filter(chest -> chest.getLootTable() != null)
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("The boss room must hold a loot chest"));
        }
    }

    private static @NotNull StagedDungeonPieceSpec framePuzzle(
            final @NotNull ServerLevel level, final @NotNull BlockPos origin) {
        final ResourceKey<StructureTemplatePool> poolKey =
                RegistryKeyUtils.create(
                        Registries.TEMPLATE_POOL,
                        RegistryKeyUtils.getKeyString(
                                        EnumDungeonTheme.SCULK, EnumDungeonTier.TIER_1)
                                + "/hallway/room");
        final StructurePoolElement element =
                level
                        .registryAccess()
                        .lookupOrThrow(Registries.TEMPLATE_POOL)
                        .getOrThrow(poolKey)
                        .value()
                        .getShuffledTemplates(RandomSource.create(0))
                        .stream()
                        .filter(
                                candidate ->
                                        candidate instanceof VariantSinglePoolElement variant
                                                && variant.templateLocation()
                                                        .equals(
                                                                DungeonPuzzleRooms.EnumPuzzle.FRAMES
                                                                        .template()))
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        new AssertionError(
                                                "The sculk room pool must offer the frame puzzle"));
        final BoundingBox box =
                element.getBoundingBox(level.getStructureTemplateManager(), origin, Rotation.NONE);
        return new StagedDungeonPieceSpec(element, origin, Rotation.NONE, box, 0);
    }

    private static @NotNull List<StagedDungeonPieceSpec> pieces(
            final @NotNull StagedDungeonLayout layout, final @NotNull Identifier template) {
        return layout.pieces().stream()
                .filter(
                        piece ->
                                piece.element() instanceof VariantSinglePoolElement variant
                                        && variant.templateLocation().equals(template))
                .toList();
    }

    private static @NotNull List<ChestBlockEntity> chests(
            final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        final List<ChestBlockEntity> chests = new ArrayList<>();
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
                chests.add(chest);
            }
        }
        return chests;
    }

    /** A fresh region for one test, far from the test grid and from other tests. */
    private static @NotNull BlockPos region(final @NotNull ServerLevel level, final int y) {
        final int slot = REGIONS.getAndIncrement();
        return new BlockPos(REGION_X - REGION_SPACING * slot, y, 20480 + 512 * (slot % 8));
    }

    private static @NotNull UUID enqueue(
            final @NotNull GameTestHelper helper,
            final @NotNull ServerLevel level,
            final @NotNull List<StagedDungeonPieceSpec> pieces,
            final @NotNull DungeonLockPlan plan) {
        final EnqueueResult result =
                StagedDungeonGenerationManager.enqueue(
                        level, layout(pieces, plan), LiquidSettings.IGNORE_WATERLOGGING, KEPT);
        helper.assertTrue(result.accepted(), "The job must be accepted: " + result.rejection());
        return result.id();
    }

    private static @NotNull StagedDungeonLayout layout(
            final @NotNull List<StagedDungeonPieceSpec> pieces,
            final @NotNull DungeonLockPlan plan) {
        final BoundingBox bounds = bounds(pieces);
        return new StagedDungeonLayout(
                ChunkPos.containing(pieces.getFirst().position()),
                pieces.getFirst().position(),
                bounds,
                pieces,
                plan,
                List.of());
    }

    /** The level's unfinished jobs, for failure messages: which job holds up which. */
    private static @NotNull String describeJobs(final @NotNull ServerLevel level) {
        final StringBuilder text = new StringBuilder(" [jobs:");
        for (final JobView job : StagedDungeonGenerationManager.jobs(level)) {
            if (job.state() == EnumJobState.COMPLETE) {
                continue;
            }
            text.append(' ')
                    .append(job.id().toString(), 0, 8)
                    .append(' ')
                    .append(job.state())
                    .append(' ')
                    .append(job.placedPieces())
                    .append('/')
                    .append(job.totalPieces())
                    .append(job.options().callerDrivesBudget() ? " caller" : "")
                    .append(" held=")
                    .append(StagedDungeonGenerationManager.heldChunks(level, job.id()))
                    .append(" at ")
                    .append(job.bounds().getCenter().toShortString())
                    .append(';');
        }
        return text.append(']').toString();
    }

    private static @NotNull EnumJobState state(
            final @NotNull ServerLevel level, final @NotNull UUID id) {
        return StagedDungeonGenerationManager.job(level, id)
                .map(JobView::state)
                .orElse(EnumJobState.CANCELLED);
    }

    /**
     * The smallest piece of a tier-1 cobblestone layout that fits in one chunk, moved to {@code
     * origin}.
     */
    private static @NotNull StagedDungeonPieceSpec smallPiece(
            final @NotNull ServerLevel level, final @NotNull BlockPos origin) {
        final StagedDungeonPieceSpec piece =
                tier1Pieces(level).stream()
                        .filter(
                                candidate ->
                                        candidate.boundingBox().getXSpan() <= 12
                                                && candidate.boundingBox().getZSpan() <= 12)
                        .min(
                                Comparator.comparingInt(
                                        candidate ->
                                                candidate.boundingBox().getXSpan()
                                                        * candidate.boundingBox().getZSpan()))
                        .orElseThrow(
                                () ->
                                        new AssertionError(
                                                "A tier-1 layout must have a piece that fits in a"
                                                        + " chunk"));
        final int chunkMinX =
                SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(origin.getX())) + 2;
        final int chunkMinZ =
                SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(origin.getZ())) + 2;
        final BoundingBox box = piece.boundingBox();
        return moved(
                piece, chunkMinX - box.minX(), origin.getY() - box.minY(), chunkMinZ - box.minZ());
    }

    /**
     * The largest tier-1 piece at least {@code minXSpan} wide that fits in one chunk along z, moved
     * to {@code origin}.
     */
    private static @NotNull StagedDungeonPieceSpec largestPiece(
            final @NotNull ServerLevel level, final @NotNull BlockPos origin, final int minXSpan) {
        final StagedDungeonPieceSpec piece =
                tier1Pieces(level).stream()
                        .filter(
                                candidate ->
                                        candidate.boundingBox().getXSpan() >= minXSpan
                                                && candidate.boundingBox().getXSpan() <= 16
                                                && candidate.boundingBox().getZSpan() <= 12)
                        .max(
                                Comparator.comparingInt(
                                        candidate -> candidate.boundingBox().getXSpan()))
                        .orElseThrow(
                                () ->
                                        new AssertionError(
                                                "A tier-1 layout must have a piece at least "
                                                        + minXSpan
                                                        + " wide"));
        final int chunkMinZ =
                SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(origin.getZ())) + 2;
        final BoundingBox box = piece.boundingBox();
        return moved(
                piece,
                origin.getX() - box.minX(),
                origin.getY() - box.minY(),
                chunkMinZ - box.minZ());
    }

    private static @NotNull List<StagedDungeonPieceSpec> tier1Pieces(
            final @NotNull ServerLevel level) {
        return GenerateDungeonCommand.compileLayout(
                        level,
                        EnumDungeonTheme.COBBLESTONE,
                        EnumDungeonTier.TIER_1,
                        EnumDungeonTier.TIER_1.size,
                        new BlockPos(0, 64, 0))
                .orElseThrow(() -> new AssertionError("A tier-1 layout must compile"))
                .pieces();
    }

    private static @NotNull StagedDungeonPieceSpec moved(
            final @NotNull StagedDungeonPieceSpec piece, final int dx, final int dy, final int dz) {
        return new StagedDungeonPieceSpec(
                piece.element(),
                piece.position().offset(dx, dy, dz),
                piece.rotation(),
                piece.boundingBox().moved(dx, dy, dz),
                piece.groundLevelDelta(),
                piece.startPiece());
    }

    private static @NotNull BoundingBox bounds(final @NotNull List<StagedDungeonPieceSpec> pieces) {
        return BoundingBox.encapsulatingBoxes(
                        pieces.stream().map(StagedDungeonPieceSpec::boundingBox).toList())
                .orElseThrow();
    }

    private static @NotNull List<Long> chunks(final @NotNull BoundingBox box) {
        final List<Long> chunks = new ArrayList<>();
        for (int x = SectionPos.blockToSectionCoord(box.minX());
                x <= SectionPos.blockToSectionCoord(box.maxX());
                x++) {
            for (int z = SectionPos.blockToSectionCoord(box.minZ());
                    z <= SectionPos.blockToSectionCoord(box.maxZ());
                    z++) {
                chunks.add(ChunkPos.pack(x, z));
            }
        }
        return chunks;
    }

    private static void loadChunks(
            final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        for (final long chunk : chunks(box)) {
            level.getChunk(ChunkPos.getX(chunk), ChunkPos.getZ(chunk));
        }
    }

    /**
     * Loads the chunks now and holds them (and their neighbours) with a vanilla player-loading
     * ticket until {@link #releaseChunks}. GameTest servers sprint, so a test whose subject is not
     * chunk loading must not wait for asynchronous loads against its tick deadline. The ticket is
     * neither forced nor PD's, so the ticket assertions still see only PD's own.
     */
    static void holdChunks(final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        for (final long chunk : chunks(box)) {
            level.getChunkSource()
                    .addTicketWithRadius(TicketType.PLAYER_LOADING, ChunkPos.unpack(chunk), 1);
        }
        loadChunks(level, box);
    }

    /**
     * Gives asynchronous entity loading wall-clock time by padding the tick to a real server's 50
     * ms. GameTest servers do not wait between ticks, and parts that spawn entities (or come from
     * elements other than PD's) wait for their chunks' entities, which are read on an I/O thread;
     * without pacing, a busy machine can spend a test's whole tick budget in about a second.
     */
    private static void pace() {
        LockSupport.parkNanos(50_000_000L);
    }

    static void releaseChunks(final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        for (final long chunk : chunks(box)) {
            level.getChunkSource()
                    .removeTicketWithRadius(TicketType.PLAYER_LOADING, ChunkPos.unpack(chunk), 1);
        }
    }

    private static @NotNull Map<BlockPos, BlockState> states(
            final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        final Map<BlockPos, BlockState> states = new HashMap<>();
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            states.put(pos.immutable(), level.getBlockState(pos));
        }
        return states;
    }

    /**
     * A position inside {@code piece} that its template fills with a solid block, found by pasting
     * a copy 96 blocks higher.
     */
    private static @NotNull BlockPos writtenPos(
            final @NotNull ServerLevel level, final @NotNull StagedDungeonPieceSpec piece) {
        final StagedDungeonPieceSpec copy = moved(piece, 0, 96, 0);
        StagedDungeonGenerationManager.placeSynchronously(
                level, List.of(copy), LiquidSettings.IGNORE_WATERLOGGING);
        final BoundingBox box = copy.boundingBox();
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (!level.getBlockState(pos).isAir()) {
                return pos.below(96).immutable();
            }
        }
        throw new AssertionError("The piece's template must place a solid block");
    }

    private static boolean hasStagedTicket(final @NotNull ServerLevel level, final long chunk) {
        return DungeonChunkTickets.hasTicket(level, chunk);
    }
}

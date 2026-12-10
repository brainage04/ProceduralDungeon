package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockManager;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockPlan;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager.EnumJobState;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager.JobOptions;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager.JobView;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * One staged dungeon: the immutable layout, stored once, and a cursor over its pieces. The unit of
 * work is one (piece, chunk) part: the piece is pasted clipped to one chunk and the chunk's {@link
 * DungeonChunkLedger} marker is set in the same step, so a resumed job skips every part already in
 * the world.
 */
final class StagedDungeonJob {
    /**
     * Chunks a running job keeps loaded ahead of its cursor (all chunks of the current piece are
     * always held).
     */
    static final int WINDOW_CHUNKS = 16;

    /** Pieces the window looks ahead at most, for layouts whose pieces share few chunks. */
    static final int WINDOW_PIECES = 64;

    /**
     * A part whose chunk saw this many ticks of player presence since it entered the window is left
     * alone: players may have built there while the job waited (restart, stall or a starved
     * budget).
     */
    static final long PLAYER_PRESENCE_LIMIT_TICKS = SharedConstants.TICKS_PER_MINUTE;

    /** Placement attempts of one part that end in an exception before the job is marked failed. */
    static final int MAX_ATTEMPTS = 3;

    private static final @NotNull Codec<Long2LongOpenHashMap> BASELINE_CODEC =
            Codec.LONG
                    .listOf()
                    .xmap(
                            flat -> {
                                final Long2LongOpenHashMap map =
                                        new Long2LongOpenHashMap(flat.size() / 2);
                                for (int i = 0; i + 1 < flat.size(); i += 2) {
                                    map.put(flat.get(i).longValue(), flat.get(i + 1).longValue());
                                }
                                return map;
                            },
                            map -> {
                                final List<Long> flat = new ArrayList<>(map.size() * 2);
                                map.long2LongEntrySet()
                                        .forEach(
                                                entry -> {
                                                    flat.add(entry.getLongKey());
                                                    flat.add(entry.getLongValue());
                                                });
                                return flat;
                            });

    static final @NotNull Codec<StagedDungeonJob> CODEC =
            RecordCodecBuilder.create(
                    instance ->
                            instance.group(
                                            UUIDUtil.STRING_CODEC
                                                    .fieldOf("id")
                                                    .forGetter(job -> job.id),
                                            Codec.LONG
                                                    .fieldOf("start_chunk")
                                                    .forGetter(job -> job.startChunk.pack()),
                                            StagedDungeonPieceSpec.CODEC
                                                    .listOf()
                                                    .fieldOf("pieces")
                                                    .forGetter(job -> job.pieces),
                                            LiquidSettings.CODEC
                                                    .optionalFieldOf(
                                                            "liquid_settings",
                                                            LiquidSettings.IGNORE_WATERLOGGING)
                                                    .forGetter(job -> job.liquidSettings),
                                            DungeonLockPlan.CODEC
                                                    .optionalFieldOf(
                                                            "lock_plan", DungeonLockPlan.EMPTY)
                                                    .forGetter(job -> job.lockPlan),
                                            Codec.BOOL
                                                    .optionalFieldOf("tracked", false)
                                                    .forGetter(job -> job.tracked),
                                            Codec.BOOL
                                                    .optionalFieldOf("retain", false)
                                                    .forGetter(job -> job.retain),
                                            JobOptions.CODEC
                                                    .optionalFieldOf("options", JobOptions.DEFAULT)
                                                    .forGetter(job -> job.options),
                                            Codec.INT
                                                    .optionalFieldOf("cursor", 0)
                                                    .forGetter(job -> job.cursor),
                                            EnumJobState.CODEC
                                                    .optionalFieldOf("state", EnumJobState.RUNNING)
                                                    .forGetter(job -> job.state),
                                            Codec.STRING
                                                    .optionalFieldOf("failure")
                                                    .forGetter(
                                                            job ->
                                                                    Optional.ofNullable(
                                                                            job.failure)),
                                            Codec.INT
                                                    .optionalFieldOf("skipped_parts", 0)
                                                    .forGetter(job -> job.skippedParts),
                                            BASELINE_CODEC
                                                    .optionalFieldOf("presence_baselines")
                                                    .forGetter(
                                                            job ->
                                                                    job.presenceBaselines.isEmpty()
                                                                            ? Optional.empty()
                                                                            : Optional.of(
                                                                                    job.presenceBaselines)))
                                    .apply(instance, StagedDungeonJob::decoded));

    final @NotNull UUID id;
    final @NotNull ChunkPos startChunk;
    final @NotNull List<StagedDungeonPieceSpec> pieces;
    final @NotNull LiquidSettings liquidSettings;
    final @NotNull DungeonLockPlan lockPlan;
    final boolean tracked;

    /**
     * Keep the record after it completes or is cancelled (API jobs), so its state stays queryable
     * until forgotten.
     */
    final boolean retain;

    final @NotNull JobOptions options;
    final @NotNull BoundingBox bounds;
    private int cursor;
    private @NotNull EnumJobState state;
    private @Nullable String failure;
    private int skippedParts;

    /** Inhabited time of each chunk when it entered the job's window. */
    private final @NotNull Long2LongOpenHashMap presenceBaselines;

    /**
     * What this build's placement made of each position. Collected as the pieces are placed and
     * kept in memory only, so a build read back after a restart has an empty record.
     */
    private final @NotNull DungeonBlockRecords blockRecords = new DungeonBlockRecords();

    private final @NotNull LongSet heldChunks = new LongOpenHashSet();
    private final @NotNull LongSet unbaselinedChunks = new LongOpenHashSet();
    private final @NotNull LongSet currentPieceDone = new LongOpenHashSet();
    private int windowCursor = -1;
    private int attempts;
    private final @NotNull RandomSource placementRandom = RandomSource.create(0L);

    /**
     * Each piece's closures ({@link DungeonDoorways}), worked out from the layout when the first
     * part is placed; a job read back after a restart works them out again, to the same cells.
     */
    private @Nullable List<List<BlockPos>> closures;

    StagedDungeonJob(
            final @NotNull UUID id,
            final @NotNull ChunkPos startChunk,
            final @NotNull List<StagedDungeonPieceSpec> pieces,
            final @NotNull LiquidSettings liquidSettings,
            final @NotNull DungeonLockPlan lockPlan,
            final boolean tracked,
            final boolean retain,
            final @NotNull JobOptions options) {
        this(
                id,
                startChunk,
                pieces,
                liquidSettings,
                lockPlan,
                tracked,
                retain,
                options,
                0,
                EnumJobState.RUNNING,
                null,
                0,
                new Long2LongOpenHashMap());
    }

    private StagedDungeonJob(
            final @NotNull UUID id,
            final @NotNull ChunkPos startChunk,
            final @NotNull List<StagedDungeonPieceSpec> pieces,
            final @NotNull LiquidSettings liquidSettings,
            final @NotNull DungeonLockPlan lockPlan,
            final boolean tracked,
            final boolean retain,
            final @NotNull JobOptions options,
            final int cursor,
            final @NotNull EnumJobState state,
            final @Nullable String failure,
            final int skippedParts,
            final @NotNull Long2LongOpenHashMap presenceBaselines) {
        if (pieces.isEmpty()) {
            throw new IllegalArgumentException("A staged dungeon job needs at least one piece");
        }
        this.id = id;
        this.startChunk = startChunk;
        this.pieces = List.copyOf(pieces);
        this.liquidSettings = liquidSettings;
        this.lockPlan = lockPlan;
        this.tracked = tracked;
        this.retain = retain;
        this.options = options;
        this.bounds =
                BoundingBox.encapsulatingBoxes(
                                this.pieces.stream()
                                        .map(StagedDungeonPieceSpec::boundingBox)
                                        .toList())
                        .orElseThrow();
        this.cursor = Math.clamp(cursor, 0, this.pieces.size());
        this.state = state;
        this.failure = failure;
        this.skippedParts = skippedParts;
        this.presenceBaselines = presenceBaselines;
    }

    private static @NotNull StagedDungeonJob decoded(
            final @NotNull UUID id,
            final long startChunk,
            final @NotNull List<StagedDungeonPieceSpec> pieces,
            final @NotNull LiquidSettings liquidSettings,
            final @NotNull DungeonLockPlan lockPlan,
            final boolean tracked,
            final boolean retain,
            final @NotNull JobOptions options,
            final int cursor,
            final @NotNull EnumJobState state,
            final @NotNull Optional<String> failure,
            final int skippedParts,
            final @NotNull Optional<Long2LongOpenHashMap> presenceBaselines) {
        return new StagedDungeonJob(
                id,
                ChunkPos.unpack(startChunk),
                pieces,
                liquidSettings,
                lockPlan,
                tracked,
                retain,
                options,
                cursor,
                state,
                failure.orElse(null),
                skippedParts,
                presenceBaselines.orElseGet(Long2LongOpenHashMap::new));
    }

    @NotNull
    EnumJobState state() {
        return this.state;
    }

    int cursor() {
        return this.cursor;
    }

    @Nullable
    String failure() {
        return this.failure;
    }

    int skippedParts() {
        return this.skippedParts;
    }

    int remainingPieces() {
        return this.state == EnumJobState.RUNNING ? this.pieces.size() - this.cursor : 0;
    }

    @NotNull
    JobView view() {
        return new JobView(
                this.id,
                this.state,
                this.cursor,
                this.pieces.size(),
                this.bounds,
                this.failure,
                this.options,
                this.retain);
    }

    @NotNull
    DungeonBlockRecords blockRecords() {
        return this.blockRecords;
    }

    private static boolean isPuzzleRoom(final @NotNull StagedDungeonPieceSpec piece) {
        return piece.element() instanceof VariantSinglePoolElement variant
                && DungeonPuzzleRooms.isPuzzle(variant.templateLocation());
    }

    private static boolean isProgressionRoom(final @NotNull StagedDungeonPieceSpec piece) {
        if (!(piece.element() instanceof VariantSinglePoolElement variant)) {
            return false;
        }
        final Identifier template = variant.templateLocation();
        return template.equals(DungeonProgressionRooms.BOSS_ROOM)
                || template.equals(DungeonProgressionRooms.BOSS_KEY_VAULT)
                || template.equals(DungeonProgressionRooms.MINIBOSS_ROOM);
    }

    /**
     * After an unclean shutdown the record may be older or newer than the chunks, so walk every
     * part again; the markers skip what the chunks already hold. A kept completed job is checked
     * the same way, since its chunks may have lost parts it placed.
     */
    void rewindForUncleanShutdown() {
        if (this.state == EnumJobState.RUNNING || this.state == EnumJobState.COMPLETE) {
            this.state = EnumJobState.RUNNING;
            this.cursor = 0;
            this.currentPieceDone.clear();
            this.windowCursor = -1;
        }
    }

    /** Places at most one (piece, chunk) part. */
    @NotNull
    EnumStepResult step(final @NotNull ServerLevel level) {
        if (this.state != EnumJobState.RUNNING) {
            return EnumStepResult.IDLE;
        }
        if (this.cursor >= this.pieces.size()) {
            this.complete(level);
            return EnumStepResult.FINISHED;
        }

        this.updateWindow(level);
        this.recordPendingBaselines(level);
        final StagedDungeonPieceSpec piece = this.pieces.get(this.cursor);
        final BoundingBox box = piece.boundingBox();
        if (isPuzzle(piece)) {
            return this.stepWholePiece(level, piece, box);
        }

        boolean waiting = false;
        final int minChunkX = SectionPos.blockToSectionCoord(box.minX());
        final int maxChunkX = SectionPos.blockToSectionCoord(box.maxX());
        final int minChunkZ = SectionPos.blockToSectionCoord(box.minZ());
        final int maxChunkZ = SectionPos.blockToSectionCoord(box.maxZ());
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                final long packed = ChunkPos.pack(chunkX, chunkZ);
                if (this.currentPieceDone.contains(packed)) {
                    continue;
                }
                final LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null) {
                    waiting = true;
                    continue;
                }
                if (DungeonChunkLedger.isPlaced(chunk, this.id, this.cursor)) {
                    this.currentPieceDone.add(packed);
                    continue;
                }
                if (this.playersChanged(chunk, packed)) {
                    this.skipPart(packed);
                    continue;
                }
                final BoundingBox part = clip(box, chunkX, chunkZ);
                // A part that spawns entities waits for the chunk's entities, so a replay finds the
                // tagged spawns it already made instead of spawning twice.
                if (!level.areEntitiesLoaded(packed) && spawnsEntities(level, piece, part)) {
                    waiting = true;
                    continue;
                }
                return this.placePart(level, piece, chunk, part, List.of(chunk));
            }
        }

        if (waiting) {
            return EnumStepResult.WAITING;
        }
        this.advance(level);
        return EnumStepResult.PLACED;
    }

    private static boolean spawnsEntities(
            final @NotNull ServerLevel level,
            final @NotNull StagedDungeonPieceSpec piece,
            final @NotNull BoundingBox part) {
        // Elements other than PD's own may place template entities PD cannot recognise: wait.
        return !(piece.element() instanceof VariantSinglePoolElement variant)
                || variant.spawnsEntitiesIn(
                        level.getServer().getStructureTemplateManager(),
                        piece.position(),
                        piece.rotation(),
                        part);
    }

    /**
     * Puzzle rooms settle redstone across the whole room, so they are placed in one call once every
     * chunk is loaded. After a crash that kept only some of the room's chunks, the missing parts
     * are placed and the whole room is settled again.
     */
    private @NotNull EnumStepResult stepWholePiece(
            final @NotNull ServerLevel level,
            final @NotNull StagedDungeonPieceSpec piece,
            final @NotNull BoundingBox box) {
        final List<LevelChunk> chunks = new ArrayList<>();
        final int minChunkX = SectionPos.blockToSectionCoord(box.minX());
        final int maxChunkX = SectionPos.blockToSectionCoord(box.maxX());
        final int minChunkZ = SectionPos.blockToSectionCoord(box.minZ());
        final int maxChunkZ = SectionPos.blockToSectionCoord(box.maxZ());
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                final LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null || !level.areEntitiesLoaded(ChunkPos.pack(chunkX, chunkZ))) {
                    return EnumStepResult.WAITING;
                }
                chunks.add(chunk);
            }
        }

        final List<LevelChunk> missing = new ArrayList<>(chunks.size());
        for (final LevelChunk chunk : chunks) {
            final long packed = chunk.getPos().pack();
            if (!DungeonChunkLedger.isPlaced(chunk, this.id, this.cursor)) {
                if (this.playersChanged(chunk, packed)) {
                    this.skipPart(packed);
                } else {
                    missing.add(chunk);
                }
            }
        }
        if (missing.isEmpty()) {
            this.advance(level);
            return EnumStepResult.PLACED;
        }
        if (missing.size() == chunks.size()) {
            return this.placePart(level, piece, null, box, missing);
        }

        for (final LevelChunk chunk : missing) {
            final EnumStepResult result =
                    this.placePart(
                            level,
                            piece,
                            chunk,
                            clip(box, chunk.getPos().x(), chunk.getPos().z()),
                            List.of(chunk));
            if (result != EnumStepResult.PLACED) {
                return result;
            }
        }
        if (piece.element() instanceof VariantSinglePoolElement variant
                && DungeonPuzzleRooms.isPuzzle(variant.templateLocation())) {
            DungeonPuzzleRooms.finishPlacement(
                    level,
                    box,
                    StagedPlacementContext.fightTier(
                            DungeonPuzzleRooms.tierOf(variant.templateLocation()),
                            this.options.tier()),
                    EnumDungeonTheme.variantTheme(variant.variant()));
        } else {
            DungeonPuzzleRooms.finishPlacement(level, box);
        }
        return EnumStepResult.PLACED;
    }

    private @NotNull EnumStepResult placePart(
            final @NotNull ServerLevel level,
            final @NotNull StagedDungeonPieceSpec piece,
            final @Nullable LevelChunk single,
            final @NotNull BoundingBox box,
            final @NotNull List<LevelChunk> chunks) {
        final boolean placed;
        final boolean puzzle = isPuzzleRoom(piece);
        final boolean protectedRoom = puzzle || isProgressionRoom(piece);
        final List<BlockPos> functional = new ArrayList<>();
        try {
            placed =
                    StagedDungeonGenerationManager.placePiece(
                            level,
                            piece,
                            box,
                            this.closures(level).get(this.cursor),
                            this.liquidSettings,
                            this.placementRandom,
                            new StagedPlacementContext(
                                    this.id,
                                    this.cursor,
                                    AABB.of(this.bounds),
                                    this.blockRecords,
                                    puzzle,
                                    protectedRoom,
                                    functional,
                                    this.options.tier()));
        } catch (RuntimeException exception) {
            this.attempts++;
            ProceduralDungeon.LOGGER.warn(
                    "Staged dungeon job {} piece {} ({}) threw on attempt {} of {}.",
                    this.id,
                    this.cursor,
                    templateName(piece),
                    this.attempts,
                    MAX_ATTEMPTS,
                    exception);
            if (this.attempts >= MAX_ATTEMPTS) {
                this.fail(
                        level,
                        "piece %d (%s) threw %s"
                                .formatted(this.cursor, templateName(piece), exception));
                return EnumStepResult.FAILED;
            }
            return EnumStepResult.WAITING;
        }
        if (!placed) {
            this.fail(
                    level,
                    "piece %d (%s) could not be placed: its template is missing or empty"
                            .formatted(this.cursor, templateName(piece)));
            return EnumStepResult.FAILED;
        }

        this.attempts = 0;
        DungeonLockManager.applyPlanForPiece(level, this.lockPlan, box);
        // A container the lock plan protects (loot, key, scroll or encounter chest) is part of the
        // dungeon even where a free-standing workstation would be a decoration.
        for (final BlockPos pos : functional) {
            if (DungeonLockManager.isProtectedContainer(level, pos)) {
                this.blockRecords.protect(pos);
            }
        }
        for (final LevelChunk chunk : chunks) {
            final long packed = chunk.getPos().pack();
            DungeonChunkLedger.markPlaced(chunk, this.id, this.cursor);
            this.currentPieceDone.add(packed);
            // Presence counts from the job's last write into the chunk.
            this.presenceBaselines.put(packed, chunk.getInhabitedTime());
        }
        if (single == null) {
            // The whole piece is placed.
            this.advance(level);
        }
        return EnumStepResult.PLACED;
    }

    private @NotNull List<List<BlockPos>> closures(final @NotNull ServerLevel level) {
        if (this.closures == null) {
            this.closures =
                    DungeonDoorways.closures(this.pieces, level.getStructureTemplateManager());
        }
        return this.closures;
    }

    private void advance(final @NotNull ServerLevel level) {
        this.cursor++;
        this.currentPieceDone.clear();
        StagedDungeonGenerationManager.progressed(level, this);
        if (this.cursor >= this.pieces.size()) {
            this.complete(level);
        }
    }

    /**
     * A part whose chunk saw players for longer than {@link #PLAYER_PRESENCE_LIMIT_TICKS} since the
     * chunk entered the window is left alone. The baseline is taken when the chunk is first seen
     * loaded inside the window, which in normal operation is shortly before the job writes into it.
     */
    private boolean playersChanged(final @NotNull LevelChunk chunk, final long packed) {
        final long baseline = this.presenceBaselines.getOrDefault(packed, Long.MIN_VALUE);
        if (baseline == Long.MIN_VALUE) {
            this.presenceBaselines.put(packed, chunk.getInhabitedTime());
            return false;
        }
        return chunk.getInhabitedTime() - baseline > PLAYER_PRESENCE_LIMIT_TICKS;
    }

    private void recordPendingBaselines(final @NotNull ServerLevel level) {
        if (this.unbaselinedChunks.isEmpty()) {
            return;
        }
        final LongIterator iterator = this.unbaselinedChunks.iterator();
        while (iterator.hasNext()) {
            final long packed = iterator.nextLong();
            final LevelChunk chunk =
                    level.getChunkSource()
                            .getChunkNow(ChunkPos.getX(packed), ChunkPos.getZ(packed));
            if (chunk != null) {
                this.presenceBaselines.putIfAbsent(packed, chunk.getInhabitedTime());
                iterator.remove();
            }
        }
    }

    private void skipPart(final long packed) {
        this.currentPieceDone.add(packed);
        this.skippedParts++;
        ProceduralDungeon.LOGGER.warn(
                "Staged dungeon job {} left piece {} alone in chunk {}: players were there while it"
                        + " waited.",
                this.id,
                this.cursor,
                ChunkPos.unpack(packed));
    }

    private void complete(final @NotNull ServerLevel level) {
        this.state = EnumJobState.COMPLETE;
        this.releaseTickets(level);
        StagedDungeonGenerationManager.finished(level, this);
    }

    void fail(final @NotNull ServerLevel level, final @NotNull String reason) {
        this.state = EnumJobState.FAILED;
        this.failure = reason;
        this.releaseTickets(level);
        ProceduralDungeon.LOGGER.error("Staged dungeon job {} failed: {}", this.id, reason);
        StagedDungeonGenerationManager.finished(level, this);
    }

    void cancel(final @NotNull ServerLevel level) {
        if (this.state != EnumJobState.RUNNING) {
            return;
        }
        this.state = EnumJobState.CANCELLED;
        this.releaseTickets(level);
        StagedDungeonGenerationManager.finished(level, this);
    }

    /** Runs a failed job again from its cursor. */
    boolean retry() {
        if (this.state != EnumJobState.FAILED) {
            return false;
        }
        this.state = EnumJobState.RUNNING;
        this.failure = null;
        this.attempts = 0;
        this.windowCursor = -1;
        return true;
    }

    /**
     * Holds the chunks of the current piece and of following pieces up to {@link #WINDOW_CHUNKS};
     * releases the rest.
     */
    private void updateWindow(final @NotNull ServerLevel level) {
        if (this.windowCursor == this.cursor) {
            return;
        }
        this.windowCursor = this.cursor;
        final LongLinkedOpenHashSet wanted = new LongLinkedOpenHashSet();
        for (int index = this.cursor; index < this.pieces.size(); index++) {
            if (index > this.cursor
                    && (wanted.size() >= WINDOW_CHUNKS || index - this.cursor >= WINDOW_PIECES)) {
                break;
            }
            addChunks(wanted, this.pieces.get(index).boundingBox());
        }

        final LongArrayList released = new LongArrayList();
        final LongIterator held = this.heldChunks.iterator();
        while (held.hasNext()) {
            final long chunk = held.nextLong();
            if (!wanted.contains(chunk)) {
                released.add(chunk);
            }
        }
        for (int i = 0; i < released.size(); i++) {
            final long chunk = released.getLong(i);
            this.heldChunks.remove(chunk);
            this.unbaselinedChunks.remove(chunk);
            DungeonChunkTickets.release(level, chunk);
        }
        final LongIterator iterator = wanted.iterator();
        while (iterator.hasNext()) {
            final long chunk = iterator.nextLong();
            if (this.heldChunks.add(chunk)) {
                DungeonChunkTickets.acquire(level, chunk);
                if (!this.presenceBaselines.containsKey(chunk)) {
                    this.unbaselinedChunks.add(chunk);
                }
            }
        }
    }

    void releaseTickets(final @NotNull ServerLevel level) {
        final LongIterator iterator = this.heldChunks.iterator();
        while (iterator.hasNext()) {
            DungeonChunkTickets.release(level, iterator.nextLong());
        }
        this.heldChunks.clear();
        this.unbaselinedChunks.clear();
        this.windowCursor = -1;
    }

    @NotNull
    LongSet heldChunks() {
        return this.heldChunks;
    }

    /** Every chunk this job's pieces touch. */
    @NotNull
    LongSet footprint() {
        final LongSet chunks = new LongOpenHashSet();
        for (final StagedDungeonPieceSpec piece : this.pieces) {
            addChunks(chunks, piece.boundingBox());
        }
        return chunks;
    }

    private static void addChunks(final @NotNull LongSet chunks, final @NotNull BoundingBox box) {
        for (int chunkX = SectionPos.blockToSectionCoord(box.minX());
                chunkX <= SectionPos.blockToSectionCoord(box.maxX());
                chunkX++) {
            for (int chunkZ = SectionPos.blockToSectionCoord(box.minZ());
                    chunkZ <= SectionPos.blockToSectionCoord(box.maxZ());
                    chunkZ++) {
                chunks.add(ChunkPos.pack(chunkX, chunkZ));
            }
        }
    }

    private static @NotNull BoundingBox clip(
            final @NotNull BoundingBox box, final int chunkX, final int chunkZ) {
        final int minX = SectionPos.sectionToBlockCoord(chunkX);
        final int minZ = SectionPos.sectionToBlockCoord(chunkZ);
        return new BoundingBox(
                Math.max(box.minX(), minX),
                box.minY(),
                Math.max(box.minZ(), minZ),
                Math.min(box.maxX(), minX + SectionPos.SECTION_MASK),
                box.maxY(),
                Math.min(box.maxZ(), minZ + SectionPos.SECTION_MASK));
    }

    private static boolean isPuzzle(final @NotNull StagedDungeonPieceSpec piece) {
        return piece.element() instanceof VariantSinglePoolElement variant
                && DungeonPuzzleRooms.isPuzzle(variant.templateLocation());
    }

    static @NotNull String templateName(final @NotNull StagedDungeonPieceSpec piece) {
        return piece.element() instanceof VariantSinglePoolElement variant
                ? variant.templateLocation().toString()
                : piece.element().toString();
    }

    enum EnumStepResult {
        /** A part was placed (or the cursor moved past parts already in the world). */
        PLACED,
        /** Waiting for chunks or entities to load. */
        WAITING,
        FAILED,
        FINISHED,
        IDLE
    }
}

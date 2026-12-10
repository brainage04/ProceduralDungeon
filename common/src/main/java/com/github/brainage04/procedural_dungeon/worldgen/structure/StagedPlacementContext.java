package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The staged job and piece a placement belongs to. Entities the placement spawns carry {@link
 * #JOB_TAG}, {@link #PIECE_TAG} and {@link #MARKER_TAG} tags, and a spawn whose tags already exist
 * inside the dungeon is skipped, so a resumed job never adds a second guardian or frame.
 *
 * <p>It also carries the build's {@link DungeonBlockRecords} to the placement processors, and
 * whether the piece is a puzzle room or a progression room, whose free-standing blocks belong to
 * the dungeon and must not be treated as decorations.
 *
 * @param search where to look for an existing tagged entity: the dungeon's bounds (guardians can
 *     wander)
 * @param records the build's block records, or null for placements that are not tracked
 * @param puzzleRoom whether this piece is a puzzle room, whose interior players may not build in
 * @param protectedRoom whether this piece is a puzzle or progression room, whose functional blocks
 *     stay part of the dungeon
 * @param functional blocks of this piece that are workstations or containers, for the lock plan to
 *     protect after the piece is placed
 * @param tier the job's {@link StagedDungeonGenerationManager.JobOptions#tier}
 */
public record StagedPlacementContext(
        @NotNull UUID job,
        int piece,
        @NotNull AABB search,
        @Nullable DungeonBlockRecords records,
        boolean puzzleRoom,
        boolean protectedRoom,
        @NotNull List<BlockPos> functional,
        int tier) {
    public static final @NotNull String JOB_TAG = "procedural_dungeon.job=";
    public static final @NotNull String PIECE_TAG = "procedural_dungeon.piece=";
    public static final @NotNull String MARKER_TAG = "procedural_dungeon.marker=";

    private static final @NotNull ThreadLocal<StagedPlacementContext> CURRENT = new ThreadLocal<>();

    /** How many templates placed whole this thread is placing: one, or none. */
    private static final @NotNull ThreadLocal<Integer> WHOLE_TEMPLATES =
            ThreadLocal.withInitial(() -> 0);

    /** How many puzzle room templates this thread is placing: one, or none. */
    private static final @NotNull ThreadLocal<Integer> PUZZLE_TEMPLATES =
            ThreadLocal.withInitial(() -> 0);

    public static @Nullable StagedPlacementContext current() {
        return CURRENT.get();
    }

    static void set(final @Nullable StagedPlacementContext context) {
        if (context == null) {
            CURRENT.remove();
        } else {
            CURRENT.set(context);
        }
    }

    /**
     * The tier a piece built from {@code builtTier}'s rooms fights at in a job of {@code jobTier}:
     * the job's tier when it is deeper than any tier with rooms of its own ({@link
     * ProceduralDungeonApi#MAX_BUILT_TIER}), otherwise the piece's own.
     */
    public static int fightTier(final int builtTier, final int jobTier) {
        return jobTier > ProceduralDungeonApi.MAX_BUILT_TIER ? jobTier : builtTier;
    }

    /** {@link #fightTier(int, int)} for the placement running on this thread, if any. */
    public static int fightTier(final int builtTier) {
        final StagedPlacementContext context = CURRENT.get();
        return context == null ? builtTier : fightTier(builtTier, context.tier);
    }

    /** The records of the placement running on this thread, or null. */
    public static @Nullable DungeonBlockRecords currentRecords() {
        final StagedPlacementContext context = CURRENT.get();
        return context == null ? null : context.records;
    }

    /** Whether the piece being placed on this thread is a puzzle room. */
    public static boolean placingInPuzzleRoom() {
        final StagedPlacementContext context = CURRENT.get();
        return context != null && context.puzzleRoom;
    }

    /**
     * Runs {@code placement} with this thread marked as placing a template whole, whether or not a
     * staged job runs it: nothing in it rots. That is a puzzle room, whose machine only works
     * complete, and a piece {@link EnumDungeonPieceKind#placedWhole}.
     */
    public static <T> T placingWholeTemplate(final @NotNull Supplier<T> placement) {
        WHOLE_TEMPLATES.set(WHOLE_TEMPLATES.get() + 1);
        try {
            return placement.get();
        } finally {
            WHOLE_TEMPLATES.set(WHOLE_TEMPLATES.get() - 1);
        }
    }

    /** Whether this thread is placing a template whole, staged or not. */
    public static boolean placingWholeTemplate() {
        return WHOLE_TEMPLATES.get() > 0 || placingInPuzzleRoom();
    }

    /**
     * Runs {@code placement} with this thread marked as placing a puzzle room's template, whether
     * or not a staged job runs it. {@code /generatedungeon} and the tests place without a job, so
     * {@link #placingInPuzzleRoom} alone misses their puzzle rooms.
     */
    public static <T> T placingPuzzleTemplate(final @NotNull Supplier<T> placement) {
        PUZZLE_TEMPLATES.set(PUZZLE_TEMPLATES.get() + 1);
        try {
            return placement.get();
        } finally {
            PUZZLE_TEMPLATES.set(PUZZLE_TEMPLATES.get() - 1);
        }
    }

    /** Whether this thread is placing a puzzle room's template, staged or not. */
    public static boolean placingPuzzleTemplate() {
        return PUZZLE_TEMPLATES.get() > 0 || placingInPuzzleRoom();
    }

    /** Whether the piece being placed on this thread is a puzzle or progression room. */
    public static boolean placingInProtectedRoom() {
        final StagedPlacementContext context = CURRENT.get();
        return context != null && context.protectedRoom;
    }

    /** Notes a workstation or container of the piece being placed, for the lock plan. */
    public static void noteFunctional(final @NotNull BlockPos pos) {
        final StagedPlacementContext context = CURRENT.get();
        if (context != null) {
            context.functional.add(pos.immutable());
        }
    }

    /**
     * Whether an entity spawned for data marker {@code marker} of this placement already exists.
     */
    boolean spawned(final @NotNull ServerLevel level, final int marker) {
        final Set<String> wanted =
                Set.of(JOB_TAG + this.job, PIECE_TAG + this.piece, MARKER_TAG + marker);
        return !level.getEntities(
                        (Entity) null,
                        this.search,
                        entity -> entity.entityTags().containsAll(wanted))
                .isEmpty();
    }

    void tag(final @NotNull Entity entity, final int marker) {
        entity.addTag(JOB_TAG + this.job);
        entity.addTag(PIECE_TAG + this.piece);
        entity.addTag(MARKER_TAG + marker);
    }
}

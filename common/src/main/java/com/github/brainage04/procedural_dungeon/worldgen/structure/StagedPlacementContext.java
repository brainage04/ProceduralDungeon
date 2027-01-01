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

    private static final @NotNull ThreadLocal<Integer> WHOLE_TEMPLATES =
            ThreadLocal.withInitial(() -> 0);

    private static final @NotNull ThreadLocal<Integer> PUZZLE_TEMPLATES =
            ThreadLocal.withInitial(() -> 0);

    private static final @NotNull ThreadLocal<Integer> ENTRANCE_TEMPLATES =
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

    public static int fightTier(final int builtTier, final int jobTier) {
        return jobTier > ProceduralDungeonApi.MAX_BUILT_TIER ? jobTier : builtTier;
    }

    public static int fightTier(final int builtTier) {
        final StagedPlacementContext context = CURRENT.get();
        return context == null ? builtTier : fightTier(builtTier, context.tier);
    }

    public static @Nullable DungeonBlockRecords currentRecords() {
        final StagedPlacementContext context = CURRENT.get();
        return context == null ? null : context.records;
    }

    public static boolean placingInPuzzleRoom() {
        final StagedPlacementContext context = CURRENT.get();
        return context != null && context.puzzleRoom;
    }

    public static <T> T placingWholeTemplate(final @NotNull Supplier<T> placement) {
        WHOLE_TEMPLATES.set(WHOLE_TEMPLATES.get() + 1);
        try {
            return placement.get();
        } finally {
            WHOLE_TEMPLATES.set(WHOLE_TEMPLATES.get() - 1);
        }
    }

    public static boolean placingWholeTemplate() {
        return WHOLE_TEMPLATES.get() > 0 || placingInPuzzleRoom();
    }

    public static <T> T placingEntranceTemplate(final @NotNull Supplier<T> placement) {
        ENTRANCE_TEMPLATES.set(ENTRANCE_TEMPLATES.get() + 1);
        try {
            return placement.get();
        } finally {
            ENTRANCE_TEMPLATES.set(ENTRANCE_TEMPLATES.get() - 1);
        }
    }

    public static boolean placingEntranceTemplate() {
        return ENTRANCE_TEMPLATES.get() > 0;
    }

    public static <T> T placingPuzzleTemplate(final @NotNull Supplier<T> placement) {
        PUZZLE_TEMPLATES.set(PUZZLE_TEMPLATES.get() + 1);
        try {
            return placement.get();
        } finally {
            PUZZLE_TEMPLATES.set(PUZZLE_TEMPLATES.get() - 1);
        }
    }

    public static boolean placingPuzzleTemplate() {
        return PUZZLE_TEMPLATES.get() > 0 || placingInPuzzleRoom();
    }

    public static boolean placingInProtectedRoom() {
        final StagedPlacementContext context = CURRENT.get();
        return context != null && context.protectedRoom;
    }

    public static void noteFunctional(final @NotNull BlockPos pos) {
        final StagedPlacementContext context = CURRENT.get();
        if (context != null) {
            context.functional.add(pos.immutable());
        }
    }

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

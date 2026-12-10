package com.github.brainage04.procedural_dungeon.api.impl;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.api.BuildOptions;
import com.github.brainage04.procedural_dungeon.api.EnumDungeonState;
import com.github.brainage04.procedural_dungeon.api.IDungeonHandle;
import com.github.brainage04.procedural_dungeon.api.IDungeonListener;
import com.github.brainage04.procedural_dungeon.api.IDungeonPlan;
import com.github.brainage04.procedural_dungeon.lock.DungeonLockManager;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager.IStagedJobListener;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager.JobOptions;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager.JobView;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Builds plans as retained jobs of {@link StagedDungeonGenerationManager} and turns that manager's
 * job events, and the lock and guardian hooks in {@link DungeonEvents}, into {@link
 * IDungeonListener} calls for API builds.
 */
public final class ApiDungeons {
    private static final @NotNull List<IDungeonListener> LISTENERS = new CopyOnWriteArrayList<>();
    private static final @NotNull String TAG_PREFIX = ProceduralDungeon.MOD_ID + ".";

    private ApiDungeons() {}

    public static void initialize() {
        StagedDungeonGenerationManager.setListener(new JobEvents());
    }

    public static void listen(final @NotNull IDungeonListener listener) {
        LISTENERS.add(Objects.requireNonNull(listener));
    }

    public static @NotNull IDungeonHandle build(
            final @NotNull ServerLevel level,
            final @NotNull IDungeonPlan plan,
            final @NotNull BlockPos origin,
            final @NotNull BuildOptions options) {
        requireServerThread(level);
        if (!(plan instanceof CompiledPlan compiled)) {
            throw new IllegalArgumentException(
                    "Only ProceduralDungeonApi.plan makes plans: " + plan);
        }
        final BlockPos offset = origin.subtract(DungeonPlanner.CANONICAL_ORIGIN);
        final StagedDungeonLayout layout =
                compiled.layout().moved(offset.getX(), offset.getY(), offset.getZ());
        final BoundingBox bounds = layout.boundingBox();
        if (bounds.minY() < level.getMinY() || bounds.maxY() > level.getMaxY()) {
            throw new IllegalArgumentException(
                    "A dungeon built at %s spans y %d to %d, outside %s (y %d to %d)"
                            .formatted(
                                    origin.toShortString(),
                                    bounds.minY(),
                                    bounds.maxY(),
                                    level.dimension().identifier(),
                                    level.getMinY(),
                                    level.getMaxY()));
        }
        return enqueue(
                level,
                layout,
                new JobOptions(
                        options.callerDrivesBudget(),
                        options.persistent(),
                        compiled.request().seed(),
                        options.guardianHealthScale(),
                        compiled.request().tier()));
    }

    public static @NotNull Optional<IDungeonHandle> handle(
            final @NotNull ServerLevel level, final @NotNull UUID id) {
        requireServerThread(level);
        return StagedDungeonGenerationManager.job(level, id)
                .filter(JobView::retained)
                .map(view -> new ApiDungeonHandle(level, id));
    }

    /**
     * Drops every job, placement marker, lock record and Procedural Dungeon entity inside {@code
     * box}: the guardians, the puzzle frames and every mob a dungeon spawner made, since each
     * carries a {@code procedural_dungeon.} tag. Any entity carrying such a tag goes, including one
     * a player or another mod tagged by hand. Blocks stay. Entities are only found in loaded
     * chunks.
     */
    public static void forget(final @NotNull ServerLevel level, final @NotNull BoundingBox box) {
        requireServerThread(level);
        StagedDungeonGenerationManager.forget(level, box);
        DungeonLockManager.forget(level, box);
        for (final Entity entity :
                level.getEntities(
                        (Entity) null,
                        AABB.of(box),
                        entity ->
                                entity.entityTags().stream()
                                        .anyMatch(tag -> tag.startsWith(TAG_PREFIX)))) {
            entity.discard();
        }
    }

    public static @NotNull IDungeonHandle reset(final @NotNull IDungeonHandle handle) {
        final ServerLevel level = handle.level();
        requireServerThread(level);
        final JobView view =
                StagedDungeonGenerationManager.job(level, handle.id())
                        .filter(JobView::retained)
                        .orElseThrow(
                                () ->
                                        new IllegalArgumentException(
                                                "Dungeon " + handle.id() + " was forgotten"));
        final StagedDungeonLayout layout =
                StagedDungeonGenerationManager.layout(level, handle.id()).orElseThrow();
        if (view.state() == StagedDungeonGenerationManager.EnumJobState.RUNNING) {
            StagedDungeonGenerationManager.cancel(level, handle.id());
        }
        forget(level, view.bounds());
        return enqueue(level, layout, view.options());
    }

    static @NotNull EnumDungeonState state(
            final StagedDungeonGenerationManager.@NotNull EnumJobState state) {
        return switch (state) {
            case RUNNING -> EnumDungeonState.RUNNING;
            case FAILED -> EnumDungeonState.FAILED;
            case CANCELLED -> EnumDungeonState.CANCELLED;
            case COMPLETE -> EnumDungeonState.COMPLETE;
        };
    }

    static void requireServerThread(final @NotNull ServerLevel level) {
        if (!level.getServer().isSameThread()) {
            throw new IllegalStateException("Procedural Dungeon builds run on the server thread");
        }
    }

    /** The API build whose bounds hold {@code pos}, for the lock and guardian events. */
    static @NotNull Optional<IDungeonHandle> at(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        for (final JobView view : StagedDungeonGenerationManager.jobs(level)) {
            if (view.retained() && view.bounds().isInside(pos)) {
                return Optional.of(new ApiDungeonHandle(level, view.id()));
            }
        }
        return Optional.empty();
    }

    static @NotNull Optional<JobOptions> options(final @NotNull IDungeonHandle handle) {
        return StagedDungeonGenerationManager.job(handle.level(), handle.id())
                .map(JobView::options);
    }

    static void dispatch(final @NotNull Consumer<IDungeonListener> event) {
        for (final IDungeonListener listener : LISTENERS) {
            try {
                event.accept(listener);
            } catch (RuntimeException exception) {
                ProceduralDungeon.LOGGER.error("A dungeon listener failed", exception);
            }
        }
    }

    private static @NotNull IDungeonHandle enqueue(
            final @NotNull ServerLevel level,
            final @NotNull StagedDungeonLayout layout,
            final @NotNull JobOptions options) {
        final StagedDungeonGenerationManager.EnqueueResult result =
                StagedDungeonGenerationManager.enqueue(
                        level, layout, LiquidSettings.IGNORE_WATERLOGGING, options);
        if (!result.accepted()) {
            throw new IllegalStateException("The dungeon was not scheduled: " + result.rejection());
        }
        return new ApiDungeonHandle(level, result.id());
    }

    private static final class JobEvents implements IStagedJobListener {
        @Override
        public void progressed(
                final @NotNull ServerLevel level,
                final @NotNull UUID id,
                final int placed,
                final int total) {
            retained(level, id)
                    .ifPresent(
                            handle ->
                                    dispatch(
                                            listener ->
                                                    listener.progressed(handle, placed, total)));
        }

        @Override
        public void completed(final @NotNull ServerLevel level, final @NotNull UUID id) {
            retained(level, id)
                    .ifPresent(handle -> dispatch(listener -> listener.completed(handle)));
        }

        @Override
        public void failed(
                final @NotNull ServerLevel level,
                final @NotNull UUID id,
                final @Nullable String reason) {
            final String cause = reason == null ? "unknown" : reason;
            retained(level, id)
                    .ifPresent(handle -> dispatch(listener -> listener.failed(handle, cause)));
        }

        @Override
        public void cancelled(final @NotNull ServerLevel level, final @NotNull UUID id) {
            retained(level, id)
                    .ifPresent(handle -> dispatch(listener -> listener.cancelled(handle)));
        }

        private static @NotNull Optional<IDungeonHandle> retained(
                final @NotNull ServerLevel level, final @NotNull UUID id) {
            if (LISTENERS.isEmpty()) {
                return Optional.empty();
            }
            return StagedDungeonGenerationManager.job(level, id)
                    .filter(JobView::retained)
                    .map(view -> new ApiDungeonHandle(level, id));
        }
    }
}

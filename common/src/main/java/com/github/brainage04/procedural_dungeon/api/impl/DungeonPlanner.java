package com.github.brainage04.procedural_dungeon.api.impl;

import com.github.brainage04.procedural_dungeon.ProceduralDungeon;
import com.github.brainage04.procedural_dungeon.api.DungeonRequest;
import com.github.brainage04.procedural_dungeon.api.IDungeonPlan;
import com.github.brainage04.procedural_dungeon.api.ProceduralDungeonApi;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.util.RegistryKeyUtils;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayoutCompiler;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.LongFunction;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import org.jetbrains.annotations.NotNull;

public enum DungeonPlanner {
    ;

    public static final @NotNull BlockPos CANONICAL_ORIGIN = BlockPos.ZERO;
    private static final int CANONICAL_MIN_Y = -2048;
    private static final int CANONICAL_HEIGHT_BLOCKS = 4096;
    private static final @NotNull LevelHeightAccessor CANONICAL_HEIGHT =
            LevelHeightAccessor.create(CANONICAL_MIN_Y, CANONICAL_HEIGHT_BLOCKS);
    private static final @NotNull Identifier START_JIGSAW =
            Identifier.withDefaultNamespace("start");

    public static final int PLAN_ATTEMPTS = 4;

    private static final long RETRY_SEED_STEP = 0x9E3779B97F4A7C15L;

    public static @NotNull CompletableFuture<Optional<IDungeonPlan>> plan(
            final @NotNull MinecraftServer server, final @NotNull DungeonRequest request) {
        return onServer(
                server,
                CompletableFuture.supplyAsync(prepare(server, request), Util.backgroundExecutor()));
    }

    public static @NotNull Optional<IDungeonPlan> planNow(
            final @NotNull MinecraftServer server, final @NotNull DungeonRequest request) {
        return prepare(server, request).get();
    }

    private static @NotNull Supplier<Optional<IDungeonPlan>> prepare(
            final @NotNull MinecraftServer server, final @NotNull DungeonRequest request) {
        if (!server.isSameThread()) {
            throw new IllegalStateException(
                    "ProceduralDungeonApi.plan must run on the server thread");
        }
        final EnumDungeonTheme theme =
                EnumDungeonTheme.find(request.theme())
                        .orElseThrow(
                                () ->
                                        new IllegalArgumentException(
                                                "Unknown dungeon theme: " + request.theme()));
        final EnumDungeonTier tier =
                EnumDungeonTier.values()[ProceduralDungeonApi.builtTier(request.tier()) - 1];
        if (request.depth() < ProceduralDungeonApi.MIN_DEPTH
                || request.depth() > ProceduralDungeonApi.MAX_DEPTH) {
            throw new IllegalArgumentException(
                    "Dungeon depth must be %d to %d: %d"
                            .formatted(
                                    ProceduralDungeonApi.MIN_DEPTH,
                                    ProceduralDungeonApi.MAX_DEPTH,
                                    request.depth()));
        }
        final int maxRooms = ProceduralDungeonApi.maxRooms(request.tier());
        if (request.rooms() != 0
                && (request.rooms() < ProceduralDungeonApi.MIN_ROOMS
                        || request.rooms() > maxRooms)) {
            throw new IllegalArgumentException(
                    "A tier %d dungeon's room target must be 0 or %d to %d: %d"
                            .formatted(
                                    request.tier(),
                                    ProceduralDungeonApi.MIN_ROOMS,
                                    maxRooms,
                                    request.rooms()));
        }
        final String poolName =
                RegistryKeyUtils.getKeyString(theme, tier)
                        + (request.surfaceEntrance() ? "/entrance" : "/start");
        final Holder<StructureTemplatePool> pool =
                server.registryAccess()
                        .lookupOrThrow(Registries.TEMPLATE_POOL)
                        .get(RegistryKeyUtils.create(Registries.TEMPLATE_POOL, poolName))
                        .orElseThrow(
                                () ->
                                        new IllegalArgumentException(
                                                "No template pool procedural_dungeon:" + poolName));

        final ServerLevel overworld = server.overworld();
        final ChunkGenerator generator = overworld.getChunkSource().getGenerator();
        final double scale = ProceduralDungeonApi.roomScale(request.rooms());
        final JigsawStructure.MaxDistance maxDistance =
                new JigsawStructure.MaxDistance(
                        (int) Math.ceil(tier.maxDistanceFromCenter * scale),
                        tier.maxDistanceFromCenter);
        final int depth = (int) Math.ceil(request.depth() * scale);
        final int attempts = request.rooms() == 0 ? PLAN_ATTEMPTS : 1;
        final RandomState randomState = overworld.getChunkSource().randomState();
        final Climate.Sampler climate =
                randomState.createClimateSampler(SamplerContext.EMPTY_UNCACHED);
        final LongFunction<Structure.GenerationContext> contextFor =
                seed ->
                        new Structure.GenerationContext(
                                server.registryAccess(),
                                generator,
                                generator.getBiomeSource(),
                                climate,
                                randomState,
                                server.getStructureTemplateManager(),
                                seed,
                                ChunkPos.containing(CANONICAL_ORIGIN),
                                CANONICAL_HEIGHT,
                                biome -> true);
        final Structure.GenerationContext firstContext = contextFor.apply(request.seed());
        return () -> {
            for (int attempt = 0; attempt < attempts; attempt++) {
                final Optional<StagedDungeonLayout> layout =
                        compile(
                                attempt == 0
                                        ? firstContext
                                        : contextFor.apply(attemptSeed(request.seed(), attempt)),
                                pool,
                                depth,
                                CANONICAL_ORIGIN,
                                maxDistance,
                                request.rooms());
                if (layout.isPresent()) {
                    if (attempt > 0) {
                        ProceduralDungeon.LOGGER.info(
                                "No layout fit {} tier {} depth {} seed {}; planned it with"
                                        + " derived seed {} (attempt {} of {})",
                                request.theme(),
                                request.tier(),
                                request.depth(),
                                request.seed(),
                                attemptSeed(request.seed(), attempt),
                                attempt + 1,
                                attempts);
                    }
                    return layout.map(compiled -> new CompiledPlan(request, compiled));
                }
            }
            return Optional.empty();
        };
    }

    static long attemptSeed(final long seed, final int attempt) {
        return seed + attempt * RETRY_SEED_STEP;
    }

    public static @NotNull CompletableFuture<Optional<StagedDungeonLayout>> compileOffThread(
            final @NotNull MinecraftServer server,
            final Structure.@NotNull GenerationContext context,
            final @NotNull Holder<StructureTemplatePool> pool,
            final int depth,
            final @NotNull BlockPos start,
            final JigsawStructure.@NotNull MaxDistance maxDistance) {
        return onServer(
                server,
                CompletableFuture.supplyAsync(
                        () -> compile(context, pool, depth, start, maxDistance),
                        Util.backgroundExecutor()));
    }

    private static @NotNull Optional<StagedDungeonLayout> compile(
            final Structure.@NotNull GenerationContext context,
            final @NotNull Holder<StructureTemplatePool> pool,
            final int depth,
            final @NotNull BlockPos start,
            final JigsawStructure.@NotNull MaxDistance maxDistance) {
        return compile(context, pool, depth, start, maxDistance, 0);
    }

    private static @NotNull Optional<StagedDungeonLayout> compile(
            final Structure.@NotNull GenerationContext context,
            final @NotNull Holder<StructureTemplatePool> pool,
            final int depth,
            final @NotNull BlockPos start,
            final JigsawStructure.@NotNull MaxDistance maxDistance,
            final int rooms) {
        return StagedDungeonLayoutCompiler.compile(
                context,
                pool,
                Optional.of(START_JIGSAW),
                depth,
                start,
                Optional.empty(),
                maxDistance,
                LiquidSettings.IGNORE_WATERLOGGING,
                rooms);
    }

    private static <T> @NotNull CompletableFuture<T> onServer(
            final @NotNull MinecraftServer server, final @NotNull CompletableFuture<T> worker) {
        return worker.thenApplyAsync(
                result -> result, task -> server.schedule(server.wrapRunnable(task)));
    }
}

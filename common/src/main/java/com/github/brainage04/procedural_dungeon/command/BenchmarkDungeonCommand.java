package com.github.brainage04.procedural_dungeon.command;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTheme;
import com.github.brainage04.procedural_dungeon.dungeon.EnumDungeonTier;
import com.github.brainage04.procedural_dungeon.util.RegistryKeyUtils;
import com.github.brainage04.procedural_dungeon.worldgen.structure.DungeonGenerationProfiler;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonGenerationManager;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayout;
import com.github.brainage04.procedural_dungeon.worldgen.structure.StagedDungeonLayoutCompiler;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.TimeUtil;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import org.jetbrains.annotations.NotNull;

public enum BenchmarkDungeonCommand {
    ;

    private static final int DEFAULT_SAMPLES = 3;
    private static final int DEFAULT_SPACING = 256;
    private static final int MAX_SPACING = 2048;
    private static final int DEFAULT_CHUNK_RADIUS = 8;
    private static final int MAX_CHUNK_RADIUS = 16;
    private static final long DEFAULT_SEED = 0xBEEFL;
    private static final int MAX_DISPLAYED_PROCESSORS = 4;
    private static final double PERCENT_SCALE = 100.0;

    public static void initialize(final @NotNull CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                literal("benchmarkdungeons")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(
                                literal("reload")
                                        .executes(context -> benchmarkReload(context.getSource())))
                        .then(
                                literal("preload")
                                        .executes(
                                                context ->
                                                        preloadChunks(
                                                                context.getSource(),
                                                                DEFAULT_SAMPLES,
                                                                DEFAULT_SPACING,
                                                                DEFAULT_CHUNK_RADIUS))
                                        .then(
                                                argument(
                                                                "samples",
                                                                IntegerArgumentType.integer(
                                                                        1, releasedThemeCount()))
                                                        .executes(
                                                                context ->
                                                                        preloadChunks(
                                                                                context.getSource(),
                                                                                IntegerArgumentType
                                                                                        .getInteger(
                                                                                                context,
                                                                                                "samples"),
                                                                                DEFAULT_SPACING,
                                                                                DEFAULT_CHUNK_RADIUS))
                                                        .then(
                                                                argument(
                                                                                "spacing",
                                                                                IntegerArgumentType
                                                                                        .integer(
                                                                                                1,
                                                                                                MAX_SPACING))
                                                                        .executes(
                                                                                context ->
                                                                                        preloadChunks(
                                                                                                context
                                                                                                        .getSource(),
                                                                                                IntegerArgumentType
                                                                                                        .getInteger(
                                                                                                                context,
                                                                                                                "samples"),
                                                                                                IntegerArgumentType
                                                                                                        .getInteger(
                                                                                                                context,
                                                                                                                "spacing"),
                                                                                                DEFAULT_CHUNK_RADIUS))
                                                                        .then(
                                                                                argument(
                                                                                                "chunkRadius",
                                                                                                IntegerArgumentType
                                                                                                        .integer(
                                                                                                                0,
                                                                                                                MAX_CHUNK_RADIUS))
                                                                                        .executes(
                                                                                                context ->
                                                                                                        preloadChunks(
                                                                                                                context
                                                                                                                        .getSource(),
                                                                                                                IntegerArgumentType
                                                                                                                        .getInteger(
                                                                                                                                context,
                                                                                                                                "samples"),
                                                                                                                IntegerArgumentType
                                                                                                                        .getInteger(
                                                                                                                                context,
                                                                                                                                "spacing"),
                                                                                                                IntegerArgumentType
                                                                                                                        .getInteger(
                                                                                                                                context,
                                                                                                                                "chunkRadius")))))))
                        .then(
                                literal("clearpreload")
                                        .executes(
                                                context ->
                                                        clearPreloadedChunks(
                                                                context.getSource(),
                                                                DEFAULT_SAMPLES,
                                                                DEFAULT_SPACING,
                                                                DEFAULT_CHUNK_RADIUS))
                                        .then(
                                                argument(
                                                                "samples",
                                                                IntegerArgumentType.integer(
                                                                        1, releasedThemeCount()))
                                                        .executes(
                                                                context ->
                                                                        clearPreloadedChunks(
                                                                                context.getSource(),
                                                                                IntegerArgumentType
                                                                                        .getInteger(
                                                                                                context,
                                                                                                "samples"),
                                                                                DEFAULT_SPACING,
                                                                                DEFAULT_CHUNK_RADIUS))
                                                        .then(
                                                                argument(
                                                                                "spacing",
                                                                                IntegerArgumentType
                                                                                        .integer(
                                                                                                1,
                                                                                                MAX_SPACING))
                                                                        .executes(
                                                                                context ->
                                                                                        clearPreloadedChunks(
                                                                                                context
                                                                                                        .getSource(),
                                                                                                IntegerArgumentType
                                                                                                        .getInteger(
                                                                                                                context,
                                                                                                                "samples"),
                                                                                                IntegerArgumentType
                                                                                                        .getInteger(
                                                                                                                context,
                                                                                                                "spacing"),
                                                                                                DEFAULT_CHUNK_RADIUS))
                                                                        .then(
                                                                                argument(
                                                                                                "chunkRadius",
                                                                                                IntegerArgumentType
                                                                                                        .integer(
                                                                                                                0,
                                                                                                                MAX_CHUNK_RADIUS))
                                                                                        .executes(
                                                                                                context ->
                                                                                                        clearPreloadedChunks(
                                                                                                                context
                                                                                                                        .getSource(),
                                                                                                                IntegerArgumentType
                                                                                                                        .getInteger(
                                                                                                                                context,
                                                                                                                                "samples"),
                                                                                                                IntegerArgumentType
                                                                                                                        .getInteger(
                                                                                                                                context,
                                                                                                                                "spacing"),
                                                                                                                IntegerArgumentType
                                                                                                                        .getInteger(
                                                                                                                                context,
                                                                                                                                "chunkRadius")))))))
                        .then(
                                literal("generation")
                                        .executes(
                                                context ->
                                                        benchmarkGeneration(
                                                                context.getSource(),
                                                                DEFAULT_SAMPLES,
                                                                DEFAULT_SPACING,
                                                                DEFAULT_SEED))
                                        .then(
                                                argument(
                                                                "samples",
                                                                IntegerArgumentType.integer(
                                                                        1, releasedThemeCount()))
                                                        .executes(
                                                                context ->
                                                                        benchmarkGeneration(
                                                                                context.getSource(),
                                                                                IntegerArgumentType
                                                                                        .getInteger(
                                                                                                context,
                                                                                                "samples"),
                                                                                DEFAULT_SPACING,
                                                                                DEFAULT_SEED))
                                                        .then(
                                                                argument(
                                                                                "spacing",
                                                                                IntegerArgumentType
                                                                                        .integer(
                                                                                                1,
                                                                                                MAX_SPACING))
                                                                        .executes(
                                                                                context ->
                                                                                        benchmarkGeneration(
                                                                                                context
                                                                                                        .getSource(),
                                                                                                IntegerArgumentType
                                                                                                        .getInteger(
                                                                                                                context,
                                                                                                                "samples"),
                                                                                                IntegerArgumentType
                                                                                                        .getInteger(
                                                                                                                context,
                                                                                                                "spacing"),
                                                                                                DEFAULT_SEED))
                                                                        .then(
                                                                                argument(
                                                                                                "seed",
                                                                                                LongArgumentType
                                                                                                        .longArg())
                                                                                        .executes(
                                                                                                context ->
                                                                                                        benchmarkGeneration(
                                                                                                                context
                                                                                                                        .getSource(),
                                                                                                                IntegerArgumentType
                                                                                                                        .getInteger(
                                                                                                                                context,
                                                                                                                                "samples"),
                                                                                                                IntegerArgumentType
                                                                                                                        .getInteger(
                                                                                                                                context,
                                                                                                                                "spacing"),
                                                                                                                LongArgumentType
                                                                                                                        .getLong(
                                                                                                                                context,
                                                                                                                                "seed"))))))));
    }

    private static int benchmarkReload(final @NotNull CommandSourceStack source) {
        final MinecraftServer server = source.getServer();
        final long start = System.nanoTime();

        source.sendSuccess(() -> Component.literal("Benchmarking data-pack reload..."), true);

        final CompletableFuture<Void> reload =
                server.reloadResources(server.getPackRepository().getSelectedIds());
        reload.whenComplete(
                (ignored, throwable) -> {
                    final long elapsed = System.nanoTime() - start;
                    server.execute(
                            () -> {
                                if (throwable != null) {
                                    source.sendFailure(
                                            Component.literal(
                                                    "Data-pack reload benchmark failed: "
                                                            + throwable.getMessage()));
                                    return;
                                }

                                source.sendSuccess(
                                        () ->
                                                Component.literal(
                                                        "Data-pack reload completed in %.2f ms."
                                                                .formatted(toMillis(elapsed))),
                                        true);
                            });
                });

        return 1;
    }

    private static int preloadChunks(
            final @NotNull CommandSourceStack source,
            final int samples,
            final int spacing,
            final int chunkRadius) {
        final ServerLevel level = source.getLevel();
        final BlockPos origin = BlockPos.containing(source.getPosition());
        final Set<ChunkPos> chunks = chunksForSamples(origin, samples, spacing, chunkRadius);

        final long start = System.nanoTime();
        for (final ChunkPos chunk : chunks) {
            level.setChunkForced(chunk.x(), chunk.z(), true);
            level.getChunk(chunk.x(), chunk.z());
        }
        final long elapsed = System.nanoTime() - start;

        source.sendSuccess(
                () ->
                        Component.literal(
                                "Preloaded and force-loaded %d chunks for %d tier 5 samples in %.2f ms."
                                        .formatted(chunks.size(), samples, toMillis(elapsed))),
                true);

        return chunks.size();
    }

    private static int clearPreloadedChunks(
            final @NotNull CommandSourceStack source,
            final int samples,
            final int spacing,
            final int chunkRadius) {
        final ServerLevel level = source.getLevel();
        final BlockPos origin = BlockPos.containing(source.getPosition());
        final Set<ChunkPos> chunks = chunksForSamples(origin, samples, spacing, chunkRadius);

        for (final ChunkPos chunk : chunks) {
            level.setChunkForced(chunk.x(), chunk.z(), false);
        }

        source.sendSuccess(
                () ->
                        Component.literal(
                                "Cleared %d force-loaded chunks for %d tier 5 samples."
                                        .formatted(chunks.size(), samples)),
                true);

        return chunks.size();
    }

    private static int benchmarkGeneration(
            final @NotNull CommandSourceStack source,
            final int samples,
            final int spacing,
            final long seed) {
        final List<GenerationSample> generationSamples = tierFiveSamples(samples, seed);
        final BlockPos origin = BlockPos.containing(source.getPosition());
        final Timing timing = new Timing();

        source.sendSuccess(
                () ->
                        Component.literal(
                                "Benchmarking %d tier 5 dungeon placements in a %s grid (spacing %d). Run /benchmarkdungeons preload first to exclude chunk loading."
                                        .formatted(
                                                generationSamples.size(),
                                                gridDescription(generationSamples.size()),
                                                spacing)),
                true);
        warmupGeneration(
                source,
                new GenerationSample(EnumDungeonTheme.COBBLESTONE, EnumDungeonTier.TIER_5),
                origin.offset(-spacing, 0, 0));

        final long totalStart = System.nanoTime();
        for (int i = 0; i < generationSamples.size(); i++) {
            final GenerationSample sample = generationSamples.get(i);
            final BlockPos pos = samplePosition(origin, i, generationSamples.size(), spacing);

            final long sampleStart = System.nanoTime();
            DungeonGenerationProfiler.begin();
            final DungeonGenerationProfiler.Snapshot profile;
            Optional<StagedDungeonLayout> layout = Optional.empty();
            int scheduledPieces = 0;
            try {
                layout = compileLayout(source, sample, pos);
                if (layout.isPresent()) {
                    scheduledPieces = layout.get().pieces().size();
                    StagedDungeonGenerationManager.placeSynchronously(
                            source.getLevel(),
                            layout.get().pieces(),
                            LiquidSettings.IGNORE_WATERLOGGING);
                }
            } finally {
                profile = DungeonGenerationProfiler.finish();
            }
            if (layout.isEmpty()) {
                source.sendFailure(
                        Component.literal(
                                "Failed to compile tier 5 %s dungeon at %s."
                                        .formatted(
                                                sample.theme.name().toLowerCase(),
                                                pos.toShortString())));
                continue;
            }
            final long totalNanos = System.nanoTime() - sampleStart;
            timing.add(totalNanos, profile);
            final DungeonGenerationProfiler.Snapshot sampleProfile = profile;
            final int sampleScheduledPieces = scheduledPieces;
            final long sampleTotalNanos = totalNanos;

            source.sendSuccess(
                    () ->
                            Component.literal(
                                    "Tier 5 %s: total %.2f ms, graph %.2f ms, stub %.2f ms, placement %.2f ms, %d/%d pieces placed, bbox volume %,d, jigsaws %d/%d kept (%d pruned) at %s."
                                            .formatted(
                                                    sample.theme.name().toLowerCase(),
                                                    toMillis(sampleTotalNanos),
                                                    toMillis(sampleProfile.graphExpansionNanos()),
                                                    toMillis(sampleProfile.layoutStubSetupNanos()),
                                                    toMillis(sampleProfile.piecePlacementNanos()),
                                                    sampleProfile.placedPieces(),
                                                    sampleScheduledPieces,
                                                    sampleProfile.boundingBoxVolume(),
                                                    sampleProfile.keptExpandableJigsaws(),
                                                    sampleProfile.expandableJigsaws(),
                                                    sampleProfile.prunedExpandableJigsaws(),
                                                    pos.toShortString())),
                    true);
            source.sendSuccess(
                    () ->
                            Component.literal(
                                    "  detail: solid-density %.2f ms, jigsaw lookup %.2f ms, pool replacement %.2f ms, branch limiting %.2f ms, bbox lookup %.2f ms, max piece %.2f ms, custom processors %s."
                                            .formatted(
                                                    toMillis(sampleProfile.solidDensityNanos()),
                                                    toMillis(
                                                            sampleProfile.jigsawBlockLookupNanos()),
                                                    toMillis(sampleProfile.poolReplacementNanos()),
                                                    toMillis(sampleProfile.branchLimitNanos()),
                                                    toMillis(
                                                            sampleProfile.boundingBoxLookupNanos()),
                                                    toMillis(
                                                            sampleProfile.maxPiecePlacementNanos()),
                                                    formatProcessors(
                                                            sampleProfile.processorTimings()))),
                    true);
            source.sendSuccess(
                    () ->
                            Component.literal(
                                    "  graph: sources %,d, candidates %,d, attach matches %,d, accepted %,d; terminal no-candidate %,d, no-attach %,d, bounds %,d, collision %,d; candidate rejects bounds %,d, collision %,d, empty-pool %,d, empty-fallback %,d."
                                            .formatted(
                                                    sampleProfile.graphSourceJigsaws(),
                                                    sampleProfile.graphCandidateElements(),
                                                    sampleProfile.graphAttachMatches(),
                                                    sampleProfile.graphAcceptedPieces(),
                                                    sampleProfile.graphRejectedNoCandidate(),
                                                    sampleProfile.graphRejectedNoAttach(),
                                                    sampleProfile.graphSourceTerminalOutOfBounds(),
                                                    sampleProfile.graphSourceTerminalCollision(),
                                                    sampleProfile.graphRejectedOutOfBounds(),
                                                    sampleProfile.graphRejectedCollision(),
                                                    sampleProfile.graphRejectedEmptyPool(),
                                                    sampleProfile.graphRejectedEmptyFallback())),
                    true);
            source.sendSuccess(
                    () ->
                            Component.literal(
                                    "  stair candidates: %s."
                                            .formatted(
                                                    formatStairCandidateCounts(
                                                            sampleProfile.graphCandidateCounts()))),
                    true);
            source.sendSuccess(
                    () ->
                            Component.literal(
                                    "  pieces: %s."
                                            .formatted(
                                                    formatPieceCounts(
                                                            sampleProfile.pieceCounts()))),
                    true);
            if (sampleProfile.failedPieces() > 0) {
                source.sendFailure(
                        Component.literal(
                                "  warning: %d piece placements reported failure."
                                        .formatted(sampleProfile.failedPieces())));
            }
        }
        final long totalNanos = System.nanoTime() - totalStart;

        source.sendSuccess(
                () ->
                        Component.literal(
                                "Tier 5 benchmark completed in %.2f ms. Avg total %.2f ms, max total %.2f ms. Avg pieces %.1f, max pieces %d, avg bbox volume %,.0f, max bbox volume %,d."
                                        .formatted(
                                                toMillis(totalNanos),
                                                timing.averagePlacementMillis(),
                                                timing.maxPlacementMillis(),
                                                timing.averagePieces(),
                                                timing.maxPieces,
                                                timing.averageBoundingBoxVolume(),
                                                timing.maxBoundingBoxVolume)),
                true);

        return generationSamples.size();
    }

    private static @NotNull Optional<StagedDungeonLayout> compileLayout(
            final @NotNull CommandSourceStack source,
            final @NotNull GenerationSample sample,
            final @NotNull BlockPos pos) {
        final String key = RegistryKeyUtils.getKeyString(sample.theme, sample.tier);
        final ResourceKey<StructureTemplatePool> poolKey =
                RegistryKeyUtils.create(Registries.TEMPLATE_POOL, "%s/start".formatted(key));
        final Holder.Reference<StructureTemplatePool> pool =
                source.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL).getOrThrow(poolKey);
        final ServerLevel level = source.getLevel();
        final ChunkPos chunkPos = ChunkPos.containing(pos);
        final ChunkGenerator chunkGenerator = level.getChunkSource().getGenerator();
        final Structure.GenerationContext generationContext =
                new Structure.GenerationContext(
                        source.registryAccess(),
                        chunkGenerator,
                        chunkGenerator.getBiomeSource(),
                        level.getChunkSource()
                                .randomState()
                                .createClimateSampler(SamplerContext.EMPTY_UNCACHED),
                        level.getChunkSource().randomState(),
                        level.getStructureTemplateManager(),
                        level.getSeed(),
                        chunkPos,
                        level,
                        ignored -> true);

        return StagedDungeonLayoutCompiler.compile(
                generationContext,
                pool,
                Optional.of(Identifier.withDefaultNamespace("start")),
                sample.tier.size,
                pos,
                Optional.empty(),
                new JigsawStructure.MaxDistance(sample.tier.maxDistanceFromCenter),
                LiquidSettings.IGNORE_WATERLOGGING);
    }

    private static void warmupGeneration(
            final @NotNull CommandSourceStack source,
            final @NotNull GenerationSample sample,
            final @NotNull BlockPos pos) {
        DungeonGenerationProfiler.begin();
        try {
            compileLayout(source, sample, pos)
                    .ifPresent(
                            layout ->
                                    StagedDungeonGenerationManager.placeSynchronously(
                                            source.getLevel(),
                                            layout.pieces(),
                                            LiquidSettings.IGNORE_WATERLOGGING));
        } finally {
            DungeonGenerationProfiler.finish();
        }
    }

    private static @NotNull String formatProcessors(
            final @NotNull List<DungeonGenerationProfiler.ProcessorTiming> processorTimings) {
        if (processorTimings.isEmpty()) {
            return "none";
        }

        return processorTimings.stream()
                .sorted((left, right) -> Long.compare(right.nanos(), left.nanos()))
                .map(
                        timing ->
                                "%s %.2f ms/%d calls"
                                        .formatted(
                                                timing.id(),
                                                toMillis(timing.nanos()),
                                                timing.calls()))
                .limit(MAX_DISPLAYED_PROCESSORS)
                .reduce((left, right) -> left + ", " + right)
                .orElse("none");
    }

    private static @NotNull String formatPieceCounts(
            final @NotNull List<DungeonGenerationProfiler.PieceCount> pieceCounts) {
        if (pieceCounts.isEmpty()) {
            return "none";
        }

        return pieceCounts.stream()
                .sorted(
                        (left, right) -> {
                            final int count = Integer.compare(right.placed(), left.placed());
                            return count != 0 ? count : left.template().compareTo(right.template());
                        })
                .map(
                        count -> {
                            final String label = pieceLabel(count.template());
                            if (count.failed() > 0) {
                                return "%s %d/%d placed"
                                        .formatted(label, count.placed(), count.total());
                            }
                            return "%s %d".formatted(label, count.placed());
                        })
                .reduce((left, right) -> left + ", " + right)
                .orElse("none");
    }

    private static @NotNull String formatStairCandidateCounts(
            final @NotNull List<DungeonGenerationProfiler.GraphCandidateCount> candidateCounts) {
        final String formatted =
                candidateCounts.stream()
                        .filter(count -> count.template().contains("staircase_"))
                        .sorted(
                                (left, right) ->
                                        pieceLabel(left.template())
                                                .compareTo(pieceLabel(right.template())))
                        .map(
                                count ->
                                        "%s tried %d, attach %d, bounds %d, collision %d, accepted %d (%.1f%%)"
                                                .formatted(
                                                        pieceLabel(count.template()),
                                                        count.attempts(),
                                                        count.attachMatches(),
                                                        count.outOfBounds(),
                                                        count.collision(),
                                                        count.accepted(),
                                                        acceptancePercent(count)))
                        .reduce((left, right) -> left + ", " + right)
                        .orElse("none");
        return formatted;
    }

    private static double acceptancePercent(
            final DungeonGenerationProfiler.@NotNull GraphCandidateCount count) {
        return count.attempts() == 0 ? 0.0 : (count.accepted() * PERCENT_SCALE) / count.attempts();
    }

    private static @NotNull String pieceLabel(final @NotNull String template) {
        String label = template;
        if (label.startsWith("procedural_dungeon:")) {
            label = label.substring("procedural_dungeon:".length());
        }
        if (label.startsWith("dungeon/")) {
            label = label.substring("dungeon/".length());
        }
        return label;
    }

    /**
     * The {@code samples} tier 5 themes a benchmark generates, from {@code seed}. Only released
     * themes are sampled: a hidden theme is not one a run from an earlier release could have
     * picked, so sampling it would make the two runs' numbers incomparable.
     */
    static @NotNull List<GenerationSample> tierFiveSamples(final int samples, final long seed) {
        final List<EnumDungeonTheme> themes = new ArrayList<>(releasedThemes());
        Collections.shuffle(themes, new Random(seed ^ EnumDungeonTier.TIER_5.tier));

        final List<GenerationSample> generationSamples = new ArrayList<>(samples);
        for (int i = 0; i < samples; i++) {
            generationSamples.add(new GenerationSample(themes.get(i), EnumDungeonTier.TIER_5));
        }

        return generationSamples;
    }

    /** The themes a benchmark may sample: every theme a player can be given. */
    private static @NotNull List<EnumDungeonTheme> releasedThemes() {
        return Arrays.stream(EnumDungeonTheme.values()).filter(theme -> !theme.hidden).toList();
    }

    static int releasedThemeCount() {
        return releasedThemes().size();
    }

    private static @NotNull Set<ChunkPos> chunksForSamples(
            final @NotNull BlockPos origin,
            final int samples,
            final int spacing,
            final int radius) {
        final Set<ChunkPos> chunks = new LinkedHashSet<>();
        for (int i = 0; i < samples; i++) {
            addNearbyChunks(chunks, samplePosition(origin, i, samples, spacing), radius);
        }

        return chunks;
    }

    private static @NotNull BlockPos samplePosition(
            final @NotNull BlockPos origin,
            final int sampleIndex,
            final int samples,
            final int spacing) {
        final int columns = gridColumns(samples);
        final int x = sampleIndex % columns;
        final int z = sampleIndex / columns;

        return origin.offset(x * spacing, 0, z * spacing);
    }

    private static @NotNull String gridDescription(final int samples) {
        final int columns = gridColumns(samples);
        final int rows = (int) Math.ceil((double) samples / columns);

        return "%dx%d".formatted(columns, rows);
    }

    private static int gridColumns(final int samples) {
        return Math.max(1, (int) Math.ceil(Math.sqrt(samples)));
    }

    private static void addNearbyChunks(
            final @NotNull Set<ChunkPos> chunks, final @NotNull BlockPos pos, final int radius) {
        final ChunkPos center = ChunkPos.containing(pos);

        for (int x = center.x() - radius; x <= center.x() + radius; x++) {
            for (int z = center.z() - radius; z <= center.z() + radius; z++) {
                chunks.add(new ChunkPos(x, z));
            }
        }
    }

    private static double toMillis(final long nanos) {
        return (double) nanos / TimeUtil.NANOSECONDS_PER_MILLISECOND;
    }

    record GenerationSample(@NotNull EnumDungeonTheme theme, @NotNull EnumDungeonTier tier) {}

    private static final class Timing {
        private int samples;
        private long placementNanos;
        private long maxPlacementNanos;
        private int pieces;
        private int maxPieces;
        private long boundingBoxVolume;
        private long maxBoundingBoxVolume;

        private void add(
                final long placementNanos,
                final DungeonGenerationProfiler.@NotNull Snapshot profile) {
            this.samples++;
            this.placementNanos += placementNanos;
            this.maxPlacementNanos = Math.max(this.maxPlacementNanos, placementNanos);
            this.pieces += profile.pieces();
            this.maxPieces = Math.max(this.maxPieces, profile.pieces());
            this.boundingBoxVolume += profile.boundingBoxVolume();
            this.maxBoundingBoxVolume =
                    Math.max(this.maxBoundingBoxVolume, profile.boundingBoxVolume());
        }

        private double averagePlacementMillis() {
            return this.samples == 0 ? 0.0 : toMillis(this.placementNanos) / this.samples;
        }

        private double maxPlacementMillis() {
            return toMillis(this.maxPlacementNanos);
        }

        private double averagePieces() {
            return this.samples == 0 ? 0.0 : (double) this.pieces / this.samples;
        }

        private double averageBoundingBoxVolume() {
            return this.samples == 0 ? 0.0 : (double) this.boundingBoxVolume / this.samples;
        }
    }
}

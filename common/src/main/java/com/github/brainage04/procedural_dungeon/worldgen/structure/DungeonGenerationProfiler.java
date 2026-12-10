package com.github.brainage04.procedural_dungeon.worldgen.structure;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class DungeonGenerationProfiler {
    private static final @NotNull ThreadLocal<Run> CURRENT = new ThreadLocal<>();
    private static volatile int activeRuns;

    private DungeonGenerationProfiler() {}

    public static synchronized void begin() {
        if (CURRENT.get() == null) {
            activeRuns++;
        }
        CURRENT.set(new Run());
    }

    public static boolean isActive() {
        return CURRENT.get() != null;
    }

    public static long start() {
        if (activeRuns == 0) {
            return 0L;
        }

        return isActive() ? System.nanoTime() : 0L;
    }

    public static synchronized @NotNull Snapshot finish() {
        final Run run = CURRENT.get();
        if (run != null) {
            CURRENT.remove();
            activeRuns = Math.max(0, activeRuns - 1);
        }
        return run == null ? Snapshot.EMPTY : run.snapshot();
    }

    /** Counts one staged piece spec encoded (job SavedData or a natural start's marker piece). */
    public static void recordPieceEncode() {
        final Run run = CURRENT.get();
        if (run != null) {
            run.pieceEncodes++;
        }
    }

    public static void recordLayoutStubSetup(final long nanos) {
        final Run run = CURRENT.get();
        if (run != null) {
            run.layoutStubSetupNanos += nanos;
        }
    }

    public static void recordGraphExpansion(final long nanos) {
        final Run run = CURRENT.get();
        if (run != null) {
            run.graphExpansionNanos += nanos;
        }
    }

    public static void recordSolidDensity(final long nanos) {
        final Run run = CURRENT.get();
        if (run != null) {
            run.solidDensityNanos += nanos;
        }
    }

    public static void recordJigsawBlockLookup(final long nanos) {
        final Run run = CURRENT.get();
        if (run != null) {
            run.jigsawBlockLookupNanos += nanos;
        }
    }

    public static void recordPoolReplacement(final long nanos) {
        final Run run = CURRENT.get();
        if (run != null) {
            run.poolReplacementNanos += nanos;
        }
    }

    public static void recordBranchLimit(final long nanos) {
        final Run run = CURRENT.get();
        if (run != null) {
            run.branchLimitNanos += nanos;
        }
    }

    public static void recordBoundingBoxLookup(final long nanos) {
        final Run run = CURRENT.get();
        if (run != null) {
            run.boundingBoxLookupNanos += nanos;
        }
    }

    public static void recordJigsaws(
            final int total, final int expandable, final int kept, final int keptExpandable) {
        final Run run = CURRENT.get();
        if (run == null) {
            return;
        }

        run.jigsaws += total;
        run.expandableJigsaws += expandable;
        run.keptJigsaws += kept;
        run.keptExpandableJigsaws += keptExpandable;
    }

    public static void recordGraphSourceJigsaw() {
        final Run run = CURRENT.get();
        if (run != null) {
            run.graphSourceJigsaws++;
        }
    }

    public static void recordGraphCandidateElement() {
        final Run run = CURRENT.get();
        if (run != null) {
            run.graphCandidateElements++;
        }
    }

    public static void recordGraphCandidateTemplate(final @NotNull String template) {
        final GraphCandidateCount.Mutable count = graphCandidateCount(template);
        if (count != null) {
            count.attempts++;
        }
    }

    public static void recordGraphCandidateTemplateAttachMatch(final @NotNull String template) {
        final GraphCandidateCount.Mutable count = graphCandidateCount(template);
        if (count != null) {
            count.attachMatches++;
        }
    }

    public static void recordGraphCandidateTemplateRejectedOutOfBounds(
            final @NotNull String template) {
        final GraphCandidateCount.Mutable count = graphCandidateCount(template);
        if (count != null) {
            count.outOfBounds++;
        }
    }

    public static void recordGraphCandidateTemplateRejectedCollision(
            final @NotNull String template) {
        final GraphCandidateCount.Mutable count = graphCandidateCount(template);
        if (count != null) {
            count.collision++;
        }
    }

    public static void recordGraphCandidateTemplateAccepted(final @NotNull String template) {
        final GraphCandidateCount.Mutable count = graphCandidateCount(template);
        if (count != null) {
            count.accepted++;
        }
    }

    public static void recordGraphAttachMatch() {
        final Run run = CURRENT.get();
        if (run != null) {
            run.graphAttachMatches++;
        }
    }

    public static void recordGraphAcceptedPiece() {
        final Run run = CURRENT.get();
        if (run != null) {
            run.graphAcceptedPieces++;
        }
    }

    public static void recordGraphRejectedEmptyPool() {
        final Run run = CURRENT.get();
        if (run != null) {
            run.graphRejectedEmptyPool++;
        }
    }

    public static void recordGraphRejectedEmptyFallback() {
        final Run run = CURRENT.get();
        if (run != null) {
            run.graphRejectedEmptyFallback++;
        }
    }

    public static void recordGraphRejectedNoCandidate() {
        final Run run = CURRENT.get();
        if (run != null) {
            run.graphRejectedNoCandidate++;
        }
    }

    public static void recordGraphRejectedNoAttach() {
        final Run run = CURRENT.get();
        if (run != null) {
            run.graphRejectedNoAttach++;
        }
    }

    public static void recordGraphRejectedOutOfBounds() {
        final Run run = CURRENT.get();
        if (run != null) {
            run.graphRejectedOutOfBounds++;
        }
    }

    public static void recordGraphRejectedCollision() {
        final Run run = CURRENT.get();
        if (run != null) {
            run.graphRejectedCollision++;
        }
    }

    public static void recordGraphSourceTerminalOutOfBounds() {
        final Run run = CURRENT.get();
        if (run != null) {
            run.graphSourceTerminalOutOfBounds++;
        }
    }

    public static void recordGraphSourceTerminalCollision() {
        final Run run = CURRENT.get();
        if (run != null) {
            run.graphSourceTerminalCollision++;
        }
    }

    public static void recordPiece(
            final @NotNull Identifier variant,
            final @NotNull Identifier template,
            final @NotNull BoundingBox boundingBox,
            final boolean placed,
            final long placementNanos) {
        final Run run = CURRENT.get();
        if (run == null) {
            return;
        }

        run.pieces++;
        if (placed) {
            run.placedPieces++;
        } else {
            run.failedPieces++;
        }
        run.boundingBoxVolume += volume(boundingBox);
        run.piecePlacementNanos += placementNanos;
        run.maxPiecePlacementNanos = Math.max(run.maxPiecePlacementNanos, placementNanos);

        final PieceCount.Mutable pieceCount =
                run.pieceCounts.computeIfAbsent(template.toString(), PieceCount.Mutable::new);
        pieceCount.total++;
        if (placed) {
            pieceCount.placed++;
        } else {
            pieceCount.failed++;
        }
    }

    public static void recordProcessor(final @NotNull String id, final long nanos) {
        final Run run = CURRENT.get();
        if (run == null) {
            return;
        }

        final ProcessorTiming.Mutable timing =
                run.processorTimings.computeIfAbsent(
                        id, ignored -> new ProcessorTiming.Mutable(id));
        timing.calls++;
        timing.nanos += nanos;
    }

    private static GraphCandidateCount.@Nullable Mutable graphCandidateCount(
            final @NotNull String template) {
        final Run run = CURRENT.get();
        if (run == null) {
            return null;
        }
        return run.graphCandidateCounts.computeIfAbsent(template, GraphCandidateCount.Mutable::new);
    }

    private static long volume(final @NotNull BoundingBox boundingBox) {
        return (long) boundingBox.getXSpan() * boundingBox.getYSpan() * boundingBox.getZSpan();
    }

    private static final class Run {
        private int pieces;
        private int placedPieces;
        private int failedPieces;
        private long boundingBoxVolume;
        private int jigsaws;
        private int expandableJigsaws;
        private int keptJigsaws;
        private int keptExpandableJigsaws;
        private int graphSourceJigsaws;
        private int graphCandidateElements;
        private int graphAttachMatches;
        private int graphAcceptedPieces;
        private int graphRejectedEmptyPool;
        private int graphRejectedEmptyFallback;
        private int graphRejectedNoCandidate;
        private int graphRejectedNoAttach;
        private int graphRejectedOutOfBounds;
        private int graphRejectedCollision;
        private int graphSourceTerminalOutOfBounds;
        private int graphSourceTerminalCollision;
        private long layoutStubSetupNanos;
        private long graphExpansionNanos;
        private long solidDensityNanos;
        private long jigsawBlockLookupNanos;
        private long poolReplacementNanos;
        private long branchLimitNanos;
        private long boundingBoxLookupNanos;
        private long piecePlacementNanos;
        private long maxPiecePlacementNanos;
        private int pieceEncodes;
        private final @NotNull Map<String, ProcessorTiming.Mutable> processorTimings =
                new LinkedHashMap<>();
        private final @NotNull Map<String, PieceCount.Mutable> pieceCounts = new LinkedHashMap<>();
        private final @NotNull Map<String, GraphCandidateCount.Mutable> graphCandidateCounts =
                new LinkedHashMap<>();

        private @NotNull Snapshot snapshot() {
            return new Snapshot(
                    this.pieces,
                    this.placedPieces,
                    this.failedPieces,
                    this.boundingBoxVolume,
                    this.jigsaws,
                    this.expandableJigsaws,
                    this.keptJigsaws,
                    this.keptExpandableJigsaws,
                    this.graphSourceJigsaws,
                    this.graphCandidateElements,
                    this.graphAttachMatches,
                    this.graphAcceptedPieces,
                    this.graphRejectedEmptyPool,
                    this.graphRejectedEmptyFallback,
                    this.graphRejectedNoCandidate,
                    this.graphRejectedNoAttach,
                    this.graphRejectedOutOfBounds,
                    this.graphRejectedCollision,
                    this.graphSourceTerminalOutOfBounds,
                    this.graphSourceTerminalCollision,
                    this.layoutStubSetupNanos,
                    this.graphExpansionNanos,
                    this.solidDensityNanos,
                    this.jigsawBlockLookupNanos,
                    this.poolReplacementNanos,
                    this.branchLimitNanos,
                    this.boundingBoxLookupNanos,
                    this.piecePlacementNanos,
                    this.maxPiecePlacementNanos,
                    this.pieceEncodes,
                    this.processorTimings.values().stream()
                            .map(ProcessorTiming.Mutable::snapshot)
                            .toList(),
                    this.pieceCounts.values().stream().map(PieceCount.Mutable::snapshot).toList(),
                    this.graphCandidateCounts.values().stream()
                            .map(GraphCandidateCount.Mutable::snapshot)
                            .toList());
        }
    }

    public record Snapshot(
            int pieces,
            int placedPieces,
            int failedPieces,
            long boundingBoxVolume,
            int jigsaws,
            int expandableJigsaws,
            int keptJigsaws,
            int keptExpandableJigsaws,
            int graphSourceJigsaws,
            int graphCandidateElements,
            int graphAttachMatches,
            int graphAcceptedPieces,
            int graphRejectedEmptyPool,
            int graphRejectedEmptyFallback,
            int graphRejectedNoCandidate,
            int graphRejectedNoAttach,
            int graphRejectedOutOfBounds,
            int graphRejectedCollision,
            int graphSourceTerminalOutOfBounds,
            int graphSourceTerminalCollision,
            long layoutStubSetupNanos,
            long graphExpansionNanos,
            long solidDensityNanos,
            long jigsawBlockLookupNanos,
            long poolReplacementNanos,
            long branchLimitNanos,
            long boundingBoxLookupNanos,
            long piecePlacementNanos,
            long maxPiecePlacementNanos,
            int pieceEncodes,
            @NotNull List<ProcessorTiming> processorTimings,
            @NotNull List<PieceCount> pieceCounts,
            @NotNull List<GraphCandidateCount> graphCandidateCounts) {
        public static final @NotNull Snapshot EMPTY =
                new Snapshot(
                        0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                        0, 0, 0, 0, 0, List.of(), List.of(), List.of());

        public int prunedExpandableJigsaws() {
            return Math.max(0, this.expandableJigsaws - this.keptExpandableJigsaws);
        }

        public double averagePieceVolume() {
            return this.pieces == 0 ? 0.0 : (double) this.boundingBoxVolume / this.pieces;
        }
    }

    public record ProcessorTiming(@NotNull String id, int calls, long nanos) {
        private static final class Mutable {
            private final @NotNull String id;
            private int calls;
            private long nanos;

            private Mutable(final @NotNull String id) {
                this.id = id;
            }

            private @NotNull ProcessorTiming snapshot() {
                return new ProcessorTiming(this.id, this.calls, this.nanos);
            }
        }
    }

    public record PieceCount(@NotNull String template, int total, int placed, int failed) {
        private static final class Mutable {
            private final @NotNull String template;
            private int total;
            private int placed;
            private int failed;

            private Mutable(final @NotNull String template) {
                this.template = template;
            }

            private @NotNull PieceCount snapshot() {
                return new PieceCount(this.template, this.total, this.placed, this.failed);
            }
        }
    }

    public record GraphCandidateCount(
            @NotNull String template,
            int attempts,
            int attachMatches,
            int outOfBounds,
            int collision,
            int accepted) {
        private static final class Mutable {
            private final @NotNull String template;
            private int attempts;
            private int attachMatches;
            private int outOfBounds;
            private int collision;
            private int accepted;

            private Mutable(final @NotNull String template) {
                this.template = template;
            }

            private @NotNull GraphCandidateCount snapshot() {
                return new GraphCandidateCount(
                        this.template,
                        this.attempts,
                        this.attachMatches,
                        this.outOfBounds,
                        this.collision,
                        this.accepted);
            }
        }
    }
}

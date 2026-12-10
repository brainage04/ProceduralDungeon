package com.github.brainage04.procedural_dungeon.worldgen.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

public class StagedDungeonStructure extends Structure {
    private static final int START_AREA_RADIUS = 16;

    public static final MapCodec<StagedDungeonStructure> CODEC =
            RecordCodecBuilder.mapCodec(
                    instance ->
                            instance.group(
                                            settingsCodec(instance),
                                            StructureTemplatePool.CODEC
                                                    .fieldOf("start_pool")
                                                    .forGetter(structure -> structure.startPool),
                                            Identifier.CODEC
                                                    .optionalFieldOf("start_jigsaw_name")
                                                    .forGetter(
                                                            structure -> structure.startJigsawName),
                                            Codec.intRange(0, 20)
                                                    .fieldOf("size")
                                                    .forGetter(structure -> structure.maxDepth),
                                            HeightProvider.CODEC
                                                    .fieldOf("start_height")
                                                    .forGetter(structure -> structure.startHeight),
                                            Codec.INT
                                                    .optionalFieldOf("min_surface_y")
                                                    .forGetter(structure -> structure.minSurfaceY),
                                            Heightmap.Types.CODEC
                                                    .optionalFieldOf("project_start_to_heightmap")
                                                    .forGetter(
                                                            structure ->
                                                                    structure
                                                                            .projectStartToHeightmap),
                                            EnumPlacementHeightMode.CODEC
                                                    .optionalFieldOf(
                                                            "placement_height_mode",
                                                            EnumPlacementHeightMode
                                                                    .HEIGHTMAP_OFFSET)
                                                    .forGetter(
                                                            structure ->
                                                                    structure.placementHeightMode),
                                            Codec.INT
                                                    .optionalFieldOf("solid_density_min_y", 24)
                                                    .forGetter(
                                                            structure ->
                                                                    structure.solidDensityMinY),
                                            Codec.INT
                                                    .optionalFieldOf("solid_density_max_y", 104)
                                                    .forGetter(
                                                            structure ->
                                                                    structure.solidDensityMaxY),
                                            Codec.INT
                                                    .optionalFieldOf("solid_density_window", 24)
                                                    .forGetter(
                                                            structure ->
                                                                    structure.solidDensityWindow),
                                            Codec.INT
                                                    .optionalFieldOf("solid_density_step", 4)
                                                    .forGetter(
                                                            structure ->
                                                                    structure.solidDensityStep),
                                            Codec.INT
                                                    .optionalFieldOf(
                                                            "solid_density_horizontal_radius", 16)
                                                    .forGetter(
                                                            structure ->
                                                                    structure
                                                                            .solidDensityHorizontalRadius),
                                            JigsawStructure.MaxDistance.CODEC
                                                    .fieldOf("max_distance_from_center")
                                                    .forGetter(
                                                            structure ->
                                                                    structure
                                                                            .maxDistanceFromCenter),
                                            LiquidSettings.CODEC
                                                    .optionalFieldOf(
                                                            "liquid_settings",
                                                            LiquidSettings.IGNORE_WATERLOGGING)
                                                    .forGetter(
                                                            structure -> structure.liquidSettings))
                                    .apply(instance, StagedDungeonStructure::new));

    private final Holder<StructureTemplatePool> startPool;
    private final Optional<Identifier> startJigsawName;
    private final int maxDepth;
    private final HeightProvider startHeight;
    private final Optional<Integer> minSurfaceY;
    private final Optional<Heightmap.Types> projectStartToHeightmap;
    private final EnumPlacementHeightMode placementHeightMode;
    private final int solidDensityMinY;
    private final int solidDensityMaxY;
    private final int solidDensityWindow;
    private final int solidDensityStep;
    private final int solidDensityHorizontalRadius;
    private final JigsawStructure.MaxDistance maxDistanceFromCenter;
    private final LiquidSettings liquidSettings;

    public StagedDungeonStructure(
            final StructureSettings settings,
            final Holder<StructureTemplatePool> startPool,
            final Optional<Identifier> startJigsawName,
            final int maxDepth,
            final HeightProvider startHeight,
            final Optional<Integer> minSurfaceY,
            final Optional<Heightmap.Types> projectStartToHeightmap,
            final EnumPlacementHeightMode placementHeightMode,
            final int solidDensityMinY,
            final int solidDensityMaxY,
            final int solidDensityWindow,
            final int solidDensityStep,
            final int solidDensityHorizontalRadius,
            final JigsawStructure.MaxDistance maxDistanceFromCenter,
            final LiquidSettings liquidSettings) {
        super(settings);
        this.startPool = startPool;
        this.startJigsawName = startJigsawName;
        this.maxDepth = maxDepth;
        this.startHeight = startHeight;
        this.minSurfaceY = minSurfaceY;
        this.projectStartToHeightmap = projectStartToHeightmap;
        this.placementHeightMode = placementHeightMode;
        this.solidDensityMinY = solidDensityMinY;
        this.solidDensityMaxY = solidDensityMaxY;
        this.solidDensityWindow = solidDensityWindow;
        this.solidDensityStep = solidDensityStep;
        this.solidDensityHorizontalRadius = solidDensityHorizontalRadius;
        this.maxDistanceFromCenter = maxDistanceFromCenter;
        this.liquidSettings = liquidSettings;
    }

    /**
     * Picks the start piece and where it stands, which vanilla's biome check tests ({@code
     * Structure.GenerationContext#isValidBiome}), as {@code JigsawPlacement.addPieces} does: the
     * centre of the start piece at its ground. The layout is compiled only when the start is
     * actually generated; structure checks such as {@code /locate} call this for every candidate
     * region and only need the position, so compiling the whole dungeon here made them compile
     * thousands of layouts.
     */
    @Override
    protected Optional<GenerationStub> findGenerationPoint(final GenerationContext context) {
        final ChunkPos chunkPos = context.chunkPos();
        final int sampledY =
                this.startHeight.sample(
                        context.random(),
                        new WorldGenerationContext(
                                context.chunkGenerator(), context.heightAccessor()));
        if (this.minSurfaceY.isPresent()
                && lowestSurfaceAroundStart(context, chunkPos) < this.minSurfaceY.get()) {
            return Optional.empty();
        }

        final BlockPos sampledStart =
                new BlockPos(chunkPos.getMinBlockX(), sampledY, chunkPos.getMinBlockZ());
        final Optional<StagedDungeonLayoutCompiler.StartChoice> chosen =
                StagedDungeonLayoutCompiler.chooseStart(
                        context, this.startPool, this.startJigsawName, sampledStart);
        if (chosen.isEmpty()) {
            return Optional.empty();
        }
        final StagedDungeonLayoutCompiler.StartChoice start = chosen.get();
        // Skips the height search where no valid biome can be, as JigsawPlacement.addPieces does.
        final BoundingBox startBox =
                StagedDungeonLayoutCompiler.startBox(context, start, sampledStart);
        final LevelHeightAccessor heightAccessor = context.heightAccessor();
        if (!context.couldStructureExistInColumn(
                (startBox.minX() + startBox.maxX()) / 2,
                (startBox.minZ() + startBox.maxZ()) / 2,
                heightAccessor.getMinY(),
                heightAccessor.getMaxY())) {
            return Optional.empty();
        }

        final BlockPos startPos =
                this.placementHeightMode == EnumPlacementHeightMode.SOLID_DENSITY
                        ? sampledStart.atY(this.solidDensityY(context, chunkPos, sampledY))
                        : sampledStart;
        final BlockPos centre =
                StagedDungeonLayoutCompiler.startCentre(
                        context, start, startPos, this.projectStartToHeightmap);
        // A layout that does not compile adds no pieces, which leaves the start invalid and lets
        // the structure set try its next candidate, as an empty generation point did.
        return Optional.of(
                new GenerationStub(
                        centre.above(start.offset().getY()),
                        builder ->
                                StagedDungeonLayoutCompiler.compile(
                                                context,
                                                start,
                                                centre,
                                                this.maxDepth,
                                                startPos,
                                                this.maxDistanceFromCenter,
                                                0)
                                        .ifPresent(
                                                layout ->
                                                        this.addPieces(
                                                                builder, chunkPos, layout))));
    }

    private int solidDensityY(
            final GenerationContext context, final ChunkPos chunkPos, final int sampledY) {
        final long solidDensityStart = DungeonGenerationProfiler.start();
        final int y =
                this.selectSolidDensityY(
                        context.heightAccessor(),
                        (x, z) ->
                                context.chunkGenerator()
                                        .getBaseColumn(
                                                x,
                                                z,
                                                context.heightAccessor(),
                                                context.randomState()),
                        chunkPos.getMiddleBlockX(),
                        chunkPos.getMiddleBlockZ(),
                        sampledY);
        if (solidDensityStart != 0L) {
            DungeonGenerationProfiler.recordSolidDensity(System.nanoTime() - solidDensityStart);
        }
        return y;
    }

    /**
     * Adds the marker that queues the staged build, sized to the first piece, and a bounds piece
     * for every other piece. Terrain adaptation works on piece boxes, and burying adds density only
     * near a box's floor; one box around the whole layout would only bury its lowest level, as a
     * flat slab across the layout's footprint.
     */
    private void addPieces(
            final StructurePiecesBuilder builder,
            final ChunkPos chunkPos,
            final StagedDungeonLayout layout) {
        final List<StagedDungeonPieceSpec> pieces = layout.pieces();
        builder.addPiece(
                new StagedDungeonMarkerPiece(
                        chunkPos,
                        pieces.getFirst().boundingBox(),
                        pieces,
                        this.liquidSettings,
                        layout.lockPlan()));
        for (int i = 1; i < pieces.size(); i++) {
            builder.addPiece(new StagedDungeonBoundsPiece(pieces.get(i).boundingBox()));
        }
    }

    /**
     * The lowest terrain surface across the area the entrance occupies, which is centred on the
     * start chunk's north-west corner. Keeps End dungeons on solid island ground instead of hanging
     * over the void.
     */
    private static int lowestSurfaceAroundStart(
            final GenerationContext context, final ChunkPos chunkPos) {
        return getLowestY(
                context,
                chunkPos.getMinBlockX() - START_AREA_RADIUS,
                chunkPos.getMinBlockZ() - START_AREA_RADIUS,
                START_AREA_RADIUS * 2,
                START_AREA_RADIUS * 2);
    }

    @Override
    public StructureType<?> type() {
        return ModStructureTypes.stagedDungeon;
    }

    /**
     * The candidate start Y whose window of {@code solid_density_window} blocks holds the most
     * solid, dry blocks across the sampled columns around {@code (centerX, centerZ)}; the lowest
     * such Y on ties. Each column is sampled once and every window is scored from prefix sums over
     * the rows the windows cover.
     */
    public int selectSolidDensityY(
            final LevelHeightAccessor heightAccessor,
            final IColumnSampler sampler,
            final int centerX,
            final int centerZ,
            final int fallbackY) {
        final int minY = Math.max(heightAccessor.getMinY() + 8, this.solidDensityMinY);
        final int maxY =
                Math.min(
                        heightAccessor.getMaxY() - this.solidDensityWindow - 8,
                        this.solidDensityMaxY);
        if (minY > maxY) {
            return fallbackY;
        }

        final int radius = Math.max(0, this.solidDensityHorizontalRadius);
        final int columnStep = Math.max(4, radius / 2);
        final int yStep = Math.max(1, this.solidDensityStep);
        final int window = Math.max(0, this.solidDensityWindow);

        // solidBelow[i] is the number of solid samples in rows minY .. minY + i - 1 across all
        // columns.
        final int rows = maxY - minY + window;
        final int[] solidBelow = new int[rows + 1];
        for (int x = centerX - radius; x <= centerX + radius; x += columnStep) {
            for (int z = centerZ - radius; z <= centerZ + radius; z += columnStep) {
                final NoiseColumn column = sampler.column(x, z);
                for (int row = 0; row < rows; row++) {
                    final BlockState state = column.getBlock(minY + row);
                    if (!state.isAir() && state.getFluidState().isEmpty()) {
                        solidBelow[row + 1]++;
                    }
                }
            }
        }
        for (int row = 0; row < rows; row++) {
            solidBelow[row + 1] += solidBelow[row];
        }

        int bestY = fallbackY;
        int bestScore = Integer.MIN_VALUE;
        for (int candidateY = minY; candidateY <= maxY; candidateY += yStep) {
            final int row = candidateY - minY;
            final int score = solidBelow[row + window] - solidBelow[row];
            if (score > bestScore) {
                bestScore = score;
                bestY = candidateY;
            }
        }

        return bestY;
    }

    /** The terrain column at a block position, before structures and features. */
    @FunctionalInterface
    public interface IColumnSampler {
        NoiseColumn column(int x, int z);
    }

    public enum EnumPlacementHeightMode {
        HEIGHTMAP_OFFSET("heightmap_offset"),
        SOLID_DENSITY("solid_density");

        public static final Codec<EnumPlacementHeightMode> CODEC =
                Codec.STRING.xmap(EnumPlacementHeightMode::fromId, EnumPlacementHeightMode::id);

        private final String id;

        EnumPlacementHeightMode(final String id) {
            this.id = id;
        }

        private String id() {
            return this.id;
        }

        private static EnumPlacementHeightMode fromId(final String id) {
            for (EnumPlacementHeightMode mode : values()) {
                if (mode.id.equals(id)) {
                    return mode;
                }
            }

            throw new IllegalArgumentException("Unsupported placement height mode: " + id);
        }
    }
}

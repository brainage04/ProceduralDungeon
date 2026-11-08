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
                                            PlacementHeightMode.CODEC
                                                    .optionalFieldOf(
                                                            "placement_height_mode",
                                                            PlacementHeightMode.HEIGHTMAP_OFFSET)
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
    private final PlacementHeightMode placementHeightMode;
    private final int solidDensityMinY;
    private final int solidDensityMaxY;
    private final int solidDensityWindow;
    private final int solidDensityStep;
    private final int solidDensityHorizontalRadius;
    private final JigsawStructure.MaxDistance maxDistanceFromCenter;
    private final LiquidSettings liquidSettings;

    public StagedDungeonStructure(
            StructureSettings settings,
            Holder<StructureTemplatePool> startPool,
            Optional<Identifier> startJigsawName,
            int maxDepth,
            HeightProvider startHeight,
            Optional<Integer> minSurfaceY,
            Optional<Heightmap.Types> projectStartToHeightmap,
            PlacementHeightMode placementHeightMode,
            int solidDensityMinY,
            int solidDensityMaxY,
            int solidDensityWindow,
            int solidDensityStep,
            int solidDensityHorizontalRadius,
            JigsawStructure.MaxDistance maxDistanceFromCenter,
            LiquidSettings liquidSettings) {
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
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunkPos = context.chunkPos();
        int sampledY =
                startHeight.sample(
                        context.random(),
                        new WorldGenerationContext(
                                context.chunkGenerator(), context.heightAccessor()));
        if (minSurfaceY.isPresent()
                && lowestSurfaceAroundStart(context, chunkPos) < minSurfaceY.get()) {
            return Optional.empty();
        }

        BlockPos sampledStart =
                new BlockPos(chunkPos.getMinBlockX(), sampledY, chunkPos.getMinBlockZ());
        Optional<StagedDungeonLayoutCompiler.StartChoice> chosen =
                StagedDungeonLayoutCompiler.chooseStart(
                        context, startPool, startJigsawName, sampledStart);
        if (chosen.isEmpty()) {
            return Optional.empty();
        }
        StagedDungeonLayoutCompiler.StartChoice start = chosen.get();
        // Skips the height search where no valid biome can be, as JigsawPlacement.addPieces does.
        BoundingBox startBox = StagedDungeonLayoutCompiler.startBox(context, start, sampledStart);
        LevelHeightAccessor heightAccessor = context.heightAccessor();
        if (!context.couldStructureExistInColumn(
                (startBox.minX() + startBox.maxX()) / 2,
                (startBox.minZ() + startBox.maxZ()) / 2,
                heightAccessor.getMinY(),
                heightAccessor.getMaxY())) {
            return Optional.empty();
        }

        BlockPos startPos =
                placementHeightMode == PlacementHeightMode.SOLID_DENSITY
                        ? sampledStart.atY(solidDensityY(context, chunkPos, sampledY))
                        : sampledStart;
        BlockPos centre =
                StagedDungeonLayoutCompiler.startCentre(
                        context, start, startPos, projectStartToHeightmap);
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
                                                maxDepth,
                                                startPos,
                                                maxDistanceFromCenter,
                                                0)
                                        .ifPresent(
                                                layout -> addPieces(builder, chunkPos, layout))));
    }

    private int solidDensityY(GenerationContext context, ChunkPos chunkPos, int sampledY) {
        long solidDensityStart = DungeonGenerationProfiler.start();
        int y =
                selectSolidDensityY(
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
            StructurePiecesBuilder builder, ChunkPos chunkPos, StagedDungeonLayout layout) {
        List<StagedDungeonPieceSpec> pieces = layout.pieces();
        builder.addPiece(
                new StagedDungeonMarkerPiece(
                        chunkPos,
                        pieces.getFirst().boundingBox(),
                        pieces,
                        liquidSettings,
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
    private static int lowestSurfaceAroundStart(GenerationContext context, ChunkPos chunkPos) {
        return getLowestY(
                context,
                chunkPos.getMinBlockX() - START_AREA_RADIUS,
                chunkPos.getMinBlockZ() - START_AREA_RADIUS,
                START_AREA_RADIUS * 2,
                START_AREA_RADIUS * 2);
    }

    @Override
    public StructureType<?> type() {
        return ModStructureTypes.STAGED_DUNGEON;
    }

    /**
     * The candidate start Y whose window of {@code solid_density_window} blocks holds the most
     * solid, dry blocks across the sampled columns around {@code (centerX, centerZ)}; the lowest
     * such Y on ties. Each column is sampled once and every window is scored from prefix sums over
     * the rows the windows cover.
     */
    public int selectSolidDensityY(
            LevelHeightAccessor heightAccessor,
            ColumnSampler sampler,
            int centerX,
            int centerZ,
            int fallbackY) {
        int minY = Math.max(heightAccessor.getMinY() + 8, solidDensityMinY);
        int maxY = Math.min(heightAccessor.getMaxY() - solidDensityWindow - 8, solidDensityMaxY);
        if (minY > maxY) {
            return fallbackY;
        }

        int radius = Math.max(0, solidDensityHorizontalRadius);
        int columnStep = Math.max(4, radius / 2);
        int yStep = Math.max(1, solidDensityStep);
        int window = Math.max(0, solidDensityWindow);

        // solidBelow[i] is the number of solid samples in rows minY .. minY + i - 1 across all
        // columns.
        int rows = maxY - minY + window;
        int[] solidBelow = new int[rows + 1];
        for (int x = centerX - radius; x <= centerX + radius; x += columnStep) {
            for (int z = centerZ - radius; z <= centerZ + radius; z += columnStep) {
                NoiseColumn column = sampler.column(x, z);
                for (int row = 0; row < rows; row++) {
                    BlockState state = column.getBlock(minY + row);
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
            int row = candidateY - minY;
            int score = solidBelow[row + window] - solidBelow[row];
            if (score > bestScore) {
                bestScore = score;
                bestY = candidateY;
            }
        }

        return bestY;
    }

    /** The terrain column at a block position, before structures and features. */
    @FunctionalInterface
    public interface ColumnSampler {
        NoiseColumn column(int x, int z);
    }

    public enum PlacementHeightMode {
        HEIGHTMAP_OFFSET("heightmap_offset"),
        SOLID_DENSITY("solid_density");

        public static final Codec<PlacementHeightMode> CODEC =
                Codec.STRING.xmap(PlacementHeightMode::fromId, PlacementHeightMode::id);

        private final String id;

        PlacementHeightMode(String id) {
            this.id = id;
        }

        private String id() {
            return id;
        }

        private static PlacementHeightMode fromId(String id) {
            for (PlacementHeightMode mode : values()) {
                if (mode.id.equals(id)) {
                    return mode;
                }
            }

            throw new IllegalArgumentException("Unsupported placement height mode: " + id);
        }
    }
}

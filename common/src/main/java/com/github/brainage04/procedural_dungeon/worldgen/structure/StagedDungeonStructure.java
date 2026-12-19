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
import org.jetbrains.annotations.NotNull;

public final class StagedDungeonStructure extends Structure {
    private static final int START_AREA_RADIUS = 16;
    private static final int DEFAULT_SOLID_DENSITY_MIN_Y = 24;
    private static final int DEFAULT_SOLID_DENSITY_MAX_Y = 104;
    private static final int DEFAULT_SOLID_DENSITY_WINDOW = 24;
    private static final int DEFAULT_SOLID_DENSITY_STEP = 4;
    private static final int DEFAULT_SOLID_DENSITY_HORIZONTAL_RADIUS = 16;
    private static final int SOLID_DENSITY_VERTICAL_MARGIN = 8;
    private static final int MIN_SOLID_DENSITY_COLUMN_STEP = 4;

    public static final @NotNull MapCodec<StagedDungeonStructure> CODEC =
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
                                            Codec.intRange(0, JigsawStructure.MAX_DEPTH)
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
                                                    .optionalFieldOf(
                                                            "solid_density_min_y",
                                                            DEFAULT_SOLID_DENSITY_MIN_Y)
                                                    .forGetter(
                                                            structure ->
                                                                    structure.solidDensityMinY),
                                            Codec.INT
                                                    .optionalFieldOf(
                                                            "solid_density_max_y",
                                                            DEFAULT_SOLID_DENSITY_MAX_Y)
                                                    .forGetter(
                                                            structure ->
                                                                    structure.solidDensityMaxY),
                                            Codec.INT
                                                    .optionalFieldOf(
                                                            "solid_density_window",
                                                            DEFAULT_SOLID_DENSITY_WINDOW)
                                                    .forGetter(
                                                            structure ->
                                                                    structure.solidDensityWindow),
                                            Codec.INT
                                                    .optionalFieldOf(
                                                            "solid_density_step",
                                                            DEFAULT_SOLID_DENSITY_STEP)
                                                    .forGetter(
                                                            structure ->
                                                                    structure.solidDensityStep),
                                            Codec.INT
                                                    .optionalFieldOf(
                                                            "solid_density_horizontal_radius",
                                                            DEFAULT_SOLID_DENSITY_HORIZONTAL_RADIUS)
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

    private final @NotNull Holder<StructureTemplatePool> startPool;
    private final @NotNull Optional<Identifier> startJigsawName;
    private final int maxDepth;
    private final @NotNull HeightProvider startHeight;
    private final @NotNull Optional<Integer> minSurfaceY;
    private final @NotNull Optional<Heightmap.Types> projectStartToHeightmap;
    private final @NotNull EnumPlacementHeightMode placementHeightMode;
    private final int solidDensityMinY;
    private final int solidDensityMaxY;
    private final int solidDensityWindow;
    private final int solidDensityStep;
    private final int solidDensityHorizontalRadius;
    private final JigsawStructure.@NotNull MaxDistance maxDistanceFromCenter;
    private final @NotNull LiquidSettings liquidSettings;

    public StagedDungeonStructure(
            final @NotNull StructureSettings settings,
            final @NotNull Holder<StructureTemplatePool> startPool,
            final @NotNull Optional<Identifier> startJigsawName,
            final int maxDepth,
            final @NotNull HeightProvider startHeight,
            final @NotNull Optional<Integer> minSurfaceY,
            final @NotNull Optional<Heightmap.Types> projectStartToHeightmap,
            final @NotNull EnumPlacementHeightMode placementHeightMode,
            final int solidDensityMinY,
            final int solidDensityMaxY,
            final int solidDensityWindow,
            final int solidDensityStep,
            final int solidDensityHorizontalRadius,
            final JigsawStructure.@NotNull MaxDistance maxDistanceFromCenter,
            final @NotNull LiquidSettings liquidSettings) {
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

    @Override
    protected @NotNull Optional<GenerationStub> findGenerationPoint(
            final @NotNull GenerationContext context) {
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
        final Optional<BlockPos> centre =
                StagedDungeonLayoutCompiler.startCentre(
                        context, start, startPos, this.projectStartToHeightmap);
        if (centre.isEmpty()) {
            return Optional.empty();
        }
        final BlockPos startCentre = centre.get();
        final BlockPos stubPosition =
                this.projectStartToHeightmap.isPresent()
                        ? startCentre
                        : startCentre.above(start.offset().getY());
        return Optional.of(
                new GenerationStub(
                        stubPosition,
                        builder ->
                                StagedDungeonLayoutCompiler.compile(
                                                context,
                                                start,
                                                startCentre,
                                                this.maxDepth,
                                                startPos,
                                                this.maxDistanceFromCenter,
                                                0,
                                                this.projectStartToHeightmap.isPresent())
                                        .ifPresent(
                                                layout ->
                                                        this.addPieces(
                                                                builder, chunkPos, layout))));
    }

    private int solidDensityY(
            final @NotNull GenerationContext context,
            final @NotNull ChunkPos chunkPos,
            final int sampledY) {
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

    private void addPieces(
            final @NotNull StructurePiecesBuilder builder,
            final @NotNull ChunkPos chunkPos,
            final @NotNull StagedDungeonLayout layout) {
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

    private static int lowestSurfaceAroundStart(
            final @NotNull GenerationContext context, final @NotNull ChunkPos chunkPos) {
        return getLowestY(
                context,
                chunkPos.getMinBlockX() - START_AREA_RADIUS,
                chunkPos.getMinBlockZ() - START_AREA_RADIUS,
                START_AREA_RADIUS * 2,
                START_AREA_RADIUS * 2);
    }

    @Override
    public @NotNull StructureType<?> type() {
        return ModStructureTypes.stagedDungeon;
    }

    public int selectSolidDensityY(
            final @NotNull LevelHeightAccessor heightAccessor,
            final @NotNull IColumnSampler sampler,
            final int centerX,
            final int centerZ,
            final int fallbackY) {
        final int minY =
                Math.max(
                        heightAccessor.getMinY() + SOLID_DENSITY_VERTICAL_MARGIN,
                        this.solidDensityMinY);
        final int maxY =
                Math.min(
                        heightAccessor.getMaxY()
                                - this.solidDensityWindow
                                - SOLID_DENSITY_VERTICAL_MARGIN,
                        this.solidDensityMaxY);
        if (minY > maxY) {
            return fallbackY;
        }

        final int radius = Math.max(0, this.solidDensityHorizontalRadius);
        final int columnStep = Math.max(MIN_SOLID_DENSITY_COLUMN_STEP, radius / 2);
        final int yStep = Math.max(1, this.solidDensityStep);
        final int window = Math.max(0, this.solidDensityWindow);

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

    @FunctionalInterface
    public interface IColumnSampler {
        @NotNull
        NoiseColumn column(int x, int z);
    }

    public enum EnumPlacementHeightMode {
        HEIGHTMAP_OFFSET("heightmap_offset"),
        SOLID_DENSITY("solid_density");

        public static final @NotNull Codec<EnumPlacementHeightMode> CODEC =
                Codec.STRING.xmap(EnumPlacementHeightMode::fromId, EnumPlacementHeightMode::id);

        private final @NotNull String id;

        EnumPlacementHeightMode(final @NotNull String id) {
            this.id = id;
        }

        private @NotNull String id() {
            return this.id;
        }

        private static @NotNull EnumPlacementHeightMode fromId(final @NotNull String id) {
            for (final EnumPlacementHeightMode mode : values()) {
                if (mode.id.equals(id)) {
                    return mode;
                }
            }

            throw new IllegalArgumentException("Unsupported placement height mode: " + id);
        }
    }
}
